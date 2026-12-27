package com.example.core.data

import com.example.core.model.AssetBalanceStatus
import com.example.core.model.BlockchainNetwork
import com.example.core.model.CryptoAsset
import com.example.core.model.FiatCurrency
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

interface WalletRepository {
    fun buildAssetCatalog(addresses: Map<BlockchainNetwork, String>): List<CryptoAsset>
}

/**
 * Real asset catalog with zero demo balances, zero hardcoded addresses, and zero fabricated prices.
 * Balances remain `null` until fetched from real public blockchain providers.
 * Market prices remain `null` until fetched from CoinGecko.
 */
class RealWalletAssetCatalog : WalletRepository {

    companion object {
        const val USDT_ERC20_CONTRACT = "0xdAC17F958D2ee523a2206206994597C13D831ec7"
        const val USDT_BEP20_CONTRACT = "0x55d398326f99059fF775485246999027B3197955"
        const val USDT_TRC20_CONTRACT = "TR7NHqjeKQxGTCi8q8ZY4pL8otSzgjLj6t"
        const val USDT_SPL_MINT = "Es9vMFrzaCERmJfrF4H2FYD4KCoNkY11McCe8BenwNYB"
    }

    override fun buildAssetCatalog(addresses: Map<BlockchainNetwork, String>): List<CryptoAsset> {
        fun addr(net: BlockchainNetwork) = addresses[net].orEmpty()
        fun initialStatus(net: BlockchainNetwork) =
            if (addresses[net].isNullOrBlank()) AssetBalanceStatus.NO_ADDRESS else AssetBalanceStatus.NOT_SYNCED

        return listOf(
            CryptoAsset(
                id = "btc",
                coinGeckoId = "bitcoin",
                symbol = "BTC",
                displaySymbol = "BTC",
                name = "Bitcoin",
                network = BlockchainNetwork.BITCOIN,
                tokenStandardLabel = null,
                decimals = 8,
                balance = null,
                balanceStatus = initialStatus(BlockchainNetwork.BITCOIN),
                receiveAddress = addr(BlockchainNetwork.BITCOIN),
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
                balance = null,
                balanceStatus = initialStatus(BlockchainNetwork.ETHEREUM),
                receiveAddress = addr(BlockchainNetwork.ETHEREUM),
                networkFeeSymbol = "ETH",
                description = "Ethereum is a global smart-contract blockchain powering decentralized finance, tokens, and Web3 applications."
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
                balance = null,
                balanceStatus = initialStatus(BlockchainNetwork.BNB_SMART_CHAIN),
                receiveAddress = addr(BlockchainNetwork.BNB_SMART_CHAIN),
                networkFeeSymbol = "BNB",
                description = "BNB powers the BNB Smart Chain ecosystem with fast finality and low transaction fees."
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
                balance = null,
                balanceStatus = initialStatus(BlockchainNetwork.TRON),
                receiveAddress = addr(BlockchainNetwork.TRON),
                networkFeeSymbol = "TRX",
                description = "TRON is a high-throughput Layer-1 blockchain widely used for fast stablecoin settlements."
            ),
            CryptoAsset(
                id = "sol",
                coinGeckoId = "solana",
                symbol = "SOL",
                displaySymbol = "SOL",
                name = "Solana",
                network = BlockchainNetwork.SOLANA,
                tokenStandardLabel = null,
                decimals = 9,
                balance = null,
                balanceStatus = initialStatus(BlockchainNetwork.SOLANA),
                receiveAddress = addr(BlockchainNetwork.SOLANA),
                networkFeeSymbol = "SOL",
                description = "Solana is a high-performance Layer-1 blockchain using Proof-of-History and Ed25519 accounts."
            ),
            CryptoAsset(
                id = "usdt_erc20",
                coinGeckoId = "tether",
                symbol = "USDT",
                displaySymbol = "USDT ERC20",
                name = "Tether",
                network = BlockchainNetwork.ETHEREUM,
                tokenStandardLabel = "ERC20",
                contractAddress = USDT_ERC20_CONTRACT,
                decimals = 6,
                balance = null,
                balanceStatus = initialStatus(BlockchainNetwork.ETHEREUM),
                receiveAddress = addr(BlockchainNetwork.ETHEREUM),
                networkFeeSymbol = "ETH",
                description = "USD-pegged Tether stablecoin deployed on Ethereum Mainnet (ERC20).",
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
                contractAddress = USDT_BEP20_CONTRACT,
                decimals = 18,
                balance = null,
                balanceStatus = initialStatus(BlockchainNetwork.BNB_SMART_CHAIN),
                receiveAddress = addr(BlockchainNetwork.BNB_SMART_CHAIN),
                networkFeeSymbol = "BNB",
                description = "USD-pegged Tether stablecoin deployed on BNB Smart Chain (BEP20).",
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
                contractAddress = USDT_TRC20_CONTRACT,
                decimals = 6,
                balance = null,
                balanceStatus = initialStatus(BlockchainNetwork.TRON),
                receiveAddress = addr(BlockchainNetwork.TRON),
                networkFeeSymbol = "TRX",
                description = "USD-pegged Tether stablecoin deployed on TRON Mainnet (TRC20).",
                isStablecoin = true
            ),
            CryptoAsset(
                id = "usdt_spl",
                coinGeckoId = "tether",
                symbol = "USDT",
                displaySymbol = "USDT SPL",
                name = "Tether",
                network = BlockchainNetwork.SOLANA,
                tokenStandardLabel = "SPL",
                contractAddress = USDT_SPL_MINT,
                decimals = 6,
                balance = null,
                balanceStatus = initialStatus(BlockchainNetwork.SOLANA),
                receiveAddress = addr(BlockchainNetwork.SOLANA),
                networkFeeSymbol = "SOL",
                description = "USD-pegged Tether stablecoin deployed as an SPL token on Solana Mainnet.",
                isStablecoin = true
            )
        )
    }
}

object CurrencyFormatter {

    fun formatFiat(value: Double, currency: FiatCurrency, decimals: Int = currency.defaultDecimals): String {
        val bd = BigDecimal.valueOf(value).setScale(decimals.coerceAtLeast(0), RoundingMode.HALF_UP)
        val negative = bd.signum() < 0
        val absBd = bd.abs()
        val raw = absBd.toPlainString()
        val dotIndex = raw.indexOf('.')
        val intPart = if (dotIndex >= 0) raw.substring(0, dotIndex) else raw
        val fracPart = if (dotIndex >= 0) raw.substring(dotIndex) else ""

        val grouped = if (currency == FiatCurrency.INR) {
            groupIndian(intPart)
        } else {
            val intFormatted = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US))
                .format(BigDecimal(intPart))
            intFormatted
        }
        return "${if (negative) "-" else ""}${currency.symbol}$grouped$fracPart"
    }

    fun formatSmartFiat(value: Double, currency: FiatCurrency): String {
        if (currency == FiatCurrency.JPY) {
            return formatFiat(value, currency, if (abs(value) >= 10.0) 0 else 2)
        }
        val decimals = when {
            abs(value) >= 1.0 -> currency.defaultDecimals
            abs(value) >= 0.01 -> 4
            else -> 6
        }
        return formatFiat(value, currency, decimals)
    }

    fun formatUsd(value: Double, decimals: Int = 2): String =
        formatFiat(value, FiatCurrency.USD, decimals)

    fun formatSmartUsd(value: Double): String =
        formatSmartFiat(value, FiatCurrency.USD)

    fun formatInr(value: Double, decimals: Int = 2): String =
        formatFiat(value, FiatCurrency.INR, decimals)

    fun formatSmartInr(value: Double): String =
        if (abs(value) >= 1000.0) formatInr(value, 0) else formatInr(value, 2)

    fun formatCompactFiat(value: Double?, currency: FiatCurrency = FiatCurrency.USD): String {
        if (value == null || value <= 0.0) return "—"
        return when {
            value >= 1_000_000_000_000.0 -> "${currency.symbol}${String.format(Locale.US, "%.2fT", value / 1_000_000_000_000.0)}"
            value >= 1_000_000_000.0 -> "${currency.symbol}${String.format(Locale.US, "%.2fB", value / 1_000_000_000.0)}"
            value >= 1_000_000.0 -> "${currency.symbol}${String.format(Locale.US, "%.2fM", value / 1_000_000.0)}"
            else -> formatFiat(value, currency, 0)
        }
    }

    fun formatCompactUsd(value: Double?): String = formatCompactFiat(value, FiatCurrency.USD)

    fun formatCompactSupply(value: Double?, symbol: String): String {
        if (value == null || value <= 0.0) return "—"
        return when {
            value >= 1_000_000_000.0 -> String.format(Locale.US, "%.2fB %s", value / 1_000_000_000.0, symbol)
            value >= 1_000_000.0 -> String.format(Locale.US, "%.2fM %s", value / 1_000_000.0, symbol)
            else -> "${formatCrypto(value, 0)} $symbol"
        }
    }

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

    fun formatDateTime(timestampMs: Long): String {
        if (timestampMs <= 0L) return "—"
        return SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(timestampMs))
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
