package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.MarketOverviewDashboardSummary
import com.example.domain.MarketSessionStatus
import com.example.model.MarketOverview
import com.example.model.StockSnapshot
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.VazirmatnFamily
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardIndexHeroCard(
    overview: MarketOverview,
    indexSeries: List<Double>,
    sessionStatus: MarketSessionStatus,
    refreshIntervalSeconds: Int,
    isLiveAutoPoll: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val totalUp = overview.totalIndexChange >= 0.0
    val eqUp = overview.equalWeightedChange >= 0.0
    val totalAccent = if (totalUp) Color(0xFF34D399) else Color(0xFFF87171)
    val eqAccent = if (eqUp) Color(0xFF34D399) else Color(0xFFF87171)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(24.dp))
            .testTag("dashboard_index_hero_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(fin.brandHeader, fin.brandHeaderEnd)
                    )
                )
        ) {
            // Decorative Fintech glow + live curve backdrop
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = totalAccent.copy(alpha = 0.10f),
                    radius = size.height * 0.56f,
                    center = Offset(size.width * 0.90f, size.height * 0.12f)
                )
                drawCircle(
                    color = Color(0xFF60A5FA).copy(alpha = 0.08f),
                    radius = size.height * 0.44f,
                    center = Offset(size.width * 0.08f, size.height * 0.88f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header row: Title + live polling status + refresh button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "داشبورد لحظه‌ای بورس تهران",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    PulsingLiveDot(
                                        color = if (isLiveAutoPoll) Color(0xFF4ADE80) else Color(0xFFFACC15),
                                        active = isLiveAutoPoll,
                                        size = 7.dp
                                    )
                                    Text(
                                        text = if (isLiveAutoPoll) {
                                            TseFormatter.toPersianDigits("بروزرسانی خودکار هر ${refreshIntervalSeconds} ثانیه")
                                        } else {
                                            sessionStatus.phase.titleFa
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD6E6FA),
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (overview.marketStateTitle.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(Color.White.copy(alpha = 0.11f))
                                        .padding(horizontal = 9.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = TseFormatter.toPersianDigits(overview.marketStateTitle),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFBFDBFE),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.15f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                            .testTag("dashboard_refresh_button")
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "بروزرسانی داشبورد بازار",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Total Market Index Primary Block + Live Sparkline
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.09f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "شاخص کل بورس (TEDPIX)",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFDBEAFE),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (overview.lastUpdateTime.isNotBlank() && overview.lastUpdateTime != "--:--") {
                            Text(
                                text = TseFormatter.toPersianDigits(
                                    listOf(overview.lastDateLabel, overview.lastUpdateTime)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • ")
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF93C5FD),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val totalIdxStr = if (overview.totalIndex > 0.0) {
                                TseFormatter.price(overview.totalIndex)
                            } else {
                                "--"
                            }
                            AnimatedContent(
                                targetState = totalIdxStr,
                                transitionSpec = {
                                    (slideInVertically(tween(220, easing = FastOutSlowInEasing)) { h -> -h / 2 } +
                                        fadeIn(tween(200))).togetherWith(
                                        slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { h -> h / 2 } +
                                            fadeOut(tween(140))
                                    )
                                },
                                label = "hero_total_index_roll"
                            ) { formatted ->
                                Text(
                                    text = formatted,
                                    fontFamily = VazirmatnFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 24.sp,
                                    lineHeight = 36.sp,
                                    color = Color.White,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFeatureSettings = "tnum",
                                        lineHeightStyle = LineHeightStyle(
                                            alignment = LineHeightStyle.Alignment.Center,
                                            trim = LineHeightStyle.Trim.None
                                        )
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("dashboard_total_index_value")
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (totalUp) Color(0xFF10B981) else Color(0xFFEF4444))
                                        .padding(horizontal = 9.dp, vertical = 3.dp)
                                ) {
                                    AnimatedPercentText(
                                        changePct = overview.totalIndexChangePct,
                                        formattedText = if (overview.totalIndex > 0.0) {
                                            TseFormatter.percent(overview.totalIndexChangePct)
                                        } else "--",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (overview.totalIndex > 0.0) {
                                    val signedDelta = formatSignedIndexDelta(overview.totalIndexChange)
                                    Text(
                                        text = "$signedDelta واحد",
                                        fontFamily = VazirmatnFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = totalAccent,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        if (indexSeries.size >= 2) {
                            IndexTrendCanvas(
                                points = indexSeries,
                                previousClose = (overview.totalIndex - overview.totalIndexChange).takeIf { it > 0.0 },
                                lineColor = totalAccent,
                                modifier = Modifier
                                    .width(136.dp)
                                    .height(72.dp)
                            )
                        }
                    }
                }

                // Secondary Equal-Weighted Index Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(eqAccent)
                        )
                        Column {
                            Text(
                                text = "شاخص کل (هم‌وزن)",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFD6E6FA),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (overview.equalWeightedIndex > 0.0) {
                                    "${formatSignedIndexDelta(overview.equalWeightedChange)} واحد"
                                } else "در انتظار داده",
                                fontFamily = VazirmatnFamily,
                                fontSize = 11.sp,
                                color = eqAccent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (overview.equalWeightedIndex > 0.0) {
                                TseFormatter.price(overview.equalWeightedIndex)
                            } else "--",
                            fontFamily = VazirmatnFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("dashboard_equal_weighted_value")
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (eqUp) Color(0xFF10B981) else Color(0xFFEF4444))
                                .padding(horizontal = 8.dp, vertical = 2.5.dp)
                        ) {
                            AnimatedPercentText(
                                changePct = overview.equalWeightedChangePct,
                                formattedText = if (overview.equalWeightedIndex > 0.0) {
                                    TseFormatter.percent(overview.equalWeightedChangePct)
                                } else "--",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IndexTrendCanvas(
    points: List<Double>,
    lineColor: Color,
    previousClose: Double? = null,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    var inspectedIdx by remember(points) { mutableStateOf<Int?>(null) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        val activeIdx = inspectedIdx?.coerceIn(0, points.lastIndex)
        if (activeIdx != null) {
            val activeVal = points[activeIdx]
            val baseVal = previousClose ?: points.first()
            val deltaPct = if (baseVal > 0.0) ((activeVal - baseVal) / baseVal) * 100.0 else 0.0
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = TseFormatter.price(activeVal),
                    fontFamily = VazirmatnFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = TseFormatter.percent(deltaPct),
                    fontFamily = VazirmatnFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (deltaPct >= 0.0) Color(0xFF4ADE80) else Color(0xFFFCA5A5),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(points) {
                    detectTapGestures(
                        onPress = { pos ->
                            if (points.size >= 2) {
                                inspectedIdx = ((pos.x / size.width) * (points.size - 1))
                                    .roundToInt()
                                    .coerceIn(0, points.lastIndex)
                            }
                            tryAwaitRelease()
                            inspectedIdx = null
                        }
                    )
                }
                .pointerInput(points) {
                    detectDragGestures(
                        onDragEnd = { inspectedIdx = null },
                        onDragCancel = { inspectedIdx = null }
                    ) { change, _ ->
                        change.consume()
                        if (points.size >= 2) {
                            inspectedIdx = ((change.position.x / size.width) * (points.size - 1))
                                .roundToInt()
                                .coerceIn(0, points.lastIndex)
                        }
                    }
                }
        ) {
            if (points.size < 2) return@Canvas
            val baseMin = points.minOrNull() ?: return@Canvas
            val baseMax = points.maxOrNull() ?: return@Canvas
            val minVal = if (previousClose != null) minOf(baseMin, previousClose) else baseMin
            val maxVal = if (previousClose != null) maxOf(baseMax, previousClose) else baseMax
            val span = (maxVal - minVal).takeIf { it > 1e-6 } ?: (abs(maxVal) * 0.005).coerceAtLeast(1.0)
            val padY = size.height * 0.14f
            val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
            val stepX = size.width / (points.size - 1).toFloat()

            // Subtle horizontal gridlines
            for (g in 0..2) {
                val gy = padY + (usableH / 2f) * g
                drawLine(
                    color = Color.White.copy(alpha = 0.12f),
                    start = Offset(0f, gy),
                    end = Offset(size.width, gy),
                    strokeWidth = 0.8.dp.toPx()
                )
            }

            // Previous-close dashed baseline
            if (previousClose != null && previousClose in minVal..maxVal) {
                val baseNorm = ((previousClose - minVal) / span).toFloat().coerceIn(0f, 1f)
                val baseY = size.height - padY - (baseNorm * usableH)
                drawLine(
                    color = Color.White.copy(alpha = 0.42f),
                    start = Offset(0f, baseY),
                    end = Offset(size.width, baseY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5f, 4f))
                )
            }

            val linePath = Path()
            val fillPath = Path()
            var lastX = 0f
            var lastY = size.height / 2f
            var selX = lastX
            var selY = lastY

            points.forEachIndexed { idx, value ->
                val x = idx * stepX
                val normY = ((value - minVal) / span).toFloat().coerceIn(0f, 1f)
                val y = size.height - padY - (normY * usableH)
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                lastX = x
                lastY = y
                if (idx == activeIdx) {
                    selX = x
                    selY = y
                }
            }
            fillPath.lineTo(lastX, size.height)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.34f), Color.Transparent)
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Compact min/max edge hint when not inspecting
            if (activeIdx == null) {
                val labelStyle = TextStyle(
                    color = Color.White.copy(alpha = 0.58f),
                    fontSize = 7.5.sp,
                    fontFamily = VazirmatnFamily
                )
                val highText = textMeasurer.measure(AnnotatedString(TseFormatter.volumeShort(maxVal.toLong())), labelStyle)
                val lowText = textMeasurer.measure(AnnotatedString(TseFormatter.volumeShort(minVal.toLong())), labelStyle)
                drawText(highText, topLeft = Offset(0f, 0f))
                drawText(lowText, topLeft = Offset(0f, (size.height - lowText.size.height).coerceAtLeast(0f)))

                // Glowing live endpoint dot
                drawCircle(
                    color = lineColor.copy(alpha = 0.35f),
                    radius = 6.dp.toPx(),
                    center = Offset(lastX, lastY)
                )
                drawCircle(
                    color = Color.White,
                    radius = 2.8.dp.toPx(),
                    center = Offset(lastX, lastY)
                )
            } else {
                drawLine(
                    color = Color.White.copy(alpha = 0.65f),
                    start = Offset(selX, 0f),
                    end = Offset(selX, size.height),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
                )
                drawCircle(
                    color = lineColor.copy(alpha = 0.45f),
                    radius = 6.dp.toPx(),
                    center = Offset(selX, selY)
                )
                drawCircle(
                    color = Color.White,
                    radius = 3.dp.toPx(),
                    center = Offset(selX, selY)
                )
            }
        }
    }
}

@Composable
fun DashboardKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.border(1.dp, fin.border, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.06f),
                            MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                fontFamily = VazirmatnFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                lineHeight = 23.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardMarketBreadthCard(
    summary: MarketOverviewDashboardSummary,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val total = (summary.scopedAdvancers + summary.scopedDecliners + summary.scopedUnchanged).coerceAtLeast(1)
    val advRatio by animateFloatAsState(
        targetValue = (summary.scopedAdvancers.toFloat() / total.toFloat()).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dash_breadth_adv"
    )
    val decRatio by animateFloatAsState(
        targetValue = (summary.scopedDecliners.toFloat() / total.toFloat()).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dash_breadth_dec"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(18.dp))
            .testTag("dashboard_breadth_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "توازن مثبت و منفی بازار (${summary.boardScope.titleFa})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = TseFormatter.toPersianDigits("${summary.scopedSymbolCount} نماد"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Segmented horizontal breadth bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                if (advRatio > 0f) {
                    Box(
                        modifier = Modifier
                            .weight(advRatio.coerceAtLeast(0.01f))
                            .height(8.dp)
                            .background(fin.bullish)
                    )
                }
                val flatRatio = (1f - advRatio - decRatio).coerceAtLeast(0f)
                if (flatRatio > 0.01f) {
                    Box(
                        modifier = Modifier
                            .weight(flatRatio)
                            .height(8.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                }
                if (decRatio > 0f) {
                    Box(
                        modifier = Modifier
                            .weight(decRatio.coerceAtLeast(0.01f))
                            .height(8.dp)
                            .background(fin.bearish)
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BreadthStatChip(
                    label = TseFormatter.toPersianDigits("مثبت: ${summary.scopedAdvancers}"),
                    fg = fin.bullish,
                    bg = fin.bullishContainer
                )
                BreadthStatChip(
                    label = TseFormatter.toPersianDigits("صف خرید: ${summary.buyQueueCount}"),
                    fg = fin.bullish,
                    bg = fin.bullishContainer.copy(alpha = 0.7f)
                )
                BreadthStatChip(
                    label = TseFormatter.toPersianDigits("صف فروش: ${summary.sellQueueCount}"),
                    fg = fin.bearish,
                    bg = fin.bearishContainer.copy(alpha = 0.7f)
                )
                BreadthStatChip(
                    label = TseFormatter.toPersianDigits("منفی: ${summary.scopedDecliners}"),
                    fg = fin.bearish,
                    bg = fin.bearishContainer
                )
            }
        }
    }
}

@Composable
private fun BreadthStatChip(
    label: String,
    fg: Color,
    bg: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            fontFamily = VazirmatnFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun LeaderboardPanelCard(
    title: String,
    isGainers: Boolean,
    stocks: List<StockSnapshot>,
    onOpenSymbol: (StockSnapshot) -> Unit,
    onViewAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val accent = if (isGainers) fin.bullish else fin.bearish
    val accentBg = if (isGainers) fin.bullishContainer else fin.bearishContainer
    val headerIcon = if (isGainers) {
        Icons.AutoMirrored.Outlined.TrendingUp
    } else {
        Icons.AutoMirrored.Outlined.TrendingDown
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
            .testTag(if (isGainers) "dashboard_gainers_panel" else "dashboard_losers_panel")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accentBg.copy(alpha = 0.55f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = headerIcon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = TseFormatter.toPersianDigits("${stocks.size} نماد برتر لحظه‌ای"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                TextButton(
                    onClick = onViewAll,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(if (isGainers) "dashboard_view_all_gainers" else "dashboard_view_all_losers")
                ) {
                    Text(
                        text = "همه",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    Spacer(Modifier.width(3.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            if (stocks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 22.dp, horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isGainers) "نماد مثبتی در این تالار ثبت نشده است." else "نماد منفی در این تالار ثبت نشده است.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                stocks.forEachIndexed { index, stock ->
                    if (index > 0) {
                        HorizontalDivider(
                            color = fin.border.copy(alpha = 0.45f),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                    DashboardLeaderboardRow(
                        rank = index + 1,
                        stock = stock,
                        isGainers = isGainers,
                        onClick = { onOpenSymbol(stock) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardLeaderboardRow(
    rank: Int,
    stock: StockSnapshot,
    isGainers: Boolean,
    onClick: () -> Unit
) {
    val fin = LocalFinancialColors.current
    val pct = stock.lastChangePct
    val accent = if (pct >= 0.0) fin.bullish else fin.bearish
    val badgeBg = if (pct >= 0.0) fin.bullishContainer else fin.bearishContainer
    val rowTag = if (isGainers) "dashboard_gainer_${stock.symbol}" else "dashboard_loser_${stock.symbol}"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(rowTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = TseFormatter.toPersianDigits(rank.toString()),
                fontFamily = VazirmatnFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stock.symbol,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (stock.isBuyQueue || stock.isSellQueue) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (stock.isBuyQueue) fin.bullishContainer else fin.bearishContainer)
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (stock.isBuyQueue) "صف خرید" else "صف فروش",
                            fontFamily = VazirmatnFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (stock.isBuyQueue) fin.bullish else fin.bearish,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            Text(
                text = TseFormatter.toPersianDigits(
                    "${stock.board.titleFa} • حجم ${TseFormatter.volumeShort(stock.volume)}"
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            AnimatedPriceText(
                price = stock.lastPrice,
                formattedText = TseFormatter.price(stock.lastPrice),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                showDirectionArrow = false
            )
            if (stock.isPriceChangeAnomalous) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(fin.warningContainer)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "نیاز به بررسی",
                        fontFamily = VazirmatnFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = fin.warning,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(badgeBg)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    AnimatedPercentText(
                        changePct = pct,
                        formattedText = TseFormatter.percent(pct),
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private fun formatSignedIndexDelta(delta: Double): String {
    val sign = if (delta > 0.0) "+" else if (delta < 0.0) "-" else ""
    return "$sign${TseFormatter.price(abs(delta))}"
}
