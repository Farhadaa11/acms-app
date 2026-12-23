package com.example.ui.login

import com.example.guideTarget

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.auth.PasswordValidationError
import com.example.auth.RecoveryChannel
import com.example.localization.AcmsAccountStringCatalog
import com.example.localization.AcmsPhase2StringCatalog
import com.example.localization.AcmsPortalStringCatalog
import com.example.localization.AcmsStringCatalog
import com.example.ui.components.AcmsBrandHeader
import com.example.ui.components.HistoricalBackgroundSlideshow
import com.example.ui.portal.PortalWorkspaceUiState
import com.example.ui.theme.AcmsButtonShape
import com.example.ui.theme.AcmsCardShape
import com.example.ui.theme.AcmsSuccess

@Composable
fun ForgotPasswordScreen(
    uiState: LoginUiState,
    onIdentifierChanged: (String) -> Unit,
    onChannelSelected: (RecoveryChannel) -> Unit,
    onSubmitStart: () -> Unit,
    onCodeChanged: (String) -> Unit,
    onSubmitCodeVerification: () -> Unit,
    onNewPasswordChanged: (String) -> Unit,
    onConfirmPasswordChanged: (String) -> Unit,
    onSubmitPasswordReset: () -> Unit,
    onRestartRecovery: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = remember(uiState.language) { AcmsStringCatalog.forLanguage(uiState.language) }
    val p2 = remember(uiState.language) { AcmsPhase2StringCatalog.forLanguage(uiState.language) }
    val rec = uiState.recovery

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
                    .widthIn(max = 460.dp),
                verticalAlignment = Alignment.CenterVertically,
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
                            .testTag("forgot_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.backToLogin,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            AcmsBrandHeader(strings = strings, compactMode = true)

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .testTag("forgot_password_card"),
                shape = AcmsCardShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = when (rec.step) {
                            PasswordRecoveryStep.START -> strings.forgotPasswordTitle
                            PasswordRecoveryStep.VERIFY_CODE -> p2.recoveryStep2Title
                            PasswordRecoveryStep.RESET_PASSWORD,
                            PasswordRecoveryStep.COMPLETED -> p2.recoveryStep3Title
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = when (rec.step) {
                            PasswordRecoveryStep.START -> p2.recoveryStep1Hint
                            PasswordRecoveryStep.VERIFY_CODE -> p2.recoveryStep2Hint
                            PasswordRecoveryStep.RESET_PASSWORD -> p2.recoveryStep3Hint
                            PasswordRecoveryStep.COMPLETED -> p2.resetPasswordDoneMessage
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(18.dp))

                    when (rec.step) {
                        PasswordRecoveryStep.START -> {
                            IdentifierField(
                                modifier = Modifier.guideTarget("username"),
                                value = rec.identifier,
                                onValueChange = onIdentifierChanged,
                                strings = strings,
                                error = rec.identifierError,
                                enabled = !rec.isSubmitting,
                                imeAction = ImeAction.Done,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = p2.recoveryChannelLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(
                                    RecoveryChannel.EMAIL to p2.channelEmail,
                                    RecoveryChannel.SMS to p2.channelSms,
                                    RecoveryChannel.RUBIKA to p2.channelRubika,
                                ).forEach { (channel, label) ->
                                    val selected = rec.channel == channel
                                    Surface(
                                        onClick = { onChannelSelected(channel) },
                                        enabled = !rec.isSubmitting,
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outline
                                            },
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("recovery_channel_${channel.apiValue}"),
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            RecoveryPrimaryButton(
                                text = strings.sendResetCode,
                                isLoading = rec.isSubmitting,
                                testTag = "reset_submit_button",
                                onClick = onSubmitStart,
                            )
                        }

                        PasswordRecoveryStep.VERIFY_CODE -> {
                            AcmsOutlinedField(
                                modifier = Modifier.guideTarget("verify"),
                                value = rec.code,
                                onValueChange = onCodeChanged,
                                label = p2.recoveryCodeLabel,
                                placeholder = "123456",
                                leadingIcon = {
                                    Icon(Icons.Outlined.Pin, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                errorText = if (rec.codeError) p2.recoveryCodeError else null,
                                enabled = !rec.isSubmitting,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done,
                                ),
                                fieldTestTag = "recovery_code_input",
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            RecoveryPrimaryButton(
                                text = p2.recoveryVerifyCodeButton,
                                isLoading = rec.isSubmitting,
                                testTag = "recovery_verify_button",
                                onClick = onSubmitCodeVerification,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(
                                onClick = onRestartRecovery,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text(p2.restartRecoveryButton, style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        PasswordRecoveryStep.RESET_PASSWORD -> {
                            val pwErrText = when (rec.newPasswordError) {
                                PasswordValidationError.EMPTY -> strings.errorEmptyPassword
                                PasswordValidationError.TOO_SHORT,
                                PasswordValidationError.TOO_LONG_BYTES,
                                PasswordValidationError.MISSING_LETTER_OR_DIGIT,
                                PasswordValidationError.MISSING_STRONG_POLICY -> p2.strongPasswordHint
                                PasswordValidationError.MISMATCH -> p2.passwordMismatchError
                                null -> null
                            }
                            AcmsOutlinedField(
                                modifier = Modifier.guideTarget("newPassword"),
                                value = rec.newPassword,
                                onValueChange = onNewPasswordChanged,
                                label = p2.newPasswordLabel,
                                placeholder = p2.strongPasswordHint,
                                leadingIcon = {
                                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                errorText = pwErrText,
                                enabled = !rec.isSubmitting,
                                visualTransformation = PasswordVisualTransformation(),
                                fieldTestTag = "recovery_new_password_input",
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            AcmsOutlinedField(
                                modifier = Modifier.guideTarget("repeatPassword"),
                                value = rec.confirmPassword,
                                onValueChange = onConfirmPasswordChanged,
                                label = p2.confirmPasswordLabel,
                                placeholder = p2.confirmPasswordLabel,
                                leadingIcon = {
                                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                errorText = if (rec.newPasswordError == PasswordValidationError.MISMATCH) {
                                    p2.passwordMismatchError
                                } else {
                                    null
                                },
                                enabled = !rec.isSubmitting,
                                visualTransformation = PasswordVisualTransformation(),
                                imeAction = ImeAction.Done,
                                fieldTestTag = "recovery_confirm_password_input",
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            RecoveryPrimaryButton(
                                text = p2.resetPasswordButton,
                                isLoading = rec.isSubmitting,
                                testTag = "recovery_reset_button",
                                onClick = onSubmitPasswordReset,
                            )
                        }

                        PasswordRecoveryStep.COMPLETED -> {
                            AuthStatusBanner(
                                message = p2.resetPasswordDoneMessage,
                                isError = false,
                                modifier = Modifier.testTag("forgot_success_banner"),
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = onNavigateBack,
                                shape = AcmsButtonShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("recovery_done_back_button"),
                            ) {
                                Text(strings.backToLogin, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }

                    AnimatedVisibility(visible = rec.error != null) {
                        rec.error?.let { err ->
                            val msg = rec.serverErrorMessage?.takeIf { it.isNotBlank() }
                                ?: resolveAuthErrorMessage(err, strings, rec.retryAfterSeconds)
                            AuthStatusBanner(
                                message = msg,
                                isError = true,
                                modifier = Modifier.padding(top = 12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecoveryPrimaryButton(
    text: String,
    isLoading: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        shape = AcmsButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .guideTarget("submit").testTag(testTag),
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(20.dp),
            )
        } else {
            Text(text = text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun PortalHomeScreen(
    uiState: LoginUiState,
    onLogout: () -> Unit,
    onLogoutAll: () -> Unit = {},
    onRefreshProfile: () -> Unit = {},
    onOpenConsularServices: () -> Unit = {},
    onOpenDevicesAndSecurity: () -> Unit = {},
    onOpenAccountManagement: () -> Unit = {},
    onOpenAppointments: (() -> Unit)? = null,
    onOpenMessagesAndTransfers: (() -> Unit)? = null,
    onOpenBiometrics: (() -> Unit)? = null,
    portalWorkspaceState: PortalWorkspaceUiState? = null,
    modifier: Modifier = Modifier,
) {
    val strings = remember(uiState.language) { AcmsStringCatalog.forLanguage(uiState.language) }
    val p2 = remember(uiState.language) { AcmsPhase2StringCatalog.forLanguage(uiState.language) }
    val accStrings = remember(uiState.language) { AcmsAccountStringCatalog.forLanguage(uiState.language) }
    val pStrings = remember(uiState.language) { AcmsPortalStringCatalog.forLanguage(uiState.language) }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("portal_home_screen"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                shape = AcmsCardShape,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = AcmsSuccess,
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = strings.portalTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${strings.portalWelcomeUser} ${uiState.session?.displayName.orEmpty()}".trim(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.guideTarget("profile").testTag("portal_welcome_user"),
                    )
                    val session = uiState.session
                    if (session != null) {
                        if (session.identityVerificationStatus != null && session.identityVerificationStatus != "APPROVED") {
                            Spacer(modifier = Modifier.height(12.dp))
                            com.example.ui.registration.IdentityReviewCard(
                                session.identityVerificationStatus, uiState.language, session.identityVerificationNote,
                            )
                        }
                        if (session.username.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${strings.portalUsernameLabel} ${session.username}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("portal_username"),
                            )
                        }
                        if (session.roles.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${strings.portalRoleLabel} ${session.roles.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("portal_role"),
                            )
                        }
                        if (session.active) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = strings.portalStatusActive,
                                style = MaterialTheme.typography.bodySmall,
                                color = AcmsSuccess,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(22.dp))
                    Button(
                        onClick = onOpenConsularServices,
                        shape = AcmsButtonShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .guideTarget("services").testTag("portal_services_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.FactCheck,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.openConsularServicesLabel, style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onOpenAccountManagement,
                        shape = AcmsButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .guideTarget("account").testTag("portal_account_button"),
                    ) {
                        Text(accStrings.openAccountButton, style = MaterialTheme.typography.labelLarge)
                    }
                    if (onOpenAppointments != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onOpenAppointments,
                            shape = AcmsButtonShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .guideTarget("appointments").testTag("portal_appointments_button"),
                        ) {
                            Text(pStrings.openAppointmentsButton, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    if (onOpenMessagesAndTransfers != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onOpenMessagesAndTransfers,
                            shape = AcmsButtonShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .guideTarget("messages").testTag("portal_messages_transfers_button"),
                        ) {
                            Text(pStrings.openMessagesTransfersButton, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    if (onOpenBiometrics != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onOpenBiometrics,
                            shape = AcmsButtonShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .guideTarget("identity").testTag("portal_biometrics_button"),
                        ) {
                            Text(pStrings.openBiometricsButton, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onOpenDevicesAndSecurity,
                        shape = AcmsButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .guideTarget("devices").testTag("portal_devices_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Devices,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(p2.openDevicesButton, style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onRefreshProfile,
                        enabled = !uiState.isRefreshingProfile,
                        shape = AcmsButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .guideTarget("refresh").testTag("refresh_profile_button"),
                    ) {
                        Text(strings.portalRefreshProfileButton, style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onLogout,
                        shape = AcmsButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .guideTarget("logout").testTag("logout_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.logoutButton, style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onLogoutAll,
                        shape = AcmsButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("logout_all_button"),
                    ) {
                        Text(strings.logoutAllButton, style = MaterialTheme.typography.labelLarge)
                    }

                    portalWorkspaceState?.let { ws ->
                        ws.accountSummary?.let { acc ->
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Cases: ${acc.requests.size} | Payments: ${acc.payments.size} | Messages: ${acc.messages.size} | Family: ${acc.familyMembers.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                        if (ws.announcements.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = pStrings.announcementsTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            ws.announcements.take(6).forEach { ann ->
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "• ${ann.title}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
