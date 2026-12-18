package com.example.core.security

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sessionDataStore by preferencesDataStore(name = "dbj_secure_session")

enum class ThemeModePreference(val label: String) {
    SYSTEM("Ikuti Sistem"),
    LIGHT("Mode Terang"),
    DARK("Mode Gelap")
}

data class StoredSessionInfo(
    val userId: String?,
    val expiresAt: Long,
    val rememberMe: Boolean,
    val themeMode: ThemeModePreference
)

class SessionManager(private val context: Context) {
    private val keyEncryptedUserId = stringPreferencesKey("enc_user_id")
    private val keyExpiresAt = longPreferencesKey("session_expires_at")
    private val keyRememberMe = booleanPreferencesKey("remember_me")
    private val keyThemeMode = stringPreferencesKey("theme_mode")
    private val keyFailedAttempts = intPreferencesKey("failed_attempts")
    private val keyLockedUntil = longPreferencesKey("locked_until")

    val sessionFlow: Flow<StoredSessionInfo> = context.sessionDataStore.data.map { prefs ->
        val rawUserId = prefs[keyEncryptedUserId]?.let { KeystoreCrypto.decrypt(it) }
        val expiresAt = prefs[keyExpiresAt] ?: 0L
        val rememberMe = prefs[keyRememberMe] ?: false
        val theme = prefs[keyThemeMode]?.let {
            runCatching { ThemeModePreference.valueOf(it) }.getOrNull()
        } ?: ThemeModePreference.SYSTEM
        val validUserId = if (rawUserId != null && expiresAt > System.currentTimeMillis()) rawUserId else null
        StoredSessionInfo(
            userId = validUserId,
            expiresAt = expiresAt,
            rememberMe = rememberMe,
            themeMode = theme
        )
    }

    suspend fun saveSession(userId: String, rememberMe: Boolean, durationHours: Int = if (rememberMe) 24 * 14 else 12) {
        val expiresAt = System.currentTimeMillis() + durationHours * 3_600_000L
        val encrypted = KeystoreCrypto.encrypt(userId)
        context.sessionDataStore.edit { prefs ->
            prefs[keyEncryptedUserId] = encrypted
            prefs[keyExpiresAt] = expiresAt
            prefs[keyRememberMe] = rememberMe
            prefs[keyFailedAttempts] = 0
            prefs[keyLockedUntil] = 0L
        }
    }

    suspend fun clearSession() {
        context.sessionDataStore.edit { prefs ->
            prefs.remove(keyEncryptedUserId)
            prefs.remove(keyExpiresAt)
            prefs.remove(keyRememberMe)
        }
    }

    suspend fun setThemeMode(mode: ThemeModePreference) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyThemeMode] = mode.name
        }
    }

    suspend fun getLockoutRemainingSeconds(): Long {
        val prefs = context.sessionDataStore.data.first()
        val lockedUntil = prefs[keyLockedUntil] ?: 0L
        val diff = lockedUntil - System.currentTimeMillis()
        return if (diff > 0) (diff / 1000L) + 1L else 0L
    }

    suspend fun recordFailedLogin(): Int {
        var newCount = 0
        context.sessionDataStore.edit { prefs ->
            newCount = (prefs[keyFailedAttempts] ?: 0) + 1
            prefs[keyFailedAttempts] = newCount
            if (newCount >= 5) {
                prefs[keyLockedUntil] = System.currentTimeMillis() + 60_000L
                prefs[keyFailedAttempts] = 0
            }
        }
        return newCount
    }

    suspend fun resetFailedAttempts() {
        context.sessionDataStore.edit { prefs ->
            prefs[keyFailedAttempts] = 0
            prefs[keyLockedUntil] = 0L
        }
    }
}
