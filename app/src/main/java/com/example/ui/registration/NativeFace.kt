package com.example.ui.registration

import ai.onnxruntime.*
import android.content.Context
import android.graphics.*
import android.media.ExifInterface
import com.example.registration.*
import java.nio.FloatBuffer
import kotlin.math.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class Point2(val x: Double, val y: Double) {
    fun distance(p: Point2) = hypot(x - p.x, y - p.y)
}

internal data class Detected(val bounds: RectF, val points: List<Point2>)

// Sessions share only immutable weights. No image or face vector is cached here.
internal class NativeFace private constructor(context: Context) : FaceDescriptorExtractor {
    companion object {
        private var instance: NativeFace? = null

        @Synchronized
        fun shared(context: Context): NativeFace =
            instance ?: NativeFace(context.applicationContext).also { instance = it }
    }

    private val assets = context.applicationContext.assets
    private val env by lazy { OrtEnvironment.getEnvironment() }

    private fun model(name: String) = lazy {
        OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(2)
            env.createSession(assets.open("face/$name.onnx").use { it.readBytes() }, options)
        }
    }

    private val detector by model("detector")
    private val landmarks by model("points")
    private val recognizer by model("descriptor")

    private fun run(
        net: OrtSession,
        image: Bitmap,
        n: Int,
        x: Float,
        y: Float,
        side: Float,
        detect: Boolean = false,
    ): FloatArray {
        val bitmap = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(Color.BLACK)
            scale(n / side, n / side)
            drawBitmap(image, -x, -y, Paint(Paint.FILTER_BITMAP_FLAG))
        }
        val count = n * n
        val pixels = IntArray(count)
        bitmap.getPixels(pixels, 0, n, 0, 0, n, n)
        bitmap.recycle()
        val mean =
            if (detect) floatArrayOf(117.001f, 114.697f, 97.404f)
            else floatArrayOf(122.782f, 117.001f, 104.298f)
        val data = FloatArray(count * 3)
        pixels.forEachIndexed { i, c ->
            data[i] = (Color.red(c) - mean[0]) / 255
            data[i + count] = (Color.green(c) - mean[1]) / 255
            data[i + 2 * count] = (Color.blue(c) - mean[2]) / 255
        }
        return OnnxTensor.createTensor(
                env,
                FloatBuffer.wrap(data),
                longArrayOf(1, 3, n.toLong(), n.toLong()),
            )
            .use { input ->
                net.run(mapOf("rgb" to input)).use {
                    val buf = (it[0] as OnnxTensor).floatBuffer
                    FloatArray(buf.remaining()).also { a -> buf.get(a) }
                }
            }
    }

    private val anchors =
        floatArrayOf(
            1.603231f,
            2.094468f,
            6.041143f,
            7.080126f,
            2.882459f,
            3.518061f,
            4.266906f,
            5.178857f,
            9.041765f,
            10.66308f,
        )

    fun single(image: Bitmap, n: Int = 320): Detected? {
        val side = max(image.width, image.height).toFloat()
        val out = run(detector, image, n, 0f, 0f, side, true)
        val grid = n / 32
        val cell = side / grid
        val boxes = mutableListOf<Pair<Float, RectF>>()
        fun sigmoid(v: Float) = 1f / (1f + exp(-v))
        for (i in 0 until grid * grid) for (a in 0..4) {
            fun v(k: Int) = out[(5 * a + k) * grid * grid + i]
            val score = sigmoid(v(4))
            if (score < .4f) continue
            val cx = (i % grid + sigmoid(v(0))) * cell
            val cy = (i / grid + sigmoid(v(1))) * cell
            val w = exp(v(2)) * anchors[2 * a] * cell / 2
            val h = exp(v(3)) * anchors[2 * a + 1] * cell / 2
            val box = RectF(cx - w, cy - h, cx + w, cy + h)
            if (box.intersect(0f, 0f, image.width.toFloat(), image.height.toFloat()))
                boxes.add(score to box)
        }
        val b = boxes.maxByOrNull { it.first }?.second ?: return null
        fun RectF.area() = width() * height()
        for ((_, other) in boxes) {
            val overlap = RectF()
            if (
                !overlap.setIntersect(b, other) ||
                    overlap.area() / (b.area() + other.area() - overlap.area()) <= .4f
            )
                return null
        }
        val size = max(b.width(), b.height())
        val left = b.centerX() - size / 2
        val top = b.centerY() - size / 2
        val crop =
            Bitmap.createBitmap(
                image,
                b.left.toInt(),
                b.top.toInt(),
                max(1, b.width().toInt()),
                max(1, b.height().toInt()),
            )
        val p = run(landmarks, crop, 112, left - b.left, top - b.top, size)
        if (crop !== image) crop.recycle()
        return Detected(
            b,
            List(68) {
                Point2(left + p[2 * it].toDouble() * size, top + p[2 * it + 1].toDouble() * size)
            },
        )
    }

    fun describe(image: Bitmap, face: Detected): List<Double> {
        fun center(range: IntRange) =
            Point2(
                range.map { face.points[it].x }.average(),
                range.map { face.points[it].y }.average(),
            )
        val l = center(36..41)
        val r = center(42..47)
        val m = center(48..67)
        val size = floor((l.distance(m) + r.distance(m)) / .9)
        require(size > 1)
        val x = floor(max(0.0, (l.x + r.x + m.x) / 3 - .5 * size))
        val y = floor(max(0.0, (l.y + r.y + m.y) / 3 - .43 * size))
        return run(recognizer, image, 150, x.toFloat(), y.toFloat(), size.toFloat()).map {
            it.toDouble()
        }
    }

    private suspend fun photo(bytes: ByteArray): FaceExtractionResult =
        withContext(Dispatchers.Default) {
            try {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                while (
                    max(opts.outWidth, opts.outHeight) / opts.inSampleSize.coerceAtLeast(1) > 2048
                ) opts.inSampleSize = opts.inSampleSize.coerceAtLeast(1) * 2
                opts.inJustDecodeBounds = false
                val raw = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts))
                val orientation =
                    ExifInterface(bytes.inputStream())
                        .getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)
                val rotated =
                    raw.rotate(
                        when (orientation) {
                            3,
                            4 -> 180
                            5,
                            6 -> 90
                            7,
                            8 -> 270
                            else -> 0
                        },
                        orientation in listOf(2, 4, 5, 7),
                    )
                val face =
                    single(rotated, 512)
                        ?: return@withContext FaceExtractionResult.BlockedByExternalProvider(
                            "one_face"
                        )
                FaceExtractionResult.PhotoDescriptorReady(describe(rotated, face))
            } catch (_: Exception) {
                FaceExtractionResult.BlockedByExternalProvider("photo_error")
            }
        }

    override suspend fun extractPhotoDescriptor(photoBytes: ByteArray) = photo(photoBytes)

    override suspend fun extractDocumentDescriptor(documentBytes: ByteArray) = photo(documentBytes)

    // Scalar telemetry alone can never stand in for camera evidence.
    override suspend fun extractLiveStage(
        stage: FaceStage,
        cameraLabel: String,
        samples: List<CameraTelemetrySample>,
        assignedPrompts: List<String>,
    ) = FaceExtractionResult.BlockedByExternalProvider("camera_required")
}

internal fun Bitmap.rotate(degrees: Int, flip: Boolean = false): Bitmap =
    if (degrees == 0 && !flip) this
    else
        Bitmap.createBitmap(
            this,
            0,
            0,
            width,
            height,
            Matrix().apply {
                if (flip) setScale(-1f, 1f)
                postRotate(degrees.toFloat())
            },
            true,
        )
