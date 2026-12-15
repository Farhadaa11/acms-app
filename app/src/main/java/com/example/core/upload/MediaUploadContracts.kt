package com.example.core.upload

import java.io.File

sealed interface MediaUploadState {
    data object Idle : MediaUploadState
    data object Preparing : MediaUploadState
    data class Uploading(val bytesSent: Long, val totalBytes: Long) : MediaUploadState
    data object UploadedPendingServerVerification : MediaUploadState
    data class RetryScheduled(val attempt: Int, val maxAttempts: Int) : MediaUploadState
    data class Failed(val reasonCode: String? = null) : MediaUploadState
}

data class MediaUploadDescriptor(
    val applicationId: String,
    val mediaKind: String,
    val localFile: File,
    val idempotencyKey: String,
)

/**
 * WorkManager-compatible upload gateway boundary.
 * Actual multipart/chunked implementation remains blocked until backend upload endpoint & field names are provided.
 */
interface ResumableMediaUploadGateway {
    suspend fun enqueueUpload(descriptor: MediaUploadDescriptor): MediaUploadState
    suspend fun cancelUpload(idempotencyKey: String)
}
