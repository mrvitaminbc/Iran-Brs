package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Api
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.repository.DataSourceMode
import com.example.domain.MarketSessionPhase
import com.example.domain.SignalAndRadarEngine
import com.example.model.MacroBetaKind
import com.example.model.SignalType
import com.example.model.StockSnapshot
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.VazirmatnFamily
import kotlin.math.abs

@Composable
fun SignalBadge(signalType: SignalType, score: Int, modifier: Modifier = Modifier) {
    val fin = LocalFinancialColors.current
    val (bg, fg) = when (signalType) {
        SignalType.STRONG_BUY, SignalType.BUY -> fin.bullishContainer to fin.bullish
        SignalType.STRONG_SELL, SignalType.SELL -> fin.bearishContainer to fin.bearish
        SignalType.NEUTRAL -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = signalType.shortFa,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = TseFormatter.toPersianDigits(score.toString()),
            fontFamily = VazirmatnFamily,
            fontSize = 10.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StockTickerCard(
    stock: StockSnapshot,
    isWatchlisted: Boolean,
    onToggleWatchlist: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null
) {
    val fin = LocalFinancialColors.current
    val haptic = LocalHapticFeedback.current
    val isLastUp = stock.lastChangePct >= 0
    val isCloseUp = stock.closingChangePct >= 0
    val lastColor = if (isLastUp) fin.bullish else fin.bearish
    val closeColor = if (isCloseUp) fin.bullish else fin.bearish
    val lastPillBg = if (isLastUp) fin.bullishContainer else fin.bearishContainer
    val buyerPower = stock.clientFlow.buyerPowerRatio
    val netTomans = stock.clientFlow.netIndividualMoneyRial / 10_000_000.0
    var isQuickExpanded by remember(stock.insCode) { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isQuickExpanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "quick_drawer_chevron"
    )

    val avatarPalette = listOf(fin.blueAccent, fin.mintAccent, fin.indigoAccent, fin.yellowAccent)
    val avatarColor = avatarPalette[abs(stock.sectorName.hashCode()) % avatarPalette.size]
    val avatarChar = stock.symbol.firstOrNull()?.toString() ?: "س"

    val swipeState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleWatchlist()
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    if (onTogglePin != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onTogglePin()
                    }
                }
                SwipeToDismissBoxValue.Settled -> Unit
            }
            false
        }
    )

    SwipeToDismissBox(
        state = swipeState,
        modifier = modifier.fillMaxWidth(),
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = onTogglePin != null,
        backgroundContent = {
            val dir = swipeState.dismissDirection
            val isStart = dir == SwipeToDismissBoxValue.StartToEnd
            val bgColor = when {
                isStart -> fin.yellowAccent.copy(alpha = 0.16f)
                dir == SwipeToDismissBoxValue.EndToStart -> fin.blueAccent.copy(alpha = 0.16f)
                else -> Color.Transparent
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(bgColor)
                    .padding(horizontal = 20.dp),
                contentAlignment = if (isStart) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                if (dir != SwipeToDismissBoxValue.Settled) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isStart) Icons.Filled.Star else Icons.Filled.PushPin,
                            contentDescription = null,
                            tint = if (isStart) fin.yellowAccent else fin.blueAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (isStart) {
                                if (isWatchlisted) "حذف از دیده‌بان" else "افزودن به دیده‌بان"
                            } else {
                                if (isPinned) "برداشتن پین" else "پین سریع"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isStart) fin.yellowAccent else fin.blueAccent
                        )
                    }
                }
            }
        }
    ) {
        val cardShape = RoundedCornerShape(18.dp)
        val borderColor = if (stock.isBuyQueue) fin.bullish.copy(alpha = 0.38f) else fin.border
        ElevatedCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("stock_card_${stock.symbol}")
                .clip(cardShape)
                .border(1.dp, borderColor, cardShape)
                .pressBounceClickable(onClick = onClick),
            shape = cardShape,
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp, pressedElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                // Clean 3-Column Fintech Row: Squircle Monogram+Identity | Sparkline | Price+Pill Quote Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Column 1 (Start): Gradient Squircle Monogram + Symbol + 1-line Subtitle
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                androidx.compose.ui.graphics.Brush.linearGradient(
                                    colors = listOf(
                                        avatarColor.copy(alpha = 0.22f),
                                        avatarColor.copy(alpha = 0.08f)
                                    )
                                )
                            )
                            .border(1.dp, avatarColor.copy(alpha = 0.34f), RoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = avatarChar,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = avatarColor
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = stock.symbol,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (stock.isBuyQueue) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(fin.bullishContainer)
                                        .padding(horizontal = 6.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = "صف خرید",
                                        fontSize = 9.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = fin.bullish,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${stock.name} • ${stock.sectorName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Column 2 (Center): Borderless Sparkline
                    SparklineChart(
                        points = stock.sparkline,
                        isPositive = isLastUp,
                        modifier = Modifier
                            .width(44.dp)
                            .height(26.dp)
                    )

                    // Column 3 (End): Tabular Price + Rounded % Capsule
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        AnimatedPriceText(
                            price = stock.lastPrice,
                            formattedText = TseFormatter.price(stock.lastPrice),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (stock.isPriceChangeAnomalous) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(fin.warningContainer)
                                    .border(0.7.dp, fin.warning.copy(alpha = 0.45f), RoundedCornerShape(50))
                                    .padding(horizontal = 8.dp, vertical = 2.5.dp)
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
                                    .background(lastColor)
                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                            ) {
                                AnimatedPercentText(
                                    changePct = stock.lastChangePct,
                                    formattedText = TseFormatter.percent(stock.lastChangePct),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(9.dp))

                // Calm Smart Tag + Compact Inline Stats + Quick Actions
                val highlightBadge: Triple<String, Color, Color>? = when {
                    stock.momentumFlowTag != null -> {
                        val isBullTag = stock.intradayMoneyVelocityRialPerMin >= 0.0 || stock.momentumFlowTag.contains("فروش")
                        val fg = if (isBullTag) fin.bullish else fin.bearish
                        val bg = if (isBullTag) fin.bullishContainer else fin.bearishContainer
                        Triple(stock.momentumFlowTag, fg, bg)
                    }
                    stock.isFakeOrderBookSuspected -> Triple("اردر مشکوک", fin.bearish, fin.bearishContainer)
                    stock.isCodeToCodeBullish -> Triple("کدبه‌کد", fin.bullish, fin.bullishContainer)
                    stock.isQueueBreakDetected -> Triple("صف‌شکنی", fin.indigoAccent, fin.indigoSurface)
                    stock.pumpScore >= 55 -> Triple("پامپ ${TseFormatter.toPersianDigits(stock.pumpScore.toString())}٪", fin.indigoAccent, fin.indigoSurface)
                    stock.dumpScore >= 55 -> Triple("دامپ ${TseFormatter.toPersianDigits(stock.dumpScore.toString())}٪", fin.yellowAccent, fin.yellowSurface)
                    stock.etfNavBubblePct != null -> {
                        val bubble = stock.etfNavBubblePct
                        val isDiscount = bubble <= -1.0
                        val isBubble = bubble >= 1.5
                        val navBg = if (isDiscount) fin.bullishContainer else if (isBubble) fin.yellowSurface else MaterialTheme.colorScheme.surfaceContainerHigh
                        val navFg = if (isDiscount) fin.bullish else if (isBubble) fin.yellowAccent else MaterialTheme.colorScheme.onSurfaceVariant
                        val navText = if (bubble >= 0) "حباب +${TseFormatter.decimal(bubble, 1)}٪" else "تخفیف ${TseFormatter.decimal(bubble, 1)}٪"
                        Triple(navText, navFg, navBg)
                    }
                    else -> null
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SignalBadge(signalType = stock.signal.signalType, score = stock.signal.score)
                        if (highlightBadge != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(highlightBadge.third)
                                    .padding(horizontal = 8.dp, vertical = 2.5.dp)
                            ) {
                                Text(
                                    text = highlightBadge.first,
                                    fontSize = 10.sp,
                                    lineHeight = 16.sp,
                                    color = highlightBadge.second,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    softWrap = false
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .padding(horizontal = 8.dp, vertical = 2.5.dp)
                            ) {
                                Text(
                                    text = stock.board.titleFa,
                                    fontSize = 10.sp,
                                    lineHeight = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Text(
                            text = "قدرت ${TseFormatter.decimal(buyerPower, 1)}x",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.5.sp,
                            lineHeight = 17.sp,
                            color = if (buyerPower >= 1.5) fin.bullish else if (buyerPower <= 0.75) fin.bearish else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = TseFormatter.toPersianDigits(SignalAndRadarEngine.formatTomansShort(netTomans)),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.5.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (netTomans >= 0) fin.bullish else fin.bearish,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = onToggleWatchlist,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .testTag("watchlist_toggle_${stock.symbol}")
                        ) {
                            Icon(
                                imageVector = if (isWatchlisted) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = if (isWatchlisted) "حذف از دیده‌بان" else "افزودن به دیده‌بان",
                                tint = if (isWatchlisted) fin.yellowAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (onTogglePin != null) {
                            IconButton(
                                onClick = onTogglePin,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .testTag("pin_toggle_${stock.symbol}")
                            ) {
                                Icon(
                                    imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = if (isPinned) "برداشتن پین" else "پین دسترسی سریع",
                                    tint = if (isPinned) fin.blueAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { isQuickExpanded = !isQuickExpanded },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .testTag("quick_expand_${stock.symbol}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ExpandMore,
                                contentDescription = if (isQuickExpanded) "بستن خلاصه سریع" else "نمایش خلاصه سریع سفارش و تارگت",
                                tint = fin.blueAccent,
                                modifier = Modifier
                                    .size(18.dp)
                                    .rotate(chevronRotation)
                            )
                        }
                    }
                }

                // Expandable Detailed Drawer (keeps default row clean, reveals full Pro KPIs on tap)
                AnimatedVisibility(visible = isQuickExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HorizontalDivider(color = fin.border.copy(alpha = 0.55f))

                        // Buyer vs Seller pressure bar
                        val totalIndFlow = (stock.clientFlow.buyIndividualValue + stock.clientFlow.sellIndividualValue).coerceAtLeast(1L)
                        val buyShareFraction by animateFloatAsState(
                            targetValue = (stock.clientFlow.buyIndividualValue.toFloat() / totalIndFlow.toFloat()).coerceIn(0.05f, 0.95f),
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "card_buy_pressure"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(fin.bearish.copy(alpha = 0.45f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(buyShareFraction)
                                    .height(3.dp)
                                    .background(fin.bullish)
                            )
                        }

                        // Balanced 2-row KPI block inside expanded drawer so labels & prices never clip
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(0.8.dp, fin.border, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val useAvg30 = stock.avgVolume30 > 0L
                            val volRatio = if (useAvg30) stock.volumeToAvg30Ratio else stock.volumeToBaseRatio
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MetricMicroItem(
                                    label = "پایانی",
                                    value = TseFormatter.percent(stock.closingChangePct),
                                    valueColor = closeColor,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricMicroItem(
                                    label = if (useAvg30) "حجم/م۳۰" else "حجم/مبنا",
                                    value = "${TseFormatter.decimal(volRatio, 1)}x",
                                    valueColor = if (volRatio >= 1.8) fin.blueAccent else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                if (stock.computedPe != null) {
                                    MetricMicroItem(
                                        label = "P/E",
                                        value = TseFormatter.decimal(stock.computedPe!!, 1),
                                        valueColor = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    MetricMicroItem(
                                        label = "R:R",
                                        value = TseFormatter.decimal(stock.signal.riskRewardRatio, 1),
                                        valueColor = fin.yellowAccent,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MetricMicroItem(
                                    label = "حمایت ریسک",
                                    value = TseFormatter.price(stock.signal.stopLoss),
                                    valueColor = fin.bearish,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricMicroItem(
                                    label = "هدف برآوردی",
                                    value = TseFormatter.price(stock.signal.target1),
                                    valueColor = fin.bullish,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        val bestL1 = stock.orderBook.firstOrNull()
                        if (bestL1 != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "تقاضا: ${TseFormatter.price(bestL1.bidPrice)} (${TseFormatter.volumeShort(bestL1.bidVolume)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fin.bullish,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "عرضه: ${TseFormatter.price(bestL1.askPrice)} (${TseFormatter.volumeShort(bestL1.askVolume)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fin.bearish,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        stock.signal.reasons.firstOrNull()?.let { firstReason ->
                            Text(
                                text = "• ${TseFormatter.toPersianDigits(firstReason)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricMicroItem(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 10.sp,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false
        )
        Text(
            text = TseFormatter.toPersianDigits(value),
            fontFamily = VazirmatnFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            lineHeight = 18.sp,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false
        )
    }
}

@Composable
fun DataSourceStatusBanner(
    sourceMode: DataSourceMode,
    lastTime: String,
    isDeltaUpdate: Boolean = false,
    sessionTitle: String = "",
    sessionPhase: MarketSessionPhase = MarketSessionPhase.OPEN_CONTINUOUS,
    connectionWarning: String? = null,
    onSwitchLive: () -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val isSandbox = sourceMode == DataSourceMode.OFFLINE_SANDBOX
    val isCustomApi = sourceMode == DataSourceMode.CUSTOM_API
    val hasWarning = !connectionWarning.isNullOrBlank() && !isSandbox
    val isMarketClosedOrHoliday = !sessionPhase.shouldAutoPoll

    val bg = when {
        hasWarning -> fin.bearishContainer
        isSandbox -> fin.warningContainer
        isCustomApi -> fin.cyanAccent.copy(alpha = 0.12f)
        isMarketClosedOrHoliday -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> fin.bullishContainer.copy(alpha = 0.72f)
    }
    val fg = when {
        hasWarning -> fin.bearish
        isSandbox -> fin.warning
        isCustomApi -> fin.cyanAccent
        isMarketClosedOrHoliday -> fin.warning
        else -> fin.bullish
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.dp, fin.border, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                PulsingLiveDot(color = fg, active = !hasWarning && !isSandbox && sessionPhase.shouldAutoPoll)
                val baseLabel = when {
                    hasWarning -> "خطا در دریافت زنده (نمایش آخرین داده ثبت‌شده)"
                    isCustomApi && isMarketClosedOrHoliday -> "آخرین داده ثبت‌شده (API شخصی • بازار بسته)"
                    isCustomApi -> stringResource(R.string.custom_api_connected)
                    sessionPhase == MarketSessionPhase.WEEKEND -> "تعطیلات بورس • آخرین روز معاملاتی"
                    sessionPhase == MarketSessionPhase.CLOSED_INTRADAY -> "بازار بسته است • آخرین داده‌های امروز"
                    isDeltaUpdate -> "${stringResource(R.string.live_connected)} (بروزرسانی سریع)"
                    else -> stringResource(R.string.live_connected)
                }
                val metaText = TseFormatter.toPersianDigits(
                    listOf(lastTime, sessionTitle).filter { it.isNotBlank() }.joinToString(" • ")
                )
                Text(
                    text = if (isSandbox) stringResource(R.string.sandbox_active) else "$baseLabel • $metaText",
                    style = MaterialTheme.typography.bodySmall,
                    color = fg,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isSandbox || hasWarning) {
                Text(
                    text = if (hasWarning) "تلاش مجدد" else "اتصال زنده",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hasWarning) fg else fin.blueAccent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f))
                        .clickable(onClick = onSwitchLive)
                        .padding(horizontal = 11.dp, vertical = 5.dp)
                        .testTag("switch_live_from_banner")
                )
            }
        }
        if (hasWarning) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = connectionWarning.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = fg.copy(alpha = 0.9f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (onOpenSettings != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "API شخصی",
                        style = MaterialTheme.typography.labelSmall,
                        color = fin.blueAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                            .clickable(onClick = onOpenSettings)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("banner_open_settings_api")
                    )
                }
            }
        }
    }
}

@Composable
fun ConnectionErrorCard(
    errorMessage: String,
    onRetryLive: () -> Unit,
    onEnterSandbox: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSettings: (() -> Unit)? = null
) {
    val fin = LocalFinancialColors.current
    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
            .border(1.dp, fin.border, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(fin.bearishContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudOff,
                    contentDescription = "خطای اتصال",
                    tint = fin.bearish,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = "عدم دریافت داده از سرور بورس تهران (TSETMC)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(fin.bearishContainer.copy(alpha = 0.5f))
                    .padding(10.dp)
            ) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = fin.bearish,
                    fontWeight = FontWeight.Medium
                )
            }
            Text(
                text = "راهنما: اگر با اینترنت غیر از ایران یا VPN متصل هستید یا CDN بورس موقتاً محدود شده، می‌توانید از پروکسی/API شخصی در تنظیمات یا حالت آزمایشی آفلاین استفاده کنید.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRetryLive,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("retry_live_button")
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(stringResource(R.string.retry_live), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onEnterSandbox,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = fin.warning),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("enter_sandbox_button")
                ) {
                    Icon(Icons.Outlined.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("حالت آفلاین", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (onOpenSettings != null) {
                FilledTonalButton(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("error_card_open_settings_api")
                ) {
                    Icon(Icons.Outlined.Api, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "تنظیم API شخصی یا پروکسی TSETMC",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun AiSampleNoticeBanner(modifier: Modifier = Modifier) {
    val fin = LocalFinancialColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(fin.warningContainer)
            .border(0.7.dp, fin.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = fin.warning,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = stringResource(R.string.ai_placeholder_notice),
            style = MaterialTheme.typography.bodySmall,
            color = fin.warning
        )
    }
}
