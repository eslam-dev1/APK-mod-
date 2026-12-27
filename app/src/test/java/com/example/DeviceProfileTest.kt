package com.example

import com.example.apkgod.data.DeviceCutoutType
import com.example.apkgod.data.DeviceFrameState
import com.example.apkgod.data.DeviceProfiles
import com.example.apkgod.data.NavigationStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceProfileTest {

    @Test
    fun verifiesPresetProfilesAndDimensions() {
        val pixel8 = DeviceProfiles.PIXEL_8
        assertEquals("Pixel 8", pixel8.name)
        assertEquals(412, pixel8.screenWidthDp)
        assertEquals(892, pixel8.screenHeightDp)
        assertEquals("Compact Width", pixel8.windowSizeClass)
        assertEquals(DeviceCutoutType.CENTER_PUNCH_HOLE, pixel8.cutoutType)
        assertFalse(pixel8.isTablet)

        // Portrait dimensions
        val (portW, portH) = pixel8.getDimensions(isLandscape = false)
        assertEquals(412, portW)
        assertEquals(892, portH)

        // Landscape dimensions (swapped)
        val (landW, landH) = pixel8.getDimensions(isLandscape = true)
        assertEquals(892, landW)
        assertEquals(412, landH)
    }

    @Test
    fun verifiesResponsiveFitCanvasProfile() {
        val fit = DeviceProfiles.FIT_CANVAS
        assertTrue(fit.isResponsive)
        val (w, h) = fit.getDimensions(isLandscape = false)
        assertEquals(0, w)
        assertEquals(0, h)
        assertEquals("Adaptive", fit.windowSizeClass)
    }

    @Test
    fun verifiesTabletProfileExpandedSizeClass() {
        val tablet = DeviceProfiles.TABLET_SCREEN
        assertEquals(640, tablet.screenWidthDp)
        assertEquals(960, tablet.screenHeightDp)
        assertEquals("Medium Width", tablet.windowSizeClass)
        assertTrue(tablet.isTablet)
    }

    @Test
    fun verifiesDeviceFrameStateCustomDimensions() {
        val state = DeviceFrameState(
            selectedProfile = DeviceProfiles.CUSTOM,
            customWidthDp = 375,
            customHeightDp = 812,
            isLandscape = false
        )
        val (w, h) = state.getDimensions()
        assertEquals(375, w)
        assertEquals(812, h)

        val landscapeState = state.copy(isLandscape = true)
        val (landW, landH) = landscapeState.getDimensions()
        assertEquals(812, landW)
        assertEquals(375, landH)
    }

    @Test
    fun verifiesProfileLookupById() {
        assertEquals(DeviceProfiles.GALAXY_S24, DeviceProfiles.findById("galaxy_s24"))
        assertEquals(DeviceProfiles.COMPACT_PHONE, DeviceProfiles.findById("compact_phone"))
        assertEquals(DeviceProfiles.FOLDABLE_COVER, DeviceProfiles.findById("foldable_cover"))
        // Fallback for unknown ID
        assertEquals(DeviceProfiles.PIXEL_8, DeviceProfiles.findById("non_existent_profile"))
    }
}
