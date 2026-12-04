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
        @Path("top") top: Int = 60
    ): ResponseBody

    @GET("api/ClosingPrice/GetMarketMap")
    suspend fun getMarketMap(
        @retrofit2.http.Query("market") market: Int = 0,
        @retrofit2.http.Query("size") size: Int = 1360,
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

        fun create(): TsetmcApiService {
            val client = OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(12, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                        .header(
                            "User-Agent",
                            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36"
                        )
                        .header("Accept", "application/json, text/plain, */*")
                        .header("Accept-Language", "fa-IR,fa;q=0.9,en;q=0.8")
                        .header("Referer", "https://tsetmc.com/")
                        .header("Origin", "https://tsetmc.com")
                        .header("Cache-Control", "no-cache")
                        .build()
                    chain.proceed(request)
                }
                .build()

            return Retrofit.Builder()
                .baseUrl(CDN_BASE_URL)
                .client(client)
                .build()
                .create(TsetmcApiService::class.java)
        }
    }
}
