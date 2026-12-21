package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiAnalysisRepository
import com.example.data.ai.FirebaseAiAnalysisRepository
import com.example.data.firebase.UserProfileDoc
import com.example.data.local.AlertRuleEntity
import com.example.data.local.MarketCacheDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.repository.UserDataRepository
import com.example.data.remote.MarketNewsParser
import com.example.data.repository.DataSourceMode
import com.example.data.repository.MarketRepository
import com.example.domain.BuyQueueAnalyzerEngine
import com.example.domain.DashboardBoardScope
import com.example.domain.IpoRadarEngine
import com.example.domain.MarketClock
import com.example.domain.MarketOverviewDashboardEngine
import com.example.domain.MarketOverviewDashboardSummary
import com.example.domain.MarketSessionStatus
import com.example.domain.OfflineBackupPayload
import com.example.domain.OptionsAndEtfAnalyzer
import com.example.domain.PortfolioBackupCodec
import com.example.domain.PortfolioValuationEngine
import com.example.domain.PositionSizingCalculator
import com.example.domain.ScreenerEngine
import com.example.domain.SignalAndRadarEngine
import com.example.domain.TseCommissionCalculator
import com.example.domain.ValueDiscoveryEngine
import com.example.model.AiChatTurn
import com.example.model.BlockTradeItem
import com.example.model.BuyQueueFilter
import com.example.model.BuyQueueMarketSummary
import com.example.model.BuyQueueStreakStatus
import com.example.model.BuyQueueVerdict
import com.example.model.CustomApiConfig
import com.example.model.CustomApiMode
import com.example.model.CustomApiTestState
import com.example.model.CustomScreenerStrategy
import com.example.model.DailyCandle
import com.example.model.DiscoveryConvictionTier
import com.example.model.InvestmentHorizon
import com.example.model.IpoOfferingItem
import com.example.model.JournalPerformanceSummary
import com.example.model.MacroTicker
import com.example.model.MarketBoard
import com.example.model.MarketNewsItem
import com.example.model.MarketOverview
import com.example.model.MarketRegimeAssessment
import com.example.model.MarketSentimentSummary
import com.example.model.MultiDayFlowSummary
import com.example.model.OptionsMarketSummary
import com.example.model.PortfolioHolding
import com.example.model.PreNewsAnomaly
import com.example.model.ScreenerBacktestResult
import com.example.model.ScreenerCondition
import com.example.model.SectorRotationStat
import com.example.model.StockFullAnalysis
import com.example.model.StockSnapshot
import com.example.model.TradeJournalRecord
import com.example.model.UserPortfolio
import com.example.model.ValuableStockPick
import com.example.widget.MarketSummaryWidgetProvider
import com.example.widget.WidgetSnapshotStore
import com.example.worker.MarketAlertWorker
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

enum class MarketFilter(val titleFa: String) {
    ALL("همه تالارها"),
    BOURSE("بورس تهران"),
    FARABOURSE("فرابورس"),
    PAYEH("بازار پایه"),
    ETF("صندوق‌ها و NAV"),
    OPTIONS("اختیار معامله (آپشن)"),
    COMMODITY_ENERGY("کالا و انرژی"),
    OTHER("سایر / حق تقدم"),
    SMART_MONEY("ورود پول هوشمند"),
    CODE_TO_CODE("کدبه‌کد / صف‌شکنی"),
    BUY_QUEUE("صف خرید")
}

enum class ValueDiscoveryFilter(val titleFa: String) {
    ALL_HORIZONS("همه افق‌ها"),
    SHORT_TERM("کوتاه‌مدت (نوسانی)"),
    MEDIUM_TERM("میان‌مدت (روند و رشد)"),
    LONG_TERM("بلندمدت (بنیادی)"),
    ELITE_ONLY("ممتاز (A+ / A)"),
    CATALYST_BACKED("دارای محرک کدال و اخبار")
}

enum class MarketSortOption(val titleFa: String, val shortFa: String) {
    GAINERS_DESC("بیشترین رشد روزانه", "بیشترین رشد"),
    VALUE_DESC("بیشترین ارزش معاملات", "ارزش معاملات"),
    LOSERS_ASC("بیشترین کاهش قیمت روز", "بیشترین افت"),
    CLOSING_GAINERS_DESC("بیشترین رشد قیمت پایانی", "رشد پایانی"),
    VOLUME_DESC("بیشترین حجم معاملات", "حجم معاملات"),
    VOLUME_RATIO_DESC("بیشترین جهش حجم", "جهش حجم"),
    SMART_MONEY_DESC("بیشترین ورود پول هوشمند", "ورود پول"),
    BUYER_POWER_DESC("بیشترین قدرت خریدار", "قدرت خریدار"),
    SIGNAL_SCORE_DESC("بالاترین امتیاز ارزندگی", "ارزندگی"),
    PE_ASC("کمترین P/E (ارزنده‌ترین)", "کمترین P/E"),
    SYMBOL_ASC("حروف الفبا (نماد)", "نام نماد")
}

object MarketSortHelper {
    fun sortStocks(stocks: List<StockSnapshot>, option: MarketSortOption): List<StockSnapshot> = when (option) {
        MarketSortOption.VALUE_DESC -> stocks.sortedByDescending { it.valueRial }
        MarketSortOption.GAINERS_DESC -> stocks.sortedWith(
            compareByDescending<StockSnapshot> { !it.isPriceChangeAnomalous && (it.volume > 0L || it.tradeCount > 0) }
                .thenByDescending { !it.isPriceChangeAnomalous }
                .thenByDescending { it.board != MarketBoard.OPTIONS && it.board != MarketBoard.OTHER }
                .thenByDescending { it.lastChangePct }
                .thenByDescending { it.valueRial }
        )
        MarketSortOption.LOSERS_ASC -> stocks.sortedWith(
            compareByDescending<StockSnapshot> { !it.isPriceChangeAnomalous && (it.volume > 0L || it.tradeCount > 0) }
                .thenByDescending { !it.isPriceChangeAnomalous }
                .thenByDescending { it.board != MarketBoard.OPTIONS && it.board != MarketBoard.OTHER }
                .thenBy { it.lastChangePct }
                .thenByDescending { it.valueRial }
        )
        MarketSortOption.CLOSING_GAINERS_DESC -> stocks.sortedWith(
            compareByDescending<StockSnapshot> { !it.isPriceChangeAnomalous && (it.volume > 0L || it.tradeCount > 0) }
                .thenByDescending { !it.isPriceChangeAnomalous }
                .thenByDescending { it.closingChangePct }
                .thenByDescending { it.valueRial }
        )
        MarketSortOption.VOLUME_DESC -> stocks.sortedWith(
            compareByDescending<StockSnapshot> { it.volume }
                .thenByDescending { it.valueRial }
        )
        MarketSortOption.VOLUME_RATIO_DESC -> stocks.sortedWith(
            compareByDescending<StockSnapshot> {
                if (it.avgVolume30 > 0L) it.volumeToAvg30Ratio else it.volumeToBaseRatio
            }.thenByDescending { it.valueRial }
        )
        MarketSortOption.SMART_MONEY_DESC -> stocks.sortedWith(
            compareByDescending<StockSnapshot> { it.clientFlow.netIndividualMoneyRial }
                .thenByDescending { it.clientFlow.buyerPowerRatio }
        )
        MarketSortOption.BUYER_POWER_DESC -> stocks.sortedWith(
            compareByDescending<StockSnapshot> { it.clientFlow.buyerPowerRatio }
                .thenByDescending { it.clientFlow.netIndividualMoneyRial }
        )
        MarketSortOption.SIGNAL_SCORE_DESC -> stocks.sortedWith(
            compareByDescending<StockSnapshot> { it.signal.score }
                .thenByDescending { it.valueRial }
        )
        MarketSortOption.PE_ASC -> stocks.sortedWith(
            compareBy<StockSnapshot> { it.computedPe?.takeIf { pe -> pe > 0.0 } ?: Double.MAX_VALUE }
                .thenByDescending { it.valueRial }
        )
        MarketSortOption.SYMBOL_ASC -> stocks.sortedBy { it.symbol }
    }
}

private data class MarketQueryParams(
    val query: String,
    val filter: MarketFilter,
    val sector: String?,
    val sort: MarketSortOption
)

sealed interface MarketUiState {
    data object Loading : MarketUiState
    data class Ready(
        val overview: MarketOverview,
        val stocks: List<StockSnapshot>,
        val sectors: List<SectorRotationStat> = emptyList(),
        val news: List<MarketNewsItem> = emptyList(),
        val preNewsAnomalies: List<PreNewsAnomaly> = emptyList(),
        val ipoOfferings: List<IpoOfferingItem> = emptyList(),
        val macroTickers: List<MacroTicker> = emptyList(),
        val optionsSummary: OptionsMarketSummary = OptionsAndEtfAnalyzer.summarizeOptions(emptyList()),
        val blockTrades: List<BlockTradeItem> = emptyList(),
        val sourceMode: DataSourceMode,
        val lastRefreshedMillis: Long,
        val isDeltaUpdate: Boolean = false,
        val marketRegime: MarketRegimeAssessment? = null,
        val marketSentiment: MarketSentimentSummary? = null,
        val liveConnectionWarning: String? = null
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
    data class Streaming(val text: String) : AiPanelState
    data class Ready(val text: String, val isSamplePlaceholder: Boolean) : AiPanelState
    data class Error(val message: String) : AiPanelState
}

private const val TAG = "MarketViewModel"

class MarketViewModel(
    private val appContext: Context,
    private val currentUserId: String,
    private val userDisplayName: String?,
    private val userRepository: UserDataRepository,
    private val aiRepository: AiAnalysisRepository = FirebaseAiAnalysisRepository(),
    val isLocalOnlyMode: Boolean = false
) : ViewModel() {

    private val cacheDb = MarketCacheDatabase.getInstance(appContext)
    private val cacheDao = cacheDb.marketCacheDao()
    private val repository = MarketRepository(cacheDao = cacheDao)
    private val prefsRepo = UserPreferencesRepository(appContext)

    val pinnedCodes: StateFlow<Set<String>> = prefsRepo.pinnedCodes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val simpleUiMode: StateFlow<Boolean> = prefsRepo.simpleUiMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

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

    private val _syncErrorMessage = MutableStateFlow<String?>(null)
    val syncErrorMessage: StateFlow<String?> = _syncErrorMessage.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _marketFilter = MutableStateFlow(MarketFilter.ALL)
    val marketFilter: StateFlow<MarketFilter> = _marketFilter.asStateFlow()

    private val _selectedSector = MutableStateFlow<String?>(null)
    val selectedSector: StateFlow<String?> = _selectedSector.asStateFlow()

    private val _marketSort = MutableStateFlow(MarketSortOption.GAINERS_DESC)
    val marketSort: StateFlow<MarketSortOption> = _marketSort.asStateFlow()

    private val _discoveryFilter = MutableStateFlow(ValueDiscoveryFilter.ALL_HORIZONS)
    val discoveryFilter: StateFlow<ValueDiscoveryFilter> = _discoveryFilter.asStateFlow()

    private val _buyQueueFilter = MutableStateFlow(BuyQueueFilter.ALL)
    val buyQueueFilter: StateFlow<BuyQueueFilter> = _buyQueueFilter.asStateFlow()

    private val _dashboardBoardScope = MutableStateFlow(DashboardBoardScope.ALL)
    val dashboardBoardScope: StateFlow<DashboardBoardScope> = _dashboardBoardScope.asStateFlow()

    private val _observedTotalIndexPoints = MutableStateFlow<List<Double>>(emptyList())

    private val _discoveryCandles = MutableStateFlow<Map<String, List<DailyCandle>>>(emptyMap())
    private val _discoveryBenchmarkCandles = MutableStateFlow<List<DailyCandle>>(emptyList())
    private val _discoveryMultiDayFlows = MutableStateFlow<Map<String, MultiDayFlowSummary>>(emptyMap())

    private val _isScanningDiscovery = MutableStateFlow(false)
    val isScanningDiscovery: StateFlow<Boolean> = _isScanningDiscovery.asStateFlow()

    private val _isScanningBuyQueues = MutableStateFlow(false)
    val isScanningBuyQueues: StateFlow<Boolean> = _isScanningBuyQueues.asStateFlow()

    private var discoveryScanJob: Job? = null
    private var lastDiscoveryScanMillis: Long = 0L
    private var buyQueueScanJob: Job? = null
    private var lastBuyQueueScanMillis: Long = 0L

    private val _selectedScreenerId = MutableStateFlow<Long>(-1L)
    val selectedScreenerId: StateFlow<Long> = _selectedScreenerId.asStateFlow()

    private val _useSandboxMode = MutableStateFlow(false)
    val useSandboxMode: StateFlow<Boolean> = _useSandboxMode.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _isRefreshingSentiment = MutableStateFlow(false)
    val isRefreshingSentiment: StateFlow<Boolean> = _isRefreshingSentiment.asStateFlow()

    private val _remoteSearchResults = MutableStateFlow<List<StockSnapshot>>(emptyList())
    private var searchJob: Job? = null

    private val _quickSearchQuery = MutableStateFlow("")
    val quickSearchQuery: StateFlow<String> = _quickSearchQuery.asStateFlow()
    private val _quickRemoteSearchResults = MutableStateFlow<List<StockSnapshot>>(emptyList())
    private var quickSearchJob: Job? = null

    private val _symbolChatHistory = MutableStateFlow<List<AiChatTurn>>(emptyList())
    val symbolChatHistory: StateFlow<List<AiChatTurn>> = _symbolChatHistory.asStateFlow()

    private val _activePortfolioId = MutableStateFlow<String?>(null)
    val activePortfolioId: StateFlow<String?> = _activePortfolioId.asStateFlow()

    private val _screenerBacktestResult = MutableStateFlow<ScreenerBacktestResult?>(null)
    val screenerBacktestResult: StateFlow<ScreenerBacktestResult?> = _screenerBacktestResult.asStateFlow()

    private val _isRunningScreenerBacktest = MutableStateFlow(false)
    val isRunningScreenerBacktest: StateFlow<Boolean> = _isRunningScreenerBacktest.asStateFlow()

    private val _backupStatusMessage = MutableStateFlow<String?>(null)
    val backupStatusMessage: StateFlow<String?> = _backupStatusMessage.asStateFlow()

    val customApiConfig: StateFlow<CustomApiConfig> = prefsRepo.customApiConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CustomApiConfig())

    private val _customApiTestState = MutableStateFlow<CustomApiTestState>(CustomApiTestState.Idle)
    val customApiTestState: StateFlow<CustomApiTestState> = _customApiTestState.asStateFlow()

    private var refreshJob: Job? = null
    private var prefetchJob: Job? = null
    private var phase2EnrichJob: Job? = null

    private fun <T> Flow<T>.catchFirestoreErrors(fallback: T, label: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing $label", rootError)
            if (!isLocalOnlyMode) {
                val isOfflineOrUnreachable = firestoreError?.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                    firestoreError?.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
                _syncErrorMessage.value = if (isOfflineOrUnreachable) {
                    "ارتباط با سرور گوگل/Firestore برقرار نیست (اینترنت ملی). داده‌ها روی دستگاه نگهداری می‌شوند و از بخش حساب می‌توانید حالت «بدون گوگل» را فعال کنید."
                } else {
                    rootError.localizedMessage ?: "خطا در همگام‌سازی ابری ($label)"
                }
            }
            emit(fallback)
        }

    private val userProfileState: StateFlow<UserProfileDoc> = userRepository.observeUserProfile(currentUserId)
        .catchFirestoreErrors(UserProfileDoc(id = currentUserId, userId = currentUserId), "userProfile")
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            UserProfileDoc(id = currentUserId, userId = currentUserId)
        )

    val portfolios: StateFlow<List<UserPortfolio>> = userRepository.observePortfolios(currentUserId)
        .catchFirestoreErrors(emptyList(), "portfolios")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val watchlistCodes: StateFlow<Set<String>> = combine(
        userProfileState,
        portfolios,
        _activePortfolioId
    ) { profile, portfolioList, selectedId ->
        val activePortfolio = selectedId?.let { id -> portfolioList.firstOrNull { it.id == id } }
        activePortfolio?.watchlistCodes?.toSet() ?: profile.watchlistCodes.toSet()
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        UserPreferencesRepository.DEFAULT_WATCHLIST
    )

    val refreshIntervalSeconds: StateFlow<Int> = userProfileState
        .map { it.refreshIntervalSeconds.toInt() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 30)

    val darkThemeEnabled: StateFlow<Boolean> = userProfileState
        .map { it.darkThemeEnabled }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val backgroundAlertsEnabled: StateFlow<Boolean> = userProfileState
        .map { it.backgroundAlertsEnabled }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val portfolioCapitalRial: StateFlow<Long> = userProfileState
        .map { it.portfolioCapitalRial }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 1_000_000_000L)

    val riskPerTradePct: StateFlow<Double> = userProfileState
        .map { it.riskPerTradePct }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 2.0)

    val alertRules: StateFlow<List<AlertRuleEntity>> = userRepository.observeAlertRules(currentUserId)
        .catchFirestoreErrors(emptyList(), "alertRules")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val customScreeners: StateFlow<List<CustomScreenerStrategy>> = userRepository.observeCustomScreeners(currentUserId)
        .map { userDefined -> userDefined + ScreenerEngine.defaultPresets() }
        .catchFirestoreErrors(ScreenerEngine.defaultPresets(), "customScreeners")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScreenerEngine.defaultPresets())

    val tradeJournal: StateFlow<List<TradeJournalRecord>> = userRepository.observeTradeJournal(currentUserId)
        .catchFirestoreErrors(emptyList(), "tradeJournal")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val journalSummary: StateFlow<JournalPerformanceSummary> = combine(
        tradeJournal,
        _marketState,
        portfolioCapitalRial
    ) { trades, state, capital ->
        val stocks = (state as? MarketUiState.Ready)?.stocks.orEmpty()
        val priceMap = stocks.associate { it.insCode to it.lastPrice }
        val feeMap = stocks.associate { it.insCode to TseCommissionCalculator.classifyStock(it) }
        PositionSizingCalculator.summarizeJournal(trades, priceMap, capital, feeMap)
    }.flowOn(Dispatchers.Default)
        .stateIn(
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
        val active = strategies.firstOrNull { it.id == selectedId }
            ?: strategies.firstOrNull()
            ?: return@combine emptyList()
        ScreenerEngine.filterStocks(state.stocks, active)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val quickSearchResults: StateFlow<List<StockSnapshot>> = combine(
        _marketState,
        _quickSearchQuery,
        _quickRemoteSearchResults
    ) { state, query, remoteHits ->
        val q = query.trim()
        val baseStocks = (state as? MarketUiState.Ready)?.stocks.orEmpty()
        if (q.isEmpty()) {
            baseStocks.take(25)
        } else {
            val existingIds = baseStocks.mapTo(HashSet()) { it.insCode }
            val merged = baseStocks + remoteHits.filter { it.insCode !in existingIds }
            merged.filter { stock ->
                stock.symbol.contains(q, ignoreCase = true) ||
                    stock.name.contains(q, ignoreCase = true) ||
                    stock.sectorName.contains(q, ignoreCase = true) ||
                    stock.board.titleFa.contains(q, ignoreCase = true)
            }.take(40)
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val queryParamsFlow: Flow<MarketQueryParams> = combine(
        _searchQuery,
        _marketFilter,
        _selectedSector,
        _marketSort
    ) { q, filter, sectorFilter, sortOption ->
        MarketQueryParams(q, filter, sectorFilter, sortOption)
    }

    val filteredStocks: StateFlow<List<StockSnapshot>> = combine(
        _marketState,
        queryParamsFlow,
        _remoteSearchResults
    ) { state, params, remoteHits ->
        if (state !is MarketUiState.Ready) return@combine emptyList()
        val q = params.query.trim()
        val filter = params.filter
        val sectorFilter = params.sector
        val combinedList = if (q.length >= 2 && remoteHits.isNotEmpty()) {
            val existingIds = state.stocks.mapTo(HashSet()) { it.insCode }
            state.stocks + remoteHits.filter { it.insCode !in existingIds }
        } else {
            state.stocks
        }
        val filtered = combinedList.filter { stock ->
            val matchesQuery = q.isEmpty() ||
                stock.symbol.contains(q, ignoreCase = true) ||
                stock.name.contains(q, ignoreCase = true) ||
                stock.sectorName.contains(q, ignoreCase = true) ||
                stock.board.titleFa.contains(q, ignoreCase = true)

            val matchesSector = sectorFilter == null || stock.sectorName == sectorFilter

            val matchesFilter = when (filter) {
                MarketFilter.ALL -> true
                MarketFilter.BOURSE -> stock.board == MarketBoard.BOURSE
                MarketFilter.FARABOURSE -> stock.board == MarketBoard.FARABOURSE
                MarketFilter.PAYEH -> stock.board == MarketBoard.PAYEH
                MarketFilter.ETF -> stock.board == MarketBoard.ETF
                MarketFilter.OPTIONS -> stock.board == MarketBoard.OPTIONS
                MarketFilter.COMMODITY_ENERGY -> stock.board == MarketBoard.COMMODITY_ENERGY
                MarketFilter.OTHER -> stock.board == MarketBoard.OTHER
                MarketFilter.SMART_MONEY -> stock.clientFlow.buyerPowerRatio >= 1.5 &&
                    stock.clientFlow.netIndividualMoneyRial > 0
                MarketFilter.CODE_TO_CODE -> stock.isCodeToCodeBullish || stock.isQueueBreakDetected
                MarketFilter.BUY_QUEUE -> stock.isBuyQueue
            }
            matchesQuery && matchesSector && matchesFilter
        }
        MarketSortHelper.sortStocks(filtered, params.sort)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val valuableStocks: StateFlow<List<ValuableStockPick>> = combine(
        _marketState,
        _discoveryCandles,
        _discoveryBenchmarkCandles,
        _discoveryMultiDayFlows,
        _discoveryFilter
    ) { state, candlesMap, benchmarkCandles, flowMap, filter ->
        if (state !is MarketUiState.Ready) return@combine emptyList()
        val allPicks = ValueDiscoveryEngine.discoverOpportunities(
            stocks = state.stocks,
            candlesByInsCode = candlesMap,
            benchmarkCandles = benchmarkCandles,
            newsItems = state.news,
            multiDayFlowByInsCode = flowMap,
            sectors = state.sectors,
            macroTickers = state.macroTickers,
            regime = state.marketRegime
        )
        when (filter) {
            ValueDiscoveryFilter.ALL_HORIZONS -> allPicks
            ValueDiscoveryFilter.SHORT_TERM -> allPicks
                .filter { it.horizonScores[InvestmentHorizon.SHORT_TERM]?.isEligible == true }
                .sortedWith(
                    compareByDescending<ValuableStockPick> {
                        it.horizonScores[InvestmentHorizon.SHORT_TERM]?.score ?: 0
                    }.thenByDescending { it.overallCompositeScore }
                )
            ValueDiscoveryFilter.MEDIUM_TERM -> allPicks
                .filter { it.horizonScores[InvestmentHorizon.MEDIUM_TERM]?.isEligible == true }
                .sortedWith(
                    compareByDescending<ValuableStockPick> {
                        it.horizonScores[InvestmentHorizon.MEDIUM_TERM]?.score ?: 0
                    }.thenByDescending { it.overallCompositeScore }
                )
            ValueDiscoveryFilter.LONG_TERM -> allPicks
                .filter { it.horizonScores[InvestmentHorizon.LONG_TERM]?.isEligible == true }
                .sortedWith(
                    compareByDescending<ValuableStockPick> {
                        it.horizonScores[InvestmentHorizon.LONG_TERM]?.score ?: 0
                    }.thenByDescending { it.overallCompositeScore }
                )
            ValueDiscoveryFilter.ELITE_ONLY -> allPicks
                .filter { it.tier == DiscoveryConvictionTier.ELITE }
            ValueDiscoveryFilter.CATALYST_BACKED -> allPicks
                .filter { it.catalystNotes.isNotEmpty() || it.factors.newsCodalMacroScore >= 60 }
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val buyQueueSummary: StateFlow<BuyQueueMarketSummary> = combine(
        _marketState,
        _discoveryCandles,
        _discoveryBenchmarkCandles,
        _discoveryMultiDayFlows,
        _buyQueueFilter
    ) { state, candlesMap, benchmarkCandles, flowMap, filter ->
        if (state !is MarketUiState.Ready) return@combine BuyQueueMarketSummary()
        val rawSummary = BuyQueueAnalyzerEngine.analyzeMarketBuyQueues(
            stocks = state.stocks,
            candlesByInsCode = candlesMap,
            benchmarkCandles = benchmarkCandles,
            newsItems = state.news,
            multiDayFlowByInsCode = flowMap,
            sectors = state.sectors,
            macroTickers = state.macroTickers,
            regime = state.marketRegime
        )
        val filteredItems = when (filter) {
            BuyQueueFilter.ALL -> rawSummary.items
            BuyQueueFilter.MULTI_DAY_RECENT -> rawSummary.items.filter {
                it.consecutiveBuyQueueDays >= 2 || it.recentBuyQueueDays7 >= 2
            }
            BuyQueueFilter.ACTIVE_NOW -> rawSummary.items.filter { it.isLiveBuyQueue }
            BuyQueueFilter.SUITABLE_ONLY -> rawSummary.items.filter {
                it.verdict == BuyQueueVerdict.BUYABLE_FRESH
            }
            BuyQueueFilter.RECENT_OPENED -> rawSummary.items.filter {
                it.streakStatus == BuyQueueStreakStatus.RECENT_QUEUE_OPENED
            }
        }
        rawSummary.copy(items = filteredItems)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BuyQueueMarketSummary())

    val dashboardSummary: StateFlow<MarketOverviewDashboardSummary?> = combine(
        _marketState,
        _dashboardBoardScope
    ) { state, scope ->
        if (state !is MarketUiState.Ready) return@combine null
        MarketOverviewDashboardEngine.buildDashboardSummary(
            overview = state.overview,
            stocks = state.stocks,
            boardScope = scope,
            leaderboardLimit = 8
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val dashboardIndexSeries: StateFlow<List<Double>> = combine(
        _marketState,
        _observedTotalIndexPoints,
        _discoveryBenchmarkCandles
    ) { state, observed, benchmark ->
        val ready = state as? MarketUiState.Ready ?: return@combine emptyList()
        MarketOverviewDashboardEngine.buildIndexTrendSeries(
            overview = ready.overview,
            observedPoints = observed,
            benchmarkCloses = benchmark.map { it.close }
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var refreshLoopJob: Job? = null

    init {
        if (!isLocalOnlyMode) {
            viewModelScope.launch {
                userRepository.ensureUserProfileInitialized(currentUserId, userDisplayName)
                    .onFailure { err ->
                        _syncErrorMessage.value = err.localizedMessage ?: "خطا در آماده‌سازی پروفایل ابری"
                    }
            }
        }
        viewModelScope.launch {
            alertRules.collect { rules ->
                rules.forEach { rule ->
                    cacheDao.upsertAlertRule(rule)
                }
            }
        }
        viewModelScope.launch {
            portfolios.collect { list ->
                val mirror = appContext.getSharedPreferences("portfolio_alert_mirror", Context.MODE_PRIVATE)
                val entries = list.flatMap { it.holdings }
                    .filter { !it.insCode.startsWith("manual_") }
                    .distinctBy { it.insCode }
                    .map { h ->
                        val feeClass = com.example.domain.TseCommissionCalculator.classify(
                            MarketBoard.BOURSE, h.symbol, h.symbol
                        )
                        val be = com.example.domain.TseCommissionCalculator.breakEvenSellPrice(h.avgPrice, feeClass)
                        "${h.insCode}|${h.symbol}|$be"
                    }
                    .toSet()
                mirror.edit().putStringSet("portfolio_holdings", entries).apply()
            }
        }
        viewModelScope.launch {
            prefsRepo.customApiConfig.collect { cfg ->
                repository.updateCustomApiConfig(cfg)
            }
        }
        viewModelScope.launch {
            val initialApiCfg = runCatching { prefsRepo.customApiConfig.first() }.getOrNull()
            if (initialApiCfg != null) {
                repository.updateCustomApiConfig(initialApiCfg)
            }
            val cached = runCatching { repository.loadCachedMarketBundle() }.getOrNull()
            val hasAnyCached = cached != null && cached.stocks.isNotEmpty()
            if (cached != null && hasAnyCached && _marketState.value !is MarketUiState.Ready) {
                _marketState.value = MarketUiState.Ready(
                    overview = cached.overview,
                    stocks = cached.stocks,
                    sectors = cached.sectors,
                    ipoOfferings = cached.ipoOfferings,
                    sourceMode = cached.sourceMode,
                    lastRefreshedMillis = System.currentTimeMillis(),
                    isDeltaUpdate = false,
                    marketRegime = cached.marketRegime,
                    marketSentiment = cached.marketSentiment
                )
                WidgetSnapshotStore.save(appContext, cached.overview, cached.stocks, watchlistCodes.value)
                MarketSummaryWidgetProvider.requestUpdateAll(appContext)
            }
            refreshMarket(showLoadingOnEmpty = !hasAnyCached)
        }
        startAutoRefreshLoop()
    }

    fun clearSyncError() {
        _syncErrorMessage.value = null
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
        refreshJob?.cancel()
        phase2EnrichJob?.cancel()
        refreshJob = viewModelScope.launch {
            _sessionStatus.value = MarketClock.currentStatus()
            if (showLoadingOnEmpty && _marketState.value !is MarketUiState.Ready) {
                _marketState.value = MarketUiState.Loading
            }
            _isRefreshing.value = true
            try {
                val useSandbox = _useSandboxMode.value
                val coreResult = if (useSandbox) {
                    repository.fetchCoreMarketFeed(useSandbox = true)
                } else {
                    withTimeoutOrNull(22_000L) {
                        repository.fetchCoreMarketFeed(useSandbox = false)
                    } ?: throw IllegalStateException(
                        "اتمام زمان انتظار (Timeout) در دریافت داده از سرور بورس. در صورت استفاده از اینترنت غیرایرانی یا VPN، از تنظیم پروکسی/API یا حالت آفلاین استفاده کنید."
                    )
                }
                val coreBundle = coreResult.bundle
                val prevReady = _marketState.value as? MarketUiState.Ready
                val mergedOptions = if (coreBundle.optionsSummary.contracts.isNotEmpty() || prevReady == null) {
                    coreBundle.optionsSummary
                } else {
                    prevReady.optionsSummary
                }
                _marketState.value = MarketUiState.Ready(
                    overview = coreBundle.overview,
                    stocks = coreBundle.stocks,
                    sectors = coreBundle.sectors,
                    news = coreBundle.news.ifEmpty { prevReady?.news.orEmpty() },
                    preNewsAnomalies = coreBundle.preNewsAnomalies.ifEmpty { prevReady?.preNewsAnomalies.orEmpty() },
                    ipoOfferings = coreBundle.ipoOfferings.ifEmpty { prevReady?.ipoOfferings.orEmpty() },
                    macroTickers = coreBundle.macroTickers.ifEmpty { prevReady?.macroTickers.orEmpty() },
                    optionsSummary = mergedOptions,
                    blockTrades = coreBundle.blockTrades.ifEmpty { prevReady?.blockTrades.orEmpty() },
                    sourceMode = coreBundle.sourceMode,
                    lastRefreshedMillis = System.currentTimeMillis(),
                    isDeltaUpdate = coreBundle.isDeltaUpdate,
                    marketRegime = coreBundle.marketRegime,
                    marketSentiment = coreBundle.marketSentiment,
                    liveConnectionWarning = null
                )
                recordObservedIndexPoint(coreBundle.overview.totalIndex)
                WidgetSnapshotStore.save(appContext, coreBundle.overview, coreBundle.stocks, watchlistCodes.value)
                MarketSummaryWidgetProvider.requestUpdateAll(appContext)
                _isRefreshing.value = false

                if (!_useSandboxMode.value) {
                    phase2EnrichJob = viewModelScope.launch {
                        try {
                            val fullBundle = repository.enrichCoreMarketBundle(coreResult)
                            val latest = _marketState.value as? MarketUiState.Ready ?: return@launch
                            _marketState.value = latest.copy(
                                overview = fullBundle.overview,
                                stocks = fullBundle.stocks,
                                sectors = fullBundle.sectors,
                                news = fullBundle.news.ifEmpty { latest.news },
                                preNewsAnomalies = fullBundle.preNewsAnomalies.ifEmpty { latest.preNewsAnomalies },
                                ipoOfferings = fullBundle.ipoOfferings.ifEmpty { latest.ipoOfferings },
                                macroTickers = fullBundle.macroTickers.ifEmpty { latest.macroTickers },
                                optionsSummary = if (fullBundle.optionsSummary.contracts.isNotEmpty()) {
                                    fullBundle.optionsSummary
                                } else {
                                    latest.optionsSummary
                                },
                                blockTrades = fullBundle.blockTrades.ifEmpty { latest.blockTrades },
                                sourceMode = fullBundle.sourceMode,
                                isDeltaUpdate = fullBundle.isDeltaUpdate,
                                marketRegime = fullBundle.marketRegime,
                                marketSentiment = fullBundle.marketSentiment,
                                lastRefreshedMillis = System.currentTimeMillis()
                            )
                            WidgetSnapshotStore.save(appContext, fullBundle.overview, fullBundle.stocks, watchlistCodes.value)
                            MarketSummaryWidgetProvider.requestUpdateAll(appContext)

                            runDeepValueDiscoveryScan(force = false)
                            runBuyQueueDeepScan(force = false)

                            val targets = (watchlistCodes.value + fullBundle.stocks.take(4).map { it.insCode }).distinct()
                            if (prefetchJob?.isActive != true) {
                                prefetchJob = viewModelScope.launch {
                                    runCatching { repository.prefetchWatchlistCandles(targets) }
                                }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.w(TAG, "Phase-2 enrichment warning", e)
                        }
                    }
                } else {
                    runDeepValueDiscoveryScan(force = true)
                    runBuyQueueDeepScan(force = true)
                }
            } catch (e: TimeoutCancellationException) {
                val errMsg = "اتمام زمان انتظار در دریافت داده‌های بورس تهران. لطفاً اتصال اینترنت، VPN یا تنظیم پروکسی را بررسی کنید."
                val cur = _marketState.value
                if (cur is MarketUiState.Ready) {
                    _marketState.value = cur.copy(liveConnectionWarning = errMsg)
                } else {
                    _marketState.value = MarketUiState.Error(errMsg)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = e.localizedMessage ?: "خطا در دریافت داده‌های لحظه‌ای بورس"
                val cur = _marketState.value
                if (cur is MarketUiState.Ready) {
                    _marketState.value = cur.copy(liveConnectionWarning = errMsg)
                } else {
                    val cached = runCatching { repository.loadCachedMarketBundle() }.getOrNull()
                    if (cached != null) {
                        _marketState.value = MarketUiState.Ready(
                            overview = cached.overview,
                            stocks = cached.stocks,
                            sectors = cached.sectors,
                            ipoOfferings = cached.ipoOfferings,
                            sourceMode = cached.sourceMode,
                            lastRefreshedMillis = System.currentTimeMillis(),
                            isDeltaUpdate = false,
                            marketRegime = cached.marketRegime,
                            marketSentiment = cached.marketSentiment,
                            liveConnectionWarning = errMsg
                        )
                    } else {
                        _marketState.value = MarketUiState.Error(errMsg)
                    }
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun refreshMarketSentiment() {
        val current = _marketState.value as? MarketUiState.Ready
        if (current == null) {
            refreshMarket(showLoadingOnEmpty = true)
            return
        }
        viewModelScope.launch {
            _isRefreshingSentiment.value = true
            try {
                val res = repository.fetchLiveMarketSentimentSnapshot(
                    existingStocks = current.stocks,
                    existingOverview = current.overview,
                    useSandbox = _useSandboxMode.value
                )
                val latestState = (_marketState.value as? MarketUiState.Ready) ?: current
                _marketState.value = latestState.copy(
                    overview = res.overview,
                    stocks = res.updatedStocks,
                    marketRegime = res.marketRegime,
                    marketSentiment = res.sentiment,
                    lastRefreshedMillis = System.currentTimeMillis()
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep existing sentiment snapshot silently on transient network errors
            } finally {
                _isRefreshingSentiment.value = false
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
                val latest = (_marketState.value as? MarketUiState.Ready) ?: current
                val matchedNews = MarketNewsParser.enrichAndMatchNews(rawNews, latest.stocks)
                val updatedStocks = SignalAndRadarEngine.applyNewsAndConvictionEnrichment(latest.stocks, matchedNews)
                val anomalies = SignalAndRadarEngine.detectPreNewsAnomalies(updatedStocks, matchedNews)
                val ipos = IpoRadarEngine.detectIpoOfferings(rawNews, updatedStocks)
                _marketState.value = latest.copy(
                    stocks = updatedStocks,
                    news = matchedNews,
                    preNewsAnomalies = anomalies,
                    ipoOfferings = ipos,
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
        val hasReadyData = _marketState.value is MarketUiState.Ready
        if (!hasReadyData) {
            _marketState.value = MarketUiState.Loading
        }
        refreshMarket(showLoadingOnEmpty = !hasReadyData)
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

    fun updateQuickSearchQuery(q: String) {
        _quickSearchQuery.value = q
        quickSearchJob?.cancel()
        val trimmed = q.trim()
        if (trimmed.length < 2 || _useSandboxMode.value) {
            _quickRemoteSearchResults.value = emptyList()
            return
        }
        quickSearchJob = viewModelScope.launch {
            delay(350)
            val hits = runCatching { repository.searchLiveSymbol(trimmed) }.getOrDefault(emptyList())
            _quickRemoteSearchResults.value = hits
        }
    }

    fun selectMarketFilter(filter: MarketFilter) {
        _marketFilter.value = filter
    }

    fun selectSectorFilter(sectorName: String?) {
        _selectedSector.value = if (_selectedSector.value == sectorName) null else sectorName
    }

    fun selectMarketSort(sort: MarketSortOption) {
        _marketSort.value = sort
    }

    fun selectDashboardBoardScope(scope: DashboardBoardScope) {
        _dashboardBoardScope.value = scope
    }

    private fun recordObservedIndexPoint(totalIndex: Double) {
        if (totalIndex <= 0.0) return
        val current = _observedTotalIndexPoints.value
        if (current.lastOrNull() != totalIndex) {
            _observedTotalIndexPoints.value = (current + totalIndex).takeLast(36)
        }
    }

    fun selectDiscoveryFilter(filter: ValueDiscoveryFilter) {
        _discoveryFilter.value = filter
    }

    fun runDeepValueDiscoveryScan(force: Boolean = false) {
        val state = _marketState.value as? MarketUiState.Ready ?: return
        val now = System.currentTimeMillis()
        if (!force && !_useSandboxMode.value && (now - lastDiscoveryScanMillis) < 90_000L && _discoveryCandles.value.isNotEmpty()) {
            return
        }
        if (force) {
            discoveryScanJob?.cancel()
        } else if (discoveryScanJob?.isActive == true) {
            return
        }
        discoveryScanJob = viewModelScope.launch {
            _isScanningDiscovery.value = true
            try {
                val candidates = ValueDiscoveryEngine.selectDeepVerificationCandidates(
                    stocks = state.stocks,
                    sectors = state.sectors,
                    newsItems = state.news,
                    maxCount = 24
                )
                if (candidates.isNotEmpty()) {
                    val data = repository.loadDeepDiscoveryData(
                        candidates = candidates,
                        allStocks = state.stocks,
                        useSandbox = _useSandboxMode.value
                    )
                    _discoveryCandles.value = _discoveryCandles.value + data.candlesByInsCode
                    if (data.benchmarkCandles.isNotEmpty()) {
                        _discoveryBenchmarkCandles.value = data.benchmarkCandles
                    }
                    _discoveryMultiDayFlows.value = _discoveryMultiDayFlows.value + data.multiDayFlowByInsCode
                    lastDiscoveryScanMillis = System.currentTimeMillis()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Deep discovery scan warning", e)
            } finally {
                _isScanningDiscovery.value = false
            }
        }
    }

    fun selectBuyQueueFilter(filter: BuyQueueFilter) {
        _buyQueueFilter.value = filter
    }

    fun runBuyQueueDeepScan(force: Boolean = false) {
        val state = _marketState.value as? MarketUiState.Ready ?: return
        val now = System.currentTimeMillis()
        if (!force && !_useSandboxMode.value && (now - lastBuyQueueScanMillis) < 90_000L && lastBuyQueueScanMillis > 0L) {
            return
        }
        if (force) {
            buyQueueScanJob?.cancel()
        } else if (buyQueueScanJob?.isActive == true) {
            return
        }
        buyQueueScanJob = viewModelScope.launch {
            _isScanningBuyQueues.value = true
            try {
                val candidates = BuyQueueAnalyzerEngine.selectBuyQueueScanCandidates(
                    stocks = state.stocks,
                    maxCount = 72
                )
                if (candidates.isNotEmpty()) {
                    val data = repository.loadDeepDiscoveryData(
                        candidates = candidates,
                        allStocks = state.stocks,
                        useSandbox = _useSandboxMode.value,
                        maxCandleTargets = 64,
                        maxFlowTargets = 32,
                        hydrateMissingOrderBooks = true
                    )
                    if (data.orderBooksByInsCode.isNotEmpty()) {
                        val latestReady = _marketState.value as? MarketUiState.Ready
                        if (latestReady != null) {
                            val updatedStocks = latestReady.stocks.map { stock ->
                                val book = data.orderBooksByInsCode[stock.insCode]
                                if (!book.isNullOrEmpty() && stock.orderBook.isEmpty()) {
                                    stock.copy(orderBook = book)
                                } else stock
                            }
                            _marketState.value = latestReady.copy(stocks = updatedStocks)
                        }
                    }
                    _discoveryCandles.value = _discoveryCandles.value + data.candlesByInsCode
                    if (data.benchmarkCandles.isNotEmpty()) {
                        _discoveryBenchmarkCandles.value = data.benchmarkCandles
                    }
                    _discoveryMultiDayFlows.value = _discoveryMultiDayFlows.value + data.multiDayFlowByInsCode
                    lastBuyQueueScanMillis = System.currentTimeMillis()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Buy queue deep scan warning", e)
            } finally {
                _isScanningBuyQueues.value = false
            }
        }
    }

    fun selectCustomScreener(id: Long) {
        _selectedScreenerId.value = id
        _screenerBacktestResult.value = null
    }

    fun runActiveScreenerBacktest() {
        val state = _marketState.value as? MarketUiState.Ready ?: return
        val active = customScreeners.value.firstOrNull { it.id == _selectedScreenerId.value }
            ?: customScreeners.value.firstOrNull()
            ?: return
        viewModelScope.launch {
            _isRunningScreenerBacktest.value = true
            try {
                val matched = ScreenerEngine.filterStocks(state.stocks, active)
                val candidates = (if (matched.isNotEmpty()) matched else state.stocks).take(15)
                val candlesMap = repository.loadCandlesForStocks(candidates, _useSandboxMode.value)
                val result = ScreenerEngine.backtestStrategy(
                    strategy = active,
                    universeStocks = state.stocks,
                    candlesByInsCode = candlesMap
                )
                _screenerBacktestResult.value = result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _syncErrorMessage.value = e.localizedMessage ?: "خطا در اجرای بک‌تست فیلتر"
            } finally {
                _isRunningScreenerBacktest.value = false
            }
        }
    }

    fun saveCustomScreener(
        name: String,
        conditions: List<ScreenerCondition>,
        onlyCodeToCode: Boolean
    ) {
        if (name.isBlank() || conditions.isEmpty()) return
        viewModelScope.launch {
            userRepository.addCustomScreener(currentUserId, name, conditions, onlyCodeToCode)
                .onSuccess { newId -> _selectedScreenerId.value = newId }
                .onFailure { err -> _syncErrorMessage.value = err.localizedMessage ?: "خطا در ذخیره فیلتر" }
        }
    }

    fun deleteCustomScreener(id: Long) {
        if (id <= 0L) return
        viewModelScope.launch {
            userRepository.deleteCustomScreener(currentUserId, id)
                .onSuccess {
                    if (_selectedScreenerId.value == id) {
                        _selectedScreenerId.value = -1L
                    }
                }
                .onFailure { err -> _syncErrorMessage.value = err.localizedMessage ?: "خطا در حذف فیلتر" }
        }
    }

    fun setPortfolioSettings(capitalRial: Long, riskPct: Double) {
        viewModelScope.launch {
            userRepository.updatePortfolioSettings(currentUserId, capitalRial, riskPct)
                .onFailure { err -> _syncErrorMessage.value = err.localizedMessage ?: "خطا در ذخیره تنظیمات سرمایه" }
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
            userRepository.addTradeJournal(
                userId = currentUserId,
                insCode = snapshot.insCode,
                symbol = snapshot.symbol,
                shares = shares,
                entryPrice = entryPrice,
                stopLossPrice = stopLoss,
                targetPrice = targetPrice,
                note = note
            ).onFailure { err ->
                _syncErrorMessage.value = err.localizedMessage ?: "خطا در ثبت معامله در ژورنال"
            }
        }
    }

    fun closeTradeJournal(id: Long, exitPrice: Long) {
        if (id <= 0L || exitPrice <= 0L) return
        viewModelScope.launch {
            userRepository.closeTradeJournal(currentUserId, id, exitPrice)
                .onFailure { err -> _syncErrorMessage.value = err.localizedMessage ?: "خطا در بستن معامله" }
        }
    }

    fun deleteTradeJournal(id: Long) {
        if (id <= 0L) return
        viewModelScope.launch {
            userRepository.deleteTradeJournal(currentUserId, id)
                .onFailure { err -> _syncErrorMessage.value = err.localizedMessage ?: "خطا در حذف معامله" }
        }
    }

    fun toggleWatchlist(insCode: String) {
        viewModelScope.launch {
            val current = watchlistCodes.value
            val updated = if (insCode in current) (current - insCode) else (current + insCode)
            val activePortfolio = _activePortfolioId.value?.let { id ->
                portfolios.value.firstOrNull { it.id == id }
            }
            val result = if (activePortfolio != null) {
                userRepository.updatePortfolioWatchlist(currentUserId, activePortfolio.id, updated.toList())
            } else {
                userRepository.updateWatchlist(currentUserId, updated.toList())
            }
            result.onFailure { err ->
                _syncErrorMessage.value = err.localizedMessage ?: "خطا در بروزرسانی دیده‌بان"
            }
            val ready = _marketState.value as? MarketUiState.Ready
            if (ready != null) {
                WidgetSnapshotStore.save(appContext, ready.overview, ready.stocks, updated)
                MarketSummaryWidgetProvider.requestUpdateAll(appContext)
            }
        }
    }

    fun togglePinnedSymbol(insCode: String) {
        viewModelScope.launch {
            prefsRepo.togglePinnedSymbol(insCode)
        }
    }

    fun selectPortfolio(portfolioId: String?) {
        _activePortfolioId.value = portfolioId
    }

    fun createPortfolio(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            userRepository.createPortfolio(
                userId = currentUserId,
                name = name,
                initialWatchlist = watchlistCodes.value.take(5)
            ).onSuccess { newId ->
                _activePortfolioId.value = newId
            }.onFailure { err ->
                _syncErrorMessage.value = err.localizedMessage ?: "خطا در ایجاد سبد/دیده‌بان جدید"
            }
        }
    }

    fun deletePortfolio(portfolioId: String) {
        viewModelScope.launch {
            if (_activePortfolioId.value == portfolioId) {
                _activePortfolioId.value = null
            }
            userRepository.deletePortfolio(currentUserId, portfolioId)
                .onFailure { err ->
                    _syncErrorMessage.value = err.localizedMessage ?: "خطا در حذف سبد"
                }
        }
    }

    fun upsertMyPortfolioHolding(
        portfolioId: String?,
        symbolInput: String,
        matchedStock: StockSnapshot?,
        shares: Long,
        buyPrice: Long,
        mergeAverage: Boolean = false
    ) {
        val cleanSymbolInput = PortfolioValuationEngine.normalizePersianText(symbolInput)
        if (cleanSymbolInput.isBlank() || shares <= 0L || buyPrice <= 0L) return

        viewModelScope.launch {
            val allStocks = (_marketState.value as? MarketUiState.Ready)?.stocks.orEmpty()
            val resolvedStock = matchedStock
                ?: PortfolioValuationEngine.findBestMatchingStock(cleanSymbolInput, allStocks)
                ?: if (!_useSandboxMode.value) {
                    runCatching { repository.searchLiveSymbol(cleanSymbolInput).firstOrNull() }.getOrNull()
                } else null

            val resolvedInsCode = resolvedStock?.insCode ?: "manual_$cleanSymbolInput"
            val resolvedSymbol = resolvedStock?.symbol ?: cleanSymbolInput

            val targetPortfolio = portfolioId?.let { id -> portfolios.value.firstOrNull { it.id == id } }
                ?: _activePortfolioId.value?.let { id -> portfolios.value.firstOrNull { it.id == id } }
                ?: portfolios.value.firstOrNull()

            val ensuredId = if (targetPortfolio != null) {
                targetPortfolio.id
            } else {
                val created = userRepository.createPortfolio(
                    userId = currentUserId,
                    name = "پرتفوی من",
                    initialWatchlist = watchlistCodes.value.take(5)
                )
                created.getOrElse { err ->
                    _syncErrorMessage.value = err.localizedMessage ?: "خطا در ایجاد پرتفوی"
                    return@launch
                }.also { newId ->
                    _activePortfolioId.value = newId
                }
            }

            val existingHoldings = targetPortfolio?.holdings.orEmpty()
            val prevHolding = existingHoldings.firstOrNull {
                it.insCode == resolvedInsCode ||
                    PortfolioValuationEngine.normalizePersianText(it.symbol) == PortfolioValuationEngine.normalizePersianText(resolvedSymbol)
            }
            val finalHolding = if (mergeAverage && prevHolding != null) {
                val combinedShares = (prevHolding.shares + shares).coerceAtLeast(1L)
                val combinedCost = (prevHolding.shares.toDouble() * prevHolding.avgPrice) + (shares.toDouble() * buyPrice)
                val weightedAvg = (combinedCost / combinedShares.toDouble()).toLong().coerceAtLeast(1L)
                PortfolioHolding(
                    insCode = resolvedInsCode,
                    symbol = resolvedSymbol,
                    shares = combinedShares,
                    avgPrice = weightedAvg
                )
            } else {
                PortfolioHolding(
                    insCode = resolvedInsCode,
                    symbol = resolvedSymbol,
                    shares = shares,
                    avgPrice = buyPrice
                )
            }

            val updatedHoldings = existingHoldings.filterNot {
                it.insCode == resolvedInsCode ||
                    PortfolioValuationEngine.normalizePersianText(it.symbol) == PortfolioValuationEngine.normalizePersianText(resolvedSymbol)
            } + finalHolding

            userRepository.updatePortfolioHoldings(currentUserId, ensuredId, updatedHoldings)
                .onFailure { err ->
                    _syncErrorMessage.value = err.localizedMessage ?: "خطا در ثبت دارایی پرتفوی"
                }
        }
    }

    fun upsertPortfolioHolding(
        portfolioId: String,
        insCode: String,
        symbol: String,
        shares: Long,
        avgPrice: Long
    ) {
        if (shares <= 0L || avgPrice <= 0L) return
        val target = portfolios.value.firstOrNull { it.id == portfolioId } ?: return
        val updated = target.holdings.filterNot { it.insCode == insCode } +
            PortfolioHolding(insCode = insCode, symbol = symbol, shares = shares, avgPrice = avgPrice)
        viewModelScope.launch {
            userRepository.updatePortfolioHoldings(currentUserId, portfolioId, updated)
                .onFailure { err ->
                    _syncErrorMessage.value = err.localizedMessage ?: "خطا در ثبت دارایی سبد"
                }
        }
    }

    fun removePortfolioHolding(portfolioId: String, insCode: String) {
        val target = portfolios.value.firstOrNull { it.id == portfolioId } ?: return
        val updated = target.holdings.filterNot { it.insCode == insCode }
        viewModelScope.launch {
            userRepository.updatePortfolioHoldings(currentUserId, portfolioId, updated)
                .onFailure { err ->
                    _syncErrorMessage.value = err.localizedMessage ?: "خطا در حذف دارایی سبد"
                }
        }
    }

    fun setRefreshInterval(seconds: Int) {
        viewModelScope.launch {
            userRepository.updateRefreshInterval(currentUserId, seconds)
                .onFailure { err -> _syncErrorMessage.value = err.localizedMessage ?: "خطا در ذخیره بازه بروزرسانی" }
        }
    }

    fun toggleTheme(dark: Boolean) {
        viewModelScope.launch {
            userRepository.updateDarkTheme(currentUserId, dark)
                .onFailure { err -> _syncErrorMessage.value = err.localizedMessage ?: "خطا در ذخیره پوسته" }
        }
    }

    fun setSimpleUiMode(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setSimpleUiMode(enabled)
        }
    }

    fun setBackgroundAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userRepository.updateBackgroundAlertsEnabled(currentUserId, enabled)
                .onFailure { err -> _syncErrorMessage.value = err.localizedMessage ?: "خطا در تغییر وضعیت هشدارها" }
            if (enabled) {
                val readyStocks = (_marketState.value as? MarketUiState.Ready)?.stocks.orEmpty()
                val stockMap = readyStocks.associateBy { it.insCode }
                val existingCodes = alertRules.value.mapTo(HashSet()) { it.insCode }
                watchlistCodes.value.forEach { code ->
                    if (code !in existingCodes) {
                        val sym = stockMap[code]?.symbol ?: code
                        val rule = AlertRuleEntity(insCode = code, symbol = sym)
                        cacheDao.upsertAlertRule(rule)
                        userRepository.upsertAlertRule(currentUserId, rule)
                    }
                }
                MarketAlertWorker.schedule(appContext)
            } else {
                MarketAlertWorker.cancel(appContext)
            }
        }
    }

    fun enablePortfolioSmartAlerts(portfolioId: String? = _activePortfolioId.value) {
        viewModelScope.launch {
            val targetPortfolio = portfolioId?.let { id -> portfolios.value.firstOrNull { it.id == id } }
                ?: _activePortfolioId.value?.let { id -> portfolios.value.firstOrNull { it.id == id } }
                ?: portfolios.value.firstOrNull()
                ?: return@launch

            val readyStocks = (_marketState.value as? MarketUiState.Ready)?.stocks.orEmpty()
            val byCode = readyStocks.associateBy { it.insCode }
            val existingByCode = alertRules.value.associateBy { it.insCode }

            targetPortfolio.holdings.forEach { holding ->
                val matched = byCode[holding.insCode]
                    ?: PortfolioValuationEngine.findBestMatchingStock(holding.symbol, readyStocks)
                val resolvedCode = matched?.insCode ?: holding.insCode
                if (resolvedCode.startsWith("manual_")) return@forEach

                val existing = existingByCode[resolvedCode]
                val feeClass = if (matched != null) {
                    TseCommissionCalculator.classifyStock(matched)
                } else {
                    TseCommissionCalculator.classify(MarketBoard.BOURSE, holding.symbol, holding.symbol)
                }
                val breakEven = TseCommissionCalculator.breakEvenSellPrice(holding.avgPrice, feeClass)
                val targetUp = existing?.targetPriceAbove?.takeIf { it > 0L }
                    ?: (breakEven * 1.10).toLong().coerceAtLeast(breakEven + 10L)
                val targetDown = existing?.targetPriceBelow?.takeIf { it > 0L }
                    ?: (holding.avgPrice * 0.94).toLong().coerceAtLeast(1L)

                val rule = AlertRuleEntity(
                    insCode = resolvedCode,
                    symbol = matched?.symbol ?: holding.symbol,
                    minPumpScore = existing?.minPumpScore ?: 62,
                    minSignalScore = existing?.minSignalScore ?: 70,
                    notifyOnQueueBreak = true,
                    enabled = true,
                    lastTriggeredMillis = existing?.lastTriggeredMillis ?: 0L,
                    targetPriceAbove = targetUp,
                    targetPriceBelow = targetDown,
                    minVolumeRatio = existing?.minVolumeRatio ?: 1.8,
                    notifyOnBlockTrade = true
                )
                cacheDao.upsertAlertRule(rule)
                userRepository.upsertAlertRule(currentUserId, rule)
            }

            if (!backgroundAlertsEnabled.value) {
                userRepository.updateBackgroundAlertsEnabled(currentUserId, true)
            }
            MarketAlertWorker.schedule(appContext)
        }
    }

    fun upsertAlertRule(
        insCode: String,
        symbol: String,
        minPumpScore: Int = 65,
        minSignalScore: Int = 72,
        targetPriceAbove: Long = 0L,
        targetPriceBelow: Long = 0L,
        minVolumeRatio: Double = 0.0,
        notifyOnBlockTrade: Boolean = false,
        notifyOnQueueBreak: Boolean = true
    ) {
        viewModelScope.launch {
            val rule = AlertRuleEntity(
                insCode = insCode,
                symbol = symbol,
                minPumpScore = minPumpScore,
                minSignalScore = minSignalScore,
                notifyOnQueueBreak = notifyOnQueueBreak,
                enabled = true,
                targetPriceAbove = targetPriceAbove.coerceAtLeast(0L),
                targetPriceBelow = targetPriceBelow.coerceAtLeast(0L),
                minVolumeRatio = minVolumeRatio.coerceIn(0.0, 1000.0),
                notifyOnBlockTrade = notifyOnBlockTrade
            )
            cacheDao.upsertAlertRule(rule)
            userRepository.upsertAlertRule(currentUserId, rule)
                .onFailure { err -> _syncErrorMessage.value = err.localizedMessage ?: "خطا در ثبت قانون هشدار" }
        }
    }

    fun clearBackupStatusMessage() {
        _backupStatusMessage.value = null
    }

    fun testCustomApiConnection(config: CustomApiConfig) {
        viewModelScope.launch {
            _customApiTestState.value = CustomApiTestState.Testing
            _customApiTestState.value = repository.testCustomApiConnection(config)
        }
    }

    fun clearCustomApiTestState() {
        _customApiTestState.value = CustomApiTestState.Idle
    }

    fun saveAndApplyCustomApi(config: CustomApiConfig) {
        val sanitized = if (config.mode == CustomApiMode.OFFICIAL_TSETMC) {
            CustomApiConfig()
        } else {
            config.copy(
                url = config.url.trim(),
                headerOrParamName = config.headerOrParamName.trim(),
                apiKey = config.apiKey.trim(),
                displayName = config.displayName.trim()
            )
        }
        viewModelScope.launch {
            repository.updateCustomApiConfig(sanitized)
            prefsRepo.saveCustomApiConfig(sanitized)
            _useSandboxMode.value = false
            refreshMarket(showLoadingOnEmpty = true)
        }
    }

    fun resetCustomApiToOfficial() {
        viewModelScope.launch {
            val official = CustomApiConfig()
            repository.updateCustomApiConfig(official)
            prefsRepo.resetCustomApiConfig()
            _customApiTestState.value = CustomApiTestState.Idle
            _useSandboxMode.value = false
            refreshMarket(showLoadingOnEmpty = true)
        }
    }

    fun buildJournalCsv(): String {
        val priceMap = (_marketState.value as? MarketUiState.Ready)?.stocks
            ?.associate { it.insCode to it.lastPrice }.orEmpty()
        return PortfolioBackupCodec.exportJournalCsv(tradeJournal.value, priceMap)
    }

    fun buildPortfoliosCsv(): String {
        val priceMap = (_marketState.value as? MarketUiState.Ready)?.stocks
            ?.associate { it.insCode to it.lastPrice }.orEmpty()
        return PortfolioBackupCodec.exportPortfoliosCsv(portfolios.value, priceMap)
    }

    fun buildFullBackupJson(): String {
        return PortfolioBackupCodec.exportFullBackupJson(
            OfflineBackupPayload(
                portfolioCapitalRial = portfolioCapitalRial.value,
                riskPerTradePct = riskPerTradePct.value,
                watchlistCodes = userProfileState.value.watchlistCodes,
                portfolios = portfolios.value,
                tradeJournal = tradeJournal.value,
                customScreeners = customScreeners.value,
                alertRules = alertRules.value
            )
        )
    }

    fun importFullBackupJson(rawJson: String) {
        val parsed = PortfolioBackupCodec.parseFullBackupJson(rawJson)
        if (parsed == null) {
            _backupStatusMessage.value = "فرمت فایل پشتیبان معتبر نیست."
            return
        }
        viewModelScope.launch {
            try {
                userRepository.updatePortfolioSettings(
                    currentUserId,
                    parsed.portfolioCapitalRial,
                    parsed.riskPerTradePct
                )
                if (parsed.watchlistCodes.isNotEmpty()) {
                    userRepository.updateWatchlist(currentUserId, parsed.watchlistCodes)
                }
                val existingNames = portfolios.value.mapTo(HashSet()) { it.name }
                parsed.portfolios.forEach { p ->
                    if (p.name !in existingNames) {
                        val createdId = userRepository.createPortfolio(
                            currentUserId,
                            p.name,
                            p.watchlistCodes
                        ).getOrNull()
                        if (createdId != null && p.holdings.isNotEmpty()) {
                            userRepository.updatePortfolioHoldings(currentUserId, createdId, p.holdings)
                        }
                    }
                }
                parsed.tradeJournal.forEach { t ->
                    userRepository.addTradeJournal(
                        userId = currentUserId,
                        insCode = t.insCode,
                        symbol = t.symbol,
                        shares = t.shares,
                        entryPrice = t.entryPrice,
                        stopLossPrice = t.stopLossPrice,
                        targetPrice = t.targetPrice,
                        note = t.note
                    )
                }
                val existingScreenerNames = customScreeners.value.mapTo(HashSet()) { it.name }
                parsed.customScreeners.forEach { s ->
                    if (s.name !in existingScreenerNames) {
                        userRepository.addCustomScreener(currentUserId, s.name, s.conditions, s.onlyCodeToCode)
                    }
                }
                parsed.alertRules.forEach { r ->
                    cacheDao.upsertAlertRule(r)
                    userRepository.upsertAlertRule(currentUserId, r)
                }
                _backupStatusMessage.value =
                    "بازیابی کامل با موفقیت انجام شد (${parsed.portfolios.size} سبد، ${parsed.tradeJournal.size} معامله، ${parsed.alertRules.size} هشدار)."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _backupStatusMessage.value = e.localizedMessage ?: "خطا در بازیابی فایل پشتیبان"
            }
        }
    }

    fun deleteAlertRule(insCode: String) {
        viewModelScope.launch {
            cacheDao.deleteAlertRule(insCode)
            userRepository.deleteAlertRule(currentUserId, insCode)
                .onFailure { err -> _syncErrorMessage.value = err.localizedMessage ?: "خطا در حذف قانون هشدار" }
        }
    }

    fun openSymbolDetail(snapshot: StockSnapshot) {
        _symbolAiState.value = AiPanelState.Idle
        _symbolChatHistory.value = emptyList()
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
        _symbolChatHistory.value = emptyList()
    }

    fun clearSymbolChat() {
        _symbolChatHistory.value = emptyList()
        _symbolAiState.value = AiPanelState.Idle
    }

    private fun formatAiErrorMessage(error: Throwable, fallback: String): String {
        val rootMessages = generateSequence(error) { it.cause }
            .mapNotNull { it.message }
            .joinToString(" | ")
            .lowercase()
        val isGoogleUnreachable = error is TimeoutCancellationException ||
            error is UnknownHostException ||
            error is ConnectException ||
            error is SocketTimeoutException ||
            error is RequestTimeoutException ||
            "unable to resolve host" in rootMessages ||
            "failed to connect" in rootMessages ||
            "unknownhost" in rootMessages ||
            "network" in rootMessages ||
            "unavailable" in rootMessages ||
            "deadline" in rootMessages ||
            "app check" in rootMessages ||
            "internet" in rootMessages
        return if (isGoogleUnreachable) {
            "اتصال به سرورهای هوش مصنوعی گوگل (Gemini) برقرار نشد (احتمالاً به دلیل اینترنت ملی یا محدودیت دسترسی به گوگل). تمام نمودارها، تحلیل‌های ارزندگی، تابلوخوانی، بک‌تست و رادارهای بورس بدون نیاز به گوگل فعال هستند."
        } else {
            error.localizedMessage ?: fallback
        }
    }

    fun requestMarketAiBriefing() {
        val state = _marketState.value as? MarketUiState.Ready ?: return
        viewModelScope.launch {
            _marketAiState.value = AiPanelState.Loading
            try {
                val topValuable = valuableStocks.value
                    .take(5)
                    .map { it.stock }
                    .ifEmpty { state.stocks.sortedByDescending { it.signal.score }.take(5) }
                val pumps = state.stocks.filter { it.pumpScore >= 45 }.sortedByDescending { it.pumpScore }.take(5)
                val dumps = state.stocks.filter { it.dumpScore >= 45 }.sortedByDescending { it.dumpScore }.take(5)
                var latest = ""
                aiRepository.streamMarketBriefing(state.overview, topValuable, pumps, dumps).collect { partial ->
                    latest = partial
                    _marketAiState.value = AiPanelState.Streaming(partial)
                }
                if (latest.isNotBlank()) {
                    _marketAiState.value = AiPanelState.Ready(
                        text = latest,
                        isSamplePlaceholder = !aiRepository.isLiveGeminiConnected
                    )
                } else {
                    _marketAiState.value = AiPanelState.Error("پاسخی از مدل هوش مصنوعی دریافت نشد.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Market AI briefing timed out", e)
                _marketAiState.value = AiPanelState.Error(formatAiErrorMessage(e, "زمان پاسخ‌گویی هوش مصنوعی به پایان رسید."))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Market AI briefing failed", e)
                _marketAiState.value = AiPanelState.Error(formatAiErrorMessage(e, "خطا در دریافت گزارش هوش مصنوعی"))
            }
        }
    }

    fun requestSymbolAiAnalysis(question: String? = null) {
        val detail = _detailState.value as? DetailUiState.Ready ?: return
        if (!question.isNullOrBlank()) {
            sendSymbolChatMessage(question)
            return
        }
        viewModelScope.launch {
            _symbolAiState.value = AiPanelState.Loading
            try {
                var latest = ""
                aiRepository.streamSymbolAnalysis(detail.analysis, null).collect { partial ->
                    latest = partial
                    _symbolAiState.value = AiPanelState.Streaming(partial)
                }
                if (latest.isNotBlank()) {
                    _symbolChatHistory.value = _symbolChatHistory.value + listOf(
                        AiChatTurn(
                            id = "u_${System.nanoTime()}",
                            isUser = true,
                            text = "تحلیل جامع و سطوح کلیدی نماد ${detail.analysis.snapshot.symbol}"
                        ),
                        AiChatTurn(
                            id = "m_${System.nanoTime()}",
                            isUser = false,
                            text = latest
                        )
                    )
                    _symbolAiState.value = AiPanelState.Ready(
                        text = latest,
                        isSamplePlaceholder = !aiRepository.isLiveGeminiConnected
                    )
                } else {
                    _symbolAiState.value = AiPanelState.Error("پاسخی از مدل هوش مصنوعی دریافت نشد.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Symbol AI analysis timed out", e)
                _symbolAiState.value = AiPanelState.Error(formatAiErrorMessage(e, "زمان پاسخ‌گویی هوش مصنوعی به پایان رسید."))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Symbol AI analysis failed", e)
                _symbolAiState.value = AiPanelState.Error(formatAiErrorMessage(e, "خطا در تحلیل هوشمند نماد"))
            }
        }
    }

    fun sendSymbolChatMessage(message: String) {
        val detail = _detailState.value as? DetailUiState.Ready ?: return
        val trimmed = message.trim()
        if (trimmed.isEmpty()) return
        val priorHistory = _symbolChatHistory.value
        _symbolChatHistory.value = priorHistory + AiChatTurn(
            id = "u_${System.nanoTime()}",
            isUser = true,
            text = trimmed
        )
        viewModelScope.launch {
            _symbolAiState.value = AiPanelState.Loading
            try {
                var latest = ""
                aiRepository.streamSymbolChatReply(detail.analysis, priorHistory, trimmed).collect { partial ->
                    latest = partial
                    _symbolAiState.value = AiPanelState.Streaming(partial)
                }
                if (latest.isNotBlank()) {
                    _symbolChatHistory.value = _symbolChatHistory.value + AiChatTurn(
                        id = "m_${System.nanoTime()}",
                        isUser = false,
                        text = latest
                    )
                    _symbolAiState.value = AiPanelState.Ready(
                        text = latest,
                        isSamplePlaceholder = !aiRepository.isLiveGeminiConnected
                    )
                } else {
                    _symbolAiState.value = AiPanelState.Error("پاسخی از مدل هوش مصنوعی دریافت نشد.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Symbol chat reply timed out", e)
                _symbolAiState.value = AiPanelState.Error(formatAiErrorMessage(e, "زمان پاسخ‌گویی هوش مصنوعی به پایان رسید."))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Symbol chat reply failed", e)
                _symbolAiState.value = AiPanelState.Error(formatAiErrorMessage(e, "خطا در گفتگو با هوش مصنوعی"))
            }
        }
    }

    fun analyzeChartImage(bitmap: Bitmap, question: String? = null) {
        val detail = _detailState.value as? DetailUiState.Ready ?: return
        val symbol = detail.analysis.snapshot.symbol
        val userLabel = question?.trim()?.takeIf { it.isNotEmpty() } ?: "تحلیل تصویر نمودار نماد $symbol"
        _symbolChatHistory.value = _symbolChatHistory.value + AiChatTurn(
            id = "img_${System.nanoTime()}",
            isUser = true,
            text = userLabel,
            hasImage = true
        )
        viewModelScope.launch {
            _symbolAiState.value = AiPanelState.Loading
            try {
                var latest = ""
                aiRepository.streamChartImageAnalysis(bitmap, symbol, question).collect { partial ->
                    latest = partial
                    _symbolAiState.value = AiPanelState.Streaming(partial)
                }
                if (latest.isNotBlank()) {
                    _symbolChatHistory.value = _symbolChatHistory.value + AiChatTurn(
                        id = "m_${System.nanoTime()}",
                        isUser = false,
                        text = latest
                    )
                    _symbolAiState.value = AiPanelState.Ready(
                        text = latest,
                        isSamplePlaceholder = !aiRepository.isLiveGeminiConnected
                    )
                } else {
                    _symbolAiState.value = AiPanelState.Error("پاسخی برای تصویر چارت دریافت نشد.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chart image AI analysis timed out", e)
                _symbolAiState.value = AiPanelState.Error(formatAiErrorMessage(e, "زمان تحلیل تصویر چارت به پایان رسید."))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chart image AI analysis failed", e)
                _symbolAiState.value = AiPanelState.Error(formatAiErrorMessage(e, "خطا در تحلیل تصویر نمودار"))
            }
        }
    }

    fun requestPeerComparisonAi(first: StockSnapshot, second: StockSnapshot) {
        viewModelScope.launch {
            _peerCompareAiState.value = AiPanelState.Loading
            try {
                var latest = ""
                aiRepository.streamPeerComparison(first, second).collect { partial ->
                    latest = partial
                    _peerCompareAiState.value = AiPanelState.Streaming(partial)
                }
                if (latest.isNotBlank()) {
                    _peerCompareAiState.value = AiPanelState.Ready(
                        text = latest,
                        isSamplePlaceholder = !aiRepository.isLiveGeminiConnected
                    )
                } else {
                    _peerCompareAiState.value = AiPanelState.Error("پاسخی از مدل هوش مصنوعی دریافت نشد.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Peer comparison AI timed out", e)
                _peerCompareAiState.value = AiPanelState.Error(formatAiErrorMessage(e, "زمان پاسخ‌گویی هوش مصنوعی به پایان رسید."))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Peer comparison AI failed", e)
                _peerCompareAiState.value = AiPanelState.Error(formatAiErrorMessage(e, "خطا در مقایسه هوشمند نمادها"))
            }
        }
    }
}
