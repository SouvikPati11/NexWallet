package com.example.core.model

import androidx.compose.runtime.Immutable
import com.example.ui.theme.ThemeMode

sealed interface UiDataState<out T> {
    data object Loading : UiDataState<Nothing>
    data class Success<T>(val data: T) : UiDataState<T>
    data class Error(val message: String) : UiDataState<Nothing>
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
    val isVaultEncrypted: Boolean = false,
    val isDemoData: Boolean = true,
    val networkEnvironment: NetworkEnvironment = NetworkEnvironment.TESTNET,
    val assetsState: UiDataState<List<CryptoAsset>> = UiDataState.Loading,
    val marketSearchQuery: String = "",
    val selectedMarketFilter: MarketFilter = MarketFilter.ALL,
    val selectedChartTimeframe: ChartTimeframe = ChartTimeframe.D7,
    val selectedSendAssetId: String = "btc",
    val selectedReceiveAssetId: String = "btc",
    val generatedRecoveryPhrase: List<String> = emptyList(),
    val statusMessage: String? = null
) {
    val assets: List<CryptoAsset>
        get() = (assetsState as? UiDataState.Success)?.data.orEmpty()

    val totalBalanceUsd: Double
        get() = assets.sumOf { it.valueUsd }

    val totalBalanceInr: Double
        get() = assets.sumOf { it.valueInr }

    val portfolio24hChangePercent: Double
        get() {
            val total = totalBalanceUsd
            if (total <= 0.0) return 0.0
            val weighted = assets.sumOf { it.valueUsd * it.change24hPercent }
            return weighted / total
        }

    /**
     * Aggregated market coins: BTC, ETH, BNB, TRX, and USDT (canonical 5 market rows).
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
                MarketFilter.TOP_GAINERS -> bySearch.sortedByDescending { it.change24hPercent }
                MarketFilter.TOP_LOSERS -> bySearch.sortedBy { it.change24hPercent }
            }
        }
}
