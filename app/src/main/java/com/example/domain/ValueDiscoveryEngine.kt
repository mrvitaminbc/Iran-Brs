package com.example.domain

import com.example.model.BacktestSummary
import com.example.model.DailyCandle
import com.example.model.DiscoveryConvictionTier
import com.example.model.DividendEventSummary
import com.example.model.HorizonSuitability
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
import com.example.model.RelativeStrengthSeries
import com.example.model.SectorRotationStat
import com.example.model.StockSnapshot
import com.example.model.TechnicalIndicators
import com.example.model.ValuableStockPick
import com.example.model.ValueFactorBreakdown
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Multi-horizon institutional discovery engine that evaluates technical structure,
 * fundamental valuation, smart-money microstructure, multi-day flow, Codal/news
 * catalysts, sector rotation, macro beta alignment, and market regime before
 * surfacing high-potential stocks for Short, Medium, and Long-Term horizons.
 */
object ValueDiscoveryEngine {

    private val EXCLUDED_BOARDS = setOf(MarketBoard.OPTIONS, MarketBoard.OTHER)

    fun selectDeepVerificationCandidates(
        stocks: List<StockSnapshot>,
        sectors: List<SectorRotationStat> = emptyList(),
        newsItems: List<MarketNewsItem> = emptyList(),
        maxCount: Int = 24
    ): List<StockSnapshot> {
        if (stocks.isEmpty()) return emptyList()
        val sectorRankMap = sectors.associate { it.sectorName to it.rank }
        val bullishNewsCodes = newsItems
            .filter { it.impact == NewsImpact.BULLISH_CATALYST && !it.matchedInsCode.isNullOrBlank() }
            .mapNotNull { it.matchedInsCode }
            .toHashSet()

        val eligiblePool = stocks.filter { s ->
            s.board !in EXCLUDED_BOARDS &&
                s.lastPrice > 0L &&
                !s.symbol.endsWith("ح") &&
                !s.isFakeOrderBookSuspected &&
                s.dumpScore < 58 &&
                (s.valueRial >= 2_500_000_000L || !s.isLowLiquidity)
        }
        if (eligiblePool.isEmpty()) return emptyList()

        // Ensure diverse representation across all three horizons
        val shortCandidates = eligiblePool
            .sortedByDescending {
                val volR = if (it.avgVolume30 > 0L) it.volumeToAvg30Ratio else it.volumeToBaseRatio
                it.clientFlow.buyerPowerRatio * 22.0 +
                    volR * 12.0 +
                    (if (it.isCodeToCodeBullish) 20.0 else 0.0) +
                    (if (it.isQueueBreakDetected) 18.0 else 0.0) -
                    it.dumpScore * 0.8
            }
            .take(10)

        val mediumCandidates = eligiblePool
            .filter { s ->
                s.board == MarketBoard.ETF ||
                    s.board == MarketBoard.COMMODITY_ENERGY ||
                    ((s.eps ?: 0.0) > 0.0)
            }
            .sortedByDescending { s ->
                val secRank = sectorRankMap[s.sectorName] ?: 20
                val secBonus = (12 - secRank).coerceAtLeast(0) * 3.0
                val newsBonus = if (s.insCode in bullishNewsCodes || s.newsImpactDelta > 0) 14.0 else 0.0
                val peBonus = s.computedPe?.let { pe ->
                    val sp = s.sectorPe ?: 10.0
                    if (pe in 1.0..sp * 1.15) 14.0 else if (pe <= sp * 1.45) 6.0 else -6.0
                } ?: 0.0
                s.signal.score * 0.6 + secBonus + newsBonus + peBonus + (s.clientFlow.buyerPowerRatio.coerceAtMost(3.5) * 8.0)
            }
            .take(10)

        val longCandidates = eligiblePool
            .filter { s ->
                if (s.board == MarketBoard.ETF) {
                    (s.etfNavBubblePct ?: 0.0) <= 1.2
                } else {
                    (s.eps ?: 0.0) > 0.0 && (s.computedPe ?: 99.0) in 1.0..18.0
                }
            }
            .sortedByDescending { s ->
                val peScore = s.computedPe?.let { pe ->
                    val sp = (s.sectorPe ?: 10.0).coerceAtLeast(4.0)
                    ((sp - pe) / sp) * 40.0 + (16.0 - pe).coerceAtLeast(0.0) * 1.8
                } ?: if (s.etfNavBubblePct != null) -(s.etfNavBubblePct) * 8.0 else 0.0
                val capBonus = if (s.marketCapRial >= 50_000_000_000_000L) 12.0 else if (s.marketCapRial >= 10_000_000_000_000L) 6.0 else 0.0
                peScore + capBonus + (if (s.newsImpactDelta >= 0) 8.0 else -12.0) - (s.dumpScore * 0.5)
            }
            .take(10)

        return (shortCandidates + mediumCandidates + longCandidates)
            .distinctBy { it.insCode }
            .take(maxCount)
    }

    fun discoverOpportunities(
        stocks: List<StockSnapshot>,
        candlesByInsCode: Map<String, List<DailyCandle>> = emptyMap(),
        benchmarkCandles: List<DailyCandle> = emptyList(),
        newsItems: List<MarketNewsItem> = emptyList(),
        multiDayFlowByInsCode: Map<String, MultiDayFlowSummary> = emptyMap(),
        sectors: List<SectorRotationStat> = emptyList(),
        macroTickers: List<MacroTicker> = emptyList(),
        regime: MarketRegimeAssessment? = null
    ): List<ValuableStockPick> {
        if (stocks.isEmpty()) return emptyList()

        val sectorByName = sectors.associateBy { it.sectorName }
        val newsByInsCode = newsItems
            .filter { !it.matchedInsCode.isNullOrBlank() }
            .groupBy { it.matchedInsCode!! }
        val newsBySymbol = newsItems
            .filter { !it.matchedSymbol.isNullOrBlank() }
            .groupBy { it.matchedSymbol!! }

        val activeLiquidValues = stocks.mapNotNull { it.valueRial.takeIf { v -> v > 0L }?.toDouble() }.sorted()
        val medianValueRial = if (activeLiquidValues.isNotEmpty()) {
            activeLiquidValues[activeLiquidValues.size / 2]
        } else 25_000_000_000.0

        val picks = ArrayList<ValuableStockPick>()
        for (stock in stocks) {
            if (!passesUniverseSanityGate(stock)) continue
            val candles = candlesByInsCode[stock.insCode].orEmpty()
            val symNews = (newsByInsCode[stock.insCode].orEmpty() + newsBySymbol[stock.symbol].orEmpty())
                .distinctBy { it.id }
            val pick = evaluateSingleStock(
                stock = stock,
                candles = candles,
                benchmarkCandles = benchmarkCandles,
                symbolNews = symNews,
                multiDayFlow = multiDayFlowByInsCode[stock.insCode],
                sectorStat = sectorByName[stock.sectorName],
                macroTickers = macroTickers,
                regime = regime,
                medianValueRial = medianValueRial
            )
            if (pick != null) {
                picks.add(pick)
            }
        }

        return picks.sortedWith(
            compareByDescending<ValuableStockPick> { it.overallCompositeScore }
                .thenByDescending { if (it.hasCandleVerification) 1 else 0 }
                .thenByDescending { it.stock.valueRial }
        )
    }

    fun evaluateSingleStock(
        stock: StockSnapshot,
        candles: List<DailyCandle> = emptyList(),
        benchmarkCandles: List<DailyCandle> = emptyList(),
        symbolNews: List<MarketNewsItem> = emptyList(),
        multiDayFlow: MultiDayFlowSummary? = null,
        sectorStat: SectorRotationStat? = null,
        macroTickers: List<MacroTicker> = emptyList(),
        regime: MarketRegimeAssessment? = null,
        medianValueRial: Double = 25_000_000_000.0,
        allowDisqualifiedForDetail: Boolean = false
    ): ValuableStockPick? {
        if (stock.lastPrice <= 0L) return null
        if (!allowDisqualifiedForDetail && !passesUniverseSanityGate(stock)) return null

        val hasCandles = candles.size >= 25
        val indicators: TechnicalIndicators? = if (hasCandles) {
            TechnicalIndicatorCalculator.calculateIndicators(candles)
        } else null
        val divergences = if (candles.size >= 30) {
            TechnicalIndicatorCalculator.detectDivergences(candles)
        } else emptyList()
        val rsSeries: RelativeStrengthSeries? = if (candles.size >= 30 && benchmarkCandles.size >= 30) {
            TechnicalIndicatorCalculator.computeRelativeStrengthVsIndex(candles, benchmarkCandles)
        } else null
        val backtest: BacktestSummary? = if (candles.size >= 45) {
            TechnicalIndicatorCalculator.runWalkForwardBacktest(candles)
        } else null

        val codalNotices = symbolNews
            .filter { it.source == NewsSourceKind.CODAL || it.source == NewsSourceKind.SUPERVISOR }
            .map { n ->
                com.example.model.CodalNotice(
                    title = n.title,
                    publishDateTime = n.publishDateTime,
                    category = n.source.titleFa,
                    isHighImpact = n.impact != NewsImpact.NEUTRAL,
                    isAssemblyOrCapitalEvent = n.title.contains("مجمع") || n.title.contains("افزایش سرمایه")
                )
            }
        val dividendSummary: DividendEventSummary? = if (codalNotices.isNotEmpty() || (stock.eps ?: 0.0) > 0.0) {
            SignalAndRadarEngine.extractCorporateEventHighlights(
                notices = codalNotices,
                eps = stock.eps,
                currentPrice = stock.lastPrice
            )
        } else null

        val volRatio = if (stock.avgVolume30 > 0L) stock.volumeToAvg30Ratio else stock.volumeToBaseRatio
        val netFlowPctOfTurnover = if (stock.valueRial > 0L) {
            (stock.clientFlow.netIndividualMoneyRial.toDouble() / stock.valueRial.toDouble()) * 100.0
        } else 0.0

        // 1. Technical Structure Score (0..100)
        var techScore = 44.0
        val intradayTickSpread = stock.lastChangePct - stock.closingChangePct
        if (intradayTickSpread >= 0.7 && stock.lastChangePct in -1.5..5.5) techScore += 7.0
        else if (intradayTickSpread <= -1.3) techScore -= 6.0

        val daySpan = (stock.maxPrice - stock.minPrice).toDouble()
        if (daySpan > 0.0) {
            val posInRange = (stock.lastPrice - stock.minPrice) / daySpan
            if (posInRange >= 0.65 && stock.lastChangePct >= -0.5) techScore += 5.0
            else if (posInRange <= 0.2 && stock.lastChangePct < -1.5) techScore -= 5.0
        }

        val isBullishDivergence = divergences.any { it.kind.isBullish }
        val isBearishDivergence = divergences.any { !it.kind.isBullish }

        if (indicators != null) {
            val lastClose = candles.last().close
            // Trend & Moving Averages
            if (indicators.ema9 > indicators.ema20 && indicators.ema20 > indicators.ema50) techScore += 14.0
            else if (lastClose > indicators.ema20 && lastClose > indicators.ema50) techScore += 9.0
            else if (lastClose < indicators.ema20 && lastClose < indicators.ema50) techScore -= 10.0

            // Ichimoku Cloud support
            if (indicators.senkouSpanA > 0.0 && indicators.senkouSpanB > 0.0) {
                val cloudTop = max(indicators.senkouSpanA, indicators.senkouSpanB)
                val cloudBot = min(indicators.senkouSpanA, indicators.senkouSpanB)
                if (lastClose > cloudTop) techScore += 8.0
                else if (lastClose in cloudBot..cloudTop) techScore += 2.0
                else techScore -= 6.0
            }

            // RSI sweet spot vs blow-off
            when {
                indicators.rsi14 in 45.0..66.0 -> techScore += 9.0
                indicators.rsi14 in 28.0..44.9 && intradayTickSpread >= 0.0 -> techScore += 8.0
                indicators.rsi14 > 76.0 -> techScore -= 12.0
                indicators.rsi14 < 25.0 -> techScore -= 4.0
            }

            // MACD & ADX & MFI
            if (indicators.macdHistogram > 0.0 && indicators.macdLine >= indicators.macdSignal) techScore += 7.0
            else if (indicators.macdHistogram < 0.0) techScore -= 4.0
            if (indicators.adx14 >= 20.0 && indicators.ema9 >= indicators.ema20) techScore += 5.0
            if (indicators.mfi14 in 48.0..78.0) techScore += 4.0

            // Bollinger Squeeze readiness
            if (indicators.bollingerBandwidthPct in 0.5..11.5 && stock.lastChangePct >= -0.5) techScore += 8.0

            // Volume Profile Value Area support
            if (indicators.valueAreaLow > 0.0 && lastClose in (indicators.valueAreaLow * 0.97)..(indicators.pocPrice * 1.04)) {
                techScore += 5.0
            }

            // Divergences
            if (isBullishDivergence) techScore += 10.0
            if (isBearishDivergence) techScore -= 11.0

            // Relative Strength Alpha vs Market Index
            rsSeries?.let { rs ->
                if (rs.isOutperforming && rs.rsReturnDeltaPct >= 3.0) techScore += 8.0
                else if (rs.rsReturnDeltaPct <= -8.0) techScore -= 7.0
            }

            // Walk-Forward Backtest Validation
            backtest?.takeIf { it.totalTrades >= 3 }?.let { bt ->
                if (bt.winRatePct >= 58.0 && bt.avgReturnPct > 0.5) techScore += 6.0
                else if (bt.winRatePct < 38.0) techScore -= 6.0
            }
        } else {
            // Fallback using intraday + SignalAssessment technical pillar
            techScore = (techScore * 0.45) + (stock.signal.technicalScore * 0.55)
        }
        val finalTechScore = techScore.roundToInt().coerceIn(5, 99)

        // 2. Fundamental & Intrinsic Value Score (0..100)
        var fundScore = 46.0
        val eps = stock.eps
        val pe = stock.computedPe
        val sectorPe = (stock.sectorPe ?: 10.0).coerceAtLeast(3.5)

        if (stock.board == MarketBoard.ETF) {
            val bubble = stock.etfNavBubblePct
            fundScore = when {
                bubble == null -> 54.0
                bubble <= -2.0 -> 88.0
                bubble <= -0.8 -> 76.0
                bubble in -0.79..0.8 -> 62.0
                bubble >= 2.5 -> 25.0
                else -> 44.0
            }
        } else if (stock.board == MarketBoard.COMMODITY_ENERGY) {
            fundScore = 62.0 // Real asset inflation hedge
        } else {
            if (eps != null) {
                if (eps > 0.0) fundScore += 18.0 else fundScore -= 26.0
            } else {
                fundScore -= 4.0
            }
            if (pe != null && pe > 0.0) {
                val relRatio = pe / sectorPe
                fundScore += when {
                    relRatio <= 0.72 -> 24.0
                    relRatio <= 0.90 -> 17.0
                    relRatio <= 1.12 -> 10.0
                    relRatio <= 1.45 -> 2.0
                    relRatio >= 2.10 -> -18.0
                    else -> -8.0
                }
                if (pe <= 6.5) fundScore += 8.0
                else if (pe >= 28.0) fundScore -= 10.0
            }
            val dpsYield = dividendSummary?.estimatedDpsYieldPct
            if (dpsYield != null && dpsYield >= 6.0) {
                fundScore += (dpsYield - 4.0).coerceAtMost(12.0)
            }
            if (stock.marketCapRial >= 80_000_000_000_000L) fundScore += 6.0
            else if (stock.marketCapRial in 1L..5_000_000_000_000L) fundScore -= 4.0
        }
        val finalFundScore = fundScore.roundToInt().coerceIn(5, 99)

        // 3. Smart Money & Microstructure Flow Score (0..100)
        var smartScore = 44.0
        val bp = stock.clientFlow.buyerPowerRatio
        smartScore += when {
            bp >= 2.6 -> 22.0
            bp >= 1.9 -> 16.0
            bp >= 1.45 -> 11.0
            bp >= 1.15 -> 5.0
            bp < 0.85 -> -16.0
            else -> 0.0
        }
        smartScore += when {
            netFlowPctOfTurnover >= 18.0 -> 14.0
            netFlowPctOfTurnover >= 7.0 -> 9.0
            netFlowPctOfTurnover > 0.5 -> 4.0
            netFlowPctOfTurnover <= -12.0 -> -14.0
            else -> 0.0
        }
        if (stock.isCodeToCodeBullish) smartScore += 10.0
        if (stock.isQueueBreakDetected) smartScore += 10.0
        if (stock.intradayMoneyVelocityRialPerMin > 10_000_000.0) smartScore += 6.0

        multiDayFlow?.let { mdf ->
            if (mdf.consecutiveInflowDays >= 3 && mdf.netMoney3DRial > 0L) smartScore += 10.0
            else if (mdf.consecutiveInflowDays >= 2 && mdf.netMoney3DRial > 0L) smartScore += 6.0
            if (mdf.avgBuyerPower3D >= 1.45) smartScore += 5.0
            else if (mdf.netMoney3DRial < 0L && mdf.avgBuyerPower3D < 0.9) smartScore -= 8.0
        }
        if (stock.isFakeOrderBookSuspected) smartScore -= 24.0
        smartScore -= stock.dumpScore * 0.35
        val finalSmartScore = smartScore.roundToInt().coerceIn(5, 99)

        // 4. Volume & Accumulation Score (0..100)
        var volScore = 45.0
        volScore += when {
            volRatio >= 2.6 -> 24.0
            volRatio >= 1.8 -> 17.0
            volRatio >= 1.3 -> 10.0
            volRatio < 0.65 -> -10.0
            else -> 0.0
        }
        if (indicators?.obvTrendRising == true) volScore += 12.0
        else if (indicators != null && !indicators.obvTrendRising) volScore -= 6.0
        if (stock.orderBookBidAskRatio >= 1.6) volScore += 6.0
        else if (stock.orderBookBidAskRatio <= 0.65) volScore -= 8.0
        if (stock.isFakeOrderBookSuspected) volScore -= 18.0
        val finalVolScore = volScore.roundToInt().coerceIn(5, 99)

        // 5. News, Codal, Sector Rotation & Macro Alignment Score (0..100)
        var catalystScore = 48.0
        val bullishNews = symbolNews.count { it.impact == NewsImpact.BULLISH_CATALYST }
        val bearishNews = symbolNews.count { it.impact == NewsImpact.BEARISH_RISK }
        catalystScore += (bullishNews * 11).coerceAtMost(22)
        catalystScore -= (bearishNews * 16).coerceAtMost(32)
        catalystScore += stock.newsImpactDelta.coerceIn(-15, 18)

        val secRank = sectorStat?.rank ?: stock.sectorRank
        if (secRank in 1..3) catalystScore += 13.0
        else if (secRank in 4..6) catalystScore += 7.0
        else if (secRank >= 15) catalystScore -= 5.0

        val macroAligned = isMacroTailwind(stock.macroBetaKind, macroTickers)
        if (macroAligned == true) catalystScore += 9.0
        else if (macroAligned == false) catalystScore -= 6.0

        if (dividendSummary?.upcomingAssemblyDateHint != null ||
            dividendSummary?.highlightLabelFa?.contains("افزایش سرمایه") == true
        ) {
            catalystScore += 6.0
        }
        val finalCatalystScore = catalystScore.roundToInt().coerceIn(5, 99)

        // 6. Liquidity & Risk Safety Score (0..100)
        var safetyScore = 54.0
        val relLiq = stock.valueRial.toDouble() / medianValueRial.coerceAtLeast(1.0)
        safetyScore += when {
            relLiq >= 1.5 -> 16.0
            relLiq >= 0.7 -> 9.0
            relLiq < 0.25 -> -14.0
            else -> 0.0
        }
        if (stock.isLowLiquidity) safetyScore -= 18.0
        if (stock.isFakeOrderBookSuspected) safetyScore -= 25.0
        if (stock.isSellQueue) safetyScore -= 18.0
        if (stock.dumpScore >= 45) safetyScore -= (stock.dumpScore - 30) * 0.7
        regime?.let { safetyScore += it.scoreAdjustmentBuy * 1.2 }
        val finalSafetyScore = safetyScore.roundToInt().coerceIn(5, 99)

        val breakdown = ValueFactorBreakdown(
            technicalStructureScore = finalTechScore,
            fundamentalValueScore = finalFundScore,
            smartMoneyFlowScore = finalSmartScore,
            volumeAccumulationScore = finalVolScore,
            newsCodalMacroScore = finalCatalystScore,
            liquiditySafetyScore = finalSafetyScore
        )

        // Compute Horizon-Specific Eligibility & Scores
        val shortEval = evaluateShortTermHorizon(
            stock = stock,
            breakdown = breakdown,
            indicators = indicators,
            volRatio = volRatio,
            isBullishDivergence = isBullishDivergence,
            regime = regime
        )
        val mediumEval = evaluateMediumTermHorizon(
            stock = stock,
            breakdown = breakdown,
            indicators = indicators,
            rsSeries = rsSeries,
            backtest = backtest,
            multiDayFlow = multiDayFlow,
            sectorRank = secRank,
            bearishNewsCount = bearishNews,
            regime = regime
        )
        val longEval = evaluateLongTermHorizon(
            stock = stock,
            breakdown = breakdown,
            indicators = indicators,
            rsSeries = rsSeries,
            dividendSummary = dividendSummary,
            bearishNewsCount = bearishNews,
            macroAligned = macroAligned,
            regime = regime
        )

        val horizonMap = mapOf(
            InvestmentHorizon.SHORT_TERM to shortEval,
            InvestmentHorizon.MEDIUM_TERM to mediumEval,
            InvestmentHorizon.LONG_TERM to longEval
        )

        val eligibleHorizons = horizonMap.values.filter { it.isEligible }
        if (!allowDisqualifiedForDetail && eligibleHorizons.isEmpty()) {
            return null
        }

        val bestSuitability = (eligibleHorizons.maxByOrNull { it.score }
            ?: horizonMap.values.maxBy { it.score })
        val overallScore = if (eligibleHorizons.isNotEmpty()) {
            eligibleHorizons.maxOf { it.score }
        } else {
            bestSuitability.score
        }

        val minGateThreshold = when (regime?.kind) {
            MarketRegimeKind.BEARISH_PRESSURE -> 63
            MarketRegimeKind.STRONG_BULLISH -> 56
            else -> 58
        }
        if (!allowDisqualifiedForDetail && overallScore < minGateThreshold) {
            return null
        }

        // Compute Support and Multi-Factor Target Range
        val supportPrice = computeValidatedSupport(stock, indicators)
        val (targetLow, targetHigh) = computeTargetBand(
            stock = stock,
            indicators = indicators,
            bestHorizon = bestSuitability.horizon,
            expectedUpsidePct = bestSuitability.expectedUpsidePct
        )
        val upsidePct = if (stock.lastPrice > 0L) {
            (((targetLow + targetHigh) / 2.0 - stock.lastPrice) / stock.lastPrice) * 100.0
        } else bestSuitability.expectedUpsidePct

        val reasons = buildReasonsList(
            stock = stock,
            breakdown = breakdown,
            indicators = indicators,
            rsSeries = rsSeries,
            backtest = backtest,
            multiDayFlow = multiDayFlow,
            dividendSummary = dividendSummary,
            sectorStat = sectorStat,
            macroAligned = macroAligned,
            isBullishDivergence = isBullishDivergence,
            volRatio = volRatio
        )

        val catalysts = buildCatalystNotes(
            stock = stock,
            symbolNews = symbolNews,
            dividendSummary = dividendSummary,
            sectorStat = sectorStat,
            macroAligned = macroAligned
        )

        val warnings = buildRiskWarnings(
            stock = stock,
            indicators = indicators,
            isBearishDivergence = isBearishDivergence,
            bearishNewsCount = bearishNews,
            regime = regime
        )

        return ValuableStockPick(
            stock = stock,
            bestHorizon = bestSuitability.horizon,
            overallCompositeScore = overallScore,
            tier = scoreToTier(overallScore),
            factors = breakdown,
            horizonScores = horizonMap,
            hasCandleVerification = hasCandles,
            rsi14 = indicators?.rsi14,
            adx14 = indicators?.adx14,
            rsAlphaPct = rsSeries?.rsReturnDeltaPct,
            winRatePct = backtest?.takeIf { it.totalTrades >= 2 }?.winRatePct,
            estimatedDpsYieldPct = dividendSummary?.estimatedDpsYieldPct,
            supportPrice = supportPrice,
            targetRangeLow = targetLow,
            targetRangeHigh = targetHigh,
            upsidePotentialPct = upsidePct.coerceAtLeast(3.0),
            whyValuableReasons = reasons,
            catalystNotes = catalysts,
            riskWarnings = warnings
        )
    }

    private fun passesUniverseSanityGate(stock: StockSnapshot): Boolean {
        if (stock.board in EXCLUDED_BOARDS) return false
        if (stock.lastPrice <= 0L || stock.tradeCount < 5) return false
        if (stock.symbol.endsWith("ح") && stock.name.contains("حق تقدم")) return false
        if (stock.isFakeOrderBookSuspected) return false
        if (stock.dumpScore >= 58) return false
        if (stock.isSellQueue) return false
        if (stock.isLowLiquidity && stock.valueRial < 2_500_000_000L) return false
        return true
    }

    private fun evaluateShortTermHorizon(
        stock: StockSnapshot,
        breakdown: ValueFactorBreakdown,
        indicators: TechnicalIndicators?,
        volRatio: Double,
        isBullishDivergence: Boolean,
        regime: MarketRegimeAssessment?
    ): HorizonSuitability {
        var disqualifier: String? = null
        if (stock.isSellQueue) disqualifier = "صف فروش فعال مانع ورود کوتاه‌مدت است"
        else if (stock.dumpScore >= 46) disqualifier = "ریسک توزیع/خروج نقدینگی کوتاه‌مدت بالا است"
        else if (stock.clientFlow.buyerPowerRatio < 1.05 && !stock.isCodeToCodeBullish && !stock.isQueueBreakDetected) {
            disqualifier = "قدرت خریدار حقیقی برای نوسان کوتاه‌مدت کافی نیست"
        } else if (indicators != null && indicators.rsi14 > 78.0) {
            disqualifier = "اشباع خرید شدید (RSI بالای ۷۸) ریسک اصلاح دارد"
        }

        var raw = (breakdown.smartMoneyFlowScore * 0.30) +
            (breakdown.volumeAccumulationScore * 0.25) +
            (breakdown.technicalStructureScore * 0.24) +
            (breakdown.newsCodalMacroScore * 0.09) +
            (breakdown.liquiditySafetyScore * 0.07) +
            (breakdown.fundamentalValueScore * 0.05)

        if (stock.isCodeToCodeBullish) raw += 5.0
        if (stock.isQueueBreakDetected) raw += 5.0
        if (volRatio >= 1.7) raw += 4.0
        if (isBullishDivergence) raw += 5.0
        if (indicators != null && indicators.bollingerBandwidthPct in 0.5..10.5) raw += 5.0
        if (stock.isBuyQueue && stock.orderBookBidAskRatio > 4.0) raw -= 6.0 // locked buy queue risk
        regime?.let { if (it.kind == MarketRegimeKind.BEARISH_PRESSURE) raw -= 5.0 }

        val score = raw.roundToInt().coerceIn(5, 99)
        val eligible = disqualifier == null && score >= 58
        val upside = (6.5 + (score - 55).coerceAtLeast(0) * 0.32).coerceIn(6.0, 22.0)

        return HorizonSuitability(
            horizon = InvestmentHorizon.SHORT_TERM,
            score = score,
            tier = scoreToTier(score),
            expectedUpsidePct = upside,
            isEligible = eligible,
            disqualifierReason = disqualifier,
            thesisFa = "مناسب رصد کوتاه‌مدت بر پایه شتاب جریان نقدینگی، حجم معاملات و ساختار مومنتوم"
        )
    }

    private fun evaluateMediumTermHorizon(
        stock: StockSnapshot,
        breakdown: ValueFactorBreakdown,
        indicators: TechnicalIndicators?,
        rsSeries: RelativeStrengthSeries?,
        backtest: BacktestSummary?,
        multiDayFlow: MultiDayFlowSummary?,
        sectorRank: Int,
        bearishNewsCount: Int,
        regime: MarketRegimeAssessment?
    ): HorizonSuitability {
        val isEquity = stock.board != MarketBoard.ETF && stock.board != MarketBoard.COMMODITY_ENERGY
        val sectorPe = (stock.sectorPe ?: 10.0).coerceAtLeast(4.0)
        var disqualifier: String? = null
        if (stock.isSellQueue) {
            disqualifier = "در صف فروش فعال است؛ پیش از تعادل عرضه نباید وارد پوزیشن شد"
        } else if (isEquity && (stock.eps ?: 0.0) <= 0.0) {
            disqualifier = "زیان‌ده بودن (EPS غیرمثبت) برای افق میان‌مدت تایید نمی‌شود"
        } else if (isEquity && stock.computedPe != null && stock.computedPe!! > max(26.0, sectorPe * 1.55)) {
            disqualifier = "نسبت P/E بالاتر از سقف منطقی گروه و بازار است"
        } else if (stock.dumpScore >= 50 || bearishNewsCount >= 2) {
            disqualifier = "فشار ریسک خبری یا خروج سرمایه چندروزه"
        } else if (indicators != null && indicators.rsi14 > 76.0) {
            disqualifier = "قیمت در سقف هیجانی RSI قرار دارد"
        }

        var raw = (breakdown.technicalStructureScore * 0.28) +
            (breakdown.fundamentalValueScore * 0.24) +
            (breakdown.smartMoneyFlowScore * 0.20) +
            (breakdown.newsCodalMacroScore * 0.14) +
            (breakdown.volumeAccumulationScore * 0.08) +
            (breakdown.liquiditySafetyScore * 0.06)

        if (sectorRank in 1..4) raw += 5.0
        if (rsSeries?.isOutperforming == true && rsSeries.rsReturnDeltaPct > 2.0) raw += 5.0
        if (multiDayFlow != null && multiDayFlow.consecutiveInflowDays >= 2) raw += 5.0
        if (backtest != null && backtest.totalTrades >= 3 && backtest.winRatePct >= 55.0) raw += 4.0
        if (indicators != null && indicators.ema9 > indicators.ema20 && indicators.ema20 > indicators.ema50) raw += 4.0
        regime?.let { if (it.kind == MarketRegimeKind.BEARISH_PRESSURE) raw -= 3.0 }

        val score = raw.roundToInt().coerceIn(5, 99)
        val eligible = disqualifier == null && score >= 58
        val upside = (14.0 + (score - 55).coerceAtLeast(0) * 0.62).coerceIn(12.0, 42.0)

        return HorizonSuitability(
            horizon = InvestmentHorizon.MEDIUM_TERM,
            score = score,
            tier = scoreToTier(score),
            expectedUpsidePct = upside,
            isEligible = eligible,
            disqualifierReason = disqualifier,
            thesisFa = "هم‌راستایی روند میان‌مدت، برتری نسبت به شاخص، ارزش‌گذاری معقول و انباشت چندروزه"
        )
    }

    private fun evaluateLongTermHorizon(
        stock: StockSnapshot,
        breakdown: ValueFactorBreakdown,
        indicators: TechnicalIndicators?,
        rsSeries: RelativeStrengthSeries?,
        dividendSummary: DividendEventSummary?,
        bearishNewsCount: Int,
        macroAligned: Boolean?,
        regime: MarketRegimeAssessment?
    ): HorizonSuitability {
        val isEtf = stock.board == MarketBoard.ETF
        val isCommodity = stock.board == MarketBoard.COMMODITY_ENERGY
        val sectorPe = (stock.sectorPe ?: 10.0).coerceAtLeast(4.0)
        var disqualifier: String? = null

        if (!isEtf && !isCommodity) {
            if ((stock.eps ?: 0.0) <= 0.0) {
                disqualifier = "برای سرمایه‌گذاری بلندمدت، سودآوری واقعی (EPS مثبت) الزامی است"
            } else if (stock.computedPe == null || stock.computedPe!! <= 0.0) {
                disqualifier = "نسبت P/E معتبر برای ارزش‌گذاری بلندمدت موجود نیست"
            } else if (stock.computedPe!! > max(16.0, sectorPe * 1.25)) {
                disqualifier = "حاشیه امنیت قیمتی (P/E) برای دید بلندمدت کافی نیست"
            }
        } else if (isEtf && (stock.etfNavBubblePct ?: 0.0) >= 1.5) {
            disqualifier = "صندوق دارای حباب مثبت قیمتی نسبت به NAV است"
        }

        if (disqualifier == null) {
            if (stock.isSellQueue) {
                disqualifier = "قفل در صف فروش؛ زمان مناسب بررسی پس از جمع‌آوری صف است"
            } else if (stock.isLowLiquidity || stock.valueRial < 4_000_000_000L) {
                disqualifier = "عمق نقدشوندگی برای نگهداری بلندمدت کافی نیست"
            } else if (bearishNewsCount >= 1 && stock.newsImpactDelta <= -10) {
                disqualifier = "هشدار کدال یا ابهام بنیادی فعال دارد"
            } else if (indicators != null && indicators.rsi14 > 73.0) {
                disqualifier = "فاصله زیاد از میانگین‌های تعادلی؛ بهتر است در اصلاح بررسی شود"
            }
        }

        var raw = (breakdown.fundamentalValueScore * 0.42) +
            (breakdown.technicalStructureScore * 0.18) +
            (breakdown.newsCodalMacroScore * 0.14) +
            (breakdown.liquiditySafetyScore * 0.14) +
            (breakdown.smartMoneyFlowScore * 0.12)

        val pe = stock.computedPe
        if (!isEtf && pe != null && pe > 0.0 && pe <= sectorPe * 0.85) raw += 7.0
        if ((dividendSummary?.estimatedDpsYieldPct ?: 0.0) >= 8.0) raw += 5.0
        if (macroAligned == true) raw += 4.0
        if (indicators?.obvTrendRising == true) raw += 4.0
        if (rsSeries?.isOutperforming == true) raw += 3.0
        if (stock.marketCapRial >= 50_000_000_000_000L) raw += 4.0
        regime?.let { if (it.kind == MarketRegimeKind.BEARISH_PRESSURE) raw -= 1.0 }

        val score = raw.roundToInt().coerceIn(5, 99)
        val eligible = disqualifier == null && score >= 60
        val peDiscountUpside = if (pe != null && pe > 0.0 && sectorPe > pe) {
            ((sectorPe - pe) / pe) * 100.0
        } else 0.0
        val upside = (22.0 + peDiscountUpside.coerceIn(0.0, 45.0) + (score - 60).coerceAtLeast(0) * 0.7)
            .coerceIn(20.0, 85.0)

        return HorizonSuitability(
            horizon = InvestmentHorizon.LONG_TERM,
            score = score,
            tier = scoreToTier(score),
            expectedUpsidePct = upside,
            isEligible = eligible,
            disqualifierReason = disqualifier,
            thesisFa = "ارزندگی ذاتی (EPS و تخفیف P/E)، پوشش تورمی/کلان، نقدشوندگی عمیق و نگهداری پایدار"
        )
    }

    private fun computeValidatedSupport(stock: StockSnapshot, indicators: TechnicalIndicators?): Long {
        val last = stock.lastPrice.coerceAtLeast(1L)
        val s1 = indicators?.support1?.takeIf { it in (last * 0.78)..(last * 0.99) }
        val valLow = indicators?.valueAreaLow?.takeIf { it in (last * 0.80)..(last * 0.99) }
        val atrSupport = indicators?.atr14?.takeIf { it > 0.0 }?.let { (last - it * 1.6).coerceAtLeast(last * 0.85) }
        val best = listOfNotNull(s1, valLow, atrSupport).maxOrNull()?.roundToLong()
        return best ?: stock.signal.stopLoss.takeIf { it in 1L until last } ?: (last * 0.93).roundToLong()
    }

    private fun computeTargetBand(
        stock: StockSnapshot,
        indicators: TechnicalIndicators?,
        bestHorizon: InvestmentHorizon,
        expectedUpsidePct: Double
    ): Pair<Long, Long> {
        val last = stock.lastPrice.coerceAtLeast(1L)
        val techR1 = indicators?.resistance1?.takeIf { it > last * 1.02 }
        val techR2 = indicators?.resistance2?.takeIf { it > (techR1 ?: (last * 1.04)) }

        val horizonLowMult = 1.0 + (expectedUpsidePct * 0.72 / 100.0)
        val horizonHighMult = 1.0 + (expectedUpsidePct * 1.15 / 100.0)

        val fundFairValue = if (stock.board != MarketBoard.ETF &&
            (stock.eps ?: 0.0) > 0.0 &&
            (stock.sectorPe ?: 0.0) > 0.0 &&
            bestHorizon != InvestmentHorizon.SHORT_TERM
        ) {
            (stock.eps!! * stock.sectorPe!!).takeIf { it > last * 1.05 && it < last * 2.2 }
        } else null

        val rawLow = max(last * horizonLowMult, techR1 ?: 0.0)
        val rawHigh = listOfNotNull(
            last * horizonHighMult,
            techR2,
            fundFairValue
        ).maxOrNull() ?: (rawLow * 1.08)

        val cleanLow = rawLow.roundToLong().coerceAtLeast((last * 1.05).roundToLong())
        val cleanHigh = max(cleanLow + (last * 0.03).roundToLong(), rawHigh.roundToLong())
        return cleanLow to cleanHigh
    }

    private fun isMacroTailwind(kind: MacroBetaKind, macroTickers: List<MacroTicker>): Boolean? {
        if (macroTickers.isEmpty()) return null
        val usdUp = macroTickers.firstOrNull { it.id == "price_dollar_rl" || it.id == "usdt_irt" }?.changePct?.let { it > 0.15 }
        val goldUp = macroTickers.firstOrNull { it.id == "geram18" || it.id == "ons" || it.id == "gold_ounce" }?.changePct?.let { it > 0.15 }
        val oilUp = macroTickers.firstOrNull { it.id == "oil_brent" || it.id == "brent_yahoo" }?.changePct?.let { it > 0.15 }
        return when (kind) {
            MacroBetaKind.USD_EXPORT_LINKED -> (usdUp == true || oilUp == true)
            MacroBetaKind.GOLD_COMMODITY -> (goldUp == true || usdUp == true)
            MacroBetaKind.DOMESTIC_RIAL -> if (usdUp == false) true else null
            MacroBetaKind.FIXED_INCOME -> null
        }
    }

    private fun buildReasonsList(
        stock: StockSnapshot,
        breakdown: ValueFactorBreakdown,
        indicators: TechnicalIndicators?,
        rsSeries: RelativeStrengthSeries?,
        backtest: BacktestSummary?,
        multiDayFlow: MultiDayFlowSummary?,
        dividendSummary: DividendEventSummary?,
        sectorStat: SectorRotationStat?,
        macroAligned: Boolean?,
        isBullishDivergence: Boolean,
        volRatio: Double
    ): List<String> = buildList {
        val pe = stock.computedPe
        val secPe = stock.sectorPe
        if (stock.board == MarketBoard.ETF && stock.etfNavBubblePct != null && stock.etfNavBubblePct <= -0.6) {
            add("معامله با تخفیف ${String.format("%.1f", abs(stock.etfNavBubblePct))}٪ زیر NAV ابطال صندوق")
        } else if (pe != null && pe > 0.0 && (stock.eps ?: 0.0) > 0.0) {
            if (secPe != null && pe < secPe * 0.92) {
                add("ارزندگی بنیادی: P/E=${String.format("%.1f", pe)} با تخفیف چشمگیر نسبت به میانگین گروه (${String.format("%.1f", secPe)})")
            } else if (pe <= 9.5) {
                add("سودآوری باکیفیت و نسبت قیمت به درآمد جذاب (P/E=${String.format("%.1f", pe)})")
            }
        }
        dividendSummary?.estimatedDpsYieldPct?.takeIf { it >= 6.0 }?.let { y ->
            add("پتانسیل بازده سود نقدی (DPS) حدود ${String.format("%.1f", y)}٪")
        }

        if (stock.clientFlow.buyerPowerRatio >= 1.5 || stock.clientFlow.netIndividualMoneyRial > 0L) {
            val netMT = stock.clientFlow.netIndividualMoneyRial / 10_000_000.0
            if (stock.clientFlow.buyerPowerRatio >= 1.45) {
                add("جریان پول هوشمند قوی (قدرت خریدار ${String.format("%.2f", stock.clientFlow.buyerPowerRatio)}x و خالص ${SignalAndRadarEngine.formatTomansShort(netMT)})")
            }
        }
        if (multiDayFlow != null && multiDayFlow.consecutiveInflowDays >= 2) {
            add("استمرار ورود پول حقیقی طی ${multiDayFlow.consecutiveInflowDays} روز معاملاتی متوالی")
        }
        if (stock.isCodeToCodeBullish) add("تغییر مالکیت و کدبه‌کد حمایتی از حقوقی به حقیقی")
        if (stock.isQueueBreakDetected) add("الگوی صف‌شکنی و چرخش تقاضا در عمق سفارشات")
        if (volRatio >= 1.7) add("جهش حجم معاملات (${String.format("%.1f", volRatio)} برابر میانگین ۳۰ روزه)")

        if (indicators != null) {
            if (indicators.ema9 > indicators.ema20 && indicators.ema20 > indicators.ema50) {
                add("آرایش صعودی میانگین‌های متحرک (EMA9 > EMA20 > EMA50)")
            }
            if (indicators.bollingerBandwidthPct in 0.5..11.5) {
                add("فشردگی باندهای بولینگر (${String.format("%.1f", indicators.bollingerBandwidthPct)}٪) و آمادگی شکست حرکتی")
            }
            if (isBullishDivergence) {
                add("واگرایی مثبت اندیکاتوری در کف قیمتی (نشانگر چرخش تقاضا)")
            }
            if (indicators.obvTrendRising) {
                add("روند صعودی شاخص حجم تعادلی (OBV) تاییدکننده انباشت")
            }
        }
        rsSeries?.takeIf { it.isOutperforming && it.rsReturnDeltaPct >= 2.5 }?.let {
            add("آلفای مثبت ${String.format("%+.1f", it.rsReturnDeltaPct)}٪ عملکردی نسبت به شاخص کل")
        }
        backtest?.takeIf { it.totalTrades >= 3 && it.winRatePct >= 52.0 }?.let {
            add("نرخ موفقیت تاریخی ${String.format("%.0f", it.winRatePct)}٪ در بررسی بک‌تست (${it.totalTrades} الگو)")
        }
        if (sectorStat != null && sectorStat.rank in 1..5) {
            add("حضور در صنعت پیشرو #${sectorStat.rank} بازار (${sectorStat.sectorName})")
        }
        if (macroAligned == true) {
            add("هم‌راستایی مثبت با روند بازارهای موازی (${stock.macroBetaKind.shortFa})")
        }
        if (isEmpty() && breakdown.liquiditySafetyScore >= 60) {
            add("تعادل مناسب میان عمق نقدشوندگی، ساختار قیمتی و ثبات تابلو")
        }
    }.distinct().take(5)

    private fun buildCatalystNotes(
        stock: StockSnapshot,
        symbolNews: List<MarketNewsItem>,
        dividendSummary: DividendEventSummary?,
        sectorStat: SectorRotationStat?,
        macroAligned: Boolean?
    ): List<String> = buildList {
        symbolNews.filter { it.impact == NewsImpact.BULLISH_CATALYST }.take(2).forEach { n ->
            add("${n.source.titleFa}: ${n.title}")
        }
        dividendSummary?.highlightLabelFa?.let { add(it) }
        if (sectorStat != null && sectorStat.rank <= 6) {
            add("چرخش نقدینگی صنعت «${sectorStat.sectorName}» (رتبه ${sectorStat.rank})")
        }
        if (macroAligned == true) {
            add("محرک کلان: ${stock.macroAlignmentNote ?: stock.macroBetaKind.titleFa}")
        }
    }.distinct().take(3)

    private fun buildRiskWarnings(
        stock: StockSnapshot,
        indicators: TechnicalIndicators?,
        isBearishDivergence: Boolean,
        bearishNewsCount: Int,
        regime: MarketRegimeAssessment?
    ): List<String> = buildList {
        if (stock.isBuyQueue && stock.orderBookBidAskRatio >= 3.5) {
            add("قفل در صف خرید؛ از تعقیب هیجانی خارج از قیمت تعادلی پرهیز شود")
        }
        if (stock.dumpScore in 35..57) {
            add("فشار عرضه نسبی (${stock.dumpScore}٪) رصد شود و حد حمایت رعایت گردد")
        }
        if (indicators != null && indicators.rsi14 >= 68.0) {
            add("شاخص RSI در محدوده داغ (${String.format("%.0f", indicators.rsi14)})؛ ورود پله‌ای توصیه می‌شود")
        }
        if (isBearishDivergence) {
            add("واگرایی منفی کوتاه‌مدت در چارت؛ احتمال نوسان اصلاحی پیش از ادامه رشد")
        }
        if (bearishNewsCount > 0) {
            add("خبر یا اطلاعیه احتیاطی مرتبط در کدال/رسانه‌ها ثبت شده است")
        }
        if (regime?.kind == MarketRegimeKind.BEARISH_PRESSURE) {
            add("رژیم کلی بازار در وضعیت فشار فروش است؛ مدیریت حجم پله‌ای ضروری است")
        }
    }.distinct().take(3)

    private fun scoreToTier(score: Int): DiscoveryConvictionTier = when {
        score >= 76 -> DiscoveryConvictionTier.ELITE
        score >= 65 -> DiscoveryConvictionTier.STRONG
        else -> DiscoveryConvictionTier.QUALIFIED
    }
}
