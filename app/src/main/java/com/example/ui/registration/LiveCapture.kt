package com.example.ui.registration

import android.graphics.Bitmap
import android.graphics.Color
import com.example.registration.*
import kotlin.math.*

// One instance per server stage, confined to the CameraX analyzer thread.
internal class LiveCapture(
    private val engine: NativeFace,
    private val stage: FaceStage,
    steps: List<String>,
) {
    private val frames = mutableListOf<List<Double>>()
    private val vectors = mutableListOf<List<Double>>()
    private var previous: IntArray? = null
    private var start = -1L
    private var lastVector = -1000L
    private val movement = HeadMovement(stage, steps)
    var hint = "center"
        private set

    private fun reset(reason: String): FaceExtractionResult.Ready? {
        hint = reason
        previous = null
        start = -1
        lastVector = -1000
        frames.clear()
        vectors.clear()
        movement.clear()
        return null
    }

    fun sample(image: Bitmap, now: Long): FaceExtractionResult.Ready? {
        val face = engine.single(image) ?: return reset("single")
        if (start < 0) start = now
        val t = now - start
        if (
            t > 45000 || frames.size >= 699 || frames.lastOrNull()?.let { t - it[0] > 1500 } == true
        )
            return reset("center")
        val p = face.points
        val eyes = (p[36].y + p[39].y + p[42].y + p[45].y) / 4
        val yaw = (p[30].x - p[0].x) / (p[16].x - p[0].x)
        val pitch = (p[30].y - eyes) / (p[8].y - eyes)
        val roll = Math.toDegrees(atan2(p[45].y - p[36].y, p[45].x - p[36].x))
        val mouth = (61..63).sumOf { p[it].distance(p[128 - it]) } / (3 * p[60].distance(p[64]))
        val width = face.bounds.width().toDouble() / image.width
        val row = listOf(t.toDouble(), yaw, pitch, roll, width, mouth) + metrics(image, face)
        if (!row.all { it.isFinite() }) return reset("center")
        val neutral = stage == FaceStage.FACE
        if (neutral || frames.size < 6) {
            if (abs(roll) > 15 || abs(yaw - .5) > .12) return reset("center")
            if (width !in 0.22..0.75) return reset(if (width < .22) "closer" else "away")
            if (row[6] !in 45.0..215.0 || row[7] < 1.2) return reset("light")
        }
        if (vectors.size < stage.minDescriptors && t - lastVector >= 420) {
            vectors.add(engine.describe(image, face))
            lastVector = t
        }
        frames.add(row)
        hint = if (neutral) "center" else movement.update(t, yaw, pitch)
        if (hint == "restart") return reset("slow")
        if (!neutral && hint != "done") return null
        if (frames.size < 8 || t < stage.minClientMs || vectors.size < stage.minDescriptors)
            return null
        return FaceExtractionResult.Ready(
            vectors.toList(),
            frames.toList(),
            t,
            0,
            movement.prompts.toList(),
        )
    }

    private fun metrics(image: Bitmap, face: Detected): List<Double> {
        val b = face.bounds
        val x0 = floor(b.left * 64 / image.width).toInt()
        val x1 = ceil(b.right * 64 / image.width).toInt().coerceAtMost(64)
        val y0 = floor(b.top * 48 / image.height).toInt()
        val y1 = ceil(b.bottom * 48 / image.height).toInt().coerceAtMost(48)
        val g = IntArray(64 * 48)
        val small = Bitmap.createScaledBitmap(image, 64, 48, true)
        small.getPixels(g, 0, 64, 0, 0, 64, 48)
        if (small !== image) small.recycle()
        g.forEachIndexed { i, c ->
            g[i] = (.299 * Color.red(c) + .587 * Color.green(c) + .114 * Color.blue(c)).roundToInt()
        }
        var sharp = 0.0
        var fd = 0.0
        var bg = 0.0
        val prev = previous
        for (i in g.indices) {
            val x = i % 64
            val y = i / 64
            val delta = if (prev == null) 0 else abs(g[i] - prev[i])
            if (x in x0 until x1 && y in y0 until y1) {
                fd += delta
                if (x + 1 < x1 && y + 1 < y1) sharp += abs(g[i] - g[i + 1]) + abs(g[i] - g[i + 64])
            } else bg += delta
        }
        previous = g
        val area = (x1 - x0) * (y1 - y0)
        return listOf(
            g.average(),
            sharp / max(1, 2 * (x1 - x0 - 1) * (y1 - y0 - 1)),
            if (prev == null) 9.0 else (fd + bg) / g.size,
            bg / max(1, g.size - area),
            fd / max(1, area),
        )
    }
}

internal class HeadMovement(private val stage: FaceStage, private val steps: List<String>) {
    val prompts = mutableListOf<FacePromptDto>()
    private val base = mutableListOf<Double>()
    private var returning = false
    private var held = 0
    private var finished = false

    fun clear() {
        prompts.clear()
        base.clear()
        returning = false
        held = 0
        finished = false
    }

    fun update(t: Long, yaw: Double, pitch: Double): String {
        if (finished) return "done"
        val horizontal = stage == FaceStage.YAW
        val v = if (horizontal) yaw else pitch
        if (base.size < 6) {
            base.add(v)
            if (base.size < 6) return "center"
            base.sort()
            if (steps.size != 2 || base.last() - base.first() > (if (horizontal) .06 else .09))
                return "restart"
            prompts.add(FacePromptDto(steps.first(), t))
            return steps.first()
        }
        val current = prompts.last()
        val elapsed = t - current.t
        val delta =
            (v - (base[2] + base[3]) / 2) *
                if (current.step in listOf("TURN_LEFT", "LOOK_DOWN")) 1 else -1
        if (elapsed > 12000) return "restart"
        val threshold = if (horizontal) .09 else .05
        if (!returning && (delta < -threshold || (elapsed < 150 && delta >= threshold)))
            return "restart"
        val reached =
            if (returning) abs(delta) < (if (horizontal) .04 else .03) else delta >= threshold
        held = if (reached) held + 1 else 0
        if (held < 3) return if (returning) "center" else current.step
        held = 0
        returning = !returning
        if (returning) return "center"
        if (prompts.size == 2) {
            finished = true
            return "done"
        }
        prompts.add(FacePromptDto(steps.last(), t))
        return steps.last()
    }
}
