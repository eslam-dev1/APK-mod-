package com.example.apkgod.data

import android.util.Log
import com.example.BuildConfig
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

private const val TAG = "GeminiProvider"

class GeminiProvider(
    private val apiKey: String = "",
    private val model: String = ProviderType.GEMINI.defaultModel,
    private val systemInstruction: String? = null,
    private val temperature: Float = 0.7f,
    private val maxTokens: Int = 8192,
    private val topP: Float = 0.95f
) : AiProvider {

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(300, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val modelName = model.trim().removePrefix("models/")

    private fun resolveApiKey(): String = apiKey.ifBlank {
        BuildConfig.GEMINI_API_KEY.takeIf {
            it.isNotBlank() &&
                it != "MY_GEMINI_API_KEY" &&
                it != "your_api_key_here" &&
                it != "dummy" &&
                it != "dummy_key"
        } ?: System.getenv("GEMINI_API_KEY") ?: ""
    }

    private fun buildRequestJson(prompt: String, history: List<Message>): JSONObject {
        val contentsArr = JSONArray()
        if (!systemInstruction.isNullOrBlank()) {
            val sysObj = JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", "System Instruction: $systemInstruction")))
            }
            contentsArr.put(sysObj)
        }

        for (m in history) {
            val item = JSONObject().apply {
                put("role", if (m.isUser) "user" else "model")
                put("parts", JSONArray().put(JSONObject().put("text", m.text)))
            }
            contentsArr.put(item)
        }

        val userItem = JSONObject().apply {
            put("role", "user")
            put("parts", JSONArray().put(JSONObject().put("text", prompt)))
        }
        contentsArr.put(userItem)

        return JSONObject().apply {
            put("contents", contentsArr)
            val configObj = JSONObject().apply {
                put("temperature", temperature.toDouble())
                put("topP", topP.toDouble())
                put("maxOutputTokens", maxTokens)
            }
            put("generationConfig", configObj)
        }
    }

    private fun estimatePromptTokens(prompt: String, history: List<Message>): Int {
        val estimatedPromptText = buildString {
            if (!systemInstruction.isNullOrBlank()) append(systemInstruction).append('\n')
            history.forEach { append(it.text).append('\n') }
            append(prompt)
        }
        return ApiPricingCatalog.estimateTokens(estimatedPromptText)
    }

    override suspend fun sendMessage(prompt: String, history: List<Message>): String =
        withContext(Dispatchers.IO) {
            val resolvedKey = resolveApiKey()
            if (resolvedKey.isBlank()) {
                throw IOException("Gemini API key is missing. Please enter your API key in Settings or Secrets panel.")
            }

            val estimatedInputTokens = estimatePromptTokens(prompt, history)
            val decision = ApiUsageRegistry.tracker.checkRateLimit(ProviderType.GEMINI, estimatedInputTokens)
            if (!decision.allowed) {
                throw ApiHttpException(429, decision.reason ?: "Gemini rate limit reached. Please wait ${decision.retryAfterSeconds}s.")
            }

            val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent?key=$resolvedKey"
            val requestBody = buildRequestJson(prompt, history).toString()
                .toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(url)
                .post(requestBody)
                .build()

            val startedAtMs = System.currentTimeMillis()
            executeCancellableCall(client.newCall(request)) { response, _ ->
                val latencyMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
                val responseString = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    if (response.code == 429) {
                        val retrySec = response.header("Retry-After")?.toIntOrNull() ?: 30
                        ApiUsageRegistry.tracker.recordRateLimitHit(ProviderType.GEMINI, modelName, retrySec)
                    }
                    throw ApiHttpException(response.code, "Gemini API error (${response.code}): $responseString")
                }
                val root = JSONObject(responseString)
                val candidates = root.optJSONArray("candidates")
                if (candidates == null || candidates.length() == 0) {
                    throw IOException("Gemini API returned no candidates.")
                }
                val firstCandidate = candidates.getJSONObject(0)
                val contentObj = firstCandidate.optJSONObject("content")
                val parts = contentObj?.optJSONArray("parts")
                val text = parts?.optJSONObject(0)?.optString("text").orEmpty()
                if (text.isBlank()) {
                    throw IOException("Gemini returned empty text response.")
                }
                val usageMeta = root.optJSONObject("usageMetadata")
                val exactPrompt = usageMeta?.optInt("promptTokenCount", -1)?.takeIf { it >= 0 }
                val exactOutput = usageMeta?.optInt("candidatesTokenCount", -1)?.takeIf { it >= 0 }
                val isExact = exactPrompt != null && exactOutput != null
                ApiUsageRegistry.tracker.recordUsage(
                    provider = ProviderType.GEMINI,
                    model = modelName,
                    inputTokens = exactPrompt ?: estimatedInputTokens,
                    outputTokens = exactOutput ?: ApiPricingCatalog.estimateTokens(text),
                    isExact = isExact,
                    latencyMs = latencyMs
                )
                text
            }
        }

    override suspend fun streamMessage(
        prompt: String,
        history: List<Message>,
        onToken: (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        val resolvedKey = resolveApiKey()
        if (resolvedKey.isBlank()) {
            throw IOException("Gemini API key is missing. Please enter your API key in Settings or Secrets panel.")
        }

        val estimatedInputTokens = estimatePromptTokens(prompt, history)
        val decision = ApiUsageRegistry.tracker.checkRateLimit(ProviderType.GEMINI, estimatedInputTokens)
        if (!decision.allowed) {
            throw ApiHttpException(429, decision.reason ?: "Gemini rate limit reached. Please wait ${decision.retryAfterSeconds}s.")
        }

        val sseUrl = "https://generativelanguage.googleapis.com/v1beta/models/$modelName:streamGenerateContent?alt=sse&key=$resolvedKey"
        val requestBody = buildRequestJson(prompt, history).toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url(sseUrl)
            .addHeader("Accept", "text/event-stream")
            .post(requestBody)
            .build()

        val startedAtMs = System.currentTimeMillis()
        var streamedChars = 0
        val collected = StringBuilder()
        var exactPromptTokens: Int? = null
        var exactOutputTokens: Int? = null

        executeCancellableCall(client.newCall(request)) { response, _ ->
            if (!response.isSuccessful) {
                val errBody = response.body?.string().orEmpty()
                if (response.code == 429) {
                    val retrySec = response.header("Retry-After")?.toIntOrNull() ?: 30
                    ApiUsageRegistry.tracker.recordRateLimitHit(ProviderType.GEMINI, modelName, retrySec)
                }
                throw ApiHttpException(response.code, "Gemini API error (${response.code}): $errBody")
            }

            val body = response.body ?: throw IOException("Gemini stream returned empty body.")
            val source = body.source()
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                val trimmed = line.trim()
                if (!trimmed.startsWith("data:")) continue
                val payload = trimmed.removePrefix("data:").trim()
                if (payload.isEmpty() || payload == "[DONE]") continue

                val chunkRoot = runCatching { JSONObject(payload) }.getOrNull() ?: continue
                chunkRoot.optJSONObject("usageMetadata")?.let { usageMeta ->
                    usageMeta.optInt("promptTokenCount", -1).takeIf { it >= 0 }?.let { exactPromptTokens = it }
                    usageMeta.optInt("candidatesTokenCount", -1).takeIf { it >= 0 }?.let { exactOutputTokens = it }
                }
                val candidates = chunkRoot.optJSONArray("candidates") ?: continue
                val parts = candidates.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts") ?: continue
                for (i in 0 until parts.length()) {
                    val chunkText = parts.optJSONObject(i)?.optString("text").orEmpty()
                    if (chunkText.isNotEmpty()) {
                        collected.append(chunkText)
                        streamedChars += chunkText.length
                        onToken(chunkText)
                    }
                }
            }
        }

        if (streamedChars == 0) {
            throw IOException("Gemini returned empty streamed response.")
        }

        val latencyMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
        val isExact = exactPromptTokens != null && exactOutputTokens != null
        ApiUsageRegistry.tracker.recordUsage(
            provider = ProviderType.GEMINI,
            model = modelName,
            inputTokens = exactPromptTokens ?: estimatedInputTokens,
            outputTokens = exactOutputTokens ?: ApiPricingCatalog.estimateTokens(collected.toString()),
            isExact = isExact,
            latencyMs = latencyMs
        )
    }
}
