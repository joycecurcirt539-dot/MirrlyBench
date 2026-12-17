package com.mirrly.bench.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirrly.bench.core.BenchStrings
import com.mirrly.bench.core.MultiRadarAxis
import com.mirrly.bench.core.MultiScorePillar
import com.mirrly.bench.core.NamedReport
import com.mirrly.bench.core.RankedEngineSummary
import com.mirrly.bench.core.TimePoint
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sin

@Composable
fun MultiLeaderboardBars(
    ranked: List<RankedEngineSummary>,
    strings: BenchStrings,
    colors: BenchColors
) {
    if (ranked.isEmpty()) return
    var appeared by remember(ranked) { mutableStateOf(false) }
    LaunchedEffect(ranked) { appeared = true }
    val anim by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(550, easing = BenchThemeTokens.SmoothEaseOut),
        label = "multiLead"
    )
    val maxScore = max(1000.0, ranked.maxOfOrNull { it.score.toDouble() } ?: 1000.0).toFloat()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ranked.forEach { item ->
            val slotColor = colors.slotColors[item.originalIndex.coerceIn(0, 4)]
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    ) {
                        StatusPillBadge("#${item.rank}", slotColor, colors)
                        Text(
                            text = item.label,
                            style = BenchThemeTokens.LabelStyle,
                            fontWeight = if (item.rank == 1) FontWeight.Bold else FontWeight.Medium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (item.rank > 1 && item.gapFromLeader > 0) {
                            Text(
                                text = "-${item.gapFromLeader}",
                                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                                color = colors.textMuted
                            )
                        }
                        Text(
                            text = "${item.score} ${strings.ptsSuffix}",
                            style = BenchThemeTokens.MonoSmallStyle,
                            fontWeight = FontWeight.Bold,
                            color = slotColor
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceElevated)
                ) {
                    val frac = ((item.score.toFloat() / maxScore) * anim).coerceIn(0.02f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(frac)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(slotColor)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MultiRadarChart(
    axes: List<MultiRadarAxis>,
    labels: List<String>,
    colors: BenchColors
) {
    if (axes.size < 3 || labels.isEmpty()) return
    var appeared by remember(axes, labels) { mutableStateOf(false) }
    LaunchedEffect(axes, labels) { appeared = true }
    val anim by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(650, easing = BenchThemeTokens.SmoothEaseOut),
        label = "multiRadar"
    )
    val n = axes.size

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            labels.forEachIndexed { idx, lbl ->
                LegendDot("#${idx + 1} $lbl", colors.slotColors[idx.coerceIn(0, 4)], colors)
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp),
            contentAlignment = Alignment.Center
        ) {
            val boxW = maxWidth
            val boxH = maxHeight
            val gridColor = colors.borderSubtle
            val palette = colors.slotColors
            Canvas(modifier = Modifier.matchParentSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val radius = (minOf(size.width, size.height) * 0.34f).coerceAtLeast(36f)
                val path = Path()

                for (ring in 1..4) {
                    val rr = radius * (ring / 4f)
                    path.reset()
                    for (i in 0 until n) {
                        val a = (-PI / 2.0) + (2.0 * PI * i / n)
                        val px = cx + rr * cos(a).toFloat()
                        val py = cy + rr * sin(a).toFloat()
                        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    path.close()
                    drawPath(path, gridColor, style = Stroke(width = 1.dp.toPx()))
                }
                for (i in 0 until n) {
                    val a = (-PI / 2.0) + (2.0 * PI * i / n)
                    drawLine(
                        color = gridColor,
                        start = Offset(cx, cy),
                        end = Offset(cx + radius * cos(a).toFloat(), cy + radius * sin(a).toFloat()),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                for (seriesIdx in labels.indices.reversed()) {
                    val col = palette[seriesIdx.coerceIn(0, 4)]
                    path.reset()
                    for (i in 0 until n) {
                        val a = (-PI / 2.0) + (2.0 * PI * i / n)
                        val v = (axes[i].values.getOrNull(seriesIdx) ?: 0f) * anim
                        val rr = radius * v.coerceIn(0.05f, 1f)
                        val px = cx + rr * cos(a).toFloat()
                        val py = cy + rr * sin(a).toFloat()
                        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    path.close()
                    drawPath(path, col.copy(alpha = if (labels.size > 2) 0.08f else 0.11f))
                    drawPath(path, col, style = Stroke(width = 2.2.dp.toPx(), join = StrokeJoin.Round))
                    for (i in 0 until n) {
                        val a = (-PI / 2.0) + (2.0 * PI * i / n)
                        val v = (axes[i].values.getOrNull(seriesIdx) ?: 0f) * anim
                        val rr = radius * v.coerceIn(0.05f, 1f)
                        drawCircle(col, 2.5.dp.toPx(), Offset(cx + rr * cos(a).toFloat(), cy + rr * sin(a).toFloat()))
                    }
                }
            }

            val rDp = (minOf(boxW, boxH) * 0.34f)
            val labelDist = rDp + 18.dp
            for (i in 0 until n) {
                val a = (-PI / 2.0) + (2.0 * PI * i / n)
                val dx = (labelDist.value * cos(a)).dp
                val dy = (labelDist.value * sin(a)).dp
                Text(
                    text = axes[i].label,
                    style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.offset(x = dx, y = dy)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MultiScorePillarsChart(
    pillars: List<MultiScorePillar>,
    labels: List<String>,
    colors: BenchColors
) {
    if (pillars.isEmpty() || labels.isEmpty()) return
    var appeared by remember(pillars, labels) { mutableStateOf(false) }
    LaunchedEffect(pillars, labels) { appeared = true }
    val anim by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(600, easing = BenchThemeTokens.SmoothEaseOut),
        label = "multiPillars"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            labels.forEachIndexed { idx, lbl ->
                LegendDot("#${idx + 1} $lbl", colors.slotColors[idx.coerceIn(0, 4)], colors)
            }
        }
        val visiblePillars = pillars.filter { p -> p.pts.any { it > 0.0 } }.ifEmpty { pillars }
        visiblePillars.forEach { p ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = p.label,
                        style = BenchThemeTokens.LabelStyle,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "/ ${p.maxPts.toInt()}",
                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                        color = colors.textMuted
                    )
                }
                labels.indices.forEach { idx ->
                    val pts = p.pts.getOrNull(idx) ?: 0.0
                    val note = p.notes.getOrNull(idx).orEmpty()
                    val col = colors.slotColors[idx.coerceIn(0, 4)]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "#${idx + 1}",
                            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 9.5.sp),
                            color = col,
                            modifier = Modifier.width(18.dp)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceSubtle)
                        ) {
                            val frac = ((pts / p.maxPts.coerceAtLeast(1.0)).toFloat() * anim).coerceIn(0.02f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(col)
                            )
                        }
                        Text(
                            text = "${pts.toInt()} · $note",
                            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 9.5.sp),
                            color = colors.textSecondary,
                            maxLines = 1,
                            modifier = Modifier.width(104.dp),
                            textAlign = TextAlign.End
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MultiTimelineChart(
    series: List<NamedSeriesPoints>,
    isLatencyChart: Boolean,
    colors: BenchColors
) {
    val valid = series.filter { it.points.size >= 2 }
    if (valid.isEmpty()) return
    var appeared by remember(valid) { mutableStateOf(false) }
    LaunchedEffect(valid) { appeared = true }
    val anim by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(650, easing = BenchThemeTokens.SmoothEaseOut),
        label = "multiTimeline"
    )
    val rawMax = valid.flatMap { it.points }.maxOfOrNull { if (isLatencyChart) it.p99Ms else it.mbps } ?: 1.0
    val subMbps = !isLatencyChart && rawMax > 0.0 && rawMax < 1.0
    val maxVal = if (subMbps) max(0.01, rawMax) else max(1.0, rawMax)
    val unit = if (isLatencyChart) "ms" else if (subMbps) "Kbps" else "Mbps"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            valid.forEach { s ->
                val avg = s.points.map { if (isLatencyChart) it.p99Ms else it.mbps }.average()
                val shownAvg = if (subMbps) avg * 1000.0 else avg
                LegendDot(
                    label = "#${s.index + 1} ${s.label} (${fmtMetricShort(shownAvg)} $unit)",
                    color = colors.slotColors[s.index.coerceIn(0, 4)],
                    colors = colors
                )
            }
        }

        val gridCol = colors.borderSubtle
        val palette = colors.slotColors
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
        ) {
            val h = size.height
            val w = size.width
            for (g in 1..3) {
                val y = h * (g / 4f)
                drawLine(gridCol, Offset(0f, y), Offset(w, y), 1.dp.toPx())
            }
            valid.forEach { s ->
                val col = palette[s.index.coerceIn(0, 4)]
                val pts = s.points
                val linePath = Path()
                pts.forEachIndexed { i, pt ->
                    val x = if (pts.size == 1) w else (i.toFloat() / (pts.size - 1)) * w * anim
                    val rawY = if (isLatencyChart) pt.p99Ms else pt.mbps
                    val y = h - ((rawY / maxVal).toFloat().coerceIn(0f, 1f) * (h - 10.dp.toPx())) - 5.dp.toPx()
                    if (i == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
                }
                drawPath(linePath, col, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

data class NamedSeriesPoints(
    val index: Int,
    val label: String,
    val points: List<TimePoint>
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MultiScenarioSpeedCpuChart(
    entries: List<NamedReport>,
    colors: BenchColors
) {
    val scenarios = entries.firstOrNull()?.report?.scenarios.orEmpty()
    if (scenarios.isEmpty()) return
    var appeared by remember(entries) { mutableStateOf(false) }
    LaunchedEffect(entries) { appeared = true }
    val anim by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(550, easing = BenchThemeTokens.SmoothEaseOut),
        label = "multiScSpeed"
    )
    val allMbps = entries.flatMap { it.report.scenarios }.map { it.throughputMbps }
    val maxLog = max(1.0, log10(1.0 + (allMbps.maxOrNull() ?: 10.0)))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            entries.forEachIndexed { idx, e ->
                LegendDot("#${idx + 1} ${e.label}", colors.slotColors[idx.coerceIn(0, 4)], colors)
            }
        }
        scenarios.forEachIndexed { sIdx, baseSc ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = baseSc.label,
                    style = BenchThemeTokens.LabelStyle,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                entries.forEachIndexed { eIdx, e ->
                    val sc = e.report.scenarios.firstOrNull { it.id == baseSc.id }
                        ?: e.report.scenarios.getOrNull(sIdx)
                    if (sc != null) {
                        val col = colors.slotColors[eIdx.coerceIn(0, 4)]
                        val barFrac = if (sc.throughputMbps > 0.0) {
                            ((log10(1.0 + sc.throughputMbps) / maxLog).toFloat() * anim).coerceIn(0.03f, 1f)
                        } else 0.02f
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(colors.surfaceSubtle)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(barFrac)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(col)
                                )
                            }
                            val txt = buildString {
                                if (sc.throughputMbps in 0.0001..0.9999) append("${String.format(Locale.US, "%.0f", sc.throughputMbps * 1000.0)}K")
                                else if (sc.throughputMbps > 0.0) append("${fmtMetricShort(sc.throughputMbps)}M")
                                else if (sc.rps > 0.0) append("${sc.rps.toInt()}rps")
                                else append("${String.format(Locale.US, "%.2f", sc.engineCpuPct)}%CPU")
                                if (sc.cpuMsPerMb > 0.0) append("·${String.format(Locale.US, "%.1f", sc.cpuMsPerMb)}ms/M")
                            }
                            Text(
                                text = txt,
                                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 9.5.sp),
                                color = col,
                                maxLines = 1,
                                modifier = Modifier.width(108.dp),
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MultiLatencyProfileChart(
    entries: List<NamedReport>,
    colors: BenchColors
) {
    val scenarios = entries.firstOrNull()?.report?.scenarios?.filter { it.latencyP99Ms > 0.0 }.orEmpty()
    if (scenarios.isEmpty()) return
    var appeared by remember(entries) { mutableStateOf(false) }
    LaunchedEffect(entries) { appeared = true }
    val anim by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(550, easing = BenchThemeTokens.SmoothEaseOut),
        label = "multiLat"
    )
    val maxLat = max(1.0, entries.flatMap { it.report.scenarios }.maxOfOrNull { it.latencyP99Ms } ?: 10.0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            entries.forEachIndexed { idx, e ->
                LegendDot("#${idx + 1} ${e.label} (p50→p99)", colors.slotColors[idx.coerceIn(0, 4)], colors)
            }
        }
        scenarios.forEachIndexed { sIdx, baseSc ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = baseSc.label,
                    style = BenchThemeTokens.LabelStyle,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                entries.forEachIndexed { eIdx, e ->
                    val sc = e.report.scenarios.firstOrNull { it.id == baseSc.id }
                        ?: e.report.scenarios.getOrNull(sIdx)
                    if (sc != null && sc.latencyP99Ms > 0.0) {
                        val col = colors.slotColors[eIdx.coerceIn(0, 4)]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(10.dp)
                            ) {
                                val cy = size.height / 2f
                                drawLine(col.copy(alpha = 0.25f), Offset(0f, cy), Offset(size.width, cy), 1.dp.toPx())
                                val x50 = ((sc.latencyP50Ms / maxLat).toFloat().coerceIn(0f, 1f)) * size.width * anim
                                val x99 = ((sc.latencyP99Ms / maxLat).toFloat().coerceIn(0f, 1f)) * size.width * anim
                                drawLine(col, Offset(x50, cy), Offset(x99, cy), 3.dp.toPx(), cap = StrokeCap.Round)
                                drawCircle(col.copy(alpha = 0.6f), 2.5.dp.toPx(), Offset(x50, cy))
                                drawCircle(col, 3.2.dp.toPx(), Offset(x99, cy))
                            }
                            Text(
                                text = "${fmtMetricShort(sc.latencyP50Ms)}/${fmtMetricShort(sc.latencyP99Ms)}ms",
                                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 9.5.sp),
                                color = col,
                                maxLines = 1,
                                modifier = Modifier.width(96.dp),
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MultiEnergyQosMicroChart(
    entries: List<NamedReport>,
    mode: String, // "energy" | "qos" | "domains" | "micro"
    strings: BenchStrings,
    colors: BenchColors
) {
    var appeared by remember(entries, mode) { mutableStateOf(false) }
    LaunchedEffect(entries, mode) { appeared = true }
    val anim by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(550, easing = BenchThemeTokens.SmoothEaseOut),
        label = "multiGroupBar"
    )

    val rows: List<Pair<String, List<Double>>> = remember(entries, mode, strings) {
        when (mode) {
            "energy" -> listOf(
                strings.bdCryptoIo to entries.map { it.report.energySurvival?.breakdown?.activeCryptoIoMj ?: 0.0 },
                strings.bdWakeups to entries.map { it.report.energySurvival?.breakdown?.wakeupOverheadMj ?: 0.0 },
                strings.bdHandshakes to entries.map { it.report.energySurvival?.breakdown?.handshakeChurnMj ?: 0.0 },
                strings.bdSleep to entries.map { it.report.energySurvival?.breakdown?.sleepQuiescenceMj ?: 0.0 },
                strings.bdTotal to entries.map { it.report.energySurvival?.breakdown?.totalSessionMj ?: 0.0 }
            ).filter { (_, vals) -> vals.any { it > 0.0 } }

            "qos" -> {
                val baseTiers = entries.firstNotNullOfOrNull { it.report.energySurvival?.qosTiers?.takeIf { q -> q.isNotEmpty() } }
                    .orEmpty()
                baseTiers.mapIndexed { tIdx, qt ->
                    "QoS ${qt.qosLevel} · ${qt.label}" to entries.map { e ->
                        e.report.energySurvival?.qosTiers?.getOrNull(tIdx)?.estPowerMw ?: 0.0
                    }
                }
            }

            "domains" -> {
                val baseDom = entries.firstNotNullOfOrNull { it.report.energySurvival?.domainFlows?.takeIf { d -> d.isNotEmpty() } }
                    .orEmpty()
                baseDom.mapIndexed { dIdx, dom ->
                    "${dom.domain} (${dom.role})" to entries.map { e ->
                        e.report.energySurvival?.domainFlows?.getOrNull(dIdx)?.avgRttMs ?: 0.0
                    }
                }
            }

            else -> {
                val baseMicro = entries.firstOrNull { it.report.microResults.isNotEmpty() }?.report?.microResults.orEmpty()
                baseMicro.mapIndexed { mIdx, m ->
                    m.name to entries.map { e ->
                        val match = e.report.microResults.firstOrNull { it.name == m.name }
                            ?: e.report.microResults.getOrNull(mIdx)
                        match?.opsPerSec ?: 0.0
                    }
                }
            }
        }
    }
    if (rows.isEmpty()) return
    val maxVal = max(1.0, rows.flatMap { it.second }.maxOrNull() ?: 1.0)
    val unitSuffix = when (mode) {
        "energy" -> " mJ"
        "qos" -> " mW"
        "domains" -> " ms"
        else -> " ops/s"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            entries.forEachIndexed { idx, e ->
                LegendDot("#${idx + 1} ${e.label}", colors.slotColors[idx.coerceIn(0, 4)], colors)
            }
        }
        rows.forEach { (title, vals) ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = BenchThemeTokens.LabelStyle,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                vals.forEachIndexed { eIdx, v ->
                    val col = colors.slotColors[eIdx.coerceIn(0, 4)]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceSubtle)
                        ) {
                            val frac = ((v / maxVal).toFloat() * anim).coerceIn(0.02f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(col)
                            )
                        }
                        val vStr = if (mode == "micro") fmtCompact(v) + unitSuffix else fmtMetricShort(v) + unitSuffix
                        Text(
                            text = vStr,
                            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 9.5.sp),
                            color = col,
                            maxLines = 1,
                            modifier = Modifier.width(88.dp),
                            textAlign = TextAlign.End
                        )
                    }
                }
            }
        }
    }
}

private fun fmtMetricShort(v: Double): String = when {
    v > 0.0 && v < 1.0 -> String.format(Locale.US, "%.2f", v)
    v < 100.0 -> String.format(Locale.US, "%.1f", v)
    else -> String.format(Locale.US, "%.0f", v)
}

private fun fmtCompact(ops: Double): String = when {
    ops >= 1_000_000.0 -> String.format(Locale.US, "%.1fM", ops / 1_000_000.0)
    ops >= 1_000.0 -> String.format(Locale.US, "%.1fK", ops / 1_000.0)
    else -> String.format(Locale.US, "%.0f", ops)
}
