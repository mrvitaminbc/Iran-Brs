package com.example.data.repository

import com.example.data.firebase.UserProfileDoc
import com.example.data.local.AlertRuleEntity
import com.example.model.CustomScreenerStrategy
import com.example.model.PortfolioHolding
import com.example.model.ScreenerCondition
import com.example.model.TradeJournalRecord
import com.example.model.UserPortfolio
import kotlinx.coroutines.flow.Flow

interface UserDataRepository {
    suspend fun ensureUserProfileInitialized(userId: String, displayName: String?): Result<Unit>
    fun observeUserProfile(userId: String): Flow<UserProfileDoc>

    suspend fun updateWatchlist(userId: String, watchlistCodes: List<String>): Result<Unit>
    suspend fun updatePortfolioSettings(userId: String, capitalRial: Long, riskPct: Double): Result<Unit>
    suspend fun updateRefreshInterval(userId: String, seconds: Int): Result<Unit>
    suspend fun updateDarkTheme(userId: String, enabled: Boolean): Result<Unit>
    suspend fun updateBackgroundAlertsEnabled(userId: String, enabled: Boolean): Result<Unit>

    fun observeTradeJournal(userId: String): Flow<List<TradeJournalRecord>>
    suspend fun addTradeJournal(
        userId: String,
        insCode: String,
        symbol: String,
        shares: Long,
        entryPrice: Long,
        stopLossPrice: Long,
        targetPrice: Long,
        note: String
    ): Result<Unit>
    suspend fun closeTradeJournal(userId: String, localId: Long, exitPrice: Long): Result<Unit>
    suspend fun deleteTradeJournal(userId: String, localId: Long): Result<Unit>

    fun observeAlertRules(userId: String): Flow<List<AlertRuleEntity>>
    suspend fun upsertAlertRule(userId: String, rule: AlertRuleEntity): Result<Unit>
    suspend fun deleteAlertRule(userId: String, insCode: String): Result<Unit>

    fun observeCustomScreeners(userId: String): Flow<List<CustomScreenerStrategy>>
    suspend fun addCustomScreener(
        userId: String,
        name: String,
        conditions: List<ScreenerCondition>,
        onlyCodeToCode: Boolean
    ): Result<Long>
    suspend fun deleteCustomScreener(userId: String, localId: Long): Result<Unit>

    fun observePortfolios(userId: String): Flow<List<UserPortfolio>>
    suspend fun createPortfolio(
        userId: String,
        name: String,
        initialWatchlist: List<String> = emptyList()
    ): Result<String>
    suspend fun updatePortfolioWatchlist(
        userId: String,
        portfolioId: String,
        watchlistCodes: List<String>
    ): Result<Unit>
    suspend fun updatePortfolioHoldings(
        userId: String,
        portfolioId: String,
        holdings: List<PortfolioHolding>
    ): Result<Unit>
    suspend fun deletePortfolio(userId: String, portfolioId: String): Result<Unit>
}
