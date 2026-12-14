package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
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
import com.example.model.BuyQueueAnalysisItem
import com.example.model.BuyQueueFilter
import com.example.model.BuyQueueMarketSummary
import com.example.model.BuyQueueStreakStatus
import com.example.model.BuyQueueVerdict
import com.example.model.MarketBoard
import com.example.model.StockSnapshot
import com.example.model.TapeReadingAssessment
import com.example.model.TapeReadingMarketOverview
import com.example.model.TapeReadingPattern
import com.example.model.TapeReadingStockReport
import com.example.ui.components.ActiveFilterResetBanner
import com.example.ui.components.AnimatedPercentText
import com.example.ui.components.AnimatedPriceText
import com.example.ui.components.ConfluenceGauge
import com.example.ui.components.TseFormatter
import com.example.ui.components.pressBounceClickable
import com.example.ui.components.responsiveCardGrid
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.VazirmatnFamily

enum class TapeReadingFilterOption(val titleFa: String) {
    ALL("همه الگوهای تابلو"),
    CODE_TO_CODE("کدبه‌کد صعودی"),
    QUEUE_BREAK("صف‌شکنی و بلع عرضه"),
    SUSPICIOUS_VOLUME("حجم مشکوک و سرانه"),
    TRAPS("هشدار تله تابلو")
}

fun LazyListScope.buyQueueAnalyzerItems(
    summary: BuyQueueMarketSummary,
    activeFilter: BuyQueueFilter,
    selectedBoard: MarketBoard? = null,
    isScanning: Boolean,
    gridColumns: Int,
    watchlistCodes: Set<String>,
    onSelectFilter: (BuyQueueFilter) -> Unit,
    onSelectBoard: (MarketBoard?) -> Unit = {},
    onRunDeepScan: () -> Unit,
    onToggleWatchlist: (String) -> Unit,
    onOpenSymbol: (StockSnapshot) -> Unit,
    subMode: Int = 0,
    onSelectSubMode: (Int) -> Unit = {},
    tapeFilter: TapeReadingFilterOption = TapeReadingFilterOption.ALL,
    onSelectTapeFilter: (TapeReadingFilterOption) -> Unit = {}
) {
    item(contentType = "buy_queue_tape_mode_switcher") {
        BuyQueueAndTapeModeSwitcher(
            subMode = subMode,
            buyQueueCount = summary.items.size,
            tapeCount = summary.tapeReadingSummary.topReports.size,
            onSelectSubMode = onSelectSubMode
        )
    }

    if (subMode == 1) {
        val filteredTapeReports = summary.tapeReadingSummary.topReports.filter { report ->
            when (tapeFilter) {
                TapeReadingFilterOption.ALL -> true
                TapeReadingFilterOption.CODE_TO_CODE ->
                    report.assessment.pattern == TapeReadingPattern.CODE_TO_CODE_ACCUMULATION
                TapeReadingFilterOption.QUEUE_BREAK ->
                    report.assessment.pattern == TapeReadingPattern.QUEUE_BREAK_SWEEP
                TapeReadingFilterOption.SUSPICIOUS_VOLUME ->
                    report.assessment.pattern == TapeReadingPattern.SUSPICIOUS_BUY_VOLUME ||
                        report.assessment.pattern == TapeReadingPattern.WHALE_DEMAND_BACKING ||
                        report.assessment.pattern == TapeReadingPattern.INSTITUTIONAL_SUPPORT
                TapeReadingFilterOption.TRAPS -> report.assessment.isTrapWarning
            }
        }

        item(contentType = "tape_reading_market_header") {
            MarketTapeReadingHeaderCard(
                overview = summary.tapeReadingSummary,
                activeFilter = tapeFilter,
                filteredCount = filteredTapeReports.size,
                isScanning = isScanning,
                onSelectFilter = onSelectTapeFilter,
                onRunDeepScan = onRunDeepScan
            )
        }

        if (filteredTapeReports.isEmpty()) {
            item(contentType = "tape_reading_empty") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, LocalFinancialColors.current.border, RoundedCornerShape(18.dp))
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text = "در فیلتر «${tapeFilter.titleFa}» گزارشی در رصد لحظه‌ای تابلو ثبت نشده است. فیلتر را روی «همه الگوهای تابلو» قرار دهید یا اسکن عمیق را اجرا کنید.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            responsiveCardGrid(
                itemsList = filteredTapeReports,
                columns = gridColumns,
                keySelector = { "tape_${it.stock.insCode}" },
                contentTypeTag = "tape_reading_card"
            ) { report, cardMod ->
                TapeReadingReportCard(
                    report = report,
                    isWatchlisted = report.stock.insCode in watchlistCodes,
                    onToggleWatchlist = { onToggleWatchlist(report.stock.insCode) },
                    onClick = { onOpenSymbol(report.stock) },
                    modifier = cardMod
                )
            }
        }
    } else {
        val displayedItems = if (selectedBoard == null) {
            summary.items
        } else {
            summary.items.filter { it.stock.board == selectedBoard }
        }

        item(contentType = "buy_queue_header_and_conclusion") {
            BuyQueueMarketHeaderCard(
                summary = summary,
                activeFilter = activeFilter,
                selectedBoard = selectedBoard,
                displayedCount = displayedItems.size,
                isScanning = isScanning,
                onSelectFilter = onSelectFilter,
                onSelectBoard = onSelectBoard,
                onRunDeepScan = onRunDeepScan
            )
        }

        if (displayedItems.isEmpty()) {
            item(contentType = "buy_queue_empty") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, LocalFinancialColors.current.border, RoundedCornerShape(18.dp))
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text = when {
                            selectedBoard != null && activeFilter != BuyQueueFilter.ALL ->
                                "در تالار «${selectedBoard.titleFa}» و فیلتر «${activeFilter.titleFa}» نمادی یافت نشد. فیلتر بازار یا وضعیت صف را تغییر دهید."
                            selectedBoard != null ->
                                "در حال حاضر نمادی با صف خرید فعال یا سابقه صف اخیر در «${selectedBoard.titleFa}» یافت نشد. روی «همه بازارها» بزنید یا اسکن عمیق را اجرا کنید."
                            activeFilter == BuyQueueFilter.ALL ->
                                "در حال حاضر نمادی با صف خرید فعال یا سابقه صف خرید چندروزه یافت نشد. دکمه اسکن عمیق را لمس کنید تا تمام بازارهای بورس و تاریخچه کندلی بررسی شوند."
                            else ->
                                "در فیلتر «${activeFilter.titleFa}» نمادی وجود ندارد. فیلتر را روی «همه صف‌ها» قرار دهید یا اسکن عمیق را اجرا کنید."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            responsiveCardGrid(
                itemsList = displayedItems,
                columns = gridColumns,
                keySelector = { it.stock.insCode },
                contentTypeTag = "buy_queue_analysis_card"
            ) { item, cardMod ->
                BuyQueueAnalysisCard(
                    item = item,
                    isWatchlisted = item.stock.insCode in watchlistCodes,
                    onToggleWatchlist = { onToggleWatchlist(item.stock.insCode) },
                    onClick = { onOpenSymbol(item.stock) },
                    modifier = cardMod
                )
            }
        }
    }
}

@Composable
private fun BuyQueueAndTapeModeSwitcher(
    subMode: Int,
    buyQueueCount: Int,
    tapeCount: Int,
    onSelectSubMode: (Int) -> Unit
) {
    val fin = LocalFinancialColors.current
    val items = listOf(
        Triple(0, "صف خرید و استریک", buyQueueCount),
        Triple(1, "تابلوخوانی کل بازار", tapeCount)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, fin.border, RoundedCornerShape(50))
            .padding(4.dp)
            .testTag("buy_queue_tape_mode_switcher"),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEach { (idx, title, count) ->
            val selected = subMode == idx
            Row(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (selected) {
                            Brush.horizontalGradient(listOf(fin.brandHeader, fin.brandHeaderEnd))
                        } else {
                            Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                        }
                    )
                    .clickable { onSelectSubMode(idx) }
                    .padding(horizontal = 8.dp, vertical = 9.dp)
                    .testTag("buy_queue_submode_$idx"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (idx == 0) Icons.Outlined.AutoGraph else Icons.Outlined.CandlestickChart,
                    contentDescription = null,
                    tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = TseFormatter.toPersianDigits("$title ($count)"),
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuyQueueMarketHeaderCard(
    summary: BuyQueueMarketSummary,
    activeFilter: BuyQueueFilter,
    selectedBoard: MarketBoard? = null,
    displayedCount: Int = summary.items.size,
    isScanning: Boolean,
    onSelectFilter: (BuyQueueFilter) -> Unit,
    onSelectBoard: (MarketBoard?) -> Unit = {},
    onRunDeepScan: () -> Unit
) {
    val fin = LocalFinancialColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, fin.border, RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Fintech Navy Gradient Hero Section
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
                                imageVector = Icons.Outlined.AutoGraph,
                                contentDescription = null,
                                tint = Color(0xFF4ADE80),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Text(
                            text = "تحلیلگر هوشمند صف خرید و تابلوخوانی",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.weight(1f),
                            lineHeight = 20.sp
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x3310B981))
                                .border(0.7.dp, Color(0xFF4ADE80).copy(alpha = 0.55f), RoundedCornerShape(50))
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = TseFormatter.toPersianDigits("${summary.buyableCount} مناسب خرید"),
                                fontFamily = VazirmatnFamily,
                                fontSize = 10.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF4ADE80),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    // 4 Glassmorphic Hero KPI Tiles
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HeroGlassKpiBox(
                            label = "صف فعال امروز",
                            value = TseFormatter.toPersianDigits(summary.liveBuyQueueCount.toString()),
                            valueColor = Color(0xFF4ADE80),
                            modifier = Modifier.weight(1f)
                        )
                        HeroGlassKpiBox(
                            label = "صف چندروزه",
                            value = TseFormatter.toPersianDigits(summary.multiDayStreakCount.toString()),
                            valueColor = Color(0xFF93C5FD),
                            modifier = Modifier.weight(1f)
                        )
                        HeroGlassKpiBox(
                            label = "مناسب / رصد",
                            value = TseFormatter.toPersianDigits("${summary.buyableCount} / ${summary.watchPullbackCount}"),
                            valueColor = Color(0xFF5EEAD4),
                            modifier = Modifier.weight(1f)
                        )
                        HeroGlassKpiBox(
                            label = "ارزش کل صف‌ها",
                            value = TseFormatter.marketValueCompact(summary.totalQueueValueRial),
                            valueColor = Color.White,
                            modifier = Modifier.weight(1.15f)
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Overall Market Conclusion Banner
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(fin.tealSurface)
                            .border(1.dp, fin.bullish.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                            .padding(11.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "نتیجه‌گیری کلی موج صف‌های خرید و تابلوخوانی:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = fin.bullish,
                                lineHeight = 18.sp
                            )
                            Text(
                                text = TseFormatter.toPersianDigits(summary.overallConclusionFa),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 20.sp
                            )
                        }
                    }

                    if (summary.boardCounts.isNotEmpty()) {
                        val orderedBoards = listOf(
                            MarketBoard.BOURSE,
                            MarketBoard.FARABOURSE,
                            MarketBoard.PAYEH,
                            MarketBoard.ETF,
                            MarketBoard.COMMODITY_ENERGY,
                            MarketBoard.OTHER
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "پراکندگی در بازارها:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            orderedBoards.forEach { board ->
                                val count = summary.boardCounts[board] ?: 0
                                if (count > 0 || board != MarketBoard.OTHER) {
                                    val active = count > 0
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                if (active) fin.indigoSurface
                                                else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)
                                            )
                                            .padding(horizontal = 8.dp, vertical = 2.5.dp)
                                    ) {
                                        Text(
                                            text = TseFormatter.toPersianDigits("${board.titleFa}: $count"),
                                            fontFamily = VazirmatnFamily,
                                            fontSize = 10.sp,
                                            lineHeight = 16.sp,
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (active) fin.indigoAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (summary.topSectorsFa.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "صنایع پیشرو:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            summary.topSectorsFa.forEach { sec ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .padding(horizontal = 9.dp, vertical = 2.5.dp)
                                ) {
                                    Text(
                                        text = TseFormatter.toPersianDigits(sec),
                                        fontFamily = VazirmatnFamily,
                                        fontSize = 10.sp,
                                        lineHeight = 16.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    FilledTonalButton(
                        onClick = onRunDeepScan,
                        enabled = !isScanning,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = fin.blueSurface,
                            contentColor = fin.blueAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("buy_queue_deep_scan_button")
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = fin.blueAccent
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "در حال اسکن کندلی صف‌های چندروزه، تابلوخوانی و RSI...",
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
                                text = "اسکن عمیق صف‌ها، تابلوخوانی، RSI و هدف رشد",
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
            items(BuyQueueFilter.entries) { filter ->
                val (bg, fg) = when (filter) {
                    BuyQueueFilter.ALL -> fin.blueSurface to fin.blueAccent
                    BuyQueueFilter.MULTI_DAY_RECENT -> fin.indigoAccent.copy(alpha = 0.16f) to fin.indigoAccent
                    BuyQueueFilter.ACTIVE_NOW -> fin.bullishContainer to fin.bullish
                    BuyQueueFilter.SUITABLE_ONLY -> fin.tealSurface to fin.bullish
                    BuyQueueFilter.RECENT_OPENED -> fin.cyanAccent.copy(alpha = 0.16f) to fin.cyanAccent
                }
                FilterChip(
                    selected = filter == activeFilter,
                    onClick = { onSelectFilter(filter) },
                    shape = RoundedCornerShape(50),
                    label = {
                        Text(
                            text = filter.titleFa,
                            style = MaterialTheme.typography.labelMedium,
                            lineHeight = 18.sp
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = bg,
                        selectedLabelColor = fg
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("buy_queue_filter_${filter.name.lowercase()}")
                )
            }
        }

        val boardFilterOptions: List<MarketBoard?> = buildList {
            add(null)
            add(MarketBoard.BOURSE)
            add(MarketBoard.FARABOURSE)
            add(MarketBoard.PAYEH)
            add(MarketBoard.ETF)
            add(MarketBoard.COMMODITY_ENERGY)
            if ((summary.boardCounts[MarketBoard.OTHER] ?: 0) > 0) add(MarketBoard.OTHER)
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(boardFilterOptions) { boardOption ->
                val count = if (boardOption == null) summary.items.size else summary.items.count { it.stock.board == boardOption }
                val labelText = if (boardOption == null) {
                    "همه بازارها (${TseFormatter.toPersianDigits(count.toString())})"
                } else {
                    "${boardOption.titleFa} (${TseFormatter.toPersianDigits(count.toString())})"
                }
                FilterChip(
                    selected = selectedBoard == boardOption,
                    onClick = { onSelectBoard(boardOption) },
                    shape = RoundedCornerShape(50),
                    label = {
                        Text(
                            text = labelText,
                            style = MaterialTheme.typography.labelSmall,
                            lineHeight = 18.sp
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = fin.indigoSurface,
                        selectedLabelColor = fin.indigoAccent
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("buy_queue_board_${boardOption?.name?.lowercase() ?: "all"}")
                )
            }
        }

        val resetSummary = buildString {
            append("فیلتر فعال: ")
            if (activeFilter != BuyQueueFilter.ALL) append(activeFilter.titleFa)
            if (activeFilter != BuyQueueFilter.ALL && selectedBoard != null) append(" • ")
            if (selectedBoard != null) append(selectedBoard.titleFa)
            append(" (${TseFormatter.toPersianDigits(displayedCount.toString())} نماد)")
        }
        ActiveFilterResetBanner(
            visible = activeFilter != BuyQueueFilter.ALL || selectedBoard != null,
            summaryText = resetSummary,
            onReset = {
                onSelectFilter(BuyQueueFilter.ALL)
                onSelectBoard(null)
            }
        )
    }
}

@Composable
fun MarketTapeReadingHeaderCard(
    overview: TapeReadingMarketOverview,
    activeFilter: TapeReadingFilterOption,
    filteredCount: Int,
    isScanning: Boolean,
    onSelectFilter: (TapeReadingFilterOption) -> Unit,
    onRunDeepScan: () -> Unit
) {
    val fin = LocalFinancialColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, fin.border, RoundedCornerShape(20.dp))
                .testTag("market_tape_reading_header")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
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
                                imageVector = Icons.Outlined.CandlestickChart,
                                contentDescription = null,
                                tint = Color(0xFF60A5FA),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Text(
                            text = "رادار زنده تابلوخوانی کل بازار",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.weight(1f),
                            lineHeight = 20.sp
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.14f))
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = TseFormatter.toPersianDigits("پویش ${overview.scannedStocksCount} نماد"),
                                fontFamily = VazirmatnFamily,
                                fontSize = 10.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFBFDBFE),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HeroGlassKpiBox(
                            label = "کدبه‌کد صعودی",
                            value = TseFormatter.toPersianDigits(overview.codeToCodeCount.toString()),
                            valueColor = Color(0xFF4ADE80),
                            modifier = Modifier.weight(1f)
                        )
                        HeroGlassKpiBox(
                            label = "صف‌شکنی",
                            value = TseFormatter.toPersianDigits(overview.queueBreakCount.toString()),
                            valueColor = Color(0xFF93C5FD),
                            modifier = Modifier.weight(1f)
                        )
                        HeroGlassKpiBox(
                            label = "حجم مشکوک",
                            value = TseFormatter.toPersianDigits(overview.suspiciousVolumeCount.toString()),
                            valueColor = Color(0xFF5EEAD4),
                            modifier = Modifier.weight(1f)
                        )
                        HeroGlassKpiBox(
                            label = "هشدار تله",
                            value = TseFormatter.toPersianDigits(overview.fakeWallTrapCount.toString()),
                            valueColor = Color(0xFFFCA5A5),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(fin.blueSurface)
                            .border(1.dp, fin.blueBorder, RoundedCornerShape(14.dp))
                            .padding(11.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "جمع‌بندی تابلوخوانی لحظه‌ای بازار:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = fin.blueAccent,
                                    lineHeight = 18.sp
                                )
                                Text(
                                    text = "میانگین قدرت: ${TseFormatter.decimal(overview.avgMarketBuyerPower, 2)}x",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (overview.avgMarketBuyerPower >= 1.15) fin.bullish else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = TseFormatter.toPersianDigits(
                                    overview.overallTapeSummaryFa.ifBlank {
                                        "سیگنال‌های تابلوخوانی بر اساس سرانه خرید/فروش، حجم مشکوک، کدبه‌کد و عمق ۵ ردیف سفارش‌ها در حال رصد است."
                                    }
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 20.sp
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = onRunDeepScan,
                        enabled = !isScanning,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = fin.blueSurface,
                            contentColor = fin.blueAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("tape_reading_rescan_button")
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = fin.blueAccent
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("در حال بروزرسانی تابلوخوانی و سابقه حجم...", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else {
                            Icon(Icons.Outlined.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("بروزرسانی رادار تابلوخوانی و عمق سفارش‌ها", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(TapeReadingFilterOption.entries) { filter ->
                val (bg, fg) = when (filter) {
                    TapeReadingFilterOption.ALL -> fin.blueSurface to fin.blueAccent
                    TapeReadingFilterOption.CODE_TO_CODE -> fin.bullishContainer to fin.bullish
                    TapeReadingFilterOption.QUEUE_BREAK -> fin.indigoAccent.copy(alpha = 0.16f) to fin.indigoAccent
                    TapeReadingFilterOption.SUSPICIOUS_VOLUME -> fin.tealSurface to fin.bullish
                    TapeReadingFilterOption.TRAPS -> fin.roseSurface to fin.roseAccent
                }
                FilterChip(
                    selected = filter == activeFilter,
                    onClick = { onSelectFilter(filter) },
                    shape = RoundedCornerShape(50),
                    label = {
                        Text(
                            text = filter.titleFa,
                            style = MaterialTheme.typography.labelMedium,
                            lineHeight = 18.sp
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = bg,
                        selectedLabelColor = fg
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tape_filter_${filter.name.lowercase()}")
                )
            }
        }

        ActiveFilterResetBanner(
            visible = activeFilter != TapeReadingFilterOption.ALL,
            summaryText = "فیلتر تابلوخوانی: ${activeFilter.titleFa} (${TseFormatter.toPersianDigits(filteredCount.toString())} نماد)",
            onReset = { onSelectFilter(TapeReadingFilterOption.ALL) }
        )
    }
}

@Composable
private fun HeroGlassKpiBox(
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
            fontSize = 11.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun QueueKpiBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(0.7.dp, fin.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 6.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            fontFamily = VazirmatnFamily,
            fontSize = 9.5.sp,
            lineHeight = 15.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = value,
            fontFamily = VazirmatnFamily,
            fontSize = 11.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuyQueueAnalysisCard(
    item: BuyQueueAnalysisItem,
    isWatchlisted: Boolean,
    onToggleWatchlist: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val stock = item.stock
    var isExpanded by rememberSaveable(stock.insCode) { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "buy_queue_expand"
    )

    val (verdictColor, verdictBg) = when (item.verdict) {
        BuyQueueVerdict.BUYABLE_FRESH -> fin.bullish to fin.bullishContainer
        BuyQueueVerdict.WATCH_ON_PULLBACK -> fin.yellowAccent to fin.yellowSurface
        BuyQueueVerdict.AVOID_OVERHEATED -> fin.roseAccent to fin.roseSurface
    }

    ElevatedCard(
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .border(1.dp, verdictColor.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .pressBounceClickable(onClick = onClick)
            .testTag("buy_queue_card_${stock.symbol}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Score Gauge + Symbol, Verdict, Streak & Tape Pattern Badges + Bookmark & Expand
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ConfluenceGauge(
                    score = item.suitabilityScore,
                    label = item.verdict.badgeFa,
                    accentColor = verdictColor,
                    sizeDp = 64.dp
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = stock.symbol,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                lineHeight = 22.sp
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(verdictBg)
                                    .padding(horizontal = 8.dp, vertical = 2.5.dp)
                            ) {
                                Text(
                                    text = item.verdict.badgeFa,
                                    fontFamily = VazirmatnFamily,
                                    fontSize = 10.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = verdictColor,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            val streakLabel = when {
                                item.isLiveBuyQueue && item.consecutiveBuyQueueDays >= 2 ->
                                    "${TseFormatter.toPersianDigits(item.consecutiveBuyQueueDays.toString())} روز صف متوالی"
                                item.isLiveBuyQueue -> "صف تازه امروز"
                                item.streakStatus == BuyQueueStreakStatus.RECENT_QUEUE_OPENED ->
                                    "${TseFormatter.toPersianDigits(item.recentBuyQueueDays7.toString())} روز صف هفته اخیر"
                                else -> "در آستانه صف"
                            }
                            val streakColor = if (item.isLiveBuyQueue && item.consecutiveBuyQueueDays >= 4) {
                                fin.yellowAccent
                            } else {
                                fin.blueAccent
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(streakColor.copy(alpha = 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 2.5.dp)
                            ) {
                                Text(
                                    text = streakLabel,
                                    fontFamily = VazirmatnFamily,
                                    fontSize = 10.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = streakColor,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(fin.indigoSurface)
                                    .padding(horizontal = 8.dp, vertical = 2.5.dp)
                            ) {
                                Text(
                                    text = stock.board.titleFa,
                                    fontFamily = VazirmatnFamily,
                                    fontSize = 10.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = fin.indigoAccent,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onToggleWatchlist,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("buy_queue_watchlist_${stock.symbol}")
                            ) {
                                Icon(
                                    imageVector = if (isWatchlisted) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = if (isWatchlisted) "حذف از دیده‌بان" else "افزودن به دیده‌بان",
                                    tint = if (isWatchlisted) fin.blueAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { isExpanded = !isExpanded },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("buy_queue_expand_${stock.symbol}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ExpandMore,
                                    contentDescription = if (isExpanded) "بستن تحلیل صف خرید" else "نمایش جزئیات تحلیل صف خرید",
                                    modifier = Modifier
                                        .size(20.dp)
                                        .rotate(chevronRotation),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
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

            // Key Queue + RSI + Smart Money 4-Box Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val rsiVal = item.rsi14 ?: 55.0
                val rsiColor = when {
                    rsiVal > 78.0 -> fin.roseAccent
                    rsiVal in 48.0..68.0 -> fin.bullish
                    else -> fin.yellowAccent
                }
                QueueKpiBox(
                    label = if (item.isLiveBuyQueue) "ارزش صف خرید" else "تقاضای سرخط",
                    value = when {
                        item.queueValueRial > 0L -> TseFormatter.marketValueCompact(item.queueValueRial)
                        item.isLiveBuyQueue -> "قفل در سقف"
                        else -> "--"
                    },
                    accent = fin.blueAccent,
                    modifier = Modifier.weight(1.05f)
                )
                QueueKpiBox(
                    label = "RSI(14)",
                    value = TseFormatter.decimal(rsiVal, 1),
                    accent = rsiColor,
                    modifier = Modifier.weight(0.85f)
                )
                QueueKpiBox(
                    label = "قدرت خریدار",
                    value = "${TseFormatter.decimal(stock.clientFlow.buyerPowerRatio, 1)}x",
                    accent = if (stock.clientFlow.buyerPowerRatio >= 1.35) fin.bullish else fin.roseAccent,
                    modifier = Modifier.weight(0.95f)
                )
                QueueKpiBox(
                    label = "ورود پول حقیقی",
                    value = TseFormatter.rialToTomansCompact(stock.clientFlow.netIndividualMoneyRial),
                    accent = if (stock.clientFlow.netIndividualMoneyRial >= 0L) fin.bullish else fin.roseAccent,
                    modifier = Modifier.weight(1.15f)
                )
            }

            // Dedicated Tape-Reading Microstructure Panel ("تابلوخوانی نماد")
            item.tapeReading?.let { tape ->
                TapeReadingInlinePanel(tape = tape)
            }

            // Growth Target & Upside Strip ("تا کجا می‌تواند رشد کند")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(0.8.dp, fin.border, RoundedCornerShape(14.dp))
                    .padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "برآورد پتانسیل و محدوده رشد قیمت:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 18.sp
                    )
                    if (item.hasCandleVerification) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Verified,
                                contentDescription = null,
                                tint = fin.blueAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "تایید چارت",
                                fontFamily = VazirmatnFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = fin.blueAccent
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TargetPriceCell(
                        title = "حمایت معتبر",
                        priceText = "${TseFormatter.price(item.supportPrice)} ریال",
                        subText = "حد ابطال/حمایت",
                        color = fin.roseAccent,
                        modifier = Modifier.weight(1f)
                    )
                    TargetPriceCell(
                        title = "هدف رشد اول",
                        priceText = "${TseFormatter.price(item.conservativeTargetPrice)} ریال",
                        subText = "+${TseFormatter.decimal(item.expectedUpsideLowPct, 1)}٪",
                        color = fin.blueAccent,
                        modifier = Modifier.weight(1f)
                    )
                    TargetPriceCell(
                        title = "سقف پتانسیل",
                        priceText = "${TseFormatter.price(item.optimisticTargetPrice)} ریال",
                        subText = "+${TseFormatter.decimal(item.expectedUpsideHighPct, 1)}٪",
                        color = fin.bullish,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = TseFormatter.toPersianDigits(item.targetBasisFa),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 17.sp
                )
            }

            // Technical / Indicator Badges
            val techPills = buildList {
                item.macdHistogram?.let {
                    add(if (it > 0) "MACD مثبت" else "MACD منفی")
                }
                item.adx14?.let { add("ADX ${TseFormatter.decimal(it, 0)}") }
                item.mfi14?.let { add("MFI ${TseFormatter.decimal(it, 0)}") }
                if (item.trendAligned) add("آرایش صعودی EMA")
                if (item.obvRising) add("OBV صعودی")
                if (item.bollingerUpperBreakout) add("برک‌اوت بولینگر")
                item.rsAlphaPct?.let { add("آلفای شاخص ${TseFormatter.percent(it)}") }
                stock.computedPe?.takeIf { it > 0.0 }?.let { add("P/E ${TseFormatter.decimal(it, 1)}") }
                if (item.hasBearishDivergence) add("واگرایی منفی!")
            }
            if (techPills.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    techPills.forEach { badge ->
                        val isAlert = badge.contains("منفی")
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isAlert) fin.roseSurface
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .padding(horizontal = 8.dp, vertical = 2.5.dp)
                        ) {
                            Text(
                                text = TseFormatter.toPersianDigits(badge),
                                fontFamily = VazirmatnFamily,
                                fontSize = 10.sp,
                                lineHeight = 16.sp,
                                color = if (isAlert) fin.roseAccent else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // Verdict Conclusion Box (Always visible)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(verdictBg.copy(alpha = 0.72f))
                    .border(0.8.dp, verdictColor.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .padding(11.dp)
            ) {
                Text(
                    text = TseFormatter.toPersianDigits(item.conclusionFa),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = 20.sp
                )
            }

            // Positive & Risk bullet preview + expandable deep details
            if (item.positiveFactors.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    val shownPos = if (isExpanded) item.positiveFactors else item.positiveFactors.take(2)
                    shownPos.forEach { pos ->
                        Text(
                            text = "• ${TseFormatter.toPersianDigits(pos)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 19.sp
                        )
                    }
                }
            }
            if (item.riskWarnings.isNotEmpty()) {
                val shownWarn = if (isExpanded) item.riskWarnings else item.riskWarnings.take(1)
                shownWarn.forEach { warn ->
                    Text(
                        text = "هشدار: ${TseFormatter.toPersianDigits(warn)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = fin.roseAccent,
                        lineHeight = 18.sp
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                val topRow = stock.orderBook.firstOrNull()
                Column(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Text(
                        text = "جزئیات جریان پول و صف: ${TseFormatter.toPersianDigits(item.smartMoneySummaryFa)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                    Text(
                        text = "نمای تکنیکال: ${TseFormatter.toPersianDigits(item.technicalSummaryFa)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                    item.tapeReading?.findings?.forEach { finding ->
                        Text(
                            text = "تابلوخوانی: ${TseFormatter.toPersianDigits(finding)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = fin.blueAccent,
                            lineHeight = 18.sp
                        )
                    }
                    if (item.multiDayFlow != null) {
                        Text(
                            text = "جریان چندروزه: ${TseFormatter.toPersianDigits(item.multiDayFlow.trendLabel)} (میانگین قدرت ۳ روزه ${TseFormatter.decimal(item.multiDayFlow.avgBuyerPower3D, 2)}x)",
                            style = MaterialTheme.typography.labelSmall,
                            color = fin.blueAccent,
                            lineHeight = 18.sp
                        )
                    }
                    if (topRow != null) {
                        Text(
                            text = "سرخط سفارش‌ها: ${TseFormatter.toPersianDigits("${topRow.bidCount} سفارش خرید به حجم ${TseFormatter.volumeShort(topRow.bidVolume)} (میانگین هر کد ${TseFormatter.rialToTomansCompact(item.avgBidPerOrderRial.toLong())})")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = fin.bullish,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TapeReadingInlinePanel(
    tape: TapeReadingAssessment,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val (patternColor, patternBg) = tapePatternColors(tape.pattern)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(0.8.dp, patternColor.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CandlestickChart,
                    contentDescription = null,
                    tint = patternColor,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "تابلوخوانی و رفتار سفارش‌گذاری:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(patternBg)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = tape.pattern.badgeFa,
                        fontFamily = VazirmatnFamily,
                        fontSize = 10.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = patternColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = TseFormatter.toPersianDigits("${tape.score}/۱۰۰"),
                        fontFamily = VazirmatnFamily,
                        fontSize = 10.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = patternColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // 4 Microstructure Metrics
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TargetPriceCell(
                title = "سرانه خ / ف",
                priceText = "${TseFormatter.decimal(tape.buyerPerCapitaMT, 0)} / ${TseFormatter.decimal(tape.sellerPerCapitaMT, 0)} م.ت",
                subText = "قدرت ${TseFormatter.decimal(tape.buyerPowerRatio, 1)}x",
                color = if (tape.buyerPowerRatio >= 1.35) fin.bullish else fin.roseAccent,
                modifier = Modifier.weight(1.1f)
            )
            TargetPriceCell(
                title = "نسبت حجم",
                priceText = "${TseFormatter.decimal(tape.volumeToAvgRatio, 1)}x م۳۰",
                subText = "${TseFormatter.decimal(tape.volumeToBaseRatio, 1)}x مبنا",
                color = if (tape.volumeToAvgRatio >= 1.7) fin.blueAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TargetPriceCell(
                title = "تیک و عمق ۵",
                priceText = TseFormatter.percent(tape.tickDivergencePct),
                subText = "عمق ${TseFormatter.decimal(tape.bidAskImbalanceRatio, 1)}x",
                color = if (tape.tickDivergencePct >= 0 && tape.bidAskImbalanceRatio >= 1.2) fin.bullish else fin.yellowAccent,
                modifier = Modifier.weight(1f)
            )
            TargetPriceCell(
                title = "سهم حقوقی",
                priceText = "خ ${TseFormatter.decimal(tape.institutionalBuySharePct, 0)}٪",
                subText = "ف ${TseFormatter.decimal(tape.institutionalSellSharePct, 0)}٪",
                color = if (tape.institutionalSellSharePct >= 30.0 && tape.buyerPowerRatio >= 1.4) fin.bullish else fin.indigoAccent,
                modifier = Modifier.weight(0.9f)
            )
        }

        Text(
            text = TseFormatter.toPersianDigits(tape.verdictFa),
            style = MaterialTheme.typography.labelSmall,
            color = if (tape.isTrapWarning) fin.roseAccent else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (tape.isTrapWarning) FontWeight.SemiBold else FontWeight.Medium,
            lineHeight = 18.sp
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TapeReadingReportCard(
    report: TapeReadingStockReport,
    isWatchlisted: Boolean,
    onToggleWatchlist: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val stock = report.stock
    val tape = report.assessment
    val (patternColor, patternBg) = tapePatternColors(tape.pattern)

    ElevatedCard(
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, patternColor.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .pressBounceClickable(onClick = onClick)
            .testTag("tape_reading_card_${stock.symbol}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ConfluenceGauge(
                    score = tape.score,
                    label = tape.pattern.badgeFa,
                    accentColor = patternColor,
                    sizeDp = 62.dp
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = stock.symbol,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(patternBg)
                                    .padding(horizontal = 8.dp, vertical = 2.5.dp)
                            ) {
                                Text(
                                    text = tape.pattern.badgeFa,
                                    fontFamily = VazirmatnFamily,
                                    fontSize = 10.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = patternColor,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(fin.indigoSurface)
                                    .padding(horizontal = 8.dp, vertical = 2.5.dp)
                            ) {
                                Text(
                                    text = stock.board.titleFa,
                                    fontFamily = VazirmatnFamily,
                                    fontSize = 10.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = fin.indigoAccent,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        IconButton(
                            onClick = onToggleWatchlist,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tape_watchlist_${stock.symbol}")
                        ) {
                            Icon(
                                imageVector = if (isWatchlisted) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = if (isWatchlisted) "حذف از دیده‌بان" else "افزودن به دیده‌بان",
                                tint = if (isWatchlisted) fin.blueAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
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

            // 4-Box Tape-Reading Metrics
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QueueKpiBox(
                    label = "سرانه خ / ف",
                    value = "${TseFormatter.decimal(tape.buyerPerCapitaMT, 0)} / ${TseFormatter.decimal(tape.sellerPerCapitaMT, 0)}",
                    accent = if (tape.buyerPowerRatio >= 1.4) fin.bullish else fin.blueAccent,
                    modifier = Modifier.weight(1.1f)
                )
                QueueKpiBox(
                    label = "قدرت / حجم",
                    value = "${TseFormatter.decimal(tape.buyerPowerRatio, 1)}x • ${TseFormatter.decimal(tape.volumeToAvgRatio, 1)}x",
                    accent = if (tape.volumeToAvgRatio >= 1.8) fin.bullish else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1.1f)
                )
                QueueKpiBox(
                    label = "تیک / عمق ۵",
                    value = "${TseFormatter.percent(tape.tickDivergencePct)} • ${TseFormatter.decimal(tape.bidAskImbalanceRatio, 1)}x",
                    accent = if (tape.tickDivergencePct >= 0) fin.cyanAccent else fin.roseAccent,
                    modifier = Modifier.weight(1.05f)
                )
                QueueKpiBox(
                    label = "فروش حقوقی",
                    value = "${TseFormatter.decimal(tape.institutionalSellSharePct, 0)}٪",
                    accent = if (tape.institutionalSellSharePct >= 30.0) fin.indigoAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.85f)
                )
            }

            if (tape.findings.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    tape.findings.take(3).forEach { finding ->
                        Text(
                            text = "• ${TseFormatter.toPersianDigits(finding)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 19.sp
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(patternBg.copy(alpha = 0.72f))
                    .border(0.8.dp, patternColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(11.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = TseFormatter.toPersianDigits(tape.verdictFa),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 20.sp
                    )
                    Text(
                        text = TseFormatter.toPersianDigits(report.targetUpsideHintFa),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = patternColor,
                        lineHeight = 17.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun tapePatternColors(pattern: TapeReadingPattern): Pair<Color, Color> {
    val fin = LocalFinancialColors.current
    return when (pattern) {
        TapeReadingPattern.CODE_TO_CODE_ACCUMULATION,
        TapeReadingPattern.WHALE_DEMAND_BACKING -> fin.bullish to fin.bullishContainer
        TapeReadingPattern.QUEUE_BREAK_SWEEP -> fin.indigoAccent to fin.indigoSurface
        TapeReadingPattern.SUSPICIOUS_BUY_VOLUME -> fin.blueAccent to fin.blueSurface
        TapeReadingPattern.INSTITUTIONAL_SUPPORT -> fin.cyanAccent to fin.tealSurface
        TapeReadingPattern.FAKE_WALL_TRAP -> fin.roseAccent to fin.roseSurface
        TapeReadingPattern.BALANCED_TAPE -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceContainerHigh
    }
}

@Composable
private fun TargetPriceCell(
    title: String,
    priceText: String,
    subText: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = title,
            fontFamily = VazirmatnFamily,
            fontSize = 9.5.sp,
            lineHeight = 15.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = priceText,
            fontFamily = VazirmatnFamily,
            fontSize = 10.5.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = TseFormatter.toPersianDigits(subText),
            fontFamily = VazirmatnFamily,
            fontSize = 10.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
