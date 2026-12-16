package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Api
import androidx.compose.material.icons.outlined.FilterAltOff
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalFinancialColors
import kotlinx.coroutines.delay

/**
 * Smooth directional transition for tab and sub-tab switches (RTL aware).
 */
fun directionalTabTransition(
    isForward: Boolean,
    isRtl: Boolean = true
): ContentTransform {
    val enterSign = when {
        isRtl && isForward -> -1
        isRtl && !isForward -> 1
        !isRtl && isForward -> 1
        else -> -1
    }
    return (slideInHorizontally(
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        initialOffsetX = { fullWidth -> (fullWidth * 0.14f).toInt() * enterSign }
    ) + fadeIn(
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
    ) + scaleIn(
        initialScale = 0.975f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
    )).togetherWith(
        slideOutHorizontally(
            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
            targetOffsetX = { fullWidth -> -(fullWidth * 0.10f).toInt() * enterSign }
        ) + fadeOut(
            animationSpec = tween(durationMillis = 170, easing = FastOutSlowInEasing)
        ) + scaleOut(
            targetScale = 0.985f,
            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
        )
    )
}

/**
 * Animated live price text with vertical tick slide, subtle scale pop, directional ▲/▼ cue,
 * and emerald/rose glow highlight on live price changes.
 */
@Composable
fun AnimatedPriceText(
    price: Long,
    formattedText: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontSize: TextUnit = 15.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    fontFamily: FontFamily? = com.example.ui.theme.VazirmatnFamily,
    style: TextStyle = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
    showDirectionArrow: Boolean = true
) {
    val fin = LocalFinancialColors.current
    var lastPrice by remember { mutableLongStateOf(price) }
    var flashDir by remember { mutableIntStateOf(0) }

    LaunchedEffect(price) {
        if (price != lastPrice && price > 0L && lastPrice > 0L) {
            flashDir = if (price > lastPrice) 1 else -1
            lastPrice = price
            delay(850L)
            flashDir = 0
        } else {
            lastPrice = price
        }
    }

    val flashBg by animateColorAsState(
        targetValue = when (flashDir) {
            1 -> fin.bullishContainer.copy(alpha = 0.72f)
            -1 -> fin.bearishContainer.copy(alpha = 0.72f)
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 320),
        label = "animated_price_glow"
    )
    val popScale by animateFloatAsState(
        targetValue = if (flashDir != 0) 1.045f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "animated_price_scale"
    )
    val displayColor by animateColorAsState(
        targetValue = when (flashDir) {
            1 -> fin.bullish
            -1 -> fin.bearish
            else -> color
        },
        animationSpec = tween(durationMillis = 280),
        label = "animated_price_color"
    )

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = popScale
                scaleY = popScale
            }
            .clip(RoundedCornerShape(6.dp))
            .background(flashBg)
            .padding(horizontal = if (flashDir != 0) 4.dp else 0.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        AnimatedVisibility(
            visible = showDirectionArrow && flashDir != 0,
            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.6f),
            exit = fadeOut(tween(240)) + scaleOut(targetScale = 0.6f)
        ) {
            Text(
                text = if (flashDir > 0) "▲" else "▼",
                fontSize = (fontSize.value * 0.65f).sp,
                fontWeight = FontWeight.Bold,
                color = if (flashDir > 0) fin.bullish else fin.bearish
            )
        }
        AnimatedContent(
            targetState = formattedText to (if (flashDir >= 0) -1 else 1),
            transitionSpec = {
                val sign = targetState.second
                (slideInVertically(tween(220, easing = FastOutSlowInEasing)) { h -> h / 2 * sign } +
                    fadeIn(tween(200))).togetherWith(
                    slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { h -> -h / 2 * sign } +
                        fadeOut(tween(150))
                )
            },
            label = "animated_price_roll"
        ) { (label, _) ->
            val resolvedLineHeight = if (fontSize.isSp) (fontSize.value * 1.65f).sp else style.lineHeight
            Text(
                text = label,
                style = style.copy(
                    fontFeatureSettings = "tnum",
                    lineHeight = resolvedLineHeight,
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.None
                    )
                ),
                fontFamily = fontFamily,
                fontSize = fontSize,
                fontWeight = fontWeight,
                color = displayColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Animated percentage change text with smooth vertical roll and color transition.
 */
@Composable
fun AnimatedPercentText(
    changePct: Double,
    formattedText: String,
    color: Color,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 12.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    fontFamily: FontFamily? = com.example.ui.theme.VazirmatnFamily
) {
    var prevPct by remember { mutableDoubleStateOf(changePct) }
    var slideSign by remember { mutableIntStateOf(-1) }
    LaunchedEffect(changePct) {
        if (changePct != prevPct) {
            slideSign = if (changePct > prevPct) -1 else 1
            prevPct = changePct
        }
    }
    val smoothColor by animateColorAsState(
        targetValue = color,
        animationSpec = tween(durationMillis = 280),
        label = "animated_pct_color"
    )
    AnimatedContent(
        targetState = formattedText,
        transitionSpec = {
            (slideInVertically(tween(210, easing = FastOutSlowInEasing)) { h -> h / 2 * slideSign } +
                fadeIn(tween(190))).togetherWith(
                slideOutVertically(tween(170, easing = FastOutSlowInEasing)) { h -> -h / 2 * slideSign } +
                    fadeOut(tween(140))
            )
        },
        modifier = modifier,
        label = "animated_pct_roll"
    ) { pctStr ->
        val baseStyle = LocalTextStyle.current
        val resolvedLineHeight = if (fontSize.isSp) (fontSize.value * 1.65f).sp else baseStyle.lineHeight
        Text(
            text = pctStr,
            style = baseStyle.copy(
                fontFeatureSettings = "tnum",
                lineHeight = resolvedLineHeight,
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.None
                )
            ),
            fontFamily = fontFamily,
            fontSize = fontSize,
            fontWeight = fontWeight,
            color = smoothColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Tactile spring scale press feedback paired with Material 3 ripple indication.
 */
fun Modifier.pressBounceClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.982f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "press_bounce_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            enabled = enabled,
            onClick = onClick
        )
}

@Composable
fun PulsingLiveDot(
    color: Color,
    active: Boolean = true,
    size: Dp = 9.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "live_dot_pulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = if (active) 0.4f else 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_dot_alpha"
    )
    val pulseScale by transition.animateFloat(
        initialValue = if (active) 0.85f else 1f,
        targetValue = if (active) 1.25f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_dot_scale"
    )
    Box(
        modifier = modifier.size(size * 1.4f),
        contentAlignment = Alignment.Center
    ) {
        if (active) {
            Box(
                modifier = Modifier
                    .size(size)
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                    }
                    .alpha(pulseAlpha * 0.45f)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Box(
            modifier = Modifier
                .size(size * 0.72f)
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
fun rememberShimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "shimmer_sweep")
    val offset by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_offset"
    )
    val baseColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    return Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(offset - 300f, 0f),
        end = Offset(offset, 240f)
    )
}

@Composable
fun ShimmerMarketLoadingView(
    statusLabel: String = "در حال دریافت داده‌های زنده بورس تهران...",
    modifier: Modifier = Modifier,
    onEnterSandbox: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null
) {
    val fin = LocalFinancialColors.current
    val brush = rememberShimmerBrush()
    var showSlowConnectionActions by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(3_500L)
        showSlowConnectionActions = true
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ElevatedCard(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, fin.border, RoundedCornerShape(18.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PulsingLiveDot(color = MaterialTheme.colorScheme.primary, active = true)
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    AnimatedVisibility(
                        visible = showSlowConnectionActions && (onEnterSandbox != null || onOpenSettings != null),
                        enter = fadeIn(tween(240)) + expandVertically(),
                        exit = fadeOut(tween(180)) + shrinkVertically()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "در حال تست سرورهای TSETMC... اگر با اینترنت غیرایرانی یا VPN متصل هستید می‌توانید فوراً حالت آفلاین یا پروکسی را انتخاب کنید:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (onEnterSandbox != null) {
                                    OutlinedButton(
                                        onClick = onEnterSandbox,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = fin.warning),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("loading_enter_sandbox_button")
                                    ) {
                                        Icon(Icons.Outlined.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("حالت آفلاین", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                if (onOpenSettings != null) {
                                    FilledTonalButton(
                                        onClick = onOpenSettings,
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("loading_open_settings_button")
                                    ) {
                                        Icon(Icons.Outlined.Api, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("پروکسی / API", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(brush)
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(72.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(brush)
                    )
                }
            }
        }
        items(5) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(1.dp, fin.border, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(brush)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(86.dp)
                                    .height(16.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(brush)
                            )
                            Box(
                                modifier = Modifier
                                    .width(136.dp)
                                    .height(11.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(brush)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(70.dp)
                            .height(28.dp)
                            .clip(RoundedCornerShape(50))
                            .background(brush)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(brush)
                )
            }
        }
    }
}

@Composable
fun ActiveFilterResetBanner(
    visible: Boolean,
    summaryText: String,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + expandVertically(),
        exit = fadeOut(tween(150)) + shrinkVertically(),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(fin.blueSurface)
                .border(1.dp, fin.blueBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = summaryText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(
                onClick = onReset,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Outlined.FilterAltOff, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "حذف فیلترها",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Helper to render either 1-column cards on narrow phones (< 600dp) or 2-column paired rows
 * inside a LazyColumn for medium/expanded screens without nested scrolling conflicts.
 */
@OptIn(ExperimentalFoundationApi::class)
fun <T> androidx.compose.foundation.lazy.LazyListScope.responsiveCardGrid(
    itemsList: List<T>,
    columns: Int,
    keySelector: (T) -> Any,
    contentTypeTag: String = "grid_card",
    horizontalGap: Dp = 12.dp,
    verticalGap: Dp = 12.dp,
    cardContent: @Composable (item: T, modifier: Modifier) -> Unit
) {
    if (columns <= 1) {
        items(
            count = itemsList.size,
            key = { idx -> keySelector(itemsList[idx]) },
            contentType = { contentTypeTag }
        ) { idx ->
            cardContent(
                itemsList[idx],
                Modifier
                    .fillMaxWidth()
                    .animateItem(
                        fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        placementSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        fadeOutSpec = tween(durationMillis = 180)
                    )
            )
        }
    } else {
        val rows = itemsList.chunked(columns)
        items(
            count = rows.size,
            key = { rowIdx -> "row_${keySelector(rows[rowIdx].first())}" },
            contentType = { "${contentTypeTag}_row" }
        ) { rowIdx ->
            val rowItems = rows[rowIdx]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem(
                        fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        placementSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        fadeOutSpec = tween(durationMillis = 180)
                    )
                    .padding(bottom = if (rowIdx < rows.lastIndex) 0.dp else 0.dp),
                horizontalArrangement = Arrangement.spacedBy(horizontalGap),
                verticalAlignment = Alignment.Top
            ) {
                rowItems.forEach { item ->
                    Box(modifier = Modifier.weight(1f)) {
                        cardContent(item, Modifier.fillMaxWidth())
                    }
                }
                repeat(columns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
