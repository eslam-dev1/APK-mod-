package com.example.apkgod.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.CoroutineContext

data class Message(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

class MissingApiKeyException(
    message: String = "Please add your API key in Settings"
) : IllegalStateException(message)

class ApiHttpException(
    val statusCode: Int,
    message: String
) : IOException(message)

data class FailoverEvent(
    val id: Long = System.currentTimeMillis(),
    val previousModel: String,
    val newModel: String,
    val reason: String = "Model limit reached",
    val provider: ProviderType,
    val isSimulation: Boolean = false
)

fun Throwable.isModelNotFoundError(): Boolean {
    if (this is ApiHttpException && statusCode == 404) return true
    val msg = message?.lowercase().orEmpty()
    return msg.contains("model not found") ||
        msg.contains("model_not_found") ||
        msg.contains("not found for api version") ||
        msg.contains("no longer available") ||
        msg.contains("deprecated") ||
        msg.contains("decommissioned") ||
        msg.contains("no longer supported") ||
        msg.contains("not supported for generatecontent") ||
        msg.contains("is unavailable") ||
        msg.contains("retired") ||
        msg.contains("does not exist") ||
        msg.contains("unknown model") ||
        msg.contains("invalid model")
}

fun Throwable.isModelLimitOrUnavailableError(): Boolean {
    if (this is MissingApiKeyException) return false
    val msg = message?.lowercase().orEmpty()
    if (msg.contains("invalid api key") ||
        msg.contains("incorrect api key") ||
        msg.contains("unauthorized") ||
        msg.contains("authentication")
    ) {
        return false
    }
    if (this is ApiHttpException) {
        if (statusCode == 401 || statusCode == 403) return false
        if (statusCode in setOf(402, 404, 429, 502, 503, 504, 529)) return true
    }
    if (isModelNotFoundError()) return true
    return msg.contains("rate limit") ||
        msg.contains("rate_limit") ||
        msg.contains("ratelimit") ||
        msg.contains("too many requests") ||
        msg.contains("quota") ||
        msg.contains("resource_exhausted") ||
        msg.contains("resource exhausted") ||
        msg.contains("limit exceeded") ||
        msg.contains("limit reached") ||
        msg.contains("daily limit") ||
        msg.contains("requests per") ||
        msg.contains("tokens per") ||
        msg.contains("more credits") ||
        msg.contains("credits are nearly exhausted") ||
        msg.contains("exceeded the") ||
        msg.contains("overloaded") ||
        msg.contains("high demand") ||
        msg.contains("temporarily unavailable") ||
        msg.contains("bad gateway") ||
        msg.contains("gateway timeout") ||
        msg.contains("capacity") ||
        msg.contains("try again later")
}

fun Throwable.isKeyAuthOrLimitError(): Boolean {
    if (this is MissingApiKeyException) return true
    if (this is ApiHttpException && statusCode in setOf(401, 402, 403, 429)) return true
    val msg = message?.lowercase().orEmpty()
    return msg.contains("invalid api key") ||
        msg.contains("incorrect api key") ||
        msg.contains("api key not valid") ||
        msg.contains("api_key_invalid") ||
        msg.contains("unauthorized") ||
        msg.contains("authentication") ||
        msg.contains("quota") ||
        msg.contains("rate limit") ||
        msg.contains("rate_limit") ||
        msg.contains("too many requests") ||
        msg.contains("resource_exhausted") ||
        msg.contains("more credits") ||
        msg.contains("credits are nearly exhausted")
}

enum class ProviderType(
    val id: String,
    val displayName: String,
    val defaultModel: String,
    val defaultBaseUrl: String
) {
    GEMINI(
        id = "gemini",
        displayName = "Gemini",
        defaultModel = "gemini-4-hydrogen",
        defaultBaseUrl = "https://generativelanguage.googleapis.com"
    ),
    OPENROUTER(
        id = "openrouter",
        displayName = "OpenRouter",
        defaultModel = "qwen/qwen-2.5-coder-32b-instruct:free",
        defaultBaseUrl = "https://openrouter.ai/api/v1"
    ),
    GROQ(
        id = "groq",
        displayName = "Groq",
        defaultModel = "llama-3.3-70b-versatile",
        defaultBaseUrl = "https://api.groq.com/openai/v1"
    ),
    OPENAI(
        id = "openai",
        displayName = "OpenAI",
        defaultModel = "gpt-4o-mini",
        defaultBaseUrl = "https://api.openai.com/v1"
    ),
    LOCAL(
        id = "local",
        displayName = "Local LLM",
        defaultModel = "Qwen2.5-Coder-1.5B-Instruct",
        defaultBaseUrl = ""
    );

    companion object {
        fun fromId(id: String?): ProviderType =
            entries.firstOrNull { it.id == id } ?: GEMINI
    }
}

interface AiProvider {
    suspend fun sendMessage(prompt: String, history: List<Message>): String
    suspend fun streamMessage(
        prompt: String,
        history: List<Message>,
        onToken: (String) -> Unit
    )
}

object AiHttpClient {
    val instance: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(300, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    val downloadInstance: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }
}

internal val AppJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    explicitNulls = false
}

internal suspend inline fun <T> executeCancellableCall(
    call: Call,
    crossinline block: (Response, CoroutineContext) -> T
): T {
    val ctx = currentCoroutineContext()
    val completionHandle = ctx[kotlinx.coroutines.Job]?.invokeOnCompletion { cause ->
        if (cause != null) {
            call.cancel()
        }
    }
    return try {
        call.execute().use { response ->
            ctx.ensureActive()
            block(response, ctx)
        }
    } catch (e: CancellationException) {
        call.cancel()
        throw e
    } catch (e: IOException) {
        ctx.ensureActive()
        throw e
    } finally {
        completionHandle?.dispose()
    }
}

internal fun JsonObject?.optCleanString(key: String): String {
    val el = this?.get(key) ?: return ""
    return when (el) {
        is JsonNull -> ""
        is JsonPrimitive -> el.contentOrNull.orEmpty()
        is JsonArray -> buildString {
            el.forEach { item ->
                val text = (item as? JsonObject).optCleanString("text")
                if (text.isNotEmpty()) append(text)
            }
        }
        else -> ""
    }
}

internal fun extractApiError(obj: JsonObject?): String? {
    if (obj == null) return null
    val err = obj["error"] as? JsonObject
    val errMsg = err.optCleanString("message").takeIf { it.isNotBlank() }
    if (errMsg != null) return errMsg
    return obj.optCleanString("message").takeIf { it.isNotBlank() }
}

internal fun extractApiError(rawBody: String): String? {
    if (rawBody.isBlank()) return null
    return runCatching {
        extractApiError(AppJson.parseToJsonElement(rawBody) as? JsonObject)
    }.getOrNull()
}
