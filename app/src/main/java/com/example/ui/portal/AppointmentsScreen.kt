package com.example.ui.portal

import com.example.guideTarget
import com.example.localization.statusText
import com.example.localization.FormText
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import com.example.localization.AcmsAccountStringCatalog
import com.example.localization.AcmsBillingStringCatalog
import com.example.localization.AcmsPortalStringCatalog
import com.example.localization.AcmsStringCatalog
import com.example.portal.AppointmentDto
import com.example.portal.PortalBusinessRules
import com.example.ui.components.HistoricalBackgroundSlideshow
import com.example.ui.registration.RegistrationOptionChip
import com.example.ui.theme.AcmsButtonShape
import com.example.ui.theme.AcmsCardShape

@Composable
fun AppointmentsScreen(
    uiState: PortalWorkspaceUiState,
    onRefresh: () -> Unit,
    onQueryChanged: (String?, String?, String?, String?, String?) -> Unit,
    onLoadSlots: () -> Unit,
    onRecommendSlots: () -> Unit,
    onBookSlot: (String) -> Unit,
    onSelectSlotForReschedule: (String) -> Unit,
    onRescheduleAppointment: (AppointmentDto) -> Unit,
    onCancelAppointment: (AppointmentDto) -> Unit,
    onViewSlip: (String) -> Unit,
    onCloseSlip: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = remember(uiState.language) { AcmsStringCatalog.forLanguage(uiState.language) }
    val pStrings = remember(uiState.language) { AcmsPortalStringCatalog.forLanguage(uiState.language) }
    val bStrings = remember(uiState.language) { AcmsBillingStringCatalog.forLanguage(uiState.language) }
    val accStrings = remember(uiState.language) { AcmsAccountStringCatalog.forLanguage(uiState.language) }

    LaunchedEffect(Unit) {
        onRefresh()
    }

    BackHandler(onBack = onNavigateBack)

    uiState.slipHtmlPreview?.let { html ->
        val plain = remember(html) { HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT).toString() }
        AlertDialog(
            onDismissRequest = onCloseSlip,
            confirmButton = {
                TextButton(onClick = onCloseSlip, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Text(accStrings.closePreviewButton)
                }
            },
            title = { Text(pStrings.viewSlipButton) },
            text = {
                Column(modifier = Modifier.height(260.dp).verticalScroll(rememberScrollState())) {
                    Text(plain, style = MaterialTheme.typography.bodySmall)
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
                modifier = Modifier.fillMaxWidth().widthIn(max = 580.dp),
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
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("appointments_back_btn"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backToLogin, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Text(pStrings.appointmentsTitle, style = MaterialTheme.typography.titleMedium)
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).guideTarget("refresh").testTag("appointments_refresh_btn"),
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = FormText.refresh.text(), tint = MaterialTheme.colorScheme.primary)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 580.dp),
                shape = AcmsCardShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                tonalElevation = 3.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (uiState.isLoading || uiState.isSubmitting) {
                        CircularProgressIndicator(strokeWidth = 2.dp)
                    }

                    val err = uiState.errorMessage ?: when (uiState.localErrorKey) {
                        "network_unavailable" -> strings.errorNetworkUnavailable
                        "server_unavailable" -> strings.errorServerUnavailable
                        "max_active_appointments" -> pStrings.activeLimitReachedNotice
                        "four_hour_notice" -> pStrings.fourHourNoticeError
                        "invalid_appointment_query" -> bStrings.billingInvalidInputError
                        else -> null
                    }
                    if (!err.isNullOrBlank()) {
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
                            Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.fillMaxWidth().padding(12.dp))
                        }
                    }

                    Text(pStrings.utcPeriodNotice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    if (uiState.consulates.isNotEmpty()) {
                        Text(pStrings.consulateLabel, style = MaterialTheme.typography.labelLarge)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            uiState.consulates.take(3).forEach { c ->
                                RegistrationOptionChip(
                                    label = c.name.ifBlank { c.id },
                                    selected = uiState.selectedConsulateId == c.id,
                                    enabled = true,
                                    testTag = "consulate_chip_${c.id}",
                                    modifier = Modifier.weight(1f),
                                    onClick = { onQueryChanged(c.id, null, null, null, null) },
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = uiState.selectedConsulateId,
                        onValueChange = { onQueryChanged(it, null, null, null, null) },
                        label = { Text(pStrings.consulateLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().guideTarget("consulate").testTag("appt_consulate_input"),
                    )
                    OutlinedTextField(
                        value = uiState.serviceIdInput,
                        onValueChange = { onQueryChanged(null, it, null, null, null) },
                        label = { Text(pStrings.serviceIdLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().guideTarget("serviceId").testTag("appt_service_input"),
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = uiState.searchDaysInput,
                            onValueChange = { onQueryChanged(null, null, it, null, null) },
                            label = { Text(pStrings.searchDaysLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).guideTarget("days").testTag("appt_days_input"),
                        )
                        OutlinedTextField(
                            value = uiState.preferredDateInput,
                            onValueChange = { onQueryChanged(null, null, null, null, it) },
                            label = { Text(pStrings.preferredDateLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ANY" to pStrings.periodAny, "MORNING" to pStrings.periodMorning, "AFTERNOON" to pStrings.periodAfternoon).forEach { (p, label) ->
                            RegistrationOptionChip(
                                label = label,
                                selected = uiState.recommendPeriod == p,
                                enabled = true,
                                testTag = "appt_period_$p",
                                modifier = Modifier.weight(1f),
                                onClick = { onQueryChanged(null, null, null, p, null) },
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onLoadSlots,
                            shape = AcmsButtonShape,
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).guideTarget("slots").testTag("appt_load_slots_btn"),
                        ) {
                            Text(pStrings.loadSlotsButton)
                        }
                        OutlinedButton(
                            onClick = onRecommendSlots,
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("appt_recommend_btn"),
                        ) {
                            Text(pStrings.recommendSlotsButton)
                        }
                    }

                    val activeCount = PortalBusinessRules.countActiveAppointments(uiState.appointments)
                    uiState.slots.forEach { slot ->
                        Surface(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${slot.startsAt} → ${slot.endsAt}", fontWeight = FontWeight.SemiBold)
                                Text("${FormText.remaining.text()}: ${slot.remaining}", style = MaterialTheme.typography.bodySmall)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onBookSlot(slot.id) },
                                        enabled = !uiState.isSubmitting && slot.remaining > 0 && activeCount < PortalBusinessRules.MAX_ACTIVE_APPOINTMENTS,
                                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("book_slot_${slot.id}"),
                                    ) {
                                        Text(pStrings.bookSlotButton)
                                    }
                                    OutlinedButton(
                                        onClick = { onSelectSlotForReschedule(slot.id) },
                                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                                    ) {
                                        Text(if (uiState.selectedSlotIdForReschedule == slot.id) "✓" else pStrings.rescheduleButton)
                                    }
                                }
                            }
                        }
                    }

                    Text(pStrings.activeAppointmentsTitle, style = MaterialTheme.typography.titleSmall)
                    uiState.appointments.forEach { appt ->
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${appt.reference} — ${statusText(appt.status)}", fontWeight = FontWeight.Bold)
                                Text("${appt.startsAt} → ${appt.endsAt}", style = MaterialTheme.typography.bodySmall)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = { onViewSlip(appt.id) }, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)) {
                                        Text(pStrings.viewSlipButton)
                                    }
                                    if (uiState.selectedSlotIdForReschedule != null) {
                                        TextButton(onClick = { onRescheduleAppointment(appt) }, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)) {
                                            Text(pStrings.rescheduleButton)
                                        }
                                    }
                                    TextButton(onClick = { onCancelAppointment(appt) }, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)) {
                                        Text(pStrings.cancelButton, color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
