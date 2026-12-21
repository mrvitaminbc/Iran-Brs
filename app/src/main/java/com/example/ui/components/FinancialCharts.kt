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
import androidx.compose.ui.geometry.CornerRadius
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
import com.example.model.TechnicalIndicators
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
    showSma20: Boolean = false,
    showEma1226: Boolean = false,
    showSupportResistance: Boolean = false,
    indicators: TechnicalIndicators? = null,
    livePrice: Long? = null,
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
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
    val axisTextColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
    val crosshairColor = ElectricCyan.copy(alpha = 0.78f)
    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLow
    val textMeasurer = rememberTextMeasurer()

    val allCandles = remember(candles) { candles.takeLast(120) }
    val allCandlesStartInFull = (candles.size - allCandles.size).coerceAtLeast(0)
    val clampedVisible = visibleCount.coerceIn(
        20.coerceAtMost(allCandles.size.coerceAtLeast(1)),
        allCandles.size.coerceAtLeast(1)
    )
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
            .clip(RoundedCornerShape(16.dp))
            .background(surfaceBg)
            .border(1.dp, fin.border, RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        // Pro EasyChart OHLCV Ticker Header Strip
        val active = displayCandles.getOrNull(effectiveSelectedIdx)
        val prevCandle = if (effectiveSelectedIdx > 0) displayCandles.getOrNull(effectiveSelectedIdx - 1)
        else candles.getOrNull(offsetIdx - 1)
        if (active != null) {
            val isBullCandle = active.close >= active.open
            val candleAccent = if (isBullCandle) fin.bullish else fin.bearish
            val candlePct = if (prevCandle != null && prevCandle.close > 0.0) {
                ((active.close - prevCandle.close) / prevCandle.close) * 100.0
            } else if (active.open > 0.0) {
                ((active.close - active.open) / active.open) * 100.0
            } else 0.0

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(candleAccent)
                        )
                        Text(
                            text = TseFormatter.toPersianDigits(active.dateLabel),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = fin.blueAccent
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "حجم: ${TseFormatter.volumeShort(active.volume)}",
                            fontFamily = VazirmatnFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (candlePct >= 0.0) fin.bullishContainer else fin.bearishContainer)
                                .padding(horizontal = 7.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = TseFormatter.percent(candlePct),
                                fontFamily = VazirmatnFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (candlePct >= 0.0) fin.bullish else fin.bearish
                            )
                        }
                    }
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    OhlcTag("باز", TseFormatter.price(active.open), MaterialTheme.colorScheme.onSurface)
                    OhlcTag("بالا", TseFormatter.price(active.high), fin.bullish)
                    OhlcTag("پایین", TseFormatter.price(active.low), fin.bearish)
                    OhlcTag("پایانی", TseFormatter.price(active.close), candleAccent)
                }
                // Show active moving-average readouts neatly like TradingView legend
                val legendItems = buildList {
                    if (showEma) {
                        overlays.ema9.getOrNull(offsetIdx + effectiveSelectedIdx)?.let { add(Triple("EMA9", it, ElectricCyan)) }
                        overlays.ema20.getOrNull(offsetIdx + effectiveSelectedIdx)?.let { add(Triple("EMA20", it, Color(0xFFA855F7))) }
                    }
                    if (showEma1226) {
                        overlays.ema12.getOrNull(offsetIdx + effectiveSelectedIdx)?.let { add(Triple("EMA12", it, Color(0xFF22D3EE))) }
                        overlays.ema26.getOrNull(offsetIdx + effectiveSelectedIdx)?.let { add(Triple("EMA26", it, Color(0xFFF97316))) }
                    }
                    if (showSma20) {
                        overlays.sma20.getOrNull(offsetIdx + effectiveSelectedIdx)?.let { add(Triple("SMA20", it, Color(0xFFFACC15))) }
                    }
                }
                if (legendItems.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        legendItems.forEach { (label, value, color) ->
                            Text(
                                text = "$label: ${TseFormatter.price(value)}",
                                fontFamily = VazirmatnFamily,
                                fontSize = 9.5.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = color
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        // Toolbar: Zoom Presets + Zoom +/- + Pan Controls
        if (onZoomChange != null || onPanChange != null) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (onZoomChange != null) {
                    val presets = listOf(20, 40, 60, 90, 120).filter { it <= allCandles.size.coerceAtLeast(20) }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        presets.forEach { presetCount ->
                            val targetCount = presetCount.coerceAtMost(allCandles.size.coerceAtLeast(1))
                            val isSelectedPreset = abs(clampedVisible - targetCount) <= 4
                            ChartToolbarButton(
                                label = TseFormatter.toPersianDigits("$presetCount"),
                                enabled = true,
                                selected = isSelectedPreset
                            ) {
                                onZoomChange(targetCount)
                            }
                        }
                        ChartToolbarButton(
                            label = "+",
                            enabled = clampedVisible > 20.coerceAtMost(allCandles.size.coerceAtLeast(1))
                        ) {
                            onZoomChange((clampedVisible - 12).coerceAtLeast(20.coerceAtMost(allCandles.size.coerceAtLeast(1))))
                        }
                        ChartToolbarButton(
                            label = "−",
                            enabled = clampedVisible < allCandles.size
                        ) {
                            onZoomChange((clampedVisible + 15).coerceAtMost(allCandles.size.coerceAtLeast(1)))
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
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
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

        // Charts render time Left-to-Right with dedicated Right Y-Axis Price Scale & Bottom Date Axis
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            val yAxisWidthPxHint = 56.dp
            val entryLineColor = MaterialTheme.colorScheme.onSurface
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
                    .pointerInput(displayCandles) {
                        detectTapGestures { pos ->
                            if (displayCandles.isNotEmpty()) {
                                val plotW = (size.width - yAxisWidthPxHint.toPx()).coerceAtLeast(1f)
                                val idx = ((pos.x / plotW) * displayCandles.size)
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
                                val plotW = (size.width - yAxisWidthPxHint.toPx()).coerceAtLeast(1f)
                                val idx = ((change.position.x / plotW) * displayCandles.size)
                                    .roundToInt()
                                    .coerceIn(0, displayCandles.lastIndex)
                                updateSelectedIdx(idx)
                            }
                        }
                    }
            ) {
                if (displayCandles.isEmpty()) return@Canvas

                val yAxisW = yAxisWidthPxHint.toPx()
                val plotW = (size.width - yAxisW).coerceAtLeast(1f)
                val dateAxisH = 20.dp.toPx()
                val contentH = (size.height - dateAxisH).coerceAtLeast(1f)
                val priceAreaHeight = contentH * 0.75f
                val volumeTop = contentH * 0.80f
                val volumeHeight = (contentH - volumeTop).coerceAtLeast(1f)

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
                if (showSupportResistance && indicators != null) {
                    listOf(indicators.support1, indicators.resistance1, indicators.pivotPoint)
                        .filter { it > 0.0 && it in (minP * 0.72)..(maxP * 1.28) }
                        .forEach { lvl ->
                            maxP = max(maxP, lvl)
                            minP = min(minP, lvl)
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
                // Add comfortable breathing padding above/below price range
                val rawSpan = (maxP - minP).takeIf { it > 0.0 } ?: (maxP * 0.02).coerceAtLeast(1.0)
                minP = (minP - rawSpan * 0.05).coerceAtLeast(0.0)
                maxP += rawSpan * 0.05
                val priceSpan = (maxP - minP).takeIf { it > 0.0 } ?: 1.0
                val maxVol = displayCandles.maxOf { it.volume }.coerceAtLeast(1L).toDouble()

                fun priceToY(p: Double): Float {
                    val norm = ((p - minP) / priceSpan).toFloat()
                    return priceAreaHeight - (norm * (priceAreaHeight - 16f)) - 8f
                }

                // Subtle vertical gridlines & bottom X-axis date ticks
                val dateStep = (displayCandles.size / 4).coerceAtLeast(1)
                val slotW = plotW / displayCandles.size.coerceAtLeast(1)
                val axisStyle = TextStyle(
                    color = axisTextColor,
                    fontSize = 8.5.sp,
                    fontFamily = VazirmatnFamily
                )
                for (i in displayCandles.indices step dateStep) {
                    val cx = i * slotW + slotW / 2f
                    drawLine(
                        color = gridColor.copy(alpha = 0.55f),
                        start = Offset(cx, 0f),
                        end = Offset(cx, contentH),
                        strokeWidth = 0.7.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f))
                    )
                    val shortDate = displayCandles[i].dateLabel.takeLast(5)
                    val dMeasure = textMeasurer.measure(
                        text = AnnotatedString(TseFormatter.toPersianDigits(shortDate)),
                        style = axisStyle
                    )
                    val dx = (cx - dMeasure.size.width / 2f).coerceIn(0f, (plotW - dMeasure.size.width).coerceAtLeast(0f))
                    drawText(dMeasure, topLeft = Offset(dx, contentH + 3.dp.toPx()))
                }

                // Horizontal gridlines & Right Y-Axis Price Scale (5 ticks)
                for (g in 0..4) {
                    val ratio = g / 4f
                    val y = 8f + (priceAreaHeight - 16f) * ratio
                    val priceVal = maxP - priceSpan * ratio
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(plotW, y),
                        strokeWidth = 0.8.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))
                    )
                    val pLabel = textMeasurer.measure(
                        text = AnnotatedString(TseFormatter.price(priceVal)),
                        style = axisStyle
                    )
                    drawText(
                        pLabel,
                        topLeft = Offset(plotW + 4.dp.toPx(), (y - pLabel.size.height / 2f).coerceIn(0f, priceAreaHeight - pLabel.size.height))
                    )
                }

                // Separator line between Price pane and Volume sub-pane
                drawLine(
                    color = gridColor.copy(alpha = 0.9f),
                    start = Offset(0f, volumeTop - 4.dp.toPx()),
                    end = Offset(size.width, volumeTop - 4.dp.toPx()),
                    strokeWidth = 0.9.dp.toPx()
                )
                // Vertical axis divider
                drawLine(
                    color = gridColor.copy(alpha = 0.9f),
                    start = Offset(plotW, 0f),
                    end = Offset(plotW, contentH),
                    strokeWidth = 0.9.dp.toPx()
                )
                val volTag = textMeasurer.measure(
                    text = AnnotatedString("حجم • ${TseFormatter.volumeShort(maxVol.toLong())}"),
                    style = TextStyle(color = axisTextColor, fontSize = 8.sp, fontFamily = VazirmatnFamily)
                )
                drawText(volTag, topLeft = Offset(4.dp.toPx(), volumeTop))

                // Volume Profile histogram anchored to plot right edge + POC line
                if (showVolumeProfile && volumeProfile != null && volumeProfile.bins.isNotEmpty()) {
                    val vahY = priceToY(volumeProfile.valueAreaHigh).coerceIn(0f, priceAreaHeight)
                    val valY = priceToY(volumeProfile.valueAreaLow).coerceIn(0f, priceAreaHeight)
                    drawRect(
                        color = ElectricCyan.copy(alpha = 0.06f),
                        topLeft = Offset(0f, min(vahY, valY)),
                        size = Size(plotW, abs(vahY - valY).coerceAtLeast(1f))
                    )
                    val binH = (priceAreaHeight / volumeProfile.bins.size).coerceAtLeast(3f)
                    val maxHistW = plotW * 0.22f
                    volumeProfile.bins.forEach { bin ->
                        val by = priceToY(bin.priceMid)
                        if (by in 0f..priceAreaHeight) {
                            val barW = (bin.ratioOfMax * maxHistW).coerceAtLeast(2f)
                            val isPoc = abs(bin.priceMid - volumeProfile.pocPrice) <= (priceSpan / volumeProfile.bins.size) * 0.6
                            drawRect(
                                color = if (isPoc) AmberGold.copy(alpha = 0.38f) else ElectricCyan.copy(alpha = 0.16f),
                                topLeft = Offset(plotW - barW, (by - binH / 2f).coerceIn(0f, priceAreaHeight - binH)),
                                size = Size(barW, (binH * 0.8f).coerceAtLeast(2f))
                            )
                        }
                    }
                    val pocY = priceToY(volumeProfile.pocPrice)
                    if (pocY in 4f..priceAreaHeight) {
                        drawLine(
                            color = AmberGold,
                            start = Offset(0f, pocY),
                            end = Offset(plotW, pocY),
                            strokeWidth = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 5f))
                        )
                        val pocText = textMeasurer.measure(
                            text = AnnotatedString("POC ${TseFormatter.price(volumeProfile.pocPrice)}"),
                            style = TextStyle(color = AmberGold, fontSize = 8.5.sp, fontFamily = VazirmatnFamily, fontWeight = FontWeight.Bold)
                        )
                        drawText(pocText, topLeft = Offset(4f, (pocY - pocText.size.height - 2f).coerceAtLeast(0f)))
                    }
                }

                // Support / Resistance / Pivot Overlay
                if (showSupportResistance && indicators != null) {
                    val srLevels = listOf(
                        Triple(indicators.resistance1, "R1", fin.bearish),
                        Triple(indicators.pivotPoint, "P", AmberGold),
                        Triple(indicators.support1, "S1", fin.bullish)
                    )
                    srLevels.forEach { (lvl, tag, color) ->
                        if (lvl > 0.0) {
                            val ly = priceToY(lvl)
                            if (ly in 2f..priceAreaHeight) {
                                drawLine(
                                    color = color.copy(alpha = 0.65f),
                                    start = Offset(0f, ly),
                                    end = Offset(plotW, ly),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 5f))
                                )
                                val measured = textMeasurer.measure(
                                    text = AnnotatedString("$tag ${TseFormatter.price(lvl)}"),
                                    style = TextStyle(color = color, fontSize = 8.5.sp, fontFamily = VazirmatnFamily, fontWeight = FontWeight.Bold)
                                )
                                drawText(
                                    measured,
                                    topLeft = Offset(4.dp.toPx(), (ly - measured.size.height - 1f).coerceAtLeast(0f))
                                )
                            }
                        }
                    }
                }

                // Ichimoku Cloud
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
                                drawPath(quad, color = if (a >= b) fin.bullish.copy(alpha = 0.14f) else fin.bearish.copy(alpha = 0.14f))
                            }
                        }
                    }
                    if (sA) drawPath(spanAPath, color = fin.bullish.copy(alpha = 0.72f), style = Stroke(1.1.dp.toPx()))
                    if (sB) drawPath(spanBPath, color = fin.bearish.copy(alpha = 0.72f), style = Stroke(1.1.dp.toPx()))
                }

                // Trade Plan Levels
                if (showTradePlan && signal != null && signal.entryPrice > 0L) {
                    val entryY = priceToY(signal.entryPrice.toDouble()).coerceIn(0f, priceAreaHeight)
                    val slY = priceToY(signal.stopLoss.toDouble()).coerceIn(0f, priceAreaHeight)
                    val t1Y = priceToY(signal.target1.toDouble()).coerceIn(0f, priceAreaHeight)

                    drawRect(
                        color = fin.bearish.copy(alpha = 0.06f),
                        topLeft = Offset(0f, min(entryY, slY)),
                        size = Size(plotW, abs(slY - entryY).coerceAtLeast(1f))
                    )
                    drawRect(
                        color = fin.bullish.copy(alpha = 0.06f),
                        topLeft = Offset(0f, min(entryY, t1Y)),
                        size = Size(plotW, abs(t1Y - entryY).coerceAtLeast(1f))
                    )

                    listOf(
                        Triple(signal.entryPrice.toDouble(), "ورود", entryLineColor),
                        Triple(signal.stopLoss.toDouble(), "SL", fin.bearish),
                        Triple(signal.target1.toDouble(), "T1", fin.bullish),
                        Triple(signal.target2.toDouble(), "T2", ElectricCyan)
                    ).forEach { (pVal, tag, lineColor) ->
                        val ly = priceToY(pVal)
                        if (ly in 2f..priceAreaHeight) {
                            drawLine(
                                color = lineColor.copy(alpha = 0.78f),
                                start = Offset(0f, ly),
                                end = Offset(plotW, ly),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 4f))
                            )
                            val measured = textMeasurer.measure(
                                text = AnnotatedString("$tag ${TseFormatter.price(pVal)}"),
                                style = TextStyle(color = lineColor, fontSize = 8.5.sp, fontFamily = VazirmatnFamily, fontWeight = FontWeight.Bold)
                            )
                            drawText(measured, topLeft = Offset((plotW - measured.size.width - 4f).coerceAtLeast(4f), (ly - measured.size.height - 1f).coerceAtLeast(0f)))
                        }
                    }
                }

                // Fibonacci Retracement Overlay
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
                                color = fibColor.copy(alpha = 0.65f),
                                start = Offset(0f, y),
                                end = Offset(plotW, y),
                                strokeWidth = 0.9.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 5f))
                            )
                            val measured = textMeasurer.measure(
                                text = AnnotatedString("${lvl.label}"),
                                style = TextStyle(color = fibColor, fontSize = 8.5.sp, fontFamily = VazirmatnFamily, fontWeight = FontWeight.SemiBold)
                            )
                            drawText(measured, topLeft = Offset(4f, (y - measured.size.height - 1f).coerceAtLeast(0f)))
                        }
                    }
                }

                // Bollinger Bands with Translucent Cloud Fill
                if (showBollinger) {
                    val upperPoints = mutableListOf<Offset>()
                    val lowerPoints = mutableListOf<Offset>()
                    for (i in displayCandles.indices) {
                        val gIdx = offsetIdx + i
                        val u = overlays.bbUpper.getOrNull(gIdx)
                        val l = overlays.bbLower.getOrNull(gIdx)
                        if (u != null && l != null) {
                            val cx = i * slotW + slotW / 2f
                            upperPoints.add(Offset(cx, priceToY(u)))
                            lowerPoints.add(Offset(cx, priceToY(l)))
                        }
                    }
                    if (upperPoints.size >= 2) {
                        val cloudPath = Path().apply {
                            moveTo(upperPoints.first().x, upperPoints.first().y)
                            for (i in 1 until upperPoints.size) lineTo(upperPoints[i].x, upperPoints[i].y)
                            for (i in lowerPoints.lastIndex downTo 0) lineTo(lowerPoints[i].x, lowerPoints[i].y)
                            close()
                        }
                        drawPath(cloudPath, color = AmberGold.copy(alpha = 0.08f))

                        val upperPath = Path().apply {
                            moveTo(upperPoints.first().x, upperPoints.first().y)
                            for (i in 1 until upperPoints.size) lineTo(upperPoints[i].x, upperPoints[i].y)
                        }
                        val lowerPath = Path().apply {
                            moveTo(lowerPoints.first().x, lowerPoints.first().y)
                            for (i in 1 until lowerPoints.size) lineTo(lowerPoints[i].x, lowerPoints[i].y)
                        }
                        drawPath(upperPath, color = AmberGold.copy(alpha = 0.72f), style = Stroke(1.2.dp.toPx()))
                        drawPath(lowerPath, color = AmberGold.copy(alpha = 0.72f), style = Stroke(1.2.dp.toPx()))
                    }
                }

                val candleW = (slotW * 0.64f).coerceIn(2.5f, 15f)

                // Candles + Volume Histogram
                displayCandles.forEachIndexed { i, c ->
                    val cx = i * slotW + slotW / 2f
                    val isBull = c.close >= c.open
                    val color = if (isBull) fin.bullish else fin.bearish

                    drawLine(
                        color = color,
                        start = Offset(cx, priceToY(c.high)),
                        end = Offset(cx, priceToY(c.low)),
                        strokeWidth = 1.25.dp.toPx()
                    )
                    val topY = priceToY(max(c.open, c.close))
                    val botY = priceToY(min(c.open, c.close))
                    val bodyH = max(2.dp.toPx(), botY - topY)
                    drawRect(
                        color = color,
                        topLeft = Offset(cx - candleW / 2f, topY),
                        size = Size(candleW, bodyH)
                    )

                    val volBarH = ((c.volume / maxVol) * (volumeHeight - 6.dp.toPx())).toFloat().coerceAtLeast(1.5f)
                    drawRect(
                        color = color.copy(alpha = if (i == effectiveSelectedIdx) 0.85f else 0.45f),
                        topLeft = Offset(cx - candleW / 2f, contentH - volBarH),
                        size = Size(candleW, volBarH)
                    )
                }

                // Moving Average Overlays (EMA 9/20, EMA 12/26, SMA 20)
                fun drawSeriesLine(series: List<Double?>, color: Color, strokeWidthDp: Float = 1.5f) {
                    val path = Path()
                    var started = false
                    for (i in displayCandles.indices) {
                        val v = series.getOrNull(offsetIdx + i) ?: continue
                        val cx = i * slotW + slotW / 2f
                        val cy = priceToY(v)
                        if (!started) { path.moveTo(cx, cy); started = true } else path.lineTo(cx, cy)
                    }
                    if (started) drawPath(path, color = color, style = Stroke(strokeWidthDp.dp.toPx(), cap = StrokeCap.Round))
                }
                if (showEma) {
                    drawSeriesLine(overlays.ema9, ElectricCyan, 1.4f)
                    drawSeriesLine(overlays.ema20, Color(0xFFA855F7), 1.4f)
                }
                if (showEma1226) {
                    drawSeriesLine(overlays.ema12, Color(0xFF22D3EE), 1.5f)
                    drawSeriesLine(overlays.ema26, Color(0xFFF97316), 1.5f)
                }
                if (showSma20) {
                    drawSeriesLine(overlays.sma20, Color(0xFFFACC15), 1.6f)
                }

                // Divergence Lines
                divergences.forEach { div ->
                    val localStartIdx = div.startIndex - offsetIdx
                    val localEndIdx = div.endIndex - offsetIdx
                    if (localStartIdx in displayCandles.indices && localEndIdx in displayCandles.indices) {
                        val x1 = localStartIdx * slotW + slotW / 2f
                        val y1 = priceToY(div.startPrice)
                        val x2 = localEndIdx * slotW + slotW / 2f
                        val y2 = priceToY(div.endPrice)
                        val divColor = if (div.kind.isBullish) fin.bullish else fin.bearish
                        drawLine(divColor, Offset(x1, y1), Offset(x2, y2), strokeWidth = 2.dp.toPx())
                        drawCircle(divColor, radius = 3.5.dp.toPx(), center = Offset(x1, y1))
                        drawCircle(divColor, radius = 4.dp.toPx(), center = Offset(x2, y2))
                    }
                }

                // Live Current-Price Line + Highlighted Y-Axis Badge
                val liveVal = (livePrice?.takeIf { it > 0L }?.toDouble()) ?: displayCandles.last().close
                val liveY = priceToY(liveVal).coerceIn(8f, priceAreaHeight - 8f)
                val isLatestBull = displayCandles.last().close >= displayCandles.last().open
                val liveColor = if (isLatestBull) fin.bullish else fin.bearish
                drawLine(
                    color = liveColor.copy(alpha = 0.72f),
                    start = Offset(0f, liveY),
                    end = Offset(plotW, liveY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
                )
                val liveMeasured = textMeasurer.measure(
                    text = AnnotatedString(TseFormatter.price(liveVal)),
                    style = TextStyle(color = Color.White, fontSize = 8.5.sp, fontFamily = VazirmatnFamily, fontWeight = FontWeight.Bold)
                )
                val liveBadgeH = (liveMeasured.size.height + 4.dp.toPx())
                val liveBadgeTop = (liveY - liveBadgeH / 2f).coerceIn(0f, priceAreaHeight - liveBadgeH)
                drawRoundRect(
                    color = liveColor,
                    topLeft = Offset(plotW + 2.dp.toPx(), liveBadgeTop),
                    size = Size((yAxisW - 3.dp.toPx()).coerceAtLeast(10f), liveBadgeH),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
                drawText(
                    liveMeasured,
                    topLeft = Offset(plotW + 5.dp.toPx(), liveBadgeTop + 2.dp.toPx())
                )

                // Interactive 2D Crosshair + Selected Y-Axis Price Pill
                if (effectiveSelectedIdx in displayCandles.indices) {
                    val selCandle = displayCandles[effectiveSelectedIdx]
                    val cx = effectiveSelectedIdx * slotW + slotW / 2f
                    val cy = priceToY(selCandle.close).coerceIn(0f, priceAreaHeight)
                    drawLine(
                        color = crosshairColor,
                        start = Offset(cx, 0f),
                        end = Offset(cx, contentH),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
                    )
                    drawLine(
                        color = crosshairColor.copy(alpha = 0.65f),
                        start = Offset(0f, cy),
                        end = Offset(plotW, cy),
                        strokeWidth = 0.9.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
                    )
                    drawCircle(color = ElectricCyan.copy(alpha = 0.35f), radius = 6.5.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(color = ElectricCyan, radius = 3.2.dp.toPx(), center = Offset(cx, cy))

                    if (effectiveSelectedIdx != displayCandles.lastIndex) {
                        val selMeasured = textMeasurer.measure(
                            text = AnnotatedString(TseFormatter.price(selCandle.close)),
                            style = TextStyle(color = Color(0xFF0A1424), fontSize = 8.5.sp, fontFamily = VazirmatnFamily, fontWeight = FontWeight.Bold)
                        )
                        val selBadgeH = selMeasured.size.height + 4.dp.toPx()
                        val selBadgeTop = (cy - selBadgeH / 2f).coerceIn(0f, priceAreaHeight - selBadgeH)
                        drawRoundRect(
                            color = ElectricCyan,
                            topLeft = Offset(plotW + 2.dp.toPx(), selBadgeTop),
                            size = Size((yAxisW - 3.dp.toPx()).coerceAtLeast(10f), selBadgeH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                        drawText(selMeasured, topLeft = Offset(plotW + 5.dp.toPx(), selBadgeTop + 2.dp.toPx()))
                    }
                }
            }
        }
    }
}

@Composable
private fun OhlcTag(label: String, value: String, valueColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = "$label:",
            fontFamily = VazirmatnFamily,
            fontSize = 9.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            fontFamily = VazirmatnFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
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
    val axisTextColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
    val bg = MaterialTheme.colorScheme.surfaceContainerLow
    val textMeasurer = rememberTextMeasurer()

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
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, fin.border, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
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
                val rsiZone = when {
                    rsiVal == null -> ""
                    rsiVal >= 70.0 -> " • اشباع خرید"
                    rsiVal <= 30.0 -> " • اشباع فروش"
                    else -> " • محدوده تعادلی"
                }
                Text(
                    text = "اسیلاتور RSI (14)$rsiZone",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = rsiVal?.let { TseFormatter.decimal(it, 1) } ?: "--",
                    fontFamily = VazirmatnFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = rsiColor
                )
            } else {
                val macdV = overlays.macdLine.getOrNull(activeGlobalIdx)
                val sigV = overlays.macdSignal.getOrNull(activeGlobalIdx)
                val histV = overlays.macdHist.getOrNull(activeGlobalIdx)
                Text(
                    text = "اسیلاتور MACD (12/26/9)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (macdV != null && sigV != null && histV != null) {
                        "M:${TseFormatter.decimal(macdV, 1)}  S:${TseFormatter.decimal(sigV, 1)}  H:${TseFormatter.decimal(histV, 1)}"
                    } else "--",
                    fontFamily = VazirmatnFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if ((histV ?: 0.0) >= 0.0) fin.bullish else fin.bearish
                )
            }
        }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            val yAxisWHint = 40.dp
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .pointerInput(count) {
                        detectTapGestures { pos ->
                            if (count > 0) {
                                val plotW = (size.width - yAxisWHint.toPx()).coerceAtLeast(1f)
                                val idx = ((pos.x / plotW) * count)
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
                                val plotW = (size.width - yAxisWHint.toPx()).coerceAtLeast(1f)
                                val idx = ((change.position.x / plotW) * count)
                                    .roundToInt()
                                    .coerceIn(0, count - 1)
                                internalLocalIdx = idx
                                onSelectLocalIdx?.invoke(idx)
                            }
                        }
                    }
            ) {
                if (total < 2 || count < 2) return@Canvas
                val yAxisW = yAxisWHint.toPx()
                val plotW = (size.width - yAxisW).coerceAtLeast(1f)
                val slotW = plotW / count.toFloat()
                val axisStyle = TextStyle(color = axisTextColor, fontSize = 8.sp, fontFamily = VazirmatnFamily)

                drawLine(gridColor, Offset(plotW, 0f), Offset(plotW, size.height), strokeWidth = 0.8.dp.toPx())

                if (!showMacd) {
                    val y70 = size.height * 0.30f
                    val y50 = size.height * 0.50f
                    val y30 = size.height * 0.70f

                    // Tinted Overbought / Oversold zones like EasyChart
                    drawRect(fin.bearish.copy(alpha = 0.08f), Offset(0f, 0f), Size(plotW, y70))
                    drawRect(fin.bullish.copy(alpha = 0.08f), Offset(0f, y30), Size(plotW, size.height - y30))

                    drawLine(fin.bearish.copy(alpha = 0.55f), Offset(0f, y70), Offset(plotW, y70), 0.9.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)))
                    drawLine(gridColor.copy(alpha = 0.6f), Offset(0f, y50), Offset(plotW, y50), 0.7.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 5f)))
                    drawLine(fin.bullish.copy(alpha = 0.55f), Offset(0f, y30), Offset(plotW, y30), 0.9.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)))

                    listOf(70f to y70, 50f to y50, 30f to y30).forEach { (lbl, ly) ->
                        val m = textMeasurer.measure(AnnotatedString(TseFormatter.toPersianDigits(lbl.toInt().toString())), axisStyle)
                        drawText(m, topLeft = Offset(plotW + 4.dp.toPx(), (ly - m.size.height / 2f).coerceIn(0f, size.height - m.size.height)))
                    }

                    val path = Path()
                    var started = false
                    for (i in 0 until count) {
                        val rsi = overlays.rsi14[start + i] ?: continue
                        val x = i * slotW + slotW / 2f
                        val y = size.height - ((rsi.toFloat().coerceIn(0f, 100f) / 100f) * size.height)
                        if (!started) { path.moveTo(x, y); started = true } else path.lineTo(x, y)
                    }
                    if (started) drawPath(path, color = ElectricCyan, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))

                    if (activeLocalIdx in 0 until count) {
                        val cx = activeLocalIdx * slotW + slotW / 2f
                        drawLine(ElectricCyan.copy(alpha = 0.65f), Offset(cx, 0f), Offset(cx, size.height), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)))
                        overlays.rsi14.getOrNull(activeGlobalIdx)?.let { r ->
                            val cy = size.height - ((r.toFloat().coerceIn(0f, 100f) / 100f) * size.height)
                            drawCircle(ElectricCyan.copy(alpha = 0.3f), radius = 6.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(ElectricCyan, radius = 3.2.dp.toPx(), center = Offset(cx, cy))
                        }
                    }
                } else {
                    val hists = (0 until count).mapNotNull { overlays.macdHist.getOrNull(start + it) }
                    val lines = (0 until count).mapNotNull { overlays.macdLine.getOrNull(start + it) }
                    val maxAbs = max(
                        hists.maxOfOrNull { abs(it) } ?: 0.0,
                        (lines.maxOfOrNull { abs(it) } ?: 0.0) * 0.85
                    ).takeIf { it > 0.0 } ?: 1.0
                    val zeroY = size.height / 2f
                    drawLine(gridColor, Offset(0f, zeroY), Offset(plotW, zeroY), 0.9.dp.toPx())

                    listOf(maxAbs to 4f, 0.0 to zeroY, -maxAbs to (size.height - 12.dp.toPx())).forEach { (v, ly) ->
                        val label = if (v == 0.0) "۰" else TseFormatter.volumeShort(v.toLong())
                        val m = textMeasurer.measure(AnnotatedString(label), axisStyle)
                        drawText(m, topLeft = Offset(plotW + 3.dp.toPx(), (ly - m.size.height / 2f).coerceIn(0f, size.height - m.size.height)))
                    }

                    val barW = (slotW * 0.56f).coerceIn(2f, 12f)
                    val macdPath = Path()
                    val sigPath = Path()
                    var sM = false
                    var sS = false

                    for (i in 0 until count) {
                        val x = i * slotW + slotW / 2f
                        overlays.macdHist.getOrNull(start + i)?.let { h ->
                            val norm = (h / maxAbs).toFloat().coerceIn(-1f, 1f)
                            val barH = abs(norm) * (size.height * 0.44f)
                            val top = if (h >= 0) zeroY - barH else zeroY
                            drawRect(
                                color = if (h >= 0) fin.bullish.copy(alpha = 0.7f) else fin.bearish.copy(alpha = 0.7f),
                                topLeft = Offset(x - barW / 2f, top),
                                size = Size(barW, barH.coerceAtLeast(1.5f))
                            )
                        }
                        overlays.macdLine.getOrNull(start + i)?.let { m ->
                            val y = zeroY - ((m / (maxAbs * 1.15)).toFloat().coerceIn(-1f, 1f) * zeroY * 0.88f)
                            if (!sM) { macdPath.moveTo(x, y); sM = true } else macdPath.lineTo(x, y)
                        }
                        overlays.macdSignal.getOrNull(start + i)?.let { s ->
                            val y = zeroY - ((s / (maxAbs * 1.15)).toFloat().coerceIn(-1f, 1f) * zeroY * 0.88f)
                            if (!sS) { sigPath.moveTo(x, y); sS = true } else sigPath.lineTo(x, y)
                        }
                    }
                    if (sM) drawPath(macdPath, color = ElectricCyan, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
                    if (sS) drawPath(sigPath, color = AmberGold, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))

                    if (activeLocalIdx in 0 until count) {
                        val cx = activeLocalIdx * slotW + slotW / 2f
                        drawLine(ElectricCyan.copy(alpha = 0.65f), Offset(cx, 0f), Offset(cx, size.height), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)))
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

