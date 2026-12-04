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
}
