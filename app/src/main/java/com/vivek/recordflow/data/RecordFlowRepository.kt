package com.vivek.recordflow.data

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.vivek.recordflow.data.local.BankAccountEntity
import com.vivek.recordflow.data.local.BankTransactionEntity
import com.vivek.recordflow.data.local.BillRecordEntity
import com.vivek.recordflow.data.local.CreditCardEntity
import com.vivek.recordflow.data.local.RecordFlowDao
import com.vivek.recordflow.domain.CsvStatementParser
import com.vivek.recordflow.domain.ParsedReceipt
import com.vivek.recordflow.domain.ReceiptTextParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.coroutines.resume

class RecordFlowRepository(
    private val context: Context,
    private val dao: RecordFlowDao
) {
    val records: Flow<List<BillRecordEntity>> = dao.observeAllRecords()
    val bankAccounts: Flow<List<BankAccountEntity>> = dao.observeBankAccounts()
    val recentTransactions: Flow<List<BankTransactionEntity>> = dao.observeRecentTransactions()
    val creditCards: Flow<List<CreditCardEntity>> = dao.observeCreditCards()

    suspend fun saveBillRecord(record: BillRecordEntity): Long = dao.insertRecord(record)

    suspend fun deleteBillRecord(record: BillRecordEntity) {
        record.imagePath?.let { path ->
            runCatching { File(path).delete() }
        }
        dao.deleteRecord(record)
    }

    suspend fun saveBankAccount(account: BankAccountEntity): Long = dao.insertBankAccount(account)

    suspend fun deleteBankAccount(account: BankAccountEntity) = dao.deleteBankAccount(account)

    suspend fun saveCreditCard(card: CreditCardEntity): Long = dao.insertCreditCard(card)

    suspend fun updateCreditCard(card: CreditCardEntity) = dao.updateCreditCard(card)

    suspend fun deleteCreditCard(card: CreditCardEntity) = dao.deleteCreditCard(card)

    /**
     * Copies a scanned bill image into app-private storage so no external app can access it.
     */
    fun copyImageToPrivateVault(sourceUri: Uri): String? {
        return runCatching {
            val billsDir = File(context.filesDir, "bills").apply { mkdirs() }
            val destFile = File(billsDir, "bill_${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            destFile.absolutePath
        }.getOrNull()
    }

    /**
     * Runs on-device ML Kit Text Recognition completely offline and parses merchant, amount, and date.
     */
    suspend fun scanReceiptOffline(imageUri: Uri): ParsedReceipt? {
        val image = runCatching { InputImage.fromFilePath(context, imageUri) }.getOrNull()
            ?: return null

        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return suspendCancellableCoroutine { cont ->
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    cont.resume(ReceiptTextParser.parse(visionText.text))
                }
                .addOnFailureListener {
                    cont.resume(null)
                }
        }
    }

    suspend fun importBankCsv(account: BankAccountEntity, csvUri: Uri): Int {
        val text = context.contentResolver.openInputStream(csvUri)?.bufferedReader()?.use {
            it.readText()
        } ?: return 0

        val parsed = CsvStatementParser.parse(text)
        if (parsed.transactions.isEmpty()) return 0

        val entities = parsed.transactions.map { tx ->
            BankTransactionEntity(
                bankAccountId = account.id,
                dateMillis = tx.dateMillis,
                description = tx.description,
                amountInr = tx.amountInr,
                isCredit = tx.isCredit,
                balanceAfterInr = tx.balanceAfterInr
            )
        }
        dao.importBankStatement(account, entities, parsed.latestBalanceInr)
        return entities.size
    }

    /**
     * Exports all records, bank summaries, cards, and bill images to a user-selected ZIP file.
     */
    suspend fun exportBackupZip(destUri: Uri): Boolean {
        return runCatching {
            val allRecords = dao.getAllRecordsOnce()
            val allBanks = dao.getBankAccountsOnce()
            val allTx = dao.getAllTransactionsOnce()
            val allCards = dao.getCreditCardsOnce()

            val rootJson = JSONObject().apply {
                put("exportedAtMillis", System.currentTimeMillis())
                put("records", JSONArray().apply {
                    allRecords.forEach { r ->
                        put(JSONObject().apply {
                            put("id", r.id)
                            put("title", r.title)
                            put("merchant", r.merchant)
                            put("category", r.category.name)
                            put("amountInr", r.amountInr)
                            put("recordDateMillis", r.recordDateMillis)
                            put("expiryDateMillis", r.expiryDateMillis)
                            put("paymentSource", r.paymentSource)
                            put("notes", r.notes)
                            put("imageFile", r.imagePath?.let { File(it).name })
                        })
                    }
                })
                put("bankAccounts", JSONArray().apply {
                    allBanks.forEach { b ->
                        put(JSONObject().apply {
                            put("id", b.id)
                            put("bankName", b.bankName)
                            put("lastFourDigits", b.lastFourDigits)
                            put("accountType", b.accountType)
                            put("balanceInr", b.balanceInr)
                        })
                    }
                })
                put("transactionsCount", allTx.size)
                put("creditCards", JSONArray().apply {
                    allCards.forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id)
                            put("cardName", c.cardName)
                            put("issuerBank", c.issuerBank)
                            put("lastFourDigits", c.lastFourDigits)
                            put("creditLimitInr", c.creditLimitInr)
                            put("currentSpendInr", c.currentSpendInr)
                            put("billingDay", c.billingDay)
                            put("dueDay", c.dueDay)
                        })
                    }
                })
            }

            context.contentResolver.openOutputStream(destUri)?.use { out ->
                ZipOutputStream(out).use { zip ->
                    zip.putNextEntry(ZipEntry("recordflow_backup.json"))
                    zip.write(rootJson.toString(2).toByteArray(Charsets.UTF_8))
                    zip.closeEntry()

                    allRecords.mapNotNull { it.imagePath }.distinct().forEach { path ->
                        val file = File(path)
                        if (file.exists()) {
                            zip.putNextEntry(ZipEntry("bills/${file.name}"))
                            file.inputStream().use { it.copyTo(zip) }
                            zip.closeEntry()
                        }
                    }
                }
            } ?: return false
            true
        }.getOrDefault(false)
    }
}
