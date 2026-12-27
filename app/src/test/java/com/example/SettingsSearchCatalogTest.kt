package com.example

import com.example.apkgod.ui.SettingsSearchCatalog
import com.example.apkgod.ui.SettingsSubPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchCatalogTest {

    @Test
    fun blankQueryReturnsEmptyList() {
        assertTrue(SettingsSearchCatalog.filter("").isEmpty())
        assertTrue(SettingsSearchCatalog.filter("   ").isEmpty())
    }

    @Test
    fun matchesSpecificOptionsAcrossAllSubPages() {
        val pingHits = SettingsSearchCatalog.filter("ping")
        assertTrue(pingHits.any { it.subPage == SettingsSubPage.AI_MODELS && it.id == "ai_api_keys_ping" })

        val darkThemeHits = SettingsSearchCatalog.filter("dark theme")
        assertEquals(SettingsSubPage.APPEARANCE, darkThemeHits.first().subPage)
        assertEquals("appearance_theme_mode", darkThemeHits.first().id)

        val apkHits = SettingsSearchCatalog.filter("export apk")
        assertTrue(apkHits.any { it.subPage == SettingsSubPage.BUILD_STORAGE })

        val ggufHits = SettingsSearchCatalog.filter("gguf")
        assertTrue(ggufHits.any { it.subPage == SettingsSubPage.LOCAL_LLM })
    }

    @Test
    fun advancedResultsSignalAutoExpansion() {
        val tempHits = SettingsSearchCatalog.filter("temperature")
        assertTrue(tempHits.first().expandsAiAdvanced)

        val baseApkHits = SettingsSearchCatalog.filter("base apk")
        assertTrue(baseApkHits.first().expandsBuildAdvanced)
    }

    @Test
    fun unknownQueryReturnsEmptyList() {
        assertTrue(SettingsSearchCatalog.filter("zzzz_nonexistent_option_999").isEmpty())
    }
}
