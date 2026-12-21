package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.WarningAmber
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AlertRuleEntity
import com.example.domain.PositionSizingCalculator
import com.example.domain.SignalAndRadarEngine
import com.example.domain.TechnicalIndicatorCalculator
import com.example.domain.TseCommissionCalculator
import com.example.domain.ValueDiscoveryEngine
import com.example.model.AiChatTurn
import com.example.model.InvestmentHorizon
import com.example.model.SignalType
import com.example.model.StockFullAnalysis
import com.example.model.StockSnapshot
import com.example.ui.components.AiSampleNoticeBanner
import com.example.ui.components.AnimatedPercentText
import com.example.ui.components.AnimatedPriceText
import com.example.ui.components.ConfluenceGauge
import com.example.ui.components.InteractiveCandlestickChart
import com.example.ui.components.IntradaySmartMoneyChart
import com.example.ui.components.OrderBookDepthView
import com.example.ui.components.RelativeStrengthChart
import com.example.ui.components.RsiMacdSubChart
import com.example.ui.components.SignalBadge
import com.example.ui.components.TseFormatter
import com.example.ui.components.directionalTabTransition
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.VazirmatnFamily
import com.example.ui.viewmodel.AiPanelState
import com.example.ui.viewmodel.DetailUiState
import com.example.util.ChartSnapshotSharer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SymbolDetailTab(val titleFa: String) {
    OVERVIEW_CHART("نمودار و ارزندگی"),
    TABLO_FUNDAMENTALS("تابلو و بنیادی"),
    AI_ASSISTANT("دستیار Gemini"),
    ALL("نمایش کامل")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SymbolDetailScreen(
    detailState: DetailUiState,
    watchlistCodes: Set<String>,
    symbolAiState: AiPanelState,
    symbolChatHistory: List<AiChatTurn> = emptyList(),
    portfolioCapitalRial: Long = 1_000_000_000L,
    riskPerTradePct: Double = 2.0,
    alertRules: List<AlertRuleEntity> = emptyList(),
    onBack: () -> Unit,
    onToggleWatchlist: (String) -> Unit,
    onLogTradeJournal: (StockSnapshot, Long, Long, Long, Long, String) -> Unit = { _, _, _, _, _, _ -> },
    onUpsertAlertRule: (String, String, Int, Int, Long, Long, Double, Boolean, Boolean) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onAskSymbolAi: (String?) -> Unit,
    onSendChatMessage: (String) -> Unit = {},
    onAnalyzeChartImage: (Bitmap, String?) -> Unit = { _, _ -> },
    onClearChat: () -> Unit = {},
    pinnedCodes: Set<String> = emptySet(),
    onTogglePin: (String) -> Unit = {}
) {
    BackHandler(onBack = onBack)

    val snapshot: StockSnapshot? = when (detailState) {
        is DetailUiState.Loading -> detailState.snapshot
        is DetailUiState.Ready -> detailState.analysis.snapshot
        is DetailUiState.Error -> detailState.snapshot
        DetailUiState.Closed -> null
    }
    if (snapshot == null) return

    val isWatchlisted = snapshot.insCode in watchlistCodes
    val isPinned = snapshot.insCode in pinnedCodes
    val fin = LocalFinancialColors.current
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = snapshot.symbol,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                lineHeight = 26.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            SignalBadge(snapshot.signal.signalType, snapshot.signal.score)
                        }
                        Text(
                            text = "${snapshot.name} • ${snapshot.board.titleFa}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1),
                            lineHeight = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "بازگشت",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    if (detailState is DetailUiState.Ready) {
                        IconButton(
                            onClick = {
                                ChartSnapshotSharer.shareSymbolAnalysisCard(context, detailState.analysis)
                                    .onFailure {
                                        Toast.makeText(context, "خطا در آماده‌سازی کارت تحلیل", Toast.LENGTH_SHORT).show()
                                    }
                            },
                            modifier = Modifier.testTag("detail_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = "اشتراک‌گذاری تحلیل",
                                tint = Color(0xFFE2E8F0)
                            )
                        }
                    }
                    IconButton(
                        onClick = { onTogglePin(snapshot.insCode) },
                        modifier = Modifier.testTag("detail_pin_button")
                    ) {
                        Icon(
                            imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (isPinned) "برداشتن پین" else "پین سریع",
                            tint = if (isPinned) Color(0xFF60A5FA) else Color(0xFFE2E8F0)
                        )
                    }
                    IconButton(
                        onClick = { onToggleWatchlist(snapshot.insCode) },
                        modifier = Modifier.testTag("detail_watchlist_button")
                    ) {
                        Icon(
                            imageVector = if (isWatchlisted) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "دیده‌بان",
                            tint = if (isWatchlisted) Color(0xFFFACC15) else Color(0xFFE2E8F0)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = fin.brandHeader,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                )
            )
        }
    ) { innerPadding ->
        when (detailState) {
            is DetailUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = fin.blueAccent)
                        Text("در حال محاسبه ۱۲ اندیکاتور و عمق بازار...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            is DetailUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(detailState.message, color = fin.bearish)
                }
            }
            is DetailUiState.Ready -> {
                SymbolDetailBody(
                    analysis = detailState.analysis,
                    symbolAiState = symbolAiState,
                    symbolChatHistory = symbolChatHistory,
                    portfolioCapitalRial = portfolioCapitalRial,
                    riskPerTradePct = riskPerTradePct,
                    existingAlertRule = alertRules.firstOrNull { it.insCode == detailState.analysis.snapshot.insCode },
                    onLogTradeJournal = onLogTradeJournal,
                    onUpsertAlertRule = onUpsertAlertRule,
                    onAskSymbolAi = onAskSymbolAi,
                    onSendChatMessage = onSendChatMessage,
                    onAnalyzeChartImage = onAnalyzeChartImage,
                    onClearChat = onClearChat,
                    modifier = Modifier.padding(innerPadding)
                )
            }
            DetailUiState.Closed -> Unit
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PinnedTickerStrip(snapshot: StockSnapshot) {
    val fin = LocalFinancialColors.current
    val queueLabel = when {
        snapshot.isBuyQueue -> "صف خرید"
        snapshot.isSellQueue -> "صف فروش"
        else -> "متعادل"
    }
    val queueColor = when {
        snapshot.isBuyQueue -> fin.bullish
        snapshot.isSellQueue -> fin.bearish
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val queueBg = when {
        snapshot.isBuyQueue -> fin.bullishContainer
        snapshot.isSellQueue -> fin.bearishContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "آخرین:",
                    style = MaterialTheme.typography.labelSmall,
                    lineHeight = 17.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AnimatedPriceText(
                    price = snapshot.lastPrice,
                    formattedText = TseFormatter.price(snapshot.lastPrice),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (snapshot.lastChangePct >= 0) fin.bullish else fin.bearish)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    AnimatedPercentText(
                        changePct = snapshot.lastChangePct,
                        formattedText = TseFormatter.percent(snapshot.lastChangePct),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "قدرت: ${TseFormatter.decimal(snapshot.clientFlow.buyerPowerRatio)}",
                    fontFamily = VazirmatnFamily,
                    fontSize = 11.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (snapshot.clientFlow.buyerPowerRatio >= 1.5) fin.bullish else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(queueBg)
                        .padding(horizontal = 9.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = queueLabel,
                        style = MaterialTheme.typography.labelSmall,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = queueColor
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = fin.border)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SymbolDetailBody(
    analysis: StockFullAnalysis,
    symbolAiState: AiPanelState,
    symbolChatHistory: List<AiChatTurn>,
    portfolioCapitalRial: Long,
    riskPerTradePct: Double,
    existingAlertRule: AlertRuleEntity?,
    onLogTradeJournal: (StockSnapshot, Long, Long, Long, Long, String) -> Unit,
    onUpsertAlertRule: (String, String, Int, Int, Long, Long, Double, Boolean, Boolean) -> Unit,
    onAskSymbolAi: (String?) -> Unit,
    onSendChatMessage: (String) -> Unit,
    onAnalyzeChartImage: (Bitmap, String?) -> Unit,
    onClearChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = analysis.snapshot
    val ind = analysis.indicators
    val sig = analysis.signal

    var showEma by remember { mutableStateOf(true) }
    var showEma1226 by remember { mutableStateOf(false) }
    var showSma20 by remember { mutableStateOf(false) }
    var showSupportResistance by remember { mutableStateOf(true) }
    var showBollinger by remember { mutableStateOf(true) }
    var showFibonacci by remember { mutableStateOf(true) }
    var showIchimoku by remember { mutableStateOf(false) }
    var showVolumeProfile by remember { mutableStateOf(true) }
    var showTradePlan by remember { mutableStateOf(true) }
    var showMacdSub by remember { mutableStateOf(false) }
    var chartVisibleCount by remember(analysis.candles) { mutableIntStateOf(60.coerceAtMost(analysis.candles.size.coerceAtLeast(20))) }
    var chartPanOffset by remember(analysis.candles) { mutableIntStateOf(0) }
    var chartSelectedLocalIdx by remember(analysis.candles) { mutableStateOf<Int?>(null) }
    var tradeLoggedConfirmed by remember(s.insCode) { mutableStateOf(false) }
    var showAlertEditor by remember(s.insCode) { mutableStateOf(false) }
    var alertSavedConfirmed by remember(s.insCode) { mutableStateOf(false) }
    var aiQuestion by remember { mutableStateOf("") }
    var imageDecodeError by remember { mutableStateOf<String?>(null) }

    val chartPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            imageDecodeError = null
            val bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        val source = ImageDecoder.createSource(context.contentResolver, uri)
                        ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                            decoder.isMutableRequired = false
                        }
                    } else {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            BitmapFactory.decodeStream(stream)
                        }
                    }
                }.getOrNull()
            }
            if (bitmap != null) {
                val question = aiQuestion.takeIf { it.isNotBlank() }
                aiQuestion = ""
                onAnalyzeChartImage(bitmap, question)
            } else {
                imageDecodeError = "امکان خواندن تصویر انتخاب‌شده وجود نداشت."
            }
        }
    }

    val overlays = remember(analysis.candles) {
        TechnicalIndicatorCalculator.buildChartOverlays(analysis.candles)
    }
    val fibResult = remember(analysis.candles) {
        TechnicalIndicatorCalculator.computeFibonacciLevels(analysis.candles, lookback = 60)
    }
    val divergences = remember(analysis.candles) {
        TechnicalIndicatorCalculator.detectDivergences(analysis.candles, lookback = 65)
    }
    val feeClass = remember(s.insCode, s.board, s.symbol, s.name) {
        TseCommissionCalculator.classifyStock(s)
    }
    val sizingPlan = remember(portfolioCapitalRial, riskPerTradePct, sig.entryPrice, sig.stopLoss, sig.target1, sig.target2, feeClass, ind.atr14) {
        PositionSizingCalculator.calculatePlan(
            portfolioCapitalRial = portfolioCapitalRial,
            riskPct = riskPerTradePct,
            entryPrice = sig.entryPrice,
            stopLossPrice = sig.stopLoss,
            target1Price = sig.target1,
            target2Price = sig.target2,
            feeClass = feeClass,
            atr14 = ind.atr14
        )
    }

    val valuePick = remember(analysis) {
        ValueDiscoveryEngine.evaluateSingleStock(
            stock = s,
            candles = analysis.candles,
            multiDayFlow = analysis.multiDayFlow,
            allowDisqualifiedForDetail = true
        )
    }
    val isBull = sig.signalType == SignalType.BUY || sig.signalType == SignalType.STRONG_BUY
    val signalAccent = if (isBull) fin.bullish else if (sig.signalType == SignalType.NEUTRAL) fin.warning else fin.bearish
    var activeDetailTab by remember(s.insCode) { mutableStateOf(SymbolDetailTab.OVERVIEW_CHART) }

    Column(modifier = modifier.fillMaxSize()) {
        PinnedTickerStrip(snapshot = s)
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .testTag("symbol_detail_tabs"),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(SymbolDetailTab.entries, key = { it.name }) { tab ->
                val selected = tab == activeDetailTab
                FilterChip(
                    selected = selected,
                    onClick = { activeDetailTab = tab },
                    shape = RoundedCornerShape(50),
                    label = {
                        Text(
                            text = tab.titleFa,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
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
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("detail_tab_${tab.name.lowercase()}")
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = fin.border)
        AnimatedContent(
            targetState = activeDetailTab,
            transitionSpec = {
                directionalTabTransition(
                    isForward = targetState.ordinal > initialState.ordinal,
                    isRtl = true
                )
            },
            label = "symbol_detail_tab_transition"
        ) { currentDetailTab ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Chart-First Price Header Card
            if (currentDetailTab == SymbolDetailTab.OVERVIEW_CHART || currentDetailTab == SymbolDetailTab.ALL) {
            item(contentType = "price_header") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, fin.border, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "آخرین معامله",
                                style = MaterialTheme.typography.bodySmall,
                                lineHeight = 18.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AnimatedPriceText(
                                    price = s.lastPrice,
                                    formattedText = TseFormatter.price(s.lastPrice),
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (s.lastChangePct >= 0) fin.bullish else fin.bearish)
                                        .padding(horizontal = 9.dp, vertical = 3.dp)
                                ) {
                                    AnimatedPercentText(
                                        changePct = s.lastChangePct,
                                        formattedText = TseFormatter.percent(s.lastChangePct),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                "قیمت پایانی",
                                style = MaterialTheme.typography.bodySmall,
                                lineHeight = 18.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${TseFormatter.price(s.closingPrice)} (${TseFormatter.percent(s.closingChangePct)})",
                                fontFamily = VazirmatnFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (s.closingChangePct >= 0) fin.bullish else fin.bearish
                            )
                        }
                    }

                    val rangeSpan = (s.maxPrice - s.minPrice).coerceAtLeast(1L).toFloat()
                    val pos = ((s.lastPrice - s.minPrice).toFloat() / rangeSpan).coerceIn(0f, 1f)
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "کف روز: ${TseFormatter.price(s.minPrice)}",
                                fontFamily = VazirmatnFamily,
                                fontSize = 11.sp,
                                lineHeight = 17.sp,
                                color = fin.bearish,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Start,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "حجم: ${TseFormatter.volumeShort(s.volume)}",
                                fontFamily = VazirmatnFamily,
                                fontSize = 11.sp,
                                lineHeight = 17.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "سقف روز: ${TseFormatter.price(s.maxPrice)}",
                                fontFamily = VazirmatnFamily,
                                fontSize = 11.sp,
                                lineHeight = 17.sp,
                                color = fin.bullish,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        LinearProgressIndicator(
                            progress = { pos },
                            color = fin.blueAccent,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }
            }
        }

        // Chart Controls + Candlestick Chart + RSI/MACD Sub-chart
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = showEma,
                            onClick = { showEma = !showEma },
                            shape = RoundedCornerShape(50),
                            label = { Text("EMA 9/20", style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    item {
                        FilterChip(
                            selected = showEma1226,
                            onClick = { showEma1226 = !showEma1226 },
                            shape = RoundedCornerShape(50),
                            label = { Text("EMA 12/26", style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    item {
                        FilterChip(
                            selected = showSma20,
                            onClick = { showSma20 = !showSma20 },
                            shape = RoundedCornerShape(50),
                            label = { Text("SMA 20", style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    item {
                        FilterChip(
                            selected = showSupportResistance,
                            onClick = { showSupportResistance = !showSupportResistance },
                            shape = RoundedCornerShape(50),
                            label = { Text("حمایت / مقاومت", style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    item {
                        FilterChip(
                            selected = showBollinger,
                            onClick = { showBollinger = !showBollinger },
                            shape = RoundedCornerShape(50),
                            label = { Text("Bollinger", style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    item {
                        FilterChip(
                            selected = showFibonacci,
                            onClick = { showFibonacci = !showFibonacci },
                            shape = RoundedCornerShape(50),
                            label = { Text("فیبوناچی", style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    item {
                        FilterChip(
                            selected = showIchimoku,
                            onClick = { showIchimoku = !showIchimoku },
                            shape = RoundedCornerShape(50),
                            label = { Text("ایچیموکو", style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    item {
                        FilterChip(
                            selected = showVolumeProfile,
                            onClick = { showVolumeProfile = !showVolumeProfile },
                            shape = RoundedCornerShape(50),
                            label = { Text("پروفایل حجم (POC)", style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    item {
                        FilterChip(
                            selected = showTradePlan,
                            onClick = { showTradePlan = !showTradePlan },
                            shape = RoundedCornerShape(50),
                            label = { Text("خطوط معامله", style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    item {
                        FilterChip(
                            selected = !showMacdSub,
                            onClick = { showMacdSub = false },
                            shape = RoundedCornerShape(50),
                            label = { Text("RSI (14)", style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    item {
                        FilterChip(
                            selected = showMacdSub,
                            onClick = { showMacdSub = true },
                            shape = RoundedCornerShape(50),
                            label = { Text("MACD", style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                if (analysis.candlesAdjustedCount > 0) {
                    Text(
                        text = "کندل‌ها برای ${analysis.candlesAdjustedCount} افزایش سرمایه تعدیل شده‌اند (داده پاک و دقیق)",
                        style = MaterialTheme.typography.labelSmall,
                        color = fin.bullish
                    )
                }

                InteractiveCandlestickChart(
                    candles = analysis.candles,
                    overlays = overlays,
                    showEma = showEma,
                    showEma1226 = showEma1226,
                    showSma20 = showSma20,
                    showSupportResistance = showSupportResistance,
                    indicators = ind,
                    livePrice = s.lastPrice,
                    showBollinger = showBollinger,
                    showFibonacci = showFibonacci,
                    fibResult = fibResult,
                    divergences = divergences,
                    visibleCount = chartVisibleCount,
                    windowEndOffsetFromLast = chartPanOffset,
                    selectedLocalIdx = chartSelectedLocalIdx,
                    onSelectLocalIdx = { chartSelectedLocalIdx = it },
                    onZoomChange = { chartVisibleCount = it },
                    onPanChange = { chartPanOffset = it },
                    showIchimoku = showIchimoku,
                    showVolumeProfile = showVolumeProfile,
                    volumeProfile = analysis.volumeProfile,
                    showTradePlan = showTradePlan,
                    signal = sig
                )

                RsiMacdSubChart(
                    overlays = overlays,
                    showMacd = showMacdSub,
                    visibleCount = chartVisibleCount,
                    windowEndOffsetFromLast = chartPanOffset,
                    selectedLocalIdx = chartSelectedLocalIdx,
                    onSelectLocalIdx = { chartSelectedLocalIdx = it }
                )

                analysis.relativeStrength?.let { rs ->
                    RelativeStrengthChart(rs = rs)
                }

                if (divergences.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(divergences) { div ->
                            val dColor = if (div.kind.isBullish) fin.bullish else fin.bearish
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(dColor.copy(alpha = 0.14f))
                                    .border(1.dp, dColor.copy(alpha = 0.4f), RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "${div.kind.titleFa} • ${div.indicatorLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = dColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Confluence Signal, 4-Pillar Breakdown & Trade Plan
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, fin.border, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ConfluenceGauge(
                            score = sig.score,
                            label = sig.signalType.shortFa,
                            accentColor = signalAccent,
                            sizeDp = 76.dp
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            FlowRow(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "ارزیابی ارزندگی: ${sig.signalType.titleFa} (${sig.convictionGrade})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 23.sp,
                                    color = signalAccent
                                )
                                sig.historicalWinRatePct?.let { wr ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(fin.blueAccent.copy(alpha = 0.14f))
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "برد تاریخی ${TseFormatter.decimal(wr, 0)}٪",
                                            fontSize = 10.sp,
                                            lineHeight = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = fin.blueAccent
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "نسبت ریسک به ریوارد (R:R): ${TseFormatter.decimal(sig.riskRewardRatio, 2)}",
                                style = MaterialTheme.typography.bodySmall,
                                lineHeight = 18.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            sig.regimeAdjustedNote?.let { note ->
                                Text(
                                    text = note,
                                    style = MaterialTheme.typography.bodySmall,
                                    lineHeight = 18.sp,
                                    color = fin.warning
                                )
                            }
                            if (s.lastUpdateDate.isNotBlank() || s.lastUpdateTime.isNotBlank()) {
                                Text(
                                    text = "آخرین بروزرسانی TSETMC: ${s.lastUpdateDate} ${s.lastUpdateTime}",
                                    style = MaterialTheme.typography.bodySmall,
                                    lineHeight = 18.sp,
                                    color = fin.blueAccent
                                )
                            }
                        }
                    }

                    if (s.isFakeOrderBookSuspected) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(fin.bearishContainer)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "هشدار عمق سفارش: دیوار خرید/فروش ناپایدار در لحظات اخیر محو شده (احتمال اردر فیک).",
                                style = MaterialTheme.typography.bodySmall,
                                lineHeight = 18.sp,
                                color = fin.bearish,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // 4-Pillar Score Bars
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PillarScoreBar("تکنیکال", sig.technicalScore, fin.blueAccent, Modifier.weight(1f))
                        PillarScoreBar("پول هوشمند", sig.smartMoneyScore, fin.bullish, Modifier.weight(1f))
                        PillarScoreBar("جهش حجم", sig.volumeSurgeScore, fin.warning, Modifier.weight(1f))
                        PillarScoreBar("بنیادی", sig.fundamentalScore, fin.indigoAccent, Modifier.weight(1f))
                    }

                    // Multi-Horizon Value Suitability (Short / Medium / Long-Term)
                    if (valuePick != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(1.dp, fin.border, RoundedCornerShape(14.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "تناسب ارزندگی در ۳ افق سرمایه‌گذاری",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 18.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                InvestmentHorizon.entries.forEach { h ->
                                    val fit = valuePick.horizonScores[h]
                                    val fitScore = fit?.score ?: 0
                                    val fitOk = fit?.isEligible == true
                                    val fitColor = if (fitOk) fin.bullish else fin.warning
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                            .border(1.dp, if (fitOk) fitColor.copy(alpha = 0.45f) else fin.border, RoundedCornerShape(12.dp))
                                            .padding(horizontal = 6.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = h.titleFa,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = 16.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${TseFormatter.toPersianDigits(fitScore.toString())}/۱۰۰",
                                            fontFamily = VazirmatnFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp,
                                            lineHeight = 17.sp,
                                            color = fitColor
                                        )
                                        Text(
                                            text = if (fitOk) "مستعد (+${TseFormatter.decimal(fit?.expectedUpsidePct ?: 0.0, 0)}٪)" else "نامنطبق",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            lineHeight = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = if (fitOk) fitColor else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            valuePick.horizonScores.values.firstOrNull { !it.isEligible && !it.disqualifierReason.isNullOrBlank() }?.let { noteFit ->
                                Text(
                                    text = "${noteFit.horizon.titleFa}: ${noteFit.disqualifierReason}",
                                    style = MaterialTheme.typography.labelSmall,
                                    lineHeight = 17.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(1.dp, fin.border, RoundedCornerShape(14.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DetailMetric("ورود تعادلی", TseFormatter.price(sig.entryPrice), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                        DetailMetric("حمایت ریسک", TseFormatter.price(sig.stopLoss), fin.bearish, Modifier.weight(1f))
                        DetailMetric("هدف برآوردی ۱", TseFormatter.price(sig.target1), fin.bullish, Modifier.weight(1f))
                        DetailMetric("سقف هدف ۲", TseFormatter.price(sig.target2), fin.blueAccent, Modifier.weight(1f))
                    }

                    val displayReasons = valuePick?.whyValuableReasons?.takeIf { it.isNotEmpty() } ?: sig.reasons
                    displayReasons.forEach { reason ->
                        Text("• $reason", style = MaterialTheme.typography.bodySmall, lineHeight = 19.sp)
                    }
                    valuePick?.catalystNotes?.forEach { cat ->
                        Text("• محرک: $cat", style = MaterialTheme.typography.bodySmall, lineHeight = 19.sp, color = fin.blueAccent)
                    }
                    valuePick?.riskWarnings?.forEach { warn ->
                        Text("• ریسک: $warn", style = MaterialTheme.typography.bodySmall, lineHeight = 19.sp, color = fin.warning)
                    }

                    // Position Sizing & 1-Tap Trade Journal Logging
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(fin.blueSurface)
                            .border(1.dp, fin.blueBorder, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "مدیریت سرمایه هوشمند (ریسک ${TseFormatter.decimal(sizingPlan.riskPct, 1)}٪ از پرتفوی)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 18.sp,
                            color = fin.blueAccent
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DetailMetric("تعداد پیشنهادی", "${TseFormatter.price(sizingPlan.recommendedShares)} سهم", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                            DetailMetric("ارزش پله", TseFormatter.marketValueCompact(sizingPlan.positionValueRial), fin.blueAccent, Modifier.weight(1f))
                            DetailMetric("وزن پرتفوی", "${TseFormatter.decimal(sizingPlan.positionWeightPct, 1)}٪", fin.warning, Modifier.weight(1f))
                            DetailMetric("سود خالص T1", TseFormatter.marketValueCompact(sizingPlan.expectedProfitT1Rial), fin.bullish, Modifier.weight(1f))
                        }
                        if (sizingPlan.atrTrailingStopPrice > 0L) {
                            Text(
                                text = "حمایت متحرک (ATR Trailing): ${TseFormatter.price(sizingPlan.atrTrailingStopPrice)} ریال  •  خروج پله ۱ (۵۰٪): ${TseFormatter.price(sizingPlan.partialExitSharesT1)} سهم در T1  •  پله ۲ (تریلینگ): ${TseFormatter.price(sizingPlan.remainingSharesT2)} سهم تا T2",
                                style = MaterialTheme.typography.labelSmall,
                                lineHeight = 18.sp,
                                color = fin.blueAccent
                            )
                        }
                        Text(
                            text = "${sizingPlan.feeLabelFa} • قیمت سر‌به‌سر فروش: ${TseFormatter.price(sizingPlan.breakEvenSellPrice)} ریال",
                            style = MaterialTheme.typography.labelSmall,
                            lineHeight = 17.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                onLogTradeJournal(
                                    s,
                                    sizingPlan.recommendedShares,
                                    sig.entryPrice,
                                    sig.stopLoss,
                                    sig.target1,
                                    "بررسی بر اساس ارزندگی ${sig.score} (${sig.convictionGrade})"
                                )
                                tradeLoggedConfirmed = true
                            },
                            enabled = sizingPlan.recommendedShares > 0L && !tradeLoggedConfirmed,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("log_trade_journal_button")
                        ) {
                            Icon(Icons.Outlined.BookmarkAdded, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (tradeLoggedConfirmed) "در ژورنال معاملات ثبت شد ✓"
                                else "ثبت معامله پیشنهادی در ژورنال"
                            )
                        }
                        OutlinedButton(
                            onClick = { showAlertEditor = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("detail_alert_rule_button")
                        ) {
                            Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (alertSavedConfirmed || existingAlertRule != null) {
                                    "ویرایش هشدار قیمتی و بلوک (${s.symbol})"
                                } else {
                                    "تنظیم هشدار قیمتی، حجم و بلوک"
                                }
                            )
                        }
                    }
                }
            }
        }
        }

        // ETF NAV Bubble Arbitrage Card (shown automatically for ETFs)
        if ((currentDetailTab == SymbolDetailTab.TABLO_FUNDAMENTALS || currentDetailTab == SymbolDetailTab.ALL) &&
            s.etfCancelNav != null && s.etfNavBubblePct != null
        ) {
            item {
                val bubble = s.etfNavBubblePct
                val isDiscount = bubble <= -0.8
                val isBubble = bubble >= 1.5
                val navColor = if (isDiscount) fin.bullish else if (isBubble) fin.bearish else fin.blueAccent
                val statusLabel = when {
                    bubble <= -1.5 -> "آربیتراژ جذاب (معامله پایین‌تر از ارزش ذاتی)"
                    bubble >= 2.0 -> "هشدار حباب قیمتی نسبت به NAV ابطال"
                    else -> "نزدیک به ارزش ذاتی (تعادل NAV)"
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, fin.border, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ارزش ذاتی و حباب صندوق (ETF NAV)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(navColor)
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = if (bubble >= 0) "حباب +${TseFormatter.decimal(bubble, 2)}٪" else "تخفیف ${TseFormatter.decimal(bubble, 2)}٪",
                                    fontFamily = VazirmatnFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DetailMetric("قیمت تابلو", TseFormatter.price(s.lastPrice), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                            DetailMetric("NAV ابطال", TseFormatter.price(s.etfCancelNav), fin.blueAccent, Modifier.weight(1f))
                            DetailMetric("اختلاف", "${TseFormatter.price(s.lastPrice - s.etfCancelNav)} ریال", navColor, Modifier.weight(1f))
                        }
                        Text(statusLabel, style = MaterialTheme.typography.bodySmall, color = navColor)
                    }
                }
            }
        }

        // Historical Walk-Forward Backtest Card
        if (currentDetailTab == SymbolDetailTab.TABLO_FUNDAMENTALS || currentDetailTab == SymbolDetailTab.ALL) {
        analysis.backtest?.let { bt ->
            item {
                BacktestPerformanceCard(backtest = bt)
            }
        }

        // Fundamental Valuation Card
        item {
            val fund = analysis.fundamentals
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, fin.border, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "تحلیل بنیادی و ارزش‌گذاری",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 22.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = fund.valuationLabel,
                            style = MaterialTheme.typography.labelMedium,
                            lineHeight = 18.sp,
                            color = if (sig.fundamentalScore >= 55) fin.bullish else if (sig.fundamentalScore <= 42) fin.bearish else fin.warning
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DetailMetric(
                            "EPS",
                            fund.eps?.let { TseFormatter.decimal(it, 0) } ?: "--",
                            if ((fund.eps ?: 0.0) > 0) fin.bullish else fin.bearish,
                            Modifier.weight(1f)
                        )
                        DetailMetric(
                            "P/E سهم",
                            fund.pe?.let { TseFormatter.decimal(it, 1) } ?: "--",
                            fin.blueAccent,
                            Modifier.weight(1f)
                        )
                        DetailMetric(
                            "P/E گروه",
                            fund.sectorPe?.let { TseFormatter.decimal(it, 1) } ?: "--",
                            MaterialTheme.colorScheme.onSurface,
                            Modifier.weight(1f)
                        )
                        DetailMetric(
                            "ارزش بازار",
                            if (fund.marketCapRial > 0L) TseFormatter.marketValueCompact(fund.marketCapRial) else "--",
                            fin.warning,
                            Modifier.weight(1f)
                        )
                    }

                    // Macro Beta & Dividend / Codal Assembly summary
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(fin.blueAccent.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "حساسیت کلان: ${s.macroBetaKind.titleFa}",
                                style = MaterialTheme.typography.labelSmall,
                                color = fin.blueAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        analysis.dividendSummary?.estimatedDpsYieldPct?.let { yieldPct ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(fin.bullishContainer)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "بازده نقدی DPS ~${TseFormatter.decimal(yieldPct, 1)}٪",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fin.bullish,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    s.macroAlignmentNote?.let { note ->
                        Text(text = note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    analysis.dividendSummary?.highlightLabelFa?.let { hl ->
                        Text(
                            text = hl,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (analysis.dividendSummary.hasHaltOrMaterialWarning) fin.warning else fin.bullish,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Theoretical Reopening Calculator after Dividend / Capital Increase
        item {
            CorporateActionReopenCard(defaultPreClosePrice = s.closingPrice)
        }

        // Pump & Dump Early Warning Card
        if ((currentDetailTab == SymbolDetailTab.OVERVIEW_CHART || currentDetailTab == SymbolDetailTab.ALL) &&
            (analysis.pumpAlert != null || analysis.dumpAlert != null)
        ) {
            item {
                val pump = analysis.pumpAlert
                val dump = analysis.dumpAlert
                val isPump = pump != null && (dump == null || pump.probabilityScore >= dump.probabilityScore)
                val alert = if (isPump) pump!! else dump!!
                val accent = if (isPump) fin.blueAccent else fin.bearish

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isPump) Icons.Outlined.Bolt else Icons.Outlined.WarningAmber,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "${alert.alertType.titleFa} (${alert.probabilityScore}٪)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        }
                        alert.triggers.forEach { t ->
                            Text("• $t", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        }

        // Smart Money (Haghighi / Hoghooghi) Card
        if (currentDetailTab == SymbolDetailTab.TABLO_FUNDAMENTALS || currentDetailTab == SymbolDetailTab.ALL) {
        item {
            val flow = s.clientFlow
            val netTomans = flow.netIndividualMoneyRial / 10_000_000.0
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, fin.border, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("جریان پول هوشمند (حقیقی و حقوقی)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DetailMetric("قدرت خریدار", TseFormatter.decimal(flow.buyerPowerRatio), if (flow.buyerPowerRatio >= 1.5) fin.bullish else fin.bearish, Modifier.weight(1f))
                        DetailMetric("خالص حقیقی", SignalAndRadarEngine.formatTomansShort(netTomans), if (netTomans >= 0) fin.bullish else fin.bearish, Modifier.weight(1f))
                        DetailMetric("خرید حقوقی", "${TseFormatter.decimal(flow.institutionalBuySharePct, 0)}٪", fin.blueAccent, Modifier.weight(1f))
                        DetailMetric("فروش حقوقی", "${TseFormatter.decimal(flow.institutionalSellSharePct, 0)}٪", fin.warning, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("خریدار حقیقی: ${flow.buyIndividualCount} نفر", style = MaterialTheme.typography.bodySmall, color = fin.bullish)
                        Text("فروشنده حقیقی: ${flow.sellIndividualCount} نفر", style = MaterialTheme.typography.bodySmall, color = fin.bearish)
                    }
                    IntradaySmartMoneyChart(points = analysis.intradayFlowSeries)
                }
            }
        }

        // Multi-Day Smart Money Trend Card
        analysis.multiDayFlow?.let { mdf ->
            item {
                MultiDaySmartMoneyCard(summary = mdf)
            }
        }

        // Codal & Supervisor Announcements Timeline
        item {
            CodalNoticesCard(notices = analysis.codalNotices)
        }

        // Order Book 5-Level Depth
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("تابلوی سفارشات و عمق ۵ ردیف بازار", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OrderBookDepthView(levels = s.orderBook)
            }
        }

        // 12 Technical Indicators & Pivot Matrix
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, fin.border, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("ماتریس کامل اندیکاتورها و سطوح پیوت", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DetailMetric("RSI (14)", TseFormatter.decimal(ind.rsi14, 1), fin.blueAccent, Modifier.weight(1f))
                        DetailMetric("MFI (14)", TseFormatter.decimal(ind.mfi14, 1), fin.blueAccent, Modifier.weight(1f))
                        DetailMetric("ADX (14)", TseFormatter.decimal(ind.adx14, 1), fin.yellowAccent, Modifier.weight(1f))
                        DetailMetric("Stoch %K", TseFormatter.decimal(ind.stochK, 1), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DetailMetric("EMA 9", TseFormatter.price(ind.ema9), fin.blueAccent, Modifier.weight(1f))
                        DetailMetric("EMA 20", TseFormatter.price(ind.ema20), fin.violetAccent, Modifier.weight(1f))
                        DetailMetric("BB Squeeze", "${TseFormatter.decimal(ind.bollingerBandwidthPct, 1)}٪", fin.yellowAccent, Modifier.weight(1f))
                        DetailMetric("Vol/Avg20", "${TseFormatter.decimal(ind.volumeRatio20, 1)}x", fin.bullish, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DetailMetric("حمایت S2", TseFormatter.price(ind.support2), fin.bearish, Modifier.weight(1f))
                        DetailMetric("حمایت S1", TseFormatter.price(ind.support1), fin.bearish, Modifier.weight(1f))
                        DetailMetric("مقاومت R1", TseFormatter.price(ind.resistance1), fin.bullish, Modifier.weight(1f))
                        DetailMetric("مقاومت R2", TseFormatter.price(ind.resistance2), fin.bullish, Modifier.weight(1f))
                    }
                }
            }
        }
        }

        // Multi-Turn Symbol AI Analyst & Multimodal Chart Reader
        if (currentDetailTab == SymbolDetailTab.AI_ASSISTANT || currentDetailTab == SymbolDetailTab.ALL) {
        item(contentType = "symbol_ai_chat") {
            val isAiBusy = symbolAiState is AiPanelState.Loading || symbolAiState is AiPanelState.Streaming
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, fin.border, RoundedCornerShape(20.dp))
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
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(fin.blueAccent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = fin.blueAccent, modifier = Modifier.size(18.dp))
                            }
                            Text("دستیار و چت هوشمند نماد ${s.symbol}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        if (symbolChatHistory.isNotEmpty()) {
                            IconButton(
                                onClick = onClearChat,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Outlined.DeleteSweep, contentDescription = "پاک کردن گفتگو", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (symbolAiState is AiPanelState.Ready && symbolAiState.isSamplePlaceholder) {
                        AiSampleNoticeBanner()
                    }
                    if (imageDecodeError != null) {
                        Text(imageDecodeError!!, style = MaterialTheme.typography.bodySmall, color = fin.bearish)
                    }

                    // Quick Prompt Chips
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val quickPrompts = listOf(
                            "ارزیابی ریسک، حد ضرر و نسبت R:R",
                            "تحلیل کدبه‌کد و جریان پول حقیقی",
                            "سناریوی صعودی و نزولی کوتاه‌مدت"
                        )
                        items(quickPrompts) { prompt ->
                            SuggestionChip(
                                onClick = {
                                    if (!isAiBusy) onSendChatMessage(prompt)
                                },
                                shape = RoundedCornerShape(50),
                                label = { Text(prompt, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    // Conversation History Bubbles
                    if (symbolChatHistory.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            symbolChatHistory.forEach { turn ->
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = if (turn.isUser) Alignment.CenterStart else Alignment.CenterEnd
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth(0.92f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(
                                                if (turn.isUser) fin.blueSurface
                                                else MaterialTheme.colorScheme.surfaceContainer
                                            )
                                            .border(1.dp, fin.border, RoundedCornerShape(16.dp))
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = if (turn.isUser) {
                                                if (turn.hasImage) "شما • تحلیل تصویر نمودار" else "شما"
                                            } else "Gemini تحلیلگر",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (turn.isUser) fin.blueAccent else fin.bullish
                                        )
                                        Text(text = turn.text, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }

                    when (symbolAiState) {
                        is AiPanelState.Idle -> Unit
                        is AiPanelState.Loading -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = fin.blueAccent, strokeWidth = 2.dp)
                                Text("در حال پردازش و نگارش پاسخ توسط Gemini...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        is AiPanelState.Streaming -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .border(1.dp, fin.border, RoundedCornerShape(14.dp))
                                    .padding(12.dp)
                            ) {
                                Text(symbolAiState.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        is AiPanelState.Ready -> Unit
                        is AiPanelState.Error -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(fin.bearishContainer)
                                    .padding(12.dp)
                            ) {
                                Text(symbolAiState.message, style = MaterialTheme.typography.bodySmall, color = fin.bearish)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = aiQuestion,
                            onValueChange = { aiQuestion = it },
                            placeholder = { Text("پرسش تکمیلی درباره ${s.symbol}...", style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val text = aiQuestion.trim()
                                if (text.isNotEmpty() && !isAiBusy) {
                                    aiQuestion = ""
                                    onSendChatMessage(text)
                                }
                            },
                            enabled = aiQuestion.isNotBlank() && !isAiBusy,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("symbol_ai_send_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "ارسال پرسش", tint = fin.blueAccent)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val q = aiQuestion.trim().takeIf { it.isNotEmpty() }
                                if (q != null) {
                                    aiQuestion = ""
                                    onSendChatMessage(q)
                                } else {
                                    onAskSymbolAi(null)
                                }
                            },
                            enabled = !isAiBusy,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("symbol_ai_button")
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "تحلیل جامع",
                                maxLines = 2,
                                lineHeight = 18.sp,
                                textAlign = TextAlign.Center,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                chartPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isAiBusy,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("symbol_chart_image_ai_button")
                        ) {
                            Icon(Icons.Outlined.ImageSearch, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "تحلیل تصویر چارت",
                                maxLines = 2,
                                lineHeight = 18.sp,
                                textAlign = TextAlign.Center,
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

    if (showAlertEditor) {
        AlertRuleEditorDialog(
            initialInsCode = s.insCode,
            initialSymbol = s.symbol,
            initialPrice = s.lastPrice,
            existingRule = existingAlertRule,
            onDismiss = { showAlertEditor = false },
            onSave = { code, sym, pump, sigScore, above, below, volRatio, blockTrade, queueBreak ->
                onUpsertAlertRule(code, sym, pump, sigScore, above, below, volRatio, blockTrade, queueBreak)
                alertSavedConfirmed = true
                showAlertEditor = false
            }
        )
    }
}

@Composable
private fun PillarScoreBar(label: String, score: Int, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f))
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 10.sp,
            lineHeight = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            TseFormatter.toPersianDigits(score.toString()),
            fontFamily = VazirmatnFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = color
        )
        Spacer(Modifier.height(2.dp))
        LinearProgressIndicator(
            progress = { (score.coerceIn(0, 100) / 100f) },
            color = color,
            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(99.dp))
        )
    }
}

@Composable
private fun DetailMetric(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 10.sp,
            lineHeight = 15.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            TseFormatter.toPersianDigits(value),
            fontFamily = VazirmatnFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            color = color
        )
    }
}
