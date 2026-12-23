package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiModes
import com.example.ai.ConnectionCheckResult
import com.example.ai.StreamEvent
import com.example.data.model.AiProviderEntity
import com.example.data.model.ChatMessageEntity
import com.example.data.model.ChatThreadEntity
import com.example.di.AppContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class PendingAttachment(
    val path: String,
    val label: String
)

data class MyAiUiState(
    val activeThread: ChatThreadEntity? = null,
    val messages: List<ChatMessageEntity> = emptyList(),
    val activeMode: String = AiModes.CHAT,
    val pendingAttachment: PendingAttachment? = null,
    val projectContextNote: String? = null,
    val isStreaming: Boolean = false,
    val streamingBuffer: String = "",
    val errorBanner: String? = null,
    val testResult: ConnectionCheckResult? = null,
    val isTestingConnection: Boolean = false
)

class MyAiViewModel(private val container: AppContainer) : ViewModel() {
    private val aiRepo = container.aiRepository

    val providers: StateFlow<List<AiProviderEntity>> = aiRepo.providers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedProvider: StateFlow<AiProviderEntity?> = aiRepo.selectedProvider
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val threads: StateFlow<List<ChatThreadEntity>> = aiRepo.threads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(MyAiUiState())
    val uiState: StateFlow<MyAiUiState> = _uiState.asStateFlow()

    private val _savedKeyIds = MutableStateFlow<Set<String>>(emptySet())
    val savedKeyIds: StateFlow<Set<String>> = _savedKeyIds.asStateFlow()

    private var messageObserveJob: Job? = null
    private var streamJob: Job? = null

    init {
        viewModelScope.launch {
            aiRepo.ensureDefaultProvidersSeeded()
            refreshKeyState()
        }
    }

    fun refreshKeyState() {
        val current = providers.value
        val ids = if (current.isEmpty()) {
            com.example.data.db.FlipaclipDatabase.DEFAULT_PROVIDERS.map { it.id }
        } else {
            current.map { it.id }
        }
        _savedKeyIds.value = ids.filter { container.apiKeyVault.hasKey(it) }.toSet()
    }

    fun clearTestResult() {
        _uiState.value = _uiState.value.copy(testResult = null, isTestingConnection = false)
    }

    fun selectProvider(providerId: String) {
        viewModelScope.launch {
            aiRepo.selectProvider(providerId)
            _uiState.value = _uiState.value.copy(testResult = null, errorBanner = null)
        }
    }

    fun startNewThread(
        mode: String = AiModes.CHAT,
        initialAttachment: PendingAttachment? = null,
        projectContextNote: String? = null,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            aiRepo.ensureDefaultProvidersSeeded()
            val provider = selectedProvider.value ?: providers.value.firstOrNull() ?: return@launch
            val title = when (mode) {
                AiModes.ANALYZE -> "Art Critique"
                AiModes.SUGGESTIONS -> "Animation Tips"
                AiModes.PLAN -> "Animation Plan"
                AiModes.CHARACTER -> "Character Design"
                AiModes.STORYBOARD -> "Storyboard"
                else -> "New Chat"
            }
            val thread = aiRepo.createThread(title = title, mode = mode, provider = provider)
            _uiState.value = MyAiUiState(
                activeThread = thread,
                activeMode = mode,
                pendingAttachment = initialAttachment,
                projectContextNote = projectContextNote
            )
            observeThreadMessages(thread.id)
            onCreated(thread.id)
        }
    }

    fun openThread(threadId: String) {
        viewModelScope.launch {
            val thread = threads.value.find { it.id == threadId } ?: aiRepo.getThread(threadId)
            _uiState.value = _uiState.value.copy(
                activeThread = thread,
                activeMode = thread?.mode ?: AiModes.CHAT,
                errorBanner = null,
                streamingBuffer = "",
                isStreaming = false
            )
            observeThreadMessages(threadId)
        }
    }

    private fun observeThreadMessages(threadId: String) {
        messageObserveJob?.cancel()
        messageObserveJob = viewModelScope.launch {
            aiRepo.observeMessages(threadId).collect { list ->
                _uiState.value = _uiState.value.copy(messages = list)
            }
        }
    }

    fun attachImageFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val targetPath = container.fileStore.newChatAttachmentPath("jpg")
            val ok = container.fileStore.copyUriToFile(uri, targetPath)
            if (ok) {
                _uiState.value = _uiState.value.copy(
                    pendingAttachment = PendingAttachment(targetPath, "Gallery Image")
                )
            } else {
                _uiState.value = _uiState.value.copy(errorBanner = "Could not attach selected image.")
            }
        }
    }

    fun attachFramePath(path: String, label: String, projectContext: String?) {
        _uiState.value = _uiState.value.copy(
            pendingAttachment = PendingAttachment(path, label),
            projectContextNote = projectContext ?: _uiState.value.projectContextNote
        )
    }

    fun clearAttachment() {
        _uiState.value = _uiState.value.copy(pendingAttachment = null)
    }

    fun sendMessage(text: String) {
        val state = _uiState.value
        val provider = selectedProvider.value ?: providers.value.firstOrNull() ?: return
        val thread = state.activeThread ?: return
        val trimmed = text.trim()
        if (trimmed.isEmpty() && state.pendingAttachment == null) return
        if (state.isStreaming) return

        val att = state.pendingAttachment
        val userMsg = ChatMessageEntity(
            id = UUID.randomUUID().toString(),
            threadId = thread.id,
            role = "user",
            content = trimmed.ifEmpty { "Analyze this frame and suggest improvements." },
            attachmentPath = att?.path,
            attachmentLabel = att?.label,
            providerName = provider.name,
            modelId = provider.modelId
        )

        _uiState.value = state.copy(
            pendingAttachment = null,
            errorBanner = null,
            isStreaming = true,
            streamingBuffer = ""
        )

        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            aiRepo.saveMessage(userMsg)
            val history = aiRepo.getMessages(thread.id)
            val buffer = StringBuilder()

            aiRepo.streamReply(
                provider = provider,
                history = history,
                mode = state.activeMode,
                projectContextNote = state.projectContextNote
            ).collect { event ->
                when (event) {
                    is StreamEvent.Delta -> {
                        buffer.append(event.text)
                        _uiState.value = _uiState.value.copy(streamingBuffer = buffer.toString())
                    }
                    is StreamEvent.Completed -> {
                        val finalText = buffer.toString()
                        if (finalText.isNotBlank()) {
                            aiRepo.saveMessage(
                                ChatMessageEntity(
                                    id = UUID.randomUUID().toString(),
                                    threadId = thread.id,
                                    role = "assistant",
                                    content = finalText,
                                    providerName = provider.name,
                                    modelId = provider.modelId
                                )
                            )
                        }
                        _uiState.value = _uiState.value.copy(isStreaming = false, streamingBuffer = "")
                    }
                    is StreamEvent.Error -> {
                        _uiState.value = _uiState.value.copy(
                            isStreaming = false,
                            streamingBuffer = "",
                            errorBanner = event.message
                        )
                    }
                }
            }
        }
    }

    fun stopStreaming() {
        val state = _uiState.value
        val partial = state.streamingBuffer
        streamJob?.cancel()
        streamJob = null
        val thread = state.activeThread
        val provider = selectedProvider.value
        if (partial.isNotBlank() && thread != null) {
            viewModelScope.launch {
                aiRepo.saveMessage(
                    ChatMessageEntity(
                        id = UUID.randomUUID().toString(),
                        threadId = thread.id,
                        role = "assistant",
                        content = partial,
                        providerName = provider?.name,
                        modelId = provider?.modelId
                    )
                )
            }
        }
        _uiState.value = state.copy(isStreaming = false, streamingBuffer = "")
    }

    fun deleteThread(threadId: String) {
        viewModelScope.launch {
            aiRepo.deleteThread(threadId)
            if (_uiState.value.activeThread?.id == threadId) {
                _uiState.value = _uiState.value.copy(activeThread = null, messages = emptyList())
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorBanner = null)
    }

    fun saveProviderConfig(
        provider: AiProviderEntity,
        baseUrl: String,
        modelId: String,
        apiKey: String?,
        testAfter: Boolean = false
    ) {
        viewModelScope.launch {
            aiRepo.updateProviderConfig(provider, baseUrl, modelId, apiKey)
            refreshKeyState()
            if (testAfter) {
                testProvider(provider.copy(baseUrl = baseUrl.trim(), modelId = modelId.trim()))
            }
        }
    }

    fun addCustomProvider(name: String, baseUrl: String, modelId: String, apiKey: String?, requiresKey: Boolean) {
        viewModelScope.launch {
            val created = aiRepo.addCustomProvider(name, baseUrl, modelId, apiKey, requiresKey)
            if (!apiKey.isNullOrBlank()) {
                _savedKeyIds.value = _savedKeyIds.value + created.id
            }
        }
    }

    fun deleteCustomProvider(providerId: String) {
        viewModelScope.launch {
            aiRepo.deleteCustomProvider(providerId)
            _savedKeyIds.value = _savedKeyIds.value - providerId
        }
    }

    fun clearProviderKey(providerId: String) {
        viewModelScope.launch {
            aiRepo.clearProviderKey(providerId)
            _savedKeyIds.value = _savedKeyIds.value - providerId
        }
    }

    fun clearAllKeys() {
        viewModelScope.launch {
            aiRepo.clearAllKeys()
            _savedKeyIds.value = emptySet()
        }
    }

    fun testProvider(provider: AiProviderEntity) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isTestingConnection = true, testResult = null)
            val result = aiRepo.verifyProviderConnection(provider)
            _uiState.value = _uiState.value.copy(isTestingConnection = false, testResult = result)
        }
    }

    fun hasSavedKey(providerId: String): Boolean = container.apiKeyVault.hasKey(providerId)
    fun maskedKey(providerId: String): String? = container.apiKeyVault.getMaskedPreview(providerId)
}
