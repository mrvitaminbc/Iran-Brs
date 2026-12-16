package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.MarketSessionStatus
import com.example.domain.SignalAndRadarEngine
import com.example.model.IpoOfferingItem
import com.example.model.IpoStatus
import com.example.model.MacroTicker
import com.example.model.MarketOverview
import com.example.model.MarketSentimentSummary
import com.example.model.SectorRotationStat
import com.example.model.StockSnapshot
import com.example.ui.components.ActiveFilterResetBanner
import com.example.ui.components.AnimatedPercentText
import com.example.ui.components.ConnectionErrorCard
import com.example.ui.components.DataSourceStatusBanner
import com.example.ui.components.MarketDataGridHeader
import com.example.ui.components.MarketDataGridRow
import com.example.ui.components.MarketRegimeBannerCard
import com.example.ui.components.MarketSentimentDashboardCard
import com.example.ui.components.MarketSortColumn
import com.example.ui.components.MarketTreemapHeatmapCard
import com.example.ui.components.PinnedQuickWatchlistBar
import com.example.ui.components.PulsingLiveDot
import com.example.ui.components.ShimmerMarketLoadingView
import com.example.ui.components.StockTickerCard
import com.example.ui.components.TseFormatter
import com.example.ui.components.pressBounceClickable
import com.example.ui.components.responsiveCardGrid
import com.example.ui.components.sortStocksForGrid
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.VazirmatnFamily
import com.example.ui.viewmodel.MarketFilter
import com.example.ui.viewmodel.MarketSortOption
import com.example.ui.viewmodel.MarketUiState
import kotlinx.coroutines.launch

private enum class MarketViewMode(val titleFa: String) {
    CARDS("نمای بازار"),
    TREEMAP("نقشه بازار"),
    TABLE("جدول تابلو")
}

private enum class MarketSheetType {
    FILTERS,
    SENTIMENT,
    MACRO,
    SECTORS
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun MarketPulseScreen(
    marketState: MarketUiState,
    sessionStatus: MarketSessionStatus,
    filteredStocks: List<StockSnapshot>,
    watchlistCodes: Set<String>,
    searchQuery: String,
    activeFilter: MarketFilter,
    selectedSector: String?,
    isRefreshing: Boolean,
    onSearchChange: (String) -> Unit,
    onFilterSelect: (MarketFilter) -> Unit,
    onSectorSelect: (String?) -> Unit,
    onRefresh: () -> Unit,
    onRetryLive: () -> Unit,
    onEnterSandbox: () -> Unit,
    onToggleWatchlist: (String) -> Unit,
    onOpenSymbol: (StockSnapshot) -> Unit,
    modifier: Modifier = Modifier,
    onOpenSettings: (() -> Unit)? = null,
    onOpenIpoRadar: () -> Unit = {},
    pinnedCodes: Set<String> = emptySet(),
    onTogglePin: (String) -> Unit = {},
    activeSort: MarketSortOption = MarketSortOption.GAINERS_DESC,
    onSortSelect: (MarketSortOption) -> Unit = {},
    isRefreshingSentiment: Boolean = false,
    onRefreshSentiment: () -> Unit = onRefresh,
    simpleUiMode: Boolean = false,
    onToggleSimpleUiMode: (Boolean) -> Unit = {}
) {
    when (marketState) {
        is MarketUiState.Loading -> {
            ShimmerMarketLoadingView(
                statusLabel = "در حال دریافت داده‌های لحظه‌ای از تالارهای بورس تهران...",
                modifier = modifier,
                onEnterSandbox = onEnterSandbox,
                onOpenSettings = onOpenSettings
            )
        }
        is MarketUiState.Error -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ConnectionErrorCard(
                    errorMessage = marketState.message,
                    onRetryLive = onRetryLive,
                    onEnterSandbox = onEnterSandbox,
                    onOpenSettings = onOpenSettings
                )
            }
        }
        is MarketUiState.Ready -> {
            val fin = LocalFinancialColors.current
            var viewMode by remember { mutableStateOf(MarketViewMode.CARDS) }
            var sortColumn by remember { mutableStateOf(MarketSortColumn.PRICE_CHANGE) }
            var sortAscending by remember { mutableStateOf(false) }
            var tableHeaderOverride by remember { mutableStateOf(false) }
            var activeSheet by remember { mutableStateOf<MarketSheetType?>(null) }

            val effectiveViewMode = viewMode

            val pinnedStocks = remember(marketState.stocks, pinnedCodes) {
                marketState.stocks.filter { it.insCode in pinnedCodes }
            }
            val displayedStocks = remember(filteredStocks, effectiveViewMode, sortColumn, sortAscending, tableHeaderOverride) {
                if (effectiveViewMode == MarketViewMode.TABLE && tableHeaderOverride) {
                    sortStocksForGrid(filteredStocks, sortColumn, sortAscending)
                } else {
                    filteredStocks
                }
            }

            val listState = rememberLazyListState()
            val gridHorizontalScroll = rememberScrollState()
            val coroutineScope = rememberCoroutineScope()
            val sentimentSummary = marketState.marketSentiment ?: remember(marketState.overview, marketState.stocks) {
                SignalAndRadarEngine.evaluateMarketSentiment(
                    overview = marketState.overview,
                    snapshots = marketState.stocks
                )
            }

            val activeFiltersCount = (if (activeFilter != MarketFilter.ALL) 1 else 0) +
                (if (selectedSector != null) 1 else 0) +
                (if (activeSort != MarketSortOption.GAINERS_DESC) 1 else 0)

            val listStartIndex = 2 + (if (pinnedStocks.isNotEmpty()) 1 else 0) + 1

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = modifier.fillMaxSize()
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val gridColumns = if (maxWidth >= 600.dp) 2 else 1

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(contentType = "status_banner") {
                            val dateTimeStamp = listOf(marketState.overview.lastDateLabel, marketState.overview.lastUpdateTime)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                            DataSourceStatusBanner(
                                sourceMode = marketState.sourceMode,
                                lastTime = dateTimeStamp,
                                isDeltaUpdate = marketState.isDeltaUpdate,
                                sessionTitle = sessionStatus.tehranTimeLabel,
                                sessionPhase = sessionStatus.phase,
                                connectionWarning = marketState.liveConnectionWarning,
                                onSwitchLive = onRetryLive,
                                onOpenSettings = onOpenSettings
                            )
                        }

                        item(contentType = "hero_card") {
                            MarketHeroOverviewCard(
                                overview = marketState.overview,
                                equityNetFlowRial = sentimentSummary.equityNetIndividualFlowRial,
                                fixedIncomeNetFlowRial = sentimentSummary.fixedIncomeNetFlowRial,
                                isRefreshing = isRefreshing,
                                onRefresh = onRefresh
                            )
                        }

                        item(contentType = "bento_grid") {
                            BentoPulseGrid(
                                offerings = marketState.ipoOfferings,
                                sentiment = sentimentSummary,
                                macroTickers = marketState.macroTickers,
                                sectors = marketState.sectors,
                                selectedSector = selectedSector,
                                simpleUiMode = simpleUiMode,
                                onOpenIpoRadar = onOpenIpoRadar,
                                onOpenSentiment = { activeSheet = MarketSheetType.SENTIMENT },
                                onOpenMacro = { activeSheet = MarketSheetType.MACRO },
                                onOpenSectors = { activeSheet = MarketSheetType.SECTORS }
                            )
                        }

                        if (pinnedStocks.isNotEmpty()) {
                            item(contentType = "pinned_watch") {
                                PinnedQuickWatchlistBar(
                                    pinnedStocks = pinnedStocks,
                                    onUnpin = onTogglePin,
                                    onOpenSymbol = onOpenSymbol
                                )
                            }
                        }

                        stickyHeader(contentType = "sticky_market_controls") {
                            Surface(
                                color = MaterialTheme.colorScheme.background.copy(alpha = 0.96f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // BourseView Search + Filter Sheet Button + Simple/Pro Toggle
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = searchQuery,
                                            onValueChange = onSearchChange,
                                            placeholder = {
                                                Text(
                                                    text = stringResource(R.string.search_symbol_hint),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Outlined.Search, contentDescription = "جستجو", modifier = Modifier.size(18.dp))
                                            },
                                            trailingIcon = {
                                                if (searchQuery.isNotEmpty()) {
                                                    IconButton(onClick = { onSearchChange("") }) {
                                                        Icon(Icons.Outlined.Close, contentDescription = "پاک کردن", modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            },
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                                unfocusedBorderColor = fin.border,
                                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("market_search_input")
                                        )

                                        // Filter & Sort Sheet Trigger
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(
                                                    if (activeFiltersCount > 0) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.surfaceContainerLow
                                                )
                                                .border(
                                                    1.dp,
                                                    if (activeFiltersCount > 0) MaterialTheme.colorScheme.primary else fin.border,
                                                    RoundedCornerShape(14.dp)
                                                )
                                                .clickable { activeSheet = MarketSheetType.FILTERS }
                                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                                .testTag("open_filters_sheet_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Tune,
                                                    contentDescription = "فیلتر و مرتب‌سازی",
                                                    tint = if (activeFiltersCount > 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                if (activeFiltersCount > 0) {
                                                    Text(
                                                        text = TseFormatter.toPersianDigits(activeFiltersCount.toString()),
                                                        fontFamily = VazirmatnFamily,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White
                                                    )
                                                }
                                            }
                                        }

                                        // 1-Tap Simple / Pro Mode Button
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(
                                                    if (simpleUiMode) fin.bullishContainer
                                                    else MaterialTheme.colorScheme.surfaceContainerLow
                                                )
                                                .border(
                                                    1.dp,
                                                    if (simpleUiMode) fin.bullish.copy(alpha = 0.55f) else fin.border,
                                                    RoundedCornerShape(14.dp)
                                                )
                                                .clickable { onToggleSimpleUiMode(!simpleUiMode) }
                                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                                .testTag("simple_pro_mode_pill"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (simpleUiMode) "نمای ساده" else "حرفه‌ای",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (simpleUiMode) fin.bullish else MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }

                                    // Fintech Segmented Pill Switcher: نمای بازار / نقشه بازار / جدول تابلو
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(50))
                                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                            .border(1.dp, fin.border, RoundedCornerShape(50))
                                            .padding(4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        MarketViewMode.entries.forEach { mode ->
                                            val selected = mode == viewMode
                                            val modeIcon = when (mode) {
                                                MarketViewMode.CARDS -> Icons.Outlined.ViewAgenda
                                                MarketViewMode.TREEMAP -> Icons.Outlined.GridView
                                                MarketViewMode.TABLE -> Icons.Outlined.TableRows
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(
                                                        if (selected) {
                                                            Brush.horizontalGradient(
                                                                colors = listOf(fin.brandHeader, fin.brandHeaderEnd)
                                                            )
                                                        } else {
                                                            Brush.horizontalGradient(
                                                                colors = listOf(Color.Transparent, Color.Transparent)
                                                            )
                                                        }
                                                    )
                                                    .clickable { viewMode = mode }
                                                    .padding(horizontal = 6.dp, vertical = 8.dp)
                                                    .testTag("view_mode_${mode.name.lowercase()}"),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = modeIcon,
                                                    contentDescription = null,
                                                    tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = mode.titleFa,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }

                                    // 1-Tap Fintech Quick Sort & Scope Pills
                                    val quickSortOptions = remember {
                                        listOf(
                                            MarketSortOption.GAINERS_DESC,
                                            MarketSortOption.SMART_MONEY_DESC,
                                            MarketSortOption.VALUE_DESC,
                                            MarketSortOption.VOLUME_RATIO_DESC,
                                            MarketSortOption.SIGNAL_SCORE_DESC,
                                            MarketSortOption.LOSERS_ASC
                                        )
                                    }
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        items(quickSortOptions, key = { it.name }) { opt ->
                                            val isSelected = activeSort == opt && !(effectiveViewMode == MarketViewMode.TABLE && tableHeaderOverride)
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = {
                                                    tableHeaderOverride = false
                                                    onSortSelect(opt)
                                                },
                                                shape = RoundedCornerShape(50),
                                                label = {
                                                    Text(
                                                        text = opt.shortFa,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                    selectedLabelColor = Color.White,
                                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                                ),
                                                border = FilterChipDefaults.filterChipBorder(
                                                    enabled = true,
                                                    selected = isSelected,
                                                    borderColor = fin.border
                                                ),
                                                modifier = Modifier.testTag("quick_sort_${opt.name.lowercase()}")
                                            )
                                        }
                                        item(key = "quick_buy_queue") {
                                            val queueActive = activeFilter == MarketFilter.BUY_QUEUE
                                            FilterChip(
                                                selected = queueActive,
                                                onClick = {
                                                    onFilterSelect(if (queueActive) MarketFilter.ALL else MarketFilter.BUY_QUEUE)
                                                },
                                                shape = RoundedCornerShape(50),
                                                label = {
                                                    Text(
                                                        text = "صف خرید",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = if (queueActive) FontWeight.Bold else FontWeight.Medium,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = fin.bullish,
                                                    selectedLabelColor = Color.White,
                                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                                ),
                                                border = FilterChipDefaults.filterChipBorder(
                                                    enabled = true,
                                                    selected = queueActive,
                                                    borderColor = fin.border
                                                ),
                                                modifier = Modifier.testTag("quick_filter_buy_queue")
                                            )
                                        }
                                    }

                                    val hasActiveFilter = searchQuery.isNotBlank() ||
                                        activeFilter != MarketFilter.ALL ||
                                        selectedSector != null ||
                                        activeSort != MarketSortOption.GAINERS_DESC ||
                                        tableHeaderOverride
                                    ActiveFilterResetBanner(
                                        visible = hasActiveFilter,
                                        summaryText = TseFormatter.toPersianDigits(
                                            buildString {
                                                append("نمایش ${displayedStocks.size} نماد")
                                                if (activeFilter != MarketFilter.ALL) append(" • ${activeFilter.titleFa}")
                                                if (selectedSector != null) append(" • صنعت $selectedSector")
                                                if (activeSort != MarketSortOption.GAINERS_DESC && !tableHeaderOverride) {
                                                    append(" • ${activeSort.shortFa}")
                                                }
                                            }
                                        ),
                                        onReset = {
                                            onSearchChange("")
                                            onFilterSelect(MarketFilter.ALL)
                                            onSectorSelect(null)
                                            tableHeaderOverride = false
                                            onSortSelect(MarketSortOption.GAINERS_DESC)
                                        }
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = TseFormatter.toPersianDigits(
                                                "${displayedStocks.size} نماد از ${marketState.stocks.size}"
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = if (effectiveViewMode == MarketViewMode.TABLE && tableHeaderOverride) {
                                                "مرتب‌سازی: ${sortColumn.titleFa}"
                                            } else {
                                                "مرتب‌سازی: ${activeSort.shortFa}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = fin.blueAccent,
                                            modifier = Modifier.clickable { activeSheet = MarketSheetType.FILTERS }
                                        )
                                    }
                                }
                            }
                        }

                        if (effectiveViewMode == MarketViewMode.TREEMAP) {
                            item(contentType = "treemap_heatmap") {
                                MarketTreemapHeatmapCard(
                                    sectors = marketState.sectors,
                                    stocks = displayedStocks,
                                    selectedSector = selectedSector,
                                    onSelectSector = onSectorSelect,
                                    onOpenSymbol = onOpenSymbol
                                )
                            }
                        }

                        if (displayedStocks.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "نمادی با این فیلتر یافت نشد.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else if (effectiveViewMode == MarketViewMode.TABLE) {
                            item(contentType = "grid_header") {
                                MarketDataGridHeader(
                                    sortColumn = sortColumn,
                                    sortAscending = sortAscending,
                                    horizontalScrollState = gridHorizontalScroll,
                                    onSelectSort = { col ->
                                        tableHeaderOverride = true
                                        if (sortColumn == col) {
                                            sortAscending = !sortAscending
                                        } else {
                                            sortColumn = col
                                            sortAscending = (col == MarketSortColumn.SYMBOL || col == MarketSortColumn.PE_RATIO)
                                        }
                                    }
                                )
                            }
                            items(
                                items = displayedStocks,
                                key = { it.insCode },
                                contentType = { "grid_row" }
                            ) { stock ->
                                MarketDataGridRow(
                                    stock = stock,
                                    isWatchlisted = stock.insCode in watchlistCodes,
                                    isPinned = stock.insCode in pinnedCodes,
                                    onToggleWatchlist = { onToggleWatchlist(stock.insCode) },
                                    onTogglePin = { onTogglePin(stock.insCode) },
                                    onClick = { onOpenSymbol(stock) },
                                    horizontalScrollState = gridHorizontalScroll,
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        placementSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        ),
                                        fadeOutSpec = tween(durationMillis = 180)
                                    )
                                )
                            }
                        } else {
                            responsiveCardGrid(
                                itemsList = displayedStocks,
                                columns = gridColumns,
                                keySelector = { it.insCode },
                                contentTypeTag = "ticker_card"
                            ) { stock, cardMod ->
                                StockTickerCard(
                                    stock = stock,
                                    isWatchlisted = stock.insCode in watchlistCodes,
                                    onToggleWatchlist = { onToggleWatchlist(stock.insCode) },
                                    onClick = { onOpenSymbol(stock) },
                                    modifier = cardMod,
                                    isPinned = stock.insCode in pinnedCodes,
                                    onTogglePin = { onTogglePin(stock.insCode) }
                                )
                            }
                        }
                    }
                }
            }

            if (activeSheet != null) {
                BackHandler { activeSheet = null }
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ModalBottomSheet(
                    onDismissRequest = { activeSheet = null },
                    sheetState = sheetState,
                    containerColor = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                ) {
                    when (activeSheet) {
                        MarketSheetType.FILTERS -> {
                            FilterAndSortSheetContent(
                                activeFilter = activeFilter,
                                activeSort = activeSort,
                                selectedSector = selectedSector,
                                sectors = marketState.sectors,
                                resultCount = displayedStocks.size,
                                onFilterSelect = onFilterSelect,
                                onSortSelect = { opt ->
                                    tableHeaderOverride = false
                                    onSortSelect(opt)
                                },
                                onSectorSelect = onSectorSelect,
                                onResetAll = {
                                    onSearchChange("")
                                    onFilterSelect(MarketFilter.ALL)
                                    onSectorSelect(null)
                                    tableHeaderOverride = false
                                    onSortSelect(MarketSortOption.GAINERS_DESC)
                                },
                                onDismiss = { activeSheet = null }
                            )
                        }
                        MarketSheetType.SENTIMENT -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "تحلیل احساسات و رژیم بازار",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                marketState.marketRegime?.let { regime ->
                                    MarketRegimeBannerCard(regime = regime)
                                }
                                MarketSentimentDashboardCard(
                                    sentiment = sentimentSummary,
                                    isRefreshing = isRefreshingSentiment || isRefreshing,
                                    onRefreshSentiment = onRefreshSentiment,
                                    onViewRisingSymbols = {
                                        onFilterSelect(MarketFilter.ALL)
                                        onSortSelect(MarketSortOption.GAINERS_DESC)
                                        activeSheet = null
                                        coroutineScope.launch { listState.animateScrollToItem(listStartIndex) }
                                    },
                                    onViewFallingSymbols = {
                                        onFilterSelect(MarketFilter.ALL)
                                        onSortSelect(MarketSortOption.LOSERS_ASC)
                                        activeSheet = null
                                        coroutineScope.launch { listState.animateScrollToItem(listStartIndex) }
                                    },
                                    onViewBuyQueues = {
                                        onFilterSelect(MarketFilter.BUY_QUEUE)
                                        activeSheet = null
                                        coroutineScope.launch { listState.animateScrollToItem(listStartIndex) }
                                    }
                                )
                                Spacer(Modifier.height(16.dp))
                            }
                        }
                        MarketSheetType.MACRO -> {
                            MacroMarketsSheetContent(
                                tickers = marketState.macroTickers
                            )
                        }
                        MarketSheetType.SECTORS -> {
                            SectorsSheetContent(
                                sectors = marketState.sectors,
                                selectedSector = selectedSector,
                                onSelectSector = { sec ->
                                    onSectorSelect(if (selectedSector == sec) null else sec)
                                    activeSheet = null
                                    coroutineScope.launch { listState.animateScrollToItem(listStartIndex) }
                                },
                                onClearSector = {
                                    onSectorSelect(null)
                                    activeSheet = null
                                }
                            )
                        }
                        null -> Unit
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarketHeroOverviewCard(
    overview: MarketOverview,
    equityNetFlowRial: Long,
    fixedIncomeNetFlowRial: Long,
    isRefreshing: Boolean,
    onRefresh: () -> Unit
) {
    val fin = LocalFinancialColors.current
    val totalUp = overview.totalIndexChange >= 0
    val eqUp = overview.equalWeightedChange >= 0
    val totalCount = overview.advancersCount + overview.declinersCount
    val breadthRatio = if (totalCount > 0) overview.advancersCount.toFloat() / totalCount.toFloat() else 0.5f

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Deep Fintech Gradient Hero Section with Vector Wave Motif
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(fin.brandHeader, fin.brandHeaderEnd)
                        )
                    )
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val wave = Path().apply {
                        moveTo(0f, size.height * 0.78f)
                        cubicTo(
                            size.width * 0.28f, size.height * 0.56f,
                            size.width * 0.52f, size.height * 0.88f,
                            size.width * 0.78f, size.height * 0.36f
                        )
                        lineTo(size.width * 1.04f, size.height * 0.16f)
                    }
                    drawPath(
                        path = wave,
                        color = Color.White.copy(alpha = 0.07f),
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawCircle(
                        color = Color(0xFF34D399).copy(alpha = 0.09f),
                        radius = size.height * 0.48f,
                        center = Offset(size.width * 0.90f, size.height * 0.14f)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "نمای کلی بازار و شاخص‌ها",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .padding(horizontal = 10.dp, vertical = 2.5.dp)
                            ) {
                                Text(
                                    text = overview.marketStateTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFBFDBFE),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .border(0.8.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                .testTag("refresh_market_button")
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "بروزرسانی بازار",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IndexTile(
                            title = "شاخص کل",
                            value = if (overview.totalIndex > 0.0) TseFormatter.price(overview.totalIndex) else "--",
                            changePct = if (overview.totalIndex > 0.0) TseFormatter.percent(overview.totalIndexChangePct) else "--",
                            isUp = totalUp,
                            accentColor = Color(0xFF60A5FA),
                            modifier = Modifier.weight(1f)
                        )
                        IndexTile(
                            title = "شاخص هم‌وزن",
                            value = if (overview.equalWeightedIndex > 0.0) TseFormatter.price(overview.equalWeightedIndex) else "--",
                            changePct = if (overview.equalWeightedIndex > 0.0) TseFormatter.percent(overview.equalWeightedChangePct) else "--",
                            isUp = eqUp,
                            accentColor = Color(0xFF34D399),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = TseFormatter.toPersianDigits("مثبت: ${overview.advancersCount}"),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = fin.bullish,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "ارزش: ${TseFormatter.marketValueCompact(overview.totalValueRial)} • حجم: ${TseFormatter.volumeShort(overview.totalVolume)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = TseFormatter.toPersianDigits("منفی: ${overview.declinersCount}"),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = fin.bearish,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                LinearProgressIndicator(
                    progress = { breadthRatio },
                    color = fin.bullish,
                    trackColor = fin.bearish.copy(alpha = 0.30f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "پول حقیقی سهام: ${TseFormatter.rialToTomansCompact(equityNetFlowRial)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (equityNetFlowRial >= 0) fin.bullish else fin.bearish,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (fixedIncomeNetFlowRial != 0L) {
                        Text(
                            text = "درآمد ثابت: ${TseFormatter.rialToTomansCompact(fixedIncomeNetFlowRial)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IndexTile(
    title: String,
    value: String,
    changePct: String,
    isUp: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val badgeBg = if (isUp) Color(0xFF10B981) else Color(0xFFEF4444)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.09f))
            .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFD6E6FA),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(badgeBg)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                AnimatedPercentText(
                    changePct = if (isUp) 1.0 else -1.0,
                    formattedText = changePct,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                (slideInVertically(tween(220, easing = FastOutSlowInEasing)) { h -> -h / 2 } +
                    fadeIn(animationSpec = tween(200))).togetherWith(
                    slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { h -> h / 2 } +
                        fadeOut(animationSpec = tween(140))
                )
            },
            label = "index_tile_value"
        ) { targetVal ->
            Text(
                text = targetVal,
                fontFamily = VazirmatnFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                lineHeight = 24.sp,
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BentoPulseGrid(
    offerings: List<IpoOfferingItem>,
    sentiment: MarketSentimentSummary,
    macroTickers: List<MacroTicker>,
    sectors: List<SectorRotationStat>,
    selectedSector: String?,
    simpleUiMode: Boolean,
    onOpenIpoRadar: () -> Unit,
    onOpenSentiment: () -> Unit,
    onOpenMacro: () -> Unit,
    onOpenSectors: () -> Unit
) {
    val fin = LocalFinancialColors.current
    val todayIpoCount = offerings.count { it.status == IpoStatus.TODAY }
    val leadIpo = offerings.firstOrNull()
    val ipoAccent = if (todayIpoCount > 0) fin.bullish else fin.indigoAccent

    val sentimentAccent = when {
        sentiment.sentimentScore >= 58 -> fin.bullish
        sentiment.sentimentScore <= 42 -> fin.bearish
        else -> fin.warning
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Bento Tile 1: IPO Radar
            BentoWidgetTile(
                title = "عرضه اولیه",
                headline = if (todayIpoCount > 0 && leadIpo != null) {
                    "امروز: ${leadIpo.symbol}"
                } else if (offerings.isNotEmpty()) {
                    "${TseFormatter.toPersianDigits(offerings.size.toString())} عرضه پیش‌رو"
                } else {
                    "تقویم عرضه‌ها"
                },
                subtitle = leadIpo?.offeringDateLabel?.let { TseFormatter.toPersianDigits(it) } ?: "بررسی عرضه‌های کدال",
                icon = Icons.Outlined.AutoAwesome,
                accentColor = ipoAccent,
                showPulse = todayIpoCount > 0,
                onClick = onOpenIpoRadar,
                modifier = Modifier
                    .weight(1f)
                    .testTag("home_ipo_shortcut_banner")
            )

            // Bento Tile 2: Sentiment & Market Regime
            BentoWidgetTile(
                title = "احساسات و رژیم",
                headline = "${TseFormatter.toPersianDigits(sentiment.sentimentScore.toString())}/۱۰۰ • ${sentiment.sentimentLabelFa}",
                subtitle = TseFormatter.toPersianDigits("مثبت ${sentiment.risingCount} | منفی ${sentiment.fallingCount}"),
                icon = Icons.Outlined.Insights,
                accentColor = sentimentAccent,
                showPulse = false,
                onClick = onOpenSentiment,
                modifier = Modifier
                    .weight(1f)
                    .testTag("bento_sentiment_tile")
            )
        }

        if (!simpleUiMode && (macroTickers.isNotEmpty() || sectors.isNotEmpty())) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (macroTickers.isNotEmpty()) {
                    val leadMacro = macroTickers.first()
                    val macroColor = if (leadMacro.changePct >= 0) fin.bullish else fin.bearish
                    BentoWidgetTile(
                        title = "طلا، سکه و ارز",
                        headline = "${leadMacro.titleFa}: ${TseFormatter.percent(leadMacro.changePct)}",
                        subtitle = TseFormatter.toPersianDigits("${leadMacro.priceFormatted} ${leadMacro.unitFa}"),
                        icon = Icons.Outlined.CurrencyExchange,
                        accentColor = macroColor,
                        showPulse = false,
                        onClick = onOpenMacro,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bento_macro_tile")
                    )
                }

                if (sectors.isNotEmpty()) {
                    val topSector = sectors.first()
                    val sectorColor = if (selectedSector != null || topSector.avgChangePct >= 0) fin.blueAccent else fin.bearish
                    BentoWidgetTile(
                        title = "صنایع پیشرو",
                        headline = selectedSector ?: topSector.sectorName,
                        subtitle = if (selectedSector != null) {
                            "فیلتر فعال • تغییر یا حذف"
                        } else {
                            "${TseFormatter.percent(topSector.avgChangePct)} • ${TseFormatter.toPersianDigits(sectors.size.toString())} صنعت"
                        },
                        icon = Icons.Outlined.PieChart,
                        accentColor = sectorColor,
                        showPulse = false,
                        onClick = onOpenSectors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bento_sectors_tile")
                    )
                }
            }
        }
    }
}

@Composable
private fun BentoWidgetTile(
    title: String,
    headline: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    showPulse: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, accentColor.copy(alpha = 0.24f), RoundedCornerShape(18.dp))
            .pressBounceClickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.07f),
                            MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (showPulse) {
                    PulsingLiveDot(color = accentColor, active = true, size = 7.dp)
                }
            }
            Text(
                text = headline,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = accentColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterAndSortSheetContent(
    activeFilter: MarketFilter,
    activeSort: MarketSortOption,
    selectedSector: String?,
    sectors: List<SectorRotationStat>,
    resultCount: Int,
    onFilterSelect: (MarketFilter) -> Unit,
    onSortSelect: (MarketSortOption) -> Unit,
    onSectorSelect: (String?) -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val fin = LocalFinancialColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.FilterList, contentDescription = null, tint = fin.blueAccent)
                Text(
                    text = "فیلتر و مرتب‌سازی نمادها",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "${TseFormatter.toPersianDigits(resultCount.toString())} نماد",
                style = MaterialTheme.typography.labelMedium,
                color = fin.blueAccent,
                fontWeight = FontWeight.Bold
            )
        }

        Text(
            text = "دسته‌بندی بازار و پول هوشمند",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MarketFilter.entries.forEach { filter ->
                val selected = filter == activeFilter
                FilterChip(
                    selected = selected,
                    onClick = { onFilterSelect(filter) },
                    shape = RoundedCornerShape(50),
                    label = {
                        Text(
                            text = filter.titleFa,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                )
            }
        }

        HorizontalDivider(color = fin.border.copy(alpha = 0.6f))

        Text(
            text = "مرتب‌سازی بر اساس",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MarketSortOption.entries.forEach { option ->
                val selected = option == activeSort
                FilterChip(
                    selected = selected,
                    onClick = { onSortSelect(option) },
                    shape = RoundedCornerShape(50),
                    label = {
                        Text(
                            text = option.titleFa,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("sort_${option.name.lowercase()}")
                )
            }
        }

        if (sectors.isNotEmpty()) {
            HorizontalDivider(color = fin.border.copy(alpha = 0.6f))
            Text(
                text = "فیلتر صنعت برتر",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                sectors.take(10).forEach { sec ->
                    val selected = selectedSector == sec.sectorName
                    FilterChip(
                        selected = selected,
                        onClick = { onSectorSelect(if (selected) null else sec.sectorName) },
                        shape = RoundedCornerShape(50),
                        label = {
                            Text(
                                text = sec.sectorName,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onResetAll,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
            ) {
                Text("پاک کردن فیلترها", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
            ) {
                Text("نمایش نتایج", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun MacroMarketsSheetContent(tickers: List<MacroTicker>) {
    val fin = LocalFinancialColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "نرخ لحظه‌ای طلا، سکه، ارز و کامودیتی‌ها",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        tickers.forEach { ticker ->
            val isUp = ticker.changePct >= 0
            val changeAccent = if (isUp) fin.bullish else fin.bearish
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, fin.border, RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ticker.titleFa,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = ticker.sourceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = TseFormatter.toPersianDigits("${ticker.priceFormatted} ${ticker.unitFa}"),
                            fontFamily = VazirmatnFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (isUp) fin.bullishContainer else fin.bearishContainer)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = TseFormatter.percent(ticker.changePct),
                                fontFamily = VazirmatnFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = changeAccent
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SectorsSheetContent(
    sectors: List<SectorRotationStat>,
    selectedSector: String?,
    onSelectSector: (String) -> Unit,
    onClearSector: () -> Unit
) {
    val fin = LocalFinancialColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "جریان پول و بازدهی صنایع",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (selectedSector != null) {
                Text(
                    text = "حذف فیلتر صنعت",
                    style = MaterialTheme.typography.labelMedium,
                    color = fin.blueAccent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(fin.blueSurface)
                        .clickable(onClick = onClearSector)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }

        sectors.take(15).forEach { sector ->
            val isSelected = selectedSector == sector.sectorName
            val isInflow = sector.netSmartMoneyRial >= 0L
            val accent = if (isInflow) fin.bullish else fin.bearish
            val netMT = sector.netSmartMoneyRial / 10_000_000.0
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isSelected) fin.blueSurface else MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) fin.blueAccent else fin.border,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable { onSelectSector(sector.sectorName) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = TseFormatter.toPersianDigits("#${sector.rank}  ${sector.sectorName}"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = TseFormatter.toPersianDigits("${sector.bullishCount}/${sector.symbolCount} مثبت • قدرت ${TseFormatter.decimal(sector.avgBuyerPower, 1)}"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = TseFormatter.percent(sector.avgChangePct),
                            fontFamily = VazirmatnFamily,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (sector.avgChangePct >= 0) fin.bullish else fin.bearish
                        )
                        Text(
                            text = TseFormatter.toPersianDigits("پول: ${SignalAndRadarEngine.formatTomansShort(netMT)}"),
                            fontFamily = VazirmatnFamily,
                            fontSize = 11.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accent
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
