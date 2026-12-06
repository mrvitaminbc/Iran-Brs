package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AlertRuleEntity
import com.example.data.local.LocalUserDataRepository
import com.example.data.local.MarketCacheDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.model.JournalTradeStatus
import com.example.model.PortfolioHolding
import com.example.model.ScreenerCondition
import com.example.model.ScreenerMetric
import com.example.model.ScreenerOperator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("سیگنال بورس", appName)
    }

    @Test
    fun `local user repository persists profile, portfolios, screeners, alerts, and journal without google`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MarketCacheDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = UserPreferencesRepository(context)
        val repo = LocalUserDataRepository(prefs, db.marketCacheDao())
        val guestId = "local_guest"

        assertTrue(repo.ensureUserProfileInitialized(guestId, null).isSuccess)
        prefs.setGuestModeEnabled(true)
        prefs.setOfflineGoogleBypassEnabled(true)
        assertTrue(prefs.guestModeEnabled.first())
        assertTrue(prefs.offlineGoogleBypassEnabled.first())

        assertTrue(repo.updateWatchlist(guestId, listOf("46348559193224090", "35425587644337450")).isSuccess)
        assertTrue(repo.updatePortfolioSettings(guestId, 2_500_000_000L, 1.5).isSuccess)
        assertTrue(repo.updateRefreshInterval(guestId, 15).isSuccess)
        assertTrue(repo.updateDarkTheme(guestId, false).isSuccess)
        val profile = repo.observeUserProfile(guestId).first()
        assertEquals(listOf("46348559193224090", "35425587644337450"), profile.watchlistCodes)
        assertEquals(2_500_000_000L, profile.portfolioCapitalRial)
        assertEquals(1.5, profile.riskPerTradePct, 0.01)
        assertEquals(15L, profile.refreshIntervalSeconds)
        assertEquals(false, profile.darkThemeEnabled)

        val portfolioId = repo.createPortfolio(guestId, "سبد بلندمدت", listOf("46348559193224090")).getOrThrow()
        assertTrue(
            repo.updatePortfolioHoldings(
                guestId,
                portfolioId,
                listOf(PortfolioHolding("46348559193224090", "فولاد", 5_000L, 4_200L))
            ).isSuccess
        )
        val portfolios = repo.observePortfolios(guestId).first()
        assertEquals(1, portfolios.size)
        assertEquals("سبد بلندمدت", portfolios.first().name)
        assertEquals(5_000L, portfolios.first().holdings.first().shares)

        val screenerId = repo.addCustomScreener(
            guestId,
            "فیلتر محلی",
            listOf(ScreenerCondition(ScreenerMetric.BUYER_POWER, ScreenerOperator.GTE, 1.6)),
            onlyCodeToCode = true
        ).getOrThrow()
        val screeners = repo.observeCustomScreeners(guestId).first()
        assertEquals(1, screeners.size)
        assertEquals(screenerId, screeners.first().id)

        assertTrue(repo.upsertAlertRule(guestId, AlertRuleEntity("46348559193224090", "فولاد")).isSuccess)
        assertEquals(1, repo.observeAlertRules(guestId).first().size)

        assertTrue(
            repo.addTradeJournal(
                guestId,
                "46348559193224090",
                "فولاد",
                1000L,
                4_000L,
                3_700L,
                4_600L,
                "ورود آزمایشی"
            ).isSuccess
        )
        val openTrades = repo.observeTradeJournal(guestId).first()
        assertEquals(1, openTrades.size)
        assertEquals(JournalTradeStatus.OPEN, openTrades.first().status)

        assertTrue(repo.closeTradeJournal(guestId, openTrades.first().id, 4_500L).isSuccess)
        val closedTrades = repo.observeTradeJournal(guestId).first()
        assertEquals(JournalTradeStatus.CLOSED, closedTrades.first().status)
        assertEquals(4_500L, closedTrades.first().exitPrice)

        db.close()
    }

    @Test
    fun `intraday flow dao, extended alert rule fields, and backup codec round-trip work`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MarketCacheDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.marketCacheDao()

        dao.upsertIntradayFlows(
            listOf(
                com.example.data.local.CachedIntradayFlowEntity(
                    insCode = "46348559193224090",
                    dateInt = 20261204,
                    timeInt = 910,
                    timeLabel = "09:10",
                    buyerPowerRatio = 1.85,
                    netIndividualMoneyRial = 12_000_000_000L,
                    buyerPerCapitaRial = 820_000_000.0,
                    sellerPerCapitaRial = 443_000_000.0,
                    lastPrice = 8_650L
                ),
                com.example.data.local.CachedIntradayFlowEntity(
                    insCode = "46348559193224090",
                    dateInt = 20261204,
                    timeInt = 905,
                    timeLabel = "09:05",
                    buyerPowerRatio = 1.45,
                    netIndividualMoneyRial = 6_000_000_000L,
                    buyerPerCapitaRial = 650_000_000.0,
                    sellerPerCapitaRial = 448_000_000.0,
                    lastPrice = 8_610L
                ),
                com.example.data.local.CachedIntradayFlowEntity(
                    insCode = "46348559193224090",
                    dateInt = 20261120,
                    timeInt = 900,
                    timeLabel = "09:00",
                    buyerPowerRatio = 1.1,
                    netIndividualMoneyRial = 1_000_000_000L,
                    buyerPerCapitaRial = 400_000_000.0,
                    sellerPerCapitaRial = 360_000_000.0,
                    lastPrice = 8_500L
                )
            )
        )
        dao.pruneOldIntradayFlows(20261201)
        val series = dao.getIntradayFlowsForSymbol("46348559193224090", 20261204)
        assertEquals(2, series.size)
        assertEquals(905, series[0].timeInt)
        assertEquals(910, series[1].timeInt)

        val extendedRule = AlertRuleEntity(
            insCode = "46348559193224090",
            symbol = "فولاد",
            minPumpScore = 70,
            minSignalScore = 75,
            targetPriceAbove = 9_500L,
            targetPriceBelow = 8_200L,
            minVolumeRatio = 2.4,
            notifyOnBlockTrade = true
        )
        dao.upsertAlertRule(extendedRule)
        val savedRule = dao.getEnabledAlertRules().first()
        assertEquals(9_500L, savedRule.targetPriceAbove)
        assertEquals(8_200L, savedRule.targetPriceBelow)
        assertEquals(2.4, savedRule.minVolumeRatio, 0.01)
        assertTrue(savedRule.notifyOnBlockTrade)

        val payload = com.example.domain.OfflineBackupPayload(
            portfolioCapitalRial = 3_000_000_000L,
            riskPerTradePct = 1.75,
            watchlistCodes = listOf("46348559193224090"),
            portfolios = listOf(
                com.example.model.UserPortfolio(
                    id = "p1",
                    name = "سبد اصلی",
                    watchlistCodes = listOf("46348559193224090"),
                    holdings = listOf(PortfolioHolding("46348559193224090", "فولاد", 2000L, 8_400L))
                )
            ),
            tradeJournal = listOf(
                com.example.model.TradeJournalRecord(
                    insCode = "46348559193224090",
                    symbol = "فولاد",
                    shares = 1000L,
                    entryPrice = 8_500L,
                    stopLossPrice = 8_000L,
                    targetPrice = 9_500L,
                    note = "بکاپ تست"
                )
            ),
            customScreeners = listOf(
                com.example.model.CustomScreenerStrategy(
                    id = 5L,
                    name = "فیلتر من",
                    conditions = listOf(ScreenerCondition(ScreenerMetric.BUYER_POWER, ScreenerOperator.GTE, 1.7))
                )
            ),
            alertRules = listOf(extendedRule)
        )
        val json = com.example.domain.PortfolioBackupCodec.exportFullBackupJson(payload)
        val restored = com.example.domain.PortfolioBackupCodec.parseFullBackupJson(json)
        assertTrue(restored != null)
        assertEquals(3_000_000_000L, restored!!.portfolioCapitalRial)
        assertEquals(1, restored.portfolios.size)
        assertEquals(1, restored.alertRules.size)
        assertEquals(9_500L, restored.alertRules.first().targetPriceAbove)

        val csv = com.example.domain.PortfolioBackupCodec.exportJournalCsv(
            payload.tradeJournal,
            mapOf("46348559193224090" to 8_900L)
        )
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("فولاد"))

        db.close()
    }

    @Test
    fun `pinned symbols persist with max 5 cap and chart snapshot sharer writes valid png to cache`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = UserPreferencesRepository(context)

        val codes = listOf("1", "2", "3", "4", "5", "6")
        codes.forEach { prefs.togglePinnedSymbol(it, maxPinned = 5) }
        val pinned = prefs.pinnedCodes.first()
        assertEquals(5, pinned.size)
        assertTrue("6" in pinned)

        prefs.togglePinnedSymbol("6", maxPinned = 5)
        assertEquals(4, prefs.pinnedCodes.first().size)

        val (rawItems, flows) = com.example.data.remote.OfflineSandboxMarketProvider.buildRawMarket()
        val raw = rawItems.first()
        val candles = com.example.data.remote.OfflineSandboxMarketProvider.buildHistoricalCandles(raw.insCode, raw.lastPrice)
        val snap = com.example.domain.SignalAndRadarEngine.buildSnapshot(raw, flows[raw.insCode]!!, candles.takeLast(12).map { it.close })
        val full = com.example.domain.SignalAndRadarEngine.evaluateFullAnalysis(snap, candles, isLiveDetailFetched = true)

        val outFile = com.example.util.ChartSnapshotSharer.writeAnalysisPngToCache(context, full)
        assertTrue(outFile.exists())
        assertTrue(outFile.length() > 1_000L)
        assertTrue(outFile.parentFile?.name == "shared_charts")
    }
}


