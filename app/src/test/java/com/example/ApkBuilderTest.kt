package com.example

import com.example.apkgod.data.ApkBuilder
import com.example.apkgod.data.SampleProjects
import com.example.apkgod.ui.ProjectExportHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ApkBuilderTest {

    @Test
    fun webProjectZipIncludesWorkflowCustomTitleAndPackageId() {
        val files = mapOf(
            "index.html" to "<html><body>Hi</body></html>",
            "style.css" to "body { color: red; }",
            "script.js" to "console.log('ok');"
        )
        assertFalse(ApkBuilder.isNativeAndroidProject(files))

        val zipBytes = ApkBuilder.buildAndroidProjectZip(
            projectFiles = files,
            appTitle = "My Demo App",
            applicationId = "com.custom.demo"
        )

        val entries = readZipEntries(zipBytes)
        assertTrue(entries.containsKey(".github/workflows/build-apk.yml"))
        assertTrue(entries.containsKey("README.md"))
        assertTrue(entries.containsKey("app/proguard-rules.pro"))
        assertTrue(entries.containsKey("gradlew"))
        assertTrue(entries.containsKey("gradlew.bat"))
        assertTrue(entries.containsKey("gradle/wrapper/gradle-wrapper.properties"))
        assertTrue(entries["gradle/wrapper/gradle-wrapper.properties"]!!.contains("gradle-8.10.2-bin.zip"))
        assertTrue(entries.containsKey("gradle/wrapper/gradle-wrapper.jar"))
        assertTrue(entries.containsKey("app/src/main/assets/index.html"))
        assertTrue(entries["app/src/main/res/values/strings.xml"]!!.contains("My Demo App"))
        assertTrue(entries["app/build.gradle.kts"]!!.contains("applicationId = \"com.custom.demo\""))
        assertTrue(entries["app/build.gradle.kts"]!!.contains("compilerOptions"))
        assertFalse(entries["app/build.gradle.kts"]!!.contains("kotlinOptions"))
    }

    @Test
    fun nativeProjectZipDetectsComposeAndIncludesWorkflow() {
        val files = mapOf(
            "app/src/main/java/com/apkgod/nativeapp/MainActivity.kt" to "package com.apkgod.nativeapp\nclass MainActivity"
        )
        assertTrue(ApkBuilder.isNativeAndroidProject(files))

        val zipBytes = ApkBuilder.buildAndroidProjectZip(
            projectFiles = files,
            appTitle = "Native App",
            applicationId = "com.native.test"
        )

        val entries = readZipEntries(zipBytes)
        assertTrue(entries.containsKey(".github/workflows/build-apk.yml"))
        val workflow = entries[".github/workflows/build-apk.yml"]!!
        assertTrue(workflow.contains("android-actions/setup-android@v4"))
        assertFalse(workflow.contains("android-actions/setup-android@v3"))
        assertTrue(entries.containsKey("app/proguard-rules.pro"))
        assertTrue(entries.containsKey("gradlew"))
        assertTrue(entries.containsKey("gradlew.bat"))
        assertTrue(entries.containsKey("gradle/wrapper/gradle-wrapper.properties"))
        assertTrue(entries.containsKey("gradle/wrapper/gradle-wrapper.jar"))
        assertTrue(entries.containsKey("app/src/main/java/com/apkgod/nativeapp/MainActivity.kt"))
        assertTrue(entries["app/build.gradle.kts"]!!.contains("applicationId = \"com.native.test\""))
        assertTrue(entries["app/build.gradle.kts"]!!.contains("androidx.appcompat:appcompat"))
        assertTrue(entries["app/build.gradle.kts"]!!.contains("compilerOptions"))
        assertFalse(entries["app/build.gradle.kts"]!!.contains("kotlinOptions"))
        assertEquals("com.apkgod.webapp", ApkBuilder.sanitizePackageId("invalid", nativeProject = false))
    }

    @Test
    fun gradleLogProgressParsingAndBase64DecodingWorkCorrectly() {
        val compileProgress = ApkBuilder.estimateGradleTaskProgress("> Task :app:compileDebugKotlin", 0.35f)
        assertTrue(compileProgress != null && compileProgress.second in 0.50f..0.58f)

        val dexProgress = ApkBuilder.estimateGradleTaskProgress("> Task :app:dexBuilderDebug", 0.54f)
        assertTrue(dexProgress != null && dexProgress.second in 0.60f..0.74f)

        val pkgProgress = ApkBuilder.estimateGradleTaskProgress("> Task :app:packageDebug", 0.68f)
        assertTrue(pkgProgress != null && pkgProgress.second in 0.76f..0.88f)

        val signProgress = ApkBuilder.estimateGradleTaskProgress("> Task :app:validateSigningDebug", 0.82f)
        assertTrue(signProgress != null && signProgress.second >= 0.90f)

        val sample = "PK\u0003\u0004hello-apk"
        val decoded = ApkBuilder.decodeBase64("UEsDBGh lbGxvLWFwaw==")
        assertEquals(sample, decoded.toString(Charsets.UTF_8))
    }

    @Test
    fun apkExportFilenameAndSizeFormatting() {
        assertEquals("my-cool-app", ProjectExportHelper.sanitizeAppSlug("My Cool App! "))
        assertEquals("apkgod-app", ProjectExportHelper.sanitizeAppSlug("   "))
        assertEquals(
            "weather-pro-20261215-165500.apk",
            ProjectExportHelper.buildApkFileName("Weather Pro", "20261215-165500")
        )
        assertEquals("1 KB", ProjectExportHelper.formatByteSize(512))
        assertEquals("256 KB", ProjectExportHelper.formatByteSize(256 * 1024))
        assertEquals("2.50 MB", ProjectExportHelper.formatByteSize((2.5f * 1024 * 1024).toInt()))
    }

    @Test
    fun sampleNotepadProjectsPackageCleanlyForApkBuild() {
        val webFiles = SampleProjects.buildNotepadWebProject()
        assertFalse(ApkBuilder.isNativeAndroidProject(webFiles))
        val webZip = ApkBuilder.buildAndroidProjectZip(
            projectFiles = webFiles,
            appTitle = "Simple Notepad",
            applicationId = "com.apkgod.notepadweb"
        )
        val webEntries = readZipEntries(webZip)
        assertTrue(webEntries.containsKey("app/src/main/assets/index.html"))
        assertTrue(webEntries.containsKey("app/src/main/assets/style.css"))
        assertTrue(webEntries.containsKey("app/src/main/assets/script.js"))

        val nativeFiles = SampleProjects.buildNotepadNativeAndroidProject()
        assertTrue(ApkBuilder.isNativeAndroidProject(nativeFiles))
        assertEquals("com.apkgod.notepad", ApkBuilder.detectMainActivityPackage(nativeFiles))
        val nativeZip = ApkBuilder.buildAndroidProjectZip(
            projectFiles = nativeFiles,
            appTitle = "Simple Notepad",
            applicationId = "com.apkgod.notepad"
        )
        val nativeEntries = readZipEntries(nativeZip)
        assertTrue(nativeEntries.containsKey("app/src/main/java/com/apkgod/notepad/MainActivity.kt"))
        assertTrue(nativeEntries["app/build.gradle.kts"]!!.contains("namespace = \"com.apkgod.notepad\""))
        assertTrue(nativeEntries["app/build.gradle.kts"]!!.contains("applicationId = \"com.apkgod.notepad\""))
        assertTrue(nativeEntries.containsKey(".github/workflows/build-apk.yml"))
    }

    @Test
    fun verifyApkArchiveAcceptsValidApkAndRejectsFakePayloads() {
        val fakeText = "<html>500 Internal Server Error</html>".toByteArray(Charsets.UTF_8)
        val fakeRes = ApkBuilder.verifyApkArchive(fakeText)
        assertFalse(fakeRes.isValid)

        val zipWithoutManifest = ByteArrayOutputStream().apply {
            ZipOutputStream(this).use { zip ->
                zip.putNextEntry(ZipEntry("index.html"))
                zip.write("hi".toByteArray())
                zip.closeEntry()
            }
        }.toByteArray()
        assertFalse(ApkBuilder.verifyApkArchive(zipWithoutManifest).isValid)

        val validApkBytes = ByteArrayOutputStream().apply {
            ZipOutputStream(this).use { zip ->
                zip.putNextEntry(ZipEntry("AndroidManifest.xml"))
                zip.write(byteArrayOf(0x03, 0x00, 0x08, 0x00))
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("classes.dex"))
                zip.write(byteArrayOf(0x64, 0x65, 0x78, 0x0A))
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("resources.arsc"))
                zip.write(byteArrayOf(0x02, 0x00, 0x0C, 0x00))
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("META-INF/CERT.RSA"))
                zip.write(byteArrayOf(0x30, 0x82.toByte(), 0x01, 0x00))
                zip.closeEntry()
            }
        }.toByteArray()

        val validRes = ApkBuilder.verifyApkArchive(validApkBytes)
        assertTrue(validRes.isValid)
        assertTrue(validRes.hasManifest)
        assertTrue(validRes.hasDex)
        assertTrue(validRes.hasResources)
        assertTrue(validRes.isSigned)
        assertEquals(12, validRes.sha256Short.length)
        assertEquals(4, validRes.entryCount)

        val tempApk = File.createTempFile("test-verified", ".apk")
        try {
            tempApk.writeBytes(validApkBytes)
            val fileRes = ApkBuilder.verifyApkFile(tempApk)
            assertTrue(fileRes.isValid)
            assertEquals(validRes.sha256Short, fileRes.sha256Short)
        } finally {
            tempApk.delete()
        }
    }

    @Test
    fun apkExportChunkedProgressTrackingAndStageStatus() {
        val payload = ByteArray(150 * 1024) { (it % 251).toByte() }
        val byteOut = ByteArrayOutputStream()
        val byteCheckpoints = mutableListOf<Long>()
        ProjectExportHelper.writeBytesChunked(payload, byteOut, chunkSize = 64 * 1024) { written ->
            byteCheckpoints.add(written)
        }
        assertEquals(listOf(65536L, 131072L, payload.size.toLong()), byteCheckpoints)
        assertEquals(payload.size, byteOut.toByteArray().size)

        val streamOut = ByteArrayOutputStream()
        val streamCheckpoints = mutableListOf<Long>()
        val copied = ProjectExportHelper.copyStreamChunked(
            input = ByteArrayInputStream(payload),
            out = streamOut,
            chunkSize = 64 * 1024
        ) { written ->
            streamCheckpoints.add(written)
        }
        assertEquals(payload.size.toLong(), copied)
        assertTrue(streamCheckpoints.last() == payload.size.toLong())

        assertEquals(0.28f, ProjectExportHelper.calculateExportProgress(0L, copied), 0.001f)
        assertEquals(0.88f, ProjectExportHelper.calculateExportProgress(copied, copied), 0.001f)

        val writingState = com.example.apkgod.viewmodel.ApkExportProgress(
            fileName = "demo.apk",
            destinationLabel = "Downloads/AiApkBuild",
            stage = com.example.apkgod.viewmodel.ApkExportStage.WRITING,
            statusText = "Writing...",
            progress = 0.58f,
            bytesWritten = copied / 2,
            totalBytes = copied
        )
        assertTrue(writingState.isActive)

        val completedState = writingState.copy(
            stage = com.example.apkgod.viewmodel.ApkExportStage.COMPLETED,
            progress = 1f,
            bytesWritten = copied
        )
        assertFalse(completedState.isActive)

        val failedState = writingState.copy(
            stage = com.example.apkgod.viewmodel.ApkExportStage.FAILED,
            progress = 1f,
            isError = true
        )
        assertFalse(failedState.isActive)
    }

    private fun readZipEntries(zipBytes: ByteArray): Map<String, String> {
        val result = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    result[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return result
    }
}
