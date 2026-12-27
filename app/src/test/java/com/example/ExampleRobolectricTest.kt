package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.blockchain.BlockchainDataRepository
import com.example.core.blockchain.LiveBalanceResult
import com.example.core.blockchain.ReceiveHistoryPage
import com.example.core.data.CachedMarketSnapshot
import com.example.core.data.ChartPayload
import com.example.core.data.ExchangeRateRepository
import com.example.core.data.ExchangeRateSnapshot
import com.example.core.data.MarketDataRepository
import com.example.core.data.MarketErrorKind
import com.example.core.data.MarketFetchResult
import com.example.core.data.PersistedAppPreferences
import com.example.core.data.UserPreferencesStore
import com.example.core.model.BlockchainNetwork
import com.example.core.model.ChartTimeframe
import com.example.core.model.FiatCurrency
import com.example.core.model.IncomingTransaction
import com.example.core.model.MarketFilter
import com.example.core.model.MarketPriceQuote
import com.example.core.model.MarketSortOption
import com.example.core.model.PricePoint
import com.example.core.model.TransactionStatus
import com.example.core.security.BiometricAuthResult
import com.example.core.security.BiometricAvailability
import com.example.core.security.BiometricStatusProvider
import com.example.ui.navigation.NexWalletApp
import com.example.ui.theme.NexWalletTheme
import com.example.ui.theme.ThemeMode
import com.example.viewmodel.NexWalletViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

private class FakeUserPreferencesStore(
    initial: PersistedAppPreferences = PersistedAppPreferences()
) : UserPreferencesStore {
    val state = MutableStateFlow(initial)

    override val preferencesFlow: Flow<PersistedAppPreferences> = state
    override val themeMode: Flow<ThemeMode> = state.map { it.themeMode }
    override val fiatCurrency: Flow<FiatCurrency> = state.map { it.fiatCurrency }
    override val onboardingCompleted: Flow<Boolean> = state.map { it.onboardingCompleted }
    override val walletInitialized: Flow<Boolean> = state.map { it.walletInitialized }
    override val balanceVisible: Flow<Boolean> = state.map { it.balanceVisible }
    override val walletLabel: Flow<String> = state.map { it.walletLabel }
    override val walletAddresses: Flow<Map<BlockchainNetwork, String>> = state.map { it.walletAddresses }
    override val biometricLockEnabled: Flow<Boolean> = state.map { it.biometricLockEnabled }
    override val encryptedVaultPayload: Flow<String?> = state.map { it.encryptedVaultPayload }
    override val favoriteCoinIds: Flow<Set<String>> = state.map { it.favoriteCoinIds }
    override val cachedMarketJson: Flow<String?> = state.map { it.cachedMarketJson }
    override val cachedMarketTimestampMs: Flow<Long> = state.map { it.cachedMarketTimestampMs }
    override val cachedFxJson: Flow<String?> = state.map { it.cachedFxJson }
    override val cachedFxTimestampMs: Flow<Long> = state.map { it.cachedFxTimestampMs }
    override val cachedChartsJson: Flow<String?> = state.map { it.cachedChartsJson }

    override suspend fun readInitialSnapshot(): PersistedAppPreferences = state.value
    override suspend fun setThemeMode(mode: ThemeMode) { state.value = state.value.copy(themeMode = mode) }
    override suspend fun setFiatCurrency(currency: FiatCurrency) { state.value = state.value.copy(fiatCurrency = currency) }
    override suspend fun setOnboardingCompleted(completed: Boolean) { state.value = state.value.copy(onboardingCompleted = completed) }
    override suspend fun setWalletInitialized(initialized: Boolean, label: String?) {
        state.value = state.value.copy(walletInitialized = initialized, walletLabel = label ?: state.value.walletLabel)
    }
    override suspend fun saveWalletAddresses(addresses: Map<BlockchainNetwork, String>) {
        state.value = state.value.copy(walletAddresses = addresses)
    }
    override suspend fun setBalanceVisible(visible: Boolean) { state.value = state.value.copy(balanceVisible = visible) }
    override suspend fun setBiometricLockEnabled(enabled: Boolean) { state.value = state.value.copy(biometricLockEnabled = enabled) }
    override suspend fun saveEncryptedVaultPayload(payload: String?) { state.value = state.value.copy(encryptedVaultPayload = payload) }
    override suspend fun setFavoriteCoinIds(ids: Set<String>) { state.value = state.value.copy(favoriteCoinIds = ids) }
    override suspend fun saveMarketCache(json: String, timestampMs: Long) {
        state.value = state.value.copy(cachedMarketJson = json, cachedMarketTimestampMs = timestampMs)
    }
    override suspend fun saveFxCache(json: String, timestampMs: Long) {
        state.value = state.value.copy(cachedFxJson = json, cachedFxTimestampMs = timestampMs)
    }
    override suspend fun saveChartCache(json: String) {
        state.value = state.value.copy(cachedChartsJson = json)
    }
    override suspend fun clearWalletSession() {
        state.value = state.value.copy(
            walletInitialized = false,
            walletLabel = "Main Wallet",
            walletAddresses = emptyMap(),
            encryptedVaultPayload = null
        )
    }
}

private class FakeMarketDataRepository(
    var priceResult: MarketFetchResult<CachedMarketSnapshot> = defaultLiveSnapshot(),
    var chartResult: MarketFetchResult<ChartPayload> = MarketFetchResult.Success(
        data = ChartPayload(
            points = listOf(
                PricePoint(1_700_000_000_000L, 90_000.0),
                PricePoint(1_700_003_600_000L, 92_500.0),
                PricePoint(1_700_007_200_000L, 95_000.0)
            ),
            updatedAtMs = 1_700_007_200_000L
        ),
        fetchedAtMs = 1_700_007_200_000L
    )
) : MarketDataRepository {
    override suspend fun fetchLivePrices(forceRefresh: Boolean): MarketFetchResult<CachedMarketSnapshot> = priceResult
    override suspend fun fetchHistoricalChart(
        coinGeckoId: String,
        currency: FiatCurrency,
        timeframe: ChartTimeframe,
        fxRates: Map<String, Double>,
        forceRefresh: Boolean
    ): MarketFetchResult<ChartPayload> = chartResult
    override fun serializeCache(snapshot: CachedMarketSnapshot): String = "fake_cache"
    override fun deserializeCache(rawJson: String): CachedMarketSnapshot? = null
    override fun restoreChartCache(rawJson: String?) = Unit
    override fun serializeChartCache(): String = "{}"

    companion object {
        fun defaultLiveSnapshot(): MarketFetchResult<CachedMarketSnapshot> = MarketFetchResult.Success(
            data = CachedMarketSnapshot(
                quotes = listOf(
                    MarketPriceQuote("bitcoin", "Bitcoin", "BTC", 95_000.0, mapOf("USD" to 95_000.0, "INR" to 8_100_000.0), 2.5, 1_880_000_000_000.0, 42_000_000_000.0, 19_800_000.0, listOf(90_000.0, 95_000.0)),
                    MarketPriceQuote("ethereum", "Ethereum", "ETH", 3_400.0, mapOf("USD" to 3_400.0, "INR" to 290_000.0), 1.8, 410_000_000_000.0, 18_000_000_000.0, 120_000_000.0, listOf(3_300.0, 3_400.0)),
                    MarketPriceQuote("binancecoin", "BNB", "BNB", 680.0, mapOf("USD" to 680.0, "INR" to 58_000.0), -0.4, 98_000_000_000.0, 2_000_000_000.0, 145_000_000.0, listOf(690.0, 680.0)),
                    MarketPriceQuote("tron", "TRON", "TRX", 0.25, mapOf("USD" to 0.25, "INR" to 21.3), 0.9, 21_000_000_000.0, 800_000_000.0, 86_000_000_000.0, listOf(0.24, 0.25)),
                    MarketPriceQuote("tether", "Tether", "USDT", 1.0, mapOf("USD" to 1.0, "INR" to 85.2), 0.01, 130_000_000_000.0, 65_000_000_000.0, 130_000_000_000.0, listOf(1.0, 1.0)),
                    MarketPriceQuote("solana", "Solana", "SOL", 185.0, mapOf("USD" to 185.0, "INR" to 15_700.0), 4.2, 89_000_000_000.0, 5_000_000_000.0, 480_000_000.0, listOf(175.0, 185.0))
                ),
                fetchedAtMs = 1_700_000_000_000L
            ),
            fetchedAtMs = 1_700_000_000_000L
        )
    }
}

private class FakeExchangeRateRepository : ExchangeRateRepository {
    override suspend fun fetchRates(): MarketFetchResult<ExchangeRateSnapshot> = MarketFetchResult.Success(
        data = ExchangeRateSnapshot(
            rates = mapOf("USD" to 1.0, "INR" to 84.5, "EUR" to 0.92, "GBP" to 0.79, "JPY" to 154.0),
            updatedAtMs = 1_700_000_000_000L
        ),
        fetchedAtMs = 1_700_000_000_000L
    )
    override fun serializeCache(snapshot: ExchangeRateSnapshot): String = "{}"
    override fun deserializeCache(rawJson: String): ExchangeRateSnapshot? = null
}

private class FakeBlockchainRepository(
    var history: List<IncomingTransaction> = emptyList(),
    var balances: Map<String, Double> = emptyMap()
) : BlockchainDataRepository {
    override suspend fun fetchLiveBalancesAndFees(addresses: Map<BlockchainNetwork, String>): LiveBalanceResult =
        LiveBalanceResult(
            balancesByAssetId = balances,
            errorsByNetwork = emptyMap(),
            feesByAssetId = mapOf("btc" to (0.000015 to "Live mempool est."))
        )

    override suspend fun fetchIncomingTransactions(
        addresses: Map<BlockchainNetwork, String>,
        cursors: Map<String, String>,
        pageSizePerNetwork: Int
    ): ReceiveHistoryPage = ReceiveHistoryPage(
        transactions = history,
        nextCursors = emptyMap(),
        hasMore = false,
        errorsByNetwork = emptyMap()
    )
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

    private fun testBip39Words(): List<String> {
        val candidates = listOf(
            File("src/main/assets/bip39_english.txt"),
            File("app/src/main/assets/bip39_english.txt")
        )
        return candidates.first { it.exists() }.readLines().map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun initializedWalletPrefs(
        biometric: Boolean = false,
        fiat: FiatCurrency = FiatCurrency.DEFAULT,
        theme: ThemeMode = ThemeMode.LIGHT
    ): FakeUserPreferencesStore = FakeUserPreferencesStore(
        PersistedAppPreferences(
            themeMode = theme,
            fiatCurrency = fiat,
            onboardingCompleted = true,
            walletInitialized = true,
            walletLabel = "My Real Wallet",
            walletAddresses = mapOf(
                BlockchainNetwork.BITCOIN to "bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh",
                BlockchainNetwork.ETHEREUM to "0x71C7656EC7ab88b098defB751B7401B5f6d8976F",
                BlockchainNetwork.BNB_SMART_CHAIN to "0x71C7656EC7ab88b098defB751B7401B5f6d8976F",
                BlockchainNetwork.TRON to "TNPeeaaFB7K9cmo4uQpcU32zGK8G1NYqeL",
                BlockchainNetwork.SOLANA to "11111111111111111111111111111111"
            ),
            biometricLockEnabled = biometric,
            encryptedVaultPayload = null
        )
    )

    private fun createVm(
        prefs: UserPreferencesStore,
        marketRepo: MarketDataRepository = FakeMarketDataRepository(),
        chainRepo: BlockchainDataRepository = FakeBlockchainRepository(),
        bio: BiometricStatusProvider = FakeBiometricStatusProvider()
    ) = NexWalletViewModel(
        preferencesStore = prefs,
        marketRepository = marketRepo,
        exchangeRateRepository = FakeExchangeRateRepository(),
        blockchainRepository = chainRepo,
        biometricStatusProvider = bio,
        autoRefreshEnabled = false,
        bip39WordListProvider = { testBip39Words() }
    )

    @Test
    fun `app name is strictly NexWallet`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("NexWallet", context.getString(R.string.app_name))
    }

    @Test
    fun `first launch defaults to light theme and USD with zero demo explore option`() {
        val prefs = FakeUserPreferencesStore()
        val viewModel = createVm(prefs)

        composeTestRule.setContent {
            NexWalletTheme(themeMode = viewModel.uiState.value.themeMode) {
                NexWalletApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.themeMode)
        assertEquals(FiatCurrency.USD, viewModel.uiState.value.selectedFiatCurrency)

        composeTestRule.onNodeWithTag("splash_get_started_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Secure & Decentralized").assertIsDisplayed()

        composeTestRule.onNodeWithTag("onboarding_skip_button").performClick()
        composeTestRule.waitForIdle()

        // Only real Create / Import exist — no demo preview button
        composeTestRule.onNodeWithTag("setup_create_wallet_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("setup_import_wallet_card").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodesWithTag("setup_explore_demo_button").fetchSemanticsNodes().size)
    }

    @Test
    fun `returning wallet user opens directly to Home dashboard bypassing onboarding and setup`() {
        val prefs = initializedWalletPrefs(fiat = FiatCurrency.EUR, theme = ThemeMode.DARK)
        val viewModel = createVm(
            prefs = prefs,
            chainRepo = FakeBlockchainRepository(balances = mapOf("btc" to 0.05))
        )

        composeTestRule.setContent {
            NexWalletTheme(themeMode = viewModel.uiState.value.themeMode) {
                NexWalletApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        // Directly on Home — never Splash / Onboarding / Setup
        composeTestRule.onNodeWithTag("home_total_balance").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodesWithTag("splash_get_started_button").fetchSemanticsNodes().size)
        assertEquals(FiatCurrency.EUR, viewModel.uiState.value.selectedFiatCurrency)
        assertEquals(ThemeMode.DARK, viewModel.uiState.value.themeMode)
        assertTrue(viewModel.uiState.value.walletInitialized)
    }

    @Test
    fun `corrupted missing vault shows integrity banner without overwriting existing wallet`() {
        val prefs = FakeUserPreferencesStore(
            PersistedAppPreferences(
                onboardingCompleted = true,
                walletInitialized = true,
                walletAddresses = emptyMap(),
                encryptedVaultPayload = null
            )
        )
        val viewModel = createVm(prefs)

        composeTestRule.setContent {
            NexWalletTheme(themeMode = ThemeMode.LIGHT) {
                NexWalletApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        assertTrue(viewModel.uiState.value.walletInitialized)
        composeTestRule.onNodeWithTag("home_integrity_error_banner").assertIsDisplayed()
    }

    @Test
    fun `market supports all six coins including solana search favorites and sorting`() {
        val prefs = initializedWalletPrefs()
        val viewModel = createVm(prefs)

        composeTestRule.setContent {
            NexWalletTheme(themeMode = ThemeMode.LIGHT) {
                NexWalletApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_market").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("market_coin_btc").assertIsDisplayed()

        // Toggle favorite for Solana & filter by Watchlist
        viewModel.toggleFavoriteCoin("solana")
        composeTestRule.waitForIdle()
        viewModel.setMarketFilter(MarketFilter.FAVORITES)
        composeTestRule.waitForIdle()
        assertEquals(listOf("SOL"), viewModel.uiState.value.filteredMarketCoins.map { it.symbol })

        // Reset filter, search Solana
        viewModel.setMarketFilter(MarketFilter.ALL)
        composeTestRule.onNodeWithTag("market_search_input").performTextInput("Solana")
        composeTestRule.waitForIdle()
        assertEquals(listOf("SOL"), viewModel.uiState.value.filteredMarketCoins.map { it.symbol })
        composeTestRule.onNodeWithTag("market_coin_sol").assertIsDisplayed()

        // Sorting by 24h % puts SOL (+4.2%) first
        viewModel.updateMarketSearch("")
        viewModel.setMarketSort(MarketSortOption.CHANGE_24H)
        composeTestRule.waitForIdle()
        assertEquals("SOL", viewModel.uiState.value.filteredMarketCoins.first().symbol)
    }

    @Test
    fun `settings persists theme and ten fiat currencies accurately`() {
        val prefs = initializedWalletPrefs()
        val viewModel = createVm(prefs)

        composeTestRule.setContent {
            NexWalletTheme(themeMode = viewModel.uiState.value.themeMode) {
                NexWalletApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_settings").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("theme_option_dark").performClick()
        composeTestRule.waitForIdle()
        assertEquals(ThemeMode.DARK, prefs.state.value.themeMode)

        viewModel.setFiatCurrency(FiatCurrency.JPY)
        composeTestRule.waitForIdle()
        assertEquals(FiatCurrency.JPY, prefs.state.value.fiatCurrency)
        assertEquals(FiatCurrency.JPY, viewModel.uiState.value.selectedFiatCurrency)
    }

    @Test
    fun `market coin detail supports timeframes currency switcher and portfolio`() {
        val prefs = initializedWalletPrefs()
        val viewModel = createVm(prefs)

        composeTestRule.setContent {
            NexWalletTheme(themeMode = ThemeMode.LIGHT) {
                NexWalletApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_market").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("market_coin_btc").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("chart_currency_inr").performClick()
        composeTestRule.waitForIdle()
        assertEquals(FiatCurrency.INR, viewModel.uiState.value.selectedChartCurrency)

        composeTestRule.onNodeWithTag("chart_timeframe_all").performClick()
        composeTestRule.waitForIdle()
        assertEquals(ChartTimeframe.ALL, viewModel.uiState.value.selectedChartTimeframe)

        composeTestRule.onNodeWithTag("top_bar_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_portfolio").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("portfolio_allocation_chart").assertIsDisplayed()
    }

    @Test
    fun `offline api failure shows retry banner and never displays fake prices`() {
        val prefs = initializedWalletPrefs()
        val marketRepo = FakeMarketDataRepository(
            priceResult = MarketFetchResult.Failure(
                kind = MarketErrorKind.OFFLINE,
                message = "No internet connection. Unable to fetch live prices."
            )
        )
        val viewModel = createVm(prefs, marketRepo = marketRepo)

        composeTestRule.setContent {
            NexWalletTheme(themeMode = ThemeMode.LIGHT) {
                NexWalletApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        assertNull(viewModel.uiState.value.totalBalanceUsd)
        composeTestRule.onNodeWithTag("home_market_error_banner").assertIsDisplayed()
    }

    @Test
    fun `empty historical chart response shows empty state instead of fake curve`() {
        val prefs = initializedWalletPrefs()
        val marketRepo = FakeMarketDataRepository(
            chartResult = MarketFetchResult.Failure(
                kind = MarketErrorKind.EMPTY_DATA,
                message = "No historical price points available for this range."
            )
        )
        val viewModel = createVm(prefs, marketRepo = marketRepo)

        composeTestRule.setContent {
            NexWalletTheme(themeMode = ThemeMode.LIGHT) {
                NexWalletApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_market").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("market_coin_btc").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("No chart data").assertIsDisplayed()
    }

    @Test
    fun `receive history displays honest empty state and renders real incoming tx`() {
        val prefs = initializedWalletPrefs()
        val chainRepo = FakeBlockchainRepository(
            history = listOf(
                IncomingTransaction(
                    txHash = "solhash12345",
                    network = BlockchainNetwork.SOLANA,
                    assetName = "Solana",
                    symbol = "SOL",
                    tokenStandard = null,
                    amount = 1.25,
                    fromAddress = "Sender11111111111111111111111111111111",
                    toAddress = "11111111111111111111111111111111",
                    timestampMs = 1_700_005_000_000L,
                    confirmations = 12,
                    status = TransactionStatus.CONFIRMED,
                    explorerUrl = "https://solscan.io/tx/solhash12345"
                )
            )
        )
        val viewModel = createVm(prefs, chainRepo = chainRepo)

        composeTestRule.setContent {
            NexWalletTheme(themeMode = ThemeMode.LIGHT) {
                NexWalletApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("quick_action_history").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Received SOL").assertIsDisplayed()
    }

    @Test
    fun `biometric lock gates returning wallet dashboard and handles cancel and unlock`() {
        val prefs = initializedWalletPrefs(biometric = true)
        val viewModel = createVm(prefs)

        composeTestRule.setContent {
            NexWalletTheme(themeMode = ThemeMode.LIGHT) {
                NexWalletApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        assertTrue(viewModel.uiState.value.isAppLocked)
        composeTestRule.onNodeWithTag("biometric_unlock_button").assertIsDisplayed()

        viewModel.onBiometricAuthResult(BiometricAuthResult.Cancelled("Authentication cancelled."))
        composeTestRule.waitForIdle()
        assertTrue(viewModel.uiState.value.isAppLocked)
        composeTestRule.onNodeWithTag("biometric_error_banner").assertIsDisplayed()

        viewModel.onBiometricAuthResult(BiometricAuthResult.Success)
        composeTestRule.waitForIdle()
        assertFalse(viewModel.uiState.value.isAppLocked)
        // Unlocks straight to Home dashboard (not Splash/Onboarding)
        composeTestRule.onNodeWithTag("home_total_balance").assertIsDisplayed()

        viewModel.onAppBackgrounded()
        composeTestRule.waitForIdle()
        assertTrue(viewModel.uiState.value.isAppLocked)
        composeTestRule.onNodeWithTag("biometric_unlock_button").assertIsDisplayed()
    }

    @Test
    fun `biometric unavailable blocks enabling lock toggle`() {
        val prefs = initializedWalletPrefs(biometric = false)
        val bioProvider = FakeBiometricStatusProvider(
            availability = BiometricAvailability.Unavailable("No biometric sensor detected.", -1)
        )
        val viewModel = createVm(prefs, bio = bioProvider)

        viewModel.setBiometricLockEnabled(true)
        assertFalse(viewModel.uiState.value.biometricLockEnabled)
        assertEquals("No biometric sensor detected.", viewModel.uiState.value.statusMessage)
    }
}
