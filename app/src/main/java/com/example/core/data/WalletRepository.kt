package com.example.core.data

import com.example.core.model.BlockchainNetwork
import com.example.core.model.CryptoAsset
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

interface WalletRepository {
    val isDemoWallet: Boolean
    suspend fun loadDemoWalletAssets(): List<CryptoAsset>
}

/**
 * Holds ONLY clearly labeled DEMO / TESTNET wallet balances, addresses, and network fee metadata.
 * Market prices (`priceUsd`, `priceInr`, `change24hPercent`, `sparkline7d`) are initialized to null/empty
 * and populated EXCLUSIVELY from real CoinGecko market responses (never faked on API failure!).
 */
class DemoTestnetWalletRepository : WalletRepository {
    override val isDemoWallet: Boolean = true

    override suspend fun loadDemoWalletAssets(): List<CryptoAsset> = listOf(
        CryptoAsset(
            id = "btc",
            coinGeckoId = "bitcoin",
            symbol = "BTC",
            displaySymbol = "BTC",
            name = "Bitcoin",
            network = BlockchainNetwork.BITCOIN,
            tokenStandardLabel = null,
            decimals = 8,
            priceUsd = null,
            priceInr = null,
            change24hPercent = null,
            balance = 0.0125,
            receiveAddress = "tb1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh",
            networkFeeAssetAmount = 0.00001,
            networkFeeSymbol = "BTC",
            description = "Bitcoin is the first decentralized peer-to-peer digital currency secured by proof-of-work consensus."
        ),
        CryptoAsset(
            id = "eth",
            coinGeckoId = "ethereum",
            symbol = "ETH",
            displaySymbol = "ETH",
            name = "Ethereum",
            network = BlockchainNetwork.ETHEREUM,
            tokenStandardLabel = null,
            decimals = 18,
            priceUsd = null,
            priceInr = null,
            change24hPercent = null,
            balance = 0.285,
            receiveAddress = "0x71C7656EC7ab88b098defB751B7401B5f6d8976F",
            networkFeeAssetAmount = 0.00042,
            networkFeeSymbol = "ETH",
            description = "Ethereum is a global smart-contract blockchain powering decentralized finance, tokens, and Web3 apps."
        ),
        CryptoAsset(
            id = "bnb",
            coinGeckoId = "binancecoin",
            symbol = "BNB",
            displaySymbol = "BNB",
            name = "BNB",
            network = BlockchainNetwork.BNB_SMART_CHAIN,
            tokenStandardLabel = null,
            decimals = 18,
            priceUsd = null,
            priceInr = null,
            change24hPercent = null,
            balance = 0.45,
            receiveAddress = "0x71C7656EC7ab88b098defB751B7401B5f6d8976F",
            networkFeeAssetAmount = 0.00015,
            networkFeeSymbol = "BNB",
            description = "BNB powers the BNB Smart Chain ecosystem with fast finality and low network gas costs."
        ),
        CryptoAsset(
            id = "trx",
            coinGeckoId = "tron",
            symbol = "TRX",
            displaySymbol = "TRX",
            name = "TRON",
            network = BlockchainNetwork.TRON,
            tokenStandardLabel = null,
            decimals = 6,
            priceUsd = null,
            priceInr = null,
            change24hPercent = null,
            balance = 420.0,
            receiveAddress = "TNPeeaaFB7K9cmo4uQpcU32zGK8G1NYqeL",
            networkFeeAssetAmount = 1.1,
            networkFeeSymbol = "TRX",
            description = "TRON is a high-throughput Layer-1 blockchain widely used for fast stablecoin settlements."
        ),
        CryptoAsset(
            id = "usdt_erc20",
            coinGeckoId = "tether",
            symbol = "USDT",
            displaySymbol = "USDT ERC20",
            name = "Tether",
            network = BlockchainNetwork.ETHEREUM,
            tokenStandardLabel = "ERC20",
            decimals = 6,
            priceUsd = null,
            priceInr = null,
            change24hPercent = null,
            balance = 140.0,
            receiveAddress = "0x71C7656EC7ab88b098defB751B7401B5f6d8976F",
            networkFeeAssetAmount = 0.00065,
            networkFeeSymbol = "ETH",
            description = "USD-pegged Tether stablecoin deployed on Ethereum Mainnet / Sepolia (ERC20).",
            isStablecoin = true
        ),
        CryptoAsset(
            id = "usdt_bep20",
            coinGeckoId = "tether",
            symbol = "USDT",
            displaySymbol = "USDT BEP20",
            name = "Tether",
            network = BlockchainNetwork.BNB_SMART_CHAIN,
            tokenStandardLabel = "BEP20",
            decimals = 18,
            priceUsd = null,
            priceInr = null,
            change24hPercent = null,
            balance = 85.0,
            receiveAddress = "0x71C7656EC7ab88b098defB751B7401B5f6d8976F",
            networkFeeAssetAmount = 0.00018,
            networkFeeSymbol = "BNB",
            description = "USD-pegged Tether stablecoin on BNB Smart Chain (BEP20) with minimal gas costs.",
            isStablecoin = true
        ),
        CryptoAsset(
            id = "usdt_trc20",
            coinGeckoId = "tether",
            symbol = "USDT",
            displaySymbol = "USDT TRC20",
            name = "Tether",
            network = BlockchainNetwork.TRON,
            tokenStandardLabel = "TRC20",
            decimals = 6,
            priceUsd = null,
            priceInr = null,
            change24hPercent = null,
            balance = 125.0,
            receiveAddress = "TNPeeaaFB7K9cmo4uQpcU32zGK8G1NYqeL",
            networkFeeAssetAmount = 13.4,
            networkFeeSymbol = "TRX",
            description = "USD-pegged Tether stablecoin on the TRON network (TRC20).",
            isStablecoin = true
        )
    )
}

object CurrencyFormatter {
    fun formatUsd(value: Double, decimals: Int = 2): String {
        val pattern = if (decimals <= 0) "#,##0" else "#,##0.${"0".repeat(decimals)}"
        val symbols = DecimalFormatSymbols(Locale.US)
        return "\$${DecimalFormat(pattern, symbols).format(value)}"
    }

    fun formatSmartUsd(value: Double): String = when {
        value >= 1.0 -> formatUsd(value, 2)
        value >= 0.01 -> formatUsd(value, 4)
        else -> formatUsd(value, 6)
    }

    fun formatCompactUsd(value: Double?): String {
        if (value == null || value <= 0.0) return "—"
        return when {
            value >= 1_000_000_000_000.0 -> String.format(Locale.US, "\$%.2fT", value / 1_000_000_000_000.0)
            value >= 1_000_000_000.0 -> String.format(Locale.US, "\$%.2fB", value / 1_000_000_000.0)
            value >= 1_000_000.0 -> String.format(Locale.US, "\$%.2fM", value / 1_000_000.0)
            else -> formatUsd(value, 0)
        }
    }

    fun formatCompactSupply(value: Double?, symbol: String): String {
        if (value == null || value <= 0.0) return "—"
        return when {
            value >= 1_000_000_000.0 -> String.format(Locale.US, "%.2fB %s", value / 1_000_000_000.0, symbol)
            value >= 1_000_000.0 -> String.format(Locale.US, "%.2fM %s", value / 1_000_000.0, symbol)
            else -> "${formatCrypto(value, 0)} $symbol"
        }
    }

    /**
     * Formats INR using standard Indian numbering system (e.g. ₹1,05,872.32).
     */
    fun formatInr(value: Double, decimals: Int = 2): String {
        val negative = value < 0
        val absValue = abs(value)
        val raw = String.format(Locale.US, "%.${decimals}f", absValue)
        val dotIndex = raw.indexOf('.')
        val integerPart = if (dotIndex >= 0) raw.substring(0, dotIndex) else raw
        val fractionPart = if (dotIndex >= 0) raw.substring(dotIndex) else ""
        val grouped = groupIndian(integerPart)
        return "${if (negative) "-" else ""}₹$grouped$fractionPart"
    }

    fun formatSmartInr(value: Double): String =
        if (value >= 1000.0) formatInr(value, 0) else formatInr(value, 2)

    private fun groupIndian(digits: String): String {
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val remaining = digits.dropLast(3)
        val sb = StringBuilder()
        var count = 0
        for (i in remaining.length - 1 downTo 0) {
            sb.append(remaining[i])
            count++
            if (count == 2 && i != 0) {
                sb.append(',')
                count = 0
            }
        }
        return sb.reverse().toString() + "," + lastThree
    }

    fun formatCrypto(value: Double, maxDecimals: Int = 6): String {
        val pattern = "#,##0.${"#".repeat(maxDecimals)}"
        return DecimalFormat(pattern, DecimalFormatSymbols(Locale.US)).format(value)
    }

    fun formatPercent(value: Double): String {
        val sign = if (value >= 0) "+" else ""
        return "$sign${String.format(Locale.US, "%.2f", value)}%"
    }

    fun formatTime(timestampMs: Long): String {
        if (timestampMs <= 0L) return "—"
        return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestampMs))
    }

    fun formatChartDateTime(timestampMs: Long, isShortRange: Boolean): String {
        val pattern = if (isShortRange) "dd MMM, HH:mm" else "dd MMM yyyy"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestampMs))
    }

    fun shortenAddress(address: String, prefix: Int = 8, suffix: Int = 6): String {
        if (address.length <= prefix + suffix + 3) return address
        return "${address.take(prefix)}...${address.takeLast(suffix)}"
    }
}
