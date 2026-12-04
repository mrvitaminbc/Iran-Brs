package com.example.domain

import com.example.data.local.AlertRuleEntity
import com.example.model.CustomScreenerStrategy
import com.example.model.PortfolioHolding
import com.example.model.ScreenerCondition
import com.example.model.TradeJournalRecord
import com.example.model.UserPortfolio
import org.json.JSONArray
import org.json.JSONObject

data class OfflineBackupPayload(
    val portfolioCapitalRial: Long,
    val riskPerTradePct: Double,
    val watchlistCodes: List<String>,
    val portfolios: List<UserPortfolio>,
    val tradeJournal: List<TradeJournalRecord>,
    val customScreeners: List<CustomScreenerStrategy>,
    val alertRules: List<AlertRuleEntity>
)

object PortfolioBackupCodec {

    private const val UTF8_BOM = "\uFEFF"

    fun exportJournalCsv(
        trades: List<TradeJournalRecord>,
        livePrices: Map<String, Long>
    ): String {
        val sb = StringBuilder(UTF8_BOM)
        sb.appendLine("نماد,کد نماد,وضعیت,تعداد سهم,قیمت ورود,حد ضرر,هدف قیمتی,قیمت خروج یا لحظه‌ای,سود و زیان تخمینی (ریال),یادداشت")
        trades.forEach { t ->
            val mark = t.exitPrice ?: livePrices[t.insCode] ?: t.entryPrice
            val pnl = (mark - t.entryPrice) * t.shares
            sb.append(csvEscape(t.symbol)).append(',')
                .append(csvEscape(t.insCode)).append(',')
                .append(csvEscape(t.status.titleFa)).append(',')
                .append(t.shares).append(',')
                .append(t.entryPrice).append(',')
                .append(t.stopLossPrice).append(',')
                .append(t.targetPrice).append(',')
                .append(mark).append(',')
                .append(pnl).append(',')
                .append(csvEscape(t.note)).appendLine()
        }
        return sb.toString()
    }

    fun exportPortfoliosCsv(
        portfolios: List<UserPortfolio>,
        livePrices: Map<String, Long>
    ): String {
        val sb = StringBuilder(UTF8_BOM)
        sb.appendLine("نام سبد,نماد,کد نماد,تعداد سهم,میانگین خرید,قیمت لحظه‌ای,ارزش روز (ریال),سود/زیان خالص تخمینی (ریال)")
        portfolios.forEach { portfolio ->
            portfolio.holdings.forEach { h ->
                val current = livePrices[h.insCode] ?: h.avgPrice
                val value = h.shares * current
                val netPnl = TseCommissionCalculator.netPnlRial(h.shares, h.avgPrice, current)
                sb.append(csvEscape(portfolio.name)).append(',')
                    .append(csvEscape(h.symbol)).append(',')
                    .append(csvEscape(h.insCode)).append(',')
                    .append(h.shares).append(',')
                    .append(h.avgPrice).append(',')
                    .append(current).append(',')
                    .append(value).append(',')
                    .append(netPnl).appendLine()
            }
        }
        return sb.toString()
    }

    fun exportFullBackupJson(payload: OfflineBackupPayload): String {
        val root = JSONObject().apply {
            put("version", 1)
            put("exportedAtMillis", System.currentTimeMillis())
            put("portfolioCapitalRial", payload.portfolioCapitalRial)
            put("riskPerTradePct", payload.riskPerTradePct)
            put("watchlistCodes", JSONArray(payload.watchlistCodes))

            val portArr = JSONArray()
            payload.portfolios.forEach { p ->
                portArr.put(
                    JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("watchlistCodes", JSONArray(p.watchlistCodes))
                        val hArr = JSONArray()
                        p.holdings.forEach { h ->
                            hArr.put(
                                JSONObject().apply {
                                    put("insCode", h.insCode)
                                    put("symbol", h.symbol)
                                    put("shares", h.shares)
                                    put("avgPrice", h.avgPrice)
                                }
                            )
                        }
                        put("holdings", hArr)
                    }
                )
            }
            put("portfolios", portArr)

            val journalArr = JSONArray()
            payload.tradeJournal.forEach { t ->
                journalArr.put(
                    JSONObject().apply {
                        put("insCode", t.insCode)
                        put("symbol", t.symbol)
                        put("shares", t.shares)
                        put("entryPrice", t.entryPrice)
                        put("stopLossPrice", t.stopLossPrice)
                        put("targetPrice", t.targetPrice)
                        put("note", t.note)
                    }
                )
            }
            put("tradeJournal", journalArr)

            val screenerArr = JSONArray()
            payload.customScreeners.filter { it.id > 0L }.forEach { s ->
                screenerArr.put(
                    JSONObject().apply {
                        put("name", s.name)
                        put("onlyCodeToCode", s.onlyCodeToCode)
                        put("conditionsJson", ScreenerEngine.serializeConditions(s.conditions))
                    }
                )
            }
            put("customScreeners", screenerArr)

            val alertArr = JSONArray()
            payload.alertRules.forEach { a ->
                alertArr.put(
                    JSONObject().apply {
                        put("insCode", a.insCode)
                        put("symbol", a.symbol)
                        put("minPumpScore", a.minPumpScore)
                        put("minSignalScore", a.minSignalScore)
                        put("notifyOnQueueBreak", a.notifyOnQueueBreak)
                        put("enabled", a.enabled)
                        put("targetPriceAbove", a.targetPriceAbove)
                        put("targetPriceBelow", a.targetPriceBelow)
                        put("minVolumeRatio", a.minVolumeRatio)
                        put("notifyOnBlockTrade", a.notifyOnBlockTrade)
                    }
                )
            }
            put("alertRules", alertArr)
        }
        return root.toString(2)
    }

    fun parseFullBackupJson(rawJson: String): OfflineBackupPayload? {
        return runCatching {
            val root = JSONObject(rawJson.trim())
            val capital = root.optLong("portfolioCapitalRial", 1_000_000_000L).coerceAtLeast(10_000_000L)
            val riskPct = root.optDouble("riskPerTradePct", 2.0).coerceIn(0.25, 10.0)

            val wlArr = root.optJSONArray("watchlistCodes") ?: JSONArray()
            val watchlist = buildList {
                for (i in 0 until wlArr.length()) {
                    val code = wlArr.optString(i).trim()
                    if (code.isNotEmpty()) add(code)
                }
            }.distinct()

            val portArr = root.optJSONArray("portfolios") ?: JSONArray()
            val portfolios = buildList {
                for (i in 0 until portArr.length()) {
                    val obj = portArr.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    if (name.isEmpty()) continue
                    val pWl = obj.optJSONArray("watchlistCodes")?.let { arr ->
                        (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).trim().takeIf { it.isNotEmpty() } }
                    }.orEmpty()
                    val holdings = obj.optJSONArray("holdings")?.let { arr ->
                        (0 until arr.length()).mapNotNull { idx ->
                            val hObj = arr.optJSONObject(idx) ?: return@mapNotNull null
                            val ins = hObj.optString("insCode").trim()
                            val sym = hObj.optString("symbol").trim().ifEmpty { ins }
                            val sh = hObj.optLong("shares", 0L)
                            val avg = hObj.optLong("avgPrice", 0L)
                            if (ins.isNotEmpty() && sh > 0L && avg > 0L) {
                                PortfolioHolding(ins, sym, sh, avg)
                            } else null
                        }
                    }.orEmpty()
                    add(UserPortfolio(id = obj.optString("id", ""), name = name, watchlistCodes = pWl, holdings = holdings))
                }
            }

            val journalArr = root.optJSONArray("tradeJournal") ?: JSONArray()
            val journal = buildList {
                for (i in 0 until journalArr.length()) {
                    val obj = journalArr.optJSONObject(i) ?: continue
                    val ins = obj.optString("insCode").trim()
                    val sym = obj.optString("symbol").trim().ifEmpty { ins }
                    val shares = obj.optLong("shares", 0L)
                    val entry = obj.optLong("entryPrice", 0L)
                    if (ins.isNotEmpty() && shares > 0L && entry > 0L) {
                        add(
                            TradeJournalRecord(
                                insCode = ins,
                                symbol = sym,
                                shares = shares,
                                entryPrice = entry,
                                stopLossPrice = obj.optLong("stopLossPrice", 0L),
                                targetPrice = obj.optLong("targetPrice", 0L),
                                note = obj.optString("note", "")
                            )
                        )
                    }
                }
            }

            val scrArr = root.optJSONArray("customScreeners") ?: JSONArray()
            val screeners = buildList {
                for (i in 0 until scrArr.length()) {
                    val obj = scrArr.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    val conds: List<ScreenerCondition> = ScreenerEngine.deserializeConditions(obj.optString("conditionsJson", "[]"))
                    if (name.isNotEmpty() && conds.isNotEmpty()) {
                        add(
                            CustomScreenerStrategy(
                                name = name,
                                conditions = conds,
                                onlyCodeToCode = obj.optBoolean("onlyCodeToCode", false)
                            )
                        )
                    }
                }
            }

            val altArr = root.optJSONArray("alertRules") ?: JSONArray()
            val alerts = buildList {
                for (i in 0 until altArr.length()) {
                    val obj = altArr.optJSONObject(i) ?: continue
                    val ins = obj.optString("insCode").trim()
                    val sym = obj.optString("symbol").trim().ifEmpty { ins }
                    if (ins.isNotEmpty()) {
                        add(
                            AlertRuleEntity(
                                insCode = ins,
                                symbol = sym,
                                minPumpScore = obj.optInt("minPumpScore", 65).coerceIn(0, 100),
                                minSignalScore = obj.optInt("minSignalScore", 72).coerceIn(0, 100),
                                notifyOnQueueBreak = obj.optBoolean("notifyOnQueueBreak", true),
                                enabled = obj.optBoolean("enabled", true),
                                targetPriceAbove = obj.optLong("targetPriceAbove", 0L).coerceAtLeast(0L),
                                targetPriceBelow = obj.optLong("targetPriceBelow", 0L).coerceAtLeast(0L),
                                minVolumeRatio = obj.optDouble("minVolumeRatio", 0.0).coerceAtLeast(0.0),
                                notifyOnBlockTrade = obj.optBoolean("notifyOnBlockTrade", false)
                            )
                        )
                    }
                }
            }

            OfflineBackupPayload(
                portfolioCapitalRial = capital,
                riskPerTradePct = riskPct,
                watchlistCodes = watchlist,
                portfolios = portfolios,
                tradeJournal = journal,
                customScreeners = screeners,
                alertRules = alerts
            )
        }.getOrNull()
    }

    private fun csvEscape(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
