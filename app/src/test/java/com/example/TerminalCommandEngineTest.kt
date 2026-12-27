package com.example

import com.example.apkgod.data.CompilationPhase
import com.example.apkgod.data.CompilationStatus
import com.example.apkgod.data.TerminalActionRequest
import com.example.apkgod.data.TerminalCommandEngine
import com.example.apkgod.data.TerminalLogType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalCommandEngineTest {

    private fun sampleNativeWorkspace(): Map<String, String> = mapOf(
        "app/build.gradle.kts" to """
            dependencies {
                implementation("androidx.compose.material3:material3:1.3.0")
            }
        """.trimIndent(),
        "app/src/main/AndroidManifest.xml" to """
            <manifest package="com.example.demo">
                <application android:label="Demo" />
            </manifest>
        """.trimIndent(),
        "app/src/main/java/com/example/demo/MainActivity.kt" to """
            package com.example.demo
            import androidx.compose.runtime.Composable
            @Composable
            fun AppHome() {
                // Demo home
            }
        """.trimIndent()
    )

    private fun execute(
        command: String,
        files: Map<String, String> = sampleNativeWorkspace(),
        history: List<String> = emptyList()
    ) = TerminalCommandEngine.executeSingleCommand(
        rawCommand = command,
        projectFiles = files,
        compilationStatus = CompilationStatus(
            phase = CompilationPhase.READY,
            fileCount = files.size
        ),
        providerDisplayName = "Gemini",
        modelName = "gemini-2.5-flash",
        memorySummary = "4.0 GB free",
        buildServerUrl = "",
        lastApkSummary = null,
        commandHistory = history
    )

    @Test
    fun `splitChainedCommands splits && and semicolons while preserving quotes`() {
        val parts = TerminalCommandEngine.splitChainedCommands(
            """echo "a && b" && ./gradlew lint; ./gradlew assembleRelease"""
        )
        assertEquals(
            listOf("""echo "a && b"""", "./gradlew lint", "./gradlew assembleRelease"),
            parts
        )
    }

    @Test
    fun `gradlew build and debug variants return inline build pipeline actions`() {
        val releaseExec = execute("./gradlew assembleRelease")
        val debugExec = execute("./gradlew assembleDebug")
        val cleanExec = execute("./gradlew clean")

        assertEquals(TerminalActionRequest.RunBuildPipeline("Release"), releaseExec.action)
        assertEquals(TerminalActionRequest.RunBuildPipeline("Debug"), debugExec.action)
        assertEquals(TerminalActionRequest.RunClean, cleanExec.action)
    }

    @Test
    fun `gradlew lint and test run workspace diagnostics and verification`() {
        val lintExec = execute("./gradlew lint")
        assertTrue(lintExec.shouldRunCompilationCheck)
        assertTrue(lintExec.emittedLogs.any { it.message.contains(":app:lintCheck") })

        val testExec = execute("./gradlew test")
        assertTrue(testExec.emittedLogs.any { it.message.contains(":app:testDebugUnitTest") })
        assertTrue(testExec.emittedLogs.any { it.message.contains("BUILD SUCCESSFUL") })
    }

    @Test
    fun `gradlew dependencies extracts gradle and web dependencies`() {
        val gradleDeps = execute("./gradlew dependencies")
        assertTrue(gradleDeps.emittedLogs.first().message.contains("androidx.compose.material3:material3:1.3.0"))
    }

    @Test
    fun `workspace inspection commands ls cat grep find wc work on active files`() {
        val lsExec = execute("ls")
        assertTrue(lsExec.emittedLogs.first().message.contains("MainActivity.kt"))

        val catExec = execute("cat MainActivity.kt")
        val catEntry = catExec.emittedLogs.first()
        assertEquals("app/src/main/java/com/example/demo/MainActivity.kt", catEntry.source)
        assertTrue(catEntry.details.orEmpty().contains("fun AppHome()"))

        val grepExec = execute("grep AppHome")
        assertEquals(2, grepExec.emittedLogs.size)
        assertEquals("app/src/main/java/com/example/demo/MainActivity.kt", grepExec.emittedLogs[1].source)
        assertEquals(4, grepExec.emittedLogs[1].lineNumber)

        val findExec = execute("find Manifest")
        assertTrue(findExec.emittedLogs.first().message.contains("AndroidManifest.xml"))

        val wcExec = execute("wc")
        assertTrue(wcExec.emittedLogs.first().message.contains("total"))
    }

    @Test
    fun `suggestCompletions suggests matching gradle commands and workspace filenames`() {
        val gradleSuggestions = TerminalCommandEngine.suggestCompletions("./gr", sampleNativeWorkspace())
        assertTrue(gradleSuggestions.any { it == "./gradlew assembleRelease" })
        assertTrue(gradleSuggestions.any { it == "./gradlew lint" })

        val catSuggestions = TerminalCommandEngine.suggestCompletions("cat Main", sampleNativeWorkspace())
        assertTrue(catSuggestions.any { it == "cat app/src/main/java/com/example/demo/MainActivity.kt" })
    }

    @Test
    fun `history and unknown gradle task emit structured terminal entries`() {
        val historyExec = execute("history", history = listOf("status", "./gradlew lint"))
        assertEquals(TerminalLogType.SYSTEM, historyExec.emittedLogs.first().type)
        assertTrue(historyExec.emittedLogs.first().message.contains("./gradlew lint"))

        val badTask = execute("./gradlew unknownTask")
        assertEquals(TerminalLogType.ERROR, badTask.emittedLogs.first().type)
    }
}
