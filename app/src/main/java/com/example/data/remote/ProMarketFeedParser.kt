package com.example.data.remote

import com.example.model.BlockTradeItem
import com.example.model.EtfNavInfo
import com.example.model.MacroTicker
import com.example.model.OptionContractItem
import com.example.model.OptionKind
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.DecimalFormat
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Fetches & parses public JSON feeds for:
 * - TSETMC ETF NAVs (`GetFunds` / `GetETFByInsCode`)
 * - TSETMC Options chain (`GetInstrumentOptionMarketWatch`)
 * - Block & wholesale institutional trades
 * - Parallel macro markets & commodities (TGJU / Nobitex / Yahoo Finance Chart JSON)
 */
object ProMarketFeedParser {

    private val externalClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(7, TimeUnit.SECONDS)
            .build()
    }

    private val numFmt = DecimalFormat("#,###")

    fun fetchExternalJsonBlocking(url: String): String? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36"
                )
                .header("Accept", "application/json, text/plain, */*")
                .build()
            externalClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string()
            }
        }.getOrNull()
    }

    fun parseEtfNavList(rawJson: String): Map<String, EtfNavInfo> {
        val result = HashMap<String, EtfNavInfo>()
        val trimmed = rawJson.trim()
        val arr = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            val root = JSONObject(trimmed)
            root.optJSONArray("funds")
                ?: root.optJSONArray("fund")
                ?: root.optJSONArray("etf")
                ?: root.optJSONArray("data")
                ?: return result
        }
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val insCode = obj.optString("insCode", obj.optString("inscode", "")).trim()
            val symbol = TsetmcJsonParser.normalizePersian(
                obj.optString("lVal18AFC", obj.optString("symbol", obj.optString("name", "")))
            )
            val cancelNav = extractPositiveLong(obj, "predtran", "pRedTran", "cancelNav", "redemptionNav", "nav", "statisticalNav")
            val issueNav = extractPositiveLong(obj, "psubtran", "pSubTran", "issueNav", "issuanceNav")
                .let { if (it > 0L) it else cancelNav }
            if (cancelNav > 0L) {
                val info = EtfNavInfo(
                    insCode = insCode,
                    symbol = symbol,
                    cancelNav = cancelNav,
                    issueNav = issueNav
                )
                if (insCode.isNotBlank()) result[insCode] = info
                if (symbol.isNotBlank()) result[symbol] = info
            }
        }
        return result
    }

    fun parseSingleEtfNav(rawJson: String): EtfNavInfo? {
        val trimmed = rawJson.trim()
        if (trimmed.isBlank()) return null
        val root = JSONObject(trimmed)
        val obj = root.optJSONObject("etf")
            ?: root.optJSONObject("getETF")
            ?: root.optJSONObject("fund")
            ?: root
        val insCode = obj.optString("insCode", "").trim()
        val symbol = TsetmcJsonParser.normalizePersian(obj.optString("lVal18AFC", ""))
        val cancelNav = extractPositiveLong(obj, "predtran", "pRedTran", "cancelNav", "nav", "statisticalNav")
        val issueNav = extractPositiveLong(obj, "psubtran", "pSubTran", "issueNav").let { if (it > 0L) it else cancelNav }
        if (cancelNav <= 0L) return null
        return EtfNavInfo(insCode = insCode, symbol = symbol, cancelNav = cancelNav, issueNav = issueNav)
    }

    fun parseOptionsMarketWatch(rawJson: String): List<OptionContractItem> {
        val trimmed = rawJson.trim()
        if (trimmed.isBlank()) return emptyList()
        val arr = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            val root = JSONObject(trimmed)
            root.optJSONArray("instrumentOptionMarketWatch")
                ?: root.optJSONArray("optionMarketWatch")
                ?: root.optJSONArray("marketwatch")
                ?: root.optJSONArray("data")
                ?: return emptyList()
        }

        val contracts = LinkedHashMap<String, OptionContractItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val strike = extractPositiveLong(obj, "strikePrice", "strike", "pStrike")
            val endDateInt = obj.optDouble("endDate", 0.0).toInt()
            val remainedDay = obj.optInt("remainedDay", 0)
            val expiry = when {
                endDateInt > 0 -> TsetmcJsonParser.formatDateInt(endDateInt)
                obj.optString("endDate", "").isNotBlank() && obj.optString("endDate") != "null" ->
                    obj.optString("endDate", "")
                remainedDay > 0 -> "$remainedDay روز تا سررسید"
                else -> "نامشخص"
            }
            val underlying = TsetmcJsonParser.normalizePersian(
                obj.optString("lVal18AFC_UA", obj.optString("lval18AFC_UA", obj.optString("uaSymbol", "")))
            )

            // Paired format (insCode_C / insCode_P)
            val callCode = obj.optString("insCode_C", obj.optString("inscode_C", "")).trim()
            val callSym = TsetmcJsonParser.normalizePersian(
                obj.optString("lVal18AFC_C", obj.optString("lval18AFC_C", ""))
            )
            if (callCode.isNotBlank() && callSym.isNotBlank()) {
                val premium = extractPositiveLong(
                    obj,
                    "pDrCotVal_C", "pl_C", "pClosing_C", "pc_C",
                    "lastPrice_C", "closingPrice_C", "pMeDem_C", "pMeOf_C",
                    "yesterdayPrice_C", "priceYesterday_C"
                )
                val vol = extractPositiveLong(obj, "qTotTran5J_C", "qTotTran_C", "volume_C")
                val valRial = extractPositiveLong(obj, "qTotCap_C", "vTotTran_C", "value_C")
                val oi = extractPositiveLong(obj, "buyOP_C", "buyOP", "oP_C", "op_C", "openInterest_C")
                val lev = if (premium > 0L && strike > 0L) strike.toDouble() / premium.toDouble() else 1.0
                contracts[callCode] = OptionContractItem(
                    insCode = callCode,
                    symbol = callSym,
                    underlyingSymbol = underlying.ifBlank { inferUnderlyingFromOption(callSym) },
                    kind = OptionKind.CALL,
                    strikePrice = strike,
                    premiumPrice = premium,
                    expiryDate = expiry,
                    volume = vol,
                    valueRial = valRial,
                    openInterest = oi,
                    impliedLeverage = lev.coerceIn(1.0, 25.0)
                )
            }

            val putCode = obj.optString("insCode_P", obj.optString("inscode_P", "")).trim()
            val putSym = TsetmcJsonParser.normalizePersian(
                obj.optString("lVal18AFC_P", obj.optString("lval18AFC_P", ""))
            )
            if (putCode.isNotBlank() && putSym.isNotBlank()) {
                val premium = extractPositiveLong(
                    obj,
                    "pDrCotVal_P", "pl_P", "pClosing_P", "pc_P",
                    "lastPrice_P", "closingPrice_P", "pMeDem_P", "pMeOf_P",
                    "yesterdayPrice_P", "priceYesterday_P"
                )
                val vol = extractPositiveLong(obj, "qTotTran5J_P", "qTotTran_P", "volume_P")
                val valRial = extractPositiveLong(obj, "qTotCap_P", "vTotTran_P", "value_P")
                val oi = extractPositiveLong(obj, "buyOP_P", "buyOP", "oP_P", "op_P", "openInterest_P")
                val lev = if (premium > 0L && strike > 0L) strike.toDouble() / premium.toDouble() else 1.0
                contracts[putCode] = OptionContractItem(
                    insCode = putCode,
                    symbol = putSym,
                    underlyingSymbol = underlying.ifBlank { inferUnderlyingFromOption(putSym) },
                    kind = OptionKind.PUT,
                    strikePrice = strike,
                    premiumPrice = premium,
                    expiryDate = expiry,
                    volume = vol,
                    valueRial = valRial,
                    openInterest = oi,
                    impliedLeverage = lev.coerceIn(1.0, 25.0)
                )
            }

            // Single-row fallback if marketwatch paperTypes[0]=8 returned standard rows
            if (callCode.isBlank() && putCode.isBlank()) {
                val insCode = obj.optString("insCode", obj.optString("inscode", "")).trim()
                val sym = TsetmcJsonParser.normalizePersian(obj.optString("lVal18AFC", obj.optString("lva", "")))
                if (insCode.isNotBlank() && (sym.startsWith("ض") || sym.startsWith("ط"))) {
                    val isCall = sym.startsWith("ض")
                    val premium = extractPositiveLong(
                        obj,
                        "pDrCotVal", "pl", "pClosing", "pc", "pd1", "po1", "priceYesterday", "py"
                    )
                    val vol = extractPositiveLong(obj, "qTotTran5J", "qTotTran", "qtj")
                    val valRial = extractPositiveLong(obj, "qTotCap", "vTotTran", "qtc")
                    val oi = extractPositiveLong(obj, "buyOP", "oP", "openInterest")
                    contracts[insCode] = OptionContractItem(
                        insCode = insCode,
                        symbol = sym,
                        underlyingSymbol = inferUnderlyingFromOption(sym),
                        kind = if (isCall) OptionKind.CALL else OptionKind.PUT,
                        strikePrice = strike,
                        premiumPrice = premium,
                        expiryDate = expiry,
                        volume = vol,
                        valueRial = valRial,
                        openInterest = oi,
                        impliedLeverage = if (premium > 0L && strike > 0L) (strike.toDouble() / premium).coerceIn(1.0, 25.0) else 3.5
                    )
                }
            }
        }
        return contracts.values
            .filter { it.insCode.isNotBlank() && it.symbol.isNotBlank() && (it.premiumPrice > 0L || it.strikePrice > 0L || it.valueRial > 0L || it.openInterest > 0L) }
            .sortedWith(compareByDescending<OptionContractItem> { it.valueRial }.thenByDescending { it.openInterest }.thenByDescending { it.volume })
    }

    fun extractBlockTrades(
        marketItems: List<RawMarketItem>,
        wholesaleRawItems: List<RawMarketItem> = emptyList()
    ): List<BlockTradeItem> {
        val result = mutableListOf<BlockTradeItem>()
        val seenCodes = HashSet<String>()

        wholesaleRawItems.forEach { item ->
            if (item.valueRial > 0L && seenCodes.add(item.insCode)) {
                val pct = if (item.yesterdayPrice > 0L) ((item.lastPrice - item.yesterdayPrice).toDouble() / item.yesterdayPrice) * 100.0 else 0.0
                result.add(
                    BlockTradeItem(
                        insCode = item.insCode,
                        symbol = item.symbol,
                        name = item.name,
                        price = item.lastPrice,
                        volume = item.volume,
                        valueRial = item.valueRial,
                        changePct = pct,
                        tag = "معامله عمده / تابلو ۴"
                    )
                )
            }
        }

        // Also detect institutional block-like anomalies on main board (high value / few tickets or 4x base)
        marketItems
            .filter { it.insCode !in seenCodes && it.valueRial >= 300_000_000_000L }
            .sortedByDescending { it.valueRial }
            .forEach { item ->
                val avgTicketRial = if (item.tradeCount > 0) item.valueRial / item.tradeCount else 0L
                val isWholesalePrint = item.symbol.endsWith("2") || item.symbol.endsWith("4") ||
                    (item.tradeCount in 1..40 && item.valueRial >= 300_000_000_000L) ||
                    avgTicketRial >= 1_500_000_000L
                if (isWholesalePrint && seenCodes.add(item.insCode)) {
                    val pct = if (item.yesterdayPrice > 0L) ((item.lastPrice - item.yesterdayPrice).toDouble() / item.yesterdayPrice) * 100.0 else 0.0
                    result.add(
                        BlockTradeItem(
                            insCode = item.insCode,
                            symbol = item.symbol,
                            name = item.name,
                            price = item.lastPrice,
                            volume = item.volume,
                            valueRial = item.valueRial,
                            changePct = pct,
                            tag = if (avgTicketRial >= 1_500_000_000L) "سفارش درشت حقوقی (${item.tradeCount} معامله)" else "بلوک نقدینگی بالا"
                        )
                    )
                }
            }

        return result.sortedByDescending { it.valueRial }.take(30)
    }

    fun parseTgjuMacro(rawJson: String): List<MacroTicker> {
        return runCatching {
            val root = JSONObject(rawJson)
            val current = root.optJSONObject("current") ?: root
            val specs = listOf(
                Triple("price_dollar_rl", "دلار آزاد", "تومان") to 0.1,
                Triple("geram18", "طلای ۱۸ عیار", "تومان") to 0.1,
                Triple("sekee", "سکه امامی", "تومان") to 0.1,
                Triple("oil_brent", "نفت برنت", "دلار") to 1.0,
                Triple("ons", "اونس طلا", "دلار") to 1.0
            )
            specs.mapNotNull { (meta, scale) ->
                val (key, title, unit) = meta
                val item = current.optJSONObject(key) ?: return@mapNotNull null
                val rawPrice = item.optString("p", "").replace(",", "").toDoubleOrNull() ?: return@mapNotNull null
                if (rawPrice <= 0.0) return@mapNotNull null
                val displayPrice = rawPrice * scale
                val rawPct = item.optString("dp", "0").replace(",", "").toDoubleOrNull() ?: 0.0
                val dt = item.optString("dt", "")
                val signedPct = if (dt == "low") -abs(rawPct) else abs(rawPct)
                val formatted = if (scale == 1.0 && displayPrice < 1000.0) {
                    String.format("%.2f", displayPrice)
                } else {
                    numFmt.format(displayPrice.toLong())
                }
                MacroTicker(
                    id = key,
                    titleFa = title,
                    priceFormatted = formatted,
                    unitFa = unit,
                    changePct = signedPct,
                    sourceLabel = "TGJU Live"
                )
            }
        }.getOrDefault(emptyList())
    }

    fun parseNobitexStats(rawJson: String): List<MacroTicker> {
        return runCatching {
            val root = JSONObject(rawJson)
            val stats = root.optJSONObject("stats") ?: return emptyList()
            val out = mutableListOf<MacroTicker>()
            stats.optJSONObject("usdt-rls")?.let { usdt ->
                val latestRial = usdt.optString("latest", "0").toDoubleOrNull() ?: 0.0
                val chg = usdt.optString("dayChange", "0").toDoubleOrNull() ?: 0.0
                if (latestRial > 0.0) {
                    out.add(
                        MacroTicker(
                            id = "usdt_irt",
                            titleFa = "تتر / دلار بازار",
                            priceFormatted = numFmt.format((latestRial / 10.0).toLong()),
                            unitFa = "تومان",
                            changePct = chg,
                            sourceLabel = "Nobitex Live"
                        )
                    )
                }
            }
            stats.optJSONObject("paxg-rls")?.let { paxg ->
                val latestRial = paxg.optString("latest", "0").toDoubleOrNull() ?: 0.0
                val chg = paxg.optString("dayChange", "0").toDoubleOrNull() ?: 0.0
                if (latestRial > 0.0) {
                    // 1 troy ounce = 31.1035g, 18k = 750/999 -> approx 18k gram value
                    val gram18Toman = ((latestRial / 10.0) / 31.1035) * 0.75
                    out.add(
                        MacroTicker(
                            id = "paxg_gram18",
                            titleFa = "طلای ۱۸ عیار (برآورد)",
                            priceFormatted = numFmt.format(gram18Toman.toLong()),
                            unitFa = "تومان",
                            changePct = chg,
                            sourceLabel = "PAXG Live"
                        )
                    )
                }
            }
            out
        }.getOrDefault(emptyList())
    }

    fun parseYahooCommodityChart(
        rawJson: String,
        id: String,
        titleFa: String,
        unitFa: String
    ): MacroTicker? {
        return runCatching {
            val root = JSONObject(rawJson)
            val result = root.optJSONObject("chart")
                ?.optJSONArray("result")
                ?.optJSONObject(0) ?: return null
            val meta = result.optJSONObject("meta") ?: return null
            val price = meta.optDouble("regularMarketPrice", 0.0)
            val prev = meta.optDouble("chartPreviousClose", price)
            if (price <= 0.0) return null
            val pct = if (prev > 0.0) ((price - prev) / prev) * 100.0 else 0.0
            MacroTicker(
                id = id,
                titleFa = titleFa,
                priceFormatted = if (price >= 100.0) String.format("%.1f", price) else String.format("%.2f", price),
                unitFa = unitFa,
                changePct = pct,
                sourceLabel = "Global"
            )
        }.getOrNull()
    }

    private fun extractPositiveLong(obj: JSONObject, vararg keys: String): Long {
        for (k in keys) {
            if (obj.has(k) && !obj.isNull(k)) {
                val v = obj.optDouble(k, 0.0).toLong()
                if (v > 0L) return v
            }
        }
        return 0L
    }

    fun inferUnderlyingFromOption(optSym: String): String {
        val core = optSym.drop(1).takeWhile { it.isLetter() && !it.isDigit() }
        return when {
            core.startsWith("خود") -> "خودرو"
            core.startsWith("فول") -> "فولاد"
            core.startsWith("فمل") -> "فملی"
            core.startsWith("شست") -> "شستا"
            core.startsWith("هرم") || core.startsWith("اهرم") -> "اهرم"
            core.startsWith("وبمل") -> "وبملت"
            core.startsWith("شپن") -> "شپنا"
            core.startsWith("توس") -> "توسن"
            core.startsWith("عیار") || core.startsWith("یار") -> "عیار"
            else -> core.ifBlank { "پایه" }
        }
    }
}
