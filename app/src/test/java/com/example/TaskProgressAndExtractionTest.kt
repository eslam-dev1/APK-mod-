package com.example

import com.example.apkgod.data.ExtractionProgressEvent
import com.example.apkgod.data.ProjectZipImporter
import com.example.apkgod.ui.TaskLogEntry
import com.example.apkgod.ui.TaskLogLevel
import com.example.apkgod.ui.TaskPhase
import com.example.apkgod.ui.TaskProgressMapper
import com.example.apkgod.ui.TaskProgressUiState
import com.example.apkgod.viewmodel.ApkBuildLogLine
import com.example.apkgod.viewmodel.ApkBuildPhase
import com.example.apkgod.viewmodel.ApkBuildUiState
import com.example.apkgod.viewmodel.ConsoleLogLevel
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.concurrent.CancellationException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskProgressAndExtractionTest {

    private fun createSampleZip(fileCount: Int): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for (i in 1..fileCount) {
                zos.putNextEntry(ZipEntry("demo/src/file_$i.js"))
                zos.write("export const value$i = $i;".toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            zos.putNextEntry(ZipEntry("demo/assets/icon.png"))
            zos.write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x00))
            zos.closeEntry()
        }
        return baos.toByteArray()
    }

    @Test
    fun zipImporterEmitsRealTimeExtractionProgressAndLogs() {
        val zipBytes = createSampleZip(fileCount = 5)
        val events = mutableListOf<ExtractionProgressEvent>()

        val report = ProjectZipImporter.importZipStream(
            inputStream = ByteArrayInputStream(zipBytes),
            fileNameHint = "demo.zip",
            onProgress = { events.add(it) }
        )

        assertEquals(5, report.importedCount)
        assertEquals(1, report.skippedBinaryCount)
        assertTrue("Expected progress events for entries, got ${events.size}", events.size >= 6)
        assertTrue(events.any { it.logMessage?.startsWith("Extracted ") == true })
        assertTrue(events.any { it.logMessage?.contains("Skipped binary asset") == true })
        assertEquals(5, events.last().importedCount)
    }

    @Test(expected = CancellationException::class)
    fun zipImporterStopsCooperativelyWhenCancelled() {
        val zipBytes = createSampleZip(fileCount = 10)
        var seen = 0

        ProjectZipImporter.importZipStream(
            inputStream = ByteArrayInputStream(zipBytes),
            fileNameHint = "demo.zip",
            isCancelled = { seen >= 2 },
            onProgress = { seen++ }
        )
    }

    @Test
    fun taskProgressMapperConvertsApkBuildStateAndFormatsLogs() {
        val buildState = ApkBuildUiState.BuildingRemote(
            phase = ApkBuildPhase.COMPILING,
            statusText = "Running :app:assembleDebug",
            progress = 0.62f,
            elapsedSeconds = 75,
            serverUrl = "http://localhost:8080",
            logs = listOf(
                ApkBuildLogLine(id = 1L, level = ConsoleLogLevel.LOG, text = "> Task :app:compileDebugKotlin"),
                ApkBuildLogLine(id = 2L, level = ConsoleLogLevel.WARNING, text = "w: Unused variable"),
                ApkBuildLogLine(id = 3L, level = ConsoleLogLevel.ERROR, text = "e: Missing import")
            )
        )

        val uiState = TaskProgressMapper.fromApkBuild(buildState, title = "MyApp APK")
        assertTrue(uiState.isActive)
        assertEquals(TaskPhase.BUILDING, uiState.phase)
        assertEquals(1, uiState.errorCount)
        assertEquals(1, uiState.warningCount)
        assertEquals(75_000L, uiState.elapsedMs)
        assertEquals("GRADLE", uiState.logs.first().tag)
        assertEquals("1:15", TaskProgressMapper.formatDuration(uiState.elapsedMs))

        val formatted = TaskProgressMapper.formatLogsForClipboard(uiState)
        assertTrue(formatted.contains("MyApp APK"))
        assertTrue(formatted.contains("Missing import"))

        val completed = TaskProgressUiState(
            title = "Done",
            phase = TaskPhase.COMPLETED,
            progress = 1f,
            logs = listOf(TaskLogEntry(1L, 0L, TaskLogLevel.SUCCESS, "OK", "Finished"))
        )
        assertFalse(completed.isActive)
    }
}
