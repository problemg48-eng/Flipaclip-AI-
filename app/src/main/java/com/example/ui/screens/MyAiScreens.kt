package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ai.AiModes
import com.example.data.model.AiProviderEntity
import com.example.data.model.ChatMessageEntity
import com.example.data.model.VerificationStatus
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.LocalBitmapImage
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.FlipaclipBrushes
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.MyAiViewModel

private data class AiCapability(val mode: String, val title: String, val subtitle: String, val icon: ImageVector)

private val MY_AI_CAPABILITIES = listOf(
    AiCapability(AiModes.CHAT, "Chat & Create", "Freeform animation assistant", Icons.Filled.ChatBubbleOutline),
    AiCapability(AiModes.ANALYZE, "Analyze Your Art", "Critique frames & line weight", Icons.Filled.ImageSearch),
    AiCapability(AiModes.SUGGESTIONS, "Get Suggestions", "Motion arcs, squash & stretch", Icons.Filled.Lightbulb),
    AiCapability(AiModes.PLAN, "Plan Your Animation", "Timing, FPS & keyframe sheets", Icons.Filled.MovieFilter),
    AiCapability(AiModes.CHARACTER, "Character Design", "Turnarounds & color palettes", Icons.Filled.PersonOutline),
    AiCapability(AiModes.STORYBOARD, "Storyboard", "Numbered beats & camera cues", Icons.Filled.ViewCarousel)
)

@Composable
fun MyAiHubScreen(
    viewModel: MyAiViewModel,
    onOpenChat: (String) -> Unit,
    onOpenProviderSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val selectedProvider by viewModel.selectedProvider.collectAsStateWithLifecycle()
    val threads by viewModel.threads.collectAsStateWithLifecycle()
    val savedKeyIds by viewModel.savedKeyIds.collectAsStateWithLifecycle()
    var deleteThreadTarget by remember { mutableStateOf<com.example.data.model.ChatThreadEntity?>(null) }

    val pulse by rememberInfiniteTransition(label = "aiStar").animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1700), RepeatMode.Reverse),
        label = "pulse"
    )

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header + Keys shortcut
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("My AI", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onOpenProviderSettings,
                    modifier = Modifier.testTag("my_ai_keys_button")
                ) {
                    Icon(Icons.Filled.Key, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("API Keys", color = ElectricCyan)
                }
            }
        }

        // Glowing Cyan Star Hero matching the reference showcase
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(88.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(ElectricCyan.copy(alpha = 0.42f * pulse), Color.Transparent),
                                radius = size.minDimension * 0.56f
                            )
                        )
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val r = size.minDimension * 0.34f
                        val inner = r * 0.28f
                        val star = Path().apply {
                            moveTo(cx, cy - r)
                            quadraticTo(cx + inner, cy - inner, cx + r, cy)
                            quadraticTo(cx + inner, cy + inner, cx, cy + r)
                            quadraticTo(cx - inner, cy + inner, cx - r, cy)
                            quadraticTo(cx - inner, cy - inner, cx, cy - r)
                            close()
                        }
                        drawPath(star, brush = FlipaclipBrushes.BrandGradient)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Your Own Multi-Provider AI Studio",
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "OpenCode API • OpenRouter • DeepSeek • Claude • Gemini • Grok • Custom",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Active Provider Switcher Strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(providers, key = { it.id }) { provider ->
                    val selected = provider.id == selectedProvider?.id
                    val hasKey = !provider.requiresApiKey || provider.id in savedKeyIds
                    val dotColor = when {
                        provider.verificationStatus == VerificationStatus.VERIFIED -> StatusSuccess
                        provider.verificationStatus == VerificationStatus.ERROR -> StatusError
                        hasKey -> StatusWarning
                        else -> TextSecondary
                    }
                    StudioCard(
                        backgroundColor = if (selected) ElectricCyan.copy(alpha = 0.14f) else CharcoalCard,
                        borderColor = if (selected) ElectricCyan else HairlineBorder,
                        cornerRadius = 14.dp,
                        onClick = { viewModel.selectProvider(provider.id) },
                        modifier = Modifier.testTag("provider_chip_${provider.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = provider.name.substringBefore(" "),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) ElectricCyan else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Honest Connection Status Banner
        selectedProvider?.let { provider ->
            item {
                val hasKey = !provider.requiresApiKey || provider.id in savedKeyIds
                val (label, color) = when {
                    provider.verificationStatus == VerificationStatus.VERIFIED -> "Verified" to StatusSuccess
                    provider.verificationStatus == VerificationStatus.ERROR -> "Error" to StatusError
                    provider.verificationStatus == VerificationStatus.TESTING -> "Testing" to StatusWarning
                    hasKey -> "Key Saved (Unverified)" to StatusWarning
                    else -> "API Key Needed" to TextSecondary
                }
                StudioCard(
                    onClick = onOpenProviderSettings,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(provider.name, style = MaterialTheme.typography.titleSmall)
                            Text(provider.modelId, style = MaterialTheme.typography.labelMedium, color = ElectricCyan, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (provider.lastError != null) {
                                Text(provider.lastError, style = MaterialTheme.typography.labelSmall, color = StatusError, maxLines = 2)
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        StatusPill(label = label, dotColor = color)
                    }
                }
            }
        }

        // Capability Cards matching reference showcase
        items(MY_AI_CAPABILITIES, key = { it.mode }) { cap ->
            StudioCard(
                onClick = { viewModel.startNewThread(mode = cap.mode, onCreated = onOpenChat) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("my_ai_mode_${cap.mode}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ElectricBlue.copy(alpha = 0.16f))
                    ) {
                        Icon(cap.icon, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cap.title, style = MaterialTheme.typography.titleSmall)
                        Text(cap.subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }

        // Primary Start Chat Button
        item {
            GradientPrimaryButton(
                text = "Start Chat",
                leadingIcon = Icons.Filled.AutoAwesome,
                brush = FlipaclipBrushes.MyAiCtaGradient,
                onClick = { viewModel.startNewThread(mode = AiModes.CHAT, onCreated = onOpenChat) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "my_ai_start_chat_button"
            )
        }

        // Saved Conversation History
        if (threads.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.History, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Recent Chats", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
                }
            }
            items(threads.take(8), key = { it.id }) { thread ->
                StudioCard(
                    onClick = {
                        viewModel.openThread(thread.id)
                        onOpenChat(thread.id)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(thread.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${thread.providerId} • ${thread.modelId}", style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
                        }
                        IconButton(onClick = { deleteThreadTarget = thread }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete chat", tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(14.dp)) }
    }

    deleteThreadTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteThreadTarget = null },
            title = { Text("Delete chat?") },
            text = { Text("Permanently remove '${target.title}' and all its messages?") },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteThread(target.id)
                    deleteThreadTarget = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteThreadTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyAiChatScreen(
    viewModel: MyAiViewModel,
    threadId: String,
    onBack: () -> Unit,
    onOpenProviderSettings: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val selectedProvider by viewModel.selectedProvider.collectAsStateWithLifecycle()
    val savedKeyIds by viewModel.savedKeyIds.collectAsStateWithLifecycle()

    var input by remember { mutableStateOf("") }
    var showProviderPicker by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.attachImageFromUri(context, uri)
    }

    LaunchedEffect(threadId) {
        if (state.activeThread?.id != threadId) {
            viewModel.openThread(threadId)
        }
    }

    LaunchedEffect(state.messages.size, state.streamingBuffer) {
        val total = state.messages.size + if (state.isStreaming) 1 else 0
        if (total > 0) listState.animateScrollToItem((total - 1).coerceAtLeast(0))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        // Top Bar with live provider switcher
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .background(CharcoalSurface)
                .border(0.5.dp, HairlineBorder)
                .padding(horizontal = 4.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showProviderPicker = true }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Text(
                    text = state.activeThread?.title ?: "My AI",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${selectedProvider?.name ?: "Select Provider"} • ${selectedProvider?.modelId ?: ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onOpenProviderSettings, modifier = Modifier.testTag("chat_settings_keys_button")) {
                Icon(Icons.Filled.Key, contentDescription = "Configure API Keys", tint = ElectricCyan)
            }
        }

        // Error Banner (authentic HTTP/network/missing-key errors)
        state.errorBanner?.let { err ->
            StudioCard(
                backgroundColor = StatusError.copy(alpha = 0.14f),
                borderColor = StatusError.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(err, style = MaterialTheme.typography.bodySmall, color = StatusError, modifier = Modifier.weight(1f))
                    IconButton(onClick = { viewModel.clearError() }) {
                        Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = StatusError, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Message List
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (state.messages.isEmpty() && !state.isStreaming) {
                item {
                    val starter = AiModes.starterPromptFor(state.activeMode)
                    StudioCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(32.dp))
                            Spacer(Modifier.height(10.dp))
                            Text("Ready to animate with ${selectedProvider?.name ?: "My AI"}", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Attach a frame or ask for character design, storyboarding, timing sheets, or critique.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                            if (starter.isNotBlank()) {
                                Spacer(Modifier.height(12.dp))
                                TextButton(onClick = { input = starter }) {
                                    Text("Use starter prompt", color = ElectricCyan)
                                }
                            }
                        }
                    }
                }
            }

            items(state.messages, key = { it.id }) { msg ->
                ChatBubble(
                    message = msg,
                    onCopy = { clipboard.setText(AnnotatedString(msg.content)) }
                )
            }

            if (state.isStreaming) {
                item {
                    StudioCard(
                        backgroundColor = CharcoalCard,
                        borderColor = ElectricCyan.copy(alpha = 0.4f),
                        modifier = Modifier.widthIn(max = 320.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            if (state.streamingBuffer.isEmpty()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, color = ElectricCyan, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text("Streaming from ${selectedProvider?.name}...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            } else {
                                Text(state.streamingBuffer, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
        }

        // Pending Attachment preview strip
        state.pendingAttachment?.let { att ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CharcoalSurface)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                LocalBitmapImage(
                    path = att.path,
                    contentDescription = att.label,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(att.label, style = MaterialTheme.typography.labelLarge)
                    Text("Attached for multimodal vision prompt", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                IconButton(onClick = { viewModel.clearAttachment() }) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove attachment")
                }
            }
        }

        // Composer Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(CharcoalSurface)
                .border(0.5.dp, HairlineBorder)
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            IconButton(
                onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.testTag("chat_attach_image_button")
            ) {
                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = stringResource(R.string.cd_attach_image), tint = ElectricCyan)
            }
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask about art, frames, storyboards...") },
                maxLines = 4,
                shape = RoundedCornerShape(22.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricCyan,
                    unfocusedBorderColor = HairlineBorder
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_input_field")
            )
            Spacer(Modifier.width(6.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (state.isStreaming) StatusError else ElectricCyan)
                    .clickable {
                        if (state.isStreaming) {
                            viewModel.stopStreaming()
                        } else if (input.isNotBlank() || state.pendingAttachment != null) {
                            val toSend = input
                            input = ""
                            viewModel.sendMessage(toSend)
                        }
                    }
                    .testTag("chat_send_button")
            ) {
                Icon(
                    imageVector = if (state.isStreaming) Icons.Filled.Stop else Icons.AutoMirrored.Filled.Send,
                    contentDescription = stringResource(if (state.isStreaming) R.string.cd_stop_generation else R.string.cd_send_message),
                    tint = Color(0xFF06101B)
                )
            }
        }
    }

    if (showProviderPicker) {
        ModalBottomSheet(
            onDismissRequest = { showProviderPicker = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = CharcoalSurface
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(20.dp)
            ) {
                Text("Switch AI Provider", style = MaterialTheme.typography.titleLarge)
                providers.forEach { p ->
                    val selected = p.id == selectedProvider?.id
                    StudioCard(
                        backgroundColor = if (selected) ElectricCyan.copy(alpha = 0.14f) else CharcoalCard,
                        borderColor = if (selected) ElectricCyan else HairlineBorder,
                        onClick = {
                            viewModel.selectProvider(p.id)
                            showProviderPicker = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.titleSmall)
                                Text(p.modelId, style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                            }
                            if (p.requiresApiKey && p.id !in savedKeyIds) {
                                StatusPill("No Key", TextSecondary)
                            } else if (p.verificationStatus == VerificationStatus.VERIFIED) {
                                StatusPill("Verified", StatusSuccess)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                GradientPrimaryButton(
                    text = "Manage API Keys",
                    leadingIcon = Icons.Filled.Key,
                    onClick = {
                        showProviderPicker = false
                        onOpenProviderSettings()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessageEntity,
    onCopy: () -> Unit
) {
    val isUser = message.role == "user"
    Row(
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        StudioCard(
            backgroundColor = if (isUser) ElectricBlue.copy(alpha = 0.24f) else CharcoalCard,
            borderColor = if (isUser) ElectricCyan.copy(alpha = 0.45f) else HairlineBorder,
            cornerRadius = 16.dp,
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (message.attachmentPath != null) {
                    LocalBitmapImage(
                        path = message.attachmentPath,
                        contentDescription = message.attachmentLabel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                ) {
                    if (!isUser && !message.modelId.isNullOrBlank()) {
                        Text(
                            text = message.modelId,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onCopy) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy text", tint = TextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
