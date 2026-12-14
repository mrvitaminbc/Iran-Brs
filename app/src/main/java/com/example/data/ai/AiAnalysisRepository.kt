package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.AiChatTurn
import com.example.model.MarketOverview
import com.example.model.StockFullAnalysis
import com.example.model.StockSnapshot
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

interface AiAnalysisRepository {
    val isLiveGeminiConnected: Boolean

    fun streamMarketBriefing(
        overview: MarketOverview,
        topSignals: List<StockSnapshot>,
        pumpAlerts: List<StockSnapshot>,
        dumpAlerts: List<StockSnapshot>
    ): Flow<String>

    fun streamSymbolAnalysis(
        analysis: StockFullAnalysis,
        userQuestion: String? = null
    ): Flow<String>

    fun streamSymbolChatReply(
        analysis: StockFullAnalysis,
        history: List<AiChatTurn>,
        userMessage: String
    ): Flow<String>

    fun streamChartImageAnalysis(
        bitmap: Bitmap,
        symbol: String,
        userQuestion: String? = null
    ): Flow<String>

    fun streamPeerComparison(
        first: StockSnapshot,
        second: StockSnapshot
    ): Flow<String>

    suspend fun generateMarketBriefing(
        overview: MarketOverview,
        topSignals: List<StockSnapshot>,
        pumpAlerts: List<StockSnapshot>,
        dumpAlerts: List<StockSnapshot>
    ): String

    suspend fun analyzeSymbolWithAi(
        analysis: StockFullAnalysis,
        userQuestion: String? = null
    ): String

    suspend fun compareSymbolsWithAi(
        first: StockSnapshot,
        second: StockSnapshot
    ): String
}

private const val TAG = "FirebaseAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class FirebaseAiAnalysisRepository : AiAnalysisRepository {
    override val isLiveGeminiConnected: Boolean = true

    private val analystSystemInstruction = content {
        text(
            "شما یک تحلیلگر ارشد و کمّی بورس اوراق بهادار تهران (TSETMC) هستید. " +
                "پاسخ‌ها را به زبان فارسی روان، دقیق، ساختاریافته (با بولت‌پوینت‌های کوتاه) و بر پایه اعداد داده‌شده بنویسید. " +
                "به تابلوخوانی (قدرت خریدار حقیقی، سرانه خرید/فروش، ورود پول هوشمند، کدبه‌کد، صف‌شکنی)، " +
                "اندیکاتورهای تکنیکال (RSI، MFI، ADX، بولینگر)، و مدیریت ریسک (حد ضرر و نسبت ریسک به ریوارد) توجه کنید. " +
                "از دادن وعده قطعی سود خودداری کنید و فقط بر اساس داده‌های ورودی تحلیل ارائه دهید."
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = analystSystemInstruction
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH thinking and rejects MINIMAL with HTTP 400; LOW minimizes latency safely.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary Gemini model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun streamPrompt(prompt: String): Flow<String> = flow {
        val finalText = runWithFallback { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
            accumulated.toString()
        }
        if (finalText.isBlank()) {
            throw IllegalStateException("مدل هوش مصنوعی پاسخی برنگرداند.")
        }
    }

    private fun streamContent(inputContent: Content): Flow<String> = flow {
        val finalText = runWithFallback { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
            accumulated.toString()
        }
        if (finalText.isBlank()) {
            throw IllegalStateException("مدل هوش مصنوعی پاسخی برنگرداند.")
        }
    }

    private fun scaleBitmapSafely(bitmap: Bitmap, maxDim: Int = 1280): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    override fun streamMarketBriefing(
        overview: MarketOverview,
        topSignals: List<StockSnapshot>,
        pumpAlerts: List<StockSnapshot>,
        dumpAlerts: List<StockSnapshot>
    ): Flow<String> = streamPrompt(buildMarketBriefingPrompt(overview, topSignals, pumpAlerts, dumpAlerts))

    override fun streamSymbolAnalysis(
        analysis: StockFullAnalysis,
        userQuestion: String?
    ): Flow<String> = streamPrompt(buildSymbolAnalysisPrompt(analysis, userQuestion))

    override fun streamSymbolChatReply(
        analysis: StockFullAnalysis,
        history: List<AiChatTurn>,
        userMessage: String
    ): Flow<String> = flow {
        val contextSummary = buildSymbolAnalysisPrompt(analysis, null)
        val sdkHistory = buildList {
            add(content("user") { text("داده‌های مرجع فعلی نماد:\n$contextSummary") })
            add(content("model") { text("داده‌های کامل نماد ${analysis.snapshot.symbol} ثبت شد. آماده پاسخ‌گویی دقیق به پرسش‌های شما هستم.") })
            history.takeLast(10).forEach { turn ->
                add(content(if (turn.isUser) "user" else "model") { text(turn.text) })
            }
        }
        val finalText = runWithFallback { model ->
            val chat = model.startChat(history = sdkHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userMessage.trim()).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
            accumulated.toString()
        }
        if (finalText.isBlank()) {
            throw IllegalStateException("مدل هوش مصنوعی پاسخی برنگرداند.")
        }
    }

    override fun streamChartImageAnalysis(
        bitmap: Bitmap,
        symbol: String,
        userQuestion: String?
    ): Flow<String> {
        val safeBitmap = scaleBitmapSafely(bitmap)
        val promptText = buildString {
            appendLine("تصویر نمودار قیمت نماد «$symbol» در بورس تهران ارسال شده است.")
            appendLine("لطفاً الگوهای کندلی/کلاسیک، سطوح حمایت و مقاومت، روند کلی، واگرایی احتمالی و سناریوی کم‌ریسک معامله را به زبان فارسی دقیق و خلاصه تحلیل کن.")
            if (!userQuestion.isNullOrBlank()) {
                appendLine("سوال کاربر درباره تصویر: ${userQuestion.trim()}")
            }
        }
        return streamContent(
            content {
                image(safeBitmap)
                text(promptText)
            }
        )
    }

    override fun streamPeerComparison(
        first: StockSnapshot,
        second: StockSnapshot
    ): Flow<String> = streamPrompt(buildPeerComparisonPrompt(first, second))

    override suspend fun generateMarketBriefing(
        overview: MarketOverview,
        topSignals: List<StockSnapshot>,
        pumpAlerts: List<StockSnapshot>,
        dumpAlerts: List<StockSnapshot>
    ): String {
        var latest = ""
        streamMarketBriefing(overview, topSignals, pumpAlerts, dumpAlerts).collect { latest = it }
        return latest
    }

    override suspend fun analyzeSymbolWithAi(
        analysis: StockFullAnalysis,
        userQuestion: String?
    ): String {
        var latest = ""
        streamSymbolAnalysis(analysis, userQuestion).collect { latest = it }
        return latest
    }

    override suspend fun compareSymbolsWithAi(
        first: StockSnapshot,
        second: StockSnapshot
    ): String {
        var latest = ""
        streamPeerComparison(first, second).collect { latest = it }
        return latest
    }

    private fun buildMarketBriefingPrompt(
        overview: MarketOverview,
        topSignals: List<StockSnapshot>,
        pumpAlerts: List<StockSnapshot>,
        dumpAlerts: List<StockSnapshot>
    ): String = buildString {
        appendLine("یک گزارش تحلیلی کوتاه و کاربردی (حداکثر ۵ بند) از وضعیت فعلی بورس تهران ارائه بده:")
        appendLine("- شاخص کل: ${String.format("%,.0f", overview.totalIndex)} (${String.format("%+.2f", overview.totalIndexChangePct)}٪)")
        appendLine("- شاخص هم‌وزن: ${String.format("%,.0f", overview.equalWeightedIndex)} (${String.format("%+.2f", overview.equalWeightedChangePct)}٪)")
        appendLine("- خالص ورود/خروج پول حقیقی کل بازار (میلیارد ریال): ${overview.netMarketIndividualFlowRial / 1_000_000_000L}")
        appendLine("- نمادهای مثبت: ${overview.advancersCount} | نمادهای منفی: ${overview.declinersCount}")
        if (topSignals.isNotEmpty()) {
            appendLine("- نمادهای ارزنده منتخب:")
            topSignals.forEach { s ->
                appendLine("  * ${s.symbol} (${s.sectorName}): امتیاز=${s.signal.score}/100 (${s.signal.convictionGrade})، تغییر=${String.format("%+.2f", s.lastChangePct)}٪، قدرت خریدار=${String.format("%.2f", s.clientFlow.buyerPowerRatio)}، خالص حقیقی=${s.clientFlow.netIndividualMoneyRial / 10_000_000L} م.ت")
            }
        }
        if (pumpAlerts.isNotEmpty()) {
            appendLine("- هشدارهای پامپ/انباشت:")
            pumpAlerts.forEach { s ->
                appendLine("  * ${s.symbol}: امتیاز پامپ=${s.pumpScore}٪ (${s.pumpTriggers.joinToString("، ")})")
            }
        }
        if (dumpAlerts.isNotEmpty()) {
            appendLine("- هشدارهای دامپ/ریسک خروج:")
            dumpAlerts.forEach { s ->
                appendLine("  * ${s.symbol}: ریسک دامپ=${s.dumpScore}٪ (${s.dumpTriggers.joinToString("، ")})")
            }
        }
    }

    private fun buildSymbolAnalysisPrompt(
        analysis: StockFullAnalysis,
        userQuestion: String?
    ): String = buildString {
        val s = analysis.snapshot
        val ind = analysis.indicators
        val sig = analysis.signal
        appendLine("تحلیل جامع نماد «${s.symbol}» (${s.name} - گروه ${s.sectorName}):")
        if (!userQuestion.isNullOrBlank()) {
            appendLine("سوال مشخص کاربر: «${userQuestion.trim()}» (حتماً به این سوال مستقیماً پاسخ بده)")
        }
        appendLine("- قیمت آخر: ${s.lastPrice} ریال (${String.format("%+.2f", s.lastChangePct)}٪) | قیمت پایانی: ${s.closingPrice} ریال")
        appendLine("- تابلوخوانی: قدرت خریدار=${String.format("%.2f", s.clientFlow.buyerPowerRatio)} | سرانه خرید=${s.clientFlow.buyerPerCapitaRial / 10_000_000L} م.ت | سرانه فروش=${s.clientFlow.sellerPerCapitaRial / 10_000_000L} م.ت | نسبت تقاضا به عرضه عمق=${String.format("%.2f", s.orderBookBidAskRatio)}x")
        appendLine("- کدبه‌کد صعودی=${s.isCodeToCodeBullish} | صف‌شکنی=${s.isQueueBreakDetected} | نسبت حجم به میانگین۳۰=${String.format("%.2f", s.volumeToAvg30Ratio)}x")
        appendLine("- ارزیابی ارزندگی: ${sig.signalType.titleFa} | امتیاز=${sig.score}/100 | رتبه=${sig.convictionGrade} | حمایت ریسک=${sig.stopLoss} | هدف برآوردی=${sig.target1} | R:R=${String.format("%.2f", sig.riskRewardRatio)}")
        appendLine("- اندیکاتورها: RSI14=${String.format("%.1f", ind.rsi14)} | MFI14=${String.format("%.1f", ind.mfi14)} | ADX14=${String.format("%.1f", ind.adx14)} | پهنای بولینگر=${String.format("%.1f", ind.bollingerBandwidthPct)}٪ | S1=${ind.support1} | R1=${ind.resistance1}")
        analysis.multiDayFlow?.let { mdf ->
            appendLine("- روند چندروزه نقدینگی: ${mdf.trendLabel} (میانگین ۳ روزه قدرت خریدار=${String.format("%.2f", mdf.avgBuyerPower3D)})")
        }
        analysis.backtest?.takeIf { it.totalTrades > 0 }?.let { bt ->
            appendLine("- بک‌تست الگوی تاریخی: نرخ برد ${String.format("%.0f", bt.winRatePct)}٪ در ${bt.totalTrades} معامله (${bt.evaluatedDays} روز)")
        }
        analysis.codalNotices.firstOrNull()?.let { notice ->
            appendLine("- آخرین اطلاعیه کدال: ${notice.title} (${notice.publishDateTime})")
        }
    }

    private fun buildPeerComparisonPrompt(
        first: StockSnapshot,
        second: StockSnapshot
    ): String = buildString {
        appendLine("دو نماد زیر را از نظر تابلوخوانی، ارزش‌گذاری، ریسک به ریوارد و پتانسیل کوتاه‌مدت مقایسه کن و گزینه برتر را با دلیل معرفی کن:")
        listOf(first, second).forEachIndexed { idx, s ->
            appendLine("نماد ${idx + 1}: ${s.symbol} (${s.sectorName})")
            appendLine("  * قیمت=${s.lastPrice} (${String.format("%+.2f", s.lastChangePct)}٪) | امتیاز ارزندگی=${s.signal.score}/100 (${s.signal.convictionGrade})")
            appendLine("  * قدرت خریدار=${String.format("%.2f", s.clientFlow.buyerPowerRatio)} | خالص حقیقی=${s.clientFlow.netIndividualMoneyRial / 10_000_000L} م.ت")
            appendLine("  * P/E=${s.computedPe?.let { String.format("%.1f", it) } ?: "نامشخص"} | R:R=${String.format("%.2f", s.signal.riskRewardRatio)} | پامپ=${s.pumpScore}٪ | دامپ=${s.dumpScore}٪")
        }
    }
}

/**
 * Fallback placeholder kept only for non-Firebase unit testing or environments without Firebase.
 */
class PlaceholderAiAnalysisRepository : AiAnalysisRepository {
    override val isLiveGeminiConnected: Boolean = false

    override fun streamMarketBriefing(
        overview: MarketOverview,
        topSignals: List<StockSnapshot>,
        pumpAlerts: List<StockSnapshot>,
        dumpAlerts: List<StockSnapshot>
    ): Flow<String> = flow {
        emit(generateMarketBriefing(overview, topSignals, pumpAlerts, dumpAlerts))
    }

    override fun streamSymbolAnalysis(
        analysis: StockFullAnalysis,
        userQuestion: String?
    ): Flow<String> = flow {
        emit(analyzeSymbolWithAi(analysis, userQuestion))
    }

    override fun streamSymbolChatReply(
        analysis: StockFullAnalysis,
        history: List<AiChatTurn>,
        userMessage: String
    ): Flow<String> = flow {
        emit(analyzeSymbolWithAi(analysis, userMessage))
    }

    override fun streamChartImageAnalysis(
        bitmap: Bitmap,
        symbol: String,
        userQuestion: String?
    ): Flow<String> = flow {
        delay(250)
        emit("[نمونه تحلیل تصویر چارت $symbol (${bitmap.width}x${bitmap.height})]\n• برای تحلیل بصری واقعی الگوهای چارت توسط Gemini، از اتصال فعال Firebase AI Logic استفاده کنید.")
    }

    override fun streamPeerComparison(
        first: StockSnapshot,
        second: StockSnapshot
    ): Flow<String> = flow {
        emit(compareSymbolsWithAi(first, second))
    }

    override suspend fun generateMarketBriefing(
        overview: MarketOverview,
        topSignals: List<StockSnapshot>,
        pumpAlerts: List<StockSnapshot>,
        dumpAlerts: List<StockSnapshot>
    ): String {
        delay(350)
        val topPick = topSignals.firstOrNull()
        val topPump = pumpAlerts.firstOrNull()
        val topDump = dumpAlerts.firstOrNull()
        val flowText = if (overview.netMarketIndividualFlowRial >= 0) "ورود نقدینگی حقیقی" else "خروج نقدینگی حقیقی"

        return buildString {
            appendLine("[پاسخ نمونه هوش مصنوعی — تحلیلگر کمّی]")
            appendLine("• وضعیت کلی بازار: شاخص کل در سطح ${String.format("%,.0f", overview.totalIndex)} (${String.format("%+.2f", overview.totalIndexChangePct)}٪) و جریان پول نشان‌دهنده $flowText است.")
            if (topPick != null) {
                appendLine("• برترین نماد ارزنده چندبعدی: نماد «${topPick.symbol}» با امتیاز تجمیعی ${topPick.signal.score}/100 و قدرت خریدار ${String.format("%.2f", topPick.clientFlow.buyerPowerRatio)}.")
            }
            if (topPump != null) {
                appendLine("• هشدار پامپ پیش از وقوع: نماد «${topPump.symbol}» با احتمال ${topPump.pumpScore}٪ (نشانه‌های انباشت و حجم مشکوک).")
            }
            if (topDump != null) {
                appendLine("• هشدار دامپ و ریسک خروج: نماد «${topDump.symbol}» با ریسک ${topDump.dumpScore}٪.")
            }
            append("• توصیه مدیریت سرمایه: حد ضرر را زیر حمایت معتبر S1 رعایت کرده و پیش از ورود به صف‌های هیجانی، سرانه خریدار را پایش کنید.")
        }
    }

    override suspend fun analyzeSymbolWithAi(
        analysis: StockFullAnalysis,
        userQuestion: String?
    ): String {
        delay(350)
        val s = analysis.snapshot
        val ind = analysis.indicators
        val sig = analysis.signal
        return buildString {
            appendLine("[پاسخ نمونه هوش مصنوعی برای نماد ${s.symbol}]")
            if (!userQuestion.isNullOrBlank()) {
                appendLine("پرسش شما: «$userQuestion»")
            }
            appendLine("• جمع‌بندی ارزندگی: ${sig.signalType.titleFa} با امتیاز ${sig.score}/100 (رتبه ${sig.convictionGrade} | رتبه گروه: ${if (s.sectorRank > 0) s.sectorRank else "-"}). ")
            appendLine("• وضعیت اندیکاتورها: RSI=${String.format("%.1f", ind.rsi14)} | MFI=${String.format("%.1f", ind.mfi14)} | ADX=${String.format("%.1f", ind.adx14)} | پهنای بولینگر=${String.format("%.1f", ind.bollingerBandwidthPct)}٪.")
            appendLine("• تابلوخوانی و جریان پول: قدرت خریدار حقیقی ${String.format("%.2f", s.clientFlow.buyerPowerRatio)} و نسبت تقاضا به عرضه عمق بازار ${String.format("%.2f", s.orderBookBidAskRatio)}x.")
            analysis.multiDayFlow?.let { mdf ->
                appendLine("• روند چندروزه نقدینگی: ${mdf.trendLabel} (میانگین ۳ روزه قدرت خریدار: ${String.format("%.2f", mdf.avgBuyerPower3D)}).")
            }
            analysis.backtest?.takeIf { it.totalTrades > 0 }?.let { bt ->
                appendLine("• نتیجه بک‌تست تاریخی: نرخ برد ${String.format("%.0f", bt.winRatePct)}٪ در ${bt.totalTrades} معامله (${bt.evaluatedDays} روز).")
            }
            analysis.codalNotices.firstOrNull()?.let { notice ->
                appendLine("• آخرین اطلاعیه: ${notice.title} (${notice.publishDateTime}).")
            }
            appendLine("• سناریوی معاملاتی پیشنهادی: محدوده ورود ${s.lastPrice} ریال، حد ضرر ${sig.stopLoss} ریال، هدف اول ${sig.target1} ریال (نسبت ریسک به ریوارد ${String.format("%.2f", sig.riskRewardRatio)}).")
        }
    }

    override suspend fun compareSymbolsWithAi(
        first: StockSnapshot,
        second: StockSnapshot
    ): String {
        delay(350)
        val winner = if (first.signal.score >= second.signal.score) first else second
        val loser = if (winner.insCode == first.insCode) second else first
        return buildString {
            appendLine("[پاسخ نمونه هوش مصنوعی — مقایسه ${first.symbol} با ${second.symbol}]")
            appendLine("• برتری امتیاز کل: «${winner.symbol}» (${winner.signal.score}/100 | اعتبار ${winner.signal.convictionGrade}) در مقابل «${loser.symbol}» (${loser.signal.score}/100 | اعتبار ${loser.signal.convictionGrade}).")
            appendLine("• جریان پول هوشمند: قدرت خریدار ${first.symbol}=${String.format("%.2f", first.clientFlow.buyerPowerRatio)} در برابر ${second.symbol}=${String.format("%.2f", second.clientFlow.buyerPowerRatio)}.")
            val pe1 = first.computedPe?.let { String.format("%.1f", it) } ?: "--"
            val pe2 = second.computedPe?.let { String.format("%.1f", it) } ?: "--"
            appendLine("• ارزش‌گذاری P/E و ریسک به ریوارد: ${first.symbol} (P/E=$pe1, R:R=${String.format("%.1f", first.signal.riskRewardRatio)}) vs ${second.symbol} (P/E=$pe2, R:R=${String.format("%.1f", second.signal.riskRewardRatio)}).")
            append("• نتیجه‌گیری مقایسه‌ای: در شرایط فعلی تابلو، «${winner.symbol}» به دلیل برتری برآیند نقدینگی و ساختار ارزندگی گزینه کم‌ریسک‌تری برای اولویت بررسی است.")
        }
    }
}
