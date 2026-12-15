package com.example.ui.login

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.auth.IdentifierValidationError
import com.example.auth.PasswordValidationError
import com.example.auth.PhoneRegion
import com.example.auth.RegistrationFieldError
import com.example.localization.AcmsLanguage
import com.example.localization.AcmsStringCatalog
import com.example.localization.AcmsStrings
import com.example.ui.components.AcmsBrandHeader
import com.example.ui.components.HistoricalAfghanGallery
import com.example.ui.components.HistoricalAttributionDialog
import com.example.ui.components.HistoricalBackgroundSlideshow
import com.example.ui.components.LanguageSelectorPill
import com.example.ui.theme.AcmsBadgeShape
import com.example.ui.theme.AcmsButtonShape
import com.example.ui.theme.AcmsCardShape
import com.example.ui.theme.AcmsInputShape
import com.example.ui.theme.AcmsSegmentedPillShape
import com.example.ui.theme.AcmsSegmentedTrackShape
import com.example.ui.theme.AcmsSuccess
import com.example.ui.theme.AcmsSuccessContainer

@Composable
fun AcmsLoginScreen(
    uiState: LoginUiState,
    onLanguageSelected: (AcmsLanguage) -> Unit,
    onTabSelected: (AuthTab) -> Unit,
    onIdentifierChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onRememberMeChanged: (Boolean) -> Unit,
    onLoginSubmit: () -> Unit,
    onForgotPasswordClick: () -> Unit,
    onRegisterFullNameChanged: (String) -> Unit,
    onRegisterDocumentChanged: (String) -> Unit,
    onRegisterPhoneRegionSelected: (PhoneRegion) -> Unit,
    onRegisterSubmit: () -> Unit,
    onBackToWelcome: () -> Unit,
    onMfaCodeChanged: (String) -> Unit = {},
    onMfaSubmit: () -> Unit = {},
    onFaceCompleteCheck: () -> Unit = {},
    onCancelChallenge: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val strings = remember(uiState.language) { AcmsStringCatalog.forLanguage(uiState.language) }
    var currentPhotoIndex by rememberSaveable { mutableIntStateOf(0) }
    var showAttributionDialog by rememberSaveable { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        // Bright, locally bundled historical Afghan photography background
        HistoricalBackgroundSlideshow(
            currentPhotoIndex = currentPhotoIndex,
            onPhotoIndexChanged = { currentPhotoIndex = it },
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding(),
        ) {
            val isCompactHeight = maxHeight < 680.dp
            val isWideScreen = maxWidth >= 840.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top utility row: Back to Welcome + Dari/Pashto/English selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = if (isWideScreen) 920.dp else 520.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                        tonalElevation = 1.dp,
                    ) {
                        IconButton(
                            onClick = onBackToWelcome,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("login_back_to_welcome_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = strings.backToLogin,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    LanguageSelectorPill(
                        selectedLanguage = uiState.language,
                        selectorContentDescription = strings.languageSelectorCd,
                        onLanguageSelected = onLanguageSelected,
                    )
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 8.dp else 12.dp))

                if (isWideScreen) {
                    // Canonical two-pane layout on Expanded screens (tablets/foldables)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 920.dp),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AcmsBrandHeader(
                            strings = strings,
                            compactMode = false,
                            modifier = Modifier.weight(0.95f),
                        )
                        AcmsAuthCard(
                            uiState = uiState,
                            strings = strings,
                            onTabSelected = onTabSelected,
                            onIdentifierChanged = onIdentifierChanged,
                            onPasswordChanged = onPasswordChanged,
                            onTogglePasswordVisibility = onTogglePasswordVisibility,
                            onRememberMeChanged = onRememberMeChanged,
                            onLoginSubmit = onLoginSubmit,
                            onForgotPasswordClick = onForgotPasswordClick,
                            onRegisterFullNameChanged = onRegisterFullNameChanged,
                            onRegisterDocumentChanged = onRegisterDocumentChanged,
                            onRegisterPhoneRegionSelected = onRegisterPhoneRegionSelected,
                            onRegisterSubmit = onRegisterSubmit,
                            onMfaCodeChanged = onMfaCodeChanged,
                            onMfaSubmit = onMfaSubmit,
                            onFaceCompleteCheck = onFaceCompleteCheck,
                            onCancelChallenge = onCancelChallenge,
                            modifier = Modifier.weight(1.05f),
                        )
                    }
                } else {
                    AcmsBrandHeader(
                        strings = strings,
                        compactMode = true,
                    )

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 10.dp else 14.dp))

                    AcmsAuthCard(
                        uiState = uiState,
                        strings = strings,
                        onTabSelected = onTabSelected,
                        onIdentifierChanged = onIdentifierChanged,
                        onPasswordChanged = onPasswordChanged,
                        onTogglePasswordVisibility = onTogglePasswordVisibility,
                        onRememberMeChanged = onRememberMeChanged,
                        onLoginSubmit = onLoginSubmit,
                        onForgotPasswordClick = onForgotPasswordClick,
                        onRegisterFullNameChanged = onRegisterFullNameChanged,
                        onRegisterDocumentChanged = onRegisterDocumentChanged,
                        onRegisterPhoneRegionSelected = onRegisterPhoneRegionSelected,
                        onRegisterSubmit = onRegisterSubmit,
                        onMfaCodeChanged = onMfaCodeChanged,
                        onMfaSubmit = onMfaSubmit,
                        onFaceCompleteCheck = onFaceCompleteCheck,
                        onCancelChallenge = onCancelChallenge,
                        modifier = Modifier.widthIn(max = 460.dp),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Subtle historical landmark caption & licensing trigger
                val activePhoto = HistoricalAfghanGallery.photos[
                    currentPhotoIndex.coerceIn(0, HistoricalAfghanGallery.photos.lastIndex),
                ]
                Surface(
                    onClick = { showAttributionDialog = true },
                    shape = AcmsBadgeShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("historical_attribution_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = strings.infoButtonCd,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${activePhoto.localizedTitle(uiState.language)} • ${activePhoto.year}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showAttributionDialog) {
        HistoricalAttributionDialog(
            language = uiState.language,
            strings = strings,
            onDismiss = { showAttributionDialog = false },
        )
    }
}

@Composable
private fun AcmsAuthCard(
    uiState: LoginUiState,
    strings: AcmsStrings,
    onTabSelected: (AuthTab) -> Unit,
    onIdentifierChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onRememberMeChanged: (Boolean) -> Unit,
    onLoginSubmit: () -> Unit,
    onForgotPasswordClick: () -> Unit,
    onRegisterFullNameChanged: (String) -> Unit,
    onRegisterDocumentChanged: (String) -> Unit,
    onRegisterPhoneRegionSelected: (PhoneRegion) -> Unit,
    onRegisterSubmit: () -> Unit,
    onMfaCodeChanged: (String) -> Unit,
    onMfaSubmit: () -> Unit,
    onFaceCompleteCheck: () -> Unit,
    onCancelChallenge: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("acms_login_card"),
        shape = AcmsCardShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = strings.welcomeTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = strings.welcomeSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // ACMS Segmented Pill Switcher (Login | Register)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = AcmsSegmentedTrackShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SegmentedTabButton(
                        label = strings.tabLogin,
                        selected = uiState.activeTab == AuthTab.LOGIN,
                        onClick = { onTabSelected(AuthTab.LOGIN) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("login_tab_button"),
                    )
                    SegmentedTabButton(
                        label = strings.tabRegister,
                        selected = uiState.activeTab == AuthTab.REGISTER,
                        onClick = { onTabSelected(AuthTab.REGISTER) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("register_tab_button"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            val mfaChallenge = uiState.mfaChallenge
            val faceChallenge = uiState.faceChallenge
            if (mfaChallenge != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mfa_challenge_card"),
                ) {
                    Text(
                        text = strings.mfaTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.mfaDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    AcmsOutlinedField(
                        value = mfaChallenge.code,
                        onValueChange = onMfaCodeChanged,
                        label = strings.mfaCodeLabel,
                        placeholder = strings.mfaCodeHint,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        errorText = if (mfaChallenge.codeError) strings.errorMfaCodeFormat else null,
                        enabled = !uiState.isSubmitting,
                        imeAction = ImeAction.Done,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                            autoCorrectEnabled = false,
                        ),
                        keyboardActions = KeyboardActions(onDone = {
                            focusManager.clearFocus()
                            onMfaSubmit()
                        }),
                        fieldTestTag = "mfa_code_input",
                    )
                    AnimatedVisibility(visible = uiState.authError != null) {
                        uiState.authError?.let { err ->
                            AuthStatusBanner(
                                message = resolveAuthErrorMessage(err, strings, uiState.authRetryAfterSeconds),
                                isError = true,
                                modifier = Modifier
                                    .padding(top = 10.dp)
                                    .testTag("auth_error_banner"),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            onMfaSubmit()
                        },
                        enabled = !uiState.isSubmitting,
                        shape = AcmsButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("mfa_verify_button"),
                    ) {
                        if (uiState.isSubmitting) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Text(strings.mfaVerifyButton, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = onCancelChallenge,
                        enabled = !uiState.isSubmitting,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("mfa_cancel_button"),
                    ) {
                        Text(strings.mfaCancelButton, style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else if (faceChallenge != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("face_challenge_card"),
                ) {
                    Text(
                        text = strings.faceChallengeTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = strings.faceChallengeNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!faceChallenge.voiceCode.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "${strings.faceChallengeVoiceCodeLabel} ${faceChallenge.voiceCode}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (faceChallenge.steps.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${strings.faceChallengeStepsLabel} ${faceChallenge.steps.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    AnimatedVisibility(visible = uiState.authError != null) {
                        uiState.authError?.let { err ->
                            AuthStatusBanner(
                                message = resolveAuthErrorMessage(err, strings, uiState.authRetryAfterSeconds),
                                isError = true,
                                modifier = Modifier
                                    .padding(top = 10.dp)
                                    .testTag("auth_error_banner"),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onFaceCompleteCheck,
                        enabled = !uiState.isSubmitting,
                        shape = AcmsButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("face_complete_button"),
                    ) {
                        if (uiState.isSubmitting) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Text(strings.faceChallengeCheckButton, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = onCancelChallenge,
                        enabled = !uiState.isSubmitting,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("face_cancel_button"),
                    ) {
                        Text(strings.faceChallengeCancelButton, style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                AnimatedContent(
                    targetState = uiState.activeTab,
                    label = "AuthTabContent",
                ) { tab ->
                    when (tab) {
                        AuthTab.LOGIN -> {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                IdentifierField(
                                    value = uiState.identifier,
                                    onValueChange = onIdentifierChanged,
                                    strings = strings,
                                    error = uiState.identifierError,
                                    enabled = !uiState.isSubmitting,
                                    imeAction = ImeAction.Next,
                                )

                            Spacer(modifier = Modifier.height(12.dp))

                            PasswordField(
                                value = uiState.password,
                                onValueChange = onPasswordChanged,
                                passwordVisible = uiState.passwordVisible,
                                onTogglePasswordVisibility = onTogglePasswordVisibility,
                                strings = strings,
                                error = uiState.passwordError,
                                enabled = !uiState.isSubmitting,
                                onDone = {
                                    focusManager.clearFocus()
                                    onLoginSubmit()
                                },
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(enabled = !uiState.isSubmitting) {
                                            onRememberMeChanged(!uiState.rememberMe)
                                        }
                                        .defaultMinSize(minHeight = 48.dp)
                                        .padding(end = 8.dp)
                                        .testTag("remember_me_checkbox"),
                                ) {
                                    Checkbox(
                                        checked = uiState.rememberMe,
                                        onCheckedChange = null,
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = MaterialTheme.colorScheme.primary,
                                        ),
                                    )
                                    Text(
                                        text = strings.rememberMe,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }

                                TextButton(
                                    onClick = onForgotPasswordClick,
                                    enabled = !uiState.isSubmitting,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("forgot_password_button"),
                                ) {
                                    Text(
                                        text = strings.forgotPassword,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }

                            AnimatedVisibility(visible = uiState.authError != null) {
                                uiState.authError?.let { err ->
                                    AuthStatusBanner(
                                        message = resolveAuthErrorMessage(err, strings, uiState.authRetryAfterSeconds),
                                        isError = true,
                                        modifier = Modifier
                                            .padding(top = 8.dp)
                                            .testTag("auth_error_banner"),
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Button(
                                onClick = {
                                    focusManager.clearFocus()
                                    onLoginSubmit()
                                },
                                enabled = !uiState.isSubmitting,
                                shape = AcmsButtonShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("login_submit_button"),
                            ) {
                                if (uiState.isSubmitting) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = strings.loggingInLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                } else {
                                    Text(
                                        text = strings.loginButton,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = strings.registerPromptTitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                TextButton(
                                    onClick = { onTabSelected(AuthTab.REGISTER) },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("register_link_button"),
                                ) {
                                    Text(
                                        text = strings.registerActionLabel,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }

                    AuthTab.REGISTER -> {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = strings.registerPromptBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            AcmsOutlinedField(
                                value = uiState.registerFullName,
                                onValueChange = onRegisterFullNameChanged,
                                label = strings.registerFullNameLabel,
                                placeholder = strings.registerFullNameLabel,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                },
                                errorText = if (uiState.registerFullNameError == RegistrationFieldError.EMPTY_NAME) {
                                    strings.registerEmptyNameError
                                } else {
                                    null
                                },
                                enabled = !uiState.isSubmitting,
                                imeAction = ImeAction.Next,
                                fieldTestTag = "register_name_input",
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            AcmsOutlinedField(
                                value = uiState.registerDocumentNumber,
                                onValueChange = onRegisterDocumentChanged,
                                label = strings.registerTazkiraOrPassportLabel,
                                placeholder = "12345678 / P0123456",
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Badge,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                },
                                errorText = if (uiState.registerDocumentError == RegistrationFieldError.INVALID_DOCUMENT) {
                                    strings.registerEmptyDocumentError
                                } else {
                                    null
                                },
                                enabled = !uiState.isSubmitting,
                                imeAction = ImeAction.Next,
                                fieldTestTag = "register_document_input",
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            PhoneRegionSelector(
                                label = strings.registerPhoneRegionLabel,
                                afghanLabel = strings.regionAfghanistan,
                                iranLabel = strings.regionIran,
                                selectedRegion = uiState.registerPhoneRegion,
                                enabled = !uiState.isSubmitting,
                                onRegionSelected = onRegisterPhoneRegionSelected,
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            val regionPlaceholder = when (uiState.registerPhoneRegion) {
                                PhoneRegion.AFGHANISTAN -> strings.afghanIdentifierPlaceholder
                                PhoneRegion.IRAN -> strings.iranIdentifierPlaceholder
                            }

                            IdentifierField(
                                value = uiState.identifier,
                                onValueChange = onIdentifierChanged,
                                strings = strings,
                                error = uiState.identifierError,
                                enabled = !uiState.isSubmitting,
                                imeAction = ImeAction.Next,
                                placeholderOverride = regionPlaceholder,
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            PasswordField(
                                value = uiState.password,
                                onValueChange = onPasswordChanged,
                                passwordVisible = uiState.passwordVisible,
                                onTogglePasswordVisibility = onTogglePasswordVisibility,
                                strings = strings,
                                error = uiState.passwordError,
                                enabled = !uiState.isSubmitting,
                                onDone = {
                                    focusManager.clearFocus()
                                    onRegisterSubmit()
                                },
                            )

                            AnimatedVisibility(visible = uiState.authError != null) {
                                uiState.authError?.let { err ->
                                    AuthStatusBanner(
                                        message = resolveAuthErrorMessage(err, strings, uiState.authRetryAfterSeconds),
                                        isError = true,
                                        modifier = Modifier.padding(top = 10.dp),
                                    )
                                }
                            }

                            AnimatedVisibility(visible = uiState.registerSuccess) {
                                AuthStatusBanner(
                                    message = strings.registerSuccessMessage,
                                    isError = false,
                                    modifier = Modifier
                                        .padding(top = 10.dp)
                                        .testTag("register_success_banner"),
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Button(
                                onClick = {
                                    focusManager.clearFocus()
                                    onRegisterSubmit()
                                },
                                enabled = !uiState.isSubmitting,
                                shape = AcmsButtonShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("register_submit_button"),
                            ) {
                                if (uiState.isSubmitting) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(20.dp),
                                    )
                                } else {
                                    Text(
                                        text = strings.registerCreateAccountButton,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            TextButton(
                                onClick = { onTabSelected(AuthTab.LOGIN) },
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("back_to_login_tab_button"),
                            ) {
                                Text(
                                    text = strings.backToLogin,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                )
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
private fun SegmentedTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = AcmsSegmentedPillShape,
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        tonalElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier.defaultMinSize(minHeight = 44.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun PhoneRegionSelector(
    label: String,
    afghanLabel: String,
    iranLabel: String,
    selectedRegion: PhoneRegion,
    enabled: Boolean,
    onRegionSelected: (PhoneRegion) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PhoneRegionOptionChip(
                text = afghanLabel,
                selected = selectedRegion == PhoneRegion.AFGHANISTAN,
                enabled = enabled,
                onClick = { onRegionSelected(PhoneRegion.AFGHANISTAN) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("region_afghanistan_button"),
            )
            PhoneRegionOptionChip(
                text = iranLabel,
                selected = selectedRegion == PhoneRegion.IRAN,
                enabled = enabled,
                onClick = { onRegionSelected(PhoneRegion.IRAN) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("region_iran_button"),
            )
        }
    }
}

@Composable
private fun PhoneRegionOptionChip(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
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
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun IdentifierField(
    value: String,
    onValueChange: (String) -> Unit,
    strings: AcmsStrings,
    error: IdentifierValidationError?,
    enabled: Boolean,
    imeAction: ImeAction,
    modifier: Modifier = Modifier,
    placeholderOverride: String? = null,
) {
    val errorText = when (error) {
        IdentifierValidationError.EMPTY -> strings.errorEmptyIdentifier
        IdentifierValidationError.INVALID_FORMAT -> strings.errorInvalidIdentifier
        null -> null
    }

    AcmsOutlinedField(
        value = value,
        onValueChange = onValueChange,
        label = strings.identifierLabel,
        placeholder = placeholderOverride ?: strings.identifierPlaceholder,
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.PhoneAndroid,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        errorText = errorText,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Email,
            imeAction = imeAction,
            autoCorrectEnabled = false,
        ),
        imeAction = imeAction,
        fieldTestTag = "identifier_input",
        modifier = modifier,
    )
}

@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    passwordVisible: Boolean,
    onTogglePasswordVisibility: () -> Unit,
    strings: AcmsStrings,
    error: PasswordValidationError?,
    enabled: Boolean,
    onDone: () -> Unit,
) {
    val errorText = when (error) {
        PasswordValidationError.EMPTY -> strings.errorEmptyPassword
        PasswordValidationError.TOO_SHORT -> strings.errorShortPassword
        null -> null
    }

    AcmsOutlinedField(
        value = value,
        onValueChange = onValueChange,
        label = strings.passwordLabel,
        placeholder = strings.passwordPlaceholder,
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        trailingIcon = {
            IconButton(
                onClick = onTogglePasswordVisibility,
                enabled = enabled,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("password_visibility_toggle"),
            ) {
                Icon(
                    imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = if (passwordVisible) strings.hidePasswordCd else strings.showPasswordCd,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        errorText = errorText,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
            autoCorrectEnabled = false,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        fieldTestTag = "password_input",
    )
}

@Composable
internal fun AcmsOutlinedField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    leadingIcon: @Composable () -> Unit,
    errorText: String?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    fieldTestTag: String? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    imeAction: ImeAction = ImeAction.Next,
    keyboardOptions: KeyboardOptions = KeyboardOptions(imeAction = imeAction),
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            label = { Text(label, style = MaterialTheme.typography.bodySmall) },
            placeholder = {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                )
            },
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            visualTransformation = visualTransformation,
            isError = errorText != null,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            shape = AcmsInputShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                errorContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                errorBorderColor = MaterialTheme.colorScheme.error,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fieldTestTag != null) Modifier.testTag(fieldTestTag) else Modifier),
        )
        if (errorText != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
internal fun AuthStatusBanner(
    message: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (isError) MaterialTheme.colorScheme.errorContainer else AcmsSuccessContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (isError) MaterialTheme.colorScheme.error.copy(alpha = 0.35f) else AcmsSuccess.copy(alpha = 0.35f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (isError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = if (isError) MaterialTheme.colorScheme.error else AcmsSuccess,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                color = if (isError) MaterialTheme.colorScheme.onErrorContainer else Color(0xFF0F5132),
            )
        }
    }
}

internal fun resolveAuthErrorMessage(
    error: AuthUiError,
    strings: AcmsStrings,
    retryAfterSeconds: Long? = null,
): String {
    val base = when (error) {
        AuthUiError.BAD_REQUEST -> strings.errorBadRequest
        AuthUiError.INVALID_CREDENTIALS -> strings.errorInvalidCredentials
        AuthUiError.ACCOUNT_LOCKED -> strings.errorAccountLocked
        AuthUiError.RATE_LIMITED -> strings.errorRateLimited
        AuthUiError.ROLE_NOT_ALLOWED -> strings.errorRoleNotAllowed
        AuthUiError.MFA_INVALID -> strings.errorMfaInvalid
        AuthUiError.MFA_CHALLENGE_EXPIRED -> strings.errorMfaExpired
        AuthUiError.INVALID_TOKEN -> strings.errorInvalidToken
        AuthUiError.MFA_SETUP_REQUIRED -> strings.errorMfaSetupRequired
        AuthUiError.MFA_DELIVERY_FAILED -> strings.errorMfaDeliveryFailed
        AuthUiError.FACE_ENROLL_REQUIRED -> strings.errorFaceEnrollRequired
        AuthUiError.NETWORK_UNAVAILABLE -> strings.errorNetworkUnavailable
        AuthUiError.SERVER_UNAVAILABLE -> strings.errorServerUnavailable
    }
    return if (retryAfterSeconds != null && retryAfterSeconds > 0L) {
        "$base (${strings.errorRetryAfterPrefix} $retryAfterSeconds)"
    } else {
        base
    }
}
