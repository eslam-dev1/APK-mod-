package com.example

import com.example.apkgod.data.ImportedProjectSource
import com.example.apkgod.data.ProjectTargetType
import com.example.apkgod.data.ProjectZipImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ProjectZipImporterTest {

    @Test
    fun `imports AI Studio zip and strips common root folder while filtering artifacts`() {
        val zipBytes = buildZip(
            mapOf(
                "my-ai-app/metadata.json" to """{"name":"Habit Spark","majorCapabilities":["MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API"]}""".toByteArray(),
                "my-ai-app/package.json" to """{"name":"habit-spark"}""".toByteArray(),
                "my-ai-app/index.html" to "<!DOCTYPE html><html><head><title>Habit Spark</title></head><body></body></html>".toByteArray(),
                "my-ai-app/node_modules/pkg/index.js" to "module.exports = {}".toByteArray(),
                "my-ai-app/assets/logo.png" to byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47),
                "__MACOSX/._index.html" to "junk".toByteArray()
            )
        )

        val report = ProjectZipImporter.importZipBytes(zipBytes, fileNameHint = "my-ai-app.zip")
        assertEquals(ImportedProjectSource.AI_STUDIO, report.source)
        assertEquals(ProjectTargetType.WEB_APP, report.targetType)
        assertEquals("Habit Spark", report.projectName)
        assertEquals("my-ai-app", report.strippedRootFolder)
        assertEquals(3, report.importedCount)
        assertTrue(report.files.containsKey("index.html"))
        assertTrue(report.files.containsKey("metadata.json"))
        assertFalse(report.files.containsKey("node_modules/pkg/index.js"))
        assertEquals(2, report.skippedBuildArtifactCount)
        assertEquals(1, report.skippedBinaryCount)
        assertTrue(report.readinessReport.isReadyToBuild)
    }

    @Test
    fun `imports Android Studio zip detects native target and flags missing MainActivity`() {
        val zipBytes = buildZip(
            mapOf(
                "settings.gradle.kts" to "rootProject.name = \"TaskTracker\"".toByteArray(),
                "app/build.gradle.kts" to "plugins { id(\"com.android.application\") }".toByteArray(),
                "app/src/main/res/values/strings.xml" to "<resources><string name=\"app_name\">Task & Notes</string></resources>".toByteArray(),
                "app/build/outputs/apk/app-debug.apk" to byteArrayOf(0x50, 0x4B, 0x03, 0x04),
                ".gradle/cache.bin" to byteArrayOf(0x01, 0x02)
            )
        )

        val report = ProjectZipImporter.importZipBytes(zipBytes, fileNameHint = "TaskTracker.zip")
        assertEquals(ImportedProjectSource.ANDROID_STUDIO, report.source)
        assertEquals(ProjectTargetType.NATIVE_ANDROID, report.targetType)
        assertNull(report.strippedRootFolder)
        assertEquals(3, report.importedCount)
        assertEquals(2, report.skippedBuildArtifactCount)
        assertFalse(report.readinessReport.isReadyToBuild)
        assertTrue(report.readinessReport.issues.any { it.id == "missing_main_activity" })
        assertTrue(report.readinessReport.issues.any { it.id == "unescaped_xml_amp" })

        val fixPrompt = ProjectZipImporter.buildFixErrorsPrompt(report)
        assertTrue(fixPrompt.contains("Android Studio"))
        assertTrue(fixPrompt.contains("Missing MainActivity"))
        assertTrue(fixPrompt.contains("Unescaped '&'"))
    }

    @Test
    fun `detects GitHub archive wrapper and builds completion prompt`() {
        val zipBytes = buildZip(
            mapOf(
                "cool-weather-main/index.html" to "<html><body>TODO</body></html>".toByteArray(),
                "cool-weather-main/app.js" to "// TODO implement fetch".toByteArray(),
                "cool-weather-main/.git/config" to "[core]".toByteArray()
            )
        )

        val report = ProjectZipImporter.importZipBytes(zipBytes)
        assertEquals(ImportedProjectSource.GITHUB_ARCHIVE, report.source)
        assertEquals("cool-weather-main", report.strippedRootFolder)
        assertEquals("cool weather", report.projectName)
        assertTrue(report.files.containsKey("index.html"))
        assertTrue(report.files.containsKey("app.js"))

        val prompt = ProjectZipImporter.buildCompleteProjectPrompt(report)
        assertTrue(prompt.contains("GitHub"))
        assertTrue(prompt.contains("app.js"))
    }

    @Test
    fun `normalizeGitHubArchiveUrls handles shorthand and full URLs and rejects invalid input`() {
        val fromShorthand = ProjectZipImporter.normalizeGitHubArchiveUrls("octocat/hello-world")
        assertEquals("https://github.com/octocat/hello-world/archive/refs/heads/main.zip", fromShorthand[0])
        assertEquals("https://github.com/octocat/hello-world/archive/refs/heads/master.zip", fromShorthand[1])
        assertEquals("https://github.com/octocat/hello-world/archive/refs/heads/dev.zip", fromShorthand[2])

        val fromFull = ProjectZipImporter.normalizeGitHubArchiveUrls("https://github.com/octocat/hello-world.git/")
        assertEquals(fromShorthand, fromFull)

        var threw = false
        try {
            ProjectZipImporter.normalizeGitHubArchiveUrls("https://example.com/not-github")
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun `stripCommonRootFolder leaves flat and multi-root archives intact`() {
        val flat = mapOf("index.html" to "<html/>", "src/app.js" to "")
        val (flatOut, flatRoot) = ProjectZipImporter.stripCommonRootFolder(flat)
        assertEquals(flat, flatOut)
        assertNull(flatRoot)

        val multiRoot = mapOf("a/file1.kt" to "", "b/file2.kt" to "")
        val (multiOut, multiRootName) = ProjectZipImporter.stripCommonRootFolder(multiRoot)
        assertEquals(multiRoot, multiOut)
        assertNull(multiRootName)
    }

    private fun buildZip(entries: Map<String, ByteArray>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            entries.forEach { (path, bytes) ->
                zip.putNextEntry(ZipEntry(path))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return baos.toByteArray()
    }
}
