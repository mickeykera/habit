package com.habittracker.app.security

import android.content.SharedPreferences
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

object SecurityHelper {
    private const val KEY_ENABLED = "safelock_enabled"
    private const val KEY_HASH = "safelock_pin_hash"
    private const val KEY_SALT = "safelock_salt"
    private const val KEY_LEGACY_PIN = "safelock_pin"

    private fun hashPin(pin: String, saltBytes: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(saltBytes)
        digest.update(pin.toByteArray(Charsets.UTF_8))
        return digest.digest()
    }

    fun migrateLegacyIfNeeded(prefs: SharedPreferences) {
        val legacy = prefs.getString(KEY_LEGACY_PIN, "").orEmpty()
        if (legacy.length == 4 && prefs.getString(KEY_HASH, "").isNullOrBlank()) {
            val enabled = prefs.getBoolean(KEY_ENABLED, false)
            savePin(prefs, legacy, keepEnabledState = enabled)
        } else if (prefs.contains(KEY_LEGACY_PIN)) {
            prefs.edit().remove(KEY_LEGACY_PIN).apply()
        }
    }

    fun isLockActive(prefs: SharedPreferences): Boolean {
        migrateLegacyIfNeeded(prefs)
        val enabled = prefs.getBoolean(KEY_ENABLED, false)
        val hash = prefs.getString(KEY_HASH, "")
        return enabled && !hash.isNullOrBlank()
    }

    fun savePin(prefs: SharedPreferences, pin: String, keepEnabledState: Boolean = true) {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val hash = hashPin(pin, salt)
        val encoder = Base64.getEncoder()
        prefs.edit()
            .putString(KEY_SALT, encoder.encodeToString(salt))
            .putString(KEY_HASH, encoder.encodeToString(hash))
            .putBoolean(KEY_ENABLED, keepEnabledState)
            .remove(KEY_LEGACY_PIN)
            .apply()
    }

    fun verifyPin(prefs: SharedPreferences, attempt: String): Boolean {
        migrateLegacyIfNeeded(prefs)
        val saltB64 = prefs.getString(KEY_SALT, "") ?: return false
        val hashB64 = prefs.getString(KEY_HASH, "") ?: return false
        if (saltB64.isBlank() || hashB64.isBlank() || attempt.length != 4) return false

        return try {
            val decoder = Base64.getDecoder()
            val salt = decoder.decode(saltB64)
            val expected = decoder.decode(hashB64)
            val actual = hashPin(attempt, salt)
            MessageDigest.isEqual(expected, actual)
        } catch (_: Throwable) {
            false
        }
    }

    fun clearPin(prefs: SharedPreferences) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, false)
            .remove(KEY_HASH)
            .remove(KEY_SALT)
            .remove(KEY_LEGACY_PIN)
            .apply()
    }
}
