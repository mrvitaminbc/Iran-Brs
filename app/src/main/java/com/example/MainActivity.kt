package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.MarketPulseScreen
import com.example.ui.screens.NewsAndInsiderScreen
import com.example.ui.screens.SignalsScreen
import com.example.ui.screens.SymbolDetailScreen
import com.example.ui.screens.WatchlistAndAiScreen
import com.example.ui.theme.TseSignalTheme
import com.example.ui.viewmodel.DetailUiState
import com.example.ui.viewmodel.MarketViewModel

private data class NavTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MarketViewModel = viewModel()
            val darkTheme by viewModel.darkThemeEnabled.collectAsStateWithLifecycle()

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                TseSignalTheme(darkTheme = darkTheme) {
                    TseSignalAppRoot(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
fun TseSignalAppRoot(viewModel: MarketViewModel) {
    val marketState by viewModel.marketState.collectAsStateWithLifecycle()
    val sessionStatus by viewModel.sessionStatus.collectAsStateWithLifecycle()
    val filteredStocks by viewModel.filteredStocks.collectAsStateWithLifecycle()
    val filteredSignals by viewModel.filteredSignals.collectAsStateWithLifecycle()
    val detailState by viewModel.detailState.collectAsStateWithLifecycle()
    val marketAiState by viewModel.marketAiState.collectAsStateWithLifecycle()
    val symbolAiState by viewModel.symbolAiState.collectAsStateWithLifecycle()
    val peerCompareAiState by viewModel.peerCompareAiState.collectAsStateWithLifecycle()
    val watchlistCodes by viewModel.watchlistCodes.collectAsStateWithLifecycle()
    val alertRules by viewModel.alertRules.collectAsStateWithLifecycle()
    val customScreeners by viewModel.customScreeners.collectAsStateWithLifecycle()
    val selectedScreenerId by viewModel.selectedScreenerId.collectAsStateWithLifecycle()
    val screenerMatchedStocks by viewModel.screenerMatchedStocks.collectAsStateWithLifecycle()
    val portfolioCapitalRial by viewModel.portfolioCapitalRial.collectAsStateWithLifecycle()
    val riskPerTradePct by viewModel.riskPerTradePct.collectAsStateWithLifecycle()
    val tradeJournal by viewModel.tradeJournal.collectAsStateWithLifecycle()
    val journalSummary by viewModel.journalSummary.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val marketFilter by viewModel.marketFilter.collectAsStateWithLifecycle()
    val selectedSector by viewModel.selectedSector.collectAsStateWithLifecycle()
    val signalFilter by viewModel.signalFilter.collectAsStateWithLifecycle()
    val refreshSeconds by viewModel.refreshIntervalSeconds.collectAsStateWithLifecycle()
    val darkTheme by viewModel.darkThemeEnabled.collectAsStateWithLifecycle()
    val backgroundAlertsEnabled by viewModel.backgroundAlertsEnabled.collectAsStateWithLifecycle()
    val useSandbox by viewModel.useSandboxMode.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()

    if (detailState !is DetailUiState.Closed) {
        SymbolDetailScreen(
            detailState = detailState,
            watchlistCodes = watchlistCodes,
            symbolAiState = symbolAiState,
            portfolioCapitalRial = portfolioCapitalRial,
            riskPerTradePct = riskPerTradePct,
            onBack = viewModel::closeSymbolDetail,
            onToggleWatchlist = viewModel::toggleWatchlist,
            onLogTradeJournal = viewModel::logTradeJournal,
            onAskSymbolAi = viewModel::requestSymbolAiAnalysis
        )
        return
    }

    val tabs = listOf(
        NavTab(R.string.nav_market, Icons.Filled.ShowChart, Icons.Outlined.ShowChart, "nav_market"),
        NavTab(R.string.nav_signals, Icons.Filled.Analytics, Icons.Outlined.Analytics, "nav_signals"),
        NavTab(R.string.nav_radar, Icons.Filled.Newspaper, Icons.Outlined.Newspaper, "nav_news_insider"),
        NavTab(R.string.nav_ai_desk, Icons.Filled.Star, Icons.Outlined.StarBorder, "nav_ai_desk")
    )
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        tabs.forEachIndexed { idx, tab ->
                            val selected = selectedTab == idx
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes), maxLines = 1) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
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
                        .widthIn(max = 840.dp)

                    when (selectedTab) {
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
                            modifier = contentModifier
                        )
                        1 -> SignalsScreen(
                            marketState = marketState,
                            signals = filteredSignals,
                            activeFilter = signalFilter,
                            customScreeners = customScreeners,
                            selectedScreenerId = selectedScreenerId,
                            screenerMatchedStocks = screenerMatchedStocks,
                            watchlistCodes = watchlistCodes,
                            onFilterSelect = viewModel::selectSignalFilter,
                            onSelectScreener = viewModel::selectCustomScreener,
                            onSaveScreener = viewModel::saveCustomScreener,
                            onDeleteScreener = viewModel::deleteCustomScreener,
                            onToggleWatchlist = viewModel::toggleWatchlist,
                            onRetryLive = viewModel::retryLiveConnection,
                            onEnterSandbox = viewModel::switchToSandboxMode,
                            onOpenSymbol = viewModel::openSymbolDetail,
                            modifier = contentModifier
                        )
                        2 -> NewsAndInsiderScreen(
                            marketState = marketState,
                            isRefreshing = isRefreshing,
                            onRefreshNews = viewModel::refreshNewsNow,
                            onRetryLive = viewModel::retryLiveConnection,
                            onEnterSandbox = viewModel::switchToSandboxMode,
                            onOpenSymbol = viewModel::openSymbolDetail,
                            modifier = contentModifier
                        )
                        else -> WatchlistAndAiScreen(
                            marketState = marketState,
                            watchlistCodes = watchlistCodes,
                            alertRules = alertRules,
                            aiState = marketAiState,
                            peerCompareAiState = peerCompareAiState,
                            portfolioCapitalRial = portfolioCapitalRial,
                            riskPerTradePct = riskPerTradePct,
                            tradeJournal = tradeJournal,
                            journalSummary = journalSummary,
                            refreshSeconds = refreshSeconds,
                            darkThemeEnabled = darkTheme,
                            backgroundAlertsEnabled = backgroundAlertsEnabled,
                            useSandboxMode = useSandbox,
                            onRequestAiBriefing = viewModel::requestMarketAiBriefing,
                            onCompareSymbolsAi = viewModel::requestPeerComparisonAi,
                            onUpdatePortfolioSettings = viewModel::setPortfolioSettings,
                            onCloseTradeJournal = viewModel::closeTradeJournal,
                            onDeleteTradeJournal = viewModel::deleteTradeJournal,
                            onToggleWatchlist = viewModel::toggleWatchlist,
                            onOpenSymbol = viewModel::openSymbolDetail,
                            onSelectRefreshInterval = viewModel::setRefreshInterval,
                            onToggleTheme = viewModel::toggleTheme,
                            onToggleBackgroundAlerts = viewModel::setBackgroundAlertsEnabled,
                            onAddAlertRule = { code, sym -> viewModel.upsertAlertRule(code, sym) },
                            onDeleteAlertRule = viewModel::deleteAlertRule,
                            onSwitchToSandbox = viewModel::switchToSandboxMode,
                            onRetryLive = viewModel::retryLiveConnection,
                            modifier = contentModifier
                        )
                    }
                }
            }
        }
    }
}
