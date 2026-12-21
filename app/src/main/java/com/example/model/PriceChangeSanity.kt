package com.example.model

import kotlin.math.abs
import kotlin.math.roundToLong

data class PriceChangeValidation(
    val lastChangePct: Double,
    val closingChangePct: Double,
    val rawLastChangePct: Double,
    val isReliable: Boolean,
    val isReopeningMove: Boolean,
    val statusNote: String? = null
)

/**
 * Guards all TSETMC percentage calculations against corrupted/placeholder yesterdayPrice values
 * (e.g., py = 1 Rial on nominal/unopened/error rows), feed mismatches, and extreme unadjusted splits
 * that previously surfaced as "+500,000%" gains in MarketPulse and Top Gainers.
 */
object PriceChangeSanity {

    fun maxPlausibleDailyPct(board: MarketBoard): Double = when (board) {
        MarketBoard.OPTIONS -> 500.0
        MarketBoard.OTHER -> 180.0
        MarketBoard.PAYEH,
        MarketBoard.BOURSE,
        MarketBoard.FARABOURSE,
        MarketBoard.ETF,
        MarketBoard.COMMODITY_ENERGY -> 100.0
    }

    /**
     * When a feed sends a static allowed price band [minAllowedPrice..maxAllowedPrice] that tightly
     * brackets the traded price, the true previous closing price must sit near its midpoint.
     * Returns a repaired yesterday price if rawYesterday is clearly corrupted (e.g., 1, 10, or >2x off),
     * otherwise returns rawYesterday unchanged.
     */
    fun repairYesterdayPriceIfCorrupted(
        rawYesterday: Long,
        lastPrice: Long,
        closingPrice: Long,
        minAllowedPrice: Long,
        maxAllowedPrice: Long,
        board: MarketBoard
    ): Long {
        if (board == MarketBoard.OPTIONS) {
            return rawYesterday.coerceAtLeast(0L)
        }
        val refPrice = when {
            closingPrice > 0L -> closingPrice
            lastPrice > 0L -> lastPrice
            else -> 0L
        }
        if (minAllowedPrice > 0L && maxAllowedPrice > minAllowedPrice) {
            val midpoint = ((minAllowedPrice.toDouble() + maxAllowedPrice.toDouble()) / 2.0).roundToLong()
            val bandRatio = maxAllowedPrice.toDouble() / minAllowedPrice.toDouble()
            val refWithinBand = refPrice in (minAllowedPrice * 0.70).roundToLong()..(maxAllowedPrice * 1.30).roundToLong()
            val yesterdayCorrupted = rawYesterday <= 0L ||
                (rawYesterday < 10L && midpoint >= 50L) ||
                (rawYesterday < (minAllowedPrice * 0.50).roundToLong() && bandRatio <= 2.2) ||
                (rawYesterday > (maxAllowedPrice * 1.50).roundToLong() && bandRatio <= 2.2)
            if (yesterdayCorrupted && refWithinBand && midpoint > 0L) {
                return midpoint
            }
        }
        return rawYesterday.coerceAtLeast(0L)
    }

    fun isReliablePair(
        price: Long,
        yesterdayPrice: Long,
        board: MarketBoard,
        minAllowedPrice: Long = 0L,
        maxAllowedPrice: Long = 0L
    ): Boolean {
        if (price <= 0L || yesterdayPrice <= 0L) return true
        // Tiny nominal placeholder yesterday price against a normal traded price (e.g., py=1, pl=10,000)
        if (yesterdayPrice < 10L && price >= 100L) return false
        if (yesterdayPrice < 50L && price >= 1_000L && board != MarketBoard.OPTIONS) return false

        val pct = ((price - yesterdayPrice).toDouble() / yesterdayPrice.toDouble()) * 100.0
        if (!pct.isFinite()) return false

        val maxAllowedPct = maxPlausibleDailyPct(board)
        if (abs(pct) > maxAllowedPct) return false

        // Cross-check against static threshold band when available on non-options
        if (board != MarketBoard.OPTIONS && minAllowedPrice > 0L && maxAllowedPrice > minAllowedPrice) {
            val bandRatio = maxAllowedPrice.toDouble() / minAllowedPrice.toDouble()
            val priceInBand = price in (minAllowedPrice * 0.75).roundToLong()..(maxAllowedPrice * 1.25).roundToLong()
            if (bandRatio <= 1.55 && priceInBand) {
                if (yesterdayPrice < (minAllowedPrice * 0.55).roundToLong() ||
                    yesterdayPrice > (maxAllowedPrice * 1.55).roundToLong()
                ) {
                    return false
                }
            }
        }
        return true
    }

    fun validate(
        lastPrice: Long,
        closingPrice: Long,
        yesterdayPrice: Long,
        board: MarketBoard,
        minAllowedPrice: Long = 0L,
        maxAllowedPrice: Long = 0L
    ): PriceChangeValidation {
        if (yesterdayPrice <= 0L) {
            return PriceChangeValidation(
                lastChangePct = 0.0,
                closingChangePct = 0.0,
                rawLastChangePct = 0.0,
                isReliable = true,
                isReopeningMove = false
            )
        }
        val rawLast = if (lastPrice > 0L) ((lastPrice - yesterdayPrice).toDouble() / yesterdayPrice.toDouble()) * 100.0 else 0.0
        val rawClose = if (closingPrice > 0L) ((closingPrice - yesterdayPrice).toDouble() / yesterdayPrice.toDouble()) * 100.0 else 0.0

        val lastOk = isReliablePair(lastPrice, yesterdayPrice, board, minAllowedPrice, maxAllowedPrice)
        val closeOk = isReliablePair(closingPrice, yesterdayPrice, board, minAllowedPrice, maxAllowedPrice)

        val isReliable = lastOk && closeOk
        val safeLast = if (lastOk && rawLast.isFinite()) rawLast else 0.0
        val safeClose = if (closeOk && rawClose.isFinite()) rawClose else 0.0
        val isReopening = isReliable &&
            board != MarketBoard.OPTIONS &&
            (abs(safeLast) >= 15.0 || abs(safeClose) >= 15.0)

        val note = when {
            !isReliable -> "قیمت پایانی دیروز نامعتبر است (احتمال خطای فید یا تعدیل)"
            isReopening -> "نوسان بازگشایی / بدون محدودیت دامنه"
            else -> null
        }

        return PriceChangeValidation(
            lastChangePct = safeLast,
            closingChangePct = safeClose,
            rawLastChangePct = if (rawLast.isFinite()) rawLast else 0.0,
            isReliable = isReliable,
            isReopeningMove = isReopening,
            statusNote = note
        )
    }

    fun safeLastChangePct(
        lastPrice: Long,
        yesterdayPrice: Long,
        board: MarketBoard,
        minAllowedPrice: Long = 0L,
        maxAllowedPrice: Long = 0L
    ): Double {
        if (lastPrice <= 0L || yesterdayPrice <= 0L) return 0.0
        if (!isReliablePair(lastPrice, yesterdayPrice, board, minAllowedPrice, maxAllowedPrice)) return 0.0
        val pct = ((lastPrice - yesterdayPrice).toDouble() / yesterdayPrice.toDouble()) * 100.0
        return if (pct.isFinite()) pct else 0.0
    }

    fun safeClosingChangePct(
        closingPrice: Long,
        yesterdayPrice: Long,
        board: MarketBoard,
        minAllowedPrice: Long = 0L,
        maxAllowedPrice: Long = 0L
    ): Double {
        if (closingPrice <= 0L || yesterdayPrice <= 0L) return 0.0
        if (!isReliablePair(closingPrice, yesterdayPrice, board, minAllowedPrice, maxAllowedPrice)) return 0.0
        val pct = ((closingPrice - yesterdayPrice).toDouble() / yesterdayPrice.toDouble()) * 100.0
        return if (pct.isFinite()) pct else 0.0
    }
}
