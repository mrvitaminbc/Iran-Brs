package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.OptionsAndEtfAnalyzer
import com.example.model.CustomScreenerStrategy
import com.example.model.EtfCategory
import com.example.model.MarketBoard
import com.example.model.OptionKind
import com.example.model.ScreenerBacktestResult
import com.example.model.ScreenerCondition
import com.example.model.SignalType
import com.example.model.StockSnapshot
import com.example.ui.components.ConfluenceGauge
import com.example.ui.components.ConnectionErrorCard
import com.example.ui.components.StockTickerCard
import com.example.ui.components.TseFormatter
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.viewmodel.MarketUiState
import com.example.ui.viewmodel.SignalFilter

@Composable
fun SignalsScreen(
    marketState: MarketUiState,
    signals: List<StockSnapshot>,
    activeFilter: SignalFilter,
    customScreeners: List<CustomScreenerStrategy> = emptyList(),
    selectedScreenerId: Long = -1L,
    screenerMatchedStocks: List<StockSnapshot> = emptyList(),
    screenerBacktestResult: ScreenerBacktestResult? = null,
    isRunningScreenerBacktest: Boolean = false,
    onRunScreenerBacktest: () -> Unit = {},
    watchlistCodes: Set<String> = emptySet(),
    onFilterSelect: (SignalFilter) -> Unit,
    onSelectScreener: (Long) -> Unit = {},
    onSaveScreener: (String, List<ScreenerCondition>, Boolean) -> Unit = { _, _, _ -> },
    onDeleteScreener: (Long) -> Unit = {},
    onToggleWatchlist: (String) -> Unit = {},
    onRetryLive: () -> Unit,
    onEnterSandbox: () -> Unit,
    onOpenSymbol: (StockSnapshot) -> Unit,
    modifier: Modifier = Modifier
) {
    when (marketState) {
        is MarketUiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ElectricCyan)
            }
        }
        is MarketUiState.Error -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ConnectionErrorCard(
                    errorMessage = marketState.message,
                    onRetryLive = onRetryLive,
                    onEnterSandbox = onEnterSandbox
                )
            }
        }
        is MarketUiState.Ready -> {
            var activeMode by rememberSaveable { mutableIntStateOf(0) } // 0=Signals, 1=CustomScreener, 2=Options&Block, 3=ETF NAV
            var optionKindFilter by remember { mutableStateOf<OptionKind?>(null) }
            var selectedEtfCategory by remember { mutableStateOf(EtfCategory.ALL) }

            val modeTitles = listOf("سیگنال سهام", "فیلترساز اختصاصی", "آپشن و بلوکی", "حباب صندوق‌ها (ETF)")
            val filteredOptions = remember(marketState.optionsSummary, optionKindFilter) {
                if (optionKindFilter == null) marketState.optionsSummary.contracts
                else marketState.optionsSummary.contracts.filter { it.kind == optionKindFilter }
            }
            val stockByIns = remember(marketState.stocks) { marketState.stocks.associateBy { it.insCode } }
            val allEtfs = remember(marketState.stocks) {
                marketState.stocks
                    .filter { it.board == MarketBoard.ETF || it.etfCancelNav != null || it.name.contains("صندوق") }
                    .sortedBy { it.etfNavBubblePct ?: 999.0 }
            }
            val filteredEtfs = remember(allEtfs, selectedEtfCategory) {
                if (selectedEtfCategory == EtfCategory.ALL) allEtfs
                else allEtfs.filter { OptionsAndEtfAnalyzer.classifyEtfCategory(it) == selectedEtfCategory }
            }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "اسکنر پیشرفته سیگنال، فیلتر و آپشن",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(modeTitles.size) { idx ->
                                FilterChip(
                                    selected = activeMode == idx,
                                    onClick = { activeMode = idx },
                                    label = { Text(modeTitles[idx], style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("signals_mode_$idx")
                                )
                            }
                        }
                    }
                }

                when (activeMode) {
                    0 -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "رتبه‌بندی اعتبار (A+ تا C) بر پایه پول هوشمند، جهش حجم، تکنیکال، بنیادی و تایید کدال/اخبار",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(SignalFilter.entries) { filter ->
                                        FilterChip(
                                            selected = filter == activeFilter,
                                            onClick = { onFilterSelect(filter) },
                                            label = { Text(filter.titleFa, style = MaterialTheme.typography.labelMedium) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.primary
                                            ),
                                            modifier = Modifier.testTag("signal_filter_${filter.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }

                        if (signals.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "در حال حاضر سیگنال فعالی در این دسته ثبت نشده است.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(
                                items = signals,
                                key = { it.insCode },
                                contentType = { "signal_card" }
                            ) { stock ->
                                SignalScreenerCard(stock = stock, onClick = { onOpenSymbol(stock) })
                            }
                        }
                    }

                    1 -> {
                        item {
                            CustomScreenerHeaderCard(
                                strategies = customScreeners,
                                selectedStrategyId = selectedScreenerId,
                                matchedCount = screenerMatchedStocks.size,
                                backtestResult = screenerBacktestResult,
                                isRunningBacktest = isRunningScreenerBacktest,
                                onRunBacktest = onRunScreenerBacktest,
                                onSelectStrategy = onSelectScreener,
                                onSaveStrategy = onSaveScreener,
                                onDeleteStrategy = onDeleteScreener
                            )
                        }

                        if (screenerMatchedStocks.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "هیچ نمادی با شروط این فیلتر هم‌خوانی نداشت.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(
                                items = screenerMatchedStocks,
                                key = { it.insCode },
                                contentType = { "ticker_card" }
                            ) { stock ->
                                StockTickerCard(
                                    stock = stock,
                                    isWatchlisted = stock.insCode in watchlistCodes,
                                    onToggleWatchlist = { onToggleWatchlist(stock.insCode) },
                                    onClick = { onOpenSymbol(stock) }
                                )
                            }
                        }
                    }

                    2 -> {
                        item(contentType = "options_header") {
                            OptionsSentimentHeaderCard(
                                summary = marketState.optionsSummary,
                                selectedKind = optionKindFilter,
                                onSelectKind = { optionKindFilter = it }
                            )
                        }

                        if (filteredOptions.isNotEmpty()) {
                            items(
                                items = filteredOptions.take(25),
                                key = { it.insCode },
                                contentType = { "option_card" }
                            ) { contract ->
                                OptionContractCard(contract = contract)
                            }
                        }

                        item(contentType = "block_header") {
                            Text(
                                text = "رصد معاملات عمده، بلوکی و تیکت‌های کلان (${marketState.blockTrades.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (marketState.blockTrades.isEmpty()) {
                            item(contentType = "block_empty") {
                                Text(
                                    text = "در حال حاضر معامله بلوکی یا تک‌تیکت سنگینی ثبت نشده است.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(
                                items = marketState.blockTrades,
                                key = { "${it.insCode}_${it.tag}" },
                                contentType = { "block_card" }
                            ) { block ->
                                val linkedStock = stockByIns[block.insCode]
                                BlockTradeCard(
                                    item = block,
                                    onClick = linkedStock?.let { s -> { onOpenSymbol(s) } }
                                )
                            }
                        }
                    }

                    else -> {
                        item(contentType = "etf_bubble_header") {
                            EtfBubbleHeaderCard(
                                etfStocks = allEtfs,
                                selectedCategory = selectedEtfCategory,
                                onSelectCategory = { selectedEtfCategory = it }
                            )
                        }
                        if (filteredEtfs.isEmpty()) {
                            item(contentType = "etf_bubble_empty") {
                                Text(
                                    text = "صندوق قابل معامله‌ای در این دسته یافت نشد.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(
                                items = filteredEtfs,
                                key = { it.insCode },
                                contentType = { "etf_bubble_card" }
                            ) { etf ->
                                EtfBubbleScannerCard(
                                    stock = etf,
                                    category = OptionsAndEtfAnalyzer.classifyEtfCategory(etf),
                                    onClick = { onOpenSymbol(etf) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SignalScreenerCard(
    stock: StockSnapshot,
    onClick: () -> Unit
) {
    val fin = LocalFinancialColors.current
    val sig = stock.signal
    val isBull = sig.signalType == SignalType.BUY || sig.signalType == SignalType.STRONG_BUY
    val accent = if (isBull) fin.bullish else fin.bearish

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("signal_card_${stock.symbol}")
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ConfluenceGauge(
                    score = sig.score,
                    label = sig.signalType.shortFa,
                    accentColor = accent,
                    sizeDp = 68.dp
                )

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stock.symbol,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            val gradeColor = when (sig.convictionGrade) {
                                "A+" -> ElectricCyan
                                "A" -> fin.bullish
                                "B" -> fin.warning
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(gradeColor.copy(alpha = 0.16f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "اعتبار ${sig.convictionGrade}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = gradeColor
                                )
                            }
                        }
                        Text(
                            text = "${TseFormatter.price(stock.lastPrice)} ریال (${TseFormatter.percent(stock.lastChangePct)})",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (stock.lastChangePct >= 0) fin.bullish else fin.bearish
                        )
                    }
                    Text(
                        text = stock.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "فنی:${sig.technicalScore} | پول:${sig.smartMoneyScore} | حجم:${sig.volumeSurgeScore} | بنیادی:${sig.fundamentalScore}" +
                            if (stock.sectorRank in 1..3) " • گروه پیشرو #${stock.sectorRank}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = ElectricCyan
                    )
                    val inlineTags = buildList {
                        if (stock.isCodeToCodeBullish) add("کدبه‌کد حمایتی")
                        if (stock.isQueueBreakDetected) add("صف‌شکنی")
                        if (stock.pumpScore >= 60) add("جهش احتمالی ${stock.pumpScore}٪")
                        if (stock.dumpScore >= 60) add("ریسک تخلیه ${stock.dumpScore}٪")
                        if (stock.isBuyQueue) add("قفل صف خرید")
                        if (stock.isLowLiquidity) add("نقدشوندگی پایین")
                    }
                    if (inlineTags.isNotEmpty()) {
                        Text(
                            text = inlineTags.joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (stock.isLowLiquidity || stock.isBuyQueue || stock.dumpScore >= 60) fin.warning else fin.bullish
                        )
                    }
                    if (!stock.latestNewsTitle.isNullOrBlank()) {
                        val newsColor = when {
                            stock.newsImpactDelta > 0 -> fin.bullish
                            stock.newsImpactDelta < 0 -> fin.bearish
                            else -> ElectricCyan
                        }
                        Text(
                            text = "خبر/کدال: ${stock.latestNewsTitle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = newsColor,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    sig.reasons.take(2).forEach { reason ->
                        Text(
                            text = "• $reason",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TradePlanMetric("ورود", TseFormatter.price(sig.entryPrice), MaterialTheme.colorScheme.onSurface)
                TradePlanMetric("حد ضرر", TseFormatter.price(sig.stopLoss), fin.bearish)
                TradePlanMetric("هدف ۱", TseFormatter.price(sig.target1), fin.bullish)
                TradePlanMetric("هدف ۲", TseFormatter.price(sig.target2), ElectricCyan)
                TradePlanMetric("R:R", TseFormatter.decimal(sig.riskRewardRatio, 1), fin.warning)
            }
        }
    }
}

@Composable
private fun TradePlanMetric(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color)
    }
}
