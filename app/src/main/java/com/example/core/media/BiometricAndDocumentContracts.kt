package com.example.core.media

import java.io.File

/**
 * Authoritative backend document detection & OCR processing states.
 * Android must display only backend-returned states and never decide authenticity locally.
 */
enum class IdentityDocumentProcessingState {
    VALID_IDENTITY_DOCUMENT,
    UNSUPPORTED_DOCUMENT,
    NOT_AN_IDENTITY_DOCUMENT,
    DOCUMENT_TYPE_UNCERTAIN,
    IMAGE_QUALITY_INSUFFICIENT,
    FILE_CORRUPTED,
    PROCESSING_FAILED,
    MANUAL_REVIEW,
}

/**
 * Authoritative backend passport-portrait vs 3x4-photo face verification states.
 */
enum class FaceVerificationState {
    MATCH,
    NO_MATCH,
    MANUAL_REVIEW,
    PROCESSING,
    PROVIDER_UNAVAILABLE,
    INVALID_IMAGE,
}

/**
 * Authoritative backend video liveness states.
 * Upload completion alone never transitions an application to PASSED.
 */
enum class LivenessVerificationState {
    UPLOADED,
    PROCESSING,
    PASSED,
    FAILED,
    MANUAL_REVIEW,
    PROVIDER_UNAVAILABLE,
}

/**
 * Client-side CameraX video recording bounds.
 * Backend remains authoritative and must independently re-validate actual media duration and integrity.
 */
object VideoRecordingPolicy {
    const val MIN_DURATION_SECONDS = 10
    const val MAX_DURATION_SECONDS = 25

    fun isWithinClientDurationBounds(durationSeconds: Int): Boolean =
        durationSeconds in MIN_DURATION_SECONDS..MAX_DURATION_SECONDS

    fun canStopRecording(elapsedSeconds: Int): Boolean =
        elapsedSeconds >= MIN_DURATION_SECONDS

    fun mustAutoStopRecording(elapsedSeconds: Int): Boolean =
        elapsedSeconds >= MAX_DURATION_SECONDS
}

/**
 * Boundary for future CameraX / Gallery capture integration once backend upload DTOs are verified.
 */
interface MediaCaptureGateway {
    fun cleanupTemporaryMedia(file: File?) {
        if (file != null && file.exists()) {
            runCatching { file.delete() }
        }
    }
}
