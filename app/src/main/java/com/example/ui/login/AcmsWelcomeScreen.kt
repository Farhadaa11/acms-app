package com.example.ui.login

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.MobileHealthStatus
import com.example.localization.AcmsLanguage
import com.example.localization.AcmsStringCatalog
import com.example.ui.components.AcmsBrandHeader
import com.example.ui.components.HistoricalAfghanGallery
import com.example.ui.components.HistoricalAttributionDialog
import com.example.ui.components.HistoricalBackgroundSlideshow
import com.example.ui.components.LanguageSelectorPill
import com.example.ui.components.QuranVerseEmbassyBanner
import com.example.ui.theme.AcmsBadgeShape
import com.example.ui.theme.AcmsButtonShape
import com.example.ui.theme.AcmsCardShape
import com.example.ui.theme.AcmsSuccess

/**
 * Dedicated ACMS Welcome / Landing screen separated from the Login form screen.
 * Showcases the large waving Afghan flag, official emblem, exact "امارت اسلامی افغانستان" text,
 * Quranic verse & trilingual translation, embassy welcome message, historical photography backdrop,
 * and clear Login / Register entry choices.
 */
@Composable
fun AcmsWelcomeScreen(
    selectedLanguage: AcmsLanguage,
    onLanguageSelected: (AcmsLanguage) -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToRegister: () -> Unit,
    onNavigateToServices: () -> Unit = {},
    onNavigateToWebPortal: (() -> Unit)? = null,
    serverHealthStatus: MobileHealthStatus = MobileHealthStatus.Idle,
    onRefreshServerHealth: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val strings = remember(selectedLanguage) { AcmsStringCatalog.forLanguage(selectedLanguage) }
    var currentPhotoIndex by rememberSaveable { mutableIntStateOf(0) }
    var showAttributionDialog by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("acms_welcome_screen"),
    ) {
        HistoricalBackgroundSlideshow(
            currentPhotoIndex = currentPhotoIndex,
            onPhotoIndexChanged = { currentPhotoIndex = it },
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            val isCompactHeight = maxHeight < 680.dp
            val isWideScreen = maxWidth >= 840.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Top utility row: HTTPS indicator + Dari/Pashto/English selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = if (isWideScreen) 920.dp else 520.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val healthSuffix = when (serverHealthStatus) {
                        MobileHealthStatus.Idle -> ""
                        MobileHealthStatus.Checking -> " • ${strings.serverHealthChecking}"
                        MobileHealthStatus.Healthy -> " • ${strings.serverHealthOnline}"
                        MobileHealthStatus.Unconfigured -> " • ${strings.serverHealthUnconfigured}"
                        MobileHealthStatus.Degraded,
                        MobileHealthStatus.NetworkUnavailable,
                        MobileHealthStatus.ServerUnavailable -> " • ${strings.serverHealthUnavailable}"
                    }
                    val badgeTint = when (serverHealthStatus) {
                        MobileHealthStatus.Healthy,
                        MobileHealthStatus.Idle -> AcmsSuccess
                        MobileHealthStatus.Checking -> MaterialTheme.colorScheme.primary
                        MobileHealthStatus.Unconfigured,
                        MobileHealthStatus.Degraded,
                        MobileHealthStatus.NetworkUnavailable,
                        MobileHealthStatus.ServerUnavailable -> MaterialTheme.colorScheme.error
                    }
                    Surface(
                        onClick = onRefreshServerHealth,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        shape = AcmsBadgeShape,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("server_health_badge"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = strings.secureConnectionBadge,
                                tint = badgeTint,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${strings.secureConnectionBadge}$healthSuffix",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    LanguageSelectorPill(
                        selectedLanguage = selectedLanguage,
                        selectorContentDescription = strings.languageSelectorCd,
                        onLanguageSelected = onLanguageSelected,
                    )
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 8.dp else 14.dp))

                if (isWideScreen) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 920.dp),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AcmsBrandHeader(
                            strings = strings,
                            compactMode = false,
                            modifier = Modifier.weight(0.95f),
                        )
                        Column(
                            modifier = Modifier.weight(1.05f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            QuranVerseEmbassyBanner(
                                selectedLanguage = selectedLanguage,
                                strings = strings,
                                onLanguageSelected = onLanguageSelected,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            val webPortalLabel = when (selectedLanguage) {
                                AcmsLanguage.DARI -> "پورتال وب آزمایشی (WebView)"
                                AcmsLanguage.PASHTO -> "ازمایښتي وېب پورټال (WebView)"
                                AcmsLanguage.ENGLISH -> "Web Portal (Test WebView)"
                            }
                            WelcomeActionCard(
                                loginLabel = strings.tabLogin,
                                registerLabel = strings.tabRegister,
                                servicesLabel = strings.openConsularServicesLabel,
                                webPortalLabel = if (onNavigateToWebPortal != null) webPortalLabel else null,
                                onNavigateToLogin = onNavigateToLogin,
                                onNavigateToRegister = onNavigateToRegister,
                                onNavigateToServices = onNavigateToServices,
                                onNavigateToWebPortal = onNavigateToWebPortal,
                            )
                        }
                    }
                } else {
                    AcmsBrandHeader(
                        strings = strings,
                        compactMode = isCompactHeight,
                    )

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 10.dp else 14.dp))

                    QuranVerseEmbassyBanner(
                        selectedLanguage = selectedLanguage,
                        strings = strings,
                        onLanguageSelected = onLanguageSelected,
                        modifier = Modifier.widthIn(max = 460.dp),
                    )

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 12.dp else 16.dp))

                    val webPortalLabel = when (selectedLanguage) {
                        AcmsLanguage.DARI -> "پورتال وب آزمایشی (WebView)"
                        AcmsLanguage.PASHTO -> "ازمایښتي وېب پورټال (WebView)"
                        AcmsLanguage.ENGLISH -> "Web Portal (Test WebView)"
                    }
                    WelcomeActionCard(
                        loginLabel = strings.tabLogin,
                        registerLabel = strings.tabRegister,
                        servicesLabel = strings.openConsularServicesLabel,
                        webPortalLabel = if (onNavigateToWebPortal != null) webPortalLabel else null,
                        onNavigateToLogin = onNavigateToLogin,
                        onNavigateToRegister = onNavigateToRegister,
                        onNavigateToServices = onNavigateToServices,
                        onNavigateToWebPortal = onNavigateToWebPortal,
                        modifier = Modifier.widthIn(max = 460.dp),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                val activePhoto = HistoricalAfghanGallery.photos[
                    currentPhotoIndex.coerceIn(0, HistoricalAfghanGallery.photos.lastIndex),
                ]
                Surface(
                    onClick = { showAttributionDialog = true },
                    shape = AcmsBadgeShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("historical_attribution_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = strings.infoButtonCd,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${activePhoto.localizedTitle(selectedLanguage)} • ${activePhoto.year}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }

    if (showAttributionDialog) {
        HistoricalAttributionDialog(
            language = selectedLanguage,
            strings = strings,
            onDismiss = { showAttributionDialog = false },
        )
    }
}

@Composable
private fun WelcomeActionCard(
    loginLabel: String,
    registerLabel: String,
    servicesLabel: String,
    webPortalLabel: String? = null,
    onNavigateToLogin: () -> Unit,
    onNavigateToRegister: () -> Unit,
    onNavigateToServices: () -> Unit,
    onNavigateToWebPortal: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AcmsCardShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onNavigateToLogin,
                    shape = AcmsButtonShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("welcome_login_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Login,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = loginLabel,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                OutlinedButton(
                    onClick = onNavigateToRegister,
                    shape = AcmsButtonShape,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("welcome_register_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = registerLabel,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            OutlinedButton(
                onClick = onNavigateToServices,
                shape = AcmsButtonShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.secondary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("welcome_services_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.FactCheck,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = servicesLabel,
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            if (webPortalLabel != null && onNavigateToWebPortal != null) {
                OutlinedButton(
                    onClick = onNavigateToWebPortal,
                    shape = AcmsButtonShape,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("welcome_web_portal_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Language,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = webPortalLabel,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
