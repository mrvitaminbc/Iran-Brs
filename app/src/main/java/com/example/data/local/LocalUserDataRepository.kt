package com.example.data.local

import com.example.data.firebase.UserProfileDoc
import com.example.data.repository.UserDataRepository
import com.example.domain.ScreenerEngine
import com.example.model.CustomScreenerStrategy
import com.example.model.JournalTradeStatus
import com.example.model.PortfolioHolding
import com.example.model.ScreenerCondition
import com.example.model.TradeJournalRecord
import com.example.model.UserPortfolio
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * 100% Google-independent local repository backed by DataStore + Room.
 * Enables full terminal operation without Google login and during national internet outages.
 */
class LocalUserDataRepository(
    private val prefs: UserPreferencesRepository,
    private val cacheDao: MarketCacheDao
) : UserDataRepository {

    override suspend fun ensureUserProfileInitialized(userId: String, displayName: String?): Result<Unit> =
        Result.success(Unit)

    override fun observeUserProfile(userId: String): Flow<UserProfileDoc> = combine(
        prefs.watchlistCodes,
        prefs.portfolioCapitalRial,
        prefs.riskPerTradePct,
        prefs.refreshIntervalSeconds,
        prefs.darkThemeEnabled,
        prefs.backgroundAlertsEnabled
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val watchlist = values[0] as Set<String>
        val capital = values[1] as Long
        val riskPct = values[2] as Double
        val refreshSec = values[3] as Int
        val darkTheme = values[4] as Boolean
        val alertsEnabled = values[5] as Boolean
        UserProfileDoc(
            id = userId,
            userId = userId,
            displayName = "کاربر محلی",
            watchlistCodes = watchlist.toList(),
            portfolioCapitalRial = capital,
            riskPerTradePct = riskPct,
            refreshIntervalSeconds = refreshSec.toLong(),
            darkThemeEnabled = darkTheme,
            backgroundAlertsEnabled = alertsEnabled
        )
    }

    override suspend fun updateWatchlist(userId: String, watchlistCodes: List<String>): Result<Unit> =
        runCatching {
            prefs.setWatchlistCodes(watchlistCodes)
        }

    override suspend fun updatePortfolioSettings(
        userId: String,
        capitalRial: Long,
        riskPct: Double
    ): Result<Unit> = runCatching {
        prefs.setPortfolioSettings(capitalRial, riskPct)
    }

    override suspend fun updateRefreshInterval(userId: String, seconds: Int): Result<Unit> =
        runCatching {
            val safeSeconds = if (seconds in setOf(0, 15, 30, 60)) seconds else 30
            prefs.setRefreshInterval(safeSeconds)
        }

    override suspend fun updateDarkTheme(userId: String, enabled: Boolean): Result<Unit> =
        runCatching {
            prefs.setDarkTheme(enabled)
        }

    override suspend fun updateBackgroundAlertsEnabled(userId: String, enabled: Boolean): Result<Unit> =
        runCatching {
            prefs.setBackgroundAlertsEnabled(enabled)
        }

    override fun observeTradeJournal(userId: String): Flow<List<TradeJournalRecord>> =
        cacheDao.observeTradeJournal().map { entities ->
            entities.map { entity ->
                val status = JournalTradeStatus.entries.firstOrNull { it.name == entity.status }
                    ?: JournalTradeStatus.OPEN
                TradeJournalRecord(
                    id = entity.id,
                    insCode = entity.insCode,
                    symbol = entity.symbol,
                    shares = entity.shares,
                    entryPrice = entity.entryPrice,
                    stopLossPrice = entity.stopLossPrice,
                    targetPrice = entity.targetPrice,
                    exitPrice = entity.exitPrice,
                    status = status,
                    note = entity.note,
                    openedAtMillis = entity.openedAtMillis,
                    closedAtMillis = entity.closedAtMillis
                )
            }
        }

    override suspend fun addTradeJournal(
        userId: String,
        insCode: String,
        symbol: String,
        shares: Long,
        entryPrice: Long,
        stopLossPrice: Long,
        targetPrice: Long,
        note: String
    ): Result<Unit> = runCatching {
        val safeInsCode = insCode.trim().take(40)
        val safeSymbol = symbol.trim().take(40)
        require(safeInsCode.isNotEmpty()) { "شناسه نماد نمی‌تواند خالی باشد." }
        require(safeSymbol.isNotEmpty()) { "نام نماد نمی‌تواند خالی باشد." }
        require(shares in 1L..1_000_000_000_000L) { "تعداد سهم نامعتبر است." }
        require(entryPrice in 1L..1_000_000_000_000L) { "قیمت ورود نامعتبر است." }

        cacheDao.upsertTradeJournal(
            TradeJournalEntity(
                insCode = safeInsCode,
                symbol = safeSymbol,
                shares = shares,
                entryPrice = entryPrice,
                stopLossPrice = stopLossPrice.coerceIn(0L, 1_000_000_000_000L),
                targetPrice = targetPrice.coerceIn(0L, 1_000_000_000_000L),
                status = JournalTradeStatus.OPEN.name,
                note = note.trim().take(500),
                openedAtMillis = System.currentTimeMillis().coerceAtLeast(1L)
            )
        )
        Unit
    }

    override suspend fun closeTradeJournal(userId: String, localId: Long, exitPrice: Long): Result<Unit> =
        runCatching {
            require(exitPrice in 1L..1_000_000_000_000L) { "قیمت خروج نامعتبر است." }
            cacheDao.closeTradeJournalEntry(
                id = localId,
                exitPrice = exitPrice,
                closedAt = System.currentTimeMillis().coerceAtLeast(1L)
            )
        }

    override suspend fun deleteTradeJournal(userId: String, localId: Long): Result<Unit> =
        runCatching {
            cacheDao.deleteTradeJournalEntry(localId)
        }

    override fun observeAlertRules(userId: String): Flow<List<AlertRuleEntity>> =
        cacheDao.observeAlertRules()

    override suspend fun upsertAlertRule(userId: String, rule: AlertRuleEntity): Result<Unit> =
        runCatching {
            val safeInsCode = rule.insCode.trim().take(40)
            require(safeInsCode.isNotEmpty()) { "شناسه نماد نامعتبر است." }
            val safeSymbol = rule.symbol.trim().take(40).ifEmpty { safeInsCode }
            cacheDao.upsertAlertRule(
                rule.copy(
                    insCode = safeInsCode,
                    symbol = safeSymbol,
                    minPumpScore = rule.minPumpScore.coerceIn(0, 100),
                    minSignalScore = rule.minSignalScore.coerceIn(0, 100),
                    targetPriceAbove = rule.targetPriceAbove.coerceIn(0L, 1_000_000_000_000L),
                    targetPriceBelow = rule.targetPriceBelow.coerceIn(0L, 1_000_000_000_000L),
                    minVolumeRatio = rule.minVolumeRatio.coerceIn(0.0, 1000.0),
                    notifyOnBlockTrade = rule.notifyOnBlockTrade
                )
            )
        }

    override suspend fun deleteAlertRule(userId: String, insCode: String): Result<Unit> =
        runCatching {
            cacheDao.deleteAlertRule(insCode.trim().take(40))
        }

    override fun observeCustomScreeners(userId: String): Flow<List<CustomScreenerStrategy>> =
        cacheDao.observeCustomScreeners().map { entities ->
            entities.mapNotNull { entity ->
                val conditions = ScreenerEngine.deserializeConditions(entity.conditionsJson)
                if (conditions.isEmpty()) return@mapNotNull null
                CustomScreenerStrategy(
                    id = entity.id,
                    name = entity.name,
                    conditions = conditions,
                    onlyCodeToCode = entity.onlyCodeToCode,
                    excludeLowLiquidity = entity.excludeLowLiquidity
                )
            }
        }

    override suspend fun addCustomScreener(
        userId: String,
        name: String,
        conditions: List<ScreenerCondition>,
        onlyCodeToCode: Boolean
    ): Result<Long> = runCatching {
        val safeName = name.trim().take(80)
        require(safeName.isNotEmpty()) { "نام فیلتر نمی‌تواند خالی باشد." }
        val safeConditions = conditions.take(15)
        require(safeConditions.isNotEmpty()) { "حداقل یک شرط باید تعریف شود." }
        val json = ScreenerEngine.serializeConditions(safeConditions)
        cacheDao.upsertCustomScreener(
            CustomScreenerRuleEntity(
                name = safeName,
                conditionsJson = json,
                onlyCodeToCode = onlyCodeToCode,
                excludeLowLiquidity = true
            )
        )
    }

    override suspend fun deleteCustomScreener(userId: String, localId: Long): Result<Unit> =
        runCatching {
            cacheDao.deleteCustomScreener(localId)
        }

    override fun observePortfolios(userId: String): Flow<List<UserPortfolio>> =
        cacheDao.observeLocalPortfolios().map { entities ->
            entities.map { entity ->
                UserPortfolio(
                    id = entity.id,
                    name = entity.name.ifBlank { "پرتفوی" },
                    watchlistCodes = decodeWatchlistJson(entity.watchlistJson),
                    holdings = decodeHoldingsJson(entity.holdingsJson)
                )
            }
        }

    override suspend fun createPortfolio(
        userId: String,
        name: String,
        initialWatchlist: List<String>
    ): Result<String> = runCatching {
        val safeName = name.trim().take(60)
        require(safeName.isNotEmpty()) { "نام پرتفوی نمی‌تواند خالی باشد." }
        val id = "local_${UUID.randomUUID().toString().take(12)}"
        val safeWatchlist = initialWatchlist.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(200)
        cacheDao.upsertLocalPortfolio(
            LocalPortfolioEntity(
                id = id,
                name = safeName,
                watchlistJson = encodeWatchlistJson(safeWatchlist),
                holdingsJson = "[]"
            )
        )
        id
    }

    override suspend fun updatePortfolioWatchlist(
        userId: String,
        portfolioId: String,
        watchlistCodes: List<String>
    ): Result<Unit> = runCatching {
        val existing = cacheDao.getLocalPortfolio(portfolioId)
            ?: error("پرتفوی مورد نظر یافت نشد.")
        val safeWatchlist = watchlistCodes.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(200)
        cacheDao.upsertLocalPortfolio(
            existing.copy(watchlistJson = encodeWatchlistJson(safeWatchlist))
        )
    }

    override suspend fun updatePortfolioHoldings(
        userId: String,
        portfolioId: String,
        holdings: List<PortfolioHolding>
    ): Result<Unit> = runCatching {
        val existing = cacheDao.getLocalPortfolio(portfolioId)
            ?: error("پرتفوی مورد نظر یافت نشد.")
        val sanitizedHoldings = holdings
            .filter { it.insCode.isNotBlank() && it.shares > 0L && it.avgPrice > 0L }
            .take(100)
            .map { h ->
                PortfolioHolding(
                    insCode = h.insCode.trim().take(40),
                    symbol = h.symbol.trim().take(40).ifEmpty { h.insCode.take(40) },
                    shares = h.shares.coerceIn(1L, 1_000_000_000_000L),
                    avgPrice = h.avgPrice.coerceIn(1L, 1_000_000_000_000L)
                )
            }
        cacheDao.upsertLocalPortfolio(
            existing.copy(holdingsJson = encodeHoldingsJson(sanitizedHoldings))
        )
    }

    override suspend fun deletePortfolio(userId: String, portfolioId: String): Result<Unit> =
        runCatching {
            cacheDao.deleteLocalPortfolio(portfolioId)
        }

    private fun encodeWatchlistJson(codes: List<String>): String = JSONArray(codes).toString()

    private fun decodeWatchlistJson(raw: String): List<String> = runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim().take(40)
                if (item.isNotEmpty()) add(item)
            }
        }.distinct()
    }.getOrDefault(emptyList())

    private fun encodeHoldingsJson(holdings: List<PortfolioHolding>): String {
        val arr = JSONArray()
        holdings.forEach { h ->
            arr.put(
                JSONObject().apply {
                    put("insCode", h.insCode)
                    put("symbol", h.symbol)
                    put("shares", h.shares)
                    put("avgPrice", h.avgPrice)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeHoldingsJson(raw: String): List<PortfolioHolding> = runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val insCode = obj.optString("insCode").trim().take(40)
                val symbol = obj.optString("symbol").trim().take(40).ifEmpty { insCode }
                val shares = obj.optLong("shares", 0L)
                val avgPrice = obj.optLong("avgPrice", 0L)
                if (insCode.isNotEmpty() && shares > 0L && avgPrice > 0L) {
                    add(PortfolioHolding(insCode, symbol, shares, avgPrice))
                }
            }
        }
    }.getOrDefault(emptyList())
}
