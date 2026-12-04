package com.example.ui.components

import java.text.DecimalFormat
import kotlin.math.abs

object TseFormatter {
    private val intFormat = DecimalFormat("#,###")
    private val decFormat = DecimalFormat("#,##0.00")

    fun price(value: Long): String = intFormat.format(value)

    fun price(value: Double): String = intFormat.format(value.toLong())

    fun decimal(value: Double, decimals: Int = 2): String =
        if (decimals == 1) String.format("%.1f", value) else decFormat.format(value)

    fun percent(value: Double): String {
        val sign = if (value > 0) "+" else ""
        return "$sign${String.format("%.2f", value)}٪"
    }

    fun volumeShort(volume: Long): String {
        val v = abs(volume.toDouble())
        return when {
            v >= 1_000_000_000.0 -> "${String.format("%.2f", volume / 1_000_000_000.0)} B"
            v >= 1_000_000.0 -> "${String.format("%.1f", volume / 1_000_000.0)} M"
            v >= 1_000.0 -> "${String.format("%.1f", volume / 1_000.0)} K"
            else -> volume.toString()
        }
    }

    fun rialToTomansCompact(rial: Long): String {
        val tomans = rial / 10.0
        val absT = abs(tomans)
        val sign = if (tomans < 0) "-" else if (tomans > 0) "+" else ""
        return when {
            absT >= 1_000_000_000_000.0 -> "$sign${String.format("%.2f", absT / 1_000_000_000_000.0)} همت"
            absT >= 1_000_000_000.0 -> "$sign${String.format("%.1f", absT / 1_000_000_000.0)} م.ت"
            absT >= 1_000_000.0 -> "$sign${String.format("%.0f", absT / 1_000_000.0)} م"
            else -> "$sign${intFormat.format(absT.toLong())} ت"
        }
    }

    fun marketValueCompact(rial: Long): String {
        val tomans = rial / 10.0
        return when {
            tomans >= 1_000_000_000_000.0 -> "${String.format("%.1f", tomans / 1_000_000_000_000.0)} همت"
            tomans >= 1_000_000_000.0 -> "${String.format("%.0f", tomans / 1_000_000_000.0)} میلیارد ت"
            else -> "${intFormat.format((tomans / 1_000_000.0).toLong())} میلیون ت"
        }
    }
}
