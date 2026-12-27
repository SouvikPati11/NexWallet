package com.example.core.model

import androidx.compose.runtime.Immutable
import com.example.core.data.MarketErrorKind
import com.example.core.security.BiometricAvailability
import com.example.ui.theme.ThemeMode

sealed interface MarketStatus {
    data object Loading : MarketStatus
    data class Live(val updatedAtMs: Long) : MarketStatus
    data class Cached(
        val updatedAtMs: Long,
        val errorMessage: String,
        val errorKind: MarketErrorKind
    ) : MarketStatus
    data class Error(val message: String, val errorKind: MarketErrorKind) : MarketStatus
}

sealed interface ChartState {
    data object Idle : ChartState
    data object Loading : ChartState
    data class Loaded(
        val points: List<PricePoint>,
        val updatedAtMs: Long,
        val isStale: Boolean = false,
        val sourceNote: String? = null
    ) : ChartState
    data class Empty(val message: String) : ChartState
    data class Error(val message: String, val errorKind: MarketErrorKind) : ChartState
}

sealed interface ExchangeRateStatus {
    data object Loading : ExchangeRateStatus
    data class Live(val updatedAtMs: Long, val rates: Map<String, Double>) : ExchangeRateStatus
    data class Cached(val updatedAtMs: Long, val rates: Map<String, Double>, val warning: String) : ExchangeRateStatus
    data class Error(val message: String) : ExchangeRateStatus
}

@Immutable
data class MainUiState(
    val isPreferencesLoaded: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val selectedFiatCurrency: FiatCurrency = FiatCurrency.DEFAULT, // USD default
    val fxRates: Map<String, Double> = mapOf("USD" to 1.0),
    val exchangeRateStatus: ExchangeRateStatus = ExchangeRateStatus.Loading,
    val onboardingCompleted: Boolean = false,
    val walletInitialized: Boolean = false,
    val walletLabel: String = "Main Wallet",
    val walletIntegrityError: String? = null,
    val walletAddresses: Map<BlockchainNetwork, String> = emptyMap(),
    val isBalanceVisible: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val isAppLocked: Boolean = false,
    val biometricAvailability: BiometricAvailability = BiometricAvailability.Available,
    val lockAuthError: String? = null,
    val isVaultEncrypted: Boolean = false,
    val assets: List<CryptoAsset> = emptyList(),
    val isRefreshingBalances: Boolean = false,
    val lastBalanceSyncMs: Long = 0L,
    val balanceSyncError: String? = null,
    val marketStatus: MarketStatus = MarketStatus.Loading,
    val isRefreshingMarket: Boolean = false,
    val marketSearchQuery: String = "",
    val selectedMarketFilter: MarketFilter = MarketFilter.ALL,
    val selectedMarketSort: MarketSortOption = MarketSortOption.MARKET_CAP,
    val favoriteCoinIds: Set<String> = emptySet(),
    val selectedChartTimeframe: ChartTimeframe = ChartTimeframe.D7,
    val selectedChartCurrency: FiatCurrency = FiatCurrency.DEFAULT,
    val chartState: ChartState = ChartState.Idle,
    val receiveHistory: List<IncomingTransaction> = emptyList(),
    val receiveHistoryFilter: BlockchainNetwork? = null,
    val isLoadingReceiveHistory: Boolean = false,
    val isLoadingMoreReceiveHistory: Boolean = false,
    val receiveHistoryError: String? = null,
    val receiveHistoryLastSyncMs: Long = 0L,
    val hasMoreReceiveHistory: Boolean = false,
    val selectedSendAssetId: String = "btc",
    val selectedReceiveAssetId: String = "btc",
    val generatedRecoveryPhrase: List<String> = emptyList(),
    val bip39Ready: Boolean = false,
    val statusMessage: String? = null
) {
    val hasLiveOrCachedPrices: Boolean
        get() = assets.any { it.hasMarketPrice }

    val hasAnySyncedBalance: Boolean
        get() = assets.any { it.balance != null }

    fun totalBalanceIn(currency: FiatCurrency): Double? {
        if (!hasAnySyncedBalance || !hasLiveOrCachedPrices) return null
        val values = assets.mapNotNull { it.valueIn(currency, fxRates) }
        return if (values.isEmpty()) null else values.sum()
    }

    val totalBalanceSelectedFiat: Double?
        get() = totalBalanceIn(selectedFiatCurrency)

    val totalBalanceUsd: Double?
        get() = totalBalanceIn(FiatCurrency.USD)

    val portfolio24hChangePercent: Double?
        get() {
            val total = totalBalanceUsd ?: return null
            if (total <= 0.0) return null
            val weighted = assets.sumOf { (it.valueUsd ?: 0.0) * (it.change24hPercent ?: 0.0) }
            return weighted / total
        }

    /**
     * Canonical 6 market coins: BTC, ETH, BNB, TRX, USDT, SOL.
     */
    val marketCoins: List<CryptoAsset>
        get() {
            val primaryIds = listOf("btc", "eth", "bnb", "trx", "usdt_erc20", "sol")
            val byId = assets.associateBy { it.id }
            return primaryIds.mapNotNull { byId[it] }
        }

    val filteredMarketCoins: List<CryptoAsset>
        get() {
            val query = marketSearchQuery.trim().lowercase()
            val bySearch = marketCoins.filter { coin ->
                query.isEmpty() ||
                    coin.name.lowercase().contains(query) ||
                    coin.symbol.lowercase().contains(query) ||
                    coin.network.displayName.lowercase().contains(query)
            }
            val byFilter = when (selectedMarketFilter) {
                MarketFilter.ALL -> bySearch
                MarketFilter.FAVORITES -> bySearch.filter { favoriteCoinIds.contains(it.coinGeckoId) }
                MarketFilter.TOP_GAINERS -> bySearch.filter { (it.change24hPercent ?: 0.0) >= 0.0 }
                MarketFilter.TOP_LOSERS -> bySearch.filter { (it.change24hPercent ?: 0.0) < 0.0 }
            }
            return when (selectedMarketSort) {
                MarketSortOption.MARKET_CAP -> byFilter.sortedByDescending { it.marketCapUsdRaw ?: Double.NEGATIVE_INFINITY }
                MarketSortOption.PRICE -> byFilter.sortedByDescending { it.priceIn(selectedFiatCurrency, fxRates) ?: Double.NEGATIVE_INFINITY }
                MarketSortOption.CHANGE_24H -> byFilter.sortedByDescending { it.change24hPercent ?: Double.NEGATIVE_INFINITY }
            }
        }

    val filteredReceiveHistory: List<IncomingTransaction>
        get() {
            val filter = receiveHistoryFilter ?: return receiveHistory
            return receiveHistory.filter { it.network == filter }
        }
}
