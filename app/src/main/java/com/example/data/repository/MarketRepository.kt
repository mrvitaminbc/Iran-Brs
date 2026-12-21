package com.example.data.repository

import com.example.data.local.CachedCandleEntity
import com.example.data.local.CachedFlowHistoryEntity
import com.example.data.local.CachedIntradayFlowEntity
import com.example.data.local.CachedMarketOverviewEntity
import com.example.data.local.CachedMarketSnapshotEntity
import com.example.data.local.CachedSymbolInfoEntity
import com.example.data.local.MarketCacheDao
import com.example.data.remote.MarketNewsParser
import com.example.data.remote.OfflineSandboxMarketProvider
import com.example.data.remote.ProMarketFeedParser
import com.example.data.remote.RawMarketItem
import com.example.data.remote.RawNewsRecord
import com.example.data.remote.TsetmcApiService
import com.example.data.remote.TsetmcJsonParser
import com.example.domain.IpoRadarEngine
import com.example.domain.MarketClock
import com.example.domain.OptionsAndEtfAnalyzer
import com.example.domain.SignalAndRadarEngine
import com.example.model.BlockTradeItem
import com.example.model.ClientTypeFlow
import com.example.model.CodalNotice
import com.example.model.DailyCandle
import com.example.model.EtfNavInfo
import com.example.model.IntradayFlowPoint
import com.example.model.IntradayTapeSample
import com.example.model.IpoOfferingItem
import com.example.model.MacroTicker
import com.example.model.MarketBoard
import com.example.model.MarketNewsItem
import com.example.model.MarketOverview
import com.example.model.MarketRegimeAssessment
import com.example.model.MarketSentimentSummary
import com.example.model.MultiDayFlowSummary
import com.example.model.NewsSourceKind
import com.example.model.OptionContractItem
import com.example.model.OptionKind
import com.example.model.OptionsMarketSummary
import com.example.model.OrderBookLevel
import com.example.model.PreNewsAnomaly
import com.example.model.SectorRotationStat
import com.example.model.SignalAssessment
import com.example.model.SignalType
import com.example.model.StockFullAnalysis
import com.example.model.StockSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.example.model.CustomApiConfig
import com.example.model.CustomApiMode
import com.example.model.CustomApiTestState
import com.example.model.CustomApiUrlHelper
import okhttp3.Request
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.SSLException

enum class DataSourceMode {
    LIVE_TSETMC,
    CUSTOM_API,
    OFFLINE_SANDBOX
}

data class MarketFeedBundle(
    val overview: MarketOverview,
    val stocks: List<StockSnapshot>,
    val sectors: List<SectorRotationStat> = emptyList(),
    val news: List<MarketNewsItem> = emptyList(),
    val preNewsAnomalies: List<PreNewsAnomaly> = emptyList(),
    val ipoOfferings: List<IpoOfferingItem> = emptyList(),
    val macroTickers: List<MacroTicker> = emptyList(),
    val optionsSummary: OptionsMarketSummary = OptionsAndEtfAnalyzer.summarizeOptions(emptyList()),
    val blockTrades: List<BlockTradeItem> = emptyList(),
    val sourceMode: DataSourceMode,
    val isDeltaUpdate: Boolean = false,
    val marketRegime: MarketRegimeAssessment? = null,
    val marketSentiment: MarketSentimentSummary? = null
)

data class CoreMarketLoadResult(
    val bundle: MarketFeedBundle,
    val effectiveRawItems: List<RawMarketItem> = emptyList(),
    val flows: Map<String, ClientTypeFlow> = emptyMap(),
    val cachedMap: Map<String, CachedSymbolInfoEntity> = emptyMap(),
    val todayDateInt: Int = 0,
    val nowMillis: Long = 0L,
    val isZeroResetPreserved: Boolean = false,
    val flowsHaveMarketWideData: Boolean = false
)

data class DeepDiscoveryData(
    val candlesByInsCode: Map<String, List<DailyCandle>>,
    val benchmarkCandles: List<DailyCandle>,
    val multiDayFlowByInsCode: Map<String, MultiDayFlowSummary>,
    val orderBooksByInsCode: Map<String, List<OrderBookLevel>> = emptyMap()
)

private data class FlagshipMeta(
    val insCode: String,
    val symbol: String,
    val name: String,
    val sector: String,
    val board: MarketBoard
)

class MarketRepository(
    customApi: TsetmcApiService? = null,
    private val cacheDao: MarketCacheDao? = null
) {
    @Volatile
    private var activeCustomApiConfig: CustomApiConfig = CustomApiConfig()

    private val api: TsetmcApiService = customApi ?: TsetmcApiService.create { activeCustomApiConfig }
    private val directHttpClient by lazy { TsetmcApiService.createBaseHttpClient() }
    private val tsetmcCdnSemaphore = Semaphore(8)

    private val cachedSparklines = HashMap<String, MutableList<Double>>()
    private val liveMarketCache = ConcurrentHashMap<String, RawMarketItem>()
    private val previousOrderBooks = ConcurrentHashMap<String, List<OrderBookLevel>>()
    private val recentTapeHistory = ConcurrentHashMap<String, List<IntradayTapeSample>>()
    private var lastWatchRefId: Long = 0L
    private var lastWatchHEven: Int = 0
    private var refreshCounter: Int = 0
    @Volatile
    private var cachedRawNews: List<RawNewsRecord> = emptyList()
    @Volatile
    private var lastNewsFetchMillis: Long = 0L
    @Volatile
    private var cachedEtfNavs: Map<String, EtfNavInfo> = emptyMap()
    @Volatile
    private var cachedMacroTickers: List<MacroTicker> = emptyList()
    @Volatile
    private var cachedOptions: List<OptionContractItem> = emptyList()
    @Volatile
    private var lastAuxFetchMillis: Long = 0L
    @Volatile
    private var latestMarketRegime: MarketRegimeAssessment? = null

    companion object {
        fun isActiveRawItem(item: RawMarketItem): Boolean =
            item.volume > 0L || item.tradeCount > 0 || item.valueRial > 0L

        fun hasEffectivePriceChange(item: RawMarketItem): Boolean =
            item.yesterdayPrice > 0L &&
                ((item.lastPrice > 0L && item.lastPrice != item.yesterdayPrice) ||
                    (item.closingPrice > 0L && item.closingPrice != item.yesterdayPrice))

        fun hasClientFlowActivity(flow: ClientTypeFlow?): Boolean =
            flow != null && (
                flow.buyIndividualVolume > 0L ||
                    flow.sellIndividualVolume > 0L ||
                    flow.buyLegalVolume > 0L ||
                    flow.sellLegalVolume > 0L ||
                    flow.buyIndividualValue > 0L ||
                    flow.sellIndividualValue > 0L
                )

        fun hasEffectivePriceChangesPayload(items: List<RawMarketItem>): Boolean {
            if (items.size < 40) return false
            val changedCount = items.count { hasEffectivePriceChange(it) }
            val minChanged = maxOf(25, items.size / 12).coerceAtMost(120)
            return changedCount >= minChanged
        }

        fun isZeroResetMarketPayload(items: List<RawMarketItem>): Boolean {
            if (items.isEmpty()) return true
            val activeCount = items.count { isActiveRawItem(it) }
            val minRequired = if (items.size <= 30) {
                minOf(8, items.size)
            } else {
                maxOf(15, items.size / 10).coerceAtMost(80)
            }
            return activeCount < minRequired
        }

        fun isZeroResetStocks(stocks: List<StockSnapshot>): Boolean {
            if (stocks.isEmpty()) return true
            val activeCount = stocks.count { it.volume > 0L || it.tradeCount > 0 || it.valueRial > 0L }
            val minRequired = if (stocks.size <= 30) {
                minOf(8, stocks.size)
            } else {
                maxOf(15, stocks.size / 10).coerceAtMost(80)
            }
            return activeCount < minRequired
        }

        fun isFullMarketCacheReady(
            stocks: List<StockSnapshot>,
            advancersCount: Int,
            declinersCount: Int
        ): Boolean {
            if (stocks.size < 60) return false
            if (advancersCount + declinersCount < 25) return false
            return !isZeroResetStocks(stocks) && stocks.any { it.clientFlow.netIndividualMoneyRial != 0L }
        }

        /**
         * Never discard full-market breadth rows when Stage-8 rescues 20 flagship stocks,
         * while still keeping valid-price rows intact.
         */
        fun resolveEffectiveRawItems(
            rawItems: List<RawMarketItem>,
            flows: Map<String, ClientTypeFlow>
        ): List<RawMarketItem> {
            val validPriced = rawItems.filter { it.lastPrice > 0L || it.closingPrice > 0L || it.yesterdayPrice > 0L }
            if (validPriced.isEmpty()) return emptyList()
            // Preserve all symbols whenever we have a real market roster (>= 40 valid items) or flow activity
            val meaningfulCount = validPriced.count {
                isActiveRawItem(it) || hasEffectivePriceChange(it) || hasClientFlowActivity(flows[it.insCode])
            }
            return if (validPriced.size >= 40 || meaningfulCount >= 40) {
                validPriced
            } else {
                validPriced
            }
        }

        fun shouldPersistMarketSnapshot(
            finalStocks: List<StockSnapshot>,
            advancers: Int,
            decliners: Int,
            existingCachedSnapshotCount: Int
        ): Boolean {
            if (finalStocks.isEmpty() || (advancers + decliners) < 5) return false
            val activeCount = finalStocks.count { it.volume > 0L || it.tradeCount > 0 || it.valueRial > 0L }
            if (existingCachedSnapshotCount >= 60) {
                // Never overwrite a full-market cache with a partial rescue
                return finalStocks.size >= 60 && activeCount >= 40 && (advancers + decliners) >= 25
            }
            if (existingCachedSnapshotCount > 0 && (advancers + decliners) < 25) {
                return false
            }
            // Existing cache is empty or shrunk: allow saving full market or broad (>= 25 changed) multi-stock recovery
            val changedCount = finalStocks.count {
                val pct = if (it.lastChangePct != 0.0) it.lastChangePct else it.closingChangePct
                pct != 0.0
            }
            return (!isZeroResetStocks(finalStocks) && (advancers + decliners >= 25 || existingCachedSnapshotCount == 0)) ||
                (finalStocks.size >= 80 && changedCount >= 25)
        }

        fun enrichClientFlowValues(flow: ClientTypeFlow, raw: RawMarketItem): ClientTypeFlow =
            enrichClientFlowValues(
                flow = flow,
                volume = raw.volume,
                valueRial = raw.valueRial,
                closingPrice = raw.closingPrice,
                lastPrice = raw.lastPrice,
                yesterdayPrice = raw.yesterdayPrice
            )

        fun enrichClientFlowValues(
            flow: ClientTypeFlow,
            volume: Long,
            valueRial: Long,
            closingPrice: Long,
            lastPrice: Long,
            yesterdayPrice: Long
        ): ClientTypeFlow {
            val hasVolumes = flow.buyIndividualVolume > 0L ||
                flow.sellIndividualVolume > 0L ||
                flow.buyLegalVolume > 0L ||
                flow.sellLegalVolume > 0L
            if (!hasVolumes) return flow

            val avgPrice = when {
                volume > 0L && valueRial > 0L -> valueRial.toDouble() / volume.toDouble()
                closingPrice > 0L -> closingPrice.toDouble()
                lastPrice > 0L -> lastPrice.toDouble()
                yesterdayPrice > 0L -> yesterdayPrice.toDouble()
                else -> 0.0
            }
            if (avgPrice <= 0.0) return flow

            return flow.copy(
                buyIndividualValue = if (flow.buyIndividualValue > 0L) flow.buyIndividualValue else (flow.buyIndividualVolume * avgPrice).toLong(),
                buyLegalValue = if (flow.buyLegalValue > 0L) flow.buyLegalValue else (flow.buyLegalVolume * avgPrice).toLong(),
                sellIndividualValue = if (flow.sellIndividualValue > 0L) flow.sellIndividualValue else (flow.sellIndividualVolume * avgPrice).toLong(),
                sellLegalValue = if (flow.sellLegalValue > 0L) flow.sellLegalValue else (flow.sellLegalVolume * avgPrice).toLong()
            )
        }
    }

    fun updateCustomApiConfig(config: CustomApiConfig) {
        if (config != activeCustomApiConfig) {
            activeCustomApiConfig = config
            liveMarketCache.clear()
            lastWatchRefId = 0L
            lastWatchHEven = 0
            refreshCounter = 0
        }
    }

    suspend fun testCustomApiConnection(config: CustomApiConfig): CustomApiTestState = withContext(Dispatchers.IO) {
        val targetUrl = when (config.mode) {
            CustomApiMode.OFFICIAL_TSETMC -> {
                "https://cdn.tsetmc.com/api/ClosingPrice/GetMarketWatch?market=0&industrialGroup=&paperTypes%5B0%5D=1&showTraded=false&withBestLimits=false&hEven=0&RefID=0"
            }
            CustomApiMode.TSETMC_PROXY_BASE -> {
                if (!CustomApiUrlHelper.isValidHttpUrl(config.url)) {
                    return@withContext CustomApiTestState.Failure(
                        message = "آدرس پروکسی/آینه معتبر نیست. آدرس باید با http:// یا https:// شروع شود."
                    )
                }
                val rewritten = CustomApiUrlHelper.buildProxyTargetUrl(
                    "https://cdn.tsetmc.com/api/ClosingPrice/GetMarketWatch?market=0&industrialGroup=&paperTypes%5B0%5D=1&showTraded=false&withBestLimits=false&hEven=0&RefID=0",
                    config.url
                ) ?: return@withContext CustomApiTestState.Failure(message = "ساختار آدرس پروکسی نامعتبر است.")
                CustomApiUrlHelper.appendAuthQueryParam(rewritten, config)
            }
            CustomApiMode.DIRECT_JSON_FEED -> {
                if (!CustomApiUrlHelper.isValidHttpUrl(config.url)) {
                    return@withContext CustomApiTestState.Failure(
                        message = "آدرس API معتبر نیست. لینک کامل HTTP/HTTPS را وارد کنید."
                    )
                }
                CustomApiUrlHelper.appendAuthQueryParam(config.url.trim(), config)
            }
        }

        val startNs = System.nanoTime()
        val primaryOutcome = runCatching {
            val reqBuilder = Request.Builder()
                .url(targetUrl)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36"
                )
                .header("Accept", "application/json, text/plain, */*")
                .header("Accept-Language", "fa-IR,fa;q=0.9,en;q=0.8")
                .header("Cache-Control", "no-cache")
            if (config.mode != CustomApiMode.OFFICIAL_TSETMC) {
                CustomApiUrlHelper.buildAuthHeader(config)?.let { (k, v) ->
                    reqBuilder.header(k, v)
                }
            } else {
                reqBuilder
                    .header("Referer", "https://tsetmc.com/")
                    .header("Origin", "https://tsetmc.com")
            }

            directHttpClient.newCall(reqBuilder.build()).execute().use { response ->
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val hint = when (response.code) {
                        403 -> "دسترسی مسدود شد (HTTP 403). در صورت اتصال از خارج ایران از پروکسی/API شخصی استفاده کنید."
                        429 -> "محدودیت نرخ درخواست (HTTP 429). چند ثانیه بعد مجدداً تست کنید."
                        else -> "سرور کد خطای HTTP ${response.code} را برگرداند."
                    }
                    return@use CustomApiTestState.Failure(
                        statusCode = response.code,
                        latencyMs = elapsedMs,
                        message = hint
                    )
                }
                val parsed = runCatching { TsetmcJsonParser.parseFlexibleCustomMarketJson(body) }.getOrNull()
                val items = parsed?.items.orEmpty()
                if (items.isEmpty()) {
                    return@use CustomApiTestState.Failure(
                        statusCode = response.code,
                        latencyMs = elapsedMs,
                        message = "اتصال برقرار شد اما هیچ نماد معتبری در خروجی JSON شناسایی نشد. کلیدهایی مانند symbol/lVal18AFC و lastPrice/pDrCotVal را بررسی کنید."
                    )
                }
                val sampleSymbols = items.take(5).map { it.symbol }
                CustomApiTestState.Success(
                    statusCode = response.code,
                    latencyMs = elapsedMs,
                    parsedSymbolsCount = items.size,
                    sampleSymbols = sampleSymbols,
                    message = "اتصال موفق! ${items.size} نماد در ${elapsedMs} میلی‌ثانیه دریافت و پارس شد."
                )
            }
        }.getOrElse { err ->
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            CustomApiTestState.Failure(
                statusCode = null,
                latencyMs = elapsedMs,
                message = "خطا در برقراری ارتباط: ${TsetmcApiService.describeThrowable(err)}"
            )
        }

        if (primaryOutcome is CustomApiTestState.Failure && config.mode == CustomApiMode.OFFICIAL_TSETMC) {
            val fallbackStart = System.nanoTime()
            val mirrorOutcome = runCatching {
                val mirrorReq = Request.Builder()
                    .url("https://old.tsetmc.com/tsev2/data/MarketWatchInit.aspx?h=0&r=0")
                    .header("Referer", "https://old.tsetmc.com/")
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/133.0.0.0 Safari/537.36")
                    .build()
                directHttpClient.newCall(mirrorReq).execute().use { resp ->
                    val elapsedMs = ((System.nanoTime() - fallbackStart) / 1_000_000L).coerceAtLeast(1L)
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.string().orEmpty()
                    val items = TsetmcJsonParser.parseMarketWatchInitText(body)
                    if (items.isEmpty()) return@use null
                    CustomApiTestState.Success(
                        statusCode = resp.code,
                        latencyMs = elapsedMs,
                        parsedSymbolsCount = items.size,
                        sampleSymbols = items.take(5).map { it.symbol },
                        message = "اتصال موفق از سرور پشتیبان (old.tsetmc.com)! ${items.size} نماد در ${elapsedMs} میلی‌ثانیه دریافت شد."
                    )
                }
            }.getOrNull()
            if (mirrorOutcome != null) return@withContext mirrorOutcome
        }
        primaryOutcome
    }

    private val flagshipRoster = listOf(
        FlagshipMeta("46348559193224090", "فولاد", "فولاد مبارکه اصفهان", "فلزات اساسی", MarketBoard.BOURSE),
        FlagshipMeta("35425587644337450", "فملی", "ملی صنایع مس ایران", "فلزات اساسی", MarketBoard.BOURSE),
        FlagshipMeta("65883838195688438", "خودرو", "ایران خودرو", "خودرو و ساخت قطعات", MarketBoard.BOURSE),
        FlagshipMeta("48990026850202503", "خساپا", "سایپا", "خودرو و ساخت قطعات", MarketBoard.BOURSE),
        FlagshipMeta("2400322364771558", "شستا", "سرمایه‌گذاری تامین اجتماعی", "چندرشته‌ای صنعتی", MarketBoard.BOURSE),
        FlagshipMeta("778253364357513", "وبملت", "بانک ملت", "بانک‌ها و موسسات اعتباری", MarketBoard.BOURSE),
        FlagshipMeta("61229625003999070", "وتجارت", "بانک تجارت", "بانک‌ها و موسسات اعتباری", MarketBoard.BOURSE),
        FlagshipMeta("54840032425596617", "وبصادر", "بانک صادرات ایران", "بانک‌ها و موسسات اعتباری", MarketBoard.BOURSE),
        FlagshipMeta("7745894403636165", "شپنا", "پالایش نفت اصفهان", "فرآورده‌های نفتی", MarketBoard.BOURSE),
        FlagshipMeta("22560050433388046", "شبندر", "پالایش نفت بندرعباس", "فرآورده‌های نفتی", MarketBoard.BOURSE),
        FlagshipMeta("39263869007450895", "شتران", "پالایش نفت تهران", "فرآورده‌های نفتی", MarketBoard.BOURSE),
        FlagshipMeta("9211775239375291", "فارس", "صنایع پتروشیمی خلیج فارس", "محصولات شیمیایی", MarketBoard.BOURSE),
        FlagshipMeta("22811176775480091", "شپدیس", "پتروشیمی پردیس", "محصولات شیمیایی", MarketBoard.BOURSE),
        FlagshipMeta("38690497082972748", "زاگرس", "پتروشیمی زاگرس", "محصولات شیمیایی", MarketBoard.FARABOURSE),
        FlagshipMeta("17914401175772326", "کگل", "معدنی و صنعتی گل‌گهر", "استخراج کانه‌های فلزی", MarketBoard.BOURSE),
        FlagshipMeta("35366681030756042", "کچاد", "معدنی و صنعتی چادرملو", "استخراج کانه‌های فلزی", MarketBoard.BOURSE),
        FlagshipMeta("55254206302462116", "ارفع", "آهن و فولاد ارفع", "فلزات اساسی", MarketBoard.FARABOURSE),
        FlagshipMeta("51617145873056483", "اهرم", "صندوق سهامی اهرم کاریزما", "صندوق‌های سرمایه‌گذاری", MarketBoard.ETF),
        FlagshipMeta("28864540805361867", "برکت", "گروه دارویی برکت", "مواد و محصولات دارویی", MarketBoard.BOURSE),
        FlagshipMeta("30187250923415730", "وغدیر", "سرمایه‌گذاری غدیر", "چندرشته‌ای صنعتی", MarketBoard.BOURSE)
    )

    suspend fun loadCachedMarketBundle(): MarketFeedBundle? = withContext(Dispatchers.IO) {
        val dao = cacheDao ?: return@withContext null
        val cachedStocks = dao.getCachedMarketSnapshots()
        val cachedOverview = dao.getCachedMarketOverview() ?: return@withContext null
        if (cachedStocks.isEmpty()) return@withContext null

        val sessionStatus = MarketClock.currentStatus()
        val savedStamp = listOf(cachedOverview.lastDateLabel, cachedOverview.lastUpdateTime)
            .filter { it.isNotBlank() && it != "--:--" }
            .joinToString(" • ")

        val snapshots = cachedStocks.map { e ->
            val board = runCatching { MarketBoard.valueOf(e.boardName) }.getOrDefault(MarketBoard.BOURSE)
            val sigType = runCatching { SignalType.valueOf(e.signalTypeName) }.getOrDefault(SignalType.NEUTRAL)
            val flow = ClientTypeFlow(
                buyIndividualValue = if (e.netIndividualMoneyRial >= 0L) e.netIndividualMoneyRial else 0L,
                sellIndividualValue = if (e.netIndividualMoneyRial < 0L) -e.netIndividualMoneyRial else 0L,
                cachedBuyerPowerRatio = e.buyerPowerRatio.takeIf { it > 0.0 },
                cachedBuyerPerCapitaRial = e.buyerPerCapitaRial.takeIf { it >= 0.0 },
                cachedSellerPerCapitaRial = e.sellerPerCapitaRial.takeIf { it >= 0.0 }
            )
            val reasonText = if (!sessionStatus.phase.shouldAutoPoll) {
                if (savedStamp.isNotBlank()) "آخرین داده ثبت‌شده معاملات ($savedStamp)" else "آخرین داده ثبت‌شده روز معاملاتی"
            } else {
                "نمایش فوری از حافظه محلی • در حال بروزرسانی لحظه‌ای..."
            }
            StockSnapshot(
                insCode = e.insCode,
                isin = e.isin,
                symbol = e.symbol,
                name = e.name,
                sectorName = e.sectorName,
                board = board,
                openPrice = e.openPrice,
                lastPrice = e.lastPrice,
                closingPrice = e.closingPrice,
                yesterdayPrice = e.yesterdayPrice,
                minPrice = e.minPrice,
                maxPrice = e.maxPrice,
                tradeCount = e.tradeCount,
                volume = e.volume,
                valueRial = e.valueRial,
                baseVolume = e.baseVolume,
                eps = e.eps,
                pe = e.pe,
                sectorPe = e.sectorPe,
                totalShares = e.totalShares,
                lastUpdateTime = cachedOverview.lastUpdateTime,
                lastUpdateDate = cachedOverview.lastDateLabel,
                minAllowedPrice = e.minAllowedPrice,
                maxAllowedPrice = e.maxAllowedPrice,
                orderBook = emptyList(),
                clientFlow = flow,
                sparkline = listOf(e.yesterdayPrice.toDouble(), e.closingPrice.toDouble(), e.lastPrice.toDouble()),
                signal = SignalAssessment(
                    score = e.signalScore,
                    signalType = sigType,
                    entryPrice = e.lastPrice,
                    stopLoss = (e.lastPrice * 0.94).toLong(),
                    target1 = (e.lastPrice * 1.07).toLong(),
                    target2 = (e.lastPrice * 1.14).toLong(),
                    riskRewardRatio = 1.5,
                    reasons = listOf(reasonText),
                    convictionGrade = e.convictionGrade
                ),
                pumpScore = e.pumpScore,
                dumpScore = e.dumpScore,
                pumpTriggers = emptyList(),
                dumpTriggers = emptyList(),
                avgVolume30 = e.avgVolume30
            )
        }
        val (sectorEnriched, sectorStats) = SignalAndRadarEngine.applySectorRotationEnrichment(snapshots)
        val cleanStateTitle = cachedOverview.marketStateTitle
            .replace(" (حافظه فوری)", "")
            .replace(" • آخرین روز معاملاتی", "")
            .trim()
            .ifBlank { "بورس تهران" }
        val formattedStateTitle = if (!sessionStatus.phase.shouldAutoPoll) {
            "$cleanStateTitle • آخرین روز معاملاتی"
        } else {
            "$cleanStateTitle (حافظه فوری)"
        }
        val recomputeBreadth = (cachedOverview.advancersCount == 0 && cachedOverview.declinersCount == 0) ||
            (cachedOverview.advancersCount + cachedOverview.declinersCount < 25 && sectorEnriched.size >= 60)
        val recomputedAdv = if (recomputeBreadth) {
            sectorEnriched.count { (if (it.lastChangePct != 0.0) it.lastChangePct else it.closingChangePct) > 0.0 }
        } else {
            cachedOverview.advancersCount
        }
        val recomputedDec = if (recomputeBreadth) {
            sectorEnriched.count { (if (it.lastChangePct != 0.0) it.lastChangePct else it.closingChangePct) < 0.0 }
        } else {
            cachedOverview.declinersCount
        }
        val recomputedNetFlow = if (cachedOverview.netMarketIndividualFlowRial == 0L) {
            sectorEnriched.sumOf { it.clientFlow.netIndividualMoneyRial }
        } else {
            cachedOverview.netMarketIndividualFlowRial
        }
        val cachedOverviewObj = MarketOverview(
            totalIndex = cachedOverview.totalIndex,
            totalIndexChange = cachedOverview.totalIndexChange,
            totalIndexChangePct = cachedOverview.totalIndexChangePct,
            equalWeightedIndex = cachedOverview.equalWeightedIndex,
            equalWeightedChange = cachedOverview.equalWeightedChange,
            equalWeightedChangePct = cachedOverview.equalWeightedChangePct,
            totalTrades = cachedOverview.totalTrades,
            totalVolume = cachedOverview.totalVolume,
            totalValueRial = cachedOverview.totalValueRial,
            marketStateTitle = formattedStateTitle,
            lastUpdateTime = cachedOverview.lastUpdateTime,
            lastDateLabel = cachedOverview.lastDateLabel,
            advancersCount = recomputedAdv,
            declinersCount = recomputedDec,
            netMarketIndividualFlowRial = recomputedNetFlow
        )
        val regime = SignalAndRadarEngine.evaluateMarketRegime(cachedOverviewObj, sectorEnriched)
        latestMarketRegime = regime
        val sentiment = SignalAndRadarEngine.evaluateMarketSentiment(
            overview = cachedOverviewObj,
            snapshots = sectorEnriched,
            isFallbackSnapshot = !sessionStatus.phase.shouldAutoPoll
        )
        MarketFeedBundle(
            overview = cachedOverviewObj,
            stocks = sectorEnriched,
            sectors = sectorStats,
            sourceMode = if (activeCustomApiConfig.isCustomActive) DataSourceMode.CUSTOM_API else DataSourceMode.LIVE_TSETMC,
            isDeltaUpdate = false,
            marketRegime = regime,
            marketSentiment = sentiment
        )
    }

    suspend fun prefetchWatchlistCandles(insCodes: List<String>) = withContext(Dispatchers.IO) {
        val dao = cacheDao ?: return@withContext
        val targets = insCodes.distinct().take(10)
        if (targets.isEmpty()) return@withContext
        val now = System.currentTimeMillis()
        val semaphore = Semaphore(3)
        coroutineScope {
            targets.map { insCode ->
                async {
                    semaphore.withPermit {
                        val existingInfo = runCatching { dao.getSymbolInfo(insCode) }.getOrNull()
                        val cachedCandles = runCatching { dao.getCandlesForSymbol(insCode) }.getOrDefault(emptyList())
                        val isFresh = cachedCandles.size >= 30 && existingInfo != null &&
                            (now - existingInfo.updatedAtMillis) < 14_400_000L
                        if (!isFresh) {
                            val fetched = runCatching {
                                val json = api.getDailyHistory(insCode, 120).string()
                                TsetmcJsonParser.parseDailyHistory(json)
                            }.getOrDefault(emptyList())
                            if (fetched.size >= 10) {
                                runCatching {
                                    dao.upsertCandles(
                                        fetched.filter { it.dateInt > 0 }
                                            .map { CachedCandleEntity.fromDomain(insCode, it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }.awaitAll()
        }
    }

    suspend fun loadCandlesForStocks(
        stocks: List<StockSnapshot>,
        useSandbox: Boolean,
        maxTargets: Int = 15
    ): Map<String, List<DailyCandle>> = withContext(Dispatchers.IO) {
        val targets = stocks.take(maxTargets)
        if (useSandbox) {
            return@withContext targets.associate { stock ->
                stock.insCode to OfflineSandboxMarketProvider.buildHistoricalCandles(stock.insCode, stock.lastPrice)
            }
        }
        val dao = cacheDao
        val result = ConcurrentHashMap<String, List<DailyCandle>>()
        val missing = mutableListOf<StockSnapshot>()
        targets.forEach { stock ->
            val cached = runCatching { dao?.getCandlesForSymbol(stock.insCode)?.map { it.toDomain() }.orEmpty() }
                .getOrDefault(emptyList())
            if (cached.size >= 25) {
                result[stock.insCode] = cached
            } else {
                missing.add(stock)
            }
        }
        if (missing.isNotEmpty()) {
            coroutineScope {
                val semaphore = Semaphore(4)
                missing.map { stock ->
                    async {
                        semaphore.withPermit {
                            val fetched = runCatching {
                                val json = api.getDailyHistory(stock.insCode, 90).string()
                                TsetmcJsonParser.parseDailyHistory(json)
                            }.getOrDefault(emptyList())
                            if (fetched.size >= 25) {
                                result[stock.insCode] = fetched
                                runCatching {
                                    dao?.upsertCandles(
                                        fetched.filter { it.dateInt > 0 }
                                            .map { CachedCandleEntity.fromDomain(stock.insCode, it) }
                                    )
                                }
                            } else if (stock.lastPrice > 0L) {
                                val cachedAny = runCatching {
                                    dao?.getCandlesForSymbol(stock.insCode)?.map { it.toDomain() }.orEmpty()
                                }.getOrDefault(emptyList())
                                if (cachedAny.isNotEmpty()) result[stock.insCode] = cachedAny
                            }
                        }
                    }
                }.awaitAll()
            }
        }
        result
    }

    suspend fun loadDeepDiscoveryData(
        candidates: List<StockSnapshot>,
        allStocks: List<StockSnapshot>,
        useSandbox: Boolean,
        maxCandleTargets: Int = 27,
        maxFlowTargets: Int = 12,
        hydrateMissingOrderBooks: Boolean = false
    ): DeepDiscoveryData = withContext(Dispatchers.IO) {
        if (useSandbox) {
            val sandboxCandles = candidates.take(maxCandleTargets).associate { stock ->
                stock.insCode to OfflineSandboxMarketProvider.buildHistoricalCandles(stock.insCode, stock.lastPrice)
            }
            return@withContext DeepDiscoveryData(
                candlesByInsCode = sandboxCandles,
                benchmarkCandles = buildSandboxBenchmarkCandles(),
                multiDayFlowByInsCode = emptyMap()
            )
        }

        val benchmarkRefs = flagshipRoster.take(3).mapNotNull { meta ->
            allStocks.firstOrNull { it.insCode == meta.insCode }
        }
        val combinedTargets = (candidates + benchmarkRefs).distinctBy { it.insCode }
        val candlesMap = loadCandlesForStocks(
            stocks = combinedTargets,
            useSandbox = false,
            maxTargets = maxCandleTargets
        )

        val daoBenchmark = buildLiveBenchmarkCandles("")
        val benchmarkCandles = if (daoBenchmark.size >= 20) {
            daoBenchmark
        } else {
            val proxySeries = benchmarkRefs.mapNotNull { ref ->
                candlesMap[ref.insCode]?.takeIf { it.size >= 20 }
            }.ifEmpty {
                candlesMap.values.filter { it.size >= 20 }.take(3)
            }
            averageCandlesByDate(proxySeries)
        }

        val minDateInt = MarketClock.currentTehranDateInt() - 10
        val recentFlows = runCatching {
            cacheDao?.getRecentFlowHistory(minDateInt)?.groupBy { it.insCode }.orEmpty()
        }.getOrDefault(emptyMap())
        val multiDayFlowMap = recentFlows.mapNotNull { (insCode, entries) ->
            buildMultiDaySummaryFromHistory(entries)?.let { insCode to it }
        }.toMap().toMutableMap()

        val missingFlowTargets = candidates
            .filter { it.insCode !in multiDayFlowMap }
            .take(maxFlowTargets)
        if (missingFlowTargets.isNotEmpty()) {
            coroutineScope {
                val flowSemaphore = Semaphore(5)
                missingFlowTargets.map { target ->
                    async {
                        flowSemaphore.withPermit {
                            val summary = runCatching {
                                val json = api.getClientTypeHistory(target.insCode).string()
                                TsetmcJsonParser.parseClientTypeHistory(json)
                            }.getOrNull()
                            if (summary != null) {
                                target.insCode to summary
                            } else null
                        }
                    }
                }.awaitAll().filterNotNull().forEach { (code, summary) ->
                    multiDayFlowMap[code] = summary
                }
            }
        }

        val orderBooksMap = ConcurrentHashMap<String, List<OrderBookLevel>>()
        if (hydrateMissingOrderBooks) {
            val missingBookTargets = candidates
                .filter { it.orderBook.isEmpty() }
                .take(48)
            if (missingBookTargets.isNotEmpty()) {
                withTimeoutOrNull(5_500L) {
                    coroutineScope {
                        val bookSemaphore = Semaphore(6)
                        missingBookTargets.map { target ->
                            async {
                                bookSemaphore.withPermit {
                                    val limits = runCatching {
                                        TsetmcJsonParser.parseBestLimits(api.getBestLimits(target.insCode).string())
                                    }.getOrDefault(emptyList())
                                    if (limits.isNotEmpty()) {
                                        orderBooksMap[target.insCode] = limits
                                    }
                                }
                            }
                        }.awaitAll()
                    }
                }
            }
        }

        DeepDiscoveryData(
            candlesByInsCode = candlesMap,
            benchmarkCandles = benchmarkCandles,
            multiDayFlowByInsCode = multiDayFlowMap,
            orderBooksByInsCode = orderBooksMap
        )
    }

    private fun buildMultiDaySummaryFromHistory(entries: List<CachedFlowHistoryEntity>): MultiDayFlowSummary? {
        if (entries.size < 2) return null
        val sorted = entries.sortedByDescending { it.dateInt }.take(5)
        val last3 = sorted.take(3)
        var streak = 0
        for (item in sorted) {
            if (item.netIndividualMoneyRial > 0L) streak++ else break
        }
        val net3 = last3.sumOf { it.netIndividualMoneyRial }
        val net5 = sorted.sumOf { it.netIndividualMoneyRial }
        val avgBp3 = last3.map { it.buyerPowerRatio }.average()
        val avgBp5 = sorted.map { it.buyerPowerRatio }.average()
        val label = when {
            streak >= 3 -> "ورود پیاپی پول هوشمند در $streak روز اخیر"
            net5 < 0L && avgBp5 <= 0.85 -> "خروج مستمر نقدینگی حقیقی"
            else -> "جریان متعادل چندروزه"
        }
        return MultiDayFlowSummary(
            daysCount = sorted.size,
            netMoney3DRial = net3,
            netMoney5DRial = net5,
            avgBuyerPower3D = avgBp3,
            avgBuyerPower5D = avgBp5,
            consecutiveInflowDays = streak,
            trendLabel = label
        )
    }

    suspend fun fetchMarketFeed(useSandbox: Boolean): MarketFeedBundle = withContext(Dispatchers.IO) {
        val core = fetchCoreMarketFeed(useSandbox)
        enrichCoreMarketBundle(core)
    }

    suspend fun fetchCoreMarketFeed(useSandbox: Boolean): CoreMarketLoadResult = withContext(Dispatchers.IO) {
        if (useSandbox) {
            return@withContext CoreMarketLoadResult(bundle = loadSandboxFeed())
        }

        val cachedMap = runCatching {
            cacheDao?.getAllCachedSymbols()?.associateBy { it.insCode }.orEmpty()
        }.getOrDefault(emptyMap())

        val todayDateInt = MarketClock.currentTehranDateInt()
        val minFlowDateInt = todayDateInt - 10
        val recentFlowMap = runCatching {
            cacheDao?.getRecentFlowHistory(minFlowDateInt)?.groupBy { it.insCode }.orEmpty()
        }.getOrDefault(emptyMap())

        val cachedSnapshotCount = runCatching { cacheDao?.getCachedMarketSnapshotCount() ?: 0 }.getOrDefault(0)
        val cachedBundleProbe = if (cachedSnapshotCount >= 60) {
            runCatching { loadCachedMarketBundle() }.getOrNull()?.takeIf {
                isFullMarketCacheReady(it.stocks, it.overview.advancersCount, it.overview.declinersCount)
            }
        } else null

        val (rawItems, flows, overview, wasDelta) = fetchLiveFromTsetmcCdn(
            cachedInfoMap = cachedMap,
            hasHealthyFullMarketCache = cachedBundleProbe != null
        )

        val flowsHaveMarketWideData = flows.count { hasClientFlowActivity(it.value) } >= 30
        if (isZeroResetMarketPayload(rawItems) && !hasEffectivePriceChangesPayload(rawItems) && cachedBundleProbe != null) {
            val cachedBundle = cachedBundleProbe
            val flowUpdatedStocks = if (flowsHaveMarketWideData) {
                cachedBundle.stocks.map { stock ->
                    val freshRawFlow = flows[stock.insCode]
                    if (freshRawFlow != null && hasClientFlowActivity(freshRawFlow)) {
                        val enrichedFlow = enrichClientFlowValues(
                            flow = freshRawFlow,
                            volume = stock.volume,
                            valueRial = stock.valueRial,
                            closingPrice = stock.closingPrice,
                            lastPrice = stock.lastPrice,
                            yesterdayPrice = stock.yesterdayPrice
                        )
                        stock.copy(clientFlow = enrichedFlow)
                    } else {
                        stock
                    }
                }
            } else {
                cachedBundle.stocks
            }
            val updatedNetFlow = if (flowsHaveMarketWideData) {
                flowUpdatedStocks.sumOf { it.clientFlow.netIndividualMoneyRial }
            } else {
                cachedBundle.overview.netMarketIndividualFlowRial
            }
            val preservedOverview = if (overview.totalIndex > 0.0) {
                cachedBundle.overview.copy(
                    totalIndex = overview.totalIndex,
                    totalIndexChange = if (overview.totalIndexChange != 0.0 || overview.totalIndex != cachedBundle.overview.totalIndex) {
                        overview.totalIndexChange
                    } else cachedBundle.overview.totalIndexChange,
                    totalIndexChangePct = if (overview.totalIndexChangePct != 0.0 || overview.totalIndex != cachedBundle.overview.totalIndex) {
                        overview.totalIndexChangePct
                    } else cachedBundle.overview.totalIndexChangePct,
                    equalWeightedIndex = if (overview.equalWeightedIndex > 0.0) overview.equalWeightedIndex else cachedBundle.overview.equalWeightedIndex,
                    equalWeightedChange = if (overview.equalWeightedIndex > 0.0 && (overview.equalWeightedChange != 0.0 || overview.equalWeightedIndex != cachedBundle.overview.equalWeightedIndex)) {
                        overview.equalWeightedChange
                    } else cachedBundle.overview.equalWeightedChange,
                    equalWeightedChangePct = if (overview.equalWeightedIndex > 0.0 && (overview.equalWeightedChangePct != 0.0 || overview.equalWeightedIndex != cachedBundle.overview.equalWeightedIndex)) {
                        overview.equalWeightedChangePct
                    } else cachedBundle.overview.equalWeightedChangePct,
                    netMarketIndividualFlowRial = updatedNetFlow
                )
            } else {
                cachedBundle.overview.copy(netMarketIndividualFlowRial = updatedNetFlow)
            }
            val refreshedRegime = SignalAndRadarEngine.evaluateMarketRegime(preservedOverview, flowUpdatedStocks)
            latestMarketRegime = refreshedRegime
            val refreshedSentiment = SignalAndRadarEngine.evaluateMarketSentiment(
                overview = preservedOverview,
                snapshots = flowUpdatedStocks,
                isFallbackSnapshot = true
            )
            return@withContext CoreMarketLoadResult(
                bundle = cachedBundle.copy(
                    overview = preservedOverview,
                    stocks = flowUpdatedStocks,
                    marketRegime = refreshedRegime,
                    marketSentiment = refreshedSentiment
                ),
                flows = flows,
                cachedMap = cachedMap,
                todayDateInt = todayDateInt,
                nowMillis = System.currentTimeMillis(),
                isZeroResetPreserved = true,
                flowsHaveMarketWideData = flowsHaveMarketWideData
            )
        }

        val effectiveRawItems = resolveEffectiveRawItems(rawItems, flows)
        val sortedValues = effectiveRawItems.map { it.valueRial.toDouble() }.filter { it > 0.0 }.sorted()
        val medianValueRial = if (sortedValues.isNotEmpty()) sortedValues[sortedValues.size / 2] else 20_000_000_000.0
        val nowMillis = System.currentTimeMillis()

        val baseSnapshots = effectiveRawItems
            .asSequence()
            .filter { it.lastPrice > 0L || it.closingPrice > 0L || it.yesterdayPrice > 0L }
            .map { raw ->
                val effectiveLast = if (raw.lastPrice > 0L) raw.lastPrice else raw.yesterdayPrice
                val effectiveClosing = if (raw.closingPrice > 0L) raw.closingPrice else effectiveLast
                val rawFlow = flows[raw.insCode] ?: ClientTypeFlow()
                val flowDerivedVol = maxOf(
                    rawFlow.buyIndividualVolume + rawFlow.buyLegalVolume,
                    rawFlow.sellIndividualVolume + rawFlow.sellLegalVolume
                )
                val resolvedVol = when {
                    raw.volume > 0L -> raw.volume
                    flowDerivedVol > 0L && (hasEffectivePriceChange(raw) || flowsHaveMarketWideData) -> flowDerivedVol
                    else -> 0L
                }
                val resolvedVal = when {
                    raw.valueRial > 0L -> raw.valueRial
                    resolvedVol > 0L && effectiveClosing > 0L -> resolvedVol * effectiveClosing
                    else -> 0L
                }
                val resolvedTrades = when {
                    raw.tradeCount > 0 -> raw.tradeCount
                    flowDerivedVol > 0L -> (rawFlow.buyIndividualCount + rawFlow.buyLegalCount).coerceAtLeast(1)
                    else -> 0
                }
                val cached = cachedMap[raw.insCode]
                val enrichedRaw = raw.copy(
                    lastPrice = effectiveLast,
                    closingPrice = effectiveClosing,
                    volume = resolvedVol,
                    valueRial = resolvedVal,
                    tradeCount = resolvedTrades,
                    eps = raw.eps ?: cached?.eps,
                    sectorPe = raw.sectorPe ?: cached?.sectorPe,
                    totalShares = if (raw.totalShares > 0L) raw.totalShares else cached?.totalShares ?: 0L,
                    baseVolume = if (raw.baseVolume > 0L) raw.baseVolume else cached?.baseVolume ?: 0L
                )

                val flow = enrichClientFlowValues(rawFlow, enrichedRaw)
                val multiDaySummary = recentFlowMap[raw.insCode]?.let { buildMultiDaySummaryFromHistory(it) }
                val spark = updateSparkline(
                    raw.insCode,
                    raw.yesterdayPrice.toDouble(),
                    effectiveClosing.toDouble(),
                    effectiveLast.toDouble()
                )
                val prevBook = previousOrderBooks[raw.insCode] ?: emptyList()
                val tapeSamples = recentTapeHistory[raw.insCode].orEmpty()
                val snap = SignalAndRadarEngine.buildSnapshot(
                    raw = enrichedRaw,
                    flow = flow,
                    sparkline = spark,
                    avgVolume30 = cached?.avgVolume30 ?: 0L,
                    previousOrderBook = prevBook,
                    marketMedianValueRial = medianValueRial,
                    multiDayFlow = multiDaySummary,
                    nowMillis = nowMillis,
                    recentTapeSamples = tapeSamples
                )
                if (enrichedRaw.orderBook.isNotEmpty()) {
                    previousOrderBooks[raw.insCode] = enrichedRaw.orderBook
                }
                recordTapeSample(raw.insCode, nowMillis, flow.netIndividualMoneyRial, enrichedRaw.orderBook, snap.isBuyQueue, snap.isSellQueue)
                snap
            }
            .sortedByDescending { it.valueRial }
            .toList()

        if (baseSnapshots.isEmpty()) {
            throw IllegalStateException("نماد فعالی با قیمت معتبر از سرور بورس دریافت نشد (پاسخ سرور خالی بود).")
        }

        val (sectorEnrichedStocks, sectorStats) = SignalAndRadarEngine.applySectorRotationEnrichment(baseSnapshots)
        val advancers = sectorEnrichedStocks.count {
            (if (it.lastChangePct != 0.0) it.lastChangePct else it.closingChangePct) > 0.0
        }
        val decliners = sectorEnrichedStocks.count {
            (if (it.lastChangePct != 0.0) it.lastChangePct else it.closingChangePct) < 0.0
        }
        val netMarketFlow = sectorEnrichedStocks.sumOf { it.clientFlow.netIndividualMoneyRial }

        val existingOverview = runCatching { cacheDao?.getCachedMarketOverview() }.getOrNull()
        val preservedTotalIdx = if (overview.totalIndex > 0.0) overview.totalIndex else existingOverview?.totalIndex ?: 0.0
        val preservedTotalChg = if (overview.totalIndex > 0.0 && (overview.totalIndexChange != 0.0 || overview.totalIndex != existingOverview?.totalIndex)) {
            overview.totalIndexChange
        } else existingOverview?.totalIndexChange ?: 0.0
        val preservedTotalPct = if (overview.totalIndex > 0.0 && (overview.totalIndexChangePct != 0.0 || overview.totalIndex != existingOverview?.totalIndex)) {
            overview.totalIndexChangePct
        } else existingOverview?.totalIndexChangePct ?: 0.0
        val preservedEqIdx = if (overview.equalWeightedIndex > 0.0) overview.equalWeightedIndex else existingOverview?.equalWeightedIndex ?: 0.0
        val preservedEqChg = if (overview.equalWeightedIndex > 0.0 && (overview.equalWeightedChange != 0.0 || overview.equalWeightedIndex != existingOverview?.equalWeightedIndex)) {
            overview.equalWeightedChange
        } else existingOverview?.equalWeightedChange ?: 0.0
        val preservedEqPct = if (overview.equalWeightedIndex > 0.0 && (overview.equalWeightedChangePct != 0.0 || overview.equalWeightedIndex != existingOverview?.equalWeightedIndex)) {
            overview.equalWeightedChangePct
        } else existingOverview?.equalWeightedChangePct ?: 0.0

        val enrichedOverview = overview.copy(
            totalIndex = preservedTotalIdx,
            totalIndexChange = preservedTotalChg,
            totalIndexChangePct = preservedTotalPct,
            equalWeightedIndex = preservedEqIdx,
            equalWeightedChange = preservedEqChg,
            equalWeightedChangePct = preservedEqPct,
            advancersCount = advancers,
            declinersCount = decliners,
            netMarketIndividualFlowRial = netMarketFlow
        )
        val marketRegime = SignalAndRadarEngine.evaluateMarketRegime(enrichedOverview, sectorEnrichedStocks)
        latestMarketRegime = marketRegime
        val coreStocks = SignalAndRadarEngine.applyMarketRegimeAdjustment(sectorEnrichedStocks, marketRegime)
        val marketSentiment = SignalAndRadarEngine.evaluateMarketSentiment(
            overview = enrichedOverview,
            snapshots = coreStocks,
            isFallbackSnapshot = false
        )
        val cachedIpos = if (cachedRawNews.isNotEmpty()) {
            IpoRadarEngine.detectIpoOfferings(cachedRawNews, coreStocks)
        } else emptyList()
        val coreBundle = MarketFeedBundle(
            overview = enrichedOverview,
            stocks = coreStocks,
            sectors = sectorStats,
            news = if (cachedRawNews.isNotEmpty()) MarketNewsParser.enrichAndMatchNews(cachedRawNews, coreStocks) else emptyList(),
            ipoOfferings = cachedIpos,
            macroTickers = cachedMacroTickers,
            optionsSummary = OptionsAndEtfAnalyzer.summarizeOptions(mergeOptionsFromStocks(cachedOptions, coreStocks)),
            sourceMode = if (activeCustomApiConfig.isCustomActive) DataSourceMode.CUSTOM_API else DataSourceMode.LIVE_TSETMC,
            isDeltaUpdate = wasDelta,
            marketRegime = marketRegime,
            marketSentiment = marketSentiment
        )

        CoreMarketLoadResult(
            bundle = coreBundle,
            effectiveRawItems = effectiveRawItems,
            flows = flows,
            cachedMap = cachedMap,
            todayDateInt = todayDateInt,
            nowMillis = nowMillis,
            isZeroResetPreserved = false,
            flowsHaveMarketWideData = flowsHaveMarketWideData
        )
    }

    suspend fun enrichCoreMarketBundle(core: CoreMarketLoadResult): MarketFeedBundle = withContext(Dispatchers.IO) {
        if (core.bundle.sourceMode == DataSourceMode.OFFLINE_SANDBOX) {
            return@withContext core.bundle
        }

        val forceAux = refreshCounter <= 1
        val (rawNews, auxResult) = coroutineScope {
            val newsDef = async {
                withTimeoutOrNull(8_500L) {
                    runCatching { fetchMarketRawNews(forceRefresh = forceAux) }.getOrNull()
                } ?: cachedRawNews
            }
            val auxDef = async {
                withTimeoutOrNull(9_000L) {
                    runCatching { fetchAuxMarketStreams(forceRefresh = forceAux) }.getOrNull()
                } ?: AuxStreamResult(cachedEtfNavs, cachedMacroTickers, cachedOptions, emptyList())
            }
            newsDef.await() to auxDef.await()
        }

        val (etfNavs, macroTickers, optionContracts, wholesaleItems) = auxResult

        if (core.isZeroResetPreserved) {
            val newsItems = MarketNewsParser.enrichAndMatchNews(rawNews, core.bundle.stocks)
            val preNewsAnomalies = SignalAndRadarEngine.detectPreNewsAnomalies(core.bundle.stocks, newsItems)
            val ipos = IpoRadarEngine.detectIpoOfferings(rawNews, core.bundle.stocks)
            val mergedOptions = mergeOptionsFromStocks(optionContracts, core.bundle.stocks)
            val optionsSummary = OptionsAndEtfAnalyzer.summarizeOptions(mergedOptions)
            return@withContext core.bundle.copy(
                news = newsItems,
                preNewsAnomalies = preNewsAnomalies,
                ipoOfferings = ipos,
                macroTickers = macroTickers,
                optionsSummary = optionsSummary
            )
        }

        val baseStocks = core.bundle.stocks
        val baseInsSet = baseStocks.mapTo(HashSet()) { it.insCode }
        val extraOptionSnapshots = optionContracts
            .filter { it.insCode !in baseInsSet }
            .map { opt ->
                optionContractToSnapshot(opt, core.flows[opt.insCode] ?: ClientTypeFlow())
            }
        val combinedSnapshots = if (extraOptionSnapshots.isNotEmpty()) {
            (baseStocks + extraOptionSnapshots).sortedByDescending { it.valueRial }
        } else {
            baseStocks
        }

        val (sectorEnrichedStocks, sectorStats) = SignalAndRadarEngine.applySectorRotationEnrichment(combinedSnapshots)
        val newsItems = MarketNewsParser.enrichAndMatchNews(rawNews, sectorEnrichedStocks)
        val newsEnrichedStocks = SignalAndRadarEngine.applyNewsAndConvictionEnrichment(sectorEnrichedStocks, newsItems)
        val etfEnriched = OptionsAndEtfAnalyzer.applyEtfNavEnrichment(newsEnrichedStocks, etfNavs)
        val macroEnriched = SignalAndRadarEngine.applyMacroBetaEnrichment(etfEnriched, macroTickers)

        val advancers = macroEnriched.count {
            (if (it.lastChangePct != 0.0) it.lastChangePct else it.closingChangePct) > 0.0
        }
        val decliners = macroEnriched.count {
            (if (it.lastChangePct != 0.0) it.lastChangePct else it.closingChangePct) < 0.0
        }
        val netMarketFlow = macroEnriched.sumOf { it.clientFlow.netIndividualMoneyRial }
        val enrichedOverview = core.bundle.overview.copy(
            advancersCount = if (advancers > 0) advancers else core.bundle.overview.advancersCount,
            declinersCount = if (decliners > 0) decliners else core.bundle.overview.declinersCount,
            netMarketIndividualFlowRial = netMarketFlow
        )
        val marketRegime = SignalAndRadarEngine.evaluateMarketRegime(enrichedOverview, macroEnriched)
        latestMarketRegime = marketRegime
        val finalStocks = SignalAndRadarEngine.applyMarketRegimeAdjustment(macroEnriched, marketRegime)
        val preNewsAnomalies = SignalAndRadarEngine.detectPreNewsAnomalies(finalStocks, newsItems)
        val ipoOfferings = IpoRadarEngine.detectIpoOfferings(rawNews, finalStocks)
        val mergedOptionContracts = mergeOptionsFromStocks(optionContracts, finalStocks)
        val optionsSummary = OptionsAndEtfAnalyzer.summarizeOptions(mergedOptionContracts)
        val blockTrades = ProMarketFeedParser.extractBlockTrades(core.effectiveRawItems, wholesaleItems)

        val existingSnapshotCount = runCatching { cacheDao?.getCachedMarketSnapshotCount() ?: 0 }.getOrDefault(0)
        val payloadHasRealTrades = shouldPersistMarketSnapshot(
            finalStocks = finalStocks,
            advancers = enrichedOverview.advancersCount,
            decliners = enrichedOverview.declinersCount,
            existingCachedSnapshotCount = existingSnapshotCount
        )

        val nowMillis = core.nowMillis
        val todayDateInt = core.todayDateInt
        runCatching {
            if (cacheDao != null) {
                val entities = core.effectiveRawItems.take(1800).mapNotNull { item ->
                    val existing = core.cachedMap[item.insCode]
                    if (existing != null && nowMillis - existing.updatedAtMillis < 3_600_000L && existing.eps != null) {
                        null
                    } else {
                        CachedSymbolInfoEntity(
                            insCode = item.insCode,
                            isin = item.isin,
                            symbol = item.symbol,
                            name = item.name,
                            sectorName = item.sectorName,
                            boardName = item.board.name,
                            baseVolume = if (item.baseVolume > 0L) item.baseVolume else existing?.baseVolume ?: 0L,
                            totalShares = if (item.totalShares > 0L) item.totalShares else existing?.totalShares ?: 0L,
                            eps = item.eps ?: existing?.eps,
                            sectorPe = item.sectorPe ?: existing?.sectorPe,
                            minAllowedPrice = item.minAllowedPrice,
                            maxAllowedPrice = item.maxAllowedPrice,
                            avgVolume30 = existing?.avgVolume30 ?: 0L,
                            updatedAtMillis = nowMillis
                        )
                    }
                }
                if (entities.isNotEmpty()) {
                    cacheDao.upsertSymbolInfos(entities)
                }

                if (payloadHasRealTrades) {
                    if (existingSnapshotCount in 1..59 && finalStocks.size >= 60) {
                        cacheDao.clearMarketSnapshots()
                    }
                    val topCachedSnapshots = finalStocks.take(1800).map { s ->
                        CachedMarketSnapshotEntity(
                            insCode = s.insCode,
                            isin = s.isin,
                            symbol = s.symbol,
                            name = s.name,
                            sectorName = s.sectorName,
                            boardName = s.board.name,
                            openPrice = s.openPrice,
                            lastPrice = s.lastPrice,
                            closingPrice = s.closingPrice,
                            yesterdayPrice = s.yesterdayPrice,
                            minPrice = s.minPrice,
                            maxPrice = s.maxPrice,
                            tradeCount = s.tradeCount,
                            volume = s.volume,
                            valueRial = s.valueRial,
                            baseVolume = s.baseVolume,
                            eps = s.eps,
                            pe = s.pe,
                            sectorPe = s.sectorPe,
                            totalShares = s.totalShares,
                            avgVolume30 = s.avgVolume30,
                            minAllowedPrice = s.minAllowedPrice,
                            maxAllowedPrice = s.maxAllowedPrice,
                            buyerPowerRatio = s.clientFlow.buyerPowerRatio,
                            netIndividualMoneyRial = s.clientFlow.netIndividualMoneyRial,
                            buyerPerCapitaRial = s.clientFlow.buyerPerCapitaRial,
                            sellerPerCapitaRial = s.clientFlow.sellerPerCapitaRial,
                            signalScore = s.signal.score,
                            signalTypeName = s.signal.signalType.name,
                            convictionGrade = s.signal.convictionGrade,
                            pumpScore = s.pumpScore,
                            dumpScore = s.dumpScore,
                            updatedAtMillis = nowMillis
                        )
                    }
                    cacheDao.upsertMarketSnapshots(topCachedSnapshots)
                    cacheDao.upsertMarketOverview(
                        CachedMarketOverviewEntity(
                            id = 1,
                            totalIndex = enrichedOverview.totalIndex,
                            totalIndexChange = enrichedOverview.totalIndexChange,
                            totalIndexChangePct = enrichedOverview.totalIndexChangePct,
                            equalWeightedIndex = enrichedOverview.equalWeightedIndex,
                            equalWeightedChange = enrichedOverview.equalWeightedChange,
                            equalWeightedChangePct = enrichedOverview.equalWeightedChangePct,
                            totalTrades = enrichedOverview.totalTrades,
                            totalVolume = enrichedOverview.totalVolume,
                            totalValueRial = enrichedOverview.totalValueRial,
                            marketStateTitle = enrichedOverview.marketStateTitle,
                            lastUpdateTime = enrichedOverview.lastUpdateTime,
                            lastDateLabel = enrichedOverview.lastDateLabel,
                            advancersCount = enrichedOverview.advancersCount,
                            declinersCount = enrichedOverview.declinersCount,
                            netMarketIndividualFlowRial = enrichedOverview.netMarketIndividualFlowRial,
                            updatedAtMillis = nowMillis
                        )
                    )
                    val flowEntities = finalStocks.take(400).map { s ->
                        CachedFlowHistoryEntity(
                            insCode = s.insCode,
                            dateInt = todayDateInt,
                            netIndividualMoneyRial = s.clientFlow.netIndividualMoneyRial,
                            buyerPowerRatio = s.clientFlow.buyerPowerRatio,
                            updatedAtMillis = nowMillis
                        )
                    }
                    cacheDao.upsertFlowHistory(flowEntities)
                    cacheDao.pruneOldFlowHistory(todayDateInt - 14)

                    val (bucketInt, bucketLabel) = MarketClock.currentTehranIntradayBucket(nowMillis)
                    val intradayEntities = finalStocks.take(400).map { s ->
                        CachedIntradayFlowEntity(
                            insCode = s.insCode,
                            dateInt = todayDateInt,
                            timeInt = bucketInt,
                            timeLabel = bucketLabel,
                            buyerPowerRatio = s.clientFlow.buyerPowerRatio,
                            netIndividualMoneyRial = s.clientFlow.netIndividualMoneyRial,
                            buyerPerCapitaRial = s.clientFlow.buyerPerCapitaRial,
                            sellerPerCapitaRial = s.clientFlow.sellerPerCapitaRial,
                            lastPrice = s.lastPrice
                        )
                    }
                    cacheDao.upsertIntradayFlows(intradayEntities)
                    cacheDao.pruneOldIntradayFlows(todayDateInt - 3)
                }
            }
        }

        val marketSentiment = SignalAndRadarEngine.evaluateMarketSentiment(
            overview = enrichedOverview,
            snapshots = finalStocks,
            isFallbackSnapshot = false
        )
        core.bundle.copy(
            overview = enrichedOverview,
            stocks = finalStocks,
            sectors = sectorStats,
            news = newsItems,
            preNewsAnomalies = preNewsAnomalies,
            ipoOfferings = ipoOfferings,
            macroTickers = macroTickers,
            optionsSummary = optionsSummary,
            blockTrades = blockTrades,
            marketRegime = marketRegime,
            marketSentiment = marketSentiment
        )
    }

    data class SentimentRefreshResult(
        val sentiment: MarketSentimentSummary,
        val overview: MarketOverview,
        val marketRegime: MarketRegimeAssessment,
        val updatedStocks: List<StockSnapshot>
    )

    /**
     * Lightweight, dedicated Market Sentiment fetch against the live stock market API
     * (GetMarketWatch + GetMarketOverview + GetMarketMap fallback) to refresh rising vs. falling
     * symbol counts without waiting for news/options/candle backfills.
     */
    suspend fun fetchLiveMarketSentimentSnapshot(
        existingStocks: List<StockSnapshot>,
        existingOverview: MarketOverview,
        useSandbox: Boolean
    ): SentimentRefreshResult = withContext(Dispatchers.IO) {
        if (useSandbox) {
            val sandbox = loadSandboxFeed()
            val sentiment = sandbox.marketSentiment ?: SignalAndRadarEngine.evaluateMarketSentiment(
                overview = sandbox.overview,
                snapshots = sandbox.stocks,
                isFallbackSnapshot = true
            )
            return@withContext SentimentRefreshResult(
                sentiment = sentiment,
                overview = sandbox.overview,
                marketRegime = sandbox.marketRegime ?: SignalAndRadarEngine.evaluateMarketRegime(sandbox.overview, sandbox.stocks),
                updatedStocks = sandbox.stocks
            )
        }

        val currentCustomCfg = activeCustomApiConfig
        if (currentCustomCfg.mode == CustomApiMode.DIRECT_JSON_FEED) {
            val payload = fetchFromDirectCustomJsonFeed(currentCustomCfg)
            val rawByCode = payload.items.associateBy { it.insCode }
            val updatedStocks = updateStocksWithFreshRawBreadth(existingStocks, rawByCode)
            val adv = payload.items.count { item ->
                val y = item.yesterdayPrice
                val p = if (item.lastPrice > 0L) item.lastPrice else item.closingPrice
                y > 0L && p > y
            }
            val dec = payload.items.count { item ->
                val y = item.yesterdayPrice
                val p = if (item.lastPrice > 0L) item.lastPrice else item.closingPrice
                y > 0L && p < y
            }
            val nextOverview = payload.overview.copy(
                advancersCount = if (adv + dec > 0) adv else existingOverview.advancersCount,
                declinersCount = if (adv + dec > 0) dec else existingOverview.declinersCount
            )
            val regime = SignalAndRadarEngine.evaluateMarketRegime(nextOverview, updatedStocks)
            latestMarketRegime = regime
            val sentiment = SignalAndRadarEngine.evaluateMarketSentiment(nextOverview, updatedStocks, isFallbackSnapshot = false)
            return@withContext SentimentRefreshResult(sentiment, nextOverview, regime, updatedStocks)
        }

        val validPaperTypes = listOf(1, 2, 3, 4, 6, 8)
            .mapIndexed { idx, pType -> "paperTypes%5B$idx%5D=$pType" }
            .joinToString("&")

        val rawItems = coroutineScope {
            val watchDef = async {
                tsetmcCdnSemaphore.withPermit {
                    runCatching {
                        val json = api.getMarketWatchUrl(
                            "https://cdn.tsetmc.com/api/ClosingPrice/GetMarketWatch?market=0&industrialGroup=&$validPaperTypes&showTraded=false&withBestLimits=false&hEven=0&RefID=0"
                        ).string()
                        TsetmcJsonParser.parseMarketWatchWithMeta(json, defaultBoardFlow = 0).items
                    }.getOrDefault(emptyList())
                }
            }
            val bourseOvDef = async {
                tsetmcCdnSemaphore.withPermit { runCatching { api.getMarketOverview(1).string() }.getOrNull() }
            }
            val faraOvDef = async {
                tsetmcCdnSemaphore.withPermit { runCatching { api.getMarketOverview(2).string() }.getOrNull() }
            }
            val indexesDef = async {
                tsetmcCdnSemaphore.withPermit { runCatching { api.getSelectedIndexes().string() }.getOrNull() }
            }

            var collected = watchDef.await()
            if (collected.size < 100 || isZeroResetMarketPayload(collected)) {
                val mapFallback = tsetmcCdnSemaphore.withPermit {
                    runCatching {
                        TsetmcJsonParser.parseMarketMap(api.getMarketMap(market = 0, size = 1500).string(), defaultBoardFlow = 0)
                    }.getOrDefault(emptyList())
                }
                if (mapFallback.size > collected.size || (!isZeroResetMarketPayload(mapFallback) && isZeroResetMarketPayload(collected))) {
                    collected = mapFallback
                }
            }

            val parsedOv = TsetmcJsonParser.parseMarketOverview(
                bourseJson = bourseOvDef.await(),
                farabourseJson = faraOvDef.await(),
                indexesJson = indexesDef.await()
            )
            collected to parsedOv
        }

        val (freshItems, freshOverview) = rawItems
        val isZeroReset = isZeroResetMarketPayload(freshItems) && !hasEffectivePriceChangesPayload(freshItems)
        if (isZeroReset && existingStocks.size >= 40) {
            val mergedOverview = existingOverview.copy(
                totalIndex = if (freshOverview.totalIndex > 0.0) freshOverview.totalIndex else existingOverview.totalIndex,
                equalWeightedIndex = if (freshOverview.equalWeightedIndex > 0.0) freshOverview.equalWeightedIndex else existingOverview.equalWeightedIndex
            )
            val regime = SignalAndRadarEngine.evaluateMarketRegime(mergedOverview, existingStocks)
            latestMarketRegime = regime
            val sentiment = SignalAndRadarEngine.evaluateMarketSentiment(
                overview = mergedOverview,
                snapshots = existingStocks,
                isFallbackSnapshot = true
            )
            return@withContext SentimentRefreshResult(sentiment, mergedOverview, regime, existingStocks)
        }

        val rawByCode = freshItems.associateBy { it.insCode }
        val updatedStocks = updateStocksWithFreshRawBreadth(existingStocks, rawByCode)
        val adv = updatedStocks.count { (if (it.lastChangePct != 0.0) it.lastChangePct else it.closingChangePct) > 0.0 }
        val dec = updatedStocks.count { (if (it.lastChangePct != 0.0) it.lastChangePct else it.closingChangePct) < 0.0 }
        val updatedOverview = existingOverview.copy(
            totalIndex = if (freshOverview.totalIndex > 0.0) freshOverview.totalIndex else existingOverview.totalIndex,
            totalIndexChange = if (freshOverview.totalIndex > 0.0 && (freshOverview.totalIndexChange != 0.0 || freshOverview.totalIndex != existingOverview.totalIndex)) freshOverview.totalIndexChange else existingOverview.totalIndexChange,
            totalIndexChangePct = if (freshOverview.totalIndex > 0.0 && (freshOverview.totalIndexChangePct != 0.0 || freshOverview.totalIndex != existingOverview.totalIndex)) freshOverview.totalIndexChangePct else existingOverview.totalIndexChangePct,
            equalWeightedIndex = if (freshOverview.equalWeightedIndex > 0.0) freshOverview.equalWeightedIndex else existingOverview.equalWeightedIndex,
            equalWeightedChange = if (freshOverview.equalWeightedIndex > 0.0 && (freshOverview.equalWeightedChange != 0.0 || freshOverview.equalWeightedIndex != existingOverview.equalWeightedIndex)) freshOverview.equalWeightedChange else existingOverview.equalWeightedChange,
            equalWeightedChangePct = if (freshOverview.equalWeightedIndex > 0.0 && (freshOverview.equalWeightedChangePct != 0.0 || freshOverview.equalWeightedIndex != existingOverview.equalWeightedIndex)) freshOverview.equalWeightedChangePct else existingOverview.equalWeightedChangePct,
            totalTrades = if (freshOverview.totalTrades > 0L) freshOverview.totalTrades else existingOverview.totalTrades,
            totalVolume = if (freshOverview.totalVolume > 0L) freshOverview.totalVolume else existingOverview.totalVolume,
            totalValueRial = if (freshOverview.totalValueRial > 0L) freshOverview.totalValueRial else existingOverview.totalValueRial,
            lastUpdateTime = if (freshOverview.lastUpdateTime != "--:--") freshOverview.lastUpdateTime else existingOverview.lastUpdateTime,
            lastDateLabel = if (freshOverview.lastDateLabel.isNotBlank()) freshOverview.lastDateLabel else existingOverview.lastDateLabel,
            advancersCount = if (adv + dec > 0) adv else existingOverview.advancersCount,
            declinersCount = if (adv + dec > 0) dec else existingOverview.declinersCount
        )
        val regime = SignalAndRadarEngine.evaluateMarketRegime(updatedOverview, updatedStocks)
        latestMarketRegime = regime
        val sentiment = SignalAndRadarEngine.evaluateMarketSentiment(
            overview = updatedOverview,
            snapshots = updatedStocks,
            isFallbackSnapshot = false
        )
        SentimentRefreshResult(sentiment, updatedOverview, regime, updatedStocks)
    }

    private fun updateStocksWithFreshRawBreadth(
        existingStocks: List<StockSnapshot>,
        rawByCode: Map<String, RawMarketItem>
    ): List<StockSnapshot> {
        if (rawByCode.isEmpty() || existingStocks.isEmpty()) return existingStocks
        return existingStocks.map { stock ->
            val raw = rawByCode[stock.insCode] ?: return@map stock
            val effLast = if (raw.lastPrice > 0L) raw.lastPrice else stock.lastPrice
            val effClose = if (raw.closingPrice > 0L) raw.closingPrice else stock.closingPrice
            val effYesterday = if (raw.yesterdayPrice > 0L) raw.yesterdayPrice else stock.yesterdayPrice
            stock.copy(
                lastPrice = effLast,
                closingPrice = effClose,
                yesterdayPrice = effYesterday,
                volume = if (raw.volume > 0L) raw.volume else stock.volume,
                valueRial = if (raw.valueRial > 0L) raw.valueRial else stock.valueRial,
                tradeCount = if (raw.tradeCount > 0) raw.tradeCount else stock.tradeCount
            )
        }
    }

    private data class AuxStreamResult(
        val etfNavs: Map<String, EtfNavInfo>,
        val macroTickers: List<MacroTicker>,
        val optionContracts: List<OptionContractItem>,
        val wholesaleItems: List<RawMarketItem>
    )

    private suspend fun fetchAuxMarketStreams(forceRefresh: Boolean): AuxStreamResult = coroutineScope {
        val now = System.currentTimeMillis()
        if (!forceRefresh && (now - lastAuxFetchMillis) < 90_000L && cachedMacroTickers.isNotEmpty() && cachedOptions.isNotEmpty()) {
            return@coroutineScope AuxStreamResult(cachedEtfNavs, cachedMacroTickers, cachedOptions, emptyList())
        }

        val etfDefs = listOf(0, 1, 2).map { fundType ->
            async {
                tsetmcCdnSemaphore.withPermit {
                    runCatching { ProMarketFeedParser.parseEtfNavList(api.getFunds(fundType).string()) }
                        .getOrDefault(emptyMap())
                }
            }
        }
        val optFlowDefs = listOf(0, 1, 2, 4).map { flowId ->
            async {
                tsetmcCdnSemaphore.withPermit {
                    runCatching { ProMarketFeedParser.parseOptionsMarketWatch(api.getOptionMarketWatch(flowId).string()) }
                        .getOrDefault(emptyList())
                }
            }
        }
        val optMarketWatchDef = async {
            tsetmcCdnSemaphore.withPermit {
                runCatching {
                    val json = api.getMarketWatchUrl(
                        "https://cdn.tsetmc.com/api/ClosingPrice/GetMarketWatch?market=0&industrialGroup=&paperTypes%5B0%5D=8&showTraded=false&withBestLimits=false&hEven=0&RefID=0"
                    ).string()
                    ProMarketFeedParser.parseOptionsMarketWatch(json)
                }.getOrDefault(emptyList())
            }
        }
        val wholesaleDef = async {
            tsetmcCdnSemaphore.withPermit {
                runCatching {
                    TsetmcJsonParser.parseMarketWatch(
                        api.getMarketWatchUrl("https://cdn.tsetmc.com/api/ClosingPrice/GetMarketWatch?market=4&industrialGroup=&showTraded=false&withBestLimits=false&hEven=0&RefID=0").string(),
                        defaultBoardFlow = 4
                    )
                }.getOrDefault(emptyList())
            }
        }
        val tgjuDef = async {
            ProMarketFeedParser.fetchExternalJsonBlocking("https://call.tgju.org/ajax.json")
                ?.let { ProMarketFeedParser.parseTgjuMacro(it) }.orEmpty()
        }
        val nobitexDef = async {
            ProMarketFeedParser.fetchExternalJsonBlocking("https://apiv2.nobitex.ir/market/stats?dstCurrency=rls")
                ?.let { ProMarketFeedParser.parseNobitexStats(it) }.orEmpty()
        }
        val brentDef = async {
            ProMarketFeedParser.fetchExternalJsonBlocking("https://query1.finance.yahoo.com/v8/finance/chart/BZ=F?range=5d&interval=1d")
                ?.let { ProMarketFeedParser.parseYahooCommodityChart(it, "brent_yahoo", "نفت برنت", "دلار") }
        }
        val goldOunceDef = async {
            ProMarketFeedParser.fetchExternalJsonBlocking("https://query1.finance.yahoo.com/v8/finance/chart/GC=F?range=5d&interval=1d")
                ?.let { ProMarketFeedParser.parseYahooCommodityChart(it, "gold_ounce", "اونس طلا", "دلار") }
        }
        val copperDef = async {
            ProMarketFeedParser.fetchExternalJsonBlocking("https://query1.finance.yahoo.com/v8/finance/chart/HG=F?range=5d&interval=1d")
                ?.let { ProMarketFeedParser.parseYahooCommodityChart(it, "copper_com", "مس جهانی", "دلار/پوند") }
        }

        val etfMap = LinkedHashMap<String, EtfNavInfo>()
        etfDefs.awaitAll().forEach { etfMap.putAll(it) }
        if (etfMap.isNotEmpty()) cachedEtfNavs = etfMap

        val mergedOptions = (optFlowDefs.awaitAll().flatten() + optMarketWatchDef.await())
            .distinctBy { it.insCode }
            .sortedWith(compareByDescending<OptionContractItem> { it.valueRial }.thenByDescending { it.openInterest }.thenByDescending { it.volume })
        if (mergedOptions.isNotEmpty()) cachedOptions = mergedOptions

        val tgju = tgjuDef.await()
        val nobitex = nobitexDef.await()
        val macroMerged = buildList {
            val byId = LinkedHashMap<String, MacroTicker>()
            tgju.forEach { byId[it.id] = it }
            nobitex.forEach { ticker ->
                if (ticker.id == "usdt_irt" && "price_dollar_rl" !in byId) {
                    byId[ticker.id] = ticker
                } else if (ticker.id != "usdt_irt" && "geram18" !in byId) {
                    byId[ticker.id] = ticker
                }
            }
            if ("oil_brent" !in byId) brentDef.await()?.let { byId[it.id] = it }
            if ("ons" !in byId) goldOunceDef.await()?.let { byId[it.id] = it }
            copperDef.await()?.let { byId[it.id] = it }
            addAll(byId.values)
        }
        if (macroMerged.isNotEmpty()) cachedMacroTickers = macroMerged
        lastAuxFetchMillis = now

        AuxStreamResult(cachedEtfNavs, cachedMacroTickers, cachedOptions, wholesaleDef.await())
    }

    suspend fun fetchMarketRawNews(forceRefresh: Boolean = false): List<RawNewsRecord> = coroutineScope {
        val now = System.currentTimeMillis()
        if (!forceRefresh && cachedRawNews.isNotEmpty() && now - lastNewsFetchMillis < 180_000L) {
            return@coroutineScope cachedRawNews
        }

        val supervisorBourseDef = async {
            withTimeoutOrNull(6_000L) {
                runCatching {
                    MarketNewsParser.parseMarketSupervisorMessages(api.getMarketMessagesByFlow(0, 50).string())
                }.getOrDefault(emptyList())
            } ?: emptyList()
        }
        val supervisorFaraDef = async {
            withTimeoutOrNull(6_000L) {
                runCatching {
                    MarketNewsParser.parseMarketSupervisorMessages(api.getMarketMessagesByFlow(1, 35).string())
                }.getOrDefault(emptyList())
            } ?: emptyList()
        }
        val supervisorExtraDef = async {
            withTimeoutOrNull(6_000L) {
                runCatching {
                    MarketNewsParser.parseMarketSupervisorMessages(api.getMarketMessagesByFlow(2, 30).string())
                }.getOrDefault(emptyList())
            } ?: emptyList()
        }
        val codalDef = async {
            withTimeoutOrNull(6_500L) {
                runCatching {
                    val url = "https://search.codal.ir/api/search/v2/q?&PageNumber=1&search=true"
                    MarketNewsParser.parseMarketCodalFeed(api.getCodalSearchUrl(url).string())
                }.getOrDefault(emptyList())
            } ?: emptyList()
        }
        val codalIpoDef = async {
            withTimeoutOrNull(6_500L) {
                runCatching {
                    val encodedIpo = URLEncoder.encode("عرضه اولیه", "UTF-8")
                    val url = "https://search.codal.ir/api/search/v2/q?&Title=$encodedIpo&PageNumber=1&search=true"
                    MarketNewsParser.parseMarketCodalFeed(api.getCodalSearchUrl(url).string())
                }.getOrDefault(emptyList())
            } ?: emptyList()
        }
        val bourseNewsDef = async {
            withTimeoutOrNull(6_000L) {
                runCatching {
                    val xml = api.getCodalSearchUrl("https://www.boursenews.ir/fa/rss/allnews").string()
                    MarketNewsParser.parseRssFeed(xml, NewsSourceKind.BOURSENEWS)
                }.getOrDefault(emptyList())
            } ?: emptyList()
        }
        val senaDef = async {
            withTimeoutOrNull(6_000L) {
                runCatching {
                    val xml = api.getCodalSearchUrl("https://www.sena.ir/rss").string()
                    MarketNewsParser.parseRssFeed(xml, NewsSourceKind.SENA)
                }.getOrDefault(emptyList())
            } ?: emptyList()
        }
        val eghtesadDef = async {
            withTimeoutOrNull(6_000L) {
                runCatching {
                    val xml = api.getCodalSearchUrl("https://www.eghtesadnews.com/fa/rss").string()
                    MarketNewsParser.parseRssFeed(xml, NewsSourceKind.EGHTESAD)
                }.getOrDefault(emptyList())
            } ?: emptyList()
        }

        val combined = codalIpoDef.await() +
            codalDef.await() +
            supervisorBourseDef.await() +
            supervisorFaraDef.await() +
            supervisorExtraDef.await() +
            bourseNewsDef.await() +
            senaDef.await() +
            eghtesadDef.await()

        if (combined.isNotEmpty()) {
            cachedRawNews = combined
            lastNewsFetchMillis = now
        }
        cachedRawNews
    }

    private data class LiveFetchPayload(
        val items: List<RawMarketItem>,
        val flows: Map<String, ClientTypeFlow>,
        val overview: MarketOverview,
        val wasDelta: Boolean
    )

    private suspend fun fetchFromDirectCustomJsonFeed(config: CustomApiConfig): LiveFetchPayload {
        if (!CustomApiUrlHelper.isValidHttpUrl(config.url)) {
            throw IllegalStateException("آدرس API شخصی معتبر نیست. لطفاً در بخش تنظیمات لینک صحیح را وارد کنید.")
        }
        val requestUrl = CustomApiUrlHelper.appendAuthQueryParam(config.url.trim(), config)
        val reqBuilder = Request.Builder()
            .url(requestUrl)
            .header("Accept", "application/json, text/plain, */*")
            .header("Accept-Language", "fa-IR,fa;q=0.9,en;q=0.8")
            .header("Cache-Control", "no-cache")
        CustomApiUrlHelper.buildAuthHeader(config)?.let { (k, v) ->
            reqBuilder.header(k, v)
        }
        val bodyStr = directHttpClient.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("خطای API شخصی: کد HTTP ${response.code}")
            }
            response.body?.string().orEmpty()
        }
        val batch = runCatching { TsetmcJsonParser.parseFlexibleCustomMarketJson(bodyStr) }
            .getOrElse { err ->
                throw IllegalStateException("فرمت JSON دریافتی از API شخصی معتبر نیست: ${err.localizedMessage}")
            }
        val validItems = batch.items.filter { it.lastPrice > 0L || it.closingPrice > 0L || it.yesterdayPrice > 0L }
        if (validItems.isEmpty()) {
            throw IllegalStateException("هیچ نمادی با قیمت معتبر در خروجی API شخصی یافت نشد.")
        }
        liveMarketCache.clear()
        validItems.forEach { liveMarketCache[it.insCode] = it }
        val label = config.displayName.ifBlank { "API شخصی / عمومی" }
        val overview = TsetmcJsonParser.buildOverviewFromCustomJson(bodyStr, validItems, label)
        return LiveFetchPayload(
            items = validItems,
            flows = emptyMap(),
            overview = overview,
            wasDelta = false
        )
    }

    private suspend fun fetchLiveFromTsetmcCdn(
        cachedInfoMap: Map<String, CachedSymbolInfoEntity>,
        hasHealthyFullMarketCache: Boolean = false
    ): LiveFetchPayload = coroutineScope {
        val currentCustomCfg = activeCustomApiConfig
        if (currentCustomCfg.mode == CustomApiMode.DIRECT_JSON_FEED) {
            return@coroutineScope fetchFromDirectCustomJsonFeed(currentCustomCfg)
        }

        refreshCounter++
        val canUseDelta = liveMarketCache.size >= 300 && lastWatchHEven > 0 && (refreshCounter % 5 != 0)
        val reqHEven = if (canUseDelta) lastWatchHEven else 0
        val reqRefId = if (canUseDelta) lastWatchRefId else 0L

        // Canonical valid TSETMC paperTypes (1=Equity, 2=Rights, 3=Debt, 4=ETF, 5=Housing/Misc, 6=Commodity, 7=Energy/Future, 8=Options, 9=Payeh/OTC)
        val validPaperTypes = listOf(1, 2, 3, 4, 5, 6, 7, 8, 9)
            .mapIndexed { idx, pType -> "paperTypes%5B$idx%5D=$pType" }
            .joinToString("&")

        val fetchStartMs = System.currentTimeMillis()
        val totalBudgetMs = if (canUseDelta) 10_000L else 17_000L
        fun remainingBudgetMs(): Long = (totalBudgetMs - (System.currentTimeMillis() - fetchStartMs)).coerceAtLeast(0L)

        val mergedMap = ConcurrentHashMap<String, RawMarketItem>()
        if (canUseDelta) {
            mergedMap.putAll(liveMarketCache)
        }

        fun mergePreservingRichFields(base: RawMarketItem, preferred: RawMarketItem): RawMarketItem {
            val effMinAllowed = if (preferred.minAllowedPrice > 0L) preferred.minAllowedPrice else base.minAllowedPrice
            val effMaxAllowed = if (preferred.maxAllowedPrice > 0L) preferred.maxAllowedPrice else base.maxAllowedPrice
            val effBoard = preferred.board
            val repairedYesterday = com.example.model.PriceChangeSanity.repairYesterdayPriceIfCorrupted(
                rawYesterday = if (preferred.yesterdayPrice > 0L) preferred.yesterdayPrice else base.yesterdayPrice,
                lastPrice = preferred.lastPrice,
                closingPrice = preferred.closingPrice,
                minAllowedPrice = effMinAllowed,
                maxAllowedPrice = effMaxAllowed,
                board = effBoard
            )
            return preferred.copy(
                symbol = preferred.symbol.ifBlank { base.symbol },
                name = preferred.name.ifBlank { base.name },
                isin = preferred.isin.ifBlank { base.isin },
                sectorName = preferred.sectorName.ifBlank { base.sectorName },
                yesterdayPrice = repairedYesterday,
                baseVolume = if (preferred.baseVolume > 0L) preferred.baseVolume else base.baseVolume,
                eps = preferred.eps ?: base.eps,
                pe = preferred.pe ?: base.pe,
                sectorPe = preferred.sectorPe ?: base.sectorPe,
                totalShares = if (preferred.totalShares > 0L) preferred.totalShares else base.totalShares,
                minAllowedPrice = effMinAllowed,
                maxAllowedPrice = effMaxAllowed,
                orderBook = if (preferred.orderBook.isNotEmpty()) preferred.orderBook else base.orderBook
            )
        }

        val ingestLock = Any()
        fun ingest(items: List<RawMarketItem>, overwrite: Boolean = false) {
            val incomingHasRealActivity = !isZeroResetMarketPayload(items)
            val incomingHasChanges = hasEffectivePriceChangesPayload(items)
            synchronized(ingestLock) {
                items.forEach { item ->
                    if (item.lastPrice > 0L || item.closingPrice > 0L || item.yesterdayPrice > 0L) {
                        val existing = mergedMap[item.insCode]
                        if (existing == null) {
                            mergedMap[item.insCode] = item
                        } else {
                            val shouldPreferIncoming = when {
                                !isActiveRawItem(existing) && isActiveRawItem(item) -> true
                                !hasEffectivePriceChange(existing) && hasEffectivePriceChange(item) -> true
                                overwrite && (incomingHasRealActivity || incomingHasChanges || !isActiveRawItem(existing)) -> true
                                existing.orderBook.isEmpty() && item.orderBook.isNotEmpty() -> true
                                else -> false
                            }
                            mergedMap[item.insCode] = if (shouldPreferIncoming) {
                                mergePreservingRichFields(base = existing, preferred = item)
                            } else {
                                mergePreservingRichFields(base = item, preferred = existing)
                            }
                        }
                    }
                }
            }
        }

        fun needsMoreData(): Boolean =
            mergedMap.size < 400 || isZeroResetMarketPayload(mergedMap.values.toList())

        fun orderBookCoverageRatio(): Double {
            val snap = mergedMap.values.toList()
            if (snap.isEmpty()) return 0.0
            val withBook = snap.count { it.orderBook.isNotEmpty() }
            return withBook.toDouble() / snap.size.toDouble()
        }

        fun missingBoardsList(): List<Int> {
            val counts = mergedMap.values.groupingBy { it.board }.eachCount()
            val missing = mutableListOf<Int>()
            if ((counts[MarketBoard.BOURSE] ?: 0) < 60) missing.add(1)
            if ((counts[MarketBoard.FARABOURSE] ?: 0) < 35) missing.add(2)
            if ((counts[MarketBoard.PAYEH] ?: 0) < 15) missing.add(4)
            if ((counts[MarketBoard.COMMODITY_ENERGY] ?: 0) < 3) missing.add(3)
            return missing
        }

        val lastDiagnosticError = java.util.concurrent.atomic.AtomicReference<String?>(null)
        val deltaApplied = java.util.concurrent.atomic.AtomicBoolean(false)
        val cdnHardBlockErrors = java.util.Collections.synchronizedList(mutableListOf<Throwable>())
        val cdnAttemptedCount = java.util.concurrent.atomic.AtomicInteger(0)

        fun isHardNetworkOrFirewallBlock(err: Throwable): Boolean = when (err) {
            is UnknownHostException,
            is ConnectException,
            is SocketTimeoutException,
            is SSLException,
            is kotlinx.coroutines.TimeoutCancellationException -> true
            is retrofit2.HttpException -> err.code() == 403 || err.code() == 401
            else -> err.localizedMessage?.contains("timeout", ignoreCase = true) == true
        }

        suspend fun fetchWatchUrlSafely(url: String, defaultFlow: Int = 0, overwriteOnDelta: Boolean = false): Boolean {
            return tsetmcCdnSemaphore.withPermit {
                cdnAttemptedCount.incrementAndGet()
                val res = runCatching { api.getMarketWatchUrl(url).string() }
                res.onFailure { err ->
                    lastDiagnosticError.set(TsetmcApiService.describeThrowable(err))
                    if (isHardNetworkOrFirewallBlock(err)) {
                        cdnHardBlockErrors.add(err)
                    }
                }
                val rawStr = res.getOrNull().orEmpty()
                if (rawStr.isBlank()) return@withPermit false
                val batch = runCatching {
                    TsetmcJsonParser.parseMarketWatchWithMeta(rawStr, defaultBoardFlow = defaultFlow)
                }.getOrNull() ?: return@withPermit false
                if (batch.items.isEmpty()) return@withPermit false
                ingest(batch.items, overwrite = overwriteOnDelta)
                if (overwriteOnDelta && !isZeroResetMarketPayload(batch.items)) deltaApplied.set(true)
                if (batch.refId > 0L) lastWatchRefId = batch.refId
                if (batch.maxHEven > 0) lastWatchHEven = batch.maxHEven
                true
            }
        }

        // Start auxiliary client flow & overview calls in parallel with strict per-call timeouts
        // (intentionally independent of tsetmcCdnSemaphore so they never starve market watch fetches)
        val flowDeferred = async {
            withTimeoutOrNull(7_000L) { runCatching { api.getClientTypeAll().string() } }
                ?: Result.failure(SocketTimeoutException("clientTypeAll timeout"))
        }
        val bourseOvDeferred = async {
            withTimeoutOrNull(7_000L) { runCatching { api.getMarketOverview(1).string() } }
                ?: Result.failure(SocketTimeoutException("overview1 timeout"))
        }
        val faraOvDeferred = async {
            withTimeoutOrNull(7_000L) { runCatching { api.getMarketOverview(2).string() } }
                ?: Result.failure(SocketTimeoutException("overview2 timeout"))
        }
        val indexesDeferred = async {
            withTimeoutOrNull(7_000L) { runCatching { api.getSelectedIndexes().string() } }
                ?: Result.failure(SocketTimeoutException("indexes timeout"))
        }

        // Stage 1: Fast Parallel Primary + Lightweight + old.tsetmc.com Mirror Race
        if (canUseDelta) {
            withTimeoutOrNull(minOf(6_500L, remainingBudgetMs())) {
                fetchWatchUrlSafely(
                    url = "https://cdn.tsetmc.com/api/ClosingPrice/GetMarketWatch?market=0&industrialGroup=&showTraded=false&withBestLimits=true&hEven=$reqHEven&RefID=$reqRefId",
                    defaultFlow = 0,
                    overwriteOnDelta = true
                )
            }
        } else {
            val stage1TimedOut = withTimeoutOrNull(minOf(8_500L, remainingBudgetMs())) {
                val jobs = mutableListOf<kotlinx.coroutines.Deferred<Any?>>()
                jobs.add(
                    async {
                        fetchWatchUrlSafely(
                            url = "https://cdn.tsetmc.com/api/ClosingPrice/GetMarketWatch?market=0&industrialGroup=&showTraded=false&withBestLimits=true&hEven=0&RefID=0",
                            defaultFlow = 0,
                            overwriteOnDelta = false
                        )
                    }
                )
                jobs.add(
                    async {
                        fetchWatchUrlSafely(
                            url = "https://cdn.tsetmc.com/api/ClosingPrice/GetMarketWatch?market=0&industrialGroup=&$validPaperTypes&showTraded=false&withBestLimits=false&hEven=0&RefID=0",
                            defaultFlow = 0
                        )
                    }
                )
                if (currentCustomCfg.mode == CustomApiMode.OFFICIAL_TSETMC) {
                    jobs.add(
                        async {
                            runCatching {
                                val mirrorText = api.getMarketWatchUrl("https://old.tsetmc.com/tsev2/data/MarketWatchInit.aspx?h=0&r=0").string()
                                val mirrorItems = TsetmcJsonParser.parseMarketWatchInitText(mirrorText)
                                if (mirrorItems.isNotEmpty()) ingest(mirrorItems)
                            }.onFailure { err ->
                                lastDiagnosticError.compareAndSet(null, TsetmcApiService.describeThrowable(err))
                            }
                        }
                    )
                }
                jobs.awaitAll()
            } == null

            // Fast-fail short-circuit when NO market-watch endpoint returned even 1 symbol
            if (mergedMap.isEmpty()) {
                val allCdnHardBlocked = cdnAttemptedCount.get() > 0 &&
                    cdnHardBlockErrors.size >= cdnAttemptedCount.get() &&
                    cdnHardBlockErrors.all {
                        it is UnknownHostException ||
                            it is ConnectException ||
                            it is SSLException ||
                            (it is retrofit2.HttpException && (it.code() == 403 || it.code() == 401))
                    }

                // Only probe GetMarketMap if CDN wasn't hard-blocked by DNS/403/Connect and we still have budget
                if (!stage1TimedOut && !allCdnHardBlocked && remainingBudgetMs() >= 2_000L) {
                    withTimeoutOrNull(minOf(4_500L, remainingBudgetMs())) {
                        tsetmcCdnSemaphore.withPermit {
                            runCatching {
                                val json = api.getMarketMap(market = 0, size = 1500).string()
                                TsetmcJsonParser.parseMarketMap(json, defaultBoardFlow = 0)
                            }.onFailure { err ->
                                lastDiagnosticError.compareAndSet(null, TsetmcApiService.describeThrowable(err))
                            }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { ingest(it) }
                        }
                    }
                }

                if (mergedMap.isEmpty()) {
                    flowDeferred.cancel()
                    bourseOvDeferred.cancel()
                    faraOvDeferred.cancel()
                    indexesDeferred.cancel()
                    val reason = lastDiagnosticError.get()
                        ?: if (stage1TimedOut) "اتمام زمان انتظار در دریافت پاسخ از سرورهای بورس (Timeout)"
                        else "پاسخی از سرورهای TSETMC دریافت نشد"
                    throw IllegalStateException("اتصال به بورس برقرار نشد: $reason")
                }
            }
        }

        // Stage 2 (if primary still sparse < 400): un-filtered GetMarketWatch fallback
        if (needsMoreData() && remainingBudgetMs() >= 1_500L) {
            withTimeoutOrNull(minOf(4_500L, remainingBudgetMs())) {
                fetchWatchUrlSafely(
                    url = "https://cdn.tsetmc.com/api/ClosingPrice/GetMarketWatch?market=0&industrialGroup=&showTraded=false&withBestLimits=false&hEven=0&RefID=0",
                    defaultFlow = 0
                )
            }
        }

        // Stage 4: Board-by-board GetMarketWatch WITH bestLimits for any missing or sparse boards (Bourse=1, Farabourse=2, Payeh=4, Commodity=3)
        val missingBoards = if (needsMoreData() || orderBookCoverageRatio() < 0.35) {
            listOf(1, 2, 4, 3)
        } else {
            missingBoardsList()
        }
        if (missingBoards.isNotEmpty() && remainingBudgetMs() >= 1_500L) {
            withTimeoutOrNull(minOf(5_500L, remainingBudgetMs())) {
                missingBoards.map { boardFlow ->
                    async {
                        fetchWatchUrlSafely(
                            url = "https://cdn.tsetmc.com/api/ClosingPrice/GetMarketWatch?market=$boardFlow&industrialGroup=&showTraded=false&withBestLimits=true&hEven=0&RefID=0",
                            defaultFlow = boardFlow
                        )
                    }
                }.awaitAll()
            }
        }

        // Stage 5: GetMarketMap fallback throttled across main halls with reliable TSETMC size=1500
        if (needsMoreData() && remainingBudgetMs() >= 1_500L) {
            withTimeoutOrNull(minOf(4_500L, remainingBudgetMs())) {
                listOf(0, 1, 2, 4).map { marketId ->
                    async {
                        tsetmcCdnSemaphore.withPermit {
                            marketId to runCatching {
                                api.getMarketMap(market = marketId, size = 1500).string()
                            }.onFailure { err ->
                                lastDiagnosticError.compareAndSet(null, TsetmcApiService.describeThrowable(err))
                            }.getOrNull()
                        }
                    }
                }.awaitAll().forEach { (marketId, json) ->
                    if (!json.isNullOrBlank()) {
                        runCatching { TsetmcJsonParser.parseMarketMap(json, defaultBoardFlow = marketId) }.getOrNull()?.let { ingest(it) }
                    }
                }
            }
        }

        // Stage 6: TradeTop across valid board flows (1=Bourse, 2=Farabourse, 4=Payeh) with top=500
        if (needsMoreData() && remainingBudgetMs() >= 1_200L) {
            withTimeoutOrNull(minOf(4_500L, remainingBudgetMs())) {
                val topSpecs = listOf(
                    "MostVisited" to 1,
                    "MostVisited" to 2,
                    "MostVisited" to 4,
                    "PDrCotVal" to 1,
                    "PDrCotVal" to 2,
                    "QTotCap" to 1,
                    "QTotCap" to 2
                )
                topSpecs.map { (kind, flow) ->
                    async {
                        tsetmcCdnSemaphore.withPermit {
                            flow to runCatching { api.getTradeTop(kind, flow, 500).string() }.getOrNull()
                        }
                    }
                }.awaitAll().forEach { (flow, json) ->
                    if (!json.isNullOrBlank()) {
                        runCatching { TsetmcJsonParser.parseTradeTop(json, defaultBoardFlow = flow) }.getOrNull()?.let { ingest(it) }
                    }
                }
            }
        }

        // Stage 6b: If orderBook coverage is still low (< 35%), hydrate GetBestLimits for high/near-ceiling candidates
        if (mergedMap.isNotEmpty() && orderBookCoverageRatio() < 0.35 && remainingBudgetMs() >= 1_200L) {
            val missingBookCandidates = mergedMap.values
                .asSequence()
                .filter {
                    it.orderBook.isEmpty() &&
                        it.board != MarketBoard.OPTIONS &&
                        it.board != MarketBoard.OTHER &&
                        (
                            (it.maxAllowedPrice > 0L && it.lastPrice >= (it.maxAllowedPrice * 0.975).toLong()) ||
                                (com.example.model.PriceChangeSanity.safeLastChangePct(it.lastPrice, it.yesterdayPrice, it.board, it.minAllowedPrice, it.maxAllowedPrice) >= 2.2) ||
                                (it.lastPrice > 0L && it.lastPrice == it.maxPrice && it.lastPrice > it.yesterdayPrice &&
                                    com.example.model.PriceChangeSanity.isReliablePair(it.lastPrice, it.yesterdayPrice, it.board, it.minAllowedPrice, it.maxAllowedPrice))
                            )
                }
                .groupBy { it.board }
                .values
                .flatMap { list ->
                    list.sortedByDescending {
                        com.example.model.PriceChangeSanity.safeLastChangePct(it.lastPrice, it.yesterdayPrice, it.board, it.minAllowedPrice, it.maxAllowedPrice)
                    }.take(16)
                }
                .take(56)

            if (missingBookCandidates.isNotEmpty()) {
                withTimeoutOrNull(minOf(4_000L, remainingBudgetMs())) {
                    val bookSem = Semaphore(6)
                    missingBookCandidates.map { candidate ->
                        async {
                            bookSem.withPermit {
                                val limits = runCatching {
                                    TsetmcJsonParser.parseBestLimits(api.getBestLimits(candidate.insCode).string())
                                }.getOrDefault(emptyList())
                                if (limits.isNotEmpty()) {
                                    mergedMap[candidate.insCode] = candidate.copy(orderBook = limits)
                                }
                            }
                        }
                    }.awaitAll()
                }
            }
        }

        val baseFlows: MutableMap<String, ClientTypeFlow> = (withTimeoutOrNull(1_500L) { flowDeferred.await().getOrNull() })?.let {
            runCatching { TsetmcJsonParser.parseClientTypeAll(it) }.getOrDefault(emptyMap())
        }?.toMutableMap() ?: HashMap()

        // Stage 7: Strictly time-bounded broad-breadth / daily-candle recovery
        val mergedValuesSnapshot = mergedMap.values.toList()
        val bulkZeroResetNoChanges = isZeroResetMarketPayload(mergedValuesSnapshot) && !hasEffectivePriceChangesPayload(mergedValuesSnapshot)
        if ((mergedMap.size < 40 || (bulkZeroResetNoChanges && !hasHealthyFullMarketCache)) && remainingBudgetMs() >= 1_500L) {
            withTimeoutOrNull(minOf(6_500L, remainingBudgetMs())) {
                if (mergedMap.size >= 40) {
                    val flagshipOrder = flagshipRoster.mapIndexed { idx, m -> m.insCode to idx }.toMap()
                    val candidates = mergedMap.values
                        .filter {
                            it.board in setOf(MarketBoard.BOURSE, MarketBoard.FARABOURSE, MarketBoard.ETF) &&
                                (!isActiveRawItem(it) || !hasEffectivePriceChange(it))
                        }
                        .sortedWith(
                            compareBy<RawMarketItem> { flagshipOrder[it.insCode] ?: Int.MAX_VALUE }
                                .thenByDescending { item ->
                                    val f = baseFlows[item.insCode]
                                    if (f != null) f.buyIndividualVolume + f.buyLegalVolume else 0L
                                }
                                .thenByDescending { it.baseVolume }
                        )
                        .take(90)

                    val dailySemaphore = Semaphore(8)
                    candidates.map { baseItem ->
                        async {
                            dailySemaphore.withPermit {
                                val candles = runCatching {
                                    TsetmcJsonParser.parseDailyHistory(api.getDailyHistory(baseItem.insCode, 4).string())
                                }.getOrDefault(emptyList())
                                hydrateRawItemFromCandles(baseItem, candles)
                            }
                        }
                    }.awaitAll().filterNotNull().let { ingest(it, overwrite = true) }
                } else {
                    val flagshipSemaphore = Semaphore(5)
                    flagshipRoster
                        .filter { meta ->
                            val cur = mergedMap[meta.insCode]
                            cur == null || !isActiveRawItem(cur)
                        }
                        .map { meta ->
                            async {
                                flagshipSemaphore.withPermit {
                                    fetchSingleLiveRawItem(
                                        insCode = meta.insCode,
                                        fallbackMeta = meta,
                                        includeOrderBook = false,
                                        cachedInfo = cachedInfoMap[meta.insCode]
                                    )
                                }
                            }
                        }.awaitAll().filterNotNull().let { ingest(it) }

                    val alreadyHave = mergedMap.keys.toHashSet()
                    val extraFromCached = cachedInfoMap.values
                        .asSequence()
                        .filter { it.insCode !in alreadyHave }
                        .sortedByDescending {
                            val f = baseFlows[it.insCode]
                            if (f != null && hasClientFlowActivity(f)) (f.buyIndividualVolume + f.buyLegalVolume) * 1000L else it.baseVolume
                        }
                        .map { it.insCode }
                        .take(40)
                        .toList()
                    val extraFromFlows = if (extraFromCached.size < 40) {
                        baseFlows.entries
                            .asSequence()
                            .filter { it.key !in alreadyHave && it.key !in extraFromCached && hasClientFlowActivity(it.value) }
                            .sortedByDescending { it.value.buyIndividualVolume + it.value.buyLegalVolume }
                            .map { it.key }
                            .take(40 - extraFromCached.size)
                            .toList()
                    } else emptyList()

                    val extraSemaphore = Semaphore(6)
                    (extraFromCached + extraFromFlows).map { insCode ->
                        async {
                            extraSemaphore.withPermit {
                                val cachedInfo = cachedInfoMap[insCode]
                                if (cachedInfo != null) {
                                    val candles = runCatching {
                                        TsetmcJsonParser.parseDailyHistory(api.getDailyHistory(insCode, 4).string())
                                    }.getOrDefault(emptyList())
                                    hydrateRawItemFromCachedAndCandles(cachedInfo, candles)
                                } else {
                                    fetchSingleLiveRawItem(
                                        insCode = insCode,
                                        fallbackMeta = null,
                                        includeOrderBook = false,
                                        cachedInfo = null
                                    )
                                }
                            }
                        }
                    }.awaitAll().filterNotNull().let { ingest(it) }
                }
            }
        }

        if (mergedMap.isEmpty()) {
            val reason = lastDiagnosticError.get() ?: "پاسخی از آینه‌های TSETMC دریافت نشد"
            throw IllegalStateException("اتصال به بورس برقرار نشد: $reason")
        }

        liveMarketCache.clear()
        liveMarketCache.putAll(mergedMap)

        val activeItems = mergedMap.values.filter { isActiveRawItem(it) || hasEffectivePriceChange(it) }
        val hasActiveFlows = activeItems.count { item ->
            hasClientFlowActivity(baseFlows[item.insCode])
        } > 3
        if (!hasActiveFlows && activeItems.isNotEmpty() && remainingBudgetMs() >= 1_200L) {
            withTimeoutOrNull(minOf(3_500L, remainingBudgetMs())) {
                val histSemaphore = Semaphore(4)
                activeItems
                    .sortedByDescending { it.valueRial }
                    .take(20)
                    .map { item ->
                        async {
                            histSemaphore.withPermit {
                                val latestFlow = runCatching {
                                    TsetmcJsonParser.parseLatestClientTypeFromHistory(api.getClientTypeHistory(item.insCode).string())
                                }.getOrNull()
                                item.insCode to latestFlow
                            }
                        }
                    }.awaitAll().forEach { (code, flow) ->
                        if (flow != null) baseFlows[code] = flow
                    }
            }
        }
        val flows: Map<String, ClientTypeFlow> = baseFlows

        val rawOverview = TsetmcJsonParser.parseMarketOverview(
            bourseJson = withTimeoutOrNull(1_200L) { bourseOvDeferred.await().getOrNull() },
            farabourseJson = withTimeoutOrNull(1_200L) { faraOvDeferred.await().getOrNull() },
            indexesJson = withTimeoutOrNull(1_200L) { indexesDeferred.await().getOrNull() }
        )
        val mergedItems = mergedMap.values.toList()
        val fallbackTrades = if (rawOverview.totalTrades > 0L) rawOverview.totalTrades else mergedItems.sumOf { it.tradeCount.toLong() }
        val fallbackVol = if (rawOverview.totalVolume > 0L) rawOverview.totalVolume else mergedItems.sumOf { it.volume }
        val fallbackVal = if (rawOverview.totalValueRial > 0L) rawOverview.totalValueRial else mergedItems.sumOf { it.valueRial }
        val fallbackTime = if (rawOverview.lastUpdateTime != "--:--") rawOverview.lastUpdateTime
        else mergedItems.firstOrNull { it.lastUpdateTime.isNotBlank() }?.lastUpdateTime ?: "--:--"
        val fallbackDate = if (rawOverview.lastDateLabel.isNotBlank()) rawOverview.lastDateLabel
        else mergedItems.firstOrNull { it.lastUpdateDate.isNotBlank() }?.lastUpdateDate ?: ""

        val overview = rawOverview.copy(
            totalTrades = fallbackTrades,
            totalVolume = fallbackVol,
            totalValueRial = fallbackVal,
            lastUpdateTime = fallbackTime,
            lastDateLabel = fallbackDate
        )

        LiveFetchPayload(mergedItems, flows, overview, deltaApplied.get())
    }

    suspend fun searchLiveSymbol(query: String): List<StockSnapshot> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()
        val searchJson = runCatching { api.searchInstruments(trimmed).string() }.getOrNull()
            ?: return@withContext emptyList()
        val matches = TsetmcJsonParser.parseInstrumentSearch(searchJson).take(6)

        coroutineScope {
            val semaphore = Semaphore(3)
            matches.map { (insCode, sym) ->
                async {
                    semaphore.withPermit {
                        val fallbackMeta = FlagshipMeta(insCode, sym, sym, "بازار سهام", MarketBoard.BOURSE)
                        val cached = runCatching { cacheDao?.getSymbolInfo(insCode) }.getOrNull()
                        val raw = fetchSingleLiveRawItem(
                            insCode = insCode,
                            fallbackMeta = fallbackMeta,
                            includeOrderBook = true,
                            cachedInfo = cached
                        ) ?: return@withPermit null
                        val rawFlow = runCatching {
                            TsetmcJsonParser.parseSingleClientType(api.getSymbolClientType(insCode).string())
                        }.getOrNull() ?: ClientTypeFlow()
                        val flow = enrichClientFlowValues(rawFlow, raw)
                        val spark = updateSparkline(
                            raw.insCode,
                            raw.yesterdayPrice.toDouble(),
                            raw.closingPrice.toDouble(),
                            raw.lastPrice.toDouble()
                        )
                        SignalAndRadarEngine.buildSnapshot(
                            raw = raw,
                            flow = flow,
                            sparkline = spark,
                            avgVolume30 = cached?.avgVolume30 ?: 0L,
                            previousOrderBook = previousOrderBooks[raw.insCode] ?: emptyList()
                        )
                    }
                }
            }.awaitAll().filterNotNull()
        }
    }

    suspend fun fetchSnapshotsForInsCodes(insCodes: List<String>): List<StockSnapshot> = withContext(Dispatchers.IO) {
        if (insCodes.isEmpty()) return@withContext emptyList()
        coroutineScope {
            val semaphore = Semaphore(3)
            insCodes.map { insCode ->
                async {
                    semaphore.withPermit {
                        val cached = runCatching { cacheDao?.getSymbolInfo(insCode) }.getOrNull()
                        val fallback = flagshipRoster.firstOrNull { it.insCode == insCode }
                            ?: cached?.let { FlagshipMeta(it.insCode, it.symbol, it.name, it.sectorName, MarketBoard.BOURSE) }
                        val raw = fetchSingleLiveRawItem(insCode, fallback, includeOrderBook = true, cachedInfo = cached)
                            ?: return@withPermit null
                        val rawFlow = runCatching {
                            TsetmcJsonParser.parseSingleClientType(api.getSymbolClientType(insCode).string())
                        }.getOrNull() ?: ClientTypeFlow()
                        val flow = enrichClientFlowValues(rawFlow, raw)
                        val spark = updateSparkline(raw.insCode, raw.yesterdayPrice.toDouble(), raw.closingPrice.toDouble(), raw.lastPrice.toDouble())
                        val nowTs = System.currentTimeMillis()
                        val snap = SignalAndRadarEngine.buildSnapshot(
                            raw = raw,
                            flow = flow,
                            sparkline = spark,
                            avgVolume30 = cached?.avgVolume30 ?: 0L,
                            previousOrderBook = previousOrderBooks[insCode] ?: emptyList(),
                            nowMillis = nowTs,
                            recentTapeSamples = recentTapeHistory[insCode].orEmpty()
                        )
                        if (raw.orderBook.isNotEmpty()) previousOrderBooks[insCode] = raw.orderBook
                        recordTapeSample(insCode, nowTs, flow.netIndividualMoneyRial, raw.orderBook, snap.isBuyQueue, snap.isSellQueue)
                        snap
                    }
                }
            }.awaitAll().filterNotNull()
        }
    }

    private suspend fun fetchSingleLiveRawItem(
        insCode: String,
        fallbackMeta: FlagshipMeta? = null,
        includeOrderBook: Boolean = true,
        cachedInfo: CachedSymbolInfoEntity? = null
    ): RawMarketItem? = coroutineScope {
        val useCachedInfo = cachedInfo != null && (System.currentTimeMillis() - cachedInfo.updatedAtMillis) < 21_600_000L
        val priceDef = async {
            runCatching { TsetmcJsonParser.parseClosingPriceInfo(api.getClosingPriceInfo(insCode).string()) }.getOrNull()
        }
        val infoDef = if (useCachedInfo) null else async {
            runCatching { TsetmcJsonParser.parseInstrumentInfo(api.getInstrumentInfo(insCode).string()) }.getOrNull()
        }
        val dailyDef = async {
            runCatching { TsetmcJsonParser.parseDailyHistory(api.getDailyHistory(insCode, 10).string()) }.getOrDefault(emptyList())
        }
        val limitsDef = if (includeOrderBook) {
            async {
                runCatching { TsetmcJsonParser.parseBestLimits(api.getBestLimits(insCode).string()) }.getOrDefault(emptyList())
            }
        } else null

        val price = priceDef.await()
        val info = infoDef?.await()
        val daily = dailyDef.await()
        val lastActiveIdx = daily.indexOfLast { it.volume > 0L || it.tradeCount > 0 }.let {
            if (it >= 0) it else daily.lastIndex
        }
        val latestCandle = daily.getOrNull(lastActiveIdx)
        val prevCandle = if (lastActiveIdx >= 1) daily.getOrNull(lastActiveIdx - 1) else null
        val isPriceZeroReset = price == null || (price.volume == 0L && price.tradeCount == 0 && price.valueRial == 0L)

        val last = if (isPriceZeroReset && latestCandle != null && latestCandle.last > 0.0) {
            latestCandle.last.toLong()
        } else {
            price?.lastPrice?.takeIf { it > 0L }
                ?: latestCandle?.last?.toLong()?.takeIf { it > 0L }
                ?: return@coroutineScope null
        }
        val closing = if (isPriceZeroReset && latestCandle != null && latestCandle.close > 0.0) {
            latestCandle.close.toLong()
        } else {
            price?.closingPrice?.takeIf { it > 0L }
                ?: latestCandle?.close?.toLong()?.takeIf { it > 0L }
                ?: last
        }
        val yesterday = if (isPriceZeroReset && prevCandle != null && prevCandle.close > 0.0) {
            prevCandle.close.toLong()
        } else {
            price?.yesterdayPrice?.takeIf { it > 0L }
                ?: prevCandle?.close?.toLong()?.takeIf { it > 0L }
                ?: closing
        }
        val open = if (isPriceZeroReset && latestCandle != null && latestCandle.open > 0.0) {
            latestCandle.open.toLong()
        } else {
            price?.openPrice?.takeIf { it > 0L } ?: latestCandle?.open?.toLong() ?: last
        }
        val minP = if (isPriceZeroReset && latestCandle != null && latestCandle.low > 0.0) {
            latestCandle.low.toLong()
        } else {
            price?.minPrice?.takeIf { it > 0L } ?: latestCandle?.low?.toLong() ?: last
        }
        val maxP = if (isPriceZeroReset && latestCandle != null && latestCandle.high > 0.0) {
            latestCandle.high.toLong()
        } else {
            price?.maxPrice?.takeIf { it > 0L } ?: latestCandle?.high?.toLong() ?: last
        }
        val vol = price?.volume?.takeIf { it > 0L } ?: latestCandle?.volume ?: 0L
        val valRial = price?.valueRial?.takeIf { it > 0L } ?: latestCandle?.value ?: 0L
        val trades = price?.tradeCount?.takeIf { it > 0 } ?: latestCandle?.tradeCount ?: 0

        val symbol = info?.symbol?.ifBlank { fallbackMeta?.symbol.orEmpty() }
            ?: cachedInfo?.symbol?.ifBlank { fallbackMeta?.symbol.orEmpty() }
            ?: fallbackMeta?.symbol
            ?: return@coroutineScope null
        val name = info?.name?.ifBlank { fallbackMeta?.name.orEmpty() }
            ?: cachedInfo?.name?.ifBlank { fallbackMeta?.name.orEmpty() }
            ?: fallbackMeta?.name
            ?: symbol
        val sector = info?.sectorName?.ifBlank { fallbackMeta?.sector.orEmpty() }
            ?: cachedInfo?.sectorName?.ifBlank { fallbackMeta?.sector.orEmpty() }
            ?: fallbackMeta?.sector
            ?: "بازار سهام"
        val board = info?.board
            ?: cachedInfo?.boardName?.let { runCatching { MarketBoard.valueOf(it) }.getOrNull() }
            ?: fallbackMeta?.board
            ?: MarketBoard.BOURSE
        val resolvedEps = info?.eps ?: cachedInfo?.eps
        val computedPe = if (resolvedEps != null && resolvedEps > 0 && closing > 0) {
            closing.toDouble() / resolvedEps
        } else null

        val dateInt = if (isPriceZeroReset && latestCandle != null && latestCandle.dateInt > 0) {
            latestCandle.dateInt
        } else {
            price?.dateInt?.takeIf { it > 0 } ?: latestCandle?.dateInt ?: 0
        }
        val timeInt = price?.timeInt ?: 0

        RawMarketItem(
            insCode = insCode,
            isin = info?.isin ?: cachedInfo?.isin.orEmpty(),
            symbol = symbol,
            name = name,
            sectorName = sector,
            board = board,
            openPrice = open,
            lastPrice = last,
            closingPrice = closing,
            yesterdayPrice = yesterday,
            minPrice = minP,
            maxPrice = maxP,
            tradeCount = trades,
            volume = vol,
            valueRial = valRial,
            baseVolume = info?.baseVolume ?: cachedInfo?.baseVolume ?: 0L,
            eps = resolvedEps,
            pe = computedPe,
            sectorPe = info?.sectorPe ?: cachedInfo?.sectorPe,
            totalShares = info?.totalShares ?: cachedInfo?.totalShares ?: 0L,
            lastUpdateDate = if (dateInt > 0) TsetmcJsonParser.formatDateInt(dateInt) else "",
            lastUpdateTime = if (timeInt > 0) TsetmcJsonParser.formatTimeInt(timeInt) else "",
            minAllowedPrice = info?.minAllowedPrice ?: cachedInfo?.minAllowedPrice ?: 0L,
            maxAllowedPrice = info?.maxAllowedPrice ?: cachedInfo?.maxAllowedPrice ?: 0L,
            orderBook = limitsDef?.await() ?: emptyList()
        )
    }

    private fun hydrateRawItemFromCandles(
        base: RawMarketItem,
        daily: List<DailyCandle>
    ): RawMarketItem? {
        if (daily.isEmpty()) return null
        val lastActiveIdx = daily.indexOfLast { it.volume > 0L || it.tradeCount > 0 }.let {
            if (it >= 0) it else daily.lastIndex
        }
        val latest = daily.getOrNull(lastActiveIdx) ?: return null
        val prev = if (lastActiveIdx >= 1) daily.getOrNull(lastActiveIdx - 1) else null
        val last = latest.last.toLong().takeIf { it > 0L } ?: latest.close.toLong().takeIf { it > 0L } ?: return null
        val closing = latest.close.toLong().takeIf { it > 0L } ?: last
        val rawPrevClose = prev?.close?.toLong()?.takeIf { it > 0L } ?: base.yesterdayPrice.takeIf { it > 0L } ?: closing
        val yesterday = com.example.model.PriceChangeSanity.repairYesterdayPriceIfCorrupted(
            rawYesterday = rawPrevClose,
            lastPrice = last,
            closingPrice = closing,
            minAllowedPrice = base.minAllowedPrice,
            maxAllowedPrice = base.maxAllowedPrice,
            board = base.board
        )
        val updatedPe = if (base.eps != null && base.eps > 0.0 && closing > 0L) closing.toDouble() / base.eps else base.pe
        return base.copy(
            openPrice = latest.open.toLong().takeIf { it > 0L } ?: last,
            lastPrice = last,
            closingPrice = closing,
            yesterdayPrice = yesterday,
            minPrice = latest.low.toLong().takeIf { it > 0L } ?: last,
            maxPrice = latest.high.toLong().takeIf { it > 0L } ?: last,
            volume = latest.volume.takeIf { it > 0L } ?: base.volume,
            valueRial = latest.value.takeIf { it > 0L } ?: base.valueRial,
            tradeCount = latest.tradeCount.takeIf { it > 0 } ?: base.tradeCount,
            pe = updatedPe,
            lastUpdateDate = if (latest.dateInt > 0) TsetmcJsonParser.formatDateInt(latest.dateInt) else base.lastUpdateDate
        )
    }

    private fun hydrateRawItemFromCachedAndCandles(
        info: CachedSymbolInfoEntity,
        daily: List<DailyCandle>
    ): RawMarketItem? {
        val board = runCatching { MarketBoard.valueOf(info.boardName) }.getOrDefault(MarketBoard.BOURSE)
        val placeholder = RawMarketItem(
            insCode = info.insCode,
            isin = info.isin,
            symbol = info.symbol,
            name = info.name,
            sectorName = info.sectorName,
            board = board,
            openPrice = 0L,
            lastPrice = 0L,
            closingPrice = 0L,
            yesterdayPrice = 0L,
            minPrice = 0L,
            maxPrice = 0L,
            tradeCount = 0,
            volume = 0L,
            valueRial = 0L,
            baseVolume = info.baseVolume,
            eps = info.eps,
            pe = null,
            sectorPe = info.sectorPe,
            totalShares = info.totalShares,
            minAllowedPrice = info.minAllowedPrice,
            maxAllowedPrice = info.maxAllowedPrice,
            orderBook = emptyList()
        )
        return hydrateRawItemFromCandles(placeholder, daily)
    }

    suspend fun fetchSymbolFullAnalysis(
        snapshot: StockSnapshot,
        useSandbox: Boolean
    ): StockFullAnalysis = withContext(Dispatchers.IO) {
        if (useSandbox) {
            val candles = OfflineSandboxMarketProvider.buildHistoricalCandles(snapshot.insCode, snapshot.lastPrice)
            val sandboxBenchmark = buildSandboxBenchmarkCandles()
            val sandboxIntraday = OfflineSandboxMarketProvider.buildSandboxIntradayFlowSeries(
                insCode = snapshot.insCode,
                currentLast = snapshot.lastPrice,
                currentBuyerPower = snapshot.clientFlow.buyerPowerRatio,
                currentNetMoneyMT = snapshot.clientFlow.netIndividualMoneyRial / 10_000_000.0
            )
            return@withContext SignalAndRadarEngine.evaluateFullAnalysis(
                snapshot = snapshot,
                candles = candles,
                isLiveDetailFetched = false,
                multiDayFlow = null,
                codalNotices = listOf(
                    CodalNotice(
                        title = "آگهی دعوت به مجمع عمومی عادی سالیانه و پیشنهاد تقسیم سود نقدی ۸۵۰ ریال (نمونه آفلاین)",
                        publishDateTime = "۱۴۰۳/۰۹/۱۲",
                        category = "کدال (آفلاین)",
                        isHighImpact = true,
                        url = "https://codal.ir",
                        isAssemblyOrCapitalEvent = true
                    )
                ),
                benchmarkCandles = sandboxBenchmark,
                marketRegime = latestMarketRegime
            ).copy(intradayFlowSeries = sandboxIntraday)
        }

        coroutineScope {
            val cachedCandles = runCatching {
                cacheDao?.getCandlesForSymbol(snapshot.insCode)?.map { it.toDomain() }.orEmpty()
            }.getOrDefault(emptyList())
            val cachedInfo = runCatching { cacheDao?.getSymbolInfo(snapshot.insCode) }.getOrNull()
            val cacheFresh = cachedCandles.size >= 30 && cachedInfo != null &&
                (System.currentTimeMillis() - cachedInfo.updatedAtMillis) < 14_400_000L

            val livePriceDeferred = async {
                runCatching {
                    TsetmcJsonParser.parseClosingPriceInfo(api.getClosingPriceInfo(snapshot.insCode).string())
                }.getOrNull()
            }
            val instInfoDeferred = async {
                runCatching {
                    TsetmcJsonParser.parseInstrumentInfo(api.getInstrumentInfo(snapshot.insCode).string())
                }.getOrNull()
            }
            val historyDeferred = if (cacheFresh) null else async {
                runCatching {
                    val json = api.getDailyHistory(snapshot.insCode, 120).string()
                    TsetmcJsonParser.parseDailyHistory(json)
                }.getOrDefault(emptyList())
            }
            val limitsDeferred = async {
                runCatching {
                    val json = api.getBestLimits(snapshot.insCode).string()
                    TsetmcJsonParser.parseBestLimits(json)
                }.getOrDefault(emptyList())
            }
            val clientDeferred = async {
                runCatching {
                    val json = api.getSymbolClientType(snapshot.insCode).string()
                    TsetmcJsonParser.parseSingleClientType(json)
                }.getOrNull()
            }
            val clientHistDeferred = async {
                runCatching {
                    val json = api.getClientTypeHistory(snapshot.insCode).string()
                    TsetmcJsonParser.parseClientTypeHistory(json)
                }.getOrNull()
            }
            val shareChangeDeferred = async {
                runCatching {
                    val json = api.getInstrumentShareChange(snapshot.insCode).string()
                    TsetmcJsonParser.parseShareChanges(json)
                }.getOrDefault(emptyList())
            }
            val supervisorMsgDeferred = async {
                runCatching {
                    val json = api.getSymbolMessages(snapshot.insCode).string()
                    TsetmcJsonParser.parseSupervisorMessages(json)
                }.getOrDefault(emptyList())
            }
            val codalDeferred = async {
                runCatching {
                    val encoded = URLEncoder.encode(snapshot.symbol, "UTF-8")
                    val url = "https://search.codal.ir/api/search/v2/q?&Symbol=$encoded&PageNumber=1"
                    TsetmcJsonParser.parseCodalSearch(api.getCodalSearchUrl(url).string())
                }.getOrDefault(emptyList())
            }
            val etfSingleDeferred = if (snapshot.board == MarketBoard.ETF) {
                async {
                    runCatching {
                        ProMarketFeedParser.parseSingleEtfNav(api.getEtfByInsCode(snapshot.insCode).string())
                    }.getOrNull()
                }
            } else null

            val livePrice = livePriceDeferred.await()
            val instInfo = instInfoDeferred.await()
            val fetchedHistory = historyDeferred?.await().orEmpty()
            val candles = (if (fetchedHistory.isNotEmpty()) fetchedHistory else cachedCandles).toMutableList()
            val limits = limitsDeferred.await()
            val liveClient = clientDeferred.await()
            val multiDayFlow = clientHistDeferred.await()
            val shareChanges = shareChangeDeferred.await()
            val notices = (codalDeferred.await() + supervisorMsgDeferred.await()).take(10)
            val etfInfo = etfSingleDeferred?.await()

            val updatedLast = livePrice?.lastPrice ?: snapshot.lastPrice
            val updatedClosing = livePrice?.closingPrice ?: snapshot.closingPrice
            val updatedEps = instInfo?.eps ?: snapshot.eps
            val updatedPe = if (updatedEps != null && updatedEps > 0 && updatedClosing > 0) {
                updatedClosing.toDouble() / updatedEps
            } else snapshot.pe
            val resolvedCancelNav = etfInfo?.cancelNav ?: snapshot.etfCancelNav
            val resolvedBubblePct = if (resolvedCancelNav != null && resolvedCancelNav > 0L) {
                OptionsAndEtfAnalyzer.computeEtfBubblePct(updatedLast, resolvedCancelNav)
            } else snapshot.etfNavBubblePct

            if (livePrice != null && livePrice.dateInt > 0 && (candles.isEmpty() || candles.last().dateInt < livePrice.dateInt)) {
                candles.add(
                    DailyCandle(
                        dateInt = livePrice.dateInt,
                        dateLabel = TsetmcJsonParser.formatDateInt(livePrice.dateInt),
                        open = livePrice.openPrice.toDouble(),
                        high = livePrice.maxPrice.toDouble(),
                        low = livePrice.minPrice.toDouble(),
                        close = livePrice.closingPrice.toDouble(),
                        last = livePrice.lastPrice.toDouble(),
                        volume = livePrice.volume,
                        value = livePrice.valueRial,
                        tradeCount = livePrice.tradeCount
                    )
                )
            } else if (candles.isEmpty()) {
                candles.add(
                    DailyCandle(
                        dateInt = 0,
                        dateLabel = "امروز",
                        open = snapshot.openPrice.toDouble(),
                        high = snapshot.maxPrice.toDouble(),
                        low = snapshot.minPrice.toDouble(),
                        close = snapshot.closingPrice.toDouble(),
                        last = snapshot.lastPrice.toDouble(),
                        volume = snapshot.volume,
                        value = snapshot.valueRial,
                        tradeCount = snapshot.tradeCount
                    )
                )
            }

            val avgVol30 = candles.takeLast(30).map { it.volume }.let { vols ->
                if (vols.isNotEmpty()) vols.average().toLong() else snapshot.avgVolume30
            }

            // Persist fresh candles & avgVolume30 into Room cache
            runCatching {
                if (cacheDao != null && candles.size >= 10) {
                    val now = System.currentTimeMillis()
                    cacheDao.upsertCandles(
                        candles.filter { it.dateInt > 0 }.map { CachedCandleEntity.fromDomain(snapshot.insCode, it) }
                    )
                    cacheDao.upsertSymbolInfo(
                        CachedSymbolInfoEntity(
                            insCode = snapshot.insCode,
                            isin = instInfo?.isin ?: snapshot.isin,
                            symbol = snapshot.symbol,
                            name = snapshot.name,
                            sectorName = instInfo?.sectorName?.ifBlank { snapshot.sectorName } ?: snapshot.sectorName,
                            boardName = (instInfo?.board ?: snapshot.board).name,
                            baseVolume = instInfo?.baseVolume?.takeIf { it > 0 } ?: snapshot.baseVolume,
                            totalShares = instInfo?.totalShares?.takeIf { it > 0 } ?: snapshot.totalShares,
                            eps = updatedEps,
                            sectorPe = instInfo?.sectorPe ?: snapshot.sectorPe,
                            minAllowedPrice = instInfo?.minAllowedPrice?.takeIf { it > 0 } ?: snapshot.minAllowedPrice,
                            maxAllowedPrice = instInfo?.maxAllowedPrice?.takeIf { it > 0 } ?: snapshot.maxAllowedPrice,
                            avgVolume30 = avgVol30,
                            updatedAtMillis = now
                        )
                    )
                }
            }

            val useLivePrice = livePrice != null && (livePrice.volume > 0L || snapshot.volume == 0L)
            val resolvedVol = if (useLivePrice && livePrice != null) livePrice.volume else snapshot.volume
            val resolvedVal = if (useLivePrice && livePrice != null) livePrice.valueRial else snapshot.valueRial
            val resolvedClosing = if (useLivePrice && livePrice != null) livePrice.closingPrice else snapshot.closingPrice
            val resolvedLast = if (useLivePrice && livePrice != null) livePrice.lastPrice else snapshot.lastPrice
            val resolvedYesterday = if (useLivePrice && livePrice != null) livePrice.yesterdayPrice else snapshot.yesterdayPrice
            val liveClientHasActivity = liveClient != null && (
                liveClient.buyIndividualVolume > 0L ||
                    liveClient.sellIndividualVolume > 0L ||
                    liveClient.buyIndividualValue > 0L ||
                    liveClient.sellIndividualValue > 0L
                )
            val resolvedFlow = if (liveClientHasActivity && liveClient != null) {
                enrichClientFlowValues(
                    flow = liveClient,
                    volume = resolvedVol,
                    valueRial = resolvedVal,
                    closingPrice = resolvedClosing,
                    lastPrice = resolvedLast,
                    yesterdayPrice = resolvedYesterday
                )
            } else {
                snapshot.clientFlow
            }

            val updatedSnapshot = snapshot.copy(
                openPrice = if (useLivePrice && livePrice != null) livePrice.openPrice else snapshot.openPrice,
                lastPrice = resolvedLast,
                closingPrice = resolvedClosing,
                yesterdayPrice = resolvedYesterday,
                minPrice = if (useLivePrice && livePrice != null) livePrice.minPrice else snapshot.minPrice,
                maxPrice = if (useLivePrice && livePrice != null) livePrice.maxPrice else snapshot.maxPrice,
                tradeCount = if (useLivePrice && livePrice != null) livePrice.tradeCount else snapshot.tradeCount,
                volume = resolvedVol,
                valueRial = resolvedVal,
                baseVolume = instInfo?.baseVolume?.takeIf { it > 0 } ?: snapshot.baseVolume,
                eps = updatedEps,
                pe = updatedPe,
                sectorPe = instInfo?.sectorPe ?: snapshot.sectorPe,
                totalShares = instInfo?.totalShares?.takeIf { it > 0 } ?: snapshot.totalShares,
                sectorName = instInfo?.sectorName?.ifBlank { snapshot.sectorName } ?: snapshot.sectorName,
                lastUpdateDate = if (useLivePrice && livePrice != null && livePrice.dateInt > 0) TsetmcJsonParser.formatDateInt(livePrice.dateInt) else snapshot.lastUpdateDate,
                lastUpdateTime = if (useLivePrice && livePrice != null && livePrice.timeInt > 0) TsetmcJsonParser.formatTimeInt(livePrice.timeInt) else snapshot.lastUpdateTime,
                minAllowedPrice = instInfo?.minAllowedPrice?.takeIf { it > 0 } ?: snapshot.minAllowedPrice,
                maxAllowedPrice = instInfo?.maxAllowedPrice?.takeIf { it > 0 } ?: snapshot.maxAllowedPrice,
                orderBook = if (limits.isNotEmpty()) limits else snapshot.orderBook,
                clientFlow = resolvedFlow,
                avgVolume30 = avgVol30,
                etfCancelNav = resolvedCancelNav,
                etfNavBubblePct = resolvedBubblePct
            )

            val todayDateInt = MarketClock.currentTehranDateInt()
            val storedIntraday = runCatching {
                cacheDao?.getIntradayFlowsForSymbol(snapshot.insCode, todayDateInt).orEmpty()
            }.getOrDefault(emptyList())
            val (nowBucketInt, nowBucketLabel) = MarketClock.currentTehranIntradayBucket()
            val intradayPoints = storedIntraday.map { e ->
                IntradayFlowPoint(
                    timeLabel = e.timeLabel,
                    buyerPowerRatio = e.buyerPowerRatio,
                    netIndividualMoneyMT = e.netIndividualMoneyRial / 10_000_000.0,
                    buyerPerCapitaMT = e.buyerPerCapitaRial / 10_000_000.0,
                    sellerPerCapitaMT = e.sellerPerCapitaRial / 10_000_000.0,
                    lastPrice = e.lastPrice
                )
            }.toMutableList()
            if (storedIntraday.none { it.timeInt == nowBucketInt }) {
                intradayPoints.add(
                    IntradayFlowPoint(
                        timeLabel = nowBucketLabel,
                        buyerPowerRatio = updatedSnapshot.clientFlow.buyerPowerRatio,
                        netIndividualMoneyMT = updatedSnapshot.clientFlow.netIndividualMoneyRial / 10_000_000.0,
                        buyerPerCapitaMT = updatedSnapshot.clientFlow.buyerPerCapitaRial / 10_000_000.0,
                        sellerPerCapitaMT = updatedSnapshot.clientFlow.sellerPerCapitaRial / 10_000_000.0,
                        lastPrice = updatedSnapshot.lastPrice
                    )
                )
            }

            val benchmarkCandles = buildLiveBenchmarkCandles(snapshot.insCode)
            val liveHistoryAvailable = candles.size >= 15
            SignalAndRadarEngine.evaluateFullAnalysis(
                snapshot = updatedSnapshot,
                candles = candles,
                isLiveDetailFetched = liveHistoryAvailable,
                multiDayFlow = multiDayFlow,
                codalNotices = notices,
                shareChanges = shareChanges,
                benchmarkCandles = benchmarkCandles,
                marketRegime = latestMarketRegime
            ).copy(intradayFlowSeries = intradayPoints)
        }
    }

    private suspend fun buildLiveBenchmarkCandles(excludeInsCode: String): List<DailyCandle> {
        val dao = cacheDao ?: return emptyList()
        val refIds = flagshipRoster.take(5).map { it.insCode }.filter { it != excludeInsCode }
        val seriesList = refIds.mapNotNull { id ->
            runCatching { dao.getCandlesForSymbol(id).map { it.toDomain() } }.getOrNull()
                ?.takeIf { it.size >= 20 }
        }
        return averageCandlesByDate(seriesList)
    }

    private fun buildSandboxBenchmarkCandles(): List<DailyCandle> {
        val refs = listOf(
            OfflineSandboxMarketProvider.buildHistoricalCandles("46348559193224090", 6_500L),
            OfflineSandboxMarketProvider.buildHistoricalCandles("35425587644337450", 8_600L),
            OfflineSandboxMarketProvider.buildHistoricalCandles("7745894403636165", 7_200L)
        )
        return averageCandlesByDate(refs)
    }

    private fun averageCandlesByDate(seriesList: List<List<DailyCandle>>): List<DailyCandle> {
        if (seriesList.isEmpty()) return emptyList()
        if (seriesList.size == 1) return seriesList.first()
        val normalizedSeries = seriesList.map { list ->
            val base = list.firstOrNull()?.close?.takeIf { it > 0.0 } ?: 1.0
            list.map { c -> c.dateInt to (c.close / base) * 1000.0 }
        }
        val byDate = LinkedHashMap<Int, MutableList<Double>>()
        val labelByDate = HashMap<Int, String>()
        seriesList.forEachIndexed { sIdx, list ->
            val norm = normalizedSeries[sIdx]
            list.forEachIndexed { idx, c ->
                labelByDate.putIfAbsent(c.dateInt, c.dateLabel)
                byDate.getOrPut(c.dateInt) { mutableListOf() }.add(norm[idx].second)
            }
        }
        return byDate.entries
            .sortedBy { it.key }
            .filter { it.value.isNotEmpty() }
            .map { (d, vals) ->
                val avg = vals.average()
                DailyCandle(
                    dateInt = d,
                    dateLabel = labelByDate[d].orEmpty(),
                    open = avg,
                    high = avg,
                    low = avg,
                    close = avg,
                    last = avg,
                    volume = 1_000_000L,
                    value = 1_000_000_000L,
                    tradeCount = 100
                )
            }
    }

    private fun loadSandboxFeed(): MarketFeedBundle {
        val (rawItems, flows) = OfflineSandboxMarketProvider.buildRawMarket()
        val baseSnapshots = rawItems.map { raw ->
            val flow = flows[raw.insCode] ?: ClientTypeFlow()
            val candles = OfflineSandboxMarketProvider.buildHistoricalCandles(raw.insCode, raw.lastPrice)
            val spark = candles.takeLast(18).map { it.close }
            val avgVol30 = candles.takeLast(30).map { it.volume }.average().toLong()
            val baseSnap = SignalAndRadarEngine.buildSnapshot(raw, flow, spark, avgVolume30 = avgVol30)
            val full = SignalAndRadarEngine.evaluateFullAnalysis(baseSnap, candles, isLiveDetailFetched = false)
            baseSnap.copy(
                signal = full.signal,
                pumpScore = full.pumpAlert?.probabilityScore ?: baseSnap.pumpScore,
                dumpScore = full.dumpAlert?.probabilityScore ?: baseSnap.dumpScore,
                pumpTriggers = full.pumpAlert?.triggers ?: baseSnap.pumpTriggers,
                dumpTriggers = full.dumpAlert?.triggers ?: baseSnap.dumpTriggers
            )
        }
        val rawSandboxNews = OfflineSandboxMarketProvider.buildSandboxNews()
        val (enrichedStocks, sectorStats) = SignalAndRadarEngine.applySectorRotationEnrichment(baseSnapshots)
        val sandboxNews = MarketNewsParser.enrichAndMatchNews(
            rawSandboxNews,
            enrichedStocks
        )
        val newsStocks = SignalAndRadarEngine.applyNewsAndConvictionEnrichment(enrichedStocks, sandboxNews)
        val etfStocks = OptionsAndEtfAnalyzer.applyEtfNavEnrichment(
            newsStocks,
            OfflineSandboxMarketProvider.buildSandboxEtfNavs()
        )
        val sandboxMacro = OfflineSandboxMarketProvider.buildSandboxMacroTickers()
        val macroStocks = SignalAndRadarEngine.applyMacroBetaEnrichment(etfStocks, sandboxMacro)
        val overview = OfflineSandboxMarketProvider.buildMarketOverview()
        val regime = SignalAndRadarEngine.evaluateMarketRegime(overview, macroStocks)
        latestMarketRegime = regime
        val finalStocks = SignalAndRadarEngine.applyMarketRegimeAdjustment(macroStocks, regime)
        val sandboxOptions = OfflineSandboxMarketProvider.buildSandboxOptions()
        val optionSnaps = sandboxOptions
            .filter { opt -> finalStocks.none { it.insCode == opt.insCode } }
            .map { opt -> optionContractToSnapshot(opt, ClientTypeFlow()) }
        val combinedStocks = (finalStocks + optionSnaps)
        val anomalies = SignalAndRadarEngine.detectPreNewsAnomalies(finalStocks, sandboxNews)
        val ipoOfferings = IpoRadarEngine.detectIpoOfferings(rawSandboxNews, combinedStocks)
        val optionsSummary = OptionsAndEtfAnalyzer.summarizeOptions(sandboxOptions)
        val sentiment = SignalAndRadarEngine.evaluateMarketSentiment(
            overview = overview,
            snapshots = combinedStocks,
            isFallbackSnapshot = true
        )
        return MarketFeedBundle(
            overview = overview,
            stocks = combinedStocks,
            sectors = sectorStats,
            news = sandboxNews,
            preNewsAnomalies = anomalies,
            ipoOfferings = ipoOfferings,
            macroTickers = sandboxMacro,
            optionsSummary = optionsSummary,
            blockTrades = OfflineSandboxMarketProvider.buildSandboxBlockTrades(),
            sourceMode = DataSourceMode.OFFLINE_SANDBOX,
            marketRegime = regime,
            marketSentiment = sentiment
        )
    }

    private fun mergeOptionsFromStocks(
        apiContracts: List<OptionContractItem>,
        stocks: List<StockSnapshot>
    ): List<OptionContractItem> {
        val byCode = LinkedHashMap<String, OptionContractItem>()
        apiContracts.forEach { byCode[it.insCode] = it }
        stocks.filter { it.board == MarketBoard.OPTIONS }.forEach { s ->
            if (s.insCode !in byCode) {
                val isCall = s.symbol.startsWith("ض")
                val premium = if (s.lastPrice > 0L) s.lastPrice else s.yesterdayPrice
                byCode[s.insCode] = OptionContractItem(
                    insCode = s.insCode,
                    symbol = s.symbol,
                    underlyingSymbol = ProMarketFeedParser.inferUnderlyingFromOption(s.symbol),
                    kind = if (isCall) OptionKind.CALL else OptionKind.PUT,
                    strikePrice = 0L,
                    premiumPrice = premium,
                    expiryDate = s.lastUpdateDate.ifBlank { "فعال" },
                    volume = s.volume,
                    valueRial = s.valueRial,
                    openInterest = 0L,
                    impliedLeverage = 3.5
                )
            }
        }
        return byCode.values
            .sortedWith(compareByDescending<OptionContractItem> { it.valueRial }.thenByDescending { it.openInterest }.thenByDescending { it.volume })
    }

    private fun optionContractToSnapshot(
        opt: OptionContractItem,
        flow: ClientTypeFlow
    ): StockSnapshot {
        val price = if (opt.premiumPrice > 0L) opt.premiumPrice else 100L
        val kindFa = if (opt.kind == com.example.model.OptionKind.CALL) "اختیار خرید" else "اختیار فروش"
        val raw = RawMarketItem(
            insCode = opt.insCode,
            isin = "",
            symbol = opt.symbol,
            name = "$kindFa ${opt.underlyingSymbol} اعمال ${opt.strikePrice}",
            sectorName = "اختیار معامله (آپشن)",
            board = MarketBoard.OPTIONS,
            openPrice = price,
            lastPrice = price,
            closingPrice = price,
            yesterdayPrice = price,
            minPrice = price,
            maxPrice = price,
            tradeCount = if (opt.volume > 0L) 20 else 0,
            volume = opt.volume,
            valueRial = opt.valueRial,
            baseVolume = 100_000L,
            eps = null,
            pe = null,
            minAllowedPrice = (price * 0.5).toLong().coerceAtLeast(1L),
            maxAllowedPrice = (price * 1.5).toLong().coerceAtLeast(price + 1L),
            orderBook = emptyList(),
            lastUpdateDate = opt.expiryDate
        )
        return SignalAndRadarEngine.buildSnapshot(
            raw = raw,
            flow = flow,
            sparkline = listOf(price.toDouble(), price.toDouble())
        )
    }

    private fun updateSparkline(
        insCode: String,
        yesterday: Double,
        closing: Double,
        last: Double
    ): List<Double> {
        val list = cachedSparklines.getOrPut(insCode) {
            mutableListOf(yesterday, (yesterday + closing) / 2.0, closing)
        }
        if (list.lastOrNull() != last) {
            list.add(last)
            if (list.size > 24) list.removeAt(0)
        }
        return list.toList()
    }

    private fun recordTapeSample(
        insCode: String,
        nowMillis: Long,
        netIndividualMoneyRial: Long,
        orderBook: List<OrderBookLevel>,
        isBuyQueue: Boolean,
        isSellQueue: Boolean
    ) {
        val sample = IntradayTapeSample(
            timestampMillis = nowMillis,
            netIndividualMoneyRial = netIndividualMoneyRial,
            topBidVolume = orderBook.firstOrNull()?.bidVolume ?: 0L,
            topAskVolume = orderBook.firstOrNull()?.askVolume ?: 0L,
            isBuyQueue = isBuyQueue,
            isSellQueue = isSellQueue
        )
        val updated = (recentTapeHistory[insCode].orEmpty() + sample)
            .filter { nowMillis - it.timestampMillis <= 1_200_000L }
            .takeLast(6)
        recentTapeHistory[insCode] = updated
    }
}

