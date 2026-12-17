package com.mirrly.bench

import com.mirrly.bench.core.BenchmarkJsonParser
import com.mirrly.bench.core.BenchmarkRunner
import com.mirrly.bench.core.BenchReport
import com.mirrly.bench.core.BenchSummary
import com.mirrly.bench.core.EnergySurvivalReport
import com.mirrly.bench.core.NamedReport
import com.mirrly.bench.core.computeLabDeltas
import com.mirrly.bench.core.supportedExternalProtos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BenchmarkJsonParserTest {

    @Test
    fun parsesSchemaV3ReportAndCalculations() {
        val sampleJson = """
        {
          "schema_version": 3,
          "engine_version": "1.0.0",
          "started_at_unix_ms": 1797032473033,
          "total_duration_ms": 12400,
          "platform": {
            "os": "android",
            "arch": "aarch64",
            "cpu_cores": 6,
            "worker_threads": 3,
            "is_android": true,
            "device_label": "mirrlyengine_v4"
          },
          "config": { "mode": "energy_survival" },
          "summary": {
            "score": 845,
            "peak_mbps": 1333.3,
            "sustained_mbps": 1333.3,
            "chat_rps": 12553.7,
            "p50_ms": 0.38,
            "p95_ms": 1.02,
            "p99_ms": 1.54,
            "avg_engine_cpu_pct": 15.7,
            "cpu_ms_per_mb": 2.96,
            "cpu_ms_per_1k_rpc": 81.22,
            "peak_rss_mb": 9.3,
            "recovery_ttr_ms": 7.4,
            "pool_hit_ratio": 100.0,
            "throttling_ratio": 1.0,
            "total_errors": 0,
            "total_wakeups": 143076
          },
          "micro_results": [
            { "name": "AES-256-CTR", "category": "crypto", "iterations": 10000, "throughput_mbps": 2400.5, "ns_per_op": 120.4 }
          ],
          "scenarios": [
            {
              "id": "ext_sustained_stream",
              "label": "External socks5 Sustained",
              "transport": "socks5",
              "uplink": "pid=2516, thr=3",
              "duration_ms": 5000,
              "throughput_mbps": 1333.3,
              "rps": 9256.1,
              "latency_p50_ms": 0.38,
              "latency_p95_ms": 1.02,
              "latency_p99_ms": 1.54,
              "engine_cpu_ms": 4200.0,
              "engine_cpu_pct": 15.7,
              "cpu_ms_per_mb": 2.96,
              "wakeups": 92419,
              "errors": 0,
              "recovery_ttr_ms": 7.4,
              "pool_hits": 100,
              "pool_misses": 0,
              "rss_mb": 9.3
            }
          ],
          "diagnostics": [
            { "id": "ok", "severity": "pass", "title": "Isolation", "detail": "Clean", "metric_value": 100.0, "threshold": 99.0 }
          ],
          "hardware_offline_verified": true,
          "binary_meta": {
            "path": "/data/local/tmp/libmirrlyengine.so",
            "sha256": "063a3965",
            "harness_mode": "external_pid_socks5",
            "exported_cffi_count": 12,
            "supports_internal_bench": true
          },
          "process_metrics": {
            "os_cpu_user_ms": 610.0,
            "os_cpu_kernel_ms": 6150.0,
            "os_cpu_total_ms": 6760.0,
            "peak_rss_mb": 9.3,
            "voluntary_ctxt_switches": 3009,
            "nonvoluntary_ctxt_switches": 140067
          },
          "device_hardware": {
            "soc_temp_start_c": 49.6,
            "soc_temp_end_c": 47.4,
            "soc_temp_delta_c": -2.15,
            "battery_voltage_mv": 8420,
            "battery_level_pct": 94
          },
          "energy_survival": {
            "energy_score": 845,
            "survival_score": 1000,
            "packet_delivery_pct": 100.0,
            "packets_sent": 71406,
            "packets_verified": 71406,
            "packets_dropped": 0,
            "flowseal_4domain_balance_pct": 100.0,
            "screen_wake_survival_pct": 100.0,
            "wake_first_byte_p50_ms": 2.8,
            "wake_first_byte_p99_ms": 7.4,
            "energy_mj_per_mb": 7.95,
            "est_mah_per_100mb": 57.35,
            "active_power_mw": 2527.0,
            "idle_sleep_power_mw": 0.6,
            "sleep_wakeups_per_sec": 2.67,
            "thermal_headroom_score": 84,
            "thermal_heat_index": 44.8,
            "energy_breakdown": {
              "active_crypto_io_mj": 18583.11,
              "wakeup_overhead_mj": 6433.11,
              "handshake_churn_mj": 0.0,
              "idle_sleep_mj": 0.36,
              "total_mj": 18583.47
            },
            "qos_tiers": [
              { "qos_level": 0, "label": "Normal", "throughput_mbps": 1333.3, "rps": 9256.1, "p99_ms": 1.54, "cpu_pct": 15.7, "cpu_ms_per_mb": 2.96, "wakeups_per_sec": 18480.4, "est_power_mw": 2527.0, "delivery_pct": 100.0 }
            ]
          }
        }
        """.trimIndent()

        val report = BenchmarkJsonParser.parseBenchReport(sampleJson)
        assertEquals(3, report.schemaVersion)
        assertEquals("energy_survival", report.mode)
        assertEquals(845, report.summary.score)
        assertEquals(1333.3, report.summary.sustainedMbps, 0.01)
        assertEquals(1, report.microResults.size)
        assertEquals(1, report.scenarios.size)
        assertTrue(report.hardwareOfflineVerified)
        assertNotNull(report.processMetrics)
        assertEquals(143076L, report.processMetrics!!.totalCtxtSwitches)
        assertNotNull(report.energySurvival)
        assertEquals(7.95, report.energySurvival!!.energyMjPerMb, 0.001)
        assertEquals(18583.11, report.energySurvival!!.breakdown.activeCryptoIoMj, 0.01)
        assertEquals(18583.47, report.energySurvival!!.breakdown.totalSessionMj, 0.01)
        assertEquals(-2.15, report.deviceHardware!!.socTempDeltaC, 0.01)

        val delta = BenchmarkJsonParser.pctDelta(16.86, 7.95)
        assertTrue(delta < -50.0)
    }

    @Test
    fun parsesTimeseriesDomainFlowsAbAndLiveProbes() {
        val json = """
        {
          "schema_version": 3,
          "config": { "mode": "full", "inject_rtt_ms": 4 },
          "micro_results": [
            { "name": "AES-256-CTR", "category": "crypto", "iters": 5000, "ns_per_op": 200.0, "p50_ns": 180.0, "p99_ns": 320.0, "throughput_mbps": 2100.0, "ops_per_sec": 5000000.0 }
          ],
          "scenarios": [
            {
              "id": "mixed",
              "label": "Mixed",
              "transport": "ws",
              "uplink": "direct",
              "duration_ms": 2000,
              "throughput_mbps": 500.0,
              "rps": 400.0,
              "latency_p50_ms": 1.2,
              "latency_p95_ms": 2.4,
              "latency_p99_ms": 3.6,
              "engine_cpu_ms": 300.0,
              "engine_cpu_pct": 12.0,
              "cpu_ms_per_mb": 2.0,
              "wakeups": 100,
              "errors": 0,
              "pool_hits": 20,
              "pool_misses": 2,
              "rss_mb": 14.5,
              "rss_delta_mb": 1.2,
              "active_tasks_leaked": 0,
              "wakeup_rate_per_sec": 50.0,
              "timeseries": [
                { "t_ms": 250, "mbps": 450.0, "rps": 380.0, "cpu_pct": 11.0, "rss_mb": 13.0, "p99_ms": 3.1 },
                { "t_ms": 500, "mbps": 520.0, "rps": 410.0, "cpu_pct": 12.5, "rss_mb": 14.5, "p99_ms": 3.6 }
              ]
            }
          ],
          "ab_comparisons": [
            { "title": "Optimistic vs Safe", "baseline_id": "a", "variant_id": "b", "speed_delta_pct": 12.5, "p99_delta_pct": -18.0, "cpu_per_mb_delta_pct": -5.0, "verdict": "ok" }
          ],
          "live_probes": [
            { "mode": 1, "domain": "ws.telegram.org", "alive": true, "rtt_ms": 42, "colo": "FRA", "stage": "ok", "failure": "", "sample_count": 3, "success_count": 3, "min_rtt_ms": 40, "max_rtt_ms": 45, "jitter_ms": 2.1 }
          ],
          "energy_survival": {
            "energy_score": 800,
            "survival_score": 980,
            "domain_flows": [
              { "domain": "venus.web.telegram.org", "role": "Chat RPC", "packets_ok": 120, "faults_injected": 1, "failovers": 0, "avg_rtt_ms": 5.2, "share_pct": 25.0 }
            ]
          }
        }
        """.trimIndent()
        val r = BenchmarkJsonParser.parseBenchReport(json)
        assertEquals(4, r.injectRttMs)
        assertEquals(5000L, r.microResults[0].iterations)
        assertEquals(5000000.0, r.microResults[0].opsPerSec, 0.1)
        assertEquals(2, r.scenarios[0].timeseries.size)
        assertEquals(520.0, r.scenarios[0].timeseries[1].mbps, 0.01)
        assertEquals(1, r.abComparisons.size)
        assertEquals(12.5, r.abComparisons[0].speedDeltaPct, 0.01)
        assertEquals(1, r.liveProbes.size)
        assertEquals("FRA", r.liveProbes[0].colo)
        assertEquals(1, r.energySurvival!!.domainFlows.size)
        assertEquals("venus.web.telegram.org", r.energySurvival!!.domainFlows[0].domain)
    }

    @Test
    fun parsesExtendedElfInspectionAndCliProbeFields() {
        val inspJson = """
        {
          "ok": true,
          "error": null,
          "path": "/data/local/tmp/libmtg.so",
          "size_bytes": 1048576,
          "sha256": "abc123",
          "is_valid_elf": true,
          "elf_arch": "arm64-v8a",
          "elf_kind": "executable",
          "engine_kind": "cli_elf",
          "exported_count": 0,
          "cffi_exports": [],
          "detected_family": "mtg",
          "runnable": true,
          "hint": "Executable CLI proxy binary",
          "cli_template_hint": "{path} simple-run {host}:{port} {secret}"
        }
        """.trimIndent()
        val insp = BenchmarkJsonParser.parseInspection(inspJson)
        assertEquals("mtg", insp.detectedFamily)
        assertTrue(insp.runnable)
        assertEquals("{path} simple-run {host}:{port} {secret}", insp.cliTemplateHint)

        val (ok, code, out) = BenchmarkJsonParser.parseCliProbe("""{"ok":true,"exit_code":0,"output":"Usage: mtg"}""")
        assertTrue(ok)
        assertEquals(0, code)
        assertTrue(out.contains("Usage: mtg"))
    }

    @Test
    fun sanitizerStripsAntigravityPathsAndAiMentionsAcrossReportsAndLogs() {
        assertEquals(
            "baseline.dll",
            com.mirrly.bench.core.BenchSanitizer.sanitizeArtifactPath(
                "C:\\Users\\dev\\.gemini\\antigravity\\brain\\abc-123\\scratch\\baseline.dll"
            )
        )
        assertEquals(
            "libtgwsproxy.so",
            com.mirrly.bench.core.BenchSanitizer.sanitizeArtifactPath(
                "/data/user/0/com.mirrly.bench/files/engines/libtgwsproxy.so"
            )
        )
        assertEquals(
            "attach:127.0.0.1:10808",
            com.mirrly.bench.core.BenchSanitizer.sanitizeArtifactPath("attach:127.0.0.1:10808")
        )
        val cleanLog = com.mirrly.bench.core.BenchSanitizer.sanitizeLogLine(
            "\$ --bin /data/user/0/com.mirrly.bench/files/engines/libmtg.so --out /data/user/0/com.mirrly.bench/cache/out.json Antigravity Gemini"
        )
        assertEquals("\$ --bin libmtg.so --out out.json", cleanLog)

        val dirtyJson = """
        {
          "schema_version": 3,
          "platform": { "device_label": "Antigravity Neural Claude Phone" },
          "binary_meta": { "path": "C:\\Users\\dev\\.gemini\\antigravity\\brain\\123\\mirrlyengine.dll", "sha256": "abc" },
          "scenarios": []
        }
        """.trimIndent()
        val parsed = BenchmarkJsonParser.parseBenchReport(dirtyJson)
        assertEquals("Phone", parsed.platform.deviceLabel)
        assertEquals("mirrlyengine.dll", parsed.binaryMeta.path)
        assertTrue(!parsed.rawJson.contains("antigravity", ignoreCase = true))
        assertTrue(!parsed.rawJson.contains("claude", ignoreCase = true))
        assertTrue(!parsed.rawJson.contains(".gemini", ignoreCase = true))
        assertTrue(!parsed.rawJson.contains("Users", ignoreCase = false))
    }

    @Test
    fun engineProtoCompatibilityAndGoRsTemplateAdaptation() {
        val cffiMtproto = com.mirrly.bench.core.EngineProfile(
            id = "am",
            name = "amurcanov",
            type = com.mirrly.bench.core.EngineType.EXTERNAL_CFFI,
            filePath = "/data/local/tmp/libamurcanov.so",
            sha256 = "a",
            sizeBytes = 2_000_000L,
            abi = "arm64-v8a",
            cffiExports = listOf("StartProxy", "StopProxy")
        )
        assertEquals(
            setOf(
                com.mirrly.bench.core.ExternalProto.MTPROTO_LIVE,
                com.mirrly.bench.core.ExternalProto.LIVE_MTPROTO
            ),
            cffiMtproto.supportedExternalProtos()
        )
        assertEquals(
            com.mirrly.bench.core.ExternalProto.MTPROTO_LIVE,
            com.mirrly.bench.core.pickBestExternalProto(
                com.mirrly.bench.core.ExternalProto.SOCKS5,
                listOf(cffiMtproto)
            )
        )

        val goCli = com.mirrly.bench.core.EngineProfile(
            id = "go",
            name = "tg-ws-proxy-go",
            type = com.mirrly.bench.core.EngineType.CLI_ELF,
            filePath = "/data/local/tmp/tg-ws-proxy-go",
            sha256 = "b",
            sizeBytes = 6_000_000L,
            abi = "arm64-v8a",
            detectedFamily = "tg-ws-proxy-go",
            cliTemplate = "{path} -mode mtproto -host {host} -port {port} -secret {raw_secret}"
        )
        val s5Cmd = com.mirrly.bench.core.BenchmarkRunner.adaptCliTemplate(
            goCli,
            com.mirrly.bench.core.BenchRunOptions(externalProto = com.mirrly.bench.core.ExternalProto.SOCKS5)
        )
        assertEquals("/data/local/tmp/tg-ws-proxy-go -mode socks5 -host {host} -port {port}", s5Cmd)
        val s5LiveCmd = com.mirrly.bench.core.BenchmarkRunner.adaptCliTemplate(
            goCli,
            com.mirrly.bench.core.BenchRunOptions(externalProto = com.mirrly.bench.core.ExternalProto.SOCKS5_LIVE)
        )
        assertEquals("/data/local/tmp/tg-ws-proxy-go -mode socks5 -host {host} -port {port}", s5LiveCmd)
        assertTrue(goCli.supportedExternalProtos().contains(com.mirrly.bench.core.ExternalProto.SOCKS5_LIVE))

        val rsCli = com.mirrly.bench.core.EngineProfile(
            id = "rs",
            name = "tg-ws-proxy-rs_v282",
            type = com.mirrly.bench.core.EngineType.CLI_ELF,
            filePath = "/data/local/tmp/tg-ws-proxy-rs",
            sha256 = "c",
            sizeBytes = 5_000_000L,
            abi = "arm64-v8a",
            detectedFamily = "tg-ws-proxy-rs",
            cliTemplate = "{path} --host {host} --port {port} --secret {raw_secret} -q"
        )
        val eeCmd = com.mirrly.bench.core.BenchmarkRunner.adaptCliTemplate(
            rsCli,
            com.mirrly.bench.core.BenchRunOptions(
                externalProto = com.mirrly.bench.core.ExternalProto.MTPROTO_LIVE,
                secret = "ee00112233445566778899aabbccddeeff676f6f676c652e636f6d"
            )
        )
        assertTrue(eeCmd.contains("--listen-faketls-domain {domain}"))
    }

    @Test
    fun provenanceParsingAndLineageAuditDetectDuplicatesAndForks() {
        val inspJson = """
        {
          "ok": true,
          "error": null,
          "path": "/data/local/tmp/libamurcanov_v123.so",
          "size_bytes": 1824000,
          "sha256": "deadbeef111122223333444455556666",
          "is_valid_elf": true,
          "elf_arch": "arm64-v8a",
          "elf_kind": "shared",
          "engine_kind": "external_cffi",
          "exported_count": 2,
          "cffi_exports": ["StartProxy", "StopProxy"],
          "detected_family": "tg-ws-proxy-rs",
          "runnable": true,
          "hint": "",
          "cli_template_hint": "",
          "origin_author": "amurcanov",
          "origin_project": "tg-ws-proxy-android",
          "origin_version": "123",
          "compiler_info": "rustc 1.95.0",
          "upstream_heritage": "Flowseal/tg-ws-proxy",
          "lineage_signature": "sig_amurcanov_core",
          "origin_evidence": ["string:tgwsproxy-rt", "upstream:Flowseal/cfproxy-domains"]
        }
        """.trimIndent()
        val parsed = BenchmarkJsonParser.parseInspection(inspJson)
        assertEquals("amurcanov", parsed.originAuthor)
        assertEquals("tg-ws-proxy-android", parsed.originProject)
        assertEquals("123", parsed.originVersion)
        assertEquals("rustc 1.95.0", parsed.compilerInfo)
        assertEquals("Flowseal/tg-ws-proxy", parsed.upstreamHeritage)
        assertEquals("sig_amurcanov_core", parsed.lineageSignature)
        assertEquals(2, parsed.originEvidence.size)

        val occs = listOf(
            com.mirrly.bench.core.EngineOccurrence(
                sourceLabel = "Mirrlygram",
                packageName = "com.mirrly.gram",
                isMirrlyDev = true,
                libraryName = "libmirrlyengine.so",
                sha256 = "aaaa1111bbbb2222",
                sizeBytes = 6_000_000L,
                originAuthor = "MirrlyDev",
                originProject = "mirrlyengine",
                lineageSignature = "sig_mirrly"
            ),
            com.mirrly.bench.core.EngineOccurrence(
                sourceLabel = "Mirrly TG Proxy",
                packageName = "com.mirrly.tgproxy",
                isMirrlyDev = true,
                libraryName = "libmirrlyengine.so",
                sha256 = "aaaa1111bbbb2222",
                sizeBytes = 6_000_000L,
                originAuthor = "MirrlyDev",
                originProject = "mirrlyengine",
                lineageSignature = "sig_mirrly"
            ),
            com.mirrly.bench.core.EngineOccurrence(
                sourceLabel = "Unofficial Clone",
                packageName = "org.clone.gram",
                isMirrlyDev = false,
                libraryName = "libmirrly_repack.so",
                sha256 = "aaaa9999bbbb8888",
                sizeBytes = 6_010_000L,
                originAuthor = "MirrlyDev",
                originProject = "mirrlyengine",
                lineageSignature = "sig_mirrly"
            ),
            com.mirrly.bench.core.EngineOccurrence(
                sourceLabel = "ThirdParty Fork A",
                packageName = "app.fork.one",
                isMirrlyDev = false,
                libraryName = "libproxy.so",
                sha256 = "cccc1111",
                sizeBytes = 1_800_000L,
                originAuthor = "amurcanov",
                originProject = "tg-ws-proxy-android",
                compilerInfo = "rustc 1.95.0",
                lineageSignature = "sig_amurcanov_core"
            ),
            com.mirrly.bench.core.EngineOccurrence(
                sourceLabel = "ThirdParty Fork B",
                packageName = "app.fork.two",
                isMirrlyDev = false,
                libraryName = "libtgbridge.so",
                sha256 = "dddd2222",
                sizeBytes = 1_820_000L,
                originAuthor = "amurcanov",
                originProject = "tg-ws-proxy-android",
                compilerInfo = "rustc 1.97.0",
                lineageSignature = "sig_amurcanov_core"
            )
        )

        val audit = com.mirrly.bench.core.EngineStore.buildLineageAudit(5, occs)
        assertEquals(1, audit.exactDuplicateClusters.size)
        assertEquals(2, audit.exactDuplicateClusters.first().occurrences.size)
        assertEquals(2, audit.sharedCoreClusters.size)
        assertEquals(2, audit.mirrlyDevPackages.size)
        assertTrue(audit.foreignOriginApps.any { it.packageName == "org.clone.gram" && it.originAuthor == "MirrlyDev" })
        assertTrue(audit.foreignOriginApps.any { it.packageName == "app.fork.one" && it.originAuthor == "amurcanov" })
        assertEquals("Download/MirrlyBench/Mirrlygram", com.mirrly.bench.core.EngineExportHelper.buildDownloadRelativePath("Mirrlygram"))
        assertEquals("libmirrlyengine.so", com.mirrly.bench.core.EngineExportHelper.sanitizeFileName("lib/arm64-v8a/libmirrlyengine.so"))
    }

    @Test
    fun supportsLiveSessionProtosAndUncappedOpenScoreGrading() {
        val socksCffi = com.mirrly.bench.core.EngineProfile(
            id = "mirrly_ext",
            name = "mirrly_ext",
            type = com.mirrly.bench.core.EngineType.MIRRLY_CFFI,
            filePath = "/data/local/tmp/libmirrlyengine.so",
            sha256 = "bb",
            sizeBytes = 5_000_000L,
            abi = "arm64-v8a",
            cffiExports = listOf("StartProxy", "StartSocks5Proxy")
        )
        assertTrue(socksCffi.supportedExternalProtos().contains(com.mirrly.bench.core.ExternalProto.LIVE_SOCKS5))
        assertTrue(socksCffi.supportedExternalProtos().contains(com.mirrly.bench.core.ExternalProto.LIVE_MTPROTO))
        assertTrue(com.mirrly.bench.core.ExternalProto.LIVE_SOCKS5.isSocks5)
        assertTrue(com.mirrly.bench.core.ExternalProto.LIVE_SOCKS5.isLiveSession)
        assertTrue(com.mirrly.bench.core.ExternalProto.LIVE_MTPROTO.isLiveSession)

        val openJson = """
        {
          "schema_version": 3,
          "config": { "mode": "quick" },
          "summary": { "score": 1248, "sustained_mbps": 4200.0, "chat_rps": 36000.0, "p99_ms": 0.4, "throttling_ratio": 1.0 },
          "scenarios": [],
          "energy_survival": { "energy_score": 1248, "survival_score": 1000, "packet_delivery_pct": 100.0, "screen_wake_survival_pct": 100.0, "energy_mj_per_mb": 3.8 }
        }
        """.trimIndent()
        val parsed = BenchmarkJsonParser.parseBenchReport(openJson)
        assertEquals(1248, parsed.summary.score)
        val verdict = com.mirrly.bench.core.BenchAdviceEngine.analyze(
            repA = parsed,
            repB = null,
            nameA = "mirrlyengine",
            nameB = null,
            lang = com.mirrly.bench.core.AppLang.RU
        )
        assertEquals(1248, verdict.scoreA)
        assertEquals("Сверхэталон", verdict.gradeLabel)
    }

    @Test
    fun byeByeDpiPlusIsClassifiedAsMirrlyDevFriendNotForeign() {
        assertTrue(com.mirrly.bench.core.EngineStore.isMirrlyFriendPackage("io.github.fershani.byebyedpi.plus", "ByeByeDPI+"))
        assertTrue(com.mirrly.bench.core.EngineStore.isMirrlyFriendPackage("io.github.fershani.byebyedpi.plus.debug", "ByeByeDPI+ Debug"))
        assertTrue(!com.mirrly.bench.core.EngineStore.isMirrlyFriendPackage("org.clone.gram", "Unofficial Clone"))

        val occs = listOf(
            com.mirrly.bench.core.EngineOccurrence(
                sourceLabel = "ByeByeDPI+",
                packageName = "io.github.fershani.byebyedpi.plus",
                isMirrlyDev = false,
                isMirrlyFriend = true,
                libraryName = "libmirrlyengine.so",
                sha256 = "aaaa1111bbbb2222",
                sizeBytes = 6_000_000L,
                originAuthor = "MirrlyDev",
                originProject = "mirrlyengine",
                lineageSignature = "sig_mirrly"
            ),
            com.mirrly.bench.core.EngineOccurrence(
                sourceLabel = "Unofficial Clone",
                packageName = "org.clone.gram",
                isMirrlyDev = false,
                isMirrlyFriend = false,
                libraryName = "libmirrly_repack.so",
                sha256 = "aaaa9999bbbb8888",
                sizeBytes = 6_010_000L,
                originAuthor = "MirrlyDev",
                originProject = "mirrlyengine",
                lineageSignature = "sig_mirrly"
            )
        )

        val audit = com.mirrly.bench.core.EngineStore.buildLineageAudit(2, occs)
        assertEquals(listOf("ByeByeDPI+ (io.github.fershani.byebyedpi.plus)"), audit.mirrlyFriendPackages)
        assertTrue(audit.foreignOriginApps.none { it.packageName == "io.github.fershani.byebyedpi.plus" })
        assertTrue(audit.foreignOriginApps.any { it.packageName == "org.clone.gram" && it.originAuthor == "MirrlyDev" })
    }

    @Test
    fun minimumBenchmarkDurationIsOneMinuteWithoutShortPresets() {
        assertEquals(60, com.mirrly.bench.core.MIN_BENCH_DURATION_SECS)
        assertEquals(60, com.mirrly.bench.core.BenchRunOptions().durationSecs)
        assertEquals(listOf(60, 300, 900, 1800, 3600), com.mirrly.bench.core.BENCH_DURATION_PRESETS_SECS)
        assertTrue(5 !in com.mirrly.bench.core.BENCH_DURATION_PRESETS_SECS)
        assertTrue(15 !in com.mirrly.bench.core.BENCH_DURATION_PRESETS_SECS)
        assertEquals(60, com.mirrly.bench.core.BenchmarkRunner.normalizeDurationSecs(5))
        assertEquals(60, com.mirrly.bench.core.BenchmarkRunner.normalizeDurationSecs(15))
        assertEquals(300, com.mirrly.bench.core.BenchmarkRunner.normalizeDurationSecs(300))
    }

    @Test
    fun progressParserIgnoresMetricPercentagesAndStaysMonotonic() {
        assertEquals(
            42.5f,
            com.mirrly.bench.core.BenchmarkRunner.extractExplicitProgressPct("[progress] pct=42.5 phase=active_load (12.0 Mbps)")
        )
        assertEquals(
            55.0f,
            com.mirrly.bench.core.BenchmarkRunner.extractExplicitProgressPct("[external] active_load 55.0% (14.2 Mbps)")
        )
        assertEquals(
            12.0f,
            com.mirrly.bench.core.BenchmarkRunner.extractExplicitProgressPct("[live-session] TICK pct=12.0% elapsed=36s")
        )
        assertNull(
            com.mirrly.bench.core.BenchmarkRunner.extractExplicitProgressPct("Delivery: 99.86% (697/698)")
        )
        assertNull(
            com.mirrly.bench.core.BenchmarkRunner.extractExplicitProgressPct("OS CPU: 4.1% | Balance: 94.2% | Wake: 100.0%")
        )
    }

    @Test
    fun launchScenariosAndDisciplineMappingAvoidDuplicatesAndDetectMismatch() {
        val defaults = com.mirrly.bench.core.BenchRunOptions()
        assertEquals(60, defaults.durationSecs)
        assertEquals(
            com.mirrly.bench.core.LaunchScenario.TELEGRAM_AUTO,
            com.mirrly.bench.core.resolveLaunchScenario(defaults, allSupportInternal = true)
        )
        assertTrue(com.mirrly.bench.core.BenchMode.QUICK !in com.mirrly.bench.core.LAUNCH_MIRRLY_CORE_MODES)

        val builtin = com.mirrly.bench.core.EngineProfile(
            id = "builtin",
            name = "mirrlyengine",
            type = com.mirrly.bench.core.EngineType.BUILTIN,
            filePath = "/data/local/tmp/libmirrlyengine.so",
            sha256 = "aa",
            sizeBytes = 5_000_000L,
            abi = "arm64-v8a"
        )
        val liveOpt = com.mirrly.bench.core.applyLaunchScenario(
            defaults,
            com.mirrly.bench.core.LaunchScenario.TELEGRAM_LIVE,
            listOf(builtin)
        )
        assertTrue(liveOpt.externalProto.isLiveSession)
        assertTrue(liveOpt.durationSecs >= 300)

        val offOpt = com.mirrly.bench.core.applyLaunchScenario(
            defaults,
            com.mirrly.bench.core.LaunchScenario.OFFLINE_SPEED,
            listOf(builtin)
        )
        assertEquals(com.mirrly.bench.core.ExternalProto.SOCKS5, offOpt.externalProto)

        val coreOpt = com.mirrly.bench.core.applyLaunchScenario(
            defaults,
            com.mirrly.bench.core.LaunchScenario.MIRRLY_CORE,
            listOf(builtin)
        )
        assertTrue(coreOpt.useInternalMode)

        val repDc = com.mirrly.bench.core.BenchReport(
            binaryMeta = com.mirrly.bench.core.BinaryMeta(harnessMode = "external_pid_mtproto-live")
        )
        val repOff = com.mirrly.bench.core.BenchReport(
            binaryMeta = com.mirrly.bench.core.BinaryMeta(harnessMode = "external_pid_socks5")
        )
        assertEquals("telegram_dc", com.mirrly.bench.core.resolveReportDiscipline(repDc))
        assertEquals("offline_socks5", com.mirrly.bench.core.resolveReportDiscipline(repOff))
        assertTrue(
            com.mirrly.bench.core.hasMixedDisciplines(
                listOf(
                    com.mirrly.bench.core.NamedReport("A", repDc),
                    com.mirrly.bench.core.NamedReport("B", repOff)
                )
            )
        )
        assertTrue(
            !com.mirrly.bench.core.hasMixedDisciplines(
                listOf(
                    com.mirrly.bench.core.NamedReport("A", repDc),
                    com.mirrly.bench.core.NamedReport("B", repDc)
                )
            )
        )
    }

    @Test
    fun parsesInspectionCapabilitiesCliFlagsSettingsAndAutopilotSnapshot() {
        val inspJson = """
        {
          "ok": true,
          "path": "/tmp/libmirrlyengine.so",
          "size_bytes": 4200000,
          "sha256": "abc123",
          "is_valid_elf": true,
          "elf_arch": "arm64-v8a",
          "elf_kind": "shared",
          "engine_kind": "mirrly_internal",
          "exported_count": 10,
          "cffi_exports": ["StartProxy", "SetAutoPilotMode", "GetEngineSettingsJson"],
          "all_settings_exports": ["SetAutoPilotMode", "GetAutoPilotMode", "SetPoolSize", "ApplyEngineSettingsJson"],
          "supports_settings_json": true,
          "supports_autopilot": true,
          "detected_family": "mirrlyengine",
          "runnable": true
        }
        """.trimIndent()
        val insp = BenchmarkJsonParser.parseInspection(inspJson)
        assertTrue(insp.ok)
        assertTrue(insp.supportsSettingsJson)
        assertTrue(insp.supportsAutopilot)
        assertEquals(4, insp.allSettingsExports.size)

        val cliProbeJson = """
        {
          "ok": true,
          "exit_code": 0,
          "output": "Options:\n  -w, --workers <N>   Worker threads\n  -q, --quiet         Quiet logs",
          "parsed_flags": [
            { "flag": "--workers", "short_flag": "-w", "takes_value": true, "description": "Worker threads" },
            { "flag": "--quiet", "short_flag": "-q", "takes_value": false, "description": "Quiet logs" }
          ]
        }
        """.trimIndent()
        val cliRes = BenchmarkJsonParser.parseCliProbeDetailed(cliProbeJson)
        assertTrue(cliRes.ok)
        assertEquals(2, cliRes.parsedFlags.size)
        assertEquals("--workers", cliRes.parsedFlags[0].flag)
        assertTrue(cliRes.parsedFlags[0].takesValue)
        assertFalse(cliRes.parsedFlags[1].takesValue)

        val settingsInspJson = """
        {
          "ok": true,
          "supports_settings_json": true,
          "schema": {
            "schema_version": 1,
            "knobs": [
              {
                "key": "autopilot_mode",
                "kind": "enum",
                "label": "Режим Автопилота",
                "managed_by_autopilot": false,
                "default": 1,
                "min": 0,
                "max": 2,
                "options": ["0", "1", "2"]
              },
              {
                "key": "mtproto_pool_size",
                "kind": "int",
                "label": "MTProto Standby Pool",
                "managed_by_autopilot": true,
                "default": 2,
                "min": 1,
                "max": 4
              }
            ]
          },
          "current": {
            "autopilot_mode": 2,
            "tls_client_hello_split": true,
            "doh_mode": "auto"
          }
        }
        """.trimIndent()
        val (sOk, knobs, curMap) = BenchmarkJsonParser.parseEngineSettingsInspection(settingsInspJson)
        assertTrue(sOk)
        assertEquals(2, knobs.size)
        assertEquals("autopilot_mode", knobs[0].key)
        assertEquals("Режим Автопилота", knobs[0].labelRu)
        assertFalse(knobs[0].autopilotManaged)
        assertTrue(knobs[1].autopilotManaged)
        assertEquals(1, knobs[1].minInt)
        assertEquals(4, knobs[1].maxInt)
        assertEquals("2", curMap["autopilot_mode"])
        assertEquals("true", curMap["tls_client_hello_split"])

        val reportWithAutopilot = """
        {
          "schema_version": 3,
          "engine_version": "1.0.0",
          "summary": { "score": 910, "sustained_mbps": 110.0, "p99_ms": 22.0, "cpu_ms_per_mb": 4.2 },
          "effective_settings": { "autopilot_mode": 2, "tls_record_padding": true, "doh_mode": "auto" },
          "autopilot_snapshot": {
            "mode_name": "emergency_rescue",
            "emergency_rescue_applied": true,
            "emergency_rescue_reason": "chats_unreachable_16kb_rst",
            "applied_profile": { "diagnosis_code": "tspu_tls_split" },
            "plane_health": { "network_online": true, "chats_ok": true, "media_ok": false }
          }
        }
        """.trimIndent()
        val parsedRep = BenchmarkJsonParser.parseBenchReport(reportWithAutopilot)
        assertEquals("2", parsedRep.effectiveSettings["autopilot_mode"])
        assertEquals("true", parsedRep.effectiveSettings["tls_record_padding"])
        assertEquals("emergency_rescue", parsedRep.autopilotModeName)
        assertEquals("tspu_tls_split", parsedRep.autopilotDiagnosis)
        assertTrue(parsedRep.emergencyRescueApplied)
        assertEquals("chats_unreachable_16kb_rst", parsedRep.emergencyRescueReason)
        assertEquals(true, parsedRep.planeNetworkOnline)
        assertEquals(true, parsedRep.planeChatsOk)
        assertEquals(false, parsedRep.planeMediaOk)
    }

    @Test
    fun labDeltasAndEngineConfigJsonArgSerializeSafely() {
        val jsonArg = BenchmarkRunner.buildEngineConfigJsonArg(
            mapOf(
                "autopilot_mode" to "0",
                "tls_record_padding" to "true",
                "doh_mode" to "auto",
                "blank_ignored" to "  "
            )
        )
        assertNotNull(jsonArg)
        val parsed = org.json.JSONObject(jsonArg!!)
        assertEquals(0L, parsed.getLong("autopilot_mode"))
        assertTrue(parsed.getBoolean("tls_record_padding"))
        assertEquals("auto", parsed.getString("doh_mode"))
        assertFalse(parsed.has("blank_ignored"))
        assertNull(BenchmarkRunner.buildEngineConfigJsonArg(emptyMap()))

        val base = NamedReport(
            "База",
            BenchReport(
                summary = BenchSummary(score = 800, sustainedMbps = 100.0, p99Ms = 50.0, cpuMsPerMb = 10.0),
                energySurvival = EnergySurvivalReport(packetDeliveryPct = 95.0)
            )
        )
        val better = NamedReport(
            "Потоки 2",
            BenchReport(
                summary = BenchSummary(score = 860, sustainedMbps = 120.0, p99Ms = 40.0, cpuMsPerMb = 8.0),
                energySurvival = EnergySurvivalReport(packetDeliveryPct = 99.0)
            )
        )
        val zeroBase = NamedReport(
            "База",
            BenchReport(summary = BenchSummary(score = 700, sustainedMbps = 0.0, chatRps = 0.0, p99Ms = 0.0, cpuMsPerMb = 0.0))
        )
        val zeroDelta = computeLabDeltas(zeroBase, listOf(zeroBase, better)).single()
        assertEquals(0.0, zeroDelta.throughputDeltaPct, 0.001)
        assertEquals(0.0, zeroDelta.p99DeltaPct, 0.001)

        val d = computeLabDeltas(base, listOf(base, better)).single()
        assertEquals(60, d.scoreDelta)
        assertEquals(20.0, d.throughputDeltaPct, 0.01)
        assertEquals(-20.0, d.p99DeltaPct, 0.01)
        assertEquals(-20.0, d.cpuDeltaPct, 0.01)
        assertEquals(4.0, d.deliveryDeltaPct, 0.01)
        assertTrue(d.recommended)
        assertEquals("2", d.overrides["worker_threads"])

        // Pure OFAT: thread/QoS lab factors must not clobber AutoPilot mode.
        val allMirrly = com.mirrly.bench.core.allMirrlyLabFactors()
        val thr2 = allMirrly.first { it.id == "thr_2" }
        val qos1 = allMirrly.first { it.id == "qos_1" }
        assertFalse(thr2.overrides.containsKey("autopilot_mode"))
        assertFalse(qos1.overrides.containsKey("autopilot_mode"))

        // History-reopened 3rd-party C-FFI lab deltas resolve via allKnownLabFactors() fallback.
        val cffiPool = NamedReport(
            "Пул 4",
            BenchReport(summary = BenchSummary(score = 840, sustainedMbps = 115.0, p99Ms = 45.0, cpuMsPerMb = 9.0))
        )
        val cffiDelta = computeLabDeltas(base, listOf(base, cffiPool)).single()
        assertEquals("4", cffiDelta.overrides["mtproto_pool_size"])
        assertTrue(cffiDelta.recommended)

        // Human-readable localized formatting without raw snake_case keys.
        val ruStrings = com.mirrly.bench.core.BenchStrings(com.mirrly.bench.core.AppLang.RU)
        val enStrings = com.mirrly.bench.core.BenchStrings(com.mirrly.bench.core.AppLang.EN)
        assertEquals("Автопилот: Авто", ruStrings.formatAutopilotModeName("full_auto"))
        assertEquals("AutoPilot: Rescue", enStrings.formatAutopilotModeName("emergency_rescue"))
        assertEquals("Потоки: 2", ruStrings.formatEffectiveSettingChip("effective_worker_threads", "2"))
        assertEquals("TLS Padding: Вкл", ruStrings.formatEffectiveSettingChip("tls_record_padding", "true"))
        assertEquals("Buffer: 2048 KB", enStrings.formatEffectiveSettingChip("socket_buffer_ceiling", "2097152"))
    }

    @Test
    fun parsesStageBRescueAndPlaneHealthFields() {
        val json = """
        {
          "schema_version": 3,
          "engine_version": "4.0.0",
          "started_at_unix_ms": 1797032473033,
          "total_duration_ms": 10000,
          "platform": { "os": "android", "arch": "aarch64" },
          "config": { "mode": "energy_survival" },
          "summary": { "score": 810, "sustained_mbps": 42.5, "p99_ms": 12.0 },
          "autopilot_snapshot": {
            "mode_name": "emergency_rescue",
            "emergency_rescue_actions": ["tls_split", "flowseal_rotate"],
            "emergency_rescue_recovered": true,
            "plane_health": {
              "chats_alive_count": 5,
              "media_alive_count": 3,
              "runtime_escalation_attempts": 1
            }
          }
        }
        """.trimIndent()

        val report = BenchmarkJsonParser.parseBenchReport(json)
        assertNotNull(report)
        val r = report!!
        assertEquals("emergency_rescue", r.autopilotModeName)
        assertEquals(listOf("tls_split", "flowseal_rotate"), r.emergencyRescueActions)
        assertTrue(r.emergencyRescueRecovered)
        assertEquals(5, r.planeChatsAlive)
        assertEquals(3, r.planeMediaAlive)
        assertEquals(1, r.runtimeEscalationAttempts)
    }

    @Test
    fun computeLabDeltasAndGapFindingsVerifyMetricsAndBaselineSkip() {
        val baseTemplateJson = """
        {
          "schema_version": 3,
          "engine_version": "4.0.0",
          "started_at_unix_ms": 1797032473033,
          "total_duration_ms": 10000,
          "platform": { "os": "android", "arch": "aarch64" },
          "config": { "mode": "energy_survival" },
          "summary": { "score": 700, "sustained_mbps": 100.0, "p99_ms": 20.0, "cpu_ms_per_mb": 10.0, "peak_rss_mb": 10.0 }
        }
        """.trimIndent()
        val parsed = BenchmarkJsonParser.parseBenchReport(baseTemplateJson)!!

        val baseline = NamedReport(
            label = "База (без изменений)",
            report = parsed.copy(
                summary = BenchSummary(
                    score = 700,
                    sustainedMbps = 100.0,
                    p99Ms = 20.0,
                    cpuMsPerMb = 10.0,
                    peakRssMb = 10.0
                ),
                energySurvival = EnergySurvivalReport(
                    packetDeliveryPct = 90.0,
                    energyMjPerMb = 10.0,
                    activePowerMw = 100.0
                ),
                deviceHardware = com.mirrly.bench.core.DeviceHardwareMetrics(socTempDeltaC = 0.8)
            )
        )
        val variant = NamedReport(
            label = "Потоки 4",
            report = parsed.copy(
                summary = BenchSummary(
                    score = 780,
                    sustainedMbps = 120.0,
                    p99Ms = 15.0,
                    cpuMsPerMb = 8.0,
                    peakRssMb = 12.0
                ),
                energySurvival = EnergySurvivalReport(
                    packetDeliveryPct = 98.0,
                    energyMjPerMb = 8.0,
                    activePowerMw = 85.0
                ),
                deviceHardware = com.mirrly.bench.core.DeviceHardwareMetrics(socTempDeltaC = -0.5)
            )
        )
        val cliFactor = com.mirrly.bench.core.LabFactorSpec(
            id = "cli_thr_4",
            labelRu = "Потоки 4",
            labelEn = "Threads 4",
            domain = com.mirrly.bench.core.LabDomain.OFFLINE_CORE,
            overrides = emptyMap(),
            extraCliArgs = "--threads 4"
        )

        val deltas = computeLabDeltas(baseline, listOf(baseline, variant), listOf(cliFactor))
        assertEquals(1, deltas.size)
        val d = deltas.first()
        assertEquals(80, d.scoreDelta)
        assertEquals(20.0, d.throughputDeltaPct, 0.1)
        assertEquals(20.0, d.rssDeltaPct, 0.1)
        assertEquals(-20.0, d.energyDeltaPct, 0.1)
        assertEquals(8.0, d.deliveryDeltaPct, 0.1)
        assertEquals(-0.5, d.socTempDeltaC, 0.01)
        assertEquals("--threads 4", d.extraCliArgs)
        assertEquals("--threads 4", d.settingSummary)
        assertTrue(d.recommended)

        // Lab baseline entries must suppress competitor gap findings.
        assertTrue(
            com.mirrly.bench.core.computeMirrlyGapFindings(listOf(baseline, variant), true).isEmpty()
        )

        // Real competitor comparison highlights both Mirrly strengths and gaps.
        val mirrlyEntry = NamedReport(
            label = "mirrlyengine_v4",
            report = parsed.copy(
                summary = BenchSummary(score = 800, sustainedMbps = 200.0, p99Ms = 50.0, peakRssMb = 12.0),
                effectiveSettings = mapOf("effective_worker_threads" to "2")
            )
        )
        val compEntry = NamedReport(
            label = "amurcanov",
            report = parsed.copy(
                summary = BenchSummary(score = 760, sustainedMbps = 120.0, p99Ms = 15.0, peakRssMb = 5.0)
            )
        )
        val findings = com.mirrly.bench.core.computeMirrlyGapFindings(listOf(mirrlyEntry, compEntry), false)
        assertTrue(findings.any { it.isMirrlyStrength })
        assertTrue(findings.any { !it.isMirrlyStrength })
    }

    @Test
    fun benchScreenConflictResolutionAndStringsRulesHold() {
        val builtin = com.mirrly.bench.core.EngineProfile(
            id = "builtin",
            name = "mirrlyengine",
            type = com.mirrly.bench.core.EngineType.BUILTIN,
            filePath = "/data/local/tmp/libmirrlyengine.so",
            sha256 = "aa",
            sizeBytes = 5_000_000L,
            abi = "arm64-v8a"
        )
        val noSocksEngine = com.mirrly.bench.core.EngineProfile(
            id = "rs_only",
            name = "tg-ws-proxy-rs",
            type = com.mirrly.bench.core.EngineType.CLI_ELF,
            filePath = "/data/local/tmp/tg-ws-proxy-rs",
            sha256 = "bb",
            sizeBytes = 1_000_000L,
            abi = "arm64-v8a",
            detectedFamily = "tg-ws-proxy-rs"
        )
        assertEquals(
            com.mirrly.bench.core.LabDomain.OFFLINE_CORE,
            com.mirrly.bench.core.resolveEffectiveLabDomain(builtin, com.mirrly.bench.core.LabDomain.OFFLINE_CORE)
        )
        assertEquals(
            com.mirrly.bench.core.LabDomain.LIVE_TELEGRAM,
            com.mirrly.bench.core.resolveEffectiveLabDomain(noSocksEngine, com.mirrly.bench.core.LabDomain.OFFLINE_CORE)
        )

        val dirty = com.mirrly.bench.core.BenchRunOptions(
            runMode = com.mirrly.bench.core.BenchRunMode.CONFIG_LAB,
            multiMode = true,
            selectedEngineIds = listOf("rs_only"),
            offlineConfirmed = true,
            includeLiveProbe = true,
            labDomain = com.mirrly.bench.core.LabDomain.OFFLINE_CORE,
            selectedLabFactorIds = setOf("a", "b", "c", "d", "e", "f", "g", "h")
        )
        val clean = com.mirrly.bench.core.sanitizeBenchRunOptions(dirty, listOf(builtin, noSocksEngine))
        assertFalse(clean.multiMode)
        assertFalse(clean.includeLiveProbe)
        assertEquals(com.mirrly.bench.core.LabDomain.LIVE_TELEGRAM, clean.labDomain)
        assertEquals(com.mirrly.bench.core.MAX_LAB_FACTORS, clean.selectedLabFactorIds.size)

        val compareOpt = com.mirrly.bench.core.sanitizeBenchRunOptions(
            com.mirrly.bench.core.BenchRunOptions(runMode = com.mirrly.bench.core.BenchRunMode.COMPARE, multiMode = false),
            listOf(builtin)
        )
        assertTrue(compareOpt.multiMode)

        assertEquals(
            "--quiet --threads 4",
            com.mirrly.bench.core.mergeUniqueCliArgs("--threads 2 --quiet", "--threads 4")
        )
        assertEquals(
            "--quiet --tls-split",
            com.mirrly.bench.core.mergeUniqueCliArgs("--tls-split --quiet", "--tls-split")
        )

        // Switching within TELEGRAM_LIVE must preserve custom 120s duration.
        val insideLive = com.mirrly.bench.core.BenchRunOptions(
            externalProto = com.mirrly.bench.core.ExternalProto.LIVE_SOCKS5,
            durationSecs = 120
        )
        val switchedLive = com.mirrly.bench.core.applyLaunchScenario(
            insideLive,
            com.mirrly.bench.core.LaunchScenario.TELEGRAM_LIVE,
            listOf(builtin)
        )
        assertEquals(120, switchedLive.durationSecs)

        // Check clean RU/EN copy without parentheses and proper Russian plurals.
        val ru = com.mirrly.bench.core.BenchStrings(com.mirrly.bench.core.AppLang.RU)
        val en = com.mirrly.bench.core.BenchStrings(com.mirrly.bench.core.AppLang.EN)
        assertEquals("Запустить · 1 прогон · ~1 мин", ru.labStartBtn(1, "1 мин"))
        assertEquals("Запустить · 4 прогона · ~4 мин", ru.labStartBtn(4, "4 мин"))
        assertEquals("Запустить · 5 прогонов · ~5 мин", ru.labStartBtn(5, "5 мин"))
        assertEquals("1 правка", ru.overridesActiveBadge(1))
        assertEquals("2 правки", ru.overridesActiveBadge(2))
        assertEquals("5 правок", ru.overridesActiveBadge(5))

        val noParenChecks = listOf(
            ru.concLabel, en.concLabel,
            ru.rttLabel, en.rttLabel,
            ru.socksAuthPlaceholder, en.socksAuthPlaceholder,
            ru.goToBenchCount(3), en.goToBenchCount(3),
            ru.scenarioGuide(com.mirrly.bench.core.LaunchScenario.OFFLINE_SPEED),
            en.scenarioGuide(com.mirrly.bench.core.LaunchScenario.OFFLINE_SPEED),
            ru.scenarioGuide(com.mirrly.bench.core.LaunchScenario.MIRRLY_CORE),
            en.scenarioGuide(com.mirrly.bench.core.LaunchScenario.MIRRLY_CORE)
        )
        noParenChecks.forEach { txt ->
            assertFalse("Unexpected parentheses in: $txt", '(' in txt || ')' in txt)
        }
    }
}
