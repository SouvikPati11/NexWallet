package com.example.core.data

import com.example.core.model.FiatCurrency
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import org.json.JSONObject
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.GET
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Free public FX exchange-rate provider (USD base, no API key required).
 * Never substitutes fabricated fallback rates on failure.
 */
interface ExchangeRateApiService {
    @GET("v6/latest/USD")
    suspend fun getLatestUsdRates(): Response<ResponseBody>
}

data class ExchangeRateSnapshot(
    val rates: Map<String, Double>,
    val updatedAtMs: Long
)

interface ExchangeRateRepository {
    suspend fun fetchRates(): MarketFetchResult<ExchangeRateSnapshot>
    fun serializeCache(snapshot: ExchangeRateSnapshot): String
    fun deserializeCache(rawJson: String): ExchangeRateSnapshot?
}

object ExchangeRateParser {
    fun parseLatestUsdRates(json: String): Map<String, Double> {
        val root = JSONObject(json)
        if (!root.optString("result", "success").equals("success", ignoreCase = true)) {
            return emptyMap()
        }
        val ratesObj = root.optJSONObject("rates") ?: return emptyMap()
        val map = mutableMapOf<String, Double>("USD" to 1.0)
        FiatCurrency.entries.forEach { curr ->
            if (curr == FiatCurrency.USD) return@forEach
            val v = ratesObj.optDouble(curr.code, Double.NaN)
            if (!v.isNaN() && v.isFinite() && v > 0.0) {
                map[curr.code] = v
            }
        }
        return map
    }
}

class LiveExchangeRateRepository(
    private val api: ExchangeRateApiService = defaultApi(),
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val cacheTtlMs: Long = 30 * 60_000L // 30 minutes
) : ExchangeRateRepository {

    companion object {
        const val BASE_URL = "https://open.er-api.com/"

        fun defaultApi(): ExchangeRateApiService {
            val client = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .build()
            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .build()
                .create(ExchangeRateApiService::class.java)
        }
    }

    private val mutex = Mutex()
    private var memoryCache: ExchangeRateSnapshot? = null

    override suspend fun fetchRates(): MarketFetchResult<ExchangeRateSnapshot> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val now = clockMs()
            val cached = memoryCache
            if (cached != null && (now - cached.updatedAtMs) < cacheTtlMs) {
                return@withLock MarketFetchResult.Success(cached, cached.updatedAtMs)
            }
            try {
                val resp = api.getLatestUsdRates()
                if (resp.code() == 429) {
                    return@withLock MarketFetchResult.Failure(
                        MarketErrorKind.RATE_LIMITED,
                        "Exchange-rate limit reached. Please retry shortly."
                    )
                }
                if (!resp.isSuccessful) {
                    return@withLock MarketFetchResult.Failure(
                        MarketErrorKind.SERVER_ERROR,
                        "Exchange-rate service error (HTTP ${resp.code()})."
                    )
                }
                val body = resp.body()?.string().orEmpty()
                val parsed = ExchangeRateParser.parseLatestUsdRates(body)
                if (parsed.size <= 1) {
                    return@withLock MarketFetchResult.Failure(
                        MarketErrorKind.EMPTY_DATA,
                        "Exchange-rate provider returned no currency rates."
                    )
                }
                val snapshot = ExchangeRateSnapshot(parsed, now)
                memoryCache = snapshot
                MarketFetchResult.Success(snapshot, now)
            } catch (_: IOException) {
                MarketFetchResult.Failure(
                    MarketErrorKind.OFFLINE,
                    "No internet connection. Unable to update fiat exchange rates."
                )
            } catch (_: Exception) {
                MarketFetchResult.Failure(
                    MarketErrorKind.PARSE_ERROR,
                    "Unable to parse exchange-rate response."
                )
            }
        }
    }

    override fun serializeCache(snapshot: ExchangeRateSnapshot): String {
        val root = JSONObject()
        root.put("updatedAtMs", snapshot.updatedAtMs)
        val ratesObj = JSONObject()
        snapshot.rates.forEach { (k, v) -> ratesObj.put(k, v) }
        root.put("rates", ratesObj)
        return root.toString()
    }

    override fun deserializeCache(rawJson: String): ExchangeRateSnapshot? = try {
        val root = JSONObject(rawJson)
        val ts = root.optLong("updatedAtMs", 0L)
        val obj = root.optJSONObject("rates") ?: return null
        val rates = mutableMapOf<String, Double>()
        obj.keys().forEach { key ->
            val v = obj.optDouble(key, Double.NaN)
            if (!v.isNaN() && v.isFinite() && v > 0.0) rates[key] = v
        }
        if (ts <= 0L || rates.isEmpty()) null else ExchangeRateSnapshot(rates, ts)
    } catch (_: Exception) {
        null
    }
}
