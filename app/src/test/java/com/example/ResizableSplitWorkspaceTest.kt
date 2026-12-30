package com.example

import com.example.apkgod.ui.SplitAxisMode
import com.example.apkgod.ui.SplitWorkspaceMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResizableSplitWorkspaceTest {

    @Test
    fun clampRatio_keepsValuesWithinBoundsAndHandlesNonFinite() {
        assertEquals(SplitWorkspaceMath.MIN_RATIO, SplitWorkspaceMath.clampRatio(0.05f), 0.0001f)
        assertEquals(SplitWorkspaceMath.MAX_RATIO, SplitWorkspaceMath.clampRatio(0.95f), 0.0001f)
        assertEquals(0.62f, SplitWorkspaceMath.clampRatio(0.62f), 0.0001f)
        assertEquals(SplitWorkspaceMath.DEFAULT_RATIO, SplitWorkspaceMath.clampRatio(Float.NaN), 0.0001f)
        assertEquals(SplitWorkspaceMath.DEFAULT_RATIO, SplitWorkspaceMath.clampRatio(Float.POSITIVE_INFINITY), 0.0001f)
    }

    @Test
    fun applyDragDelta_movesRatioProportionallyAndClamps() {
        val increased = SplitWorkspaceMath.applyDragDelta(
            currentRatio = 0.50f,
            deltaPx = 100f,
            totalSizePx = 1000f
        )
        assertEquals(0.60f, increased, 0.0001f)

        val clampedMax = SplitWorkspaceMath.applyDragDelta(
            currentRatio = 0.72f,
            deltaPx = 200f,
            totalSizePx = 1000f
        )
        assertEquals(SplitWorkspaceMath.MAX_RATIO, clampedMax, 0.0001f)

        val clampedMin = SplitWorkspaceMath.applyDragDelta(
            currentRatio = 0.25f,
            deltaPx = -200f,
            totalSizePx = 1000f
        )
        assertEquals(SplitWorkspaceMath.MIN_RATIO, clampedMin, 0.0001f)
    }

    @Test
    fun applyDragDelta_snapsToCenterWhenRequested() {
        val snapped = SplitWorkspaceMath.applyDragDelta(
            currentRatio = 0.49f,
            deltaPx = 15f,
            totalSizePx = 1000f,
            snapToCenter = true
        )
        assertEquals(SplitWorkspaceMath.DEFAULT_RATIO, snapped, 0.0001f)

        val untouchedOnInvalidAxis = SplitWorkspaceMath.applyDragDelta(
            currentRatio = 0.40f,
            deltaPx = 50f,
            totalSizePx = 0f
        )
        assertEquals(0.40f, untouchedOnInvalidAxis, 0.0001f)
    }

    @Test
    fun resolveIsHorizontal_handlesPhoneTabletAndManualOverrides() {
        // Portrait phone in AUTO stacks vertically
        assertFalse(
            SplitWorkspaceMath.resolveIsHorizontal(
                axisMode = SplitAxisMode.AUTO,
                availableWidthDp = 390f,
                availableHeightDp = 760f
            )
        )
        // Landscape phone (>= 480dp & wide aspect) switches to side-by-side in AUTO
        assertTrue(
            SplitWorkspaceMath.resolveIsHorizontal(
                axisMode = SplitAxisMode.AUTO,
                availableWidthDp = 760f,
                availableHeightDp = 340f
            )
        )
        // Tablet / unfolded foldable in AUTO uses side-by-side
        assertTrue(
            SplitWorkspaceMath.resolveIsHorizontal(
                axisMode = SplitAxisMode.AUTO,
                availableWidthDp = 700f,
                availableHeightDp = 820f
            )
        )
        // Forced VERTICAL overrides even wide tablet
        assertFalse(
            SplitWorkspaceMath.resolveIsHorizontal(
                axisMode = SplitAxisMode.VERTICAL,
                availableWidthDp = 960f,
                availableHeightDp = 720f
            )
        )
        // Forced HORIZONTAL works on >= 380dp screens but guards ultra-narrow panes
        assertTrue(
            SplitWorkspaceMath.resolveIsHorizontal(
                axisMode = SplitAxisMode.HORIZONTAL,
                availableWidthDp = 400f,
                availableHeightDp = 700f
            )
        )
        assertFalse(
            SplitWorkspaceMath.resolveIsHorizontal(
                axisMode = SplitAxisMode.HORIZONTAL,
                availableWidthDp = 320f,
                availableHeightDp = 700f
            )
        )
    }

    @Test
    fun formatPercentPair_sumsTo100AndCyclesAxisModes() {
        assertEquals(50 to 50, SplitWorkspaceMath.formatPercentPair(0.5f))
        assertEquals(22 to 78, SplitWorkspaceMath.formatPercentPair(0.1f))
        assertEquals(78 to 22, SplitWorkspaceMath.formatPercentPair(0.9f))

        assertEquals(SplitAxisMode.HORIZONTAL, SplitAxisMode.AUTO.next())
        assertEquals(SplitAxisMode.VERTICAL, SplitAxisMode.HORIZONTAL.next())
        assertEquals(SplitAxisMode.AUTO, SplitAxisMode.VERTICAL.next())
    }
}
