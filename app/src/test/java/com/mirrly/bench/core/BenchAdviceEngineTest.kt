package com.mirrly.bench.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BenchAdviceEngineTest {

    @Test
    fun duelIdentifiesWinnerAndBuildsLoserAdvice() {
        val repA = BenchReport(
            summary = BenchSummary(
                score = 655,
                sustainedMbps = 0.005,
                chatRps = 8.0,
                p50Ms = 120.0,
                p99Ms = 776.6,
                cpuMsPerMb = 12.5,
                peakRssMb = 85.0,
                totalErrors = 6
            ),
            processMetrics = ProcessMetrics(
                osCpuUserMs = 100.0,
                osCpuKernelMs = 260.0,
                osCpuTotalMs = 360.0,
                peakRssMb = 85.0,
                voluntaryCtxtSwitches = 1500,
                nonvoluntaryCtxtSwitches = 3500
            ),
            energySurvival = EnergySurvivalReport(
                energyScore = 655,
                survivalScore = 957,
                packetDeliveryPct = 91.43,
                packetsSent = 70,
                packetsVerified = 64,
                packetsDropped = 6,
                energyMjPerMb = 10143.0,
                activePowerMw = 99.0,
                idleSleepPowerMw = 2.8,
                sleepWakeupsPerSec = 3.66
            )
        )
        val repB = BenchReport(
            summary = BenchSummary(
                score = 670,
                sustainedMbps = 0.006,
                chatRps = 5.0,
                p50Ms = 118.0,
                p99Ms = 420.0,
                cpuMsPerMb = 5.0,
                peakRssMb = 5.2,
                totalErrors = 0
            ),
            processMetrics = ProcessMetrics(
                osCpuUserMs = 100.0,
                osCpuKernelMs = 150.0,
                osCpuTotalMs = 250.0,
                peakRssMb = 5.2,
                voluntaryCtxtSwitches = 600,
                nonvoluntaryCtxtSwitches = 300
            ),
            energySurvival = EnergySurvivalReport(
                energyScore = 670,
                survivalScore = 1000,
                packetDeliveryPct = 100.0,
                packetsSent = 113,
                packetsVerified = 113,
                packetsDropped = 0,
                energyMjPerMb = 7481.7,
                activePowerMw = 40.0,
                idleSleepPowerMw = 0.45,
                sleepWakeupsPerSec = 0.0
            )
        )

        val verdictRu = BenchAdviceEngine.analyze(repA, repB, "mirrlyengine", "amurcanov", AppLang.RU)
        assertEquals(WinnerSlot.B, verdictRu.winnerSlot)
        assertEquals("amurcanov", verdictRu.winnerName)
        assertEquals("mirrlyengine", verdictRu.loserName)
        assertEquals(15, verdictRu.scoreGap)
        assertTrue(verdictRu.summaryReason.isNotBlank())
        assertTrue(verdictRu.adviceList.any { it.category == "Сон" })
        assertTrue(verdictRu.adviceList.any { it.category == "Батарея" })
        assertTrue(verdictRu.adviceList.any { it.category == "Связь" })
        assertTrue(verdictRu.adviceList.any { it.category == "Процессор" })
        assertEquals(AdviceSeverity.HIGH, verdictRu.adviceList.first().severity)
        assertEquals(6, verdictRu.radarAxes.size)
        assertEquals(5, verdictRu.pillars.size)
        assertTrue(verdictRu.strengthsA.isNotEmpty())
        assertTrue(verdictRu.strengthsB.isNotEmpty())
        assertTrue(verdictRu.weaknessesA.isNotEmpty())
        assertTrue(verdictRu.detailedConclusions.size >= 4)
    }

    @Test
    fun singleRunReturnsGradeAndBalancedFallbackAdvice() {
        val healthy = BenchReport(
            summary = BenchSummary(
                score = 880,
                sustainedMbps = 1525.0,
                chatRps = 605.0,
                p50Ms = 6.3,
                p99Ms = 10.9,
                cpuMsPerMb = 2.5,
                peakRssMb = 45.0
            )
        )
        val vEn = BenchAdviceEngine.analyze(healthy, null, "mirrlyengine", null, AppLang.EN)
        assertEquals(WinnerSlot.SINGLE, vEn.winnerSlot)
        assertEquals("Excellent", vEn.gradeLabel)
        assertTrue(vEn.adviceList.isNotEmpty())
    }

    @Test
    fun tieBreakStillProducesUsefulAdvice() {
        val a = BenchReport(summary = BenchSummary(score = 700, sustainedMbps = 120.0))
        val b = BenchReport(summary = BenchSummary(score = 700, sustainedMbps = 110.0))
        val verdict = BenchAdviceEngine.analyze(a, b, "CoreA", "CoreB", AppLang.RU)
        assertEquals(WinnerSlot.TIE, verdict.winnerSlot)
        assertTrue(verdict.adviceList.isNotEmpty())
    }

    @Test
    fun analyzeMultiRanksFiveEnginesWithFullDigestAndStrengths() {
        val entries = listOf(
            NamedReport("mirrlyengine", BenchReport(totalDurationMs = 900_000L, summary = BenchSummary(score = 860, sustainedMbps = 1400.0, chatRps = 620.0, p99Ms = 8.5, cpuMsPerMb = 2.1, peakRssMb = 12.0))),
            NamedReport("amurcanov", BenchReport(totalDurationMs = 900_000L, summary = BenchSummary(score = 790, sustainedMbps = 880.0, chatRps = 480.0, p99Ms = 14.2, cpuMsPerMb = 3.5, peakRssMb = 9.0))),
            NamedReport("tg-ws-rs", BenchReport(totalDurationMs = 900_000L, summary = BenchSummary(score = 815, sustainedMbps = 1100.0, chatRps = 550.0, p99Ms = 6.2, cpuMsPerMb = 2.8, peakRssMb = 18.0))),
            NamedReport("mtg-go", BenchReport(totalDurationMs = 900_000L, summary = BenchSummary(score = 720, sustainedMbps = 620.0, chatRps = 390.0, p99Ms = 24.0, cpuMsPerMb = 5.4, peakRssMb = 24.0))),
            NamedReport("telemt", BenchReport(totalDurationMs = 900_000L, summary = BenchSummary(score = 765, sustainedMbps = 740.0, chatRps = 500.0, p99Ms = 11.4, cpuMsPerMb = 3.1, peakRssMb = 14.0)))
        )
        val multi = BenchAdviceEngine.analyzeMulti(entries, AppLang.RU)
        assertEquals(5, multi.entriesCount)
        assertEquals(5, multi.ranked.size)
        assertEquals("mirrlyengine", multi.ranked[0].label)
        assertEquals("tg-ws-rs", multi.ranked[1].label)
        assertEquals("mtg-go", multi.ranked[4].label)
        assertEquals(6, multi.radarAxes.size)
        assertEquals(5, multi.radarAxes[0].values.size)
        assertEquals(5, multi.pillars.size)
        assertTrue(multi.ranked.all { it.strengths.isNotEmpty() })
        assertTrue(multi.ranked[4].adviceList.isNotEmpty())
        assertTrue(multi.detailedConclusions.any { it.title.contains("15 мин") })
    }

    @Test
    fun scoreGapUnder25ShowsNearParityAndSuppressesNonCriticalHighEnergyAlert() {
        val healthyA = BenchReport(
            summary = BenchSummary(score = 812, sustainedMbps = 1200.0, chatRps = 500.0, p99Ms = 12.0, throttlingRatio = 1.0),
            energySurvival = EnergySurvivalReport(
                energyScore = 820,
                survivalScore = 1000,
                packetDeliveryPct = 100.0,
                packetsSent = 200,
                packetsVerified = 200,
                energyMjPerMb = 8.0,
                estMahPer100Mb = 0.058,
                activePowerMw = 90.0,
                idleSleepPowerMw = 0.3,
                sleepWakeupsPerSec = 0.0,
                screenWakeSurvivalPct = 100.0
            )
        )
        val healthyB = BenchReport(
            summary = BenchSummary(score = 800, sustainedMbps = 1150.0, chatRps = 490.0, p99Ms = 13.0, throttlingRatio = 1.0),
            energySurvival = EnergySurvivalReport(
                energyScore = 760,
                survivalScore = 1000,
                packetDeliveryPct = 100.0,
                packetsSent = 200,
                packetsVerified = 200,
                energyMjPerMb = 12.5,
                estMahPer100Mb = 0.090,
                activePowerMw = 130.0,
                idleSleepPowerMw = 0.4,
                sleepWakeupsPerSec = 0.0,
                screenWakeSurvivalPct = 100.0
            )
        )
        val verdict = BenchAdviceEngine.analyze(healthyA, healthyB, "CoreA", "CoreB", AppLang.RU)
        assertEquals(12, verdict.scoreGap)
        assertTrue(verdict.summaryReason.contains("паритет") || verdict.summaryReason.contains("Минимальный"))
        assertTrue(verdict.adviceList.none { it.severity == AdviceSeverity.HIGH })
    }

    @Test
    fun unmeasuredEnergyAndDeadEngineDoNotGetFake100PctSavingsOr100Latency() {
        val working = BenchReport(
            summary = BenchSummary(score = 780, sustainedMbps = 0.015, chatRps = 8.2, p99Ms = 420.0, cpuMsPerMb = 12.0),
            energySurvival = EnergySurvivalReport(
                energyScore = 750,
                survivalScore = 990,
                packetDeliveryPct = 100.0,
                packetsSent = 200,
                packetsVerified = 200,
                energyMjPerMb = 0.0,
                energyMjPer1kRpc = 180.0
            )
        )
        val deadAttach = BenchReport(
            summary = BenchSummary(score = 180, sustainedMbps = 0.0, chatRps = 0.0, p99Ms = 0.0, cpuMsPerMb = 0.0),
            energySurvival = EnergySurvivalReport(
                energyScore = 0,
                survivalScore = 0,
                packetDeliveryPct = 0.0,
                packetsSent = 100,
                packetsVerified = 0,
                packetsDropped = 100,
                energyMjPerMb = 0.0,
                energyMjPer1kRpc = 0.0
            )
        )
        val verdict = BenchAdviceEngine.analyze(working, deadAttach, "mirrly", "dead", AppLang.RU)
        assertTrue(!verdict.summaryReason.contains("100%"))
        val latPillar = verdict.pillars.first { it.label.contains("p99") }
        assertEquals(0.0, latPillar.ptsB ?: -1.0, 0.01)
        assertEquals("—", latPillar.noteB)
        val tpPillar = verdict.pillars.first { it.label.contains("Медиа") }
        assertTrue(tpPillar.noteA.contains("Kbps"))
        assertTrue(tpPillar.ptsA > 10.0)
        val latAxis = verdict.radarAxes.first { it.label.contains("Отклик") }
        assertTrue((latAxis.valueB ?: 1f) <= 0.1f)
    }

    @Test
    fun denominatorTrapEmitsDedicatedAdviceInsteadOfFalseCpuBlame() {
        val winner = BenchReport(
            summary = BenchSummary(score = 720, sustainedMbps = 0.012, chatRps = 8.0, p99Ms = 300.0, cpuMsPerMb = 5200.0),
            processMetrics = ProcessMetrics(osCpuTotalMs = 203.1),
            energySurvival = EnergySurvivalReport(
                energyScore = 700, survivalScore = 1000, packetDeliveryPct = 100.0,
                packetsSent = 284, packetsVerified = 284, energyMjPer1kRpc = 150.0
            )
        )
        val loser = BenchReport(
            summary = BenchSummary(score = 670, sustainedMbps = 0.006, chatRps = 5.0, p99Ms = 450.0, cpuMsPerMb = 10480.0),
            processMetrics = ProcessMetrics(osCpuTotalMs = 187.5),
            energySurvival = EnergySurvivalReport(
                energyScore = 640, survivalScore = 936, packetDeliveryPct = 93.6,
                packetsSent = 172, packetsVerified = 161, packetsDropped = 11, energyMjPer1kRpc = 190.0
            )
        )
        val verdict = BenchAdviceEngine.analyze(winner, loser, "Python", "mirrly", AppLang.RU)
        assertTrue(verdict.adviceList.any { it.title.contains("знаменател", ignoreCase = true) })
        assertTrue(verdict.weaknessesB.any { it.area.contains("Знаменатель", ignoreCase = true) })
    }
}
