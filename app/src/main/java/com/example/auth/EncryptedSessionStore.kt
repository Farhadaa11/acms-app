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
import com.example.core.network.AccessTokenProvider
import com.example.core.network.RefreshedTokenPair
import com.example.localization.AcmsLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.SecureRandom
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
    val refreshToken: String? = null,
    val refreshExpiresAtEpochSec: Long? = null,
    val roles: Set<String> = emptySet(),
    val userId: String = "",
    val username: String = "",
    val active: Boolean = true,
    val deviceId: String? = null,
    val identityVerificationStatus: String? = null,
    val identityVerificationNote: String? = null,
)

data class LoginPreferencesSnapshot(
    val language: AcmsLanguage = AcmsLanguage.DARI,
    val rememberMe: Boolean = false,
    val rememberedIdentifier: String = "",
)

interface SessionStorage : AccessTokenProvider {
    suspend fun saveSession(session: UserSession)
    suspend fun readValidSession(nowEpochSec: Long = System.currentTimeMillis() / 1000L): UserSession?
    suspend fun readStoredSessionUnexpiredCheck(): UserSession? = readValidSession()
    suspend fun clearSession()
    val preferencesFlow: Flow<LoginPreferencesSnapshot>
    suspend fun saveLanguage(language: AcmsLanguage)
    suspend fun saveRememberMe(enabled: Boolean, identifier: String)
    suspend fun deviceIdForAccount(accountKey: String): String = currentDeviceId().orEmpty()

    suspend fun updateTokens(
        refreshed: RefreshedTokenPair,
        nowEpochSec: Long = System.currentTimeMillis() / 1000L,
    ) {
        val current = readStoredSessionUnexpiredCheck() ?: readValidSession(nowEpochSec) ?: return
        saveSession(
            current.copy(
                accessToken = refreshed.accessToken,
                expiresAtEpochSec = refreshed.expiresAtEpochSec,
                refreshToken = refreshed.refreshToken ?: current.refreshToken,
                refreshExpiresAtEpochSec = refreshed.refreshExpiresAtEpochSec ?: current.refreshExpiresAtEpochSec,
            ),
        )
    }

    override suspend fun currentAccessToken(): String? = readValidSession()?.accessToken
    override suspend fun currentRefreshToken(): String? =
        (readStoredSessionUnexpiredCheck() ?: readValidSession())?.refreshToken
    override suspend fun currentDeviceId(): String? = readStoredSessionUnexpiredCheck()?.deviceId
}

/**
 * Stores non-sensitive UI preferences in DataStore and encrypts sensitive session tokens,
 * refresh tokens, roles, user metadata, and per-account 32-byte Base64URL device IDs using
 * AndroidKeyStore AES-256-GCM. Passwords and OTP codes are NEVER persisted anywhere.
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
    private val ephemeralAccountDevices = mutableMapOf<String, String>()
    private var ephemeralDefaultDeviceId: String? = null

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

    /**
     * Keeps a separate owner-bound 32-byte Base64URL-no-padding deviceId per account identifier
     * (`mobile-fa.md` Section 2) so switching accounts on one install does not collide on server ownership.
     */
    override suspend fun deviceIdForAccount(accountKey: String): String {
        val cleanKey = InputValidator.normalizeIdentifier(accountKey).lowercase()
        if (cleanKey.isBlank()) return currentDeviceId()

        ephemeralAccountDevices[cleanKey]?.takeIf { InputValidator.isValidDeviceId(it) }?.let { return it }
        val storageKey = "$KEY_ACCOUNT_DEVICE_PREFIX${sha256Prefix(cleanKey)}"
        val encrypted = securePrefs.getString(storageKey, null)
        if (encrypted != null) {
            val decrypted = decryptWithKeystore(encrypted)
            if (!decrypted.isNullOrBlank() && InputValidator.isValidDeviceId(decrypted)) {
                return decrypted
            }
        }

        val generated = generateSecureDeviceId()
        val encryptedNew = encryptWithKeystore(generated)
        if (encryptedNew != null) {
            securePrefs.edit().putString(storageKey, encryptedNew).apply()
        } else {
            ephemeralAccountDevices[cleanKey] = generated
        }
        return generated
    }

    override suspend fun currentDeviceId(): String {
        readStoredSessionUnexpiredCheck()?.deviceId?.takeIf { InputValidator.isValidDeviceId(it) }?.let { return it }
        ephemeralDefaultDeviceId?.takeIf { InputValidator.isValidDeviceId(it) }?.let { return it }
        val encrypted = securePrefs.getString(KEY_ENCRYPTED_DEVICE_ID, null)
        if (encrypted != null) {
            val decrypted = decryptWithKeystore(encrypted)
            if (!decrypted.isNullOrBlank() && InputValidator.isValidDeviceId(decrypted)) {
                return decrypted
            }
        }
        val generated = generateSecureDeviceId()
        val encryptedNew = encryptWithKeystore(generated)
        if (encryptedNew != null) {
            securePrefs.edit().putString(KEY_ENCRYPTED_DEVICE_ID, encryptedNew).apply()
        } else {
            ephemeralDefaultDeviceId = generated
        }
        return generated
    }

    override suspend fun saveSession(session: UserSession) {
        val payload = listOf(
            encodeField(session.accessToken),
            session.expiresAtEpochSec.toString(),
            encodeField(session.displayName),
            encodeField(session.refreshToken.orEmpty()),
            (session.refreshExpiresAtEpochSec ?: 0L).toString(),
            encodeField(session.roles.joinToString(",")),
            encodeField(session.userId),
            encodeField(session.username),
            session.active.toString(),
            encodeField(session.deviceId.orEmpty()),
            encodeField(session.identityVerificationStatus.orEmpty()),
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

    override suspend fun readStoredSessionUnexpiredCheck(): UserSession? {
        ephemeralSession?.let { return it }

        val encrypted = securePrefs.getString(KEY_ENCRYPTED_SESSION, null) ?: return null
        val decrypted = decryptWithKeystore(encrypted)
        if (decrypted == null) {
            clearSession()
            return null
        }

        val parts = decrypted.split("|")
        if (parts.size !in setOf(3, 6, 9, 10, 11)) {
            clearSession()
            return null
        }

        val token = decodeField(parts[0])
        val expiresAt = parts[1].toLongOrNull() ?: 0L
        val displayName = decodeField(parts[2])
        val refreshToken = if (parts.size >= 6) decodeField(parts[3]).ifBlank { null } else null
        val refreshExpiresAt = if (parts.size >= 6) {
            parts[4].toLongOrNull()?.takeIf { it > 0L }
        } else {
            null
        }
        val roles = if (parts.size >= 6) {
            decodeField(parts[5])
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
        } else {
            emptySet()
        }
        val userId = if (parts.size >= 9) decodeField(parts[6]) else ""
        val username = if (parts.size >= 9) decodeField(parts[7]) else ""
        val active = if (parts.size >= 9) parts[8].toBooleanStrictOrNull() ?: true else true
        val deviceId = if (parts.size >= 10) decodeField(parts[9]).ifBlank { null } else null

        if (token.isBlank()) {
            clearSession()
            return null
        }

        return UserSession(
            accessToken = token,
            expiresAtEpochSec = expiresAt,
            displayName = displayName,
            refreshToken = refreshToken,
            refreshExpiresAtEpochSec = refreshExpiresAt,
            roles = roles,
            userId = userId,
            username = username,
            active = active,
            deviceId = deviceId,
            identityVerificationStatus = parts.getOrNull(10)?.let { decodeField(it).ifBlank { null } },
        )
    }

    override suspend fun readValidSession(nowEpochSec: Long): UserSession? {
        val stored = readStoredSessionUnexpiredCheck() ?: return null
        if (nowEpochSec >= stored.expiresAtEpochSec) {
            if (stored.refreshToken.isNullOrBlank()) {
                clearSession()
            }
            return null
        }
        return stored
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

    private fun sha256Prefix(input: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(StandardCharsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "acms_citizen_session_aes_key_v1"
        private const val SECURE_PREFS_NAME = "acms_encrypted_session_store"
        private const val KEY_ENCRYPTED_SESSION = "session_blob_v1"
        private const val KEY_ENCRYPTED_DEVICE_ID = "device_id_blob_v1"
        private const val KEY_ACCOUNT_DEVICE_PREFIX = "device_id_acc_"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128

        /**
         * Generates 32 random bytes Base64URL without padding (43 characters, `[A-Za-z0-9_-]`),
         * matching `mobile-fa.md` Section 2 (`22..64` chars).
         */
        fun generateSecureDeviceId(): String {
            val bytes = ByteArray(32)
            SecureRandom().nextBytes(bytes)
            return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        }
    }
}
