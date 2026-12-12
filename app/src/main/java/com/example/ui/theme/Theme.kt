package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AcmsLightColorScheme = lightColorScheme(
    primary = AcmsNavy,
    onPrimary = Color.White,
    primaryContainer = AcmsNavyContainer,
    onPrimaryContainer = AcmsOnNavyContainer,
    secondary = AcmsGold,
    onSecondary = Color.White,
    secondaryContainer = AcmsGoldContainer,
    onSecondaryContainer = AcmsOnGoldContainer,
    tertiary = AcmsNavyLight,
    onTertiary = Color.White,
    background = AcmsBackground,
    onBackground = AcmsTextPrimary,
    surface = AcmsSurface,
    onSurface = AcmsTextPrimary,
    surfaceVariant = AcmsInputFill,
    onSurfaceVariant = AcmsTextSecondary,
    outline = AcmsOutline,
    outlineVariant = AcmsOutlineSubtle,
    error = AcmsError,
    onError = Color.White,
    errorContainer = AcmsErrorContainer,
    onErrorContainer = AcmsError,
)

private val AcmsDarkColorScheme = darkColorScheme(
    primary = AcmsDarkPrimary,
    onPrimary = AcmsDarkOnPrimary,
    primaryContainer = AcmsNavy,
    onPrimaryContainer = Color.White,
    secondary = AcmsGold,
    onSecondary = AcmsDarkOnPrimary,
    secondaryContainer = AcmsOnGoldContainer,
    onSecondaryContainer = AcmsGoldContainer,
    tertiary = AcmsNavyLight,
    onTertiary = Color.White,
    background = AcmsDarkBackground,
    onBackground = AcmsDarkTextPrimary,
    surface = AcmsDarkSurface,
    onSurface = AcmsDarkTextPrimary,
    surfaceVariant = AcmsDarkInputFill,
    onSurfaceVariant = AcmsDarkTextSecondary,
    outline = AcmsDarkOutline,
    outlineVariant = AcmsDarkOutline,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

@Composable
fun AcmsCitizenTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    // Preserve official ACMS brand palette instead of overriding with wallpaper dynamic colors.
    val colorScheme = if (darkTheme) AcmsDarkColorScheme else AcmsLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AcmsTypography,
        shapes = AcmsShapes,
        content = content,
    )
}
