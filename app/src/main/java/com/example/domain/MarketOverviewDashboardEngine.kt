package com.example.domain

import com.example.model.MarketBoard
import com.example.model.MarketOverview
import com.example.model.StockSnapshot
import kotlin.math.abs

enum class DashboardBoardScope(val titleFa: String) {
    ALL("کل بازار"),
    BOURSE("بورس"),
    FARABOURSE("فرابورس"),
    PAYEH("بازار پایه"),
    ETF("صندوق‌ها")
}

data class BoardVolumeStat(
    val scope: DashboardBoardScope,
    val symbolCount: Int,
    val advancersCount: Int,
    val declinersCount: Int,
    val totalVolume: Long,
    val totalValueRial: Long,
    val totalTrades: Long,
    val netIndividualFlowRial: Long
)

data class MarketOverviewDashboardSummary(
    val overview: MarketOverview,
    val boardScope: DashboardBoardScope,
    val scopedSymbolCount: Int,
    val scopedAdvancers: Int,
    val scopedDecliners: Int,
    val scopedUnchanged: Int,
    val buyQueueCount: Int,
    val sellQueueCount: Int,
    val scopedVolume: Long,
    val scopedValueRial: Long,
    val scopedTrades: Long,
    val scopedNetFlowRial: Long,
    val avgTradeValueRial: Long,
    val topGainers: List<StockSnapshot>,
    val topLosers: List<StockSnapshot>,
    val topValueLeaders: List<StockSnapshot>,
    val boardStats: List<BoardVolumeStat>
)

object MarketOverviewDashboardEngine {

    fun buildDashboardSummary(
        overview: MarketOverview,
        stocks: List<StockSnapshot>,
        boardScope: DashboardBoardScope = DashboardBoardScope.ALL,
        leaderboardLimit: Int = 8
    ): MarketOverviewDashboardSummary {
        val scopedStocks = filterByScope(stocks, boardScope)
        val leaderboardUniverse = if (boardScope == DashboardBoardScope.ALL) {
            val coreEquity = scopedStocks.filter {
                it.board != MarketBoard.OPTIONS && it.board != MarketBoard.OTHER
            }
            coreEquity.ifEmpty { scopedStocks }
        } else {
            scopedStocks
        }

        val tradedCandidates = leaderboardUniverse.filter {
            !it.isPriceChangeAnomalous &&
                it.lastPrice > 0L &&
                it.yesterdayPrice > 0L &&
                (it.volume > 0L || it.tradeCount > 0)
        }.ifEmpty {
            leaderboardUniverse.filter {
                !it.isPriceChangeAnomalous && it.lastPrice > 0L && it.yesterdayPrice > 0L
            }
        }

        val topGainers = tradedCandidates
            .filter { it.lastChangePct > 0.0 && it.lastChangePct <= 100.0 }
            .sortedWith(
                compareByDescending<StockSnapshot> { it.lastChangePct }
                    .thenByDescending { it.valueRial }
                    .thenByDescending { it.volume }
            )
            .take(leaderboardLimit)

        val topLosers = tradedCandidates
            .filter { it.lastChangePct < 0.0 && it.lastChangePct >= -100.0 }
            .sortedWith(
                compareBy<StockSnapshot> { it.lastChangePct }
                    .thenByDescending { it.valueRial }
                    .thenByDescending { it.volume }
            )
            .take(leaderboardLimit)

        val topValueLeaders = leaderboardUniverse
            .filter { it.valueRial > 0L || it.volume > 0L }
            .ifEmpty { tradedCandidates }
            .sortedWith(
                compareByDescending<StockSnapshot> { it.valueRial }
                    .thenByDescending { it.volume }
            )
            .take(leaderboardLimit)

        var adv = 0
        var dec = 0
        var unch = 0
        var buyQ = 0
        var sellQ = 0
        var sumVol = 0L
        var sumVal = 0L
        var sumTrades = 0L
        var sumFlow = 0L

        scopedStocks.forEach { stock ->
            val pct = if (stock.lastChangePct != 0.0) stock.lastChangePct else stock.closingChangePct
            when {
                pct > 0.05 -> adv += 1
                pct < -0.05 -> dec += 1
                else -> unch += 1
            }
            if (stock.isBuyQueue) buyQ += 1
            if (stock.isSellQueue) sellQ += 1
            sumVol += stock.volume.coerceAtLeast(0L)
            sumVal += stock.valueRial.coerceAtLeast(0L)
            sumTrades += stock.tradeCount.coerceAtLeast(0).toLong()
            sumFlow += stock.clientFlow.netIndividualMoneyRial
        }

        val effectiveVolume = if (boardScope == DashboardBoardScope.ALL && overview.totalVolume > 0L) {
            overview.totalVolume
        } else {
            sumVol
        }
        val effectiveValue = if (boardScope == DashboardBoardScope.ALL && overview.totalValueRial > 0L) {
            overview.totalValueRial
        } else {
            sumVal
        }
        val effectiveTrades = if (boardScope == DashboardBoardScope.ALL && overview.totalTrades > 0L) {
            overview.totalTrades
        } else {
            sumTrades
        }
        val avgTradeVal = if (effectiveTrades > 0L) effectiveValue / effectiveTrades else 0L

        val effectiveAdv = if (boardScope == DashboardBoardScope.ALL && overview.advancersCount > 0) {
            overview.advancersCount
        } else {
            adv
        }
        val effectiveDec = if (boardScope == DashboardBoardScope.ALL && overview.declinersCount > 0) {
            overview.declinersCount
        } else {
            dec
        }

        val boardStats = listOf(
            DashboardBoardScope.BOURSE,
            DashboardBoardScope.FARABOURSE,
            DashboardBoardScope.ETF,
            DashboardBoardScope.PAYEH
        ).mapNotNull { scope ->
            val items = filterByScope(stocks, scope)
            if (items.isEmpty()) return@mapNotNull null
            BoardVolumeStat(
                scope = scope,
                symbolCount = items.size,
                advancersCount = items.count { it.lastChangePct > 0.05 },
                declinersCount = items.count { it.lastChangePct < -0.05 },
                totalVolume = items.sumOf { it.volume.coerceAtLeast(0L) },
                totalValueRial = items.sumOf { it.valueRial.coerceAtLeast(0L) },
                totalTrades = items.sumOf { it.tradeCount.coerceAtLeast(0).toLong() },
                netIndividualFlowRial = items.sumOf { it.clientFlow.netIndividualMoneyRial }
            )
        }

        return MarketOverviewDashboardSummary(
            overview = overview,
            boardScope = boardScope,
            scopedSymbolCount = scopedStocks.size,
            scopedAdvancers = effectiveAdv,
            scopedDecliners = effectiveDec,
            scopedUnchanged = unch,
            buyQueueCount = buyQ,
            sellQueueCount = sellQ,
            scopedVolume = effectiveVolume,
            scopedValueRial = effectiveValue,
            scopedTrades = effectiveTrades,
            scopedNetFlowRial = if (boardScope == DashboardBoardScope.ALL && overview.netMarketIndividualFlowRial != 0L) {
                overview.netMarketIndividualFlowRial
            } else {
                sumFlow
            },
            avgTradeValueRial = avgTradeVal,
            topGainers = topGainers,
            topLosers = topLosers,
            topValueLeaders = topValueLeaders,
            boardStats = boardStats
        )
    }

    fun filterByScope(stocks: List<StockSnapshot>, scope: DashboardBoardScope): List<StockSnapshot> = when (scope) {
        DashboardBoardScope.ALL -> stocks
        DashboardBoardScope.BOURSE -> stocks.filter { it.board == MarketBoard.BOURSE }
        DashboardBoardScope.FARABOURSE -> stocks.filter { it.board == MarketBoard.FARABOURSE }
        DashboardBoardScope.PAYEH -> stocks.filter { it.board == MarketBoard.PAYEH }
        DashboardBoardScope.ETF -> stocks.filter { it.board == MarketBoard.ETF }
    }

    fun buildIndexTrendSeries(
        overview: MarketOverview,
        observedPoints: List<Double>,
        benchmarkCloses: List<Double>
    ): List<Double> {
        if (observedPoints.size >= 4) {
            return observedPoints.takeLast(28)
        }
        val currentIdx = overview.totalIndex
        if (currentIdx <= 0.0) return emptyList()
        if (benchmarkCloses.size >= 6) {
            return benchmarkCloses.takeLast(24)
        }
        val prevClose = (currentIdx - overview.totalIndexChange).takeIf { it > 0.0 } ?: currentIdx
        // Smooth 2-stage progression from previous close to current live index (plus any observed ticks)
        val merged = mutableListOf(prevClose, prevClose + (currentIdx - prevClose) * 0.45)
        if (observedPoints.isNotEmpty()) {
            merged.addAll(observedPoints)
        } else {
            merged.add(currentIdx)
        }
        return merged
    }
}
