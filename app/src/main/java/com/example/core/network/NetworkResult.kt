package com.example.core.network

import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

sealed interface NetworkResult<out T> {
    data class Success<T>(val data: T) : NetworkResult<T>

    sealed interface Failure : NetworkResult<Nothing> {
        data class HttpError(val code: Int, val apiError: AcmsApiError) : Failure
        data object TimeoutError : Failure
        data object NetworkError : Failure
        data object UnconfiguredError : Failure
        data object UnknownError : Failure
    }
}

/**
 * Centralized error mapper converting network/HTTP exceptions into sanitized [NetworkResult.Failure]
 * without leaking server hostnames, raw payloads, or stack traces to the UI.
 */
object ApiErrorHandler {
    fun handle(throwable: Throwable): NetworkResult.Failure = when (throwable) {
        is IllegalStateException -> NetworkResult.Failure.UnconfiguredError
        is HttpException -> NetworkResult.Failure.HttpError(
            code = throwable.code(),
            apiError = throwable.toAcmsApiError(),
        )
        is SocketTimeoutException -> NetworkResult.Failure.TimeoutError
        is IOException -> NetworkResult.Failure.NetworkError
        else -> NetworkResult.Failure.UnknownError
    }

    suspend inline fun <T> execute(
        crossinline block: suspend () -> T,
    ): NetworkResult<T> {
        return try {
            NetworkResult.Success(block())
        } catch (throwable: Throwable) {
            handle(throwable)
        }
    }
}
