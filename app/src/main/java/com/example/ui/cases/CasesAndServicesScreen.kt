package com.example.ui.cases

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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import com.example.cases.MyApplicationItemDto
import com.example.localization.AcmsAccountStringCatalog
import com.example.localization.AcmsCasesStringCatalog
import com.example.localization.AcmsCasesStrings
import com.example.localization.AcmsRegistrationStringCatalog
import com.example.localization.AcmsStringCatalog
import com.example.ui.components.HistoricalBackgroundSlideshow
import com.example.ui.registration.RegistrationOptionChip
import com.example.ui.theme.AcmsButtonShape
import com.example.ui.theme.AcmsCardShape
import com.example.ui.theme.AcmsSuccess

@Composable
fun CasesAndServicesScreen(
    uiState: CasesUiState,
    onSelectTab: (CasesTab) -> Unit,
    onReloadServices: () -> Unit,
    onSelectService: (com.example.cases.ServiceCatalogItemDto) -> Unit,
    onFormFieldChanged: (String, String) -> Unit,
    onNotesChanged: (String) -> Unit,
    onRefreshSubmissionKey: () -> Unit,
    onSubmitCaseRequest: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onToggleSortOld: () -> Unit,
    onLoadMyApplications: (Int) -> Unit,
    onOpenCaseProgress: (MyApplicationItemDto) -> Unit,
    onOpenCaseDocuments: (MyApplicationItemDto) -> Unit,
    onUploadCaseDocument: (ByteArray, String, String?) -> Unit,
    onPreviewCaseDocument: (String) -> Unit,
    onOpenRequestFormHtml: (String, String?) -> Unit,
    onCloseOverlays: () -> Unit,
    onSelectPassportPath: (String) -> Unit,
    onPassportFieldChanged: (String, String) -> Unit,
    onAddPassportFamilyEntry: (String, String, String) -> Unit,
    onCreatePassportDraft: () -> Unit,
    onSavePassportDraft: () -> Unit,
    onSubmitPassportFinal: () -> Unit,
    onPublicTrackCodeChanged: (String) -> Unit,
    onPublicTrackSubmit: () -> Unit,
    onVerifyTokenChanged: (String) -> Unit,
    onVerifySubmit: () -> Unit,
    onComplaintChanged: (String?, String?) -> Unit,
    onComplaintSubmit: () -> Unit,
    onOpenOfficialForm: ((MyApplicationItemDto) -> Unit)? = null,
    onOpenBilling: ((MyApplicationItemDto) -> Unit)? = null,
    onOpenAppointments: ((MyApplicationItemDto) -> Unit)? = null,
    onOpenBiometrics: ((MyApplicationItemDto) -> Unit)? = null,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = remember(uiState.language) { AcmsStringCatalog.forLanguage(uiState.language) }
    val cStrings = remember(uiState.language) { AcmsCasesStringCatalog.forLanguage(uiState.language) }
    val accStrings = remember(uiState.language) { AcmsAccountStringCatalog.forLanguage(uiState.language) }
    val regStrings = remember(uiState.language) { AcmsRegistrationStringCatalog.forLanguage(uiState.language) }
    val context = LocalContext.current
    var pendingDocCategory by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (uiState.services.isEmpty()) onReloadServices()
    }

    BackHandler(onBack = onNavigateBack)

    val caseDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            if (bytes != null) {
                onUploadCaseDocument(bytes, "case_doc", pendingDocCategory)
            }
        }
    }

    uiState.previewPayload?.let { payload ->
        AlertDialog(
            onDismissRequest = onCloseOverlays,
            confirmButton = {
                TextButton(onClick = onCloseOverlays, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Text(accStrings.closePreviewButton)
                }
            },
            title = { Text(payload.mimeType) },
            text = {
                if (payload.mimeType.startsWith("image/")) {
                    val bmp = remember(payload.bytes) { BitmapFactory.decodeByteArray(payload.bytes, 0, payload.bytes.size) }
                    if (bmp != null) {
                        Image(bitmap = bmp.asImageBitmap(), contentDescription = cStrings.previewDocButton, modifier = Modifier.fillMaxWidth().height(240.dp))
                    } else {
                        Text(regStrings.photoErrDecode)
                    }
                } else {
                    Text(accStrings.pdfDownloadNotice.format(payload.bytes.size))
                }
            },
        )
    }

    uiState.formHtmlPreview?.let { html ->
        val plain = remember(html) { HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT).toString() }
        AlertDialog(
            onDismissRequest = onCloseOverlays,
            confirmButton = {
                TextButton(onClick = onCloseOverlays, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Text(accStrings.closePreviewButton)
                }
            },
            title = { Text(cStrings.printCaseFormButton) },
            text = {
                Column(modifier = Modifier.height(280.dp).verticalScroll(rememberScrollState())) {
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
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("cases_back_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backToLogin, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Text(cStrings.screenTitle, style = MaterialTheme.typography.titleMedium)
                }
                IconButton(
                    onClick = onReloadServices,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).guideTarget("refresh").testTag("cases_refresh_button"),
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = cStrings.reloadServices, tint = MaterialTheme.colorScheme.primary)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            val tabs = if (uiState.isAuthenticated) {
                listOf(
                    CasesTab.CATALOG to cStrings.tabCatalog,
                    CasesTab.MY_CASES to cStrings.tabMyCases,
                    CasesTab.PASSPORT to cStrings.tabPassport,
                    CasesTab.PUBLIC_TOOLS to cStrings.tabPublicTools,
                )
            } else {
                listOf(
                    CasesTab.CATALOG to cStrings.tabCatalog,
                    CasesTab.PUBLIC_TOOLS to cStrings.tabPublicTools,
                )
            }
            Row(modifier = Modifier.fillMaxWidth().widthIn(max = 580.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tabs.forEach { (tab, label) ->
                    RegistrationOptionChip(
                        label = label,
                        selected = uiState.selectedTab == tab,
                        enabled = true,
                        testTag = "cases_tab_${tab.name.lowercase()}",
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectTab(tab) },
                    )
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
                    if (uiState.isLoading) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(strokeWidth = 2.dp)
                            Text(cStrings.loadingServices)
                        }
                    }

                    val err = uiState.errorMessage ?: when (uiState.localErrorKey) {
                        "network_unavailable" -> strings.errorNetworkUnavailable
                        "server_unavailable" -> strings.errorServerUnavailable
                        "invalid_upload_file" -> accStrings.invalidUploadFileError
                        else -> null
                    }
                    if (!err.isNullOrBlank()) {
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
                            Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.fillMaxWidth().padding(12.dp))
                        }
                    }

                    when (uiState.selectedTab) {
                        CasesTab.CATALOG -> CatalogTabContent(
                            uiState = uiState,
                            cStrings = cStrings,
                            regStrings = regStrings,
                            onSelectService = onSelectService,
                            onFormFieldChanged = onFormFieldChanged,
                            onNotesChanged = onNotesChanged,
                            onRefreshSubmissionKey = onRefreshSubmissionKey,
                            onSubmitCaseRequest = onSubmitCaseRequest,
                        )

                        CasesTab.MY_CASES -> MyCasesTabContent(
                            uiState = uiState,
                            cStrings = cStrings,
                            onSearchQueryChanged = onSearchQueryChanged,
                            onToggleSortOld = onToggleSortOld,
                            onLoadPage = onLoadMyApplications,
                            onOpenProgress = onOpenCaseProgress,
                            onOpenDocuments = onOpenCaseDocuments,
                            onUploadCategoryDoc = { cat ->
                                pendingDocCategory = cat
                                caseDocPicker.launch(arrayOf("image/jpeg", "image/png", "application/pdf"))
                            },
                            onPreviewDoc = onPreviewCaseDocument,
                            onOpenRequestFormHtml = onOpenRequestFormHtml,
                            onOpenOfficialForm = onOpenOfficialForm,
                            onOpenBilling = onOpenBilling,
                            onOpenAppointments = onOpenAppointments,
                            onOpenBiometrics = onOpenBiometrics,
                        )

                        CasesTab.PASSPORT -> PassportWorkflowPanel(
                            uiState = uiState,
                            strings = cStrings,
                            regStrings = regStrings,
                            onSelectPath = onSelectPassportPath,
                            onFieldChanged = onPassportFieldChanged,
                            onAddFamilyEntry = onAddPassportFamilyEntry,
                            onCreateDraft = onCreatePassportDraft,
                            onSaveDraft = onSavePassportDraft,
                            onSubmitFinal = onSubmitPassportFinal,
                        )

                        CasesTab.PUBLIC_TOOLS -> PublicToolsPanel(
                            uiState = uiState,
                            strings = cStrings,
                            onTrackCodeChanged = onPublicTrackCodeChanged,
                            onTrackSubmit = onPublicTrackSubmit,
                            onVerifyTokenChanged = onVerifyTokenChanged,
                            onVerifySubmit = onVerifySubmit,
                            onComplaintChanged = onComplaintChanged,
                            onComplaintSubmit = onComplaintSubmit,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogTabContent(
    uiState: CasesUiState,
    cStrings: AcmsCasesStrings,
    regStrings: com.example.localization.AcmsRegistrationStrings,
    onSelectService: (com.example.cases.ServiceCatalogItemDto) -> Unit,
    onFormFieldChanged: (String, String) -> Unit,
    onNotesChanged: (String) -> Unit,
    onRefreshSubmissionKey: () -> Unit,
    onSubmitCaseRequest: () -> Unit,
) {
    Text(cStrings.selectServicePrompt, style = MaterialTheme.typography.titleSmall)
    uiState.services.forEach { svc ->
        val selected = uiState.selectedService?.id == svc.id
        Surface(
            onClick = { onSelectService(svc) },
            shape = RoundedCornerShape(12.dp),
            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("service_item_${svc.code}"),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(svc.displayName, fontWeight = FontWeight.SemiBold)
                if (svc.priceAvailable && svc.priceToman != null) {
                    Text(cStrings.priceTomanFormat.format(svc.priceToman), style = MaterialTheme.typography.bodySmall)
                } else {
                    Text(cStrings.priceUnavailableNotice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                }
            }
        }
    }

    if (uiState.selectedService != null && uiState.isAuthenticated) {
        DynamicSchemaFieldsColumn(
            fields = uiState.parsedFields,
            values = uiState.formValues,
            errors = uiState.formErrors,
            enabled = !uiState.isSubmitting,
            fieldInvalidError = regStrings.fieldInvalidError,
            onValueChanged = onFormFieldChanged,
        )
        OutlinedTextField(
            value = uiState.requestNotes,
            onValueChange = onNotesChanged,
            label = { Text(cStrings.notesLabel) },
            modifier = Modifier.fillMaxWidth().guideTarget("form").testTag("case_notes_input"),
        )
        if (uiState.idempotencyConflict) {
            Text(cStrings.idempotencyConflictError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(
                onClick = onRefreshSubmissionKey,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("refresh_idempotency_key_btn"),
            ) {
                Text(cStrings.idempotencyRefreshKeyButton)
            }
        }
        Button(
            onClick = onSubmitCaseRequest,
            enabled = !uiState.isSubmitting,
            shape = AcmsButtonShape,
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).guideTarget("submit").testTag("submit_dynamic_case_btn"),
        ) {
            Text(cStrings.submitCaseButton)
        }
    }

    uiState.lastCreatedCase?.let { created ->
        Surface(shape = RoundedCornerShape(12.dp), color = AcmsSuccess.copy(alpha = 0.14f)) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(cStrings.createdCaseBannerFormat.format(created.trackingCode), color = AcmsSuccess, fontWeight = FontWeight.Bold)
                Text(cStrings.estimateFeeNotice, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun MyCasesTabContent(
    uiState: CasesUiState,
    cStrings: AcmsCasesStrings,
    onSearchQueryChanged: (String) -> Unit,
    onToggleSortOld: () -> Unit,
    onLoadPage: (Int) -> Unit,
    onOpenProgress: (MyApplicationItemDto) -> Unit,
    onOpenDocuments: (MyApplicationItemDto) -> Unit,
    onUploadCategoryDoc: (String) -> Unit,
    onPreviewDoc: (String) -> Unit,
    onOpenRequestFormHtml: (String, String?) -> Unit,
    onOpenOfficialForm: ((MyApplicationItemDto) -> Unit)?,
    onOpenBilling: ((MyApplicationItemDto) -> Unit)?,
    onOpenAppointments: ((MyApplicationItemDto) -> Unit)?,
    onOpenBiometrics: ((MyApplicationItemDto) -> Unit)?,
) {
    OutlinedTextField(
        value = uiState.searchQuery,
        onValueChange = onSearchQueryChanged,
        label = { Text(cStrings.searchTrackingLabel) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().guideTarget("search").testTag("my_cases_search_input"),
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { onLoadPage(1) },
            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("my_cases_refresh_btn"),
        ) {
            Text(cStrings.refreshCasesButton)
        }
        OutlinedButton(
            onClick = onToggleSortOld,
            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("my_cases_sort_old_btn"),
        ) {
            Text(cStrings.sortOldToggle)
        }
    }

    uiState.applications.forEach { app ->
        Surface(
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth().testTag("my_case_card_${app.id}"),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${app.trackingCode} — ${app.serviceName ?: app.serviceCode.orEmpty()}", fontWeight = FontWeight.Bold)
                Text("${statusText(app.status)} | ${statusText(app.paymentStatus)}", style = MaterialTheme.typography.bodySmall)
                nextActionLabel(app.nextAction, cStrings)?.let { hint ->
                    Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { onOpenProgress(app) }, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)) {
                        Text(cStrings.openProgressButton)
                    }
                    OutlinedButton(onClick = { onOpenDocuments(app) }, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)) {
                        Text(cStrings.openDocumentsButton)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { onOpenRequestFormHtml(app.id, null) }, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)) {
                        Text(cStrings.printCaseFormButton)
                    }
                    TextButton(onClick = { onOpenRequestFormHtml(app.id, "invoice") }, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)) {
                        Text(cStrings.printInvoiceFormButton)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (onOpenOfficialForm != null) {
                        OutlinedButton(onClick = { onOpenOfficialForm(app) }, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)) {
                            Text(cStrings.openOfficialFormButton)
                        }
                    }
                    if (onOpenBilling != null && !app.nextAction.equals("WAIT_FINANCE", true)) {
                        OutlinedButton(onClick = { onOpenBilling(app) }, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)) {
                            Text(cStrings.openBillingButton)
                        }
                    }
                }
                if (onOpenAppointments != null || onOpenBiometrics != null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (onOpenAppointments != null) {
                            TextButton(onClick = { onOpenAppointments(app) }, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)) {
                                Text(cStrings.openAppointmentsButton)
                            }
                        }
                        if (onOpenBiometrics != null) {
                            TextButton(onClick = { onOpenBiometrics(app) }, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)) {
                                Text(cStrings.openBiometricsButton)
                            }
                        }
                    }
                }
            }
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { onLoadPage(uiState.currentPage - 1) }, enabled = uiState.currentPage > 1, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
            Text(cStrings.prevPageButton)
        }
        Text(cStrings.pageFormat.format(uiState.currentPage, uiState.totalPages, uiState.totalApplications), style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { onLoadPage(uiState.currentPage + 1) }, enabled = uiState.currentPage < uiState.totalPages, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
            Text(cStrings.nextPageButton)
        }
    }

    uiState.caseProgress?.let { prog ->
        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(cStrings.progressPercentFormat.format(prog.percent, prog.currentKey.orEmpty()), fontWeight = FontWeight.Bold)
                LinearProgressIndicator(progress = { prog.percent / 100f }, modifier = Modifier.fillMaxWidth())
                if (prog.missingDocs.isNotEmpty()) {
                    Text("${cStrings.missingDocsLabel} ${prog.missingDocs.joinToString(", ")}", color = MaterialTheme.colorScheme.error)
                }
                prog.events.forEach { ev ->
                    Text("• ${ev.message ?: ev.note ?: ev.type.orEmpty()}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    uiState.caseDocuments?.let { docsRes ->
        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(cStrings.checklistTitle, fontWeight = FontWeight.Bold)
                Text(cStrings.uploadCapNotice, style = MaterialTheme.typography.bodySmall)
                docsRes.checklist.forEach { item ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${item.label ?: item.category} (${statusText(item.status)})", style = MaterialTheme.typography.bodyMedium)
                            item.reviewNote?.takeIf { it.isNotBlank() }?.let { note ->
                                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                        OutlinedButton(onClick = { onUploadCategoryDoc(item.category) }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                            Text(cStrings.uploadDocForCategoryButton)
                        }
                    }
                }
                Text(cStrings.uploadedDocsTitle, fontWeight = FontWeight.Bold)
                docsRes.docs.groupBy { it.category }.values.mapNotNull { versions ->
                    versions.maxByOrNull { it.version }
                }.forEach { latest ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${latest.category} v${latest.version} — ${statusText(latest.status)}", fontWeight = FontWeight.SemiBold)
                            latest.reviewNote?.takeIf { it.isNotBlank() }?.let { note ->
                                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                        Row {
                            TextButton(onClick = { onPreviewDoc(latest.id) }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                                Text(cStrings.previewDocButton)
                            }
                            if (latest.status == "REJECTED" || latest.status == "NEEDS_CORRECTION") {
                                TextButton(onClick = { onUploadCategoryDoc(latest.category) }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                                    Text(cStrings.reuploadDocButton, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun nextActionLabel(action: String?, strings: AcmsCasesStrings): String? = when (action?.uppercase()) {
    "FIX_DOCUMENTS" -> strings.nextActionFixDocuments
    "CONTINUE_PAYMENT", "REISSUE_INVOICE" -> strings.nextActionContinuePayment
    "WAIT_FINANCE", "WAIT_REVIEW" -> strings.nextActionWaitFinanceOrReview
    "PICKUP" -> strings.nextActionPickup
    "DONE", "NONE" -> strings.nextActionDone
    else -> null
}
