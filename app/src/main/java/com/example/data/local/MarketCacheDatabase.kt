package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.model.DailyCandle
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_symbol_info")
data class CachedSymbolInfoEntity(
    @PrimaryKey val insCode: String,
    val isin: String,
    val symbol: String,
    val name: String,
    val sectorName: String,
    val boardName: String,
    val baseVolume: Long,
    val totalShares: Long,
    val eps: Double?,
    val sectorPe: Double?,
    val minAllowedPrice: Long,
    val maxAllowedPrice: Long,
    val avgVolume30: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "cached_candles", primaryKeys = ["insCode", "dateInt"])
data class CachedCandleEntity(
    val insCode: String,
    val dateInt: Int,
    val dateLabel: String,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val last: Double,
    val volume: Long,
    val value: Long,
    val tradeCount: Int
) {
    fun toDomain(): DailyCandle = DailyCandle(
        dateInt = dateInt,
        dateLabel = dateLabel,
        open = open,
        high = high,
        low = low,
        close = close,
        last = last,
        volume = volume,
        value = value,
        tradeCount = tradeCount
    )

    companion object {
        fun fromDomain(insCode: String, candle: DailyCandle): CachedCandleEntity = CachedCandleEntity(
            insCode = insCode,
            dateInt = candle.dateInt,
            dateLabel = candle.dateLabel,
            open = candle.open,
            high = candle.high,
            low = candle.low,
            close = candle.close,
            last = candle.last,
            volume = candle.volume,
            value = candle.value,
            tradeCount = candle.tradeCount
        )
    }
}

@Entity(tableName = "alert_rules")
data class AlertRuleEntity(
    @PrimaryKey val insCode: String,
    val symbol: String,
    val minPumpScore: Int = 65,
    val minSignalScore: Int = 72,
    val notifyOnQueueBreak: Boolean = true,
    val enabled: Boolean = true,
    val lastTriggeredMillis: Long = 0L,
    val targetPriceAbove: Long = 0L,
    val targetPriceBelow: Long = 0L,
    val minVolumeRatio: Double = 0.0,
    val notifyOnBlockTrade: Boolean = false
)

@Entity(tableName = "custom_screener_rules")
data class CustomScreenerRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val conditionsJson: String,
    val onlyCodeToCode: Boolean = false,
    val excludeLowLiquidity: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "trade_journal")
data class TradeJournalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val insCode: String,
    val symbol: String,
    val shares: Long,
    val entryPrice: Long,
    val stopLossPrice: Long,
    val targetPrice: Long,
    val exitPrice: Long? = null,
    val status: String = "OPEN",
    val note: String = "",
    val openedAtMillis: Long = System.currentTimeMillis(),
    val closedAtMillis: Long? = null
)

@Entity(tableName = "cached_market_snapshot")
data class CachedMarketSnapshotEntity(
    @PrimaryKey val insCode: String,
    val isin: String,
    val symbol: String,
    val name: String,
    val sectorName: String,
    val boardName: String,
    val openPrice: Long,
    val lastPrice: Long,
    val closingPrice: Long,
    val yesterdayPrice: Long,
    val minPrice: Long,
    val maxPrice: Long,
    val tradeCount: Int,
    val volume: Long,
    val valueRial: Long,
    val baseVolume: Long,
    val eps: Double?,
    val pe: Double?,
    val sectorPe: Double?,
    val totalShares: Long,
    val avgVolume30: Long,
    val minAllowedPrice: Long,
    val maxAllowedPrice: Long,
    val buyerPowerRatio: Double,
    val netIndividualMoneyRial: Long,
    val buyerPerCapitaRial: Double,
    val sellerPerCapitaRial: Double,
    val signalScore: Int,
    val signalTypeName: String,
    val convictionGrade: String,
    val pumpScore: Int,
    val dumpScore: Int,
    val updatedAtMillis: Long
)

@Entity(tableName = "cached_market_overview")
data class CachedMarketOverviewEntity(
    @PrimaryKey val id: Int = 1,
    val totalIndex: Double,
    val totalIndexChange: Double,
    val totalIndexChangePct: Double,
    val equalWeightedIndex: Double,
    val equalWeightedChange: Double,
    val equalWeightedChangePct: Double,
    val totalTrades: Long,
    val totalVolume: Long,
    val totalValueRial: Long,
    val marketStateTitle: String,
    val lastUpdateTime: String,
    val lastDateLabel: String,
    val advancersCount: Int,
    val declinersCount: Int,
    val netMarketIndividualFlowRial: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "cached_flow_history", primaryKeys = ["insCode", "dateInt"])
data class CachedFlowHistoryEntity(
    val insCode: String,
    val dateInt: Int,
    val netIndividualMoneyRial: Long,
    val buyerPowerRatio: Double,
    val updatedAtMillis: Long
)

@Entity(tableName = "local_portfolios")
data class LocalPortfolioEntity(
    @PrimaryKey val id: String,
    val name: String,
    val watchlistJson: String,
    val holdingsJson: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_intraday_flow", primaryKeys = ["insCode", "dateInt", "timeInt"])
data class CachedIntradayFlowEntity(
    val insCode: String,
    val dateInt: Int,
    val timeInt: Int,
    val timeLabel: String,
    val buyerPowerRatio: Double,
    val netIndividualMoneyRial: Long,
    val buyerPerCapitaRial: Double,
    val sellerPerCapitaRial: Double,
    val lastPrice: Long
)

@Dao
interface MarketCacheDao {
    @Query("SELECT * FROM cached_symbol_info")
    suspend fun getAllCachedSymbols(): List<CachedSymbolInfoEntity>

    @Query("SELECT * FROM cached_symbol_info WHERE insCode = :insCode LIMIT 1")
    suspend fun getSymbolInfo(insCode: String): CachedSymbolInfoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSymbolInfo(info: CachedSymbolInfoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSymbolInfos(infos: List<CachedSymbolInfoEntity>)

    @Query("SELECT * FROM cached_candles WHERE insCode = :insCode ORDER BY dateInt ASC")
    suspend fun getCandlesForSymbol(insCode: String): List<CachedCandleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCandles(candles: List<CachedCandleEntity>)

    @Query("DELETE FROM cached_candles WHERE insCode = :insCode")
    suspend fun clearCandlesForSymbol(insCode: String)

    @Query("SELECT * FROM alert_rules ORDER BY symbol ASC")
    fun observeAlertRules(): Flow<List<AlertRuleEntity>>

    @Query("SELECT * FROM alert_rules WHERE enabled = 1")
    suspend fun getEnabledAlertRules(): List<AlertRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlertRule(rule: AlertRuleEntity)

    @Query("DELETE FROM alert_rules WHERE insCode = :insCode")
    suspend fun deleteAlertRule(insCode: String)

    @Query("UPDATE alert_rules SET lastTriggeredMillis = :timestamp WHERE insCode = :insCode")
    suspend fun markRuleTriggered(insCode: String, timestamp: Long)

    @Query("SELECT * FROM custom_screener_rules ORDER BY createdAtMillis DESC")
    fun observeCustomScreeners(): Flow<List<CustomScreenerRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomScreener(rule: CustomScreenerRuleEntity): Long

    @Query("DELETE FROM custom_screener_rules WHERE id = :id")
    suspend fun deleteCustomScreener(id: Long)

    @Query("SELECT * FROM trade_journal ORDER BY openedAtMillis DESC")
    fun observeTradeJournal(): Flow<List<TradeJournalEntity>>

    @Query("SELECT * FROM trade_journal WHERE status = 'OPEN' ORDER BY openedAtMillis DESC")
    suspend fun getOpenTradeJournalEntries(): List<TradeJournalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTradeJournal(entry: TradeJournalEntity): Long

    @Query("UPDATE trade_journal SET status = 'CLOSED', exitPrice = :exitPrice, closedAtMillis = :closedAt WHERE id = :id")
    suspend fun closeTradeJournalEntry(id: Long, exitPrice: Long, closedAt: Long)

    @Query("DELETE FROM trade_journal WHERE id = :id")
    suspend fun deleteTradeJournalEntry(id: Long)

    @Query("SELECT * FROM cached_market_snapshot ORDER BY valueRial DESC")
    suspend fun getCachedMarketSnapshots(): List<CachedMarketSnapshotEntity>

    @Query("SELECT COUNT(*) FROM cached_market_snapshot")
    suspend fun getCachedMarketSnapshotCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMarketSnapshots(items: List<CachedMarketSnapshotEntity>)

    @Query("DELETE FROM cached_market_snapshot")
    suspend fun clearMarketSnapshots()

    @Query("SELECT * FROM cached_market_overview WHERE id = 1 LIMIT 1")
    suspend fun getCachedMarketOverview(): CachedMarketOverviewEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMarketOverview(overview: CachedMarketOverviewEntity)

    @Query("SELECT * FROM cached_flow_history WHERE dateInt >= :minDateInt ORDER BY dateInt DESC")
    suspend fun getRecentFlowHistory(minDateInt: Int): List<CachedFlowHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlowHistory(entries: List<CachedFlowHistoryEntity>)

    @Query("DELETE FROM cached_flow_history WHERE dateInt < :minDateInt")
    suspend fun pruneOldFlowHistory(minDateInt: Int)

    @Query("SELECT * FROM local_portfolios ORDER BY createdAtMillis ASC")
    fun observeLocalPortfolios(): Flow<List<LocalPortfolioEntity>>

    @Query("SELECT * FROM local_portfolios WHERE id = :id LIMIT 1")
    suspend fun getLocalPortfolio(id: String): LocalPortfolioEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocalPortfolio(entity: LocalPortfolioEntity)

    @Query("DELETE FROM local_portfolios WHERE id = :id")
    suspend fun deleteLocalPortfolio(id: String)

    @Query("SELECT * FROM cached_intraday_flow WHERE insCode = :insCode AND dateInt = :dateInt ORDER BY timeInt ASC")
    suspend fun getIntradayFlowsForSymbol(insCode: String, dateInt: Int): List<CachedIntradayFlowEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIntradayFlows(entries: List<CachedIntradayFlowEntity>)

    @Query("DELETE FROM cached_intraday_flow WHERE dateInt < :minDateInt")
    suspend fun pruneOldIntradayFlows(minDateInt: Int)
}

@Database(
    entities = [
        CachedSymbolInfoEntity::class,
        CachedCandleEntity::class,
        AlertRuleEntity::class,
        CustomScreenerRuleEntity::class,
        TradeJournalEntity::class,
        CachedMarketSnapshotEntity::class,
        CachedMarketOverviewEntity::class,
        CachedFlowHistoryEntity::class,
        LocalPortfolioEntity::class,
        CachedIntradayFlowEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class MarketCacheDatabase : RoomDatabase() {
    abstract fun marketCacheDao(): MarketCacheDao

    companion object {
        @Volatile
        private var INSTANCE: MarketCacheDatabase? = null

        fun getInstance(context: Context): MarketCacheDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MarketCacheDatabase::class.java,
                    "tse_signal_cache.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

