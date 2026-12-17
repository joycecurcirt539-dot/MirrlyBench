package com.mirrly.bench.core

import org.json.JSONObject
import java.util.Locale

/**
 * Strips host/tooling filesystem paths and AI/agent terms from reports, logs, UI labels, and exports.
 */
object BenchSanitizer {
    private val forbiddenTokenRegex = Regex(
        "(?i)(antigravity|\\.gemini|gemini|claude|codex|openai|chatgpt|anthropic|deepseek|neural|нейросети|нейросеть|нейросет|искусственн\\S*\\s+интеллект\\S*)"
    )

    private val embeddedPathRegex = Regex(
        """(?i)(?:[A-Za-z]:\\[^\s"'|,;]+|/(?:Users|home|data|sdcard|storage|tmp|var|etc|usr|mnt)/[^\s"'|,;]+)"""
    )

    fun sanitizeLabel(raw: String): String {
        if (raw.isBlank()) return ""
        val tokens = raw.trim().split(Regex("\\s+")).mapNotNull { tok ->
            if (tok.startsWith("attach:", ignoreCase = true)) {
                tok
            } else if (looksLikeHostOrToolingPath(tok)) {
                tok.substringAfterLast('/').substringAfterLast('\\')
            } else {
                tok
            }
        }
        return cleanScrubbedText(tokens.joinToString(" "))
    }

    fun sanitizeArtifactPath(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith("attach:", ignoreCase = true)) {
            return cleanScrubbedText(trimmed)
        }
        val base = trimmed.substringAfterLast('/').substringAfterLast('\\')
        val cleaned = cleanScrubbedText(base)
        return cleaned.ifBlank { "engine-binary" }
    }

    fun sanitizeLogLine(raw: String): String {
        if (raw.isBlank()) return ""
        val collapsedPaths = embeddedPathRegex.replace(raw) { match ->
            val v = match.value
            val base = v.substringAfterLast('/').substringAfterLast('\\')
            base.ifBlank { "file" }
        }
        return cleanScrubbedText(collapsedPaths, preservePunctuation = true)
    }

    fun sanitizeRawJson(rawJson: String): String {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return rawJson
        return runCatching {
            val root = JSONObject(trimmed)
            sanitizeReportJsonObject(root)
            root.optJSONObject("report")?.let { sanitizeReportJsonObject(it) }
            root.optJSONObject("report_a")?.let { sanitizeReportJsonObject(it) }
            root.optJSONObject("report_b")?.let { sanitizeReportJsonObject(it) }
            root.toString()
        }.getOrElse {
            sanitizeLogLine(trimmed)
        }
    }

    private fun sanitizeReportJsonObject(obj: JSONObject) {
        obj.optJSONObject("platform")?.let { plat ->
            val dev = plat.optString("device_label", "")
            if (dev.isNotEmpty()) {
                plat.put("device_label", sanitizeLabel(dev))
            }
        }
        obj.optJSONObject("config")?.let { cfg ->
            val dev = cfg.optString("device_label", "")
            if (dev.isNotEmpty()) {
                cfg.put("device_label", sanitizeLabel(dev))
            }
        }
        obj.optJSONObject("binary_meta")?.let { meta ->
            val p = meta.optString("path", "")
            if (p.isNotEmpty()) {
                meta.put("path", sanitizeArtifactPath(p))
            }
        }
    }

    private fun looksLikeHostOrToolingPath(token: String): Boolean {
        val lower = token.lowercase(Locale.US)
        if (lower.startsWith("attach:")) return false
        return token.contains('\\') ||
            token.contains(":\\") ||
            lower.startsWith("/users/") ||
            lower.startsWith("/home/") ||
            lower.startsWith("/data/") ||
            lower.startsWith("/sdcard/") ||
            lower.startsWith("/storage/") ||
            lower.startsWith("/tmp/") ||
            lower.startsWith("/var/") ||
            lower.startsWith("/etc/") ||
            lower.startsWith("/usr/") ||
            lower.contains(".gemini") ||
            lower.contains("antigravity") ||
            lower.contains("/brain/")
    }

    private fun cleanScrubbedText(input: String, preservePunctuation: Boolean = false): String {
        var s = forbiddenTokenRegex.replace(input, "")
        s = s.replace(Regex("_{2,}"), "_").replace(Regex("\\s{2,}"), " ")
        if (preservePunctuation) {
            return s.trim()
        }
        s = s.trim().trim { ch -> ch == ' ' || ch == '-' || ch == '_' || ch == '·' || ch == '|' || ch == ':' }
        if (s.startsWith('.')) {
            s = "engine$s"
        }
        return s.trim()
    }
}
