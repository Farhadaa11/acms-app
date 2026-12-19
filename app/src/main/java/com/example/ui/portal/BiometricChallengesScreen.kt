package com.example.ui.portal

import com.example.guideTarget
import com.example.localization.statusText
import com.example.localization.FormText
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.localization.AcmsAccountStringCatalog
import com.example.localization.AcmsBillingStringCatalog
import com.example.localization.AcmsPortalStringCatalog
import com.example.localization.AcmsStringCatalog
import com.example.ui.components.HistoricalBackgroundSlideshow
import com.example.ui.theme.AcmsButtonShape
import com.example.ui.theme.AcmsCardShape

@Composable
fun BiometricChallengesScreen(
    uiState: BiometricVerifyUiState,
    onServiceInputsChanged: (String?, Boolean?) -> Unit,
    onStartServiceSession: () -> Unit,
    onIssueServiceChallenge: (String) -> Unit,
    onV1InputsChanged: (String?, Boolean?) -> Unit,
    onStartV1Challenge: (String) -> Unit,
    onUploadV1Face: (ByteArray, String) -> Unit,
    onUploadV1Phrase: (ByteArray, String) -> Unit,
    onCheckV1Status: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = remember(uiState.language) { AcmsStringCatalog.forLanguage(uiState.language) }
    val pStrings = remember(uiState.language) { AcmsPortalStringCatalog.forLanguage(uiState.language) }
    val bStrings = remember(uiState.language) { AcmsBillingStringCatalog.forLanguage(uiState.language) }
    val accStrings = remember(uiState.language) { AcmsAccountStringCatalog.forLanguage(uiState.language) }
    val context = LocalContext.current

    BackHandler(onBack = onNavigateBack)

    val facePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            if (bytes != null) onUploadV1Face(bytes, "face_v1.jpg")
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            if (bytes != null) onUploadV1Phrase(bytes, "phrase_v1.m4a")
        }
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
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("biometrics_back_btn"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backToLogin, tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Text(pStrings.biometricsTitle, style = MaterialTheme.typography.titleMedium)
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
                    if (uiState.isSubmitting) {
                        CircularProgressIndicator(strokeWidth = 2.dp)
                    }
                    val err = uiState.errorMessage ?: when (uiState.localErrorKey) {
                        "network_unavailable" -> strings.errorNetworkUnavailable
                        "server_unavailable" -> strings.errorServerUnavailable
                        "invalid_upload_file" -> accStrings.invalidUploadFileError
                        "invalid_biometric_input" -> bStrings.billingInvalidInputError
                        else -> null
                    }
                    if (!err.isNullOrBlank()) {
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
                            Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.fillMaxWidth().padding(12.dp))
                        }
                    }

                    // Flow 1: Service verification (/requests/verification/*)
                    val sf = uiState.serviceFlow
                    Text(pStrings.serviceVerifySectionTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = sf.serviceId,
                        onValueChange = { onServiceInputsChanged(it, null) },
                        label = { Text(pStrings.serviceIdLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().guideTarget("serviceId").testTag("svc_verify_service_id_input"),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                        Checkbox(checked = sf.consentChecked, onCheckedChange = { onServiceInputsChanged(null, it) })
                        Text(pStrings.serviceVerifyConsentLabel, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = onStartServiceSession,
                        enabled = !uiState.isSubmitting && sf.consentChecked && sf.serviceId.isNotBlank(),
                        shape = AcmsButtonShape,
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).guideTarget("identity").testTag("svc_verify_start_btn"),
                    ) {
                        Text(pStrings.startServiceVerifyButton)
                    }
                    if (!sf.sessionId.isNullOrBlank()) {
                        Text("${FormText.session.text()}: ${sf.sessionId} (${FormText.expires.text()}: ${sf.expiresAt.orEmpty()})", style = MaterialTheme.typography.bodySmall)
                        Text(pStrings.challengeReplacementNotice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onIssueServiceChallenge("FACE") },
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("svc_verify_face_btn"),
                            ) {
                                Text(pStrings.issueFaceChallengeButton)
                            }
                            OutlinedButton(
                                onClick = { onIssueServiceChallenge("VOICE") },
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("svc_verify_voice_btn"),
                            ) {
                                Text(pStrings.issueVoiceChallengeButton)
                            }
                        }
                        sf.activeFaceCheckId?.let { cid ->
                            Text("${FormText.face.text()}: $cid | ${sf.activeFacePrompt.orEmpty()}", style = MaterialTheme.typography.bodySmall)
                        }
                        sf.activeVoiceCheckId?.let { cid ->
                            Text("${FormText.voice.text()}: $cid | ${sf.activeVoicePrompt.orEmpty()}", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Flow 2: v1 biometric challenges (/v1/biometric/challenges/*)
                    val v1 = uiState.v1Flow
                    Text(pStrings.v1BiometricSectionTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = v1.requestIdInput,
                        onValueChange = { onV1InputsChanged(it, null) },
                        label = { Text(FormText.request.text()) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().guideTarget("verify").testTag("v1_request_id_input"),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                        Checkbox(checked = v1.consentChecked, onCheckedChange = { onV1InputsChanged(null, it) })
                        Text(pStrings.v1ConsentLabel, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onStartV1Challenge("enrollment") },
                            enabled = !uiState.isSubmitting && v1.consentChecked,
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("v1_start_enrollment_btn"),
                        ) {
                            Text(pStrings.startV1EnrollmentButton)
                        }
                        OutlinedButton(
                            onClick = { onStartV1Challenge("request") },
                            enabled = !uiState.isSubmitting && v1.consentChecked && v1.requestIdInput.isNotBlank(),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("v1_start_request_btn"),
                        ) {
                            Text(pStrings.startV1RequestButton)
                        }
                    }

                    if (!v1.biometricId.isNullOrBlank()) {
                        Text("${FormText.biometric.text()}: ${v1.biometricId} | ${FormText.phrase.text()}: ${v1.phrase.orEmpty()}", style = MaterialTheme.typography.bodySmall)
                        Text("${FormText.status.text()}: ${statusText(v1.status)} (${v1.statusChecksCount}/5)", fontWeight = FontWeight.SemiBold)
                        if (v1.status.equals("pending_provider", true)) {
                            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
                                Text(pStrings.v1PendingProviderNotice, modifier = Modifier.fillMaxWidth().padding(10.dp))
                            }
                        }
                        if (v1.challengeClosed) {
                            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
                                Text(pStrings.v1ExpiredClosedNotice, modifier = Modifier.fillMaxWidth().padding(10.dp))
                            }
                        } else {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        facePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("v1_upload_face_btn"),
                                ) {
                                    Text(pStrings.uploadV1FaceButton)
                                }
                                OutlinedButton(
                                    onClick = { audioPicker.launch(arrayOf("audio/*")) },
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("v1_upload_phrase_btn"),
                                ) {
                                    Text(pStrings.uploadV1PhraseButton)
                                }
                            }
                            if (v1.pollCapReached) {
                                Text(pStrings.v1PollCapReachedNotice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            } else {
                                OutlinedButton(
                                    onClick = onCheckV1Status,
                                    enabled = !uiState.isSubmitting,
                                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).guideTarget("submit").testTag("v1_check_status_btn"),
                                ) {
                                    Text(pStrings.checkV1StatusButton)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
