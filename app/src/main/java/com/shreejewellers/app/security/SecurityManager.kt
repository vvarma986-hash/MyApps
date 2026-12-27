package com.shreejewellers.app.security

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.SecureRandom
import android.util.Base64

object SecurityManager {
    private const val PREFS_NAME = "secure_shree_app"
    private const val APP_PIN_SALT = "app_pin_salt"
    private const val APP_PIN_HASH = "app_pin_hash"
    private const val BIOMETRIC_UNLOCK = "biometric_unlock"
    private const val FAILED_PIN_ATTEMPTS = "failed_pin_attempts"
    private const val PIN_LOCKOUT_UNTIL = "pin_lockout_until"
    private const val MAX_FAILED_PIN_ATTEMPTS = 5
    private const val PIN_LOCKOUT_MILLIS = 30_000L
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

    fun hasAppPin(context: Context): Boolean =
        preferences(context).contains(APP_PIN_SALT) && preferences(context).contains(APP_PIN_HASH)

    fun setAppPin(context: Context, pin: CharArray, biometricEnabled: Boolean) {
        val credential = AppPinHasher.create(pin)
        try {
            val saved = preferences(context).edit()
                .putString(APP_PIN_SALT, Base64.encodeToString(credential.salt, Base64.NO_WRAP))
                .putString(APP_PIN_HASH, Base64.encodeToString(credential.hash, Base64.NO_WRAP))
                .putBoolean(BIOMETRIC_UNLOCK, biometricEnabled)
                .remove(FAILED_PIN_ATTEMPTS)
                .remove(PIN_LOCKOUT_UNTIL)
                .commit()
            check(saved) { "Could not securely save the app PIN." }
        } finally {
            credential.salt.fill(0)
            credential.hash.fill(0)
            pin.fill('\u0000')
        }
    }

    fun verifyAppPin(context: Context, pin: CharArray): Boolean {
        return try {
            val prefs = preferences(context)
            if (pinLockoutRemainingMillis(context) > 0) return false
            val salt = prefs.getString(APP_PIN_SALT, null)?.let { Base64.decode(it, Base64.NO_WRAP) }
                ?: return false
            val expected = prefs.getString(APP_PIN_HASH, null)?.let { Base64.decode(it, Base64.NO_WRAP) }
                ?: return false
            try {
                val valid = AppPinHasher.verify(pin, salt, expected)
                val editor = prefs.edit()
                if (valid) {
                    editor.remove(FAILED_PIN_ATTEMPTS).remove(PIN_LOCKOUT_UNTIL)
                } else {
                    val failedAttempts = prefs.getInt(FAILED_PIN_ATTEMPTS, 0) + 1
                    if (failedAttempts >= MAX_FAILED_PIN_ATTEMPTS) {
                        editor.putInt(FAILED_PIN_ATTEMPTS, 0)
                            .putLong(PIN_LOCKOUT_UNTIL, System.currentTimeMillis() + PIN_LOCKOUT_MILLIS)
                    } else {
                        editor.putInt(FAILED_PIN_ATTEMPTS, failedAttempts)
                    }
                }
                check(editor.commit()) { "Could not update PIN lockout state." }
                valid
            } finally {
                salt.fill(0)
                expected.fill(0)
            }
        } finally {
            pin.fill('\u0000')
        }
    }

    fun pinLockoutRemainingMillis(context: Context): Long =
        (preferences(context).getLong(PIN_LOCKOUT_UNTIL, 0L) - System.currentTimeMillis()).coerceAtLeast(0L)

    fun biometricUnlockEnabled(context: Context): Boolean =
        preferences(context).getBoolean(BIOMETRIC_UNLOCK, false)

    fun setBiometricUnlockEnabled(context: Context, enabled: Boolean) {
        check(preferences(context).edit().putBoolean(BIOMETRIC_UNLOCK, enabled).commit()) {
            "Could not update biometric unlock settings."
        }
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
