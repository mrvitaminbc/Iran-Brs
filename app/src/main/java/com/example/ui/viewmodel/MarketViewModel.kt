package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiAnalysisRepository
import com.example.data.ai.PlaceholderAiAnalysisRepository
import com.example.data.local.AlertRuleEntity
import com.example.data.local.CustomScreenerRuleEntity
import com.example.data.local.MarketCacheDatabase
import com.example.data.local.TradeJournalEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.repository.DataSourceMode
import com.example.data.repository.MarketRepository
import com.example.data.remote.MarketNewsParser
import com.example.domain.MarketClock
import com.example.domain.MarketSessionStatus
import com.example.domain.OptionsAndEtfAnalyzer
import com.example.domain.PositionSizingCalculator
import com.example.domain.ScreenerEngine
import com.example.domain.SignalAndRadarEngine
import com.example.model.BlockTradeItem
import com.example.model.CustomScreenerStrategy
import com.example.model.JournalPerformanceSummary
import com.example.model.JournalTradeStatus
import com.example.model.MacroTicker
import com.example.model.MarketBoard
import com.example.model.MarketNewsItem
import com.example.model.MarketOverview
import com.example.model.OptionsMarketSummary
import com.example.model.PreNewsAnomaly
import com.example.model.ScreenerCondition
import com.example.model.SectorRotationStat
import com.example.model.SignalType
import com.example.model.StockFullAnalysis
import com.example.model.StockSnapshot
import com.example.model.TradeJournalRecord
import com.example.worker.MarketAlertWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class MarketFilter(val titleFa: String) {
    ALL("همه نمادها"),
    BOURSE("بورس"),
    FARABOURSE("فرابورس"),
    ETF("صندوق‌ها و NAV"),
    SMART_MONEY("ورود پول هوشمند"),
    CODE_TO_CODE("کدبه‌کد / صف‌شکنی"),
    BUY_QUEUE("صف خرید")
}

enum class SignalFilter(val titleFa: String) {
    ALL("همه سیگنال‌ها"),
    GOLDEN("سیگنال‌های ممتاز (A+ / A)"),
    STRONG_BUY("خرید قوی"),
    BUY("خرید"),
    SELL("فروش"),
    STRONG_SELL("فروش قوی")
}

sealed interface MarketUiState {
    data object Loading : MarketUiState
    data class Ready(
        val overview: MarketOverview,
        val stocks: List<StockSnapshot>,
        val sectors: List<SectorRotationStat> = emptyList(),
        val news: List<MarketNewsItem> = emptyList(),
        val preNewsAnomalies: List<PreNewsAnomaly> = emptyList(),
        val macroTickers: List<MacroTicker> = emptyList(),
        val optionsSummary: OptionsMarketSummary = OptionsAndEtfAnalyzer.summarizeOptions(emptyList()),
        val blockTrades: List<BlockTradeItem> = emptyList(),
        val sourceMode: DataSourceMode,
        val lastRefreshedMillis: Long,
        val isDeltaUpdate: Boolean = false
    ) : MarketUiState
    data class Error(val message: String) : MarketUiState
}

sealed interface DetailUiState {
    data object Closed : DetailUiState
    data class Loading(val snapshot: StockSnapshot) : DetailUiState
    data class Ready(val analysis: StockFullAnalysis) : DetailUiState
    data class Error(val snapshot: StockSnapshot, val message: String) : DetailUiState
}

sealed interface AiPanelState {
    data object Idle : AiPanelState
    data object Loading : AiPanelState
    data class Ready(val text: String, val isSamplePlaceholder: Boolean) : AiPanelState
}

class MarketViewModel(application: Application) : AndroidViewModel(application) {

    private val cacheDb = MarketCacheDatabase.getInstance(application.applicationContext)
    private val cacheDao = cacheDb.marketCacheDao()
    private val repository = MarketRepository(cacheDao = cacheDao)
    private val prefs = UserPreferencesRepository(application.applicationContext)
    private val aiRepository: AiAnalysisRepository = PlaceholderAiAnalysisRepository()

    private val _marketState = MutableStateFlow<MarketUiState>(MarketUiState.Loading)
    val marketState: StateFlow<MarketUiState> = _marketState.asStateFlow()

    private val _sessionStatus = MutableStateFlow(MarketClock.currentStatus())
    val sessionStatus: StateFlow<MarketSessionStatus> = _sessionStatus.asStateFlow()

    private val _detailState = MutableStateFlow<DetailUiState>(DetailUiState.Closed)
    val detailState: StateFlow<DetailUiState> = _detailState.asStateFlow()

    private val _marketAiState = MutableStateFlow<AiPanelState>(AiPanelState.Idle)
    val marketAiState: StateFlow<AiPanelState> = _marketAiState.asStateFlow()

    private val _symbolAiState = MutableStateFlow<AiPanelState>(AiPanelState.Idle)
    val symbolAiState: StateFlow<AiPanelState> = _symbolAiState.asStateFlow()

    private val _peerCompareAiState = MutableStateFlow<AiPanelState>(AiPanelState.Idle)
    val peerCompareAiState: StateFlow<AiPanelState> = _peerCompareAiState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _marketFilter = MutableStateFlow(MarketFilter.ALL)
    val marketFilter: StateFlow<MarketFilter> = _marketFilter.asStateFlow()

    private val _selectedSector = MutableStateFlow<String?>(null)
    val selectedSector: StateFlow<String?> = _selectedSector.asStateFlow()

    private val _signalFilter = MutableStateFlow(SignalFilter.ALL)
    val signalFilter: StateFlow<SignalFilter> = _signalFilter.asStateFlow()

    private val _selectedScreenerId = MutableStateFlow<Long>(-1L)
    val selectedScreenerId: StateFlow<Long> = _selectedScreenerId.asStateFlow()

    private val _useSandboxMode = MutableStateFlow(false)
    val useSandboxMode: StateFlow<Boolean> = _useSandboxMode.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _remoteSearchResults = MutableStateFlow<List<StockSnapshot>>(emptyList())
    private var searchJob: Job? = null

    val watchlistCodes: StateFlow<Set<String>> = prefs.watchlistCodes.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        UserPreferencesRepository.DEFAULT_WATCHLIST
    )

    val refreshIntervalSeconds: StateFlow<Int> = prefs.refreshIntervalSeconds.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        30
    )

    val darkThemeEnabled: StateFlow<Boolean> = prefs.darkThemeEnabled.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        true
    )

    val backgroundAlertsEnabled: StateFlow<Boolean> = prefs.backgroundAlertsEnabled.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        false
    )

    val portfolioCapitalRial: StateFlow<Long> = prefs.portfolioCapitalRial.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        1_000_000_000L
    )

    val riskPerTradePct: StateFlow<Double> = prefs.riskPerTradePct.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        2.0
    )

    val alertRules: StateFlow<List<AlertRuleEntity>> = cacheDao.observeAlertRules().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )

    val customScreeners: StateFlow<List<CustomScreenerStrategy>> = cacheDao.observeCustomScreeners()
        .map { entities ->
            val userDefined = entities.map { e ->
                CustomScreenerStrategy(
                    id = e.id,
                    name = e.name,
                    conditions = ScreenerEngine.deserializeConditions(e.conditionsJson),
                    onlyCodeToCode = e.onlyCodeToCode,
                    excludeLowLiquidity = e.excludeLowLiquidity
                )
            }
            userDefined + ScreenerEngine.defaultPresets()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScreenerEngine.defaultPresets())

    val tradeJournal: StateFlow<List<TradeJournalRecord>> = cacheDao.observeTradeJournal()
        .map { entities ->
            entities.map { e ->
                TradeJournalRecord(
                    id = e.id,
                    insCode = e.insCode,
                    symbol = e.symbol,
                    shares = e.shares,
                    entryPrice = e.entryPrice,
                    stopLossPrice = e.stopLossPrice,
                    targetPrice = e.targetPrice,
                    exitPrice = e.exitPrice,
                    status = if (e.status == "CLOSED") JournalTradeStatus.CLOSED else JournalTradeStatus.OPEN,
                    note = e.note,
                    openedAtMillis = e.openedAtMillis,
                    closedAtMillis = e.closedAtMillis
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val journalSummary: StateFlow<JournalPerformanceSummary> = combine(
        tradeJournal,
        _marketState,
        portfolioCapitalRial
    ) { trades, state, capital ->
        val priceMap = if (state is MarketUiState.Ready) {
            state.stocks.associate { it.insCode to it.lastPrice }
        } else emptyMap()
        PositionSizingCalculator.summarizeJournal(trades, priceMap, capital)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        JournalPerformanceSummary(0, 0, 0.0, 0L, 0L, listOf(1_000_000_000.0, 1_000_000_000.0))
    )

    val screenerMatchedStocks: StateFlow<List<StockSnapshot>> = combine(
        _marketState,
        customScreeners,
        _selectedScreenerId
    ) { state, strategies, selectedId ->
        if (state !is MarketUiState.Ready) return@combine emptyList()
        val active = strategies.firstOrNull { it.id == selectedId } ?: strategies.firstOrNull() ?: return@combine emptyList()
        ScreenerEngine.filterStocks(state.stocks, active)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredStocks: StateFlow<List<StockSnapshot>> = combine(
        _marketState,
        _searchQuery,
        _marketFilter,
        _selectedSector,
        _remoteSearchResults
    ) { state, query, filter, sectorFilter, remoteHits ->
        if (state !is MarketUiState.Ready) return@combine emptyList()
        val q = query.trim()
        val combinedList = if (q.length >= 2 && remoteHits.isNotEmpty()) {
            val existingIds = state.stocks.mapTo(HashSet()) { it.insCode }
            state.stocks + remoteHits.filter { it.insCode !in existingIds }
        } else {
            state.stocks
        }
        combinedList.filter { stock ->
            val matchesQuery = q.isEmpty() ||
                stock.symbol.contains(q, ignoreCase = true) ||
                stock.name.contains(q, ignoreCase = true) ||
                stock.sectorName.contains(q, ignoreCase = true)

            val matchesSector = sectorFilter == null || stock.sectorName == sectorFilter

            val matchesFilter = when (filter) {
                MarketFilter.ALL -> true
                MarketFilter.BOURSE -> stock.board == MarketBoard.BOURSE
                MarketFilter.FARABOURSE -> stock.board == MarketBoard.FARABOURSE
                MarketFilter.ETF -> stock.board == MarketBoard.ETF
                MarketFilter.SMART_MONEY -> stock.clientFlow.buyerPowerRatio >= 1.5 && stock.clientFlow.netIndividualMoneyRial > 0
                MarketFilter.CODE_TO_CODE -> stock.isCodeToCodeBullish || stock.isQueueBreakDetected
                MarketFilter.BUY_QUEUE -> stock.isBuyQueue
            }
            matchesQuery && matchesSector && matchesFilter
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredSignals: StateFlow<List<StockSnapshot>> = combine(
        _marketState,
        _signalFilter
    ) { state, filter ->
        if (state !is MarketUiState.Ready) return@combine emptyList()
        state.stocks.filter { stock ->
            when (filter) {
                SignalFilter.ALL -> stock.signal.signalType != SignalType.NEUTRAL
                SignalFilter.GOLDEN -> stock.signal.signalType != SignalType.NEUTRAL &&
                    !stock.isLowLiquidity &&
                    (stock.signal.convictionGrade == "A+" || stock.signal.convictionGrade == "A")
                SignalFilter.STRONG_BUY -> stock.signal.signalType == SignalType.STRONG_BUY
                SignalFilter.BUY -> stock.signal.signalType == SignalType.BUY || stock.signal.signalType == SignalType.STRONG_BUY
                SignalFilter.SELL -> stock.signal.signalType == SignalType.SELL || stock.signal.signalType == SignalType.STRONG_SELL
                SignalFilter.STRONG_SELL -> stock.signal.signalType == SignalType.STRONG_SELL
            }
        }.sortedWith(
            compareByDescending<StockSnapshot> {
                when (it.signal.convictionGrade) {
                    "A+" -> 3
                    "A" -> 2
                    "B" -> 1
                    else -> 0
                }
            }.thenByDescending {
                if (filter == SignalFilter.SELL || filter == SignalFilter.STRONG_SELL) 100 - it.signal.score
                else it.signal.score
            }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var refreshLoopJob: Job? = null

    init {
        refreshMarket(showLoadingOnEmpty = true)
        startAutoRefreshLoop()
    }

    private fun startAutoRefreshLoop() {
        refreshLoopJob?.cancel()
        refreshLoopJob = viewModelScope.launch {
            refreshIntervalSeconds.collect { interval ->
                if (interval <= 0) return@collect
                while (isActive) {
                    delay(interval * 1000L)
                    val clock = MarketClock.currentStatus()
                    _sessionStatus.value = clock
                    if (_marketState.value is MarketUiState.Ready && !_useSandboxMode.value && clock.phase.shouldAutoPoll) {
                        refreshMarket(showLoadingOnEmpty = false)
                    }
                }
            }
        }
    }

    fun refreshMarket(showLoadingOnEmpty: Boolean = false) {
        viewModelScope.launch {
            _sessionStatus.value = MarketClock.currentStatus()
            if (showLoadingOnEmpty && _marketState.value !is MarketUiState.Ready) {
                _marketState.value = MarketUiState.Loading
            }
            _isRefreshing.value = true
            try {
                val bundle = repository.fetchMarketFeed(useSandbox = _useSandboxMode.value)
                _marketState.value = MarketUiState.Ready(
                    overview = bundle.overview,
                    stocks = bundle.stocks,
                    sectors = bundle.sectors,
                    news = bundle.news,
                    preNewsAnomalies = bundle.preNewsAnomalies,
                    macroTickers = bundle.macroTickers,
                    optionsSummary = bundle.optionsSummary,
                    blockTrades = bundle.blockTrades,
                    sourceMode = bundle.sourceMode,
                    lastRefreshedMillis = System.currentTimeMillis(),
                    isDeltaUpdate = bundle.isDeltaUpdate
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_marketState.value !is MarketUiState.Ready) {
                    _marketState.value = MarketUiState.Error(
                        e.localizedMessage ?: "خطا در دریافت داده‌های لحظه‌ای بورس"
                    )
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun refreshNewsNow() {
        val current = _marketState.value as? MarketUiState.Ready
        if (current == null || _useSandboxMode.value) {
            refreshMarket(showLoadingOnEmpty = false)
            return
        }
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                val rawNews = repository.fetchMarketRawNews(forceRefresh = true)
                val matchedNews = MarketNewsParser.enrichAndMatchNews(rawNews, current.stocks)
                val updatedStocks = SignalAndRadarEngine.applyNewsAndConvictionEnrichment(current.stocks, matchedNews)
                val anomalies = SignalAndRadarEngine.detectPreNewsAnomalies(updatedStocks, matchedNews)
                _marketState.value = current.copy(
                    stocks = updatedStocks,
                    news = matchedNews,
                    preNewsAnomalies = anomalies,
                    lastRefreshedMillis = System.currentTimeMillis()
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep existing state silently on transient RSS timeout
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun switchToSandboxMode() {
        _useSandboxMode.value = true
        refreshMarket(showLoadingOnEmpty = true)
    }

    fun retryLiveConnection() {
        _useSandboxMode.value = false
        _marketState.value = MarketUiState.Loading
        refreshMarket(showLoadingOnEmpty = true)
    }

    fun updateSearchQuery(q: String) {
        _searchQuery.value = q
        searchJob?.cancel()
        val trimmed = q.trim()
        if (trimmed.length < 2 || _useSandboxMode.value) {
            _remoteSearchResults.value = emptyList()
            return
        }
        searchJob = viewModelScope.launch {
            delay(450)
            val hits = runCatching { repository.searchLiveSymbol(trimmed) }.getOrDefault(emptyList())
            _remoteSearchResults.value = hits
        }
    }

    fun selectMarketFilter(filter: MarketFilter) {
        _marketFilter.value = filter
    }

    fun selectSectorFilter(sectorName: String?) {
        _selectedSector.value = if (_selectedSector.value == sectorName) null else sectorName
    }

    fun selectSignalFilter(filter: SignalFilter) {
        _signalFilter.value = filter
    }

    fun selectCustomScreener(id: Long) {
        _selectedScreenerId.value = id
    }

    fun saveCustomScreener(
        name: String,
        conditions: List<ScreenerCondition>,
        onlyCodeToCode: Boolean
    ) {
        if (name.isBlank() || conditions.isEmpty()) return
        viewModelScope.launch {
            val id = cacheDao.upsertCustomScreener(
                CustomScreenerRuleEntity(
                    name = name.trim(),
                    conditionsJson = ScreenerEngine.serializeConditions(conditions),
                    onlyCodeToCode = onlyCodeToCode,
                    excludeLowLiquidity = true
                )
            )
            _selectedScreenerId.value = id
        }
    }

    fun deleteCustomScreener(id: Long) {
        if (id <= 0L) return
        viewModelScope.launch {
            cacheDao.deleteCustomScreener(id)
            if (_selectedScreenerId.value == id) {
                _selectedScreenerId.value = -1L
            }
        }
    }

    fun setPortfolioSettings(capitalRial: Long, riskPct: Double) {
        viewModelScope.launch {
            prefs.setPortfolioSettings(capitalRial, riskPct)
        }
    }

    fun logTradeJournal(
        snapshot: StockSnapshot,
        shares: Long,
        entryPrice: Long,
        stopLoss: Long,
        targetPrice: Long,
        note: String = ""
    ) {
        if (shares <= 0L || entryPrice <= 0L) return
        viewModelScope.launch {
            cacheDao.upsertTradeJournal(
                TradeJournalEntity(
                    insCode = snapshot.insCode,
                    symbol = snapshot.symbol,
                    shares = shares,
                    entryPrice = entryPrice,
                    stopLossPrice = stopLoss,
                    targetPrice = targetPrice,
                    status = "OPEN",
                    note = note.trim(),
                    openedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun closeTradeJournal(id: Long, exitPrice: Long) {
        if (id <= 0L || exitPrice <= 0L) return
        viewModelScope.launch {
            cacheDao.closeTradeJournalEntry(id, exitPrice, System.currentTimeMillis())
        }
    }

    fun deleteTradeJournal(id: Long) {
        if (id <= 0L) return
        viewModelScope.launch {
            cacheDao.deleteTradeJournalEntry(id)
        }
    }

    fun toggleWatchlist(insCode: String) {
        viewModelScope.launch {
            prefs.toggleWatchlist(insCode)
        }
    }

    fun setRefreshInterval(seconds: Int) {
        viewModelScope.launch {
            prefs.setRefreshInterval(seconds)
        }
    }

    fun toggleTheme(dark: Boolean) {
        viewModelScope.launch {
            prefs.setDarkTheme(dark)
        }
    }

    fun setBackgroundAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setBackgroundAlertsEnabled(enabled)
            if (enabled) {
                // Ensure watchlist symbols have default alert rules when enabled
                val readyStocks = (_marketState.value as? MarketUiState.Ready)?.stocks.orEmpty()
                val stockMap = readyStocks.associateBy { it.insCode }
                val existingCodes = alertRules.value.mapTo(HashSet()) { it.insCode }
                watchlistCodes.value.forEach { code ->
                    if (code !in existingCodes) {
                        val sym = stockMap[code]?.symbol ?: code
                        cacheDao.upsertAlertRule(AlertRuleEntity(insCode = code, symbol = sym))
                    }
                }
                MarketAlertWorker.schedule(getApplication())
            } else {
                MarketAlertWorker.cancel(getApplication())
            }
        }
    }

    fun upsertAlertRule(insCode: String, symbol: String, minPumpScore: Int = 65, minSignalScore: Int = 72) {
        viewModelScope.launch {
            cacheDao.upsertAlertRule(
                AlertRuleEntity(
                    insCode = insCode,
                    symbol = symbol,
                    minPumpScore = minPumpScore,
                    minSignalScore = minSignalScore,
                    notifyOnQueueBreak = true,
                    enabled = true
                )
            )
        }
    }

    fun deleteAlertRule(insCode: String) {
        viewModelScope.launch {
            cacheDao.deleteAlertRule(insCode)
        }
    }

    fun openSymbolDetail(snapshot: StockSnapshot) {
        _symbolAiState.value = AiPanelState.Idle
        _detailState.value = DetailUiState.Loading(snapshot)
        viewModelScope.launch {
            try {
                val full = repository.fetchSymbolFullAnalysis(snapshot, _useSandboxMode.value)
                _detailState.value = DetailUiState.Ready(full)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _detailState.value = DetailUiState.Error(
                    snapshot,
                    e.localizedMessage ?: "خطا در دریافت تاریخچه و عمق بازار نماد"
                )
            }
        }
    }

    fun closeSymbolDetail() {
        _detailState.value = DetailUiState.Closed
        _symbolAiState.value = AiPanelState.Idle
    }

    fun requestMarketAiBriefing() {
        val state = _marketState.value as? MarketUiState.Ready ?: return
        viewModelScope.launch {
            _marketAiState.value = AiPanelState.Loading
            val topSignals = state.stocks.sortedByDescending { it.signal.score }.take(5)
            val pumps = state.stocks.filter { it.pumpScore >= 45 }.sortedByDescending { it.pumpScore }.take(5)
            val dumps = state.stocks.filter { it.dumpScore >= 45 }.sortedByDescending { it.dumpScore }.take(5)
            val result = aiRepository.generateMarketBriefing(state.overview, topSignals, pumps, dumps)
            _marketAiState.value = AiPanelState.Ready(
                text = result,
                isSamplePlaceholder = !aiRepository.isLiveGeminiConnected
            )
        }
    }

    fun requestSymbolAiAnalysis(question: String? = null) {
        val detail = _detailState.value as? DetailUiState.Ready ?: return
        viewModelScope.launch {
            _symbolAiState.value = AiPanelState.Loading
            val result = aiRepository.analyzeSymbolWithAi(detail.analysis, question)
            _symbolAiState.value = AiPanelState.Ready(
                text = result,
                isSamplePlaceholder = !aiRepository.isLiveGeminiConnected
            )
        }
    }

    fun requestPeerComparisonAi(first: StockSnapshot, second: StockSnapshot) {
        viewModelScope.launch {
            _peerCompareAiState.value = AiPanelState.Loading
            val result = aiRepository.compareSymbolsWithAi(first, second)
            _peerCompareAiState.value = AiPanelState.Ready(
                text = result,
                isSamplePlaceholder = !aiRepository.isLiveGeminiConnected
            )
        }
    }
}

