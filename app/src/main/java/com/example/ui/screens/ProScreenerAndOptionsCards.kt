package com.example.ui.screens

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BlockTradeItem
import com.example.model.CustomScreenerStrategy
import com.example.model.OptionContractItem
import com.example.model.OptionKind
import com.example.model.OptionsMarketSummary
import com.example.model.ScreenerCondition
import com.example.model.ScreenerMetric
import com.example.model.ScreenerOperator
import com.example.ui.components.TseFormatter
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinancialColors

@Composable
fun CustomScreenerHeaderCard(
    strategies: List<CustomScreenerStrategy>,
    selectedStrategyId: Long,
    matchedCount: Int,
    onSelectStrategy: (Long) -> Unit,
    onSaveStrategy: (String, List<ScreenerCondition>, Boolean) -> Unit,
    onDeleteStrategy: (Long) -> Unit
) {
    val fin = LocalFinancialColors.current
    var showBuilderDialog by remember { mutableStateOf(false) }

    val activeStrategy = strategies.firstOrNull { it.id == selectedStrategyId } ?: strategies.firstOrNull()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.FilterAlt, contentDescription = null, tint = ElectricCyan)
                    Text("فیلترساز اختصاصی معامله‌گر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { showBuilderDialog = true },
                    modifier = Modifier.testTag("open_screener_builder_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ساخت فیلتر", style = MaterialTheme.typography.labelMedium)
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(strategies, key = { it.id }) { strat ->
                    val selected = strat.id == activeStrategy?.id
                    FilterChip(
                        selected = selected,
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
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "شرط‌های فعال (${matchedCount} نماد منطبق):",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan,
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

@Composable
private fun ScreenerBuilderDialog(
    onDismiss: () -> Unit,
    onSave: (String, List<ScreenerCondition>, Boolean) -> Unit
) {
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
                    modifier = Modifier.fillMaxWidth()
                )

                Text("شرط‌های فعلی (${draftConditions.size}):", style = MaterialTheme.typography.labelMedium)
                draftConditions.forEachIndexed { idx, cond ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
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
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = "حذف شرط", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                Text("افزودن شرط جدید:", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ScreenerMetric.entries) { m ->
                        FilterChip(
                            selected = selectedMetric == m,
                            onClick = { selectedMetric = m },
                            label = { Text(m.titleFa, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScreenerOperator.entries.forEach { op ->
                        FilterChip(
                            selected = selectedOperator == op,
                            onClick = { selectedOperator = op },
                            label = { Text("${op.titleFa} (${op.symbol})", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    OutlinedTextField(
                        value = thresholdText,
                        onValueChange = { thresholdText = it },
                        label = { Text("مقدار (${selectedMetric.unitFa})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedButton(
                    onClick = {
                        val valDouble = thresholdText.toDoubleOrNull() ?: return@OutlinedButton
                        draftConditions.add(ScreenerCondition(selectedMetric, selectedOperator, valDouble))
                    },
                    modifier = Modifier.fillMaxWidth()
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
                modifier = Modifier.minimumInteractiveComponentSize()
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
    onSelectKind: (OptionKind?) -> Unit
) {
    val fin = LocalFinancialColors.current
    val pcrColor = when {
        summary.putCallRatio < 0.45 -> fin.bullish
        summary.putCallRatio > 0.95 -> fin.bearish
        else -> ElectricCyan
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, pcrColor.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("تابلوی اختیار معامله (Put/Call)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "PCR: ${TseFormatter.decimal(summary.putCallRatio, 2)}",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    color = pcrColor
                )
            }
            Text(summary.sentimentLabel, style = MaterialTheme.typography.bodySmall, color = pcrColor)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("ارزش کل Call", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(TseFormatter.marketValueCompact(summary.callValueRial), fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = fin.bullish)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("ارزش کل Put", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(TseFormatter.marketValueCompact(summary.putValueRial), fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = fin.bearish)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedKind == null,
                    onClick = { onSelectKind(null) },
                    label = { Text("همه (${summary.contracts.size})", style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = selectedKind == OptionKind.CALL,
                    onClick = { onSelectKind(OptionKind.CALL) },
                    label = { Text("Call", style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = selectedKind == OptionKind.PUT,
                    onClick = { onSelectKind(OptionKind.PUT) },
                    label = { Text("Put", style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
    }
}

@Composable
fun OptionContractCard(contract: OptionContractItem) {
    val fin = LocalFinancialColors.current
    val isCall = contract.kind == OptionKind.CALL
    val accent = if (isCall) fin.bullish else fin.bearish

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(contract.symbol, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(accent.copy(alpha = 0.16f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(if (isCall) "CALL" else "PUT", fontSize = 10.sp, color = accent, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    text = "اهرم ${TseFormatter.decimal(contract.impliedLeverage, 1)}x",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = ElectricCyan,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "دارایی پایه: ${contract.underlyingSymbol} • سررسید: ${contract.expiryDate}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("اعمال: ${TseFormatter.price(contract.strikePrice)}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp)
                Text("پرمیوم: ${TseFormatter.price(contract.premiumPrice)}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = accent)
                Text("ارزش: ${TseFormatter.marketValueCompact(contract.valueRial)}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun BlockTradeCard(item: BlockTradeItem, onClick: (() -> Unit)? = null) {
    val fin = LocalFinancialColors.current
    val chgColor = if (item.changePct >= 0) fin.bullish else fin.bearish

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, ElectricCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(item.symbol, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(ElectricCyan.copy(alpha = 0.14f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(item.tag, fontSize = 10.sp, color = ElectricCyan, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    text = TseFormatter.percent(item.changePct),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = chgColor
                )
            }
            Text(item.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("قیمت: ${TseFormatter.price(item.price)}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp)
                Text("حجم: ${TseFormatter.volumeShort(item.volume)}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp)
                Text("ارزش: ${TseFormatter.marketValueCompact(item.valueRial)}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = ElectricCyan, fontWeight = FontWeight.Bold)
            }
        }
    }
}
