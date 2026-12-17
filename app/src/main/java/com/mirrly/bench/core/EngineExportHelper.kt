package com.mirrly.bench.core

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

data class ExportedFileRecord(
    val fileName: String,
    val displayPath: String,
    val sizeBytes: Long,
)

data class ExportOutcome(
    val ok: Boolean,
    val folderDisplayPath: String,
    val exported: List<ExportedFileRecord> = emptyList(),
    val error: String = "",
)

object EngineExportHelper {
    fun sanitizeFolderSegment(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[^a-zA-Z0-9а-яА-ЯёЁ._ -]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim('.', ' ')
        return if (cleaned.isEmpty()) "Exported" else cleaned.take(48)
    }

    fun sanitizeFileName(raw: String): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\').trim()
        val cleaned = base.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return if (cleaned.isEmpty() || cleaned == "." || cleaned == "..") "engine.bin" else cleaned.take(96)
    }

    fun buildDownloadRelativePath(subfolder: String): String {
        val safeSub = sanitizeFolderSegment(subfolder)
        val downloadsRoot = Environment.DIRECTORY_DOWNLOADS ?: "Download"
        return "$downloadsRoot/MirrlyBench/$safeSub"
    }

    fun exportFilesToDownloads(
        context: Context,
        subfolder: String,
        files: List<File>,
    ): ExportOutcome {
        val safeSub = sanitizeFolderSegment(subfolder)
        val downloadsDirName = Environment.DIRECTORY_DOWNLOADS ?: "Download"
        val relDir = "$downloadsDirName/MirrlyBench/$safeSub"
        val validFiles = files.filter { it.exists() && it.isFile && it.length() > 0L }
        if (validFiles.isEmpty()) {
            return ExportOutcome(
                ok = false,
                folderDisplayPath = "Download/MirrlyBench/$safeSub/",
                error = "Нет доступных бинарных файлов для экспорта",
            )
        }

        val exported = ArrayList<ExportedFileRecord>(validFiles.size)
        return try {
            for (src in validFiles) {
                val fileName = sanitizeFileName(src.name)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val resolver = context.contentResolver
                    val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    val relWithSlash = "$relDir/"
                    runCatching {
                        resolver.delete(
                            collection,
                            "${MediaStore.Downloads.RELATIVE_PATH}=? AND ${MediaStore.Downloads.DISPLAY_NAME}=?",
                            arrayOf(relWithSlash, fileName),
                        )
                    }
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                        put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
                        put(MediaStore.Downloads.RELATIVE_PATH, relDir)
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val uri = resolver.insert(collection, values)
                        ?: throw IllegalStateException("MediaStore insert failed for $fileName")
                    try {
                        resolver.openOutputStream(uri)?.use { out ->
                            src.inputStream().use { input ->
                                input.copyTo(out)
                            }
                        } ?: throw IllegalStateException("Output stream failed for $fileName")
                        val doneValues = ContentValues().apply {
                            put(MediaStore.Downloads.IS_PENDING, 0)
                        }
                        resolver.update(uri, doneValues, null, null)
                    } catch (t: Throwable) {
                        runCatching { resolver.delete(uri, null, null) }
                        throw t
                    }
                    exported += ExportedFileRecord(
                        fileName = fileName,
                        displayPath = "Download/MirrlyBench/$safeSub/$fileName",
                        sizeBytes = src.length(),
                    )
                } else {
                    @Suppress("DEPRECATION")
                    val downloadsRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    val targetDir = File(File(downloadsRoot, "MirrlyBench"), safeSub)
                    targetDir.mkdirs()
                    val dst = File(targetDir, fileName)
                    src.copyTo(dst, overwrite = true)
                    exported += ExportedFileRecord(
                        fileName = fileName,
                        displayPath = "Download/MirrlyBench/$safeSub/$fileName",
                        sizeBytes = dst.length(),
                    )
                }
            }
            ExportOutcome(
                ok = true,
                folderDisplayPath = "Download/MirrlyBench/$safeSub/",
                exported = exported,
            )
        } catch (t: Throwable) {
            ExportOutcome(
                ok = false,
                folderDisplayPath = "Download/MirrlyBench/$safeSub/",
                exported = exported,
                error = BenchSanitizer.sanitizeLogLine(t.message ?: "Ошибка записи в Загрузки"),
            )
        }
    }
}
