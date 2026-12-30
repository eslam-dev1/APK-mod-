package com.example

import com.example.apkgod.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class WorkspaceNavigationAndControllerTest {

    @Test
    fun navigationTabConstantsAreDistinct() {
        val coreTabs = listOf(
            MainViewModel.TAB_CHAT,
            MainViewModel.TAB_PREVIEW,
            MainViewModel.TAB_CODE
        )
        val allTabs = coreTabs + listOf(
            MainViewModel.TAB_CONSOLE,
            MainViewModel.TAB_SETTINGS,
            MainViewModel.TAB_STUDIO,
            MainViewModel.TAB_OFFLINE_LLM,
            MainViewModel.TAB_COMPOSE_GEN
        )
        assertEquals(3, coreTabs.toSet().size)
        assertEquals(8, allTabs.toSet().size)
        assertEquals(0, MainViewModel.TAB_CHAT)
        assertEquals(1, MainViewModel.TAB_PREVIEW)
        assertEquals(2, MainViewModel.TAB_CODE)
        assertFalse(allTabs.contains(7))
        assertFalse(allTabs.contains(8))
    }
}
