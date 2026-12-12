package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.localization.AcmsStrings
import com.example.ui.assets.rememberValidatedBitmap
import com.example.ui.theme.AcmsGold
import com.example.ui.theme.AcmsNavy

/**
 * Official ACMS branding header:
 * 1. Prominent waving Afghan flag attached to a stable flagpole.
 * 2. Prominent extracted official IEA emblem beneath the flag.
 * 3. Exact RTL text "امارت اسلامی افغانستان" in the bundled Vazirmatn font.
 * 4. ACMS system identity badge.
 */
@Composable
fun AcmsBrandHeader(
    strings: AcmsStrings,
    compactMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val emblemBitmap = rememberValidatedBitmap(
        resId = R.drawable.emblem_iea,
        targetWidthPx = 512,
        targetHeightPx = 512,
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("acms_brand_header"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        WavingAfghanFlag(
            contentDescription = stringResource(R.string.cd_afghan_flag),
            flagWidth = if (compactMode) 186.dp else 236.dp,
            poleHeight = if (compactMode) 124.dp else 160.dp,
        )

        Spacer(modifier = Modifier.height(if (compactMode) 4.dp else 10.dp))

        // Prominent extracted official emblem beneath the waving flag
        if (emblemBitmap != null) {
            Box(
                modifier = Modifier
                    .size(if (compactMode) 82.dp else 108.dp)
                    .shadow(elevation = 6.dp, shape = CircleShape, clip = false)
                    .background(
                        color = Color.White.copy(alpha = 0.92f),
                        shape = CircleShape,
                    )
                    .border(
                        width = 1.5.dp,
                        color = AcmsGold.copy(alpha = 0.55f),
                        shape = CircleShape,
                    )
                    .padding(7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = emblemBitmap.asImageBitmap(),
                    contentDescription = stringResource(R.string.cd_iea_emblem),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(if (compactMode) 68.dp else 92.dp)
                        .testTag("official_emblem_image"),
                )
            }
        }

        Spacer(modifier = Modifier.height(if (compactMode) 8.dp else 12.dp))

        // Frosted ACMS title plate for crisp readability over every historical photo
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
            shape = RoundedCornerShape(18.dp),
            tonalElevation = 2.dp,
            shadowElevation = 3.dp,
            modifier = Modifier.border(
                width = 1.dp,
                color = AcmsNavy.copy(alpha = 0.16f),
                shape = RoundedCornerShape(18.dp),
            ),
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = 22.dp,
                    vertical = if (compactMode) 8.dp else 10.dp,
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = strings.officialEmirateTitle,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = if (compactMode) 18.sp else 21.sp,
                        fontWeight = FontWeight.Bold,
                        textDirection = TextDirection.Rtl,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("official_emirate_text"),
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "${strings.systemAcronym} • ${strings.systemSubtitle}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = if (compactMode) 11.5.sp else 12.5.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("acms_system_subtitle"),
                )
            }
        }
    }
}
