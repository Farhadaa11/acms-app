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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.localization.AcmsBillingStringCatalog
import com.example.localization.AcmsPortalStringCatalog
import com.example.localization.AcmsStringCatalog
import com.example.ui.components.HistoricalBackgroundSlideshow
import com.example.ui.registration.RegistrationOptionChip
import com.example.ui.theme.AcmsButtonShape
import com.example.ui.theme.AcmsCardShape
import com.example.ui.theme.AcmsSuccess

@Composable
fun MessagesAndTransfersScreen(
    uiState: PortalWorkspaceUiState,
    onLoadMessages: () -> Unit,
    onTransferFieldChanged: (String?, String?, String?, String?, String?, String?) -> Unit,
    onCalculateQuote: () -> Unit,
    onSubmitTransfer: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = remember(uiState.language) { AcmsStringCatalog.forLanguage(uiState.language) }
    val pStrings = remember(uiState.language) { AcmsPortalStringCatalog.forLanguage(uiState.language) }
    val bStrings = remember(uiState.language) { AcmsBillingStringCatalog.forLanguage(uiState.language) }
    var showTransfers by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onLoadMessages()
    }

    BackHandler(onBack = onNavigateBack)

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
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("messages_back_btn"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backToLogin, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Text(pStrings.openMessagesTransfersButton, style = MaterialTheme.typography.titleMedium)
                }
                IconButton(
                    onClick = onLoadMessages,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).guideTarget("refresh").testTag("messages_refresh_btn"),
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = pStrings.refreshMessagesButton, tint = MaterialTheme.colorScheme.primary)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth().widthIn(max = 580.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RegistrationOptionChip(
                    label = pStrings.messagesTabTitle,
                    selected = !showTransfers,
                    enabled = true,
                    testTag = "portal_tab_messages",
                    modifier = Modifier.weight(1f),
                    onClick = { showTransfers = false },
                )
                RegistrationOptionChip(
                    label = pStrings.transfersTabTitle,
                    selected = showTransfers,
                    enabled = true,
                    testTag = "portal_tab_transfers",
                    modifier = Modifier.weight(1f),
                    onClick = { showTransfers = true },
                )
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
                        "invalid_transfer" -> bStrings.billingInvalidInputError
                        else -> null
                    }
                    if (!err.isNullOrBlank()) {
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
                            Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.fillMaxWidth().padding(12.dp))
                        }
                    }

                    if (!showTransfers) {
                        if (uiState.messages.isEmpty()) {
                            Text(pStrings.messagesEmptyNotice, style = MaterialTheme.typography.bodyMedium)
                        } else {
                            // Server order preserved strictly
                            uiState.messages.forEach { msg ->
                                Surface(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        val ref = msg.trackingCode ?: msg.requestId
                                        if (!ref.isNullOrBlank()) {
                                            Text(ref, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        }
                                        Text(msg.body, style = MaterialTheme.typography.bodyMedium)
                                        msg.createdAt?.let { ts ->
                                            Text(ts, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = uiState.fromCurrency,
                                onValueChange = { onTransferFieldChanged(it, null, null, null, null, null) },
                                label = { Text(pStrings.transferFromLabel) },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("transfer_from_input"),
                            )
                            OutlinedTextField(
                                value = uiState.toCurrency,
                                onValueChange = { onTransferFieldChanged(null, it, null, null, null, null) },
                                label = { Text(pStrings.transferToLabel) },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("transfer_to_input"),
                            )
                        }
                        OutlinedTextField(
                            value = uiState.amountInput,
                            onValueChange = { onTransferFieldChanged(null, null, it, null, null, null) },
                            label = { Text(pStrings.transferAmountLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().guideTarget("form").testTag("transfer_amount_input"),
                        )
                        OutlinedButton(
                            onClick = onCalculateQuote,
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("transfer_quote_btn"),
                        ) {
                            Text(pStrings.calculateQuoteButton)
                        }
                        uiState.transferQuote?.let { q ->
                            Text("${FormText.rate.text()}: ${q.rate} | ${FormText.fee.text()}: ${q.fee} | ${FormText.receive.text()}: ${q.receive}", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedTextField(
                            value = uiState.receiverInput,
                            onValueChange = { onTransferFieldChanged(null, null, null, it, null, null) },
                            label = { Text(pStrings.receiverLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("transfer_receiver_input"),
                        )
                        OutlinedTextField(
                            value = uiState.sourceInput,
                            onValueChange = { onTransferFieldChanged(null, null, null, null, it, null) },
                            label = { Text(pStrings.sourceLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("transfer_source_input"),
                        )
                        OutlinedTextField(
                            value = uiState.purposeInput,
                            onValueChange = { onTransferFieldChanged(null, null, null, null, null, it) },
                            label = { Text(pStrings.purposeLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("transfer_purpose_input"),
                        )
                        Button(
                            onClick = onSubmitTransfer,
                            enabled = !uiState.isSubmitting,
                            shape = AcmsButtonShape,
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).guideTarget("submit").testTag("transfer_submit_btn"),
                        ) {
                            Text(pStrings.submitTransferButton)
                        }
                        uiState.transferResult?.let { tr ->
                            Text(pStrings.transferSubmittedFormat.format(tr.ref, statusText(tr.status)), color = AcmsSuccess, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
