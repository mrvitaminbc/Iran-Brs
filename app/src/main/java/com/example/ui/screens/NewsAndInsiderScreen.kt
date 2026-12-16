package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.IpoOfferingItem
import com.example.model.IpoStatus
import com.example.model.MarketNewsItem
import com.example.model.NewsImpact
import com.example.model.NewsSourceKind
import com.example.model.PreNewsAnomaly
import com.example.model.StockSnapshot
import com.example.ui.components.AnimatedPercentText
import com.example.ui.components.ConnectionErrorCard
import com.example.ui.components.PulsingLiveDot
import com.example.ui.components.ShimmerMarketLoadingView
import com.example.ui.components.TseFormatter
import com.example.ui.components.directionalTabTransition
import com.example.ui.components.pressBounceClickable
import com.example.ui.components.responsiveCardGrid
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.VazirmatnFamily
import com.example.ui.viewmodel.MarketUiState

private enum class AnomalyFilter(val titleFa: String) {
    ALL("همه ردپاها"),
    BULLISH("تجمع پنهان صعودی"),
    BEARISH("خروج پنهان نزولی"),
    NO_NEWS_YET("بدون اطلاعیه رسمی (پیش‌خبر)")
}

private enum class NewsFeedFilter(val titleFa: String) {
    ALL("همه اخبار"),
    SYMBOL_LINKED("مرتبط با نمادها"),
    BULLISH("محرک رشد"),
    BEARISH("هشدار و ریسک"),
    CODAL_SUPERVISOR("کدال و ناظر"),
    ASSEMBLY_CAPITAL("مجامع و افزایش سرمایه")
}

private enum class IpoFeedFilter(val titleFa: String) {
    ALL("همه عرضه‌ها"),
    TODAY("امروز"),
    UPCOMING("روزهای آتی"),
    RECENT("اخیر / پذیرش")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsAndInsiderScreen(
    marketState: MarketUiState,
    isRefreshing: Boolean,
    onRefreshNews: () -> Unit,
    onRetryLive: () -> Unit,
    onEnterSandbox: () -> Unit,
    onOpenSymbol: (StockSnapshot) -> Unit,
    modifier: Modifier = Modifier,
    onOpenSettings: (() -> Unit)? = null,
    requestedSubTab: Int? = null,
    requestedSubTabNonce: Int = 0
) {
    when (marketState) {
        is MarketUiState.Loading -> {
            ShimmerMarketLoadingView(
                statusLabel = "در حال دریافت اخبار کدال، ناظر و ردپای پیش‌خبر...",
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
            var activeSubTab by rememberSaveable { mutableIntStateOf(requestedSubTab?.coerceIn(0, 2) ?: 0) }
            LaunchedEffect(requestedSubTabNonce) {
                if (requestedSubTabNonce > 0 && requestedSubTab != null) {
                    activeSubTab = requestedSubTab.coerceIn(0, 2)
                }
            }
            var anomalyFilter by rememberSaveable { mutableStateOf(AnomalyFilter.ALL) }
            var newsFilter by rememberSaveable { mutableStateOf(NewsFeedFilter.ALL) }
            var ipoFilter by rememberSaveable { mutableStateOf(IpoFeedFilter.ALL) }
            val stockByCode = remember(marketState.stocks) { marketState.stocks.associateBy { it.insCode } }
            val stockBySymbol = remember(marketState.stocks) { marketState.stocks.associateBy { it.symbol } }

            val filteredAnomalies = remember(marketState.preNewsAnomalies, anomalyFilter) {
                marketState.preNewsAnomalies.filter { item ->
                    when (anomalyFilter) {
                        AnomalyFilter.ALL -> true
                        AnomalyFilter.BULLISH -> item.isBullish
                        AnomalyFilter.BEARISH -> !item.isBullish
                        AnomalyFilter.NO_NEWS_YET -> item.correlatedNewsTitle == null
                    }
                }
            }

            val filteredNews = remember(marketState.news, newsFilter) {
                marketState.news.filter { item ->
                    when (newsFilter) {
                        NewsFeedFilter.ALL -> true
                        NewsFeedFilter.SYMBOL_LINKED -> item.matchedInsCode != null || !item.matchedSymbol.isNullOrBlank()
                        NewsFeedFilter.BULLISH -> item.impact == NewsImpact.BULLISH_CATALYST
                        NewsFeedFilter.BEARISH -> item.impact == NewsImpact.BEARISH_RISK
                        NewsFeedFilter.CODAL_SUPERVISOR ->
                            item.source == NewsSourceKind.CODAL || item.source == NewsSourceKind.SUPERVISOR
                        NewsFeedFilter.ASSEMBLY_CAPITAL -> {
                            val combinedText = "${item.title} ${item.summary}"
                            combinedText.contains("مجمع") ||
                                combinedText.contains("افزایش سرمایه") ||
                                combinedText.contains("حق تقدم") ||
                                combinedText.contains("تقسیم سود") ||
                                combinedText.contains("توقف") ||
                                combinedText.contains("بازگشایی")
                        }
                    }
                }
            }

            val filteredIpos = remember(marketState.ipoOfferings, ipoFilter) {
                marketState.ipoOfferings.filter { item ->
                    when (ipoFilter) {
                        IpoFeedFilter.ALL -> true
                        IpoFeedFilter.TODAY -> item.status == IpoStatus.TODAY
                        IpoFeedFilter.UPCOMING -> item.status == IpoStatus.UPCOMING
                        IpoFeedFilter.RECENT -> item.status == IpoStatus.RECENT
                    }
                }
            }

            val fin = LocalFinancialColors.current
            Column(modifier = modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    fin.blueSurface.copy(alpha = 0.85f),
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = fin.border,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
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
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(fin.brandHeader, fin.brandHeaderEnd)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Radar,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "رادار اخبار، کدال و عرضه اولیه",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "ردیابی جریان پنهان پیش از خبر + تقویم عرضه اولیه",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onRefreshNews,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(fin.brandHeader)
                            .testTag("refresh_news_button")
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "بروزرسانی اخبار و رانت‌یاب",
                                tint = Color.White
                            )
                        }
                    }
                }

                SecondaryScrollableTabRow(
                    selectedTabIndex = activeSubTab,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.primary,
                    edgePadding = 8.dp,
                    divider = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, fin.border, RoundedCornerShape(16.dp))
                ) {
                    Tab(
                        selected = activeSubTab == 0,
                        onClick = { activeSubTab = 0 },
                        text = {
                            Text(
                                TseFormatter.toPersianDigits("ردپای پیش‌خبر (${marketState.preNewsAnomalies.size})"),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.Radar,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("insider_tab_anomalies")
                    )
                    Tab(
                        selected = activeSubTab == 1,
                        onClick = { activeSubTab = 1 },
                        text = {
                            Text(
                                TseFormatter.toPersianDigits("اخبار و کدال (${marketState.news.size})"),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Filled.Newspaper,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("insider_tab_news")
                    )
                    Tab(
                        selected = activeSubTab == 2,
                        onClick = { activeSubTab = 2 },
                        text = {
                            Text(
                                TseFormatter.toPersianDigits("عرضه اولیه (${marketState.ipoOfferings.size})"),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("insider_tab_ipo")
                    )
                }

                AnimatedVisibility(
                    visible = isRefreshing,
                    enter = fadeIn(tween(180)) + expandVertically(),
                    exit = fadeOut(tween(180)) + shrinkVertically()
                ) {
                    LinearProgressIndicator(
                        color = fin.cyanAccent,
                        trackColor = fin.blueSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                }

                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = onRefreshNews,
                    modifier = Modifier.fillMaxSize()
                ) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val gridColumns = if (maxWidth >= 600.dp) 2 else 1

                        AnimatedContent(
                            targetState = activeSubTab,
                            transitionSpec = {
                                directionalTabTransition(
                                    isForward = targetState > initialState,
                                    isRtl = true
                                )
                            },
                            label = "insider_subtab_transition"
                        ) { currentTab ->
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                when (currentTab) {
                                    0 -> {
                                        item(contentType = "anomaly_intro") {
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = fin.blueSurface,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .border(1.dp, fin.blueBorder, RoundedCornerShape(14.dp))
                                            ) {
                                                Text(
                                                    text = "این بخش نمادهایی را رصد می‌کند که در تابلو معاملات رفتار غیرعادی (کدبه‌کد حقوقی به حقیقی، سرانه خرید میلیاردی، صف‌شکنی یا جهش حجم پنهان در قیمت آرام) دارند و آن‌ها را با اطلاعیه‌های کدال و اخبار تطبیق می‌دهد.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(12.dp)
                                                )
                                            }
                                        }

                                        item(contentType = "anomaly_filters") {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(AnomalyFilter.entries) { filter ->
                                                    val selected = filter == anomalyFilter
                                                    FilterChip(
                                                        selected = selected,
                                                        onClick = { anomalyFilter = filter },
                                                        shape = RoundedCornerShape(50),
                                                        label = { Text(filter.titleFa, style = MaterialTheme.typography.labelMedium) },
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            selectedContainerColor = fin.brandHeader,
                                                            selectedLabelColor = Color.White
                                                        ),
                                                        modifier = Modifier
                                                            .heightIn(min = 48.dp)
                                                            .testTag("anomaly_filter_${filter.name.lowercase()}")
                                                    )
                                                }
                                            }
                                        }

                                        if (filteredAnomalies.isEmpty()) {
                                            item(contentType = "empty_hint") {
                                                EmptySectionHint("در لحظه فعلی الگوی مشکوک پیش‌خبر با این فیلتر در تابلو ثبت نشده است.")
                                            }
                                        } else {
                                            responsiveCardGrid(
                                                itemsList = filteredAnomalies,
                                                columns = gridColumns,
                                                keySelector = { it.insCode },
                                                contentTypeTag = "anomaly_card"
                                            ) { anomaly, cardMod ->
                                                PreNewsAnomalyCard(
                                                    anomaly = anomaly,
                                                    onClick = {
                                                        stockByCode[anomaly.insCode]?.let(onOpenSymbol)
                                                    },
                                                    modifier = cardMod
                                                )
                                            }
                                        }
                                    }

                                    1 -> {
                                        item(contentType = "news_filters") {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(NewsFeedFilter.entries) { filter ->
                                                    val selected = filter == newsFilter
                                                    FilterChip(
                                                        selected = selected,
                                                        onClick = { newsFilter = filter },
                                                        shape = RoundedCornerShape(50),
                                                        label = { Text(filter.titleFa, style = MaterialTheme.typography.labelMedium) },
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            selectedContainerColor = fin.brandHeader,
                                                            selectedLabelColor = Color.White
                                                        ),
                                                        modifier = Modifier
                                                            .heightIn(min = 48.dp)
                                                            .testTag("news_filter_${filter.name.lowercase()}")
                                                    )
                                                }
                                            }
                                        }

                                        if (filteredNews.isEmpty()) {
                                            item(contentType = "empty_hint") {
                                                EmptySectionHint("خبری در این دسته دریافت نشد. دکمه بروزرسانی بالا را بزنید یا فیلتر را تغییر دهید.")
                                            }
                                        } else {
                                            responsiveCardGrid(
                                                itemsList = filteredNews,
                                                columns = gridColumns,
                                                keySelector = { it.id },
                                                contentTypeTag = "news_card"
                                            ) { newsItem, cardMod ->
                                                val linkedStock = newsItem.matchedInsCode?.let { stockByCode[it] }
                                                    ?: newsItem.matchedSymbol?.let { stockBySymbol[it] }
                                                MarketNewsCard(
                                                    item = newsItem,
                                                    linkedStock = linkedStock,
                                                    onOpenSymbol = onOpenSymbol,
                                                    modifier = cardMod
                                                )
                                            }
                                        }
                                    }

                                    else -> {
                                        item(contentType = "ipo_summary_banner") {
                                            IpoRadarSummaryBanner(
                                                offerings = marketState.ipoOfferings,
                                                isRefreshing = isRefreshing
                                            )
                                        }

                                        item(contentType = "ipo_filters") {
                                            val todayCount = marketState.ipoOfferings.count { it.status == IpoStatus.TODAY }
                                            val upcomingCount = marketState.ipoOfferings.count { it.status == IpoStatus.UPCOMING }
                                            val recentCount = marketState.ipoOfferings.count { it.status == IpoStatus.RECENT }
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(IpoFeedFilter.entries, key = { it.name }) { filter ->
                                                    val count = when (filter) {
                                                        IpoFeedFilter.ALL -> marketState.ipoOfferings.size
                                                        IpoFeedFilter.TODAY -> todayCount
                                                        IpoFeedFilter.UPCOMING -> upcomingCount
                                                        IpoFeedFilter.RECENT -> recentCount
                                                    }
                                                    val selAccent = when (filter) {
                                                        IpoFeedFilter.TODAY -> fin.bullish
                                                        IpoFeedFilter.UPCOMING -> fin.indigoAccent
                                                        IpoFeedFilter.RECENT -> fin.yellowAccent
                                                        IpoFeedFilter.ALL -> fin.brandHeader
                                                    }
                                                    FilterChip(
                                                        selected = filter == ipoFilter,
                                                        onClick = { ipoFilter = filter },
                                                        shape = RoundedCornerShape(50),
                                                        label = {
                                                            Text(
                                                                "${filter.titleFa} ($count)",
                                                                style = MaterialTheme.typography.labelMedium,
                                                                fontWeight = if (filter == ipoFilter) FontWeight.Bold else FontWeight.Medium
                                                            )
                                                        },
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            selectedContainerColor = selAccent,
                                                            selectedLabelColor = Color.White
                                                        ),
                                                        modifier = Modifier
                                                            .heightIn(min = 48.dp)
                                                            .testTag("ipo_filter_${filter.name.lowercase()}")
                                                    )
                                                }
                                            }
                                        }

                                        if (filteredIpos.isEmpty()) {
                                            item(contentType = "ipo_empty") {
                                                EmptySectionHint("در حال حاضر عرضه اولیه‌ای در این دسته ثبت نشده است. با دکمه بروزرسانی بالا آخرین اطلاعیه‌های کدال و ناظر را بررسی کنید.")
                                            }
                                        } else {
                                            responsiveCardGrid(
                                                itemsList = filteredIpos,
                                                columns = gridColumns,
                                                keySelector = { it.id },
                                                contentTypeTag = "ipo_card"
                                            ) { ipoItem, cardMod ->
                                                val linkedStock = ipoItem.matchedInsCode?.let { stockByCode[it] }
                                                    ?: stockBySymbol[ipoItem.symbol]
                                                IpoOfferingCard(
                                                    item = ipoItem,
                                                    linkedStock = linkedStock,
                                                    onOpenSymbol = onOpenSymbol,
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
private fun PreNewsAnomalyCard(
    anomaly: PreNewsAnomaly,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val accent = if (anomaly.isBullish) fin.bullish else fin.bearish

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("anomaly_card_${anomaly.symbol}")
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .clip(RoundedCornerShape(18.dp))
            .border(
                width = 1.dp,
                color = fin.border,
                shape = RoundedCornerShape(18.dp)
            )
            .pressBounceClickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp, pressedElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (anomaly.isBullish) Icons.Filled.Bolt else Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "${anomaly.symbol} • ${anomaly.sectorName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = anomaly.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accent)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = TseFormatter.toPersianDigits("${anomaly.anomalyScore}٪"),
                        fontFamily = VazirmatnFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color.White
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(accent.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = anomaly.kind.titleFa,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, fin.border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AnomalyStat("قدرت خریدار", TseFormatter.decimal(anomaly.buyerPower), accent, Modifier.weight(1f))
                AnomalyStat("حجم/م۳۰", "${TseFormatter.decimal(anomaly.volumeRatio, 1)}x", fin.blueAccent, Modifier.weight(1f))
                AnomalyStat("سرانه خرید", "${TseFormatter.decimal(anomaly.buyerPerCapitaMT, 0)} م.ت", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                AnomalyStat("تغییر قیمت", TseFormatter.percent(anomaly.lastChangePct), if (anomaly.lastChangePct >= 0) fin.bullish else fin.bearish, Modifier.weight(1f))
            }

            val newsBannerColor = if (anomaly.correlatedNewsTitle == null) fin.warning else fin.blueAccent
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, newsBannerColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Outlined.Description, contentDescription = null, tint = newsBannerColor, modifier = Modifier.size(15.dp))
                Text(
                    text = anomaly.correlatedNewsTitle?.let { "هم‌زمان با خبر: $it" }
                        ?: "بدون خبر/اطلاعیه رسمی در کدال — احتمال ورود جریان پیش‌خبر",
                    style = MaterialTheme.typography.bodySmall,
                    color = newsBannerColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            anomaly.triggers.take(3).forEach { trigger ->
                Text(
                    text = "• $trigger",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = 19.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarketNewsCard(
    item: MarketNewsItem,
    linkedStock: StockSnapshot?,
    onOpenSymbol: (StockSnapshot) -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val uriHandler = LocalUriHandler.current
    val impactColor = when (item.impact) {
        NewsImpact.BULLISH_CATALYST -> fin.bullish
        NewsImpact.BEARISH_RISK -> fin.bearish
        NewsImpact.HIGH_IMPACT_DISCLOSURE -> fin.yellowAccent
        NewsImpact.NEUTRAL -> fin.blueAccent
    }

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .border(
                width = 1.dp,
                color = fin.border,
                shape = RoundedCornerShape(18.dp)
            ),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(fin.blueSurface)
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = item.source.titleFa,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = fin.blueAccent,
                            lineHeight = 16.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(impactColor.copy(alpha = 0.14f))
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = item.impact.titleFa,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = impactColor,
                            lineHeight = 16.sp
                        )
                    }
                }
                Text(
                    text = TseFormatter.toPersianDigits(item.publishDateTime),
                    fontFamily = VazirmatnFamily,
                    fontSize = 10.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (item.summary.isNotBlank() && item.summary != item.title) {
                Text(
                    text = item.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (linkedStock != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = impactColor.copy(alpha = 0.12f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onOpenSymbol(linkedStock) }
                    ) {
                        Text(
                            text = "تحلیل نماد ${linkedStock.symbol} (${TseFormatter.percent(linkedStock.lastChangePct)})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = impactColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                } else if (!item.matchedSymbol.isNullOrBlank()) {
                    Text(
                        text = "نماد: ${item.matchedSymbol}",
                        style = MaterialTheme.typography.labelMedium,
                        color = fin.blueAccent
                    )
                } else {
                    Spacer(modifier = Modifier.size(1.dp))
                }

                if (!item.url.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { runCatching { uriHandler.openUri(item.url) } }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "منبع خبر",
                            style = MaterialTheme.typography.labelSmall,
                            color = fin.blueAccent
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "باز کردن لینک خبر",
                            tint = fin.blueAccent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnomalyStat(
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
            text = TseFormatter.toPersianDigits(value),
            fontFamily = VazirmatnFamily,
            fontSize = 11.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun IpoRadarSummaryBanner(
    offerings: List<IpoOfferingItem>,
    isRefreshing: Boolean
) {
    val fin = LocalFinancialColors.current
    val todayCount = offerings.count { it.status == IpoStatus.TODAY }
    val upcomingCount = offerings.count { it.status == IpoStatus.UPCOMING }
    val recentCount = offerings.count { it.status == IpoStatus.RECENT }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(20.dp))
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .testTag("ipo_summary_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PulsingLiveDot(
                        color = if (todayCount > 0 || isRefreshing) fin.bullish else fin.indigoAccent,
                        active = todayCount > 0 || isRefreshing
                    )
                    Text(
                        text = "رادار هوشمند عرضه‌های اولیه",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                AnimatedContent(
                    targetState = TseFormatter.toPersianDigits("${offerings.size} عرضه"),
                    label = "ipo_total_badge"
                ) { totalTxt ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(fin.brandHeader)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = totalTxt,
                            fontFamily = VazirmatnFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            Text(
                text = "شناسایی خودکار اطلاعیه‌های ناظر بورس و فرابورس، کدال و خبرگزاری‌های رسمی برای عرضه‌های امروز و روزهای آتی.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IpoCountChip(
                    label = "عرضه امروز",
                    count = todayCount,
                    accent = fin.bullish,
                    bg = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.weight(1f)
                )
                IpoCountChip(
                    label = "روزهای آتی",
                    count = upcomingCount,
                    accent = fin.indigoAccent,
                    bg = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.weight(1f)
                )
                IpoCountChip(
                    label = "اخیر / پذیرش",
                    count = recentCount,
                    accent = fin.yellowAccent,
                    bg = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun IpoCountChip(
    label: String,
    count: Int,
    accent: androidx.compose.ui.graphics.Color,
    bg: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedContent(
            targetState = count,
            label = "ipo_counter_roll"
        ) { c ->
            Text(
                text = TseFormatter.toPersianDigits(c.toString()),
                fontFamily = VazirmatnFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IpoOfferingCard(
    item: IpoOfferingItem,
    linkedStock: StockSnapshot?,
    onOpenSymbol: (StockSnapshot) -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val uriHandler = LocalUriHandler.current
    var expanded by remember(item.id) { mutableStateOf(false) }

    val statusAccent = when (item.status) {
        IpoStatus.TODAY -> fin.bullish
        IpoStatus.UPCOMING -> fin.indigoAccent
        IpoStatus.RECENT -> fin.yellowAccent
    }
    val statusIcon = when (item.status) {
        IpoStatus.TODAY -> Icons.Outlined.EventAvailable
        IpoStatus.UPCOMING -> Icons.Outlined.Schedule
        IpoStatus.RECENT -> Icons.Outlined.AutoAwesome
    }

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ipo_card_${item.symbol}")
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, fin.border, RoundedCornerShape(18.dp))
            .pressBounceClickable { expanded = !expanded },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp, pressedElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(statusAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = null,
                            tint = statusAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.symbol,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.companyName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(statusAccent)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (item.status == IpoStatus.TODAY) {
                        PulsingLiveDot(color = Color.White, active = true, size = 7.dp)
                    }
                    Text(
                        text = item.status.titleFa,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "date") {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(fin.blueSurface)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "تاریخ عرضه: ${item.offeringDateLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = fin.blueAccent
                        )
                    }
                }
                item(key = "board") {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(fin.indigoSurface)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = item.marketBoardFa,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = fin.indigoAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                item(key = "method") {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = item.methodLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, fin.border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AnomalyStat(
                    label = "بازه قیمت",
                    value = item.priceRangeLabel,
                    color = statusAccent,
                    modifier = Modifier.weight(1f)
                )
                AnomalyStat(
                    label = "سقف هر کد",
                    value = item.maxSharesPerPerson,
                    color = fin.blueAccent,
                    modifier = Modifier.weight(1f)
                )
                AnomalyStat(
                    label = "نقدینگی موردنیاز",
                    value = item.estimatedCashLabel ?: "--",
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (expanded) 5 else 2,
                overflow = TextOverflow.Ellipsis
            )

            AnimatedVisibility(visible = expanded && item.summary.isNotBlank() && item.summary != item.title) {
                Text(
                    text = item.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(fin.blueSurface)
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = item.sourceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = fin.blueAccent
                        )
                    }
                    if (linkedStock != null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = statusAccent.copy(alpha = 0.12f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { onOpenSymbol(linkedStock) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "تابلو نماد",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = statusAccent
                                )
                                AnimatedPercentText(
                                    changePct = linkedStock.lastChangePct,
                                    formattedText = TseFormatter.percent(linkedStock.lastChangePct),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (linkedStock.lastChangePct >= 0) fin.bullish else fin.bearish
                                )
                            }
                        }
                    }
                }

                if (!item.url.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { runCatching { uriHandler.openUri(item.url) } }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "مشاهده اطلاعیه",
                            style = MaterialTheme.typography.labelSmall,
                            color = fin.blueAccent
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "باز کردن اطلاعیه عرضه اولیه",
                            tint = fin.blueAccent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptySectionHint(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
