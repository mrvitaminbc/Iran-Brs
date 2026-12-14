package com.example.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.local.MarketCacheDatabase
import com.example.data.repository.MarketRepository
import com.example.domain.MarketClock
import com.example.model.StockSnapshot
import com.example.widget.MarketSummaryWidgetProvider
import com.example.widget.WidgetSnapshotStore
import java.util.concurrent.TimeUnit

class MarketAlertWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        // Respect Tehran Stock Exchange hours to preserve battery and bandwidth
        val session = MarketClock.currentStatus()
        if (!session.phase.shouldAutoPoll) {
            return Result.success()
        }

        val dao = MarketCacheDatabase.getInstance(applicationContext).marketCacheDao()
        val rules = dao.getEnabledAlertRules()
        val openTrades = dao.getOpenTradeJournalEntries()
        val mirrorPrefs = applicationContext.getSharedPreferences("portfolio_alert_mirror", Context.MODE_PRIVATE)
        val portfolioEntries = mirrorPrefs.getStringSet("portfolio_holdings", emptySet()).orEmpty()
            .mapNotNull { raw ->
                val parts = raw.split("|")
                if (parts.size >= 3) Triple(parts[0], parts[1], parts[2].toLongOrNull() ?: 0L) else null
            }
        if (rules.isEmpty() && openTrades.isEmpty() && portfolioEntries.isEmpty()) {
            return Result.success()
        }

        val targetInsCodes = (rules.map { it.insCode } + openTrades.map { it.insCode } + portfolioEntries.map { it.first }).distinct()
        val repo = MarketRepository(cacheDao = dao)
        val snapshots = runCatching {
            repo.fetchSnapshotsForInsCodes(targetInsCodes)
        }.getOrElse {
            return Result.retry()
        }

        val byCode = snapshots.associateBy { it.insCode }
        val now = System.currentTimeMillis()
        val cooldownMillis = 3_600_000L // 1 hour cooldown per symbol rule

        rules.forEach { rule ->
            val snap = byCode[rule.insCode] ?: return@forEach
            if (now - rule.lastTriggeredMillis < cooldownMillis) return@forEach

            val pumpHit = rule.minPumpScore > 0 && snap.pumpScore >= rule.minPumpScore
            val signalHit = rule.minSignalScore > 0 && snap.signal.score >= rule.minSignalScore
            val queueBreakHit = rule.notifyOnQueueBreak && snap.isQueueBreakDetected
            val codeToCodeHit = snap.isCodeToCodeBullish
            val priceAboveHit = rule.targetPriceAbove > 0L && snap.lastPrice >= rule.targetPriceAbove
            val priceBelowHit = rule.targetPriceBelow > 0L && snap.lastPrice <= rule.targetPriceBelow
            val volumeRatio = if (snap.avgVolume30 > 0L) snap.volumeToAvg30Ratio else snap.volumeToBaseRatio
            val volumeSurgeHit = rule.minVolumeRatio > 0.0 && volumeRatio >= rule.minVolumeRatio
            val blockTradeHit = rule.notifyOnBlockTrade && (snap.isCodeToCodeBullish || snap.isQueueBreakDetected || volumeRatio >= 3.0)

            if (pumpHit || signalHit || queueBreakHit || codeToCodeHit ||
                priceAboveHit || priceBelowHit || volumeSurgeHit || blockTradeHit
            ) {
                sendNotification(
                    stock = snap,
                    pumpHit = pumpHit,
                    signalHit = signalHit,
                    queueBreakHit = queueBreakHit,
                    codeToCodeHit = codeToCodeHit,
                    priceAboveTarget = if (priceAboveHit) rule.targetPriceAbove else null,
                    priceBelowTarget = if (priceBelowHit) rule.targetPriceBelow else null,
                    volumeRatioHit = if (volumeSurgeHit) volumeRatio else null,
                    blockTradeHit = blockTradeHit
                )
                dao.markRuleTriggered(rule.insCode, now)
            }
        }

        val tradeCooldownPrefs = applicationContext.getSharedPreferences("trade_alert_cooldown", Context.MODE_PRIVATE)
        val tradeCooldownMillis = 7_200_000L // 2 hours
        openTrades.forEach { trade ->
            val snap = byCode[trade.insCode] ?: return@forEach
            val lastSent = tradeCooldownPrefs.getLong("trade_${trade.id}", 0L)
            if (now - lastSent < tradeCooldownMillis) return@forEach

            val hitStop = trade.stopLossPrice > 0L && snap.lastPrice <= trade.stopLossPrice
            val hitTarget = trade.targetPrice > 0L && snap.lastPrice >= trade.targetPrice
            if (hitStop || hitTarget) {
                sendTradeJournalAlertNotification(snap, hitStop = hitStop, hitTarget = hitTarget, tradeId = trade.id, sl = trade.stopLossPrice, tp = trade.targetPrice)
                tradeCooldownPrefs.edit().putLong("trade_${trade.id}", now).apply()
            }
        }

        val portfolioCooldownPrefs = applicationContext.getSharedPreferences("portfolio_alert_cooldown", Context.MODE_PRIVATE)
        portfolioEntries.forEach { (insCode, symbol, breakEven) ->
            val snap = byCode[insCode] ?: return@forEach
            val lastSent = portfolioCooldownPrefs.getLong("pf_$insCode", 0L)
            if (now - lastSent < tradeCooldownMillis) return@forEach

            val preDumpRisk = snap.dumpScore >= 58 ||
                (snap.clientFlow.buyerPowerRatio <= 0.68 && snap.clientFlow.netIndividualMoneyRial < -400_000_000L)
            val nearBreakEven = breakEven > 0L && snap.lastPrice > 0L &&
                kotlin.math.abs((snap.lastPrice - breakEven).toDouble() / breakEven.toDouble()) <= 0.01
            if (preDumpRisk || nearBreakEven) {
                sendPortfolioRiskNotification(
                    stock = snap,
                    symbol = symbol,
                    preDumpRisk = preDumpRisk,
                    nearBreakEven = nearBreakEven,
                    breakEven = breakEven
                )
                portfolioCooldownPrefs.edit().putLong("pf_$insCode", now).apply()
            }
        }

        val cachedOverview = dao.getCachedMarketOverview()
        if (cachedOverview != null && snapshots.isNotEmpty()) {
            val overview = com.example.model.MarketOverview(
                totalIndex = cachedOverview.totalIndex,
                totalIndexChange = cachedOverview.totalIndexChange,
                totalIndexChangePct = cachedOverview.totalIndexChangePct,
                equalWeightedIndex = cachedOverview.equalWeightedIndex,
                equalWeightedChange = cachedOverview.equalWeightedChange,
                equalWeightedChangePct = cachedOverview.equalWeightedChangePct,
                totalTrades = cachedOverview.totalTrades,
                totalVolume = cachedOverview.totalVolume,
                totalValueRial = cachedOverview.totalValueRial,
                marketStateTitle = cachedOverview.marketStateTitle,
                lastUpdateTime = cachedOverview.lastUpdateTime,
                lastDateLabel = cachedOverview.lastDateLabel,
                advancersCount = cachedOverview.advancersCount,
                declinersCount = cachedOverview.declinersCount,
                netMarketIndividualFlowRial = cachedOverview.netMarketIndividualFlowRial
            )
            WidgetSnapshotStore.save(
                context = applicationContext,
                overview = overview,
                stocks = snapshots,
                watchlistCodes = rules.mapTo(HashSet()) { it.insCode }
            )
            MarketSummaryWidgetProvider.requestUpdateAll(applicationContext)
        }

        return Result.success()
    }

    private fun sendNotification(
        stock: StockSnapshot,
        pumpHit: Boolean,
        signalHit: Boolean,
        queueBreakHit: Boolean,
        codeToCodeHit: Boolean,
        priceAboveTarget: Long? = null,
        priceBelowTarget: Long? = null,
        volumeRatioHit: Double? = null,
        blockTradeHit: Boolean = false
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(applicationContext)

        val reasons = buildList {
            if (priceAboveTarget != null) add("عبور قیمت از هدف بالا (${priceAboveTarget} ریال)")
            if (priceBelowTarget != null) add("برخورد به کف قیمتی (${priceBelowTarget} ریال)")
            if (volumeRatioHit != null) add("جهش حجم ${String.format("%.1f", volumeRatioHit)}x")
            if (blockTradeHit) add("حجم درشت / بلوک حقوقی")
            if (pumpHit) add("احتمال پامپ ${stock.pumpScore}٪")
            if (signalHit) add("امتیاز ارزندگی ${stock.signal.score}/100")
            if (queueBreakHit) add("صف‌شکنی و چرخش عمق")
            if (codeToCodeHit) add("کدبه‌کد حمایتی")
        }.joinToString(" • ")

        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            stock.insCode.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("هشدار فوری ${stock.symbol} (${String.format("%+.2f", stock.lastChangePct)}٪)")
            .setContentText(reasons)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$reasons\nآخرین قیمت: ${stock.lastPrice} ریال | قدرت خریدار: ${String.format("%.2f", stock.clientFlow.buyerPowerRatio)}"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(stock.insCode.hashCode(), notification)
    }

    private fun sendPortfolioRiskNotification(
        stock: StockSnapshot,
        symbol: String,
        preDumpRisk: Boolean,
        nearBreakEven: Boolean,
        breakEven: Long
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        ensureChannel(applicationContext)

        val title = when {
            preDumpRisk -> "هشدار خروج پول روی سهم سبد: $symbol"
            nearBreakEven -> "$symbol در آستانه قیمت سر‌به‌سر"
            else -> "پایش پرتفوی: $symbol"
        }
        val body = buildList {
            if (preDumpRisk) add("امتیاز پیش‌ریزش ${stock.dumpScore}٪ • قدرت خریدار ${String.format("%.2f", stock.clientFlow.buyerPowerRatio)}")
            if (nearBreakEven) add("قیمت فعلی ${stock.lastPrice} نزدیک سر‌به‌سر ($breakEven ریال)")
        }.joinToString(" | ")

        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            ("pf_${stock.insCode}").hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(("pf_${stock.insCode}").hashCode(), notification)
    }

    private fun sendTradeJournalAlertNotification(
        stock: StockSnapshot,
        hitStop: Boolean,
        hitTarget: Boolean,
        tradeId: Long,
        sl: Long,
        tp: Long
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(applicationContext)

        val title = if (hitTarget) {
            "تارگت معامله ${stock.symbol} لمس شد!"
        } else {
            "هشدار حد ضرر معامله ${stock.symbol}"
        }
        val body = buildString {
            append("آخرین قیمت: ${stock.lastPrice} ریال")
            if (hitTarget) append(" • حد سود ثبت‌شده: $tp ریال")
            if (hitStop) append(" • حد ضرر ثبت‌شده: $sl ریال")
        }

        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            ("trade_$tradeId").hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(("trade_$tradeId").hashCode(), notification)
    }

    companion object {
        private const val WORK_NAME = "tse_signal_background_monitor"
        private const val CHANNEL_ID = "tse_signal_alerts_channel"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "هشدارهای لحظه‌ای بورس",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "اعلان فرصت‌های ارزنده، کدبه‌کد و پتانسیل پامپ/دامپ نمادهای دیده‌بان"
                }
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.createNotificationChannel(channel)
            }
        }

        fun schedule(context: Context) {
            ensureChannel(context)
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<MarketAlertWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
