package com.example.ui.billing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.billing.OfficialFormConstraints

/**
 * Interactive 400:160 aspect-ratio handwritten signature canvas enforcing ACMS stroke caps
 * (`max 40 strokes`, `max 600 points per stroke`) while passing captured strokes up for
 * normalization to `400x160` server coordinates.
 */
@Composable
fun SignatureCanvas(
    strokes: List<List<Pair<Float, Float>>>,
    enabled: Boolean,
    onStrokesChanged: (List<List<Pair<Float, Float>>>, Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var canvasWidth by remember { mutableStateOf(400f) }
    var canvasHeight by remember { mutableStateOf(160f) }
    var activeStroke by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    val inkColor = MaterialTheme.colorScheme.onSurface
    val surfaceColor = MaterialTheme.colorScheme.surface

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(OfficialFormConstraints.SIGNATURE_WIDTH / OfficialFormConstraints.SIGNATURE_HEIGHT)
            .testTag("official_signature_canvas"),
        shape = RoundedCornerShape(12.dp),
        color = surfaceColor,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .onSizeChanged { size ->
                    canvasWidth = size.width.toFloat().coerceAtLeast(1f)
                    canvasHeight = size.height.toFloat().coerceAtLeast(1f)
                }
                .pointerInput(enabled, strokes) {
                    if (!enabled) return@pointerInput
                    detectDragGestures(
                        onDragStart = { start ->
                            if (strokes.size < OfficialFormConstraints.MAX_STROKES) {
                                activeStroke = listOf(start.x to start.y)
                            }
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            if (activeStroke.size < OfficialFormConstraints.MAX_POINTS_PER_STROKE &&
                                strokes.size < OfficialFormConstraints.MAX_STROKES
                            ) {
                                val pos = change.position
                                activeStroke = activeStroke + (pos.x.coerceIn(0f, canvasWidth) to pos.y.coerceIn(0f, canvasHeight))
                            }
                        },
                        onDragEnd = {
                            if (activeStroke.isNotEmpty() && strokes.size < OfficialFormConstraints.MAX_STROKES) {
                                onStrokesChanged(strokes + listOf(activeStroke), canvasWidth, canvasHeight)
                            }
                            activeStroke = emptyList()
                        },
                        onDragCancel = {
                            activeStroke = emptyList()
                        },
                    )
                },
        ) {
            // Subtle baseline guide
            drawLine(
                color = Color.LightGray,
                start = Offset(24f, size.height * 0.78f),
                end = Offset(size.width - 24f, size.height * 0.78f),
                strokeWidth = 1.5f,
            )

            val allStrokes = if (activeStroke.isNotEmpty()) strokes + listOf(activeStroke) else strokes
            for (stroke in allStrokes) {
                if (stroke.isEmpty()) continue
                val path = Path().apply {
                    moveTo(stroke.first().first, stroke.first().second)
                    for (i in 1 until stroke.size) {
                        lineTo(stroke[i].first, stroke[i].second)
                    }
                }
                drawPath(
                    path = path,
                    color = inkColor,
                    style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
    }
}
