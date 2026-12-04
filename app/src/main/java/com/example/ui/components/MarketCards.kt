package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.repository.DataSourceMode
import com.example.domain.SignalAndRadarEngine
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
            color = fg
        )
        Text(
            text = "$score",
            fontFamily = JetBrainsMonoFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}

@Composable
fun StockTickerCard(
    stock: StockSnapshot,
    isWatchlisted: Boolean,
    onToggleWatchlist: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val isLastUp = stock.lastChangePct >= 0
    val isCloseUp = stock.closingChangePct >= 0
    val lastColor = if (isLastUp) fin.bullish else fin.bearish
    val closeColor = if (isCloseUp) fin.bullish else fin.bearish
    val buyerPower = stock.clientFlow.buyerPowerRatio
    val netTomans = stock.clientFlow.netIndividualMoneyRial / 10_000_000.0

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("stock_card_${stock.symbol}")
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, fin.border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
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
                        tint = if (isWatchlisted) fin.warning else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stock.symbol,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        SignalBadge(signalType = stock.signal.signalType, score = stock.signal.score)
                        if (stock.pumpScore >= 55) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ElectricCyan.copy(alpha = 0.16f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("پامپ ${stock.pumpScore}٪", fontSize = 10.sp, color = ElectricCyan, fontWeight = FontWeight.Bold)
                            }
                        } else if (stock.dumpScore >= 55) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(fin.warningContainer)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("دامپ ${stock.dumpScore}٪", fontSize = 10.sp, color = fin.warning, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (stock.isCodeToCodeBullish) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(fin.bullishContainer)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("کدبه‌کد", fontSize = 10.sp, color = fin.bullish, fontWeight = FontWeight.Bold)
                            }
                        } else if (stock.isQueueBreakDetected) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ElectricCyan.copy(alpha = 0.16f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("صف‌شکنی", fontSize = 10.sp, color = ElectricCyan, fontWeight = FontWeight.Bold)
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
                                Text(navText, fontSize = 10.sp, color = navFg, fontWeight = FontWeight.Bold)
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

                Spacer(modifier = Modifier.width(8.dp))

                SparklineChart(
                    points = stock.sparkline,
                    isPositive = isLastUp,
                    modifier = Modifier
                        .width(56.dp)
                        .height(30.dp)
                )

                Spacer(modifier = Modifier.width(10.dp))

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
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = TseFormatter.percent(stock.lastChangePct),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = lastColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MetricMicroItem(
                    label = "پایانی",
                    value = TseFormatter.percent(stock.closingChangePct),
                    valueColor = closeColor
                )
                MetricMicroItem(
                    label = "قدرت خریدار",
                    value = TseFormatter.decimal(buyerPower),
                    valueColor = if (buyerPower >= 1.5) fin.bullish else if (buyerPower <= 0.75) fin.bearish else MaterialTheme.colorScheme.onSurface
                )
                MetricMicroItem(
                    label = "پول حقیقی",
                    value = SignalAndRadarEngine.formatTomansShort(netTomans),
                    valueColor = if (netTomans >= 0) fin.bullish else fin.bearish
                )
                val useAvg30 = stock.avgVolume30 > 0L
                val volRatio = if (useAvg30) stock.volumeToAvg30Ratio else stock.volumeToBaseRatio
                MetricMicroItem(
                    label = if (useAvg30) "حجم/م۳۰" else "حجم/مبنا",
                    value = "${TseFormatter.decimal(volRatio, 1)}x",
                    valueColor = if (volRatio >= 1.8) ElectricCyan else MaterialTheme.colorScheme.onSurface
                )
                if (stock.computedPe != null) {
                    MetricMicroItem(
                        label = "P/E",
                        value = TseFormatter.decimal(stock.computedPe!!, 1),
                        valueColor = MaterialTheme.colorScheme.onSurface
                    )
                } else if (stock.sectorRank > 0) {
                    MetricMicroItem(
                        label = "رتبه گروه",
                        value = "#${stock.sectorRank}",
                        valueColor = if (stock.sectorRank <= 3) fin.bullish else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricMicroItem(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            color = valueColor
        )
    }
}

@Composable
fun DataSourceStatusBanner(
    sourceMode: DataSourceMode,
    lastTime: String,
    isDeltaUpdate: Boolean = false,
    sessionTitle: String = "",
    onSwitchLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val isSandbox = sourceMode == DataSourceMode.OFFLINE_SANDBOX
    val bg = if (isSandbox) fin.warningContainer else fin.bullishContainer
    val fg = if (isSandbox) fin.warning else fin.bullish

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
            val livePrefix = if (isDeltaUpdate) "${stringResource(R.string.live_connected)} (تفاضلی سریع)" else stringResource(R.string.live_connected)
            val metaText = listOf(lastTime, sessionTitle).filter { it.isNotBlank() }.joinToString(" • ")
            Text(
                text = if (isSandbox) stringResource(R.string.sandbox_active) else "$livePrefix • $metaText",
                style = MaterialTheme.typography.bodySmall,
                color = fg,
                fontWeight = FontWeight.Medium
            )
        }
        if (isSandbox) {
            Text(
                text = "اتصال زنده",
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onSwitchLive)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("switch_live_from_banner")
            )
        }
    }
}

@Composable
fun ConnectionErrorCard(
    errorMessage: String,
    onRetryLive: () -> Unit,
    onEnterSandbox: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, fin.border, RoundedCornerShape(20.dp)),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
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
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "$errorMessage\nتوجه: سرورهای TSETMC اغلب درخواست‌های خارج از ایران را مسدود می‌کنند. برای آزمایش و مشاهده همه ابزارهای تحلیل و نمودارها می‌توانید وارد حالت آزمایشی آفلاین شوید.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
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
