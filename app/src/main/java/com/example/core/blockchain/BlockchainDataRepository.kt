package com.example.core.blockchain

import com.example.core.data.RealWalletAssetCatalog
import com.example.core.model.BlockchainNetwork
import com.example.core.model.IncomingTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.concurrent.TimeUnit

data class LiveBalanceResult(
    val balancesByAssetId: Map<String, Double>,
    val errorsByNetwork: Map<BlockchainNetwork, String>,
    val feesByAssetId: Map<String, Pair<Double, String>>
)

data class ReceiveHistoryPage(
    val transactions: List<IncomingTransaction>,
    val nextCursors: Map<String, String>,
    val hasMore: Boolean,
    val errorsByNetwork: Map<BlockchainNetwork, String>
)

interface BlockchainDataRepository {
    suspend fun fetchLiveBalancesAndFees(addresses: Map<BlockchainNetwork, String>): LiveBalanceResult
    suspend fun fetchIncomingTransactions(
        addresses: Map<BlockchainNetwork, String>,
        cursors: Map<String, String> = emptyMap(),
        pageSizePerNetwork: Int = 15
    ): ReceiveHistoryPage
}

/**
 * Real read-only public blockchain data client across BTC, ETH, BSC, TRON, and Solana.
 *
 * Security:
 * - Strictly receives PUBLIC wallet addresses only.
 * - Never sends private keys, seeds, or recovery phrases.
 * - Never fabricates balances, fees, or transaction entries on network errors.
 */
class PublicBlockchainDataRepository(
    private val client: OkHttpClient = defaultClient()
) : BlockchainDataRepository {

    companion object {
        private val JSON_MEDIA = "application/json".toMediaType()
        private const val BLOCKSTREAM_BASE = "https://blockstream.info/api"
        private const val ETH_RPC = "https://ethereum-rpc.publicnode.com"
        private const val BSC_RPC = "https://bsc-rpc.publicnode.com"
        private const val ROUTESCAN_ETH = "https://api.routescan.io/v2/network/mainnet/evm/1/etherscan/api"
        private const val ROUTESCAN_BSC = "https://api.routescan.io/v2/network/mainnet/evm/56/etherscan/api"
        private const val TRONGRID_BASE = "https://api.trongrid.io"
        private const val SOLANA_RPC = "https://api.mainnet-beta.solana.com"

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    override suspend fun fetchLiveBalancesAndFees(
        addresses: Map<BlockchainNetwork, String>
    ): LiveBalanceResult = withContext(Dispatchers.IO) {
        val balances = mutableMapOf<String, Double>()
        val fees = mutableMapOf<String, Pair<Double, String>>()
        val errors = mutableMapOf<BlockchainNetwork, String>()

        coroutineScope {
            val jobs = listOf(
                async {
                    val addr = addresses[BlockchainNetwork.BITCOIN]
                    try {
                        httpGet("$BLOCKSTREAM_BASE/fee-estimates")?.let { body ->
                            BlockchainParsers.parseBitcoinFeeRateSatPerVb(body)?.let { satPerVb ->
                                val feeBtc = BigDecimal.valueOf(satPerVb * 140.0)
                                    .divide(BigDecimal.valueOf(100_000_000L), 8, RoundingMode.UP)
                                    .toDouble()
                                synchronized(fees) {
                                    fees["btc"] = feeBtc to String.format("%.1f sat/vB (~140 vB SegWit)", satPerVb)
                                }
                            }
                        }
                        if (!addr.isNullOrBlank()) {
                            val body = httpGet("$BLOCKSTREAM_BASE/address/$addr")
                            val btc = body?.let { BlockchainParsers.parseBitcoinBalanceBtc(it) }
                            if (btc != null) synchronized(balances) { balances["btc"] = btc }
                            else synchronized(errors) { errors[BlockchainNetwork.BITCOIN] = "Unable to load BTC balance" }
                        }
                    } catch (_: IOException) {
                        synchronized(errors) { errors[BlockchainNetwork.BITCOIN] = "Bitcoin RPC offline" }
                    } catch (_: Exception) {
                        synchronized(errors) { errors[BlockchainNetwork.BITCOIN] = "Bitcoin response error" }
                    }
                },
                async {
                    val addr = addresses[BlockchainNetwork.ETHEREUM]
                    try {
                        fetchEvmGasFee(ETH_RPC, "eth", "usdt_erc20")?.let { (nativeFee, tokenFee, label) ->
                            synchronized(fees) {
                                fees["eth"] = nativeFee to label
                                fees["usdt_erc20"] = tokenFee to label
                            }
                        }
                        if (!addr.isNullOrBlank()) {
                            val ethBal = fetchEvmNativeBalance(ETH_RPC, addr)
                            if (ethBal != null) synchronized(balances) { balances["eth"] = ethBal }
                            val usdtBal = fetchEvmTokenBalance(ETH_RPC, addr, RealWalletAssetCatalog.USDT_ERC20_CONTRACT, 6)
                            if (usdtBal != null) synchronized(balances) { balances["usdt_erc20"] = usdtBal }
                            if (ethBal == null && usdtBal == null) {
                                synchronized(errors) { errors[BlockchainNetwork.ETHEREUM] = "Unable to load ETH balance" }
                            }
                        }
                    } catch (_: IOException) {
                        synchronized(errors) { errors[BlockchainNetwork.ETHEREUM] = "Ethereum RPC offline" }
                    } catch (_: Exception) {
                        synchronized(errors) { errors[BlockchainNetwork.ETHEREUM] = "Ethereum response error" }
                    }
                },
                async {
                    val addr = addresses[BlockchainNetwork.BNB_SMART_CHAIN]
                    try {
                        fetchEvmGasFee(BSC_RPC, "bnb", "usdt_bep20")?.let { (nativeFee, tokenFee, label) ->
                            synchronized(fees) {
                                fees["bnb"] = nativeFee to label
                                fees["usdt_bep20"] = tokenFee to label
                            }
                        }
                        if (!addr.isNullOrBlank()) {
                            val bnbBal = fetchEvmNativeBalance(BSC_RPC, addr)
                            if (bnbBal != null) synchronized(balances) { balances["bnb"] = bnbBal }
                            val usdtBal = fetchEvmTokenBalance(BSC_RPC, addr, RealWalletAssetCatalog.USDT_BEP20_CONTRACT, 18)
                            if (usdtBal != null) synchronized(balances) { balances["usdt_bep20"] = usdtBal }
                            if (bnbBal == null && usdtBal == null) {
                                synchronized(errors) { errors[BlockchainNetwork.BNB_SMART_CHAIN] = "Unable to load BSC balance" }
                            }
                        }
                    } catch (_: IOException) {
                        synchronized(errors) { errors[BlockchainNetwork.BNB_SMART_CHAIN] = "BSC RPC offline" }
                    } catch (_: Exception) {
                        synchronized(errors) { errors[BlockchainNetwork.BNB_SMART_CHAIN] = "BSC response error" }
                    }
                },
                async {
                    val addr = addresses[BlockchainNetwork.TRON]
                    // Standard public TRON fee references (mainnet broadcast remains disabled)
                    synchronized(fees) {
                        fees["trx"] = 1.1 to "Est. bandwidth fee (~1.1 TRX)"
                        fees["usdt_trc20"] = 13.4 to "Est. energy/bandwidth fee (~13.4 TRX)"
                    }
                    if (!addr.isNullOrBlank()) {
                        try {
                            val body = httpGet("$TRONGRID_BASE/v1/accounts/$addr")
                            if (body != null) {
                                val (trx, usdt) = BlockchainParsers.parseTronBalances(body)
                                synchronized(balances) {
                                    balances["trx"] = trx
                                    balances["usdt_trc20"] = usdt
                                }
                            } else {
                                synchronized(errors) { errors[BlockchainNetwork.TRON] = "Unable to load TRON balance" }
                            }
                        } catch (_: IOException) {
                            synchronized(errors) { errors[BlockchainNetwork.TRON] = "TRON API offline" }
                        } catch (_: Exception) {
                            synchronized(errors) { errors[BlockchainNetwork.TRON] = "TRON response error" }
                        }
                    }
                },
                async {
                    val addr = addresses[BlockchainNetwork.SOLANA]
                    synchronized(fees) {
                        fees["sol"] = 0.000005 to "Base signature fee (5,000 lamports)"
                        fees["usdt_spl"] = 0.000005 to "Base signature fee (5,000 lamports)"
                    }
                    if (!addr.isNullOrBlank()) {
                        try {
                            val solReq = jsonRpc("getBalance", JSONArray().put(addr))
                            val solBody = httpPost(SOLANA_RPC, solReq)
                            val solBal = solBody?.let { BlockchainParsers.parseSolanaBalanceSol(it) }
                            if (solBal != null) synchronized(balances) { balances["sol"] = solBal }

                            val splParams = JSONArray()
                                .put(addr)
                                .put(JSONObject().put("mint", RealWalletAssetCatalog.USDT_SPL_MINT))
                                .put(JSONObject().put("encoding", "jsonParsed"))
                            val splBody = httpPost(SOLANA_RPC, jsonRpc("getTokenAccountsByOwner", splParams))
                            val splBal = splBody?.let { BlockchainParsers.parseSolanaSplTokenBalance(it) }
                            if (splBal != null) synchronized(balances) { balances["usdt_spl"] = splBal }

                            if (solBal == null) {
                                synchronized(errors) { errors[BlockchainNetwork.SOLANA] = "Unable to load Solana balance" }
                            }
                        } catch (_: IOException) {
                            synchronized(errors) { errors[BlockchainNetwork.SOLANA] = "Solana RPC offline" }
                        } catch (_: Exception) {
                            synchronized(errors) { errors[BlockchainNetwork.SOLANA] = "Solana response error" }
                        }
                    }
                }
            )
            jobs.awaitAll()
        }

        LiveBalanceResult(
            balancesByAssetId = balances,
            errorsByNetwork = errors,
            feesByAssetId = fees
        )
    }

    override suspend fun fetchIncomingTransactions(
        addresses: Map<BlockchainNetwork, String>,
        cursors: Map<String, String>,
        pageSizePerNetwork: Int
    ): ReceiveHistoryPage = withContext(Dispatchers.IO) {
        val allItems = mutableListOf<IncomingTransaction>()
        val nextCursors = mutableMapOf<String, String>()
        val errors = mutableMapOf<BlockchainNetwork, String>()
        var hasMore = false

        coroutineScope {
            listOf(
                async {
                    val addr = addresses[BlockchainNetwork.BITCOIN] ?: return@async
                    try {
                        val tip = httpGet("$BLOCKSTREAM_BASE/blocks/tip/height")?.trim()?.toIntOrNull()
                        val cursor = cursors["btc"]
                        val url = if (cursor.isNullOrBlank()) "$BLOCKSTREAM_BASE/address/$addr/txs"
                        else "$BLOCKSTREAM_BASE/address/$addr/txs/chain/$cursor"
                        val body = httpGet(url)
                        if (body != null) {
                            val (items, lastId) = BlockchainParsers.parseBitcoinIncomingTxs(body, addr, tip)
                            synchronized(allItems) { allItems.addAll(items) }
                            if (lastId != null && JSONArray(body).length() >= 25) {
                                synchronized(nextCursors) { nextCursors["btc"] = lastId }
                                hasMore = true
                            }
                        }
                    } catch (_: Exception) {
                        synchronized(errors) { errors[BlockchainNetwork.BITCOIN] = "Unable to load BTC history" }
                    }
                },
                async {
                    val addr = addresses[BlockchainNetwork.ETHEREUM] ?: return@async
                    try {
                        val page = cursors["eth"]?.toIntOrNull() ?: 1
                        val nativeUrl = "$ROUTESCAN_ETH?module=account&action=txlist&address=$addr&sort=desc&page=$page&offset=$pageSizePerNetwork"
                        httpGet(nativeUrl)?.let { body ->
                            val parsed = BlockchainParsers.parseRoutescanNativeIncoming(body, addr, BlockchainNetwork.ETHEREUM)
                            synchronized(allItems) { allItems.addAll(parsed) }
                            if (JSONObject(body).optJSONArray("result")?.length() == pageSizePerNetwork) {
                                synchronized(nextCursors) { nextCursors["eth"] = (page + 1).toString() }
                                hasMore = true
                            }
                        }
                        val tokenUrl = "$ROUTESCAN_ETH?module=account&action=tokentx&address=$addr&sort=desc&page=$page&offset=$pageSizePerNetwork"
                        httpGet(tokenUrl)?.let { body ->
                            val parsed = BlockchainParsers.parseRoutescanTokenIncoming(
                                body, addr, BlockchainNetwork.ETHEREUM, RealWalletAssetCatalog.USDT_ERC20_CONTRACT
                            )
                            synchronized(allItems) { allItems.addAll(parsed) }
                        }
                    } catch (_: Exception) {
                        synchronized(errors) { errors[BlockchainNetwork.ETHEREUM] = "Unable to load ETH history" }
                    }
                },
                async {
                    val addr = addresses[BlockchainNetwork.BNB_SMART_CHAIN] ?: return@async
                    try {
                        val page = cursors["bsc"]?.toIntOrNull() ?: 1
                        val nativeUrl = "$ROUTESCAN_BSC?module=account&action=txlist&address=$addr&sort=desc&page=$page&offset=$pageSizePerNetwork"
                        httpGet(nativeUrl)?.let { body ->
                            val parsed = BlockchainParsers.parseRoutescanNativeIncoming(body, addr, BlockchainNetwork.BNB_SMART_CHAIN)
                            synchronized(allItems) { allItems.addAll(parsed) }
                            if (JSONObject(body).optJSONArray("result")?.length() == pageSizePerNetwork) {
                                synchronized(nextCursors) { nextCursors["bsc"] = (page + 1).toString() }
                                hasMore = true
                            }
                        }
                        val tokenUrl = "$ROUTESCAN_BSC?module=account&action=tokentx&address=$addr&sort=desc&page=$page&offset=$pageSizePerNetwork"
                        httpGet(tokenUrl)?.let { body ->
                            val parsed = BlockchainParsers.parseRoutescanTokenIncoming(
                                body, addr, BlockchainNetwork.BNB_SMART_CHAIN, RealWalletAssetCatalog.USDT_BEP20_CONTRACT
                            )
                            synchronized(allItems) { allItems.addAll(parsed) }
                        }
                    } catch (_: Exception) {
                        synchronized(errors) { errors[BlockchainNetwork.BNB_SMART_CHAIN] = "Unable to load BSC history" }
                    }
                },
                async {
                    val addr = addresses[BlockchainNetwork.TRON] ?: return@async
                    try {
                        val fp = cursors["tron_trc20"]
                        val url = buildString {
                            append("$TRONGRID_BASE/v1/accounts/$addr/transactions/trc20?limit=$pageSizePerNetwork&only_to=true")
                            if (!fp.isNullOrBlank()) append("&fingerprint=$fp")
                        }
                        httpGet(url)?.let { body ->
                            val (items, nextFp) = BlockchainParsers.parseTronTrc20Incoming(body, addr)
                            synchronized(allItems) { allItems.addAll(items) }
                            if (!nextFp.isNullOrBlank()) {
                                synchronized(nextCursors) { nextCursors["tron_trc20"] = nextFp }
                                hasMore = true
                            }
                        }
                    } catch (_: Exception) {
                        synchronized(errors) { errors[BlockchainNetwork.TRON] = "Unable to load TRON history" }
                    }
                },
                async {
                    val addr = addresses[BlockchainNetwork.SOLANA] ?: return@async
                    try {
                        val opts = JSONObject().put("limit", pageSizePerNetwork.coerceAtMost(8))
                        cursors["sol"]?.takeIf { it.isNotBlank() }?.let { opts.put("before", it) }
                        val sigBody = httpPost(SOLANA_RPC, jsonRpc("getSignaturesForAddress", JSONArray().put(addr).put(opts)))
                        val sigs = sigBody?.let { BlockchainParsers.parseSolanaSignatures(it) }.orEmpty()
                        if (sigs.size >= pageSizePerNetwork.coerceAtMost(8)) {
                            synchronized(nextCursors) { nextCursors["sol"] = sigs.last().first }
                            hasMore = true
                        }
                        for ((sig, blockTimeMs, failed) in sigs) {
                            val txParams = JSONArray()
                                .put(sig)
                                .put(JSONObject().put("encoding", "jsonParsed").put("maxSupportedTransactionVersion", 0))
                            val txBody = httpPost(SOLANA_RPC, jsonRpc("getTransaction", txParams)) ?: continue
                            BlockchainParsers.parseSolanaIncomingTx(txBody, sig, addr, blockTimeMs, failed)?.let { tx ->
                                synchronized(allItems) { allItems.add(tx) }
                            }
                        }
                    } catch (_: Exception) {
                        synchronized(errors) { errors[BlockchainNetwork.SOLANA] = "Unable to load Solana history" }
                    }
                }
            ).awaitAll()
        }

        ReceiveHistoryPage(
            transactions = BlockchainParsers.deduplicateAndSort(allItems),
            nextCursors = nextCursors,
            hasMore = hasMore,
            errorsByNetwork = errors
        )
    }

    private fun fetchEvmNativeBalance(rpcUrl: String, address: String): Double? {
        val body = httpPost(rpcUrl, jsonRpc("eth_getBalance", JSONArray().put(address).put("latest"))) ?: return null
        val hex = BlockchainParsers.parseEvmRpcHexResult(body) ?: return null
        return BlockchainParsers.parseHexQuantityToDecimal(hex, 18)
    }

    private fun fetchEvmTokenBalance(rpcUrl: String, walletAddress: String, contractAddress: String, decimals: Int): Double? {
        val paddedAddr = walletAddress.lowercase().removePrefix("0x").padStart(64, '0')
        val data = "0x70a08231$paddedAddr" // ERC20 balanceOf(address)
        val callObj = JSONObject().put("to", contractAddress).put("data", data)
        val body = httpPost(rpcUrl, jsonRpc("eth_call", JSONArray().put(callObj).put("latest"))) ?: return null
        val hex = BlockchainParsers.parseEvmRpcHexResult(body) ?: return null
        return BlockchainParsers.parseHexQuantityToDecimal(hex, decimals)
    }

    private fun fetchEvmGasFee(rpcUrl: String, nativeId: String, tokenId: String): Triple<Double, Double, String>? {
        val body = httpPost(rpcUrl, jsonRpc("eth_gasPrice", JSONArray())) ?: return null
        val hex = BlockchainParsers.parseEvmRpcHexResult(body) ?: return null
        val gasPriceWei = try {
            java.math.BigInteger(hex.removePrefix("0x").ifEmpty { "0" }, 16)
        } catch (_: Exception) {
            return null
        }
        val gwei = BigDecimal(gasPriceWei).divide(BigDecimal.TEN.pow(9), 2, RoundingMode.HALF_UP)
        val nativeFee = BigDecimal(gasPriceWei).multiply(BigDecimal.valueOf(21_000L))
            .divide(BigDecimal.TEN.pow(18), 8, RoundingMode.UP).toDouble()
        val tokenFee = BigDecimal(gasPriceWei).multiply(BigDecimal.valueOf(65_000L))
            .divide(BigDecimal.TEN.pow(18), 8, RoundingMode.UP).toDouble()
        val label = if (nativeId == "bnb") "$gwei Gwei gas" else "$gwei Gwei gas"
        return Triple(nativeFee, tokenFee, label)
    }

    private fun jsonRpc(method: String, params: JSONArray): String =
        JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", 1)
            .put("method", method)
            .put("params", params)
            .toString()

    private fun httpGet(url: String): String? {
        val req = Request.Builder().url(url).header("Accept", "application/json").build()
        client.newCall(req).execute().use { resp ->
            return if (resp.isSuccessful) resp.body?.string() else null
        }
    }

    private fun httpPost(url: String, jsonBody: String): String? {
        val req = Request.Builder()
            .url(url)
            .post(jsonBody.toRequestBody(JSON_MEDIA))
            .header("Accept", "application/json")
            .build()
        client.newCall(req).execute().use { resp ->
            return if (resp.isSuccessful) resp.body?.string() else null
        }
    }
}
