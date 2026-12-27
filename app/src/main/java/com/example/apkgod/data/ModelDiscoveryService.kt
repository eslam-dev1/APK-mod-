package com.example.apkgod.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder

data class CachedProviderModels(
    val models: List<String>,
    val detectedBest: String?,
    val fetchedAt: Long
)

object ModelDiscoveryService {

    const val CACHE_TTL_MS: Long = 24L * 60L * 60L * 1000L

    private val CODING_MODEL_SCORES = listOf(
        "gemini-4-hydrogen" to 280,
        "gemini-3.8-flash" to 270,
        "gemini-3.5-flash-lite" to 260,
        "gemini-4-argon" to 255,
        "llama-3.3-70b-versatile" to 210,
        "qwen-2.5-coder" to 205,
        "qwen2.5-coder" to 205,
        "claude-3.5-sonnet" to 200,
        "gpt-4o-mini" to 195
    )

    private val FAST_KEYWORDS = listOf("flash", "mini", "haiku", "fast", "hydrogen")
    private val AVOID_KEYWORDS = listOf(
        "vision-only", "embed", "embedding", "whisper", "tts", "orpheus",
        "speech", "audio", "transcribe", "realtime", "compound",
        "guard", "safety", "moderation", "dall-e", "flux", "stable-diffusion"
    )
    private val RETIRED_GEMINI_MODELS = setOf(
        "gemini-2.5-flash",
        "gemini-2.5-flash-lite",
        "gemini-2.5-pro",
        "gemini-2.0-flash",
        "gemini-2.0-pro",
        "gemini-2.0-flash-lite-preview-02-05",
        "gemini-1.5-flash",
        "gemini-1.5-pro",
        "gemini-1.0-pro",
        "gemini-pro"
    )

    suspend fun fetchModels(
        provider: ProviderType,
        apiKey: String = "",
        client: OkHttpClient = AiHttpClient.instance
    ): List<String> = withContext(Dispatchers.IO) {
        when (provider) {
            ProviderType.GEMINI -> defaultModelsFor(ProviderType.GEMINI)
            ProviderType.GROQ -> fetchGroqModels(apiKey, client)
            ProviderType.OPENROUTER -> fetchOpenRouterModels(apiKey, client)
            ProviderType.OPENAI -> fetchOpenAiModels(apiKey, client)
            ProviderType.LOCAL -> listOf(ProviderType.LOCAL.defaultModel)
        }
    }

    fun defaultModelsFor(provider: ProviderType): List<String> = when (provider) {
        ProviderType.GEMINI -> listOf(
            "gemini-4-hydrogen",
            "gemini-3.5-flash-lite",
            "gemini-3.8-flash",
            "gemini-4-argon"
        )
        ProviderType.OPENROUTER -> listOf(
            "qwen/qwen-2.5-coder-32b-instruct:free",
            "meta-llama/llama-3.3-70b-instruct:free",
            "deepseek/deepseek-chat-v3-0324:free",
            "google/gemma-3-27b-it:free",
            "openrouter/free"
        )
        ProviderType.GROQ -> listOf(
            "llama-3.3-70b-versatile",
            "llama-3.1-8b-instant",
            "qwen-qwq-32b"
        )
        ProviderType.OPENAI -> listOf(
            "gpt-4o-mini",
            "gpt-4.1-mini",
            "gpt-4.1-nano",
            "o4-mini"
        )
        ProviderType.LOCAL -> listOf(ProviderType.LOCAL.defaultModel)
    }

    fun isFreeModel(provider: ProviderType, modelId: String): Boolean {
        val clean = modelId.trim().removePrefix("models/")
        if (clean.isEmpty()) return false
        val lower = clean.lowercase()
        if (isNonTextId(lower)) return false

        return when (provider) {
            ProviderType.OPENROUTER -> {
                lower.endsWith(":free") || lower == "openrouter/free"
            }
            ProviderType.GEMINI -> {
                lower !in RETIRED_GEMINI_MODELS &&
                    !lower.contains("ultra") &&
                    !lower.contains("-pro") &&
                    !lower.endsWith("pro") &&
                    !lower.contains("deep-research") &&
                    !lower.contains("imagen") &&
                    !lower.contains("veo") &&
                    !lower.contains("robotics") &&
                    !lower.contains("computer-use")
            }
            ProviderType.GROQ -> {
                !lower.contains("compound") &&
                    !lower.contains("whisper") &&
                    !lower.contains("guard") &&
                    !lower.contains("tts")
            }
            ProviderType.OPENAI -> {
                (lower.contains("mini") || lower.contains("nano")) &&
                    !lower.contains("-pro") &&
                    !lower.contains("search") &&
                    !lower.contains("audio") &&
                    !lower.contains("realtime")
            }
            ProviderType.LOCAL -> true
        }
    }

    fun filterFreeModels(provider: ProviderType, models: List<String>): List<String> {
        val filtered = models.map { it.trim() }
            .filter { isFreeModel(provider, it) }
            .distinct()
        return filtered.ifEmpty { defaultModelsFor(provider) }
    }

    private fun fetchGeminiModels(apiKey: String, client: OkHttpClient): List<String> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) throw MissingApiKeyException("Please add your Gemini API key in Settings")
        val encodedKey = URLEncoder.encode(cleanKey, "UTF-8")
        val url = "${ProviderType.GEMINI.defaultBaseUrl}/v1beta/models?key=$encodedKey"
        val request = Request.Builder().url(url).get().build()

        client.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val msg = extractApiError(rawBody) ?: "HTTP ${response.code} ${response.message}"
                throw ApiHttpException(response.code, "Gemini model discovery failed: $msg")
            }
            val root = runCatching { AppJson.parseToJsonElement(rawBody) as? JsonObject }.getOrNull()
            val modelsArray = root?.get("models") as? JsonArray ?: return emptyList()
            val result = linkedSetOf<String>()
            modelsArray.forEach { el ->
                val item = el as? JsonObject ?: return@forEach
                val stripped = item.optCleanString("name").trim().removePrefix("models/")
                if (!stripped.startsWith("gemini", ignoreCase = true)) return@forEach
                val methods = item["supportedGenerationMethods"] as? JsonArray ?: return@forEach
                val supportsGenerate = methods.any {
                    (it as? JsonPrimitive)?.contentOrNull == "generateContent"
                }
                if (supportsGenerate && stripped.isNotEmpty()) {
                    result.add(stripped)
                }
            }
            return result.toList()
        }
    }

    private fun fetchGroqModels(apiKey: String, client: OkHttpClient): List<String> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) throw MissingApiKeyException("Please add your Groq API key in Settings")
        val url = "${ProviderType.GROQ.defaultBaseUrl}/models"
        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $cleanKey")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val msg = extractApiError(rawBody) ?: "HTTP ${response.code} ${response.message}"
                throw ApiHttpException(response.code, "Groq model discovery failed: $msg")
            }
            return parseOpenAiDataIds(rawBody).filter { id -> isFreeModel(ProviderType.GROQ, id) }
        }
    }

    private fun fetchOpenAiModels(apiKey: String, client: OkHttpClient): List<String> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) throw MissingApiKeyException("Please add your OpenAI API key in Settings")
        val url = "${ProviderType.OPENAI.defaultBaseUrl}/models"
        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $cleanKey")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val msg = extractApiError(rawBody) ?: "HTTP ${response.code} ${response.message}"
                throw ApiHttpException(response.code, "OpenAI model discovery failed: $msg")
            }
            return parseOpenAiDataIds(rawBody).filter { id -> isFreeModel(ProviderType.OPENAI, id) }
        }
    }

    private fun fetchOpenRouterModels(apiKey: String, client: OkHttpClient): List<String> {
        val cleanKey = apiKey.trim()
        val url = "${ProviderType.OPENROUTER.defaultBaseUrl}/models"
        val requestBuilder = Request.Builder().url(url).get()
        if (cleanKey.isNotEmpty()) {
            requestBuilder.addHeader("Authorization", "Bearer $cleanKey")
        }

        client.newCall(requestBuilder.build()).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val msg = extractApiError(rawBody) ?: "HTTP ${response.code} ${response.message}"
                throw ApiHttpException(response.code, "OpenRouter model discovery failed: $msg")
            }
            val root = runCatching { AppJson.parseToJsonElement(rawBody) as? JsonObject }.getOrNull()
            val data = root?.get("data") as? JsonArray ?: return emptyList()
            val result = linkedSetOf<String>()
            data.forEach { el ->
                val item = el as? JsonObject ?: return@forEach
                val id = item.optCleanString("id").trim()
                if (id.isEmpty() || isNonTextId(id)) return@forEach

                val isFreeEndpoint = isFreeModel(ProviderType.OPENROUTER, id) || hasZeroOpenRouterPricing(item)
                if (!isFreeEndpoint) return@forEach

                val architecture = item["architecture"] as? JsonObject
                val modality = architecture.optCleanString("modality").lowercase()
                val outputModalities = architecture?.get("output_modalities") as? JsonArray
                val isTextOutput = when {
                    outputModalities != null && outputModalities.isNotEmpty() -> {
                        outputModalities.any { out ->
                            (out as? JsonPrimitive)?.contentOrNull.equals("text", ignoreCase = true)
                        }
                    }
                    modality.contains("->") -> modality.substringAfter("->").contains("text")
                    modality.isNotBlank() -> modality.contains("text")
                    else -> true
                }
                if (isTextOutput && isFreeModel(ProviderType.OPENROUTER, id)) {
                    result.add(id)
                }
            }
            return result.toList().ifEmpty { defaultModelsFor(ProviderType.OPENROUTER) }
        }
    }

    private fun hasZeroOpenRouterPricing(item: JsonObject): Boolean {
        val pricing = item["pricing"] as? JsonObject ?: return false
        val promptPrice = pricing.optCleanString("prompt").toDoubleOrNull() ?: return false
        val completionPrice = pricing.optCleanString("completion").toDoubleOrNull() ?: return false
        return promptPrice == 0.0 && completionPrice == 0.0
    }

    private fun parseOpenAiDataIds(rawBody: String): List<String> {
        val root = runCatching { AppJson.parseToJsonElement(rawBody) as? JsonObject }.getOrNull()
        val data = root?.get("data") as? JsonArray ?: return emptyList()
        val ids = linkedSetOf<String>()
        data.forEach { el ->
            val id = (el as? JsonObject).optCleanString("id").trim()
            if (id.isNotEmpty()) {
                ids.add(id)
            }
        }
        return ids.toList()
    }

    private fun isNonTextId(id: String): Boolean {
        val lower = id.lowercase()
        return listOf(
            "whisper", "tts", "orpheus", "speech", "audio", "transcribe", "realtime",
            "embed", "embedding", "dall-e", "flux", "stable-diffusion",
            "guard", "safety", "moderation", "compound"
        ).any { lower.contains(it) }
    }

    fun scoreModel(provider: ProviderType, modelId: String): Int {
        val lower = modelId.lowercase().removePrefix("models/")
        var score = 0

        if (AVOID_KEYWORDS.any { lower.contains(it) }) {
            score -= 1000
        }
        if (lower in RETIRED_GEMINI_MODELS) {
            score -= 600
        }

        for ((pattern, bonus) in CODING_MODEL_SCORES) {
            if (lower == pattern) {
                score += bonus + 40
                break
            } else if (lower.startsWith("$pattern-") || lower.contains(pattern)) {
                score += bonus
                break
            }
        }

        if (FAST_KEYWORDS.any { lower.contains(it) }) {
            score += 90
        }

        if (lower.contains("coder") || lower.contains("code")) {
            score += 65
        }

        if (provider == ProviderType.GEMINI) {
            val versionMatch = "gemini-(\\d+)(?:\\.(\\d+))?".toRegex().find(lower)
            if (versionMatch != null) {
                val major = versionMatch.groupValues[1].toIntOrNull() ?: 0
                val minor = versionMatch.groupValues.getOrNull(2)?.toIntOrNull() ?: 0
                score += major * 250 + minor * 30
            }
            if (lower.contains("pro") && !lower.contains("flash")) {
                score += 20
            }
            if (lower.contains("lite")) {
                score += 10
            }
            if (lower.contains("exp") || lower.contains("preview") || lower.contains("thinking")) {
                score -= 8
            }
        }

        if (lower.contains(":free")) {
            score += 15
        }

        return score
    }

    fun selectBestModel(
        provider: ProviderType,
        models: List<String>,
        exclude: Set<String> = emptySet()
    ): String? {
        val excludeLower = exclude.map { it.lowercase() }.toSet()
        val eligible = models.filter {
            it.isNotBlank() &&
                it.lowercase() !in excludeLower &&
                isFreeModel(provider, it)
        }
        if (eligible.isEmpty()) return null
        return eligible.maxByOrNull { scoreModel(provider, it) }
    }

    fun selectNextFreeModel(
        provider: ProviderType,
        discoveredModels: List<String>,
        attemptedModels: Set<String>,
        customPriorityOrder: List<String> = emptyList()
    ): String? {
        val excludeLower = attemptedModels.map { it.lowercase() }.toSet()
        val combinedPool = (discoveredModels + defaultModelsFor(provider))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        if (customPriorityOrder.isNotEmpty()) {
            val preferred = customPriorityOrder
                .map { it.trim() }
                .firstOrNull { candidate ->
                    candidate.isNotEmpty() &&
                        candidate.lowercase() !in excludeLower &&
                        isFreeModel(provider, candidate)
                }
            if (preferred != null) return preferred
        }

        return selectBestModel(
            provider = provider,
            models = combinedPool,
            exclude = attemptedModels
        )
    }

    fun formatModelDisplayName(modelId: String): String {
        val clean = modelId.trim().removePrefix("models/")
        if (clean.isEmpty()) return "Default"
        val short = clean.substringAfterLast('/')
        return if (short.startsWith("gemini-", ignoreCase = true)) {
            short.split("-")
                .joinToString(" ") { part ->
                    part.replaceFirstChar { ch -> ch.uppercase() }
                }
        } else {
            short
        }
    }
}

class ModelCacheStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadCache(provider: ProviderType): CachedProviderModels? {
        val rawList = prefs.getString(keyList(provider), null) ?: return null
        val fetchedAt = prefs.getLong(keyTimestamp(provider), 0L)
        val detectedBest = prefs.getString(keyDetected(provider), null)
        val rawModels = runCatching {
            val arr = AppJson.parseToJsonElement(rawList) as? JsonArray ?: return@runCatching emptyList()
            arr.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { s -> s.isNotEmpty() } }
        }.getOrDefault(emptyList())
        val models = rawModels.filter { ModelDiscoveryService.isFreeModel(provider, it) }.distinct()
        if (models.isEmpty()) return null
        val safeDetected = detectedBest?.takeIf { ModelDiscoveryService.isFreeModel(provider, it) }
            ?: ModelDiscoveryService.selectBestModel(provider, models)
        return CachedProviderModels(
            models = models,
            detectedBest = safeDetected,
            fetchedAt = fetchedAt
        )
    }

    fun loadAllCaches(): Map<ProviderType, CachedProviderModels> =
        ProviderType.entries.mapNotNull { provider ->
            loadCache(provider)?.let { provider to it }
        }.toMap()

    fun saveCache(
        provider: ProviderType,
        models: List<String>,
        detectedBest: String?,
        fetchedAt: Long = System.currentTimeMillis()
    ) {
        val arr = buildJsonArray {
            models.forEach { add(it) }
        }
        prefs.edit()
            .putString(keyList(provider), arr.toString())
            .putLong(keyTimestamp(provider), fetchedAt)
            .putString(keyDetected(provider), detectedBest)
            .apply()
    }

    fun isCacheStale(provider: ProviderType, now: Long = System.currentTimeMillis()): Boolean {
        val cached = loadCache(provider) ?: return true
        return (now - cached.fetchedAt) >= ModelDiscoveryService.CACHE_TTL_MS
    }

    private fun keyList(provider: ProviderType) = "models_list_${provider.id}"
    private fun keyTimestamp(provider: ProviderType) = "models_ts_${provider.id}"
    private fun keyDetected(provider: ProviderType) = "models_detected_${provider.id}"

    companion object {
        private const val PREFS_NAME = "apkgod_model_cache"
    }
}
