package com.example.core.data

import com.example.core.model.ChartTimeframe
import com.example.core.model.FiatCurrency
import com.example.core.model.MarketPriceQuote
import com.example.core.model.PricePoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.min
import kotlin.math.pow

/**
 * Public CoinGecko REST API v3 endpoints (+ Binance public klines for ALL-time history because
 * CoinGecko public tier returns HTTP 401 for `days=max`).
 * Strictly receives public coin IDs & currency codes — NEVER sends wallet addresses, keys, or phrases.
 */
interface CoinGeckoApiService {
    @GET("api/v3/simple/price")
    suspend fun getSimplePrices(
        @Query("ids") ids: String,
        @Query("vs_currencies") vsCurrencies: String,
        @Query("include_24hr_change") include24hChange: Boolean = true,
        @Query("include_market_cap") includeMarketCap: Boolean = true,
        @Query("include_24hr_vol") include24hVol: Boolean = true
    ): Response<ResponseBody>

    @GET("api/v3/coins/markets")
    suspend fun getMarkets(
        @Query("vs_currency") vsCurrency: String = "usd",
        @Query("ids") ids: String,
        @Query("price_change_percentage") priceChangePercentage: String = "24h",
        @Query("sparkline") sparkline: Boolean = true
    ): Response<ResponseBody>

    @GET("api/v3/coins/{id}/market_chart")
    suspend fun getMarketChart(
        @Path("id") coinId: String,
        @Query("vs_currency") vsCurrency: String,
        @Query("days") days: String
    ): Response<ResponseBody>

    @GET
    suspend fun getExternalUrl(@Url fullUrl: String): Response<ResponseBody>
}

enum class MarketErrorKind {
    OFFLINE,
    RATE_LIMITED,
    SERVER_ERROR,
    PARSE_ERROR,
    EMPTY_DATA
}

data class ChartPayload(
    val points: List<PricePoint>,
    val updatedAtMs: Long,
    val isStale: Boolean = false,
    val sourceNote: String? = null
)

sealed interface MarketFetchResult<out T> {
    data class Success<T>(val data: T, val fetchedAtMs: Long) : MarketFetchResult<T>
    data class Failure(
        val kind: MarketErrorKind,
        val message: String,
        val retryAfterSeconds: Long? = null
    ) : MarketFetchResult<Nothing>
}

data class CachedMarketSnapshot(
    val quotes: List<MarketPriceQuote>,
    val fetchedAtMs: Long
)

interface MarketDataRepository {
    suspend fun fetchLivePrices(forceRefresh: Boolean = false): MarketFetchResult<CachedMarketSnapshot>
    suspend fun fetchHistoricalChart(
        coinGeckoId: String,
        currency: FiatCurrency,
        timeframe: ChartTimeframe,
        fxRates: Map<String, Double> = emptyMap(),
        forceRefresh: Boolean = false
    ): MarketFetchResult<ChartPayload>
    fun serializeCache(snapshot: CachedMarketSnapshot): String
    fun deserializeCache(rawJson: String): CachedMarketSnapshot?
    fun restoreChartCache(rawJson: String?)
    fun serializeChartCache(): String
}

object CoinGeckoParser {
    private val defaultNames = mapOf(
        "bitcoin" to ("Bitcoin" to "BTC"),
        "ethereum" to ("Ethereum" to "ETH"),
        "binancecoin" to ("BNB" to "BNB"),
        "tron" to ("TRON" to "TRX"),
        "tether" to ("Tether" to "USDT"),
        "solana" to ("Solana" to "SOL")
    )

    fun parseMarketQuotes(
        simplePriceJson: String,
        marketsJson: String?,
        coinIds: List<String>
    ): List<MarketPriceQuote> {
        val simpleObj = JSONObject(simplePriceJson)
        val sparklines = mutableMapOf<String, List<Double>>()
        val marketNames = mutableMapOf<String, Pair<String, String>>()
        val supplies = mutableMapOf<String, Double>()
        val marketCaps = mutableMapOf<String, Double>()
        val volumes = mutableMapOf<String, Double>()

        if (!marketsJson.isNullOrBlank()) {
            val arr = JSONArray(marketsJson)
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val id = item.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                val name = item.optString("name", "")
                val symbol = item.optString("symbol", "").uppercase()
                if (name.isNotBlank() && symbol.isNotBlank()) {
                    marketNames[id] = name to symbol
                }
                if (!item.isNull("circulating_supply")) supplies[id] = item.optDouble("circulating_supply")
                if (!item.isNull("market_cap")) marketCaps[id] = item.optDouble("market_cap")
                if (!item.isNull("total_volume")) volumes[id] = item.optDouble("total_volume")
                val sparkArr = item.optJSONObject("sparkline_in_7d")?.optJSONArray("price")
                if (sparkArr != null && sparkArr.length() >= 2) {
                    val raw = List(sparkArr.length()) { idx -> sparkArr.optDouble(idx, Double.NaN) }
                        .filter { !it.isNaN() && it.isFinite() && it > 0.0 }
                    if (raw.size >= 2) sparklines[id] = downsample(raw, maxPoints = 32)
                }
            }
        }

        val result = mutableListOf<MarketPriceQuote>()
        for (id in coinIds) {
            val coinObj = simpleObj.optJSONObject(id) ?: continue
            val usd = coinObj.optDouble("usd", Double.NaN)
            if (usd.isNaN() || !usd.isFinite() || usd <= 0.0) continue

            val pricesByFiat = mutableMapOf<String, Double>()
            FiatCurrency.entries.forEach { curr ->
                val v = coinObj.optDouble(curr.apiParam, Double.NaN)
                if (!v.isNaN() && v.isFinite() && v > 0.0) {
                    pricesByFiat[curr.code] = v
                }
            }

            val change24h = if (!coinObj.isNull("usd_24h_change")) {
                coinObj.optDouble("usd_24h_change", 0.0).takeIf { it.isFinite() } ?: 0.0
            } else 0.0
            val marketCap = marketCaps[id] ?: coinObj.optDouble("usd_market_cap", Double.NaN).takeIf { !it.isNaN() && it.isFinite() }
            val volume = volumes[id] ?: coinObj.optDouble("usd_24h_vol", Double.NaN).takeIf { !it.isNaN() && it.isFinite() }
            val (name, symbol) = marketNames[id] ?: defaultNames[id] ?: (id to id.uppercase())

            result.add(
                MarketPriceQuote(
                    coinGeckoId = id,
                    name = name,
                    symbol = symbol,
                    priceUsd = usd,
                    pricesByFiat = pricesByFiat,
                    change24hPercent = change24h,
                    marketCapUsd = marketCap,
                    volume24hUsd = volume,
                    circulatingSupply = supplies[id],
                    sparkline7d = sparklines[id].orEmpty()
                )
            )
        }
        return result
    }

    fun parseMarketChart(json: String): List<PricePoint> {
        val root = JSONObject(json)
        val pricesArr = root.optJSONArray("prices") ?: return emptyList()
        val points = ArrayList<PricePoint>(pricesArr.length())
        for (i in 0 until pricesArr.length()) {
            val entry = pricesArr.optJSONArray(i) ?: continue
            if (entry.length() < 2) continue
            val ts = entry.optLong(0, -1L)
            val price = entry.optDouble(1, Double.NaN)
            if (ts >= 0L && !price.isNaN() && price.isFinite() && price > 0.0) {
                points.add(PricePoint(timestampMs = ts, price = price))
            }
        }
        return downsamplePoints(points, maxPoints = 96)
    }

    fun parseBinanceKlines(json: String, fxMultiplier: Double): List<PricePoint> {
        val arr = JSONArray(json)
        val points = ArrayList<PricePoint>(arr.length())
        for (i in 0 until arr.length()) {
            val entry = arr.optJSONArray(i) ?: continue
            if (entry.length() < 5) continue
            val ts = entry.optLong(0, -1L)
            val closeStr = entry.optString(4, "")
            val close = closeStr.toDoubleOrNull() ?: continue
            val converted = close * fxMultiplier
            if (ts >= 0L && converted.isFinite() && converted > 0.0) {
                points.add(PricePoint(timestampMs = ts, price = converted))
            }
        }
        return downsamplePoints(points, maxPoints = 96)
    }

    private fun downsample(input: List<Double>, maxPoints: Int): List<Double> {
        if (input.size <= maxPoints) return input
        val step = (input.size - 1).toDouble() / (maxPoints - 1)
        return List(maxPoints) { i -> input[(i * step).toInt().coerceIn(0, input.lastIndex)] }
    }

    private fun downsamplePoints(input: List<PricePoint>, maxPoints: Int): List<PricePoint> {
        if (input.size <= maxPoints) return input
        val step = (input.size - 1).toDouble() / (maxPoints - 1)
        return List(maxPoints) { i -> input[(i * step).toInt().coerceIn(0, input.lastIndex)] }
    }
}

class CoinGeckoMarketRepository(
    private val api: CoinGeckoApiService = defaultApiService(),
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val minRefreshIntervalMs: Long = 15_000L
) : MarketDataRepository {

    companion object {
        const val BASE_URL = "https://api.coingecko.com/"
        val REQUIRED_COIN_IDS = listOf("bitcoin", "ethereum", "binancecoin", "tron", "tether", "solana")
        val ALL_FIAT_PARAMS: String = FiatCurrency.entries.joinToString(",") { it.apiParam }

        private val BINANCE_PAIR_BY_ID = mapOf(
            "bitcoin" to "BTCUSDT",
            "ethereum" to "ETHUSDT",
            "binancecoin" to "BNBUSDT",
            "tron" to "TRXUSDT",
            "solana" to "SOLUSDT"
        )

        fun defaultApiService(): CoinGeckoApiService {
            val client = OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(12, TimeUnit.SECONDS)
                .build()
            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .build()
                .create(CoinGeckoApiService::class.java)
        }
    }

    private val priceMutex = Mutex()
    private val chartMutex = Mutex()

    private var lastFetchAttemptMs: Long = 0L
    private var rateLimitedUntilMs: Long = 0L
    private var consecutiveRateLimits: Int = 0
    private var memoryCache: CachedMarketSnapshot? = null

    private data class CachedChartEntry(
        val points: List<PricePoint>,
        val updatedAtMs: Long,
        val sourceNote: String? = null
    )
    private val chartCache = mutableMapOf<String, CachedChartEntry>()

    override suspend fun fetchLivePrices(forceRefresh: Boolean): MarketFetchResult<CachedMarketSnapshot> =
        withContext(Dispatchers.IO) {
            priceMutex.withLock {
                val now = clockMs()
                if (now < rateLimitedUntilMs) {
                    val remainingSec = ((rateLimitedUntilMs - now) / 1000L).coerceAtLeast(1L)
                    return@withLock MarketFetchResult.Failure(
                        kind = MarketErrorKind.RATE_LIMITED,
                        message = "CoinGecko rate limit active. Retry in ${remainingSec}s.",
                        retryAfterSeconds = remainingSec
                    )
                }
                val existing = memoryCache
                if (!forceRefresh && existing != null && (now - lastFetchAttemptMs) < minRefreshIntervalMs) {
                    return@withLock MarketFetchResult.Success(existing, existing.fetchedAtMs)
                }
                lastFetchAttemptMs = now

                val idsCsv = REQUIRED_COIN_IDS.joinToString(",")
                try {
                    val simpleResp = api.getSimplePrices(
                        ids = idsCsv,
                        vsCurrencies = ALL_FIAT_PARAMS
                    )
                    if (simpleResp.code() == 429) {
                        val backoff = computeBackoffSeconds(simpleResp.headers()["Retry-After"])
                        rateLimitedUntilMs = now + backoff * 1000L
                        return@withLock MarketFetchResult.Failure(
                            kind = MarketErrorKind.RATE_LIMITED,
                            message = "CoinGecko rate limit reached. Try again in ${backoff}s.",
                            retryAfterSeconds = backoff
                        )
                    }
                    if (!simpleResp.isSuccessful) {
                        return@withLock MarketFetchResult.Failure(
                            kind = MarketErrorKind.SERVER_ERROR,
                            message = "Market data server error (HTTP ${simpleResp.code()})."
                        )
                    }
                    val simpleBody = simpleResp.body()?.string().orEmpty()
                    if (simpleBody.isBlank()) {
                        return@withLock MarketFetchResult.Failure(
                            kind = MarketErrorKind.EMPTY_DATA,
                            message = "Market data provider returned an empty response."
                        )
                    }

                    // Sparklines & market metadata are best-effort; prices still update cleanly if rate-limited.
                    val marketsBody = try {
                        val marketsResp = api.getMarkets(vsCurrency = "usd", ids = idsCsv)
                        if (marketsResp.isSuccessful) marketsResp.body()?.string() else null
                    } catch (_: Exception) {
                        null
                    }

                    val parsed = CoinGeckoParser.parseMarketQuotes(simpleBody, marketsBody, REQUIRED_COIN_IDS)
                    if (parsed.isEmpty()) {
                        return@withLock MarketFetchResult.Failure(
                            kind = MarketErrorKind.EMPTY_DATA,
                            message = "No valid crypto prices returned by CoinGecko."
                        )
                    }

                    consecutiveRateLimits = 0
                    val snapshot = CachedMarketSnapshot(quotes = parsed, fetchedAtMs = now)
                    memoryCache = snapshot
                    MarketFetchResult.Success(snapshot, now)
                } catch (_: IOException) {
                    MarketFetchResult.Failure(
                        kind = MarketErrorKind.OFFLINE,
                        message = "No internet connection. Unable to fetch live prices."
                    )
                } catch (_: Exception) {
                    MarketFetchResult.Failure(
                        kind = MarketErrorKind.PARSE_ERROR,
                        message = "Unable to parse market price response."
                    )
                }
            }
        }

    override suspend fun fetchHistoricalChart(
        coinGeckoId: String,
        currency: FiatCurrency,
        timeframe: ChartTimeframe,
        fxRates: Map<String, Double>,
        forceRefresh: Boolean
    ): MarketFetchResult<ChartPayload> = withContext(Dispatchers.IO) {
        chartMutex.withLock {
            val now = clockMs()
            val cacheKey = "${coinGeckoId}_${currency.apiParam}_${timeframe.coinGeckoDays}"
            val cached = chartCache[cacheKey]
            val ttlMs = if (timeframe == ChartTimeframe.D1) 120_000L else 300_000L
            if (!forceRefresh && cached != null && (now - cached.updatedAtMs) < ttlMs) {
                return@withLock MarketFetchResult.Success(
                    ChartPayload(cached.points, cached.updatedAtMs, isStale = false, sourceNote = cached.sourceNote),
                    cached.updatedAtMs
                )
            }

            // Use Binance public monthly klines for ALL-time history (CoinGecko public tier returns HTTP 401 on days=max).
            if (timeframe == ChartTimeframe.ALL) {
                val binanceResult = fetchAllTimeViaBinance(coinGeckoId, currency, fxRates, now)
                if (binanceResult != null) {
                    when (binanceResult) {
                        is MarketFetchResult.Success -> {
                            chartCache[cacheKey] = CachedChartEntry(
                                binanceResult.data.points,
                                binanceResult.data.updatedAtMs,
                                binanceResult.data.sourceNote
                            )
                            return@withLock binanceResult
                        }
                        is MarketFetchResult.Failure -> {
                            if (cached != null) {
                                return@withLock MarketFetchResult.Success(
                                    ChartPayload(cached.points, cached.updatedAtMs, isStale = true, sourceNote = "Cached history (live request failed)"),
                                    cached.updatedAtMs
                                )
                            }
                            // Continue to fallback 1Y CoinGecko chart with clear label
                        }
                    }
                }
            }

            if (now < rateLimitedUntilMs) {
                if (cached != null) {
                    return@withLock MarketFetchResult.Success(
                        ChartPayload(cached.points, cached.updatedAtMs, isStale = true, sourceNote = "Cached chart (rate limit active)"),
                        cached.updatedAtMs
                    )
                }
                val remainingSec = ((rateLimitedUntilMs - now) / 1000L).coerceAtLeast(1L)
                return@withLock MarketFetchResult.Failure(
                    kind = MarketErrorKind.RATE_LIMITED,
                    message = "CoinGecko rate limit active. Retry in ${remainingSec}s.",
                    retryAfterSeconds = remainingSec
                )
            }

            val effectiveDays = if (timeframe == ChartTimeframe.ALL) "365" else timeframe.coinGeckoDays
            val fallbackNote = if (timeframe == ChartTimeframe.ALL) {
                "Showing max available 1-year range from CoinGecko public tier"
            } else null

            try {
                val response = api.getMarketChart(
                    coinId = coinGeckoId,
                    vsCurrency = currency.apiParam,
                    days = effectiveDays
                )
                if (response.code() == 429) {
                    val backoff = computeBackoffSeconds(response.headers()["Retry-After"])
                    rateLimitedUntilMs = now + backoff * 1000L
                    if (cached != null) {
                        return@withLock MarketFetchResult.Success(
                            ChartPayload(cached.points, cached.updatedAtMs, isStale = true, sourceNote = "Cached chart (rate limit active)"),
                            cached.updatedAtMs
                        )
                    }
                    return@withLock MarketFetchResult.Failure(
                        kind = MarketErrorKind.RATE_LIMITED,
                        message = "CoinGecko rate limit reached. Retry in ${backoff}s.",
                        retryAfterSeconds = backoff
                    )
                }
                if (!response.isSuccessful) {
                    if (cached != null) {
                        return@withLock MarketFetchResult.Success(
                            ChartPayload(cached.points, cached.updatedAtMs, isStale = true, sourceNote = "Cached chart (server HTTP ${response.code()})"),
                            cached.updatedAtMs
                        )
                    }
                    return@withLock MarketFetchResult.Failure(
                        kind = MarketErrorKind.SERVER_ERROR,
                        message = "Unable to load chart data (HTTP ${response.code()})."
                    )
                }
                val body = response.body()?.string().orEmpty()
                val points = CoinGeckoParser.parseMarketChart(body)
                if (points.size < 2) {
                    return@withLock MarketFetchResult.Failure(
                        kind = MarketErrorKind.EMPTY_DATA,
                        message = "No historical price points returned for this timeframe."
                    )
                }
                consecutiveRateLimits = 0
                chartCache[cacheKey] = CachedChartEntry(points, now, fallbackNote)
                MarketFetchResult.Success(
                    ChartPayload(points, now, isStale = false, sourceNote = fallbackNote),
                    now
                )
            } catch (_: IOException) {
                if (cached != null) {
                    return@withLock MarketFetchResult.Success(
                        ChartPayload(cached.points, cached.updatedAtMs, isStale = true, sourceNote = "Offline • showing cached chart"),
                        cached.updatedAtMs
                    )
                }
                MarketFetchResult.Failure(
                    kind = MarketErrorKind.OFFLINE,
                    message = "Offline. Connect to load historical price chart."
                )
            } catch (_: Exception) {
                if (cached != null) {
                    return@withLock MarketFetchResult.Success(
                        ChartPayload(cached.points, cached.updatedAtMs, isStale = true, sourceNote = "Showing cached chart"),
                        cached.updatedAtMs
                    )
                }
                MarketFetchResult.Failure(
                    kind = MarketErrorKind.PARSE_ERROR,
                    message = "Unable to parse historical chart data."
                )
            }
        }
    }

    private suspend fun fetchAllTimeViaBinance(
        coinGeckoId: String,
        currency: FiatCurrency,
        fxRates: Map<String, Double>,
        now: Long
    ): MarketFetchResult<ChartPayload>? {
        val pair = BINANCE_PAIR_BY_ID[coinGeckoId] ?: return null
        val fx = if (currency == FiatCurrency.USD) 1.0 else fxRates[currency.code] ?: return null
        return try {
            val url = "https://api.binance.com/api/v3/klines?symbol=$pair&interval=1M&limit=120"
            val resp = api.getExternalUrl(url)
            if (!resp.isSuccessful) {
                return MarketFetchResult.Failure(MarketErrorKind.SERVER_ERROR, "All-time history HTTP ${resp.code()}")
            }
            val body = resp.body()?.string().orEmpty()
            val points = CoinGeckoParser.parseBinanceKlines(body, fx)
            if (points.size < 2) {
                MarketFetchResult.Failure(MarketErrorKind.EMPTY_DATA, "No all-time history available.")
            } else {
                val note = if (currency == FiatCurrency.USD) "All-time monthly history (Binance)"
                else "All-time monthly history (Binance • FX converted)"
                MarketFetchResult.Success(ChartPayload(points, now, isStale = false, sourceNote = note), now)
            }
        } catch (_: IOException) {
            MarketFetchResult.Failure(MarketErrorKind.OFFLINE, "Offline")
        } catch (_: Exception) {
            MarketFetchResult.Failure(MarketErrorKind.PARSE_ERROR, "Unable to parse all-time history")
        }
    }

    private fun computeBackoffSeconds(retryAfterHeader: String?): Long {
        val headerVal = retryAfterHeader?.toLongOrNull()
        if (headerVal != null && headerVal > 0L) {
            consecutiveRateLimits++
            return headerVal.coerceAtMost(300L)
        }
        val exp = (15.0 * 2.0.pow(consecutiveRateLimits.coerceAtMost(4))).toLong()
        consecutiveRateLimits++
        return min(300L, exp.coerceAtLeast(15L))
    }

    override fun serializeCache(snapshot: CachedMarketSnapshot): String {
        val root = JSONObject()
        root.put("fetchedAtMs", snapshot.fetchedAtMs)
        val arr = JSONArray()
        snapshot.quotes.forEach { q ->
            val obj = JSONObject()
            obj.put("id", q.coinGeckoId)
            obj.put("name", q.name)
            obj.put("symbol", q.symbol)
            obj.put("usd", q.priceUsd)
            obj.put("change24h", q.change24hPercent)
            val fiatObj = JSONObject()
            q.pricesByFiat.forEach { (code, value) -> fiatObj.put(code, value) }
            obj.put("pricesByFiat", fiatObj)
            if (q.marketCapUsd != null) obj.put("marketCapUsd", q.marketCapUsd)
            if (q.volume24hUsd != null) obj.put("volume24hUsd", q.volume24hUsd)
            if (q.circulatingSupply != null) obj.put("supply", q.circulatingSupply)
            val spark = JSONArray()
            q.sparkline7d.forEach { spark.put(it) }
            obj.put("sparkline", spark)
            arr.put(obj)
        }
        root.put("quotes", arr)
        return root.toString()
    }

    override fun deserializeCache(rawJson: String): CachedMarketSnapshot? = try {
        val root = JSONObject(rawJson)
        val fetchedAtMs = root.optLong("fetchedAtMs", 0L)
        val arr = root.optJSONArray("quotes") ?: return null
        val quotes = mutableListOf<MarketPriceQuote>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val usd = obj.optDouble("usd", Double.NaN)
            if (usd.isNaN() || usd <= 0.0) continue
            val fiatMap = mutableMapOf<String, Double>()
            val fiatObj = obj.optJSONObject("pricesByFiat")
            if (fiatObj != null) {
                fiatObj.keys().forEach { code ->
                    val v = fiatObj.optDouble(code, Double.NaN)
                    if (!v.isNaN() && v.isFinite() && v > 0.0) fiatMap[code] = v
                }
            } else {
                // Backward-compatible read for older cache format
                fiatMap["USD"] = usd
                val inr = obj.optDouble("inr", Double.NaN)
                if (!inr.isNaN() && inr > 0.0) fiatMap["INR"] = inr
            }
            val sparkArr = obj.optJSONArray("sparkline")
            val spark = if (sparkArr != null) {
                List(sparkArr.length()) { idx -> sparkArr.optDouble(idx, Double.NaN) }.filter { !it.isNaN() && it > 0.0 }
            } else emptyList()
            quotes.add(
                MarketPriceQuote(
                    coinGeckoId = obj.optString("id"),
                    name = obj.optString("name"),
                    symbol = obj.optString("symbol"),
                    priceUsd = usd,
                    pricesByFiat = fiatMap,
                    change24hPercent = obj.optDouble("change24h", 0.0),
                    marketCapUsd = obj.optDouble("marketCapUsd", Double.NaN).takeIf { !it.isNaN() },
                    volume24hUsd = obj.optDouble("volume24hUsd", Double.NaN).takeIf { !it.isNaN() },
                    circulatingSupply = obj.optDouble("supply", Double.NaN).takeIf { !it.isNaN() },
                    sparkline7d = spark
                )
            )
        }
        if (quotes.isEmpty() || fetchedAtMs <= 0L) null else CachedMarketSnapshot(quotes, fetchedAtMs)
    } catch (_: Exception) {
        null
    }

    override fun restoreChartCache(rawJson: String?) {
        if (rawJson.isNullOrBlank()) return
        try {
            val root = JSONObject(rawJson)
            root.keys().forEach { key ->
                val obj = root.optJSONObject(key) ?: return@forEach
                val ts = obj.optLong("ts", 0L)
                val note = obj.optString("note", "").takeIf { it.isNotBlank() }
                val arr = obj.optJSONArray("points") ?: return@forEach
                val pts = mutableListOf<PricePoint>()
                for (i in 0 until arr.length()) {
                    val pair = arr.optJSONArray(i) ?: continue
                    if (pair.length() < 2) continue
                    val pTs = pair.optLong(0, -1L)
                    val pVal = pair.optDouble(1, Double.NaN)
                    if (pTs >= 0L && !pVal.isNaN() && pVal > 0.0) pts.add(PricePoint(pTs, pVal))
                }
                if (ts > 0L && pts.size >= 2) {
                    chartCache[key] = CachedChartEntry(pts, ts, note)
                }
            }
        } catch (_: Exception) {
            // Ignore corrupted cache cleanly
        }
    }

    override fun serializeChartCache(): String {
        val root = JSONObject()
        // Keep at most 18 most recently updated chart entries to stay lightweight inside DataStore.
        chartCache.entries.sortedByDescending { it.value.updatedAtMs }.take(18).forEach { (key, entry) ->
            val obj = JSONObject()
            obj.put("ts", entry.updatedAtMs)
            if (!entry.sourceNote.isNullOrBlank()) obj.put("note", entry.sourceNote)
            val arr = JSONArray()
            entry.points.forEach { pt ->
                arr.put(JSONArray().put(pt.timestampMs).put(pt.price))
            }
            obj.put("points", arr)
            root.put(key, obj)
        }
        return root.toString()
    }
}
