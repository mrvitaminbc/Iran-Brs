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
import com.example.domain.MarketClock
import com.example.domain.OptionsAndEtfAnalyzer
import com.example.domain.SignalAndRadarEngine
import com.example.model.BlockTradeItem
import com.example.model.ClientTypeFlow
import com.example.model.CodalNotice
import com.example.model.DailyCandle
import com.example.model.EtfNavInfo
import com.example.model.IntradayFlowPoint
import com.example.model.MacroTicker
import com.example.model.MarketBoard
import com.example.model.MarketNewsItem
import com.example.model.MarketOverview
import com.example.model.MultiDayFlowSummary
import com.example.model.NewsSourceKind
import com.example.model.OptionContractItem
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
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

enum class DataSourceMode {
    LIVE_TSETMC,
    OFFLINE_SANDBOX
}

data class MarketFeedBundle(
    val overview: MarketOverview,
    val stocks: List<StockSnapshot>,
    val sectors: List<SectorRotationStat> = emptyList(),
    val news: List<MarketNewsItem> = emptyList(),
    val preNewsAnomalies: List<PreNewsAnomaly> = emptyList(),
    val macroTickers: List<MacroTicker> = emptyList(),
    val optionsSummary: OptionsMarketSummary = OptionsAndEtfAnalyzer.summarizeOptions(emptyList()),
    val blockTrades: List<BlockTradeItem> = emptyList(),
    val sourceMode: DataSourceMode,
    val isDeltaUpdate: Boolean = false
)

private data class FlagshipMeta(
    val insCode: String,
    val symbol: String,
    val name: String,
    val sector: String,
    val board: MarketBoard
)

class MarketRepository(
    private val api: TsetmcApiService = TsetmcApiService.create(),
    private val cacheDao: MarketCacheDao? = null
) {
    private val cachedSparklines = HashMap<String, MutableList<Double>>()
    private val liveMarketCache = ConcurrentHashMap<String, RawMarketItem>()
    private val previousOrderBooks = ConcurrentHashMap<String, List<OrderBookLevel>>()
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

        val snapshots = cachedStocks.map { e ->
            val board = runCatching { MarketBoard.valueOf(e.boardName) }.getOrDefault(MarketBoard.BOURSE)
            val sigType = runCatching { SignalType.valueOf(e.signalTypeName) }.getOrDefault(SignalType.NEUTRAL)
            val flow = ClientTypeFlow(
                buyIndividualValue = if (e.netIndividualMoneyRial >= 0L) e.netIndividualMoneyRial else 0L,
                sellIndividualValue = if (e.netIndividualMoneyRial < 0L) -e.netIndividualMoneyRial else 0L
            )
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
                    reasons = listOf("نمایش فوری از حافظه محلی در حال بروزرسانی لحظه‌ای..."),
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
        MarketFeedBundle(
            overview = MarketOverview(
                totalIndex = cachedOverview.totalIndex,
                totalIndexChange = cachedOverview.totalIndexChange,
                totalIndexChangePct = cachedOverview.totalIndexChangePct,
                equalWeightedIndex = cachedOverview.equalWeightedIndex,
                equalWeightedChange = cachedOverview.equalWeightedChange,
                equalWeightedChangePct = cachedOverview.equalWeightedChangePct,
                totalTrades = cachedOverview.totalTrades,
                totalVolume = cachedOverview.totalVolume,
                totalValueRial = cachedOverview.totalValueRial,
                marketStateTitle = "${cachedOverview.marketStateTitle} (حافظه فوری)",
                lastUpdateTime = cachedOverview.lastUpdateTime,
                lastDateLabel = cachedOverview.lastDateLabel,
                advancersCount = cachedOverview.advancersCount,
                declinersCount = cachedOverview.declinersCount,
                netMarketIndividualFlowRial = cachedOverview.netMarketIndividualFlowRial
            ),
            stocks = sectorEnriched,
            sectors = sectorStats,
            sourceMode = DataSourceMode.LIVE_TSETMC,
            isDeltaUpdate = false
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
        useSandbox: Boolean
    ): Map<String, List<DailyCandle>> = withContext(Dispatchers.IO) {
        val targets = stocks.take(15)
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
        if (useSandbox) {
            return@withContext loadSandboxFeed()
        }

        val cachedMap = runCatching {
            cacheDao?.getAllCachedSymbols()?.associateBy { it.insCode }.orEmpty()
        }.getOrDefault(emptyMap())

        val todayDateInt = MarketClock.currentTehranDateInt()
        val minFlowDateInt = todayDateInt - 10
        val recentFlowMap = runCatching {
            cacheDao?.getRecentFlowHistory(minFlowDateInt)?.groupBy { it.insCode }.orEmpty()
        }.getOrDefault(emptyMap())

        val (rawItems, flows, overview, wasDelta) = fetchLiveFromTsetmcCdn(cachedMap)
        val sortedValues = rawItems.map { it.valueRial.toDouble() }.filter { it > 0.0 }.sorted()
        val medianValueRial = if (sortedValues.isNotEmpty()) sortedValues[sortedValues.size / 2] else 20_000_000_000.0
        val nowMillis = System.currentTimeMillis()

        val baseSnapshots = rawItems
            .asSequence()
            .filter { it.lastPrice > 0L || it.closingPrice > 0L }
            .map { raw ->
                val cached = cachedMap[raw.insCode]
                val enrichedRaw = if (cached != null) {
                    raw.copy(
                        eps = raw.eps ?: cached.eps,
                        sectorPe = raw.sectorPe ?: cached.sectorPe,
                        totalShares = if (raw.totalShares > 0L) raw.totalShares else cached.totalShares,
                        baseVolume = if (raw.baseVolume > 0L) raw.baseVolume else cached.baseVolume
                    )
                } else raw

                val flow = flows[raw.insCode] ?: ClientTypeFlow()
                val multiDaySummary = recentFlowMap[raw.insCode]?.let { buildMultiDaySummaryFromHistory(it) }
                val spark = updateSparkline(
                    raw.insCode,
                    raw.yesterdayPrice.toDouble(),
                    raw.closingPrice.toDouble(),
                    raw.lastPrice.toDouble()
                )
                val prevBook = previousOrderBooks[raw.insCode] ?: emptyList()
                val snap = SignalAndRadarEngine.buildSnapshot(
                    raw = enrichedRaw,
                    flow = flow,
                    sparkline = spark,
                    avgVolume30 = cached?.avgVolume30 ?: 0L,
                    previousOrderBook = prevBook,
                    marketMedianValueRial = medianValueRial,
                    multiDayFlow = multiDaySummary,
                    nowMillis = nowMillis
                )
                if (enrichedRaw.orderBook.isNotEmpty()) {
                    previousOrderBooks[raw.insCode] = enrichedRaw.orderBook
                }
                snap
            }
            .sortedByDescending { it.valueRial }
            .toList()

        if (baseSnapshots.isEmpty()) {
            throw IllegalStateException("نماد فعالی با قیمت معتبر از سرور بورس دریافت نشد (پاسخ سرور خالی بود).")
        }

        val (sectorEnrichedStocks, sectorStats) = SignalAndRadarEngine.applySectorRotationEnrichment(baseSnapshots)
        val rawNews = fetchMarketRawNews(forceRefresh = refreshCounter == 1)
        val (etfNavs, macroTickers, optionContracts, wholesaleItems) = fetchAuxMarketStreams(forceRefresh = refreshCounter == 1)

        val newsItems = MarketNewsParser.enrichAndMatchNews(rawNews, sectorEnrichedStocks)
        val newsEnrichedStocks = SignalAndRadarEngine.applyNewsAndConvictionEnrichment(sectorEnrichedStocks, newsItems)
        val finalStocks = OptionsAndEtfAnalyzer.applyEtfNavEnrichment(newsEnrichedStocks, etfNavs)
        val preNewsAnomalies = SignalAndRadarEngine.detectPreNewsAnomalies(finalStocks, newsItems)
        val optionsSummary = OptionsAndEtfAnalyzer.summarizeOptions(optionContracts)
        val blockTrades = ProMarketFeedParser.extractBlockTrades(rawItems, wholesaleItems)

        val advancers = finalStocks.count { it.lastChangePct > 0.0 }
        val decliners = finalStocks.count { it.lastChangePct < 0.0 }
        val netMarketFlow = finalStocks.sumOf { it.clientFlow.netIndividualMoneyRial }

        val enrichedOverview = overview.copy(
            advancersCount = advancers,
            declinersCount = decliners,
            netMarketIndividualFlowRial = netMarketFlow
        )

        // Persist static fundamentals, daily flow history, and latest snapshot cache for instant startup
        runCatching {
            if (cacheDao != null) {
                val entities = rawItems.take(80).mapNotNull { item ->
                    val existing = cachedMap[item.insCode]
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

                val topCachedSnapshots = finalStocks.take(120).map { s ->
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
                val flowEntities = finalStocks.take(120).map { s ->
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
                val intradayEntities = finalStocks.take(120).map { s ->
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

        MarketFeedBundle(
            overview = enrichedOverview,
            stocks = finalStocks,
            sectors = sectorStats,
            news = newsItems,
            preNewsAnomalies = preNewsAnomalies,
            macroTickers = macroTickers,
            optionsSummary = optionsSummary,
            blockTrades = blockTrades,
            sourceMode = DataSourceMode.LIVE_TSETMC,
            isDeltaUpdate = wasDelta
        )
    }

    private data class AuxStreamResult(
        val etfNavs: Map<String, EtfNavInfo>,
        val macroTickers: List<MacroTicker>,
        val optionContracts: List<OptionContractItem>,
        val wholesaleItems: List<RawMarketItem>
    )

    private suspend fun fetchAuxMarketStreams(forceRefresh: Boolean): AuxStreamResult = coroutineScope {
        val now = System.currentTimeMillis()
        if (!forceRefresh && (now - lastAuxFetchMillis) < 90_000L && cachedMacroTickers.isNotEmpty()) {
            return@coroutineScope AuxStreamResult(cachedEtfNavs, cachedMacroTickers, cachedOptions, emptyList())
        }

        val etfDef = async {
            runCatching { ProMarketFeedParser.parseEtfNavList(api.getFunds(0).string()) }.getOrDefault(emptyMap())
        }
        val optDef = async {
            runCatching { ProMarketFeedParser.parseOptionsMarketWatch(api.getOptionMarketWatch(1).string()) }
                .getOrDefault(emptyList())
        }
        val optFaraDef = async {
            runCatching { ProMarketFeedParser.parseOptionsMarketWatch(api.getOptionMarketWatch(2).string()) }
                .getOrDefault(emptyList())
        }
        val wholesaleDef = async {
            runCatching {
                TsetmcJsonParser.parseMarketWatch(
                    api.getMarketWatchUrl("https://cdn.tsetmc.com/api/ClosingPrice/GetMarketWatch?market=4&industrialGroup=&showTraded=false&withBestLimits=false&hEven=0&RefID=0").string()
                )
            }.getOrDefault(emptyList())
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

        val etfMap = etfDef.await()
        if (etfMap.isNotEmpty()) cachedEtfNavs = etfMap

        val mergedOptions = (optDef.await() + optFaraDef.await()).distinctBy { it.insCode }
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

        val supervisorDef = async {
            runCatching {
                MarketNewsParser.parseMarketSupervisorMessages(api.getMarketMessagesByFlow(0, 40).string())
            }.getOrDefault(emptyList())
        }
        val codalDef = async {
            runCatching {
                val url = "https://search.codal.ir/api/search/v2/q?&PageNumber=1&search=true"
                MarketNewsParser.parseMarketCodalFeed(api.getCodalSearchUrl(url).string())
            }.getOrDefault(emptyList())
        }
        val bourseNewsDef = async {
            runCatching {
                val xml = api.getCodalSearchUrl("https://www.boursenews.ir/fa/rss/allnews").string()
                MarketNewsParser.parseRssFeed(xml, NewsSourceKind.BOURSENEWS)
            }.getOrDefault(emptyList())
        }
        val senaDef = async {
            runCatching {
                val xml = api.getCodalSearchUrl("https://www.sena.ir/rss").string()
                MarketNewsParser.parseRssFeed(xml, NewsSourceKind.SENA)
            }.getOrDefault(emptyList())
        }
        val eghtesadDef = async {
            runCatching {
                val xml = api.getCodalSearchUrl("https://www.eghtesadnews.com/fa/rss").string()
                MarketNewsParser.parseRssFeed(xml, NewsSourceKind.EGHTESAD)
            }.getOrDefault(emptyList())
        }

        val combined = codalDef.await() +
            supervisorDef.await() +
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

    private suspend fun fetchLiveFromTsetmcCdn(
        cachedInfoMap: Map<String, CachedSymbolInfoEntity>
    ): LiveFetchPayload = coroutineScope {
        refreshCounter++
        val canUseDelta = liveMarketCache.size >= 30 && lastWatchHEven > 0 && (refreshCounter % 5 != 0)
        val reqHEven = if (canUseDelta) lastWatchHEven else 0
        val reqRefId = if (canUseDelta) lastWatchRefId else 0L

        val watchAllDef = async {
            runCatching {
                api.getMarketWatchUrl(
                    "https://cdn.tsetmc.com/api/ClosingPrice/GetMarketWatch?market=0&industrialGroup=&paperTypes%5B0%5D=1&paperTypes%5B1%5D=2&paperTypes%5B2%5D=3&paperTypes%5B3%5D=4&paperTypes%5B4%5D=5&paperTypes%5B5%5D=6&paperTypes%5B6%5D=7&paperTypes%5B7%5D=8&paperTypes%5B8%5D=9&showTraded=false&withBestLimits=true&hEven=$reqHEven&RefID=$reqRefId"
                ).string()
            }
        }
        val watchBourseDef = async {
            if (canUseDelta) Result.success("")
            else runCatching {
                api.getMarketWatchUrl(
                    "https://cdn.tsetmc.com/api/ClosingPrice/GetMarketWatch?market=1&industrialGroup=&showTraded=false&withBestLimits=true&hEven=0&RefID=0"
                ).string()
            }
        }
        val watchFaraDef = async {
            if (canUseDelta) Result.success("")
            else runCatching {
                api.getMarketWatchUrl(
                    "https://cdn.tsetmc.com/api/ClosingPrice/GetMarketWatch?market=2&industrialGroup=&showTraded=false&withBestLimits=true&hEven=0&RefID=0"
                ).string()
            }
        }
        val flowDeferred = async {
            runCatching { api.getClientTypeAll().string() }
        }
        val bourseOvDeferred = async {
            runCatching { api.getMarketOverview(1).string() }
        }
        val faraOvDeferred = async {
            runCatching { api.getMarketOverview(2).string() }
        }
        val indexesDeferred = async {
            runCatching { api.getSelectedIndexes().string() }
        }

        val mergedMap = LinkedHashMap<String, RawMarketItem>()
        if (canUseDelta) {
            mergedMap.putAll(liveMarketCache)
        }

        fun ingest(items: List<RawMarketItem>, overwrite: Boolean = false) {
            items.forEach { item ->
                if (item.lastPrice > 0L || item.closingPrice > 0L) {
                    if (overwrite) {
                        mergedMap[item.insCode] = item
                    } else {
                        mergedMap.putIfAbsent(item.insCode, item)
                    }
                }
            }
        }

        var deltaApplied = false
        listOf(watchAllDef.await(), watchBourseDef.await(), watchFaraDef.await()).forEach { res ->
            val rawStr = res.getOrNull().orEmpty()
            if (rawStr.isNotBlank()) {
                runCatching { TsetmcJsonParser.parseMarketWatchWithMeta(rawStr) }.getOrNull()?.let { batch ->
                    if (batch.items.isNotEmpty()) {
                        ingest(batch.items, overwrite = canUseDelta)
                        if (canUseDelta) deltaApplied = true
                        if (batch.refId > 0L) lastWatchRefId = batch.refId
                        if (batch.maxHEven > 0) lastWatchHEven = batch.maxHEven
                    }
                }
            }
        }

        if (mergedMap.size < 20) {
            val topCalls = listOf(
                async { runCatching { api.getTradeTop("PDrCotVal", 1, 60).string() } },
                async { runCatching { api.getTradeTop("PDrCotVal", 2, 60).string() } },
                async { runCatching { api.getTradeTop("QTotCap", 1, 60).string() } },
                async { runCatching { api.getTradeTop("QTotCap", 2, 60).string() } },
                async { runCatching { api.getTradeTop("QTotTran", 1, 60).string() } },
                async { runCatching { api.getTradeTop("MostVisited", 1, 60).string() } }
            )
            topCalls.awaitAll().forEach { res ->
                res.getOrNull()?.let { json ->
                    runCatching { TsetmcJsonParser.parseTradeTop(json) }.getOrNull()?.let { ingest(it) }
                }
            }
        }

        if (mergedMap.size < 20) {
            runCatching { api.getMarketMap().string() }.getOrNull()?.let { json ->
                runCatching { TsetmcJsonParser.parseMarketMap(json) }.getOrNull()?.let { ingest(it) }
            }
        }

        if (mergedMap.size < 15) {
            val semaphore = Semaphore(4)
            flagshipRoster
                .filter { it.insCode !in mergedMap }
                .map { meta ->
                    async {
                        semaphore.withPermit {
                            fetchSingleLiveRawItem(
                                insCode = meta.insCode,
                                fallbackMeta = meta,
                                includeOrderBook = false,
                                cachedInfo = cachedInfoMap[meta.insCode]
                            )
                        }
                    }
                }.awaitAll().filterNotNull().let { ingest(it) }
        }

        if (mergedMap.isEmpty()) {
            throw IllegalStateException("دریافت داده نمادها از سرور cdn.tsetmc.com ناموفق بود.")
        }

        liveMarketCache.clear()
        liveMarketCache.putAll(mergedMap)

        val flows: Map<String, ClientTypeFlow> = flowDeferred.await().getOrNull()?.let {
            runCatching { TsetmcJsonParser.parseClientTypeAll(it) }.getOrDefault(emptyMap())
        } ?: emptyMap()

        val overview = TsetmcJsonParser.parseMarketOverview(
            bourseJson = bourseOvDeferred.await().getOrNull(),
            farabourseJson = faraOvDeferred.await().getOrNull(),
            indexesJson = indexesDeferred.await().getOrNull()
        )

        LiveFetchPayload(mergedMap.values.toList(), flows, overview, deltaApplied)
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
                        val flow = runCatching {
                            TsetmcJsonParser.parseSingleClientType(api.getSymbolClientType(insCode).string())
                        }.getOrNull() ?: ClientTypeFlow()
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
                        val flow = runCatching {
                            TsetmcJsonParser.parseSingleClientType(api.getSymbolClientType(insCode).string())
                        }.getOrNull() ?: ClientTypeFlow()
                        val spark = updateSparkline(raw.insCode, raw.yesterdayPrice.toDouble(), raw.closingPrice.toDouble(), raw.lastPrice.toDouble())
                        val snap = SignalAndRadarEngine.buildSnapshot(
                            raw = raw,
                            flow = flow,
                            sparkline = spark,
                            avgVolume30 = cached?.avgVolume30 ?: 0L,
                            previousOrderBook = previousOrderBooks[insCode] ?: emptyList()
                        )
                        if (raw.orderBook.isNotEmpty()) previousOrderBooks[insCode] = raw.orderBook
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
            runCatching { TsetmcJsonParser.parseDailyHistory(api.getDailyHistory(insCode, 5).string()) }.getOrDefault(emptyList())
        }
        val limitsDef = if (includeOrderBook) {
            async {
                runCatching { TsetmcJsonParser.parseBestLimits(api.getBestLimits(insCode).string()) }.getOrDefault(emptyList())
            }
        } else null

        val price = priceDef.await()
        val info = infoDef?.await()
        val daily = dailyDef.await()
        val latestCandle = daily.lastOrNull()
        val prevCandle = if (daily.size >= 2) daily[daily.lastIndex - 1] else null

        val last = price?.lastPrice?.takeIf { it > 0L }
            ?: latestCandle?.last?.toLong()?.takeIf { it > 0L }
            ?: return@coroutineScope null
        val closing = price?.closingPrice?.takeIf { it > 0L }
            ?: latestCandle?.close?.toLong()?.takeIf { it > 0L }
            ?: last
        val yesterday = price?.yesterdayPrice?.takeIf { it > 0L }
            ?: prevCandle?.close?.toLong()?.takeIf { it > 0L }
            ?: closing
        val open = price?.openPrice?.takeIf { it > 0L } ?: latestCandle?.open?.toLong() ?: last
        val minP = price?.minPrice?.takeIf { it > 0L } ?: latestCandle?.low?.toLong() ?: last
        val maxP = price?.maxPrice?.takeIf { it > 0L } ?: latestCandle?.high?.toLong() ?: last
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

        val dateInt = price?.dateInt?.takeIf { it > 0 } ?: latestCandle?.dateInt ?: 0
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

    suspend fun fetchSymbolFullAnalysis(
        snapshot: StockSnapshot,
        useSandbox: Boolean
    ): StockFullAnalysis = withContext(Dispatchers.IO) {
        if (useSandbox) {
            val candles = OfflineSandboxMarketProvider.buildHistoricalCandles(snapshot.insCode, snapshot.lastPrice)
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
                        title = "گزارش فعالیت ماهانه منتهی به دوره جاری (نمونه آفلاین)",
                        publishDateTime = "۱۴۰۳/۰۹/۱۲",
                        category = "کدال (آفلاین)",
                        isHighImpact = true,
                        url = "https://codal.ir",
                        isAssemblyOrCapitalEvent = false
                    )
                )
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

            val updatedSnapshot = snapshot.copy(
                openPrice = livePrice?.openPrice ?: snapshot.openPrice,
                lastPrice = updatedLast,
                closingPrice = updatedClosing,
                yesterdayPrice = livePrice?.yesterdayPrice ?: snapshot.yesterdayPrice,
                minPrice = livePrice?.minPrice ?: snapshot.minPrice,
                maxPrice = livePrice?.maxPrice ?: snapshot.maxPrice,
                tradeCount = livePrice?.tradeCount ?: snapshot.tradeCount,
                volume = livePrice?.volume ?: snapshot.volume,
                valueRial = livePrice?.valueRial ?: snapshot.valueRial,
                baseVolume = instInfo?.baseVolume?.takeIf { it > 0 } ?: snapshot.baseVolume,
                eps = updatedEps,
                pe = updatedPe,
                sectorPe = instInfo?.sectorPe ?: snapshot.sectorPe,
                totalShares = instInfo?.totalShares?.takeIf { it > 0 } ?: snapshot.totalShares,
                sectorName = instInfo?.sectorName?.ifBlank { snapshot.sectorName } ?: snapshot.sectorName,
                lastUpdateDate = livePrice?.dateInt?.takeIf { it > 0 }?.let { TsetmcJsonParser.formatDateInt(it) } ?: snapshot.lastUpdateDate,
                lastUpdateTime = livePrice?.timeInt?.takeIf { it > 0 }?.let { TsetmcJsonParser.formatTimeInt(it) } ?: snapshot.lastUpdateTime,
                minAllowedPrice = instInfo?.minAllowedPrice?.takeIf { it > 0 } ?: snapshot.minAllowedPrice,
                maxAllowedPrice = instInfo?.maxAllowedPrice?.takeIf { it > 0 } ?: snapshot.maxAllowedPrice,
                orderBook = if (limits.isNotEmpty()) limits else snapshot.orderBook,
                clientFlow = liveClient ?: snapshot.clientFlow,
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

            val liveHistoryAvailable = candles.size >= 15
            SignalAndRadarEngine.evaluateFullAnalysis(
                snapshot = updatedSnapshot,
                candles = candles,
                isLiveDetailFetched = liveHistoryAvailable,
                multiDayFlow = multiDayFlow,
                codalNotices = notices,
                shareChanges = shareChanges
            ).copy(intradayFlowSeries = intradayPoints)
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
        val (enrichedStocks, sectorStats) = SignalAndRadarEngine.applySectorRotationEnrichment(baseSnapshots)
        val sandboxNews = MarketNewsParser.enrichAndMatchNews(
            OfflineSandboxMarketProvider.buildSandboxNews(),
            enrichedStocks
        )
        val newsStocks = SignalAndRadarEngine.applyNewsAndConvictionEnrichment(enrichedStocks, sandboxNews)
        val finalStocks = OptionsAndEtfAnalyzer.applyEtfNavEnrichment(
            newsStocks,
            OfflineSandboxMarketProvider.buildSandboxEtfNavs()
        )
        val anomalies = SignalAndRadarEngine.detectPreNewsAnomalies(finalStocks, sandboxNews)
        val optionsSummary = OptionsAndEtfAnalyzer.summarizeOptions(OfflineSandboxMarketProvider.buildSandboxOptions())
        return MarketFeedBundle(
            overview = OfflineSandboxMarketProvider.buildMarketOverview(),
            stocks = finalStocks,
            sectors = sectorStats,
            news = sandboxNews,
            preNewsAnomalies = anomalies,
            macroTickers = OfflineSandboxMarketProvider.buildSandboxMacroTickers(),
            optionsSummary = optionsSummary,
            blockTrades = OfflineSandboxMarketProvider.buildSandboxBlockTrades(),
            sourceMode = DataSourceMode.OFFLINE_SANDBOX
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
}

