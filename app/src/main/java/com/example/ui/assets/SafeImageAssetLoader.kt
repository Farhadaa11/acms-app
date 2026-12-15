package com.example.ui.assets

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.io.InputStream

sealed interface AssetDecodeResult {
    data class Success(val bitmap: Bitmap) : AssetDecodeResult
    data class Failure(val reason: String) : AssetDecodeResult
}

/**
 * Safely validates and decodes image assets with bounded dimensions and MIME type allowlisting
 * to prevent OOMs, excessive memory usage, or malformed-asset crashes.
 */
object SafeImageAssetLoader {
    const val MAX_IMAGE_DIMENSION_PX = 2048
    const val MAX_RAW_STREAM_BYTES = 8 * 1024 * 1024 // 8 MB cap

    private val ALLOWED_MIME_TYPES = setOf(
        "image/png",
        "image/jpeg",
        "image/webp",
    )

    @SuppressLint("ResourceType")
    fun decodeDrawableSafely(
        context: Context,
        @DrawableRes resId: Int,
        targetWidthPx: Int = 1080,
        targetHeightPx: Int = 1080,
    ): AssetDecodeResult {
        return try {
            val streamResult = decodeStreamSafely(
                inputProvider = { context.resources.openRawResource(resId) },
                targetWidthPx = targetWidthPx,
                targetHeightPx = targetHeightPx,
            )
            if (streamResult is AssetDecodeResult.Success) {
                return streamResult
            }

            // Fallback to BitmapFactory.decodeResource for XML/vector-backed drawables if needed
            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeResource(context.resources, resId, boundsOptions)
            val validationError = validateBounds(boundsOptions)
            if (validationError != null) {
                return AssetDecodeResult.Failure(validationError)
            }
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(
                    rawWidth = boundsOptions.outWidth,
                    rawHeight = boundsOptions.outHeight,
                    reqWidth = targetWidthPx.coerceAtLeast(64),
                    reqHeight = targetHeightPx.coerceAtLeast(64),
                )
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inMutable = false
            }
            val bitmap = BitmapFactory.decodeResource(context.resources, resId, decodeOptions)
                ?: return AssetDecodeResult.Failure("Failed to decode drawable bitmap")
            AssetDecodeResult.Success(bitmap)
        } catch (oom: OutOfMemoryError) {
            AssetDecodeResult.Failure("Image exceeds available memory budget")
        } catch (ex: Exception) {
            AssetDecodeResult.Failure("Invalid image parameters")
        }
    }

    fun decodeStreamSafely(
        inputProvider: () -> InputStream?,
        targetWidthPx: Int = 1080,
        targetHeightPx: Int = 1080,
    ): AssetDecodeResult {
        return try {
            val bytes = inputProvider()?.use { stream ->
                val buffer = ByteArray(8192)
                val out = java.io.ByteArrayOutputStream()
                var total = 0
                while (true) {
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_RAW_STREAM_BYTES) {
                        return AssetDecodeResult.Failure("Image exceeds maximum allowed byte size")
                    }
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            } ?: return AssetDecodeResult.Failure("Image stream unavailable")

            decodeBytesSafely(bytes, targetWidthPx, targetHeightPx)
        } catch (ex: Exception) {
            AssetDecodeResult.Failure("Unable to read image stream")
        }
    }

    fun decodeBytesSafely(
        bytes: ByteArray,
        targetWidthPx: Int = 1080,
        targetHeightPx: Int = 1080,
    ): AssetDecodeResult {
        if (bytes.isEmpty() || bytes.size > MAX_RAW_STREAM_BYTES) {
            return AssetDecodeResult.Failure("Image byte payload is empty or exceeds size limit")
        }
        if (!hasValidImageSignature(bytes)) {
            return AssetDecodeResult.Failure("Unsupported or malformed image header")
        }
        return try {
            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOptions)

            val validationError = validateBounds(boundsOptions)
            if (validationError != null) {
                return AssetDecodeResult.Failure(validationError)
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(
                    rawWidth = boundsOptions.outWidth,
                    rawHeight = boundsOptions.outHeight,
                    reqWidth = targetWidthPx.coerceAtLeast(64),
                    reqHeight = targetHeightPx.coerceAtLeast(64),
                )
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
                ?: return AssetDecodeResult.Failure("Corrupted or unsupported image data")

            AssetDecodeResult.Success(bitmap)
        } catch (oom: OutOfMemoryError) {
            AssetDecodeResult.Failure("Image exceeds available memory budget")
        } catch (ex: IllegalArgumentException) {
            AssetDecodeResult.Failure("Invalid image bytes")
        }
    }

    internal fun hasValidImageSignature(bytes: ByteArray): Boolean {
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
            return true // PNG
        }
        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        ) {
            return true // JPEG
        }
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        ) {
            return true // WebP
        }
        return false
    }

    internal fun validateBounds(options: BitmapFactory.Options): String? {
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            return "Invalid or malformed image dimensions"
        }
        if (options.outWidth > MAX_IMAGE_DIMENSION_PX || options.outHeight > MAX_IMAGE_DIMENSION_PX) {
            return "Image dimensions exceed maximum safe limit ($MAX_IMAGE_DIMENSION_PX px)"
        }
        val mime = options.outMimeType
        if (mime != null && mime.lowercase() !in ALLOWED_MIME_TYPES) {
            return "Unsupported image format: $mime"
        }
        return null
    }

    internal fun calculateInSampleSize(
        rawWidth: Int,
        rawHeight: Int,
        reqWidth: Int,
        reqHeight: Int,
    ): Int {
        var inSampleSize = 1
        if (rawHeight > reqHeight || rawWidth > reqWidth) {
            val halfHeight = rawHeight / 2
            val halfWidth = rawWidth / 2
            while ((halfHeight / inSampleSize) >= reqHeight &&
                (halfWidth / inSampleSize) >= reqWidth
            ) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}

@Composable
fun rememberValidatedBitmap(
    @DrawableRes resId: Int,
    targetWidthPx: Int = 1080,
    targetHeightPx: Int = 1080,
): Bitmap? {
    val context = LocalContext.current
    return remember(resId, targetWidthPx, targetHeightPx) {
        when (val result = SafeImageAssetLoader.decodeDrawableSafely(context, resId, targetWidthPx, targetHeightPx)) {
            is AssetDecodeResult.Success -> result.bitmap
            is AssetDecodeResult.Failure -> null
        }
    }
}
