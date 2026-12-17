package com.mirrly.bench.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirrly.bench.core.BenchReport
import com.mirrly.bench.core.BenchStrings
import com.mirrly.bench.core.MultiBenchVerdict
import com.mirrly.bench.core.NamedReport
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SummarySectionMulti(
    strings: BenchStrings,
    colors: BenchColors,
    entries: List<NamedReport>,
    verdict: MultiBenchVerdict,
    scrollOffsetPx: Int,
    onApplyLabOverrides: (Map<String, String>, String?) -> Unit = { _, _ -> }
) {
    var showScoreHint by remember { mutableStateOf(false) }
    val scrollFrac = (scrollOffsetPx / 600f).coerceIn(0f, 1f)
    val heroAccent = colors.slotColors[verdict.leaderIndex.coerceIn(0, 4)]

    GroupBlock(
        title = strings.podiumCard,
        colors = colors,
        hintKey = "score",
        expandedHintKey = if (showScoreHint) "score" else null,
        hintText = strings.scoreSystemHint,
        onToggleHint = { showScoreHint = !showScoreHint },
        modifier = Modifier
            .staggeredEntrance(0)
            .graphicsLayer {
                scaleX = 1f - scrollFrac * 0.03f
                scaleY = 1f - scrollFrac * 0.03f
                alpha = (1f - scrollFrac * 0.25f).coerceIn(0.75f, 1f)
            },
        cardModifier = Modifier.lightSweep(
            isEnabled = true,
            shape = BenchThemeTokens.CardShape,
            sweepColor = heroAccent
        ),
        trailing = {
            StatusPillBadge(text = "${entries.size}x", color = heroAccent, colors = colors)
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                ) {
                    TrophyIcon(heroAccent)
                    Text(
                        text = verdict.headline,
                        style = BenchThemeTokens.TitleStyle.copy(fontSize = 15.5.sp),
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusPillBadge(text = verdict.gradeLabel, color = heroAccent, colors = colors)
            }
            Text(
                text = verdict.summaryReason,
                style = BenchThemeTokens.LabelStyle,
                color = colors.textSecondary,
                lineHeight = 16.sp
            )
        }
        Hairline(colors, inset = false)
        MultiLeaderboardBars(verdict.ranked, strings, colors)
    }

    if (verdict.radarAxes.size >= 3) {
        GroupBlock(title = strings.radarCard, colors = colors, modifier = Modifier.staggeredEntrance(1)) {
            MultiRadarChart(verdict.radarAxes, entries.map { it.label }, colors)
        }
    }

    if (verdict.pillars.isNotEmpty()) {
        GroupBlock(title = strings.pillarsCard, colors = colors, modifier = Modifier.staggeredEntrance(2)) {
            MultiScorePillarsChart(verdict.pillars, entries.map { it.label }, colors)
        }
    }

    GroupBlock(title = strings.strengthsWeakCard, colors = colors, modifier = Modifier.staggeredEntrance(3)) {
        verdict.ranked.forEachIndexed { idx, r ->
            if (idx > 0) Hairline(colors, inset = false)
            val col = colors.slotColors[r.originalIndex.coerceIn(0, 4)]
            EngineHighlightBlock(
                engineLabel = "#${r.rank} · ${r.label} · ${r.score} ${strings.ptsSuffix}",
                accent = col,
                strengths = r.strengths,
                weaknesses = r.weaknesses,
                strings = strings,
                colors = colors
            )
        }
    }

    if (entries.size >= 2 && (entries.first().label.startsWith("База") || entries.first().label.startsWith("Baseline"))) {
        LabImpactTableCard(strings, colors, entries, onApplyLabOverrides, Modifier.staggeredEntrance(4))
    }

    MirrlyGapMapCard(strings, colors, entries, Modifier.staggeredEntrance(4))

    EffectiveSettingsCard(strings, colors, entries, Modifier.staggeredEntrance(4))

    DetailedConclusionsCard(strings, colors, verdict.detailedConclusions, Modifier.staggeredEntrance(4))

    var selectedAdviceIdx by remember(verdict) { mutableIntStateOf(if (verdict.ranked.size > 1) 1 else 0) }
    val safeAdvIdx = selectedAdviceIdx.coerceIn(0, verdict.ranked.lastIndex)
    val advTarget = verdict.ranked[safeAdvIdx]
    GroupBlock(
        title = if (advTarget.rank > 1) strings.adviceCardDuel else strings.adviceCardSingle,
        colors = colors,
        modifier = Modifier.staggeredEntrance(5)
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            verdict.ranked.forEachIndexed { idx, item ->
                CompactChip(
                    text = "#${item.rank} ${item.label}",
                    selected = idx == safeAdvIdx,
                    accent = colors.slotColors[item.originalIndex.coerceIn(0, 4)],
                    colors = colors,
                    onClick = { selectedAdviceIdx = idx }
                )
            }
        }
        Hairline(colors, inset = false)
        if (advTarget.adviceList.isEmpty()) {
            Text(
                text = "-",
                style = BenchThemeTokens.LabelStyle,
                color = colors.textSecondary,
                modifier = Modifier.padding(12.dp)
            )
        } else {
            advTarget.adviceList.take(5).forEachIndexed { idx, advice ->
                if (idx > 0) Hairline(colors)
                AdviceRow(advice, strings, colors)
            }
        }
    }

    val tsScenarios = remember(entries) {
        entries.firstNotNullOfOrNull { e ->
            e.report.scenarios.filter { it.timeseries.size >= 2 }.takeIf { it.isNotEmpty() }
        }.orEmpty()
    }
    if (tsScenarios.isNotEmpty()) {
        var tsIdx by remember(entries) { mutableIntStateOf(0) }
        val safeTsIdx = tsIdx.coerceIn(0, tsScenarios.lastIndex)
        val selSc = tsScenarios[safeTsIdx]
        val series = entries.mapIndexed { idx, e ->
            val pts = e.report.scenarios.firstOrNull { it.id == selSc.id }?.timeseries
                ?: e.report.scenarios.getOrNull(safeTsIdx)?.timeseries
                ?: emptyList()
            NamedSeriesPoints(idx, e.label, pts)
        }
        if (series.any { it.points.size >= 2 }) {
            GroupBlock(title = strings.chartTimelineTitle, colors = colors, modifier = Modifier.staggeredEntrance(6)) {
                if (tsScenarios.size > 1) {
                    ScenarioChipStrip(tsScenarios, safeTsIdx, colors) { tsIdx = it }
                }
                MultiTimelineChart(series, isLatencyChart = false, colors = colors)
            }
        }
    }

    if (entries.any { it.report.scenarios.isNotEmpty() }) {
        GroupBlock(title = strings.chartScenarioSpeedTitle, colors = colors, modifier = Modifier.staggeredEntrance(7)) {
            MultiScenarioSpeedCpuChart(entries, colors)
        }
    }
    if (entries.any { it.report.energySurvival != null }) {
        GroupBlock(title = strings.phaseCard, colors = colors, modifier = Modifier.staggeredEntrance(8)) {
            MultiEnergyQosMicroChart(entries, mode = "energy", strings = strings, colors = colors)
        }
    }
}

@Composable
internal fun ChartsSectionMulti(
    strings: BenchStrings,
    colors: BenchColors,
    entries: List<NamedReport>,
    verdict: MultiBenchVerdict
) {
    var count = 0
    val tsScenarios = remember(entries) {
        entries.firstNotNullOfOrNull { e ->
            e.report.scenarios.filter { it.timeseries.size >= 2 }.takeIf { it.isNotEmpty() }
        }.orEmpty()
    }
    if (tsScenarios.isNotEmpty()) {
        var tsIdx by remember(entries) { mutableIntStateOf(0) }
        val safeTsIdx = tsIdx.coerceIn(0, tsScenarios.lastIndex)
        val selSc = tsScenarios[safeTsIdx]
        val series = entries.mapIndexed { idx, e ->
            val pts = e.report.scenarios.firstOrNull { it.id == selSc.id }?.timeseries
                ?: e.report.scenarios.getOrNull(safeTsIdx)?.timeseries
                ?: emptyList()
            NamedSeriesPoints(idx, e.label, pts)
        }
        if (series.any { it.points.size >= 2 }) {
            GroupBlock(title = strings.chartTimelineTitle, colors = colors, modifier = Modifier.staggeredEntrance(0)) {
                if (tsScenarios.size > 1) {
                    ScenarioChipStrip(tsScenarios, safeTsIdx, colors) { tsIdx = it }
                }
                MultiTimelineChart(series, isLatencyChart = false, colors = colors)
            }
            GroupBlock(title = strings.chartStabilityTitle, colors = colors, modifier = Modifier.staggeredEntrance(1)) {
                MultiTimelineChart(series, isLatencyChart = true, colors = colors)
            }
            count += 2
        }
    }
    if (verdict.radarAxes.size >= 3) {
        GroupBlock(title = strings.radarCard, colors = colors, modifier = Modifier.staggeredEntrance(2)) {
            MultiRadarChart(verdict.radarAxes, entries.map { it.label }, colors)
        }
        count++
    }
    if (verdict.pillars.isNotEmpty()) {
        GroupBlock(title = strings.pillarsCard, colors = colors, modifier = Modifier.staggeredEntrance(3)) {
            MultiScorePillarsChart(verdict.pillars, entries.map { it.label }, colors)
        }
        count++
    }
    if (entries.any { it.report.scenarios.isNotEmpty() }) {
        GroupBlock(title = strings.chartScenarioSpeedTitle, colors = colors, modifier = Modifier.staggeredEntrance(4)) {
            MultiScenarioSpeedCpuChart(entries, colors)
        }
        GroupBlock(title = strings.chartLatencyTitle, colors = colors, modifier = Modifier.staggeredEntrance(5)) {
            MultiLatencyProfileChart(entries, colors)
        }
        count += 2
    }
    if (entries.any { it.report.energySurvival != null }) {
        GroupBlock(title = strings.phaseCard, colors = colors, modifier = Modifier.staggeredEntrance(6)) {
            MultiEnergyQosMicroChart(entries, mode = "energy", strings = strings, colors = colors)
        }
        count++
        if (entries.any { it.report.energySurvival?.qosTiers?.isNotEmpty() == true }) {
            GroupBlock(title = strings.qosChartCard, colors = colors, modifier = Modifier.staggeredEntrance(7)) {
                MultiEnergyQosMicroChart(entries, mode = "qos", strings = strings, colors = colors)
            }
            count++
        }
        if (entries.any { it.report.energySurvival?.domainFlows?.isNotEmpty() == true }) {
            GroupBlock(title = strings.chartDomainsTitle, colors = colors, modifier = Modifier.staggeredEntrance(8)) {
                MultiEnergyQosMicroChart(entries, mode = "domains", strings = strings, colors = colors)
            }
            count++
        }
    }
    if (entries.any { it.report.microResults.isNotEmpty() }) {
        GroupBlock(title = strings.chartMicroTitle, colors = colors, modifier = Modifier.staggeredEntrance(8)) {
            MultiEnergyQosMicroChart(entries, mode = "micro", strings = strings, colors = colors)
        }
        count++
    }
    val leaderDiag = entries.getOrNull(verdict.leaderIndex)?.report?.diagnostics.orEmpty()
    if (leaderDiag.isNotEmpty()) {
        GroupBlock(title = "${strings.chartHeadroomTitle} (#1 ${verdict.leaderName})", colors = colors) {
            HeadroomChart(leaderDiag, colors)
        }
        count++
    }
    if (count == 0) {
        GroupBlock(title = strings.subCharts, colors = colors) {
            Text(strings.noChartsYet, style = BenchThemeTokens.LabelStyle, color = colors.textSecondary, modifier = Modifier.padding(14.dp))
        }
    }
}

@Composable
internal fun MatrixSectionMulti(
    strings: BenchStrings,
    colors: BenchColors,
    entries: List<NamedReport>
) {
    val hScroll = rememberScrollState()
    val reports = entries.map { it.report }

    data class MultiMetricRow(
        val label: String,
        val values: List<Double?>,
        val higherIsBetter: Boolean,
        val formatter: (Double) -> String
    )

    val rows = remember(reports, strings) {
        listOf(
            MultiMetricRow(strings.mxScore, reports.map { it.summary.score.toDouble() }, true) { String.format(Locale.US, "%.0f", it) },
            MultiMetricRow(strings.mxEnergyScore, reports.map { it.energySurvival?.energyScore?.toDouble() }, true) { String.format(Locale.US, "%.0f", it) },
            MultiMetricRow(strings.mxSurvivalScore, reports.map { it.energySurvival?.survivalScore?.toDouble() }, true) { String.format(Locale.US, "%.0f", it) },
            MultiMetricRow(strings.metricDelivery, reports.map { it.energySurvival?.packetDeliveryPct }, true) { String.format(Locale.US, "%.2f%%", it) },
            MultiMetricRow(strings.metricEnergyPerMb, reports.map { it.energySurvival?.energyMjPerMb?.takeIf { v -> v > 0.0 } }, false) { String.format(Locale.US, "%.2f mJ", it) },
            MultiMetricRow(strings.metricEnergyPer1kRpc, reports.map { it.energySurvival?.energyMjPer1kRpc?.takeIf { v -> v > 0.0 } }, false) { String.format(Locale.US, "%.1f mJ", it) },
            MultiMetricRow(strings.mxActivePower, reports.map { it.energySurvival?.activePowerMw?.takeIf { v -> v > 0.0 } }, false) { String.format(Locale.US, "%.0f mW", it) },
            MultiMetricRow(strings.mxSleepPower, reports.map { it.energySurvival?.idleSleepPowerMw?.takeIf { v -> v > 0.0 } }, false) { String.format(Locale.US, "%.1f mW", it) },
            MultiMetricRow(strings.mxScreenWake, reports.map { it.energySurvival?.screenWakeSurvivalPct }, true) { String.format(Locale.US, "%.1f%%", it) },
            MultiMetricRow(strings.mxWakeTtr, reports.map { it.energySurvival?.wakeFirstByteP99Ms?.takeIf { v -> v > 0.0 } }, false) { String.format(Locale.US, "%.1f ms", it) },
            MultiMetricRow(strings.mxHeatIndex, reports.map { it.energySurvival?.thermalHeatIndex?.takeIf { v -> v > 0.0 } }, false) { String.format(Locale.US, "%.1f", it) },
            MultiMetricRow(strings.mxSustainedMbps, reports.map { it.summary.sustainedMbps }, true) {
                if (it > 0.0 && it < 1.0) String.format(Locale.US, "%.0f Kbps", it * 1000.0)
                else String.format(Locale.US, "%.1f", it)
            },
            MultiMetricRow(strings.metricChatRps, reports.map { it.summary.chatRps }, true) { String.format(Locale.US, "%.0f", it) },
            MultiMetricRow(strings.mxLatencyP99, reports.map { it.summary.p99Ms.takeIf { v -> v > 0.0 } }, false) { String.format(Locale.US, "%.2f", it) },
            MultiMetricRow(strings.metricCpuPerMb, reports.map { it.summary.cpuMsPerMb.takeIf { c -> c > 0.0 } }, false) { String.format(Locale.US, "%.2f", it) },
            MultiMetricRow(strings.metricPeakRss, reports.map { (it.processMetrics?.peakRssMb ?: it.summary.peakRssMb).takeIf { v -> v > 0.0 } }, false) { String.format(Locale.US, "%.1f MB", it) },
            MultiMetricRow(strings.mxOsCpuTotal, reports.map { it.processMetrics?.osCpuTotalMs?.takeIf { v -> v > 0.0 } }, false) { String.format(Locale.US, "%.0f ms", it) },
            MultiMetricRow(strings.mxCtxtSwitches, reports.map { it.processMetrics?.totalCtxtSwitches?.toDouble()?.takeIf { v -> v > 0.0 } }, false) { String.format(Locale.US, "%.0f", it) }
        ).filter { row -> row.values.any { it != null } }
    }

    GroupBlock(title = "${strings.subMatrix} (${entries.size})", colors = colors) {
        Column(modifier = Modifier.fillMaxWidth().horizontalScroll(hScroll)) {
            Row(
                modifier = Modifier
                    .background(colors.surfaceSubtle)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.colMetric,
                    style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textMuted,
                    modifier = Modifier.width(136.dp)
                )
                entries.forEachIndexed { idx, e ->
                    Text(
                        text = "#${idx + 1} ${e.label}",
                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = colors.slotColors[idx.coerceIn(0, 4)],
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(92.dp).padding(horizontal = 4.dp)
                    )
                }
            }
            rows.forEach { row ->
                Hairline(colors, inset = false)
                val nonNull = row.values.filterNotNull()
                val bestVal = if (row.higherIsBetter) nonNull.maxOrNull() else nonNull.minOrNull()
                val worstVal = if (row.higherIsBetter) nonNull.minOrNull() else nonNull.maxOrNull()
                val allSame = bestVal != null && bestVal == worstVal
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = row.label,
                        style = BenchThemeTokens.LabelStyle,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(136.dp).padding(end = 6.dp)
                    )
                    row.values.forEachIndexed { idx, v ->
                        val cellColor = when {
                            v == null -> colors.textMuted
                            allSame -> colors.textPrimary
                            v == bestVal -> colors.pass
                            v == worstVal -> colors.warn
                            else -> colors.textSecondary
                        }
                        Text(
                            text = if (v == null) "—" else row.formatter(v),
                            style = BenchThemeTokens.MonoSmallStyle.copy(
                                fontSize = 10.5.sp,
                                fontWeight = if (v != null && v == bestVal && !allSame) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = cellColor,
                            maxLines = 1,
                            modifier = Modifier.width(92.dp).padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScenariosSectionMulti(
    colors: BenchColors,
    entries: List<NamedReport>
) {
    var pickedIdx by remember(entries) { mutableIntStateOf(0) }
    val safeIdx = pickedIdx.coerceIn(0, entries.lastIndex)
    val chosen = entries[safeIdx]
    val accent = colors.slotColors[safeIdx.coerceIn(0, 4)]

    GroupBlock(title = "#${safeIdx + 1} · ${chosen.label}", colors = colors) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            entries.forEachIndexed { idx, e ->
                CompactChip(
                    text = "#${idx + 1} ${e.label}",
                    selected = idx == safeIdx,
                    accent = colors.slotColors[idx.coerceIn(0, 4)],
                    colors = colors,
                    onClick = { pickedIdx = idx }
                )
            }
        }
        chosen.report.scenarios.forEachIndexed { idx, sc ->
            Hairline(colors)
            ScenarioRow(sc = sc, accent = accent, colors = colors)
        }
    }
}
