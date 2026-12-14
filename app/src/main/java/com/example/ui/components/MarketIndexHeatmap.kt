package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.SignalAndRadarEngine
import com.example.model.MarketOverview
import com.example.model.SectorRotationStat
import com.example.model.StockSnapshot
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.VazirmatnFamily
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class HeatmapScopeMode(val titleFa: String) {
    SECTORS("صنایع شاخص"),
    INDEX_LEADERS("شاخص‌سازان")
}

data class HeatmapCellInput(
    val id: String,
    val title: String,
    val subtitle: String,
    val changePct: Double,
    val weightValue: Double,
    val valueRial: Long,
    val netFlowRial: Long,
    val sectorName: String,
    val isSectorNode: Boolean,
    val stockRef: StockSnapshot? = null
)

data class HeatmapCellRect(
    val input: HeatmapCellInput,
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
)

/**
 * Pure-Kotlin Squarified Treemap layout (Bruls, Huizing, van Wijk) so every cell's area
 * is strictly proportional to market weight/value while minimizing stretched slivers.
 */
object SquarifiedTreemapLayout {

    fun layout(
        items: List<HeatmapCellInput>,
        boundsWidth: Float,
        boundsHeight: Float
    ): List<HeatmapCellRect> {
        if (items.isEmpty() || boundsWidth <= 1f || boundsHeight <= 1f) return emptyList()

        val sorted = items
            .filter { it.weightValue > 0.0 }
            .sortedByDescending { it.weightValue }
        if (sorted.isEmpty()) return emptyList()

        val totalWeight = sorted.sumOf { it.weightValue }.coerceAtLeast(1.0)
        val totalArea = boundsWidth.toDouble() * boundsHeight.toDouble()
        val scaledAreas = sorted.map { ((it.weightValue / totalWeight) * totalArea).coerceAtLeast(1.0) }

        val result = ArrayList<HeatmapCellRect>(sorted.size)
        var rx = 0.0
        var ry = 0.0
        var rw = boundsWidth.toDouble()
        var rh = boundsHeight.toDouble()

        val currentRow = mutableListOf<Pair<HeatmapCellInput, Double>>()

        fun worstRatio(row: List<Pair<HeatmapCellInput, Double>>, sideLength: Double): Double {
            if (row.isEmpty() || sideLength <= 0.0) return Double.MAX_VALUE
            val sumArea = row.sumOf { it.second }
            val maxArea = row.maxOf { it.second }
            val minArea = row.minOf { it.second }.coerceAtLeast(0.0001)
            val s2 = sideLength * sideLength
            return max(
                (s2 * maxArea) / (sumArea * sumArea),
                (sumArea * sumArea) / (s2 * minArea)
            )
        }

        fun commitRow(row: List<Pair<HeatmapCellInput, Double>>) {
            if (row.isEmpty() || rw <= 0.0 || rh <= 0.0) return
            val rowArea = row.sumOf { it.second }
            if (rw >= rh) {
                val stripWidth = (rowArea / rh).coerceIn(0.0, rw)
                var curY = ry
                row.forEachIndexed { idx, (item, area) ->
                    val cellH = if (idx == row.lastIndex) {
                        (ry + rh - curY).coerceAtLeast(0.0)
                    } else {
                        (area / stripWidth.coerceAtLeast(0.0001)).coerceIn(0.0, ry + rh - curY)
                    }
                    result.add(
                        HeatmapCellRect(
                            input = item,
                            left = rx.toFloat(),
                            top = curY.toFloat(),
                            width = stripWidth.toFloat(),
                            height = cellH.toFloat()
                        )
                    )
                    curY += cellH
                }
                rx += stripWidth
                rw = (rw - stripWidth).coerceAtLeast(0.0)
            } else {
                val stripHeight = (rowArea / rw).coerceIn(0.0, rh)
                var curX = rx
                row.forEachIndexed { idx, (item, area) ->
                    val cellW = if (idx == row.lastIndex) {
                        (rx + rw - curX).coerceAtLeast(0.0)
                    } else {
                        (area / stripHeight.coerceAtLeast(0.0001)).coerceIn(0.0, rx + rw - curX)
                    }
                    result.add(
                        HeatmapCellRect(
                            input = item,
                            left = curX.toFloat(),
                            top = ry.toFloat(),
                            width = cellW.toFloat(),
                            height = stripHeight.toFloat()
                        )
                    )
                    curX += cellW
                }
                ry += stripHeight
                rh = (rh - stripHeight).coerceAtLeast(0.0)
            }
        }

        for (i in sorted.indices) {
            val candidate = sorted[i] to scaledAreas[i]
            val shortSide = min(rw, rh).coerceAtLeast(1.0)
            if (currentRow.isEmpty()) {
                currentRow.add(candidate)
            } else {
                val currentWorst = worstRatio(currentRow, shortSide)
                val nextRow = currentRow + candidate
                val nextWorst = worstRatio(nextRow, shortSide)
                if (nextWorst <= currentWorst) {
                    currentRow.add(candidate)
                } else {
                    commitRow(currentRow)
                    currentRow.clear()
                    currentRow.add(candidate)
                }
            }
        }
        if (currentRow.isNotEmpty()) {
            commitRow(currentRow)
        }
        return result
    }
}

object MarketHeatmapPalette {
    private val deepBear = Color(0xFFB91C1C)
    private val midBear = Color(0xFFDC2626)
    private val lightBear = Color(0xFFEF4444)
    private val neutralSlate = Color(0xFF334155)
    private val lightBull = Color(0xFF22C55E)
    private val midBull = Color(0xFF16A34A)
    private val deepBull = Color(0xFF15803D)

    fun colorForChangePct(changePct: Double): Color {
        val clamped = changePct.coerceIn(-4.0, 4.0)
        return when {
            clamped <= -2.0 -> lerp(midBear, deepBear, ((-clamped - 2.0) / 2.0).toFloat())
            clamped <= -0.4 -> lerp(lightBear, midBear, ((-clamped - 0.4) / 1.6).toFloat())
            clamped < 0.0 -> lerp(neutralSlate, lightBear, (-clamped / 0.4).toFloat())
            clamped < 0.4 -> lerp(neutralSlate, lightBull, (clamped / 0.4).toFloat())
            clamped < 2.0 -> lerp(lightBull, midBull, ((clamped - 0.4) / 1.6).toFloat())
            else -> lerp(midBull, deepBull, ((clamped - 2.0) / 2.0).toFloat())
        }
    }

    val legendStops: List<Pair<String, Color>> = listOf(
        "-۳٪↓" to deepBear,
        "-۱.۵٪" to midBear,
        "۰٪" to neutralSlate,
        "+۱.۵٪" to midBull,
        "+۳٪↑" to deepBull
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarketIndexHeatmapCard(
    overview: MarketOverview,
    sectors: List<SectorRotationStat>,
    stocks: List<StockSnapshot>,
    selectedSector: String?,
    onSelectSector: (String?) -> Unit,
    onOpenSymbol: (StockSnapshot) -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    var scopeMode by remember {
        mutableStateOf(if (sectors.size >= 3) HeatmapScopeMode.SECTORS else HeatmapScopeMode.INDEX_LEADERS)
    }
    var inspectedCell by remember { mutableStateOf<HeatmapCellInput?>(null) }

    val activeNodes = remember(sectors, stocks, selectedSector, scopeMode) {
        if (scopeMode == HeatmapScopeMode.SECTORS && selectedSector == null && sectors.isNotEmpty()) {
            sectors
                .sortedByDescending { it.totalValueRial.coerceAtLeast(1L) }
                .take(14)
                .map { sec ->
                    HeatmapCellInput(
                        id = "sec_${sec.sectorName}",
                        title = sec.sectorName,
                        subtitle = "${sec.bullishCount}/${sec.symbolCount} مثبت",
                        changePct = sec.avgChangePct,
                        weightValue = sec.totalValueRial.coerceAtLeast(100_000_000L).toDouble(),
                        valueRial = sec.totalValueRial,
                        netFlowRial = sec.netSmartMoneyRial,
                        sectorName = sec.sectorName,
                        isSectorNode = true
                    )
                }
        } else {
            val pool = if (selectedSector != null) {
                stocks.filter { it.sectorName == selectedSector }
            } else {
                stocks
            }
            pool
                .sortedByDescending { max(it.valueRial, it.marketCapRial / 40L).coerceAtLeast(1L) }
                .take(28)
                .map { stock ->
                    val weight = max(stock.valueRial, stock.marketCapRial / 50L).coerceAtLeast(1_000_000L).toDouble()
                    val effChg = if (stock.lastChangePct != 0.0) stock.lastChangePct else stock.closingChangePct
                    HeatmapCellInput(
                        id = stock.insCode,
                        title = stock.symbol,
                        subtitle = TseFormatter.marketValueCompact(stock.valueRial),
                        changePct = effChg,
                        weightValue = weight,
                        valueRial = stock.valueRial,
                        netFlowRial = stock.clientFlow.netIndividualMoneyRial,
                        sectorName = stock.sectorName,
                        isSectorNode = false,
                        stockRef = stock
                    )
                }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, fin.border, RoundedCornerShape(18.dp))
            .testTag("market_index_heatmap_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            Brush.linearGradient(colors = listOf(fin.brandHeader, fin.brandHeaderEnd))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.GridView,
                        contentDescription = "نقشه حرارتی شاخص بازار",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "نقشه حرارتی شاخص بازار (Index Heatmap)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (selectedSector != null) {
                            "زوم صنعت $selectedSector • مساحت بر اساس ارزش معاملات"
                        } else {
                            "نمایش یک‌نگاه عملکرد شاخص و وزن معاملاتی بازار"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Index Headline Chips + Mode Switcher
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IndexHeatHeadlinePill(
                    label = "شاخص کل",
                    valueText = if (overview.totalIndex > 0.0) TseFormatter.price(overview.totalIndex) else "--",
                    changePct = overview.totalIndexChangePct,
                    isPositive = overview.totalIndexChange >= 0.0
                )
                IndexHeatHeadlinePill(
                    label = "هم‌وزن",
                    valueText = if (overview.equalWeightedIndex > 0.0) TseFormatter.price(overview.equalWeightedIndex) else "--",
                    changePct = overview.equalWeightedChangePct,
                    isPositive = overview.equalWeightedChange >= 0.0
                )
                HeatmapScopeMode.entries.forEach { mode ->
                    val selected = scopeMode == mode && selectedSector == null
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (selectedSector != null) onSelectSector(selectedSector)
                            scopeMode = mode
                            inspectedCell = null
                        },
                        shape = RoundedCornerShape(50),
                        label = {
                            Text(
                                text = mode.titleFa,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = fin.brandHeader,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("heatmap_mode_${mode.name.lowercase()}")
                    )
                }
                if (selectedSector != null) {
                    FilterChip(
                        selected = true,
                        onClick = {
                            onSelectSector(selectedSector)
                            inspectedCell = null
                        },
                        shape = RoundedCornerShape(50),
                        label = {
                            Text("همه صنایع ×", style = MaterialTheme.typography.labelSmall)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = fin.bearish,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("heatmap_clear_sector")
                    )
                }
            }

            // Squarified Treemap Canvas + Interactive Compose Tile Overlays
            if (activeNodes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "در انتظار دریافت داده‌های شاخص برای ترسیم نقشه حرارتی...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val density = LocalDensity.current
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0B1220))
                        .padding(3.dp)
                ) {
                    val mapHeightDp = if (maxWidth >= 600.dp) 320.dp else 268.dp
                    val widthPx = with(density) { maxWidth.toPx() }
                    val heightPx = with(density) { mapHeightDp.toPx() }

                    val rects = remember(activeNodes, widthPx, heightPx) {
                        SquarifiedTreemapLayout.layout(
                            items = activeNodes,
                            boundsWidth = widthPx,
                            boundsHeight = heightPx
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(mapHeightDp)
                            .testTag("market_index_heatmap_canvas")
                    ) {
                        val gapPx = with(density) { 2.dp.toPx() }
                        val cornerPx = with(density) { 6.dp.toPx() }
                        val selectedBorderPx = with(density) { 2.dp.toPx() }

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            rects.forEach { cell ->
                                val w = (cell.width - gapPx).coerceAtLeast(1f)
                                val h = (cell.height - gapPx).coerceAtLeast(1f)
                                val x = cell.left + gapPx / 2f
                                val y = cell.top + gapPx / 2f
                                val baseColor = MarketHeatmapPalette.colorForChangePct(cell.input.changePct)
                                val topTint = lerp(baseColor, Color.White, 0.14f)
                                val bottomShade = lerp(baseColor, Color.Black, 0.22f)

                                drawRoundRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(topTint, baseColor, bottomShade),
                                        startY = y,
                                        endY = y + h
                                    ),
                                    topLeft = Offset(x, y),
                                    size = Size(w, h),
                                    cornerRadius = CornerRadius(cornerPx, cornerPx)
                                )

                                val isInspected = inspectedCell?.id == cell.input.id ||
                                    (cell.input.isSectorNode && selectedSector == cell.input.sectorName)
                                drawRoundRect(
                                    color = if (isInspected) Color.White else Color.White.copy(alpha = 0.14f),
                                    topLeft = Offset(x, y),
                                    size = Size(w, h),
                                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                                    style = Stroke(width = if (isInspected) selectedBorderPx else 1f)
                                )
                            }
                        }

                        rects.forEach { cell ->
                            val wDp = with(density) { cell.width.toDp() }
                            val hDp = with(density) { cell.height.toDp() }
                            val cellItem = cell.input
                            val cellDescription = "${cellItem.title} ${TseFormatter.percent(cellItem.changePct)}"

                            Box(
                                modifier = Modifier
                                    .absoluteOffset {
                                        IntOffset(
                                            cell.left.roundToInt(),
                                            cell.top.roundToInt()
                                        )
                                    }
                                    .size(width = wDp, height = hDp)
                                    .padding(1.5.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .semantics { contentDescription = cellDescription }
                                    .clickable {
                                        inspectedCell = cellItem
                                        if (cellItem.isSectorNode) {
                                            onSelectSector(cellItem.sectorName)
                                        }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    wDp >= 92.dp && hDp >= 66.dp -> {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = cellItem.title,
                                                style = MaterialTheme.typography.labelMedium,
                                                lineHeight = 16.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                            Text(
                                                text = TseFormatter.percent(cellItem.changePct),
                                                fontFamily = VazirmatnFamily,
                                                fontSize = 10.5.sp,
                                                lineHeight = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                            Text(
                                                text = cellItem.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 9.sp,
                                                lineHeight = 14.sp,
                                                color = Color.White.copy(alpha = 0.88f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    wDp >= 54.dp && hDp >= 40.dp -> {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = cellItem.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 10.sp,
                                                lineHeight = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                            Text(
                                                text = TseFormatter.percent(cellItem.changePct),
                                                fontFamily = VazirmatnFamily,
                                                fontSize = 9.5.sp,
                                                lineHeight = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White.copy(alpha = 0.94f),
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                    wDp >= 32.dp && hDp >= 22.dp -> {
                                        Text(
                                            text = cellItem.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 8.5.sp,
                                            lineHeight = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Inspected Cell Action Strip
            AnimatedVisibility(
                visible = inspectedCell != null,
                enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                inspectedCell?.let { selected ->
                    val cellColor = MarketHeatmapPalette.colorForChangePct(selected.changePct)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(cellColor.copy(alpha = 0.14f))
                            .border(1.dp, cellColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .testTag("heatmap_inspected_bar"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selected.title} (${TseFormatter.percent(selected.changePct)})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "ارزش: ${TseFormatter.marketValueCompact(selected.valueRial)} • پول حقیقی: ${SignalAndRadarEngine.formatTomansShort(selected.netFlowRial / 10_000_000.0)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        selected.stockRef?.let { stock ->
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .background(fin.blueSurface)
                                    .clickable { onOpenSymbol(stock) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("heatmap_open_symbol_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "تحلیل",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = fin.blueAccent
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                    contentDescription = "تحلیل ${stock.symbol}",
                                    tint = fin.blueAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { inspectedCell = null },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "بستن پیش‌نمایش",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // 5-Step Heat Scale Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "مقیاس بازدهی:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MarketHeatmapPalette.legendStops.forEach { (label, col) ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(col)
                            )
                            Text(
                                text = TseFormatter.toPersianDigits(label),
                                fontFamily = VazirmatnFamily,
                                fontSize = 9.sp,
                                lineHeight = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun IndexHeatHeadlinePill(
    label: String,
    valueText: String,
    changePct: Double,
    isPositive: Boolean
) {
    val fin = LocalFinancialColors.current
    val accent = if (isPositive) fin.bullish else fin.bearish
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = 0.11f))
            .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = TseFormatter.toPersianDigits(valueText),
            fontFamily = VazirmatnFamily,
            fontSize = 10.5.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = TseFormatter.percent(changePct),
            fontFamily = VazirmatnFamily,
            fontSize = 10.5.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1,
            softWrap = false
        )
    }
}
