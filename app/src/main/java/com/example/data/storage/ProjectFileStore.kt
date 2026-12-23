package com.example.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class StorageStats(
    val projectsBytes: Long,
    val cacheBytes: Long,
    val exportsCacheBytes: Long,
    val totalFilesCount: Int
)

class ProjectFileStore(private val context: Context) {
    val projectsRoot: File
        get() = File(context.filesDir, "projects").apply { mkdirs() }

    val exportsCacheRoot: File
        get() = File(context.cacheDir, "exports").apply { mkdirs() }

    val backupsRoot: File
        get() = File(context.filesDir, "backups").apply { mkdirs() }

    fun projectDir(projectId: String): File = File(projectsRoot, projectId).apply { mkdirs() }

    fun newLayerPath(projectId: String, layerId: String = UUID.randomUUID().toString()): String {
        val dir = File(projectDir(projectId), "layers").apply { mkdirs() }
        return File(dir, "$layerId.png").absolutePath
    }

    fun frameThumbPath(projectId: String, frameId: String): String {
        val dir = File(projectDir(projectId), "thumbs").apply { mkdirs() }
        return File(dir, "$frameId.png").absolutePath
    }

    fun projectAudioPath(projectId: String, extension: String = "m4a"): String {
        val dir = File(projectDir(projectId), "audio").apply { mkdirs() }
        return File(dir, "track.$extension").absolutePath
    }

    fun newChatAttachmentPath(extension: String = "png"): String {
        val dir = File(context.filesDir, "chat_attachments").apply { mkdirs() }
        return File(dir, "att_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.$extension").absolutePath
    }

    fun createTransparentBitmapFile(path: String, width: Int, height: Int): String {
        val file = File(path).apply { parentFile?.mkdirs() }
        val bmp = Bitmap.createBitmap(width.coerceAtLeast(16), height.coerceAtLeast(16), Bitmap.Config.ARGB_8888)
        saveBitmapAtomic(bmp, file.absolutePath, Bitmap.CompressFormat.PNG, 100)
        bmp.recycle()
        return file.absolutePath
    }

    fun saveBitmapAtomic(
        bitmap: Bitmap,
        path: String,
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.PNG,
        quality: Int = 95
    ) {
        val target = File(path).apply { parentFile?.mkdirs() }
        val tmp = File(target.parentFile, "${target.name}.tmp")
        FileOutputStream(tmp).use { out ->
            bitmap.compress(format, quality, out)
            out.flush()
        }
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    fun loadBitmap(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply {
            inMutable = true
            inPreferredConfig = Bitmap.Config.ARGB_8888
        })
    }

    fun copyLayerFile(sourcePath: String, targetProjectId: String, newLayerId: String): String {
        val dest = newLayerPath(targetProjectId, newLayerId)
        val src = File(sourcePath)
        if (src.exists()) {
            src.copyTo(File(dest), overwrite = true)
        }
        return dest
    }

    fun deleteProjectFiles(projectId: String) {
        File(projectsRoot, projectId).deleteRecursively()
    }

    suspend fun copyUriToFile(uri: Uri, targetPath: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val dest = File(targetPath).apply { parentFile?.mkdirs() }
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext false
            true
        }.getOrDefault(false)
    }

    suspend fun probeWriteCapability(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val probe = File(projectsRoot, ".probe_${System.currentTimeMillis()}")
            probe.writeText("ok")
            val valid = probe.readText() == "ok"
            probe.delete()
            valid
        }.getOrDefault(false)
    }

    suspend fun calculateStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        var fileCount = 0
        fun dirSize(dir: File): Long {
            if (!dir.exists()) return 0L
            return dir.walkTopDown().filter { it.isFile }.sumOf {
                fileCount++
                it.length()
            }
        }
        val projectsSize = dirSize(projectsRoot)
        val exportsSize = dirSize(exportsCacheRoot)
        val cacheSize = dirSize(context.cacheDir)
        StorageStats(
            projectsBytes = projectsSize,
            cacheBytes = cacheSize,
            exportsCacheBytes = exportsSize,
            totalFilesCount = fileCount
        )
    }

    suspend fun clearTempCache(): Long = withContext(Dispatchers.IO) {
        val before = exportsCacheRoot.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        exportsCacheRoot.deleteRecursively()
        exportsCacheRoot.mkdirs()
        before
    }

    suspend fun exportProjectArchive(projectId: String, manifestJson: String, fileName: String): File =
        withContext(Dispatchers.IO) {
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40).ifBlank { "project" }
            val outFile = File(backupsRoot, "${safeName}_${System.currentTimeMillis()}.fcai")
            val projDir = projectDir(projectId)
            ZipOutputStream(FileOutputStream(outFile)).use { zos ->
                zos.putNextEntry(ZipEntry("manifest.json"))
                zos.write(manifestJson.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
                projDir.walkTopDown().filter { it.isFile }.forEach { file ->
                    val rel = file.relativeTo(projDir).path.replace("\\", "/")
                    zos.putNextEntry(ZipEntry("assets/$rel"))
                    file.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
            outFile
        }

    suspend fun readArchiveManifestAndExtract(uri: Uri, targetProjectId: String): String? =
        withContext(Dispatchers.IO) {
            var manifest: String? = null
            val destDir = projectDir(targetProjectId)
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    ZipInputStream(stream).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            val name = entry.name
                            // Guard against zip slip path traversal
                            if (!name.contains("..")) {
                                if (name == "manifest.json") {
                                    manifest = zis.readBytes().toString(Charsets.UTF_8)
                                } else if (name.startsWith("assets/") && !entry.isDirectory) {
                                    val rel = name.removePrefix("assets/")
                                    val outFile = File(destDir, rel)
                                    if (outFile.canonicalPath.startsWith(destDir.canonicalPath + File.separator)) {
                                        outFile.parentFile?.mkdirs()
                                        FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                                    }
                                }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                }
            }
            manifest
        }
}
