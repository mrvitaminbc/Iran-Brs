package com.example.data.remote

import com.example.model.BlockTradeItem
import com.example.model.ClientTypeFlow
import com.example.model.DailyCandle
import com.example.model.EtfNavInfo
import com.example.model.MacroTicker
import com.example.model.MarketBoard
import com.example.model.MarketOverview
import com.example.model.NewsSourceKind
import com.example.model.OptionContractItem
import com.example.model.OptionKind
import com.example.model.OrderBookLevel
import kotlin.math.roundToLong
import kotlin.math.sin

/**
 * Offline Sandbox dataset used ONLY when live TSETMC servers are unreachable/geo-blocked
 * and the user explicitly chooses to inspect the analysis tools in Offline Sandbox Mode.
 * Always clearly labeled in the UI as simulated sandbox data.
 */
object OfflineSandboxMarketProvider {

    data class SandboxSeed(
        val insCode: String,
        val isin: String,
        val symbol: String,
        val name: String,
        val sector: String,
        val board: MarketBoard,
        val basePrice: Long,
        val lastPct: Double,
        val closingPct: Double,
        val buyerPower: Double,
        val volRatio: Double,
        val scenario: Scenario
    )

    enum class Scenario {
        PRE_PUMP_ACCUMULATION,
        STRONG_BREAKOUT,
        PRE_DUMP_DISTRIBUTION,
        BEARISH_SELLOFF,
        BALANCED_RANGE,
        BUY_QUEUE_FRESH,
        BUY_QUEUE_ZERO_TRADE_LOCKED,
        BUY_QUEUE_OVERHEATED,
        RECENT_QUEUE_OPENED
    }

    private val seeds = listOf(
        SandboxSeed("46348559193224090", "IRO1FOLD0001", "فولاد", "فولاد مبارکه اصفهان", "فلزات اساسی", MarketBoard.BOURSE, 5240L, 2.8, 1.9, 2.35, 2.4, Scenario.STRONG_BREAKOUT),
        SandboxSeed("35425587644337450", "IRO1MSMI0001", "فملی", "ملی صنایع مس ایران", "فلزات اساسی", MarketBoard.BOURSE, 8450L, 1.9, 1.1, 2.65, 2.9, Scenario.PRE_PUMP_ACCUMULATION),
        SandboxSeed("65883838195688438", "IRO1IKCO0001", "خودرو", "ایران خودرو", "خودرو و ساخت قطعات", MarketBoard.BOURSE, 2860L, -3.4, -1.8, 0.58, 2.7, Scenario.PRE_DUMP_DISTRIBUTION),
        SandboxSeed("2400322364771558", "IRO1TAMN0001", "شستا", "سرمایه گذاری تامین اجتماعی", "شرکتهای چندرشته ای صنعتی", MarketBoard.BOURSE, 1690L, 0.7, 0.3, 1.85, 1.6, Scenario.BALANCED_RANGE),
        SandboxSeed("778253364357513", "IRO1BMLT0001", "وبملت", "بانک ملت", "بانکها و موسسات اعتباری", MarketBoard.BOURSE, 3120L, 3.6, 2.7, 2.42, 2.2, Scenario.STRONG_BREAKOUT),
        SandboxSeed("7745894403636165", "IRO1PNES0001", "شپنا", "پالایش نفت اصفهان", "فراورده های نفتی", MarketBoard.BOURSE, 6720L, 1.4, 0.6, 2.90, 3.1, Scenario.PRE_PUMP_ACCUMULATION),
        SandboxSeed("48990026850202503", "IRO1SIPA0001", "خساپا", "سایپا", "خودرو و ساخت قطعات", MarketBoard.BOURSE, 2140L, -4.1, -3.2, 0.45, 2.1, Scenario.BEARISH_SELLOFF),
        SandboxSeed("55254206302462116", "IRO5ARFA0001", "ارفع", "آهن و فولاد ارفع", "فلزات اساسی", MarketBoard.FARABOURSE, 14800L, 1.7, 0.8, 2.75, 2.8, Scenario.PRE_PUMP_ACCUMULATION),
        SandboxSeed("22811176775480091", "IRO1PKOD0001", "شپدیس", "پتروشیمی پردیس", "محصولات شیمیایی", MarketBoard.BOURSE, 92400L, -1.9, -0.5, 0.62, 2.5, Scenario.PRE_DUMP_DISTRIBUTION),
        SandboxSeed("38690497082972748", "IRO5ZAGH0001", "زاگرس", "پتروشیمی زاگرس", "محصولات شیمیایی", MarketBoard.FARABOURSE, 118500L, 2.9, 2.2, 2.15, 1.9, Scenario.STRONG_BREAKOUT),
        SandboxSeed("30187250923415730", "IRO5GHRP0001", "غدیر", "سرمایه گذاری غدیر", "شرکتهای چندرشته ای صنعتی", MarketBoard.BOURSE, 7180L, 1.2, 0.4, 2.40, 2.6, Scenario.PRE_PUMP_ACCUMULATION),
        SandboxSeed("51617145873056483", "IRT1AHRM0001", "اهرم", "صندوق سهامی اهرم کاریزما", "صندوق‌های سرمایه‌گذاری", MarketBoard.ETF, 24600L, 4.2, 3.5, 1.95, 2.3, Scenario.STRONG_BREAKOUT),
        SandboxSeed("28864540805361867", "IRO1BRKT0001", "برکت", "گروه دارویی برکت", "مواد و محصولات دارویی", MarketBoard.BOURSE, 9350L, -2.6, -1.1, 0.54, 2.8, Scenario.PRE_DUMP_DISTRIBUTION),
        SandboxSeed("66541925763022612", "IRO5MELT0001", "وملت", "بیمه ملت", "بیمه و صندوق بازنشستگی", MarketBoard.FARABOURSE, 4390L, 1.5, 0.7, 2.55, 2.7, Scenario.PRE_PUMP_ACCUMULATION),
        SandboxSeed("17914401175772326", "IRO1KGLD0001", "کگل", "معدنی و صنعتی گل گهر", "استخراج کانه‌های فلزی", MarketBoard.BOURSE, 7920L, 2.4, 1.8, 2.05, 1.7, Scenario.STRONG_BREAKOUT),
        SandboxSeed("35366681030756042", "IRO1KCHM0001", "کچاد", "معدنی و صنعتی چادرملو", "استخراج کانه‌های فلزی", MarketBoard.BOURSE, 5610L, 0.9, 0.6, 1.38, 1.2, Scenario.BALANCED_RANGE),
        SandboxSeed("14079693677610396", "IRT1A1YM0001", "عیار", "صندوق طلای عیار مفید", "صندوق‌های سرمایه‌گذاری", MarketBoard.ETF, 118_500L, 1.6, 1.2, 1.82, 1.9, Scenario.STRONG_BREAKOUT),
        SandboxSeed("32356488946354726", "IRT1KAMD0001", "کمند", "صندوق درآمد ثابت کمند", "صندوق‌های سرمایه‌گذاری", MarketBoard.ETF, 10_040L, 0.1, 0.1, 1.15, 1.1, Scenario.BALANCED_RANGE),
        SandboxSeed("41928374651029384", "IRO7FAFZ0001", "فافزا", "صنایع شیمیایی و معدنی پایه", "بازار پایه فرابورس", MarketBoard.PAYEH, 4_250L, 2.1, 1.5, 1.92, 2.0, Scenario.STRONG_BREAKOUT),
        SandboxSeed("51928374651029385", "IRK1SHMS0001", "شمش۱", "گواهی سپرده شمش نقره / طلا", "بورس کالا و انرژی", MarketBoard.COMMODITY_ENERGY, 74_500L, 1.1, 0.9, 1.68, 1.5, Scenario.BALANCED_RANGE),
        SandboxSeed("62948571928374611", "IRO1TRNS0001", "شتران", "پالایش نفت تهران", "فراورده های نفتی", MarketBoard.BOURSE, 3_620L, 6.95, 5.10, 2.72, 2.8, Scenario.BUY_QUEUE_FRESH),
        SandboxSeed("73948571928374622", "IRO1TSCO0001", "تاصیکو", "سرمایه‌گذاری صدر تامین", "استخراج کانه‌های فلزی", MarketBoard.BOURSE, 4_850L, 6.98, 6.45, 0.84, 1.3, Scenario.BUY_QUEUE_OVERHEATED),
        SandboxSeed("84948571928374633", "IRO1SAPA0001", "وساپا", "سرمایه‌گذاری سایپا", "سرمایه گذاریها", MarketBoard.BOURSE, 1_940L, 2.40, 2.15, 1.78, 2.5, Scenario.RECENT_QUEUE_OPENED),
        SandboxSeed("91948571928374644", "IRO5ARYA0001", "آریا", "پلیمر آریا ساسول", "محصولات شیمیایی", MarketBoard.FARABOURSE, 48_500L, 6.96, 5.30, 2.65, 2.6, Scenario.BUY_QUEUE_FRESH),
        SandboxSeed("92948571928374655", "IRO7CHKN0001", "چکارن", "صنایع کارتن پلاست پایه", "محصولات کاغذی", MarketBoard.PAYEH, 3_200L, 2.97, 2.97, 2.35, 0.25, Scenario.BUY_QUEUE_ZERO_TRADE_LOCKED),
        SandboxSeed("93948571928374666", "IRT1SHTB0001", "شتاب", "صندوق سهامی اهرمی شتاب", "صندوق‌های سرمایه‌گذاری", MarketBoard.ETF, 16_400L, 6.95, 5.60, 2.48, 2.5, Scenario.BUY_QUEUE_FRESH),
        SandboxSeed("94948571928374677", "IRK1SEKE0001", "سکه۰۵", "گواهی سپرده سکه طلا رفاه", "بورس کالا و انرژی", MarketBoard.COMMODITY_ENERGY, 585_000L, 4.95, 4.10, 2.28, 2.2, Scenario.BUY_QUEUE_FRESH)
    )

    fun buildMarketOverview(): MarketOverview {
        return MarketOverview(
            totalIndex = 2_486_320.4,
            totalIndexChange = 24_810.6,
            totalIndexChangePct = 1.01,
            equalWeightedIndex = 794_115.8,
            equalWeightedChange = 9_450.2,
            equalWeightedChangePct = 1.20,
            totalTrades = 418_920,
            totalVolume = 9_840_000_000L,
            totalValueRial = 68_450_000_000_000L,
            marketStateTitle = "حالت آزمایشی آفلاین (داده‌های شبیه‌سازی‌شده)",
            lastUpdateTime = "12:30:00",
            advancersCount = 11,
            declinersCount = 5,
            netMarketIndividualFlowRial = 4_820_000_000_000L
        )
    }

    fun buildRawMarket(): Pair<List<RawMarketItem>, Map<String, ClientTypeFlow>> {
        val rawItems = mutableListOf<RawMarketItem>()
        val flows = mutableMapOf<String, ClientTypeFlow>()

        seeds.forEachIndexed { idx, seed ->
            val yesterday = seed.basePrice
            val last = (yesterday * (1.0 + seed.lastPct / 100.0)).roundToLong()
            val closing = (yesterday * (1.0 + seed.closingPct / 100.0)).roundToLong()
            val open = (yesterday * (1.0 + (seed.closingPct * 0.4) / 100.0)).roundToLong()
            val minP = minOf(yesterday, last, open) - (yesterday * 0.008).roundToLong()
            val maxP = maxOf(yesterday, last, open) + (yesterday * 0.011).roundToLong()
            val baseVol = 12_000_000L + idx * 1_500_000L
            val isZeroTradeLocked = seed.scenario == Scenario.BUY_QUEUE_ZERO_TRADE_LOCKED
            val volume = if (isZeroTradeLocked) 280_000L else (baseVol * seed.volRatio * 1.4).roundToLong()
            val value = volume * closing
            val tradeCount = if (isZeroTradeLocked) 1 else (3_200 + idx * 450)

            val limitPct = when (seed.board) {
                MarketBoard.PAYEH -> 0.03
                MarketBoard.COMMODITY_ENERGY -> 0.05
                else -> 0.07
            }
            val minAllowed = (yesterday * (1.0 - limitPct)).roundToLong()
            val maxAllowed = (yesterday * (1.0 + limitPct)).roundToLong()
            val isLockedQueueSeed = seed.scenario == Scenario.BUY_QUEUE_FRESH ||
                seed.scenario == Scenario.BUY_QUEUE_ZERO_TRADE_LOCKED ||
                seed.scenario == Scenario.BUY_QUEUE_OVERHEATED
            val effectiveLast = if (isLockedQueueSeed) maxAllowed else last

            val orderBook = (1..5).map { level ->
                val spreadStep = (yesterday * 0.003).roundToLong().coerceAtLeast(10L)
                if (isLockedQueueSeed) {
                    val isFresh = seed.scenario == Scenario.BUY_QUEUE_FRESH || seed.scenario == Scenario.BUY_QUEUE_ZERO_TRADE_LOCKED
                    val bidP = (maxAllowed - (level - 1) * spreadStep).coerceAtLeast(minAllowed)
                    val qCount = if (level == 1) (if (isFresh) 38 else 420) else (22 - level * 3)
                    val qVol = if (level == 1) (if (isFresh) 28_500_000L else 64_000_000L) else 4_500_000L / level
                    OrderBookLevel(
                        level = level,
                        bidCount = qCount,
                        bidVolume = qVol,
                        bidPrice = bidP,
                        askPrice = 0L,
                        askVolume = 0L,
                        askCount = 0
                    )
                } else {
                    val bidP = (effectiveLast - (level - 1) * spreadStep).coerceAtLeast(minAllowed)
                    val askP = (effectiveLast + level * spreadStep).coerceAtMost(maxAllowed)
                    val bidMult = if (seed.buyerPower > 1.5) 2.2 else 0.7
                    val askMult = if (seed.buyerPower < 0.8) 2.4 else 0.9
                    OrderBookLevel(
                        level = level,
                        bidCount = (18 - level * 2) + if (bidMult > 1.5) 12 else 0,
                        bidVolume = ((850_000L / level) * bidMult).roundToLong(),
                        bidPrice = bidP,
                        askPrice = askP,
                        askVolume = ((720_000L / level) * askMult).roundToLong(),
                        askCount = (14 - level) + if (askMult > 1.5) 14 else 0
                    )
                }
            }

            rawItems.add(
                RawMarketItem(
                    insCode = seed.insCode,
                    isin = seed.isin,
                    symbol = seed.symbol,
                    name = seed.name,
                    sectorName = seed.sector,
                    board = seed.board,
                    openPrice = open,
                    lastPrice = effectiveLast,
                    closingPrice = closing,
                    yesterdayPrice = yesterday,
                    minPrice = minP,
                    maxPrice = maxP,
                    tradeCount = tradeCount,
                    volume = volume,
                    valueRial = value,
                    baseVolume = baseVol,
                    eps = (seed.basePrice / 7.8),
                    pe = 7.8 + (idx % 4) * 0.9,
                    minAllowedPrice = minAllowed,
                    maxAllowedPrice = maxAllowed,
                    orderBook = orderBook
                )
            )

            val buyICount = 1_450 + idx * 120
            val sellICount = (buyICount * seed.buyerPower * 0.95).toInt().coerceAtLeast(400)
            val buyIVol = (volume * 0.72).roundToLong()
            val sellIVol = if (seed.buyerPower > 1.2) (volume * 0.56).roundToLong() else (volume * 0.84).roundToLong()
            val buyNVol = volume - buyIVol
            val sellNVol = volume - sellIVol

            flows[seed.insCode] = ClientTypeFlow(
                buyIndividualVolume = buyIVol,
                buyLegalVolume = buyNVol,
                sellIndividualVolume = sellIVol,
                sellLegalVolume = sellNVol,
                buyIndividualCount = buyICount,
                buyLegalCount = 12 + (idx % 7),
                sellIndividualCount = sellICount,
                sellLegalCount = 15 + (idx % 9),
                buyIndividualValue = buyIVol * closing,
                buyLegalValue = buyNVol * closing,
                sellIndividualValue = sellIVol * closing,
                sellLegalValue = sellNVol * closing
            )
        }
        return rawItems to flows
    }

    fun buildHistoricalCandles(insCode: String, currentLast: Long): List<DailyCandle> {
        val seed = seeds.find { it.insCode == insCode }
        val scenario = seed?.scenario ?: Scenario.BALANCED_RANGE
        val count = 120
        val candles = mutableListOf<DailyCandle>()
        var price = (currentLast * when (scenario) {
            Scenario.STRONG_BREAKOUT -> 0.75
            Scenario.PRE_PUMP_ACCUMULATION -> 0.89
            Scenario.PRE_DUMP_DISTRIBUTION -> 0.70
            Scenario.BEARISH_SELLOFF -> 1.22
            Scenario.BALANCED_RANGE -> 0.94
            Scenario.BUY_QUEUE_FRESH -> 0.84
            Scenario.BUY_QUEUE_ZERO_TRADE_LOCKED -> 0.90
            Scenario.BUY_QUEUE_OVERHEATED -> 0.62
            Scenario.RECENT_QUEUE_OPENED -> 0.78
        })

        val baseVol = 15_000_000L
        val queueGain = when (seed?.board) {
            MarketBoard.PAYEH -> 0.028
            MarketBoard.COMMODITY_ENERGY -> 0.045
            else -> 0.049
        }
        for (i in 0 until count) {
            val progress = i.toDouble() / count
            val wave = sin(i * 0.35 + insCode.hashCode().toDouble()) * 0.015
            val isQueueBar = when (scenario) {
                Scenario.BUY_QUEUE_FRESH, Scenario.BUY_QUEUE_ZERO_TRADE_LOCKED -> i >= count - 2
                Scenario.BUY_QUEUE_OVERHEATED -> i >= count - 5
                Scenario.RECENT_QUEUE_OPENED -> i in (count - 4)..(count - 2)
                else -> false
            }
            val drift = when {
                isQueueBar -> queueGain
                scenario == Scenario.PRE_PUMP_ACCUMULATION -> {
                    if (i > 95) 0.001 + wave * 0.25 else 0.002 + wave
                }
                scenario == Scenario.STRONG_BREAKOUT -> {
                    if (i > 98) 0.011 + wave * 0.5 else 0.0022 + wave
                }
                scenario == Scenario.BUY_QUEUE_FRESH || scenario == Scenario.BUY_QUEUE_ZERO_TRADE_LOCKED -> {
                    if (i >= count - 12 && i < count - 2) -0.004 + wave * 0.25 else 0.0012 + wave * 0.6
                }
                scenario == Scenario.BUY_QUEUE_OVERHEATED -> {
                    if (i >= count - 18) 0.016 else 0.004 + wave * 0.5
                }
                scenario == Scenario.RECENT_QUEUE_OPENED -> {
                    if (i == count - 1) 0.014 else 0.0015 + wave * 0.6
                }
                scenario == Scenario.PRE_DUMP_DISTRIBUTION -> {
                    if (i > 100) -0.003 + wave * 0.7 else 0.0065 + wave
                }
                scenario == Scenario.BEARISH_SELLOFF -> -0.003 + wave
                else -> 0.0008 + wave
            }
            val open = if (isQueueBar) (price * (1.0 + queueGain * 0.94)).coerceAtLeast(100.0) else price
            val close = (price * (1.0 + drift)).coerceAtLeast(100.0)
            val spread = when {
                isQueueBar -> 0.0025
                scenario == Scenario.PRE_PUMP_ACCUMULATION && i > 95 -> 0.008 // tight Bollinger squeeze!
                else -> 0.022
            }
            val high = if (isQueueBar) close else maxOf(open, close) * (1.0 + spread * (0.4 + 0.3 * progress))
            val low = if (isQueueBar) (close * 0.996) else minOf(open, close) * (1.0 - spread * 0.45)

            val volMult = when {
                scenario == Scenario.BUY_QUEUE_FRESH && isQueueBar -> 2.4
                scenario == Scenario.BUY_QUEUE_ZERO_TRADE_LOCKED && isQueueBar -> 0.45
                scenario == Scenario.BUY_QUEUE_OVERHEATED && isQueueBar -> 0.55
                scenario == Scenario.RECENT_QUEUE_OPENED && i >= count - 4 -> 2.3
                scenario == Scenario.PRE_PUMP_ACCUMULATION && i > 112 -> 2.7
                scenario == Scenario.PRE_DUMP_DISTRIBUTION && i > 113 -> 2.8
                scenario == Scenario.STRONG_BREAKOUT && i > 108 -> 2.1
                else -> 0.8 + (i % 5) * 0.12
            }
            val volume = (baseVol * volMult).roundToLong()

            val dayNum = 20260101 + i
            candles.add(
                DailyCandle(
                    dateInt = dayNum,
                    dateLabel = "روز ${i + 1}",
                    open = open,
                    high = high,
                    low = low,
                    close = close,
                    last = close,
                    volume = volume,
                    value = (volume * close).roundToLong(),
                    tradeCount = (2500 * volMult).toInt()
                )
            )
            price = close
        }

        // Anchor last candle to currentLast smoothly
        val lastC = candles.last()
        val keepQueueLockedShape = scenario == Scenario.BUY_QUEUE_FRESH ||
            scenario == Scenario.BUY_QUEUE_ZERO_TRADE_LOCKED ||
            scenario == Scenario.BUY_QUEUE_OVERHEATED
        candles[candles.lastIndex] = lastC.copy(
            close = currentLast.toDouble(),
            last = currentLast.toDouble(),
            high = if (keepQueueLockedShape) currentLast.toDouble() else maxOf(lastC.high, currentLast.toDouble()),
            low = if (keepQueueLockedShape) (currentLast * 0.997) else minOf(lastC.low, currentLast.toDouble())
        )
        return candles
    }

    fun buildSandboxMacroTickers(): List<MacroTicker> = listOf(
        MacroTicker("usdt_sim", "دلار / تتر (آفلاین)", "۸۲,۴۵۰", "تومان", +0.85, "نمونه"),
        MacroTicker("gold18_sim", "طلای ۱۸ عیار (آفلاین)", "۵,۱۲۰,۰۰۰", "تومان", +1.15, "نمونه"),
        MacroTicker("sekee_sim", "سکه امامی (آفلاین)", "۵۸,۹۰۰,۰۰۰", "تومان", +0.92, "نمونه"),
        MacroTicker("brent_sim", "نفت برنت (آفلاین)", "۷۴.۸۰", "دلار", +1.40, "نمونه"),
        MacroTicker("ons_sim", "اونس طلا (آفلاین)", "۲,۶۸۵.۰", "دلار", +0.62, "نمونه"),
        MacroTicker("copper_sim", "مس جهانی (آفلاین)", "۴.۲۸", "دلار/پوند", +1.75, "نمونه")
    )

    fun buildSandboxEtfNavs(): Map<String, EtfNavInfo> = mapOf(
        "51617145873056483" to EtfNavInfo(
            insCode = "51617145873056483",
            symbol = "اهرم",
            cancelNav = 26_120L,
            issueNav = 26_190L
        ),
        "14079693677610396" to EtfNavInfo(
            insCode = "14079693677610396",
            symbol = "عیار",
            cancelNav = 117_200L,
            issueNav = 117_500L
        ),
        "32356488946354726" to EtfNavInfo(
            insCode = "32356488946354726",
            symbol = "کمند",
            cancelNav = 10_180L,
            issueNav = 10_210L
        )
    )

    fun buildSandboxIntradayFlowSeries(
        insCode: String,
        currentLast: Long,
        currentBuyerPower: Double,
        currentNetMoneyMT: Double
    ): List<com.example.model.IntradayFlowPoint> {
        val slots = listOf("09:05", "09:30", "10:00", "10:30", "11:00", "11:30", "12:00", "12:30")
        val seedOffset = (insCode.hashCode() and 0x7) * 0.04
        return slots.mapIndexed { idx, label ->
            val progress = (idx + 1).toDouble() / slots.size
            val bp = (1.0 + (currentBuyerPower - 1.0) * (0.4 + 0.6 * progress) + sin(idx * 0.7 + seedOffset) * 0.14)
                .coerceAtLeast(0.35)
            val net = currentNetMoneyMT * (0.15 + 0.85 * progress) + sin(idx * 0.9) * 180.0
            val perBuy = (38.0 * bp).coerceAtLeast(12.0)
            val perSell = 38.0
            val price = (currentLast * (0.985 + 0.015 * progress)).roundToLong()
            com.example.model.IntradayFlowPoint(
                timeLabel = label,
                buyerPowerRatio = bp,
                netIndividualMoneyMT = net,
                buyerPerCapitaMT = perBuy,
                sellerPerCapitaMT = perSell,
                lastPrice = price
            )
        }
    }

    fun buildSandboxOptions(): List<OptionContractItem> = listOf(
        OptionContractItem("opt1", "ضهرم۳۰۱۵", "اهرم", OptionKind.CALL, 26_000L, 2_850L, "۱۴۰۴/۱۲/۲۵", 18_500_000L, 52_725_000_000L, 94_000L, 9.1),
        OptionContractItem("opt2", "ضفول۳۰۲۰", "فولاد", OptionKind.CALL, 5_500L, 620L, "۱۴۰۴/۱۲/۲۲", 24_100_000L, 14_942_000_000L, 125_000L, 8.8),
        OptionContractItem("opt3", "طهرم۳۰۱۵", "اهرم", OptionKind.PUT, 24_000L, 1_120L, "۱۴۰۴/۱۲/۲۵", 6_400_000L, 7_168_000_000L, 42_000L, 7.2),
        OptionContractItem("opt4", "ضخود۳۰۱۲", "خودرو", OptionKind.CALL, 3_000L, 380L, "۱۴۰۴/۱۲/۲۰", 31_200_000L, 11_856_000_000L, 180_000L, 7.9),
        OptionContractItem("opt5", "طخود۳۰۱۱", "خودرو", OptionKind.PUT, 2_800L, 410L, "۱۴۰۴/۱۲/۲۰", 19_500_000L, 7_995_000_000L, 96_000L, 6.8)
    )

    fun buildSandboxBlockTrades(): List<BlockTradeItem> = listOf(
        BlockTradeItem("46348559193224090", "فولاد", "فولاد مبارکه اصفهان (بلوک ۴)", 5_390L, 120_000_000L, 646_800_000_000L, +2.8, "سفارش درشت حقوقی (نمونه)"),
        BlockTradeItem("51617145873056483", "اهرم", "صندوق اهرم کاریزما (بلوک)", 25_630L, 45_000_000L, 1_153_350_000_000L, +4.2, "معامله عمده حقوقی (نمونه)"),
        BlockTradeItem("35425587644337450", "فملی", "ملی صنایع مس ایران", 8_610L, 85_000_000L, 731_850_000_000L, +1.9, "تجمیع پنهان حقوقی (نمونه)")
    )

    fun buildSandboxNews(): List<RawNewsRecord> = listOf(
        RawNewsRecord(
            title = "(فملی) پیشنهاد هیئت‌مدیره برای افزایش سرمایه ۶۵ درصدی از سود انباشته",
            summary = "هیئت‌مدیره ملی صنایع مس ایران گزارش توجیهی افزایش سرمایه را جهت بررسی به حسابرس ارسال کرد.",
            publishDateTime = "امروز ۱۰:۱۲",
            source = NewsSourceKind.CODAL,
            explicitSymbol = "فملی"
        ),
        RawNewsRecord(
            title = "جهش نرخ فروش شمش و رشد حاشیه سود صادراتی در نماد فولاد و ارفع",
            summary = "گزارش فعالیت ماهانه نشان‌دهنده رشد ۲۲ درصدی مبلغ فروش صادراتی در فلزات اساسی است.",
            publishDateTime = "امروز ۰۹:۴۵",
            source = NewsSourceKind.BOURSENEWS,
            explicitSymbol = "فولاد"
        ),
        RawNewsRecord(
            title = "شفاف‌سازی در خصوص افزایش نرخ خوراک و حاشیه سود در (شپدیس)",
            summary = "شرکت پتروشیمی پردیس پیرو نوسان قیمت سهام، جزئیات اثر نرخ خوراک بر سود خالص را منتشر کرد.",
            publishDateTime = "امروز ۱۱:۰۵",
            source = NewsSourceKind.CODAL,
            explicitSymbol = "شپدیس"
        ),
        RawNewsRecord(
            title = "گزارش ناظر: بازگشایی نماد (شپنا) پس از انتشار اطلاعات بااهمیت و تعدیل مثبت",
            summary = "نماد معاملاتی پالایش نفت اصفهان بدون محدودیت دامنه نوسان امروز بازگشایی می‌شود.",
            publishDateTime = "امروز ۰۸:۵۲",
            source = NewsSourceKind.SUPERVISOR,
            explicitSymbol = "شپنا"
        ),
        RawNewsRecord(
            title = "ابهام بااهمیت در قیمت‌گذاری دستوری و افزایش هزینه تولید در نماد خودرو",
            summary = "ادامه قیمت‌گذاری دستوری و زیان انباشته بر چشم‌انداز سودآوری خودروسازان فشار می‌آورد.",
            publishDateTime = "امروز ۱۰:۳۸",
            source = NewsSourceKind.EGHTESAD,
            explicitSymbol = "خودرو"
        ),
        RawNewsRecord(
            title = "رشد قابل توجه درآمد تسهیلات و کارمزد در گزارش ماهانه (وبملت)",
            summary = "بانک ملت در تازه‌ترین گزارش کدال از تداوم رشد تراز عملیاتی مثبت خبر داد.",
            publishDateTime = "امروز ۱۱:۲۰",
            source = NewsSourceKind.SENA,
            explicitSymbol = "وبملت"
        ),
        RawNewsRecord(
            title = "اطلاعیه ناظر: عرضه اولیه سهام شرکت دانش‌بنیان (فنوآور) امروز به روش ثبت سفارش",
            summary = "عرضه اولیه ۱۲ درصد از سهام شرکت فن‌آوری پردازش نوین (${com.example.domain.MarketClock.currentJalaliDate().toFormattedLabel()}) در دامنه قیمت ۲,۸۵۰ تا ۳,۱۰۰ ریال و حداکثر ۶۰۰ سهم برای هر کد حقیقی و حقوقی.",
            publishDateTime = "امروز ۰۸:۳۵",
            source = NewsSourceKind.SUPERVISOR,
            explicitSymbol = "فنوآور"
        ),
        RawNewsRecord(
            title = "آگهی عرضه اولیه سهام شرکت صنعتی (سپارک) در فرابورس ایران — تاریخ ${com.example.domain.MarketClock.currentJalaliDate(daysOffset = 2).toFormattedLabel()}",
            summary = "شرایط عرضه اولیه فرابورس: دامنه قیمت ۴,۲۰۰ تا ۴,۶۵۰ ریال با سهمیه حداکثر ۵۰۰ سهم برای هر کد معاملاتی به روش بوک‌بیلدینگ.",
            publishDateTime = "کدال • روز جاری",
            source = NewsSourceKind.CODAL,
            explicitSymbol = "سپارک",
            url = "https://www.codal.ir"
        ),
        RawNewsRecord(
            title = "اعلام جزئیات عرضه اولیه صندوق سهامی (نویدیک) در بازار بورس — تاریخ ${com.example.domain.MarketClock.currentJalaliDate(daysOffset = 5).toFormattedLabel()}",
            summary = "پذیره‌نویسی اولیه واحدهای سرمایه‌گذاری به روش قیمت ثابت ۱۰,۰۰۰ ریال با سقف ۱,۵۰۰ واحد برای هر کد حقیقی.",
            publishDateTime = "بورس‌نیوز • پیش‌رو",
            source = NewsSourceKind.BOURSENEWS,
            explicitSymbol = "نویدیک"
        ),
        RawNewsRecord(
            title = "اطلاعیه کدال: گزارش کشف قیمت و تخصیص عرضه اولیه (پارس‌انرژی) با قیمت ۳,۴۸۰ ریال",
            summary = "عرضه اولیه شرکت تولید برق پارس‌انرژی در تاریخ ${com.example.domain.MarketClock.currentJalaliDate(daysOffset = -4).toFormattedLabel()} با مشارکت ۱.۹ میلیون کد با تخصیص ۴۲۰ سهم به پایان رسید.",
            publishDateTime = com.example.domain.MarketClock.currentJalaliDate(daysOffset = -4).toFormattedLabel(),
            source = NewsSourceKind.CODAL,
            explicitSymbol = "پارس‌انرژی"
        )
    )
}


