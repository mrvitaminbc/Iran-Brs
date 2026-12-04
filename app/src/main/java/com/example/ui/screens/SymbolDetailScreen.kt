package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.mutableIntStateOf
import com.example.domain.PositionSizingCalculator
import com.example.domain.SignalAndRadarEngine
import com.example.domain.TechnicalIndicatorCalculator
import com.example.model.SignalType
import com.example.model.StockFullAnalysis
import com.example.model.StockSnapshot
import com.example.ui.components.AiSampleNoticeBanner
import com.example.ui.components.ConfluenceGauge
import com.example.ui.components.InteractiveCandlestickChart
import com.example.ui.components.OrderBookDepthView
import com.example.ui.components.RsiMacdSubChart
import com.example.ui.components.SignalBadge
import com.example.ui.components.TseFormatter
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.viewmodel.AiPanelState
import com.example.ui.viewmodel.DetailUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SymbolDetailScreen(
    detailState: DetailUiState,
    watchlistCodes: Set<String>,
    symbolAiState: AiPanelState,
    portfolioCapitalRial: Long = 1_000_000_000L,
    riskPerTradePct: Double = 2.0,
    onBack: () -> Unit,
    onToggleWatchlist: (String) -> Unit,
    onLogTradeJournal: (StockSnapshot, Long, Long, Long, Long, String) -> Unit = { _, _, _, _, _, _ -> },
    onAskSymbolAi: (String?) -> Unit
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
    val fin = LocalFinancialColors.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(snapshot.symbol, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            SignalBadge(snapshot.signal.signalType, snapshot.signal.score)
                        }
                        Text(
                            text = "${snapshot.name} • ${snapshot.board.titleFa}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onToggleWatchlist(snapshot.insCode) },
                        modifier = Modifier.testTag("detail_watchlist_button")
                    ) {
                        Icon(
                            imageVector = if (isWatchlisted) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "دیده‌بان",
                            tint = if (isWatchlisted) fin.warning else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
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
                        CircularProgressIndicator(color = ElectricCyan)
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
                    portfolioCapitalRial = portfolioCapitalRial,
                    riskPerTradePct = riskPerTradePct,
                    onLogTradeJournal = onLogTradeJournal,
                    onAskSymbolAi = onAskSymbolAi,
                    modifier = Modifier.padding(innerPadding)
                )
            }
            DetailUiState.Closed -> Unit
        }
    }
}

@Composable
private fun SymbolDetailBody(
    analysis: StockFullAnalysis,
    symbolAiState: AiPanelState,
    portfolioCapitalRial: Long,
    riskPerTradePct: Double,
    onLogTradeJournal: (StockSnapshot, Long, Long, Long, Long, String) -> Unit,
    onAskSymbolAi: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val s = analysis.snapshot
    val ind = analysis.indicators
    val sig = analysis.signal

    var showEma by remember { mutableStateOf(true) }
    var showBollinger by remember { mutableStateOf(true) }
    var showFibonacci by remember { mutableStateOf(true) }
    var showMacdSub by remember { mutableStateOf(false) }
    var chartVisibleCount by remember(analysis.candles) { mutableIntStateOf(60.coerceAtMost(analysis.candles.size.coerceAtLeast(20))) }
    var chartPanOffset by remember(analysis.candles) { mutableIntStateOf(0) }
    var tradeLoggedConfirmed by remember(s.insCode) { mutableStateOf(false) }
    var aiQuestion by remember { mutableStateOf("") }

    val overlays = remember(analysis.candles) {
        TechnicalIndicatorCalculator.buildChartOverlays(analysis.candles)
    }
    val fibResult = remember(analysis.candles) {
        TechnicalIndicatorCalculator.computeFibonacciLevels(analysis.candles, lookback = 60)
    }
    val divergences = remember(analysis.candles) {
        TechnicalIndicatorCalculator.detectDivergences(analysis.candles, lookback = 65)
    }
    val sizingPlan = remember(portfolioCapitalRial, riskPerTradePct, sig.entryPrice, sig.stopLoss, sig.target1, sig.target2) {
        PositionSizingCalculator.calculatePlan(
            portfolioCapitalRial = portfolioCapitalRial,
            riskPct = riskPerTradePct,
            entryPrice = sig.entryPrice,
            stopLossPrice = sig.stopLoss,
            target1Price = sig.target1,
            target2Price = sig.target2
        )
    }

    val isBull = sig.signalType == SignalType.BUY || sig.signalType == SignalType.STRONG_BUY
    val signalAccent = if (isBull) fin.bullish else if (sig.signalType == SignalType.NEUTRAL) fin.warning else fin.bearish

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Price Header Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, fin.border, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("آخرین معامله", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = TseFormatter.price(s.lastPrice),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp
                                )
                                Text(
                                    text = TseFormatter.percent(s.lastChangePct),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = if (s.lastChangePct >= 0) fin.bullish else fin.bearish
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("قیمت پایانی", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${TseFormatter.price(s.closingPrice)} (${TseFormatter.percent(s.closingChangePct)})",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = if (s.closingChangePct >= 0) fin.bullish else fin.bearish
                            )
                        }
                    }

                    val rangeSpan = (s.maxPrice - s.minPrice).coerceAtLeast(1L).toFloat()
                    val pos = ((s.lastPrice - s.minPrice).toFloat() / rangeSpan).coerceIn(0f, 1f)
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("کف روز: ${TseFormatter.price(s.minPrice)}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = fin.bearish)
                            Text("حجم: ${TseFormatter.volumeShort(s.volume)}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("سقف روز: ${TseFormatter.price(s.maxPrice)}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = fin.bullish)
                        }
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { pos },
                            color = ElectricCyan,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(99.dp))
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
                            label = { Text("EMA 9/20", style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = showBollinger,
                            onClick = { showBollinger = !showBollinger },
                            label = { Text("Bollinger", style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = showFibonacci,
                            onClick = { showFibonacci = !showFibonacci },
                            label = { Text("فیبوناچی", style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = !showMacdSub,
                            onClick = { showMacdSub = false },
                            label = { Text("RSI (14)", style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = showMacdSub,
                            onClick = { showMacdSub = true },
                            label = { Text("MACD", style = MaterialTheme.typography.labelMedium) }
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
                    showBollinger = showBollinger,
                    showFibonacci = showFibonacci,
                    fibResult = fibResult,
                    divergences = divergences,
                    visibleCount = chartVisibleCount,
                    windowEndOffsetFromLast = chartPanOffset,
                    onZoomChange = { chartVisibleCount = it },
                    onPanChange = { chartPanOffset = it }
                )

                RsiMacdSubChart(
                    overlays = overlays,
                    showMacd = showMacdSub,
                    visibleCount = chartVisibleCount,
                    windowEndOffsetFromLast = chartPanOffset
                )

                if (divergences.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(divergences) { div ->
                            val dColor = if (div.kind.isBullish) fin.bullish else fin.bearish
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(dColor.copy(alpha = 0.14f))
                                    .border(1.dp, dColor.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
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
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, signalAccent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ConfluenceGauge(
                            score = sig.score,
                            label = sig.signalType.shortFa,
                            accentColor = signalAccent,
                            sizeDp = 76.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "برآیند سیگنال: ${sig.signalType.titleFa}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = signalAccent
                            )
                            Text(
                                text = "نسبت ریسک به ریوارد (R:R): ${TseFormatter.decimal(sig.riskRewardRatio, 2)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (s.lastUpdateDate.isNotBlank() || s.lastUpdateTime.isNotBlank()) {
                                Text(
                                    text = "آخرین بروزرسانی TSETMC: ${s.lastUpdateDate} ${s.lastUpdateTime}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElectricCyan
                                )
                            }
                        }
                    }

                    // 4-Pillar Score Bars
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PillarScoreBar("تکنیکال", sig.technicalScore, ElectricCyan, Modifier.weight(1f))
                        PillarScoreBar("پول هوشمند", sig.smartMoneyScore, fin.bullish, Modifier.weight(1f))
                        PillarScoreBar("جهش حجم", sig.volumeSurgeScore, fin.warning, Modifier.weight(1f))
                        PillarScoreBar("بنیادی", sig.fundamentalScore, Color(0xFFA855F7), Modifier.weight(1f))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        DetailMetric("ورود", TseFormatter.price(sig.entryPrice), MaterialTheme.colorScheme.onSurface)
                        DetailMetric("حد ضرر", TseFormatter.price(sig.stopLoss), fin.bearish)
                        DetailMetric("هدف ۱", TseFormatter.price(sig.target1), fin.bullish)
                        DetailMetric("هدف ۲", TseFormatter.price(sig.target2), ElectricCyan)
                    }

                    sig.reasons.forEach { reason ->
                        Text("• $reason", style = MaterialTheme.typography.bodySmall)
                    }

                    // Position Sizing & 1-Tap Trade Journal Logging
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ElectricCyan.copy(alpha = 0.08f))
                            .border(1.dp, ElectricCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "مدیریت سرمایه هوشمند (ریسک ${TseFormatter.decimal(sizingPlan.riskPct, 1)}٪ از پرتفوی)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = ElectricCyan
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            DetailMetric("تعداد پیشنهادی", "${TseFormatter.price(sizingPlan.recommendedShares)} سهم", MaterialTheme.colorScheme.onSurface)
                            DetailMetric("ارزش پله", TseFormatter.marketValueCompact(sizingPlan.positionValueRial), ElectricCyan)
                            DetailMetric("وزن پرتفوی", "${TseFormatter.decimal(sizingPlan.positionWeightPct, 1)}٪", fin.warning)
                            DetailMetric("سود هدف ۱", TseFormatter.marketValueCompact(sizingPlan.expectedProfitT1Rial), fin.bullish)
                        }
                        OutlinedButton(
                            onClick = {
                                onLogTradeJournal(
                                    s,
                                    sizingPlan.recommendedShares,
                                    sig.entryPrice,
                                    sig.stopLoss,
                                    sig.target1,
                                    "ورود بر اساس امتیاز ${sig.score} (${sig.convictionGrade})"
                                )
                                tradeLoggedConfirmed = true
                            },
                            enabled = sizingPlan.recommendedShares > 0L && !tradeLoggedConfirmed,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("log_trade_journal_button")
                        ) {
                            Icon(Icons.Outlined.BookmarkAdded, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (tradeLoggedConfirmed) "در ژورنال معاملات ثبت شد ✓"
                                else "ثبت معامله پیشنهادی در ژورنال"
                            )
                        }
                    }
                }
            }
        }

        // ETF NAV Bubble Arbitrage Card (shown automatically for ETFs)
        if (s.etfCancelNav != null && s.etfNavBubblePct != null) {
            item {
                val bubble = s.etfNavBubblePct
                val isDiscount = bubble <= -0.8
                val isBubble = bubble >= 1.5
                val navColor = if (isDiscount) fin.bullish else if (isBubble) fin.bearish else ElectricCyan
                val statusLabel = when {
                    bubble <= -1.5 -> "آربیتراژ جذاب (معامله پایین‌تر از ارزش ذاتی)"
                    bubble >= 2.0 -> "هشدار حباب قیمتی نسبت به NAV ابطال"
                    else -> "نزدیک به ارزش ذاتی (تعادل NAV)"
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = navColor.copy(alpha = 0.08f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, navColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ارزش ذاتی و حباب صندوق (ETF NAV)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (bubble >= 0) "حباب +${TseFormatter.decimal(bubble, 2)}٪" else "تخفیف ${TseFormatter.decimal(bubble, 2)}٪",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = navColor
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            DetailMetric("قیمت تابلو", TseFormatter.price(s.lastPrice), MaterialTheme.colorScheme.onSurface)
                            DetailMetric("NAV ابطال", TseFormatter.price(s.etfCancelNav), ElectricCyan)
                            DetailMetric("اختلاف", "${TseFormatter.price(s.lastPrice - s.etfCancelNav)} ریال", navColor)
                        }
                        Text(statusLabel, style = MaterialTheme.typography.bodySmall, color = navColor)
                    }
                }
            }
        }

        // Historical Walk-Forward Backtest Card
        analysis.backtest?.let { bt ->
            item {
                BacktestPerformanceCard(backtest = bt)
            }
        }

        // Fundamental Valuation Card
        item {
            val fund = analysis.fundamentals
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, fin.border, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("تحلیل بنیادی و ارزش‌گذاری", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = fund.valuationLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (sig.fundamentalScore >= 55) fin.bullish else if (sig.fundamentalScore <= 42) fin.bearish else fin.warning
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DetailMetric(
                            "EPS",
                            fund.eps?.let { TseFormatter.decimal(it, 0) } ?: "--",
                            if ((fund.eps ?: 0.0) > 0) fin.bullish else fin.bearish
                        )
                        DetailMetric(
                            "P/E سهم",
                            fund.pe?.let { TseFormatter.decimal(it, 1) } ?: "--",
                            ElectricCyan
                        )
                        DetailMetric(
                            "P/E گروه",
                            fund.sectorPe?.let { TseFormatter.decimal(it, 1) } ?: "--",
                            MaterialTheme.colorScheme.onSurface
                        )
                        DetailMetric(
                            "ارزش بازار",
                            if (fund.marketCapRial > 0L) TseFormatter.marketValueCompact(fund.marketCapRial) else "--",
                            fin.warning
                        )
                    }
                }
            }
        }

        // Pump & Dump Early Warning Card
        if (analysis.pumpAlert != null || analysis.dumpAlert != null) {
            item {
                val pump = analysis.pumpAlert
                val dump = analysis.dumpAlert
                val isPump = pump != null && (dump == null || pump.probabilityScore >= dump.probabilityScore)
                val alert = if (isPump) pump!! else dump!!
                val accent = if (isPump) ElectricCyan else fin.bearish

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = accent.copy(alpha = 0.08f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = if (isPump) Icons.Outlined.Bolt else Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = accent
                            )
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

        // Smart Money (Haghighi / Hoghooghi) Card
        item {
            val flow = s.clientFlow
            val netTomans = flow.netIndividualMoneyRial / 10_000_000.0
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, fin.border, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("جریان پول هوشمند (حقیقی و حقوقی)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DetailMetric("قدرت خریدار", TseFormatter.decimal(flow.buyerPowerRatio), if (flow.buyerPowerRatio >= 1.5) fin.bullish else fin.bearish)
                        DetailMetric("خالص حقیقی", SignalAndRadarEngine.formatTomansShort(netTomans), if (netTomans >= 0) fin.bullish else fin.bearish)
                        DetailMetric("خرید حقوقی", "${TseFormatter.decimal(flow.institutionalBuySharePct, 0)}٪", ElectricCyan)
                        DetailMetric("فروش حقوقی", "${TseFormatter.decimal(flow.institutionalSellSharePct, 0)}٪", fin.warning)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("خریدار حقیقی: ${flow.buyIndividualCount} نفر", style = MaterialTheme.typography.bodySmall, color = fin.bullish)
                        Text("فروشنده حقیقی: ${flow.sellIndividualCount} نفر", style = MaterialTheme.typography.bodySmall, color = fin.bearish)
                    }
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
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, fin.border, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("ماتریس کامل اندیکاتورها و سطوح پیوت", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DetailMetric("RSI (14)", TseFormatter.decimal(ind.rsi14, 1), ElectricCyan)
                        DetailMetric("MFI (14)", TseFormatter.decimal(ind.mfi14, 1), ElectricCyan)
                        DetailMetric("ADX (14)", TseFormatter.decimal(ind.adx14, 1), fin.warning)
                        DetailMetric("Stoch %K", TseFormatter.decimal(ind.stochK, 1), MaterialTheme.colorScheme.onSurface)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DetailMetric("EMA 9", TseFormatter.price(ind.ema9), ElectricCyan)
                        DetailMetric("EMA 20", TseFormatter.price(ind.ema20), Color(0xFFA855F7))
                        DetailMetric("BB Squeeze", "${TseFormatter.decimal(ind.bollingerBandwidthPct, 1)}٪", fin.warning)
                        DetailMetric("Vol/Avg20", "${TseFormatter.decimal(ind.volumeRatio20, 1)}x", fin.bullish)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DetailMetric("حمایت S2", TseFormatter.price(ind.support2), fin.bearish)
                        DetailMetric("حمایت S1", TseFormatter.price(ind.support1), fin.bearish)
                        DetailMetric("مقاومت R1", TseFormatter.price(ind.resistance1), fin.bullish)
                        DetailMetric("مقاومت R2", TseFormatter.price(ind.resistance2), fin.bullish)
                    }
                }
            }
        }

        // Symbol AI Analyst
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ElectricCyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = ElectricCyan)
                        Text("تحلیل هوشمند اختصاصی نماد ${s.symbol}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    AiSampleNoticeBanner()
                    OutlinedTextField(
                        value = aiQuestion,
                        onValueChange = { aiQuestion = it },
                        placeholder = { Text("سوال شما درباره این نماد (اختیاری)...", style = MaterialTheme.typography.bodySmall) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (symbolAiState is AiPanelState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ElectricCyan, strokeWidth = 2.dp)
                    } else if (symbolAiState is AiPanelState.Ready) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .padding(12.dp)
                        ) {
                            Text(symbolAiState.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Button(
                        onClick = { onAskSymbolAi(aiQuestion.takeIf { it.isNotBlank() }) },
                        enabled = symbolAiState !is AiPanelState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("symbol_ai_button")
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("دریافت تحلیل هوشمند نماد")
                    }
                }
            }
        }
    }
}

@Composable
private fun PillarScoreBar(label: String, score: Int, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("$score", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = color)
        Spacer(Modifier.height(3.dp))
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
private fun DetailMetric(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.bodySmall, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = color)
    }
}
