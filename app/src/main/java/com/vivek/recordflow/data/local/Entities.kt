package com.vivek.recordflow.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class RecordCategory(val label: String) {
    BILLS_WARRANTY("Bills & Warranty"),
    INSURANCE_VEHICLE("Insurance & Vehicle"),
    MEDICAL("Medical & Health"),
    PROPERTY_DOCS("Property & Docs"),
    OTHER("Other")
}

@Entity(tableName = "bill_records")
data class BillRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val merchant: String,
    val billedTo: String = "",
    val category: RecordCategory,
    val amountInr: Double,
    val recordDateMillis: Long,
    val expiryDateMillis: Long? = null,
    val paymentSource: String = "Cash / UPI",
    val imagePath: String? = null,
    val customFieldsJson: String = "{}",
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "bank_accounts")
data class BankAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bankName: String,
    val lastFourDigits: String,
    val accountType: String = "Savings",
    val balanceInr: Double = 0.0,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bank_transactions",
    foreignKeys = [
        ForeignKey(
            entity = BankAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["bankAccountId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("bankAccountId")]
)
data class BankTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bankAccountId: Long,
    val dateMillis: Long,
    val description: String,
    val amountInr: Double,
    val isCredit: Boolean,
    val balanceAfterInr: Double? = null
)

@Entity(tableName = "credit_cards")
data class CreditCardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cardName: String,
    val issuerBank: String,
    val lastFourDigits: String,
    val creditLimitInr: Double,
    val currentSpendInr: Double = 0.0,
    val billingDay: Int = 1,
    val dueDay: Int = 20,
    val updatedAtMillis: Long = System.currentTimeMillis()
)
