package com.example

import com.example.data.remote.TsetmcApiService
import com.example.data.repository.DataSourceMode
import com.example.data.repository.MarketRepository
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.net.UnknownHostException

class LiveConnectivityFallbackUnitTest {

    private class FakeFailingTsetmcApiService(
        private val onWatchUrl: (String) -> ResponseBody
    ) : TsetmcApiService {
        override suspend fun getMarketWatchUrl(url: String): ResponseBody = onWatchUrl(url)
        override suspend fun getTradeTop(kind: String, flow: Int, top: Int): ResponseBody =
            throw HttpException(Response.error<String>(403, "Forbidden".toResponseBody("text/plain".toMediaType())))
        override suspend fun getMarketMap(market: Int, size: Int, sector: Int, typeSelected: Int, hEven: Int): ResponseBody =
            throw HttpException(Response.error<String>(403, "Forbidden".toResponseBody("text/plain".toMediaType())))
        override suspend fun getClientTypeAll(): ResponseBody =
            """{"clientTypeAllDto":[]}""".toResponseBody("application/json".toMediaType())
        override suspend fun getMarketOverview(flow: Int): ResponseBody =
            "{}".toResponseBody("application/json".toMediaType())
        override suspend fun getSelectedIndexes(): ResponseBody =
            """{"indexB1":[]}""".toResponseBody("application/json".toMediaType())
        override suspend fun getClosingPriceInfo(insCode: String): ResponseBody =
            throw IllegalStateException("Should not hammer single symbol endpoints when bulk is hard-blocked")
        override suspend fun getDailyHistory(insCode: String, top: Int): ResponseBody =
            throw IllegalStateException("Should not hammer daily history when bulk is hard-blocked")
        override suspend fun getBestLimits(insCode: String): ResponseBody =
            "{}".toResponseBody("application/json".toMediaType())
        override suspend fun getSymbolClientType(insCode: String): ResponseBody =
            "{}".toResponseBody("application/json".toMediaType())
        override suspend fun getInstrumentInfo(insCode: String): ResponseBody =
            "{}".toResponseBody("application/json".toMediaType())
        override suspend fun searchInstruments(query: String): ResponseBody =
            "{}".toResponseBody("application/json".toMediaType())
        override suspend fun getClientTypeHistory(insCode: String): ResponseBody =
            "{}".toResponseBody("application/json".toMediaType())
        override suspend fun getInstrumentShareChange(insCode: String): ResponseBody =
            "{}".toResponseBody("application/json".toMediaType())
        override suspend fun getSymbolMessages(insCode: String): ResponseBody =
            "{}".toResponseBody("application/json".toMediaType())
        override suspend fun getMarketMessagesByFlow(flow: Int, top: Int): ResponseBody =
            "{}".toResponseBody("application/json".toMediaType())
        override suspend fun getFunds(type: Int): ResponseBody =
            "{}".toResponseBody("application/json".toMediaType())
        override suspend fun getEtfByInsCode(insCode: String): ResponseBody =
            "{}".toResponseBody("application/json".toMediaType())
        override suspend fun getOptionMarketWatch(flow: Int): ResponseBody =
            "{}".toResponseBody("application/json".toMediaType())
        override suspend fun getCodalSearchUrl(url: String): ResponseBody =
            "{}".toResponseBody("application/json".toMediaType())
    }

    @Test
    fun `fetchCoreMarketFeed fails fast on HTTP 403 geo-block without hanging`() = runBlocking {
        val fakeApi = FakeFailingTsetmcApiService {
            throw HttpException(Response.error<String>(403, "Forbidden".toResponseBody("text/plain".toMediaType())))
        }
        val repo = MarketRepository(customApi = fakeApi, cacheDao = null)
        val startMs = System.currentTimeMillis()
        var thrown: Throwable? = null
        try {
            repo.fetchCoreMarketFeed(useSandbox = false)
        } catch (e: Throwable) {
            thrown = e
        }
        val elapsedMs = System.currentTimeMillis() - startMs

        assertTrue("Expected fast-fail IllegalStateException, got $thrown", thrown is IllegalStateException)
        assertTrue("Expected Persian 403 explanation, got ${thrown?.message}", thrown?.message?.contains("۴۰۳") == true)
        assertTrue("Expected fast-fail under 3000ms, took ${elapsedMs}ms", elapsedMs < 3_000L)
    }

    @Test
    fun `fetchCoreMarketFeed fails fast on UnknownHostException DNS error without hanging`() = runBlocking {
        val fakeApi = FakeFailingTsetmcApiService {
            throw UnknownHostException("Unable to resolve host cdn.tsetmc.com")
        }
        val repo = MarketRepository(customApi = fakeApi, cacheDao = null)
        val startMs = System.currentTimeMillis()
        var thrown: Throwable? = null
        try {
            repo.fetchCoreMarketFeed(useSandbox = false)
        } catch (e: Throwable) {
            thrown = e
        }
        val elapsedMs = System.currentTimeMillis() - startMs

        assertTrue("Expected IllegalStateException, got $thrown", thrown is IllegalStateException)
        assertTrue("Expected DNS error hint, got ${thrown?.message}", thrown?.message?.contains("DNS") == true)
        assertTrue("Expected fast-fail under 3000ms, took ${elapsedMs}ms", elapsedMs < 3_000L)
    }

    @Test
    fun `fetchCoreMarketFeed recovers immediately from old tsetmc mirror when cdn fails`() = runBlocking {
        val mirrorRow = listOf(
            "46348559193224090", "IRO1FOLD0001", "فولاد", "فولاد مبارکه اصفهان",
            "120000", "5100", "5200", "5150", "1250", "4200000", "21630000000",
            "4950", "5250", "5000", "950", "5000000", "0", "300", "0", "5250", "4750", "50000000000", "1"
        ).joinToString(",")
        val fakeApi = FakeFailingTsetmcApiService { url ->
            if (url.contains("old.tsetmc.com")) {
                "14050920@0@$mirrorRow@".toResponseBody("text/plain".toMediaType())
            } else {
                throw HttpException(Response.error<String>(403, "Forbidden".toResponseBody("text/plain".toMediaType())))
            }
        }
        val repo = MarketRepository(customApi = fakeApi, cacheDao = null)
        val result = repo.fetchCoreMarketFeed(useSandbox = false)

        assertEquals(DataSourceMode.LIVE_TSETMC, result.bundle.sourceMode)
        assertTrue("Expected mirror symbol فولاد", result.bundle.stocks.any { it.symbol == "فولاد" })
    }
}
