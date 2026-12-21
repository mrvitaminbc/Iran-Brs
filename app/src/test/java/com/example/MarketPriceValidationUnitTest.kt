package com.example

import com.example.data.remote.RawMarketItem
import com.example.data.remote.TsetmcJsonParser
import com.example.domain.BuyQueueAnalyzerEngine
import com.example.domain.DashboardBoardScope
import com.example.domain.EducationCategory
import com.example.domain.EducationCurriculum
import com.example.domain.MarketOverviewDashboardEngine
import com.example.domain.SignalAndRadarEngine
import com.example.model.ClientTypeFlow
import com.example.model.MarketBoard
import com.example.model.MarketOverview
import com.example.model.PriceChangeSanity
import com.example.model.StockSnapshot
import com.example.ui.viewmodel.MarketSortHelper
import com.example.ui.viewmodel.MarketSortOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketPriceValidationUnitTest {

    private fun buildTestStock(
        id: String,
        symbol: String,
        board: MarketBoard = MarketBoard.BOURSE,
        sector: String = "فلزات اساسی",
        last: Long,
        closing: Long = last,
        yesterday: Long,
        minAllowed: Long = 0L,
        maxAllowed: Long = 0L,
        volume: Long = 10_000_000L,
        valueRial: Long = 50_000_000_000L,
        trades: Int = 250
    ): StockSnapshot {
        val raw = RawMarketItem(
            insCode = id,
            isin = "IRO1TEST$id",
            symbol = symbol,
            name = "شرکت $symbol",
            sectorName = sector,
            board = board,
            openPrice = if (yesterday > 0L) yesterday else last,
            lastPrice = last,
            closingPrice = closing,
            yesterdayPrice = yesterday,
            minPrice = minOf(last, closing),
            maxPrice = maxOf(last, closing),
            tradeCount = trades,
            volume = volume,
            valueRial = valueRial,
            baseVolume = 1_000_000L,
            eps = 600.0,
            pe = 7.5,
            minAllowedPrice = minAllowed,
            maxAllowedPrice = maxAllowed,
            orderBook = emptyList()
        )
        return SignalAndRadarEngine.buildSnapshot(
            raw = raw,
            flow = ClientTypeFlow(buyIndividualValue = valueRial / 2, sellIndividualValue = valueRial / 3),
            sparkline = listOf(last.toDouble(), closing.toDouble())
        )
    }

    @Test
    fun `PriceChangeSanity flags nominal corrupted yesterday price and prevents huge percentage spikes`() {
        val corrupted1 = PriceChangeSanity.validate(
            lastPrice = 10_000L,
            closingPrice = 10_000L,
            yesterdayPrice = 1L,
            board = MarketBoard.BOURSE
        )
        assertFalse(corrupted1.isReliable)
        assertEquals(0.0, corrupted1.lastChangePct, 0.0001)
        assertTrue(corrupted1.rawLastChangePct > 100_000.0)
        assertNotNull(corrupted1.statusNote)

        val corrupted10 = PriceChangeSanity.validate(
            lastPrice = 5_000L,
            closingPrice = 4_950L,
            yesterdayPrice = 10L,
            board = MarketBoard.FARABOURSE
        )
        assertFalse(corrupted10.isReliable)
        assertEquals(0.0, corrupted10.lastChangePct, 0.0001)
    }

    @Test
    fun `PriceChangeSanity repairs corrupted yesterday price from valid static price band`() {
        val repaired = PriceChangeSanity.repairYesterdayPriceIfCorrupted(
            rawYesterday = 1L,
            lastPrice = 10_200L,
            closingPrice = 10_100L,
            minAllowedPrice = 9_500L,
            maxAllowedPrice = 10_500L,
            board = MarketBoard.BOURSE
        )
        assertEquals(10_000L, repaired)

        val untouched = PriceChangeSanity.repairYesterdayPriceIfCorrupted(
            rawYesterday = 9_950L,
            lastPrice = 10_200L,
            closingPrice = 10_100L,
            minAllowedPrice = 9_500L,
            maxAllowedPrice = 10_500L,
            board = MarketBoard.BOURSE
        )
        assertEquals(9_950L, untouched)
    }

    @Test
    fun `PriceChangeSanity keeps legitimate reopening moves reliable while respecting board caps`() {
        val reopening = PriceChangeSanity.validate(
            lastPrice = 12_500L,
            closingPrice = 12_400L,
            yesterdayPrice = 10_000L,
            board = MarketBoard.BOURSE
        )
        assertTrue(reopening.isReliable)
        assertTrue(reopening.isReopeningMove)
        assertEquals(25.0, reopening.lastChangePct, 0.01)

        val extremeEquity = PriceChangeSanity.validate(
            lastPrice = 25_000L,
            closingPrice = 25_000L,
            yesterdayPrice = 10_000L,
            board = MarketBoard.BOURSE
        )
        assertFalse(extremeEquity.isReliable)
        assertEquals(0.0, extremeEquity.lastChangePct, 0.0001)

        val highOptionMove = PriceChangeSanity.validate(
            lastPrice = 3_000L,
            closingPrice = 3_000L,
            yesterdayPrice = 1_000L,
            board = MarketBoard.OPTIONS
        )
        assertTrue(highOptionMove.isReliable)
        assertFalse(highOptionMove.isReopeningMove)
        assertEquals(200.0, highOptionMove.lastChangePct, 0.01)
    }

    @Test
    fun `MarketWatchInit parser handles both standard and swapped yVal-flow columns and repairs py=1`() {
        val standardPayload = buildString {
            append("1405/09/15@122959@")
            // Standard: cols[17]=yVal (300=Bourse, 311=Option), cols[22]=flow (1)
            append("100001,IRO1FOLD0001,فولاد,فولاد مبارکه,122950,10000,10100,10200,1000,5000000,50500000000,9900,10300,1,850.0,1000000,0,300,27,10500,9500,80000000000,1;")
            append("100002,IRO9FOLD0001,ضفول3015,اختيار خريد فولاد,122940,810,830,845,420,1200000,1014000000,790,860,800,0,10000,0,311,68,900,700,1000000,1;")
            append("@")
        }
        val standardParsed = TsetmcJsonParser.parseMarketWatchInitText(standardPayload)
        val stdFoolad = standardParsed.first { it.insCode == "100001" }
        assertEquals(MarketBoard.BOURSE, stdFoolad.board)
        assertEquals(10_000L, stdFoolad.yesterdayPrice)
        assertEquals(MarketBoard.OPTIONS, standardParsed.first { it.insCode == "100002" }.board)

        val swappedPayload = buildString {
            append("1405/09/15@122959@")
            // Swapped mirror: cols[17]=flow (1), cols[22]=yVal (300=Bourse, 311=Option)
            append("200001,IRO1FOLD0001,فولاد,فولاد مبارکه,122950,10000,10100,10200,1000,5000000,50500000000,9900,10300,1,850.0,1000000,0,1,27,10500,9500,80000000000,300;")
            append("200002,IRO9FOLD0001,ضفول3015,اختيار خريد فولاد,122940,810,830,845,420,1200000,1014000000,790,860,800,0,10000,0,1,68,900,700,1000000,311;")
            append("@")
        }
        val swappedParsed = TsetmcJsonParser.parseMarketWatchInitText(swappedPayload)
        val swpFoolad = swappedParsed.first { it.insCode == "200001" }
        assertEquals(MarketBoard.BOURSE, swpFoolad.board)
        assertEquals(10_000L, swpFoolad.yesterdayPrice)
        assertEquals(MarketBoard.OPTIONS, swappedParsed.first { it.insCode == "200002" }.board)
    }

    @Test
    fun `dashboard, sorting, sector rotation, sentiment and buy-queue scanner exclude anomalous stocks`() {
        val goodGainer = buildTestStock("1", "فولاد", MarketBoard.BOURSE, last = 10_400L, yesterday = 10_000L)
        val goodLoser = buildTestStock("2", "خودرو", MarketBoard.BOURSE, last = 9_600L, yesterday = 10_000L)
        val corrupted = buildTestStock("3", "خراب", MarketBoard.BOURSE, last = 10_000L, yesterday = 1L)
        val rights = buildTestStock("4", "فولادح", MarketBoard.OTHER, last = 5_000L, yesterday = 3_000L)
        val option = buildTestStock("5", "ضفول101", MarketBoard.OPTIONS, last = 2_000L, yesterday = 1_000L)

        val stocks = listOf(corrupted, rights, option, goodLoser, goodGainer)

        val sortedGainers = MarketSortHelper.sortStocks(stocks, MarketSortOption.GAINERS_DESC)
        assertEquals("فولاد", sortedGainers.first().symbol)
        assertEquals("خراب", sortedGainers.last().symbol)

        val sortedLosers = MarketSortHelper.sortStocks(stocks, MarketSortOption.LOSERS_ASC)
        assertEquals("خودرو", sortedLosers.first().symbol)
        assertEquals("خراب", sortedLosers.last().symbol)

        val overview = MarketOverview(
            totalIndex = 2_500_000.0,
            totalIndexChange = 10_000.0,
            totalIndexChangePct = 0.4,
            equalWeightedIndex = 800_000.0,
            equalWeightedChange = 2_000.0,
            equalWeightedChangePct = 0.25,
            totalTrades = 100_000L,
            totalVolume = 5_000_000_000L,
            totalValueRial = 30_000_000_000_000L,
            marketStateTitle = "بازار باز",
            lastUpdateTime = "12:00:00",
            lastDateLabel = "1405/09/25",
            advancersCount = 200,
            declinersCount = 180,
            netMarketIndividualFlowRial = 1_000_000_000_000L
        )

        val dashboard = MarketOverviewDashboardEngine.buildDashboardSummary(
            overview = overview,
            stocks = stocks,
            boardScope = DashboardBoardScope.ALL,
            leaderboardLimit = 5
        )
        assertTrue(dashboard.topGainers.none { it.symbol in setOf("خراب", "فولادح", "ضفول101") })
        assertTrue(dashboard.topLosers.none { it.symbol in setOf("خراب", "فولادح", "ضفول101") })
        assertEquals("فولاد", dashboard.topGainers.firstOrNull()?.symbol)
        assertEquals("خودرو", dashboard.topLosers.firstOrNull()?.symbol)

        val (_, sectorStats) = SignalAndRadarEngine.applySectorRotationEnrichment(listOf(goodGainer, goodLoser, corrupted))
        val metalsStat = sectorStats.first { it.sectorName == "فلزات اساسی" }
        assertEquals(0.0, metalsStat.avgChangePct, 0.01)

        val sentiment = SignalAndRadarEngine.evaluateMarketSentiment(overview, listOf(goodGainer, goodLoser, corrupted))
        assertTrue(sentiment.totalSymbolsCount == 3)

        val queueCandidates = BuyQueueAnalyzerEngine.selectBuyQueueScanCandidates(stocks)
        assertTrue(queueCandidates.none { it.symbol in setOf("خراب", "فولادح", "ضفول101") })
        assertTrue(queueCandidates.any { it.symbol == "فولاد" })
    }

    @Test
    fun `EducationCurriculum filters by query, category, and bookmarks`() {
        assertTrue(EducationCurriculum.topics.size >= 20)

        val rsiResults = EducationCurriculum.filterTopics(
            query = "RSI",
            category = EducationCategory.TECHNICAL
        )
        assertTrue(rsiResults.isNotEmpty())
        assertTrue(rsiResults.all { it.category == EducationCategory.TECHNICAL })

        val bookmarkedId = EducationCurriculum.topics.first().id
        val bmResults = EducationCurriculum.filterTopics(
            query = "",
            category = EducationCategory.ALL,
            onlyBookmarked = true,
            bookmarkedIds = setOf(bookmarkedId)
        )
        assertEquals(1, bmResults.size)
        assertEquals(bookmarkedId, bmResults.first().id)

        val emptySearch = EducationCurriculum.filterTopics(
            query = "nonexistent_term_xyz_999",
            category = EducationCategory.ALL
        )
        assertTrue(emptySearch.isEmpty())
    }
}
