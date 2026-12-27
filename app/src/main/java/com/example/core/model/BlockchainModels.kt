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

/**
 * Registry of planned future networks to keep architecture extensible without dead-end UI.
 */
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

@Immutable
data class CryptoAsset(
    val id: String,
    val symbol: String,
    val displaySymbol: String,
    val name: String,
    val network: BlockchainNetwork,
    val tokenStandardLabel: String?,
    val decimals: Int,
    val priceUsd: Double,
    val priceInr: Double,
    val change24hPercent: Double,
    val balance: Double,
    val receiveAddress: String,
    val networkFeeAssetAmount: Double,
    val networkFeeSymbol: String,
    val networkFeeUsd: Double,
    val networkFeeInr: Double,
    val sparkline7d: List<Double>,
    val marketCapUsd: String,
    val volume24hUsd: String,
    val circulatingSupply: String,
    val description: String,
    val isStablecoin: Boolean = false
) {
    val valueUsd: Double get() = balance * priceUsd
    val valueInr: Double get() = balance * priceInr
    val fullNameWithStandard: String
        get() = if (tokenStandardLabel != null) "$name ($tokenStandardLabel)" else name
}

enum class MarketFilter(val label: String) {
    ALL("All"),
    TOP_GAINERS("Top Gainers"),
    TOP_LOSERS("Top Losers")
}

enum class ChartTimeframe(val label: String) {
    H24("24H"),
    D7("7D"),
    M1("1M"),
    Y1("1Y")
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
    val networkFeeUsd: Double,
    val networkFeeInr: Double
) {
    val serviceFeeAmount: Double = 0.0 // IMPORTANT: NexWallet NEVER charges an extra service fee
    val isNativeFeeAsset: Boolean get() = asset.networkFeeSymbol == asset.symbol
    val totalSendAmount: Double get() = if (isNativeFeeAsset) amount + networkFeeAmount else amount
    val amountUsd: Double get() = amount * asset.priceUsd
    val amountInr: Double get() = amount * asset.priceInr
    val totalUsd: Double get() = amountUsd + networkFeeUsd
    val totalInr: Double get() = amountInr + networkFeeInr
}
