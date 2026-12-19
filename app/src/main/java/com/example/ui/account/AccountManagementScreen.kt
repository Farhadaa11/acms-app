package com.example.ui.account

import com.example.guideTarget
import com.example.localization.statusText
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.account.DocumentSide
import com.example.localization.AcmsAccountStringCatalog
import com.example.localization.AcmsAccountStrings
import com.example.localization.AcmsRegistrationStringCatalog
import com.example.localization.AcmsStringCatalog
import com.example.ui.components.HistoricalBackgroundSlideshow
import com.example.ui.registration.RegistrationOptionChip
import com.example.ui.theme.AcmsButtonShape
import com.example.ui.theme.AcmsCardShape
import com.example.ui.theme.AcmsSuccess

@Composable
fun AccountManagementScreen(
    uiState: AccountUiState,
    onLoadAccount: (Boolean) -> Unit,
    onSelectTab: (AccountTab) -> Unit,
    onUpdateProfile: ((com.example.account.AccountProfileDto) -> com.example.account.AccountProfileDto) -> Unit,
    onSaveProfile: () -> Unit,
    onPasswordFieldsChanged: (String?, String?, String?) -> Unit,
    onSubmitPasswordChange: () -> Unit,
    onLoadIdentityDocs: () -> Unit,
    onSetUploadDocOptions: (String?, DocumentSide?) -> Unit,
    onUploadIdentityDoc: (ByteArray, String) -> Unit,
    onPreviewIdentityDoc: (String) -> Unit,
    onDeleteIdentityDoc: (String) -> Unit,
    onClosePreview: () -> Unit,
    onLoadAccountPhoto: () -> Unit,
    onWithdrawBiometric: () -> Unit,
    onGenerateRubikaCode: () -> Unit,
    onUnlinkRubika: () -> Unit,
    onHouseholdChanged: (com.example.account.HouseholdType) -> Unit,
    onUpdateNewMember: ((AccountUiState) -> AccountUiState) -> Unit,
    onAddMember: () -> Unit,
    onSelectMember: (String) -> Unit,
    onDeleteMember: (String) -> Unit,
    onUploadMemberDoc: (String, ByteArray, String, String, DocumentSide) -> Unit,
    onUploadMemberPhoto: (String, com.example.registration.PhotoValidationResult, Boolean, Boolean) -> Unit,
    onVerifyMemberBiometric: (String) -> Unit,
    onWithdrawMemberBiometric: (String) -> Unit,
    onRequireRelogin: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = remember(uiState.language) { AcmsStringCatalog.forLanguage(uiState.language) }
    val accStrings = remember(uiState.language) { AcmsAccountStringCatalog.forLanguage(uiState.language) }
    val regStrings = remember(uiState.language) { AcmsRegistrationStringCatalog.forLanguage(uiState.language) }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        if (uiState.dashboard == null) onLoadAccount(false)
    }

    LaunchedEffect(uiState.requiresRelogin) {
        if (uiState.requiresRelogin) onRequireRelogin()
    }

    BackHandler(onBack = onNavigateBack)

    val identityDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            if (bytes != null) {
                onUploadIdentityDoc(bytes, "identity_doc")
            }
        }
    }

    uiState.previewPayload?.let { payload ->
        AlertDialog(
            onDismissRequest = onClosePreview,
            confirmButton = {
                TextButton(onClick = onClosePreview, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Text(accStrings.closePreviewButton)
                }
            },
            title = { Text(payload.mimeType) },
            text = {
                if (payload.mimeType.startsWith("image/")) {
                    val bmp = remember(payload.bytes) {
                        BitmapFactory.decodeByteArray(payload.bytes, 0, payload.bytes.size)
                    }
                    if (bmp != null) {
                        Image(bitmap = bmp.asImageBitmap(), contentDescription = accStrings.previewButton, modifier = Modifier.fillMaxWidth().height(240.dp))
                    } else {
                        Text(regStrings.photoErrDecode)
                    }
                } else {
                    Text(accStrings.pdfDownloadNotice.format(payload.bytes.size))
                }
            },
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        HistoricalBackgroundSlideshow(currentPhotoIndex = 0, onPhotoIndexChanged = {}, forceReduceMotion = true)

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
                modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                    ) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("account_back_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backToLogin, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Text(accStrings.screenTitle, style = MaterialTheme.typography.titleMedium)
                }
                IconButton(
                    onClick = { onLoadAccount(false) },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).guideTarget("refresh").testTag("account_refresh_button"),
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = accStrings.refreshButton, tint = MaterialTheme.colorScheme.primary)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    AccountTab.PROFILE to accStrings.tabProfile,
                    AccountTab.IDENTITY_DOCS to accStrings.tabIdentityDocs,
                    AccountTab.SECURITY_RUBIKA to accStrings.tabSecurityRubika,
                    AccountTab.FAMILY to accStrings.tabFamily,
                ).forEach { (tab, label) ->
                    RegistrationOptionChip(
                        label = label,
                        selected = uiState.selectedTab == tab,
                        enabled = true,
                        testTag = "account_tab_${tab.name.lowercase()}",
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectTab(tab) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
                shape = AcmsCardShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                tonalElevation = 3.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (uiState.isLoading) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(strokeWidth = 2.dp)
                            Text(accStrings.loadingAccount)
                        }
                    }

                    val errText = uiState.errorMessage ?: when (uiState.localErrorKey) {
                        "network_unavailable" -> strings.errorNetworkUnavailable
                        "server_unavailable" -> strings.errorServerUnavailable
                        "invalid_profile_fields" -> regStrings.fieldInvalidError
                        "invalid_password_change" -> accStrings.newPasswordLabel
                        "invalid_upload_file" -> accStrings.invalidUploadFileError
                        "invalid_family_fields" -> regStrings.fieldInvalidError
                        "BLOCKED_BY_EXTERNAL_PROVIDER" -> regStrings.externalProviderBlockedBody
                        else -> null
                    }
                    if (!errText.isNullOrBlank()) {
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
                            Text(errText, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.fillMaxWidth().padding(12.dp))
                        }
                    }

                    if (!uiState.statusMessage.isNullOrBlank()) {
                        val msg = when (uiState.statusMessage) {
                            "profile_saved" -> accStrings.profileSavedMessage
                            "password_changed" -> accStrings.passwordChangedRelogin
                            "biometric_withdrawn" -> accStrings.biometricWithdrawnMessage
                            else -> uiState.statusMessage
                        }
                        Surface(shape = RoundedCornerShape(12.dp), color = AcmsSuccess.copy(alpha = 0.14f)) {
                            Text(msg, color = AcmsSuccess, modifier = Modifier.fillMaxWidth().padding(12.dp))
                        }
                    }

                    if (uiState.hasVersionConflict) {
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(accStrings.versionConflictTitle, fontWeight = FontWeight.Bold)
                                Text(accStrings.versionConflictBody, style = MaterialTheme.typography.bodySmall)
                                OutlinedButton(
                                    onClick = { onLoadAccount(true) },
                                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("reload_profile_conflict_button"),
                                ) {
                                    Text(accStrings.reloadLatestProfileButton)
                                }
                            }
                        }
                    }

                    when (uiState.selectedTab) {
                        AccountTab.PROFILE -> ProfileTabSection(uiState, accStrings, regStrings, onUpdateProfile, onSaveProfile)
                        AccountTab.IDENTITY_DOCS -> {
                            Text("${accStrings.identityRequirementsTitle} ${uiState.identityDocs.requirements.joinToString(", ")}")
                            Text("${accStrings.identityMissingTitle} ${uiState.identityDocs.missing.joinToString(", ").ifBlank { "—" }}")
                            Text(accStrings.identityUploadTitle, style = MaterialTheme.typography.titleSmall)
                            if (uiState.identityDocs.allowed.isNotEmpty()) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    uiState.identityDocs.allowed.forEach { allowedType ->
                                        RegistrationOptionChip(
                                            label = allowedType,
                                            selected = uiState.uploadDocType == allowedType,
                                            enabled = !uiState.isSubmitting,
                                            testTag = "allowed_doctype_${allowedType.lowercase()}",
                                            modifier = Modifier.weight(1f),
                                            onClick = { onSetUploadDocOptions(allowedType, null) },
                                        )
                                    }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    DocumentSide.FRONT to accStrings.sideFront,
                                    DocumentSide.BACK to accStrings.sideBack,
                                    DocumentSide.VISA_PAGE to accStrings.sideVisaPage,
                                ).forEach { (side, label) ->
                                    RegistrationOptionChip(
                                        label = label,
                                        selected = uiState.uploadDocSide == side,
                                        enabled = !uiState.isSubmitting,
                                        testTag = "doc_side_${side.apiValue.lowercase()}",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onSetUploadDocOptions(null, side) },
                                    )
                                }
                            }
                            Button(
                                onClick = { identityDocPicker.launch(arrayOf("image/jpeg", "image/png", "application/pdf")) },
                                enabled = !uiState.isSubmitting,
                                shape = AcmsButtonShape,
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("upload_identity_doc_button"),
                            ) {
                                Text(accStrings.pickAndUploadDocButton)
                            }
                            uiState.identityDocs.documents.forEach { doc ->
                                Surface(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${doc.documentType} (${doc.side.orEmpty()})", fontWeight = FontWeight.SemiBold)
                                            Text(statusText(doc.status), style = MaterialTheme.typography.bodySmall)
                                        }
                                        Row {
                                            TextButton(onClick = { onPreviewIdentityDoc(doc.id) }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                                                Text(accStrings.previewButton)
                                            }
                                            if (doc.canDelete) {
                                                TextButton(onClick = { onDeleteIdentityDoc(doc.id) }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                                                    Text(accStrings.deleteButton, color = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        AccountTab.SECURITY_RUBIKA -> SecurityAndRubikaTab(
                            uiState = uiState,
                            accStrings = accStrings,
                            onPasswordFieldsChanged = onPasswordFieldsChanged,
                            onSubmitPasswordChange = onSubmitPasswordChange,
                            onLoadAccountPhoto = onLoadAccountPhoto,
                            onWithdrawBiometric = onWithdrawBiometric,
                            onGenerateRubikaCode = onGenerateRubikaCode,
                            onUnlinkRubika = onUnlinkRubika,
                        )

                        AccountTab.FAMILY -> FamilyMemberPanel(
                            uiState = uiState,
                            strings = accStrings,
                            regStrings = regStrings,
                            onHouseholdChanged = onHouseholdChanged,
                            onUpdateNewMember = onUpdateNewMember,
                            onAddMember = onAddMember,
                            onSelectMember = onSelectMember,
                            onDeleteMember = onDeleteMember,
                            onUploadMemberDoc = onUploadMemberDoc,
                            onUploadMemberPhoto = onUploadMemberPhoto,
                            onVerifyMemberBiometric = onVerifyMemberBiometric,
                            onWithdrawMemberBiometric = onWithdrawMemberBiometric,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileTabSection(
    uiState: AccountUiState,
    accStrings: AcmsAccountStrings,
    regStrings: com.example.localization.AcmsRegistrationStrings,
    onUpdateProfile: ((com.example.account.AccountProfileDto) -> com.example.account.AccountProfileDto) -> Unit,
    onSaveProfile: () -> Unit,
) {
    val p = uiState.profileDraft
    if (uiState.profileVersion.isNotBlank()) {
        Text("${accStrings.profileVersionLabel} ${uiState.profileVersion}", style = MaterialTheme.typography.bodySmall)
    }
    OutlinedTextField(p.fullName, { v -> onUpdateProfile { it.copy(fullName = v) } }, label = { Text(regStrings.fullNameLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth().guideTarget("fullName").testTag("profile_full_name"))
    OutlinedTextField(p.fatherName, { v -> onUpdateProfile { it.copy(fatherName = v) } }, label = { Text(regStrings.fatherNameLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth().guideTarget("father").testTag("profile_father_name"))
    OutlinedTextField(p.phone, { v -> onUpdateProfile { it.copy(phone = v) } }, label = { Text(regStrings.phoneLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth().guideTarget("phone").testTag("profile_phone"))
    OutlinedTextField(p.dateOfBirth, { v -> onUpdateProfile { it.copy(dateOfBirth = v) } }, label = { Text(regStrings.dateOfBirthLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth().guideTarget("birth").testTag("profile_dob"))
    OutlinedTextField(p.nationality, { v -> onUpdateProfile { it.copy(nationality = v.uppercase()) } }, label = { Text(regStrings.nationalityLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(p.residenceCountry, { v -> onUpdateProfile { it.copy(residenceCountry = v) } }, label = { Text(regStrings.residenceCountryLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(p.residenceCity, { v -> onUpdateProfile { it.copy(residenceCity = v) } }, label = { Text(regStrings.residenceCityLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(p.address, { v -> onUpdateProfile { it.copy(address = v) } }, label = { Text(regStrings.addressLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(p.postalCode, { v -> onUpdateProfile { it.copy(postalCode = v) } }, label = { Text(regStrings.postalCodeLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(p.identityDocumentNumber, { v -> onUpdateProfile { it.copy(identityDocumentNumber = v) } }, label = { Text(regStrings.docNumberLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Button(
        onClick = onSaveProfile,
        enabled = !uiState.isSubmitting,
        shape = AcmsButtonShape,
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("save_profile_button"),
    ) {
        Text(accStrings.saveProfileButton)
    }
}

@Composable
private fun SecurityAndRubikaTab(
    uiState: AccountUiState,
    accStrings: AcmsAccountStrings,
    onPasswordFieldsChanged: (String?, String?, String?) -> Unit,
    onSubmitPasswordChange: () -> Unit,
    onLoadAccountPhoto: () -> Unit,
    onWithdrawBiometric: () -> Unit,
    onGenerateRubikaCode: () -> Unit,
    onUnlinkRubika: () -> Unit,
) {
    Text(accStrings.changePasswordTitle, style = MaterialTheme.typography.titleSmall)
    OutlinedTextField(uiState.currentPassword, { onPasswordFieldsChanged(it, null, null) }, label = { Text(accStrings.currentPasswordLabel) }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth().guideTarget("password").testTag("change_pw_current"))
    OutlinedTextField(uiState.newPassword, { onPasswordFieldsChanged(null, it, null) }, label = { Text(accStrings.newPasswordLabel) }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth().guideTarget("newPassword").testTag("change_pw_new"))
    OutlinedTextField(uiState.confirmNewPassword, { onPasswordFieldsChanged(null, null, it) }, label = { Text(accStrings.confirmPasswordLabel) }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth().guideTarget("repeatPassword").testTag("change_pw_confirm"))
    Button(
        onClick = onSubmitPasswordChange,
        enabled = !uiState.isSubmitting,
        shape = AcmsButtonShape,
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).guideTarget("submit").testTag("submit_change_password_button"),
    ) {
        Text(accStrings.changePasswordButton)
    }

    Text(accStrings.accountPhotoTitle, style = MaterialTheme.typography.titleSmall)
    uiState.accountPhotoPayload?.let { payload ->
        val bmp = remember(payload.bytes) { BitmapFactory.decodeByteArray(payload.bytes, 0, payload.bytes.size) }
        if (bmp != null) {
            Image(bitmap = bmp.asImageBitmap(), contentDescription = accStrings.accountPhotoTitle, modifier = Modifier.fillMaxWidth().height(180.dp))
        }
    }
    OutlinedButton(
        onClick = onLoadAccountPhoto,
        enabled = !uiState.isLoading,
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("load_account_photo_button"),
    ) {
        Text(accStrings.loadAccountPhotoButton)
    }

    Text(accStrings.rubikaTitle, style = MaterialTheme.typography.titleSmall)
    val r = uiState.rubikaStatus
    Text(
        text = when {
            r == null || !r.enabled -> accStrings.rubikaDisabledNote
            r.linked -> accStrings.rubikaLinkedNote
            else -> accStrings.rubikaUnlinkedNote
        },
        style = MaterialTheme.typography.bodySmall,
    )
    if (r != null && !r.botUsername.isNullOrBlank()) {
        Text("${accStrings.rubikaBotPrefix} @${r.botUsername}", style = MaterialTheme.typography.bodySmall)
    }
    if (!uiState.rubikaGeneratedCode.isNullOrBlank()) {
        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${accStrings.rubikaCodeLabel} ${uiState.rubikaGeneratedCode}", fontWeight = FontWeight.Bold, modifier = Modifier.testTag("rubika_generated_code"))
                Text(accStrings.rubikaManualInstruction, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (r?.enabled == true) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onGenerateRubikaCode,
                enabled = !uiState.isSubmitting,
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("generate_rubika_code_button"),
            ) {
                Text(accStrings.rubikaGenerateCodeButton)
            }
            if (r.linked) {
                OutlinedButton(
                    onClick = onUnlinkRubika,
                    enabled = !uiState.isSubmitting,
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("unlink_rubika_button"),
                ) {
                    Text(accStrings.rubikaUnlinkButton)
                }
            }
        }
    }

    Text(accStrings.withdrawBiometricTitle, style = MaterialTheme.typography.titleSmall)
    OutlinedButton(
        onClick = onWithdrawBiometric,
        enabled = !uiState.isSubmitting,
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("withdraw_biometric_button"),
    ) {
        Text(accStrings.withdrawBiometricButton, color = MaterialTheme.colorScheme.error)
    }
}
