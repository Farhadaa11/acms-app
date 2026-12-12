package com.example.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.localization.AcmsLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.acmsPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "acms_ui_preferences",
)

data class UserSession(
    val accessToken: String,
    val expiresAtEpochSec: Long,
    val displayName: String,
)

data class LoginPreferencesSnapshot(
    val language: AcmsLanguage = AcmsLanguage.DARI,
    val rememberMe: Boolean = false,
    val rememberedIdentifier: String = "",
)

interface SessionStorage {
    suspend fun saveSession(session: UserSession)
    suspend fun readValidSession(nowEpochSec: Long = System.currentTimeMillis() / 1000L): UserSession?
    suspend fun clearSession()
    val preferencesFlow: Flow<LoginPreferencesSnapshot>
    suspend fun saveLanguage(language: AcmsLanguage)
    suspend fun saveRememberMe(enabled: Boolean, identifier: String)
}

/**
 * Stores non-sensitive UI preferences in DataStore and encrypts sensitive session tokens
 * with an AndroidKeyStore AES-256-GCM key before persisting in MODE_PRIVATE storage.
 * Passwords are NEVER persisted anywhere.
 */
class EncryptedSessionStore(
    private val context: Context,
) : SessionStorage {

    private val prefsKeyLanguage = stringPreferencesKey("selected_language")
    private val prefsKeyRememberMe = booleanPreferencesKey("remember_me_enabled")
    private val prefsKeyRememberedIdentifier = stringPreferencesKey("remembered_identifier")

    private val securePrefs by lazy {
        context.getSharedPreferences(SECURE_PREFS_NAME, Context.MODE_PRIVATE)
    }

    // In-memory fallback used only when AndroidKeyStore is unavailable (e.g., JVM unit tests)
    private var ephemeralSession: UserSession? = null

    override val preferencesFlow: Flow<LoginPreferencesSnapshot> =
        context.acmsPrefsDataStore.data.map { prefs ->
            val remember = prefs[prefsKeyRememberMe] ?: false
            LoginPreferencesSnapshot(
                language = AcmsLanguage.fromCode(prefs[prefsKeyLanguage]),
                rememberMe = remember,
                rememberedIdentifier = if (remember) (prefs[prefsKeyRememberedIdentifier] ?: "") else "",
            )
        }

    override suspend fun saveLanguage(language: AcmsLanguage) {
        context.acmsPrefsDataStore.edit { prefs ->
            prefs[prefsKeyLanguage] = language.code
        }
    }

    override suspend fun saveRememberMe(enabled: Boolean, identifier: String) {
        context.acmsPrefsDataStore.edit { prefs ->
            prefs[prefsKeyRememberMe] = enabled
            if (enabled) {
                prefs[prefsKeyRememberedIdentifier] = InputValidator.normalizeIdentifier(identifier)
            } else {
                prefs.remove(prefsKeyRememberedIdentifier)
            }
        }
    }

    override suspend fun saveSession(session: UserSession) {
        val payload = listOf(
            encodeField(session.accessToken),
            session.expiresAtEpochSec.toString(),
            encodeField(session.displayName),
        ).joinToString("|")

        val encrypted = encryptWithKeystore(payload)
        if (encrypted != null) {
            securePrefs.edit().putString(KEY_ENCRYPTED_SESSION, encrypted).apply()
            ephemeralSession = null
        } else {
            // Do NOT fall back to writing plaintext session tokens to disk.
            securePrefs.edit().remove(KEY_ENCRYPTED_SESSION).apply()
            ephemeralSession = session
        }
    }

    override suspend fun readValidSession(nowEpochSec: Long): UserSession? {
        val cached = ephemeralSession
        if (cached != null) {
            return if (nowEpochSec < cached.expiresAtEpochSec) {
                cached
            } else {
                ephemeralSession = null
                null
            }
        }

        val encrypted = securePrefs.getString(KEY_ENCRYPTED_SESSION, null) ?: return null
        val decrypted = decryptWithKeystore(encrypted)
        if (decrypted == null) {
            clearSession()
            return null
        }

        val parts = decrypted.split("|")
        if (parts.size != 3) {
            clearSession()
            return null
        }

        val token = decodeField(parts[0])
        val expiresAt = parts[1].toLongOrNull() ?: 0L
        val displayName = decodeField(parts[2])

        if (token.isBlank() || nowEpochSec >= expiresAt) {
            clearSession()
            return null
        }

        return UserSession(
            accessToken = token,
            expiresAtEpochSec = expiresAt,
            displayName = displayName,
        )
    }

    override suspend fun clearSession() {
        ephemeralSession = null
        securePrefs.edit().remove(KEY_ENCRYPTED_SESSION).apply()
    }

    private fun getOrCreateAesKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE,
            )
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        } catch (_: Exception) {
            null
        }
    }

    private fun encryptWithKeystore(plaintext: String): String? {
        return try {
            val key = getOrCreateAesKey() ?: return null
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val ctB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
            "$ivB64:$ctB64"
        } catch (_: Exception) {
            null
        }
    }

    private fun decryptWithKeystore(encoded: String): String? {
        return try {
            val pieces = encoded.split(":")
            if (pieces.size != 2) return null
            val iv = Base64.decode(pieces[0], Base64.NO_WRAP)
            val cipherBytes = Base64.decode(pieces[1], Base64.NO_WRAP)
            val key = getOrCreateAesKey() ?: return null
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    private fun encodeField(raw: String): String =
        Base64.encodeToString(raw.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)

    private fun decodeField(encoded: String): String =
        String(Base64.decode(encoded, Base64.NO_WRAP), StandardCharsets.UTF_8)

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "acms_citizen_session_aes_key_v1"
        private const val SECURE_PREFS_NAME = "acms_encrypted_session_store"
        private const val KEY_ENCRYPTED_SESSION = "session_blob_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
    }
}
