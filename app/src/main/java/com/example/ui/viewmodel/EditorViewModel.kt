package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.FrameEntity
import com.example.data.model.LayerEntity
import com.example.data.model.ProjectEntity
import com.example.data.prefs.AppPreferences
import com.example.di.AppContainer
import com.example.engine.BrushStyle
import com.example.engine.DrawingEngine
import com.example.engine.EditorTool
import com.example.engine.ExportResult
import com.example.engine.GifEncoder
import com.example.engine.Mp4Encoder
import com.example.engine.ShapeKind
import com.example.engine.SyncedAudioPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.ArrayDeque

data class ExportUiState(
    val isExporting: Boolean = false,
    val progress: Float = 0f,
    val statusText: String = "",
    val result: ExportResult? = null,
    val error: String? = null
)

data class EditorUiState(
    val project: ProjectEntity? = null,
    val frames: List<FrameEntity> = emptyList(),
    val activeFrameIndex: Int = 0,
    val layers: List<LayerEntity> = emptyList(),
    val activeLayerId: String? = null,
    val layerBitmaps: Map<String, Bitmap> = emptyMap(),
    val onionPrevBitmap: Bitmap? = null,
    val onionNextBitmap: Bitmap? = null,
    val activeTool: EditorTool = EditorTool.BRUSH,
    val brushStyle: BrushStyle = BrushStyle.PEN,
    val shapeKind: ShapeKind = ShapeKind.OVAL,
    val shapeFilled: Boolean = false,
    val brushColorArgb: Int = Color.parseColor("#111827"),
    val recentColors: List<Int> = listOf(
        Color.parseColor("#111827"),
        Color.parseColor("#22D3EE"),
        Color.parseColor("#3B82F6"),
        Color.parseColor("#8B5CF6"),
        Color.parseColor("#F43F5E"),
        Color.parseColor("#10B981"),
        Color.parseColor("#F59E0B"),
        Color.WHITE
    ),
    val brushSize: Float = 10f,
    val brushOpacity: Float = 1f,
    val onionSkinEnabled: Boolean = true,
    val onionOpacity: Float = 0.32f,
    val showGrid: Boolean = false,
    val isPlaying: Boolean = false,
    val loopPlayback: Boolean = true,
    val timelineExpanded: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val bitmapRevision: Int = 0,
    val toastMessage: String? = null,
    val isLoading: Boolean = true,
    val exportState: ExportUiState = ExportUiState()
) {
    val activeFrame: FrameEntity? get() = frames.getOrNull(activeFrameIndex)
    val activeLayer: LayerEntity? get() = layers.find { it.id == activeLayerId } ?: layers.lastOrNull()
    val waveformPeaks: List<Float>
        get() = project?.waveformPeaksCsv
            ?.split(",")
            ?.mapNotNull { it.toFloatOrNull() }
            ?: emptyList()
}

class EditorViewModel(
    private val container: AppContainer,
    private val projectId: String
) : ViewModel() {
    private val repo = container.projectRepository
    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<Bitmap>()
    private val redoStack = ArrayDeque<Bitmap>()
    private val maxHistory = 14
    private var autosaveEnabled = true
    private var playbackJob: Job? = null
    private var exportJob: Job? = null
    private val audioPlayer = SyncedAudioPlayer()

    init {
        loadEditor()
    }

    private fun loadEditor() {
        viewModelScope.launch {
            val prefs: AppPreferences = container.preferencesStore.preferences.first()
            autosaveEnabled = prefs.autosaveEnabled
            val project = repo.getProject(projectId)
            val frames = if (project != null) repo.getFrames(projectId) else emptyList()
            val brushStyle = runCatching { BrushStyle.valueOf(prefs.defaultBrushType) }.getOrDefault(BrushStyle.PEN)
            _uiState.value = _uiState.value.copy(
                project = project,
                frames = frames,
                activeFrameIndex = 0,
                brushStyle = brushStyle,
                brushSize = prefs.defaultBrushSize,
                brushOpacity = prefs.defaultBrushOpacity,
                onionOpacity = prefs.defaultOnionOpacity,
                showGrid = prefs.showGridByDefault,
                isLoading = false
            )
            if (project != null && frames.isNotEmpty()) {
                loadFrameAssets(0)
            }
        }
    }

    private suspend fun loadFrameAssets(index: Int) {
        val state = _uiState.value
        val project = state.project ?: return
        val safeIdx = index.coerceIn(0, (state.frames.size - 1).coerceAtLeast(0))
        val frame = state.frames.getOrNull(safeIdx) ?: return

        val layers = repo.getLayersForFrame(frame.id)
        val loaded = withContext(Dispatchers.IO) {
            val map = LinkedHashMap<String, Bitmap>()
            layers.forEach { layer ->
                val bmp = container.fileStore.loadBitmap(layer.bitmapPath)
                    ?: Bitmap.createBitmap(project.width, project.height, Bitmap.Config.ARGB_8888)
                map[layer.id] = bmp
            }
            val prevBmp = if (safeIdx > 0) compositeQuick(project, state.frames[safeIdx - 1].id) else null
            val nextBmp = if (safeIdx < state.frames.lastIndex) compositeQuick(project, state.frames[safeIdx + 1].id) else null
            Triple(map, prevBmp, nextBmp)
        }

        clearHistory()
        val chosenLayerId = state.activeLayerId?.takeIf { id -> layers.any { it.id == id } }
            ?: layers.lastOrNull()?.id

        val oldPrev = _uiState.value.onionPrevBitmap
        val oldNext = _uiState.value.onionNextBitmap
        _uiState.value = _uiState.value.copy(
            activeFrameIndex = safeIdx,
            layers = layers,
            activeLayerId = chosenLayerId,
            layerBitmaps = loaded.first,
            onionPrevBitmap = loaded.second,
            onionNextBitmap = loaded.third,
            bitmapRevision = _uiState.value.bitmapRevision + 1
        )
        if (oldPrev != null && oldPrev !== loaded.second && !oldPrev.isRecycled) oldPrev.recycle()
        if (oldNext != null && oldNext !== loaded.third && !oldNext.isRecycled) oldNext.recycle()
    }

    private suspend fun compositeQuick(project: ProjectEntity, frameId: String): Bitmap? {
        val visible = repo.getLayersForFrame(frameId).filter { it.isVisible }
        if (visible.isEmpty()) return null
        val bitmaps = visible.mapNotNull { l -> container.fileStore.loadBitmap(l.bitmapPath)?.let { it to l.opacity } }
        if (bitmaps.isEmpty()) return null
        val comp = DrawingEngine.compositeFrame(
            width = project.width,
            height = project.height,
            backgroundColorArgb = Color.TRANSPARENT,
            transparentBg = true,
            layerBitmaps = bitmaps
        )
        bitmaps.forEach { it.first.recycle() }
        return comp
    }

    private fun clearHistory() {
        undoStack.forEach { if (!it.isRecycled) it.recycle() }
        redoStack.forEach { if (!it.isRecycled) it.recycle() }
        undoStack.clear()
        redoStack.clear()
        _uiState.value = _uiState.value.copy(canUndo = false, canRedo = false)
    }

    fun pushUndoSnapshot() {
        val state = _uiState.value
        val activeId = state.activeLayer?.id ?: return
        val current = state.layerBitmaps[activeId] ?: return
        val copy = current.copy(Bitmap.Config.ARGB_8888, true) ?: return
        undoStack.addLast(copy)
        while (undoStack.size > maxHistory) {
            undoStack.removeFirst().recycle()
        }
        redoStack.forEach { if (!it.isRecycled) it.recycle() }
        redoStack.clear()
        _uiState.value = state.copy(canUndo = true, canRedo = false)
    }

    fun notifyCanvasMutated(persistNow: Boolean = autosaveEnabled) {
        val state = _uiState.value
        _uiState.value = state.copy(bitmapRevision = state.bitmapRevision + 1)
        if (persistNow) {
            saveActiveLayer()
        }
    }

    fun undo() {
        val state = _uiState.value
        val layer = state.activeLayer ?: return
        val current = state.layerBitmaps[layer.id] ?: return
        if (undoStack.isEmpty()) return
        val prev = undoStack.removeLast()
        redoStack.addLast(current.copy(Bitmap.Config.ARGB_8888, true))
        val updatedMap = state.layerBitmaps.toMutableMap().apply { put(layer.id, prev) }
        _uiState.value = state.copy(
            layerBitmaps = updatedMap,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            bitmapRevision = state.bitmapRevision + 1
        )
        saveActiveLayer()
    }

    fun redo() {
        val state = _uiState.value
        val layer = state.activeLayer ?: return
        val current = state.layerBitmaps[layer.id] ?: return
        if (redoStack.isEmpty()) return
        val next = redoStack.removeLast()
        undoStack.addLast(current.copy(Bitmap.Config.ARGB_8888, true))
        val updatedMap = state.layerBitmaps.toMutableMap().apply { put(layer.id, next) }
        _uiState.value = state.copy(
            layerBitmaps = updatedMap,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            bitmapRevision = state.bitmapRevision + 1
        )
        saveActiveLayer()
    }

    fun saveActiveLayer(showToast: Boolean = false) {
        val state = _uiState.value
        val project = state.project ?: return
        val frame = state.activeFrame ?: return
        val layer = state.activeLayer ?: return
        val bmp = state.layerBitmaps[layer.id] ?: return
        viewModelScope.launch {
            val snapshot = bmp.copy(Bitmap.Config.ARGB_8888, false)
            val newThumb = repo.saveLayerBitmapAndRefreshThumb(project, frame, layer, snapshot)
            snapshot.recycle()
            val refreshedFrames = repo.getFrames(project.id)
            val refreshedProject = repo.getProject(project.id)
            _uiState.value = _uiState.value.copy(
                project = refreshedProject ?: _uiState.value.project,
                frames = refreshedFrames.ifEmpty { _uiState.value.frames },
                toastMessage = if (showToast) "Project saved" else _uiState.value.toastMessage
            )
            // Keep unused variable acknowledged
            newThumb.isNotEmpty()
        }
    }

    fun selectTool(tool: EditorTool) { _uiState.value = _uiState.value.copy(activeTool = tool) }
    fun selectBrushStyle(style: BrushStyle) { _uiState.value = _uiState.value.copy(brushStyle = style, activeTool = EditorTool.BRUSH) }
    fun selectShapeKind(kind: ShapeKind) { _uiState.value = _uiState.value.copy(shapeKind = kind, activeTool = EditorTool.SHAPE) }
    fun setShapeFilled(filled: Boolean) { _uiState.value = _uiState.value.copy(shapeFilled = filled) }
    fun setBrushSize(size: Float) { _uiState.value = _uiState.value.copy(brushSize = size.coerceIn(1f, 80f)) }
    fun setBrushOpacity(opacity: Float) { _uiState.value = _uiState.value.copy(brushOpacity = opacity.coerceIn(0.05f, 1f)) }
    fun toggleOnionSkin() { _uiState.value = _uiState.value.copy(onionSkinEnabled = !_uiState.value.onionSkinEnabled) }
    fun setOnionOpacity(opacity: Float) { _uiState.value = _uiState.value.copy(onionOpacity = opacity.coerceIn(0.05f, 0.8f)) }
    fun toggleGrid() { _uiState.value = _uiState.value.copy(showGrid = !_uiState.value.showGrid) }
    fun toggleLoopPlayback() { _uiState.value = _uiState.value.copy(loopPlayback = !_uiState.value.loopPlayback) }
    fun toggleTimelineExpanded() { _uiState.value = _uiState.value.copy(timelineExpanded = !_uiState.value.timelineExpanded) }
    fun consumeToast() { _uiState.value = _uiState.value.copy(toastMessage = null) }

    fun setBrushColor(argb: Int) {
        val recent = (listOf(argb) + _uiState.value.recentColors).distinct().take(12)
        _uiState.value = _uiState.value.copy(brushColorArgb = argb, recentColors = recent)
    }

    fun selectFrame(index: Int) {
        if (index == _uiState.value.activeFrameIndex) return
        stopPlayback()
        viewModelScope.launch {
            persistActiveLayerSync()
            loadFrameAssets(index)
        }
    }

    private suspend fun persistActiveLayerSync() {
        val state = _uiState.value
        val project = state.project ?: return
        val frame = state.activeFrame ?: return
        val layer = state.activeLayer ?: return
        val bmp = state.layerBitmaps[layer.id] ?: return
        val snapshot = bmp.copy(Bitmap.Config.ARGB_8888, false)
        repo.saveLayerBitmapAndRefreshThumb(project, frame, layer, snapshot)
        snapshot.recycle()
    }

    fun addFrame() {
        val project = _uiState.value.project ?: return
        stopPlayback()
        viewModelScope.launch {
            persistActiveLayerSync()
            val after = _uiState.value.activeFrameIndex
            repo.addFrame(project, after)
            val updatedFrames = repo.getFrames(project.id)
            _uiState.value = _uiState.value.copy(frames = updatedFrames)
            loadFrameAssets((after + 1).coerceAtMost(updatedFrames.lastIndex))
        }
    }

    fun duplicateCurrentFrame() {
        val state = _uiState.value
        val project = state.project ?: return
        val frame = state.activeFrame ?: return
        stopPlayback()
        viewModelScope.launch {
            persistActiveLayerSync()
            repo.duplicateFrame(project, frame.id)
            val updatedFrames = repo.getFrames(project.id)
            _uiState.value = _uiState.value.copy(frames = updatedFrames, toastMessage = "Frame duplicated")
            loadFrameAssets((state.activeFrameIndex + 1).coerceAtMost(updatedFrames.lastIndex))
        }
    }

    fun deleteCurrentFrame() {
        val state = _uiState.value
        val project = state.project ?: return
        val frame = state.activeFrame ?: return
        if (state.frames.size <= 1) {
            _uiState.value = state.copy(toastMessage = "Cannot delete the only frame")
            return
        }
        stopPlayback()
        viewModelScope.launch {
            val deleted = repo.deleteFrame(project, frame.id)
            if (deleted) {
                val updatedFrames = repo.getFrames(project.id)
                _uiState.value = _uiState.value.copy(frames = updatedFrames, toastMessage = "Frame deleted")
                loadFrameAssets(state.activeFrameIndex.coerceAtMost(updatedFrames.lastIndex))
            }
        }
    }

    fun moveCurrentFrame(delta: Int) {
        val state = _uiState.value
        val project = state.project ?: return
        val frame = state.activeFrame ?: return
        val target = (state.activeFrameIndex + delta).coerceIn(0, state.frames.lastIndex)
        if (target == state.activeFrameIndex) return
        stopPlayback()
        viewModelScope.launch {
            persistActiveLayerSync()
            repo.moveFrame(project.id, frame.id, delta)
            val updatedFrames = repo.getFrames(project.id)
            _uiState.value = _uiState.value.copy(frames = updatedFrames)
            loadFrameAssets(target)
        }
    }

    fun setCurrentFrameHold(holdCount: Int) {
        val state = _uiState.value
        val project = state.project ?: return
        val frame = state.activeFrame ?: return
        viewModelScope.launch {
            repo.updateFrameHold(frame, holdCount)
            val updatedFrames = repo.getFrames(project.id)
            _uiState.value = _uiState.value.copy(frames = updatedFrames)
        }
    }

    fun updateFps(fps: Int) {
        val project = _uiState.value.project ?: return
        val safeFps = fps.coerceIn(1, 60)
        viewModelScope.launch {
            repo.updateProjectSettings(project.id, safeFps, project.backgroundColorArgb, project.transparentBg)
            _uiState.value = _uiState.value.copy(project = project.copy(fps = safeFps))
        }
    }

    fun selectLayer(layerId: String) {
        clearHistory()
        _uiState.value = _uiState.value.copy(activeLayerId = layerId)
    }

    fun addLayer() {
        val state = _uiState.value
        val project = state.project ?: return
        val frame = state.activeFrame ?: return
        viewModelScope.launch {
            persistActiveLayerSync()
            val added = repo.addLayer(project, frame.id)
            val layers = repo.getLayersForFrame(frame.id)
            val bmp = Bitmap.createBitmap(project.width, project.height, Bitmap.Config.ARGB_8888)
            val map = _uiState.value.layerBitmaps.toMutableMap().apply { put(added.id, bmp) }
            _uiState.value = _uiState.value.copy(
                layers = layers,
                activeLayerId = added.id,
                layerBitmaps = map,
                bitmapRevision = _uiState.value.bitmapRevision + 1
            )
        }
    }

    fun toggleLayerVisibility(layer: LayerEntity) {
        val project = _uiState.value.project ?: return
        val frame = _uiState.value.activeFrame ?: return
        viewModelScope.launch {
            repo.updateLayer(layer.copy(isVisible = !layer.isVisible))
            val layers = repo.getLayersForFrame(frame.id)
            _uiState.value = _uiState.value.copy(layers = layers, bitmapRevision = _uiState.value.bitmapRevision + 1)
            repo.refreshFrameThumbnail(project, frame)
            _uiState.value = _uiState.value.copy(frames = repo.getFrames(project.id))
        }
    }

    fun setLayerOpacity(layer: LayerEntity, opacity: Float) {
        val frame = _uiState.value.activeFrame ?: return
        val updated = layer.copy(opacity = opacity.coerceIn(0f, 1f))
        val newList = _uiState.value.layers.map { if (it.id == layer.id) updated else it }
        _uiState.value = _uiState.value.copy(layers = newList, bitmapRevision = _uiState.value.bitmapRevision + 1)
        viewModelScope.launch { repo.updateLayer(updated) }
    }

    fun deleteLayer(layerId: String) {
        val project = _uiState.value.project ?: return
        val frame = _uiState.value.activeFrame ?: return
        viewModelScope.launch {
            val ok = repo.deleteLayer(frame.id, layerId)
            if (ok) {
                val layers = repo.getLayersForFrame(frame.id)
                val map = _uiState.value.layerBitmaps.toMutableMap().apply { remove(layerId) }
                _uiState.value = _uiState.value.copy(
                    layers = layers,
                    activeLayerId = layers.lastOrNull()?.id,
                    layerBitmaps = map,
                    bitmapRevision = _uiState.value.bitmapRevision + 1
                )
                repo.refreshFrameThumbnail(project, frame)
                _uiState.value = _uiState.value.copy(frames = repo.getFrames(project.id))
            } else {
                _uiState.value = _uiState.value.copy(toastMessage = "Keep at least one layer")
            }
        }
    }

    fun moveLayer(layerId: String, delta: Int) {
        val frame = _uiState.value.activeFrame ?: return
        viewModelScope.launch {
            repo.moveLayer(frame.id, layerId, delta)
            _uiState.value = _uiState.value.copy(
                layers = repo.getLayersForFrame(frame.id),
                bitmapRevision = _uiState.value.bitmapRevision + 1
            )
        }
    }

    fun applyTextToActiveLayer(text: String, xFraction: Float = 0.2f, yFraction: Float = 0.45f) {
        val state = _uiState.value
        val layer = state.activeLayer ?: return
        val bmp = state.layerBitmaps[layer.id] ?: return
        pushUndoSnapshot()
        val canvas = Canvas(bmp)
        DrawingEngine.drawText(
            canvas = canvas,
            text = text,
            x = bmp.width * xFraction,
            y = bmp.height * yFraction,
            colorArgb = state.brushColorArgb,
            textSize = (state.brushSize * 4.5f).coerceIn(28f, 140f),
            opacity = state.brushOpacity
        )
        notifyCanvasMutated(persistNow = true)
    }

    fun clearActiveLayer() {
        val state = _uiState.value
        val layer = state.activeLayer ?: return
        val bmp = state.layerBitmaps[layer.id] ?: return
        pushUndoSnapshot()
        bmp.eraseColor(Color.TRANSPARENT)
        notifyCanvasMutated(persistNow = true)
    }

    fun shiftActiveLayer(dx: Float, dy: Float) {
        val state = _uiState.value
        val layer = state.activeLayer ?: return
        val bmp = state.layerBitmaps[layer.id] ?: return
        val shifted = DrawingEngine.shiftBitmap(bmp, dx, dy)
        val map = state.layerBitmaps.toMutableMap().apply { put(layer.id, shifted) }
        _uiState.value = state.copy(layerBitmaps = map, bitmapRevision = state.bitmapRevision + 1)
    }

    fun importImageToActiveLayer(context: Context, uri: Uri) {
        val state = _uiState.value
        val layer = state.activeLayer ?: return
        val bmp = state.layerBitmaps[layer.id] ?: return
        viewModelScope.launch {
            val imported = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                }.getOrNull()
            } ?: run {
                _uiState.value = _uiState.value.copy(toastMessage = "Could not load selected image")
                return@launch
            }
            pushUndoSnapshot()
            val canvas = Canvas(bmp)
            val scale = minOf(bmp.width.toFloat() / imported.width, bmp.height.toFloat() / imported.height)
            val dw = (imported.width * scale).toInt()
            val dh = (imported.height * scale).toInt()
            val left = (bmp.width - dw) / 2
            val top = (bmp.height - dh) / 2
            canvas.drawBitmap(imported, null, Rect(left, top, left + dw, top + dh), null)
            imported.recycle()
            notifyCanvasMutated(persistNow = true)
            _uiState.value = _uiState.value.copy(toastMessage = "Image imported to ${layer.name}")
        }
    }

    fun attachAudio(uri: Uri, displayName: String) {
        val project = _uiState.value.project ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(toastMessage = "Analyzing audio waveform...")
            val updated = repo.attachAudioTrack(project.id, uri, displayName)
            if (updated != null) {
                _uiState.value = _uiState.value.copy(
                    project = updated,
                    toastMessage = "Audio track attached: $displayName"
                )
            } else {
                _uiState.value = _uiState.value.copy(toastMessage = "Failed to import audio")
            }
        }
    }

    fun removeAudio() {
        val project = _uiState.value.project ?: return
        stopPlayback()
        viewModelScope.launch {
            repo.removeAudioTrack(project.id)
            _uiState.value = _uiState.value.copy(
                project = repo.getProject(project.id),
                toastMessage = "Audio track removed"
            )
        }
    }

    fun togglePlayback() {
        if (_uiState.value.isPlaying) {
            stopPlayback()
        } else {
            startPlayback()
        }
    }

    private fun startPlayback() {
        val state = _uiState.value
        if (state.frames.size <= 1) {
            _uiState.value = state.copy(toastMessage = "Add another frame to preview playback")
            return
        }
        viewModelScope.launch {
            persistActiveLayerSync()
            val project = _uiState.value.project ?: return@launch
            val frames = _uiState.value.frames
            _uiState.value = _uiState.value.copy(isPlaying = true)
            audioPlayer.play(project.audioFilePath, seekMs = 0, looping = _uiState.value.loopPlayback)

            playbackJob?.cancel()
            playbackJob = viewModelScope.launch {
                var idx = _uiState.value.activeFrameIndex
                while (_uiState.value.isPlaying) {
                    val frame = frames.getOrNull(idx) ?: break
                    loadFrameAssets(idx)
                    val baseDelayMs = (1000L / project.fps.coerceIn(1, 60)).coerceAtLeast(16L)
                    delay(baseDelayMs * frame.holdCount.coerceAtLeast(1))
                    idx++
                    if (idx >= frames.size) {
                        if (_uiState.value.loopPlayback) {
                            idx = 0
                        } else {
                            stopPlayback()
                            break
                        }
                    }
                }
            }
        }
    }

    fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        audioPlayer.pause()
        if (_uiState.value.isPlaying) {
            _uiState.value = _uiState.value.copy(isPlaying = false)
        }
    }

    fun exportAnimation(context: Context, format: String, loopGif: Boolean) {
        val project = _uiState.value.project ?: return
        stopPlayback()
        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                exportState = ExportUiState(isExporting = true, progress = 0.02f, statusText = "Rendering frames...")
            )
            var renderedFrames: List<Pair<Bitmap, Int>> = emptyList()
            try {
                persistActiveLayerSync()
                renderedFrames = repo.renderCompositedFramesForExport(project, flattenBackground = true)
                val result = if (format == "MP4") {
                    Mp4Encoder.encodeToMp4(
                        context = context,
                        title = project.title,
                        frames = renderedFrames,
                        fps = project.fps,
                        audioFilePath = project.audioFilePath,
                        outputDir = container.fileStore.exportsCacheRoot
                    ) { p, msg ->
                        _uiState.value = _uiState.value.copy(
                            exportState = ExportUiState(isExporting = true, progress = p, statusText = msg)
                        )
                    }
                } else {
                    GifEncoder.encodeToGif(
                        context = context,
                        title = project.title,
                        frames = renderedFrames,
                        fps = project.fps,
                        loop = loopGif,
                        outputDir = container.fileStore.exportsCacheRoot
                    ) { p, msg ->
                        _uiState.value = _uiState.value.copy(
                            exportState = ExportUiState(isExporting = true, progress = p, statusText = msg)
                        )
                    }
                }
                repo.markExported(project.id)
                _uiState.value = _uiState.value.copy(
                    project = repo.getProject(project.id),
                    exportState = ExportUiState(isExporting = false, progress = 1f, statusText = "Export complete", result = result)
                )
            } catch (ce: CancellationException) {
                _uiState.value = _uiState.value.copy(
                    exportState = ExportUiState(isExporting = false, error = "Export canceled")
                )
                throw ce
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    exportState = ExportUiState(
                        isExporting = false,
                        error = e.localizedMessage ?: "Failed to export $format."
                    )
                )
            } finally {
                renderedFrames.forEach { if (!it.first.isRecycled) it.first.recycle() }
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        _uiState.value = _uiState.value.copy(exportState = ExportUiState())
    }

    fun resetExportState() {
        _uiState.value = _uiState.value.copy(exportState = ExportUiState())
    }

    suspend fun snapshotFrameForAi(): String? {
        val state = _uiState.value
        val project = state.project ?: return null
        val frame = state.activeFrame ?: return null
        persistActiveLayerSync()
        val preview = repo.renderSingleFramePreview(project, frame.id)
        val outPath = container.fileStore.newChatAttachmentPath("png")
        withContext(Dispatchers.IO) {
            container.fileStore.saveBitmapAtomic(preview, outPath, Bitmap.CompressFormat.PNG, 90)
        }
        preview.recycle()
        return if (File(outPath).exists()) outPath else null
    }

    override fun onCleared() {
        super.onCleared()
        stopPlayback()
        audioPlayer.stop()
        clearHistory()
        _uiState.value.layerBitmaps.values.forEach { if (!it.isRecycled) it.recycle() }
        _uiState.value.onionPrevBitmap?.let { if (!it.isRecycled) it.recycle() }
        _uiState.value.onionNextBitmap?.let { if (!it.isRecycled) it.recycle() }
    }
}
