package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PhonelinkLock
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.example.ui.components.TseFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.AlertRuleEntity
import com.example.model.JournalPerformanceSummary
import com.example.model.StockSnapshot
import com.example.model.TradeJournalRecord
import com.example.model.UserPortfolio
import com.example.ui.components.AiSampleNoticeBanner
import com.example.ui.components.StockTickerCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.viewmodel.AiPanelState
import com.example.ui.viewmodel.MarketUiState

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
    refreshSeconds: Int,
    darkThemeEnabled: Boolean,
    backgroundAlertsEnabled: Boolean,
    useSandboxMode: Boolean,
    userDisplayName: String? = null,
    userEmail: String? = null,
    isGuestUser: Boolean = false,
    isLocalOnlyMode: Boolean = false,
    offlineGoogleBypass: Boolean = false,
    isSigningIn: Boolean = false,
    authActionMessage: String? = null,
    syncErrorMessage: String? = null,
    onDismissSyncError: () -> Unit = {},
    onToggleOfflineGoogleBypass: (Boolean) -> Unit = {},
    onSignInWithGoogle: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onSelectPortfolio: (String?) -> Unit = {},
    onCreatePortfolio: (String) -> Unit = {},
    onDeletePortfolio: (String) -> Unit = {},
    onUpsertPortfolioHolding: (String, String, String, Long, Long) -> Unit = { _, _, _, _, _ -> },
    onRemovePortfolioHolding: (String, String) -> Unit = { _, _ -> },
    onRequestAiBriefing: () -> Unit,
    onCompareSymbolsAi: (StockSnapshot, StockSnapshot) -> Unit = { _, _ -> },
    onUpdatePortfolioSettings: (Long, Double) -> Unit = { _, _ -> },
    onCloseTradeJournal: (Long, Long) -> Unit = { _, _ -> },
    onDeleteTradeJournal: (Long) -> Unit = {},
    onToggleWatchlist: (String) -> Unit,
    onOpenSymbol: (StockSnapshot) -> Unit,
    onSelectRefreshInterval: (Int) -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onToggleBackgroundAlerts: (Boolean) -> Unit,
    onAddAlertRule: (String, String) -> Unit,
    onUpsertAlertRule: (String, String, Int, Int, Long, Long, Double, Boolean, Boolean) -> Unit = { code, sym, _, _, _, _, _, _, _ ->
        onAddAlertRule(code, sym)
    },
    onDeleteAlertRule: (String) -> Unit,
    backupStatusMessage: String? = null,
    onDismissBackupStatus: () -> Unit = {},
    onBuildJournalCsv: () -> String = { "" },
    onBuildPortfoliosCsv: () -> String = { "" },
    onBuildFullBackupJson: () -> String = { "" },
    onImportFullBackupJson: (String) -> Unit = {},
    onSwitchToSandbox: () -> Unit,
    onRetryLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var permissionDeniedNote by remember { mutableStateOf(false) }
    var expandAccountSection by remember { mutableStateOf(false) }
    var expandAlertsSection by remember { mutableStateOf(false) }
    var expandBackupSection by remember { mutableStateOf(false) }
    var expandTerminalSection by remember { mutableStateOf(false) }
    var localBackupToast by remember { mutableStateOf<String?>(null) }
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

    val journalCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val content = onBuildJournalCsv()
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(content.toByteArray(StandardCharsets.UTF_8))
                    }
                    true
                }.getOrDefault(false)
            }
            localBackupToast = if (ok) "خروجی اکسل ژورنال معاملات ذخیره شد." else "خطا در ذخیره فایل CSV."
        }
    }

    val portfoliosCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val content = onBuildPortfoliosCsv()
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(content.toByteArray(StandardCharsets.UTF_8))
                    }
                    true
                }.getOrDefault(false)
            }
            localBackupToast = if (ok) "خروجی اکسل سبدهای سرمایه‌گذاری ذخیره شد." else "خطا در ذخیره فایل CSV."
        }
    }

    val jsonExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val content = onBuildFullBackupJson()
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(content.toByteArray(StandardCharsets.UTF_8))
                    }
                    true
                }.getOrDefault(false)
            }
            localBackupToast = if (ok) "فایل پشتیبان کامل (JSON) با موفقیت ذخیره شد." else "خطا در ذخیره فایل پشتیبان."
        }
    }

    val jsonImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val raw = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }
                }.getOrNull()
            }
            if (!raw.isNullOrBlank()) {
                onImportFullBackupJson(raw)
            } else {
                localBackupToast = "امکان خواندن فایل پشتیبان انتخاب‌شده وجود نداشت."
            }
        }
    }

    val allReadyStocks = (marketState as? MarketUiState.Ready)?.stocks.orEmpty()
    val watchlistStocks = if (marketState is MarketUiState.Ready) {
        marketState.stocks.filter { it.insCode in watchlistCodes }
    } else emptyList()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "دیده‌بان، دستیار هوشمند و تنظیمات",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        if (!syncErrorMessage.isNullOrBlank()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(fin.bearishContainer)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = syncErrorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = fin.bearish,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissSyncError) {
                            Text("بستن", color = fin.bearish)
                        }
                    }
                    if (!isLocalOnlyMode && !isGuestUser) {
                        TextButton(
                            onClick = { onToggleOfflineGoogleBypass(true) },
                            modifier = Modifier.testTag("switch_offline_google_banner_button")
                        ) {
                            Text("فعال‌سازی حالت بدون گوگل (اینترنت ملی)", color = ElectricCyan)
                        }
                    }
                }
            }
        }

        // Account & Local / Cloud Sync Card (Collapsible)
        item(contentType = "account_card") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, fin.border, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandAccountSection = !expandAccountSection },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (isLocalOnlyMode) Icons.Outlined.PhonelinkLock else Icons.Outlined.CloudDone,
                                contentDescription = null,
                                tint = if (isLocalOnlyMode) ElectricCyan else fin.bullish
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = when {
                                        isGuestUser -> "حالت محلی بدون حساب کاربری"
                                        offlineGoogleBypass -> "${userDisplayName?.takeIf { it.isNotBlank() } ?: "کاربر گوگل"} (حالت محلی)"
                                        else -> userDisplayName?.takeIf { it.isNotBlank() } ?: "حساب گوگل متصل"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isLocalOnlyMode) {
                                        "سازگار با اینترنت ملی — ذخیره روی حافظه دستگاه"
                                    } else {
                                        "همگام‌سازی ابری Firestore فعال است"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = if (expandAccountSection) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = "باز و بسته کردن بخش حساب",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AnimatedVisibility(visible = expandAccountSection) {
                        Column(
                            modifier = Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (isGuestUser) {
                                Text(
                                    text = "تمام دیده‌بان‌ها، سبدها، فیلترهای سفارشی و ژورنال معاملات بدون نیاز به حساب گوگل روی حافظه دستگاه ذخیره می‌شوند.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!authActionMessage.isNullOrBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(fin.bearishContainer)
                                            .padding(10.dp)
                                    ) {
                                        Text(
                                            text = authActionMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = fin.bearish
                                        )
                                    }
                                }
                                Button(
                                    onClick = onSignInWithGoogle,
                                    enabled = !isSigningIn,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("sign_in_from_settings_button")
                                ) {
                                    if (isSigningIn) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Text("در حال اتصال به گوگل...")
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.Login,
                                            contentDescription = stringResource(R.string.sign_in_with_google),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("ورود با حساب گوگل (اختیاری)", maxLines = 1)
                                    }
                                }
                            } else {
                                Text(
                                    text = userEmail?.takeIf { it.isNotBlank() } ?: "تنظیمات، دیده‌بان‌ها و ژورنال معاملات شما همگام‌سازی می‌شوند.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("حالت بدون گوگل (اینترنت ملی)", style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            text = "استفاده از حافظه دستگاه بدون ارتباط با سرورهای گوگل",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = offlineGoogleBypass,
                                        onCheckedChange = onToggleOfflineGoogleBypass,
                                        modifier = Modifier.testTag("offline_google_bypass_switch")
                                    )
                                }
                                OutlinedButton(
                                    onClick = onSignOut,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("sign_out_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                                        contentDescription = stringResource(R.string.sign_out),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.sign_out), maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // AI Analyst Desk
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ElectricCyan.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = ElectricCyan)
                        Text(
                            text = "تحلیلگر هوشمند بازار (Gemini AI)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (aiState is AiPanelState.Ready && aiState.isSamplePlaceholder) {
                        AiSampleNoticeBanner()
                    }

                    when (aiState) {
                        is AiPanelState.Idle -> {
                            Text(
                                text = "جمع‌بندی هوشمند جریان نقدینگی، برترین سیگنال‌ها و هشدارهای پامپ/دامپ بازار را با Gemini دریافت کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is AiPanelState.Loading -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ElectricCyan)
                                Text("در حال تحلیل داده‌های بازار توسط Gemini...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        is AiPanelState.Streaming -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = ElectricCyan)
                                    Text("در حال نگارش تحلیل...", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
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
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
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
                                    .clip(RoundedCornerShape(12.dp))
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
                        enabled = marketState is MarketUiState.Ready &&
                            aiState !is AiPanelState.Loading &&
                            aiState !is AiPanelState.Streaming,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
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

        // Multi-Watchlists & Named Live Portfolios
        item(contentType = "multi_portfolio") {
            val stocks = (marketState as? MarketUiState.Ready)?.stocks.orEmpty()
            MultiPortfolioCard(
                portfolios = portfolios,
                activePortfolioId = activePortfolioId,
                stocks = stocks,
                onSelectPortfolio = onSelectPortfolio,
                onCreatePortfolio = onCreatePortfolio,
                onDeletePortfolio = onDeletePortfolio,
                onUpsertHolding = onUpsertPortfolioHolding,
                onRemoveHolding = onRemovePortfolioHolding,
                onOpenSymbol = onOpenSymbol
            )
        }

        // Portfolio Risk Settings & Real Trade Journal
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

        // Background Monitor & Alerts Card (Collapsible)
        item(contentType = "alerts_card") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, fin.border, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandAlertsSection = !expandAlertsSection },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = ElectricCyan)
                            Column {
                                Text("رادار هشدار پس‌زمینه (${alertRules.size} قانون)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (backgroundAlertsEnabled) "فعال در ساعات معاملات بورس" else "غیرفعال (برای تنظیم باز کنید)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                            add("پامپ≥${rule.minPumpScore}٪ | سیگنال≥${rule.minSignalScore}")
                                            if (rule.targetPriceAbove > 0L) add("سقف≥${TseFormatter.price(rule.targetPriceAbove)}")
                                            if (rule.targetPriceBelow > 0L) add("کف≤${TseFormatter.price(rule.targetPriceBelow)}")
                                            if (rule.minVolumeRatio > 0.0) add("حجم≥${TseFormatter.decimal(rule.minVolumeRatio, 1)}x")
                                            if (rule.notifyOnBlockTrade) add("بلوکی")
                                        }.joinToString(" • ")
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                                .clickable {
                                                    editingAlertRule = rule
                                                    showAlertEditor = true
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(rule.symbol, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                                Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            IconButton(
                                                onClick = { onDeleteAlertRule(rule.insCode) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف هشدار", tint = fin.bearish)
                                            }
                                        }
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    editingAlertRule = null
                                    showAlertEditor = true
                                },
                                enabled = allReadyStocks.isNotEmpty() || watchlistStocks.isNotEmpty(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("open_alert_editor_button")
                            ) {
                                Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("افزودن / ویرایش هشدار پیشرفته")
                            }

                            val ruleCodes = alertRules.mapTo(HashSet()) { it.insCode }
                            val addableWatchlist = watchlistStocks.filter { it.insCode !in ruleCodes }.take(3)
                            if (addableWatchlist.isNotEmpty()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    addableWatchlist.forEach { stock ->
                                        FilterChip(
                                            selected = false,
                                            onClick = { onAddAlertRule(stock.insCode, stock.symbol) },
                                            label = { Text("+ هشدار ${stock.symbol}", style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Offline CSV & JSON Backup / Restore Card (Collapsible)
        item(contentType = "backup_export_card") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, fin.border, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandBackupSection = !expandBackupSection }
                            .testTag("backup_export_card"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.SaveAlt, contentDescription = null, tint = ElectricCyan)
                            Column {
                                Text("پشتیبان‌گیری آفلاین و خروجی اکسل (CSV / JSON)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "خروجی اکسل ژورنال و سبدها + انتقال کامل بدون نیاز به اینترنت",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = if (expandBackupSection) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = "باز و بسته کردن بخش پشتیبان‌گیری",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(visible = expandBackupSection) {
                        Column(
                            modifier = Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val combinedStatus = backupStatusMessage ?: localBackupToast
                            if (!combinedStatus.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ElectricCyan.copy(alpha = 0.12f))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = combinedStatus,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ElectricCyan,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = {
                                        onDismissBackupStatus()
                                        localBackupToast = null
                                    }) {
                                        Text("تأیید")
                                    }
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { journalCsvLauncher.launch("tse_journal.csv") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("export_journal_csv_button")
                                ) {
                                    Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("CSV ژورنال", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { portfoliosCsvLauncher.launch("tse_portfolios.csv") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("export_portfolios_csv_button")
                                ) {
                                    Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("CSV سبدها", maxLines = 1)
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { jsonExportLauncher.launch("tse_backup.json") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("export_full_json_button")
                                ) {
                                    Icon(Icons.Outlined.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("ذخیره بکاپ JSON", maxLines = 1)
                                }
                                Button(
                                    onClick = { jsonImportLauncher.launch(arrayOf("application/json", "*/*")) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("import_full_json_button")
                                ) {
                                    Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("بازیابی JSON", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Terminal Settings (Collapsible)
        item(contentType = "settings_card") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, fin.border, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandTerminalSection = !expandTerminalSection },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Tune, contentDescription = null, tint = ElectricCyan)
                            Text("تنظیمات ترمینال و منبع داده", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Icon(
                            imageVector = if (expandTerminalSection) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = "باز و بسته کردن تنظیمات",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(visible = expandTerminalSection) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Outlined.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("حالت تاریک ترمینال", style = MaterialTheme.typography.bodyMedium)
                                }
                                Switch(
                                    checked = darkThemeEnabled,
                                    onCheckedChange = onToggleTheme,
                                    modifier = Modifier.testTag("theme_switch")
                                )
                            }

                            Text("بازه بروزرسانی خودکار", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(15 to "۱۵ ثانیه", 30 to "۳۰ ثانیه", 60 to "۶۰ ثانیه", 0 to "دستی").forEach { (sec, label) ->
                                    FilterChip(
                                        selected = refreshSeconds == sec,
                                        onClick = { onSelectRefreshInterval(sec) },
                                        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                        modifier = Modifier.testTag("refresh_interval_$sec")
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onRetryLive,
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("settings_live_mode")
                                ) {
                                    Icon(Icons.Outlined.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (!useSandboxMode) "زنده (فعال)" else "اتصال زنده")
                                }
                                OutlinedButton(
                                    onClick = onSwitchToSandbox,
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("settings_sandbox_mode")
                                ) {
                                    Icon(Icons.Outlined.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (useSandboxMode) "آفلاین (فعال)" else "حالت آفلاین")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Watchlist Section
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
            items(
                items = watchlistStocks,
                key = { it.insCode },
                contentType = { "ticker_card" }
            ) { stock ->
                StockTickerCard(
                    stock = stock,
                    isWatchlisted = true,
                    onToggleWatchlist = { onToggleWatchlist(stock.insCode) },
                    onClick = { onOpenSymbol(stock) }
                )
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

