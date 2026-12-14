package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material3.CircularProgressIndicator
import com.example.domain.OptionsAndEtfAnalyzer
import com.example.domain.TseCommissionCalculator
import com.example.model.BlockTradeItem
import com.example.model.CustomScreenerStrategy
import com.example.model.EtfCategory
import com.example.model.OptionContractItem
import com.example.model.OptionKind
import com.example.model.OptionsMarketSummary
import com.example.model.ScreenerBacktestResult
import com.example.model.ScreenerCondition
import com.example.model.ScreenerMetric
import com.example.model.ScreenerOperator
import com.example.model.StockSnapshot
import com.example.ui.components.TseFormatter
import com.example.ui.components.pressBounceClickable
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.VazirmatnFamily

@Composable
fun CustomScreenerHeaderCard(
    strategies: List<CustomScreenerStrategy>,
    selectedStrategyId: Long,
    matchedCount: Int,
    backtestResult: ScreenerBacktestResult? = null,
    isRunningBacktest: Boolean = false,
    onRunBacktest: () -> Unit = {},
    onSelectStrategy: (Long) -> Unit,
    onSaveStrategy: (String, List<ScreenerCondition>, Boolean) -> Unit,
    onDeleteStrategy: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    var showBuilderDialog by remember { mutableStateOf(false) }

    val activeStrategy = strategies.firstOrNull { it.id == selectedStrategyId } ?: strategies.firstOrNull()

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(20.dp))
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(fin.blueAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.FilterAlt, contentDescription = null, tint = fin.blueAccent, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = "فیلترساز اختصاصی معامله‌گر",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = { showBuilderDialog = true },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("open_screener_builder_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ساخت فیلتر", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(strategies, key = { it.id }) { strat ->
                    val selected = strat.id == activeStrategy?.id
                    FilterChip(
                        selected = selected,
                        shape = RoundedCornerShape(50),
                        onClick = { onSelectStrategy(strat.id) },
                        label = { Text(strat.name, style = MaterialTheme.typography.labelMedium) },
                        trailingIcon = if (strat.id > 0L) {
                            {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "حذف فیلتر",
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { onDeleteStrategy(strat.id) }
                                )
                            }
                        } else null
                    )
                }
            }

            if (activeStrategy != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .border(0.75.dp, fin.blueBorder.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "شرط‌های فعال (${matchedCount} نماد منطبق):",
                        style = MaterialTheme.typography.labelMedium,
                        color = fin.blueAccent,
                        fontWeight = FontWeight.Bold
                    )
                    activeStrategy.conditions.forEach { cond ->
                        Text(
                            text = "• ${cond.metric.titleFa} ${cond.operator.symbol} ${TseFormatter.decimal(cond.threshold, 1)} ${cond.metric.unitFa}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (activeStrategy.onlyCodeToCode) {
                        Text("• فقط نمادهای دارای کدبه‌کد یا صف‌شکنی", style = MaterialTheme.typography.bodySmall, color = fin.bullish)
                    }
                }

                FilledTonalButton(
                    onClick = onRunBacktest,
                    enabled = !isRunningBacktest,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("run_screener_backtest_button")
                ) {
                    if (isRunningBacktest) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = fin.blueAccent)
                        Spacer(Modifier.width(8.dp))
                        Text("در حال اجرای بک‌تست تاریخی...")
                    } else {
                        Icon(Icons.Outlined.Analytics, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("اجرای بک‌تست فیلتر روی سابقه ۹۰ روزه")
                    }
                }

                if (backtestResult != null) {
                    val excessColor = if (backtestResult.excessReturnPct >= 0.0) fin.bullish else fin.bearish
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(fin.yellowSurface)
                            .border(1.dp, fin.yellowBorder, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "نتیجه بک‌تست (${backtestResult.testedSymbolsCount} نماد • ${backtestResult.totalSignals} موقعیت)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = fin.yellowAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "برتری: ${TseFormatter.percent(backtestResult.excessReturnPct)}",
                                fontFamily = VazirmatnFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = excessColor,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("نرخ برد", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${TseFormatter.decimal(backtestResult.winRatePct, 0)}٪",
                                    fontFamily = VazirmatnFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = if (backtestResult.winRatePct >= 50.0) fin.bullish else fin.warning,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("میانگین خالص", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    TseFormatter.percent(backtestResult.avgReturnPct),
                                    fontFamily = VazirmatnFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = if (backtestResult.avgReturnPct >= 0.0) fin.bullish else fin.bearish,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("بازده معیار", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    TseFormatter.percent(backtestResult.benchmarkReturnPct),
                                    fontFamily = VazirmatnFamily,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Text("حداکثر افت", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "-${TseFormatter.decimal(backtestResult.maxDrawdownPct, 1)}٪",
                                    fontFamily = VazirmatnFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = fin.warning,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        if (backtestResult.topSymbols.isNotEmpty()) {
                            Text(
                                text = "برترین نمادها در بک‌تست: ${backtestResult.topSymbols.joinToString("، ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBuilderDialog) {
        ScreenerBuilderDialog(
            onDismiss = { showBuilderDialog = false },
            onSave = { name, conds, codeToCode ->
                onSaveStrategy(name, conds, codeToCode)
                showBuilderDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScreenerBuilderDialog(
    onDismiss: () -> Unit,
    onSave: (String, List<ScreenerCondition>, Boolean) -> Unit
) {
    val fin = LocalFinancialColors.current
    var name by remember { mutableStateOf("") }
    var onlyCodeToCode by remember { mutableStateOf(false) }
    val draftConditions = remember {
        mutableStateListOf(
            ScreenerCondition(ScreenerMetric.BUYER_POWER, ScreenerOperator.GTE, 1.6),
            ScreenerCondition(ScreenerMetric.VOLUME_RATIO, ScreenerOperator.GTE, 1.4)
        )
    }
    var selectedMetric by remember { mutableStateOf(ScreenerMetric.NET_MONEY_MT) }
    var selectedOperator by remember { mutableStateOf(ScreenerOperator.GTE) }
    var thresholdText by remember { mutableStateOf("300") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = { Text("ساخت فیلتر اختصاصی جدید", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("نام استراتژی (مثلاً: شکار صف‌شکنی)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("شرط‌های فعلی (${draftConditions.size}):", style = MaterialTheme.typography.labelMedium)
                draftConditions.forEachIndexed { idx, cond ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${cond.metric.titleFa} ${cond.operator.symbol} ${cond.threshold}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        if (draftConditions.size > 1) {
                            IconButton(
                                onClick = { draftConditions.removeAt(idx) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = "حذف شرط", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                Text("افزودن شرط جدید:", style = MaterialTheme.typography.labelMedium, color = fin.blueAccent)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ScreenerMetric.entries) { m ->
                        FilterChip(
                            selected = selectedMetric == m,
                            shape = RoundedCornerShape(50),
                            onClick = { selectedMetric = m },
                            label = { Text(m.titleFa, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ScreenerOperator.entries.forEach { op ->
                            FilterChip(
                                selected = selectedOperator == op,
                                shape = RoundedCornerShape(50),
                                onClick = { selectedOperator = op },
                                label = { Text("${op.titleFa} (${op.symbol})", style = MaterialTheme.typography.labelSmall, lineHeight = 17.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = thresholdText,
                        onValueChange = { thresholdText = it },
                        label = { Text("مقدار (${selectedMetric.unitFa})") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedButton(
                    onClick = {
                        val valDouble = thresholdText.toDoubleOrNull() ?: return@OutlinedButton
                        draftConditions.add(ScreenerCondition(selectedMetric, selectedOperator, valDouble))
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("افزودن شرط به لیست")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("فقط نمادهای کدبه‌کد / صف‌شکنی", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = onlyCodeToCode, onCheckedChange = { onlyCodeToCode = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeName = name.ifBlank { "فیلتر سفارشی من" }
                    onSave(safeName, draftConditions.toList(), onlyCodeToCode)
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("ذخیره و اجرا")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )
}

@Composable
fun OptionsSentimentHeaderCard(
    summary: OptionsMarketSummary,
    selectedKind: OptionKind?,
    onSelectKind: (OptionKind?) -> Unit,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    availableUnderlyings: List<String> = emptyList(),
    selectedUnderlying: String? = null,
    onSelectUnderlying: (String?) -> Unit = {},
    filteredCount: Int = summary.contracts.size,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val pcrColor = when {
        summary.putCallRatio < 0.45 -> fin.bullish
        summary.putCallRatio > 0.95 -> fin.bearish
        else -> fin.indigoAccent
    }

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(20.dp))
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "تابلوی اختیار معامله (Put/Call)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(pcrColor.copy(alpha = 0.14f))
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "PCR: ${TseFormatter.decimal(summary.putCallRatio, 2)}",
                        fontFamily = VazirmatnFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = pcrColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Text(
                text = "${summary.sentimentLabel} • نمایش $filteredCount از ${summary.contracts.size} قرارداد",
                style = MaterialTheme.typography.bodySmall,
                color = pcrColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("ارزش کل Call", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(TseFormatter.marketValueCompact(summary.callValueRial), fontFamily = VazirmatnFamily, fontWeight = FontWeight.Bold, color = fin.bullish, maxLines = 1, softWrap = false)
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text("ارزش کل Put", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(TseFormatter.marketValueCompact(summary.putValueRial), fontFamily = VazirmatnFamily, fontWeight = FontWeight.Bold, color = fin.bearish, maxLines = 1, softWrap = false)
                }
            }
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text("جستجوی قرارداد آپشن یا دارایی پایه (مثلاً ضهرم، فولاد، اهرم)...", style = MaterialTheme.typography.bodySmall)
                },
                leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = "جستجوی آپشن")
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "پاک کردن")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("options_search_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedKind == null,
                    shape = RoundedCornerShape(50),
                    onClick = { onSelectKind(null) },
                    label = { Text("همه (${summary.contracts.size})", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("option_kind_all")
                )
                FilterChip(
                    selected = selectedKind == OptionKind.CALL,
                    shape = RoundedCornerShape(50),
                    onClick = { onSelectKind(OptionKind.CALL) },
                    label = { Text("Call (خرید)", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("option_kind_call")
                )
                FilterChip(
                    selected = selectedKind == OptionKind.PUT,
                    shape = RoundedCornerShape(50),
                    onClick = { onSelectKind(OptionKind.PUT) },
                    label = { Text("Put (فروش)", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("option_kind_put")
                )
            }
            if (availableUnderlyings.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedUnderlying == null,
                            shape = RoundedCornerShape(50),
                            onClick = { onSelectUnderlying(null) },
                            label = { Text("همه دارایی‌های پایه", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    items(availableUnderlyings) { ua ->
                        FilterChip(
                            selected = selectedUnderlying == ua,
                            shape = RoundedCornerShape(50),
                            onClick = { onSelectUnderlying(if (selectedUnderlying == ua) null else ua) },
                            label = { Text(ua, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OptionContractCard(
    contract: OptionContractItem,
    onClick: () -> Unit = {},
    onOpenUnderlying: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val isCall = contract.kind == OptionKind.CALL
    val accent = if (isCall) fin.bullish else fin.bearish

    ElevatedCard(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("option_card_${contract.symbol}")
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, fin.border, RoundedCornerShape(18.dp))
            .pressBounceClickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = contract.symbol,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(accent.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(if (isCall) "CALL" else "PUT", fontSize = 10.sp, color = accent, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
                Text(
                    text = "اهرم ${TseFormatter.decimal(contract.impliedLeverage, 1)}x",
                    fontFamily = VazirmatnFamily,
                    fontSize = 11.sp,
                    color = fin.blueAccent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "دارایی پایه: ${contract.underlyingSymbol} • سررسید: ${contract.expiryDate}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (onOpenUnderlying != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(fin.blueSurface)
                            .border(0.75.dp, fin.blueBorder, RoundedCornerShape(50))
                            .clickable(onClick = onOpenUnderlying)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "سهم پایه",
                            fontSize = 10.sp,
                            color = fin.blueAccent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "اعمال: ${TseFormatter.price(contract.strikePrice)}",
                    fontFamily = VazirmatnFamily,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "پرمیوم: ${TseFormatter.price(contract.premiumPrice)}",
                    fontFamily = VazirmatnFamily,
                    fontSize = 11.sp,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "ارزش: ${TseFormatter.marketValueCompact(contract.valueRial)}",
                    fontFamily = VazirmatnFamily,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "موقعیت باز: ${TseFormatter.volumeShort(contract.openInterest)} • حجم: ${TseFormatter.volumeShort(contract.volume)}",
                    fontFamily = VazirmatnFamily,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "عمق بازار و جزئیات ←",
                    style = MaterialTheme.typography.labelSmall,
                    color = fin.blueAccent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun BlockTradeCard(
    item: BlockTradeItem,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val chgColor = if (item.changePct >= 0) fin.bullish else fin.bearish

    ElevatedCard(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, fin.border, RoundedCornerShape(18.dp))
            .then(if (onClick != null) Modifier.pressBounceClickable(onClick = onClick) else Modifier)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.symbol,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(fin.blueSurface)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(item.tag, fontSize = 10.sp, color = fin.blueAccent, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
                Text(
                    text = TseFormatter.percent(item.changePct),
                    fontFamily = VazirmatnFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = chgColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("قیمت: ${TseFormatter.price(item.price)}", fontFamily = VazirmatnFamily, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text("حجم: ${TseFormatter.volumeShort(item.volume)}", fontFamily = VazirmatnFamily, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                Text("ارزش: ${TseFormatter.marketValueCompact(item.valueRial)}", fontFamily = VazirmatnFamily, fontSize = 11.sp, color = fin.blueAccent, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun EtfBubbleHeaderCard(
    etfStocks: List<StockSnapshot>,
    selectedCategory: EtfCategory,
    onSelectCategory: (EtfCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val withNav = etfStocks.filter { it.etfNavBubblePct != null }
    val avgBubble = if (withNav.isNotEmpty()) withNav.mapNotNull { it.etfNavBubblePct }.average() else 0.0
    val discountCount = withNav.count { (it.etfNavBubblePct ?: 0.0) <= -0.5 }
    val bubbleCount = withNav.count { (it.etfNavBubblePct ?: 0.0) >= 1.5 }

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "تابلوی حباب و آربیتراژ صندوق‌ها (ETF)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "میانگین: ${TseFormatter.percent(avgBubble)}",
                    fontFamily = VazirmatnFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (avgBubble <= 0.0) fin.bullish else fin.warning,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Text(
                text = "مرتب‌سازی بر اساس بیشترین تخفیف قیمتی نسبت به NAV ابطال • تخفیف‌دار: $discountCount | دارای حباب: $bubbleCount",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EtfCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        shape = RoundedCornerShape(50),
                        onClick = { onSelectCategory(cat) },
                        label = { Text(cat.titleFa, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("etf_cat_${cat.name.lowercase()}")
                    )
                }
            }
        }
    }
}

@Composable
fun EtfBubbleScannerCard(
    stock: StockSnapshot,
    category: EtfCategory = OptionsAndEtfAnalyzer.classifyEtfCategory(stock),
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val bubble = stock.etfNavBubblePct
    val navColor = when {
        bubble == null -> MaterialTheme.colorScheme.onSurfaceVariant
        bubble <= -0.8 -> fin.bullish
        bubble >= 1.5 -> fin.bearish
        else -> fin.yellowAccent
    }
    val cardSurface = when {
        bubble != null && bubble <= -0.8 -> fin.tealSurface
        bubble != null && bubble >= 1.5 -> fin.roseSurface
        else -> fin.yellowSurface
    }
    val cardBorder = when {
        bubble != null && bubble <= -0.8 -> fin.tealBorder
        bubble != null && bubble >= 1.5 -> fin.roseBorder
        else -> fin.yellowBorder
    }
    val feeClass = remember(stock.insCode, stock.board, stock.symbol, stock.name) {
        TseCommissionCalculator.classifyStock(stock)
    }

    ElevatedCard(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, fin.border, RoundedCornerShape(18.dp))
            .pressBounceClickable(onClick = onClick)
            .testTag("etf_bubble_card_${stock.symbol}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stock.symbol,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(fin.blueSurface)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(category.titleFa, fontSize = 10.sp, color = fin.blueAccent, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
                Text(
                    text = if (bubble != null) {
                        if (bubble >= 0.0) "حباب +${TseFormatter.decimal(bubble, 2)}٪"
                        else "تخفیف ${TseFormatter.decimal(bubble, 2)}٪"
                    } else "NAV نامشخص",
                    fontFamily = VazirmatnFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = navColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Text(
                text = "${stock.name} • کارمزد رفت‌وبرگشت: ${TseFormatter.decimal(feeClass.roundTripPct, 2)}٪",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("تابلو: ${TseFormatter.price(stock.lastPrice)}", fontFamily = VazirmatnFamily, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(
                    text = "NAV: ${stock.etfCancelNav?.let { TseFormatter.price(it) } ?: "--"}",
                    fontFamily = VazirmatnFamily,
                    fontSize = 11.sp,
                    color = fin.blueAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = TseFormatter.percent(stock.lastChangePct),
                    fontFamily = VazirmatnFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (stock.lastChangePct >= 0.0) fin.bullish else fin.bearish,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.75f)
                )
            }
        }
    }
}

