package com.mirrly.bench.core

import java.util.Locale
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class WinnerSlot { A, B, TIE, SINGLE }
enum class AdviceSeverity { HIGH, MEDIUM, TIP }

data class AdviceItem(
    val category: String,
    val severity: AdviceSeverity,
    val title: String,
    val detail: String,
    val action: String,
    val metricTag: String = ""
)

data class RadarAxis(
    val label: String,
    val valueA: Float,
    val valueB: Float?
)

data class ScorePillar(
    val label: String,
    val ptsA: Double,
    val ptsB: Double?,
    val maxPts: Double,
    val noteA: String,
    val noteB: String?
)

data class EngineHighlight(
    val area: String,
    val text: String,
    val metricTag: String = ""
)

data class ConclusionBlock(
    val title: String,
    val body: String
)

data class MultiRadarAxis(
    val label: String,
    val values: List<Float>
)

data class MultiScorePillar(
    val label: String,
    val maxPts: Double,
    val pts: List<Double>,
    val notes: List<String>
)

data class RankedEngineSummary(
    val originalIndex: Int,
    val rank: Int,
    val label: String,
    val score: Int,
    val gapFromLeader: Int,
    val strengths: List<EngineHighlight>,
    val weaknesses: List<EngineHighlight>,
    val adviceList: List<AdviceItem>
)

data class MultiBenchVerdict(
    val entriesCount: Int,
    val ranked: List<RankedEngineSummary>,
    val leaderIndex: Int,
    val leaderName: String,
    val isTieAtTop: Boolean,
    val headline: String,
    val summaryReason: String,
    val gradeLabel: String,
    val radarAxes: List<MultiRadarAxis>,
    val pillars: List<MultiScorePillar>,
    val detailedConclusions: List<ConclusionBlock>
)

data class BenchVerdict(
    val winnerSlot: WinnerSlot,
    val winnerName: String,
    val loserName: String,
    val scoreA: Int,
    val scoreB: Int?,
    val scoreGap: Int,
    val headline: String,
    val summaryReason: String,
    val gradeLabel: String,
    val adviceList: List<AdviceItem>,
    val radarAxes: List<RadarAxis>,
    val pillars: List<ScorePillar>,
    val strengthsA: List<EngineHighlight>,
    val weaknessesA: List<EngineHighlight>,
    val strengthsB: List<EngineHighlight>,
    val weaknessesB: List<EngineHighlight>,
    val detailedConclusions: List<ConclusionBlock>
)

object BenchAdviceEngine {

    fun analyze(
        repA: BenchReport,
        repB: BenchReport?,
        nameA: String,
        nameB: String?,
        lang: AppLang
    ): BenchVerdict {
        val ru = lang == AppLang.RU
        val scoreA = repA.carrierSim?.overallSurvivalScore ?: repA.summary.score
        val radar = computeRadarAxes(repA, repB, ru)
        val pillars = computeScorePillars(repA, repB, ru)

        if (repB == null || nameB == null) {
            val grade = gradeLabelFor(scoreA, ru)
            val advice = buildAbsoluteAdvice(repA, ru)
            val summary = buildSingleSummary(repA, scoreA, ru)
            val (strA, weakA) = extractSingleHighlights(repA, ru)
            val conclusions = buildSingleConclusions(repA, nameA, scoreA, grade, strA, weakA, ru)
            return BenchVerdict(
                winnerSlot = WinnerSlot.SINGLE,
                winnerName = nameA,
                loserName = "",
                scoreA = scoreA,
                scoreB = null,
                scoreGap = 0,
                headline = nameA,
                summaryReason = summary,
                gradeLabel = grade,
                adviceList = advice,
                radarAxes = radar,
                pillars = pillars,
                strengthsA = strA,
                weaknessesA = weakA,
                strengthsB = emptyList(),
                weaknessesB = emptyList(),
                detailedConclusions = conclusions
            )
        }

        val scoreB = repB.carrierSim?.overallSurvivalScore ?: repB.summary.score
        val gap = abs(scoreA - scoreB)
        val slot = when {
            scoreA > scoreB -> WinnerSlot.A
            scoreB > scoreA -> WinnerSlot.B
            else -> WinnerSlot.TIE
        }
        val winner = when (slot) {
            WinnerSlot.A -> repA
            WinnerSlot.B -> repB
            else -> pickTieLeader(repA, repB)
        }
        val loser = if (winner === repA) repB else repA
        val winnerName = if (winner === repA) nameA else nameB
        val loserName = if (loser === repA) nameA else nameB

        val summary = buildDuelSummary(winner, loser, slot == WinnerSlot.TIE, gap, ru)
        val advice = buildDuelAdvice(loser = loser, winner = winner, isTie = (slot == WinnerSlot.TIE), scoreGap = gap, ru = ru)
        val (strA, weakA) = extractDuelHighlights(self = repA, rival = repB, ru = ru)
        val (strB, weakB) = extractDuelHighlights(self = repB, rival = repA, ru = ru)
        val conclusions = buildDuelConclusions(
            repA = repA,
            repB = repB,
            nameA = nameA,
            nameB = nameB,
            slot = slot,
            winnerName = winnerName,
            loserName = loserName,
            gap = gap,
            strA = strA,
            weakA = weakA,
            strB = strB,
            weakB = weakB,
            ru = ru
        )
        val headline = if (slot == WinnerSlot.TIE) {
            if (ru) "Равный результат ($scoreA)" else "Tie ($scoreA)"
        } else {
            winnerName
        }

        return BenchVerdict(
            winnerSlot = slot,
            winnerName = winnerName,
            loserName = loserName,
            scoreA = scoreA,
            scoreB = scoreB,
            scoreGap = gap,
            headline = headline,
            summaryReason = summary,
            gradeLabel = gradeLabelFor(winner.carrierSim?.overallSurvivalScore ?: winner.summary.score, ru),
            adviceList = advice,
            radarAxes = radar,
            pillars = pillars,
            strengthsA = strA,
            weaknessesA = weakA,
            strengthsB = strB,
            weaknessesB = weakB,
            detailedConclusions = conclusions
        )
    }

    private fun computeScorePillars(a: BenchReport, b: BenchReport?, ru: Boolean): List<ScorePillar> {
        val trueMaxMbps = max(a.summary.sustainedMbps, b?.summary?.sustainedMbps ?: 0.0)
        val subMbpsScale = trueMaxMbps > 0.0 && trueMaxMbps < 1.0
        val maxChat = max(a.summary.chatRps, b?.summary?.chatRps ?: 0.0)
        val subChatScale = maxChat > 0.0 && maxChat < 50.0

        fun calc(r: BenchReport): DoubleArray {
            val s = r.summary
            val micro0 = r.microResults.firstOrNull()
            val throughputPts = when {
                s.sustainedMbps <= 0.0 -> 0.0
                subMbpsScale -> min(450.0, 280.0 * (s.sustainedMbps / max(0.0001, trueMaxMbps)))
                else -> min(450.0, s.sustainedMbps * 0.85)
            }
            val chatPts = when {
                s.chatRps <= 0.0 -> 0.0
                subChatScale -> min(220.0, 175.0 * (s.chatRps / max(0.1, maxChat)))
                else -> min(220.0, s.chatRps * 0.15)
            }
            val latencyPts = if (s.p99Ms > 0.0) 160.0 / (1.0 + s.p99Ms * 0.05) else 0.0
            val stabilityPts = min(110.0, max(0.0, s.throttlingRatio * 100.0))
            val microPts = micro0?.throughputMbps?.let { min(120.0, it / 150.0) } ?: 0.0
            return doubleArrayOf(throughputPts, chatPts, latencyPts, stabilityPts, microPts)
        }

        val pA = calc(a)
        val pB = b?.let(::calc)
        val microA = a.microResults.firstOrNull()?.throughputMbps
        val microB = b?.microResults?.firstOrNull()?.throughputMbps

        return listOf(
            ScorePillar(
                label = if (ru) "Медиапоток" else "Throughput",
                ptsA = pA[0],
                ptsB = pB?.get(0),
                maxPts = 450.0,
                noteA = fmtMbps(a.summary.sustainedMbps),
                noteB = b?.let { fmtMbps(it.summary.sustainedMbps) }
            ),
            ScorePillar(
                label = if (ru) "Чат RPC" else "Chat RPC",
                ptsA = pA[1],
                ptsB = pB?.get(1),
                maxPts = 220.0,
                noteA = "${fmt0(a.summary.chatRps)} rps",
                noteB = b?.let { "${fmt0(it.summary.chatRps)} rps" }
            ),
            ScorePillar(
                label = if (ru) "Отклик p99" else "Latency p99",
                ptsA = pA[2],
                ptsB = pB?.get(2),
                maxPts = 160.0,
                noteA = if (a.summary.p99Ms > 0.0) "${fmt1(a.summary.p99Ms)} ms" else "—",
                noteB = b?.let { if (it.summary.p99Ms > 0.0) "${fmt1(it.summary.p99Ms)} ms" else "—" }
            ),
            ScorePillar(
                label = if (ru) "Стабильность" else "Stability",
                ptsA = pA[3],
                ptsB = pB?.get(3),
                maxPts = 110.0,
                noteA = "${fmt0(a.summary.throttlingRatio * 100.0)}%",
                noteB = b?.let { "${fmt0(it.summary.throttlingRatio * 100.0)}%" }
            ),
            ScorePillar(
                label = if (ru) "Крипто AES" else "Crypto AES",
                ptsA = pA[4],
                ptsB = pB?.get(4),
                maxPts = 120.0,
                noteA = microA?.takeIf { it > 0 }?.let { "${fmt0(it)} Mbps" } ?: "—",
                noteB = microB?.takeIf { it > 0 }?.let { "${fmt0(it)} Mbps" } ?: if (b != null) "—" else null
            )
        )
    }

    private fun computeRadarAxes(a: BenchReport, b: BenchReport?, ru: Boolean): List<RadarAxis> {
        val trueMaxMbps = max(a.summary.sustainedMbps, b?.summary?.sustainedMbps ?: 0.0)
        val maxRps = max(1.0, max(a.summary.chatRps, b?.summary?.chatRps ?: 0.0))

        fun speedVal(r: BenchReport): Float {
            val s = r.summary
            return if (trueMaxMbps >= 1.0) {
                val refMax = max(10.0, trueMaxMbps)
                (0.15f + 0.85f * (log10(1.0 + s.sustainedMbps) / log10(1.0 + max(refMax, 100.0))).toFloat()).coerceIn(0.1f, 1f)
            } else if (trueMaxMbps > 0.0 || maxRps > 1.0) {
                val kbpsFrac = if (trueMaxMbps > 0.0) s.sustainedMbps / trueMaxMbps else 0.0
                val rpsFrac = s.chatRps / maxRps
                (0.12f + 0.83f * (0.55 * kbpsFrac + 0.45 * rpsFrac).toFloat()).coerceIn(0.08f, 1f)
            } else {
                0.08f
            }
        }

        fun energyVal(r: BenchReport): Float {
            val es = r.energySurvival
            return if (es != null && es.energyScore > 0) {
                (es.energyScore / 1000f).coerceIn(0.1f, 1f)
            } else if (r.summary.cpuMsPerMb > 0) {
                (1f / (1f + (r.summary.cpuMsPerMb / 10.0).toFloat())).coerceIn(0.12f, 1f)
            } else {
                0.08f
            }
        }

        fun latencyVal(r: BenchReport): Float {
            val p99 = r.summary.p99Ms
            if (p99 <= 0.0) return 0.08f
            val best = listOfNotNull(a.summary.p99Ms.takeIf { it > 0 }, b?.summary?.p99Ms?.takeIf { it > 0 }).minOrNull() ?: p99
            val absTerm = (1.0 / (1.0 + p99 / 120.0))
            val relTerm = best / p99
            return ((absTerm * 0.45 + relTerm * 0.55)).toFloat().coerceIn(0.1f, 1f)
        }

        fun linkVal(r: BenchReport): Float {
            val es = r.energySurvival
            return if (es != null && es.survivalScore > 0) {
                (es.survivalScore / 1000f).coerceIn(0.1f, 1f)
            } else if (es != null && es.packetsSent > 0L && es.packetDeliveryPct < 10.0) {
                0.08f
            } else {
                val errPenalty = (r.summary.totalErrors * 0.08).coerceAtMost(0.6)
                (r.summary.throttlingRatio - errPenalty).toFloat().coerceIn(0.12f, 1f)
            }
        }

        fun coolVal(r: BenchReport): Float {
            val es = r.energySurvival
            if (es != null && es.thermalHeadroomScore > 0) {
                return (es.thermalHeadroomScore / 100f).coerceIn(0.1f, 1f)
            }
            val d = r.deviceHardware?.socTempDeltaC ?: 0.0
            return when {
                d <= 0.0 -> 0.92f
                d <= 1.5 -> 0.78f
                d <= 4.0 -> 0.58f
                else -> 0.35f
            }
        }

        fun memVal(r: BenchReport): Float {
            val rss = r.processMetrics?.peakRssMb ?: r.summary.peakRssMb
            if (rss <= 0.0) return 0.75f
            return (1.0 / (1.0 + rss / 80.0)).toFloat().coerceIn(0.15f, 1f)
        }

        return listOf(
            RadarAxis(if (ru) "Скорость" else "Speed", speedVal(a), b?.let(::speedVal)),
            RadarAxis(if (ru) "Энергия" else "Battery", energyVal(a), b?.let(::energyVal)),
            RadarAxis(if (ru) "Отклик" else "Latency", latencyVal(a), b?.let(::latencyVal)),
            RadarAxis(if (ru) "Связь" else "Link", linkVal(a), b?.let(::linkVal)),
            RadarAxis(if (ru) "Холод" else "Cool", coolVal(a), b?.let(::coolVal)),
            RadarAxis(if (ru) "Память" else "Memory", memVal(a), b?.let(::memVal))
        )
    }

    private fun extractDuelHighlights(
        self: BenchReport,
        rival: BenchReport,
        ru: Boolean
    ): Pair<List<EngineHighlight>, List<EngineHighlight>> {
        val str = mutableListOf<EngineHighlight>()
        val weak = mutableListOf<EngineHighlight>()
        val esS = self.energySurvival
        val esR = rival.energySurvival
        val pmS = self.processMetrics
        val pmR = rival.processMetrics
        val hwS = self.deviceHardware
        val hwR = rival.deviceHardware

        // Battery & Energy
        if (esS != null && esR != null) {
            if (hasMeasuredEnergy(esS) && hasMeasuredEnergy(esR) &&
                esS.packetDeliveryPct >= 50.0 && esR.packetDeliveryPct >= 50.0
            ) {
                val metricS = effectiveEnergyMetric(esS)
                val metricR = effectiveEnergyMetric(esR)
                val unitLabel = if (esS.energyMjPerMb > 0.0 && esR.energyMjPerMb > 0.0) {
                    if (ru) "на каждом мегабайте" else "per megabyte"
                } else {
                    if (ru) "на 1k чат-запросов" else "per 1k RPC"
                }
                if (metricS > 0.0 && metricS < metricR * 0.93) {
                    val save = pctMore(metricR, metricS)
                    str += EngineHighlight(
                        if (ru) "Батарея" else "Battery",
                        if (ru) "Экономит ~$save% энергии ($unitLabel)" else "Saves ~$save% energy ($unitLabel)",
                        "${fmtEnergyCost(esS)} vs ${fmtEnergyCost(esR)}"
                    )
                } else if (metricR > 0.0 && metricS > metricR * 1.08) {
                    weak += EngineHighlight(
                        if (ru) "Батарея" else "Battery",
                        if (ru) "Выше расход энергии ($unitLabel)" else "Higher energy cost ($unitLabel)",
                        "${fmtEnergyCost(esS)} vs ${fmtEnergyCost(esR)}"
                    )
                }
            }

            if (esS.energyScore > 0 && esS.packetDeliveryPct >= 50.0 &&
                esS.idleSleepPowerMw <= 0.65 && esS.sleepWakeupsPerSec <= 0.1
            ) {
                str += EngineHighlight(
                    if (ru) "Сон" else "Sleep",
                    if (ru) "Идеально тихий сон без фоновых будильников" else "Near-zero sleep power with zero background wakeups",
                    "${fmt2(esS.idleSleepPowerMw)} mW · ${fmt2(esS.sleepWakeupsPerSec)} /s"
                )
            } else if (esS.sleepWakeupsPerSec > 0.5 && esS.sleepWakeupsPerSec > esR.sleepWakeupsPerSec + 0.3) {
                weak += EngineHighlight(
                    if (ru) "Сон" else "Sleep",
                    if (ru) "Часто будит процессор при выключенном экране" else "Wakes CPU frequently in sleep mode",
                    "${fmt2(esS.sleepWakeupsPerSec)} /s"
                )
            }

            if (esS.packetDeliveryPct >= 99.9 && esS.packetsDropped == 0L) {
                str += EngineHighlight(
                    if (ru) "Связь" else "Delivery",
                    if (ru) "100% доставка пакетов без единой потери" else "100% packet delivery without drops",
                    "${esS.packetsVerified}/${esS.packetsSent}"
                )
            } else if (esS.packetDeliveryPct < 98.0 || esS.packetsDropped > esR.packetsDropped) {
                weak += EngineHighlight(
                    if (ru) "Связь" else "Delivery",
                    if (ru) "Были потери пакетов при доставке" else "Dropped packets under multi-domain test",
                    "${fmtPct(esS.packetDeliveryPct)} (${esS.packetsDropped} drop)"
                )
            }
        }

        // Throughput & Chat RPS
        if (self.summary.sustainedMbps > rival.summary.sustainedMbps * 1.06 && self.summary.sustainedMbps > 0.0) {
            str += EngineHighlight(
                if (ru) "Скорость" else "Speed",
                if (ru) "Выше пропускная способность потока" else "Higher sustained stream throughput",
                fmtMbps(self.summary.sustainedMbps)
            )
        } else if (rival.summary.sustainedMbps > self.summary.sustainedMbps * 1.12 && rival.summary.sustainedMbps > 0.0) {
            weak += EngineHighlight(
                if (ru) "Скорость" else "Speed",
                if (ru) "Ниже потоковая скорость передачи" else "Lower sustained throughput",
                "${fmtMbps(self.summary.sustainedMbps)} vs ${fmtMbps(rival.summary.sustainedMbps)}"
            )
        }

        if (self.summary.chatRps > rival.summary.chatRps * 1.15 && self.summary.chatRps > 0.0) {
            str += EngineHighlight(
                if (ru) "Чат" else "Chat",
                if (ru) "Обрабатывает больше сообщений в секунду" else "Higher chat RPC rate per second",
                "${fmt0(self.summary.chatRps)} vs ${fmt0(rival.summary.chatRps)} rps"
            )
        }

        // Latency p99
        if (self.summary.p99Ms > 0 && rival.summary.p99Ms > 0 && self.summary.p99Ms < rival.summary.p99Ms * 0.85) {
            str += EngineHighlight(
                if (ru) "Отклик" else "Latency",
                if (ru) "Быстрее отклик и нет длинных подвисаний (p99)" else "Much lower tail latency spikes (p99)",
                "${fmt1(self.summary.p99Ms)} vs ${fmt1(rival.summary.p99Ms)} ms"
            )
        } else if (self.summary.p99Ms > 120.0 && rival.summary.p99Ms > 0 && self.summary.p99Ms > rival.summary.p99Ms * 1.25) {
            weak += EngineHighlight(
                if (ru) "Отклик" else "Latency",
                if (ru) "Редкие запросы проседают по задержке (p99)" else "High tail latency spikes (p99)",
                "${fmt0(self.summary.p99Ms)} vs ${fmt0(rival.summary.p99Ms)} ms"
            )
        }

        // CPU & Kernel
        if (self.summary.cpuMsPerMb > 0 && (rival.summary.cpuMsPerMb == 0.0 || self.summary.cpuMsPerMb < rival.summary.cpuMsPerMb * 0.88)) {
            str += EngineHighlight(
                if (ru) "Процессор" else "CPU",
                if (ru) "Меньше грузит CPU на каждый мегабайт" else "Lower CPU cost per megabyte",
                "${fmt2(self.summary.cpuMsPerMb)} ms/MB"
            )
        } else if (self.summary.cpuMsPerMb > 5.0 && rival.summary.cpuMsPerMb > 0 && self.summary.cpuMsPerMb > rival.summary.cpuMsPerMb * 1.2) {
            if (isDenominatorTrap(self, rival)) {
                weak += EngineHighlight(
                    if (ru) "Знаменатель CPU" else "CPU denominator",
                    if (ru) "CPU мс/МБ выше из-за меньшего объёма трафика при схожем общем CPU" else "Higher CPU/MB due to lower delivered volume at comparable total CPU",
                    "${fmt2(self.summary.cpuMsPerMb)} ms/MB"
                )
            } else {
                weak += EngineHighlight(
                    if (ru) "Процессор" else "CPU",
                    if (ru) "Больше нагрузки на процессор при передаче" else "Higher CPU cost per megabyte",
                    "${fmt2(self.summary.cpuMsPerMb)} ms/MB"
                )
            }
        }
        if (pmS != null && pmR != null && pmS.osCpuTotalMs > 0 && pmS.osCpuTotalMs < pmR.osCpuTotalMs * 0.85) {
            str += EngineHighlight(
                if (ru) "Процессор" else "CPU",
                if (ru) "Меньше суммарного времени работы CPU" else "Lower total OS CPU usage",
                "${fmt0(pmS.osCpuTotalMs)} vs ${fmt0(pmR.osCpuTotalMs)} ms"
            )
        }
        if (pmS != null && pmS.osCpuTotalMs > 50.0 && pmS.osCpuKernelMs / pmS.osCpuTotalMs > 0.58) {
            val kPct = ((pmS.osCpuKernelMs / pmS.osCpuTotalMs) * 100.0).toInt()
            weak += EngineHighlight(
                if (ru) "Ядро ОС" else "Kernel",
                if (ru) "Много мелких системных вызовов ядра ($kPct%)" else "High OS kernel syscall overhead ($kPct%)",
                "${fmt0(pmS.osCpuKernelMs)} ms"
            )
        }

        // Memory
        val rssS = pmS?.peakRssMb ?: self.summary.peakRssMb
        val rssR = pmR?.peakRssMb ?: rival.summary.peakRssMb
        if (rssS > 0 && rssR > 0 && rssS < rssR * 0.78) {
            str += EngineHighlight(
                if (ru) "Память" else "Memory",
                if (ru) "Компактнее по оперативной памяти" else "Smaller RAM footprint",
                "${fmt1(rssS)} vs ${fmt1(rssR)} MB"
            )
        } else if (rssS > 80.0 || (rssR > 0 && rssS > rssR * 1.35)) {
            weak += EngineHighlight(
                if (ru) "Память" else "Memory",
                if (ru) "Занимает больше оперативной памяти" else "Higher peak RAM usage",
                "${fmt1(rssS)} MB"
            )
        }

        // Thermals
        if (hwS != null && hwR != null && hwS.socTempDeltaC < hwR.socTempDeltaC - 1.2) {
            str += EngineHighlight(
                if (ru) "Нагрев" else "Thermal",
                if (ru) "Лучше держит температуру процессора" else "Runs cooler on SoC temperature",
                "${signed1(hwS.socTempDeltaC)}°C"
            )
        } else if (hwS != null && hwS.socTempDeltaC > 3.0) {
            weak += EngineHighlight(
                if (ru) "Нагрев" else "Thermal",
                if (ru) "Ощутимый нагрев процессора под нагрузкой" else "Significant SoC heat rise under load",
                "${signed1(hwS.socTempDeltaC)}°C"
            )
        }

        if (self.summary.totalErrors > 0) {
            weak += EngineHighlight(
                if (ru) "Ошибки" else "Errors",
                if (ru) "Зафиксированы ошибки соединений (${self.summary.totalErrors})" else "Recorded ${self.summary.totalErrors} connection errors",
                "${self.summary.totalErrors} err"
            )
        }

        if (str.isEmpty()) {
            str += EngineHighlight(
                if (ru) "Стабильность" else "Baseline",
                if (ru) "Ровно прошёл все этапы без аварийных сбоев" else "Completed benchmark scenarios steadily",
                if (ru) "${self.summary.score} б." else "${self.summary.score} pts"
            )
        }
        return str.take(5) to weak.take(5)
    }

    private fun extractSingleHighlights(r: BenchReport, ru: Boolean): Pair<List<EngineHighlight>, List<EngineHighlight>> {
        val str = mutableListOf<EngineHighlight>()
        val weak = mutableListOf<EngineHighlight>()
        val es = r.energySurvival
        val hw = r.deviceHardware
        val pm = r.processMetrics

        if (es != null) {
            if (es.packetDeliveryPct >= 99.5) {
                str += EngineHighlight(if (ru) "Связь" else "Link", if (ru) "Надёжная доставка всех сообщений" else "Reliable message delivery", fmtPct(es.packetDeliveryPct))
            } else {
                weak += EngineHighlight(if (ru) "Связь" else "Link", if (ru) "Есть потери пакетов при передаче" else "Packet drops detected", fmtPct(es.packetDeliveryPct))
            }
            if (es.idleSleepPowerMw <= 1.0 && es.sleepWakeupsPerSec <= 0.3) {
                str += EngineHighlight(if (ru) "Сон" else "Sleep", if (ru) "Не разряжает телефон в режиме сна" else "Quiet idle standby", "${fmt2(es.idleSleepPowerMw)} mW")
            } else if (es.sleepWakeupsPerSec > 0.5) {
                weak += EngineHighlight(if (ru) "Сон" else "Sleep", if (ru) "Частые пробуждения во сне" else "Frequent sleep wakeups", "${fmt2(es.sleepWakeupsPerSec)} /s")
            }
            if (es.zombieSocketsCaught > 0) {
                weak += EngineHighlight(if (ru) "Сокеты" else "Sockets", if (ru) "Обнаружены зависшие соединения" else "Zombie sockets found", "${es.zombieSocketsCaught}")
            }
        }
        if (r.summary.sustainedMbps >= 500.0) {
            str += EngineHighlight(if (ru) "Скорость" else "Speed", if (ru) "Высокий потоковый пропуск (медиа)" else "High sustained media throughput", fmtMbps(r.summary.sustainedMbps))
        }
        if (r.summary.p99Ms in 0.01..25.0) {
            str += EngineHighlight(if (ru) "Отклик" else "Latency", if (ru) "Мгновенный отклик без задержек p99" else "Ultra-low tail latency p99", "${fmt1(r.summary.p99Ms)} ms")
        } else if (r.summary.p99Ms > 150.0) {
            weak += EngineHighlight(if (ru) "Отклик" else "Latency", if (ru) "Высокий пик задержки p99" else "High p99 latency spikes", "${fmt0(r.summary.p99Ms)} ms")
        }
        if (r.summary.cpuMsPerMb in 0.01..3.5) {
            str += EngineHighlight(if (ru) "Процессор" else "CPU", if (ru) "Экономичная обработка данных CPU" else "Low CPU overhead per MB", "${fmt2(r.summary.cpuMsPerMb)} ms/MB")
        }
        if (hw != null && hw.socTempDeltaC > 2.5) {
            weak += EngineHighlight(if (ru) "Нагрев" else "Thermal", if (ru) "Процессор греется под нагрузкой" else "Noticeable SoC heating", "${signed1(hw.socTempDeltaC)}°C")
        }
        val rss = pm?.peakRssMb ?: r.summary.peakRssMb
        if (rss > 90.0) {
            weak += EngineHighlight(if (ru) "Память" else "Memory", if (ru) "Повышенный расход RAM" else "High RAM usage", "${fmt1(rss)} MB")
        }
        if (str.isEmpty()) {
            str += EngineHighlight(if (ru) "Итог" else "Summary", if (ru) "Уверенное прохождение профильных этапов" else "Consistent run across benchmark stages", if (ru) "${r.summary.score} б." else "${r.summary.score} pts")
        }
        return str.take(5) to weak.take(5)
    }

    private fun buildDuelConclusions(
        repA: BenchReport,
        repB: BenchReport,
        nameA: String,
        nameB: String,
        slot: WinnerSlot,
        winnerName: String,
        loserName: String,
        gap: Int,
        strA: List<EngineHighlight>,
        weakA: List<EngineHighlight>,
        strB: List<EngineHighlight>,
        weakB: List<EngineHighlight>,
        ru: Boolean
    ): List<ConclusionBlock> {
        val blocks = mutableListOf<ConclusionBlock>()
        val esA = repA.energySurvival
        val esB = repB.energySurvival

        // 1. Main Verdict & Practical Recommendation
        val mainBody = if (ru) {
            val lead = when {
                slot == WinnerSlot.TIE -> "Оба движка завершили проверку с равным счётом ${repA.summary.score} б. (эталон 1000)."
                gap < 25 -> "Формально впереди «$winnerName», но отрыв минимален — всего $gap ${if (gap == 1) "балл" else if (gap in 2..4) "балла" else "баллов"} (${repA.summary.score} против ${repB.summary.score}, почти паритет)."
                else -> "В общем зачёте победил «$winnerName», опередив «$loserName» на $gap ${if (gap == 1) "балл" else if (gap in 2..4) "балла" else "баллов"} (${repA.summary.score} против ${repB.summary.score})."
            }
            val adviceChoice = if (hasMeasuredEnergy(esA) && hasMeasuredEnergy(esB) && esA!!.packetDeliveryPct >= 50.0 && esB!!.packetDeliveryPct >= 50.0) {
                val batteryWinner = if (effectiveEnergyMetric(esA) <= effectiveEnergyMetric(esB)) nameA else nameB
                val speedWinner = if (repA.summary.p99Ms > 0 && (repB.summary.p99Ms == 0.0 || repA.summary.p99Ms < repB.summary.p99Ms)) nameA else nameB
                if (batteryWinner == speedWinner) {
                    " Для повседневной работы на телефоне «$batteryWinner» предпочтительнее сразу и по заряду, и по отзывчивости."
                } else {
                    " Если важнее максимальная экономия батареи — выбирайте «$batteryWinner»; если критичен минимальный пик задержки в чатах — лучше проявляет себя «$speedWinner»."
                }
            } else {
                val faster = if (repA.summary.sustainedMbps >= repB.summary.sustainedMbps) nameA else nameB
                " По чистой пропускной способности лидирует «$faster» (${fmtMbps(max(repA.summary.sustainedMbps, repB.summary.sustainedMbps))})."
            }
            lead + adviceChoice
        } else {
            val lead = when {
                slot == WinnerSlot.TIE -> "Both engines finished tied at ${repA.summary.score} pts (ref 1000)."
                gap < 25 -> "$winnerName holds a narrow $gap-pt lead over $loserName (${repA.summary.score} vs ${repB.summary.score} — near parity)."
                else -> "$winnerName wins overall by $gap pts (${repA.summary.score} vs ${repB.summary.score})."
            }
            lead
        }
        blocks += ConclusionBlock(
            title = if (ru) "Главный вывод и кого выбрать" else "Overall Verdict & Choice",
            body = mainBody
        )

        // 2. Explicit Strengths of BOTH Engines
        val aBest = strA.joinToString("; ") { "${it.text.lowercase(Locale.getDefault())} (${it.metricTag})" }
        val bBest = strB.joinToString("; ") { "${it.text.lowercase(Locale.getDefault())} (${it.metricTag})" }
        blocks += ConclusionBlock(
            title = if (ru) "Сильные места обоих участников" else "Strengths of Both Engines",
            body = if (ru) {
                "• $nameA: $aBest.\n• $nameB: $bBest."
            } else {
                "• $nameA: $aBest.\n• $nameB: $bBest."
            }
        )

        // 3. Battery, Sleep & Heat
        if (esA != null && esB != null) {
            val hwA = repA.deviceHardware
            val hwB = repB.deviceHardware
            val thermNote = if (hwA != null && hwB != null) {
                if (ru) " Нагрев процессора SoC за тест: ${signed1(hwA.socTempDeltaC)}°C у A и ${signed1(hwB.socTempDeltaC)}°C у B."
                else " SoC temp change: ${signed1(hwA.socTempDeltaC)}°C (A) vs ${signed1(hwB.socTempDeltaC)}°C (B)."
            } else ""
            val costTextRu = if (hasMeasuredEnergy(esA) || hasMeasuredEnergy(esB)) {
                "Энергозатраты: ${fmtEnergyCost(esA)} у A и ${fmtEnergyCost(esB)} у B (активная мощность ${fmt0(esA.activePowerMw)} против ${fmt0(esB.activePowerMw)} мВт)."
            } else {
                "Энергопрофиль внешнего процесса не замерен (attach PID)."
            }
            val costTextEn = if (hasMeasuredEnergy(esA) || hasMeasuredEnergy(esB)) {
                "Energy cost: ${fmtEnergyCost(esA)} (A) vs ${fmtEnergyCost(esB)} (B); active power ${fmt0(esA.activePowerMw)} vs ${fmt0(esB.activePowerMw)} mW."
            } else {
                "Energy profile unavailable for attached process."
            }
            blocks += ConclusionBlock(
                title = if (ru) "Батарея, сон и нагрев" else "Battery, Sleep & Heat",
                body = if (ru) {
                    "$costTextRu В спящем режиме при погашенном экране A потребляет ${fmt2(esA.idleSleepPowerMw)} мВт (${fmt2(esA.sleepWakeupsPerSec)} пробуждений/с), а B — ${fmt2(esB.idleSleepPowerMw)} мВт (${fmt2(esB.sleepWakeupsPerSec)} пробуждений/с).$thermNote"
                } else {
                    "$costTextEn Sleep standby: ${fmt2(esA.idleSleepPowerMw)} mW (${fmt2(esA.sleepWakeupsPerSec)} wu/s) vs ${fmt2(esB.idleSleepPowerMw)} mW (${fmt2(esB.sleepWakeupsPerSec)} wu/s).$thermNote"
                }
            )
        }

        // 4. Speed, Latency & Reliability
        val delivNote = if (esA != null && esB != null) {
            if (ru) " Доставка сообщений по 4 доменам: ${fmtPct(esA.packetDeliveryPct)} у A против ${fmtPct(esB.packetDeliveryPct)} у B, возврат после сна экрана — ${fmt1(esA.screenWakeSurvivalPct)}% против ${fmt1(esB.screenWakeSurvivalPct)}%."
            else " 4-domain delivery: ${fmtPct(esA.packetDeliveryPct)} (A) vs ${fmtPct(esB.packetDeliveryPct)} (B)."
        } else ""
        blocks += ConclusionBlock(
            title = if (ru) "Скорость, задержка и связь" else "Speed, Latency & Link",
            body = if (ru) {
                "Средняя скорость потока составила ${fmtMbps(repA.summary.sustainedMbps)} (A) против ${fmtMbps(repB.summary.sustainedMbps)} (B), а чат-запросов в секунду — ${fmt0(repA.summary.chatRps)} против ${fmt0(repB.summary.chatRps)}. Хвост задержки p99: ${fmt1(repA.summary.p99Ms)} мс у A против ${fmt1(repB.summary.p99Ms)} мс у B.$delivNote"
            } else {
                "Throughput: ${fmtMbps(repA.summary.sustainedMbps)} vs ${fmtMbps(repB.summary.sustainedMbps)}; Chat RPS: ${fmt0(repA.summary.chatRps)} vs ${fmt0(repB.summary.chatRps)}; Tail p99: ${fmt1(repA.summary.p99Ms)} vs ${fmt1(repB.summary.p99Ms)} ms.$delivNote"
            }
        )

        // 5. CPU & Memory
        val pmA = repA.processMetrics
        val pmB = repB.processMetrics
        val rssA = pmA?.peakRssMb ?: repA.summary.peakRssMb
        val rssB = pmB?.peakRssMb ?: repB.summary.peakRssMb
        blocks += ConclusionBlock(
            title = if (ru) "Процессор и оперативная память" else "CPU & RAM",
            body = if (ru) {
                val cpuStr = if (pmA != null && pmB != null) {
                    "Процесс ОС использовал ${fmt0(pmA.osCpuTotalMs)} мс CPU у A и ${fmt0(pmB.osCpuTotalMs)} мс у B (${pmA.totalCtxtSwitches} против ${pmB.totalCtxtSwitches} переключений потоков)."
                } else {
                    "Затраты CPU на 1 МБ: ${fmt2(repA.summary.cpuMsPerMb)} против ${fmt2(repB.summary.cpuMsPerMb)} мс."
                }
                val weakNote = if (weakA.isNotEmpty() || weakB.isNotEmpty()) {
                    " Пиковая память: ${fmt1(rssA)} МБ (A) и ${fmt1(rssB)} МБ (B)."
                } else ""
                cpuStr + weakNote
            } else {
                "Peak RAM: ${fmt1(rssA)} MB (A) vs ${fmt1(rssB)} MB (B); CPU/MB: ${fmt2(repA.summary.cpuMsPerMb)} vs ${fmt2(repB.summary.cpuMsPerMb)} ms."
            }
        )

        return blocks
    }

    private fun buildSingleConclusions(
        r: BenchReport,
        name: String,
        score: Int,
        grade: String,
        str: List<EngineHighlight>,
        weak: List<EngineHighlight>,
        ru: Boolean
    ): List<ConclusionBlock> {
        val es = r.energySurvival
        val pm = r.processMetrics
        val hw = r.deviceHardware
        val blocks = mutableListOf<ConclusionBlock>()

        val strTxt = str.joinToString("; ") { "${it.text.lowercase(Locale.getDefault())} (${it.metricTag})" }
        val weakTxt = if (weak.isEmpty()) {
            if (ru) "критичных слабых мест не выявлено" else "no critical weak spots detected"
        } else {
            weak.joinToString("; ") { "${it.text.lowercase(Locale.getDefault())} (${it.metricTag})" }
        }

        blocks += ConclusionBlock(
            title = if (ru) "Итоговая оценка: $score б. ($grade · эталон 1000)" else "Overall Score: $score pts ($grade · ref 1000)",
            body = if (ru) {
                "Движок «$name» получил оценку «$grade». Сильные стороны: $strTxt. Зоны роста: $weakTxt."
            } else {
                "$name achieved \"$grade\". Strengths: $strTxt. Areas to improve: $weakTxt."
            }
        )

        if (es != null) {
            val therm = if (hw != null) {
                if (ru) " Температура процессора изменилась на ${signed1(hw.socTempDeltaC)}°C."
                else " SoC temperature changed by ${signed1(hw.socTempDeltaC)}°C."
            } else ""
            val mahNoteRu = if (es.estMahPer100Mb > 0.0) " (${fmt2(es.estMahPer100Mb)} мАч на 100 МБ)" else ""
            val costLineRu = if (hasMeasuredEnergy(es)) "Расход составил ${fmtEnergyCost(es)}$mahNoteRu" else "Энергопрофиль не снят"
            val costLineEn = if (hasMeasuredEnergy(es)) "Energy cost: ${fmtEnergyCost(es)}" else "Energy telemetry unmeasured"
            blocks += ConclusionBlock(
                title = if (ru) "Автономность и связь" else "Battery & Connectivity",
                body = if (ru) {
                    "$costLineRu, потребление во сне — ${fmt2(es.idleSleepPowerMw)} мВт (${fmt2(es.sleepWakeupsPerSec)} пробуждений/с). Доставлено ${fmtPct(es.packetDeliveryPct)} сообщений (${es.packetsVerified}/${es.packetsSent}), выживаемость после сна экрана — ${fmt1(es.screenWakeSurvivalPct)}%.$therm"
                } else {
                    "$costLineEn, standby: ${fmt2(es.idleSleepPowerMw)} mW (${fmt2(es.sleepWakeupsPerSec)} wu/s), delivery: ${fmtPct(es.packetDeliveryPct)} ($therm)."
                }
            )
        }

        val rss = pm?.peakRssMb ?: r.summary.peakRssMb
        blocks += ConclusionBlock(
            title = if (ru) "Производительность и ресурсы" else "Performance & Resources",
            body = if (ru) {
                "Средняя скорость потока — ${fmtMbps(r.summary.sustainedMbps)}, чат-запросы — ${fmt0(r.summary.chatRps)} в секунду, задержка p50/p99 — ${fmt1(r.summary.p50Ms)} / ${fmt1(r.summary.p99Ms)} мс. Пик оперативной памяти — ${fmt1(rss)} МБ, нагрузка CPU — ${fmt2(r.summary.cpuMsPerMb)} мс/МБ."
            } else {
                "Sustained speed: ${fmtMbps(r.summary.sustainedMbps)}, chat: ${fmt0(r.summary.chatRps)} rps, latency p50/p99: ${fmt1(r.summary.p50Ms)} / ${fmt1(r.summary.p99Ms)} ms, peak RAM: ${fmt1(rss)} MB."
            }
        )
        return blocks
    }

    internal fun gradeLabelFor(score: Int, ru: Boolean): String = when {
        score >= 1200 -> if (ru) "Сверхэталон" else "Beyond Ref"
        score >= 1000 -> if (ru) "Эталон+" else "Reference+"
        score >= 850 -> if (ru) "Отлично" else "Excellent"
        score >= 700 -> if (ru) "Хорошо" else "Good"
        score >= 500 -> if (ru) "Нормально" else "Fair"
        else -> if (ru) "Слабо" else "Needs work"
    }

    private fun pickTieLeader(a: BenchReport, b: BenchReport): BenchReport {
        val esA = a.energySurvival
        val esB = b.energySurvival
        if (esA != null && esB != null && esA.energyMjPerMb != esB.energyMjPerMb) {
            return if (esA.energyMjPerMb < esB.energyMjPerMb) a else b
        }
        return if (a.summary.sustainedMbps >= b.summary.sustainedMbps) a else b
    }

    private fun buildSingleSummary(r: BenchReport, score: Int, ru: Boolean): String {
        val es = r.energySurvival
        val parts = mutableListOf<String>()
        if (es != null) {
            if (es.packetDeliveryPct >= 99.5) {
                parts += if (ru) "доставка ${fmtPct(es.packetDeliveryPct)}" else "${fmtPct(es.packetDeliveryPct)} delivery"
            } else if (es.packetDeliveryPct > 0.0) {
                parts += if (ru) "доставка просела до ${fmtPct(es.packetDeliveryPct)}" else "delivery dropped to ${fmtPct(es.packetDeliveryPct)}"
            }
            if (es.idleSleepPowerMw <= 1.0 && es.sleepWakeupsPerSec <= 0.2) {
                parts += if (ru) "тихий сон (${fmt1(es.idleSleepPowerMw)} мВт)" else "quiet sleep (${fmt1(es.idleSleepPowerMw)} mW)"
            } else if (es.sleepWakeupsPerSec > 0.5) {
                parts += if (ru) "часто будит телефон во сне" else "wakes CPU frequently during sleep"
            }
        } else {
            parts += if (ru) "скорость ${fmtMbps(r.summary.sustainedMbps)}" else "speed ${fmtMbps(r.summary.sustainedMbps)}"
            parts += if (ru) "отклик p99 ${fmt1(r.summary.p99Ms)} мс" else "p99 latency ${fmt1(r.summary.p99Ms)} ms"
        }
        val lead = when {
            score >= 850 -> if (ru) "Отличный баланс скорости и расхода" else "Strong speed and battery balance"
            score >= 700 -> if (ru) "Уверенная работа с запасом для доработки" else "Solid result with room to optimize"
            score >= 500 -> if (ru) "Средний результат — есть узкие места" else "Average result with clear bottlenecks"
            else -> if (ru) "Есть серьёзные потери или перерасход" else "Significant bottlenecks detected"
        }
        return if (parts.isEmpty()) lead else "$lead: ${parts.joinToString(", ")}."
    }

    private fun buildDuelSummary(winner: BenchReport, loser: BenchReport, isTie: Boolean, scoreGap: Int, ru: Boolean): String {
        val reasons = mutableListOf<String>()
        val esW = winner.energySurvival
        val esL = loser.energySurvival
        if (esW != null && esL != null) {
            if (hasMeasuredEnergy(esW) && hasMeasuredEnergy(esL) &&
                esW.packetDeliveryPct >= 50.0 && esL.packetDeliveryPct >= 50.0
            ) {
                val mW = effectiveEnergyMetric(esW)
                val mL = effectiveEnergyMetric(esL)
                if (mW > 0.0 && mL > 0.0 && mW < mL * 0.92) {
                    val pct = (((mL - mW) / mL) * 100.0).toInt().coerceIn(1, 95)
                    reasons += if (ru) "тратит на $pct% меньше энергии" else "uses $pct% less energy"
                }
            }
            if (esW.packetDeliveryPct > esL.packetDeliveryPct + 1.0) {
                reasons += if (ru) "надёжнее доставляет пакеты (${fmtPct(esW.packetDeliveryPct)} против ${fmtPct(esL.packetDeliveryPct)})"
                else "more reliable delivery (${fmtPct(esW.packetDeliveryPct)} vs ${fmtPct(esL.packetDeliveryPct)})"
            }
            if (esW.sleepWakeupsPerSec < esL.sleepWakeupsPerSec * 0.6 && esL.sleepWakeupsPerSec > 0.3) {
                reasons += if (ru) "не будит экран и процессор в фоне" else "avoids background wakeups"
            }
            if (esW.activePowerMw > 0.0 && esL.activePowerMw > 0.0 && esW.activePowerMw < esL.activePowerMw * 0.85) {
                reasons += if (ru) "ниже пиковая мощность (${fmt0(esW.activePowerMw)} против ${fmt0(esL.activePowerMw)} мВт)"
                else "lower active draw (${fmt0(esW.activePowerMw)} vs ${fmt0(esL.activePowerMw)} mW)"
            }
        }
        if (winner.summary.sustainedMbps > loser.summary.sustainedMbps * 1.15 && winner.summary.sustainedMbps > 1.0) {
            reasons += if (ru) "быстрее прокачивает поток (${fmtMbps(winner.summary.sustainedMbps)})"
            else "higher sustained throughput (${fmtMbps(winner.summary.sustainedMbps)})"
        }
        if (winner.summary.p99Ms > 0 && loser.summary.p99Ms > winner.summary.p99Ms * 1.25) {
            reasons += if (ru) "стабильнее отклик (${fmt1(winner.summary.p99Ms)} против ${fmt1(loser.summary.p99Ms)} мс)"
            else "lower tail latency (${fmt1(winner.summary.p99Ms)} vs ${fmt1(loser.summary.p99Ms)} ms)"
        }
        if (winner.summary.peakRssMb > 0 && loser.summary.peakRssMb > winner.summary.peakRssMb * 1.3) {
            reasons += if (ru) "меньше ест память (${fmt1(winner.summary.peakRssMb)} против ${fmt1(loser.summary.peakRssMb)} МБ)"
            else "smaller memory footprint (${fmt1(winner.summary.peakRssMb)} vs ${fmt1(loser.summary.peakRssMb)} MB)"
        }
        val top = reasons.take(2)
        return if (isTie) {
            if (top.isEmpty()) {
                if (ru) "Оба движка набрали одинаковый итоговый балл." else "Both engines scored evenly across the suite."
            } else {
                if (ru) "Баллы равны, но лидер по нюансам: ${top.joinToString(" и ")}."
                else "Tied score, slight edge: ${top.joinToString(" and ")}."
            }
        } else if (scoreGap in 1..24) {
            if (top.isEmpty()) {
                if (ru) "Минимальный отрыв ($scoreGap б.) — практически паритет по общему зачёту."
                else "Narrow lead ($scoreGap pts) — near parity overall."
            } else {
                if (ru) "Отрыв минимальный ($scoreGap б., почти паритет); лидер чуть лучше тем, что ${top.joinToString(" и ")}."
                else "Narrow $scoreGap-pt edge (near parity): ${top.joinToString(" and ")}."
            }
        } else if (top.isEmpty()) {
            if (ru) "Выиграл по совокупности скорости, отклика и расхода энергии."
            else "Won on overall balance of speed, latency, and energy efficiency."
        } else {
            val joined = top.joinToString(if (ru) " и " else " and ")
            joined.replaceFirstChar { it.titlecase(Locale.getDefault()) } + "."
        }
    }

    /**
     * 23-rule coaching generator for duel loser against winner + absolute health checks.
     */
    private fun buildDuelAdvice(
        loser: BenchReport,
        winner: BenchReport,
        isTie: Boolean,
        scoreGap: Int,
        ru: Boolean
    ): List<AdviceItem> {
        val list = mutableListOf<AdviceItem>()
        val esL = loser.energySurvival
        val esW = winner.energySurvival
        val pmL = loser.processMetrics
        val pmW = winner.processMetrics
        val hwL = loser.deviceHardware
        val hwW = winner.deviceHardware
        val isCloseParity = !isTie && scoreGap in 1..24

        val catBattery = if (ru) "Батарея" else "Battery"
        val catSleep = if (ru) "Сон" else "Sleep"
        val catDelivery = if (ru) "Связь" else "Reliability"
        val catThermal = if (ru) "Нагрев" else "Thermal"
        val catSpeed = if (ru) "Скорость" else "Speed"
        val catLatency = if (ru) "Отклик" else "Latency"
        val catCpu = if (ru) "Процессор" else "CPU"
        val catRam = if (ru) "Память" else "Memory"

        if (esL != null && esW != null) {
            if (hasMeasuredEnergy(esL) && hasMeasuredEnergy(esW) &&
                esW.packetDeliveryPct >= 50.0 && esL.packetDeliveryPct >= 50.0
            ) {
                val mL = effectiveEnergyMetric(esL)
                val mW = effectiveEnergyMetric(esW)
                if (mW > 0.0 && mL > mW * 1.10) {
                    val pct = pctMore(mL, mW)
                    val sev = if (pct >= 30 && !isCloseParity) AdviceSeverity.HIGH else AdviceSeverity.MEDIUM
                    val title = if (isDenominatorTrap(loser, winner)) {
                        if (ru) "Завышенная удельная энергия из-за меньшего объёма ($pct%)"
                        else "Per-unit energy inflated by lower delivered volume ($pct%)"
                    } else {
                        if (ru) "Выше расход энергии на передачу данных" else "Higher energy cost per unit of traffic"
                    }
                    list += AdviceItem(
                        category = catBattery,
                        severity = sev,
                        title = title,
                        detail = if (ru) "Удельный расход выше на $pct% (${fmtEnergyCost(esL)} против ${fmtEnergyCost(esW)})."
                        else "Unit energy cost is $pct% higher (${fmtEnergyCost(esL)} vs ${fmtEnergyCost(esW)}).",
                        action = if (ru) "Укрупните чтение и запись в буфер (32–64 КБ), уберите лишнее копирование байтов и проверьте потери/ретраи."
                        else "Batch socket I/O with 32–64 KiB buffers, avoid per-packet copies, and eliminate pool drops.",
                        metricTag = "${fmtEnergyCost(esL)} vs ${fmtEnergyCost(esW)}"
                    )
                }
            }
            if (hasMeasuredEnergy(esL) && hasMeasuredEnergy(esW) &&
                esL.estMahPer100Mb > esW.estMahPer100Mb * 1.15 && esL.estMahPer100Mb > 12.0 && esW.estMahPer100Mb > 0.0
            ) {
                list += AdviceItem(
                    category = catBattery,
                    severity = AdviceSeverity.MEDIUM,
                    title = if (ru) "Быстрее садит аккумулятор на трафике" else "Heavier battery drain per 100 MB",
                    detail = if (ru) "Удельная просадка батареи ощутимо выше, особенно в мобильных сценариях." else "Estimated mAh consumption per 100 MB is significantly higher.",
                    action = if (ru) "Склейте мелкие кадры перед шифрованием, чтобы не гонять криптографию на каждый мелкий пакет."
                    else "Coalesce small frames before ciphering to cut per-packet overhead.",
                    metricTag = "${fmt2(esL.estMahPer100Mb)} vs ${fmt2(esW.estMahPer100Mb)} mAh"
                )
            }
            if (esW.activePowerMw > 0.0 && esL.activePowerMw > esW.activePowerMw * 1.25 && esL.activePowerMw > 50.0) {
                list += AdviceItem(
                    category = catBattery,
                    severity = if (isCloseParity) AdviceSeverity.MEDIUM else AdviceSeverity.HIGH,
                    title = if (ru) "Высокое пиковое потребление под нагрузкой" else "High active power draw under load",
                    detail = if (ru) "Под потоком трафика движок потребляет в ${fmt1(esL.activePowerMw / esW.activePowerMw.coerceAtLeast(1.0))}× больше мощности."
                    else "Active draw under traffic is substantially higher than the winner.",
                    action = if (ru) "Уберите busy-wait циклы и частые мелкие таймеры, используйте чистый epoll/async wait."
                    else "Eliminate busy-wait loops and short polling timers in favor of pure async event waiting.",
                    metricTag = "${fmt0(esL.activePowerMw)} vs ${fmt0(esW.activePowerMw)} mW"
                )
            }
            if (esL.idleSleepPowerMw > 1.5 || (esW.idleSleepPowerMw > 0 && esL.idleSleepPowerMw > esW.idleSleepPowerMw * 1.4)) {
                list += AdviceItem(
                    category = catSleep,
                    severity = if (esL.idleSleepPowerMw > 2.5) AdviceSeverity.HIGH else AdviceSeverity.MEDIUM,
                    title = if (ru) "Не засыпает до конца при выключенном экране" else "Elevated idle power during sleep",
                    detail = if (ru) "Когда экран погашен, движок продолжает расходовать заряд в фоне." else "Engine keeps drawing background power when idle.",
                    action = if (ru) "Отключайте фоновые проверки и переводите пулы в режим ожидания при переходе в сон."
                    else "Pause background probes and park idle pools when entering sleep.",
                    metricTag = "${fmt2(esL.idleSleepPowerMw)} vs ${fmt2(esW.idleSleepPowerMw)} mW"
                )
            }
            if (esL.sleepWakeupsPerSec > 0.5 || esL.sleepWakeupsPerSec > esW.sleepWakeupsPerSec + 0.5) {
                list += AdviceItem(
                    category = catSleep,
                    severity = AdviceSeverity.HIGH,
                    title = if (ru) "Слишком часто будит процессор во сне" else "Too many CPU wakeups in sleep",
                    detail = if (ru) "В режиме покоя фиксируются регулярные пробуждения, которые не дают телефону уйти в Doze."
                    else "Frequent background wakeups prevent the phone from staying in deep sleep.",
                    action = if (ru) "Увеличьте интервал keep-alive минимум до 45 с и объедините фоновые таймеры в один."
                    else "Raise mobile keep-alive interval to 45s+ and coalesce background timers.",
                    metricTag = "${fmt2(esL.sleepWakeupsPerSec)} vs ${fmt2(esW.sleepWakeupsPerSec)} /s"
                )
            }
            if (esL.modemTailPowerMw > 15.0 || esL.modemTailPowerMw > esW.modemTailPowerMw * 1.35) {
                list += AdviceItem(
                    category = catSleep,
                    severity = AdviceSeverity.MEDIUM,
                    title = if (ru) "Тянет радиомодуль (хвост модема LTE/5G)" else "Keeps cellular modem tail awake",
                    detail = if (ru) "Частые мелкие пинги держат сотовый модем в активном состоянии после окончания трафика."
                    else "Micro-pings force the cellular radio to stay in high-power tail state.",
                    action = if (ru) "Пакетно отправляйте служебные проверки и избегайте коротких периодических пингов в простое."
                    else "Batch control pings and suppress short periodic heartbeats while idle.",
                    metricTag = "${fmt1(esL.modemTailPowerMw)} mW"
                )
            }
            if (esL.packetDeliveryPct < 99.5 || esL.packetsDropped > 0) {
                list += AdviceItem(
                    category = catDelivery,
                    severity = AdviceSeverity.HIGH,
                    title = if (ru) "Теряются пакеты при передаче" else "Packets dropped during delivery test",
                    detail = if (ru) "Часть тестовых сообщений не дошла до получателя (${esL.packetsVerified}/${esL.packetsSent})."
                    else "Not all test messages survived the multi-domain delivery pass (${esL.packetsVerified}/${esL.packetsSent}).",
                    action = if (ru) "Укрепите автопереподключение при обрыве сокета и проверьте таймауты чтения/записи."
                    else "Harden socket reconnect/retry logic and review read/write timeouts.",
                    metricTag = "${fmtPct(esL.packetDeliveryPct)} vs ${fmtPct(esW.packetDeliveryPct)}"
                )
            }
            if (esL.screenWakeSurvivalPct < 95.0) {
                list += AdviceItem(
                    category = catDelivery,
                    severity = AdviceSeverity.HIGH,
                    title = if (ru) "Подвисает после включения экрана" else "Poor connection survival after screen wake",
                    detail = if (ru) "После выхода из сна не все соединения сразу восстанавливаются."
                    else "Existing connections fail or stall after waking from sleep.",
                    action = if (ru) "Сразу проверяйте «полумёртвые» сокеты при пробуждении и держите тёплый резервный коннект."
                    else "Probe half-open sockets immediately on wake and pre-warm backup connections.",
                    metricTag = "${fmt1(esL.screenWakeSurvivalPct)}%"
                )
            }
            if (esL.wakeFirstByteP99Ms > 300.0 && esL.wakeFirstByteP99Ms > esW.wakeFirstByteP99Ms * 1.25) {
                list += AdviceItem(
                    category = catLatency,
                    severity = AdviceSeverity.MEDIUM,
                    title = if (ru) "Долгий первый отклик после паузы" else "Slow first byte after screen wake",
                    detail = if (ru) "Пользователю приходится ждать дольше, пока прокси откроет новый канал после сна."
                    else "Users wait noticeably longer for the first message to pass after idle.",
                    action = if (ru) "Используйте ранний оптимистичный ответ SOCKS5/0-RTT или держите 1 прогретое соединение."
                    else "Enable optimistic zero-RTT handshake or keep one warm standby connection.",
                    metricTag = "${fmt0(esL.wakeFirstByteP99Ms)} vs ${fmt0(esW.wakeFirstByteP99Ms)} ms"
                )
            }
            if (esL.zombieSocketsCaught > 0) {
                list += AdviceItem(
                    category = catDelivery,
                    severity = AdviceSeverity.MEDIUM,
                    title = if (ru) "Накапливаются зависшие (зомби) сокеты" else "Lingering zombie sockets detected",
                    detail = if (ru) "Обнаружено ${esL.zombieSocketsCaught} подвисших соединений, которые держат память и дескрипторы."
                    else "Found ${esL.zombieSocketsCaught} stale sockets holding file descriptors and memory.",
                    action = if (ru) "Добавьте фоновую очистку зависших сокетов (Reaper) и жёсткие idle-таймауты."
                    else "Add a half-open zombie socket reaper with strict idle deadlines.",
                    metricTag = "${esL.zombieSocketsCaught} zombie"
                )
            }
            if (esL.flowseal4DomainBalancePct > 0 && esL.flowseal4DomainBalancePct < 80.0) {
                list += AdviceItem(
                    category = catDelivery,
                    severity = AdviceSeverity.MEDIUM,
                    title = if (ru) "Неравномерное распределение по серверам" else "Unbalanced 4-domain traffic routing",
                    detail = if (ru) "Нагрузка перекошена на один узел вместо равномерной работы с резервами."
                    else "Traffic clusters unevenly onto a single upstream instead of balancing.",
                    action = if (ru) "Выровняйте балансировщик между доменами и не залипайте на одном узле при задержках."
                    else "Balance upstream selection evenly and switch quickly on slow nodes.",
                    metricTag = "${fmt1(esL.flowseal4DomainBalancePct)}%"
                )
            }
            if (esL.thermalHeatIndex > 45.0 || (hwL != null && hwL.socTempDeltaC > 2.0) ||
                (esL.thermalHeatIndex > esW.thermalHeatIndex * 1.25 && esL.thermalHeatIndex > 15.0)
            ) {
                list += AdviceItem(
                    category = catThermal,
                    severity = AdviceSeverity.MEDIUM,
                    title = if (ru) "Сильнее греет телефон при работе" else "Higher thermal load during benchmark",
                    detail = if (ru) "Тепловой индекс и нагрев процессора выше, чем у соперника."
                    else "Device heats up faster under sustained load than the winner.",
                    action = if (ru) "Включите адаптивное охлаждение (QoS) при росте температуры: снижайте частоту опроса и дробите тяжёлое медиа."
                    else "Engage adaptive thermal QoS under heat: cap burst concurrency and timer frequency.",
                    metricTag = "Heat ${fmt1(esL.thermalHeatIndex)} vs ${fmt1(esW.thermalHeatIndex)}"
                )
            }
            if (esL.qosTiers.size >= 2 && esL.qosPowerReductionPct < 8.0) {
                list += AdviceItem(
                    category = catThermal,
                    severity = AdviceSeverity.TIP,
                    title = if (ru) "Слабо работает тепловое снижение (QoS)" else "Thermal QoS saves too little power",
                    detail = if (ru) "При переключении в экономные уровни QoS 1/2 мощность почти не падает (${fmt1(esL.qosPowerReductionPct)}%)."
                    else "Switching to QoS 1/2 tiers yields minimal power savings (${fmt1(esL.qosPowerReductionPct)}%).",
                    action = if (ru) "Уменьшайте размеры буферов и число активных воркеров на уровнях QoS 1 и 2."
                    else "Scale down buffer sizes and active worker concurrency on QoS tiers 1 and 2.",
                    metricTag = "${fmt1(esL.qosPowerReductionPct)}% QoS cut"
                )
            }
        }

        if (winner.summary.sustainedMbps > 1.0 && loser.summary.sustainedMbps < winner.summary.sustainedMbps * 0.88) {
            list += AdviceItem(
                category = catSpeed,
                severity = AdviceSeverity.MEDIUM,
                title = if (ru) "Ниже скорость скачивания и отдачи" else "Lower sustained throughput",
                detail = if (ru) "Потоковая передача заметно отстаёт от лидера." else "Streaming throughput lags significantly behind the winner.",
                action = if (ru) "Увеличьте буферы чтения/записи (до 64 КБ) и отключите лишнюю фрагментацию на медиапотоках."
                else "Increase passthrough read/write buffers (up to 64 KiB) and skip unnecessary framing on media.",
                metricTag = "${fmtMbps(loser.summary.sustainedMbps)} vs ${fmtMbps(winner.summary.sustainedMbps)}"
            )
        }
        if (winner.summary.chatRps > 10 && loser.summary.chatRps < winner.summary.chatRps * 0.85) {
            list += AdviceItem(
                category = catSpeed,
                severity = AdviceSeverity.MEDIUM,
                title = if (ru) "Меньше мелких сообщений в секунду" else "Lower chat message throughput (RPS)",
                detail = if (ru) "При частых коротких запросах движок обрабатывает меньше сообщений за секунду."
                else "Handles fewer small chat requests per second than the rival.",
                action = if (ru) "Разделите очереди лёгких чат-пакетов и тяжёлого медиа, чтобы картинки не тормозили переписку."
                else "Separate small chat RPC queues from heavy media transfers to prevent head-of-line blocking.",
                metricTag = "${fmt0(loser.summary.chatRps)} vs ${fmt0(winner.summary.chatRps)} rps"
            )
        }
        if (loser.summary.p99Ms > 120.0 && winner.summary.p99Ms > 0 && loser.summary.p99Ms > winner.summary.p99Ms * 1.25) {
            list += AdviceItem(
                category = catLatency,
                severity = AdviceSeverity.HIGH,
                title = if (ru) "Длинные подвисания на редких запросах (p99)" else "High tail latency spikes (p99)",
                detail = if (ru) "Худшие 1% запросов идут в разы медленнее, чем у победителя — в чате это ощущается как лаги."
                else "The slowest 1% of requests spike much higher, causing visible chat stutters.",
                action = if (ru) "Включите TCP_NODELAY, уберите общие блокировки (Mutex) в горячем пути и изолируйте медленные сокеты."
                else "Enable TCP_NODELAY, eliminate shared mutex locks on hot paths, and isolate stalled sockets.",
                metricTag = "${fmt0(loser.summary.p99Ms)} vs ${fmt0(winner.summary.p99Ms)} ms"
            )
        }
        if (loser.summary.p50Ms > 0.5 && loser.summary.p99Ms / loser.summary.p50Ms > 4.0 && loser.summary.p99Ms > 60.0) {
            list += AdviceItem(
                category = catLatency,
                severity = AdviceSeverity.TIP,
                title = if (ru) "Сильный разброс задержки (джиттер)" else "High latency jitter (p99 vs p50)",
                detail = if (ru) "Обычный отклик быстрый, но периодически случаются резкие скачки задержки."
                else "Median latency is fast, but periodic bursts cause sudden stalls.",
                action = if (ru) "Проверьте паузы сборщика мусора / аллокатора памяти и переиспользуйте пул буферов."
                else "Eliminate GC/allocator pauses by reusing pre-allocated packet buffers.",
                metricTag = "p50=${fmt1(loser.summary.p50Ms)} / p99=${fmt0(loser.summary.p99Ms)} ms"
            )
        }
        if (loser.summary.cpuMsPerMb > 6.0 && (winner.summary.cpuMsPerMb == 0.0 || loser.summary.cpuMsPerMb > winner.summary.cpuMsPerMb * 1.25)) {
            if (isDenominatorTrap(loser, winner)) {
                list += AdviceItem(
                    category = catCpu,
                    severity = AdviceSeverity.MEDIUM,
                    title = if (ru) "Эффект знаменателя: CPU мс/МБ выше из-за меньшего объёма" else "Denominator trap: higher CPU ms/MB due to lower volume",
                    detail = if (ru) "Суммарное время CPU сопоставимо или ниже (${fmt0(pmL?.osCpuTotalMs ?: 0.0)} против ${fmt0(pmW?.osCpuTotalMs ?: 0.0)} мс), но удельная цена выросла из-за меньшего числа доставленных пакетов."
                    else "Total OS CPU is comparable or lower (${fmt0(pmL?.osCpuTotalMs ?: 0.0)} vs ${fmt0(pmW?.osCpuTotalMs ?: 0.0)} ms), so per-MB rose only from lower traffic volume.",
                    action = if (ru) "Устраните потери и задержки при переключении пула — после выравнивания объёма трафика CPU/МБ придёт в норму."
                    else "Fix pool switching drops first so delivered volume normalizes.",
                    metricTag = "${fmt1(loser.summary.cpuMsPerMb)} ms/MB"
                )
            } else {
                list += AdviceItem(
                    category = catCpu,
                    severity = AdviceSeverity.MEDIUM,
                    title = if (ru) "Слишком высокая нагрузка на процессор" else "Excessive CPU time per megabyte",
                    detail = if (ru) "На передачу каждого мегабайта уходит слишком много тактов процессора."
                    else "Transfers consume significantly more CPU milliseconds per MB.",
                    action = if (ru) "Сделайте проход данных без перекодирования и аллокаций на каждый кадр (zero-copy)."
                    else "Stream payload frames with zero-copy slicing and buffer reuse.",
                    metricTag = "${fmt1(loser.summary.cpuMsPerMb)} ms/MB"
                )
            }
        }
        if (pmL != null && pmL.osCpuTotalMs > 50.0 && (pmL.osCpuKernelMs / pmL.osCpuTotalMs) > 0.55) {
            val kPct = ((pmL.osCpuKernelMs / pmL.osCpuTotalMs) * 100.0).toInt()
            list += AdviceItem(
                category = catCpu,
                severity = AdviceSeverity.MEDIUM,
                title = if (ru) "Много мелких системных вызовов ядра ($kPct%)" else "High OS kernel syscall overhead ($kPct%)",
                detail = if (ru) "Больше половины времени CPU уходит на переходы в ядро Android (read/write)."
                else "Over half of CPU time is spent inside kernel space on socket syscalls.",
                action = if (ru) "Объединяйте мелкие записи через BufWriter/vectored write и увеличивайте порцию чтения."
                else "Coalesce small socket writes via BufWriter or write_vectored.",
                metricTag = "${fmt0(pmL.osCpuKernelMs)}/${fmt0(pmL.osCpuTotalMs)} ms"
            )
        }
        if (pmL != null && pmW != null && (pmL.nonvoluntaryCtxtSwitches > 3000 ||
                (pmW.nonvoluntaryCtxtSwitches > 20 && pmL.nonvoluntaryCtxtSwitches > pmW.nonvoluntaryCtxtSwitches * 1.35))
        ) {
            list += AdviceItem(
                category = catCpu,
                severity = AdviceSeverity.TIP,
                title = if (ru) "Лишние переключения потоков ОС" else "Frequent OS thread context switches",
                detail = if (ru) "Потоки слишком часто вытесняют друг друга на ядрах процессора."
                else "Worker threads contend for CPU cores and preempt each other frequently.",
                action = if (ru) "Ограничьте число рабочих потоков до 2–3 на мобильном устройстве и избегайте блокировок."
                else "Cap async worker threads to 2–3 on mobile and reduce lock contention.",
                metricTag = "${pmL.totalCtxtSwitches} vs ${pmW.totalCtxtSwitches}"
            )
        }
        val rssL = pmL?.peakRssMb ?: loser.summary.peakRssMb
        val rssW = pmW?.peakRssMb ?: winner.summary.peakRssMb
        if (rssL > 70.0 || (rssW > 1.0 && rssL > rssW * 1.35 && rssL > 15.0)) {
            list += AdviceItem(
                category = catRam,
                severity = AdviceSeverity.TIP,
                title = if (ru) "Повышенный расход оперативной памяти" else "Larger peak RAM footprint",
                detail = if (ru) "Движок держит заметно больше RAM в пике — на бюджетных смартфонах его быстрее выгрузит система."
                else "Uses noticeably more memory than the winner, increasing LMK kill risk.",
                action = if (ru) "Ограничьте размер кэшей и число прогретых соединений в пуле."
                else "Cap connection pool capacity and per-socket buffer limits.",
                metricTag = "${fmt1(rssL)} vs ${fmt1(rssW)} MB"
            )
        }
        if (loser.summary.maxRssDeltaMb > 12.0) {
            list += AdviceItem(
                category = catRam,
                severity = AdviceSeverity.HIGH,
                title = if (ru) "Память растёт по ходу теста (+${fmt1(loser.summary.maxRssDeltaMb)} МБ)" else "Memory grows during test (+${fmt1(loser.summary.maxRssDeltaMb)} MB)",
                detail = if (ru) "За время работы объём занятой памяти заметно увеличился и не освободился."
                else "RSS climbed continuously during the benchmark without reclaiming.",
                action = if (ru) "Проверьте закрытие отработавших задач и ограничьте буферные каналы (bounded channels)."
                else "Audit task cleanup on disconnect and replace unbounded queues with bounded channels.",
                metricTag = "+${fmt1(loser.summary.maxRssDeltaMb)} MB"
            )
        }
        if (loser.summary.totalErrors > 0) {
            list += AdviceItem(
                category = catDelivery,
                severity = AdviceSeverity.HIGH,
                title = if (ru) "Ошибки соединений во время прогона" else "Connection errors during run",
                detail = if (ru) "Во время теста зафиксировано ${loser.summary.totalErrors} ошибок обмена."
                else "Recorded ${loser.summary.totalErrors} transport/protocol errors.",
                action = if (ru) "Откройте вкладку «Этапы», чтобы увидеть проблемный сценарий, и проверьте обработку разрывов."
                else "Check the Stages tab to see which scenario failed and harden error recovery.",
                metricTag = "${loser.summary.totalErrors} err"
            )
        }

        if (list.isEmpty() || (isTie && list.size < 2)) {
            list += AdviceItem(
                category = catBattery,
                severity = AdviceSeverity.TIP,
                title = if (ru) "Как вырваться вперёд при равном счёте" else "How to pull ahead in a close matchup",
                detail = if (ru) "Серьёзных провалов нет — дальнейший прирост даст оптимизация сна и укрупнение буферов."
                else "No major bottlenecks found; next gains come from sleep quiescence and I/O batching.",
                action = if (ru) "Минимизируйте пробуждения в простое и сжимайте цепочки системных записей."
                else "Minimize idle timer wakeups and coalesce adjacent socket writes."
            )
        }
        if (hwL != null && hwW != null && hwL.socTempDeltaC > hwW.socTempDeltaC + 1.0 &&
            list.none { it.category == catThermal }
        ) {
            list += AdviceItem(
                category = catThermal,
                severity = AdviceSeverity.TIP,
                title = if (ru) "Процессор нагрелся чуть сильнее соперника" else "Slightly warmer SoC delta than rival",
                detail = if (ru) "Дельта нагрева процессора выше на ${fmt1(hwL.socTempDeltaC - hwW.socTempDeltaC)}°C."
                else "SoC temperature rose ${fmt1(hwL.socTempDeltaC - hwW.socTempDeltaC)}°C more.",
                action = if (ru) "Снизьте пиковую параллельность и добавьте троттлинг при достижении 44–46°C."
                else "Throttle burst concurrency slightly once SoC crosses 44–46°C.",
                metricTag = "${signed1(hwL.socTempDeltaC)}°C"
            )
        }

        return list.sortedBy { it.severity.ordinal }
    }

    private fun buildAbsoluteAdvice(r: BenchReport, ru: Boolean): List<AdviceItem> {
        val list = mutableListOf<AdviceItem>()
        val es = r.energySurvival
        val pm = r.processMetrics
        val hw = r.deviceHardware

        val catBattery = if (ru) "Батарея" else "Battery"
        val catSleep = if (ru) "Сон" else "Sleep"
        val catDelivery = if (ru) "Связь" else "Reliability"
        val catThermal = if (ru) "Нагрев" else "Thermal"
        val catLatency = if (ru) "Отклик" else "Latency"
        val catCpu = if (ru) "Процессор" else "CPU"
        val catRam = if (ru) "Память" else "Memory"

        if (es != null) {
            if (es.sleepWakeupsPerSec > 0.5) {
                list += AdviceItem(
                    category = catSleep,
                    severity = AdviceSeverity.HIGH,
                    title = if (ru) "Частые пробуждения в спящем режиме" else "Frequent wakeups during sleep",
                    detail = if (ru) "Движок будит процессор ${fmt2(es.sleepWakeupsPerSec)} раз в секунду при выключенном экране."
                    else "Wakes CPU ${fmt2(es.sleepWakeupsPerSec)} times/sec with screen off.",
                    action = if (ru) "Увеличьте keep-alive до 45 с и уберите короткие фоновые тики."
                    else "Set mobile keep-alive to 45s+ and remove short idle timer ticks.",
                    metricTag = "${fmt2(es.sleepWakeupsPerSec)} /s"
                )
            }
            if (es.idleSleepPowerMw > 1.5) {
                list += AdviceItem(
                    category = catSleep,
                    severity = AdviceSeverity.MEDIUM,
                    title = if (ru) "Повышенный фон в простое" else "Elevated idle standby power",
                    detail = if (ru) "В режиме покоя потребление превышает целевой порог 1.0 мВт."
                    else "Standby draw exceeds the 1.0 mW target.",
                    action = if (ru) "Отключайте лишние таймеры и очищайте пул неактивных сокетов."
                    else "Suspend idle timers and prune inactive pool sockets.",
                    metricTag = "${fmt2(es.idleSleepPowerMw)} mW"
                )
            }
            if (es.packetDeliveryPct < 99.5) {
                list += AdviceItem(
                    category = catDelivery,
                    severity = AdviceSeverity.HIGH,
                    title = if (ru) "Не все сообщения дошли (${fmtPct(es.packetDeliveryPct)})" else "Packet delivery below 99.5%",
                    detail = if (ru) "Потеряно ${es.packetsDropped} из ${es.packetsSent} тестовых сообщений."
                    else "Dropped ${es.packetsDropped} of ${es.packetsSent} test packets.",
                    action = if (ru) "Усильте ретраи и проверьте переключение между резервными доменами."
                    else "Improve retry logic and upstream domain fallback.",
                    metricTag = fmtPct(es.packetDeliveryPct)
                )
            }
            if (es.screenWakeSurvivalPct < 95.0) {
                list += AdviceItem(
                    category = catDelivery,
                    severity = AdviceSeverity.HIGH,
                    title = if (ru) "Обрывы после включения экрана" else "Drops after screen unlock",
                    detail = if (ru) "Часть соединений не выжила после пробуждения устройства."
                    else "Connections stalled or failed immediately after device wake.",
                    action = if (ru) "Сразу обновляйте сокеты при пробуждении экрана и держите тёплый пул."
                    else "Re-validate sockets on screen wake and warm up pool connections.",
                    metricTag = "${fmt1(es.screenWakeSurvivalPct)}%"
                )
            }
            if (es.zombieSocketsCaught > 0) {
                list += AdviceItem(
                    category = catDelivery,
                    severity = AdviceSeverity.MEDIUM,
                    title = if (ru) "Найдены зависшие сокеты" else "Zombie sockets detected",
                    detail = if (ru) "Зафиксировано ${es.zombieSocketsCaught} полуоткрытых соединений."
                    else "Detected ${es.zombieSocketsCaught} stale half-open sockets.",
                    action = if (ru) "Сократите idle-таймаут и включите периодическую очистку мёртвых сокетов."
                    else "Tighten idle timeouts and enable dead-socket reaping.",
                    metricTag = "${es.zombieSocketsCaught} zombie"
                )
            }
            if (es.thermalHeatIndex > 45.0 || (hw != null && hw.socTempDeltaC > 2.0)) {
                list += AdviceItem(
                    category = catThermal,
                    severity = AdviceSeverity.MEDIUM,
                    title = if (ru) "Заметный нагрев при нагрузке" else "Elevated thermal load",
                    detail = if (ru) "Температура процессора растёт быстрее нормы при длительной работе."
                    else "SoC temperature climbs fast under sustained throughput.",
                    action = if (ru) "Активируйте ступенчатое тепловое ограничение (QoS 1/2) при росте температуры."
                    else "Activate thermal QoS 1/2 throttling when SoC temperature rises.",
                    metricTag = "Heat ${fmt1(es.thermalHeatIndex)}"
                )
            }
        }

        if (r.summary.p99Ms > 150.0) {
            list += AdviceItem(
                category = catLatency,
                severity = AdviceSeverity.MEDIUM,
                title = if (ru) "Высокий пик задержки p99" else "High tail latency p99",
                detail = if (ru) "Редкие запросы занимают до ${fmt0(r.summary.p99Ms)} мс."
                else "Tail requests take up to ${fmt0(r.summary.p99Ms)} ms.",
                action = if (ru) "Включите TCP_NODELAY и не смешивайте быстрые сообщения с тяжёлой загрузкой файлов."
                else "Enable TCP_NODELAY and isolate chat RPCs from bulk media streams.",
                metricTag = "${fmt0(r.summary.p99Ms)} ms"
            )
        }
        if (r.summary.cpuMsPerMb > 8.0) {
            list += AdviceItem(
                category = catCpu,
                severity = AdviceSeverity.MEDIUM,
                title = if (ru) "Высокая нагрузка на CPU" else "High CPU cost per MB",
                detail = if (ru) "Обработка трафика требует ${fmt1(r.summary.cpuMsPerMb)} мс процессора на 1 МБ."
                else "Processing consumes ${fmt1(r.summary.cpuMsPerMb)} CPU ms/MB.",
                action = if (ru) "Увеличьте размер буферов до 32–64 КБ и переиспользуйте выделенную память."
                else "Use 32–64 KiB I/O buffers and pool allocations.",
                metricTag = "${fmt1(r.summary.cpuMsPerMb)} ms/MB"
            )
        }
        if (pm != null && pm.osCpuTotalMs > 50.0 && pm.osCpuKernelMs / pm.osCpuTotalMs > 0.55) {
            val kPct = ((pm.osCpuKernelMs / pm.osCpuTotalMs) * 100.0).toInt()
            list += AdviceItem(
                category = catCpu,
                severity = AdviceSeverity.TIP,
                title = if (ru) "Много переходов в ядро ОС ($kPct%)" else "High kernel syscall share ($kPct%)",
                detail = if (ru) "Существенная часть времени CPU уходит на мелкие системные вызовы сети."
                else "Kernel network syscalls account for over half of CPU time.",
                action = if (ru) "Собирайте мелкие кадры в единый write-пакет перед отправкой в сокет."
                else "Coalesce adjacent frames before writing to sockets.",
                metricTag = "$kPct% kernel"
            )
        }
        val rss = pm?.peakRssMb ?: r.summary.peakRssMb
        if (rss > 80.0 || r.summary.maxRssDeltaMb > 12.0) {
            list += AdviceItem(
                category = catRam,
                severity = if (r.summary.maxRssDeltaMb > 12.0) AdviceSeverity.HIGH else AdviceSeverity.TIP,
                title = if (ru) "Большой объём памяти (${fmt1(rss)} МБ)" else "Elevated RAM footprint (${fmt1(rss)} MB)",
                detail = if (ru) "Пиковое потребление памяти можно снизить без потери скорости."
                else "Peak memory usage can be trimmed without hurting speed.",
                action = if (ru) "Ограничьте пулы сокетов и размеры промежуточных буферов."
                else "Cap connection pools and intermediate buffer sizes.",
                metricTag = "${fmt1(rss)} MB"
            )
        }
        if (r.summary.totalErrors > 0) {
            list += AdviceItem(
                category = catDelivery,
                severity = AdviceSeverity.HIGH,
                title = if (ru) "Ошибки во время теста (${r.summary.totalErrors})" else "Runtime errors (${r.summary.totalErrors})",
                detail = if (ru) "Некоторые этапы завершились с транспортными ошибками."
                else "Some benchmark stages hit transport errors.",
                action = if (ru) "Посмотрите детали во вкладке «Этапы» и укрепите обработку сбоев."
                else "Inspect failing stages and harden error recovery.",
                metricTag = "${r.summary.totalErrors} err"
            )
        }

        if (list.isEmpty()) {
            list += AdviceItem(
                category = catBattery,
                severity = AdviceSeverity.TIP,
                title = if (ru) "Движок работает сбалансированно" else "Well-balanced engine profile",
                detail = if (ru) "Критичных просадок по батарее, нагреву, памяти и доставке не обнаружено."
                else "No critical regressions detected in battery, heat, RAM, or delivery.",
                action = if (ru) "Для точного сравнения запустите «Сравнение A и B» против конкурента или прошлой сборки."
                else "Run an A & B comparison against another engine to spot subtle differences."
            )
        }
        return list.sortedBy { it.severity.ordinal }
    }

    private fun hasMeasuredEnergy(es: EnergySurvivalReport?): Boolean =
        es != null && es.energyScore > 0 && (es.energyMjPerMb > 0.0 || es.energyMjPer1kRpc > 0.0)

    private fun effectiveEnergyMetric(es: EnergySurvivalReport): Double =
        if (es.energyMjPerMb > 0.0) es.energyMjPerMb else es.energyMjPer1kRpc

    private fun fmtEnergyCost(es: EnergySurvivalReport): String = when {
        es.energyMjPerMb > 0.0 -> "${fmt1(es.energyMjPerMb)} mJ/MB"
        es.energyMjPer1kRpc > 0.0 -> "${fmt1(es.energyMjPer1kRpc)} mJ/1k RPC"
        else -> "—"
    }

    private fun isDenominatorTrap(self: BenchReport, rival: BenchReport): Boolean {
        val pmS = self.processMetrics ?: return false
        val pmR = rival.processMetrics ?: return false
        if (pmR.osCpuTotalMs <= 0.0 || self.summary.cpuMsPerMb <= rival.summary.cpuMsPerMb * 1.2) return false
        val comparableTotalCpu = pmS.osCpuTotalMs <= pmR.osCpuTotalMs * 1.15
        val pktDrop = (self.energySurvival?.packetsVerified ?: 0L) < ((rival.energySurvival?.packetsVerified ?: 0L) * 0.85)
        val mbpsDrop = rival.summary.sustainedMbps > 0.0 && self.summary.sustainedMbps < rival.summary.sustainedMbps * 0.85
        return comparableTotalCpu && (pktDrop || mbpsDrop)
    }

    private fun pctMore(worse: Double, better: Double): Int {
        if (better <= 0.0 || worse <= 0.0) return 0
        return (((worse - better) / better) * 100.0).roundToInt().coerceIn(0, 999)
    }

    private fun fmt0(v: Double) = String.format(Locale.US, "%.0f", v)
    private fun fmt1(v: Double) = String.format(Locale.US, "%.1f", v)
    private fun fmt2(v: Double) = String.format(Locale.US, "%.2f", v)
    private fun signed1(v: Double) = String.format(Locale.US, "%+.1f", v)
    private fun fmtPct(v: Double) = String.format(Locale.US, "%.1f%%", v)
    private fun fmtMbps(v: Double): String = when {
        v <= 0.0 -> "0 Mbps"
        v < 1.0 -> String.format(Locale.US, "%.1f Kbps", v * 1000.0)
        else -> String.format(Locale.US, "%.1f Mbps", v)
    }

    fun analyzeMulti(entries: List<NamedReport>, lang: AppLang): MultiBenchVerdict {
        require(entries.isNotEmpty()) { "entries must not be empty" }
        if (entries.size == 1) {
            val single = entries.first()
            val v = analyze(single.report, null, single.label, null, lang)
            return MultiBenchVerdict(
                entriesCount = 1,
                ranked = listOf(
                    RankedEngineSummary(
                        originalIndex = 0,
                        rank = 1,
                        label = single.label,
                        score = v.scoreA,
                        gapFromLeader = 0,
                        strengths = v.strengthsA,
                        weaknesses = v.weaknessesA,
                        adviceList = v.adviceList
                    )
                ),
                leaderIndex = 0,
                leaderName = single.label,
                isTieAtTop = false,
                headline = v.headline,
                summaryReason = v.summaryReason,
                gradeLabel = v.gradeLabel,
                radarAxes = v.radarAxes.map { MultiRadarAxis(it.label, listOf(it.valueA)) },
                pillars = v.pillars.map { MultiScorePillar(it.label, it.maxPts, listOf(it.ptsA), listOf(it.noteA)) },
                detailedConclusions = v.detailedConclusions
            )
        }

        val ru = lang == AppLang.RU
        val reports = entries.map { it.report }
        val sortedIndices = entries.indices.sortedWith(
            compareByDescending<Int> { reports[it].summary.score }
                .thenByDescending { reports[it].energySurvival?.energyScore ?: 0 }
                .thenByDescending { reports[it].summary.sustainedMbps }
                .thenBy { reports[it].summary.p99Ms.takeIf { p -> p > 0 } ?: Double.MAX_VALUE }
        )
        val leaderIdx = sortedIndices.first()
        val runnerUpIdx = sortedIndices[1]
        val leaderRep = reports[leaderIdx]
        val leaderScore = leaderRep.summary.score
        val isTieAtTop = leaderScore == reports[runnerUpIdx].summary.score

        val radarAxes = computeMultiRadarAxes(reports, ru)
        val pillars = computeMultiScorePillars(reports, ru)

        // Cohort category winners (only awarded when >=2 engines and strictly better).
        val bestSpeedIdx = reports.indices.filter { reports[it].summary.sustainedMbps > 0.0 }
            .maxByOrNull { reports[it].summary.sustainedMbps }
        val bestLatIdx = reports.indices.filter {
            val es = reports[it].energySurvival
            reports[it].summary.p99Ms > 0 && (es == null || es.packetDeliveryPct >= 50.0)
        }.minByOrNull { reports[it].summary.p99Ms }
        val bestCpuIdx = reports.indices.filter { reports[it].summary.cpuMsPerMb > 0 }
            .minByOrNull { reports[it].summary.cpuMsPerMb }
        val bestEnergyIdx = reports.indices.filter {
            val es = reports[it].energySurvival
            hasMeasuredEnergy(es) && (es?.packetDeliveryPct ?: 0.0) >= 50.0
        }.minByOrNull { effectiveEnergyMetric(reports[it].energySurvival!!) }
            ?: reports.indices.filter { (reports[it].energySurvival?.energyScore ?: 0) > 0 }
                .maxByOrNull { reports[it].energySurvival!!.energyScore }
        val bestRamIdx = reports.indices.filter { (reports[it].processMetrics?.peakRssMb ?: reports[it].summary.peakRssMb) > 0 }
            .minByOrNull { reports[it].processMetrics?.peakRssMb ?: reports[it].summary.peakRssMb }

        val ranked = sortedIndices.mapIndexed { rankPos, origIdx ->
            val self = reports[origIdx]
            val rival = if (origIdx == leaderIdx) reports[runnerUpIdx] else leaderRep
            val (baseStr, weak) = extractDuelHighlights(self, rival, ru)
            val cohortBonuses = buildList {
                if (origIdx == bestSpeedIdx && self.summary.sustainedMbps > 0) {
                    add(
                        EngineHighlight(
                            area = if (ru) "Рекорд скорости" else "Fastest speed",
                            text = if (ru) "Лучшая скорость среди всех ${entries.size} участников" else "Fastest across all ${entries.size} engines",
                            metricTag = fmtMbps(self.summary.sustainedMbps)
                        )
                    )
                }
                if (origIdx == bestLatIdx && self.summary.p99Ms > 0) {
                    add(
                        EngineHighlight(
                            area = if (ru) "Лучший отклик" else "Lowest p99",
                            text = if (ru) "Самая отзывчивая реакция под нагрузкой" else "Tightest tail latency across cohort",
                            metricTag = "${fmt1(self.summary.p99Ms)} ms"
                        )
                    )
                }
                if (origIdx == bestEnergyIdx && self.energySurvival != null) {
                    val energyTag = fmtEnergyCost(self.energySurvival).let {
                        if (it != "—") it else "${self.energySurvival.energyScore} ${if (ru) "б." else "pts"}"
                    }
                    add(
                        EngineHighlight(
                            area = if (ru) "Лидер батареи" else "Best battery",
                            text = if (ru) "Минимальный расход батареи на трафик" else "Most power-efficient in cohort",
                            metricTag = energyTag
                        )
                    )
                } else if (origIdx == bestCpuIdx && self.summary.cpuMsPerMb > 0) {
                    add(
                        EngineHighlight(
                            area = if (ru) "Минимум CPU" else "Lowest CPU/MB",
                            text = if (ru) "Самая дешёвая обработка 1 МБ для процессора" else "Lowest CPU cost per MB in cohort",
                            metricTag = "${fmt2(self.summary.cpuMsPerMb)} ms/MB"
                        )
                    )
                }
                if (origIdx == bestRamIdx) {
                    val ram = self.processMetrics?.peakRssMb ?: self.summary.peakRssMb
                    if (ram > 0) {
                        add(
                            EngineHighlight(
                                area = if (ru) "Экономия RAM" else "Smallest RAM",
                                text = if (ru) "Наименьшее потребление оперативной памяти" else "Lowest peak RAM footprint",
                                metricTag = "${fmt1(ram)} MB"
                            )
                        )
                    }
                }
            }
            val mergedStr = (cohortBonuses + baseStr)
                .distinctBy { it.area }
                .take(5)
            val advice = if (origIdx == leaderIdx) {
                buildAbsoluteAdvice(self, ru)
            } else {
                buildDuelAdvice(
                    loser = self,
                    winner = leaderRep,
                    isTie = isTieAtTop && self.summary.score == leaderScore,
                    scoreGap = (leaderScore - self.summary.score).coerceAtLeast(0),
                    ru = ru
                )
            }
            RankedEngineSummary(
                originalIndex = origIdx,
                rank = rankPos + 1,
                label = entries[origIdx].label,
                score = self.summary.score,
                gapFromLeader = (leaderScore - self.summary.score).coerceAtLeast(0),
                strengths = mergedStr,
                weaknesses = weak,
                adviceList = advice
            )
        }

        val summaryReason = if (entries.size == 2) {
            buildDuelSummary(leaderRep, reports[runnerUpIdx], isTieAtTop, ranked[1].gapFromLeader, ru)
        } else {
            buildMultiSummary(entries, ranked, bestSpeedIdx, bestEnergyIdx, bestLatIdx, ru)
        }

        val detailedConclusions = if (entries.size == 2) {
            val aIdx = if (ranked[0].originalIndex == 0) 0 else 1
            val bIdx = 1 - aIdx
            val v2 = analyze(reports[0], reports[1], entries[0].label, entries[1].label, lang)
            val extraFull = buildFullRunDigestConclusion(entries, ranked, ru)
            if (extraFull != null) listOf(extraFull) + v2.detailedConclusions else v2.detailedConclusions
        } else {
            buildMultiConclusions(entries, ranked, bestSpeedIdx, bestLatIdx, bestCpuIdx, bestEnergyIdx, ru)
        }

        val leaderName = entries[leaderIdx].label
        val headline = if (isTieAtTop) {
            if (ru) "Равный старт ($leaderScore)" else "Tie at $leaderScore pts"
        } else {
            leaderName
        }

        return MultiBenchVerdict(
            entriesCount = entries.size,
            ranked = ranked,
            leaderIndex = leaderIdx,
            leaderName = leaderName,
            isTieAtTop = isTieAtTop,
            headline = headline,
            summaryReason = summaryReason,
            gradeLabel = gradeLabelFor(leaderScore, ru),
            radarAxes = radarAxes,
            pillars = pillars,
            detailedConclusions = detailedConclusions
        )
    }

    private fun computeMultiScorePillars(reports: List<BenchReport>, ru: Boolean): List<MultiScorePillar> {
        val trueMaxMbps = reports.maxOfOrNull { it.summary.sustainedMbps } ?: 0.0
        val subMbpsScale = trueMaxMbps > 0.0 && trueMaxMbps < 1.0
        val maxChat = reports.maxOfOrNull { it.summary.chatRps } ?: 0.0
        val subChatScale = maxChat > 0.0 && maxChat < 50.0

        val perReport = reports.map { r ->
            val s = r.summary
            val micro0 = r.microResults.firstOrNull()
            val tPts = when {
                s.sustainedMbps <= 0.0 -> 0.0
                subMbpsScale -> min(450.0, 280.0 * (s.sustainedMbps / max(0.0001, trueMaxMbps)))
                else -> min(450.0, s.sustainedMbps * 0.85)
            }
            val cPts = when {
                s.chatRps <= 0.0 -> 0.0
                subChatScale -> min(220.0, 175.0 * (s.chatRps / max(0.1, maxChat)))
                else -> min(220.0, s.chatRps * 0.15)
            }
            doubleArrayOf(
                tPts,
                cPts,
                if (s.p99Ms > 0.0) 160.0 / (1.0 + s.p99Ms * 0.05) else 0.0,
                min(110.0, max(0.0, s.throttlingRatio * 100.0)),
                micro0?.throughputMbps?.let { min(120.0, it / 150.0) } ?: 0.0
            )
        }
        return listOf(
            MultiScorePillar(
                label = if (ru) "Медиапоток" else "Throughput",
                maxPts = 450.0,
                pts = perReport.map { it[0] },
                notes = reports.map { fmtMbps(it.summary.sustainedMbps) }
            ),
            MultiScorePillar(
                label = if (ru) "Чат RPC" else "Chat RPC",
                maxPts = 220.0,
                pts = perReport.map { it[1] },
                notes = reports.map { "${fmt0(it.summary.chatRps)} rps" }
            ),
            MultiScorePillar(
                label = if (ru) "Отклик p99" else "Latency p99",
                maxPts = 160.0,
                pts = perReport.map { it[2] },
                notes = reports.map { if (it.summary.p99Ms > 0.0) "${fmt1(it.summary.p99Ms)} ms" else "—" }
            ),
            MultiScorePillar(
                label = if (ru) "Стабильность" else "Stability",
                maxPts = 110.0,
                pts = perReport.map { it[3] },
                notes = reports.map { "${fmt0(it.summary.throttlingRatio * 100.0)}%" }
            ),
            MultiScorePillar(
                label = if (ru) "Крипто AES" else "Crypto AES",
                maxPts = 120.0,
                pts = perReport.map { it[4] },
                notes = reports.map { r ->
                    r.microResults.firstOrNull()?.throughputMbps?.takeIf { it > 0 }?.let { "${fmt0(it)} Mbps" } ?: "—"
                }
            )
        )
    }

    private fun computeMultiRadarAxes(reports: List<BenchReport>, ru: Boolean): List<MultiRadarAxis> {
        val trueMaxMbps = reports.maxOfOrNull { it.summary.sustainedMbps } ?: 0.0
        val refMaxMbps = max(10.0, trueMaxMbps)
        val refMaxRps = max(1.0, reports.maxOfOrNull { it.summary.chatRps } ?: 1.0)
        val bestP99 = reports.mapNotNull { it.summary.p99Ms.takeIf { p -> p > 0 } }.minOrNull() ?: 1.0

        val speedVals = reports.map { r ->
            if (trueMaxMbps >= 1.0) {
                (0.15f + 0.85f * (log10(1.0 + r.summary.sustainedMbps) / log10(1.0 + max(refMaxMbps, 100.0))).toFloat()).coerceIn(0.1f, 1f)
            } else if (trueMaxMbps > 0.0 || refMaxRps > 1.0) {
                val kbpsFrac = if (trueMaxMbps > 0.0) r.summary.sustainedMbps / trueMaxMbps else 0.0
                val rpsFrac = r.summary.chatRps / refMaxRps
                (0.12f + 0.83f * (0.55 * kbpsFrac + 0.45 * rpsFrac).toFloat()).coerceIn(0.08f, 1f)
            } else {
                0.08f
            }
        }
        val energyVals = reports.map { r ->
            val es = r.energySurvival
            if (es != null && es.energyScore > 0) (es.energyScore / 1000f).coerceIn(0.1f, 1f)
            else if (r.summary.cpuMsPerMb > 0) (1f / (1f + (r.summary.cpuMsPerMb / 10.0).toFloat())).coerceIn(0.12f, 1f)
            else 0.08f
        }
        val latVals = reports.map { r ->
            val p99 = r.summary.p99Ms
            if (p99 <= 0.0) 0.08f else {
                val absTerm = 1.0 / (1.0 + p99 / 120.0)
                val relTerm = bestP99 / p99
                (absTerm * 0.45 + relTerm * 0.55).toFloat().coerceIn(0.1f, 1f)
            }
        }
        val linkVals = reports.map { r ->
            val es = r.energySurvival
            if (es != null && es.survivalScore > 0) (es.survivalScore / 1000f).coerceIn(0.1f, 1f)
            else if (es != null && es.packetsSent > 0L && es.packetDeliveryPct < 10.0) 0.08f
            else {
                val errPenalty = (r.summary.totalErrors * 0.08).coerceAtMost(0.6)
                (r.summary.throttlingRatio - errPenalty).toFloat().coerceIn(0.12f, 1f)
            }
        }
        val coolVals = reports.map { r ->
            val es = r.energySurvival
            if (es != null && es.thermalHeadroomScore > 0) (es.thermalHeadroomScore / 100f).coerceIn(0.1f, 1f)
            else {
                val d = r.deviceHardware?.socTempDeltaC ?: 0.0
                when {
                    d <= 0.0 -> 0.92f
                    d <= 1.5 -> 0.78f
                    d <= 4.0 -> 0.58f
                    else -> 0.35f
                }
            }
        }
        val memVals = reports.map { r ->
            val rss = r.processMetrics?.peakRssMb ?: r.summary.peakRssMb
            if (rss <= 0.0) 0.75f else (1.0 / (1.0 + rss / 80.0)).toFloat().coerceIn(0.15f, 1f)
        }

        return listOf(
            MultiRadarAxis(if (ru) "Скорость" else "Speed", speedVals),
            MultiRadarAxis(if (ru) "Энергия" else "Battery", energyVals),
            MultiRadarAxis(if (ru) "Отклик" else "Latency", latVals),
            MultiRadarAxis(if (ru) "Связь" else "Link", linkVals),
            MultiRadarAxis(if (ru) "Холод" else "Cool", coolVals),
            MultiRadarAxis(if (ru) "Память" else "Memory", memVals)
        )
    }

    private fun buildMultiSummary(
        entries: List<NamedReport>,
        ranked: List<RankedEngineSummary>,
        bestSpeedIdx: Int?,
        bestEnergyIdx: Int?,
        bestLatIdx: Int?,
        ru: Boolean
    ): String {
        val top = ranked[0]
        val second = ranked[1]
        val sb = StringBuilder()
        if (ru) {
            sb.append("Среди ${entries.size} движков лидирует ${top.label} (${top.score} б., отрыв от 2-го места +${second.gapFromLeader}). ")
            if (bestSpeedIdx != null) sb.append("Быстрее всех: ${entries[bestSpeedIdx].label}. ")
            if (bestEnergyIdx != null) sb.append("Экономичнее: ${entries[bestEnergyIdx].label}. ")
            if (bestLatIdx != null && bestLatIdx != bestSpeedIdx) sb.append("Минимальный p99: ${entries[bestLatIdx].label}.")
        } else {
            sb.append("Among ${entries.size} engines, ${top.label} leads at ${top.score} pts (+${second.gapFromLeader} over #2). ")
            if (bestSpeedIdx != null) sb.append("Fastest: ${entries[bestSpeedIdx].label}. ")
            if (bestEnergyIdx != null) sb.append("Most power-efficient: ${entries[bestEnergyIdx].label}.")
        }
        return sb.toString().trim()
    }

    private fun buildFullRunDigestConclusion(
        entries: List<NamedReport>,
        ranked: List<RankedEngineSummary>,
        ru: Boolean
    ): ConclusionBlock? {
        val maxDurMs = entries.maxOfOrNull { it.report.totalDurationMs } ?: 0L
        val maxSc = entries.maxOfOrNull { it.report.scenarios.size } ?: 0
        if (maxDurMs < 60_000L && maxSc < 5) return null
        val mins = max(1, (maxDurMs / 60_000L).toInt())
        val top = ranked.first()
        val totalErrs = entries.sumOf { it.report.summary.totalErrors }
        val maxHeat = entries.mapNotNull { it.report.deviceHardware?.socTempDeltaC }.maxOrNull() ?: 0.0
        val title = if (ru) "Сводка полного / длительного прогона (~${mins} мин)" else "Full / Long-Run Digest (~${mins}m)"
        val body = if (ru) {
            "Пройдено до $maxSc этапов за ~${mins} мин на движок. Лидер: ${top.label} (${top.score} б.). " +
                "Макс. нагрев SoC за прогон: ${signed1(maxHeat)}°C, суммарных сбоев по выборке: $totalErrs."
        } else {
            "Completed up to $maxSc stages across ~${mins}m per engine. Leader: ${top.label} (${top.score} pts). " +
                "Peak SoC delta: ${signed1(maxHeat)}°C, total errors across cohort: $totalErrs."
        }
        return ConclusionBlock(title, body)
    }

    private fun buildMultiConclusions(
        entries: List<NamedReport>,
        ranked: List<RankedEngineSummary>,
        bestSpeedIdx: Int?,
        bestLatIdx: Int?,
        bestCpuIdx: Int?,
        bestEnergyIdx: Int?,
        ru: Boolean
    ): List<ConclusionBlock> {
        val blocks = mutableListOf<ConclusionBlock>()
        buildFullRunDigestConclusion(entries, ranked, ru)?.let { blocks += it }

        val top = ranked.first()
        val last = ranked.last()
        blocks += ConclusionBlock(
            title = if (ru) "Итоговая расстановка сил (${entries.size} участников)" else "Final Cohort Standings (${entries.size})",
            body = if (ru) {
                "Первое место у ${top.label} (${top.score} б.), на втором ${ranked[1].label} (${ranked[1].score} б.), замыкает таблицу ${last.label} (${last.score} б.)."
            } else {
                "#1 ${top.label} (${top.score} pts), #2 ${ranked[1].label} (${ranked[1].score} pts), and #${ranked.size} ${last.label} (${last.score} pts)."
            }
        )

        val spdName = bestSpeedIdx?.let { entries[it].label } ?: top.label
        val spdVal = bestSpeedIdx?.let { fmtMbps(entries[it].report.summary.sustainedMbps) } ?: "—"
        val latName = bestLatIdx?.let { entries[it].label } ?: top.label
        val latVal = bestLatIdx?.let { "${fmt1(entries[it].report.summary.p99Ms)} ms" } ?: "—"
        blocks += ConclusionBlock(
            title = if (ru) "Скорость и отзывчивость сети" else "Throughput & Tail Latency",
            body = if (ru) {
                "По потоку быстрее всех $spdName ($spdVal), а самый стабильный отклик p99 показал $latName ($latVal)."
            } else {
                "$spdName led throughput at $spdVal while $latName held the tightest p99 latency ($latVal)."
            }
        )

        val effIdx = bestEnergyIdx ?: bestCpuIdx ?: top.originalIndex
        val effName = entries[effIdx].label
        val effRep = entries[effIdx].report
        val effMetric = effRep.energySurvival?.let { fmtEnergyCost(it).takeIf { s -> s != "—" } }
            ?: "${fmt2(effRep.summary.cpuMsPerMb)} ms/MB CPU"
        blocks += ConclusionBlock(
            title = if (ru) "Расход батареи, CPU и нагрев" else "Power, CPU & Thermal Behavior",
            body = if (ru) {
                "Самым бережным к заряду и процессору стал $effName ($effMetric). У каждого участника ниже разобраны конкретные сильные стороны и точки роста."
            } else {
                "$effName was the lightest on battery and CPU ($effMetric). Per-engine strengths and weak spots follow below."
            }
        )

        val esList = entries.mapIndexedNotNull { idx, e -> e.report.energySurvival?.let { idx to it } }
        if (esList.isNotEmpty()) {
            val bestSurv = esList.maxByOrNull { it.second.screenWakeSurvivalPct }!!
            val quietestSleep = esList.minByOrNull { it.second.sleepWakeupsPerSec }!!
            blocks += ConclusionBlock(
                title = if (ru) "Сон экрана и живучесть Flowseal" else "Sleep Quiescence & Wake Survival",
                body = if (ru) {
                    "После блокировки экрана надёжнее всех восстанавливает связь ${entries[bestSurv.first].label} (${fmt1(bestSurv.second.screenWakeSurvivalPct)}%), а реже всех будит модем во сне ${entries[quietestSleep.first].label} (${fmt1(quietestSleep.second.sleepWakeupsPerSec)}/с)."
                } else {
                    "${entries[bestSurv.first].label} led screen-wake recovery (${fmt1(bestSurv.second.screenWakeSurvivalPct)}%), while ${entries[quietestSleep.first].label} had the quietest sleep wakeups (${fmt1(quietestSleep.second.sleepWakeupsPerSec)}/s)."
                }
            )
        }
        return blocks
    }
}
