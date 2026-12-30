package com.example

import com.example.apkgod.data.DependencyEventStatus
import com.example.apkgod.data.GradleLogCategory
import com.example.apkgod.data.GradleLogParserEngine
import com.example.apkgod.data.GradleTaskStatus
import com.example.apkgod.data.TerminalLogEntry
import com.example.apkgod.data.TerminalLogType
import com.example.apkgod.viewmodel.ApkBuildLogLine
import com.example.apkgod.viewmodel.ConsoleLogLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GradleLogParserEngineTest {

    @Test
    fun parsesTasksDependenciesAndErrorsFromGradleStream() {
        val logs = listOf(
            TerminalLogEntry(
                id = 1L,
                type = TerminalLogType.BUILD,
                tag = "GRADLE",
                message = "> Task :app:preBuild UP-TO-DATE"
            ),
            TerminalLogEntry(
                id = 2L,
                type = TerminalLogType.BUILD,
                tag = "GRADLE",
                message = "Downloading https://repo.maven.apache.org/maven2/com/squareup/retrofit2/retrofit/2.11.0/retrofit-2.11.0.jar (128 KB)"
            ),
            TerminalLogEntry(
                id = 3L,
                type = TerminalLogType.BUILD,
                tag = "GRADLE",
                message = "Downloaded https://dl.google.com/dl/android/maven2/androidx/compose/material3/material3-1.3.0.aar (2.4 MB)"
            ),
            TerminalLogEntry(
                id = 4L,
                type = TerminalLogType.BUILD,
                tag = "GRADLE",
                message = "> Task :app:compileDebugKotlin"
            ),
            TerminalLogEntry(
                id = 5L,
                type = TerminalLogType.ERROR,
                level = ConsoleLogLevel.ERROR,
                tag = "GRADLE",
                message = "e: app/src/main/java/MainActivity.kt:42:13: Unresolved reference: FooBar"
            ),
            TerminalLogEntry(
                id = 6L,
                type = TerminalLogType.BUILD,
                level = ConsoleLogLevel.WARNING,
                tag = "GRADLE",
                message = "w: app/src/main/java/MainActivity.kt:18:5: 'deprecatedFn()' is deprecated"
            ),
            TerminalLogEntry(
                id = 7L,
                type = TerminalLogType.ERROR,
                level = ConsoleLogLevel.ERROR,
                tag = "GRADLE",
                message = "Execution failed for task ':app:compileDebugKotlin'."
            ),
            TerminalLogEntry(
                id = 8L,
                type = TerminalLogType.ERROR,
                level = ConsoleLogLevel.ERROR,
                tag = "GRADLE",
                message = "BUILD FAILED in 14s"
            )
        )

        val snapshot = GradleLogParserEngine.parseLogs(logs)

        assertEquals(2, snapshot.tasks.size)
        val preBuild = snapshot.tasks.first { it.name == ":app:preBuild" }
        assertEquals(GradleTaskStatus.UP_TO_DATE, preBuild.status)
        val compileTask = snapshot.tasks.first { it.name == ":app:compileDebugKotlin" }
        assertEquals(GradleTaskStatus.FAILED, compileTask.status)

        assertEquals(2, snapshot.dependencies.size)
        assertEquals("repo.maven.apache.org", snapshot.dependencies[0].repository)
        assertEquals("128 KB", snapshot.dependencies[0].sizeLabel)
        assertEquals(DependencyEventStatus.DOWNLOADED, snapshot.dependencies[1].status)
        assertEquals("2.4 MB", snapshot.dependencies[1].sizeLabel)

        val kotlinErr = snapshot.errors.first { it.filePath?.contains("MainActivity.kt") == true }
        assertEquals(42, kotlinErr.lineNumber)
        assertEquals(13, kotlinErr.columnNumber)
        assertTrue(kotlinErr.message.contains("Unresolved reference: FooBar"))

        assertEquals(1, snapshot.warnings.size)
        assertEquals("BUILD FAILED in 14s", snapshot.buildOutcome)
    }

    @Test
    fun extractsDeclaredDependenciesFromGradleFiles() {
        val projectFiles = mapOf(
            "app/build.gradle.kts" to """
                dependencies {
                    implementation("androidx.core:core-ktx:1.15.0")
                    implementation("com.squareup.okhttp3:okhttp:4.12.0")
                    ksp("androidx.room:room-compiler:2.6.1")
                    testImplementation("junit:junit:4.13.2")
                }
            """.trimIndent()
        )
        val deps = GradleLogParserEngine.extractDeclaredDependencies(projectFiles)
        assertEquals(4, deps.size)
        assertTrue(deps.contains("androidx.core:core-ktx:1.15.0"))
        assertTrue(deps.contains("androidx.room:room-compiler:2.6.1"))
    }

    @Test
    fun filtersLinesByCategoryAndQuery() {
        val logs = listOf(
            TerminalLogEntry(id = 1L, type = TerminalLogType.BUILD, tag = "BUILD", message = "> Task :app:assembleRelease"),
            TerminalLogEntry(id = 2L, type = TerminalLogType.BUILD, tag = "BUILD", message = "Downloading https://dl.google.com/android/sdk.jar"),
            TerminalLogEntry(id = 3L, type = TerminalLogType.ERROR, level = ConsoleLogLevel.ERROR, tag = "BUILD", message = "e: App.kt:10: Missing semicolon")
        )
        val snapshot = GradleLogParserEngine.parseLogs(logs)

        assertEquals(1, GradleLogParserEngine.filterLines(snapshot.lines, GradleLogCategory.TASK, "").size)
        assertEquals(1, GradleLogParserEngine.filterLines(snapshot.lines, GradleLogCategory.DEPENDENCY, "google").size)
        assertEquals(1, GradleLogParserEngine.filterLines(snapshot.lines, GradleLogCategory.ERROR, "semicolon").size)
        assertEquals(0, GradleLogParserEngine.filterLines(snapshot.lines, GradleLogCategory.ERROR, "nonexistent").size)
    }

    @Test
    fun formatsReadableClipboardReport() {
        val logs = listOf(
            TerminalLogEntry(id = 1L, type = TerminalLogType.BUILD, tag = "BUILD", message = "> Task :app:assembleRelease"),
            TerminalLogEntry(id = 2L, type = TerminalLogType.BUILD, level = ConsoleLogLevel.TIP, tag = "BUILD", message = "BUILD SUCCESSFUL in 5s")
        )
        val snapshot = GradleLogParserEngine.parseLogs(logs)
        val report = GradleLogParserEngine.formatBuildReport(snapshot)

        assertTrue(report.contains("Gradle Build Console Report"))
        assertTrue(report.contains("Outcome: BUILD SUCCESSFUL in 5s"))
        assertTrue(report.contains("Tasks: 1/1 completed"))
        assertTrue(report.contains("> Task :app:assembleRelease"))
    }

    @Test
    fun ignoresAiParseErrorsAndDoesNotTreatModelIdsAsFilePaths() {
        val logs = listOf(
            TerminalLogEntry(
                id = 10L,
                type = TerminalLogType.ERROR,
                level = ConsoleLogLevel.ERROR,
                tag = "AI_PARSE",
                message = "AI response did not contain extractable source files — workspace was not updated.",
                source = "gemini-3.8-flash"
            ),
            TerminalLogEntry(
                id = 11L,
                type = TerminalLogType.ERROR,
                level = ConsoleLogLevel.ERROR,
                tag = "BUILD",
                message = "Execution failed for task ':app:compileDebugKotlin'.",
                source = "gemini-3.8-flash"
            )
        )
        val snapshot = GradleLogParserEngine.parseLogs(logs)
        assertEquals(1, snapshot.errors.size)
        assertEquals("Execution failed for task ':app:compileDebugKotlin'.", snapshot.errors.first().message)
        assertEquals(null, snapshot.errors.first().filePath)
    }

    @Test
    fun groupsApkBuildLogsIntoChronologicalTaskSectionsWithStatusesAndCounts() {
        val logs = listOf(
            ApkBuildLogLine(id = 1L, timestamp = 1000L, text = "> Initializing Gradle Build Worker Service..."),
            ApkBuildLogLine(id = 2L, timestamp = 1100L, text = "> Task :app:preBuild UP-TO-DATE"),
            ApkBuildLogLine(id = 3L, timestamp = 1200L, text = "> Task :app:compileDebugKotlin FROM-CACHE"),
            ApkBuildLogLine(id = 4L, timestamp = 1300L, text = "> Task :app:packageDebug"),
            ApkBuildLogLine(id = 5L, timestamp = 1400L, level = ConsoleLogLevel.WARNING, text = "w: Main.kt:12: Deprecated helper"),
            ApkBuildLogLine(id = 6L, timestamp = 2000L, level = ConsoleLogLevel.ERROR, text = "e: Main.kt:20: Type mismatch"),
            ApkBuildLogLine(id = 7L, timestamp = 2100L, level = ConsoleLogLevel.ERROR, text = "Execution failed for task ':app:packageDebug'.")
        )

        val sections = GradleLogParserEngine.buildTaskSectionsFromApkLogs(
            logs = logs,
            isBuildRunning = false,
            isError = true
        )

        assertEquals(4, sections.size)
        assertEquals("Setup & Configuration", sections[0].title)
        assertEquals(GradleTaskStatus.COMPLETED, sections[0].status)
        assertEquals(1, sections[0].lines.size)

        assertEquals(":app:preBuild", sections[1].title)
        assertEquals(GradleTaskStatus.UP_TO_DATE, sections[1].status)

        assertEquals(":app:compileDebugKotlin", sections[2].title)
        assertEquals(GradleTaskStatus.FROM_CACHE, sections[2].status)

        assertEquals(":app:packageDebug", sections[3].title)
        assertEquals(GradleTaskStatus.FAILED, sections[3].status)
        assertEquals(4, sections[3].lines.size)
        assertEquals(2, sections[3].errorCount)
        assertEquals(1, sections[3].warningCount)
        assertEquals(800L, sections[3].durationMs)
    }

    @Test
    fun keepsLastSectionRunningWhileBuildIsActive() {
        val logs = listOf(
            ApkBuildLogLine(id = 1L, timestamp = 1000L, text = "> Task :app:lintCheck"),
            ApkBuildLogLine(id = 2L, timestamp = 1500L, text = "> Task :app:assembleDebug")
        )

        val sections = GradleLogParserEngine.buildTaskSectionsFromApkLogs(
            logs = logs,
            isBuildRunning = true,
            isError = false
        )

        assertEquals(2, sections.size)
        assertEquals(GradleTaskStatus.COMPLETED, sections[0].status)
        assertEquals(GradleTaskStatus.RUNNING, sections[1].status)
    }
}
