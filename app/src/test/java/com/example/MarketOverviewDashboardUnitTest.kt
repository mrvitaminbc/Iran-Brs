package com.example

import com.example.data.remote.OfflineSandboxMarketProvider
import com.example.data.remote.RawMarketItem
import com.example.domain.DashboardBoardScope
import com.example.domain.MarketOverviewDashboardEngine
import com.example.domain.SignalAndRadarEngine
import com.example.model.ClientTypeFlow
import com.example.model.MarketBoard
import com.example.model.MarketOverview
import com.example.model.StockSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketOverviewDashboardUnitTest {

    private fun makeStock(
        id: String,
        symbol: String,
        board: MarketBoard,
        last: Long,
        yesterday: Long,
        volume: Long,
        valueRial: Long,
        trades: Int = 400,
        isBuyQueue: Boolean = false
    ): StockSnapshot {
        val maxAllowed = if (board == MarketBoard.OPTIONS) yesterday * 2 else (yesterday * 1.05).toLong()
        val effectiveLast = if (isBuyQueue) maxAllowed else last
        val orderBook = if (isBuyQueue) {
            listOf(
                com.example.model.OrderBookLevel(
                    level = 1,
                    bidCount = 45,
                    bidVolume = 3_000_000L,
                    bidPrice = maxAllowed,
                    askPrice = 0L,
                    askVolume = 0L,
                    askCount = 0
                )
            )
        } else {
            listOf(
                com.example.model.OrderBookLevel(
                    level = 1,
                    bidCount = 12,
                    bidVolume = 200_000L,
                    bidPrice = effectiveLast - 10L,
                    askPrice = effectiveLast + 10L,
                    askVolume = 180_000L,
                    askCount = 10
                )
            )
        }
        val raw = RawMarketItem(
            insCode = id,
            isin = "IRO1TEST$id",
            symbol = symbol,
            name = "شرکت $symbol",
            sectorName = "فلزات اساسی",
            board = board,
            openPrice = yesterday,
            lastPrice = effectiveLast,
            closingPrice = effectiveLast,
            yesterdayPrice = yesterday,
            minPrice = minOf(effectiveLast, yesterday),
            maxPrice = maxOf(effectiveLast, yesterday),
            tradeCount = trades,
            volume = volume,
            valueRial = valueRial,
            baseVolume = 1_000_000L,
            eps = 900.0,
            pe = 8.5,
            minAllowedPrice = (yesterday * 0.95).toLong(),
            maxAllowedPrice = maxAllowed,
            orderBook = orderBook
        )
        return SignalAndRadarEngine.buildSnapshot(
            raw = raw,
            flow = ClientTypeFlow(buyIndividualValue = valueRial / 2, sellIndividualValue = valueRial / 3),
            sparkline = listOf(yesterday.toDouble(), effectiveLast.toDouble())
        )
    }

    @Test
    fun `buildDashboardSummary computes index volume gainers losers and filters options in ALL scope`() {
        val overview = MarketOverview(
            totalIndex = 2_845_120.0,
            totalIndexChange = 34_210.0,
            totalIndexChangePct = 1.22,
            equalWeightedIndex = 842_300.0,
            equalWeightedChange = 8_140.0,
            equalWeightedChangePct = 0.98,
            totalTrades = 612_450L,
            totalVolume = 18_450_000_000L,
            totalValueRial = 142_000_000_000_000L,
            marketStateTitle = "بازار باز • پویا",
            lastUpdateTime = "11:45:00",
            lastDateLabel = "1405/09/25",
            advancersCount = 410,
            declinersCount = 195,
            netMarketIndividualFlowRial = 4_500_000_000_000L
        )
        val stocks = listOf(
            makeStock("1", "فولاد", MarketBoard.BOURSE, 10_400L, 10_000L, 50_000_000L, 520_000_000_000L, isBuyQueue = true),
            makeStock("2", "فملی", MarketBoard.BOURSE, 10_300L, 10_000L, 35_000_000L, 360_000_000_000L),
            makeStock("3", "ارفع", MarketBoard.FARABOURSE, 9_600L, 10_000L, 12_000_000L, 115_200_000_000L),
            makeStock("4", "خودرو", MarketBoard.BOURSE, 9_520L, 10_000L, 80_000_000L, 761_600_000_000L),
            makeStock("5", "اهرم", MarketBoard.ETF, 10_200L, 10_000L, 90_000_000L, 918_000_000_000L),
            // Leveraged option contract (+25%) must be excluded from ALL equity gainers leaderboard
            makeStock("6", "ضهرم3015", MarketBoard.OPTIONS, 1_250L, 1_000L, 1_000_000L, 1_250_000_000L)
        )

        val summary = MarketOverviewDashboardEngine.buildDashboardSummary(
            overview = overview,
            stocks = stocks,
            boardScope = DashboardBoardScope.ALL,
            leaderboardLimit = 5
        )

        assertEquals(18_450_000_000L, summary.scopedVolume)
        assertEquals(142_000_000_000_000L, summary.scopedValueRial)
        assertEquals(612_450L, summary.scopedTrades)
        assertTrue(summary.avgTradeValueRial > 0L)
        assertEquals(1, summary.buyQueueCount)

        // Top gainers sorted descending and excludes ضهرم3015
        assertEquals(listOf("فولاد", "فملی", "اهرم"), summary.topGainers.map { it.symbol })
        assertFalse(summary.topGainers.any { it.symbol == "ضهرم3015" })

        // Top losers sorted ascending (most negative first)
        assertEquals(listOf("خودرو", "ارفع"), summary.topLosers.map { it.symbol })

        // Top value leaders sorted descending by valueRial
        assertEquals("اهرم", summary.topValueLeaders.first().symbol)

        // Scoped board breakdown aggregates Farabourse volume & trades accurately
        val faraSummary = MarketOverviewDashboardEngine.buildDashboardSummary(
            overview = overview,
            stocks = stocks,
            boardScope = DashboardBoardScope.FARABOURSE
        )
        assertEquals(12_000_000L, faraSummary.scopedVolume)
        assertEquals(115_200_000_000L, faraSummary.scopedValueRial)
        assertEquals(400L, faraSummary.scopedTrades)
        assertEquals(listOf("ارفع"), faraSummary.topLosers.map { it.symbol })
    }

    @Test
    fun `sandbox market populates non-empty dashboard gainers losers and index trend`() {
        val overview = OfflineSandboxMarketProvider.buildMarketOverview()
        val (rawItems, flows) = OfflineSandboxMarketProvider.buildRawMarket()
        val snapshots = rawItems.map { raw ->
            SignalAndRadarEngine.buildSnapshot(
                raw = raw,
                flow = flows[raw.insCode] ?: ClientTypeFlow(),
                sparkline = listOf(raw.yesterdayPrice.toDouble(), raw.lastPrice.toDouble())
            )
        }

        val summary = MarketOverviewDashboardEngine.buildDashboardSummary(overview, snapshots)
        assertTrue(summary.topGainers.isNotEmpty())
        assertTrue(summary.topLosers.isNotEmpty())
        assertTrue(summary.topGainers.first().lastChangePct >= summary.topGainers.last().lastChangePct)
        assertTrue(summary.topLosers.first().lastChangePct <= summary.topLosers.last().lastChangePct)

        val trend = MarketOverviewDashboardEngine.buildIndexTrendSeries(overview, emptyList(), emptyList())
        assertTrue(trend.size >= 2)
        assertEquals(overview.totalIndex, trend.last(), 0.01)
    }
}
