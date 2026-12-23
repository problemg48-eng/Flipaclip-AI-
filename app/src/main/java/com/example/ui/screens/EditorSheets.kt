package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.model.LayerEntity
import com.example.engine.BrushStyle
import com.example.engine.ShapeKind
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.StudioCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.FlipaclipBrushes
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.EditorUiState
import kotlin.math.roundToInt

val EDITOR_PALETTE = listOf(
    AndroidColor.parseColor("#111827"),
    AndroidColor.parseColor("#FFFFFF"),
    AndroidColor.parseColor("#22D3EE"),
    AndroidColor.parseColor("#3B82F6"),
    AndroidColor.parseColor("#6366F1"),
    AndroidColor.parseColor("#8B5CF6"),
    AndroidColor.parseColor("#EC4899"),
    AndroidColor.parseColor("#F43F5E"),
    AndroidColor.parseColor("#F97316"),
    AndroidColor.parseColor("#F59E0B"),
    AndroidColor.parseColor("#EAB308"),
    AndroidColor.parseColor("#10B981"),
    AndroidColor.parseColor("#14B8A6"),
    AndroidColor.parseColor("#64748B"),
    AndroidColor.parseColor("#78350F")
)

@Composable
fun BrushAndColorSheetContent(
    state: EditorUiState,
    onBrushStyle: (BrushStyle) -> Unit,
    onShapeKind: (ShapeKind) -> Unit,
    onShapeFilled: (Boolean) -> Unit,
    onColor: (Int) -> Unit,
    onSize: (Float) -> Unit,
    onOpacity: (Float) -> Unit,
    onOnionOpacity: (Float) -> Unit,
    onClearLayer: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text("Brush & Color", style = MaterialTheme.typography.titleLarge)

        // Brush styles
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            BrushStyle.entries.forEach { style ->
                val selected = state.brushStyle == style
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) ElectricCyan.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surface)
                        .border(1.dp, if (selected) ElectricCyan else MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                        .clickable { onBrushStyle(style) }
                ) {
                    Text(
                        text = style.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) ElectricCyan else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Shape sub-tools
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            ShapeKind.entries.forEach { kind ->
                val active = state.shapeKind == kind
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) ElectricCyan.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface)
                        .border(1.dp, if (active) ElectricCyan else MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                        .clickable { onShapeKind(kind) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(kind.label, style = MaterialTheme.typography.labelSmall, color = if (active) ElectricCyan else TextSecondary)
                }
            }
            Spacer(Modifier.weight(1f))
            Text("Fill", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Switch(
                checked = state.shapeFilled,
                onCheckedChange = onShapeFilled,
                colors = SwitchDefaults.colors(checkedTrackColor = ElectricCyan)
            )
        }

        // Size & opacity sliders
        Column {
            Row {
                Text("Brush Size", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Spacer(Modifier.weight(1f))
                Text("${state.brushSize.roundToInt()} px", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
            }
            Slider(
                value = state.brushSize,
                onValueChange = onSize,
                valueRange = 2f..64f,
                colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
            )
            Row {
                Text("Opacity", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Spacer(Modifier.weight(1f))
                Text("${(state.brushOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
            }
            Slider(
                value = state.brushOpacity,
                onValueChange = onOpacity,
                valueRange = 0.05f..1f,
                colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
            )
            Row {
                Text("Onion Skin Opacity", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Spacer(Modifier.weight(1f))
                Text("${(state.onionOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
            }
            Slider(
                value = state.onionOpacity,
                onValueChange = onOnionOpacity,
                valueRange = 0.08f..0.75f,
                colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
            )
        }

        // Palette swatches
        Text("Color Palette", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(EDITOR_PALETTE) { argb ->
                val selected = state.brushColorArgb == argb
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            if (selected) 2.5.dp else 1.dp,
                            if (selected) ElectricCyan else MaterialTheme.colorScheme.outline,
                            CircleShape
                        )
                        .clickable { onColor(argb) }
                ) {
                    if (selected) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = "Selected color",
                            tint = if (argb == AndroidColor.WHITE) Color.Black else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onClearLayer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Clear Active Layer")
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
fun LayersSheetContent(
    layers: List<LayerEntity>,
    activeLayerId: String?,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit,
    onToggleVisibility: (LayerEntity) -> Unit,
    onOpacityChange: (LayerEntity, Float) -> Unit,
    onMove: (String, Int) -> Unit,
    onDelete: (String) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Layers (${layers.size})", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.weight(1f))
            Button(onClick = onAdd, shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Layer")
            }
        }

        // Display top-most layer first
        layers.asReversed().forEach { layer ->
            val selected = layer.id == activeLayerId
            StudioCard(
                backgroundColor = if (selected) ElectricCyan.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                borderColor = if (selected) ElectricCyan else MaterialTheme.colorScheme.outline,
                onClick = { onSelect(layer.id) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onToggleVisibility(layer) }) {
                            Icon(
                                imageVector = if (layer.isVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                contentDescription = "Toggle layer visibility",
                                tint = if (layer.isVisible) ElectricCyan else TextSecondary
                            )
                        }
                        Text(
                            text = layer.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onMove(layer.id, 1) }) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = "Move layer up", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onMove(layer.id, -1) }) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = "Move layer down", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDelete(layer.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete layer", tint = StatusError, modifier = Modifier.size(18.dp))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Opacity", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Spacer(Modifier.width(8.dp))
                        Slider(
                            value = layer.opacity,
                            onValueChange = { onOpacityChange(layer, it) },
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan),
                            modifier = Modifier.weight(1f)
                        )
                        Text("${(layer.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
fun ExportSheetContent(
    context: Context,
    state: EditorUiState,
    defaultLoopGif: Boolean,
    onExport: (format: String, loopGif: Boolean) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit
) {
    val export = state.exportState
    val project = state.project
    var loopGif by remember { mutableStateOf(defaultLoopGif) }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text("Export Animation", style = MaterialTheme.typography.titleLarge)
        if (project != null) {
            Text(
                "${project.title} • ${project.width}×${project.height} • ${state.frames.size} frames • ${project.fps} FPS",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
        }

        when {
            export.isExporting -> {
                StudioCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(export.statusText.ifBlank { "Encoding..." }, style = MaterialTheme.typography.bodyMedium)
                        LinearProgressIndicator(
                            progress = { export.progress },
                            color = ElectricCyan,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                        )
                        Text("${(export.progress * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                    }
                }
                OutlinedButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Cancel Export")
                }
            }
            export.result != null -> {
                val res = export.result
                StudioCard(
                    backgroundColor = StatusSuccess.copy(alpha = 0.12f),
                    borderColor = StatusSuccess.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusSuccess)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${res.format} exported to Gallery!", style = MaterialTheme.typography.titleSmall, color = StatusSuccess)
                            Text(
                                "${res.displayName} (${res.sizeBytes / 1024} KB)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    GradientPrimaryButton(
                        text = "Share ${res.format}",
                        leadingIcon = Icons.Filled.Share,
                        onClick = { shareExportFile(context, res.cacheFile, if (res.format == "MP4") "video/mp4" else "image/gif") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onDone,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("Done")
                    }
                }
            }
            else -> {
                if (export.error != null) {
                    StudioCard(
                        backgroundColor = StatusError.copy(alpha = 0.12f),
                        borderColor = StatusError.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(export.error, style = MaterialTheme.typography.bodySmall, color = StatusError, modifier = Modifier.padding(12.dp))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Loop Animated GIF infinitely", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(checked = loopGif, onCheckedChange = { loopGif = it }, colors = SwitchDefaults.colors(checkedTrackColor = ElectricCyan))
                }
                GradientPrimaryButton(
                    text = "Export MP4 Video (H.264 MediaCodec)",
                    onClick = { onExport("MP4", loopGif) },
                    brush = FlipaclipBrushes.PrimaryCtaGradient,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "export_mp4_button"
                )
                GradientPrimaryButton(
                    text = "Export Animated GIF (GIF89a)",
                    onClick = { onExport("GIF", loopGif) },
                    brush = FlipaclipBrushes.MyAiCtaGradient,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "export_gif_button"
                )
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

fun shareExportFile(context: Context, file: java.io.File, mimeType: String) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Export"))
    }
}

@Composable
fun AddTextToolDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Text to Layer") },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text("Text") },
                placeholder = { Text("Enter dialogue or title...") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { if (input.isNotBlank()) onConfirm(input) }, enabled = input.isNotBlank()) {
                Text("Place Text")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
