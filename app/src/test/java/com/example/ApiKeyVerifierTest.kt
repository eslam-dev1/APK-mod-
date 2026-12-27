package com.example

import com.example.apkgod.data.ApiKeyVerificationResult
import com.example.apkgod.data.ApiKeyVerifier
import com.example.apkgod.data.ProviderType
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ApiKeyVerifierTest {

    @Test
    fun verifyEmptyKeyReturnsErrorWithoutNetworkCall() = runTest {
        var called = false
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                called = true
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val result = ApiKeyVerifier.verify(ProviderType.GEMINI, "   ", client)
        assertTrue(result is ApiKeyVerificationResult.Error)
        assertTrue(!called)
    }

    @Test
    fun buildPingRequestUsesCorrectHeadersAndEndpoints() {
        val geminiReq = ApiKeyVerifier.buildPingRequest(ProviderType.GEMINI, " AIza-secret ")
        assertEquals("generativelanguage.googleapis.com", geminiReq?.url?.host)
        assertEquals("AIza-secret", geminiReq?.header("x-goog-api-key"))
        assertNull(geminiReq?.url?.queryParameter("key"))

        val openRouterReq = ApiKeyVerifier.buildPingRequest(ProviderType.OPENROUTER, "sk-or-test")
        assertEquals("https://openrouter.ai/api/v1/auth/key", openRouterReq?.url.toString())
        assertEquals("Bearer sk-or-test", openRouterReq?.header("Authorization"))

        val groqReq = ApiKeyVerifier.buildPingRequest(ProviderType.GROQ, "gsk_test")
        assertEquals("https://api.groq.com/openai/v1/models", groqReq?.url.toString())
        assertEquals("Bearer gsk_test", groqReq?.header("Authorization"))

        val openAiReq = ApiKeyVerifier.buildPingRequest(ProviderType.OPENAI, "sk-openai")
        assertEquals("https://api.openai.com/v1/models", openAiReq?.url.toString())
        assertEquals("Bearer sk-openai", openAiReq?.header("Authorization"))

        assertNull(ApiKeyVerifier.buildPingRequest(ProviderType.LOCAL, "anything"))
    }

    @Test
    fun verifySuccessReturnsHttpCodeAndLatency() = runTest {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("{\"data\":[]}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val result = ApiKeyVerifier.verify(ProviderType.GROQ, "gsk_live_123", client)
        assertTrue(result is ApiKeyVerificationResult.Success)
        val success = result as ApiKeyVerificationResult.Success
        assertEquals(200, success.httpCode)
        assertEquals("api.groq.com", success.endpointHost)
        assertTrue(success.latencyMs >= 1L)
    }

    @Test
    fun verify401And400ParseStructuredErrorsAnd429ReturnsRateLimited() = runTest {
        val unauthorizedClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(401)
                    .message("Unauthorized")
                    .body("{\"error\":{\"message\":\"Invalid API key\"}}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val unauthorized = ApiKeyVerifier.verify(ProviderType.OPENAI, "sk-bad", unauthorizedClient)
        assertTrue(unauthorized is ApiKeyVerificationResult.Error)
        assertEquals(401, (unauthorized as ApiKeyVerificationResult.Error).httpCode)

        val badReqClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(400)
                    .message("Bad Request")
                    .body("{\"error\":{\"message\":\"API key not valid. Please pass a valid API key.\"}}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val badReq = ApiKeyVerifier.verify(ProviderType.GEMINI, "bad-key", badReqClient)
        assertTrue(badReq is ApiKeyVerificationResult.Error)
        assertTrue((badReq as ApiKeyVerificationResult.Error).message.contains("API key not valid"))

        val rateLimitedClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(429)
                    .message("Too Many Requests")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val rateLimited = ApiKeyVerifier.verify(ProviderType.OPENROUTER, "sk-or-valid", rateLimitedClient)
        assertTrue(rateLimited is ApiKeyVerificationResult.RateLimited)
        assertEquals(429, (rateLimited as ApiKeyVerificationResult.RateLimited).httpCode)
    }

    @Test
    fun verifyNetworkExceptionsReturnClearErrorMessages() = runTest {
        val dnsFailClient = OkHttpClient.Builder()
            .addInterceptor { _ -> throw UnknownHostException("Unable to resolve host") }
            .build()

        val dnsResult = ApiKeyVerifier.verify(ProviderType.GEMINI, "AIza-123", dnsFailClient)
        assertTrue(dnsResult is ApiKeyVerificationResult.Error)
        assertTrue((dnsResult as ApiKeyVerificationResult.Error).message.contains("Cannot reach"))

        val timeoutClient = OkHttpClient.Builder()
            .addInterceptor { _ -> throw SocketTimeoutException("timeout") }
            .build()

        val timeoutResult = ApiKeyVerifier.verify(ProviderType.GROQ, "gsk-123", timeoutClient)
        assertTrue(timeoutResult is ApiKeyVerificationResult.Error)
        assertTrue((timeoutResult as ApiKeyVerificationResult.Error).message.contains("timed out"))
    }
}
