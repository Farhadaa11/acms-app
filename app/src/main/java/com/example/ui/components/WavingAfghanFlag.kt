package com.example.ui.components

import android.content.Context
import android.graphics.Paint
import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ui.assets.rememberValidatedBitmap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private const val MESH_COLS = 24
private const val MESH_ROWS = 6
private const val VERTEX_COUNT = (MESH_COLS + 1) * (MESH_ROWS + 1)
private const val TWO_PI = (2.0 * PI).toFloat()

/**
 * Renders the user-supplied Afghan flag physically anchored to a stationary metallic flagpole
 * using a zero-allocation hardware-accelerated Canvas bitmap mesh wave deformation.
 *
 * - Reads animation phase strictly in the Canvas draw pass (zero per-frame recompositions).
 * - Pauses automatically when the lifecycle is not resumed.
 * - Respects system reduced-motion accessibility settings.
 * - Preserves exact 2:1 flag proportions and Shahada calligraphy orientation (never mirrored in RTL).
 */
@Composable
fun WavingAfghanFlag(
    contentDescription: String,
    modifier: Modifier = Modifier,
    flagWidth: Dp = 176.dp,
    poleHeight: Dp = 136.dp,
    forceReduceMotion: Boolean? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val systemReduceMotion = remember(context) { isSystemReducedMotionEnabled(context) }
    val reduceMotion = forceReduceMotion ?: systemReduceMotion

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

    val staticPhaseState = remember { mutableFloatStateOf(0.55f) }
    val animatedPhaseState: State<Float> = if (isResumed && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "AfghanFlagBreeze")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = TWO_PI,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2700, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "FlagWavePhase",
        )
    } else {
        staticPhaseState
    }

    val flagBitmap = rememberValidatedBitmap(
        resId = R.drawable.flag_afghanistan,
        targetWidthPx = 632,
        targetHeightPx = 316,
    )

    // Pre-allocate mesh vertex & color buffers once so animation frames make zero heap allocations.
    val verts = remember { FloatArray(VERTEX_COUNT * 2) }
    val colors = remember { IntArray(VERTEX_COUNT) }
    val shadowVerts = remember { FloatArray(VERTEX_COUNT * 2) }
    val shadowColors = remember { IntArray(VERTEX_COUNT) }
    val flagPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    }

    // Force LTR internally so flagpole stays at hoist edge and Shahada calligraphy is never mirrored.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        val totalWidth = flagWidth + 24.dp
        Box(
            modifier = modifier
                .width(totalWidth)
                .height(poleHeight)
                .testTag("waving_afghan_flag")
                .semantics { this.contentDescription = contentDescription },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val poleWidthPx = 5.5.dp.toPx()
                val finialRadiusPx = 5.dp.toPx()
                val poleCenterX = finialRadiusPx + 6.dp.toPx()
                val finialCenterY = finialRadiusPx + 2.dp.toPx()
                val poleTopY = finialCenterY + finialRadiusPx * 0.7f
                val poleBottomY = size.height

                // Preserve 2:1 proportions of the supplied flag asset
                val maxFlagW = (size.width - poleCenterX - 10.dp.toPx()).coerceAtLeast(40f)
                val maxFlagH = (size.height * 0.66f).coerceAtLeast(20f)
                val resolvedFlagW = minOf(maxFlagW, maxFlagH * 2f)
                val resolvedFlagH = resolvedFlagW / 2f

                val flagLeft = poleCenterX + poleWidthPx * 0.30f
                val flagTop = poleTopY + 7.dp.toPx()

                // 1. Subtle soft cast shadow under pole and flag for contrast on bright skies
                drawRoundRect(
                    color = Color(0x26081C44),
                    topLeft = Offset(poleCenterX + 2.dp.toPx(), poleTopY + 2.dp.toPx()),
                    size = Size(poleWidthPx, (poleBottomY - poleTopY).coerceAtLeast(0f)),
                    cornerRadius = CornerRadius(poleWidthPx / 2f, poleWidthPx / 2f),
                )

                // 2. Compute zero-allocation mesh deformation for the waving flag (read state in draw phase only)
                val maxWaveY = resolvedFlagH * if (reduceMotion) 0.035f else 0.085f
                val maxWaveX = resolvedFlagW * if (reduceMotion) 0.01f else 0.035f
                val activePhase = animatedPhaseState.value

                updateFlagMesh(
                    flagLeft = flagLeft,
                    flagTop = flagTop,
                    flagWidth = resolvedFlagW,
                    flagHeight = resolvedFlagH,
                    phaseRad = activePhase,
                    maxWaveY = maxWaveY,
                    maxWaveX = maxWaveX,
                    shadowOffsetX = 3.dp.toPx(),
                    shadowOffsetY = 5.dp.toPx(),
                    verts = verts,
                    colors = colors,
                    shadowVerts = shadowVerts,
                    shadowColors = shadowColors,
                )

                if (flagBitmap != null) {
                    drawIntoCanvas { canvas ->
                        // Soft translucent fabric shadow behind the flag
                        canvas.nativeCanvas.drawBitmapMesh(
                            flagBitmap,
                            MESH_COLS,
                            MESH_ROWS,
                            shadowVerts,
                            0,
                            shadowColors,
                            0,
                            flagPaint,
                        )
                        // Actual supplied Afghan flag bitmap deformed smoothly on the mesh
                        canvas.nativeCanvas.drawBitmapMesh(
                            flagBitmap,
                            MESH_COLS,
                            MESH_ROWS,
                            verts,
                            0,
                            colors,
                            0,
                            flagPaint,
                        )
                    }
                }

                // 3. Draw metallic flagpole shaft anchored visually over hoist edge
                val poleBrush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF475569),
                        Color(0xFFCBD5E1),
                        Color(0xFFFFFFFF),
                        Color(0xFF64748B),
                    ),
                    startX = poleCenterX - poleWidthPx / 2f,
                    endX = poleCenterX + poleWidthPx / 2f,
                )
                drawRoundRect(
                    brush = poleBrush,
                    topLeft = Offset(poleCenterX - poleWidthPx / 2f, poleTopY),
                    size = Size(poleWidthPx, (poleBottomY - poleTopY).coerceAtLeast(0f)),
                    cornerRadius = CornerRadius(poleWidthPx / 2f, poleWidthPx / 2f),
                )

                // Ornamental heritage gold finial collar & metallic sphere at top of flagpole
                drawRoundRect(
                    color = Color(0xFFC89B3C),
                    topLeft = Offset(poleCenterX - poleWidthPx * 0.72f, poleTopY),
                    size = Size(poleWidthPx * 1.44f, 3.5.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFF3C4),
                            Color(0xFFD4A44C),
                            Color(0xFF8C651C),
                        ),
                        center = Offset(poleCenterX - finialRadiusPx * 0.25f, finialCenterY - finialRadiusPx * 0.25f),
                        radius = finialRadiusPx * 1.3f,
                    ),
                    radius = finialRadiusPx,
                    center = Offset(poleCenterX, finialCenterY),
                )

                // Hoist attachment rings clamping flag's top & bottom corners directly to the pole
                val ringWidth = poleWidthPx * 1.55f
                val ringHeight = 3.dp.toPx()
                val topAttachY = flagTop + 2.dp.toPx()
                val bottomAttachY = flagTop + resolvedFlagH - 5.dp.toPx()
                listOf(topAttachY, bottomAttachY).forEach { ringY ->
                    drawRoundRect(
                        color = Color(0xFF334155),
                        topLeft = Offset(poleCenterX - poleWidthPx * 0.65f, ringY),
                        size = Size(ringWidth, ringHeight),
                        cornerRadius = CornerRadius(ringHeight / 2f, ringHeight / 2f),
                    )
                    drawRoundRect(
                        color = Color(0xFFE2E8F0),
                        topLeft = Offset(poleCenterX - poleWidthPx * 0.45f, ringY + 0.5.dp.toPx()),
                        size = Size(ringWidth * 0.65f, ringHeight * 0.5f),
                        cornerRadius = CornerRadius(ringHeight / 2f, ringHeight / 2f),
                    )
                }

                // Subtle bottom fade/collar on pole base
                drawRoundRect(
                    color = Color(0xFF334155),
                    topLeft = Offset(poleCenterX - poleWidthPx * 0.85f, poleBottomY - 4.dp.toPx()),
                    size = Size(poleWidthPx * 1.7f, 4.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
            }
        }
    }
}

internal fun updateFlagMesh(
    flagLeft: Float,
    flagTop: Float,
    flagWidth: Float,
    flagHeight: Float,
    phaseRad: Float,
    maxWaveY: Float,
    maxWaveX: Float,
    shadowOffsetX: Float,
    shadowOffsetY: Float,
    verts: FloatArray,
    colors: IntArray,
    shadowVerts: FloatArray,
    shadowColors: IntArray,
) {
    var vIndex = 0
    for (row in 0..MESH_ROWS) {
        val v = row / MESH_ROWS.toFloat()
        for (col in 0..MESH_COLS) {
            val u = col / MESH_COLS.toFloat()
            // Pin hoist edge (u == 0) firmly to pole; amplitude increases organically toward fly edge
            val envelope = u.pow(1.25f)

            val primaryAngle = u * 1.15f * TWO_PI - phaseRad
            val secondaryAngle = u * 2.10f * TWO_PI - phaseRad * 1.4f + v * 0.9f
            val wave = sin(primaryAngle) + 0.28f * sin(secondaryAngle)

            val dy = envelope * maxWaveY * wave
            val dx = -envelope * maxWaveX * (1f - cos(primaryAngle)) * 0.25f

            val x = flagLeft + u * flagWidth + dx
            val y = flagTop + v * flagHeight + dy

            val coordIdx = vIndex * 2
            verts[coordIdx] = x
            verts[coordIdx + 1] = y

            shadowVerts[coordIdx] = x + shadowOffsetX * (0.25f + 0.75f * u)
            shadowVerts[coordIdx + 1] = y + shadowOffsetY * (0.25f + 0.75f * u)

            // Fabric lighting from wave slope: crisp sunlit crests, soft cool-blue folds
            val slope = cos(primaryAngle) * envelope
            val shade = (0.93f + 0.07f * slope).coerceIn(0.84f, 1.0f)
            val r = (255f * shade).roundToInt().coerceIn(0, 255)
            val g = (255f * shade).roundToInt().coerceIn(0, 255)
            val b = (255f * (shade + (1f - shade) * 0.28f)).roundToInt().coerceIn(0, 255)
            colors[vIndex] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

            // Subtle dark-navy shadow tint
            shadowColors[vIndex] = 0x220D2B64
            vIndex++
        }
    }
}

private fun isSystemReducedMotionEnabled(context: Context): Boolean {
    return try {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1.0f,
        )
        scale <= 0f
    } catch (_: Exception) {
        false
    }
}
