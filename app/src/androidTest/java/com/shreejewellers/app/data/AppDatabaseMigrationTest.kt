package com.shreejewellers.app.data

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        requireNotNull(AppDatabase::class.java.canonicalName),
        FrameworkSQLiteOpenHelperFactory(),
    )

    @Test
    fun versionTwoMigrationCreatesAttachmentTableAndIndexes() {
        val databaseName = "migration-${UUID.randomUUID()}"
        try {
            helper.createDatabase(databaseName, 2).close()
            val database = helper.runMigrationsAndValidate(
                databaseName,
                3,
                true,
                AppDatabase.MIGRATION_2_3,
            )
            try {
                database.query("PRAGMA table_info(record_attachments)").use { cursor ->
                    val columns = buildSet {
                        while (cursor.moveToNext()) {
                            add(cursor.getString(cursor.getColumnIndexOrThrow("name")))
                        }
                    }
                    assertTrue(columns.containsAll(setOf("customerId", "jewelleryItemId", "content", "mimeType")))
                }
                database.query("PRAGMA index_list(record_attachments)").use { cursor ->
                    val indexes = buildSet {
                        while (cursor.moveToNext()) {
                            add(cursor.getString(cursor.getColumnIndexOrThrow("name")))
                        }
                    }
                    assertTrue(indexes.contains("index_record_attachments_customerId"))
                    assertTrue(indexes.contains("index_record_attachments_jewelleryItemId"))
                }
            } finally {
                database.close()
            }
        } finally {
            InstrumentationRegistry.getInstrumentation().targetContext.deleteDatabase(databaseName)
        }
    }

    @Test
    fun versionThreeMigrationPreservesLegacyJewelleryAsGold() {
        val databaseName = "migration-${UUID.randomUUID()}"
        try {
            val legacyDatabase = helper.createDatabase(databaseName, 3)
            legacyDatabase.execSQL(
                "INSERT INTO jewellery_items " +
                    "(loanId, category, description, pieces, grossWeight, stoneWeight, " +
                    "otherDeductions, netGoldWeight, purity, hallmark, remarks) " +
                    "VALUES (7, 'RING', 'Legacy ring', 1, 5.0, 0.0, 0.0, 5.0, 22, NULL, NULL)"
            )
            legacyDatabase.close()

            val database = helper.runMigrationsAndValidate(
                databaseName,
                4,
                true,
                AppDatabase.MIGRATION_3_4,
            )
            try {
                database.query(
                    "SELECT loanId, description, netGoldWeight, purity, metalType, acceptedValuePaise " +
                        "FROM jewellery_items"
                ).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(7L, cursor.getLong(cursor.getColumnIndexOrThrow("loanId")))
                    assertEquals("Legacy ring", cursor.getString(cursor.getColumnIndexOrThrow("description")))
                    assertEquals(5.0, cursor.getDouble(cursor.getColumnIndexOrThrow("netGoldWeight")), 0.0)
                    assertEquals(22, cursor.getInt(cursor.getColumnIndexOrThrow("purity")))
                    assertEquals("GOLD", cursor.getString(cursor.getColumnIndexOrThrow("metalType")))
                    assertTrue(cursor.isNull(cursor.getColumnIndexOrThrow("acceptedValuePaise")))
                }
            } finally {
                database.close()
            }
        } finally {
            InstrumentationRegistry.getInstrumentation().targetContext.deleteDatabase(databaseName)
        }
    }

    @Test
    fun versionFourMigrationBackfillsTransactionAmountsAsPaise() {
        val databaseName = "migration-${UUID.randomUUID()}"
        try {
            val legacyDatabase = helper.createDatabase(databaseName, 4)
            legacyDatabase.execSQL(
                "INSERT INTO loan_transactions " +
                    "(loanId, customerId, paymentDateEpoch, amount, type, method, receiptNumber, " +
                    "remarks, reversalOfTransactionId) " +
                    "VALUES (9, 3, 1000, 123.45, 'INTEREST_PAYMENT', 'CASH', 'SJ-LEGACY', NULL, NULL)"
            )
            legacyDatabase.close()

            val database = helper.runMigrationsAndValidate(
                databaseName,
                5,
                true,
                AppDatabase.MIGRATION_4_5,
            )
            try {
                database.query("SELECT amount, amountPaise FROM loan_transactions").use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(123.45, cursor.getDouble(cursor.getColumnIndexOrThrow("amount")), 0.0)
                    assertEquals(12_345L, cursor.getLong(cursor.getColumnIndexOrThrow("amountPaise")))
                }
            } finally {
                database.close()
            }
        } finally {
            InstrumentationRegistry.getInstrumentation().targetContext.deleteDatabase(databaseName)
        }
    }

    @Test
    fun versionFiveMigrationBackfillsLoanPrincipalAsPaise() {
        val databaseName = "migration-${UUID.randomUUID()}"
        try {
            val legacyDatabase = helper.createDatabase(databaseName, 5)
            legacyDatabase.execSQL(
                "INSERT INTO loans " +
                    "(customerId, loanCode, registrationDateEpoch, disbursementDateEpoch, " +
                    "principalAmount, interestRate, calculationMethod, frequency, durationDays, " +
                    "maturityDateEpoch, status, remarks, isArchived) " +
                    "VALUES (3, 'SJ-LEGACY', 1000, 1000, 123.45, 3.0, " +
                    "'DAILY_SIMPLE_ACTUAL_365', 'DAILY', 30, 2000, 'ACTIVE', NULL, 0)"
            )
            legacyDatabase.close()

            val database = helper.runMigrationsAndValidate(
                databaseName,
                6,
                true,
                AppDatabase.MIGRATION_5_6,
            )
            try {
                database.query("SELECT principalAmount, principalPaise FROM loans").use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(123.45, cursor.getDouble(cursor.getColumnIndexOrThrow("principalAmount")), 0.0)
                    assertEquals(12_345L, cursor.getLong(cursor.getColumnIndexOrThrow("principalPaise")))
                }
            } finally {
                database.close()
            }
        } finally {
            InstrumentationRegistry.getInstrumentation().targetContext.deleteDatabase(databaseName)
        }

        @Test
        fun versionSixMigrationPreservesLegacyPurityAndAddsNewPercentageFields() {
            val databaseName = "migration-${UUID.randomUUID()}"
            try {
                val legacyDatabase = helper.createDatabase(databaseName, 6)
                legacyDatabase.execSQL(
                    "INSERT INTO jewellery_items " +
                        "(loanId, category, description, pieces, grossWeight, stoneWeight, " +
                        "otherDeductions, netGoldWeight, purity, hallmark, remarks, metalType, " +
                        "valuationRatePerGram, valuationPercentage, calculatedValuePaise, " +
                        "manualAdjustmentPaise, acceptedValuePaise, valuationDateEpoch, manualAdjustmentReason) " +
                        "VALUES (7, 'RING', 'Legacy ring', 1, 5.0, 0.0, 0.0, 5.0, 22, NULL, NULL, " +
                        "'GOLD', '10000', '75', 5000000, 0, 5000000, 1000, NULL)"
                )
                legacyDatabase.close()

                val database = helper.runMigrationsAndValidate(
                    databaseName,
                    7,
                    true,
                    AppDatabase.MIGRATION_6_7,
                )
                try {
                    database.query(
                        "SELECT purity, purityPercentage, acceptedValuePaise, eligibleValuePaise " +
                            "FROM jewellery_items"
                    ).use { cursor ->
                        assertTrue(cursor.moveToFirst())
                        assertEquals(22, cursor.getInt(cursor.getColumnIndexOrThrow("purity")))
                        assertTrue(cursor.isNull(cursor.getColumnIndexOrThrow("purityPercentage")))
                        assertEquals(5_000_000L, cursor.getLong(cursor.getColumnIndexOrThrow("acceptedValuePaise")))
                        assertTrue(cursor.isNull(cursor.getColumnIndexOrThrow("eligibleValuePaise")))
                    }
                } finally {
                    database.close()
                }
            } finally {
                InstrumentationRegistry.getInstrumentation().targetContext.deleteDatabase(databaseName)
            }
        }
    }
}
