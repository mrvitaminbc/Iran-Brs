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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.SignalAndRadarEngine
import com.example.model.MarketNewsItem
import com.example.model.NewsImpact
import com.example.model.NewsSourceKind
import com.example.model.PreNewsAnomaly
import com.example.model.StockSnapshot
import com.example.ui.components.ConnectionErrorCard
import com.example.ui.components.TseFormatter
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinancialColors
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

@Composable
fun NewsAndInsiderScreen(
    marketState: MarketUiState,
    isRefreshing: Boolean,
    onRefreshNews: () -> Unit,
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
            var activeSubTab by rememberSaveable { mutableIntStateOf(0) }
            var anomalyFilter by rememberSaveable { mutableStateOf(AnomalyFilter.ALL) }
            var newsFilter by rememberSaveable { mutableStateOf(NewsFeedFilter.ALL) }
            val stockByCode = marketState.stocks.associateBy { it.insCode }
            val stockBySymbol = marketState.stocks.associateBy { it.symbol }

            val filteredAnomalies = marketState.preNewsAnomalies.filter { item ->
                when (anomalyFilter) {
                    AnomalyFilter.ALL -> true
                    AnomalyFilter.BULLISH -> item.isBullish
                    AnomalyFilter.BEARISH -> !item.isBullish
                    AnomalyFilter.NO_NEWS_YET -> item.correlatedNewsTitle == null
                }
            }

            val filteredNews = marketState.news.filter { item ->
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

            Column(modifier = modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "رانت‌یاب تابلو و اخبار مؤثر",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "ردیابی جریان پنهان پیش از خبر + کدال، ناظر و رسانه‌های بورس",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onRefreshNews,
                        modifier = Modifier.testTag("refresh_news_button")
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = ElectricCyan
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "بروزرسانی اخبار و رانت‌یاب",
                                tint = ElectricCyan
                            )
                        }
                    }
                }

                TabRow(
                    selectedTabIndex = activeSubTab,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Tab(
                        selected = activeSubTab == 0,
                        onClick = { activeSubTab = 0 },
                        text = {
                            Text(
                                "ردپای پیش‌خبر (${marketState.preNewsAnomalies.size})",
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
                                "اخبار و کدال (${marketState.news.size})",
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
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (activeSubTab == 0) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ElectricCyan.copy(alpha = 0.08f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, ElectricCyan.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                            ) {
                                Text(
                                    text = "این بخش نمادهایی را رصد می‌کند که در تابلو معاملات رفتار غیرعادی (کدبه‌کد حقوقی به حقیقی، سرانه خرید میلیاردی، صف‌شکنی یا جهش حجم پنهان در قیمت آرام) دارند و آن‌ها را با اطلاعیه‌های کدال و اخبار تطبیق می‌دهد.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AnomalyFilter.entries) { filter ->
                                    FilterChip(
                                        selected = filter == anomalyFilter,
                                        onClick = { anomalyFilter = filter },
                                        label = { Text(filter.titleFa, style = MaterialTheme.typography.labelMedium) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier.testTag("anomaly_filter_${filter.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        if (filteredAnomalies.isEmpty()) {
                            item(contentType = "empty_hint") {
                                EmptySectionHint("در لحظه فعلی الگوی مشکوک پیش‌خبر با این فیلتر در تابلو ثبت نشده است.")
                            }
                        } else {
                            items(
                                items = filteredAnomalies,
                                key = { it.insCode },
                                contentType = { "anomaly_card" }
                            ) { anomaly ->
                                PreNewsAnomalyCard(
                                    anomaly = anomaly,
                                    onClick = {
                                        stockByCode[anomaly.insCode]?.let(onOpenSymbol)
                                    }
                                )
                            }
                        }
                    } else {
                        item(contentType = "news_filters") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(NewsFeedFilter.entries) { filter ->
                                    FilterChip(
                                        selected = filter == newsFilter,
                                        onClick = { newsFilter = filter },
                                        label = { Text(filter.titleFa, style = MaterialTheme.typography.labelMedium) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier.testTag("news_filter_${filter.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        if (filteredNews.isEmpty()) {
                            item(contentType = "empty_hint") {
                                EmptySectionHint("خبری در این دسته دریافت نشد. دکمه بروزرسانی بالا را بزنید یا فیلتر را تغییر دهید.")
                            }
                        } else {
                            items(
                                items = filteredNews,
                                key = { it.id },
                                contentType = { "news_card" }
                            ) { newsItem ->
                                val linkedStock = newsItem.matchedInsCode?.let { stockByCode[it] }
                                    ?: newsItem.matchedSymbol?.let { stockBySymbol[it] }
                                MarketNewsCard(
                                    item = newsItem,
                                    linkedStock = linkedStock,
                                    onOpenSymbol = onOpenSymbol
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
private fun PreNewsAnomalyCard(
    anomaly: PreNewsAnomaly,
    onClick: () -> Unit
) {
    val fin = LocalFinancialColors.current
    val accent = if (anomaly.isBullish) fin.bullish else fin.bearish

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("anomaly_card_${anomaly.symbol}")
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (anomaly.isBullish) Icons.Filled.Bolt else Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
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
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "${anomaly.anomalyScore}٪",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = accent
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.10f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = anomaly.kind.titleFa,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AnomalyStat("قدرت خریدار", TseFormatter.decimal(anomaly.buyerPower), accent)
                AnomalyStat("حجم/م۳۰", "${TseFormatter.decimal(anomaly.volumeRatio, 1)}x", ElectricCyan)
                AnomalyStat("سرانه خرید", "${TseFormatter.decimal(anomaly.buyerPerCapitaMT, 0)} م.ت", MaterialTheme.colorScheme.onSurface)
                AnomalyStat("تغییر قیمت", TseFormatter.percent(anomaly.lastChangePct), if (anomaly.lastChangePct >= 0) fin.bullish else fin.bearish)
            }

            val newsBannerColor = if (anomaly.correlatedNewsTitle == null) fin.warning else ElectricCyan
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(newsBannerColor.copy(alpha = 0.10f))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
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
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun MarketNewsCard(
    item: MarketNewsItem,
    linkedStock: StockSnapshot?,
    onOpenSymbol: (StockSnapshot) -> Unit
) {
    val fin = LocalFinancialColors.current
    val uriHandler = LocalUriHandler.current
    val impactColor = when (item.impact) {
        NewsImpact.BULLISH_CATALYST -> fin.bullish
        NewsImpact.BEARISH_RISK -> fin.bearish
        NewsImpact.HIGH_IMPACT_DISCLOSURE -> fin.warning
        NewsImpact.NEUTRAL -> ElectricCyan
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, impactColor.copy(alpha = 0.30f), RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(ElectricCyan.copy(alpha = 0.14f))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = item.source.titleFa,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = ElectricCyan
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(impactColor.copy(alpha = 0.14f))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = item.impact.titleFa,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = impactColor
                        )
                    }
                }
                Text(
                    text = item.publishDateTime,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (linkedStock != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = impactColor.copy(alpha = 0.14f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenSymbol(linkedStock) }
                    ) {
                        Text(
                            text = "تحلیل نماد ${linkedStock.symbol} (${TseFormatter.percent(linkedStock.lastChangePct)})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = impactColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                } else if (!item.matchedSymbol.isNullOrBlank()) {
                    Text(
                        text = "نماد: ${item.matchedSymbol}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                } else {
                    Spacer(modifier = Modifier.size(1.dp))
                }

                if (!item.url.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { runCatching { uriHandler.openUri(item.url) } }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "منبع خبر",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "باز کردن لینک خبر",
                            tint = ElectricCyan,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnomalyStat(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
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
