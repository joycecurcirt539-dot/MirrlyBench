package com.mirrly.bench.core

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

data class RunnerState(
    val isRunning: Boolean = false,
    val phaseText: String = "",
    val elapsedMs: Long = 0L,
    val estimatedTotalMs: Long = 0L,
    val remainingMs: Long = 0L,
    val progressFraction: Float? = null,
    val logLines: List<String> = emptyList(),
    val lastError: String? = null,
    val skippedNotes: List<String> = emptyList(),
    val batchIndex: Int = 0,
    val batchTotal: Int = 0,
    val activeEngineName: String = "",
    val liveSession: LiveSessionStatus? = null,
    val completedRunSeq: Long = 0L,
    val completedBundle: ActiveReportBundle? = null
)

class BenchmarkRunner(
    private val context: Context,
    private val historyStore: ReportHistoryStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeProcess = AtomicReference<Process?>(null)
    private val runGeneration = AtomicLong(0L)
    private val completedSeq = AtomicLong(0L)
    private var activeJob: Job? = null

    private val _state = MutableStateFlow(RunnerState())
    val state: StateFlow<RunnerState> = _state.asStateFlow()

    fun start(
        options: BenchRunOptions,
        targets: List<EngineProfile>,
        maxTargets: Int = 5,
        customRunTitle: String? = null,
        onComplete: (ActiveReportBundle, HistoryRunItem) -> Unit
    ) {
        if (_state.value.isRunning) return
        val cappedTargets = targets.take(maxTargets.coerceIn(1, 8))
        if (cappedTargets.isEmpty()) {
            _state.value = RunnerState(isRunning = false, lastError = "No engine selected")
            return
        }
        val jniBlocked = cappedTargets.firstOrNull { !it.type.isRunnable }
        if (jniBlocked != null) {
            _state.value = RunnerState(
                isRunning = false,
                lastError = "${jniBlocked.name}: JNI library has no StartProxy/CLI entrypoint. Launch host app and benchmark via Attach."
            )
            return
        }

        val cliExe = File(context.applicationInfo.nativeLibraryDir, "libmirrlybench_cli.so")
        if (!cliExe.exists()) {
            _state.value = RunnerState(
                isRunning = false,
                lastError = "Missing libmirrlybench_cli.so in nativeLibraryDir"
            )
            return
        }

        val effectiveDurationSecs = normalizeDurationSecs(options.durationSecs)
        val batchUseInternal = options.useInternalMode && cappedTargets.all { it.type.supportsInternalModes }
        val effectiveOptions = options.copy(
            durationSecs = effectiveDurationSecs,
            useInternalMode = batchUseInternal
        )
        val total = cappedTargets.size
        val perSlotWorkMs = effectiveDurationSecs * 1000L + 5_000L
        val gapCooldownMs = if (effectiveDurationSecs >= 300) 4_000L else 2_500L
        val estimatedTotalMs = total * perSlotWorkMs + (total - 1).coerceAtLeast(0) * gapCooldownMs

        val runId = runGeneration.incrementAndGet()
        val runTitle = customRunTitle ?: cappedTargets.joinToString(" vs ") { it.name }
        val wakeMs = (((effectiveDurationSecs * 1000L) + 120_000L) * cappedTargets.size)
            .coerceIn(15 * 60_000L, 6 * 60 * 60_000L)
        BenchForegroundService.start(context, runTitle, wakeTimeoutMs = wakeMs)

        val tStart = System.currentTimeMillis()
        val currentIdx = AtomicInteger(0)
        val slotStartMs = AtomicLong(tStart)
        val slotMaxFrac = AtomicReference(0.01f)
        val globalMaxFrac = AtomicReference(0.01f)
        val preservedCompletedSeq = _state.value.completedRunSeq
        val preservedCompletedBundle = _state.value.completedBundle

        _state.value = RunnerState(
            isRunning = true,
            phaseText = "Starting ${cappedTargets.first().name}",
            elapsedMs = 0L,
            estimatedTotalMs = estimatedTotalMs,
            remainingMs = estimatedTotalMs,
            progressFraction = 0.01f,
            logLines = listOf("[bench] exec=${cliExe.name} targets=${cappedTargets.size} dur=${effectiveDurationSecs}s"),
            lastError = null,
            skippedNotes = emptyList(),
            batchIndex = 1,
            batchTotal = total,
            activeEngineName = cappedTargets.first().name,
            completedRunSeq = preservedCompletedSeq,
            completedBundle = preservedCompletedBundle
        )

        activeJob = scope.launch {
            val outDir = File(context.cacheDir, "bench_tmp").apply { mkdirs() }
            val tempOutputs = mutableListOf<Pair<EngineProfile, File>>()
            val skippedErrors = mutableListOf<String>()
            val tickerJob = launch {
                while (isActive && runGeneration.get() == runId) {
                    delay(500L)
                    if (runGeneration.get() != runId || !_state.value.isRunning) break
                    val now = System.currentTimeMillis()
                    val curIdx = currentIdx.get().coerceIn(0, (total - 1).coerceAtLeast(0))
                    val slotEl = (now - slotStartMs.get()).coerceAtLeast(0L)
                    val timeLocal = (slotEl.toFloat() / perSlotWorkMs.toFloat()).coerceIn(0.01f, 0.96f)
                    val prevLocal = slotMaxFrac.get()
                    val bestLocal = maxOf(prevLocal, timeLocal)
                    slotMaxFrac.set(bestLocal)
                    val computedOverall = ((curIdx + bestLocal) / total.toFloat()).coerceIn(0.01f, 0.99f)
                    val monoOverall = maxOf(globalMaxFrac.get(), computedOverall)
                    globalMaxFrac.set(monoOverall)

                    val remAfter = (total - 1 - curIdx).coerceAtLeast(0)
                    val curSlotRem = (perSlotWorkMs - slotEl).coerceAtLeast(0L)
                    val estRem = curSlotRem + remAfter * (perSlotWorkMs + gapCooldownMs)
                    _state.value = _state.value.copy(
                        elapsedMs = now - tStart,
                        remainingMs = estRem,
                        progressFraction = monoOverall
                    )
                }
            }
            try {
                val baselineSocC = HardwareSensorReader.capture(context).socTempC
                val targetCoolSocC = if (baselineSocC > 0.0) maxOf(42.0, baselineSocC + 1.0) else 42.0
                val minPauseMs = gapCooldownMs
                val maxCoolWaitMs = if (effectiveDurationSecs >= 300) 22_000L else 18_000L
                for ((idx, eng) in cappedTargets.withIndex()) {
                    if (runGeneration.get() != runId) break
                    currentIdx.set(idx)
                    slotStartMs.set(System.currentTimeMillis())
                    slotMaxFrac.set(0.01f)
                    if (idx > 0 && tempOutputs.isNotEmpty()) {
                        val coolStartMs = System.currentTimeMillis()
                        while (runGeneration.get() == runId) {
                            val elapsedCool = System.currentTimeMillis() - coolStartMs
                            val curTemp = HardwareSensorReader.capture(context).socTempC
                            val msg = if (curTemp > 0.0) {
                                String.format(
                                    java.util.Locale.US,
                                    "Cooling SoC %.1f°C · %d/%d",
                                    curTemp,
                                    idx,
                                    total
                                )
                            } else {
                                "Cooling · $idx/$total"
                            }
                            _state.value = _state.value.copy(
                                phaseText = msg,
                                elapsedMs = System.currentTimeMillis() - tStart,
                                batchIndex = idx + 1,
                                batchTotal = total,
                                activeEngineName = eng.name
                            )
                            BenchForegroundService.updateProgress(context, msg)
                            if (elapsedCool >= minPauseMs && (curTemp <= 0.0 || curTemp <= targetCoolSocC || elapsedCool >= maxCoolWaitMs)) {
                                break
                            }
                            Thread.sleep(1000L)
                        }
                        slotStartMs.set(System.currentTimeMillis())
                    }

                    if (runGeneration.get() != runId) break

                    if (eng.type == EngineType.ATTACH) {
                        val checkErr = preflightAttachReachable(eng.attachAddr)
                        if (checkErr != null) {
                            if (total == 1) throw IllegalStateException(checkErr)
                            val skipMsg = "${eng.name}: $checkErr"
                            appendLog(runId, "[skip] $skipMsg")
                            skippedErrors += skipMsg
                            continue
                        }
                    }

                    val outFile = File(outDir, "run_${tStart}_$idx.json").apply { delete() }
                    val args = buildSingleCommand(cliExe.absolutePath, eng, effectiveOptions, batchUseInternal, outFile.absolutePath)
                    val startFrac = idx.toFloat() / total.toFloat()
                    val spanFrac = 1f / total.toFloat()
                    val prefix = if (total > 1) "[${idx + 1}/$total] ${eng.name}" else eng.name
                    _state.value = _state.value.copy(
                        batchIndex = idx + 1,
                        batchTotal = total,
                        activeEngineName = eng.name,
                        skippedNotes = skippedErrors.toList()
                    )
                    try {
                        runCliProcess(
                            runId = runId,
                            cmd = args,
                            phasePrefix = prefix,
                            runStartMs = tStart,
                            progressStart = startFrac,
                            progressSpan = spanFrac,
                            batchIdx = idx + 1,
                            batchTotal = total,
                            slotMaxFrac = slotMaxFrac,
                            globalMaxFrac = globalMaxFrac
                        )
                        if (!outFile.exists()) {
                            throw IllegalStateException("No output JSON produced for ${eng.name}")
                        }
                        tempOutputs += eng to outFile
                    } catch (ce: CancellationException) {
                        runCatching { outFile.delete() }
                        throw ce
                    } catch (err: Throwable) {
                        runCatching { outFile.delete() }
                        if (total == 1) throw err
                        val reason = err.message ?: err.javaClass.simpleName
                        val skipMsg = "${eng.name}: $reason"
                        appendLog(runId, "[skip] $skipMsg")
                        skippedErrors += skipMsg
                        _state.value = _state.value.copy(skippedNotes = skippedErrors.toList())
                    }
                }

                if (runGeneration.get() != runId) {
                    tempOutputs.forEach { (_, f) -> runCatching { f.delete() } }
                    return@launch
                }

                if (tempOutputs.isEmpty()) {
                    throw IllegalStateException(
                        skippedErrors.firstOrNull() ?: "No engines completed successfully"
                    )
                }

                val namedJsons = tempOutputs.map { (eng, file) ->
                    eng.name to file.readText()
                }
                tempOutputs.forEach { (_, f) -> runCatching { f.delete() } }

                val modeTag = if (batchUseInternal) {
                    effectiveOptions.internalMode.cliValue
                } else {
                    effectiveOptions.externalProto.cliValue
                }
                val durStr = formatDurationShort(effectiveDurationSecs)
                val actualTitle = customRunTitle ?: namedJsons.joinToString(" vs ") { it.first }
                val item = historyStore.saveBatchRun(
                    title = actualTitle,
                    subtitle = if (namedJsons.size > 1) "${namedJsons.size}x · $modeTag · $durStr" else "$modeTag · $durStr",
                    namedJsons = namedJsons
                )
                val parsedEntries = dedupeNamedReports(
                    namedJsons.map { (name, raw) -> NamedReport(name, BenchmarkJsonParser.parseBenchReport(raw)) }
                )
                val skipList = skippedErrors.toList()
                val bundle = ActiveReportBundle(
                    entries = parsedEntries,
                    logTail = _state.value.logLines.takeLast(100).joinToString("\n"),
                    displayTitle = actualTitle,
                    skippedNotes = skipList
                )
                val skipBanner = if (skipList.isNotEmpty()) {
                    "Пропущено ${skipList.size}: " + skipList.joinToString("; ").take(200)
                } else {
                    null
                }
                if (runGeneration.get() != runId) return@launch
                val seq = completedSeq.incrementAndGet()
                _state.value = _state.value.copy(
                    isRunning = false,
                    phaseText = "Completed",
                    elapsedMs = System.currentTimeMillis() - tStart,
                    remainingMs = 0L,
                    progressFraction = 1f,
                    lastError = skipBanner,
                    skippedNotes = skipList,
                    liveSession = null,
                    completedRunSeq = seq,
                    completedBundle = bundle
                )
                withContext(Dispatchers.Main) {
                    if (runGeneration.get() == runId) {
                        onComplete(bundle, item)
                    }
                }
            } catch (_: CancellationException) {
                tempOutputs.forEach { (_, f) -> runCatching { f.delete() } }
                if (runGeneration.get() == runId) {
                    _state.value = _state.value.copy(
                        isRunning = false,
                        phaseText = "Cancelled",
                        remainingMs = 0L,
                        liveSession = null
                    )
                }
            } catch (t: Throwable) {
                tempOutputs.forEach { (_, f) -> runCatching { f.delete() } }
                if (runGeneration.get() == runId) {
                    _state.value = _state.value.copy(
                        isRunning = false,
                        phaseText = "Failed",
                        remainingMs = 0L,
                        lastError = t.message ?: t.javaClass.simpleName,
                        skippedNotes = skippedErrors.toList(),
                        liveSession = null
                    )
                }
            } finally {
                tickerJob.cancel()
                activeProcess.getAndSet(null)?.let { p -> runCatching { p.destroyForcibly() } }
                BenchForegroundService.stop(context)
                if (_state.value.isRunning && runGeneration.get() == runId) {
                    _state.value = _state.value.copy(isRunning = false, remainingMs = 0L, liveSession = null)
                }
            }
        }
    }

    fun stop() {
        runGeneration.incrementAndGet()
        activeProcess.getAndSet(null)?.let { proc ->
            runCatching { proc.destroyForcibly() }
        }
        activeJob?.cancel()
        BenchForegroundService.stop(context)
        _state.value = _state.value.copy(
            isRunning = false,
            phaseText = "Stopped",
            remainingMs = 0L,
            progressFraction = null,
            liveSession = null
        )
    }

    fun finishLiveSession() {
        val proc = activeProcess.get() ?: return
        _state.value = _state.value.copy(phaseText = "Finishing & building report...")
        scope.launch {
            runCatching {
                proc.outputStream.write("stop\n".toByteArray())
                proc.outputStream.flush()
            }
        }
    }

    fun clearLogs() {
        if (!_state.value.isRunning) {
            _state.value = RunnerState()
        }
    }

    private fun runCliProcess(
        runId: Long,
        cmd: List<String>,
        phasePrefix: String,
        runStartMs: Long,
        progressStart: Float = 0f,
        progressSpan: Float = 1f,
        batchIdx: Int = 1,
        batchTotal: Int = 1,
        slotMaxFrac: AtomicReference<Float>,
        globalMaxFrac: AtomicReference<Float>
    ) {
        appendLog(runId, "$ " + cmd.drop(1).joinToString(" "))
        val pb = ProcessBuilder(cmd)
        pb.redirectErrorStream(true)
        pb.environment()["TMPDIR"] = context.cacheDir.absolutePath
        pb.environment()["HOME"] = context.filesDir.absolutePath

        val proc = pb.start()
        activeProcess.set(proc)
        var lastNotifMs = 0L
        try {
            proc.inputStream.bufferedReader().use { reader ->
                while (runGeneration.get() == runId) {
                    val line = reader.readLine() ?: break
                    if (runGeneration.get() != runId) break
                    val clean = line.trimEnd()
                    if (clean.isNotEmpty()) {
                        appendLog(runId, clean)
                    }
                    if (clean.startsWith("[live-session] ")) {
                        handleLiveSessionLine(clean, batchIdx, batchTotal)
                    }
                    val parsedPct = extractExplicitProgressPct(clean)
                    val nextProgress = if (parsedPct != null) {
                        val rawLocal = (parsedPct / 100f).coerceIn(0f, 1f)
                        val monoLocal = maxOf(slotMaxFrac.get(), rawLocal)
                        slotMaxFrac.set(monoLocal)
                        val computed = (progressStart + monoLocal * progressSpan).coerceIn(0.01f, 0.99f)
                        val monoGlobal = maxOf(globalMaxFrac.get(), computed)
                        globalMaxFrac.set(monoGlobal)
                        monoGlobal
                    } else {
                        _state.value.progressFraction
                    }
                    val phaseMsg = "$phasePrefix · ${clean.take(44)}"
                    _state.value = _state.value.copy(
                        phaseText = phaseMsg,
                        elapsedMs = System.currentTimeMillis() - runStartMs,
                        progressFraction = nextProgress
                    )
                    val now = System.currentTimeMillis()
                    if (now - lastNotifMs >= 2000L && runGeneration.get() == runId) {
                        lastNotifMs = now
                        val pctInt = ((nextProgress ?: 0f) * 100f).toInt().coerceIn(0, 99)
                        BenchForegroundService.updateProgress(
                            context,
                            if (batchTotal > 1) "[$batchIdx/$batchTotal] $pctInt% · ${clean.take(36)}" else "$pctInt% · ${clean.take(40)}"
                        )
                    }
                }
            }
            val exitCode = proc.waitFor()
            if (exitCode != 0 && runGeneration.get() == runId) {
                val tailLines = _state.value.logLines.takeLast(6)
                val concise = tailLines.lastOrNull {
                    it.contains("failed", ignoreCase = true) || it.contains("error", ignoreCase = true)
                } ?: tailLines.lastOrNull().orEmpty()
                throw IllegalStateException("CLI exited $exitCode: $concise".take(240))
            }
        } finally {
            activeProcess.compareAndSet(proc, null)
            runCatching { proc.destroyForcibly() }
        }
    }

    private fun handleLiveSessionLine(line: String, batchIdx: Int, batchTotal: Int) {
        val rest = line.removePrefix("[live-session] ").trim()
        val kvs = mutableMapOf<String, String>()
        rest.split(' ').forEach { tok ->
            val eq = tok.indexOf('=')
            if (eq > 0) {
                kvs[tok.substring(0, eq)] = tok.substring(eq + 1)
            }
        }
        if (rest.startsWith("READY")) {
            val status = LiveSessionStatus(
                proto = kvs["proto"] ?: "socks5",
                host = kvs["host"] ?: "127.0.0.1",
                port = kvs["port"]?.toIntOrNull() ?: 10809,
                secret = kvs["secret"].orEmpty(),
                tgLink = kvs["link"].orEmpty()
            )
            _state.value = _state.value.copy(liveSession = status)
            val prefix = if (batchTotal > 1) "[$batchIdx/$batchTotal] " else ""
            BenchForegroundService.updateProgress(
                context,
                "${prefix}Live ${status.proto}: 127.0.0.1:${status.port}"
            )
        } else if (rest.startsWith("TICK")) {
            val prev = _state.value.liveSession ?: LiveSessionStatus(
                proto = "live",
                host = "127.0.0.1",
                port = 10809
            )
            val upMb = kvs["up"]?.removeSuffix("MB")?.toDoubleOrNull() ?: prev.upMb
            val downMb = kvs["down"]?.removeSuffix("MB")?.toDoubleOrNull() ?: prev.downMb
            val mbps = kvs["mbps"]?.toDoubleOrNull() ?: prev.mbps
            val connsPair = kvs["conns"]?.split('/')
            val act = connsPair?.getOrNull(0)?.toIntOrNull() ?: prev.activeConns
            val tot = connsPair?.getOrNull(1)?.toIntOrNull() ?: prev.totalConns
            val cpuPct = kvs["cpu"]?.removeSuffix("%")?.toDoubleOrNull() ?: prev.cpuPct
            val rssMb = kvs["rss"]?.removeSuffix("MB")?.toDoubleOrNull() ?: prev.rssMb
            val p50Ms = kvs["p50"]?.removeSuffix("ms")?.toDoubleOrNull() ?: prev.p50Ms
            val updated = prev.copy(
                upMb = upMb,
                downMb = downMb,
                mbps = mbps,
                activeConns = act,
                totalConns = tot,
                cpuPct = cpuPct,
                rssMb = rssMb,
                p50Ms = p50Ms
            )
            _state.value = _state.value.copy(liveSession = updated)
        }
    }

    private fun appendLog(runId: Long, line: String) {
        if (runGeneration.get() != runId) return
        val clean = BenchSanitizer.sanitizeLogLine(line)
        if (clean.isEmpty()) return
        val current = _state.value.logLines
        val next = (current + clean).takeLast(160)
        _state.value = _state.value.copy(logLines = next)
    }

    fun inspectEngineSettings(soPath: String): Triple<Boolean, List<EngineKnobSchema>, Map<String, String>> {
        if (soPath.isBlank()) return Triple(false, emptyList(), emptyMap())
        val cliExe = File(context.applicationInfo.nativeLibraryDir, "libmirrlybench_cli.so")
        if (!cliExe.exists()) return Triple(false, emptyList(), emptyMap())
        var proc: Process? = null
        return try {
            val pb = ProcessBuilder(cliExe.absolutePath, "--inspect-settings", soPath)
            pb.redirectErrorStream(false)
            proc = pb.start()
            val finished = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                proc.waitFor(3, java.util.concurrent.TimeUnit.SECONDS)
            } else {
                proc.waitFor()
                true
            }
            if (!finished) {
                proc.destroyForcibly()
                return Triple(false, emptyList(), emptyMap())
            }
            val raw = proc.inputStream.bufferedReader().readText()
            BenchmarkJsonParser.parseEngineSettingsInspection(raw)
        } catch (_: Throwable) {
            runCatching { proc?.destroyForcibly() }
            Triple(false, emptyList(), emptyMap())
        }
    }

    fun startConfigLabSweep(
        engine: EngineProfile,
        domain: LabDomain,
        factors: List<LabFactorSpec>,
        durationSecs: Int,
        baseOptions: BenchRunOptions,
        ru: Boolean = true,
        onComplete: (ActiveReportBundle, HistoryRunItem) -> Unit
    ) {
        if (factors.isEmpty()) return
        val effectiveDomain = resolveEffectiveLabDomain(engine, domain)
        val isMirrlyJson = engine.supportsSettingsJson ||
            engine.type == EngineType.BUILTIN ||
            engine.type == EngineType.MIRRLY_INTERNAL
        val baselineOverrides = when {
            isMirrlyJson && effectiveDomain == LabDomain.OFFLINE_CORE -> mapOf("autopilot_mode" to "0")
            isMirrlyJson && effectiveDomain == LabDomain.LIVE_TELEGRAM -> mapOf("autopilot_mode" to "1")
            else -> emptyMap()
        }
        val baseLabel = if (ru) "База" else "Baseline"
        val baselineProfile = engine.copy(
            name = baseLabel,
            settingsOverrides = baselineOverrides
        )
        val sweepTargets = buildList {
            add(baselineProfile)
            factors.take(MAX_LAB_FACTORS).forEach { f ->
                val mergedExtraCli = mergeUniqueCliArgs(engine.extraCliArgs, f.extraCliArgs)
                val mergedOv = if (isMirrlyJson && effectiveDomain == LabDomain.OFFLINE_CORE) {
                    baselineOverrides + f.overrides
                } else {
                    f.overrides
                }
                add(
                    engine.copy(
                        name = if (ru) f.labelRu else f.labelEn,
                        settingsOverrides = mergedOv,
                        extraCliArgs = mergedExtraCli
                    )
                )
            }
        }
        val targetProto = when (effectiveDomain) {
            LabDomain.OFFLINE_CORE -> pickBestExternalProto(ExternalProto.SOCKS5, listOf(engine))
            LabDomain.LIVE_TELEGRAM -> pickBestExternalProto(ExternalProto.MTPROTO_LIVE, listOf(engine))
        }
        val labOpts = baseOptions.copy(
            multiMode = true,
            runMode = BenchRunMode.CONFIG_LAB,
            labDomain = effectiveDomain,
            selectedEngineIds = listOf(engine.id),
            useInternalMode = false,
            externalProto = targetProto,
            durationSecs = durationSecs.coerceAtLeast(MIN_BENCH_DURATION_SECS)
        )
        val domainTag = if (effectiveDomain == LabDomain.OFFLINE_CORE) {
            if (ru) "Офлайн" else "Offline"
        } else {
            if (ru) "Telegram" else "Live"
        }
        val title = if (ru) "Лаборатория: ${engine.name} · $domainTag" else "Config Lab: ${engine.name} · $domainTag"
        start(
            options = labOpts,
            targets = sweepTargets,
            maxTargets = sweepTargets.size,
            customRunTitle = title,
            onComplete = onComplete
        )
    }

    private fun buildSingleCommand(
        cliPath: String,
        target: EngineProfile,
        opts: BenchRunOptions,
        batchUseInternal: Boolean,
        outPath: String
    ): List<String> {
        val args = mutableListOf(cliPath)
        val useInternal = batchUseInternal && target.type.supportsInternalModes
        if (useInternal) {
            if (target.type == EngineType.MIRRLY_INTERNAL) {
                args += listOf("--bin", target.filePath)
            }
            args += listOf("--mode", opts.internalMode.cliValue)
            appendCommonTuningFlags(args, opts, includeInternalFlags = true)
        } else {
            val effectiveProto = pickBestExternalProto(opts.externalProto, listOf(target))
            val effectiveOpts = opts.copy(externalProto = effectiveProto)
            args += listOf("--engine", formatEngineSpec(target, effectiveOpts))
            args += listOf("--proto", effectiveProto.cliValue)
            appendCommonTuningFlags(args, effectiveOpts, includeInternalFlags = false)
            appendExternalFlags(args, effectiveOpts)
        }
        if (target.type != EngineType.ATTACH && target.type != EngineType.CLI_ELF) {
            val effOverrides = if (useInternal && opts.workerThreads > 0) {
                target.settingsOverrides - "worker_threads"
            } else {
                target.settingsOverrides
            }
            buildEngineConfigJsonArg(effOverrides)?.let { cfgJson ->
                args += listOf("--engine-config-json", cfgJson)
            }
        }
        args += listOf("--label", target.name)
        args += listOf("--out", outPath)
        return args
    }

    private fun appendCommonTuningFlags(
        args: MutableList<String>,
        opts: BenchRunOptions,
        includeInternalFlags: Boolean
    ) {
        args += listOf("--duration", normalizeDurationSecs(opts.durationSecs).toString())
        if (opts.concurrency > 0) args += listOf("--concurrency", opts.concurrency.toString())
        if (includeInternalFlags) {
            if (opts.workerThreads > 0) args += listOf("--threads", opts.workerThreads.toString())
            args += listOf("--rtt", opts.injectRttMs.toString())
            if (opts.internalMode == BenchMode.RU_CARRIERS || opts.internalMode == BenchMode.RU_CARRIERS_LIVE) {
                args += listOf("--carrier", opts.carrierProfile.ifBlank { "all" })
            }
            if (opts.offlineConfirmed) args += "--offline"
            if (!opts.includeMicro) args += "--no-micro"
            if ((opts.includeLiveProbe || opts.internalMode == BenchMode.RU_CARRIERS_LIVE) && !opts.offlineConfirmed) {
                if (opts.includeLiveProbe) args += "--live"
                if (opts.liveDomain.isNotBlank()) args += listOf("--domain", opts.liveDomain.trim())
            }
        }
    }

    private fun appendExternalFlags(args: MutableList<String>, opts: BenchRunOptions) {
        if (opts.secret.isNotBlank()) args += listOf("--secret", opts.secret.trim())
        if (opts.externalProto.isSocks5 && opts.socksAuth.contains(':')) {
            args += listOf("--socks-auth", opts.socksAuth.trim())
        }
    }

    private fun formatDurationShort(secs: Int): String = when {
        secs >= 3600 && secs % 3600 == 0 -> "${secs / 3600}h"
        secs >= 60 && secs % 60 == 0 -> "${secs / 60}m"
        else -> "${secs}s"
    }

    private fun preflightAttachReachable(addrRaw: String): String? {
        val parts = addrRaw.trim().split(':')
        val host = parts.getOrNull(0)?.ifBlank { "127.0.0.1" } ?: return "Неверный адрес Attach: $addrRaw"
        val port = parts.getOrNull(1)?.toIntOrNull() ?: return "Неверный порт Attach: $addrRaw"
        return runCatching {
            Socket().use { s ->
                s.connect(InetSocketAddress(host, port), 500)
            }
            null
        }.getOrElse {
            "Порт $host:$port не отвечает — запустите внешний прокси перед тестом"
        }
    }

    companion object {
        @Volatile
        private var instance: BenchmarkRunner? = null

        fun buildEngineConfigJsonArg(overrides: Map<String, String>): String? {
            val clean = overrides.filterValues { it.isNotBlank() }
            if (clean.isEmpty()) return null
            val obj = org.json.JSONObject()
            clean.forEach { (k, raw) ->
                val v = raw.trim()
                when {
                    v.equals("true", ignoreCase = true) -> obj.put(k, true)
                    v.equals("false", ignoreCase = true) -> obj.put(k, false)
                    v.toLongOrNull() != null -> obj.put(k, v.toLong())
                    v.toDoubleOrNull() != null -> obj.put(k, v.toDouble())
                    else -> obj.put(k, v)
                }
            }
            return obj.toString()
        }

        fun getInstance(context: Context, historyStore: ReportHistoryStore): BenchmarkRunner {
            return instance ?: synchronized(this) {
                instance ?: BenchmarkRunner(context.applicationContext, historyStore).also { instance = it }
            }
        }

        private val PROGRESS_TAG_REGEX = Regex("""\[progress\]\s+pct=(\d+(?:\.\d+)?)""")
        private val EXTERNAL_TAG_REGEX = Regex("""\[external\]\s+\S+\s+(\d+(?:\.\d+)?)%""")
        private val LIVE_TICK_REGEX = Regex("""\[live-session\]\s+TICK\b.*\bpct=(\d+(?:\.\d+)?)%""")
        private val BRACKET_PCT_REGEX = Regex("""^\s*\[[^\]]+\]\s+(\d+(?:\.\d+)?)%\s+""")

        fun extractExplicitProgressPct(line: String): Float? {
            val match = PROGRESS_TAG_REGEX.find(line)
                ?: EXTERNAL_TAG_REGEX.find(line)
                ?: LIVE_TICK_REGEX.find(line)
                ?: BRACKET_PCT_REGEX.find(line)
                ?: return null
            return match.groupValues.getOrNull(1)?.toFloatOrNull()?.coerceIn(0f, 100f)
        }

        fun normalizeDurationSecs(rawSecs: Int): Int =
            rawSecs.coerceAtLeast(MIN_BENCH_DURATION_SECS)

        fun adaptCliTemplate(profile: EngineProfile, opts: BenchRunOptions): String {
            var tpl = profile.cliTemplate
            val isGoProxy = profile.detectedFamily.equals("tg-ws-proxy-go", ignoreCase = true) ||
                tpl.contains("-mode mtproto", ignoreCase = true) ||
                tpl.contains("-mode socks5", ignoreCase = true)
            if (isGoProxy) {
                tpl = if (opts.externalProto.isSocks5) {
                    "{path} -mode socks5 -host {host} -port {port}"
                } else {
                    "{path} -mode mtproto -host {host} -port {port} -secret {raw_secret}"
                }
            }
            val isRsProxy = profile.detectedFamily.equals("tg-ws-proxy-rs", ignoreCase = true) ||
                profile.name.contains("tg-ws-proxy-rs", ignoreCase = true)
            if (isRsProxy &&
                !opts.externalProto.isSocks5 &&
                opts.secret.trim().startsWith("ee", ignoreCase = true) &&
                !tpl.contains("--listen-faketls-domain", ignoreCase = true)
            ) {
                tpl = "$tpl --listen-faketls-domain {domain}"
            }
            val extra = profile.extraCliArgs.trim()
            if (extra.isNotBlank()) {
                tpl = "$tpl $extra"
            }
            return tpl.replace("{path}", profile.filePath)
        }
    }

    private fun formatEngineSpec(profile: EngineProfile, opts: BenchRunOptions): String = when (profile.type) {
        EngineType.BUILTIN,
        EngineType.MIRRLY_INTERNAL,
        EngineType.MIRRLY_CFFI,
        EngineType.EXTERNAL_CFFI -> "mirrly-so:${profile.filePath}"
        EngineType.CLI_ELF -> "cmd:${adaptCliTemplate(profile, opts)}"
        EngineType.JNI_ONLY -> "mirrly-so:${profile.filePath}"
        EngineType.ATTACH -> {
            val t = profile.attachTarget.trim()
            when {
                t.isEmpty() -> "attach:${profile.attachAddr}"
                t.all { it.isDigit() } -> "attach:${profile.attachAddr}@$t"
                else -> "attach:${profile.attachAddr}@proc:$t"
            }
        }
    }
}
