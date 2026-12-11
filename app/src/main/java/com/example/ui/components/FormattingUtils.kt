package com.example.ui.components

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

object TseFormatter {
    private val usSymbols = DecimalFormatSymbols(Locale.US)
    private val intFormat = DecimalFormat("#,###", usSymbols)
    private val decFormat = DecimalFormat("#,##0.00", usSymbols)

    fun toPersianDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '0'..'9' -> sb.append(('۰'.code + (ch.code - '0'.code)).toChar())
                ',' -> sb.append('٬')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun price(value: Long): String = toPersianDigits(intFormat.format(value))

    fun price(value: Double): String = toPersianDigits(intFormat.format(value.toLong()))

    fun decimal(value: Double, decimals: Int = 2): String = toPersianDigits(
        if (decimals == 1) String.format(Locale.US, "%.1f", value) else decFormat.format(value)
    )

    fun percent(value: Double): String {
        val sign = if (value > 0) "+" else ""
        return toPersianDigits("$sign${String.format(Locale.US, "%.2f", value)}٪")
    }

    fun volumeShort(volume: Long): String {
        val v = abs(volume.toDouble())
        val raw = when {
            v >= 1_000_000_000.0 -> "${String.format(Locale.US, "%.2f", volume / 1_000_000_000.0)} B"
            v >= 1_000_000.0 -> "${String.format(Locale.US, "%.1f", volume / 1_000_000.0)} M"
            v >= 1_000.0 -> "${String.format(Locale.US, "%.1f", volume / 1_000.0)} K"
            else -> volume.toString()
        }
        return toPersianDigits(raw)
    }

    fun rialToTomansCompact(rial: Long): String {
        val tomans = rial / 10.0
        val absT = abs(tomans)
        val sign = if (tomans < 0) "-" else if (tomans > 0) "+" else ""
        val raw = when {
            absT >= 1_000_000_000_000.0 -> "$sign${String.format(Locale.US, "%.2f", absT / 1_000_000_000_000.0)} همت"
            absT >= 1_000_000_000.0 -> "$sign${String.format(Locale.US, "%.1f", absT / 1_000_000_000.0)} م.ت"
            absT >= 1_000_000.0 -> "$sign${String.format(Locale.US, "%.0f", absT / 1_000_000.0)} م"
            else -> "$sign${intFormat.format(absT.toLong())} ت"
        }
        return toPersianDigits(raw)
    }

    fun marketValueCompact(rial: Long): String {
        val tomans = rial / 10.0
        val raw = when {
            tomans >= 1_000_000_000_000.0 -> "${String.format(Locale.US, "%.1f", tomans / 1_000_000_000_000.0)} همت"
            tomans >= 1_000_000_000.0 -> "${String.format(Locale.US, "%.0f", tomans / 1_000_000_000.0)} میلیارد ت"
            else -> "${intFormat.format((tomans / 1_000_000.0).toLong())} میلیون ت"
        }
        return toPersianDigits(raw)
    }
}
