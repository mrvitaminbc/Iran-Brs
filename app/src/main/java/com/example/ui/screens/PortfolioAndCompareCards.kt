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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.TseCommissionCalculator
import com.example.model.JournalPerformanceSummary
import com.example.model.JournalTradeStatus
import com.example.model.MarketBoard
import com.example.model.StockSnapshot
import com.example.model.TradeJournalRecord
import com.example.model.UserPortfolio
import com.example.ui.components.AiSampleNoticeBanner
import com.example.ui.components.SparklineChart
import com.example.ui.components.TseFormatter
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.VazirmatnFamily
import com.example.ui.viewmodel.AiPanelState

@Composable
fun MultiPortfolioCard(
    portfolios: List<UserPortfolio>,
    activePortfolioId: String?,
    stocks: List<StockSnapshot>,
    onSelectPortfolio: (String?) -> Unit,
    onCreatePortfolio: (String) -> Unit,
    onDeletePortfolio: (String) -> Unit,
    onUpsertHolding: (String, String, String, Long, Long) -> Unit,
    onRemoveHolding: (String, String) -> Unit,
    onOpenSymbol: (StockSnapshot) -> Unit
) {
    val fin = LocalFinancialColors.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var showAddHoldingDialog by remember { mutableStateOf(false) }

    val activePortfolio = activePortfolioId?.let { id -> portfolios.firstOrNull { it.id == id } }
    val stockByCode = remember(stocks) { stocks.associateBy { it.insCode } }

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(20.dp))
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(fin.mintAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.FolderSpecial, contentDescription = null, tint = fin.mintAccent, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = "سبدهای سهام و دیده‌بان‌های چندگانه",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 22.sp
                    )
                }
                IconButton(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("create_portfolio_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "ایجاد سبد جدید", tint = fin.mintAccent)
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "default_wl") {
                    FilterChip(
                        selected = activePortfolio == null,
                        shape = RoundedCornerShape(50),
                        onClick = { onSelectPortfolio(null) },
                        label = { Text("دیده‌بان اصلی", style = MaterialTheme.typography.labelMedium) }
                    )
                }
                items(portfolios, key = { it.id }) { portfolio ->
                    FilterChip(
                        selected = activePortfolio?.id == portfolio.id,
                        shape = RoundedCornerShape(50),
                        onClick = { onSelectPortfolio(portfolio.id) },
                        label = { Text("${portfolio.name} (${portfolio.holdings.size})", style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }

            if (activePortfolio == null) {
                Text(
                    text = "با لمس + می‌توانید سبدهای مجزا (مثلاً میان‌مدت، نوسان‌گیری یا صندوق‌ها) با دیده‌بان و دارایی زنده بسازید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val totalCost = activePortfolio.holdings.sumOf { h ->
                    val liveSnap = stockByCode[h.insCode]
                    val feeClass = if (liveSnap != null) TseCommissionCalculator.classifyStock(liveSnap)
                    else TseCommissionCalculator.classify(MarketBoard.BOURSE, h.symbol, h.symbol)
                    (h.shares.toDouble() * h.avgPrice * (1.0 + feeClass.buyFeeRate)).toLong()
                }
                val totalMarketGross = activePortfolio.holdings.sumOf { h ->
                    val price = stockByCode[h.insCode]?.lastPrice ?: h.avgPrice
                    h.shares * price
                }
                val netPnlRial = activePortfolio.holdings.sumOf { h ->
                    val liveSnap = stockByCode[h.insCode]
                    val feeClass = if (liveSnap != null) TseCommissionCalculator.classifyStock(liveSnap)
                    else TseCommissionCalculator.classify(MarketBoard.BOURSE, h.symbol, h.symbol)
                    val currentPrice = liveSnap?.lastPrice ?: h.avgPrice
                    TseCommissionCalculator.netPnlRial(h.shares, h.avgPrice, currentPrice, feeClass)
                }
                val pnlPct = if (totalCost > 0L) (netPnlRial.toDouble() / totalCost.toDouble()) * 100.0 else 0.0

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .border(0.75.dp, fin.blueBorder.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    JournalStat("بهای تمام‌شده", TseFormatter.rialToTomansCompact(totalCost), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    JournalStat("ارزش روز", TseFormatter.rialToTomansCompact(totalMarketGross), fin.blueAccent, Modifier.weight(1f))
                    JournalStat(
                        "سود خالص",
                        "${TseFormatter.rialToTomansCompact(netPnlRial)} (${TseFormatter.percent(pnlPct)})",
                        if (netPnlRial >= 0L) fin.bullish else fin.bearish,
                        Modifier.weight(1f)
                    )
                }

                if (activePortfolio.holdings.isEmpty()) {
                    Text(
                        text = "هنوز سهمی در سبد «${activePortfolio.name}» ثبت نشده است.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        activePortfolio.holdings.forEach { holding ->
                            val liveSnap = stockByCode[holding.insCode]
                            val feeClass = if (liveSnap != null) TseCommissionCalculator.classifyStock(liveSnap)
                            else TseCommissionCalculator.classify(MarketBoard.BOURSE, holding.symbol, holding.symbol)
                            val currentPrice = liveSnap?.lastPrice ?: holding.avgPrice
                            val rowNetPnl = TseCommissionCalculator.netPnlRial(
                                holding.shares,
                                holding.avgPrice,
                                currentPrice,
                                feeClass
                            )
                            val breakEven = TseCommissionCalculator.breakEvenSellPrice(holding.avgPrice, feeClass)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .border(
                                        0.75.dp,
                                        if (rowNetPnl >= 0L) fin.tealBorder else fin.roseBorder,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .then(
                                        if (liveSnap != null) Modifier.clickable { onOpenSymbol(liveSnap) }
                                        else Modifier
                                    )
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${holding.symbol} • ${feeClass.titleFa}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${TseFormatter.price(holding.shares)} سهم • خرید ${TseFormatter.price(holding.avgPrice)} | لحظه ${TseFormatter.price(currentPrice)} | سر‌به‌سر ${TseFormatter.price(breakEven)}",
                                        fontFamily = VazirmatnFamily,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = TseFormatter.rialToTomansCompact(rowNetPnl),
                                        fontFamily = VazirmatnFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (rowNetPnl >= 0L) fin.bullish else fin.bearish
                                    )
                                    IconButton(
                                        onClick = { onRemoveHolding(activePortfolio.id, holding.insCode) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف دارایی", tint = fin.bearish, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { showAddHoldingDialog = true },
                        enabled = stocks.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ثبت / ویرایش دارایی", maxLines = 1)
                    }
                    TextButton(
                        onClick = { onDeletePortfolio(activePortfolio.id) }
                    ) {
                        Text("حذف سبد", color = fin.bearish)
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var nameText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("ایجاد سبد و دیده‌بان جدید", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text("نام سبد (مثلاً بلندمدت بنیادی)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (nameText.isNotBlank()) {
                            onCreatePortfolio(nameText.trim())
                            showCreateDialog = false
                        }
                    }
                ) { Text("ایجاد") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("انصراف") }
            }
        )
    }

    if (showAddHoldingDialog && activePortfolio != null && stocks.isNotEmpty()) {
        val selectable = remember(stocks) { stocks.take(40) }
        var selectedIdx by remember { mutableIntStateOf(0) }
        var dropdownOpen by remember { mutableStateOf(false) }
        val chosen = selectable.getOrNull(selectedIdx)
        var sharesText by remember { mutableStateOf("1000") }
        var avgPriceText by remember(chosen?.insCode) { mutableStateOf((chosen?.lastPrice ?: 10_000L).toString()) }

        AlertDialog(
            onDismissRequest = { showAddHoldingDialog = false },
            title = { Text("ثبت سهم در سبد «${activePortfolio.name}»", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        OutlinedButton(
                            onClick = { dropdownOpen = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("نماد: ${chosen?.symbol ?: "--"}")
                        }
                        DropdownMenu(expanded = dropdownOpen, onDismissRequest = { dropdownOpen = false }) {
                            selectable.forEachIndexed { idx, s ->
                                DropdownMenuItem(
                                    text = { Text("${s.symbol} • ${TseFormatter.price(s.lastPrice)}") },
                                    onClick = {
                                        selectedIdx = idx
                                        dropdownOpen = false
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
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = avgPriceText,
                        onValueChange = { avgPriceText = it },
                        label = { Text("میانگین قیمت خرید (ریال)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val s = chosen
                        val shares = sharesText.toLongOrNull() ?: 0L
                        val avg = avgPriceText.toLongOrNull() ?: 0L
                        if (s != null && shares > 0L && avg > 0L) {
                            onUpsertHolding(activePortfolio.id, s.insCode, s.symbol, shares, avg)
                            showAddHoldingDialog = false
                        }
                    }
                ) { Text("ذخیره") }
            },
            dismissButton = {
                TextButton(onClick = { showAddHoldingDialog = false }) { Text("انصراف") }
            }
        )
    }
}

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

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(20.dp))
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(fin.violetAccent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.CompareArrows, contentDescription = null, tint = fin.violetAccent, modifier = Modifier.size(18.dp))
                }
                Text("مقایسه هوشمند ۲ نماد (AI Peer Compare)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            if (compareAiState is AiPanelState.Ready && compareAiState.isSamplePlaceholder) {
                AiSampleNoticeBanner()
            }

            if (candidates.size >= 2 && firstStock != null && secondStock != null) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { expandFirstMenu = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("نماد ۱: ${firstStock.symbol}", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("نماد ۲: ${secondStock.symbol}", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = fin.violetAccent)
                            Text("در حال مقایسه دو نماد توسط Gemini...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    is AiPanelState.Streaming -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(0.75.dp, fin.border, RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            Text(compareAiState.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    is AiPanelState.Ready -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(0.75.dp, fin.border, RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            Text(compareAiState.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    is AiPanelState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(fin.bearishContainer)
                                .padding(12.dp)
                        ) {
                            Text(compareAiState.message, style = MaterialTheme.typography.bodySmall, color = fin.bearish)
                        }
                    }
                }

                Button(
                    onClick = { onCompare(firstStock, secondStock) },
                    shape = RoundedCornerShape(14.dp),
                    enabled = compareAiState !is AiPanelState.Loading && compareAiState !is AiPanelState.Streaming,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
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

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(20.dp))
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(fin.blueAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, tint = fin.blueAccent, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = "پرتفوی، مدیریت ریسک و ژورنال معاملات",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 22.sp
                    )
                }
                IconButton(
                    onClick = { showSettingsDialog = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("edit_portfolio_settings_button")
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = "تنظیم سرمایه", tint = fin.blueAccent)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, fin.border, RoundedCornerShape(14.dp))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                JournalStat("سرمایه کل", "${TseFormatter.price(capitalMillionTomans)} م.ت", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                JournalStat("ریسک مجاز", "${TseFormatter.decimal(riskPerTradePct, 1)}٪", fin.yellowAccent, Modifier.weight(1f))
                JournalStat("نرخ برد", "${TseFormatter.decimal(journalSummary.winRatePct, 0)}٪", fin.bullish, Modifier.weight(1f))
                JournalStat(
                    "سود/زیان باز",
                    TseFormatter.rialToTomansCompact(journalSummary.unrealizedPnlRial),
                    if (journalSummary.unrealizedPnlRial >= 0L) fin.bullish else fin.bearish,
                    Modifier.weight(1f)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("منحنی رشد سرمایه (Equity Curve)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "تحقق‌یافته: ${TseFormatter.rialToTomansCompact(journalSummary.realizedPnlRial)}",
                        fontFamily = VazirmatnFamily,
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
                    val feeClass = TseCommissionCalculator.classify(MarketBoard.BOURSE, trade.symbol, trade.symbol)
                    val pnlRial = TseCommissionCalculator.netPnlRial(trade.shares, trade.entryPrice, currentMark, feeClass)
                    val breakEven = TseCommissionCalculator.breakEvenSellPrice(trade.entryPrice, feeClass)
                    val pnlColor = if (pnlRial >= 0L) fin.bullish else fin.bearish
                    val isOpen = trade.status == JournalTradeStatus.OPEN

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (pnlRial >= 0L) fin.tealSurface else fin.roseSurface)
                            .border(0.75.dp, if (pnlRial >= 0L) fin.tealBorder else fin.roseBorder, RoundedCornerShape(14.dp))
                            .padding(12.dp),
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
                                    color = if (isOpen) fin.blueAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = TseFormatter.rialToTomansCompact(pnlRial),
                                    fontFamily = VazirmatnFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = pnlColor
                                )
                                IconButton(
                                    onClick = { onDeleteTrade(trade.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف معامله", tint = fin.bearish, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Text(
                            text = "${TseFormatter.price(trade.shares)} سهم • ورود: ${TseFormatter.price(trade.entryPrice)} | سر‌به‌سر: ${TseFormatter.price(breakEven)} | ضرر: ${TseFormatter.price(trade.stopLossPrice)}",
                            fontFamily = VazirmatnFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isOpen) {
                            OutlinedButton(
                                onClick = { tradeToClose = trade },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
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
            shape = RoundedCornerShape(22.dp),
            title = { Text("بستن معامله ${trade.symbol}", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = exitText,
                    onValueChange = { exitText = it },
                    label = { Text("قیمت خروج (ریال)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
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
                    },
                    shape = RoundedCornerShape(12.dp)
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
        shape = RoundedCornerShape(22.dp),
        title = { Text("تنظیمات پرتفوی و ریسک", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = capitalText,
                    onValueChange = { capitalText = it },
                    label = { Text("سرمایه کل (میلیون تومان)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("حداکثر ریسک در هر معامله:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1.0, 2.0, 3.0, 5.0).forEach { r ->
                        FilterChip(
                            selected = selectedRisk == r,
                            shape = RoundedCornerShape(50),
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
                },
                shape = RoundedCornerShape(12.dp)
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
private fun JournalStat(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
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
            text = value,
            fontFamily = VazirmatnFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            lineHeight = 18.sp,
            color = color,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
