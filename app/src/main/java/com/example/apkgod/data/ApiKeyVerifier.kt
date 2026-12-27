package com.example.apkgod.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

sealed class ApiKeyVerificationResult {
    data object Idle : ApiKeyVerificationResult()
    data object Verifying : ApiKeyVerificationResult()

    data class Success(
        val message: String,
        val endpointHost: String,
        val httpCode: Int,
        val latencyMs: Long
    ) : ApiKeyVerificationResult()

    data class RateLimited(
        val message: String,
        val endpointHost: String,
        val httpCode: Int,
        val latencyMs: Long
    ) : ApiKeyVerificationResult()

    data class Error(
        val message: String,
        val endpointHost: String = "",
        val httpCode: Int? = null,
        val latencyMs: Long? = null
    ) : ApiKeyVerificationResult()
}

object ApiKeyVerifier {

    private val pingClient: OkHttpClient by lazy {
        AiHttpClient.instance.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    internal fun buildPingRequest(provider: ProviderType, apiKey: String): Request? {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty() || provider == ProviderType.LOCAL) return null

        return when (provider) {
            ProviderType.GEMINI -> Request.Builder()
                .url("${ProviderType.GEMINI.defaultBaseUrl}/v1beta/models?pageSize=1")
                .addHeader("x-goog-api-key", cleanKey)
                .get()
                .build()

            ProviderType.OPENROUTER -> Request.Builder()
                .url("${ProviderType.OPENROUTER.defaultBaseUrl}/auth/key")
                .addHeader("Authorization", "Bearer $cleanKey")
                .get()
                .build()

            ProviderType.GROQ -> Request.Builder()
                .url("${ProviderType.GROQ.defaultBaseUrl}/models")
                .addHeader("Authorization", "Bearer $cleanKey")
                .get()
                .build()

            ProviderType.OPENAI -> Request.Builder()
                .url("${ProviderType.OPENAI.defaultBaseUrl}/models")
                .addHeader("Authorization", "Bearer $cleanKey")
                .get()
                .build()

            ProviderType.LOCAL -> null
        }
    }

    internal fun endpointHostFor(provider: ProviderType): String =
        provider.defaultBaseUrl.toHttpUrlOrNull()?.host.orEmpty()

    internal fun interpretHttpResponse(
        provider: ProviderType,
        httpCode: Int,
        responseBody: String?,
        latencyMs: Long,
        endpointHost: String = endpointHostFor(provider)
    ): ApiKeyVerificationResult {
        val parsedDetail = extractErrorDetail(responseBody)
        return when (httpCode) {
            in 200..299 -> ApiKeyVerificationResult.Success(
                message = "${provider.displayName} API key verified and reachable",
                endpointHost = endpointHost,
                httpCode = httpCode,
                latencyMs = latencyMs
            )

            401, 403 -> ApiKeyVerificationResult.Error(
                message = "Authentication rejected (HTTP $httpCode). Verify your ${provider.displayName} API key.",
                endpointHost = endpointHost,
                httpCode = httpCode,
                latencyMs = latencyMs
            )

            400 -> ApiKeyVerificationResult.Error(
                message = parsedDetail ?: "Invalid ${provider.displayName} key format or request (HTTP 400).",
                endpointHost = endpointHost,
                httpCode = httpCode,
                latencyMs = latencyMs
            )

            429 -> ApiKeyVerificationResult.RateLimited(
                message = "Key recognized, but rate limit or quota reached (HTTP 429).",
                endpointHost = endpointHost,
                httpCode = httpCode,
                latencyMs = latencyMs
            )

            else -> ApiKeyVerificationResult.Error(
                message = parsedDetail?.let { "HTTP $httpCode: $it" }
                    ?: "Verification failed with HTTP $httpCode.",
                endpointHost = endpointHost,
                httpCode = httpCode,
                latencyMs = latencyMs
            )
        }
    }

    private fun extractErrorDetail(body: String?): String? {
        val trimmed = body?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return runCatching {
            val root = AppJson.parseToJsonElement(trimmed) as? JsonObject ?: return null
            val errorObj = root["error"]?.jsonObject
            val msg = errorObj?.get("message")?.jsonPrimitive?.contentOrNull
                ?: root["message"]?.jsonPrimitive?.contentOrNull
            msg?.trim()?.takeIf { it.isNotEmpty() }?.take(140)
        }.getOrNull()
    }

    suspend fun verify(
        provider: ProviderType,
        apiKey: String,
        client: OkHttpClient = pingClient
    ): ApiKeyVerificationResult = withContext(Dispatchers.IO) {
        if (provider == ProviderType.LOCAL) {
            return@withContext ApiKeyVerificationResult.Success(
                message = "Local LLM mode runs offline without an API key",
                endpointHost = "localhost",
                httpCode = 200,
                latencyMs = 1L
            )
        }

        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext ApiKeyVerificationResult.Error(
                message = "Enter a ${provider.displayName} API key before running a test ping.",
                endpointHost = endpointHostFor(provider)
            )
        }

        val request = buildPingRequest(provider, cleanKey)
            ?: return@withContext ApiKeyVerificationResult.Error(
                message = "Unsupported provider for network ping.",
                endpointHost = endpointHostFor(provider)
            )

        val endpointHost = request.url.host
        val startedNanos = System.nanoTime()

        try {
            val call = client.newCall(request)
            executeCancellableCall(call) { response, _ ->
                val elapsedMs = ((System.nanoTime() - startedNanos) / 1_000_000L).coerceAtLeast(1L)
                val bodyPreview = runCatching { response.peekBody(2048).string() }.getOrNull()
                interpretHttpResponse(
                    provider = provider,
                    httpCode = response.code,
                    responseBody = bodyPreview,
                    latencyMs = elapsedMs,
                    endpointHost = endpointHost
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: UnknownHostException) {
            ApiKeyVerificationResult.Error(
                message = "Cannot reach $endpointHost. Check your internet connection or DNS.",
                endpointHost = endpointHost
            )
        } catch (_: SocketTimeoutException) {
            ApiKeyVerificationResult.Error(
                message = "Ping timed out after 15s waiting for $endpointHost.",
                endpointHost = endpointHost
            )
        } catch (_: SSLException) {
            ApiKeyVerificationResult.Error(
                message = "Secure TLS handshake failed with $endpointHost.",
                endpointHost = endpointHost
            )
        } catch (e: Exception) {
            ApiKeyVerificationResult.Error(
                message = "Network ping failed: ${e.localizedMessage ?: "Unexpected error"}",
                endpointHost = endpointHost
            )
        }
    }
}
