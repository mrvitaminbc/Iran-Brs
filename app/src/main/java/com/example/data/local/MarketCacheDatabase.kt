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
    val lastTriggeredMillis: Long = 0L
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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTradeJournal(entry: TradeJournalEntity): Long

    @Query("UPDATE trade_journal SET status = 'CLOSED', exitPrice = :exitPrice, closedAtMillis = :closedAt WHERE id = :id")
    suspend fun closeTradeJournalEntry(id: Long, exitPrice: Long, closedAt: Long)

    @Query("DELETE FROM trade_journal WHERE id = :id")
    suspend fun deleteTradeJournalEntry(id: Long)
}

@Database(
    entities = [
        CachedSymbolInfoEntity::class,
        CachedCandleEntity::class,
        AlertRuleEntity::class,
        CustomScreenerRuleEntity::class,
        TradeJournalEntity::class
    ],
    version = 2,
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

