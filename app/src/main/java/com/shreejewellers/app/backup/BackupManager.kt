package com.shreejewellers.app.backup

import android.content.Context
import android.net.Uri
import com.shreejewellers.app.data.AppDatabase
import com.shreejewellers.app.security.SecurityManager
import net.sqlcipher.database.SQLiteDatabase
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class BackupManager(private val context: Context) {
    private val resolver = context.contentResolver

    fun createBackup(destination: Uri, password: CharArray) {
        require(password.size >= MIN_PASSWORD_LENGTH) {
            "Use a backup password with at least $MIN_PASSWORD_LENGTH characters."
        }
        val workDir = File(context.cacheDir, "backup-${System.nanoTime()}").apply {
            check(mkdirs()) { "Could not create temporary backup workspace." }
        }
        try {
            checkpointAndClose()
            val databaseFile = context.getDatabasePath(DATABASE_NAME)
            check(databaseFile.isFile) { "Local database file is missing." }
            val databaseCopy = File(workDir, "database.db")
            databaseFile.copyTo(databaseCopy, overwrite = true)
            val key = SecurityManager.databasePassphrase(context)
            val checksum = sha256(databaseCopy)

            val salt = ByteArray(SALT_BYTES).also(SecureRandom()::nextBytes)
            val nonce = ByteArray(NONCE_BYTES).also(SecureRandom()::nextBytes)
            val cipher = cipher(Cipher.ENCRYPT_MODE, password, salt, nonce)
            val output = resolver.openOutputStream(destination, "wt")
                ?: error("Could not open the selected backup destination.")

            output.use { raw -> writeBackup(raw, salt, nonce, cipher, databaseCopy, key, checksum) }
        } finally {
            reopenDatabase()
            workDir.deleteRecursively()
        }
    }

    fun restoreBackup(source: Uri, password: CharArray) {
        require(password.size >= MIN_PASSWORD_LENGTH) {
            "Use the password that was set when this backup was created."
        }
        val workDir = File(context.cacheDir, "restore-${System.nanoTime()}").apply {
            check(mkdirs()) { "Could not create temporary restore workspace." }
        }
        val stagedDatabase = File(workDir, "database.db")
        val stagedKey = File(workDir, "database.key")
        var oldDatabase: File? = null
        val oldKey = SecurityManager.databasePassphrase(context)
        val liveDatabase = context.getDatabasePath(DATABASE_NAME)

        try {
            extractAndVerify(source, password, stagedDatabase, stagedKey)
            val newKey = stagedKey.readBytes()
            validateDatabase(stagedDatabase, newKey)

            checkpointAndClose()
            oldDatabase = File(workDir, "previous.db")
            if (liveDatabase.isFile) {
                liveDatabase.copyTo(oldDatabase, overwrite = true)
                createInternalSafetyCopy(liveDatabase, oldKey)
            }
            deleteDatabaseSidecars()

            check(stagedDatabase.renameTo(liveDatabase) ||
                stagedDatabase.copyTo(liveDatabase, overwrite = true).exists()) {
                "Could not replace the local database with the verified backup."
            }
            SecurityManager.replaceDatabasePassphrase(context, newKey)
            reopenAndValidateRoom()
        } catch (error: Exception) {
            AppDatabase.closeForMaintenance()
            oldDatabase?.takeIf(File::isFile)?.let { previous ->
                previous.copyTo(liveDatabase, overwrite = true)
                SecurityManager.replaceDatabasePassphrase(context, oldKey)
            }
            deleteDatabaseSidecars()
            reopenDatabase()
            throw error
        } finally {
            workDir.deleteRecursively()
            password.fill('\u0000')
            oldKey.fill(0)
        }
    }

    private fun extractAndVerify(
        source: Uri,
        password: CharArray,
        databaseFile: File,
        keyFile: File,
    ) {
        val raw = resolver.openInputStream(source)
            ?: error("Could not open the selected backup.")
        raw.use { stream ->
            val header = DataInputStream(BufferedInputStream(stream))
            val magic = ByteArray(MAGIC.size).also(header::readFully)
            check(magic.contentEquals(MAGIC)) { "This is not a Shree Jewellers encrypted backup." }
            check(header.readInt() == VERSION) { "This backup format version is not supported." }
            val salt = ByteArray(SALT_BYTES).also(header::readFully)
            val nonce = ByteArray(NONCE_BYTES).also(header::readFully)
            val input = ZipInputStream(CipherInputStream(header, cipher(Cipher.DECRYPT_MODE, password, salt, nonce)))
            input.use { zip ->
                var totalBytes = 0L
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val outputFile = when (entry.name) {
                        DB_ENTRY -> databaseFile
                        KEY_ENTRY -> keyFile
                        CHECKSUM_ENTRY -> File(databaseFile.parentFile, "database.sha256")
                        VERSION_ENTRY -> File(databaseFile.parentFile, "schema.version")
                        else -> error("The backup contains an unexpected entry.")
                    }
                    FileOutputStream(outputFile).use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val read = zip.read(buffer)
                            if (read < 0) break
                            totalBytes += read
                            check(totalBytes <= MAX_BACKUP_BYTES) { "Backup exceeds the supported size." }
                            output.write(buffer, 0, read)
                        }
                    }
                    zip.closeEntry()
                }
            }
        }

        check(databaseFile.isFile && keyFile.isFile) { "Backup is incomplete." }
        check(keyFile.length() == DATABASE_KEY_BYTES.toLong()) { "Backup database key is invalid." }
        val checksumFile = File(databaseFile.parentFile, "database.sha256")
        check(checksumFile.isFile) { "Backup integrity record is missing." }
        val expectedChecksum = checksumFile.readText(Charsets.US_ASCII)
        check(MessageDigest.isEqual(expectedChecksum.toByteArray(), sha256(databaseFile).toByteArray())) {
            "Backup integrity verification failed."
        }
        val schemaVersion = File(databaseFile.parentFile, "schema.version")
        val restoredVersion = schemaVersion.takeIf(File::isFile)?.readText(Charsets.US_ASCII)?.toIntOrNull()
        check(restoredVersion in 1..AppDatabase.VERSION) {
            "This backup was made with an incompatible database version."
        }
    }

    private fun createInternalSafetyCopy(database: File, databaseKey: ByteArray) {
        val directory = File(context.filesDir, "restore-safety").apply {
            check(exists() || mkdirs()) { "Could not create a pre-restore safety folder." }
        }
        val stamp = System.currentTimeMillis()
        val backupFile = File(directory, "before-restore-$stamp.sqlcipher")
        database.copyTo(backupFile, overwrite = false)
        try {
            SecurityManager.saveString(
                context,
                "restore_safety_key_$stamp",
                android.util.Base64.encodeToString(databaseKey, android.util.Base64.NO_WRAP),
            )
        } catch (error: Exception) {
            backupFile.delete()
            throw error
        }
    }

    private fun writeBackup(
        raw: OutputStream,
        salt: ByteArray,
        nonce: ByteArray,
        cipher: Cipher,
        databaseCopy: File,
        key: ByteArray,
        checksum: String,
    ) {
        raw.write(MAGIC)
        raw.write(VERSION)
        raw.write(salt)
        raw.write(nonce)
        raw.flush()
        ZipOutputStream(BufferedOutputStream(CipherOutputStream(raw, cipher))).use { zip ->
            zip.putNextEntry(ZipEntry(DB_ENTRY))
            FileInputStream(databaseCopy).use { it.copyTo(zip) }
            zip.closeEntry()

            zip.putNextEntry(ZipEntry(KEY_ENTRY))
            zip.write(key)
            zip.closeEntry()

            zip.putNextEntry(ZipEntry(CHECKSUM_ENTRY))
            zip.write(checksum.toByteArray(Charsets.US_ASCII))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry(VERSION_ENTRY))
            zip.write(AppDatabase.VERSION.toString().toByteArray(Charsets.US_ASCII))
            zip.closeEntry()
        }
    }

    private fun validateDatabase(databaseFile: File, passphrase: ByteArray) {
        SQLiteDatabase.loadLibs(context)
        val database = SQLiteDatabase.openDatabase(
            databaseFile.absolutePath,
            passphrase,
            null,
            SQLiteDatabase.OPEN_READONLY,
            null,
            null,
        )
        try {
            database.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                check(cursor.moveToFirst() && cursor.getString(0) == "ok") {
                    "Database integrity check failed."
                }
            }
            database.rawQuery("SELECT COUNT(*) FROM customers", null).use { cursor ->
                check(cursor.moveToFirst()) { "Backup database is missing customer records table." }
            }
        } finally {
            database.close()
        }
    }

    private fun checkpointAndClose() {
        val database = AppDatabase.getInstance(context)
        database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()
        AppDatabase.closeForMaintenance()
    }

    private fun reopenAndValidateRoom() {
        val database = AppDatabase.getInstance(context)
        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM customers").close()
    }

    private fun reopenDatabase() {
        if (context.getDatabasePath(DATABASE_NAME).isFile) {
            AppDatabase.getInstance(context)
        }
    }

    private fun deleteDatabaseSidecars() {
        val database = context.getDatabasePath(DATABASE_NAME)
        File(database.path + "-wal").delete()
        File(database.path + "-shm").delete()
        File(database.path + "-journal").delete()
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun cipher(mode: Int, password: CharArray, salt: ByteArray, nonce: ByteArray): Cipher {
        val spec = PBEKeySpec(password, salt, PBKDF2_ITERATIONS, KEY_BITS)
        val keyBytes = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, nonce))
            keyBytes.fill(0)
        }
    }

    companion object {
        private const val DATABASE_NAME = "shree_jewellers.db"
        private const val MIN_PASSWORD_LENGTH = 10
        private const val PBKDF2_ITERATIONS = 310_000
        private const val KEY_BITS = 256
        private const val GCM_TAG_BITS = 128
        private const val SALT_BYTES = 16
        private const val NONCE_BYTES = 12
        private const val DATABASE_KEY_BYTES = 32
        private const val MAX_BACKUP_BYTES = 2L * 1024 * 1024 * 1024
        private const val VERSION = 1
        private val MAGIC = "SJLBKUP1".toByteArray(Charsets.US_ASCII)
        private const val DB_ENTRY = "database.db"
        private const val KEY_ENTRY = "database.key"
        private const val CHECKSUM_ENTRY = "database.sha256"
        private const val VERSION_ENTRY = "schema.version"
    }
}
