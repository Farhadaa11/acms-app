package com.example.ui.cases

import com.example.localization.statusText
import com.example.localization.FormText
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.cases.DynamicFieldType
import com.example.cases.DynamicFormField
import com.example.cases.FormSchemaParser
import com.example.localization.AcmsCasesStrings
import com.example.localization.AcmsRegistrationStrings
import com.example.ui.registration.RegistrationOptionChip
import com.example.ui.theme.AcmsButtonShape
import com.example.ui.theme.AcmsSuccess

@Composable
fun DynamicSchemaFieldsColumn(
    fields: List<DynamicFormField>,
    values: Map<String, String>,
    errors: Set<String>,
    enabled: Boolean,
    fieldInvalidError: String,
    onValueChanged: (String, String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        fields.forEach { field ->
            val (visible, required) = FormSchemaParser.isFieldVisibleAndRequired(field, values)
            if (!visible) return@forEach
            val labelText = if (required) "${field.label} *" else field.label
            val isError = errors.contains(field.key)

            when (field.type) {
                DynamicFieldType.SELECT,
                DynamicFieldType.RADIO -> {
                    Text(labelText, style = MaterialTheme.typography.labelLarge)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        field.options.forEach { opt ->
                            RegistrationOptionChip(
                                label = opt.label,
                                selected = values[field.key] == opt.value,
                                enabled = enabled,
                                testTag = "dyn_opt_${field.key}_${opt.value}",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { onValueChanged(field.key, opt.value) },
                            )
                        }
                    }
                    if (isError) {
                        Text(fieldInvalidError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }

                DynamicFieldType.CHECKBOX,
                DynamicFieldType.BOOLEAN -> {
                    val checked = values[field.key].equals("true", ignoreCase = true)
                    Surface(
                        onClick = { onValueChanged(field.key, (!checked).toString()) },
                        enabled = enabled,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("dyn_bool_${field.key}"),
                    ) {
                        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
                            Text(labelText, modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                }

                else -> {
                    val kb = when (field.type) {
                        DynamicFieldType.NUMBER -> KeyboardType.Number
                        DynamicFieldType.EMAIL -> KeyboardType.Email
                        DynamicFieldType.PHONE -> KeyboardType.Phone
                        else -> KeyboardType.Text
                    }
                    OutlinedTextField(
                        value = values[field.key].orEmpty(),
                        onValueChange = { onValueChanged(field.key, it) },
                        label = { Text(labelText) },
                        placeholder = field.placeholder?.let { { Text(it) } },
                        isError = isError,
                        supportingText = if (isError) { { Text(fieldInvalidError) } } else null,
                        enabled = enabled,
                        singleLine = field.type != DynamicFieldType.ADDRESS && field.type != DynamicFieldType.REPEATABLE,
                        keyboardOptions = KeyboardOptions(keyboardType = kb),
                        modifier = Modifier.fillMaxWidth().testTag("dyn_field_${field.key}"),
                    )
                }
            }
        }
    }
}

@Composable
fun PassportWorkflowPanel(
    uiState: CasesUiState,
    strings: AcmsCasesStrings,
    regStrings: AcmsRegistrationStrings,
    onSelectPath: (String) -> Unit,
    onFieldChanged: (String, String) -> Unit,
    onAddFamilyEntry: (String, String, String) -> Unit,
    onCreateDraft: () -> Unit,
    onSaveDraft: () -> Unit,
    onSubmitFinal: () -> Unit,
) {
    var famName by remember { mutableStateOf("") }
    var famRel by remember { mutableStateOf("SPOUSE") }
    var famDoc by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(strings.passportPathsTitle, style = MaterialTheme.typography.titleMedium)
        uiState.passportPaths.forEach { p ->
            RegistrationOptionChip(
                label = buildString {
                    append(p.label ?: p.path)
                    if (!p.pathCode.isNullOrBlank()) append(" (${p.pathCode})")
                },
                selected = uiState.selectedPassportPath == p.path,
                enabled = !uiState.isSubmitting,
                testTag = "passport_path_${p.path}",
                modifier = Modifier.fillMaxWidth(),
                onClick = { onSelectPath(p.path) },
            )
        }

        OutlinedTextField(
            value = uiState.passportFormValues["applicantNote"].orEmpty(),
            onValueChange = { onFieldChanged("applicantNote", it) },
            label = { Text(strings.notesLabel) },
            modifier = Modifier.fillMaxWidth().testTag("passport_note_input"),
        )
        OutlinedTextField(
            value = uiState.passportFormValues["destinationCity"].orEmpty(),
            onValueChange = { onFieldChanged("destinationCity", it) },
            label = { Text(regStrings.residenceCityLabel) },
            modifier = Modifier.fillMaxWidth().testTag("passport_city_input"),
        )

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(strings.passportFamilyMemberNotice, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(famName, { famName = it }, label = { Text(regStrings.fullNameLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(famRel, { famRel = it }, label = { Text(FormText.relationship.text()) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(famDoc, { famDoc = it }, label = { Text(regStrings.docNumberLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(
                    onClick = {
                        onAddFamilyEntry(famName, famRel, famDoc)
                        famName = ""
                        famDoc = ""
                    },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("passport_add_family_btn"),
                ) {
                    Text("${strings.passportAddFamilyMemberButton} (${uiState.passportFamilyMembers.size})")
                }
            }
        }

        if (uiState.passportDraftId == null) {
            Button(
                onClick = onCreateDraft,
                enabled = !uiState.isSubmitting && uiState.selectedPassportPath.isNotBlank(),
                shape = AcmsButtonShape,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("passport_create_draft_btn"),
            ) {
                Text(strings.passportCreateDraftButton)
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onSaveDraft,
                    enabled = !uiState.isSubmitting,
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("passport_save_draft_btn"),
                ) {
                    Text(strings.passportSaveDraftButton)
                }
                Button(
                    onClick = onSubmitFinal,
                    enabled = !uiState.isSubmitting,
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("passport_submit_final_btn"),
                ) {
                    Text(strings.passportSubmitFinalButton)
                }
            }
        }

        uiState.passportResult?.let { res ->
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${FormText.identifier.text()}: ${res.id} | ${res.trackingCode.orEmpty()} | ${statusText(res.status)}", fontWeight = FontWeight.SemiBold)
                    if (res.missingDocuments.isNotEmpty()) {
                        Text("${strings.missingDocsLabel} ${res.missingDocuments.joinToString(", ")}", color = MaterialTheme.colorScheme.error)
                    }
                    res.errors.forEach { (k, v) ->
                        Text("$k: ${v.joinToString()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
fun PublicToolsPanel(
    uiState: CasesUiState,
    strings: AcmsCasesStrings,
    onTrackCodeChanged: (String) -> Unit,
    onTrackSubmit: () -> Unit,
    onVerifyTokenChanged: (String) -> Unit,
    onVerifySubmit: () -> Unit,
    onComplaintChanged: (String?, String?) -> Unit,
    onComplaintSubmit: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(strings.tariffsTitle, style = MaterialTheme.typography.titleMedium)
        uiState.exchangeRate?.let { rate ->
            if (rate.available && rate.rate != null) {
                Text(strings.exchangeRateFormat.format(rate.rate), fontWeight = FontWeight.SemiBold)
                if (rate.stale) {
                    Text(strings.rateStaleBadge, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        uiState.tariffs?.items?.forEach { item ->
            Surface(shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                    Text("${item.name} (${item.code})", fontWeight = FontWeight.SemiBold)
                    if (item.priceAvailable && item.priceToman != null) {
                        Text(strings.priceTomanFormat.format(item.priceToman), style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text(strings.priceUnavailableNotice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        }

        Text(strings.publicTrackTitle, style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = uiState.publicTrackCode,
            onValueChange = onTrackCodeChanged,
            label = { Text(strings.searchTrackingLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("public_track_input"),
        )
        Button(
            onClick = onTrackSubmit,
            enabled = !uiState.isLoading,
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("public_track_button"),
        ) {
            Text(strings.publicTrackButton)
        }
        uiState.publicTrackResult?.let { tr ->
            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${statusText(tr.status)} | ${statusText(tr.paymentStatus)}", fontWeight = FontWeight.SemiBold)
                    tr.events.forEach { ev -> Text("• ${ev.message ?: ev.type.orEmpty()}", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }

        Text(strings.verifyDocTitle, style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = uiState.verifyToken,
            onValueChange = onVerifyTokenChanged,
            label = { Text(strings.verifyTokenLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("verify_doc_token_input"),
        )
        OutlinedButton(
            onClick = onVerifySubmit,
            enabled = !uiState.isLoading,
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("verify_doc_button"),
        ) {
            Text(strings.verifyDocButton)
        }
        uiState.verifyResult?.let { vr ->
            Text(
                text = if (vr.valid) "${strings.verifyValidResult} (${vr.trackingCode.orEmpty()})" else "${strings.verifyInvalidResult}: ${vr.reason.orEmpty()}",
                color = if (vr.valid) AcmsSuccess else MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Text(strings.complaintTitle, style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = uiState.complaintSubject,
            onValueChange = { onComplaintChanged(it, null) },
            label = { Text(strings.complaintSubjectLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("complaint_subject_input"),
        )
        OutlinedTextField(
            value = uiState.complaintMessage,
            onValueChange = { onComplaintChanged(null, it) },
            label = { Text(strings.complaintMessageLabel) },
            modifier = Modifier.fillMaxWidth().testTag("complaint_message_input"),
        )
        Button(
            onClick = onComplaintSubmit,
            enabled = !uiState.isSubmitting,
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("submit_complaint_button"),
        ) {
            Text(strings.submitComplaintButton)
        }
        uiState.complaintResult?.let { cr ->
            Text(strings.complaintSuccessFormat.format(cr.trackingCode), color = AcmsSuccess, fontWeight = FontWeight.SemiBold)
        }
    }
}
