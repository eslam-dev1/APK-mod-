package com.example

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.example.apkgod.data.AiSettings
import com.example.apkgod.data.CodeDiagnosticsEngine
import com.example.apkgod.data.DiagnosticSeverity
import com.example.apkgod.data.LivePreviewBundler
import com.example.apkgod.data.PendingAiPatchBuilder
import com.example.apkgod.data.ProjectBuildChecker
import com.example.apkgod.data.ProjectZipImporter
import com.example.apkgod.data.ProviderType
import com.example.apkgod.data.ReactTsxPreviewBundler
import com.example.apkgod.data.SettingsRepository
import com.example.apkgod.data.WorkspaceCheckpoint
import com.example.apkgod.data.WorkspaceCheckpointManager
import com.example.apkgod.ui.CodeSyntaxHighlighter
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsPersistenceAndStabilityTest {

    @Test
    fun saveAndReloadPreservesSelectedProviderAndModel() {
        val cases = listOf(
            ProviderType.GROQ to "llama-3.3-70b-versatile",
            ProviderType.OPENROUTER to "qwen/qwen-2.5-coder-32b-instruct:free",
            ProviderType.OPENAI to "gpt-4o-mini",
            ProviderType.LOCAL to "qwen2.5-coder-1.5b-q4_k_m.gguf",
            ProviderType.GEMINI to "gemini-4-hydrogen"
        )

        for ((provider, model) in cases) {
            val prefs = mutablePreferencesOf()
            val saved = AiSettings(
                selectedProvider = provider,
                modelName = model,
                autoSelectModel = false
            )
            SettingsRepository.writeSettingsToPreferences(prefs, saved)
            val restored = SettingsRepository.mapPreferencesToSettings(prefs)
            assertEquals("Provider should persist for $provider", provider, restored.selectedProvider)
            assertEquals("Model should persist for $provider", model, restored.modelName)
            assertEquals(false, restored.autoSelectModel)
        }
    }

    @Test
    fun checkpointManagerEvictsOldSnapshotsWhenOverMemoryBudget() {
        val bigA = mapOf("app.js" to "a".repeat(600))
        val bigB = mapOf("app.js" to "b".repeat(600))
        val patch = PendingAiPatchBuilder.build(bigA, bigB, isFreshAppRequest = false, title = "Edit")!!

        var history = emptyList<WorkspaceCheckpoint>()
        for (i in 1..6) {
            val next = WorkspaceCheckpointManager.record(
                existing = history,
                id = i.toLong(),
                title = "v$i",
                summary = "",
                beforeFiles = bigA,
                afterFiles = bigB,
                patch = patch,
                maxTotalChars = 2_600L
            )
            history = next.second
        }
        assertTrue("Expected eviction under memory budget, got ${history.size}", history.size <= 2)
        assertEquals(6, history.last().versionNumber)
    }

    @Test
    fun syntaxHighlighterHandlesVeryLongJsAndJsonStringsWithoutStackOverflow() {
        val longValue = "x".repeat(18_000)
        val js = "const big = \"$longValue\";\nconst ok = true;"
        val json = """{"payload": "$longValue", "ok": true}"""

        val jsResult = CodeSyntaxHighlighter.highlight(js, "bundle.js")
        val jsonResult = CodeSyntaxHighlighter.highlight(json, "data.json")

        assertEquals(js, jsResult.text)
        assertEquals(json, jsonResult.text)
        assertTrue(jsResult.spanStyles.isNotEmpty())
        assertTrue(jsonResult.spanStyles.isNotEmpty())
    }

    @Test
    fun diagnosticsEngineSkipsOversizedFileAndCapsTotalDiagnostics() {
        val hugeFile = "const a = {\n".repeat(25_000) // > 250k chars
        val results = CodeDiagnosticsEngine.analyzeProject(mapOf("huge.js" to hugeFile))
        assertTrue(results.any { it.code == "DIAG_LARGE_FILE_SKIPPED" && it.severity == DiagnosticSeverity.INFO })

        val manyBrokenFiles = (1..250).associate { idx ->
            "page_$idx.html" to "<div><span>broken"
        }
        val manyResults = CodeDiagnosticsEngine.analyzeProject(manyBrokenFiles)
        assertTrue("Expected <= 200 diagnostics, got ${manyResults.size}", manyResults.size <= 200)
    }

    @Test
    fun reactBundlerReturnsFallbackInsteadOfHugeVfsPayload() {
        val hugeChunk = "export const data = \"" + "a".repeat(300_000) + "\";\n"
        val files = mapOf(
            "index.html" to "<!DOCTYPE html><html><head></head><body><div id=\"root\"></div><script type=\"module\" src=\"/src/main.tsx\"></script></body></html>",
            "src/main.tsx" to "import './d1'; import './d2'; import './d3'; import './d4';",
            "src/d1.ts" to hugeChunk,
            "src/d2.ts" to hugeChunk,
            "src/d3.ts" to hugeChunk,
            "src/d4.ts" to hugeChunk
        )

        assertNull(ReactTsxPreviewBundler.buildVfsJsonPayload(files, maxPayloadChars = 1_000_000))
        val html = ReactTsxPreviewBundler.bundleReactProject(files, files.getValue("index.html"), "index.html")
        assertTrue("Expected lightweight fallback HTML, got length=${html.length}", html.length < 4_000)
        assertTrue(html.contains("Too Large for Live Preview"))
    }

    @Test
    fun webBundlerCapsHugeCssAndJsInlining() {
        val bigJs = "console.log('" + "x".repeat(400_000) + "');\n"
        val files = mapOf(
            "index.html" to "<!DOCTYPE html><html><head><link rel=\"stylesheet\" href=\"style.css\"></head><body><script src=\"a.js\"></script><script src=\"b.js\"></script><script src=\"c.js\"></script></body></html>",
            "style.css" to "body { color: #fff; }",
            "a.js" to bigJs,
            "b.js" to bigJs,
            "c.js" to bigJs
        )

        val bundled = LivePreviewBundler.bundleWebProject(files)
        assertTrue("Expected bounded preview HTML, got length=${bundled.length}", bundled.length < 1_150_000)
        assertTrue(bundled.contains("https://codecraft.local/c.js"))
    }

    @Test
    fun webBundlerSkipsHugeFallbackAssetConcatenation() {
        val hugeJs = "var v = \"" + "y".repeat(350_000) + "\";\n"
        val files = mapOf(
            "index.html" to "<!DOCTYPE html><html><head></head><body><h1>Hello</h1></body></html>",
            "a.js" to hugeJs,
            "b.js" to hugeJs,
            "c.js" to hugeJs,
            "d.js" to hugeJs
        )

        val bundled = LivePreviewBundler.bundleWebProject(files)
        assertTrue("Expected bounded preview HTML, got length=${bundled.length}", bundled.length < 1_150_000)
    }

    @Test
    fun projectZipImporterCapsManyAndOversizedEntriesWithoutCrashing() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("bigproj/index.html"))
            zos.write("<html><body>Hi</body></html>".toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            // Oversized single text file (> 512 KB)
            zos.putNextEntry(ZipEntry("bigproj/huge.json"))
            zos.write("{\"k\":\"".toByteArray(Charsets.UTF_8))
            val chunk = ByteArray(1024) { 'a'.code.toByte() }
            repeat(600) { zos.write(chunk) }
            zos.write("\"}".toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            // 400 small files (exceeds maxImportedFiles = 350)
            for (i in 1..400) {
                zos.putNextEntry(ZipEntry("bigproj/src/file_$i.js"))
                zos.write("export const x$i = $i;".toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            // Binary asset that must be skipped
            zos.putNextEntry(ZipEntry("bigproj/assets/logo.png"))
            zos.write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x00, 0x01))
            zos.closeEntry()
        }

        val report = ProjectZipImporter.importZipStream(
            inputStream = ByteArrayInputStream(baos.toByteArray()),
            fileNameHint = "bigproj.zip"
        )
        assertTrue("Expected importedCount <= 350, got ${report.importedCount}", report.importedCount in 1..350)
        assertTrue("Expected oversized entries skipped, got ${report.skippedOversizedCount}", report.skippedOversizedCount >= 50)
        assertEquals(1, report.skippedBinaryCount)
    }

    @Test
    fun projectBuildCheckerCapsBraceWarnings() {
        val files = (1..80).associate { i -> "src/bad_$i.js" to "function f$i() { const a = 1;" }
        val report = ProjectBuildChecker.analyze(files)
        val braceWarnings = report.issues.count { it.id.startsWith("unbalanced_braces_") }
        assertEquals(50, braceWarnings)
    }
}
