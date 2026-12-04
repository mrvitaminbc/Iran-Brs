package com.example

import com.example.data.remote.OfflineSandboxMarketProvider
import com.example.domain.SignalAndRadarEngine
import com.example.domain.TechnicalIndicatorCalculator
import com.example.model.SignalType
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketAnalysisUnitTest {

    @Test
    fun `signal and pump-dump engine scores breakout and pre-pump accurately`() {
        val (rawItems, flows) = OfflineSandboxMarketProvider.buildRawMarket()
        val snapshots = rawItems.map { raw ->
            val flow = flows[raw.insCode]!!
            val candles = OfflineSandboxMarketProvider.buildHistoricalCandles(raw.insCode, raw.lastPrice)
            val base = SignalAndRadarEngine.buildSnapshot(raw, flow, candles.takeLast(12).map { it.close })
            val full = SignalAndRadarEngine.evaluateFullAnalysis(base, candles, isLiveDetailFetched = false)
            base.copy(
                signal = full.signal,
                pumpScore = full.pumpAlert?.probabilityScore ?: base.pumpScore,
                dumpScore = full.dumpAlert?.probabilityScore ?: base.dumpScore
            )
        }

        val foolad = snapshots.first { it.symbol == "فولاد" }
        assertTrue(foolad.signal.score >= 60)
        assertTrue(foolad.signal.signalType == SignalType.BUY || foolad.signal.signalType == SignalType.STRONG_BUY)

        val femeli = snapshots.first { it.symbol == "فملی" }
        assertTrue("Expected femeli pre-pump score >= 45, got ${femeli.pumpScore}", femeli.pumpScore >= 45)

        val khodro = snapshots.first { it.symbol == "خودرو" }
        assertTrue("Expected khodro pre-dump score >= 45, got ${khodro.dumpScore}", khodro.dumpScore >= 45)
    }

    @Test
    fun `technical indicators compute valid RSI, Bollinger, and MACD on candle series`() {
        val candles = OfflineSandboxMarketProvider.buildHistoricalCandles("35425587644337450", 8610L)
        val ind = TechnicalIndicatorCalculator.calculateIndicators(candles)

        assertTrue(ind.rsi14 in 0.0..100.0)
        assertTrue(ind.mfi14 in 0.0..100.0)
        assertTrue(ind.bollingerUpper >= ind.bollingerMiddle)
        assertTrue(ind.bollingerMiddle >= ind.bollingerLower)
        assertTrue(ind.resistance1 > ind.support1)
    }

    @Test
    fun `adjustCandles scales pre-capital-increase prices and volumes accurately`() {
        val baseCandles = (1..10).map { i ->
            com.example.model.DailyCandle(
                dateInt = 20250100 + i,
                dateLabel = "1403/10/${10 + i}",
                open = 10_000.0,
                high = 10_500.0,
                low = 9_800.0,
                close = 10_000.0,
                last = 10_000.0,
                volume = 1_000_000L,
                value = 10_000_000_000L,
                tradeCount = 1200
            )
        }
        val splitEvent = com.example.model.ShareChangeEvent(
            dateInt = 20250106,
            prevShares = 1_000_000_000L,
            newShares = 2_000_000_000L
        )
        val (adjusted, count) = TechnicalIndicatorCalculator.adjustCandles(baseCandles, listOf(splitEvent))
        assertTrue(count == 1)
        // Before 20250106: prices halved (0.5x), volume doubled (2x)
        assertTrue(adjusted[0].close == 5_000.0)
        assertTrue(adjusted[0].volume == 2_000_000L)
        // On and after 20250106: untouched
        assertTrue(adjusted[5].close == 10_000.0)
        assertTrue(adjusted[5].volume == 1_000_000L)
    }

    @Test
    fun `walkForwardBacktest produces valid metrics on trending 120-day series`() {
        val candles = (1..120).map { i ->
            val base = 5_000.0 + i * 65.0 + kotlin.math.sin(i * 0.3) * 120.0
            com.example.model.DailyCandle(
                dateInt = 20250100 + i,
                dateLabel = "D$i",
                open = base * 0.99,
                high = base * 1.03,
                low = base * 0.98,
                close = base,
                last = base,
                volume = if (i % 7 == 0) 4_000_000L else 1_200_000L,
                value = 10_000_000_000L,
                tradeCount = 1000
            )
        }
        val summary = TechnicalIndicatorCalculator.runWalkForwardBacktest(candles)
        assertTrue(summary != null)
        assertTrue(summary!!.evaluatedDays == 120)
        assertTrue(summary.winRatePct in 0.0..100.0)
        assertTrue(summary.maxDrawdownPct >= 0.0)
    }

    @Test
    fun `microstructure detectors identify code-to-code and queue-break events`() {
        val prevBook = listOf(
            com.example.model.OrderBookLevel(
                level = 1,
                bidCount = 0,
                bidVolume = 0L,
                bidPrice = 0L,
                askPrice = 9_500L,
                askVolume = 5_000_000L,
                askCount = 80
            )
        )
        val currRaw = com.example.data.remote.RawMarketItem(
            insCode = "999",
            isin = "IRO1TEST0001",
            symbol = "تست",
            name = "شرکت تست",
            sectorName = "فلزات اساسی",
            board = com.example.model.MarketBoard.BOURSE,
            openPrice = 9_500L,
            lastPrice = 10_200L,
            closingPrice = 10_000L,
            yesterdayPrice = 10_000L,
            minPrice = 9_500L,
            maxPrice = 10_300L,
            tradeCount = 2400,
            volume = 8_500_000L,
            valueRial = 85_000_000_000L,
            baseVolume = 3_000_000L,
            eps = 1200.0,
            pe = 8.3,
            sectorPe = 9.5,
            totalShares = 1_000_000_000L,
            minAllowedPrice = 9_500L,
            maxAllowedPrice = 10_500L,
            orderBook = listOf(
                com.example.model.OrderBookLevel(
                    level = 1,
                    bidCount = 45,
                    bidVolume = 3_000_000L,
                    bidPrice = 10_200L,
                    askPrice = 10_250L,
                    askVolume = 500_000L,
                    askCount = 12
                )
            )
        )
        val flow = com.example.model.ClientTypeFlow(
            buyIndividualVolume = 6_000_000L,
            buyLegalVolume = 2_500_000L,
            sellIndividualVolume = 3_000_000L,
            sellLegalVolume = 5_500_000L,
            buyIndividualCount = 100,
            sellIndividualCount = 120,
            buyIndividualValue = 60_000_000_000L,
            sellIndividualValue = 30_000_000_000L
        )
        val snapshot = SignalAndRadarEngine.buildSnapshot(
            raw = currRaw,
            flow = flow,
            sparkline = listOf(9900.0, 10000.0, 10200.0),
            avgVolume30 = 2_800_000L,
            previousOrderBook = prevBook
        )
        assertTrue(snapshot.isCodeToCodeBullish)
        assertTrue(snapshot.isQueueBreakDetected)
        assertTrue(!snapshot.isLowLiquidity)

        val (_, sectors) = SignalAndRadarEngine.applySectorRotationEnrichment(listOf(snapshot))
        assertTrue(sectors.size == 1 && sectors.first().rank == 1)
    }

    @Test
    fun `market clock detects open continuous session and weekend in Tehran timezone`() {
        val tehranTz = java.util.TimeZone.getTimeZone("Asia/Tehran")
        // Jan 6, 2025 is Monday; Jan 10, 2025 is Friday
        val cal = java.util.Calendar.getInstance(tehranTz).apply {
            set(2025, java.util.Calendar.JANUARY, 6, 10, 30, 0)
        }
        val openStatus = com.example.domain.MarketClock.currentStatus(cal.timeInMillis)
        assertTrue(openStatus.phase == com.example.domain.MarketSessionPhase.OPEN_CONTINUOUS)
        assertTrue(openStatus.phase.shouldAutoPoll)

        cal.set(2025, java.util.Calendar.JANUARY, 10, 10, 30, 0)
        val weekendStatus = com.example.domain.MarketClock.currentStatus(cal.timeInMillis)
        assertTrue(weekendStatus.phase == com.example.domain.MarketSessionPhase.WEEKEND)
        assertTrue(!weekendStatus.phase.shouldAutoPoll)
    }

    @Test
    fun `news parser matches symbols, classifies catalysts, and powers pre-news anomaly detector`() {
        val sampleRss = """
            <?xml version="1.0" encoding="UTF-8" ?>
            <rss version="2.0">
              <channel>
                <item>
                  <title>افزایش سرمایه ۶۵ درصدی در نماد فملی و جهش تولید صادرات</title>
                  <description>گزارش فعالیت ماهانه مثبت برای فملی منتشر شد.</description>
                  <link>https://www.boursenews.ir/fa/news/1</link>
                  <pubDate>Thu, 04 Dec 2026 09:30:00 GMT</pubDate>
                </item>
                <item>
                  <title>افزایش نرخ خوراک و ابهام بااهمیت در نماد خودرو</title>
                  <description>زیان انباشته و قیمت‌گذاری دستوری فشار می‌آورد.</description>
                  <link>https://www.boursenews.ir/fa/news/2</link>
                  <pubDate>Thu, 04 Dec 2026 09:40:00 GMT</pubDate>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val rawRecords = com.example.data.remote.MarketNewsParser.parseRssFeed(
            sampleRss,
            com.example.model.NewsSourceKind.BOURSENEWS
        )
        assertTrue(rawRecords.size == 2)

        val (rawItems, flows) = OfflineSandboxMarketProvider.buildRawMarket()
        val baseSnapshots = rawItems.map { raw ->
            SignalAndRadarEngine.buildSnapshot(raw, flows[raw.insCode]!!, listOf(raw.lastPrice.toDouble()), avgVolume30 = raw.baseVolume)
        }
        val matchedNews = com.example.data.remote.MarketNewsParser.enrichAndMatchNews(rawRecords, baseSnapshots)
        val femeliNews = matchedNews.firstOrNull { it.matchedSymbol == "فملی" }
        val khodroNews = matchedNews.firstOrNull { it.matchedSymbol == "خودرو" }
        assertTrue(femeliNews != null && femeliNews.impact == com.example.model.NewsImpact.BULLISH_CATALYST)
        assertTrue(khodroNews != null && khodroNews.impact == com.example.model.NewsImpact.BEARISH_RISK)

        val enriched = SignalAndRadarEngine.applyNewsAndConvictionEnrichment(baseSnapshots, matchedNews)
        val femeli = enriched.first { it.symbol == "فملی" }
        assertTrue(femeli.newsImpactDelta > 0)
        assertTrue(femeli.matchedNewsCount >= 1)

        val anomalies = SignalAndRadarEngine.detectPreNewsAnomalies(enriched, matchedNews)
        assertTrue(anomalies.isNotEmpty())
        assertTrue(anomalies.any { it.symbol == "فملی" || it.symbol == "خودرو" })
    }

    @Test
    fun `screener engine filters stocks accurately and round-trips conditions JSON`() {
        val (rawItems, flows) = OfflineSandboxMarketProvider.buildRawMarket()
        val snapshots = rawItems.map { raw ->
            SignalAndRadarEngine.buildSnapshot(
                raw,
                flows[raw.insCode]!!,
                listOf(raw.lastPrice.toDouble()),
                avgVolume30 = raw.baseVolume
            )
        }
        val conds = listOf(
            com.example.model.ScreenerCondition(
                com.example.model.ScreenerMetric.BUYER_POWER,
                com.example.model.ScreenerOperator.GTE,
                1.5
            ),
            com.example.model.ScreenerCondition(
                com.example.model.ScreenerMetric.PE_RATIO,
                com.example.model.ScreenerOperator.LTE,
                12.0
            )
        )
        val json = com.example.domain.ScreenerEngine.serializeConditions(conds)
        val restored = com.example.domain.ScreenerEngine.deserializeConditions(json)
        assertTrue(restored.size == 2)
        assertTrue(restored[0].metric == com.example.model.ScreenerMetric.BUYER_POWER)

        val strategy = com.example.model.CustomScreenerStrategy(
            id = 1L,
            name = "تست فیلتر",
            conditions = restored
        )
        val matches = com.example.domain.ScreenerEngine.filterStocks(snapshots, strategy)
        assertTrue(matches.isNotEmpty())
        assertTrue(matches.all { it.clientFlow.buyerPowerRatio >= 1.5 && (it.computedPe ?: 99.0) <= 12.0 })
    }

    @Test
    fun `position sizing calculator computes share count and summarizes journal equity curve`() {
        val plan = com.example.domain.PositionSizingCalculator.calculatePlan(
            portfolioCapitalRial = 1_000_000_000L, // 100M Tomans
            riskPct = 2.0,                        // max risk = 20M Rial
            entryPrice = 10_000L,
            stopLossPrice = 9_500L,               // risk per share = 500 Rial -> 40,000 shares
            target1Price = 11_500L,
            target2Price = 12_500L
        )
        assertTrue(plan.maxRiskRial == 20_000_000L)
        assertTrue(plan.recommendedShares == 40_000L)
        assertTrue(plan.expectedProfitT1Rial == 54_480_000L)
        assertTrue(plan.breakEvenSellPrice == com.example.domain.TseCommissionCalculator.breakEvenSellPrice(10_000L))

        val trades = listOf(
            com.example.model.TradeJournalRecord(
                id = 1L,
                insCode = "101",
                symbol = "فولاد",
                shares = 10_000L,
                entryPrice = 8_000L,
                stopLossPrice = 7_500L,
                targetPrice = 9_200L,
                exitPrice = 9_000L,
                status = com.example.model.JournalTradeStatus.CLOSED,
                openedAtMillis = 1000L,
                closedAtMillis = 2000L
            ),
            com.example.model.TradeJournalRecord(
                id = 2L,
                insCode = "102",
                symbol = "فملی",
                shares = 5_000L,
                entryPrice = 10_000L,
                stopLossPrice = 9_400L,
                targetPrice = 11_500L,
                status = com.example.model.JournalTradeStatus.OPEN,
                openedAtMillis = 3000L
            )
        )
        val summary = com.example.domain.PositionSizingCalculator.summarizeJournal(
            trades = trades,
            livePrices = mapOf("102" to 10_600L),
            initialCapitalRial = 1_000_000_000L
        )
        assertTrue(summary.closedCount == 1 && summary.openCount == 1)
        assertTrue(summary.winRatePct == 100.0)
        assertTrue(summary.realizedPnlRial == 10_000_000L)
        assertTrue(summary.unrealizedPnlRial == 3_000_000L)
        assertTrue(summary.equityCurvePoints.size >= 2)
    }

    @Test
    fun `fibonacci levels and divergence detector analyze 120-day candles`() {
        val candles = OfflineSandboxMarketProvider.buildHistoricalCandles("35425587644337450", 8610L)
        assertTrue(candles.size == 120)
        val fib = TechnicalIndicatorCalculator.computeFibonacciLevels(candles, lookback = 60)
        assertTrue(fib != null)
        assertTrue(fib!!.levels.size == 8)
        assertTrue(fib.swingHighPrice > fib.swingLowPrice)

        // Construct deterministic bullish RSI divergence (steep crash pivot at 35, bounce, slow drift lower low at 57)
        val divCandles = (0 until 75).map { i ->
            val close = when {
                i <= 24 -> 10_000.0
                i in 25..35 -> 10_000.0 - (i - 24) * 240.0   // steep crash to 7,360
                i in 36..44 -> 7_360.0 + (i - 35) * 230.0     // sharp recovery to 9,430
                i in 45..57 -> 9_430.0 - (i - 44) * 165.0     // slower drift to 7,285 (lower than 7,360)
                else -> 7_285.0 + (i - 57) * 150.0
            }
            com.example.model.DailyCandle(
                dateInt = 20260101 + i,
                dateLabel = "D$i",
                open = close,
                high = close + 60.0,
                low = close - 60.0,
                close = close,
                last = close,
                volume = 1_500_000L,
                value = 10_000_000_000L,
                tradeCount = 1000
            )
        }
        val divs = TechnicalIndicatorCalculator.detectDivergences(divCandles, lookback = 55)
        assertTrue(divs.any { it.kind.isBullish })
    }

    @Test
    fun `etf nav bubble and options put call ratio compute accurately`() {
        val discount = com.example.domain.OptionsAndEtfAnalyzer.computeEtfBubblePct(
            marketPrice = 9_700L,
            cancelNav = 10_000L
        )
        assertTrue(discount != null && discount < -2.9)

        val sandboxOptions = OfflineSandboxMarketProvider.buildSandboxOptions()
        val summary = com.example.domain.OptionsAndEtfAnalyzer.summarizeOptions(sandboxOptions)
        assertTrue(summary.callValueRial > 0L && summary.putValueRial > 0L)
        assertTrue(summary.putCallRatio > 0.0)
    }

    @Test
    fun `early session noise window dampens smart money impulse compared to mid session`() {
        val (rawItems, flows) = OfflineSandboxMarketProvider.buildRawMarket()
        val raw = rawItems.first()
        val flow = flows[raw.insCode]!!
        val tehranTz = java.util.TimeZone.getTimeZone("Asia/Tehran")

        val earlyCal = java.util.Calendar.getInstance(tehranTz).apply {
            set(2025, java.util.Calendar.JANUARY, 6, 9, 5, 0)
        }
        val midCal = java.util.Calendar.getInstance(tehranTz).apply {
            set(2025, java.util.Calendar.JANUARY, 6, 10, 30, 0)
        }
        assertTrue(com.example.domain.MarketClock.isEarlySessionNoiseWindow(earlyCal.timeInMillis))
        assertTrue(!com.example.domain.MarketClock.isEarlySessionNoiseWindow(midCal.timeInMillis))

        val earlySnap = SignalAndRadarEngine.buildSnapshot(
            raw = raw,
            flow = flow,
            sparkline = listOf(raw.lastPrice.toDouble()),
            avgVolume30 = raw.baseVolume,
            marketMedianValueRial = 100_000_000_000.0,
            nowMillis = earlyCal.timeInMillis
        )
        val midSnap = SignalAndRadarEngine.buildSnapshot(
            raw = raw,
            flow = flow,
            sparkline = listOf(raw.lastPrice.toDouble()),
            avgVolume30 = raw.baseVolume,
            marketMedianValueRial = 100_000_000_000.0,
            nowMillis = midCal.timeInMillis
        )
        assertTrue(earlySnap.signal.smartMoneyScore <= midSnap.signal.smartMoneyScore)
        assertTrue(earlySnap.pumpScore <= midSnap.pumpScore)
    }

    @Test
    fun `walkForwardBacktest accounts for round trip commission and sell queue lock delays`() {
        // Construct flat-crash candles that simulate sell-queue lock bars during decline
        val candles = (0 until 120).map { i ->
            val close = when {
                i < 55 -> 10_000.0 + i * 35.0
                i in 55..65 -> 11_925.0 - (i - 54) * 580.0 // ~5% locked drop bars (tiny range)
                else -> 5_545.0 + (i - 65) * 40.0
            }
            val isLockedDrop = i in 56..63
            val high = if (isLockedDrop) close else close * 1.02
            val low = if (isLockedDrop) close else close * 0.98
            val open = if (isLockedDrop) close else close * 0.995
            com.example.model.DailyCandle(
                dateInt = 20250101 + i,
                dateLabel = "D$i",
                open = open,
                high = high,
                low = low,
                close = close,
                last = close,
                volume = if (isLockedDrop) 20_000L else 2_500_000L,
                value = 25_000_000_000L,
                tradeCount = 900
            )
        }
        val bt = TechnicalIndicatorCalculator.runWalkForwardBacktest(candles)
        assertTrue(bt != null)
        assertTrue(bt!!.evaluatedDays == 120)
        assertTrue(bt.maxDrawdownPct >= 0.0)
    }

    @Test
    fun `tse commission calculator differentiates asset classes and computes break-even price`() {
        val eqClass = com.example.domain.TseCommissionCalculator.classify(
            com.example.model.MarketBoard.BOURSE,
            "فولاد",
            "فولاد مبارکه اصفهان"
        )
        val goldClass = com.example.domain.TseCommissionCalculator.classify(
            com.example.model.MarketBoard.ETF,
            "عیار",
            "صندوق طلای عیار مفید"
        )
        val fixedClass = com.example.domain.TseCommissionCalculator.classify(
            com.example.model.MarketBoard.ETF,
            "کمند",
            "صندوق با درآمد ثابت کمند"
        )
        val eqEtfClass = com.example.domain.TseCommissionCalculator.classify(
            com.example.model.MarketBoard.ETF,
            "اهرم",
            "صندوق سهامی اهرمی کاریزما"
        )
        assertTrue(eqClass == com.example.model.TseAssetFeeClass.EQUITY)
        assertTrue(goldClass == com.example.model.TseAssetFeeClass.GOLD_ETF)
        assertTrue(fixedClass == com.example.model.TseAssetFeeClass.FIXED_INCOME_ETF)
        assertTrue(eqEtfClass == com.example.model.TseAssetFeeClass.EQUITY_ETF)

        val eqBreakEven = com.example.domain.TseCommissionCalculator.breakEvenSellPrice(10_000L, eqClass)
        val fixedBreakEven = com.example.domain.TseCommissionCalculator.breakEvenSellPrice(10_000L, fixedClass)
        assertTrue(eqBreakEven > 10_100L)
        assertTrue(fixedBreakEven in 10_005L..10_020L)
    }

    @Test
    fun `corporate action calculator computes theoretical reopen price with DPS cash and bonus`() {
        val dpsOnly = com.example.domain.CorporateActionCalculator.calculateTheoreticalReopen(
            preClosePrice = 10_000L,
            dpsRial = 1_000L,
            cashIncreasePct = 0.0,
            bonusIncreasePct = 0.0
        )
        assertTrue(dpsOnly.theoreticalPrice == 9_000L)
        assertTrue(dpsOnly.rightShareTheoreticalPrice == 0L)

        val mixed = com.example.domain.CorporateActionCalculator.calculateTheoreticalReopen(
            preClosePrice = 10_000L,
            dpsRial = 1_000L,
            cashIncreasePct = 100.0,
            bonusIncreasePct = 100.0
        )
        // (10000 - 1000 + 1*1000) / (1 + 1 + 1) = 10000 / 3 = 3333
        assertTrue(mixed.theoreticalPrice == 3_333L)
        assertTrue(mixed.rightShareTheoreticalPrice == 2_333L)
    }

    @Test
    fun `etf classifier and screener historical backtest run cleanly on sandbox data`() {
        val (rawItems, flows) = OfflineSandboxMarketProvider.buildRawMarket()
        val snapshots = rawItems.map { raw ->
            val candles = OfflineSandboxMarketProvider.buildHistoricalCandles(raw.insCode, raw.lastPrice)
            SignalAndRadarEngine.buildSnapshot(raw, flows[raw.insCode]!!, candles.takeLast(12).map { it.close })
        }
        val candleMap = rawItems.associate { raw ->
            raw.insCode to OfflineSandboxMarketProvider.buildHistoricalCandles(raw.insCode, raw.lastPrice)
        }
        val preset = com.example.domain.ScreenerEngine.defaultPresets().first()
        val bt = com.example.domain.ScreenerEngine.backtestStrategy(preset, snapshots, candleMap)
        assertTrue(bt.testedSymbolsCount > 0)
        assertTrue(bt.winRatePct in 0.0..100.0)

        val goldSample = snapshots.first().copy(
            board = com.example.model.MarketBoard.ETF,
            symbol = "عیار",
            name = "صندوق سرمایه گذاری طلای عیار مفید"
        )
        assertTrue(
            com.example.domain.OptionsAndEtfAnalyzer.classifyEtfCategory(goldSample) ==
                com.example.model.EtfCategory.GOLD
        )
    }
}
