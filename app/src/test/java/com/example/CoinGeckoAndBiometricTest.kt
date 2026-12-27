package com.example

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import com.example.core.data.CoinGeckoApiService
import com.example.core.data.CoinGeckoMarketRepository
import com.example.core.data.CoinGeckoParser
import com.example.core.data.MarketErrorKind
import com.example.core.data.MarketFetchResult
import com.example.core.model.ChartTimeframe
import com.example.core.model.FiatCurrency
import com.example.core.security.BiometricAuthManager
import com.example.core.security.BiometricAuthResult
import com.example.core.security.BiometricAvailability
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response
import java.io.IOException

private class FakeCoinGeckoApi(
    private val simpleHandler: () -> Response<ResponseBody>,
    private val marketsHandler: () -> Response<ResponseBody> = {
        Response.success("[]".toResponseBody("application/json".toMediaType()))
    },
    private val chartHandler: () -> Response<ResponseBody> = {
        Response.success("""{"prices":[]}""".toResponseBody("application/json".toMediaType()))
    }
) : CoinGeckoApiService {
    var simpleCallCount = 0
    override suspend fun getSimplePrices(
        ids: String,
        vsCurrencies: String,
        include24hChange: Boolean,
        includeMarketCap: Boolean,
        include24hVol: Boolean
    ): Response<ResponseBody> {
        simpleCallCount++
        return simpleHandler()
    }

    override suspend fun getMarkets(
        vsCurrency: String,
        ids: String,
        priceChangePercentage: String,
        sparkline: Boolean
    ): Response<ResponseBody> = marketsHandler()

    override suspend fun getMarketChart(
        coinId: String,
        vsCurrency: String,
        days: String
    ): Response<ResponseBody> = chartHandler()
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CoinGeckoAndBiometricTest {

    private val validSimpleJson = """
        {
          "bitcoin": {"usd": 95000.5, "inr": 8100000.0, "usd_24h_change": 2.45, "usd_market_cap": 1880000000000.0, "usd_24h_vol": 42000000000.0},
          "ethereum": {"usd": 3400.25, "inr": 290000.0, "usd_24h_change": -1.2},
          "binancecoin": {"usd": 680.0, "inr": 58000.0, "usd_24h_change": 0.5},
          "tron": {"usd": 0.25, "inr": 21.3, "usd_24h_change": 1.1},
          "tether": {"usd": 1.0, "inr": 85.2, "usd_24h_change": 0.01}
        }
    """.trimIndent()

    private val validMarketsJson = """
        [
          {
            "id": "bitcoin",
            "name": "Bitcoin",
            "symbol": "btc",
            "market_cap": 1885000000000.0,
            "total_volume": 43000000000.0,
            "circulating_supply": 19800000.0,
            "sparkline_in_7d": {"price": [90000.0, 91000.0, 93000.0, 95000.5]}
          }
        ]
    """.trimIndent()

    @Test
    fun `parser extracts all five coins with sparkline and skips invalid entries`() {
        val quotes = CoinGeckoParser.parseMarketQuotes(
            simplePriceJson = validSimpleJson,
            marketsJson = validMarketsJson,
            coinIds = CoinGeckoMarketRepository.REQUIRED_COIN_IDS
        )
        assertEquals(5, quotes.size)
        val btc = quotes.first { it.coinGeckoId == "bitcoin" }
        assertEquals("Bitcoin", btc.name)
        assertEquals("BTC", btc.symbol)
        assertEquals(95000.5, btc.priceUsd, 0.01)
        assertEquals(8100000.0, btc.priceInr, 0.01)
        assertEquals(2.45, btc.change24hPercent, 0.001)
        assertEquals(4, btc.sparkline7d.size)
        assertEquals(19800000.0, btc.circulatingSupply!!, 0.1)
    }

    @Test
    fun `parser ignores coins missing positive usd or inr price`() {
        val partial = """{"bitcoin":{"usd":95000.0},"ethereum":{"usd":0.0,"inr":100.0},"tron":{"usd":0.2,"inr":17.0}}"""
        val quotes = CoinGeckoParser.parseMarketQuotes(partial, null, listOf("bitcoin", "ethereum", "tron"))
        assertEquals(1, quotes.size)
        assertEquals("tron", quotes.first().coinGeckoId)
    }

    @Test
    fun `chart parser filters invalid entries and downsamples large datasets`() {
        val sb = StringBuilder("""{"prices":[""")
        sb.append("[1000,-5],") // invalid negative price filtered out
        for (i in 0 until 200) {
            if (i > 0) sb.append(',')
            sb.append("[${1000L + i * 60_000L},${100.0 + i}]")
        }
        sb.append("]}")

        val parsed = CoinGeckoParser.parseMarketChart(sb.toString())
        assertEquals(90, parsed.size)
        assertEquals(100.0, parsed.first().price, 0.001)
        assertEquals(299.0, parsed.last().price, 0.001)
        assertTrue(CoinGeckoParser.parseMarketChart("""{"prices":[]}""").isEmpty())
    }

    @Test
    fun `repository succeeds on HTTP 200 and debounces repeated refreshes`() = runTest {
        var now = 10_000L
        val fakeApi = FakeCoinGeckoApi(
            simpleHandler = { Response.success(validSimpleJson.toResponseBody("application/json".toMediaType())) },
            marketsHandler = { Response.success(validMarketsJson.toResponseBody("application/json".toMediaType())) }
        )
        val repo = CoinGeckoMarketRepository(api = fakeApi, clockMs = { now }, minRefreshIntervalMs = 15_000L)

        val first = repo.fetchLivePrices()
        assertTrue(first is MarketFetchResult.Success)
        assertEquals(5, (first as MarketFetchResult.Success).data.quotes.size)
        assertEquals(1, fakeApi.simpleCallCount)

        // Within debounce interval -> served from cache without hitting API again
        now += 5_000L
        val second = repo.fetchLivePrices()
        assertTrue(second is MarketFetchResult.Success)
        assertEquals(1, fakeApi.simpleCallCount)

        // Cache serialization round-trip
        val json = repo.serializeCache(first.data)
        val restored = repo.deserializeCache(json)
        assertNotNull(restored)
        assertEquals(5, restored!!.quotes.size)
        assertEquals(first.data.fetchedAtMs, restored.fetchedAtMs)
        assertNull(repo.deserializeCache("{not valid json"))
    }

    @Test
    fun `repository handles HTTP 429 rate limit with retry after backoff`() = runTest {
        var now = 50_000L
        val fakeApi = FakeCoinGeckoApi(
            simpleHandler = {
                val raw = okhttp3.Response.Builder()
                    .request(okhttp3.Request.Builder().url("https://api.coingecko.com/api/v3/simple/price").build())
                    .protocol(okhttp3.Protocol.HTTP_1_1)
                    .code(429)
                    .message("Too Many Requests")
                    .header("Retry-After", "45")
                    .build()
                Response.error("rate limited".toResponseBody(null), raw)
            }
        )
        val repo = CoinGeckoMarketRepository(api = fakeApi, clockMs = { now })

        val r1 = repo.fetchLivePrices()
        assertTrue(r1 is MarketFetchResult.Failure)
        assertEquals(MarketErrorKind.RATE_LIMITED, (r1 as MarketFetchResult.Failure).kind)
        assertEquals(45L, r1.retryAfterSeconds)

        // Follow-up call inside backoff window does not hit API again
        now += 10_000L
        val r2 = repo.fetchLivePrices()
        assertTrue(r2 is MarketFetchResult.Failure)
        assertEquals(MarketErrorKind.RATE_LIMITED, (r2 as MarketFetchResult.Failure).kind)
        assertEquals(1, fakeApi.simpleCallCount)
    }

    @Test
    fun `repository reports server error offline and empty data without fake fallback`() = runTest {
        val serverErrRepo = CoinGeckoMarketRepository(
            api = FakeCoinGeckoApi(simpleHandler = {
                Response.error(500, "err".toResponseBody(null))
            })
        )
        val errRes = serverErrRepo.fetchLivePrices()
        assertTrue(errRes is MarketFetchResult.Failure)
        assertEquals(MarketErrorKind.SERVER_ERROR, (errRes as MarketFetchResult.Failure).kind)

        val offlineRepo = CoinGeckoMarketRepository(
            api = FakeCoinGeckoApi(simpleHandler = { throw IOException("Network unreachable") })
        )
        val offRes = offlineRepo.fetchLivePrices()
        assertTrue(offRes is MarketFetchResult.Failure)
        assertEquals(MarketErrorKind.OFFLINE, (offRes as MarketFetchResult.Failure).kind)

        val emptyRepo = CoinGeckoMarketRepository(
            api = FakeCoinGeckoApi(simpleHandler = {
                Response.success("{}".toResponseBody("application/json".toMediaType()))
            })
        )
        val empRes = emptyRepo.fetchLivePrices()
        assertTrue(empRes is MarketFetchResult.Failure)
        assertEquals(MarketErrorKind.EMPTY_DATA, (empRes as MarketFetchResult.Failure).kind)

        val emptyChart = emptyRepo.fetchHistoricalChart("bitcoin", FiatCurrency.INR, ChartTimeframe.M1)
        assertTrue(emptyChart is MarketFetchResult.Failure)
        assertEquals(MarketErrorKind.EMPTY_DATA, (emptyChart as MarketFetchResult.Failure).kind)
    }

    @Test
    fun `repository parses historical chart successfully`() = runTest {
        val repo = CoinGeckoMarketRepository(
            api = FakeCoinGeckoApi(
                simpleHandler = { Response.success("{}".toResponseBody(null)) },
                chartHandler = {
                    Response.success(
                        """{"prices":[[1700000000000,7500000.0],[1700003600000,7550000.0],[1700007200000,7600000.0]]}"""
                            .toResponseBody("application/json".toMediaType())
                    )
                }
            )
        )
        val res = repo.fetchHistoricalChart("bitcoin", FiatCurrency.INR, ChartTimeframe.D7)
        assertTrue(res is MarketFetchResult.Success)
        assertEquals(3, (res as MarketFetchResult.Success).data.size)
    }

    @Test
    fun `biometric availability and error mappings cover all critical codes`() {
        assertEquals(
            BiometricAvailability.Available,
            BiometricAuthManager.mapCanAuthenticateResult(BiometricManager.BIOMETRIC_SUCCESS)
        )
        assertTrue(
            BiometricAuthManager.mapCanAuthenticateResult(BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE)
                is BiometricAvailability.Unavailable
        )
        assertTrue(
            BiometricAuthManager.mapCanAuthenticateResult(BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE)
                is BiometricAvailability.Unavailable
        )
        assertTrue(
            BiometricAuthManager.mapCanAuthenticateResult(BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED)
                is BiometricAvailability.Unavailable
        )

        assertTrue(
            BiometricAuthManager.mapAuthError(BiometricPrompt.ERROR_USER_CANCELED, "Cancelled")
                is BiometricAuthResult.Cancelled
        )
        assertTrue(
            BiometricAuthManager.mapAuthError(BiometricPrompt.ERROR_NEGATIVE_BUTTON, "Cancel")
                is BiometricAuthResult.Cancelled
        )
        assertTrue(
            BiometricAuthManager.mapAuthError(BiometricPrompt.ERROR_LOCKOUT, "")
                is BiometricAuthResult.Error
        )
        assertTrue(
            BiometricAuthManager.mapAuthError(BiometricPrompt.ERROR_LOCKOUT_PERMANENT, "")
                is BiometricAuthResult.Error
        )
        assertTrue(
            BiometricAuthManager.mapAuthError(BiometricPrompt.ERROR_NO_BIOMETRICS, "")
                is BiometricAuthResult.Error
        )
    }
}
