package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Crop169
import androidx.compose.material.icons.filled.CropPortrait
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.prefs.AppPreferences
import com.example.engine.AnimationTemplate
import com.example.engine.DrawingEngine
import com.example.engine.TemplateGenerator
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.StudioCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.FlipaclipBrushes
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class AspectPreset(val label: String, val w: Int, val h: Int)

private val ASPECT_PRESETS = listOf(
    AspectPreset("9:16", 720, 1280),
    AspectPreset("16:9", 1280, 720),
    AspectPreset("1:1", 960, 960),
    AspectPreset("4:5", 864, 1080)
)

private val CANVAS_BG_SWATCHES = listOf(
    0xFFFFFFFFL, 0xFF0A1228L, 0xFF000000L, 0xFFFDE68AL, 0xFFDBEAFEL, 0xFFFCE7F3L, 0xFFDCFCE7L
)

@Composable
fun CreateProjectScreen(
    defaults: AppPreferences,
    isCreating: Boolean,
    onBack: () -> Unit,
    onCreate: (
        title: String,
        width: Int,
        height: Int,
        aspectLabel: String,
        fps: Int,
        bgColorArgb: Long,
        transparentBg: Boolean,
        highQuality: Boolean
    ) -> Unit,
    onOpenTemplate: (AnimationTemplate) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedPreset by remember {
        mutableStateOf(ASPECT_PRESETS.find { it.label == defaults.defaultAspectRatio } ?: ASPECT_PRESETS[1])
    }
    var customWidth by remember { mutableIntStateOf(selectedPreset.w) }
    var customHeight by remember { mutableIntStateOf(selectedPreset.h) }
    var showCustomSize by remember { mutableStateOf(false) }
    var fps by remember { mutableFloatStateOf(defaults.defaultFps.toFloat()) }
    var transparentBg by remember { mutableStateOf(false) }
    var highQuality by remember { mutableStateOf(true) }
    var bgColor by remember { mutableLongStateOf(0xFFFFFFFFL) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("create_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
            }
            Text(
                text = "New Project",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.weight(1f))
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            // Project Name
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Project Name") },
                placeholder = { Text("e.g. Cyberpunk Walk Cycle") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricCyan,
                    focusedLabelColor = ElectricCyan
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_project_name_input")
            )

            // Aspect Ratio selector matching reference
            Text("Aspect Ratio", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ASPECT_PRESETS.forEach { preset ->
                    val selected = selectedPreset.label == preset.label && !showCustomSize
                    val icon = when (preset.label) {
                        "9:16" -> Icons.Filled.PhoneAndroid
                        "16:9" -> Icons.Filled.Crop169
                        "1:1" -> Icons.Filled.CropSquare
                        else -> Icons.Filled.CropPortrait
                    }
                    StudioCard(
                        backgroundColor = if (selected) ElectricCyan.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        borderColor = if (selected) ElectricCyan else MaterialTheme.colorScheme.outline,
                        onClick = {
                            selectedPreset = preset
                            customWidth = preset.w
                            customHeight = preset.h
                            showCustomSize = false
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(82.dp)
                            .testTag("aspect_${preset.label}")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = preset.label,
                                tint = if (selected) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) ElectricCyan else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Canvas Size card (expandable custom width/height)
            StudioCard(
                onClick = { showCustomSize = !showCustomSize },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_canvas_size_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Canvas Size", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                text = if (showCustomSize) "Custom dimensions" else "Tap to customize",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Text(
                            text = "$customWidth × $customHeight",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                    }
                    if (showCustomSize) {
                        Spacer(Modifier.height(12.dp))
                        Text("Width: $customWidth px", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Slider(
                            value = customWidth.toFloat(),
                            onValueChange = { customWidth = (it / 16f).toInt() * 16 },
                            valueRange = 256f..1920f,
                            colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
                        )
                        Text("Height: $customHeight px", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Slider(
                            value = customHeight.toFloat(),
                            onValueChange = { customHeight = (it / 16f).toInt() * 16 },
                            valueRange = 256f..1920f,
                            colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
                        )
                    }
                }
            }

            // FPS Selector
            StudioCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Frame Rate", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.weight(1f))
                        Text("${fps.toInt()} FPS", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                    }
                    Slider(
                        value = fps,
                        onValueChange = { fps = it },
                        valueRange = 6f..30f,
                        steps = 23,
                        colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(8, 12, 16, 24, 30).forEach { presetFps ->
                            val active = fps.toInt() == presetFps
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) ElectricCyan.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surface)
                                    .border(1.dp, if (active) ElectricCyan else MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                                    .clickable { fps = presetFps.toFloat() }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    "$presetFps",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) ElectricCyan else TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Background color + toggles
            StudioCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Transparent BG", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(
                            checked = transparentBg,
                            onCheckedChange = { transparentBg = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = ElectricCyan)
                        )
                    }
                    if (!transparentBg) {
                        Text("Background Color", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CANVAS_BG_SWATCHES.forEach { argb ->
                                val selected = bgColor == argb
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) ElectricCyan else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape
                                        )
                                        .clickable { bgColor = argb }
                                ) {
                                    if (selected) {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = "Selected color",
                                            tint = if (argb == 0xFFFFFFFFL || argb == 0xFFFDE68AL) Color.Black else Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("High Quality Layers", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(
                            checked = highQuality,
                            onCheckedChange = { highQuality = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = ElectricCyan)
                        )
                    }
                }
            }

            // Starter templates strip
            Text("Or start from a template", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(TemplateGenerator.ALL_TEMPLATES.take(4), key = { it.id }) { tpl ->
                    TemplatePreviewCard(
                        template = tpl,
                        onClick = { onOpenTemplate(tpl) },
                        compact = true
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
        }

        // Bottom Create Button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            if (isCreating) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    CircularProgressIndicator(color = ElectricCyan)
                }
            } else {
                GradientPrimaryButton(
                    text = "Create Project",
                    onClick = {
                        val finalAspect = if (showCustomSize) "Custom" else selectedPreset.label
                        onCreate(
                            title.ifBlank { "Untitled Animation" },
                            customWidth,
                            customHeight,
                            finalAspect,
                            fps.toInt(),
                            bgColor,
                            transparentBg,
                            highQuality
                        )
                    },
                    brush = FlipaclipBrushes.PrimaryCtaGradient,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "create_confirm_button"
                )
            }
        }
    }
}

@Composable
fun TemplatesScreen(
    isCreating: Boolean,
    onBack: () -> Unit,
    onSelectTemplate: (AnimationTemplate) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("templates_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
            }
            Text("Animation Templates", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.weight(1f))
            if (isCreating) {
                CircularProgressIndicator(strokeWidth = 2.dp, color = ElectricCyan, modifier = Modifier.padding(end = 12.dp).size(22.dp))
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(TemplateGenerator.ALL_TEMPLATES, key = { it.id }) { tpl ->
                TemplatePreviewCard(
                    template = tpl,
                    onClick = { if (!isCreating) onSelectTemplate(tpl) },
                    compact = false
                )
            }
        }
    }
}

@Composable
private fun TemplatePreviewCard(
    template: AnimationTemplate,
    onClick: () -> Unit,
    compact: Boolean
) {
    var preview by remember(template.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(template.id) {
        preview = withContext(Dispatchers.IO) {
            val first = TemplateGenerator.renderTemplateFrames(template).firstOrNull()
            if (first != null) {
                val mid = DrawingEngine.compositeFrame(
                    width = 360,
                    height = (360f * template.height / template.width).toInt().coerceAtLeast(160),
                    backgroundColorArgb = template.backgroundColorArgb.toInt(),
                    transparentBg = false,
                    layerBitmaps = listOf(first.first to 1f, first.second to 1f)
                )
                first.first.recycle()
                first.second.recycle()
                mid
            } else null
        }
    }

    StudioCard(
        onClick = onClick,
        modifier = if (compact) Modifier.width(140.dp) else Modifier.fillMaxWidth()
    ) {
        if (compact) {
            Column {
                val bmp = preview
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = template.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(84.dp)
                    )
                } else {
                    Box(modifier = Modifier.fillMaxWidth().height(84.dp).background(Color(template.backgroundColorArgb)))
                }
                Text(
                    text = template.title,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.padding(8.dp)
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(12.dp)
            ) {
                val bmp = preview
                Box(
                    modifier = Modifier
                        .size(width = 112.dp, height = 74.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(template.backgroundColorArgb))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = template.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(template.title, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(template.subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${template.aspectRatioLabel} • ${template.fps} FPS • ${template.frameCount}f",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                }
            }
        }
    }
}
