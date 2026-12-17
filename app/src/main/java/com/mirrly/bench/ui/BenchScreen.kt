package com.mirrly.bench.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import java.util.Locale
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirrly.bench.ObserveScrollDirection
import com.mirrly.bench.core.AppLang
import com.mirrly.bench.core.BenchMode
import com.mirrly.bench.core.BenchRunMode
import com.mirrly.bench.core.BenchRunOptions
import com.mirrly.bench.core.BenchStrings
import com.mirrly.bench.core.EngineProfile
import com.mirrly.bench.core.EngineType
import com.mirrly.bench.core.ExternalProto
import com.mirrly.bench.core.LAUNCH_MIRRLY_CORE_MODES
import com.mirrly.bench.core.LabDomain
import com.mirrly.bench.core.LabFactorSpec
import com.mirrly.bench.core.LaunchScenario
import com.mirrly.bench.core.MAX_LAB_FACTORS
import com.mirrly.bench.core.MIN_BENCH_DURATION_SECS
import com.mirrly.bench.core.RU_CARRIER_FILTERS
import com.mirrly.bench.core.RunnerState
import com.mirrly.bench.core.applyLaunchScenario
import com.mirrly.bench.core.buildDefaultLabFactors
import com.mirrly.bench.core.commonExternalProtos
import com.mirrly.bench.core.pickBestExternalProto
import com.mirrly.bench.core.resolveEffectiveLabDomain
import com.mirrly.bench.core.resolveLaunchScenario
import com.mirrly.bench.core.supportsConfigLab
import com.mirrly.bench.core.supportsLabOffline
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BenchScreen(
    strings: BenchStrings,
    colors: BenchColors,
    engines: List<EngineProfile>,
    options: BenchRunOptions,
    runnerState: RunnerState,
    onScrollHideTop: (Boolean) -> Unit,
    onOptionsChange: (BenchRunOptions) -> Unit,
    onStartRun: () -> Unit,
    onStopRun: () -> Unit,
    onFinishLiveSession: () -> Unit = {},
    onOpenEngineSettings: (String) -> Unit = {},
    onGoToEngines: () -> Unit = {},
    onStartConfigLab: (EngineProfile, LabDomain, List<LabFactorSpec>) -> Unit = { _, _, _ -> }
) {
    val haptics = LocalBenchHaptics.current
    val isRun = runnerState.isRunning
    var expandedHint by remember { mutableStateOf<String?>(null) }
    var pickingSlot by remember { mutableStateOf<String?>(null) }
    var paramsExpanded by remember { mutableStateOf(false) }
    var disabledScenarioReason by remember { mutableStateOf<String?>(null) }
    var labDomainNotice by remember { mutableStateOf<String?>(null) }

    val scrollState = rememberScrollState()
    ObserveScrollDirection(scrollState, onScrollHideTop)

    val runnableEngines = remember(engines) { engines }
    val runnableCount = remember(engines) { engines.count { it.type.isRunnable } }
    val selectedTargets = remember(engines, options.selectedEngineIds, options.runMode) {
        val picked = options.selectedEngineIds.mapNotNull { id -> engines.firstOrNull { it.id == id } }
        when (options.runMode) {
            BenchRunMode.COMPARE -> picked.filter { it.type.isRunnable }.take(5)
                .ifEmpty { listOfNotNull(engines.firstOrNull { it.type.isRunnable }) }
            BenchRunMode.CONFIG_LAB -> listOfNotNull(
                picked.firstOrNull { it.supportsConfigLab() }
                    ?: engines.firstOrNull { it.supportsConfigLab() }
                    ?: picked.firstOrNull()
                    ?: engines.firstOrNull()
            )
            BenchRunMode.SINGLE -> listOfNotNull(picked.firstOrNull() ?: engines.firstOrNull())
        }
    }
    val allSupportInternal = selectedTargets.isNotEmpty() && selectedTargets.all { it.type.supportsInternalModes }
    val effectiveInternal = options.runMode != BenchRunMode.CONFIG_LAB && options.useInternalMode && allSupportInternal
    val allowedProtos = remember(selectedTargets) { commonExternalProtos(selectedTargets) }
    val activeScenario = remember(options, allSupportInternal) {
        resolveLaunchScenario(options, allSupportInternal)
    }

    val singleLabEngine = if (options.runMode == BenchRunMode.CONFIG_LAB) selectedTargets.singleOrNull() else null
    val effectiveLabDomain = remember(singleLabEngine?.id, singleLabEngine?.cffiExports, options.labDomain) {
        if (singleLabEngine != null) resolveEffectiveLabDomain(singleLabEngine, options.labDomain)
        else options.labDomain
    }
    val availableLabFactors = remember(
        singleLabEngine?.id,
        singleLabEngine?.cffiExports,
        singleLabEngine?.allSettingsExports,
        singleLabEngine?.discoveredCliFlags,
        singleLabEngine?.supportsSettingsJson,
        effectiveLabDomain
    ) {
        if (singleLabEngine != null && singleLabEngine.supportsConfigLab()) {
            buildDefaultLabFactors(singleLabEngine, effectiveLabDomain)
        } else {
            emptyList()
        }
    }
    val selectedLabFactors = remember(availableLabFactors, options.selectedLabFactorIds) {
        val picked = availableLabFactors.filter { it.id in options.selectedLabFactorIds }.take(MAX_LAB_FACTORS)
        picked.ifEmpty { availableLabFactors.take(3) }
    }

    fun computeLabStateFor(eng: EngineProfile?, dom: LabDomain, curIds: Set<String>): Pair<LabDomain, Set<String>> {
        if (eng == null) return dom to emptySet()
        val effDom = resolveEffectiveLabDomain(eng, dom)
        val avail = buildDefaultLabFactors(eng, effDom)
        val validCur = curIds.filter { id -> avail.any { it.id == id } }.take(MAX_LAB_FACTORS).toSet()
        return effDom to validCur.ifEmpty { avail.take(3).map { it.id }.toSet() }
    }

    var attachStatus by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    val attachKey = remember(engines) {
        engines.filter { it.type == EngineType.ATTACH }.joinToString(",") { "${it.id}=${it.attachAddr}" }
    }
    LaunchedEffect(attachKey, pickingSlot, options.runMode) {
        val attaches = engines.filter { it.type == EngineType.ATTACH }
        if (attaches.isEmpty()) {
            attachStatus = emptyMap()
            return@LaunchedEffect
        }
        val probed = withContext(Dispatchers.IO) {
            attaches.associate { eng ->
                eng.id to probeAttachPortOpen(eng.attachAddr)
            }
        }
        attachStatus = probed
    }

    val toggleHint: (String) -> Unit = { k ->
        expandedHint = if (expandedHint == k) null else k
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .fadingEdges(scrollState, maxTopFadeHeight = 20.dp, maxBottomFadeHeight = 56.dp)
            .verticalScroll(scrollState)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GroupBlock(
            title = strings.groupTarget,
            colors = colors,
            modifier = Modifier
                .staggeredEntrance(0)
                .alpha(if (isRun) 0.6f else 1f),
            hintKey = "target",
            expandedHintKey = expandedHint,
            hintText = strings.hintText("target"),
            onToggleHint = toggleHint,
            trailing = {
                val single = if (options.runMode != BenchRunMode.COMPARE) selectedTargets.singleOrNull() else null
                if (single != null && !isRun) {
                    CompactChip(
                        text = strings.engineSettingsBtn,
                        selected = false,
                        accent = colors.accent,
                        colors = colors,
                        onClick = { onOpenEngineSettings(single.id) }
                    )
                }
            }
        ) {
            val modeIdx = when (options.runMode) {
                BenchRunMode.SINGLE -> 0
                BenchRunMode.COMPARE -> 1
                BenchRunMode.CONFIG_LAB -> 2
            }
            SegmentedTabs(
                labels = listOf(strings.modeSingleShort, strings.modeCompareShort, strings.modeLabShort),
                selectedIndex = modeIdx,
                accent = colors.accent,
                colors = colors,
                enabled = !isRun,
                modifier = Modifier.padding(8.dp),
                onSelect = { idx ->
                    disabledScenarioReason = null
                    labDomainNotice = null
                    pickingSlot = null
                    when (idx) {
                        0 -> {
                            val oneId = options.selectedEngineIds.firstOrNull { id ->
                                engines.firstOrNull { it.id == id }?.type?.isRunnable == true
                            } ?: engines.firstOrNull { it.type.isRunnable }?.id ?: "builtin"
                            val nextTargets = listOfNotNull(engines.firstOrNull { it.id == oneId })
                            val nextProto = pickBestExternalProto(options.externalProto, nextTargets)
                            val nextInt = options.useInternalMode && nextTargets.all { it.type.supportsInternalModes }
                            onOptionsChange(
                                options.copy(
                                    runMode = BenchRunMode.SINGLE,
                                    multiMode = false,
                                    selectedEngineIds = listOf(oneId),
                                    externalProto = nextProto,
                                    useInternalMode = nextInt
                                )
                            )
                        }
                        1 -> {
                            val cur = options.selectedEngineIds.filter { id ->
                                engines.firstOrNull { it.id == id }?.type?.isRunnable == true
                            }.ifEmpty { listOfNotNull(engines.firstOrNull { it.type.isRunnable }?.id) }
                            val nextIds = if (cur.size >= 2) {
                                cur.take(5)
                            } else {
                                val second = engines.firstOrNull { it.id !in cur && it.type.isRunnable }?.id
                                if (second != null) (cur + second).take(5) else cur
                            }
                            val nextTargets = nextIds.mapNotNull { id -> engines.firstOrNull { it.id == id } }
                            val nextProto = pickBestExternalProto(options.externalProto, nextTargets)
                            val nextInt = options.useInternalMode && nextTargets.all { it.type.supportsInternalModes }
                            onOptionsChange(
                                options.copy(
                                    runMode = BenchRunMode.COMPARE,
                                    multiMode = true,
                                    selectedEngineIds = nextIds,
                                    externalProto = nextProto,
                                    useInternalMode = nextInt
                                )
                            )
                        }
                        else -> {
                            val curSingle = engines.firstOrNull { it.id == options.selectedEngineIds.firstOrNull() }
                            val labEng = curSingle?.takeIf { it.supportsConfigLab() }
                                ?: engines.firstOrNull { it.supportsConfigLab() }
                                ?: curSingle
                                ?: engines.firstOrNull()
                            val nextIds = listOfNotNull(labEng?.id)
                            val (effDom, seedFactors) = computeLabStateFor(labEng, options.labDomain, options.selectedLabFactorIds)
                            onOptionsChange(
                                options.copy(
                                    runMode = BenchRunMode.CONFIG_LAB,
                                    multiMode = false,
                                    useInternalMode = false,
                                    selectedEngineIds = nextIds,
                                    labDomain = effDom,
                                    selectedLabFactorIds = seedFactors
                                )
                            )
                        }
                    }
                }
            )
            Hairline(colors)
            if (options.runMode != BenchRunMode.COMPARE) {
                val singleEngine = selectedTargets.firstOrNull()
                SlotSelectorRow(
                    dotColor = colors.slotA,
                    label = strings.slotALabel,
                    engine = singleEngine,
                    attachReady = singleEngine?.takeIf { it.type == EngineType.ATTACH }?.let { attachStatus[it.id] },
                    expanded = pickingSlot == "A",
                    enabled = !isRun,
                    strings = strings,
                    colors = colors,
                    onClick = {
                        haptics?.tick()
                        pickingSlot = if (pickingSlot == "A") null else "A"
                    }
                )
                if (singleEngine != null && (singleEngine.settingsOverrides.isNotEmpty() || singleEngine.extraCliArgs.isNotBlank())) {
                    val overrideCount = singleEngine.settingsOverrides.size + if (singleEngine.extraCliArgs.isNotBlank()) 1 else 0
                    val apMode = singleEngine.settingsOverrides["autopilot_mode"]?.let { modeNum ->
                        when (modeNum.trim()) {
                            "0" -> strings.formatAutopilotModeName("off")
                            "2" -> strings.formatAutopilotModeName("emergency_rescue")
                            else -> strings.formatAutopilotModeName("full_auto")
                        }
                    }
                    Hairline(colors)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = apMode ?: strings.engineSettingsTitle,
                            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.5.sp),
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        StatusPillBadge(
                            text = strings.overridesActiveBadge(overrideCount),
                            color = colors.accent,
                            colors = colors
                        )
                    }
                }
                AnimatedVisibility(
                    visible = pickingSlot == "A" && !isRun,
                    enter = expandVertically(tween(220, easing = BenchThemeTokens.SmoothEaseOut)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(120))
                ) {
                    InlineEnginePicker(
                        engines = runnableEngines,
                        selectedId = singleEngine?.id.orEmpty(),
                        attachStatus = attachStatus,
                        labOnly = options.runMode == BenchRunMode.CONFIG_LAB,
                        accent = colors.slotA,
                        strings = strings,
                        colors = colors,
                        onPick = { picked ->
                            val allowPick = if (options.runMode == BenchRunMode.CONFIG_LAB) {
                                picked.supportsConfigLab()
                            } else {
                                picked.type.isRunnable
                            }
                            if (!allowPick) return@InlineEnginePicker
                            haptics?.tick()
                            disabledScenarioReason = null
                            labDomainNotice = null
                            if (options.runMode == BenchRunMode.CONFIG_LAB) {
                                val (effDom, nextFactors) = computeLabStateFor(picked, options.labDomain, options.selectedLabFactorIds)
                                onOptionsChange(
                                    options.copy(
                                        selectedEngineIds = listOf(picked.id),
                                        useInternalMode = false,
                                        labDomain = effDom,
                                        selectedLabFactorIds = nextFactors
                                    )
                                )
                            } else {
                                val nextInternal = if (!picked.type.supportsInternalModes) false else options.useInternalMode
                                val nextProto = pickBestExternalProto(options.externalProto, listOf(picked))
                                onOptionsChange(
                                    options.copy(
                                        selectedEngineIds = listOf(picked.id),
                                        useInternalMode = nextInternal,
                                        externalProto = nextProto
                                    )
                                )
                            }
                            pickingSlot = null
                        }
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.selectedEnginesLabel(selectedTargets.size),
                        style = BenchThemeTokens.LabelStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Text(
                        text = strings.pickMultiHint,
                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 175.dp)
                    )
                }
                if (runnableCount < 2) {
                    Hairline(colors)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.compareNeedTwoMsg,
                            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.5.sp),
                            color = colors.warn,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        if (!isRun) {
                            CompactChip(
                                text = strings.compareImportMoreBtn,
                                selected = false,
                                accent = colors.accent,
                                colors = colors,
                                onClick = onGoToEngines
                            )
                        }
                    }
                }
                Hairline(colors)
                engines.forEachIndexed { idx, eng ->
                    if (idx > 0) Hairline(colors)
                    val selPos = options.selectedEngineIds.indexOf(eng.id)
                    val isSel = selPos >= 0
                    val badgeColor = if (isSel) colors.slotColors[selPos.coerceIn(0, 4)] else colors.textMuted
                    val enabled = eng.type.isRunnable && !isRun
                    val overrideCount = eng.settingsOverrides.size + if (eng.extraCliArgs.isNotBlank()) 1 else 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (eng.type.isRunnable) 1f else 0.55f)
                            .clickable(enabled = enabled) {
                                haptics?.tick()
                                disabledScenarioReason = null
                                val cur = options.selectedEngineIds.toMutableList()
                                if (isSel) {
                                    if (cur.size > 1) cur.remove(eng.id)
                                } else if (cur.size < 5) {
                                    cur.add(eng.id)
                                }
                                val nextEngines = cur.mapNotNull { id -> engines.firstOrNull { it.id == id } }
                                val nextInt = options.useInternalMode && nextEngines.all { it.type.supportsInternalModes }
                                val nextProto = pickBestExternalProto(options.externalProto, nextEngines)
                                onOptionsChange(
                                    options.copy(
                                        selectedEngineIds = cur,
                                        useInternalMode = nextInt,
                                        externalProto = nextProto
                                    )
                                )
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(if (isSel) badgeColor.copy(alpha = if (colors.isDark) 0.16f else 0.13f) else colors.surfaceSubtle)
                                    .border(1.dp, if (isSel) badgeColor.copy(alpha = 0.85f) else colors.cardBorder, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isSel) "#${selPos + 1}" else "+",
                                    style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = if (isSel) badgeColor else colors.textMuted
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = eng.name,
                                    style = BenchThemeTokens.LabelStyle,
                                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val typeSuffix = if (eng.type.isRunnable) "${strings.engineTypeLabel(eng.type)} · ${eng.abi}" else "${strings.engineTypeLabel(eng.type)} · ${strings.jniAttachOnlyTag}"
                                val subLine = if (overrideCount > 0) "$typeSuffix · ${strings.overridesActiveBadge(overrideCount)}" else typeSuffix
                                Text(
                                    text = subLine,
                                    style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                                    color = if (isSel) badgeColor else colors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (eng.type == EngineType.ATTACH) {
                            val isUp = attachStatus[eng.id]
                            if (isUp != null) {
                                StatusPillBadge(
                                    text = if (isUp) strings.attachReadyWord else strings.attachClosedWord,
                                    color = if (isUp) colors.pass else colors.warn,
                                    colors = colors
                                )
                            }
                        }
                    }
                }
            }
        }

        if (options.runMode == BenchRunMode.CONFIG_LAB) {
            GroupBlock(
                title = strings.step2LabTitle,
                colors = colors,
                modifier = Modifier
                    .staggeredEntrance(1)
                    .alpha(if (isRun) 0.6f else 1f),
                hintKey = "lab",
                expandedHintKey = expandedHint,
                hintText = strings.hintText("lab"),
                onToggleHint = toggleHint
            ) {
                if (singleLabEngine == null || !singleLabEngine.supportsConfigLab()) {
                    Text(
                        text = strings.labUnsupportedEngineMsg,
                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 11.sp, lineHeight = 15.sp),
                        color = colors.warn,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                } else {
                    val canLabOffline = singleLabEngine.supportsLabOffline()
                    val isMirrlyJson = singleLabEngine.supportsSettingsJson ||
                        singleLabEngine.type == EngineType.BUILTIN ||
                        singleLabEngine.type == EngineType.MIRRLY_INTERNAL

                    SegmentedTabs(
                        labels = listOf(strings.labDomainOffline, strings.labDomainLive),
                        selectedIndex = if (effectiveLabDomain == LabDomain.OFFLINE_CORE) 0 else 1,
                        accent = colors.accent,
                        colors = colors,
                        enabled = !isRun,
                        modifier = Modifier.padding(10.dp),
                        onSelect = { idx ->
                            val reqDom = if (idx == 0) LabDomain.OFFLINE_CORE else LabDomain.LIVE_TELEGRAM
                            if (reqDom == LabDomain.OFFLINE_CORE && !canLabOffline) {
                                labDomainNotice = strings.labOfflineNeedsSocks5
                                return@SegmentedTabs
                            }
                            labDomainNotice = null
                            val (effDom, nextFactors) = computeLabStateFor(singleLabEngine, reqDom, options.selectedLabFactorIds)
                            onOptionsChange(
                                options.copy(
                                    labDomain = effDom,
                                    selectedLabFactorIds = nextFactors
                                )
                            )
                        }
                    )
                    if (!canLabOffline && labDomainNotice != null) {
                        Text(
                            text = labDomainNotice.orEmpty(),
                            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.5.sp),
                            color = colors.warn,
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                        )
                    }
                    Hairline(colors)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.labFactorsHeader(selectedLabFactors.size, MAX_LAB_FACTORS),
                            style = BenchThemeTokens.LabelStyle,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            text = strings.labLimitNote(MAX_LAB_FACTORS),
                            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                            color = colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 180.dp)
                        )
                    }
                    if (availableLabFactors.isEmpty()) {
                        Text(
                            text = strings.labNoFactorsMsg,
                            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 11.sp),
                            color = colors.warn,
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                        )
                    } else {
                        val pickedIdSet = selectedLabFactors.map { it.id }.toSet()
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 10.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableLabFactors.forEach { factor ->
                                val isSel = factor.id in pickedIdSet
                                val canAdd = pickedIdSet.size < MAX_LAB_FACTORS
                                Box(modifier = Modifier.alpha(if (isSel || canAdd) 1f else 0.45f)) {
                                    CompactChip(
                                        text = if (strings.lang == AppLang.RU) factor.labelRu else factor.labelEn,
                                        selected = isSel,
                                        accent = colors.slotA,
                                        colors = colors,
                                        onClick = {
                                            if (isRun) return@CompactChip
                                            val next = if (isSel) {
                                                if (pickedIdSet.size > 1) pickedIdSet - factor.id else pickedIdSet
                                            } else if (canAdd) {
                                                pickedIdSet + factor.id
                                            } else {
                                                pickedIdSet
                                            }
                                            if (next != pickedIdSet) {
                                                onOptionsChange(options.copy(selectedLabFactorIds = next))
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                    Hairline(colors)
                    val baseNote = when {
                        isMirrlyJson && effectiveLabDomain == LabDomain.OFFLINE_CORE -> strings.labBaseNoteOffline
                        isMirrlyJson && effectiveLabDomain == LabDomain.LIVE_TELEGRAM -> strings.labBaseNoteLive
                        else -> strings.labBaseNoteGeneric
                    }
                    Text(
                        text = baseNote,
                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.5.sp, lineHeight = 14.5.sp),
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        } else {
            GroupBlock(
                title = strings.groupProfile,
                colors = colors,
                modifier = Modifier
                    .staggeredEntrance(1)
                    .alpha(if (isRun) 0.6f else 1f),
                hintKey = "profile",
                expandedHintKey = expandedHint,
                hintText = strings.hintText("profile"),
                onToggleHint = toggleHint
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LaunchScenario.entries.forEach { scen ->
                        val enabled = when (scen) {
                            LaunchScenario.MIRRLY_CORE -> allSupportInternal
                            LaunchScenario.OFFLINE_SPEED -> ExternalProto.SOCKS5 in allowedProtos
                            LaunchScenario.TELEGRAM_AUTO, LaunchScenario.TELEGRAM_LIVE -> true
                        }
                        Box(modifier = Modifier.alpha(if (enabled) 1f else 0.45f)) {
                            CompactChip(
                                text = strings.scenarioLabel(scen),
                                selected = activeScenario == scen,
                                accent = colors.accent,
                                colors = colors,
                                onClick = {
                                    if (isRun) return@CompactChip
                                    if (enabled) {
                                        haptics?.tick()
                                        disabledScenarioReason = null
                                        onOptionsChange(applyLaunchScenario(options, scen, selectedTargets))
                                    } else {
                                        haptics?.tick()
                                        disabledScenarioReason = when (scen) {
                                            LaunchScenario.MIRRLY_CORE -> strings.scenarioDisabledMirrlyOnly
                                            LaunchScenario.OFFLINE_SPEED -> strings.scenarioDisabledSocks5Only
                                            else -> null
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = disabledScenarioReason != null) {
                    Text(
                        text = disabledScenarioReason.orEmpty(),
                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.5.sp),
                        color = colors.warn,
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 6.dp)
                    )
                }

                Text(
                    text = strings.scenarioGuide(activeScenario),
                    style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 11.sp, lineHeight = 15.sp),
                    color = colors.textSecondary,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                )

                if (options.runMode == BenchRunMode.COMPARE && activeScenario == LaunchScenario.TELEGRAM_LIVE) {
                    Text(
                        text = strings.compareLiveSequentialNote,
                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.5.sp, lineHeight = 14.sp),
                        color = colors.accent,
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                    )
                }

                when (activeScenario) {
                    LaunchScenario.TELEGRAM_AUTO -> {
                        val hasMt = ExternalProto.MTPROTO_LIVE in allowedProtos
                        val hasS5 = ExternalProto.SOCKS5_LIVE in allowedProtos
                        if (hasMt && hasS5) {
                            Hairline(colors)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(strings.protocolWord, style = BenchThemeTokens.LabelStyle, color = colors.textSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CompactChip(
                                        text = "MTProto",
                                        selected = options.externalProto != ExternalProto.SOCKS5_LIVE,
                                        accent = colors.slotA,
                                        colors = colors,
                                        onClick = {
                                            if (isRun) return@CompactChip
                                            onOptionsChange(
                                                options.copy(
                                                    useInternalMode = false,
                                                    externalProto = ExternalProto.MTPROTO_LIVE,
                                                    durationSecs = options.durationSecs.coerceAtLeast(MIN_BENCH_DURATION_SECS)
                                                )
                                            )
                                        }
                                    )
                                    CompactChip(
                                        text = "SOCKS5",
                                        selected = options.externalProto == ExternalProto.SOCKS5_LIVE,
                                        accent = colors.slotA,
                                        colors = colors,
                                        onClick = {
                                            if (isRun) return@CompactChip
                                            onOptionsChange(
                                                options.copy(
                                                    useInternalMode = false,
                                                    externalProto = ExternalProto.SOCKS5_LIVE,
                                                    durationSecs = options.durationSecs.coerceAtLeast(MIN_BENCH_DURATION_SECS)
                                                )
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                    LaunchScenario.TELEGRAM_LIVE -> {
                        val hasMt = ExternalProto.LIVE_MTPROTO in allowedProtos
                        val hasS5 = ExternalProto.LIVE_SOCKS5 in allowedProtos
                        if (hasMt && hasS5) {
                            Hairline(colors)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(strings.protocolWord, style = BenchThemeTokens.LabelStyle, color = colors.textSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CompactChip(
                                        text = "SOCKS5",
                                        selected = options.externalProto != ExternalProto.LIVE_MTPROTO,
                                        accent = colors.slotA,
                                        colors = colors,
                                        onClick = {
                                            if (isRun) return@CompactChip
                                            onOptionsChange(
                                                options.copy(
                                                    useInternalMode = false,
                                                    externalProto = ExternalProto.LIVE_SOCKS5,
                                                    durationSecs = options.durationSecs.coerceAtLeast(MIN_BENCH_DURATION_SECS)
                                                )
                                            )
                                        }
                                    )
                                    CompactChip(
                                        text = "MTProto",
                                        selected = options.externalProto == ExternalProto.LIVE_MTPROTO,
                                        accent = colors.slotA,
                                        colors = colors,
                                        onClick = {
                                            if (isRun) return@CompactChip
                                            onOptionsChange(
                                                options.copy(
                                                    useInternalMode = false,
                                                    externalProto = ExternalProto.LIVE_MTPROTO,
                                                    durationSecs = options.durationSecs.coerceAtLeast(MIN_BENCH_DURATION_SECS)
                                                )
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                    LaunchScenario.MIRRLY_CORE -> {
                        Hairline(colors)
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            LAUNCH_MIRRLY_CORE_MODES.forEach { m ->
                                val lbl = if (strings.lang == AppLang.RU) m.labelRu else m.labelEn
                                CompactChip(
                                    text = lbl,
                                    selected = options.internalMode == m,
                                    accent = colors.slotA,
                                    colors = colors,
                                    onClick = {
                                        if (!isRun) {
                                            onOptionsChange(
                                                options.copy(
                                                    useInternalMode = true,
                                                    internalMode = m,
                                                    offlineConfirmed = if (m == BenchMode.RU_CARRIERS_LIVE) false else options.offlineConfirmed
                                                )
                                            )
                                        }
                                    }
                                )
                            }
                        }
                        if (options.internalMode == BenchMode.RU_CARRIERS || options.internalMode == BenchMode.RU_CARRIERS_LIVE) {
                            Hairline(colors)
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                RU_CARRIER_FILTERS.forEach { (id, labelEn, labelRu) ->
                                    val cLbl = if (strings.lang == AppLang.RU) labelRu else labelEn
                                    CompactChip(
                                        text = cLbl,
                                        selected = options.carrierProfile == id,
                                        accent = colors.accent,
                                        colors = colors,
                                        onClick = {
                                            if (!isRun) {
                                                onOptionsChange(options.copy(carrierProfile = id))
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                    LaunchScenario.OFFLINE_SPEED -> Unit
                }
            }
        }

        val isLabMode = options.runMode == BenchRunMode.CONFIG_LAB
        val labProto = remember(singleLabEngine?.id, effectiveLabDomain) {
            if (singleLabEngine == null) ExternalProto.MTPROTO_LIVE
            else when (effectiveLabDomain) {
                LabDomain.OFFLINE_CORE -> pickBestExternalProto(ExternalProto.SOCKS5, listOf(singleLabEngine))
                LabDomain.LIVE_TELEGRAM -> pickBestExternalProto(ExternalProto.MTPROTO_LIVE, listOf(singleLabEngine))
            }
        }
        val hasAttachTarget = !isLabMode && selectedTargets.any { it.type == EngineType.ATTACH }
        val showConcurrency = isLabMode || effectiveInternal || activeScenario != LaunchScenario.TELEGRAM_LIVE
        val showInternalTunings = !isLabMode && effectiveInternal
        val showSecret = (isLabMode && effectiveLabDomain == LabDomain.LIVE_TELEGRAM && !labProto.isSocks5) ||
            (!isLabMode && !effectiveInternal && !options.externalProto.isSocks5)
        val showSocksAuth = !isLabMode && !effectiveInternal && options.externalProto.isSocks5 && hasAttachTarget
        val hasAnyTuning = showConcurrency || showInternalTunings || showSecret || showSocksAuth

        GroupBlock(
            title = strings.step3Duration,
            colors = colors,
            modifier = Modifier
                .staggeredEntrance(2)
                .alpha(if (isRun) 0.6f else 1f)
        ) {
            // Duration presets enforcing 1m accuracy minimum (1m, 5m, 15m, 30m, 60m)
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                com.mirrly.bench.core.BENCH_DURATION_PRESETS_SECS.forEach { sec ->
                    CompactChip(
                        text = strings.formatDurationLabel(sec),
                        selected = options.durationSecs == sec,
                        accent = colors.accent,
                        colors = colors,
                        onClick = {
                            if (!isRun) {
                                onOptionsChange(options.copy(durationSecs = sec))
                            }
                        }
                    )
                }
            }

            if (hasAnyTuning) {
                Hairline(colors)

                val summaryParams = buildString {
                    append(strings.formatDurationLabel(options.durationSecs))
                    if (showConcurrency) {
                        append(" · ").append(options.concurrency).append(" ").append(strings.concShort)
                    }
                    if (showInternalTunings) {
                        if (options.workerThreads > 0) append(" · ").append(options.workerThreads).append("t")
                        append(" · rtt ").append(options.injectRttMs).append(strings.msUnit)
                    } else if (showSecret) {
                        append(" · ").append(options.secret.take(6))
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clickable(enabled = !isRun) {
                            haptics?.tick()
                            paramsExpanded = !paramsExpanded
                        }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.paramsCollapsedTitle,
                        style = BenchThemeTokens.LabelStyle,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.widthIn(max = 185.dp)
                    ) {
                        Text(
                            text = summaryParams,
                            style = BenchThemeTokens.MonoSmallStyle,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(6.dp))
                        ChevronIcon(expanded = paramsExpanded, color = colors.textMuted)
                    }
                }

                AnimatedVisibility(
                    visible = paramsExpanded,
                    enter = expandVertically(tween(220, easing = BenchThemeTokens.SmoothEaseOut)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(120))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (showConcurrency) {
                            Hairline(colors)
                            TuningChipsRow(
                                label = strings.concLabel,
                                options = listOf(1, 2, 4, 6, 8),
                                selected = options.concurrency,
                                suffix = "",
                                enabled = !isRun,
                                colors = colors,
                                onSelect = { onOptionsChange(options.copy(concurrency = it)) }
                            )
                        }
                        if (showInternalTunings) {
                            Hairline(colors)
                            TuningChipsRow(
                                label = strings.thrLabel,
                                options = listOf(0, 2, 3, 4),
                                selected = options.workerThreads,
                                suffix = "t",
                                zeroLabel = "Auto",
                                enabled = !isRun,
                                colors = colors,
                                onSelect = { onOptionsChange(options.copy(workerThreads = it)) }
                            )
                            val hasEngineThreads = selectedTargets.any { "worker_threads" in it.settingsOverrides }
                            if (options.workerThreads > 0 && hasEngineThreads) {
                                Text(
                                    text = strings.threadsOverriddenNote(options.workerThreads),
                                    style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                                    color = colors.accent,
                                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 7.dp)
                                )
                            }
                            Hairline(colors)
                            TuningChipsRow(
                                label = strings.rttLabel,
                                options = listOf(0, 4, 45, 120),
                                selected = options.injectRttMs,
                                suffix = strings.msUnit,
                                enabled = !isRun,
                                colors = colors,
                                onSelect = { onOptionsChange(options.copy(injectRttMs = it)) }
                            )
                            Hairline(colors)
                            CompactSwitchRow(strings.offlineSwitch, options.offlineConfirmed, colors, enabled = !isRun) { nextOff ->
                                onOptionsChange(
                                    options.copy(
                                        offlineConfirmed = nextOff,
                                        includeLiveProbe = if (nextOff) false else options.includeLiveProbe
                                    )
                                )
                            }
                            Hairline(colors)
                            CompactSwitchRow(strings.microSwitch, options.includeMicro, colors, enabled = !isRun) {
                                onOptionsChange(options.copy(includeMicro = it))
                            }
                            Hairline(colors)
                            CompactSwitchRow(strings.liveSwitch, options.includeLiveProbe && !options.offlineConfirmed, colors, enabled = !isRun) { nextLive ->
                                onOptionsChange(
                                    options.copy(
                                        includeLiveProbe = nextLive,
                                        offlineConfirmed = if (nextLive) false else options.offlineConfirmed
                                    )
                                )
                            }
                            if ((options.includeLiveProbe || options.internalMode == BenchMode.RU_CARRIERS_LIVE) && !options.offlineConfirmed) {
                                Hairline(colors)
                                CompactFieldRow(
                                    label = strings.domainLabel,
                                    value = options.liveDomain,
                                    placeholder = if (options.internalMode == BenchMode.RU_CARRIERS_LIVE) "cloudflare.com" else "ws.telegram.org",
                                    colors = colors,
                                    onValueChange = { if (!isRun) onOptionsChange(options.copy(liveDomain = it)) }
                                )
                            }
                        }
                        if (showSecret) {
                            Hairline(colors)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = strings.secretLabel,
                                        style = BenchThemeTokens.LabelStyle,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        CompactChip(
                                            text = "dd",
                                            selected = options.secret.startsWith("dd", ignoreCase = true),
                                            accent = colors.accent,
                                            colors = colors,
                                            onClick = {
                                                if (!isRun) {
                                                    onOptionsChange(options.copy(secret = "dd00112233445566778899aabbccddeeff"))
                                                }
                                            }
                                        )
                                        CompactChip(
                                            text = "ee google",
                                            selected = options.secret.startsWith("ee", ignoreCase = true),
                                            accent = colors.accent,
                                            colors = colors,
                                            onClick = {
                                                if (!isRun) {
                                                    onOptionsChange(options.copy(secret = "ee00112233445566778899aabbccddeeff676f6f676c652e636f6d"))
                                                }
                                            }
                                        )
                                    }
                                }
                                CompactInputBox(
                                    value = options.secret,
                                    placeholder = "dd0011...",
                                    colors = colors,
                                    onValueChange = { if (!isRun) onOptionsChange(options.copy(secret = it)) }
                                )
                            }
                        }
                        if (showSocksAuth) {
                            Hairline(colors)
                            CompactFieldRow(
                                label = strings.socksAuthLabel,
                                value = options.socksAuth,
                                placeholder = strings.socksAuthPlaceholder,
                                colors = colors,
                                onValueChange = { if (!isRun) onOptionsChange(options.copy(socksAuth = it)) }
                            )
                        }
                    }
                }
            }
        }

        val ctaAccent = if (isRun) colors.fail else colors.accent
        val safeDurSecs = options.durationSecs.coerceAtLeast(MIN_BENCH_DURATION_SECS)
        val unreachableSelected = remember(selectedTargets, attachStatus) {
            selectedTargets.filter { it.type == EngineType.ATTACH && attachStatus[it.id] == false }
        }
        val runBlockerMsg = when {
            isRun -> null
            unreachableSelected.isNotEmpty() -> strings.runBlockedAttach
            options.runMode == BenchRunMode.COMPARE && selectedTargets.size < 2 -> strings.runBlockedCompare
            isLabMode && (singleLabEngine == null || !singleLabEngine.supportsConfigLab() || selectedLabFactors.isEmpty()) ->
                strings.runBlockedLab
            else -> null
        }
        val canStart = isRun || runBlockerMsg == null
        val ctaText = when {
            isRun -> strings.stopBtn
            isLabMode -> {
                val nRuns = selectedLabFactors.size + 1
                strings.labStartBtn(nRuns, strings.formatDurationLabel(safeDurSecs * nRuns))
            }
            selectedTargets.size > 1 || options.durationSecs >= 60 -> {
                strings.runBatchBtn(selectedTargets.size, strings.formatDurationLabel(safeDurSecs * selectedTargets.size))
            }
            else -> strings.runBtn
        }
        val statusLabel = if (isRun) {
            val clock = strings.formatClockMmSs(runnerState.elapsedMs)
            val batchTag = if (runnerState.batchTotal > 1) "[${runnerState.batchIndex}/${runnerState.batchTotal}] " else ""
            val pctTxt = runnerState.progressFraction?.let { " · ${(it * 100).roundToInt()}%" } ?: ""
            "$batchTag$clock$pctTxt"
        } else {
            strings.idlePhase
        }
        val contentCol = if (isRun) Color.White else colors.onAccent

        AnimatedVisibility(
            visible = !isRun && unreachableSelected.isNotEmpty(),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(BenchThemeTokens.ControlShape)
                    .background(colors.warn.copy(alpha = 0.10f))
                    .border(1.dp, colors.warn.copy(alpha = 0.45f), BenchThemeTokens.ControlShape)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                unreachableSelected.forEach { badEng ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${badEng.name} · ${badEng.attachAddr} · ${strings.attachClosedWord}",
                            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.5.sp),
                            color = colors.warn,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        CompactChip(
                            text = strings.removeUnreachableChip,
                            selected = false,
                            accent = colors.warn,
                            colors = colors,
                            onClick = {
                                haptics?.tick()
                                val remaining = options.selectedEngineIds
                                    .filterNot { it == badEng.id }
                                    .ifEmpty { listOf("builtin") }
                                onOptionsChange(
                                    options.copy(
                                        runMode = if (remaining.size > 1) BenchRunMode.COMPARE else BenchRunMode.SINGLE,
                                        selectedEngineIds = remaining,
                                        multiMode = remaining.size > 1
                                    )
                                )
                            }
                        )
                    }
                }
            }
        }

        if (!isRun && runBlockerMsg != null && unreachableSelected.isEmpty()) {
            Text(
                text = runBlockerMsg,
                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 11.sp),
                color = colors.warn,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        PrimaryCapsuleButton(
            text = ctaText,
            accent = ctaAccent,
            colors = colors,
            isAccentPrimary = !isRun,
            enabled = canStart,
            modifier = Modifier
                .fillMaxWidth()
                .staggeredEntrance(2),
            leadingIcon = { iconCol ->
                if (isRun) StopIcon(iconCol) else PlayIcon(iconCol)
            },
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(contentCol.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    if (isRun) {
                        LivePulseDot(contentCol)
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(
                        text = statusLabel,
                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = contentCol,
                        maxLines = 1
                    )
                }
            },
            onClick = {
                if (isRun) {
                    onStopRun()
                } else if (isLabMode && singleLabEngine != null) {
                    onStartConfigLab(singleLabEngine, effectiveLabDomain, selectedLabFactors)
                } else {
                    onStartRun()
                }
            }
        )

        val liveSess = runnerState.liveSession
        AnimatedVisibility(
            visible = isRun && liveSess != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            if (liveSess != null) {
                val ctx = LocalContext.current
                GroupBlock(
                    title = strings.liveProxyActiveTitle,
                    colors = colors
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "${liveSess.host}:${liveSess.port}",
                                style = BenchThemeTokens.MonoStyle.copy(fontSize = 14.sp),
                                fontWeight = FontWeight.Bold,
                                color = colors.accent,
                                maxLines = 1
                            )
                            Text(
                                text = if (liveSess.proto == "socks5") "SOCKS5" else "MTProto",
                                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                                color = colors.textMuted,
                                maxLines = 1
                            )
                        }
                        CompactChip(
                            text = strings.copySummary,
                            selected = false,
                            accent = colors.accent,
                            colors = colors,
                            onClick = {
                                haptics?.tick()
                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("MirrlyProxy", "${liveSess.host}:${liveSess.port}"))
                                Toast.makeText(ctx, strings.copiedWord, Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                    Hairline(colors)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (liveSess.tgLink.isNotEmpty()) {
                            CompactChip(
                                text = strings.openInTelegramBtn,
                                selected = true,
                                accent = colors.slotA,
                                colors = colors,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    haptics?.click()
                                    val launched = runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(liveSess.tgLink))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        ctx.startActivity(intent)
                                    }.isSuccess
                                    if (!launched) {
                                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("MirrlyProxyLink", liveSess.tgLink))
                                        Toast.makeText(ctx, strings.noTelegramClientMsg, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                        CompactChip(
                            text = strings.finishAndReportBtn,
                            selected = true,
                            accent = colors.pass,
                            colors = colors,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptics?.click()
                                onFinishLiveSession()
                            }
                        )
                    }
                    Hairline(colors)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = String.format(
                                Locale.US,
                                "↑%.2f MB  ↓%.2f MB · %.2f Mbps",
                                liveSess.upMb,
                                liveSess.downMb,
                                liveSess.mbps
                            ),
                            style = BenchThemeTokens.MonoStyle.copy(fontSize = 12.sp),
                            color = colors.textPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "%s %d/%d · CPU %.1f%% · %.1f MB · p50 %.0fms",
                                strings.liveConnsLabel,
                                liveSess.activeConns,
                                liveSess.totalConns,
                                liveSess.cpuPct,
                                liveSess.rssMb,
                                liveSess.p50Ms
                            ),
                            style = BenchThemeTokens.MonoSmallStyle,
                            color = colors.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isRun || runnerState.lastError != null || runnerState.logLines.isNotEmpty(),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            GroupBlock(
                title = "",
                colors = colors
            ) {
                if (isRun) {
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
                            val elapsedTxt = strings.formatClockMmSs(runnerState.elapsedMs)
                            val remTxt = if (runnerState.remainingMs > 0L) {
                                " · ${strings.etaLeftPrefix}${strings.formatClockMmSs(runnerState.remainingMs)}"
                            } else {
                                ""
                            }
                            Text(
                                text = "$elapsedTxt$remTxt",
                                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.5.sp),
                                fontWeight = FontWeight.Medium,
                                color = colors.textPrimary,
                                maxLines = 1
                            )
                            val pctVal = ((runnerState.progressFraction ?: 0f) * 100).roundToInt()
                            val batchTxt = if (runnerState.batchTotal > 1) {
                                "[${runnerState.batchIndex}/${runnerState.batchTotal}] "
                            } else {
                                ""
                            }
                            Text(
                                text = "$batchTxt$pctVal%",
                                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.5.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = colors.pass,
                                maxLines = 1
                            )
                        }
                        RunProgressBar(progress = runnerState.progressFraction, colors = colors)
                    }
                }
                if (runnerState.lastError != null) {
                    if (isRun) Hairline(colors)
                    Text(
                        text = runnerState.lastError,
                        style = BenchThemeTokens.MonoSmallStyle,
                        color = colors.fail,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                if (isRun || runnerState.logLines.isNotEmpty()) {
                    if (isRun || runnerState.lastError != null) Hairline(colors)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        if (runnerState.phaseText.isNotEmpty()) {
                            Text(
                                text = runnerState.phaseText,
                                style = BenchThemeTokens.MonoSmallStyle,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.pass,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        runnerState.logLines.takeLast(6).forEach { line ->
                            Text(
                                text = line,
                                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 9.5.sp, lineHeight = 13.5.sp),
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(86.dp))
    }
}

@Composable
private fun LivePulseDot(color: Color) {
    val inf = rememberInfiniteTransition(label = "pulse")
    val alpha by inf.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "pulseAlpha"
    )
    Box(
        modifier = Modifier
            .size(7.dp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
private fun RunProgressBar(progress: Float?, colors: BenchColors) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(CircleShape)
            .background(colors.surfaceSubtle)
    ) {
        if (progress != null) {
            val animFrac by animateFloatAsState(
                targetValue = progress.coerceIn(0.03f, 1f),
                animationSpec = tween(260, easing = BenchThemeTokens.SmoothEaseOut),
                label = "runProg"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(animFrac)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(colors.pass)
            )
        } else {
            val inf = rememberInfiniteTransition(label = "indet")
            val pos by inf.animateFloat(
                initialValue = 0f,
                targetValue = 0.70f,
                animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
                label = "indetPos"
            )
            Box(
                modifier = Modifier
                    .offset(x = maxWidth * pos)
                    .fillMaxWidth(0.30f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(colors.pass)
            )
        }
    }
}

@Composable
private fun SlotSelectorRow(
    dotColor: Color,
    label: String,
    engine: EngineProfile?,
    attachReady: Boolean? = null,
    expanded: Boolean,
    enabled: Boolean = true,
    strings: BenchStrings,
    colors: BenchColors,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        ) {
            SlotDot(dotColor)
            Spacer(Modifier.width(8.dp))
            Text(label, style = BenchThemeTokens.LabelStyle, color = colors.textSecondary, maxLines = 1)
            Spacer(Modifier.width(8.dp))
            Text(
                text = engine?.name ?: "-",
                style = BenchThemeTokens.MonoStyle,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (attachReady != null) {
                StatusPillBadge(
                    text = if (attachReady) strings.attachReadyWord else strings.attachClosedWord,
                    color = if (attachReady) colors.pass else colors.warn,
                    colors = colors,
                    modifier = Modifier.widthIn(max = 132.dp)
                )
            } else if (engine != null) {
                StatusPillBadge(
                    text = strings.engineTypeLabel(engine.type),
                    color = dotColor,
                    colors = colors,
                    modifier = Modifier.widthIn(max = 132.dp)
                )
            }
            ChevronIcon(expanded = expanded, color = colors.textMuted)
        }
    }
}

@Composable
private fun InlineEnginePicker(
    engines: List<EngineProfile>,
    selectedId: String,
    attachStatus: Map<String, Boolean>,
    labOnly: Boolean,
    accent: Color,
    strings: BenchStrings,
    colors: BenchColors,
    onPick: (EngineProfile) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        engines.forEach { eng ->
            Hairline(colors)
            val isSel = eng.id == selectedId
            val isAllowed = if (labOnly) eng.supportsConfigLab() else eng.type.isRunnable
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .alpha(if (isAllowed) 1f else 0.45f)
                    .background(if (isSel) accent.copy(alpha = if (colors.isDark) 0.12f else 0.08f) else Color.Transparent)
                    .clickable(enabled = isAllowed) { onPick(eng) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(16.dp)
                            .clip(CircleShape)
                            .background(if (isSel) accent else Color.Transparent)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = eng.name,
                        style = BenchThemeTokens.LabelStyle,
                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (!isAllowed) colors.textMuted else if (isSel) colors.textPrimary else colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val isAttachUp = if (eng.type == EngineType.ATTACH) attachStatus[eng.id] else null
                Text(
                    text = when {
                        isAttachUp != null -> if (isAttachUp) strings.attachReadyWord else strings.attachClosedWord
                        isAllowed -> "${strings.engineTypeLabel(eng.type)} · ${eng.abi}"
                        labOnly -> strings.engineTypeLabel(eng.type)
                        else -> strings.jniAttachOnlyTag
                    },
                    style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = when {
                        isAttachUp == true -> colors.pass
                        isAttachUp == false -> colors.warn
                        isSel -> accent
                        else -> colors.textMuted
                    },
                    modifier = Modifier.widthIn(max = 152.dp)
                )
            }
        }
    }
}

private fun probeAttachPortOpen(addrRaw: String): Boolean {
    val parts = addrRaw.trim().split(':')
    val host = parts.getOrNull(0)?.ifBlank { "127.0.0.1" } ?: return false
    val port = parts.getOrNull(1)?.toIntOrNull() ?: return false
    return runCatching {
        Socket().use { s -> s.connect(InetSocketAddress(host, port), 350) }
        true
    }.getOrDefault(false)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TuningChipsRow(
    label: String,
    options: List<Int>,
    selected: Int,
    suffix: String,
    colors: BenchColors,
    zeroLabel: String? = null,
    enabled: Boolean = true,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = BenchThemeTokens.LabelStyle,
            color = colors.textSecondary,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            options.forEach { v ->
                val txt = if (v == 0 && zeroLabel != null) zeroLabel else "$v$suffix"
                CompactChip(
                    text = txt,
                    selected = selected == v,
                    accent = colors.accent,
                    colors = colors,
                    onClick = { if (enabled) onSelect(v) }
                )
            }
        }
    }
}

@Composable
internal fun CompactSwitchRow(
    label: String,
    checked: Boolean,
    colors: BenchColors,
    horizontalPadding: Dp = 12.dp,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = BenchThemeTokens.LabelStyle,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        CompactToggle(
            checked = checked,
            accent = colors.accent,
            colors = colors,
            onCheckedChange = { if (enabled) onCheckedChange(it) }
        )
    }
}

@Composable
private fun CompactFieldRow(
    label: String,
    value: String,
    placeholder: String,
    colors: BenchColors,
    onValueChange: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(label, style = BenchThemeTokens.LabelStyle, color = colors.textSecondary)
        CompactInputBox(value, placeholder, colors, onValueChange)
    }
}

@Composable
fun CompactInputBox(
    value: String,
    placeholder: String,
    colors: BenchColors,
    onValueChange: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(BenchThemeTokens.InputShape)
            .background(colors.surfaceSubtle)
            .border(1.dp, colors.border, BenchThemeTokens.InputShape)
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        if (value.isEmpty()) {
            Text(placeholder, style = BenchThemeTokens.MonoSmallStyle, color = colors.textMuted)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = BenchThemeTokens.MonoSmallStyle.copy(color = colors.textPrimary),
            cursorBrush = SolidColor(colors.accent),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
