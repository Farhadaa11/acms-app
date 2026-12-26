package com.example.ui.registration

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.guideTarget
import com.example.localization.*
import com.example.registration.*

internal fun AcmsLanguage.tr(fa: String, ps: String, en: String) =
    when (this) {
        AcmsLanguage.PASHTO -> ps
        AcmsLanguage.ENGLISH -> en
        else -> fa
    }

@Composable
fun CitizenSignup(
    language: AcmsLanguage,
    repository: AcmsRegistrationRepository,
    onProceedToLogin: () -> Unit,
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val engine = remember { NativeFace.shared(context) }
    val vm: RegistrationViewModel =
        viewModel(factory = RegistrationViewModel.Factory(repository, engine, language))
    val state by vm.uiState.collectAsState()
    val s = AcmsRegistrationStringCatalog.forLanguage(language)
    val l = language
    LaunchedEffect(language) { vm.setLanguage(language) }
    var page by remember { mutableIntStateOf(0) }
    val step =
        when (state.stage) {
            RegistrationStage.CONSENT_AND_CHALLENGE -> page
            RegistrationStage.EMAIL_OTP -> 4
            RegistrationStage.COMPLETED -> 5
            else -> 3
        }
    // A field error belongs on the editable page, never on the camera summary.
    LaunchedEffect(state.fieldErrors, step, state.stage) {
        if (step <= 3 && state.fieldErrors.isNotEmpty() &&
            (state.stage == RegistrationStage.IDENTITY_FORM ||
                state.stage == RegistrationStage.CONSENT_AND_CHALLENGE)) {
            val target = state.fieldErrors.keys.minOf(::registrationPage)
            if (step > target) {
                page = target
                if (state.stage == RegistrationStage.IDENTITY_FORM) vm.editProfile()
            }
        }
    }
    var resume by remember { mutableStateOf(false) }
    if (resume) {
        var email by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { resume = false },
            title = { Text(titlesForEmail(language)) },
            text = {
                OutlinedTextField(
                    email,
                    { email = it },
                    label = { Text(s.emailLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                )
            },
            confirmButton = {
                Button(
                    {
                        resume = false
                        vm.resumeVerification(email)
                    },
                    enabled = com.example.auth.InputValidator.validateEmail(email.trim()),
                ) {
                    Text(s.resendEmailButton)
                }
            },
        )
    }
    fun back() {
        if (state.isSubmitting) return
        when (step) {
            0,
            4,
            5 -> onNavigateBack()
            3 -> {
                vm.editProfile()
                page = 2
            }
            else -> page--
        }
    }
    BackHandler { back() }
    val titles =
        listOf(
            l.tr("هویت و محل سکونت", "پېژندنه او استوګنځای", "Identity and address"),
            l.tr("اطلاعات حساب", "د حساب معلومات", "Account details"),
            l.tr("عکس و مدارک", "انځور او اسناد", "Photo and documents"),
            l.tr("تأیید چهره", "د مخ تایید", "Face verification"),
            l.tr("تأیید ایمیل", "د برېښنالیک تایید", "Verify email"),
            s.stageCompletedTitle,
        )
    val blue = Color(0xFF075BE8)
    MaterialTheme(
        colorScheme =
            lightColorScheme(
                primary = blue,
                onSurface = Color(0xFF102953),
                outline = Color(0xFFA8BDDB),
                surface = Color.White,
                surfaceVariant = Color(0xFFE7F2FF),
            )
    ) {
        Column(
            Modifier.fillMaxSize()
                .testTag("citizen_signup")
                .background(Brush.verticalGradient(listOf(Color(0xFF034CD6), Color(0xFF0089FB))))
                .systemBarsPadding()
                .imePadding()
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(::back, Modifier.testTag("signup_close")) {
                    Text(s.backButtonCd, color = Color.White)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    "ACMS    •    ${(step+1).coerceAtMost(5)} / 5",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(5) { i ->
                    Box(
                        Modifier.weight(1f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (i <= step) Color(0xFF82FCE1) else Color.White.copy(.28f)
                            )
                    )
                }
            }
            AnimatedContent(step, label = "signup heading") { index ->
                Text(
                    titles[index],
                    Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
            Surface(
                Modifier.fillMaxWidth().weight(1f),
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            ) {
                key(step, state.stage) {
                    val scroll = rememberScrollState()
                    Column(
                        Modifier.verticalScroll(scroll).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (step < 3) {
                            Text(
                                when (step) {
                                    0 ->
                                        l.tr(
                                            "اطلاعات را مطابق مدرک هویتی بنویسید.",
                                            "معلومات د پېژندپاڼې له مخې ولیکئ.",
                                            "Use the details on your identity document.",
                                        )
                                    1 ->
                                        l.tr(
                                            "ایمیلی وارد کنید که به آن دسترسی دارید.",
                                            "خپل فعال برېښنالیک ولیکئ.",
                                            "Use an email you can access.",
                                        )
                                    else ->
                                        l.tr(
                                            "تصاویر روشن و بدون بازتاب انتخاب کنید.",
                                            "روښانه انځورونه غوره کړئ.",
                                            "Choose clear photos without glare.",
                                        )
                                },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (step == 0)
                                TextButton({ resume = true }) { Text(titlesForEmail(language)) }
                            RegistrationIdentityFormSection(
                                state,
                                s,
                                vm::onTrackChanged,
                                vm::updateForm,
                                vm::onPortraitValidated,
                                vm::onDocumentImageSelected,
                                vm::onPhotoFeeConsentChanged,
                                vm::onBiometricConsentChanged,
                                step,
                            )
                        }
                        val issue =
                            state.serverErrorMessage
                                ?: when {
                                    state.localErrorKey in listOf("one_face", "photo_error") ->
                                        l.tr(
                                            "یک تصویر واضح با یک چهره انتخاب کنید.",
                                            "یو روښانه انځور له یوه مخ سره غوره کړئ.",
                                            "Choose a clear image with one face.",
                                        )
                                    state.localErrorKey == "invalid_otp" -> s.fieldInvalidError
                                    "password" in state.fieldErrors -> s.passwordPolicyHint
                                    "photo" in state.fieldErrors -> s.photoRequiredError
                                    "docDescriptor" in state.fieldErrors -> s.docDescriptorRequiredError
                                    "consent" in state.fieldErrors || "photoFeeConsent" in state.fieldErrors -> s.consentRequiredError
                                    state.fieldErrors.isNotEmpty() -> s.fieldInvalidError
                                    state.localErrorKey != null ->
                                        l.tr(
                                            "ارتباط برقرار نشد. دوباره تلاش کنید.",
                                            "اړیکه ټینګه نه شوه. بیا هڅه وکړئ.",
                                            "Connection failed. Try again.",
                                        )
                                    else -> null
                                }
                        if (issue != null) Text(issue, color = MaterialTheme.colorScheme.error)
                        if (state.isSubmitting) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        } else
                            when (step) {
                                0,
                                1,
                                2 ->
                                    Action(
                                        if (step == 2) titles[3]
                                        else l.tr("ادامه", "دوام", "Continue")
                                    ) {
                                        if (vm.validatePage(step)) {
                                            if (step == 2) vm.startBiometricChallenge() else page++
                                        }
                                    }
                                3 ->
                                    when {
                                        state.stage == RegistrationStage.IDENTITY_FORM -> {
                                            Text(
                                                state.form.fullName,
                                                style = MaterialTheme.typography.titleLarge,
                                            )
                                            Text(state.form.email)
                                            Action(
                                                s.submitRegistrationButton,
                                                vm::submitRegistrationForm,
                                            )
                                        }
                                        issue != null ||
                                            state.biometricBannerKind !=
                                                BiometricBannerKind.NONE -> {
                                            Text(
                                                when (state.biometricBannerKind) {
                                                    BiometricBannerKind.LOCKED ->
                                                        s.lockedChallengeHint
                                                    BiometricBannerKind.STEPS_RESET ->
                                                        s.resetStepsHint
                                                    BiometricBannerKind.INVALID_OR_BUSY ->
                                                        s.busyChallengeHint
                                                    else -> s.softRetryHint
                                                }
                                            )
                                            Action(s.restartChallengeButton, vm::retryCapture)
                                        }
                                        else -> {
                                            Text(
                                                "${(state.activeFaceStage?.ordinal ?: 0)+1} / 3  ·  " +
                                                    l.tr(
                                                        "گوشی را ثابت نگه دارید",
                                                        "موبایل ثابت وساتئ",
                                                        "Keep your phone still",
                                                    )
                                            )
                                            SignupCamera(engine, state, s) {
                                                vm.captureAndSubmitFaceStage(it)
                                            }
                                        }
                                    }
                                4 -> {
                                    val pending = state.challengeId.isBlank()
                                    Text(
                                        if (pending)
                                            l.tr(
                                                "تأیید ایمیل تکمیل نشده است. ارسال مجدد را بزنید.",
                                                "برېښنالیک نه دی تایید شوی. کوډ بیا ولېږئ.",
                                                "Email verification is pending. Tap Resend to request a code.",
                                            )
                                        else s.emailOtpDescription
                                    )
                                    Text(state.registeredEmail, fontWeight = FontWeight.Bold)
                                    if (!pending) {
                                        OutlinedTextField(
                                            state.emailOtpCode,
                                            vm::onEmailOtpChanged,
                                            Modifier.fillMaxWidth().guideTarget("verify"),
                                            label = { Text(s.emailOtpCodeLabel) },
                                            keyboardOptions =
                                                KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                        )
                                        Action(s.verifyEmailButton, vm::verifyEmailCode)
                                    }
                                    TextButton(
                                        vm::resendEmailOtp,
                                        enabled = state.resendCooldownSeconds == 0,
                                    ) {
                                        Text(
                                            if (state.resendCooldownSeconds == 0)
                                                s.resendEmailButton
                                            else
                                                s.resendCooldownFormat.format(
                                                    state.resendCooldownSeconds
                                                )
                                        )
                                    }
                                }
                                else -> {
                                    if (state.reviewStatus != null) IdentityReviewCard(state.reviewStatus, l, state.reviewNote)
                                    else Text(s.registrationCompletedBody)
                                    Action(s.proceedToLoginButton, onProceedToLogin)
                                }
                            }
                        Spacer(Modifier.height(68.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun Action(label: String, action: () -> Unit) {
    Button(
        action,
        Modifier.fillMaxWidth().heightIn(min = 54.dp).guideTarget("submit"),
        shape = RoundedCornerShape(18.dp),
    ) {
        Text(label, fontWeight = FontWeight.Bold)
    }
}

private fun titlesForEmail(l: AcmsLanguage) =
    l.tr("ادامهٔ تأیید ایمیل", "د برېښنالیک تایید ته دوام ورکړئ", "Resume email verification")
