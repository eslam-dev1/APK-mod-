package com.example

import com.example.apkgod.data.DeviceMemoryProfile
import com.example.apkgod.data.LowRamMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceMemoryProfileTest {

    @After
    fun reset() {
        DeviceMemoryProfile.setUserOverride(LowRamMode.AUTO)
        DeviceMemoryProfile.setDetectedForTest(false)
    }

    @Test
    fun lowRamModeOverrideControlsEffectiveFlagAndBudgets() {
        DeviceMemoryProfile.setDetectedForTest(false)
        assertFalse(DeviceMemoryProfile.isLowRamDevice)
        assertEquals(50, DeviceMemoryProfile.editorUndoLimit())
        assertEquals(400, DeviceMemoryProfile.buildLogCap())

        assertTrue(DeviceMemoryProfile.setUserOverride(LowRamMode.ON))
        assertTrue(DeviceMemoryProfile.isLowRamDevice)
        assertEquals(20, DeviceMemoryProfile.editorUndoLimit())
        assertEquals(200, DeviceMemoryProfile.buildLogCap())
        assertEquals(4, DeviceMemoryProfile.syntaxCacheEntries())

        DeviceMemoryProfile.setDetectedForTest(true)
        assertFalse(DeviceMemoryProfile.setUserOverride(LowRamMode.OFF))
        assertFalse(DeviceMemoryProfile.isLowRamDevice)
        assertEquals(50, DeviceMemoryProfile.editorUndoLimit())

        assertTrue(DeviceMemoryProfile.setUserOverride(LowRamMode.AUTO))
        assertTrue(DeviceMemoryProfile.isLowRamDevice)
    }
}
