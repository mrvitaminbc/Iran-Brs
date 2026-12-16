package com.example.data.remote

import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

interface TsetmcApiService {

    /**
     * Unencoded @Url endpoints on cdn.tsetmc.com ensure bracketed query params
     * (e.g. paperTypes[0]=1) and showTraded/industrialGroup are passed verbatim.
     */
    @GET
    suspend fun getMarketWatchUrl(@Url url: String): ResponseBody

    @GET("api/ClosingPrice/GetTradeTop/{kind}/{flow}/{top}")
    suspend fun getTradeTop(
        @Path("kind") kind: String,
        @Path("flow") flow: Int,
        @Path("top") top: Int = 2000
    ): ResponseBody

    @GET("api/ClosingPrice/GetMarketMap")
    suspend fun getMarketMap(
        @retrofit2.http.Query("market") market: Int = 0,
        @retrofit2.http.Query("size") size: Int = 3000,
        @retrofit2.http.Query("sector") sector: Int = 0,
        @retrofit2.http.Query("typeSelected") typeSelected: Int = 1,
        @retrofit2.http.Query("hEven") hEven: Int = 0
    ): ResponseBody

    @GET("api/ClientType/GetClientTypeAll")
    suspend fun getClientTypeAll(): ResponseBody

    @GET("api/MarketData/GetMarketOverview/{flow}")
    suspend fun getMarketOverview(@Path("flow") flow: Int): ResponseBody

    @GET("api/Index/GetIndexB1LastAll/SelectedIndexes/1")
    suspend fun getSelectedIndexes(): ResponseBody

    @GET("api/ClosingPrice/GetClosingPriceInfo/{insCode}")
    suspend fun getClosingPriceInfo(@Path("insCode") insCode: String): ResponseBody

    @GET("api/ClosingPrice/GetClosingPriceDailyList/{insCode}/{top}")
    suspend fun getDailyHistory(
        @Path("insCode") insCode: String,
        @Path("top") top: Int = 120
    ): ResponseBody

    @GET("api/BestLimits/{insCode}")
    suspend fun getBestLimits(@Path("insCode") insCode: String): ResponseBody

    @GET("api/ClientType/GetClientType/{insCode}/1/0")
    suspend fun getSymbolClientType(@Path("insCode") insCode: String): ResponseBody

    @GET("api/Instrument/GetInstrumentInfo/{insCode}")
    suspend fun getInstrumentInfo(@Path("insCode") insCode: String): ResponseBody

    @GET("api/Instrument/GetInstrumentSearch/{query}")
    suspend fun searchInstruments(@Path("query") query: String): ResponseBody

    @GET("api/ClientType/GetClientTypeHistory/{insCode}")
    suspend fun getClientTypeHistory(@Path("insCode") insCode: String): ResponseBody

    @GET("api/Instrument/GetInstrumentShareChange/{insCode}")
    suspend fun getInstrumentShareChange(@Path("insCode") insCode: String): ResponseBody

    @GET("api/Msg/GetMsgByInsCode/{insCode}")
    suspend fun getSymbolMessages(@Path("insCode") insCode: String): ResponseBody

    @GET("api/Msg/GetMsgByFlow/{flow}/{top}")
    suspend fun getMarketMessagesByFlow(
        @Path("flow") flow: Int,
        @Path("top") top: Int = 50
    ): ResponseBody

    @GET("api/Fund/GetFunds/{type}")
    suspend fun getFunds(@Path("type") type: Int = 0): ResponseBody

    @GET("api/Fund/GetETFByInsCode/{insCode}")
    suspend fun getEtfByInsCode(@Path("insCode") insCode: String): ResponseBody

    @GET("api/Instrument/GetInstrumentOptionMarketWatch/{flow}")
    suspend fun getOptionMarketWatch(@Path("flow") flow: Int = 1): ResponseBody

    @GET
    suspend fun getCodalSearchUrl(@Url url: String): ResponseBody

    companion object {
        private const val CDN_BASE_URL = "https://cdn.tsetmc.com/"

        private fun isTransientHttpCode(code: Int): Boolean =
            code == 429 || code == 500 || code == 502 || code == 503 || code == 504

        fun describeThrowable(err: Throwable?): String {
            if (err == null) return "خطای نامشخص شبکه"
            if (err is retrofit2.HttpException) {
                return when (err.code()) {
                    403 -> "خطای دسترسی ۴۰۳ (ممکن است IP غیرایرانی یا فایروال TSETMC درخواست را مسدود کرده باشد)"
                    429 -> "خطای ۴۲۹ (محدودیت نرخ درخواست CDN بورس)"
                    502, 503, 504 -> "سرور بورس موقتاً در دسترس نیست (HTTP ${err.code()})"
                    else -> "خطای سرور HTTP ${err.code()}"
                }
            }
            val msg = err.localizedMessage.orEmpty()
            return when {
                err is kotlinx.coroutines.TimeoutCancellationException ->
                    "اتمام زمان انتظار (Timeout) در دریافت پاسخ از سرور بورس"
                err is java.net.SocketTimeoutException || msg.contains("timeout", ignoreCase = true) ->
                    "اتمام زمان انتظار (Timeout) در پاسخگویی سرور بورس"
                err is java.net.UnknownHostException ->
                    "خطای DNS / عدم دسترسی به اینترنت یا دامنه TSETMC"
                err is javax.net.ssl.SSLException ->
                    "خطای امنیتی SSL در ارتباط با سرور بورس"
                err is java.net.ConnectException ->
                    "عدم امکان برقراری اتصال با سرور بورس"
                msg.isNotBlank() -> msg
                else -> err::class.java.simpleName
            }
        }

        private fun isQuickRetryableIo(err: java.io.IOException): Boolean =
            err !is java.net.SocketTimeoutException &&
                err !is java.net.UnknownHostException &&
                err !is java.net.ConnectException &&
                err !is javax.net.ssl.SSLException

        private fun buildConfiguredBuilder(
            withCustomInterceptor: ((okhttp3.Interceptor.Chain) -> okhttp3.Response)? = null
        ): OkHttpClient.Builder {
            val builder = OkHttpClient.Builder()
                .protocols(listOf(okhttp3.Protocol.HTTP_1_1))
                .retryOnConnectionFailure(true)
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(7, TimeUnit.SECONDS)
                .writeTimeout(6, TimeUnit.SECONDS)
                .callTimeout(10, TimeUnit.SECONDS)

            if (withCustomInterceptor != null) {
                builder.addInterceptor(withCustomInterceptor)
            }

            builder.addInterceptor { chain ->
                val request = chain.request()
                val isIdempotentGet = request.method.equals("GET", ignoreCase = true)
                var attempt = 0
                var lastIo: java.io.IOException? = null
                while (attempt <= 1) {
                    try {
                        val response = chain.proceed(request)
                        if (isIdempotentGet && attempt == 0 && isTransientHttpCode(response.code)) {
                            response.close()
                            Thread.sleep(150L)
                            attempt++
                            continue
                        }
                        return@addInterceptor response
                    } catch (io: java.io.IOException) {
                        lastIo = io
                        if (!isIdempotentGet || attempt >= 1 || !isQuickRetryableIo(io)) throw io
                        Thread.sleep(150L)
                        attempt++
                    }
                }
                throw (lastIo ?: java.io.IOException("Network request failed"))
            }
            return builder
        }

        fun createBaseHttpClient(): OkHttpClient = buildConfiguredBuilder().build()

        fun create(
            configProvider: () -> com.example.model.CustomApiConfig = { com.example.model.CustomApiConfig() }
        ): TsetmcApiService {
            val client = buildConfiguredBuilder { chain ->
                val originalReq = chain.request()
                val cfg = configProvider()
                val reqHost = originalReq.url.host.lowercase()
                val isCdnTsetmcHost = reqHost == "cdn.tsetmc.com"
                val isAnyTsetmcHost = reqHost.endsWith("tsetmc.com")

                val reqBuilder = originalReq.newBuilder()
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36"
                    )
                    .header("Accept", "application/json, text/plain, */*")
                    .header("Accept-Language", "fa-IR,fa;q=0.9,en;q=0.8")
                    .header("Cache-Control", "no-cache")

                if (isAnyTsetmcHost) {
                    reqBuilder
                        .header("Referer", "https://tsetmc.com/")
                        .header("Origin", "https://tsetmc.com")
                }

                if (isCdnTsetmcHost &&
                    cfg.mode == com.example.model.CustomApiMode.TSETMC_PROXY_BASE &&
                    com.example.model.CustomApiUrlHelper.isValidHttpUrl(cfg.url)
                ) {
                    val rewritten = com.example.model.CustomApiUrlHelper.buildProxyTargetUrl(
                        originalUrl = originalReq.url.toString(),
                        proxyBaseUrl = cfg.url
                    )
                    if (rewritten != null) {
                        val withQuery = com.example.model.CustomApiUrlHelper.appendAuthQueryParam(rewritten, cfg)
                        reqBuilder.url(withQuery)
                        com.example.model.CustomApiUrlHelper.buildAuthHeader(cfg)?.let { (k, v) ->
                            reqBuilder.header(k, v)
                        }
                    }
                }
                chain.proceed(reqBuilder.build())
            }.build()

            return Retrofit.Builder()
                .baseUrl(CDN_BASE_URL)
                .client(client)
                .build()
                .create(TsetmcApiService::class.java)
        }
    }
}
