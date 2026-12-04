package com.example.domain

import com.example.model.CustomScreenerStrategy
import com.example.model.EtfNavInfo
import com.example.model.JournalPerformanceSummary
import com.example.model.JournalTradeStatus
import com.example.model.OptionContractItem
import com.example.model.OptionKind
import com.example.model.OptionsMarketSummary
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
            name = "ارزنده و کم‌ریسک (P/E پایین + سیگنال قوی)",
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
}

object PositionSizingCalculator {

    fun calculatePlan(
        portfolioCapitalRial: Long,
        riskPct: Double,
        entryPrice: Long,
        stopLossPrice: Long,
        target1Price: Long,
        target2Price: Long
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

        val profitT1 = max(0L, target1Price - safeEntry) * recommendedShares
        val profitT2 = max(0L, target2Price - safeEntry) * recommendedShares

        return PositionSizingPlan(
            portfolioCapitalRial = safeCapital,
            riskPct = safeRiskPct,
            maxRiskRial = maxRiskRial,
            riskPerShareRial = rawRiskPerShare,
            recommendedShares = recommendedShares,
            positionValueRial = positionValue,
            positionWeightPct = weightPct,
            expectedProfitT1Rial = profitT1,
            expectedProfitT2Rial = profitT2
        )
    }

    fun summarizeJournal(
        trades: List<TradeJournalRecord>,
        livePrices: Map<String, Long>,
        initialCapitalRial: Long
    ): JournalPerformanceSummary {
        val openTrades = trades.filter { it.status == JournalTradeStatus.OPEN }
        val closedTrades = trades.filter { it.status == JournalTradeStatus.CLOSED && it.exitPrice != null }

        val wins = closedTrades.count { (it.exitPrice ?: 0L) > it.entryPrice }
        val winRate = if (closedTrades.isNotEmpty()) (wins.toDouble() / closedTrades.size) * 100.0 else 0.0

        var realizedPnl = 0L
        val equityPoints = mutableListOf(initialCapitalRial.toDouble())
        var runningEquity = initialCapitalRial.toDouble()
        closedTrades.sortedBy { it.closedAtMillis ?: it.openedAtMillis }.forEach { trade ->
            val pnl = ((trade.exitPrice ?: trade.entryPrice) - trade.entryPrice) * trade.shares
            realizedPnl += pnl
            runningEquity += pnl.toDouble()
            equityPoints.add(runningEquity.coerceAtLeast(0.0))
        }

        val unrealizedPnl = openTrades.sumOf { trade ->
            val mark = livePrices[trade.insCode] ?: trade.entryPrice
            (mark - trade.entryPrice) * trade.shares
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
