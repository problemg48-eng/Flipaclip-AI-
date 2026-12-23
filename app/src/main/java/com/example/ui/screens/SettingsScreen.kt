package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.MultiProviderAiClient
import com.example.data.model.AiProviderEntity
import com.example.data.model.VerificationStatus
import com.example.data.prefs.AppPreferences
import com.example.data.storage.StorageStats
import com.example.di.AppContainer
import com.example.ui.components.FlipaclipLogo
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.MyAiViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    prefs: AppPreferences,
    aiViewModel: MyAiViewModel,
    openAiProvidersInitially: Boolean = false,
    onAiProvidersOpened: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val providers by aiViewModel.providers.collectAsStateWithLifecycle()
    val aiState by aiViewModel.uiState.collectAsStateWithLifecycle()
    val savedKeyIds by aiViewModel.savedKeyIds.collectAsStateWithLifecycle()

    var storageStats by remember { mutableStateOf<StorageStats?>(null) }
    var editingProvider by remember { mutableStateOf<AiProviderEntity?>(null) }
    var showProvidersSheet by remember { mutableStateOf(openAiProvidersInitially) }
    var showAddCustomDialog by remember { mutableStateOf(false) }
    var cacheToast by remember { mutableStateOf<String?>(null) }
    var confirmClearChats by remember { mutableStateOf(false) }
    var confirmClearKeys by remember { mutableStateOf(false) }

    LaunchedEffect(openAiProvidersInitially) {
        if (openAiProvidersInitially) {
            showProvidersSheet = true
            onAiProvidersOpened()
        }
    }

    LaunchedEffect(Unit) {
        storageStats = container.fileStore.calculateStorageStats()
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)
        }

        // Branded App Identity Card matching showcase
        item {
            StudioCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp)
                ) {
                    FlipaclipLogo(size = 58.dp, cornerRadius = 15.dp, glow = true)
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Flipaclip AI", style = MaterialTheme.typography.titleLarge)
                        Text("Version 1.0.0 • Offline-first", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text("com.flipaclip.ai", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                    }
                }
            }
        }

        // AI Providers & Keystore Vault
        item {
            StudioCard(
                onClick = { showProvidersSheet = true },
                modifier = Modifier.fillMaxWidth().testTag("settings_ai_providers_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Icon(Icons.Filled.Key, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("My AI Providers & Keys", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "OpenCode API, OpenRouter, DeepSeek, Claude, Gemini, Grok, OpenAI, Custom (${savedKeyIds.size} saved)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // App Preferences
        item {
            StudioCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Palette, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("App Preferences", style = MaterialTheme.typography.titleMedium)
                    }
                    Text("Theme", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("DARK" to "Obsidian", "SYSTEM" to "System", "LIGHT" to "Light").forEach { (key, label) ->
                            val active = prefs.themeMode == key
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) ElectricCyan.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surface)
                                    .border(1.dp, if (active) ElectricCyan else HairlineBorder, RoundedCornerShape(10.dp))
                                    .clickable { scope.launch { container.preferencesStore.setThemeMode(key) } }
                            ) {
                                Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) ElectricCyan else TextSecondary)
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Auto-save strokes", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(
                            checked = prefs.autosaveEnabled,
                            onCheckedChange = { scope.launch { container.preferencesStore.setAutosaveEnabled(it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = ElectricCyan)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Haptic feedback", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(
                            checked = prefs.hapticsEnabled,
                            onCheckedChange = { scope.launch { container.preferencesStore.setHapticsEnabled(it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = ElectricCyan)
                        )
                    }
                }
            }
        }

        // Drawing Defaults
        item {
            StudioCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Brush, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Drawing Defaults", style = MaterialTheme.typography.titleMedium)
                    }
                    Row {
                        Text("Default FPS", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Spacer(Modifier.weight(1f))
                        Text("${prefs.defaultFps} FPS", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                    }
                    Slider(
                        value = prefs.defaultFps.toFloat(),
                        onValueChange = { scope.launch { container.preferencesStore.setDefaultFps(it.roundToInt()) } },
                        valueRange = 6f..30f,
                        colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
                    )
                    Row {
                        Text("Default Brush Size", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Spacer(Modifier.weight(1f))
                        Text("${prefs.defaultBrushSize.roundToInt()} px", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                    }
                    Slider(
                        value = prefs.defaultBrushSize,
                        onValueChange = { scope.launch { container.preferencesStore.setDefaultBrushSize(it) } },
                        valueRange = 2f..48f,
                        colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Show grid by default", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(
                            checked = prefs.showGridByDefault,
                            onCheckedChange = { scope.launch { container.preferencesStore.setShowGridByDefault(it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = ElectricCyan)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Loop GIF exports", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(
                            checked = prefs.exportLoopGif,
                            onCheckedChange = { scope.launch { container.preferencesStore.setExportLoopGif(it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = ElectricCyan)
                        )
                    }
                }
            }
        }

        // Storage & Backup
        item {
            StudioCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Storage, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Storage & Backup", style = MaterialTheme.typography.titleMedium)
                    }
                    val s = storageStats
                    if (s != null) {
                        Text(
                            "Projects: ${formatBytes(s.projectsBytes)} • Export Cache: ${formatBytes(s.exportsCacheBytes)} • Files: ${s.totalFilesCount}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                    cacheToast?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = StatusSuccess) }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val freed = container.fileStore.clearTempCache()
                                storageStats = container.fileStore.calculateStorageStats()
                                cacheToast = "Cleared ${formatBytes(freed)} export cache"
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Clear Export Cache")
                    }
                }
            }
        }

        // Security & Privacy
        item {
            StudioCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Security & Privacy", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("API keys encrypted with Android Keystore AES-256-GCM", style = MaterialTheme.typography.bodySmall, color = StatusSuccess)
                    }
                    Text(
                        "All projects, layers, frames, and chat history stay strictly on-device. No analytics or cloud backend required.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { confirmClearChats = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) { Text("Clear Chats") }
                        OutlinedButton(
                            onClick = { confirmClearKeys = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) { Text("Clear Keys", color = StatusError) }
                    }
                }
            }
        }

        // About
        item {
            StudioCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("About Flipaclip AI", style = MaterialTheme.typography.titleMedium)
                    }
                    Text("Native Android 2D animation studio using Kotlin, Jetpack Compose, Room, DataStore, MediaCodec H.264, LZW GIF89a, and Android Keystore.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("Built with zero Firebase dependencies and zero hardcoded keys.", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showProvidersSheet) {
        ModalBottomSheet(
            onDismissRequest = { showProvidersSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = CharcoalSurface
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("AI Providers & API Keys", style = MaterialTheme.typography.titleLarge)
                            Text("Keys never leave your device except to your chosen provider.", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        IconButton(onClick = { showAddCustomDialog = true }) {
                            Icon(Icons.Filled.Add, contentDescription = "Add custom provider", tint = ElectricCyan)
                        }
                    }
                }
                items(providers, key = { it.id }) { p ->
                    val hasKey = !p.requiresApiKey || p.id in savedKeyIds
                    val (badge, color) = when {
                        p.verificationStatus == VerificationStatus.VERIFIED -> "Verified" to StatusSuccess
                        p.verificationStatus == VerificationStatus.ERROR -> "Error" to StatusError
                        p.verificationStatus == VerificationStatus.TESTING -> "Testing" to StatusWarning
                        hasKey -> "Saved" to StatusWarning
                        else -> "No Key" to TextSecondary
                    }
                    StudioCard(
                        backgroundColor = CharcoalCard,
                        borderColor = if (p.isSelected) ElectricCyan else HairlineBorder,
                        onClick = {
                            aiViewModel.clearTestResult()
                            editingProvider = p
                        },
                        modifier = Modifier.fillMaxWidth().testTag("edit_provider_${p.id}")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(14.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.titleSmall)
                                Text(p.modelId, style = MaterialTheme.typography.labelMedium, color = ElectricCyan, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(p.subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
                            }
                            Spacer(Modifier.width(8.dp))
                            StatusPill(badge, color)
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    editingProvider?.let { provider ->
        var baseUrl by remember(provider.id) { mutableStateOf(provider.baseUrl) }
        var modelId by remember(provider.id) { mutableStateOf(provider.modelId) }
        var apiKeyInput by remember(provider.id) { mutableStateOf("") }
        var showKey by remember { mutableStateOf(false) }
        val existingMasked = remember(provider.id, savedKeyIds) { aiViewModel.maskedKey(provider.id) }
        val suggested = remember(provider.suggestedModelsCsv) {
            provider.suggestedModelsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
        }

        AlertDialog(
            onDismissRequest = { editingProvider = null },
            title = { Text(provider.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (existingMasked != null) "Stored key: $existingMasked (encrypted)" else "No API key stored yet",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (existingMasked != null) StatusSuccess else TextSecondary
                    )
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = MultiProviderAiClient.sanitizeApiKey(it) },
                        label = { Text(if (existingMasked != null) "Replace API Key" else "API Key") },
                        placeholder = { Text(if (provider.requiresApiKey) "Paste key..." else "Optional") },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { showKey = !showKey }) { Text(if (showKey) "Hide" else "Show") }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("provider_api_key_input")
                    )
                    OutlinedTextField(
                        value = modelId,
                        onValueChange = { modelId = MultiProviderAiClient.sanitizeToken(it) },
                        label = { Text("Model ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("provider_model_input")
                    )
                    if (suggested.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(suggested) { m ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (modelId == m) ElectricCyan.copy(alpha = 0.2f) else CharcoalCard)
                                        .border(1.dp, if (modelId == m) ElectricCyan else HairlineBorder, RoundedCornerShape(8.dp))
                                        .clickable { modelId = m }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(m, style = MaterialTheme.typography.labelSmall, color = if (modelId == m) ElectricCyan else TextSecondary)
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = MultiProviderAiClient.sanitizeToken(it) },
                        label = { Text("Base URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (aiState.isTestingConnection) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(strokeWidth = 2.dp, color = ElectricCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Verifying connection...", style = MaterialTheme.typography.labelSmall)
                        }
                    } else {
                        aiState.testResult?.let { res ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (res.ok) Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(res.statusMessage, style = MaterialTheme.typography.labelSmall, color = if (res.ok) StatusSuccess else StatusError)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (existingMasked != null) {
                            TextButton(onClick = {
                                aiViewModel.clearProviderKey(provider.id)
                                editingProvider = null
                            }) { Text("Clear Key", color = StatusError) }
                        }
                        if (provider.isCustom) {
                            TextButton(onClick = {
                                aiViewModel.deleteCustomProvider(provider.id)
                                editingProvider = null
                            }) {
                                Icon(Icons.Filled.Delete, contentDescription = null, tint = StatusError, modifier = Modifier.size(16.dp))
                                Text("Remove", color = StatusError)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        aiViewModel.saveProviderConfig(provider, baseUrl, modelId, apiKeyInput.ifBlank { null }, testAfter = true)
                    }) { Text("Save & Test") }
                    Button(onClick = {
                        aiViewModel.saveProviderConfig(provider, baseUrl, modelId, apiKeyInput.ifBlank { null }, testAfter = false)
                        aiViewModel.selectProvider(provider.id)
                        editingProvider = null
                    }) { Text("Save") }
                }
            },
            dismissButton = { TextButton(onClick = { editingProvider = null }) { Text("Close") } }
        )
    }

    if (showAddCustomDialog) {
        var name by remember { mutableStateOf("") }
        var baseUrl by remember { mutableStateOf("https://") }
        var modelId by remember { mutableStateOf("") }
        var apiKey by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddCustomDialog = false },
            title = { Text("Add Custom Endpoint") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = baseUrl, onValueChange = { baseUrl = MultiProviderAiClient.sanitizeToken(it) }, label = { Text("OpenAI-Compatible Base URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = modelId, onValueChange = { modelId = MultiProviderAiClient.sanitizeToken(it) }, label = { Text("Model ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = apiKey, onValueChange = { apiKey = MultiProviderAiClient.sanitizeApiKey(it) }, label = { Text("API Key (optional)") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank() && baseUrl.startsWith("http") && modelId.isNotBlank(),
                    onClick = {
                        aiViewModel.addCustomProvider(name, baseUrl, modelId, apiKey.ifBlank { null }, apiKey.isNotBlank())
                        showAddCustomDialog = false
                    }
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddCustomDialog = false }) { Text("Cancel") } }
        )
    }

    if (confirmClearChats) {
        AlertDialog(
            onDismissRequest = { confirmClearChats = false },
            title = { Text("Clear all AI chat history?") },
            text = { Text("Removes all saved conversations from this device.") },
            confirmButton = {
                Button(onClick = {
                    scope.launch { container.aiRepository.clearAllChats() }
                    confirmClearChats = false
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmClearChats = false }) { Text("Cancel") } }
        )
    }

    if (confirmClearKeys) {
        AlertDialog(
            onDismissRequest = { confirmClearKeys = false },
            title = { Text("Remove all saved API keys?") },
            text = { Text("All keys encrypted in Android Keystore will be deleted.") },
            confirmButton = {
                Button(onClick = {
                    aiViewModel.clearAllKeys()
                    confirmClearKeys = false
                }) { Text("Remove All") }
            },
            dismissButton = { TextButton(onClick = { confirmClearKeys = false }) { Text("Cancel") } }
        )
    }
}

private fun formatBytes(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
        else -> "%.1f MB".format(bytes / (1024f * 1024f))
    }
}
