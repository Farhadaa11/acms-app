package com.example.registration

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import kotlin.math.abs

enum class FaceStage(val apiValue: String, val minClientMs: Long, val minDescriptors: Int, val maxDescriptors: Int) {
    FACE("FACE", minClientMs = 1200L, minDescriptors = 3, maxDescriptors = 6),
    YAW("YAW", minClientMs = 2000L, minDescriptors = 1, maxDescriptors = 3),
    PITCH("PITCH", minClientMs = 2000L, minDescriptors = 1, maxDescriptors = 3),
}

enum class PhotoValidationError {
    UNSUPPORTED_FORMAT,
    FILE_TOO_LARGE,
    DIMENSIONS_TOO_SMALL,
    INVALID_ASPECT_RATIO_3_4,
    DECODE_FAILED,
}

sealed interface PhotoValidationResult {
    data class Valid(
        val mimeType: String,
        val width: Int,
        val height: Int,
        val byteSize: Int,
        val dataUrl: String,
        val rawBytes: ByteArray,
    ) : PhotoValidationResult

    data class Invalid(val error: PhotoValidationError) : PhotoValidationResult
}

data class CameraTelemetrySample(
    val timestampMs: Long,
    val width: Int,
    val height: Int,
    val meanLuminance: Double,
    val edgeSharpness: Double,
)

sealed interface FaceExtractionResult {
    data class Ready(
        val descriptors: List<List<Double>>,
        val frames: List<List<Double>>,
        val clientMs: Long,
        val multiFaceCount: Int,
        val prompts: List<FacePromptDto>? = null,
    ) : FaceExtractionResult

    data class PhotoDescriptorReady(
        val descriptor: List<Double>,
    ) : FaceExtractionResult

    data class BlockedByExternalProvider(
        val reasonCode: String = "BLOCKED_BY_EXTERNAL_PROVIDER",
    ) : FaceExtractionResult
}

/**
 * External 128-d face descriptor & 11-feature liveness vector extraction boundary.
 * Never fabricates 128-d vectors or liveness frames without a real compatible embedding model.
 */
interface FaceDescriptorExtractor {
    suspend fun extractLiveStage(
        stage: FaceStage,
        cameraLabel: String,
        samples: List<CameraTelemetrySample>,
        assignedPrompts: List<String>,
    ): FaceExtractionResult

    suspend fun extractPhotoDescriptor(photoBytes: ByteArray): FaceExtractionResult

    suspend fun extractDocumentDescriptor(documentBytes: ByteArray): FaceExtractionResult
}

class UnconfiguredFaceDescriptorExtractor : FaceDescriptorExtractor {
    override suspend fun extractLiveStage(
        stage: FaceStage,
        cameraLabel: String,
        samples: List<CameraTelemetrySample>,
        assignedPrompts: List<String>,
    ): FaceExtractionResult = FaceExtractionResult.BlockedByExternalProvider()

    override suspend fun extractPhotoDescriptor(photoBytes: ByteArray): FaceExtractionResult =
        FaceExtractionResult.BlockedByExternalProvider()

    override suspend fun extractDocumentDescriptor(documentBytes: ByteArray): FaceExtractionResult =
        FaceExtractionResult.BlockedByExternalProvider()
}

/**
 * Validates biometric portrait photos per `mobile-fa.md` Section 4:
 * - JPEG or PNG only (verified by magic bytes, not extension)
 * - Binary size <= 1,500,000 bytes before Base64
 * - Minimum 450 x 600 px
 * - Aspect ratio 3:4 (width/height ~ 0.75 +/- 0.03)
 */
object RegistrationPhotoValidator {
    const val MAX_BINARY_BYTES = 1_500_000
    const val MIN_WIDTH_PX = 450
    const val MIN_HEIGHT_PX = 600
    const val TARGET_ASPECT_RATIO = 0.75 // 3:4
    const val ASPECT_TOLERANCE = 0.03

    fun detectImageMime(bytes: ByteArray): String? {
        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        ) {
            return "image/jpeg"
        }
        if (bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte() &&
            bytes[4] == 0x0D.toByte() &&
            bytes[5] == 0x0A.toByte() &&
            bytes[6] == 0x1A.toByte() &&
            bytes[7] == 0x0A.toByte()
        ) {
            return "image/png"
        }
        return null
    }

    /**
     * Validates raw bytes given explicitly measured [width] and [height].
     * Pure JVM safe (does not require BitmapFactory in unit tests).
     */
    fun validateBytesWithDimensions(
        bytes: ByteArray,
        width: Int,
        height: Int,
    ): PhotoValidationResult {
        val mime = detectImageMime(bytes)
            ?: return PhotoValidationResult.Invalid(PhotoValidationError.UNSUPPORTED_FORMAT)
        if (bytes.isEmpty() || bytes.size > MAX_BINARY_BYTES || width.toLong()*height > 16_000_000L) {
            return PhotoValidationResult.Invalid(PhotoValidationError.FILE_TOO_LARGE)
        }
        if (width < MIN_WIDTH_PX || height < MIN_HEIGHT_PX) {
            return PhotoValidationResult.Invalid(PhotoValidationError.DIMENSIONS_TOO_SMALL)
        }
        val ratio = width.toDouble() / height.toDouble()
        if (abs(ratio - TARGET_ASPECT_RATIO) > ASPECT_TOLERANCE) {
            return PhotoValidationResult.Invalid(PhotoValidationError.INVALID_ASPECT_RATIO_3_4)
        }
        val dataUrl = "data:$mime;base64,${encodeBase64(bytes)}"
        return PhotoValidationResult.Valid(
            mimeType = mime,
            width = width,
            height = height,
            byteSize = bytes.size,
            dataUrl = dataUrl,
            rawBytes = bytes,
        )
    }

    fun validateAndroidUri(context: Context, uri: Uri): PhotoValidationResult {
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val buffer = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = stream.read(chunk)
                    if (read == -1) break
                    total += read
                    if (total > MAX_BINARY_BYTES) {
                        return PhotoValidationResult.Invalid(PhotoValidationError.FILE_TOO_LARGE)
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            }
        }.getOrNull() ?: return PhotoValidationResult.Invalid(PhotoValidationError.DECODE_FAILED)

        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            return PhotoValidationResult.Invalid(PhotoValidationError.DECODE_FAILED)
        }
        return validateBytesWithDimensions(bytes, options.outWidth, options.outHeight)
    }

    fun encodeBase64(bytes: ByteArray): String {
        val table = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val out = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else 0
            out.append(table[b0 ushr 2])
            out.append(table[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            out.append(if (i + 1 < bytes.size) table[((b1 and 0x0F) shl 2) or (b2 ushr 6)] else '=')
            out.append(if (i + 2 < bytes.size) table[b2 and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }
}
