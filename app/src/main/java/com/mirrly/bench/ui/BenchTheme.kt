package com.mirrly.bench.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay

data class BenchColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceSubtle: Color,
    val border: Color,
    val cardBorder: Color,
    val borderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val slotA: Color,
    val slotB: Color,
    val pass: Color,
    val warn: Color,
    val fail: Color
)

val BenchColors.slotColors: List<Color>
    get() = listOf(
        slotA,
        slotB,
        pass,
        if (isDark) Color(0xFFC084FC) else Color(0xFF7C3AED),
        if (isDark) Color(0xFFFF5C8A) else Color(0xFFDB2777)
    )

object BenchThemeTokens {
    val Light = BenchColors(
        isDark = false,
        bg = Color(0xFFF6F5F1),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFECEAE3),
        surfaceSubtle = Color(0xFFF3F2EC),
        border = Color(0xFFD5D2C8),
        cardBorder = Color(0xFFE3E0D7),
        borderSubtle = Color(0xFFECEAE2),
        textPrimary = Color(0xFF111110),
        textSecondary = Color(0xFF55534C),
        textMuted = Color(0xFF8A877D),
        accent = Color(0xFF141413),
        onAccent = Color(0xFFFFFFFF),
        slotA = Color(0xFF0284C7),
        slotB = Color(0xFFEA580C),
        pass = Color(0xFF0E9F6E),
        warn = Color(0xFFD97706),
        fail = Color(0xFFE11D48)
    )

    val Amoled = BenchColors(
        isDark = true,
        bg = Color(0xFF000000),
        surface = Color(0xFF000000),
        surfaceElevated = Color(0xFF0A0A0A),
        surfaceSubtle = Color(0xFF0E0E0E),
        border = Color(0xFF2E2E2E),
        cardBorder = Color(0xFF222222),
        borderSubtle = Color(0xFF171717),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFC2C2C2),
        textMuted = Color(0xFF848484),
        accent = Color(0xFFFFFFFF),
        onAccent = Color(0xFF000000),
        slotA = Color(0xFF38D9F5),
        slotB = Color(0xFFFF8C42),
        pass = Color(0xFF1CE5A0),
        warn = Color(0xFFFFB84D),
        fail = Color(0xFFFF4D67)
    )

    val CardRadius = 18.dp
    val CardShape = RoundedCornerShape(CardRadius)
    val ControlRadius = 12.dp
    val ControlShape = RoundedCornerShape(ControlRadius)
    val PillShape = CircleShape
    val InputShape = RoundedCornerShape(12.dp)

    val SmoothEaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

    val TitleStyle = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 16.sp
    )
    val LabelStyle = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 16.sp
    )
    val SectionHeaderStyle = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 16.sp
    )
    val MonoStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontFeatureSettings = "tnum",
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
    val MonoSmallStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontFeatureSettings = "tnum",
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
}

@Composable
fun rememberAnimatedBenchColors(amoled: Boolean): BenchColors {
    val target = if (amoled) BenchThemeTokens.Amoled else BenchThemeTokens.Light
    val spec = tween<Color>(260, easing = BenchThemeTokens.SmoothEaseOut)
    return BenchColors(
        isDark = amoled,
        bg = animateColorAsState(target.bg, spec, label = "cBg").value,
        surface = animateColorAsState(target.surface, spec, label = "cSurf").value,
        surfaceElevated = animateColorAsState(target.surfaceElevated, spec, label = "cElev").value,
        surfaceSubtle = animateColorAsState(target.surfaceSubtle, spec, label = "cSub").value,
        border = animateColorAsState(target.border, spec, label = "cBdr").value,
        cardBorder = animateColorAsState(target.cardBorder, spec, label = "cCardBdr").value,
        borderSubtle = animateColorAsState(target.borderSubtle, spec, label = "cSubBdr").value,
        textPrimary = animateColorAsState(target.textPrimary, spec, label = "cTxt1").value,
        textSecondary = animateColorAsState(target.textSecondary, spec, label = "cTxt2").value,
        textMuted = animateColorAsState(target.textMuted, spec, label = "cTxtM").value,
        accent = animateColorAsState(target.accent, spec, label = "cAcc").value,
        onAccent = animateColorAsState(target.onAccent, spec, label = "cOnAcc").value,
        slotA = animateColorAsState(target.slotA, spec, label = "cA").value,
        slotB = animateColorAsState(target.slotB, spec, label = "cB").value,
        pass = animateColorAsState(target.pass, spec, label = "cPass").value,
        warn = animateColorAsState(target.warn, spec, label = "cWarn").value,
        fail = animateColorAsState(target.fail, spec, label = "cFail").value
    )
}

private val TopFadeColors = listOf(Color.Transparent, Color.Black)
private val BottomFadeColors = listOf(Color.Black, Color.Transparent)
private val StartFadeColors = listOf(Color.Transparent, Color.Black)
private val EndFadeColors = listOf(Color.Black, Color.Transparent)

/**
 * Mirrly TG Proxy style vertical fading edges: dissolves scrolling items cleanly into transparency.
 */
fun Modifier.fadingEdges(
    topFadeHeight: Dp = 24.dp,
    bottomFadeHeight: Dp = 54.dp
): Modifier = composed {
    val density = LocalDensity.current
    val topPx = with(density) { topFadeHeight.toPx() }
    val bottomPx = with(density) { bottomFadeHeight.toPx() }
    if (topPx <= 0f && bottomPx <= 0f) return@composed this

    val topBrush = remember(topPx) {
        if (topPx > 0f) Brush.verticalGradient(TopFadeColors, startY = 0f, endY = topPx) else null
    }
    var cachedHeight by remember { mutableFloatStateOf(-1f) }
    var cachedBottomPx by remember { mutableFloatStateOf(-1f) }
    var cachedBottomBrush by remember { mutableStateOf<Brush?>(null) }

    this
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val h = size.height
            val w = size.width
            if (h <= 0f || w <= 0f) return@drawWithContent
            val effTop = topPx.coerceAtMost(h / 2f)
            val effBot = bottomPx.coerceAtMost(h / 2f)

            if (topBrush != null && effTop > 0f) {
                drawRect(
                    brush = topBrush,
                    topLeft = Offset.Zero,
                    size = Size(w, effTop),
                    blendMode = BlendMode.DstIn
                )
            }
            if (effBot > 0f) {
                if (cachedHeight != h || cachedBottomPx != effBot || cachedBottomBrush == null) {
                    cachedHeight = h
                    cachedBottomPx = effBot
                    cachedBottomBrush = Brush.verticalGradient(
                        colors = BottomFadeColors,
                        startY = h - effBot,
                        endY = h
                    )
                }
                cachedBottomBrush?.let { brush ->
                    drawRect(
                        brush = brush,
                        topLeft = Offset(0f, h - effBot),
                        size = Size(w, effBot),
                        blendMode = BlendMode.DstIn
                    )
                }
            }
        }
}

fun Modifier.fadingEdges(
    scrollState: ScrollState,
    maxTopFadeHeight: Dp = 24.dp,
    maxBottomFadeHeight: Dp = 54.dp
): Modifier = composed {
    val topFade by animateDpAsState(
        targetValue = if (scrollState.canScrollBackward) maxTopFadeHeight else 0.dp,
        animationSpec = tween(160),
        label = "vTopFade"
    )
    val bottomFade by animateDpAsState(
        targetValue = if (scrollState.canScrollForward) maxBottomFadeHeight else 0.dp,
        animationSpec = tween(160),
        label = "vBotFade"
    )
    this.fadingEdges(topFadeHeight = topFade, bottomFadeHeight = bottomFade)
}

fun Modifier.horizontalFadingEdges(
    scrollState: ScrollState,
    maxStartFadeWidth: Dp = 12.dp,
    maxEndFadeWidth: Dp = 18.dp
): Modifier = composed {
    val density = LocalDensity.current
    val startFade by animateDpAsState(
        targetValue = if (scrollState.canScrollBackward) maxStartFadeWidth else 0.dp,
        animationSpec = tween(160),
        label = "hStartFade"
    )
    val endFade by animateDpAsState(
        targetValue = if (scrollState.canScrollForward) maxEndFadeWidth else 0.dp,
        animationSpec = tween(160),
        label = "hEndFade"
    )
    val startPx = with(density) { startFade.toPx() }
    val endPx = with(density) { endFade.toPx() }
    if (startPx <= 0f && endPx <= 0f) return@composed this

    val startBrush = remember(startPx) {
        if (startPx > 0f) Brush.horizontalGradient(StartFadeColors, startX = 0f, endX = startPx) else null
    }
    var cachedW by remember { mutableFloatStateOf(-1f) }
    var cachedEndPx by remember { mutableFloatStateOf(-1f) }
    var cachedEndBrush by remember { mutableStateOf<Brush?>(null) }

    this
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@drawWithContent
            val effStart = startPx.coerceAtMost(w / 3f)
            val effEnd = endPx.coerceAtMost(w / 3f)
            if (startBrush != null && effStart > 0f) {
                drawRect(brush = startBrush, topLeft = Offset.Zero, size = Size(effStart, h), blendMode = BlendMode.DstIn)
            }
            if (effEnd > 0f) {
                if (cachedW != w || cachedEndPx != effEnd || cachedEndBrush == null) {
                    cachedW = w
                    cachedEndPx = effEnd
                    cachedEndBrush = Brush.horizontalGradient(EndFadeColors, startX = w - effEnd, endX = w)
                }
                cachedEndBrush?.let { b ->
                    drawRect(brush = b, topLeft = Offset(w - effEnd, 0f), size = Size(effEnd, h), blendMode = BlendMode.DstIn)
                }
            }
        }
}

fun Modifier.staggeredEntrance(
    index: Int,
    baseDelayMs: Int = 45,
    durationMs: Int = 340
): Modifier = composed {
    var visible by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!visible) {
            if (index > 0) delay((index.coerceAtMost(8) * baseDelayMs).toLong())
            visible = true
        }
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMs, easing = FastOutSlowInEasing),
        label = "stgA_$index"
    )
    val offsetY by animateDpAsState(
        targetValue = if (visible) 0.dp else 18.dp,
        animationSpec = tween(durationMs, easing = BenchThemeTokens.SmoothEaseOut),
        label = "stgY_$index"
    )
    this.graphicsLayer {
        this.alpha = alpha
        this.translationY = offsetY.toPx()
    }
}

fun Modifier.lightSweep(
    isEnabled: Boolean = true,
    shape: Shape = BenchThemeTokens.CardShape,
    borderWidth: Dp = 1.2.dp,
    sweepColor: Color
): Modifier = composed {
    if (!isEnabled) return@composed this
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val inf = rememberInfiniteTransition(label = "sweep")
    val progress by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweepProg"
    )
    val sweepColors = remember(sweepColor) {
        listOf(Color.Transparent, sweepColor.copy(alpha = 0.72f), Color.Transparent)
    }
    var cachedSize by remember { mutableStateOf(Size.Zero) }
    var cachedOutline by remember { mutableStateOf<Outline?>(null) }

    this.drawWithContent {
        drawContent()
        if (!isResumed || size.width <= 0f) return@drawWithContent
        val sw = borderWidth.toPx()
        val beam = size.width * 0.42f + 90.dp.toPx()
        val travel = size.width + beam * 2f
        val cx = -beam + travel * progress
        val brush = Brush.linearGradient(
            colors = sweepColors,
            start = Offset(cx - beam * 0.5f, 0f),
            end = Offset(cx + beam * 0.5f, size.height)
        )
        if (cachedSize != size || cachedOutline == null) {
            cachedSize = size
            cachedOutline = shape.createOutline(size, layoutDirection, this)
        }
        when (val out = cachedOutline) {
            is Outline.Rounded -> {
                val r = out.roundRect
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(r.left, r.top),
                    size = Size(r.width, r.height),
                    cornerRadius = CornerRadius(r.topLeftCornerRadius.x, r.topLeftCornerRadius.y),
                    style = Stroke(width = sw)
                )
            }
            is Outline.Rectangle -> drawRect(brush = brush, style = Stroke(width = sw))
            is Outline.Generic -> drawPath(out.path, brush = brush, style = Stroke(width = sw))
            null -> {}
        }
    }
}

fun Modifier.pressScale(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.97f else 1f,
        animationSpec = spring(stiffness = 600f, dampingRatio = 0.8f),
        label = "pressScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

@Composable
fun GroupBlock(
    title: String,
    colors: BenchColors,
    modifier: Modifier = Modifier,
    hintKey: String? = null,
    expandedHintKey: String? = null,
    hintText: String = "",
    onToggleHint: ((String) -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    cardModifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val haptics = LocalBenchHaptics.current
    Column(modifier = modifier.fillMaxWidth()) {
        if (title.isNotEmpty() || trailing != null || (hintKey != null && onToggleHint != null)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    if (title.isNotEmpty()) {
                        Text(
                            text = title,
                            style = BenchThemeTokens.SectionHeaderStyle,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (hintKey != null && onToggleHint != null) {
                        Spacer(Modifier.width(6.dp))
                        val active = expandedHintKey == hintKey
                        val badgeBorder by animateColorAsState(
                            if (active) colors.accent else colors.cardBorder,
                            tween(180),
                            label = "hintBdr"
                        )
                        val badgeBg by animateColorAsState(
                            if (active) colors.accent.copy(alpha = 0.14f) else colors.surface,
                            tween(180),
                            label = "hintBg"
                        )
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(BenchThemeTokens.PillShape)
                                .background(badgeBg)
                                .border(1.dp, badgeBorder, BenchThemeTokens.PillShape)
                                .pressScale {
                                    haptics?.tick()
                                    onToggleHint(hintKey)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "?",
                                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                                color = if (active) colors.accent else colors.textMuted
                            )
                        }
                    }
                }
                if (trailing != null) {
                    trailing()
                }
            }
        }

        AnimatedVisibility(
            visible = hintKey != null && expandedHintKey == hintKey && hintText.isNotEmpty(),
            enter = expandVertically(tween(220, easing = BenchThemeTokens.SmoothEaseOut)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(120))
        ) {
            Text(
                text = hintText,
                style = TextStyle(fontSize = 11.sp, lineHeight = 15.sp),
                color = colors.textSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, bottom = 6.dp)
            )
        }

        val shadowMod = if (!colors.isDark) {
            Modifier.shadow(
                elevation = 2.dp,
                shape = BenchThemeTokens.CardShape,
                ambientColor = Color(0x10141413),
                spotColor = Color(0x10141413)
            )
        } else {
            Modifier
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(shadowMod)
                .clip(BenchThemeTokens.CardShape)
                .background(colors.surface)
                .border(1.dp, colors.cardBorder, BenchThemeTokens.CardShape)
                .then(cardModifier),
            content = content
        )
    }
}

@Composable
fun Hairline(colors: BenchColors, inset: Boolean = true) {
    HorizontalDivider(
        modifier = if (inset) Modifier.padding(horizontal = 12.dp) else Modifier,
        thickness = 0.75.dp,
        color = colors.borderSubtle
    )
}

@Composable
fun CompactMetricRow(
    label: String,
    value: String,
    colors: BenchColors,
    modifier: Modifier = Modifier,
    valueColor: Color = colors.textPrimary,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 38.dp)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = BenchThemeTokens.LabelStyle,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        Text(
            text = value,
            style = BenchThemeTokens.MonoStyle,
            fontWeight = FontWeight.Medium,
            color = valueColor,
            maxLines = 1
        )
    }
}

@Composable
fun CompactChip(
    text: String,
    selected: Boolean,
    accent: Color,
    colors: BenchColors,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable (Color) -> Unit)? = null,
    onClick: () -> Unit
) {
    val haptics = LocalBenchHaptics.current
    val isMonoPrimary = accent == colors.accent
    val borderCol by animateColorAsState(
        when {
            selected && isMonoPrimary -> colors.accent
            selected -> accent.copy(alpha = 0.65f)
            else -> colors.cardBorder
        },
        tween(180),
        label = "chipBdr"
    )
    val bgCol by animateColorAsState(
        when {
            selected && isMonoPrimary -> colors.accent
            selected -> accent.copy(alpha = if (colors.isDark) 0.14f else 0.11f)
            colors.isDark -> Color.Transparent
            else -> colors.surfaceSubtle
        },
        tween(180),
        label = "chipBg"
    )
    val txtCol by animateColorAsState(
        when {
            selected && isMonoPrimary -> colors.onAccent
            selected -> if (colors.isDark) colors.textPrimary else accent
            else -> colors.textSecondary
        },
        tween(180),
        label = "chipTxt"
    )
    val iconCol = when {
        selected && isMonoPrimary -> colors.onAccent
        selected -> accent
        else -> colors.textSecondary
    }
    Row(
        modifier = modifier
            .clip(BenchThemeTokens.PillShape)
            .background(bgCol)
            .border(BorderStroke(1.dp, borderCol), BenchThemeTokens.PillShape)
            .pressScale {
                haptics?.tick()
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (leadingIcon != null) {
            leadingIcon(iconCol)
            if (text.isNotEmpty()) Spacer(Modifier.width(5.dp))
        }
        if (text.isNotEmpty()) {
            Text(
                text = text,
                style = BenchThemeTokens.MonoSmallStyle,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = txtCol,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SecondaryActionPill(
    text: String,
    iconTint: Color,
    colors: BenchColors,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    icon: @Composable (Color) -> Unit,
    onClick: () -> Unit
) {
    val haptics = LocalBenchHaptics.current
    val bg by animateColorAsState(
        if (active) iconTint.copy(alpha = if (colors.isDark) 0.12f else 0.11f) else colors.surface,
        tween(180),
        label = "secBg"
    )
    val bdr by animateColorAsState(
        if (active) iconTint.copy(alpha = 0.65f) else colors.cardBorder,
        tween(180),
        label = "secBdr"
    )
    val shadowMod = if (!colors.isDark && !active) {
        Modifier.shadow(1.dp, BenchThemeTokens.ControlShape, ambientColor = Color(0x10141413), spotColor = Color(0x10141413))
    } else Modifier
    Row(
        modifier = modifier
            .height(38.dp)
            .then(shadowMod)
            .clip(BenchThemeTokens.ControlShape)
            .background(bg)
            .border(1.dp, bdr, BenchThemeTokens.ControlShape)
            .pressScale {
                haptics?.tick()
                onClick()
            }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        icon(iconTint)
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = BenchThemeTokens.LabelStyle,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PrimaryCapsuleButton(
    text: String,
    accent: Color,
    colors: BenchColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isAccentPrimary: Boolean = true,
    enabled: Boolean = true,
    leadingIcon: (@Composable (Color) -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val haptics = LocalBenchHaptics.current
    val contentColor = if (isAccentPrimary) colors.onAccent else Color.White
    val shadowMod = if (!colors.isDark && enabled) {
        Modifier.shadow(3.dp, RoundedCornerShape(14.dp), ambientColor = Color(0x1E141413), spotColor = Color(0x1E141413))
    } else Modifier
    Row(
        modifier = modifier
            .height(44.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .then(shadowMod)
            .clip(RoundedCornerShape(14.dp))
            .background(accent)
            .pressScale(enabled = enabled) {
                haptics?.click()
                onClick()
            }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = if (trailing == null) Modifier.fillMaxWidth() else Modifier.weight(1f)
        ) {
            if (leadingIcon != null) {
                leadingIcon(contentColor)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = BenchThemeTokens.LabelStyle.copy(fontSize = 13.5.sp),
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun StatusPillBadge(
    text: String,
    color: Color,
    colors: BenchColors = BenchThemeTokens.Amoled,
    modifier: Modifier = Modifier
) {
    val alphaBg = if (colors.isDark) 0.10f else 0.10f
    val alphaBdr = if (colors.isDark) 0.45f else 0.30f
    Box(
        modifier = modifier
            .clip(BenchThemeTokens.PillShape)
            .background(color.copy(alpha = alphaBg))
            .border(0.85.dp, color.copy(alpha = alphaBdr), BenchThemeTokens.PillShape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1
        )
    }
}

@Composable
fun SlotDot(color: Color) {
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun CompactToggle(
    checked: Boolean,
    accent: Color,
    colors: BenchColors,
    onCheckedChange: (Boolean) -> Unit
) {
    val haptics = LocalBenchHaptics.current
    val resolvedAccent = if (accent == colors.accent) colors.pass else accent
    val trackCol by animateColorAsState(
        if (checked) resolvedAccent else colors.surfaceElevated,
        tween(180),
        label = "toggleTrack"
    )
    val borderCol by animateColorAsState(
        if (checked) resolvedAccent else colors.border,
        tween(180),
        label = "toggleBdr"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 16.dp else 0.dp,
        animationSpec = spring(stiffness = 500f, dampingRatio = 0.82f),
        label = "toggleThumb"
    )
    val thumbColor = when {
        checked && colors.isDark -> Color.Black
        checked -> Color.White
        colors.isDark -> colors.textSecondary
        else -> Color.White
    }
    Box(
        modifier = Modifier
            .width(38.dp)
            .height(22.dp)
            .clip(CircleShape)
            .background(trackCol)
            .border(1.dp, borderCol, CircleShape)
            .pressScale {
                haptics?.tick()
                onCheckedChange(!checked)
            }
            .padding(3.dp)
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(16.dp)
                .clip(CircleShape)
                .background(thumbColor)
        )
    }
}

@Composable
fun SegmentedTwo(
    left: String,
    right: String,
    rightSelected: Boolean,
    colors: BenchColors,
    onSelect: (Boolean) -> Unit
) {
    val haptics = LocalBenchHaptics.current
    val pillBg by animateColorAsState(
        if (colors.isDark) colors.accent else colors.surface,
        tween(200),
        label = "segBg"
    )
    val pillBorder by animateColorAsState(
        if (colors.isDark) colors.accent else colors.border,
        tween(200),
        label = "segBdr"
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
            .height(36.dp)
            .clip(BenchThemeTokens.ControlShape)
            .background(colors.surfaceElevated)
            .border(1.dp, colors.cardBorder, BenchThemeTokens.ControlShape)
            .padding(3.dp)
    ) {
        val halfW = maxWidth / 2f
        val offsetX by animateDpAsState(
            targetValue = if (rightSelected) halfW else 0.dp,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f),
            label = "segSlide"
        )
        Box(
            modifier = Modifier
                .offset(x = offsetX)
                .width(halfW)
                .fillMaxHeight()
                .clip(RoundedCornerShape(9.dp))
                .background(pillBg)
                .border(1.dp, pillBorder, RoundedCornerShape(9.dp))
        )
        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (rightSelected) {
                            haptics?.tick()
                            onSelect(false)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = left,
                    style = BenchThemeTokens.LabelStyle,
                    fontWeight = if (!rightSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (!rightSelected) (if (colors.isDark) colors.onAccent else colors.textPrimary) else colors.textSecondary,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (!rightSelected) {
                            haptics?.tick()
                            onSelect(true)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = right,
                    style = BenchThemeTokens.LabelStyle,
                    fontWeight = if (rightSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (rightSelected) (if (colors.isDark) colors.onAccent else colors.textPrimary) else colors.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun SegmentedTabs(
    labels: List<String>,
    selectedIndex: Int,
    accent: Color,
    colors: BenchColors,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onSelect: (Int) -> Unit
) {
    if (labels.isEmpty()) return
    val haptics = LocalBenchHaptics.current
    val safeIndex = selectedIndex.coerceIn(0, labels.lastIndex)
    val isMonoPrimary = accent == colors.accent

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .alpha(if (enabled) 1f else 0.6f)
            .clip(BenchThemeTokens.ControlShape)
            .background(colors.surfaceElevated)
            .border(1.dp, colors.cardBorder, BenchThemeTokens.ControlShape)
            .padding(3.dp)
    ) {
        val segW = maxWidth / labels.size.toFloat()
        val offsetX by animateDpAsState(
            targetValue = segW * safeIndex,
            animationSpec = spring(stiffness = 460f, dampingRatio = 0.85f),
            label = "subTabSlide"
        )
        val tabPillBg = when {
            isMonoPrimary && colors.isDark -> colors.accent
            colors.isDark -> accent.copy(alpha = 0.16f)
            else -> colors.surface
        }
        val tabPillBorder = when {
            isMonoPrimary && colors.isDark -> colors.accent
            isMonoPrimary -> colors.border
            else -> accent.copy(alpha = 0.55f)
        }
        Box(
            modifier = Modifier
                .offset(x = offsetX)
                .width(segW)
                .fillMaxHeight()
                .clip(RoundedCornerShape(9.dp))
                .background(tabPillBg)
                .border(1.dp, tabPillBorder, RoundedCornerShape(9.dp))
        )
        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            labels.forEachIndexed { idx, label ->
                val isSel = idx == safeIndex
                val selTextColor = if (isMonoPrimary && colors.isDark) colors.onAccent else colors.textPrimary
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = enabled
                        ) {
                            if (!isSel) {
                                haptics?.tick()
                                onSelect(idx)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = BenchThemeTokens.LabelStyle.copy(fontSize = if (labels.size >= 5) 10.5.sp else 11.5.sp),
                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSel) selTextColor else colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }
            }
        }
    }
}
