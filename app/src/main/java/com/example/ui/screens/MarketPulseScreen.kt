package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.MarketSessionStatus
import com.example.domain.SignalAndRadarEngine
import com.example.model.MacroTicker
import com.example.model.MarketOverview
import com.example.model.SectorRotationStat
import com.example.model.StockSnapshot
import com.example.ui.components.ConnectionErrorCard
import com.example.ui.components.DataSourceStatusBanner
import com.example.ui.components.StockTickerCard
import com.example.ui.components.TseFormatter
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.viewmodel.MarketFilter
import com.example.ui.viewmodel.MarketUiState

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
    modifier: Modifier = Modifier
) {
    when (marketState) {
        is MarketUiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = ElectricCyan)
                    Text("در حال دریافت داده‌های لحظه‌ای بورس تهران...", style = MaterialTheme.typography.bodyMedium)
                }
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
            LazyColumn(
                modifier = modifier.fillMaxSize(),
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
                        onSwitchLive = onRetryLive
                    )
                }

                item(contentType = "session_strip") {
                    MarketSessionStrip(sessionStatus = sessionStatus)
                }

                if (marketState.macroTickers.isNotEmpty()) {
                    item(contentType = "macro_strip") {
                        MacroMarketsStrip(tickers = marketState.macroTickers)
                    }
                }

                item(contentType = "hero_card") {
                    MarketHeroOverviewCard(
                        overview = marketState.overview,
                        isRefreshing = isRefreshing,
                        onRefresh = onRefresh
                    )
                }

                if (marketState.sectors.isNotEmpty()) {
                    item(contentType = "sector_rotation") {
                        SectorRotationSection(
                            sectors = marketState.sectors,
                            selectedSector = selectedSector,
                            onSelectSector = onSectorSelect
                        )
                    }
                }

                item(contentType = "search_bar") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.search_symbol_hint),
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Outlined.Search, contentDescription = "جستجو")
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "پاک کردن")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("market_search_input")
                    )
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(MarketFilter.entries) { filter ->
                                val selected = filter == activeFilter
                                FilterChip(
                                    selected = selected,
                                    onClick = { onFilterSelect(filter) },
                                    label = { Text(filter.titleFa, style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                                )
                            }
                        }
                        Text(
                            text = "نمادهای پایش‌شده: ${filteredStocks.size} نماد",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (filteredStocks.isEmpty()) {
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
                } else {
                    items(
                        items = filteredStocks,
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
        }
    }
}

@Composable
private fun MarketHeroOverviewCard(
    overview: MarketOverview,
    isRefreshing: Boolean,
    onRefresh: () -> Unit
) {
    val fin = LocalFinancialColors.current
    val totalUp = overview.totalIndexChange >= 0
    val eqUp = overview.equalWeightedChange >= 0
    val totalCount = (overview.advancersCount + overview.declinersCount).coerceAtLeast(1)
    val breadthRatio = overview.advancersCount.toFloat() / totalCount.toFloat()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, fin.border, RoundedCornerShape(20.dp))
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
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xD8090D16),
                            Color(0xEC090D16)
                        )
                    )
                )
        )
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "نبض لحظه‌ای بورس ایران",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = overview.marketStateTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = ElectricCyan
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("refresh_market_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ElectricCyan, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.Refresh, contentDescription = "بروزرسانی بازار", tint = ElectricCyan)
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
                    modifier = Modifier.weight(1f)
                )
                IndexTile(
                    title = "شاخص هم‌وزن",
                    value = if (overview.equalWeightedIndex > 0.0) TseFormatter.price(overview.equalWeightedIndex) else "--",
                    changePct = if (overview.equalWeightedIndex > 0.0) TseFormatter.percent(overview.equalWeightedChangePct) else "--",
                    isUp = eqUp,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "مثبت: ${overview.advancersCount} نماد",
                    style = MaterialTheme.typography.bodySmall,
                    color = fin.bullish
                )
                Text(
                    text = "ارزش کل: ${TseFormatter.marketValueCompact(overview.totalValueRial)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1)
                )
                Text(
                    text = "منفی: ${overview.declinersCount} نماد",
                    style = MaterialTheme.typography.bodySmall,
                    color = fin.bearish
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
                text = "برآیند خالص پول حقیقی بازار: ${TseFormatter.rialToTomansCompact(overview.netMarketIndividualFlowRial)}",
                style = MaterialTheme.typography.labelMedium,
                color = if (overview.netMarketIndividualFlowRial >= 0) fin.bullish else fin.bearish
            )
        }
    }
}

@Composable
private fun IndexTile(
    title: String,
    value: String,
    changePct: String,
    isUp: Boolean,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val accent = if (isUp) fin.bullish else fin.bearish
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x55172136))
            .border(1.dp, Color(0x4438BDF8), RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = Color.White
        )
        Text(
            text = changePct,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = accent
        )
    }
}

@Composable
private fun MarketSessionStrip(sessionStatus: MarketSessionStatus) {
    val fin = LocalFinancialColors.current
    val isLiveSession = sessionStatus.phase.shouldAutoPoll
    val tint = if (isLiveSession) fin.bullish else fin.warning
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, fin.border, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Outlined.Schedule, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Text(
            text = sessionStatus.phase.titleFa,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = sessionStatus.tehranTimeLabel,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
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
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "نقشه حرارتی و جریان صنایع",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (selectedSector != null) {
                Text(
                    text = "حذف فیلتر صنعت",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectSector(null) }
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(sectors.take(10), key = { it.sectorName }) { sector ->
                val isSelected = selectedSector == sector.sectorName
                val isInflow = sector.netSmartMoneyRial >= 0L
                val accent = if (isInflow) fin.bullish else fin.bearish
                val netMT = sector.netSmartMoneyRial / 10_000_000.0
                Column(
                    modifier = Modifier
                        .width(148.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isSelected) accent.copy(alpha = 0.2f) else accent.copy(alpha = 0.08f))
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) ElectricCyan else accent.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelectSector(sector.sectorName) }
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "#${sector.rank}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = ElectricCyan
                        )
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
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = "پول: ${SignalAndRadarEngine.formatTomansShort(netMT)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 11.sp,
                        color = accent
                    )
                    Text(
                        text = "${sector.bullishCount}/${sector.symbolCount} مثبت • قدرت ${TseFormatter.decimal(sector.avgBuyerPower, 1)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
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
                val accent = if (isUp) fin.bullish else fin.bearish
                Column(
                    modifier = Modifier
                        .width(136.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, fin.border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = ticker.titleFa,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = TseFormatter.percent(ticker.changePct),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                    Text(
                        text = "${ticker.priceFormatted} ${ticker.unitFa}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ElectricCyan,
                        maxLines = 1
                    )
                    Text(
                        text = ticker.sourceLabel,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

