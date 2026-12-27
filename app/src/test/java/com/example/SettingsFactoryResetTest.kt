package com.example

import com.example.apkgod.data.AiSettings
import com.example.apkgod.data.SettingsRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsFactoryResetTest {

    @Test
    fun factoryDefaultsHaveSensibleInitialValues() {
        val defaults = AiSettings()
        assertEquals("gemini", defaults.selectedProvider.id)
        assertEquals(0.7f, defaults.temperature)
        assertEquals(true, defaults.autoSelectModel)
        assertEquals(true, defaults.autoSaveEnabled)
    }
}
