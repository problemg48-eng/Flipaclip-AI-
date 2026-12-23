package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.example.data.db.FlipaclipDatabase
import com.example.data.model.FrameEntity
import com.example.data.model.LayerEntity
import com.example.data.model.ProjectEntity
import com.example.data.model.ProjectStatus
import com.example.data.storage.ProjectFileStore
import com.example.engine.AnimationTemplate
import com.example.engine.AudioWaveformExtractor
import com.example.engine.DrawingEngine
import com.example.engine.TemplateGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

class ProjectRepository(
    context: Context,
    private val db: FlipaclipDatabase,
    val fileStore: ProjectFileStore
) {
    private val appContext = context.applicationContext
    private val projectDao = db.projectDao()
    private val frameDao = db.frameDao()
    private val layerDao = db.layerDao()

    val projects: Flow<List<ProjectEntity>> = projectDao.observeAll()

    fun observeProject(projectId: String): Flow<ProjectEntity?> = projectDao.observeById(projectId)
    fun observeFrames(projectId: String): Flow<List<FrameEntity>> = frameDao.observeByProject(projectId)
    fun observeLayers(projectId: String): Flow<List<LayerEntity>> = layerDao.observeByProject(projectId)

    suspend fun getProject(projectId: String): ProjectEntity? = projectDao.getById(projectId)
    suspend fun getFrames(projectId: String): List<FrameEntity> = frameDao.getByProject(projectId)
    suspend fun getLayersForFrame(frameId: String): List<LayerEntity> = layerDao.getByFrame(frameId)
    suspend fun getProjectCount(): Int = projectDao.count()

    suspend fun createProject(
        title: String,
        width: Int,
        height: Int,
        aspectRatioLabel: String,
        fps: Int,
        backgroundColorArgb: Long,
        transparentBg: Boolean,
        highQuality: Boolean
    ): ProjectEntity = withContext(Dispatchers.IO) {
        val projectId = UUID.randomUUID().toString()
        val frameId = UUID.randomUUID().toString()
        val layerId = UUID.randomUUID().toString()

        val layerPath = fileStore.createTransparentBitmapFile(
            fileStore.newLayerPath(projectId, layerId),
            width,
            height
        )
        val thumbPath = fileStore.frameThumbPath(projectId, frameId)
        val blankBmp = Bitmap.createBitmap(width.coerceAtLeast(16), height.coerceAtLeast(16), Bitmap.Config.ARGB_8888)
        val composited = DrawingEngine.compositeFrame(
            width = 320,
            height = (320f * height / width).roundToInt().coerceAtLeast(120),
            backgroundColorArgb = backgroundColorArgb.toInt(),
            transparentBg = transparentBg,
            layerBitmaps = listOf(blankBmp to 1f)
        )
        fileStore.saveBitmapAtomic(composited, thumbPath, Bitmap.CompressFormat.PNG, 90)
        blankBmp.recycle()
        composited.recycle()

        val project = ProjectEntity(
            id = projectId,
            title = title.trim().ifBlank { "Untitled Animation" },
            width = width.coerceIn(128, 1920),
            height = height.coerceIn(128, 1920),
            aspectRatioLabel = aspectRatioLabel,
            fps = fps.coerceIn(1, 60),
            backgroundColorArgb = backgroundColorArgb,
            transparentBg = transparentBg,
            highQuality = highQuality,
            status = ProjectStatus.DRAFT,
            thumbnailPath = thumbPath,
            frameCount = 1
        )
        projectDao.upsert(project)
        frameDao.upsert(FrameEntity(id = frameId, projectId = projectId, orderIndex = 0, holdCount = 1, thumbnailPath = thumbPath))
        layerDao.upsert(
            LayerEntity(
                id = layerId,
                frameId = frameId,
                projectId = projectId,
                name = "Layer 1",
                orderIndex = 0,
                isVisible = true,
                opacity = 1f,
                bitmapPath = layerPath
            )
        )
        project
    }

    suspend fun createFromTemplate(template: AnimationTemplate): ProjectEntity = withContext(Dispatchers.IO) {
        val projectId = UUID.randomUUID().toString()
        val renderedFrames = TemplateGenerator.renderTemplateFrames(template)
        val frameEntities = mutableListOf<FrameEntity>()
        val layerEntities = mutableListOf<LayerEntity>()
        var coverThumb: String? = null

        renderedFrames.forEachIndexed { idx, (bgBmp, fgBmp) ->
            val frameId = UUID.randomUUID().toString()
            val bgLayerId = UUID.randomUUID().toString()
            val fgLayerId = UUID.randomUUID().toString()
            val bgPath = fileStore.newLayerPath(projectId, bgLayerId)
            val fgPath = fileStore.newLayerPath(projectId, fgLayerId)
            fileStore.saveBitmapAtomic(bgBmp, bgPath, Bitmap.CompressFormat.PNG, 95)
            fileStore.saveBitmapAtomic(fgBmp, fgPath, Bitmap.CompressFormat.PNG, 95)

            val thumbPath = fileStore.frameThumbPath(projectId, frameId)
            val thumbW = 320
            val thumbH = (320f * template.height / template.width).roundToInt().coerceAtLeast(120)
            val thumb = DrawingEngine.compositeFrame(
                width = thumbW,
                height = thumbH,
                backgroundColorArgb = template.backgroundColorArgb.toInt(),
                transparentBg = false,
                layerBitmaps = listOf(bgBmp to 1f, fgBmp to 1f)
            )
            fileStore.saveBitmapAtomic(thumb, thumbPath, Bitmap.CompressFormat.PNG, 90)
            if (idx == 0) coverThumb = thumbPath
            bgBmp.recycle()
            fgBmp.recycle()
            thumb.recycle()

            frameEntities.add(FrameEntity(id = frameId, projectId = projectId, orderIndex = idx, holdCount = 1, thumbnailPath = thumbPath))
            layerEntities.add(LayerEntity(id = bgLayerId, frameId = frameId, projectId = projectId, name = "Background", orderIndex = 0, bitmapPath = bgPath))
            layerEntities.add(LayerEntity(id = fgLayerId, frameId = frameId, projectId = projectId, name = "Sketch", orderIndex = 1, bitmapPath = fgPath))
        }

        val project = ProjectEntity(
            id = projectId,
            title = template.title,
            width = template.width,
            height = template.height,
            aspectRatioLabel = template.aspectRatioLabel,
            fps = template.fps,
            backgroundColorArgb = template.backgroundColorArgb,
            transparentBg = false,
            highQuality = true,
            status = ProjectStatus.DRAFT,
            thumbnailPath = coverThumb,
            frameCount = renderedFrames.size
        )
        projectDao.upsert(project)
        frameDao.upsertAll(frameEntities)
        layerDao.upsertAll(layerEntities)
        project
    }

    suspend fun renameProject(projectId: String, newTitle: String) = withContext(Dispatchers.IO) {
        val current = projectDao.getById(projectId) ?: return@withContext
        projectDao.update(current.copy(title = newTitle.trim().ifBlank { current.title }, updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateProjectSettings(
        projectId: String,
        fps: Int,
        backgroundColorArgb: Long,
        transparentBg: Boolean
    ) = withContext(Dispatchers.IO) {
        val current = projectDao.getById(projectId) ?: return@withContext
        projectDao.update(
            current.copy(
                fps = fps.coerceIn(1, 60),
                backgroundColorArgb = backgroundColorArgb,
                transparentBg = transparentBg,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun markExported(projectId: String) = withContext(Dispatchers.IO) {
        projectDao.updateStatus(projectId, ProjectStatus.EXPORTED)
    }

    suspend fun duplicateProject(projectId: String): ProjectEntity? = withContext(Dispatchers.IO) {
        val source = projectDao.getById(projectId) ?: return@withContext null
        val newId = UUID.randomUUID().toString()
        val frames = frameDao.getByProject(projectId)
        val newFrames = mutableListOf<FrameEntity>()
        val newLayers = mutableListOf<LayerEntity>()
        var newCover: String? = null

        frames.forEach { frame ->
            val newFrameId = UUID.randomUUID().toString()
            val newThumbPath = fileStore.frameThumbPath(newId, newFrameId)
            frame.thumbnailPath?.let { src ->
                val f = File(src)
                if (f.exists()) f.copyTo(File(newThumbPath), overwrite = true)
            }
            if (newCover == null) newCover = newThumbPath
            newFrames.add(frame.copy(id = newFrameId, projectId = newId, thumbnailPath = newThumbPath))
            layerDao.getByFrame(frame.id).forEach { layer ->
                val newLayerId = UUID.randomUUID().toString()
                val copiedPath = fileStore.copyLayerFile(layer.bitmapPath, newId, newLayerId)
                newLayers.add(
                    layer.copy(
                        id = newLayerId,
                        frameId = newFrameId,
                        projectId = newId,
                        bitmapPath = copiedPath
                    )
                )
            }
        }
        val copy = source.copy(
            id = newId,
            title = "${source.title} (Copy)",
            status = ProjectStatus.DRAFT,
            thumbnailPath = newCover,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        projectDao.upsert(copy)
        frameDao.upsertAll(newFrames)
        layerDao.upsertAll(newLayers)
        copy
    }

    suspend fun deleteProject(projectId: String) = withContext(Dispatchers.IO) {
        projectDao.deleteById(projectId)
        fileStore.deleteProjectFiles(projectId)
    }

    suspend fun addFrame(project: ProjectEntity, afterIndex: Int): FrameEntity = withContext(Dispatchers.IO) {
        val frames = frameDao.getByProject(project.id).toMutableList()
        val insertAt = (afterIndex + 1).coerceIn(0, frames.size)
        val newFrameId = UUID.randomUUID().toString()
        val newLayerId = UUID.randomUUID().toString()
        val layerPath = fileStore.createTransparentBitmapFile(
            fileStore.newLayerPath(project.id, newLayerId),
            project.width,
            project.height
        )
        val thumbPath = fileStore.frameThumbPath(project.id, newFrameId)
        val blank = Bitmap.createBitmap(project.width.coerceAtLeast(16), project.height.coerceAtLeast(16), Bitmap.Config.ARGB_8888)
        val thumb = DrawingEngine.compositeFrame(
            width = 240,
            height = (240f * project.height / project.width).roundToInt().coerceAtLeast(90),
            backgroundColorArgb = project.backgroundColorArgb.toInt(),
            transparentBg = project.transparentBg,
            layerBitmaps = listOf(blank to 1f)
        )
        fileStore.saveBitmapAtomic(thumb, thumbPath, Bitmap.CompressFormat.PNG, 85)
        blank.recycle()
        thumb.recycle()

        val newFrame = FrameEntity(id = newFrameId, projectId = project.id, orderIndex = insertAt, thumbnailPath = thumbPath)
        frames.add(insertAt, newFrame)
        val reindexed = frames.mapIndexed { idx, f -> f.copy(orderIndex = idx) }
        frameDao.insert(newFrame)
        reindexed.forEach { frameDao.updateOrder(it.id, it.orderIndex) }
        layerDao.upsert(
            LayerEntity(
                id = newLayerId,
                frameId = newFrameId,
                projectId = project.id,
                name = "Layer 1",
                orderIndex = 0,
                bitmapPath = layerPath
            )
        )
        projectDao.updateSummary(project.id, reindexed.size, reindexed.firstOrNull()?.thumbnailPath)
        reindexed[insertAt]
    }

    suspend fun duplicateFrame(project: ProjectEntity, frameId: String): FrameEntity? = withContext(Dispatchers.IO) {
        val frames = frameDao.getByProject(project.id).toMutableList()
        val srcIdx = frames.indexOfFirst { it.id == frameId }
        if (srcIdx < 0) return@withContext null
        val source = frames[srcIdx]
        val newFrameId = UUID.randomUUID().toString()
        val newThumbPath = fileStore.frameThumbPath(project.id, newFrameId)
        source.thumbnailPath?.let { if (File(it).exists()) File(it).copyTo(File(newThumbPath), overwrite = true) }

        val newFrame = FrameEntity(id = newFrameId, projectId = project.id, orderIndex = srcIdx + 1, holdCount = source.holdCount, thumbnailPath = newThumbPath)
        frames.add(srcIdx + 1, newFrame)
        val reindexed = frames.mapIndexed { i, f -> f.copy(orderIndex = i) }
        frameDao.insert(newFrame)
        reindexed.forEach { frameDao.updateOrder(it.id, it.orderIndex) }

        val srcLayers = layerDao.getByFrame(frameId)
        val copiedLayers = srcLayers.map { l ->
            val newLid = UUID.randomUUID().toString()
            val newPath = fileStore.copyLayerFile(l.bitmapPath, project.id, newLid)
            l.copy(id = newLid, frameId = newFrameId, bitmapPath = newPath)
        }
        layerDao.upsertAll(copiedLayers)
        projectDao.updateSummary(project.id, reindexed.size, reindexed.firstOrNull()?.thumbnailPath)
        reindexed[srcIdx + 1]
    }

    suspend fun deleteFrame(project: ProjectEntity, frameId: String): Boolean = withContext(Dispatchers.IO) {
        val frames = frameDao.getByProject(project.id).toMutableList()
        if (frames.size <= 1) return@withContext false
        val target = frames.find { it.id == frameId } ?: return@withContext false
        layerDao.getByFrame(frameId).forEach { File(it.bitmapPath).delete() }
        target.thumbnailPath?.let { File(it).delete() }
        frameDao.deleteById(frameId)
        frames.remove(target)
        val reindexed = frames.mapIndexed { i, f -> f.copy(orderIndex = i) }
        reindexed.forEach { frameDao.updateOrder(it.id, it.orderIndex) }
        projectDao.updateSummary(project.id, reindexed.size, reindexed.firstOrNull()?.thumbnailPath)
        true
    }

    suspend fun moveFrame(projectId: String, frameId: String, delta: Int) = withContext(Dispatchers.IO) {
        val frames = frameDao.getByProject(projectId).toMutableList()
        val idx = frames.indexOfFirst { it.id == frameId }
        val target = idx + delta
        if (idx < 0 || target !in frames.indices) return@withContext
        val item = frames.removeAt(idx)
        frames.add(target, item)
        val reindexed = frames.mapIndexed { i, f -> f.copy(orderIndex = i) }
        reindexed.forEach { frameDao.updateOrder(it.id, it.orderIndex) }
        projectDao.updateSummary(projectId, reindexed.size, reindexed.firstOrNull()?.thumbnailPath)
    }

    suspend fun updateFrameHold(frame: FrameEntity, holdCount: Int) = withContext(Dispatchers.IO) {
        frameDao.updateHold(frame.id, holdCount.coerceIn(1, 12))
    }

    suspend fun addLayer(project: ProjectEntity, frameId: String): LayerEntity = withContext(Dispatchers.IO) {
        val existing = layerDao.getByFrame(frameId)
        val newId = UUID.randomUUID().toString()
        val path = fileStore.createTransparentBitmapFile(fileStore.newLayerPath(project.id, newId), project.width, project.height)
        val layer = LayerEntity(
            id = newId,
            frameId = frameId,
            projectId = project.id,
            name = "Layer ${existing.size + 1}",
            orderIndex = existing.size,
            isVisible = true,
            opacity = 1f,
            bitmapPath = path
        )
        layerDao.upsert(layer)
        layer
    }

    suspend fun updateLayer(layer: LayerEntity) = withContext(Dispatchers.IO) {
        layerDao.upsert(layer)
    }

    suspend fun deleteLayer(frameId: String, layerId: String): Boolean = withContext(Dispatchers.IO) {
        val layers = layerDao.getByFrame(frameId).toMutableList()
        if (layers.size <= 1) return@withContext false
        val target = layers.find { it.id == layerId } ?: return@withContext false
        File(target.bitmapPath).delete()
        layerDao.deleteById(layerId)
        layers.remove(target)
        layerDao.upsertAll(layers.mapIndexed { i, l -> l.copy(orderIndex = i) })
        true
    }

    suspend fun moveLayer(frameId: String, layerId: String, delta: Int) = withContext(Dispatchers.IO) {
        val layers = layerDao.getByFrame(frameId).toMutableList()
        val idx = layers.indexOfFirst { it.id == layerId }
        val target = idx + delta
        if (idx < 0 || target !in layers.indices) return@withContext
        val item = layers.removeAt(idx)
        layers.add(target, item)
        layerDao.upsertAll(layers.mapIndexed { i, l -> l.copy(orderIndex = i) })
    }

    suspend fun saveLayerBitmapAndRefreshThumb(
        project: ProjectEntity,
        frame: FrameEntity,
        layer: LayerEntity,
        bitmap: Bitmap
    ): String = withContext(Dispatchers.IO) {
        fileStore.saveBitmapAtomic(bitmap, layer.bitmapPath, Bitmap.CompressFormat.PNG, 95)
        refreshFrameThumbnail(project, frame)
    }

    suspend fun refreshFrameThumbnail(project: ProjectEntity, frame: FrameEntity): String = withContext(Dispatchers.IO) {
        val layers = layerDao.getByFrame(frame.id).filter { it.isVisible }
        val bitmaps = layers.mapNotNull { l ->
            fileStore.loadBitmap(l.bitmapPath)?.let { it to l.opacity }
        }
        val thumbW = 280
        val thumbH = (280f * project.height / project.width).roundToInt().coerceAtLeast(100)
        val thumb = DrawingEngine.compositeFrame(
            width = thumbW,
            height = thumbH,
            backgroundColorArgb = project.backgroundColorArgb.toInt(),
            transparentBg = project.transparentBg,
            layerBitmaps = bitmaps
        )
        val thumbPath = frame.thumbnailPath ?: fileStore.frameThumbPath(project.id, frame.id)
        fileStore.saveBitmapAtomic(thumb, thumbPath, Bitmap.CompressFormat.PNG, 88)
        bitmaps.forEach { it.first.recycle() }
        thumb.recycle()
        frameDao.updateThumbnail(frame.id, thumbPath)

        val frames = frameDao.getByProject(project.id)
        projectDao.updateSummary(project.id, frames.size, frames.firstOrNull()?.thumbnailPath)
        thumbPath
    }

    suspend fun attachAudioTrack(projectId: String, uri: Uri, displayName: String): ProjectEntity? =
        withContext(Dispatchers.IO) {
            val project = projectDao.getById(projectId) ?: return@withContext null
            val ext = displayName.substringAfterLast('.', "m4a").lowercase().take(5)
            val destPath = fileStore.projectAudioPath(projectId, ext)
            val copied = fileStore.copyUriToFile(uri, destPath)
            if (!copied) return@withContext null
            val analysis = AudioWaveformExtractor.analyze(destPath, targetBins = 64)
            val csv = analysis.waveformPeaks.joinToString(",") { "%.3f".format(it) }
            val updated = project.copy(
                audioFilePath = destPath,
                audioName = displayName,
                audioDurationMs = analysis.durationMs,
                waveformPeaksCsv = csv,
                updatedAt = System.currentTimeMillis()
            )
            projectDao.update(updated)
            updated
        }

    suspend fun removeAudioTrack(projectId: String) = withContext(Dispatchers.IO) {
        val project = projectDao.getById(projectId) ?: return@withContext
        project.audioFilePath?.let { File(it).delete() }
        projectDao.update(
            project.copy(
                audioFilePath = null,
                audioName = null,
                audioDurationMs = 0L,
                waveformPeaksCsv = "",
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun renderCompositedFramesForExport(
        project: ProjectEntity,
        flattenBackground: Boolean = true
    ): List<Pair<Bitmap, Int>> = withContext(Dispatchers.IO) {
        val frames = frameDao.getByProject(project.id)
        frames.map { frame ->
            val visibleLayers = layerDao.getByFrame(frame.id).filter { it.isVisible }
            val bitmaps = visibleLayers.mapNotNull { l -> fileStore.loadBitmap(l.bitmapPath)?.let { it to l.opacity } }
            val comp = DrawingEngine.compositeFrame(
                width = project.width,
                height = project.height,
                backgroundColorArgb = project.backgroundColorArgb.toInt(),
                transparentBg = project.transparentBg,
                layerBitmaps = bitmaps,
                flattenBackgroundForExport = flattenBackground
            )
            bitmaps.forEach { it.first.recycle() }
            comp to frame.holdCount
        }
    }

    suspend fun renderSingleFramePreview(project: ProjectEntity, frameId: String): Bitmap = withContext(Dispatchers.IO) {
        val layers = layerDao.getByFrame(frameId).filter { it.isVisible }
        val bitmaps = layers.mapNotNull { l -> fileStore.loadBitmap(l.bitmapPath)?.let { it to l.opacity } }
        val comp = DrawingEngine.compositeFrame(
            width = project.width.coerceAtMost(1024),
            height = (project.height.toFloat() * project.width.coerceAtMost(1024) / project.width).roundToInt().coerceAtLeast(128),
            backgroundColorArgb = project.backgroundColorArgb.toInt(),
            transparentBg = project.transparentBg,
            layerBitmaps = bitmaps,
            flattenBackgroundForExport = true
        )
        bitmaps.forEach { it.first.recycle() }
        comp
    }

    suspend fun exportBackupArchive(projectId: String): File? = withContext(Dispatchers.IO) {
        val project = projectDao.getById(projectId) ?: return@withContext null
        val frames = frameDao.getByProject(projectId)
        val json = JSONObject().apply {
            put("title", project.title)
            put("width", project.width)
            put("height", project.height)
            put("aspectRatioLabel", project.aspectRatioLabel)
            put("fps", project.fps)
            put("backgroundColorArgb", project.backgroundColorArgb)
            put("transparentBg", project.transparentBg)
            put("highQuality", project.highQuality)
            put("frames", JSONArray().apply {
                frames.forEach { f ->
                    val fObj = JSONObject().apply {
                        put("orderIndex", f.orderIndex)
                        put("holdCount", f.holdCount)
                        put("layers", JSONArray().apply {
                            layerDao.getByFrame(f.id).forEach { l ->
                                put(JSONObject().apply {
                                    put("name", l.name)
                                    put("orderIndex", l.orderIndex)
                                    put("isVisible", l.isVisible)
                                    put("opacity", l.opacity.toDouble())
                                    put("fileName", File(l.bitmapPath).name)
                                })
                            }
                        })
                    }
                    put(fObj)
                }
            })
        }
        fileStore.exportProjectArchive(projectId, json.toString(), project.title)
    }

    suspend fun importBackupArchive(uri: Uri): ProjectEntity? = withContext(Dispatchers.IO) {
        val newId = UUID.randomUUID().toString()
        val manifestText = fileStore.readArchiveManifestAndExtract(uri, newId)
        if (manifestText.isNullOrBlank()) {
            fileStore.deleteProjectFiles(newId)
            return@withContext null
        }
        runCatching {
            val root = JSONObject(manifestText)
            val width = root.optInt("width", 960).coerceIn(128, 1920)
            val height = root.optInt("height", 540).coerceIn(128, 1920)
            val bg = root.optLong("backgroundColorArgb", Color.WHITE.toLong())
            val transparent = root.optBoolean("transparentBg", false)
            val framesArr = root.getJSONArray("frames")
            val frames = mutableListOf<FrameEntity>()
            val layers = mutableListOf<LayerEntity>()
            var coverThumb: String? = null
            val layersDir = File(fileStore.projectDir(newId), "layers")

            for (i in 0 until framesArr.length()) {
                val fObj = framesArr.getJSONObject(i)
                val fId = UUID.randomUUID().toString()
                val lArr = fObj.getJSONArray("layers")
                val frameLayers = mutableListOf<LayerEntity>()
                for (j in 0 until lArr.length()) {
                    val lObj = lArr.getJSONObject(j)
                    val lId = UUID.randomUUID().toString()
                    val fileName = File(lObj.getString("fileName")).name
                    val path = File(layersDir, fileName).absolutePath
                    if (!File(path).exists()) {
                        fileStore.createTransparentBitmapFile(path, width, height)
                    }
                    frameLayers.add(
                        LayerEntity(
                            id = lId,
                            frameId = fId,
                            projectId = newId,
                            name = lObj.optString("name", "Layer ${j + 1}"),
                            orderIndex = lObj.optInt("orderIndex", j),
                            isVisible = lObj.optBoolean("isVisible", true),
                            opacity = lObj.optDouble("opacity", 1.0).toFloat(),
                            bitmapPath = path
                        )
                    )
                }
                layers.addAll(frameLayers)
                val thumbPath = fileStore.frameThumbPath(newId, fId)
                val firstBmp = frameLayers.firstOrNull { it.isVisible }?.let { fileStore.loadBitmap(it.bitmapPath) }
                if (firstBmp != null) {
                    fileStore.saveBitmapAtomic(firstBmp, thumbPath, Bitmap.CompressFormat.PNG, 85)
                    firstBmp.recycle()
                }
                if (coverThumb == null) coverThumb = thumbPath
                frames.add(
                    FrameEntity(
                        id = fId,
                        projectId = newId,
                        orderIndex = fObj.optInt("orderIndex", i),
                        holdCount = fObj.optInt("holdCount", 1),
                        thumbnailPath = thumbPath
                    )
                )
            }
            val project = ProjectEntity(
                id = newId,
                title = root.optString("title", "Imported Project"),
                width = width,
                height = height,
                aspectRatioLabel = root.optString("aspectRatioLabel", "16:9"),
                fps = root.optInt("fps", 12),
                backgroundColorArgb = bg,
                transparentBg = transparent,
                highQuality = root.optBoolean("highQuality", true),
                status = ProjectStatus.DRAFT,
                thumbnailPath = coverThumb,
                frameCount = frames.size
            )
            projectDao.upsert(project)
            frameDao.upsertAll(frames)
            layerDao.upsertAll(layers)
            project
        }.getOrElse {
            fileStore.deleteProjectFiles(newId)
            null
        }
    }
}
