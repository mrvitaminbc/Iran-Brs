package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.ui.components.directionalTabTransition
import com.example.ui.screens.EducationScreen
import com.example.ui.screens.MarketOverviewDashboardScreen
import com.example.ui.screens.MarketPulseScreen
import com.example.ui.screens.NewsAndInsiderScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SignalsScreen
import com.example.ui.screens.SymbolDetailScreen
import com.example.ui.screens.UserProfileContent
import com.example.ui.screens.WatchlistAndAiScreen
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.TseSignalTheme
import com.example.ui.theme.VazirmatnFamily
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
        val initialBypass = runCatching {
            runBlocking(Dispatchers.IO) {
                prefsRepo.offlineGoogleBypassEnabled.first()
            }
        }.getOrDefault(false)

        setContent {
            val auth = remember { runCatching { Firebase.auth }.getOrNull() }
            val currentUser: FirebaseUser? by (auth?.authStateFlow() ?: flowOf(null))
                .collectAsStateWithLifecycle(initialValue = runCatching { auth?.currentUser }.getOrNull())
            val offlineGoogleBypass by prefsRepo.offlineGoogleBypassEnabled.collectAsStateWithLifecycle(initialValue = initialBypass)
            val scope = rememberCoroutineScope()
            val context = LocalContext.current
            val credentialManager = remember(context) { CredentialManager.create(context) }

            var isSigningInFromProfile by remember { mutableStateOf(false) }
            var profileAuthMessage by remember { mutableStateOf<String?>(null) }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                val user = currentUser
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
                            isSigningIn = isSigningInFromProfile,
                            authActionMessage = profileAuthMessage,
                            onToggleOfflineGoogleBypass = { enable ->
                                scope.launch { prefsRepo.setOfflineGoogleBypassEnabled(enable) }
                            },
                            onSignInWithGoogle = {
                                profileAuthMessage = null
                                isSigningInFromProfile = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isSigningInFromProfile = false
                                        profileAuthMessage = null
                                        scope.launch {
                                            prefsRepo.setGuestModeEnabled(false)
                                            prefsRepo.setOfflineGoogleBypassEnabled(false)
                                        }
                                    },
                                    onAuthError = { msg ->
                                        isSigningInFromProfile = false
                                        profileAuthMessage = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = {
                                        isSigningInFromProfile = false
                                    }
                                )
                            },
                            onSignOut = {
                                signOut(credentialManager = credentialManager, scope = scope) {
                                    scope.launch {
                                        prefsRepo.setOfflineGoogleBypassEnabled(false)
                                        prefsRepo.setGuestModeEnabled(true)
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

@OptIn(ExperimentalMaterial3Api::class)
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
    val valuableStocks by viewModel.valuableStocks.collectAsStateWithLifecycle()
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
    val discoveryFilter by viewModel.discoveryFilter.collectAsStateWithLifecycle()
    val isScanningDiscovery by viewModel.isScanningDiscovery.collectAsStateWithLifecycle()
    val buyQueueSummary by viewModel.buyQueueSummary.collectAsStateWithLifecycle()
    val buyQueueFilter by viewModel.buyQueueFilter.collectAsStateWithLifecycle()
    val isScanningBuyQueues by viewModel.isScanningBuyQueues.collectAsStateWithLifecycle()
    val refreshSeconds by viewModel.refreshIntervalSeconds.collectAsStateWithLifecycle()
    val darkTheme by viewModel.darkThemeEnabled.collectAsStateWithLifecycle()
    val simpleUiMode by viewModel.simpleUiMode.collectAsStateWithLifecycle()
    val backgroundAlertsEnabled by viewModel.backgroundAlertsEnabled.collectAsStateWithLifecycle()
    val useSandbox by viewModel.useSandboxMode.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val isRefreshingSentiment by viewModel.isRefreshingSentiment.collectAsStateWithLifecycle()
    val screenerBacktestResult by viewModel.screenerBacktestResult.collectAsStateWithLifecycle()
    val isRunningScreenerBacktest by viewModel.isRunningScreenerBacktest.collectAsStateWithLifecycle()
    val backupStatusMessage by viewModel.backupStatusMessage.collectAsStateWithLifecycle()
    val customApiConfig by viewModel.customApiConfig.collectAsStateWithLifecycle()
    val customApiTestState by viewModel.customApiTestState.collectAsStateWithLifecycle()
    val dashboardSummary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
    val dashboardIndexSeries by viewModel.dashboardIndexSeries.collectAsStateWithLifecycle()
    val dashboardBoardScope by viewModel.dashboardBoardScope.collectAsStateWithLifecycle()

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

    // 5 primary destinations in RTL floating capsule dock; Settings opens in a top-bar modal sheet
    val tabs = listOf(
        NavTab(R.string.nav_dashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
        NavTab(R.string.nav_market, Icons.AutoMirrored.Filled.ShowChart, Icons.AutoMirrored.Outlined.ShowChart, "nav_market"),
        NavTab(R.string.nav_ai_desk, Icons.Filled.Star, Icons.Outlined.StarBorder, "nav_ai_desk"),
        NavTab(R.string.nav_signals, Icons.Filled.Analytics, Icons.Outlined.Analytics, "nav_signals"),
        NavTab(R.string.nav_radar, Icons.Filled.Newspaper, Icons.Outlined.Newspaper, "nav_news_insider")
    )
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var showProfileSheet by rememberSaveable { mutableStateOf(false) }
    var showEducationSheet by rememberSaveable { mutableStateOf(false) }
    var newsRequestedSubTab by rememberSaveable { mutableStateOf<Int?>(null) }
    var newsRequestedSubTabNonce by rememberSaveable { mutableIntStateOf(0) }
    var showQuickSearch by rememberSaveable { mutableStateOf(false) }

    val readyStocks = (marketState as? MarketUiState.Ready)?.stocks.orEmpty()
    val portfolioSummary = remember(portfolios, activePortfolioId, readyStocks) {
        val activePortfolio = portfolios.firstOrNull { it.id == activePortfolioId } ?: portfolios.firstOrNull()
        val holdings = activePortfolio?.holdings.orEmpty()
        if (holdings.isEmpty()) null else PortfolioValuationEngine.evaluateHoldings(holdings, readyStocks)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val isCompactBar = maxWidth < 410.dp
        val showPortfolioPillInBar = maxWidth >= 460.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                val fin = LocalFinancialColors.current
                val currentTab = tabs[selectedTab.coerceIn(0, tabs.lastIndex)]
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(fin.brandHeader, fin.brandHeaderEnd)
                            )
                        )
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .padding(horizontal = if (isCompactBar) 10.dp else 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (isCompactBar) 4.dp else 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (isCompactBar) 6.dp else 10.dp)
                            ) {
                                if (!isCompactBar) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.White.copy(alpha = 0.13f))
                                            .border(0.8.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = currentTab.selectedIcon,
                                            contentDescription = null,
                                            tint = Color(0xFF4ADE80),
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = stringResource(currentTab.titleRes),
                                            style = if (isCompactBar) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        PulsingLiveDot(
                                            color = if (sessionStatus.phase.shouldAutoPoll) Color(0xFF4ADE80) else Color(0xFFFACC15),
                                            active = sessionStatus.phase.shouldAutoPoll,
                                            size = 7.dp
                                        )
                                    }
                                    Text(
                                        text = "${sessionStatus.phase.titleFa} • ${TseFormatter.toPersianDigits(sessionStatus.tehranTimeLabel)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFC8DCF4),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (portfolioSummary != null && showPortfolioPillInBar) {
                                val todayUp = portfolioSummary.totalTodayPnlRial >= 0L
                                val pillAccent = if (todayUp) Color(0xFF4ADE80) else Color(0xFFFCA5A5)
                                val pillBg = if (todayUp) Color(0x3310B981) else Color(0x33EF4444)
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(50))
                                        .background(pillBg)
                                        .border(0.8.dp, pillAccent.copy(alpha = 0.55f), RoundedCornerShape(50))
                                        .clickable { selectedTab = 2 }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                        .testTag("top_portfolio_summary_pill"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AccountBalanceWallet,
                                        contentDescription = "مشاهده پرتفوی من",
                                        tint = pillAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = TseFormatter.percent(portfolioSummary.totalTodayPnlPct),
                                        fontFamily = VazirmatnFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = pillAccent,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(0.dp)
                            ) {
                                IconButton(
                                    onClick = { showQuickSearch = true },
                                    modifier = Modifier.testTag("global_quick_search_button")
                                ) {
                                    GradientHeaderIcon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = "جستجوی سریع نماد",
                                        brush = Brush.linearGradient(
                                            colors = listOf(Color(0xFF7DD3FC), Color(0xFF2DD4BF))
                                        ),
                                        iconSize = 24.dp
                                    )
                                }

                                IconButton(
                                    onClick = { showEducationSheet = true },
                                    modifier = Modifier.testTag("nav_education")
                                ) {
                                    GradientHeaderIcon(
                                        imageVector = Icons.Rounded.MenuBook,
                                        contentDescription = stringResource(R.string.nav_education),
                                        brush = Brush.linearGradient(
                                            colors = listOf(Color(0xFFFDA4AF), Color(0xFFFB7185))
                                        ),
                                        iconSize = 23.dp
                                    )
                                }

                                IconButton(
                                    onClick = { showProfileSheet = true },
                                    modifier = Modifier.testTag("nav_profile")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (!isGuestUser && !userDisplayName.isNullOrBlank()) {
                                            Text(
                                                text = userDisplayName.trim().first().uppercase(),
                                                fontFamily = VazirmatnFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 19.sp,
                                                color = Color(0xFF4ADE80),
                                                modifier = Modifier
                                                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                                    .drawWithContent {
                                                        drawContent()
                                                        drawRect(
                                                            brush = Brush.linearGradient(
                                                                colors = listOf(Color(0xFF86EFAC), Color(0xFF2DD4BF))
                                                            ),
                                                            blendMode = BlendMode.SrcIn
                                                        )
                                                    }
                                            )
                                        } else {
                                            GradientHeaderIcon(
                                                imageVector = Icons.Rounded.AccountCircle,
                                                contentDescription = stringResource(R.string.nav_profile),
                                                brush = Brush.linearGradient(
                                                    colors = if (isGuestUser) {
                                                        listOf(Color(0xFFDDD6FE), Color(0xFF60A5FA))
                                                    } else {
                                                        listOf(Color(0xFF86EFAC), Color(0xFF2DD4BF))
                                                    }
                                                ),
                                                iconSize = 26.dp
                                            )
                                        }
                                        if (!isGuestUser) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF4ADE80))
                                            )
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = { showSettingsSheet = true },
                                    modifier = Modifier.testTag("nav_settings")
                                ) {
                                    GradientHeaderIcon(
                                        imageVector = Icons.Rounded.Settings,
                                        contentDescription = stringResource(R.string.nav_settings),
                                        brush = Brush.linearGradient(
                                            colors = listOf(Color(0xFFFDE68A), Color(0xFFF59E0B))
                                        ),
                                        iconSize = 24.dp
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.5.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            fin.mintAccent.copy(alpha = 0.35f),
                                            fin.mintAccent,
                                            MaterialTheme.colorScheme.primary
                                        )
                                    )
                                )
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    val fin = LocalFinancialColors.current
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shadowElevation = 8.dp,
                            tonalElevation = 0.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, fin.border, RoundedCornerShape(26.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                tabs.forEachIndexed { idx, tab ->
                                    val selected = selectedTab == idx
                                    val activeBlue = MaterialTheme.colorScheme.primary
                                    val pillBg by animateColorAsState(
                                        targetValue = if (selected) activeBlue.copy(alpha = 0.14f) else Color.Transparent,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        label = "dock_pill_bg_$idx"
                                    )
                                    val contentTint by animateColorAsState(
                                        targetValue = if (selected) activeBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                        animationSpec = tween(durationMillis = 160),
                                        label = "dock_tint_$idx"
                                    )
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable { selectedTab = idx }
                                            .padding(vertical = 4.dp, horizontal = 4.dp)
                                            .testTag(tab.tag),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .background(pillBg)
                                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = stringResource(tab.titleRes),
                                                    tint = contentTint,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Text(
                                                text = when (idx) {
                                                    0 -> "داشبورد"
                                                    1 -> "بازار"
                                                    2 -> "دیده‌بان"
                                                    3 -> "ارزنده‌ها"
                                                    else -> "کدال"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = contentTint
                                            )
                                    }
                                }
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
                    .background(MaterialTheme.colorScheme.background)
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        tabs.forEachIndexed { idx, tab ->
                            val selected = selectedTab == idx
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
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = fin.blueSurface,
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
                            directionalTabTransition(
                                isForward = targetState > initialState,
                                isRtl = true
                            )
                        },
                        label = "main_tab_transition"
                    ) { tabIdx ->
                        when (tabIdx) {
                            0 -> MarketOverviewDashboardScreen(
                                marketState = marketState,
                                dashboardSummary = dashboardSummary,
                                indexSeries = dashboardIndexSeries,
                                selectedScope = dashboardBoardScope,
                                sessionStatus = sessionStatus,
                                refreshIntervalSeconds = refreshSeconds,
                                isRefreshing = isRefreshing,
                                onSelectScope = viewModel::selectDashboardBoardScope,
                                onRefresh = { viewModel.refreshMarket(showLoadingOnEmpty = false) },
                                onRetryLive = viewModel::retryLiveConnection,
                                onEnterSandbox = viewModel::switchToSandboxMode,
                                onOpenSymbol = viewModel::openSymbolDetail,
                                onNavigateToMarketList = { filter, sort ->
                                    viewModel.selectMarketFilter(filter)
                                    viewModel.selectMarketSort(sort)
                                    selectedTab = 1
                                },
                                onOpenSettings = { showSettingsSheet = true },
                                modifier = contentModifier
                            )
                            1 -> MarketPulseScreen(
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
                                onOpenSettings = { showSettingsSheet = true },
                                onOpenIpoRadar = {
                                    newsRequestedSubTab = 2
                                    newsRequestedSubTabNonce += 1
                                    selectedTab = 4
                                },
                                modifier = contentModifier,
                                pinnedCodes = pinnedCodes,
                                onTogglePin = viewModel::togglePinnedSymbol,
                                activeSort = marketSort,
                                onSortSelect = viewModel::selectMarketSort,
                                isRefreshingSentiment = isRefreshingSentiment,
                                onRefreshSentiment = viewModel::refreshMarketSentiment,
                                simpleUiMode = simpleUiMode,
                                onToggleSimpleUiMode = viewModel::setSimpleUiMode
                            )
                            2 -> WatchlistAndAiScreen(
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
                            3 -> SignalsScreen(
                                marketState = marketState,
                                valuableStocks = valuableStocks,
                                activeFilter = discoveryFilter,
                                isScanningDiscovery = isScanningDiscovery,
                                onRunDeepDiscoveryScan = { viewModel.runDeepValueDiscoveryScan(force = true) },
                                buyQueueSummary = buyQueueSummary,
                                buyQueueFilter = buyQueueFilter,
                                isScanningBuyQueues = isScanningBuyQueues,
                                onSelectBuyQueueFilter = viewModel::selectBuyQueueFilter,
                                onRunBuyQueueDeepScan = { viewModel.runBuyQueueDeepScan(force = true) },
                                customScreeners = customScreeners,
                                selectedScreenerId = selectedScreenerId,
                                screenerMatchedStocks = screenerMatchedStocks,
                                screenerBacktestResult = screenerBacktestResult,
                                isRunningScreenerBacktest = isRunningScreenerBacktest,
                                onRunScreenerBacktest = viewModel::runActiveScreenerBacktest,
                                watchlistCodes = watchlistCodes,
                                isRefreshing = isRefreshing,
                                onRefresh = { viewModel.refreshMarket(showLoadingOnEmpty = false) },
                                onFilterSelect = viewModel::selectDiscoveryFilter,
                                onSelectScreener = viewModel::selectCustomScreener,
                                onSaveScreener = viewModel::saveCustomScreener,
                                onDeleteScreener = viewModel::deleteCustomScreener,
                                onToggleWatchlist = viewModel::toggleWatchlist,
                                onRetryLive = viewModel::retryLiveConnection,
                                onEnterSandbox = viewModel::switchToSandboxMode,
                                onOpenSymbol = viewModel::openSymbolDetail,
                                onOpenSettings = { showSettingsSheet = true },
                                simpleUiMode = simpleUiMode,
                                modifier = contentModifier
                            )
                            else -> NewsAndInsiderScreen(
                                marketState = marketState,
                                isRefreshing = isRefreshing,
                                onRefreshNews = viewModel::refreshNewsNow,
                                onRetryLive = viewModel::retryLiveConnection,
                                onEnterSandbox = viewModel::switchToSandboxMode,
                                onOpenSymbol = viewModel::openSymbolDetail,
                                onOpenSettings = { showSettingsSheet = true },
                                requestedSubTab = newsRequestedSubTab,
                                requestedSubTabNonce = newsRequestedSubTabNonce,
                                modifier = contentModifier
                            )
                        }
                    }
                }
            }
        }
    }

    if (showProfileSheet) {
        BackHandler { showProfileSheet = false }
        val profileSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showProfileSheet = false },
            sheetState = profileSheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.nav_profile),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = { showProfileSheet = false },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("close_profile_sheet")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "بستن پروفایل کاربری")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                UserProfileContent(
                    userDisplayName = userDisplayName,
                    userEmail = userEmail,
                    isGuestUser = isGuestUser,
                    isLocalOnlyMode = isLocalOnlyMode,
                    offlineGoogleBypass = offlineGoogleBypass,
                    isSigningIn = isSigningIn,
                    authActionMessage = authActionMessage,
                    syncErrorMessage = syncErrorMessage,
                    watchlistCount = watchlistCodes.size,
                    portfoliosCount = portfolios.size,
                    alertRulesCount = alertRules.size,
                    journalCount = tradeJournal.size,
                    onSignInWithGoogle = onSignInWithGoogle,
                    onSignOut = onSignOut,
                    onToggleOfflineGoogleBypass = onToggleOfflineGoogleBypass,
                    onDismissSyncError = viewModel::clearSyncError,
                    onOpenSettings = {
                        showProfileSheet = false
                        showSettingsSheet = true
                    },
                    onOpenEducation = {
                        showProfileSheet = false
                        showEducationSheet = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 640.dp)
                )
            }
        }
    }

    if (showEducationSheet) {
        BackHandler { showEducationSheet = false }
        val educationSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showEducationSheet = false },
            sheetState = educationSheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.nav_education),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = { showEducationSheet = false },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("close_education_sheet")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "بستن بخش آموزش")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                EducationScreen(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 680.dp)
                )
            }
        }
    }

    if (showSettingsSheet) {
        BackHandler { showSettingsSheet = false }
        val settingsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = settingsSheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.nav_settings),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = { showSettingsSheet = false },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("close_settings_sheet")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "بستن تنظیمات")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsScreen(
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
                    simpleUiMode = simpleUiMode,
                    onToggleSimpleUiMode = viewModel::setSimpleUiMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 680.dp)
                )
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
        shape = RoundedCornerShape(22.dp),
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
                        shape = RoundedCornerShape(14.dp),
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
                        shape = RoundedCornerShape(14.dp),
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
                            shape = RoundedCornerShape(12.dp),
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
                        shape = RoundedCornerShape(14.dp),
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
                                                fontFamily = VazirmatnFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                            Text(
                                                text = TseFormatter.percent(stock.lastChangePct),
                                                fontFamily = VazirmatnFamily,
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
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .testTag("quick_analyze_${stock.symbol}")
                                        ) {
                                            Icon(Icons.Outlined.Analytics, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text("تحلیل", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        FilledTonalButton(
                                            onClick = { onToggleWatchlist(stock) },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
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
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        FilledTonalButton(
                                            onClick = {
                                                portfolioTarget = stock
                                                quickSharesText = ""
                                                quickPriceText = stock.lastPrice.takeIf { it > 0L }?.toString().orEmpty()
                                            },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .testTag("quick_portfolio_${stock.symbol}")
                                        ) {
                                            Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text("+ پرتفوی", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

@Composable
private fun GradientHeaderIcon(
    imageVector: ImageVector,
    contentDescription: String,
    brush: Brush,
    iconSize: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = Color.White,
        modifier = modifier
            .size(iconSize)
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                drawRect(brush = brush, blendMode = BlendMode.SrcIn)
            }
    )
}
