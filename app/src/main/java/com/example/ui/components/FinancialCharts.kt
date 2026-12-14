package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.ChartIndicatorOverlays
import com.example.model.DailyCandle
import com.example.model.DivergenceSignal
import com.example.model.FibonacciLevelsResult
import com.example.model.IntradayFlowPoint
import com.example.model.OrderBookLevel
import com.example.model.RelativeStrengthSeries
import com.example.model.SignalAssessment
import com.example.model.VolumeProfileResult
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.VazirmatnFamily
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun SparklineChart(
    points: List<Double>,
    isPositive: Boolean,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val strokeColor = if (isPositive) fin.bullish else fin.bearish

    Canvas(modifier = modifier) {
        if (points.size < 2) return@Canvas
        val minVal = points.minOrNull() ?: 0.0
        val maxVal = points.maxOrNull() ?: 1.0
        val span = (maxVal - minVal).takeIf { it > 0 } ?: 1.0

        val path = Path()
        val fillPath = Path()
        val stepX = size.width / (points.size - 1).coerceAtLeast(1)

        points.forEachIndexed { idx, value ->
            val x = idx * stepX
            val normalizedY = ((value - minVal) / span).toFloat()
            val y = size.height - (normalizedY * size.height * 0.85f) - size.height * 0.08f
            if (idx == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(strokeColor.copy(alpha = 0.28f), Color.Transparent)
            )
        )
        drawPath(
            path = path,
            color = strokeColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun ConfluenceGauge(
    score: Int,
    label: String,
    accentColor: Color,
    sizeDp: Dp = 74.dp,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = (score.coerceIn(0, 100) / 100f),
        animationSpec = tween(durationMillis = 650),
        label = "gauge_anim"
    )
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(sizeDp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 6.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = accentColor,
                startAngle = 140f,
                sweepAngle = 260f * animatedProgress,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = TseFormatter.toPersianDigits(score.toString()),
                fontFamily = VazirmatnFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                lineHeight = 24.sp,
                color = accentColor,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 9.sp,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractiveCandlestickChart(
    candles: List<DailyCandle>,
    overlays: ChartIndicatorOverlays,
    showEma: Boolean,
    showBollinger: Boolean,
    showFibonacci: Boolean = false,
    fibResult: com.example.model.FibonacciLevelsResult? = null,
    divergences: List<com.example.model.DivergenceSignal> = emptyList(),
    showIchimoku: Boolean = false,
    showVolumeProfile: Boolean = false,
    volumeProfile: VolumeProfileResult? = null,
    showTradePlan: Boolean = false,
    signal: SignalAssessment? = null,
    visibleCount: Int = 60,
    windowEndOffsetFromLast: Int = 0,
    selectedLocalIdx: Int? = null,
    onSelectLocalIdx: ((Int) -> Unit)? = null,
    onZoomChange: ((Int) -> Unit)? = null,
    onPanChange: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val haptic = LocalHapticFeedback.current
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val crosshairColor = ElectricCyan.copy(alpha = 0.7f)
    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLow
    val textMeasurer = androidx.compose.ui.text.rememberTextMeasurer()

    val allCandles = remember(candles) { candles.takeLast(120) }
    val allCandlesStartInFull = (candles.size - allCandles.size).coerceAtLeast(0)
    val clampedVisible = visibleCount.coerceIn(20.coerceAtMost(allCandles.size.coerceAtLeast(1)), allCandles.size.coerceAtLeast(1))
    val maxPanBack = (allCandles.size - clampedVisible).coerceAtLeast(0)
    val clampedPanBack = windowEndOffsetFromLast.coerceIn(0, maxPanBack)
    val localEndExclusive = (allCandles.size - clampedPanBack).coerceIn(clampedVisible, allCandles.size.coerceAtLeast(1))
    val localStart = (localEndExclusive - clampedVisible).coerceAtLeast(0)

    val displayCandles = remember(allCandles, localStart, localEndExclusive) {
        if (allCandles.isEmpty()) emptyList() else allCandles.subList(localStart, localEndExclusive)
    }
    val offsetIdx = allCandlesStartInFull + localStart

    var internalSelectedIdx by remember(displayCandles) {
        mutableIntStateOf((displayCandles.size - 1).coerceAtLeast(0))
    }
    val effectiveSelectedIdx = (selectedLocalIdx ?: internalSelectedIdx)
        .coerceIn(0, (displayCandles.size - 1).coerceAtLeast(0))
    val updateSelectedIdx: (Int) -> Unit = { idx ->
        if (idx != effectiveSelectedIdx) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        internalSelectedIdx = idx
        onSelectLocalIdx?.invoke(idx)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(surfaceBg)
            .border(1.dp, fin.border, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        val active = displayCandles.getOrNull(effectiveSelectedIdx)
        if (active != null) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = TseFormatter.toPersianDigits(active.dateLabel),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = fin.blueAccent
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "باز:${TseFormatter.price(active.open)}  بیش:${TseFormatter.price(active.high)}",
                        fontFamily = VazirmatnFamily,
                        fontSize = 10.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "کم:${TseFormatter.price(active.low)}  پایان:${TseFormatter.price(active.close)}",
                        fontFamily = VazirmatnFamily,
                        fontSize = 10.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (active.close >= active.open) fin.bullish else fin.bearish
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (onZoomChange != null || onPanChange != null) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (onZoomChange != null) {
                    val presets = listOf(30, 60, 90, 120).filter { it <= allCandles.size.coerceAtLeast(30) }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        presets.forEach { presetCount ->
                            val targetCount = presetCount.coerceAtMost(allCandles.size.coerceAtLeast(1))
                            val isSelectedPreset = abs(clampedVisible - targetCount) <= 5
                            ChartToolbarButton(
                                label = "${TseFormatter.toPersianDigits(presetCount.toString())} روز",
                                enabled = true,
                                selected = isSelectedPreset
                            ) {
                                onZoomChange(targetCount)
                            }
                        }
                    }
                } else {
                    Text(
                        text = TseFormatter.toPersianDigits("${displayCandles.size} کندل"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onPanChange != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        ChartToolbarButton("◀", enabled = clampedPanBack < maxPanBack) {
                            onPanChange((clampedPanBack + 12).coerceAtMost(maxPanBack))
                        }
                        if (clampedPanBack > 0) {
                            ChartToolbarButton("امروز", enabled = true, selected = true) {
                                onPanChange(0)
                            }
                        }
                        ChartToolbarButton("▶", enabled = clampedPanBack > 0) {
                            onPanChange((clampedPanBack - 12).coerceAtLeast(0))
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        // Charts always render time Left-to-Right
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(225.dp)
                    .pointerInput(displayCandles) {
                        detectTapGestures { pos ->
                            if (displayCandles.isNotEmpty()) {
                                val idx = ((pos.x / size.width) * displayCandles.size)
                                    .roundToInt()
                                    .coerceIn(0, displayCandles.lastIndex)
                                updateSelectedIdx(idx)
                            }
                        }
                    }
                    .pointerInput(displayCandles) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            if (displayCandles.isNotEmpty()) {
                                val idx = ((change.position.x / size.width) * displayCandles.size)
                                    .roundToInt()
                                    .coerceIn(0, displayCandles.lastIndex)
                                updateSelectedIdx(idx)
                            }
                        }
                    }
            ) {
                if (displayCandles.isEmpty()) return@Canvas

                val priceAreaHeight = size.height * 0.76f
                val volumeTop = size.height * 0.80f
                val volumeHeight = size.height - volumeTop

                var minP = displayCandles.minOf { it.low }
                var maxP = displayCandles.maxOf { it.high }
                if (showBollinger) {
                    for (i in displayCandles.indices) {
                        val gIdx = offsetIdx + i
                        overlays.bbUpper.getOrNull(gIdx)?.let { maxP = max(maxP, it) }
                        overlays.bbLower.getOrNull(gIdx)?.let { minP = min(minP, it) }
                    }
                }
                if (showIchimoku) {
                    for (i in displayCandles.indices) {
                        val gIdx = offsetIdx + i
                        overlays.senkouSpanA.getOrNull(gIdx)?.let { maxP = max(maxP, it); minP = min(minP, it) }
                        overlays.senkouSpanB.getOrNull(gIdx)?.let { maxP = max(maxP, it); minP = min(minP, it) }
                    }
                }
                if (showTradePlan && signal != null) {
                    listOf(signal.entryPrice.toDouble(), signal.stopLoss.toDouble(), signal.target1.toDouble(), signal.target2.toDouble())
                        .filter { it > 0.0 && it in (minP * 0.72)..(maxP * 1.28) }
                        .forEach { p ->
                            maxP = max(maxP, p)
                            minP = min(minP, p)
                        }
                }
                val priceSpan = (maxP - minP).takeIf { it > 0.0 } ?: 1.0
                val maxVol = displayCandles.maxOf { it.volume }.coerceAtLeast(1L).toDouble()

                fun priceToY(p: Double): Float {
                    val norm = ((p - minP) / priceSpan).toFloat()
                    return priceAreaHeight - (norm * (priceAreaHeight - 16f)) - 8f
                }

                // Grid lines
                for (g in 0..3) {
                    val y = (priceAreaHeight / 3f) * g
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                    )
                }

                // Volume Profile histogram anchored to right edge + POC line
                if (showVolumeProfile && volumeProfile != null && volumeProfile.bins.isNotEmpty()) {
                    val vahY = priceToY(volumeProfile.valueAreaHigh).coerceIn(0f, priceAreaHeight)
                    val valY = priceToY(volumeProfile.valueAreaLow).coerceIn(0f, priceAreaHeight)
                    val vaTop = min(vahY, valY)
                    val vaBottom = max(vahY, valY)
                    drawRect(
                        color = ElectricCyan.copy(alpha = 0.06f),
                        topLeft = Offset(0f, vaTop),
                        size = Size(size.width, (vaBottom - vaTop).coerceAtLeast(1f))
                    )
                    val binH = (priceAreaHeight / volumeProfile.bins.size).coerceAtLeast(3f)
                    val maxHistW = size.width * 0.24f
                    volumeProfile.bins.forEach { bin ->
                        val by = priceToY(bin.priceMid)
                        if (by in 0f..priceAreaHeight) {
                            val barW = (bin.ratioOfMax * maxHistW).coerceAtLeast(2f)
                            val isPoc = abs(bin.priceMid - volumeProfile.pocPrice) <= (priceSpan / volumeProfile.bins.size) * 0.6
                            drawRect(
                                color = if (isPoc) AmberGold.copy(alpha = 0.42f) else ElectricCyan.copy(alpha = 0.18f),
                                topLeft = Offset(size.width - barW, (by - binH / 2f).coerceIn(0f, priceAreaHeight - binH)),
                                size = Size(barW, (binH * 0.8f).coerceAtLeast(2f))
                            )
                        }
                    }
                    val pocY = priceToY(volumeProfile.pocPrice)
                    if (pocY in 4f..priceAreaHeight) {
                        drawLine(
                            color = AmberGold,
                            start = Offset(0f, pocY),
                            end = Offset(size.width, pocY),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 5f))
                        )
                        val pocText = textMeasurer.measure(
                            text = AnnotatedString("POC ${TseFormatter.price(volumeProfile.pocPrice)}"),
                            style = TextStyle(color = AmberGold, fontSize = 9.sp, fontFamily = VazirmatnFamily, fontWeight = FontWeight.Bold)
                        )
                        drawText(pocText, topLeft = Offset(4f, (pocY - pocText.size.height - 2f).coerceAtLeast(0f)))
                    }
                }

                // Ichimoku Cloud (Senkou Span A & B)
                val slotW = size.width / displayCandles.size.coerceAtLeast(1)
                if (showIchimoku) {
                    val spanAPath = Path()
                    val spanBPath = Path()
                    var sA = false
                    var sB = false
                    for (i in displayCandles.indices) {
                        val gIdx = offsetIdx + i
                        val cx = i * slotW + slotW / 2f
                        val a = overlays.senkouSpanA.getOrNull(gIdx)
                        val b = overlays.senkouSpanB.getOrNull(gIdx)
                        if (a != null) {
                            val ay = priceToY(a)
                            if (!sA) { spanAPath.moveTo(cx, ay); sA = true } else spanAPath.lineTo(cx, ay)
                        }
                        if (b != null) {
                            val by = priceToY(b)
                            if (!sB) { spanBPath.moveTo(cx, by); sB = true } else spanBPath.lineTo(cx, by)
                        }
                        if (i > 0) {
                            val prevIdx = offsetIdx + i - 1
                            val pa = overlays.senkouSpanA.getOrNull(prevIdx)
                            val pb = overlays.senkouSpanB.getOrNull(prevIdx)
                            if (a != null && b != null && pa != null && pb != null) {
                                val px = (i - 1) * slotW + slotW / 2f
                                val quad = Path().apply {
                                    moveTo(px, priceToY(pa))
                                    lineTo(cx, priceToY(a))
                                    lineTo(cx, priceToY(b))
                                    lineTo(px, priceToY(pb))
                                    close()
                                }
                                val cloudColor = if (a >= b) fin.bullish.copy(alpha = 0.16f) else fin.bearish.copy(alpha = 0.16f)
                                drawPath(quad, color = cloudColor)
                            }
                        }
                    }
                    if (sA) drawPath(spanAPath, color = fin.bullish.copy(alpha = 0.72f), style = Stroke(1.2.dp.toPx()))
                    if (sB) drawPath(spanBPath, color = fin.bearish.copy(alpha = 0.72f), style = Stroke(1.2.dp.toPx()))
                }

                // Direct Trade Plan Lines (Entry, Stop-Loss, Target 1, Target 2)
                if (showTradePlan && signal != null && signal.entryPrice > 0L) {
                    val entryY = priceToY(signal.entryPrice.toDouble()).coerceIn(0f, priceAreaHeight)
                    val slY = priceToY(signal.stopLoss.toDouble()).coerceIn(0f, priceAreaHeight)
                    val t1Y = priceToY(signal.target1.toDouble()).coerceIn(0f, priceAreaHeight)
                    val t2Y = priceToY(signal.target2.toDouble()).coerceIn(0f, priceAreaHeight)

                    // Risk & Reward shaded bands
                    drawRect(
                        color = fin.bearish.copy(alpha = 0.08f),
                        topLeft = Offset(0f, min(entryY, slY)),
                        size = Size(size.width, abs(slY - entryY).coerceAtLeast(1f))
                    )
                    drawRect(
                        color = fin.bullish.copy(alpha = 0.08f),
                        topLeft = Offset(0f, min(entryY, t1Y)),
                        size = Size(size.width, abs(t1Y - entryY).coerceAtLeast(1f))
                    )

                    val tradeLines = listOf(
                        Triple(signal.entryPrice.toDouble(), "ورود", Color.White),
                        Triple(signal.stopLoss.toDouble(), "SL", fin.bearish),
                        Triple(signal.target1.toDouble(), "T1", fin.bullish),
                        Triple(signal.target2.toDouble(), "T2", ElectricCyan)
                    )
                    tradeLines.forEach { (pVal, tag, lineColor) ->
                        val ly = priceToY(pVal)
                        if (ly in 2f..priceAreaHeight) {
                            drawLine(
                                color = lineColor.copy(alpha = 0.85f),
                                start = Offset(0f, ly),
                                end = Offset(size.width, ly),
                                strokeWidth = 1.2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 4f))
                            )
                            val measured = textMeasurer.measure(
                                text = AnnotatedString("$tag ${TseFormatter.price(pVal)}"),
                                style = TextStyle(color = lineColor, fontSize = 9.sp, fontFamily = VazirmatnFamily, fontWeight = FontWeight.Bold)
                            )
                            val tx = (size.width - measured.size.width - 6f).coerceAtLeast(4f)
                            drawText(measured, topLeft = Offset(tx, (ly - measured.size.height - 1f).coerceAtLeast(0f)))
                        }
                    }
                }

                // Fibonacci Retracement & Extension Overlay
                if (showFibonacci && fibResult != null) {
                    fibResult.levels.forEach { lvl ->
                        val y = priceToY(lvl.price)
                        if (y in 4f..priceAreaHeight) {
                            val fibColor = when {
                                lvl.ratio == 0.618 || lvl.ratio == 0.5 -> AmberGold
                                lvl.isExtension -> ElectricCyan
                                else -> Color(0xFF94A3B8)
                            }
                            drawLine(
                                color = fibColor.copy(alpha = 0.72f),
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 5f))
                            )
                            val measured = textMeasurer.measure(
                                text = AnnotatedString("${lvl.label} (${TseFormatter.price(lvl.price)})"),
                                style = TextStyle(
                                    color = fibColor,
                                    fontSize = 9.sp,
                                    fontFamily = VazirmatnFamily,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                            val labelY = (y - measured.size.height - 2f).coerceAtLeast(0f)
                            drawText(
                                textLayoutResult = measured,
                                topLeft = Offset(4f, labelY)
                            )
                        }
                    }
                }

                val candleW = (slotW * 0.62f).coerceIn(2f, 16f)

                // Bollinger Bands fill & lines
                if (showBollinger) {
                    val upperPath = Path()
                    val lowerPath = Path()
                    var started = false
                    for (i in displayCandles.indices) {
                        val gIdx = offsetIdx + i
                        val u = overlays.bbUpper.getOrNull(gIdx)
                        val l = overlays.bbLower.getOrNull(gIdx)
                        if (u != null && l != null) {
                            val cx = i * slotW + slotW / 2f
                            if (!started) {
                                upperPath.moveTo(cx, priceToY(u))
                                lowerPath.moveTo(cx, priceToY(l))
                                started = true
                            } else {
                                upperPath.lineTo(cx, priceToY(u))
                                lowerPath.lineTo(cx, priceToY(l))
                            }
                        }
                    }
                    if (started) {
                        drawPath(upperPath, color = AmberGold.copy(alpha = 0.65f), style = Stroke(1.3.dp.toPx()))
                        drawPath(lowerPath, color = AmberGold.copy(alpha = 0.65f), style = Stroke(1.3.dp.toPx()))
                    }
                }

                // Candles + Volume bars
                displayCandles.forEachIndexed { i, c ->
                    val cx = i * slotW + slotW / 2f
                    val isBull = c.close >= c.open
                    val color = if (isBull) fin.bullish else fin.bearish

                    // Wick
                    drawLine(
                        color = color,
                        start = Offset(cx, priceToY(c.high)),
                        end = Offset(cx, priceToY(c.low)),
                        strokeWidth = 1.3.dp.toPx()
                    )

                    // Body
                    val topY = priceToY(max(c.open, c.close))
                    val botY = priceToY(min(c.open, c.close))
                    val bodyH = max(2.dp.toPx(), botY - topY)
                    drawRect(
                        color = color,
                        topLeft = Offset(cx - candleW / 2f, topY),
                        size = Size(candleW, bodyH)
                    )

                    // Volume bar
                    val volBarH = ((c.volume / maxVol) * volumeHeight).toFloat().coerceAtLeast(2f)
                    drawRect(
                        color = color.copy(alpha = 0.45f),
                        topLeft = Offset(cx - candleW / 2f, size.height - volBarH),
                        size = Size(candleW, volBarH)
                    )
                }

                // EMA 9 & EMA 20 overlays
                if (showEma) {
                    val ema9Path = Path()
                    val ema20Path = Path()
                    var s9 = false
                    var s20 = false
                    for (i in displayCandles.indices) {
                        val gIdx = offsetIdx + i
                        val cx = i * slotW + slotW / 2f
                        overlays.ema9.getOrNull(gIdx)?.let { v ->
                            if (!s9) { ema9Path.moveTo(cx, priceToY(v)); s9 = true }
                            else ema9Path.lineTo(cx, priceToY(v))
                        }
                        overlays.ema20.getOrNull(gIdx)?.let { v ->
                            if (!s20) { ema20Path.moveTo(cx, priceToY(v)); s20 = true }
                            else ema20Path.lineTo(cx, priceToY(v))
                        }
                    }
                    if (s9) drawPath(ema9Path, color = ElectricCyan, style = Stroke(1.6.dp.toPx()))
                    if (s20) drawPath(ema20Path, color = Color(0xFFA855F7), style = Stroke(1.6.dp.toPx()))
                }

                // Divergence Trendlines (RSI & MACD)
                divergences.forEach { div ->
                    val localStartIdx = div.startIndex - offsetIdx
                    val localEndIdx = div.endIndex - offsetIdx
                    if (localStartIdx in displayCandles.indices && localEndIdx in displayCandles.indices) {
                        val x1 = localStartIdx * slotW + slotW / 2f
                        val y1 = priceToY(div.startPrice)
                        val x2 = localEndIdx * slotW + slotW / 2f
                        val y2 = priceToY(div.endPrice)
                        val divColor = if (div.kind.isBullish) fin.bullish else fin.bearish
                        drawLine(
                            color = divColor,
                            start = Offset(x1, y1),
                            end = Offset(x2, y2),
                            strokeWidth = 2.dp.toPx()
                        )
                        drawCircle(color = divColor, radius = 4.dp.toPx(), center = Offset(x1, y1))
                        drawCircle(color = divColor, radius = 4.5.dp.toPx(), center = Offset(x2, y2))
                    }
                }

                // Crosshair
                if (effectiveSelectedIdx in displayCandles.indices) {
                    val cx = effectiveSelectedIdx * slotW + slotW / 2f
                    val cy = priceToY(displayCandles[effectiveSelectedIdx].close)
                    drawLine(
                        color = crosshairColor,
                        start = Offset(cx, 0f),
                        end = Offset(cx, size.height),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))
                    )
                    drawCircle(
                        color = ElectricCyan,
                        radius = 4.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartToolbarButton(
    label: String,
    enabled: Boolean,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    val fin = LocalFinancialColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    selected -> fin.brandHeader
                    enabled -> MaterialTheme.colorScheme.surfaceContainerHigh
                    else -> MaterialTheme.colorScheme.surfaceContainer
                }
            )
            .border(
                1.dp,
                if (selected) fin.brandHeader else fin.border,
                RoundedCornerShape(8.dp)
            )
            .then(
                if (enabled) Modifier.pointerInput(onClick) {
                    detectTapGestures { onClick() }
                } else Modifier
            )
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = VazirmatnFamily,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = when {
                selected -> Color.White
                enabled -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
            }
        )
    }
}

@Composable
fun RsiMacdSubChart(
    overlays: ChartIndicatorOverlays,
    showMacd: Boolean,
    visibleCount: Int = 60,
    windowEndOffsetFromLast: Int = 0,
    selectedLocalIdx: Int? = null,
    onSelectLocalIdx: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val bg = MaterialTheme.colorScheme.surfaceContainerLow

    val total = overlays.rsi14.size
    val maxWindow = min(120, total)
    val count = if (maxWindow >= 2) visibleCount.coerceIn(min(20, maxWindow), maxWindow) else 0
    val maxPan = (maxWindow - count).coerceAtLeast(0)
    val pan = windowEndOffsetFromLast.coerceIn(0, maxPan)
    val endIdx = (total - pan).coerceIn(count, total)
    val start = (endIdx - count).coerceAtLeast(0)

    var internalLocalIdx by remember(count, start) {
        mutableIntStateOf((count - 1).coerceAtLeast(0))
    }
    val activeLocalIdx = if (count > 0) {
        (selectedLocalIdx ?: internalLocalIdx).coerceIn(0, count - 1)
    } else 0
    val activeGlobalIdx = start + activeLocalIdx

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, fin.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!showMacd) {
                val rsiVal = overlays.rsi14.getOrNull(activeGlobalIdx)
                val rsiColor = when {
                    rsiVal == null -> MaterialTheme.colorScheme.onSurfaceVariant
                    rsiVal >= 70.0 -> fin.bearish
                    rsiVal <= 30.0 -> fin.bullish
                    else -> ElectricCyan
                }
                Text(
                    text = "RSI(14)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = rsiVal?.let { TseFormatter.decimal(it, 1) } ?: "--",
                    fontFamily = VazirmatnFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = rsiColor
                )
            } else {
                val macdV = overlays.macdLine.getOrNull(activeGlobalIdx)
                val sigV = overlays.macdSignal.getOrNull(activeGlobalIdx)
                val histV = overlays.macdHist.getOrNull(activeGlobalIdx)
                Text(
                    text = "MACD (12/26/9)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (macdV != null && sigV != null && histV != null) {
                        "M:${TseFormatter.decimal(macdV, 1)} S:${TseFormatter.decimal(sigV, 1)} H:${TseFormatter.decimal(histV, 1)}"
                    } else "--",
                    fontFamily = VazirmatnFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if ((histV ?: 0.0) >= 0.0) fin.bullish else fin.bearish
                )
            }
        }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .pointerInput(count) {
                        detectTapGestures { pos ->
                            if (count > 0) {
                                val idx = ((pos.x / size.width) * count)
                                    .roundToInt()
                                    .coerceIn(0, count - 1)
                                internalLocalIdx = idx
                                onSelectLocalIdx?.invoke(idx)
                            }
                        }
                    }
                    .pointerInput(count) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            if (count > 0) {
                                val idx = ((change.position.x / size.width) * count)
                                    .roundToInt()
                                    .coerceIn(0, count - 1)
                                internalLocalIdx = idx
                                onSelectLocalIdx?.invoke(idx)
                            }
                        }
                    }
            ) {
                if (total < 2 || count < 2) return@Canvas
                val slotW = size.width / count.toFloat()

                if (!showMacd) {
                    val y70 = size.height * 0.30f
                    val y30 = size.height * 0.70f
                    drawLine(fin.bearish.copy(alpha = 0.45f), Offset(0f, y70), Offset(size.width, y70), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)))
                    drawLine(fin.bullish.copy(alpha = 0.45f), Offset(0f, y30), Offset(size.width, y30), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)))

                    val path = Path()
                    var started = false
                    for (i in 0 until count) {
                        val rsi = overlays.rsi14[start + i] ?: continue
                        val x = i * slotW + slotW / 2f
                        val y = size.height - ((rsi.toFloat().coerceIn(0f, 100f) / 100f) * size.height)
                        if (!started) { path.moveTo(x, y); started = true } else path.lineTo(x, y)
                    }
                    if (started) drawPath(path, color = ElectricCyan, style = Stroke(1.8.dp.toPx()))

                    if (activeLocalIdx in 0 until count) {
                        val cx = activeLocalIdx * slotW + slotW / 2f
                        drawLine(
                            color = ElectricCyan.copy(alpha = 0.65f),
                            start = Offset(cx, 0f),
                            end = Offset(cx, size.height),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
                        )
                        overlays.rsi14.getOrNull(activeGlobalIdx)?.let { r ->
                            val cy = size.height - ((r.toFloat().coerceIn(0f, 100f) / 100f) * size.height)
                            drawCircle(color = ElectricCyan, radius = 3.5.dp.toPx(), center = Offset(cx, cy))
                        }
                    }
                } else {
                    val hists = (0 until count).mapNotNull { overlays.macdHist.getOrNull(start + it) }
                    val maxAbs = hists.maxOfOrNull { abs(it) }?.takeIf { it > 0.0 } ?: 1.0
                    val zeroY = size.height / 2f
                    drawLine(gridColor, Offset(0f, zeroY), Offset(size.width, zeroY), 1.dp.toPx())

                    val barW = (slotW * 0.55f).coerceIn(2f, 12f)
                    val macdPath = Path()
                    val sigPath = Path()
                    var sM = false
                    var sS = false

                    for (i in 0 until count) {
                        val x = i * slotW + slotW / 2f
                        overlays.macdHist.getOrNull(start + i)?.let { h ->
                            val norm = (h / maxAbs).toFloat().coerceIn(-1f, 1f)
                            val barH = abs(norm) * (size.height * 0.42f)
                            val top = if (h >= 0) zeroY - barH else zeroY
                            drawRect(
                                color = if (h >= 0) fin.bullish.copy(alpha = 0.65f) else fin.bearish.copy(alpha = 0.65f),
                                topLeft = Offset(x - barW / 2f, top),
                                size = Size(barW, barH.coerceAtLeast(1.5f))
                            )
                        }
                        overlays.macdLine.getOrNull(start + i)?.let { m ->
                            val y = zeroY - ((m / (maxAbs * 1.8)).toFloat().coerceIn(-1f, 1f) * zeroY * 0.85f)
                            if (!sM) { macdPath.moveTo(x, y); sM = true } else macdPath.lineTo(x, y)
                        }
                        overlays.macdSignal.getOrNull(start + i)?.let { s ->
                            val y = zeroY - ((s / (maxAbs * 1.8)).toFloat().coerceIn(-1f, 1f) * zeroY * 0.85f)
                            if (!sS) { sigPath.moveTo(x, y); sS = true } else sigPath.lineTo(x, y)
                        }
                    }
                    if (sM) drawPath(macdPath, color = ElectricCyan, style = Stroke(1.4.dp.toPx()))
                    if (sS) drawPath(sigPath, color = AmberGold, style = Stroke(1.4.dp.toPx()))

                    if (activeLocalIdx in 0 until count) {
                        val cx = activeLocalIdx * slotW + slotW / 2f
                        drawLine(
                            color = ElectricCyan.copy(alpha = 0.65f),
                            start = Offset(cx, 0f),
                            end = Offset(cx, size.height),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OrderBookDepthView(
    levels: List<OrderBookLevel>,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    if (levels.isEmpty()) {
        Text(
            text = "اطلاعات عمق ۵ ردیف سفارشات در دسترس نیست.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(8.dp)
        )
        return
    }

    val maxVol = levels.maxOf { max(it.bidVolume, it.askVolume) }.coerceAtLeast(1L).toFloat()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, fin.border, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("تعداد / حجم", style = MaterialTheme.typography.bodySmall, fontSize = 10.sp, color = fin.bullish, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text("تقاضا", style = MaterialTheme.typography.bodySmall, fontSize = 10.sp, color = fin.bullish, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(0.8f))
            Text("عرضه", style = MaterialTheme.typography.bodySmall, fontSize = 10.sp, color = fin.bearish, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(0.8f))
            Text("حجم / تعداد", style = MaterialTheme.typography.bodySmall, fontSize = 10.sp, color = fin.bearish, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }

        levels.take(5).forEach { lvl ->
            val bidRatio = (lvl.bidVolume / maxVol).coerceIn(0.03f, 1f)
            val askRatio = (lvl.askVolume / maxVol).coerceIn(0.03f, 1f)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Bid Bar + Count/Volume
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 24.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(bidRatio)
                            .height(22.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(fin.bullishContainer)
                    )
                    Text(
                        text = TseFormatter.toPersianDigits("${lvl.bidCount} | ${TseFormatter.volumeShort(lvl.bidVolume)}"),
                        fontFamily = VazirmatnFamily,
                        fontSize = 10.sp,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }

                Text(
                    text = TseFormatter.price(lvl.bidPrice),
                    fontFamily = VazirmatnFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    lineHeight = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = fin.bullish,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.8f)
                )

                Text(
                    text = TseFormatter.price(lvl.askPrice),
                    fontFamily = VazirmatnFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    lineHeight = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = fin.bearish,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.8f)
                )

                // Ask Bar + Volume/Count
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 24.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(askRatio)
                            .height(22.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(fin.bearishContainer)
                    )
                    Text(
                        text = TseFormatter.toPersianDigits("${TseFormatter.volumeShort(lvl.askVolume)} | ${lvl.askCount}"),
                        fontFamily = VazirmatnFamily,
                        fontSize = 10.sp,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IntradaySmartMoneyChart(
    points: List<IntradayFlowPoint>,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val bg = MaterialTheme.colorScheme.surfaceContainer

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, fin.border, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "روند روزانه قدرت خریدار و ورود پول (۹:۰۰ تا ۱۲:۳۰)",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = fin.blueAccent
            )
            if (points.isNotEmpty()) {
                val latest = points.last()
                Text(
                    text = "قدرت ${TseFormatter.decimal(latest.buyerPowerRatio)}x | سرانه خرید ${TseFormatter.decimal(latest.buyerPerCapitaMT, 0)} م.ت",
                    fontFamily = VazirmatnFamily,
                    fontSize = 10.sp,
                    lineHeight = 16.sp,
                    color = if (latest.buyerPowerRatio >= 1.3) fin.bullish else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (points.size < 2) {
            Text(
                text = "نمودار روزانه هر ۵ دقیقه در طول ساعات معاملات ثبت و تکمیل می‌شود.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
            ) {
                val minBp = min(0.5, points.minOf { it.buyerPowerRatio })
                val maxBp = max(2.0, points.maxOf { it.buyerPowerRatio })
                val bpSpan = (maxBp - minBp).takeIf { it > 0.0 } ?: 1.0

                val maxAbsNet = points.maxOf { abs(it.netIndividualMoneyMT) }.coerceAtLeast(100.0)
                val netZeroY = size.height / 2f

                // Baseline for zero net flow
                drawLine(
                    color = gridColor,
                    start = Offset(0f, netZeroY),
                    end = Offset(size.width, netZeroY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                )

                val stepX = size.width / (points.size - 1).coerceAtLeast(1)
                val bpPath = Path()
                val netPath = Path()

                points.forEachIndexed { idx, pt ->
                    val x = idx * stepX
                    val bpNorm = ((pt.buyerPowerRatio - minBp) / bpSpan).toFloat().coerceIn(0f, 1f)
                    val bpY = size.height - (bpNorm * (size.height - 16f)) - 8f

                    val netNorm = (pt.netIndividualMoneyMT / maxAbsNet).toFloat().coerceIn(-1f, 1f)
                    val netY = netZeroY - (netNorm * (size.height * 0.40f))

                    if (idx == 0) {
                        bpPath.moveTo(x, bpY)
                        netPath.moveTo(x, netY)
                    } else {
                        bpPath.lineTo(x, bpY)
                        netPath.lineTo(x, netY)
                    }
                }

                val netStrokeColor = if (points.last().netIndividualMoneyMT >= 0.0) fin.bullish else fin.bearish
                drawPath(netPath, color = netStrokeColor.copy(alpha = 0.85f), style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round))
                drawPath(bpPath, color = ElectricCyan, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))

                points.forEachIndexed { idx, pt ->
                    val x = idx * stepX
                    val bpNorm = ((pt.buyerPowerRatio - minBp) / bpSpan).toFloat().coerceIn(0f, 1f)
                    val bpY = size.height - (bpNorm * (size.height - 16f)) - 8f
                    drawCircle(color = ElectricCyan, radius = 2.5.dp.toPx(), center = Offset(x, bpY))
                }
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "شروع: ${TseFormatter.toPersianDigits(points.first().timeLabel)}",
                fontFamily = VazirmatnFamily,
                fontSize = 10.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "آبی: قدرت خریدار • سبز/قرمز: ورود خالص پول",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "آخرین: ${TseFormatter.toPersianDigits(points.last().timeLabel)}",
                fontFamily = VazirmatnFamily,
                fontSize = 10.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun RelativeStrengthChart(
    rs: RelativeStrengthSeries,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val accent = if (rs.isOutperforming) fin.bullish else fin.bearish
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val bg = MaterialTheme.colorScheme.surfaceContainerLow

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, fin.border, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "قدرت نسبی سهم نسبت به شاخص (RS Line)",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = TseFormatter.percent(rs.rsReturnDeltaPct),
                fontFamily = VazirmatnFamily,
                fontSize = 11.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                softWrap = false
            )
        }
        Text(
            text = rs.labelFa,
            style = MaterialTheme.typography.bodySmall,
            color = accent
        )
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
            ) {
                if (rs.ratioPoints.size < 2) return@Canvas
                val minVal = min(98.0, rs.ratioPoints.minOrNull() ?: 95.0)
                val maxVal = max(102.0, rs.ratioPoints.maxOrNull() ?: 105.0)
                val span = (maxVal - minVal).takeIf { it > 0.0 } ?: 1.0
                val baseY = size.height - (((100.0 - minVal) / span).toFloat() * (size.height - 12f)) - 6f
                drawLine(
                    color = gridColor,
                    start = Offset(0f, baseY),
                    end = Offset(size.width, baseY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))
                )
                val stepX = size.width / (rs.ratioPoints.size - 1).coerceAtLeast(1)
                val linePath = Path()
                val fillPath = Path()
                rs.ratioPoints.forEachIndexed { idx, v ->
                    val x = idx * stepX
                    val y = size.height - (((v - minVal) / span).toFloat() * (size.height - 12f)) - 6f
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, baseY)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(size.width, baseY)
                fillPath.close()
                drawPath(fillPath, color = accent.copy(alpha = 0.16f))
                drawPath(linePath, color = accent, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round))
            }
        }
    }
}

