package com.example.apkgod.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsPersistenceTest {

    @Test
    fun manualModelSurvivesRestart() {
        val saved = modelForPersistence(
            provider = ProviderType.GEMINI,
            modelName = "models/gemini-2.5-pro",
            autoSelectModel = false
        )
        assertEquals("gemini-2.5-pro", saved)
        assertEquals("gemini-2.5-pro", modelForRestore(ProviderType.GEMINI, saved, false))
    }

    @Test
    fun manualModelIsNotRewrittenToDefault() {
        val saved = modelForPersistence(ProviderType.GROQ, "my-private-model", false)
        assertEquals("my-private-model", saved)
        assertEquals("my-private-model", modelForRestore(ProviderType.GROQ, saved, false))
    }

    @Test
    fun autoSelectedModelIsStillValidated() {
        val provider = ProviderType.GEMINI
        val saved = modelForPersistence(provider, "gemini-2.5-pro", true)
        assertEquals(provider.defaultModel, saved)
    }

    @Test
    fun blankModelFallsBackToProviderDefault() {
        assertEquals(ProviderType.OPENAI.defaultModel, modelForRestore(ProviderType.OPENAI, null, true))
        assertEquals(ProviderType.OPENAI.defaultModel, modelForRestore(ProviderType.OPENAI, "   ", false))
    }
}
