package com.example.data.remote

import com.example.model.MarketNewsItem
import com.example.model.NewsImpact
import com.example.model.NewsSourceKind
import com.example.model.StockSnapshot
import org.json.JSONArray
import org.json.JSONObject
import org.w3c.dom.Element
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory
import org.xml.sax.InputSource

data class RawNewsRecord(
    val title: String,
    val summary: String,
    val publishDateTime: String,
    val source: NewsSourceKind,
    val explicitSymbol: String? = null,
    val url: String? = null
)

object MarketNewsParser {

    private val bullishKeywords = listOf(
        "افزایش سرمایه", "تجدید ارزیابی", "سودآوری", "تعدیل مثبت", "رشد فروش",
        "قرارداد جدید", "صادرات", "ارز نیمایی", "توافق", "رکورد تولید",
        "کشف ذخیره", "بهره‌برداری", "فروش دارایی", "آزادسازی نرخ", "جهش درآمد",
        "تقسیم سود", "گزارش ماهانه مثبت", "بازگشایی مثبت", "سود خالص"
    )

    private val bearishKeywords = listOf(
        "زیان انباشته", "زیان‌ده", "توقف نماد", "تعلیق", "کاهش تولید",
        "افزایش نرخ خوراک", "قیمت‌گذاری دستوری", "تعدیل منفی", "قطع گاز",
        "قطعی برق", "ممنوعیت صادرات", "ابهام بااهمیت", "دعوی حقوقی", "بدهی سنگین",
        "جریمه", "عدم تحقق", "رکود"
    )

    private val highImpactKeywords = listOf(
        "شفاف‌سازی", "اطلاعات بااهمیت", "مجمع عمومی", "صورت مالی", "افزایش سرمایه",
        "تجدید ارزیابی", "حراج", "عرضه بلوکی", "بازگشایی", "توقف"
    )

    fun parseMarketSupervisorMessages(rawJson: String): List<RawNewsRecord> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()
        val arr = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            val root = JSONObject(trimmed)
            root.optJSONArray("msg") ?: root.optJSONArray("messages") ?: root.optJSONArray("data") ?: return emptyList()
        }
        val list = mutableListOf<RawNewsRecord>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val title = TsetmcJsonParser.normalizePersian(obj.optString("tseTitle", "").ifBlank { obj.optString("title", "") })
            if (title.isBlank()) continue
            val desc = TsetmcJsonParser.normalizePersian(obj.optString("tseDesc", ""))
            val dEven = obj.optInt("dEven", 0)
            val hEven = obj.optInt("hEven", 0)
            val dt = buildString {
                if (dEven > 0) append(TsetmcJsonParser.formatDateInt(dEven))
                if (hEven > 0) append(" ${TsetmcJsonParser.formatTimeInt(hEven)}")
            }.trim()
            val extractedSym = extractSymbolInParentheses(title) ?: extractSymbolInParentheses(desc)
            list.add(
                RawNewsRecord(
                    title = title,
                    summary = desc.take(180),
                    publishDateTime = dt.ifBlank { "امروز" },
                    source = NewsSourceKind.SUPERVISOR,
                    explicitSymbol = extractedSym
                )
            )
        }
        return list
    }

    fun parseMarketCodalFeed(rawJson: String): List<RawNewsRecord> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()
        val root = JSONObject(trimmed)
        val arr = root.optJSONArray("Letters") ?: root.optJSONArray("letters") ?: root.optJSONArray("data") ?: return emptyList()
        val list = mutableListOf<RawNewsRecord>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val title = TsetmcJsonParser.normalizePersian(obj.optString("Title", "").ifBlank { obj.optString("title", "") })
            if (title.isBlank()) continue
            val symbol = TsetmcJsonParser.normalizePersian(obj.optString("Symbol", ""))
            val company = TsetmcJsonParser.normalizePersian(obj.optString("CompanyName", ""))
            val date = obj.optString("PublishDateTime", "").ifBlank { obj.optString("SentDateTime", "") }
            val rawUrl = obj.optString("Url", "")
            val fullUrl = when {
                rawUrl.startsWith("http") -> rawUrl
                rawUrl.startsWith("/") -> "https://www.codal.ir$rawUrl"
                rawUrl.isNotBlank() -> "https://www.codal.ir/$rawUrl"
                else -> null
            }
            list.add(
                RawNewsRecord(
                    title = if (symbol.isNotBlank() && !title.contains(symbol)) "($symbol) $title" else title,
                    summary = company,
                    publishDateTime = date.ifBlank { "کدال زنده" },
                    source = NewsSourceKind.CODAL,
                    explicitSymbol = symbol.takeIf { it.isNotBlank() },
                    url = fullUrl
                )
            )
        }
        return list
    }

    fun parseRssFeed(xml: String, source: NewsSourceKind): List<RawNewsRecord> {
        val trimmed = xml.trim()
        if (!trimmed.startsWith("<")) return emptyList()
        val results = mutableListOf<RawNewsRecord>()
        runCatching {
            val factory = DocumentBuilderFactory.newInstance().apply {
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
                isExpandEntityReferences = false
            }
            val builder = factory.newDocumentBuilder()
            val doc = builder.parse(InputSource(StringReader(trimmed)))
            val items = doc.getElementsByTagName("item")
            for (i in 0 until items.length.coerceAtMost(35)) {
                val el = items.item(i) as? Element ?: continue
                val title = TsetmcJsonParser.normalizePersian(el.firstTagText("title"))
                if (title.isBlank()) continue
                val desc = stripHtml(TsetmcJsonParser.normalizePersian(el.firstTagText("description"))).take(180)
                val link = el.firstTagText("link").trim().takeIf { it.startsWith("http") }
                val pubDate = el.firstTagText("pubDate").ifBlank { el.firstTagText("dc:date") }.take(25)
                results.add(
                    RawNewsRecord(
                        title = title,
                        summary = desc,
                        publishDateTime = formatRssTime(pubDate),
                        source = source,
                        url = link
                    )
                )
            }
        }
        return results
    }

    fun enrichAndMatchNews(
        records: List<RawNewsRecord>,
        stocks: List<StockSnapshot>
    ): List<MarketNewsItem> {
        val symbolMap = stocks.associateBy { TsetmcJsonParser.normalizePersian(it.symbol) }
        val candidates = stocks
            .filter { it.symbol.length >= 2 }
            .sortedByDescending { it.symbol.length }

        val seenTitles = HashSet<String>()
        val enriched = mutableListOf<MarketNewsItem>()

        for ((idx, rec) in records.withIndex()) {
            val cleanTitle = rec.title.trim()
            if (cleanTitle.isEmpty() || !seenTitles.add(cleanTitle)) continue

            val textCorpus = "${rec.title} ${rec.summary}"
            val matchedStock = rec.explicitSymbol?.let { sym ->
                symbolMap[TsetmcJsonParser.normalizePersian(sym)]
            } ?: matchStockInText(textCorpus, candidates)

            val (impact, impactScore) = classifyImpact(textCorpus, rec.source)

            enriched.add(
                MarketNewsItem(
                    id = "${rec.source.name}_${idx}_${cleanTitle.hashCode()}",
                    title = cleanTitle,
                    summary = rec.summary,
                    publishDateTime = rec.publishDateTime,
                    source = rec.source,
                    matchedSymbol = matchedStock?.symbol ?: rec.explicitSymbol,
                    matchedInsCode = matchedStock?.insCode,
                    impact = impact,
                    impactScore = impactScore,
                    url = rec.url
                )
            )
        }
        return enriched.sortedWith(
            compareByDescending<MarketNewsItem> { it.matchedInsCode != null }
                .thenByDescending { kotlin.math.abs(it.impactScore) }
        )
    }

    fun classifyImpact(text: String, source: NewsSourceKind): Pair<NewsImpact, Int> {
        val norm = TsetmcJsonParser.normalizePersian(text)
        var score = 0
        var bullHits = 0
        var bearHits = 0

        bullishKeywords.forEach { kw ->
            if (norm.contains(kw)) {
                bullHits++
                score += 10
            }
        }
        bearishKeywords.forEach { kw ->
            if (norm.contains(kw)) {
                bearHits++
                score -= 11
            }
        }
        val hasHighImpact = highImpactKeywords.any { norm.contains(it) } || source == NewsSourceKind.CODAL

        return when {
            bullHits > bearHits && score >= 8 -> NewsImpact.BULLISH_CATALYST to score.coerceAtMost(24)
            bearHits > bullHits && score <= -8 -> NewsImpact.BEARISH_RISK to score.coerceAtLeast(-24)
            hasHighImpact -> NewsImpact.HIGH_IMPACT_DISCLOSURE to 6
            else -> NewsImpact.NEUTRAL to 0
        }
    }

    private fun matchStockInText(text: String, candidates: List<StockSnapshot>): StockSnapshot? {
        val normText = " ${TsetmcJsonParser.normalizePersian(text)} "
        for (stock in candidates) {
            val sym = TsetmcJsonParser.normalizePersian(stock.symbol)
            if (sym.length < 3) continue
            // Match bounded word / parenthesized symbol / quoted symbol
            if (
                normText.contains(" $sym ") ||
                normText.contains("($sym)") ||
                normText.contains("«$sym»") ||
                normText.contains("نماد $sym") ||
                normText.contains("$sym:") ||
                normText.contains("$sym،")
            ) {
                return stock
            }
        }
        return null
    }

    private fun extractSymbolInParentheses(text: String): String? {
        val regex = Regex("\\(([^()]{2,14})\\)")
        val match = regex.find(text) ?: return null
        val candidate = TsetmcJsonParser.normalizePersian(match.groupValues[1]).trim()
        return candidate.takeIf { it.isNotBlank() && !it.all { ch -> ch.isDigit() } }
    }

    private fun Element.firstTagText(tag: String): String {
        val list = getElementsByTagName(tag)
        if (list.length == 0) return ""
        return list.item(0)?.textContent.orEmpty().trim()
    }

    private fun stripHtml(raw: String): String =
        raw.replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim()

    private fun formatRssTime(pubDate: String): String {
        if (pubDate.isBlank()) return "خبر تازه"
        val timeRegex = Regex("(\\d{2}:\\d{2})")
        val t = timeRegex.find(pubDate)?.groupValues?.getOrNull(1)
        return t?.let { "امروز $it" } ?: pubDate.take(16)
    }
}
