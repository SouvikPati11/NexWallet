package com.example.core.data

import com.example.core.model.BlockchainNetwork
import com.example.core.model.CryptoAsset
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

interface WalletRepository {
    val isDemoData: Boolean
    val usdToInrRate: Double
    suspend fun loadAssets(): List<CryptoAsset>
}

/**
 * Clearly labeled Demo / Testnet dataset for UI development and navigation verification.
 * Real blockchain RPC providers and live market APIs remain disabled until security &
 * integration verification completes.
 *
 * Notice all 7 initial assets required by NexWallet are represented:
 * BTC, ETH, BNB, TRX, USDT (ERC20), USDT (BEP20), USDT (TRC20).
 */
class DemoTestnetWalletRepository : WalletRepository {
    override val isDemoData: Boolean = true
    override val usdToInrRate: Double = 85.10

    override suspend fun loadAssets(): List<CryptoAsset> = listOf(
        CryptoAsset(
            id = "btc",
            symbol = "BTC",
            displaySymbol = "BTC",
            name = "Bitcoin",
            network = BlockchainNetwork.BITCOIN,
            tokenStandardLabel = null,
            decimals = 8,
            priceUsd = 96430.12,
            priceInr = 8206203.21,
            change24hPercent = 2.72,
            balance = 0.0125,
            receiveAddress = "tb1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh",
            networkFeeAssetAmount = 0.00001,
            networkFeeSymbol = "BTC",
            networkFeeUsd = 0.96,
            networkFeeInr = 81.87,
            sparkline7d = listOf(92100.0, 93400.0, 92850.0, 94300.0, 93900.0, 95600.0, 96430.12),
            marketCapUsd = "\$1.91T",
            volume24hUsd = "\$38.4B",
            circulatingSupply = "19.8M BTC",
            description = "Bitcoin is the first decentralized peer-to-peer digital currency secured by proof-of-work consensus."
        ),
        CryptoAsset(
            id = "eth",
            symbol = "ETH",
            displaySymbol = "ETH",
            name = "Ethereum",
            network = BlockchainNetwork.ETHEREUM,
            tokenStandardLabel = null,
            decimals = 18,
            priceUsd = 3630.45,
            priceInr = 308951.30,
            change24hPercent = 3.21,
            balance = 0.285,
            receiveAddress = "0x71C7656EC7ab88b098defB751B7401B5f6d8976F",
            networkFeeAssetAmount = 0.00042,
            networkFeeSymbol = "ETH",
            networkFeeUsd = 1.52,
            networkFeeInr = 129.76,
            sparkline7d = listOf(3420.0, 3490.0, 3465.0, 3530.0, 3510.0, 3590.0, 3630.45),
            marketCapUsd = "\$437.2B",
            volume24hUsd = "\$19.6B",
            circulatingSupply = "120.4M ETH",
            description = "Ethereum is a global smart-contract blockchain powering decentralized finance, tokens, and Web3 apps."
        ),
        CryptoAsset(
            id = "bnb",
            symbol = "BNB",
            displaySymbol = "BNB",
            name = "BNB",
            network = BlockchainNetwork.BNB_SMART_CHAIN,
            tokenStandardLabel = null,
            decimals = 18,
            priceUsd = 720.32,
            priceInr = 61299.23,
            change24hPercent = 1.87,
            balance = 0.45,
            receiveAddress = "0x71C7656EC7ab88b098defB751B7401B5f6d8976F",
            networkFeeAssetAmount = 0.00015,
            networkFeeSymbol = "BNB",
            networkFeeUsd = 0.11,
            networkFeeInr = 9.19,
            sparkline7d = listOf(695.0, 704.0, 701.0, 712.0, 708.0, 717.0, 720.32),
            marketCapUsd = "\$103.8B",
            volume24hUsd = "\$2.4B",
            circulatingSupply = "144.0M BNB",
            description = "BNB powers the BNB Smart Chain ecosystem with fast finality and low network gas costs."
        ),
        CryptoAsset(
            id = "trx",
            symbol = "TRX",
            displaySymbol = "TRX",
            name = "TRON",
            network = BlockchainNetwork.TRON,
            tokenStandardLabel = null,
            decimals = 6,
            priceUsd = 0.2731,
            priceInr = 23.24,
            change24hPercent = -0.95,
            balance = 420.0,
            receiveAddress = "TNPeeaaFB7K9cmo4uQpcU32zGK8G1NYqeL",
            networkFeeAssetAmount = 1.1,
            networkFeeSymbol = "TRX",
            networkFeeUsd = 0.30,
            networkFeeInr = 25.56,
            sparkline7d = listOf(0.281, 0.279, 0.276, 0.278, 0.275, 0.274, 0.2731),
            marketCapUsd = "\$23.5B",
            volume24hUsd = "\$1.1B",
            circulatingSupply = "86.1B TRX",
            description = "TRON is a high-throughput Layer-1 blockchain widely used for fast stablecoin settlements."
        ),
        CryptoAsset(
            id = "usdt_erc20",
            symbol = "USDT",
            displaySymbol = "USDT ERC20",
            name = "Tether USD",
            network = BlockchainNetwork.ETHEREUM,
            tokenStandardLabel = "ERC20",
            decimals = 6,
            priceUsd = 1.00,
            priceInr = 85.10,
            change24hPercent = 0.01,
            balance = 140.0,
            receiveAddress = "0x71C7656EC7ab88b098defB751B7401B5f6d8976F",
            networkFeeAssetAmount = 0.00065,
            networkFeeSymbol = "ETH",
            networkFeeUsd = 2.36,
            networkFeeInr = 200.82,
            sparkline7d = listOf(0.9998, 1.0001, 0.9999, 1.0000, 1.0002, 0.9999, 1.0000),
            marketCapUsd = "\$139.2B",
            volume24hUsd = "\$64.1B",
            circulatingSupply = "139.2B USDT",
            description = "USD-pegged Tether stablecoin deployed on Ethereum Mainnet / Sepolia (ERC20).",
            isStablecoin = true
        ),
        CryptoAsset(
            id = "usdt_bep20",
            symbol = "USDT",
            displaySymbol = "USDT BEP20",
            name = "Tether USD",
            network = BlockchainNetwork.BNB_SMART_CHAIN,
            tokenStandardLabel = "BEP20",
            decimals = 18,
            priceUsd = 1.00,
            priceInr = 85.10,
            change24hPercent = 0.01,
            balance = 85.0,
            receiveAddress = "0x71C7656EC7ab88b098defB751B7401B5f6d8976F",
            networkFeeAssetAmount = 0.00018,
            networkFeeSymbol = "BNB",
            networkFeeUsd = 0.13,
            networkFeeInr = 11.03,
            sparkline7d = listOf(0.9999, 1.0000, 0.9998, 1.0001, 1.0000, 1.0001, 1.0000),
            marketCapUsd = "\$139.2B",
            volume24hUsd = "\$64.1B",
            circulatingSupply = "139.2B USDT",
            description = "USD-pegged Tether stablecoin on BNB Smart Chain (BEP20) with minimal gas costs.",
            isStablecoin = true
        ),
        CryptoAsset(
            id = "usdt_trc20",
            symbol = "USDT",
            displaySymbol = "USDT TRC20",
            name = "Tether USD",
            network = BlockchainNetwork.TRON,
            tokenStandardLabel = "TRC20",
            decimals = 6,
            priceUsd = 1.00,
            priceInr = 85.10,
            change24hPercent = 0.01,
            balance = 125.0,
            receiveAddress = "TNPeeaaFB7K9cmo4uQpcU32zGK8G1NYqeL",
            networkFeeAssetAmount = 13.4,
            networkFeeSymbol = "TRX",
            networkFeeUsd = 3.66,
            networkFeeInr = 311.42,
            sparkline7d = listOf(1.0000, 0.9999, 1.0001, 1.0000, 0.9999, 1.0000, 1.0000),
            marketCapUsd = "\$139.2B",
            volume24hUsd = "\$64.1B",
            circulatingSupply = "139.2B USDT",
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
        value >= 1000.0 -> formatUsd(value, 2)
        value >= 1.0 -> formatUsd(value, 2)
        else -> formatUsd(value, 4)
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

    fun shortenAddress(address: String, prefix: Int = 8, suffix: Int = 6): String {
        if (address.length <= prefix + suffix + 3) return address
        return "${address.take(prefix)}...${address.takeLast(suffix)}"
    }
}
