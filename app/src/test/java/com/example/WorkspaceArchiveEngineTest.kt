package com.example

import com.example.apkgod.data.SampleProjects
import com.example.apkgod.data.WorkspaceArchiveEngine
import com.example.apkgod.data.WorkspaceArchiveMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class WorkspaceArchiveEngineTest {

    @Test
    fun `sanitizeArchivePath strips traversal segments and normalizes separators`() {
        assertEquals("src/main/App.kt", WorkspaceArchiveEngine.sanitizeArchivePath("/../src\\main/./App.kt"))
        assertEquals("index.html", WorkspaceArchiveEngine.sanitizeArchivePath("///index.html"))
        assertEquals("", WorkspaceArchiveEngine.sanitizeArchivePath("/../../"))
    }

    @Test
    fun `inferProjectTitle extracts title from strings xml or html title`() {
        val androidFiles = SampleProjects.buildNotepadNativeAndroidProject()
        assertEquals("Simple Notepad", WorkspaceArchiveEngine.inferProjectTitle(androidFiles))

        val webFiles = mapOf(
            "index.html" to "<!DOCTYPE html><html><head><title>Weather Pulse</title></head><body></body></html>",
            "style.css" to "body { margin: 0; }"
        )
        assertEquals("Weather Pulse", WorkspaceArchiveEngine.inferProjectTitle(webFiles))
    }

    @Test
    fun `buildWorkspaceZip packs sorted entries optionally wrapped in root folder`() {
        val files = mapOf(
            "script.js" to "console.log('ok');",
            "/index.html" to "<html><head><title>My Studio App</title></head><body>Hi</body></html>",
            "../assets/app.css" to "body { color: #fff; }"
        )

        val wrappedZip = WorkspaceArchiveEngine.buildWorkspaceZip(files, includeRootFolder = true)
        val wrappedEntries = WorkspaceArchiveEngine.listZipEntries(wrappedZip)

        assertEquals(
            listOf(
                "my-studio-app/assets/app.css",
                "my-studio-app/index.html",
                "my-studio-app/script.js"
            ),
            wrappedEntries
        )

        val flatZip = WorkspaceArchiveEngine.buildWorkspaceZip(files, includeRootFolder = false)
        val flatEntries = WorkspaceArchiveEngine.listZipEntries(flatZip)
        assertEquals(listOf("assets/app.css", "index.html", "script.js"), flatEntries)

        // Verify contents round-trip intact
        ZipInputStream(ByteArrayInputStream(flatZip)).use { zis ->
            val contents = mutableMapOf<String, String>()
            var entry = zis.nextEntry
            while (entry != null) {
                contents[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                zis.closeEntry()
                entry = zis.nextEntry
            }
            assertEquals("console.log('ok');", contents["script.js"])
        }
    }

    @Test
    fun `createArchiveSummary supports raw workspace and android studio modes`() {
        val webFiles = mapOf(
            "index.html" to "<html><head><title>Task Flow</title></head><body><h1>Tasks</h1></body></html>",
            "style.css" to "h1 { color: #38bdf8; }",
            "script.js" to "console.log('ready');"
        )

        val rawSummary = WorkspaceArchiveEngine.createArchiveSummary(
            projectFiles = webFiles,
            mode = WorkspaceArchiveMode.WORKSPACE_RAW,
            includeRootFolder = true,
            timestamp = "20261218-015000"
        )
        assertEquals("task-flow-workspace-20261218-015000.zip", rawSummary.archiveFileName)
        assertEquals("Task Flow", rawSummary.projectTitle)
        assertFalse(rawSummary.isNativeAndroid)
        assertEquals(3, rawSummary.fileCount)
        assertTrue(rawSummary.compressedSizeBytes > 0L)
        assertEquals(12, rawSummary.sha256Short.length)

        val gradleSummary = WorkspaceArchiveEngine.createArchiveSummary(
            projectFiles = webFiles,
            mode = WorkspaceArchiveMode.ANDROID_STUDIO_PROJECT,
            includeRootFolder = false,
            timestamp = "20261218-015000"
        )
        assertEquals("task-flow-android-project-20261218-015000.zip", gradleSummary.archiveFileName)
        assertTrue(gradleSummary.entryPaths.contains("app/build.gradle.kts"))
        assertTrue(gradleSummary.entryPaths.contains("app/src/main/assets/index.html"))
        assertTrue(gradleSummary.entryPaths.contains(".github/workflows/build-apk.yml"))
    }

    @Test
    fun `defaultPackageIdFor uses distinct suffixes for web and native apps`() {
        val webId = WorkspaceArchiveEngine.defaultPackageIdFor("Simple Notepad", isNative = false)
        val nativeId = WorkspaceArchiveEngine.defaultPackageIdFor("Simple Notepad", isNative = true)
        assertTrue(webId.endsWith(".web"))
        assertTrue(nativeId.endsWith(".native"))
        assertFalse(webId == nativeId)
    }

    @Test
    fun `createArchiveSummary applies custom title package id version and adaptive icon`() {
        val webFiles = mapOf(
            "index.html" to "<html><head><title>Old Title</title></head><body>Hi</body></html>"
        )
        val summary = WorkspaceArchiveEngine.createArchiveSummary(
            projectFiles = webFiles,
            mode = WorkspaceArchiveMode.ANDROID_STUDIO_PROJECT,
            includeRootFolder = false,
            timestamp = "20261226-130000",
            appTitleOverride = "Focus Timer",
            applicationIdOverride = "com.custom.focustimer",
            versionCode = 7,
            versionName = "2.3.1",
            iconTemplateId = "rocket",
            iconBgHex = "#1E293B"
        )

        assertEquals("Focus Timer", summary.projectTitle)
        assertEquals("com.custom.focustimer", summary.applicationId)
        assertEquals(7, summary.versionCode)
        assertEquals("2.3.1", summary.versionName)
        assertTrue(summary.entryPaths.contains("app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml"))
        assertTrue(summary.entryPaths.contains("app/src/main/res/drawable/ic_launcher_foreground.xml"))
        assertTrue(summary.entryPaths.contains("app/src/main/res/drawable/ic_launcher_background.xml"))

        val contents = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(summary.zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    contents[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        val gradle = contents["app/build.gradle.kts"]!!
        assertTrue(gradle.contains("applicationId = \"com.custom.focustimer\""))
        assertTrue(gradle.contains("versionCode = 7"))
        assertTrue(gradle.contains("versionName = \"2.3.1\""))
        val manifest = contents["app/src/main/AndroidManifest.xml"]!!
        assertTrue(manifest.contains("android:icon=\"@mipmap/ic_launcher\""))
    }
}

