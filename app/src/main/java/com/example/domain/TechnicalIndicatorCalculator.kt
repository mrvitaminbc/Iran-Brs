package com.example.domain

import com.example.model.BacktestSummary
import com.example.model.DailyCandle
import com.example.model.DivergenceKind
import com.example.model.DivergenceSignal
import com.example.model.FibonacciLevel
import com.example.model.FibonacciLevelsResult
import com.example.model.RelativeStrengthSeries
import com.example.model.ShareChangeEvent
import com.example.model.TechnicalIndicators
import com.example.model.VolumeProfileBin
import com.example.model.VolumeProfileResult
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToLong
import kotlin.math.sqrt

data class ChartIndicatorOverlays(
    val ema9: List<Double?>,
    val ema20: List<Double?>,
    val bbUpper: List<Double?>,
    val bbLower: List<Double?>,
    val rsi14: List<Double?>,
    val macdLine: List<Double?>,
    val macdSignal: List<Double?>,
    val macdHist: List<Double?>,
    val senkouSpanA: List<Double?> = emptyList(),
    val senkouSpanB: List<Double?> = emptyList(),
    val chikou: List<Double?> = emptyList(),
    val sma20: List<Double?> = emptyList(),
    val ema12: List<Double?> = emptyList(),
    val ema26: List<Double?> = emptyList()
)

object TechnicalIndicatorCalculator {

    fun computeFibonacciLevels(
        candles: List<DailyCandle>,
        lookback: Int = 60
    ): FibonacciLevelsResult? {
        if (candles.size < 10) return null
        val startOffset = (candles.size - lookback).coerceAtLeast(0)
        val window = candles.subList(startOffset, candles.size)

        var minIdxLocal = 0
        var maxIdxLocal = 0
        window.forEachIndexed { idx, c ->
            if (c.low < window[minIdxLocal].low) minIdxLocal = idx
            if (c.high > window[maxIdxLocal].high) maxIdxLocal = idx
        }
        val lowPrice = window[minIdxLocal].low
        val highPrice = window[maxIdxLocal].high
        val span = highPrice - lowPrice
        if (span <= 0.0) return null

        val isUptrend = minIdxLocal < maxIdxLocal
        val ratios = listOf(0.0, 0.236, 0.382, 0.5, 0.618, 0.786, 1.0, 1.618)
        val levels = ratios.map { r ->
            val price = if (isUptrend) {
                if (r <= 1.0) highPrice - span * r else highPrice + span * (r - 1.0)
            } else {
                if (r <= 1.0) lowPrice + span * r else lowPrice - span * (r - 1.0)
            }.coerceAtLeast(1.0)
            FibonacciLevel(
                ratio = r,
                label = "${String.format("%.1f", r * 100)}٪",
                price = price,
                isExtension = r > 1.0
            )
        }
        return FibonacciLevelsResult(
            swingLowPrice = lowPrice,
            swingHighPrice = highPrice,
            swingLowIndex = startOffset + minIdxLocal,
            swingHighIndex = startOffset + maxIdxLocal,
            isUptrendSwing = isUptrend,
            levels = levels
        )
    }

    fun detectDivergences(
        candles: List<DailyCandle>,
        lookback: Int = 55
    ): List<DivergenceSignal> {
        if (candles.size < 30) return emptyList()
        val closes = candles.map { it.close }
        val highs = candles.map { it.high }
        val lows = candles.map { it.low }
        val rsiSeries = computeRsiSeries(closes, 14)
        val (_, _, macdHistSeries) = computeMacdSeries(closes)

        val startIdx = max(26, candles.size - lookback)
        val pivotLows = mutableListOf<Int>()
        val pivotHighs = mutableListOf<Int>()
        for (i in (startIdx + 2)..(candles.lastIndex - 2)) {
            val isLow = lows[i] <= lows[i - 1] && lows[i] <= lows[i - 2] &&
                lows[i] <= lows[i + 1] && lows[i] <= lows[i + 2]
            if (isLow) pivotLows.add(i)

            val isHigh = highs[i] >= highs[i - 1] && highs[i] >= highs[i - 2] &&
                highs[i] >= highs[i + 1] && highs[i] >= highs[i + 2]
            if (isHigh) pivotHighs.add(i)
        }

        val signals = mutableListOf<DivergenceSignal>()

        if (pivotLows.size >= 2) {
            val p1 = pivotLows[pivotLows.size - 2]
            val p2 = pivotLows.last()
            if (p2 - p1 >= 4) {
                val r1 = rsiSeries.getOrNull(p1)
                val r2 = rsiSeries.getOrNull(p2)
                if (lows[p2] < lows[p1] * 0.995 && r1 != null && r2 != null && r2 > r1 + 2.5) {
                    signals.add(
                        DivergenceSignal(
                            kind = DivergenceKind.BULLISH_RSI,
                            startIndex = p1,
                            endIndex = p2,
                            startPrice = lows[p1],
                            endPrice = lows[p2],
                            indicatorLabel = "RSI: ${String.format("%.1f", r1)} → ${String.format("%.1f", r2)}"
                        )
                    )
                }
                val m1 = macdHistSeries.getOrNull(p1)
                val m2 = macdHistSeries.getOrNull(p2)
                if (lows[p2] < lows[p1] * 0.995 && m1 != null && m2 != null && m2 > m1) {
                    signals.add(
                        DivergenceSignal(
                            kind = DivergenceKind.BULLISH_MACD,
                            startIndex = p1,
                            endIndex = p2,
                            startPrice = lows[p1],
                            endPrice = lows[p2],
                            indicatorLabel = "MACD Hist صعودی در کف پایین‌تر"
                        )
                    )
                }
            }
        }

        if (pivotHighs.size >= 2) {
            val p1 = pivotHighs[pivotHighs.size - 2]
            val p2 = pivotHighs.last()
            if (p2 - p1 >= 4) {
                val r1 = rsiSeries.getOrNull(p1)
                val r2 = rsiSeries.getOrNull(p2)
                if (highs[p2] > highs[p1] * 1.005 && r1 != null && r2 != null && r2 < r1 - 2.5) {
                    signals.add(
                        DivergenceSignal(
                            kind = DivergenceKind.BEARISH_RSI,
                            startIndex = p1,
                            endIndex = p2,
                            startPrice = highs[p1],
                            endPrice = highs[p2],
                            indicatorLabel = "RSI: ${String.format("%.1f", r1)} → ${String.format("%.1f", r2)}"
                        )
                    )
                }
                val m1 = macdHistSeries.getOrNull(p1)
                val m2 = macdHistSeries.getOrNull(p2)
                if (highs[p2] > highs[p1] * 1.005 && m1 != null && m2 != null && m2 < m1) {
                    signals.add(
                        DivergenceSignal(
                            kind = DivergenceKind.BEARISH_MACD,
                            startIndex = p1,
                            endIndex = p2,
                            startPrice = highs[p1],
                            endPrice = highs[p2],
                            indicatorLabel = "MACD Hist نزولی در سقف بالاتر"
                        )
                    )
                }
            }
        }

        return signals
    }

    fun adjustCandles(
        candles: List<DailyCandle>,
        shareChanges: List<ShareChangeEvent>
    ): Pair<List<DailyCandle>, Int> {
        if (candles.isEmpty() || shareChanges.isEmpty()) return candles to 0
        val sortedCandles = candles.sortedBy { it.dateInt }
        val sortedEvents = shareChanges
            .filter { it.ratio > 0.01 && it.ratio < 0.99 }
            .sortedBy { it.dateInt }
        if (sortedEvents.isEmpty()) return sortedCandles to 0

        var appliedCount = 0
        val adjusted = sortedCandles.map { candle ->
            var factor = 1.0
            for (ev in sortedEvents) {
                if (candle.dateInt in 1 until ev.dateInt) {
                    factor *= ev.ratio
                }
            }
            if (factor < 0.999) {
                candle.copy(
                    open = (candle.open * factor).coerceAtLeast(1.0),
                    high = (candle.high * factor).coerceAtLeast(1.0),
                    low = (candle.low * factor).coerceAtLeast(1.0),
                    close = (candle.close * factor).coerceAtLeast(1.0),
                    last = (candle.last * factor).coerceAtLeast(1.0),
                    volume = (candle.volume / factor).roundToLong().coerceAtLeast(0L)
                )
            } else candle
        }
        val minDate = sortedCandles.first().dateInt
        val maxDate = sortedCandles.last().dateInt
        appliedCount = sortedEvents.count { it.dateInt in minDate..maxDate }
        return adjusted to appliedCount
    }

    private const val TSE_ROUND_TRIP_COMMISSION_PCT = 1.25

    fun runWalkForwardBacktest(candles: List<DailyCandle>): BacktestSummary? {
        if (candles.size < 40) return null
        val closes = candles.map { it.close }
        val highs = candles.map { it.high }
        val lows = candles.map { it.low }
        val volumes = candles.map { it.volume.toDouble() }

        val ema9 = computeEmaSeries(closes, 9)
        val ema20 = computeEmaSeries(closes, 20)
        val rsi = computeRsiSeries(closes, 14)
        val (macd, sig, _) = computeMacdSeries(closes)

        fun isSellQueueLocked(barIdx: Int): Boolean {
            if (barIdx !in 1 until candles.size) return false
            val rangePct = if (closes[barIdx] > 0.0) ((highs[barIdx] - lows[barIdx]) / closes[barIdx]) * 100.0 else 0.0
            val dayRetPct = if (closes[barIdx - 1] > 0.0) ((closes[barIdx] - closes[barIdx - 1]) / closes[barIdx - 1]) * 100.0 else 0.0
            return rangePct < 0.35 && dayRetPct <= -3.5
        }

        var totalTrades = 0
        var winningTrades = 0
        var returnSum = 0.0
        var maxDrawdown = 0.0
        var idx = 27
        while (idx <= candles.size - 6) {
            val r = rsi[idx] ?: 50.0
            val m = macd[idx] ?: 0.0
            val s = sig[idx] ?: 0.0
            val avgVol20 = volumes.subList((idx - 20).coerceAtLeast(0), idx).average().coerceAtLeast(1.0)
            val isEntry = ema9[idx] > ema20[idx] && m > s && r in 40.0..68.0 && volumes[idx] >= avgVol20 * 1.1
            if (isEntry && closes[idx] > 0.0) {
                val entryPrice = closes[idx]
                var exitBar = idx + 5
                var grossRetPct = ((closes[exitBar] - entryPrice) / entryPrice) * 100.0
                var worstIntraPct = 0.0
                for (step in 1..5) {
                    val barIdx = idx + step
                    val lowRet = ((lows[barIdx] - entryPrice) / entryPrice) * 100.0
                    val highRet = ((highs[barIdx] - entryPrice) / entryPrice) * 100.0
                    if (lowRet < worstIntraPct) worstIntraPct = lowRet
                    val lockedSell = isSellQueueLocked(barIdx)
                    if (lowRet <= -4.0 && !lockedSell) {
                        grossRetPct = -4.0
                        exitBar = barIdx
                        break
                    }
                    if (highRet >= 6.5) {
                        grossRetPct = 6.5
                        exitBar = barIdx
                        break
                    }
                }
                // If scheduled exit bar is locked in a sell queue, slip exit to first unlocked bar (up to 3 extra sessions)
                var slipIdx = exitBar
                while (isSellQueueLocked(slipIdx) && slipIdx + 1 < candles.size && slipIdx - exitBar < 3) {
                    slipIdx++
                    val slipLow = ((lows[slipIdx] - entryPrice) / entryPrice) * 100.0
                    if (slipLow < worstIntraPct) worstIntraPct = slipLow
                    grossRetPct = ((closes[slipIdx] - entryPrice) / entryPrice) * 100.0
                }
                val netRetPct = grossRetPct - TSE_ROUND_TRIP_COMMISSION_PCT
                val netWorstPct = worstIntraPct - TSE_ROUND_TRIP_COMMISSION_PCT
                totalTrades++
                if (netRetPct > 0.0) winningTrades++
                returnSum += netRetPct
                if (netWorstPct < maxDrawdown) maxDrawdown = netWorstPct
                idx = slipIdx + 1 // non-overlapping swing window after actual exit
            } else {
                idx++
            }
        }
        if (totalTrades == 0) return BacktestSummary(candles.size, 0, 0, 0.0, 0.0, 0.0)
        return BacktestSummary(
            evaluatedDays = candles.size,
            totalTrades = totalTrades,
            winningTrades = winningTrades,
            winRatePct = (winningTrades.toDouble() / totalTrades) * 100.0,
            avgReturnPct = returnSum / totalTrades,
            maxDrawdownPct = abs(maxDrawdown)
        )
    }

    fun calculateIndicators(candles: List<DailyCandle>): TechnicalIndicators {
        if (candles.isEmpty()) {
            return TechnicalIndicators(
                rsi14 = 50.0, macdLine = 0.0, macdSignal = 0.0, macdHistogram = 0.0,
                ema9 = 0.0, ema20 = 0.0, ema50 = 0.0, sma20 = 0.0,
                bollingerUpper = 0.0, bollingerMiddle = 0.0, bollingerLower = 0.0,
                bollingerBandwidthPct = 0.0, stochK = 50.0, stochD = 50.0,
                atr14 = 0.0, adx14 = 20.0, mfi14 = 50.0, obvTrendRising = false,
                tenkanSen = 0.0, kijunSen = 0.0,
                pivotPoint = 0.0, support1 = 0.0, support2 = 0.0,
                resistance1 = 0.0, resistance2 = 0.0,
                avgVolume20 = 0.0, volumeRatio20 = 1.0
            )
        }

        val closes = candles.map { it.close }
        val highs = candles.map { it.high }
        val lows = candles.map { it.low }
        val volumes = candles.map { it.volume.toDouble() }

        val rsiSeries = computeRsiSeries(closes, 14)
        val rsi14 = rsiSeries.lastOrNull { it != null } ?: 50.0

        val ema9Series = computeEmaSeries(closes, 9)
        val ema20Series = computeEmaSeries(closes, 20)
        val ema50Series = computeEmaSeries(closes, 50)
        val ema9 = ema9Series.lastOrNull() ?: closes.last()
        val ema20 = ema20Series.lastOrNull() ?: closes.last()
        val ema50 = ema50Series.lastOrNull() ?: closes.last()

        val (macdLineArr, macdSigArr, macdHistArr) = computeMacdSeries(closes)
        val macdLine = macdLineArr.lastOrNull { it != null } ?: 0.0
        val macdSignal = macdSigArr.lastOrNull { it != null } ?: 0.0
        val macdHist = macdHistArr.lastOrNull { it != null } ?: 0.0

        val sma20 = closes.takeLast(20).average()
        val std20 = stdDev(closes.takeLast(20), sma20)
        val bbUpper = sma20 + 2.0 * std20
        val bbLower = (sma20 - 2.0 * std20).coerceAtLeast(0.0)
        val bbBandwidthPct = if (sma20 > 0) ((bbUpper - bbLower) / sma20) * 100.0 else 0.0

        val (stochK, stochD) = computeStochastic(highs, lows, closes, 14, 3)
        val atr14 = computeAtr(highs, lows, closes, 14)
        val adx14 = computeAdx(highs, lows, closes, 14)
        val mfi14 = computeMfi(highs, lows, closes, volumes, 14)
        val obvRising = isObvRising(closes, volumes)

        val tenkan = midPoint(highs.takeLast(9), lows.takeLast(9))
        val kijun = midPoint(highs.takeLast(26), lows.takeLast(26))
        val ichi = computeIchimokuSeries(candles)
        val senkouA = ichi.first.lastOrNull { it != null } ?: ((tenkan + kijun) / 2.0)
        val senkouB = ichi.second.lastOrNull { it != null } ?: midPoint(highs.takeLast(52), lows.takeLast(52))
        val chikou = closes.last()
        val vp = computeVolumeProfile(candles)

        val prev = if (candles.size >= 2) candles[candles.lastIndex - 1] else candles.last()
        val pivot = (prev.high + prev.low + prev.close) / 3.0
        val r1 = 2 * pivot - prev.low
        val s1 = 2 * pivot - prev.high
        val r2 = pivot + (prev.high - prev.low)
        val s2 = pivot - (prev.high - prev.low)

        val avgVol20 = volumes.dropLast(1).takeLast(20).let {
            if (it.isNotEmpty()) it.average() else volumes.average()
        }
        val volRatio = if (avgVol20 > 0) volumes.last() / avgVol20 else 1.0

        return TechnicalIndicators(
            rsi14 = rsi14,
            macdLine = macdLine,
            macdSignal = macdSignal,
            macdHistogram = macdHist,
            ema9 = ema9,
            ema20 = ema20,
            ema50 = ema50,
            sma20 = sma20,
            bollingerUpper = bbUpper,
            bollingerMiddle = sma20,
            bollingerLower = bbLower,
            bollingerBandwidthPct = bbBandwidthPct,
            stochK = stochK,
            stochD = stochD,
            atr14 = atr14,
            adx14 = adx14,
            mfi14 = mfi14,
            obvTrendRising = obvRising,
            tenkanSen = tenkan,
            kijunSen = kijun,
            pivotPoint = pivot,
            support1 = s1,
            support2 = s2,
            resistance1 = r1,
            resistance2 = r2,
            avgVolume20 = avgVol20,
            volumeRatio20 = volRatio,
            senkouSpanA = senkouA,
            senkouSpanB = senkouB,
            chikouSpan = chikou,
            pocPrice = vp?.pocPrice ?: 0.0,
            valueAreaLow = vp?.valueAreaLow ?: 0.0,
            valueAreaHigh = vp?.valueAreaHigh ?: 0.0
        )
    }

    fun buildChartOverlays(candles: List<DailyCandle>): ChartIndicatorOverlays {
        if (candles.isEmpty()) {
            return ChartIndicatorOverlays(
                emptyList(), emptyList(), emptyList(), emptyList(),
                emptyList(), emptyList(), emptyList(), emptyList()
            )
        }
        val closes = candles.map { it.close }
        val ema9 = computeEmaSeries(closes, 9).map { it as Double? }
        val ema12 = computeEmaSeries(closes, 12).map { it as Double? }
        val ema20 = computeEmaSeries(closes, 20).map { it as Double? }
        val ema26 = computeEmaSeries(closes, 26).map { it as Double? }
        val sma20 = MutableList<Double?>(closes.size) { null }
        val bbUpper = MutableList<Double?>(closes.size) { null }
        val bbLower = MutableList<Double?>(closes.size) { null }
        for (i in closes.indices) {
            if (i >= 19) {
                val window = closes.subList(i - 19, i + 1)
                val mean = window.average()
                val sd = stdDev(window, mean)
                sma20[i] = mean
                bbUpper[i] = mean + 2.0 * sd
                bbLower[i] = (mean - 2.0 * sd).coerceAtLeast(0.0)
            }
        }
        val rsi14 = computeRsiSeries(closes, 14)
        val (macdLine, macdSig, macdHist) = computeMacdSeries(closes)
        val (senkouA, senkouB, chikou) = computeIchimokuSeries(candles)
        return ChartIndicatorOverlays(
            ema9 = ema9,
            ema20 = ema20,
            bbUpper = bbUpper,
            bbLower = bbLower,
            rsi14 = rsi14,
            macdLine = macdLine,
            macdSignal = macdSig,
            macdHist = macdHist,
            senkouSpanA = senkouA,
            senkouSpanB = senkouB,
            chikou = chikou,
            sma20 = sma20,
            ema12 = ema12,
            ema26 = ema26
        )
    }

    fun computeIchimokuSeries(candles: List<DailyCandle>): Triple<List<Double?>, List<Double?>, List<Double?>> {
        val n = candles.size
        if (n == 0) return Triple(emptyList(), emptyList(), emptyList())
        val highs = candles.map { it.high }
        val lows = candles.map { it.low }
        val rawSpanA = MutableList<Double?>(n) { null }
        val rawSpanB = MutableList<Double?>(n) { null }
        for (i in candles.indices) {
            if (i >= 8) {
                val t = midPoint(highs.subList(i - 8, i + 1), lows.subList(i - 8, i + 1))
                val k = if (i >= 25) midPoint(highs.subList(i - 25, i + 1), lows.subList(i - 25, i + 1))
                else midPoint(highs.subList(0, i + 1), lows.subList(0, i + 1))
                rawSpanA[i] = (t + k) / 2.0
            }
            if (i >= 25) {
                val bStart = (i - 51).coerceAtLeast(0)
                rawSpanB[i] = midPoint(highs.subList(bStart, i + 1), lows.subList(bStart, i + 1))
            }
        }
        // Displace Senkou A & B forward 26 bars so candle[i] sits under its active Kumo cloud
        val displacedA = MutableList<Double?>(n) { null }
        val displacedB = MutableList<Double?>(n) { null }
        val chikou = MutableList<Double?>(n) { null }
        for (i in candles.indices) {
            val src = i - 26
            if (src >= 0) {
                displacedA[i] = rawSpanA[src]
                displacedB[i] = rawSpanB[src]
            } else if (i >= 25) {
                displacedA[i] = rawSpanA[i]
                displacedB[i] = rawSpanB[i]
            }
            if (i + 26 < n) {
                chikou[i] = candles[i + 26].close
            }
        }
        return Triple(displacedA, displacedB, chikou)
    }

    fun computeVolumeProfile(
        candles: List<DailyCandle>,
        binCount: Int = 24
    ): VolumeProfileResult? {
        val window = candles.takeLast(90)
        if (window.size < 5) return null
        val minLow = window.minOf { it.low }
        val maxHigh = window.maxOf { it.high }
        val span = maxHigh - minLow
        if (span <= 0.0) return null

        val safeBins = binCount.coerceIn(8, 40)
        val step = span / safeBins
        val binVolumes = LongArray(safeBins)

        window.forEach { c ->
            val vol = c.volume.coerceAtLeast(0L)
            if (vol <= 0L) return@forEach
            val tp = (c.high + c.low + c.close * 2.0) / 4.0
            val idxCenter = (((tp - minLow) / span) * safeBins).toInt().coerceIn(0, safeBins - 1)
            val idxLow = (((c.low - minLow) / span) * safeBins).toInt().coerceIn(0, safeBins - 1)
            val idxHigh = (((c.high - minLow) / span) * safeBins).toInt().coerceIn(0, safeBins - 1)
            val touchedCount = (idxHigh - idxLow + 1).coerceAtLeast(1)
            val spreadShare = (vol * 0.45 / touchedCount).toLong()
            val anchorShare = vol - spreadShare * touchedCount
            for (b in idxLow..idxHigh) {
                binVolumes[b] += spreadShare
            }
            binVolumes[idxCenter] += anchorShare
        }

        val maxVol = binVolumes.maxOrNull()?.coerceAtLeast(1L) ?: 1L
        val pocIndex = binVolumes.indices.maxByOrNull { binVolumes[it] } ?: 0
        val pocPrice = minLow + (pocIndex + 0.5) * step

        val totalVol = binVolumes.sum().coerceAtLeast(1L)
        val targetVaVol = (totalVol * 0.70).toLong()
        var accVol = binVolumes[pocIndex]
        var vaLowIdx = pocIndex
        var vaHighIdx = pocIndex
        while (accVol < targetVaVol && (vaLowIdx > 0 || vaHighIdx < safeBins - 1)) {
            val leftVol = if (vaLowIdx > 0) binVolumes[vaLowIdx - 1] else -1L
            val rightVol = if (vaHighIdx < safeBins - 1) binVolumes[vaHighIdx + 1] else -1L
            if (rightVol >= leftVol && vaHighIdx < safeBins - 1) {
                vaHighIdx++
                accVol += binVolumes[vaHighIdx]
            } else if (vaLowIdx > 0) {
                vaLowIdx--
                accVol += binVolumes[vaLowIdx]
            } else break
        }
        val valPrice = minLow + vaLowIdx * step
        val vahPrice = minLow + (vaHighIdx + 1) * step

        val bins = binVolumes.mapIndexed { idx, v ->
            VolumeProfileBin(
                priceMid = minLow + (idx + 0.5) * step,
                totalVolume = v,
                ratioOfMax = (v.toFloat() / maxVol.toFloat()).coerceIn(0f, 1f)
            )
        }
        return VolumeProfileResult(
            pocPrice = pocPrice,
            valueAreaHigh = vahPrice,
            valueAreaLow = valPrice,
            bins = bins
        )
    }

    fun computeRelativeStrengthVsIndex(
        symbolCandles: List<DailyCandle>,
        benchmarkCandles: List<DailyCandle>,
        lookback: Int = 60
    ): RelativeStrengthSeries? {
        if (symbolCandles.size < 10 || benchmarkCandles.size < 10) return null
        val symWindow = symbolCandles.takeLast(lookback)
        val benchByDate = benchmarkCandles.associateBy { it.dateInt }
        val aligned = symWindow.mapNotNull { sc ->
            val bc = benchByDate[sc.dateInt]
            if (bc != null && bc.close > 0.0 && sc.close > 0.0) sc to bc else null
        }
        val pairs = if (aligned.size >= 10) {
            aligned
        } else {
            val count = minOf(symWindow.size, benchmarkCandles.size)
            val sSub = symWindow.takeLast(count)
            val bSub = benchmarkCandles.takeLast(count)
            sSub.zip(bSub).filter { it.first.close > 0.0 && it.second.close > 0.0 }
        }
        if (pairs.size < 10) return null

        val baseSym = pairs.first().first.close
        val baseBench = pairs.first().second.close
        if (baseSym <= 0.0 || baseBench <= 0.0) return null

        val ratioPoints = pairs.map { (s, b) ->
            val sNorm = s.close / baseSym
            val bNorm = b.close / baseBench
            if (bNorm > 0.0) (sNorm / bNorm) * 100.0 else 100.0
        }
        val dateLabels = pairs.map { it.first.dateLabel }
        val symRetPct = ((pairs.last().first.close - baseSym) / baseSym) * 100.0
        val benchRetPct = ((pairs.last().second.close - baseBench) / baseBench) * 100.0
        val delta = symRetPct - benchRetPct
        val outperforming = delta >= 0.0
        val label = if (outperforming) {
            "قدرت نسبی برتر از شاخص (+${String.format("%.1f", delta)}٪ آلفا)"
        } else {
            "عقب‌ماندگی نسبت به شاخص (${String.format("%.1f", delta)}٪)"
        }
        return RelativeStrengthSeries(
            ratioPoints = ratioPoints,
            dateLabels = dateLabels,
            rsReturnDeltaPct = delta,
            isOutperforming = outperforming,
            labelFa = label
        )
    }

    private fun computeEmaSeries(values: List<Double>, period: Int): List<Double> {
        if (values.isEmpty()) return emptyList()
        val k = 2.0 / (period + 1)
        val result = MutableList(values.size) { values[0] }
        for (i in 1 until values.size) {
            result[i] = values[i] * k + result[i - 1] * (1.0 - k)
        }
        return result
    }

    private fun computeRsiSeries(closes: List<Double>, period: Int): List<Double?> {
        val result = MutableList<Double?>(closes.size) { null }
        if (closes.size <= period) return result

        var avgGain = 0.0
        var avgLoss = 0.0
        for (i in 1..period) {
            val diff = closes[i] - closes[i - 1]
            if (diff >= 0) avgGain += diff else avgLoss += -diff
        }
        avgGain /= period
        avgLoss /= period
        result[period] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))

        for (i in (period + 1) until closes.size) {
            val diff = closes[i] - closes[i - 1]
            val gain = if (diff > 0) diff else 0.0
            val loss = if (diff < 0) -diff else 0.0
            avgGain = (avgGain * (period - 1) + gain) / period
            avgLoss = (avgLoss * (period - 1) + loss) / period
            result[i] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))
        }
        return result
    }

    private fun computeMacdSeries(closes: List<Double>): Triple<List<Double?>, List<Double?>, List<Double?>> {
        if (closes.size < 26) {
            val nulls = List<Double?>(closes.size) { null }
            return Triple(nulls, nulls, nulls)
        }
        val ema12 = computeEmaSeries(closes, 12)
        val ema26 = computeEmaSeries(closes, 26)
        val macd = closes.indices.map { i -> ema12[i] - ema26[i] }
        val signal = computeEmaSeries(macd, 9)
        val hist = closes.indices.map { i -> macd[i] - signal[i] }
        return Triple(macd, signal, hist)
    }

    private fun computeStochastic(
        highs: List<Double>,
        lows: List<Double>,
        closes: List<Double>,
        kPeriod: Int,
        dPeriod: Int
    ): Pair<Double, Double> {
        if (closes.size < kPeriod) return 50.0 to 50.0
        val kList = mutableListOf<Double>()
        for (i in (kPeriod - 1) until closes.size) {
            val hh = highs.subList(i - kPeriod + 1, i + 1).maxOrNull() ?: closes[i]
            val ll = lows.subList(i - kPeriod + 1, i + 1).minOrNull() ?: closes[i]
            val k = if (hh > ll) ((closes[i] - ll) / (hh - ll)) * 100.0 else 50.0
            kList.add(k)
        }
        val stochK = kList.lastOrNull() ?: 50.0
        val stochD = kList.takeLast(dPeriod).average()
        return stochK to stochD
    }

    private fun computeAtr(highs: List<Double>, lows: List<Double>, closes: List<Double>, period: Int): Double {
        if (closes.size < 2) return 0.0
        val trs = mutableListOf<Double>()
        for (i in 1 until closes.size) {
            val tr = max(
                highs[i] - lows[i],
                max(abs(highs[i] - closes[i - 1]), abs(lows[i] - closes[i - 1]))
            )
            trs.add(tr)
        }
        return trs.takeLast(period).average()
    }

    private fun computeAdx(highs: List<Double>, lows: List<Double>, closes: List<Double>, period: Int): Double {
        if (closes.size < period + 2) return 20.0
        var sumPlusDm = 0.0
        var sumMinusDm = 0.0
        var sumTr = 0.0
        val start = (closes.size - period).coerceAtLeast(1)
        for (i in start until closes.size) {
            val upMove = highs[i] - highs[i - 1]
            val downMove = lows[i - 1] - lows[i]
            if (upMove > downMove && upMove > 0) sumPlusDm += upMove
            if (downMove > upMove && downMove > 0) sumMinusDm += downMove
            sumTr += max(highs[i] - lows[i], max(abs(highs[i] - closes[i - 1]), abs(lows[i] - closes[i - 1])))
        }
        if (sumTr <= 0.0) return 20.0
        val plusDi = (sumPlusDm / sumTr) * 100.0
        val minusDi = (sumMinusDm / sumTr) * 100.0
        val sumDi = plusDi + minusDi
        return if (sumDi > 0.0) (abs(plusDi - minusDi) / sumDi) * 100.0 else 20.0
    }

    private fun computeMfi(
        highs: List<Double>,
        lows: List<Double>,
        closes: List<Double>,
        volumes: List<Double>,
        period: Int
    ): Double {
        if (closes.size <= period) return 50.0
        var posFlow = 0.0
        var negFlow = 0.0
        val start = closes.size - period
        for (i in start until closes.size) {
            val tpCurr = (highs[i] + lows[i] + closes[i]) / 3.0
            val tpPrev = (highs[i - 1] + lows[i - 1] + closes[i - 1]) / 3.0
            val rawFlow = tpCurr * volumes[i]
            if (tpCurr >= tpPrev) posFlow += rawFlow else negFlow += rawFlow
        }
        if (negFlow == 0.0) return 100.0
        val ratio = posFlow / negFlow
        return 100.0 - (100.0 / (1.0 + ratio))
    }

    private fun isObvRising(closes: List<Double>, volumes: List<Double>): Boolean {
        if (closes.size < 10) return false
        var obv = 0.0
        val obvList = mutableListOf(0.0)
        for (i in 1 until closes.size) {
            obv += when {
                closes[i] > closes[i - 1] -> volumes[i]
                closes[i] < closes[i - 1] -> -volumes[i]
                else -> 0.0
            }
            obvList.add(obv)
        }
        val recent = obvList.takeLast(5).average()
        val prev = obvList.dropLast(5).takeLast(5).average()
        return recent > prev
    }

    private fun midPoint(highs: List<Double>, lows: List<Double>): Double {
        val hh = highs.maxOrNull() ?: return 0.0
        val ll = lows.minOrNull() ?: return 0.0
        return (hh + ll) / 2.0
    }

    private fun stdDev(values: List<Double>, mean: Double): Double {
        if (values.isEmpty()) return 0.0
        val variance = values.sumOf { (it - mean) * (it - mean) } / values.size
        return sqrt(variance)
    }
}
