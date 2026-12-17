package com.mirrly.bench

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.mirrly.bench.core.ActiveReportBundle
import com.mirrly.bench.core.AppLang
import com.mirrly.bench.core.BenchRunOptions
import com.mirrly.bench.core.BenchStrings
import com.mirrly.bench.core.BenchmarkRunner
import com.mirrly.bench.core.EngineStore
import com.mirrly.bench.core.HardwareSensorReader
import com.mirrly.bench.core.HardwareSnapshot
import com.mirrly.bench.core.InstalledAppCandidate
import com.mirrly.bench.core.LineageAuditResult
import com.mirrly.bench.core.NativeBenchBridge
import com.mirrly.bench.core.ReportHistoryStore
import com.mirrly.bench.core.StagedApkResult
import com.mirrly.bench.core.dedupeNamedReports
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope
import com.mirrly.bench.ui.BatteryIcon
import com.mirrly.bench.ui.BenchColors
import com.mirrly.bench.ui.BenchEmblemGlyph
import com.mirrly.bench.ui.BenchScreen
import com.mirrly.bench.ui.BenchThemeTokens
import com.mirrly.bench.ui.CompactChip
import com.mirrly.bench.ui.CpuIcon
import com.mirrly.bench.ui.EnginesScreen
import com.mirrly.bench.ui.HistoryScreen
import com.mirrly.bench.ui.LocalBenchHaptics
import com.mirrly.bench.ui.MoonIcon
import com.mirrly.bench.ui.NavBenchIcon
import com.mirrly.bench.ui.NavEnginesIcon
import com.mirrly.bench.ui.NavHistoryIcon
import com.mirrly.bench.ui.NavReportIcon
import com.mirrly.bench.ui.ReportScreen
import com.mirrly.bench.ui.SunIcon
import com.mirrly.bench.ui.ThermometerIcon
import com.mirrly.bench.ui.horizontalFadingEdges
import com.mirrly.bench.ui.pressScale
import com.mirrly.bench.ui.rememberAnimatedBenchColors
import com.mirrly.bench.ui.rememberBenchHaptics
import kotlinx.coroutines.delay
import java.util.Locale

private enum class MainTab { BENCH, ENGINES, REPORT, HISTORY }

class MainActivity : ComponentActivity() {
    private lateinit var engineStore: EngineStore
    private lateinit var historyStore: ReportHistoryStore
    private lateinit var runner: BenchmarkRunner

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        engineStore = EngineStore(applicationContext)
        historyStore = ReportHistoryStore(applicationContext)
        runner = BenchmarkRunner.getInstance(applicationContext, historyStore)

        setContent {
            MirrlyBenchApp(engineStore, historyStore, runner)
        }
    }
}

@Composable
private fun MirrlyBenchApp(
    engineStore: EngineStore,
    historyStore: ReportHistoryStore,
    runner: BenchmarkRunner
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptics = rememberBenchHaptics()
    val prefs = remember { context.getSharedPreferences("mirrly_bench_ui", Context.MODE_PRIVATE) }

    var lang by remember {
        mutableStateOf(
            AppLang.fromCode(
                prefs.getString("lang", null)
                    ?: if (Locale.getDefault().language == "ru") "ru" else "en"
            )
        )
    }
    var amoledMode by remember { mutableStateOf(prefs.getBoolean("amoled", false)) }
    var activeTab by remember { mutableStateOf(MainTab.BENCH) }
    var showTelemetry by remember { mutableStateOf(true) }
    var engines by remember { mutableStateOf(engineStore.loadAll()) }
    var history by remember { mutableStateOf(historyStore.loadAll()) }
    var options by remember { mutableStateOf(BenchRunOptions()) }
    var activeReport by remember { mutableStateOf<ActiveReportBundle?>(null) }
    var engineStatus by remember { mutableStateOf(NativeBenchBridge.loadError) }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }
    var focusEngineId by remember { mutableStateOf<String?>(null) }
    var lastLabEngineId by remember { mutableStateOf<String?>(null) }
    var hw by remember { mutableStateOf(HardwareSensorReader.capture(context)) }
    var stagedApk by remember { mutableStateOf<StagedApkResult?>(null) }
    var stagedAppPkg by remember { mutableStateOf("") }
    var installedApps by remember { mutableStateOf<List<InstalledAppCandidate>?>(null) }
    var scanningApps by remember { mutableStateOf(false) }
    var lineageAudit by remember { mutableStateOf<LineageAuditResult?>(null) }
    var auditingLineage by remember { mutableStateOf(false) }
    val appScope = rememberCoroutineScope()

    val runnerState by runner.state.collectAsState()
    var lastHandledRunSeq by remember { mutableStateOf(runnerState.completedRunSeq) }
    val colors = rememberAnimatedBenchColors(amoledMode)
    val strings = BenchStrings(lang)

    LaunchedEffect(runnerState.completedRunSeq) {
        val seq = runnerState.completedRunSeq
        val bundle = runnerState.completedBundle
        if (seq > lastHandledRunSeq && bundle != null) {
            lastHandledRunSeq = seq
            activeReport = bundle
            history = historyStore.loadAll()
            activeTab = MainTab.REPORT
        }
    }

    SideEffect {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            val ctrl = WindowCompat.getInsetsController(window, view)
            ctrl.isAppearanceLightStatusBars = !amoledMode
            ctrl.isAppearanceLightNavigationBars = !amoledMode
        }
    }

    LaunchedEffect(activeTab) {
        showTelemetry = true
    }

    LaunchedEffect(Unit) {
        val backfilled = withContext(Dispatchers.IO) { engineStore.backfillMissingProvenance() }
        engines = backfilled
        while (true) {
            hw = HardwareSensorReader.capture(context)
            delay(2000)
        }
    }

    val importBinLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            engineStore.importBinaryUri(uri).onSuccess { added ->
                engines = engineStore.loadAll()
                val first = added.firstOrNull()
                if (first != null) {
                    engineStatus = strings.importedEngineMsg(first.name, strings.engineTypeLabel(first.type))
                }
            }.onFailure { err ->
                engineStatus = err.message ?: strings.importFailedMsg
            }
        }
    }

    val importApkLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            appScope.launch {
                val res = withContext(Dispatchers.IO) { engineStore.stageApkUri(uri) }
                res.onSuccess { staged ->
                    stagedAppPkg = ""
                    stagedApk = staged
                    engineStatus = null
                }.onFailure { err ->
                    engineStatus = err.message ?: strings.importFailedMsg
                }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            historyStore.importExternalJsonUri(uri).onSuccess { item ->
                history = historyStore.loadAll()
                activeReport = historyStore.loadReportBundle(item)
                activeTab = MainTab.REPORT
            }.onFailure { err ->
                engineStatus = err.message ?: strings.importFailedMsg
            }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val raw = pendingExportJson
        pendingExportJson = null
        if (uri != null && raw != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(raw.toByteArray()) }
            }
        }
    }

    CompositionLocalProvider(LocalBenchHaptics provides haptics) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bg)
                .statusBarsPadding()
        ) {
            TopInstrumentBar(
                lang = lang,
                amoledMode = amoledMode,
                strings = strings,
                colors = colors,
                onToggleLang = {
                    val next = if (lang == AppLang.RU) AppLang.EN else AppLang.RU
                    lang = next
                    prefs.edit().putString("lang", next.code).apply()
                },
                onToggleTheme = {
                    amoledMode = !amoledMode
                    prefs.edit().putBoolean("amoled", amoledMode).apply()
                }
            )

            AnimatedVisibility(
                visible = showTelemetry,
                enter = expandVertically(tween(220, easing = BenchThemeTokens.SmoothEaseOut)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(200)) + fadeOut(tween(140))
            ) {
                TelemetryPillsRow(hw, colors)
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        (fadeIn(tween(190, easing = BenchThemeTokens.SmoothEaseOut)) +
                            scaleIn(initialScale = 0.985f, animationSpec = tween(190, easing = BenchThemeTokens.SmoothEaseOut)))
                            .togetherWith(fadeOut(tween(120)))
                    },
                    label = "tabTransition"
                ) { tab ->
                    when (tab) {
                        MainTab.BENCH -> BenchScreen(
                            strings = strings,
                            colors = colors,
                            engines = engines,
                            options = options,
                            runnerState = runnerState,
                            onScrollHideTop = { hide -> showTelemetry = !hide },
                            onOptionsChange = { next ->
                                val sanitized = com.mirrly.bench.core.sanitizeBenchRunOptions(next, engines)
                                val targetChanged = sanitized.runMode != options.runMode ||
                                    sanitized.selectedEngineIds != options.selectedEngineIds
                                if (targetChanged && !runnerState.isRunning) {
                                    runner.clearLogs()
                                }
                                options = sanitized
                            },
                            onStartRun = {
                                val chosen = options.selectedEngineIds
                                    .mapNotNull { id -> engines.firstOrNull { it.id == id } }
                                    .let { list ->
                                        if (options.runMode == com.mirrly.bench.core.BenchRunMode.COMPARE) list.take(5)
                                        else list.take(1)
                                    }
                                    .ifEmpty { listOf(engines.first()) }
                                runner.start(options, chosen) { _, _ -> }
                            },
                            onStopRun = { runner.stop() },
                            onFinishLiveSession = { runner.finishLiveSession() },
                            onOpenEngineSettings = { id ->
                                focusEngineId = id
                                activeTab = MainTab.ENGINES
                            },
                            onGoToEngines = { activeTab = MainTab.ENGINES },
                            onStartConfigLab = { engine, domain, factors ->
                                lastLabEngineId = engine.id
                                runner.startConfigLabSweep(
                                    engine = engine,
                                    domain = domain,
                                    factors = factors,
                                    durationSecs = options.durationSecs,
                                    baseOptions = options,
                                    ru = strings.lang == AppLang.RU
                                ) { _, _ -> }
                            }
                        )

                        MainTab.ENGINES -> EnginesScreen(
                            strings = strings,
                            colors = colors,
                            engines = engines,
                            selectedEngineIds = options.selectedEngineIds,
                            statusMessage = engineStatus,
                            stagedApk = stagedApk,
                            installedApps = installedApps,
                            scanningApps = scanningApps,
                            lineageAudit = lineageAudit,
                            auditingLineage = auditingLineage,
                            onScrollHideTop = { hide -> showTelemetry = !hide },
                            onDismissStatus = { engineStatus = null },
                            onImportBinary = { importBinLauncher.launch(arrayOf("*/*")) },
                            onImportApk = { importApkLauncher.launch(arrayOf("application/vnd.android.package-archive", "application/zip", "*/*")) },
                            onImportInstalledAppsClick = {
                                scanningApps = true
                                appScope.launch {
                                    val found = withContext(Dispatchers.IO) { engineStore.scanInstalledApps() }
                                    installedApps = found
                                    scanningApps = false
                                }
                            },
                            onAuditDuplicatesClick = {
                                auditingLineage = true
                                appScope.launch {
                                    val result = withContext(Dispatchers.IO) { engineStore.auditDuplicatesAndOrigins() }
                                    lineageAudit = result
                                    auditingLineage = false
                                }
                            },
                            onDismissLineageAudit = {
                                lineageAudit = null
                                auditingLineage = false
                            },
                            onPickInstalledApp = { app ->
                                scanningApps = true
                                appScope.launch {
                                    val res = withContext(Dispatchers.IO) { engineStore.stageInstalledApp(app) }
                                    scanningApps = false
                                    res.onSuccess { staged ->
                                        stagedAppPkg = app.packageName
                                        stagedApk = staged
                                        installedApps = null
                                        engineStatus = null
                                    }.onFailure { err ->
                                        engineStatus = err.message ?: strings.importFailedMsg
                                    }
                                }
                            },
                            onDismissInstalledApps = {
                                installedApps = null
                                scanningApps = false
                            },
                            onCommitStagedApk = { staged, selectedEntries ->
                                appScope.launch {
                                    val res = withContext(Dispatchers.IO) {
                                        engineStore.commitStagedApk(staged, selectedEntries, stagedAppPkg)
                                    }
                                    res.onSuccess { added ->
                                        engines = engineStore.loadAll()
                                        stagedApk = null
                                        stagedAppPkg = ""
                                        engineStatus = strings.apkExtractedMsg(added.size)
                                    }.onFailure { err ->
                                        stagedApk = null
                                        engineStatus = err.message ?: strings.importFailedMsg
                                    }
                                }
                            },
                            onExportStagedApk = { staged, selectedEntries ->
                                appScope.launch {
                                    val outcome = withContext(Dispatchers.IO) {
                                        engineStore.exportStagedApkToDownloads(staged, selectedEntries)
                                    }
                                    engineStatus = if (outcome.ok) {
                                        strings.exportSuccessMsg(outcome.folderDisplayPath, outcome.exported.size)
                                    } else {
                                        outcome.error.ifBlank { strings.importFailedMsg }
                                    }
                                }
                            },
                            onExportEngine = { eng ->
                                appScope.launch {
                                    val outcome = withContext(Dispatchers.IO) {
                                        engineStore.exportEngineToDownloads(eng)
                                    }
                                    engineStatus = if (outcome.ok) {
                                        strings.exportSuccessMsg(outcome.folderDisplayPath, outcome.exported.size)
                                    } else {
                                        outcome.error.ifBlank { strings.importFailedMsg }
                                    }
                                }
                            },
                            onDismissStagedApk = { staged ->
                                appScope.launch(Dispatchers.IO) { engineStore.discardStagedApk(staged) }
                                stagedApk = null
                                stagedAppPkg = ""
                            },
                            onAddAttach = { name, addr, proc ->
                                val added = engineStore.addAttachProfile(name, addr, proc)
                                engines = engineStore.loadAll()
                                engineStatus = strings.attachAddedMsg(added.name)
                            },
                            onToggleEngineSelection = { id ->
                                val eng = engines.firstOrNull { it.id == id } ?: return@EnginesScreen
                                if (!eng.type.isRunnable) return@EnginesScreen
                                if (!runnerState.isRunning) runner.clearLogs()
                                val cur = options.selectedEngineIds.toMutableList()
                                if (cur.contains(id)) {
                                    if (cur.size > 1) cur.remove(id)
                                } else if (cur.size < 5) {
                                    cur.add(id)
                                }
                                val nextEngines = cur.mapNotNull { eid -> engines.firstOrNull { it.id == eid } }
                                val nextInt = options.useInternalMode && nextEngines.all { it.type.supportsInternalModes }
                                val nextProto = com.mirrly.bench.core.pickBestExternalProto(options.externalProto, nextEngines)
                                val nextMode = when {
                                    cur.size > 1 -> com.mirrly.bench.core.BenchRunMode.COMPARE
                                    options.runMode == com.mirrly.bench.core.BenchRunMode.COMPARE -> com.mirrly.bench.core.BenchRunMode.SINGLE
                                    else -> options.runMode
                                }
                                options = com.mirrly.bench.core.sanitizeBenchRunOptions(
                                    options.copy(
                                        runMode = nextMode,
                                        multiMode = cur.size > 1,
                                        selectedEngineIds = cur,
                                        useInternalMode = nextInt,
                                        externalProto = nextProto
                                    ),
                                    engines
                                )
                            },
                            onGoToBench = { activeTab = MainTab.BENCH },
                            onUpdateCliTemplate = { id, tpl ->
                                engines = engineStore.updateCliTemplate(id, tpl)
                                engineStatus = strings.cliTemplateSavedMsg
                            },
                            onProbeEngine = { eng ->
                                val res = engineStore.probeEngine(eng)
                                engines = engineStore.loadAll()
                                res
                            },
                            onDeleteEngine = { id ->
                                engines = engineStore.deleteEngine(id)
                                val kept = options.selectedEngineIds.filterNot { it == id }
                                    .ifEmpty { listOf("builtin") }
                                val nextMode = when {
                                    kept.size > 1 -> com.mirrly.bench.core.BenchRunMode.COMPARE
                                    options.runMode == com.mirrly.bench.core.BenchRunMode.COMPARE -> com.mirrly.bench.core.BenchRunMode.SINGLE
                                    else -> options.runMode
                                }
                                options = com.mirrly.bench.core.sanitizeBenchRunOptions(
                                    options.copy(
                                        runMode = nextMode,
                                        selectedEngineIds = kept,
                                        multiMode = kept.size > 1
                                    ),
                                    engines
                                )
                            },
                            focusEngineId = focusEngineId,
                            onConsumeFocusEngine = { focusEngineId = null },
                            onUpdateEngineSettings = { id, overrides, extraCli ->
                                engines = engineStore.updateEngineSettings(id, overrides, extraCli)
                            },
                            onInspectEngineSettings = { eng ->
                                runner.inspectEngineSettings(eng.filePath)
                            }
                        )

                        MainTab.REPORT -> ReportScreen(
                            strings = strings,
                            colors = colors,
                            bundle = activeReport,
                            onScrollHideTop = { hide -> showTelemetry = !hide },
                            onExportJson = { rep ->
                                pendingExportJson = com.mirrly.bench.core.BenchSanitizer.sanitizeRawJson(rep.rawJson)
                                val fname = "mirrlybench_${rep.mode}_${rep.startedAtUnixMs}.json"
                                exportJsonLauncher.launch(fname)
                            },
                            onCopySummary = { bundle ->
                                val text = formatPlainTextSummary(bundle)
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("MirrlyBench", text))
                            },
                            onApplyLabOverrides = { bestOverrides, bestExtraCli ->
                                val target = engines.firstOrNull { it.id == lastLabEngineId }
                                    ?: engines.firstOrNull { activeReport?.displayTitle?.contains(it.name) == true }
                                    ?: engines.firstOrNull { it.id == "builtin" }
                                    ?: engines.firstOrNull()
                                if (target != null && (bestOverrides.isNotEmpty() || !bestExtraCli.isNullOrBlank())) {
                                    val nextExtraCli = if (!bestExtraCli.isNullOrBlank()) {
                                        listOf(target.extraCliArgs, bestExtraCli)
                                            .filter { it.isNotBlank() }
                                            .distinct()
                                            .joinToString(" ")
                                    } else {
                                        null
                                    }
                                    engines = engineStore.updateEngineSettings(
                                        engineId = target.id,
                                        overrides = target.settingsOverrides + bestOverrides,
                                        extraCliArgs = nextExtraCli
                                    )
                                    focusEngineId = target.id
                                    activeTab = MainTab.ENGINES
                                }
                            }
                        )

                        MainTab.HISTORY -> HistoryScreen(
                            strings = strings,
                            colors = colors,
                            items = history,
                            onScrollHideTop = { hide -> showTelemetry = !hide },
                            onOpenItem = { item ->
                                historyStore.loadReportBundle(item)?.let {
                                    activeReport = it
                                    activeTab = MainTab.REPORT
                                }
                            },
                            onCompareItems = { selectedItems ->
                                val allEntries = selectedItems
                                    .mapNotNull { historyStore.loadReportBundle(it) }
                                    .flatMap { it.entries }
                                    .take(5)
                                if (allEntries.size >= 2) {
                                    val deduped = dedupeNamedReports(allEntries)
                                    activeReport = ActiveReportBundle(
                                        entries = deduped,
                                        displayTitle = deduped.joinToString(" vs ") { it.label }
                                    )
                                    activeTab = MainTab.REPORT
                                }
                            },
                            onImportJson = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                            onDeleteItem = { id -> history = historyStore.deleteRun(id) }
                        )
                    }
                }

                FloatingBottomBar(
                    active = activeTab,
                    strings = strings,
                    colors = colors,
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) { activeTab = it }
            }
        }
    }
}

@Composable
fun ObserveScrollDirection(
    scrollState: ScrollState,
    onHideTop: (Boolean) -> Unit
) {
    var prevScroll by remember { mutableIntStateOf(0) }
    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.value }.collect { cur ->
            when {
                cur <= 24 -> {
                    onHideTop(false)
                    prevScroll = cur
                }
                cur > prevScroll + 18 -> {
                    onHideTop(true)
                    prevScroll = cur
                }
                cur < prevScroll - 18 -> {
                    onHideTop(false)
                    prevScroll = cur
                }
            }
        }
    }
}

@Composable
private fun TopInstrumentBar(
    lang: AppLang,
    amoledMode: Boolean,
    strings: BenchStrings,
    colors: BenchColors,
    onToggleLang: () -> Unit,
    onToggleTheme: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BenchEmblemGlyph(colors)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "MirrlyBench",
                style = BenchThemeTokens.TitleStyle.copy(fontSize = 15.5.sp),
                color = colors.textPrimary
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CompactChip(lang.code.uppercase(), false, colors.accent, colors, onClick = onToggleLang)
            CompactChip(
                text = if (amoledMode) strings.themeAmoledWord else strings.themeLightWord,
                selected = amoledMode,
                accent = colors.accent,
                colors = colors,
                leadingIcon = { c -> if (amoledMode) MoonIcon(c) else SunIcon(c) },
                onClick = onToggleTheme
            )
        }
    }
}

@Composable
private fun TelemetryPillsRow(hw: HardwareSnapshot, colors: BenchColors) {
    val socColor = when {
        hw.socTempC >= 50.0 -> colors.fail
        hw.socTempC >= 43.0 -> colors.warn
        else -> colors.pass
    }
    val hScroll = rememberScrollState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalFadingEdges(hScroll)
            .horizontalScroll(hScroll)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TelemetryMiniPill(
            text = String.format(Locale.US, "SoC %.1f°C", hw.socTempC),
            tint = socColor,
            colors = colors,
            icon = { ThermometerIcon(it) }
        )
        val battTxt = if (hw.batteryVoltageMv > 0) {
            String.format(Locale.US, "%.1f° · %.2fV", hw.batteryTempC, hw.batteryVoltageMv / 1000.0)
        } else {
            String.format(Locale.US, "%.1f°C", hw.batteryTempC)
        }
        TelemetryMiniPill(
            text = battTxt,
            tint = colors.textSecondary,
            colors = colors,
            icon = { BatteryIcon(it) }
        )
        if (hw.avgCpuFreqMhz > 0.0) {
            TelemetryMiniPill(
                text = String.format(Locale.US, "%.0f MHz", hw.avgCpuFreqMhz),
                tint = colors.slotA,
                colors = colors,
                icon = { CpuIcon(it) }
            )
        }
        TelemetryMiniPill(
            text = "arm64",
            tint = colors.textMuted,
            colors = colors
        )
    }
}

@Composable
private fun TelemetryMiniPill(
    text: String,
    tint: Color,
    colors: BenchColors,
    icon: (@Composable (Color) -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.surface)
            .border(0.75.dp, colors.cardBorder, CircleShape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            icon(tint)
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
            color = if (tint == colors.textMuted) colors.textMuted else colors.textPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun FloatingBottomBar(
    active: MainTab,
    strings: BenchStrings,
    colors: BenchColors,
    modifier: Modifier = Modifier,
    onSelect: (MainTab) -> Unit
) {
    val haptics = LocalBenchHaptics.current
    val tabs = listOf(
        MainTab.BENCH to strings.tabBench,
        MainTab.ENGINES to strings.tabEngines,
        MainTab.REPORT to strings.tabReport,
        MainTab.HISTORY to strings.tabHistory
    )
    val barBg = if (colors.isDark) Color(0xF5070707) else Color(0xF8FFFFFF)
    val barBorder = if (colors.isDark) colors.border else colors.cardBorder
    val shadowMod = if (!colors.isDark) {
        Modifier.shadow(8.dp, RoundedCornerShape(24.dp), ambientColor = Color(0x18141413), spotColor = Color(0x18141413))
    } else Modifier

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .then(shadowMod)
                .clip(RoundedCornerShape(24.dp))
                .background(barBg)
                .border(1.dp, barBorder, RoundedCornerShape(24.dp))
                .padding(horizontal = 5.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { (tab, title) ->
                val selected = tab == active
                val pillBg by animateColorAsState(
                    when {
                        selected && colors.isDark -> Color(0xFF191919)
                        selected -> colors.accent
                        else -> Color.Transparent
                    },
                    tween(200),
                    label = "navPill"
                )
                val pillBdr by animateColorAsState(
                    if (selected && colors.isDark) Color(0xFF3A3A3A) else Color.Transparent,
                    tween(200),
                    label = "navPillBdr"
                )
                val iconCol by animateColorAsState(
                    when {
                        selected && colors.isDark -> Color.White
                        selected -> colors.onAccent
                        else -> colors.textMuted
                    },
                    tween(200),
                    label = "navIcon"
                )
                val textCol by animateColorAsState(
                    when {
                        selected && colors.isDark -> Color.White
                        selected -> colors.onAccent
                        else -> colors.textMuted
                    },
                    tween(200),
                    label = "navText"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(19.dp))
                        .background(pillBg)
                        .border(1.dp, pillBdr, RoundedCornerShape(19.dp))
                        .pressScale {
                            if (!selected) {
                                haptics?.tick()
                                onSelect(tab)
                            }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    when (tab) {
                        MainTab.BENCH -> NavBenchIcon(iconCol, selected)
                        MainTab.ENGINES -> NavEnginesIcon(iconCol, selected)
                        MainTab.REPORT -> NavReportIcon(iconCol, selected)
                        MainTab.HISTORY -> NavHistoryIcon(iconCol, selected)
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = title,
                        style = BenchThemeTokens.LabelStyle.copy(fontSize = 10.sp, lineHeight = 12.sp),
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = textCol,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun formatPlainTextSummary(bundle: ActiveReportBundle): String {
    val entries = bundle.entries
    if (entries.isEmpty()) return ""
    val head = entries.first().report
    return buildString {
        appendLine("MirrlyBench (${head.binaryMeta.harnessMode.ifBlank { head.mode }})")
        entries.forEachIndexed { idx, item ->
            val r = item.report
            val es = r.energySurvival
            appendLine("#${idx + 1} ${com.mirrly.bench.core.BenchSanitizer.sanitizeLabel(item.label)}: score=${r.summary.score} | ${String.format(Locale.US, "%.1f", r.summary.sustainedMbps)} Mbps | p99=${String.format(Locale.US, "%.2f", r.summary.p99Ms)} ms | RSS=${String.format(Locale.US, "%.1f", r.summary.peakRssMb)} MB")
            if (es != null) {
                appendLine("   energy=${String.format(Locale.US, "%.2f", es.energyMjPerMb)} mJ/MB | del=${String.format(Locale.US, "%.2f", es.packetDeliveryPct)}% | sleep=${String.format(Locale.US, "%.2f", es.idleSleepPowerMw)} mW")
            }
        }
    }
}
