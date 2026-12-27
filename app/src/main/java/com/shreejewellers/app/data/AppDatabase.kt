package com.shreejewellers.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.shreejewellers.app.data.dao.AppSettingsDao
import com.shreejewellers.app.data.dao.AuditLogDao
import com.shreejewellers.app.data.dao.CustomerDao
import com.shreejewellers.app.data.dao.GoldRateDao
import com.shreejewellers.app.data.dao.JewelleryItemDao
import com.shreejewellers.app.data.dao.LoanDao
import com.shreejewellers.app.data.dao.LoanTransactionDao
import com.shreejewellers.app.data.dao.RecordAttachmentDao
import com.shreejewellers.app.data.entity.AppSettingEntity
import com.shreejewellers.app.data.entity.AuditLogEntity
import com.shreejewellers.app.data.entity.CustomerEntity
import com.shreejewellers.app.data.entity.GoldRateEntity
import com.shreejewellers.app.data.entity.JewelleryItemEntity
import com.shreejewellers.app.data.entity.LoanEntity
import com.shreejewellers.app.data.entity.LoanTransactionEntity
import com.shreejewellers.app.data.entity.RecordAttachmentEntity
import com.shreejewellers.app.security.SecurityManager
import net.sqlcipher.database.SQLiteDatabase
import net.sqlcipher.database.SupportFactory

@Database(
    entities = [
        CustomerEntity::class,
        LoanEntity::class,
        JewelleryItemEntity::class,
        GoldRateEntity::class,
        LoanTransactionEntity::class,
        AuditLogEntity::class,
        AppSettingEntity::class,
        RecordAttachmentEntity::class,
    ],
    version = 7,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun customerDao(): CustomerDao
    abstract fun loanDao(): LoanDao
    abstract fun transactionDao(): LoanTransactionDao
    abstract fun jewelleryItemDao(): JewelleryItemDao
    abstract fun goldRateDao(): GoldRateDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun settingsDao(): AppSettingsDao
    abstract fun attachmentDao(): RecordAttachmentDao

    companion object {
        const val VERSION = 7
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_loans_loanCode ON loans(loanCode)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_loans_customerId ON loans(customerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_loans_status_isArchived ON loans(status, isArchived)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_jewellery_items_loanId ON jewellery_items(loanId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_gold_rates_purity_dateEpoch ON gold_rates(purity, dateEpoch)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_loan_transactions_loanId_paymentDateEpoch ON loan_transactions(loanId, paymentDateEpoch)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_loan_transactions_customerId_paymentDateEpoch ON loan_transactions(customerId, paymentDateEpoch)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_loan_transactions_reversalOfTransactionId ON loan_transactions(reversalOfTransactionId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_loan_transactions_receiptNumber ON loan_transactions(receiptNumber)")
            }
        }
        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS record_attachments (" +
                        "attachmentId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "customerId INTEGER, jewelleryItemId INTEGER, displayName TEXT NOT NULL, " +
                        "mimeType TEXT NOT NULL, byteSize INTEGER NOT NULL, content BLOB NOT NULL, " +
                        "createdAtEpoch INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_record_attachments_customerId " +
                        "ON record_attachments(customerId)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_record_attachments_jewelleryItemId " +
                        "ON record_attachments(jewelleryItemId)"
                )
            }
        }
        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE jewellery_items ADD COLUMN metalType TEXT NOT NULL DEFAULT 'GOLD'"
                )
                db.execSQL("ALTER TABLE jewellery_items ADD COLUMN valuationRatePerGram TEXT")
                db.execSQL("ALTER TABLE jewellery_items ADD COLUMN valuationPercentage TEXT")
                db.execSQL("ALTER TABLE jewellery_items ADD COLUMN calculatedValuePaise INTEGER")
                db.execSQL("ALTER TABLE jewellery_items ADD COLUMN manualAdjustmentPaise INTEGER")
                db.execSQL("ALTER TABLE jewellery_items ADD COLUMN acceptedValuePaise INTEGER")
                db.execSQL("ALTER TABLE jewellery_items ADD COLUMN valuationDateEpoch INTEGER")
                db.execSQL("ALTER TABLE jewellery_items ADD COLUMN manualAdjustmentReason TEXT")
            }
        }
        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE loan_transactions ADD COLUMN amountPaise INTEGER")
                db.execSQL(
                    "UPDATE loan_transactions SET amountPaise = CAST(ROUND(amount * 100) AS INTEGER)"
                )
            }
        }
        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE loans ADD COLUMN principalPaise INTEGER")
                db.execSQL(
                    "UPDATE loans SET principalPaise = CAST(ROUND(principalAmount * 100) AS INTEGER)"
                )
            }
        }
        internal val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE jewellery_items ADD COLUMN purityPercentage TEXT")
                db.execSQL("ALTER TABLE jewellery_items ADD COLUMN eligibleValuePaise INTEGER")
                db.execSQL("ALTER TABLE jewellery_items ADD COLUMN currentMarketValuePaise INTEGER")
                db.execSQL("ALTER TABLE jewellery_items ADD COLUMN currentEligibleValuePaise INTEGER")
                db.execSQL("ALTER TABLE jewellery_items ADD COLUMN currentRatePerGram TEXT")
                db.execSQL("ALTER TABLE jewellery_items ADD COLUMN currentValuationDateEpoch INTEGER")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        @Synchronized
        fun getInstance(context: Context): AppDatabase {
            val appContext = context.applicationContext
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    SQLiteDatabase.loadLibs(appContext)
                    Room.databaseBuilder(
                        appContext,
                        AppDatabase::class.java,
                        "shree_jewellers.db",
                    )
                        .openHelperFactory(
                            SupportFactory(SecurityManager.databasePassphrase(appContext), null, true)
                        )
                        .addMigrations(
                            MIGRATION_1_2,
                            MIGRATION_2_3,
                            MIGRATION_3_4,
                            MIGRATION_4_5,
                            MIGRATION_5_6,
                            MIGRATION_6_7,
                        )
                        .build()
                        .also { INSTANCE = it }
                }
            }
        }

        @Synchronized
        fun closeForMaintenance() {
            INSTANCE?.close()
            INSTANCE = null
        }
    }
}
