package com.example.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.example.data.model.AiProtocol
import com.example.data.model.AiProviderEntity
import com.example.data.model.ChatMessageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

sealed interface StreamEvent {
    data class Delta(val text: String) : StreamEvent
    data object Completed : StreamEvent
    data class Error(val message: String) : StreamEvent
}

data class ConnectionCheckResult(
    val ok: Boolean,
    val statusMessage: String,
    val latencyMs: Long = 0L
)

object AiModes {
    const val CHAT = "CHAT"
    const val ANALYZE = "ANALYZE"
    const val SUGGESTIONS = "SUGGESTIONS"
    const val PLAN = "PLAN"
    const val CHARACTER = "CHARACTER"
    const val STORYBOARD = "STORYBOARD"

    fun systemPromptFor(mode: String): String {
        val base = "You are My AI inside Flipaclip AI, a native 2D animation studio app. " +
            "Give practical, concise, actionable guidance for frame-by-frame animators, using crisp headings and bullet points where helpful."
        return when (mode) {
            ANALYZE -> "$base Focus on analyzing attached drawings/frames: critique silhouette readability, line weight, proportions, spacing, lighting, and suggest concrete edits for the next frame."
            SUGGESTIONS -> "$base Suggest creative improvements: motion arcs, squash & stretch, anticipation, follow-through, color palettes, and layer organization."
            PLAN -> "$base Build a structured frame-by-frame animation plan with shot breakdown, frame numbers, FPS recommendation, hold counts, and key/in-between poses."
            CHARACTER -> "$base Help design memorable 2D animation characters: turnaround cues, expressive silhouettes, color sheets (hex codes), and simple shapes easy to animate cleanly across frames."
            STORYBOARD -> "$base Generate numbered storyboard beats with camera framing, action description, timing in frames/seconds, and sound cue ideas."
            else -> base
        }
    }

    fun starterPromptFor(mode: String): String = when (mode) {
        ANALYZE -> "Analyze my attached artwork/frame for line clarity, proportions, and how to improve the pose for smoother animation."
        SUGGESTIONS -> "Suggest 5 high-impact ways to elevate a short looping 2D animation at 12 FPS."
        PLAN -> "Plan an 8-frame bouncing ball or jump sequence at 12 FPS with exact squash, stretch, and anticipation notes."
        CHARACTER -> "Design a simple, expressive anime mascot character that is easy to animate frame by frame. Include hex palette colors."
        STORYBOARD -> "Create a 6-beat storyboard for a cozy 5-second night-sky animated loop."
        else -> ""
    }
}

class MultiProviderAiClient {
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun testConnection(
        provider: AiProviderEntity,
        apiKey: String?
    ): ConnectionCheckResult = withContext(Dispatchers.IO) {
        val cleanKey = sanitizeApiKey(apiKey)
        if (provider.requiresApiKey && cleanKey.isEmpty()) {
            return@withContext ConnectionCheckResult(
                ok = false,
                statusMessage = "Missing API key for ${provider.name}. Enter your key first."
            )
        }
        val base = sanitizeToken(provider.baseUrl).trimEnd('/')
        if (!base.startsWith("http://") && !base.startsWith("https://")) {
            return@withContext ConnectionCheckResult(
                ok = false,
                statusMessage = "Base URL must start with http:// or https://"
            )
        }
        val startMs = System.currentTimeMillis()
        runCatching {
            val request = buildProbeRequest(provider, base, cleanKey)
            httpClient.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - startMs
                val bodyPreview = response.body?.string().orEmpty().take(320)
                if (response.isSuccessful) {
                    ConnectionCheckResult(
                        ok = true,
                        statusMessage = "Verified ${provider.name} (${provider.modelId}) in ${latency}ms",
                        latencyMs = latency
                    )
                } else {
                    val detail = extractErrorMessage(bodyPreview).ifBlank { "HTTP ${response.code}" }
                    ConnectionCheckResult(
                        ok = false,
                        statusMessage = "${provider.name} returned HTTP ${response.code}: $detail",
                        latencyMs = latency
                    )
                }
            }
        }.getOrElse { e ->
            ConnectionCheckResult(
                ok = false,
                statusMessage = "Network error: ${e.localizedMessage ?: e.javaClass.simpleName}"
            )
        }
    }

    private fun buildProbeRequest(
        provider: AiProviderEntity,
        base: String,
        apiKey: String
    ): Request {
        val cleanKey = sanitizeApiKey(apiKey)
        val cleanModel = sanitizeToken(provider.modelId)
        return when (provider.protocol) {
            AiProtocol.ANTHROPIC -> {
                val payload = JSONObject().apply {
                    put("model", cleanModel)
                    put("max_tokens", 8)
                    put("messages", JSONArray().put(JSONObject().apply {
                        put("role", "user")
                        put("content", "hi")
                    }))
                }
                Request.Builder()
                    .url("$base/messages")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .header("x-api-key", cleanKey)
                    .header("anthropic-version", "2023-06-01")
                    .build()
            }
            AiProtocol.GEMINI -> {
                val url = "$base/models/$cleanModel:generateContent"
                val payload = JSONObject().apply {
                    put("contents", JSONArray().put(JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", "hi")))
                    }))
                    put("generationConfig", JSONObject().put("maxOutputTokens", 8))
                }
                Request.Builder()
                    .url(url)
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .header("x-goog-api-key", cleanKey)
                    .build()
            }
            else -> {
                val url = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
                val payload = JSONObject().apply {
                    put("model", cleanModel)
                    put("max_tokens", 8)
                    put("stream", false)
                    put("messages", JSONArray().put(JSONObject().apply {
                        put("role", "user")
                        put("content", "hi")
                    }))
                }
                Request.Builder()
                    .url(url)
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .apply {
                        if (cleanKey.isNotEmpty()) header("Authorization", "Bearer $cleanKey")
                        if (provider.id == "openrouter") {
                            header("HTTP-Referer", "https://flipaclip.ai")
                            header("X-Title", "Flipaclip AI")
                        }
                    }
                    .build()
            }
        }
    }

    fun streamChat(
        provider: AiProviderEntity,
        apiKey: String?,
        history: List<ChatMessageEntity>,
        systemPrompt: String,
        projectContextNote: String? = null
    ): Flow<StreamEvent> = callbackFlow {
        val cleanKey = sanitizeApiKey(apiKey)
        if (provider.requiresApiKey && cleanKey.isEmpty()) {
            trySend(StreamEvent.Error("No API key saved for ${provider.name}. Open Settings → AI Providers to add your key."))
            close()
            return@callbackFlow
        }
        val effectiveSystem = buildString {
            append(systemPrompt)
            if (!projectContextNote.isNullOrBlank()) {
                append("\n\nActive Animation Project Context:\n")
                append(projectContextNote)
            }
        }
        val request = runCatching {
            buildStreamingRequest(provider, cleanKey, history, effectiveSystem)
        }.getOrElse { e ->
            trySend(StreamEvent.Error("Failed to prepare request: ${e.localizedMessage ?: "Unknown error"}"))
            close()
            return@callbackFlow
        }

        val call = httpClient.newCall(request)
        val worker = Thread {
            try {
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        val errBody = response.body?.string().orEmpty().take(500)
                        val detail = extractErrorMessage(errBody).ifBlank { "HTTP ${response.code}" }
                        trySend(StreamEvent.Error("${provider.name} error (${response.code}): $detail"))
                        close()
                        return@use
                    }
                    val stream = response.body?.byteStream()
                    if (stream == null) {
                        trySend(StreamEvent.Error("Empty response body from ${provider.name}."))
                        close()
                        return@use
                    }
                    BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                        var line: String?
                        var emittedAny = false
                        while (reader.readLine().also { line = it } != null) {
                            val trimmed = line?.trim().orEmpty()
                            if (trimmed.isEmpty() || trimmed.startsWith(":")) continue
                            if (!trimmed.startsWith("data:")) continue
                            val data = trimmed.removePrefix("data:").trim()
                            if (data == "[DONE]") break

                            val delta = parseSseDelta(provider.protocol, data)
                            if (!delta.isNullOrEmpty()) {
                                emittedAny = true
                                trySend(StreamEvent.Delta(delta))
                            }
                        }
                        if (!emittedAny) {
                            trySend(StreamEvent.Error("${provider.name} returned an empty stream. Verify the model ID '${provider.modelId}' supports streaming chat."))
                        } else {
                            trySend(StreamEvent.Completed)
                        }
                    }
                    close()
                }
            } catch (e: Exception) {
                if (!call.isCanceled()) {
                    trySend(StreamEvent.Error(e.localizedMessage ?: "Streaming connection failed."))
                }
                close()
            }
        }
        worker.start()

        awaitClose {
            call.cancel()
        }
    }

    private fun buildStreamingRequest(
        provider: AiProviderEntity,
        apiKey: String,
        history: List<ChatMessageEntity>,
        systemPrompt: String
    ): Request {
        val cleanKey = sanitizeApiKey(apiKey)
        val cleanModel = sanitizeToken(provider.modelId)
        val base = sanitizeToken(provider.baseUrl).trimEnd('/')
        val cleanHistory = history.filter { it.errorMessage == null && (it.content.isNotBlank() || it.attachmentPath != null) }

        return when (provider.protocol) {
            AiProtocol.ANTHROPIC -> {
                val messages = JSONArray()
                cleanHistory.forEach { msg ->
                    val role = if (msg.role == "user") "user" else "assistant"
                    val base64Img = if (role == "user" && provider.supportsVision) encodeImageBase64(msg.attachmentPath) else null
                    val content = JSONArray()
                    if (base64Img != null) {
                        content.put(JSONObject().apply {
                            put("type", "image")
                            put("source", JSONObject().apply {
                                put("type", "base64")
                                put("media_type", "image/jpeg")
                                put("data", base64Img)
                            })
                        })
                    }
                    content.put(JSONObject().apply {
                        put("type", "text")
                        put("text", msg.content.ifBlank { "Analyze this frame." })
                    })
                    messages.put(JSONObject().apply {
                        put("role", role)
                        put("content", content)
                    })
                }
                val body = JSONObject().apply {
                    put("model", cleanModel)
                    put("max_tokens", 2048)
                    put("stream", true)
                    put("system", systemPrompt)
                    put("messages", messages)
                }
                Request.Builder()
                    .url("$base/messages")
                    .post(body.toString().toRequestBody(jsonMediaType))
                    .header("x-api-key", cleanKey)
                    .header("anthropic-version", "2023-06-01")
                    .header("Accept", "text/event-stream")
                    .build()
            }

            AiProtocol.GEMINI -> {
                val contents = JSONArray()
                cleanHistory.forEach { msg ->
                    val role = if (msg.role == "user") "user" else "model"
                    val parts = JSONArray()
                    val base64Img = if (role == "user" && provider.supportsVision) encodeImageBase64(msg.attachmentPath) else null
                    if (base64Img != null) {
                        parts.put(JSONObject().apply {
                            put("inline_data", JSONObject().apply {
                                put("mime_type", "image/jpeg")
                                put("data", base64Img)
                            })
                        })
                    }
                    parts.put(JSONObject().put("text", msg.content.ifBlank { "Analyze this frame." }))
                    contents.put(JSONObject().apply {
                        put("role", role)
                        put("parts", parts)
                    })
                }
                val body = JSONObject().apply {
                    put("system_instruction", JSONObject().apply {
                        put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                    })
                    put("contents", contents)
                }
                Request.Builder()
                    .url("$base/models/$cleanModel:streamGenerateContent?alt=sse")
                    .post(body.toString().toRequestBody(jsonMediaType))
                    .header("x-goog-api-key", cleanKey)
                    .header("Accept", "text/event-stream")
                    .build()
            }

            else -> {
                val url = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
                val messages = JSONArray().put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                cleanHistory.forEach { msg ->
                    val role = if (msg.role == "user") "user" else "assistant"
                    val base64Img = if (role == "user" && provider.supportsVision) encodeImageBase64(msg.attachmentPath) else null
                    if (base64Img != null) {
                        val content = JSONArray()
                            .put(JSONObject().apply {
                                put("type", "text")
                                put("text", msg.content.ifBlank { "Analyze this frame." })
                            })
                            .put(JSONObject().apply {
                                put("type", "image_url")
                                put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$base64Img"))
                            })
                        messages.put(JSONObject().apply {
                            put("role", role)
                            put("content", content)
                        })
                    } else {
                        messages.put(JSONObject().apply {
                            put("role", role)
                            put("content", msg.content)
                        })
                    }
                }
                val body = JSONObject().apply {
                    put("model", cleanModel)
                    put("stream", true)
                    put("messages", messages)
                }
                Request.Builder()
                    .url(url)
                    .post(body.toString().toRequestBody(jsonMediaType))
                    .header("Accept", "text/event-stream")
                    .apply {
                        if (cleanKey.isNotEmpty()) header("Authorization", "Bearer $cleanKey")
                        if (provider.id == "openrouter") {
                            header("HTTP-Referer", "https://flipaclip.ai")
                            header("X-Title", "Flipaclip AI")
                        }
                    }
                    .build()
            }
        }
    }

    private fun parseSseDelta(protocol: String, jsonLine: String): String? {
        return runCatching {
            val obj = JSONObject(jsonLine)
            when (protocol) {
                AiProtocol.ANTHROPIC -> {
                    val type = obj.optString("type")
                    if (type == "content_block_delta") {
                        obj.optJSONObject("delta")?.optString("text")
                    } else {
                        null
                    }
                }
                AiProtocol.GEMINI -> {
                    val candidates = obj.optJSONArray("candidates") ?: return null
                    val parts = candidates.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts") ?: return null
                    buildString {
                        for (i in 0 until parts.length()) {
                            append(parts.optJSONObject(i)?.optString("text").orEmpty())
                        }
                    }
                }
                else -> {
                    val choices = obj.optJSONArray("choices") ?: return null
                    val delta = choices.optJSONObject(0)?.optJSONObject("delta") ?: return null
                    delta.optString("content").ifEmpty {
                        // Ignore internal reasoning tokens if empty, return nothing unless text emitted
                        ""
                    }
                }
            }
        }.getOrNull()
    }

    private fun extractErrorMessage(body: String): String {
        if (body.isBlank()) return ""
        return runCatching {
            val obj = JSONObject(body)
            val errObj = obj.optJSONObject("error")
            errObj?.optString("message")?.takeIf { it.isNotBlank() }
                ?: obj.optString("message").takeIf { it.isNotBlank() }
                ?: body.take(180)
        }.getOrDefault(body.take(180))
    }

    private fun encodeImageBase64(path: String?): String? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val original = BitmapFactory.decodeFile(file.absolutePath) ?: return null
            val maxDim = 960f
            val scale = minOf(1f, maxDim / maxOf(original.width, original.height))
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    original,
                    (original.width * scale).roundToInt().coerceAtLeast(32),
                    (original.height * scale).roundToInt().coerceAtLeast(32),
                    true
                )
            } else {
                original
            }
            val bos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, bos)
            if (scaled !== original) scaled.recycle()
            original.recycle()
            Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
        }.getOrNull()
    }

    companion object {
        /**
         * Strips invisible Unicode bidi/zero-width/BOM characters (such as U+200E, U+200F, U+200B, U+FEFF),
         * control characters, and whitespace that break HTTP Authorization headers on Android paste.
         */
        fun sanitizeApiKey(raw: String?): String = raw.orEmpty().filter { it.code in 0x21..0x7E }

        /**
         * Strips whitespace and invisible non-ASCII control/bidi characters from URLs and model IDs.
         */
        fun sanitizeToken(raw: String?): String = raw.orEmpty().filter { it.code in 0x21..0x7E }
    }
}
