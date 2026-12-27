package com.example

import com.example.apkgod.ui.WindowHeightClass
import com.example.apkgod.ui.WindowSizeClass
import com.example.apkgod.ui.WindowWidthClass
import com.example.apkgod.ui.classifyAdaptiveDisplaySpec
import com.example.apkgod.ui.computeBoundedFontSizeSp
import com.example.apkgod.ui.computeScaledDimensionDp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveDisplaySpecTest {

    @Test
    fun `narrow compact phone enables stacked controls and compact padding`() {
        val spec = classifyAdaptiveDisplaySpec(
            screenWidthDp = 320,
            screenHeightDp = 568,
            fontScale = 1.0f
        )

        assertEquals(WindowWidthClass.COMPACT, spec.widthClass)
        assertEquals(WindowHeightClass.MEDIUM, spec.heightClass)
        assertTrue(spec.windowSizeClass.isCompactWidth)
        assertTrue(spec.isNarrowPhone)
        assertTrue(spec.isCompactWidth)
        assertFalse(spec.useNavigationRail)
        assertTrue(spec.stackCompactControls)
        assertEquals(10, spec.horizontalPaddingDp)
        assertEquals(1, spec.gridColumns)
        assertTrue(spec.maxDialogHeightDp <= 568)
    }

    @Test
    fun `standard portrait phone uses bottom navigation bar and normal padding`() {
        val spec = classifyAdaptiveDisplaySpec(
            screenWidthDp = 412,
            screenHeightDp = 915,
            fontScale = 1.0f
        )

        assertEquals(WindowWidthClass.COMPACT, spec.widthClass)
        assertEquals(WindowHeightClass.EXPANDED, spec.heightClass)
        assertFalse(spec.isNarrowPhone)
        assertFalse(spec.useNavigationRail)
        assertFalse(spec.stackCompactControls)
        assertEquals(14, spec.horizontalPaddingDp)
        assertEquals(10, spec.verticalPaddingDp)
        assertEquals(48, spec.minTouchTarget.value.toInt())
        assertEquals("compact", spec.adaptiveValue("compact", "medium", "expanded"))
    }

    @Test
    fun `landscape phone switches to navigation rail and caps dialog height`() {
        val spec = classifyAdaptiveDisplaySpec(
            screenWidthDp = 780,
            screenHeightDp = 360,
            fontScale = 1.0f
        )

        assertEquals(WindowWidthClass.MEDIUM, spec.widthClass)
        assertEquals(WindowHeightClass.COMPACT, spec.heightClass)
        assertTrue(spec.windowSizeClass.isMediumWidth)
        assertTrue(spec.windowSizeClass.isCompactHeight)
        assertTrue(spec.isLandscape)
        assertTrue(spec.isCompactHeight)
        assertTrue(spec.useNavigationRail)
        assertEquals(6, spec.verticalPaddingDp)
        assertEquals(2, spec.gridColumns)
        assertTrue(spec.maxDialogHeightDp in 240..340)
        assertTrue(spec.maxSheetListHeightDp in 130..200)
        assertEquals("medium", spec.adaptiveValue("compact", "medium", "expanded"))
    }

    @Test
    fun `expanded tablet uses rail and wider content container`() {
        val spec = classifyAdaptiveDisplaySpec(
            screenWidthDp = 1024,
            screenHeightDp = 800,
            fontScale = 1.0f
        )

        assertEquals(WindowWidthClass.EXPANDED, spec.widthClass)
        assertTrue(spec.windowSizeClass.isExpandedWidth)
        assertTrue(spec.useNavigationRail)
        assertEquals(20, spec.horizontalPaddingDp)
        assertEquals(880, spec.contentMaxWidthDp)
        assertEquals(3, spec.gridColumns)
        assertEquals("expanded", spec.adaptiveValue("compact", "medium", "expanded"))
    }

    @Test
    fun `large accessibility font scale triggers stacked compact controls`() {
        val spec = classifyAdaptiveDisplaySpec(
            screenWidthDp = 412,
            screenHeightDp = 892,
            fontScale = 1.35f
        )

        assertTrue(spec.isLargeFontScale)
        assertTrue(spec.stackCompactControls)
        assertEquals(1.35f, spec.fontScale, 0.001f)
    }

    @Test
    fun `window size class factory classifies boundaries accurately`() {
        val compact = WindowSizeClass.from(widthDp = 599, heightDp = 479)
        assertTrue(compact.isCompactWidth)
        assertTrue(compact.isCompactHeight)

        val medium = WindowSizeClass.from(widthDp = 600, heightDp = 480)
        assertTrue(medium.isMediumWidth)
        assertTrue(medium.isMediumHeight)

        val expanded = WindowSizeClass.from(widthDp = 840, heightDp = 900)
        assertTrue(expanded.isExpandedWidth)
        assertTrue(expanded.isExpandedHeight)
    }

    @Test
    fun `scaled dimension and bounded font size helpers stay within safe limits`() {
        assertEquals(18, computeScaledDimensionDp(baseDp = 24, screenWidthDp = 300))
        assertEquals(24, computeScaledDimensionDp(baseDp = 24, screenWidthDp = 412))
        assertEquals(32, computeScaledDimensionDp(baseDp = 24, screenWidthDp = 900))

        // At 1.0x fontScale, sp remains unchanged
        assertEquals(14f, computeBoundedFontSizeSp(baseSp = 14f, fontScale = 1.0f), 0.01f)
        // At extreme 2.0x fontScale, effective sp (sp * 2.0) is capped to maxEffectiveSp (14 * 1.35 = 18.9)
        val boundedAt2x = computeBoundedFontSizeSp(baseSp = 14f, fontScale = 2.0f)
        assertEquals(14f * 1.35f, boundedAt2x * 2.0f, 0.05f)
    }
}
