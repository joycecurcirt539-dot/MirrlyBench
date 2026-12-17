package com.mirrly.bench.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirrly.bench.ObserveScrollDirection
import com.mirrly.bench.core.AbComparison
import com.mirrly.bench.core.ActiveReportBundle
import com.mirrly.bench.core.AdviceItem
import com.mirrly.bench.core.AdviceSeverity
import com.mirrly.bench.core.BenchAdviceEngine
import com.mirrly.bench.core.BenchReport
import com.mirrly.bench.core.BenchStrings
import com.mirrly.bench.core.BenchVerdict
import com.mirrly.bench.core.AppLang
import com.mirrly.bench.core.BenchmarkJsonParser
import com.mirrly.bench.core.CarrierSimReport
import com.mirrly.bench.core.ConclusionBlock
import com.mirrly.bench.core.EngineHighlight
import com.mirrly.bench.core.LiveProbeSnapshot
import com.mirrly.bench.core.NamedReport
import com.mirrly.bench.core.ScenarioResult
import com.mirrly.bench.core.WinnerSlot
import com.mirrly.bench.core.computeLabDeltas
import com.mirrly.bench.core.computeMirrlyGapFindings
import com.mirrly.bench.core.dedupeNamedReports
import com.mirrly.bench.core.hasMixedDisciplines
import com.mirrly.bench.core.resolveReportDiscipline
import kotlinx.coroutines.delay
import java.util.Locale

private enum class ReportSubTab { SUMMARY, CHARTS, MATRIX, SCENARIOS, LOG }

@Composable
fun ReportScreen(
    strings: BenchStrings,
    colors: BenchColors,
    bundle: ActiveReportBundle?,
    onScrollHideTop: (Boolean) -> Unit,
    onExportJson: (BenchReport) -> Unit,
    onCopySummary: (ActiveReportBundle) -> Unit,
    onApplyLabOverrides: (Map<String, String>, String?) -> Unit = { _, _ -> }
) {
    val haptics = LocalBenchHaptics.current
    if (bundle == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 88.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NavReportIcon(colors.textMuted, active = false)
                Text(
                    text = strings.reportEmpty,
                    style = BenchThemeTokens.LabelStyle,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val entries = remember(bundle) { dedupeNamedReports(bundle.entries) }
    if (entries.isEmpty()) return
    val isMulti3Plus = entries.size >= 3
    val repA = entries[0].report
    val repB = entries.getOrNull(1)?.report
    val lblA = entries[0].label
    val lblB = entries.getOrNull(1)?.label

    val verdict = remember(repA, repB, lblA, lblB, strings.lang) {
        BenchAdviceEngine.analyze(repA, repB, lblA, lblB, strings.lang)
    }
    val multiVerdict = remember(entries, strings.lang) {
        BenchAdviceEngine.analyzeMulti(entries, strings.lang)
    }

    val availableTabs = remember(entries.size, bundle.logTail.isNotBlank()) {
        buildList {
            add(ReportSubTab.SUMMARY to strings.subSummary)
            add(ReportSubTab.CHARTS to strings.subCharts)
            if (entries.size >= 2) add(ReportSubTab.MATRIX to strings.subMatrix)
            add(ReportSubTab.SCENARIOS to strings.subScenarios)
            if (bundle.logTail.isNotBlank()) add(ReportSubTab.LOG to strings.subLog)
        }
    }

    var subTab by remember(bundle) { mutableStateOf(ReportSubTab.SUMMARY) }
    var copied by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    ObserveScrollDirection(scrollState, onScrollHideTop)

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .fadingEdges(scrollState, maxTopFadeHeight = 20.dp, maxBottomFadeHeight = 56.dp)
            .verticalScroll(scrollState)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SegmentedTabs(
            labels = availableTabs.map { it.second },
            selectedIndex = availableTabs.indexOfFirst { it.first == subTab }.coerceAtLeast(0),
            accent = colors.accent,
            colors = colors,
            onSelect = { idx -> subTab = availableTabs[idx].first }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompactChip(
                text = if (copied) strings.copiedWord else strings.copySummary,
                selected = copied,
                accent = colors.pass,
                colors = colors,
                leadingIcon = { c -> if (copied) CheckIcon(c, sizeDp = 12.dp) else CopyIcon(c, sizeDp = 12.dp) },
                onClick = {
                    haptics?.click()
                    onCopySummary(bundle)
                    copied = true
                }
            )
            Spacer(Modifier.width(6.dp))
            CompactChip(
                text = strings.exportJson,
                selected = false,
                accent = colors.accent,
                colors = colors,
                leadingIcon = { c -> ExportIcon(c, sizeDp = 12.dp) },
                onClick = { onExportJson(repA) }
            )
        }

        if (bundle.skippedNotes.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(BenchThemeTokens.ControlShape)
                    .background(colors.warn.copy(alpha = 0.10f))
                    .border(1.dp, colors.warn.copy(alpha = 0.45f), BenchThemeTokens.ControlShape)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "${strings.skippedEnginesTitle} (${bundle.skippedNotes.size})",
                    style = BenchThemeTokens.LabelStyle,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.warn
                )
                bundle.skippedNotes.forEach { note ->
                    Text(
                        text = "• $note",
                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                        color = colors.textPrimary
                    )
                }
            }
        }

        if (hasMixedDisciplines(entries)) {
            Text(
                text = strings.mixedDisciplineWarning,
                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.5.sp),
                color = colors.warn,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(BenchThemeTokens.ControlShape)
                    .background(colors.warn.copy(alpha = 0.10f))
                    .border(1.dp, colors.warn.copy(alpha = 0.45f), BenchThemeTokens.ControlShape)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        AnimatedContent(
            targetState = subTab,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "reportSub"
        ) { currentSub ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (currentSub) {
                    ReportSubTab.SUMMARY -> if (isMulti3Plus) {
                        SummarySectionMulti(strings, colors, entries, multiVerdict, scrollState.value, onApplyLabOverrides)
                    } else {
                        SummarySection(strings, colors, entries, repA, repB, lblA, lblB, verdict, scrollState.value, onApplyLabOverrides)
                    }
                    ReportSubTab.CHARTS -> if (isMulti3Plus) {
                        ChartsSectionMulti(strings, colors, entries, multiVerdict)
                    } else {
                        ChartsSection(strings, colors, repA, repB, lblA, lblB, verdict)
                    }
                    ReportSubTab.MATRIX -> if (isMulti3Plus) {
                        MatrixSectionMulti(strings, colors, entries)
                    } else if (repB != null) {
                        MatrixSection(strings, colors, repA, repB, lblA, lblB ?: "B")
                    }
                    ReportSubTab.SCENARIOS -> if (isMulti3Plus) {
                        ScenariosSectionMulti(colors, entries)
                    } else {
                        ScenariosSection(colors, repA, repB, lblA, lblB)
                    }
                    ReportSubTab.LOG -> LogSection(colors, bundle.logTail)
                }
            }
        }

        Spacer(Modifier.height(86.dp))
    }
}

private fun resolveDisplayLabel(rep: BenchReport, fallbackTitle: String, slotFallback: String): String {
    val dev = rep.platform.deviceLabel.trim()
    if (dev.isNotEmpty() && !dev.equals("android aarch64", ignoreCase = true)) {
        return dev
    }
    if (fallbackTitle.isNotBlank()) {
        return fallbackTitle
    }
    val file = rep.binaryMeta.path.substringAfterLast('/').substringBeforeLast('.').trim()
    return file.ifBlank { dev.ifBlank { slotFallback } }
}

private fun resolveHarnessMode(rep: BenchReport): String {
    val harness = rep.binaryMeta.harnessMode.trim()
    if (harness.isEmpty()) return rep.mode
    return harness
        .removePrefix("external_pid_")
        .removePrefix("external_cffi_")
        .removePrefix("mirrly_")
        .ifBlank { rep.mode }
}

@Composable
private fun SummarySection(
    strings: BenchStrings,
    colors: BenchColors,
    entries: List<NamedReport>,
    a: BenchReport,
    b: BenchReport?,
    lblA: String,
    lblB: String?,
    verdict: BenchVerdict,
    scrollOffsetPx: Int,
    onApplyLabOverrides: (Map<String, String>, String?) -> Unit
) {
    val esA = a.energySurvival
    val esB = b?.energySurvival

    // 1. HERO VERDICT CARD (with subtle scroll parallax + lightSweep like Mirrly TG Proxy)
    val heroAccent = when (verdict.winnerSlot) {
        WinnerSlot.A -> colors.slotA
        WinnerSlot.B -> colors.slotB
        WinnerSlot.TIE -> colors.slotA
        WinnerSlot.SINGLE -> when {
            verdict.scoreA >= 1000 -> colors.pass
            verdict.scoreA >= 850 -> colors.pass
            verdict.scoreA >= 700 -> colors.slotA
            verdict.scoreA >= 500 -> colors.warn
            else -> colors.fail
        }
    }
    var showScoreHint by remember { mutableStateOf(false) }
    val scrollFrac = (scrollOffsetPx / 600f).coerceIn(0f, 1f)
    GroupBlock(
        title = strings.scoreTitle,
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
        )
    ) {
        if (b == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AnimatedScoreDial(
                    score = verdict.scoreA,
                    gradeLabel = verdict.gradeLabel,
                    accent = heroAccent,
                    strings = strings,
                    colors = colors
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = lblA,
                        style = BenchThemeTokens.TitleStyle.copy(fontSize = 15.sp),
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = verdict.summaryReason,
                        style = BenchThemeTokens.LabelStyle,
                        color = colors.textSecondary,
                        lineHeight = 16.sp
                    )
                    StatusPillBadge(
                        text = "${strings.disciplineLabel(resolveReportDiscipline(a))} · ${resolveHarnessMode(a)}",
                        color = colors.slotA,
                        colors = colors
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    ) {
                        TrophyIcon(heroAccent)
                        Text(
                            text = if (verdict.winnerSlot == WinnerSlot.TIE) strings.tieWord else strings.winnerBadge,
                            style = BenchThemeTokens.SectionHeaderStyle,
                            color = heroAccent
                        )
                    }
                    if (verdict.winnerSlot != WinnerSlot.TIE) {
                        StatusPillBadge(
                            text = "+${verdict.scoreGap} ${strings.ptsSuffix}",
                            color = heroAccent,
                            colors = colors
                        )
                    }
                }
                if (verdict.winnerSlot != WinnerSlot.TIE) {
                    Text(
                        text = verdict.winnerName,
                        style = BenchThemeTokens.TitleStyle.copy(fontSize = 16.sp, lineHeight = 20.sp),
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = verdict.summaryReason,
                    style = BenchThemeTokens.LabelStyle,
                    color = colors.textSecondary,
                    lineHeight = 17.sp
                )
                ScoreGaugeBar(a.summary.score, b.summary.score, lblA, lblB, strings, colors)
            }
        }

        if (esA != null) {
            Hairline(colors)
            PairRow(
                strings.metricEnergySurvival,
                "${esA.energyScore} / ${esA.survivalScore}",
                esB?.let { "${it.energyScore} / ${it.survivalScore}" },
                colors
            )
            Hairline(colors)
            PairRow(
                strings.metricDelivery,
                fmtPct(esA.packetDeliveryPct) + " (${esA.packetsVerified}/${esA.packetsSent})",
                esB?.let { fmtPct(it.packetDeliveryPct) + " (${it.packetsVerified}/${it.packetsSent})" },
                colors,
                valColorA = if (esA.packetDeliveryPct >= 99.0) colors.pass else colors.warn
            )
        }
    }

    if (a.carrierSim != null || b?.carrierSim != null) {
        CarrierSimReportCard(
            strings = strings,
            colors = colors,
            csA = a.carrierSim,
            csB = b?.carrierSim,
            lblA = lblA,
            lblB = lblB,
            modifier = Modifier.staggeredEntrance(1)
        )
    }

    // 2. 6-AXIS RADAR & 5-PILLAR BREAKDOWN
    if (verdict.radarAxes.size >= 3) {
        GroupBlock(title = strings.radarCard, colors = colors, modifier = Modifier.staggeredEntrance(1)) {
            EngineRadarChart(verdict.radarAxes, lblA, lblB, colors)
        }
    }
    if (verdict.pillars.isNotEmpty()) {
        GroupBlock(title = strings.pillarsCard, colors = colors, modifier = Modifier.staggeredEntrance(2)) {
            ScorePillarsChart(verdict.pillars, hasB = b != null, colors = colors)
        }
    }

    // 3. 2x2 KPI OVERVIEW GRID
    KpiOverviewGrid(strings, colors, a, b, Modifier.staggeredEntrance(3))

    // 4. STRENGTHS & WEAK SPOTS (BOTH A AND B)
    StrengthsWeaknessesCard(strings, colors, lblA, lblB, verdict, Modifier.staggeredEntrance(4))

    if (entries.size >= 2 && (entries.first().label.startsWith("База") || entries.first().label.startsWith("Baseline"))) {
        LabImpactTableCard(strings, colors, entries, onApplyLabOverrides, Modifier.staggeredEntrance(4))
    }

    MirrlyGapMapCard(strings, colors, entries, Modifier.staggeredEntrance(4))

    EffectiveSettingsCard(strings, colors, entries, Modifier.staggeredEntrance(5))

    // 5. DETAILED HUMAN CONCLUSIONS
    DetailedConclusionsCard(strings, colors, verdict.detailedConclusions, Modifier.staggeredEntrance(5))

    // 6. LOSER COACHING & ACTIONABLE ADVICE CARD
    val adviceTitle = when (verdict.winnerSlot) {
        WinnerSlot.SINGLE -> strings.adviceCardSingle
        WinnerSlot.TIE -> strings.adviceCardTie
        WinnerSlot.A, WinnerSlot.B -> strings.adviceCardDuel
    }
    AdviceSectionCard(
        title = adviceTitle,
        loserName = if (b != null && verdict.winnerSlot != WinnerSlot.TIE) verdict.loserName else null,
        adviceList = verdict.adviceList,
        strings = strings,
        colors = colors,
        modifier = Modifier.staggeredEntrance(6)
    )

    // 7. KEY VISUAL CHARTS PREVIEW ON OVERVIEW
    val tsScenarios = remember(a, b) {
        a.scenarios.filter { it.timeseries.size >= 2 }
    }
    if (tsScenarios.isNotEmpty()) {
        var selectedTsIdx by remember(a) { mutableStateOf(0) }
        val safeIdx = selectedTsIdx.coerceIn(0, tsScenarios.lastIndex)
        val scA = tsScenarios[safeIdx]
        val scB = b?.scenarios?.firstOrNull { it.id == scA.id && it.timeseries.size >= 2 }
            ?: b?.scenarios?.getOrNull(safeIdx)?.takeIf { it.timeseries.size >= 2 }
        GroupBlock(title = strings.chartTimelineTitle, colors = colors, modifier = Modifier.staggeredEntrance(7)) {
            if (tsScenarios.size > 1) {
                ScenarioChipStrip(
                    scenarios = tsScenarios,
                    selectedIdx = safeIdx,
                    colors = colors,
                    onSelect = { selectedTsIdx = it }
                )
            }
            TimelineAreaChart(scA.timeseries, scB?.timeseries.orEmpty(), lblA, lblB, colors)
        }
    } else if (esA == null && a.scenarios.isNotEmpty()) {
        GroupBlock(title = strings.chartScenarioSpeedTitle, colors = colors, modifier = Modifier.staggeredEntrance(7)) {
            ScenarioSpeedCpuChart(a.scenarios, b?.scenarios, colors)
        }
        GroupBlock(title = strings.chartLatencyTitle, colors = colors, modifier = Modifier.staggeredEntrance(7)) {
            LatencyProfileChart(a.scenarios, b?.scenarios, colors)
        }
    }

    // 8. DETAILED METRICS CARDS
    if (esA != null) {
        GroupBlock(title = strings.energyCard, colors = colors, modifier = Modifier.staggeredEntrance(8)) {
            if (esA.energyMjPerMb > 0.0 || (esB?.energyMjPerMb ?: 0.0) > 0.0) {
                PairRow(strings.metricEnergyPerMb, "${fmt2(esA.energyMjPerMb)} mJ", esB?.let { "${fmt2(it.energyMjPerMb)} mJ" }, colors)
                Hairline(colors)
            }
            if (esA.estMahPer100Mb > 0.0 || (esB?.estMahPer100Mb ?: 0.0) > 0.0) {
                PairRow(strings.metricMahPer100Mb, "${fmt2(esA.estMahPer100Mb)} mAh", esB?.let { "${fmt2(it.estMahPer100Mb)} mAh" }, colors)
                Hairline(colors)
            }
            PairRow(strings.metricEnergyPer1kRpc, "${fmt1(esA.energyMjPer1kRpc)} mJ", esB?.let { "${fmt1(it.energyMjPer1kRpc)} mJ" }, colors)
            Hairline(colors)
            PairRow(
                strings.metricActiveSleepPower,
                "${fmt0(esA.activePowerMw)} / ${fmt1(esA.idleSleepPowerMw)} mW",
                esB?.let { "${fmt0(it.activePowerMw)} / ${fmt1(it.idleSleepPowerMw)} mW" },
                colors
            )
            Hairline(colors)
            PairRow(strings.metricSleepWakeups, fmt2(esA.sleepWakeupsPerSec), esB?.let { fmt2(it.sleepWakeupsPerSec) }, colors)
        }

        GroupBlock(title = strings.phaseCard, colors = colors, modifier = Modifier.staggeredEntrance(8)) {
            EnergyBreakdownBars(esA, esB, strings, colors)
        }

        if (esA.qosTiers.isNotEmpty()) {
            GroupBlock(title = strings.qosChartCard, colors = colors, modifier = Modifier.staggeredEntrance(8)) {
                QosTiersBarChart(esA.qosTiers, esB?.qosTiers, colors)
                Hairline(colors)
                PairRow(
                    strings.metricQosCut,
                    "${fmt1(esA.qosCpuReductionPct)}% / ${fmt1(esA.qosPowerReductionPct)}%",
                    esB?.let { "${fmt1(it.qosCpuReductionPct)}% / ${fmt1(it.qosPowerReductionPct)}%" },
                    colors
                )
                Hairline(colors)
                PairRow(
                    strings.metricHeatHeadroom,
                    "${fmt1(esA.thermalHeatIndex)} / ${esA.thermalHeadroomScore}",
                    esB?.let { "${fmt1(it.thermalHeatIndex)} / ${it.thermalHeadroomScore}" },
                    colors
                )
            }
        }

        if (esA.domainFlows.isNotEmpty() || esB?.domainFlows?.isNotEmpty() == true) {
            GroupBlock(title = strings.chartDomainsTitle, colors = colors, modifier = Modifier.staggeredEntrance(8)) {
                DomainFlowChart(esA.domainFlows, esB?.domainFlows, colors)
            }
        }
    }

    val hwA = a.deviceHardware
    val hwB = b?.deviceHardware
    if (hwA != null) {
        GroupBlock(title = strings.thermalCard, colors = colors, modifier = Modifier.staggeredEntrance(5)) {
            PairRow(
                strings.metricSocTemp,
                "${fmt1(hwA.socTempStartC)}->${fmt1(hwA.socTempEndC)} (${signed2(hwA.socTempDeltaC)})",
                hwB?.let { "${fmt1(it.socTempStartC)}->${fmt1(it.socTempEndC)} (${signed2(it.socTempDeltaC)})" },
                colors
            )
            Hairline(colors)
            PairRow(
                strings.metricModemPmic,
                "${signed2(hwA.modemTempDeltaC)} / ${signed2(hwA.pmicTempDeltaC)}",
                hwB?.let { "${signed2(it.modemTempDeltaC)} / ${signed2(it.pmicTempDeltaC)}" },
                colors
            )
            Hairline(colors)
            PairRow(
                strings.metricBattVoltage,
                formatBattVoltage(hwA.batteryTempEndC, hwA.batteryVoltageMv),
                hwB?.let { formatBattVoltage(it.batteryTempEndC, it.batteryVoltageMv) },
                colors
            )
            Hairline(colors)
            PairRow(
                strings.metricCpuFreqCharge,
                formatFreqCharge(hwA.avgCpuFreqEndMhz, hwA.chargeDeltaUah),
                hwB?.let { formatFreqCharge(it.avgCpuFreqEndMhz, it.chargeDeltaUah) },
                colors
            )
        }
    }

    val pmA = a.processMetrics
    val pmB = b?.processMetrics
    GroupBlock(title = strings.procCard, colors = colors, modifier = Modifier.staggeredEntrance(6)) {
        PairRow(
            strings.metricCpuPerMb,
            fmtCpuPerMb(a.summary.cpuMsPerMb),
            b?.let { fmtCpuPerMb(it.summary.cpuMsPerMb) },
            colors
        )
        if (pmA != null) {
            Hairline(colors)
            PairRow(
                strings.metricOsCpu,
                "${fmt0(pmA.osCpuTotalMs)} ${strings.msUnit} (${fmt0(pmA.osCpuUserMs)}/${fmt0(pmA.osCpuKernelMs)})",
                pmB?.let { "${fmt0(it.osCpuTotalMs)} ${strings.msUnit} (${fmt0(it.osCpuUserMs)}/${fmt0(it.osCpuKernelMs)})" },
                colors
            )
            Hairline(colors)
            PairRow(strings.metricPeakRss, "${fmt1(pmA.peakRssMb)} MB", pmB?.let { "${fmt1(it.peakRssMb)} MB" }, colors)
            val hasCtx = pmA.totalCtxtSwitches > 0L || (pmB?.totalCtxtSwitches ?: 0L) > 0L
            if (hasCtx) {
                Hairline(colors)
                PairRow(
                    strings.metricCtxtSwitches,
                    "${pmA.voluntaryCtxtSwitches}/${pmA.nonvoluntaryCtxtSwitches}",
                    pmB?.let { "${it.voluntaryCtxtSwitches}/${it.nonvoluntaryCtxtSwitches}" },
                    colors
                )
            }
        } else {
            Hairline(colors)
            PairRow(strings.metricPeakRss, "${fmt1(a.summary.peakRssMb)} MB", b?.let { "${fmt1(it.summary.peakRssMb)} MB" }, colors)
        }
    }

    GroupBlock(title = strings.netCard, colors = colors, modifier = Modifier.staggeredEntrance(7)) {
        val thrLabel = { v: Double ->
            if (v > 0.0 && v < 1.0) "${fmt0(v * 1000.0)} Kbps" else "${fmtAdaptiveMbps(v)} ${strings.mbpsUnit}"
        }
        PairRow(strings.metricSustainedMbps, thrLabel(a.summary.sustainedMbps), b?.let { thrLabel(it.summary.sustainedMbps) }, colors)
        Hairline(colors)
        PairRow(strings.metricChatRps, fmt0(a.summary.chatRps), b?.let { fmt0(it.summary.chatRps) }, colors)
        Hairline(colors)
        PairRow(
            strings.metricLatencyP50P99,
            "${fmt2(a.summary.p50Ms)} / ${fmt2(a.summary.p99Ms)} ${strings.msUnit}",
            b?.let { "${fmt2(it.summary.p50Ms)} / ${fmt2(it.summary.p99Ms)} ${strings.msUnit}" },
            colors
        )
        if (esA != null) {
            Hairline(colors)
            PairRow(
                strings.metricScreenWakeTtr,
                "${fmt1(esA.screenWakeSurvivalPct)}% / ${fmt1(esA.wakeFirstByteP99Ms)} ${strings.msUnit}",
                esB?.let { "${fmt1(it.screenWakeSurvivalPct)}% / ${fmt1(it.wakeFirstByteP99Ms)} ${strings.msUnit}" },
                colors
            )
            Hairline(colors)
            PairRow(
                strings.metricBalanceZombies,
                "${fmt1(esA.flowseal4DomainBalancePct)}% / ${esA.zombieSocketsCaught}",
                esB?.let { "${fmt1(it.flowseal4DomainBalancePct)}% / ${it.zombieSocketsCaught}" },
                colors
            )
        }
    }

    if (a.diagnostics.isNotEmpty()) {
        GroupBlock(title = strings.diagCard, colors = colors, modifier = Modifier.staggeredEntrance(8)) {
            a.diagnostics.forEachIndexed { idx, d ->
                if (idx > 0) Hairline(colors)
                val col = when (d.severity.lowercase()) {
                    "pass" -> colors.pass
                    "warn" -> colors.warn
                    else -> colors.fail
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = d.title,
                            style = BenchThemeTokens.LabelStyle,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        StatusPillBadge(text = d.severity.uppercase(), color = col, colors = colors)
                    }
                    Text(d.detail, style = BenchThemeTokens.MonoSmallStyle, color = colors.textSecondary)
                }
            }
        }
    }

    if (a.abComparisons.isNotEmpty()) {
        AbComparisonsCard(strings, colors, a.abComparisons, Modifier.staggeredEntrance(8))
    }
    if (a.liveProbes.isNotEmpty()) {
        LiveProbesCard(strings, colors, a.liveProbes, Modifier.staggeredEntrance(8))
    }

    if (a.microResults.isNotEmpty()) {
        GroupBlock(title = strings.microCard, colors = colors, modifier = Modifier.staggeredEntrance(8)) {
            a.microResults.forEachIndexed { idx, m ->
                if (idx > 0) Hairline(colors)
                val right = buildString {
                    if (m.throughputMbps != null && m.throughputMbps > 0.0) {
                        append("${fmt1(m.throughputMbps)} Mbps · ")
                    }
                    if (m.opsPerSec > 0.0) {
                        append("${fmtCompactOps(m.opsPerSec)} ops/s · ")
                    }
                    append("${fmt1(m.nsPerOp)} ns")
                }
                CompactMetricRow(m.name, right, colors)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScenarioChipStrip(
    scenarios: List<ScenarioResult>,
    selectedIdx: Int,
    colors: BenchColors,
    onSelect: (Int) -> Unit
) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        scenarios.forEachIndexed { idx, sc ->
            CompactChip(
                text = sc.label,
                selected = idx == selectedIdx,
                accent = colors.slotA,
                colors = colors,
                onClick = { onSelect(idx) }
            )
        }
    }
    Hairline(colors, inset = false)
}

@Composable
private fun ChartsSection(
    strings: BenchStrings,
    colors: BenchColors,
    a: BenchReport,
    b: BenchReport?,
    lblA: String,
    lblB: String?,
    verdict: BenchVerdict
) {
    val esA = a.energySurvival
    val esB = b?.energySurvival
    val tsScenarios = remember(a, b) {
        val listA = a.scenarios.filter { it.timeseries.size >= 2 }
        if (listA.isNotEmpty()) listA else b?.scenarios?.filter { it.timeseries.size >= 2 }.orEmpty()
    }
    var selectedTsIdx by remember(a, b) { mutableStateOf(0) }
    var chartCount = 0

    if (tsScenarios.isNotEmpty()) {
        val safeIdx = selectedTsIdx.coerceIn(0, tsScenarios.lastIndex)
        val scSel = tsScenarios[safeIdx]
        val ptsA = a.scenarios.firstOrNull { it.id == scSel.id }?.timeseries
            ?: a.scenarios.getOrNull(safeIdx)?.timeseries
            ?: emptyList()
        val ptsB = b?.scenarios?.firstOrNull { it.id == scSel.id }?.timeseries
            ?: b?.scenarios?.getOrNull(safeIdx)?.timeseries
            ?: emptyList()

        GroupBlock(title = strings.chartTimelineTitle, colors = colors, modifier = Modifier.staggeredEntrance(0)) {
            if (tsScenarios.size > 1) {
                ScenarioChipStrip(
                    scenarios = tsScenarios,
                    selectedIdx = safeIdx,
                    colors = colors,
                    onSelect = { selectedTsIdx = it }
                )
            }
            TimelineAreaChart(ptsA, ptsB, lblA, lblB, colors)
        }
        GroupBlock(title = strings.chartStabilityTitle, colors = colors, modifier = Modifier.staggeredEntrance(1)) {
            StabilityLineChart(ptsA, ptsB, colors)
        }
        chartCount += 2
    }

    if (verdict.radarAxes.size >= 3) {
        GroupBlock(title = strings.radarCard, colors = colors, modifier = Modifier.staggeredEntrance(2)) {
            EngineRadarChart(verdict.radarAxes, lblA, lblB, colors)
        }
        chartCount++
    }

    if (verdict.pillars.isNotEmpty()) {
        GroupBlock(title = strings.pillarsCard, colors = colors, modifier = Modifier.staggeredEntrance(3)) {
            ScorePillarsChart(verdict.pillars, hasB = b != null, colors = colors)
        }
        chartCount++
    }

    if (a.scenarios.isNotEmpty()) {
        GroupBlock(title = strings.chartScenarioSpeedTitle, colors = colors, modifier = Modifier.staggeredEntrance(4)) {
            ScenarioSpeedCpuChart(a.scenarios, b?.scenarios, colors)
        }
        GroupBlock(title = strings.chartLatencyTitle, colors = colors, modifier = Modifier.staggeredEntrance(5)) {
            LatencyProfileChart(a.scenarios, b?.scenarios, colors)
        }
        chartCount += 2
    }

    if (esA != null) {
        GroupBlock(title = strings.phaseCard, colors = colors, modifier = Modifier.staggeredEntrance(6)) {
            EnergyBreakdownBars(esA, esB, strings, colors)
        }
        chartCount++
        if (esA.qosTiers.isNotEmpty()) {
            GroupBlock(title = strings.qosChartCard, colors = colors, modifier = Modifier.staggeredEntrance(7)) {
                QosTiersBarChart(esA.qosTiers, esB?.qosTiers, colors)
            }
            chartCount++
        }
        if (esA.domainFlows.isNotEmpty() || esB?.domainFlows?.isNotEmpty() == true) {
            GroupBlock(title = strings.chartDomainsTitle, colors = colors, modifier = Modifier.staggeredEntrance(8)) {
                DomainFlowChart(esA.domainFlows, esB?.domainFlows, colors)
            }
            chartCount++
        }
    }

    if (a.microResults.isNotEmpty()) {
        GroupBlock(title = strings.chartMicroTitle, colors = colors, modifier = Modifier.staggeredEntrance(8)) {
            MicroOpsChart(a.microResults, b?.microResults, colors)
        }
        chartCount++
    }

    if (a.diagnostics.isNotEmpty()) {
        GroupBlock(title = strings.chartHeadroomTitle, colors = colors, modifier = Modifier.staggeredEntrance(8)) {
            HeadroomChart(a.diagnostics, colors)
        }
        chartCount++
    }

    if (chartCount == 0) {
        GroupBlock(title = strings.subCharts, colors = colors) {
            Text(
                text = strings.noChartsYet,
                style = BenchThemeTokens.LabelStyle,
                color = colors.textSecondary,
                modifier = Modifier.padding(14.dp)
            )
        }
    }
}

@Composable
private fun StrengthsWeaknessesCard(
    strings: BenchStrings,
    colors: BenchColors,
    lblA: String,
    lblB: String?,
    verdict: BenchVerdict,
    modifier: Modifier = Modifier
) {
    val hasA = verdict.strengthsA.isNotEmpty() || verdict.weaknessesA.isNotEmpty()
    val hasB = lblB != null && (verdict.strengthsB.isNotEmpty() || verdict.weaknessesB.isNotEmpty())
    if (!hasA && !hasB) return

    GroupBlock(title = strings.strengthsWeakCard, colors = colors, modifier = modifier) {
        if (hasA) {
            EngineHighlightBlock(
                engineLabel = if (lblB != null) "A · $lblA" else lblA,
                accent = colors.slotA,
                strengths = verdict.strengthsA,
                weaknesses = verdict.weaknessesA,
                strings = strings,
                colors = colors
            )
        }
        if (lblB != null && (verdict.strengthsB.isNotEmpty() || verdict.weaknessesB.isNotEmpty())) {
            if (hasA) Hairline(colors, inset = false)
            EngineHighlightBlock(
                engineLabel = "B · $lblB",
                accent = colors.slotB,
                strengths = verdict.strengthsB,
                weaknesses = verdict.weaknessesB,
                strings = strings,
                colors = colors
            )
        }
    }
}

@Composable
internal fun EngineHighlightBlock(
    engineLabel: String,
    accent: Color,
    strengths: List<EngineHighlight>,
    weaknesses: List<EngineHighlight>,
    strings: BenchStrings,
    colors: BenchColors
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Text(
                text = engineLabel,
                style = BenchThemeTokens.TitleStyle.copy(fontSize = 14.sp),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        if (strengths.isNotEmpty()) {
            Text(
                text = strings.strengthsWord,
                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                color = colors.pass
            )
            strengths.forEach { item ->
                HighlightItemRow(item = item, isStrength = true, colors = colors)
            }
        }

        if (weaknesses.isNotEmpty()) {
            Text(
                text = strings.weaknessesWord,
                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                color = colors.warn
            )
            weaknesses.forEach { item ->
                HighlightItemRow(item = item, isStrength = false, colors = colors)
            }
        }
    }
}

@Composable
private fun HighlightItemRow(
    item: EngineHighlight,
    isStrength: Boolean,
    colors: BenchColors
) {
    val badgeColor = if (isStrength) colors.pass else colors.warn
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 1.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(badgeColor.copy(alpha = 0.10f))
                .border(1.dp, badgeColor.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isStrength) "+" else "-",
                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = badgeColor
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.area,
                    style = BenchThemeTokens.LabelStyle,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                )
                if (item.metricTag.isNotBlank()) {
                    StatusPillBadge(text = item.metricTag, color = badgeColor, colors = colors)
                }
            }
            Text(
                text = item.text,
                style = BenchThemeTokens.LabelStyle.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = colors.textSecondary
            )
        }
    }
}

@Composable
internal fun DetailedConclusionsCard(
    strings: BenchStrings,
    colors: BenchColors,
    blocks: List<ConclusionBlock>,
    modifier: Modifier = Modifier
) {
    if (blocks.isEmpty()) return
    GroupBlock(title = strings.conclusionsCard, colors = colors, modifier = modifier) {
        blocks.forEachIndexed { idx, block ->
            if (idx > 0) Hairline(colors)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            when (idx) {
                                0 -> colors.slotA
                                1 -> colors.pass
                                2 -> colors.warn
                                else -> colors.slotB
                            }
                        )
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = block.title,
                        style = BenchThemeTokens.LabelStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = block.body,
                        style = BenchThemeTokens.LabelStyle.copy(fontSize = 12.sp, lineHeight = 17.sp),
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun AbComparisonsCard(
    strings: BenchStrings,
    colors: BenchColors,
    items: List<AbComparison>,
    modifier: Modifier = Modifier
) {
    GroupBlock(title = strings.abDuelsCard, colors = colors, modifier = modifier) {
        items.forEachIndexed { idx, item ->
            if (idx > 0) Hairline(colors)
            val vLow = item.verdict.lowercase()
            val vColor = when {
                vLow.contains("fast") || vLow.contains("win") || vLow.contains("pass") -> colors.pass
                vLow.contains("regress") || vLow.contains("slow") || vLow.contains("fail") -> colors.fail
                else -> colors.warn
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = BenchThemeTokens.LabelStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                    )
                    StatusPillBadge(text = item.verdict, color = vColor, colors = colors)
                }
                Text(
                    text = "${item.baselineId} → ${item.variantId} · speed ${signed1(item.speedDeltaPct)}% · p99 ${signed1(item.p99DeltaPct)}% · cpu/MB ${signed1(item.cpuPerMbDeltaPct)}%",
                    style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun LiveProbesCard(
    strings: BenchStrings,
    colors: BenchColors,
    probes: List<LiveProbeSnapshot>,
    modifier: Modifier = Modifier
) {
    GroupBlock(title = strings.liveProbesCard, colors = colors, modifier = modifier) {
        probes.forEachIndexed { idx, p ->
            if (idx > 0) Hairline(colors)
            val badgeCol = if (p.alive) colors.pass else colors.fail
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = p.domain,
                        style = BenchThemeTokens.LabelStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                    )
                    StatusPillBadge(
                        text = if (p.alive) "${p.rttMs} ms" else "FAIL",
                        color = badgeCol,
                        colors = colors
                    )
                }
                val meta = buildString {
                    if (p.colo.isNotBlank()) append("colo ${p.colo} · ")
                    append(p.stage)
                    if (p.sampleCount > 0) append(" · ${p.successCount}/${p.sampleCount} ok")
                    if (p.jitterMs > 0.0) append(" · jitter ${fmt1(p.jitterMs)}ms")
                }
                Text(
                    text = if (p.failure.isNotBlank()) "${meta} · ${p.failure}" else meta,
                    style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                    color = if (p.failure.isNotBlank()) colors.fail else colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun KpiOverviewGrid(
    strings: BenchStrings,
    colors: BenchColors,
    a: BenchReport,
    b: BenchReport?,
    modifier: Modifier = Modifier
) {
    val esA = a.energySurvival
    val esB = b?.energySurvival
    val hwA = a.deviceHardware
    val hwB = b?.deviceHardware

    val tile1Title = if (esA != null) strings.kpiBattery else strings.kpiMemory
    val tile1ValA = if (esA != null) "${fmt0(esA.energyMjPerMb)} mJ/MB" else "${fmt1(a.summary.peakRssMb)} MB"
    val tile1ValB = if (esB != null) "${fmt0(esB.energyMjPerMb)} mJ/MB" else b?.let { "${fmt1(it.summary.peakRssMb)} MB" }
    val tile1Win = if (b == null) null else if (esA != null && esB != null) {
        if (esA.energyMjPerMb <= esB.energyMjPerMb) colors.slotA else colors.slotB
    } else {
        if (a.summary.peakRssMb <= b.summary.peakRssMb) colors.slotA else colors.slotB
    }

    val tile2ValA = "${fmtAdaptiveMbps(a.summary.sustainedMbps)} ${strings.mbpsUnit}"
    val tile2ValB = b?.let { "${fmtAdaptiveMbps(it.summary.sustainedMbps)} ${strings.mbpsUnit}" }
    val tile2Win = b?.let { if (a.summary.sustainedMbps >= it.summary.sustainedMbps) colors.slotA else colors.slotB }

    val tile3ValA = "${fmt1(a.summary.p99Ms)} ${strings.msUnit}"
    val tile3ValB = b?.let { "${fmt1(it.summary.p99Ms)} ${strings.msUnit}" }
    val tile3Win = b?.let { if (a.summary.p99Ms <= it.summary.p99Ms) colors.slotA else colors.slotB }

    val tile4Title = if (hwA != null) strings.kpiHeat else strings.metricChatRps
    val tile4ValA = if (hwA != null) "${signed1(hwA.socTempDeltaC)}°C" else "${fmt0(a.summary.chatRps)} rps"
    val tile4ValB = if (hwB != null) "${signed1(hwB.socTempDeltaC)}°C" else b?.let { "${fmt0(it.summary.chatRps)} rps" }
    val tile4Win = if (b == null) null else if (hwA != null && hwB != null) {
        if (hwA.socTempDeltaC <= hwB.socTempDeltaC) colors.slotA else colors.slotB
    } else {
        if (a.summary.chatRps >= b.summary.chatRps) colors.slotA else colors.slotB
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiMiniTile(tile1Title, tile1ValA, tile1ValB, tile1Win, colors.pass, colors, Modifier.weight(1f)) { BoltIcon(it) }
            KpiMiniTile(strings.kpiSpeed, tile2ValA, tile2ValB, tile2Win, colors.slotA, colors, Modifier.weight(1f)) { SpeedIcon(it) }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiMiniTile(strings.kpiLatency, tile3ValA, tile3ValB, tile3Win, colors.slotB, colors, Modifier.weight(1f)) { NavHistoryIcon(it, active = false) }
            KpiMiniTile(tile4Title, tile4ValA, tile4ValB, tile4Win, colors.warn, colors, Modifier.weight(1f)) { FlameIcon(it) }
        }
    }
}

@Composable
private fun KpiMiniTile(
    title: String,
    valA: String,
    valB: String?,
    winColor: Color?,
    iconTint: Color,
    colors: BenchColors,
    modifier: Modifier = Modifier,
    icon: @Composable (Color) -> Unit
) {
    val shadowMod = if (!colors.isDark) {
        Modifier.shadow(2.dp, RoundedCornerShape(14.dp), ambientColor = Color(0x10141413), spotColor = Color(0x10141413))
    } else Modifier
    Column(
        modifier = modifier
            .then(shadowMod)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                icon(iconTint)
                Text(
                    text = title,
                    style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                    color = colors.textSecondary,
                    maxLines = 1
                )
            }
            if (winColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(winColor)
                )
            }
        }
        if (valB == null) {
            Text(
                text = valA,
                style = BenchThemeTokens.MonoStyle.copy(fontSize = 13.5.sp),
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Text(
                text = "A: $valA",
                style = BenchThemeTokens.MonoSmallStyle,
                fontWeight = if (winColor == colors.slotA) FontWeight.Bold else FontWeight.Normal,
                color = if (winColor == colors.slotA) colors.slotA else colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "B: $valB",
                style = BenchThemeTokens.MonoSmallStyle,
                fontWeight = if (winColor == colors.slotB) FontWeight.Bold else FontWeight.Normal,
                color = if (winColor == colors.slotB) colors.slotB else colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdviceSectionCard(
    title: String,
    loserName: String?,
    adviceList: List<AdviceItem>,
    strings: BenchStrings,
    colors: BenchColors,
    modifier: Modifier = Modifier
) {
    if (adviceList.isEmpty()) return
    var showAll by remember(adviceList) { mutableStateOf(false) }
    val visibleItems = if (showAll || adviceList.size <= 3) adviceList else adviceList.take(3)
    val hiddenCount = (adviceList.size - 3).coerceAtLeast(0)

    GroupBlock(
        title = title,
        colors = colors,
        modifier = modifier,
        trailing = {
            StatusPillBadge(text = "${adviceList.size}", color = colors.accent, colors = colors)
        }
    ) {
        if (!loserName.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceSubtle)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${strings.loserLabel}:",
                    style = BenchThemeTokens.MonoSmallStyle,
                    color = colors.textMuted
                )
                Text(
                    text = loserName,
                    style = BenchThemeTokens.LabelStyle,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Hairline(colors, inset = false)
        }

        visibleItems.forEachIndexed { idx, item ->
            if (idx > 0) Hairline(colors)
            AdviceRow(item, strings, colors)
        }

        if (hiddenCount > 0) {
            Hairline(colors)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressScale { showAll = !showAll }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (showAll) strings.showLessAdvice else strings.showMoreAdvice(hiddenCount),
                    style = BenchThemeTokens.LabelStyle,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent
                )
            }
        }
    }
}

@Composable
internal fun AdviceRow(item: AdviceItem, strings: BenchStrings, colors: BenchColors) {
    val sevColor = when (item.severity) {
        AdviceSeverity.HIGH -> colors.fail
        AdviceSeverity.MEDIUM -> colors.warn
        AdviceSeverity.TIP -> colors.pass
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusPillBadge(text = item.category, color = colors.slotA, colors = colors)
                StatusPillBadge(text = strings.severityLabel(item.severity), color = sevColor, colors = colors)
            }
            if (item.metricTag.isNotEmpty()) {
                Text(
                    text = item.metricTag,
                    style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                    color = colors.textMuted,
                    maxLines = 1
                )
            }
        }
        Text(
            text = item.title,
            style = BenchThemeTokens.LabelStyle.copy(fontSize = 13.sp),
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary
        )
        Text(
            text = item.detail,
            style = BenchThemeTokens.LabelStyle.copy(fontSize = 11.5.sp),
            color = colors.textSecondary,
            lineHeight = 16.sp
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceSubtle)
                .border(1.dp, colors.cardBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BulbIcon(colors.pass, modifier = Modifier.padding(top = 1.dp))
            Text(
                text = item.action,
                style = BenchThemeTokens.LabelStyle.copy(fontSize = 11.5.sp),
                color = colors.textPrimary,
                lineHeight = 16.sp,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MatrixSection(
    strings: BenchStrings,
    colors: BenchColors,
    a: BenchReport,
    b: BenchReport,
    lblA: String,
    lblB: String
) {
    val esA = a.energySurvival
    val esB = b.energySurvival
    val pmA = a.processMetrics
    val pmB = b.processMetrics

    data class MRow(
        val name: String,
        val va: Double,
        val vb: Double,
        val fmt: String,
        val lowerBetter: Boolean,
        val adaptiveMbps: Boolean = false,
        val dashWhenZeroPair: Boolean = false
    )

    val rows = buildList {
        add(MRow(strings.mxScore, a.summary.score.toDouble(), b.summary.score.toDouble(), "%.0f", false))
        if (esA != null && esB != null) {
            add(MRow(strings.mxEnergyScore, esA.energyScore.toDouble(), esB.energyScore.toDouble(), "%.0f", false))
            add(MRow(strings.mxSurvivalScore, esA.survivalScore.toDouble(), esB.survivalScore.toDouble(), "%.0f", false))
            if (esA.energyMjPerMb > 0.0 || esB.energyMjPerMb > 0.0) {
                add(MRow(strings.metricEnergyPerMb, esA.energyMjPerMb, esB.energyMjPerMb, "%.2f", true, dashWhenZeroPair = true))
            }
            if (esA.estMahPer100Mb > 0.0 || esB.estMahPer100Mb > 0.0) {
                add(MRow(strings.metricMahPer100Mb, esA.estMahPer100Mb, esB.estMahPer100Mb, "%.2f", true, dashWhenZeroPair = true))
            }
            add(MRow(strings.metricEnergyPer1kRpc, esA.energyMjPer1kRpc, esB.energyMjPer1kRpc, "%.1f", true))
            add(MRow(strings.mxActivePower, esA.activePowerMw, esB.activePowerMw, "%.0f", true))
            add(MRow(strings.mxSleepPower, esA.idleSleepPowerMw, esB.idleSleepPowerMw, "%.2f", true))
            add(MRow(strings.metricSleepWakeups, esA.sleepWakeupsPerSec, esB.sleepWakeupsPerSec, "%.2f", true))
            add(MRow(strings.metricDelivery, esA.packetDeliveryPct, esB.packetDeliveryPct, "%.2f", false))
            add(MRow(strings.mxScreenWake, esA.screenWakeSurvivalPct, esB.screenWakeSurvivalPct, "%.1f", false))
            add(MRow(strings.mxWakeTtr, esA.wakeFirstByteP99Ms, esB.wakeFirstByteP99Ms, "%.1f", true))
            add(MRow(strings.mxHeatIndex, esA.thermalHeatIndex, esB.thermalHeatIndex, "%.1f", true))
        }
        add(MRow(strings.mxSustainedMbps, a.summary.sustainedMbps, b.summary.sustainedMbps, "%.1f", false, adaptiveMbps = true))
        add(MRow(strings.metricChatRps, a.summary.chatRps, b.summary.chatRps, "%.0f", false))
        add(MRow(strings.mxLatencyP99, a.summary.p99Ms, b.summary.p99Ms, "%.2f", true))
        add(MRow(strings.metricCpuPerMb, a.summary.cpuMsPerMb, b.summary.cpuMsPerMb, "%.2f", true, dashWhenZeroPair = true))
        if (pmA != null && pmB != null) {
            add(MRow(strings.mxOsCpuTotal, pmA.osCpuTotalMs, pmB.osCpuTotalMs, "%.0f", true))
            add(MRow(strings.mxOsKernel, pmA.osCpuKernelMs, pmB.osCpuKernelMs, "%.0f", true))
            add(MRow(strings.metricPeakRss, pmA.peakRssMb, pmB.peakRssMb, "%.1f", true))
            if (pmA.totalCtxtSwitches > 0L || pmB.totalCtxtSwitches > 0L) {
                add(MRow(strings.mxCtxtSwitches, pmA.totalCtxtSwitches.toDouble(), pmB.totalCtxtSwitches.toDouble(), "%.0f", true))
            }
        }
    }

    GroupBlock(title = "A ($lblA) vs B ($lblB)", colors = colors) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceSubtle)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.colMetric, style = BenchThemeTokens.MonoSmallStyle, color = colors.textMuted, modifier = Modifier.weight(1.45f))
            Text("A", style = BenchThemeTokens.MonoSmallStyle, color = colors.slotA, textAlign = TextAlign.End, modifier = Modifier.weight(0.75f))
            Text("B", style = BenchThemeTokens.MonoSmallStyle, color = colors.slotB, textAlign = TextAlign.End, modifier = Modifier.weight(0.75f))
            Text(strings.colDelta, style = BenchThemeTokens.MonoSmallStyle, color = colors.textMuted, textAlign = TextAlign.End, modifier = Modifier.weight(0.85f))
        }
        rows.forEach { r ->
            Hairline(colors)
            val missingA = r.dashWhenZeroPair && r.va == 0.0 && r.vb > 0.0
            val missingB = r.dashWhenZeroPair && r.vb == 0.0 && r.va > 0.0
            val noDelta = missingA || missingB
            val delta = if (noDelta) 0.0 else BenchmarkJsonParser.pctDelta(r.va, r.vb)
            val improved = !noDelta && (if (r.lowerBetter) delta < -0.5 else delta > 0.5)
            val regressed = !noDelta && (if (r.lowerBetter) delta > 0.5 else delta < -0.5)
            val dCol = when {
                noDelta -> colors.textMuted
                improved -> colors.pass
                regressed -> colors.fail
                else -> colors.textSecondary
            }

            fun formatVal(v: Double, isMissing: Boolean): String {
                if (isMissing) return "—"
                if (r.adaptiveMbps) return fmtAdaptiveMbps(v)
                return String.format(Locale.US, r.fmt, v)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = r.name,
                    style = BenchThemeTokens.LabelStyle,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1.45f).padding(end = 4.dp)
                )
                Text(
                    text = formatVal(r.va, missingA),
                    style = BenchThemeTokens.MonoSmallStyle,
                    color = colors.textPrimary,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    modifier = Modifier.weight(0.75f)
                )
                Text(
                    text = formatVal(r.vb, missingB),
                    style = BenchThemeTokens.MonoSmallStyle,
                    color = colors.textPrimary,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    modifier = Modifier.weight(0.75f)
                )
                Box(
                    modifier = Modifier.weight(0.85f),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    val dTxt = if (noDelta) "—" else String.format(Locale.US, "%+.1f%%", delta)
                    val pillBg = when {
                        improved -> colors.pass.copy(alpha = if (colors.isDark) 0.14f else 0.11f)
                        regressed -> colors.fail.copy(alpha = if (colors.isDark) 0.14f else 0.11f)
                        else -> Color.Transparent
                    }
                    Text(
                        text = dTxt,
                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = dCol,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(pillBg)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ScenariosSection(
    colors: BenchColors,
    a: BenchReport,
    b: BenchReport?,
    lblA: String,
    lblB: String?
) {
    GroupBlock(title = "A · $lblA", colors = colors) {
        a.scenarios.forEachIndexed { idx, s ->
            if (idx > 0) Hairline(colors)
            ScenarioRow(
                sc = s,
                accent = colors.slotA,
                colors = colors
            )
        }
    }
    if (b != null) {
        GroupBlock(title = "B · ${lblB ?: "B"}", colors = colors) {
            b.scenarios.forEachIndexed { idx, s ->
                if (idx > 0) Hairline(colors)
                ScenarioRow(
                    sc = s,
                    accent = colors.slotB,
                    colors = colors
                )
            }
        }
    }
}

@Composable
internal fun ScenarioRow(
    sc: ScenarioResult,
    accent: Color,
    colors: BenchColors
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = sc.label,
                style = BenchThemeTokens.LabelStyle,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            val rightTxt = buildString {
                if (sc.throughputMbps > 0.0 || sc.rps == 0.0) {
                    append(fmtAdaptiveMbps(sc.throughputMbps)).append(" Mbps")
                    if (sc.rps > 0.0) append(" · ")
                }
                if (sc.rps > 0.0) append("${fmt0(sc.rps)} rps")
            }
            Text(rightTxt, style = BenchThemeTokens.MonoSmallStyle, color = accent, maxLines = 1)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "p50=${fmt2(sc.latencyP50Ms)} p99=${fmt2(sc.latencyP99Ms)}ms · CPU=${fmt1(sc.engineCpuPct)}% (${fmt2(sc.cpuMsPerMb)} ms/MB)",
                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 6.dp)
            )
            if (sc.errors > 0L) {
                StatusPillBadge(text = "err=${sc.errors}", color = colors.fail, colors = colors)
            } else {
                Text(
                    text = "err=0",
                    style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                    color = colors.textMuted
                )
            }
        }
        val poolTotal = sc.poolHits + sc.poolMisses
        val extra = buildString {
            if (sc.transport.isNotBlank() || sc.uplink.isNotBlank()) {
                append(sc.transport.ifBlank { "tcp" })
                if (sc.uplink.isNotBlank()) append(" → ${sc.uplink}")
            }
            if (poolTotal > 0L) {
                if (isNotEmpty()) append(" · ")
                append("pool=${fmt0(sc.poolHits * 100.0 / poolTotal)}%")
            }
            if (sc.wakeupRatePerSec > 0.0) {
                if (isNotEmpty()) append(" · ")
                append("wake=${fmt1(sc.wakeupRatePerSec)}/s")
            }
            if (sc.rssDeltaMb != 0.0) {
                if (isNotEmpty()) append(" · ")
                append("ΔRSS=${signed1(sc.rssDeltaMb)}MB")
            }
            if (sc.activeTasksLeaked > 0L) {
                if (isNotEmpty()) append(" · ")
                append("leak=${sc.activeTasksLeaked}")
            }
        }
        if (extra.isNotBlank()) {
            Text(
                text = extra,
                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LogSection(colors: BenchColors, logText: String) {
    GroupBlock(title = "Лог запуска", colors = colors) {
        Text(
            text = logText,
            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp, lineHeight = 14.sp),
            color = colors.textSecondary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceElevated)
                .border(1.dp, colors.borderSubtle, RoundedCornerShape(12.dp))
                .padding(10.dp)
        )
    }
}

@Composable
private fun PairRow(
    label: String,
    valA: String,
    valB: String?,
    colors: BenchColors,
    valColorA: Color = colors.textPrimary
) {
    if (valB == null) {
        CompactMetricRow(label, valA, colors, valueColor = valColorA)
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(label, style = BenchThemeTokens.LabelStyle, color = colors.textSecondary)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "A: $valA",
                    style = BenchThemeTokens.MonoSmallStyle,
                    color = colors.slotA,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "B: $valB",
                    style = BenchThemeTokens.MonoSmallStyle,
                    color = colors.slotB,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private fun formatBattVoltage(tempC: Double, mv: Int): String =
    if (mv > 0) String.format(Locale.US, "%.1f°C · %dmV", tempC, mv)
    else String.format(Locale.US, "%.1f°C", tempC)

private fun formatFreqCharge(mhz: Double, uah: Long): String =
    if (uah != 0L) String.format(Locale.US, "%.0f MHz · %d uAh", mhz, uah)
    else String.format(Locale.US, "%.0f MHz", mhz)

private fun fmtCpuPerMb(v: Double): String = if (v > 0.0) fmt2(v) else "—"

private fun fmtAdaptiveMbps(v: Double): String = when {
    v > 0.0 && v < 1.0 -> String.format(Locale.US, "%.0f Kbps", v * 1000.0)
    else -> String.format(Locale.US, "%.1f", v)
}

private fun fmt0(v: Double) = String.format(Locale.US, "%.0f", v)
private fun fmt1(v: Double) = String.format(Locale.US, "%.1f", v)
private fun fmt2(v: Double) = String.format(Locale.US, "%.2f", v)
private fun signed1(v: Double) = String.format(Locale.US, "%+.1f", v)
private fun signed2(v: Double) = String.format(Locale.US, "%+.2f", v)
private fun fmtPct(v: Double) = String.format(Locale.US, "%.2f%%", v)

private fun fmtCompactOps(ops: Double): String = when {
    ops >= 1_000_000.0 -> String.format(Locale.US, "%.2fM", ops / 1_000_000.0)
    ops >= 1_000.0 -> String.format(Locale.US, "%.1fK", ops / 1_000.0)
    else -> String.format(Locale.US, "%.0f", ops)
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EffectiveSettingsCard(
    strings: BenchStrings,
    colors: BenchColors,
    entries: List<NamedReport>,
    modifier: Modifier = Modifier
) {
    val withSettings = remember(entries) {
        entries.filter {
            it.report.effectiveSettings.isNotEmpty() ||
                it.report.autopilotModeName.isNotBlank() ||
                it.report.emergencyRescueApplied
        }
    }
    if (withSettings.isEmpty()) return

    var selectedIdx by remember(withSettings) { mutableIntStateOf(0) }
    val safeIdx = selectedIdx.coerceIn(0, withSettings.lastIndex)
    val cur = withSettings[safeIdx].report

    GroupBlock(title = strings.effectiveSettingsCard, colors = colors, modifier = modifier) {
        if (withSettings.size > 1) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                withSettings.forEachIndexed { idx, item ->
                    CompactChip(
                        text = item.label,
                        selected = idx == safeIdx,
                        accent = colors.slotColors[idx.coerceIn(0, 4)],
                        colors = colors,
                        onClick = { selectedIdx = idx }
                    )
                }
            }
            Hairline(colors, inset = false)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (cur.autopilotModeName.isNotBlank()) {
                    val modeColor = when (cur.autopilotModeName.lowercase()) {
                        "full_auto" -> colors.pass
                        "emergency_rescue" -> colors.warn
                        else -> colors.textSecondary
                    }
                    StatusPillBadge(
                        text = strings.formatAutopilotModeName(cur.autopilotModeName),
                        color = modeColor,
                        colors = colors
                    )
                }
                if (cur.autopilotDiagnosis.isNotBlank()) {
                    StatusPillBadge(text = cur.autopilotDiagnosis, color = colors.slotA, colors = colors)
                }
                cur.planeNetworkOnline?.let { ok ->
                    StatusPillBadge(
                        text = strings.planeNetWord,
                        color = if (ok) colors.pass else colors.fail,
                        colors = colors
                    )
                }
                cur.planeChatsOk?.let { ok ->
                    val chatLbl = if (cur.planeChatsAlive > 0) "${strings.planeChatsWord} ${cur.planeChatsAlive}" else strings.planeChatsWord
                    StatusPillBadge(
                        text = chatLbl,
                        color = if (ok) colors.pass else colors.fail,
                        colors = colors
                    )
                }
                cur.planeMediaOk?.let { ok ->
                    val mediaLbl = if (cur.planeMediaAlive > 0) "${strings.planeMediaWord} ${cur.planeMediaAlive}" else strings.planeMediaWord
                    StatusPillBadge(
                        text = mediaLbl,
                        color = if (ok) colors.pass else colors.fail,
                        colors = colors
                    )
                }
                if (cur.runtimeEscalationAttempts > 0) {
                    StatusPillBadge(
                        text = "${strings.escalationAttemptsWord} ${cur.runtimeEscalationAttempts}/3",
                        color = colors.warn,
                        colors = colors
                    )
                }
            }

            if (cur.emergencyRescueApplied) {
                val rescueStatus = if (cur.emergencyRescueRecovered) strings.rescueRecoveredWord else strings.rescueActiveWord
                val actionsLine = if (cur.emergencyRescueActions.isNotEmpty()) {
                    " · ${cur.emergencyRescueActions.joinToString(", ")}"
                } else {
                    ""
                }
                Text(
                    text = "${strings.emergencyRescueBanner}: ${cur.emergencyRescueReason.ifBlank { "auto-fix" }} · $rescueStatus$actionsLine",
                    style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.5.sp),
                    color = if (cur.emergencyRescueRecovered) colors.pass else colors.warn
                )
            }

            if (cur.effectiveSettings.isNotEmpty()) {
                val displayKeys = listOf(
                    "autopilot_mode",
                    "effective_worker_threads",
                    "effective_qos_level",
                    "tls_enabled",
                    "tls_client_hello_split",
                    "tls_split_mode",
                    "tls_record_padding",
                    "ws_http_fallback",
                    "flowseal_per_dc_enabled",
                    "doh_mode",
                    "ip_family_preference",
                    "websocket_keep_alive_seconds",
                    "mtproto_pool_size",
                    "tcp_nodelay",
                    "socket_buffer_ceiling"
                )
                val pairs = displayKeys.mapNotNull { k ->
                    cur.effectiveSettings[k]?.let { k to it }
                }.ifEmpty {
                    cur.effectiveSettings.entries.take(10).map { it.key to it.value }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    pairs.forEach { (k, v) ->
                        StatusPillBadge(
                            text = strings.formatEffectiveSettingChip(k, v),
                            color = colors.textSecondary,
                            colors = colors
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LabImpactTableCard(
    strings: BenchStrings,
    colors: BenchColors,
    entries: List<NamedReport>,
    onApplyBest: (Map<String, String>, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val deltas = remember(entries) {
        if (entries.size < 2) emptyList() else computeLabDeltas(entries.first(), entries)
    }
    if (deltas.isEmpty()) return

    val bestOverrides = remember(deltas) {
        buildMap {
            deltas.filter { it.recommended && it.overrides.isNotEmpty() }
                .sortedWith(compareBy<com.mirrly.bench.core.LabFactorDelta> { it.scoreDelta }.thenBy { it.throughputDeltaPct })
                .forEach { putAll(it.overrides) }
        }
    }
    val bestExtraCli = remember(deltas) {
        deltas.filter { it.recommended && it.extraCliArgs.isNotBlank() }
            .sortedWith(compareBy<com.mirrly.bench.core.LabFactorDelta> { it.scoreDelta }.thenBy { it.throughputDeltaPct })
            .map { it.extraCliArgs }
            .distinct()
            .joinToString(" ")
            .ifBlank { null }
    }
    val helpedNames = remember(deltas) { deltas.filter { it.recommended }.map { it.factorLabel } }
    val hurtNames = remember(deltas) { deltas.filter { !it.recommended && it.scoreDelta < -5 }.map { it.factorLabel } }

    GroupBlock(
        title = strings.labImpactTableTitle,
        colors = colors,
        modifier = modifier,
        trailing = {
            if (bestOverrides.isNotEmpty() || bestExtraCli != null) {
                CompactChip(
                    text = strings.applyBestSettingsBtn,
                    selected = true,
                    accent = colors.pass,
                    colors = colors,
                    onClick = { onApplyBest(bestOverrides, bestExtraCli) }
                )
            }
        }
    ) {
        if (helpedNames.isNotEmpty() || hurtNames.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (helpedNames.isNotEmpty()) {
                    Text(
                        text = "${strings.labSummaryHelped}: ${helpedNames.joinToString(", ")}",
                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.5.sp),
                        color = colors.pass
                    )
                }
                if (hurtNames.isNotEmpty()) {
                    Text(
                        text = "${strings.labSummaryHurt}: ${hurtNames.joinToString(", ")}",
                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.5.sp),
                        color = colors.warn
                    )
                }
            }
            Hairline(colors)
        }
        deltas.forEachIndexed { idx, row ->
            if (idx > 0) Hairline(colors)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = row.factorLabel,
                        style = BenchThemeTokens.LabelStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    StatusPillBadge(
                        text = if (row.recommended) strings.recommendedWord else strings.neutralWord,
                        color = if (row.recommended) colors.pass else colors.textMuted,
                        colors = colors
                    )
                }
                val scoreTxt = if (row.scoreDelta >= 0) "+${row.scoreDelta}" else "${row.scoreDelta}"
                val spdTxt = String.format(Locale.US, "%+.1f%%", row.throughputDeltaPct)
                val p99Txt = String.format(Locale.US, "%+.1f%%", row.p99DeltaPct)
                val cpuTxt = String.format(Locale.US, "%+.1f%%", row.cpuDeltaPct)
                val rssTxt = String.format(Locale.US, "%+.1f%%", row.rssDeltaPct)
                val energyTxt = String.format(Locale.US, "%+.1f%%", row.energyDeltaPct)
                val delivTxt = String.format(Locale.US, "%+.1f%%", row.deliveryDeltaPct)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatusPillBadge(
                        text = "$scoreTxt ${strings.ptsSuffix}",
                        color = when {
                            row.scoreDelta > 0 -> colors.pass
                            row.scoreDelta < 0 -> colors.fail
                            else -> colors.textSecondary
                        },
                        colors = colors
                    )
                    StatusPillBadge(
                        text = "${strings.speedShort} $spdTxt",
                        color = when {
                            row.throughputDeltaPct > 0.5 -> colors.pass
                            row.throughputDeltaPct < -0.5 -> colors.warn
                            else -> colors.textSecondary
                        },
                        colors = colors
                    )
                    StatusPillBadge(
                        text = "${strings.p99Short} $p99Txt",
                        color = when {
                            row.p99DeltaPct < -0.5 -> colors.pass
                            row.p99DeltaPct > 0.5 -> colors.warn
                            else -> colors.textSecondary
                        },
                        colors = colors
                    )
                    StatusPillBadge(
                        text = "CPU $cpuTxt",
                        color = when {
                            row.cpuDeltaPct < -0.5 -> colors.pass
                            row.cpuDeltaPct > 0.5 -> colors.warn
                            else -> colors.textSecondary
                        },
                        colors = colors
                    )
                    if (kotlin.math.abs(row.rssDeltaPct) >= 1.0) {
                        StatusPillBadge(
                            text = "${strings.ramShort} $rssTxt",
                            color = when {
                                row.rssDeltaPct < -1.0 -> colors.pass
                                row.rssDeltaPct > 5.0 -> colors.warn
                                else -> colors.textSecondary
                            },
                            colors = colors
                        )
                    }
                    if (kotlin.math.abs(row.energyDeltaPct) >= 1.0) {
                        StatusPillBadge(
                            text = "${strings.energyShort} $energyTxt",
                            color = when {
                                row.energyDeltaPct < -1.0 -> colors.pass
                                row.energyDeltaPct > 2.0 -> colors.warn
                                else -> colors.textSecondary
                            },
                            colors = colors
                        )
                    }
                    if (kotlin.math.abs(row.deliveryDeltaPct) >= 0.2) {
                        StatusPillBadge(
                            text = "${strings.deliveryShort} $delivTxt",
                            color = when {
                                row.deliveryDeltaPct > 0.2 -> colors.pass
                                row.deliveryDeltaPct < -0.5 -> colors.fail
                                else -> colors.textSecondary
                            },
                            colors = colors
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MirrlyGapMapCard(
    strings: BenchStrings,
    colors: BenchColors,
    entries: List<NamedReport>,
    modifier: Modifier = Modifier
) {
    val isRu = strings.lang == com.mirrly.bench.core.AppLang.RU
    val findings = remember(entries, isRu) {
        computeMirrlyGapFindings(entries, isRu)
    }
    if (findings.isEmpty()) return

    GroupBlock(title = strings.mirrlyGapMapTitle, colors = colors, modifier = modifier) {
        findings.forEachIndexed { idx, f ->
            if (idx > 0) Hairline(colors)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = f.metricLabel,
                        style = BenchThemeTokens.LabelStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    StatusPillBadge(
                        text = if (f.isMirrlyStrength) strings.gapStrengthTag else strings.gapWeaknessTag,
                        color = if (f.isMirrlyStrength) colors.pass else colors.warn,
                        colors = colors
                    )
                }
                Text(
                    text = "mirrlyengine: ${f.mirrlyValue} · ${f.leaderLabel}: ${f.leaderValue}",
                    style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.5.sp),
                    color = colors.textSecondary
                )
                Text(
                    text = f.detail,
                    style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                    color = colors.textMuted
                )
            }
        }
    }
}

@Composable
private fun CarrierSimReportCard(
    strings: BenchStrings,
    colors: BenchColors,
    csA: CarrierSimReport?,
    csB: CarrierSimReport?,
    lblA: String,
    lblB: String?,
    modifier: Modifier = Modifier
) {
    val base = csA ?: csB ?: return
    val ru = strings.lang == AppLang.RU
    val title = if (ru) "Симулятор операторов РФ" else "RU Mobile Carriers"
    val modeDesc = if (base.modeKind == "live_wifi") {
        val tgt = base.liveTarget ?: "live"
        if (ru) {
            String.format(Locale.US, "Wi-Fi (%s, база %.1f мс)", tgt, base.liveWifiBaselineRttMs)
        } else {
            String.format(Locale.US, "Wi-Fi (%s, base %.1f ms)", tgt, base.liveWifiBaselineRttMs)
        }
    } else {
        if (ru) "Стенд (local_mock)" else "Mock (local_mock)"
    }
    val dpiOkCount = base.carriers.count { it.dpiEvasionPass }

    GroupBlock(
        title = title,
        colors = colors,
        modifier = modifier,
        trailing = {
            StatusPillBadge(
                text = if (csA != null && csB != null) {
                    "${csA.overallSurvivalScore} vs ${csB.overallSurvivalScore}"
                } else {
                    "${base.overallSurvivalScore}/1000"
                },
                color = when {
                    base.carriersFailed > 0 -> colors.fail
                    base.carriersWarn > 0 -> colors.warn
                    else -> colors.pass
                },
                colors = colors
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = if (ru) {
                    "$modeDesc · PASS ${base.carriersPassed} · WARN ${base.carriersWarn} · FAIL ${base.carriersFailed} · DPI $dpiOkCount/${base.carriers.size}"
                } else {
                    "$modeDesc · PASS ${base.carriersPassed} · WARN ${base.carriersWarn} · FAIL ${base.carriersFailed} · DPI $dpiOkCount/${base.carriers.size}"
                },
                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.5.sp),
                color = colors.textSecondary
            )
            if (csA != null && csB != null && lblB != null) {
                Text(
                    text = "$lblA (${csA.overallSurvivalScore}) vs $lblB (${csB.overallSurvivalScore})",
                    style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                    color = colors.textMuted
                )
            }
        }
        base.carriers.forEach { c ->
            Hairline(colors)
            val rival = csB?.carriers?.firstOrNull { it.id == c.id }
            val verdictColor = when (c.verdict) {
                "PASS" -> colors.pass
                "WARN" -> colors.warn
                else -> colors.fail
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${c.name} (${c.operatorGroup})",
                        style = BenchThemeTokens.LabelStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    StatusPillBadge(
                        text = if (rival != null) {
                            "${c.survivalScore}/${rival.survivalScore} ${c.verdict}"
                        } else {
                            "${c.survivalScore} ${c.verdict}"
                        },
                        color = verdictColor,
                        colors = colors
                    )
                }
                Text(
                    text = String.format(
                        Locale.US,
                        "Deliv %.1f%% · p50 %.1f / p99 %.1f ms · Bloat %.2fx · DPI %s",
                        c.packetDeliveryPct,
                        c.baselineP50Ms,
                        c.loadedP99Ms,
                        c.bufferbloatRatio,
                        if (c.dpiEvasionPass) "PASS" else "FAIL"
                    ),
                    style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                    color = colors.textSecondary
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "CGNAT %.0f%% · Handover %.1f ms · Tail %.1f mW",
                        c.cgnatRecoveryPct,
                        c.handoverTtrMs,
                        c.modemRadioTailMw
                    ),
                    style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                    color = colors.textMuted
                )
            }
        }
    }
}
