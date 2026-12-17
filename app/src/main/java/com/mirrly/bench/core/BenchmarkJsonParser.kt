package com.mirrly.bench.core

import org.json.JSONArray
import org.json.JSONObject

object BenchmarkJsonParser {

    fun parseInspection(jsonStr: String): ElfInspection {
        val o = JSONObject(jsonStr)
        val arr = o.optJSONArray("cffi_exports") ?: JSONArray()
        val exports = (0 until arr.length()).map { arr.optString(it) }
        val evArr = o.optJSONArray("origin_evidence") ?: JSONArray()
        val evidence = (0 until evArr.length()).map { evArr.optString(it) }.filter { it.isNotBlank() }
        val settingsArr = o.optJSONArray("all_settings_exports") ?: JSONArray()
        val settingsExports = (0 until settingsArr.length()).map { settingsArr.optString(it) }.filter { it.isNotBlank() }
        return ElfInspection(
            ok = o.optBoolean("ok", false),
            error = if (o.isNull("error")) null else o.optString("error"),
            path = o.optString("path", ""),
            sizeBytes = o.optLong("size_bytes", 0L),
            sha256 = o.optString("sha256", ""),
            isValidElf = o.optBoolean("is_valid_elf", false),
            elfArch = o.optString("elf_arch", "unknown"),
            elfKind = o.optString("elf_kind", "other"),
            engineKind = o.optString("engine_kind", "unknown"),
            exportedCount = o.optInt("exported_count", exports.size),
            cffiExports = exports,
            detectedFamily = o.optString("detected_family", ""),
            runnable = o.optBoolean("runnable", true),
            hint = o.optString("hint", ""),
            cliTemplateHint = o.optString("cli_template_hint", ""),
            originAuthor = o.optString("origin_author", ""),
            originProject = o.optString("origin_project", ""),
            originVersion = o.optString("origin_version", ""),
            compilerInfo = o.optString("compiler_info", ""),
            upstreamHeritage = o.optString("upstream_heritage", ""),
            lineageSignature = o.optString("lineage_signature", ""),
            originEvidence = evidence,
            allSettingsExports = settingsExports,
            supportsSettingsJson = o.optBoolean("supports_settings_json", false),
            supportsAutopilot = o.optBoolean("supports_autopilot", false)
        )
    }

    fun parseCliProbe(jsonStr: String): Triple<Boolean, Int, String> {
        val detailed = parseCliProbeDetailed(jsonStr)
        return Triple(detailed.ok, detailed.exitCode, detailed.output)
    }

    fun parseCliProbeDetailed(jsonStr: String): CliProbeResult {
        return runCatching {
            val o = JSONObject(jsonStr)
            val flagsArr = o.optJSONArray("parsed_flags") ?: JSONArray()
            val flags = (0 until flagsArr.length()).mapNotNull { idx ->
                val fObj = flagsArr.optJSONObject(idx) ?: return@mapNotNull null
                val flag = fObj.optString("flag", "").trim()
                if (flag.isBlank()) return@mapNotNull null
                CliFlagSpec(
                    flag = flag,
                    shortFlag = fObj.optString("short_flag", "").trim(),
                    takesValue = fObj.optBoolean("takes_value", false),
                    description = fObj.optString("description", "").trim()
                )
            }
            CliProbeResult(
                ok = o.optBoolean("ok", false),
                exitCode = o.optInt("exit_code", -1),
                output = o.optString("output", ""),
                parsedFlags = flags
            )
        }.getOrDefault(CliProbeResult(false, -1, "Invalid probe response", emptyList()))
    }

    fun parseEngineSettingsInspection(rawJson: String): Triple<Boolean, List<EngineKnobSchema>, Map<String, String>> {
        return runCatching {
            val o = JSONObject(rawJson)
            val ok = o.optBoolean("ok", false)
            val knobsArr = o.optJSONObject("schema")?.optJSONArray("knobs") ?: JSONArray()
            val knobs = (0 until knobsArr.length()).mapNotNull { idx ->
                val kObj = knobsArr.optJSONObject(idx) ?: return@mapNotNull null
                val key = kObj.optString("key", "").trim()
                if (key.isBlank()) return@mapNotNull null
                val optsArr = kObj.optJSONArray("options") ?: JSONArray()
                val opts = (0 until optsArr.length()).map { optsArr.optString(it) }.filter { it.isNotBlank() }
                val labelFallback = kObj.optString("label", key)
                EngineKnobSchema(
                    key = key,
                    kind = kObj.optString("kind", "bool"),
                    labelRu = kObj.optString("label_ru", labelFallback),
                    labelEn = kObj.optString("label_en", labelFallback),
                    autopilotManaged = if (kObj.has("managed_by_autopilot")) {
                        kObj.optBoolean("managed_by_autopilot", false)
                    } else {
                        kObj.optBoolean("autopilot_managed", false)
                    },
                    defaultValue = kObj.opt("default")?.takeIf { it != JSONObject.NULL }?.toString().orEmpty(),
                    options = opts,
                    minInt = if (kObj.has("min")) kObj.optInt("min", 0) else kObj.optInt("min_int", 0),
                    maxInt = if (kObj.has("max")) kObj.optInt("max", 0) else kObj.optInt("max_int", 0)
                )
            }
            val currentMap = linkedMapOf<String, String>()
            o.optJSONObject("current")?.let { curObj ->
                val keys = curObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = curObj.opt(k)
                    if (v != null && v != JSONObject.NULL) {
                        currentMap[k] = v.toString()
                    }
                }
            }
            Triple(ok, knobs, currentMap)
        }.getOrDefault(Triple(false, emptyList(), emptyMap()))
    }

    fun parseApkExtraction(jsonStr: String): Pair<Boolean, Pair<String?, List<ApkExtractedEntry>>> {
        val o = JSONObject(jsonStr)
        val ok = o.optBoolean("ok", false)
        val err = if (o.isNull("error")) null else o.optString("error")
        val arr = o.optJSONArray("extracted") ?: JSONArray()
        val items = (0 until arr.length()).map { idx ->
            val e = arr.getJSONObject(idx)
            val inspObj = e.getJSONObject("inspection")
            ApkExtractedEntry(
                archiveEntry = e.optString("archive_entry", ""),
                outputPath = e.optString("output_path", ""),
                isRecommended = e.optBoolean("is_recommended", false),
                inspection = parseInspection(inspObj.toString())
            )
        }
        return ok to (err to items)
    }

    fun parseHardwareSnapshot(jsonStr: String): HardwareSnapshot {
        val o = JSONObject(jsonStr)
        return HardwareSnapshot(
            socTempC = o.optDouble("soc_temp_c", 0.0),
            modemTempC = o.optDouble("modem_temp_c", 0.0),
            pmicTempC = o.optDouble("pmic_temp_c", 0.0),
            batteryTempC = o.optDouble("battery_temp_c", 0.0),
            avgCpuFreqMhz = o.optDouble("avg_cpu_freq_mhz", 0.0),
            chargeCounterUah = o.optLong("charge_counter_uah", 0L),
            batteryVoltageMv = o.optInt("battery_voltage_mv", 0),
            batteryLevelPct = o.optInt("battery_level_pct", 0),
            isCharging = o.optBoolean("is_charging", false)
        )
    }

    fun parseBenchReport(rawJson: String): BenchReport {
        val root = JSONObject(rawJson)
        val reportObj = if (root.has("report") && root.getJSONObject("report").has("scenarios")) {
            root.getJSONObject("report")
        } else {
            root
        }

        val platObj = reportObj.optJSONObject("platform") ?: JSONObject()
        val cfgObj = reportObj.optJSONObject("config") ?: JSONObject()
        val sumObj = reportObj.optJSONObject("summary") ?: JSONObject()
        val binObj = reportObj.optJSONObject("binary_meta") ?: JSONObject()
        val pmObj = reportObj.optJSONObject("process_metrics")
        val hwObj = reportObj.optJSONObject("device_hardware")
        val esObj = reportObj.optJSONObject("energy_survival")
        val csObj = reportObj.optJSONObject("carrier_sim")

        val microArr = reportObj.optJSONArray("micro_results") ?: JSONArray()
        val microList = (0 until microArr.length()).map { idx ->
            val m = microArr.getJSONObject(idx)
            val ns = m.optDouble("ns_per_op", 0.0)
            val ops = m.optDouble("ops_per_sec", if (ns > 0.0) 1_000_000_000.0 / ns else 0.0)
            MicroResult(
                name = m.optString("name", ""),
                category = m.optString("category", ""),
                iterations = m.optLong("iters", m.optLong("iterations", 0L)),
                throughputMbps = if (m.isNull("throughput_mbps")) null else m.optDouble("throughput_mbps", 0.0),
                nsPerOp = ns,
                p50Ns = m.optDouble("p50_ns", 0.0),
                p99Ns = m.optDouble("p99_ns", 0.0),
                opsPerSec = ops
            )
        }

        val scArr = reportObj.optJSONArray("scenarios") ?: JSONArray()
        val scList = (0 until scArr.length()).map { idx ->
            val s = scArr.getJSONObject(idx)
            val tsArr = s.optJSONArray("timeseries") ?: JSONArray()
            val ts = (0 until tsArr.length()).map { ti ->
                val tp = tsArr.getJSONObject(ti)
                TimePoint(
                    tMs = tp.optLong("t_ms", 0L),
                    mbps = tp.optDouble("mbps", 0.0),
                    rps = tp.optDouble("rps", 0.0),
                    cpuPct = tp.optDouble("cpu_pct", 0.0),
                    rssMb = tp.optDouble("rss_mb", 0.0),
                    p99Ms = tp.optDouble("p99_ms", 0.0)
                )
            }
            ScenarioResult(
                id = s.optString("id", ""),
                label = s.optString("label", ""),
                transport = s.optString("transport", ""),
                uplink = s.optString("uplink", ""),
                durationMs = s.optLong("duration_ms", 0L),
                throughputMbps = s.optDouble("throughput_mbps", 0.0),
                rps = s.optDouble("rps", 0.0),
                latencyP50Ms = s.optDouble("latency_p50_ms", 0.0),
                latencyP95Ms = s.optDouble("latency_p95_ms", 0.0),
                latencyP99Ms = s.optDouble("latency_p99_ms", 0.0),
                engineCpuMs = s.optDouble("engine_cpu_ms", 0.0),
                engineCpuPct = s.optDouble("engine_cpu_pct", 0.0),
                cpuMsPerMb = s.optDouble("cpu_ms_per_mb", 0.0),
                wakeups = s.optLong("wakeups", 0L),
                errors = s.optLong("errors", 0L),
                recoveryTtrMs = if (s.isNull("recovery_ttr_ms")) null else s.optDouble("recovery_ttr_ms", 0.0),
                poolHits = s.optLong("pool_hits", 0L),
                poolMisses = s.optLong("pool_misses", 0L),
                rssMb = s.optDouble("rss_mb", 0.0),
                bytesTx = s.optLong("bytes_tx", 0L),
                bytesRx = s.optLong("bytes_rx", 0L),
                latencyP999Ms = s.optDouble("latency_p999_ms", 0.0),
                latencyMaxMs = s.optDouble("latency_max_ms", 0.0),
                rssDeltaMb = s.optDouble("rss_delta_mb", 0.0),
                activeTasksLeaked = s.optLong("active_tasks_leaked", 0L),
                wakeupRatePerSec = s.optDouble("wakeup_rate_per_sec", 0.0),
                timeseries = ts
            )
        }

        val abArr = reportObj.optJSONArray("ab_comparisons") ?: JSONArray()
        val abList = (0 until abArr.length()).map { idx ->
            val ab = abArr.getJSONObject(idx)
            AbComparison(
                title = ab.optString("title", ""),
                baselineId = ab.optString("baseline_id", ""),
                variantId = ab.optString("variant_id", ""),
                speedDeltaPct = ab.optDouble("speed_delta_pct", 0.0),
                p99DeltaPct = ab.optDouble("p99_delta_pct", 0.0),
                cpuPerMbDeltaPct = ab.optDouble("cpu_per_mb_delta_pct", 0.0),
                verdict = ab.optString("verdict", "")
            )
        }

        val liveArr = reportObj.optJSONArray("live_probes") ?: JSONArray()
        val liveList = (0 until liveArr.length()).map { idx ->
            val lp = liveArr.getJSONObject(idx)
            LiveProbeSnapshot(
                mode = lp.optInt("mode", 0),
                domain = lp.optString("domain", ""),
                alive = lp.optBoolean("alive", false),
                rttMs = lp.optLong("rtt_ms", 0L),
                colo = lp.optString("colo", ""),
                stage = lp.optString("stage", ""),
                failure = lp.optString("failure", ""),
                sampleCount = lp.optInt("sample_count", 0),
                successCount = lp.optInt("success_count", 0),
                minRttMs = lp.optLong("min_rtt_ms", 0L),
                maxRttMs = lp.optLong("max_rtt_ms", 0L),
                jitterMs = lp.optDouble("jitter_ms", 0.0)
            )
        }

        val diagArr = reportObj.optJSONArray("diagnostics") ?: JSONArray()
        val diagList = (0 until diagArr.length()).map { idx ->
            val d = diagArr.getJSONObject(idx)
            DiagnosticItem(
                id = d.optString("id", ""),
                severity = d.optString("severity", "pass"),
                title = d.optString("title", ""),
                detail = d.optString("detail", ""),
                metricValue = d.optDouble("metric_value", 0.0),
                threshold = d.optDouble("threshold", 0.0)
            )
        }

        val procMetrics = pmObj?.let {
            ProcessMetrics(
                osCpuUserMs = it.optDouble("os_cpu_user_ms", 0.0),
                osCpuKernelMs = it.optDouble("os_cpu_kernel_ms", 0.0),
                osCpuTotalMs = it.optDouble("os_cpu_total_ms", 0.0),
                peakRssMb = it.optDouble("peak_rss_mb", 0.0),
                voluntaryCtxtSwitches = it.optLong("voluntary_ctxt_switches", 0L),
                nonvoluntaryCtxtSwitches = it.optLong("nonvoluntary_ctxt_switches", 0L)
            )
        }

        val devHw = hwObj?.let {
            DeviceHardwareMetrics(
                socTempStartC = it.optDouble("soc_temp_start_c", 0.0),
                socTempEndC = it.optDouble("soc_temp_end_c", 0.0),
                socTempDeltaC = it.optDouble("soc_temp_delta_c", 0.0),
                modemTempStartC = it.optDouble("modem_temp_start_c", 0.0),
                modemTempEndC = it.optDouble("modem_temp_end_c", 0.0),
                modemTempDeltaC = it.optDouble("modem_temp_delta_c", 0.0),
                pmicTempStartC = it.optDouble("pmic_temp_start_c", 0.0),
                pmicTempEndC = it.optDouble("pmic_temp_end_c", 0.0),
                pmicTempDeltaC = it.optDouble("pmic_temp_delta_c", 0.0),
                batteryTempStartC = it.optDouble("battery_temp_start_c", 0.0),
                batteryTempEndC = it.optDouble("battery_temp_end_c", 0.0),
                batteryTempDeltaC = it.optDouble("battery_temp_delta_c", 0.0),
                avgCpuFreqStartMhz = it.optDouble("avg_cpu_freq_start_mhz", 0.0),
                avgCpuFreqEndMhz = it.optDouble("avg_cpu_freq_end_mhz", 0.0),
                chargeDeltaUah = it.optLong("charge_delta_uah", 0L),
                batteryVoltageMv = it.optInt("battery_voltage_mv", 0),
                batteryLevelPct = it.optInt("battery_level_pct", 0),
                isCharging = it.optBoolean("is_charging", false)
            )
        }

        val energySurv = esObj?.let { es ->
            val bdObj = es.optJSONObject("energy_breakdown")
                ?: es.optJSONObject("breakdown")
                ?: JSONObject()
            val tiersArr = es.optJSONArray("qos_tiers") ?: JSONArray()
            val tiers = (0 until tiersArr.length()).map { idx ->
                val t = tiersArr.getJSONObject(idx)
                QosTierSnapshot(
                    qosLevel = t.optInt("qos_level", idx),
                    label = t.optString("label", "QoS $idx"),
                    throughputMbps = t.optDouble("throughput_mbps", 0.0),
                    rps = t.optDouble("rps", 0.0),
                    p99Ms = t.optDouble("p99_ms", 0.0),
                    cpuPct = t.optDouble("cpu_pct", 0.0),
                    cpuMsPerMb = t.optDouble("cpu_ms_per_mb", 0.0),
                    wakeupsPerSec = t.optDouble("wakeups_per_sec", 0.0),
                    estPowerMw = t.optDouble("est_power_mw", 0.0),
                    deliveryPct = t.optDouble("delivery_pct", 0.0)
                )
            }
            val domainsArr = es.optJSONArray("domain_flows") ?: JSONArray()
            val domainFlows = (0 until domainsArr.length()).map { idx ->
                val d = domainsArr.getJSONObject(idx)
                DomainFlowMetrics(
                    domain = d.optString("domain", ""),
                    role = d.optString("role", ""),
                    packetsOk = d.optLong("packets_ok", 0L),
                    faultsInjected = d.optLong("faults_injected", 0L),
                    failovers = d.optLong("failovers", 0L),
                    avgRttMs = d.optDouble("avg_rtt_ms", 0.0),
                    sharePct = d.optDouble("share_pct", 0.0)
                )
            }
            EnergySurvivalReport(
                energyScore = es.optInt("energy_score", 0),
                survivalScore = es.optInt("survival_score", 0),
                packetDeliveryPct = es.optDouble("packet_delivery_pct", 0.0),
                packetsSent = es.optLong("packets_sent", 0L),
                packetsVerified = es.optLong("packets_verified", 0L),
                packetsDropped = es.optLong("packets_dropped", 0L),
                flowseal4DomainBalancePct = es.optDouble("flowseal_4domain_balance_pct", 0.0),
                screenWakeSurvivalPct = es.optDouble("screen_wake_survival_pct", 0.0),
                wakeFirstByteP50Ms = es.optDouble("wake_first_byte_p50_ms", 0.0),
                wakeFirstByteP99Ms = es.optDouble("wake_first_byte_p99_ms", 0.0),
                zombieSocketsCaught = es.optLong("zombie_sockets_caught", 0L),
                staleReconnectionsPrevented = es.optLong("zombie_stalls_hit", es.optLong("stale_reconnections_prevented", 0L)),
                energyMjPerMb = es.optDouble("energy_mj_per_mb", 0.0),
                energyMjPer1kRpc = es.optDouble("energy_mj_per_1k_rpc", 0.0),
                estMahPer100Mb = es.optDouble("est_mah_per_100mb", 0.0),
                activePowerMw = es.optDouble("active_power_mw", 0.0),
                idleSleepPowerMw = es.optDouble("idle_sleep_power_mw", 0.0),
                modemTailPowerMw = es.optDouble("modem_radio_tail_mw", es.optDouble("modem_tail_power_mw", 0.0)),
                sleepWakeupsPerSec = es.optDouble("sleep_wakeups_per_sec", 0.0),
                sleepCpuPct = es.optDouble("sleep_cpu_pct", 0.0),
                qosCpuReductionPct = es.optDouble("qos_cpu_reduction_pct", 0.0),
                qosPowerReductionPct = es.optDouble("qos_power_reduction_pct", 0.0),
                thermalHeadroomScore = es.optInt("thermal_headroom_score", 0),
                thermalHeatIndex = es.optDouble("thermal_heat_index", 0.0),
                autoQosLevelAt42c = es.optInt("autonomous_qos_level_at_42c", es.optInt("auto_qos_level_at_42c", 0)),
                breakdown = EnergyBreakdown(
                    activeCryptoIoMj = bdObj.optDouble("active_crypto_io_mj", 0.0),
                    wakeupOverheadMj = bdObj.optDouble("wakeup_overhead_mj", 0.0),
                    handshakeChurnMj = bdObj.optDouble("handshake_churn_mj", 0.0),
                    sleepQuiescenceMj = bdObj.optDouble("idle_sleep_mj", bdObj.optDouble("sleep_quiescence_mj", 0.0)),
                    totalSessionMj = bdObj.optDouble("total_mj", bdObj.optDouble("total_session_mj", 0.0))
                ),
                qosTiers = tiers,
                domainFlows = domainFlows,
                cryptoCpuNsPerKb = es.optDouble("crypto_cpu_ns_per_kb", 0.0),
                ctxSwitchesPerSec = es.optDouble("ctx_switches_per_sec", 0.0)
            )
        }

        val carrierSimReport = csObj?.let { cs ->
            val carriersArr = cs.optJSONArray("carriers") ?: JSONArray()
            val carriersList = (0 until carriersArr.length()).map { idx ->
                val c = carriersArr.getJSONObject(idx)
                CarrierRunMetrics(
                    id = c.optString("id", ""),
                    name = c.optString("name", ""),
                    operatorGroup = c.optString("operator_group", ""),
                    survivalScore = c.optInt("survival_score", 0),
                    verdict = c.optString("verdict", "WARN"),
                    packetDeliveryPct = c.optDouble("packet_delivery_pct", 0.0),
                    packetsSent = c.optLong("packets_sent", 0L),
                    packetsVerified = c.optLong("packets_verified", 0L),
                    packetsDropped = c.optLong("packets_dropped", 0L),
                    baselineP50Ms = c.optDouble("baseline_p50_ms", 0.0),
                    loadedP99Ms = c.optDouble("loaded_p99_ms", 0.0),
                    bufferbloatRatio = c.optDouble("bufferbloat_ratio", 1.0),
                    throughputMbps = c.optDouble("throughput_mbps", 0.0),
                    dpiUnsplitBlocked = c.optBoolean("dpi_unsplit_blocked", false),
                    dpiSplitBypassed = c.optBoolean("dpi_split_bypassed", false),
                    dpiEvasionPass = c.optBoolean("dpi_evasion_pass", false),
                    cgnatZombiesInjected = c.optLong("cgnat_zombies_injected", 0L),
                    cgnatRecoveryPct = c.optDouble("cgnat_recovery_pct", 0.0),
                    ipv6FailoverMs = c.optDouble("ipv6_failover_ms", 0.0),
                    handoverTtrMs = c.optDouble("handover_ttr_ms", 0.0),
                    rrcWakeups = c.optLong("rrc_wakeups", 0L),
                    modemRadioTailMw = c.optDouble("modem_radio_tail_mw", 0.0),
                    engineCpuPct = c.optDouble("engine_cpu_pct", 0.0),
                    rssMb = c.optDouble("rss_mb", 0.0),
                    faultsInjected = c.optLong("faults_injected", 0L)
                )
            }
            val rawTarget = if (cs.isNull("live_target")) "" else cs.optString("live_target", "").trim()
            CarrierSimReport(
                profileFilter = cs.optString("profile_filter", "all"),
                modeKind = cs.optString("mode_kind", "local_mock"),
                liveTarget = rawTarget.ifBlank { null },
                liveWifiBaselineRttMs = cs.optDouble("live_wifi_baseline_rtt_ms", 0.0),
                overallSurvivalScore = cs.optInt("overall_survival_score", 0),
                carriersPassed = cs.optInt("carriers_passed", 0),
                carriersWarn = cs.optInt("carriers_warn", 0),
                carriersFailed = cs.optInt("carriers_failed", 0),
                carriers = carriersList
            )
        }

        return BenchReport(
            schemaVersion = reportObj.optInt("schema_version", 3),
            engineVersion = reportObj.optString("engine_version", ""),
            startedAtUnixMs = reportObj.optLong("started_at_unix_ms", 0L),
            totalDurationMs = reportObj.optLong("total_duration_ms", 0L),
            mode = cfgObj.optString("mode", "quick"),
            injectRttMs = cfgObj.optInt("inject_rtt_ms", 0),
            platform = PlatformInfo(
                os = platObj.optString("os", ""),
                arch = platObj.optString("arch", ""),
                cpuCores = platObj.optInt("cpu_cores", 0),
                workerThreads = platObj.optInt("worker_threads", 0),
                isAndroid = platObj.optBoolean("is_android", true),
                deviceLabel = BenchSanitizer.sanitizeLabel(platObj.optString("device_label", ""))
            ),
            summary = BenchSummary(
                score = sumObj.optInt("score", 0),
                peakMbps = sumObj.optDouble("peak_mbps", 0.0),
                sustainedMbps = sumObj.optDouble("sustained_mbps", 0.0),
                chatRps = sumObj.optDouble("chat_rps", 0.0),
                p50Ms = sumObj.optDouble("p50_ms", 0.0),
                p95Ms = sumObj.optDouble("p95_ms", 0.0),
                p99Ms = sumObj.optDouble("p99_ms", 0.0),
                avgEngineCpuPct = sumObj.optDouble("avg_engine_cpu_pct", 0.0),
                cpuMsPerMb = sumObj.optDouble("cpu_ms_per_mb", 0.0),
                cpuMsPer1kRpc = sumObj.optDouble("cpu_ms_per_1k_rpc", 0.0),
                peakRssMb = sumObj.optDouble("peak_rss_mb", 0.0),
                recoveryTtrMs = sumObj.optDouble("recovery_ttr_ms", 0.0),
                poolHitRatio = sumObj.optDouble("pool_hit_ratio", 0.0),
                throttlingRatio = sumObj.optDouble("throttling_ratio", 1.0),
                totalErrors = sumObj.optLong("total_errors", 0L),
                totalWakeups = sumObj.optLong("total_wakeups", 0L),
                offlineWakeupsPerSec = sumObj.optDouble("offline_wakeups_per_sec", 0.0),
                chatStarvationRatio = sumObj.optDouble("chat_starvation_ratio", 1.0),
                maxRssDeltaMb = sumObj.optDouble("max_rss_delta_mb", 0.0),
                zombieSocketsTotal = sumObj.optLong("zombie_sockets_total", 0L)
            ),
            microResults = microList,
            scenarios = scList,
            abComparisons = abList,
            liveProbes = liveList,
            diagnostics = diagList,
            hardwareOfflineVerified = reportObj.optBoolean("hardware_offline_verified", false),
            binaryMeta = BinaryMeta(
                path = BenchSanitizer.sanitizeArtifactPath(binObj.optString("path", "")),
                sha256 = binObj.optString("sha256", ""),
                harnessMode = binObj.optString("harness_mode", ""),
                exportedCffiCount = binObj.optInt("exported_cffi_count", 0),
                supportsInternalBench = binObj.optBoolean("supports_internal_bench", false)
            ),
            processMetrics = procMetrics,
            deviceHardware = devHw,
            energySurvival = energySurv,
            carrierSim = carrierSimReport,
            rawJson = BenchSanitizer.sanitizeRawJson(rawJson),
            effectiveSettings = buildMap {
                reportObj.optJSONObject("effective_settings")?.let { effObj ->
                    val keys = effObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = effObj.opt(k)
                        if (v != null && v != JSONObject.NULL) {
                            put(k, v.toString())
                        }
                    }
                }
            },
            autopilotModeName = reportObj.optJSONObject("autopilot_snapshot")?.optString("mode_name", "").orEmpty(),
            autopilotDiagnosis = reportObj.optJSONObject("autopilot_snapshot")
                ?.optJSONObject("applied_profile")
                ?.optString("diagnosis_code", "")
                .orEmpty(),
            emergencyRescueApplied = reportObj.optJSONObject("autopilot_snapshot")
                ?.optBoolean("emergency_rescue_applied", false) ?: false,
            emergencyRescueReason = reportObj.optJSONObject("autopilot_snapshot")
                ?.optString("emergency_rescue_reason", "")
                .orEmpty(),
            emergencyRescueActions = run {
                val arr = reportObj.optJSONObject("autopilot_snapshot")?.optJSONArray("emergency_rescue_actions")
                if (arr == null) emptyList() else (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
            },
            emergencyRescueRecovered = reportObj.optJSONObject("autopilot_snapshot")
                ?.optBoolean("emergency_rescue_recovered", false) ?: false,
            planeNetworkOnline = reportObj.optJSONObject("autopilot_snapshot")
                ?.optJSONObject("plane_health")
                ?.let { if (it.has("network_online")) it.optBoolean("network_online") else null },
            planeChatsOk = reportObj.optJSONObject("autopilot_snapshot")
                ?.optJSONObject("plane_health")
                ?.let { if (it.has("chats_ok")) it.optBoolean("chats_ok") else null },
            planeMediaOk = reportObj.optJSONObject("autopilot_snapshot")
                ?.optJSONObject("plane_health")
                ?.let { if (it.has("media_ok")) it.optBoolean("media_ok") else null },
            planeChatsAlive = reportObj.optJSONObject("autopilot_snapshot")
                ?.optJSONObject("plane_health")
                ?.optInt("chats_alive_count", 0) ?: 0,
            planeMediaAlive = reportObj.optJSONObject("autopilot_snapshot")
                ?.optJSONObject("plane_health")
                ?.optInt("media_alive_count", 0) ?: 0,
            runtimeEscalationAttempts = reportObj.optJSONObject("autopilot_snapshot")
                ?.optJSONObject("plane_health")
                ?.optInt("runtime_escalation_attempts", 0) ?: 0
        )
    }

    fun pctDelta(a: Double, b: Double): Double {
        if (kotlin.math.abs(a) < 1e-9) {
            return if (kotlin.math.abs(b) < 1e-9) 0.0 else 100.0
        }
        return ((b - a) / kotlin.math.abs(a)) * 100.0
    }
}
