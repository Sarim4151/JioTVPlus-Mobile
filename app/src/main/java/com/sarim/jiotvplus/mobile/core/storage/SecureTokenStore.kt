package com.sarim.jiotvplus.mobile.core.storage

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Holds session credentials strictly inside the data layer.
 * Never expose access or refresh tokens in Compose state, logs, or UI models.
 */
data class StoredSession(
    val accessToken: String,
    val refreshToken: String?,
    val displayLabel: String?,
    val expiresAtEpochMillis: Long?
)

interface TokenStore {
    fun readSession(): StoredSession?
    fun saveSession(session: StoredSession)
    fun clearSession()
}

class InMemoryTokenStore(initial: StoredSession? = null) : TokenStore {
    private var current: StoredSession? = initial
    override fun readSession(): StoredSession? = current
    override fun saveSession(session: StoredSession) {
        current = session
    }
    override fun clearSession() {
        current = null
    }
}

class EncryptedTokenStore(context: Context) : TokenStore {
    private val prefs: SharedPreferences = run {
        val masterKey = MasterKey.Builder(context.applicationContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context.applicationContext,
            FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    override fun readSession(): StoredSession? {
        val access = prefs.getString(KEY_ACCESS, null) ?: return null
        val refresh = prefs.getString(KEY_REFRESH, null)
        val label = prefs.getString(KEY_LABEL, null)
        val expiry = if (prefs.contains(KEY_EXPIRY)) prefs.getLong(KEY_EXPIRY, 0L) else null
        return StoredSession(
            accessToken = access,
            refreshToken = refresh,
            displayLabel = label,
            expiresAtEpochMillis = expiry
        )
    }

    override fun saveSession(session: StoredSession) {
        prefs.edit().apply {
            putString(KEY_ACCESS, session.accessToken)
            putString(KEY_REFRESH, session.refreshToken)
            putString(KEY_LABEL, session.displayLabel)
            if (session.expiresAtEpochMillis != null) {
                putLong(KEY_EXPIRY, session.expiresAtEpochMillis)
            } else {
                remove(KEY_EXPIRY)
            }
        }.apply()
    }

    override fun clearSession() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val FILE_NAME = "stream_mobile_secure_session"
        const val KEY_ACCESS = "access_token"
        const val KEY_REFRESH = "refresh_token"
        const val KEY_LABEL = "display_label"
        const val KEY_EXPIRY = "expires_at_epoch_ms"
    }
}
