package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.SignalAndRadarEngine
import com.example.model.BacktestSummary
import com.example.model.CodalNotice
import com.example.model.MultiDayFlowSummary
import com.example.ui.components.TseFormatter
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinancialColors

@Composable
fun BacktestPerformanceCard(backtest: BacktestSummary, modifier: Modifier = Modifier) {
    val fin = LocalFinancialColors.current
    val accent = if (backtest.winRatePct >= 55.0) fin.bullish else if (backtest.winRatePct >= 40.0) fin.warning else fin.bearish

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.History, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "اعتبارسنجی تاریخی (${backtest.evaluatedDays} روز)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (backtest.totalTrades > 0) "نرخ برد ${TseFormatter.decimal(backtest.winRatePct, 0)}٪" else "بدون سیگنال تاریخی",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }
            }

            if (backtest.totalTrades > 0) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MiniStat("تعداد معاملات", "${backtest.totalTrades}", MaterialTheme.colorScheme.onSurface)
                    MiniStat("معاملات موفق", "${backtest.winningTrades}", fin.bullish)
                    MiniStat(
                        "میانگین بازده",
                        TseFormatter.percent(backtest.avgReturnPct),
                        if (backtest.avgReturnPct >= 0) fin.bullish else fin.bearish
                    )
                    MiniStat("حداکثر افت", "-${TseFormatter.decimal(backtest.maxDrawdownPct, 1)}٪", fin.warning)
                }
            } else {
                Text(
                    text = "در بازه بررسی‌شده، الگوی هم‌زمان ورود روند+حجم تشکیل نشده است.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun MultiDaySmartMoneyCard(summary: MultiDayFlowSummary, modifier: Modifier = Modifier) {
    val fin = LocalFinancialColors.current
    val net3MT = summary.netMoney3DRial / 10_000_000.0
    val net5MT = summary.netMoney5DRial / 10_000_000.0
    val accent = if (net5MT >= 0) fin.bullish else fin.bearish

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.Timeline, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Text(
                    text = "روند چندروزه پول هوشمند (${summary.daysCount} روز اخیر)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = summary.trendLabel,
                style = MaterialTheme.typography.bodySmall,
                color = accent,
                fontWeight = FontWeight.SemiBold
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MiniStat(
                    "خالص ۳ روزه",
                    SignalAndRadarEngine.formatTomansShort(net3MT),
                    if (net3MT >= 0) fin.bullish else fin.bearish
                )
                MiniStat(
                    "خالص ۵ روزه",
                    SignalAndRadarEngine.formatTomansShort(net5MT),
                    if (net5MT >= 0) fin.bullish else fin.bearish
                )
                MiniStat(
                    "قدرت ۳ روزه",
                    TseFormatter.decimal(summary.avgBuyerPower3D),
                    if (summary.avgBuyerPower3D >= 1.3) fin.bullish else MaterialTheme.colorScheme.onSurface
                )
                MiniStat(
                    "ورود متوالی",
                    "${summary.consecutiveInflowDays} روز",
                    ElectricCyan
                )
            }
        }
    }
}

@Composable
fun CodalNoticesCard(notices: List<CodalNotice>, modifier: Modifier = Modifier) {
    val fin = LocalFinancialColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.Description, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                Text(
                    text = "اطلاعیه‌های کدال و ناظر بازار (${notices.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (notices.isEmpty()) {
                Text(
                    text = "اطلاعیه جدیدی در خوراک کدال و پیام‌های ناظر برای این نماد ثبت نشده است.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                notices.forEach { notice ->
                    val tagColor = if (notice.isHighImpact) fin.warning else ElectricCyan
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = notice.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = tagColor,
                                fontWeight = FontWeight.Bold
                            )
                            if (notice.publishDateTime.isNotBlank()) {
                                Text(
                                    text = notice.publishDateTime,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = notice.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.bodySmall, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = color)
    }
}
