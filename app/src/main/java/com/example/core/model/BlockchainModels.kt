package com.example.core.model

import androidx.compose.runtime.Immutable

/**
 * Supported Mainnet blockchains in NexWallet.
 * Mainnet read-only balances, fees, and incoming transaction history use real public providers.
 * Mainnet transaction broadcasting stays strictly gated until signing & security tests pass.
 */
enum class BlockchainNetwork(
    val id: String,
    val displayName: String,
    val shortName: String,
    val nativeSymbol: String,
    val derivationPath: String,
    val tokenStandard: String?,
    val explorerName: String,
    val addressExplorerBase: String,
    val txExplorerBase: String,
    val mainnetBroadcastingEnabled: Boolean = false
) {
    BITCOIN(
        id = "btc",
        displayName = "Bitcoin",
        shortName = "BTC",
        nativeSymbol = "BTC",
        derivationPath = "m/84'/0'/0'/0/0",
        tokenStandard = null,
        explorerName = "Mempool.space",
        addressExplorerBase = "https://mempool.space/address/",
        txExplorerBase = "https://mempool.space/tx/"
    ),
    ETHEREUM(
        id = "eth",
        displayName = "Ethereum",
        shortName = "ETH",
        nativeSymbol = "ETH",
        derivationPath = "m/44'/60'/0'/0/0",
        tokenStandard = "ERC20",
        explorerName = "Etherscan",
        addressExplorerBase = "https://etherscan.io/address/",
        txExplorerBase = "https://etherscan.io/tx/"
    ),
    BNB_SMART_CHAIN(
        id = "bsc",
        displayName = "BNB Smart Chain",
        shortName = "BSC",
        nativeSymbol = "BNB",
        derivationPath = "m/44'/60'/0'/0/0",
        tokenStandard = "BEP20",
        explorerName = "BscScan",
        addressExplorerBase = "https://bscscan.com/address/",
        txExplorerBase = "https://bscscan.com/tx/"
    ),
    TRON(
        id = "tron",
        displayName = "TRON",
        shortName = "TRON",
        nativeSymbol = "TRX",
        derivationPath = "m/44'/195'/0'/0/0",
        tokenStandard = "TRC20",
        explorerName = "TronScan",
        addressExplorerBase = "https://tronscan.org/#/address/",
        txExplorerBase = "https://tronscan.org/#/transaction/"
    ),
    SOLANA(
        id = "sol",
        displayName = "Solana",
        shortName = "SOL",
        nativeSymbol = "SOL",
        derivationPath = "m/44'/501'/0'/0'",
        tokenStandard = "SPL",
        explorerName = "Solscan",
        addressExplorerBase = "https://solscan.io/account/",
        txExplorerBase = "https://solscan.io/tx/"
    )
}

/**
 * Supported display fiat currencies. DEFAULT = USD ($).
 */
enum class FiatCurrency(
    val code: String,
    val displayName: String,
    val symbol: String,
    val apiParam: String,
    val defaultDecimals: Int = 2
) {
    USD("USD", "US Dollar", "\$", "usd", 2),
    INR("INR", "Indian Rupee", "₹", "inr", 2),
    EUR("EUR", "Euro", "€", "eur", 2),
    GBP("GBP", "British Pound", "£", "gbp", 2),
    AED("AED", "UAE Dirham", "AED ", "aed", 2),
    CAD("CAD", "Canadian Dollar", "CA\$", "cad", 2),
    AUD("AUD", "Australian Dollar", "A\$", "aud", 2),
    JPY("JPY", "Japanese Yen", "¥", "jpy", 0),
    CHF("CHF", "Swiss Franc", "CHF ", "chf", 2),
    SGD("SGD", "Singapore Dollar", "S\$", "sgd", 2);

    companion object {
        val DEFAULT: FiatCurrency = USD
        fun fromCode(code: String?): FiatCurrency =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: DEFAULT
    }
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
    val pricesByFiat: Map<String, Double>,
    val change24hPercent: Double,
    val marketCapUsd: Double?,
    val volume24hUsd: Double?,
    val circulatingSupply: Double?,
    val sparkline7d: List<Double> = emptyList()
) {
    fun priceIn(currency: FiatCurrency, fxRates: Map<String, Double> = emptyMap()): Double? {
        pricesByFiat[currency.code]?.let { return it }
        if (currency == FiatCurrency.USD) return priceUsd
        val rate = fxRates[currency.code] ?: return null
        return priceUsd * rate
    }
}

enum class AssetBalanceStatus {
    NOT_SYNCED,
    SYNCING,
    SYNCED,
    ERROR,
    NO_ADDRESS
}

/**
 * Real cryptocurrency asset entry combining:
 * - Derived/imported public wallet address and live on-chain balance (null when not synced or unavailable).
 * - Public real-time market price data from CoinGecko (nullable when unavailable; never fabricated).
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
    val contractAddress: String? = null,
    val decimals: Int,
    val priceUsd: Double? = null,
    val pricesByFiat: Map<String, Double> = emptyMap(),
    val change24hPercent: Double? = null,
    val balance: Double? = null,
    val balanceStatus: AssetBalanceStatus = AssetBalanceStatus.NO_ADDRESS,
    val balanceError: String? = null,
    val receiveAddress: String = "",
    val networkFeeAssetAmount: Double? = null,
    val networkFeeSymbol: String,
    val networkFeeLabel: String? = null,
    val sparkline7d: List<Double> = emptyList(),
    val marketCapUsdRaw: Double? = null,
    val volume24hUsdRaw: Double? = null,
    val circulatingSupplyRaw: Double? = null,
    val description: String,
    val isStablecoin: Boolean = false
) {
    val hasMarketPrice: Boolean get() = priceUsd != null && priceUsd > 0.0

    fun priceIn(currency: FiatCurrency, fxRates: Map<String, Double> = emptyMap()): Double? {
        pricesByFiat[currency.code]?.let { return it }
        if (currency == FiatCurrency.USD) return priceUsd
        val usd = priceUsd ?: return null
        val rate = fxRates[currency.code] ?: return null
        return usd * rate
    }

    fun valueIn(currency: FiatCurrency, fxRates: Map<String, Double> = emptyMap()): Double? {
        val bal = balance ?: return null
        val price = priceIn(currency, fxRates) ?: return null
        return bal * price
    }

    val valueUsd: Double? get() = valueIn(FiatCurrency.USD)

    val fullNameWithStandard: String
        get() = if (tokenStandardLabel != null) "$name ($tokenStandardLabel)" else name
}

enum class MarketFilter(val label: String) {
    ALL("All"),
    FAVORITES("Watchlist"),
    TOP_GAINERS("Top Gainers"),
    TOP_LOSERS("Top Losers")
}

enum class MarketSortOption(val label: String) {
    MARKET_CAP("Market Cap"),
    PRICE("Price"),
    CHANGE_24H("24h %")
}

enum class ChartTimeframe(val label: String, val coinGeckoDays: String) {
    D1("1D", "1"),
    D7("7D", "7"),
    M1("1M", "30"),
    Y1("1Y", "365"),
    ALL("ALL", "max")
}

enum class TransactionStatus(val label: String) {
    PENDING("Pending"),
    CONFIRMED("Confirmed"),
    FAILED("Failed")
}

/**
 * Actual incoming blockchain transaction record fetched from verified public blockchain explorers/RPCs.
 * Never populated with sample/fabricated entries.
 */
@Immutable
data class IncomingTransaction(
    val txHash: String,
    val network: BlockchainNetwork,
    val assetName: String,
    val symbol: String,
    val tokenStandard: String? = null,
    val amount: Double,
    val fromAddress: String?,
    val toAddress: String,
    val timestampMs: Long,
    val confirmations: Int? = null,
    val status: TransactionStatus,
    val explorerUrl: String
) {
    val uniqueKey: String
        get() = "${network.id}:${txHash.lowercase()}:${symbol.uppercase()}:${tokenStandard.orEmpty()}"
}

@Immutable
data class TransactionDraft(
    val asset: CryptoAsset,
    val recipientAddress: String,
    val amount: Double,
    val currency: FiatCurrency,
    val networkFeeAmount: Double?,
    val networkFeeFiat: Double?,
    val assetPriceFiat: Double?
) {
    val serviceFeeAmount: Double = 0.0 // NexWallet NEVER charges an extra service fee
    val isNativeFeeAsset: Boolean get() = asset.networkFeeSymbol == asset.symbol
    val totalSendAmount: Double?
        get() = when {
            !isNativeFeeAsset -> amount
            networkFeeAmount != null -> amount + networkFeeAmount
            else -> null
        }
    val amountFiat: Double? get() = assetPriceFiat?.let { amount * it }
    val totalFiat: Double?
        get() = if (amountFiat != null && networkFeeFiat != null) amountFiat!! + networkFeeFiat else amountFiat
}
