package com.example.domain

import com.example.model.BuyQueueAnalysisItem
import com.example.model.BuyQueueMarketSummary
import com.example.model.BuyQueueStreakStatus
import com.example.model.BuyQueueVerdict
import com.example.model.DailyCandle
import com.example.model.DivergenceKind
import com.example.model.MacroTicker
import com.example.model.MarketBoard
import com.example.model.MarketNewsItem
import com.example.model.MarketRegimeAssessment
import com.example.model.MarketRegimeKind
import com.example.model.MultiDayFlowSummary
import com.example.model.NewsImpact
import com.example.model.SectorRotationStat
import com.example.model.StockSnapshot
import com.example.model.TapeReadingAssessment
import com.example.model.TapeReadingMarketOverview
import com.example.model.TapeReadingPattern
import com.example.model.TapeReadingStockReport
import com.example.model.TechnicalIndicators
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Specialized analyzer for active Buy-Queue stocks and recent multi-day Buy-Queue streaks.
 * Evaluates smart-money backing, RSI/MACD/EMA/ADX/MFI/OBV/divergences, queue depth quality,
 * fundamental valuation, buy suitability verdict, upside target ceiling, and a holistic conclusion.
 */
object BuyQueueAnalyzerEngine {

    private val EXCLUDED_BOARDS = setOf(MarketBoard.OPTIONS, MarketBoard.OTHER)

    data class QueueStreakDetection(
        val isLiveBuyQueue: Boolean,
        val isNearCeilingForming: Boolean,
        val consecutiveDays: Int,
        val recentDaysIn7: Int,
        val streakStatus: BuyQueueStreakStatus?
    )

    fun selectBuyQueueScanCandidates(
        stocks: List<StockSnapshot>,
        maxCount: Int = 72
    ): List<StockSnapshot> {
        if (stocks.isEmpty()) return emptyList()
        val eligible = stocks.filter { s ->
            s.board !in EXCLUDED_BOARDS &&
                (s.lastPrice > 0L || s.yesterdayPrice > 0L) &&
                !(s.symbol.endsWith("ح") && (s.name.contains("حق تقدم") || s.isin.uppercase().startsWith("IRR")))
        }

        val liveQueues = eligible
            .filter { it.isBuyQueue }
            .sortedByDescending {
                val lvl1Val = (it.orderBook.firstOrNull()?.bidVolume ?: 0L).toDouble() *
                    (it.orderBook.firstOrNull()?.bidPrice ?: it.lastPrice)
                lvl1Val / 1_000_000_000.0 + it.clientFlow.buyerPowerRatio * 12.0 + it.valueRial / 10_000_000_000.0
            }

        val nearOrStrongMomentum = eligible
            .filter { s ->
                !s.isBuyQueue &&
                    !s.isSellQueue &&
                    !s.isPriceChangeAnomalous &&
                    (
                        (s.maxAllowedPrice > 0L && s.lastPrice >= (s.maxAllowedPrice * 0.980).toLong()) ||
                            s.isQueueBreakDetected ||
                            (s.tradeCount >= 1 && s.lastChangePct in 1.6..100.0 && s.clientFlow.buyerPowerRatio >= 1.2) ||
                            (s.tradeCount >= 1 && s.lastChangePct in 2.2..100.0)
                        )
            }
            .sortedByDescending {
                it.lastChangePct * 10.0 +
                    (if (it.isQueueBreakDetected) 18.0 else 0.0) +
                    it.clientFlow.buyerPowerRatio * 8.0 +
                    it.volumeToAvg30Ratio * 4.0
            }

        return (liveQueues + nearOrStrongMomentum)
            .distinctBy { it.insCode }
            .take(maxCount)
    }

    fun detectQueueStreak(
        stock: StockSnapshot,
        candles: List<DailyCandle>
    ): QueueStreakDetection {
        val isLive = stock.isBuyQueue
        val isNearCeiling = !isLive &&
            !stock.isSellQueue &&
            stock.maxAllowedPrice > 0L &&
            stock.lastPrice >= (stock.maxAllowedPrice * 0.990).toLong() &&
            stock.lastChangePct >= 1.6 &&
            (stock.orderBook.isEmpty() || stock.orderBookBidAskRatio >= 1.8)

        val minQueueGainPct = when (stock.board) {
            MarketBoard.PAYEH -> 1.8
            MarketBoard.ETF, MarketBoard.COMMODITY_ENERGY -> 2.8
            else -> 3.6
        }

        val barIsQueue = BooleanArray(candles.size)
        for (i in 1 until candles.size) {
            val prevClose = candles[i - 1].close
            val c = candles[i]
            if (prevClose <= 0.0 || c.close <= 0.0) continue
            val dayRetPct = ((c.close - prevClose) / prevClose) * 100.0
            val rangePct = ((c.high - c.low) / c.close) * 100.0
            val closeToHighPct = ((c.high - c.close) / c.close) * 100.0
            barIsQueue[i] = dayRetPct >= minQueueGainPct &&
                ((rangePct <= 1.25 && closeToHighPct <= 0.45) ||
                    (dayRetPct >= minQueueGainPct + 0.9 && rangePct <= 1.85 && closeToHighPct <= 0.35))
        }

        val lastCandle = candles.lastOrNull()
        val lastBarMatchesToday = lastCandle != null && stock.lastPrice > 0L && (
            abs(lastCandle.close - stock.closingPrice) <= max(2.0, stock.closingPrice * 0.015) &&
                abs(lastCandle.last - stock.lastPrice) <= max(2.0, stock.lastPrice * 0.015)
            )

        var consecutive = 0
        var recent7 = 0

        if (isLive) {
            consecutive = 1
            recent7 = 1
            val histEndIdx = if (lastBarMatchesToday) candles.lastIndex - 1 else candles.lastIndex
            var i = histEndIdx
            while (i >= 1 && barIsQueue[i]) {
                consecutive++
                i--
            }
            val start7 = max(1, histEndIdx - 5)
            for (k in start7..histEndIdx) {
                if (barIsQueue[k]) recent7++
            }
        } else {
            val histEndIdx = candles.lastIndex
            if (histEndIdx >= 1) {
                // Check trailing consecutive queue bars ending at last bar or one bar before (if today opened)
                val checkStart = if (barIsQueue[histEndIdx]) histEndIdx
                else if (histEndIdx >= 2 && barIsQueue[histEndIdx - 1]) histEndIdx - 1
                else -1
                if (checkStart >= 1) {
                    var i = checkStart
                    while (i >= 1 && barIsQueue[i]) {
                        consecutive++
                        i--
                    }
                }
                val start7 = max(1, histEndIdx - 6)
                for (k in start7..histEndIdx) {
                    if (barIsQueue[k]) recent7++
                }
            }
        }

        val streakStatus = when {
            isLive && consecutive >= 2 -> BuyQueueStreakStatus.MULTI_DAY_ACTIVE_STREAK
            !isLive && recent7 >= 1 -> BuyQueueStreakStatus.RECENT_QUEUE_OPENED
            isLive -> BuyQueueStreakStatus.TODAY_FRESH_QUEUE
            isNearCeiling -> BuyQueueStreakStatus.FORMING_NEAR_CEILING
            else -> null
        }

        return QueueStreakDetection(
            isLiveBuyQueue = isLive,
            isNearCeilingForming = isNearCeiling,
            consecutiveDays = consecutive,
            recentDaysIn7 = recent7,
            streakStatus = streakStatus
        )
    }

    fun analyzeMarketBuyQueues(
        stocks: List<StockSnapshot>,
        candlesByInsCode: Map<String, List<DailyCandle>> = emptyMap(),
        benchmarkCandles: List<DailyCandle> = emptyList(),
        newsItems: List<MarketNewsItem> = emptyList(),
        multiDayFlowByInsCode: Map<String, MultiDayFlowSummary> = emptyMap(),
        sectors: List<SectorRotationStat> = emptyList(),
        macroTickers: List<MacroTicker> = emptyList(),
        regime: MarketRegimeAssessment? = null
    ): BuyQueueMarketSummary {
        if (stocks.isEmpty()) {
            return BuyQueueMarketSummary(
                overallConclusionFa = "داده‌های بازار هنوز بارگذاری نشده است."
            )
        }

        val sectorByName = sectors.associateBy { it.sectorName }
        val newsByInsCode = newsItems
            .filter { !it.matchedInsCode.isNullOrBlank() }
            .groupBy { it.matchedInsCode!! }
        val newsBySymbol = newsItems
            .filter { !it.matchedSymbol.isNullOrBlank() }
            .groupBy { it.matchedSymbol!! }

        val items = mutableListOf<BuyQueueAnalysisItem>()
        for (stock in stocks) {
            if (stock.board in EXCLUDED_BOARDS) continue
            if (stock.symbol.endsWith("ح") && (stock.name.contains("حق تقدم") || stock.isin.uppercase().startsWith("IRR"))) continue
            if (stock.lastPrice <= 0L && stock.yesterdayPrice <= 0L) continue

            val candles = candlesByInsCode[stock.insCode].orEmpty()
            val detection = detectQueueStreak(stock, candles)
            if (detection.streakStatus == null) continue
            // Require at least 1 trade only if NOT an active live buy queue (locked buy queues can have 0..1 trades all day)
            if (!detection.isLiveBuyQueue && stock.tradeCount < 1 && candles.size < 2) continue

            val symNews = (newsByInsCode[stock.insCode].orEmpty() + newsBySymbol[stock.symbol].orEmpty())
                .distinctBy { it.id }

            val item = evaluateSingleBuyQueueStock(
                stock = stock,
                detection = detection,
                candles = candles,
                benchmarkCandles = benchmarkCandles,
                symbolNews = symNews,
                multiDayFlow = multiDayFlowByInsCode[stock.insCode],
                sectorStat = sectorByName[stock.sectorName],
                macroTickers = macroTickers,
                regime = regime
            )
            items.add(item)
        }

        val sortedItems = items.sortedWith(
            compareBy<BuyQueueAnalysisItem> {
                when (it.verdict) {
                    BuyQueueVerdict.BUYABLE_FRESH -> 0
                    BuyQueueVerdict.WATCH_ON_PULLBACK -> 1
                    BuyQueueVerdict.AVOID_OVERHEATED -> 2
                }
            }
                .thenByDescending { if (it.isLiveBuyQueue) 1 else 0 }
                .thenByDescending { it.consecutiveBuyQueueDays }
                .thenByDescending { it.suitabilityScore }
                .thenByDescending { it.queueValueRial }
        )

        val liveCount = sortedItems.count { it.isLiveBuyQueue }
        val multiDayCount = sortedItems.count { it.consecutiveBuyQueueDays >= 2 || it.recentBuyQueueDays7 >= 2 }
        val recentOpenedCount = sortedItems.count { it.streakStatus == BuyQueueStreakStatus.RECENT_QUEUE_OPENED }
        val buyableCount = sortedItems.count { it.verdict == BuyQueueVerdict.BUYABLE_FRESH }
        val watchCount = sortedItems.count { it.verdict == BuyQueueVerdict.WATCH_ON_PULLBACK }
        val avoidCount = sortedItems.count { it.verdict == BuyQueueVerdict.AVOID_OVERHEATED }
        val totalQueueRial = sortedItems.filter { it.isLiveBuyQueue }.sumOf { it.queueValueRial }
        val avgBp = if (sortedItems.isNotEmpty()) {
            sortedItems.map { it.stock.clientFlow.buyerPowerRatio }.average()
        } else 1.0

        val boardOrder = listOf(
            MarketBoard.BOURSE,
            MarketBoard.FARABOURSE,
            MarketBoard.PAYEH,
            MarketBoard.ETF,
            MarketBoard.COMMODITY_ENERGY
        )
        val boardCountsRaw = sortedItems.groupingBy { it.stock.board }.eachCount()
        val boardCounts = LinkedHashMap<MarketBoard, Int>().apply {
            boardOrder.forEach { b ->
                val c = boardCountsRaw[b] ?: 0
                if (c > 0) put(b, c)
            }
            boardCountsRaw.forEach { (b, c) ->
                if (b !in this && c > 0) put(b, c)
            }
        }

        val topSectors = sortedItems
            .groupBy { it.stock.sectorName }
            .entries
            .filter { it.key.isNotBlank() }
            .sortedByDescending { entry -> entry.value.size * 10 + entry.value.count { it.verdict == BuyQueueVerdict.BUYABLE_FRESH } * 5 }
            .take(3)
            .map { "${it.key} (${toFaNum(it.value.size)} نماد)" }

        val overallConclusion = buildOverallConclusion(
            items = sortedItems,
            liveCount = liveCount,
            multiDayCount = multiDayCount,
            recentOpenedCount = recentOpenedCount,
            buyableCount = buyableCount,
            watchCount = watchCount,
            avoidCount = avoidCount,
            totalQueueRial = totalQueueRial,
            avgBp = avgBp,
            topSectors = topSectors,
            boardCounts = boardCounts,
            regime = regime
        )

        val tapeOverview = buildMarketTapeReadingOverview(
            stocks = stocks,
            candlesByInsCode = candlesByInsCode
        )

        return BuyQueueMarketSummary(
            totalAnalyzedCount = sortedItems.size,
            liveBuyQueueCount = liveCount,
            multiDayStreakCount = multiDayCount,
            recentOpenedQueueCount = recentOpenedCount,
            buyableCount = buyableCount,
            watchPullbackCount = watchCount,
            avoidCount = avoidCount,
            totalQueueValueRial = totalQueueRial,
            avgBuyerPower = avgBp,
            topSectorsFa = topSectors,
            boardCounts = boardCounts,
            overallConclusionFa = overallConclusion,
            items = sortedItems,
            tapeReadingSummary = tapeOverview
        )
    }

    fun evaluateTapeReading(
        stock: StockSnapshot,
        candles: List<DailyCandle> = emptyList()
    ): TapeReadingAssessment {
        val buyerPerCapitaMT = stock.clientFlow.buyerPerCapitaRial / 10_000_000.0
        val sellerPerCapitaMT = stock.clientFlow.sellerPerCapitaRial / 10_000_000.0
        val bp = stock.clientFlow.buyerPowerRatio
        val avgVolCandles = if (candles.size >= 10) {
            candles.dropLast(1).takeLast(20).map { it.volume.toDouble() }.average()
        } else 0.0
        val volToAvg = when {
            stock.avgVolume30 > 0L -> stock.volumeToAvg30Ratio
            avgVolCandles > 0.0 -> stock.volume.toDouble() / avgVolCandles
            else -> stock.volumeToBaseRatio
        }
        val volToBase = stock.volumeToBaseRatio
        val tickDiv = stock.tickDivergencePct
        val bidAskRatio = stock.orderBookBidAskRatio
        val instBuyPct = stock.clientFlow.institutionalBuySharePct
        val instSellPct = stock.clientFlow.institutionalSellSharePct
        val velocityMTPerMin = stock.intradayMoneyVelocityRialPerMin / 10_000_000.0

        var score = 50.0
        val findings = mutableListOf<String>()
        var isTrapWarning = false

        // 1. Per-capita & Buyer Power
        when {
            bp >= 2.2 -> {
                score += 18.0
                findings += "برتری محسوس سرانه خرید (${dec1(buyerPerCapitaMT)} م.ت) به فروش (${dec1(sellerPerCapitaMT)} م.ت)"
            }
            bp >= 1.45 -> {
                score += 11.0
                findings += "قدرت خریدار مثبت (${dec1(bp)}x)"
            }
            bp <= 0.78 -> {
                score -= 18.0
                isTrapWarning = true
                findings += "ضعف سرانه خریدار در برابر فروشنده (${dec1(bp)}x)"
            }
        }

        // 2. Volume Surge & Base Volume Coverage
        when {
            volToAvg >= 2.0 && bp >= 1.3 -> {
                score += 13.0
                findings += "جهش حجم مشکوک ${dec1(volToAvg)}x میانگین همراه با برتری خریدار"
            }
            volToAvg >= 1.4 && bp >= 1.15 -> {
                score += 7.0
                findings += "تایید حجم معاملات (${dec1(volToAvg)}x میانگین)"
            }
            volToAvg >= 2.2 && bp < 0.85 -> {
                score -= 15.0
                isTrapWarning = true
                findings += "حجم مشکوک در سمت فروش (احتمال توزیع در تابلوی معاملات)"
            }
        }
        if (volToBase >= 1.0 && stock.lastChangePct >= 1.5) {
            score += 4.0
        }

        // 3. Institutional vs Individual Code-to-Code
        if (stock.isCodeToCodeBullish || (instSellPct >= 28.0 && bp >= 1.75)) {
            score += 12.0
            findings += "ردپای کدبه‌کد حقوقی به حقیقی (${dec1(instSellPct)}٪ عرضه حقوقی به خریداران درشت)"
        } else if (instBuyPct >= 35.0 && stock.lastChangePct in -3.5..1.5) {
            score += 7.0
            findings += "حمایت و جمع‌آوری حقوقی (${dec1(instBuyPct)}٪ خرید حقوقی)"
        }

        // 4. Tick Divergence (Last > Closing)
        when {
            tickDiv >= 1.0 -> {
                score += 8.0
                findings += "شکاف مثبت تیک (+${dec1(tickDiv)}٪ آخرین بالاتر از پایانی)"
            }
            tickDiv <= -1.2 -> {
                score -= 9.0
                findings += "فشار عرضه پایانی (آخرین معامله ${dec1(tickDiv)}٪ پایین‌تر از پایانی)"
            }
        }

        // 5. Order Book Depth, Queue Breaks & Fake Wall Trap
        if (stock.isQueueBreakDetected) {
            score += 11.0
            findings += "صف‌شکنی و بلع عرضه در ۵ ردیف عمق بازار"
        }
        when {
            stock.isFakeOrderBookSuspected -> {
                score -= 26.0
                isTrapWarning = true
                findings += "تله تابلوخوانی: ناپایداری یا حذف دیوار سفارش صوری"
            }
            bidAskRatio >= 2.2 -> {
                score += 7.0
                findings += "عدم تقارن تقاضا در عمق ۵ ردیف (${dec1(bidAskRatio)}x)"
            }
            bidAskRatio <= 0.55 -> {
                score -= 8.0
            }
        }

        // 6. Intraday Velocity / Queue Drain
        if (velocityMTPerMin >= 45.0) {
            score += 6.0
            findings += "شتاب لحظه‌ای ورود پول (+${dec1(velocityMTPerMin)} م.ت/دقیقه)"
        } else if (velocityMTPerMin <= -45.0) {
            score -= 8.0
            isTrapWarning = true
            findings += "شتاب خروج پول لحظه‌ای (${dec1(velocityMTPerMin)} م.ت/دقیقه)"
        }

        val finalScore = score.roundToInt().coerceIn(5, 99)
        val pattern = when {
            stock.isFakeOrderBookSuspected || (isTrapWarning && finalScore < 48) -> TapeReadingPattern.FAKE_WALL_TRAP
            stock.isCodeToCodeBullish || (instSellPct >= 28.0 && bp >= 1.75) -> TapeReadingPattern.CODE_TO_CODE_ACCUMULATION
            stock.isQueueBreakDetected -> TapeReadingPattern.QUEUE_BREAK_SWEEP
            volToAvg >= 2.0 && bp >= 1.35 -> TapeReadingPattern.SUSPICIOUS_BUY_VOLUME
            bp >= 1.65 && bidAskRatio >= 1.8 -> TapeReadingPattern.WHALE_DEMAND_BACKING
            instBuyPct >= 35.0 && finalScore >= 56 -> TapeReadingPattern.INSTITUTIONAL_SUPPORT
            else -> TapeReadingPattern.BALANCED_TAPE
        }

        val verdictFa = when (pattern) {
            TapeReadingPattern.CODE_TO_CODE_ACCUMULATION ->
                "تابلوخوانی صعودی ممتاز: کدبه‌کد و تجمیع سنگین حقیقی روی عرضه‌های حقوقی تایید می‌شود."
            TapeReadingPattern.QUEUE_BREAK_SWEEP ->
                "تابلوخوانی تهاجمی: خریداران درشت عرضه صف را بلعیده و کنترل ۵ ردیف عمق را گرفته‌اند."
            TapeReadingPattern.SUSPICIOUS_BUY_VOLUME ->
                "جهش حجم مشکوک مثبت: رشد حجم همراه با سرانه خرید سنگین و تیک مثبت است."
            TapeReadingPattern.WHALE_DEMAND_BACKING ->
                "پشتوانه واقعی تابلو: سرانه خریدار درشت و برتری عمق تقاضا از قیمت حمایت می‌کند."
            TapeReadingPattern.INSTITUTIONAL_SUPPORT ->
                "جمع‌آوری آرام حقوقی در محدوده تعادلی تابلو مشاهده می‌شود."
            TapeReadingPattern.FAKE_WALL_TRAP ->
                "هشدار تله تابلوخوانی: ضعف سرانه خریدار یا سفارش‌گذاری صوری؛ احتیاط در ورود ضروری است."
            TapeReadingPattern.BALANCED_TAPE ->
                "تابلوخوانی متعادل بدون ناهنجاری حجمی یا جریان پول غیرعادی."
        }

        return TapeReadingAssessment(
            score = finalScore,
            pattern = pattern,
            buyerPerCapitaMT = buyerPerCapitaMT,
            sellerPerCapitaMT = sellerPerCapitaMT,
            buyerPowerRatio = bp,
            volumeToAvgRatio = volToAvg,
            volumeToBaseRatio = volToBase,
            tickDivergencePct = tickDiv,
            bidAskImbalanceRatio = bidAskRatio,
            institutionalBuySharePct = instBuyPct,
            institutionalSellSharePct = instSellPct,
            moneyVelocityMTPerMin = velocityMTPerMin,
            isTrapWarning = isTrapWarning,
            findings = findings.distinct().take(4),
            verdictFa = verdictFa
        )
    }

    fun buildMarketTapeReadingOverview(
        stocks: List<StockSnapshot>,
        candlesByInsCode: Map<String, List<DailyCandle>> = emptyMap(),
        maxReports: Int = 25
    ): TapeReadingMarketOverview {
        val eligible = stocks.filter { s ->
            s.board !in EXCLUDED_BOARDS &&
                (s.lastPrice > 0L || s.yesterdayPrice > 0L) &&
                (s.tradeCount >= 2 || s.isBuyQueue) &&
                !(s.symbol.endsWith("ح") && (s.name.contains("حق تقدم") || s.isin.uppercase().startsWith("IRR")))
        }
        if (eligible.isEmpty()) {
            return TapeReadingMarketOverview(
                overallTapeSummaryFa = "داده‌های تابلوخوانی هنوز بارگذاری نشده است."
            )
        }

        val reports = eligible.mapNotNull { s ->
            val tape = evaluateTapeReading(s, candlesByInsCode[s.insCode].orEmpty())
            val isNotable = tape.pattern != TapeReadingPattern.BALANCED_TAPE ||
                tape.score >= 66 ||
                s.isBuyQueue ||
                tape.isTrapWarning
            if (!isNotable) return@mapNotNull null
            val hint = when {
                tape.isTrapWarning -> "احتیاط: ریسک تخلیه / تله سفارش"
                tape.score >= 76 -> "پتانسیل ادامه موج (+۸٪ تا +۲۰٪)"
                tape.score >= 62 -> "رصد ورود در تعادل (+۵٪ تا +۱۲٪)"
                else -> "جریان متعادل"
            }
            TapeReadingStockReport(
                stock = s,
                assessment = tape,
                targetUpsideHintFa = hint
            )
        }.sortedWith(
            compareByDescending<TapeReadingStockReport> {
                if (it.assessment.isTrapWarning) -1 else 1
            }
                .thenByDescending { it.assessment.score }
                .thenByDescending { it.assessment.buyerPowerRatio }
                .thenByDescending { it.stock.valueRial }
        )

        val codeToCodeCount = reports.count { it.assessment.pattern == TapeReadingPattern.CODE_TO_CODE_ACCUMULATION }
        val queueBreakCount = reports.count { it.assessment.pattern == TapeReadingPattern.QUEUE_BREAK_SWEEP }
        val suspiciousVolCount = reports.count { it.assessment.pattern == TapeReadingPattern.SUSPICIOUS_BUY_VOLUME }
        val trapCount = reports.count { it.assessment.pattern == TapeReadingPattern.FAKE_WALL_TRAP || it.assessment.isTrapWarning }
        val avgBp = eligible.map { it.clientFlow.buyerPowerRatio }.average()

        val topSyms = reports.filter { !it.assessment.isTrapWarning }
            .take(3)
            .joinToString("، ") { "${it.stock.symbol} (${it.assessment.pattern.badgeFa})" }

        val summaryText = buildString {
            append("تابلوخوانی کل بازار: از ${toFaNum(eligible.size)} نماد فعال، ")
            append("${toFaNum(codeToCodeCount)} کدبه‌کد صعودی، ")
            append("${toFaNum(queueBreakCount)} صف‌شکنی، ")
            append("${toFaNum(suspiciousVolCount)} جهش حجم مشکوک و ")
            append("${toFaNum(trapCount)} هشدار تله تابلو شناسایی شد.")
            if (topSyms.isNotBlank()) {
                append(" برترین ردپاهای تابلو: $topSyms.")
            }
        }

        return TapeReadingMarketOverview(
            scannedStocksCount = eligible.size,
            codeToCodeCount = codeToCodeCount,
            queueBreakCount = queueBreakCount,
            suspiciousVolumeCount = suspiciousVolCount,
            fakeWallTrapCount = trapCount,
            avgMarketBuyerPower = avgBp,
            overallTapeSummaryFa = summaryText,
            topReports = reports.take(maxReports)
        )
    }

    private fun evaluateSingleBuyQueueStock(
        stock: StockSnapshot,
        detection: QueueStreakDetection,
        candles: List<DailyCandle>,
        benchmarkCandles: List<DailyCandle>,
        symbolNews: List<MarketNewsItem>,
        multiDayFlow: MultiDayFlowSummary?,
        sectorStat: SectorRotationStat?,
        macroTickers: List<MacroTicker>,
        regime: MarketRegimeAssessment?
    ): BuyQueueAnalysisItem {
        val streakStatus = detection.streakStatus!!
        val hasCandles = candles.size >= 20
        val indicators = if (hasCandles) TechnicalIndicatorCalculator.calculateIndicators(candles) else null
        val fib = if (candles.size >= 15) TechnicalIndicatorCalculator.computeFibonacciLevels(candles) else null
        val divergences = if (candles.size >= 30) TechnicalIndicatorCalculator.detectDivergences(candles) else emptyList()
        val rsSeries = if (candles.size >= 20 && benchmarkCandles.size >= 20) {
            TechnicalIndicatorCalculator.computeRelativeStrengthVsIndex(candles, benchmarkCandles)
        } else null

        val hasBearishDiv = divergences.any {
            it.kind == DivergenceKind.BEARISH_RSI || it.kind == DivergenceKind.BEARISH_MACD
        }
        val hasBullishDiv = divergences.any {
            it.kind == DivergenceKind.BULLISH_RSI || it.kind == DivergenceKind.BULLISH_MACD
        }

        // Queue order-book quality metrics
        val lvl1 = stock.orderBook.firstOrNull()
        val bidLevelPrice = lvl1?.bidPrice?.takeIf { it > 0L } ?: stock.lastPrice
        val queueBidVolume = if (detection.isLiveBuyQueue) {
            stock.orderBook
                .filter { it.bidPrice >= (stock.maxAllowedPrice * 0.995).toLong() }
                .sumOf { it.bidVolume }
                .takeIf { it > 0L } ?: (lvl1?.bidVolume ?: 0L)
        } else {
            stock.orderBook.take(2).sumOf { it.bidVolume }
        }
        val queueValueRial = queueBidVolume * bidLevelPrice
        val bidOrderCount = if (detection.isLiveBuyQueue) {
            (lvl1?.bidCount ?: 0).coerceAtLeast(1)
        } else {
            stock.orderBook.take(2).sumOf { it.bidCount }.coerceAtLeast(1)
        }
        val avgBidPerOrderRial = queueValueRial.toDouble() / bidOrderCount
        val refAvgVol = when {
            stock.avgVolume30 > 0L -> stock.avgVolume30.toDouble()
            indicators != null && indicators.avgVolume20 > 0.0 -> indicators.avgVolume20
            stock.baseVolume > 0L -> stock.baseVolume.toDouble()
            else -> max(1.0, stock.volume.toDouble())
        }
        val queueToAvgVolRatio = queueBidVolume.toDouble() / max(1.0, refAvgVol)
        val volRatio = if (stock.avgVolume30 > 0L) stock.volumeToAvg30Ratio else stock.volumeToBaseRatio

        val bp = stock.clientFlow.buyerPowerRatio
        val netFlow = stock.clientFlow.netIndividualMoneyRial

        var score = 50.0
        val positives = mutableListOf<String>()
        val risks = mutableListOf<String>()

        // 1. Smart Money & Flow Assessment
        when {
            bp >= 2.5 -> {
                score += 18.0
                positives += "قدرت خریدار بسیار پرشتاب (${dec1(bp)}x) نشان‌دهنده ورود پول هوشمند واقعی"
            }
            bp >= 1.7 -> {
                score += 13.0
                positives += "قدرت خریدار قوی (${dec1(bp)}x) با برتری سرانه خریداران حقیقی"
            }
            bp >= 1.3 -> {
                score += 7.0
                positives += "قدرت خریدار مثبت (${dec1(bp)}x)"
            }
            bp < 0.95 -> {
                score -= 16.0
                risks += "قدرت خریدار ضعیف (${dec1(bp)}x)؛ احتمال حمایت صوری یا عرضه در صف"
            }
        }

        if (netFlow >= 20_000_000_000L) {
            score += 9.0
            positives += "ورود خالص نقدینگی حقیقی چشمگیر (${compactTomans(netFlow)})"
        } else if (netFlow > 0L) {
            score += 4.0
        } else if (netFlow < -5_000_000_000L) {
            score -= 13.0
            risks += "خروج خالص پول حقیقی (${compactTomans(netFlow)}) هم‌زمان با قفل صف/نوسان"
        }

        if (multiDayFlow != null) {
            if (multiDayFlow.consecutiveInflowDays >= 2 && multiDayFlow.netMoney3DRial > 0L) {
                score += 8.0
                positives += "تداوم ورود پول هوشمند در ${toFaNum(multiDayFlow.consecutiveInflowDays)} روز اخیر"
            } else if (multiDayFlow.netMoney5DRial < 0L && multiDayFlow.avgBuyerPower5D < 0.95) {
                score -= 9.0
                risks += "برآیند جریان پول ۵ روزه همچنان منفی است"
            }
        }

        if (stock.isCodeToCodeBullish || stock.isQueueBreakDetected) {
            score += 7.0
            positives += "ردپای کدبه‌کد صعودی یا جمع‌آوری عرضه‌ها قبل از صف"
        }

        // Queue Depth & Fake Wall Check
        if (detection.isLiveBuyQueue) {
            when {
                stock.isFakeOrderBookSuspected -> {
                    score -= 26.0
                    risks += "هشدار صف فیک / سفارش‌های نمایشی پرریسک در تابلو"
                }
                avgBidPerOrderRial >= 3_500_000_000.0 && queueToAvgVolRatio >= 0.4 -> {
                    score += 7.0
                    positives += "چینش صف با سرانه سفارش سنگین (${compactTomans(avgBidPerOrderRial.roundToLong())} هر کد)"
                }
                avgBidPerOrderRial < 350_000_000.0 && bp < 1.25 -> {
                    score -= 7.0
                    risks += "صف عمدتاً خرد و متکی بر هیجان با سرانه پایین سفارش‌ها"
                }
            }
            if (queueToAvgVolRatio >= 2.5 && detection.consecutiveDays <= 2 && bp >= 1.5) {
                score += 5.0
                positives += "نسبت حجم صف به میانگین ماه (${dec1(queueToAvgVolRatio)}x) بیانگر تقاضای قفل‌کننده قوی"
            }
        } else if (streakStatus == BuyQueueStreakStatus.RECENT_QUEUE_OPENED) {
            if (bp >= 1.35 && netFlow > 0L) {
                score += 7.0
                positives += "صف خرید روزهای اخیر با حفظ قدرت خریدار متعادل و قابل معامله شده است"
            } else if (bp < 0.95) {
                score -= 10.0
                risks += "پس از باز شدن صف اخیر، برتری با فروشندگان و فشار عرضه است"
            }
        }

        // 2. Technicals, RSI & Indicators
        val rsi = indicators?.rsi14 ?: estimateRsiFallback(stock)
        when {
            rsi in 48.0..68.0 -> {
                score += 14.0
                positives += "اندیکاتور RSI در ناحیه طلایی مومنتوم (${dec1(rsi)}) بدون اشباع خرید"
            }
            rsi in 68.1..75.0 -> {
                score += 5.0
                positives += "مومنتوم قوی با RSI=${dec1(rsi)} (نزدیک به آستانه اشباع، نیازمند حد سود پله‌ای)"
            }
            rsi in 75.1..81.0 -> {
                score -= 9.0
                risks += "RSI در محدوده اشباع خرید (${dec1(rsi)})؛ ریسک باز شدن ناگهانی صف و اصلاح"
            }
            rsi > 81.0 -> {
                score -= 20.0
                risks += "اشباع شدید خرید (RSI=${dec1(rsi)})؛ ورود در سقف صف با ریسک قفل اصلاح همراه است"
            }
            rsi < 45.0 -> {
                score += 4.0
                positives += "برگشت مومنتوم از کف قیمتی (RSI=${dec1(rsi)})"
            }
        }

        val trendAligned = if (indicators != null) {
            indicators.ema9 > indicators.ema20 && stock.lastPrice.toDouble() >= indicators.ema20
        } else {
            stock.lastChangePct > 0.0 && stock.lastPrice >= stock.closingPrice
        }

        if (indicators != null) {
            if (indicators.macdHistogram > 0.0 && indicators.macdLine > indicators.macdSignal) {
                score += 8.0
                positives += "تایید کراس و هیستوگرام مثبت MACD"
            } else if (indicators.macdHistogram < 0.0) {
                score -= 6.0
                risks += "هیستوگرام MACD هنوز وارد فاز مثبت پایدار نشده است"
            }

            if (indicators.ema9 > indicators.ema20 && indicators.ema20 > indicators.ema50) {
                score += 7.0
                positives += "آرایش صعودی کامل میانگین‌ها (EMA 9 > 20 > 50)"
            } else if (trendAligned) {
                score += 4.0
            }

            if (indicators.adx14 >= 22.0) {
                score += 5.0
                positives += "قدرت روند تاییدشده با ADX=${dec1(indicators.adx14)}"
            }

            if (indicators.mfi14 > 84.0) {
                score -= 6.0
                risks += "شاخص جریان پول MFI (${dec1(indicators.mfi14)}) در ناحیه داغ"
            } else if (indicators.mfi14 in 50.0..79.0 && indicators.obvTrendRising) {
                score += 5.0
                positives += "هم‌راستایی MFI سالم (${dec1(indicators.mfi14)}) و صعودی بودن OBV"
            }
        }

        if (hasBearishDiv) {
            score -= 14.0
            risks += "هشدار واگرایی منفی اندیکاتوری (احتمال ضعف روند در سقف)"
        } else if (hasBullishDiv) {
            score += 6.0
            positives += "پشتوانه واگرایی مثبت در ساختار تکنیکال"
        }

        if (rsSeries != null && rsSeries.isOutperforming && rsSeries.rsReturnDeltaPct >= 2.0) {
            score += 5.0
            positives += "قدرت نسبی برتر نسبت به شاخص (+${dec1(rsSeries.rsReturnDeltaPct)}٪ آلفا)"
        }

        // Streak Stretch vs Freshness Check
        if (detection.consecutiveDays >= 4) {
            score -= if (rsi >= 75.0) 14.0 else 7.0
            risks += "تداوم ${toFaNum(detection.consecutiveDays)} روز صف متوالی؛ ریسک عرضه سنگین شناسایی سود وجود دارد"
        } else if (detection.consecutiveDays in 2..3 && bp >= 1.45 && rsi <= 73.0) {
            score += 5.0
            positives += "تداوم صف ${toFaNum(detection.consecutiveDays)} روزه با ساختار سالم و جریان تقاضای قوی"
        } else if (detection.isLiveBuyQueue && detection.consecutiveDays == 1) {
            positives += "صف خرید تازه روز اول (فاصله کمتر تا حمایت معتبر)"
        }

        // 3. Fundamentals, Sector, Catalysts & Dump Risk
        val isEquity = stock.board != MarketBoard.ETF && stock.board != MarketBoard.COMMODITY_ENERGY
        val pe = stock.computedPe
        val secPe = stock.sectorPe ?: 10.0
        if (isEquity) {
            when {
                (stock.eps ?: 0.0) > 0.0 && pe != null && pe in 1.0..(secPe * 1.1) -> {
                    score += 8.0
                    positives += "ارزندگی بنیادی و سودآوری مثبت (P/E=${dec1(pe)} در برابر گروه ${dec1(secPe)})"
                }
                (stock.eps ?: 0.0) <= 0.0 -> {
                    score -= 10.0
                    risks += "نماد زیان‌ده (EPS منفی/صفر)؛ ریسک سفته‌بازی بدون پشتوانه سودآوری"
                }
                pe != null && pe > max(26.0, secPe * 1.65) -> {
                    score -= 11.0
                    risks += "نسبت P/E بالا (${dec1(pe)}) نسبت به میانگین صنعت (${dec1(secPe)})"
                }
            }
        } else if (stock.board == MarketBoard.ETF && stock.etfNavBubblePct != null) {
            val bubble = stock.etfNavBubblePct
            if (bubble <= 0.5) {
                score += 7.0
                positives += "معامله صندوق بدون حباب منفی/مثبت غیرمنطقی نسبت به NAV (${dec1(bubble)}٪)"
            } else if (bubble >= 2.5) {
                score -= 15.0
                risks += "حباب مثبت بالا (${dec1(bubble)}٪ بالای NAV ابطال) — نامناسب برای ورود"
            }
        }

        if (sectorStat != null && sectorStat.rank in 1..4) {
            score += 5.0
            positives += "حضور در صنعت پیشرو (رتبه ${toFaNum(sectorStat.rank)} چرخش نقدینگی)"
        }

        val bullishNews = symbolNews.count { it.impact == NewsImpact.BULLISH_CATALYST }
        val bearishNews = symbolNews.count { it.impact == NewsImpact.BEARISH_RISK }
        if (bullishNews > 0 || stock.newsImpactDelta > 0) {
            score += 5.0
            positives += "پشتوانه خبر/اطلاعیه کدال مثبت"
        }
        if (bearishNews > 0 || stock.newsImpactDelta <= -8) {
            score -= 10.0
            risks += "هشدار خبری یا ابهام شفاف‌سازی در کدال"
        }

        if (stock.dumpScore >= 50) {
            score -= 22.0
            risks += "هشدار بالای الگوریتم توزیع و تخلیه (امتیاز ریسک ${toFaNum(stock.dumpScore)})"
        }
        val isZeroSupplyLockedQueue = detection.isLiveBuyQueue && stock.tradeCount <= 2 && queueValueRial >= 5_000_000_000L
        if (isZeroSupplyLockedQueue) {
            score += 5.0
            positives += "قفل کامل صف خرید از ابتدا بدون عرضه فروشندگان (${compactTomans(queueValueRial)})"
        } else if (stock.isLowLiquidity || (stock.valueRial < 2_000_000_000L && queueValueRial < 5_000_000_000L)) {
            score -= 8.0
            risks += "نقدشوندگی و عمق معاملاتی پایین"
        }

        regime?.let {
            if (it.kind == MarketRegimeKind.STRONG_BULLISH) score += 3.0
            else if (it.kind == MarketRegimeKind.BEARISH_PRESSURE) score -= 5.0
        }

        val tapeReading = evaluateTapeReading(stock, candles)
        if (tapeReading.score >= 72) {
            score += 5.0
            positives += "تایید تابلوخوانی: ${tapeReading.pattern.badgeFa} (سرانه خرید ${dec1(tapeReading.buyerPerCapitaMT)} م.ت)"
        } else if (tapeReading.isTrapWarning) {
            score -= 8.0
            risks += "هشدار تابلوخوانی: ${tapeReading.verdictFa}"
        }

        val finalScore = score.roundToInt().coerceIn(5, 99)

        // Verdict Gate
        val overheatedBubble = stock.board == MarketBoard.ETF && (stock.etfNavBubblePct ?: 0.0) >= 3.0
        val verdict = when {
            stock.isFakeOrderBookSuspected ||
                stock.dumpScore >= 52 ||
                overheatedBubble ||
                (rsi >= 80.0 && detection.consecutiveDays >= 3) ||
                (bp < 0.92 && netFlow < 0L) ||
                finalScore < 48 -> BuyQueueVerdict.AVOID_OVERHEATED

            finalScore >= 65 &&
                rsi <= 73.5 &&
                detection.consecutiveDays <= 3 &&
                !hasBearishDiv &&
                !tapeReading.isTrapWarning &&
                (bp >= 1.30 || stock.isCodeToCodeBullish || (multiDayFlow?.consecutiveInflowDays ?: 0) >= 2) -> BuyQueueVerdict.BUYABLE_FRESH

            else -> BuyQueueVerdict.WATCH_ON_PULLBACK
        }

        // Support & Growth Target Projection
        val (supportPrice, conservativeTarget, optimisticTarget, targetBasisFa) = computeGrowthTargets(
            stock = stock,
            indicators = indicators,
            fibLevels = fib?.levels?.map { it.ratio to it.price }.orEmpty(),
            verdict = verdict,
            consecutiveDays = detection.consecutiveDays,
            rsi = rsi
        )

        val lowPct = if (stock.lastPrice > 0L) {
            ((conservativeTarget - stock.lastPrice).toDouble() / stock.lastPrice) * 100.0
        } else 6.0
        val highPct = if (stock.lastPrice > 0L) {
            ((optimisticTarget - stock.lastPrice).toDouble() / stock.lastPrice) * 100.0
        } else 14.0

        val smartSummary = buildString {
            append("قدرت خریدار ${dec1(bp)}x")
            append(" | خالص حقیقی ${compactTomans(netFlow)}")
            if (detection.isLiveBuyQueue && queueValueRial > 0L) {
                append(" | ارزش صف ${compactTomans(queueValueRial)}")
            }
            if (multiDayFlow != null && multiDayFlow.consecutiveInflowDays >= 2) {
                append(" | ${toFaNum(multiDayFlow.consecutiveInflowDays)} روز ورود پیاپی")
            }
        }

        val techSummary = buildString {
            append("RSI(14)=${dec1(rsi)}")
            if (indicators != null) {
                append(if (indicators.macdHistogram > 0) " • MACD صعودی" else " • MACD خنثی/نزولی")
                append(if (trendAligned) " • بالای EMA20" else " • زیر/روی میانگین")
                append(" • ADX=${dec1(indicators.adx14)}")
            } else {
                append(" • برآورد کوتاه (برای تایید کندلی اسکن بزنید)")
            }
        }

        val conclusionFa = buildSingleStockConclusion(
            stock = stock,
            streakStatus = streakStatus,
            detection = detection,
            verdict = verdict,
            rsi = rsi,
            bp = bp,
            tapePattern = tapeReading.pattern,
            supportPrice = supportPrice,
            conservativeTarget = conservativeTarget,
            optimisticTarget = optimisticTarget,
            lowPct = lowPct,
            highPct = highPct,
            risks = risks
        )

        val bbUpperBreakout = indicators != null &&
            indicators.bollingerUpper > 0.0 &&
            stock.lastPrice.toDouble() >= indicators.bollingerUpper * 0.995

        return BuyQueueAnalysisItem(
            stock = stock,
            streakStatus = streakStatus,
            isLiveBuyQueue = detection.isLiveBuyQueue,
            consecutiveBuyQueueDays = detection.consecutiveDays,
            recentBuyQueueDays7 = detection.recentDaysIn7,
            queueValueRial = queueValueRial,
            queueToAvgVolumeRatio = queueToAvgVolRatio,
            avgBidPerOrderRial = avgBidPerOrderRial,
            verdict = verdict,
            suitabilityScore = finalScore,
            hasCandleVerification = hasCandles,
            rsi14 = rsi,
            macdHistogram = indicators?.macdHistogram,
            adx14 = indicators?.adx14,
            mfi14 = indicators?.mfi14,
            bollingerUpperBreakout = bbUpperBreakout,
            obvRising = indicators?.obvTrendRising ?: false,
            trendAligned = trendAligned,
            rsAlphaPct = rsSeries?.rsReturnDeltaPct,
            hasBearishDivergence = hasBearishDiv,
            multiDayFlow = multiDayFlow,
            tapeReading = tapeReading,
            supportPrice = supportPrice,
            conservativeTargetPrice = conservativeTarget,
            optimisticTargetPrice = optimisticTarget,
            expectedUpsideLowPct = lowPct,
            expectedUpsideHighPct = highPct,
            targetBasisFa = targetBasisFa,
            smartMoneySummaryFa = smartSummary,
            technicalSummaryFa = techSummary,
            positiveFactors = positives.distinct().take(5),
            riskWarnings = risks.distinct().take(4),
            conclusionFa = conclusionFa
        )
    }

    private data class TargetComputation(
        val supportPrice: Long,
        val conservativeTarget: Long,
        val optimisticTarget: Long,
        val basisFa: String
    )

    private fun computeGrowthTargets(
        stock: StockSnapshot,
        indicators: TechnicalIndicators?,
        fibLevels: List<Pair<Double, Double>>,
        verdict: BuyQueueVerdict,
        consecutiveDays: Int,
        rsi: Double
    ): TargetComputation {
        val last = stock.lastPrice.coerceAtLeast(100L)

        // Support calculation
        val s1 = indicators?.support1?.takeIf { it in (last * 0.78)..(last * 0.99) }
        val ema20 = indicators?.ema20?.takeIf { it in (last * 0.78)..(last * 0.99) }
        val valLow = indicators?.valueAreaLow?.takeIf { it in (last * 0.80)..(last * 0.99) }
        val support = listOfNotNull(s1, ema20, valLow).maxOrNull()?.roundToLong()
            ?: stock.signal.stopLoss.takeIf { it in 1L until last }
            ?: (last * 0.93).roundToLong()

        // Technical / Fundamental / ATR anchors above current price
        val basisParts = mutableListOf<String>()
        val candidates = mutableListOf<Double>()

        indicators?.resistance1?.takeIf { it > last * 1.04 && it <= last * 1.38 }?.let {
            candidates.add(it)
            basisParts.add("مقاومت R1")
        }
        indicators?.resistance2?.takeIf { it > last * 1.07 && it <= last * 1.50 }?.let {
            candidates.add(it)
            basisParts.add("مقاومت R2")
        }
        val fibExt = fibLevels.firstOrNull { (r, p) -> r >= 1.5 && p > last * 1.06 && p <= last * 1.55 }
        if (fibExt != null) {
            candidates.add(fibExt.second)
            basisParts.add("اکستنشن ۱.۶۱۸ فیبوناچی")
        }
        if (indicators != null && indicators.atr14 > 0.0) {
            val atrSwing1 = last + indicators.atr14 * if (verdict == BuyQueueVerdict.BUYABLE_FRESH) 3.6 else 2.4
            val atrSwing2 = last + indicators.atr14 * if (verdict == BuyQueueVerdict.BUYABLE_FRESH) 6.2 else 4.0
            candidates.add(atrSwing1)
            candidates.add(atrSwing2)
            basisParts.add("دامنه ATR نوسان")
        }

        val pe = stock.computedPe
        val secPe = stock.sectorPe ?: 10.0
        if (stock.board != MarketBoard.ETF && (stock.eps ?: 0.0) > 0.0 && pe != null && pe > 0.0 && secPe > pe * 1.05) {
            val fairValue = ((stock.eps ?: 0.0) * secPe).coerceAtMost(last * 1.48)
            if (fairValue > last * 1.06) {
                candidates.add(fairValue)
                basisParts.add("تعدیل P/E تا میانگین گروه")
            }
        }

        val streakHeadroomCap = when {
            verdict == BuyQueueVerdict.AVOID_OVERHEATED || rsi >= 80.0 -> 1.12
            consecutiveDays >= 4 -> 1.18
            verdict == BuyQueueVerdict.BUYABLE_FRESH && rsi <= 68.0 -> 1.32
            else -> 1.24
        }

        val minConsMult = when (verdict) {
            BuyQueueVerdict.BUYABLE_FRESH -> 1.09
            BuyQueueVerdict.WATCH_ON_PULLBACK -> 1.06
            BuyQueueVerdict.AVOID_OVERHEATED -> 1.04
        }
        val maxConsMult = (streakHeadroomCap - 0.06).coerceAtLeast(minConsMult + 0.02)

        val validSorted = candidates.filter { it > last * 1.03 }.sorted()
        val rawLow = validSorted.firstOrNull() ?: (last * ((minConsMult + maxConsMult) / 2.0))
        val conservative = rawLow
            .coerceIn(last * minConsMult, last * maxConsMult)
            .roundToLong()

        val rawHigh = validSorted.lastOrNull()?.takeIf { it > conservative * 1.03 }
            ?: (conservative * if (verdict == BuyQueueVerdict.BUYABLE_FRESH) 1.11 else 1.07)
        val optimistic = rawHigh
            .coerceIn(
                (conservative * 1.04),
                (last * streakHeadroomCap).coerceAtLeast(conservative * 1.05)
            )
            .roundToLong()

        val basisText = if (basisParts.isNotEmpty()) {
            "بر پایه ${basisParts.distinct().take(3).joinToString("، ")}"
        } else {
            "برآورد دامنه مومنتوم صف و حدود مقاومتی کلاسیک"
        }

        return TargetComputation(
            supportPrice = support,
            conservativeTarget = conservative,
            optimisticTarget = optimistic,
            basisFa = basisText
        )
    }

    private fun buildSingleStockConclusion(
        stock: StockSnapshot,
        streakStatus: BuyQueueStreakStatus,
        detection: QueueStreakDetection,
        verdict: BuyQueueVerdict,
        rsi: Double,
        bp: Double,
        tapePattern: TapeReadingPattern,
        supportPrice: Long,
        conservativeTarget: Long,
        optimisticTarget: Long,
        lowPct: Double,
        highPct: Double,
        risks: List<String>
    ): String {
        val targetSpanText = "محدوده ${priceText(conservativeTarget)} تا ${priceText(optimisticTarget)} ریال (+${dec1(lowPct)} تا +${dec1(highPct)}٪)"
        val streakText = when (streakStatus) {
            BuyQueueStreakStatus.MULTI_DAY_ACTIVE_STREAK ->
                "${toFaNum(detection.consecutiveDays)} روز صف خرید متوالی"
            BuyQueueStreakStatus.TODAY_FRESH_QUEUE ->
                "صف خرید تازه امروز"
            BuyQueueStreakStatus.RECENT_QUEUE_OPENED ->
                "${toFaNum(detection.recentDaysIn7)} روز صف خرید در هفته اخیر (اکنون در تعادل)"
            BuyQueueStreakStatus.FORMING_NEAR_CEILING ->
                "در آستانه قفل صف خرید"
        }

        return when (verdict) {
            BuyQueueVerdict.BUYABLE_FRESH -> {
                "نتیجه‌گیری: با $streakText، الگوی تابلوخوانی «${tapePattern.badgeFa}» (قدرت خریدار ${dec1(bp)}x) و RSI متعادل (${dec1(rsi)})، ${stock.symbol} برای خرید مناسب ارزیابی می‌شود. در صورت تداوم تقاضا توان رشد تا $targetSpanText را دارد (حمایت معتبر: ${priceText(supportPrice)} ریال)."
            }
            BuyQueueVerdict.WATCH_ON_PULLBACK -> {
                val mainRisk = risks.firstOrNull() ?: "نزدیک شدن به سطوح مقاومتی/اشباع"
                "نتیجه‌گیری: پس از $streakText و با وضعیت تابلوخوانی «${tapePattern.badgeFa}»، به دلیل $mainRisk تعقیب صف در اوج توصیه نمی‌شود و بهتر است در تعادل نزدیک ${priceText(supportPrice)} ریال پله‌ای بررسی شود. سقف رشد محتمل در سناریوی تداوم موج: $targetSpanText."
            }
            BuyQueueVerdict.AVOID_OVERHEATED -> {
                val mainRisk = risks.firstOrNull() ?: "اشباع شدید RSI و ضعف جریان پول واقعی"
                "نتیجه‌گیری: علی‌رغم $streakText، با سیگنال تابلوخوانی «${tapePattern.badgeFa}» و به علت $mainRisk، ورود در قیمت فعلی پرریسک و نامناسب است. حداکثر هدف کوتاه‌مدت در صورت ادامه هیجان ${priceText(conservativeTarget)} ریال است؛ حفظ انضباط حد ضرر ضروری است."
            }
        }
    }

    private fun buildOverallConclusion(
        items: List<BuyQueueAnalysisItem>,
        liveCount: Int,
        multiDayCount: Int,
        recentOpenedCount: Int,
        buyableCount: Int,
        watchCount: Int,
        avoidCount: Int,
        totalQueueRial: Long,
        avgBp: Double,
        topSectors: List<String>,
        boardCounts: Map<MarketBoard, Int>,
        regime: MarketRegimeAssessment?
    ): String {
        if (items.isEmpty()) {
            return "در لحظه فعلی هیچ نماد واجد شرایطی در صف خرید فعال یا صف‌دار در روزهای اخیر در بازارهای بورس، فرابورس، پایه و صندوق‌ها شناسایی نشد. با اجرای اسکن عمیق یا بروزرسانی تابلو، تشکیل صف‌های جدید بررسی می‌شود."
        }

        val topBuyable = items.filter { it.verdict == BuyQueueVerdict.BUYABLE_FRESH }
            .take(3)
            .joinToString("، ") { "${it.stock.symbol} (+${dec1(it.expectedUpsideHighPct)}٪)" }

        val tone = when {
            buyableCount >= max(2, items.size / 3) && avgBp >= 1.5 ->
                "موج صف‌های خرید فعلی از پشتوانه واقعی پول هوشمند و ساختار تکنیکال سالم برخوردار است"
            avoidCount > buyableCount && items.size >= 3 ->
                "بخش قابل‌توجهی از صف‌های فعلی به ناحیه اشباع RSI یا هیجان خرد رسیده و ریسک عرضه در تعقیب سقف‌ها بالاست"
            else ->
                "بازار صف‌های خرید گزینشی است؛ تنها نمادهای دارای ورود پول واقعی و RSI زیر ۷۳ ارزش ورود دارند"
        }

        val boardPart = if (boardCounts.isNotEmpty()) {
            val parts = boardCounts.entries.joinToString("، ") { (b, c) -> "${b.titleFa} ${toFaNum(c)} نماد" }
            " تفکیک بازارها: $parts."
        } else ""

        val sectorPart = if (topSectors.isNotEmpty()) {
            " تمرکز تقاضا بیشتر در ${topSectors.joinToString("، ")} دیده می‌شود."
        } else ""

        val picksPart = if (topBuyable.isNotBlank()) {
            " گزینه‌های برتر با پشتوانه تحلیلی: $topBuyable."
        } else {
            " در حال حاضر هیچ صفی برای خرید مستقیم در قله تایید نشد؛ تمرکز را روی نمادهای متعادل در پولبک بگذارید."
        }

        val regimeNote = when (regime?.kind) {
            MarketRegimeKind.STRONG_BULLISH -> " هم‌راستایی رژیم صعودی کل بازار از تداوم موج حمایت می‌کند."
            MarketRegimeKind.BEARISH_PRESSURE -> " با توجه به فشار کلی بازار، حد سود را نزدیک‌تر و با حجم کنترل‌شده عمل کنید."
            else -> ""
        }

        return "جمع‌بندی کل بازار صف‌های خرید: ${toFaNum(items.size)} نماد در همه بازارها بررسی شد (${toFaNum(liveCount)} صف فعال با ارزش ${compactTomans(totalQueueRial)}، ${toFaNum(multiDayCount)} صف چندروزه اخیر و ${toFaNum(recentOpenedCount)} صف بازشده). از این میان ${toFaNum(buyableCount)} نماد «مناسب خرید»، ${toFaNum(watchCount)} نماد «نیازمند تعادل/پله‌ای» و ${toFaNum(avoidCount)} نماد «پرریسک/اشباع» است. $tone.$boardPart$sectorPart$picksPart$regimeNote"
    }

    private fun estimateRsiFallback(stock: StockSnapshot): Double {
        val sp = stock.sparkline
        if (sp.size >= 6) {
            var gains = 0.0
            var losses = 0.0
            for (i in 1 until sp.size) {
                val d = sp[i] - sp[i - 1]
                if (d > 0) gains += d else losses += -d
            }
            if (gains + losses > 0.0) {
                val rs = gains / max(0.0001, losses)
                return (100.0 - 100.0 / (1.0 + rs)).coerceIn(30.0, 88.0)
            }
        }
        return (54.0 + stock.lastChangePct * 2.1).coerceIn(35.0, 82.0)
    }

    private fun toFaNum(n: Int): String = toFaDigits(n.toString())

    private fun dec1(v: Double): String = toFaDigits(String.format(Locale.US, "%.1f", v))

    private fun priceText(v: Long): String = toFaDigits(String.format(Locale.US, "%,d", v))

    private fun compactTomans(rial: Long): String {
        val tomans = rial / 10.0
        val absT = abs(tomans)
        val sign = if (tomans < 0) "-" else ""
        val raw = when {
            absT >= 1_000_000_000_000.0 -> "$sign${String.format(Locale.US, "%.2f", absT / 1_000_000_000_000.0)} همت"
            absT >= 1_000_000_000.0 -> "$sign${String.format(Locale.US, "%.1f", absT / 1_000_000_000.0)} م.ت"
            absT >= 1_000_000.0 -> "$sign${String.format(Locale.US, "%.0f", absT / 1_000_000.0)} م"
            else -> "$sign${String.format(Locale.US, "%,d", absT.toLong())} ت"
        }
        return toFaDigits(raw)
    }

    private fun toFaDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '0'..'9' -> sb.append(('۰'.code + (ch.code - '0'.code)).toChar())
                ',' -> sb.append('٬')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}
