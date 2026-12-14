package com.example

import com.example.data.remote.OfflineSandboxMarketProvider
import com.example.data.remote.TsetmcJsonParser
import com.example.domain.BuyQueueAnalyzerEngine
import com.example.domain.SignalAndRadarEngine
import com.example.model.BuyQueueStreakStatus
import com.example.model.BuyQueueVerdict
import com.example.model.ClientTypeFlow
import com.example.model.DailyCandle
import com.example.model.MarketBoard
import com.example.model.MarketRegimeAssessment
import com.example.model.MarketRegimeKind
import com.example.model.MultiDayFlowSummary
import com.example.model.OrderBookLevel
import com.example.model.SignalAssessment
import com.example.model.SignalType
import com.example.model.StockSnapshot
import com.example.model.TapeReadingPattern
import com.example.model.isOrderBookBuyQueue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToLong

class BuyQueueAnalyzerEngineUnitTest {

    @Test
    fun `detects consecutive multi-day buy-queue streak and evaluates fresh smart-money queue as buyable`() {
        val yesterday = 10_000L
        val maxAllowed = 10_700L
        val freshQueueStock = buildQueueStock(
            insCode = "BQ_FRESH",
            symbol = "شتران_تست",
            lastPrice = maxAllowed,
            yesterdayPrice = yesterday,
            maxAllowedPrice = maxAllowed,
            isBuyQueue = true,
            bidVolume = 35_000_000L,
            bidCount = 40,
            buyerVolume = 16_000_000L,
            buyerCount = 120,
            sellerVolume = 6_000_000L,
            sellerCount = 140,
            buyerValue = 170_000_000_000L,
            sellerValue = 62_000_000_000L,
            eps = 1_450.0,
            pe = 7.1,
            sectorPe = 9.5
        )

        // Build 40 candles where the previous 10 dipped slightly and only the last 2 locked in buy queue -> healthy RSI (~58..67)
        val candles = buildCandlesWithTailQueues(
            totalCount = 45,
            basePrice = 9_100.0,
            tailQueueCount = 2,
            overheatedRunup = false,
            lastClose = maxAllowed.toDouble()
        )

        val multiFlow = MultiDayFlowSummary(
            daysCount = 4,
            netMoney3DRial = 220_000_000_000L,
            netMoney5DRial = 280_000_000_000L,
            avgBuyerPower3D = 2.35,
            avgBuyerPower5D = 2.05,
            consecutiveInflowDays = 3,
            trendLabel = "ورود پیاپی پول هوشمند"
        )

        val summary = BuyQueueAnalyzerEngine.analyzeMarketBuyQueues(
            stocks = listOf(freshQueueStock),
            candlesByInsCode = mapOf("BQ_FRESH" to candles),
            multiDayFlowByInsCode = mapOf("BQ_FRESH" to multiFlow),
            regime = MarketRegimeAssessment(
                kind = MarketRegimeKind.STRONG_BULLISH,
                breadthRatioPct = 68.0,
                netMarketFlowMT = 2_500.0,
                buyQueueCount = 42,
                sellQueueCount = 4,
                signalGateNoteFa = "صعودی",
                scoreAdjustmentBuy = 4,
                minBullScoreThreshold = 58
            )
        )

        assertEquals(1, summary.liveBuyQueueCount)
        assertEquals(1, summary.multiDayStreakCount)
        val item = summary.items.first()
        assertEquals(BuyQueueStreakStatus.MULTI_DAY_ACTIVE_STREAK, item.streakStatus)
        assertTrue("Expected consecutiveBuyQueueDays >= 2, got ${item.consecutiveBuyQueueDays}", item.consecutiveBuyQueueDays >= 2)
        assertEquals("Expected BUYABLE_FRESH, got ${item.verdict} with risks=${item.riskWarnings} rsi=${item.rsi14}", BuyQueueVerdict.BUYABLE_FRESH, item.verdict)
        assertTrue("Conservative target must exceed lastPrice", item.conservativeTargetPrice > freshQueueStock.lastPrice)
        assertTrue("Optimistic target must exceed conservative target", item.optimisticTargetPrice > item.conservativeTargetPrice)
        assertTrue(item.expectedUpsideHighPct > item.expectedUpsideLowPct)
        assertTrue(item.conclusionFa.contains("شتران_تست"))
        assertTrue(summary.overallConclusionFa.isNotBlank())
    }

    @Test
    fun `detects overheated multi-day ceiling queue with weak smart money as avoid`() {
        val yesterday = 10_000L
        val maxAllowed = 10_700L
        val overheatedStock = buildQueueStock(
            insCode = "BQ_HOT",
            symbol = "تاصیکو_داغ",
            lastPrice = maxAllowed,
            yesterdayPrice = yesterday,
            maxAllowedPrice = maxAllowed,
            isBuyQueue = true,
            bidVolume = 45_000_000L,
            bidCount = 480,
            buyerVolume = 5_000_000L,
            buyerCount = 260,
            sellerVolume = 8_000_000L,
            sellerCount = 110,
            buyerValue = 53_000_000_000L,
            sellerValue = 85_000_000_000L,
            eps = 220.0,
            pe = 45.0,
            sectorPe = 9.0,
            dumpScore = 54
        )

        val candles = buildCandlesWithTailQueues(
            totalCount = 45,
            basePrice = 4_800.0,
            tailQueueCount = 5,
            overheatedRunup = true,
            lastClose = maxAllowed.toDouble()
        )

        val summary = BuyQueueAnalyzerEngine.analyzeMarketBuyQueues(
            stocks = listOf(overheatedStock),
            candlesByInsCode = mapOf("BQ_HOT" to candles)
        )

        val item = summary.items.first()
        assertTrue(item.consecutiveBuyQueueDays >= 4)
        assertEquals(BuyQueueVerdict.AVOID_OVERHEATED, item.verdict)
        assertTrue(item.riskWarnings.isNotEmpty())
        assertTrue(item.conclusionFa.contains("پرریسک"))
    }

    @Test
    fun `detects recently opened buy queue from last week candles`() {
        val openedStock = buildQueueStock(
            insCode = "BQ_OPENED",
            symbol = "وساپا_متعادل",
            lastPrice = 5_240L,
            yesterdayPrice = 5_100L,
            maxAllowedPrice = 5_457L,
            isBuyQueue = false,
            bidVolume = 1_200_000L,
            bidCount = 30,
            buyerVolume = 11_000_000L,
            buyerCount = 110,
            sellerVolume = 6_000_000L,
            sellerCount = 130,
            buyerValue = 57_000_000_000L,
            sellerValue = 31_000_000_000L,
            eps = 620.0,
            pe = 8.4,
            sectorPe = 10.0
        )

        // Candles had 2 buy-queue days before today, and today opened in balance (+2.7%)
        val base = buildCandlesWithTailQueues(
            totalCount = 40,
            basePrice = 4_200.0,
            tailQueueCount = 2,
            overheatedRunup = false,
            lastClose = 5_100.0
        ).toMutableList()
        base.add(
            DailyCandle(
                dateInt = 20260301,
                dateLabel = "امروز",
                open = 5_150.0,
                high = 5_340.0,
                low = 5_080.0,
                close = 5_240.0,
                last = 5_240.0,
                volume = 25_000_000L,
                value = 130_000_000_000L,
                tradeCount = 3400
            )
        )

        val summary = BuyQueueAnalyzerEngine.analyzeMarketBuyQueues(
            stocks = listOf(openedStock),
            candlesByInsCode = mapOf("BQ_OPENED" to base)
        )

        assertEquals(1, summary.recentOpenedQueueCount)
        val item = summary.items.first()
        assertEquals(BuyQueueStreakStatus.RECENT_QUEUE_OPENED, item.streakStatus)
        assertTrue(item.recentBuyQueueDays7 >= 2)
    }

    @Test
    fun `sandbox dataset produces both live multi-day buy queues and overall conclusion`() {
        val (rawItems, flows) = OfflineSandboxMarketProvider.buildRawMarket()
        val candlesMap = rawItems.associate { raw ->
            raw.insCode to OfflineSandboxMarketProvider.buildHistoricalCandles(raw.insCode, raw.lastPrice)
        }
        val snapshots = rawItems.map { raw ->
            SignalAndRadarEngine.buildSnapshot(
                raw = raw,
                flow = flows[raw.insCode]!!,
                sparkline = candlesMap[raw.insCode].orEmpty().takeLast(12).map { it.close }
            )
        }

        val summary = BuyQueueAnalyzerEngine.analyzeMarketBuyQueues(
            stocks = snapshots,
            candlesByInsCode = candlesMap
        )

        assertTrue("Expected at least 2 live buy queues in sandbox", summary.liveBuyQueueCount >= 2)
        assertTrue("Expected at least 2 multi-day streaks in sandbox", summary.multiDayStreakCount >= 2)
        assertTrue("Expected at least 1 buyable queue", summary.buyableCount >= 1)
        assertTrue("Expected at least 1 avoid/overheated queue", summary.avoidCount >= 1)
        assertTrue(summary.overallConclusionFa.contains("جمع‌بندی کل بازار صف‌های خرید"))
        assertTrue("Expected every buy-queue item to attach tapeReading", summary.items.all { it.tapeReading != null })
        assertTrue("Expected sandbox market tape reading summary to scan stocks", summary.tapeReadingSummary.scannedStocksCount >= 5)
        assertTrue("Expected non-empty tape reading reports in sandbox", summary.tapeReadingSummary.topReports.isNotEmpty())
        assertTrue(summary.tapeReadingSummary.overallTapeSummaryFa.isNotBlank())
    }

    @Test
    fun `evaluateTapeReading detects code-to-code accumulation, queue break, and fake wall traps`() {
        val codeToCodeStock = buildQueueStock(
            insCode = "TR_C2C",
            symbol = "فولاد_کد",
            lastPrice = 10_600L,
            yesterdayPrice = 10_000L,
            maxAllowedPrice = 10_700L,
            isBuyQueue = false,
            bidVolume = 12_000_000L,
            bidCount = 45,
            buyerVolume = 18_000_000L,
            buyerCount = 95,
            sellerVolume = 3_000_000L,
            sellerCount = 120,
            buyerValue = 190_000_000_000L,
            sellerValue = 31_000_000_000L,
            eps = 900.0,
            pe = 7.2,
            sectorPe = 9.5
        ).copy(
            volume = 22_000_000L,
            avgVolume30 = 8_000_000L,
            isCodeToCodeBullish = true
        )

        val c2cEval = BuyQueueAnalyzerEngine.evaluateTapeReading(codeToCodeStock)
        assertEquals(TapeReadingPattern.CODE_TO_CODE_ACCUMULATION, c2cEval.pattern)
        assertFalse(c2cEval.isTrapWarning)
        assertTrue("Expected high tape reading score >= 75, got ${c2cEval.score}", c2cEval.score >= 75)
        assertTrue(c2cEval.findings.any { it.contains("کدبه‌کد") })

        val queueBreakStock = codeToCodeStock.copy(
            insCode = "TR_QB",
            symbol = "خساپا_صف",
            isCodeToCodeBullish = false,
            isQueueBreakDetected = true,
            clientFlow = ClientTypeFlow(
                buyIndividualVolume = 14_000_000L,
                buyLegalVolume = 3_000_000L,
                sellIndividualVolume = 12_000_000L,
                sellLegalVolume = 2_000_000L,
                buyIndividualCount = 100,
                buyLegalCount = 5,
                sellIndividualCount = 240,
                sellLegalCount = 4,
                buyIndividualValue = 148_000_000_000L,
                buyLegalValue = 30_000_000_000L,
                sellIndividualValue = 126_000_000_000L,
                sellLegalValue = 20_000_000_000L
            )
        )
        val qbEval = BuyQueueAnalyzerEngine.evaluateTapeReading(queueBreakStock)
        assertEquals(TapeReadingPattern.QUEUE_BREAK_SWEEP, qbEval.pattern)
        assertTrue(qbEval.findings.any { it.contains("صف‌شکنی") })

        val fakeTrapQueueStock = buildQueueStock(
            insCode = "TR_TRAP",
            symbol = "تله_سفارش",
            lastPrice = 10_700L,
            yesterdayPrice = 10_000L,
            maxAllowedPrice = 10_700L,
            isBuyQueue = true,
            bidVolume = 30_000_000L,
            bidCount = 45,
            buyerVolume = 16_000_000L,
            buyerCount = 120,
            sellerVolume = 6_000_000L,
            sellerCount = 140,
            buyerValue = 170_000_000_000L,
            sellerValue = 62_000_000_000L,
            eps = 1_450.0,
            pe = 7.1,
            sectorPe = 9.5
        ).copy(isFakeOrderBookSuspected = true)

        val trapCandles = buildCandlesWithTailQueues(
            totalCount = 45,
            basePrice = 9_100.0,
            tailQueueCount = 2,
            overheatedRunup = false,
            lastClose = 10_700.0
        )
        val trapSummary = BuyQueueAnalyzerEngine.analyzeMarketBuyQueues(
            stocks = listOf(fakeTrapQueueStock),
            candlesByInsCode = mapOf("TR_TRAP" to trapCandles)
        )
        val trapItem = trapSummary.items.first()
        assertNotNull(trapItem.tapeReading)
        assertEquals(TapeReadingPattern.FAKE_WALL_TRAP, trapItem.tapeReading!!.pattern)
        assertTrue(trapItem.tapeReading!!.isTrapWarning)
        assertNotEquals("Fake order book trap must not be marked BUYABLE_FRESH", BuyQueueVerdict.BUYABLE_FRESH, trapItem.verdict)
        assertTrue(trapSummary.tapeReadingSummary.fakeWallTrapCount >= 1)
    }

    @Test
    fun `detects buy queues across all five market boards and excludes options and rights`() {
        val bourseQueue = buildQueueStock(
            insCode = "B_1", symbol = "فولاد_صف", lastPrice = 10_700L, yesterdayPrice = 10_000L,
            maxAllowedPrice = 10_700L, isBuyQueue = true, bidVolume = 20_000_000L, bidCount = 35,
            buyerVolume = 10_000_000L, buyerCount = 90, sellerVolume = 4_000_000L, sellerCount = 100,
            buyerValue = 107_000_000_000L, sellerValue = 42_000_000_000L, eps = 1_100.0, pe = 7.5, sectorPe = 9.0
        ).copy(board = MarketBoard.BOURSE)

        val farabourseQueue = bourseQueue.copy(
            insCode = "FB_1", symbol = "آریا_صف", board = MarketBoard.FARABOURSE
        )
        val payehQueue = bourseQueue.copy(
            insCode = "PY_1", symbol = "چکارن_صف", board = MarketBoard.PAYEH,
            lastPrice = 10_300L, maxPrice = 10_300L, minAllowedPrice = 9_700L, maxAllowedPrice = 10_300L,
            orderBook = listOf(OrderBookLevel(1, 28, 12_000_000L, 10_300L, 0L, 0L, 0)),
            tradeCount = 0, volume = 0L, valueRial = 0L
        )
        val etfQueue = bourseQueue.copy(
            insCode = "ETF_1", symbol = "شتاب_صف", board = MarketBoard.ETF
        )
        val commodityQueue = bourseQueue.copy(
            insCode = "CMD_1", symbol = "سکه_صف", board = MarketBoard.COMMODITY_ENERGY,
            lastPrice = 10_500L, maxPrice = 10_500L, maxAllowedPrice = 10_500L,
            orderBook = listOf(OrderBookLevel(1, 18, 8_000_000L, 10_500L, 0L, 0L, 0))
        )
        val optionContract = bourseQueue.copy(
            insCode = "OPT_1", symbol = "ضفول3020", board = MarketBoard.OPTIONS
        )
        val rightsIssue = bourseQueue.copy(
            insCode = "RGT_1", symbol = "فولادح", board = MarketBoard.OTHER
        )

        val summary = BuyQueueAnalyzerEngine.analyzeMarketBuyQueues(
            stocks = listOf(bourseQueue, farabourseQueue, payehQueue, etfQueue, commodityQueue, optionContract, rightsIssue)
        )

        assertEquals(5, summary.liveBuyQueueCount)
        assertEquals(5, summary.items.size)
        assertEquals(1, summary.boardCounts[MarketBoard.BOURSE])
        assertEquals(1, summary.boardCounts[MarketBoard.FARABOURSE])
        assertEquals(1, summary.boardCounts[MarketBoard.PAYEH])
        assertEquals(1, summary.boardCounts[MarketBoard.ETF])
        assertEquals(1, summary.boardCounts[MarketBoard.COMMODITY_ENERGY])
        assertFalse(summary.items.any { it.stock.board == MarketBoard.OPTIONS || it.stock.board == MarketBoard.OTHER })
        assertTrue(summary.items.any { it.stock.insCode == "PY_1" && it.stock.tradeCount == 0 })
        assertTrue(summary.overallConclusionFa.contains("تفکیک بازارها:"))
        assertTrue(summary.overallConclusionFa.contains(MarketBoard.FARABOURSE.titleFa))
        assertTrue(summary.overallConclusionFa.contains(MarketBoard.PAYEH.titleFa))
        assertTrue(summary.overallConclusionFa.contains(MarketBoard.ETF.titleFa))
        assertTrue(summary.overallConclusionFa.contains(MarketBoard.COMMODITY_ENERGY.titleFa))
    }

    @Test
    fun `sandbox dataset covers live buy queues across all five market boards`() {
        val (rawItems, flows) = OfflineSandboxMarketProvider.buildRawMarket()
        val candlesMap = rawItems.associate { raw ->
            raw.insCode to OfflineSandboxMarketProvider.buildHistoricalCandles(raw.insCode, raw.lastPrice)
        }
        val snapshots = rawItems.map { raw ->
            SignalAndRadarEngine.buildSnapshot(
                raw = raw,
                flow = flows[raw.insCode]!!,
                sparkline = candlesMap[raw.insCode].orEmpty().takeLast(12).map { it.close }
            )
        }

        val summary = BuyQueueAnalyzerEngine.analyzeMarketBuyQueues(
            stocks = snapshots,
            candlesByInsCode = candlesMap
        )

        assertTrue((summary.boardCounts[MarketBoard.BOURSE] ?: 0) >= 1)
        assertTrue((summary.boardCounts[MarketBoard.FARABOURSE] ?: 0) >= 1)
        assertTrue((summary.boardCounts[MarketBoard.PAYEH] ?: 0) >= 1)
        assertTrue((summary.boardCounts[MarketBoard.ETF] ?: 0) >= 1)
        assertTrue((summary.boardCounts[MarketBoard.COMMODITY_ENERGY] ?: 0) >= 1)
    }

    @Test
    fun `order book buy queue helper handles tick tolerance, missing threshold, and empty order book fallback`() {
        // Tick rounding tolerance within 2 rials of static ceiling
        assertTrue(
            isOrderBookBuyQueue(
                orderBook = listOf(OrderBookLevel(1, 20, 5_000_000L, 10_698L, 0L, 0L, 0)),
                maxAllowedPrice = 10_700L,
                yesterdayPrice = 10_000L,
                lastPrice = 10_698L,
                maxPrice = 10_698L,
                tradeCount = 450,
                volume = 4_000_000L
            )
        )
        // Missing maxAllowedPrice == 0 fallback when order book ask is empty at strong gain
        assertTrue(
            isOrderBookBuyQueue(
                orderBook = listOf(OrderBookLevel(1, 18, 3_500_000L, 5_350L, 0L, 0L, 0)),
                maxAllowedPrice = 0L,
                yesterdayPrice = 5_000L,
                lastPrice = 5_350L,
                maxPrice = 5_350L,
                tradeCount = 200,
                volume = 2_000_000L
            )
        )
        // Empty order book locked at static ceiling fallback (e.g. cache or summary-only row)
        assertTrue(
            isOrderBookBuyQueue(
                orderBook = emptyList(),
                maxAllowedPrice = 10_700L,
                yesterdayPrice = 10_000L,
                lastPrice = 10_700L,
                maxPrice = 10_700L,
                tradeCount = 120,
                volume = 1_500_000L
            )
        )
        // Balanced order book with active ask below ceiling is NOT a buy queue
        assertFalse(
            isOrderBookBuyQueue(
                orderBook = listOf(OrderBookLevel(1, 15, 400_000L, 10_200L, 10_250L, 350_000L, 10)),
                maxAllowedPrice = 10_700L,
                yesterdayPrice = 10_000L,
                lastPrice = 10_200L,
                maxPrice = 10_280L,
                tradeCount = 900,
                volume = 6_000_000L
            )
        )
    }

    @Test
    fun `inferBoard preserves normal stocks ending in ح and accurately classifies payeh and commodity codes`() {
        assertEquals(
            MarketBoard.BOURSE,
            TsetmcJsonParser.inferBoard("IRO1FSLH0001", "فصلاح", "پتروشیمی فصلاح", 1, "300")
        )
        assertEquals(
            MarketBoard.OTHER,
            TsetmcJsonParser.inferBoard("IRR1FOLD0001", "فولادح", "حق تقدم فولاد مبارکه", 1, "400")
        )
        assertEquals(
            MarketBoard.PAYEH,
            TsetmcJsonParser.inferBoard("IRO7CHKN0001", "چکارن", "صنایع کارتن پلاست", 4, "313")
        )
        assertEquals(
            MarketBoard.COMMODITY_ENERGY,
            TsetmcJsonParser.inferBoard("IRK1SEKE0001", "سکه05", "گواهی سپرده سکه رفاه", 3, "316")
        )
    }

    private fun buildQueueStock(
        insCode: String,
        symbol: String,
        lastPrice: Long,
        yesterdayPrice: Long,
        maxAllowedPrice: Long,
        isBuyQueue: Boolean,
        bidVolume: Long,
        bidCount: Int,
        buyerVolume: Long,
        buyerCount: Int,
        sellerVolume: Long,
        sellerCount: Int,
        buyerValue: Long,
        sellerValue: Long,
        eps: Double,
        pe: Double,
        sectorPe: Double,
        dumpScore: Int = 8
    ): StockSnapshot {
        val orderBook = if (isBuyQueue) {
            listOf(OrderBookLevel(1, bidCount, bidVolume, maxAllowedPrice, 0L, 0L, 0))
        } else {
            listOf(OrderBookLevel(1, bidCount, bidVolume, lastPrice, lastPrice + 20L, 900_000L, 25))
        }
        return StockSnapshot(
            insCode = insCode,
            isin = "IRO1TEST0001",
            symbol = symbol,
            name = "شرکت تست $symbol",
            sectorName = "فراورده های نفتی",
            board = MarketBoard.BOURSE,
            openPrice = lastPrice,
            lastPrice = lastPrice,
            closingPrice = (yesterdayPrice * 1.05).roundToLong(),
            yesterdayPrice = yesterdayPrice,
            minPrice = (lastPrice * 0.99).roundToLong(),
            maxPrice = lastPrice,
            tradeCount = 1_850,
            volume = 18_000_000L,
            valueRial = 180_000_000_000L,
            baseVolume = 7_500_000L,
            avgVolume30 = 8_500_000L,
            eps = eps,
            pe = pe,
            sectorPe = sectorPe,
            totalShares = 8_000_000_000L,
            minAllowedPrice = (yesterdayPrice * 0.93).roundToLong(),
            maxAllowedPrice = maxAllowedPrice,
            orderBook = orderBook,
            clientFlow = ClientTypeFlow(
                buyIndividualVolume = buyerVolume,
                buyLegalVolume = 2_000_000L,
                sellIndividualVolume = sellerVolume,
                sellLegalVolume = 12_000_000L,
                buyIndividualCount = buyerCount,
                buyLegalCount = 8,
                sellIndividualCount = sellerCount,
                sellLegalCount = 12,
                buyIndividualValue = buyerValue,
                buyLegalValue = 20_000_000_000L,
                sellIndividualValue = sellerValue,
                sellLegalValue = 120_000_000_000L
            ),
            sparkline = listOf(9_500.0, 9_650.0, 9_800.0, yesterdayPrice.toDouble(), lastPrice.toDouble()),
            signal = SignalAssessment(
                score = 72,
                signalType = SignalType.BUY,
                entryPrice = lastPrice,
                stopLoss = (yesterdayPrice * 0.94).roundToLong(),
                target1 = (lastPrice * 1.12).roundToLong(),
                target2 = (lastPrice * 1.24).roundToLong(),
                riskRewardRatio = 2.4,
                reasons = listOf("تست")
            ),
            pumpScore = 62,
            dumpScore = dumpScore,
            pumpTriggers = emptyList(),
            dumpTriggers = emptyList()
        )
    }

    private fun buildCandlesWithTailQueues(
        totalCount: Int,
        basePrice: Double,
        tailQueueCount: Int,
        overheatedRunup: Boolean,
        lastClose: Double
    ): List<DailyCandle> {
        val list = mutableListOf<DailyCandle>()
        val preEnd = totalCount - tailQueueCount
        val queueEntryPrice = lastClose / Math.pow(1.05, tailQueueCount.toDouble())
        var p = basePrice
        val preSeries = mutableListOf<DailyCandle>()
        for (i in 0 until preEnd) {
            val drift = when {
                overheatedRunup && i >= preEnd - 12 -> 0.025
                !overheatedRunup && i >= preEnd - 12 -> -0.014
                else -> if (i % 2 == 0) 0.004 else -0.002
            }
            val open = p
            val close = (p * (1.0 + drift)).coerceAtLeast(100.0)
            preSeries.add(
                DailyCandle(
                    dateInt = 20260101 + i,
                    dateLabel = "روز ${i + 1}",
                    open = open,
                    high = maxOf(open, close) * 1.01,
                    low = minOf(open, close) * 0.99,
                    close = close,
                    last = close,
                    volume = 8_000_000L,
                    value = (8_000_000L * close).roundToLong(),
                    tradeCount = 1200
                )
            )
            p = close
        }
        val scale = if (p > 0.0) queueEntryPrice / p else 1.0
        preSeries.forEach { c ->
            list.add(
                c.copy(
                    open = c.open * scale,
                    high = c.high * scale,
                    low = c.low * scale,
                    close = c.close * scale,
                    last = c.last * scale
                )
            )
        }
        var qPrice = queueEntryPrice
        for (q in 0 until tailQueueCount) {
            val isVeryLast = q == tailQueueCount - 1
            val close = if (isVeryLast) lastClose else (qPrice * 1.05)
            list.add(
                DailyCandle(
                    dateInt = 20260101 + preEnd + q,
                    dateLabel = "صف ${q + 1}",
                    open = close * 0.997,
                    high = close,
                    low = close * 0.996,
                    close = close,
                    last = close,
                    volume = if (overheatedRunup) 3_500_000L else 19_000_000L,
                    value = (15_000_000L * close).roundToLong(),
                    tradeCount = 2400
                )
            )
            qPrice = close
        }
        return list
    }
}
