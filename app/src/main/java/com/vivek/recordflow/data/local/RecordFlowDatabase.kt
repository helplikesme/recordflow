package com.vivek.recordflow.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
    version = 2,
    exportSchema = false
)
@TypeConverters(RecordConverters::class)
abstract class RecordFlowDatabase : RoomDatabase() {
    abstract fun dao(): RecordFlowDao

    companion object {
        @Volatile
        private var INSTANCE: RecordFlowDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bill_records ADD COLUMN billedTo TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE bill_records ADD COLUMN customFieldsJson TEXT NOT NULL DEFAULT '{}'")
            }
        }

        fun getInstance(context: Context): RecordFlowDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RecordFlowDatabase::class.java,
                    "record_flow_vault.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
