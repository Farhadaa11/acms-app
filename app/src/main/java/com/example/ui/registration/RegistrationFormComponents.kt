package com.example.ui.registration

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.guideTarget
import com.example.localization.AcmsRegistrationStrings
import com.example.registration.CitizenGender
import com.example.registration.IdentityDocType
import com.example.registration.PhotoValidationError
import com.example.registration.RegistrationPhotoValidator
import com.example.registration.RegistrationTrack
import com.example.ui.theme.AcmsSuccess
import kotlinx.coroutines.*

@Composable
fun RegistrationIdentityFormSection(
    uiState: RegistrationUiState,
    strings: AcmsRegistrationStrings,
    onTrackChanged: (RegistrationTrack) -> Unit,
    onUpdateForm: ((RegistrationFormFields) -> RegistrationFormFields, String?) -> Unit,
    onPhotoValidated: (com.example.registration.PhotoValidationResult) -> Unit,
    onDocumentBytesSelected: (ByteArray) -> Unit,
    onPhotoFeeConsentChanged: (Boolean) -> Unit,
    onBiometricConsentChanged: (Boolean) -> Unit,
    page: Int,
) {
    val context = LocalContext.current
    val form = uiState.form

    val scope = rememberCoroutineScope()
    val portraitPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null)
                scope.launch {
                    onPhotoValidated(
                        withContext(Dispatchers.IO) {
                            RegistrationPhotoValidator.validateAndroidUri(context, uri)
                        }
                    )
                }
        }
    val documentPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null)
                scope.launch {
                    val bytes =
                        withContext(Dispatchers.IO) {
                            runCatching {
                                    context.contentResolver.openInputStream(uri)?.use { stream ->
                                        val output = java.io.ByteArrayOutputStream()
                                        val buffer = ByteArray(8192)
                                        while (true) {
                                            val count = stream.read(buffer)
                                            if (count < 0) break
                                            require(output.size() + count <= 12 * 1024 * 1024)
                                            output.write(buffer, 0, count)
                                        }
                                        output.toByteArray()
                                    }
                                }
                                .getOrNull()
                        }
                    onDocumentBytesSelected(bytes ?: byteArrayOf())
                }
        }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (page == 0) {
            Text(
                text = strings.trackLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RegistrationOptionChip(
                    label = strings.trackAfghan,
                    selected = form.track == RegistrationTrack.AFGHAN,
                    enabled = !uiState.isSubmitting,
                    testTag = "track_afghan_chip",
                    modifier = Modifier.weight(1f).guideTarget("trackType"),
                    onClick = { onTrackChanged(RegistrationTrack.AFGHAN) },
                )
                RegistrationOptionChip(
                    label = strings.trackNonAfghan,
                    selected = form.track == RegistrationTrack.NON_AFGHAN,
                    enabled = !uiState.isSubmitting,
                    testTag = "track_non_afghan_chip",
                    modifier = Modifier.weight(1f),
                    onClick = { onTrackChanged(RegistrationTrack.NON_AFGHAN) },
                )
            }

            RegField(
                value = form.fullName,
                onValueChange = { v -> onUpdateForm({ it.copy(fullName = v) }, "fullName") },
                label = strings.fullNameLabel,
                errorText = resolveFieldError(uiState.fieldErrors["fullName"], strings),
                enabled = !uiState.isSubmitting,
                guideId = "fullName",
                testTag = "reg_full_name_input",
            )
            RegField(
                value = form.fatherName,
                onValueChange = { v -> onUpdateForm({ it.copy(fatherName = v) }, "fatherName") },
                label = strings.fatherNameLabel,
                errorText = resolveFieldError(uiState.fieldErrors["fatherName"], strings),
                enabled = !uiState.isSubmitting,
                guideId = "father",
                testTag = "reg_father_name_input",
            )
            RegField(
                value = form.phone,
                onValueChange = { v -> onUpdateForm({ it.copy(phone = v) }, "phone") },
                label = strings.phoneLabel,
                placeholder = "+989123456789",
                keyboardType = KeyboardType.Phone,
                errorText = resolveFieldError(uiState.fieldErrors["phone"], strings),
                enabled = !uiState.isSubmitting,
                guideId = "phone",
                testTag = "reg_phone_input",
            )
            SolarBirthDate(
                form.dateOfBirth,
                strings.dateOfBirthLabel,
                uiState.fieldErrors.containsKey("dateOfBirth"),
            ) { iso ->
                onUpdateForm({ it.copy(dateOfBirth = iso) }, "dateOfBirth")
            }

            Text(text = strings.genderLabel, style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RegistrationOptionChip(
                    label = strings.genderMale,
                    selected = form.gender == CitizenGender.MALE,
                    enabled = !uiState.isSubmitting,
                    testTag = "reg_gender_male_chip",
                    modifier = Modifier.weight(1f).guideTarget("gender"),
                    onClick = { onUpdateForm({ it.copy(gender = CitizenGender.MALE) }, "gender") },
                )
                RegistrationOptionChip(
                    label = strings.genderFemale,
                    selected = form.gender == CitizenGender.FEMALE,
                    enabled = !uiState.isSubmitting,
                    testTag = "reg_gender_female_chip",
                    modifier = Modifier.weight(1f),
                    onClick = { onUpdateForm({ it.copy(gender = CitizenGender.FEMALE) }, "gender") },
                )
            }

            RegField(
                value = form.nationality,
                onValueChange = { v ->
                    onUpdateForm({ it.copy(nationality = v.uppercase()) }, "nationality")
                },
                label = strings.nationalityLabel,
                supportingText =
                    if (form.track == RegistrationTrack.AFGHAN) strings.nationalityAfghanLockedNote
                    else null,
                errorText = resolveFieldError(uiState.fieldErrors["nationality"], strings),
                enabled = !uiState.isSubmitting && form.track != RegistrationTrack.AFGHAN,
                guideId = "nationality",
                testTag = "reg_nationality_input",
            )
            RegField(
                value = form.residenceCountry,
                onValueChange = { v ->
                    onUpdateForm({ it.copy(residenceCountry = v.uppercase()) }, "residenceCountry")
                },
                label = strings.residenceCountryLabel,
                errorText = resolveFieldError(uiState.fieldErrors["residenceCountry"], strings),
                enabled = !uiState.isSubmitting,
                guideId = "country",
                testTag = "reg_residence_country_input",
            )
            RegField(
                value = form.residenceCity,
                onValueChange = { v ->
                    onUpdateForm({ it.copy(residenceCity = v) }, "residenceCity")
                },
                label = strings.residenceCityLabel,
                errorText = resolveFieldError(uiState.fieldErrors["residenceCity"], strings),
                enabled = !uiState.isSubmitting,
                guideId = "city",
                testTag = "reg_residence_city_input",
            )
            RegField(
                value = form.address,
                onValueChange = { v -> onUpdateForm({ it.copy(address = v) }, "address") },
                label = strings.addressLabel,
                errorText = resolveFieldError(uiState.fieldErrors["address"], strings),
                enabled = !uiState.isSubmitting,
                guideId = "address",
                testTag = "reg_address_input",
            )
            RegField(
                value = form.postalCode,
                onValueChange = { v -> onUpdateForm({ it.copy(postalCode = v) }, "postalCode") },
                label = strings.postalCodeLabel,
                errorText = resolveFieldError(uiState.fieldErrors["postalCode"], strings),
                enabled = !uiState.isSubmitting,
                guideId = "postal",
                testTag = "reg_postal_code_input",
            )

            Text(text = strings.docTypeLabel, style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                        IdentityDocType.TAZKIRA to strings.docTypeTazkira,
                        IdentityDocType.PASSPORT to strings.docTypePassport,
                        IdentityDocType.AMAYESH to strings.docTypeAmayesh,
                    )
                    .filter {
                        form.track == RegistrationTrack.AFGHAN ||
                            it.first == IdentityDocType.PASSPORT
                    }
                    .forEach { (docType, label) ->
                        RegistrationOptionChip(
                            label = label,
                            selected = form.identityDocumentType == docType,
                            enabled = !uiState.isSubmitting,
                            testTag = "reg_doctype_${docType.apiValue.lowercase()}",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onUpdateForm(
                                    { it.copy(identityDocumentType = docType) },
                                    "identityDocumentType",
                                )
                            },
                        )
                    }
            }

            RegField(
                value = form.identityDocumentNumber,
                onValueChange = { v ->
                    onUpdateForm({ it.copy(identityDocumentNumber = v) }, "identityDocumentNumber")
                },
                label = strings.docNumberLabel,
                errorText =
                    resolveFieldError(uiState.fieldErrors["identityDocumentNumber"], strings),
                enabled = !uiState.isSubmitting,
                guideId = "documentId",
                testTag = "reg_doc_number_input",
            )
        } else if (page == 1) {
            RegField(
                value = form.username,
                onValueChange = { v -> onUpdateForm({ it.copy(username = v) }, "username") },
                label = strings.usernameLabel,
                errorText = resolveFieldError(uiState.fieldErrors["username"], strings),
                enabled = !uiState.isSubmitting,
                guideId = "username",
                testTag = "reg_username_input",
            )
            RegField(
                value = form.password,
                onValueChange = { v -> onUpdateForm({ it.copy(password = v) }, "password") },
                label = strings.passwordLabel,
                supportingText = strings.passwordPolicyHint,
                errorText = resolveFieldError(uiState.fieldErrors["password"], strings),
                isPassword = true,
                enabled = !uiState.isSubmitting,
                guideId = "newPassword",
                testTag = "reg_password_input",
            )
            RegField(
                value = form.confirmPassword,
                onValueChange = { v ->
                    onUpdateForm({ it.copy(confirmPassword = v) }, "confirmPassword")
                },
                label = strings.confirmPasswordLabel,
                errorText = resolveFieldError(uiState.fieldErrors["confirmPassword"], strings),
                isPassword = true,
                enabled = !uiState.isSubmitting,
                guideId = "repeatPassword",
                testTag = "reg_confirm_password_input",
            )
            RegField(
                value = form.email,
                onValueChange = { v -> onUpdateForm({ it.copy(email = v) }, "email") },
                label = strings.emailLabel,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done,
                errorText = resolveFieldError(uiState.fieldErrors["email"], strings),
                enabled = !uiState.isSubmitting,
                guideId = "email",
                testTag = "reg_email_input",
            )
        } else {
            ConsentCheckboxRow(
                checked = uiState.biometricConsent,
                label = strings.biometricConsentCheckbox,
                enabled = !uiState.isSubmitting,
                testTag = "form_biometric_consent_checkbox",
                onCheckedChange = onBiometricConsentChanged,
            )
            // Portrait 3:4 photo picker card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Outlined.PhotoCamera,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            strings.portraitPhotoSectionTitle,
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    Text(
                        strings.portraitPhotoRules,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (uiState.portraitPhoto != null && uiState.photoDescriptor != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = AcmsSuccess,
                            )
                            Text(
                                text =
                                    strings.portraitValidBadge.format(
                                        uiState.portraitPhoto.width,
                                        uiState.portraitPhoto.height,
                                    ),
                                style = MaterialTheme.typography.labelMedium,
                                color = AcmsSuccess,
                            )
                        }
                    }
                    val photoErrText =
                        when (uiState.portraitPhotoError) {
                            PhotoValidationError.UNSUPPORTED_FORMAT -> strings.photoErrFormat
                            PhotoValidationError.FILE_TOO_LARGE -> strings.photoErrSize
                            PhotoValidationError.DIMENSIONS_TOO_SMALL -> strings.photoErrDimensions
                            PhotoValidationError.INVALID_ASPECT_RATIO_3_4 -> strings.photoErrRatio
                            PhotoValidationError.DECODE_FAILED -> strings.photoErrDecode
                            null ->
                                if (uiState.fieldErrors.containsKey("photo"))
                                    strings.photoRequiredError
                                else null
                        }
                    if (photoErrText != null) {
                        Text(
                            photoErrText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            portraitPicker.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        },
                        enabled = uiState.biometricConsent && !uiState.isSubmitting,
                        modifier =
                            Modifier.fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .guideTarget("photo")
                                .testTag("pick_portrait_photo_button"),
                    ) {
                        Text(
                            if (uiState.portraitPhoto == null) strings.pickPortraitPhotoButton
                            else strings.replacePortraitPhotoButton
                        )
                    }
                }
            }

            if (form.track == RegistrationTrack.AFGHAN) {
                // Document photo picker (required for AFGHAN track docDescriptor)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Badge,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                strings.documentPhotoSectionTitle,
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        Text(
                            strings.documentPhotoRules,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (uiState.docDescriptor != null)
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = strings.documentPhotoSectionTitle,
                                tint = AcmsSuccess,
                            )
                        if (uiState.fieldErrors.containsKey("docDescriptor")) {
                            Text(
                                strings.docDescriptorRequiredError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                documentPicker.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            },
                            enabled = uiState.biometricConsent && !uiState.isSubmitting,
                            modifier =
                                Modifier.fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .guideTarget("documentPhoto")
                                    .testTag("pick_document_photo_button"),
                        ) {
                            Text(
                                if (uiState.docDescriptor != null)
                                    strings.replaceDocumentPhotoButton
                                else strings.pickDocumentPhotoButton
                            )
                        }
                    }
                }

                // Unchecked-by-default explicit consents
            }
            ConsentCheckboxRow(
                checked = uiState.photoFeeConsent,
                label = strings.photoFeeConsentCheckbox,
                enabled = !uiState.isSubmitting,
                guideId = "photoFee",
                testTag = "form_photo_fee_consent_checkbox",
                onCheckedChange = onPhotoFeeConsentChanged,
            )
            if (
                uiState.fieldErrors.containsKey("consent") ||
                    uiState.fieldErrors.containsKey("photoFeeConsent")
            ) {
                Text(
                    strings.consentRequiredError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
fun ConsentCheckboxRow(
    guideId: String = "consent",
    checked: Boolean,
    label: String,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier =
            Modifier.fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .guideTarget(guideId)
                .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}

@Composable
fun RegistrationOptionChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color =
            if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
        border =
            BorderStroke(
                width = if (selected) 1.5.dp else 1.dp,
                color =
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline,
            ),
        modifier = modifier.defaultMinSize(minHeight = 48.dp).testTag(testTag),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
        ) {
            Text(
                text = label,
                style =
                    MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
            )
        }
    }
}

@Composable
private fun RegField(
    guideId: String,
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String? = null,
    supportingText: String? = null,
    errorText: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    isPassword: Boolean = false,
    enabled: Boolean = true,
    testTag: String,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        shape = RoundedCornerShape(16.dp),
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        supportingText = (errorText ?: supportingText)?.let { { Text(it) } },
        isError = errorText != null,
        enabled = enabled,
        singleLine = true,
        visualTransformation =
            if (isPassword) PasswordVisualTransformation()
            else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        modifier = Modifier.fillMaxWidth().guideTarget(guideId).testTag(testTag),
    )
}

private fun resolveFieldError(code: String?, strings: AcmsRegistrationStrings): String? =
    when (code) {
        null -> null
        "password_mismatch" -> strings.passwordMismatchError
        "afghan_track" -> strings.afghanTrackMismatchError
        "consent",
        "photoFeeConsent" -> strings.consentRequiredError
        "photo" -> strings.photoRequiredError
        "docDescriptor" -> strings.docDescriptorRequiredError
        else ->
            if (code.isNotBlank() && code.any { !it.isLetterOrDigit() && it != '_' }) code
            else strings.fieldInvalidError
    }
