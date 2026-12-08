package com.vivek.recordflow.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class RecordConverters {
    @TypeConverter
    fun fromCategory(value: RecordCategory): String = value.name

    @TypeConverter
    fun toCategory(value: String): RecordCategory =
        runCatching { RecordCategory.valueOf(value) }.getOrDefault(RecordCategory.OTHER)
}

@Database(
    entities = [
        BillRecordEntity::class,
        BankAccountEntity::class,
        BankTransactionEntity::class,
        CreditCardEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(RecordConverters::class)
abstract class RecordFlowDatabase : RoomDatabase() {
    abstract fun dao(): RecordFlowDao

    companion object {
        @Volatile
        private var INSTANCE: RecordFlowDatabase? = null

        fun getInstance(context: Context): RecordFlowDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RecordFlowDatabase::class.java,
                    "record_flow_vault.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
