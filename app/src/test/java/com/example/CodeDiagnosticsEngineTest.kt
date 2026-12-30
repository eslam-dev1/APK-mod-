package com.example

import com.example.apkgod.data.CodeDiagnostic
import com.example.apkgod.data.CodeDiagnosticsEngine
import com.example.apkgod.data.CompilationPhase
import com.example.apkgod.data.DiagnosticSeverity
import com.example.apkgod.data.DiagnosticSource
import com.example.apkgod.data.PreviewPresets
import com.example.apkgod.data.SampleProjects
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeDiagnosticsEngineTest {

    @Test
    fun `all built-in presets and sample projects compile cleanly with zero errors`() {
        PreviewPresets.all.forEach { preset ->
            val diags = CodeDiagnosticsEngine.analyzeProject(preset.files)
            val errors = diags.filter { it.severity == DiagnosticSeverity.ERROR }
            assertTrue("Expected zero errors in preset ${preset.id}, got $errors", errors.isEmpty())
        }

        val notepadWebErrors = CodeDiagnosticsEngine.analyzeProject(SampleProjects.buildNotepadWebProject())
            .filter { it.severity == DiagnosticSeverity.ERROR }
        assertTrue("Expected zero errors in notepad web sample, got $notepadWebErrors", notepadWebErrors.isEmpty())

        val notepadNativeErrors = CodeDiagnosticsEngine.analyzeProject(SampleProjects.buildNotepadNativeAndroidProject())
            .filter { it.severity == DiagnosticSeverity.ERROR }
        assertTrue("Expected zero errors in notepad native sample, got $notepadNativeErrors", notepadNativeErrors.isEmpty())
    }

    @Test
    fun `html analyzer detects unclosed tags missing doctype and missing local assets`() {
        val files = mapOf(
            "index.html" to """
                <html>
                <head>
                    <link rel="stylesheet" href="missing.css">
                </head>
                <body>
                    <div class="card">
                        <h1>Title</h1>
                </body>
                </html>
            """.trimIndent()
        )
        val diags = CodeDiagnosticsEngine.analyzeProject(files)
        assertTrue(diags.any { it.code == "HTML_MISSING_DOCTYPE" && it.severity == DiagnosticSeverity.WARNING })
        assertTrue(diags.any { it.code == "HTML_MISSING_ASSET" && it.lineNumber == 3 })
        assertTrue(diags.any { it.code == "HTML_UNCLOSED_TAG" && it.lineNumber == 6 })
    }

    @Test
    fun `css analyzer flags unclosed braces and comments`() {
        val css = """
            .card {
                color: #fff;
                background: #000;
            /* unclosed comment
        """.trimIndent()
        val diags = CodeDiagnosticsEngine.analyzeCss("style.css", css)
        assertTrue(diags.any { it.code == "CSS_UNCLOSED_COMMENT" && it.lineNumber == 4 })
        assertTrue(diags.any { it.code == "CSS_UNCLOSED_BRACE" && it.lineNumber == 1 })
    }

    @Test
    fun `js analyzer detects unclosed brackets and strings while handling regex and templates`() {
        val validJs = """
            const re = /[a-z]+/g;
            const greet = `Hello ${'$'}{name}!`;
            function run(x) { return x > 0 ? re.test(greet) : false; }
        """.trimIndent()
        assertTrue(CodeDiagnosticsEngine.analyzeJsLike("script.js", validJs).isEmpty())

        val brokenJs = """
            function broken() {
                const label = "unterminated
                const list = [1, 2;
            }
        """.trimIndent()
        val diags = CodeDiagnosticsEngine.analyzeJsLike("script.js", brokenJs)
        assertTrue(diags.any { it.code == "JS_UNCLOSED_STRING" && it.lineNumber == 2 })
        assertTrue(diags.any { it.code == "JS_MISMATCHED_BRACKET" && it.lineNumber == 4 && it.message.contains("line 3") })
    }

    @Test
    fun `json and xml analyzers report syntax errors`() {
        val jsonDiags = CodeDiagnosticsEngine.analyzeJson("config.json", """{"ok": true, "bad": }""")
        assertTrue(jsonDiags.any { it.severity == DiagnosticSeverity.ERROR && it.code == "JSON_SYNTAX" })

        val xmlDiags = CodeDiagnosticsEngine.analyzeXml(
            "strings.xml",
            "<resources><string name=\"app_name\">Test</resources>"
        )
        assertTrue(xmlDiags.any { it.severity == DiagnosticSeverity.ERROR && it.code == "XML_MISMATCHED_TAG" })
    }

    @Test
    fun `kotlin analyzer detects unbalanced braces and missing package`() {
        val kt = """
            fun broken() {
                val msg = "hi"
        """.trimIndent()
        val diags = CodeDiagnosticsEngine.analyzeKotlinOrGradle("MainActivity.kt", kt, isNativeProject = true)
        assertTrue(diags.any { it.code == "KT_UNCLOSED_BRACKET" && it.lineNumber == 1 })
        assertTrue(diags.any { it.code == "KT_MISSING_PACKAGE" && it.severity == DiagnosticSeverity.WARNING })
    }

    @Test
    fun `buildStatus prioritizes compiling and runtime errors accurately`() {
        val files = mapOf("index.html" to "<!DOCTYPE html><html><body></body></html>")
        val runtimeError = CodeDiagnostic(
            id = "rt1",
            filePath = "script.js",
            lineNumber = 12,
            severity = DiagnosticSeverity.ERROR,
            source = DiagnosticSource.RUNTIME,
            code = "RUNTIME_JS_ERROR",
            message = "ReferenceError: foo is not defined"
        )

        val compiling = CodeDiagnosticsEngine.buildStatus(
            files = files,
            staticDiagnostics = emptyList(),
            runtimeDiagnostics = emptyList(),
            isCompiling = true,
            isWebViewLoading = false,
            compileDurationMs = 5
        )
        assertEquals(CompilationPhase.COMPILING, compiling.phase)

        val failed = CodeDiagnosticsEngine.buildStatus(
            files = files,
            staticDiagnostics = emptyList(),
            runtimeDiagnostics = listOf(runtimeError),
            isCompiling = false,
            isWebViewLoading = false,
            compileDurationMs = 5
        )
        assertEquals(CompilationPhase.ERROR, failed.phase)
        assertEquals(1, failed.errorCount)
        assertEquals(1, failed.runtimeErrorCount)
    }

    @Test
    fun `buildStatus guarantees strictly unique diagnostic ids when static or runtime ids collide`() {
        val files = mapOf(
            "index.html" to "<link href=\"missingA.css\"><link href=\"missingB.css\">"
        )
        val staticDiags = CodeDiagnosticsEngine.analyzeProject(files)
        val collidingA = CodeDiagnostic(
            id = "dup_id",
            filePath = "index.html",
            lineNumber = 1,
            column = 1,
            severity = DiagnosticSeverity.ERROR,
            source = DiagnosticSource.STATIC,
            code = "SAME_CODE",
            message = "First message"
        )
        val collidingB = CodeDiagnostic(
            id = "dup_id",
            filePath = "index.html",
            lineNumber = 1,
            column = 1,
            severity = DiagnosticSeverity.ERROR,
            source = DiagnosticSource.STATIC,
            code = "SAME_CODE",
            message = "Second message"
        )
        val collidingRuntime = CodeDiagnostic(
            id = "dup_id",
            filePath = "index.html",
            lineNumber = 1,
            column = 1,
            severity = DiagnosticSeverity.ERROR,
            source = DiagnosticSource.RUNTIME,
            code = "SAME_CODE",
            message = "Runtime collision"
        )

        val status = CodeDiagnosticsEngine.buildStatus(
            files = files,
            staticDiagnostics = staticDiags + listOf(collidingA, collidingB),
            runtimeDiagnostics = listOf(collidingRuntime),
            isCompiling = false,
            isWebViewLoading = false,
            compileDurationMs = 2
        )

        val ids = status.diagnostics.map { it.id }
        assertEquals("Diagnostic IDs must remain strictly unique for Compose LazyColumn keys", ids.size, ids.toSet().size)
    }

    @Test
    fun `kotlin analyzer handles nested quotes and brackets inside string templates`() {
        val kt = """
            package com.example.scicalc

            fun formatDisplay(isDeg: Boolean, value: Double): String {
                val badge = "Mode: ${'$'}{if (isDeg) "DEG)" else "(RAD"}"
                val formatted = "${'$'}{String.format("%.2f", value)}"
                val nested = "${'$'}{if (value > 0) "pos=${'$'}{value.toInt()}" else "neg"}"
                return "${'$'}badge ${'$'}formatted ${'$'}nested"
            }
        """.trimIndent()
        val diags = CodeDiagnosticsEngine.analyzeKotlinOrGradle("MainActivity.kt", kt, isNativeProject = true)
        assertTrue(
            "Expected no bracket/string errors, got: ${diags.map { "${it.code}@${it.lineNumber}: ${it.message}" }}",
            diags.none { it.severity == DiagnosticSeverity.ERROR }
        )
    }
}
