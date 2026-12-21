package com.example.model

enum class MarketBoard(val titleFa: String) {
    BOURSE("بورس تهران"),
    FARABOURSE("فرابورس"),
    PAYEH("بازار پایه فرابورس"),
    ETF("صندوق‌ها"),
    OPTIONS("اختیار معامله"),
    COMMODITY_ENERGY("کالا و انرژی"),
    OTHER("سایر / حق تقدم")
}

enum class SignalType(val titleFa: String, val shortFa: String) {
    STRONG_BUY("پتانسیل ممتاز", "ممتاز"),
    BUY("ارزنده / جذاب", "ارزنده"),
    NEUTRAL("خنثی / زیر نظر", "خنثی"),
    SELL("احتیاط عرضه", "احتیاط"),
    STRONG_SELL("فشار فروش / پرریسک", "پرریسک")
}

enum class RadarAlertType(val titleFa: String) {
    PRE_PUMP("پتانسیل پامپ پیش از وقوع"),
    PRE_DUMP("هشدار دامپ و تخلیه پیش از ریزش")
}

data class OrderBookLevel(
    val level: Int,
    val bidCount: Int,
    val bidVolume: Long,
    val bidPrice: Long,
    val askPrice: Long,
    val askVolume: Long,
    val askCount: Int
)

data class ClientTypeFlow(
    val buyIndividualVolume: Long = 0L,
    val buyLegalVolume: Long = 0L,
    val sellIndividualVolume: Long = 0L,
    val sellLegalVolume: Long = 0L,
    val buyIndividualCount: Int = 0,
    val buyLegalCount: Int = 0,
    val sellIndividualCount: Int = 0,
    val sellLegalCount: Int = 0,
    val buyIndividualValue: Long = 0L,
    val buyLegalValue: Long = 0L,
    val sellIndividualValue: Long = 0L,
    val sellLegalValue: Long = 0L,
    val cachedBuyerPowerRatio: Double? = null,
    val cachedBuyerPerCapitaRial: Double? = null,
    val cachedSellerPerCapitaRial: Double? = null
) {
    val buyerPerCapitaRial: Double
        get() = cachedBuyerPerCapitaRial
            ?: if (buyIndividualCount > 0) buyIndividualValue.toDouble() / buyIndividualCount else 0.0

    val sellerPerCapitaRial: Double
        get() = cachedSellerPerCapitaRial
            ?: if (sellIndividualCount > 0) sellIndividualValue.toDouble() / sellIndividualCount else 0.0

    val buyerPowerRatio: Double
        get() = cachedBuyerPowerRatio ?: run {
            val buyPerCapita = if (buyIndividualCount > 0) buyIndividualVolume.toDouble() / buyIndividualCount else 0.0
            val sellPerCapita = if (sellIndividualCount > 0) sellIndividualVolume.toDouble() / sellIndividualCount else 0.0
            if (sellPerCapita > 0.0) buyPerCapita / sellPerCapita else if (buyPerCapita > 0.0) 2.5 else 1.0
        }

    val netIndividualMoneyRial: Long
        get() = buyIndividualValue - sellIndividualValue

    val institutionalBuySharePct: Double
        get() {
            val total = buyIndividualVolume + buyLegalVolume
            return if (total > 0) (buyLegalVolume.toDouble() / total) * 100.0 else 0.0
        }

    val institutionalSellSharePct: Double
        get() {
            val total = sellIndividualVolume + sellLegalVolume
            return if (total > 0) (sellLegalVolume.toDouble() / total) * 100.0 else 0.0
        }
}

data class FundamentalMetrics(
    val eps: Double? = null,
    val pe: Double? = null,
    val sectorPe: Double? = null,
    val totalShares: Long = 0L,
    val marketCapRial: Long = 0L,
    val valuationLabel: String = "در حال ارزیابی بنیادی"
)

data class DailyCandle(
    val dateInt: Int,
    val dateLabel: String,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val last: Double,
    val volume: Long,
    val value: Long,
    val tradeCount: Int
)

data class MarketOverview(
    val totalIndex: Double,
    val totalIndexChange: Double,
    val totalIndexChangePct: Double,
    val equalWeightedIndex: Double,
    val equalWeightedChange: Double,
    val equalWeightedChangePct: Double,
    val totalTrades: Long,
    val totalVolume: Long,
    val totalValueRial: Long,
    val marketStateTitle: String,
    val lastUpdateTime: String,
    val lastDateLabel: String = "",
    val advancersCount: Int = 0,
    val declinersCount: Int = 0,
    val netMarketIndividualFlowRial: Long = 0L
)

data class TechnicalIndicators(
    val rsi14: Double,
    val macdLine: Double,
    val macdSignal: Double,
    val macdHistogram: Double,
    val ema9: Double,
    val ema20: Double,
    val ema50: Double,
    val sma20: Double,
    val bollingerUpper: Double,
    val bollingerMiddle: Double,
    val bollingerLower: Double,
    val bollingerBandwidthPct: Double,
    val stochK: Double,
    val stochD: Double,
    val atr14: Double,
    val adx14: Double,
    val mfi14: Double,
    val obvTrendRising: Boolean,
    val tenkanSen: Double,
    val kijunSen: Double,
    val pivotPoint: Double,
    val support1: Double,
    val support2: Double,
    val resistance1: Double,
    val resistance2: Double,
    val avgVolume20: Double,
    val volumeRatio20: Double,
    val senkouSpanA: Double = 0.0,
    val senkouSpanB: Double = 0.0,
    val chikouSpan: Double = 0.0,
    val pocPrice: Double = 0.0,
    val valueAreaLow: Double = 0.0,
    val valueAreaHigh: Double = 0.0
)

data class SignalAssessment(
    val score: Int, // 0..100
    val signalType: SignalType,
    val technicalScore: Int = 50,
    val smartMoneyScore: Int = 50,
    val volumeSurgeScore: Int = 50,
    val fundamentalScore: Int = 50,
    val entryPrice: Long,
    val stopLoss: Long,
    val target1: Long,
    val target2: Long,
    val riskRewardRatio: Double,
    val reasons: List<String>,
    val convictionGrade: String = "B",
    val newsCatalystCount: Int = 0,
    val newsImpactSummary: String? = null,
    val regimeAdjustedNote: String? = null,
    val historicalWinRatePct: Double? = null
)

data class PumpDumpAlert(
    val insCode: String,
    val symbol: String,
    val name: String,
    val lastPrice: Long,
    val lastChangePct: Double,
    val closingChangePct: Double,
    val alertType: RadarAlertType,
    val probabilityScore: Int, // 0..100
    val buyerPowerRatio: Double,
    val volumeRatio: Double,
    val netMoneyMillionTomans: Double,
    val bollingerSqueezePct: Double,
    val triggers: List<String>
)

data class SectorRotationStat(
    val sectorName: String,
    val symbolCount: Int,
    val bullishCount: Int,
    val netSmartMoneyRial: Long,
    val totalValueRial: Long,
    val avgChangePct: Double,
    val avgBuyerPower: Double,
    val rank: Int
)

data class MultiDayFlowSummary(
    val daysCount: Int,
    val netMoney3DRial: Long,
    val netMoney5DRial: Long,
    val avgBuyerPower3D: Double,
    val avgBuyerPower5D: Double,
    val consecutiveInflowDays: Int,
    val trendLabel: String
)

data class CodalNotice(
    val title: String,
    val publishDateTime: String,
    val category: String,
    val isHighImpact: Boolean,
    val url: String? = null,
    val isAssemblyOrCapitalEvent: Boolean = false
)

data class IntradayFlowPoint(
    val timeLabel: String,
    val buyerPowerRatio: Double,
    val netIndividualMoneyMT: Double,
    val buyerPerCapitaMT: Double,
    val sellerPerCapitaMT: Double,
    val lastPrice: Long
)

data class BacktestSummary(
    val evaluatedDays: Int,
    val totalTrades: Int,
    val winningTrades: Int,
    val winRatePct: Double,
    val avgReturnPct: Double,
    val maxDrawdownPct: Double
)

data class ShareChangeEvent(
    val dateInt: Int,
    val prevShares: Long,
    val newShares: Long
) {
    val ratio: Double
        get() = if (prevShares > 0L && newShares > prevShares) prevShares.toDouble() / newShares.toDouble() else 1.0
}

data class StockSnapshot(
    val insCode: String,
    val isin: String,
    val symbol: String,
    val name: String,
    val sectorName: String,
    val board: MarketBoard,
    val openPrice: Long,
    val lastPrice: Long,
    val closingPrice: Long,
    val yesterdayPrice: Long,
    val minPrice: Long,
    val maxPrice: Long,
    val tradeCount: Int,
    val volume: Long,
    val valueRial: Long,
    val baseVolume: Long,
    val eps: Double?,
    val pe: Double?,
    val sectorPe: Double? = null,
    val totalShares: Long = 0L,
    val lastUpdateDate: String = "",
    val lastUpdateTime: String = "",
    val minAllowedPrice: Long,
    val maxAllowedPrice: Long,
    val orderBook: List<OrderBookLevel>,
    val clientFlow: ClientTypeFlow,
    val sparkline: List<Double>,
    val signal: SignalAssessment,
    val pumpScore: Int,
    val dumpScore: Int,
    val pumpTriggers: List<String>,
    val dumpTriggers: List<String>,
    val avgVolume30: Long = 0L,
    val sectorRank: Int = 0,
    val sectorNetFlowRial: Long = 0L,
    val isCodeToCodeBullish: Boolean = false,
    val isQueueBreakDetected: Boolean = false,
    val isLowLiquidity: Boolean = false,
    val microstructureTags: List<String> = emptyList(),
    val newsImpactDelta: Int = 0,
    val matchedNewsCount: Int = 0,
    val latestNewsTitle: String? = null,
    val etfCancelNav: Long? = null,
    val etfNavBubblePct: Double? = null,
    val isFakeOrderBookSuspected: Boolean = false,
    val macroBetaKind: MacroBetaKind = MacroBetaKind.DOMESTIC_RIAL,
    val macroAlignmentNote: String? = null,
    val dividendYieldPct: Double? = null,
    val hasUpcomingAssemblyOrHalt: Boolean = false,
    val intradayMoneyVelocityRialPerMin: Double = 0.0,
    val queueDrainRatePctPerMin: Double = 0.0,
    val momentumFlowTag: String? = null
) {
    val priceChangeValidation: PriceChangeValidation
        get() = PriceChangeSanity.validate(
            lastPrice = lastPrice,
            closingPrice = closingPrice,
            yesterdayPrice = yesterdayPrice,
            board = board,
            minAllowedPrice = minAllowedPrice,
            maxAllowedPrice = maxAllowedPrice
        )

    val lastChangePct: Double
        get() = priceChangeValidation.lastChangePct

    val closingChangePct: Double
        get() = priceChangeValidation.closingChangePct

    val rawLastChangePct: Double
        get() = priceChangeValidation.rawLastChangePct

    val isPriceChangeAnomalous: Boolean
        get() = !priceChangeValidation.isReliable

    val isReopeningMove: Boolean
        get() = priceChangeValidation.isReopeningMove

    val priceChangeStatusNote: String?
        get() = priceChangeValidation.statusNote

    val tickDivergencePct: Double
        get() = if (closingPrice > 0) ((lastPrice - closingPrice).toDouble() / closingPrice) * 100.0 else 0.0

    val volumeToBaseRatio: Double
        get() = if (baseVolume > 0) volume.toDouble() / baseVolume else 1.0

    val volumeToAvg30Ratio: Double
        get() = if (avgVolume30 > 0L) volume.toDouble() / avgVolume30.toDouble() else volumeToBaseRatio

    val computedPe: Double?
        get() = pe ?: if (eps != null && eps > 0.0 && closingPrice > 0L) closingPrice.toDouble() / eps else null

    val marketCapRial: Long
        get() = if (totalShares > 0L && closingPrice > 0L) totalShares * closingPrice else 0L

    val isBuyQueue: Boolean
        get() = isOrderBookBuyQueue(
            orderBook = orderBook,
            maxAllowedPrice = maxAllowedPrice,
            lastPrice = lastPrice,
            yesterdayPrice = yesterdayPrice,
            maxPrice = maxPrice,
            tradeCount = tradeCount,
            volume = volume
        )

    val isSellQueue: Boolean
        get() = isOrderBookSellQueue(
            orderBook = orderBook,
            minAllowedPrice = minAllowedPrice,
            lastPrice = lastPrice,
            yesterdayPrice = yesterdayPrice,
            minPrice = minPrice,
            tradeCount = tradeCount,
            volume = volume
        )

    val orderBookBidAskRatio: Double
        get() {
            val bidVal = orderBook.sumOf { it.bidVolume.toDouble() * it.bidPrice }
            val askVal = orderBook.sumOf { it.askVolume.toDouble() * it.askPrice }
            return if (askVal > 0) bidVal / askVal else if (bidVal > 0) 5.0 else 1.0
        }
}

data class StockFullAnalysis(
    val snapshot: StockSnapshot,
    val fundamentals: FundamentalMetrics,
    val candles: List<DailyCandle>,
    val indicators: TechnicalIndicators,
    val signal: SignalAssessment,
    val pumpAlert: PumpDumpAlert?,
    val dumpAlert: PumpDumpAlert?,
    val isLiveDetailFetched: Boolean,
    val multiDayFlow: MultiDayFlowSummary? = null,
    val codalNotices: List<CodalNotice> = emptyList(),
    val backtest: BacktestSummary? = null,
    val candlesAdjustedCount: Int = 0,
    val intradayFlowSeries: List<IntradayFlowPoint> = emptyList(),
    val volumeProfile: VolumeProfileResult? = null,
    val relativeStrength: RelativeStrengthSeries? = null,
    val dividendSummary: DividendEventSummary? = null,
    val marketRegime: MarketRegimeAssessment? = null
)

enum class NewsImpact(val titleFa: String) {
    BULLISH_CATALYST("خبر محرک رشد"),
    BEARISH_RISK("هشدار / ریسک نزولی"),
    HIGH_IMPACT_DISCLOSURE("اطلاعیه بااهمیت"),
    NEUTRAL("اطلاع‌رسانی")
}

enum class NewsSourceKind(val titleFa: String) {
    CODAL("کدال"),
    SUPERVISOR("ناظر بورس"),
    BOURSENEWS("بورس‌نیوز"),
    EGHTESAD("اقتصادنیوز"),
    SENA("سنا")
}

data class MarketNewsItem(
    val id: String,
    val title: String,
    val summary: String,
    val publishDateTime: String,
    val source: NewsSourceKind,
    val matchedSymbol: String? = null,
    val matchedInsCode: String? = null,
    val impact: NewsImpact = NewsImpact.NEUTRAL,
    val impactScore: Int = 0, // positive = bullish catalyst, negative = bearish risk
    val url: String? = null
)

enum class InsiderFootprintKind(val titleFa: String) {
    CODE_TO_CODE_ACCUMULATION("جابجایی کدبه‌کد و تجمیع سنگین"),
    QUIET_VOLUME_SURGE("جهش حجم پنهان در محدوده آرام (احتمال پیش‌خبر)"),
    QUEUE_BREAK_SWEEP("صف‌شکنی و جمع‌آوری ناگهانی عرضه"),
    STEALTH_DISTRIBUTION("توزیع و خروج پنهان پیش از افت")
}

data class PreNewsAnomaly(
    val insCode: String,
    val symbol: String,
    val name: String,
    val sectorName: String,
    val kind: InsiderFootprintKind,
    val anomalyScore: Int,
    val isBullish: Boolean,
    val buyerPower: Double,
    val volumeRatio: Double,
    val buyerPerCapitaMT: Double,
    val netMoneyMT: Double,
    val lastChangePct: Double,
    val correlatedNewsTitle: String? = null,
    val triggers: List<String>
)

// Feature #1: Custom Pro Screener Builder
enum class ScreenerMetric(val titleFa: String, val unitFa: String) {
    BUYER_POWER("قدرت خریدار حقیقی", "x"),
    NET_MONEY_MT("خالص پول حقیقی", "م.ت"),
    VOLUME_RATIO("نسبت حجم به میانگین", "x"),
    SIGNAL_SCORE("امتیاز جامع ارزندگی", "از ۱۰۰"),
    LAST_CHANGE_PCT("تغییر آخرین معامله", "٪"),
    PE_RATIO("نسبت P/E", "x"),
    ORDERBOOK_RATIO("نسبت تقاضا به عرضه", "x")
}

enum class ScreenerOperator(val symbol: String, val titleFa: String) {
    GTE("≥", "حداقل"),
    LTE("≤", "حداکثر")
}

data class ScreenerCondition(
    val metric: ScreenerMetric,
    val operator: ScreenerOperator,
    val threshold: Double
)

data class CustomScreenerStrategy(
    val id: Long = 0L,
    val name: String,
    val conditions: List<ScreenerCondition>,
    val onlyCodeToCode: Boolean = false,
    val excludeLowLiquidity: Boolean = true
)

// Feature #2: Position Sizer & Trade Journal
data class PositionSizingPlan(
    val portfolioCapitalRial: Long,
    val riskPct: Double,
    val maxRiskRial: Long,
    val riskPerShareRial: Long,
    val recommendedShares: Long,
    val positionValueRial: Long,
    val positionWeightPct: Double,
    val expectedProfitT1Rial: Long,
    val expectedProfitT2Rial: Long,
    val breakEvenSellPrice: Long = 0L,
    val feeLabelFa: String = "کارمزد سهام",
    val atrTrailingStopPrice: Long = 0L,
    val partialExitSharesT1: Long = 0L,
    val remainingSharesT2: Long = 0L
)

enum class JournalTradeStatus(val titleFa: String) {
    OPEN("باز"),
    CLOSED("بسته شده")
}

data class TradeJournalRecord(
    val id: Long = 0L,
    val insCode: String,
    val symbol: String,
    val shares: Long,
    val entryPrice: Long,
    val stopLossPrice: Long,
    val targetPrice: Long,
    val exitPrice: Long? = null,
    val status: JournalTradeStatus = JournalTradeStatus.OPEN,
    val note: String = "",
    val openedAtMillis: Long = 0L,
    val closedAtMillis: Long? = null
)

data class JournalPerformanceSummary(
    val openCount: Int,
    val closedCount: Int,
    val winRatePct: Double,
    val realizedPnlRial: Long,
    val unrealizedPnlRial: Long,
    val equityCurvePoints: List<Double>
)

// Feature #3: Macro Parallel Markets & ETF NAV Bubble Arbitrage
data class MacroTicker(
    val id: String,
    val titleFa: String,
    val priceFormatted: String,
    val unitFa: String,
    val changePct: Double,
    val sourceLabel: String
)

data class EtfNavInfo(
    val insCode: String,
    val symbol: String,
    val cancelNav: Long,
    val issueNav: Long
)

// Feature #4: Auto Divergence & Auto Fibonacci
enum class DivergenceKind(val titleFa: String, val isBullish: Boolean) {
    BULLISH_RSI("واگرایی مثبت RSI", true),
    BEARISH_RSI("واگرایی منفی RSI", false),
    BULLISH_MACD("واگرایی مثبت MACD", true),
    BEARISH_MACD("واگرایی منفی MACD", false)
}

data class DivergenceSignal(
    val kind: DivergenceKind,
    val startIndex: Int,
    val endIndex: Int,
    val startPrice: Double,
    val endPrice: Double,
    val indicatorLabel: String
)

data class FibonacciLevel(
    val ratio: Double,
    val label: String,
    val price: Double,
    val isExtension: Boolean = false
)

data class FibonacciLevelsResult(
    val swingLowPrice: Double,
    val swingHighPrice: Double,
    val swingLowIndex: Int,
    val swingHighIndex: Int,
    val isUptrendSwing: Boolean,
    val levels: List<FibonacciLevel>
)

// Feature #5: Options & Block Trades Scanner
enum class OptionKind(val titleFa: String) {
    CALL("اختیار خرید (Call)"),
    PUT("اختیار فروش (Put)")
}

data class OptionContractItem(
    val insCode: String,
    val symbol: String,
    val underlyingSymbol: String,
    val kind: OptionKind,
    val strikePrice: Long,
    val premiumPrice: Long,
    val expiryDate: String,
    val volume: Long,
    val valueRial: Long,
    val openInterest: Long,
    val impliedLeverage: Double
)

data class OptionsMarketSummary(
    val contracts: List<OptionContractItem>,
    val callValueRial: Long,
    val putValueRial: Long,
    val putCallRatio: Double,
    val sentimentLabel: String
)

data class BlockTradeItem(
    val insCode: String,
    val symbol: String,
    val name: String,
    val price: Long,
    val volume: Long,
    val valueRial: Long,
    val changePct: Double,
    val tag: String
)

data class PortfolioHolding(
    val insCode: String,
    val symbol: String,
    val shares: Long,
    val avgPrice: Long
)

data class UserPortfolio(
    val id: String,
    val name: String,
    val watchlistCodes: List<String>,
    val holdings: List<PortfolioHolding>
)

data class AiChatTurn(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val hasImage: Boolean = false
)

enum class TseAssetFeeClass(
    val titleFa: String,
    val buyFeeRate: Double,
    val sellFeeRate: Double
) {
    EQUITY("سهام و حق‌تقدم", 0.00368, 0.00880),
    EQUITY_ETF("صندوق سهامی / اهرمی", 0.00116, 0.00119),
    GOLD_ETF("صندوق طلا", 0.00120, 0.00120),
    FIXED_INCOME_ETF("صندوق درآمد ثابت", 0.000375, 0.000375);

    val roundTripPct: Double
        get() = (buyFeeRate + sellFeeRate) * 100.0
}

enum class EtfCategory(val titleFa: String) {
    ALL("همه صندوق‌ها"),
    GOLD("طلا و سکه"),
    LEVERAGED("اهرمى"),
    EQUITY("سهامی"),
    FIXED_INCOME("درآمد ثابت")
}

data class TheoreticalReopenResult(
    val preClosePrice: Long,
    val dpsRial: Long,
    val cashIncreasePct: Double,
    val bonusIncreasePct: Double,
    val theoreticalPrice: Long,
    val rightShareTheoreticalPrice: Long,
    val priceAdjustmentPct: Double
)

data class ScreenerBacktestResult(
    val strategyName: String,
    val testedSymbolsCount: Int,
    val totalSignals: Int,
    val winRatePct: Double,
    val avgReturnPct: Double,
    val benchmarkReturnPct: Double,
    val excessReturnPct: Double,
    val maxDrawdownPct: Double,
    val topSymbols: List<String>
)

enum class MarketRegimeKind(val titleFa: String) {
    STRONG_BULLISH("روند صعودی پرقدرت"),
    MODERATE_BULLISH("صعودی متعادل"),
    RANGE_CHOPPY("بازار رنج و نوسانی"),
    BEARISH_PRESSURE("فشار فروش و ریسک نزولی")
}

data class MarketRegimeAssessment(
    val kind: MarketRegimeKind,
    val breadthRatioPct: Double,
    val netMarketFlowMT: Double,
    val buyQueueCount: Int,
    val sellQueueCount: Int,
    val signalGateNoteFa: String,
    val scoreAdjustmentBuy: Int,
    val minBullScoreThreshold: Int
)

enum class MacroBetaKind(val titleFa: String, val shortFa: String) {
    USD_EXPORT_LINKED("دلارمحور / صادراتی", "دلاری"),
    GOLD_COMMODITY("هم‌راستا با طلا", "طلامحور"),
    DOMESTIC_RIAL("ریالی / داخلی", "ریالی"),
    FIXED_INCOME("درآمد ثابت / کم‌ریسک", "درآمد ثابت")
}

data class DividendEventSummary(
    val estimatedDpsRial: Long? = null,
    val estimatedDpsYieldPct: Double? = null,
    val upcomingAssemblyDateHint: String? = null,
    val hasHaltOrMaterialWarning: Boolean = false,
    val highlightLabelFa: String? = null
)

data class VolumeProfileBin(
    val priceMid: Double,
    val totalVolume: Long,
    val ratioOfMax: Float
)

data class VolumeProfileResult(
    val pocPrice: Double,
    val valueAreaHigh: Double,
    val valueAreaLow: Double,
    val bins: List<VolumeProfileBin>
)

data class RelativeStrengthSeries(
    val ratioPoints: List<Double>,
    val dateLabels: List<String>,
    val rsReturnDeltaPct: Double,
    val isOutperforming: Boolean,
    val labelFa: String
)

data class BoardSentimentBreakdown(
    val board: MarketBoard,
    val totalCount: Int,
    val risingCount: Int,
    val fallingCount: Int,
    val unchangedCount: Int
) {
    val risingSharePct: Double
        get() = if (totalCount > 0) (risingCount.toDouble() / totalCount.toDouble()) * 100.0 else 0.0
}

data class MarketSentimentSummary(
    val risingCount: Int,
    val fallingCount: Int,
    val unchangedCount: Int,
    val totalSymbolsCount: Int,
    val tradedSymbolsCount: Int,
    val buyQueueCount: Int,
    val sellQueueCount: Int,
    val advancingValueRial: Long,
    val decliningValueRial: Long,
    val netIndividualFlowRial: Long,
    val equityNetIndividualFlowRial: Long = netIndividualFlowRial,
    val fixedIncomeNetFlowRial: Long = 0L,
    val goldCommodityNetFlowRial: Long = 0L,
    val sentimentScore: Int,
    val sentimentLabelFa: String,
    val breadthRatioPct: Double,
    val boardBreakdowns: List<BoardSentimentBreakdown>,
    val sourceTimestampLabel: String = "",
    val isFallbackSnapshot: Boolean = false
)

data class IntradayTapeSample(
    val timestampMillis: Long,
    val netIndividualMoneyRial: Long,
    val topBidVolume: Long,
    val topAskVolume: Long,
    val isBuyQueue: Boolean,
    val isSellQueue: Boolean
)

enum class PortfolioAlertKind(val titleFa: String, val isWarning: Boolean) {
    PRE_DUMP_RISK("ریسک پیش‌ریزش / خروج پول", true),
    NEAR_BREAKEVEN("نزدیک به قیمت سر‌به‌سر", false),
    CORPORATE_EVENT("رویداد کدال / مجمع", true),
    PROFIT_SURGE("جهش سود و ورود پول", false)
}

data class PortfolioSmartAlertItem(
    val insCode: String,
    val symbol: String,
    val kind: PortfolioAlertKind,
    val messageFa: String,
    val severityScore: Int
)

data class HoldingValuationItem(
    val holding: PortfolioHolding,
    val liveStock: StockSnapshot?,
    val feeClass: TseAssetFeeClass,
    val currentPrice: Long,
    val breakEvenPrice: Long,
    val costBasisWithFeeRial: Long,
    val marketValueGrossRial: Long,
    val netLiquidationValueRial: Long,
    val grossPnlRial: Long,
    val netPnlRial: Long,
    val netPnlPct: Double,
    val todayChangePct: Double,
    val todayPnlRial: Long,
    val portfolioWeightPct: Double
) {
    val hasLiveQuote: Boolean
        get() = liveStock != null
}

data class PortfolioValuationSummary(
    val totalCostWithFeeRial: Long,
    val totalMarketValueRial: Long,
    val totalNetLiquidationRial: Long,
    val totalGrossPnlRial: Long,
    val totalNetPnlRial: Long,
    val totalNetPnlPct: Double,
    val totalTodayPnlRial: Long,
    val totalTodayPnlPct: Double,
    val winnersCount: Int,
    val losersCount: Int,
    val items: List<HoldingValuationItem>
)

enum class IpoStatus(val titleFa: String, val badgeFa: String) {
    TODAY("عرضه اولیه امروز", "امروز"),
    UPCOMING("عرضه‌های روزهای آتی", "روزهای آتی"),
    RECENT("عرضه‌های اخیر / در حال پذیرش", "اخیر / پذیرش")
}

data class IpoOfferingItem(
    val id: String,
    val symbol: String,
    val companyName: String,
    val marketBoardFa: String,
    val status: IpoStatus,
    val offeringDateLabel: String,
    val priceRangeLabel: String,
    val maxSharesPerPerson: String,
    val methodLabel: String,
    val sourceLabel: String,
    val title: String,
    val summary: String,
    val url: String? = null,
    val matchedInsCode: String? = null,
    val estimatedCashLabel: String? = null
)

enum class InvestmentHorizon(
    val titleFa: String,
    val periodFa: String,
    val summaryFa: String
) {
    SHORT_TERM(
        titleFa = "کوتاه‌مدت",
        periodFa = "۳ تا ۱۴ روز کاری",
        summaryFa = "تمرکز بر شتاب پول هوشمند، صف‌شکنی، کدبه‌کد، جهش حجم و شکست فشردگی تکنیکال"
    ),
    MEDIUM_TERM(
        titleFa = "میان‌مدت",
        periodFa = "۱ تا ۳ ماهه",
        summaryFa = "تمرکز بر روند صعودی تاییدشده، هم‌راستایی چرخش صنایع، انباشت چندروزه، آلفا نسبت به شاخص و محرک کدال"
    ),
    LONG_TERM(
        titleFa = "بلندمدت",
        periodFa = "۳ تا ۱۲ ماهه بنیادی",
        summaryFa = "تمرکز بر سودآوری واقعی (EPS)، تخفیف P/E نسبت به گروه، بازده نقدی، عمق نقدشوندگی و ثبات کلان"
    )
}

enum class DiscoveryConvictionTier(val titleFa: String, val shortFa: String) {
    ELITE("فرصت ممتاز چندبعدی", "ممتاز"),
    STRONG("ارزنده و هم‌راستا", "ارزنده"),
    QUALIFIED("دارای پتانسیل رشد", "مستعد")
}

data class ValueFactorBreakdown(
    val technicalStructureScore: Int,
    val fundamentalValueScore: Int,
    val smartMoneyFlowScore: Int,
    val volumeAccumulationScore: Int,
    val newsCodalMacroScore: Int,
    val liquiditySafetyScore: Int
)

data class HorizonSuitability(
    val horizon: InvestmentHorizon,
    val score: Int,
    val tier: DiscoveryConvictionTier,
    val expectedUpsidePct: Double,
    val isEligible: Boolean,
    val disqualifierReason: String? = null,
    val thesisFa: String = ""
)

data class ValuableStockPick(
    val stock: StockSnapshot,
    val bestHorizon: InvestmentHorizon,
    val overallCompositeScore: Int,
    val tier: DiscoveryConvictionTier,
    val factors: ValueFactorBreakdown,
    val horizonScores: Map<InvestmentHorizon, HorizonSuitability>,
    val hasCandleVerification: Boolean,
    val rsi14: Double? = null,
    val adx14: Double? = null,
    val rsAlphaPct: Double? = null,
    val winRatePct: Double? = null,
    val estimatedDpsYieldPct: Double? = null,
    val supportPrice: Long,
    val targetRangeLow: Long,
    val targetRangeHigh: Long,
    val upsidePotentialPct: Double,
    val whyValuableReasons: List<String>,
    val catalystNotes: List<String>,
    val riskWarnings: List<String>
)

enum class BuyQueueVerdict(val titleFa: String, val badgeFa: String) {
    BUYABLE_FRESH("مناسب خرید (صف باپشتوانه)", "مناسب خرید"),
    WATCH_ON_PULLBACK("خرید پله‌ای در تعادل / رصد", "رصد و پله‌ای"),
    AVOID_OVERHEATED("نامناسب / اشباع و پرریسک تخلیه", "پرریسک / اشباع")
}

enum class BuyQueueStreakStatus(val titleFa: String) {
    MULTI_DAY_ACTIVE_STREAK("صف خرید متوالی چندروزه"),
    TODAY_FRESH_QUEUE("صف خرید تازه امروز"),
    RECENT_QUEUE_OPENED("صف‌دار روزهای اخیر (در تعادل)"),
    FORMING_NEAR_CEILING("در آستانه قفل صف خرید")
}

enum class BuyQueueFilter(val titleFa: String) {
    ALL("همه صف‌ها و مستعدها"),
    MULTI_DAY_RECENT("چندروزه اخیر"),
    ACTIVE_NOW("صف فعال لحظه‌ای"),
    SUITABLE_ONLY("مناسب خرید"),
    RECENT_OPENED("صف بازشده / تعادل")
}

enum class TapeReadingPattern(val titleFa: String, val badgeFa: String) {
    CODE_TO_CODE_ACCUMULATION("کدبه‌کد حقوقی به حقیقی و تجمیع هوشمند", "کدبه‌کد صعودی"),
    QUEUE_BREAK_SWEEP("صف‌شکنی و بلع عرضه در عمق تابلو", "صف‌شکنی"),
    SUSPICIOUS_BUY_VOLUME("جهش حجم مشکوک هم‌راستا با سرانه خریدار", "حجم مشکوک صعودی"),
    WHALE_DEMAND_BACKING("حمایت سرانه سنگین و تقاضای واقعی در سرخط", "پشتوانه سرانه"),
    INSTITUTIONAL_SUPPORT("حمایت و جمع‌آوری حقوقی در تابلو", "حمایت حقوقی"),
    FAKE_WALL_TRAP("هشدار دیوار سفارش صوری / تخلیه پنهان", "تله تابلو"),
    BALANCED_TAPE("جریان عادی و متعادل تابلو", "متعادل")
}

data class TapeReadingAssessment(
    val score: Int,
    val pattern: TapeReadingPattern,
    val buyerPerCapitaMT: Double,
    val sellerPerCapitaMT: Double,
    val buyerPowerRatio: Double,
    val volumeToAvgRatio: Double,
    val volumeToBaseRatio: Double,
    val tickDivergencePct: Double,
    val bidAskImbalanceRatio: Double,
    val institutionalBuySharePct: Double,
    val institutionalSellSharePct: Double,
    val moneyVelocityMTPerMin: Double,
    val isTrapWarning: Boolean,
    val findings: List<String>,
    val verdictFa: String
)

data class TapeReadingStockReport(
    val stock: StockSnapshot,
    val assessment: TapeReadingAssessment,
    val targetUpsideHintFa: String
)

data class TapeReadingMarketOverview(
    val scannedStocksCount: Int = 0,
    val codeToCodeCount: Int = 0,
    val queueBreakCount: Int = 0,
    val suspiciousVolumeCount: Int = 0,
    val fakeWallTrapCount: Int = 0,
    val avgMarketBuyerPower: Double = 1.0,
    val overallTapeSummaryFa: String = "",
    val topReports: List<TapeReadingStockReport> = emptyList()
)

data class BuyQueueAnalysisItem(
    val stock: StockSnapshot,
    val streakStatus: BuyQueueStreakStatus,
    val isLiveBuyQueue: Boolean,
    val consecutiveBuyQueueDays: Int,
    val recentBuyQueueDays7: Int,
    val queueValueRial: Long,
    val queueToAvgVolumeRatio: Double,
    val avgBidPerOrderRial: Double,
    val verdict: BuyQueueVerdict,
    val suitabilityScore: Int,
    val hasCandleVerification: Boolean,
    val rsi14: Double? = null,
    val macdHistogram: Double? = null,
    val adx14: Double? = null,
    val mfi14: Double? = null,
    val bollingerUpperBreakout: Boolean = false,
    val obvRising: Boolean = false,
    val trendAligned: Boolean = false,
    val rsAlphaPct: Double? = null,
    val hasBearishDivergence: Boolean = false,
    val multiDayFlow: MultiDayFlowSummary? = null,
    val tapeReading: TapeReadingAssessment? = null,
    val supportPrice: Long,
    val conservativeTargetPrice: Long,
    val optimisticTargetPrice: Long,
    val expectedUpsideLowPct: Double,
    val expectedUpsideHighPct: Double,
    val targetBasisFa: String,
    val smartMoneySummaryFa: String,
    val technicalSummaryFa: String,
    val positiveFactors: List<String>,
    val riskWarnings: List<String>,
    val conclusionFa: String
)

data class BuyQueueMarketSummary(
    val totalAnalyzedCount: Int = 0,
    val liveBuyQueueCount: Int = 0,
    val multiDayStreakCount: Int = 0,
    val recentOpenedQueueCount: Int = 0,
    val buyableCount: Int = 0,
    val watchPullbackCount: Int = 0,
    val avoidCount: Int = 0,
    val totalQueueValueRial: Long = 0L,
    val avgBuyerPower: Double = 1.0,
    val topSectorsFa: List<String> = emptyList(),
    val boardCounts: Map<MarketBoard, Int> = emptyMap(),
    val overallConclusionFa: String = "",
    val items: List<BuyQueueAnalysisItem> = emptyList(),
    val tapeReadingSummary: TapeReadingMarketOverview = TapeReadingMarketOverview()
)

fun isOrderBookBuyQueue(
    orderBook: List<OrderBookLevel>,
    maxAllowedPrice: Long,
    lastPrice: Long,
    yesterdayPrice: Long,
    maxPrice: Long = lastPrice,
    tradeCount: Int = 0,
    volume: Long = 0L
): Boolean {
    val top = orderBook.firstOrNull { it.bidPrice > 0L || it.askPrice > 0L || it.bidVolume > 0L || it.askVolume > 0L }
    if (top != null) {
        val noBestAsk = top.askVolume <= 0L || top.askPrice <= 0L
        if (!noBestAsk || top.bidVolume <= 0L || top.bidPrice <= 0L) return false
        if (maxAllowedPrice > 0L) {
            val tolerance = maxOf(2L, (maxAllowedPrice * 0.0015).toLong())
            return top.bidPrice >= maxAllowedPrice - tolerance
        }
        if (yesterdayPrice > 0L && top.bidPrice > yesterdayPrice && top.bidPrice >= lastPrice) {
            val gainPct = ((top.bidPrice - yesterdayPrice).toDouble() / yesterdayPrice.toDouble()) * 100.0
            return gainPct >= 1.8
        }
        return false
    }
    if (maxAllowedPrice > 0L && lastPrice > 0L && yesterdayPrice > 0L && lastPrice > yesterdayPrice) {
        val tolerance = maxOf(2L, (maxAllowedPrice * 0.001).toLong())
        return lastPrice >= maxAllowedPrice - tolerance &&
            (maxPrice <= 0L || lastPrice >= maxPrice - tolerance) &&
            (tradeCount > 0 || volume > 0L)
    }
    return false
}

fun isOrderBookSellQueue(
    orderBook: List<OrderBookLevel>,
    minAllowedPrice: Long,
    lastPrice: Long,
    yesterdayPrice: Long,
    minPrice: Long = lastPrice,
    tradeCount: Int = 0,
    volume: Long = 0L
): Boolean {
    val top = orderBook.firstOrNull { it.bidPrice > 0L || it.askPrice > 0L || it.bidVolume > 0L || it.askVolume > 0L }
    if (top != null) {
        val noBestBid = top.bidVolume <= 0L || top.bidPrice <= 0L
        if (!noBestBid || top.askVolume <= 0L || top.askPrice <= 0L) return false
        if (minAllowedPrice > 0L) {
            val tolerance = maxOf(2L, (minAllowedPrice * 0.0015).toLong())
            return top.askPrice <= minAllowedPrice + tolerance
        }
        if (yesterdayPrice > 0L && top.askPrice < yesterdayPrice && top.askPrice <= lastPrice) {
            val lossPct = ((yesterdayPrice - top.askPrice).toDouble() / yesterdayPrice.toDouble()) * 100.0
            return lossPct >= 1.8
        }
        return false
    }
    if (minAllowedPrice > 0L && lastPrice > 0L && yesterdayPrice > 0L && lastPrice < yesterdayPrice) {
        val tolerance = maxOf(2L, (minAllowedPrice * 0.001).toLong())
        return lastPrice <= minAllowedPrice + tolerance &&
            (minPrice <= 0L || lastPrice <= minPrice + tolerance) &&
            (tradeCount > 0 || volume > 0L)
    }
    return false
}


