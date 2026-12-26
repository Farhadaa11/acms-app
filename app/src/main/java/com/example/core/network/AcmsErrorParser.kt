package com.example.core.network

import com.squareup.moshi.Moshi
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * Structured Laravel ACMS API error envelope (`mobile-fa.md` Section 10).
 * Never relies on localized Persian text for program decisions; uses [httpStatus], [code],
 * [blocked], [soft], [locked], and field validation keys in [errors].
 */
data class ApiErrorEnvelope(
    val httpStatus: Int,
    val message: String? = null,
    val errorMessage: String? = null,
    val code: String? = null,
    val errors: Map<String, List<String>> = emptyMap(),
    val errorsList: List<String> = emptyList(),
    val blocked: List<String> = emptyList(),
    val soft: Boolean = false,
    val locked: Boolean = false,
    val resetSteps: List<String> = emptyList(),
    val requestId: String? = null,
    val retryAfterSeconds: Long? = null,
) {
    val normalizedCode: String
        get() = code?.trim()?.uppercase().orEmpty()

    fun firstDisplayMessage(): String? {
        if (errorsList.isNotEmpty()) return errorsList.firstOrNull { it.isNotBlank() }
        val fieldMsg = errors.values.flatten().firstOrNull { it.isNotBlank() }
        if (!fieldMsg.isNullOrBlank()) return fieldMsg
        return message?.takeIf { it.isNotBlank() } ?: errorMessage?.takeIf { it.isNotBlank() }
    }
}

object AcmsErrorParser {
    private val anyAdapter = Moshi.Builder().build().adapter(Any::class.java)

    fun parseHttpException(http: HttpException): ApiErrorEnvelope {
        val status = http.code()
        val response = http.response()
        val headers = response?.headers()
        val headerRequestId = headers?.get("X-Request-Id")?.trim()?.takeIf { it.isNotBlank() }
        val retryAfter = headers?.get("Retry-After")?.trim()?.toLongOrNull()

        val rawBody = runCatching { response?.errorBody()?.string() }.getOrNull()
        return parseJsonBody(
            rawBody = rawBody,
            httpStatus = status,
            headerRequestId = headerRequestId,
            retryAfterSeconds = retryAfter,
        )
    }

    fun parseJsonBody(
        rawBody: String?,
        httpStatus: Int,
        headerRequestId: String? = null,
        retryAfterSeconds: Long? = null,
    ): ApiErrorEnvelope {
        if (rawBody.isNullOrBlank()) {
            return ApiErrorEnvelope(
                httpStatus = httpStatus,
                requestId = headerRequestId,
                retryAfterSeconds = retryAfterSeconds,
            )
        }
        val root = runCatching { anyAdapter.fromJson(rawBody) as? Map<*, *> }.getOrNull()
            ?: return ApiErrorEnvelope(
                httpStatus = httpStatus,
                requestId = headerRequestId,
                retryAfterSeconds = retryAfterSeconds,
            )

        val message = root["message"]?.toString()?.takeIf { it.isNotBlank() }
        var code = root["code"]?.toString()?.takeIf { it.isNotBlank() }
        var errorMessage: String? = null

        when (val rawError = root["error"]) {
            is String -> errorMessage = rawError.takeIf { it.isNotBlank() }
            is Map<*, *> -> {
                if (code.isNullOrBlank()) {
                    code = rawError["code"]?.toString()?.takeIf { it.isNotBlank() }
                }
                errorMessage = rawError["message"]?.toString()?.takeIf { it.isNotBlank() }
                    ?: rawError["error"]?.toString()?.takeIf { it.isNotBlank() }
            }
        }

        val errorsMap = linkedMapOf<String, List<String>>()
        val errorsObj = root["errors"] as? Map<*, *> ?: root["fields"] as? Map<*, *>
        if (errorsObj != null) {
            for ((rawKey, value) in errorsObj) {
                val key = rawKey?.toString()?.takeIf { it.isNotBlank() } ?: continue
                when (value) {
                    is List<*> -> {
                        val list = value.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotEmpty() } }
                        if (list.isNotEmpty()) errorsMap[key] = list
                    }
                    is String -> if (value.isNotBlank()) errorsMap[key] = listOf(value.trim())
                }
            }
        }

        val errorsList = parseStringList(root["errorsList"])
        val blocked = parseStringList(root["blocked"])
        val soft = (root["soft"] as? Boolean) == true
        val locked = (root["locked"] as? Boolean) == true
        val sessionObj = root["session"] as? Map<*, *>
        val resetSteps = parseStringList(sessionObj?.get("steps"))
        val bodyRequestId = root["requestId"]?.toString()?.takeIf { it.isNotBlank() }
            ?: root["request_id"]?.toString()?.takeIf { it.isNotBlank() }

        return ApiErrorEnvelope(
            httpStatus = httpStatus,
            message = message,
            errorMessage = errorMessage,
            code = code,
            errors = errorsMap,
            errorsList = errorsList,
            blocked = blocked,
            soft = soft,
            locked = locked,
            resetSteps = resetSteps,
            requestId = bodyRequestId ?: headerRequestId,
            retryAfterSeconds = retryAfterSeconds,
        )
    }

    private fun parseStringList(raw: Any?): List<String> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotEmpty() } }
    }
}

sealed interface AcmsDomainResult<out T> {
    data class Success<T>(val data: T) : AcmsDomainResult<T>
    data class ApiError(val envelope: ApiErrorEnvelope) : AcmsDomainResult<Nothing>
    data object NetworkUnavailable : AcmsDomainResult<Nothing>
    data object Timeout : AcmsDomainResult<Nothing>
    data object Unconfigured : AcmsDomainResult<Nothing>
    data object UnknownError : AcmsDomainResult<Nothing>
}

suspend inline fun <T> executeDomainCall(
    isConfigured: Boolean = true,
    crossinline block: suspend () -> T,
): AcmsDomainResult<T> {
    if (!isConfigured) return AcmsDomainResult.Unconfigured
    return try {
        AcmsDomainResult.Success(block())
    } catch (http: HttpException) {
        AcmsDomainResult.ApiError(AcmsErrorParser.parseHttpException(http))
    } catch (_: SocketTimeoutException) {
        AcmsDomainResult.Timeout
    } catch (_: IOException) {
        AcmsDomainResult.NetworkUnavailable
    } catch (_: IllegalStateException) {
        AcmsDomainResult.Unconfigured
    } catch (_: Exception) {
        AcmsDomainResult.UnknownError
    }
}
