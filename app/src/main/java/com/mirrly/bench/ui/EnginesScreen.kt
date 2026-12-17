package com.mirrly.bench.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirrly.bench.ObserveScrollDirection
import com.mirrly.bench.core.ApkExtractedEntry
import com.mirrly.bench.core.BenchStrings
import com.mirrly.bench.core.DuplicateCluster
import com.mirrly.bench.core.EngineKnobSchema
import com.mirrly.bench.core.EngineProfile
import com.mirrly.bench.core.EngineStore
import com.mirrly.bench.core.EngineType
import com.mirrly.bench.core.InstalledAppCandidate
import com.mirrly.bench.core.LineageAuditResult
import com.mirrly.bench.core.StagedApkResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EnginesScreen(
    strings: BenchStrings,
    colors: BenchColors,
    engines: List<EngineProfile>,
    selectedEngineIds: List<String>,
    statusMessage: String?,
    stagedApk: StagedApkResult?,
    installedApps: List<InstalledAppCandidate>?,
    scanningApps: Boolean,
    lineageAudit: LineageAuditResult?,
    auditingLineage: Boolean,
    onScrollHideTop: (Boolean) -> Unit,
    onDismissStatus: () -> Unit,
    onImportBinary: () -> Unit,
    onImportApk: () -> Unit,
    onImportInstalledAppsClick: () -> Unit,
    onAuditDuplicatesClick: () -> Unit,
    onDismissLineageAudit: () -> Unit,
    onPickInstalledApp: (InstalledAppCandidate) -> Unit,
    onDismissInstalledApps: () -> Unit,
    onCommitStagedApk: (StagedApkResult, Set<String>) -> Unit,
    onExportStagedApk: (StagedApkResult, Set<String>) -> Unit,
    onExportEngine: (EngineProfile) -> Unit,
    onDismissStagedApk: (StagedApkResult) -> Unit,
    onAddAttach: (name: String, addr: String, proc: String) -> Unit,
    onToggleEngineSelection: (String) -> Unit,
    onGoToBench: () -> Unit,
    onUpdateCliTemplate: (String, String) -> Unit,
    onProbeEngine: (EngineProfile) -> Pair<Boolean, String>,
    onDeleteEngine: (String) -> Unit,
    focusEngineId: String? = null,
    onConsumeFocusEngine: () -> Unit = {},
    onUpdateEngineSettings: (String, Map<String, String>, String?) -> Unit = { _, _, _ -> },
    onInspectEngineSettings: (EngineProfile) -> Triple<Boolean, List<EngineKnobSchema>, Map<String, String>> = {
        Triple(false, emptyList(), emptyMap())
    }
) {
    val haptics = LocalBenchHaptics.current
    val context = LocalContext.current
    val uiScope = rememberCoroutineScope()
    var expandedHint by remember { mutableStateOf<String?>(null) }
    var expandedId by remember { mutableStateOf<String?>(null) }
    var armedDeleteId by remember { mutableStateOf<String?>(null) }
    var showAttachForm by remember { mutableStateOf(false) }
    var attachName by remember { mutableStateOf("External Proxy") }
    var attachAddr by remember { mutableStateOf("127.0.0.1:10808") }
    var attachProc by remember { mutableStateOf("") }
    var copiedShaId by remember { mutableStateOf<String?>(null) }
    var probeOutputs by remember { mutableStateOf<Map<String, Pair<Boolean, String>>>(emptyMap()) }
    var inspectedCurrents by remember { mutableStateOf<Map<String, Map<String, String>>>(emptyMap()) }
    var inspectMessages by remember { mutableStateOf<Map<String, Pair<Boolean, String>>>(emptyMap()) }
    var proxyOnlyApps by remember { mutableStateOf(true) }

    LaunchedEffect(focusEngineId) {
        if (!focusEngineId.isNullOrBlank()) {
            expandedId = focusEngineId
            onConsumeFocusEngine()
        }
    }

    val scrollState = rememberScrollState()
    ObserveScrollDirection(scrollState, onScrollHideTop)

    LaunchedEffect(copiedShaId) {
        if (copiedShaId != null) {
            delay(1800)
            copiedShaId = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .fadingEdges(scrollState, maxTopFadeHeight = 20.dp, maxBottomFadeHeight = 56.dp)
            .verticalScroll(scrollState)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .staggeredEntrance(0),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SecondaryActionPill(
                    text = strings.importSoElf,
                    iconTint = colors.slotA,
                    colors = colors,
                    modifier = Modifier.weight(1f),
                    icon = { PlusIcon(it) },
                    onClick = onImportBinary
                )
                SecondaryActionPill(
                    text = strings.importApk,
                    iconTint = colors.pass,
                    colors = colors,
                    modifier = Modifier.weight(1f),
                    icon = { PackageIcon(it) },
                    onClick = onImportApk
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SecondaryActionPill(
                    text = strings.importInstalledApp,
                    iconTint = colors.pass,
                    colors = colors,
                    active = installedApps != null || scanningApps,
                    modifier = Modifier.weight(1f),
                    icon = { SpeedIcon(it) },
                    onClick = {
                        if (installedApps != null) onDismissInstalledApps() else onImportInstalledAppsClick()
                    }
                )
                SecondaryActionPill(
                    text = strings.duplicatesAuditBtn,
                    iconTint = colors.warn,
                    colors = colors,
                    active = lineageAudit != null || auditingLineage,
                    modifier = Modifier.weight(1f),
                    icon = { PackageIcon(it) },
                    onClick = {
                        if (lineageAudit != null) onDismissLineageAudit() else onAuditDuplicatesClick()
                    }
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SecondaryActionPill(
                    text = strings.addAttach,
                    iconTint = colors.slotB,
                    colors = colors,
                    active = showAttachForm,
                    modifier = Modifier.fillMaxWidth(),
                    icon = { LinkIcon(it) },
                    onClick = { showAttachForm = !showAttachForm }
                )
            }
        }

        AnimatedVisibility(
            visible = stagedApk != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            stagedApk?.let { staged ->
                ApkExtractionPickerCard(
                    staged = staged,
                    strings = strings,
                    colors = colors,
                    onImport = { chosen -> onCommitStagedApk(staged, chosen) },
                    onExportToDownloads = { chosen -> onExportStagedApk(staged, chosen) },
                    onCancel = { onDismissStagedApk(staged) }
                )
            }
        }

        AnimatedVisibility(
            visible = auditingLineage || lineageAudit != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            LineageAuditCard(
                audit = lineageAudit,
                auditing = auditingLineage,
                strings = strings,
                colors = colors,
                onClose = onDismissLineageAudit
            )
        }

        AnimatedVisibility(
            visible = scanningApps || installedApps != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            InstalledAppsPickerCard(
                apps = installedApps,
                scanning = scanningApps,
                proxyOnly = proxyOnlyApps,
                strings = strings,
                colors = colors,
                onToggleProxyOnly = { proxyOnlyApps = it },
                onPickApp = onPickInstalledApp,
                onClose = onDismissInstalledApps
            )
        }

        AnimatedVisibility(
            visible = !statusMessage.isNullOrBlank(),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(BenchThemeTokens.ControlShape)
                    .background(colors.pass.copy(alpha = 0.10f))
                    .border(1.dp, colors.pass.copy(alpha = 0.45f), BenchThemeTokens.ControlShape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = statusMessage.orEmpty(),
                    style = BenchThemeTokens.MonoSmallStyle,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .clickable {
                            haptics?.tick()
                            onDismissStatus()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    CloseIcon(colors.textSecondary)
                }
            }
        }

        AnimatedVisibility(
            visible = showAttachForm,
            enter = expandVertically(tween(220, easing = BenchThemeTokens.SmoothEaseOut)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(120))
        ) {
            GroupBlock(
                title = strings.attachTitle,
                colors = colors,
                hintKey = "attach",
                expandedHintKey = expandedHint,
                hintText = strings.hintText("attach"),
                onToggleHint = { expandedHint = if (expandedHint == it) null else it }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LabeledInput(strings.attachNameLabel, attachName, "External Proxy", colors) { attachName = it }
                    LabeledInput(strings.attachAddrLabel, attachAddr, "127.0.0.1:10808", colors) { attachAddr = it }
                    LabeledInput(strings.attachProcLabel, attachProc, "com.example.proxy", colors) { attachProc = it }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PrimaryCapsuleButton(
                            text = strings.addWord,
                            accent = colors.accent,
                            colors = colors,
                            isAccentPrimary = true,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (attachAddr.contains(':')) {
                                    onAddAttach(attachName, attachAddr, attachProc)
                                    showAttachForm = false
                                }
                            }
                        )
                        SecondaryActionPill(
                            text = strings.cancelWord,
                            iconTint = colors.textSecondary,
                            colors = colors,
                            modifier = Modifier.weight(1f).height(44.dp),
                            icon = { CloseIcon(it) },
                            onClick = { showAttachForm = false }
                        )
                    }
                }
            }
        }

        GroupBlock(
            title = strings.enginesHeader,
            colors = colors,
            modifier = Modifier.staggeredEntrance(1),
            hintKey = "engines",
            expandedHintKey = expandedHint,
            hintText = strings.hintText("engines"),
            onToggleHint = { expandedHint = if (expandedHint == it) null else it },
            trailing = {
                CompactChip(
                    text = "${strings.goToBenchCount(selectedEngineIds.size)} →",
                    selected = selectedEngineIds.isNotEmpty(),
                    accent = colors.accent,
                    colors = colors,
                    onClick = onGoToBench
                )
            }
        ) {
            if (engines.isEmpty()) {
                Text(
                    text = strings.noEngines,
                    style = BenchThemeTokens.LabelStyle,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(14.dp)
                )
            } else {
                engines.forEachIndexed { idx, eng ->
                    if (idx > 0) Hairline(colors)
                    val isExp = expandedId == eng.id
                    val selPos = selectedEngineIds.indexOf(eng.id)
                    val isSelected = selPos >= 0
                    val slotTint = if (isSelected) colors.slotColors[selPos.coerceIn(0, 4)] else colors.accent
                    val armed = armedDeleteId == eng.id
                    val typeColor = when (eng.type) {
                        EngineType.BUILTIN, EngineType.MIRRLY_INTERNAL -> colors.accent
                        EngineType.MIRRLY_CFFI, EngineType.EXTERNAL_CFFI -> colors.slotA
                        EngineType.CLI_ELF -> colors.pass
                        EngineType.JNI_ONLY -> colors.warn
                        EngineType.ATTACH -> colors.slotB
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable {
                                    haptics?.tick()
                                    armedDeleteId = null
                                    expandedId = if (isExp) null else eng.id
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = eng.name,
                                        style = BenchThemeTokens.LabelStyle,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    ChevronIcon(expanded = isExp, color = colors.textMuted, sizeDp = 12.dp)
                                }
                                FlowRow(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatusPillBadge(text = strings.engineTypeLabel(eng.type), color = typeColor, colors = colors)
                                    if (eng.isMirrlyAppVerified) {
                                        StatusPillBadge(text = strings.mirrlyDevBadge, color = colors.pass, colors = colors)
                                    } else if (eng.isMirrlyFriend) {
                                        StatusPillBadge(text = strings.mirrlyFriendBadge, color = colors.slotA, colors = colors)
                                    } else if (eng.originAuthor.isNotBlank()) {
                                        val isAlien = eng.originAuthor == "MirrlyDev" && eng.packageHint.isNotBlank()
                                        StatusPillBadge(
                                            text = if (isAlien) strings.foreignOriginBadge else eng.originAuthor,
                                            color = if (isAlien) colors.fail else colors.slotB,
                                            colors = colors
                                        )
                                    }
                                    val metaTxt = buildString {
                                        append(eng.abi)
                                        if (eng.sizeBytes > 0) append(" · ").append(eng.sizeBytes / 1024).append(" KB")
                                        if (eng.sha256.isNotEmpty()) append(" · ").append(eng.sha256.take(8))
                                    }
                                    Text(
                                        text = metaTxt,
                                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                                        color = colors.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (eng.type.isRunnable) {
                                    CompactChip(
                                        text = if (isSelected) "#${selPos + 1}" else "+",
                                        selected = isSelected,
                                        accent = slotTint,
                                        colors = colors,
                                        onClick = { onToggleEngineSelection(eng.id) }
                                    )
                                } else {
                                    CompactChip(
                                        text = "Attach",
                                        selected = false,
                                        accent = colors.slotB,
                                        colors = colors,
                                        onClick = {
                                            attachName = eng.name.substringBefore(" ·").ifBlank { eng.name }
                                            attachProc = eng.packageHint
                                            showAttachForm = true
                                        }
                                    )
                                }
                                if (eng.type != EngineType.BUILTIN) {
                                    if (armed) {
                                        CompactChip(
                                            text = strings.deleteConfirmWord,
                                            selected = true,
                                            accent = colors.fail,
                                            colors = colors,
                                            onClick = {
                                                haptics?.heavyClick()
                                                onDeleteEngine(eng.id)
                                                armedDeleteId = null
                                            }
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(colors.surfaceElevated)
                                                .border(1.dp, colors.cardBorder, CircleShape)
                                                .pressScale {
                                                    haptics?.tick()
                                                    armedDeleteId = eng.id
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            TrashIcon(colors.textSecondary)
                                        }
                                    }
                                } else {
                                    Spacer(Modifier.width(28.dp))
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = isExp,
                            enter = expandVertically(tween(220, easing = BenchThemeTokens.SmoothEaseOut)) + fadeIn(tween(180)),
                            exit = shrinkVertically(tween(180)) + fadeOut(tween(120))
                        ) {
                            var tplDraft by remember(eng.id, eng.cliTemplate) { mutableStateOf(eng.cliTemplate) }
                            val expBg = if (colors.isDark) androidx.compose.ui.graphics.Color(0xFF070707) else colors.surfaceSubtle
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(expBg)
                                    .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (eng.sha256.isNotEmpty()) {
                                    val isCopied = copiedShaId == eng.id
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                haptics?.tick()
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("SHA-256", eng.sha256))
                                                copiedShaId = eng.id
                                            }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "SHA-256: ${eng.sha256}",
                                            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 6.dp)
                                        )
                                        if (isCopied) {
                                            CheckIcon(colors.pass, sizeDp = 12.dp)
                                        } else {
                                            CopyIcon(colors.textMuted, sizeDp = 12.dp)
                                        }
                                    }
                                }
                                if (eng.sourceInfo.isNotEmpty()) {
                                    Text(
                                        text = "Файл: ${com.mirrly.bench.core.BenchSanitizer.sanitizeArtifactPath(eng.sourceInfo)}",
                                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                                        color = colors.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (eng.cffiExports.isNotEmpty()) {
                                    Text(
                                        text = "${strings.exportsWord} · ${eng.cffiExports.size}",
                                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                                        color = colors.textSecondary
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        eng.cffiExports.forEach { fnName ->
                                            StatusPillBadge(text = fnName, color = colors.pass, colors = colors)
                                        }
                                    }
                                }
                                if ((eng.detectedFamily.isNotBlank() && eng.originProject.isBlank()) || eng.isMirrlyAppVerified || eng.isMirrlyFriend) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (eng.detectedFamily.isNotBlank() && eng.originProject.isBlank()) {
                                            StatusPillBadge(text = eng.detectedFamily, color = colors.slotA, colors = colors)
                                        }
                                        if (eng.isMirrlyAppVerified) {
                                            StatusPillBadge(text = strings.mirrlyDevBadge, color = colors.pass, colors = colors)
                                        } else if (eng.isMirrlyFriend) {
                                            StatusPillBadge(text = strings.mirrlyFriendBadge, color = colors.slotA, colors = colors)
                                        }
                                    }
                                }
                                if (eng.originAuthor.isNotBlank() || eng.upstreamHeritage.isNotBlank() || eng.compilerInfo.isNotBlank()) {
                                    val provLine = buildString {
                                        if (eng.originAuthor.isNotBlank()) {
                                            append("${strings.provenanceAuthorLabel}: ${eng.originAuthor}")
                                            if (eng.originProject.isNotBlank()) append(" · ${eng.originProject}")
                                            if (eng.originVersion.isNotBlank()) append(" v${eng.originVersion}")
                                        }
                                    }
                                    if (provLine.isNotBlank()) {
                                        Text(
                                            text = provLine,
                                            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                                            color = colors.textPrimary
                                        )
                                    }
                                    val metaLine = buildString {
                                        if (eng.upstreamHeritage.isNotBlank()) append("${strings.provenanceUpstreamLabel}: ${eng.upstreamHeritage}")
                                        if (eng.compilerInfo.isNotBlank()) {
                                            if (isNotEmpty()) append(" · ")
                                            append("${strings.provenanceCompilerLabel}: ${eng.compilerInfo}")
                                        }
                                    }
                                    if (metaLine.isNotBlank()) {
                                        Text(
                                            text = metaLine,
                                            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                                if (eng.type != EngineType.ATTACH && eng.filePath.isNotBlank()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        CompactChip(
                                            text = strings.exportDownloadsBtn,
                                            selected = false,
                                            accent = colors.pass,
                                            colors = colors,
                                            onClick = { onExportEngine(eng) }
                                        )
                                        if (eng.type == EngineType.JNI_ONLY) {
                                            CompactChip(
                                                text = strings.attachFromJniBtn,
                                                selected = true,
                                                accent = colors.slotB,
                                                colors = colors,
                                                onClick = {
                                                    attachName = eng.name.substringBefore(" ·").ifBlank { eng.name }
                                                    attachProc = eng.packageHint
                                                    showAttachForm = true
                                                }
                                            )
                                        }
                                    }
                                }
                                if (eng.type == EngineType.CLI_ELF) {
                                    Text(strings.cliTemplateLabel, style = BenchThemeTokens.LabelStyle, color = colors.textSecondary)
                                    CompactInputBox(tplDraft, "{path} --host {host} --port {port}", colors) {
                                        tplDraft = it
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        EngineStore.CLI_PRESETS.forEach { (pName, pTpl) ->
                                            CompactChip(
                                                text = pName,
                                                selected = tplDraft == pTpl,
                                                accent = colors.slotB,
                                                colors = colors,
                                                onClick = {
                                                    tplDraft = pTpl
                                                    onUpdateCliTemplate(eng.id, pTpl)
                                                }
                                            )
                                        }
                                        CompactChip(
                                            text = strings.probeBtn,
                                            selected = false,
                                            accent = colors.slotA,
                                            colors = colors,
                                            onClick = {
                                                uiScope.launch {
                                                    val res = withContext(Dispatchers.IO) { onProbeEngine(eng) }
                                                    probeOutputs = probeOutputs + (eng.id to res)
                                                }
                                            }
                                        )
                                        CompactChip(
                                            text = strings.saveWord,
                                            selected = true,
                                            accent = colors.accent,
                                            colors = colors,
                                            onClick = { onUpdateCliTemplate(eng.id, tplDraft) }
                                        )
                                    }
                                    var extraDraft by remember(eng.id, eng.extraCliArgs) { mutableStateOf(eng.extraCliArgs) }
                                    Text(strings.extraCliFlagsLabel, style = BenchThemeTokens.LabelStyle, color = colors.textSecondary)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            CompactInputBox(extraDraft, "--workers 2 -q", colors) {
                                                extraDraft = it
                                            }
                                        }
                                        CompactChip(
                                            text = strings.saveWord,
                                            selected = extraDraft.trim() != eng.extraCliArgs.trim(),
                                            accent = colors.accent,
                                            colors = colors,
                                            onClick = { onUpdateEngineSettings(eng.id, eng.settingsOverrides, extraDraft.trim()) }
                                        )
                                    }
                                    if (eng.discoveredCliFlags.isNotEmpty()) {
                                        Text(strings.discoveredCliFlagsLabel, style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp), color = colors.textSecondary)
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            eng.discoveredCliFlags.take(16).forEach { flagSpec ->
                                                val token = flagSpec.flag.ifBlank { flagSpec.shortFlag }
                                                val isActive = extraDraft.split(Regex("\\s+")).any { it == token }
                                                CompactChip(
                                                    text = if (flagSpec.takesValue) "$token =" else token,
                                                    selected = isActive,
                                                    accent = colors.slotB,
                                                    colors = colors,
                                                    onClick = {
                                                        val next = if (isActive) {
                                                            extraDraft.split(Regex("\\s+"))
                                                                .filter { it.isNotBlank() && it != token }
                                                                .joinToString(" ")
                                                        } else {
                                                            val suffix = if (flagSpec.takesValue) "$token " else token
                                                            if (extraDraft.isBlank()) suffix else "${extraDraft.trim()} $suffix"
                                                        }
                                                        extraDraft = next
                                                        onUpdateEngineSettings(eng.id, eng.settingsOverrides, next.trim())
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    probeOutputs[eng.id]?.let { (ok, msg) ->
                                        Text(
                                            text = msg,
                                            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                                            color = if (ok) colors.pass else colors.fail,
                                            maxLines = 8,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (eng.type == EngineType.ATTACH) {
                                    Text(
                                        text = "attach:${eng.attachAddr} · ${eng.attachTarget.ifBlank { strings.networkOnlyWord }}",
                                        style = BenchThemeTokens.MonoSmallStyle,
                                        color = colors.slotB
                                    )
                                    Text(
                                        text = strings.attachExternalManagedNote,
                                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                                        color = colors.textMuted
                                    )
                                }
                                if (eng.type != EngineType.CLI_ELF && eng.type != EngineType.ATTACH && eng.type != EngineType.JNI_ONLY) {
                                    Hairline(colors, inset = false)
                                    EngineSettingsPanel(
                                        eng = eng,
                                        inspectedCurrent = inspectedCurrents[eng.id].orEmpty(),
                                        inspectStatus = inspectMessages[eng.id],
                                        strings = strings,
                                        colors = colors,
                                        onInspectSo = {
                                            uiScope.launch {
                                                val res = withContext(Dispatchers.IO) { onInspectEngineSettings(eng) }
                                                if (res.first && res.third.isNotEmpty()) {
                                                    inspectedCurrents = inspectedCurrents + (eng.id to res.third)
                                                    inspectMessages = inspectMessages + (eng.id to (true to strings.inspectLoadedMsg(res.third.size)))
                                                } else {
                                                    inspectMessages = inspectMessages + (eng.id to (false to strings.inspectUnavailableMsg))
                                                }
                                            }
                                        },
                                        onUpdateOverrides = { nextOv ->
                                            onUpdateEngineSettings(eng.id, nextOv, null)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(86.dp))
    }
}

@Composable
private fun LabeledInput(
    label: String,
    value: String,
    placeholder: String,
    colors: BenchColors,
    onValueChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = BenchThemeTokens.MonoSmallStyle, color = colors.textSecondary)
        CompactInputBox(value, placeholder, colors, onValueChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ApkExtractionPickerCard(
    staged: StagedApkResult,
    strings: BenchStrings,
    colors: BenchColors,
    onImport: (Set<String>) -> Unit,
    onExportToDownloads: (Set<String>) -> Unit,
    onCancel: () -> Unit
) {
    val selected = remember(staged) {
        val init = staged.entries.filter { it.isRecommended }.map { it.archiveEntry }.toMutableList()
        if (init.isEmpty()) staged.entries.firstOrNull()?.let { init.add(it.archiveEntry) }
        mutableStateOf(init.toSet())
    }
    GroupBlock(
        title = "${strings.apkPickerTitle}: ${staged.sourceLabel}",
        colors = colors,
        trailing = {
            CompactChip(strings.cancelWord, false, colors.textSecondary, colors, onClick = onCancel)
        }
    ) {
        staged.entries.forEachIndexed { idx, entry ->
            if (idx > 0) Hairline(colors)
            val isChecked = entry.archiveEntry in selected.value
            val insp = entry.inspection
            val tint = if (insp.runnable) colors.pass else colors.warn
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val cur = selected.value.toMutableSet()
                        if (isChecked) cur.remove(entry.archiveEntry) else cur.add(entry.archiveEntry)
                        selected.value = cur
                    }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(if (isChecked) colors.accent else colors.surfaceElevated)
                        .border(1.dp, if (isChecked) colors.accent else colors.cardBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (isChecked) CheckIcon(colors.onAccent, sizeDp = 12.dp)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = entry.archiveEntry.substringAfterLast('/'),
                        style = BenchThemeTokens.LabelStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StatusPillBadge(insp.engineKind, tint, colors)
                        if (insp.originAuthor.isNotBlank()) {
                            StatusPillBadge(
                                text = insp.originAuthor,
                                color = if (insp.originAuthor == "MirrlyDev") colors.pass else colors.slotB,
                                colors = colors
                            )
                        }
                        if (insp.detectedFamily.isNotBlank()) {
                            StatusPillBadge(insp.detectedFamily, colors.slotA, colors)
                        }
                        Text(
                            text = "${insp.elfArch} · ${insp.sizeBytes / 1024} KB",
                            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                            color = colors.textMuted
                        )
                    }
                    if (insp.originProject.isNotBlank() || insp.upstreamHeritage.isNotBlank() || insp.compilerInfo.isNotBlank()) {
                        val originDetail = buildString {
                            if (insp.originProject.isNotBlank()) {
                                append(insp.originProject)
                                if (insp.originVersion.isNotBlank()) append(" v${insp.originVersion}")
                            }
                            if (insp.upstreamHeritage.isNotBlank()) {
                                if (isNotEmpty()) append(" · ")
                                append("${strings.provenanceUpstreamLabel}: ${insp.upstreamHeritage}")
                            }
                            if (insp.compilerInfo.isNotBlank()) {
                                if (isNotEmpty()) append(" · ")
                                append(insp.compilerInfo)
                            }
                        }
                        Text(
                            text = originDetail,
                            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                            color = colors.textSecondary
                        )
                    }
                    if (insp.hint.isNotBlank()) {
                        Text(
                            text = insp.hint,
                            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }
        Hairline(colors)
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val canAct = selected.value.isNotEmpty()
            SecondaryActionPill(
                text = "${strings.exportDownloadsBtn} (${selected.value.size})",
                iconTint = if (canAct) colors.pass else colors.textMuted,
                colors = colors,
                active = canAct,
                modifier = Modifier.weight(1f),
                icon = { PackageIcon(it) },
                onClick = { if (canAct) onExportToDownloads(selected.value) }
            )
            PrimaryCapsuleButton(
                text = "${strings.importSelectedBtn} (${selected.value.size})",
                accent = if (canAct) colors.accent else colors.textMuted,
                colors = colors,
                isAccentPrimary = canAct,
                modifier = Modifier.weight(1f),
                onClick = { if (canAct) onImport(selected.value) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LineageAuditCard(
    audit: LineageAuditResult?,
    auditing: Boolean,
    strings: BenchStrings,
    colors: BenchColors,
    onClose: () -> Unit
) {
    GroupBlock(
        title = strings.auditTitle,
        colors = colors,
        trailing = {
            CompactChip(strings.cancelWord, false, colors.textSecondary, colors, onClick = onClose)
        }
    ) {
        if (auditing || audit == null) {
            Text(
                text = strings.auditingText,
                style = BenchThemeTokens.LabelStyle,
                color = colors.textSecondary,
                modifier = Modifier.padding(12.dp)
            )
            return@GroupBlock
        }

        Text(
            text = strings.auditSummaryText(
                audit.scannedAppsCount,
                audit.scannedBinariesCount,
                audit.exactDuplicateClusters.size,
                audit.sharedCoreClusters.size
            ),
            style = BenchThemeTokens.MonoSmallStyle,
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        )

        if (audit.mirrlyDevPackages.isNotEmpty()) {
            Hairline(colors)
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(strings.mirrlyVerifiedTitle, style = BenchThemeTokens.LabelStyle, color = colors.pass)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    audit.mirrlyDevPackages.forEach { pkgLabel ->
                        StatusPillBadge(pkgLabel, colors.pass, colors)
                    }
                }
            }
        }

        if (audit.mirrlyFriendPackages.isNotEmpty()) {
            Hairline(colors)
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(strings.mirrlyFriendsTitle, style = BenchThemeTokens.LabelStyle, color = colors.slotA)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    audit.mirrlyFriendPackages.forEach { pkgLabel ->
                        StatusPillBadge(pkgLabel, colors.slotA, colors)
                    }
                }
            }
        }

        if (audit.exactDuplicateClusters.isNotEmpty()) {
            Hairline(colors)
            AuditClusterSection(
                header = strings.exactDuplicatesTitle,
                clusters = audit.exactDuplicateClusters,
                accent = colors.warn,
                strings = strings,
                colors = colors
            )
        }

        if (audit.sharedCoreClusters.isNotEmpty()) {
            Hairline(colors)
            AuditClusterSection(
                header = strings.sharedCoreTitle,
                clusters = audit.sharedCoreClusters,
                accent = colors.slotB,
                strings = strings,
                colors = colors
            )
        }

        if (audit.foreignOriginApps.isNotEmpty()) {
            Hairline(colors)
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(strings.foreignAppsTitle, style = BenchThemeTokens.LabelStyle, color = colors.accent)
                audit.foreignOriginApps.forEach { occ ->
                    val isAlienMirrly = occ.originAuthor == "MirrlyDev" && !occ.isMirrlyDev && !occ.isMirrlyFriend
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                            Text(
                                text = "${occ.sourceLabel} (${occ.libraryName})",
                                style = BenchThemeTokens.LabelStyle,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${occ.originAuthor} · ${occ.originProject.ifBlank { occ.packageName }}",
                                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                                color = colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isAlienMirrly) {
                            StatusPillBadge(strings.foreignOriginBadge, colors.fail, colors)
                        } else {
                            StatusPillBadge(occ.originAuthor, colors.slotA, colors)
                        }
                    }
                }
            }
        }

        if (audit.exactDuplicateClusters.isEmpty() && audit.sharedCoreClusters.isEmpty()) {
            Hairline(colors)
            Text(
                text = strings.noDuplicatesMsg,
                style = BenchThemeTokens.MonoSmallStyle,
                color = colors.textMuted,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
private fun AuditClusterSection(
    header: String,
    clusters: List<DuplicateCluster>,
    accent: androidx.compose.ui.graphics.Color,
    strings: BenchStrings,
    colors: BenchColors
) {
    Column(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(header, style = BenchThemeTokens.LabelStyle, color = accent)
        val clusterBg = if (colors.isDark) androidx.compose.ui.graphics.Color(0xFF070707) else colors.surfaceSubtle
        clusters.forEach { cluster ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(clusterBg)
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(10.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = cluster.title,
                        style = BenchThemeTokens.LabelStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                    )
                    StatusPillBadge("${cluster.occurrences.size}x", accent, colors)
                }
                if (cluster.originAuthor.isNotBlank() || cluster.upstreamHeritage.isNotBlank()) {
                    val info = listOf(cluster.originAuthor, cluster.upstreamHeritage)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                    Text(
                        text = "$info · ${cluster.matchKey.take(10)}",
                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                        color = colors.textSecondary
                    )
                }
                cluster.occurrences.forEach { occ ->
                    val tag = when {
                        occ.fromSavedEngines -> " [${strings.libraryTag}]"
                        occ.isMirrlyDev -> " [MirrlyDev]"
                        occ.isMirrlyFriend -> " [${strings.mirrlyFriendBadge}]"
                        else -> ""
                    }
                    Text(
                        text = "• ${occ.sourceLabel}$tag — ${occ.libraryName} (${occ.sha256.take(8)})",
                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun InstalledAppsPickerCard(
    apps: List<InstalledAppCandidate>?,
    scanning: Boolean,
    proxyOnly: Boolean,
    strings: BenchStrings,
    colors: BenchColors,
    onToggleProxyOnly: (Boolean) -> Unit,
    onPickApp: (InstalledAppCandidate) -> Unit,
    onClose: () -> Unit
) {
    GroupBlock(
        title = strings.installedAppsTitle,
        colors = colors,
        trailing = {
            CompactChip(strings.cancelWord, false, colors.textSecondary, colors, onClick = onClose)
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleProxyOnly(!proxyOnly) }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.filterProxyAppsOnly, style = BenchThemeTokens.LabelStyle, color = colors.textSecondary)
            CompactToggle(checked = proxyOnly, accent = colors.accent, colors = colors, onCheckedChange = onToggleProxyOnly)
        }
        Hairline(colors)
        if (scanning || apps == null) {
            Text(
                text = strings.scanningAppsText,
                style = BenchThemeTokens.LabelStyle,
                color = colors.textSecondary,
                modifier = Modifier.padding(12.dp)
            )
        } else {
            val filtered = if (proxyOnly) apps.filter { it.likelyProxy }.ifEmpty { apps.take(15) } else apps.take(40)
            filtered.forEachIndexed { idx, app ->
                if (idx > 0) Hairline(colors)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPickApp(app) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = app.appLabel,
                            style = BenchThemeTokens.LabelStyle,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${app.packageName} · ${app.nativeLibCount} .so",
                            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                            color = colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (app.isMirrlyDev) {
                            StatusPillBadge(strings.mirrlyDevBadge, colors.pass, colors)
                        } else if (app.isMirrlyFriend) {
                            StatusPillBadge(strings.mirrlyFriendBadge, colors.slotA, colors)
                        }
                        if (app.likelyProxy) {
                            StatusPillBadge("PROXY", colors.slotA, colors)
                        }
                    }
                }
            }
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EngineSettingsPanel(
    eng: EngineProfile,
    inspectedCurrent: Map<String, String>,
    inspectStatus: Pair<Boolean, String>?,
    strings: BenchStrings,
    colors: BenchColors,
    onInspectSo: () -> Unit,
    onUpdateOverrides: (Map<String, String>) -> Unit
) {
    val isMirrlyJson = eng.supportsSettingsJson ||
        eng.type == EngineType.BUILTIN ||
        eng.type == EngineType.MIRRLY_INTERNAL
    val merged = inspectedCurrent + eng.settingsOverrides

    fun updateKey(key: String, value: String) {
        onUpdateOverrides(eng.settingsOverrides + (key to value))
    }

    fun boolVal(key: String, default: Boolean): Boolean {
        val raw = merged[key] ?: return default
        return raw.equals("true", ignoreCase = true) || raw == "1"
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.engineSettingsTitle,
                style = BenchThemeTokens.LabelStyle,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (isMirrlyJson) {
                    CompactChip(
                        text = strings.inspectSoBtn,
                        selected = inspectedCurrent.isNotEmpty(),
                        accent = colors.slotA,
                        colors = colors,
                        onClick = onInspectSo
                    )
                }
                if (eng.settingsOverrides.isNotEmpty()) {
                    CompactChip(
                        text = strings.resetSettingsBtn,
                        selected = false,
                        accent = colors.warn,
                        colors = colors,
                        onClick = { onUpdateOverrides(emptyMap()) }
                    )
                }
            }
        }

        if (inspectStatus != null) {
            Text(
                text = inspectStatus.second,
                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                color = if (inspectStatus.first) colors.pass else colors.warn
            )
        }

        if (isMirrlyJson) {
            val apMode = merged["autopilot_mode"]?.toIntOrNull()?.coerceIn(0, 2) ?: 1
            var tuningExpanded by remember(eng.id) { mutableStateOf(false) }
            Text(
                text = strings.autopilotModeLabel,
                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                color = colors.textSecondary
            )
            SegmentedTabs(
                labels = listOf(strings.autopilotOff, strings.autopilotAuto, strings.autopilotRescue),
                selectedIndex = apMode,
                accent = colors.accent,
                colors = colors,
                onSelect = { mode -> updateKey("autopilot_mode", mode.toString()) }
            )

            SettingsChipGroup(
                label = strings.workerThreadsLabel,
                options = listOf("0" to strings.autopilotAuto, "1" to "1", "2" to "2", "4" to "4"),
                selected = merged["worker_threads"] ?: "0",
                accent = colors.slotA,
                colors = colors,
                onSelect = { updateKey("worker_threads", it) }
            )
            SettingsChipGroup(
                label = strings.qosLevelLabel,
                options = listOf("0" to "0", "1" to "1", "2" to "2"),
                selected = merged["battery_qos_level"] ?: merged["effective_qos_level"] ?: "0",
                accent = colors.slotB,
                colors = colors,
                onSelect = { updateKey("battery_qos_level", it) }
            )

            if (apMode == 1) {
                Text(
                    text = strings.autopilotSingleAuthorityHint,
                    style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                    color = colors.textMuted
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { tuningExpanded = !tuningExpanded }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.fineTuningSummary,
                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.5.sp),
                        color = colors.accent
                    )
                    ChevronIcon(expanded = tuningExpanded, color = colors.textMuted, sizeDp = 12.dp)
                }
                AnimatedVisibility(
                    visible = tuningExpanded,
                    enter = expandVertically(tween(200, easing = BenchThemeTokens.SmoothEaseOut)) + fadeIn(tween(150)),
                    exit = shrinkVertically(tween(160)) + fadeOut(tween(100))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        CompactSwitchRow(
                            label = strings.tlsEnabledLabel,
                            checked = boolVal("tls_enabled", false),
                            colors = colors,
                            horizontalPadding = 0.dp,
                            onCheckedChange = { updateKey("tls_enabled", it.toString()) }
                        )
                        CompactSwitchRow(
                            label = strings.tlsSplitLabel,
                            checked = boolVal("tls_client_hello_split", true),
                            colors = colors,
                            horizontalPadding = 0.dp,
                            onCheckedChange = { updateKey("tls_client_hello_split", it.toString()) }
                        )
                        CompactSwitchRow(
                            label = strings.tlsSplitAllLabel,
                            checked = boolVal("tls_split_all_domains", true),
                            colors = colors,
                            horizontalPadding = 0.dp,
                            onCheckedChange = { updateKey("tls_split_all_domains", it.toString()) }
                        )
                        SettingsChipGroup(
                            label = strings.tlsSplitModeLabel,
                            options = listOf(
                                "sni_mid" to "sni",
                                "byte_2" to "2B",
                                "byte_5" to "5B",
                                "multisplit" to "multi"
                            ),
                            selected = merged["tls_split_mode"] ?: "sni_mid",
                            accent = colors.slotB,
                            colors = colors,
                            onSelect = { updateKey("tls_split_mode", it) }
                        )
                        CompactSwitchRow(
                            label = strings.tlsPadLabel,
                            checked = boolVal("tls_record_padding", false),
                            colors = colors,
                            horizontalPadding = 0.dp,
                            onCheckedChange = { updateKey("tls_record_padding", it.toString()) }
                        )
                        CompactSwitchRow(
                            label = strings.wsFallbackLabel,
                            checked = boolVal("ws_http_fallback", true),
                            colors = colors,
                            horizontalPadding = 0.dp,
                            onCheckedChange = { updateKey("ws_http_fallback", it.toString()) }
                        )
                        CompactSwitchRow(
                            label = strings.flowsealDcLabel,
                            checked = boolVal("flowseal_per_dc_enabled", true),
                            colors = colors,
                            horizontalPadding = 0.dp,
                            onCheckedChange = { updateKey("flowseal_per_dc_enabled", it.toString()) }
                        )
                        SettingsChipGroup(
                            label = strings.dohModeLabel,
                            options = listOf(
                                "auto" to "auto",
                                "system_only" to "system",
                                "yandex" to "yandex",
                                "adguard" to "adguard",
                                "cloudflare_clean" to "cf"
                            ),
                            selected = merged["doh_mode"] ?: "auto",
                            accent = colors.accent,
                            colors = colors,
                            onSelect = { updateKey("doh_mode", it) }
                        )
                        SettingsChipGroup(
                            label = strings.ipFamilyLabel,
                            options = listOf(
                                "DUAL_STACK" to "Dual",
                                "IPV4_ONLY" to "v4",
                                "IPV6_FIRST" to "v6+"
                            ),
                            selected = merged["ip_family_preference"] ?: "DUAL_STACK",
                            accent = colors.slotA,
                            colors = colors,
                            onSelect = { updateKey("ip_family_preference", it) }
                        )
                        SettingsChipGroup(
                            label = strings.keepAliveLabel,
                            options = listOf("30" to "30", "45" to "45", "60" to "60", "90" to "90"),
                            selected = merged["websocket_keep_alive_seconds"] ?: "60",
                            accent = colors.slotB,
                            colors = colors,
                            onSelect = { updateKey("websocket_keep_alive_seconds", it) }
                        )
                        SettingsChipGroup(
                            label = strings.poolSizeLabel,
                            options = listOf("1" to "1", "2" to "2", "3" to "3", "4" to "4"),
                            selected = merged["mtproto_pool_size"] ?: "2",
                            accent = colors.slotA,
                            colors = colors,
                            onSelect = { updateKey("mtproto_pool_size", it) }
                        )
                        SettingsChipGroup(
                            label = strings.mediaGatewayLabel,
                            options = listOf("0" to "Auto", "1" to "220", "2" to "Pass"),
                            selected = merged["media_gateway_mode"] ?: "0",
                            accent = colors.slotB,
                            colors = colors,
                            onSelect = { updateKey("media_gateway_mode", it) }
                        )
                    }
                }
            }
        } else {
            val exportsSet = (eng.cffiExports + eng.allSettingsExports).toSet()
            if ("SetTlsEnabled" in exportsSet) {
                CompactSwitchRow(
                    label = "TLS",
                    checked = boolVal("tls_enabled", false),
                    colors = colors,
                    horizontalPadding = 0.dp,
                    onCheckedChange = { updateKey("tls_enabled", it.toString()) }
                )
            }
            if ("SetFlowsealPerDcEnabled" in exportsSet) {
                CompactSwitchRow(
                    label = strings.flowsealDcLabel,
                    checked = boolVal("flowseal_per_dc_enabled", true),
                    colors = colors,
                    horizontalPadding = 0.dp,
                    onCheckedChange = { updateKey("flowseal_per_dc_enabled", it.toString()) }
                )
            }
            if ("SetPoolSize" in exportsSet) {
                SettingsChipGroup(
                    label = strings.poolSizeLabel,
                    options = listOf("1" to "1", "2" to "2", "4" to "4"),
                    selected = merged["mtproto_pool_size"] ?: "2",
                    accent = colors.slotA,
                    colors = colors,
                    onSelect = { updateKey("mtproto_pool_size", it) }
                )
            }
            if ("SetBatteryQoSLevel" in exportsSet) {
                SettingsChipGroup(
                    label = strings.qosLevelLabel,
                    options = listOf("0" to "0", "1" to "1", "2" to "2"),
                    selected = merged["battery_qos_level"] ?: "0",
                    accent = colors.slotB,
                    colors = colors,
                    onSelect = { updateKey("battery_qos_level", it) }
                )
            }
            if (eng.allSettingsExports.isNotEmpty()) {
                var showAllExports by remember(eng.id) { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAllExports = !showAllExports }
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.exportedSettersLabel,
                        style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                        color = colors.textSecondary
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPillBadge(text = "${eng.allSettingsExports.size}", color = colors.slotB, colors = colors)
                        ChevronIcon(expanded = showAllExports, color = colors.textMuted, sizeDp = 11.dp)
                    }
                }
                if (showAllExports) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        eng.allSettingsExports.take(24).forEach { sym ->
                            StatusPillBadge(text = sym, color = colors.textSecondary, colors = colors)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsChipGroup(
    label: String,
    options: List<Pair<String, String>>,
    selected: String,
    accent: androidx.compose.ui.graphics.Color,
    colors: BenchColors,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.5.sp),
            color = colors.textSecondary,
            modifier = Modifier.padding(end = 8.dp)
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { (raw, title) ->
                CompactChip(
                    text = title,
                    selected = selected == raw,
                    accent = accent,
                    colors = colors,
                    onClick = { onSelect(raw) }
                )
            }
        }
    }
}
