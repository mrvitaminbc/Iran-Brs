package com.example.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.domain.PositionSizingCalculator
import com.example.domain.SignalAndRadarEngine
import com.example.model.SignalType
import com.example.model.StockFullAnalysis
import com.example.ui.components.TseFormatter
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

object ChartSnapshotSharer {

    private const val WIDTH = 1080
    private const val HEIGHT = 1320
    private const val CACHE_SUBDIR = "shared_charts"

    fun shareSymbolAnalysisCard(context: Context, analysis: StockFullAnalysis): Result<Uri> = runCatching {
        val outFile = writeAnalysisPngToCache(context, analysis)
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, outFile)

        val shareText = buildString {
            append("تحلیل تکنیکال و تابلوخوانی ${analysis.snapshot.symbol} (${analysis.snapshot.name})\n")
            append("قیمت: ${TseFormatter.price(analysis.snapshot.lastPrice)} ریال (${TseFormatter.percent(analysis.snapshot.lastChangePct)})\n")
            append("برآیند ارزندگی: ${analysis.signal.signalType.titleFa} • امتیاز ${analysis.signal.score}/100 (رتبه ${analysis.signal.convictionGrade})\n")
            append("محدوده بررسی: ${TseFormatter.price(analysis.signal.entryPrice)} | حمایت ریسک: ${TseFormatter.price(analysis.signal.stopLoss)} | هدف برآوردی: ${TseFormatter.price(analysis.signal.target1)}")
        }

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, shareText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, "اشتراک‌گذاری تحلیل ${analysis.snapshot.symbol}").apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
        uri
    }

    fun writeAnalysisPngToCache(context: Context, analysis: StockFullAnalysis): File {
        val dir = File(context.cacheDir, CACHE_SUBDIR).apply { mkdirs() }
        pruneOldSnapshots(dir)
        val safeSym = analysis.snapshot.symbol.replace(Regex("[^\\p{L}\\p{N}_-]"), "_").ifBlank { "symbol" }
        val file = File(dir, "tse_analysis_${safeSym}_${System.currentTimeMillis()}.png")
        val bitmap = renderAnalysisCardBitmap(analysis)
        try {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 96, out)
                out.flush()
            }
        } finally {
            bitmap.recycle()
        }
        return file
    }

    private fun pruneOldSnapshots(dir: File) {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
        files.drop(6).forEach { runCatching { it.delete() } }
    }

    fun renderAnalysisCardBitmap(analysis: StockFullAnalysis): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgDark = Color.parseColor("#0B111E")
        val cardSurface = Color.parseColor("#131C2E")
        val borderCol = Color.parseColor("#253450")
        val cyan = Color.parseColor("#38BDF8")
        val bull = Color.parseColor("#10B981")
        val bear = Color.parseColor("#EF4444")
        val warn = Color.parseColor("#F59E0B")
        val purple = Color.parseColor("#A855F7")
        val textPrimary = Color.parseColor("#F8FAFC")
        val textMuted = Color.parseColor("#94A3B8")

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(),
                Color.parseColor("#080D17"),
                Color.parseColor("#0E1729"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bgPaint)

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardSurface }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderCol
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }

        val s = analysis.snapshot
        val sig = analysis.signal
        val ind = analysis.indicators
        val isBull = sig.signalType == SignalType.BUY || sig.signalType == SignalType.STRONG_BUY
        val sigColor = if (isBull) bull else if (sig.signalType == SignalType.NEUTRAL) warn else bear

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 24f
            textAlign = Paint.Align.RIGHT
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 22f
            textAlign = Paint.Align.RIGHT
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 28f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }

        // Top Brand Strip
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cyan
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("نبض بورس تهران • کارت خلاصه تحلیل", WIDTH - 56f, 68f, brandPaint)
        val stampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 22f
            textAlign = Paint.Align.LEFT
        }
        val stamp = listOf(s.lastUpdateDate, s.lastUpdateTime).filter { it.isNotBlank() }.joinToString("  ")
        canvas.drawText(stamp.ifBlank { "تحلیل لحظه‌ای" }, 56f, 68f, stampPaint)

        // Header Card
        val headerRect = RectF(48f, 96f, WIDTH - 48f, 290f)
        canvas.drawRoundRect(headerRect, 24f, 24f, cardPaint)
        canvas.drawRoundRect(headerRect, 24f, 24f, borderPaint)

        canvas.drawText("${s.symbol}  •  ${s.macroBetaKind.shortFa}", WIDTH - 76f, 158f, titlePaint)
        canvas.drawText("${s.name}  |  ${s.sectorName}", WIDTH - 76f, 200f, subtitlePaint)

        val priceStr = "${TseFormatter.price(s.lastPrice)} ریال"
        valuePaint.color = textPrimary
        valuePaint.textSize = 38f
        canvas.drawText(priceStr, 76f, 160f, valuePaint)

        valuePaint.color = if (s.lastChangePct >= 0) bull else bear
        valuePaint.textSize = 28f
        canvas.drawText(TseFormatter.percent(s.lastChangePct), 76f, 202f, valuePaint)

        // Signal badge pill inside header
        val sigText = "${sig.signalType.titleFa}  |  ارزندگی ${sig.score}/100  |  رتبه ${sig.convictionGrade}"
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(45, Color.red(sigColor), Color.green(sigColor), Color.blue(sigColor)) }
        val pillRect = RectF(76f, 224f, WIDTH - 76f, 270f)
        canvas.drawRoundRect(pillRect, 14f, 14f, pillPaint)
        val sigTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sigColor
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(sigText, WIDTH / 2f, 256f, sigTextPaint)

        // 4-Pillar Score Card
        val pillarRect = RectF(48f, 312f, WIDTH - 48f, 456f)
        canvas.drawRoundRect(pillarRect, 24f, 24f, cardPaint)
        canvas.drawRoundRect(pillarRect, 24f, 24f, borderPaint)

        val pillars = listOf(
            Triple("تکنیکال", sig.technicalScore, cyan),
            Triple("پول هوشمند", sig.smartMoneyScore, bull),
            Triple("جهش حجم", sig.volumeSurgeScore, warn),
            Triple("بنیادی", sig.fundamentalScore, purple)
        )
        val colW = (WIDTH - 144f) / 4f
        pillars.forEachIndexed { i, (label, sc, col) ->
            val xLeft = 72f + i * colW + 10f
            val xRight = xLeft + colW - 20f
            val pCenter = (xLeft + xRight) / 2f

            val centerLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textMuted
                textSize = 21f
                textAlign = Paint.Align.CENTER
            }
            val centerVal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = col
                textSize = 30f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(label, pCenter, 356f, centerLabel)
            canvas.drawText("$sc", pCenter, 396f, centerVal)

            val trackRect = RectF(xLeft, 416f, xRight, 428f)
            val fillWidth = (xRight - xLeft) * (sc.coerceIn(0, 100) / 100f)
            val fillRect = RectF(xLeft, 416f, xLeft + fillWidth, 428f)
            canvas.drawRoundRect(trackRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = borderCol })
            canvas.drawRoundRect(fillRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col })
        }

        // Price Chart + Trade Plan Lines Card
        val chartCard = RectF(48f, 478f, WIDTH - 48f, 840f)
        canvas.drawRoundRect(chartCard, 24f, 24f, cardPaint)
        canvas.drawRoundRect(chartCard, 24f, 24f, borderPaint)

        val chartTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cyan
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("مسیر قیمت + نقشه ورود، حد ضرر و اهداف قیمتی", WIDTH - 76f, 518f, chartTitle)

        val plotLeft = 76f
        val plotRight = WIDTH - 76f
        val plotTop = 542f
        val plotBottom = 760f
        val recentCandles = analysis.candles.takeLast(45)
        if (recentCandles.size >= 2) {
            var minP = recentCandles.minOf { it.low }
            var maxP = recentCandles.maxOf { it.high }
            val levels = listOf(
                Triple("T2", sig.target2.toDouble(), cyan),
                Triple("T1", sig.target1.toDouble(), bull),
                Triple("ورود", sig.entryPrice.toDouble(), textPrimary),
                Triple("SL", sig.stopLoss.toDouble(), bear)
            )
            levels.filter { it.second > 0.0 && it.second in (minP * 0.7)..(maxP * 1.3) }
                .forEach { (_, p, _) ->
                    minP = min(minP, p)
                    maxP = max(maxP, p)
                }
            val span = (maxP - minP).takeIf { it > 0.0 } ?: 1.0
            fun priceToY(p: Double): Float {
                val norm = ((p - minP) / span).toFloat().coerceIn(0f, 1f)
                return plotBottom - norm * (plotBottom - plotTop)
            }

            // Dashed Trade Plan lines
            val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.2f
                pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
            }
            levels.filter { it.second in minP..maxP }.forEach { (lbl, p, col) ->
                val y = priceToY(p)
                dashPaint.color = Color.argb(180, Color.red(col), Color.green(col), Color.blue(col))
                canvas.drawLine(plotLeft, y, plotRight, y, dashPaint)
                val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = col
                    textSize = 18f
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    textAlign = Paint.Align.LEFT
                }
                canvas.drawText("$lbl ${TseFormatter.price(p)}", plotLeft + 4f, y - 6f, lblPaint)
            }

            // Price Curve
            val stepX = (plotRight - plotLeft) / (recentCandles.size - 1).coerceAtLeast(1)
            val linePath = Path()
            val fillPath = Path()
            recentCandles.forEachIndexed { idx, c ->
                val x = plotLeft + idx * stepX
                val y = priceToY(c.close)
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, plotBottom)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(plotRight, plotBottom)
            fillPath.close()

            val areaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, plotTop, 0f, plotBottom,
                    Color.argb(80, 56, 189, 248),
                    Color.argb(0, 56, 189, 248),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(fillPath, areaPaint)
            canvas.drawPath(linePath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = cyan
                style = Paint.Style.STROKE
                strokeWidth = 4f
                strokeCap = Paint.Cap.ROUND
            })
        }

        // Trade levels summary strip inside chart card
        val atrStop = if (ind.atr14 > 0.0) {
            PositionSizingCalculator.calculatePlan(1_000_000_000L, 2.0, sig.entryPrice, sig.stopLoss, sig.target1, sig.target2, atr14 = ind.atr14).atrTrailingStopPrice
        } else 0L
        val levelsRow = "ورود: ${TseFormatter.price(sig.entryPrice)}   •   SL: ${TseFormatter.price(sig.stopLoss)}   •   T1: ${TseFormatter.price(sig.target1)}   •   T2: ${TseFormatter.price(sig.target2)}" +
            if (atrStop > 0L) "   •   ATR Stop: ${TseFormatter.price(atrStop)}" else ""
        val centerStrip = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 20f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(levelsRow, WIDTH / 2f, 812f, centerStrip)

        // Smart Money, Indicators & Codal Card
        val infoRect = RectF(48f, 862f, WIDTH - 48f, 1218f)
        canvas.drawRoundRect(infoRect, 24f, 24f, cardPaint)
        canvas.drawRoundRect(infoRect, 24f, 24f, borderPaint)

        val netMT = s.clientFlow.netIndividualMoneyRial / 10_000_000.0
        val kpiText = "قدرت خریدار: ${TseFormatter.decimal(s.clientFlow.buyerPowerRatio)}x   |   خالص حقیقی: ${SignalAndRadarEngine.formatTomansShort(netMT)}   |   RSI: ${TseFormatter.decimal(ind.rsi14, 1)}   |   ADX: ${TseFormatter.decimal(ind.adx14, 1)}"
        val kpiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cyan
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(kpiText, WIDTH / 2f, 912f, kpiPaint)

        var yLine = 964f
        val reasonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 22f
            textAlign = Paint.Align.RIGHT
        }
        val bulletLines = buildList {
            analysis.dividendSummary?.highlightLabelFa?.let { add("رویداد/سود نقدی: $it") }
            sig.historicalWinRatePct?.let { add("اعتبار تاریخی الگوهای این نماد: نرخ برد ${TseFormatter.decimal(it, 0)}٪") }
            addAll(sig.reasons.take(4))
        }.take(5)

        bulletLines.forEach { line ->
            val trimmed = if (line.length > 74) line.take(72) + "…" else line
            canvas.drawText("• $trimmed", WIDTH - 76f, yLine, reasonPaint)
            yLine += 44f
        }

        // Footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 20f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "تولیدشده با ابزار تحلیل بورس تهران (TseSignal) • صرفاً جهت بررسی آماری، غیرتوصیه خرید یا فروش",
            WIDTH / 2f,
            HEIGHT - 44f,
            footerPaint
        )

        return bitmap
    }
}
