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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.OptionsAndEtfAnalyzer
import com.example.model.BuyQueueFilter
import com.example.model.BuyQueueMarketSummary
import com.example.model.CustomScreenerStrategy
import com.example.model.DiscoveryConvictionTier
import com.example.model.EtfCategory
import com.example.model.InvestmentHorizon
import com.example.model.MarketBoard
import com.example.model.MarketRegimeKind
import com.example.model.OptionKind
import com.example.model.ScreenerBacktestResult
import com.example.model.ScreenerCondition
import com.example.model.SignalType
import com.example.model.StockSnapshot
import com.example.model.ValuableStockPick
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
import com.example.ui.viewmodel.ValueDiscoveryFilter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignalsScreen(
    marketState: MarketUiState,
    valuableStocks: List<ValuableStockPick>,
    activeFilter: ValueDiscoveryFilter,
    isScanningDiscovery: Boolean = false,
    onRunDeepDiscoveryScan: () -> Unit = {},
    buyQueueSummary: BuyQueueMarketSummary = BuyQueueMarketSummary(),
    buyQueueFilter: BuyQueueFilter = BuyQueueFilter.ALL,
    isScanningBuyQueues: Boolean = false,
    onSelectBuyQueueFilter: (BuyQueueFilter) -> Unit = {},
    onRunBuyQueueDeepScan: () -> Unit = {},
    customScreeners: List<CustomScreenerStrategy> = emptyList(),
    selectedScreenerId: Long = -1L,
    screenerMatchedStocks: List<StockSnapshot> = emptyList(),
    screenerBacktestResult: ScreenerBacktestResult? = null,
    isRunningScreenerBacktest: Boolean = false,
    onRunScreenerBacktest: () -> Unit = {},
    watchlistCodes: Set<String> = emptySet(),
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onFilterSelect: (ValueDiscoveryFilter) -> Unit,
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
                statusLabel = "در حال پویش چندبعدی نمادهای ارزنده، بنیادی و بازار اختیار...",
                modifier = modifier,
                onEnterSandbox = onEnterSandbox,
                onOpenSettings = onOpenSettings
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
            var activeMode by rememberSaveable { mutableIntStateOf(0) } // 0=ValuableDiscovery, 1=BuyQueue+TapeReading, 2=CustomScreener, 3=Options&Block, 4=ETF NAV
            var buyQueueSubMode by rememberSaveable { mutableIntStateOf(0) } // 0=BuyQueue&Streak, 1=MarketWideTapeReading
            var selectedQueueBoard by rememberSaveable { mutableStateOf<MarketBoard?>(null) }
            var tapeFilterOption by rememberSaveable { mutableStateOf(TapeReadingFilterOption.ALL) }
            var optionKindFilter by remember { mutableStateOf<OptionKind?>(null) }
            var optionSearchQuery by remember { mutableStateOf("") }
            var selectedUnderlying by remember { mutableStateOf<String?>(null) }
            var selectedEtfCategory by remember { mutableStateOf(EtfCategory.ALL) }

            val modeTitles = if (simpleUiMode) {
                listOf("نمادهای ارزنده", "صف و تابلوخوانی", "صندوق‌ها (ETF)")
            } else {
                listOf("نمادهای ارزنده", "صف خرید و تابلوخوانی", "فیلترساز اختصاصی", "آپشن و بلوکی", "حباب صندوق‌ها (ETF)")
            }
            val effectiveModeIndex = if (simpleUiMode) {
                when (activeMode) {
                    1 -> 1
                    4 -> 2
                    else -> 0
                }
            } else {
                activeMode.coerceIn(0, 4)
            }
            val resolvedTabPayload = if (simpleUiMode) {
                when (effectiveModeIndex) {
                    1 -> 1
                    2 -> 4
                    else -> 0
                }
            } else {
                activeMode.coerceIn(0, 4)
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

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        fin.blueSurface.copy(alpha = 0.72f),
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = fin.border,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(listOf(fin.brandHeader, fin.brandHeaderEnd))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Analytics,
                                contentDescription = null,
                                tint = Color(0xFF4ADE80),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = if (simpleUiMode) "کشف نمادهای ارزنده بازار" else "میز هوشمند کشف فرصت و تابلوخوانی",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 20.sp
                            )
                            Text(
                                text = "تکنیکال، بنیادی، صف خرید، تابلوخوانی، کدال و آپشن",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 16.sp
                            )
                        }
                    }

                    SecondaryScrollableTabRow(
                        selectedTabIndex = effectiveModeIndex,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.primary,
                        edgePadding = 8.dp,
                        divider = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, fin.border, RoundedCornerShape(16.dp))
                    ) {
                        modeTitles.forEachIndexed { idx, title ->
                            Tab(
                                selected = effectiveModeIndex == idx,
                                onClick = {
                                    val targetPayload = if (simpleUiMode && idx == 2) 4 else idx
                                    activeMode = targetPayload
                                    if (targetPayload == 1) {
                                        onRunBuyQueueDeepScan()
                                    }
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
                                item(contentType = "discovery_summary_and_filters") {
                                    val verifiedCount = remember(valuableStocks) {
                                        valuableStocks.count { it.hasCandleVerification }
                                    }
                                    val eliteCount = remember(valuableStocks) {
                                        valuableStocks.count { it.tier == DiscoveryConvictionTier.ELITE }
                                    }
                                    val regime = marketState.marketRegime
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .border(1.dp, fin.border, RoundedCornerShape(20.dp))
                                        ) {
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                // Fintech Navy Hero Strip
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .background(
                                                            Brush.linearGradient(
                                                                colors = listOf(fin.brandHeader, fin.brandHeaderEnd)
                                                            )
                                                        )
                                                        .padding(14.dp),
                                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(34.dp)
                                                                .clip(RoundedCornerShape(10.dp))
                                                                .background(Color.White.copy(alpha = 0.14f)),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Filled.AutoAwesome,
                                                                contentDescription = null,
                                                                tint = Color(0xFF4ADE80),
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                        Text(
                                                            text = TseFormatter.toPersianDigits(
                                                                "${valuableStocks.size} نماد ارزنده از ${marketState.stocks.size} نماد"
                                                            ),
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color.White,
                                                            modifier = Modifier.weight(1f),
                                                            lineHeight = 20.sp
                                                        )
                                                        if (regime != null) {
                                                            val regColor = when (regime.kind) {
                                                                MarketRegimeKind.STRONG_BULLISH -> Color(0xFF4ADE80)
                                                                MarketRegimeKind.MODERATE_BULLISH -> Color(0xFF93C5FD)
                                                                MarketRegimeKind.RANGE_CHOPPY -> Color(0xFFFDE047)
                                                                MarketRegimeKind.BEARISH_PRESSURE -> Color(0xFFFCA5A5)
                                                            }
                                                            Box(
                                                                modifier = Modifier
                                                                    .clip(RoundedCornerShape(50))
                                                                    .background(Color.White.copy(alpha = 0.12f))
                                                                    .border(0.7.dp, regColor.copy(alpha = 0.55f), RoundedCornerShape(50))
                                                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                                                            ) {
                                                                Text(
                                                                    text = regime.kind.titleFa,
                                                                    fontSize = 10.sp,
                                                                    lineHeight = 16.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = regColor,
                                                                    maxLines = 1,
                                                                    softWrap = false
                                                                )
                                                            }
                                                        }
                                                    }

                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        DiscoveryHeroKpi(
                                                            label = "تایید چارت",
                                                            value = TseFormatter.toPersianDigits(verifiedCount.toString()),
                                                            valueColor = Color(0xFF93C5FD),
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        DiscoveryHeroKpi(
                                                            label = "فرصت ممتاز (A+/A)",
                                                            value = TseFormatter.toPersianDigits(eliteCount.toString()),
                                                            valueColor = Color(0xFF4ADE80),
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        DiscoveryHeroKpi(
                                                            label = "منتخب کل",
                                                            value = TseFormatter.toPersianDigits(valuableStocks.size.toString()),
                                                            valueColor = Color.White,
                                                            modifier = Modifier.weight(0.9f)
                                                        )
                                                    }
                                                }

                                                Column(
                                                    modifier = Modifier.padding(14.dp),
                                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Text(
                                                        text = TseFormatter.toPersianDigits(
                                                            "فیلتر هم‌زمان تکنیکال، بنیادی، پول هوشمند و ایمنی نقدینگی — نمادهای حبابی، صف فروش، دستکاری سفارش و زیان‌ده در افق میان/بلندمدت حذف می‌شوند."
                                                        ),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        lineHeight = 19.sp
                                                    )

                                                    FilledTonalButton(
                                                        onClick = onRunDeepDiscoveryScan,
                                                        enabled = !isScanningDiscovery,
                                                        shape = RoundedCornerShape(14.dp),
                                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                        colors = ButtonDefaults.filledTonalButtonColors(
                                                            containerColor = fin.blueSurface,
                                                            contentColor = fin.blueAccent
                                                        ),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 48.dp)
                                                            .testTag("discovery_deep_scan_button")
                                                    ) {
                                                        if (isScanningDiscovery) {
                                                            CircularProgressIndicator(
                                                                modifier = Modifier.size(16.dp),
                                                                strokeWidth = 2.dp,
                                                                color = fin.blueAccent
                                                            )
                                                            Spacer(Modifier.width(8.dp))
                                                            Text(
                                                                text = "در حال واکاوی عمیق چارت و جریان پول...",
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                lineHeight = 18.sp
                                                            )
                                                        } else {
                                                            Icon(
                                                                imageVector = Icons.Outlined.Radar,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                            Spacer(Modifier.width(6.dp))
                                                            Text(
                                                                text = "پویش عمیق چارت، بک‌تست و کدال",
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                lineHeight = 18.sp
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(ValueDiscoveryFilter.entries) { filter ->
                                                val (chipBg, chipFg) = when (filter) {
                                                    ValueDiscoveryFilter.ALL_HORIZONS -> fin.blueSurface to fin.blueAccent
                                                    ValueDiscoveryFilter.SHORT_TERM -> fin.cyanAccent.copy(alpha = 0.16f) to fin.cyanAccent
                                                    ValueDiscoveryFilter.MEDIUM_TERM -> fin.indigoAccent.copy(alpha = 0.16f) to fin.indigoAccent
                                                    ValueDiscoveryFilter.LONG_TERM -> fin.tealSurface to fin.bullish
                                                    ValueDiscoveryFilter.ELITE_ONLY -> fin.yellowSurface to fin.yellowAccent
                                                    ValueDiscoveryFilter.CATALYST_BACKED -> fin.bullishContainer to fin.bullish
                                                }
                                                FilterChip(
                                                    selected = filter == activeFilter,
                                                    onClick = { onFilterSelect(filter) },
                                                    shape = RoundedCornerShape(50),
                                                    label = {
                                                        Text(
                                                            text = filter.titleFa,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            lineHeight = 18.sp
                                                        )
                                                    },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = chipBg,
                                                        selectedLabelColor = chipFg
                                                    ),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("discovery_filter_${filter.name.lowercase()}")
                                                )
                                            }
                                        }

                                        ActiveFilterResetBanner(
                                            visible = activeFilter != ValueDiscoveryFilter.ALL_HORIZONS,
                                            summaryText = "افق / فیلتر فعال: ${activeFilter.titleFa} (${TseFormatter.toPersianDigits(valuableStocks.size.toString())} نماد)",
                                            onReset = { onFilterSelect(ValueDiscoveryFilter.ALL_HORIZONS) }
                                        )
                                    }
                                }

                                if (valuableStocks.isEmpty()) {
                                    item(contentType = "discovery_empty") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 36.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "هیچ نمادی با استانداردهای سخت‌گیرانه فنی، بنیادی و ایمنی نقدینگی این افق مطابقت نداشت. دکمه پویش عمیق را لمس کنید یا افق دیگری را ببینید.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center,
                                                lineHeight = 22.sp
                                            )
                                        }
                                    }
                                } else {
                                    responsiveCardGrid(
                                        itemsList = valuableStocks,
                                        columns = gridColumns,
                                        keySelector = { it.stock.insCode },
                                        contentTypeTag = "valuable_stock_card"
                                    ) { pick, cardMod ->
                                        ValuableStockCard(
                                            pick = pick,
                                            highlightedHorizon = when (activeFilter) {
                                                ValueDiscoveryFilter.SHORT_TERM -> InvestmentHorizon.SHORT_TERM
                                                ValueDiscoveryFilter.MEDIUM_TERM -> InvestmentHorizon.MEDIUM_TERM
                                                ValueDiscoveryFilter.LONG_TERM -> InvestmentHorizon.LONG_TERM
                                                else -> pick.bestHorizon
                                            },
                                            onClick = { onOpenSymbol(pick.stock) },
                                            modifier = cardMod
                                        )
                                    }
                                }
                            }

                            1 -> {
                                buyQueueAnalyzerItems(
                                    summary = buyQueueSummary,
                                    activeFilter = buyQueueFilter,
                                    selectedBoard = selectedQueueBoard,
                                    isScanning = isScanningBuyQueues,
                                    gridColumns = gridColumns,
                                    watchlistCodes = watchlistCodes,
                                    onSelectFilter = onSelectBuyQueueFilter,
                                    onSelectBoard = { selectedQueueBoard = it },
                                    onRunDeepScan = onRunBuyQueueDeepScan,
                                    onToggleWatchlist = onToggleWatchlist,
                                    onOpenSymbol = onOpenSymbol,
                                    subMode = buyQueueSubMode,
                                    onSelectSubMode = { buyQueueSubMode = it },
                                    tapeFilter = tapeFilterOption,
                                    onSelectTapeFilter = { tapeFilterOption = it }
                                )
                            }

                            2 -> {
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

                            3 -> {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ValuableStockCard(
    pick: ValuableStockPick,
    highlightedHorizon: InvestmentHorizon,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val stock = pick.stock
    val accent = when (pick.tier) {
        DiscoveryConvictionTier.ELITE -> fin.bullish
        DiscoveryConvictionTier.STRONG -> fin.blueAccent
        DiscoveryConvictionTier.QUALIFIED -> fin.indigoAccent
    }
    var isExpanded by remember(stock.insCode) { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "valuable_expand_chevron"
    )
    val focusEval = pick.horizonScores[highlightedHorizon] ?: pick.horizonScores[pick.bestHorizon]
    val displayScore = focusEval?.score ?: pick.overallCompositeScore
    val displayUpside = focusEval?.expectedUpsidePct ?: pick.upsidePotentialPct

    ElevatedCard(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("valuable_card_${stock.symbol}")
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, fin.border, RoundedCornerShape(18.dp))
            .pressBounceClickable(onClick = onClick)
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ConfluenceGauge(
                    score = displayScore,
                    label = pick.tier.shortFa,
                    accentColor = accent,
                    sizeDp = 68.dp
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FlowRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stock.symbol,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 22.sp
                            )
                            val horizonBg = when (pick.bestHorizon) {
                                InvestmentHorizon.SHORT_TERM -> fin.cyanAccent.copy(alpha = 0.16f)
                                InvestmentHorizon.MEDIUM_TERM -> fin.indigoAccent.copy(alpha = 0.16f)
                                InvestmentHorizon.LONG_TERM -> fin.bullishContainer
                            }
                            val horizonFg = when (pick.bestHorizon) {
                                InvestmentHorizon.SHORT_TERM -> fin.cyanAccent
                                InvestmentHorizon.MEDIUM_TERM -> fin.indigoAccent
                                InvestmentHorizon.LONG_TERM -> fin.bullish
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(horizonBg)
                                    .padding(horizontal = 8.dp, vertical = 2.5.dp)
                            ) {
                                Text(
                                    text = "افق برتر: ${pick.bestHorizon.titleFa}",
                                    fontSize = 10.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = horizonFg,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            if (pick.hasCandleVerification) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(fin.blueSurface)
                                        .padding(horizontal = 8.dp, vertical = 2.5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Verified,
                                        contentDescription = null,
                                        tint = fin.blueAccent,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "تایید چارت",
                                        fontSize = 9.5.sp,
                                        lineHeight = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = fin.blueAccent,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { isExpanded = !isExpanded },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("valuable_expand_${stock.symbol}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ExpandMore,
                                contentDescription = if (isExpanded) "بستن جزئیات ارزندگی" else "نمایش جزئیات ارزندگی",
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
                            text = "${stock.name} • ${stock.sectorName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 18.sp,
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
                }
            }

            // 3-Horizon Fit Strip (Short / Medium / Long)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                InvestmentHorizon.entries.forEach { horizon ->
                    val eval = pick.horizonScores[horizon]
                    val eligible = eval?.isEligible == true
                    val isFocus = horizon == highlightedHorizon
                    val hColor = when {
                        !eligible -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        horizon == InvestmentHorizon.SHORT_TERM -> fin.cyanAccent
                        horizon == InvestmentHorizon.MEDIUM_TERM -> fin.indigoAccent
                        else -> fin.bullish
                    }
                    val hBg = if (isFocus && eligible) {
                        hColor.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(hBg)
                            .border(
                                width = if (isFocus) 1.dp else 0.7.dp,
                                color = if (isFocus) hColor.copy(alpha = 0.6f) else fin.border,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = horizon.titleFa,
                            fontSize = 10.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (eligible && eval != null) {
                                TseFormatter.toPersianDigits("${eval.score} (+${TseFormatter.decimal(eval.expectedUpsidePct, 0)}٪)")
                            } else {
                                "نامناسب"
                            },
                            fontFamily = VazirmatnFamily,
                            fontSize = 10.5.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = hColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // 6-Factor Breakdown Strip
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FactorPill("تکنیکال", pick.factors.technicalStructureScore, fin.blueAccent)
                FactorPill("بنیادی", pick.factors.fundamentalValueScore, fin.bullish)
                FactorPill("پول هوشمند", pick.factors.smartMoneyFlowScore, fin.cyanAccent)
                FactorPill("حجم", pick.factors.volumeAccumulationScore, fin.indigoAccent)
                FactorPill("اخبار/کلان", pick.factors.newsCodalMacroScore, fin.yellowAccent)
                FactorPill("ایمنی", pick.factors.liquiditySafetyScore, fin.mintAccent)
            }

            // Verified technical/fundamental metrics badges
            val metricChips = buildList {
                pick.rsi14?.let { add("RSI ${TseFormatter.decimal(it, 0)}") }
                pick.rsAlphaPct?.let { add("آلفای شاخص ${TseFormatter.percent(it)}") }
                pick.winRatePct?.let { add("نرخ برد ${TseFormatter.decimal(it, 0)}٪") }
                pick.estimatedDpsYieldPct?.takeIf { it >= 5.0 }?.let { add("بازده نقدی ~${TseFormatter.decimal(it, 0)}٪") }
                stock.computedPe?.takeIf { it > 0.0 }?.let { add("P/E ${TseFormatter.decimal(it, 1)}") }
                stock.etfNavBubblePct?.let { add("حباب NAV ${TseFormatter.percent(it)}") }
            }
            if (metricChips.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    metricChips.forEach { badge ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(horizontal = 8.dp, vertical = 2.5.dp)
                        ) {
                            Text(
                                text = TseFormatter.toPersianDigits(badge),
                                fontFamily = VazirmatnFamily,
                                fontSize = 10.sp,
                                lineHeight = 16.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // Reasons: Why this stock is genuinely valuable
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "دلایل ارزندگی و پتانسیل رشد:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    lineHeight = 18.sp
                )
                val shownReasons = if (isExpanded) pick.whyValuableReasons else pick.whyValuableReasons.take(2)
                shownReasons.forEach { reason ->
                    Text(
                        text = "• ${TseFormatter.toPersianDigits(reason)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 19.sp
                    )
                }
            }

            // Catalysts & Risk Alerts
            if (pick.catalystNotes.isNotEmpty()) {
                val shownCatalysts = if (isExpanded) pick.catalystNotes else pick.catalystNotes.take(1)
                shownCatalysts.forEach { cat ->
                    Text(
                        text = "کاتالیزور: ${TseFormatter.toPersianDigits(cat)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = fin.bullish,
                        lineHeight = 18.sp,
                        maxLines = if (isExpanded) 3 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (pick.riskWarnings.isNotEmpty()) {
                val shownWarnings = if (isExpanded) pick.riskWarnings else pick.riskWarnings.take(1)
                shownWarnings.forEach { warn ->
                    Text(
                        text = "احتیاط: ${TseFormatter.toPersianDigits(warn)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = fin.roseAccent,
                        lineHeight = 18.sp,
                        maxLines = if (isExpanded) 3 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                val topRow = stock.orderBook.firstOrNull()
                Column(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    val disqualifiedNotes = pick.horizonScores.values
                        .filter { !it.isEligible && !it.disqualifierReason.isNullOrBlank() }
                    if (disqualifiedNotes.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            disqualifiedNotes.forEach { h ->
                                Text(
                                    text = "• عدم تایید ${h.horizon.titleFa}: ${TseFormatter.toPersianDigits(h.disqualifierReason.orEmpty())}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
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
                            text = "بهترین تقاضا: $buyLevel",
                            fontFamily = VazirmatnFamily,
                            fontSize = 11.sp,
                            lineHeight = 17.sp,
                            color = fin.bullish,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "بهترین عرضه: $sellLevel",
                            fontFamily = VazirmatnFamily,
                            fontSize = 11.sp,
                            lineHeight = 17.sp,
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
                            text = TseFormatter.toPersianDigits("جهش: ${stock.pumpScore}٪ | ریسک عرضه: ${stock.dumpScore}٪"),
                            fontFamily = VazirmatnFamily,
                            fontSize = 11.sp,
                            lineHeight = 17.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "ارزش معاملات: ${TseFormatter.marketValueCompact(stock.valueRial)}",
                            fontFamily = VazirmatnFamily,
                            fontSize = 11.sp,
                            lineHeight = 17.sp,
                            color = fin.blueAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Valuation & Support/Target Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(0.8.dp, fin.border, RoundedCornerShape(14.dp))
                    .padding(horizontal = 8.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TradePlanMetric("حمایت معتبر", TseFormatter.price(pick.supportPrice), fin.bearish, Modifier.weight(1f))
                TradePlanMetric("هدف محافظه‌کارانه", TseFormatter.price(pick.targetRangeLow), fin.bullish, Modifier.weight(1f))
                TradePlanMetric("سقف هدف", TseFormatter.price(pick.targetRangeHigh), fin.blueAccent, Modifier.weight(1f))
                TradePlanMetric(
                    label = "پتانسیل رشد",
                    value = "+${TseFormatter.decimal(displayUpside, 0)}٪",
                    color = accent,
                    modifier = Modifier.weight(0.9f)
                )
            }
        }
    }
}

@Composable
private fun FactorPill(label: String, score: Int, color: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.11f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = TseFormatter.toPersianDigits(score.toString()),
            fontFamily = VazirmatnFamily,
            fontSize = 10.5.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun TradePlanMetric(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 9.5.sp,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = value,
            fontFamily = VazirmatnFamily,
            fontSize = 11.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DiscoveryHeroKpi(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .border(0.7.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
            .padding(horizontal = 6.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            fontFamily = VazirmatnFamily,
            fontSize = 9.5.sp,
            lineHeight = 15.sp,
            color = Color(0xFFBFDBFE),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = value,
            fontFamily = VazirmatnFamily,
            fontSize = 11.5.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
