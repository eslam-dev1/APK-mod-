package com.example

import com.example.apkgod.data.PendingAiPatchBuilder
import com.example.apkgod.data.PendingFileStatus
import com.example.apkgod.ui.PreviewDimensionPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingAiPatchBuilderTest {

    @Test
    fun `builds added and modified changes while skipping unchanged files`() {
        val current = mapOf(
            "index.html" to "<h1>Old</h1>\n<p>Keep</p>",
            "style.css" to "body { color: white; }"
        )
        val proposed = mapOf(
            "index.html" to "<h1>New</h1>\n<p>Keep</p>",
            "style.css" to "body { color: white; }",
            "script.js" to "console.log('hi');"
        )

        val patch = PendingAiPatchBuilder.build(
            currentFiles = current,
            proposedFiles = proposed,
            isFreshAppRequest = false,
            title = "TestModel"
        )

        assertNotNull(patch)
        assertEquals(2, patch!!.changes.size)
        assertEquals("index.html", patch.changes[0].path)
        assertEquals(PendingFileStatus.MODIFIED, patch.changes[0].status)
        assertEquals("script.js", patch.changes[1].path)
        assertEquals(PendingFileStatus.ADDED, patch.changes[1].status)
        assertTrue(patch.totalAddedLines >= 2)
        assertTrue(patch.totalRemovedLines >= 1)

        val appliedSubset = PendingAiPatchBuilder.applySelection(patch, setOf("script.js"))
        assertEquals("<h1>Old</h1>\n<p>Keep</p>", appliedSubset["index.html"])
        assertEquals("console.log('hi');", appliedSubset["script.js"])
    }

    @Test
    fun `returns null when proposed files match current workspace`() {
        val files = mapOf("MainActivity.kt" to "class MainActivity")
        val patch = PendingAiPatchBuilder.build(files, files, isFreshAppRequest = false, title = "Model")
        assertNull(patch)
    }

    @Test
    fun `preview dimension preset swaps width height and size class in landscape`() {
        assertEquals(412, PreviewDimensionPreset.PHONE.resolveWidthDp(false))
        assertEquals(915, PreviewDimensionPreset.PHONE.resolveHeightDp(false))
        assertEquals("Compact", PreviewDimensionPreset.PHONE.resolveSizeClassLabel(false))

        assertEquals(915, PreviewDimensionPreset.PHONE.resolveWidthDp(true))
        assertEquals(412, PreviewDimensionPreset.PHONE.resolveHeightDp(true))
        assertEquals("Expanded", PreviewDimensionPreset.PHONE.resolveSizeClassLabel(true))

        assertEquals(768, PreviewDimensionPreset.TABLET.resolveWidthDp(true))
        assertEquals(1024, PreviewDimensionPreset.TABLET.resolveHeightDp(true))
        assertEquals("Medium", PreviewDimensionPreset.TABLET.resolveSizeClassLabel(true))
    }
}
