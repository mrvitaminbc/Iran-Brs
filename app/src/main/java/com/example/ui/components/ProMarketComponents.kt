package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingFlat
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.SignalAndRadarEngine
import com.example.model.MarketRegimeAssessment
import com.example.model.MarketRegimeKind
import com.example.model.SectorRotationStat
import com.example.model.StockSnapshot
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinancialColors
import kotlin.math.abs

enum class MarketSortColumn(val titleFa: String) {
    SYMBOL("نماد"),
    PRICE_CHANGE("قیمت/٪"),
    BUYER_POWER("قدرت"),
    VOLUME_RATIO("حجم"),
    PE_RATIO("P/E"),
    SIGNAL_SCORE("امتیاز")
}

fun sortStocksForGrid(
    stocks: List<StockSnapshot>,
    column: MarketSortColumn,
    ascending: Boolean
): List<StockSnapshot> {
    val comparator = when (column) {
        MarketSortColumn.SYMBOL -> compareBy<StockSnapshot> { it.symbol }
        MarketSortColumn.PRICE_CHANGE -> compareBy<StockSnapshot> { it.lastChangePct }
        MarketSortColumn.BUYER_POWER -> compareBy<StockSnapshot> { it.clientFlow.buyerPowerRatio }
        MarketSortColumn.VOLUME_RATIO -> compareBy<StockSnapshot> {
            if (it.avgVolume30 > 0L) it.volumeToAvg30Ratio else it.volumeToBaseRatio
        }
        MarketSortColumn.PE_RATIO -> compareBy<StockSnapshot> { it.computedPe ?: Double.MAX_VALUE }
        MarketSortColumn.SIGNAL_SCORE -> compareBy<StockSnapshot> { it.signal.score }
    }
    val sorted = stocks.sortedWith(comparator)
    return if (ascending) sorted else sorted.reversed()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarketRegimeBannerCard(
    regime: MarketRegimeAssessment,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val (accent, cardBg, cardBgEnd, cardBorder) = when (regime.kind) {
        MarketRegimeKind.STRONG_BULLISH -> listOf(fin.bullish, fin.tealSurface, fin.tealSurfaceEnd, fin.tealBorder)
        MarketRegimeKind.MODERATE_BULLISH -> listOf(fin.blueAccent, fin.blueSurface, fin.blueSurfaceEnd, fin.blueBorder)
        MarketRegimeKind.RANGE_CHOPPY -> listOf(fin.yellowAccent, fin.yellowSurface, fin.yellowSurfaceEnd, fin.yellowBorder)
        MarketRegimeKind.BEARISH_PRESSURE -> listOf(fin.orangeAccent, fin.orangeSurface, fin.orangeSurfaceEnd, fin.orangeBorder)
    }
    val regimeIcon = when (regime.kind) {
        MarketRegimeKind.STRONG_BULLISH, MarketRegimeKind.MODERATE_BULLISH -> Icons.AutoMirrored.Outlined.TrendingUp
        MarketRegimeKind.RANGE_CHOPPY -> Icons.AutoMirrored.Outlined.TrendingFlat
        MarketRegimeKind.BEARISH_PRESSURE -> Icons.AutoMirrored.Outlined.TrendingDown
    }
    val regimeAccent = accent
    val regimeSurface = cardBg
    val regimeSurfaceEnd = cardBgEnd
    val regimeBorder = cardBorder

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = regimeSurface,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        regimeSurface,
                        regimeSurfaceEnd
                    )
                )
            )
            .border(1.dp, regimeBorder, RoundedCornerShape(16.dp))
            .testTag("market_regime_banner")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(regimeIcon, contentDescription = null, tint = regimeAccent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "رژیم بازار: ${regime.kind.titleFa}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = regimeAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(regimeAccent.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "عرضه/تقاضا: ${TseFormatter.decimal(regime.breadthRatioPct, 0)}٪ مثبت",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = regimeAccent,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "پول حقیقی: ${SignalAndRadarEngine.formatTomansShort(regime.netMarketFlowMT)}",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = if (regime.netMarketFlowMT >= 0.0) fin.bullish else fin.bearish,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "صف خرید ${regime.buyQueueCount} | صف فروش ${regime.sellQueueCount}",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Text(
                text = regime.signalGateNoteFa,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun PinnedQuickWatchlistBar(
    pinnedStocks: List<StockSnapshot>,
    onUnpin: (String) -> Unit,
    onOpenSymbol: (StockSnapshot) -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pinned_quick_watch_bar"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.PushPin, contentDescription = null, tint = fin.yellowAccent, modifier = Modifier.size(16.dp))
                Text(
                    text = "دسترسی سریع نمادهای پین‌شده (${pinnedStocks.size}/۵)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        if (pinnedStocks.isEmpty()) {
            Text(
                text = "برای دسترسی ۱-لمسی، حداکثر ۵ نماد مهم را با آیکون سنجاق پین کنید.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(pinnedStocks, key = { it.insCode }) { stock ->
                    val isUp = stock.lastChangePct >= 0.0
                    val accent = if (isUp) fin.bullish else fin.bearish
                    val cardSurface = if (isUp) fin.yellowSurface else fin.orangeSurface
                    val cardSurfaceEnd = if (isUp) fin.yellowSurfaceEnd else fin.orangeSurfaceEnd
                    val cardBorder = if (isUp) fin.yellowBorder else fin.orangeBorder
                    Surface(
                        shape = RoundedCornerShape(13.dp),
                        color = cardSurface,
                        modifier = Modifier
                            .width(154.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .border(
                                width = 1.dp,
                                color = cardBorder,
                                shape = RoundedCornerShape(13.dp)
                            )
                            .clickable { onOpenSymbol(stock) }
                            .testTag("pinned_card_${stock.symbol}")
                    ) {
                        Column(
                            modifier = Modifier
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            cardSurface,
                                            cardSurfaceEnd
                                        )
                                    )
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                                IconButton(
                                    onClick = { onUnpin(stock.insCode) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(28.dp)
                                        .testTag("unpin_button_${stock.symbol}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PushPin,
                                        contentDescription = "برداشتن پین ${stock.symbol}",
                                        tint = fin.yellowAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = TseFormatter.price(stock.lastPrice),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = TseFormatter.percent(stock.lastChangePct),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accent,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            SignalBadge(signalType = stock.signal.signalType, score = stock.signal.score)
                        }
                    }
                }
            }
        }
    }
}

private data class TreemapTile(
    val id: String,
    val title: String,
    val subtitle: String,
    val changePct: Double,
    val valueRial: Long,
    val isSelected: Boolean,
    val onClick: () -> Unit
)

@Composable
fun MarketTreemapHeatmapCard(
    sectors: List<SectorRotationStat>,
    stocks: List<StockSnapshot>,
    selectedSector: String?,
    onSelectSector: (String?) -> Unit,
    onOpenSymbol: (StockSnapshot) -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    var showSectors by remember { mutableStateOf(true) }

    val tiles: List<TreemapTile> = remember(sectors, stocks, selectedSector, showSectors) {
        if (showSectors && sectors.isNotEmpty()) {
            sectors.sortedByDescending { it.totalValueRial }.take(12).map { sec ->
                TreemapTile(
                    id = sec.sectorName,
                    title = sec.sectorName,
                    subtitle = "${sec.bullishCount}/${sec.symbolCount} مثبت",
                    changePct = sec.avgChangePct,
                    valueRial = sec.totalValueRial.coerceAtLeast(1L),
                    isSelected = selectedSector == sec.sectorName,
                    onClick = { onSelectSector(sec.sectorName) }
                )
            }
        } else {
            val pool = if (selectedSector != null) stocks.filter { it.sectorName == selectedSector } else stocks
            pool.sortedByDescending { it.valueRial }.take(14).map { st ->
                TreemapTile(
                    id = st.insCode,
                    title = st.symbol,
                    subtitle = TseFormatter.marketValueCompact(st.valueRial),
                    changePct = st.lastChangePct,
                    valueRial = st.valueRial.coerceAtLeast(1L),
                    isSelected = false,
                    onClick = { onOpenSymbol(st) }
                )
            }
        }
    }

    val rows = remember(tiles) {
        if (tiles.isEmpty()) emptyList()
        else {
            val chunkSize = if (tiles.size <= 6) 2 else if (tiles.size <= 10) 3 else 4
            tiles.chunked(chunkSize)
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = fin.blueSurface,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, fin.blueBorder, RoundedCornerShape(16.dp))
            .testTag("market_treemap_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "نقشه حرارتی تناسبی بازار (Treemap)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "مساحت بر اساس ارزش معاملات و رنگ بر اساس بازدهی",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = showSectors,
                        onClick = { showSectors = true },
                        label = { Text("صنایع", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = fin.tealSurface,
                            selectedLabelColor = fin.bullish
                        )
                    )
                    FilterChip(
                        selected = !showSectors,
                        onClick = { showSectors = false },
                        label = { Text("نمادها", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = fin.orangeSurface,
                            selectedLabelColor = fin.orangeAccent
                        )
                    )
                }
            }

            if (rows.isEmpty()) {
                Text(
                    text = "داده‌ای برای رسم نقشه حرارتی یافت نشد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(276.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val rowTotals = rows.map { r -> r.sumOf { it.valueRial }.coerceAtLeast(1L).toFloat() }
                    val grandTotal = rowTotals.sum().coerceAtLeast(1f)

                    rows.forEachIndexed { rIdx, rowTiles ->
                        val rowWeight = (rowTotals[rIdx] / grandTotal).coerceIn(0.18f, 0.55f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(rowWeight),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val rowSum = rowTotals[rIdx]
                            rowTiles.forEach { tile ->
                                val itemWeight = (tile.valueRial.toFloat() / rowSum).coerceIn(0.14f, 0.72f)
                                val intensity = (abs(tile.changePct) / 4.0).toFloat().coerceIn(0.28f, 0.90f)
                                val (tileBg, tileAccent) = when {
                                    tile.changePct > 0.25 -> fin.bullish.copy(alpha = intensity * 0.26f + 0.14f) to fin.bullish
                                    tile.changePct < -0.25 -> fin.bearish.copy(alpha = intensity * 0.26f + 0.14f) to fin.bearish
                                    else -> fin.yellowSurface to fin.yellowAccent
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(itemWeight)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(tileBg)
                                        .border(
                                            width = if (tile.isSelected) 2.dp else 1.dp,
                                            color = if (tile.isSelected) fin.blueAccent else tileAccent.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable(onClick = tile.onClick)
                                        .padding(6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = tile.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = TseFormatter.percent(tile.changePct),
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = tileAccent
                                        )
                                        Text(
                                            text = tile.subtitle,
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
                }
            }
        }
    }
}

@Composable
fun MarketDataGridHeader(
    sortColumn: MarketSortColumn,
    sortAscending: Boolean,
    onSelectSort: (MarketSortColumn) -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    Surface(
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        fin.cyanAccent.copy(alpha = 0.18f),
                        fin.indigoAccent.copy(alpha = 0.16f),
                        fin.violetAccent.copy(alpha = 0.14f)
                    )
                )
            )
            .border(1.dp, fin.cyanAccent.copy(alpha = 0.40f), RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
            .testTag("market_data_grid_header")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SortHeaderCell(
                column = MarketSortColumn.SYMBOL,
                activeColumn = sortColumn,
                ascending = sortAscending,
                onClick = onSelectSort,
                modifier = Modifier.weight(1.35f),
                alignStart = true
            )
            SortHeaderCell(
                column = MarketSortColumn.PRICE_CHANGE,
                activeColumn = sortColumn,
                ascending = sortAscending,
                onClick = onSelectSort,
                modifier = Modifier.weight(1.15f)
            )
            SortHeaderCell(
                column = MarketSortColumn.BUYER_POWER,
                activeColumn = sortColumn,
                ascending = sortAscending,
                onClick = onSelectSort,
                modifier = Modifier.weight(0.75f)
            )
            SortHeaderCell(
                column = MarketSortColumn.VOLUME_RATIO,
                activeColumn = sortColumn,
                ascending = sortAscending,
                onClick = onSelectSort,
                modifier = Modifier.weight(0.7f)
            )
            SortHeaderCell(
                column = MarketSortColumn.PE_RATIO,
                activeColumn = sortColumn,
                ascending = sortAscending,
                onClick = onSelectSort,
                modifier = Modifier.weight(0.65f)
            )
            SortHeaderCell(
                column = MarketSortColumn.SIGNAL_SCORE,
                activeColumn = sortColumn,
                ascending = sortAscending,
                onClick = onSelectSort,
                modifier = Modifier.weight(0.8f)
            )
            Spacer(modifier = Modifier.width(36.dp))
        }
    }
}

@Composable
private fun SortHeaderCell(
    column: MarketSortColumn,
    activeColumn: MarketSortColumn,
    ascending: Boolean,
    onClick: (MarketSortColumn) -> Unit,
    modifier: Modifier = Modifier,
    alignStart: Boolean = false
) {
    val fin = LocalFinancialColors.current
    val isActive = column == activeColumn
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable { onClick(column) }
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .testTag("sort_header_${column.name.lowercase()}"),
        horizontalArrangement = if (alignStart) Arrangement.Start else Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = column.titleFa,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
            color = if (isActive) fin.blueAccent else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        if (isActive) {
            Icon(
                imageVector = if (ascending) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward,
                contentDescription = null,
                tint = fin.blueAccent,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

@Composable
fun MarketDataGridRow(
    stock: StockSnapshot,
    isWatchlisted: Boolean,
    isPinned: Boolean,
    onToggleWatchlist: () -> Unit,
    onTogglePin: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val chgColor = if (stock.lastChangePct >= 0.0) fin.bullish else fin.bearish
    val buyerPower = stock.clientFlow.buyerPowerRatio
    val volRatio = if (stock.avgVolume30 > 0L) stock.volumeToAvg30Ratio else stock.volumeToBaseRatio
    val sigColor = when {
        stock.signal.score >= 65 -> fin.bullish
        stock.signal.score <= 38 -> fin.bearish
        else -> fin.warning
    }

    val rowBgTint = when {
        stock.signal.score >= 65 -> fin.tealSurface.copy(alpha = 0.60f)
        stock.signal.score <= 38 -> fin.orangeSurface.copy(alpha = 0.55f)
        else -> fin.blueSurface.copy(alpha = 0.32f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .background(rowBgTint)
            .clickable(onClick = onClick)
            .testTag("grid_row_${stock.symbol}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1.35f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stock.symbol,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (stock.isFakeOrderBookSuspected) {
                        Text(
                            text = "!",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = fin.warning
                        )
                    }
                }
                Text(
                    text = stock.macroBetaKind.shortFa,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            Column(
                modifier = Modifier.weight(1.15f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = TseFormatter.price(stock.lastPrice),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = TseFormatter.percent(stock.lastChangePct),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = chgColor,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Text(
                text = "${TseFormatter.decimal(buyerPower, 1)}x",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (buyerPower >= 1.5) fin.bullish else if (buyerPower <= 0.75) fin.bearish else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(0.75f)
            )

            Text(
                text = "${TseFormatter.decimal(volRatio, 1)}x",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = if (volRatio >= 1.8) fin.blueAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(0.7f)
            )

            Text(
                text = stock.computedPe?.let { TseFormatter.decimal(it, 1) } ?: "--",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(0.65f)
            )

            Box(
                modifier = Modifier
                    .weight(0.8f)
                    .padding(horizontal = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(sigColor.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${stock.signal.score}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = sigColor
                    )
                }
            }

            IconButton(
                onClick = onTogglePin,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(36.dp)
                    .testTag("grid_pin_${stock.symbol}")
            ) {
                Icon(
                    imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = if (isPinned) "حذف پین" else "پین نماد",
                    tint = if (isPinned) fin.yellowAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        HorizontalDivider(color = fin.border.copy(alpha = 0.45f))
    }
}
