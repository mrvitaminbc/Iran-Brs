package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.JournalPerformanceSummary
import com.example.model.JournalTradeStatus
import com.example.model.StockSnapshot
import com.example.model.TradeJournalRecord
import com.example.ui.components.AiSampleNoticeBanner
import com.example.ui.components.SparklineChart
import com.example.ui.components.TseFormatter
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.viewmodel.AiPanelState

@Composable
fun PeerComparisonAiCard(
    stocks: List<StockSnapshot>,
    compareAiState: AiPanelState,
    onCompare: (StockSnapshot, StockSnapshot) -> Unit
) {
    val fin = LocalFinancialColors.current
    val candidates = remember(stocks) { stocks.take(40) }
    var firstIdx by remember(candidates) { mutableIntStateOf(0) }
    var secondIdx by remember(candidates) { mutableIntStateOf(if (candidates.size > 1) 1 else 0) }
    var expandFirstMenu by remember { mutableStateOf(false) }
    var expandSecondMenu by remember { mutableStateOf(false) }

    val firstStock = candidates.getOrNull(firstIdx)
    val secondStock = candidates.getOrNull(secondIdx)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ElectricCyan.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.CompareArrows, contentDescription = null, tint = ElectricCyan)
                Text("مقایسه هوشمند ۲ نماد (AI Peer Compare)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            AiSampleNoticeBanner()

            if (candidates.size >= 2 && firstStock != null && secondStock != null) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { expandFirstMenu = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("نماد ۱: ${firstStock.symbol}", maxLines = 1)
                        }
                        DropdownMenu(expanded = expandFirstMenu, onDismissRequest = { expandFirstMenu = false }) {
                            candidates.forEachIndexed { idx, s ->
                                DropdownMenuItem(
                                    text = { Text("${s.symbol} (${s.signal.score})") },
                                    onClick = {
                                        firstIdx = idx
                                        expandFirstMenu = false
                                    }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { expandSecondMenu = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("نماد ۲: ${secondStock.symbol}", maxLines = 1)
                        }
                        DropdownMenu(expanded = expandSecondMenu, onDismissRequest = { expandSecondMenu = false }) {
                            candidates.forEachIndexed { idx, s ->
                                DropdownMenuItem(
                                    text = { Text("${s.symbol} (${s.signal.score})") },
                                    onClick = {
                                        secondIdx = idx
                                        expandSecondMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                when (compareAiState) {
                    is AiPanelState.Idle -> {
                        Text(
                            text = "دو نماد را برای مقایسه هم‌زمان تکنیکال، پول هوشمند، P/E و ریسک به ریوارد انتخاب کنید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    is AiPanelState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ElectricCyan)
                            Text("در حال مقایسه دو نماد...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    is AiPanelState.Ready -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .padding(12.dp)
                        ) {
                            Text(compareAiState.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                Button(
                    onClick = { onCompare(firstStock, secondStock) },
                    enabled = compareAiState !is AiPanelState.Loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("compare_ai_button")
                ) {
                    Icon(Icons.Outlined.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("مقایسه هوشمند ${firstStock.symbol} و ${secondStock.symbol}")
                }
            } else {
                Text(
                    text = "پس از دریافت لیست نمادها می‌توانید دو نماد را با هم مقایسه کنید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = fin.warning
                )
            }
        }
    }
}

@Composable
fun PortfolioAndJournalCard(
    portfolioCapitalRial: Long,
    riskPerTradePct: Double,
    journalSummary: JournalPerformanceSummary,
    trades: List<TradeJournalRecord>,
    livePrices: Map<String, Long>,
    onUpdatePortfolioSettings: (Long, Double) -> Unit,
    onCloseTrade: (Long, Long) -> Unit,
    onDeleteTrade: (Long) -> Unit
) {
    val fin = LocalFinancialColors.current
    var showSettingsDialog by remember { mutableStateOf(false) }
    var tradeToClose by remember { mutableStateOf<TradeJournalRecord?>(null) }

    val capitalMillionTomans = portfolioCapitalRial / 10_000_000L
    val equityUp = (journalSummary.equityCurvePoints.lastOrNull() ?: 0.0) >= (journalSummary.equityCurvePoints.firstOrNull() ?: 0.0)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, tint = ElectricCyan)
                    Text("پرتفوی، مدیریت ریسک و ژورنال معاملات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                IconButton(
                    onClick = { showSettingsDialog = true },
                    modifier = Modifier.testTag("edit_portfolio_settings_button")
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = "تنظیم سرمایه", tint = ElectricCyan)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                JournalStat("سرمایه کل", "${TseFormatter.price(capitalMillionTomans)} م.ت", MaterialTheme.colorScheme.onSurface)
                JournalStat("ریسک مجاز", "${TseFormatter.decimal(riskPerTradePct, 1)}٪", ElectricCyan)
                JournalStat("نرخ برد", "${TseFormatter.decimal(journalSummary.winRatePct, 0)}٪", fin.bullish)
                JournalStat(
                    "سود/زیان باز",
                    TseFormatter.rialToTomansCompact(journalSummary.unrealizedPnlRial),
                    if (journalSummary.unrealizedPnlRial >= 0L) fin.bullish else fin.bearish
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("منحنی رشد سرمایه (Equity Curve)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "تحقق‌یافته: ${TseFormatter.rialToTomansCompact(journalSummary.realizedPnlRial)}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (journalSummary.realizedPnlRial >= 0L) fin.bullish else fin.bearish
                    )
                }
                SparklineChart(
                    points = journalSummary.equityCurvePoints,
                    isPositive = equityUp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                )
            }

            if (trades.isEmpty()) {
                Text(
                    text = "هنوز معامله‌ای در ژورنال ثبت نشده است. از صفحه جزئیات هر نماد، معامله پیشنهادی را با یک کلیک ثبت کنید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "معاملات ثبت‌شده (باز: ${journalSummary.openCount} | بسته: ${journalSummary.closedCount})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                trades.take(15).forEach { trade ->
                    val currentMark = trade.exitPrice ?: livePrices[trade.insCode] ?: trade.entryPrice
                    val pnlRial = (currentMark - trade.entryPrice) * trade.shares
                    val pnlColor = if (pnlRial >= 0L) fin.bullish else fin.bearish
                    val isOpen = trade.status == JournalTradeStatus.OPEN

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
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(trade.symbol, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = trade.status.titleFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOpen) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = TseFormatter.rialToTomansCompact(pnlRial),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = pnlColor
                                )
                                IconButton(
                                    onClick = { onDeleteTrade(trade.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف معامله", tint = fin.bearish, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        Text(
                            text = "${TseFormatter.price(trade.shares)} سهم • ورود: ${TseFormatter.price(trade.entryPrice)} • حد ضرر: ${TseFormatter.price(trade.stopLossPrice)}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isOpen) {
                            OutlinedButton(
                                onClick = { tradeToClose = trade },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("بستن معامله و ثبت سود/زیان", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettingsDialog) {
        PortfolioSettingsDialog(
            initialCapitalMillionTomans = capitalMillionTomans,
            initialRiskPct = riskPerTradePct,
            onDismiss = { showSettingsDialog = false },
            onSave = { capMT, risk ->
                onUpdatePortfolioSettings(capMT.coerceAtLeast(1L) * 10_000_000L, risk)
                showSettingsDialog = false
            }
        )
    }

    tradeToClose?.let { trade ->
        val defaultExit = livePrices[trade.insCode] ?: trade.targetPrice
        var exitText by remember(trade.id) { mutableStateOf(defaultExit.toString()) }
        AlertDialog(
            onDismissRequest = { tradeToClose = null },
            title = { Text("بستن معامله ${trade.symbol}", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = exitText,
                    onValueChange = { exitText = it },
                    label = { Text("قیمت خروج (ریال)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val exitVal = exitText.toLongOrNull() ?: defaultExit
                        onCloseTrade(trade.id, exitVal)
                        tradeToClose = null
                    }
                ) {
                    Text("ثبت خروج")
                }
            },
            dismissButton = {
                TextButton(onClick = { tradeToClose = null }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun PortfolioSettingsDialog(
    initialCapitalMillionTomans: Long,
    initialRiskPct: Double,
    onDismiss: () -> Unit,
    onSave: (Long, Double) -> Unit
) {
    var capitalText by remember { mutableStateOf(initialCapitalMillionTomans.toString()) }
    var selectedRisk by remember { mutableStateOf(initialRiskPct) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تنظیمات پرتفوی و ریسک", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = capitalText,
                    onValueChange = { capitalText = it },
                    label = { Text("سرمایه کل (میلیون تومان)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("حداکثر ریسک در هر معامله:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1.0, 2.0, 3.0, 5.0).forEach { r ->
                        FilterChip(
                            selected = selectedRisk == r,
                            onClick = { selectedRisk = r },
                            label = { Text("${TseFormatter.decimal(r, 0)}٪", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cap = capitalText.toLongOrNull() ?: initialCapitalMillionTomans
                    onSave(cap, selectedRisk)
                }
            ) {
                Text("ذخیره")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@Composable
private fun JournalStat(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.bodySmall, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = color)
    }
}
