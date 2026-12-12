package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.auth.AuthRepository
import com.example.auth.EncryptedSessionStore
import com.example.auth.NetworkClientFactory
import com.example.ui.login.AcmsLoginScreen
import com.example.ui.login.AcmsWelcomeScreen
import com.example.ui.login.AuthTab
import com.example.ui.login.ForgotPasswordScreen
import com.example.ui.login.LoginViewModel
import com.example.ui.login.PortalHomeScreen
import com.example.ui.theme.AcmsCitizenTheme

object AcmsRoutes {
    const val ROUTE_WELCOME = "welcome"
    const val ROUTE_LOGIN = "login"
    const val ROUTE_FORGOT_PASSWORD = "forgot_password"
    const val ROUTE_PORTAL = "portal"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val sessionStore = EncryptedSessionStore(applicationContext)
        val authApi = NetworkClientFactory.createAuthApiService(BuildConfig.ACMS_API_BASE_URL)
        val authRepository = AuthRepository(authApi, sessionStore)

        setContent {
            val viewModel: LoginViewModel = viewModel(
                factory = LoginViewModel.Factory(authRepository, sessionStore),
            )
            AcmsCitizenTheme {
                AcmsCitizenApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun AcmsCitizenApp(
    viewModel: LoginViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()

    LaunchedEffect(uiState.session) {
        val currentRoute = navController.currentDestination?.route
        if (uiState.session != null && currentRoute != AcmsRoutes.ROUTE_PORTAL) {
            navController.navigate(AcmsRoutes.ROUTE_PORTAL) {
                popUpTo(AcmsRoutes.ROUTE_WELCOME) { inclusive = true }
                launchSingleTop = true
            }
        } else if (uiState.session == null && currentRoute == AcmsRoutes.ROUTE_PORTAL) {
            navController.navigate(AcmsRoutes.ROUTE_WELCOME) {
                popUpTo(AcmsRoutes.ROUTE_PORTAL) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides uiState.language.layoutDirection) {
        NavHost(
            navController = navController,
            startDestination = AcmsRoutes.ROUTE_WELCOME,
        ) {
            composable(AcmsRoutes.ROUTE_WELCOME) {
                AcmsWelcomeScreen(
                    selectedLanguage = uiState.language,
                    onLanguageSelected = viewModel::selectLanguage,
                    onNavigateToLogin = {
                        viewModel.selectTab(AuthTab.LOGIN)
                        navController.navigate(AcmsRoutes.ROUTE_LOGIN) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToRegister = {
                        viewModel.selectTab(AuthTab.REGISTER)
                        navController.navigate(AcmsRoutes.ROUTE_LOGIN) {
                            launchSingleTop = true
                        }
                    },
                )
            }

            composable(AcmsRoutes.ROUTE_LOGIN) {
                AcmsLoginScreen(
                    uiState = uiState,
                    onLanguageSelected = viewModel::selectLanguage,
                    onTabSelected = viewModel::selectTab,
                    onIdentifierChanged = viewModel::onIdentifierChanged,
                    onPasswordChanged = viewModel::onPasswordChanged,
                    onTogglePasswordVisibility = viewModel::togglePasswordVisibility,
                    onRememberMeChanged = viewModel::onRememberMeChanged,
                    onLoginSubmit = viewModel::submitLogin,
                    onForgotPasswordClick = {
                        viewModel.prepareForgotPassword()
                        navController.navigate(AcmsRoutes.ROUTE_FORGOT_PASSWORD) {
                            launchSingleTop = true
                        }
                    },
                    onRegisterFullNameChanged = viewModel::onRegisterFullNameChanged,
                    onRegisterDocumentChanged = viewModel::onRegisterDocumentChanged,
                    onRegisterSubmit = viewModel::submitRegistration,
                    onBackToWelcome = { navController.popBackStack() },
                )
            }

            composable(AcmsRoutes.ROUTE_FORGOT_PASSWORD) {
                ForgotPasswordScreen(
                    uiState = uiState,
                    onIdentifierChanged = viewModel::onForgotIdentifierChanged,
                    onSubmitReset = viewModel::submitForgotPassword,
                    onNavigateBack = { navController.popBackStack() },
                )
            }

            composable(AcmsRoutes.ROUTE_PORTAL) {
                PortalHomeScreen(
                    uiState = uiState,
                    onLogout = viewModel::logout,
                )
            }
        }
    }
}
