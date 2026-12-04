package com.example.data.ai

import com.example.model.MarketOverview
import com.example.model.StockFullAnalysis
import com.example.model.StockSnapshot
import kotlinx.coroutines.delay

interface AiAnalysisRepository {
    val isLiveGeminiConnected: Boolean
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

/**
 * Sample / Placeholder AI implementation used when Firebase AI Logic setup was declined.
 * Formats deterministic quantitative commentary clearly labeled as sample AI output so
 * no hardcoded API keys or direct Gemini REST calls are embedded.
 */
class PlaceholderAiAnalysisRepository : AiAnalysisRepository {
    override val isLiveGeminiConnected: Boolean = false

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
                appendLine("• برترین سیگنال تکنیکال/تابلو: نماد «${topPick.symbol}» با امتیاز تجمیعی ${topPick.signal.score}/100 و قدرت خریدار ${String.format("%.2f", topPick.clientFlow.buyerPowerRatio)}.")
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
            appendLine("• جمع‌بندی سیگنال: ${sig.signalType.titleFa} با امتیاز ${sig.score}/100 (اعتبار ${sig.convictionGrade} | رتبه گروه: ${if (s.sectorRank > 0) s.sectorRank else "-"}). ")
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
            append("• نتیجه‌گیری مقایسه‌ای: در شرایط فعلی تابلو، «${winner.symbol}» به دلیل برتری برآیند نقدینگی و ساختار سیگنال گزینه کم‌ریسک‌تری برای اولویت بررسی است.")
        }
    }
}

