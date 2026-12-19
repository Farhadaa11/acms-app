package com.example.ui.billing

import com.example.guideTarget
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
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import com.example.billing.OfficialFormConstraints
import com.example.localization.AcmsAccountStringCatalog
import com.example.localization.AcmsBillingStringCatalog
import com.example.localization.AcmsStringCatalog
import com.example.ui.components.HistoricalBackgroundSlideshow
import com.example.ui.registration.RegistrationOptionChip
import com.example.ui.theme.AcmsButtonShape
import com.example.ui.theme.AcmsCardShape
import com.example.ui.theme.AcmsSuccess

@Composable
fun OfficialFormScreen(
    uiState: OfficialFormUiState,
    onRefreshStatus: () -> Unit,
    onSelectLang: (String) -> Unit,
    onPhotoDocIdChanged: (String) -> Unit,
    onCropChanged: (Boolean?, String?, String?, String?, String?) -> Unit,
    onConfirmPhoto: () -> Unit,
    onAddTableRow: (String, List<String>) -> Unit,
    onUpdateTableCell: (String, Int, String, String) -> Unit,
    onSaveTableRows: () -> Unit,
    onSignatureStrokesChanged: (List<List<Pair<Float, Float>>>, Float, Float) -> Unit,
    onClearCanvas: () -> Unit,
    onRequestSignConfirm: () -> Unit,
    onDismissSignConfirm: () -> Unit,
    onConfirmSignSubmit: () -> Unit,
    onUnsign: () -> Unit,
    onPreviewHtml: () -> Unit,
    onGeneratePdf: () -> Unit,
    onDownloadPdf: () -> Unit,
    onCloseOverlays: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = remember(uiState.language) { AcmsStringCatalog.forLanguage(uiState.language) }
    val bStrings = remember(uiState.language) { AcmsBillingStringCatalog.forLanguage(uiState.language) }
    val accStrings = remember(uiState.language) { AcmsAccountStringCatalog.forLanguage(uiState.language) }

    BackHandler(onBack = onNavigateBack)

    if (uiState.showSignConfirmDialog) {
        AlertDialog(
            onDismissRequest = onDismissSignConfirm,
            title = { Text(bStrings.officialSignConfirmTitle) },
            text = { Text(bStrings.officialSignConfirmBody) },
            confirmButton = {
                Button(
                    onClick = onConfirmSignSubmit,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("official_confirm_sign_dialog_btn"),
                ) {
                    Text(bStrings.officialSubmitSignButton)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissSignConfirm, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Text(accStrings.closePreviewButton)
                }
            },
        )
    }

    uiState.htmlPreview?.let { html ->
        val plain = remember(html) { HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT).toString() }
        AlertDialog(
            onDismissRequest = onCloseOverlays,
            confirmButton = {
                TextButton(onClick = onCloseOverlays, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Text(accStrings.closePreviewButton)
                }
            },
            title = { Text("${bStrings.officialPreviewHtmlButton} (${uiState.selectedLang})") },
            text = {
                Column(modifier = Modifier.height(280.dp).verticalScroll(rememberScrollState())) {
                    Text(plain, style = MaterialTheme.typography.bodySmall)
                }
            },
        )
    }

    uiState.downloadedPdf?.let { payload ->
        AlertDialog(
            onDismissRequest = onCloseOverlays,
            confirmButton = {
                TextButton(onClick = onCloseOverlays, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Text(accStrings.closePreviewButton)
                }
            },
            title = { Text(payload.mimeType) },
            text = { Text(accStrings.pdfDownloadNotice.format(payload.bytes.size)) },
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
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("official_back_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backToLogin, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Column {
                        Text(bStrings.officialScreenTitle, style = MaterialTheme.typography.titleMedium)
                        if (uiState.trackingCode.isNotBlank()) {
                            Text(uiState.trackingCode, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                IconButton(
                    onClick = onRefreshStatus,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).guideTarget("refresh").testTag("official_refresh_button"),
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
                        "invalid_input" -> bStrings.billingInvalidInputError
                        else -> null
                    }
                    if (!err.isNullOrBlank()) {
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
                            Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.fillMaxWidth().padding(12.dp))
                        }
                    }

                    val st = uiState.status
                    if (st != null && !st.supported) {
                        Text(bStrings.officialUnsupportedNotice, style = MaterialTheme.typography.bodyMedium)
                    } else if (st != null) {
                        Text(
                            bStrings.officialStatusLabel.format(st.photo ?: "-", st.signature ?: "-"),
                            fontWeight = FontWeight.Bold,
                        )
                        if (st.blocked.isNotEmpty()) {
                            Text("${FormText.blocked.text()}: ${st.blocked.joinToString(", ")}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        if (st.signature.equals("STALE", ignoreCase = true)) {
                            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
                                Text(bStrings.officialStaleWarning, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.fillMaxWidth().padding(10.dp))
                            }
                        }

                        if (st.langs.isNotEmpty()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                st.langs.forEach { lang ->
                                    RegistrationOptionChip(
                                        label = lang.uppercase(),
                                        selected = uiState.selectedLang == lang,
                                        enabled = true,
                                        testTag = "official_lang_$lang",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onSelectLang(lang) },
                                    )
                                }
                            }
                        }

                        if (st.photo.equals("REQUIRED", ignoreCase = true) || st.photo != null) {
                            Text(bStrings.officialPhotoTitle, style = MaterialTheme.typography.titleSmall)
                            OutlinedTextField(
                                value = uiState.photoDocumentIdInput,
                                onValueChange = onPhotoDocIdChanged,
                                label = { Text(bStrings.officialPhotoIdLabel) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("official_photo_doc_id"),
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                                Checkbox(checked = uiState.cropEnabled, onCheckedChange = { onCropChanged(it, null, null, null, null) })
                                Text(bStrings.officialCropOptionalLabel, style = MaterialTheme.typography.bodySmall)
                            }
                            if (uiState.cropEnabled) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(value = uiState.cropX, onValueChange = { onCropChanged(null, it, null, null, null) }, label = { Text(FormText.x.text()) }, modifier = Modifier.weight(1f))
                                    OutlinedTextField(value = uiState.cropY, onValueChange = { onCropChanged(null, null, it, null, null) }, label = { Text(FormText.y.text()) }, modifier = Modifier.weight(1f))
                                    OutlinedTextField(value = uiState.cropW, onValueChange = { onCropChanged(null, null, null, it, null) }, label = { Text(FormText.w.text()) }, modifier = Modifier.weight(1f))
                                    OutlinedTextField(value = uiState.cropH, onValueChange = { onCropChanged(null, null, null, null, it) }, label = { Text(FormText.h.text()) }, modifier = Modifier.weight(1f))
                                }
                            }
                            OutlinedButton(
                                onClick = onConfirmPhoto,
                                enabled = !uiState.isSubmitting && uiState.photoDocumentIdInput.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).guideTarget("photo").testTag("official_confirm_photo_btn"),
                            ) {
                                Text(bStrings.officialConfirmPhotoButton)
                            }
                        }

                        if (st.tables.isNotEmpty()) {
                            Text(bStrings.officialTablesTitle, style = MaterialTheme.typography.titleSmall)
                            st.tables.forEach { table ->
                                val colKeys = table.cols.map { it.key }.ifEmpty { listOf("name") }
                                val rows = uiState.editableTables[table.key].orEmpty()
                                Text(table.label ?: table.key, fontWeight = FontWeight.SemiBold)
                                rows.forEachIndexed { rowIndex, row ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        colKeys.forEach { cKey ->
                                            val colLabel = table.cols.firstOrNull { it.key == cKey }?.label ?: cKey
                                            OutlinedTextField(
                                                value = row[cKey].orEmpty(),
                                                onValueChange = { onUpdateTableCell(table.key, rowIndex, cKey, it) },
                                                label = { Text("#${rowIndex + 1} $colLabel") },
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                }
                                TextButton(
                                    onClick = { onAddTableRow(table.key, colKeys) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text(bStrings.officialAddRowButton)
                                }
                            }
                            OutlinedButton(
                                onClick = onSaveTableRows,
                                enabled = !uiState.isSubmitting,
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("official_save_tables_btn"),
                            ) {
                                Text(bStrings.officialSaveTablesButton)
                            }
                        }

                        Text(bStrings.officialSignatureTitle, style = MaterialTheme.typography.titleSmall)
                        Text(bStrings.officialSignatureGuide, style = MaterialTheme.typography.bodySmall)
                        SignatureCanvas(
                            strokes = uiState.rawStrokes,
                            enabled = !uiState.isSubmitting,
                            onStrokesChanged = onSignatureStrokesChanged,
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onClearCanvas,
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("official_clear_canvas_btn"),
                            ) {
                                Text(bStrings.officialClearCanvasButton)
                            }
                            Button(
                                onClick = onRequestSignConfirm,
                                enabled = !uiState.isSubmitting && uiState.rawStrokes.isNotEmpty(),
                                shape = AcmsButtonShape,
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("official_submit_sign_btn"),
                            ) {
                                Text(bStrings.officialSubmitSignButton)
                            }
                        }
                        if (st.signature.equals("VALID", true) || st.signature.equals("STALE", true)) {
                            TextButton(
                                onClick = onUnsign,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("official_unsign_btn"),
                            ) {
                                Text(bStrings.officialUnsignButton, color = MaterialTheme.colorScheme.error)
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onPreviewHtml,
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("official_preview_html_btn"),
                            ) {
                                Text(bStrings.officialPreviewHtmlButton)
                            }
                            Button(
                                onClick = onGeneratePdf,
                                enabled = !uiState.isSubmitting && OfficialFormConstraints.canGeneratePdf(st),
                                shape = AcmsButtonShape,
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).guideTarget("submit").testTag("official_generate_pdf_btn"),
                            ) {
                                Text(bStrings.officialGeneratePdfButton)
                            }
                        }

                        uiState.generatedBytes?.let { bytes ->
                            Text(bStrings.officialPdfReadyFormat.format(bytes.toString()), color = AcmsSuccess, fontWeight = FontWeight.Bold)
                        }
                        if (!uiState.generatedDocId.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = onDownloadPdf,
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("official_download_pdf_btn"),
                            ) {
                                Text(bStrings.officialDownloadPdfButton)
                            }
                        }
                    }
                }
            }
        }
    }
}
