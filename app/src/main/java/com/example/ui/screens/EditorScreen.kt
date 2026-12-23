package com.example.ui.screens

import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.RectF
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.outlined.AutoFixNormal
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.engine.DrawingEngine
import com.example.engine.EditorTool
import com.example.ui.components.LocalBitmapImage
import com.example.ui.components.WaveformStrip
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnionNextTint
import com.example.ui.theme.OnionPrevTint
import com.example.ui.theme.StatusError
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.EditorViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    defaultLoopGif: Boolean,
    onBack: () -> Unit,
    onAskAiWithFrame: (projectId: String, framePath: String, projectContext: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var showLayersSheet by remember { mutableStateOf(false) }
    var showBrushSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showTextDialog by remember { mutableStateOf(false) }

    var canvasScale by remember { mutableFloatStateOf(1f) }
    var canvasOffset by remember { mutableStateOf(Offset.Zero) }

    // Shape preview state while dragging
    var shapeStart by remember { mutableStateOf<Offset?>(null) }
    var shapeEnd by remember { mutableStateOf<Offset?>(null) }

    // Zero-permission Photo Picker for image import into active layer
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.importImageToActiveLayer(context, uri)
    }

    // Zero-permission SAF audio picker
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            } ?: "audio_track.m4a"
            viewModel.attachAudio(uri, name)
        }
    }

    LaunchedEffect(state.toastMessage) {
        if (state.toastMessage != null) {
            delay(2200)
            viewModel.consumeToast()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Editor Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(CharcoalSurface)
                    .border(0.5.dp, HairlineBorder)
                    .padding(horizontal = 4.dp)
            ) {
                IconButton(
                    onClick = {
                        viewModel.stopPlayback()
                        viewModel.saveActiveLayer()
                        onBack()
                    },
                    modifier = Modifier.testTag("editor_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Text(
                    text = state.project?.title ?: "Editor",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { viewModel.undo() },
                    enabled = state.canUndo,
                    modifier = Modifier.testTag("editor_undo_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Undo,
                        contentDescription = stringResource(R.string.cd_undo),
                        tint = if (state.canUndo) Color.White else TextSecondary.copy(alpha = 0.35f)
                    )
                }
                IconButton(
                    onClick = { viewModel.redo() },
                    enabled = state.canRedo,
                    modifier = Modifier.testTag("editor_redo_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Redo,
                        contentDescription = stringResource(R.string.cd_redo),
                        tint = if (state.canRedo) Color.White else TextSecondary.copy(alpha = 0.35f)
                    )
                }
                IconButton(
                    onClick = { showLayersSheet = true },
                    modifier = Modifier.testTag("editor_layers_button")
                ) {
                    Icon(Icons.Filled.Layers, contentDescription = stringResource(R.string.cd_layers), tint = ElectricCyan)
                }
                IconButton(
                    onClick = {
                        viewModel.resetExportState()
                        showExportSheet = true
                    },
                    modifier = Modifier.testTag("editor_export_button")
                ) {
                    Icon(Icons.Outlined.FileUpload, contentDescription = "Export MP4 or GIF", tint = Color.White)
                }
                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier.testTag("editor_menu_button")
                    ) {
                        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.cd_menu))
                    }
                    DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { showOverflowMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Export MP4 / GIF") },
                            leadingIcon = { Icon(Icons.Outlined.FileUpload, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                viewModel.resetExportState()
                                showExportSheet = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Ask My AI about frame") },
                            leadingIcon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ElectricCyan) },
                            onClick = {
                                showOverflowMenu = false
                                val project = state.project ?: return@DropdownMenuItem
                                scope.launch {
                                    val path = viewModel.snapshotFrameForAi()
                                    if (path != null) {
                                        val ctx = "Project: ${project.title}, ${project.width}x${project.height}, ${state.frames.size} frames at ${project.fps} FPS, frame ${state.activeFrameIndex + 1}, layers: ${state.layers.joinToString { it.name }}."
                                        onAskAiWithFrame(project.id, path, ctx)
                                    }
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Import Image to Layer") },
                            leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (state.project?.audioFilePath == null) "Add Audio Track" else "Replace Audio Track") },
                            leadingIcon = { Icon(Icons.Filled.GraphicEq, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                audioPicker.launch(arrayOf("audio/*"))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (state.showGrid) "Hide Grid" else "Show Grid") },
                            leadingIcon = { Icon(Icons.Filled.GridOn, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                viewModel.toggleGrid()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Save Project") },
                            leadingIcon = { Icon(Icons.Filled.Save, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                viewModel.saveActiveLayer(showToast = true)
                            }
                        )
                    }
                }
            }

            // Middle: Left Tool Rail + Central Canvas
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Vertical Tool Rail matching showcase
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .width(56.dp)
                        .fillMaxHeight()
                        .background(CharcoalSurface)
                        .border(0.5.dp, HairlineBorder)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp)
                ) {
                    ToolRailIcon(Icons.Filled.Brush, "Brush", state.activeTool == EditorTool.BRUSH, "tool_brush") {
                        if (state.activeTool == EditorTool.BRUSH) showBrushSheet = true else viewModel.selectTool(EditorTool.BRUSH)
                    }
                    ToolRailIcon(Icons.Outlined.AutoFixNormal, "Eraser", state.activeTool == EditorTool.ERASER, "tool_eraser") {
                        viewModel.selectTool(EditorTool.ERASER)
                    }
                    ToolRailIcon(Icons.Filled.FormatColorFill, "Fill", state.activeTool == EditorTool.FILL, "tool_fill") {
                        viewModel.selectTool(EditorTool.FILL)
                    }
                    ToolRailIcon(Icons.Filled.Category, "Shape", state.activeTool == EditorTool.SHAPE, "tool_shape") {
                        if (state.activeTool == EditorTool.SHAPE) showBrushSheet = true else viewModel.selectTool(EditorTool.SHAPE)
                    }
                    ToolRailIcon(Icons.Filled.TextFields, "Text", state.activeTool == EditorTool.TEXT, "tool_text") {
                        viewModel.selectTool(EditorTool.TEXT)
                        showTextDialog = true
                    }
                    ToolRailIcon(Icons.Filled.OpenWith, "Move Layer", state.activeTool == EditorTool.TRANSFORM, "tool_move") {
                        viewModel.selectTool(EditorTool.TRANSFORM)
                    }
                    ToolRailIcon(Icons.Filled.Colorize, "Eyedropper", state.activeTool == EditorTool.EYEDROPPER, "tool_picker") {
                        viewModel.selectTool(EditorTool.EYEDROPPER)
                    }
                    ToolRailIcon(Icons.Filled.PanTool, "Pan/Zoom", state.activeTool == EditorTool.HAND, "tool_hand") {
                        viewModel.selectTool(EditorTool.HAND)
                    }
                    Spacer(Modifier.height(6.dp))
                    // Live Color Swatch dot opening Brush & Color sheet
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(state.brushColorArgb))
                            .border(2.dp, ElectricCyan, CircleShape)
                            .clickable { showBrushSheet = true }
                            .testTag("tool_color_swatch")
                    )
                    ToolRailIcon(Icons.Outlined.FitScreen, "Reset View", false, "tool_reset_view") {
                        canvasScale = 1f
                        canvasOffset = Offset.Zero
                    }
                }

                // Drawing Canvas Viewport
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(Color(0xFF0A0F1D))
                ) {
                    val project = state.project
                    if (state.isLoading || project == null) {
                        CircularProgressIndicator(color = ElectricCyan)
                    } else {
                        val revision = state.bitmapRevision
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp)
                                .pointerInput(
                                    state.activeTool,
                                    state.activeLayerId,
                                    state.brushStyle,
                                    state.brushColorArgb,
                                    state.brushSize,
                                    state.brushOpacity,
                                    state.shapeKind,
                                    state.shapeFilled,
                                    state.activeFrameIndex,
                                    state.isPlaying
                                ) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        if (state.isPlaying) return@awaitEachGesture

                                        val activeLayer = state.activeLayer ?: return@awaitEachGesture
                                        val activeBmp = state.layerBitmaps[activeLayer.id] ?: return@awaitEachGesture
                                        val rect = computeCanvasRect(size.width.toFloat(), size.height.toFloat(), project.width, project.height, canvasScale, canvasOffset)

                                        fun screenToBmp(pos: Offset): Pair<Float, Float> {
                                            val bx = ((pos.x - rect.left) / rect.width()) * activeBmp.width
                                            val by = ((pos.y - rect.top) / rect.height()) * activeBmp.height
                                            return bx to by
                                        }

                                        val startPt = screenToBmp(down.position)
                                        var isMultiTouch = false
                                        var didMutate = false
                                        val strokePoints = mutableListOf(startPt)
                                        var lastPan = down.position

                                        when (state.activeTool) {
                                            EditorTool.FILL -> {
                                                viewModel.pushUndoSnapshot()
                                                if (DrawingEngine.floodFill(activeBmp, startPt.first.toInt(), startPt.second.toInt(), state.brushColorArgb)) {
                                                    viewModel.notifyCanvasMutated(persistNow = true)
                                                }
                                                return@awaitEachGesture
                                            }
                                            EditorTool.EYEDROPPER -> {
                                                val px = startPt.first.toInt()
                                                val py = startPt.second.toInt()
                                                if (px in 0 until activeBmp.width && py in 0 until activeBmp.height) {
                                                    val c = activeBmp.getPixel(px, py)
                                                    if (AndroidColor.alpha(c) > 20) {
                                                        viewModel.setBrushColor(c)
                                                    } else if (!project.transparentBg) {
                                                        viewModel.setBrushColor(project.backgroundColorArgb.toInt())
                                                    }
                                                    viewModel.selectTool(EditorTool.BRUSH)
                                                }
                                                return@awaitEachGesture
                                            }
                                            EditorTool.BRUSH, EditorTool.ERASER, EditorTool.TRANSFORM -> {
                                                viewModel.pushUndoSnapshot()
                                            }
                                            EditorTool.SHAPE -> {
                                                viewModel.pushUndoSnapshot()
                                                shapeStart = Offset(startPt.first, startPt.second)
                                                shapeEnd = shapeStart
                                            }
                                            else -> Unit
                                        }

                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val pressed = event.changes.filter { it.pressed }
                                            if (pressed.isEmpty()) break

                                            if (pressed.size >= 2 || state.activeTool == EditorTool.HAND) {
                                                isMultiTouch = true
                                                val zoom = event.calculateZoom()
                                                val pan = event.calculatePan()
                                                canvasScale = (canvasScale * zoom).coerceIn(0.6f, 5f)
                                                canvasOffset += pan
                                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                                                continue
                                            }

                                            if (isMultiTouch) continue
                                            val change = pressed.first()
                                            val pt = screenToBmp(change.position)

                                            when (state.activeTool) {
                                                EditorTool.BRUSH, EditorTool.ERASER -> {
                                                    val isEraser = state.activeTool == EditorTool.ERASER
                                                    val bmpCanvas = AndroidCanvas(activeBmp)
                                                    if (!isEraser && state.brushStyle == com.example.engine.BrushStyle.AIRBRUSH) {
                                                        DrawingEngine.stampAirbrush(bmpCanvas, pt.first, pt.second, state.brushColorArgb, state.brushSize * 1.4f, state.brushOpacity)
                                                    } else {
                                                        strokePoints.add(pt)
                                                        val lastTwo = if (strokePoints.size >= 2) {
                                                            listOf(strokePoints[strokePoints.size - 2], strokePoints.last())
                                                        } else strokePoints
                                                        val paint = DrawingEngine.buildStrokePaint(
                                                            colorArgb = state.brushColorArgb,
                                                            brushSize = state.brushSize,
                                                            opacity = state.brushOpacity,
                                                            brushStyle = state.brushStyle,
                                                            isEraser = isEraser
                                                        )
                                                        bmpCanvas.drawLine(lastTwo.first().first, lastTwo.first().second, lastTwo.last().first, lastTwo.last().second, paint)
                                                    }
                                                    didMutate = true
                                                    viewModel.notifyCanvasMutated(persistNow = false)
                                                    change.consume()
                                                }
                                                EditorTool.SHAPE -> {
                                                    shapeEnd = Offset(pt.first, pt.second)
                                                    change.consume()
                                                }
                                                EditorTool.TRANSFORM -> {
                                                    val cur = change.position
                                                    val dx = (cur.x - lastPan.x) / rect.width() * activeBmp.width
                                                    val dy = (cur.y - lastPan.y) / rect.height() * activeBmp.height
                                                    lastPan = cur
                                                    viewModel.shiftActiveLayer(dx, dy)
                                                    didMutate = true
                                                    change.consume()
                                                }
                                                else -> Unit
                                            }
                                        }

                                        if (state.activeTool == EditorTool.SHAPE && shapeStart != null && shapeEnd != null && !isMultiTouch) {
                                            val s = shapeStart!!
                                            val e = shapeEnd!!
                                            DrawingEngine.drawShape(
                                                canvas = AndroidCanvas(activeBmp),
                                                kind = state.shapeKind,
                                                startX = s.x,
                                                startY = s.y,
                                                endX = e.x,
                                                endY = e.y,
                                                colorArgb = state.brushColorArgb,
                                                strokeWidth = state.brushSize,
                                                opacity = state.brushOpacity,
                                                filled = state.shapeFilled
                                            )
                                            shapeStart = null
                                            shapeEnd = null
                                            viewModel.notifyCanvasMutated(persistNow = true)
                                        } else if (didMutate) {
                                            viewModel.saveActiveLayer(showToast = false)
                                        }
                                    }
                                }
                        ) {
                            // Read revision so Compose redraws on every bitmap stroke mutation
                            if (revision >= 0) {
                                val rect = computeCanvasRect(size.width, size.height, project.width, project.height, canvasScale, canvasOffset)
                                val native = drawContext.canvas.nativeCanvas

                                // Drop shadow behind canvas sheet
                                native.drawRoundRect(
                                    RectF(rect.left - 3f, rect.top - 3f, rect.right + 3f, rect.bottom + 3f),
                                    8f, 8f,
                                    AndroidPaint().apply { color = AndroidColor.argb(120, 0, 0, 0) }
                                )

                                // Background or transparency checkerboard
                                if (project.transparentBg) {
                                    drawCheckerboard(native, rect)
                                } else {
                                    native.drawRect(rect, AndroidPaint().apply { color = project.backgroundColorArgb.toInt() })
                                }

                                // Onion skin overlays (previous cyan, next purple)
                                if (state.onionSkinEnabled && !state.isPlaying) {
                                    state.onionPrevBitmap?.let { prev ->
                                        DrawingEngine.drawTintedBitmap(
                                            native, prev,
                                            AndroidColor.parseColor("#22D3EE"),
                                            state.onionOpacity, rect
                                        )
                                    }
                                    state.onionNextBitmap?.let { next ->
                                        DrawingEngine.drawTintedBitmap(
                                            native, next,
                                            AndroidColor.parseColor("#A855F7"),
                                            state.onionOpacity * 0.72f, rect
                                        )
                                    }
                                }

                                // Visible layer bitmaps in order
                                val layerPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.FILTER_BITMAP_FLAG)
                                state.layers.forEach { layer ->
                                    if (layer.isVisible) {
                                        val bmp = state.layerBitmaps[layer.id]
                                        if (bmp != null && !bmp.isRecycled) {
                                            layerPaint.alpha = (layer.opacity.coerceIn(0f, 1f) * 255f).roundToInt()
                                            native.drawBitmap(bmp, null, rect, layerPaint)
                                        }
                                    }
                                }

                                // Live shape drag preview
                                val s = shapeStart
                                val e = shapeEnd
                                if (s != null && e != null && state.activeTool == EditorTool.SHAPE) {
                                    val sx = rect.left + (s.x / project.width) * rect.width()
                                    val sy = rect.top + (s.y / project.height) * rect.height()
                                    val ex = rect.left + (e.x / project.width) * rect.width()
                                    val ey = rect.top + (e.y / project.height) * rect.height()
                                    DrawingEngine.drawShape(
                                        native, state.shapeKind, sx, sy, ex, ey,
                                        state.brushColorArgb, state.brushSize * (rect.width() / project.width),
                                        state.brushOpacity, state.shapeFilled
                                    )
                                }

                                // Optional composition grid
                                if (state.showGrid && !state.isPlaying) {
                                    val gp = AndroidPaint().apply {
                                        color = AndroidColor.argb(65, 34, 211, 238)
                                        strokeWidth = 1.2f
                                    }
                                    for (i in 1..2) {
                                        val gx = rect.left + rect.width() * i / 3f
                                        val gy = rect.top + rect.height() * i / 3f
                                        native.drawLine(gx, rect.top, gx, rect.bottom, gp)
                                        native.drawLine(rect.left, gy, rect.right, gy, gp)
                                    }
                                }

                                drawRect(
                                    color = ElectricCyan.copy(alpha = 0.5f),
                                    topLeft = Offset(rect.left, rect.top),
                                    size = Size(rect.width(), rect.height()),
                                    style = Stroke(width = 1.5f)
                                )
                            }
                        }
                    }
                    if (project != null && !state.isPlaying) {
                        val layerLabel = state.activeLayer?.name ?: "Layer 1"
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(CharcoalSurface.copy(alpha = 0.86f))
                                .border(1.dp, HairlineBorder, RoundedCornerShape(50))
                                .clickable { showLayersSheet = true }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "$layerLabel • ${(canvasScale * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                        }
                    }
                }
            }

            // Bottom Playback + Frame Strip + Expandable Timeline
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CharcoalSurface)
                    .border(0.5.dp, HairlineBorder)
                    .padding(bottom = 6.dp)
            ) {
                // Playback Control Bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 8.dp)
                ) {
                    IconButton(onClick = { viewModel.toggleOnionSkin() }, modifier = Modifier.testTag("editor_onion_toggle")) {
                        Icon(
                            Icons.Outlined.FilterNone,
                            contentDescription = stringResource(R.string.cd_onion_skin),
                            tint = if (state.onionSkinEnabled) OnionPrevTint else TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { viewModel.selectFrame((state.activeFrameIndex - 1).coerceAtLeast(0)) }) {
                            Icon(Icons.Filled.SkipPrevious, contentDescription = stringResource(R.string.cd_prev_frame))
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (state.isPlaying) NeonPurple else ElectricCyan)
                                .clickable { viewModel.togglePlayback() }
                                .testTag("editor_play_button")
                        ) {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = stringResource(if (state.isPlaying) R.string.cd_pause else R.string.cd_play),
                                tint = Color(0xFF06101B)
                            )
                        }
                        IconButton(onClick = { viewModel.selectFrame((state.activeFrameIndex + 1).coerceAtMost((state.frames.size - 1).coerceAtLeast(0))) }) {
                            Icon(Icons.Filled.SkipNext, contentDescription = stringResource(R.string.cd_next_frame))
                        }
                        Spacer(Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(ElectricCyan.copy(alpha = 0.14f))
                                .border(1.dp, ElectricCyan.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                .clickable { viewModel.toggleTimelineExpanded() }
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "${state.activeFrameIndex + 1}/${state.frames.size.coerceAtLeast(1)} • ${state.project?.fps ?: 12}f",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { viewModel.toggleLoopPlayback() }) {
                            Icon(
                                Icons.Filled.Repeat,
                                contentDescription = "Toggle loop",
                                tint = if (state.loopPlayback) ElectricCyan else TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = { viewModel.toggleTimelineExpanded() }, modifier = Modifier.testTag("editor_timeline_toggle")) {
                            Icon(
                                Icons.Filled.Timeline,
                                contentDescription = stringResource(R.string.cd_timeline),
                                tint = if (state.timelineExpanded) ElectricCyan else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Frame Thumbnails Strip
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(state.frames, key = { _, f -> f.id }) { idx, frame ->
                        val selected = idx == state.activeFrameIndex
                        Box(
                            modifier = Modifier
                                .size(width = 62.dp, height = 46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) ElectricCyan else HairlineBorder,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { viewModel.selectFrame(idx) }
                                .testTag("timeline_frame_$idx")
                        ) {
                            LocalBitmapImage(
                                path = frame.thumbnailPath,
                                contentDescription = "Frame ${idx + 1}",
                                versionKey = if (selected) state.bitmapRevision else frame.holdCount,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(topEnd = 6.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = if (frame.holdCount > 1) "${idx + 1}×${frame.holdCount}" else "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) ElectricCyan else Color.White
                                )
                            }
                        }
                    }
                    // Add Frame '+'
                    item {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(width = 48.dp, height = 46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ElectricCyan.copy(alpha = 0.14f))
                                .border(1.dp, ElectricCyan.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .clickable { viewModel.addFrame() }
                                .testTag("timeline_add_frame")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.cd_add_frame), tint = ElectricCyan)
                        }
                    }
                }

                // Audio Waveform Lane (always visible when audio attached or timeline expanded)
                val peaks = state.waveformPeaks
                if (peaks.isNotEmpty()) {
                    val progress = if (state.frames.size > 1) state.activeFrameIndex.toFloat() / state.frames.lastIndex else 0f
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .height(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(NeonPurple.copy(alpha = 0.12f))
                            .border(1.dp, NeonPurple.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp)
                    ) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = OnionNextTint, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        WaveformStrip(peaks = peaks, progressFraction = progress, modifier = Modifier.weight(1f).height(24.dp))
                        if (state.timelineExpanded) {
                            TextButton(onClick = { viewModel.removeAudio() }) {
                                Text("Remove", color = StatusError, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Expanded Timeline Controls (frame ordering, duplicate, delete, hold, FPS, audio import)
                AnimatedVisibility(visible = state.timelineExpanded) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TextButton(onClick = { viewModel.moveCurrentFrame(-1) }) { Text("◄ Move") }
                            TextButton(onClick = { viewModel.duplicateCurrentFrame() }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Dup")
                            }
                            TextButton(onClick = { viewModel.moveCurrentFrame(1) }) { Text("Move ►") }
                            TextButton(onClick = { viewModel.deleteCurrentFrame() }) {
                                Icon(Icons.Filled.Delete, contentDescription = null, tint = StatusError, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Del", color = StatusError)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("FPS: ${state.project?.fps ?: 12}", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                            Slider(
                                value = (state.project?.fps ?: 12).toFloat(),
                                onValueChange = { viewModel.updateFps(it.roundToInt()) },
                                valueRange = 1f..30f,
                                colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan),
                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                            )
                            Text("Hold: ×${state.activeFrame?.holdCount ?: 1}", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                            TextButton(onClick = {
                                val nextHold = ((state.activeFrame?.holdCount ?: 1) % 6) + 1
                                viewModel.setCurrentFrameHold(nextHold)
                            }) { Text("+1") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TextButton(onClick = { audioPicker.launch(arrayOf("audio/*")) }) {
                                Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = OnionNextTint, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Import Audio")
                            }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = {
                                viewModel.resetExportState()
                                showExportSheet = true
                            }) {
                                Icon(Icons.Outlined.FileUpload, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Export MP4/GIF", color = ElectricCyan)
                            }
                        }
                    }
                }
            }
        }

        // Transient Toast Feedback
        state.toastMessage?.let { msg ->
            Snackbar(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp, start = 20.dp, end = 20.dp)
            ) {
                Text(msg)
            }
        }
    }

    if (showBrushSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBrushSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = CharcoalSurface
        ) {
            BrushAndColorSheetContent(
                state = state,
                onBrushStyle = { viewModel.selectBrushStyle(it) },
                onShapeKind = { viewModel.selectShapeKind(it) },
                onShapeFilled = { viewModel.setShapeFilled(it) },
                onColor = { viewModel.setBrushColor(it) },
                onSize = { viewModel.setBrushSize(it) },
                onOpacity = { viewModel.setBrushOpacity(it) },
                onOnionOpacity = { viewModel.setOnionOpacity(it) },
                onClearLayer = {
                    viewModel.clearActiveLayer()
                    showBrushSheet = false
                }
            )
        }
    }

    if (showLayersSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLayersSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = CharcoalSurface
        ) {
            LayersSheetContent(
                layers = state.layers,
                activeLayerId = state.activeLayer?.id,
                onSelect = { viewModel.selectLayer(it) },
                onAdd = { viewModel.addLayer() },
                onToggleVisibility = { viewModel.toggleLayerVisibility(it) },
                onOpacityChange = { layer, op -> viewModel.setLayerOpacity(layer, op) },
                onMove = { id, d -> viewModel.moveLayer(id, d) },
                onDelete = { viewModel.deleteLayer(it) }
            )
        }
    }

    if (showExportSheet) {
        ModalBottomSheet(
            onDismissRequest = { if (!state.exportState.isExporting) showExportSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = CharcoalSurface
        ) {
            ExportSheetContent(
                context = context,
                state = state,
                defaultLoopGif = defaultLoopGif,
                onExport = { fmt, loop -> viewModel.exportAnimation(context, fmt, loop) },
                onCancel = { viewModel.cancelExport() },
                onDone = {
                    viewModel.resetExportState()
                    showExportSheet = false
                }
            )
        }
    }

    if (showTextDialog) {
        AddTextToolDialog(
            onDismiss = { showTextDialog = false },
            onConfirm = { txt ->
                viewModel.applyTextToActiveLayer(txt)
                showTextDialog = false
                viewModel.selectTool(EditorTool.BRUSH)
            }
        )
    }
}

@Composable
private fun ToolRailIcon(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) ElectricCyan.copy(alpha = 0.2f) else Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) ElectricCyan else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(21.dp)
        )
    }
}

private fun computeCanvasRect(
    viewW: Float,
    viewH: Float,
    canvasW: Int,
    canvasH: Int,
    scale: Float,
    offset: Offset
): RectF {
    val fit = min(viewW / canvasW.toFloat(), viewH / canvasH.toFloat())
    val w = canvasW * fit * scale
    val h = canvasH * fit * scale
    val left = (viewW - w) / 2f + offset.x
    val top = (viewH - h) / 2f + offset.y
    return RectF(left, top, left + w, top + h)
}

private fun drawCheckerboard(canvas: AndroidCanvas, rect: RectF) {
    val tile = 22f
    val p1 = AndroidPaint().apply { color = AndroidColor.parseColor("#FFFFFF") }
    val p2 = AndroidPaint().apply { color = AndroidColor.parseColor("#E2E8F0") }
    canvas.save()
    canvas.clipRect(rect)
    var y = rect.top
    var row = 0
    while (y < rect.bottom) {
        var x = rect.left
        var col = 0
        while (x < rect.right) {
            canvas.drawRect(x, y, x + tile, y + tile, if ((row + col) % 2 == 0) p1 else p2)
            x += tile
            col++
        }
        y += tile
        row++
    }
    canvas.restore()
}
