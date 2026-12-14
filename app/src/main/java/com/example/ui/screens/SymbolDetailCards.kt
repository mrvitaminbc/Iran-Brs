package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AlertRuleEntity
import com.example.domain.CorporateActionCalculator
import com.example.domain.SignalAndRadarEngine
import com.example.model.BacktestSummary
import com.example.model.CodalNotice
import com.example.model.MultiDayFlowSummary
import com.example.model.StockSnapshot
import com.example.ui.components.TseFormatter
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.VazirmatnFamily

@Composable
fun BacktestPerformanceCard(backtest: BacktestSummary, modifier: Modifier = Modifier) {
    val fin = LocalFinancialColors.current
    val accent = if (backtest.winRatePct >= 55.0) fin.bullish else if (backtest.winRatePct >= 40.0) fin.indigoAccent else fin.bearish

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.History, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = "اعتبارسنجی تاریخی (${backtest.evaluatedDays} روز)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accent)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (backtest.totalTrades > 0) "نرخ برد ${TseFormatter.decimal(backtest.winRatePct, 0)}٪" else "بدون الگوی تاریخی",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        lineHeight = 18.sp
                    )
                }
            }

            if (backtest.totalTrades > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .border(1.dp, fin.border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MiniStat("تعداد معاملات", "${backtest.totalTrades}", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    MiniStat("معاملات موفق", "${backtest.winningTrades}", fin.bullish, Modifier.weight(1f))
                    MiniStat(
                        "میانگین بازده",
                        TseFormatter.percent(backtest.avgReturnPct),
                        if (backtest.avgReturnPct >= 0) fin.bullish else fin.bearish,
                        Modifier.weight(1f)
                    )
                    MiniStat("حداکثر افت", "-${TseFormatter.decimal(backtest.maxDrawdownPct, 1)}٪", fin.warning, Modifier.weight(1f))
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
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Timeline, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                }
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, fin.border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MiniStat(
                    "خالص ۳ روزه",
                    SignalAndRadarEngine.formatTomansShort(net3MT),
                    if (net3MT >= 0) fin.bullish else fin.bearish,
                    Modifier.weight(1f)
                )
                MiniStat(
                    "خالص ۵ روزه",
                    SignalAndRadarEngine.formatTomansShort(net5MT),
                    if (net5MT >= 0) fin.bullish else fin.bearish,
                    Modifier.weight(1f)
                )
                MiniStat(
                    "قدرت ۳ روزه",
                    TseFormatter.decimal(summary.avgBuyerPower3D),
                    if (summary.avgBuyerPower3D >= 1.3) fin.bullish else MaterialTheme.colorScheme.onSurface,
                    Modifier.weight(1f)
                )
                MiniStat(
                    "ورود متوالی",
                    "${summary.consecutiveInflowDays} روز",
                    fin.blueAccent,
                    Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CodalNoticesCard(notices: List<CodalNotice>, modifier: Modifier = Modifier) {
    val fin = LocalFinancialColors.current
    val uriHandler = LocalUriHandler.current

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(fin.yellowAccent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Description, contentDescription = null, tint = fin.yellowAccent, modifier = Modifier.size(18.dp))
                }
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
                    val tagColor = if (notice.isHighImpact || notice.isAssemblyOrCapitalEvent) fin.roseAccent else fin.blueAccent
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(1.dp, fin.border, RoundedCornerShape(12.dp))
                            .then(
                                if (!notice.url.isNullOrBlank()) {
                                    Modifier.clickable { runCatching { uriHandler.openUri(notice.url) } }
                                } else Modifier
                            )
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = notice.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tagColor,
                                    fontWeight = FontWeight.Bold
                                )
                                if (notice.isAssemblyOrCapitalEvent) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(fin.roseSurface)
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "مجمع / سرمایه",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 9.sp,
                                            color = fin.roseAccent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (notice.publishDateTime.isNotBlank()) {
                                    Text(
                                        text = TseFormatter.toPersianDigits(notice.publishDateTime),
                                        fontFamily = VazirmatnFamily,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!notice.url.isNullOrBlank()) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "مشاهده در کدال",
                                        tint = fin.blueAccent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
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
fun CorporateActionReopenCard(
    defaultPreClosePrice: Long,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    var expanded by remember { mutableStateOf(false) }
    var preCloseText by remember(defaultPreClosePrice) { mutableStateOf(defaultPreClosePrice.coerceAtLeast(100L).toString()) }
    var dpsText by remember { mutableStateOf("0") }
    var cashIncText by remember { mutableStateOf("0") }
    var bonusIncText by remember { mutableStateOf("50") }

    val preClose = preCloseText.toLongOrNull() ?: defaultPreClosePrice
    val dps = dpsText.toLongOrNull() ?: 0L
    val cashPct = cashIncText.toDoubleOrNull() ?: 0.0
    val bonusPct = bonusIncText.toDoubleOrNull() ?: 0.0

    val result = remember(preClose, dps, cashPct, bonusPct) {
        CorporateActionCalculator.calculateTheoreticalReopen(
            preClosePrice = preClose,
            dpsRial = dps,
            cashIncreasePct = cashPct,
            bonusIncreasePct = bonusPct
        )
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .testTag("corporate_action_card_toggle"),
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
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(fin.indigoAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Calculate, contentDescription = null, tint = fin.indigoAccent, modifier = Modifier.size(18.dp))
                    }
                    Column {
                        Text(
                            text = "ماشین‌حساب قیمت تئوریک بازگشایی مجمع",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "تعدیل DPS، سود انباشته/جایزه و آورده نقدی + حق‌تقدم",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = "باز و بسته کردن ماشین حساب مجمع",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = preCloseText,
                            onValueChange = { preCloseText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("قیمت قبل مجمع (ریال)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = dpsText,
                            onValueChange = { dpsText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("سود نقدی DPS (ریال)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = bonusIncText,
                            onValueChange = { bonusIncText = it },
                            label = { Text("افزایش از انباشته/تجدید (٪)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cashIncText,
                            onValueChange = { cashIncText = it },
                            label = { Text("آورده نقدی/مطالبات (٪)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(fin.blueSurface)
                            .border(1.dp, fin.blueBorder, RoundedCornerShape(14.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MiniStat(
                            "قیمت تئوریک سهم",
                            "${TseFormatter.price(result.theoreticalPrice)} ریال",
                            fin.blueAccent,
                            Modifier.weight(1f)
                        )
                        if (result.cashIncreasePct > 0.0) {
                            MiniStat(
                                "قیمت حق‌تقدم",
                                "${TseFormatter.price(result.rightShareTheoreticalPrice)} ریال",
                                fin.bullish,
                                Modifier.weight(1f)
                            )
                        }
                        MiniStat(
                            "درصد تعدیل",
                            TseFormatter.percent(result.priceAdjustmentPct),
                            if (result.priceAdjustmentPct >= 0.0) fin.bullish else fin.warning,
                            Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AlertRuleEditorDialog(
    initialInsCode: String,
    initialSymbol: String,
    initialPrice: Long,
    existingRule: AlertRuleEntity? = null,
    selectableStocks: List<StockSnapshot> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (
        insCode: String,
        symbol: String,
        minPumpScore: Int,
        minSignalScore: Int,
        targetAbove: Long,
        targetBelow: Long,
        minVolRatio: Double,
        notifyBlock: Boolean,
        notifyQueue: Boolean
    ) -> Unit
) {
    val fin = LocalFinancialColors.current
    var chosenInsCode by remember(initialInsCode) { mutableStateOf(existingRule?.insCode ?: initialInsCode) }
    var chosenSymbol by remember(initialSymbol) { mutableStateOf(existingRule?.symbol ?: initialSymbol) }
    var stockMenuExpanded by remember { mutableStateOf(false) }

    var aboveText by remember(existingRule, initialPrice) {
        val defAbove = existingRule?.targetPriceAbove?.takeIf { it > 0L }
            ?: (if (initialPrice > 0L) (initialPrice * 1.05).toLong() else 0L)
        mutableStateOf(if (defAbove > 0L) defAbove.toString() else "")
    }
    var belowText by remember(existingRule, initialPrice) {
        val defBelow = existingRule?.targetPriceBelow?.takeIf { it > 0L }
            ?: (if (initialPrice > 0L) (initialPrice * 0.95).toLong() else 0L)
        mutableStateOf(if (defBelow > 0L) defBelow.toString() else "")
    }
    var volRatioText by remember(existingRule) {
        val v = existingRule?.minVolumeRatio ?: 2.0
        mutableStateOf(if (v > 0.0) v.toString() else "")
    }
    var pumpText by remember(existingRule) { mutableStateOf((existingRule?.minPumpScore ?: 65).toString()) }
    var signalText by remember(existingRule) { mutableStateOf((existingRule?.minSignalScore ?: 72).toString()) }
    var notifyBlock by remember(existingRule) { mutableStateOf(existingRule?.notifyOnBlockTrade ?: true) }
    var notifyQueue by remember(existingRule) { mutableStateOf(existingRule?.notifyOnQueueBreak ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = fin.yellowAccent)
                Text(
                    text = "تنظیم هشدار هوشمند ($chosenSymbol)",
                    fontWeight = FontWeight.Bold,
                    lineHeight = 24.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (selectableStocks.isNotEmpty() && existingRule == null) {
                    Box {
                        OutlinedButton(
                            onClick = { stockMenuExpanded = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("نماد انتخابی: $chosenSymbol")
                        }
                        DropdownMenu(
                            expanded = stockMenuExpanded,
                            onDismissRequest = { stockMenuExpanded = false }
                        ) {
                            selectableStocks.take(40).forEach { stock ->
                                DropdownMenuItem(
                                    text = { Text("${stock.symbol} • ${TseFormatter.price(stock.lastPrice)} ریال") },
                                    onClick = {
                                        chosenInsCode = stock.insCode
                                        chosenSymbol = stock.symbol
                                        if (stock.lastPrice > 0L) {
                                            aboveText = (stock.lastPrice * 1.05).toLong().toString()
                                            belowText = (stock.lastPrice * 0.95).toLong().toString()
                                        }
                                        stockMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = aboveText,
                        onValueChange = { aboveText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("عبور از سقف (ریال)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = belowText,
                        onValueChange = { belowText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("افت به کف (ریال)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = volRatioText,
                        onValueChange = { volRatioText = it },
                        label = { Text("جهش حجم (برابر میانگین)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = signalText,
                        onValueChange = { signalText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("حداقل امتیاز ارزندگی") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = pumpText,
                    onValueChange = { pumpText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("حداقل احتمال پامپ (٪)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("هشدار معامله بلوکی و حجم درشت", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = notifyBlock, onCheckedChange = { notifyBlock = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("هشدار صف‌شکنی و چرخش عمق", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = notifyQueue, onCheckedChange = { notifyQueue = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pump = (pumpText.toIntOrNull() ?: 65).coerceIn(0, 100)
                    val signal = (signalText.toIntOrNull() ?: 72).coerceIn(0, 100)
                    val above = (aboveText.toLongOrNull() ?: 0L).coerceAtLeast(0L)
                    val below = (belowText.toLongOrNull() ?: 0L).coerceAtLeast(0L)
                    val volRatio = (volRatioText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 1000.0)
                    onSave(
                        chosenInsCode,
                        chosenSymbol,
                        pump,
                        signal,
                        above,
                        below,
                        volRatio,
                        notifyBlock,
                        notifyQueue
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("save_alert_rule_dialog_button")
            ) {
                Text("ذخیره هشدار")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("انصراف")
            }
        }
    )
}

@Composable
private fun MiniStat(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 10.sp,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = TseFormatter.toPersianDigits(value),
            fontFamily = VazirmatnFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = color,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
