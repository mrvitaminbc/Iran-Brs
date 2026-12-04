package com.example.domain

import com.example.data.remote.RawMarketItem
import com.example.model.ClientTypeFlow
import com.example.model.CodalNotice
import com.example.model.DailyCandle
import com.example.model.FundamentalMetrics
import com.example.model.InsiderFootprintKind
import com.example.model.MarketNewsItem
import com.example.model.MultiDayFlowSummary
import com.example.model.NewsImpact
import com.example.model.OrderBookLevel
import com.example.model.PreNewsAnomaly
import com.example.model.PumpDumpAlert
import com.example.model.RadarAlertType
import com.example.model.SectorRotationStat
import com.example.model.ShareChangeEvent
import com.example.model.SignalAssessment
import com.example.model.SignalType
import com.example.model.StockFullAnalysis
import com.example.model.StockSnapshot
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

object SignalAndRadarEngine {

    /**
     * Evaluates a live MarketWatch/TradeTop snapshot across 4 quantitative pillars:
     * 1) Smart Money & Order Book Flow (قدرت خریدار حقیقی، ورود پول، سرانه، عمق بازار)
     * 2) Buy Volume Surge & Accumulation (جهش حجم نسبت به مبنا، ورود هم‌زمان با مثبت شدن تقاضا)
     * 3) Intraday Technical Structure (تیک دایورجنس، موقعیت در بازه روز، حمایت تقاضا)
     * 4) Fundamental Valuation (EPS سودآوری، نسبت P/E به P/E صنعت)
     */
    fun buildSnapshot(
        raw: RawMarketItem,
        flow: ClientTypeFlow,
        sparkline: List<Double>,
        avgVolume30: Long = 0L,
        previousOrderBook: List<OrderBookLevel> = emptyList(),
        marketMedianValueRial: Double = 20_000_000_000.0,
        multiDayFlow: MultiDayFlowSummary? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): StockSnapshot {
        val lastPct = if (raw.yesterdayPrice > 0) ((raw.lastPrice - raw.yesterdayPrice).toDouble() / raw.yesterdayPrice) * 100.0 else 0.0
        val closingPct = if (raw.yesterdayPrice > 0) ((raw.closingPrice - raw.yesterdayPrice).toDouble() / raw.yesterdayPrice) * 100.0 else 0.0
        val tickDiv = if (raw.closingPrice > 0) ((raw.lastPrice - raw.closingPrice).toDouble() / raw.closingPrice) * 100.0 else 0.0
        val volBaseRatio = if (raw.baseVolume > 0) raw.volume.toDouble() / raw.baseVolume else 1.0
        val effectiveVolRatio = if (avgVolume30 > 0L) raw.volume.toDouble() / avgVolume30.toDouble() else volBaseRatio
        val buyerPower = flow.buyerPowerRatio
        val netMoneyMillionTomans = flow.netIndividualMoneyRial / 10_000_000.0
        val buyerPerCapitaMT = flow.buyerPerCapitaRial / 10_000_000.0
        val isEarlyNoise = MarketClock.isEarlySessionNoiseWindow(nowMillis)

        // Dynamic normalization relative to each symbol's 30-day expected turnover & market median turnover
        val avg30ValueRial = if (avgVolume30 > 0L && raw.closingPrice > 0L) avgVolume30.toDouble() * raw.closingPrice else 0.0
        val expectedTurnoverRial = maxOf(avg30ValueRial, marketMedianValueRial * 0.4, 5_000_000_000.0)
        val normalizedNetFlowPct = (flow.netIndividualMoneyRial.toDouble() / expectedTurnoverRial) * 100.0
        val normalizedPerCapitaThresholdMT = ((expectedTurnoverRial / 10_000_000.0) * 0.02).coerceIn(30.0, 120.0)

        val bidVal = raw.orderBook.sumOf { it.bidVolume.toDouble() * it.bidPrice }
        val askVal = raw.orderBook.sumOf { it.askVolume.toDouble() * it.askPrice }
        val bidAskRatio = if (askVal > 0) bidVal / askVal else if (bidVal > 0) 4.0 else 1.0

        // Microstructure checks: Queue Lock, Liquidity, Code-to-Code, Queue Break
        val isBuyQueue = raw.maxAllowedPrice > 0 && raw.orderBook.firstOrNull()?.bidPrice == raw.maxAllowedPrice &&
            (raw.orderBook.firstOrNull()?.askVolume ?: 0L) == 0L
        val isSellQueue = raw.minAllowedPrice > 0 && raw.orderBook.firstOrNull()?.askPrice == raw.minAllowedPrice &&
            (raw.orderBook.firstOrNull()?.bidVolume ?: 0L) == 0L
        val isLowLiquidity = raw.valueRial in 1L until 5_000_000_000L // < 500M Tomans daily turnover

        val isCodeToCodeBullish = flow.institutionalSellSharePct >= 28.0 &&
            buyerPower >= 1.85 &&
            buyerPerCapitaMT >= normalizedPerCapitaThresholdMT

        val prevBidVal = previousOrderBook.sumOf { it.bidVolume.toDouble() * it.bidPrice }
        val prevAskVal = previousOrderBook.sumOf { it.askVolume.toDouble() * it.askPrice }
        val wasSellHeavy = previousOrderBook.isNotEmpty() && (prevAskVal > prevBidVal * 2.0 ||
            (raw.minAllowedPrice > 0 && previousOrderBook.firstOrNull()?.askPrice == raw.minAllowedPrice &&
                (previousOrderBook.firstOrNull()?.bidVolume ?: 0L) == 0L))
        val isQueueBreakDetected = wasSellHeavy && !isSellQueue && bidAskRatio >= 1.3 && raw.orderBook.isNotEmpty()

        val microTags = mutableListOf<String>()
        if (isCodeToCodeBullish) microTags.add("کدبه‌کد حقوقی به حقیقی")
        if (isQueueBreakDetected) microTags.add("صف‌شکنی و چرخش عمق")
        if (isBuyQueue) microTags.add("قفل در صف خرید")
        if (isSellQueue) microTags.add("صف فروش")
        if (isLowLiquidity) microTags.add("نقدشوندگی پایین")
        if (isEarlyNoise) microTags.add("احتیاط نوسان ابتدای بازار")

        val reasons = mutableListOf<String>()
        val noiseScale = if (isEarlyNoise) 0.6 else 1.0

        // Pillar 1: Smart Money (0..100) with dynamic turnover normalization + multi-day persistence
        var smartMoneyDelta = 0.0
        when {
            buyerPower >= 2.2 -> {
                smartMoneyDelta += 26.0 * noiseScale
                reasons.add("قدرت خریدار حقیقی بسیار بالا (${String.format("%.2f", buyerPower)})")
            }
            buyerPower >= 1.45 -> {
                smartMoneyDelta += 15.0 * noiseScale
                reasons.add("برتری خریداران حقیقی (${String.format("%.2f", buyerPower)})")
            }
            buyerPower <= 0.65 -> {
                smartMoneyDelta -= 26.0 * noiseScale
                reasons.add("فشار فروشنده حقیقی (${String.format("%.2f", buyerPower)})")
            }
            buyerPower <= 0.85 -> {
                smartMoneyDelta -= 13.0 * noiseScale
                reasons.add("ضعف سرانه خرید (${String.format("%.2f", buyerPower)})")
            }
        }
        if (normalizedNetFlowPct >= 8.0 || netMoneyMillionTomans > 1_000.0) {
            smartMoneyDelta += 14.0 * noiseScale
            reasons.add("ورود پول هوشمند نسبی (${formatTomansShort(netMoneyMillionTomans)})")
        } else if (normalizedNetFlowPct <= -8.0 || netMoneyMillionTomans < -1_000.0) {
            smartMoneyDelta -= 14.0 * noiseScale
            reasons.add("خروج پول حقیقی (${formatTomansShort(netMoneyMillionTomans)})")
        }
        if (buyerPerCapitaMT >= normalizedPerCapitaThresholdMT) {
            smartMoneyDelta += 8.0 * noiseScale
            reasons.add("سرانه خرید سنگین (${String.format("%.0f", buyerPerCapitaMT)} م.ت)")
        }
        if (isCodeToCodeBullish) {
            smartMoneyDelta += 10.0 * noiseScale
            reasons.add("نشانه کدبه‌کد حمایتی (عرضه حقوقی به سرانه حقیقی بالا)")
        }
        if (multiDayFlow != null) {
            when {
                multiDayFlow.consecutiveInflowDays >= 3 && multiDayFlow.avgBuyerPower3D >= 1.25 -> {
                    smartMoneyDelta += 9.0
                    reasons.add("تداوم ${multiDayFlow.consecutiveInflowDays} روزه ورود پول هوشمند")
                }
                multiDayFlow.netMoney5DRial < 0L && multiDayFlow.avgBuyerPower5D <= 0.82 -> {
                    smartMoneyDelta -= 8.0
                    reasons.add("روند چندروزه خروج نقدینگی حقیقی")
                }
            }
        }
        val smartMoneyScore = (50 + smartMoneyDelta.roundToInt()).coerceIn(5, 98)

        // Pillar 2: Buy Volume Surge & Liquidity Filter (0..100)
        var volumeDelta = 0.0
        val volRefLabel = if (avgVolume30 > 0L) "میانگین۳۰" else "مبنا"
        if (effectiveVolRatio >= 2.2 && buyerPower >= 1.3) {
            volumeDelta += 28.0 * noiseScale
            reasons.add("جهش حجم خرید (${String.format("%.1f", effectiveVolRatio)}x $volRefLabel) با حمایت تقاضا")
        } else if (effectiveVolRatio >= 1.5 && buyerPower >= 1.2) {
            volumeDelta += 14.0 * noiseScale
        } else if (effectiveVolRatio >= 2.0 && buyerPower < 0.8) {
            volumeDelta -= 26.0 * noiseScale
            reasons.add("حجم مشکوک در سمت فروش (${String.format("%.1f", effectiveVolRatio)}x $volRefLabel)")
        }
        if (bidAskRatio >= 1.7) {
            volumeDelta += 14.0 * noiseScale
            reasons.add("برتری تقاضا در عمق بازار (${String.format("%.1f", bidAskRatio)}x)")
        } else if (bidAskRatio <= 0.55) {
            volumeDelta -= 14.0 * noiseScale
        }
        if (isQueueBreakDetected) {
            volumeDelta += 12.0 * noiseScale
            reasons.add("جمع‌آوری عرضه و صف‌شکنی لحظه‌ای در تابلو")
        }
        if (isLowLiquidity) {
            volumeDelta -= 12.0
            reasons.add("ارزش معاملات پایین (ریسک نقدشوندگی)")
        }
        val volumeScore = (50 + volumeDelta.roundToInt()).coerceIn(5, 98)

        // Pillar 3: Intraday Technical Price Structure (0..100)
        var techScore = 50
        if (tickDiv >= 0.7) {
            techScore += 16
            reasons.add("معامله آخرین قیمت بالاتر از پایانی (+${String.format("%.1f", tickDiv)}٪)")
        } else if (tickDiv <= -0.8) {
            techScore -= 16
            reasons.add("عقب‌نشینی آخرین قیمت زیر پایانی (${String.format("%.1f", tickDiv)}٪)")
        }
        val daySpan = (raw.maxPrice - raw.minPrice).coerceAtLeast(1L).toDouble()
        val intradayPos = (raw.lastPrice - raw.minPrice) / daySpan
        if (intradayPos >= 0.72 && lastPct > 0) techScore += 12
        else if (intradayPos <= 0.25 && lastPct < 0) techScore -= 12
        if (isBuyQueue) {
            reasons.add("نماد در صف خرید قفل است (نیازمند بررسی صف پیش از ورود)")
        }
        if (isEarlyNoise) {
            reasons.add("تعدیل نویز ابتدای بازار (پیش‌گشایش و ۱۵ دقیقه آغازین)")
        }
        techScore = techScore.coerceIn(5, 98)

        // Pillar 4: Fundamental Valuation (0..100)
        val computedPe = raw.pe ?: if (raw.eps != null && raw.eps > 0 && raw.closingPrice > 0) raw.closingPrice / raw.eps else null
        var fundScore = 50
        if (raw.eps != null) {
            if (raw.eps > 0) {
                fundScore += 8
            } else {
                fundScore -= 14
                reasons.add("زیان‌ده از نظر EPS بنیادی")
            }
        }
        if (computedPe != null && computedPe > 0) {
            val benchPe = raw.sectorPe ?: 9.5
            when {
                computedPe <= benchPe * 0.85 -> {
                    fundScore += 18
                    reasons.add("ارزش‌گذاری جذاب بنیادی (P/E=${String.format("%.1f", computedPe)})")
                }
                computedPe >= benchPe * 1.8 -> {
                    fundScore -= 14
                    reasons.add("P/E بالا نسبت به میانگین (${String.format("%.1f", computedPe)})")
                }
            }
        }
        fundScore = fundScore.coerceIn(10, 95)

        val composite = (
            smartMoneyScore * 0.34 +
                volumeScore * 0.26 +
                techScore * 0.25 +
                fundScore * 0.15
            ).roundToInt().coerceIn(5, 98)

        val signalType = scoreToSignalType(composite)
        val entry = raw.lastPrice.coerceAtLeast(100L)
        val range = (raw.maxPrice - raw.minPrice).coerceAtLeast((entry * 0.035).roundToLong())
        val stopLoss = if (composite >= 50) (entry - (range * 1.1).roundToLong()).coerceAtLeast((entry * 0.93).roundToLong())
        else (entry + (range * 1.1).roundToLong())
        val tp1 = if (composite >= 50) (entry + (range * 1.6).roundToLong()) else (entry - (range * 1.5).roundToLong())
        val tp2 = if (composite >= 50) (entry + (range * 2.8).roundToLong()) else (entry - (range * 2.6).roundToLong())
        val rr = abs(tp1 - entry).toDouble() / abs(entry - stopLoss).coerceAtLeast(1L)

        // Pre-Pump Radar (Early Accumulation BEFORE buy-queue lock)
        var pumpScore = 0
        val pumpTriggers = mutableListOf<String>()
        if (buyerPower >= 1.8) {
            pumpScore += 28
            pumpTriggers.add("قدرت خریدار حقیقی بالا (${String.format("%.2f", buyerPower)})")
        }
        if (effectiveVolRatio >= 1.8 && lastPct in -0.5..4.1 && !isBuyQueue) {
            pumpScore += 26
            pumpTriggers.add("افزایش مشکوک حجم خرید (${String.format("%.1f", effectiveVolRatio)}x $volRefLabel) پیش از قفل صف")
        }
        if (normalizedNetFlowPct >= 6.0 || netMoneyMillionTomans > 600.0) {
            pumpScore += 18
            pumpTriggers.add("تزریق پول هوشمند (+${formatTomansShort(netMoneyMillionTomans)})")
        }
        if (tickDiv >= 0.4 && lastPct < 3.9) {
            pumpScore += 10
            pumpTriggers.add("واگرایی مثبت آخرین معامله نسبت به پایانی")
        }
        if (bidAskRatio >= 1.55) {
            pumpScore += 10
            pumpTriggers.add("چیدمان تقاضای سنگین در عمق بازار")
        }
        if (isCodeToCodeBullish) {
            pumpScore += 14
            pumpTriggers.add("انتقال بلوکی / کدبه‌کد حقوقی به حقیقی")
        }
        if (isQueueBreakDetected) {
            pumpScore += 14
            pumpTriggers.add("جمع‌آوری ناگهانی صف فروش و تغییر آرایش عمق")
        }
        if (multiDayFlow != null && multiDayFlow.consecutiveInflowDays >= 3) {
            pumpScore += 8
            pumpTriggers.add("ورود متوالی ${multiDayFlow.consecutiveInflowDays} روزه پول هوشمند")
        }
        if (isLowLiquidity) {
            pumpScore = (pumpScore - 16).coerceAtLeast(0)
        }
        if (isEarlyNoise) {
            pumpScore = (pumpScore * 0.72).roundToInt()
        }

        // Pre-Dump Radar (Distribution & Whale Exit BEFORE crash)
        var dumpScore = 0
        val dumpTriggers = mutableListOf<String>()
        if (buyerPower <= 0.72) {
            dumpScore += 28
            dumpTriggers.add("کاهش قدرت خریدار و غلبه فروشنده (${String.format("%.2f", buyerPower)})")
        }
        if (effectiveVolRatio >= 1.7 && tickDiv <= -0.6) {
            dumpScore += 28
            dumpTriggers.add("حجم سنگین توزیع زیر قیمت پایانی")
        }
        if (normalizedNetFlowPct <= -6.0 || netMoneyMillionTomans < -600.0) {
            dumpScore += 22
            dumpTriggers.add("خروج سنگین پول حقیقی (${formatTomansShort(netMoneyMillionTomans)})")
        }
        if (bidAskRatio <= 0.6) {
            dumpScore += 12
            dumpTriggers.add("فشار صف فروش در ۵ ردیف عمق")
        }
        if (closingPct > 1.0 && lastPct < closingPct - 1.2) {
            dumpScore += 10
            dumpTriggers.add("الگوی تخلیه در سقف روزانه")
        }
        if (isEarlyNoise) {
            dumpScore = (dumpScore * 0.75).roundToInt()
        }

        val finalSignal = SignalAssessment(
            score = composite,
            signalType = signalType,
            technicalScore = techScore,
            smartMoneyScore = smartMoneyScore,
            volumeSurgeScore = volumeScore,
            fundamentalScore = fundScore,
            entryPrice = entry,
            stopLoss = stopLoss,
            target1 = tp1,
            target2 = tp2,
            riskRewardRatio = rr,
            reasons = if (reasons.isEmpty()) listOf("تعادل نسبی عرضه و تقاضا در معاملات امروز") else reasons
        )

        return StockSnapshot(
            insCode = raw.insCode,
            isin = raw.isin,
            symbol = raw.symbol,
            name = raw.name,
            sectorName = raw.sectorName,
            board = raw.board,
            openPrice = raw.openPrice,
            lastPrice = raw.lastPrice,
            closingPrice = raw.closingPrice,
            yesterdayPrice = raw.yesterdayPrice,
            minPrice = raw.minPrice,
            maxPrice = raw.maxPrice,
            tradeCount = raw.tradeCount,
            volume = raw.volume,
            valueRial = raw.valueRial,
            baseVolume = raw.baseVolume,
            eps = raw.eps,
            pe = computedPe,
            sectorPe = raw.sectorPe,
            totalShares = raw.totalShares,
            lastUpdateDate = raw.lastUpdateDate,
            lastUpdateTime = raw.lastUpdateTime,
            minAllowedPrice = raw.minAllowedPrice,
            maxAllowedPrice = raw.maxAllowedPrice,
            orderBook = raw.orderBook,
            clientFlow = flow,
            sparkline = sparkline,
            signal = finalSignal,
            pumpScore = pumpScore.coerceIn(0, 99),
            dumpScore = dumpScore.coerceIn(0, 99),
            pumpTriggers = pumpTriggers,
            dumpTriggers = dumpTriggers,
            avgVolume30 = avgVolume30,
            isCodeToCodeBullish = isCodeToCodeBullish,
            isQueueBreakDetected = isQueueBreakDetected,
            isLowLiquidity = isLowLiquidity,
            microstructureTags = microTags
        )
    }

    /**
     * Computes Sector Rotation rankings across all live stocks and enriches each stock's score
     * with Sector Confluence when its industry leads smart money inflows.
     */
    fun applySectorRotationEnrichment(
        snapshots: List<StockSnapshot>
    ): Pair<List<StockSnapshot>, List<SectorRotationStat>> {
        if (snapshots.isEmpty()) return snapshots to emptyList()

        val grouped = snapshots.groupBy { it.sectorName.ifBlank { "بازار سهام" } }
        val unsortedStats = grouped.map { (sector, list) ->
            SectorRotationStat(
                sectorName = sector,
                symbolCount = list.size,
                bullishCount = list.count { it.lastChangePct > 0.0 },
                netSmartMoneyRial = list.sumOf { it.clientFlow.netIndividualMoneyRial },
                totalValueRial = list.sumOf { it.valueRial },
                avgChangePct = list.map { it.lastChangePct }.average(),
                avgBuyerPower = list.map { it.clientFlow.buyerPowerRatio }.average(),
                rank = 0
            )
        }.sortedByDescending { it.netSmartMoneyRial }

        val rankedStats = unsortedStats.mapIndexed { idx, stat -> stat.copy(rank = idx + 1) }
        val rankBySector = rankedStats.associateBy { it.sectorName }
        val totalSectors = rankedStats.size

        val enriched = snapshots.map { stock ->
            val stat = rankBySector[stock.sectorName.ifBlank { "بازار سهام" }] ?: return@map stock
            var scoreDelta = 0
            var pumpDelta = 0
            val extraReasons = mutableListOf<String>()
            val extraPumpTriggers = mutableListOf<String>()
            if (stat.rank <= 3 && stat.netSmartMoneyRial > 0L) {
                scoreDelta = 6
                pumpDelta = 6
                extraReasons.add("هم‌گرایی با گروه پیشرو بازار (رتبه ${stat.rank} ورود پول صنعت)")
                extraPumpTriggers.add("تزریق نقدینگی به کل گروه ${stat.sectorName}")
            } else if (totalSectors >= 5 && stat.rank >= totalSectors - 1 && stat.netSmartMoneyRial < 0L) {
                scoreDelta = -5
                extraReasons.add("خروج نقدینگی از گروه ${stat.sectorName}")
            }
            if (scoreDelta == 0) {
                stock.copy(sectorRank = stat.rank, sectorNetFlowRial = stat.netSmartMoneyRial)
            } else {
                val updatedScore = (stock.signal.score + scoreDelta).coerceIn(5, 98)
                stock.copy(
                    sectorRank = stat.rank,
                    sectorNetFlowRial = stat.netSmartMoneyRial,
                    pumpScore = (stock.pumpScore + pumpDelta).coerceIn(0, 99),
                    pumpTriggers = (stock.pumpTriggers + extraPumpTriggers).distinct(),
                    signal = stock.signal.copy(
                        score = updatedScore,
                        signalType = scoreToSignalType(updatedScore),
                        reasons = (stock.signal.reasons + extraReasons).distinct()
                    )
                )
            }
        }
        return enriched to rankedStats
    }

    /**
     * Fuses live Codal/Supervisor/Financial news sentiment into each stock's signal score
     * and computes institutional-grade Conviction Grade (A+, A, B, C) for reliable buy/sell filtering.
     */
    fun applyNewsAndConvictionEnrichment(
        snapshots: List<StockSnapshot>,
        newsItems: List<MarketNewsItem>
    ): List<StockSnapshot> {
        val newsByCode = newsItems
            .filter { !it.matchedInsCode.isNullOrBlank() }
            .groupBy { it.matchedInsCode!! }
        val newsBySym = newsItems
            .filter { !it.matchedSymbol.isNullOrBlank() }
            .groupBy { it.matchedSymbol!! }

        return snapshots.map { stock ->
            val matched = (newsByCode[stock.insCode].orEmpty() + newsBySym[stock.symbol].orEmpty())
                .distinctBy { it.id }
            val rawNewsDelta = matched.sumOf { it.impactScore }.coerceIn(-12, 12)
            val updatedScore = (stock.signal.score + rawNewsDelta).coerceIn(5, 98)
            val updatedType = scoreToSignalType(updatedScore)
            val topNews = matched.maxByOrNull { abs(it.impactScore) } ?: matched.firstOrNull()

            val extraReasons = mutableListOf<String>()
            if (rawNewsDelta >= 8 && topNews != null) {
                extraReasons.add("تایید خبری/کدال مثبت: ${topNews.title.take(65)}")
            } else if (rawNewsDelta <= -8 && topNews != null) {
                extraReasons.add("هشدار خبری/کدال منفی: ${topNews.title.take(65)}")
            }

            val updatedSig = stock.signal.copy(
                score = updatedScore,
                signalType = updatedType,
                reasons = (stock.signal.reasons + extraReasons).distinct(),
                newsCatalystCount = matched.size,
                newsImpactSummary = topNews?.let { "${it.source.titleFa}: ${it.impact.titleFa}" }
            )
            val grade = computeConvictionGrade(
                signal = updatedSig,
                isLowLiquidity = stock.isLowLiquidity,
                isBuyQueue = stock.isBuyQueue,
                sectorRank = stock.sectorRank
            )
            stock.copy(
                signal = updatedSig.copy(convictionGrade = grade),
                newsImpactDelta = rawNewsDelta,
                matchedNewsCount = matched.size,
                latestNewsTitle = topNews?.title
            )
        }
    }

    /**
     * Hunts for Pre-News / Insider Footprints on the live TSETMC tape:
     * abnormal smart-money accumulation, code-to-code transfers, queue sweeps,
     * or stealth distribution ahead of or alongside material news.
     */
    fun detectPreNewsAnomalies(
        snapshots: List<StockSnapshot>,
        newsItems: List<MarketNewsItem>
    ): List<PreNewsAnomaly> {
        val newsByCode = newsItems
            .filter { !it.matchedInsCode.isNullOrBlank() }
            .groupBy { it.matchedInsCode!! }
        val newsBySym = newsItems
            .filter { !it.matchedSymbol.isNullOrBlank() }
            .groupBy { it.matchedSymbol!! }

        val anomalies = mutableListOf<PreNewsAnomaly>()
        for (stock in snapshots) {
            if (stock.isLowLiquidity) continue
            val bp = stock.clientFlow.buyerPowerRatio
            val perCapitaMT = stock.clientFlow.buyerPerCapitaRial / 10_000_000.0
            val netMT = stock.clientFlow.netIndividualMoneyRial / 10_000_000.0
            val volRatio = stock.volumeToAvg30Ratio
            val instSell = stock.clientFlow.institutionalSellSharePct

            val matchedNews = (newsByCode[stock.insCode].orEmpty() + newsBySym[stock.symbol].orEmpty())
                .distinctBy { it.id }
            val topNewsTitle = matchedNews.maxByOrNull { abs(it.impactScore) }?.title
                ?: matchedNews.firstOrNull()?.title

            val triggers = mutableListOf<String>()
            var score = 0
            var kind: InsiderFootprintKind? = null
            var isBullish = true

            val codeToCode = stock.isCodeToCodeBullish || (instSell >= 25.0 && bp >= 1.75 && perCapitaMT >= 50.0)
            val quietSurge = volRatio >= 2.0 && bp >= 1.60 && netMT >= 350.0 &&
                stock.lastChangePct in -1.8..3.5 && !stock.isBuyQueue
            val queueSweep = stock.isQueueBreakDetected
            val stealthDump = volRatio >= 1.85 && bp <= 0.72 && netMT <= -400.0 && stock.tickDivergencePct <= -0.35

            when {
                codeToCode -> {
                    kind = InsiderFootprintKind.CODE_TO_CODE_ACCUMULATION
                    score += 46
                    triggers.add("عرضه حقوقی (${String.format("%.0f", instSell)}٪) جذب‌شده با سرانه خرید ${String.format("%.0f", perCapitaMT)} م.ت")
                }
                queueSweep -> {
                    kind = InsiderFootprintKind.QUEUE_BREAK_SWEEP
                    score += 44
                    triggers.add("جمع‌آوری ناگهانی صف فروش و چرخش آرایش سفارش‌ها")
                }
                quietSurge -> {
                    kind = InsiderFootprintKind.QUIET_VOLUME_SURGE
                    score += 42
                    triggers.add("جهش حجم ${String.format("%.1f", volRatio)}x در محدوده آرام (${String.format("%.1f", stock.lastChangePct)}٪) بدون قفل صف")
                }
                stealthDump -> {
                    kind = InsiderFootprintKind.STEALTH_DISTRIBUTION
                    isBullish = false
                    score += 44
                    triggers.add("حجم مشکوک ${String.format("%.1f", volRatio)}x همراه با خروج پول (${formatTomansShort(netMT)})")
                }
            }

            if (kind == null) continue

            if (isBullish) {
                if (bp >= 2.0) {
                    score += 20
                    triggers.add("قدرت خریدار حقیقی قوی (${String.format("%.2f", bp)})")
                } else if (bp >= 1.55) {
                    score += 12
                }
                if (netMT >= 800.0) {
                    score += 16
                    triggers.add("ورود پول هوشمند ${formatTomansShort(netMT)}")
                }
                if (volRatio >= 2.4) {
                    score += 12
                    triggers.add("تایید حجم غیرعادی (${String.format("%.1f", volRatio)} برابر میانگین)")
                }
                if (stock.sectorRank in 1..3) score += 6
            } else {
                if (bp <= 0.60) {
                    score += 20
                    triggers.add("افت شدید قدرت خریدار (${String.format("%.2f", bp)})")
                }
                if (netMT <= -1_000.0) score += 16
                if (stock.orderBookBidAskRatio <= 0.6) {
                    score += 12
                    triggers.add("فشار سنگین فروش در عمق ۵ ردیف")
                }
            }

            if (topNewsTitle == null) {
                triggers.add("هنوز خبر/اطلاعیه جدیدی در کدال ثبت نشده — نیازمند رصد پیش‌خبر")
                score += 6
            } else {
                triggers.add("هم‌زمان با خبر: ${topNewsTitle.take(60)}")
            }

            anomalies.add(
                PreNewsAnomaly(
                    insCode = stock.insCode,
                    symbol = stock.symbol,
                    name = stock.name,
                    sectorName = stock.sectorName,
                    kind = kind,
                    anomalyScore = score.coerceIn(35, 99),
                    isBullish = isBullish,
                    buyerPower = bp,
                    volumeRatio = volRatio,
                    buyerPerCapitaMT = perCapitaMT,
                    netMoneyMT = netMT,
                    lastChangePct = stock.lastChangePct,
                    correlatedNewsTitle = topNewsTitle,
                    triggers = triggers.distinct()
                )
            )
        }

        return anomalies.sortedByDescending { it.anomalyScore }
    }

    private fun computeConvictionGrade(
        signal: SignalAssessment,
        isLowLiquidity: Boolean,
        isBuyQueue: Boolean,
        sectorRank: Int
    ): String {
        if (isLowLiquidity) return "C"
        val isBull = signal.signalType == SignalType.STRONG_BUY || signal.signalType == SignalType.BUY
        val isBear = signal.signalType == SignalType.STRONG_SELL || signal.signalType == SignalType.SELL
        return when {
            isBull && signal.score >= 76 && signal.riskRewardRatio >= 1.45 &&
                signal.smartMoneyScore >= 68 && signal.volumeSurgeScore >= 60 && !isBuyQueue -> "A+"
            isBear && signal.score <= 26 && signal.smartMoneyScore <= 35 && signal.volumeSurgeScore <= 42 -> "A+"
            (isBull && signal.score >= 66 && signal.riskRewardRatio >= 1.2) ||
                (isBear && signal.score <= 34) -> {
                if (sectorRank in 1..3 && isBull && !isBuyQueue) "A+" else "A"
            }
            isBull || isBear -> "B"
            else -> "C"
        }
    }

    /**
     * Deep 4-Pillar Fusion: Combines 120-day daily Technical Indicators (RSI, MACD, EMA, Ichimoku, Bollinger, ADX),
     * Volume Surge (Volume/Avg20, MFI, OBV), Fundamental Valuation (EPS, P/E vs Sector P/E, Market Cap liquidity),
     * and Live Smart Money Microstructure (Buyer Power, Net Flow, Order Book).
     */
    fun evaluateFullAnalysis(
        snapshot: StockSnapshot,
        candles: List<DailyCandle>,
        isLiveDetailFetched: Boolean,
        multiDayFlow: MultiDayFlowSummary? = null,
        codalNotices: List<CodalNotice> = emptyList(),
        shareChanges: List<ShareChangeEvent> = emptyList()
    ): StockFullAnalysis {
        val (adjustedCandles, adjustedCount) = TechnicalIndicatorCalculator.adjustCandles(candles, shareChanges)
        val ind = TechnicalIndicatorCalculator.calculateIndicators(adjustedCandles)
        val backtest = TechnicalIndicatorCalculator.runWalkForwardBacktest(adjustedCandles)
        val reasons = mutableListOf<String>()
        val price = snapshot.lastPrice.toDouble()

        // 1. Technical Pillar (0..100)
        var techScore = 50
        when {
            ind.rsi14 < 32.0 -> {
                techScore += 18
                reasons.add("RSI اشباع فروش (${String.format("%.1f", ind.rsi14)}) — مستعد بازگشت صعودی")
            }
            ind.rsi14 in 45.0..66.0 -> {
                techScore += 10
                reasons.add("مومنتوم متعادل صعودی RSI (${String.format("%.1f", ind.rsi14)})")
            }
            ind.rsi14 > 76.0 -> {
                techScore -= 18
                reasons.add("RSI اشباع خرید (${String.format("%.1f", ind.rsi14)}) — احتمال اصلاح")
            }
        }
        if (ind.macdLine > ind.macdSignal && ind.macdHistogram > 0) {
            techScore += 12
            reasons.add("کراس صعودی MACD با هیستوگرام مثبت")
        } else if (ind.macdLine < ind.macdSignal && ind.macdHistogram < 0) {
            techScore -= 12
            reasons.add("کراس نزولی MACD")
        }
        if (price > ind.ema20 && ind.ema9 > ind.ema20 && ind.ema20 > ind.ema50) {
            techScore += 14
            reasons.add("آرایش صعودی کامل EMA9 > EMA20 > EMA50")
        } else if (price < ind.ema20 && ind.ema9 < ind.ema20) {
            techScore -= 13
            reasons.add("قرارگیری قیمت زیر میانگین‌های متحرک کوتاه‌مدت")
        }
        if (ind.tenkanSen > ind.kijunSen && price > ind.kijunSen) {
            techScore += 8
            reasons.add("تأیید روند صعودی ایچیموکو")
        } else if (ind.tenkanSen < ind.kijunSen && price < ind.kijunSen) {
            techScore -= 8
        }
        if (ind.stochK < 25 && ind.stochK > ind.stochD) techScore += 6
        if (adjustedCount > 0) {
            reasons.add("کندل‌ها برای $adjustedCount رویداد افزایش سرمایه تعدیل شده‌اند")
        }
        techScore = techScore.coerceIn(5, 98)

        // 2. Volume Surge & Accumulation Pillar (0..100)
        var volumeScore = 50
        if (ind.volumeRatio20 >= 2.0 && snapshot.clientFlow.buyerPowerRatio >= 1.2) {
            volumeScore += 22
            reasons.add("جهش حجم خرید (${String.format("%.1f", ind.volumeRatio20)}x میانگین ۲۰ روزه)")
        } else if (ind.volumeRatio20 >= 2.0 && snapshot.clientFlow.buyerPowerRatio < 0.8) {
            volumeScore -= 20
            reasons.add("افزایش غیرعادی حجم همراه با فشار عرضه")
        }
        if (ind.mfi14 < 28.0) {
            volumeScore += 10
            reasons.add("جریان نقدینگی حجمی MFI در کف (${String.format("%.1f", ind.mfi14)})")
        } else if (ind.mfi14 > 80.0) {
            volumeScore -= 10
        }
        if (ind.obvTrendRising) {
            volumeScore += 10
            reasons.add("روند صعودی حجم انباشته OBV")
        } else {
            volumeScore -= 6
        }
        if (snapshot.isLowLiquidity) volumeScore -= 10
        volumeScore = volumeScore.coerceIn(5, 98)

        // 3. Smart Money Pillar (0..100) + Multi-Day Persistence
        val buyerPower = snapshot.clientFlow.buyerPowerRatio
        val netTomans = snapshot.clientFlow.netIndividualMoneyRial / 10_000_000.0
        var smartMoneyScore = snapshot.signal.smartMoneyScore
        if (buyerPower >= 1.8) {
            reasons.add("ورود پول هوشمند و قدرت خریدار ${String.format("%.2f", buyerPower)}")
        } else if (buyerPower <= 0.7) {
            reasons.add("خروج پول هوشمند و برتری فروشنده (${String.format("%.2f", buyerPower)})")
        }
        if (netTomans > 800.0) smartMoneyScore = (smartMoneyScore + 6).coerceAtMost(98)
        if (multiDayFlow != null) {
            when {
                multiDayFlow.consecutiveInflowDays >= 3 && multiDayFlow.avgBuyerPower3D >= 1.3 -> {
                    smartMoneyScore = (smartMoneyScore + 10).coerceAtMost(98)
                    reasons.add(multiDayFlow.trendLabel)
                }
                multiDayFlow.netMoney5DRial > 0L && multiDayFlow.avgBuyerPower5D >= 1.15 -> {
                    smartMoneyScore = (smartMoneyScore + 5).coerceAtMost(98)
                }
                multiDayFlow.netMoney5DRial < 0L && multiDayFlow.avgBuyerPower5D <= 0.85 -> {
                    smartMoneyScore = (smartMoneyScore - 10).coerceAtLeast(5)
                    reasons.add(multiDayFlow.trendLabel)
                }
            }
        }

        // 4. Fundamental Pillar (0..100) + High-Impact Codal Check
        val pe = snapshot.computedPe
        val sectorPe = snapshot.sectorPe
        val eps = snapshot.eps
        var fundScore = 50
        val valLabel = buildFundamentalAssessment(eps, pe, sectorPe) { delta, note ->
            fundScore += delta
            if (note != null) reasons.add(note)
        }
        val marketCap = snapshot.marketCapRial
        if (marketCap > 0L && snapshot.valueRial > 0L) {
            val turnoverPct = (snapshot.valueRial.toDouble() / marketCap.toDouble()) * 100.0
            if (turnoverPct >= 0.6 && buyerPower >= 1.3) {
                fundScore += 6
            }
        }
        val highImpactCodal = codalNotices.count { it.isHighImpact }
        if (highImpactCodal > 0) {
            reasons.add("$highImpactCodal اطلاعیه بااهمیت کدال/ناظر در جریان سهم ثبت شده است")
        }
        fundScore = fundScore.coerceIn(10, 95)

        val sectorBoost = if (snapshot.sectorRank in 1..3 && snapshot.sectorNetFlowRial > 0L) 5 else 0
        val finalScore = (
            techScore * 0.30 +
                smartMoneyScore * 0.30 +
                volumeScore * 0.25 +
                fundScore * 0.15 +
                sectorBoost
            ).roundToInt().coerceIn(5, 98)
        val signalType = scoreToSignalType(finalScore)

        val atr = ind.atr14.coerceAtLeast(price * 0.025)
        val entry = snapshot.lastPrice
        val stopLoss = if (finalScore >= 50) {
            maxOf(
                (entry - 1.5 * atr).roundToLong(),
                ind.support1.roundToLong().let { if (it in 1 until entry) it else (entry * 0.94).roundToLong() }
            )
        } else {
            (entry + 1.5 * atr).roundToLong()
        }
        val tp1 = if (finalScore >= 50) (entry + 2.2 * atr).roundToLong() else (entry - 2.0 * atr).roundToLong()
        val tp2 = if (finalScore >= 50) maxOf((entry + 3.8 * atr).roundToLong(), ind.resistance2.roundToLong()) else (entry - 3.5 * atr).roundToLong()
        val rr = abs(tp1 - entry).toDouble() / abs(entry - stopLoss).coerceAtLeast(1L)

        // Deep Pre-Pump & Pre-Dump Assessment
        var deepPumpScore = snapshot.pumpScore
        val pumpReasons = snapshot.pumpTriggers.toMutableList()
        if (ind.bollingerBandwidthPct in 0.5..9.5) {
            deepPumpScore += 18
            pumpReasons.add("فشردگی شدید باندهای بولینگر (${String.format("%.1f", ind.bollingerBandwidthPct)}٪) — آستانه حرکت انفجاری")
        }
        if (ind.volumeRatio20 >= 1.9 && snapshot.lastChangePct < 3.8) {
            deepPumpScore += 16
            pumpReasons.add("حجم امروز ${String.format("%.1f", ind.volumeRatio20)} برابر میانگین ۲۰ روزه در کف/رنج")
        }
        if (ind.obvTrendRising && ind.rsi14 in 42.0..65.0) {
            deepPumpScore += 10
            pumpReasons.add("واگرایی صعودی OBV با فضای رشد RSI")
        }
        if (multiDayFlow != null && multiDayFlow.consecutiveInflowDays >= 3) {
            deepPumpScore += 10
            pumpReasons.add("انباشت پول هوشمند در ${multiDayFlow.consecutiveInflowDays} روز پیاپی")
        }

        var deepDumpScore = snapshot.dumpScore
        val dumpReasons = snapshot.dumpTriggers.toMutableList()
        if (ind.rsi14 > 73.0 && buyerPower < 0.9) {
            deepDumpScore += 18
            dumpReasons.add("اشباع خرید RSI (${String.format("%.1f", ind.rsi14)}) همراه با افت قدرت خریدار")
        }
        if (ind.volumeRatio20 >= 2.0 && snapshot.tickDivergencePct < -0.5) {
            deepDumpScore += 15
            dumpReasons.add("حجم تخلیه ${String.format("%.1f", ind.volumeRatio20)}x میانگین ۲۰ روزه زیر قیمت پایانی")
        }
        if (multiDayFlow != null && multiDayFlow.netMoney5DRial < 0L && multiDayFlow.avgBuyerPower5D < 0.8) {
            deepDumpScore += 10
            dumpReasons.add("تداوم ۵ روزه خروج پول حقیقی")
        }

        val pumpAlert = if (deepPumpScore >= 40) {
            PumpDumpAlert(
                insCode = snapshot.insCode,
                symbol = snapshot.symbol,
                name = snapshot.name,
                lastPrice = snapshot.lastPrice,
                lastChangePct = snapshot.lastChangePct,
                closingChangePct = snapshot.closingChangePct,
                alertType = RadarAlertType.PRE_PUMP,
                probabilityScore = deepPumpScore.coerceIn(0, 99),
                buyerPowerRatio = buyerPower,
                volumeRatio = maxOf(ind.volumeRatio20, snapshot.volumeToAvg30Ratio),
                netMoneyMillionTomans = netTomans,
                bollingerSqueezePct = ind.bollingerBandwidthPct,
                triggers = pumpReasons.distinct()
            )
        } else null

        val dumpAlert = if (deepDumpScore >= 40) {
            PumpDumpAlert(
                insCode = snapshot.insCode,
                symbol = snapshot.symbol,
                name = snapshot.name,
                lastPrice = snapshot.lastPrice,
                lastChangePct = snapshot.lastChangePct,
                closingChangePct = snapshot.closingChangePct,
                alertType = RadarAlertType.PRE_DUMP,
                probabilityScore = deepDumpScore.coerceIn(0, 99),
                buyerPowerRatio = buyerPower,
                volumeRatio = maxOf(ind.volumeRatio20, snapshot.volumeToAvg30Ratio),
                netMoneyMillionTomans = netTomans,
                bollingerSqueezePct = ind.bollingerBandwidthPct,
                triggers = dumpReasons.distinct()
            )
        } else null

        return StockFullAnalysis(
            snapshot = snapshot,
            fundamentals = FundamentalMetrics(
                eps = eps,
                pe = pe,
                sectorPe = sectorPe,
                totalShares = snapshot.totalShares,
                marketCapRial = marketCap,
                valuationLabel = valLabel
            ),
            candles = adjustedCandles,
            indicators = ind,
            signal = SignalAssessment(
                score = finalScore,
                signalType = signalType,
                technicalScore = techScore,
                smartMoneyScore = smartMoneyScore,
                volumeSurgeScore = volumeScore,
                fundamentalScore = fundScore,
                entryPrice = entry,
                stopLoss = stopLoss,
                target1 = tp1,
                target2 = tp2,
                riskRewardRatio = rr,
                reasons = reasons.distinct(),
                convictionGrade = computeConvictionGrade(
                    signal = SignalAssessment(
                        score = finalScore,
                        signalType = signalType,
                        technicalScore = techScore,
                        smartMoneyScore = smartMoneyScore,
                        volumeSurgeScore = volumeScore,
                        fundamentalScore = fundScore,
                        entryPrice = entry,
                        stopLoss = stopLoss,
                        target1 = tp1,
                        target2 = tp2,
                        riskRewardRatio = rr,
                        reasons = emptyList()
                    ),
                    isLowLiquidity = snapshot.isLowLiquidity,
                    isBuyQueue = snapshot.isBuyQueue,
                    sectorRank = snapshot.sectorRank
                ),
                newsCatalystCount = codalNotices.size,
                newsImpactSummary = codalNotices.firstOrNull { it.isHighImpact }?.title
            ),
            pumpAlert = pumpAlert,
            dumpAlert = dumpAlert,
            isLiveDetailFetched = isLiveDetailFetched,
            multiDayFlow = multiDayFlow,
            codalNotices = codalNotices,
            backtest = backtest,
            candlesAdjustedCount = adjustedCount
        )
    }

    private fun buildFundamentalAssessment(
        eps: Double?,
        pe: Double?,
        sectorPe: Double?,
        onScore: (Int, String?) -> Unit
    ): String {
        if (eps == null && pe == null) {
            return "داده بنیادی EPS/P/E ثبت نشده"
        }
        if (eps != null && eps < 0) {
            onScore(-16, "شرکت زیان‌ده (EPS منفی ${String.format("%.0f", eps)})")
            return "زیان‌ده (ریسک بنیادی بالا)"
        }
        if (pe != null && pe > 0) {
            val ref = sectorPe ?: 9.5
            return when {
                pe <= ref * 0.85 -> {
                    onScore(20, "ارزنده بنیادی: P/E سهم (${String.format("%.1f", pe)}) کمتر از میانگین گروه (${String.format("%.1f", ref)})")
                    "ارزنده و کم‌ریسک (زیر میانگین صنعت)"
                }
                pe <= ref * 1.25 -> {
                    onScore(8, null)
                    "متعادل هم‌راستا با گروه"
                }
                else -> {
                    onScore(-12, "نسبت P/E بالا (${String.format("%.1f", pe)}) نسبت به صنعت (${String.format("%.1f", ref)})")
                    "گران‌تر از میانگین صنعت"
                }
            }
        }
        return "سودآور (EPS مثبت)"
    }

    private fun scoreToSignalType(score: Int): SignalType = when {
        score >= 76 -> SignalType.STRONG_BUY
        score >= 60 -> SignalType.BUY
        score <= 28 -> SignalType.STRONG_SELL
        score <= 42 -> SignalType.SELL
        else -> SignalType.NEUTRAL
    }

    fun formatTomansShort(millionTomans: Double): String {
        val absVal = abs(millionTomans)
        val sign = if (millionTomans < 0) "-" else "+"
        return if (absVal >= 1000.0) {
            "$sign${String.format("%.1f", absVal / 1000.0)} همت"
        } else {
            "$sign${String.format("%.0f", absVal)} م.ت"
        }
    }
}
