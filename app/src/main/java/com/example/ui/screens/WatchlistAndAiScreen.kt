package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.ui.components.PulsingLiveDot
import com.example.ui.components.TseFormatter
import com.example.ui.components.directionalTabTransition
import com.example.ui.components.responsiveCardGrid
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.local.AlertRuleEntity
import com.example.model.JournalPerformanceSummary
import com.example.model.StockSnapshot
import com.example.model.TradeJournalRecord
import com.example.model.UserPortfolio
import com.example.ui.components.AiSampleNoticeBanner
import com.example.ui.components.MyPortfolioCard
import com.example.ui.components.StockTickerCard
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.viewmodel.AiPanelState
import com.example.ui.viewmodel.MarketUiState

private enum class WatchlistDeskTab(val titleFa: String) {
    PORTFOLIO_WATCH("پرتفوی و دیده‌بان"),
    AI_ANALYST("تحلیل Gemini"),
    JOURNAL("ژورنال معاملات"),
    ALERTS("رادار هشدار"),
    ALL("همه بخش‌ها")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WatchlistAndAiScreen(
    marketState: MarketUiState,
    watchlistCodes: Set<String>,
    portfolios: List<UserPortfolio> = emptyList(),
    activePortfolioId: String? = null,
    alertRules: List<AlertRuleEntity>,
    aiState: AiPanelState,
    peerCompareAiState: AiPanelState = AiPanelState.Idle,
    portfolioCapitalRial: Long = 1_000_000_000L,
    riskPerTradePct: Double = 2.0,
    tradeJournal: List<TradeJournalRecord> = emptyList(),
    journalSummary: JournalPerformanceSummary = JournalPerformanceSummary(0, 0, 0.0, 0L, 0L, listOf(1_000_000_000.0, 1_000_000_000.0)),
    backgroundAlertsEnabled: Boolean,
    onSelectPortfolio: (String?) -> Unit = {},
    onCreatePortfolio: (String) -> Unit = {},
    onDeletePortfolio: (String) -> Unit = {},
    onUpsertPortfolioHolding: (String, String, String, Long, Long) -> Unit = { _, _, _, _, _ -> },
    onUpsertMyPortfolioHolding: (String?, String, StockSnapshot?, Long, Long, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onRemovePortfolioHolding: (String, String) -> Unit = { _, _ -> },
    onEnablePortfolioAlerts: (String?) -> Unit = {},
    onRequestAiBriefing: () -> Unit,
    onCompareSymbolsAi: (StockSnapshot, StockSnapshot) -> Unit = { _, _ -> },
    onUpdatePortfolioSettings: (Long, Double) -> Unit = { _, _ -> },
    onCloseTradeJournal: (Long, Long) -> Unit = { _, _ -> },
    onDeleteTradeJournal: (Long) -> Unit = {},
    onToggleWatchlist: (String) -> Unit,
    onOpenSymbol: (StockSnapshot) -> Unit,
    onToggleBackgroundAlerts: (Boolean) -> Unit,
    onAddAlertRule: (String, String) -> Unit,
    onUpsertAlertRule: (String, String, Int, Int, Long, Long, Double, Boolean, Boolean) -> Unit = { code, sym, _, _, _, _, _, _, _ ->
        onAddAlertRule(code, sym)
    },
    onDeleteAlertRule: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val context = LocalContext.current
    val alertRuleInsCodes = remember(alertRules) { alertRules.mapTo(HashSet()) { it.insCode } }
    var permissionDeniedNote by remember { mutableStateOf(false) }
    var activeDeskTab by remember { mutableStateOf(WatchlistDeskTab.PORTFOLIO_WATCH) }
    var expandAlertsSection by remember { mutableStateOf(true) }
    var showAlertEditor by remember { mutableStateOf(false) }
    var editingAlertRule by remember { mutableStateOf<AlertRuleEntity?>(null) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNote = false
            onToggleBackgroundAlerts(true)
        } else {
            permissionDeniedNote = true
            onToggleBackgroundAlerts(false)
        }
    }

    val allReadyStocks = (marketState as? MarketUiState.Ready)?.stocks.orEmpty()
    val watchlistStocks = if (marketState is MarketUiState.Ready) {
        marketState.stocks.filter { it.insCode in watchlistCodes }
    } else emptyList()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val gridColumns = if (maxWidth >= 600.dp) 2 else 1

        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = Color(0xFF93C5FD),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = "مدیریت پرتفوی، ژورنال و هوش مصنوعی",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "ارزش لحظه‌ای سبد، تحلیل Gemini، ژورنال و هشدارهای هوشمند",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.testTag("watchlist_jump_pills")
                ) {
                    items(WatchlistDeskTab.entries, key = { it.name }) { tab ->
                        val selected = tab == activeDeskTab
                        FilterChip(
                            selected = selected,
                            onClick = {
                                activeDeskTab = tab
                                if (tab == WatchlistDeskTab.ALERTS) expandAlertsSection = true
                            },
                            shape = RoundedCornerShape(50),
                            label = {
                                Text(
                                    text = tab.titleFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                selectedContainerColor = fin.brandHeader,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedLabelColor = Color.White
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = fin.border,
                                selectedBorderColor = fin.brandHeader
                            ),
                            modifier = Modifier.testTag("desk_tab_${tab.name.lowercase()}")
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = activeDeskTab,
                transitionSpec = {
                    directionalTabTransition(
                        isForward = targetState.ordinal > initialState.ordinal,
                        isRtl = true
                    )
                },
                label = "watchlist_desk_tab_transition"
            ) { currentDeskTab ->
            val tabListState = rememberLazyListState()
            LazyColumn(
                state = tabListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
        // My Portfolio Live P&L Section
        if (currentDeskTab == WatchlistDeskTab.PORTFOLIO_WATCH || currentDeskTab == WatchlistDeskTab.ALL) {
        item(contentType = "my_portfolio") {
            MyPortfolioCard(
                portfolios = portfolios,
                activePortfolioId = activePortfolioId,
                stocks = allReadyStocks,
                onSelectPortfolio = onSelectPortfolio,
                onCreatePortfolio = onCreatePortfolio,
                onDeletePortfolio = onDeletePortfolio,
                onUpsertMyHolding = onUpsertMyPortfolioHolding,
                onRemoveHolding = onRemovePortfolioHolding,
                onOpenSymbol = onOpenSymbol,
                alertRuleInsCodes = alertRuleInsCodes,
                onEnablePortfolioAlerts = onEnablePortfolioAlerts
            )
        }
        }

        // AI Analyst Desk
        if (currentDeskTab == WatchlistDeskTab.AI_ANALYST || currentDeskTab == WatchlistDeskTab.ALL) {
        item {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = fin.border,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(fin.violetAccent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = fin.violetAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "تحلیلگر هوشمند بازار (Gemini AI)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (aiState is AiPanelState.Ready && aiState.isSamplePlaceholder) {
                        AiSampleNoticeBanner()
                    }

                    when (aiState) {
                        is AiPanelState.Idle -> {
                            Text(
                                text = "جمع‌بندی هوشمند جریان نقدینگی، نمادهای ارزنده منتخب و هشدارهای پامپ/دامپ بازار را با Gemini دریافت کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 19.sp
                            )
                        }
                        is AiPanelState.Loading -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PulsingLiveDot(color = fin.violetAccent, active = true)
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = fin.violetAccent)
                                Text("در حال تحلیل داده‌های بازار توسط Gemini...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        is AiPanelState.Streaming -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = fin.violetAccent)
                                    Text("در حال نگارش تحلیل...", style = MaterialTheme.typography.labelSmall, color = fin.violetAccent)
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainer)
                                        .border(0.75.dp, fin.border, RoundedCornerShape(14.dp))
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = aiState.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        is AiPanelState.Ready -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .border(0.75.dp, fin.border, RoundedCornerShape(14.dp))
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = aiState.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        is AiPanelState.Error -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(fin.bearishContainer)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = aiState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = fin.bearish
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onRequestAiBriefing,
                        shape = RoundedCornerShape(14.dp),
                        enabled = marketState is MarketUiState.Ready &&
                            aiState !is AiPanelState.Loading &&
                            aiState !is AiPanelState.Streaming,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("request_ai_briefing_button")
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تولید گزارش هوشمند بازار")
                    }
                }
            }
        }

        // AI Peer Comparison Desk
        item {
            val stocks = (marketState as? MarketUiState.Ready)?.stocks.orEmpty()
            PeerComparisonAiCard(
                stocks = stocks,
                compareAiState = peerCompareAiState,
                onCompare = onCompareSymbolsAi
            )
        }
        }

        // Portfolio Risk Settings & Real Trade Journal
        if (currentDeskTab == WatchlistDeskTab.JOURNAL || currentDeskTab == WatchlistDeskTab.ALL) {
        item(contentType = "journal_card") {
            val livePrices = remember(marketState) {
                (marketState as? MarketUiState.Ready)?.stocks?.associate { it.insCode to it.lastPrice }.orEmpty()
            }
            PortfolioAndJournalCard(
                portfolioCapitalRial = portfolioCapitalRial,
                riskPerTradePct = riskPerTradePct,
                journalSummary = journalSummary,
                trades = tradeJournal,
                livePrices = livePrices,
                onUpdatePortfolioSettings = onUpdatePortfolioSettings,
                onCloseTrade = onCloseTradeJournal,
                onDeleteTrade = onDeleteTradeJournal
            )
        }
        }

        // Background Monitor & Alerts Card (Collapsible)
        if (currentDeskTab == WatchlistDeskTab.ALERTS || currentDeskTab == WatchlistDeskTab.ALL) {
        item(contentType = "alerts_card") {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, fin.border, RoundedCornerShape(20.dp))
                    .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandAlertsSection = !expandAlertsSection },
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
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(fin.yellowAccent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.NotificationsActive,
                                    contentDescription = null,
                                    tint = fin.yellowAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "رادار هشدار پس‌زمینه (${alertRules.size} قانون)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    lineHeight = 22.sp
                                )
                                Text(
                                    text = if (backgroundAlertsEnabled) "فعال در ساعات معاملات بورس" else "غیرفعال (برای تنظیم باز کنید)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 19.sp
                                )
                            }
                        }
                        Icon(
                            imageVector = if (expandAlertsSection) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = "باز و بسته کردن بخش هشدارها",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(visible = expandAlertsSection) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "ارسال اعلان پامپ، صف‌شکنی و کدبه‌کد",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = backgroundAlertsEnabled,
                                    onCheckedChange = { enable ->
                                        if (!enable) {
                                            onToggleBackgroundAlerts(false)
                                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            val granted = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (granted) {
                                                permissionDeniedNote = false
                                                onToggleBackgroundAlerts(true)
                                            } else {
                                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        } else {
                                            onToggleBackgroundAlerts(true)
                                        }
                                    },
                                    modifier = Modifier.testTag("background_alerts_switch")
                                )
                            }

                            if (permissionDeniedNote) {
                                Text(
                                    text = "دسترسی ارسال نوتیفیکیشن داده نشد. برای دریافت هشدارهای پس‌زمینه لطفاً مجوز اعلان را از تنظیمات گوشی فعال کنید.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = fin.warning
                                )
                            }

                            if (alertRules.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("قوانین فعال (${alertRules.size} نماد):", style = MaterialTheme.typography.labelMedium)
                                    alertRules.forEach { rule ->
                                        val details = buildList {
                                            add("پامپ≥${rule.minPumpScore}٪ | ارزندگی≥${rule.minSignalScore}")
                                            if (rule.targetPriceAbove > 0L) add("سقف≥${TseFormatter.price(rule.targetPriceAbove)}")
                                            if (rule.targetPriceBelow > 0L) add("کف≤${TseFormatter.price(rule.targetPriceBelow)}")
                                            if (rule.minVolumeRatio > 0.0) add("حجم≥${TseFormatter.decimal(rule.minVolumeRatio, 1)}x")
                                            if (rule.notifyOnBlockTrade) add("بلوکی")
                                        }.joinToString(" • ")
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                                .border(0.75.dp, fin.border, RoundedCornerShape(14.dp))
                                                .clickable {
                                                    editingAlertRule = rule
                                                    showAlertEditor = true
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(rule.symbol, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                                Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            IconButton(
                                                onClick = { onDeleteAlertRule(rule.insCode) },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف هشدار", tint = fin.bearish)
                                            }
                                        }
                                    }
                                }
                            }

                            FilledTonalButton(
                                onClick = {
                                    editingAlertRule = null
                                    showAlertEditor = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                enabled = allReadyStocks.isNotEmpty() || watchlistStocks.isNotEmpty(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("open_alert_editor_button")
                            ) {
                                Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("افزودن / ویرایش هشدار پیشرفته")
                            }

                            val ruleCodes = alertRules.mapTo(HashSet()) { it.insCode }
                            val addableWatchlist = watchlistStocks.filter { it.insCode !in ruleCodes }.take(3)
                            if (addableWatchlist.isNotEmpty()) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    addableWatchlist.forEach { stock ->
                                        FilterChip(
                                            selected = false,
                                            shape = RoundedCornerShape(50),
                                            onClick = { onAddAlertRule(stock.insCode, stock.symbol) },
                                            label = {
                                                Text(
                                                    text = "+ هشدار ${stock.symbol}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    lineHeight = 17.sp
                                                )
                                            }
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

        // Watchlist Section
        if (currentDeskTab == WatchlistDeskTab.PORTFOLIO_WATCH || currentDeskTab == WatchlistDeskTab.ALL) {
        item(contentType = "watchlist_header") {
            val activePortfolioName = activePortfolioId?.let { id -> portfolios.firstOrNull { it.id == id }?.name }
            Text(
                text = if (activePortfolioName != null) {
                    "دیده‌بان سبد «$activePortfolioName» (${watchlistStocks.size})"
                } else {
                    "دیده‌بان شخصی (${watchlistStocks.size})"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (watchlistStocks.isEmpty()) {
            item(contentType = "watchlist_empty") {
                Text(
                    text = "هنوز نمادی به دیده‌بان اضافه نشده یا بازار بارگذاری نشده است. با لمس آیکون ستاره کنار هر نماد، آن را به دیده‌بان اضافه کنید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            responsiveCardGrid(
                itemsList = watchlistStocks,
                columns = gridColumns,
                keySelector = { it.insCode },
                contentTypeTag = "watchlist_ticker"
            ) { stock, cardMod ->
                StockTickerCard(
                    stock = stock,
                    isWatchlisted = true,
                    onToggleWatchlist = { onToggleWatchlist(stock.insCode) },
                    onClick = { onOpenSymbol(stock) },
                    modifier = cardMod
                )
            }
        }
        }
        }
        }
        }
    }

    if (showAlertEditor) {
        val selectable = watchlistStocks.ifEmpty { allReadyStocks }
        val targetStock = editingAlertRule?.let { r -> allReadyStocks.firstOrNull { it.insCode == r.insCode } }
            ?: selectable.firstOrNull()
        AlertRuleEditorDialog(
            initialInsCode = editingAlertRule?.insCode ?: targetStock?.insCode.orEmpty(),
            initialSymbol = editingAlertRule?.symbol ?: targetStock?.symbol.orEmpty(),
            initialPrice = targetStock?.lastPrice ?: 0L,
            existingRule = editingAlertRule,
            selectableStocks = selectable,
            onDismiss = {
                showAlertEditor = false
                editingAlertRule = null
            },
            onSave = { code, sym, pump, sigScore, above, below, volRatio, blockTrade, queueBreak ->
                if (code.isNotBlank() && sym.isNotBlank()) {
                    onUpsertAlertRule(code, sym, pump, sigScore, above, below, volRatio, blockTrade, queueBreak)
                }
                showAlertEditor = false
                editingAlertRule = null
            }
        )
    }
}

