package com.example

import com.example.apkgod.ui.LlmPresetProfiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LlmPresetProfilesTest {

    @Test
    fun presetProfilesContainExpectedConfigurations() {
        val entries = LlmPresetProfiles.entries
        assertTrue(entries.isNotEmpty())

        val balanced = entries.first { it.id == "gemini_balanced" }
        assertEquals("Gemini Balanced", balanced.title)
        assertEquals(0.7f, balanced.temperature)

        val coder = entries.first { it.id == "openrouter_coder" }
        assertEquals(0.2f, coder.temperature)

        val local = entries.first { it.id == "local_offline" }
        assertEquals("Local LLM", local.provider.displayName)
    }
}
