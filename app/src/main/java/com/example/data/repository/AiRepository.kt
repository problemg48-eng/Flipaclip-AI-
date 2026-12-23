package com.example.data.repository

import com.example.ai.AiModes
import com.example.ai.ConnectionCheckResult
import com.example.ai.MultiProviderAiClient
import com.example.ai.StreamEvent
import com.example.data.db.FlipaclipDatabase
import com.example.data.model.AiProtocol
import com.example.data.model.AiProviderEntity
import com.example.data.model.ChatMessageEntity
import com.example.data.model.ChatThreadEntity
import com.example.data.model.VerificationStatus
import com.example.data.security.ApiKeyVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

class AiRepository(
    private val db: FlipaclipDatabase,
    val keyVault: ApiKeyVault,
    private val client: MultiProviderAiClient
) {
    private val providerDao = db.aiProviderDao()
    private val chatDao = db.chatDao()

    val providers: Flow<List<AiProviderEntity>> = providerDao.observeAll()
    val selectedProvider: Flow<AiProviderEntity?> = providerDao.observeSelected()
    val threads: Flow<List<ChatThreadEntity>> = chatDao.observeThreads()

    fun observeMessages(threadId: String): Flow<List<ChatMessageEntity>> = chatDao.observeMessages(threadId)

    suspend fun ensureDefaultProvidersSeeded() = withContext(Dispatchers.IO) {
        providerDao.insertAllIfMissing(FlipaclipDatabase.DEFAULT_PROVIDERS)
        val all = providerDao.getAll()
        if (all.none { it.isSelected } && all.isNotEmpty()) {
            providerDao.selectProvider(all.firstOrNull { it.id == "openrouter" }?.id ?: all.first().id)
        }
    }

    suspend fun selectProvider(providerId: String) = withContext(Dispatchers.IO) {
        providerDao.selectProvider(providerId)
    }

    suspend fun updateProviderConfig(
        provider: AiProviderEntity,
        newBaseUrl: String,
        newModelId: String,
        newApiKey: String?
    ) = withContext(Dispatchers.IO) {
        if (newApiKey != null && newApiKey.isNotBlank()) {
            keyVault.saveKey(provider.id, newApiKey)
        }
        val status = when {
            !provider.requiresApiKey -> provider.verificationStatus
            keyVault.hasKey(provider.id) -> provider.verificationStatus
            else -> VerificationStatus.UNCONFIGURED
        }
        providerDao.upsert(
            provider.copy(
                baseUrl = newBaseUrl.trim().ifBlank { provider.baseUrl },
                modelId = newModelId.trim().ifBlank { provider.modelId },
                verificationStatus = status
            )
        )
    }

    suspend fun addCustomProvider(
        name: String,
        baseUrl: String,
        modelId: String,
        apiKey: String?,
        requiresApiKey: Boolean
    ): AiProviderEntity = withContext(Dispatchers.IO) {
        val id = "custom_${UUID.randomUUID().toString().take(8)}"
        if (!apiKey.isNullOrBlank()) {
            keyVault.saveKey(id, apiKey)
        }
        val entity = AiProviderEntity(
            id = id,
            name = name.trim().ifBlank { "Custom Endpoint" },
            subtitle = "Custom OpenAI-compatible API",
            protocol = AiProtocol.OPENAI_COMPAT,
            baseUrl = baseUrl.trim(),
            modelId = modelId.trim(),
            suggestedModelsCsv = modelId.trim(),
            requiresApiKey = requiresApiKey,
            supportsVision = true,
            isCustom = true,
            isSelected = true
        )
        providerDao.upsert(entity)
        providerDao.selectProvider(id)
        entity
    }

    suspend fun deleteCustomProvider(providerId: String) = withContext(Dispatchers.IO) {
        keyVault.clearKey(providerId)
        providerDao.deleteCustom(providerId)
    }

    suspend fun clearProviderKey(providerId: String) = withContext(Dispatchers.IO) {
        keyVault.clearKey(providerId)
        val p = providerDao.getById(providerId) ?: return@withContext
        providerDao.upsert(
            p.copy(
                verificationStatus = if (p.requiresApiKey) VerificationStatus.UNCONFIGURED else p.verificationStatus,
                lastError = null
            )
        )
    }

    suspend fun verifyProviderConnection(provider: AiProviderEntity): ConnectionCheckResult =
        withContext(Dispatchers.IO) {
            providerDao.upsert(provider.copy(verificationStatus = VerificationStatus.TESTING, lastError = null))
            val key = keyVault.getKey(provider.id)
            val result = client.testConnection(provider, key)
            providerDao.upsert(
                provider.copy(
                    verificationStatus = if (result.ok) VerificationStatus.VERIFIED else VerificationStatus.ERROR,
                    lastError = if (result.ok) null else result.statusMessage,
                    lastCheckedAt = System.currentTimeMillis()
                )
            )
            result
        }

    suspend fun createThread(
        title: String,
        mode: String,
        provider: AiProviderEntity,
        projectId: String? = null
    ): ChatThreadEntity = withContext(Dispatchers.IO) {
        val thread = ChatThreadEntity(
            id = UUID.randomUUID().toString(),
            title = title.trim().ifBlank { "New Chat" },
            mode = mode,
            projectId = projectId,
            providerId = provider.id,
            modelId = provider.modelId
        )
        chatDao.upsertThread(thread)
        thread
    }

    suspend fun saveMessage(message: ChatMessageEntity) = withContext(Dispatchers.IO) {
        chatDao.upsertMessage(message)
        val thread = chatDao.getThread(message.threadId)
        if (thread != null) {
            val updatedTitle = if (thread.title == "New Chat" && message.role == "user" && message.content.isNotBlank()) {
                message.content.take(38)
            } else {
                thread.title
            }
            chatDao.upsertThread(thread.copy(title = updatedTitle, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun getMessages(threadId: String): List<ChatMessageEntity> = chatDao.getMessages(threadId)

    suspend fun deleteThread(threadId: String) = withContext(Dispatchers.IO) {
        chatDao.deleteThread(threadId)
    }

    suspend fun clearAllChats() = withContext(Dispatchers.IO) {
        chatDao.clearAllThreads()
    }

    fun streamReply(
        provider: AiProviderEntity,
        history: List<ChatMessageEntity>,
        mode: String,
        projectContextNote: String? = null
    ): Flow<StreamEvent> {
        val key = keyVault.getKey(provider.id)
        return client.streamChat(
            provider = provider,
            apiKey = key,
            history = history,
            systemPrompt = AiModes.systemPromptFor(mode),
            projectContextNote = projectContextNote
        )
    }
}
