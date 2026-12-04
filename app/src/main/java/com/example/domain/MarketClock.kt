package com.example.domain

import java.util.Calendar
import java.util.TimeZone

enum class MarketSessionPhase(val titleFa: String, val shouldAutoPoll: Boolean) {
    PRE_OPEN("پیش‌گشایش بورس (۰۸:۴۵ تا ۰۹:۰۰)", true),
    OPEN_CONTINUOUS("بازار در حال معامله (زنده)", true),
    CLOSED_INTRADAY("خارج از ساعت معاملات (توقف پایش خودکار)", false),
    WEEKEND("تعطیلات پایان هفته بورس (پنج‌شنبه/جمعه)", false)
}

data class MarketSessionStatus(
    val phase: MarketSessionPhase,
    val tehranTimeLabel: String
)

object MarketClock {
    private val tehranTz: TimeZone = TimeZone.getTimeZone("Asia/Tehran")

    fun currentStatus(nowMillis: Long = System.currentTimeMillis()): MarketSessionStatus {
        val cal = Calendar.getInstance(tehranTz).apply { timeInMillis = nowMillis }
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val minutesOfDay = hour * 60 + minute
        val timeStr = String.format("%02d:%02d", hour, minute)

        val phase = when {
            dow == Calendar.THURSDAY || dow == Calendar.FRIDAY -> MarketSessionPhase.WEEKEND
            minutesOfDay in (8 * 60 + 45) until (9 * 60) -> MarketSessionPhase.PRE_OPEN
            minutesOfDay in (9 * 60)..(12 * 60 + 35) -> MarketSessionPhase.OPEN_CONTINUOUS
            else -> MarketSessionPhase.CLOSED_INTRADAY
        }
        return MarketSessionStatus(phase = phase, tehranTimeLabel = "$timeStr تهران")
    }

    /**
     * Returns true during pre-open auction and the first 15 minutes after market open (08:45 - 09:15 Tehran),
     * when initial queue spikes and opening trades create noisy smart-money / volume ratios.
     */
    fun isEarlySessionNoiseWindow(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val cal = Calendar.getInstance(tehranTz).apply { timeInMillis = nowMillis }
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        if (dow == Calendar.THURSDAY || dow == Calendar.FRIDAY) return false
        val minutesOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return minutesOfDay in (8 * 60 + 45)..(9 * 60 + 15)
    }

    fun currentTehranDateInt(nowMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance(tehranTz).apply { timeInMillis = nowMillis }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return y * 10000 + m * 100 + d
    }

    fun currentTehranIntradayBucket(nowMillis: Long = System.currentTimeMillis()): Pair<Int, String> {
        val cal = Calendar.getInstance(tehranTz).apply { timeInMillis = nowMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = (cal.get(Calendar.MINUTE) / 5) * 5
        val bucketInt = hour * 100 + minute
        val label = String.format("%02d:%02d", hour, minute)
        return bucketInt to label
    }
}
