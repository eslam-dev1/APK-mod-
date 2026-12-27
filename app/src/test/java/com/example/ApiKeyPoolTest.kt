package com.example

import com.example.apkgod.data.AiSettings
import com.example.apkgod.data.ApiHttpException
import com.example.apkgod.data.ApiKeyPool
import com.example.apkgod.data.MissingApiKeyException
import com.example.apkgod.data.ProviderType
import com.example.apkgod.data.isKeyAuthOrLimitError
import com.example.apkgod.ui.SettingsSearchCatalog
import com.example.apkgod.ui.SettingsSubPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ApiKeyPoolTest {

    @Test
    fun sanitizeBackupsDeduplicatesTrimsAndCapsAtFive() {
        val raw = listOf(
            "  primary-key  ",
            "",
            "backup-1",
            " backup-1 ",
            "backup-2",
            "backup-3",
            "backup-4",
            "backup-5",
            "backup-6"
        )
        val result = ApiKeyPool.sanitizeBackups("primary-key", raw)
        assertEquals(
            listOf("backup-1", "backup-2", "backup-3", "backup-4", "backup-5"),
            result
        )
    }

    @Test
    fun buildPoolOrdersPrimaryFirstAndFallsBackWhenPrimaryBlank() {
        val settingsWithPrimary = AiSettings(
            geminiApiKey = "AIzaPrimary1234",
            backupApiKeys = mapOf(
                ProviderType.GEMINI to listOf("AIzaBackupA", "AIzaBackupB", "AIzaPrimary1234")
            )
        )
        assertEquals(
            listOf("AIzaPrimary1234", "AIzaBackupA", "AIzaBackupB"),
            settingsWithPrimary.keyPoolFor(ProviderType.GEMINI)
        )

        val settingsBackupOnly = AiSettings(
            groqApiKey = "",
            backupApiKeys = mapOf(
                ProviderType.GROQ to listOf("gsk_backup_only_1", "gsk_backup_only_2")
            )
        )
        assertEquals(
            listOf("gsk_backup_only_1", "gsk_backup_only_2"),
            settingsBackupOnly.keyPoolFor(ProviderType.GROQ)
        )
    }

    @Test
    fun promoteBackupSwapsPrimaryAndKeepsOldPrimaryAsBackup() {
        val (newPrimary, newBackups) = ApiKeyPool.promoteBackup(
            primaryKey = "AIzaOldPrimary",
            currentBackups = listOf("AIzaBackup1", "AIzaBackup2"),
            backupToPromote = "AIzaBackup2"
        )
        assertEquals("AIzaBackup2", newPrimary)
        assertEquals(listOf("AIzaOldPrimary", "AIzaBackup1"), newBackups)
    }

    @Test
    fun maskKeyHidesSensitiveMiddleCharacters() {
        assertEquals("", ApiKeyPool.maskKey("   "))
        assertEquals("••••••••", ApiKeyPool.maskKey("12345678"))
        assertEquals("abc••••890", ApiKeyPool.maskKey("abc4567890"))
        assertEquals("AIzaSy••••••9xQ2", ApiKeyPool.maskKey("AIzaSyABCDEFGHIJ9xQ2"))
    }

    @Test
    fun keyAuthAndLimitErrorClassifierMatchesExpectedFailures() {
        assertTrue(MissingApiKeyException().isKeyAuthOrLimitError())
        assertTrue(ApiHttpException(401, "Unauthorized").isKeyAuthOrLimitError())
        assertTrue(ApiHttpException(402, "Payment required").isKeyAuthOrLimitError())
        assertTrue(ApiHttpException(403, "Forbidden").isKeyAuthOrLimitError())
        assertTrue(ApiHttpException(429, "Too many requests").isKeyAuthOrLimitError())
        assertTrue(IOException("API_KEY_INVALID: bad key").isKeyAuthOrLimitError())
        assertTrue(IOException("Quota exceeded for project").isKeyAuthOrLimitError())
        assertFalse(ApiHttpException(500, "Internal server error").isKeyAuthOrLimitError())
        assertFalse(IOException("Network socket closed").isKeyAuthOrLimitError())
    }

    @Test
    fun searchCatalogIndexesBackupApiKeys() {
        assertTrue(SettingsSearchCatalog.filter("backup").any { it.subPage == SettingsSubPage.AI_MODELS })
        assertTrue(SettingsSearchCatalog.filter("rotate").any { it.subPage == SettingsSubPage.AI_MODELS })
    }
}
