package com.example.core.blockchain

import com.example.core.data.RealWalletAssetCatalog
import com.example.core.model.BlockchainNetwork
import com.example.core.model.IncomingTransaction
import com.example.core.model.TransactionStatus
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

/**
 * Pure JSON parsers for verified public blockchain APIs (BTC, ETH, BSC, TRON, Solana).
 * Strictly parses real responses; never generates sample or simulated balances/transactions.
 */
object BlockchainParsers {

    fun parseHexQuantityToDecimal(hex: String, decimals: Int): Double? {
        val cleaned = hex.trim().removePrefix("0x").ifEmpty { "0" }
        return try {
            val raw = BigInteger(cleaned, 16)
            BigDecimal(raw).divide(BigDecimal.TEN.pow(decimals), decimals.coerceAtMost(12), RoundingMode.DOWN).toDouble()
        } catch (_: Exception) {
            null
        }
    }

    fun parseEvmRpcHexResult(json: String): String? {
        val root = JSONObject(json)
        if (root.has("error") && !root.isNull("error")) return null
        return root.optString("result", "").takeIf { it.startsWith("0x") }
    }

    fun parseBitcoinBalanceBtc(json: String): Double? {
        val root = JSONObject(json)
        val chainStats = root.optJSONObject("chain_stats") ?: return null
        val mempoolStats = root.optJSONObject("mempool_stats")
        val funded = chainStats.optLong("funded_txo_sum", 0L) + (mempoolStats?.optLong("funded_txo_sum", 0L) ?: 0L)
        val spent = chainStats.optLong("spent_txo_sum", 0L) + (mempoolStats?.optLong("spent_txo_sum", 0L) ?: 0L)
        val netSats = (funded - spent).coerceAtLeast(0L)
        return BigDecimal.valueOf(netSats).divide(BigDecimal.valueOf(100_000_000L), 8, RoundingMode.DOWN).toDouble()
    }

    fun parseBitcoinFeeRateSatPerVb(json: String): Double? {
        val root = JSONObject(json)
        val rate = root.optDouble("6", root.optDouble("3", root.optDouble("1", Double.NaN)))
        return rate.takeIf { !it.isNaN() && it.isFinite() && it > 0.0 }
    }

    fun parseBitcoinIncomingTxs(json: String, walletAddress: String, tipHeight: Int?): Pair<List<IncomingTransaction>, String?> {
        val arr = JSONArray(json)
        val out = mutableListOf<IncomingTransaction>()
        var lastTxId: String? = null
        val targetLower = walletAddress.trim().lowercase()

        for (i in 0 until arr.length()) {
            val tx = arr.optJSONObject(i) ?: continue
            val txid = tx.optString("txid", "").takeIf { it.isNotBlank() } ?: continue
            lastTxId = txid

            val vout = tx.optJSONArray("vout") ?: continue
            var receivedSats = 0L
            for (j in 0 until vout.length()) {
                val o = vout.optJSONObject(j) ?: continue
                val addr = o.optString("scriptpubkey_address", "")
                if (addr.lowercase() == targetLower) {
                    receivedSats += o.optLong("value", 0L)
                }
            }
            if (receivedSats <= 0L) continue

            // Extract first non-self input address as sender when available
            val vin = tx.optJSONArray("vin")
            var fromAddr: String? = null
            if (vin != null) {
                for (j in 0 until vin.length()) {
                    val prevOut = vin.optJSONObject(j)?.optJSONObject("prevout") ?: continue
                    val candidate = prevOut.optString("scriptpubkey_address", "")
                    if (candidate.isNotBlank() && candidate.lowercase() != targetLower) {
                        fromAddr = candidate
                        break
                    }
                }
                // Skip self-sent change unless no external sender exists
                if (fromAddr == null && vin.length() > 0) continue
            }

            val statusObj = tx.optJSONObject("status")
            val confirmed = statusObj?.optBoolean("confirmed", false) ?: false
            val blockHeight = statusObj?.optInt("block_height", 0) ?: 0
            val blockTimeSec = statusObj?.optLong("block_time", 0L) ?: 0L
            val confirmations = if (confirmed && tipHeight != null && blockHeight > 0) {
                (tipHeight - blockHeight + 1).coerceAtLeast(1)
            } else if (confirmed) 1 else 0

            val amountBtc = BigDecimal.valueOf(receivedSats)
                .divide(BigDecimal.valueOf(100_000_000L), 8, RoundingMode.DOWN)
                .toDouble()

            out.add(
                IncomingTransaction(
                    txHash = txid,
                    network = BlockchainNetwork.BITCOIN,
                    assetName = "Bitcoin",
                    symbol = "BTC",
                    tokenStandard = null,
                    amount = amountBtc,
                    fromAddress = fromAddr,
                    toAddress = walletAddress,
                    timestampMs = if (blockTimeSec > 0L) blockTimeSec * 1000L else 0L,
                    confirmations = confirmations,
                    status = if (confirmed) TransactionStatus.CONFIRMED else TransactionStatus.PENDING,
                    explorerUrl = "${BlockchainNetwork.BITCOIN.txExplorerBase}$txid"
                )
            )
        }
        return out to lastTxId
    }

    fun parseRoutescanNativeIncoming(
        json: String,
        walletAddress: String,
        network: BlockchainNetwork
    ): List<IncomingTransaction> {
        val root = JSONObject(json)
        val resultArr = root.optJSONArray("result") ?: return emptyList()
        val targetLower = walletAddress.trim().lowercase()
        val out = mutableListOf<IncomingTransaction>()

        for (i in 0 until resultArr.length()) {
            val tx = resultArr.optJSONObject(i) ?: continue
            val to = tx.optString("to", "")
            if (to.lowercase() != targetLower) continue
            val from = tx.optString("from", "").takeIf { it.isNotBlank() }
            if (from?.lowercase() == targetLower) continue

            val valueStr = tx.optString("value", "0")
            val amount = try {
                BigDecimal(valueStr).divide(BigDecimal.TEN.pow(18), 8, RoundingMode.DOWN).toDouble()
            } catch (_: Exception) { 0.0 }
            if (amount <= 0.0) continue

            val hash = tx.optString("hash", "").takeIf { it.isNotBlank() } ?: continue
            val tsSec = tx.optLong("timeStamp", 0L)
            val isError = tx.optString("isError", "0") == "1"
            val conf = tx.optString("confirmations", "").toIntOrNull()

            out.add(
                IncomingTransaction(
                    txHash = hash,
                    network = network,
                    assetName = network.displayName.let { if (network == BlockchainNetwork.BNB_SMART_CHAIN) "BNB" else it },
                    symbol = network.nativeSymbol,
                    tokenStandard = null,
                    amount = amount,
                    fromAddress = from,
                    toAddress = walletAddress,
                    timestampMs = if (tsSec > 0L) tsSec * 1000L else 0L,
                    confirmations = conf,
                    status = when {
                        isError -> TransactionStatus.FAILED
                        (conf ?: 1) > 0 -> TransactionStatus.CONFIRMED
                        else -> TransactionStatus.PENDING
                    },
                    explorerUrl = "${network.txExplorerBase}$hash"
                )
            )
        }
        return out
    }

    fun parseRoutescanTokenIncoming(
        json: String,
        walletAddress: String,
        network: BlockchainNetwork,
        expectedContract: String
    ): List<IncomingTransaction> {
        val root = JSONObject(json)
        val resultArr = root.optJSONArray("result") ?: return emptyList()
        val targetLower = walletAddress.trim().lowercase()
        val contractLower = expectedContract.trim().lowercase()
        val out = mutableListOf<IncomingTransaction>()

        for (i in 0 until resultArr.length()) {
            val tx = resultArr.optJSONObject(i) ?: continue
            if (tx.optString("contractAddress", "").lowercase() != contractLower) continue
            val to = tx.optString("to", "")
            if (to.lowercase() != targetLower) continue
            val from = tx.optString("from", "").takeIf { it.isNotBlank() }
            if (from?.lowercase() == targetLower) continue

            val decimals = tx.optString("tokenDecimal", "6").toIntOrNull() ?: 6
            val valueStr = tx.optString("value", "0")
            val amount = try {
                BigDecimal(valueStr).divide(BigDecimal.TEN.pow(decimals), decimals.coerceAtMost(8), RoundingMode.DOWN).toDouble()
            } catch (_: Exception) { 0.0 }
            if (amount <= 0.0) continue

            val hash = tx.optString("hash", "").takeIf { it.isNotBlank() } ?: continue
            val tsSec = tx.optLong("timeStamp", 0L)
            val conf = tx.optString("confirmations", "").toIntOrNull()
            val symbol = tx.optString("tokenSymbol", "USDT").ifBlank { "USDT" }
            val name = tx.optString("tokenName", "Tether").ifBlank { "Tether" }

            out.add(
                IncomingTransaction(
                    txHash = hash,
                    network = network,
                    assetName = name,
                    symbol = symbol,
                    tokenStandard = network.tokenStandard,
                    amount = amount,
                    fromAddress = from,
                    toAddress = walletAddress,
                    timestampMs = if (tsSec > 0L) tsSec * 1000L else 0L,
                    confirmations = conf,
                    status = if ((conf ?: 1) > 0) TransactionStatus.CONFIRMED else TransactionStatus.PENDING,
                    explorerUrl = "${network.txExplorerBase}$hash"
                )
            )
        }
        return out
    }

    fun parseTronBalances(json: String): Pair<Double, Double> {
        val root = JSONObject(json)
        val data = root.optJSONArray("data") ?: return 0.0 to 0.0
        if (data.length() == 0) return 0.0 to 0.0
        val acct = data.optJSONObject(0) ?: return 0.0 to 0.0
        val trxSun = acct.optLong("balance", 0L)
        val trx = BigDecimal.valueOf(trxSun).divide(BigDecimal.valueOf(1_000_000L), 6, RoundingMode.DOWN).toDouble()

        var usdt = 0.0
        val trc20Arr = acct.optJSONArray("trc20")
        if (trc20Arr != null) {
            for (i in 0 until trc20Arr.length()) {
                val obj = trc20Arr.optJSONObject(i) ?: continue
                val rawUsdt = obj.optString(RealWalletAssetCatalog.USDT_TRC20_CONTRACT, "")
                if (rawUsdt.isNotBlank()) {
                    usdt = try {
                        BigDecimal(rawUsdt).divide(BigDecimal.valueOf(1_000_000L), 6, RoundingMode.DOWN).toDouble()
                    } catch (_: Exception) { 0.0 }
                }
            }
        }
        return trx to usdt
    }

    fun parseTronTrc20Incoming(json: String, walletAddress: String): Pair<List<IncomingTransaction>, String?> {
        val root = JSONObject(json)
        val data = root.optJSONArray("data") ?: return emptyList<IncomingTransaction>() to null
        val fingerprint = root.optJSONObject("meta")?.optString("fingerprint", "")?.takeIf { it.isNotBlank() }
        val out = mutableListOf<IncomingTransaction>()

        for (i in 0 until data.length()) {
            val tx = data.optJSONObject(i) ?: continue
            val to = tx.optString("to", "")
            if (to != walletAddress) continue
            val from = tx.optString("from", "").takeIf { it.isNotBlank() }
            val tokenInfo = tx.optJSONObject("token_info")
            val tokenAddr = tokenInfo?.optString("address", "")
            if (tokenAddr != RealWalletAssetCatalog.USDT_TRC20_CONTRACT) continue

            val decimals = tokenInfo.optInt("decimals", 6)
            val valStr = tx.optString("value", "0")
            val amount = try {
                BigDecimal(valStr).divide(BigDecimal.TEN.pow(decimals), decimals.coerceAtMost(8), RoundingMode.DOWN).toDouble()
            } catch (_: Exception) { 0.0 }
            if (amount <= 0.0) continue

            val txId = tx.optString("transaction_id", "").takeIf { it.isNotBlank() } ?: continue
            val tsMs = tx.optLong("block_timestamp", 0L)
            val type = tx.optString("type", "")
            if (!type.equals("Transfer", ignoreCase = true) && type.isNotBlank()) continue

            out.add(
                IncomingTransaction(
                    txHash = txId,
                    network = BlockchainNetwork.TRON,
                    assetName = tokenInfo.optString("name", "Tether").ifBlank { "Tether" },
                    symbol = tokenInfo.optString("symbol", "USDT").ifBlank { "USDT" },
                    tokenStandard = "TRC20",
                    amount = amount,
                    fromAddress = from,
                    toAddress = walletAddress,
                    timestampMs = tsMs,
                    confirmations = null,
                    status = TransactionStatus.CONFIRMED,
                    explorerUrl = "${BlockchainNetwork.TRON.txExplorerBase}$txId"
                )
            )
        }
        return out to fingerprint
    }

    fun parseSolanaBalanceSol(json: String): Double? {
        val root = JSONObject(json)
        if (root.has("error") && !root.isNull("error")) return null
        val lamports = root.optJSONObject("result")?.optLong("value", -1L) ?: return null
        if (lamports < 0L) return null
        return BigDecimal.valueOf(lamports).divide(BigDecimal.valueOf(1_000_000_000L), 9, RoundingMode.DOWN).toDouble()
    }

    fun parseSolanaSplTokenBalance(json: String): Double {
        val root = JSONObject(json)
        if (root.has("error") && !root.isNull("error")) return 0.0
        val valueArr = root.optJSONObject("result")?.optJSONArray("value") ?: return 0.0
        var total = 0.0
        for (i in 0 until valueArr.length()) {
            val tokenAmt = valueArr.optJSONObject(i)
                ?.optJSONObject("account")
                ?.optJSONObject("data")
                ?.optJSONObject("parsed")
                ?.optJSONObject("info")
                ?.optJSONObject("tokenAmount") ?: continue
            val uiAmt = tokenAmt.optDouble("uiAmount", Double.NaN)
            if (!uiAmt.isNaN() && uiAmt.isFinite()) {
                total += uiAmt
            } else {
                val str = tokenAmt.optString("uiAmountString", "0").toDoubleOrNull() ?: 0.0
                total += str
            }
        }
        return total
    }

    fun parseSolanaSignatures(json: String): List<Triple<String, Long, Boolean>> {
        val root = JSONObject(json)
        val arr = root.optJSONArray("result") ?: return emptyList()
        val out = mutableListOf<Triple<String, Long, Boolean>>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val sig = obj.optString("signature", "").takeIf { it.isNotBlank() } ?: continue
            val blockTimeMs = obj.optLong("blockTime", 0L) * 1000L
            val failed = obj.has("err") && !obj.isNull("err")
            out.add(Triple(sig, blockTimeMs, failed))
        }
        return out
    }

    fun parseSolanaIncomingTx(
        txJson: String,
        signature: String,
        walletAddress: String,
        fallbackBlockTimeMs: Long,
        sigFailed: Boolean
    ): IncomingTransaction? {
        val root = JSONObject(txJson)
        val result = root.optJSONObject("result") ?: return null
        val meta = result.optJSONObject("meta") ?: return null
        val tx = result.optJSONObject("transaction") ?: return null
        val message = tx.optJSONObject("message") ?: return null
        val keysArr = message.optJSONArray("accountKeys") ?: return null

        var walletIndex = -1
        var firstKey: String? = null
        for (i in 0 until keysArr.length()) {
            val keyEntry = keysArr.opt(i)
            val pubkey = when (keyEntry) {
                is JSONObject -> keyEntry.optString("pubkey", "")
                is String -> keyEntry
                else -> ""
            }
            if (i == 0 && pubkey.isNotBlank()) firstKey = pubkey
            if (pubkey == walletAddress) walletIndex = i
        }
        if (walletIndex < 0) return null

        val preBalances = meta.optJSONArray("preBalances") ?: return null
        val postBalances = meta.optJSONArray("postBalances") ?: return null
        val deltaLamports = postBalances.optLong(walletIndex, 0L) - preBalances.optLong(walletIndex, 0L)
        if (deltaLamports <= 0L) return null

        val amountSol = BigDecimal.valueOf(deltaLamports)
            .divide(BigDecimal.valueOf(1_000_000_000L), 9, RoundingMode.DOWN)
            .toDouble()
        val blockTimeMs = result.optLong("blockTime", 0L).let { if (it > 0L) it * 1000L else fallbackBlockTimeMs }
        val failed = sigFailed || (meta.has("err") && !meta.isNull("err"))
        val sender = firstKey?.takeIf { it != walletAddress }

        return IncomingTransaction(
            txHash = signature,
            network = BlockchainNetwork.SOLANA,
            assetName = "Solana",
            symbol = "SOL",
            tokenStandard = null,
            amount = amountSol,
            fromAddress = sender,
            toAddress = walletAddress,
            timestampMs = blockTimeMs,
            confirmations = if (!failed) 1 else 0,
            status = if (failed) TransactionStatus.FAILED else TransactionStatus.CONFIRMED,
            explorerUrl = "${BlockchainNetwork.SOLANA.txExplorerBase}$signature"
        )
    }

    /**
     * Deduplicates incoming transactions by unique key (`network:txHash:symbol:standard`)
     * and sorts newest-first.
     */
    fun deduplicateAndSort(items: List<IncomingTransaction>): List<IncomingTransaction> {
        val seen = linkedMapOf<String, IncomingTransaction>()
        for (tx in items) {
            seen.putIfAbsent(tx.uniqueKey, tx)
        }
        return seen.values.sortedByDescending { it.timestampMs }
    }
}
