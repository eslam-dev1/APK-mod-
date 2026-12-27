package com.example

import com.example.apkgod.data.ApiHttpException
import com.example.apkgod.data.AppJson
import com.example.apkgod.data.Message
import com.example.apkgod.data.OpenAiCompatibleProvider
import com.example.apkgod.data.PromptContextCompactor
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenAiCompatibleProviderTest {

    @Test
    fun resolveRetryMaxTokensParsesOpenRouterAffordabilityLimit() {
        val msg = "OpenRouter API error: This request requires more credits, or fewer max_tokens. You requested up to 8192 tokens, but can only afford 2078. To increase, visit https://openrouter.ai/settings/credits and upgrade to a paid account"
        val retryTokens = OpenAiCompatibleProvider.resolveRetryMaxTokens(
            statusCode = 402,
            errorMessage = msg,
            requestedMaxTokens = 8192
        )
        assertEquals(2062, retryTokens)

        val groqMsg = "Groq API error: `max_tokens` must be less than or equal to `4096`, the maximum value for `max_tokens` is less than the `context_window` for this model"
        val groqRetryTokens = OpenAiCompatibleProvider.resolveRetryMaxTokens(
            statusCode = 400,
            errorMessage = groqMsg,
            requestedMaxTokens = 8192
        )
        assertEquals(4080, groqRetryTokens)

        val tooLow = OpenAiCompatibleProvider.resolveRetryMaxTokens(
            statusCode = 402,
            errorMessage = "You requested up to 8192 tokens, but can only afford 45.",
            requestedMaxTokens = 8192
        )
        assertNull(tooLow)
    }

    @Test
    fun streamMessageAutomaticallyRetriesWithAffordableMaxTokensOn402() = runTest {
        val requestedMaxTokens = mutableListOf<Int>()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val buf = Buffer()
                req.body?.writeTo(buf)
                val bodyJson = AppJson.parseToJsonElement(buf.readUtf8()) as JsonObject
                val maxTok = bodyJson["max_tokens"]?.jsonPrimitive?.intOrNull ?: -1
                requestedMaxTokens.add(maxTok)

                if (requestedMaxTokens.size == 1) {
                    val errJson = """
                        {"error":{"message":"This request requires more credits, or fewer max_tokens. You requested up to 8192 tokens, but can only afford 2078."}}
                    """.trimIndent()
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(402)
                        .message("Payment Required")
                        .body(errJson.toResponseBody("application/json".toMediaType()))
                        .build()
                } else {
                    val sse = """
                        data: {"choices":[{"delta":{"content":"Hello "}}]}

                        data: {"choices":[{"delta":{"content":"world!"},"finish_reason":"stop"}]}

                        data: [DONE]

                    """.trimIndent()
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(sse.toResponseBody("text/event-stream".toMediaType()))
                        .build()
                }
            }
            .build()

        val provider = OpenAiCompatibleProvider(
            providerName = "OpenRouter",
            baseUrl = "https://openrouter.ai/api/v1",
            apiKey = "sk-or-test",
            model = "openai/gpt-4o-mini",
            maxTokens = 8192,
            client = client
        )

        val output = StringBuilder()
        provider.streamMessage("Build a calculator", emptyList()) { token ->
            output.append(token)
        }

        assertEquals(listOf(8192, 2062), requestedMaxTokens)
        assertEquals("Hello world!", output.toString())
    }

    @Test
    fun streamMessageShowsHelpfulGuidanceWhenCreditsAreExhausted() = runTest {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val errJson = """
                    {"error":{"message":"This request requires more credits, or fewer max_tokens. You requested up to 8192 tokens, but can only afford 42."}}
                """.trimIndent()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(402)
                    .message("Payment Required")
                    .body(errJson.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val provider = OpenAiCompatibleProvider(
            providerName = "OpenRouter",
            baseUrl = "https://openrouter.ai/api/v1",
            apiKey = "sk-or-test",
            model = "openai/gpt-4o-mini",
            maxTokens = 8192,
            client = client
        )

        var caught: ApiHttpException? = null
        try {
            provider.streamMessage("Hello", emptyList()) {}
        } catch (e: ApiHttpException) {
            caught = e
        }
        assertTrue(caught != null)
        assertTrue(caught!!.message.orEmpty().contains(":free"))
    }

    @Test
    fun extractPromptTokenLimitParsesOpenRouterPromptExceededError() {
        val msg = "OpenRouter API error: Prompt tokens limit exceeded: 22703 > 7548. To increase, visit https://openrouter.ai/settings/credits and upgrade to a paid account"
        assertEquals(7548, OpenAiCompatibleProvider.extractPromptTokenLimit(msg))
    }

    @Test
    fun streamMessageAutomaticallyCompactsAndRetriesOnPromptTokenLimitExceeded() = runTest {
        val messagePayloads = mutableListOf<String>()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val buf = Buffer()
                req.body?.writeTo(buf)
                val rawJson = buf.readUtf8()
                messagePayloads.add(rawJson)

                if (messagePayloads.size == 1) {
                    val errJson = """
                        {"error":{"message":"Prompt tokens limit exceeded: 22703 > 7548. To increase, visit https://openrouter.ai/settings/credits and upgrade to a paid account"}}
                    """.trimIndent()
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(402)
                        .message("Payment Required")
                        .body(errJson.toResponseBody("application/json".toMediaType()))
                        .build()
                } else {
                    val sse = """
                        data: {"choices":[{"delta":{"content":"Compacted OK"},"finish_reason":"stop"}]}

                        data: [DONE]

                    """.trimIndent()
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(sse.toResponseBody("text/event-stream".toMediaType()))
                        .build()
                }
            }
            .build()

        val hugeSnapshot = "x".repeat(45_000)
        val provider = OpenAiCompatibleProvider(
            providerName = "OpenRouter",
            baseUrl = "https://openrouter.ai/api/v1",
            apiKey = "sk-or-test",
            model = "openai/gpt-4o-mini",
            systemInstruction = "Schema rules\nCurrent project files for reference:\n$hugeSnapshot",
            maxTokens = 4096,
            client = client
        )

        val hugeHistory = (1..8).map { idx ->
            Message(
                id = idx.toString(),
                isUser = idx % 2 == 1,
                text = if (idx % 2 == 1) "Update screen $idx" else """{"summary":"Done","files":[{"path":"index.html","content":"${"a".repeat(3_000)}"}]}""",
                timestamp = idx.toLong()
            )
        }

        val out = StringBuilder()
        provider.streamMessage("Add dark mode", hugeHistory) { token -> out.append(token) }

        assertEquals(2, messagePayloads.size)
        assertTrue(messagePayloads[1].length < messagePayloads[0].length)
        assertTrue(messagePayloads[1].length <= 20_000)
        assertEquals("Compacted OK", out.toString())
    }

    @Test
    fun promptContextCompactorSummarizesProjectJsonHistoryAndBoundsSnapshotSize() {
        val assistantJson = """
            {
              "summary": "Built interactive calculator app.",
              "files": [
                {"path": "index.html", "content": "${"<div>calc</div>".repeat(400)}"},
                {"path": "style.css", "content": "${"body{color:#fff;}".repeat(400)}"}
              ]
            }
        """.trimIndent()
        val compactedHistory = PromptContextCompactor.compactHistory(
            listOf(
                Message("1", isUser = true, text = "Build a calculator", timestamp = 1L),
                Message("2", isUser = false, text = assistantJson, timestamp = 2L),
                Message("3", isUser = false, text = "Error: OpenRouter API error", timestamp = 3L),
                Message("4", isUser = true, text = "Make buttons larger", timestamp = 4L)
            )
        )
        assertEquals(3, compactedHistory.size)
        assertTrue(compactedHistory[1].text.contains("Built interactive calculator app."))
        assertTrue(compactedHistory[1].text.length < 300)

        val snapshot = PromptContextCompactor.compactProjectFilesSnapshot(
            files = mapOf(
                "extra.txt" to "z".repeat(20_000),
                "index.html" to "<h1>App</h1>"
            ),
            activeFilePath = "index.html",
            maxTotalChars = 4_000
        )
        assertTrue(snapshot.length <= 4_500)
        assertTrue(snapshot.contains("index.html"))
    }
}
