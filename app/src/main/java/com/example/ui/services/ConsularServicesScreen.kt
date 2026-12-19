package com.example.ui.services

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.consular.ConsularFieldSpec
import com.example.consular.ConsularFieldType
import com.example.consular.ConsularServiceCatalog
import com.example.consular.ConsularServiceId
import com.example.consular.ConsularServiceSpec
import com.example.localization.AcmsLanguage
import com.example.localization.AcmsStringCatalog
import com.example.ui.components.HistoricalBackgroundSlideshow
import com.example.ui.components.LanguageSelectorPill
import com.example.ui.login.AcmsOutlinedField
import com.example.ui.theme.AcmsBadgeShape
import com.example.ui.theme.AcmsButtonShape
import com.example.ui.theme.AcmsCardShape
import com.example.ui.theme.AcmsSuccess
import com.example.ui.theme.AcmsSuccessContainer

@Composable
fun ConsularServicesScreen(
    language: AcmsLanguage,
    uiState: ConsularServicesUiState,
    onLanguageSelected: (AcmsLanguage) -> Unit,
    onSelectService: (ConsularServiceId) -> Unit,
    onFieldChanged: (String, String) -> Unit,
    onTrackingCodeChanged: (String) -> Unit,
    onSubmitServiceRequest: () -> Unit,
    onCheckServiceResult: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = remember(language) { AcmsStringCatalog.forLanguage(language) }
    val labels = remember(language) { ConsularScreenLabels.forLanguage(language) }
    val selectedSpec = remember(uiState.selectedServiceId) {
        ConsularServiceCatalog.byId(uiState.selectedServiceId)
    }
    val context = LocalContext.current
    val openOfficialPortal: (String) -> Unit = { url ->
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        runCatching { context.startActivity(intent) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("consular_services_screen"),
    ) {
        HistoricalBackgroundSlideshow(
            currentPhotoIndex = 0,
            onPhotoIndexChanged = {},
            forceReduceMotion = true,
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding(),
        ) {
            val isWideScreen = maxWidth >= 840.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top utility bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = if (isWideScreen) 1040.dp else 560.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                        ) {
                            IconButton(
                                onClick = onNavigateBack,
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("services_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = strings.backToLogin,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        Surface(
                            shape = AcmsBadgeShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                        ) {
                            Text(
                                text = labels.screenTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }

                    LanguageSelectorPill(
                        selectedLanguage = language,
                        selectorContentDescription = strings.languageSelectorCd,
                        onLanguageSelected = onLanguageSelected,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (isWideScreen) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 1040.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        // Left pane: Service directory
                        Column(
                            modifier = Modifier
                                .weight(0.36f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ConsularServiceCatalog.services.forEach { spec ->
                                ServiceDirectoryCard(
                                    spec = spec,
                                    language = language,
                                    selected = spec.id == uiState.selectedServiceId,
                                    onClick = { onSelectService(spec.id) },
                                )
                            }
                        }

                        // Right pane: Service details, fields, and result field
                        Column(
                            modifier = Modifier
                                .weight(0.64f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            ServiceDetailContent(
                                spec = selectedSpec,
                                language = language,
                                labels = labels,
                                uiState = uiState,
                                onFieldChanged = onFieldChanged,
                                onTrackingCodeChanged = onTrackingCodeChanged,
                                onSubmitServiceRequest = onSubmitServiceRequest,
                                onCheckServiceResult = onCheckServiceResult,
                                onOpenOfficialPortal = { openOfficialPortal(selectedSpec.officialUrl) },
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 560.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Horizontal service selector strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ConsularServiceCatalog.services.forEach { spec ->
                                ServiceChipItem(
                                    spec = spec,
                                    language = language,
                                    selected = spec.id == uiState.selectedServiceId,
                                    onClick = { onSelectService(spec.id) },
                                )
                            }
                        }

                        ServiceDetailContent(
                            spec = selectedSpec,
                            language = language,
                            labels = labels,
                            uiState = uiState,
                            onFieldChanged = onFieldChanged,
                            onTrackingCodeChanged = onTrackingCodeChanged,
                            onSubmitServiceRequest = onSubmitServiceRequest,
                            onCheckServiceResult = onCheckServiceResult,
                            onOpenOfficialPortal = { openOfficialPortal(selectedSpec.officialUrl) },
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ServiceChipItem(
    spec: ConsularServiceSpec,
    language: AcmsLanguage,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
            },
        ),
        tonalElevation = if (selected) 3.dp else 1.dp,
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag("service_chip_${spec.id.name.lowercase()}"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = serviceIcon(spec.id),
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = spec.localizedTitle(language),
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ServiceDirectoryCard(
    spec: ConsularServiceSpec,
    language: AcmsLanguage,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = AcmsCardShape,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.96f)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.93f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
        ),
        tonalElevation = if (selected) 4.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .testTag("service_dir_${spec.id.name.lowercase()}"),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = serviceIcon(spec.id),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = spec.localizedTitle(language),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = spec.localizedSummary(language),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ServiceDetailContent(
    spec: ConsularServiceSpec,
    language: AcmsLanguage,
    labels: ConsularScreenLabels,
    uiState: ConsularServicesUiState,
    onFieldChanged: (String, String) -> Unit,
    onTrackingCodeChanged: (String) -> Unit,
    onSubmitServiceRequest: () -> Unit,
    onCheckServiceResult: () -> Unit,
    onOpenOfficialPortal: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val allFields = remember(spec.id) {
        ConsularServiceCatalog.commonApplicantFields + spec.extraFields
    }

    // 1. Service Overview & Official Requirements ("چیزها می‌خواهد")
    Surface(
        shape = AcmsCardShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        tonalElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("service_requirements_card"),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = serviceIcon(spec.id),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = spec.localizedTitle(language),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = spec.localizedSummary(language),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Attendance / Biometric / Video verification note
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = spec.localizedAttendanceNote(language),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = labels.requiredDocumentsHeader,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(8.dp))

            spec.localizedRequirements(language).forEach { requirement ->
                Row(
                    modifier = Modifier.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircleOutline,
                        contentDescription = null,
                        tint = AcmsSuccess,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp),
                    )
                    Text(
                        text = requirement,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onOpenOfficialPortal,
                shape = AcmsButtonShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("open_official_portal_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(labels.openOfficialWebsite, style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    // 2. Required Information Form ("اطلاعات می‌خواهد")
    Surface(
        shape = AcmsCardShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        tonalElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("service_form_card"),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = labels.requiredInfoHeader,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = labels.requiredInfoSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(12.dp))

            allFields.forEachIndexed { index, field ->
                ServiceDynamicTextField(
                    field = field,
                    language = language,
                    value = uiState.fieldValues[field.key].orEmpty(),
                    hasError = field.key in uiState.fieldErrors,
                    errorMessage = if (field.fieldType == ConsularFieldType.PHONE) {
                        labels.invalidPhoneError
                    } else {
                        labels.requiredFieldError
                    },
                    enabled = !uiState.isSubmitting,
                    isLast = index == allFields.lastIndex,
                    onValueChange = { onFieldChanged(field.key, it) },
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            Button(
                onClick = {
                    focusManager.clearFocus()
                    onSubmitServiceRequest()
                },
                enabled = !uiState.isSubmitting && !uiState.isCheckingStatus,
                shape = AcmsButtonShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_consular_request_button"),
            ) {
                if (uiState.isSubmitting) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Text(labels.submitRequestButton, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    // 3. Tracking Lookup & Service Result Field ("فیلد نتیجه خدمت")
    Surface(
        shape = AcmsCardShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("service_result_card"),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.FactCheck,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = labels.serviceResultFieldTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            AcmsOutlinedField(
                value = uiState.trackingCodeInput,
                onValueChange = onTrackingCodeChanged,
                label = labels.trackingCodeLabel,
                placeholder = labels.trackingCodePlaceholder,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                errorText = if (uiState.trackingCodeError) labels.trackingCodeErrorText else null,
                enabled = !uiState.isCheckingStatus && !uiState.isSubmitting,
                imeAction = ImeAction.Search,
                fieldTestTag = "tracking_code_input",
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = {
                    focusManager.clearFocus()
                    onCheckServiceResult()
                },
                enabled = !uiState.isCheckingStatus && !uiState.isSubmitting,
                shape = AcmsButtonShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("check_service_result_button"),
            ) {
                if (uiState.isCheckingStatus) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Text(labels.checkResultButton, style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            // Dedicated Service Result Output Box
            ServiceResultOutputBox(
                resultDisplay = uiState.resultDisplay,
                language = language,
                labels = labels,
                onOpenOfficialPortal = onOpenOfficialPortal,
            )
        }
    }
}

@Composable
private fun ServiceDynamicTextField(
    field: ConsularFieldSpec,
    language: AcmsLanguage,
    value: String,
    hasError: Boolean,
    errorMessage: String,
    enabled: Boolean,
    isLast: Boolean,
    onValueChange: (String) -> Unit,
) {
    val keyboardType = when (field.fieldType) {
        ConsularFieldType.PHONE -> KeyboardType.Phone
        ConsularFieldType.NUMBER -> KeyboardType.Number
        ConsularFieldType.TEXT, ConsularFieldType.DATE -> KeyboardType.Text
    }
    AcmsOutlinedField(
        value = value,
        onValueChange = onValueChange,
        label = field.localizedLabel(language),
        placeholder = field.localizedHint(language),
        leadingIcon = {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Assignment,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        errorText = if (hasError) errorMessage else null,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = if (isLast) ImeAction.Done else ImeAction.Next,
        ),
        imeAction = if (isLast) ImeAction.Done else ImeAction.Next,
        fieldTestTag = "service_field_${field.key}",
    )
}

@Composable
private fun ServiceResultOutputBox(
    resultDisplay: ServiceResultDisplay,
    language: AcmsLanguage,
    labels: ConsularScreenLabels,
    onOpenOfficialPortal: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = when (resultDisplay) {
            is ServiceResultDisplay.ServerResult -> AcmsSuccessContainer
            is ServiceResultDisplay.NotFound,
            ServiceResultDisplay.RateLimited -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
            is ServiceResultDisplay.ValidatedFallback -> MaterialTheme.colorScheme.surfaceVariant
            ServiceResultDisplay.Idle -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = when (resultDisplay) {
                is ServiceResultDisplay.ServerResult -> AcmsSuccess.copy(alpha = 0.45f)
                is ServiceResultDisplay.NotFound,
                ServiceResultDisplay.RateLimited -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("service_result_output_box"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            when (resultDisplay) {
                ServiceResultDisplay.Idle -> {
                    Text(
                        text = labels.resultIdlePlaceholder,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                is ServiceResultDisplay.ServerResult -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = AcmsSuccess,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${labels.resultStatusPrefix} ${resultDisplay.status}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF0F5132),
                        )
                    }
                    if (resultDisplay.trackingCode.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${labels.trackingCodeLabel}: ${resultDisplay.trackingCode}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF0F5132),
                        )
                    }
                    if (resultDisplay.message.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = resultDisplay.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF0F5132),
                        )
                    }
                    if (resultDisplay.updatedAt.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = resultDisplay.updatedAt,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF0F5132),
                        )
                    }
                }
                is ServiceResultDisplay.NotFound -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${labels.resultNotFound} (${resultDisplay.trackingCode})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
                ServiceResultDisplay.RateLimited -> {
                    Text(
                        text = labels.resultRateLimited,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                is ServiceResultDisplay.ValidatedFallback -> {
                    val spec = ConsularServiceCatalog.byId(resultDisplay.serviceId)
                    Text(
                        text = if (resultDisplay.isNetworkError) {
                            labels.resultOfflineGuidance
                        } else {
                            labels.resultServerPendingGuidance
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${labels.selectedServicePrefix} ${spec.localizedTitle(language)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    resultDisplay.submittedFields.forEach { (key, value) ->
                        if (value.isNotBlank() && key != "service_type") {
                            Text(
                                text = "• $key: $value",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenOfficialPortal,
                        shape = AcmsButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Public,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(labels.openOfficialWebsite, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

private fun serviceIcon(id: ConsularServiceId): ImageVector = when (id) {
    ConsularServiceId.PASSPORT -> Icons.Outlined.Book
    ConsularServiceId.TAZKIRA -> Icons.Outlined.Badge
    ConsularServiceId.POWER_OF_ATTORNEY -> Icons.Outlined.Gavel
    ConsularServiceId.DOCUMENT_LEGALIZATION -> Icons.Outlined.Verified
    ConsularServiceId.CIVIL_REGISTRATION -> Icons.Outlined.Description
    ConsularServiceId.LAISSEZ_PASSER -> Icons.Outlined.FlightTakeoff
    ConsularServiceId.VISA -> Icons.Outlined.Public
}

private data class ConsularScreenLabels(
    val screenTitle: String,
    val requiredDocumentsHeader: String,
    val requiredInfoHeader: String,
    val requiredInfoSubtitle: String,
    val openOfficialWebsite: String,
    val submitRequestButton: String,
    val serviceResultFieldTitle: String,
    val trackingCodeLabel: String,
    val trackingCodePlaceholder: String,
    val trackingCodeErrorText: String,
    val checkResultButton: String,
    val requiredFieldError: String,
    val invalidPhoneError: String,
    val resultIdlePlaceholder: String,
    val resultStatusPrefix: String,
    val resultNotFound: String,
    val resultRateLimited: String,
    val resultOfflineGuidance: String,
    val resultServerPendingGuidance: String,
    val selectedServicePrefix: String,
) {
    companion object {
        fun forLanguage(language: AcmsLanguage): ConsularScreenLabels = when (language) {
            AcmsLanguage.IRAN, AcmsLanguage.DARI -> ConsularScreenLabels(
                screenTitle = "خدمات کنسولی سفارت",
                requiredDocumentsHeader = "مدارک و چیزهایی که سفارت می‌خواهد:",
                requiredInfoHeader = "اطلاعات و فیلدهای مورد نیاز:",
                requiredInfoSubtitle = "اطلاعات متقاضی را دقیق مطابق تذکره و پاسپورت وارد کنید (شماره موبایل ایران و افغانستان پذیرفته می‌شود).",
                openOfficialWebsite = "باز کردن سایت رسمی وزارت خارجه / سفارت",
                submitRequestButton = "ثبت و بررسی درخواست خدمت",
                serviceResultFieldTitle = "فیلد نتیجه خدمت و پیگیری وضعیت",
                trackingCodeLabel = "کد رهگیری / شماره درخواست",
                trackingCodePlaceholder = "مثلاً ACMS-2026-1045",
                trackingCodeErrorText = "کد رهگیری معتبر (حداقل ۴ کاراکتر) وارد کنید.",
                checkResultButton = "استعلام نتیجه خدمت",
                requiredFieldError = "تکمیل این فیلد الزامی است.",
                invalidPhoneError = "شماره موبایل معتبر ایران (09XXXXXXXXX) یا افغانستان (07XXXXXXXX) وارد کنید.",
                resultIdlePlaceholder = "نتیجه خدمت پس از ثبت درخواست یا استعلام کد رهگیری در این بخش نمایش داده می‌شود.",
                resultStatusPrefix = "نتیجه خدمت:",
                resultNotFound = "درخواستی با این کد رهگیری در سرور ثبت نشده است",
                resultRateLimited = "تعداد درخواست‌ها زیاد است؛ لطفاً چند لحظه بعد دوباره تلاش کنید.",
                resultOfflineGuidance = "اطلاعات فرم به‌درستی اعتبارسنجی شد، اما اتصال به سرور زنده سفارت برقرار نشد. از سایت رسمی سفارت ادامه دهید:",
                resultServerPendingGuidance = "اطلاعات فرم آماده ارسال است؛ در حال حاضر پاسخ مستقیم از سرور دریافت نشد. خلاصه درخواست شما:",
                selectedServicePrefix = "خدمت انتخاب‌شده:",
            )
            AcmsLanguage.PASHTO -> ConsularScreenLabels(
                screenTitle = "د سفارت قونسلي خدمتونه",
                requiredDocumentsHeader = "اړین اسناد او هغه څه چې سفارت یې غواړي:",
                requiredInfoHeader = "اړین معلومات او د فورم برخې:",
                requiredInfoSubtitle = "د غوښتونکي معلومات د تذکرې او پاسپورټ مطابق سم ولیکئ (د ایران او افغانستان موبایل شمېرې منل کېږي).",
                openOfficialWebsite = "د بهرنیو چارو وزارت رسمي وېب‌پاڼه پرانیستل",
                submitRequestButton = "د خدمت غوښتنلیک ثبت او کتل",
                serviceResultFieldTitle = "د خدمت پایلې او د تعقیب برخه",
                trackingCodeLabel = "د تعقیب کوډ / غوښتنلیک شمېره",
                trackingCodePlaceholder = "لکه ACMS-2026-1045",
                trackingCodeErrorText = "معتبر د تعقیب کوډ (لږ تر لږه ۴ توري) ولیکئ.",
                checkResultButton = "د خدمت پایله کتل",
                requiredFieldError = "د دې برخې ډکول اړین دي.",
                invalidPhoneError = "د ایران (09XXXXXXXXX) یا افغانستان (07XXXXXXXX) سمه شمېره ولیکئ.",
                resultIdlePlaceholder = "د غوښتنلیک له ثبت یا د تعقیب کوډ له پلټنې وروسته به د خدمت پایله دلته وښودل شي.",
                resultStatusPrefix = "د خدمت پایله:",
                resultNotFound = "په دې کوډ کومه غوښتنه ونه موندل شوه",
                resultRateLimited = "ډېرې هڅې شوې دي؛ مهرباني وکړئ لږ وروسته بیا هڅه وکړئ.",
                resultOfflineGuidance = "ستاسو معلومات سم تایید شول، خو له ژوندي سرور سره اړیکه ونه نیول شوه. له رسمي وېب‌پاڼې دوام ورکړئ:",
                resultServerPendingGuidance = "د فورم معلومات چمتو دي؛ دا مهال له سرور مستقیم ځواب ترلاسه نه شو. ستاسو لنډیز:",
                selectedServicePrefix = "غوره شوی خدمت:",
            )
            AcmsLanguage.ENGLISH -> ConsularScreenLabels(
                screenTitle = "Official Consular Services",
                requiredDocumentsHeader = "Required Documents & Embassy Prerequisites:",
                requiredInfoHeader = "Required Information & Form Fields:",
                requiredInfoSubtitle = "Enter applicant details accurately as shown on Tazkira/passport (Afghan & Iranian phone numbers supported).",
                openOfficialWebsite = "Open Official MFA / Embassy Portal",
                submitRequestButton = "Submit & Check Service Request",
                serviceResultFieldTitle = "Service Result & Status Tracking Field",
                trackingCodeLabel = "Tracking Code / Application ID",
                trackingCodePlaceholder = "e.g. ACMS-2026-1045",
                trackingCodeErrorText = "Enter a valid tracking code (at least 4 characters).",
                checkResultButton = "Check Service Result",
                requiredFieldError = "This field is required.",
                invalidPhoneError = "Enter a valid Iranian (09XXXXXXXXX) or Afghan (07XXXXXXXX) phone number.",
                resultIdlePlaceholder = "Your service result and status will appear in this field after submitting or checking a tracking code.",
                resultStatusPrefix = "Service Result:",
                resultNotFound = "No application found on the server for tracking code",
                resultRateLimited = "Too many requests. Please try again shortly.",
                resultOfflineGuidance = "All form fields passed validation, but the live embassy server could not be reached. Continue via the official portal:",
                resultServerPendingGuidance = "Form details validated; live server status is currently unavailable. Application summary:",
                selectedServicePrefix = "Selected Service:",
            )
        }
    }
}
