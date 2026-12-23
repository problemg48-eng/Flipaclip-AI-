package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object ProjectStatus {
    const val DRAFT = "DRAFT"
    const val EXPORTED = "EXPORTED"
}

object AiProtocol {
    const val OPENAI_COMPAT = "OPENAI_COMPAT"
    const val ANTHROPIC = "ANTHROPIC"
    const val GEMINI = "GEMINI"
}

object VerificationStatus {
    const val UNCONFIGURED = "UNCONFIGURED"
    const val TESTING = "TESTING"
    const val VERIFIED = "VERIFIED"
    const val ERROR = "ERROR"
}

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val width: Int,
    val height: Int,
    val aspectRatioLabel: String,
    val fps: Int,
    val backgroundColorArgb: Long,
    val transparentBg: Boolean,
    val highQuality: Boolean,
    val status: String = ProjectStatus.DRAFT,
    val thumbnailPath: String? = null,
    val audioFilePath: String? = null,
    val audioName: String? = null,
    val audioDurationMs: Long = 0L,
    val waveformPeaksCsv: String = "",
    val frameCount: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "frames",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class FrameEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val orderIndex: Int,
    val holdCount: Int = 1,
    val thumbnailPath: String? = null
)

@Entity(
    tableName = "layers",
    foreignKeys = [
        ForeignKey(
            entity = FrameEntity::class,
            parentColumns = ["id"],
            childColumns = ["frameId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("frameId"), Index("projectId")]
)
data class LayerEntity(
    @PrimaryKey val id: String,
    val frameId: String,
    val projectId: String,
    val name: String,
    val orderIndex: Int,
    val isVisible: Boolean = true,
    val opacity: Float = 1f,
    val bitmapPath: String
)

@Entity(tableName = "ai_providers")
data class AiProviderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val subtitle: String,
    val protocol: String,
    val baseUrl: String,
    val modelId: String,
    val suggestedModelsCsv: String,
    val requiresApiKey: Boolean = true,
    val supportsVision: Boolean = true,
    val verificationStatus: String = VerificationStatus.UNCONFIGURED,
    val lastError: String? = null,
    val lastCheckedAt: Long? = null,
    val isCustom: Boolean = false,
    val isSelected: Boolean = false
)

@Entity(tableName = "chat_threads")
data class ChatThreadEntity(
    @PrimaryKey val id: String,
    val title: String,
    val mode: String = "CHAT",
    val projectId: String? = null,
    val providerId: String,
    val modelId: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatThreadEntity::class,
            parentColumns = ["id"],
            childColumns = ["threadId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("threadId")]
)
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val threadId: String,
    val role: String, // "user" or "assistant"
    val content: String,
    val attachmentPath: String? = null,
    val attachmentLabel: String? = null,
    val providerName: String? = null,
    val modelId: String? = null,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
