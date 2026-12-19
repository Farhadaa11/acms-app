package com.example.ui.billing

import com.example.guideTarget
import com.example.localization.statusText
import com.example.localization.FormText
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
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
import androidx.compose.ui.unit.dp
import com.example.billing.OfficialFormConstraints
import com.example.localization.AcmsAccountStringCatalog
import com.example.localization.AcmsBillingStringCatalog
import com.example.localization.AcmsStringCatalog
import com.example.ui.components.HistoricalBackgroundSlideshow
import com.example.ui.theme.AcmsButtonShape
import com.example.ui.theme.AcmsCardShape
import com.example.ui.theme.AcmsSuccess

@Composable
fun BillingScreen(
    uiState: BillingUiState,
    onRefreshAll: () -> Unit,
    onCopiesChanged: (String) -> Unit,
    onIssueInvoice: () -> Unit,
    onManualFormChanged: (String?, String?, String?, String?) -> Unit,
    onReceiptFileSelected: (ByteArray, String) -> Unit,
    onSubmitManualPayment: () -> Unit,
    onStartGatewayPayment: () -> Unit,
    onConsumeExternalUrl: () -> Unit,
    onCheckLatestPayment: () -> Unit,
    onLoadReceipt: () -> Unit,
    onCloseReceiptPreview: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = remember(uiState.language) { AcmsStringCatalog.forLanguage(uiState.language) }
    val bStrings = remember(uiState.language) { AcmsBillingStringCatalog.forLanguage(uiState.language) }
    val accStrings = remember(uiState.language) { AcmsAccountStringCatalog.forLanguage(uiState.language) }
    val context = LocalContext.current

    BackHandler(onBack = onNavigateBack)

    LaunchedEffect(uiState.pendingExternalUrl) {
        val url = uiState.pendingExternalUrl
        if (OfficialFormConstraints.isSafeHttpsRedirectUrl(url)) {
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
            onConsumeExternalUrl()
        }
    }

    val receiptPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            if (bytes != null) {
                onReceiptFileSelected(bytes, "receipt_upload")
            }
        }
    }

    uiState.downloadedReceiptDoc?.let { payload ->
        AlertDialog(
            onDismissRequest = onCloseReceiptPreview,
            confirmButton = {
                TextButton(onClick = onCloseReceiptPreview, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Text(accStrings.closePreviewButton)
                }
            },
            title = { Text(payload.mimeType) },
            text = {
                if (payload.mimeType.startsWith("image/")) {
                    val bmp = remember(payload.bytes) { BitmapFactory.decodeByteArray(payload.bytes, 0, payload.bytes.size) }
                    if (bmp != null) {
                        Image(bitmap = bmp.asImageBitmap(), contentDescription = bStrings.billingLoadReceiptButton, modifier = Modifier.fillMaxWidth().height(240.dp))
                    } else {
                        Text(accStrings.pdfDownloadNotice.format(payload.bytes.size))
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
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("billing_back_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backToLogin, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Column {
                        Text(bStrings.billingScreenTitle, style = MaterialTheme.typography.titleMedium)
                        Text(uiState.trackingCode, style = MaterialTheme.typography.bodySmall)
                    }
                }
                IconButton(
                    onClick = onRefreshAll,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).guideTarget("refresh").testTag("billing_refresh_button"),
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = bStrings.billingRefreshInvoicesButton, tint = MaterialTheme.colorScheme.primary)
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
                        "invalid_upload_file" -> accStrings.invalidUploadFileError
                        "invalid_input" -> bStrings.billingInvalidInputError
                        else -> null
                    }
                    if (!err.isNullOrBlank()) {
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
                            Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.fillMaxWidth().padding(12.dp))
                        }
                    }

                    val mode = uiState.capabilities?.mode?.uppercase() ?: "OFF"
                    if (mode == "DEMO") {
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
                            Text(bStrings.billingDemoWarning, color = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.fillMaxWidth().padding(10.dp))
                        }
                    } else if (mode == "OFF") {
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Text(bStrings.billingPayDisabledNotice, modifier = Modifier.fillMaxWidth().padding(10.dp))
                        }
                    }

                    OutlinedTextField(
                        value = uiState.copiesInput,
                        onValueChange = onCopiesChanged,
                        label = { Text(bStrings.billingCopiesLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().guideTarget("form").testTag("billing_copies_input"),
                    )
                    Button(
                        onClick = onIssueInvoice,
                        enabled = !uiState.isSubmitting,
                        shape = AcmsButtonShape,
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).guideTarget("payments").testTag("billing_issue_invoice_btn"),
                    ) {
                        Text(bStrings.billingIssueInvoiceButton)
                    }

                    uiState.invoices.forEach { inv ->
                        Surface(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${inv.number} — ${statusText(inv.status)}", fontWeight = FontWeight.Bold)
                                inv.convertedRial?.let { rial ->
                                    Text("$rial ${inv.currency}", style = MaterialTheme.typography.bodySmall)
                                }
                                inv.priceToman?.let { toman ->
                                    Text("$toman IRT", style = MaterialTheme.typography.bodySmall)
                                }
                                inv.validUntil?.let { valid ->
                                    Text("${FormText.validUntil.text()}: $valid", style = MaterialTheme.typography.bodySmall)
                                }
                                inv.lineItems.forEach { li ->
                                    Text("• ${li.label ?: li.title.orEmpty()}: ${li.amountRial ?: li.amountToman ?: 0}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    val latestPay = uiState.latestPayment
                    if (latestPay != null) {
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${FormText.payment.text()}: ${latestPay.reference.orEmpty()} — ${statusText(latestPay.status)}", fontWeight = FontWeight.Bold)
                                if (latestPay.status.equals("PENDING_APPROVAL", ignoreCase = true)) {
                                    Text(bStrings.billingPendingApprovalBanner, style = MaterialTheme.typography.bodySmall)
                                } else if (latestPay.status.equals("VERIFIED", ignoreCase = true)) {
                                    Text(bStrings.billingVerifiedNote, style = MaterialTheme.typography.bodySmall, color = AcmsSuccess)
                                }
                            }
                        }
                    }

                    if (uiState.awaitingGatewayReturnVerification) {
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
                            Text(bStrings.billingBrowserReturnNotice, modifier = Modifier.fillMaxWidth().padding(10.dp))
                        }
                    }

                    val isPendingApproval = latestPay?.status.equals("PENDING_APPROVAL", ignoreCase = true)
                    val allowManual = (mode == "MANUAL" || mode == "BOTH" || mode == "DEMO") &&
                        (uiState.manualAccount?.enabled != false) && !isPendingApproval
                    val allowGateway = (mode == "GATEWAY" || mode == "BOTH") &&
                        (uiState.capabilities?.gatewayAvailable == true) && !isPendingApproval

                    if (allowManual) {
                        Text(bStrings.billingManualSectionTitle, style = MaterialTheme.typography.titleSmall)
                        val bank = uiState.manualAccount ?: uiState.capabilities?.bank?.let {
                            com.example.billing.ManualPayAccountResponse(true, it.bankName, it.accountNumber, it.iban)
                        }
                        if (bank != null) {
                            Text(
                                bStrings.billingBankDetailsLabel.format(
                                    bank.bankName ?: "-",
                                    bank.accountNumber ?: "-",
                                    bank.iban ?: "-",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        OutlinedTextField(
                            value = uiState.receiptRef,
                            onValueChange = { onManualFormChanged(it, null, null, null) },
                            label = { Text(bStrings.billingReceiptRefLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("billing_receipt_ref_input"),
                        )
                        OutlinedTextField(
                            value = uiState.paidAtIso,
                            onValueChange = { onManualFormChanged(null, it, null, null) },
                            label = { Text(bStrings.billingPaidAtLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("billing_paid_at_input"),
                        )
                        OutlinedTextField(
                            value = uiState.bankName,
                            onValueChange = { onManualFormChanged(null, null, it, null) },
                            label = { Text(bStrings.billingBankNameLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("billing_bank_name_input"),
                        )
                        OutlinedTextField(
                            value = uiState.note,
                            onValueChange = { onManualFormChanged(null, null, null, it) },
                            label = { Text(bStrings.billingNoteLabel) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedButton(
                            onClick = { receiptPicker.launch(arrayOf("image/jpeg", "image/png", "application/pdf")) },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("billing_pick_receipt_btn"),
                        ) {
                            Text(
                                if (uiState.selectedReceiptBytes != null) {
                                    "${bStrings.billingPickReceiptButton} ✓"
                                } else {
                                    bStrings.billingPickReceiptButton
                                },
                            )
                        }
                        Button(
                            onClick = onSubmitManualPayment,
                            enabled = !uiState.isSubmitting && uiState.selectedReceiptBytes != null,
                            shape = AcmsButtonShape,
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).guideTarget("submit").testTag("billing_submit_manual_btn"),
                        ) {
                            Text(bStrings.billingSubmitManualButton)
                        }
                    }

                    if (allowGateway) {
                        Text(bStrings.billingGatewaySectionTitle, style = MaterialTheme.typography.titleSmall)
                        Button(
                            onClick = onStartGatewayPayment,
                            enabled = !uiState.isSubmitting,
                            shape = AcmsButtonShape,
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("billing_start_gateway_btn"),
                        ) {
                            Text(bStrings.billingStartGatewayButton)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onCheckLatestPayment,
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("billing_check_status_btn"),
                        ) {
                            Text(bStrings.billingCheckPaymentStatusButton)
                        }
                        OutlinedButton(
                            onClick = onLoadReceipt,
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("billing_load_receipt_btn"),
                        ) {
                            Text(bStrings.billingLoadReceiptButton)
                        }
                    }

                    uiState.receiptDetails?.receipt?.let { rcpt ->
                        Text("${FormText.receipt.text()}: ${rcpt.reference.orEmpty()} (${statusText(rcpt.status)})", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
