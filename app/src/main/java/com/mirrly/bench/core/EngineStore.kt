package com.mirrly.bench.core

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.UUID

class EngineStore(private val context: Context) {

    private val enginesDir = File(context.filesDir, "engines").apply { mkdirs() }
    private val indexFile = File(context.filesDir, "engines_index.json")
    private val builtinSettingsFile = File(context.filesDir, "builtin_settings.json")

    private fun loadBuiltinSettings(): Map<String, String> {
        if (!builtinSettingsFile.exists()) return emptyMap()
        return runCatching {
            val o = JSONObject(builtinSettingsFile.readText())
            buildMap {
                val keys = o.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = o.optString(k, "")
                    if (v.isNotBlank()) put(k, v)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun saveBuiltinSettings(overrides: Map<String, String>) {
        if (overrides.isEmpty()) {
            runCatching { builtinSettingsFile.delete() }
            return
        }
        val o = JSONObject()
        overrides.forEach { (k, v) -> if (v.isNotBlank()) o.put(k, v) }
        builtinSettingsFile.writeText(o.toString(2))
    }

    fun builtinProfile(): EngineProfile {
        val libFile = File(context.applicationInfo.nativeLibraryDir, "libmirrlyengine.so")
        val libPath = libFile.absolutePath
        return EngineProfile(
            id = "builtin",
            name = "mirrlyengine (Built-in)",
            type = EngineType.BUILTIN,
            filePath = libPath,
            sha256 = "",
            sizeBytes = libFile.takeIf { it.exists() }?.length() ?: 0L,
            abi = "arm64-v8a",
            cffiExports = listOf(
                "StartProxy",
                "StartSocks5Proxy",
                "StartEngineBenchmark",
                "GetEngineBenchmarkStatusJson",
                "SetAutoPilotMode",
                "GetAutoPilotMode",
                "SetRuntimeWorkerThreads",
                "GetEngineSettingsSchemaJson",
                "GetEngineSettingsJson",
                "ApplyEngineSettingsJson"
            ),
            sourceInfo = "built-in Rust core",
            detectedFamily = "mirrlyengine",
            packageHint = context.packageName,
            originAuthor = "MirrlyDev",
            originProject = "mirrlyengine",
            upstreamHeritage = "Flowseal/tg-ws-proxy",
            isMirrlyAppVerified = true,
            allSettingsExports = listOf(
                "SetAutoPilotMode",
                "GetAutoPilotMode",
                "SetAutoPilotEnabled",
                "SetRuntimeWorkerThreads",
                "SetBatteryQoSLevel",
                "SetPoolSize",
                "SetTlsEnabled",
                "SetTlsFingerprintProfile",
                "SetTlsClientHelloSplitEnabled",
                "SetTlsSplitAllDomainsEnabled",
                "SetTlsSplitOptions",
                "SetTlsRecordPaddingEnabled",
                "SetWsHttpFallbackEnabled",
                "SetDohMode",
                "SetFlowsealPerDcEnabled",
                "SetMediaGatewayMode",
                "SetSocks5Optimistic",
                "SetSocks5UplinkMode",
                "SetTcpNoDelay",
                "SetTcpMss",
                "SetMaxSocketBufferCeiling",
                "SetZombiePoolMaxAgeSecs",
                "GetEngineSettingsSchemaJson",
                "GetEngineSettingsJson",
                "ApplyEngineSettingsJson"
            ),
            supportsSettingsJson = true,
            supportsAutopilot = true,
            settingsExportsScanned = true,
            settingsOverrides = loadBuiltinSettings()
        )
    }

    fun loadAll(): List<EngineProfile> {
        val list = mutableListOf(builtinProfile())
        if (!indexFile.exists()) return list
        return try {
            val arr = JSONArray(indexFile.readText())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val typeName = o.optString("type", EngineType.EXTERNAL_CFFI.name)
                val rawType = EngineType.entries.firstOrNull { it.name == typeName } ?: EngineType.JNI_ONLY
                val path = o.optString("file_path", "")
                if (rawType != EngineType.ATTACH && path.isNotEmpty() && !File(path).exists()) {
                    continue
                }
                val expArr = o.optJSONArray("cffi_exports") ?: JSONArray()
                val exports = (0 until expArr.length()).map { expArr.optString(it) }
                val sizeBytes = o.optLong("size_bytes", 0L)
                val engName = o.getString("name")
                val smallSoStub = rawType == EngineType.CLI_ELF &&
                    path.endsWith(".so", ignoreCase = true) &&
                    sizeBytes in 1 until (128 * 1024) &&
                    !engName.contains("mtg", ignoreCase = true) &&
                    !engName.contains("telemt", ignoreCase = true) &&
                    !engName.contains("tg-ws", ignoreCase = true)
                // Fix legacy wrongly tagged shared libs or tiny .so trampoline stubs.
                val type = when {
                    rawType == EngineType.EXTERNAL_CFFI &&
                        exports.none { it == "StartProxy" || it == "StartSocks5Proxy" } -> EngineType.JNI_ONLY
                    smallSoStub -> EngineType.JNI_ONLY
                    else -> rawType
                }
                val evArr = o.optJSONArray("origin_evidence") ?: JSONArray()
                val evidence = (0 until evArr.length()).map { evArr.optString(it) }.filter { it.isNotBlank() }
                val pkgHint = o.optString("package_hint", "")
                val verifiedMirrly = o.optBoolean("is_mirrly_app_verified", false)
                val isFriend = !verifiedMirrly && (
                    o.optBoolean("is_mirrly_friend", false) ||
                        isMirrlyFriendPackage(pkgHint, engName)
                    )
                list.add(
                    EngineProfile(
                        id = o.getString("id"),
                        name = engName,
                        type = type,
                        filePath = path,
                        sha256 = o.optString("sha256", ""),
                        sizeBytes = sizeBytes,
                        abi = o.optString("abi", "arm64-v8a"),
                        cffiExports = exports,
                        cliTemplate = o.optString(
                            "cli_template",
                            "{path} --host {host} --port {port} --secret {raw_secret}"
                        ),
                        attachAddr = o.optString("attach_addr", ""),
                        attachTarget = o.optString("attach_target", ""),
                        sourceInfo = o.optString("source_info", ""),
                        detectedFamily = o.optString("detected_family", ""),
                        packageHint = pkgHint,
                        originAuthor = o.optString("origin_author", ""),
                        originProject = o.optString("origin_project", ""),
                        originVersion = o.optString("origin_version", ""),
                        compilerInfo = o.optString("compiler_info", ""),
                        upstreamHeritage = o.optString("upstream_heritage", ""),
                        lineageSignature = o.optString("lineage_signature", ""),
                        originEvidence = evidence,
                        isMirrlyAppVerified = verifiedMirrly,
                        isMirrlyFriend = isFriend,
                        allSettingsExports = run {
                            val sArr = o.optJSONArray("all_settings_exports") ?: JSONArray()
                            (0 until sArr.length()).map { sArr.optString(it) }.filter { it.isNotBlank() }
                        },
                        supportsSettingsJson = o.optBoolean("supports_settings_json", false),
                        supportsAutopilot = o.optBoolean("supports_autopilot", false),
                        settingsExportsScanned = o.optBoolean("settings_exports_scanned", false),
                        settingsOverrides = buildMap {
                            o.optJSONObject("settings_overrides")?.let { sObj ->
                                val keys = sObj.keys()
                                while (keys.hasNext()) {
                                    val k = keys.next()
                                    val v = sObj.optString(k, "")
                                    if (v.isNotBlank()) put(k, v)
                                }
                            }
                        },
                        extraCliArgs = o.optString("extra_cli_args", ""),
                        discoveredCliFlags = run {
                            val fArr = o.optJSONArray("discovered_cli_flags") ?: JSONArray()
                            (0 until fArr.length()).mapNotNull { fIdx ->
                                val fObj = fArr.optJSONObject(fIdx) ?: return@mapNotNull null
                                val fl = fObj.optString("flag", "").trim()
                                if (fl.isBlank()) return@mapNotNull null
                                CliFlagSpec(
                                    flag = fl,
                                    shortFlag = fObj.optString("short_flag", "").trim(),
                                    takesValue = fObj.optBoolean("takes_value", false),
                                    description = fObj.optString("description", "").trim()
                                )
                            }
                        }
                    )
                )
            }
            list
        } catch (_: Throwable) {
            list
        }
    }

    private fun saveUserEngines(all: List<EngineProfile>) {
        val arr = JSONArray()
        for (e in all) {
            if (e.type == EngineType.BUILTIN) continue
            val o = JSONObject().apply {
                put("id", e.id)
                put("name", e.name)
                put("type", e.type.name)
                put("file_path", e.filePath)
                put("sha256", e.sha256)
                put("size_bytes", e.sizeBytes)
                put("abi", e.abi)
                put("cffi_exports", JSONArray(e.cffiExports))
                put("cli_template", e.cliTemplate)
                put("attach_addr", e.attachAddr)
                put("attach_target", e.attachTarget)
                put("source_info", e.sourceInfo)
                put("detected_family", e.detectedFamily)
                put("package_hint", e.packageHint)
                put("origin_author", e.originAuthor)
                put("origin_project", e.originProject)
                put("origin_version", e.originVersion)
                put("compiler_info", e.compilerInfo)
                put("upstream_heritage", e.upstreamHeritage)
                put("lineage_signature", e.lineageSignature)
                put("origin_evidence", JSONArray(e.originEvidence))
                put("is_mirrly_app_verified", e.isMirrlyAppVerified)
                put("is_mirrly_friend", e.isMirrlyFriend)
                put("all_settings_exports", JSONArray(e.allSettingsExports))
                put("supports_settings_json", e.supportsSettingsJson)
                put("supports_autopilot", e.supportsAutopilot)
                put("settings_exports_scanned", e.settingsExportsScanned)
                put("settings_overrides", JSONObject().apply {
                    e.settingsOverrides.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) }
                })
                put("extra_cli_args", e.extraCliArgs)
                put("discovered_cli_flags", JSONArray().apply {
                    e.discoveredCliFlags.forEach { f ->
                        put(JSONObject().apply {
                            put("flag", f.flag)
                            put("short_flag", f.shortFlag)
                            put("takes_value", f.takesValue)
                            put("description", f.description)
                        })
                    }
                })
            }
            arr.put(o)
        }
        indexFile.writeText(arr.toString(2))
    }

    fun importBinaryUri(uri: Uri): Result<List<EngineProfile>> {
        val displayName = resolveDisplayName(uri) ?: "engine_${System.currentTimeMillis()}"
        val cleanName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val id = UUID.randomUUID().toString().take(8)
        val destFile = File(enginesDir, "${id}_$cleanName")

        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            } ?: return Result.failure(IllegalStateException("Cannot open input stream"))

            destFile.setReadable(true, false)
            destFile.setExecutable(true, false)

            val insp = BenchmarkJsonParser.parseInspection(NativeBenchBridge.inspectBinary(destFile.absolutePath))
            if (!insp.ok || !insp.isValidElf) {
                destFile.delete()
                return Result.failure(IllegalStateException(insp.error ?: "Not a valid ELF binary"))
            }

            val type = mapEngineKind(insp.engineKind)
            val defaultTpl = insp.cliTemplateHint.ifBlank { guessCliTemplate(cleanName) }
            val profile = EngineProfile(
                id = id,
                name = cleanName.removeSuffix(".so"),
                type = type,
                filePath = destFile.absolutePath,
                sha256 = insp.sha256,
                sizeBytes = insp.sizeBytes,
                abi = insp.elfArch,
                cffiExports = insp.cffiExports,
                cliTemplate = defaultTpl,
                sourceInfo = cleanName,
                detectedFamily = insp.detectedFamily,
                originAuthor = insp.originAuthor,
                originProject = insp.originProject,
                originVersion = insp.originVersion,
                compilerInfo = insp.compilerInfo,
                upstreamHeritage = insp.upstreamHeritage,
                lineageSignature = insp.lineageSignature,
                originEvidence = insp.originEvidence,
                allSettingsExports = insp.allSettingsExports,
                supportsSettingsJson = insp.supportsSettingsJson,
                supportsAutopilot = insp.supportsAutopilot,
                settingsExportsScanned = true
            )
            val updated = loadAll() + profile
            saveUserEngines(updated)
            Result.success(listOf(profile))
        } catch (t: Throwable) {
            destFile.delete()
            Result.failure(t)
        }
    }

    fun stageApkUri(uri: Uri): Result<StagedApkResult> {
        val displayName = resolveDisplayName(uri) ?: "package.apk"
        val cleanApk = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val id = UUID.randomUUID().toString().take(8)
        val tempApk = File(context.cacheDir, "import_${id}_$cleanApk")
        val stageDir = File(context.cacheDir, "apk_stage_$id").apply { mkdirs() }

        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                tempApk.outputStream().use { output -> input.copyTo(output) }
            } ?: return Result.failure(IllegalStateException("Cannot open APK"))

            val rawRes = NativeBenchBridge.extractEnginesFromApk(
                tempApk.absolutePath,
                stageDir.absolutePath,
                "arm64-v8a"
            )
            val (ok, payload) = BenchmarkJsonParser.parseApkExtraction(rawRes)
            val (err, entries) = payload
            if (!ok) {
                stageDir.deleteRecursively()
                return Result.failure(IllegalStateException(err ?: "APK extraction failed"))
            }
            if (entries.isEmpty()) {
                stageDir.deleteRecursively()
                return Result.failure(IllegalStateException("В APK не найдено прокси-движков"))
            }
            val srcLabel = cleanApk
                .removeSuffix(".apk")
                .removeSuffix(".apks")
                .removeSuffix(".xapk")
                .removeSuffix(".zip")
            Result.success(StagedApkResult(srcLabel, stageDir.absolutePath, entries))
        } catch (t: Throwable) {
            stageDir.deleteRecursively()
            Result.failure(t)
        } finally {
            tempApk.delete()
        }
    }

    fun stageInstalledApp(app: InstalledAppCandidate): Result<StagedApkResult> {
        val id = UUID.randomUUID().toString().take(8)
        val stageDir = File(context.cacheDir, "app_stage_$id").apply { mkdirs() }
        return try {
            val allEntries = mutableListOf<ApkExtractedEntry>()
            val seenSha = HashSet<String>()
            for ((idx, apkPath) in app.apkPaths.withIndex()) {
                val subOut = File(stageDir, "part_$idx")
                val rawRes = NativeBenchBridge.extractEnginesFromApk(apkPath, subOut.absolutePath, "arm64-v8a")
                val (ok, payload) = BenchmarkJsonParser.parseApkExtraction(rawRes)
                if (ok) {
                    for (entry in payload.second) {
                        val key = entry.inspection.sha256.ifBlank { entry.outputPath }
                        if (seenSha.add(key)) {
                            allEntries += entry
                        } else {
                            runCatching { File(entry.outputPath).delete() }
                        }
                    }
                }
            }
            if (allEntries.isEmpty()) {
                stageDir.deleteRecursively()
                return Result.failure(IllegalStateException("В приложении ${app.appLabel} не найдено прокси-движков"))
            }
            Result.success(
                StagedApkResult(
                    sourceLabel = app.appLabel.ifBlank { app.packageName },
                    stagingDir = stageDir.absolutePath,
                    entries = allEntries
                )
            )
        } catch (t: Throwable) {
            stageDir.deleteRecursively()
            Result.failure(t)
        }
    }

    fun commitStagedApk(
        staged: StagedApkResult,
        selectedArchiveEntries: Set<String>,
        packageHint: String = ""
    ): Result<List<EngineProfile>> {
        val id = UUID.randomUUID().toString().take(8)
        val finalDir = File(enginesDir, "apk_$id").apply { mkdirs() }
        return try {
            val chosen = staged.entries.filter { it.archiveEntry in selectedArchiveEntries }
            if (chosen.isEmpty()) {
                return Result.failure(IllegalStateException("No engine selected from APK"))
            }
            val imported = chosen.mapIndexed { idx, entry ->
                val srcFile = File(entry.outputPath)
                val safeName = srcFile.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
                val destFile = File(finalDir, if (File(finalDir, safeName).exists()) "${idx}_$safeName" else safeName)
                srcFile.copyTo(destFile, overwrite = true)
                destFile.setReadable(true, false)
                destFile.setExecutable(true, false)

                val baseName = safeName.removeSuffix(".so")
                val insp = entry.inspection
                val tpl = insp.cliTemplateHint.ifBlank { guessCliTemplate(baseName) }
                val verifiedMirrly = packageHint.isNotBlank() && isMirrlyCertVerified(packageHint)
                val isFriend = !verifiedMirrly && isMirrlyFriendPackage(packageHint, staged.sourceLabel)
                EngineProfile(
                    id = UUID.randomUUID().toString().take(8),
                    name = "${staged.sourceLabel} · $baseName",
                    type = mapEngineKind(insp.engineKind),
                    filePath = destFile.absolutePath,
                    sha256 = insp.sha256,
                    sizeBytes = insp.sizeBytes,
                    abi = insp.elfArch,
                    cffiExports = insp.cffiExports,
                    cliTemplate = tpl,
                    sourceInfo = entry.archiveEntry,
                    detectedFamily = insp.detectedFamily,
                    packageHint = packageHint,
                    originAuthor = insp.originAuthor,
                    originProject = insp.originProject,
                    originVersion = insp.originVersion,
                    compilerInfo = insp.compilerInfo,
                    upstreamHeritage = insp.upstreamHeritage,
                    lineageSignature = insp.lineageSignature,
                    originEvidence = insp.originEvidence,
                    isMirrlyAppVerified = verifiedMirrly,
                    isMirrlyFriend = isFriend,
                    allSettingsExports = insp.allSettingsExports,
                    supportsSettingsJson = insp.supportsSettingsJson,
                    supportsAutopilot = insp.supportsAutopilot,
                    settingsExportsScanned = true
                )
            }
            saveUserEngines(loadAll() + imported)
            Result.success(imported)
        } catch (t: Throwable) {
            finalDir.deleteRecursively()
            Result.failure(t)
        } finally {
            discardStagedApk(staged)
        }
    }

    fun discardStagedApk(staged: StagedApkResult) {
        runCatching { File(staged.stagingDir).deleteRecursively() }
    }

    fun importApkUri(uri: Uri): Result<List<EngineProfile>> {
        val staged = stageApkUri(uri).getOrElse { return Result.failure(it) }
        val picks = staged.entries.filter { it.isRecommended }.ifEmpty { staged.entries.take(1) }
        return commitStagedApk(staged, picks.map { it.archiveEntry }.toSet())
    }

    fun scanInstalledApps(): List<InstalledAppCandidate> {
        val pm = context.packageManager
        val pkgKeywords = listOf(
            "mirrly", "proxy", "mtproto", "mtg", "telemt", "tgws", "socks",
            "telegram", "mirrlygram", "ayugram", "velogram", "exteragram", "nekogram",
            "cherrygram", "v2ray", "xray", "singbox", "sing-box", "nekobox",
            "clash", "wireguard", "amnezia", "byedpi", "zapret", "vpn"
        )
        val libKeywords = listOf(
            "mirrly", "tgws", "tgproxy", "mtproto", "mtproxy", "mtg", "telemt",
            "xray", "v2ray", "singbox", "sing-box", "tun2socks", "hev-socks5",
            "wireguard", "wg-go", "amnezia", "byedpi", "ciadpi", "shadowsocks",
            "sslocal", "mihomo", "clash", "hysteria", "zapret"
        )
        val nonProxyPkgMarkers = listOf(
            "musically", "tiktok", "smarthome", "roblox", "youtube", "instagram",
            "facebook", "whatsapp", "sberbank", "tinkoff", "vkontakte", "wildberries",
            "ozon", "avito"
        )
        val systemDeny = setOf(
            "com.android.cameraextensions",
            "com.android.proxyhandler",
            "com.android.vpndialogs"
        )
        val apps = runCatching { pm.getInstalledApplications(0) }.getOrDefault(emptyList())
        return apps.mapNotNull { info ->
            if (info.packageName == context.packageName || info.packageName in systemDeny) return@mapNotNull null
            val isPureSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
            if (isPureSystem) return@mapNotNull null
            val srcDir = info.sourceDir ?: return@mapNotNull null
            val apkPaths = buildList {
                if (File(srcDir).canRead()) add(srcDir)
                info.splitSourceDirs?.forEach { p -> if (File(p).canRead()) add(p) }
            }
            if (apkPaths.isEmpty()) return@mapNotNull null

            val libDir = info.nativeLibraryDir?.let { File(it) }
            val soFiles = libDir?.takeIf { it.isDirectory }?.listFiles { f -> f.extension == "so" }.orEmpty()
            val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(info.packageName)
            val pkgLower = info.packageName.lowercase()
            val lblLower = label.lowercase()
            val signingSha = readAppSigningSha256(info.packageName)
            val isMirrlyDev = signingSha.equals(MIRRLY_RELEASE_CERT_SHA256, ignoreCase = true)
            val isMirrlyFriend = !isMirrlyDev && isMirrlyFriendPackage(info.packageName, label)
            val blockedApp = nonProxyPkgMarkers.any { kw -> pkgLower.contains(kw) }
            val likelyProxy = isMirrlyDev || isMirrlyFriend || (!blockedApp && (
                pkgKeywords.any { kw -> pkgLower.contains(kw) || lblLower.contains(kw) } ||
                    soFiles.any { f -> libKeywords.any { kw -> f.name.lowercase().contains(kw) } }
                ))

            InstalledAppCandidate(
                packageName = info.packageName,
                appLabel = label,
                apkPaths = apkPaths,
                nativeLibCount = soFiles.size,
                likelyProxy = likelyProxy,
                isMirrlyDev = isMirrlyDev,
                isMirrlyFriend = isMirrlyFriend,
                signingCertSha256 = signingSha
            )
        }.sortedWith(
            compareByDescending<InstalledAppCandidate> { it.isMirrlyDev }
                .thenByDescending { it.isMirrlyFriend }
                .thenByDescending { it.likelyProxy }
                .thenByDescending { it.nativeLibCount }
                .thenBy { it.appLabel.lowercase() }
        )
    }

    fun probeEngine(engine: EngineProfile): Pair<Boolean, String> {
        return when (engine.type) {
            EngineType.BUILTIN, EngineType.MIRRLY_INTERNAL ->
                true to "Ready: StartEngineBenchmark + GetBenchmarkStatusJson exported"
            EngineType.MIRRLY_CFFI, EngineType.EXTERNAL_CFFI ->
                true to "Ready C-FFI: ${engine.cffiExports.joinToString(", ")}"
            EngineType.CLI_ELF -> {
                val detailed = BenchmarkJsonParser.parseCliProbeDetailed(NativeBenchBridge.probeCliHelp(engine.filePath))
                if (detailed.parsedFlags.isNotEmpty()) {
                    saveDiscoveredCliFlags(engine.id, detailed.parsedFlags)
                }
                detailed.ok to "exit=${detailed.exitCode}${if (detailed.output.isNotBlank()) "\n${detailed.output}" else ""}"
            }
            EngineType.JNI_ONLY ->
                false to "JNI-only .so without StartProxy/CLI entrypoint; use Attach on running app"
            EngineType.ATTACH ->
                true to "Attach target: ${engine.attachAddr} ${engine.attachTarget}".trim()
        }
    }

    fun addAttachProfile(name: String, addr: String, procTarget: String): EngineProfile {
        val profile = EngineProfile(
            id = UUID.randomUUID().toString().take(8),
            name = name.ifBlank { "Attach $addr" },
            type = EngineType.ATTACH,
            filePath = "",
            sha256 = "",
            sizeBytes = 0L,
            abi = "live",
            attachAddr = addr.trim(),
            attachTarget = procTarget.trim(),
            sourceInfo = "attach:$addr"
        )
        saveUserEngines(loadAll() + profile)
        return profile
    }

    fun updateCliTemplate(engineId: String, template: String): List<EngineProfile> {
        val updated = loadAll().map {
            if (it.id == engineId) it.copy(cliTemplate = template) else it
        }
        saveUserEngines(updated)
        return updated
    }

    fun updateEngineSettings(
        engineId: String,
        overrides: Map<String, String>,
        extraCliArgs: String? = null
    ): List<EngineProfile> {
        val cleaned = overrides.filterValues { it.isNotBlank() }
        if (engineId == "builtin") {
            saveBuiltinSettings(cleaned)
            return loadAll()
        }
        val updated = loadAll().map {
            if (it.id == engineId) {
                it.copy(
                    settingsOverrides = cleaned,
                    extraCliArgs = extraCliArgs ?: it.extraCliArgs
                )
            } else {
                it
            }
        }
        saveUserEngines(updated)
        return updated
    }

    fun saveDiscoveredCliFlags(engineId: String, flags: List<CliFlagSpec>): List<EngineProfile> {
        if (engineId == "builtin") return loadAll()
        val updated = loadAll().map {
            if (it.id == engineId) it.copy(discoveredCliFlags = flags) else it
        }
        saveUserEngines(updated)
        return updated
    }

    fun deleteEngine(engineId: String): List<EngineProfile> {
        val current = loadAll()
        val target = current.firstOrNull { it.id == engineId }
        if (target != null && target.type != EngineType.BUILTIN && target.type != EngineType.ATTACH) {
            runCatching { File(target.filePath).delete() }
        }
        val remaining = current.filterNot { it.id == engineId }
        saveUserEngines(remaining)
        return remaining
    }

    private fun mapEngineKind(kind: String): EngineType = when (kind) {
        "mirrly_internal" -> EngineType.MIRRLY_INTERNAL
        "mirrly_cffi" -> EngineType.MIRRLY_CFFI
        "external_cffi" -> EngineType.EXTERNAL_CFFI
        "cli_elf" -> EngineType.CLI_ELF
        else -> EngineType.JNI_ONLY
    }

    private fun guessCliTemplate(filename: String): String {
        val lower = filename.lowercase()
        return when {
            lower.contains("go") || lower.contains("d0m") ->
                "{path} -mode mtproto -host {host} -port {port} -secret {raw_secret}"
            lower.contains("mtg") ->
                "{path} simple-run {host}:{port} {secret}"
            lower.contains("telemt") ->
                "{path} --listen {host}:{port} --secret {secret}"
            else ->
                "{path} --host {host} --port {port} --secret {raw_secret} -q"
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
    }

    fun readAppSigningSha256(packageName: String): String {
        return runCatching {
            val pm = context.packageManager
            val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val pi = pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val si = pi.signingInfo
                val sigs = if (si?.hasMultipleSigners() == true) {
                    si.apkContentsSigners
                } else {
                    si?.signingCertificateHistory ?: si?.apkContentsSigners
                }
                sigs?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                val pi = pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                pi.signatures?.firstOrNull()?.toByteArray()
            }
            if (certBytes == null) return ""
            val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
            digest.joinToString(":") { "%02X".format(it) }
        }.getOrDefault("")
    }

    fun isMirrlyCertVerified(packageName: String): Boolean {
        return readAppSigningSha256(packageName).equals(MIRRLY_RELEASE_CERT_SHA256, ignoreCase = true)
    }

    fun backfillMissingProvenance(): List<EngineProfile> {
        val current = loadAll()
        var dirty = false
        val updated = current.map { eng ->
            if (eng.type == EngineType.ATTACH || eng.type == EngineType.BUILTIN || eng.filePath.isBlank()) {
                eng
            } else if (((eng.originAuthor.isBlank() && eng.lineageSignature.isBlank()) ||
                    (eng.type != EngineType.CLI_ELF && !eng.settingsExportsScanned) ||
                    (eng.detectedFamily == "mirrlyengine" && !eng.supportsSettingsJson)) && File(eng.filePath).exists()) {
                val insp = runCatching {
                    BenchmarkJsonParser.parseInspection(NativeBenchBridge.inspectBinary(eng.filePath))
                }.getOrNull()
                if (insp != null && insp.ok) {
                    dirty = true
                    val verifiedMirrly = eng.isMirrlyAppVerified ||
                        (eng.packageHint.isNotBlank() && isMirrlyCertVerified(eng.packageHint))
                    val isFriend = !verifiedMirrly && (
                        eng.isMirrlyFriend || isMirrlyFriendPackage(eng.packageHint, eng.name)
                        )
                    eng.copy(
                        sha256 = eng.sha256.ifBlank { insp.sha256 },
                        detectedFamily = eng.detectedFamily.ifBlank { insp.detectedFamily },
                        originAuthor = insp.originAuthor,
                        originProject = insp.originProject,
                        originVersion = insp.originVersion,
                        compilerInfo = insp.compilerInfo,
                        upstreamHeritage = insp.upstreamHeritage,
                        lineageSignature = insp.lineageSignature,
                        originEvidence = insp.originEvidence,
                        isMirrlyAppVerified = verifiedMirrly,
                        isMirrlyFriend = isFriend,
                        allSettingsExports = insp.allSettingsExports,
                        supportsSettingsJson = insp.supportsSettingsJson,
                        supportsAutopilot = insp.supportsAutopilot,
                        settingsExportsScanned = true
                    )
                } else eng
            } else eng
        }
        if (dirty) {
            saveUserEngines(updated)
        }
        return updated
    }

    fun exportStagedApkToDownloads(
        staged: StagedApkResult,
        selectedArchiveEntries: Set<String>
    ): ExportOutcome {
        val targets = staged.entries
            .filter { selectedArchiveEntries.isEmpty() || it.archiveEntry in selectedArchiveEntries }
            .map { File(it.outputPath) }
        return EngineExportHelper.exportFilesToDownloads(context, staged.sourceLabel, targets)
    }

    fun exportEngineToDownloads(engine: EngineProfile): ExportOutcome {
        if (engine.filePath.isBlank()) {
            return ExportOutcome(
                ok = false,
                folderDisplayPath = "Download/MirrlyBench/",
                error = "У профиля attach нет файла бинарника"
            )
        }
        val file = File(engine.filePath)
        val sub = when {
            engine.packageHint.isNotBlank() -> engine.name.substringBefore(" · ").ifBlank { engine.packageHint }
            engine.originProject.isNotBlank() -> engine.originProject
            else -> "Library"
        }
        return EngineExportHelper.exportFilesToDownloads(context, sub, listOf(file))
    }

    fun auditDuplicatesAndOrigins(): LineageAuditResult {
        val saved = backfillMissingProvenance()
        val occurrences = mutableListOf<EngineOccurrence>()
        for (eng in saved) {
            if (eng.type == EngineType.ATTACH || eng.filePath.isBlank()) continue
            val f = File(eng.filePath)
            if (!f.exists()) continue
            val insp = if (eng.sha256.isBlank() || eng.lineageSignature.isBlank()) {
                runCatching {
                    BenchmarkJsonParser.parseInspection(NativeBenchBridge.inspectBinary(eng.filePath))
                }.getOrNull()
            } else null
            val isMirrly = eng.isMirrlyAppVerified || eng.type == EngineType.BUILTIN
            val isFriend = eng.isMirrlyFriend || (!isMirrly && isMirrlyFriendPackage(eng.packageHint, eng.name))
            occurrences += EngineOccurrence(
                sourceLabel = eng.name,
                packageName = eng.packageHint,
                isMirrlyDev = isMirrly,
                isMirrlyFriend = isFriend,
                libraryName = f.name,
                sha256 = eng.sha256.ifBlank { insp?.sha256 ?: "" },
                sizeBytes = eng.sizeBytes,
                originAuthor = eng.originAuthor.ifBlank { insp?.originAuthor ?: "" },
                originProject = eng.originProject.ifBlank { insp?.originProject ?: "" },
                originVersion = eng.originVersion.ifBlank { insp?.originVersion ?: "" },
                compilerInfo = eng.compilerInfo.ifBlank { insp?.compilerInfo ?: "" },
                upstreamHeritage = eng.upstreamHeritage.ifBlank { insp?.upstreamHeritage ?: "" },
                lineageSignature = eng.lineageSignature.ifBlank { insp?.lineageSignature ?: "" },
                fromSavedEngines = true
            )
        }

        val candidates = scanInstalledApps().filter { it.likelyProxy || it.isMirrlyDev || it.isMirrlyFriend }
        val auditTempRoot = File(context.cacheDir, "audit_${UUID.randomUUID().toString().take(8)}").apply { mkdirs() }
        try {
            for (app in candidates) {
                val pkgStage = File(auditTempRoot, app.packageName.replace(Regex("[^A-Za-z0-9._-]"), "_"))
                val seenPerPkg = HashSet<String>()
                for ((idx, apkPath) in app.apkPaths.withIndex()) {
                    val partDir = File(pkgStage, "p$idx")
                    val raw = runCatching {
                        NativeBenchBridge.extractEnginesFromApk(apkPath, partDir.absolutePath, "arm64-v8a")
                    }.getOrNull() ?: continue
                    val (ok, payload) = runCatching { BenchmarkJsonParser.parseApkExtraction(raw) }.getOrNull() ?: continue
                    if (!ok) continue
                    for (entry in payload.second) {
                        val insp = entry.inspection
                        val libName = entry.archiveEntry.substringAfterLast('/')
                        val dedupeKey = insp.sha256.ifBlank { libName }
                        if (seenPerPkg.add(dedupeKey)) {
                            occurrences += EngineOccurrence(
                                sourceLabel = app.appLabel.ifBlank { app.packageName },
                                packageName = app.packageName,
                                isMirrlyDev = app.isMirrlyDev,
                                isMirrlyFriend = app.isMirrlyFriend,
                                libraryName = libName,
                                sha256 = insp.sha256,
                                sizeBytes = insp.sizeBytes,
                                originAuthor = insp.originAuthor,
                                originProject = insp.originProject,
                                originVersion = insp.originVersion,
                                compilerInfo = insp.compilerInfo,
                                upstreamHeritage = insp.upstreamHeritage,
                                lineageSignature = insp.lineageSignature,
                                fromSavedEngines = false
                            )
                        }
                    }
                }
                pkgStage.deleteRecursively()
            }
        } finally {
            auditTempRoot.deleteRecursively()
        }

        return buildLineageAudit(candidates.size, occurrences)
    }

    companion object {
        const val MIRRLY_RELEASE_CERT_SHA256 =
            "00:32:69:CB:70:12:DF:37:61:E7:D3:92:79:5C:C3:55:02:43:39:A4:B2:1B:3F:B5:75:A4:C9:2B:CC:DD:25:16"

        private val MIRRLY_FRIEND_PACKAGE_PREFIXES = setOf(
            "io.github.fershani.byebyedpi.plus"
        )

        fun isMirrlyFriendPackage(packageName: String, appLabel: String = ""): Boolean {
            val pkg = packageName.trim().lowercase()
            val lbl = appLabel.trim().lowercase()
            if (pkg.isNotEmpty() && MIRRLY_FRIEND_PACKAGE_PREFIXES.any { pkg == it || pkg.startsWith("$it.") }) {
                return true
            }
            if (pkg.startsWith("io.github.fershani.byebyedpi") &&
                (lbl.contains("byebyedpi+") || lbl.contains("byebyedpi plus"))
            ) {
                return true
            }
            return false
        }

        fun buildLineageAudit(
            scannedAppsCount: Int,
            occurrences: List<EngineOccurrence>
        ): LineageAuditResult {
            val exactClusters = occurrences
                .filter { it.sha256.isNotBlank() }
                .groupBy { it.sha256.lowercase() }
                .mapNotNull { (sha, list) ->
                    val distinctSources = list.distinctBy {
                        if (it.packageName.isNotBlank()) "pkg:${it.packageName}" else "saved:${it.sourceLabel}:${it.libraryName}"
                    }
                    if (distinctSources.size < 2) return@mapNotNull null
                    val lead = distinctSources.firstOrNull { it.originAuthor.isNotBlank() } ?: distinctSources.first()
                    val title = if (lead.originProject.isNotBlank()) {
                        "${lead.originProject} (${lead.libraryName})"
                    } else {
                        lead.libraryName
                    }
                    DuplicateCluster(
                        kind = "exact",
                        matchKey = sha,
                        title = title,
                        originAuthor = lead.originAuthor,
                        originProject = lead.originProject,
                        upstreamHeritage = lead.upstreamHeritage,
                        occurrences = distinctSources
                    )
                }
                .sortedByDescending { it.occurrences.size }

            val sharedClusters = occurrences
                .filter { it.lineageSignature.isNotBlank() }
                .groupBy { it.lineageSignature }
                .mapNotNull { (sig, list) ->
                    val distinctSources = list.distinctBy {
                        if (it.packageName.isNotBlank()) "pkg:${it.packageName}:${it.sha256}" else "saved:${it.sourceLabel}:${it.sha256}"
                    }
                    val uniqueHashes = distinctSources.map { it.sha256.lowercase() }.filter { it.isNotBlank() }.toSet()
                    if (distinctSources.size < 2 || uniqueHashes.size < 2) return@mapNotNull null
                    val lead = distinctSources.firstOrNull { it.originAuthor.isNotBlank() } ?: distinctSources.first()
                    val title = buildString {
                        if (lead.originAuthor.isNotBlank()) append(lead.originAuthor).append(" · ")
                        append(lead.originProject.ifBlank { lead.libraryName })
                    }
                    DuplicateCluster(
                        kind = "lineage",
                        matchKey = sig,
                        title = title,
                        originAuthor = lead.originAuthor,
                        originProject = lead.originProject,
                        upstreamHeritage = lead.upstreamHeritage,
                        occurrences = distinctSources
                    )
                }
                .sortedByDescending { it.occurrences.size }

            val mirrlyApps = occurrences
                .filter { it.isMirrlyDev && !it.fromSavedEngines && it.packageName.isNotBlank() }
                .distinctBy { it.packageName }
                .map { "${it.sourceLabel} (${it.packageName})" }

            val mirrlyFriendApps = occurrences
                .filter { occ ->
                    !occ.fromSavedEngines && !occ.isMirrlyDev && occ.packageName.isNotBlank() &&
                        (occ.isMirrlyFriend || isMirrlyFriendPackage(occ.packageName, occ.sourceLabel))
                }
                .distinctBy { it.packageName }
                .map { "${it.sourceLabel} (${it.packageName})" }

            val foreignApps = occurrences
                .filter { occ ->
                    val isFriend = occ.isMirrlyFriend || isMirrlyFriendPackage(occ.packageName, occ.sourceLabel)
                    !occ.fromSavedEngines && !occ.isMirrlyDev && !isFriend && occ.originAuthor.isNotBlank() && (
                        occ.originAuthor == "MirrlyDev" || (
                            !occ.sourceLabel.contains(occ.originAuthor, ignoreCase = true) &&
                                !occ.libraryName.contains(occ.originAuthor, ignoreCase = true) &&
                                occ.originAuthor !in setOf("XTLS", "SagerNet", "MetaCubeX", "WireGuard")
                            )
                        )
                }
                .distinctBy { "${it.packageName}:${it.sha256}" }

            val summary = "Приложений: $scannedAppsCount · бинарников: ${occurrences.size} · " +
                "совпадений SHA-256: ${exactClusters.size} · общих форков: ${sharedClusters.size}"

            return LineageAuditResult(
                scannedAppsCount = scannedAppsCount,
                scannedBinariesCount = occurrences.size,
                exactDuplicateClusters = exactClusters,
                sharedCoreClusters = sharedClusters,
                mirrlyDevPackages = mirrlyApps,
                mirrlyFriendPackages = mirrlyFriendApps,
                foreignOriginApps = foreignApps,
                statusSummary = summary
            )
        }

        val CLI_PRESETS = listOf(
            "tg-ws-proxy-rs" to "{path} --host {host} --port {port} --secret {raw_secret} -q",
            "tg-ws-proxy-rs (ee)" to "{path} --host {host} --port {port} --secret {raw_secret} --listen-faketls-domain google.com -q",
            "d0mhate Go MTProto" to "{path} -mode mtproto -host {host} -port {port} -secret {raw_secret}",
            "d0mhate Go SOCKS5" to "{path} -mode socks5 -host {host} -port {port}",
            "mtg (Go)" to "{path} simple-run {host}:{port} {secret}",
            "telemt (Rust)" to "{path} --listen {host}:{port} --secret {secret}"
        )
    }
}
