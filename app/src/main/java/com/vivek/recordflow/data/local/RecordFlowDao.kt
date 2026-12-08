package com.vivek.recordflow.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordFlowDao {

    // --- Bill & Document Records ---
    @Query("SELECT * FROM bill_records ORDER BY recordDateMillis DESC, id DESC")
    fun observeAllRecords(): Flow<List<BillRecordEntity>>

    @Query("SELECT * FROM bill_records ORDER BY recordDateMillis DESC, id DESC")
    suspend fun getAllRecordsOnce(): List<BillRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: BillRecordEntity): Long

    @Delete
    suspend fun deleteRecord(record: BillRecordEntity)

    // --- Bank Accounts ---
    @Query("SELECT * FROM bank_accounts ORDER BY bankName ASC")
    fun observeBankAccounts(): Flow<List<BankAccountEntity>>

    @Query("SELECT * FROM bank_accounts ORDER BY bankName ASC")
    suspend fun getBankAccountsOnce(): List<BankAccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBankAccount(account: BankAccountEntity): Long

    @Update
    suspend fun updateBankAccount(account: BankAccountEntity)

    @Delete
    suspend fun deleteBankAccount(account: BankAccountEntity)

    // --- Bank Transactions ---
    @Query("SELECT * FROM bank_transactions WHERE bankAccountId = :accountId ORDER BY dateMillis DESC, id DESC")
    fun observeTransactionsForBank(accountId: Long): Flow<List<BankTransactionEntity>>

    @Query("SELECT * FROM bank_transactions ORDER BY dateMillis DESC, id DESC LIMIT 100")
    fun observeRecentTransactions(): Flow<List<BankTransactionEntity>>

    @Query("SELECT * FROM bank_transactions ORDER BY dateMillis DESC, id DESC")
    suspend fun getAllTransactionsOnce(): List<BankTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<BankTransactionEntity>)

    @Transaction
    suspend fun importBankStatement(
        account: BankAccountEntity,
        transactions: List<BankTransactionEntity>,
        latestBalance: Double?
    ) {
        insertTransactions(transactions)
        val newBalance = latestBalance ?: run {
            val netDelta = transactions.sumOf { if (it.isCredit) it.amountInr else -it.amountInr }
            account.balanceInr + netDelta
        }
        updateBankAccount(
            account.copy(
                balanceInr = newBalance,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    // --- Credit Cards ---
    @Query("SELECT * FROM credit_cards ORDER BY cardName ASC")
    fun observeCreditCards(): Flow<List<CreditCardEntity>>

    @Query("SELECT * FROM credit_cards ORDER BY cardName ASC")
    suspend fun getCreditCardsOnce(): List<CreditCardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCreditCard(card: CreditCardEntity): Long

    @Update
    suspend fun updateCreditCard(card: CreditCardEntity)

    @Delete
    suspend fun deleteCreditCard(card: CreditCardEntity)
}
