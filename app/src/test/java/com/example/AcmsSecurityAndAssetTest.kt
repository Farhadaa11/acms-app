package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.auth.ApiStatusResponse
import com.example.auth.AuthApiService
import com.example.auth.AuthOutcome
import com.example.auth.AuthRepository
import com.example.auth.ForgotPasswordRequest
import com.example.auth.IdentifierValidationError
import com.example.auth.InputValidator
import com.example.auth.LoginPreferencesSnapshot
import com.example.auth.LoginRequest
import com.example.auth.LoginResponse
import com.example.auth.NetworkClientFactory
import com.example.auth.PasswordValidationError
import com.example.auth.RegisterRequest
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
        assertNull(InputValidator.validateIdentifier("citizen@acms.af"))

        assertEquals(PasswordValidationError.EMPTY, InputValidator.validatePassword(""))
        assertEquals(PasswordValidationError.TOO_SHORT, InputValidator.validatePassword("1234567"))
        assertNull(InputValidator.validatePassword("StrongPass123"))
    }

    @Test
    fun `network client rejects cleartext http url`() {
        try {
            NetworkClientFactory.createAuthApiService("http://acms-api.mfa.gov.af/v1/")
            fail("Expected IllegalArgumentException for cleartext HTTP URL")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message?.contains("HTTPS", ignoreCase = true) == true ||
                expected.message?.contains("Cleartext", ignoreCase = true) == true)
        }
        val httpsService = NetworkClientFactory.createAuthApiService("https://acms-api.mfa.gov.af/v1/")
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
            override suspend fun login(request: LoginRequest): LoginResponse {
                callCount++
                gate.await()
                return when (request.password) {
                    "ValidPass123" -> LoginResponse("tok_secure_123", 3600L, "Ahmad Ahmadi")
                    "RateLimit123" -> throw HttpException(
                        Response.error<LoginResponse>(
                            429,
                            "{}".toResponseBody("application/json".toMediaType()),
                        ),
                    )
                    "NetworkFail123" -> throw IOException("tls handshake failed internal-host.local")
                    else -> throw HttpException(
                        Response.error<LoginResponse>(
                            401,
                            "{}".toResponseBody("application/json".toMediaType()),
                        ),
                    )
                }
            }

            override suspend fun forgotPassword(request: ForgotPasswordRequest) =
                ApiStatusResponse("ok")

            override suspend fun register(request: RegisterRequest) =
                ApiStatusResponse("ok")
        }

        val repo = AuthRepository(fakeApi, storage) { currentEpoch }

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

        // Session expiration check
        currentEpoch += 4000L
        assertNull(repo.restoreValidSession())

        // Invalid credentials check
        val invalidOutcome = repo.login("0799123456", "WrongPass123", rememberMe = false)
        assertEquals(AuthOutcome.InvalidCredentials, invalidOutcome)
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

        override suspend fun readValidSession(nowEpochSec: Long): UserSession? {
            val s = storedSession ?: return null
            return if (nowEpochSec < s.expiresAtEpochSec) s else {
                storedSession = null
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
