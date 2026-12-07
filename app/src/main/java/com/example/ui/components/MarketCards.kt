package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.outlined.WarningAmber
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinancialColors

@Composable
fun SignalBadge(signalType: SignalType, score: Int, modifier: Modifier = Modifier) {
    val fin = LocalFinancialColors.current
    val (bg, fg) = when (signalType) {
        SignalType.STRONG_BUY, SignalType.BUY -> fin.bullishContainer to fin.bullish
        SignalType.STRONG_SELL, SignalType.SELL -> fin.bearishContainer to fin.bearish
        SignalType.NEUTRAL -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = signalType.shortFa,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = "$score",
            fontFamily = JetBrainsMonoFamily,
            fontSize = 11.sp,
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
    val isLastUp = stock.lastChangePct >= 0
    val isCloseUp = stock.closingChangePct >= 0
    val lastColor = if (isLastUp) fin.bullish else fin.bearish
    val closeColor = if (isCloseUp) fin.bullish else fin.bearish
    val buyerPower = stock.clientFlow.buyerPowerRatio
    val netTomans = stock.clientFlow.netIndividualMoneyRial / 10_000_000.0
    var isQuickExpanded by remember(stock.insCode) { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isQuickExpanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "quick_drawer_chevron"
    )

    val signalBorderBrush = when (stock.signal.signalType) {
        SignalType.STRONG_BUY, SignalType.BUY -> Brush.linearGradient(
            colors = listOf(fin.bullish.copy(alpha = 0.55f), fin.cyanAccent.copy(alpha = 0.35f))
        )
        SignalType.STRONG_SELL, SignalType.SELL -> Brush.linearGradient(
            colors = listOf(fin.bearish.copy(alpha = 0.50f), fin.warning.copy(alpha = 0.28f))
        )
        SignalType.NEUTRAL -> Brush.linearGradient(
            colors = listOf(fin.indigoAccent.copy(alpha = 0.35f), fin.border)
        )
    }
    val cardTintBrush = when (stock.signal.signalType) {
        SignalType.STRONG_BUY, SignalType.BUY -> Brush.verticalGradient(
            colors = listOf(fin.bullish.copy(alpha = 0.08f), MaterialTheme.colorScheme.surfaceContainerLow)
        )
        SignalType.STRONG_SELL, SignalType.SELL -> Brush.verticalGradient(
            colors = listOf(fin.bearish.copy(alpha = 0.08f), MaterialTheme.colorScheme.surfaceContainerLow)
        )
        SignalType.NEUTRAL -> Brush.verticalGradient(
            colors = listOf(fin.indigoAccent.copy(alpha = 0.04f), MaterialTheme.colorScheme.surfaceContainerLow)
        )
    }

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("stock_card_${stock.symbol}")
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, signalBorderBrush, RoundedCornerShape(16.dp))
            .pressBounceClickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp, pressedElevation = 6.dp)
    ) {
        Column(
            modifier = Modifier
                .background(cardTintBrush)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            // 1. Clean Top Identity + Sparkline + Price Row (no cramped 48dp IconButtons stealing title width)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                        SignalBadge(signalType = stock.signal.signalType, score = stock.signal.score)
                    }
                    Text(
                        text = "${stock.name} • ${stock.sectorName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                SparklineChart(
                    points = stock.sparkline,
                    isPositive = isLastUp,
                    modifier = Modifier
                        .width(46.dp)
                        .height(28.dp)
                )

                var lastObservedPrice by remember(stock.insCode) { mutableLongStateOf(stock.lastPrice) }
                var flashDir by remember(stock.insCode) { mutableIntStateOf(0) }
                LaunchedEffect(stock.lastPrice) {
                    if (stock.lastPrice != lastObservedPrice) {
                        flashDir = if (stock.lastPrice > lastObservedPrice) 1 else -1
                        lastObservedPrice = stock.lastPrice
                        kotlinx.coroutines.delay(700L)
                        flashDir = 0
                    }
                }
                val flashBg by animateColorAsState(
                    targetValue = when (flashDir) {
                        1 -> fin.bullishContainer
                        -1 -> fin.bearishContainer
                        else -> Color.Transparent
                    },
                    animationSpec = tween(durationMillis = 320),
                    label = "price_tick_flash"
                )

                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(flashBg)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = TseFormatter.price(stock.lastPrice),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = TseFormatter.percent(stock.lastChangePct),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = lastColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // 2. Wrapping Metadata Badges Strip (zero clipping or collision regardless of chip count)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(fin.indigoAccent.copy(alpha = 0.14f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = stock.board.titleFa,
                        fontSize = 10.sp,
                        color = fin.indigoAccent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                val macroBg = when (stock.macroBetaKind) {
                    MacroBetaKind.USD_EXPORT_LINKED -> ElectricCyan.copy(alpha = 0.14f)
                    MacroBetaKind.GOLD_COMMODITY -> fin.warningContainer
                    MacroBetaKind.FIXED_INCOME -> fin.bullishContainer
                    MacroBetaKind.DOMESTIC_RIAL -> MaterialTheme.colorScheme.surfaceVariant
                }
                val macroFg = when (stock.macroBetaKind) {
                    MacroBetaKind.USD_EXPORT_LINKED -> ElectricCyan
                    MacroBetaKind.GOLD_COMMODITY -> fin.warning
                    MacroBetaKind.FIXED_INCOME -> fin.bullish
                    MacroBetaKind.DOMESTIC_RIAL -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(macroBg)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = stock.macroBetaKind.shortFa,
                        fontSize = 10.sp,
                        color = macroFg,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                if (stock.pumpScore >= 55) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(ElectricCyan.copy(alpha = 0.16f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("پامپ ${stock.pumpScore}٪", fontSize = 10.sp, color = ElectricCyan, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                } else if (stock.dumpScore >= 55) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(fin.warningContainer)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("دامپ ${stock.dumpScore}٪", fontSize = 10.sp, color = fin.warning, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
                if (stock.isCodeToCodeBullish) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(fin.bullishContainer)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("کدبه‌کد", fontSize = 10.sp, color = fin.bullish, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                } else if (stock.isQueueBreakDetected) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(ElectricCyan.copy(alpha = 0.16f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("صف‌شکنی", fontSize = 10.sp, color = ElectricCyan, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
                stock.etfNavBubblePct?.let { bubble ->
                    val isDiscount = bubble <= -1.0
                    val isBubble = bubble >= 1.5
                    val navBg = if (isDiscount) fin.bullishContainer else if (isBubble) fin.warningContainer else MaterialTheme.colorScheme.surfaceVariant
                    val navFg = if (isDiscount) fin.bullish else if (isBubble) fin.warning else MaterialTheme.colorScheme.onSurfaceVariant
                    val navText = if (bubble >= 0) "حباب +${TseFormatter.decimal(bubble, 1)}٪" else "تخفیف ${TseFormatter.decimal(bubble, 1)}٪"
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(navBg)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(navText, fontSize = 10.sp, color = navFg, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
                if (stock.isFakeOrderBookSuspected) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(fin.bearishContainer)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("اردر مشکوک", fontSize = 10.sp, color = fin.bearish, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
                stock.dividendYieldPct?.takeIf { it >= 3.0 }?.let { dpsPct ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(fin.bullishContainer)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("DPS ~${TseFormatter.decimal(dpsPct, 0)}٪", fontSize = 10.sp, color = fin.bullish, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 3. Equal-width 5-Column KPI Metrics Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                fin.indigoAccent.copy(alpha = 0.10f)
                            )
                        )
                    )
                    .border(0.5.dp, fin.border.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MetricMicroItem(
                    label = "پایانی",
                    value = TseFormatter.percent(stock.closingChangePct),
                    valueColor = closeColor,
                    modifier = Modifier.weight(1f)
                )
                MetricMicroItem(
                    label = "قدرت خریدار",
                    value = TseFormatter.decimal(buyerPower),
                    valueColor = if (buyerPower >= 1.5) fin.bullish else if (buyerPower <= 0.75) fin.bearish else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                MetricMicroItem(
                    label = "پول حقیقی",
                    value = SignalAndRadarEngine.formatTomansShort(netTomans),
                    valueColor = if (netTomans >= 0) fin.bullish else fin.bearish,
                    modifier = Modifier.weight(1f)
                )
                val useAvg30 = stock.avgVolume30 > 0L
                val volRatio = if (useAvg30) stock.volumeToAvg30Ratio else stock.volumeToBaseRatio
                MetricMicroItem(
                    label = if (useAvg30) "حجم/م۳۰" else "حجم/مبنا",
                    value = "${TseFormatter.decimal(volRatio, 1)}x",
                    valueColor = if (volRatio >= 1.8) ElectricCyan else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (stock.computedPe != null) {
                    MetricMicroItem(
                        label = "P/E",
                        value = TseFormatter.decimal(stock.computedPe!!, 1),
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                } else if (stock.sectorRank > 0) {
                    MetricMicroItem(
                        label = "رتبه گروه",
                        value = "#${stock.sectorRank}",
                        valueColor = if (stock.sectorRank <= 3) fin.bullish else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    MetricMicroItem(
                        label = "ارزش",
                        value = TseFormatter.marketValueCompact(stock.valueRial),
                        valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 4. Compact Action Footer (keeps 48dp touch targets cleanly without crowding symbol header)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onToggleWatchlist,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .testTag("watchlist_toggle_${stock.symbol}")
                    ) {
                        Icon(
                            imageVector = if (isWatchlisted) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = if (isWatchlisted) "حذف از دیده‌بان" else "افزودن به دیده‌بان",
                            tint = if (isWatchlisted) fin.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    if (onTogglePin != null) {
                        IconButton(
                            onClick = onTogglePin,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(36.dp)
                                .testTag("pin_toggle_${stock.symbol}")
                        ) {
                            Icon(
                                imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                contentDescription = if (isPinned) "برداشتن پین" else "پین دسترسی سریع",
                                tint = if (isPinned) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { isQuickExpanded = !isQuickExpanded }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("quick_expand_${stock.symbol}")
                ) {
                    Text(
                        text = if (isQuickExpanded) "بستن خلاصه" else "سفارش‌ها و اهداف",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                    Icon(
                        imageVector = Icons.Outlined.ExpandMore,
                        contentDescription = if (isQuickExpanded) "بستن خلاصه سریع" else "نمایش خلاصه سریع سفارش و تارگت",
                        tint = ElectricCyan,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(visible = isQuickExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = fin.border.copy(alpha = 0.45f))
                    val bestL1 = stock.orderBook.firstOrNull()
                    if (bestL1 != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "بهترین تقاضا: ${TseFormatter.price(bestL1.bidPrice)} (${TseFormatter.volumeShort(bestL1.bidVolume)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = fin.bullish,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "بهترین عرضه: ${TseFormatter.price(bestL1.askPrice)} (${TseFormatter.volumeShort(bestL1.askVolume)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = fin.bearish,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        MetricMicroItem("حد ضرر", TseFormatter.price(stock.signal.stopLoss), fin.bearish, Modifier.weight(1f))
                        MetricMicroItem("هدف ۱", TseFormatter.price(stock.signal.target1), fin.bullish, Modifier.weight(1f))
                        MetricMicroItem("R:R", TseFormatter.decimal(stock.signal.riskRewardRatio, 1), fin.warning, Modifier.weight(1f))
                        MetricMicroItem("درجه", stock.signal.convictionGrade, ElectricCyan, Modifier.weight(1f))
                    }
                    stock.signal.reasons.firstOrNull()?.let { firstReason ->
                        Text(
                            text = "• $firstReason",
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
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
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
        isCustomApi -> fin.cyanAccent.copy(alpha = 0.14f)
        isMarketClosedOrHoliday -> fin.warningContainer.copy(alpha = 0.72f)
        else -> fin.bullishContainer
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
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                    isDeltaUpdate -> "${stringResource(R.string.live_connected)} (تفاضلی سریع)"
                    else -> stringResource(R.string.live_connected)
                }
                val metaText = listOf(lastTime, sessionTitle).filter { it.isNotBlank() }.joinToString(" • ")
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
                    color = if (hasWarning) fg else ElectricCyan,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.4f))
                        .clickable(onClick = onSwitchLive)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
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
                        color = ElectricCyan,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
                            .clickable(onClick = onOpenSettings)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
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
            .border(1.dp, fin.border, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(fin.bearishContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudOff,
                    contentDescription = "خطای اتصال",
                    tint = fin.bearish,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = "عدم دریافت داده از سرور بورس تهران (TSETMC)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(fin.bearishContainer.copy(alpha = 0.6f))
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
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("retry_live_button")
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.retry_live), maxLines = 1)
                }
                OutlinedButton(
                    onClick = onEnterSandbox,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = fin.warning),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("enter_sandbox_button")
                ) {
                    Icon(Icons.Outlined.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("حالت آفلاین", maxLines = 1)
                }
            }
            if (onOpenSettings != null) {
                FilledTonalButton(
                    onClick = onOpenSettings,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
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
            .clip(RoundedCornerShape(10.dp))
            .background(fin.warningContainer)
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
