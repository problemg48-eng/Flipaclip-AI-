package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.AiProtocol
import com.example.data.model.AiProviderEntity
import com.example.data.model.ChatMessageEntity
import com.example.data.model.ChatThreadEntity
import com.example.data.model.FrameEntity
import com.example.data.model.LayerEntity
import com.example.data.model.ProjectEntity

@Database(
    entities = [
        ProjectEntity::class,
        FrameEntity::class,
        LayerEntity::class,
        AiProviderEntity::class,
        ChatThreadEntity::class,
        ChatMessageEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class FlipaclipDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun frameDao(): FrameDao
    abstract fun layerDao(): LayerDao
    abstract fun aiProviderDao(): AiProviderDao
    abstract fun chatDao(): ChatDao

    companion object {
        @Volatile
        private var instance: FlipaclipDatabase? = null

        fun getInstance(context: Context): FlipaclipDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FlipaclipDatabase::class.java,
                    "flipaclip_ai.db"
                ).fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { instance = it }
            }
        }

        val DEFAULT_PROVIDERS = listOf(
            AiProviderEntity(
                id = "opencode",
                name = "OpenCode API",
                subtitle = "OpenCode Inference / Zen gateway",
                protocol = AiProtocol.OPENAI_COMPAT,
                baseUrl = "https://opencode.ai/inference/openai/v1",
                modelId = "deepseek-v4.1-flash-ultra-fast",
                suggestedModelsCsv = "deepseek-v4.1-flash-ultra-fast,qwen3-coder-plus,claude-sonnet-4.5,gpt-4o-mini",
                requiresApiKey = true,
                supportsVision = true,
                isSelected = false
            ),
            AiProviderEntity(
                id = "openrouter",
                name = "OpenRouter",
                subtitle = "200+ models via one API key",
                protocol = AiProtocol.OPENAI_COMPAT,
                baseUrl = "https://openrouter.ai/api/v1",
                modelId = "openrouter/auto",
                suggestedModelsCsv = "openrouter/auto,openrouter/free,anthropic/claude-sonnet-4.5,deepseek/deepseek-v4.1-flash,google/gemini-2.5-flash,x-ai/grok-4-fast",
                requiresApiKey = true,
                supportsVision = true,
                isSelected = true
            ),
            AiProviderEntity(
                id = "deepseek",
                name = "DeepSeek",
                subtitle = "Fast reasoning & storyboarding",
                protocol = AiProtocol.OPENAI_COMPAT,
                baseUrl = "https://api.deepseek.com",
                modelId = "deepseek-chat",
                suggestedModelsCsv = "deepseek-chat,deepseek-reasoner",
                requiresApiKey = true,
                supportsVision = false,
                isSelected = false
            ),
            AiProviderEntity(
                id = "claude",
                name = "Anthropic Claude",
                subtitle = "Direct Messages API + Vision",
                protocol = AiProtocol.ANTHROPIC,
                baseUrl = "https://api.anthropic.com/v1",
                modelId = "claude-sonnet-4-5",
                suggestedModelsCsv = "claude-sonnet-4-5,claude-haiku-4-5,claude-opus-4-5",
                requiresApiKey = true,
                supportsVision = true,
                isSelected = false
            ),
            AiProviderEntity(
                id = "gemini",
                name = "Google Gemini",
                subtitle = "Direct Generative Language API + Vision",
                protocol = AiProtocol.GEMINI,
                baseUrl = "https://generativelanguage.googleapis.com/v1beta",
                modelId = "gemini-2.5-flash",
                suggestedModelsCsv = "gemini-2.5-flash,gemini-2.5-pro,gemini-2.0-flash",
                requiresApiKey = true,
                supportsVision = true,
                isSelected = false
            ),
            AiProviderEntity(
                id = "grok",
                name = "xAI Grok",
                subtitle = "Direct xAI Chat Completions",
                protocol = AiProtocol.OPENAI_COMPAT,
                baseUrl = "https://api.x.ai/v1",
                modelId = "grok-3-mini",
                suggestedModelsCsv = "grok-3-mini,grok-3,grok-2-vision-1212",
                requiresApiKey = true,
                supportsVision = true,
                isSelected = false
            ),
            AiProviderEntity(
                id = "openai",
                name = "OpenAI",
                subtitle = "GPT-4o / GPT-4.1 + Vision",
                protocol = AiProtocol.OPENAI_COMPAT,
                baseUrl = "https://api.openai.com/v1",
                modelId = "gpt-4o-mini",
                suggestedModelsCsv = "gpt-4o-mini,gpt-4o,gpt-4.1-mini,o4-mini",
                requiresApiKey = true,
                supportsVision = true,
                isSelected = false
            ),
            AiProviderEntity(
                id = "custom",
                name = "Custom OpenAI-Compatible",
                subtitle = "Ollama, LM Studio, Groq, Mistral, etc.",
                protocol = AiProtocol.OPENAI_COMPAT,
                baseUrl = "http://10.0.2.2:11434/v1",
                modelId = "llama3.2",
                suggestedModelsCsv = "llama3.2,qwen2.5-coder,llava",
                requiresApiKey = false,
                supportsVision = true,
                isSelected = false
            )
        )
    }
}
