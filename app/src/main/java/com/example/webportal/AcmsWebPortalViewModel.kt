package com.example.webportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.localization.AcmsLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class WebBlockKind {
    STAFF_OR_ADMIN_ROUTE,
    DISALLOWED_PATH,
    INSECURE_HTTP,
    SSL_ERROR,
}

data class WebPortalUiState(
    val language: AcmsLanguage = AcmsLanguage.DARI,
    val config: WebPortalConfig = WebPortalConfigFactory.create(),
    val currentUrl: String = "",
    val pageTitle: String = "",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val isNetworkConnected: Boolean = true,
    val loadErrorOccurred: Boolean = false,
    val httpErrorCode: Int? = null,
    val blockKind: WebBlockKind? = null,
    val blockedUrl: String? = null,
    val pendingExternalUrl: String? = null,
    val statusBannerMessage: String? = null,
    val reloadNonce: Int = 0,
    val homeResetNonce: Int = 0,
) {
    val showOfflineOverlay: Boolean
        get() = !isNetworkConnected || loadErrorOccurred
}

class AcmsWebPortalViewModel(
    initialConfig: WebPortalConfig = WebPortalConfigFactory.create(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        WebPortalUiState(
            config = initialConfig,
            currentUrl = initialConfig.entryUrl,
        ),
    )
    val uiState: StateFlow<WebPortalUiState> = _uiState.asStateFlow()

    fun setLanguage(language: AcmsLanguage) {
        _uiState.update { it.copy(language = language) }
    }

    fun onNetworkConnectivityChanged(isConnected: Boolean) {
        _uiState.update { state ->
            val recovered = !state.isNetworkConnected && isConnected
            state.copy(
                isNetworkConnected = isConnected,
                loadErrorOccurred = if (recovered) false else state.loadErrorOccurred,
                reloadNonce = if (recovered && state.loadErrorOccurred) state.reloadNonce + 1 else state.reloadNonce,
            )
        }
    }

    fun onPageStarted(url: String, canGoBack: Boolean) {
        _uiState.update {
            it.copy(
                currentUrl = url,
                isLoading = true,
                progress = 10,
                canGoBack = canGoBack,
                loadErrorOccurred = false,
                httpErrorCode = null,
            )
        }
    }

    fun onProgressChanged(progress: Int) {
        _uiState.update {
            it.copy(
                progress = progress.coerceIn(0, 100),
                isLoading = progress < 100,
            )
        }
    }

    fun onPageFinished(url: String, title: String?, canGoBack: Boolean) {
        _uiState.update {
            it.copy(
                currentUrl = url,
                pageTitle = title?.takeIf { t -> t.isNotBlank() } ?: it.pageTitle,
                isLoading = false,
                progress = 100,
                canGoBack = canGoBack,
            )
        }
    }

    fun onHistoryUpdated(canGoBack: Boolean) {
        _uiState.update { it.copy(canGoBack = canGoBack) }
    }

    fun onMainFrameNetworkError() {
        _uiState.update {
            it.copy(
                isLoading = false,
                loadErrorOccurred = true,
            )
        }
    }

    fun onMainFrameHttpError(statusCode: Int) {
        _uiState.update {
            it.copy(
                isLoading = false,
                httpErrorCode = statusCode,
            )
        }
    }

    fun onNavigationBlocked(kind: WebBlockKind, url: String) {
        _uiState.update {
            it.copy(
                isLoading = false,
                blockKind = kind,
                blockedUrl = url,
            )
        }
    }

    fun onExternalUrlRequested(url: String) {
        _uiState.update { it.copy(pendingExternalUrl = url) }
    }

    fun dismissExternalUrl() {
        _uiState.update { it.copy(pendingExternalUrl = null) }
    }

    fun showStatusMessage(message: String) {
        _uiState.update { it.copy(statusBannerMessage = message) }
    }

    fun consumeStatusMessage() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun retry() {
        _uiState.update {
            it.copy(
                loadErrorOccurred = false,
                httpErrorCode = null,
                blockKind = null,
                blockedUrl = null,
                reloadNonce = it.reloadNonce + 1,
            )
        }
    }

    fun goHome() {
        _uiState.update {
            it.copy(
                loadErrorOccurred = false,
                httpErrorCode = null,
                blockKind = null,
                blockedUrl = null,
                currentUrl = it.config.entryUrl,
                homeResetNonce = it.homeResetNonce + 1,
            )
        }
    }

    class Factory(
        private val config: WebPortalConfig = WebPortalConfigFactory.create(),
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AcmsWebPortalViewModel(initialConfig = config) as T
        }
    }
}
