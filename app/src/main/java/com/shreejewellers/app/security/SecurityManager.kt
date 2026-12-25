package com.shreejewellers.app.security

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.SecureRandom
import android.util.Base64

object SecurityManager {
    private const val PREFS_NAME = "secure_shree_app"
    private var initialized = false

    fun initialize(context: Context) {
        if (initialized) return
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )

        initialized = true
    }

    @Synchronized
    fun databasePassphrase(context: Context): ByteArray {
        val prefs = preferences(context)
        val stored = prefs.getString("database_key", null)
        if (stored != null) {
            return Base64.decode(stored, Base64.NO_WRAP)
        }

        val key = ByteArray(32).also(SecureRandom()::nextBytes)
        check(prefs.edit().putString("database_key", Base64.encodeToString(key, Base64.NO_WRAP)).commit()) {
            "Could not securely save the database encryption key."
        }
        return key
    }

    @Synchronized
    fun replaceDatabasePassphrase(context: Context, passphrase: ByteArray) {
        require(passphrase.size == 32) { "Invalid database key." }
        check(
            preferences(context).edit()
                .putString("database_key", Base64.encodeToString(passphrase, Base64.NO_WRAP))
                .commit()
        ) { "Could not securely save the database encryption key." }
    }

    fun saveString(context: Context, key: String, value: String) {
        preferences(context).edit().putString(key, value).apply()
    }

    fun readString(context: Context, key: String, defaultValue: String = ""): String {
        return preferences(context).getString(key, defaultValue) ?: defaultValue
    }

    private fun preferences(context: Context) = EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
}
