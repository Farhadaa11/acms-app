package com.example.auth

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.ConnectionSpec
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class LoginRequest(
    @Json(name = "identifier") val identifier: String,
    @Json(name = "password") val password: String,
)

@JsonClass(generateAdapter = true)
data class LoginResponse(
    @Json(name = "access_token") val accessToken: String,
    @Json(name = "expires_in") val expiresInSeconds: Long,
    @Json(name = "citizen_name") val citizenName: String = "",
)

@JsonClass(generateAdapter = true)
data class ForgotPasswordRequest(
    @Json(name = "identifier") val identifier: String,
)

@JsonClass(generateAdapter = true)
data class RegisterRequest(
    @Json(name = "full_name") val fullName: String,
    @Json(name = "document_number") val documentNumber: String,
    @Json(name = "identifier") val identifier: String,
    @Json(name = "password") val password: String,
)

@JsonClass(generateAdapter = true)
data class ApiStatusResponse(
    @Json(name = "status") val status: String = "",
    @Json(name = "message") val message: String = "",
)

interface AuthApiService {
    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): LoginResponse

    @POST("auth/forgot-password")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequest): ApiStatusResponse

    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): ApiStatusResponse
}

/**
 * Builds a strict HTTPS-only Retrofit client using platform TLS trust anchors (no permissive TrustManager).
 * Never logs Authorization headers, passwords, cookies, or credential request bodies.
 */
object NetworkClientFactory {
    fun createAuthApiService(
        baseUrl: String,
        allowLocalhostHttpForTest: Boolean = false,
    ): AuthApiService {
        val isHttps = baseUrl.startsWith("https://", ignoreCase = true)
        val isLoopbackTest = allowLocalhostHttpForTest &&
            (baseUrl.startsWith("http://localhost", ignoreCase = true) ||
                baseUrl.startsWith("http://127.0.0.1", ignoreCase = true))

        require(isHttps || isLoopbackTest) {
            "Cleartext HTTP is prohibited for ACMS authentication endpoints."
        }

        val connectionSpecs = if (isHttps) {
            listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS)
        } else {
            listOf(ConnectionSpec.CLEARTEXT)
        }

        val okHttpClient = OkHttpClient.Builder()
            .connectionSpecs(connectionSpecs)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor(SecurityHeadersInterceptor())
            .build()

        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(AuthApiService::class.java)
    }
}

private class SecurityHeadersInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request().newBuilder()
            .header("Accept", "application/json")
            .header("Cache-Control", "no-store")
            .build()
        return chain.proceed(request)
    }
}
