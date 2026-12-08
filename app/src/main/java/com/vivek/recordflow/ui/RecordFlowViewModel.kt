package com.vivek.recordflow.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vivek.recordflow.data.RecordFlowRepository
import com.vivek.recordflow.data.local.BankAccountEntity
import com.vivek.recordflow.data.local.BankTransactionEntity
import com.vivek.recordflow.data.local.BillRecordEntity
import com.vivek.recordflow.data.local.CreditCardEntity
import com.vivek.recordflow.data.local.RecordCategory
import com.vivek.recordflow.data.local.RecordFlowDatabase
import com.vivek.recordflow.domain.ParsedCreditCard
import com.vivek.recordflow.domain.ParsedReceipt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Calendar
import java.util.concurrent.TimeUnit

data class RecordFlowUiState(
    val isUnlocked: Boolean = false,
    val records: List<BillRecordEntity> = emptyList(),
    val bankAccounts: List<BankAccountEntity> = emptyList(),
    val recentTransactions: List<BankTransactionEntity> = emptyList(),
    val creditCards: List<CreditCardEntity> = emptyList(),
    val totalBankBalanceInr: Double = 0.0,
    val totalCardSpendInr: Double = 0.0,
    val totalCardLimitInr: Double = 0.0,
    val monthlyBillsTotalInr: Double = 0.0,
    val expiringSoonRecords: List<BillRecordEntity> = emptyList(),
    val isScanningOcr: Boolean = false,
    val lastOcrResult: ParsedReceipt? = null,
    val lastCardOcrResult: ParsedCreditCard? = null,
    val pendingImagePath: String? = null,
    val statusMessage: String? = null
)

class RecordFlowViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = RecordFlowRepository(
        application,
        RecordFlowDatabase.getInstance(application).dao()
    )

    private val localState = MutableStateFlow(LocalMeta())

    private data class LocalMeta(
        val isUnlocked: Boolean = false,
        val isScanningOcr: Boolean = false,
        val lastOcrResult: ParsedReceipt? = null,
        val lastCardOcrResult: ParsedCreditCard? = null,
        val pendingImagePath: String? = null,
        val statusMessage: String? = null
    )

    val uiState: StateFlow<RecordFlowUiState> = combine(
        repo.records,
        repo.bankAccounts,
        repo.recentTransactions,
        repo.creditCards,
        localState
    ) { records, banks, txs, cards, meta ->
        val now = System.currentTimeMillis()
        val monthStart = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val thirtyDaysAhead = now + TimeUnit.DAYS.toMillis(30)

        RecordFlowUiState(
            isUnlocked = meta.isUnlocked,
            records = records,
            bankAccounts = banks,
            recentTransactions = txs,
            creditCards = cards,
            totalBankBalanceInr = banks.sumOf { it.balanceInr },
            totalCardSpendInr = cards.sumOf { it.currentSpendInr },
            totalCardLimitInr = cards.sumOf { it.creditLimitInr },
            monthlyBillsTotalInr = records.filter { it.recordDateMillis >= monthStart }.sumOf { it.amountInr },
            expiringSoonRecords = records.filter {
                val exp = it.expiryDateMillis ?: return@filter false
                exp in now..thirtyDaysAhead
            },
            isScanningOcr = meta.isScanningOcr,
            lastOcrResult = meta.lastOcrResult,
            lastCardOcrResult = meta.lastCardOcrResult,
            pendingImagePath = meta.pendingImagePath,
            statusMessage = meta.statusMessage
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecordFlowUiState())

    fun setUnlocked(unlocked: Boolean) {
        localState.update { it.copy(isUnlocked = unlocked) }
    }

    fun scanBillImage(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            localState.update { it.copy(isScanningOcr = true) }
            val privatePath = repo.copyFileToPrivateVault(uri, extension = "jpg")
            val parsed = repo.scanReceiptOffline(uri)
            localState.update {
                it.copy(
                    isScanningOcr = false,
                    lastOcrResult = parsed,
                    pendingImagePath = privatePath,
                    statusMessage = if (parsed != null) "Bill scanned offline" else "Image attached (manual entry)"
                )
            }
        }
    }

    fun scanBillPdf(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            localState.update { it.copy(isScanningOcr = true) }
            val privatePath = repo.copyFileToPrivateVault(uri, extension = "pdf")
            val parsed = repo.scanPdfBillOffline(uri)
            localState.update {
                it.copy(
                    isScanningOcr = false,
                    lastOcrResult = parsed,
                    pendingImagePath = privatePath,
                    statusMessage = if (parsed != null) "PDF bill parsed offline" else "PDF attached (manual entry)"
                )
            }
        }
    }

    fun scanCreditCardImage(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            localState.update { it.copy(isScanningOcr = true) }
            val parsed = repo.scanCreditCardOffline(uri)
            localState.update {
                it.copy(
                    isScanningOcr = false,
                    lastCardOcrResult = parsed,
                    statusMessage = if (parsed?.lastFourDigits != null) {
                        "Card ••${parsed.lastFourDigits} detected"
                    } else {
                        "Could not read card digits clearly"
                    }
                )
            }
        }
    }

    fun clearPendingScan() {
        localState.update { it.copy(lastOcrResult = null, pendingImagePath = null) }
    }

    fun clearPendingCardScan() {
        localState.update { it.copy(lastCardOcrResult = null) }
    }

    fun saveRecord(
        title: String,
        merchant: String,
        billedTo: String,
        category: RecordCategory,
        amountInr: Double,
        recordDateMillis: Long,
        warrantyMonths: Int?,
        paymentSource: String,
        customFields: Map<String, String>,
        notes: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val expiry = warrantyMonths?.takeIf { it > 0 }?.let { months ->
                Calendar.getInstance().apply {
                    timeInMillis = recordDateMillis
                    add(Calendar.MONTH, months)
                }.timeInMillis
            }
            val fieldsJson = JSONObject().apply {
                customFields.forEach { (k, v) ->
                    if (k.isNotBlank() && v.isNotBlank()) put(k.trim(), v.trim())
                }
            }.toString()

            repo.saveBillRecord(
                BillRecordEntity(
                    title = title.ifBlank { merchant.ifBlank { "Bill Record" } },
                    merchant = merchant.ifBlank { "Offline Bill" },
                    billedTo = billedTo.trim(),
                    category = category,
                    amountInr = amountInr,
                    recordDateMillis = recordDateMillis,
                    expiryDateMillis = expiry,
                    paymentSource = paymentSource,
                    imagePath = localState.value.pendingImagePath,
                    customFieldsJson = fieldsJson,
                    notes = notes
                )
            )
            localState.update {
                it.copy(
                    lastOcrResult = null,
                    pendingImagePath = null,
                    statusMessage = "Record saved to offline vault"
                )
            }
        }
    }

    fun deleteRecord(record: BillRecordEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.deleteBillRecord(record)
            localState.update { it.copy(statusMessage = "Record deleted") }
        }
    }

    fun addBankAccount(bankName: String, lastFour: String, accountType: String, balanceInr: Double) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.saveBankAccount(
                BankAccountEntity(
                    bankName = bankName.trim(),
                    lastFourDigits = lastFour.takeLast(4),
                    accountType = accountType,
                    balanceInr = balanceInr
                )
            )
            localState.update { it.copy(statusMessage = "Bank account added") }
        }
    }

    fun deleteBankAccount(account: BankAccountEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.deleteBankAccount(account)
            localState.update { it.copy(statusMessage = "Bank account removed") }
        }
    }

    fun importStatementForBank(account: BankAccountEntity, fileUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val count = repo.importBankStatement(account, fileUri)
            localState.update {
                it.copy(
                    statusMessage = if (count > 0) "Imported $count transactions for ${account.bankName}"
                    else "No valid transactions found in statement"
                )
            }
        }
    }

    fun addCreditCard(
        cardName: String,
        issuerBank: String,
        lastFour: String,
        limitInr: Double,
        currentSpendInr: Double,
        billingDay: Int,
        dueDay: Int
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.saveCreditCard(
                CreditCardEntity(
                    cardName = cardName.trim(),
                    issuerBank = issuerBank.trim(),
                    lastFourDigits = lastFour.takeLast(4),
                    creditLimitInr = limitInr,
                    currentSpendInr = currentSpendInr,
                    billingDay = billingDay.coerceIn(1, 31),
                    dueDay = dueDay.coerceIn(1, 31)
                )
            )
            localState.update { it.copy(lastCardOcrResult = null, statusMessage = "Credit card added") }
        }
    }

    fun addCardSpend(card: CreditCardEntity, amountToAdd: Double) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.updateCreditCard(
                card.copy(
                    currentSpendInr = (card.currentSpendInr + amountToAdd).coerceAtLeast(0.0),
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            localState.update { it.copy(statusMessage = "Updated ${card.cardName} spend") }
        }
    }

    fun deleteCreditCard(card: CreditCardEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.deleteCreditCard(card)
            localState.update { it.copy(statusMessage = "Credit card removed") }
        }
    }

    fun exportBackup(destUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = repo.exportBackupZip(destUri)
            localState.update {
                it.copy(statusMessage = if (ok) "Backup ZIP exported safely" else "Backup export failed")
            }
        }
    }

    fun clearStatusMessage() {
        localState.update { it.copy(statusMessage = null) }
    }
}
