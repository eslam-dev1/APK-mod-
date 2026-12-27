package com.example

import com.example.apkgod.data.CustomPaletteConfig
import com.example.apkgod.data.DynamicPaletteEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DynamicPaletteEngineTest {

    @Test
    fun `generateFromSeedHex parses valid hex and creates harmonic palette`() {
        val result = DynamicPaletteEngine.generateFromSeedHex("#6750A4", "Test Purple")
        assertNotNull(result)
        result!!
        assertEquals("Test Purple", result.name)
        assertEquals(0xFF6750A4, result.primaryHex)
        assertNotNull(result.primaryColor)
        assertNotNull(result.secondaryColor)
        assertNotNull(result.tertiaryColor)
        assertNotNull(result.surfaceColor)
    }

    @Test
    fun `generateFromSeedHex handles hex without hash prefix`() {
        val result = DynamicPaletteEngine.generateFromSeedHex("006A6A", "Teal Seed")
        assertNotNull(result)
        result!!
        assertEquals(0xFF006A6A, result.primaryHex)
    }

    @Test
    fun `generateFromSeedHex returns null for invalid hex strings`() {
        val invalid = DynamicPaletteEngine.generateFromSeedHex("not-a-hex", "Invalid")
        assertNull(invalid)
    }

    @Test
    fun `presetPalettes contains valid predefined M3 options`() {
        val presets = DynamicPaletteEngine.presetPalettes
        assertTrue(presets.isNotEmpty())
        assertTrue(presets.any { it.name == "Material Purple" })
        assertTrue(presets.any { it.name == "Emerald Ocean" })
        assertTrue(presets.any { it.name == "Cyberpunk Neon" })
    }

    @Test
    fun `updatePalette changes active customPalette state`() {
        val custom = CustomPaletteConfig("Custom Test", 0xFF123456, 0xFF654321, 0xFF112233, 0xFFFFFFFF)
        DynamicPaletteEngine.updatePalette(custom)
        assertEquals("Custom Test", DynamicPaletteEngine.customPalette.value.name)
        assertEquals(0xFF123456, DynamicPaletteEngine.customPalette.value.primaryHex)
    }
}
