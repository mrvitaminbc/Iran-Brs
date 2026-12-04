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
        if (rules.isEmpty()) {
            return Result.success()
        }

        val repo = MarketRepository(cacheDao = dao)
        val snapshots = runCatching {
            repo.fetchSnapshotsForInsCodes(rules.map { it.insCode })
        }.getOrElse {
            return Result.retry()
        }

        val byCode = snapshots.associateBy { it.insCode }
        val now = System.currentTimeMillis()
        val cooldownMillis = 3_600_000L // 1 hour cooldown per symbol rule

        rules.forEach { rule ->
            val snap = byCode[rule.insCode] ?: return@forEach
            if (now - rule.lastTriggeredMillis < cooldownMillis) return@forEach

            val pumpHit = snap.pumpScore >= rule.minPumpScore
            val signalHit = snap.signal.score >= rule.minSignalScore
            val queueBreakHit = rule.notifyOnQueueBreak && snap.isQueueBreakDetected
            val codeToCodeHit = snap.isCodeToCodeBullish

            if (pumpHit || signalHit || queueBreakHit || codeToCodeHit) {
                sendNotification(snap, pumpHit, signalHit, queueBreakHit, codeToCodeHit)
                dao.markRuleTriggered(rule.insCode, now)
            }
        }

        return Result.success()
    }

    private fun sendNotification(
        stock: StockSnapshot,
        pumpHit: Boolean,
        signalHit: Boolean,
        queueBreakHit: Boolean,
        codeToCodeHit: Boolean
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
            if (pumpHit) add("احتمال پامپ ${stock.pumpScore}٪")
            if (signalHit) add("امتیاز سیگنال ${stock.signal.score}/100")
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
                    description = "اعلان سیگنال‌های قوی، کدبه‌کد و پتانسیل پامپ/دامپ نمادهای دیده‌بان"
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
