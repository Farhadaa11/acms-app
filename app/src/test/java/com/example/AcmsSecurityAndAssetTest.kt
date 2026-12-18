package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.auth.AcmsBackendErrorCode
import com.example.auth.AuthApiService
import com.example.auth.AuthMeResponse
import com.example.auth.AuthMeUser
import com.example.auth.AuthOutcome
import com.example.auth.AuthRepository
import com.example.auth.DeviceRevokeResponse
import com.example.auth.IdentifierValidationError
import com.example.auth.InputValidator
import com.example.auth.LoginPreferencesSnapshot
import com.example.auth.LogoutRequest
import com.example.auth.LogoutResponse
import com.example.auth.MfaVerifyRequest
import com.example.auth.MobileAuthResponse
import com.example.auth.MobileDevicesResponse
import com.example.auth.MobileLoginRequest
import com.example.auth.NetworkClientFactory
import com.example.auth.OkResponse
import com.example.auth.PasswordRecoveryResetRequest
import com.example.auth.PasswordRecoveryStartRequest
import com.example.auth.PasswordRecoveryStartResponse
import com.example.auth.PasswordRecoveryVerifyRequest
import com.example.auth.PasswordRecoveryVerifyResponse
import com.example.auth.PasswordValidationError
import com.example.auth.PhoneRegion
import com.example.auth.PhoneVerificationStartResponse
import com.example.auth.PhoneVerificationVerifyRequest
import com.example.auth.RefreshTokenRequest
import com.example.auth.RefreshTokenResponse
import com.example.auth.SessionStorage
import com.example.auth.UserSession
import com.example.localization.AcmsLanguage
import com.example.ui.assets.AssetDecodeResult
import com.example.ui.assets.SafeImageAssetLoader
import com.example.ui.components.updateFlagMesh
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AcmsSecurityAndAssetTest {

    @Test
    fun `input validator enforces email or Afghan phone and password rules`() {
        assertEquals(IdentifierValidationError.EMPTY, InputValidator.validateIdentifier("   "))
        assertEquals(IdentifierValidationError.INVALID_FORMAT, InputValidator.validateIdentifier("abc"))
        assertNull(InputValidator.validateIdentifier("0799123456"))
        assertNull(InputValidator.validateIdentifier("+93 799 123 456"))
        assertNull(InputValidator.validateIdentifier("09123456789"))
        assertNull(InputValidator.validateIdentifier("+98 912 345 6789"))
        assertNull(InputValidator.validateIdentifier("00989123456789"))
        assertNull(InputValidator.validateIdentifier("۰۹۱۲۳۴۵۶۷۸۹"))
        assertEquals(IdentifierValidationError.INVALID_FORMAT, InputValidator.validateIdentifier("0912345"))
        assertEquals(
            "+989123456789",
            InputValidator.normalizeRegistrationIdentifier("9123456789", PhoneRegion.IRAN),
        )
        assertNull(InputValidator.validateIdentifier("citizen@acms.af"))

        assertEquals(PasswordValidationError.EMPTY, InputValidator.validatePassword(""))
        assertEquals(PasswordValidationError.TOO_SHORT, InputValidator.validatePassword("1234567"))
        assertNull(InputValidator.validatePassword("StrongPass123"))
    }

    @Test
    fun `network client rejects cleartext http url`() {
        try {
            NetworkClientFactory.createAuthApiService("http://acms.example.invalid/api/mobile/")
            fail("Expected IllegalArgumentException for cleartext HTTP URL")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message?.contains("HTTPS", ignoreCase = true) == true ||
                expected.message?.contains("Cleartext", ignoreCase = true) == true)
        }
        val httpsService = NetworkClientFactory.createAuthApiService("https://acms.example.invalid/api/mobile/")
        assertNotNull(httpsService)
    }

    @Test
    fun `safe image loader decodes flag and emblem and rejects malformed bytes`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val flagResult = SafeImageAssetLoader.decodeDrawableSafely(context, R.drawable.flag_afghanistan, 632, 316)
        assertTrue(flagResult is AssetDecodeResult.Success)
        val flagBitmap = (flagResult as AssetDecodeResult.Success).bitmap
        assertEquals(632, flagBitmap.width)
        assertEquals(316, flagBitmap.height)

        val emblemResult = SafeImageAssetLoader.decodeDrawableSafely(context, R.drawable.emblem_iea, 512, 512)
        assertTrue(emblemResult is AssetDecodeResult.Success)

        val emptyResult = SafeImageAssetLoader.decodeBytesSafely(ByteArray(0))
        assertTrue(emptyResult is AssetDecodeResult.Failure)

        val garbageResult = SafeImageAssetLoader.decodeBytesSafely("not-a-valid-png".toByteArray())
        assertTrue(garbageResult is AssetDecodeResult.Failure)
    }

    @Test
    fun `flag mesh pins hoist edge to pole across phases`() {
        val verts = FloatArray(25 * 7 * 2)
        val colors = IntArray(25 * 7)
        val shadowVerts = FloatArray(25 * 7 * 2)
        val shadowColors = IntArray(25 * 7)

        for (phase in listOf(0f, 1.2f, 3.14f, 5.0f)) {
            updateFlagMesh(
                flagLeft = 24f,
                flagTop = 18f,
                flagWidth = 200f,
                flagHeight = 100f,
                phaseRad = phase,
                maxWaveY = 8f,
                maxWaveX = 4f,
                shadowOffsetX = 3f,
                shadowOffsetY = 5f,
                verts = verts,
                colors = colors,
                shadowVerts = shadowVerts,
                shadowColors = shadowColors,
            )
            // Hoist column (col == 0) top & bottom corners remain strictly pinned to flagLeft
            assertEquals(24f, verts[0], 0.001f)
            assertEquals(18f, verts[1], 0.001f)
            val bottomHoistIndex = (6 * 25) * 2
            assertEquals(24f, verts[bottomHoistIndex], 0.001f)
            assertEquals(118f, verts[bottomHoistIndex + 1], 0.001f)
        }
    }

    @Test
    fun `auth repository handles success invalid credentials expiry and duplicate submissions`() = runTest {
        val storage = InMemorySessionStorage()
        var currentEpoch = 1_000_000L
        val gate = CompletableDeferred<Unit>()
        var callCount = 0

        val fakeApi = object : AuthApiService {
            override suspend fun login(request: MobileLoginRequest): MobileAuthResponse {
                callCount++
                gate.await()
                return when (request.password) {
                    "ValidPass123" -> MobileAuthResponse(
                        accessToken = "tok_secure_123",
                        refreshToken = "ref_secure_123",
                        expiresIn = 3600L,
                        requestId = "req-1",
                    )
                    "RateLimit123" -> throw HttpException(
                        Response.error<MobileAuthResponse>(
                            429,
                            """{"code":"RATE_LIMITED"}""".toResponseBody("application/json".toMediaType()),
                        ),
                    )
                    "NetworkFail123" -> throw IOException("tls handshake failed internal-host.local")
                    else -> throw HttpException(
                        Response.error<MobileAuthResponse>(
                            401,
                            """{"code":"INVALID_CREDENTIALS"}""".toResponseBody("application/json".toMediaType()),
                        ),
                    )
                }
            }

            override suspend fun verifyMfa(request: MfaVerifyRequest) =
                MobileAuthResponse(requestId = "req-mfa")

            override suspend fun refreshToken(request: RefreshTokenRequest): RefreshTokenResponse {
                throw HttpException(
                    Response.error<RefreshTokenResponse>(
                        401,
                        """{"code":"INVALID_TOKEN"}""".toResponseBody("application/json".toMediaType()),
                    ),
                )
            }

            override suspend fun logout(request: LogoutRequest) = LogoutResponse(ok = true)

            override suspend fun logoutAll(body: Map<String, String>) = LogoutResponse(ok = true)

            override suspend fun getMe() = AuthMeResponse(
                user = AuthMeUser("u1", "0799123456", "Ahmad Ahmadi", "CITIZEN", true),
            )

            override suspend fun getMeWithToken(bearerAuthorization: String) = getMe()

            override suspend fun listDevices() = MobileDevicesResponse()

            override suspend fun revokeDevice(deviceId: String) = DeviceRevokeResponse(ok = true, revoked = true)

            override suspend fun startPasswordRecovery(request: PasswordRecoveryStartRequest) =
                PasswordRecoveryStartResponse(challengeId = "rec-1")

            override suspend fun verifyPasswordRecovery(request: PasswordRecoveryVerifyRequest) =
                PasswordRecoveryVerifyResponse(resetToken = "rst-1")

            override suspend fun resetPasswordRecovery(request: PasswordRecoveryResetRequest) =
                OkResponse(ok = true)

            override suspend fun startPhoneVerification(body: Map<String, String>) =
                PhoneVerificationStartResponse(challengeId = "pv-1")

            override suspend fun verifyPhone(request: PhoneVerificationVerifyRequest) =
                OkResponse(ok = true)
        }

        val repo = AuthRepository(fakeApi, storage, nowEpochSecProvider = { currentEpoch })

        // Duplicate concurrent login test
        val first = async { repo.login("0799123456", "ValidPass123", rememberMe = true) }
        testScheduler.advanceUntilIdle()
        val second = async { repo.login("0799123456", "ValidPass123", rememberMe = true) }
        val secondOutcome = second.await()
        assertEquals(AuthOutcome.DuplicateIgnored, secondOutcome)

        gate.complete(Unit)
        val firstOutcome = first.await()
        assertTrue(firstOutcome is AuthOutcome.Success)
        assertEquals(1, callCount)
        assertEquals("0799123456", storage.preferencesState.value.rememberedIdentifier)
        assertNotNull(repo.restoreValidSession())

        // Session expiration + invalid refresh check
        currentEpoch += 4000L
        assertNull(repo.restoreValidSession())

        // Invalid credentials check
        val invalidOutcome = repo.login("0799123456", "WrongPass123", rememberMe = false)
        assertEquals(
            AuthOutcome.BackendError(code = AcmsBackendErrorCode.INVALID_CREDENTIALS, httpStatus = 401),
            invalidOutcome,
        )
        assertNull(repo.restoreValidSession())

        // Network failure maps safely
        val netOutcome = repo.login("0799123456", "NetworkFail123", rememberMe = false)
        assertEquals(AuthOutcome.NetworkUnavailable, netOutcome)
    }

    private class InMemorySessionStorage : SessionStorage {
        private var storedSession: UserSession? = null
        val preferencesState = MutableStateFlow(LoginPreferencesSnapshot())
        override val preferencesFlow: Flow<LoginPreferencesSnapshot> = preferencesState

        override suspend fun saveSession(session: UserSession) {
            storedSession = session
        }

        override suspend fun readStoredSessionUnexpiredCheck(): UserSession? = storedSession

        override suspend fun readValidSession(nowEpochSec: Long): UserSession? {
            val s = storedSession ?: return null
            return if (nowEpochSec < s.expiresAtEpochSec) {
                s
            } else {
                if (s.refreshToken.isNullOrBlank()) {
                    storedSession = null
                }
                null
            }
        }

        override suspend fun clearSession() {
            storedSession = null
        }

        override suspend fun saveLanguage(language: AcmsLanguage) {
            preferencesState.value = preferencesState.value.copy(language = language)
        }

        override suspend fun saveRememberMe(enabled: Boolean, identifier: String) {
            preferencesState.value = preferencesState.value.copy(
                rememberMe = enabled,
                rememberedIdentifier = if (enabled) identifier else "",
            )
        }
    }
}
