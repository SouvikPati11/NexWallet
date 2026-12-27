package com.example.core.model

import androidx.compose.runtime.Immutable
import com.example.core.data.MarketErrorKind
import com.example.core.security.BiometricAvailability
import com.example.ui.theme.ThemeMode

sealed interface UiDataState<out T> {
    data object Loading : UiDataState<Nothing>
    data class Success<T>(val data: T) : UiDataState<T>
    data class Error(val message: String) : UiDataState<Nothing>
}

sealed interface MarketStatus {
    data object Loading : MarketStatus
    data class Live(val updatedAtMs: Long) : MarketStatus
    data class Cached(val updatedAtMs: Long, val errorMessage: String, val errorKind: MarketErrorKind) : MarketStatus
    data class Error(val message: String, val errorKind: MarketErrorKind) : MarketStatus
}

sealed interface ChartState {
    data object Idle : ChartState
    data object Loading : ChartState
    data class Loaded(val points: List<PricePoint>, val updatedAtMs: Long) : ChartState
    data class Empty(val message: String) : ChartState
    data class Error(val message: String, val errorKind: MarketErrorKind) : ChartState
}

@Immutable
data class MainUiState(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val onboardingCompleted: Boolean = false,
    val walletInitialized: Boolean = false,
    val walletLabel: String = "Main Wallet",
    val userName: String = "Souvik",
    val isBalanceVisible: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val isAppLocked: Boolean = false,
    val biometricAvailability: BiometricAvailability = BiometricAvailability.Available,
    val lockAuthError: String? = null,
    val isVaultEncrypted: Boolean = false,
    val isDemoWallet: Boolean = true,
    val networkEnvironment: NetworkEnvironment = NetworkEnvironment.TESTNET,
    val assets: List<CryptoAsset> = emptyList(),
    val marketStatus: MarketStatus = MarketStatus.Loading,
    val isRefreshingMarket: Boolean = false,
    val marketSearchQuery: String = "",
    val selectedMarketFilter: MarketFilter = MarketFilter.ALL,
    val selectedChartTimeframe: ChartTimeframe = ChartTimeframe.D7,
    val selectedChartCurrency: FiatCurrency = FiatCurrency.USD,
    val chartState: ChartState = ChartState.Idle,
    val selectedSendAssetId: String = "btc",
    val selectedReceiveAssetId: String = "btc",
    val generatedRecoveryPhrase: List<String> = emptyList(),
    val statusMessage: String? = null
) {
    val hasLiveOrCachedPrices: Boolean
        get() = assets.any { it.hasMarketPrice }

    val totalBalanceUsd: Double?
        get() {
            if (!hasLiveOrCachedPrices) return null
            return assets.sumOf { it.valueUsd ?: 0.0 }
        }

    val totalBalanceInr: Double?
        get() {
            if (!hasLiveOrCachedPrices) return null
            return assets.sumOf { it.valueInr ?: 0.0 }
        }

    val portfolio24hChangePercent: Double?
        get() {
            val total = totalBalanceUsd ?: return null
            if (total <= 0.0) return null
            val weighted = assets.sumOf { (it.valueUsd ?: 0.0) * (it.change24hPercent ?: 0.0) }
            return weighted / total
        }

    /**
     * Canonical 5 market coins: BTC, ETH, BNB, TRX, USDT.
     */
    val marketCoins: List<CryptoAsset>
        get() {
            val primaryIds = listOf("btc", "eth", "bnb", "trx", "usdt_erc20")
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
            return when (selectedMarketFilter) {
                MarketFilter.ALL -> bySearch
                MarketFilter.TOP_GAINERS -> bySearch.sortedByDescending { it.change24hPercent ?: Double.NEGATIVE_INFINITY }
                MarketFilter.TOP_LOSERS -> bySearch.sortedBy { it.change24hPercent ?: Double.POSITIVE_INFINITY }
            }
        }
}
