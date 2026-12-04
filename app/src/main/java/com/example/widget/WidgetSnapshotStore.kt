package com.example.widget

import android.content.Context
import com.example.model.MarketOverview
import com.example.model.StockSnapshot

data class WidgetSymbolRow(
    val symbol: String,
    val lastPrice: Long,
    val changePct: Double
)

data class WidgetMarketSnapshot(
    val totalIndex: Double,
    val totalIndexChangePct: Double,
    val equalWeightedIndex: Double,
    val equalWeightedChangePct: Double,
    val lastUpdateTime: String,
    val symbols: List<WidgetSymbolRow>
)

object WidgetSnapshotStore {
    private const val PREFS_NAME = "tse_widget_snapshot"

    fun save(
        context: Context,
        overview: MarketOverview,
        stocks: List<StockSnapshot>,
        watchlistCodes: Set<String>
    ) {
        val selected = stocks.filter { it.insCode in watchlistCodes }
            .ifEmpty { stocks.sortedByDescending { it.valueRial } }
            .take(3)

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putFloat("total_index", overview.totalIndex.toFloat())
            putFloat("total_pct", overview.totalIndexChangePct.toFloat())
            putFloat("eq_index", overview.equalWeightedIndex.toFloat())
            putFloat("eq_pct", overview.equalWeightedChangePct.toFloat())
            putString("last_time", overview.lastUpdateTime.ifBlank { "--:--" })
            putInt("sym_count", selected.size)
            for (i in 0 until 3) {
                val item = selected.getOrNull(i)
                if (item != null) {
                    putString("sym_$i", item.symbol)
                    putLong("price_$i", item.lastPrice)
                    putFloat("pct_$i", item.lastChangePct.toFloat())
                } else {
                    remove("sym_$i")
                    remove("price_$i")
                    remove("pct_$i")
                }
            }
            apply()
        }
    }

    fun load(context: Context): WidgetMarketSnapshot? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains("total_index")) return null
        val count = prefs.getInt("sym_count", 0).coerceIn(0, 3)
        val rows = (0 until count).mapNotNull { i ->
            val sym = prefs.getString("sym_$i", null) ?: return@mapNotNull null
            WidgetSymbolRow(
                symbol = sym,
                lastPrice = prefs.getLong("price_$i", 0L),
                changePct = prefs.getFloat("pct_$i", 0f).toDouble()
            )
        }
        return WidgetMarketSnapshot(
            totalIndex = prefs.getFloat("total_index", 0f).toDouble(),
            totalIndexChangePct = prefs.getFloat("total_pct", 0f).toDouble(),
            equalWeightedIndex = prefs.getFloat("eq_index", 0f).toDouble(),
            equalWeightedChangePct = prefs.getFloat("eq_pct", 0f).toDouble(),
            lastUpdateTime = prefs.getString("last_time", "--:--") ?: "--:--",
            symbols = rows
        )
    }
}
