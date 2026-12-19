package com.example.ui.components

import android.content.Context
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.localization.AcmsLanguage
import com.example.localization.AcmsStrings
import com.example.ui.assets.rememberValidatedBitmap
import com.example.ui.theme.AcmsBackground
import com.example.ui.theme.AcmsDarkBackground
import kotlinx.coroutines.delay

@Immutable
data class HistoricalPhotoMetadata(
    val id: String,
    @DrawableRes val drawableRes: Int,
    val titleDari: String,
    val titlePashto: String,
    val titleEnglish: String,
    val year: String,
    val authorAndArchive: String,
    val license: String,
) {
    fun localizedTitle(language: AcmsLanguage): String = when (language) {
        AcmsLanguage.IRAN, AcmsLanguage.DARI -> titleDari
        AcmsLanguage.PASHTO -> titlePashto
        AcmsLanguage.ENGLISH -> titleEnglish
    }
}

object HistoricalAfghanGallery {
    val photos: List<HistoricalPhotoMetadata> = listOf(
        HistoricalPhotoMetadata(
            id = "darul_aman_1928",
            drawableRes = R.drawable.bg_hist_darul_aman,
            titleDari = "قصر دارالامان، کابل",
            titlePashto = "د دارالامان ماڼۍ، کابل",
            titleEnglish = "Darul Aman Palace, Kabul",
            year = "1928",
            authorAndArchive = "Frédéric Gadmer — Musée Albert-Kahn",
            license = "CC BY-SA 4.0 (Wikimedia Commons)",
        ),
        HistoricalPhotoMetadata(
            id = "babur_gardens_1895",
            drawableRes = R.drawable.bg_hist_babur_gardens,
            titleDari = "باغ بابر، کابل",
            titlePashto = "د بابر باغ، کابل",
            titleEnglish = "Babur's Gardens (Bagh-e Babur), Kabul",
            year = "c. 1894–1896",
            authorAndArchive = "Wellcome Collection Historical Archive",
            license = "CC BY 4.0 (Wikimedia Commons)",
        ),
        HistoricalPhotoMetadata(
            id = "herat_citadel",
            drawableRes = R.drawable.bg_hist_herat_citadel,
            titleDari = "قلعه اختیارالدین (ارگ هرات)",
            titlePashto = "د اختیارالدین کلا (د هرات ارګ)",
            titleEnglish = "Herat Citadel (Qala Ikhtyaruddin)",
            year = "2009 Archival View",
            authorAndArchive = "Jim Kelly — Wikimedia Commons",
            license = "CC BY 2.0 (Wikimedia Commons)",
        ),
        HistoricalPhotoMetadata(
            id = "old_kabul_1969",
            drawableRes = R.drawable.bg_hist_old_kabul,
            titleDari = "معماری تاریخی کابل قدیم",
            titlePashto = "د زوړ کابل تاریخي معماري",
            titleEnglish = "Historic Old Kabul Architecture",
            year = "1969",
            authorAndArchive = "Yves Picq — Wikimedia Commons",
            license = "CC BY-SA 3.0 (Wikimedia Commons)",
        ),
    )
}

/**
 * Bright, elegant crossfade slideshow of locally bundled authentic historical Afghan photographs.
 * Avoids heavy black gradients; uses a soft luminous veil to keep the ACMS login card readable.
 */
@Composable
fun HistoricalBackgroundSlideshow(
    currentPhotoIndex: Int,
    onPhotoIndexChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
    slideshowIntervalMs: Long = 7500L,
    forceReduceMotion: Boolean? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val photos = HistoricalAfghanGallery.photos

    val reduceMotion = forceReduceMotion ?: remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f,
            ) <= 0f
        } catch (_: Exception) {
            false
        }
    }

    var isResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(isResumed, reduceMotion, photos.size) {
        if (!isResumed || reduceMotion || photos.size <= 1) return@LaunchedEffect
        var idx = currentPhotoIndex
        while (true) {
            delay(slideshowIntervalMs)
            idx = (idx + 1) % photos.size
            onPhotoIndexChanged(idx)
        }
    }

    val safeIndex = currentPhotoIndex.coerceIn(0, photos.lastIndex)
    val isDark = isSystemInDarkTheme()

    Box(modifier = modifier.fillMaxSize().testTag("historical_background")) {
        Crossfade(
            targetState = safeIndex,
            animationSpec = tween(durationMillis = if (reduceMotion) 0 else 1300),
            label = "HistoricalPhotoCrossfade",
            modifier = Modifier.fillMaxSize(),
        ) { index ->
            val photo = photos[index]
            val bitmap = rememberValidatedBitmap(
                resId = photo.drawableRes,
                targetWidthPx = 1080,
                targetHeightPx = 1080,
            )
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = photo.titleEnglish,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                )
            }
        }

        // Luminous daylight veil (no heavy dark/black gradient) preserving photo visibility & high contrast
        val veilBrush = if (isDark) {
            Brush.verticalGradient(
                0.0f to AcmsDarkBackground.copy(alpha = 0.56f),
                0.35f to AcmsDarkBackground.copy(alpha = 0.44f),
                0.70f to AcmsDarkBackground.copy(alpha = 0.72f),
                1.0f to AcmsDarkBackground.copy(alpha = 0.88f),
            )
        } else {
            Brush.verticalGradient(
                0.0f to AcmsBackground.copy(alpha = 0.50f),
                0.32f to AcmsBackground.copy(alpha = 0.34f),
                0.68f to AcmsBackground.copy(alpha = 0.70f),
                1.0f to AcmsBackground.copy(alpha = 0.86f),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(veilBrush),
        )
    }
}

@Composable
fun HistoricalAttributionDialog(
    language: AcmsLanguage,
    strings: AcmsStrings,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = strings.photoAttributionTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = strings.photoAttributionSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HistoricalAfghanGallery.photos.forEachIndexed { idx, photo ->
                    if (idx > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    Column(modifier = Modifier.padding(vertical = 2.dp)) {
                        Text(
                            text = "${photo.localizedTitle(language)} (${photo.year})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${photo.authorAndArchive}\n${photo.license}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_attribution_button"),
            ) {
                Text(strings.closeLabel)
            }
        },
    )
}
