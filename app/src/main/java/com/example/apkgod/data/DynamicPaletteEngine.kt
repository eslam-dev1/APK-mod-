package com.example.apkgod.data

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class CustomPaletteConfig(
    val name: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val tertiaryHex: Long,
    val surfaceHex: Long
) {
    val primaryColor: Color get() = Color(primaryHex)
    val secondaryColor: Color get() = Color(secondaryHex)
    val tertiaryColor: Color get() = Color(tertiaryHex)
    val surfaceColor: Color get() = Color(surfaceHex)
}

object DynamicPaletteEngine {

    private val _customPalette = MutableStateFlow(
        CustomPaletteConfig(
            name = "Custom Dynamic M3",
            primaryHex = 0xFF6750A4, // Material Purple seed
            secondaryHex = 0xFF625B71,
            tertiaryHex = 0xFF7D5260,
            surfaceHex = 0xFFFEF7FF
        )
    )
    val customPalette: StateFlow<CustomPaletteConfig> = _customPalette.asStateFlow()

    val presetPalettes = listOf(
        CustomPaletteConfig("Material Purple", 0xFF6750A4, 0xFF625B71, 0xFF7D5260, 0xFFFEF7FF),
        CustomPaletteConfig("Emerald Ocean", 0xFF006A6A, 0xFF4A6363, 0xFF6B5778, 0xFFF4FBFB),
        CustomPaletteConfig("Sunset Coral", 0xFF9C413F, 0xFF775654, 0xFF715B32, 0xFFFFFAF9),
        CustomPaletteConfig("Cyberpunk Neon", 0xFF00E676, 0xFF2979FF, 0xFFFFEA00, 0xFF121212),
        CustomPaletteConfig("Monochrome Slate", 0xFF475569, 0xFF64748B, 0xFF475569, 0xFFF8FAFC)
    )

    fun updatePalette(config: CustomPaletteConfig) {
        _customPalette.value = config
    }

    /**
     * Generates harmonious secondary, tertiary, and surface tones from a single seed hex code.
     */
    fun generateFromSeedHex(seedHexStr: String, name: String = "Custom Hex"): CustomPaletteConfig? {
        val clean = seedHexStr.trim().removePrefix("#")
        val primaryLong = clean.toLongOrNull(16) ?: return null
        val primaryColor = Color(0xFF000000 or primaryLong)

        // Derive secondary (shifted hue/shade) and tertiary (complementary tint)
        val secondaryLong = shiftColorTone(primaryLong, 30, 0.85f)
        val tertiaryLong = shiftColorTone(primaryLong, 150, 0.90f)
        val surfaceLong = if (isDarkHex(primaryLong)) 0xFF1E1E24 else 0xFFFBF8FF

        return CustomPaletteConfig(
            name = name,
            primaryHex = 0xFF000000 or primaryLong,
            secondaryHex = 0xFF000000 or secondaryLong,
            tertiaryHex = 0xFF000000 or tertiaryLong,
            surfaceHex = surfaceLong
        )
    }

    private fun shiftColorTone(hex: Long, hueDelta: Int, brightnessFactor: Float): Long {
        val r = ((hex shr 16) and 0xFF).toFloat() * brightnessFactor
        val g = ((hex shr 8) and 0xFF).toFloat() * brightnessFactor
        val b = (hex and 0xFF).toFloat() * brightnessFactor
        val nr = r.coerceIn(20f, 240f).toLong()
        val ng = g.coerceIn(20f, 240f).toLong()
        val nb = b.coerceIn(20f, 240f).toLong()
        return (nr shl 16) or (ng shl 8) or nb
    }

    private fun isDarkHex(hex: Long): Boolean {
        val r = (hex shr 16) and 0xFF
        val g = (hex shr 8) and 0xFF
        val b = hex and 0xFF
        val luminance = (0.299 * r + 0.587 * g + 0.114 * b)
        return luminance < 128.0
    }
}
