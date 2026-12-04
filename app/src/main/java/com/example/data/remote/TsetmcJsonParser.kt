package com.example.data.remote

import com.example.model.ClientTypeFlow
import com.example.model.CodalNotice
import com.example.model.DailyCandle
import com.example.model.MarketBoard
import com.example.model.MarketOverview
import com.example.model.MultiDayFlowSummary
import com.example.model.OrderBookLevel
import com.example.model.ShareChangeEvent
import org.json.JSONArray
import org.json.JSONObject

data class RawMarketItem(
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
    val orderBook: List<OrderBookLevel>
)

data class InstrumentDetailsDto(
    val insCode: String,
    val isin: String,
    val symbol: String,
    val name: String,
    val sectorName: String,
    val board: MarketBoard,
    val baseVolume: Long,
    val totalShares: Long,
    val eps: Double?,
    val sectorPe: Double?,
    val minAllowedPrice: Long,
    val maxAllowedPrice: Long
)

data class ClosingPriceInfoDto(
    val insCode: String,
    val openPrice: Long,
    val lastPrice: Long,
    val closingPrice: Long,
    val yesterdayPrice: Long,
    val minPrice: Long,
    val maxPrice: Long,
    val tradeCount: Int,
    val volume: Long,
    val valueRial: Long,
    val dateInt: Int,
    val timeInt: Int
)

data class MarketWatchBatchResult(
    val items: List<RawMarketItem>,
    val refId: Long,
    val maxHEven: Int
)

object TsetmcJsonParser {

    fun parseClientTypeAll(rawJson: String): Map<String, ClientTypeFlow> {
        val result = HashMap<String, ClientTypeFlow>()
        val trimmed = rawJson.trim()
        val array = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            val root = JSONObject(trimmed)
            root.optJSONArrayAny("clientTypeAllDto", "clientTypeAll", "data") ?: return result
        }
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val insCode = obj.optStringAny("insCode", "inscode")
            if (insCode.isBlank()) continue
            result[insCode] = parseClientTypeObject(obj)
        }
        return result
    }

    fun parseSingleClientType(rawJson: String): ClientTypeFlow? {
        val root = JSONObject(rawJson)
        val obj = root.optJSONObject("clientType") ?: root
        return parseClientTypeObject(obj)
    }

    private fun parseClientTypeObject(obj: JSONObject): ClientTypeFlow {
        return ClientTypeFlow(
            buyIndividualVolume = obj.optLongAny("buyIVolume", "buy_I_Volume"),
            buyLegalVolume = obj.optLongAny("buyNVolume", "buy_N_Volume"),
            sellIndividualVolume = obj.optLongAny("sellIVolume", "sell_I_Volume"),
            sellLegalVolume = obj.optLongAny("sellNVolume", "sell_N_Volume"),
            buyIndividualCount = obj.optIntAny("buyICount", "buy_CountI"),
            buyLegalCount = obj.optIntAny("buyNCount", "buy_CountN"),
            sellIndividualCount = obj.optIntAny("sellICount", "sell_CountI"),
            sellLegalCount = obj.optIntAny("sellNCount", "sell_CountN"),
            buyIndividualValue = obj.optLongAny("buyIValue", "buy_I_Value"),
            buyLegalValue = obj.optLongAny("buyNValue", "buy_N_Value"),
            sellIndividualValue = obj.optLongAny("sellIValue", "sell_I_Value"),
            sellLegalValue = obj.optLongAny("sellNValue", "sell_N_Value")
        )
    }

    fun parseMarketWatchWithMeta(rawJson: String): MarketWatchBatchResult {
        val trimmed = rawJson.trim()
        if (trimmed.startsWith("[")) {
            val items = parseInstrumentList(JSONArray(trimmed))
            val maxH = items.maxOfOrNull { parseTimeStrToInt(it.lastUpdateTime) } ?: 0
            return MarketWatchBatchResult(items, 0L, maxH)
        }
        val root = JSONObject(trimmed)
        val array = root.optJSONArrayAny("marketwatch", "marketWatch", "data")
            ?: return MarketWatchBatchResult(emptyList(), 0L, 0)
        val items = parseInstrumentList(array)
        val refId = root.optLongAny("refid", "refId", "RefID")
        val maxH = items.maxOfOrNull { parseTimeStrToInt(it.lastUpdateTime) } ?: 0
        return MarketWatchBatchResult(items, refId, maxH)
    }

    fun parseMarketWatch(rawJson: String): List<RawMarketItem> =
        parseMarketWatchWithMeta(rawJson).items

    fun parseTradeTop(rawJson: String): List<RawMarketItem> {
        val trimmed = rawJson.trim()
        if (trimmed.startsWith("[")) return parseInstrumentList(JSONArray(trimmed))
        val root = JSONObject(trimmed)
        val array = root.optJSONArrayAny("tradeTop", "closingPriceDaily", "data") ?: return emptyList()
        return parseInstrumentList(array)
    }

    fun parseMarketMap(rawJson: String): List<RawMarketItem> {
        val trimmed = rawJson.trim()
        if (trimmed.startsWith("[")) {
            return parseInstrumentList(JSONArray(trimmed))
        }
        val root = JSONObject(trimmed)
        val directArray = root.optJSONArrayAny("marketMap", "data")
        if (directArray != null) {
            return parseInstrumentList(directArray)
        }
        val groups = root.optJSONArray("groups") ?: return emptyList()
        val combined = mutableListOf<RawMarketItem>()
        for (g in 0 until groups.length()) {
            val grp = groups.optJSONObject(g) ?: continue
            val sectorTitle = grp.optStringAny("sectorTitle", "lSecVal", "title")
            val children = grp.optJSONArrayAny("marketMapItems", "instruments", "items") ?: continue
            combined.addAll(parseInstrumentList(children, fallbackSector = sectorTitle))
        }
        return combined
    }

    fun parseInstrumentSearch(rawJson: String): List<Pair<String, String>> {
        val trimmed = rawJson.trim()
        val arr = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            val root = JSONObject(trimmed)
            root.optJSONArrayAny("instrumentSearch", "instruments", "data") ?: return emptyList()
        }
        val result = mutableListOf<Pair<String, String>>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val insCode = obj.optStringAny("insCode", "inscode")
            val symbol = normalizePersian(obj.optStringAny("lVal18AFC", "lva", "l18", "symbol", "lVal30"))
            if (insCode.isNotBlank() && symbol.isNotBlank()) {
                result.add(insCode to symbol)
            }
        }
        return result
    }

    private fun parseInstrumentList(array: JSONArray, fallbackSector: String = ""): List<RawMarketItem> {
        val list = mutableListOf<RawMarketItem>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val nestedInst = obj.optJSONObject("instrument")

            val insCode = obj.optStringAny("insCode", "inscode")
                .ifBlank { nestedInst?.optStringAny("insCode", "inscode").orEmpty() }
            val rawSymbol = obj.optStringAny("lVal18AFC", "lva", "lVal18", "l18", "symbol", "ticker")
                .ifBlank { nestedInst?.optStringAny("lVal18AFC", "lVal18", "l18", "lva").orEmpty() }
                .ifBlank { obj.optStringAny("lVal30", "lvc", "name") }
                .trim()
            if (insCode.isBlank() || rawSymbol.isBlank()) continue

            val isin = obj.optStringAny("isin", "cIsin", "instrumentID", "instrumentId")
                .ifBlank { nestedInst?.optStringAny("cIsin", "instrumentID", "isin").orEmpty() }
            val name = obj.optStringAny("lVal30", "lvc", "l30", "name")
                .ifBlank { nestedInst?.optStringAny("lVal30", "l30", "name").orEmpty() }
                .trim()
                .ifBlank { rawSymbol }

            val closing = obj.optLongAny("pClosing", "pc", "priceClose")
            val last = obj.optLongAny("pDrCotVal", "pl", "priceLast").let { if (it > 0) it else closing }
            val resolvedClosing = if (closing > 0) closing else last
            val pct = obj.optDoubleOrNull("percent", "priceChangePercent", "pChange")
            val yesterday = obj.optLongAny("priceYesterday", "py").let {
                when {
                    it > 0 -> it
                    pct != null && resolvedClosing > 0 -> (resolvedClosing / (1.0 + pct / 100.0)).toLong()
                    else -> resolvedClosing
                }
            }
            val open = obj.optLongAny("priceFirst", "pf").let { if (it > 0) it else last }
            val minP = obj.optLongAny("priceMin", "pmin").let { if (it > 0) it else last }
            val maxP = obj.optLongAny("priceMax", "pmax").let { if (it > 0) it else last }
            val trades = obj.optIntAny("zTotTran", "ztt", "tradeCount")
            val vol = obj.optLongAny("qTotTran5J", "qTotTran", "qtj", "tradeVolume")
            val value = obj.optLongAny("qTotCap", "vTotTran", "qtc", "tradeValue")
            val baseVol = obj.optLongAny("baseVol", "bvol", "bv")
                .let { if (it > 0) it else nestedInst?.optLongAny("baseVol", "bvol", "bv") ?: 0L }
            val eps = obj.optDoubleOrNull("eps", "estimatedEPS")
                ?: nestedInst?.optDoubleOrNull("eps", "estimatedEPS")
            val pe = obj.optDoubleOrNull("pe")
            val sectorPe = obj.optDoubleOrNull("sectorPE")
            val sector = obj.optStringAny("lSecVal", "sectorName", "cs")
                .ifBlank { fallbackSector }
            val dEven = obj.optIntAny("dEven")
            val hEven = obj.optIntAny("hEven")
            val minAllowed = obj.optLongAny("pMinStatic", "psGelStaMin", "minAllowed")
            val maxAllowed = obj.optLongAny("pMaxStatic", "psGelStaMax", "maxAllowed")
            val totalShares = obj.optLongAny("zTitad", "totalShares", "z")
            val bestLimits = parseInlineBestLimits(obj)
            val board = inferBoard(isin, rawSymbol, name, obj.optIntAny("flow"))

            list.add(
                RawMarketItem(
                    insCode = insCode,
                    isin = isin,
                    symbol = normalizePersian(rawSymbol),
                    name = normalizePersian(name),
                    sectorName = normalizePersian(sector.ifBlank { inferSectorFromName(name, board) }),
                    board = board,
                    openPrice = open,
                    lastPrice = last,
                    closingPrice = resolvedClosing,
                    yesterdayPrice = yesterday,
                    minPrice = minP,
                    maxPrice = maxP,
                    tradeCount = trades,
                    volume = vol,
                    valueRial = value,
                    baseVolume = baseVol,
                    eps = eps,
                    pe = pe,
                    sectorPe = sectorPe,
                    totalShares = totalShares,
                    lastUpdateDate = if (dEven > 0) formatDateInt(dEven) else "",
                    lastUpdateTime = if (hEven > 0) formatTimeInt(hEven) else "",
                    minAllowedPrice = minAllowed,
                    maxAllowedPrice = maxAllowed,
                    orderBook = bestLimits
                )
            )
        }
        return list
    }

    fun parseClosingPriceInfo(rawJson: String): ClosingPriceInfoDto? {
        val root = JSONObject(rawJson)
        val obj = root.optJSONObject("closingPriceInfo") ?: root
        val closing = obj.optLongAny("pClosing", "pc")
        val last = obj.optLongAny("pDrCotVal", "pl").let { if (it > 0) it else closing }
        if (last <= 0L && closing <= 0L) return null
        val resolvedClosing = if (closing > 0) closing else last
        val yesterday = obj.optLongAny("priceYesterday", "py").let { if (it > 0) it else resolvedClosing }
        val open = obj.optLongAny("priceFirst", "pf").let { if (it > 0) it else last }
        val minP = obj.optLongAny("priceMin", "pmin").let { if (it > 0) it else last }
        val maxP = obj.optLongAny("priceMax", "pmax").let { if (it > 0) it else last }
        return ClosingPriceInfoDto(
            insCode = obj.optStringAny("insCode"),
            openPrice = open,
            lastPrice = last,
            closingPrice = resolvedClosing,
            yesterdayPrice = yesterday,
            minPrice = minP,
            maxPrice = maxP,
            tradeCount = obj.optIntAny("zTotTran", "ztt"),
            volume = obj.optLongAny("qTotTran5J", "qTotTran", "qtj"),
            valueRial = obj.optLongAny("qTotCap", "vTotTran", "qtc"),
            dateInt = obj.optIntAny("dEven"),
            timeInt = obj.optIntAny("hEven")
        )
    }

    fun parseInstrumentInfo(rawJson: String): InstrumentDetailsDto? {
        val root = JSONObject(rawJson)
        val obj = root.optJSONObject("instrumentInfo")
            ?: root.optJSONObject("instrumentIdentity")
            ?: root
        val insCode = obj.optStringAny("insCode")
        val symbol = normalizePersian(obj.optStringAny("lVal18AFC", "lVal18", "l18", "lva", "symbol"))
        val name = normalizePersian(obj.optStringAny("lVal30", "l30", "lvc", "name"))
        if (symbol.isBlank() && name.isBlank()) return null

        val isin = obj.optStringAny("cIsin", "isin", "cisin")
        val epsObj = obj.optJSONObject("eps")
        val sectorObj = obj.optJSONObject("sector")
        val thresholdObj = obj.optJSONObject("staticThreshold")
        val sectorName = normalizePersian(
            sectorObj?.optStringAny("lSecVal", "cSecVal").orEmpty()
                .ifBlank { obj.optStringAny("lSecVal", "sectorName") }
        )
        val epsVal = epsObj?.optDoubleOrNull("estimatedEPS", "eps") ?: obj.optDoubleOrNull("estimatedEPS", "eps")
        val sectorPe = epsObj?.optDoubleOrNull("sectorPE") ?: obj.optDoubleOrNull("sectorPE")
        val baseVol = obj.optLongAny("baseVol", "bvol", "bv")
        val totalShares = obj.optLongAny("zTitad", "z")
        val minAllowed = thresholdObj?.optLongAny("psGelStaMin") ?: obj.optLongAny("psGelStaMin", "tmin")
        val maxAllowed = thresholdObj?.optLongAny("psGelStaMax") ?: obj.optLongAny("psGelStaMax", "tmax")
        val flow = obj.optIntAny("flow")
        val resolvedSymbol = symbol.ifBlank { name }
        val resolvedName = name.ifBlank { symbol }
        val board = inferBoard(isin, resolvedSymbol, resolvedName, flow)

        return InstrumentDetailsDto(
            insCode = insCode,
            isin = isin,
            symbol = resolvedSymbol,
            name = resolvedName,
            sectorName = sectorName.ifBlank { inferSectorFromName(resolvedName, board) },
            board = board,
            baseVolume = baseVol,
            totalShares = totalShares,
            eps = epsVal,
            sectorPe = sectorPe,
            minAllowedPrice = minAllowed,
            maxAllowedPrice = maxAllowed
        )
    }

    private fun parseInlineBestLimits(obj: JSONObject): List<OrderBookLevel> {
        val blArray = obj.optJSONArrayAny("blDs", "bestLimits")
        if (blArray != null && blArray.length() > 0) {
            return parseBestLimitsArray(blArray)
        }
        val levels = mutableListOf<OrderBookLevel>()
        for (lvl in 1..5) {
            val bidVol = obj.optLongAny("qd$lvl", "qTitMeDem$lvl", "qTitEdm$lvl")
            val bidPrice = obj.optLongAny("pd$lvl", "pMeDem$lvl")
            val bidCount = obj.optIntAny("zd$lvl", "zOrdMeDem$lvl", "qtDoM$lvl")
            val askPrice = obj.optLongAny("po$lvl", "pMeOf$lvl")
            val askVol = obj.optLongAny("qo$lvl", "qTitMeOf$lvl", "qTitOf$lvl")
            val askCount = obj.optIntAny("zo$lvl", "zOrdMeOf$lvl", "qtDoOf$lvl")
            if (bidVol > 0 || askVol > 0 || bidPrice > 0 || askPrice > 0) {
                levels.add(
                    OrderBookLevel(
                        level = lvl,
                        bidCount = bidCount,
                        bidVolume = bidVol,
                        bidPrice = bidPrice,
                        askPrice = askPrice,
                        askVolume = askVol,
                        askCount = askCount
                    )
                )
            }
        }
        return levels
    }

    fun parseBestLimits(rawJson: String): List<OrderBookLevel> {
        val trimmed = rawJson.trim()
        val arr = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            val root = JSONObject(trimmed)
            root.optJSONArrayAny("bestLimits", "blDs") ?: return emptyList()
        }
        return parseBestLimitsArray(arr)
    }

    private fun parseBestLimitsArray(arr: JSONArray): List<OrderBookLevel> {
        val list = mutableListOf<OrderBookLevel>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val level = item.optIntAny("number", "n").let { if (it > 0) it else i + 1 }
            list.add(
                OrderBookLevel(
                    level = level,
                    bidCount = item.optIntAny("zOrdMeDem", "zd", "qtDoM"),
                    bidVolume = item.optLongAny("qTitMeDem", "qd", "qTitEdm"),
                    bidPrice = item.optLongAny("pMeDem", "pd"),
                    askPrice = item.optLongAny("pMeOf", "po"),
                    askVolume = item.optLongAny("qTitMeOf", "qo", "qTitOf"),
                    askCount = item.optIntAny("zOrdMeOf", "zo", "qtDoOf")
                )
            )
        }
        return list.sortedBy { it.level }.take(5)
    }

    fun parseDailyHistory(rawJson: String): List<DailyCandle> {
        val trimmed = rawJson.trim()
        val arr = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            val root = JSONObject(trimmed)
            root.optJSONArrayAny("closingPriceDaily", "closingPriceHistory") ?: return emptyList()
        }
        val candles = mutableListOf<DailyCandle>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val dEven = obj.optIntAny("dEven")
            val close = obj.optDoubleAny("pClosing", "pc")
            val last = obj.optDoubleAny("pDrCotVal", "pl").let { if (it > 0) it else close }
            val high = obj.optDoubleAny("priceMax", "pmax").let { if (it > 0) it else maxOf(close, last) }
            val low = obj.optDoubleAny("priceMin", "pmin").let { if (it > 0) it else minOf(close, last) }
            val open = obj.optDoubleAny("priceFirst", "pf").let { if (it > 0) it else last }
            val vol = obj.optLongAny("qTotTran5J", "qTotTran", "qtj")
            val value = obj.optLongAny("qTotCap", "vTotTran", "qtc")
            val count = obj.optIntAny("zTotTran", "ztt")
            if (close <= 0.0 && last <= 0.0) continue
            candles.add(
                DailyCandle(
                    dateInt = dEven,
                    dateLabel = formatDateInt(dEven),
                    open = open,
                    high = high,
                    low = low,
                    close = close,
                    last = last,
                    volume = vol,
                    value = value,
                    tradeCount = count
                )
            )
        }
        return candles.sortedBy { it.dateInt }
    }

    fun parseMarketOverview(
        bourseJson: String?,
        farabourseJson: String?,
        indexesJson: String?
    ): MarketOverview {
        var totalIndex = 0.0
        var totalChange = 0.0
        var totalChangePct = 0.0
        var equalIndex = 0.0
        var equalChange = 0.0
        var equalChangePct = 0.0
        var trades = 0L
        var volume = 0L
        var value = 0L
        var marketState = "بازار بورس تهران (TSETMC Live)"
        var updateTime = "--:--"
        var dateLabel = ""

        if (!bourseJson.isNullOrBlank()) {
            val root = JSONObject(bourseJson)
            val ov = root.optJSONObject("marketOverview") ?: root
            totalIndex = ov.optDoubleAny("indexLastValue", "index")
            totalChange = ov.optDoubleAny("indexChange")
            totalChangePct = if (totalIndex > 0 && totalChange != 0.0) {
                (totalChange / (totalIndex - totalChange)) * 100.0
            } else {
                ov.optDoubleAny("indexChangePercent")
            }
            equalIndex = ov.optDoubleAny("indexEqualWeightedLastValue")
            equalChange = ov.optDoubleAny("indexEqualWeightedChange")
            if (equalIndex > 0 && equalChange != 0.0) {
                equalChangePct = (equalChange / (equalIndex - equalChange)) * 100.0
            }
            trades += ov.optLongAny("marketActivityZTotTran", "zTotTran")
            volume += ov.optLongAny("marketActivityQTotTran", "qTotTran")
            value += ov.optLongAny("marketActivityQTotCap", "qTotCap")
            val state = ov.optStringAny("marketState", "marketStateTitle")
            if (state.isNotBlank()) marketState = normalizePersian(state)
            val hEven = ov.optIntAny("marketActivityHEven", "hEven")
            if (hEven > 0) updateTime = formatTimeInt(hEven)
            val dEven = ov.optIntAny("marketActivityDEven", "dEven")
            if (dEven > 0) dateLabel = formatDateInt(dEven)
        }

        if (!farabourseJson.isNullOrBlank()) {
            val root = JSONObject(farabourseJson)
            val ov = root.optJSONObject("marketOverview") ?: root
            trades += ov.optLongAny("marketActivityZTotTran", "zTotTran")
            volume += ov.optLongAny("marketActivityQTotTran", "qTotTran")
            value += ov.optLongAny("marketActivityQTotCap", "qTotCap")
        }

        if (!indexesJson.isNullOrBlank()) {
            val root = JSONObject(indexesJson)
            val arr = root.optJSONArrayAny("indexB1")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val idx = arr.optJSONObject(i) ?: continue
                    val title = normalizePersian(idx.optStringAny("lVal30"))
                    val valIdx = idx.optDoubleAny("xDrNivJIdx004")
                    val chg = idx.optDoubleAny("indexChange")
                    val pct = idx.optDoubleAny("xVarIdxJRfV")
                    if (title.contains("شاخص کل") && !title.contains("هم وزن") && totalIndex == 0.0) {
                        totalIndex = valIdx
                        totalChange = chg
                        totalChangePct = pct
                    } else if (title.contains("هم وزن") && equalIndex == 0.0) {
                        equalIndex = valIdx
                        equalChange = chg
                        equalChangePct = pct
                    }
                }
            }
        }

        return MarketOverview(
            totalIndex = totalIndex,
            totalIndexChange = totalChange,
            totalIndexChangePct = totalChangePct,
            equalWeightedIndex = equalIndex,
            equalWeightedChange = equalChange,
            equalWeightedChangePct = equalChangePct,
            totalTrades = trades,
            totalVolume = volume,
            totalValueRial = value,
            marketStateTitle = marketState,
            lastUpdateTime = updateTime,
            lastDateLabel = dateLabel
        )
    }

    private fun inferBoard(isin: String, symbol: String, name: String, flow: Int): MarketBoard {
        return when {
            name.contains("صندوق") || isin.startsWith("IRT") -> MarketBoard.ETF
            flow == 2 || isin.startsWith("IRO5") || isin.startsWith("IRO7") || isin.startsWith("IRZ") -> MarketBoard.FARABOURSE
            flow == 1 || isin.startsWith("IRO1") || isin.startsWith("IRO3") -> MarketBoard.BOURSE
            symbol.endsWith("ح") -> MarketBoard.OTHER
            else -> MarketBoard.BOURSE
        }
    }

    private fun inferSectorFromName(name: String, board: MarketBoard): String {
        return when {
            board == MarketBoard.ETF -> "صندوق‌های سرمایه‌گذاری"
            name.contains("فولاد") || name.contains("ذوب") || name.contains("مس") || name.contains("آلومینیوم") -> "فلزات اساسی"
            name.contains("خودرو") || name.contains("سایپا") || name.contains("بهمن") || name.contains("قطعات") -> "خودرو و ساخت قطعات"
            name.contains("پتروشیمی") || name.contains("پالایش") || name.contains("نفت") -> "پتروشیمی و پالایشی"
            name.contains("بانک") || name.contains("بیمه") -> "بانکی و مالی"
            name.contains("دارو") -> "دارویی"
            name.contains("سیمان") || name.contains("کاشی") -> "سیمان و کانی"
            name.contains("معدن") || name.contains("سنگ آهن") -> "استخراج کانه‌های فلزی"
            name.contains("رایانه") || name.contains("ارتباطات") || name.contains("مخابرات") -> "فناوری اطلاعات و مخابرات"
            else -> "بازار سهام"
        }
    }

    fun normalizePersian(input: String): String {
        return input
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace("\u200C", " ")
            .trim()
    }

    fun parseClientTypeHistory(rawJson: String): MultiDayFlowSummary? {
        val trimmed = rawJson.trim()
        val arr = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            val root = JSONObject(trimmed)
            root.optJSONArrayAny("clientType", "clientTypeHistory", "data") ?: return null
        }
        val dailyFlows = mutableListOf<Pair<Int, ClientTypeFlow>>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val dEven = obj.optIntAny("recDate", "dEven")
            val flow = ClientTypeFlow(
                buyIndividualVolume = obj.optLongAny("buyIVolume", "buy_I_Volume"),
                buyLegalVolume = obj.optLongAny("buyNVolume", "buy_N_Volume"),
                sellIndividualVolume = obj.optLongAny("sellIVolume", "sell_I_Volume"),
                sellLegalVolume = obj.optLongAny("sellNVolume", "sell_N_Volume"),
                buyIndividualCount = obj.optIntAny("buyICount", "buy_CountI"),
                buyLegalCount = obj.optIntAny("buyNCount", "buy_CountN"),
                sellIndividualCount = obj.optIntAny("sellICount", "sell_CountI"),
                sellLegalCount = obj.optIntAny("sellNCount", "sell_CountN"),
                buyIndividualValue = obj.optLongAny("buyIValue", "buy_I_Value"),
                buyLegalValue = obj.optLongAny("buyNValue", "buy_N_Value"),
                sellIndividualValue = obj.optLongAny("sellIValue", "sell_I_Value"),
                sellLegalValue = obj.optLongAny("sellNValue", "sell_N_Value")
            )
            dailyFlows.add(dEven to flow)
        }
        val sorted = dailyFlows.sortedByDescending { it.first }
        if (sorted.isEmpty()) return null
        val last3 = sorted.take(3).map { it.second }
        val last5 = sorted.take(5).map { it.second }
        val net3D = last3.sumOf { it.netIndividualMoneyRial }
        val net5D = last5.sumOf { it.netIndividualMoneyRial }
        val bp3D = last3.map { it.buyerPowerRatio }.average()
        val bp5D = last5.map { it.buyerPowerRatio }.average()
        var consecutive = 0
        for ((_, f) in sorted.take(10)) {
            if (f.netIndividualMoneyRial > 0L) consecutive++ else break
        }
        val label = when {
            consecutive >= 3 && bp3D >= 1.3 -> "تداوم ورود پول هوشمند ($consecutive روز متوالی)"
            net5D > 0L && bp5D >= 1.2 -> "برآیند ۵ روزه مثبت (انباشت تدریجی)"
            net5D < 0L && bp3D < 0.85 -> "تداوم خروج پول حقیقی در ۵ روز اخیر"
            else -> "جریان نقدینگی نوسانی و خنثی"
        }
        return MultiDayFlowSummary(
            daysCount = sorted.size,
            netMoney3DRial = net3D,
            netMoney5DRial = net5D,
            avgBuyerPower3D = bp3D,
            avgBuyerPower5D = bp5D,
            consecutiveInflowDays = consecutive,
            trendLabel = label
        )
    }

    fun parseShareChanges(rawJson: String): List<ShareChangeEvent> {
        val trimmed = rawJson.trim()
        val arr = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            val root = JSONObject(trimmed)
            root.optJSONArrayAny("instrumentShareChange", "shareChange", "data") ?: return emptyList()
        }
        val events = mutableListOf<ShareChangeEvent>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val dEven = obj.optIntAny("dEven")
            val prev = obj.optLongAny("numberOfShareOld", "prevShare")
            val next = obj.optLongAny("numberOfShareNew", "newShare")
            if (dEven > 0 && prev > 0L && next > prev) {
                events.add(ShareChangeEvent(dateInt = dEven, prevShares = prev, newShares = next))
            }
        }
        return events.sortedBy { it.dateInt }
    }

    fun parseSupervisorMessages(rawJson: String): List<CodalNotice> {
        val trimmed = rawJson.trim()
        val arr = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            val root = JSONObject(trimmed)
            root.optJSONArrayAny("msg", "messages", "data") ?: return emptyList()
        }
        val notices = mutableListOf<CodalNotice>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val title = normalizePersian(obj.optStringAny("tseTitle", "title", "tseDesc"))
            if (title.isBlank()) continue
            val dateInt = obj.optIntAny("dEven")
            val timeInt = obj.optIntAny("hEven")
            val dtLabel = buildString {
                if (dateInt > 0) append(formatDateInt(dateInt))
                if (timeInt > 0) append(" ${formatTimeInt(timeInt)}")
            }.trim()
            val highImpact = title.contains("افزایش سرمایه") ||
                title.contains("توقف") ||
                title.contains("بازگشایی") ||
                title.contains("مجمع") ||
                title.contains("شفاف") ||
                title.contains("گزارش")
            val isAssemblyOrCapital = title.contains("مجمع") ||
                title.contains("افزایش سرمایه") ||
                title.contains("توقف") ||
                title.contains("بازگشایی") ||
                title.contains("تقسیم سود")
            notices.add(
                CodalNotice(
                    title = title,
                    publishDateTime = dtLabel,
                    category = "ناظر بازار (TSETMC)",
                    isHighImpact = highImpact,
                    isAssemblyOrCapitalEvent = isAssemblyOrCapital
                )
            )
        }
        return notices.take(8)
    }

    fun parseCodalSearch(rawJson: String): List<CodalNotice> {
        val root = JSONObject(rawJson.trim())
        val arr = root.optJSONArrayAny("Letters", "letters", "data") ?: return emptyList()
        val list = mutableListOf<CodalNotice>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val title = normalizePersian(obj.optStringAny("Title", "title"))
            if (title.isBlank()) continue
            val date = obj.optStringAny("PublishDateTime", "SentDateTime")
            val rawUrl = obj.optStringAny("Url", "url", "TracingNo")
            val fullUrl = when {
                rawUrl.startsWith("http") -> rawUrl
                rawUrl.startsWith("/") -> "https://codal.ir$rawUrl"
                rawUrl.all { it.isDigit() } && rawUrl.isNotEmpty() -> "https://codal.ir/Reports/Decision.aspx?LetterSerial=$rawUrl"
                else -> null
            }
            val isImportant = title.contains("افزایش سرمایه") ||
                title.contains("تعدیل") ||
                title.contains("سود") ||
                title.contains("ماهانه") ||
                title.contains("شفاف") ||
                title.contains("مجمع")
            val isAssemblyOrCapital = title.contains("مجمع") ||
                title.contains("افزایش سرمایه") ||
                title.contains("حق تقدم") ||
                title.contains("تصمیمات") ||
                title.contains("تقسیم سود")
            list.add(
                CodalNotice(
                    title = title,
                    publishDateTime = date,
                    category = if (isAssemblyOrCapital) "کدال • مجمع/سرمایه" else "کدال (Codal)",
                    isHighImpact = isImportant,
                    url = fullUrl,
                    isAssemblyOrCapitalEvent = isAssemblyOrCapital
                )
            )
        }
        return list.take(10)
    }

    fun formatDateInt(dEven: Int): String {
        val s = dEven.toString()
        return if (s.length == 8) "${s.substring(0, 4)}/${s.substring(4, 6)}/${s.substring(6, 8)}" else s
    }

    fun formatTimeInt(hEven: Int): String {
        val s = hEven.toString().padStart(6, '0')
        return "${s.substring(0, 2)}:${s.substring(2, 4)}:${s.substring(4, 6)}"
    }

    private fun parseTimeStrToInt(timeStr: String): Int {
        val digits = timeStr.filter { it.isDigit() }
        return digits.toIntOrNull() ?: 0
    }

    private fun JSONObject.optJSONArrayAny(vararg keys: String): JSONArray? {
        for (k in keys) {
            val arr = optJSONArray(k)
            if (arr != null) return arr
        }
        return null
    }

    private fun JSONObject.optStringAny(vararg keys: String): String {
        for (k in keys) {
            if (has(k) && !isNull(k)) {
                val v = optString(k, "")
                if (v.isNotBlank() && v != "null") return v
            }
        }
        return ""
    }

    private fun JSONObject.optLongAny(vararg keys: String): Long {
        for (k in keys) {
            if (has(k) && !isNull(k)) {
                return optDouble(k, 0.0).toLong()
            }
        }
        return 0L
    }

    private fun JSONObject.optIntAny(vararg keys: String): Int {
        for (k in keys) {
            if (has(k) && !isNull(k)) {
                return optDouble(k, 0.0).toInt()
            }
        }
        return 0
    }

    private fun JSONObject.optDoubleAny(vararg keys: String): Double {
        for (k in keys) {
            if (has(k) && !isNull(k)) {
                val v = optDouble(k, Double.NaN)
                if (!v.isNaN()) return v
            }
        }
        return 0.0
    }

    private fun JSONObject.optDoubleOrNull(vararg keys: String): Double? {
        for (k in keys) {
            if (has(k) && !isNull(k)) {
                val v = optDouble(k, Double.NaN)
                if (!v.isNaN()) return v
            }
        }
        return null
    }
}
