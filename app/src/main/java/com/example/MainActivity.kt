package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.consular.ConsularRepository
import com.example.core.di.AcmsAppContainer
import com.example.ui.login.AcmsLoginScreen
import com.example.ui.login.AcmsWelcomeScreen
import com.example.ui.login.AuthTab
import com.example.ui.login.DeviceManagementScreen
import com.example.ui.login.ForgotPasswordScreen
import com.example.ui.account.AccountManagementScreen
import com.example.ui.account.AccountViewModel
import com.example.ui.billing.BillingScreen
import com.example.ui.billing.BillingViewModel
import com.example.ui.billing.OfficialFormScreen
import com.example.ui.billing.OfficialFormViewModel
import com.example.ui.cases.CasesAndServicesScreen
import com.example.ui.cases.CasesViewModel
import com.example.ui.login.LoginViewModel
import com.example.ui.login.PortalHomeScreen
import com.example.ui.portal.AppointmentsAndTransfersViewModel
import com.example.ui.portal.AppointmentsScreen
import com.example.ui.portal.BiometricChallengesScreen
import com.example.ui.portal.BiometricVerifyViewModel
import com.example.ui.portal.MessagesAndTransfersScreen
import com.example.ui.registration.RegistrationScreen
import com.example.ui.registration.RegistrationViewModel
import com.example.ui.services.ConsularServicesScreen
import com.example.ui.services.ConsularServicesViewModel
import com.example.ui.theme.AcmsCitizenTheme
import com.example.webportal.AcmsWebPortalScreen
import com.example.webportal.AcmsWebPortalViewModel

object AcmsRoutes {
    const val ROUTE_WELCOME = "welcome"
    const val ROUTE_LOGIN = "login"
    const val ROUTE_REGISTER = "register"
    const val ROUTE_FORGOT_PASSWORD = "forgot_password"
    const val ROUTE_PORTAL = "portal"
    const val ROUTE_SERVICES = "consular_services"
    const val ROUTE_CASES = "cases_and_services"
    const val ROUTE_OFFICIAL_FORM = "official_form"
    const val ROUTE_BILLING = "billing_payments"
    const val ROUTE_APPOINTMENTS = "appointments"
    const val ROUTE_MESSAGES_TRANSFERS = "messages_transfers"
    const val ROUTE_BIOMETRICS = "biometrics"
    const val ROUTE_DEVICES = "devices_security"
    const val ROUTE_ACCOUNT = "account_management"
    const val ROUTE_WEB_PORTAL = "web_portal"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = AcmsAppContainer(applicationContext)

        setContent {
            val viewModel: LoginViewModel = viewModel(
                factory = LoginViewModel.Factory(
                    authRepository = container.authRepository,
                    sessionStorage = container.sessionStore,
                    systemHealthRepository = container.systemHealthRepository,
                    sessionManager = container.sessionManager,
                ),
            )
            val consularViewModel: ConsularServicesViewModel = viewModel(
                factory = ConsularServicesViewModel.Factory(container.consularRepository),
            )
            val registrationViewModel: RegistrationViewModel = viewModel(
                factory = RegistrationViewModel.Factory(
                    repository = container.registrationRepository,
                    descriptorExtractor = container.faceDescriptorExtractor,
                ),
            )
            val accountViewModel: AccountViewModel = viewModel(
                factory = AccountViewModel.Factory(
                    repository = container.accountRepository,
                    descriptorExtractor = container.faceDescriptorExtractor,
                ),
            )
            val casesViewModel: CasesViewModel = viewModel(
                factory = CasesViewModel.Factory(repository = container.casesRepository),
            )
            val officialFormViewModel: OfficialFormViewModel = viewModel(
                factory = OfficialFormViewModel.Factory(repository = container.officialAndBillingRepository),
            )
            val billingViewModel: BillingViewModel = viewModel(
                factory = BillingViewModel.Factory(repository = container.officialAndBillingRepository),
            )
            val portalWorkspaceViewModel: AppointmentsAndTransfersViewModel = viewModel(
                factory = AppointmentsAndTransfersViewModel.Factory(repository = container.portalFeaturesRepository),
            )
            val biometricVerifyViewModel: BiometricVerifyViewModel = viewModel(
                factory = BiometricVerifyViewModel.Factory(repository = container.portalFeaturesRepository),
            )
            AcmsCitizenTheme {
                AcmsCitizenApp(
                    viewModel = viewModel,
                    consularViewModel = consularViewModel,
                    registrationViewModel = registrationViewModel,
                    accountViewModel = accountViewModel,
                    casesViewModel = casesViewModel,
                    officialFormViewModel = officialFormViewModel,
                    billingViewModel = billingViewModel,
                    portalWorkspaceViewModel = portalWorkspaceViewModel,
                    biometricVerifyViewModel = biometricVerifyViewModel,
                )
            }
        }
    }
}

@Composable
fun AcmsCitizenApp(
    viewModel: LoginViewModel,
    consularViewModel: ConsularServicesViewModel? = null,
    registrationViewModel: RegistrationViewModel? = null,
    accountViewModel: AccountViewModel? = null,
    casesViewModel: CasesViewModel? = null,
    officialFormViewModel: OfficialFormViewModel? = null,
    billingViewModel: BillingViewModel? = null,
    portalWorkspaceViewModel: AppointmentsAndTransfersViewModel? = null,
    biometricVerifyViewModel: BiometricVerifyViewModel? = null,
    onLaunchRegistration: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val appContainer = androidx.compose.runtime.remember(context) {
        AcmsAppContainer(context.applicationContext)
    }
    val activeConsularViewModel = consularViewModel ?: viewModel(
        factory = ConsularServicesViewModel.Factory(appContainer.consularRepository),
    )
    val activeRegistrationViewModel = registrationViewModel ?: viewModel(
        factory = RegistrationViewModel.Factory(
            repository = appContainer.registrationRepository,
            descriptorExtractor = appContainer.faceDescriptorExtractor,
        ),
    )
    val activeAccountViewModel = accountViewModel ?: viewModel(
        factory = AccountViewModel.Factory(
            repository = appContainer.accountRepository,
            descriptorExtractor = appContainer.faceDescriptorExtractor,
        ),
    )
    val activeCasesViewModel = casesViewModel ?: viewModel(
        factory = CasesViewModel.Factory(repository = appContainer.casesRepository),
    )
    val activeOfficialFormViewModel = officialFormViewModel ?: viewModel(
        factory = OfficialFormViewModel.Factory(repository = appContainer.officialAndBillingRepository),
    )
    val activeBillingViewModel = billingViewModel ?: viewModel(
        factory = BillingViewModel.Factory(repository = appContainer.officialAndBillingRepository),
    )
    val activePortalWorkspaceViewModel = portalWorkspaceViewModel ?: viewModel(
        factory = AppointmentsAndTransfersViewModel.Factory(repository = appContainer.portalFeaturesRepository),
    )
    val activeBiometricVerifyViewModel = biometricVerifyViewModel ?: viewModel(
        factory = BiometricVerifyViewModel.Factory(repository = appContainer.portalFeaturesRepository),
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val consularUiState by activeConsularViewModel.uiState.collectAsStateWithLifecycle()
    val regUiState by activeRegistrationViewModel.uiState.collectAsStateWithLifecycle()
    val accountUiState by activeAccountViewModel.uiState.collectAsStateWithLifecycle()
    val casesUiState by activeCasesViewModel.uiState.collectAsStateWithLifecycle()
    val officialUiState by activeOfficialFormViewModel.uiState.collectAsStateWithLifecycle()
    val billingUiState by activeBillingViewModel.uiState.collectAsStateWithLifecycle()
    val portalUiState by activePortalWorkspaceViewModel.uiState.collectAsStateWithLifecycle()
    val bioUiState by activeBiometricVerifyViewModel.uiState.collectAsStateWithLifecycle()
    val webPortalViewModel: AcmsWebPortalViewModel = viewModel(
        factory = AcmsWebPortalViewModel.Factory(),
    )
    val navController = rememberNavController()

    LaunchedEffect(uiState.language) {
        activeRegistrationViewModel.setLanguage(uiState.language)
        activeAccountViewModel.setLanguage(uiState.language)
        activeCasesViewModel.setLanguage(uiState.language)
        activeOfficialFormViewModel.setLanguage(uiState.language)
        activeBillingViewModel.setLanguage(uiState.language)
        activePortalWorkspaceViewModel.setLanguage(uiState.language)
        activeBiometricVerifyViewModel.setLanguage(uiState.language)
        webPortalViewModel.setLanguage(uiState.language)
    }

    LaunchedEffect(uiState.session) {
        activeCasesViewModel.setAuthenticated(uiState.session != null)
        if (uiState.session != null) {
            activePortalWorkspaceViewModel.refreshPortalSummary()
        }
        val currentRoute = navController.currentDestination?.route
        if (uiState.session != null &&
            currentRoute in setOf(null, AcmsRoutes.ROUTE_WELCOME, AcmsRoutes.ROUTE_LOGIN, AcmsRoutes.ROUTE_FORGOT_PASSWORD)
        ) {
            navController.navigate(AcmsRoutes.ROUTE_PORTAL) {
                popUpTo(AcmsRoutes.ROUTE_WELCOME) { inclusive = true }
                launchSingleTop = true
            }
        } else if (uiState.session == null &&
            currentRoute in setOf(
                AcmsRoutes.ROUTE_PORTAL,
                AcmsRoutes.ROUTE_DEVICES,
                AcmsRoutes.ROUTE_ACCOUNT,
                AcmsRoutes.ROUTE_OFFICIAL_FORM,
                AcmsRoutes.ROUTE_BILLING,
                AcmsRoutes.ROUTE_APPOINTMENTS,
                AcmsRoutes.ROUTE_MESSAGES_TRANSFERS,
                AcmsRoutes.ROUTE_BIOMETRICS,
            )
        ) {
            navController.navigate(AcmsRoutes.ROUTE_WELCOME) {
                popUpTo(AcmsRoutes.ROUTE_PORTAL) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    CompositionLocalProvider(com.example.localization.LocalFormLanguage provides uiState.language, LocalLayoutDirection provides uiState.language.layoutDirection) {
        val current by navController.currentBackStackEntryAsState()
        VoiceGuide(current?.destination?.route, uiState.language) {
            NavHost(
                navController = navController,
                startDestination = AcmsRoutes.ROUTE_WELCOME,
            ) {
                composable(AcmsRoutes.ROUTE_WELCOME) {
                    AcmsWelcomeScreen(
                        selectedLanguage = uiState.language,
                        onLanguageSelected = viewModel::selectLanguage,
                        onNavigateToLogin = {
                            viewModel.selectTab(AuthTab.LOGIN)
                            navController.navigate(AcmsRoutes.ROUTE_LOGIN) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToRegister = {
                            if (onLaunchRegistration != null) {
                                onLaunchRegistration()
                            } else {
                                navController.navigate(AcmsRoutes.ROUTE_REGISTER) {
                                    launchSingleTop = true
                                }
                            }
                        },
                        onNavigateToServices = {
                            navController.navigate(AcmsRoutes.ROUTE_CASES) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToWebPortal = {
                            navController.navigate(AcmsRoutes.ROUTE_WEB_PORTAL) {
                                launchSingleTop = true
                            }
                        },
                        serverHealthStatus = uiState.serverHealthStatus,
                        onRefreshServerHealth = viewModel::refreshServerHealth,
                    )
                }

                composable(AcmsRoutes.ROUTE_WEB_PORTAL) {
                    AcmsWebPortalScreen(
                        viewModel = webPortalViewModel,
                        onNavigateBackToNative = { navController.popBackStack() },
                    )
                }

                composable(AcmsRoutes.ROUTE_REGISTER) {
                    RegistrationScreen(
                        uiState = regUiState,
                        onBiometricConsentChanged = activeRegistrationViewModel::onBiometricConsentChanged,
                        onPhotoFeeConsentChanged = activeRegistrationViewModel::onPhotoFeeConsentChanged,
                        onStartChallenge = activeRegistrationViewModel::startBiometricChallenge,
                        onRestartChallenge = activeRegistrationViewModel::restartChallenge,
                        onCameraLabelResolved = activeRegistrationViewModel::onCameraLabelResolved,
                        onTelemetrySample = activeRegistrationViewModel::onTelemetrySample,
                        onCaptureStage = activeRegistrationViewModel::captureAndSubmitFaceStage,
                        onTrackChanged = activeRegistrationViewModel::onTrackChanged,
                        onUpdateForm = activeRegistrationViewModel::updateForm,
                        onPortraitValidated = activeRegistrationViewModel::onPortraitValidated,
                        onDocumentBytesSelected = activeRegistrationViewModel::onDocumentImageSelected,
                        onSubmitRegistrationForm = activeRegistrationViewModel::submitRegistrationForm,
                        onEmailOtpChanged = activeRegistrationViewModel::onEmailOtpChanged,
                        onVerifyEmail = activeRegistrationViewModel::verifyEmailCode,
                        onResendEmail = activeRegistrationViewModel::resendEmailOtp,
                        onProceedToLogin = {
                            viewModel.selectTab(AuthTab.LOGIN)
                            navController.navigate(AcmsRoutes.ROUTE_LOGIN) {
                                popUpTo(AcmsRoutes.ROUTE_REGISTER) { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                        onNavigateBack = { navController.popBackStack() },
                    )
                }

                composable(AcmsRoutes.ROUTE_LOGIN) {
                    AcmsLoginScreen(
                        uiState = uiState,
                        onLanguageSelected = viewModel::selectLanguage,
                        onTabSelected = viewModel::selectTab,
                        onIdentifierChanged = viewModel::onIdentifierChanged,
                        onPasswordChanged = viewModel::onPasswordChanged,
                        onTogglePasswordVisibility = viewModel::togglePasswordVisibility,
                        onRememberMeChanged = viewModel::onRememberMeChanged,
                        onLoginSubmit = viewModel::submitLogin,
                        onForgotPasswordClick = {
                            viewModel.prepareForgotPassword()
                            navController.navigate(AcmsRoutes.ROUTE_FORGOT_PASSWORD) {
                                launchSingleTop = true
                            }
                        },
                        onOpenRegistrationFlow = {
                            if (onLaunchRegistration != null) {
                                onLaunchRegistration()
                            } else {
                                navController.navigate(AcmsRoutes.ROUTE_REGISTER) {
                                    launchSingleTop = true
                                }
                            }
                        },
                        onBackToWelcome = { navController.popBackStack() },
                        onMfaCodeChanged = viewModel::onMfaCodeChanged,
                        onMfaSubmit = viewModel::submitMfaVerification,
                        onCancelChallenge = viewModel::cancelAuthChallenge,
                    )
                }

                composable(AcmsRoutes.ROUTE_FORGOT_PASSWORD) {
                    ForgotPasswordScreen(
                        uiState = uiState,
                        onIdentifierChanged = viewModel::onForgotIdentifierChanged,
                        onChannelSelected = viewModel::onRecoveryChannelSelected,
                        onSubmitStart = viewModel::submitRecoveryStart,
                        onCodeChanged = viewModel::onRecoveryCodeChanged,
                        onSubmitCodeVerification = viewModel::submitRecoveryCodeVerification,
                        onNewPasswordChanged = viewModel::onRecoveryNewPasswordChanged,
                        onConfirmPasswordChanged = viewModel::onRecoveryConfirmPasswordChanged,
                        onSubmitPasswordReset = viewModel::submitRecoveryPasswordReset,
                        onRestartRecovery = viewModel::prepareForgotPassword,
                        onNavigateBack = { navController.popBackStack() },
                    )
                }

                composable(AcmsRoutes.ROUTE_PORTAL) {
                    PortalHomeScreen(
                        uiState = uiState,
                        onLogout = viewModel::logout,
                        onLogoutAll = viewModel::logoutAll,
                        onRefreshProfile = {
                            viewModel.refreshCurrentUser()
                            activePortalWorkspaceViewModel.refreshPortalSummary()
                        },
                        onOpenConsularServices = {
                            navController.navigate(AcmsRoutes.ROUTE_CASES) {
                                launchSingleTop = true
                            }
                        },
                        onOpenDevicesAndSecurity = {
                            navController.navigate(AcmsRoutes.ROUTE_DEVICES) {
                                launchSingleTop = true
                            }
                        },
                        onOpenAccountManagement = {
                            navController.navigate(AcmsRoutes.ROUTE_ACCOUNT) {
                                launchSingleTop = true
                            }
                        },
                        onOpenAppointments = {
                            navController.navigate(AcmsRoutes.ROUTE_APPOINTMENTS) {
                                launchSingleTop = true
                            }
                        },
                        onOpenMessagesAndTransfers = {
                            navController.navigate(AcmsRoutes.ROUTE_MESSAGES_TRANSFERS) {
                                launchSingleTop = true
                            }
                        },
                        onOpenBiometrics = {
                            navController.navigate(AcmsRoutes.ROUTE_BIOMETRICS) {
                                launchSingleTop = true
                            }
                        },
                        portalWorkspaceState = portalUiState,
                    )
                }

                composable(AcmsRoutes.ROUTE_ACCOUNT) {
                    AccountManagementScreen(
                        uiState = accountUiState,
                        onLoadAccount = activeAccountViewModel::loadAccount,
                        onSelectTab = activeAccountViewModel::selectTab,
                        onUpdateProfile = activeAccountViewModel::updateProfileDraft,
                        onSaveProfile = activeAccountViewModel::saveProfile,
                        onPasswordFieldsChanged = activeAccountViewModel::onPasswordFieldsChanged,
                        onSubmitPasswordChange = activeAccountViewModel::submitPasswordChange,
                        onLoadIdentityDocs = activeAccountViewModel::loadIdentityDocs,
                        onSetUploadDocOptions = activeAccountViewModel::setUploadDocOptions,
                        onUploadIdentityDoc = activeAccountViewModel::uploadIdentityDoc,
                        onPreviewIdentityDoc = activeAccountViewModel::previewIdentityDoc,
                        onDeleteIdentityDoc = activeAccountViewModel::deleteIdentityDoc,
                        onClosePreview = activeAccountViewModel::closePreview,
                        onLoadAccountPhoto = activeAccountViewModel::loadAccountFacePhoto,
                        onWithdrawBiometric = activeAccountViewModel::withdrawBiometricConsent,
                        onGenerateRubikaCode = activeAccountViewModel::generateRubikaCode,
                        onUnlinkRubika = activeAccountViewModel::unlinkRubika,
                        onHouseholdChanged = activeAccountViewModel::updateHouseholdType,
                        onUpdateNewMember = activeAccountViewModel::updateNewMemberForm,
                        onAddMember = activeAccountViewModel::addFamilyMember,
                        onSelectMember = activeAccountViewModel::selectFamilyMember,
                        onDeleteMember = activeAccountViewModel::deleteFamilyMember,
                        onUploadMemberDoc = activeAccountViewModel::uploadFamilyMemberDoc,
                        onUploadMemberPhoto = activeAccountViewModel::uploadFamilyMemberPhoto,
                        onVerifyMemberBiometric = activeAccountViewModel::runFamilyMemberBiometricVerify,
                        onWithdrawMemberBiometric = activeAccountViewModel::withdrawFamilyBiometric,
                        onRequireRelogin = {
                            activeAccountViewModel.acknowledgeReloginHandled()
                            viewModel.logout()
                        },
                        onNavigateBack = { navController.popBackStack() },
                    )
                }

                composable(AcmsRoutes.ROUTE_DEVICES) {
                    DeviceManagementScreen(
                        language = uiState.language,
                        devicesState = uiState.devicesState,
                        phoneVerificationState = uiState.phoneVerification,
                        currentDeviceId = uiState.session?.deviceId,
                        onLoadDevices = viewModel::loadDevices,
                        onRevokeDevice = viewModel::revokeDevice,
                        onLogoutAll = viewModel::logoutAll,
                        onStartPhoneVerification = viewModel::startPhoneVerification,
                        onPhoneCodeChanged = viewModel::onPhoneVerificationCodeChanged,
                        onSubmitPhoneVerification = viewModel::submitPhoneVerificationCode,
                        onNavigateBack = { navController.popBackStack() },
                    )
                }

                composable(AcmsRoutes.ROUTE_SERVICES) {
                    ConsularServicesScreen(
                        language = uiState.language,
                        uiState = consularUiState,
                        onLanguageSelected = viewModel::selectLanguage,
                        onSelectService = activeConsularViewModel::selectService,
                        onFieldChanged = activeConsularViewModel::onFieldValueChanged,
                        onTrackingCodeChanged = activeConsularViewModel::onTrackingCodeChanged,
                        onSubmitServiceRequest = activeConsularViewModel::submitServiceRequest,
                        onCheckServiceResult = activeConsularViewModel::checkServiceResult,
                        onNavigateBack = { navController.popBackStack() },
                    )
                }

                composable(AcmsRoutes.ROUTE_CASES) {
                    CasesAndServicesScreen(
                        uiState = casesUiState,
                        onSelectTab = activeCasesViewModel::selectTab,
                        onReloadServices = activeCasesViewModel::loadServices,
                        onSelectService = activeCasesViewModel::selectService,
                        onFormFieldChanged = activeCasesViewModel::onFormFieldChanged,
                        onNotesChanged = activeCasesViewModel::onNotesChanged,
                        onRefreshSubmissionKey = activeCasesViewModel::refreshSubmissionKey,
                        onSubmitCaseRequest = activeCasesViewModel::submitDynamicRequest,
                        onSearchQueryChanged = activeCasesViewModel::onSearchQueryChanged,
                        onToggleSortOld = activeCasesViewModel::toggleSortOld,
                        onLoadMyApplications = activeCasesViewModel::loadMyApplications,
                        onOpenCaseProgress = activeCasesViewModel::openCaseProgress,
                        onOpenCaseDocuments = activeCasesViewModel::openCaseDocuments,
                        onUploadCaseDocument = activeCasesViewModel::uploadCaseDocument,
                        onPreviewCaseDocument = activeCasesViewModel::previewCaseDocument,
                        onOpenRequestFormHtml = activeCasesViewModel::openRequestFormHtml,
                        onCloseOverlays = activeCasesViewModel::closeOverlays,
                        onSelectPassportPath = activeCasesViewModel::selectPassportPath,
                        onPassportFieldChanged = activeCasesViewModel::onPassportFieldChanged,
                        onAddPassportFamilyEntry = activeCasesViewModel::addPassportFamilyEntry,
                        onCreatePassportDraft = activeCasesViewModel::createPassportDraft,
                        onSavePassportDraft = { activeCasesViewModel.saveOrSubmitPassport(submit = false) },
                        onSubmitPassportFinal = { activeCasesViewModel.saveOrSubmitPassport(submit = true) },
                        onPublicTrackCodeChanged = activeCasesViewModel::onPublicTrackCodeChanged,
                        onPublicTrackSubmit = activeCasesViewModel::trackPublicCase,
                        onVerifyTokenChanged = activeCasesViewModel::onVerifyTokenChanged,
                        onVerifySubmit = activeCasesViewModel::verifySignedDocument,
                        onComplaintChanged = activeCasesViewModel::onComplaintChanged,
                        onComplaintSubmit = activeCasesViewModel::submitComplaint,
                        onOpenOfficialForm = { app ->
                            activeOfficialFormViewModel.openForCase(app.id, app.trackingCode)
                            navController.navigate(AcmsRoutes.ROUTE_OFFICIAL_FORM) { launchSingleTop = true }
                        },
                        onOpenBilling = { app ->
                            activeBillingViewModel.openForTrackingCode(app.trackingCode)
                            navController.navigate(AcmsRoutes.ROUTE_BILLING) { launchSingleTop = true }
                        },
                        onOpenAppointments = { app ->
                            activePortalWorkspaceViewModel.openAppointmentsForCase(
                                requestId = app.id,
                                consulateId = app.consulateId,
                                serviceId = app.serviceId,
                                caseStatus = app.status,
                            )
                            navController.navigate(AcmsRoutes.ROUTE_APPOINTMENTS) { launchSingleTop = true }
                        },
                        onOpenBiometrics = { app ->
                            activeBiometricVerifyViewModel.prefillForCase(app.id, app.serviceId)
                            navController.navigate(AcmsRoutes.ROUTE_BIOMETRICS) { launchSingleTop = true }
                        },
                        onNavigateBack = { navController.popBackStack() },
                    )
                }

                composable(AcmsRoutes.ROUTE_OFFICIAL_FORM) {
                    OfficialFormScreen(
                        uiState = officialUiState,
                        onRefreshStatus = activeOfficialFormViewModel::loadStatus,
                        onSelectLang = activeOfficialFormViewModel::selectPreviewLang,
                        onPhotoDocIdChanged = activeOfficialFormViewModel::onPhotoDocIdChanged,
                        onCropChanged = activeOfficialFormViewModel::onCropConfigChanged,
                        onConfirmPhoto = { activeOfficialFormViewModel.confirmPhoto(confirm = true) },
                        onAddTableRow = activeOfficialFormViewModel::addTableRow,
                        onUpdateTableCell = activeOfficialFormViewModel::updateTableCell,
                        onSaveTableRows = activeOfficialFormViewModel::saveTableRows,
                        onSignatureStrokesChanged = activeOfficialFormViewModel::onSignatureStrokesChanged,
                        onClearCanvas = activeOfficialFormViewModel::clearSignatureCanvas,
                        onRequestSignConfirm = activeOfficialFormViewModel::requestSignatureConfirmation,
                        onDismissSignConfirm = activeOfficialFormViewModel::dismissSignatureConfirmation,
                        onConfirmSignSubmit = activeOfficialFormViewModel::submitConfirmedSignature,
                        onUnsign = activeOfficialFormViewModel::unsignForm,
                        onPreviewHtml = activeOfficialFormViewModel::loadHtmlPreview,
                        onGeneratePdf = activeOfficialFormViewModel::generatePdf,
                        onDownloadPdf = activeOfficialFormViewModel::downloadGeneratedPdf,
                        onCloseOverlays = activeOfficialFormViewModel::closeOverlays,
                        onNavigateBack = { navController.popBackStack() },
                    )
                }

                composable(AcmsRoutes.ROUTE_BILLING) {
                    BillingScreen(
                        uiState = billingUiState,
                        onRefreshAll = activeBillingViewModel::refreshAll,
                        onCopiesChanged = activeBillingViewModel::onCopiesChanged,
                        onIssueInvoice = activeBillingViewModel::issueOrReuseInvoice,
                        onManualFormChanged = activeBillingViewModel::onManualFormChanged,
                        onReceiptFileSelected = activeBillingViewModel::onReceiptFileSelected,
                        onSubmitManualPayment = activeBillingViewModel::submitManualPayment,
                        onStartGatewayPayment = activeBillingViewModel::startGatewayPayment,
                        onConsumeExternalUrl = activeBillingViewModel::consumePendingExternalUrl,
                        onCheckLatestPayment = activeBillingViewModel::checkLatestPaymentStatus,
                        onLoadReceipt = activeBillingViewModel::loadReceipt,
                        onCloseReceiptPreview = activeBillingViewModel::closeReceiptPreview,
                        onNavigateBack = { navController.popBackStack() },
                    )
                }

                composable(AcmsRoutes.ROUTE_APPOINTMENTS) {
                    AppointmentsScreen(
                        uiState = portalUiState,
                        onRefresh = activePortalWorkspaceViewModel::loadAppointments,
                        onQueryChanged = activePortalWorkspaceViewModel::onAppointmentQueryChanged,
                        onLoadSlots = activePortalWorkspaceViewModel::loadSlots,
                        onRecommendSlots = activePortalWorkspaceViewModel::recommendSlots,
                        onBookSlot = activePortalWorkspaceViewModel::bookSlot,
                        onSelectSlotForReschedule = activePortalWorkspaceViewModel::selectSlotForReschedule,
                        onRescheduleAppointment = { appt -> activePortalWorkspaceViewModel.rescheduleAppointment(appt) },
                        onCancelAppointment = { appt -> activePortalWorkspaceViewModel.cancelAppointment(appt) },
                        onViewSlip = activePortalWorkspaceViewModel::viewAppointmentSlip,
                        onCloseSlip = activePortalWorkspaceViewModel::closeOverlays,
                        onNavigateBack = { navController.popBackStack() },
                    )
                }

                composable(AcmsRoutes.ROUTE_MESSAGES_TRANSFERS) {
                    MessagesAndTransfersScreen(
                        uiState = portalUiState,
                        onLoadMessages = activePortalWorkspaceViewModel::loadMobileMessages,
                        onTransferFieldChanged = activePortalWorkspaceViewModel::onTransferFieldChanged,
                        onCalculateQuote = activePortalWorkspaceViewModel::calculateTransferQuote,
                        onSubmitTransfer = activePortalWorkspaceViewModel::submitTransfer,
                        onNavigateBack = { navController.popBackStack() },
                    )
                }

                composable(AcmsRoutes.ROUTE_BIOMETRICS) {
                    BiometricChallengesScreen(
                        uiState = bioUiState,
                        onServiceInputsChanged = activeBiometricVerifyViewModel::onServiceVerifyInputsChanged,
                        onStartServiceSession = activeBiometricVerifyViewModel::startServiceVerificationSession,
                        onIssueServiceChallenge = activeBiometricVerifyViewModel::issueServiceChallenge,
                        onV1InputsChanged = activeBiometricVerifyViewModel::onV1InputsChanged,
                        onStartV1Challenge = activeBiometricVerifyViewModel::createV1Challenge,
                        onUploadV1Face = activeBiometricVerifyViewModel::uploadV1Face,
                        onUploadV1Phrase = activeBiometricVerifyViewModel::uploadV1Phrase,
                        onCheckV1Status = activeBiometricVerifyViewModel::checkV1Status,
                        onNavigateBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}
