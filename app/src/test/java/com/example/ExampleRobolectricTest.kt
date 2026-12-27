package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.CachedMarketSnapshot
import com.example.core.data.MarketDataRepository
import com.example.core.data.MarketErrorKind
import com.example.core.data.MarketFetchResult
import com.example.core.data.UserPreferencesStore
import com.example.core.model.ChartTimeframe
import com.example.core.model.FiatCurrency
import com.example.core.model.MarketPriceQuote
import com.example.core.model.PricePoint
import com.example.core.security.BiometricAuthResult
import com.example.core.security.BiometricAvailability
import com.example.core.security.BiometricStatusProvider
import com.example.ui.navigation.NexWalletApp
import com.example.ui.theme.NexWalletTheme
import com.example.ui.theme.ThemeMode
import com.example.viewmodel.NexWalletViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class FakeUserPreferencesStore(
    initialTheme: ThemeMode = ThemeMode.LIGHT,
    initialBiometric: Boolean = false
) : UserPreferencesStore {
    private val _themeMode = MutableStateFlow(initialTheme)
    private val _onboarded = MutableStateFlow(false)
    private val _walletInit = MutableStateFlow(false)
    private val _balanceVisible = MutableStateFlow(true)
    private val _label = MutableStateFlow("Main Wallet")
    private val _biometric = MutableStateFlow(initialBiometric)
    private val _vault = MutableStateFlow<String?>(null)
    private val _cachedMarketJson = MutableStateFlow<String?>(null)
    private val _cachedMarketTs = MutableStateFlow(0L)

    override val themeMode: Flow<ThemeMode> = _themeMode
    override val onboardingCompleted: Flow<Boolean> = _onboarded
    override val walletInitialized: Flow<Boolean> = _walletInit
    override val balanceVisible: Flow<Boolean> = _balanceVisible
    override val walletLabel: Flow<String> = _label
    override val biometricLockEnabled: Flow<Boolean> = _biometric
    override val encryptedVaultPayload: Flow<String?> = _vault
    override val cachedMarketJson: Flow<String?> = _cachedMarketJson
    override val cachedMarketTimestampMs: Flow<Long> = _cachedMarketTs

    override suspend fun setThemeMode(mode: ThemeMode) { _themeMode.value = mode }
    override suspend fun setOnboardingCompleted(completed: Boolean) { _onboarded.value = completed }
    override suspend fun setWalletInitialized(initialized: Boolean, label: String?) {
        _walletInit.value = initialized
        if (label != null) _label.value = label
    }
    override suspend fun setBalanceVisible(visible: Boolean) { _balanceVisible.value = visible }
    override suspend fun setBiometricLockEnabled(enabled: Boolean) { _biometric.value = enabled }
    override suspend fun saveEncryptedVaultPayload(payload: String?) { _vault.value = payload }
    override suspend fun saveMarketCache(json: String, timestampMs: Long) {
        _cachedMarketJson.value = json
        _cachedMarketTs.value = timestampMs
    }
}

private class FakeMarketDataRepository(
    var priceResult: MarketFetchResult<CachedMarketSnapshot> = defaultLiveSnapshot(),
    var chartResult: MarketFetchResult<List<PricePoint>> = MarketFetchResult.Success(
        data = listOf(
            PricePoint(1_700_000_000_000L, 90_000.0),
            PricePoint(1_700_003_600_000L, 92_500.0),
            PricePoint(1_700_007_200_000L, 95_000.0)
        ),
        fetchedAtMs = 1_700_007_200_000L
    )
) : MarketDataRepository {
    override suspend fun fetchLivePrices(): MarketFetchResult<CachedMarketSnapshot> = priceResult

    override suspend fun fetchHistoricalChart(
        coinGeckoId: String,
        currency: FiatCurrency,
        timeframe: ChartTimeframe
    ): MarketFetchResult<List<PricePoint>> = chartResult

    override fun serializeCache(snapshot: CachedMarketSnapshot): String = "fake_cache"
    override fun deserializeCache(rawJson: String): CachedMarketSnapshot? = null

    companion object {
        fun defaultLiveSnapshot(): MarketFetchResult<CachedMarketSnapshot> = MarketFetchResult.Success(
            data = CachedMarketSnapshot(
                quotes = listOf(
                    MarketPriceQuote("bitcoin", "Bitcoin", "BTC", 95_000.0, 8_100_000.0, 2.5, marketCapUsd = null, volume24hUsd = null, circulatingSupply = null, sparkline7d = listOf(90_000.0, 95_000.0)),
                    MarketPriceQuote("ethereum", "Ethereum", "ETH", 3_400.0, 290_000.0, 1.8, marketCapUsd = null, volume24hUsd = null, circulatingSupply = null, sparkline7d = listOf(3_300.0, 3_400.0)),
                    MarketPriceQuote("binancecoin", "BNB", "BNB", 680.0, 58_000.0, -0.4, marketCapUsd = null, volume24hUsd = null, circulatingSupply = null, sparkline7d = listOf(690.0, 680.0)),
                    MarketPriceQuote("tron", "TRON", "TRX", 0.25, 21.3, 0.9, marketCapUsd = null, volume24hUsd = null, circulatingSupply = null, sparkline7d = listOf(0.24, 0.25)),
                    MarketPriceQuote("tether", "Tether", "USDT", 1.0, 85.2, 0.01, marketCapUsd = null, volume24hUsd = null, circulatingSupply = null, sparkline7d = listOf(1.0, 1.0))
                ),
                fetchedAtMs = 1_700_000_000_000L
            ),
            fetchedAtMs = 1_700_000_000_000L
        )
    }
}

private class FakeBiometricStatusProvider(
    var availability: BiometricAvailability = BiometricAvailability.Available
) : BiometricStatusProvider {
    override fun checkAvailability(): BiometricAvailability = availability
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp-420dpi")
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun navigateToHomeFromSplash() {
        composeTestRule.onNodeWithTag("splash_get_started_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_skip_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("setup_explore_demo_button").performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun `app name is strictly NexWallet`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("NexWallet", context.getString(R.string.app_name))
    }

    @Test
    fun `first launch defaults to light theme and navigates to home and settings`() {
        val prefs = FakeUserPreferencesStore()
        val viewModel = NexWalletViewModel(
            preferencesStore = prefs,
            marketRepository = FakeMarketDataRepository(),
            biometricStatusProvider = FakeBiometricStatusProvider(),
            autoRefreshEnabled = false
        )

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

        // Navigate to Settings and switch theme to Dark, then System
        composeTestRule.onNodeWithTag("nav_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("theme_option_dark").performClick()
        composeTestRule.waitForIdle()
        assertEquals(ThemeMode.DARK, viewModel.uiState.value.themeMode)

        composeTestRule.onNodeWithTag("theme_option_system").performClick()
        composeTestRule.waitForIdle()
        assertEquals(ThemeMode.SYSTEM, viewModel.uiState.value.themeMode)

        // Navigate to Market tab
        composeTestRule.onNodeWithTag("nav_market").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("market_coin_btc").assertIsDisplayed()
    }

    @Test
    fun `market coin detail supports timeframes and currency switcher and navigation`() {
        val prefs = FakeUserPreferencesStore()
        val viewModel = NexWalletViewModel(
            preferencesStore = prefs,
            marketRepository = FakeMarketDataRepository(),
            biometricStatusProvider = FakeBiometricStatusProvider(),
            autoRefreshEnabled = false
        )

        composeTestRule.setContent {
            NexWalletTheme(themeMode = ThemeMode.LIGHT) {
                NexWalletApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()
        navigateToHomeFromSplash()

        // Home -> Market -> Coin Detail (BTC)
        composeTestRule.onNodeWithTag("nav_market").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("market_coin_btc").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("chart_currency_inr").performClick()
        composeTestRule.waitForIdle()
        assertEquals(FiatCurrency.INR, viewModel.uiState.value.selectedChartCurrency)

        composeTestRule.onNodeWithTag("chart_timeframe_1y").performClick()
        composeTestRule.waitForIdle()
        assertEquals(ChartTimeframe.Y1, viewModel.uiState.value.selectedChartTimeframe)

        // Navigate back to Portfolio
        composeTestRule.onNodeWithTag("top_bar_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_portfolio").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("portfolio_allocation_chart").assertIsDisplayed()
    }

    @Test
    fun `offline api failure shows retry banner and never displays fake prices`() {
        val prefs = FakeUserPreferencesStore()
        val marketRepo = FakeMarketDataRepository(
            priceResult = MarketFetchResult.Failure(
                kind = MarketErrorKind.OFFLINE,
                message = "No internet connection. Unable to fetch live prices."
            )
        )
        val viewModel = NexWalletViewModel(
            preferencesStore = prefs,
            marketRepository = marketRepo,
            biometricStatusProvider = FakeBiometricStatusProvider(),
            autoRefreshEnabled = false
        )

        composeTestRule.setContent {
            NexWalletTheme(themeMode = ThemeMode.LIGHT) {
                NexWalletApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()
        navigateToHomeFromSplash()

        assertNull(viewModel.uiState.value.totalBalanceUsd)
        composeTestRule.onNodeWithTag("home_market_error_banner").assertIsDisplayed()
    }

    @Test
    fun `empty historical chart response shows empty state instead of fake curve`() {
        val prefs = FakeUserPreferencesStore()
        val marketRepo = FakeMarketDataRepository(
            chartResult = MarketFetchResult.Failure(
                kind = MarketErrorKind.EMPTY_DATA,
                message = "No historical price points available for this range."
            )
        )
        val viewModel = NexWalletViewModel(
            preferencesStore = prefs,
            marketRepository = marketRepo,
            biometricStatusProvider = FakeBiometricStatusProvider(),
            autoRefreshEnabled = false
        )

        composeTestRule.setContent {
            NexWalletTheme(themeMode = ThemeMode.LIGHT) {
                NexWalletApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()
        navigateToHomeFromSplash()

        composeTestRule.onNodeWithTag("nav_market").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("market_coin_btc").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("No chart data").assertIsDisplayed()
    }

    @Test
    fun `biometric lock blocks protected screens and handles cancel and unlock`() {
        val prefs = FakeUserPreferencesStore(initialBiometric = true)
        val viewModel = NexWalletViewModel(
            preferencesStore = prefs,
            marketRepository = FakeMarketDataRepository(),
            biometricStatusProvider = FakeBiometricStatusProvider(),
            autoRefreshEnabled = false
        )

        composeTestRule.setContent {
            NexWalletTheme(themeMode = ThemeMode.LIGHT) {
                NexWalletApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        assertTrue(viewModel.uiState.value.isAppLocked)
        composeTestRule.onNodeWithTag("biometric_unlock_button").assertIsDisplayed()

        // Cancellation keeps wallet locked and shows error banner
        viewModel.onBiometricAuthResult(BiometricAuthResult.Cancelled("Authentication cancelled."))
        composeTestRule.waitForIdle()
        assertTrue(viewModel.uiState.value.isAppLocked)
        composeTestRule.onNodeWithTag("biometric_error_banner").assertIsDisplayed()

        // Real success unlocks
        viewModel.onBiometricAuthResult(BiometricAuthResult.Success)
        composeTestRule.waitForIdle()
        assertFalse(viewModel.uiState.value.isAppLocked)
        composeTestRule.onNodeWithTag("splash_get_started_button").assertIsDisplayed()

        // Backgrounding re-locks app
        viewModel.onAppBackgrounded()
        composeTestRule.waitForIdle()
        assertTrue(viewModel.uiState.value.isAppLocked)
        composeTestRule.onNodeWithTag("biometric_unlock_button").assertIsDisplayed()
    }

    @Test
    fun `biometric unavailable blocks enabling lock toggle`() {
        val prefs = FakeUserPreferencesStore(initialBiometric = false)
        val bioProvider = FakeBiometricStatusProvider(
            availability = BiometricAvailability.Unavailable("No biometric sensor detected.", -1)
        )
        val viewModel = NexWalletViewModel(
            preferencesStore = prefs,
            marketRepository = FakeMarketDataRepository(),
            biometricStatusProvider = bioProvider,
            autoRefreshEnabled = false
        )

        viewModel.setBiometricLockEnabled(true)
        assertFalse(viewModel.uiState.value.biometricLockEnabled)
        assertEquals("No biometric sensor detected.", viewModel.uiState.value.statusMessage)
    }
}
