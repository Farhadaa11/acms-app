package com.example.core.di

import android.content.Context
import com.example.BuildConfig
import com.example.account.AccountApiService
import com.example.account.AccountDashboardResponse
import com.example.account.AccountOkResponse
import com.example.account.AccountRepository
import com.example.account.AddFamilyMemberRequest
import com.example.account.AddFamilyMemberResponse
import com.example.account.BiometricWithdrawResponse
import com.example.account.ChangePasswordRequest
import com.example.account.FamilyDocumentsResponse
import com.example.account.FamilyFaceStepRequest
import com.example.account.FamilyFaceVerifyRequest
import com.example.account.FamilyFaceVerifyResponse
import com.example.account.FamilyPhotoUploadRequest
import com.example.account.FamilyPhotoUploadResponse
import com.example.account.HouseholdTypeRequest
import com.example.account.HouseholdTypeResponse
import com.example.account.IdentityDocUploadResponse
import com.example.account.IdentityDocsResponse
import com.example.account.MessengerLinkCodeResponse
import com.example.account.MessengerLinkStatusResponse
import com.example.account.PatchAccountRequest
import com.example.account.PatchAccountResponse
import com.example.auth.AuthApiService
import com.example.auth.AuthMeResponse
import com.example.auth.AuthRepository
import com.example.auth.DeviceRevokeResponse
import com.example.auth.EncryptedSessionStore
import com.example.auth.LogoutRequest
import com.example.auth.LogoutResponse
import com.example.auth.MfaVerifyRequest
import com.example.auth.MobileAuthResponse
import com.example.auth.MobileDevicesResponse
import com.example.auth.MobileLoginRequest
import com.example.auth.OkResponse
import com.example.auth.PasswordRecoveryResetRequest
import com.example.auth.PasswordRecoveryStartRequest
import com.example.auth.PasswordRecoveryStartResponse
import com.example.auth.PasswordRecoveryVerifyRequest
import com.example.auth.PasswordRecoveryVerifyResponse
import com.example.auth.PhoneVerificationStartResponse
import com.example.auth.PhoneVerificationVerifyRequest
import com.example.auth.RefreshTokenRequest
import com.example.auth.RefreshTokenResponse
import com.example.auth.SessionStorage
import com.example.billing.CreateInvoiceRequest
import com.example.billing.GatewayPayRequest
import com.example.billing.GatewayPayResponse
import com.example.billing.InvoiceDto
import com.example.billing.InvoicesListResponse
import com.example.billing.LatestPaymentResponse
import com.example.billing.ManualPayAccountResponse
import com.example.billing.ManualPaySubmitResponse
import com.example.billing.OfficialActionResponse
import com.example.billing.OfficialAndBillingApiService
import com.example.billing.OfficialAndBillingRepository
import com.example.billing.OfficialGenerateActionRequest
import com.example.billing.OfficialPhotoActionRequest
import com.example.billing.OfficialRowsActionRequest
import com.example.billing.OfficialSignActionRequest
import com.example.billing.OfficialStatusResponse
import com.example.billing.OfficialUnsignActionRequest
import com.example.billing.PayCapabilitiesResponse
import com.example.billing.ReceiptDetailsResponse
import com.example.cases.CaseDocumentUploadResponse
import com.example.cases.CaseDocumentsResponse
import com.example.cases.CasesApiService
import com.example.cases.CasesRepository
import com.example.cases.ComplaintRequest
import com.example.cases.ComplaintResponse
import com.example.cases.CreatePassportDraftRequest
import com.example.cases.CreateRequestPayload
import com.example.cases.CreateRequestResponse
import com.example.cases.DocumentVerifyResponse
import com.example.cases.ExchangeRateResponse
import com.example.cases.MyApplicationsPageResponse
import com.example.cases.PassportApplicationResponse
import com.example.cases.PassportPathsResponse
import com.example.cases.PatchPassportRequest
import com.example.cases.PublicTrackResponse
import com.example.cases.RequestProgressResponse
import com.example.cases.ServiceCatalogItemDto
import com.example.cases.TariffsResponse
import com.example.consular.ConsularApiService
import com.example.consular.ConsularRepository
import com.example.consular.ConsularServiceResultResponse
import com.example.consular.ConsularSubmissionRequest
import com.example.core.config.AcmsApiConfig
import com.example.core.network.AcmsNetworkClientFactory
import com.example.core.network.AcmsRetrofitClient
import com.example.core.network.RefreshedTokenPair
import com.example.core.network.SessionInvalidationListener
import com.example.core.network.TokenRefreshDelegate
import com.example.core.security.KeystoreTokenStorageAdapter
import com.example.core.security.SecureTokenStorage
import com.example.core.session.SessionManager
import com.example.data.model.MobileHealthResponse
import com.example.data.remote.AcmsApiService
import com.example.data.remote.AnnouncementDto
import com.example.data.remote.SeoRedirectResponse
import com.example.data.remote.ThemeConfigResponse
import com.example.data.repository.SystemHealthRepository
import com.example.portal.AppointmentDto
import com.example.portal.AppointmentRecommendResponse
import com.example.portal.AppointmentSlotDto
import com.example.portal.BookAppointmentRequest
import com.example.portal.BookAppointmentResponse
import com.example.portal.CreateV1BiometricRequest
import com.example.portal.CreateV1BiometricResponse
import com.example.portal.MobileMessagesResponse
import com.example.portal.PortalFeaturesApiService
import com.example.portal.PortalFeaturesRepository
import com.example.portal.PortalOkResponse
import com.example.portal.RescheduleAppointmentRequest
import com.example.portal.RescheduleAppointmentResponse
import com.example.portal.ServiceVerifyChallengeRequest
import com.example.portal.ServiceVerifyChallengeResponse
import com.example.portal.ServiceVerifySessionRequest
import com.example.portal.ServiceVerifySessionResponse
import com.example.portal.SubmitTransferRequest
import com.example.portal.SubmitTransferResponse
import com.example.portal.TransferQuoteResponse
import com.example.portal.V1BiometricStatusResponse
import com.example.registration.EmailResendRequest
import com.example.registration.EmailResendResponse
import com.example.registration.EmailVerifyRequest
import com.example.registration.EmailVerifyResponse
import com.example.registration.FaceChallengeResponse
import com.example.registration.FaceDescriptorExtractor
import com.example.registration.FaceStepRequest
import com.example.registration.FaceStepResponse
import com.example.registration.RegisterRequest
import com.example.registration.RegisterResponse
import com.example.registration.RegistrationApiService
import com.example.registration.RegistrationRepository
import com.example.registration.UnconfiguredFaceDescriptorExtractor
import okhttp3.ResponseBody
import retrofit2.HttpException
import retrofit2.Response

/**
 * Central constructor-injection container unifying `ACMS_BASE_URL` (`/api`) configuration,
 * TLS-hardened Retrofit/OkHttp networking with origin-scoped Bearer injection,
 * single-flight token rotation via `POST mobile/auth/refresh`, Keystore-protected storage,
 * and repository wiring.
 */
class AcmsAppContainer(
    context: Context,
    baseUrl: String = AcmsApiConfig.normalizeRetrofitBaseUrl(),
    tokenRefreshDelegate: TokenRefreshDelegate? = null,
    channelHeaderValue: String? = "mobile",
    allowLocalhostHttpForTest: Boolean = BuildConfig.DEBUG,
) {
    val canonicalBaseUrl: String = AcmsApiConfig.normalizeApiBaseUrl(baseUrl)
    val normalizedBaseUrl: String = AcmsApiConfig.normalizeRetrofitBaseUrl(baseUrl)
    private val originHost: String? = AcmsApiConfig.deriveOriginHost(canonicalBaseUrl)

    val isBackendConfigured: Boolean = AcmsApiConfig.isValidConfiguredBaseUrl(
        rawUrl = canonicalBaseUrl,
        allowLoopbackHttpForTest = allowLocalhostHttpForTest,
    )

    val sessionStore: SessionStorage = EncryptedSessionStore(context.applicationContext)

    val secureTokenStorage: SecureTokenStorage = KeystoreTokenStorageAdapter(sessionStore)

    val sessionManager: SessionManager = SessionManager(
        tokenStorage = secureTokenStorage,
    )

    private val refreshRetrofitClient: AcmsRetrofitClient by lazy {
        AcmsRetrofitClient(
            baseUrl = normalizedBaseUrl,
            allowLocalhostHttpForTest = allowLocalhostHttpForTest,
            networkFactory = AcmsNetworkClientFactory(
                tokenProvider = null,
                channelHeaderValue = channelHeaderValue,
                allowedOriginHost = originHost,
            ),
        )
    }

    private val refreshAuthApiService: AuthApiService? by lazy {
        refreshRetrofitClient.createService(AuthApiService::class.java)
    }

    private val effectiveRefreshDelegate: TokenRefreshDelegate? = tokenRefreshDelegate ?: if (isBackendConfigured) {
        TokenRefreshDelegate { refreshToken, _ ->
            val service = refreshAuthApiService ?: return@TokenRefreshDelegate null
            try {
                val res = service.refreshToken(RefreshTokenRequest(refreshToken))
                if (res.accessToken.isBlank() || res.refreshToken.isBlank() || res.expiresIn <= 0L) {
                    null
                } else {
                    RefreshedTokenPair(
                        accessToken = res.accessToken,
                        expiresAtEpochSec = (System.currentTimeMillis() / 1000L) + res.expiresIn,
                        refreshToken = res.refreshToken,
                    )
                }
            } catch (http: HttpException) {
                if (http.code() == 401 || http.code() == 403) null else null
            } catch (_: Exception) {
                null
            }
        }
    } else {
        null
    }

    val networkClientFactory: AcmsNetworkClientFactory = AcmsNetworkClientFactory(
        tokenProvider = sessionStore,
        refreshDelegate = effectiveRefreshDelegate,
        onTokensRefreshed = { refreshed -> sessionManager.onTokensRefreshed(refreshed) },
        invalidationListener = object : SessionInvalidationListener {
            override suspend fun onRefreshFailed() {
                sessionManager.clearLocalSession()
            }
        },
        channelHeaderValue = channelHeaderValue,
        allowedOriginHost = originHost,
    )

    val retrofitClient: AcmsRetrofitClient = AcmsRetrofitClient(
        baseUrl = normalizedBaseUrl,
        allowLocalhostHttpForTest = allowLocalhostHttpForTest,
        networkFactory = networkClientFactory,
    )

    val acmsApiService: AcmsApiService =
        retrofitClient.createService(AcmsApiService::class.java) ?: UnconfiguredAcmsApiService

    val systemHealthRepository: SystemHealthRepository = SystemHealthRepository(
        acmsApiService = acmsApiService,
        isBackendConfigured = isBackendConfigured,
    )

    val authApiService: AuthApiService =
        retrofitClient.createService(AuthApiService::class.java) ?: UnconfiguredAuthApiService

    val authRepository: AuthRepository = AuthRepository(
        apiService = authApiService,
        sessionStore = sessionStore,
        sessionManager = sessionManager,
    )

    val consularApiService: ConsularApiService =
        retrofitClient.createService(ConsularApiService::class.java) ?: UnconfiguredConsularApiService

    val consularRepository: ConsularRepository = ConsularRepository(
        apiService = consularApiService,
    )

    val faceDescriptorExtractor: FaceDescriptorExtractor = UnconfiguredFaceDescriptorExtractor()

    val registrationApiService: RegistrationApiService =
        retrofitClient.createService(RegistrationApiService::class.java) ?: UnconfiguredRegistrationApiService

    val registrationRepository: RegistrationRepository = RegistrationRepository(
        apiService = registrationApiService,
    )

    val accountApiService: AccountApiService =
        retrofitClient.createService(AccountApiService::class.java) ?: UnconfiguredAccountApiService

    val accountRepository: AccountRepository = AccountRepository(
        apiService = accountApiService,
    )

    val casesApiService: CasesApiService =
        retrofitClient.createService(CasesApiService::class.java) ?: UnconfiguredCasesApiService

    val casesRepository: CasesRepository = CasesRepository(
        apiService = casesApiService,
    )

    val officialAndBillingApiService: OfficialAndBillingApiService =
        retrofitClient.createService(OfficialAndBillingApiService::class.java) ?: UnconfiguredOfficialAndBillingApiService

    val officialAndBillingRepository: OfficialAndBillingRepository = OfficialAndBillingRepository(
        apiService = officialAndBillingApiService,
    )

    val portalFeaturesApiService: PortalFeaturesApiService =
        retrofitClient.createService(PortalFeaturesApiService::class.java) ?: UnconfiguredPortalFeaturesApiService

    val portalFeaturesRepository: PortalFeaturesRepository = PortalFeaturesRepository(
        portalApi = portalFeaturesApiService,
        publicApi = acmsApiService,
        accountApi = accountApiService,
    )
}

private object UnconfiguredAcmsApiService : AcmsApiService {
    override suspend fun getMobileHealth(): MobileHealthResponse =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun getAnnouncements(): List<AnnouncementDto> =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun getTheme(): ThemeConfigResponse =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun getPublicMedia(mediaId: String): Response<ResponseBody> =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun resolveSeoRedirect(path: String): SeoRedirectResponse =
        error("ACMS_BASE_URL is not configured.")
}

private object UnconfiguredAuthApiService : AuthApiService {
    override suspend fun login(request: MobileLoginRequest): MobileAuthResponse =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun verifyMfa(request: MfaVerifyRequest): MobileAuthResponse =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun refreshToken(request: RefreshTokenRequest): RefreshTokenResponse =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun logout(request: LogoutRequest): LogoutResponse =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun logoutAll(body: Map<String, String>): LogoutResponse =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun getMe(): AuthMeResponse =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun getMeWithToken(bearerAuthorization: String): AuthMeResponse =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun listDevices(): MobileDevicesResponse =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun revokeDevice(deviceId: String): DeviceRevokeResponse =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun startPasswordRecovery(request: PasswordRecoveryStartRequest): PasswordRecoveryStartResponse =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun verifyPasswordRecovery(request: PasswordRecoveryVerifyRequest): PasswordRecoveryVerifyResponse =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun resetPasswordRecovery(request: PasswordRecoveryResetRequest): OkResponse =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun startPhoneVerification(body: Map<String, String>): PhoneVerificationStartResponse =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun verifyPhone(request: PhoneVerificationVerifyRequest): OkResponse =
        error("ACMS_BASE_URL is not configured.")
}

private object UnconfiguredConsularApiService : ConsularApiService {
    override suspend fun submitApplication(request: ConsularSubmissionRequest): ConsularServiceResultResponse =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun fetchServiceStatus(trackingCode: String): ConsularServiceResultResponse =
        error("ACMS_BASE_URL is not configured.")
}

private object UnconfiguredRegistrationApiService : RegistrationApiService {
    override suspend fun createFaceChallenge(body: Map<String, String>): FaceChallengeResponse =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun submitFaceStep(request: FaceStepRequest): FaceStepResponse =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun register(request: RegisterRequest): RegisterResponse =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun resendEmailVerification(request: EmailResendRequest): EmailResendResponse =
        error("ACMS_BASE_URL is not configured.")

    override suspend fun identityStatus(body: Map<String, String>): Map<String, String?> = error("No identity service")
    override suspend fun verifyEmail(request: EmailVerifyRequest): EmailVerifyResponse =
        error("ACMS_BASE_URL is not configured.")
}

private object UnconfiguredAccountApiService : AccountApiService {
    override suspend fun getAccount(): AccountDashboardResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun patchAccount(request: PatchAccountRequest): PatchAccountResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun changePassword(request: ChangePasswordRequest): AccountOkResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun getIdentityDocs(): IdentityDocsResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun uploadIdentityDoc(
        file: okhttp3.MultipartBody.Part,
        documentType: okhttp3.RequestBody,
        side: okhttp3.RequestBody,
    ): IdentityDocUploadResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun downloadIdentityDoc(identityId: String): Response<ResponseBody> = error("ACMS_BASE_URL is not configured.")
    override suspend fun deleteIdentityDoc(identityId: String): AccountOkResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun getFacePhoto(userId: String): Response<ResponseBody> = error("ACMS_BASE_URL is not configured.")
    override suspend fun withdrawBiometricConsent(): BiometricWithdrawResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun getMessengerLink(): MessengerLinkStatusResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun createMessengerLinkCode(body: Map<String, String>): MessengerLinkCodeResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun unlinkMessenger(): AccountOkResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun updateHouseholdType(request: HouseholdTypeRequest): HouseholdTypeResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun addFamilyMember(request: AddFamilyMemberRequest): AddFamilyMemberResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun deleteFamilyMember(memberId: String): AccountOkResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun getFamilyMemberDocuments(memberId: String): FamilyDocumentsResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun uploadFamilyMemberDocument(
        memberId: String,
        file: okhttp3.MultipartBody.Part,
        documentType: okhttp3.RequestBody,
        side: okhttp3.RequestBody,
    ): IdentityDocUploadResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun downloadFamilyMemberDocument(memberId: String, familyDocId: String): Response<ResponseBody> = error("ACMS_BASE_URL is not configured.")
    override suspend fun uploadFamilyMemberPhoto(memberId: String, request: FamilyPhotoUploadRequest): FamilyPhotoUploadResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun getFamilyMemberPhoto(memberId: String): Response<ResponseBody> = error("ACMS_BASE_URL is not configured.")
    override suspend fun createFamilyFaceChallenge(memberId: String, body: Map<String, String>): FaceChallengeResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun submitFamilyFaceStep(memberId: String, request: FamilyFaceStepRequest): FaceStepResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun verifyFamilyFace(memberId: String, request: FamilyFaceVerifyRequest): FamilyFaceVerifyResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun withdrawFamilyBiometric(memberId: String): AccountOkResponse = error("ACMS_BASE_URL is not configured.")
}

private object UnconfiguredCasesApiService : CasesApiService {
    override suspend fun getServices(): List<ServiceCatalogItemDto> = error("ACMS_BASE_URL is not configured.")
    override suspend fun getPublicServices(): List<ServiceCatalogItemDto> = error("ACMS_BASE_URL is not configured.")
    override suspend fun createRequest(idempotencyKey: String, payload: CreateRequestPayload): CreateRequestResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun getMyApplications(page: Int, pageSize: Int, query: String?, serviceCode: String?, status: String?, pay: String?, sort: String?): MyApplicationsPageResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun getRequestProgress(requestId: String): RequestProgressResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun getRequestFormHtml(requestId: String, part: String?): Response<ResponseBody> = error("ACMS_BASE_URL is not configured.")
    override suspend fun getPassportPaths(): PassportPathsResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun createPassportDraft(request: CreatePassportDraftRequest): PassportApplicationResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun updatePassportApplication(requestId: String, request: PatchPassportRequest): PassportApplicationResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun getCaseDocuments(requestId: String): CaseDocumentsResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun uploadCaseDocument(file: okhttp3.MultipartBody.Part, requestId: okhttp3.RequestBody, category: okhttp3.RequestBody): CaseDocumentUploadResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun getCaseDocumentBytes(documentId: String, view: Int?): Response<ResponseBody> = error("ACMS_BASE_URL is not configured.")
    override suspend fun getTariffs(): TariffsResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun getRate(): ExchangeRateResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun trackPublic(trackingCode: String): PublicTrackResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun verifySignedDocument(signedToken: String): DocumentVerifyResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun submitComplaint(request: ComplaintRequest): ComplaintResponse = error("ACMS_BASE_URL is not configured.")
}

private object UnconfiguredOfficialAndBillingApiService : OfficialAndBillingApiService {
    override suspend fun getOfficialStatus(requestId: String, status: Int): OfficialStatusResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun getOfficialPreviewHtml(requestId: String, lang: String): Response<ResponseBody> = error("ACMS_BASE_URL is not configured.")
    override suspend fun postOfficialPhoto(request: OfficialPhotoActionRequest): OfficialActionResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun postOfficialRows(request: OfficialRowsActionRequest): OfficialActionResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun postOfficialSign(request: OfficialSignActionRequest): OfficialActionResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun postOfficialUnsign(request: OfficialUnsignActionRequest): OfficialActionResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun postOfficialGenerate(request: OfficialGenerateActionRequest): OfficialActionResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun downloadDocument(documentId: String, view: Int?): Response<ResponseBody> = error("ACMS_BASE_URL is not configured.")
    override suspend fun getInvoices(trackingCode: String): InvoicesListResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun createOrReuseInvoice(request: CreateInvoiceRequest): InvoiceDto = error("ACMS_BASE_URL is not configured.")
    override suspend fun getPaymentCapabilities(): PayCapabilitiesResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun getManualPayAccount(): ManualPayAccountResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun submitManualPayment(
        receipt: okhttp3.MultipartBody.Part,
        trackingCode: okhttp3.RequestBody,
        receiptRef: okhttp3.RequestBody,
        paidAt: okhttp3.RequestBody,
        bankName: okhttp3.RequestBody,
        note: okhttp3.RequestBody?,
    ): ManualPaySubmitResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun startGatewayPayment(request: GatewayPayRequest): GatewayPayResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun getLatestPaymentStatus(trackingCode: String): LatestPaymentResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun getReceiptDetails(trackingCode: String): ReceiptDetailsResponse = error("ACMS_BASE_URL is not configured.")
}

private object UnconfiguredPortalFeaturesApiService : PortalFeaturesApiService {
    override suspend fun getAppointments(): List<AppointmentDto> = error("ACMS_BASE_URL is not configured.")
    override suspend fun getAppointmentSlots(consulateId: String, serviceId: String, days: Int): List<AppointmentSlotDto> = error("ACMS_BASE_URL is not configured.")
    override suspend fun recommendAppointments(consulateId: String, serviceId: String, period: String, preferredDate: String?): AppointmentRecommendResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun bookAppointment(request: BookAppointmentRequest): BookAppointmentResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun rescheduleAppointment(appointmentId: String, request: RescheduleAppointmentRequest): RescheduleAppointmentResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun cancelAppointment(appointmentId: String): PortalOkResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun getAppointmentSlipHtml(appointmentId: String): Response<ResponseBody> = error("ACMS_BASE_URL is not configured.")
    override suspend fun getMobileMessages(): MobileMessagesResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun startServiceVerificationSession(request: ServiceVerifySessionRequest): ServiceVerifySessionResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun issueServiceVerificationChallenge(request: ServiceVerifyChallengeRequest): ServiceVerifyChallengeResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun createV1BiometricChallenge(request: CreateV1BiometricRequest): CreateV1BiometricResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun uploadV1Face(biometricId: String, face: okhttp3.MultipartBody.Part): V1BiometricStatusResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun uploadV1Phrase(biometricId: String, phrase: okhttp3.MultipartBody.Part): V1BiometricStatusResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun getV1BiometricStatus(biometricId: String): V1BiometricStatusResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun calculateTransferQuote(fromCurrency: String, toCurrency: String, amount: Double): TransferQuoteResponse = error("ACMS_BASE_URL is not configured.")
    override suspend fun submitTransfer(request: SubmitTransferRequest): SubmitTransferResponse = error("ACMS_BASE_URL is not configured.")
}
