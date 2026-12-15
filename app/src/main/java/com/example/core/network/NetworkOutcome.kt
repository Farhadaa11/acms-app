package com.example.core.network

import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

sealed interface AcmsApiError {
    data class BadRequest(val code: String? = null) : AcmsApiError
    data object Unauthorized : AcmsApiError
    data object Forbidden : AcmsApiError
    data object NotFound : AcmsApiError
    data class Conflict(val code: String? = null) : AcmsApiError
    data class ValidationFailed(val code: String? = null) : AcmsApiError
    data object RateLimited : AcmsApiError
    data object Timeout : AcmsApiError
    data object NetworkUnavailable : AcmsApiError
    data class ServerError(val httpCode: Int) : AcmsApiError
    data object Unknown : AcmsApiError
}

sealed interface ApiCallResult<out T> {
    data class Success<T>(val data: T) : ApiCallResult<T>
    data class Failure(val error: AcmsApiError) : ApiCallResult<Nothing>
}

fun Throwable.toAcmsApiError(): AcmsApiError = when (this) {
    is HttpException -> when (code()) {
        400 -> AcmsApiError.BadRequest()
        401 -> AcmsApiError.Unauthorized
        403 -> AcmsApiError.Forbidden
        404 -> AcmsApiError.NotFound
        409 -> AcmsApiError.Conflict()
        422 -> AcmsApiError.ValidationFailed()
        429 -> AcmsApiError.RateLimited
        in 500..599 -> AcmsApiError.ServerError(code())
        else -> AcmsApiError.Unknown
    }
    is SocketTimeoutException -> AcmsApiError.Timeout
    is IOException -> AcmsApiError.NetworkUnavailable
    else -> AcmsApiError.Unknown
}

suspend inline fun <T> safeApiCall(
    crossinline block: suspend () -> T,
): ApiCallResult<T> {
    return try {
        ApiCallResult.Success(block())
    } catch (throwable: Throwable) {
        ApiCallResult.Failure(throwable.toAcmsApiError())
    }
}
