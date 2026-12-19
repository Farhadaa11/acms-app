package com.example.ui.login

import com.example.guideTarget
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.auth.MobileDeviceDto
import com.example.localization.AcmsLanguage
import com.example.localization.AcmsPhase2StringCatalog
import com.example.localization.AcmsStringCatalog
import com.example.ui.theme.AcmsBadgeShape
import com.example.ui.theme.AcmsButtonShape
import com.example.ui.theme.AcmsCardShape
import com.example.ui.theme.AcmsSuccess
import com.example.ui.theme.AcmsSuccessContainer

@Composable
fun DeviceManagementScreen(
    language: AcmsLanguage,
    devicesState: DevicesUiState,
    phoneVerificationState: PhoneVerificationUiState,
    currentDeviceId: String?,
    onLoadDevices: () -> Unit,
    onRevokeDevice: (String) -> Unit,
    onLogoutAll: () -> Unit,
    onStartPhoneVerification: () -> Unit,
    onPhoneCodeChanged: (String) -> Unit,
    onSubmitPhoneVerification: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = remember(language) { AcmsStringCatalog.forLanguage(language) }
    val p2 = remember(language) { AcmsPhase2StringCatalog.forLanguage(language) }
    var deviceToRevoke by remember { mutableStateOf<MobileDeviceDto?>(null) }

    LaunchedEffect(Unit) {
        onLoadDevices()
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("device_management_screen"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("devices_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = strings.backToLogin,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }

                Text(
                    text = p2.devicesTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )

                IconButton(
                    onClick = onLoadDevices,
                    enabled = !devicesState.isLoading,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .guideTarget("refresh").testTag("devices_refresh_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = p2.refreshDevicesButton,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Phone Verification Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .testTag("phone_verification_card"),
                shape = AcmsCardShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 2.dp,
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.PhoneAndroid,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = p2.phoneVerifyTitle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = p2.phoneVerifyHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (phoneVerificationState.alreadyVerified || phoneVerificationState.verifiedSuccess) {
                        Spacer(modifier = Modifier.height(10.dp))
                        AuthStatusBanner(
                            message = if (phoneVerificationState.verifiedSuccess) {
                                p2.phoneVerifiedSuccess
                            } else {
                                p2.phoneAlreadyVerified
                            },
                            isError = false,
                        )
                    } else {
                        Spacer(modifier = Modifier.height(10.dp))
                        if (phoneVerificationState.challengeId.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = onStartPhoneVerification,
                                enabled = !phoneVerificationState.isSubmitting,
                                shape = AcmsButtonShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("phone_verify_start_button"),
                            ) {
                                Text(p2.phoneStartButton, style = MaterialTheme.typography.labelLarge)
                            }
                        } else {
                            AcmsOutlinedField(
                                value = phoneVerificationState.code,
                                onValueChange = onPhoneCodeChanged,
                                label = p2.recoveryCodeLabel,
                                placeholder = "123456",
                                leadingIcon = {
                                    Icon(Icons.Outlined.Security, contentDescription = null)
                                },
                                errorText = if (phoneVerificationState.codeError) p2.recoveryCodeError else null,
                                enabled = !phoneVerificationState.isSubmitting,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done,
                                ),
                                fieldTestTag = "phone_verify_code_input",
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = onSubmitPhoneVerification,
                                enabled = !phoneVerificationState.isSubmitting,
                                shape = AcmsButtonShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("phone_verify_submit_button"),
                            ) {
                                Text(p2.phoneVerifySubmitButton, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }

                    AnimatedVisibility(visible = phoneVerificationState.error != null) {
                        phoneVerificationState.error?.let { err ->
                            AuthStatusBanner(
                                message = resolveAuthErrorMessage(err, strings),
                                isError = true,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Registered Devices List Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .guideTarget("devices").testTag("devices_list_card"),
                shape = AcmsCardShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 2.dp,
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Devices,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = p2.devicesTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = p2.devicesSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    AnimatedVisibility(visible = devicesState.error != null) {
                        devicesState.error?.let { err ->
                            AuthStatusBanner(
                                message = resolveAuthErrorMessage(err, strings),
                                isError = true,
                                modifier = Modifier.padding(bottom = 10.dp),
                            )
                        }
                    }

                    if (devicesState.isLoading) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(p2.devicesLoading, style = MaterialTheme.typography.bodySmall)
                        }
                    } else if (devicesState.devices.isEmpty()) {
                        Text(
                            text = p2.devicesEmpty,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    } else {
                        devicesState.devices.forEachIndexed { index, device ->
                            if (index > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                            val isCurrent = device.current || (!currentDeviceId.isNullOrBlank() && device.deviceId == currentDeviceId)
                            val isRevoked = !device.revokedAt.isNullOrBlank()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = device.deviceLabel?.takeIf { it.isNotBlank() }
                                                ?: device.platform.orEmpty().ifBlank { "Device" },
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        )
                                        if (isCurrent) {
                                            Surface(shape = AcmsBadgeShape, color = AcmsSuccessContainer) {
                                                Text(
                                                    text = p2.currentDeviceBadge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = AcmsSuccess,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                        if (isRevoked) {
                                            Surface(
                                                shape = AcmsBadgeShape,
                                                color = MaterialTheme.colorScheme.errorContainer,
                                            ) {
                                                Text(
                                                    text = p2.revokedBadge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                    val meta = listOfNotNull(
                                        device.platform?.takeIf { it.isNotBlank() },
                                        device.appVersion?.takeIf { it.isNotBlank() }?.let { "v$it" },
                                    ).joinToString(" • ")
                                    if (meta.isNotBlank()) {
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (!device.lastSeenAt.isNullOrBlank()) {
                                        Text(
                                            text = "${p2.lastSeenPrefix} ${device.lastSeenAt}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                if (!isRevoked) {
                                    OutlinedButton(
                                        onClick = { deviceToRevoke = device },
                                        enabled = devicesState.revokingDeviceId == null,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("revoke_device_${device.deviceId}"),
                                    ) {
                                        Text(p2.revokeDeviceButton, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onLogoutAll,
                        shape = AcmsButtonShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("devices_logout_all_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.logoutAllButton, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    deviceToRevoke?.let { target ->
        AlertDialog(
            onDismissRequest = { deviceToRevoke = null },
            title = { Text(p2.revokeConfirmTitle) },
            text = { Text(p2.revokeConfirmMessage) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = target.deviceId
                        deviceToRevoke = null
                        onRevokeDevice(id)
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(p2.confirmAction, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deviceToRevoke = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(p2.cancelAction)
                }
            },
        )
    }
}
