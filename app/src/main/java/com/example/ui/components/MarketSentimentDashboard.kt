package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BoardSentimentBreakdown
import com.example.model.MarketSentimentSummary
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.VazirmatnFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarketSentimentDashboardCard(
    sentiment: MarketSentimentSummary,
    isRefreshing: Boolean,
    onRefreshSentiment: () -> Unit,
    onViewRisingSymbols: () -> Unit,
    onViewFallingSymbols: () -> Unit,
    onViewBuyQueues: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    var boardsExpanded by remember { mutableStateOf(false) }

    val sentimentAccent = when {
        sentiment.sentimentScore >= 58 -> fin.bullish
        sentiment.sentimentScore <= 42 -> fin.bearish
        else -> fin.warning
    }

    val totalCount = sentiment.totalSymbolsCount.coerceAtLeast(
        sentiment.risingCount + sentiment.fallingCount + sentiment.unchangedCount
    ).coerceAtLeast(1)

    val risingFrac by animateFloatAsState(
        targetValue = (sentiment.risingCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "sentiment_rising_fraction"
    )
    val flatFrac by animateFloatAsState(
        targetValue = (sentiment.unchangedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "sentiment_flat_fraction"
    )
    val fallingFrac by animateFloatAsState(
        targetValue = (sentiment.fallingCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "sentiment_falling_fraction"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(20.dp))
            .testTag("market_sentiment_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(sentimentAccent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Insights,
                        contentDescription = "شاخص احساسات بازار",
                        tint = sentimentAccent,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "احساسات و عرض بازار",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val statusSubtitle = TseFormatter.toPersianDigits(
                        buildString {
                            append(if (sentiment.isFallbackSnapshot) "آخرین نشست معاملاتی" else "دریافت زنده از API بورس")
                            if (sentiment.sourceTimestampLabel.isNotBlank()) {
                                append(" • ")
                                append(sentiment.sourceTimestampLabel)
                            }
                        }
                    )
                    Text(
                        text = statusSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onRefreshSentiment,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(fin.blueSurface)
                        .testTag("sentiment_refresh_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = fin.blueAccent,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "بروزرسانی احساسات بازار",
                            tint = fin.blueAccent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Gauge + Verdict
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, fin.border, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SentimentGaugeDial(
                    score = sentiment.sentimentScore,
                    accentColor = sentimentAccent,
                    bullishColor = fin.bullish,
                    neutralColor = fin.warning,
                    bearishColor = fin.bearish,
                    modifier = Modifier.size(width = 128.dp, height = 84.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(sentimentAccent.copy(alpha = 0.15f))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = sentiment.sentimentLabelFa,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = sentimentAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "برتری مثبت‌ها: ${TseFormatter.decimal(sentiment.breadthRatioPct, 0)}٪ از نمادهای دارای نوسان",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = TseFormatter.toPersianDigits("پایش ${sentiment.totalSymbolsCount} نماد • ${sentiment.tradedSymbolsCount} معامله‌شده"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 3 Equal-Width Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val risingPct = (sentiment.risingCount.toDouble() / totalCount.toDouble()) * 100.0
                val flatPct = (sentiment.unchangedCount.toDouble() / totalCount.toDouble()) * 100.0
                val fallingPct = (sentiment.fallingCount.toDouble() / totalCount.toDouble()) * 100.0

                SentimentDirectionTile(
                    title = "صعودی (مثبت)",
                    count = sentiment.risingCount,
                    sharePct = risingPct,
                    icon = Icons.AutoMirrored.Outlined.TrendingUp,
                    accentColor = fin.bullish,
                    onClick = onViewRisingSymbols,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sentiment_rising_tile")
                )
                SentimentDirectionTile(
                    title = "بدون تغییر",
                    count = sentiment.unchangedCount,
                    sharePct = flatPct,
                    icon = Icons.Outlined.Remove,
                    accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = null,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sentiment_unchanged_tile")
                )
                SentimentDirectionTile(
                    title = "نزولی (منفی)",
                    count = sentiment.fallingCount,
                    sharePct = fallingPct,
                    icon = Icons.AutoMirrored.Outlined.TrendingDown,
                    accentColor = fin.bearish,
                    onClick = onViewFallingSymbols,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sentiment_falling_tile")
                )
            }

            // Proportional Breadth Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                horizontalArrangement = Arrangement.spacedBy(1.5.dp)
            ) {
                if (risingFrac > 0.005f) {
                    Box(
                        modifier = Modifier
                            .weight(risingFrac.coerceAtLeast(0.01f))
                            .fillMaxHeight()
                            .background(fin.bullish)
                    )
                }
                if (flatFrac > 0.005f) {
                    Box(
                        modifier = Modifier
                            .weight(flatFrac.coerceAtLeast(0.01f))
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
                    )
                }
                if (fallingFrac > 0.005f) {
                    Box(
                        modifier = Modifier
                            .weight(fallingFrac.coerceAtLeast(0.01f))
                            .fillMaxHeight()
                            .background(fin.bearish)
                    )
                }
            }

            // Flow & Queue Summary Pills
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SentimentMetricPill(
                    text = "پول حقیقی سهام: ${TseFormatter.rialToTomansCompact(sentiment.equityNetIndividualFlowRial)}",
                    accentColor = if (sentiment.equityNetIndividualFlowRial >= 0L) fin.bullish else fin.bearish
                )
                if (sentiment.fixedIncomeNetFlowRial != 0L) {
                    SentimentMetricPill(
                        text = "درآمد ثابت: ${TseFormatter.rialToTomansCompact(sentiment.fixedIncomeNetFlowRial)}",
                        accentColor = if (sentiment.fixedIncomeNetFlowRial >= 0L) fin.blueAccent else fin.roseAccent
                    )
                }
                if (sentiment.goldCommodityNetFlowRial != 0L) {
                    SentimentMetricPill(
                        text = "صندوق طلا: ${TseFormatter.rialToTomansCompact(sentiment.goldCommodityNetFlowRial)}",
                        accentColor = if (sentiment.goldCommodityNetFlowRial >= 0L) fin.yellowAccent else fin.bearish
                    )
                }
                SentimentMetricPill(
                    text = "ارزش مثبت: ${TseFormatter.marketValueCompact(sentiment.advancingValueRial)}",
                    accentColor = fin.bullish
                )
                SentimentMetricPill(
                    text = "ارزش منفی: ${TseFormatter.marketValueCompact(sentiment.decliningValueRial)}",
                    accentColor = fin.bearish
                )
                SentimentMetricPill(
                    text = TseFormatter.toPersianDigits("صف خرید ${sentiment.buyQueueCount} | فروش ${sentiment.sellQueueCount}"),
                    accentColor = fin.indigoAccent,
                    onClick = onViewBuyQueues,
                    modifier = Modifier.testTag("sentiment_queue_chip")
                )
            }

            if (sentiment.boardBreakdowns.isNotEmpty()) {
                HorizontalDivider(color = fin.border.copy(alpha = 0.55f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { boardsExpanded = !boardsExpanded }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("sentiment_boards_toggle"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "تفکیک صعود و نزول در تالارهای بورس (${TseFormatter.toPersianDigits(sentiment.boardBreakdowns.size.toString())})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (boardsExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = if (boardsExpanded) "بستن تفکیک تالارها" else "نمایش تفکیک تالارها",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AnimatedVisibility(
                    visible = boardsExpanded,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        sentiment.boardBreakdowns.forEach { boardItem ->
                            BoardBreakdownRow(
                                item = boardItem,
                                bullishColor = fin.bullish,
                                bearishColor = fin.bearish
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SentimentGaugeDial(
    score: Int,
    accentColor: Color,
    bullishColor: Color,
    neutralColor: Color,
    bearishColor: Color,
    modifier: Modifier = Modifier
) {
    val animatedScore by animateFloatAsState(
        targetValue = score.coerceIn(0, 100).toFloat(),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "sentiment_gauge_score"
    )
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val centerDotColor = MaterialTheme.colorScheme.surface

    Box(
        modifier = modifier,
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokePx = 11.dp.toPx()
            val arcSize = minOf(size.width - strokePx * 1.4f, (size.height - strokePx) * 2f)
            val left = (size.width - arcSize) / 2f
            val top = size.height - arcSize / 2f - 4.dp.toPx()

            drawArc(
                color = trackColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(left, top),
                size = Size(arcSize, arcSize),
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            val sweep = (animatedScore / 100f) * 180f
            drawArc(
                brush = Brush.horizontalGradient(
                    colors = listOf(bearishColor, neutralColor, bullishColor)
                ),
                startAngle = 180f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(left, top),
                size = Size(arcSize, arcSize),
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            val angleRad = ((180f + sweep) * (PI / 180.0))
            val radius = arcSize / 2f
            val cx = left + radius
            val cy = top + radius
            val dotX = (cx + radius * cos(angleRad)).toFloat()
            val dotY = (cy + radius * sin(angleRad)).toFloat()

            drawCircle(
                color = accentColor,
                radius = strokePx * 0.72f,
                center = Offset(dotX, dotY)
            )
            drawCircle(
                color = centerDotColor,
                radius = strokePx * 0.34f,
                center = Offset(dotX, dotY)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(bottom = 2.dp)
        ) {
            Text(
                text = TseFormatter.toPersianDigits(animatedScore.toInt().toString()),
                fontFamily = VazirmatnFamily,
                fontSize = 21.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = "از ۱۰۰",
                style = MaterialTheme.typography.labelSmall,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun SentimentDirectionTile(
    title: String,
    count: Int,
    sharePct: Double,
    icon: ImageVector,
    accentColor: Color,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val clickableMod = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, fin.border, RoundedCornerShape(14.dp))
            .then(clickableMod)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                lineHeight = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = TseFormatter.toPersianDigits(count.toString()),
            fontFamily = VazirmatnFamily,
            fontSize = 17.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.Bold,
            color = accentColor,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = "${TseFormatter.decimal(sharePct, 0)}٪ از کل",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SentimentMetricPill(
    text: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val base = modifier
        .clip(RoundedCornerShape(50))
        .background(accentColor.copy(alpha = 0.12f))
    val finalMod = if (onClick != null) {
        base.clickable(onClick = onClick)
    } else {
        base
    }
    Box(
        modifier = finalMod.padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            fontFamily = VazirmatnFamily,
            fontSize = 10.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BoardBreakdownRow(
    item: BoardSentimentBreakdown,
    bullishColor: Color,
    bearishColor: Color
) {
    val fin = LocalFinancialColors.current
    val active = (item.risingCount + item.fallingCount).coerceAtLeast(1)
    val bullWeight = (item.risingCount.toFloat() / active.toFloat()).coerceIn(0.02f, 0.98f)
    val bearWeight = (1f - bullWeight).coerceAtLeast(0.02f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, fin.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${item.board.titleFa} (${TseFormatter.toPersianDigits(item.totalCount.toString())})",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = TseFormatter.toPersianDigits("↑ ${item.risingCount}  |  • ${item.unchangedCount}  |  ↓ ${item.fallingCount}"),
                fontFamily = VazirmatnFamily,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Box(
                modifier = Modifier
                    .weight(bullWeight)
                    .fillMaxHeight()
                    .background(bullishColor)
            )
            Box(
                modifier = Modifier
                    .weight(bearWeight)
                    .fillMaxHeight()
                    .background(bearishColor)
            )
        }
    }
}
