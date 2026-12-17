package com.mirrly.bench.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirrly.bench.core.BenchStrings
import com.mirrly.bench.core.DiagnosticItem
import com.mirrly.bench.core.DomainFlowMetrics
import com.mirrly.bench.core.EnergySurvivalReport
import com.mirrly.bench.core.MicroResult
import com.mirrly.bench.core.QosTierSnapshot
import com.mirrly.bench.core.RadarAxis
import com.mirrly.bench.core.ScenarioResult
import com.mirrly.bench.core.ScorePillar
import com.mirrly.bench.core.TimePoint
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun AnimatedScoreDial(
    score: Int,
    gradeLabel: String,
    accent: Color,
    strings: BenchStrings,
    colors: BenchColors,
    modifier: Modifier = Modifier
) {
    var appeared by remember(score) { mutableStateOf(false) }
    LaunchedEffect(score) { appeared = true }

    val isOverRef = score > 1000
    val subLabel = if (isOverRef) strings.overRefLabel(score - 1000) else strings.refScaleLabel

    val frac by animateFloatAsState(
        targetValue = if (appeared) (score.coerceIn(0, 1000) / 1000f) else 0f,
        animationSpec = tween(850, easing = BenchThemeTokens.SmoothEaseOut),
        label = "dialSweep"
    )
    val animScore by animateIntAsState(
        targetValue = if (appeared) score else 0,
        animationSpec = tween(850, easing = BenchThemeTokens.SmoothEaseOut),
        label = "dialNum"
    )

    Box(
        modifier = modifier.size(116.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = 9.dp.toPx()
            val pad = stroke / 2f + 2.dp.toPx()
            val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
            val topLeft = Offset(pad, pad)
            drawArc(
                color = colors.borderSubtle,
                startAngle = 150f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (frac > 0.01f) {
                val sweep = 240f * frac
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to colors.slotA,
                        0.5f to accent,
                        1f to accent
                    ),
                    startAngle = 150f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                val endRad = (150f + sweep) * (PI / 180.0)
                val r = arcSize.width / 2f
                val cx = size.width / 2f + (cos(endRad) * r).toFloat()
                val cy = size.height / 2f + (sin(endRad) * r).toFloat()
                drawCircle(color = accent, radius = stroke * 0.55f, center = Offset(cx, cy))
                drawCircle(color = colors.surface, radius = stroke * 0.25f, center = Offset(cx, cy))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$animScore",
                style = BenchThemeTokens.MonoStyle.copy(fontSize = 24.sp, lineHeight = 26.sp),
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
            Text(
                text = subLabel,
                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                color = if (isOverRef) accent else colors.textMuted
            )
            Spacer(Modifier.height(3.dp))
            StatusPillBadge(text = gradeLabel, color = accent, colors = colors)
        }
    }
}

@Composable
fun ScoreGaugeBar(
    scoreA: Int,
    scoreB: Int?,
    labelA: String,
    labelB: String?,
    strings: BenchStrings,
    colors: BenchColors
) {
    var appeared by remember(scoreA, scoreB) { mutableStateOf(false) }
    LaunchedEffect(scoreA, scoreB) { appeared = true }

    val scaleMax = max(1000f, max(scoreA, scoreB ?: 0).toFloat())
    val fracA by animateFloatAsState(
        targetValue = if (appeared) (scoreA.coerceAtLeast(0) / scaleMax) else 0f,
        animationSpec = tween(700, easing = BenchThemeTokens.SmoothEaseOut),
        label = "scoreA"
    )
    val fracB by animateFloatAsState(
        targetValue = if (appeared && scoreB != null) (scoreB.coerceAtLeast(0) / scaleMax) else 0f,
        animationSpec = tween(760, easing = BenchThemeTokens.SmoothEaseOut),
        label = "scoreB"
    )
    val numA by animateIntAsState(
        targetValue = if (appeared) scoreA else 0,
        animationSpec = tween(700, easing = BenchThemeTokens.SmoothEaseOut),
        label = "numA"
    )
    val numB by animateIntAsState(
        targetValue = if (appeared && scoreB != null) scoreB else 0,
        animationSpec = tween(760, easing = BenchThemeTokens.SmoothEaseOut),
        label = "numB"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "A · $labelA",
                style = BenchThemeTokens.MonoSmallStyle,
                fontWeight = if (scoreB != null && scoreA > scoreB) FontWeight.Bold else FontWeight.Medium,
                color = colors.slotA,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Text(
                text = "$numA ${strings.ptsSuffix}",
                style = BenchThemeTokens.MonoStyle,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                maxLines = 1
            )
        }
        Spacer(Modifier.height(5.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (scoreB != null) 21.dp else 9.dp)
        ) {
            val w = size.width
            val barH = 8.dp.toPx()
            val rad = CornerRadius(barH / 2f, barH / 2f)
            drawRoundRect(colors.borderSubtle, Offset.Zero, Size(w, barH), rad)
            if (fracA > 0f) {
                drawRoundRect(colors.slotA, Offset.Zero, Size(max(barH, w * fracA), barH), rad)
            }
            if (scoreB != null) {
                val yB = 12.dp.toPx()
                drawRoundRect(colors.borderSubtle, Offset(0f, yB), Size(w, barH), rad)
                if (fracB > 0f) {
                    drawRoundRect(colors.slotB, Offset(0f, yB), Size(max(barH, w * fracB), barH), rad)
                }
            }
        }
        if (scoreB != null && labelB != null) {
            Spacer(Modifier.height(5.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "B · $labelB",
                    style = BenchThemeTokens.MonoSmallStyle,
                    fontWeight = if (scoreB > scoreA) FontWeight.Bold else FontWeight.Medium,
                    color = colors.slotB,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                val diff = scoreB - scoreA
                val diffTxt = if (diff >= 0) "+$diff" else "$diff"
                val diffCol = if (diff > 0) colors.pass else if (diff < 0) colors.fail else colors.textSecondary
                Text(
                    text = "$numB ${strings.ptsSuffix} ($diffTxt)",
                    style = BenchThemeTokens.MonoStyle,
                    fontWeight = FontWeight.Bold,
                    color = diffCol,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * 6-axis hexagonal radar chart comparing Engine A and optional Engine B.
 */
@Composable
fun EngineRadarChart(
    axes: List<RadarAxis>,
    labelA: String,
    labelB: String?,
    colors: BenchColors
) {
    if (axes.size < 3) return
    var appeared by remember(axes) { mutableStateOf(false) }
    LaunchedEffect(axes) { appeared = true }
    val anim by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(700, easing = BenchThemeTokens.SmoothEaseOut),
        label = "radarAnim"
    )
    val webPath = remember { Path() }
    val polyPathA = remember { Path() }
    val polyPathB = remember { Path() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (labelB != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot("A · $labelA", colors.slotA, colors)
                LegendDot("B · $labelB", colors.slotB, colors)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(214.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(168.dp)
            ) {
                val n = axes.size
                val cx = size.width / 2f
                val cy = size.height / 2f
                val maxR = min(cx, cy) - 6.dp.toPx()

                fun point(idx: Int, ratio: Float): Offset {
                    val angle = -PI / 2.0 + (2.0 * PI * idx / n)
                    return Offset(
                        cx + (cos(angle) * maxR * ratio).toFloat(),
                        cy + (sin(angle) * maxR * ratio).toFloat()
                    )
                }

                // 3 concentric hexagonal rings + spokes
                val rings = floatArrayOf(0.35f, 0.68f, 1.0f)
                for (r in rings) {
                    webPath.reset()
                    for (i in 0 until n) {
                        val p = point(i, r)
                        if (i == 0) webPath.moveTo(p.x, p.y) else webPath.lineTo(p.x, p.y)
                    }
                    webPath.close()
                    drawPath(webPath, color = colors.borderSubtle, style = Stroke(width = 1.dp.toPx()))
                }
                for (i in 0 until n) {
                    val p = point(i, 1f)
                    drawLine(colors.borderSubtle, Offset(cx, cy), p, strokeWidth = 0.8.dp.toPx())
                }

                // Engine A polygon
                polyPathA.reset()
                for (i in 0 until n) {
                    val p = point(i, axes[i].valueA * anim)
                    if (i == 0) polyPathA.moveTo(p.x, p.y) else polyPathA.lineTo(p.x, p.y)
                }
                polyPathA.close()
                drawPath(polyPathA, color = colors.slotA.copy(alpha = if (colors.isDark) 0.13f else 0.11f))
                drawPath(polyPathA, color = colors.slotA, style = Stroke(width = 2.2.dp.toPx(), join = StrokeJoin.Round))

                // Engine B polygon
                if (axes.any { it.valueB != null }) {
                    polyPathB.reset()
                    for (i in 0 until n) {
                        val vb = axes[i].valueB ?: 0.1f
                        val p = point(i, vb * anim)
                        if (i == 0) polyPathB.moveTo(p.x, p.y) else polyPathB.lineTo(p.x, p.y)
                    }
                    polyPathB.close()
                    drawPath(polyPathB, color = colors.slotB.copy(alpha = if (colors.isDark) 0.13f else 0.11f))
                    drawPath(polyPathB, color = colors.slotB, style = Stroke(width = 2.2.dp.toPx(), join = StrokeJoin.Round))
                }

                // Vertices
                for (i in 0 until n) {
                    val pa = point(i, axes[i].valueA * anim)
                    drawCircle(colors.slotA, radius = 3.2.dp.toPx(), center = pa)
                    val vb = axes[i].valueB
                    if (vb != null) {
                        val pb = point(i, vb * anim)
                        drawCircle(colors.slotB, radius = 3.2.dp.toPx(), center = pb)
                    }
                }
            }

            // Perimeter crisp labels for all 6 axes
            if (axes.size == 6) {
                RadarPerimeterLabel(axes[0].label, Alignment.TopCenter, colors)
                RadarPerimeterLabel(axes[1].label, Alignment.TopEnd, colors, Modifier.padding(top = 34.dp, end = 6.dp))
                RadarPerimeterLabel(axes[2].label, Alignment.BottomEnd, colors, Modifier.padding(bottom = 34.dp, end = 6.dp))
                RadarPerimeterLabel(axes[3].label, Alignment.BottomCenter, colors)
                RadarPerimeterLabel(axes[4].label, Alignment.BottomStart, colors, Modifier.padding(bottom = 34.dp, start = 6.dp))
                RadarPerimeterLabel(axes[5].label, Alignment.TopStart, colors, Modifier.padding(top = 34.dp, start = 6.dp))
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.RadarPerimeterLabel(
    text: String,
    align: Alignment,
    colors: BenchColors,
    extraMod: Modifier = Modifier
) {
    Text(
        text = text,
        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
        fontWeight = FontWeight.SemiBold,
        color = colors.textSecondary,
        modifier = Modifier
            .align(align)
            .then(extraMod)
    )
}

/**
 * 1:1 PC 5-Pillar Subsystem Breakdown Bars (/450, /220, /160, /110, /120).
 */
@Composable
fun ScorePillarsChart(
    pillars: List<ScorePillar>,
    hasB: Boolean,
    colors: BenchColors
) {
    if (pillars.isEmpty()) return
    var appeared by remember(pillars) { mutableStateOf(false) }
    LaunchedEffect(pillars) { appeared = true }
    val animMul by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(600, easing = BenchThemeTokens.SmoothEaseOut),
        label = "pillarsAnim"
    )

    val visiblePillars = pillars.filter { it.ptsA > 0.0 || (it.ptsB ?: 0.0) > 0.0 }.ifEmpty { pillars }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        visiblePillars.forEach { p ->
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = p.label,
                        style = BenchThemeTokens.LabelStyle,
                        color = colors.textSecondary,
                        maxLines = 1,
                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                    )
                    val right = if (hasB && p.ptsB != null) {
                        String.format(Locale.US, "%.0f / %.0f (max %.0f)", p.ptsA, p.ptsB, p.maxPts)
                    } else {
                        String.format(Locale.US, "%.0f / %.0f · %s", p.ptsA, p.maxPts, p.noteA)
                    }
                    Text(
                        text = right,
                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                        color = colors.textPrimary,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.height(4.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (hasB && p.ptsB != null) 13.dp else 6.dp)
                ) {
                    val w = size.width
                    val h = 5.dp.toPx()
                    val r = CornerRadius(h / 2f, h / 2f)
                    drawRoundRect(colors.surfaceSubtle, Offset.Zero, Size(w, h), r)
                    val wA = (p.ptsA / p.maxPts).toFloat().coerceIn(0f, 1f) * w * animMul
                    if (wA > 0f) drawRoundRect(colors.slotA, Offset.Zero, Size(max(h, wA), h), r)
                    if (hasB && p.ptsB != null) {
                        val y2 = 7.dp.toPx()
                        drawRoundRect(colors.surfaceSubtle, Offset(0f, y2), Size(w, h), r)
                        val wB = (p.ptsB / p.maxPts).toFloat().coerceIn(0f, 1f) * w * animMul
                        if (wB > 0f) drawRoundRect(colors.slotB, Offset(0f, y2), Size(max(h, wB), h), r)
                    }
                }
            }
        }
    }
}

/**
 * 1:1 PC Timeline Chart: Throughput (Mbps) gradient area + dashed CPU (%) curve.
 */
@Composable
fun TimelineAreaChart(
    pointsA: List<TimePoint>,
    pointsB: List<TimePoint>,
    labelA: String,
    labelB: String?,
    colors: BenchColors
) {
    if (pointsA.size < 2 && pointsB.size < 2) return
    var appeared by remember(pointsA, pointsB) { mutableStateOf(false) }
    LaunchedEffect(pointsA, pointsB) { appeared = true }
    val anim by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(650, easing = BenchThemeTokens.SmoothEaseOut),
        label = "tlAnim"
    )

    val maxT = max(100L, max(pointsA.lastOrNull()?.tMs ?: 1L, pointsB.lastOrNull()?.tMs ?: 1L)).toFloat()
    val rawMaxMbps = max(pointsA.maxOfOrNull { it.mbps } ?: 0.0, pointsB.maxOfOrNull { it.mbps } ?: 0.0)
    val subMbpsChart = rawMaxMbps > 0.0 && rawMaxMbps < 1.0
    val maxMbps = if (subMbpsChart) max(0.05, rawMaxMbps) * 1.15 else max(10.0, rawMaxMbps) * 1.15
    val maxCpu = max(50.0, max(pointsA.maxOfOrNull { it.cpuPct } ?: 0.0, pointsB.maxOfOrNull { it.cpuPct } ?: 0.0)) * 1.1

    val linePath = remember { Path() }
    val areaPath = remember { Path() }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (subMbpsChart) String.format(Locale.US, "%.0f Kbps", maxMbps * 1000.0) else String.format(Locale.US, "%.0f Mbps", maxMbps),
                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                color = colors.slotA
            )
            Text(
                text = String.format(Locale.US, "CPU %.0f%%", maxCpu),
                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                color = colors.pass
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
        ) {
            val w = size.width
            val h = size.height
            for (i in 0..4) {
                val y = h * (i / 4f)
                drawLine(colors.borderSubtle, Offset(0f, y), Offset(w, y), strokeWidth = 0.8.dp.toPx())
            }

            fun drawSeries(pts: List<TimePoint>, mbpsCol: Color, cpuCol: Color, fillArea: Boolean) {
                if (pts.size < 2) return
                val count = max(2, (pts.size * anim).toInt().coerceAtLeast(2))
                val slice = pts.take(count)

                linePath.reset()
                areaPath.reset()
                slice.forEachIndexed { idx, p ->
                    val x = (p.tMs / maxT) * w
                    val y = h - ((p.mbps / maxMbps).toFloat().coerceIn(0f, 1f) * h)
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        areaPath.moveTo(x, h)
                        areaPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        areaPath.lineTo(x, y)
                    }
                }
                if (fillArea) {
                    val lastX = (slice.last().tMs / maxT) * w
                    areaPath.lineTo(lastX, h)
                    areaPath.close()
                    drawPath(
                        areaPath,
                        brush = Brush.verticalGradient(
                            listOf(mbpsCol.copy(alpha = if (colors.isDark) 0.18f else 0.16f), Color.Transparent)
                        )
                    )
                }
                drawPath(linePath, color = mbpsCol, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

                linePath.reset()
                slice.forEachIndexed { idx, p ->
                    val x = (p.tMs / maxT) * w
                    val y = h - ((p.cpuPct / maxCpu).toFloat().coerceIn(0f, 1f) * h)
                    if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
                }
                drawPath(
                    linePath,
                    color = cpuCol,
                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = dashEffect, cap = StrokeCap.Round)
                )
            }

            drawSeries(pointsA, colors.slotA, colors.pass, fillArea = true)
            if (pointsB.size >= 2) {
                drawSeries(pointsB, colors.slotB, colors.slotB.copy(alpha = 0.6f), fillArea = false)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("0s", style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp), color = colors.textMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot("A Mbps", colors.slotA, colors)
                LegendDot("CPU%", colors.pass, colors)
                if (pointsB.size >= 2 && labelB != null) LegendDot("B Mbps", colors.slotB, colors)
            }
            Text(String.format(Locale.US, "%.1fs", maxT / 1000f), style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp), color = colors.textMuted)
        }
    }
}

/**
 * 1:1 PC Stability Chart: p99 Latency (ms) & Peak RSS (MB) over time.
 */
@Composable
fun StabilityLineChart(
    pointsA: List<TimePoint>,
    pointsB: List<TimePoint>,
    colors: BenchColors
) {
    if (pointsA.size < 2 && pointsB.size < 2) return
    var appeared by remember(pointsA, pointsB) { mutableStateOf(false) }
    LaunchedEffect(pointsA, pointsB) { appeared = true }
    val anim by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(650, easing = BenchThemeTokens.SmoothEaseOut),
        label = "stabAnim"
    )

    val maxT = max(100L, max(pointsA.lastOrNull()?.tMs ?: 1L, pointsB.lastOrNull()?.tMs ?: 1L)).toFloat()
    val maxP99 = max(5.0, max(pointsA.maxOfOrNull { it.p99Ms } ?: 0.0, pointsB.maxOfOrNull { it.p99Ms } ?: 0.0)) * 1.18
    val maxRss = max(16.0, max(pointsA.maxOfOrNull { it.rssMb } ?: 0.0, pointsB.maxOfOrNull { it.rssMb } ?: 0.0)) * 1.25
    val linePath = remember { Path() }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(String.format(Locale.US, "p99 %.1f ms", maxP99), style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp), color = colors.slotB)
            Text(String.format(Locale.US, "RAM %.0f MB", maxRss), style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp), color = colors.pass)
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
        ) {
            val w = size.width
            val h = size.height
            for (i in 0..4) {
                val y = h * (i / 4f)
                drawLine(colors.borderSubtle, Offset(0f, y), Offset(w, y), strokeWidth = 0.8.dp.toPx())
            }

            fun plot(pts: List<TimePoint>, col: Color, dashed: Boolean, extract: (TimePoint) -> Double, maxVal: Double) {
                if (pts.size < 2) return
                val slice = pts.take(max(2, (pts.size * anim).toInt().coerceAtLeast(2)))
                linePath.reset()
                slice.forEachIndexed { idx, p ->
                    val x = (p.tMs / maxT) * w
                    val y = h - ((extract(p) / maxVal).toFloat().coerceIn(0f, 1f) * h)
                    if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
                }
                drawPath(
                    linePath,
                    color = col,
                    style = Stroke(width = 1.9.dp.toPx(), pathEffect = if (dashed) dashEffect else null, cap = StrokeCap.Round)
                )
            }

            plot(pointsA, colors.slotB, dashed = false, { it.p99Ms }, maxP99)
            plot(pointsA, colors.pass, dashed = true, { it.rssMb }, maxRss)
            if (pointsB.size >= 2) {
                plot(pointsB, colors.slotA, dashed = true, { it.p99Ms }, maxP99)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("0s", style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp), color = colors.textMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot("p99 A", colors.slotB, colors)
                LegendDot("RAM MB", colors.pass, colors)
                if (pointsB.size >= 2) LegendDot("p99 B", colors.slotA, colors)
            }
            Text(String.format(Locale.US, "%.1fs", maxT / 1000f), style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp), color = colors.textMuted)
        }
    }
}

/**
 * 1:1 PC Latency Dumbbell Chart: Sqrt-scaled p50 -> p99 range across every scenario.
 */
@Composable
fun LatencyProfileChart(
    scenariosA: List<ScenarioResult>,
    scenariosB: List<ScenarioResult>?,
    colors: BenchColors
) {
    val listA = scenariosA.filter { it.latencyP99Ms > 0.0 }
    if (listA.isEmpty()) return
    var appeared by remember(listA, scenariosB) { mutableStateOf(false) }
    LaunchedEffect(listA, scenariosB) { appeared = true }
    val anim by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(600, easing = BenchThemeTokens.SmoothEaseOut),
        label = "latProf"
    )
    val bMap = remember(scenariosB) { scenariosB?.associateBy { it.id }.orEmpty() }
    val maxVal = max(1.0, max(listA.maxOf { it.latencyP99Ms }, scenariosB?.maxOfOrNull { it.latencyP99Ms } ?: 0.0))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendDot("A p50→p99", colors.slotA, colors)
            if (bMap.isNotEmpty()) LegendDot("B p50→p99", colors.slotB, colors)
        }
        listA.forEach { s ->
            val sb = bMap[s.id]
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = s.label,
                        style = BenchThemeTokens.LabelStyle.copy(fontSize = 11.sp),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                    )
                    val txt = if (sb != null) {
                        String.format(Locale.US, "%.1f / %.1f ms", s.latencyP99Ms, sb.latencyP99Ms)
                    } else {
                        String.format(Locale.US, "%.1f → %.1f ms", s.latencyP50Ms, s.latencyP99Ms)
                    }
                    Text(txt, style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp), color = colors.textSecondary, maxLines = 1)
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (sb != null) 16.dp else 9.dp)
                ) {
                    val w = size.width
                    fun mapX(ms: Double): Float = (sqrt(max(0.0, ms)) / sqrt(maxVal)).toFloat().coerceIn(0.02f, 1f) * w * anim

                    val yA = if (sb != null) 4.dp.toPx() else size.height / 2f
                    drawLine(colors.borderSubtle, Offset(0f, yA), Offset(w, yA), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                    val x50 = mapX(s.latencyP50Ms)
                    val x99 = mapX(s.latencyP99Ms)
                    drawLine(colors.slotA, Offset(x50, yA), Offset(x99, yA), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(colors.slotA, radius = 3.2.dp.toPx(), center = Offset(x50, yA))
                    drawCircle(colors.warn, radius = 3.2.dp.toPx(), center = Offset(x99, yA))

                    if (sb != null) {
                        val yB = 12.dp.toPx()
                        drawLine(colors.borderSubtle, Offset(0f, yB), Offset(w, yB), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                        val xb50 = mapX(sb.latencyP50Ms)
                        val xb99 = mapX(sb.latencyP99Ms)
                        drawLine(colors.slotB, Offset(xb50, yB), Offset(xb99, yB), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Round)
                        drawCircle(colors.slotB, radius = 3.dp.toPx(), center = Offset(xb99, yB))
                    }
                }
            }
        }
    }
}

/**
 * 1:1 PC Scenario Speed vs CPU Bar Chart (Logarithmic scale).
 */
@Composable
fun ScenarioSpeedCpuChart(
    scenariosA: List<ScenarioResult>,
    scenariosB: List<ScenarioResult>?,
    colors: BenchColors
) {
    val listA = scenariosA.filter { it.throughputMbps >= 0.001 }
    if (listA.isEmpty()) return
    var appeared by remember(listA, scenariosB) { mutableStateOf(false) }
    LaunchedEffect(listA, scenariosB) { appeared = true }
    val anim by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(600, easing = BenchThemeTokens.SmoothEaseOut),
        label = "scBarAnim"
    )
    val bMap = remember(scenariosB) { scenariosB?.associateBy { it.id }.orEmpty() }
    val hasB = bMap.isNotEmpty()
    val maxLogM = max(0.5, max(listA.maxOf { log10(1.0 + it.throughputMbps * 100.0) }, scenariosB?.maxOfOrNull { log10(1.0 + it.throughputMbps * 100.0) } ?: 0.0))
    val maxLogC = max(0.5, listA.maxOf { log10(1.0 + it.cpuMsPerMb) })

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendDot("A Mbps", colors.slotA, colors)
            if (hasB) LegendDot("B Mbps", colors.slotB, colors) else LegendDot("CPU ms/MB", colors.slotB, colors)
        }
        listA.forEach { s ->
            val sb = bMap[s.id]
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = s.label,
                        style = BenchThemeTokens.LabelStyle.copy(fontSize = 11.sp),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                    )
                    val txt = if (sb != null) {
                        val uA = if (s.throughputMbps in 0.0001..0.9999) "${fmt0(s.throughputMbps * 1000.0)}K" else "${fmtAdaptive(s.throughputMbps)}M"
                        val uB = if (sb.throughputMbps in 0.0001..0.9999) "${fmt0(sb.throughputMbps * 1000.0)}K" else "${fmtAdaptive(sb.throughputMbps)}M"
                        "$uA / $uB"
                    } else {
                        val sp = if (s.throughputMbps in 0.0001..0.9999) "${fmt1(s.throughputMbps * 1000.0)} Kbps" else "${fmtAdaptive(s.throughputMbps)} Mbps"
                        "$sp · ${fmt1(s.cpuMsPerMb)} ms/MB"
                    }
                    Text(txt, style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp), color = colors.textSecondary, maxLines = 1)
                }
                Canvas(modifier = Modifier.fillMaxWidth().height(13.dp)) {
                    val w = size.width
                    val h = 5.dp.toPx()
                    val r = CornerRadius(h / 2f, h / 2f)
                    drawRoundRect(colors.borderSubtle, Offset.Zero, Size(w, h), r)
                    val wM = (log10(1.0 + s.throughputMbps * 100.0) / maxLogM).toFloat().coerceIn(0f, 1f) * w * anim
                    if (wM > 0f) drawRoundRect(colors.slotA, Offset.Zero, Size(max(h, wM), h), r)

                    val y2 = 7.dp.toPx()
                    drawRoundRect(colors.borderSubtle, Offset(0f, y2), Size(w, h), r)
                    val w2 = if (sb != null) {
                        (log10(1.0 + sb.throughputMbps * 100.0) / maxLogM).toFloat().coerceIn(0f, 1f) * w * anim
                    } else {
                        (log10(1.0 + s.cpuMsPerMb) / maxLogC).toFloat().coerceIn(0f, 1f) * w * anim
                    }
                    if (w2 > 0f) drawRoundRect(colors.slotB, Offset(0f, y2), Size(max(h, w2), h), r)
                }
            }
        }
    }
}

@Composable
fun EnergyBreakdownBars(
    esA: EnergySurvivalReport,
    esB: EnergySurvivalReport?,
    strings: BenchStrings,
    colors: BenchColors
) {
    var appeared by remember(esA, esB) { mutableStateOf(false) }
    LaunchedEffect(esA, esB) { appeared = true }
    val animMul by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(550, easing = BenchThemeTokens.SmoothEaseOut),
        label = "bdAnim"
    )

    val rows = listOf(
        Triple(strings.bdCryptoIo, esA.breakdown.activeCryptoIoMj, esB?.breakdown?.activeCryptoIoMj),
        Triple(strings.bdWakeups, esA.breakdown.wakeupOverheadMj, esB?.breakdown?.wakeupOverheadMj),
        Triple(strings.bdHandshakes, esA.breakdown.handshakeChurnMj, esB?.breakdown?.handshakeChurnMj),
        Triple(strings.bdSleep, esA.breakdown.sleepQuiescenceMj, esB?.breakdown?.sleepQuiescenceMj),
        Triple(strings.bdTotal, esA.breakdown.totalSessionMj, esB?.breakdown?.totalSessionMj)
    )
    val maxVal = rows.maxOfOrNull { max(it.second, it.third ?: 0.0) }?.coerceAtLeast(1.0) ?: 1.0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (esB != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot("A", colors.slotA, colors)
                LegendDot("B", colors.slotB, colors)
            }
        }

        rows.forEach { (label, valA, valB) ->
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(label, style = BenchThemeTokens.LabelStyle, color = colors.textSecondary)
                    val valTxt = if (valB != null) {
                        String.format(Locale.US, "%.1f / %.1f mJ", valA, valB)
                    } else {
                        String.format(Locale.US, "%.1f mJ", valA)
                    }
                    Text(valTxt, style = BenchThemeTokens.MonoSmallStyle, color = colors.textPrimary)
                }
                Spacer(Modifier.height(4.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (valB != null) 13.dp else 6.dp)
                ) {
                    val w = size.width
                    val h = 5.dp.toPx()
                    val r = CornerRadius(h / 2f, h / 2f)
                    drawRoundRect(colors.borderSubtle, Offset.Zero, Size(w, h), r)
                    val wA = ((valA / maxVal).toFloat()).coerceIn(0f, 1f) * w * animMul
                    if (valA > 0.0 && wA > 0f) {
                        drawRoundRect(colors.slotA, Offset.Zero, Size(max(h, wA), h), r)
                    }
                    if (valB != null) {
                        val y2 = 7.dp.toPx()
                        drawRoundRect(colors.borderSubtle, Offset(0f, y2), Size(w, h), r)
                        val wB = ((valB / maxVal).toFloat()).coerceIn(0f, 1f) * w * animMul
                        if (valB > 0.0 && wB > 0f) {
                            drawRoundRect(colors.slotB, Offset(0f, y2), Size(max(h, wB), h), r)
                        }
                    }
                }
            }
        }
    }
}

/**
 * 1:1 PC QoS Scaling Chart: Power (mW) bars + overlaid CPU ms/MB trendline across QoS 0/1/2.
 */
@Composable
fun QosTiersBarChart(
    tiersA: List<QosTierSnapshot>,
    tiersB: List<QosTierSnapshot>?,
    colors: BenchColors
) {
    if (tiersA.isEmpty()) return
    var appeared by remember(tiersA, tiersB) { mutableStateOf(false) }
    LaunchedEffect(tiersA, tiersB) { appeared = true }
    val animMul by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(550, easing = BenchThemeTokens.SmoothEaseOut),
        label = "qosAnim"
    )

    val maxPower = max(
        tiersA.maxOfOrNull { it.estPowerMw } ?: 1.0,
        tiersB?.maxOfOrNull { it.estPowerMw } ?: 1.0
    ).coerceAtLeast(10.0)

    if (tiersA.size == 1) {
        val a = tiersA[0]
        val b = tiersB?.getOrNull(0)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "QoS ${a.qosLevel}",
                    style = BenchThemeTokens.MonoSmallStyle,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                val pwrTxt = if (b != null) {
                    String.format(Locale.US, "A: %.0f mW  ·  B: %.0f mW", a.estPowerMw, b.estPowerMw)
                } else {
                    String.format(Locale.US, "%.0f mW", a.estPowerMw)
                }
                Text(pwrTxt, style = BenchThemeTokens.MonoSmallStyle, color = colors.textSecondary)
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (b != null) 16.dp else 8.dp)
            ) {
                val w = size.width
                val barH = 6.dp.toPx()
                val rad = CornerRadius(barH / 2f, barH / 2f)
                drawRoundRect(colors.borderSubtle, Offset.Zero, Size(w, barH), rad)
                val wA = ((a.estPowerMw / maxPower).toFloat().coerceIn(0.04f, 1f)) * w * animMul
                drawRoundRect(colors.slotA, Offset.Zero, Size(max(barH, wA), barH), rad)
                if (b != null) {
                    val y2 = 9.dp.toPx()
                    drawRoundRect(colors.borderSubtle, Offset(0f, y2), Size(w, barH), rad)
                    val wB = ((b.estPowerMw / maxPower).toFloat().coerceIn(0.04f, 1f)) * w * animMul
                    drawRoundRect(colors.slotB, Offset(0f, y2), Size(max(barH, wB), barH), rad)
                }
            }
        }
        return
    }

    val maxCpuMb = max(
        1.0,
        max(tiersA.maxOf { it.cpuMsPerMb }, tiersB?.maxOfOrNull { it.cpuMsPerMb } ?: 0.0)
    ) * 1.18
    val linePath = remember { Path() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendDot("mW A", colors.slotA, colors)
            if (tiersB != null && tiersB.isNotEmpty()) LegendDot("mW B", colors.slotB, colors)
            LegendDot("CPU ms/MB", colors.pass, colors)
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
        ) {
            val count = tiersA.size
            val slotW = size.width / count.toFloat()
            val maxH = size.height - 6.dp.toPx()

            for (i in 0..2) {
                val y = size.height * (i / 2f)
                drawLine(colors.borderSubtle, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.8.dp.toPx())
            }

            for (idx in 0 until count) {
                val a = tiersA[idx]
                val b = tiersB?.getOrNull(idx)
                val centerX = slotW * idx + slotW * 0.5f
                val barW = if (b != null) (slotW * 0.24f).coerceAtMost(24.dp.toPx()) else (slotW * 0.34f).coerceAtMost(32.dp.toPx())
                val rad = CornerRadius(barW / 3f, barW / 3f)

                val hA = ((a.estPowerMw / maxPower).toFloat().coerceIn(0.06f, 1f)) * maxH * animMul
                val xA = if (b != null) centerX - barW - 3.dp.toPx() else centerX - barW / 2f
                drawRoundRect(
                    color = colors.slotA.copy(alpha = 0.82f),
                    topLeft = Offset(xA, size.height - hA),
                    size = Size(barW, max(4f, hA)),
                    cornerRadius = rad
                )

                if (b != null) {
                    val hB = ((b.estPowerMw / maxPower).toFloat().coerceIn(0.06f, 1f)) * maxH * animMul
                    val xB = centerX + 3.dp.toPx()
                    drawRoundRect(
                        color = colors.slotB.copy(alpha = 0.82f),
                        topLeft = Offset(xB, size.height - hB),
                        size = Size(barW, max(4f, hB)),
                        cornerRadius = rad
                    )
                }
            }

            // Overlaid CPU ms/MB line
            linePath.reset()
            tiersA.forEachIndexed { idx, a ->
                val cx = slotW * idx + slotW * 0.5f
                val y = size.height - ((a.cpuMsPerMb / maxCpuMb).toFloat().coerceIn(0f, 1f) * maxH * animMul)
                if (idx == 0) linePath.moveTo(cx, y) else linePath.lineTo(cx, y)
            }
            drawPath(linePath, color = colors.pass, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
            tiersA.forEachIndexed { idx, a ->
                val cx = slotW * idx + slotW * 0.5f
                val y = size.height - ((a.cpuMsPerMb / maxCpuMb).toFloat().coerceIn(0f, 1f) * maxH * animMul)
                drawCircle(colors.pass, radius = 3.5.dp.toPx(), center = Offset(cx, y))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            tiersA.forEachIndexed { idx, a ->
                val b = tiersB?.getOrNull(idx)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "QoS ${a.qosLevel}",
                        style = BenchThemeTokens.MonoSmallStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    val pwrTxt = if (b != null) {
                        String.format(Locale.US, "%.0f / %.0f mW", a.estPowerMw, b.estPowerMw)
                    } else {
                        String.format(Locale.US, "%.0f mW · %.1f cpu", a.estPowerMw, a.cpuMsPerMb)
                    }
                    Text(pwrTxt, style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp), color = colors.textSecondary)
                }
            }
        }
    }
}

/**
 * 1:1 PC 4-Domain Flowseal Distribution Chart.
 */
@Composable
fun DomainFlowChart(
    flowsA: List<DomainFlowMetrics>,
    flowsB: List<DomainFlowMetrics>?,
    colors: BenchColors
) {
    if (flowsA.isEmpty()) return
    var appeared by remember(flowsA, flowsB) { mutableStateOf(false) }
    LaunchedEffect(flowsA, flowsB) { appeared = true }
    val anim by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(550, easing = BenchThemeTokens.SmoothEaseOut),
        label = "domAnim"
    )
    val bMap = remember(flowsB) { flowsB?.associateBy { it.domain }.orEmpty() }
    val maxPkt = max(10L, max(flowsA.maxOf { it.packetsOk }, flowsB?.maxOfOrNull { it.packetsOk } ?: 0L)).toFloat()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        flowsA.forEach { d ->
            val db = bMap[d.domain] ?: flowsB?.getOrNull(flowsA.indexOf(d))
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val role = d.role.replace(Regex("""\([^)]*\)"""), "").trim()
                    Text(
                        text = if (role.isNotEmpty()) "${d.domain} · $role" else d.domain,
                        style = BenchThemeTokens.MonoSmallStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                    )
                    val right = if (db != null) {
                        "A ${d.packetsOk} · B ${db.packetsOk} · ${fmt1(d.avgRttMs)}/${fmt1(db.avgRttMs)}ms"
                    } else {
                        "${d.packetsOk} pkt · ${fmt1(d.sharePct)}% · ${fmt1(d.avgRttMs)}ms"
                    }
                    Text(right, style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp), color = colors.textSecondary, maxLines = 1)
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (db != null) 13.dp else 6.dp)
                ) {
                    val w = size.width
                    val h = 5.dp.toPx()
                    val r = CornerRadius(h / 2f, h / 2f)
                    drawRoundRect(colors.borderSubtle, Offset.Zero, Size(w, h), r)
                    val wA = (d.packetsOk / maxPkt).coerceIn(0f, 1f) * w * anim
                    if (wA > 0f) drawRoundRect(colors.slotA, Offset.Zero, Size(max(h, wA), h), r)
                    if (db != null) {
                        val y2 = 7.dp.toPx()
                        drawRoundRect(colors.borderSubtle, Offset(0f, y2), Size(w, h), r)
                        val wB = (db.packetsOk / maxPkt).coerceIn(0f, 1f) * w * anim
                        if (wB > 0f) drawRoundRect(colors.slotB, Offset(0f, y2), Size(max(h, wB), h), r)
                    }
                }
            }
        }
    }
}

/**
 * 1:1 PC Zero-I/O Micro Operations Chart (Log ops/sec).
 */
@Composable
fun MicroOpsChart(
    microA: List<MicroResult>,
    microB: List<MicroResult>?,
    colors: BenchColors
) {
    if (microA.isEmpty()) return
    var appeared by remember(microA, microB) { mutableStateOf(false) }
    LaunchedEffect(microA, microB) { appeared = true }
    val anim by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(550, easing = BenchThemeTokens.SmoothEaseOut),
        label = "microAnim"
    )
    val bMap = remember(microB) { microB?.associateBy { it.name }.orEmpty() }
    val maxLog = max(2.0, max(
        microA.maxOf { log10(max(10.0, it.opsPerSec)) },
        microB?.maxOfOrNull { log10(max(10.0, it.opsPerSec)) } ?: 0.0
    ))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        microA.forEach { m ->
            val mb = bMap[m.name]
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = m.name,
                        style = BenchThemeTokens.LabelStyle.copy(fontSize = 11.sp),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                    )
                    val right = if (mb != null) {
                        if (m.throughputMbps != null && m.throughputMbps > 0) {
                            "${fmt0(m.throughputMbps)} / ${fmt0(mb.throughputMbps ?: 0.0)} Mbps"
                        } else {
                            "${fmt0(m.nsPerOp)} / ${fmt0(mb.nsPerOp)} ns"
                        }
                    } else {
                        if (m.throughputMbps != null && m.throughputMbps > 0) {
                            "${fmt1(m.throughputMbps)} Mbps"
                        } else {
                            "${fmt1(m.nsPerOp)} ns/op"
                        }
                    }
                    Text(right, style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp), color = colors.textSecondary, maxLines = 1)
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (mb != null) 13.dp else 6.dp)
                ) {
                    val w = size.width
                    val h = 5.dp.toPx()
                    val r = CornerRadius(h / 2f, h / 2f)
                    drawRoundRect(colors.surfaceSubtle, Offset.Zero, Size(w, h), r)
                    val wA = (log10(max(10.0, m.opsPerSec)) / maxLog).toFloat().coerceIn(0f, 1f) * w * anim
                    drawRoundRect(colors.slotA, Offset.Zero, Size(max(h, wA), h), r)
                    if (mb != null) {
                        val y2 = 7.dp.toPx()
                        drawRoundRect(colors.surfaceSubtle, Offset(0f, y2), Size(w, h), r)
                        val wB = (log10(max(10.0, mb.opsPerSec)) / maxLog).toFloat().coerceIn(0f, 1f) * w * anim
                        drawRoundRect(colors.slotB, Offset(0f, y2), Size(max(h, wB), h), r)
                    }
                }
            }
        }
    }
}

/**
 * 1:1 PC Headroom Chart: Actual diagnostic value vs threshold line.
 */
@Composable
fun HeadroomChart(
    diagnostics: List<DiagnosticItem>,
    colors: BenchColors
) {
    val list = diagnostics.filter { it.threshold > 0.0 }
    if (list.isEmpty()) return
    var appeared by remember(list) { mutableStateOf(false) }
    LaunchedEffect(list) { appeared = true }
    val anim by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(550, easing = BenchThemeTokens.SmoothEaseOut),
        label = "hrAnim"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        list.forEach { d ->
            val col = when (d.severity.lowercase()) {
                "fail" -> colors.fail
                "warn" -> colors.warn
                else -> colors.pass
            }
            val isHigherBetter = d.id == "thermal_stability"
            val norm = if (isHigherBetter) {
                (d.metricValue / 100.0).coerceIn(0.0, 1.0)
            } else {
                (d.metricValue / max(0.01, d.threshold)).coerceIn(0.0, 1.0)
            }
            val threshFrac = if (isHigherBetter) (d.threshold / 100.0).coerceIn(0.0, 1.0).toFloat() else 1f

            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = d.title,
                        style = BenchThemeTokens.LabelStyle.copy(fontSize = 11.sp),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                    )
                    Text(
                        text = "${fmtAdaptive(d.metricValue)} / ${fmt0(d.threshold)}",
                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                        color = col,
                        maxLines = 1
                    )
                }
                Canvas(modifier = Modifier.fillMaxWidth().height(9.dp)) {
                    val w = size.width
                    val h = 6.dp.toPx()
                    val yTop = (size.height - h) / 2f
                    val r = CornerRadius(h / 2f, h / 2f)
                    drawRoundRect(colors.borderSubtle, Offset(0f, yTop), Size(w, h), r)
                    drawRoundRect(col, Offset(0f, yTop), Size(max(h, norm.toFloat() * w * anim), h), r)
                    val tx = threshFrac * w
                    drawLine(
                        color = colors.textPrimary.copy(alpha = 0.55f),
                        start = Offset(tx, 0f),
                        end = Offset(tx, size.height),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
internal fun LegendDot(label: String, color: Color, colors: BenchColors) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun fmt0(v: Double) = String.format(Locale.US, "%.0f", v)
private fun fmt1(v: Double) = String.format(Locale.US, "%.1f", v)
private fun fmtAdaptive(v: Double) = when {
    v > 0.0 && v < 1.0 -> String.format(Locale.US, "%.3f", v)
    v < 10.0 -> String.format(Locale.US, "%.2f", v)
    else -> String.format(Locale.US, "%.1f", v)
}
