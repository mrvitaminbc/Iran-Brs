package com.example

import com.example.domain.ValueDiscoveryEngine
import com.example.model.ClientTypeFlow
import com.example.model.DailyCandle
import com.example.model.InvestmentHorizon
import com.example.model.MacroBetaKind
import com.example.model.MacroTicker
import com.example.model.MarketBoard
import com.example.model.MarketNewsItem
import com.example.model.MarketRegimeAssessment
import com.example.model.MarketRegimeKind
import com.example.model.MultiDayFlowSummary
import com.example.model.NewsImpact
import com.example.model.NewsSourceKind
import com.example.model.OrderBookLevel
import com.example.model.SectorRotationStat
import com.example.model.SignalAssessment
import com.example.model.SignalType
import com.example.model.StockSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValueDiscoveryEngineUnitTest {

    @Test
    fun `short term discovery rewards momentum, smart money, queue break and volume surge`() {
        val stock = buildStock(
            insCode = "SHORT_1",
            symbol = "فولاد_تست",
            lastPrice = 10_350L,
            closingPrice = 10_180L,
            yesterdayPrice = 10_000L,
            volume = 18_000_000L,
            avgVolume30 = 6_000_000L,
            valueRial = 185_000_000_000L,
            eps = 1_100.0,
            pe = 9.2,
            sectorPe = 9.5,
            buyerVolume = 14_000_000L,
            buyerCount = 140,
            sellerVolume = 6_000_000L,
            sellerCount = 150,
            buyerValue = 144_000_000_000L,
            sellerValue = 61_000_000_000L,
            isCodeToCode = true,
            isQueueBreak = true,
            velocity = 25_000_000.0
        )
        val candles = buildUptrendCandles(count = 60, startPrice = 8_400.0, step = 32.0, surgeLastVolume = true)
        val pick = ValueDiscoveryEngine.evaluateSingleStock(
            stock = stock,
            candles = candles,
            regime = neutralBullRegime()
        )

        assertNotNull(pick)
        val shortSuitability = pick!!.horizonScores[InvestmentHorizon.SHORT_TERM]
        assertNotNull(shortSuitability)
        assertTrue("Expected SHORT_TERM eligible, got $shortSuitability", shortSuitability!!.isEligible)
        assertTrue("Expected SHORT_TERM score >= 68, got ${shortSuitability.score}", shortSuitability.score >= 68)
        assertTrue("Support should be below price", pick.supportPrice in 1L until pick.stock.lastPrice)
        assertTrue("Target band should be above lastPrice", pick.targetRangeLow > pick.stock.lastPrice)
        assertTrue("Target high >= target low", pick.targetRangeHigh >= pick.targetRangeLow)
        assertTrue(pick.whyValuableReasons.isNotEmpty())
    }

    @Test
    fun `medium term discovery honors EMA trend, alpha vs index, sector rotation, multi-day inflow and news`() {
        val stock = buildStock(
            insCode = "MED_1",
            symbol = "فملی_تست",
            sectorName = "فلزات اساسی",
            lastPrice = 12_200L,
            closingPrice = 12_100L,
            yesterdayPrice = 11_900L,
            volume = 14_000_000L,
            avgVolume30 = 8_000_000L,
            valueRial = 170_000_000_000L,
            eps = 1_650.0,
            pe = 7.3,
            sectorPe = 9.2,
            buyerVolume = 10_500_000L,
            buyerCount = 120,
            sellerVolume = 6_000_000L,
            sellerCount = 130,
            buyerValue = 128_000_000_000L,
            sellerValue = 72_000_000_000L,
            sectorRank = 1
        )
        val stockCandles = buildUptrendCandles(count = 90, startPrice = 9_200.0, step = 33.0)
        val flatBenchmark = buildUptrendCandles(count = 90, startPrice = 2_500_000.0, step = 100.0)
        val multiDay = MultiDayFlowSummary(
            daysCount = 5,
            netMoney3DRial = 210_000_000_000L,
            netMoney5DRial = 340_000_000_000L,
            avgBuyerPower3D = 1.68,
            avgBuyerPower5D = 1.55,
            consecutiveInflowDays = 4,
            trendLabel = "ورود پایدار"
        )
        val sectorStat = SectorRotationStat(
            sectorName = "فلزات اساسی",
            symbolCount = 18,
            bullishCount = 14,
            netSmartMoneyRial = 900_000_000_000L,
            totalValueRial = 8_000_000_000_000L,
            avgChangePct = 2.4,
            avgBuyerPower = 1.75,
            rank = 1
        )
        val news = listOf(
            MarketNewsItem(
                id = "n1",
                title = "گزارش ماهانه رشد ۴۰ درصدی فروش صادراتی و تعدیل مثبت فملی_تست",
                summary = "بهبود حاشیه سود",
                publishDateTime = "1404/09/10 10:00",
                source = NewsSourceKind.CODAL,
                matchedSymbol = "فملی_تست",
                matchedInsCode = "MED_1",
                impact = NewsImpact.BULLISH_CATALYST,
                impactScore = 15
            )
        )

        val pick = ValueDiscoveryEngine.evaluateSingleStock(
            stock = stock,
            candles = stockCandles,
            benchmarkCandles = flatBenchmark,
            symbolNews = news,
            multiDayFlow = multiDay,
            sectorStat = sectorStat,
            regime = neutralBullRegime()
        )

        assertNotNull(pick)
        val med = pick!!.horizonScores[InvestmentHorizon.MEDIUM_TERM]!!
        assertTrue("Expected MEDIUM_TERM eligible, disqualifier=${med.disqualifierReason}", med.isEligible)
        assertTrue("Expected MEDIUM_TERM score >= 68, got ${med.score}", med.score >= 68)
        assertTrue((pick.rsAlphaPct ?: 0.0) > 5.0)
        assertTrue(pick.catalystNotes.isNotEmpty())
    }

    @Test
    fun `long term discovery favors intrinsic value, PE discount, dividend yield and macro alignment`() {
        val stock = buildStock(
            insCode = "LONG_1",
            symbol = "شبندر_تست",
            sectorName = "فراورده‌های نفتی",
            lastPrice = 10_000L,
            closingPrice = 10_000L,
            yesterdayPrice = 9_920L,
            volume = 9_000_000L,
            avgVolume30 = 6_500_000L,
            valueRial = 90_000_000_000L,
            eps = 2_000.0,
            pe = 5.0,
            sectorPe = 8.8,
            totalShares = 12_000_000_000L, // 120T Rial market cap
            buyerVolume = 5_500_000L,
            buyerCount = 100,
            sellerVolume = 4_000_000L,
            sellerCount = 105,
            buyerValue = 55_000_000_000L,
            sellerValue = 40_000_000_000L,
            macroBetaKind = MacroBetaKind.USD_EXPORT_LINKED
        )
        val candles = buildUptrendCandles(count = 70, startPrice = 8_600.0, step = 20.0)
        val codalDivNews = listOf(
            MarketNewsItem(
                id = "c1",
                title = "تصویب سود نقدی ۱۶۰۰ ریالی هر سهم در مجمع عادی شبندر_تست",
                summary = "تقسیم سود ۸۰ درصدی",
                publishDateTime = "1404/09/05 14:20",
                source = NewsSourceKind.CODAL,
                matchedSymbol = "شبندر_تست",
                matchedInsCode = "LONG_1",
                impact = NewsImpact.BULLISH_CATALYST,
                impactScore = 12
            )
        )
        val macros = listOf(
            MacroTicker(
                id = "price_dollar_rl",
                titleFa = "دلار آزاد",
                priceFormatted = "720,000",
                unitFa = "ریال",
                changePct = 1.4,
                sourceLabel = "تست"
            )
        )

        val pick = ValueDiscoveryEngine.evaluateSingleStock(
            stock = stock,
            candles = candles,
            symbolNews = codalDivNews,
            macroTickers = macros,
            regime = neutralBullRegime()
        )

        assertNotNull(pick)
        val longFit = pick!!.horizonScores[InvestmentHorizon.LONG_TERM]!!
        assertTrue("Expected LONG_TERM eligible, disqualifier=${longFit.disqualifierReason}", longFit.isEligible)
        assertTrue("Expected LONG_TERM score >= 68, got ${longFit.score}", longFit.score >= 68)
        assertTrue(pick.factors.fundamentalValueScore >= 70)
    }

    @Test
    fun `hard exclusion rules filter spoofing, dump traps, sell queues and loss-makers`() {
        val spoofed = buildStock(
            insCode = "SPOOF",
            symbol = "فیک",
            isFakeOrderBook = true
        )
        val dumping = buildStock(
            insCode = "DUMP",
            symbol = "ریزش",
            dumpScore = 64
        )
        val sellQueueTrap = buildStock(
            insCode = "SQUEUE",
            symbol = "صف_فروش",
            lastPrice = 9_500L,
            minAllowedPrice = 9_500L,
            isSellQueue = true,
            buyerVolume = 1_000_000L,
            sellerVolume = 5_000_000L
        )
        val lossMaker = buildStock(
            insCode = "LOSS",
            symbol = "زیانده",
            eps = -120.0,
            pe = null,
            sectorPe = 9.0,
            buyerVolume = 6_000_000L,
            sellerVolume = 2_000_000L
        )

        val discovered = ValueDiscoveryEngine.discoverOpportunities(
            stocks = listOf(spoofed, dumping, sellQueueTrap)
        )
        assertTrue("Expected spoof/dump/sell-queue stocks to be excluded", discovered.isEmpty())

        val detailLoss = ValueDiscoveryEngine.evaluateSingleStock(
            stock = lossMaker,
            allowDisqualifiedForDetail = true
        )
        assertNotNull(detailLoss)
        val medFit = detailLoss!!.horizonScores[InvestmentHorizon.MEDIUM_TERM]!!
        val longFit = detailLoss.horizonScores[InvestmentHorizon.LONG_TERM]!!
        assertFalse(medFit.isEligible)
        assertFalse(longFit.isEligible)
        assertEquals("برای سرمایه‌گذاری بلندمدت، سودآوری واقعی (EPS مثبت) الزامی است", longFit.disqualifierReason)
    }

    private fun neutralBullRegime() = MarketRegimeAssessment(
        kind = MarketRegimeKind.MODERATE_BULLISH,
        breadthRatioPct = 62.0,
        netMarketFlowMT = 450.0,
        buyQueueCount = 48,
        sellQueueCount = 12,
        signalGateNoteFa = "تعادل مثبت",
        scoreAdjustmentBuy = 2,
        minBullScoreThreshold = 58
    )

    private fun buildUptrendCandles(
        count: Int,
        startPrice: Double,
        step: Double,
        surgeLastVolume: Boolean = false
    ): List<DailyCandle> = (0 until count).map { i ->
        val close = startPrice + i * step + kotlin.math.sin(i * 0.7) * (step * 5.2)
        val vol = if (surgeLastVolume && i == count - 1) 4_800_000L else 1_200_000L + (i % 5) * 150_000L
        DailyCandle(
            dateInt = 20260101 + i,
            dateLabel = "D$i",
            open = close * 0.992,
            high = close * 1.015,
            low = close * 0.985,
            close = close,
            last = close,
            volume = vol,
            value = (close * vol).toLong(),
            tradeCount = 1_200
        )
    }

    private fun buildStock(
        insCode: String,
        symbol: String,
        sectorName: String = "فلزات اساسی",
        lastPrice: Long = 10_000L,
        closingPrice: Long = 10_000L,
        yesterdayPrice: Long = 9_800L,
        volume: Long = 8_000_000L,
        avgVolume30: Long = 5_000_000L,
        valueRial: Long = 80_000_000_000L,
        eps: Double? = 1_000.0,
        pe: Double? = 9.0,
        sectorPe: Double? = 10.0,
        totalShares: Long = 2_000_000_000L,
        minAllowedPrice: Long = 9_300L,
        maxAllowedPrice: Long = 10_700L,
        buyerVolume: Long = 6_000_000L,
        buyerCount: Int = 100,
        sellerVolume: Long = 4_000_000L,
        sellerCount: Int = 110,
        buyerValue: Long = 60_000_000_000L,
        sellerValue: Long = 40_000_000_000L,
        dumpScore: Int = 10,
        sectorRank: Int = 3,
        isCodeToCode: Boolean = false,
        isQueueBreak: Boolean = false,
        isFakeOrderBook: Boolean = false,
        isSellQueue: Boolean = false,
        velocity: Double = 6_000_000.0,
        macroBetaKind: MacroBetaKind = MacroBetaKind.DOMESTIC_RIAL
    ): StockSnapshot {
        val book = if (isSellQueue) {
            listOf(
                OrderBookLevel(
                    level = 1,
                    bidCount = 0,
                    bidVolume = 0L,
                    bidPrice = 0L,
                    askPrice = minAllowedPrice,
                    askVolume = 4_500_000L,
                    askCount = 90
                )
            )
        } else {
            listOf(
                OrderBookLevel(
                    level = 1,
                    bidCount = 32,
                    bidVolume = 1_800_000L,
                    bidPrice = lastPrice,
                    askPrice = lastPrice + 20L,
                    askVolume = 600_000L,
                    askCount = 14
                )
            )
        }

        return StockSnapshot(
            insCode = insCode,
            isin = "IRO1$insCode",
            symbol = symbol,
            name = "شرکت $symbol",
            sectorName = sectorName,
            board = MarketBoard.BOURSE,
            openPrice = yesterdayPrice,
            lastPrice = lastPrice,
            closingPrice = closingPrice,
            yesterdayPrice = yesterdayPrice,
            minPrice = (lastPrice * 0.96).toLong(),
            maxPrice = (lastPrice * 1.02).toLong(),
            tradeCount = 1_800,
            volume = volume,
            valueRial = valueRial,
            baseVolume = 3_000_000L,
            eps = eps,
            pe = pe,
            sectorPe = sectorPe,
            totalShares = totalShares,
            minAllowedPrice = minAllowedPrice,
            maxAllowedPrice = maxAllowedPrice,
            orderBook = book,
            clientFlow = ClientTypeFlow(
                buyIndividualVolume = buyerVolume,
                buyLegalVolume = 1_500_000L,
                sellIndividualVolume = sellerVolume,
                sellLegalVolume = 3_500_000L,
                buyIndividualCount = buyerCount,
                sellIndividualCount = sellerCount,
                buyIndividualValue = buyerValue,
                sellIndividualValue = sellerValue
            ),
            sparkline = listOf(9_700.0, 9_850.0, lastPrice.toDouble()),
            signal = SignalAssessment(
                score = 72,
                signalType = SignalType.BUY,
                technicalScore = 70,
                smartMoneyScore = 74,
                volumeSurgeScore = 68,
                fundamentalScore = 70,
                entryPrice = lastPrice,
                stopLoss = (lastPrice * 0.93).toLong(),
                target1 = (lastPrice * 1.10).toLong(),
                target2 = (lastPrice * 1.20).toLong(),
                riskRewardRatio = 2.1,
                reasons = listOf("روند متعادل")
            ),
            pumpScore = 64,
            dumpScore = dumpScore,
            pumpTriggers = emptyList(),
            dumpTriggers = emptyList(),
            avgVolume30 = avgVolume30,
            sectorRank = sectorRank,
            isCodeToCodeBullish = isCodeToCode,
            isQueueBreakDetected = isQueueBreak,
            isFakeOrderBookSuspected = isFakeOrderBook,
            macroBetaKind = macroBetaKind,
            intradayMoneyVelocityRialPerMin = velocity
        )
    }
}
