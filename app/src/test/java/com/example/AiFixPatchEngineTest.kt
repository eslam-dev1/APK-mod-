package com.example

import com.example.apkgod.data.AiFixPatchEngine
import com.example.apkgod.data.CodeDiagnostic
import com.example.apkgod.data.DiagnosticSeverity
import com.example.apkgod.data.DiagnosticSource
import com.example.apkgod.data.DiffLineKind
import com.example.apkgod.data.ProjectTargetType
import com.example.apkgod.data.TerminalLogEntry
import com.example.apkgod.data.TerminalLogType
import com.example.apkgod.viewmodel.ConsoleLogLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiFixPatchEngineTest {

    @Test
    fun `parseAiFixResponse extracts JSON files, computes diff stats, and merges unchanged files`() {
        val currentFiles = linkedMapOf(
            "index.html" to "<html><body><button onclick=\"run()\">Go</button></body></html>",
            "script.js" to "function start() {\n  console.log('hi');\n}"
        )

        val aiRaw = """
            ```json
            {
              "rootCause": "The button calls run() which is undefined; script.js defines start().",
              "summary": "Defined run() in script.js so button click works.",
              "files": [
                {
                  "path": "script.js",
                  "content": "function run() {\n  start();\n}\nfunction start() {\n  console.log('hi');\n}"
                }
              ]
            }
            ```
        """.trimIndent()

        val proposal = AiFixPatchEngine.parseAiFixResponse(
            proposalId = 1L,
            rawResponse = aiRaw,
            currentFiles = currentFiles,
            title = "Fix Console Error",
            targetLabel = "script.js:1",
            modelUsed = "gemini-2.5-flash",
            durationMs = 840L
        )

        assertNotNull(proposal)
        proposal!!
        assertTrue(proposal.rootCause.contains("run()"))
        assertEquals(1, proposal.patchFiles.size)
        val change = proposal.patchFiles.first()
        assertEquals("script.js", change.path)
        assertEquals(3, change.addedLines)
        assertEquals(0, change.removedLines)
        assertTrue(change.diffLines.any { it.kind == DiffLineKind.ADDED && it.text.contains("function run()") })
        // Preserves unmodified files in fullMergedFiles
        assertEquals(currentFiles["index.html"], proposal.fullMergedFiles["index.html"])
    }

    @Test
    fun `parseAiFixResponse applies targeted search and replace patches`() {
        val currentFiles = linkedMapOf(
            "MainActivity.kt" to "package com.demo\nclass MainActivity {\n  fun greet() = println(missingVar)\n}"
        )

        val aiRaw = """
            {
              "rootCause": "missingVar was never declared.",
              "summary": "Replaced missingVar with a string literal.",
              "patches": [
                {
                  "path": "MainActivity.kt",
                  "search": "println(missingVar)",
                  "replace": "println(\"Hello\")"
                }
              ]
            }
        """.trimIndent()

        val proposal = AiFixPatchEngine.parseAiFixResponse(
            proposalId = 2L,
            rawResponse = aiRaw,
            currentFiles = currentFiles,
            title = "Fix Compilation Error",
            targetLabel = "MainActivity.kt:3",
            modelUsed = "test-model",
            durationMs = 450L
        )

        assertNotNull(proposal)
        proposal!!
        assertTrue(proposal.fullMergedFiles["MainActivity.kt"]!!.contains("println(\"Hello\")"))
        assertEquals(1, proposal.totalAddedLines)
        assertEquals(1, proposal.totalRemovedLines)
    }

    @Test
    fun `parseAiFixResponse returns null when files are unchanged`() {
        val currentFiles = linkedMapOf("index.html" to "<h1>Hi</h1>")
        val aiRaw = """{"rootCause":"None","summary":"No changes","files":[{"path":"index.html","content":"<h1>Hi</h1>"}]}"""

        val proposal = AiFixPatchEngine.parseAiFixResponse(
            proposalId = 3L,
            rawResponse = aiRaw,
            currentFiles = currentFiles,
            title = "Fix",
            targetLabel = "index.html",
            modelUsed = "test",
            durationMs = 100L
        )

        assertNull(proposal)
    }

    @Test
    fun `buildTerminalLogsFixPrompt includes error details, diagnostics, and prioritized file source`() {
        val logs = listOf(
            TerminalLogEntry(
                id = 10L,
                type = TerminalLogType.ERROR,
                level = ConsoleLogLevel.ERROR,
                tag = "COMPILE",
                message = "Unresolved reference: TextField",
                details = "Add androidx.compose.material3.TextField import",
                source = "MainActivity.kt",
                lineNumber = 14
            )
        )
        val diags = listOf(
            CodeDiagnostic(
                id = "d1",
                filePath = "MainActivity.kt",
                lineNumber = 14,
                severity = DiagnosticSeverity.ERROR,
                source = DiagnosticSource.STATIC,
                code = "KT_MISSING_IMPORT",
                message = "Unresolved reference: TextField"
            )
        )
        val files = linkedMapOf(
            "build.gradle" to "plugins {}",
            "MainActivity.kt" to "package app\nfun Screen() { TextField() }"
        )

        val prompt = AiFixPatchEngine.buildTerminalLogsFixPrompt(
            errorLogs = logs,
            diagnostics = diags,
            projectFiles = files,
            targetType = ProjectTargetType.NATIVE_ANDROID
        )

        assertTrue(prompt.contains("Unresolved reference: TextField"))
        assertTrue(prompt.contains("Add androidx.compose.material3.TextField import"))
        assertTrue(prompt.contains("--- FILE: MainActivity.kt ---"))
    }

    @Test
    fun `AiProgressCalculator is monotonic and stays bounded within stream range`() {
        val expected = com.example.apkgod.data.AiProgressCalculator.estimateExpectedChars(4000)
        val p0 = com.example.apkgod.data.AiProgressCalculator.streamingPercent(0, expected, 16)
        val p1 = com.example.apkgod.data.AiProgressCalculator.streamingPercent(500, expected, p0)
        val p2 = com.example.apkgod.data.AiProgressCalculator.streamingPercent(2500, expected, p1)
        val p3 = com.example.apkgod.data.AiProgressCalculator.streamingPercent(20000, expected, p2)
        val pNoRegress = com.example.apkgod.data.AiProgressCalculator.streamingPercent(200, expected, p2)

        assertEquals(16, p0)
        assertTrue(p1 in 20..88)
        assertTrue(p2 >= p1)
        assertTrue(p3 <= 88)
        assertEquals(p2, pNoRegress)
        assertEquals("0 B", com.example.apkgod.data.AiProgressCalculator.formatBytes(0))
        assertEquals("512 B", com.example.apkgod.data.AiProgressCalculator.formatBytes(512))
        assertEquals("2.0 KB", com.example.apkgod.data.AiProgressCalculator.formatBytes(2048))
    }

    @Test
    fun `buildDiagnosticsFixPrompt includes full target file past 4500 chars`() {
        val longBody = buildString {
            appendLine("package com.example.scicalc")
            repeat(460) { idx ->
                appendLine("fun helper$idx() = $idx // filler line to push target well past 4500 chars")
            }
            appendLine("val brokenLine = \"TARGET_MARKER_LINE_462\"")
        }
        val files = linkedMapOf("app/src/main/java/com/example/scicalc/MainActivity.kt" to longBody)
        val diags = listOf(
            CodeDiagnostic(
                id = "d1",
                filePath = "app/src/main/java/com/example/scicalc/MainActivity.kt",
                lineNumber = 462,
                severity = DiagnosticSeverity.ERROR,
                source = DiagnosticSource.STATIC,
                code = "KT_MISMATCHED_BRACKET",
                message = "Mismatched '}'; expected match for '(' from line 451."
            )
        )
        val prompt = AiFixPatchEngine.buildDiagnosticsFixPrompt(diags, files, ProjectTargetType.NATIVE_ANDROID)
        assertTrue(prompt.contains("TARGET_MARKER_LINE_462"))
    }

    @Test
    fun `parseAiFixResponse handles trailing commas, whitespace drift in patches, and rejects truncated JSON`() {
        val currentFiles = linkedMapOf(
            "MainActivity.kt" to "package com.demo\nclass MainActivity {\n    fun calc() = 1 + 2\n}"
        )
        val trailingCommaAndDrift = """
            {
              "rootCause": "Wrong constant",
              "summary": "Changed 1 + 2 to 2 + 2",
              "patches": [
                {
                  "path": "MainActivity.kt",
                  "search": "  fun calc() = 1 + 2",
                  "replace": "    fun calc() = 2 + 2",
                },
              ],
            }
        """.trimIndent()
        val proposal = AiFixPatchEngine.parseAiFixResponse(
            proposalId = 4L,
            rawResponse = trailingCommaAndDrift,
            currentFiles = currentFiles,
            title = "Fix",
            targetLabel = "MainActivity.kt:3",
            modelUsed = "test",
            durationMs = 200L
        )
        assertNotNull(proposal)
        assertTrue(proposal!!.fullMergedFiles["MainActivity.kt"]!!.contains("fun calc() = 2 + 2"))

        val truncatedFix = """
            {
              "rootCause": "Cut off",
              "files": [
                {"path": "MainActivity.kt", "content": "package com.demo\nclass MainActivity {
        """.trimIndent()
        assertNull(
            AiFixPatchEngine.parseAiFixResponse(
                proposalId = 5L,
                rawResponse = truncatedFix,
                currentFiles = currentFiles,
                title = "Fix",
                targetLabel = "MainActivity.kt:1",
                modelUsed = "test",
                durationMs = 200L
            )
        )
    }
}
