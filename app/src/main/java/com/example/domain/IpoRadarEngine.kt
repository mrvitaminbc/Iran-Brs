package com.example.domain

import com.example.data.remote.RawNewsRecord
import com.example.data.remote.TsetmcJsonParser
import com.example.model.IpoOfferingItem
import com.example.model.IpoStatus
import com.example.model.NewsSourceKind
import com.example.model.StockSnapshot
import java.util.Locale

/**
 * Extracts, enriches, and classifies active Iranian stock market IPOs ("عرضه اولیه")
 * from live TSETMC supervisor disclosures, Codal filings, financial news RSS feeds,
 * and market watch boards for TODAY, UPCOMING days, and RECENT completions.
 */
object IpoRadarEngine {

    private val primaryIpoKeywords = listOf(
        "عرضه اولیه",
        "عرضه‌اولیه",
        "نخستین عرضه",
        "شرایط عرضه اولیه",
        "آگهی عرضه اولیه"
    )

    private val secondaryIpoKeywords = listOf(
        "حراج ناپیوسته",
        "گشایش نماد",
        "پذیره نویسی اولیه",
        "پذیره‌نویسی اولیه",
        "ثبت سفارش سهام جدید",
        "درج نماد"
    )

    private val blockExclusionKeywords = listOf(
        "عرضه بلوکی",
        "عمده مدیریتی",
        "عمده غیرمدیریتی",
        "اوراق مرابحه",
        "اسناد خزانه",
        "اخزا",
        "گواهی سپرده کالایی",
        "سکه طلا",
        "خودرو در بورس کالا"
    )

    private val upcomingPhrases = listOf(
        "فردا",
        "پس‌فردا",
        "پس فردا",
        "روزهای آتی",
        "هفته آینده",
        "آینده",
        "پیش رو",
        "پیش‌رو",
        "در پیش",
        "برگزار خواهد شد",
        "عرضه خواهد شد",
        "آغاز خواهد شد",
        "به‌زودی",
        "به زودی",
        "در تاریخ جدید"
    )

    private val recentCompletedPhrases = listOf(
        "کشف قیمت شد",
        "تخصیص یافت",
        "به پایان رسید",
        "انجام شد",
        "برگزار شد",
        "معامله شد",
        "پذیرش و درج شد",
        "میلیون کد"
    )

    private val jalaliDateRegex = Regex("(1[34]\\d{2})[/\\-.](\\d{1,2})[/\\-.](\\d{1,2})")
    private val priceRangeRegex = Regex("(\\d[\\d,٬.]{1,10})\\s*(?:تا|الی|-)\\s*(\\d[\\d,٬.]{1,10})\\s*ریال")
    private val singlePriceRegex = Regex("(?:قیمت(?: ثابت| قطعی| کشف[‌ ]?شده)?|نرخ)\\s*[:：]?\\s*(\\d[\\d,٬.]{1,10})\\s*ریال")
    private val maxSharesRegex = Regex("(?:حداکثر|سقف|سهمیه|تا)\\s*(\\d[\\d,٬]{1,9})\\s*(?:سهم|برگه سهم|واحد)")

    fun detectIpoOfferings(
        records: List<RawNewsRecord>,
        stocks: List<StockSnapshot>,
        todayJalali: JalaliDate = MarketClock.currentJalaliDate()
    ): List<IpoOfferingItem> {
        val stockBySymbol = stocks.associateBy { TsetmcJsonParser.normalizePersian(it.symbol) }
        val candidates = mutableListOf<IpoOfferingItem>()

        for ((idx, rec) in records.withIndex()) {
            val fullText = TsetmcJsonParser.normalizePersian("${rec.title} ${rec.summary}")
            if (fullText.isBlank()) continue
            if (blockExclusionKeywords.any { fullText.contains(it) }) continue

            val hasPrimaryIpo = primaryIpoKeywords.any { fullText.contains(it) }
            val hasSecondaryIpo = secondaryIpoKeywords.any { fullText.contains(it) } &&
                (fullText.contains("ثبت سفارش") || fullText.contains("دامنه قیمت") || fullText.contains("سهمیه") || fullText.contains("سهام جدید"))
            if (!hasPrimaryIpo && !hasSecondaryIpo) continue

            val symbol = extractSymbol(rec, fullText)
            val company = extractCompanyName(rec, fullText, symbol)
            val matchedStock = symbol.takeIf { it.isNotBlank() && it != "عرضه جدید" }?.let {
                stockBySymbol[TsetmcJsonParser.normalizePersian(it)]
            }

            // Skip vague editorials with neither date, price, quota, symbol, nor official disclosure source
            val parsedDates = extractJalaliDates(fullText)
            val publishDate = extractJalaliDates(TsetmcJsonParser.normalizePersian(rec.publishDateTime)).firstOrNull()
            val priceRange = extractPriceRange(fullText)
            val maxShares = extractMaxShares(fullText)
            val hasConcreteAction = symbol.isNotBlank() ||
                parsedDates.isNotEmpty() ||
                priceRange.first != "نامشخص / متعاقباً اعلام می‌شود" ||
                maxShares.first != "تعیین نشده" ||
                rec.source == NewsSourceKind.SUPERVISOR ||
                rec.source == NewsSourceKind.CODAL
            if (!hasConcreteAction) continue

            val targetDate = chooseTargetOfferingDate(parsedDates, publishDate, todayJalali)
            val status = classifyStatus(
                fullText = fullText,
                targetDate = targetDate,
                publishDate = publishDate,
                publishDateTimeRaw = rec.publishDateTime,
                today = todayJalali
            )

            val offeringDateLabel = buildOfferingDateLabel(
                targetDate = targetDate,
                status = status,
                publishDateTime = rec.publishDateTime,
                fullText = fullText,
                today = todayJalali
            )

            val marketBoardFa = when {
                fullText.contains("فرابورس") -> "فرابورس ایران"
                fullText.contains("صندوق") -> "صندوق قابل معامله (ETF)"
                fullText.contains("بورس") -> "بورس تهران"
                else -> matchedStock?.board?.titleFa ?: "بورس / فرابورس"
            }

            val methodLabel = when {
                fullText.contains("ثبت سفارش") || fullText.contains("بوک‌بیلدینگ") || fullText.contains("بوک بیلدینگ") ->
                    "ثبت سفارش (بوک‌بیلدینگ)"
                fullText.contains("قیمت ثابت") -> "پذیره‌نویسی با قیمت ثابت"
                fullText.contains("حراج") -> "حراج ناپیوسته / کشف قیمت"
                fullText.contains("ترکیبی") -> "روش ترکیبی"
                else -> "عرضه عمومی سهام"
            }

            val estimatedCash = computeEstimatedCashLabel(priceRange.second, maxShares.second)

            val cleanSymbol = symbol.ifBlank { "نماد جدید" }
            val id = "ipo_${status.name}_${cleanSymbol}_${idx}_${rec.title.hashCode()}"
            candidates.add(
                IpoOfferingItem(
                    id = id,
                    symbol = cleanSymbol,
                    companyName = company,
                    marketBoardFa = marketBoardFa,
                    status = status,
                    offeringDateLabel = offeringDateLabel,
                    priceRangeLabel = priceRange.first,
                    maxSharesPerPerson = maxShares.first,
                    methodLabel = methodLabel,
                    sourceLabel = rec.source.titleFa,
                    title = rec.title.trim(),
                    summary = rec.summary.trim(),
                    url = rec.url,
                    matchedInsCode = matchedStock?.insCode,
                    estimatedCashLabel = estimatedCash
                )
            )
        }

        // Deduplicate by symbol or normalized title fingerprint, keeping richest entry
        val deduped = LinkedHashMap<String, IpoOfferingItem>()
        for (item in candidates.sortedByDescending { richnessScore(it) }) {
            val key = if (item.symbol != "نماد جدید") {
                "sym_${TsetmcJsonParser.normalizePersian(item.symbol)}_${item.status.name}"
            } else {
                "ttl_${item.title.take(36)}"
            }
            if (!deduped.containsKey(key)) {
                deduped[key] = item
            }
        }

        return deduped.values.sortedWith(
            compareBy<IpoOfferingItem> { statusOrder(it.status) }
                .thenByDescending { richnessScore(it) }
        )
    }

    private fun statusOrder(status: IpoStatus): Int = when (status) {
        IpoStatus.TODAY -> 0
        IpoStatus.UPCOMING -> 1
        IpoStatus.RECENT -> 2
    }

    private fun richnessScore(item: IpoOfferingItem): Int {
        var score = 0
        if (item.sourceLabel.contains("ناظر") || item.sourceLabel.contains("کدال")) score += 40
        if (item.symbol != "نماد جدید") score += 25
        if (!item.priceRangeLabel.startsWith("نامشخص")) score += 15
        if (item.maxSharesPerPerson != "تعیین نشده") score += 15
        if (item.matchedInsCode != null) score += 10
        return score
    }

    private fun extractSymbol(rec: RawNewsRecord, fullText: String): String {
        rec.explicitSymbol?.let {
            val norm = TsetmcJsonParser.normalizePersian(it).trim()
            if (norm.isNotBlank() && !norm.all(Char::isDigit)) return norm
        }
        val parens = Regex("\\(([^()]{2,16})\\)").findAll(fullText)
        for (match in parens) {
            val candidate = TsetmcJsonParser.normalizePersian(match.groupValues[1]).trim()
            if (candidate.isNotBlank() && !candidate.all(Char::isDigit) && !candidate.contains("سهام")) {
                return candidate
            }
        }
        val quoted = Regex("«([^»]{2,16})»").find(fullText)?.groupValues?.getOrNull(1)?.trim()
        if (!quoted.isNullOrBlank() && !quoted.contains("عرضه")) return quoted

        val symMatch = Regex("نماد\\s+([آ-یa-zA-Z۰-۹0-9‌]{2,14})").find(fullText)?.groupValues?.getOrNull(1)?.trim()
        if (!symMatch.isNullOrBlank() && symMatch != "جدید" && symMatch != "معاملاتی") return symMatch
        return ""
    }

    private fun extractCompanyName(rec: RawNewsRecord, fullText: String, symbol: String): String {
        val companyMatch = Regex("(?:سهام(?: عادی)? شرکت|صندوق)\\s+([^()«»\\d،.]{4,46})").find(fullText)
        val rawCompany = companyMatch?.groupValues?.getOrNull(1)?.trim()
        if (!rawCompany.isNullOrBlank()) {
            return rawCompany
                .replace("در بورس", "")
                .replace("در فرابورس", "")
                .replace("امروز", "")
                .trim()
                .ifBlank { rec.summary.take(42) }
        }
        return if (symbol.isNotBlank()) "عرضه اولیه $symbol" else rec.title.take(48)
    }

    private fun extractJalaliDates(text: String): List<JalaliDate> {
        val ascii = persianToAsciiDigits(text)
        return jalaliDateRegex.findAll(ascii).mapNotNull { match ->
            val y = match.groupValues[1].toIntOrNull() ?: return@mapNotNull null
            val m = match.groupValues[2].toIntOrNull() ?: return@mapNotNull null
            val d = match.groupValues[3].toIntOrNull() ?: return@mapNotNull null
            if (m in 1..12 && d in 1..31) JalaliDate(y, m, d) else null
        }.toList()
    }

    private fun chooseTargetOfferingDate(
        datesInText: List<JalaliDate>,
        publishDate: JalaliDate?,
        today: JalaliDate
    ): JalaliDate? {
        // Prefer any date >= today first (upcoming offering date), then today, then latest found
        val future = datesInText.filter { it > today }.minOrNull()
        if (future != null) return future
        val todayMatch = datesInText.firstOrNull { it == today }
        if (todayMatch != null) return todayMatch
        return datesInText.maxOrNull() ?: publishDate
    }

    private fun classifyStatus(
        fullText: String,
        targetDate: JalaliDate?,
        publishDate: JalaliDate?,
        publishDateTimeRaw: String,
        today: JalaliDate
    ): IpoStatus {
        val normPub = TsetmcJsonParser.normalizePersian(publishDateTimeRaw)
        if (recentCompletedPhrases.any { fullText.contains(it) }) {
            return IpoStatus.RECENT
        }
        if (targetDate != null) {
            return when {
                targetDate > today -> IpoStatus.UPCOMING
                targetDate == today -> {
                    if (upcomingPhrases.any { fullText.contains(it) }) IpoStatus.UPCOMING else IpoStatus.TODAY
                }
                else -> {
                    if (upcomingPhrases.any { fullText.contains(it) }) IpoStatus.UPCOMING else IpoStatus.RECENT
                }
            }
        }
        if (upcomingPhrases.any { fullText.contains(it) } || normPub.contains("پیش")) {
            return IpoStatus.UPCOMING
        }
        if (fullText.contains("امروز") || normPub.contains("امروز") || publishDate == today) {
            return IpoStatus.TODAY
        }
        return IpoStatus.RECENT
    }

    private fun buildOfferingDateLabel(
        targetDate: JalaliDate?,
        status: IpoStatus,
        publishDateTime: String,
        fullText: String,
        today: JalaliDate
    ): String {
        if (targetDate != null) {
            val formatted = targetDate.toFormattedLabel()
            return when {
                targetDate == today -> "امروز ($formatted)"
                status == IpoStatus.UPCOMING -> "تاریخ $formatted"
                else -> "عرضه‌شده در $formatted"
            }
        }
        return when (status) {
            IpoStatus.TODAY -> "امروز (${today.toFormattedLabel()})"
            IpoStatus.UPCOMING -> when {
                fullText.contains("فردا") -> "فردا"
                fullText.contains("هفته آینده") -> "هفته آینده"
                else -> "روزهای آتی (اعلام‌نشده)"
            }
            IpoStatus.RECENT -> publishDateTime.ifBlank { "اخیر" }
        }
    }

    private fun extractPriceRange(text: String): Pair<String, Long?> {
        val ascii = persianToAsciiDigits(text)
        priceRangeRegex.find(ascii)?.let { match ->
            val p1 = parseNumber(match.groupValues[1])
            val p2 = parseNumber(match.groupValues[2])
            if (p1 != null && p2 != null) {
                val maxP = maxOf(p1, p2)
                return "${formatGroup(minOf(p1, p2))} تا ${formatGroup(maxP)} ریال" to maxP
            }
        }
        singlePriceRegex.find(ascii)?.let { match ->
            val p = parseNumber(match.groupValues[1])
            if (p != null) {
                return "${formatGroup(p)} ریال" to p
            }
        }
        return "نامشخص / متعاقباً اعلام می‌شود" to null
    }

    private fun extractMaxShares(text: String): Pair<String, Long?> {
        val ascii = persianToAsciiDigits(text)
        maxSharesRegex.find(ascii)?.let { match ->
            val count = parseNumber(match.groupValues[1])
            if (count != null && count > 0L) {
                val unit = if (ascii.contains("واحد")) "واحد" else "سهم"
                return "حداکثر ${formatGroup(count)} $unit" to count
            }
        }
        return "تعیین نشده" to null
    }

    private fun computeEstimatedCashLabel(maxPriceRial: Long?, maxShares: Long?): String? {
        if (maxPriceRial == null || maxShares == null || maxPriceRial <= 0L || maxShares <= 0L) return null
        val totalRial = maxPriceRial * maxShares
        val millionsToman = totalRial / 10_000_000.0
        return if (millionsToman >= 1.0) {
            "نقدینگی ~${String.format(Locale.US, "%.1f", millionsToman)} م.ت"
        } else {
            val thousandsToman = totalRial / 10_000L
            "نقدینگی ~${formatGroup(thousandsToman)} هزار ت"
        }
    }

    private fun parseNumber(raw: String): Long? =
        raw.replace(",", "").replace("٬", "").replace(".", "").toLongOrNull()

    private fun formatGroup(value: Long): String =
        String.format(Locale.US, "%,d", value)

    private fun persianToAsciiDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}
