package com.shreejewellers.app.data

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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
        AppDatabase::class.java.canonicalName,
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
}
