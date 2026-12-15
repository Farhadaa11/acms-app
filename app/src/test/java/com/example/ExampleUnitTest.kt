package com.example

import com.example.auth.IdentifierValidationError
import com.example.auth.InputValidator
import com.example.auth.PhoneRegion
import com.example.consular.ConsularApiService
import com.example.consular.ConsularRepository
import com.example.consular.ConsularServiceCatalog
import com.example.consular.ConsularServiceId
import com.example.consular.ConsularServiceResultResponse
import com.example.consular.ConsularSubmissionRequest
import com.example.core.config.AcmsApiConfig
import com.example.core.media.VideoRecordingPolicy
import com.example.core.navigation.AcmsFeatureDestination
import com.example.core.navigation.AcmsRole
import com.example.core.navigation.AcmsRolePolicy
import com.example.core.network.AccessTokenProvider
import com.example.core.network.AcmsApiError
import com.example.core.network.AcmsAuthHeaderInterceptor
import com.example.core.network.AcmsNetworkClientFactory
import com.example.core.network.AcmsRetrofitClient
import com.example.core.network.AcmsTokenAuthenticator
import com.example.core.network.ApiCallResult
import com.example.core.network.ApiErrorHandler
import com.example.core.network.NetworkResult
import com.example.core.network.RefreshedTokenPair
import com.example.core.network.TokenRefreshDelegate
import com.example.core.network.safeApiCall
import com.example.core.security.SecureTokenStorage
import com.example.core.session.SessionManager
import com.example.data.model.MobileHealthResponse
import com.example.data.remote.AcmsApiService
import com.example.data.repository.MobileHealthStatus
import com.example.data.repository.SystemHealthRepository
import com.example.localization.AcmsLanguage
import com.example.ui.services.ConsularServicesViewModel
import com.example.ui.services.ServiceResultDisplay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun iranAndAfghanPhoneValidation_isCorrect() {
        assertNull(InputValidator.validateIdentifier("09123456789"))
        assertNull(InputValidator.validateIdentifier("+98 912 345 6789"))
        assertNull(InputValidator.validateIdentifier("00989123456789"))
        assertNull(InputValidator.validateIdentifier("۰۹۱۲۳۴۵۶۷۸۹"))
        assertNull(InputValidator.validateIdentifier("0799123456"))
        assertNull(InputValidator.validateIdentifier("+93 799 123 456"))
        assertEquals(IdentifierValidationError.INVALID_FORMAT, InputValidator.validateIdentifier("0912345"))
        assertEquals(
            "+989123456789",
            InputValidator.normalizeRegistrationIdentifier("9123456789", PhoneRegion.IRAN),
        )
        assertEquals(
            "09123456789",
            InputValidator.normalizeRegistrationIdentifier("۰۹۱۲۳۴۵۶۷۸۹", PhoneRegion.IRAN),
        )
    }

    @Test
    fun consularCatalog_providesAllEmbassyServicesRequirementsAndFields() {
        assertEquals(7, ConsularServiceCatalog.services.size)
        for (spec in ConsularServiceCatalog.services) {
            for (lang in AcmsLanguage.entries) {
                assertTrue(spec.localizedTitle(lang).isNotBlank())
                assertTrue(spec.localizedRequirements(lang).isNotEmpty())
            }
            assertTrue(spec.extraFields.isNotEmpty())
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun consularViewModel_validatesFieldsAndDisplaysServiceResult() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val fakeApi = object : ConsularApiService {
                override suspend fun submitApplication(
                    request: ConsularSubmissionRequest,
                ): ConsularServiceResultResponse = ConsularServiceResultResponse(
                    trackingCode = "ACMS-2026-9001",
                    status = "در حال بررسی بخش قونسلی",
                    resultMessage = "درخواست با موفقیت ثبت شد.",
                    updatedAt = "2026-12-12",
                )

                override suspend fun fetchServiceStatus(
                    trackingCode: String,
                ): ConsularServiceResultResponse = ConsularServiceResultResponse(
                    trackingCode = trackingCode,
                    status = "آماده تحویل",
                    resultMessage = "پاسپورت شما آماده تحویل در سفارت است.",
                    updatedAt = "2026-12-12",
                )
            }
            val viewModel = ConsularServicesViewModel(ConsularRepository(fakeApi))
            viewModel.selectService(ConsularServiceId.PASSPORT)

            viewModel.submitServiceRequest()
            assertTrue(viewModel.uiState.value.fieldErrors.isNotEmpty())

            viewModel.onFieldValueChanged("full_name", "فرهاد علیزهی")
            viewModel.onFieldValueChanged("father_name", "محمد")
            viewModel.onFieldValueChanged("tazkira_number", "12345678")
            viewModel.onFieldValueChanged("mobile_number", "09123456789")
            viewModel.onFieldValueChanged("mission_location", "سفارت افغانستان در تهران")
            viewModel.onFieldValueChanged("passport_request_type", "تمدید استیکر")
            viewModel.submitServiceRequest()
            advanceUntilIdle()

            val submitResult = viewModel.uiState.value.resultDisplay
            assertTrue(submitResult is ServiceResultDisplay.ServerResult)
            assertEquals("ACMS-2026-9001", (submitResult as ServiceResultDisplay.ServerResult).trackingCode)

            viewModel.onTrackingCodeChanged("ACMS-2026-7777")
            viewModel.checkServiceResult()
            advanceUntilIdle()

            val lookupResult = viewModel.uiState.value.resultDisplay
            assertTrue(lookupResult is ServiceResultDisplay.ServerResult)
            assertEquals("آماده تحویل", (lookupResult as ServiceResultDisplay.ServerResult).status)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun networkFactory_rejectsBlankOrCleartextAndEnforcesAuthHeaderRules() {
        val factory = AcmsNetworkClientFactory()
        try {
            factory.createRetrofit("")
            fail("Expected IllegalArgumentException for blank URL")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message?.contains("Cleartext", ignoreCase = true) == true)
        }
        try {
            factory.createRetrofit("http://acms.example.invalid/api/mobile/")
            fail("Expected IllegalArgumentException for cleartext URL")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message?.contains("Cleartext", ignoreCase = true) == true)
        }

        val tokenProvider = object : AccessTokenProvider {
            override suspend fun currentAccessToken(): String = "tok_abc_123"
            override suspend fun currentDeviceId(): String = "dev-uuid-1"
        }
        val interceptor = AcmsAuthHeaderInterceptor(
            tokenProvider = tokenProvider,
            channelHeaderValue = "mobile",
        )

        var capturedAuthRequest: Request? = null
        val authChain = fakeInterceptorChain(
            Request.Builder().url("https://acms.example.invalid/api/mobile/applications").build(),
        ) { req ->
            capturedAuthRequest = req
        }
        interceptor.intercept(authChain)
        assertEquals("Bearer tok_abc_123", capturedAuthRequest?.header("Authorization"))
        assertEquals("dev-uuid-1", capturedAuthRequest?.header("X-Device-Id"))
        assertEquals("mobile", capturedAuthRequest?.header("X-ACMS-Channel"))

        var capturedNoAuthRequest: Request? = null
        val noAuthChain = fakeInterceptorChain(
            Request.Builder()
                .url("https://acms.example.invalid/api/mobile/auth/login")
                .header(AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH, "true")
                .build(),
        ) { req ->
            capturedNoAuthRequest = req
        }
        interceptor.intercept(noAuthChain)
        assertNull(capturedNoAuthRequest?.header("Authorization"))
        assertNull(capturedNoAuthRequest?.header(AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH))
    }

    @Test
    fun tokenAuthenticator_noOpsWithoutDelegateAndRefreshesWithDelegate() {
        val tokenProvider = object : AccessTokenProvider {
            override suspend fun currentAccessToken(): String = "expired_tok"
            override suspend fun currentRefreshToken(): String = "refresh_tok"
        }
        val unauthorizedResponse = Response.Builder()
            .request(
                Request.Builder()
                    .url("https://acms.example.invalid/api/mobile/protected")
                    .header("Authorization", "Bearer expired_tok")
                    .build(),
            )
            .protocol(Protocol.HTTP_1_1)
            .code(401)
            .message("Unauthorized")
            .build()

        val noOpAuth = AcmsTokenAuthenticator(tokenProvider = tokenProvider, refreshDelegate = null)
        assertNull(noOpAuth.authenticate(null, unauthorizedResponse))

        var updatedToken = ""
        val activeAuth = AcmsTokenAuthenticator(
            tokenProvider = tokenProvider,
            refreshDelegate = TokenRefreshDelegate { _, _ ->
                RefreshedTokenPair(
                    accessToken = "fresh_tok",
                    expiresAtEpochSec = 9_999_999_999L,
                    refreshToken = "fresh_refresh_tok",
                )
            },
            onTokensRefreshed = { pair -> updatedToken = pair.accessToken },
        )
        val retried = activeAuth.authenticate(null, unauthorizedResponse)
        assertNotNull(retried)
        assertEquals("Bearer fresh_tok", retried?.header("Authorization"))
        assertEquals("fresh_tok", updatedToken)
    }

    @Test
    fun safeApiCall_mapsHttpAndIoErrorsWithoutLeakingDetails() = runTest {
        fun httpErr(code: Int): HttpException = HttpException(
            retrofit2.Response.error<String>(code, "{}".toResponseBody("application/json".toMediaType())),
        )

        assertEquals(
            ApiCallResult.Failure(AcmsApiError.Unauthorized),
            safeApiCall<String> { throw httpErr(401) },
        )
        assertEquals(
            ApiCallResult.Failure(AcmsApiError.Forbidden),
            safeApiCall<String> { throw httpErr(403) },
        )
        assertEquals(
            ApiCallResult.Failure(AcmsApiError.Conflict()),
            safeApiCall<String> { throw httpErr(409) },
        )
        assertEquals(
            ApiCallResult.Failure(AcmsApiError.RateLimited),
            safeApiCall<String> { throw httpErr(429) },
        )
        assertEquals(
            ApiCallResult.Failure(AcmsApiError.Timeout),
            safeApiCall<String> { throw SocketTimeoutException("internal.host") },
        )
        assertEquals(
            ApiCallResult.Failure(AcmsApiError.NetworkUnavailable),
            safeApiCall<String> { throw IOException("offline") },
        )
    }

    @Test
    fun videoRecordingPolicy_andRoleIsolation_enforceConstraints() {
        assertFalse(VideoRecordingPolicy.isWithinClientDurationBounds(9))
        assertTrue(VideoRecordingPolicy.isWithinClientDurationBounds(10))
        assertTrue(VideoRecordingPolicy.isWithinClientDurationBounds(25))
        assertFalse(VideoRecordingPolicy.isWithinClientDurationBounds(26))

        val financeOnly = setOf(AcmsRole.FINANCE)
        assertTrue(AcmsRolePolicy.isDestinationPermitted(AcmsFeatureDestination.INVOICES, financeOnly))
        assertTrue(AcmsRolePolicy.isDestinationPermitted(AcmsFeatureDestination.PAYMENTS, financeOnly))
        assertFalse(AcmsRolePolicy.isDestinationPermitted(AcmsFeatureDestination.IDENTITY_DOCUMENTS_OCR, financeOnly))
        assertFalse(AcmsRolePolicy.isDestinationPermitted(AcmsFeatureDestination.FACE_VERIFICATION, financeOnly))
        assertFalse(AcmsRolePolicy.isDestinationPermitted(AcmsFeatureDestination.VIDEO_LIVENESS, financeOnly))
        assertFalse(AcmsRolePolicy.isDestinationPermitted(AcmsFeatureDestination.CITIZEN_PROFILE, financeOnly))
    }

    @Test
    fun unconfiguredBackend_failsClosedWithoutCrashing() = runTest {
        val unconfiguredConsular = ConsularRepository(
            apiService = object : ConsularApiService {
                override suspend fun submitApplication(
                    request: ConsularSubmissionRequest,
                ): ConsularServiceResultResponse = error("ACMS_API_BASE_URL is not configured.")

                override suspend fun fetchServiceStatus(
                    trackingCode: String,
                ): ConsularServiceResultResponse = error("ACMS_API_BASE_URL is not configured.")
            },
        )
        val lookup = unconfiguredConsular.checkTrackingResult("ACMS-2026-0001")
        assertTrue(lookup is com.example.consular.ConsularResultOutcome.NetworkOrServerUnavailable)
        assertFalse((lookup as com.example.consular.ConsularResultOutcome.NetworkOrServerUnavailable).isNetworkError)
    }

    @Test
    fun apiConfig_normalizesMobileBaseUrlWithoutDoubleSuffix() {
        assertEquals(
            "https://sandwich-the-air-seconds.trycloudflare.com/api/mobile/",
            AcmsApiConfig.normalizeMobileBaseUrl("https://sandwich-the-air-seconds.trycloudflare.com"),
        )
        assertEquals(
            "https://sandwich-the-air-seconds.trycloudflare.com/api/mobile/",
            AcmsApiConfig.normalizeMobileBaseUrl("https://sandwich-the-air-seconds.trycloudflare.com/api/mobile"),
        )
        assertEquals(
            "https://sandwich-the-air-seconds.trycloudflare.com/api/mobile/",
            AcmsApiConfig.normalizeMobileBaseUrl("https://sandwich-the-air-seconds.trycloudflare.com/api/mobile/api/mobile/"),
        )
        assertEquals("", AcmsApiConfig.normalizeMobileBaseUrl("UNCONFIGURED"))
        assertFalse(AcmsApiConfig.isValidConfiguredBaseUrl("UNCONFIGURED"))
        assertFalse(AcmsApiConfig.isValidConfiguredBaseUrl("http://acms.example.invalid/api/mobile/"))
        assertTrue(AcmsApiConfig.isValidConfiguredBaseUrl("https://sandwich-the-air-seconds.trycloudflare.com/api/mobile/"))

        val invalidClient = AcmsRetrofitClient(baseUrl = "http://acms.example.invalid/api/mobile/")
        assertFalse(invalidClient.isConfigured)
        assertNull(invalidClient.createService(AcmsApiService::class.java))

        val validClient = AcmsRetrofitClient(baseUrl = "https://sandwich-the-air-seconds.trycloudflare.com/api/mobile/")
        assertTrue(validClient.isConfigured)
        assertNotNull(validClient.createService(AcmsApiService::class.java))
    }

    @Test
    fun systemHealthRepository_mapsOkDegradedNetworkAndUnconfigured() = runTest {
        val healthyRepo = SystemHealthRepository(
            acmsApiService = object : AcmsApiService {
                override suspend fun getMobileHealth() = MobileHealthResponse(ok = true)
            },
            isBackendConfigured = true,
        )
        assertEquals(MobileHealthStatus.Healthy, healthyRepo.checkMobileHealth())

        val degradedRepo = SystemHealthRepository(
            acmsApiService = object : AcmsApiService {
                override suspend fun getMobileHealth() = MobileHealthResponse(ok = false)
            },
            isBackendConfigured = true,
        )
        assertEquals(MobileHealthStatus.Degraded, degradedRepo.checkMobileHealth())

        val networkErrRepo = SystemHealthRepository(
            acmsApiService = object : AcmsApiService {
                override suspend fun getMobileHealth(): MobileHealthResponse = throw IOException("offline")
            },
            isBackendConfigured = true,
        )
        assertEquals(MobileHealthStatus.NetworkUnavailable, networkErrRepo.checkMobileHealth())

        val unconfiguredRepo = SystemHealthRepository(
            acmsApiService = object : AcmsApiService {
                override suspend fun getMobileHealth() = MobileHealthResponse(ok = true)
            },
            isBackendConfigured = false,
        )
        assertEquals(MobileHealthStatus.Unconfigured, unconfiguredRepo.checkMobileHealth())

        assertEquals(
            NetworkResult.Failure.TimeoutError,
            ApiErrorHandler.execute<String> { throw SocketTimeoutException("timeout") },
        )
    }

    @Test
    fun sessionManager_handlesLogoutAndLogoutAllCleanup() = runTest {
        var saved: com.example.auth.UserSession? = null
        var revokedSingle = false
        var revokedAll = false

        val tokenStorage = object : SecureTokenStorage {
            override suspend fun storeSession(session: com.example.auth.UserSession) {
                saved = session
            }
            override suspend fun readValidSession(nowEpochSec: Long) = saved
            override suspend fun updateTokens(refreshed: RefreshedTokenPair) {}
            override suspend fun clearTokens() {
                saved = null
            }
            override suspend fun getOrCreateDeviceId() = "dev-1"
        }

        val manager = SessionManager(
            tokenStorage = tokenStorage,
            revocationDelegate = com.example.auth.SessionRevocationDelegate { _, _ -> revokedSingle = true },
            logoutAllDelegate = { _ -> revokedAll = true },
        )

        val session = com.example.auth.UserSession(
            accessToken = "tok_123",
            expiresAtEpochSec = 9_999_999_999L,
            displayName = "Citizen",
        )
        manager.saveSession(session)
        assertNotNull(manager.restoreSession())

        manager.logout()
        assertTrue(revokedSingle)
        assertNull(manager.currentSession.value)

        manager.saveSession(session)
        manager.logoutAll()
        assertTrue(revokedAll)
        assertNull(manager.currentSession.value)
    }

    // ---- Phase 5 Verified Mobile Auth Tests (11 required cases) ----

    @Test
    fun phase5_loginSuccess_validatesRequestFields_verifiesCitizen_andPersistsSession() = runTest {
        val storage = InMemoryTestSessionStorage(deviceIdValue = "device_id_123456789012345")
        var capturedRequest: com.example.auth.MobileLoginRequest? = null
        var capturedMeBearer: String? = null

        val fakeApi = FakePhase5AuthApi(
            onLogin = { req ->
                capturedRequest = req
                com.example.auth.MobileAuthResponse(
                    accessToken = "acc_login_1",
                    refreshToken = "ref_login_1",
                    expiresIn = 900L,
                    requestId = "req-login-1",
                )
            },
            onGetMeWithToken = { bearer ->
                capturedMeBearer = bearer
                com.example.auth.AuthMeResponse(
                    user = com.example.auth.AuthMeUser(
                        id = "cit-01",
                        username = "citizen_01",
                        fullName = "Ahmad Ahmadi",
                        role = "CITIZEN",
                        active = true,
                    ),
                )
            },
        )
        val repo = com.example.auth.AuthRepository(fakeApi, storage, nowEpochSecProvider = { 1000L })

        val outcome = repo.login("citizen_01", "StrongPass123", rememberMe = true)
        assertTrue(outcome is com.example.auth.AuthOutcome.Success)
        val session = (outcome as com.example.auth.AuthOutcome.Success).session
        assertEquals("acc_login_1", session.accessToken)
        assertEquals("ref_login_1", session.refreshToken)
        assertEquals(1900L, session.expiresAtEpochSec)
        assertEquals("Ahmad Ahmadi", session.displayName)
        assertEquals("citizen_01", session.username)
        assertEquals("cit-01", session.userId)
        assertEquals(setOf("CITIZEN"), session.roles)
        assertTrue(session.active)

        assertEquals("citizen_01", capturedRequest?.username)
        assertEquals("StrongPass123", capturedRequest?.password)
        assertEquals("android", capturedRequest?.platform)
        assertEquals("device_id_123456789012345", capturedRequest?.deviceId)
        assertTrue(InputValidator.isValidDeviceId(capturedRequest?.deviceId.orEmpty()))
        assertEquals("Bearer acc_login_1", capturedMeBearer)
        assertNotNull(storage.readValidSession(1000L))
        assertEquals("citizen_01", storage.rememberedIdentifierValue)
    }

    @Test
    fun phase5_invalidCredentials_andBackendErrorCodes_mapWithRetryAfter() = runTest {
        val storage = InMemoryTestSessionStorage()
        fun httpErr(status: Int, code: String, retryAfter: String? = null): HttpException {
            val headers = if (retryAfter != null) {
                okhttp3.Headers.headersOf("Retry-After", retryAfter)
            } else {
                okhttp3.Headers.headersOf()
            }
            val raw = okhttp3.Response.Builder()
                .request(Request.Builder().url("https://acms.example.invalid/api/mobile/auth/login").build())
                .protocol(Protocol.HTTP_1_1)
                .code(status)
                .message("ERR")
                .headers(headers)
                .build()
            return HttpException(
                retrofit2.Response.error<com.example.auth.MobileAuthResponse>(
                    """{"error":"err","code":"$code","requestId":"r1"}""".toResponseBody("application/json".toMediaType()),
                    raw,
                ),
            )
        }

        val repo = com.example.auth.AuthRepository(
            apiService = FakePhase5AuthApi(
                onLogin = { req ->
                    when (req.password) {
                        "InvalidPass" -> throw httpErr(401, "INVALID_CREDENTIALS")
                        "LockedPass1" -> throw httpErr(423, "ACCOUNT_LOCKED")
                        "RateLimit12" -> throw httpErr(429, "RATE_LIMITED", retryAfter = "45")
                        "FaceEnroll1" -> throw httpErr(403, "FACE_ENROLL_REQUIRED")
                        "MfaSetupReq" -> throw httpErr(403, "MFA_SETUP_REQUIRED")
                        else -> throw httpErr(400, "BAD_REQUEST")
                    }
                },
            ),
            sessionStore = storage,
        )

        assertEquals(
            com.example.auth.AuthOutcome.BackendError(
                code = com.example.auth.AcmsBackendErrorCode.INVALID_CREDENTIALS,
                httpStatus = 401,
            ),
            repo.login("citizen_01", "InvalidPass", false),
        )
        assertEquals(
            com.example.auth.AuthOutcome.BackendError(
                code = com.example.auth.AcmsBackendErrorCode.ACCOUNT_LOCKED,
                httpStatus = 423,
            ),
            repo.login("citizen_01", "LockedPass1", false),
        )
        assertEquals(
            com.example.auth.AuthOutcome.BackendError(
                code = com.example.auth.AcmsBackendErrorCode.RATE_LIMITED,
                httpStatus = 429,
                retryAfterSeconds = 45L,
            ),
            repo.login("citizen_01", "RateLimit12", false),
        )
        assertEquals(
            com.example.auth.AuthOutcome.BackendError(
                code = com.example.auth.AcmsBackendErrorCode.FACE_ENROLL_REQUIRED,
                httpStatus = 403,
            ),
            repo.login("citizen_01", "FaceEnroll1", false),
        )
        assertEquals(
            com.example.auth.AuthOutcome.BackendError(
                code = com.example.auth.AcmsBackendErrorCode.MFA_SETUP_REQUIRED,
                httpStatus = 403,
            ),
            repo.login("citizen_01", "MfaSetupReq", false),
        )
        assertNull(storage.readStoredSessionUnexpiredCheck())
    }

    @Test
    fun phase5_mfaRequired_andVerifyMfaCompletion_andChallengeErrors() = runTest {
        val storage = InMemoryTestSessionStorage()
        val challengeId = "challenge_mfa_123456789012345678901234567890"
        val repo = com.example.auth.AuthRepository(
            apiService = FakePhase5AuthApi(
                onLogin = {
                    com.example.auth.MobileAuthResponse(
                        mfaRequired = true,
                        challengeId = challengeId,
                        requestId = "req-mfa-1",
                    )
                },
                onVerifyMfa = { req ->
                    when (req.code) {
                        "654321" -> com.example.auth.MobileAuthResponse(
                            accessToken = "acc_after_mfa",
                            refreshToken = "ref_after_mfa",
                            expiresIn = 1200L,
                        )
                        "999999" -> com.example.auth.MobileAuthResponse(
                            faceRequired = true,
                            challengeId = "challenge_face_99999999999999999999999999",
                            steps = listOf("LOOK_LEFT", "SAY_CODE"),
                            voiceCode = "4821",
                            expiresAt = "2026-12-15T14:00:00Z",
                        )
                        else -> throw HttpException(
                            retrofit2.Response.error<com.example.auth.MobileAuthResponse>(
                                401,
                                """{"code":"MFA_INVALID"}""".toResponseBody("application/json".toMediaType()),
                            ),
                        )
                    }
                },
            ),
            sessionStore = storage,
            nowEpochSecProvider = { 2000L },
        )

        val step1 = repo.login("citizen_01", "ValidPass123", rememberMe = false)
        assertEquals(
            com.example.auth.AuthOutcome.MfaRequired(challengeId = challengeId, requestId = "req-mfa-1"),
            step1,
        )
        assertNull(storage.readStoredSessionUnexpiredCheck())

        val badOtp = repo.verifyMfa(challengeId, "000000")
        assertEquals(
            com.example.auth.AuthOutcome.BackendError(
                code = com.example.auth.AcmsBackendErrorCode.MFA_INVALID,
                httpStatus = 401,
            ),
            badOtp,
        )

        val stepToFace = repo.verifyMfa(challengeId, "999999")
        assertTrue(stepToFace is com.example.auth.AuthOutcome.FaceRequired)
        assertEquals("4821", (stepToFace as com.example.auth.AuthOutcome.FaceRequired).voiceCode)

        val verified = repo.verifyMfa(challengeId, "۶۵۴۳۲۱", rememberIdentifier = "citizen_01", rememberMe = true)
        assertTrue(verified is com.example.auth.AuthOutcome.Success)
        assertEquals("acc_after_mfa", (verified as com.example.auth.AuthOutcome.Success).session.accessToken)
    }

    @Test
    fun phase5_faceRequired_andAuthoritativeFaceComplete_neverFabricatesLocalSuccess() = runTest {
        val storage = InMemoryTestSessionStorage()
        val faceChallengeId = "challenge_face_123456789012345678901234567890"
        var backendAuthorized = false

        val repo = com.example.auth.AuthRepository(
            apiService = FakePhase5AuthApi(
                onLogin = {
                    com.example.auth.MobileAuthResponse(
                        faceRequired = true,
                        challengeId = faceChallengeId,
                        steps = listOf("BLINK", "HEAD_RIGHT"),
                        voiceCode = "9134",
                        expiresAt = "2026-12-15T14:15:00Z",
                    )
                },
                onCompleteFace = {
                    if (!backendAuthorized) {
                        throw HttpException(
                            retrofit2.Response.error<com.example.auth.MobileAuthResponse>(
                                400,
                                """{"code":"BAD_REQUEST"}""".toResponseBody("application/json".toMediaType()),
                            ),
                        )
                    }
                    com.example.auth.MobileAuthResponse(
                        accessToken = "acc_after_face",
                        refreshToken = "ref_after_face",
                        expiresIn = 1800L,
                    )
                },
            ),
            sessionStore = storage,
        )

        val faceOutcome = repo.login("citizen_01", "ValidPass123", false)
        assertEquals(
            com.example.auth.AuthOutcome.FaceRequired(
                challengeId = faceChallengeId,
                steps = listOf("BLINK", "HEAD_RIGHT"),
                voiceCode = "9134",
                expiresAt = "2026-12-15T14:15:00Z",
            ),
            faceOutcome,
        )

        val failedComplete = repo.completeFaceChallenge(faceChallengeId)
        assertTrue(failedComplete is com.example.auth.AuthOutcome.BackendError)
        assertNull(storage.readStoredSessionUnexpiredCheck())

        backendAuthorized = true
        val passedComplete = repo.completeFaceChallenge(faceChallengeId)
        assertTrue(passedComplete is com.example.auth.AuthOutcome.Success)
        assertEquals("acc_after_face", (passedComplete as com.example.auth.AuthOutcome.Success).session.accessToken)
    }

    @Test
    fun phase5_refreshTokenRotation_replacesBothTokens_and401InvalidRefreshClearsSession() = runTest {
        val storage = InMemoryTestSessionStorage()
        storage.saveSession(
            com.example.auth.UserSession(
                accessToken = "old_acc",
                expiresAtEpochSec = 100L, // expired at now=500
                displayName = "Citizen",
                refreshToken = "old_ref",
                roles = setOf("CITIZEN"),
            ),
        )
        var capturedRefreshSent: String? = null
        var failWithInvalidToken = false

        val repo = com.example.auth.AuthRepository(
            apiService = FakePhase5AuthApi(
                onRefresh = { req ->
                    capturedRefreshSent = req.refreshToken
                    if (failWithInvalidToken) {
                        throw HttpException(
                            retrofit2.Response.error<com.example.auth.RefreshTokenResponse>(
                                401,
                                """{"code":"INVALID_TOKEN"}""".toResponseBody("application/json".toMediaType()),
                            ),
                        )
                    }
                    com.example.auth.RefreshTokenResponse(
                        accessToken = "rotated_acc_2",
                        refreshToken = "rotated_ref_2",
                        expiresIn = 1800L,
                    )
                },
            ),
            sessionStore = storage,
            nowEpochSecProvider = { 500L },
        )

        val refreshed = repo.refreshSession()
        assertNotNull(refreshed)
        assertEquals("old_ref", capturedRefreshSent)
        assertEquals("rotated_acc_2", refreshed?.accessToken)
        assertEquals("rotated_ref_2", refreshed?.refreshToken)
        assertEquals(2300L, refreshed?.expiresAtEpochSec)

        failWithInvalidToken = true
        val failedRefresh = repo.refreshSession()
        assertNull(failedRefresh)
        assertNull(storage.readStoredSessionUnexpiredCheck())
    }

    @Test
    fun phase5_logout_sendsRefreshTokenBeforeLocalClear_andHandlesNetworkError() = runTest {
        val storage = InMemoryTestSessionStorage()
        var loggedOutRefreshToken: String? = null
        var loggedOutAllCalled = false
        var failLogoutNetwork = false

        val repo = com.example.auth.AuthRepository(
            apiService = FakePhase5AuthApi(
                onLogout = { req ->
                    loggedOutRefreshToken = req.refreshToken
                    if (failLogoutNetwork) throw IOException("offline")
                    com.example.auth.LogoutResponse(ok = true)
                },
                onLogoutAll = {
                    loggedOutAllCalled = true
                    com.example.auth.LogoutResponse(ok = true)
                },
            ),
            sessionStore = storage,
        )

        storage.saveSession(
            com.example.auth.UserSession(
                accessToken = "acc_1",
                expiresAtEpochSec = 9_999_999_999L,
                displayName = "Citizen",
                refreshToken = "ref_1",
                roles = setOf("CITIZEN"),
            ),
        )
        repo.logout()
        assertEquals("ref_1", loggedOutRefreshToken)
        assertNull(storage.readStoredSessionUnexpiredCheck())

        // Even on network failure, local session is wiped cleanly
        failLogoutNetwork = true
        storage.saveSession(
            com.example.auth.UserSession(
                accessToken = "acc_2",
                expiresAtEpochSec = 9_999_999_999L,
                displayName = "Citizen",
                refreshToken = "ref_2",
                roles = setOf("CITIZEN"),
            ),
        )
        repo.logout()
        assertNull(storage.readStoredSessionUnexpiredCheck())

        // logoutAll
        storage.saveSession(
            com.example.auth.UserSession(
                accessToken = "acc_3",
                expiresAtEpochSec = 9_999_999_999L,
                displayName = "Citizen",
                refreshToken = "ref_3",
                roles = setOf("CITIZEN"),
            ),
        )
        repo.logoutAll()
        assertTrue(loggedOutAllCalled)
        assertNull(storage.readStoredSessionUnexpiredCheck())
    }

    @Test
    fun phase5_authMe_acceptsCitizenAndRejectsNonCitizenOrInactive() = runTest {
        val storage = InMemoryTestSessionStorage()
        var returnedRole = "CITIZEN"
        var returnedActive = true
        var logoutCount = 0

        val repo = com.example.auth.AuthRepository(
            apiService = FakePhase5AuthApi(
                onLogin = {
                    com.example.auth.MobileAuthResponse(
                        accessToken = "acc_me",
                        refreshToken = "ref_me",
                        expiresIn = 900L,
                    )
                },
                onGetMe = {
                    com.example.auth.AuthMeResponse(
                        user = com.example.auth.AuthMeUser(
                            id = "u-1",
                            username = "staff_01",
                            fullName = "Staff User",
                            role = returnedRole,
                            active = returnedActive,
                        ),
                    )
                },
                onGetMeWithToken = {
                    com.example.auth.AuthMeResponse(
                        user = com.example.auth.AuthMeUser(
                            id = "u-1",
                            username = "staff_01",
                            fullName = "Staff User",
                            role = returnedRole,
                            active = returnedActive,
                        ),
                    )
                },
                onLogout = {
                    logoutCount++
                    com.example.auth.LogoutResponse(ok = true)
                },
            ),
            sessionStore = storage,
            nowEpochSecProvider = { 100L },
        )

        // Login with STAFF role must fail ROLE_NOT_ALLOWED and clear local session
        returnedRole = "STAFF"
        val nonCitizenLogin = repo.login("staff_01", "StrongPass123", false)
        assertEquals(
            com.example.auth.AuthOutcome.BackendError(
                code = com.example.auth.AcmsBackendErrorCode.ROLE_NOT_ALLOWED,
                httpStatus = 403,
            ),
            nonCitizenLogin,
        )
        assertNull(storage.readStoredSessionUnexpiredCheck())
        assertEquals(1, logoutCount)

        // Active CITIZEN succeeds on login and fetchCurrentUser
        returnedRole = "CITIZEN"
        returnedActive = true
        val okLogin = repo.login("citizen_01", "StrongPass123", false)
        assertTrue(okLogin is com.example.auth.AuthOutcome.Success)

        val current = repo.fetchCurrentUser()
        assertTrue(current is com.example.auth.CurrentUserOutcome.Authenticated)
        assertEquals("CITIZEN", (current as com.example.auth.CurrentUserOutcome.Authenticated).user.role)

        // Deactivated account on subsequent auth/me revokes session
        returnedActive = false
        val deactivated = repo.fetchCurrentUser()
        assertEquals(com.example.auth.CurrentUserOutcome.RoleNotAllowed, deactivated)
        assertNull(storage.readStoredSessionUnexpiredCheck())
    }

    @Test
    fun phase5_tokenAuthenticator_skipsAuthEndpoints_andRequiresRotatingRefreshToken() {
        val tokenProvider = object : AccessTokenProvider {
            override suspend fun currentAccessToken(): String = "expired_tok"
            override suspend fun currentRefreshToken(): String = "refresh_tok"
        }

        var refreshCalled = 0
        val auth = AcmsTokenAuthenticator(
            tokenProvider = tokenProvider,
            refreshDelegate = TokenRefreshDelegate { _, _ ->
                refreshCalled++
                // Missing refreshToken in response must fail closed
                RefreshedTokenPair(accessToken = "only_acc", expiresAtEpochSec = 9999L, refreshToken = null)
            },
        )

        for (nonRefreshPath in listOf("auth/login", "auth/refresh", "auth/mfa/verify", "auth/face-complete", "auth/logout")) {
            val resp = Response.Builder()
                .request(Request.Builder().url("https://acms.example.invalid/api/mobile/$nonRefreshPath").build())
                .protocol(Protocol.HTTP_1_1)
                .code(401)
                .message("Unauthorized")
                .build()
            assertNull("Expected no refresh retry for $nonRefreshPath", auth.authenticate(null, resp))
        }
        assertEquals(0, refreshCalled)

        var invalidated = false
        val strictAuth = AcmsTokenAuthenticator(
            tokenProvider = tokenProvider,
            refreshDelegate = TokenRefreshDelegate { _, _ ->
                refreshCalled++
                RefreshedTokenPair(accessToken = "only_acc", expiresAtEpochSec = 9999L, refreshToken = null)
            },
            invalidationListener = object : com.example.core.network.SessionInvalidationListener {
                override suspend fun onRefreshFailed() {
                    invalidated = true
                }
            },
        )
        val protectedResp = Response.Builder()
            .request(
                Request.Builder()
                    .url("https://acms.example.invalid/api/mobile/auth/me")
                    .header("Authorization", "Bearer expired_tok")
                    .build(),
            )
            .protocol(Protocol.HTTP_1_1)
            .code(401)
            .message("Unauthorized")
            .build()
        assertNull(strictAuth.authenticate(null, protectedResp))
        assertEquals(1, refreshCalled)
        assertTrue(invalidated)
    }

    @Test
    fun phase5_networkFailure_mapsSafelyToNetworkUnavailable() = runTest {
        val storage = InMemoryTestSessionStorage()
        val repo = com.example.auth.AuthRepository(
            apiService = FakePhase5AuthApi(
                onLogin = { throw IOException("tls socket closed on internal-vps.local") },
                onVerifyMfa = { throw IOException("network timeout") },
                onCompleteFace = { throw IOException("dns failure") },
                onGetMe = { throw IOException("offline") },
            ),
            sessionStore = storage,
        )

        assertEquals(
            com.example.auth.AuthOutcome.NetworkUnavailable,
            repo.login("citizen_01", "StrongPass123", false),
        )
        assertEquals(
            com.example.auth.AuthOutcome.NetworkUnavailable,
            repo.verifyMfa("challenge_mfa_123456789012345678901234567890", "123456"),
        )
        assertEquals(
            com.example.auth.AuthOutcome.NetworkUnavailable,
            repo.completeFaceChallenge("challenge_face_123456789012345678901234567890"),
        )

        storage.saveSession(
            com.example.auth.UserSession(
                accessToken = "acc_net",
                expiresAtEpochSec = 9_999_999_999L,
                displayName = "Citizen",
                refreshToken = "ref_net",
            ),
        )
        assertEquals(
            com.example.auth.CurrentUserOutcome.NetworkUnavailable,
            repo.fetchCurrentUser(),
        )
    }

    @Test
    fun phase5_concurrentRefreshAttempts_areSingleFlightInRepositoryAndAuthenticator() = runTest {
        val storage = InMemoryTestSessionStorage()
        storage.saveSession(
            com.example.auth.UserSession(
                accessToken = "expired_acc",
                expiresAtEpochSec = 100L,
                displayName = "Citizen",
                refreshToken = "ref_initial",
                roles = setOf("CITIZEN"),
            ),
        )

        val refreshStarted = kotlinx.coroutines.CompletableDeferred<Unit>()
        val allowRefreshFinish = kotlinx.coroutines.CompletableDeferred<Unit>()
        var repoRefreshNetworkCalls = 0

        val repo = com.example.auth.AuthRepository(
            apiService = FakePhase5AuthApi(
                onRefresh = { req ->
                    repoRefreshNetworkCalls++
                    refreshStarted.complete(Unit)
                    allowRefreshFinish.await()
                    assertEquals("ref_initial", req.refreshToken)
                    com.example.auth.RefreshTokenResponse(
                        accessToken = "single_flight_acc",
                        refreshToken = "single_flight_ref",
                        expiresIn = 1800L,
                    )
                },
            ),
            sessionStore = storage,
            nowEpochSecProvider = { 500L },
        )

        val r1 = async { repo.refreshSession() }
        val r2 = async { repo.refreshSession() }
        refreshStarted.await()
        allowRefreshFinish.complete(Unit)

        val s1 = r1.await()
        val s2 = r2.await()
        assertEquals(1, repoRefreshNetworkCalls)
        assertEquals("single_flight_acc", s1?.accessToken)
        assertEquals("single_flight_acc", s2?.accessToken)

        // Also verify AcmsTokenAuthenticator single-flight coalescing across threads
        var authAccess = "tok_0"
        var authRefresh = "ref_0"
        var authDelegateCalls = 0
        val tokenProvider = object : AccessTokenProvider {
            override suspend fun currentAccessToken(): String = authAccess
            override suspend fun currentRefreshToken(): String = authRefresh
        }
        val authenticator = AcmsTokenAuthenticator(
            tokenProvider = tokenProvider,
            refreshDelegate = TokenRefreshDelegate { _, _ ->
                authDelegateCalls++
                Thread.sleep(60)
                RefreshedTokenPair(
                    accessToken = "tok_1",
                    expiresAtEpochSec = 9_999_999_999L,
                    refreshToken = "ref_1",
                )
            },
            onTokensRefreshed = { pair ->
                authAccess = pair.accessToken
                authRefresh = pair.refreshToken ?: authRefresh
            },
        )
        val resp401 = Response.Builder()
            .request(
                Request.Builder()
                    .url("https://acms.example.invalid/api/mobile/auth/me")
                    .header("Authorization", "Bearer tok_0")
                    .build(),
            )
            .protocol(Protocol.HTTP_1_1)
            .code(401)
            .message("Unauthorized")
            .build()

        val executor = java.util.concurrent.Executors.newFixedThreadPool(2)
        try {
            val f1 = executor.submit<Request?> { authenticator.authenticate(null, resp401) }
            val f2 = executor.submit<Request?> { authenticator.authenticate(null, resp401) }
            assertEquals("Bearer tok_1", f1.get()?.header("Authorization"))
            assertEquals("Bearer tok_1", f2.get()?.header("Authorization"))
            assertEquals(1, authDelegateCalls)
        } finally {
            executor.shutdownNow()
        }
    }

    private class FakePhase5AuthApi(
        private val onLogin: suspend (com.example.auth.MobileLoginRequest) -> com.example.auth.MobileAuthResponse = {
            com.example.auth.MobileAuthResponse()
        },
        private val onVerifyMfa: suspend (com.example.auth.MfaVerifyRequest) -> com.example.auth.MobileAuthResponse = {
            com.example.auth.MobileAuthResponse()
        },
        private val onCompleteFace: suspend (com.example.auth.FaceCompleteRequest) -> com.example.auth.MobileAuthResponse = {
            com.example.auth.MobileAuthResponse()
        },
        private val onRefresh: suspend (com.example.auth.RefreshTokenRequest) -> com.example.auth.RefreshTokenResponse = {
            com.example.auth.RefreshTokenResponse()
        },
        private val onLogout: suspend (com.example.auth.LogoutRequest) -> com.example.auth.LogoutResponse = {
            com.example.auth.LogoutResponse(ok = true)
        },
        private val onLogoutAll: suspend () -> com.example.auth.LogoutResponse = {
            com.example.auth.LogoutResponse(ok = true)
        },
        private val onGetMe: suspend () -> com.example.auth.AuthMeResponse = {
            com.example.auth.AuthMeResponse(
                user = com.example.auth.AuthMeUser(
                    id = "cit-default",
                    username = "citizen_01",
                    fullName = "Ahmad Ahmadi",
                    role = "CITIZEN",
                    active = true,
                ),
            )
        },
        private val onGetMeWithToken: suspend (String) -> com.example.auth.AuthMeResponse = { _ -> onGetMe() },
    ) : com.example.auth.AuthApiService {
        override suspend fun login(request: com.example.auth.MobileLoginRequest) = onLogin(request)
        override suspend fun verifyMfa(request: com.example.auth.MfaVerifyRequest) = onVerifyMfa(request)
        override suspend fun completeFaceChallenge(request: com.example.auth.FaceCompleteRequest) =
            onCompleteFace(request)
        override suspend fun refreshToken(request: com.example.auth.RefreshTokenRequest) = onRefresh(request)
        override suspend fun logout(request: com.example.auth.LogoutRequest) = onLogout(request)
        override suspend fun logoutAll() = onLogoutAll()
        override suspend fun getMe() = onGetMe()
        override suspend fun getMeWithToken(bearerAuthorization: String) = onGetMeWithToken(bearerAuthorization)
        override suspend fun forgotPassword(request: com.example.auth.ForgotPasswordRequest) =
            com.example.auth.ApiStatusResponse("ok")
        override suspend fun register(request: com.example.auth.RegisterRequest) =
            com.example.auth.ApiStatusResponse("ok")
    }

    private class InMemoryTestSessionStorage(
        private val deviceIdValue: String = "device_id_123456789012345",
    ) : com.example.auth.SessionStorage {
        private var storedSession: com.example.auth.UserSession? = null
        var rememberedIdentifierValue: String = ""
        private val prefsState = kotlinx.coroutines.flow.MutableStateFlow(
            com.example.auth.LoginPreferencesSnapshot(),
        )
        override val preferencesFlow: kotlinx.coroutines.flow.Flow<com.example.auth.LoginPreferencesSnapshot> = prefsState

        override suspend fun saveSession(session: com.example.auth.UserSession) {
            storedSession = session
        }

        override suspend fun readStoredSessionUnexpiredCheck(): com.example.auth.UserSession? = storedSession

        override suspend fun readValidSession(nowEpochSec: Long): com.example.auth.UserSession? {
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
            prefsState.value = prefsState.value.copy(language = language)
        }

        override suspend fun saveRememberMe(enabled: Boolean, identifier: String) {
            rememberedIdentifierValue = if (enabled) identifier else ""
            prefsState.value = prefsState.value.copy(
                rememberMe = enabled,
                rememberedIdentifier = rememberedIdentifierValue,
            )
        }

        override suspend fun currentDeviceId(): String = deviceIdValue
    }

    private fun fakeInterceptorChain(
        initialRequest: Request,
        onProceed: (Request) -> Unit,
    ): Interceptor.Chain {
        return object : Interceptor.Chain {
            override fun request(): Request = initialRequest
            override fun proceed(request: Request): Response {
                onProceed(request)
                return Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .build()
            }
            override fun connection() = null
            override fun call() = throw UnsupportedOperationException()
            override fun connectTimeoutMillis() = 12_000
            override fun withConnectTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
            override fun readTimeoutMillis() = 15_000
            override fun withReadTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
            override fun writeTimeoutMillis() = 15_000
            override fun withWriteTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
        }
    }
}
