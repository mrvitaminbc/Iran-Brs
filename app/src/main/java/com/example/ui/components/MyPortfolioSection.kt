package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.PortfolioValuationEngine
import com.example.domain.TseCommissionCalculator
import com.example.model.HoldingValuationItem
import com.example.model.MarketBoard
import com.example.model.PortfolioAlertKind
import com.example.model.PortfolioHolding
import com.example.model.StockSnapshot
import com.example.model.UserPortfolio
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.VazirmatnFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MyPortfolioCard(
    portfolios: List<UserPortfolio>,
    activePortfolioId: String?,
    stocks: List<StockSnapshot>,
    onSelectPortfolio: (String?) -> Unit,
    onCreatePortfolio: (String) -> Unit,
    onDeletePortfolio: (String) -> Unit,
    onUpsertMyHolding: (
        portfolioId: String?,
        symbolInput: String,
        matchedStock: StockSnapshot?,
        shares: Long,
        buyPrice: Long,
        mergeAverage: Boolean
    ) -> Unit,
    onRemoveHolding: (String, String) -> Unit,
    onOpenSymbol: (StockSnapshot) -> Unit,
    modifier: Modifier = Modifier,
    alertRuleInsCodes: Set<String> = emptySet(),
    onEnablePortfolioAlerts: (String?) -> Unit = {}
) {
    val fin = LocalFinancialColors.current
    var showCreatePortfolioDialog by remember { mutableStateOf(false) }
    var showHoldingEditor by remember { mutableStateOf(false) }
    var editingHolding by remember { mutableStateOf<PortfolioHolding?>(null) }

    val selectedPortfolio = activePortfolioId?.let { id -> portfolios.firstOrNull { it.id == id } }
    val holdingsPortfolio = selectedPortfolio ?: portfolios.firstOrNull()
    val holdings = holdingsPortfolio?.holdings.orEmpty()

    val valuation = remember(holdings, stocks) {
        PortfolioValuationEngine.evaluateHoldings(holdings, stocks)
    }
    val portfolioSmartAlerts = remember(valuation) {
        PortfolioValuationEngine.evaluatePortfolioAlerts(valuation)
    }

    val pnlColor = if (valuation.totalNetPnlRial >= 0L) fin.bullish else fin.bearish
    val todayColor = if (valuation.totalTodayPnlRial >= 0L) fin.bullish else fin.bearish

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = fin.border,
                shape = RoundedCornerShape(20.dp)
            )
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .testTag("my_portfolio_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Fintech Wallet Hero Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(fin.brandHeader, fin.brandHeaderEnd)
                        )
                    )
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountBalanceWallet,
                        contentDescription = "پرتفوی من",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "پرتفوی من (سود و زیان لحظه‌ای)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (holdingsPortfolio != null) {
                            "سبد فعال: ${holdingsPortfolio.name} • ${holdings.size} نماد"
                        } else {
                            "دارایی‌های خود را ثبت کنید تا سود و زیان آنی محاسبه شود"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFC8DCF4),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = {
                        editingHolding = null
                        showHoldingEditor = true
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("add_my_holding_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("افزودن سهم", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Portfolio switcher chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "default_wl") {
                    FilterChip(
                        selected = selectedPortfolio == null,
                        onClick = { onSelectPortfolio(null) },
                        shape = RoundedCornerShape(50),
                        label = { Text("دیده‌بان اصلی", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
                items(portfolios, key = { it.id }) { portfolio ->
                    FilterChip(
                        selected = selectedPortfolio?.id == portfolio.id,
                        onClick = { onSelectPortfolio(portfolio.id) },
                        shape = RoundedCornerShape(50),
                        label = {
                            Text(
                                "${portfolio.name} (${portfolio.holdings.size})",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
                item(key = "add_portfolio_chip") {
                    FilterChip(
                        selected = false,
                        onClick = { showCreatePortfolioDialog = true },
                        shape = RoundedCornerShape(50),
                        leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("سبد جدید", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("create_portfolio_button")
                    )
                }
            }

            if (holdings.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .border(1.dp, fin.border, RoundedCornerShape(14.dp))
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "هنوز سهمی در پرتفوی من ثبت نشده است",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "با لمس «افزودن سهم»، نماد، تعداد و قیمت خرید خود را وارد کنید تا ارزش روز، سود و زیان خالص (با احتساب کارمزد بورس) و تغییر امروز به صورت خودکار محاسبه شود.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                // Live Valuation KPI Grid (2 rows of 2 equal-width cards)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PortfolioMetricBox(
                            label = "ارزش روز پرتفوی",
                            value = TseFormatter.rialToTomansCompact(valuation.totalMarketValueRial),
                            subValue = "خالص فروش: ${TseFormatter.rialToTomansCompact(valuation.totalNetLiquidationRial)}",
                            accent = fin.blueAccent,
                            containerColor = fin.blueSurface,
                            borderColor = fin.blueBorder,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("portfolio_total_value")
                        )
                        PortfolioMetricBox(
                            label = "سود / زیان کل (خالص)",
                            value = TseFormatter.rialToTomansCompact(valuation.totalNetPnlRial),
                            subValue = "${TseFormatter.percent(valuation.totalNetPnlPct)} پس از کارمزد",
                            accent = pnlColor,
                            containerColor = if (valuation.totalNetPnlRial >= 0L) fin.tealSurface else fin.roseSurface,
                            borderColor = if (valuation.totalNetPnlRial >= 0L) fin.tealBorder else fin.roseBorder,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("portfolio_total_pnl")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PortfolioMetricBox(
                            label = "بهای تمام‌شده خرید",
                            value = TseFormatter.rialToTomansCompact(valuation.totalCostWithFeeRial),
                            subValue = "${valuation.winnersCount} سودده • ${valuation.losersCount} زیان‌ده",
                            accent = fin.yellowAccent,
                            containerColor = fin.yellowSurface,
                            borderColor = fin.yellowBorder,
                            modifier = Modifier.weight(1f)
                        )
                        PortfolioMetricBox(
                            label = "سود / زیان امروز",
                            value = TseFormatter.rialToTomansCompact(valuation.totalTodayPnlRial),
                            subValue = TseFormatter.percent(valuation.totalTodayPnlPct),
                            accent = todayColor,
                            containerColor = if (valuation.totalTodayPnlRial >= 0L) fin.tealSurface else fin.roseSurface,
                            borderColor = if (valuation.totalTodayPnlRial >= 0L) fin.tealBorder else fin.roseBorder,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("portfolio_today_pnl")
                        )
                    }
                }

                // Allocation Bar
                val palette = listOf(fin.blueAccent, fin.bullish, fin.violetAccent, fin.yellowAccent, fin.roseAccent, fin.indigoAccent)
                val topAllocations = valuation.items.take(5)
                if (topAllocations.isNotEmpty() && valuation.totalMarketValueRial > 0L) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            horizontalArrangement = Arrangement.spacedBy(1.5.dp)
                        ) {
                            topAllocations.forEachIndexed { idx, item ->
                                val w = (item.portfolioWeightPct.toFloat() / 100f).coerceAtLeast(0.02f)
                                Box(
                                    modifier = Modifier
                                        .weight(w)
                                        .fillMaxHeight()
                                        .background(palette[idx % palette.size])
                                )
                            }
                            val restPct = (100.0 - topAllocations.sumOf { it.portfolioWeightPct }).coerceAtLeast(0.0)
                            if (restPct > 1.0) {
                                Box(
                                    modifier = Modifier
                                        .weight((restPct / 100.0).toFloat())
                                        .fillMaxHeight()
                                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                                )
                            }
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            topAllocations.forEachIndexed { idx, item ->
                                val dotColor = palette[idx % palette.size]
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                    Text(
                                        text = "${item.holding.symbol} ${TseFormatter.decimal(item.portfolioWeightPct, 0)}٪",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                // Portfolio-Aware Smart Alerts Radar + One-Tap Background Monitoring
                val liveMatchedCodes = valuation.items.mapNotNull { it.liveStock?.insCode }
                val activeMonitoredCount = liveMatchedCodes.count { it in alertRuleInsCodes }
                val allMonitored = liveMatchedCodes.isNotEmpty() && activeMonitoredCount == liveMatchedCodes.size

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .border(1.dp, fin.border, RoundedCornerShape(14.dp))
                        .padding(12.dp)
                        .testTag("portfolio_smart_alerts_section"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = null,
                                tint = fin.yellowAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "رادار هشدار سبد (${portfolioSmartAlerts.size} مورد)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (liveMatchedCodes.isNotEmpty()) {
                            TextButton(
                                onClick = { onEnablePortfolioAlerts(holdingsPortfolio?.id) },
                                modifier = Modifier.testTag("enable_portfolio_alerts_button")
                            ) {
                                Text(
                                    text = if (allMonitored) {
                                        "پایش پس‌زمینه فعال ($activeMonitoredCount)"
                                    } else {
                                        "فعال‌سازی پایش سبد"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (allMonitored) fin.bullish else fin.indigoAccent
                                )
                            }
                        }
                    }

                    if (portfolioSmartAlerts.isEmpty()) {
                        Text(
                            text = "در حال حاضر هشدار ریسک، خروج پول یا رویداد حساس روی دارایی‌های سبد مشاهده نشد.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        portfolioSmartAlerts.take(4).forEach { alert ->
                            val (alertColor, alertBg) = when (alert.kind) {
                                PortfolioAlertKind.PRE_DUMP_RISK -> fin.bearish to fin.roseSurface
                                PortfolioAlertKind.CORPORATE_EVENT -> fin.indigoAccent to fin.indigoSurface
                                PortfolioAlertKind.NEAR_BREAKEVEN -> fin.blueAccent to fin.blueSurface
                                PortfolioAlertKind.PROFIT_SURGE -> fin.bullish to fin.tealSurface
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(alertBg)
                                    .border(0.8.dp, alertColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    .clickable {
                                        valuation.items
                                            .firstOrNull { it.liveStock?.insCode == alert.insCode }
                                            ?.liveStock
                                            ?.let(onOpenSymbol)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (alert.kind.isWarning) Icons.Outlined.WarningAmber else Icons.Outlined.NotificationsActive,
                                    contentDescription = null,
                                    tint = alertColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = alert.messageFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Holdings rows
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    valuation.items.forEach { item ->
                        HoldingValuationRow(
                            item = item,
                            onOpen = { item.liveStock?.let(onOpenSymbol) },
                            onEdit = {
                                editingHolding = item.holding
                                showHoldingEditor = true
                            },
                            onDelete = {
                                holdingsPortfolio?.let { p ->
                                    onRemoveHolding(p.id, item.holding.insCode)
                                }
                            }
                        )
                    }
                }

                if (selectedPortfolio != null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { onDeletePortfolio(selectedPortfolio.id) }) {
                            Text("حذف سبد «${selectedPortfolio.name}»", color = fin.bearish)
                        }
                    }
                }
            }
        }
        }
    }

    if (showCreatePortfolioDialog) {
        var nameText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePortfolioDialog = false },
            shape = RoundedCornerShape(22.dp),
            title = { Text("ایجاد سبد سرمایه‌گذاری جدید", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text("نام سبد (مثلاً بلندمدت بنیادی)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (nameText.isNotBlank()) {
                            onCreatePortfolio(nameText.trim())
                            showCreatePortfolioDialog = false
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("ایجاد") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePortfolioDialog = false }) { Text("انصراف") }
            }
        )
    }

    if (showHoldingEditor) {
        HoldingEditorDialog(
            stocks = stocks,
            existingHoldings = holdings,
            initialHolding = editingHolding,
            onDismiss = {
                showHoldingEditor = false
                editingHolding = null
            },
            onSave = { symbolText, matchedStock, shares, buyPrice, mergeAvg ->
                onUpsertMyHolding(
                    holdingsPortfolio?.id,
                    symbolText,
                    matchedStock,
                    shares,
                    buyPrice,
                    mergeAvg
                )
                showHoldingEditor = false
                editingHolding = null
            }
        )
    }
}

@Composable
private fun PortfolioMetricBox(
    label: String,
    value: String,
    subValue: String,
    accent: Color,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
    borderColor: Color = accent.copy(alpha = 0.30f)
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            fontFamily = VazirmatnFamily,
            fontSize = 13.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subValue,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HoldingValuationRow(
    item: HoldingValuationItem,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val fin = LocalFinancialColors.current
    val isProfit = item.netPnlRial >= 0L
    val netColor = if (isProfit) fin.bullish else fin.bearish
    val dayColor = if (item.todayChangePct >= 0.0) fin.bullish else fin.bearish

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, fin.border, RoundedCornerShape(14.dp))
            .then(if (item.hasLiveQuote) Modifier.clickable(onClick = onOpen) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("portfolio_holding_${item.holding.symbol}"),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.holding.symbol,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (item.hasLiveQuote) {
                            "${TseFormatter.price(item.currentPrice)} (${TseFormatter.percent(item.todayChangePct)})"
                        } else {
                            "بدون مظنه زنده"
                        },
                        fontFamily = VazirmatnFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (item.hasLiveQuote) dayColor else fin.warning,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val momTag = item.liveStock?.momentumFlowTag
                Text(
                    text = buildString {
                        append("${item.feeClass.titleFa} • وزن ${TseFormatter.decimal(item.portfolioWeightPct, 0)}٪")
                        if (!momTag.isNullOrBlank()) append(" • $momTag")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (!momTag.isNullOrBlank()) fin.blueAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = TseFormatter.rialToTomansCompact(item.netPnlRial),
                    fontFamily = VazirmatnFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = netColor,
                    maxLines = 1
                )
                Text(
                    text = "${TseFormatter.percent(item.netPnlPct)} خالص",
                    fontFamily = VazirmatnFamily,
                    fontSize = 10.sp,
                    color = netColor,
                    maxLines = 1
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${TseFormatter.price(item.holding.shares)} سهم • خرید ${TseFormatter.price(item.holding.avgPrice)} • سربه‌سر ${TseFormatter.price(item.breakEvenPrice)}",
                fontFamily = VazirmatnFamily,
                fontSize = 10.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("edit_holding_${item.holding.symbol}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "ویرایش ${item.holding.symbol}",
                        tint = fin.blueAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_holding_${item.holding.symbol}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "حذف ${item.holding.symbol}",
                        tint = fin.bearish,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HoldingEditorDialog(
    stocks: List<StockSnapshot>,
    existingHoldings: List<PortfolioHolding>,
    initialHolding: PortfolioHolding?,
    onDismiss: () -> Unit,
    onSave: (
        symbolInput: String,
        matchedStock: StockSnapshot?,
        shares: Long,
        buyPrice: Long,
        mergeAverage: Boolean
    ) -> Unit
) {
    val fin = LocalFinancialColors.current
    val isEditing = initialHolding != null

    var symbolQuery by remember(initialHolding) { mutableStateOf(initialHolding?.symbol.orEmpty()) }
    var selectedStock by remember(initialHolding, stocks) {
        mutableStateOf(
            initialHolding?.let { h ->
                stocks.firstOrNull { it.insCode == h.insCode }
                    ?: PortfolioValuationEngine.findBestMatchingStock(h.symbol, stocks)
            }
        )
    }
    var sharesText by remember(initialHolding) {
        mutableStateOf(initialHolding?.shares?.toString() ?: "")
    }
    var buyPriceText by remember(initialHolding) {
        mutableStateOf(initialHolding?.avgPrice?.toString() ?: "")
    }
    var mergeAverage by remember { mutableStateOf(false) }

    val suggestions = remember(symbolQuery, stocks) {
        val norm = PortfolioValuationEngine.normalizePersianText(symbolQuery)
        if (norm.isEmpty()) {
            stocks.take(5)
        } else {
            stocks.filter { stock ->
                PortfolioValuationEngine.normalizePersianText(stock.symbol).contains(norm, ignoreCase = true) ||
                    PortfolioValuationEngine.normalizePersianText(stock.name).contains(norm, ignoreCase = true) ||
                    stock.insCode == norm
            }.take(6)
        }
    }

    val liveMatched = remember(selectedStock, symbolQuery, stocks) {
        selectedStock ?: PortfolioValuationEngine.findBestMatchingStock(symbolQuery, stocks)
    }

    val duplicateExisting = remember(liveMatched, symbolQuery, existingHoldings, isEditing) {
        if (isEditing) null
        else {
            val normInput = PortfolioValuationEngine.normalizePersianText(liveMatched?.symbol ?: symbolQuery)
            existingHoldings.firstOrNull {
                (liveMatched != null && it.insCode == liveMatched.insCode) ||
                    (normInput.isNotEmpty() && PortfolioValuationEngine.normalizePersianText(it.symbol).equals(normInput, ignoreCase = true))
            }
        }
    }

    val parsedShares = PortfolioValuationEngine.parsePositiveLongInput(sharesText)
    val parsedBuyPrice = PortfolioValuationEngine.parsePositiveLongInput(buyPriceText)
    val canSave = PortfolioValuationEngine.normalizePersianText(symbolQuery).isNotBlank() &&
        parsedShares != null && parsedBuyPrice != null

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = if (isEditing) "ویرایش دارایی ${initialHolding.symbol}" else "افزودن سهم به پرتفوی من",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedTextField(
                    value = symbolQuery,
                    onValueChange = { input ->
                        symbolQuery = input
                        val exact = stocks.firstOrNull {
                            PortfolioValuationEngine.normalizePersianText(it.symbol) ==
                                PortfolioValuationEngine.normalizePersianText(input)
                        }
                        selectedStock = exact
                    },
                    enabled = !isEditing,
                    label = { Text("نام نماد (مثلاً فولاد، فملی، عیار)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    trailingIcon = {
                        if (!isEditing && symbolQuery.isNotEmpty()) {
                            IconButton(onClick = {
                                symbolQuery = ""
                                selectedStock = null
                            }) {
                                Icon(Icons.Outlined.Close, contentDescription = "پاک کردن نماد")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("holding_symbol_input")
                )

                if (!isEditing && suggestions.isNotEmpty() && selectedStock == null) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(suggestions, key = { it.insCode }) { cand ->
                            val isUp = cand.lastChangePct >= 0.0
                            FilterChip(
                                selected = false,
                                shape = RoundedCornerShape(50),
                                onClick = {
                                    selectedStock = cand
                                    symbolQuery = cand.symbol
                                    if (buyPriceText.isBlank()) {
                                        buyPriceText = cand.lastPrice.toString()
                                    }
                                },
                                label = {
                                    Text(
                                        text = "${cand.symbol} • ${TseFormatter.price(cand.lastPrice)} (${TseFormatter.percent(cand.lastChangePct)})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isUp) fin.bullish else fin.bearish
                                    )
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = sharesText,
                    onValueChange = { sharesText = it },
                    label = { Text("تعداد سهام") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("holding_shares_input")
                )

                OutlinedTextField(
                    value = buyPriceText,
                    onValueChange = { buyPriceText = it },
                    label = { Text("قیمت خرید هر سهم (ریال)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    trailingIcon = {
                        if (liveMatched != null && liveMatched.lastPrice > 0L) {
                            TextButton(
                                onClick = { buyPriceText = liveMatched.lastPrice.toString() }
                            ) {
                                Text("لحظه‌ای", style = MaterialTheme.typography.labelSmall, color = fin.blueAccent)
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("holding_buy_price_input")
                )

                if (duplicateExisting != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(fin.blueSurface)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "میانگین‌گیری با موجودی قبلی",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 18.sp
                            )
                            Text(
                                text = "فعلی: ${TseFormatter.price(duplicateExisting.shares)} سهم @ ${TseFormatter.price(duplicateExisting.avgPrice)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 16.sp
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(checked = mergeAverage, onCheckedChange = { mergeAverage = it })
                    }
                }

                if (parsedShares != null && parsedBuyPrice != null) {
                    val feeClass = if (liveMatched != null) {
                        TseCommissionCalculator.classifyStock(liveMatched)
                    } else {
                        TseCommissionCalculator.classify(MarketBoard.BOURSE, symbolQuery, symbolQuery)
                    }
                    val currentPx = liveMatched?.lastPrice?.takeIf { it > 0L } ?: parsedBuyPrice
                    val costRial = parsedShares * parsedBuyPrice
                    val estNetPnl = TseCommissionCalculator.netPnlRial(parsedShares, parsedBuyPrice, currentPx, feeClass)
                    val pnlTint = if (estNetPnl >= 0L) fin.bullish else fin.bearish

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.AutoMirrored.Outlined.TrendingUp, contentDescription = null, tint = pnlTint, modifier = Modifier.size(16.dp))
                            Text(
                                text = "ارزش خرید: ${TseFormatter.rialToTomansCompact(costRial)}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        if (liveMatched != null) {
                            Text(
                                text = "خالص: ${TseFormatter.rialToTomansCompact(estNetPnl)}",
                                fontFamily = VazirmatnFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = pnlTint
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canSave,
                onClick = {
                    val sh = parsedShares ?: return@Button
                    val px = parsedBuyPrice ?: return@Button
                    onSave(symbolQuery.trim(), selectedStock, sh, px, mergeAverage)
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("save_holding_button")
            ) {
                Text(if (isEditing) "ثبت تغییرات" else "ذخیره در پرتفوی")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}
