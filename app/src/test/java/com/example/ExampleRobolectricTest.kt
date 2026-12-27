package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.UserPreferencesStore
import com.example.ui.navigation.NexWalletApp
import com.example.ui.theme.NexWalletTheme
import com.example.ui.theme.ThemeMode
import com.example.viewmodel.NexWalletViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class FakeUserPreferencesStore : UserPreferencesStore {
    private val _themeMode = MutableStateFlow(ThemeMode.LIGHT)
    private val _onboarded = MutableStateFlow(false)
    private val _walletInit = MutableStateFlow(false)
    private val _balanceVisible = MutableStateFlow(true)
    private val _label = MutableStateFlow("Main Wallet")
    private val _biometric = MutableStateFlow(false)
    private val _vault = MutableStateFlow<String?>(null)

    override val themeMode: Flow<ThemeMode> = _themeMode
    override val onboardingCompleted: Flow<Boolean> = _onboarded
    override val walletInitialized: Flow<Boolean> = _walletInit
    override val balanceVisible: Flow<Boolean> = _balanceVisible
    override val walletLabel: Flow<String> = _label
    override val biometricLockEnabled: Flow<Boolean> = _biometric
    override val encryptedVaultPayload: Flow<String?> = _vault

    override suspend fun setThemeMode(mode: ThemeMode) { _themeMode.value = mode }
    override suspend fun setOnboardingCompleted(completed: Boolean) { _onboarded.value = completed }
    override suspend fun setWalletInitialized(initialized: Boolean, label: String?) {
        _walletInit.value = initialized
        if (label != null) _label.value = label
    }
    override suspend fun setBalanceVisible(visible: Boolean) { _balanceVisible.value = visible }
    override suspend fun setBiometricLockEnabled(enabled: Boolean) { _biometric.value = enabled }
    override suspend fun saveEncryptedVaultPayload(payload: String?) { _vault.value = payload }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp-420dpi")
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app name is strictly NexWallet`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("NexWallet", context.getString(R.string.app_name))
    }

    @Test
    fun `first launch defaults to light theme and navigates to home and settings`() {
        val prefs = FakeUserPreferencesStore()
        val viewModel = NexWalletViewModel(preferencesStore = prefs)

        composeTestRule.setContent {
            NexWalletTheme(themeMode = viewModel.uiState.value.themeMode) {
                NexWalletApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.themeMode)

        // Splash -> Onboarding -> Skip -> Wallet Setup -> Preview Dashboard
        composeTestRule.onNodeWithTag("splash_get_started_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Secure & Decentralized").assertIsDisplayed()

        composeTestRule.onNodeWithTag("onboarding_skip_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("setup_explore_demo_button").performClick()
        composeTestRule.waitForIdle()

        // Home dashboard visible
        composeTestRule.onNodeWithTag("home_total_balance_usd").assertIsDisplayed()

        // Navigate to Settings and switch theme to Dark
        composeTestRule.onNodeWithTag("nav_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("theme_option_dark").performClick()
        composeTestRule.waitForIdle()

        assertEquals(ThemeMode.DARK, viewModel.uiState.value.themeMode)

        // Navigate to Market tab
        composeTestRule.onNodeWithTag("nav_market").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("market_coin_btc").assertIsDisplayed()
    }
}
