package com.mirrly.bench.core

data class ElfInspection(
    val ok: Boolean,
    val error: String?,
    val path: String,
    val sizeBytes: Long,
    val sha256: String,
    val isValidElf: Boolean,
    val elfArch: String,
    val elfKind: String,
    val engineKind: String,
    val exportedCount: Int,
    val cffiExports: List<String>,
    val detectedFamily: String = "",
    val runnable: Boolean = true,
    val hint: String = "",
    val cliTemplateHint: String = "",
    val originAuthor: String = "",
    val originProject: String = "",
    val originVersion: String = "",
    val compilerInfo: String = "",
    val upstreamHeritage: String = "",
    val lineageSignature: String = "",
    val originEvidence: List<String> = emptyList(),
    val allSettingsExports: List<String> = emptyList(),
    val supportsSettingsJson: Boolean = false,
    val supportsAutopilot: Boolean = false
)

data class ApkExtractedEntry(
    val archiveEntry: String,
    val outputPath: String,
    val isRecommended: Boolean,
    val inspection: ElfInspection
)

data class StagedApkResult(
    val sourceLabel: String,
    val stagingDir: String,
    val entries: List<ApkExtractedEntry>
)

data class InstalledAppCandidate(
    val packageName: String,
    val appLabel: String,
    val apkPaths: List<String>,
    val nativeLibCount: Int,
    val likelyProxy: Boolean,
    val isMirrlyDev: Boolean = false,
    val isMirrlyFriend: Boolean = false,
    val signingCertSha256: String = ""
)

data class HardwareSnapshot(
    val socTempC: Double = 0.0,
    val modemTempC: Double = 0.0,
    val pmicTempC: Double = 0.0,
    val batteryTempC: Double = 0.0,
    val avgCpuFreqMhz: Double = 0.0,
    val chargeCounterUah: Long = 0L,
    val batteryVoltageMv: Int = 0,
    val batteryCurrentMa: Int = 0,
    val batteryLevelPct: Int = 0,
    val isCharging: Boolean = false,
    val thermalStatusCode: Int = 0
)

enum class EngineType(val tag: String) {
    BUILTIN("INTERNAL"),
    MIRRLY_INTERNAL("MIRRLY"),
    MIRRLY_CFFI("MIRRLY CFFI"),
    EXTERNAL_CFFI("EXT CFFI"),
    CLI_ELF("ELF CLI"),
    JNI_ONLY("JNI / LIB"),
    ATTACH("ATTACH");

    val supportsInternalModes: Boolean
        get() = this == BUILTIN || this == MIRRLY_INTERNAL

    val isRunnable: Boolean
        get() = this != JNI_ONLY
}

data class EngineProfile(
    val id: String,
    val name: String,
    val type: EngineType,
    val filePath: String,
    val sha256: String,
    val sizeBytes: Long,
    val abi: String,
    val cffiExports: List<String> = emptyList(),
    val cliTemplate: String = "{path} --host {host} --port {port} --secret {raw_secret}",
    val attachAddr: String = "",
    val attachTarget: String = "",
    val sourceInfo: String = "",
    val detectedFamily: String = "",
    val packageHint: String = "",
    val originAuthor: String = "",
    val originProject: String = "",
    val originVersion: String = "",
    val compilerInfo: String = "",
    val upstreamHeritage: String = "",
    val lineageSignature: String = "",
    val originEvidence: List<String> = emptyList(),
    val isMirrlyAppVerified: Boolean = false,
    val isMirrlyFriend: Boolean = false,
    val allSettingsExports: List<String> = emptyList(),
    val supportsSettingsJson: Boolean = false,
    val supportsAutopilot: Boolean = false,
    val settingsExportsScanned: Boolean = false,
    val settingsOverrides: Map<String, String> = emptyMap(),
    val extraCliArgs: String = "",
    val discoveredCliFlags: List<CliFlagSpec> = emptyList()
)

data class EngineOccurrence(
    val sourceLabel: String,
    val packageName: String,
    val isMirrlyDev: Boolean,
    val isMirrlyFriend: Boolean = false,
    val libraryName: String,
    val sha256: String,
    val sizeBytes: Long,
    val originAuthor: String = "",
    val originProject: String = "",
    val originVersion: String = "",
    val compilerInfo: String = "",
    val upstreamHeritage: String = "",
    val lineageSignature: String = "",
    val fromSavedEngines: Boolean = false
)

data class DuplicateCluster(
    val kind: String,
    val matchKey: String,
    val title: String,
    val originAuthor: String,
    val originProject: String,
    val upstreamHeritage: String,
    val occurrences: List<EngineOccurrence>
)

data class LineageAuditResult(
    val scannedAppsCount: Int,
    val scannedBinariesCount: Int,
    val exactDuplicateClusters: List<DuplicateCluster>,
    val sharedCoreClusters: List<DuplicateCluster>,
    val mirrlyDevPackages: List<String>,
    val mirrlyFriendPackages: List<String> = emptyList(),
    val foreignOriginApps: List<EngineOccurrence>,
    val statusSummary: String
)

enum class BenchMode(val cliValue: String, val labelEn: String, val labelRu: String) {
    ENERGY_SURVIVAL("energy_survival", "Battery & Link", "Батарея и связь"),
    RU_CARRIERS("ru_carriers", "RU Carriers (Mock)", "Операторы РФ (Стенд)"),
    RU_CARRIERS_LIVE("ru_carriers_live", "RU Carriers (Wi-Fi)", "Операторы РФ (Wi-Fi)"),
    QUICK("quick", "Quick Test", "Быстрый тест"),
    AB_COMPARE("ab_compare", "Protocols A/B", "Сравнить протоколы"),
    ENERGY_SOAK("energy_soak", "Heat Check", "Проверка нагрева"),
    GAUNTLET("gauntlet", "Link Drops", "Обрывы сети"),
    OFFLINE_BATTERY("offline_battery", "Sleep Drain", "Расход во сне"),
    FULL("full", "Full Check", "Полная проверка");
}

enum class ExternalProto(val cliValue: String, val label: String) {
    SOCKS5("socks5", "SOCKS5"),
    SOCKS5_LIVE("socks5-live", "SOCKS5 Live"),
    MTPROTO_LIVE("mtproto-live", "MTProto Live"),
    LIVE_SOCKS5("live-socks5", "Live SOCKS5"),
    LIVE_MTPROTO("live-mtproto", "Live MTProto"),
    MTPROTO("mtproto", "MTProto Mock"),
    MTPROTO_FAKETLS("mtproto-faketls", "FakeTLS Mock");

    val isSocks5: Boolean
        get() = this == SOCKS5 || this == SOCKS5_LIVE || this == LIVE_SOCKS5

    val isLiveSession: Boolean
        get() = this == LIVE_SOCKS5 || this == LIVE_MTPROTO
}

data class LiveSessionStatus(
    val proto: String,
    val host: String,
    val port: Int,
    val secret: String = "",
    val tgLink: String = "",
    val upMb: Double = 0.0,
    val downMb: Double = 0.0,
    val mbps: Double = 0.0,
    val activeConns: Int = 0,
    val totalConns: Int = 0,
    val cpuPct: Double = 0.0,
    val rssMb: Double = 0.0,
    val p50Ms: Double = 0.0
)

fun EngineProfile.supportedExternalProtos(): Set<ExternalProto> = when (type) {
    EngineType.BUILTIN -> setOf(
        ExternalProto.MTPROTO_LIVE,
        ExternalProto.SOCKS5_LIVE,
        ExternalProto.SOCKS5,
        ExternalProto.LIVE_SOCKS5,
        ExternalProto.LIVE_MTPROTO
    )
    EngineType.MIRRLY_INTERNAL, EngineType.MIRRLY_CFFI, EngineType.EXTERNAL_CFFI -> {
        if (cffiExports.any { it == "StartSocks5Proxy" }) {
            setOf(
                ExternalProto.MTPROTO_LIVE,
                ExternalProto.SOCKS5_LIVE,
                ExternalProto.SOCKS5,
                ExternalProto.LIVE_SOCKS5,
                ExternalProto.LIVE_MTPROTO
            )
        } else {
            setOf(ExternalProto.MTPROTO_LIVE, ExternalProto.LIVE_MTPROTO)
        }
    }
    EngineType.CLI_ELF -> {
        val fam = detectedFamily.lowercase()
        val tpl = cliTemplate.lowercase()
        val nm = name.lowercase()
        when {
            fam == "tg-ws-proxy-go" || tpl.contains("-mode ") -> setOf(
                ExternalProto.MTPROTO_LIVE,
                ExternalProto.SOCKS5_LIVE,
                ExternalProto.SOCKS5,
                ExternalProto.LIVE_SOCKS5,
                ExternalProto.LIVE_MTPROTO
            )
            fam == "tg-ws-proxy-rs" || nm.contains("tg-ws-proxy-rs") || nm.contains("tg_ws_proxy_rs") ->
                setOf(ExternalProto.MTPROTO_LIVE, ExternalProto.LIVE_MTPROTO)
            else -> ExternalProto.entries.toSet()
        }
    }
    EngineType.ATTACH -> ExternalProto.entries.toSet()
    EngineType.JNI_ONLY -> emptySet()
}

fun commonExternalProtos(targets: List<EngineProfile>): Set<ExternalProto> {
    val runnable = targets.filter { it.type.isRunnable }
    if (runnable.isEmpty()) return ExternalProto.entries.toSet()
    return runnable
        .map { it.supportedExternalProtos() }
        .reduce { acc, set -> acc intersect set }
        .ifEmpty { setOf(ExternalProto.MTPROTO_LIVE) }
}

fun pickBestExternalProto(current: ExternalProto, targets: List<EngineProfile>): ExternalProto {
    val common = commonExternalProtos(targets)
    if (current in common) return current
    val prefOrder = listOf(
        ExternalProto.MTPROTO_LIVE,
        ExternalProto.SOCKS5_LIVE,
        ExternalProto.LIVE_SOCKS5,
        ExternalProto.LIVE_MTPROTO,
        ExternalProto.SOCKS5,
        ExternalProto.MTPROTO,
        ExternalProto.MTPROTO_FAKETLS
    )
    return prefOrder.firstOrNull { it in common } ?: current
}

const val MIN_BENCH_DURATION_SECS = 60
const val MAX_LAB_FACTORS = 6
val BENCH_DURATION_PRESETS_SECS = listOf(60, 300, 900, 1800, 3600)

enum class BenchRunMode {
    SINGLE,
    COMPARE,
    CONFIG_LAB
}

enum class LaunchScenario {
    TELEGRAM_AUTO,
    TELEGRAM_LIVE,
    OFFLINE_SPEED,
    MIRRLY_CORE
}

val LAUNCH_MIRRLY_CORE_MODES = listOf(
    BenchMode.ENERGY_SURVIVAL,
    BenchMode.RU_CARRIERS,
    BenchMode.RU_CARRIERS_LIVE,
    BenchMode.ENERGY_SOAK,
    BenchMode.GAUNTLET,
    BenchMode.OFFLINE_BATTERY,
    BenchMode.AB_COMPARE,
    BenchMode.FULL
)

val RU_CARRIER_FILTERS: List<Triple<String, String, String>> = listOf(
    Triple("all", "All 6", "Все 6"),
    Triple("ru_mts", "MTS", "МТС"),
    Triple("ru_megafon", "MegaFon", "МегаФон"),
    Triple("ru_yota", "Yota", "Yota"),
    Triple("ru_beeline", "Beeline", "Билайн"),
    Triple("ru_t2", "T2", "T2"),
    Triple("ru_metro_edge", "Metro", "Метро")
)

data class BenchRunOptions(
    val multiMode: Boolean = false,
    val selectedEngineIds: List<String> = listOf("builtin"),
    val useInternalMode: Boolean = false,
    val internalMode: BenchMode = BenchMode.ENERGY_SURVIVAL,
    val externalProto: ExternalProto = ExternalProto.MTPROTO_LIVE,
    val durationSecs: Int = MIN_BENCH_DURATION_SECS,
    val concurrency: Int = 4,
    val workerThreads: Int = 0,
    val injectRttMs: Int = 4,
    val secret: String = "dd00112233445566778899aabbccddeeff",
    val socksAuth: String = "",
    val liveDomain: String = "",
    val offlineConfirmed: Boolean = false,
    val includeMicro: Boolean = true,
    val includeLiveProbe: Boolean = false,
    val runMode: BenchRunMode = if (multiMode) BenchRunMode.COMPARE else BenchRunMode.SINGLE,
    val labDomain: LabDomain = LabDomain.OFFLINE_CORE,
    val selectedLabFactorIds: Set<String> = emptySet(),
    val carrierProfile: String = "all"
) {
    val duelMode: Boolean get() = runMode == BenchRunMode.COMPARE
    val slotAId: String get() = selectedEngineIds.firstOrNull() ?: "builtin"
    val slotBId: String get() = selectedEngineIds.getOrNull(1).orEmpty()
}

fun resolveLaunchScenario(
    options: BenchRunOptions,
    allSupportInternal: Boolean
): LaunchScenario {
    if (options.useInternalMode && allSupportInternal) {
        return LaunchScenario.MIRRLY_CORE
    }
    return when (options.externalProto) {
        ExternalProto.LIVE_SOCKS5, ExternalProto.LIVE_MTPROTO -> LaunchScenario.TELEGRAM_LIVE
        ExternalProto.SOCKS5 -> LaunchScenario.OFFLINE_SPEED
        ExternalProto.MTPROTO_LIVE, ExternalProto.SOCKS5_LIVE,
        ExternalProto.MTPROTO, ExternalProto.MTPROTO_FAKETLS -> LaunchScenario.TELEGRAM_AUTO
    }
}

fun applyLaunchScenario(
    options: BenchRunOptions,
    scenario: LaunchScenario,
    targets: List<EngineProfile>
): BenchRunOptions {
    val common = commonExternalProtos(targets)
    val safeDur = options.durationSecs.coerceAtLeast(MIN_BENCH_DURATION_SECS)
    return when (scenario) {
        LaunchScenario.TELEGRAM_AUTO -> {
            val proto = when {
                options.externalProto == ExternalProto.SOCKS5_LIVE && ExternalProto.SOCKS5_LIVE in common ->
                    ExternalProto.SOCKS5_LIVE
                ExternalProto.MTPROTO_LIVE in common -> ExternalProto.MTPROTO_LIVE
                ExternalProto.SOCKS5_LIVE in common -> ExternalProto.SOCKS5_LIVE
                else -> pickBestExternalProto(ExternalProto.MTPROTO_LIVE, targets)
            }
            options.copy(useInternalMode = false, externalProto = proto, durationSecs = safeDur)
        }
        LaunchScenario.TELEGRAM_LIVE -> {
            val proto = when {
                options.externalProto == ExternalProto.LIVE_MTPROTO && ExternalProto.LIVE_MTPROTO in common ->
                    ExternalProto.LIVE_MTPROTO
                ExternalProto.LIVE_SOCKS5 in common -> ExternalProto.LIVE_SOCKS5
                ExternalProto.LIVE_MTPROTO in common -> ExternalProto.LIVE_MTPROTO
                else -> pickBestExternalProto(ExternalProto.LIVE_SOCKS5, targets)
            }
            val nextDur = if (options.externalProto.isLiveSession) safeDur else maxOf(safeDur, 300)
            options.copy(
                useInternalMode = false,
                externalProto = proto,
                durationSecs = nextDur
            )
        }
        LaunchScenario.OFFLINE_SPEED -> options.copy(
            useInternalMode = false,
            externalProto = ExternalProto.SOCKS5,
            durationSecs = safeDur
        )
        LaunchScenario.MIRRLY_CORE -> options.copy(
            useInternalMode = true,
            internalMode = if (options.internalMode == BenchMode.QUICK) BenchMode.ENERGY_SURVIVAL else options.internalMode,
            durationSecs = safeDur
        )
    }
}

fun EngineProfile.supportsLabOffline(): Boolean =
    ExternalProto.SOCKS5 in supportedExternalProtos()

fun EngineProfile.supportsConfigLab(): Boolean =
    type.isRunnable &&
        type != EngineType.ATTACH &&
        (buildDefaultLabFactors(this, LabDomain.OFFLINE_CORE).isNotEmpty() ||
            buildDefaultLabFactors(this, LabDomain.LIVE_TELEGRAM).isNotEmpty())

fun resolveEffectiveLabDomain(engine: EngineProfile, requested: LabDomain): LabDomain =
    if (requested == LabDomain.OFFLINE_CORE && !engine.supportsLabOffline()) {
        LabDomain.LIVE_TELEGRAM
    } else {
        requested
    }

fun sanitizeBenchRunOptions(options: BenchRunOptions, engines: List<EngineProfile>): BenchRunOptions {
    val normalizedMulti = options.runMode == BenchRunMode.COMPARE
    val cleanedLive = if (options.offlineConfirmed && options.includeLiveProbe) false else options.includeLiveProbe
    val cappedIds = if (options.selectedLabFactorIds.size > MAX_LAB_FACTORS) {
        options.selectedLabFactorIds.take(MAX_LAB_FACTORS).toSet()
    } else {
        options.selectedLabFactorIds
    }
    val labTarget = if (options.runMode == BenchRunMode.CONFIG_LAB) {
        engines.firstOrNull { it.id == options.slotAId }
    } else {
        null
    }
    val resolvedDomain = if (labTarget != null) {
        resolveEffectiveLabDomain(labTarget, options.labDomain)
    } else {
        options.labDomain
    }
    return options.copy(
        multiMode = normalizedMulti,
        includeLiveProbe = cleanedLive,
        labDomain = resolvedDomain,
        selectedLabFactorIds = cappedIds
    )
}

fun mergeUniqueCliArgs(baseExtra: String, factorExtra: String): String {
    val baseTokens = baseExtra.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val factorTokens = factorExtra.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (factorTokens.isEmpty()) return baseTokens.joinToString(" ")
    if (baseTokens.isEmpty()) return factorTokens.joinToString(" ")

    val fFlag = factorTokens.firstOrNull()?.takeIf { it.startsWith("-") }
    if (fFlag == null) {
        return (baseTokens + factorTokens).joinToString(" ")
    }
    val fFlagKey = fFlag.substringBefore('=').lowercase()
    val factorTakesVal = factorTokens.size >= 2 && !factorTokens[1].startsWith("-")
    val cleanedBase = mutableListOf<String>()
    var i = 0
    while (i < baseTokens.size) {
        val tok = baseTokens[i]
        val tokKey = tok.substringBefore('=').lowercase()
        if (tokKey == fFlagKey) {
            if (!tok.contains('=') && factorTakesVal && i + 1 < baseTokens.size && !baseTokens[i + 1].startsWith("-")) {
                i += 2
            } else {
                i += 1
            }
            continue
        }
        cleanedBase += tok
        i += 1
    }
    return (cleanedBase + factorTokens).joinToString(" ")
}

fun resolveReportDiscipline(rep: BenchReport): String {
    val h = rep.binaryMeta.harnessMode.lowercase()
    val m = rep.mode.lowercase()
    val joined = "$h $m"
    return when {
        "live-socks5" in joined || "live-mtproto" in joined || "live_session" in joined -> "live_telegram"
        "mtproto-live" in joined || "socks5-live" in joined -> "telegram_dc"
        "external_pid_socks5" in h || (m == "socks5" && "live" !in h) -> "offline_socks5"
        else -> "mirrly_core"
    }
}

fun resolveSubtitleDiscipline(subtitle: String): String {
    val s = subtitle.lowercase()
    return when {
        "live-socks5" in s || "live-mtproto" in s -> "live_telegram"
        "mtproto-live" in s || "socks5-live" in s -> "telegram_dc"
        "socks5" in s -> "offline_socks5"
        else -> "mirrly_core"
    }
}

fun hasMixedDisciplines(entries: List<NamedReport>): Boolean {
    if (entries.size < 2) return false
    return entries.map { resolveReportDiscipline(it.report) }.toSet().size > 1
}

data class PlatformInfo(
    val os: String = "",
    val arch: String = "",
    val cpuCores: Int = 0,
    val workerThreads: Int = 0,
    val isAndroid: Boolean = true,
    val deviceLabel: String = ""
)

data class BenchSummary(
    val score: Int = 0,
    val peakMbps: Double = 0.0,
    val sustainedMbps: Double = 0.0,
    val chatRps: Double = 0.0,
    val p50Ms: Double = 0.0,
    val p95Ms: Double = 0.0,
    val p99Ms: Double = 0.0,
    val avgEngineCpuPct: Double = 0.0,
    val cpuMsPerMb: Double = 0.0,
    val cpuMsPer1kRpc: Double = 0.0,
    val peakRssMb: Double = 0.0,
    val recoveryTtrMs: Double = 0.0,
    val poolHitRatio: Double = 0.0,
    val throttlingRatio: Double = 1.0,
    val totalErrors: Long = 0L,
    val totalWakeups: Long = 0L,
    val offlineWakeupsPerSec: Double = 0.0,
    val chatStarvationRatio: Double = 1.0,
    val maxRssDeltaMb: Double = 0.0,
    val zombieSocketsTotal: Long = 0L
)

data class TimePoint(
    val tMs: Long = 0L,
    val mbps: Double = 0.0,
    val rps: Double = 0.0,
    val cpuPct: Double = 0.0,
    val rssMb: Double = 0.0,
    val p99Ms: Double = 0.0
)

data class MicroResult(
    val name: String,
    val category: String,
    val iterations: Long,
    val throughputMbps: Double?,
    val nsPerOp: Double,
    val p50Ns: Double = 0.0,
    val p99Ns: Double = 0.0,
    val opsPerSec: Double = 0.0
)

data class ScenarioResult(
    val id: String,
    val label: String,
    val transport: String,
    val uplink: String,
    val durationMs: Long,
    val throughputMbps: Double,
    val rps: Double,
    val latencyP50Ms: Double,
    val latencyP95Ms: Double,
    val latencyP99Ms: Double,
    val engineCpuMs: Double,
    val engineCpuPct: Double,
    val cpuMsPerMb: Double,
    val wakeups: Long,
    val errors: Long,
    val recoveryTtrMs: Double?,
    val poolHits: Long,
    val poolMisses: Long,
    val rssMb: Double,
    val bytesTx: Long = 0L,
    val bytesRx: Long = 0L,
    val latencyP999Ms: Double = 0.0,
    val latencyMaxMs: Double = 0.0,
    val rssDeltaMb: Double = 0.0,
    val activeTasksLeaked: Long = 0L,
    val wakeupRatePerSec: Double = 0.0,
    val timeseries: List<TimePoint> = emptyList()
)

data class AbComparison(
    val title: String,
    val baselineId: String,
    val variantId: String,
    val speedDeltaPct: Double,
    val p99DeltaPct: Double,
    val cpuPerMbDeltaPct: Double,
    val verdict: String
)

data class LiveProbeSnapshot(
    val mode: Int,
    val domain: String,
    val alive: Boolean,
    val rttMs: Long,
    val colo: String,
    val stage: String,
    val failure: String,
    val sampleCount: Int = 0,
    val successCount: Int = 0,
    val minRttMs: Long = 0L,
    val maxRttMs: Long = 0L,
    val jitterMs: Double = 0.0
)

data class DomainFlowMetrics(
    val domain: String,
    val role: String,
    val packetsOk: Long,
    val faultsInjected: Long,
    val failovers: Long,
    val avgRttMs: Double,
    val sharePct: Double
)

data class DiagnosticItem(
    val id: String,
    val severity: String,
    val title: String,
    val detail: String,
    val metricValue: Double,
    val threshold: Double
)

data class BinaryMeta(
    val path: String = "",
    val sha256: String = "",
    val harnessMode: String = "",
    val exportedCffiCount: Int = 0,
    val supportsInternalBench: Boolean = false
)

data class ProcessMetrics(
    val osCpuUserMs: Double = 0.0,
    val osCpuKernelMs: Double = 0.0,
    val osCpuTotalMs: Double = 0.0,
    val peakRssMb: Double = 0.0,
    val voluntaryCtxtSwitches: Long = 0L,
    val nonvoluntaryCtxtSwitches: Long = 0L
) {
    val totalCtxtSwitches: Long get() = voluntaryCtxtSwitches + nonvoluntaryCtxtSwitches
}

data class DeviceHardwareMetrics(
    val socTempStartC: Double = 0.0,
    val socTempEndC: Double = 0.0,
    val socTempDeltaC: Double = 0.0,
    val modemTempStartC: Double = 0.0,
    val modemTempEndC: Double = 0.0,
    val modemTempDeltaC: Double = 0.0,
    val pmicTempStartC: Double = 0.0,
    val pmicTempEndC: Double = 0.0,
    val pmicTempDeltaC: Double = 0.0,
    val batteryTempStartC: Double = 0.0,
    val batteryTempEndC: Double = 0.0,
    val batteryTempDeltaC: Double = 0.0,
    val avgCpuFreqStartMhz: Double = 0.0,
    val avgCpuFreqEndMhz: Double = 0.0,
    val chargeDeltaUah: Long = 0L,
    val batteryVoltageMv: Int = 0,
    val batteryLevelPct: Int = 0,
    val isCharging: Boolean = false
)

data class EnergyBreakdown(
    val activeCryptoIoMj: Double = 0.0,
    val wakeupOverheadMj: Double = 0.0,
    val handshakeChurnMj: Double = 0.0,
    val sleepQuiescenceMj: Double = 0.0,
    val totalSessionMj: Double = 0.0
)

data class QosTierSnapshot(
    val qosLevel: Int,
    val label: String,
    val throughputMbps: Double,
    val rps: Double,
    val p99Ms: Double,
    val cpuPct: Double,
    val cpuMsPerMb: Double,
    val wakeupsPerSec: Double,
    val estPowerMw: Double,
    val deliveryPct: Double
)

data class EnergySurvivalReport(
    val energyScore: Int = 0,
    val survivalScore: Int = 0,
    val packetDeliveryPct: Double = 0.0,
    val packetsSent: Long = 0L,
    val packetsVerified: Long = 0L,
    val packetsDropped: Long = 0L,
    val flowseal4DomainBalancePct: Double = 0.0,
    val screenWakeSurvivalPct: Double = 0.0,
    val wakeFirstByteP50Ms: Double = 0.0,
    val wakeFirstByteP99Ms: Double = 0.0,
    val zombieSocketsCaught: Long = 0L,
    val staleReconnectionsPrevented: Long = 0L,
    val energyMjPerMb: Double = 0.0,
    val energyMjPer1kRpc: Double = 0.0,
    val estMahPer100Mb: Double = 0.0,
    val activePowerMw: Double = 0.0,
    val idleSleepPowerMw: Double = 0.0,
    val modemTailPowerMw: Double = 0.0,
    val sleepWakeupsPerSec: Double = 0.0,
    val sleepCpuPct: Double = 0.0,
    val qosCpuReductionPct: Double = 0.0,
    val qosPowerReductionPct: Double = 0.0,
    val thermalHeadroomScore: Int = 0,
    val thermalHeatIndex: Double = 0.0,
    val autoQosLevelAt42c: Int = 0,
    val breakdown: EnergyBreakdown = EnergyBreakdown(),
    val qosTiers: List<QosTierSnapshot> = emptyList(),
    val domainFlows: List<DomainFlowMetrics> = emptyList(),
    val cryptoCpuNsPerKb: Double = 0.0,
    val ctxSwitchesPerSec: Double = 0.0
)

data class CarrierRunMetrics(
    val id: String,
    val name: String,
    val operatorGroup: String,
    val survivalScore: Int,
    val verdict: String,
    val packetDeliveryPct: Double,
    val packetsSent: Long,
    val packetsVerified: Long,
    val packetsDropped: Long,
    val baselineP50Ms: Double,
    val loadedP99Ms: Double,
    val bufferbloatRatio: Double,
    val throughputMbps: Double,
    val dpiUnsplitBlocked: Boolean,
    val dpiSplitBypassed: Boolean,
    val dpiEvasionPass: Boolean,
    val cgnatZombiesInjected: Long,
    val cgnatRecoveryPct: Double,
    val ipv6FailoverMs: Double,
    val handoverTtrMs: Double,
    val rrcWakeups: Long,
    val modemRadioTailMw: Double,
    val engineCpuPct: Double,
    val rssMb: Double,
    val faultsInjected: Long
)

data class CarrierSimReport(
    val profileFilter: String = "all",
    val modeKind: String = "local_mock",
    val liveTarget: String? = null,
    val liveWifiBaselineRttMs: Double = 0.0,
    val overallSurvivalScore: Int = 0,
    val carriersPassed: Int = 0,
    val carriersWarn: Int = 0,
    val carriersFailed: Int = 0,
    val carriers: List<CarrierRunMetrics> = emptyList()
)

data class BenchReport(
    val schemaVersion: Int = 3,
    val engineVersion: String = "",
    val startedAtUnixMs: Long = 0L,
    val totalDurationMs: Long = 0L,
    val mode: String = "quick",
    val injectRttMs: Int = 0,
    val platform: PlatformInfo = PlatformInfo(),
    val summary: BenchSummary = BenchSummary(),
    val microResults: List<MicroResult> = emptyList(),
    val scenarios: List<ScenarioResult> = emptyList(),
    val abComparisons: List<AbComparison> = emptyList(),
    val liveProbes: List<LiveProbeSnapshot> = emptyList(),
    val diagnostics: List<DiagnosticItem> = emptyList(),
    val hardwareOfflineVerified: Boolean = false,
    val binaryMeta: BinaryMeta = BinaryMeta(),
    val processMetrics: ProcessMetrics? = null,
    val deviceHardware: DeviceHardwareMetrics? = null,
    val energySurvival: EnergySurvivalReport? = null,
    val carrierSim: CarrierSimReport? = null,
    val rawJson: String = "",
    val effectiveSettings: Map<String, String> = emptyMap(),
    val autopilotModeName: String = "",
    val autopilotDiagnosis: String = "",
    val emergencyRescueApplied: Boolean = false,
    val emergencyRescueReason: String = "",
    val emergencyRescueActions: List<String> = emptyList(),
    val emergencyRescueRecovered: Boolean = false,
    val planeNetworkOnline: Boolean? = null,
    val planeChatsOk: Boolean? = null,
    val planeMediaOk: Boolean? = null,
    val planeChatsAlive: Int = 0,
    val planeMediaAlive: Int = 0,
    val runtimeEscalationAttempts: Int = 0
)

data class HistoryEntryMeta(
    val label: String,
    val path: String,
    val score: Int,
    val deliveryPct: Double = 0.0,
    val mjPerMb: Double = 0.0
)

data class HistoryRunItem(
    val id: String,
    val timestampMs: Long,
    val title: String,
    val subtitle: String,
    val isDuel: Boolean,
    val pathA: String,
    val pathB: String?,
    val scoreA: Int,
    val scoreB: Int?,
    val deliveryA: Double,
    val mjPerMbA: Double,
    val entries: List<HistoryEntryMeta> = emptyList()
)

data class NamedReport(
    val label: String,
    val report: BenchReport
)

data class ActiveReportBundle(
    val entries: List<NamedReport>,
    val logTail: String = "",
    val displayTitle: String = "",
    val skippedNotes: List<String> = emptyList()
) {
    constructor(
        reportA: BenchReport,
        reportB: BenchReport? = null,
        logTail: String = "",
        displayTitle: String = "",
        skippedNotes: List<String> = emptyList()
    ) : this(
        entries = buildList {
            val titles = if (displayTitle.contains(" vs ")) {
                displayTitle.split(" vs ", limit = 2).map { it.trim() }
            } else {
                listOf(displayTitle.trim())
            }
            val lblA = resolveEntryDisplayLabel(reportA, titles.getOrNull(0).orEmpty(), "Slot 1")
            add(NamedReport(lblA, reportA))
            if (reportB != null) {
                val lblB = resolveEntryDisplayLabel(reportB, titles.getOrNull(1).orEmpty(), "Slot 2")
                val finalA = if (lblA == lblB) "$lblA (#1)" else lblA
                val finalB = if (lblA == lblB) "$lblB (#2)" else lblB
                clear()
                add(NamedReport(finalA, reportA))
                add(NamedReport(finalB, reportB))
            }
        },
        logTail = logTail,
        displayTitle = displayTitle,
        skippedNotes = skippedNotes
    )

    val reportA: BenchReport get() = entries.first().report
    val reportB: BenchReport? get() = entries.getOrNull(1)?.report
}

fun resolveEntryDisplayLabel(rep: BenchReport, fallbackTitle: String, slotFallback: String): String {
    val dev = rep.platform.deviceLabel.trim()
    if (dev.isNotEmpty() && !dev.equals("android aarch64", ignoreCase = true)) {
        return dev
    }
    if (fallbackTitle.isNotBlank()) return fallbackTitle
    val file = rep.binaryMeta.path.substringAfterLast('/').substringBeforeLast('.').trim()
    return file.ifBlank { dev.ifBlank { slotFallback } }
}

fun dedupeNamedReports(raw: List<NamedReport>): List<NamedReport> {
    val counts = raw.groupingBy { it.label }.eachCount()
    val seen = mutableMapOf<String, Int>()
    return raw.map { item ->
        if ((counts[item.label] ?: 0) > 1) {
            val n = (seen[item.label] ?: 0) + 1
            seen[item.label] = n
            item.copy(label = "${item.label} (#$n)")
        } else {
            item
        }
    }
}


data class CliFlagSpec(
    val flag: String,
    val shortFlag: String = "",
    val takesValue: Boolean = false,
    val description: String = ""
)

data class CliProbeResult(
    val ok: Boolean,
    val exitCode: Int,
    val output: String,
    val parsedFlags: List<CliFlagSpec> = emptyList()
)

data class EngineKnobSchema(
    val key: String,
    val kind: String,
    val labelRu: String,
    val labelEn: String,
    val autopilotManaged: Boolean = false,
    val defaultValue: String = "",
    val options: List<String> = emptyList(),
    val minInt: Int = 0,
    val maxInt: Int = 0
)

enum class LabDomain {
    OFFLINE_CORE,
    LIVE_TELEGRAM
}

data class LabFactorSpec(
    val id: String,
    val labelRu: String,
    val labelEn: String,
    val domain: LabDomain,
    val overrides: Map<String, String> = emptyMap(),
    val extraCliArgs: String = ""
)

data class LabFactorDelta(
    val factorLabel: String,
    val settingSummary: String,
    val scoreDelta: Int,
    val throughputDeltaPct: Double,
    val p99DeltaPct: Double,
    val cpuDeltaPct: Double,
    val deliveryDeltaPct: Double,
    val recommended: Boolean,
    val overrides: Map<String, String> = emptyMap(),
    val rssDeltaPct: Double = 0.0,
    val energyDeltaPct: Double = 0.0,
    val socTempDeltaC: Double = 0.0,
    val extraCliArgs: String = ""
)

data class MirrlyGapFinding(
    val metricLabel: String,
    val mirrlyValue: String,
    val leaderLabel: String,
    val leaderValue: String,
    val isMirrlyStrength: Boolean,
    val detail: String
)

fun allMirrlyLabFactors(): List<LabFactorSpec> = listOf(
    LabFactorSpec(
        id = "thr_2",
        labelRu = "Потоки 2",
        labelEn = "Threads 2",
        domain = LabDomain.OFFLINE_CORE,
        overrides = mapOf("worker_threads" to "2")
    ),
    LabFactorSpec(
        id = "thr_4",
        labelRu = "Потоки 4",
        labelEn = "Threads 4",
        domain = LabDomain.OFFLINE_CORE,
        overrides = mapOf("worker_threads" to "4")
    ),
    LabFactorSpec(
        id = "qos_1",
        labelRu = "QoS 1 Баланс",
        labelEn = "QoS 1 Balanced",
        domain = LabDomain.OFFLINE_CORE,
        overrides = mapOf("battery_qos_level" to "1")
    ),
    LabFactorSpec(
        id = "qos_2",
        labelRu = "QoS 2 Эко",
        labelEn = "QoS 2 Eco",
        domain = LabDomain.OFFLINE_CORE,
        overrides = mapOf("battery_qos_level" to "2")
    ),
    LabFactorSpec(
        id = "nodelay_off",
        labelRu = "Без TCP NoDelay",
        labelEn = "TCP NoDelay Off",
        domain = LabDomain.OFFLINE_CORE,
        overrides = mapOf("autopilot_mode" to "0", "tcp_nodelay" to "false")
    ),
    LabFactorSpec(
        id = "buf_256",
        labelRu = "Буфер 256 КБ",
        labelEn = "Buffer 256 KB",
        domain = LabDomain.OFFLINE_CORE,
        overrides = mapOf("autopilot_mode" to "0", "socket_buffer_ceiling" to "262144")
    ),
    LabFactorSpec(
        id = "ap_off",
        labelRu = "Автопилот Выкл",
        labelEn = "AutoPilot Off",
        domain = LabDomain.LIVE_TELEGRAM,
        overrides = mapOf("autopilot_mode" to "0")
    ),
    LabFactorSpec(
        id = "ap_rescue",
        labelRu = "Режим Аварийный",
        labelEn = "Emergency Rescue",
        domain = LabDomain.LIVE_TELEGRAM,
        overrides = mapOf("autopilot_mode" to "2")
    ),
    LabFactorSpec(
        id = "tls_split",
        labelRu = "Фрагментация TLS",
        labelEn = "TLS Split",
        domain = LabDomain.LIVE_TELEGRAM,
        overrides = mapOf(
            "autopilot_mode" to "0",
            "tls_client_hello_split" to "true",
            "tls_split_all_domains" to "true"
        )
    ),
    LabFactorSpec(
        id = "tls_pad",
        labelRu = "TLS Padding",
        labelEn = "TLS Padding",
        domain = LabDomain.LIVE_TELEGRAM,
        overrides = mapOf("autopilot_mode" to "0", "tls_record_padding" to "true")
    ),
    LabFactorSpec(
        id = "flowseal_off",
        labelRu = "Без Flowseal DC",
        labelEn = "Flowseal DC Off",
        domain = LabDomain.LIVE_TELEGRAM,
        overrides = mapOf("autopilot_mode" to "0", "flowseal_per_dc_enabled" to "false")
    ),
    LabFactorSpec(
        id = "http_rescue",
        labelRu = "HTTP/80 Резерв",
        labelEn = "HTTP/80 Fallback",
        domain = LabDomain.LIVE_TELEGRAM,
        overrides = mapOf("autopilot_mode" to "0", "ws_http_fallback" to "true")
    ),
    LabFactorSpec(
        id = "ip_v4_only",
        labelRu = "IPv4 только",
        labelEn = "IPv4 Only",
        domain = LabDomain.LIVE_TELEGRAM,
        overrides = mapOf("autopilot_mode" to "0", "ip_family_preference" to "IPV4_ONLY")
    ),
    LabFactorSpec(
        id = "tls_multisplit",
        labelRu = "TLS Multisplit",
        labelEn = "TLS Multisplit",
        domain = LabDomain.LIVE_TELEGRAM,
        overrides = mapOf(
            "autopilot_mode" to "0",
            "tls_split_mode" to "multisplit",
            "tls_record_fragment" to "true"
        )
    )
)

fun allKnownLabFactors(): List<LabFactorSpec> = allMirrlyLabFactors() + listOf(
    LabFactorSpec(
        id = "cffi_tls_on",
        labelRu = "TLS Вкл",
        labelEn = "TLS On",
        domain = LabDomain.LIVE_TELEGRAM,
        overrides = mapOf("tls_enabled" to "true")
    ),
    LabFactorSpec(
        id = "cffi_tls_off",
        labelRu = "TLS Выкл",
        labelEn = "TLS Off",
        domain = LabDomain.LIVE_TELEGRAM,
        overrides = mapOf("tls_enabled" to "false")
    ),
    LabFactorSpec(
        id = "cffi_flowseal_off",
        labelRu = "Flowseal DC Выкл",
        labelEn = "Flowseal DC Off",
        domain = LabDomain.LIVE_TELEGRAM,
        overrides = mapOf("flowseal_per_dc_enabled" to "false")
    ),
    LabFactorSpec(
        id = "cffi_pool_4",
        labelRu = "Пул 4",
        labelEn = "Pool 4",
        domain = LabDomain.OFFLINE_CORE,
        overrides = mapOf("mtproto_pool_size" to "4")
    ),
    LabFactorSpec(
        id = "cffi_qos_1",
        labelRu = "QoS 1",
        labelEn = "QoS 1",
        domain = LabDomain.OFFLINE_CORE,
        overrides = mapOf("battery_qos_level" to "1")
    )
)

fun buildDefaultLabFactors(engine: EngineProfile, domain: LabDomain): List<LabFactorSpec> {
    if (engine.supportsSettingsJson || engine.type == EngineType.BUILTIN || engine.type == EngineType.MIRRLY_INTERNAL) {
        return allMirrlyLabFactors().filter { it.domain == domain }
    }
    if (engine.type == EngineType.CLI_ELF) {
        val list = mutableListOf<LabFactorSpec>()
        val tplLower = engine.cliTemplate.lowercase()
        for (spec in engine.discoveredCliFlags) {
            if (list.size >= MAX_LAB_FACTORS) break
            val tok = spec.flag.ifBlank { spec.shortFlag }.trim()
            if (tok.isBlank()) continue
            val low = tok.lowercase()
            if (low == "--host" || low == "-host" || low == "--port" || low == "-port" ||
                low == "--secret" || low == "-secret" || low in tplLower
            ) {
                continue
            }
            if (!spec.takesValue) {
                val safeBool = "tls" in low || "split" in low || "nodelay" in low ||
                    "quiet" in low || "pad" in low || "ipv4" in low || "http" in low || "fast" in low
                if (safeBool) {
                    list += LabFactorSpec(
                        id = "cli_${low.trimStart('-')}",
                        labelRu = "Флаг $tok",
                        labelEn = "Flag $tok",
                        domain = domain,
                        extraCliArgs = tok
                    )
                }
            } else if ("worker" in low || "thread" in low || low == "-w") {
                list += LabFactorSpec(
                    id = "cli_${low.trimStart('-')}_2",
                    labelRu = "$tok 2",
                    labelEn = "$tok 2",
                    domain = domain,
                    extraCliArgs = "$tok 2"
                )
            } else if ("pool" in low || "conn" in low) {
                list += LabFactorSpec(
                    id = "cli_${low.trimStart('-')}_4",
                    labelRu = "$tok 4",
                    labelEn = "$tok 4",
                    domain = domain,
                    extraCliArgs = "$tok 4"
                )
            }
        }
        return list
    }
    val exports = (engine.cffiExports + engine.allSettingsExports).toSet()
    val list = mutableListOf<LabFactorSpec>()
    if ("SetTlsEnabled" in exports) {
        list += LabFactorSpec(
            id = "cffi_tls_on",
            labelRu = "TLS Вкл",
            labelEn = "TLS On",
            domain = domain,
            overrides = mapOf("tls_enabled" to "true")
        )
        list += LabFactorSpec(
            id = "cffi_tls_off",
            labelRu = "TLS Выкл",
            labelEn = "TLS Off",
            domain = domain,
            overrides = mapOf("tls_enabled" to "false")
        )
    }
    if ("SetFlowsealPerDcEnabled" in exports && domain == LabDomain.LIVE_TELEGRAM) {
        list += LabFactorSpec(
            id = "cffi_flowseal_off",
            labelRu = "Flowseal DC Выкл",
            labelEn = "Flowseal DC Off",
            domain = domain,
            overrides = mapOf("flowseal_per_dc_enabled" to "false")
        )
    }
    if ("SetPoolSize" in exports) {
        list += LabFactorSpec(
            id = "cffi_pool_4",
            labelRu = "Пул 4",
            labelEn = "Pool 4",
            domain = domain,
            overrides = mapOf("mtproto_pool_size" to "4")
        )
    }
    if ("SetBatteryQoSLevel" in exports) {
        list += LabFactorSpec(
            id = "cffi_qos_1",
            labelRu = "QoS 1",
            labelEn = "QoS 1",
            domain = domain,
            overrides = mapOf("battery_qos_level" to "1")
        )
    }
    return list
}

fun computeLabDeltas(
    baseline: NamedReport,
    entries: List<NamedReport>,
    factors: List<LabFactorSpec> = emptyList()
): List<LabFactorDelta> {
    if (entries.size < 2) return emptyList()
    val pool = factors.ifEmpty { allKnownLabFactors() }
    val baseSum = baseline.report.summary
    val baseEs = baseline.report.energySurvival
    val baseDelivery = baseEs?.packetDeliveryPct
    val baseEnergy = baseEs?.energyMjPerMb?.takeIf { it > 0.0 } ?: baseEs?.activePowerMw ?: 0.0

    fun safePctDelta(cur: Double, base: Double): Double {
        if (!cur.isFinite() || !base.isFinite() || kotlin.math.abs(base) < 1e-6) return 0.0
        return (((cur - base) / base) * 100.0).coerceIn(-999.9, 999.9)
    }

    return entries.drop(1).map { entry ->
        val factor = pool.firstOrNull {
            it.labelRu == entry.label || it.labelEn == entry.label
        }
        val curSum = entry.report.summary
        val curEs = entry.report.energySurvival
        val scoreDelta = curSum.score - baseSum.score
        val thrDelta = if (baseSum.sustainedMbps > 0.05) {
            safePctDelta(curSum.sustainedMbps, baseSum.sustainedMbps)
        } else {
            safePctDelta(curSum.chatRps, baseSum.chatRps)
        }
        val p99Delta = safePctDelta(curSum.p99Ms, baseSum.p99Ms)
        val cpuDelta = safePctDelta(curSum.cpuMsPerMb, baseSum.cpuMsPerMb)
        val rssDelta = safePctDelta(curSum.peakRssMb, baseSum.peakRssMb)
        val curEnergy = curEs?.energyMjPerMb?.takeIf { it > 0.0 } ?: curEs?.activePowerMw ?: 0.0
        val energyDelta = if (baseEnergy > 0.0 && curEnergy > 0.0) {
            safePctDelta(curEnergy, baseEnergy)
        } else {
            0.0
        }
        val socDeltaC = entry.report.deviceHardware?.socTempDeltaC ?: 0.0
        val curDelivery = curEs?.packetDeliveryPct
        val delivDelta = if (baseDelivery != null && curDelivery != null && baseDelivery.isFinite() && curDelivery.isFinite()) {
            (curDelivery - baseDelivery).coerceIn(-100.0, 100.0)
        } else {
            0.0
        }
        val ov = factor?.overrides ?: emptyMap()
        val cliExtra = factor?.extraCliArgs.orEmpty()
        val summaryTxt = when {
            ov.isNotEmpty() -> ov.entries.joinToString(", ") { "${it.key}=${it.value}" }
            cliExtra.isNotBlank() -> cliExtra
            else -> entry.label
        }
        val rec = (scoreDelta > 0 || (scoreDelta == 0 && (delivDelta > 0.5 || cpuDelta <= -5.0 || p99Delta <= -8.0))) &&
            delivDelta >= -1.0

        LabFactorDelta(
            factorLabel = entry.label,
            settingSummary = summaryTxt,
            scoreDelta = scoreDelta,
            throughputDeltaPct = thrDelta,
            p99DeltaPct = p99Delta,
            cpuDeltaPct = cpuDelta,
            deliveryDeltaPct = delivDelta,
            recommended = rec,
            overrides = ov,
            rssDeltaPct = rssDelta,
            energyDeltaPct = energyDelta,
            socTempDeltaC = socDeltaC,
            extraCliArgs = cliExtra
        )
    }
}

fun computeMirrlyGapFindings(entries: List<NamedReport>, ru: Boolean): List<MirrlyGapFinding> {
    if (entries.size < 2) return emptyList()
    val firstLbl = entries.first().label
    if (firstLbl.startsWith("База") || firstLbl.startsWith("Baseline")) return emptyList()

    val mirrlyEntry = entries.firstOrNull {
        it.label.contains("mirrly", ignoreCase = true) || it.report.effectiveSettings.isNotEmpty()
    } ?: return emptyList()
    val competitors = entries.filter { it !== mirrlyEntry }
    if (competitors.isEmpty()) return emptyList()

    val out = mutableListOf<MirrlyGapFinding>()
    val mSum = mirrlyEntry.report.summary
    val mEs = mirrlyEntry.report.energySurvival

    fun fmt1(v: Double) = String.format(java.util.Locale.US, "%.1f", v)
    fun fmt2(v: Double) = String.format(java.util.Locale.US, "%.2f", v)

    // 1. Speed (Sustained Mbps or Chat RPS)
    if (mSum.sustainedMbps > 0.05 || competitors.any { it.report.summary.sustainedMbps > 0.05 }) {
        val bestAll = entries.maxByOrNull { it.report.summary.sustainedMbps }!!
        val bestComp = competitors.maxByOrNull { it.report.summary.sustainedMbps }!!
        if (bestAll === mirrlyEntry && mSum.sustainedMbps > bestComp.report.summary.sustainedMbps * 1.03) {
            out += MirrlyGapFinding(
                metricLabel = if (ru) "Скорость потока" else "Throughput",
                mirrlyValue = "${fmt1(mSum.sustainedMbps)} Mbps",
                leaderLabel = bestComp.label,
                leaderValue = "${fmt1(bestComp.report.summary.sustainedMbps)} Mbps",
                isMirrlyStrength = true,
                detail = if (ru) "mirrlyengine быстрее всех в потоке" else "mirrlyengine leads sustained throughput"
            )
        } else if (bestAll !== mirrlyEntry && bestAll.report.summary.sustainedMbps > mSum.sustainedMbps * 1.05) {
            out += MirrlyGapFinding(
                metricLabel = if (ru) "Скорость потока" else "Throughput",
                mirrlyValue = "${fmt1(mSum.sustainedMbps)} Mbps",
                leaderLabel = bestAll.label,
                leaderValue = "${fmt1(bestAll.report.summary.sustainedMbps)} Mbps",
                isMirrlyStrength = false,
                detail = if (ru) "Проверь Потоки 2/4, потолок буфера и QoS" else "Check worker_threads, buffer ceiling, and QoS"
            )
        }
    } else if (mSum.chatRps > 0.0 || competitors.any { it.report.summary.chatRps > 0.0 }) {
        val bestAll = entries.maxByOrNull { it.report.summary.chatRps }!!
        val bestComp = competitors.maxByOrNull { it.report.summary.chatRps }!!
        if (bestAll === mirrlyEntry && mSum.chatRps > bestComp.report.summary.chatRps * 1.03) {
            out += MirrlyGapFinding(
                metricLabel = if (ru) "Чаты RPC" else "Chat RPC",
                mirrlyValue = "${fmt1(mSum.chatRps)} rps",
                leaderLabel = bestComp.label,
                leaderValue = "${fmt1(bestComp.report.summary.chatRps)} rps",
                isMirrlyStrength = true,
                detail = if (ru) "mirrlyengine лидирует по скорости мелких RPC" else "mirrlyengine leads small-packet Chat RPC"
            )
        } else if (bestAll !== mirrlyEntry && bestAll.report.summary.chatRps > mSum.chatRps * 1.05) {
            out += MirrlyGapFinding(
                metricLabel = if (ru) "Чаты RPC" else "Chat RPC",
                mirrlyValue = "${fmt1(mSum.chatRps)} rps",
                leaderLabel = bestAll.label,
                leaderValue = "${fmt1(bestAll.report.summary.chatRps)} rps",
                isMirrlyStrength = false,
                detail = if (ru) "Проверь tcp_nodelay, размер пула и режим split" else "Check tcp_nodelay, pool size, and split mode"
            )
        }
    }

    // 2. Tail Latency p99 (lower is better)
    val validP99 = entries.filter { it.report.summary.p99Ms > 0.0 }
    if (mSum.p99Ms > 0.0 && validP99.size >= 2) {
        val bestAll = validP99.minByOrNull { it.report.summary.p99Ms }!!
        val bestComp = validP99.filter { it !== mirrlyEntry }.minByOrNull { it.report.summary.p99Ms }
        if (bestAll === mirrlyEntry && bestComp != null && mSum.p99Ms * 1.03 < bestComp.report.summary.p99Ms) {
            out += MirrlyGapFinding(
                metricLabel = if (ru) "Задержка p99" else "Tail p99",
                mirrlyValue = "${fmt1(mSum.p99Ms)} ms",
                leaderLabel = bestComp.label,
                leaderValue = "${fmt1(bestComp.report.summary.p99Ms)} ms",
                isMirrlyStrength = true,
                detail = if (ru) "Самый ровный хвост задержек" else "Lowest tail latency spike"
            )
        } else if (bestAll !== mirrlyEntry && mSum.p99Ms > bestAll.report.summary.p99Ms * 1.08) {
            out += MirrlyGapFinding(
                metricLabel = if (ru) "Задержка p99" else "Tail p99",
                mirrlyValue = "${fmt1(mSum.p99Ms)} ms",
                leaderLabel = bestAll.label,
                leaderValue = "${fmt1(bestAll.report.summary.p99Ms)} ms",
                isMirrlyStrength = false,
                detail = if (ru) "Проверь Flowseal DC, DoH и отклик после сна" else "Inspect Flowseal per-DC, DoH, and wake pooling"
            )
        }
    }

    // 3. CPU cost per MB (lower is better)
    val validCpu = entries.filter { it.report.summary.cpuMsPerMb > 0.0 }
    if (mSum.cpuMsPerMb > 0.0 && validCpu.size >= 2) {
        val bestAll = validCpu.minByOrNull { it.report.summary.cpuMsPerMb }!!
        val bestComp = validCpu.filter { it !== mirrlyEntry }.minByOrNull { it.report.summary.cpuMsPerMb }
        if (bestAll === mirrlyEntry && bestComp != null && mSum.cpuMsPerMb * 1.03 < bestComp.report.summary.cpuMsPerMb) {
            out += MirrlyGapFinding(
                metricLabel = if (ru) "CPU на 1 МБ" else "CPU per MB",
                mirrlyValue = "${fmt2(mSum.cpuMsPerMb)} ms",
                leaderLabel = bestComp.label,
                leaderValue = "${fmt2(bestComp.report.summary.cpuMsPerMb)} ms",
                isMirrlyStrength = true,
                detail = if (ru) "Минимальная удельная нагрузка на CPU" else "Lowest CPU cost per megabyte"
            )
        } else if (bestAll !== mirrlyEntry && mSum.cpuMsPerMb > bestAll.report.summary.cpuMsPerMb * 1.08) {
            out += MirrlyGapFinding(
                metricLabel = if (ru) "CPU на 1 МБ" else "CPU per MB",
                mirrlyValue = "${fmt2(mSum.cpuMsPerMb)} ms",
                leaderLabel = bestAll.label,
                leaderValue = "${fmt2(bestAll.report.summary.cpuMsPerMb)} ms",
                isMirrlyStrength = false,
                detail = if (ru) "Проверь знаменатель трафика, padding и потоки" else "Check traffic volume denominator, padding, and threads"
            )
        }
    }

    // 4. Peak RSS memory (lower is better)
    val validRss = entries.filter { it.report.summary.peakRssMb > 0.0 }
    if (mSum.peakRssMb > 0.0 && validRss.size >= 2) {
        val bestAll = validRss.minByOrNull { it.report.summary.peakRssMb }!!
        val bestComp = validRss.filter { it !== mirrlyEntry }.minByOrNull { it.report.summary.peakRssMb }
        if (bestAll === mirrlyEntry && bestComp != null && mSum.peakRssMb * 1.03 < bestComp.report.summary.peakRssMb) {
            out += MirrlyGapFinding(
                metricLabel = if (ru) "Память RAM" else "Peak RAM",
                mirrlyValue = "${fmt1(mSum.peakRssMb)} MB",
                leaderLabel = bestComp.label,
                leaderValue = "${fmt1(bestComp.report.summary.peakRssMb)} MB",
                isMirrlyStrength = true,
                detail = if (ru) "Наименьший расход памяти" else "Lowest peak memory footprint"
            )
        } else if (bestAll !== mirrlyEntry && mSum.peakRssMb > bestAll.report.summary.peakRssMb * 1.15) {
            out += MirrlyGapFinding(
                metricLabel = if (ru) "Память RAM" else "Peak RAM",
                mirrlyValue = "${fmt1(mSum.peakRssMb)} MB",
                leaderLabel = bestAll.label,
                leaderValue = "${fmt1(bestAll.report.summary.peakRssMb)} MB",
                isMirrlyStrength = false,
                detail = if (ru) "Резервный пул и потолок буфера увеличивают RSS" else "Standby pool and buffer ceiling increase RSS"
            )
        }
    }

    // 5. Wake TTR p99 or Delivery
    val validWake = entries.filter { (it.report.energySurvival?.wakeFirstByteP99Ms ?: 0.0) > 0.0 }
    val mWake = mEs?.wakeFirstByteP99Ms ?: 0.0
    if (mWake > 0.0 && validWake.size >= 2) {
        val bestWake = validWake.minByOrNull { it.report.energySurvival!!.wakeFirstByteP99Ms }!!
        val bVal = bestWake.report.energySurvival!!.wakeFirstByteP99Ms
        if (bestWake !== mirrlyEntry && mWake > bVal * 1.15) {
            out += MirrlyGapFinding(
                metricLabel = if (ru) "Выход из сна" else "Wake TTR p99",
                mirrlyValue = "${fmt1(mWake)} ms",
                leaderLabel = bestWake.label,
                leaderValue = "${fmt1(bVal)} ms",
                isMirrlyStrength = false,
                detail = if (ru) "Проверь прогрев пула и перепроверку маршрута" else "Check standby warm pool refill on screen wake"
            )
        }
    }

    return out.take(5)
}
