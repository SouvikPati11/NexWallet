package com.example.core.model

import androidx.compose.runtime.Immutable

/**
 * Supported blockchains. Architecture is modular to support Solana, Polygon, and other
 * EVM/non-EVM chains in future milestones.
 */
enum class BlockchainNetwork(
    val id: String,
    val displayName: String,
    val shortName: String,
    val nativeSymbol: String,
    val derivationPath: String,
    val tokenStandard: String?,
    val isEnabled: Boolean = true,
    val isTestnet: Boolean = true,
    val testnetName: String
) {
    BITCOIN(
        id = "btc",
        displayName = "Bitcoin",
        shortName = "BTC",
        nativeSymbol = "BTC",
        derivationPath = "m/84'/0'/0'/0/0",
        tokenStandard = null,
        testnetName = "Bitcoin Testnet4"
    ),
    ETHEREUM(
        id = "eth",
        displayName = "Ethereum",
        shortName = "ETH",
        nativeSymbol = "ETH",
        derivationPath = "m/44'/60'/0'/0/0",
        tokenStandard = "ERC20",
        testnetName = "Ethereum Sepolia"
    ),
    BNB_SMART_CHAIN(
        id = "bsc",
        displayName = "BNB Smart Chain",
        shortName = "BSC",
        nativeSymbol = "BNB",
        derivationPath = "m/44'/60'/0'/0/0",
        tokenStandard = "BEP20",
        testnetName = "BSC Testnet"
    ),
    TRON(
        id = "tron",
        displayName = "TRON",
        shortName = "TRON",
        nativeSymbol = "TRX",
        derivationPath = "m/44'/195'/0'/0/0",
        tokenStandard = "TRC20",
        testnetName = "TRON Shasta Testnet"
    )
}

data class PlannedNetwork(
    val name: String,
    val symbol: String,
    val standard: String,
    val status: String = "Architecture Ready"
)

val PlannedFutureNetworks = listOf(
    PlannedNetwork("Solana", "SOL", "SPL", "Planned"),
    PlannedNetwork("Polygon", "POL", "ERC20", "Planned")
)

enum class FiatCurrency(val code: String, val symbol: String, val apiParam: String) {
    USD("USD", "\$", "usd"),
    INR("INR", "₹", "inr")
}

@Immutable
data class PricePoint(
    val timestampMs: Long,
    val price: Double
)

@Immutable
data class MarketPriceQuote(
    val coinGeckoId: String,
    val name: String,
    val symbol: String,
    val priceUsd: Double,
    val priceInr: Double,
    val change24hPercent: Double,
    val marketCapUsd: Double?,
    val volume24hUsd: Double?,
    val circulatingSupply: Double?,
    val sparkline7d: List<Double> = emptyList()
)

/**
 * Crypto asset combining:
 * - DEMO/TESTNET wallet balance & address metadata (clearly labeled DEMO in UI).
 * - Public real-time market price data from CoinGecko (nullable when unavailable so fake prices are never substituted).
 */
@Immutable
data class CryptoAsset(
    val id: String,
    val coinGeckoId: String,
    val symbol: String,
    val displaySymbol: String,
    val name: String,
    val network: BlockchainNetwork,
    val tokenStandardLabel: String?,
    val decimals: Int,
    val priceUsd: Double?,
    val priceInr: Double?,
    val change24hPercent: Double?,
    val balance: Double, // DEMO / TESTNET balance
    val receiveAddress: String,
    val networkFeeAssetAmount: Double,
    val networkFeeSymbol: String,
    val sparkline7d: List<Double> = emptyList(),
    val marketCapUsd: String? = null,
    val volume24hUsd: String? = null,
    val circulatingSupply: String? = null,
    val description: String,
    val isStablecoin: Boolean = false
) {
    val hasMarketPrice: Boolean get() = priceUsd != null && priceInr != null
    val valueUsd: Double? get() = priceUsd?.let { balance * it }
    val valueInr: Double? get() = priceInr?.let { balance * it }
    val fullNameWithStandard: String
        get() = if (tokenStandardLabel != null) "$name ($tokenStandardLabel)" else name
}

enum class MarketFilter(val label: String) {
    ALL("All"),
    TOP_GAINERS("Top Gainers"),
    TOP_LOSERS("Top Losers")
}

enum class ChartTimeframe(val label: String, val coinGeckoDays: String) {
    D1("1D", "1"),
    D7("7D", "7"),
    M1("1M", "30"),
    Y1("1Y", "365"),
    ALL("ALL", "max")
}

enum class NetworkEnvironment(val label: String, val description: String) {
    TESTNET("Testnet (Safe Mode)", "Real mainnet broadcasting disabled until security audit completes."),
    MAINNET_LOCKED("Mainnet (Locked)", "Locked during UI & security integration verification.")
}

@Immutable
data class TransactionDraft(
    val asset: CryptoAsset,
    val recipientAddress: String,
    val amount: Double,
    val networkFeeAmount: Double,
    val networkFeeUsd: Double?,
    val networkFeeInr: Double?
) {
    val serviceFeeAmount: Double = 0.0 // NexWallet NEVER charges an extra service fee
    val isNativeFeeAsset: Boolean get() = asset.networkFeeSymbol == asset.symbol
    val totalSendAmount: Double get() = if (isNativeFeeAsset) amount + networkFeeAmount else amount
    val amountUsd: Double? get() = asset.priceUsd?.let { amount * it }
    val amountInr: Double? get() = asset.priceInr?.let { amount * it }
    val totalUsd: Double?
        get() = if (amountUsd != null && networkFeeUsd != null) amountUsd!! + networkFeeUsd else amountUsd
    val totalInr: Double?
        get() = if (amountInr != null && networkFeeInr != null) amountInr!! + networkFeeInr else amountInr
}
