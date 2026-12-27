package com.example

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import com.example.core.data.CoinGeckoApiService
import com.example.core.data.CoinGeckoMarketRepository
import com.example.core.data.CoinGeckoParser
import com.example.core.data.ExchangeRateApiService
import com.example.core.data.ExchangeRateParser
import com.example.core.data.LiveExchangeRateRepository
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
    },
    private val externalHandler: (String) -> Response<ResponseBody> = {
        Response.success("[]".toResponseBody("application/json".toMediaType()))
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

    override suspend fun getExternalUrl(fullUrl: String): Response<ResponseBody> = externalHandler(fullUrl)
}

private class FakeExchangeRateApi(
    private val handler: () -> Response<ResponseBody>
) : ExchangeRateApiService {
    var callCount = 0
    override suspend fun getLatestUsdRates(): Response<ResponseBody> {
        callCount++
        return handler()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CoinGeckoAndBiometricTest {

    private val validSimpleJson = """
        {
          "bitcoin": {"usd": 95000.5, "inr": 8100000.0, "eur": 88000.0, "jpy": 14500000.0, "usd_24h_change": 2.45, "usd_market_cap": 1880000000000.0, "usd_24h_vol": 42000000000.0},
          "ethereum": {"usd": 3400.25, "inr": 290000.0, "usd_24h_change": -1.2},
          "binancecoin": {"usd": 680.0, "inr": 58000.0, "usd_24h_change": 0.5},
          "tron": {"usd": 0.25, "inr": 21.3, "usd_24h_change": 1.1},
          "tether": {"usd": 1.0, "inr": 85.2, "usd_24h_change": 0.01},
          "solana": {"usd": 185.75, "inr": 15800.0, "usd_24h_change": 4.2}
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
    fun `parser extracts all six coins including solana and multi fiat quotes`() {
        val quotes = CoinGeckoParser.parseMarketQuotes(
            simplePriceJson = validSimpleJson,
            marketsJson = validMarketsJson,
            coinIds = CoinGeckoMarketRepository.REQUIRED_COIN_IDS
        )
        assertEquals(6, quotes.size)
        val btc = quotes.first { it.coinGeckoId == "bitcoin" }
        assertEquals("Bitcoin", btc.name)
        assertEquals("BTC", btc.symbol)
        assertEquals(95000.5, btc.priceUsd, 0.01)
        assertEquals(8100000.0, btc.priceIn(FiatCurrency.INR)!!, 0.01)
        assertEquals(88000.0, btc.priceIn(FiatCurrency.EUR)!!, 0.01)
        assertEquals(14500000.0, btc.priceIn(FiatCurrency.JPY)!!, 0.01)
        assertEquals(2.45, btc.change24hPercent, 0.001)
        assertEquals(4, btc.sparkline7d.size)
        assertEquals(19800000.0, btc.circulatingSupply!!, 0.1)

        val sol = quotes.first { it.coinGeckoId == "solana" }
        assertEquals("SOL", sol.symbol)
        assertEquals(185.75, sol.priceUsd, 0.01)
    }

    @Test
    fun `parser ignores coins missing positive usd price`() {
        val partial = """{"bitcoin":{"usd":0.0},"ethereum":{"usd":-5.0},"tron":{"usd":0.2,"inr":17.0}}"""
        val quotes = CoinGeckoParser.parseMarketQuotes(partial, null, listOf("bitcoin", "ethereum", "tron"))
        assertEquals(1, quotes.size)
        assertEquals("tron", quotes.first().coinGeckoId)
    }

    @Test
    fun `chart parser filters invalid entries downsamples and parses binance klines`() {
        val sb = StringBuilder("""{"prices":[""")
        sb.append("[1000,-5],")
        for (i in 0 until 200) {
            if (i > 0) sb.append(',')
            sb.append("[${1000L + i * 60_000L},${100.0 + i}]")
        }
        sb.append("]}")

        val parsed = CoinGeckoParser.parseMarketChart(sb.toString())
        assertEquals(96, parsed.size)
        assertEquals(100.0, parsed.first().price, 0.001)
        assertEquals(299.0, parsed.last().price, 0.001)
        assertTrue(CoinGeckoParser.parseMarketChart("""{"prices":[]}""").isEmpty())

        val klines = """[[1700000000000,"30000","35000","29000","34000.5"],[1702592000000,"34000","40000","33000","39000.0"]]"""
        val eurPoints = CoinGeckoParser.parseBinanceKlines(klines, fxMultiplier = 0.9)
        assertEquals(2, eurPoints.size)
        assertEquals(34000.5 * 0.9, eurPoints[0].price, 0.01)
    }

    @Test
    fun `repository succeeds debounces and round trips market and chart caches`() = runTest {
        var now = 10_000L
        val fakeApi = FakeCoinGeckoApi(
            simpleHandler = { Response.success(validSimpleJson.toResponseBody("application/json".toMediaType())) },
            marketsHandler = { Response.success(validMarketsJson.toResponseBody("application/json".toMediaType())) },
            chartHandler = {
                Response.success(
                    """{"prices":[[1700000000000,90000.0],[1700003600000,91000.0]]}"""
                        .toResponseBody("application/json".toMediaType())
                )
            }
        )
        val repo = CoinGeckoMarketRepository(api = fakeApi, clockMs = { now }, minRefreshIntervalMs = 15_000L)

        val first = repo.fetchLivePrices()
        assertTrue(first is MarketFetchResult.Success)
        assertEquals(6, (first as MarketFetchResult.Success).data.quotes.size)
        assertEquals(1, fakeApi.simpleCallCount)

        now += 5_000L
        val second = repo.fetchLivePrices()
        assertTrue(second is MarketFetchResult.Success)
        assertEquals(1, fakeApi.simpleCallCount)

        val json = repo.serializeCache(first.data)
        val restored = repo.deserializeCache(json)
        assertNotNull(restored)
        assertEquals(6, restored!!.quotes.size)
        assertNull(repo.deserializeCache("{not valid json"))

        // Chart cache round-trip
        val chartRes = repo.fetchHistoricalChart("bitcoin", FiatCurrency.USD, ChartTimeframe.D7)
        assertTrue(chartRes is MarketFetchResult.Success)
        val serializedCharts = repo.serializeChartCache()
        val repo2 = CoinGeckoMarketRepository(
            api = FakeCoinGeckoApi(
                simpleHandler = { Response.error(500, "err".toResponseBody(null)) },
                chartHandler = { throw IOException("offline") }
            ),
            clockMs = { now + 60_000L }
        )
        repo2.restoreChartCache(serializedCharts)
        val staleChart = repo2.fetchHistoricalChart("bitcoin", FiatCurrency.USD, ChartTimeframe.D7, forceRefresh = true)
        assertTrue(staleChart is MarketFetchResult.Success)
        assertTrue((staleChart as MarketFetchResult.Success).data.isStale)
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

        now += 10_000L
        val r2 = repo.fetchLivePrices()
        assertTrue(r2 is MarketFetchResult.Failure)
        assertEquals(1, fakeApi.simpleCallCount)
    }

    @Test
    fun `repository reports errors without fake fallback and uses binance klines for ALL timeframe`() = runTest {
        val serverErrRepo = CoinGeckoMarketRepository(
            api = FakeCoinGeckoApi(simpleHandler = { Response.error(500, "err".toResponseBody(null)) })
        )
        assertEquals(
            MarketErrorKind.SERVER_ERROR,
            (serverErrRepo.fetchLivePrices() as MarketFetchResult.Failure).kind
        )

        val offlineRepo = CoinGeckoMarketRepository(
            api = FakeCoinGeckoApi(simpleHandler = { throw IOException("Network unreachable") })
        )
        assertEquals(
            MarketErrorKind.OFFLINE,
            (offlineRepo.fetchLivePrices() as MarketFetchResult.Failure).kind
        )

        val allChartRepo = CoinGeckoMarketRepository(
            api = FakeCoinGeckoApi(
                simpleHandler = { Response.success("{}".toResponseBody(null)) },
                externalHandler = { url ->
                    assertTrue(url.contains("binance.com"))
                    Response.success(
                        """[[1600000000000,"10000","12000","9500","11500.0"],[1700000000000,"30000","36000","29000","35000.0"]]"""
                            .toResponseBody("application/json".toMediaType())
                    )
                }
            )
        )
        val allRes = allChartRepo.fetchHistoricalChart("bitcoin", FiatCurrency.USD, ChartTimeframe.ALL)
        assertTrue(allRes is MarketFetchResult.Success)
        assertEquals(2, (allRes as MarketFetchResult.Success).data.points.size)
    }

    @Test
    fun `exchange rate repository parses caches and reports failures honestly`() = runTest {
        val fxJson = """{"result":"success","rates":{"INR":84.5,"EUR":0.92,"GBP":0.79,"JPY":154.0,"AED":3.67,"CAD":1.36,"AUD":1.52,"CHF":0.88,"SGD":1.34}}"""
        val parsed = ExchangeRateParser.parseLatestUsdRates(fxJson)
        assertEquals(10, parsed.size)
        assertEquals(1.0, parsed.getValue("USD"), 0.0)
        assertEquals(84.5, parsed.getValue("INR"), 0.001)

        var now = 1_000L
        val api = FakeExchangeRateApi { Response.success(fxJson.toResponseBody("application/json".toMediaType())) }
        val repo = LiveExchangeRateRepository(api = api, clockMs = { now })

        val r1 = repo.fetchRates()
        assertTrue(r1 is MarketFetchResult.Success)
        assertEquals(1, api.callCount)
        now += 10_000L
        repo.fetchRates()
        assertEquals(1, api.callCount) // cached

        val failRepo = LiveExchangeRateRepository(
            api = FakeExchangeRateApi { throw IOException("No FX") }
        )
        assertTrue(failRepo.fetchRates() is MarketFetchResult.Failure)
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
