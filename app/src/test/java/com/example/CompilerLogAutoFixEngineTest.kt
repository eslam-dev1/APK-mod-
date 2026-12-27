package com.example

import com.example.apkgod.data.AiFixPatchEngine
import com.example.apkgod.data.CompilerLogAutoFixEngine
import com.example.apkgod.data.CompilerLogKind
import com.example.apkgod.data.ProjectTargetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompilerLogAutoFixEngineTest {

    @Test
    fun `parses Kotlin file URL and paren compiler errors and maps to workspace path`() {
        val files = mapOf(
            "app/src/main/java/com/demo/MainActivity.kt" to "package com.demo\nclass MainActivity",
            "app/src/main/java/com/demo/Ui.kt" to "package com.demo\nfun Demo() {}"
        )
        val rawLog = """
            > Task :app:compileDebugKotlin FAILED
            e: file:///tmp/build/app/src/main/java/com/demo/MainActivity.kt:42:13 Unresolved reference: _selectedFile
            e: file:///tmp/build/app/src/main/java/com/demo/MainActivity.kt:42:13 Unresolved reference: _selectedFile
            e: Ui.kt: (12, 5): Type mismatch: inferred type is Int but String was expected
        """.trimIndent()

        val errors = CompilerLogAutoFixEngine.parseCompilerLogs(rawLog, files)
        assertEquals(2, errors.size)

        assertEquals(CompilerLogKind.KOTLIN, errors[0].kind)
        assertEquals("app/src/main/java/com/demo/MainActivity.kt", errors[0].filePath)
        assertEquals(42, errors[0].line)
        assertEquals(13, errors[0].column)
        assertEquals("UNRESOLVED_REFERENCE", errors[0].code)

        assertEquals(CompilerLogKind.KOTLIN, errors[1].kind)
        assertEquals("app/src/main/java/com/demo/Ui.kt", errors[1].filePath)
        assertEquals(12, errors[1].line)
        assertEquals("TYPE_MISMATCH", errors[1].code)
    }

    @Test
    fun `parses Java AAPT2 TypeScript and JavaScript runtime errors`() {
        val files = mapOf(
            "app/src/main/res/values/strings.xml" to "<resources/>",
            "src/App.tsx" to "export function App() {}",
            "script.js" to "console.log(foo);"
        )
        val rawLog = """
            Main.java:18: error: cannot find symbol
            ERROR: /work/app/src/main/res/values/strings.xml:3:5: Resource compilation failed
            src/App.tsx(12,5): error TS2304: Cannot find name 'bar'.
            ReferenceError: foo is not defined
                at render (script.js:15:8)
        """.trimIndent()

        val errors = CompilerLogAutoFixEngine.parseCompilerLogs(rawLog, files)
        assertEquals(4, errors.size)
        assertEquals(CompilerLogKind.JAVA, errors[0].kind)
        assertEquals(18, errors[0].line)

        assertEquals(CompilerLogKind.XML, errors[1].kind)
        assertEquals("app/src/main/res/values/strings.xml", errors[1].filePath)
        assertEquals("AAPT2", errors[1].code)

        assertEquals(CompilerLogKind.TYPESCRIPT, errors[2].kind)
        assertEquals("src/App.tsx", errors[2].filePath)
        assertEquals("TS2304", errors[2].code)

        assertEquals(CompilerLogKind.JAVASCRIPT, errors[3].kind)
        assertEquals("script.js", errors[3].filePath)
        assertEquals(15, errors[3].line)
    }

    @Test
    fun `builds structured auto-fix prompt containing prioritized workspace file content`() {
        val files = mapOf(
            "index.html" to "<html><body><script src=\"app.js\"></script></body></html>",
            "app.js" to "const x = unknownVar;"
        )
        val rawLog = "ReferenceError: unknownVar is not defined\n    at app.js:1:11"
        val parsed = CompilerLogAutoFixEngine.parseCompilerLogs(rawLog, files)
        val prompt = CompilerLogAutoFixEngine.buildCompilerLogAutoFixPrompt(
            parsedErrors = parsed,
            rawLog = rawLog,
            projectFiles = files,
            targetType = ProjectTargetType.WEB_APP
        )

        assertTrue(prompt.contains("AUTO-FIX MODE"))
        assertTrue(prompt.contains("--- FILE: app.js ---"))
        assertTrue(prompt.contains("const x = unknownVar;"))
        assertTrue(prompt.contains("unknownVar is not defined"))
    }

    @Test
    fun `parseAiFixResponse sanitizes traversal paths before merging`() {
        val current = mapOf("app.js" to "const x = 1;")
        val rawResponse = """
            ```json
            {
              "rootCause": "Bad variable",
              "summary": "Fixed path",
              "files": [
                {"path": "../../evil/app.js", "content": "const x = 2;"}
              ]
            }
            ```
        """.trimIndent()

        val proposal = AiFixPatchEngine.parseAiFixResponse(
            proposalId = 1L,
            rawResponse = rawResponse,
            currentFiles = current,
            title = "Auto-Fix",
            targetLabel = "1 error",
            modelUsed = "test-model",
            durationMs = 10L
        )
        assertNotNull(proposal)
        assertTrue(proposal!!.fullMergedFiles.keys.none { it.contains("..") })
        assertTrue(proposal.fullMergedFiles.containsKey("evil/app.js"))
    }
}
