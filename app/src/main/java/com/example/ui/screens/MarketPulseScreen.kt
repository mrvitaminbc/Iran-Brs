package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.MarketSessionStatus
import com.example.domain.SignalAndRadarEngine
import com.example.model.MacroTicker
import com.example.model.MarketOverview
import com.example.model.SectorRotationStat
import com.example.model.StockSnapshot
import com.example.ui.components.ActiveFilterResetBanner
import com.example.ui.components.ConnectionErrorCard
import com.example.ui.components.DataSourceStatusBanner
import com.example.ui.components.MarketDataGridHeader
import com.example.ui.components.MarketDataGridRow
import com.example.ui.components.MarketRegimeBannerCard
import com.example.ui.components.MarketSentimentDashboardCard
import com.example.ui.components.MarketSortColumn
import com.example.ui.components.MarketTreemapHeatmapCard
import com.example.ui.components.PinnedQuickWatchlistBar
import com.example.ui.components.ShimmerMarketLoadingView
import com.example.ui.components.StockTickerCard
import com.example.ui.components.TseFormatter
import com.example.ui.components.pressBounceClickable
import com.example.ui.components.responsiveCardGrid
import com.example.ui.components.sortStocksForGrid
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.viewmodel.MarketFilter
import com.example.ui.viewmodel.MarketSortOption
import com.example.ui.viewmodel.MarketUiState

private enum class MarketViewMode(val titleFa: String) {
    CARDS("کارت‌ها"),
    TREEMAP("نقشه حرارتی"),
    TABLE("جدول حرفه‌ای")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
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
    pinnedCodes: Set<String> = emptySet(),
    onTogglePin: (String) -> Unit = {},
    activeSort: MarketSortOption = MarketSortOption.VALUE_DESC,
    onSortSelect: (MarketSortOption) -> Unit = {},
    isRefreshingSentiment: Boolean = false,
    onRefreshSentiment: () -> Unit = onRefresh
) {
    when (marketState) {
        is MarketUiState.Loading -> {
            ShimmerMarketLoadingView(
                statusLabel = "در حال دریافت داده‌های لحظه‌ای از همه تالارهای بورس تهران...",
                modifier = modifier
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
            var viewMode by remember { mutableStateOf(MarketViewMode.CARDS) }
            var sortColumn by remember { mutableStateOf(MarketSortColumn.SIGNAL_SCORE) }
            var sortAscending by remember { mutableStateOf(false) }
            var tableHeaderOverride by remember { mutableStateOf(false) }
            var sortMenuExpanded by remember { mutableStateOf(false) }

            val pinnedStocks = remember(marketState.stocks, pinnedCodes) {
                marketState.stocks.filter { it.insCode in pinnedCodes }
            }
            val displayedStocks = remember(filteredStocks, viewMode, sortColumn, sortAscending, tableHeaderOverride) {
                if (viewMode == MarketViewMode.TABLE && tableHeaderOverride) {
                    sortStocksForGrid(filteredStocks, sortColumn, sortAscending)
                } else {
                    filteredStocks
                }
            }

            val listState = rememberLazyListState()
            val coroutineScope = rememberCoroutineScope()
            val sentimentSummary = marketState.marketSentiment ?: remember(marketState.overview, marketState.stocks) {
                SignalAndRadarEngine.evaluateMarketSentiment(
                    overview = marketState.overview,
                    snapshots = marketState.stocks
                )
            }
            val hasMacro = marketState.macroTickers.isNotEmpty()
            val hasRegime = marketState.marketRegime != null
            val hasSectors = marketState.sectors.isNotEmpty()

            // Calculate exact LazyColumn item indices for instant jump navigation
            // 0: status_banner, 1: quick_jump_bar, 2: pinned_watch, (3: macro_strip if hasMacro)
            val heroIndex = 3 + (if (hasMacro) 1 else 0)
            val sentimentIndex = heroIndex + 1
            val regimeOrSectorsIndex = sentimentIndex + 1
            val searchIndex = sentimentIndex + 1 + (if (hasRegime) 1 else 0) + (if (hasSectors) 1 else 0)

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
                        contentPadding = PaddingValues(16.dp),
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

                        item(contentType = "quick_jump_bar") {
                            val fin = LocalFinancialColors.current
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.testTag("market_jump_pills")
                            ) {
                                val jumpTargets = buildList {
                                    add(Triple("نمای کلی شاخص", heroIndex, Triple(fin.blueSurface, fin.blueBorder, fin.blueAccent)))
                                    add(Triple("احساسات بازار", sentimentIndex, Triple(fin.tealSurface, fin.tealBorder, fin.mintAccent)))
                                    if (hasRegime || hasSectors) {
                                        add(Triple("رژیم و صنایع", regimeOrSectorsIndex, Triple(fin.orangeSurface, fin.orangeBorder, fin.orangeAccent)))
                                    }
                                    add(Triple("جدول و لیست نمادها", searchIndex, Triple(fin.yellowSurface, fin.yellowBorder, fin.yellowAccent)))
                                }
                                items(jumpTargets, key = { it.first }) { (label, targetIdx, palette) ->
                                    val (pillBg, pillBorder, pillAccent) = palette
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            coroutineScope.launch {
                                                listState.animateScrollToItem(targetIdx)
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        border = androidx.compose.material3.FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = false,
                                            borderColor = pillBorder,
                                            borderWidth = 1.dp
                                        ),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = pillBg,
                                            labelColor = pillAccent
                                        ),
                                        modifier = Modifier.testTag("jump_pill_${targetIdx}")
                                    )
                                }
                            }
                        }

                item(contentType = "pinned_watch") {
                    PinnedQuickWatchlistBar(
                        pinnedStocks = pinnedStocks,
                        onUnpin = onTogglePin,
                        onOpenSymbol = onOpenSymbol
                    )
                }

                if (hasMacro) {
                    item(contentType = "macro_strip") {
                        MacroMarketsStrip(tickers = marketState.macroTickers)
                    }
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

                item(contentType = "market_sentiment") {
                    MarketSentimentDashboardCard(
                        sentiment = sentimentSummary,
                        isRefreshing = isRefreshingSentiment || isRefreshing,
                        onRefreshSentiment = onRefreshSentiment,
                        onViewRisingSymbols = {
                            onFilterSelect(MarketFilter.ALL)
                            if (selectedSector != null) onSectorSelect(selectedSector)
                            onSortSelect(MarketSortOption.GAINERS_DESC)
                            coroutineScope.launch { listState.animateScrollToItem(searchIndex) }
                        },
                        onViewFallingSymbols = {
                            onFilterSelect(MarketFilter.ALL)
                            if (selectedSector != null) onSectorSelect(selectedSector)
                            onSortSelect(MarketSortOption.LOSERS_ASC)
                            coroutineScope.launch { listState.animateScrollToItem(searchIndex) }
                        },
                        onViewBuyQueues = {
                            onFilterSelect(MarketFilter.BUY_QUEUE)
                            coroutineScope.launch { listState.animateScrollToItem(searchIndex) }
                        }
                    )
                }

                marketState.marketRegime?.let { regime ->
                    item(contentType = "market_regime") {
                        MarketRegimeBannerCard(regime = regime)
                    }
                }

                if (hasSectors) {
                    item(contentType = "sector_rotation") {
                        SectorRotationSection(
                            sectors = marketState.sectors,
                            selectedSector = selectedSector,
                            onSelectSector = onSectorSelect
                        )
                    }
                }

                stickyHeader(contentType = "sticky_market_controls") {
                    val fin = LocalFinancialColors.current
                    Surface(
                        color = fin.blueSurfaceEnd.copy(alpha = 0.96f),
                        tonalElevation = 2.dp,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.8.dp, fin.blueBorder.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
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
                                        focusedBorderColor = fin.blueAccent,
                                        unfocusedBorderColor = fin.blueBorder,
                                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("market_search_input")
                                )

                                Box {
                                    Row(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(fin.orangeSurface)
                                            .border(
                                                1.dp,
                                                if (activeSort != MarketSortOption.VALUE_DESC) fin.orangeAccent else fin.orangeBorder,
                                                RoundedCornerShape(12.dp)
                                            )
                                            .clickable { sortMenuExpanded = true }
                                            .padding(horizontal = 10.dp, vertical = 10.dp)
                                            .testTag("market_sort_menu_button"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.Sort,
                                            contentDescription = "مرتب‌سازی",
                                            tint = fin.orangeAccent,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Icon(
                                            imageVector = Icons.Outlined.ArrowDropDown,
                                            contentDescription = null,
                                            tint = fin.orangeAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = sortMenuExpanded,
                                        onDismissRequest = { sortMenuExpanded = false },
                                        modifier = Modifier.testTag("market_sort_dropdown_menu")
                                    ) {
                                        MarketSortOption.entries.forEach { option ->
                                            val selected = option == activeSort
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = option.titleFa,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (selected) fin.blueAccent else MaterialTheme.colorScheme.onSurface
                                                    )
                                                },
                                                trailingIcon = if (selected) {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Check,
                                                            contentDescription = null,
                                                            tint = fin.blueAccent,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                } else null,
                                                onClick = {
                                                    tableHeaderOverride = false
                                                    onSortSelect(option)
                                                    sortMenuExpanded = false
                                                },
                                                modifier = Modifier.testTag("sort_menu_${option.name.lowercase()}")
                                            )
                                        }
                                    }
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(MarketFilter.entries) { filter ->
                                    val selected = filter == activeFilter
                                    val (selBg, selFg) = when (filter) {
                                        MarketFilter.BUY_QUEUE, MarketFilter.SMART_MONEY, MarketFilter.CODE_TO_CODE ->
                                            fin.tealSurface to fin.bullish
                                        MarketFilter.OPTIONS, MarketFilter.PAYEH ->
                                            fin.orangeSurface to fin.orangeAccent
                                        MarketFilter.ETF, MarketFilter.COMMODITY_ENERGY ->
                                            fin.yellowSurface to fin.yellowAccent
                                        else -> fin.blueSurface to fin.blueAccent
                                    }
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onFilterSelect(filter) },
                                        label = {
                                            Text(
                                                filter.titleFa,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = selBg,
                                            selectedLabelColor = selFg
                                        ),
                                        modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    items(MarketSortOption.entries) { option ->
                                        val selected = option == activeSort && !tableHeaderOverride
                                        val (chipBg, chipTint) = when (option) {
                                            MarketSortOption.GAINERS_DESC,
                                            MarketSortOption.CLOSING_GAINERS_DESC,
                                            MarketSortOption.SMART_MONEY_DESC,
                                            MarketSortOption.BUYER_POWER_DESC -> fin.tealSurface to fin.bullish
                                            MarketSortOption.LOSERS_ASC -> fin.orangeSurface to fin.orangeAccent
                                            else -> fin.blueSurface to fin.blueAccent
                                        }
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                tableHeaderOverride = false
                                                onSortSelect(option)
                                            },
                                            label = {
                                                Text(
                                                    text = option.shortFa,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = chipBg,
                                                selectedLabelColor = chipTint
                                            ),
                                            modifier = Modifier.testTag("sort_${option.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(MarketViewMode.entries) { mode ->
                                    val selected = mode == viewMode
                                    val modeIcon = when (mode) {
                                        MarketViewMode.CARDS -> Icons.Outlined.ViewAgenda
                                        MarketViewMode.TREEMAP -> Icons.Outlined.GridView
                                        MarketViewMode.TABLE -> Icons.Outlined.TableRows
                                    }
                                    val (modeBg, modeFg) = when (mode) {
                                        MarketViewMode.CARDS -> fin.blueSurface to fin.blueAccent
                                        MarketViewMode.TREEMAP -> fin.orangeSurface to fin.orangeAccent
                                        MarketViewMode.TABLE -> fin.yellowSurface to fin.yellowAccent
                                    }
                                    FilterChip(
                                        selected = selected,
                                        onClick = { viewMode = mode },
                                        leadingIcon = {
                                            Icon(modeIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                        label = {
                                            Text(
                                                mode.titleFa,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = modeBg,
                                            selectedLabelColor = modeFg,
                                            selectedLeadingIconColor = modeFg
                                        ),
                                        modifier = Modifier.testTag("view_mode_${mode.name.lowercase()}")
                                    )
                                }
                            }
                            val hasActiveFilter = searchQuery.isNotBlank() ||
                                activeFilter != MarketFilter.ALL ||
                                selectedSector != null ||
                                activeSort != MarketSortOption.VALUE_DESC ||
                                tableHeaderOverride
                            ActiveFilterResetBanner(
                                visible = hasActiveFilter,
                                summaryText = buildString {
                                    append("نمایش ${displayedStocks.size} نماد")
                                    if (activeFilter != MarketFilter.ALL) append(" • ${activeFilter.titleFa}")
                                    if (selectedSector != null) append(" • صنعت $selectedSector")
                                    if (activeSort != MarketSortOption.VALUE_DESC && !tableHeaderOverride) {
                                        append(" • ترتیب: ${activeSort.shortFa}")
                                    }
                                },
                                onReset = {
                                    onSearchChange("")
                                    onFilterSelect(MarketFilter.ALL)
                                    onSectorSelect(null)
                                    tableHeaderOverride = false
                                    onSortSelect(MarketSortOption.VALUE_DESC)
                                }
                            )
                            Text(
                                text = "پایش بازار: ${displayedStocks.size} نماد (از کل ${marketState.stocks.size} نماد) • ترتیب: ${if (viewMode == MarketViewMode.TABLE && tableHeaderOverride) sortColumn.titleFa else activeSort.titleFa}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(
                                thickness = 0.8.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    }
                }

                if (viewMode == MarketViewMode.TREEMAP) {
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
                } else if (viewMode == MarketViewMode.TABLE) {
                    item(contentType = "grid_header") {
                        MarketDataGridHeader(
                            sortColumn = sortColumn,
                            sortAscending = sortAscending,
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
                            onClick = { onOpenSymbol(stock) }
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
        }
    }
}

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

    val heroBorderBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF38BDF8),
            Color(0xFFFACC15),
            Color(0xFFFB923C)
        )
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.4.dp, heroBorderBrush, RoundedCornerShape(20.dp))
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_market_hero),
            contentDescription = "نمای کلی بازار بورس",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xDE134688),
                            Color(0xDE3D1D72),
                            Color(0xDA0E4D56)
                        )
                    )
                )
        )
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "نبض لحظه‌ای بورس ایران",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = overview.marketStateTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFDE047),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0x5538BDF8))
                        .testTag("refresh_market_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color(0xFF38BDF8), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.Refresh, contentDescription = "بروزرسانی بازار", tint = Color.White)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IndexTile(
                    title = "شاخص کل",
                    value = if (overview.totalIndex > 0.0) TseFormatter.price(overview.totalIndex) else "--",
                    changePct = if (overview.totalIndex > 0.0) TseFormatter.percent(overview.totalIndexChangePct) else "--",
                    isUp = totalUp,
                    accentColor = Color(0xFF38BDF8),
                    modifier = Modifier.weight(1f)
                )
                IndexTile(
                    title = "شاخص هم‌وزن",
                    value = if (overview.equalWeightedIndex > 0.0) TseFormatter.price(overview.equalWeightedIndex) else "--",
                    changePct = if (overview.equalWeightedIndex > 0.0) TseFormatter.percent(overview.equalWeightedChangePct) else "--",
                    isUp = eqUp,
                    accentColor = Color(0xFFFB923C),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "مثبت: ${overview.advancersCount} نماد",
                    style = MaterialTheme.typography.bodySmall,
                    color = fin.bullish,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "ارزش کل: ${TseFormatter.marketValueCompact(overview.totalValueRial)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1.25f)
                )
                Text(
                    text = "منفی: ${overview.declinersCount} نماد",
                    style = MaterialTheme.typography.bodySmall,
                    color = fin.bearish,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { breadthRatio },
                color = fin.bullish,
                trackColor = fin.bearish.copy(alpha = 0.7f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp))
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "پول حقیقی سهام: ${TseFormatter.rialToTomansCompact(equityNetFlowRial)}",
                style = MaterialTheme.typography.labelMedium,
                color = if (equityNetFlowRial >= 0) fin.bullish else fin.bearish,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (fixedIncomeNetFlowRial != 0L) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "صندوق‌های درآمد ثابت: ${TseFormatter.rialToTomansCompact(fixedIncomeNetFlowRial)} • کل بازار: ${TseFormatter.rialToTomansCompact(overview.netMarketIndividualFlowRial)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFCBD5E1),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
    val fin = LocalFinancialColors.current
    val accent = if (isUp) fin.bullish else fin.bearish
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.36f),
                        Color(0xB80E2244)
                    )
                )
            )
            .border(1.dp, accentColor.copy(alpha = 0.8f), RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFCBD5E1),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
            },
            label = "index_tile_value"
        ) { targetVal ->
            Text(
                text = targetVal,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = changePct,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = accent,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SectorRotationSection(
    sectors: List<SectorRotationStat>,
    selectedSector: String?,
    onSelectSector: (String?) -> Unit
) {
    val fin = LocalFinancialColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "نقشه حرارتی و جریان صنایع",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selectedSector != null) {
                Text(
                    text = "حذف فیلتر صنعت",
                    style = MaterialTheme.typography.labelMedium,
                    color = fin.cyanAccent,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(fin.cyanAccent.copy(alpha = 0.12f))
                        .clickable { onSelectSector(null) }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(sectors.take(10), key = { it.sectorName }) { sector ->
                val isSelected = selectedSector == sector.sectorName
                val isInflow = sector.netSmartMoneyRial >= 0L
                val accent = if (isInflow) fin.bullish else fin.bearish
                val (tileSurface, tileSurfaceEnd, tileBorder, rankAccent) = when {
                    isInflow && sector.rank <= 3 -> listOf(fin.tealSurface, fin.tealSurfaceEnd, fin.tealBorder, fin.mintAccent)
                    isInflow -> listOf(fin.blueSurface, fin.blueSurfaceEnd, fin.blueBorder, fin.blueAccent)
                    sector.avgChangePct < -1.0 -> listOf(fin.orangeSurface, fin.orangeSurfaceEnd, fin.orangeBorder, fin.orangeAccent)
                    else -> listOf(fin.yellowSurface, fin.yellowSurfaceEnd, fin.yellowBorder, fin.yellowAccent)
                }
                val sTop = tileSurface as Color
                val sEnd = tileSurfaceEnd as Color
                val sBorder = tileBorder as Color
                val sRank = rankAccent as Color
                val netMT = sector.netSmartMoneyRial / 10_000_000.0
                Column(
                    modifier = Modifier
                        .width(150.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(sTop, sEnd)
                            )
                        )
                        .border(
                            width = if (isSelected) 1.8.dp else 1.1.dp,
                            color = if (isSelected) sRank else sBorder,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .pressBounceClickable { onSelectSector(if (isSelected) null else sector.sectorName) }
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "#${sector.rank}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = sRank
                            )
                        }
                        Text(
                            text = TseFormatter.percent(sector.avgChangePct),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (sector.avgChangePct >= 0) fin.bullish else fin.bearish
                        )
                    }
                    Text(
                        text = sector.sectorName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "پول: ${SignalAndRadarEngine.formatTomansShort(netMT)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 11.sp,
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${sector.bullishCount}/${sector.symbolCount} مثبت • قدرت ${TseFormatter.decimal(sector.avgBuyerPower, 1)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun MacroMarketsStrip(tickers: List<MacroTicker>) {
    val fin = LocalFinancialColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "نوار رصد بازارهای موازی و کامودیتی‌ها",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tickers, key = { it.id }) { ticker ->
                val isUp = ticker.changePct >= 0
                val changeAccent = if (isUp) fin.bullish else fin.bearish
                val (catAccent, cardSurface, cardSurfaceEnd, cardBorder) = when {
                    ticker.id.contains("geram", ignoreCase = true) ||
                        ticker.id.contains("ons", ignoreCase = true) ||
                        ticker.id.contains("gold", ignoreCase = true) ||
                        ticker.id.contains("sekke", ignoreCase = true) ->
                        listOf(fin.yellowAccent, fin.yellowSurface, fin.yellowSurfaceEnd, fin.yellowBorder)
                    ticker.id.contains("dollar", ignoreCase = true) ||
                        ticker.id.contains("usdt", ignoreCase = true) ->
                        listOf(fin.blueAccent, fin.blueSurface, fin.blueSurfaceEnd, fin.blueBorder)
                    ticker.id.contains("oil", ignoreCase = true) ||
                        ticker.id.contains("brent", ignoreCase = true) ->
                        listOf(fin.orangeAccent, fin.orangeSurface, fin.orangeSurfaceEnd, fin.orangeBorder)
                    else -> listOf(fin.mintAccent, fin.tealSurface, fin.tealSurfaceEnd, fin.tealBorder)
                }
                val mAccent = catAccent as Color
                val mStart = cardSurface as Color
                val mEnd = cardSurfaceEnd as Color
                val mBorder = cardBorder as Color
                Column(
                    modifier = Modifier
                        .width(142.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(mStart, mEnd)
                            )
                        )
                        .border(1.1.dp, mBorder, RoundedCornerShape(13.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = ticker.titleFa,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = TseFormatter.percent(ticker.changePct),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = changeAccent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Text(
                        text = "${ticker.priceFormatted} ${ticker.unitFa}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = mAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = ticker.sourceLabel,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

