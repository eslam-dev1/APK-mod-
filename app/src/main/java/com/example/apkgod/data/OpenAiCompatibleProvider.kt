package com.example.apkgod.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

open class OpenAiCompatibleProvider(
    private val providerName: String,
    private val baseUrl: String,
    private val apiKey: String,
    private val model: String,
    private val systemInstruction: String? = null,
    private val temperature: Float = 0.7f,
    private val maxTokens: Int = 8192,
    private val topP: Float = 0.95f,
    private val requireApiKey: Boolean = true,
    private val extraHeaders: Map<String, String> = emptyMap(),
    private val client: OkHttpClient = AiHttpClient.instance,
    providerType: ProviderType? = null
) : AiProvider {

    private val trackedProviderType: ProviderType? = providerType ?: when {
        providerName.equals("groq", ignoreCase = true) -> ProviderType.GROQ
        providerName.equals("openrouter", ignoreCase = true) -> ProviderType.OPENROUTER
        providerName.equals("gemini", ignoreCase = true) -> ProviderType.GEMINI
        else -> null
    }

    private fun estimatePromptTokens(
        prompt: String,
        history: List<Message>,
        effectiveSystemInstruction: String?
    ): Int {
        val text = buildString {
            if (!effectiveSystemInstruction.isNullOrBlank()) append(effectiveSystemInstruction).append('\n')
            history.forEach { append(it.text).append('\n') }
            append(prompt)
        }
        return ApiPricingCatalog.estimateTokens(text)
    }

    private fun parseOpenAiUsage(obj: JsonObject?): Pair<Int?, Int?> {
        val usage = obj?.get("usage") as? JsonObject ?: return null to null
        val promptTokens = (usage["prompt_tokens"] as? JsonPrimitive)?.intOrNull
        val completionTokens = (usage["completion_tokens"] as? JsonPrimitive)?.intOrNull
        return promptTokens to completionTokens
    }

    private fun buildRequestBody(
        prompt: String,
        history: List<Message>,
        stream: Boolean,
        effectiveMaxTokens: Int = maxTokens,
        effectiveSystemInstruction: String? = systemInstruction
    ): JsonObject {
        val effectiveModel = model.trim()
        if (effectiveModel.isEmpty()) {
            throw IllegalStateException("Model name is missing for $providerName. Check Settings.")
        }

        return buildJsonObject {
            put("model", effectiveModel)
            putJsonArray("messages") {
                if (!effectiveSystemInstruction.isNullOrBlank()) {
                    addJsonObject {
                        put("role", "system")
                        put("content", effectiveSystemInstruction)
                    }
                }
                history.forEach { msg ->
                    addJsonObject {
                        put("role", if (msg.isUser) "user" else "assistant")
                        put("content", msg.text)
                    }
                }
                addJsonObject {
                    put("role", "user")
                    put("content", prompt)
                }
            }
            put("temperature", temperature.coerceIn(0f, 1f).toDouble())
            put("max_tokens", effectiveMaxTokens.coerceIn(128, 16384))
            put("top_p", topP.coerceIn(0f, 1f).toDouble())
            if (stream) {
                put("stream", true)
            }
        }
    }

    override suspend fun sendMessage(
        prompt: String,
        history: List<Message>
    ): String {
        var currentMaxTokens = maxTokens.coerceIn(128, 16384)
        var currentSystem = systemInstruction
        var currentHistory = history
        var currentPrompt = prompt

        var attempt = 0
        while (true) {
            try {
                return sendMessageWithMaxTokens(
                    prompt = currentPrompt,
                    history = currentHistory,
                    effectiveMaxTokens = currentMaxTokens,
                    effectiveSystemInstruction = currentSystem
                )
            } catch (e: ApiHttpException) {
                if (attempt >= 2) throw enrichCreditErrorIfNeeded(e)
                attempt++
                val msg = e.message.orEmpty()
                val retryMaxTokens = resolveRetryMaxTokens(
                    statusCode = e.statusCode,
                    errorMessage = msg,
                    requestedMaxTokens = currentMaxTokens
                )
                val promptLimit = extractPromptTokenLimit(msg)
                if (retryMaxTokens == null && promptLimit == null) {
                    throw enrichCreditErrorIfNeeded(e)
                }
                if (retryMaxTokens != null) {
                    currentMaxTokens = retryMaxTokens
                }
                if (promptLimit != null) {
                    val compacted = compactConversationForPromptLimit(
                        systemInstruction = currentSystem,
                        history = currentHistory,
                        prompt = currentPrompt,
                        promptTokenLimit = promptLimit
                    ) ?: throw enrichCreditErrorIfNeeded(e)
                    currentSystem = compacted.systemInstruction
                    currentHistory = compacted.history
                    currentPrompt = compacted.prompt
                }
            }
        }
    }

    private suspend fun sendMessageWithMaxTokens(
        prompt: String,
        history: List<Message>,
        effectiveMaxTokens: Int,
        effectiveSystemInstruction: String? = systemInstruction
    ): String = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (requireApiKey && cleanKey.isEmpty()) throw MissingApiKeyException()

        val endpoint = resolveChatCompletionsUrl(baseUrl)
        val bodyJson = buildRequestBody(
            prompt = prompt,
            history = history,
            stream = false,
            effectiveMaxTokens = effectiveMaxTokens,
            effectiveSystemInstruction = effectiveSystemInstruction
        )

        val estimatedInputTokens = estimatePromptTokens(prompt, history, effectiveSystemInstruction)
        trackedProviderType?.let { pType ->
            val decision = ApiUsageRegistry.tracker.checkRateLimit(pType, estimatedInputTokens)
            if (!decision.allowed) {
                throw ApiHttpException(429, decision.reason ?: "$providerName rate limit reached. Wait ${decision.retryAfterSeconds}s.")
            }
        }

        val requestBuilder = Request.Builder()
            .url(endpoint)
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))

        if (cleanKey.isNotEmpty()) {
            requestBuilder.addHeader("Authorization", "Bearer $cleanKey")
        }
        extraHeaders.forEach { (k, v) -> requestBuilder.addHeader(k, v) }

        val startedAtMs = System.currentTimeMillis()
        executeCancellableCall(client.newCall(requestBuilder.build())) { response, _ ->
            val latencyMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (response.code == 429) {
                    val retrySec = response.header("Retry-After")?.toIntOrNull() ?: 30
                    trackedProviderType?.let { ApiUsageRegistry.tracker.recordRateLimitHit(it, model, retrySec) }
                }
                val errorMessage = extractApiError(rawBody) ?: "HTTP ${response.code} ${response.message}"
                throw ApiHttpException(response.code, "$providerName API error: $errorMessage")
            }

            val json = runCatching { AppJson.parseToJsonElement(rawBody) as? JsonObject }.getOrNull()
                ?: throw IOException("$providerName returned an invalid response.")
            extractApiError(json)?.let { err ->
                throw ApiHttpException(response.code, "$providerName API error: $err")
            }

            val choices = json["choices"] as? JsonArray
            val firstChoice = choices?.firstOrNull() as? JsonObject
            val messageObj = firstChoice?.get("message") as? JsonObject
            val content = messageObj.optCleanString("content").trim()
            if (content.isNotEmpty()) {
                trackedProviderType?.let { pType ->
                    val (exactIn, exactOut) = parseOpenAiUsage(json)
                    ApiUsageRegistry.tracker.recordUsage(
                        provider = pType,
                        model = model,
                        inputTokens = exactIn ?: estimatedInputTokens,
                        outputTokens = exactOut ?: ApiPricingCatalog.estimateTokens(content),
                        isExact = exactIn != null && exactOut != null,
                        latencyMs = latencyMs
                    )
                }
                return@executeCancellableCall content
            }

            val finishReason = firstChoice.optCleanString("finish_reason")
            val reasoning = messageObj.optCleanString("reasoning")
                .ifBlank { messageObj.optCleanString("reasoning_content") }
                .trim()
            if (finishReason == "length" && reasoning.isNotEmpty()) {
                throw IOException(
                    "$providerName reached max tokens while reasoning before generating output. Increase Max Tokens or switch models in Settings."
                )
            }
            if (finishReason.isNotBlank()) {
                throw IOException("$providerName returned an empty response (finish_reason: $finishReason).")
            }
            throw IOException("$providerName returned an empty response.")
        }
    }

    override suspend fun streamMessage(
        prompt: String,
        history: List<Message>,
        onToken: (String) -> Unit
    ) {
        var currentMaxTokens = maxTokens.coerceIn(128, 16384)
        var currentSystem = systemInstruction
        var currentHistory = history
        var currentPrompt = prompt

        var attempt = 0
        while (true) {
            var emittedBeforeFailure = false
            try {
                streamMessageWithMaxTokens(
                    prompt = currentPrompt,
                    history = currentHistory,
                    effectiveMaxTokens = currentMaxTokens,
                    effectiveSystemInstruction = currentSystem,
                    onToken = { token ->
                        emittedBeforeFailure = true
                        onToken(token)
                    }
                )
                return
            } catch (e: ApiHttpException) {
                if (emittedBeforeFailure || attempt >= 2) throw enrichCreditErrorIfNeeded(e)
                attempt++
                val msg = e.message.orEmpty()
                val retryMaxTokens = resolveRetryMaxTokens(
                    statusCode = e.statusCode,
                    errorMessage = msg,
                    requestedMaxTokens = currentMaxTokens
                )
                val promptLimit = extractPromptTokenLimit(msg)
                if (retryMaxTokens == null && promptLimit == null) {
                    throw enrichCreditErrorIfNeeded(e)
                }
                if (retryMaxTokens != null) {
                    currentMaxTokens = retryMaxTokens
                }
                if (promptLimit != null) {
                    val compacted = compactConversationForPromptLimit(
                        systemInstruction = currentSystem,
                        history = currentHistory,
                        prompt = currentPrompt,
                        promptTokenLimit = promptLimit
                    ) ?: throw enrichCreditErrorIfNeeded(e)
                    currentSystem = compacted.systemInstruction
                    currentHistory = compacted.history
                    currentPrompt = compacted.prompt
                }
            }
        }
    }

    private suspend fun streamMessageWithMaxTokens(
        prompt: String,
        history: List<Message>,
        effectiveMaxTokens: Int,
        effectiveSystemInstruction: String? = systemInstruction,
        onToken: (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (requireApiKey && cleanKey.isEmpty()) throw MissingApiKeyException()

        val endpoint = resolveChatCompletionsUrl(baseUrl)
        val bodyJson = buildRequestBody(
            prompt = prompt,
            history = history,
            stream = true,
            effectiveMaxTokens = effectiveMaxTokens,
            effectiveSystemInstruction = effectiveSystemInstruction
        )

        val estimatedInputTokens = estimatePromptTokens(prompt, history, effectiveSystemInstruction)
        trackedProviderType?.let { pType ->
            val decision = ApiUsageRegistry.tracker.checkRateLimit(pType, estimatedInputTokens)
            if (!decision.allowed) {
                throw ApiHttpException(429, decision.reason ?: "$providerName rate limit reached. Wait ${decision.retryAfterSeconds}s.")
            }
        }

        val requestBuilder = Request.Builder()
            .url(endpoint)
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "text/event-stream")
            .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))

        if (cleanKey.isNotEmpty()) {
            requestBuilder.addHeader("Authorization", "Bearer $cleanKey")
        }
        extraHeaders.forEach { (k, v) -> requestBuilder.addHeader(k, v) }

        var streamError: String? = null
        var lastFinishReason = ""
        var sawReasoningOnly = false
        var streamedChars = 0
        var lastProgressEmitMs = 0L
        var exactUsageIn: Int? = null
        var exactUsageOut: Int? = null
        val startedAtMs = System.currentTimeMillis()
        val streamSessionId = trackedProviderType?.let { ApiUsageRegistry.tracker.startStreamSession(it, model) }

        val emittedAny = try {
            executeCancellableCall(client.newCall(requestBuilder.build())) { response, ctx ->
                if (!response.isSuccessful) {
                    if (response.code == 429) {
                        val retrySec = response.header("Retry-After")?.toIntOrNull() ?: 30
                        trackedProviderType?.let { ApiUsageRegistry.tracker.recordRateLimitHit(it, model, retrySec) }
                    }
                    val rawBody = response.body?.string().orEmpty()
                    val errorMessage = extractApiError(rawBody) ?: "HTTP ${response.code} ${response.message}"
                    throw ApiHttpException(response.code, "$providerName API error: $errorMessage")
                }

                val body = response.body ?: return@executeCancellableCall false
                var emitted = false
                val nonSseBuffer = StringBuilder()
                body.byteStream().bufferedReader().use { reader ->
                    while (true) {
                        ctx.ensureActive()
                        val line = reader.readLine() ?: break
                        val trimmed = line.trim()
                        if (trimmed.isEmpty()) continue
                        if (trimmed.startsWith("data:")) {
                            val payload = trimmed.removePrefix("data:").trim()
                            if (payload == "[DONE]") break
                            if (payload.isEmpty()) continue
                            val obj = runCatching {
                                AppJson.parseToJsonElement(payload) as? JsonObject
                            }.getOrNull() ?: continue
                            val chunkErr = extractApiError(obj)
                            if (chunkErr != null) {
                                streamError = chunkErr
                                break
                            }
                            val (uIn, uOut) = parseOpenAiUsage(obj)
                            if (uIn != null) exactUsageIn = uIn
                            if (uOut != null) exactUsageOut = uOut

                            val choice = (obj["choices"] as? JsonArray)?.firstOrNull() as? JsonObject
                            val finishReason = choice.optCleanString("finish_reason")
                            if (finishReason.isNotBlank()) {
                                lastFinishReason = finishReason
                            }
                            val deltaObj = choice?.get("delta") as? JsonObject
                            val messageObj = choice?.get("message") as? JsonObject
                            val delta = deltaObj.optCleanString("content").ifEmpty {
                                messageObj.optCleanString("content")
                            }
                            if (delta.isNotEmpty()) {
                                emitted = true
                                streamedChars += delta.length
                                val now = System.currentTimeMillis()
                                if (streamSessionId != null && now - lastProgressEmitMs >= 250L) {
                                    lastProgressEmitMs = now
                                    ApiUsageRegistry.tracker.updateStreamProgress(
                                        streamSessionId,
                                        ((streamedChars + 3) / 4).coerceAtLeast(1)
                                    )
                                }
                                onToken(delta)
                            } else {
                                val reasoningChunk = deltaObj.optCleanString("reasoning")
                                    .ifEmpty { deltaObj.optCleanString("reasoning_content") }
                                    .ifEmpty { messageObj.optCleanString("reasoning") }
                                    .ifEmpty { messageObj.optCleanString("reasoning_content") }
                                if (reasoningChunk.isNotEmpty()) {
                                    sawReasoningOnly = true
                                }
                            }
                        } else if (!emitted) {
                            nonSseBuffer.append(line).append('\n')
                        }
                    }
                }

                if (!emitted && streamError == null && nonSseBuffer.isNotBlank()) {
                    val fallbackJson = runCatching {
                        AppJson.parseToJsonElement(nonSseBuffer.toString()) as? JsonObject
                    }.getOrNull()
                    val fallbackErr = extractApiError(fallbackJson)
                    if (fallbackErr != null) {
                        streamError = fallbackErr
                    } else if (fallbackJson != null) {
                        val (uIn, uOut) = parseOpenAiUsage(fallbackJson)
                        if (uIn != null) exactUsageIn = uIn
                        if (uOut != null) exactUsageOut = uOut
                        val choice = (fallbackJson["choices"] as? JsonArray)?.firstOrNull() as? JsonObject
                        val finishReason = choice.optCleanString("finish_reason")
                        if (finishReason.isNotBlank()) {
                            lastFinishReason = finishReason
                        }
                        val fallbackContent = (choice?.get("message") as? JsonObject).optCleanString("content")
                        if (fallbackContent.isNotEmpty()) {
                            emitted = true
                            streamedChars += fallbackContent.length
                            onToken(fallbackContent)
                        }
                    }
                }
                emitted
            }
        } finally {
            streamSessionId?.let { ApiUsageRegistry.tracker.finishStreamSession(it) }
        }

        if (emittedAny) {
            val latencyMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
            trackedProviderType?.let { pType ->
                val estOut = ((streamedChars + 3) / 4).coerceAtLeast(1)
                ApiUsageRegistry.tracker.recordUsage(
                    provider = pType,
                    model = model,
                    inputTokens = exactUsageIn ?: estimatedInputTokens,
                    outputTokens = exactUsageOut ?: estOut,
                    isExact = exactUsageIn != null && exactUsageOut != null,
                    latencyMs = latencyMs
                )
            }
        }

        if (!emittedAny) {
            streamError?.let { err ->
                val inferredStatus = if (err.contains("afford", ignoreCase = true) || err.contains("credits", ignoreCase = true)) 402 else 500
                throw ApiHttpException(inferredStatus, "$providerName API error: $err")
            }
            if (lastFinishReason == "length" && sawReasoningOnly) {
                throw IOException(
                    "$providerName reached max tokens while reasoning before generating output. Increase Max Tokens or switch models in Settings."
                )
            }
            val fallbackText = sendMessageWithMaxTokens(
                prompt = prompt,
                history = history,
                effectiveMaxTokens = effectiveMaxTokens,
                effectiveSystemInstruction = effectiveSystemInstruction
            )
            if (fallbackText.isNotEmpty()) {
                onToken(fallbackText)
            } else {
                throw IOException("$providerName returned an empty stream response.")
            }
        }
    }

    private fun enrichCreditErrorIfNeeded(error: ApiHttpException): ApiHttpException {
        val msg = error.message.orEmpty()
        val promptLimit = extractPromptTokenLimit(msg)
        if (promptLimit != null) {
            return ApiHttpException(
                error.statusCode,
                "$providerName prompt exceeded the $promptLimit-token credit/context limit even after compacting history. Start a New Chat, switch to a ':free' model, or add credits in Settings."
            )
        }
        val affordable = extractAffordableMaxTokens(msg)
        if (error.statusCode == 402 || msg.contains("more credits", ignoreCase = true)) {
            val hint = if (affordable != null && affordable < MIN_RETRYABLE_MAX_TOKENS) {
                "$providerName credits are nearly exhausted (only $affordable tokens affordable). Switch to a ':free' model, add credits, or choose another provider in Settings."
            } else {
                "$msg Try lowering Max Tokens in Settings or switching to a ':free' model."
            }
            return ApiHttpException(error.statusCode, hint)
        }
        return error
    }

    private fun resolveChatCompletionsUrl(rawBaseUrl: String): String {
        val trimmed = rawBaseUrl.trim().trimEnd('/')
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            throw IllegalArgumentException("Invalid base URL '$rawBaseUrl'. Must start with http:// or https://")
        }
        return if (trimmed.endsWith("/chat/completions")) {
            trimmed
        } else {
            "$trimmed/chat/completions"
        }
    }

    internal data class CompactedConversation(
        val systemInstruction: String?,
        val history: List<Message>,
        val prompt: String
    )

    companion object {
        private const val MIN_RETRYABLE_MAX_TOKENS = 128
        private const val MIN_RETRYABLE_PROMPT_TOKENS = 400
        private const val SNAPSHOT_MARKER = "Current project files for reference:"

        private val AFFORDABLE_TOKEN_PATTERNS = listOf(
            Regex("""can\s+only\s+afford\s+[`"']?(\d+)[`"']?""", RegexOption.IGNORE_CASE),
            Regex("""can\s+afford\s+(?:up\s+to\s+)?[`"']?(\d+)[`"']?""", RegexOption.IGNORE_CASE),
            Regex("""less\s+than\s+or\s+equal\s+to\s+[`"']?(\d+)[`"']?""", RegexOption.IGNORE_CASE),
            Regex("""must\s+not\s+exceed\s+[`"']?(\d+)[`"']?""", RegexOption.IGNORE_CASE),
            Regex("""(?:cannot|can't)\s+exceed\s+[`"']?(\d+)[`"']?""", RegexOption.IGNORE_CASE),
            Regex("""(?:at\s+most|capped\s+at|up\s+to)\s+[`"']?(\d+)[`"']?""", RegexOption.IGNORE_CASE),
            Regex("""max(?:_tokens)?\s*(?:must\s+be\s*)?<=\s*[`"']?(\d+)[`"']?""", RegexOption.IGNORE_CASE)
        )

        private val PROMPT_LIMIT_PATTERNS = listOf(
            Regex("""prompt\s+tokens?\s+limit\s+exceeded:\s*\d+\s*>\s*[`"']?(\d+)[`"']?""", RegexOption.IGNORE_CASE),
            Regex("""(?:prompt|input)\s+(?:tokens?|length).*?(?:limit(?:\s+of)?|exceeds?|maximum(?:\s+is)?)\s+[`"']?(\d+)[`"']?""", RegexOption.IGNORE_CASE),
            Regex("""maximum\s+context\s+length\s+is\s+[`"']?(\d+)[`"']?\s+tokens?""", RegexOption.IGNORE_CASE)
        )

        internal fun extractAffordableMaxTokens(errorMessage: String): Int? {
            for (pattern in AFFORDABLE_TOKEN_PATTERNS) {
                val match = pattern.find(errorMessage)
                val parsed = match?.groupValues?.getOrNull(1)?.toIntOrNull()
                if (parsed != null && parsed > 0) {
                    return parsed
                }
            }
            return null
        }

        internal fun extractPromptTokenLimit(errorMessage: String): Int? {
            for (pattern in PROMPT_LIMIT_PATTERNS) {
                val match = pattern.find(errorMessage)
                val parsed = match?.groupValues?.getOrNull(1)?.toIntOrNull()
                if (parsed != null && parsed > 0) {
                    return parsed
                }
            }
            return null
        }

        internal fun resolveRetryMaxTokens(
            statusCode: Int,
            errorMessage: String,
            requestedMaxTokens: Int
        ): Int? {
            if (statusCode !in setOf(400, 402, 429) &&
                !errorMessage.contains("afford", ignoreCase = true) &&
                !errorMessage.contains("max_tokens", ignoreCase = true)
            ) {
                return null
            }
            val affordable = extractAffordableMaxTokens(errorMessage) ?: return null
            if (affordable < MIN_RETRYABLE_MAX_TOKENS || affordable >= requestedMaxTokens) {
                return null
            }
            val buffered = if (affordable > 256) affordable - 16 else affordable
            return buffered.coerceIn(MIN_RETRYABLE_MAX_TOKENS, requestedMaxTokens - 1)
        }

        internal fun compactConversationForPromptLimit(
            systemInstruction: String?,
            history: List<Message>,
            prompt: String,
            promptTokenLimit: Int
        ): CompactedConversation? {
            if (promptTokenLimit < MIN_RETRYABLE_PROMPT_TOKENS) return null

            val totalCharBudget = (promptTokenLimit * 2.4).toInt().coerceAtLeast(1_000)
            val originalChars = (systemInstruction?.length ?: 0) +
                history.sumOf { it.text.length } +
                prompt.length

            // Prompt budget gets priority so the user's immediate request isn't lost.
            val promptBudget = (totalCharBudget * 0.45).toInt().coerceAtLeast(600)
            val compactedPrompt = if (prompt.length > promptBudget) {
                prompt.take(promptBudget - 36) + "\n...[truncated for prompt limit]"
            } else {
                prompt
            }

            val remainingAfterPrompt = (totalCharBudget - compactedPrompt.length).coerceAtLeast(400)
            val systemBudget = (remainingAfterPrompt * 0.7).toInt().coerceAtLeast(350)
            val compactedSystem = systemInstruction?.let { sys ->
                if (sys.length <= systemBudget) {
                    sys
                } else {
                    val markerIdx = sys.indexOf(SNAPSHOT_MARKER)
                    if (markerIdx > 0) {
                        val header = sys.substring(0, markerIdx).trimEnd()
                        val remainingForSnapshot = systemBudget - header.length - 80
                        if (remainingForSnapshot > 120) {
                            val snapshot = sys.substring(markerIdx).take(remainingForSnapshot)
                            "$header\n$snapshot\n...[project snapshot truncated for token limit]"
                        } else {
                            header.take(systemBudget)
                        }
                    } else {
                        sys.take(systemBudget)
                    }
                }
            }

            val historyBudget = (totalCharBudget - compactedPrompt.length - (compactedSystem?.length ?: 0))
                .coerceAtLeast(0)
            val compactedHistory = mutableListOf<Message>()
            var usedHistoryChars = 0
            for (msg in history.asReversed()) {
                val trimmed = msg.text.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("Error:", ignoreCase = true)) continue
                val summarizedText = if (!msg.isUser && trimmed.length > 600 && trimmed.contains("\"files\"")) {
                    "[Previous app code update applied — refer to current project files]"
                } else if (trimmed.length > 800) {
                    trimmed.take(760) + "..."
                } else {
                    trimmed
                }
                if (usedHistoryChars + summarizedText.length > historyBudget) {
                    break
                }
                compactedHistory.add(0, msg.copy(text = summarizedText))
                usedHistoryChars += summarizedText.length
            }

            val compactedChars = (compactedSystem?.length ?: 0) +
                compactedHistory.sumOf { it.text.length } +
                compactedPrompt.length
            if (compactedChars >= originalChars && originalChars > totalCharBudget) {
                return null
            }
            return CompactedConversation(
                systemInstruction = compactedSystem,
                history = compactedHistory,
                prompt = compactedPrompt
            )
        }
    }
}
