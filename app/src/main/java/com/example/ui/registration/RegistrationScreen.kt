package com.example.ui.registration

import com.example.guideTarget
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.localization.AcmsRegistrationStringCatalog
import com.example.localization.AcmsRegistrationStrings
import com.example.localization.AcmsStringCatalog
import com.example.registration.RegistrationTrack
import com.example.ui.components.AcmsBrandHeader
import com.example.ui.components.HistoricalBackgroundSlideshow
import com.example.ui.theme.AcmsButtonShape
import com.example.ui.theme.AcmsCardShape
import com.example.ui.theme.AcmsSuccess

@Composable
fun RegistrationScreen(
    uiState: RegistrationUiState,
    onBiometricConsentChanged: (Boolean) -> Unit,
    onPhotoFeeConsentChanged: (Boolean) -> Unit,
    onStartChallenge: () -> Unit,
    onRestartChallenge: () -> Unit,
    onCameraLabelResolved: (String) -> Unit,
    onTelemetrySample: (com.example.registration.CameraTelemetrySample) -> Unit,
    onCaptureStage: () -> Unit,
    onTrackChanged: (RegistrationTrack) -> Unit,
    onUpdateForm: ((RegistrationFormFields) -> RegistrationFormFields, String?) -> Unit,
    onPortraitValidated: (com.example.registration.PhotoValidationResult) -> Unit,
    onDocumentBytesSelected: (ByteArray) -> Unit,
    onSubmitRegistrationForm: () -> Unit,
    onEmailOtpChanged: (String) -> Unit,
    onVerifyEmail: () -> Unit,
    onResendEmail: () -> Unit,
    onProceedToLogin: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = remember(uiState.language) { AcmsStringCatalog.forLanguage(uiState.language) }
    val regStrings = remember(uiState.language) { AcmsRegistrationStringCatalog.forLanguage(uiState.language) }
    val context = LocalContext.current

    BackHandler(onBack = onNavigateBack)

    Box(modifier = modifier.fillMaxSize()) {
        HistoricalBackgroundSlideshow(
            currentPhotoIndex = 0,
            onPhotoIndexChanged = {},
            forceReduceMotion = true,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("registration_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = regStrings.backButtonCd,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Text(
                    text = regStrings.screenTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            AcmsBrandHeader(strings = strings, compactMode = true)
            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp)
                    .testTag("registration_card"),
                shape = AcmsCardShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = regStrings.stepProgressLabel.format(uiState.stage.stepNumber),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    LinearProgressIndicator(
                        progress = { uiState.stage.stepNumber / 6f },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text(
                        text = stageTitle(uiState.stage, regStrings),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    if (uiState.challengeId.isNotBlank()) {
                        Text(
                            text = "${regStrings.challengeIdLabel} ${uiState.challengeId.take(16)}…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    RegistrationBiometricBanner(
                        uiState = uiState,
                        strings = regStrings,
                        onRestartChallenge = onRestartChallenge,
                        onOpenOfficialPortal = {
                            if (uiState.portalFallbackUrl.isNotBlank()) {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(uiState.portalFallbackUrl)),
                                    )
                                }
                            }
                        },
                    )

                    val bannerMsg = uiState.serverErrorMessage ?: when (uiState.localErrorKey) {
                        "consent_required" -> regStrings.consentRequiredError
                        "network_unavailable" -> strings.errorNetworkUnavailable
                        "server_unavailable" -> strings.errorServerUnavailable
                        "invalid_otp" -> strings.errorMfaCodeFormat
                        "invalid_face_payload" -> regStrings.softRetryHint
                        "BLOCKED_BY_EXTERNAL_PROVIDER" -> null
                        else -> null
                    }
                    if (bannerMsg != null && uiState.biometricBannerKind == BiometricBannerKind.NONE) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                        ) {
                            Text(
                                text = buildString {
                                    append(bannerMsg)
                                    if (!uiState.requestId.isNullOrBlank()) {
                                        append("\nID: ${uiState.requestId}")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                            )
                        }
                    }

                    when (uiState.stage) {
                        RegistrationStage.CONSENT_AND_CHALLENGE -> {
                            if (uiState.biometricBannerKind != BiometricBannerKind.EXTERNAL_PROVIDER_BLOCKED) {
                                Text(
                                    text = regStrings.biometricConsentTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = regStrings.biometricConsentBody,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                ConsentCheckboxRow(
                                    checked = uiState.biometricConsent,
                                    label = regStrings.biometricConsentCheckbox,
                                    enabled = !uiState.isSubmitting,
                                    testTag = "stage_a_biometric_consent_checkbox",
                                    onCheckedChange = onBiometricConsentChanged,
                                )
                                Button(
                                    onClick = onStartChallenge,
                                    enabled = !uiState.isSubmitting,
                                    shape = AcmsButtonShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 50.dp)
                                        .guideTarget("submit").testTag("start_registration_challenge_button"),
                                ) {
                                    if (uiState.isSubmitting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    } else {
                                        Text(regStrings.startChallengeButton)
                                    }
                                }
                            }
                        }

                        RegistrationStage.FACE_NEUTRAL,
                        RegistrationStage.YAW,
                        RegistrationStage.PITCH -> {
                            FrontCameraTelemetryBox(
                                strings = regStrings,
                                onCameraLabelResolved = onCameraLabelResolved,
                                onTelemetrySample = onTelemetrySample,
                            )
                            uiState.latestTelemetry?.let { sample ->
                                Text(
                                    text = regStrings.telemetryFormat.format(sample.meanLuminance, sample.edgeSharpness),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (uiState.currentStagePrompts.isNotEmpty()) {
                                Text(
                                    text = "${regStrings.promptsLabel} ${uiState.currentStagePrompts.joinToString(" -> ") { translatePrompt(it, regStrings) }}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Button(
                                onClick = onCaptureStage,
                                enabled = !uiState.isSubmitting,
                                shape = AcmsButtonShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 50.dp)
                                    .guideTarget("identity").testTag("capture_face_stage_button"),
                            ) {
                                if (uiState.isSubmitting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                } else {
                                    Text(regStrings.captureStageButton)
                                }
                            }
                        }

                        RegistrationStage.IDENTITY_FORM -> {
                            RegistrationIdentityFormSection(
                                uiState = uiState,
                                strings = regStrings,
                                onTrackChanged = onTrackChanged,
                                onUpdateForm = onUpdateForm,
                                onPhotoValidated = onPortraitValidated,
                                onDocumentBytesSelected = onDocumentBytesSelected,
                                onPhotoFeeConsentChanged = onPhotoFeeConsentChanged,
                                onBiometricConsentChanged = onBiometricConsentChanged,
                                onSubmit = onSubmitRegistrationForm,
                            )
                        }

                        RegistrationStage.EMAIL_OTP -> {
                            Text(
                                text = "${regStrings.emailOtpDescription}\n${uiState.registeredEmail}",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = uiState.emailOtpCode,
                                onValueChange = onEmailOtpChanged,
                                label = { Text(regStrings.emailOtpCodeLabel) },
                                placeholder = { Text("123456") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Pin, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done,
                                ),
                                enabled = !uiState.isSubmitting,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .guideTarget("verify").testTag("email_otp_input"),
                            )
                            Button(
                                onClick = onVerifyEmail,
                                enabled = !uiState.isSubmitting,
                                shape = AcmsButtonShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 50.dp)
                                    .guideTarget("submit").testTag("verify_email_otp_button"),
                            ) {
                                Text(regStrings.verifyEmailButton)
                            }
                            TextButton(
                                onClick = onResendEmail,
                                enabled = !uiState.isSubmitting && uiState.resendCooldownSeconds == 0,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("resend_email_otp_button"),
                            ) {
                                Text(
                                    if (uiState.resendCooldownSeconds > 0) {
                                        regStrings.resendCooldownFormat.format(uiState.resendCooldownSeconds)
                                    } else {
                                        regStrings.resendEmailButton
                                    },
                                )
                            }
                        }

                        RegistrationStage.COMPLETED -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = regStrings.stageCompletedTitle,
                                    tint = AcmsSuccess,
                                    modifier = Modifier.size(48.dp),
                                )
                                Text(
                                    text = regStrings.registrationCompletedBody,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center,
                                )
                                Button(
                                    onClick = onProceedToLogin,
                                    shape = AcmsButtonShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 50.dp)
                                        .guideTarget("submit").testTag("registration_proceed_to_login_button"),
                                ) {
                                    Text(regStrings.proceedToLoginButton)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RegistrationBiometricBanner(
    uiState: RegistrationUiState,
    strings: AcmsRegistrationStrings,
    onRestartChallenge: () -> Unit,
    onOpenOfficialPortal: () -> Unit,
) {
    val kind = uiState.biometricBannerKind
    if (kind == BiometricBannerKind.NONE) return

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("registration_biometric_banner"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text(
                    text = when (kind) {
                        BiometricBannerKind.EXTERNAL_PROVIDER_BLOCKED -> strings.webRegistrationTitle
                        BiometricBannerKind.SOFT_RETRY -> strings.softRetryHint
                        BiometricBannerKind.STEPS_RESET -> strings.resetStepsHint
                        BiometricBannerKind.INVALID_OR_BUSY -> strings.busyChallengeHint
                        BiometricBannerKind.LOCKED -> strings.lockedChallengeHint
                        BiometricBannerKind.NONE -> ""
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            if (kind == BiometricBannerKind.EXTERNAL_PROVIDER_BLOCKED) {
                Text(
                    text = strings.webRegistrationBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                if (uiState.portalFallbackUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = onOpenOfficialPortal,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .guideTarget("submit")
                            .testTag("open_official_portal_register_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(strings.openOfficialPortalButton)
                    }
                }
            }
            if (!uiState.serverErrorMessage.isNullOrBlank()) {
                Text(uiState.serverErrorMessage, style = MaterialTheme.typography.bodySmall)
            }
            if (kind == BiometricBannerKind.INVALID_OR_BUSY || kind == BiometricBannerKind.LOCKED) {
                OutlinedButton(
                    onClick = onRestartChallenge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("restart_registration_challenge_button"),
                ) {
                    Text(strings.restartChallengeButton)
                }
            }
        }
    }
}

private fun stageTitle(stage: RegistrationStage, strings: AcmsRegistrationStrings): String = when (stage) {
    RegistrationStage.CONSENT_AND_CHALLENGE -> strings.stageChallengeTitle
    RegistrationStage.FACE_NEUTRAL -> strings.stageFaceTitle
    RegistrationStage.YAW -> strings.stageYawTitle
    RegistrationStage.PITCH -> strings.stagePitchTitle
    RegistrationStage.IDENTITY_FORM -> strings.stageFormTitle
    RegistrationStage.EMAIL_OTP -> strings.stageEmailOtpTitle
    RegistrationStage.COMPLETED -> strings.stageCompletedTitle
}

private fun translatePrompt(code: String, strings: AcmsRegistrationStrings): String = when (code.uppercase()) {
    "LOOK_LEFT" -> strings.promptLookLeft
    "LOOK_RIGHT" -> strings.promptLookRight
    "NOD_UP" -> strings.promptNodUp
    "NOD_DOWN" -> strings.promptNodDown
    else -> code
}
