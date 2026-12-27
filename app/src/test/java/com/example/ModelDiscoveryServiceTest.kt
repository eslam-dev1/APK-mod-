package com.example

import com.example.apkgod.data.ApiHttpException
import com.example.apkgod.data.MissingApiKeyException
import com.example.apkgod.data.ModelDiscoveryService
import com.example.apkgod.data.ProviderType
import com.example.apkgod.data.isModelLimitOrUnavailableError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelDiscoveryServiceTest {

    @Test
    fun groqBestModelPrefersChatCodingOverCompoundAndAudioModels() {
        val discovered = listOf(
            "groq/compound-mini",
            "groq/compound",
            "canopylabs/orpheus-v1-english",
            "whisper-large-v3-turbo",
            "llama-3.1-8b-instant",
            "llama-3.3-70b-versatile"
        )

        val best = ModelDiscoveryService.selectBestModel(ProviderType.GROQ, discovered)
        assertEquals("llama-3.3-70b-versatile", best)

        val fallback = ModelDiscoveryService.selectBestModel(
            provider = ProviderType.GROQ,
            models = discovered,
            exclude = setOf("llama-3.3-70b-versatile")
        )
        assertEquals("llama-3.1-8b-instant", fallback)
        assertFalse(fallback.orEmpty().contains("compound"))
        assertFalse(fallback.orEmpty().contains("orpheus"))
    }

    @Test
    fun openAiProviderDefaultsAndCuratedModelsAreConfigured() {
        assertEquals("openai", ProviderType.OPENAI.id)
        assertEquals("OpenAI", ProviderType.OPENAI.displayName)
        assertEquals("gpt-4o-mini", ProviderType.OPENAI.defaultModel)
        assertEquals(ProviderType.OPENAI, ProviderType.fromId("openai"))

        val openAiModels = ModelDiscoveryService.defaultModelsFor(ProviderType.OPENAI)
        assertTrue(openAiModels.isNotEmpty())
        assertTrue(openAiModels.contains("gpt-4o-mini"))
        assertTrue(openAiModels.all { ModelDiscoveryService.isFreeModel(ProviderType.OPENAI, it) })
    }

    @Test
    fun geminiCuratedModelsIncludeExpectedSeries() {
        val geminiModels = ModelDiscoveryService.defaultModelsFor(ProviderType.GEMINI)
        assertEquals(
            listOf(
                "gemini-4-hydrogen",
                "gemini-3.5-flash-lite",
                "gemini-3.8-flash",
                "gemini-4-argon"
            ),
            geminiModels
        )
        assertTrue(geminiModels.all { ModelDiscoveryService.isFreeModel(ProviderType.GEMINI, it) })
    }

    @Test
    fun allProviderDefaultsAreFreeModels() {
        ProviderType.entries.forEach { provider ->
            assertTrue(
                "Default model for $provider must be free",
                ModelDiscoveryService.isFreeModel(provider, provider.defaultModel)
            )
            assertTrue(
                "Default list for $provider must contain only free models",
                ModelDiscoveryService.defaultModelsFor(provider).all {
                    ModelDiscoveryService.isFreeModel(provider, it)
                }
            )
        }
    }

    @Test
    fun filterFreeModelsExcludesPaidModelsAcrossAllProviders() {
        val openRouterFiltered = ModelDiscoveryService.filterFreeModels(
            ProviderType.OPENROUTER,
            listOf(
                "openai/gpt-4o-mini",
                "anthropic/claude-3.5-sonnet",
                "qwen/qwen-2.5-coder-32b-instruct:free",
                "openrouter/free"
            )
        )
        assertEquals(
            listOf("qwen/qwen-2.5-coder-32b-instruct:free", "openrouter/free"),
            openRouterFiltered
        )

        val geminiFiltered = ModelDiscoveryService.filterFreeModels(
            ProviderType.GEMINI,
            listOf(
                "gemini-2.5-pro",
                "gemini-4-hydrogen",
                "gemini-3.8-flash",
                "imagen-3.0-generate-002"
            )
        )
        assertEquals(listOf("gemini-4-hydrogen", "gemini-3.8-flash"), geminiFiltered)

        val groqFiltered = ModelDiscoveryService.filterFreeModels(
            ProviderType.GROQ,
            listOf(
                "groq/compound",
                "whisper-large-v3",
                "llama-3.3-70b-versatile",
                "llama-3.1-8b-instant"
            )
        )
        assertEquals(listOf("llama-3.3-70b-versatile", "llama-3.1-8b-instant"), groqFiltered)

        val openAiFiltered = ModelDiscoveryService.filterFreeModels(
            ProviderType.OPENAI,
            listOf("gpt-4o", "o1-pro", "gpt-4o-mini", "gpt-4.1-nano")
        )
        assertEquals(listOf("gpt-4o-mini", "gpt-4.1-nano"), openAiFiltered)
    }

    @Test
    fun selectNextFreeModelMovesThroughPoolAsLimitsExhaust() {
        val pool = listOf(
            "qwen/qwen-2.5-coder-32b-instruct:free",
            "meta-llama/llama-3.3-70b-instruct:free",
            "deepseek/deepseek-chat-v3-0324:free"
        )
        val attempted = mutableSetOf<String>()

        val first = ModelDiscoveryService.selectNextFreeModel(ProviderType.OPENROUTER, pool, attempted)
        assertEquals("qwen/qwen-2.5-coder-32b-instruct:free", first)
        attempted.add(first!!)

        val second = ModelDiscoveryService.selectNextFreeModel(ProviderType.OPENROUTER, pool, attempted)
        assertEquals("meta-llama/llama-3.3-70b-instruct:free", second)
        attempted.add(second!!)

        val third = ModelDiscoveryService.selectNextFreeModel(ProviderType.OPENROUTER, pool, attempted)
        assertEquals("deepseek/deepseek-chat-v3-0324:free", third)
        attempted.add(third!!)

        // Also exhaust remaining OpenRouter defaults
        ModelDiscoveryService.defaultModelsFor(ProviderType.OPENROUTER).forEach {
            attempted.add(it.lowercase())
        }
        val exhausted = ModelDiscoveryService.selectNextFreeModel(ProviderType.OPENROUTER, pool, attempted)
        assertNull(exhausted)
    }

    @Test
    fun limitAndUnavailableErrorsTriggerFailoverButAuthErrorsDoNot() {
        assertTrue(ApiHttpException(429, "Rate limit reached for model").isModelLimitOrUnavailableError())
        assertTrue(ApiHttpException(402, "OpenRouter API error: This request requires more credits").isModelLimitOrUnavailableError())
        assertTrue(ApiHttpException(404, "Model not found").isModelLimitOrUnavailableError())
        assertTrue(IllegalStateException("Quota exceeded / RESOURCE_EXHAUSTED").isModelLimitOrUnavailableError())

        assertFalse(MissingApiKeyException().isModelLimitOrUnavailableError())
        assertFalse(ApiHttpException(401, "Invalid API key").isModelLimitOrUnavailableError())
        assertFalse(ApiHttpException(403, "Unauthorized access").isModelLimitOrUnavailableError())
    }

    @Test
    fun simulationFailoverFindsAlternateFreeModelAndCycles() {
        ProviderType.entries.filter { it != ProviderType.LOCAL }.forEach { provider ->
            val initial = provider.defaultModel
            val pool = ModelDiscoveryService.filterFreeModels(
                provider = provider,
                models = ModelDiscoveryService.defaultModelsFor(provider)
            )
            val next = ModelDiscoveryService.selectNextFreeModel(
                provider = provider,
                discoveredModels = pool,
                attemptedModels = setOf(initial.lowercase())
            ) ?: pool.firstOrNull { !it.equals(initial, ignoreCase = true) }

            assertTrue("Provider $provider must have an alternate free model for failover", next != null)
            assertFalse("Simulated failover must switch to a different model", next.equals(initial, ignoreCase = true))
            assertTrue("Simulated failover target must be free", ModelDiscoveryService.isFreeModel(provider, next!!))
        }
    }

    @Test
    fun failoverEventAttributesAndSimulationModeArePreserved() {
        val autoEvent = com.example.apkgod.data.FailoverEvent(
            previousModel = "gemini-4-hydrogen",
            newModel = "gemini-3.8-flash",
            reason = "limit reached",
            provider = ProviderType.GEMINI,
            isSimulation = false
        )
        assertEquals("gemini-4-hydrogen", autoEvent.previousModel)
        assertEquals("gemini-3.8-flash", autoEvent.newModel)
        assertEquals(ProviderType.GEMINI, autoEvent.provider)
        assertFalse(autoEvent.isSimulation)

        val simEvent = com.example.apkgod.data.FailoverEvent(
            previousModel = "qwen/qwen-2.5-coder-32b-instruct:free",
            newModel = "meta-llama/llama-3.3-70b-instruct:free",
            reason = "Simulated rate limit (HTTP 429)",
            provider = ProviderType.OPENROUTER,
            isSimulation = true
        )
        assertTrue(simEvent.isSimulation)
        assertEquals("Simulated rate limit (HTTP 429)", simEvent.reason)
        assertEquals(ProviderType.OPENROUTER, simEvent.provider)
    }
}

