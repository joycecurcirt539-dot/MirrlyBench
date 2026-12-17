package com.mirrly.bench.core

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class ReportHistoryStore(private val context: Context) {

    private val reportsDir = File(context.filesDir, "reports").apply { mkdirs() }
    private val indexFile = File(context.filesDir, "history_index.json")

    fun loadAll(): List<HistoryRunItem> {
        if (!indexFile.exists()) return emptyList()
        return try {
            val arr = JSONArray(indexFile.readText())
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.getJSONObject(idx)
                val entriesArr = o.optJSONArray("entries")
                val parsedEntries = if (entriesArr != null && entriesArr.length() > 0) {
                    (0 until entriesArr.length()).mapNotNull { eIdx ->
                        val eo = entriesArr.getJSONObject(eIdx)
                        val p = eo.optString("path", "")
                        if (p.isBlank() || !File(p).exists()) return@mapNotNull null
                        HistoryEntryMeta(
                            label = eo.optString("label", "Engine ${eIdx + 1}"),
                            path = p,
                            score = eo.optInt("score", 0),
                            deliveryPct = eo.optDouble("delivery_pct", 0.0),
                            mjPerMb = eo.optDouble("mj_per_mb", 0.0)
                        )
                    }
                } else {
                    emptyList()
                }
                val pathA = parsedEntries.getOrNull(0)?.path ?: o.optString("path_a", "")
                if (pathA.isBlank() || !File(pathA).exists()) return@mapNotNull null
                val pathB = parsedEntries.getOrNull(1)?.path
                    ?: if (o.isNull("path_b")) null else o.optString("path_b")
                val scoreA = parsedEntries.getOrNull(0)?.score ?: o.optInt("score_a", 0)
                val scoreB = parsedEntries.getOrNull(1)?.score
                    ?: if (o.isNull("score_b")) null else o.optInt("score_b")
                val deliveryA = parsedEntries.getOrNull(0)?.deliveryPct ?: o.optDouble("delivery_a", 0.0)
                val mjPerMbA = parsedEntries.getOrNull(0)?.mjPerMb ?: o.optDouble("mj_per_mb_a", 0.0)
                val finalEntries = parsedEntries.ifEmpty {
                    buildList {
                        add(HistoryEntryMeta("Slot 1", pathA, scoreA, deliveryA, mjPerMbA))
                        if (!pathB.isNullOrBlank() && File(pathB).exists()) {
                            add(HistoryEntryMeta("Slot 2", pathB, scoreB ?: 0))
                        }
                    }
                }
                HistoryRunItem(
                    id = o.getString("id"),
                    timestampMs = o.getLong("timestamp_ms"),
                    title = o.getString("title"),
                    subtitle = o.optString("subtitle", ""),
                    isDuel = finalEntries.size > 1 || o.optBoolean("is_duel", false),
                    pathA = pathA,
                    pathB = pathB,
                    scoreA = scoreA,
                    scoreB = scoreB,
                    deliveryA = deliveryA,
                    mjPerMbA = mjPerMbA,
                    entries = finalEntries
                )
            }.sortedByDescending { it.timestampMs }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun saveIndex(items: List<HistoryRunItem>) {
        val arr = JSONArray()
        for (item in items) {
            val entArr = JSONArray()
            for (e in item.entries) {
                entArr.put(
                    JSONObject().apply {
                        put("label", e.label)
                        put("path", e.path)
                        put("score", e.score)
                        put("delivery_pct", e.deliveryPct)
                        put("mj_per_mb", e.mjPerMb)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("timestamp_ms", item.timestampMs)
                    put("title", item.title)
                    put("subtitle", item.subtitle)
                    put("is_duel", item.isDuel)
                    put("path_a", item.pathA)
                    put("path_b", item.pathB ?: JSONObject.NULL)
                    put("score_a", item.scoreA)
                    put("score_b", item.scoreB ?: JSONObject.NULL)
                    put("delivery_a", item.deliveryA)
                    put("mj_per_mb_a", item.mjPerMbA)
                    put("entries", entArr)
                }
            )
        }
        indexFile.writeText(arr.toString(2))
    }

    fun saveBatchRun(
        title: String,
        subtitle: String,
        namedJsons: List<Pair<String, String>>
    ): HistoryRunItem {
        require(namedJsons.isNotEmpty()) { "namedJsons must not be empty" }
        val id = UUID.randomUUID().toString().take(8)
        val ts = System.currentTimeMillis()
        val savedEntries = namedJsons.mapIndexed { idx, (label, rawJson) ->
            val cleanJson = BenchSanitizer.sanitizeRawJson(rawJson)
            val cleanLabel = BenchSanitizer.sanitizeLabel(label).ifBlank { "Engine ${idx + 1}" }
            val file = File(reportsDir, "${ts}_${id}_${idx}.json").apply { writeText(cleanJson) }
            val rep = BenchmarkJsonParser.parseBenchReport(cleanJson)
            HistoryEntryMeta(
                label = cleanLabel,
                path = file.absolutePath,
                score = rep.carrierSim?.overallSurvivalScore ?: rep.summary.score,
                deliveryPct = rep.carrierSim?.carriers?.map { it.packetDeliveryPct }?.average()?.takeIf { !it.isNaN() }
                    ?: rep.energySurvival?.packetDeliveryPct
                    ?: 0.0,
                mjPerMb = rep.energySurvival?.energyMjPerMb ?: 0.0
            )
        }
        val first = savedEntries.first()
        val second = savedEntries.getOrNull(1)
        val cleanTitle = BenchSanitizer.sanitizeLabel(title).ifBlank { first.label }
        val cleanSubtitle = BenchSanitizer.sanitizeLabel(subtitle)
        val item = HistoryRunItem(
            id = id,
            timestampMs = ts,
            title = cleanTitle,
            subtitle = cleanSubtitle,
            isDuel = savedEntries.size > 1,
            pathA = first.path,
            pathB = second?.path,
            scoreA = first.score,
            scoreB = second?.score,
            deliveryA = first.deliveryPct,
            mjPerMbA = first.mjPerMb,
            entries = savedEntries
        )
        saveIndex(listOf(item) + loadAll())
        return item
    }

    fun saveRun(title: String, subtitle: String, jsonA: String, jsonB: String?): HistoryRunItem {
        val parts = if (title.contains(" vs ")) title.split(" vs ").map { it.trim() } else listOf(title)
        val list = buildList {
            add((parts.getOrNull(0).orEmpty().ifBlank { "Slot 1" }) to jsonA)
            if (jsonB != null) {
                add((parts.getOrNull(1).orEmpty().ifBlank { "Slot 2" }) to jsonB)
            }
        }
        return saveBatchRun(title, subtitle, list)
    }

    fun loadReportBundle(item: HistoryRunItem): ActiveReportBundle? {
        return try {
            val sourceEntries = item.entries.ifEmpty {
                buildList {
                    add(HistoryEntryMeta("Slot 1", item.pathA, item.scoreA, item.deliveryA, item.mjPerMbA))
                    val pb = item.pathB
                    if (!pb.isNullOrBlank()) {
                        add(HistoryEntryMeta("Slot 2", pb, item.scoreB ?: 0))
                    }
                }
            }
            val titleParts = item.title.split(" vs ").map { it.trim() }
            val loaded = sourceEntries.mapIndexedNotNull { idx, meta ->
                val f = File(meta.path)
                if (!f.exists()) return@mapIndexedNotNull null
                val rep = BenchmarkJsonParser.parseBenchReport(f.readText())
                val resolved = if (meta.label.startsWith("Slot ")) {
                    val fallback = titleParts.getOrNull(idx).orEmpty().ifBlank { item.title }
                    BenchSanitizer.sanitizeLabel(resolveEntryDisplayLabel(rep, fallback, meta.label))
                } else {
                    BenchSanitizer.sanitizeLabel(meta.label)
                }
                NamedReport(resolved.ifBlank { "Engine ${idx + 1}" }, rep)
            }
            if (loaded.isEmpty()) return null
            ActiveReportBundle(
                entries = dedupeNamedReports(loaded),
                displayTitle = BenchSanitizer.sanitizeLabel(item.title).ifBlank { loaded.first().label },
                logTail = ""
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun importExternalJsonUri(uri: Uri): Result<HistoryRunItem> {
        return try {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: return Result.failure(IllegalStateException("Cannot read JSON"))
            val cleanRaw = BenchSanitizer.sanitizeRawJson(raw)
            val rep = BenchmarkJsonParser.parseBenchReport(cleanRaw)
            val label = rep.platform.deviceLabel.ifBlank { rep.engineVersion.ifBlank { "Imported" } }
            val item = saveRun(
                title = label,
                subtitle = "${rep.mode} · ${rep.platform.arch}",
                jsonA = cleanRaw,
                jsonB = null
            )
            Result.success(item)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun deleteRun(id: String): List<HistoryRunItem> {
        val current = loadAll()
        val target = current.firstOrNull { it.id == id }
        if (target != null) {
            runCatching { File(target.pathA).delete() }
            target.pathB?.let { p -> runCatching { File(p).delete() } }
            target.entries.forEach { e -> runCatching { File(e.path).delete() } }
        }
        val updated = current.filterNot { it.id == id }
        saveIndex(updated)
        return updated
    }
}
