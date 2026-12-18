package com.example.ui.account

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.account.DocumentSide
import com.example.account.FamilyRelationship
import com.example.account.HouseholdType
import com.example.localization.AcmsAccountStrings
import com.example.localization.AcmsRegistrationStrings
import com.example.registration.RegistrationPhotoValidator
import com.example.ui.registration.ConsentCheckboxRow
import com.example.ui.registration.RegistrationOptionChip

@Composable
fun FamilyMemberPanel(
    uiState: AccountUiState,
    strings: AcmsAccountStrings,
    regStrings: AcmsRegistrationStrings,
    onHouseholdChanged: (HouseholdType) -> Unit,
    onUpdateNewMember: ((AccountUiState) -> AccountUiState) -> Unit,
    onAddMember: () -> Unit,
    onSelectMember: (String) -> Unit,
    onDeleteMember: (String) -> Unit,
    onUploadMemberDoc: (String, ByteArray, String, String, DocumentSide) -> Unit,
    onUploadMemberPhoto: (String, com.example.registration.PhotoValidationResult, Boolean, Boolean) -> Unit,
    onVerifyMemberBiometric: (String) -> Unit,
    onWithdrawMemberBiometric: (String) -> Unit,
) {
    val context = LocalContext.current
    var memberBioConsent by remember { mutableStateOf(false) }
    var memberFeeConsent by remember { mutableStateOf(false) }
    val selectedMemberId = uiState.selectedMemberId

    val memberDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val mId = selectedMemberId ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            if (bytes != null) {
                onUploadMemberDoc(mId, bytes, "family_doc", "TAZKIRA", DocumentSide.FRONT)
            }
        }
    }

    val memberPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val mId = selectedMemberId ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            val result = RegistrationPhotoValidator.validateAndroidUri(context, uri)
            onUploadMemberPhoto(mId, result, memberBioConsent, memberFeeConsent)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(strings.householdTypeLabel, style = MaterialTheme.typography.titleMedium)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RegistrationOptionChip(
                label = strings.householdSolo,
                selected = uiState.householdType == HouseholdType.SOLO,
                enabled = !uiState.isSubmitting,
                testTag = "household_solo_chip",
                modifier = Modifier.weight(1f),
                onClick = { onHouseholdChanged(HouseholdType.SOLO) },
            )
            RegistrationOptionChip(
                label = strings.householdFamily,
                selected = uiState.householdType == HouseholdType.FAMILY,
                enabled = !uiState.isSubmitting,
                testTag = "household_family_chip",
                modifier = Modifier.weight(1f),
                onClick = { onHouseholdChanged(HouseholdType.FAMILY) },
            )
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(strings.addFamilyMemberTitle, style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = uiState.newMemberName,
                    onValueChange = { v -> onUpdateNewMember { it.copy(newMemberName = v) } },
                    label = { Text(regStrings.fullNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("family_member_name_input"),
                )
                Text(strings.relationshipLabel, style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        FamilyRelationship.SPOUSE to strings.relSpouse,
                        FamilyRelationship.CHILD to strings.relChild,
                        FamilyRelationship.FATHER to strings.relFather,
                    ).forEach { (rel, label) ->
                        RegistrationOptionChip(
                            label = label,
                            selected = uiState.newMemberRelationship == rel,
                            enabled = !uiState.isSubmitting,
                            testTag = "family_rel_${rel.apiValue.lowercase()}",
                            modifier = Modifier.weight(1f),
                            onClick = { onUpdateNewMember { it.copy(newMemberRelationship = rel) } },
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        FamilyRelationship.MOTHER to strings.relMother,
                        FamilyRelationship.SIBLING to strings.relSibling,
                        FamilyRelationship.OTHER to strings.relOther,
                    ).forEach { (rel, label) ->
                        RegistrationOptionChip(
                            label = label,
                            selected = uiState.newMemberRelationship == rel,
                            enabled = !uiState.isSubmitting,
                            testTag = "family_rel_${rel.apiValue.lowercase()}",
                            modifier = Modifier.weight(1f),
                            onClick = { onUpdateNewMember { it.copy(newMemberRelationship = rel) } },
                        )
                    }
                }
                OutlinedTextField(
                    value = uiState.newMemberDocNumber,
                    onValueChange = { v -> onUpdateNewMember { it.copy(newMemberDocNumber = v) } },
                    label = { Text(regStrings.docNumberLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("family_member_doc_input"),
                )
                Button(
                    onClick = onAddMember,
                    enabled = !uiState.isSubmitting,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("add_family_member_button"),
                ) {
                    Text(strings.addFamilyMemberButton)
                }
            }
        }

        val members = uiState.dashboard?.familyMembers.orEmpty()
        members.forEach { member ->
            val selected = member.id == selectedMemberId
            Surface(
                onClick = { onSelectMember(member.id) },
                shape = RoundedCornerShape(14.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth().testTag("family_member_card_${member.id}"),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${member.fullName} (${member.relationship}) — ${member.identityDocumentNumber}",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (member.manualReviewRequired || !uiState.familyManualReviewStatus.isNullOrBlank()) {
                        Text(
                            text = strings.familyManualReviewNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    if (selected) {
                        ConsentCheckboxRow(
                            checked = memberBioConsent,
                            label = regStrings.biometricConsentCheckbox,
                            enabled = !uiState.isSubmitting,
                            testTag = "family_member_bio_consent",
                            onCheckedChange = { memberBioConsent = it },
                        )
                        ConsentCheckboxRow(
                            checked = memberFeeConsent,
                            label = regStrings.photoFeeConsentCheckbox,
                            enabled = !uiState.isSubmitting,
                            testTag = "family_member_fee_consent",
                            onCheckedChange = { memberFeeConsent = it },
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { memberDocLauncher.launch(arrayOf("image/jpeg", "image/png", "application/pdf")) },
                                enabled = !uiState.isSubmitting,
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("upload_family_doc_button"),
                            ) {
                                Text(strings.uploadFamilyDocButton)
                            }
                            OutlinedButton(
                                onClick = {
                                    memberPhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                enabled = !uiState.isSubmitting && memberBioConsent && memberFeeConsent,
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("upload_family_photo_button"),
                            ) {
                                Text(strings.uploadFamilyPhotoButton)
                            }
                        }
                        OutlinedButton(
                            onClick = { onVerifyMemberBiometric(member.id) },
                            enabled = !uiState.isSubmitting,
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("verify_family_bio_button"),
                        ) {
                            Text(strings.verifyFamilyBiometricButton)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(
                                onClick = { onWithdrawMemberBiometric(member.id) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text(strings.withdrawFamilyBiometricButton)
                            }
                            TextButton(
                                onClick = { onDeleteMember(member.id) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("delete_family_member_button"),
                            ) {
                                Text(strings.deleteMemberButton, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}
