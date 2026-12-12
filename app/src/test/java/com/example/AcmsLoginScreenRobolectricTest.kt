package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.auth.ApiStatusResponse
import com.example.auth.AuthApiService
import com.example.auth.AuthRepository
import com.example.auth.ForgotPasswordRequest
import com.example.auth.LoginPreferencesSnapshot
import com.example.auth.LoginRequest
import com.example.auth.LoginResponse
import com.example.auth.RegisterRequest
import com.example.auth.SessionStorage
import com.example.auth.UserSession
import com.example.localization.AcmsLanguage
import com.example.ui.login.LoginViewModel
import com.example.ui.theme.AcmsCitizenTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AcmsLoginScreenRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun createTestApp(
        apiBehavior: FakeApiMode = FakeApiMode.SUCCESS,
    ): Pair<LoginViewModel, FakeSessionStorage> {
        val storage = FakeSessionStorage()
        val api = object : AuthApiService {
            override suspend fun login(request: LoginRequest): LoginResponse {
                return when (apiBehavior) {
                    FakeApiMode.SUCCESS -> LoginResponse(
                        accessToken = "valid_session_token_abc",
                        expiresInSeconds = 3600L,
                        citizenName = "Ahmad Ahmadi",
                    )
                    FakeApiMode.UNAUTHORIZED -> throw retrofit2.HttpException(
                        retrofit2.Response.error<LoginResponse>(
                            401,
                            okhttp3.ResponseBody.Companion.run { "{}".toResponseBody(null) },
                        ),
                    )
                }
            }

            override suspend fun forgotPassword(request: ForgotPasswordRequest) =
                ApiStatusResponse("ok")

            override suspend fun register(request: RegisterRequest) =
                ApiStatusResponse("ok")
        }
        val repo = AuthRepository(api, storage)
        val viewModel = LoginViewModel(repo, storage)
        return viewModel to storage
    }

    @Test
    fun `welcome screen renders flag emblem exact branding text quran verse and auth choices`() {
        val (viewModel, _) = createTestApp()
        composeTestRule.setContent {
            AcmsCitizenTheme {
                AcmsCitizenApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("acms_welcome_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("historical_background").assertIsDisplayed()
        composeTestRule.onNodeWithTag("waving_afghan_flag").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("official_emblem_image").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("official_emirate_text")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("امارت اسلامی افغانستان")
        composeTestRule.onNodeWithTag("quran_embassy_banner").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("quran_verse_arabic")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("إِنَّ اللَّهَ يَأْمُرُكُمْ أَنْ تُؤَدُّوا الْأَمَانَاتِ إِلَىٰ أَهْلِهَا", substring = true)
        composeTestRule.onNodeWithTag("quran_verse_translation")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("امانت‌ها را به صاحبانشان بسپارید", substring = true)
        composeTestRule.onNodeWithTag("embassy_welcome_instruction")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("به خدمات آنلاین سفارت امارت اسلامی افغانستان خوش آمدید", substring = true)
        composeTestRule.onNodeWithTag("welcome_login_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("welcome_register_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `welcome login flow validation portal navigation and logout`() {
        val (viewModel, storage) = createTestApp(FakeApiMode.SUCCESS)
        composeTestRule.setContent {
            AcmsCitizenTheme {
                AcmsCitizenApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        // Navigate from Welcome screen to Login screen
        composeTestRule.onNodeWithTag("welcome_login_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("acms_login_card").performScrollTo().assertIsDisplayed()

        // Empty submission triggers validation
        composeTestRule.onNodeWithTag("login_submit_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("لطفاً شماره موبایل یا ایمیل خود را وارد کنید.").performScrollTo().assertIsDisplayed()

        // Toggle Remember Me & enter valid credentials
        composeTestRule.onNodeWithTag("remember_me_checkbox").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("identifier_input").performScrollTo().performTextInput("0799123456")
        composeTestRule.onNodeWithTag("password_input").performScrollTo().performTextInput("SecurePass123")
        composeTestRule.onNodeWithTag("password_visibility_toggle").performClick()
        composeTestRule.onNodeWithTag("login_submit_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("portal_home_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("portal_welcome_user").assertTextContains("Ahmad Ahmadi", substring = true)
        // Remember Me persisted identifier ONLY
        assertEquals("0799123456", storage.prefs.value.rememberedIdentifier)

        // Logout returns cleanly to welcome screen
        composeTestRule.onNodeWithTag("logout_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("acms_welcome_screen").assertIsDisplayed()
    }

    @Test
    fun `invalid credentials displays safe error banner without navigating`() {
        val (viewModel, _) = createTestApp(FakeApiMode.UNAUTHORIZED)
        composeTestRule.setContent {
            AcmsCitizenTheme {
                AcmsCitizenApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("welcome_login_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("identifier_input").performScrollTo().performTextInput("citizen@acms.af")
        composeTestRule.onNodeWithTag("password_input").performScrollTo().performTextInput("WrongPass123")
        composeTestRule.onNodeWithTag("login_submit_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("auth_error_banner").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `language selector trilingual embassy text register entry and forgot password navigation`() {
        val (viewModel, _) = createTestApp()
        composeTestRule.setContent {
            AcmsCitizenTheme {
                AcmsCitizenApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        // Switch to English on Welcome screen
        composeTestRule.onNodeWithTag("language_selector_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("language_option_english").performClick()
        composeTestRule.waitForIdle()

        assertEquals(AcmsLanguage.ENGLISH, viewModel.uiState.value.language)
        composeTestRule.onNodeWithTag("quran_verse_translation")
            .performScrollTo()
            .assertTextContains("render trusts to whom they are due", substring = true)
        composeTestRule.onNodeWithTag("embassy_welcome_instruction")
            .performScrollTo()
            .assertTextContains(
                "Welcome to the Online Services of the Embassy of the Islamic Emirate of Afghanistan",
                substring = true,
            )
        // Official Dari/Pashto branding text stays exact
        composeTestRule.onNodeWithTag("official_emirate_text")
            .performScrollTo()
            .assertTextContains("امارت اسلامی افغانستان")

        // Switch to Pashto via banner chip on Welcome screen
        composeTestRule.onNodeWithTag("banner_lang_chip_pashto").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(AcmsLanguage.PASHTO, viewModel.uiState.value.language)
        composeTestRule.onNodeWithTag("quran_verse_translation")
            .performScrollTo()
            .assertTextContains("امانتونه خپلو خاوندانو ته وسپارئ", substring = true)
        composeTestRule.onNodeWithTag("embassy_welcome_instruction")
            .performScrollTo()
            .assertTextContains("د افغانستان اسلامي امارت سفارت آنلاین خدمتونو ته ښه راغلاست", substring = true)

        // Open historical photo attribution dialog on Welcome screen
        composeTestRule.onNodeWithTag("historical_attribution_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(true)
        composeTestRule.onNodeWithTag("close_attribution_button").performClick()
        composeTestRule.waitForIdle()

        // Click Register from Welcome screen -> lands directly on Register tab
        composeTestRule.onNodeWithTag("welcome_register_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("register_name_input").performScrollTo().assertIsDisplayed()

        // Return to Welcome screen via top back button
        composeTestRule.onNodeWithTag("login_back_to_welcome_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("acms_welcome_screen").assertIsDisplayed()

        // Navigate to Login -> Forgot Password and back
        composeTestRule.onNodeWithTag("welcome_login_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("ACMS ته ښه راغلاست").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("forgot_password_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("forgot_password_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("forgot_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("acms_login_card").assertIsDisplayed()
    }

    private enum class FakeApiMode {
        SUCCESS,
        UNAUTHORIZED,
    }

    private class FakeSessionStorage : SessionStorage {
        private var session: UserSession? = null
        val prefs = MutableStateFlow(LoginPreferencesSnapshot())
        override val preferencesFlow: Flow<LoginPreferencesSnapshot> = prefs

        override suspend fun saveSession(session: UserSession) {
            this.session = session
        }

        override suspend fun readValidSession(nowEpochSec: Long): UserSession? = session

        override suspend fun clearSession() {
            session = null
        }

        override suspend fun saveLanguage(language: AcmsLanguage) {
            prefs.value = prefs.value.copy(language = language)
        }

        override suspend fun saveRememberMe(enabled: Boolean, identifier: String) {
            prefs.value = prefs.value.copy(
                rememberMe = enabled,
                rememberedIdentifier = if (enabled) identifier else "",
            )
        }
    }
}
