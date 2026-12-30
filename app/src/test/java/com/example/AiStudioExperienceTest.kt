package com.example

import com.example.apkgod.data.PendingAiPatchBuilder
import com.example.apkgod.data.ProjectFileExtractor
import com.example.apkgod.data.WorkspaceCheckpoint
import com.example.apkgod.data.WorkspaceCheckpointManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiStudioExperienceTest {

    @Test
    fun `extractStreamingProgress parses partial json summary and active streaming file`() {
        val partialJson = """
            ```json
            {
              "summary": "Building a Material 3 Calculator with history sheet",
              "files": [
                {
                  "path": "app/src/main/res/values/strings.xml",
                  "content": "<resources>\n  <string name=\"app_name\">Calc</string>\n</resources>"
                },
                {
                  "path": "app/src/main/java/com/example/calc/MainActivity.kt",
                  "content": "package com.example.calc\n\nimport androidx.compose.material3.*\n@Composable\nfun CalcScreen() {"
        """.trimIndent()

        val progress = ProjectFileExtractor.extractStreamingProgress(partialJson)
        assertEquals("Building a Material 3 Calculator with history sheet", progress.summary)
        assertEquals("Writing MainActivity.kt", progress.stageLabel)
        assertEquals(2, progress.files.size)
        assertEquals(1, progress.completedCount)
        assertTrue(progress.files[0].isComplete)
        assertEquals(3, progress.files[0].lineCount)
        assertFalse(progress.files[1].isComplete)
        assertEquals("app/src/main/java/com/example/calc/MainActivity.kt", progress.activeFilePath)
        assertEquals(5, progress.activeLineCount)
    }

    @Test
    fun `extractStreamingProgress handles incomplete summary before files array starts`() {
        val partialSummary = """{"summary": "Designing dark-mode weather dashboard with hourly"""
        val progress = ProjectFileExtractor.extractStreamingProgress(partialSummary)
        assertEquals("Designing dark-mode weather dashboard with hourly", progress.summary)
        assertEquals("Planning architecture", progress.stageLabel)
        assertTrue(progress.files.isEmpty())
    }

    @Test
    fun `extractStreamingProgress handles file fences including active unclosed fence`() {
        val fenceStream = """
            Creating your interactive quiz app.

            ```file:index.html
            <!DOCTYPE html>
            <html><body>Quiz</body></html>
            ```

            ```file:app.js
            const score = 0;
            function nextQuestion() {
        """.trimIndent()

        val progress = ProjectFileExtractor.extractStreamingProgress(fenceStream)
        assertEquals("Creating your interactive quiz app.", progress.summary)
        assertEquals("Writing app.js", progress.stageLabel)
        assertEquals(2, progress.files.size)
        assertTrue(progress.files[0].isComplete)
        assertFalse(progress.files[1].isComplete)
        assertEquals("app.js", progress.activeFilePath)
        assertEquals(2, progress.activeLineCount)
    }

    @Test
    fun `workspace checkpoint manager increments versions, finds by message id, and caps history`() {
        var list = emptyList<WorkspaceCheckpoint>()
        val emptyMap = emptyMap<String, String>()
        val files1 = mapOf("MainActivity.kt" to "class MainActivity")
        val patch1 = PendingAiPatchBuilder.build(emptyMap, files1, isFreshAppRequest = true, title = "Initial")!!

        val (cp1, list1) = WorkspaceCheckpointManager.record(
            existing = list,
            id = 10L,
            title = "Build calculator",
            summary = "v1 summary",
            beforeFiles = emptyMap,
            afterFiles = files1,
            patch = patch1,
            assistantMessageId = "101"
        )
        list = list1
        assertEquals(1, cp1.versionNumber)
        assertEquals(cp1, WorkspaceCheckpointManager.findForMessage(list, "101"))
        assertNull(WorkspaceCheckpointManager.findForMessage(list, "999"))

        val files2 = mapOf("MainActivity.kt" to "class MainActivity\nfun extra() {}")
        val patch2 = PendingAiPatchBuilder.build(files1, files2, isFreshAppRequest = false, title = "Add extra")!!
        val (cp2, list2) = WorkspaceCheckpointManager.record(
            existing = list,
            id = 11L,
            title = "Add extra",
            summary = "v2 summary",
            beforeFiles = files1,
            afterFiles = files2,
            patch = patch2,
            assistantMessageId = "102"
        )
        assertEquals(2, cp2.versionNumber)
        assertEquals(2, list2.size)
        assertNotNull(WorkspaceCheckpointManager.findForMessage(list2, "102"))

        // Verify cap at MAX_CHECKPOINTS
        var capped = list2
        for (idx in 3..30) {
            val next = WorkspaceCheckpointManager.record(
                existing = capped,
                id = idx.toLong(),
                title = "Step $idx",
                summary = "",
                beforeFiles = files1,
                afterFiles = files2,
                patch = patch2
            )
            capped = next.second
        }
        assertEquals(WorkspaceCheckpointManager.MAX_CHECKPOINTS, capped.size)
        assertEquals(30, capped.last().versionNumber)
    }

    @Test
    fun `appendUserSystemInstructions appends trimmed rules only when non blank`() {
        val base = "Base generator prompt"
        assertEquals(base, com.example.apkgod.viewmodel.MainViewModel.appendUserSystemInstructions(base, "   "))

        val merged = com.example.apkgod.viewmodel.MainViewModel.appendUserSystemInstructions(
            baseInstruction = base,
            customInstructions = "  Always use dark emerald accents.  "
        )
        assertTrue(merged.startsWith(base))
        assertTrue(merged.contains("Custom User AI Instructions"))
        assertTrue(merged.contains("Always use dark emerald accents."))
    }

    @Test
    fun `ai instruction presets distinguish web vs android and avoid duplicate rules`() {
        val webPresets = com.example.apkgod.ui.AiInstructionPresets.forTarget(com.example.apkgod.data.ProjectTargetType.WEB_APP)
        val androidPresets = com.example.apkgod.ui.AiInstructionPresets.forTarget(com.example.apkgod.data.ProjectTargetType.NATIVE_ANDROID)
        assertTrue(webPresets.any { it.id == "web_localstorage" })
        assertTrue(androidPresets.any { it.id == "android_m3" })

        val rule = webPresets.first().ruleText
        val once = com.example.apkgod.ui.AiInstructionPresets.appendPresetRule("", rule)
        assertEquals("- $rule", once)
        val twice = com.example.apkgod.ui.AiInstructionPresets.appendPresetRule(once, rule)
        assertEquals(once, twice)
    }

    @Test
    fun `settings search finds ai instructions entry`() {
        val results = com.example.apkgod.ui.SettingsSearchCatalog.filter("instructions")
        assertTrue(results.any { it.id == "ai_system_instructions" })
    }

    @Test
    fun `prompt compaction preserves custom ai instructions placed before snapshot marker`() {
        val headerWithRules = com.example.apkgod.viewmodel.MainViewModel.appendUserSystemInstructions(
            baseInstruction = "Generator system prompt",
            customInstructions = "Always enforce WCAG AAA contrast and haptic feedback."
        )
        val hugeSnapshot = "file content line\n".repeat(400)
        val systemInstruction = "$headerWithRules\nCurrent project files for reference:\n$hugeSnapshot"

        val compacted = com.example.apkgod.data.OpenAiCompatibleProvider.compactConversationForPromptLimit(
            systemInstruction = systemInstruction,
            history = emptyList(),
            prompt = "Add a settings toggle",
            promptTokenLimit = 600
        )

        assertNotNull(compacted)
        val compactedSys = compacted!!.systemInstruction.orEmpty()
        assertTrue(compactedSys.contains("Always enforce WCAG AAA contrast and haptic feedback."))
        assertTrue(compactedSys.length < systemInstruction.length)
    }
}
