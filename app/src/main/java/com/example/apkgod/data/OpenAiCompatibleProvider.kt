package com.example.apkgod.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Result of compacting a conversation to fit within a provider's prompt-token limit.
 */
data class CompactedPrompt(
    val systemInstruction: String?,
    val history: List<Message>,
    val prompt: String
)

/**
 * OpenAI-compatible Chat Completions provider backing Groq, OpenRouter, and OpenAI.
 */
class OpenAiCompatibleProvider(
    private val providerName: String,
    private val baseUrl: String,
    private val apiKey: String,
    private val model: String,
    private val systemInstruction: String? = null,
    private val temperature: Float = 0.7f,
    private val maxTokens: Int = 8192,
    private val topP: Float = 0.95f,
    private val extraHeaders: Map<String, String> = emptyMap(),
    private val providerType: ProviderType = ProviderType.OPENAI
) : AiProvider {

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(300, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private fun endpointUrl(): String {
        val trimmed = baseUrl.trim().trimEnd('/')
        return if (trimmed.endsWith("/chat/completions")) trimmed else "$trimmed/chat/completions"
    }

    private fun buildPayload(
        prompt: String,
        history: List<Message>,
        effectiveSystem: String?,
        stream: Boolean,
        effectiveMaxTokens: Int
    ): JSONObject {
        val messages = JSONArray()
        if (!effectiveSystem.isNullOrBlank()) {
            messages.put(
                JSONObject().apply {
                    put("role", "system")
                    put("content", effectiveSystem)
                }
            )
        }
        history.forEach { msg ->
            messages.put(
                JSONObject().apply {
                    put("role", if (msg.isUser) "user" else "assistant")
                    put("content", msg.text)
                }
            )
        }
        messages.put(
            JSONObject().apply {
                put("role", "user")
                put("content", prompt)
            }
        )
        return JSONObject().apply {
            put("model", model.trim())
            put("messages", messages)
            put("temperature", temperature.toDouble())
            put("top_p", topP.toDouble())
            put("max_tokens", effectiveMaxTokens.coerceAtLeast(256))
            put("stream", stream)
            if (stream) {
                put("stream_options", JSONObject().put("include_usage", true))
            }
        }
    }

    private fun buildRequest(payload: JSONObject, stream: Boolean): Request {
        val builder = Request.Builder()
            .url(endpointUrl())
            .addHeader("Authorization", "Bearer ${apiKey.trim()}")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
        if (stream) {
            builder.addHeader("Accept", "text/event-stream")
        }
        extraHeaders.forEach { (key, value) ->
            if (key.isNotBlank() && value.isNotBlank()) {
                builder.addHeader(key, value)
            }
        }
        return builder.build()
    }

    private fun estimatePromptTokens(effectiveSystem: String?, history: List<Message>, prompt: String): Int {
        val combined = buildString {
            if (!effectiveSystem.isNullOrBlank()) append(effectiveSystem).append('\n')
            history.forEach { append(it.text).append('\n') }
            append(prompt)
        }
        return ApiPricingCatalog.estimateTokens(combined)
    }

    override suspend fun sendMessage(prompt: String, history: List<Message>): String =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank()) {
                throw MissingApiKeyException("Please add your $providerName API key in Settings.")
            }

            var currentSystem = systemInstruction
            var currentHistory = history
            var currentPrompt = prompt
            var currentMaxTokens = maxTokens.coerceAtLeast(256)
            var compactedOnce = false

            while (true) {
                val estimatedInputTokens = estimatePromptTokens(currentSystem, currentHistory, currentPrompt)
                val decision = ApiUsageRegistry.tracker.checkRateLimit(providerType, estimatedInputTokens)
                if (!decision.allowed) {
                    throw ApiHttpException(
                        429,
                        decision.reason ?: "$providerName rate limit reached. Please wait ${decision.retryAfterSeconds}s."
                    )
                }

                val payload = buildPayload(currentPrompt, currentHistory, currentSystem, stream = false, currentMaxTokens)
                val request = buildRequest(payload, stream = false)
                val startedAtMs = System.currentTimeMillis()

                try {
                    return@withContext executeCancellableCall(client.newCall(request)) { response, _ ->
                        val latencyMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
                        val bodyText = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            if (response.code == 429) {
                                val retrySec = response.header("Retry-After")?.toIntOrNull() ?: 30
                                ApiUsageRegistry.tracker.recordRateLimitHit(providerType, model, retrySec)
                            }
                            throw ApiHttpException(
                                response.code,
                                extractApiError(bodyText) ?: "$providerName API error (${response.code}): $bodyText"
                            )
                        }
                        val root = JSONObject(bodyText)
                        val choices = root.optJSONArray("choices")
                        val content = choices?.optJSONObject(0)
                            ?.optJSONObject("message")
                            ?.optString("content")
                            .orEmpty()
                        if (content.isBlank()) {
                            throw IOException("$providerName returned an empty response.")
                        }
                        val usage = root.optJSONObject("usage")
                        val exactIn = usage?.optInt("prompt_tokens", -1)?.takeIf { it >= 0 }
                        val exactOut = usage?.optInt("completion_tokens", -1)?.takeIf { it >= 0 }
                        ApiUsageRegistry.tracker.recordUsage(
                            provider = providerType,
                            model = model,
                            inputTokens = exactIn ?: estimatedInputTokens,
                            outputTokens = exactOut ?: ApiPricingCatalog.estimateTokens(content),
                            isExact = exactIn != null && exactOut != null,
                            latencyMs = latencyMs
                        )
                        content
                    }
                } catch (e: ApiHttpException) {
                    val promptLimit = extractPromptTokenLimit(e.message.orEmpty())
                    if (!compactedOnce && promptLimit != null && (e.statusCode == 400 || e.statusCode == 413)) {
                        val compacted = compactConversationForPromptLimit(
                            systemInstruction = currentSystem,
                            history = currentHistory,
                            prompt = currentPrompt,
                            promptTokenLimit = promptLimit
                        )
                        if (compacted != null) {
                            compactedOnce = true
                            currentSystem = compacted.systemInstruction
                            currentHistory = compacted.history
                            currentPrompt = compacted.prompt
                            continue
                        }
                    }
                    throw e
                }
            }
            @Suppress("UNREACHABLE_CODE")
            ""
        }

    override suspend fun streamMessage(
        prompt: String,
        history: List<Message>,
        onToken: (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            throw MissingApiKeyException("Please add your $providerName API key in Settings.")
        }

        var currentSystem = systemInstruction
        var currentHistory = history
        var currentPrompt = prompt
        var compactedOnce = false

        while (true) {
            val estimatedInputTokens = estimatePromptTokens(currentSystem, currentHistory, currentPrompt)
            val decision = ApiUsageRegistry.tracker.checkRateLimit(providerType, estimatedInputTokens)
            if (!decision.allowed) {
                throw ApiHttpException(
                    429,
                    decision.reason ?: "$providerName rate limit reached. Please wait ${decision.retryAfterSeconds}s."
                )
            }

            val payload = buildPayload(currentPrompt, currentHistory, currentSystem, stream = true, maxTokens.coerceAtLeast(256))
            val request = buildRequest(payload, stream = true)
            val startedAtMs = System.currentTimeMillis()
            val collected = StringBuilder()
            var exactPromptTokens: Int? = null
            var exactOutputTokens: Int? = null

            try {
                executeCancellableCall(client.newCall(request)) { response, _ ->
                    if (!response.isSuccessful) {
                        val errBody = response.body?.string().orEmpty()
                        if (response.code == 429) {
                            val retrySec = response.header("Retry-After")?.toIntOrNull() ?: 30
                            ApiUsageRegistry.tracker.recordRateLimitHit(providerType, model, retrySec)
                        }
                        throw ApiHttpException(
                            response.code,
                            extractApiError(errBody) ?: "$providerName API error (${response.code}): $errBody"
                        )
                    }
                    val body = response.body ?: throw IOException("$providerName stream returned empty body.")
                    val source = body.source()
                    while (!source.exhausted()) {
                        val line = source.readUtf8Line() ?: break
                        val trimmed = line.trim()
                        if (!trimmed.startsWith("data:")) continue
                        val data = trimmed.removePrefix("data:").trim()
                        if (data.isEmpty() || data == "[DONE]") continue
                        val chunk = runCatching { JSONObject(data) }.getOrNull() ?: continue
                        chunk.optJSONObject("usage")?.let { usage ->
                            usage.optInt("prompt_tokens", -1).takeIf { it >= 0 }?.let { exactPromptTokens = it }
                            usage.optInt("completion_tokens", -1).takeIf { it >= 0 }?.let { exactOutputTokens = it }
                        }
                        val delta = chunk.optJSONArray("choices")
                            ?.optJSONObject(0)
                            ?.optJSONObject("delta")
                            ?.optString("content")
                            .orEmpty()
                        if (delta.isNotEmpty()) {
                            collected.append(delta)
                            onToken(delta)
                        }
                    }
                }
                if (collected.isEmpty()) {
                    throw IOException("$providerName returned an empty streamed response.")
                }
                val latencyMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
                ApiUsageRegistry.tracker.recordUsage(
                    provider = providerType,
                    model = model,
                    inputTokens = exactPromptTokens ?: estimatedInputTokens,
                    outputTokens = exactOutputTokens ?: ApiPricingCatalog.estimateTokens(collected.toString()),
                    isExact = exactPromptTokens != null && exactOutputTokens != null,
                    latencyMs = latencyMs
                )
                return@withContext
            } catch (e: ApiHttpException) {
                val promptLimit = extractPromptTokenLimit(e.message.orEmpty())
                if (collected.isEmpty() && !compactedOnce && promptLimit != null && (e.statusCode == 400 || e.statusCode == 413)) {
                    val compacted = compactConversationForPromptLimit(
                        systemInstruction = currentSystem,
                        history = currentHistory,
                        prompt = currentPrompt,
                        promptTokenLimit = promptLimit
                    )
                    if (compacted != null) {
                        compactedOnce = true
                        currentSystem = compacted.systemInstruction
                        currentHistory = compacted.history
                        currentPrompt = compacted.prompt
                        continue
                    }
                }
                throw e
            }
        }
    }

    companion object {
        private const val SNAPSHOT_MARKER = "Current project files for reference:"
        private val TOKEN_LIMIT_REGEX = Regex("""limit\s*(?:is|of)?\s*(\d{3,6})""", RegexOption.IGNORE_CASE)

        fun extractPromptTokenLimit(errorMessage: String): Int? =
            TOKEN_LIMIT_REGEX.find(errorMessage)?.groupValues?.getOrNull(1)?.toIntOrNull()

        /**
         * Compacts history and trims the project snapshot section while preserving any custom
         * system instructions placed before the snapshot marker.
         */
        fun compactConversationForPromptLimit(
            systemInstruction: String?,
            history: List<Message>,
            prompt: String,
            promptTokenLimit: Int
        ): CompactedPrompt? {
            if (promptTokenLimit <= 0) return null
            val budgetChars = (promptTokenLimit * 3.2).toInt().coerceAtLeast(600)
            val promptReserve = prompt.length.coerceAtMost(budgetChars / 2)
            val remainingForContext = (budgetChars - promptReserve).coerceAtLeast(240)

            val compactedSystem = systemInstruction?.let { raw ->
                val markerIdx = raw.indexOf(SNAPSHOT_MARKER)
                if (markerIdx >= 0) {
                    val header = raw.substring(0, markerIdx).trimEnd()
                    val snapshot = raw.substring(markerIdx + SNAPSHOT_MARKER.length)
                    val allowedSnapshot = (remainingForContext - header.length - SNAPSHOT_MARKER.length - 64)
                        .coerceAtLeast(0)
                    if (allowedSnapshot <= 80) {
                        "$header\n$SNAPSHOT_MARKER\n[Snapshot trimmed to fit token limit]"
                    } else if (snapshot.length > allowedSnapshot) {
                        "$header\n$SNAPSHOT_MARKER\n${snapshot.take(allowedSnapshot)}\n[...trimmed...]"
                    } else {
                        raw
                    }
                } else if (raw.length > remainingForContext) {
                    raw.take(remainingForContext)
                } else {
                    raw
                }
            }

            val historyBudget = (remainingForContext - (compactedSystem?.length ?: 0)).coerceAtLeast(0)
            val keptHistory = mutableListOf<Message>()
            var used = 0
            for (msg in history.asReversed()) {
                val len = msg.text.length
                if (used + len > historyBudget && keptHistory.isNotEmpty()) break
                if (len <= historyBudget) {
                    keptHistory.add(0, msg)
                    used += len
                }
            }

            val changed = compactedSystem != systemInstruction || keptHistory.size != history.size
            return if (changed) {
                CompactedPrompt(
                    systemInstruction = compactedSystem,
                    history = keptHistory,
                    prompt = prompt
                )
            } else {
                null
            }
        }
    }
}
