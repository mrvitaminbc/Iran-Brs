package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.components.ActiveFilterResetBanner
import com.example.ui.components.AnimatedPercentText
import com.example.ui.components.AnimatedPriceText
import com.example.ui.components.ConfluenceGauge
import com.example.ui.components.ConnectionErrorCard
import com.example.ui.components.DataSourceStatusBanner
import com.example.ui.components.ShimmerMarketLoadingView
import com.example.ui.components.StockTickerCard
import com.example.ui.components.TseFormatter
import com.example.ui.components.directionalTabTransition
import com.example.ui.components.pressBounceClickable
import com.example.ui.components.responsiveCardGrid
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.VazirmatnFamily
import com.example.ui.viewmodel.MarketUiState
import com.example.ui.viewmodel.SignalFilter

@OptIn(ExperimentalMaterial3Api::class)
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
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onFilterSelect: (SignalFilter) -> Unit,
    onSelectScreener: (Long) -> Unit = {},
    onSaveScreener: (String, List<ScreenerCondition>, Boolean) -> Unit = { _, _, _ -> },
    onDeleteScreener: (Long) -> Unit = {},
    onToggleWatchlist: (String) -> Unit = {},
    onRetryLive: () -> Unit,
    onEnterSandbox: () -> Unit,
    onOpenSymbol: (StockSnapshot) -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    simpleUiMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    when (marketState) {
        is MarketUiState.Loading -> {
            ShimmerMarketLoadingView(
                statusLabel = "در حال اسکن سیگنال‌ها، فیلترها و بازار اختیار...",
                modifier = modifier
            )
        }
        is MarketUiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                ConnectionErrorCard(
                    errorMessage = marketState.message,
                    onRetryLive = onRetryLive,
                    onEnterSandbox = onEnterSandbox,
                    onOpenSettings = onOpenSettings
                )
            }
        }
        is MarketUiState.Ready -> {
            var activeMode by rememberSaveable { mutableIntStateOf(0) } // 0=Signals, 1=CustomScreener, 2=Options&Block, 3=ETF NAV
            var optionKindFilter by remember { mutableStateOf<OptionKind?>(null) }
            var optionSearchQuery by remember { mutableStateOf("") }
            var selectedUnderlying by remember { mutableStateOf<String?>(null) }
            var selectedEtfCategory by remember { mutableStateOf(EtfCategory.ALL) }

            val modeTitles = if (simpleUiMode) {
                listOf("سیگنال سهام", "صندوق‌ها (ETF)")
            } else {
                listOf("سیگنال سهام", "فیلترساز اختصاصی", "آپشن و بلوکی", "حباب صندوق‌ها (ETF)")
            }
            val effectiveModeIndex = if (simpleUiMode) {
                if (activeMode == 3) 1 else 0
            } else {
                activeMode.coerceIn(0, 3)
            }
            val resolvedTabPayload = if (simpleUiMode) {
                if (effectiveModeIndex == 1) 3 else 0
            } else {
                activeMode
            }
            val availableUnderlyings = remember(marketState.optionsSummary) {
                marketState.optionsSummary.contracts
                    .groupBy { it.underlyingSymbol }
                    .entries
                    .filter { it.key.isNotBlank() && it.key != "پایه" }
                    .sortedByDescending { entry -> entry.value.sumOf { it.valueRial } }
                    .map { it.key }
                    .take(20)
            }
            val filteredOptions = remember(marketState.optionsSummary, optionKindFilter, optionSearchQuery, selectedUnderlying) {
                val q = optionSearchQuery.trim()
                marketState.optionsSummary.contracts.filter { contract ->
                    val kindOk = optionKindFilter == null || contract.kind == optionKindFilter
                    val uaOk = selectedUnderlying == null || contract.underlyingSymbol == selectedUnderlying
                    val queryOk = q.isEmpty() ||
                        contract.symbol.contains(q, ignoreCase = true) ||
                        contract.underlyingSymbol.contains(q, ignoreCase = true) ||
                        contract.expiryDate.contains(q, ignoreCase = true)
                    kindOk && uaOk && queryOk
                }
            }
            val stockByIns = remember(marketState.stocks) { marketState.stocks.associateBy { it.insCode } }
            val stockBySymbol = remember(marketState.stocks) { marketState.stocks.associateBy { it.symbol } }
            val allEtfs = remember(marketState.stocks) {
                marketState.stocks
                    .filter { it.board == MarketBoard.ETF || it.etfCancelNav != null || it.name.contains("صندوق") }
                    .sortedBy { it.etfNavBubblePct ?: 999.0 }
            }
            val filteredEtfs = remember(allEtfs, selectedEtfCategory) {
                if (selectedEtfCategory == EtfCategory.ALL) allEtfs
                else allEtfs.filter { OptionsAndEtfAnalyzer.classifyEtfCategory(it) == selectedEtfCategory }
            }

            Column(modifier = modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!marketState.liveConnectionWarning.isNullOrBlank()) {
                        DataSourceStatusBanner(
                            sourceMode = marketState.sourceMode,
                            lastTime = marketState.overview.lastUpdateTime,
                            isDeltaUpdate = marketState.isDeltaUpdate,
                            connectionWarning = marketState.liveConnectionWarning,
                            onSwitchLive = onRetryLive,
                            onOpenSettings = onOpenSettings
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .border(
                                width = 1.dp,
                                color = fin.border,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(fin.brandHeader),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Analytics,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (simpleUiMode) "سیگنال‌های منتخب بازار" else "اسکنر پیشرفته سیگنال، فیلتر و آپشن",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "پایش ترکیبی پول هوشمند، جهش حجم، تکنیکال و کدال",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    SecondaryScrollableTabRow(
                        selectedTabIndex = effectiveModeIndex,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.primary,
                        edgePadding = 6.dp,
                        divider = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, fin.border, RoundedCornerShape(8.dp))
                    ) {
                        modeTitles.forEachIndexed { idx, title ->
                            Tab(
                                selected = effectiveModeIndex == idx,
                                onClick = {
                                    activeMode = if (simpleUiMode && idx == 1) 3 else idx
                                },
                                selectedContentColor = MaterialTheme.colorScheme.primary,
                                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                text = {
                                    Text(
                                        text = title,
                                        fontWeight = if (effectiveModeIndex == idx) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag("signals_mode_$idx")
                            )
                        }
                    }
                }

                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize()
                ) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val gridColumns = if (maxWidth >= 600.dp) 2 else 1

                        AnimatedContent(
                            targetState = resolvedTabPayload,
                            transitionSpec = {
                                directionalTabTransition(
                                    isForward = targetState > initialState,
                                    isRtl = true
                                )
                            },
                            label = "signals_mode_transition"
                        ) { currentMode ->
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                        when (currentMode) {
                            0 -> {
                                item(contentType = "signal_filter_row") {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "رتبه‌بندی اعتبار (A+ تا C) بر پایه پول هوشمند، جهش حجم، تکنیکال، بنیادی و تایید کدال/اخبار",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(SignalFilter.entries) { filter ->
                                                val (chipBg, chipFg) = when (filter) {
                                                    SignalFilter.ALL -> fin.blueSurface to fin.blueAccent
                                                    SignalFilter.GOLDEN -> fin.yellowSurface to fin.yellowAccent
                                                    SignalFilter.STRONG_BUY -> fin.tealSurface to fin.bullish
                                                    SignalFilter.BUY -> fin.blueSurface to fin.blueAccent
                                                    SignalFilter.SELL -> fin.roseSurface to fin.roseAccent
                                                    SignalFilter.STRONG_SELL -> fin.bearishContainer to fin.bearish
                                                }
                                                FilterChip(
                                                    selected = filter == activeFilter,
                                                    onClick = { onFilterSelect(filter) },
                                                    shape = RoundedCornerShape(8.dp),
                                                    label = { Text(filter.titleFa, style = MaterialTheme.typography.labelMedium) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = chipBg,
                                                        selectedLabelColor = chipFg
                                                    ),
                                                    modifier = Modifier.testTag("signal_filter_${filter.name.lowercase()}")
                                                )
                                            }
                                        }
                                        ActiveFilterResetBanner(
                                            visible = activeFilter != SignalFilter.ALL,
                                            summaryText = "فیلتر فعال: ${activeFilter.titleFa} (${signals.size} نماد)",
                                            onReset = { onFilterSelect(SignalFilter.ALL) }
                                        )
                                    }
                                }

                                if (signals.isEmpty()) {
                                    item(contentType = "signal_empty") {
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
                                    responsiveCardGrid(
                                        itemsList = signals,
                                        columns = gridColumns,
                                        keySelector = { it.insCode },
                                        contentTypeTag = "signal_card"
                                    ) { stock, cardMod ->
                                        SignalScreenerCard(
                                            stock = stock,
                                            onClick = { onOpenSymbol(stock) },
                                            modifier = cardMod
                                        )
                                    }
                                }
                            }

                            1 -> {
                                item(contentType = "screener_header") {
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
                                    item(contentType = "screener_empty") {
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
                                    responsiveCardGrid(
                                        itemsList = screenerMatchedStocks,
                                        columns = gridColumns,
                                        keySelector = { it.insCode },
                                        contentTypeTag = "screener_ticker"
                                    ) { stock, cardMod ->
                                        StockTickerCard(
                                            stock = stock,
                                            isWatchlisted = stock.insCode in watchlistCodes,
                                            onToggleWatchlist = { onToggleWatchlist(stock.insCode) },
                                            onClick = { onOpenSymbol(stock) },
                                            modifier = cardMod
                                        )
                                    }
                                }
                            }

                            2 -> {
                                item(contentType = "options_header") {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OptionsSentimentHeaderCard(
                                            summary = marketState.optionsSummary,
                                            selectedKind = optionKindFilter,
                                            onSelectKind = { optionKindFilter = it },
                                            searchQuery = optionSearchQuery,
                                            onSearchQueryChange = { optionSearchQuery = it },
                                            availableUnderlyings = availableUnderlyings,
                                            selectedUnderlying = selectedUnderlying,
                                            onSelectUnderlying = { selectedUnderlying = it },
                                            filteredCount = filteredOptions.size
                                        )
                                        ActiveFilterResetBanner(
                                            visible = optionKindFilter != null || optionSearchQuery.isNotBlank() || selectedUnderlying != null,
                                            summaryText = "فیلتر آپشن فعال (${filteredOptions.size} قرارداد)",
                                            onReset = {
                                                optionKindFilter = null
                                                optionSearchQuery = ""
                                                selectedUnderlying = null
                                            }
                                        )
                                    }
                                }

                                if (filteredOptions.isEmpty()) {
                                    item(contentType = "options_empty") {
                                        Text(
                                            text = "قرارداد اختیاری با فیلتر انتخابی یافت نشد.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    responsiveCardGrid(
                                        itemsList = filteredOptions,
                                        columns = gridColumns,
                                        keySelector = { it.insCode },
                                        contentTypeTag = "option_card"
                                    ) { contract, cardMod ->
                                        val linkedOption = stockByIns[contract.insCode]
                                            ?: StockSnapshot(
                                                insCode = contract.insCode,
                                                isin = "",
                                                symbol = contract.symbol,
                                                name = "${contract.kind.titleFa} ${contract.underlyingSymbol}",
                                                sectorName = "اختیار معامله (آپشن)",
                                                board = MarketBoard.OPTIONS,
                                                openPrice = contract.premiumPrice,
                                                lastPrice = contract.premiumPrice,
                                                closingPrice = contract.premiumPrice,
                                                yesterdayPrice = contract.premiumPrice,
                                                minPrice = contract.premiumPrice,
                                                maxPrice = contract.premiumPrice,
                                                tradeCount = if (contract.volume > 0L) 15 else 0,
                                                volume = contract.volume,
                                                valueRial = contract.valueRial,
                                                baseVolume = 100_000L,
                                                eps = null,
                                                pe = null,
                                                minAllowedPrice = (contract.premiumPrice * 0.5).toLong().coerceAtLeast(1L),
                                                maxAllowedPrice = (contract.premiumPrice * 1.5).toLong().coerceAtLeast(contract.premiumPrice + 1L),
                                                orderBook = emptyList(),
                                                clientFlow = com.example.model.ClientTypeFlow(),
                                                sparkline = listOf(contract.premiumPrice.toDouble()),
                                                signal = com.example.model.SignalAssessment(
                                                    score = 50,
                                                    signalType = SignalType.NEUTRAL,
                                                    entryPrice = contract.premiumPrice,
                                                    stopLoss = (contract.premiumPrice * 0.85).toLong(),
                                                    target1 = (contract.premiumPrice * 1.25).toLong(),
                                                    target2 = (contract.premiumPrice * 1.5).toLong(),
                                                    riskRewardRatio = 2.0,
                                                    reasons = listOf("قرارداد ${contract.kind.titleFa} روی ${contract.underlyingSymbol}")
                                                ),
                                                pumpScore = 0,
                                                dumpScore = 0,
                                                pumpTriggers = emptyList(),
                                                dumpTriggers = emptyList()
                                            )
                                        val linkedUnderlying = stockBySymbol[contract.underlyingSymbol]
                                        OptionContractCard(
                                            contract = contract,
                                            onClick = { onOpenSymbol(linkedOption) },
                                            onOpenUnderlying = linkedUnderlying?.let { u -> { onOpenSymbol(u) } },
                                            modifier = cardMod
                                        )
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
                                    responsiveCardGrid(
                                        itemsList = marketState.blockTrades,
                                        columns = gridColumns,
                                        keySelector = { "${it.insCode}_${it.tag}" },
                                        contentTypeTag = "block_card"
                                    ) { block, cardMod ->
                                        val linkedStock = stockByIns[block.insCode]
                                        BlockTradeCard(
                                            item = block,
                                            onClick = linkedStock?.let { s -> { onOpenSymbol(s) } },
                                            modifier = cardMod
                                        )
                                    }
                                }
                            }

                            else -> {
                                item(contentType = "etf_bubble_header") {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        EtfBubbleHeaderCard(
                                            etfStocks = allEtfs,
                                            selectedCategory = selectedEtfCategory,
                                            onSelectCategory = { selectedEtfCategory = it }
                                        )
                                        ActiveFilterResetBanner(
                                            visible = selectedEtfCategory != EtfCategory.ALL,
                                            summaryText = "دسته صندوق: ${selectedEtfCategory.titleFa} (${filteredEtfs.size} صندوق)",
                                            onReset = { selectedEtfCategory = EtfCategory.ALL }
                                        )
                                    }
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
                                    responsiveCardGrid(
                                        itemsList = filteredEtfs,
                                        columns = gridColumns,
                                        keySelector = { it.insCode },
                                        contentTypeTag = "etf_bubble_card"
                                    ) { etf, cardMod ->
                                        EtfBubbleScannerCard(
                                            stock = etf,
                                            category = OptionsAndEtfAnalyzer.classifyEtfCategory(etf),
                                            onClick = { onOpenSymbol(etf) },
                                            modifier = cardMod
                                        )
                                    }
                                }
                            }
                        }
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val sig = stock.signal
    val isBull = sig.signalType == SignalType.BUY || sig.signalType == SignalType.STRONG_BUY
    val accent = if (isBull) fin.bullish else fin.bearish
    var isExpanded by remember(stock.insCode) { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "signal_expand_chevron"
    )

    ElevatedCard(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("signal_card_${stock.symbol}")
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = 1.dp,
                color = fin.border,
                shape = RoundedCornerShape(12.dp)
            )
            .pressBounceClickable(onClick = onClick)
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(
            modifier = Modifier
                .padding(14.dp)
        ) {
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

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stock.symbol,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            val gradeColor = when (sig.convictionGrade) {
                                "A+" -> fin.blueAccent
                                "A" -> fin.bullish
                                "B" -> fin.yellowAccent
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
                                    color = gradeColor,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        IconButton(
                            onClick = { isExpanded = !isExpanded },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("signal_expand_${stock.symbol}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ExpandMore,
                                contentDescription = if (isExpanded) "بستن جزئیات سیگنال" else "نمایش جزئیات سیگنال",
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(chevronRotation),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stock.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AnimatedPriceText(
                                price = stock.lastPrice,
                                formattedText = TseFormatter.price(stock.lastPrice),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (stock.lastChangePct >= 0) fin.bullish else fin.bearish,
                                showDirectionArrow = false
                            )
                            AnimatedPercentText(
                                changePct = stock.lastChangePct,
                                formattedText = "(${TseFormatter.percent(stock.lastChangePct)})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (stock.lastChangePct >= 0) fin.bullish else fin.bearish
                            )
                        }
                    }
                    Text(
                        text = "فنی:${sig.technicalScore} | پول:${sig.smartMoneyScore} | حجم:${sig.volumeSurgeScore} | بنیادی:${sig.fundamentalScore}" +
                            if (stock.sectorRank in 1..3) " • گروه پیشرو #${stock.sectorRank}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = fin.blueAccent,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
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
                            color = if (stock.isLowLiquidity || stock.isBuyQueue || stock.dumpScore >= 60) fin.roseAccent else fin.bullish
                        )
                    }
                    if (!stock.latestNewsTitle.isNullOrBlank()) {
                        val newsColor = when {
                            stock.newsImpactDelta > 0 -> fin.bullish
                            stock.newsImpactDelta < 0 -> fin.bearish
                            else -> fin.blueAccent
                        }
                        Text(
                            text = "خبر/کدال: ${stock.latestNewsTitle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = newsColor,
                            maxLines = if (isExpanded) 2 else 1
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    val shownReasons = if (isExpanded) sig.reasons else sig.reasons.take(2)
                    shownReasons.forEach { reason ->
                        Text(
                            text = "• $reason",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                val topRow = stock.orderBook.firstOrNull()
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val buyLevel = if (topRow != null && topRow.bidPrice > 0L) {
                            "${TseFormatter.price(topRow.bidPrice)} (${TseFormatter.volumeShort(topRow.bidVolume)})"
                        } else "--"
                        val sellLevel = if (topRow != null && topRow.askPrice > 0L) {
                            "${TseFormatter.price(topRow.askPrice)} (${TseFormatter.volumeShort(topRow.askVolume)})"
                        } else "--"
                        Text(
                            text = "بهترین خرید: $buyLevel",
                            fontFamily = VazirmatnFamily,
                            fontSize = 11.sp,
                            color = fin.bullish,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "بهترین فروش: $sellLevel",
                            fontFamily = VazirmatnFamily,
                            fontSize = 11.sp,
                            color = fin.bearish,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = TseFormatter.toPersianDigits("پامپ: ${stock.pumpScore}٪ | دامپ: ${stock.dumpScore}٪"),
                            fontFamily = VazirmatnFamily,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "ارزش معاملات: ${TseFormatter.marketValueCompact(stock.valueRial)}",
                            fontFamily = VazirmatnFamily,
                            fontSize = 11.sp,
                            color = fin.blueAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(0.8.dp, fin.border, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TradePlanMetric("ورود", TseFormatter.price(sig.entryPrice), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                TradePlanMetric("حد ضرر", TseFormatter.price(sig.stopLoss), fin.bearish, Modifier.weight(1f))
                TradePlanMetric("هدف ۱", TseFormatter.price(sig.target1), fin.bullish, Modifier.weight(1f))
                TradePlanMetric("هدف ۲", TseFormatter.price(sig.target2), fin.blueAccent, Modifier.weight(1f))
                TradePlanMetric("R:R", TseFormatter.decimal(sig.riskRewardRatio, 1), fin.yellowAccent, Modifier.weight(0.75f))
            }
        }
    }
}

@Composable
private fun TradePlanMetric(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            fontFamily = VazirmatnFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
