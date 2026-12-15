package com.example.data.repository

import com.example.core.network.ApiErrorHandler
import com.example.core.network.NetworkResult
import com.example.data.model.MobileHealthResponse
import com.example.data.remote.AcmsApiService

sealed interface MobileHealthStatus {
    data object Idle : MobileHealthStatus
    data object Checking : MobileHealthStatus
    data object Healthy : MobileHealthStatus
    data object Degraded : MobileHealthStatus
    data object Unconfigured : MobileHealthStatus
    data object NetworkUnavailable : MobileHealthStatus
    data object ServerUnavailable : MobileHealthStatus
}

class SystemHealthRepository(
    private val acmsApiService: AcmsApiService,
    private val isBackendConfigured: Boolean = true,
) {
    suspend fun checkMobileHealth(): MobileHealthStatus {
        if (!isBackendConfigured) {
            return MobileHealthStatus.Unconfigured
        }
        return when (val result = ApiErrorHandler.execute { acmsApiService.getMobileHealth() }) {
            is NetworkResult.Success<MobileHealthResponse> -> {
                if (result.data.ok) MobileHealthStatus.Healthy else MobileHealthStatus.Degraded
            }
            NetworkResult.Failure.UnconfiguredError -> MobileHealthStatus.Unconfigured
            NetworkResult.Failure.NetworkError,
            NetworkResult.Failure.TimeoutError -> MobileHealthStatus.NetworkUnavailable
            is NetworkResult.Failure.HttpError,
            NetworkResult.Failure.UnknownError -> MobileHealthStatus.ServerUnavailable
        }
    }
}
