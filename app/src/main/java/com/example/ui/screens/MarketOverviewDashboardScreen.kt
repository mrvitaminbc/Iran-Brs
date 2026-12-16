package com.example.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.DataSourceMode
import com.example.domain.BoardVolumeStat
import com.example.domain.DashboardBoardScope
import com.example.domain.MarketOverviewDashboardEngine
import com.example.domain.MarketOverviewDashboardSummary
import com.example.domain.MarketSessionStatus
import com.example.model.StockSnapshot
import com.example.ui.components.ConnectionErrorCard
import com.example.ui.components.DashboardIndexHeroCard
import com.example.ui.components.DashboardKpiCard
import com.example.ui.components.DashboardMarketBreadthCard
import com.example.ui.components.DataSourceStatusBanner
import com.example.ui.components.LeaderboardPanelCard
import com.example.ui.components.ShimmerMarketLoadingView
import com.example.ui.components.TseFormatter
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.VazirmatnFamily
import com.example.ui.viewmodel.MarketFilter
import com.example.ui.viewmodel.MarketSortOption
import com.example.ui.viewmodel.MarketUiState

private enum class LeaderboardDisplayMode(val titleFa: String) {
    BOTH("هر دو"),
    GAINERS("بیشترین رشد"),
    LOSERS("بیشترین افت")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketOverviewDashboardScreen(
    marketState: MarketUiState,
    dashboardSummary: MarketOverviewDashboardSummary?,
    indexSeries: List<Double>,
    selectedScope: DashboardBoardScope,
    sessionStatus: MarketSessionStatus,
    refreshIntervalSeconds: Int,
    isRefreshing: Boolean,
    onSelectScope: (DashboardBoardScope) -> Unit,
    onRefresh: () -> Unit,
    onRetryLive: () -> Unit,
    onEnterSandbox: () -> Unit,
    onOpenSymbol: (StockSnapshot) -> Unit,
    onNavigateToMarketList: (MarketFilter, MarketSortOption) -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    when (marketState) {
        is MarketUiState.Loading -> {
            ShimmerMarketLoadingView(
                statusLabel = "در حال دریافت داده‌های لحظه‌ای شاخص و معاملات بورس تهران...",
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
            val summary = dashboardSummary ?: remember(marketState, selectedScope) {
                MarketOverviewDashboardEngine.buildDashboardSummary(
                    overview = marketState.overview,
                    stocks = marketState.stocks,
                    boardScope = selectedScope,
                    leaderboardLimit = 8
                )
            }
            var leaderMode by remember { mutableStateOf(LeaderboardDisplayMode.BOTH) }
            val isLiveAutoPoll = marketState.sourceMode != DataSourceMode.OFFLINE_SANDBOX &&
                sessionStatus.phase.shouldAutoPoll

            val correspondingMarketFilter = when (selectedScope) {
                DashboardBoardScope.ALL -> MarketFilter.ALL
                DashboardBoardScope.BOURSE -> MarketFilter.BOURSE
                DashboardBoardScope.FARABOURSE -> MarketFilter.FARABOURSE
                DashboardBoardScope.PAYEH -> MarketFilter.PAYEH
                DashboardBoardScope.ETF -> MarketFilter.ETF
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = modifier.fillMaxSize()
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isTabletWide = maxWidth >= 600.dp
                    val isDualLeaderColumns = maxWidth >= 680.dp

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("market_overview_dashboard_list"),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item(key = "dash_status_banner") {
                            val dateTimeStamp = listOf(
                                marketState.overview.lastDateLabel,
                                marketState.overview.lastUpdateTime
                            ).filter { it.isNotBlank() }.joinToString(" • ")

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

                        item(key = "dash_hero_index") {
                            DashboardIndexHeroCard(
                                overview = marketState.overview,
                                indexSeries = indexSeries,
                                sessionStatus = sessionStatus,
                                refreshIntervalSeconds = refreshIntervalSeconds,
                                isLiveAutoPoll = isLiveAutoPoll,
                                isRefreshing = isRefreshing,
                                onRefresh = onRefresh
                            )
                        }

                        item(key = "dash_scope_chips") {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.testTag("dashboard_scope_chips")
                            ) {
                                items(DashboardBoardScope.entries, key = { it.name }) { scope ->
                                    val selected = scope == selectedScope
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSelectScope(scope) },
                                        shape = RoundedCornerShape(50),
                                        label = {
                                            Text(
                                                text = scope.titleFa,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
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
                                            selected = selected,
                                            borderColor = fin.border
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("dashboard_scope_${scope.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        item(key = "dash_volume_kpis") {
                            DashboardVolumeKpiSection(
                                summary = summary,
                                isWide = isTabletWide
                            )
                        }

                        item(key = "dash_breadth") {
                            DashboardMarketBreadthCard(summary = summary)
                        }

                        if (summary.boardStats.isNotEmpty() && selectedScope == DashboardBoardScope.ALL) {
                            item(key = "dash_board_breakdown") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "تفکیک حجم و ارزش تالارها",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(summary.boardStats, key = { it.scope.name }) { stat ->
                                            BoardBreakdownTile(
                                                stat = stat,
                                                onClick = { onSelectScope(stat.scope) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "dash_leaders_header") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "برترین‌های مثبت و منفی (${selectedScope.titleFa})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                if (!isDualLeaderColumns) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(50))
                                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                            .border(1.dp, fin.border, RoundedCornerShape(50))
                                            .padding(4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        LeaderboardDisplayMode.entries.forEach { mode ->
                                            val selected = mode == leaderMode
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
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
                                                    .clickable { leaderMode = mode }
                                                    .padding(horizontal = 8.dp, vertical = 8.dp)
                                                    .testTag("dashboard_leader_mode_${mode.name.lowercase()}"),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = mode.titleFa,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (isDualLeaderColumns) {
                            item(key = "dash_leaders_dual") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    LeaderboardPanelCard(
                                        title = "بیشترین رشد روزانه",
                                        isGainers = true,
                                        stocks = summary.topGainers.take(6),
                                        onOpenSymbol = onOpenSymbol,
                                        onViewAll = {
                                            onNavigateToMarketList(
                                                correspondingMarketFilter,
                                                MarketSortOption.GAINERS_DESC
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    LeaderboardPanelCard(
                                        title = "بیشترین افت روزانه",
                                        isGainers = false,
                                        stocks = summary.topLosers.take(6),
                                        onOpenSymbol = onOpenSymbol,
                                        onViewAll = {
                                            onNavigateToMarketList(
                                                correspondingMarketFilter,
                                                MarketSortOption.LOSERS_ASC
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        } else {
                            val itemLimit = if (leaderMode == LeaderboardDisplayMode.BOTH) 5 else 8
                            if (leaderMode == LeaderboardDisplayMode.BOTH || leaderMode == LeaderboardDisplayMode.GAINERS) {
                                item(key = "dash_top_gainers") {
                                    LeaderboardPanelCard(
                                        title = "بیشترین رشد روزانه",
                                        isGainers = true,
                                        stocks = summary.topGainers.take(itemLimit),
                                        onOpenSymbol = onOpenSymbol,
                                        onViewAll = {
                                            onNavigateToMarketList(
                                                correspondingMarketFilter,
                                                MarketSortOption.GAINERS_DESC
                                            )
                                        }
                                    )
                                }
                            }
                            if (leaderMode == LeaderboardDisplayMode.BOTH || leaderMode == LeaderboardDisplayMode.LOSERS) {
                                item(key = "dash_top_losers") {
                                    LeaderboardPanelCard(
                                        title = "بیشترین افت روزانه",
                                        isGainers = false,
                                        stocks = summary.topLosers.take(itemLimit),
                                        onOpenSymbol = onOpenSymbol,
                                        onViewAll = {
                                            onNavigateToMarketList(
                                                correspondingMarketFilter,
                                                MarketSortOption.LOSERS_ASC
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        if (summary.topValueLeaders.isNotEmpty()) {
                            item(key = "dash_top_value_strip") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "پرارزش‌ترین نمادهای امروز",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "بیشترین ارزش معاملات",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = fin.blueAccent
                                        )
                                    }
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(summary.topValueLeaders.take(6), key = { "val_${it.insCode}" }) { stock ->
                                            TopValueLeaderChipCard(
                                                stock = stock,
                                                onClick = { onOpenSymbol(stock) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "dash_open_market_cta") {
                            FilledTonalButton(
                                onClick = {
                                    onNavigateToMarketList(
                                        correspondingMarketFilter,
                                        MarketSortOption.GAINERS_DESC
                                    )
                                },
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("dashboard_open_full_market_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "مشاهده کامل تابلو و فیلتر نمادها در نمای بازار",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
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
private fun DashboardVolumeKpiSection(
    summary: MarketOverviewDashboardSummary,
    isWide: Boolean
) {
    val fin = LocalFinancialColors.current
    val netFlowPositive = summary.scopedNetFlowRial >= 0L
    val flowAccent = if (netFlowPositive) fin.bullish else fin.bearish

    val volumeValue = "${TseFormatter.volumeShort(summary.scopedVolume)} سهم"
    val volumeSub = TseFormatter.toPersianDigits(
        "${TseFormatter.decimal(summary.scopedVolume / 1_000_000_000.0, 2)} میلیارد برگه"
    )
    val valueValue = TseFormatter.marketValueCompact(summary.scopedValueRial)
    val valueSub = if (summary.avgTradeValueRial > 0L) {
        "میانگین معامله: ${TseFormatter.rialToTomansCompact(summary.avgTradeValueRial)}"
    } else {
        "ارزش کل دادوستد"
    }
    val tradesValue = TseFormatter.price(summary.scopedTrades)
    val tradesSub = "${summary.boardScope.titleFa} • فعال"
    val flowValue = TseFormatter.rialToTomansCompact(summary.scopedNetFlowRial)
    val flowSub = if (netFlowPositive) "ورود نقدینگی حقیقی" else "خروج نقدینگی حقیقی"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_volume_kpis"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isWide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DashboardKpiCard(
                    title = "حجم معاملات",
                    value = volumeValue,
                    subtitle = volumeSub,
                    icon = Icons.Outlined.BarChart,
                    accentColor = fin.blueAccent,
                    modifier = Modifier.weight(1f)
                )
                DashboardKpiCard(
                    title = "ارزش معاملات",
                    value = valueValue,
                    subtitle = valueSub,
                    icon = Icons.Outlined.Payments,
                    accentColor = fin.indigoAccent,
                    modifier = Modifier.weight(1f)
                )
                DashboardKpiCard(
                    title = "تعداد معاملات",
                    value = tradesValue,
                    subtitle = tradesSub,
                    icon = Icons.Outlined.SwapVert,
                    accentColor = fin.cyanAccent,
                    modifier = Modifier.weight(1f)
                )
                DashboardKpiCard(
                    title = "برآیند پول حقیقی",
                    value = flowValue,
                    subtitle = flowSub,
                    icon = Icons.Outlined.AccountBalance,
                    accentColor = flowAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DashboardKpiCard(
                    title = "حجم معاملات",
                    value = volumeValue,
                    subtitle = volumeSub,
                    icon = Icons.Outlined.BarChart,
                    accentColor = fin.blueAccent,
                    modifier = Modifier.weight(1f)
                )
                DashboardKpiCard(
                    title = "ارزش معاملات",
                    value = valueValue,
                    subtitle = valueSub,
                    icon = Icons.Outlined.Payments,
                    accentColor = fin.indigoAccent,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DashboardKpiCard(
                    title = "تعداد معاملات",
                    value = tradesValue,
                    subtitle = tradesSub,
                    icon = Icons.Outlined.SwapVert,
                    accentColor = fin.cyanAccent,
                    modifier = Modifier.weight(1f)
                )
                DashboardKpiCard(
                    title = "برآیند پول حقیقی",
                    value = flowValue,
                    subtitle = flowSub,
                    icon = Icons.Outlined.AccountBalance,
                    accentColor = flowAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BoardBreakdownTile(
    stat: BoardVolumeStat,
    onClick: () -> Unit
) {
    val fin = LocalFinancialColors.current
    val flowUp = stat.netIndividualFlowRial >= 0L
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .width(164.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, fin.border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stat.scope.titleFa,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = TseFormatter.toPersianDigits("${stat.advancersCount}+ / ${stat.declinersCount}-"),
                    fontFamily = VazirmatnFamily,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = TseFormatter.marketValueCompact(stat.totalValueRial),
                fontFamily = VazirmatnFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = fin.blueAccent,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = "حجم: ${TseFormatter.volumeShort(stat.totalVolume)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = "پول: ${TseFormatter.rialToTomansCompact(stat.netIndividualFlowRial)}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (flowUp) fin.bullish else fin.bearish,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TopValueLeaderChipCard(
    stock: StockSnapshot,
    onClick: () -> Unit
) {
    val fin = LocalFinancialColors.current
    val isUp = stock.lastChangePct >= 0.0
    val accent = if (isUp) fin.bullish else fin.bearish
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .width(152.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, fin.border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("dashboard_value_leader_${stock.symbol}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stock.symbol,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = TseFormatter.percent(stock.lastChangePct),
                    fontFamily = VazirmatnFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Text(
                text = TseFormatter.marketValueCompact(stock.valueRial),
                fontFamily = VazirmatnFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = fin.indigoAccent,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = "قیمت: ${TseFormatter.price(stock.lastPrice)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
