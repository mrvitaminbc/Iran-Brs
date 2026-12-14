package com.example.domain

import com.example.model.CustomScreenerStrategy
import com.example.model.EtfNavInfo
import com.example.model.HoldingValuationItem
import com.example.model.JournalPerformanceSummary
import com.example.model.JournalTradeStatus
import com.example.model.MarketBoard
import com.example.model.OptionContractItem
import com.example.model.OptionKind
import com.example.model.OptionsMarketSummary
import com.example.model.PortfolioAlertKind
import com.example.model.PortfolioHolding
import com.example.model.PortfolioSmartAlertItem
import com.example.model.PortfolioValuationSummary
import com.example.model.PositionSizingPlan
import com.example.model.ScreenerCondition
import com.example.model.ScreenerMetric
import com.example.model.ScreenerOperator
import com.example.model.StockSnapshot
import com.example.model.TradeJournalRecord
import kotlin.math.max
import kotlin.math.roundToLong

object ScreenerEngine {

    private val conditionJsonRegex = Regex(
        """\{\s*"metric"\s*:\s*"([^"]+)"\s*,\s*"op"\s*:\s*"([^"]+)"\s*,\s*"threshold"\s*:\s*([-0-9.eE]+)\s*\}"""
    )

    fun metricValue(stock: StockSnapshot, metric: ScreenerMetric): Double? {
        return when (metric) {
            ScreenerMetric.BUYER_POWER -> stock.clientFlow.buyerPowerRatio
            ScreenerMetric.NET_MONEY_MT -> stock.clientFlow.netIndividualMoneyRial / 10_000_000.0
            ScreenerMetric.VOLUME_RATIO ->
                if (stock.avgVolume30 > 0L) stock.volumeToAvg30Ratio else stock.volumeToBaseRatio
            ScreenerMetric.SIGNAL_SCORE -> stock.signal.score.toDouble()
            ScreenerMetric.LAST_CHANGE_PCT -> stock.lastChangePct
            ScreenerMetric.PE_RATIO -> stock.computedPe
            ScreenerMetric.ORDERBOOK_RATIO -> stock.orderBookBidAskRatio
        }
    }

    fun evaluateCondition(stock: StockSnapshot, condition: ScreenerCondition): Boolean {
        val value = metricValue(stock, condition.metric) ?: return false
        return when (condition.operator) {
            ScreenerOperator.GTE -> value >= condition.threshold
            ScreenerOperator.LTE -> value <= condition.threshold
        }
    }

    fun filterStocks(
        stocks: List<StockSnapshot>,
        strategy: CustomScreenerStrategy
    ): List<StockSnapshot> {
        return stocks.filter { stock ->
            if (strategy.excludeLowLiquidity && stock.isLowLiquidity) return@filter false
            if (strategy.onlyCodeToCode && !stock.isCodeToCodeBullish && !stock.isQueueBreakDetected) {
                return@filter false
            }
            strategy.conditions.all { cond -> evaluateCondition(stock, cond) }
        }.sortedByDescending { it.signal.score }
    }

    fun serializeConditions(conditions: List<ScreenerCondition>): String {
        return conditions.joinToString(prefix = "[", postfix = "]", separator = ",") { c ->
            """{"metric":"${c.metric.name}","op":"${c.operator.name}","threshold":${c.threshold}}"""
        }
    }

    fun deserializeConditions(json: String): List<ScreenerCondition> {
        return conditionJsonRegex.findAll(json).mapNotNull { match ->
            val metricName = match.groupValues[1]
            val opName = match.groupValues[2]
            val threshold = match.groupValues[3].toDoubleOrNull() ?: return@mapNotNull null
            val metric = ScreenerMetric.entries.firstOrNull { it.name == metricName }
                ?: return@mapNotNull null
            val op = ScreenerOperator.entries.firstOrNull { it.name == opName }
                ?: return@mapNotNull null
            ScreenerCondition(metric, op, threshold)
        }.toList()
    }

    fun defaultPresets(): List<CustomScreenerStrategy> = listOf(
        CustomScreenerStrategy(
            id = -1L,
            name = "شکارچی پول هوشمند + حجم بالا",
            conditions = listOf(
                ScreenerCondition(ScreenerMetric.BUYER_POWER, ScreenerOperator.GTE, 1.8),
                ScreenerCondition(ScreenerMetric.VOLUME_RATIO, ScreenerOperator.GTE, 1.6),
                ScreenerCondition(ScreenerMetric.NET_MONEY_MT, ScreenerOperator.GTE, 500.0)
            ),
            onlyCodeToCode = false,
            excludeLowLiquidity = true
        ),
        CustomScreenerStrategy(
            id = -2L,
            name = "ارزنده و کم‌ریسک (P/E پایین + امتیاز جامع بالا)",
            conditions = listOf(
                ScreenerCondition(ScreenerMetric.PE_RATIO, ScreenerOperator.LTE, 9.5),
                ScreenerCondition(ScreenerMetric.SIGNAL_SCORE, ScreenerOperator.GTE, 65.0),
                ScreenerCondition(ScreenerMetric.BUYER_POWER, ScreenerOperator.GTE, 1.3)
            ),
            onlyCodeToCode = false,
            excludeLowLiquidity = true
        ),
        CustomScreenerStrategy(
            id = -3L,
            name = "تایید کدبه‌کد و صف‌شکنی",
            conditions = listOf(
                ScreenerCondition(ScreenerMetric.VOLUME_RATIO, ScreenerOperator.GTE, 1.5),
                ScreenerCondition(ScreenerMetric.LAST_CHANGE_PCT, ScreenerOperator.LTE, 4.0)
            ),
            onlyCodeToCode = true,
            excludeLowLiquidity = true
        )
    )

    fun backtestStrategy(
        strategy: CustomScreenerStrategy,
        universeStocks: List<StockSnapshot>,
        candlesByInsCode: Map<String, List<com.example.model.DailyCandle>>,
        holdDays: Int = 5
    ): com.example.model.ScreenerBacktestResult {
        val matched = filterStocks(universeStocks, strategy)
        val candidates = (if (matched.isNotEmpty()) matched else universeStocks).take(25)
        val minVolRatio = strategy.conditions
            .firstOrNull { it.metric == ScreenerMetric.VOLUME_RATIO && it.operator == ScreenerOperator.GTE }
            ?.threshold ?: 1.35
        val minChangePct = strategy.conditions
            .firstOrNull { it.metric == ScreenerMetric.LAST_CHANGE_PCT && it.operator == ScreenerOperator.GTE }
            ?.threshold ?: -1.0
        val maxChangePct = strategy.conditions
            .firstOrNull { it.metric == ScreenerMetric.LAST_CHANGE_PCT && it.operator == ScreenerOperator.LTE }
            ?.threshold ?: 6.0

        val tradeReturns = mutableListOf<Double>()
        val symbolReturns = mutableListOf<Pair<String, Double>>()
        val benchmarkReturns = mutableListOf<Double>()

        candidates.forEach { stock ->
            val candles = candlesByInsCode[stock.insCode].orEmpty()
            if (candles.size < 25) return@forEach

            val feeClass = TseCommissionCalculator.classifyStock(stock)
            val roundTripPct = feeClass.roundTripPct

            val firstClose = candles.first().close
            val lastClose = candles.last().close
            if (firstClose > 0.0) {
                benchmarkReturns.add(((lastClose - firstClose) / firstClose) * 100.0)
            }

            var perSymReturnSum = 0.0
            var perSymCount = 0
            var idx = 20
            while (idx + holdDays < candles.size) {
                val prevVols = candles.subList(idx - 20, idx).map { it.volume }.average().coerceAtLeast(1.0)
                val curr = candles[idx]
                val prev = candles[idx - 1]
                val dayChgPct = if (prev.close > 0.0) ((curr.close - prev.close) / prev.close) * 100.0 else 0.0
                val volRatio = curr.volume.toDouble() / prevVols

                val sma20 = candles.subList(idx - 19, idx + 1).map { it.close }.average()
                val bullishStructure = curr.close >= sma20 * 0.99

                if (volRatio >= minVolRatio && dayChgPct in minChangePct..maxChangePct && bullishStructure) {
                    val exitCandle = candles[idx + holdDays]
                    if (curr.close > 0.0) {
                        val rawRet = ((exitCandle.close - curr.close) / curr.close) * 100.0
                        val netRet = rawRet - roundTripPct
                        tradeReturns.add(netRet)
                        perSymReturnSum += netRet
                        perSymCount++
                        idx += holdDays // avoid overlapping signals
                        continue
                    }
                }
                idx++
            }
            if (perSymCount > 0) {
                symbolReturns.add(stock.symbol to (perSymReturnSum / perSymCount))
            }
        }

        val totalTrades = tradeReturns.size
        val wins = tradeReturns.count { it > 0.0 }
        val winRate = if (totalTrades > 0) (wins.toDouble() / totalTrades) * 100.0 else 0.0
        val avgRet = if (totalTrades > 0) tradeReturns.average() else 0.0

        // Scale total hold-window benchmark to same 5-day horizon (~15 intervals over 90 days)
        val rawBenchAvg = if (benchmarkReturns.isNotEmpty()) benchmarkReturns.average() else 0.0
        val horizonBench = rawBenchAvg * (holdDays.toDouble() / 90.0)

        var equity = 100.0
        var peak = 100.0
        var maxDd = 0.0
        tradeReturns.forEach { ret ->
            equity *= (1.0 + ret / 100.0)
            if (equity > peak) peak = equity
            val dd = if (peak > 0.0) ((peak - equity) / peak) * 100.0 else 0.0
            if (dd > maxDd) maxDd = dd
        }

        return com.example.model.ScreenerBacktestResult(
            strategyName = strategy.name,
            testedSymbolsCount = candidates.count { (candlesByInsCode[it.insCode]?.size ?: 0) >= 25 },
            totalSignals = totalTrades,
            winRatePct = winRate,
            avgReturnPct = avgRet,
            benchmarkReturnPct = horizonBench,
            excessReturnPct = avgRet - horizonBench,
            maxDrawdownPct = maxDd,
            topSymbols = symbolReturns.sortedByDescending { it.second }.take(3).map { it.first }
        )
    }
}

object TseCommissionCalculator {

    fun classifyStock(stock: StockSnapshot): com.example.model.TseAssetFeeClass {
        return classify(stock.board, stock.symbol, stock.name)
    }

    fun classify(
        board: com.example.model.MarketBoard,
        symbol: String,
        name: String
    ): com.example.model.TseAssetFeeClass {
        val label = "$symbol $name"
        val isEtf = board == com.example.model.MarketBoard.ETF || label.contains("صندوق")
        if (!isEtf) return com.example.model.TseAssetFeeClass.EQUITY

        return when {
            label.contains("طلا") || label.contains("سکه") || label.contains("عیار") ||
                label.contains("کهربا") || label.contains("گوهر") || label.contains("زر") ||
                label.contains("مثقال") || label.contains("آتش") || label.contains("لیان") ->
                com.example.model.TseAssetFeeClass.GOLD_ETF

            label.contains("درآمد ثابت") || label.contains("ثابت") || label.contains("کمند") ||
                label.contains("امین") || label.contains("کیان") || label.contains("یاقوت") ||
                label.contains("اعتماد") || label.contains("کارا") || label.contains("افرا") ||
                label.contains("ماهور") || label.contains("لبخند") ->
                com.example.model.TseAssetFeeClass.FIXED_INCOME_ETF

            else -> com.example.model.TseAssetFeeClass.EQUITY_ETF
        }
    }

    fun breakEvenSellPrice(
        entryPrice: Long,
        feeClass: com.example.model.TseAssetFeeClass = com.example.model.TseAssetFeeClass.EQUITY
    ): Long {
        if (entryPrice <= 0L) return 0L
        val raw = entryPrice.toDouble() * (1.0 + feeClass.buyFeeRate) / (1.0 - feeClass.sellFeeRate)
        return kotlin.math.ceil(raw).toLong()
    }

    fun netPnlRial(
        shares: Long,
        entryPrice: Long,
        sellOrCurrentPrice: Long,
        feeClass: com.example.model.TseAssetFeeClass = com.example.model.TseAssetFeeClass.EQUITY
    ): Long {
        if (shares <= 0L || entryPrice <= 0L || sellOrCurrentPrice <= 0L) return 0L
        val totalCost = shares.toDouble() * entryPrice * (1.0 + feeClass.buyFeeRate)
        val netProceeds = shares.toDouble() * sellOrCurrentPrice * (1.0 - feeClass.sellFeeRate)
        return (netProceeds - totalCost).roundToLong()
    }
}

object CorporateActionCalculator {

    /**
     * Computes Tehran Stock Exchange theoretical post-event reopening price after:
     * - Cash Dividend (DPS in Rial per share)
     * - Capital increase from cash contribution (آورده نقدی, nominal = 1000 Rial/share)
     * - Bonus shares / retained earnings / revaluation (سود انباشته / تجدید ارزیابی)
     */
    fun calculateTheoreticalReopen(
        preClosePrice: Long,
        dpsRial: Long = 0L,
        cashIncreasePct: Double = 0.0,
        bonusIncreasePct: Double = 0.0
    ): com.example.model.TheoreticalReopenResult {
        val safePreClose = preClosePrice.coerceAtLeast(1L)
        val safeDps = dpsRial.coerceIn(0L, safePreClose)
        val cashRatio = cashIncreasePct.coerceIn(0.0, 5000.0) / 100.0
        val bonusRatio = bonusIncreasePct.coerceIn(0.0, 5000.0) / 100.0

        val denominator = 1.0 + cashRatio + bonusRatio
        val postDivPrice = (safePreClose - safeDps).toDouble()
        val theoreticalDouble = (postDivPrice + cashRatio * 1000.0) / denominator
        val theoreticalLong = theoreticalDouble.roundToLong().coerceAtLeast(100L)
        val rightShare = if (cashRatio > 0.0) (theoreticalLong - 1000L).coerceAtLeast(0L) else 0L
        val adjPct = ((theoreticalLong - safePreClose).toDouble() / safePreClose.toDouble()) * 100.0

        return com.example.model.TheoreticalReopenResult(
            preClosePrice = safePreClose,
            dpsRial = safeDps,
            cashIncreasePct = cashIncreasePct.coerceAtLeast(0.0),
            bonusIncreasePct = bonusIncreasePct.coerceAtLeast(0.0),
            theoreticalPrice = theoreticalLong,
            rightShareTheoreticalPrice = rightShare,
            priceAdjustmentPct = adjPct
        )
    }
}

object PositionSizingCalculator {

    fun calculatePlan(
        portfolioCapitalRial: Long,
        riskPct: Double,
        entryPrice: Long,
        stopLossPrice: Long,
        target1Price: Long,
        target2Price: Long,
        feeClass: com.example.model.TseAssetFeeClass = com.example.model.TseAssetFeeClass.EQUITY,
        atr14: Double = 0.0
    ): PositionSizingPlan {
        val safeCapital = portfolioCapitalRial.coerceAtLeast(10_000_000L)
        val safeRiskPct = riskPct.coerceIn(0.25, 10.0)
        val maxRiskRial = (safeCapital * (safeRiskPct / 100.0)).roundToLong().coerceAtLeast(1L)

        val safeEntry = entryPrice.coerceAtLeast(1L)
        val rawRiskPerShare = (safeEntry - stopLossPrice).coerceAtLeast((safeEntry * 0.03).roundToLong().coerceAtLeast(1L))
        val sharesByRisk = maxRiskRial / rawRiskPerShare
        val maxSharesByCap = safeCapital / safeEntry
        val recommendedShares = sharesByRisk.coerceAtMost(maxSharesByCap).coerceAtLeast(0L)
        val positionValue = recommendedShares * safeEntry
        val weightPct = ((positionValue.toDouble() / safeCapital.toDouble()) * 100.0).coerceIn(0.0, 100.0)

        val profitT1 = TseCommissionCalculator.netPnlRial(
            recommendedShares,
            safeEntry,
            target1Price.coerceAtLeast(safeEntry),
            feeClass
        ).coerceAtLeast(0L)
        val profitT2 = TseCommissionCalculator.netPnlRial(
            recommendedShares,
            safeEntry,
            target2Price.coerceAtLeast(safeEntry),
            feeClass
        ).coerceAtLeast(0L)
        val breakEven = TseCommissionCalculator.breakEvenSellPrice(safeEntry, feeClass)

        val effectiveAtr = if (atr14 > 0.0) atr14 else (rawRiskPerShare.toDouble() / 1.5)
        val atrTrailingStop = if (target1Price >= safeEntry) {
            maxOf(stopLossPrice, (target1Price - 1.6 * effectiveAtr).roundToLong())
                .coerceIn(stopLossPrice.coerceAtMost(safeEntry), target1Price.coerceAtLeast(safeEntry))
        } else {
            (safeEntry + 1.6 * effectiveAtr).roundToLong()
        }
        val partialT1 = recommendedShares / 2L
        val remainingT2 = (recommendedShares - partialT1).coerceAtLeast(0L)

        return PositionSizingPlan(
            portfolioCapitalRial = safeCapital,
            riskPct = safeRiskPct,
            maxRiskRial = maxRiskRial,
            riskPerShareRial = rawRiskPerShare,
            recommendedShares = recommendedShares,
            positionValueRial = positionValue,
            positionWeightPct = weightPct,
            expectedProfitT1Rial = profitT1,
            expectedProfitT2Rial = profitT2,
            breakEvenSellPrice = breakEven,
            feeLabelFa = "${feeClass.titleFa} (${String.format("%.2f", feeClass.roundTripPct)}٪)",
            atrTrailingStopPrice = atrTrailingStop,
            partialExitSharesT1 = partialT1,
            remainingSharesT2 = remainingT2
        )
    }

    fun summarizeJournal(
        trades: List<TradeJournalRecord>,
        livePrices: Map<String, Long>,
        initialCapitalRial: Long,
        feeClassByInsCode: Map<String, com.example.model.TseAssetFeeClass> = emptyMap()
    ): JournalPerformanceSummary {
        val openTrades = trades.filter { it.status == JournalTradeStatus.OPEN }
        val closedTrades = trades.filter { it.status == JournalTradeStatus.CLOSED && it.exitPrice != null }

        fun pnlFor(trade: TradeJournalRecord, price: Long): Long {
            val fee = feeClassByInsCode[trade.insCode]
            return if (fee != null) {
                TseCommissionCalculator.netPnlRial(trade.shares, trade.entryPrice, price, fee)
            } else {
                (price - trade.entryPrice) * trade.shares
            }
        }

        val wins = closedTrades.count { pnlFor(it, it.exitPrice ?: 0L) > 0L }
        val winRate = if (closedTrades.isNotEmpty()) (wins.toDouble() / closedTrades.size) * 100.0 else 0.0

        var realizedPnl = 0L
        val equityPoints = mutableListOf(initialCapitalRial.toDouble())
        var runningEquity = initialCapitalRial.toDouble()
        closedTrades.sortedBy { it.closedAtMillis ?: it.openedAtMillis }.forEach { trade ->
            val pnl = pnlFor(trade, trade.exitPrice ?: trade.entryPrice)
            realizedPnl += pnl
            runningEquity += pnl.toDouble()
            equityPoints.add(runningEquity.coerceAtLeast(0.0))
        }

        val unrealizedPnl = openTrades.sumOf { trade ->
            val mark = livePrices[trade.insCode] ?: trade.entryPrice
            pnlFor(trade, mark)
        }

        return JournalPerformanceSummary(
            openCount = openTrades.size,
            closedCount = closedTrades.size,
            winRatePct = winRate,
            realizedPnlRial = realizedPnl,
            unrealizedPnlRial = unrealizedPnl,
            equityCurvePoints = if (equityPoints.size >= 2) equityPoints else listOf(
                initialCapitalRial.toDouble(),
                (initialCapitalRial + unrealizedPnl).coerceAtLeast(0L).toDouble()
            )
        )
    }
}

object OptionsAndEtfAnalyzer {

    fun classifyEtfCategory(stock: StockSnapshot): com.example.model.EtfCategory {
        val label = "${stock.symbol} ${stock.name}"
        return when {
            label.contains("طلا") || label.contains("سکه") || label.contains("عیار") ||
                label.contains("کهربا") || label.contains("گوهر") || label.contains("زر") ||
                label.contains("مثقال") || label.contains("آتش") || label.contains("لیان") ->
                com.example.model.EtfCategory.GOLD

            label.contains("اهرم") || label.contains("توان") || label.contains("جهش") ||
                label.contains("شتاب") || label.contains("موج") || label.contains("بیدار") ->
                com.example.model.EtfCategory.LEVERAGED

            label.contains("درآمد ثابت") || label.contains("ثابت") || label.contains("کمند") ||
                label.contains("امین") || label.contains("کیان") || label.contains("یاقوت") ||
                label.contains("اعتماد") || label.contains("کارا") || label.contains("افرا") ||
                label.contains("ماهور") || label.contains("لبخند") ->
                com.example.model.EtfCategory.FIXED_INCOME

            else -> com.example.model.EtfCategory.EQUITY
        }
    }

    fun computeEtfBubblePct(marketPrice: Long, cancelNav: Long): Double? {
        if (marketPrice <= 0L || cancelNav <= 0L) return null
        return ((marketPrice - cancelNav).toDouble() / cancelNav.toDouble()) * 100.0
    }

    fun applyEtfNavEnrichment(
        stocks: List<StockSnapshot>,
        navMap: Map<String, EtfNavInfo>
    ): List<StockSnapshot> {
        if (navMap.isEmpty()) return stocks
        return stocks.map { stock ->
            val info = navMap[stock.insCode] ?: navMap[stock.symbol]
            if (info != null && info.cancelNav > 0L) {
                val bubble = computeEtfBubblePct(stock.lastPrice, info.cancelNav)
                stock.copy(
                    etfCancelNav = info.cancelNav,
                    etfNavBubblePct = bubble
                )
            } else stock
        }
    }

    fun summarizeOptions(contracts: List<OptionContractItem>): OptionsMarketSummary {
        val sorted = contracts.sortedByDescending { it.valueRial }
        val callVal = sorted.filter { it.kind == OptionKind.CALL }.sumOf { it.valueRial }
        val putVal = sorted.filter { it.kind == OptionKind.PUT }.sumOf { it.valueRial }
        val pcr = if (callVal > 0L) putVal.toDouble() / callVal.toDouble() else if (putVal > 0L) 2.0 else 0.0
        val sentiment = when {
            sorted.isEmpty() -> "داده قراردادهای اختیار در دسترس نیست"
            pcr < 0.45 -> "غلبه سنگین اختیار خرید (انتظار صعودی بازار)"
            pcr > 0.95 -> "افزایش تقاضای اختیار فروش (پوشش ریسک و احتیاط)"
            else -> "تعادل نسبی جریان اختیار خرید و فروش"
        }
        return OptionsMarketSummary(
            contracts = sorted,
            callValueRial = callVal,
            putValueRial = putVal,
            putCallRatio = pcr,
            sentimentLabel = sentiment
        )
    }
}

object PortfolioValuationEngine {

    fun normalizePersianText(raw: String): String {
        val sb = StringBuilder(raw.length)
        raw.trim().forEach { ch ->
            when (ch) {
                'ي', 'ى' -> sb.append('ی')
                'ك' -> sb.append('ک')
                'ـ' -> Unit
                in '۰'..'۹' -> sb.append(('0' + (ch - '۰')))
                in '٠'..'٩' -> sb.append(('0' + (ch - '٠')))
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun parsePositiveLongInput(raw: String): Long? {
        val cleaned = normalizePersianText(raw)
            .replace(",", "")
            .replace("،", "")
            .replace("_", "")
            .replace(" ", "")
        if (cleaned.isEmpty()) return null
        return cleaned.toLongOrNull()?.takeIf { it > 0L }
    }

    fun findBestMatchingStock(
        symbolOrCode: String,
        stocks: List<StockSnapshot>
    ): StockSnapshot? {
        val normQuery = normalizePersianText(symbolOrCode)
        if (normQuery.isEmpty() || stocks.isEmpty()) return null
        return stocks.firstOrNull { it.insCode == normQuery }
            ?: stocks.firstOrNull { normalizePersianText(it.symbol).equals(normQuery, ignoreCase = true) }
            ?: stocks.firstOrNull { normalizePersianText(it.symbol).contains(normQuery, ignoreCase = true) }
            ?: stocks.firstOrNull { normalizePersianText(it.name).contains(normQuery, ignoreCase = true) }
    }

    fun evaluateHoldings(
        holdings: List<PortfolioHolding>,
        stocks: List<StockSnapshot>
    ): PortfolioValuationSummary {
        if (holdings.isEmpty()) {
            return PortfolioValuationSummary(
                totalCostWithFeeRial = 0L,
                totalMarketValueRial = 0L,
                totalNetLiquidationRial = 0L,
                totalGrossPnlRial = 0L,
                totalNetPnlRial = 0L,
                totalNetPnlPct = 0.0,
                totalTodayPnlRial = 0L,
                totalTodayPnlPct = 0.0,
                winnersCount = 0,
                losersCount = 0,
                items = emptyList()
            )
        }

        val byCode = stocks.associateBy { it.insCode }
        val byNormSymbol = stocks.associateBy { normalizePersianText(it.symbol).lowercase() }

        val rawItems = holdings.map { holding ->
            val live = byCode[holding.insCode]
                ?: byNormSymbol[normalizePersianText(holding.symbol).lowercase()]
            val feeClass = if (live != null) {
                TseCommissionCalculator.classifyStock(live)
            } else {
                TseCommissionCalculator.classify(MarketBoard.BOURSE, holding.symbol, holding.symbol)
            }
            val currentPrice = live?.lastPrice?.takeIf { it > 0L } ?: holding.avgPrice
            val costGross = holding.shares * holding.avgPrice
            val costWithFee = (costGross.toDouble() * (1.0 + feeClass.buyFeeRate)).roundToLong()
            val marketValGross = holding.shares * currentPrice
            val netLiq = if (live != null) {
                (marketValGross.toDouble() * (1.0 - feeClass.sellFeeRate)).roundToLong()
            } else {
                marketValGross
            }
            val grossPnl = marketValGross - costGross
            val netPnl = if (live != null) {
                TseCommissionCalculator.netPnlRial(
                    shares = holding.shares,
                    entryPrice = holding.avgPrice,
                    sellOrCurrentPrice = currentPrice,
                    feeClass = feeClass
                )
            } else {
                0L
            }
            val netPnlPct = if (live != null && costWithFee > 0L) {
                (netPnl.toDouble() / costWithFee.toDouble()) * 100.0
            } else 0.0
            val todayChgPct = live?.lastChangePct ?: 0.0
            val todayPnl = if (live != null && live.yesterdayPrice > 0L) {
                holding.shares * (currentPrice - live.yesterdayPrice)
            } else 0L
            val breakEven = TseCommissionCalculator.breakEvenSellPrice(holding.avgPrice, feeClass)

            HoldingValuationItem(
                holding = holding,
                liveStock = live,
                feeClass = feeClass,
                currentPrice = currentPrice,
                breakEvenPrice = breakEven,
                costBasisWithFeeRial = costWithFee,
                marketValueGrossRial = marketValGross,
                netLiquidationValueRial = netLiq,
                grossPnlRial = grossPnl,
                netPnlRial = netPnl,
                netPnlPct = netPnlPct,
                todayChangePct = todayChgPct,
                todayPnlRial = todayPnl,
                portfolioWeightPct = 0.0
            )
        }

        val totalCostWithFee = rawItems.sumOf { it.costBasisWithFeeRial }
        val totalMarketValue = rawItems.sumOf { it.marketValueGrossRial }
        val totalNetLiq = rawItems.sumOf { it.netLiquidationValueRial }
        val totalGrossPnl = rawItems.sumOf { it.grossPnlRial }
        val totalNetPnl = rawItems.sumOf { it.netPnlRial }
        val totalTodayPnl = rawItems.sumOf { it.todayPnlRial }
        val prevDayTotalValue = (totalMarketValue - totalTodayPnl).coerceAtLeast(1L)
        val totalNetPnlPct = if (totalCostWithFee > 0L) {
            (totalNetPnl.toDouble() / totalCostWithFee.toDouble()) * 100.0
        } else 0.0
        val totalTodayPnlPct = if (totalTodayPnl != 0L && prevDayTotalValue > 0L) {
            (totalTodayPnl.toDouble() / prevDayTotalValue.toDouble()) * 100.0
        } else 0.0

        val weightedItems = rawItems
            .map { item ->
                val weight = if (totalMarketValue > 0L) {
                    (item.marketValueGrossRial.toDouble() / totalMarketValue.toDouble()) * 100.0
                } else 0.0
                item.copy(portfolioWeightPct = weight)
            }
            .sortedByDescending { it.marketValueGrossRial }

        return PortfolioValuationSummary(
            totalCostWithFeeRial = totalCostWithFee,
            totalMarketValueRial = totalMarketValue,
            totalNetLiquidationRial = totalNetLiq,
            totalGrossPnlRial = totalGrossPnl,
            totalNetPnlRial = totalNetPnl,
            totalNetPnlPct = totalNetPnlPct,
            totalTodayPnlRial = totalTodayPnl,
            totalTodayPnlPct = totalTodayPnlPct,
            winnersCount = weightedItems.count { it.netPnlRial > 0L },
            losersCount = weightedItems.count { it.netPnlRial < 0L },
            items = weightedItems
        )
    }

    fun evaluatePortfolioAlerts(
        valuation: PortfolioValuationSummary
    ): List<PortfolioSmartAlertItem> {
        val alerts = mutableListOf<PortfolioSmartAlertItem>()
        for (item in valuation.items) {
            val stock = item.liveStock ?: continue
            val symbol = item.holding.symbol

            // 1. Pre-dump or heavy outflow warning
            if (stock.dumpScore >= 52 ||
                (stock.clientFlow.buyerPowerRatio <= 0.72 && stock.clientFlow.netIndividualMoneyRial < -300_000_000L)
            ) {
                alerts.add(
                    PortfolioSmartAlertItem(
                        insCode = stock.insCode,
                        symbol = symbol,
                        kind = PortfolioAlertKind.PRE_DUMP_RISK,
                        messageFa = "ریسک خروج پول در $symbol (امتیاز پیش‌ریزش ${stock.dumpScore}٪ • قدرت خریدار ${String.format("%.2f", stock.clientFlow.buyerPowerRatio)})",
                        severityScore = 90 + (stock.dumpScore / 10)
                    )
                )
            }

            // 2. Near break-even (within ±1.2% of commission-adjusted break-even price)
            if (item.breakEvenPrice > 0L && item.currentPrice > 0L) {
                val diffPct = ((item.currentPrice - item.breakEvenPrice).toDouble() / item.breakEvenPrice.toDouble()) * 100.0
                if (kotlin.math.abs(diffPct) <= 1.2) {
                    alerts.add(
                        PortfolioSmartAlertItem(
                            insCode = stock.insCode,
                            symbol = symbol,
                            kind = PortfolioAlertKind.NEAR_BREAKEVEN,
                            messageFa = "$symbol در آستانه قیمت سر‌به‌سر (${item.breakEvenPrice} ریال • فاصله ${String.format("%+.1f", diffPct)}٪)",
                            severityScore = 72
                        )
                    )
                }
            }

            // 3. Upcoming assembly / halt / high-impact news
            if (stock.hasUpcomingAssemblyOrHalt) {
                alerts.add(
                    PortfolioSmartAlertItem(
                        insCode = stock.insCode,
                        symbol = symbol,
                        kind = PortfolioAlertKind.CORPORATE_EVENT,
                        messageFa = stock.latestNewsTitle?.let { "$symbol: ${it.take(55)}" }
                            ?: "رویداد مجمع، توقف یا افشای بااهمیت در $symbol",
                        severityScore = 82
                    )
                )
            }

            // 4. Strong profit or momentum surge
            if (item.netPnlPct >= 12.0 || (stock.pumpScore >= 62 && item.netPnlPct > 0.0)) {
                alerts.add(
                    PortfolioSmartAlertItem(
                        insCode = stock.insCode,
                        symbol = symbol,
                        kind = PortfolioAlertKind.PROFIT_SURGE,
                        messageFa = "رشد و تقاضای قوی در $symbol (${String.format("%+.1f", item.netPnlPct)}٪ خالص)",
                        severityScore = 65
                    )
                )
            }
        }
        return alerts.sortedByDescending { it.severityScore }
    }
}

