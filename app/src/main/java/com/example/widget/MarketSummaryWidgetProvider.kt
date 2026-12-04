package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.MarketCacheDatabase
import com.example.data.repository.MarketRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.text.DecimalFormat
import java.util.Locale

class MarketSummaryWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_WIDGET) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    withTimeoutOrNull(8_000L) {
                        val dao = MarketCacheDatabase.getInstance(context.applicationContext).marketCacheDao()
                        val repo = MarketRepository(cacheDao = dao)
                        val bundle = repo.fetchMarketFeed(useSandbox = false)
                        WidgetSnapshotStore.save(
                            context = context.applicationContext,
                            overview = bundle.overview,
                            stocks = bundle.stocks,
                            watchlistCodes = emptySet()
                        )
                    }
                    requestUpdateAll(context.applicationContext)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val snapshot = WidgetSnapshotStore.load(context)
        appWidgetIds.forEach { appWidgetId ->
            updateSingleWidget(context, appWidgetManager, appWidgetId, snapshot)
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.example.widget.ACTION_REFRESH_WIDGET"
        private const val COLOR_BULL = 0xFF10B981.toInt()
        private const val COLOR_BEAR = 0xFFEF4444.toInt()

        fun requestUpdateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, MarketSummaryWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                val snapshot = WidgetSnapshotStore.load(context)
                ids.forEach { id ->
                    updateSingleWidget(context, manager, id, snapshot)
                }
            }
        }

        private fun updateSingleWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int,
            snapshot: WidgetMarketSnapshot?
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_market_summary)

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val launchPending = PendingIntent.getActivity(
                context,
                appWidgetId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, launchPending)

            val refreshIntent = Intent(context, MarketSummaryWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WIDGET
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                1001,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_refresh_btn, refreshPending)

            if (snapshot == null) {
                views.setTextViewText(R.id.widget_total_index, "--")
                views.setTextViewText(R.id.widget_total_pct, "لمس برای باز کردن")
                views.setTextViewText(R.id.widget_eq_index, "--")
                views.setTextViewText(R.id.widget_eq_pct, "--")
                views.setTextViewText(R.id.widget_update_time, "--:--")
                views.setViewVisibility(R.id.widget_row_0, View.GONE)
                views.setViewVisibility(R.id.widget_row_1, View.GONE)
                views.setViewVisibility(R.id.widget_row_2, View.GONE)
            } else {
                val intFmt = DecimalFormat("#,###")
                val totalUp = snapshot.totalIndexChangePct >= 0.0
                val eqUp = snapshot.equalWeightedChangePct >= 0.0

                views.setTextViewText(
                    R.id.widget_total_index,
                    if (snapshot.totalIndex > 0.0) intFmt.format(snapshot.totalIndex.toLong()) else "--"
                )
                views.setTextViewText(R.id.widget_total_pct, formatPct(snapshot.totalIndexChangePct))
                views.setTextColor(R.id.widget_total_pct, if (totalUp) COLOR_BULL else COLOR_BEAR)

                views.setTextViewText(
                    R.id.widget_eq_index,
                    if (snapshot.equalWeightedIndex > 0.0) intFmt.format(snapshot.equalWeightedIndex.toLong()) else "--"
                )
                views.setTextViewText(R.id.widget_eq_pct, formatPct(snapshot.equalWeightedChangePct))
                views.setTextColor(R.id.widget_eq_pct, if (eqUp) COLOR_BULL else COLOR_BEAR)
                views.setTextViewText(R.id.widget_update_time, snapshot.lastUpdateTime)

                val rowIds = listOf(
                    Triple(R.id.widget_row_0, R.id.widget_sym_0, Pair(R.id.widget_price_0, R.id.widget_pct_0)),
                    Triple(R.id.widget_row_1, R.id.widget_sym_1, Pair(R.id.widget_price_1, R.id.widget_pct_1)),
                    Triple(R.id.widget_row_2, R.id.widget_sym_2, Pair(R.id.widget_price_2, R.id.widget_pct_2))
                )
                rowIds.forEachIndexed { idx, (rowId, symId, pricePair) ->
                    val row = snapshot.symbols.getOrNull(idx)
                    if (row == null) {
                        views.setViewVisibility(rowId, View.GONE)
                    } else {
                        views.setViewVisibility(rowId, View.VISIBLE)
                        views.setTextViewText(symId, row.symbol)
                        views.setTextViewText(pricePair.first, intFmt.format(row.lastPrice))
                        views.setTextViewText(pricePair.second, formatPct(row.changePct))
                        views.setTextColor(
                            pricePair.second,
                            if (row.changePct >= 0.0) COLOR_BULL else COLOR_BEAR
                        )
                        views.setTextColor(symId, Color.WHITE)
                    }
                }
            }

            manager.updateAppWidget(appWidgetId, views)
        }

        private fun formatPct(value: Double): String {
            val sign = if (value > 0.0) "+" else ""
            return String.format(Locale.US, "%s%.2f%%", sign, value)
        }
    }
}
