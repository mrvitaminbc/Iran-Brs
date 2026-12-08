package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.FirebaseAiAnalysisRepository
import com.example.data.firebase.FirestoreUserRepository
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.configureAppCheck
import com.example.data.firebase.onGoogleSignInClicked
import com.example.data.firebase.signOut
import com.example.data.local.LocalUserDataRepository
import com.example.data.local.MarketCacheDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.domain.PortfolioValuationEngine
import com.example.model.StockSnapshot
import com.example.ui.components.PulsingLiveDot
import com.example.ui.components.TseFormatter
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MarketPulseScreen
import com.example.ui.screens.NewsAndInsiderScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SignalsScreen
import com.example.ui.screens.SymbolDetailScreen
import com.example.ui.screens.WatchlistAndAiScreen
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.TseSignalTheme
import com.example.ui.viewmodel.DetailUiState
import com.example.ui.viewmodel.MarketUiState
import com.example.ui.viewmodel.MarketViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

private data class NavTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val prefsRepo = UserPreferencesRepository(applicationContext)
        val (initialGuestMode, initialBypass) = runCatching {
            runBlocking(Dispatchers.IO) {
                prefsRepo.guestModeEnabled.first() to prefsRepo.offlineGoogleBypassEnabled.first()
            }
        }.getOrDefault(false to false)

        setContent {
            val auth = remember { runCatching { Firebase.auth }.getOrNull() }
            val currentUser: FirebaseUser? by (auth?.authStateFlow() ?: flowOf(null))
                .collectAsStateWithLifecycle(initialValue = runCatching { auth?.currentUser }.getOrNull())
            val guestModeEnabled by prefsRepo.guestModeEnabled.collectAsStateWithLifecycle(initialValue = initialGuestMode)
            val offlineGoogleBypass by prefsRepo.offlineGoogleBypassEnabled.collectAsStateWithLifecycle(initialValue = initialBypass)
            val scope = rememberCoroutineScope()
            val context = LocalContext.current
            val credentialManager = remember(context) { CredentialManager.create(context) }

            var isSigningInFromSettings by remember { mutableStateOf(false) }
            var settingsAuthMessage by remember { mutableStateOf<String?>(null) }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                val user = currentUser
                if (user == null && !guestModeEnabled) {
                    TseSignalTheme(darkTheme = true) {
                        AuthScreen(
                            onAuthSuccess = {
                                scope.launch { prefsRepo.setGuestModeEnabled(false) }
                            },
                            onContinueAsGuest = {
                                scope.launch { prefsRepo.setGuestModeEnabled(true) }
                            }
                        )
                    }
                } else {
                    val isLocalOnlyMode = (user == null) || offlineGoogleBypass
                    val effectiveUid = if (isLocalOnlyMode) "local_guest" else user.uid
                    key(effectiveUid) {
                        val viewModel: MarketViewModel = viewModel(
                            key = effectiveUid,
                            factory = viewModelFactory {
                                initializer {
                                    val app = checkNotNull(this[APPLICATION_KEY]) {
                                        "APPLICATION_KEY missing from CreationExtras"
                                    }
                                    val cacheDao = MarketCacheDatabase.getInstance(app.applicationContext).marketCacheDao()
                                    val userRepo = if (isLocalOnlyMode) {
                                        LocalUserDataRepository(prefsRepo, cacheDao)
                                    } else {
                                        runCatching {
                                            val databaseId = app.getString(R.string.firestore_database_id)
                                            FirestoreUserRepository(FirebaseFirestore.getInstance(databaseId))
                                        }.getOrElse {
                                            LocalUserDataRepository(prefsRepo, cacheDao)
                                        }
                                    }
                                    MarketViewModel(
                                        appContext = app.applicationContext,
                                        currentUserId = effectiveUid,
                                        userDisplayName = if (isLocalOnlyMode) "کاربر محلی" else user.displayName,
                                        userRepository = userRepo,
                                        aiRepository = FirebaseAiAnalysisRepository(),
                                        isLocalOnlyMode = isLocalOnlyMode
                                    )
                                }
                            }
                        )
                        val darkTheme by viewModel.darkThemeEnabled.collectAsStateWithLifecycle()

                        TseSignalTheme(darkTheme = darkTheme) {
                            TseSignalAppRoot(
                                viewModel = viewModel,
                                userDisplayName = user?.displayName,
                                userEmail = user?.email,
                                isGuestUser = (user == null),
                                isLocalOnlyMode = isLocalOnlyMode,
                                offlineGoogleBypass = offlineGoogleBypass,
                                isSigningIn = isSigningInFromSettings,
                                authActionMessage = settingsAuthMessage,
                                onToggleOfflineGoogleBypass = { enable ->
                                    scope.launch { prefsRepo.setOfflineGoogleBypassEnabled(enable) }
                                },
                                onSignInWithGoogle = {
                                    settingsAuthMessage = null
                                    isSigningInFromSettings = true
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = {
                                            isSigningInFromSettings = false
                                            settingsAuthMessage = null
                                            scope.launch {
                                                prefsRepo.setGuestModeEnabled(false)
                                                prefsRepo.setOfflineGoogleBypassEnabled(false)
                                            }
                                        },
                                        onAuthError = { msg ->
                                            isSigningInFromSettings = false
                                            settingsAuthMessage = msg
                                        },
                                        scope = scope,
                                        onAuthCancelled = {
                                            isSigningInFromSettings = false
                                        }
                                    )
                                },
                                onSignOut = {
                                    signOut(credentialManager = credentialManager, scope = scope) {
                                        scope.launch {
                                            prefsRepo.setOfflineGoogleBypassEnabled(false)
                                            prefsRepo.setGuestModeEnabled(false)
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TseSignalAppRoot(
    viewModel: MarketViewModel,
    userDisplayName: String? = null,
    userEmail: String? = null,
    isGuestUser: Boolean = false,
    isLocalOnlyMode: Boolean = false,
    offlineGoogleBypass: Boolean = false,
    isSigningIn: Boolean = false,
    authActionMessage: String? = null,
    onToggleOfflineGoogleBypass: (Boolean) -> Unit = {},
    onSignInWithGoogle: () -> Unit = {},
    onSignOut: () -> Unit = {}
) {
    val marketState by viewModel.marketState.collectAsStateWithLifecycle()
    val sessionStatus by viewModel.sessionStatus.collectAsStateWithLifecycle()
    val filteredStocks by viewModel.filteredStocks.collectAsStateWithLifecycle()
    val filteredSignals by viewModel.filteredSignals.collectAsStateWithLifecycle()
    val detailState by viewModel.detailState.collectAsStateWithLifecycle()
    val marketAiState by viewModel.marketAiState.collectAsStateWithLifecycle()
    val symbolAiState by viewModel.symbolAiState.collectAsStateWithLifecycle()
    val symbolChatHistory by viewModel.symbolChatHistory.collectAsStateWithLifecycle()
    val peerCompareAiState by viewModel.peerCompareAiState.collectAsStateWithLifecycle()
    val syncErrorMessage by viewModel.syncErrorMessage.collectAsStateWithLifecycle()
    val watchlistCodes by viewModel.watchlistCodes.collectAsStateWithLifecycle()
    val pinnedCodes by viewModel.pinnedCodes.collectAsStateWithLifecycle()
    val portfolios by viewModel.portfolios.collectAsStateWithLifecycle()
    val activePortfolioId by viewModel.activePortfolioId.collectAsStateWithLifecycle()
    val alertRules by viewModel.alertRules.collectAsStateWithLifecycle()
    val customScreeners by viewModel.customScreeners.collectAsStateWithLifecycle()
    val selectedScreenerId by viewModel.selectedScreenerId.collectAsStateWithLifecycle()
    val screenerMatchedStocks by viewModel.screenerMatchedStocks.collectAsStateWithLifecycle()
    val portfolioCapitalRial by viewModel.portfolioCapitalRial.collectAsStateWithLifecycle()
    val riskPerTradePct by viewModel.riskPerTradePct.collectAsStateWithLifecycle()
    val tradeJournal by viewModel.tradeJournal.collectAsStateWithLifecycle()
    val journalSummary by viewModel.journalSummary.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val quickSearchQuery by viewModel.quickSearchQuery.collectAsStateWithLifecycle()
    val quickSearchResults by viewModel.quickSearchResults.collectAsStateWithLifecycle()
    val marketFilter by viewModel.marketFilter.collectAsStateWithLifecycle()
    val selectedSector by viewModel.selectedSector.collectAsStateWithLifecycle()
    val marketSort by viewModel.marketSort.collectAsStateWithLifecycle()
    val signalFilter by viewModel.signalFilter.collectAsStateWithLifecycle()
    val refreshSeconds by viewModel.refreshIntervalSeconds.collectAsStateWithLifecycle()
    val darkTheme by viewModel.darkThemeEnabled.collectAsStateWithLifecycle()
    val backgroundAlertsEnabled by viewModel.backgroundAlertsEnabled.collectAsStateWithLifecycle()
    val useSandbox by viewModel.useSandboxMode.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val isRefreshingSentiment by viewModel.isRefreshingSentiment.collectAsStateWithLifecycle()
    val screenerBacktestResult by viewModel.screenerBacktestResult.collectAsStateWithLifecycle()
    val isRunningScreenerBacktest by viewModel.isRunningScreenerBacktest.collectAsStateWithLifecycle()
    val backupStatusMessage by viewModel.backupStatusMessage.collectAsStateWithLifecycle()
    val customApiConfig by viewModel.customApiConfig.collectAsStateWithLifecycle()
    val customApiTestState by viewModel.customApiTestState.collectAsStateWithLifecycle()

    if (detailState !is DetailUiState.Closed) {
        SymbolDetailScreen(
            detailState = detailState,
            watchlistCodes = watchlistCodes,
            symbolAiState = symbolAiState,
            symbolChatHistory = symbolChatHistory,
            portfolioCapitalRial = portfolioCapitalRial,
            riskPerTradePct = riskPerTradePct,
            alertRules = alertRules,
            onBack = viewModel::closeSymbolDetail,
            onToggleWatchlist = viewModel::toggleWatchlist,
            onLogTradeJournal = viewModel::logTradeJournal,
            onUpsertAlertRule = viewModel::upsertAlertRule,
            onAskSymbolAi = viewModel::requestSymbolAiAnalysis,
            onSendChatMessage = viewModel::sendSymbolChatMessage,
            onAnalyzeChartImage = viewModel::analyzeChartImage,
            onClearChat = viewModel::clearSymbolChat,
            pinnedCodes = pinnedCodes,
            onTogglePin = viewModel::togglePinnedSymbol
        )
        return
    }

    // RTL Layout renders index 0 at the far right and index 4 at the far left (last from right):
    // نبض بازار -> دیده‌بان و تحلیل -> سیگنال‌ها -> اخبار -> تنظیمات
    val tabs = listOf(
        NavTab(R.string.nav_market, Icons.AutoMirrored.Filled.ShowChart, Icons.AutoMirrored.Outlined.ShowChart, "nav_market"),
        NavTab(R.string.nav_ai_desk, Icons.Filled.Star, Icons.Outlined.StarBorder, "nav_ai_desk"),
        NavTab(R.string.nav_signals, Icons.Filled.Analytics, Icons.Outlined.Analytics, "nav_signals"),
        NavTab(R.string.nav_radar, Icons.Filled.Newspaper, Icons.Outlined.Newspaper, "nav_news_insider"),
        NavTab(R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
    )
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showQuickSearch by rememberSaveable { mutableStateOf(false) }

    val readyStocks = (marketState as? MarketUiState.Ready)?.stocks.orEmpty()
    val portfolioSummary = remember(portfolios, activePortfolioId, readyStocks) {
        val activePortfolio = portfolios.firstOrNull { it.id == activePortfolioId } ?: portfolios.firstOrNull()
        val holdings = activePortfolio?.holdings.orEmpty()
        if (holdings.isEmpty()) null else PortfolioValuationEngine.evaluateHoldings(holdings, readyStocks)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                val fin = LocalFinancialColors.current
                val currentTab = tabs[selectedTab.coerceIn(0, tabs.lastIndex)]
                val (barLeft, barRight, barBorder) = when (selectedTab) {
                    1 -> Triple(fin.yellowSurface, fin.orangeSurfaceEnd, fin.yellowBorder)
                    2 -> Triple(fin.tealSurface, fin.blueSurfaceEnd, fin.tealBorder)
                    3 -> Triple(fin.orangeSurface, fin.violetSurfaceEnd, fin.orangeBorder)
                    4 -> Triple(fin.violetSurface, fin.blueSurfaceEnd, fin.violetBorder)
                    else -> Triple(fin.blueSurface, fin.violetSurfaceEnd, fin.blueBorder)
                }
                Surface(
                    color = barLeft,
                    tonalElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier.background(
                            androidx.compose.ui.graphics.Brush.horizontalGradient(
                                colors = listOf(barLeft, barRight)
                            )
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PulsingLiveDot(
                                    color = if (sessionStatus.phase.shouldAutoPoll) fin.bullish else fin.yellowAccent,
                                    active = sessionStatus.phase.shouldAutoPoll
                                )
                                Column {
                                    Text(
                                        text = stringResource(currentTab.titleRes),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${sessionStatus.phase.titleFa} • ${sessionStatus.tehranTimeLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (portfolioSummary != null) {
                                val todayUp = portfolioSummary.totalTodayPnlRial >= 0L
                                val pillAccent = if (todayUp) fin.bullish else fin.bearish
                                val pillBg = if (todayUp) fin.bullishContainer else fin.bearishContainer
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(pillBg)
                                        .border(0.9.dp, pillAccent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                        .clickable { selectedTab = 1 }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                        .testTag("top_portfolio_summary_pill"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AccountBalanceWallet,
                                        contentDescription = "مشاهده پرتفوی من",
                                        tint = pillAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = TseFormatter.percent(portfolioSummary.totalTodayPnlPct),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = pillAccent,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f))
                                    .border(
                                        0.9.dp,
                                        fin.blueBorder,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { showQuickSearch = true }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                                    .testTag("global_quick_search_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = "جستجوی سریع نماد",
                                    tint = fin.blueAccent,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = "جستجو",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = barBorder.copy(alpha = 0.65f)
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    val fin = LocalFinancialColors.current
                    Column {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = fin.blueBorder.copy(alpha = 0.55f)
                        )
                        NavigationBar(
                            containerColor = fin.blueSurfaceEnd,
                            tonalElevation = 4.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            tabs.forEachIndexed { idx, tab ->
                                val selected = selectedTab == idx
                                val (tabBg, tabFg) = when (idx) {
                                    0 -> fin.blueSurface to fin.blueAccent
                                    1 -> fin.yellowSurface to fin.yellowAccent
                                    2 -> fin.tealSurface to fin.bullish
                                    3 -> fin.orangeSurface to fin.orangeAccent
                                    else -> fin.violetSurface to fin.violetAccent
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { selectedTab = idx },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.titleRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.titleRes),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = tabFg,
                                        selectedTextColor = tabFg,
                                        indicatorColor = tabBg,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            val fin = LocalFinancialColors.current
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(
                                fin.blueSurfaceEnd.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.background,
                                fin.orangeSurfaceEnd.copy(alpha = 0.28f),
                                fin.tealSurfaceEnd.copy(alpha = 0.35f)
                            )
                        )
                    )
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = fin.blueSurfaceEnd) {
                        tabs.forEachIndexed { idx, tab ->
                            val selected = selectedTab == idx
                            val (tabBg, tabFg) = when (idx) {
                                0 -> fin.blueSurface to fin.blueAccent
                                1 -> fin.yellowSurface to fin.yellowAccent
                                2 -> fin.tealSurface to fin.bullish
                                3 -> fin.orangeSurface to fin.orangeAccent
                                else -> fin.violetSurface to fin.violetAccent
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes), maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = tabFg,
                                    selectedTextColor = tabFg,
                                    indicatorColor = tabBg,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 1040.dp)

                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(130))
                        },
                        label = "main_tab_transition"
                    ) { tabIdx ->
                        when (tabIdx) {
                            0 -> MarketPulseScreen(
                                marketState = marketState,
                                sessionStatus = sessionStatus,
                                filteredStocks = filteredStocks,
                                watchlistCodes = watchlistCodes,
                                searchQuery = searchQuery,
                                activeFilter = marketFilter,
                                selectedSector = selectedSector,
                                isRefreshing = isRefreshing,
                                onSearchChange = viewModel::updateSearchQuery,
                                onFilterSelect = viewModel::selectMarketFilter,
                                onSectorSelect = viewModel::selectSectorFilter,
                                onRefresh = { viewModel.refreshMarket(showLoadingOnEmpty = false) },
                                onRetryLive = viewModel::retryLiveConnection,
                                onEnterSandbox = viewModel::switchToSandboxMode,
                                onToggleWatchlist = viewModel::toggleWatchlist,
                                onOpenSymbol = viewModel::openSymbolDetail,
                                onOpenSettings = { selectedTab = 4 },
                                modifier = contentModifier,
                                pinnedCodes = pinnedCodes,
                                onTogglePin = viewModel::togglePinnedSymbol,
                                activeSort = marketSort,
                                onSortSelect = viewModel::selectMarketSort,
                                isRefreshingSentiment = isRefreshingSentiment,
                                onRefreshSentiment = viewModel::refreshMarketSentiment
                            )
                            1 -> WatchlistAndAiScreen(
                                marketState = marketState,
                                watchlistCodes = watchlistCodes,
                                portfolios = portfolios,
                                activePortfolioId = activePortfolioId,
                                alertRules = alertRules,
                                aiState = marketAiState,
                                peerCompareAiState = peerCompareAiState,
                                portfolioCapitalRial = portfolioCapitalRial,
                                riskPerTradePct = riskPerTradePct,
                                tradeJournal = tradeJournal,
                                journalSummary = journalSummary,
                                backgroundAlertsEnabled = backgroundAlertsEnabled,
                                onSelectPortfolio = viewModel::selectPortfolio,
                                onCreatePortfolio = viewModel::createPortfolio,
                                onDeletePortfolio = viewModel::deletePortfolio,
                                onUpsertPortfolioHolding = viewModel::upsertPortfolioHolding,
                                onUpsertMyPortfolioHolding = viewModel::upsertMyPortfolioHolding,
                                onRemovePortfolioHolding = viewModel::removePortfolioHolding,
                                onEnablePortfolioAlerts = viewModel::enablePortfolioSmartAlerts,
                                onRequestAiBriefing = viewModel::requestMarketAiBriefing,
                                onCompareSymbolsAi = viewModel::requestPeerComparisonAi,
                                onUpdatePortfolioSettings = viewModel::setPortfolioSettings,
                                onCloseTradeJournal = viewModel::closeTradeJournal,
                                onDeleteTradeJournal = viewModel::deleteTradeJournal,
                                onToggleWatchlist = viewModel::toggleWatchlist,
                                onOpenSymbol = viewModel::openSymbolDetail,
                                onToggleBackgroundAlerts = viewModel::setBackgroundAlertsEnabled,
                                onAddAlertRule = { code, sym -> viewModel.upsertAlertRule(code, sym) },
                                onUpsertAlertRule = viewModel::upsertAlertRule,
                                onDeleteAlertRule = viewModel::deleteAlertRule,
                                modifier = contentModifier
                            )
                            2 -> SignalsScreen(
                                marketState = marketState,
                                signals = filteredSignals,
                                activeFilter = signalFilter,
                                customScreeners = customScreeners,
                                selectedScreenerId = selectedScreenerId,
                                screenerMatchedStocks = screenerMatchedStocks,
                                screenerBacktestResult = screenerBacktestResult,
                                isRunningScreenerBacktest = isRunningScreenerBacktest,
                                onRunScreenerBacktest = viewModel::runActiveScreenerBacktest,
                                watchlistCodes = watchlistCodes,
                                isRefreshing = isRefreshing,
                                onRefresh = { viewModel.refreshMarket(showLoadingOnEmpty = false) },
                                onFilterSelect = viewModel::selectSignalFilter,
                                onSelectScreener = viewModel::selectCustomScreener,
                                onSaveScreener = viewModel::saveCustomScreener,
                                onDeleteScreener = viewModel::deleteCustomScreener,
                                onToggleWatchlist = viewModel::toggleWatchlist,
                                onRetryLive = viewModel::retryLiveConnection,
                                onEnterSandbox = viewModel::switchToSandboxMode,
                                onOpenSymbol = viewModel::openSymbolDetail,
                                onOpenSettings = { selectedTab = 4 },
                                modifier = contentModifier
                            )
                            3 -> NewsAndInsiderScreen(
                                marketState = marketState,
                                isRefreshing = isRefreshing,
                                onRefreshNews = viewModel::refreshNewsNow,
                                onRetryLive = viewModel::retryLiveConnection,
                                onEnterSandbox = viewModel::switchToSandboxMode,
                                onOpenSymbol = viewModel::openSymbolDetail,
                                onOpenSettings = { selectedTab = 4 },
                                modifier = contentModifier
                            )
                            else -> SettingsScreen(
                                customApiConfig = customApiConfig,
                                customApiTestState = customApiTestState,
                                refreshSeconds = refreshSeconds,
                                darkThemeEnabled = darkTheme,
                                backgroundAlertsEnabled = backgroundAlertsEnabled,
                                useSandboxMode = useSandbox,
                                userDisplayName = userDisplayName,
                                userEmail = userEmail,
                                isGuestUser = isGuestUser,
                                isLocalOnlyMode = isLocalOnlyMode,
                                offlineGoogleBypass = offlineGoogleBypass,
                                isSigningIn = isSigningIn,
                                authActionMessage = authActionMessage,
                                syncErrorMessage = syncErrorMessage,
                                backupStatusMessage = backupStatusMessage,
                                onTestCustomApi = viewModel::testCustomApiConnection,
                                onSaveCustomApi = viewModel::saveAndApplyCustomApi,
                                onResetCustomApi = viewModel::resetCustomApiToOfficial,
                                onClearCustomApiTestState = viewModel::clearCustomApiTestState,
                                onSelectRefreshInterval = viewModel::setRefreshInterval,
                                onToggleTheme = viewModel::toggleTheme,
                                onToggleBackgroundAlerts = viewModel::setBackgroundAlertsEnabled,
                                onSwitchToSandbox = viewModel::switchToSandboxMode,
                                onRetryLive = viewModel::retryLiveConnection,
                                onDismissSyncError = viewModel::clearSyncError,
                                onToggleOfflineGoogleBypass = onToggleOfflineGoogleBypass,
                                onSignInWithGoogle = onSignInWithGoogle,
                                onSignOut = onSignOut,
                                onDismissBackupStatus = viewModel::clearBackupStatusMessage,
                                onBuildJournalCsv = viewModel::buildJournalCsv,
                                onBuildPortfoliosCsv = viewModel::buildPortfoliosCsv,
                                onBuildFullBackupJson = viewModel::buildFullBackupJson,
                                onImportFullBackupJson = viewModel::importFullBackupJson,
                                modifier = contentModifier
                            )
                        }
                    }
                }
            }
        }
    }

    if (showQuickSearch) {
        QuickSymbolSearchDialog(
            query = quickSearchQuery,
            results = quickSearchResults,
            watchlistCodes = watchlistCodes,
            onQueryChange = viewModel::updateQuickSearchQuery,
            onSelectStock = { stock ->
                showQuickSearch = false
                viewModel.updateQuickSearchQuery("")
                viewModel.openSymbolDetail(stock)
            },
            onToggleWatchlist = { stock ->
                viewModel.toggleWatchlist(stock.insCode)
            },
            onAddToPortfolio = { stock, shares, buyPrice ->
                viewModel.upsertMyPortfolioHolding(
                    portfolioId = activePortfolioId,
                    symbolInput = stock.symbol,
                    matchedStock = stock,
                    shares = shares,
                    buyPrice = buyPrice,
                    mergeAverage = true
                )
                showQuickSearch = false
                viewModel.updateQuickSearchQuery("")
            },
            onDismiss = { showQuickSearch = false }
        )
    }
}

@Composable
private fun QuickSymbolSearchDialog(
    query: String,
    results: List<StockSnapshot>,
    watchlistCodes: Set<String>,
    onQueryChange: (String) -> Unit,
    onSelectStock: (StockSnapshot) -> Unit,
    onToggleWatchlist: (StockSnapshot) -> Unit,
    onAddToPortfolio: (StockSnapshot, Long, Long) -> Unit,
    onDismiss: () -> Unit
) {
    val fin = LocalFinancialColors.current
    var portfolioTarget by remember { mutableStateOf<StockSnapshot?>(null) }
    var quickSharesText by remember { mutableStateOf("") }
    var quickPriceText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = portfolioTarget?.let { "افزودن فوری ${it.symbol} به پرتفوی من" }
                    ?: "جستجوی سریع و اقدام فوری",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            val targetStock = portfolioTarget
            if (targetStock != null) {
                val parsedShares = com.example.domain.PortfolioValuationEngine.parsePositiveLongInput(quickSharesText)
                val parsedPrice = com.example.domain.PortfolioValuationEngine.parsePositiveLongInput(quickPriceText)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${targetStock.symbol} • قیمت لحظه‌ای: ${TseFormatter.price(targetStock.lastPrice)} ریال",
                        style = MaterialTheme.typography.bodySmall,
                        color = fin.blueAccent
                    )
                    OutlinedTextField(
                        value = quickSharesText,
                        onValueChange = { quickSharesText = it },
                        label = { Text("تعداد سهام") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_portfolio_shares_input")
                    )
                    OutlinedTextField(
                        value = quickPriceText,
                        onValueChange = { quickPriceText = it },
                        label = { Text("قیمت خرید هر سهم (ریال)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_portfolio_price_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(
                            onClick = { portfolioTarget = null },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("بازگشت")
                        }
                        Button(
                            enabled = parsedShares != null && parsedPrice != null,
                            onClick = {
                                val sh = parsedShares ?: return@Button
                                val px = parsedPrice ?: return@Button
                                onAddToPortfolio(targetStock, sh, px)
                            },
                            modifier = Modifier
                                .weight(1.4f)
                                .testTag("quick_portfolio_save_button")
                        ) {
                            Text("ثبت در پرتفوی")
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        placeholder = { Text("نام نماد یا شرکت (مثلاً فولاد، فملی)...", style = MaterialTheme.typography.bodySmall) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { onQueryChange("") }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "پاک کردن")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_search_input")
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 340.dp)
                    ) {
                        if (results.isEmpty()) {
                            item {
                                Text(
                                    text = "نمادی یافت نشد.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 16.dp)
                                )
                            }
                        } else {
                            items(results, key = { it.insCode }) { stock ->
                                val isWatched = stock.insCode in watchlistCodes
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectStock(stock) }
                                        .padding(vertical = 8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(stock.symbol, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = "${stock.name} • ${stock.sectorName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = TseFormatter.price(stock.lastPrice),
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                            Text(
                                                text = TseFormatter.percent(stock.lastChangePct),
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 11.sp,
                                                color = if (stock.lastChangePct >= 0) fin.bullish else fin.bearish
                                            )
                                        }
                                    }

                                    // 3 Immediate Actions: Analyze | Watchlist | + Portfolio
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        FilledTonalButton(
                                            onClick = { onSelectStock(stock) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .testTag("quick_analyze_${stock.symbol}")
                                        ) {
                                            Icon(Icons.Outlined.Analytics, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text("تحلیل", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                        }
                                        FilledTonalButton(
                                            onClick = { onToggleWatchlist(stock) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .testTag("quick_watch_${stock.symbol}")
                                        ) {
                                            Icon(
                                                imageVector = if (isWatched) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                                contentDescription = null,
                                                tint = if (isWatched) fin.yellowAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(Modifier.width(3.dp))
                                            Text(
                                                text = if (isWatched) "در دیده‌بان" else "دیده‌بان",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        }
                                        FilledTonalButton(
                                            onClick = {
                                                portfolioTarget = stock
                                                quickSharesText = ""
                                                quickPriceText = stock.lastPrice.takeIf { it > 0L }?.toString().orEmpty()
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .testTag("quick_portfolio_${stock.symbol}")
                                        ) {
                                            Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text("+ پرتفوی", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                        }
                                    }

                                    HorizontalDivider(
                                        modifier = Modifier.padding(top = 8.dp),
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("بستن") }
        }
    )
}
