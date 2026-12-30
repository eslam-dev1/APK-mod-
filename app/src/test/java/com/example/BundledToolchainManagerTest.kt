package com.example

import com.example.apkgod.data.ApkBuilder
import com.example.apkgod.data.BundledToolchainManager
import com.example.apkgod.ui.SettingsSearchCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipInputStream

class BundledToolchainManagerTest {

    @Test
    fun allCatalogedToolchainResourcesAreEmbeddedAndNonEmpty() {
        val entries = BundledToolchainManager.inspectBundledFiles()
        assertTrue(entries.size >= 10)
        entries.forEach { file ->
            assertTrue("Expected bundled resource ${file.spec.resourceName} to exist", file.isAvailable)
            assertTrue("Expected bundled resource ${file.spec.resourceName} to be non-empty", file.sizeBytes > 0L)
        }
    }

    @Test
    fun extractToolchainWritesAllFilesIncludingWrapperJarAndSdkConfig() {
        val tempDir = Files.createTempDirectory("apkgod-toolchain-test").toFile()
        try {
            val result = BundledToolchainManager.extractToolchainToDir(tempDir)
            assertTrue(result.success)
            assertEquals(BundledToolchainManager.catalog.size, result.fileCount)
            assertTrue(result.totalBytes > 40_000L)
            assertTrue(File(tempDir, "gradlew").exists())
            assertTrue(File(tempDir, "gradle/wrapper/gradle-wrapper.jar").length() > 10_000L)
            assertTrue(File(tempDir, "gradle/libs.versions.toml").readText().contains("agp = \"8.7.3\""))
            assertTrue(File(tempDir, "sdk-config.json").readText().contains("\"compileSdk\": 35"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun plantIntoProjectFilesMergesMissingConfigsAndPreservesCustomizations() {
        val existing = mapOf(
            "app/src/main/java/com/demo/app/MainActivity.kt" to "package com.demo.app\nclass MainActivity",
            "gradle.properties" to "# custom props"
        )
        val result = BundledToolchainManager.plantIntoProjectFiles(
            existingFiles = existing,
            appTitle = "Demo Native",
            overwriteExisting = false
        )

        assertTrue(result.skippedPaths.contains("gradle.properties"))
        assertEquals("# custom props", result.updatedFiles["gradle.properties"])
        assertTrue(result.addedPaths.contains("settings.gradle.kts"))
        assertTrue(result.addedPaths.contains("gradle/libs.versions.toml"))
        assertTrue(result.addedPaths.contains("sdk-config.json"))
        assertTrue(result.updatedFiles["settings.gradle.kts"]!!.contains("Demo Native"))
        assertTrue(result.updatedFiles["app/build.gradle.kts"]!!.contains("namespace = \"com.demo.app\""))
        assertFalse(result.updatedFiles.keys.any { it.endsWith("local.properties") })
    }

    @Test
    fun apkBuilderZipBundlesEmbeddedVersionCatalogAndSdkConfig() {
        val zipBytes = ApkBuilder.buildAndroidProjectZip(
            projectFiles = mapOf("index.html" to "<html><body>Hi</body></html>"),
            appTitle = "Catalog Test",
            applicationId = "com.demo.catalog"
        )
        val zipEntries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                zipEntries[entry.name] = zis.readBytes()
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        assertTrue(zipEntries.containsKey("gradle/libs.versions.toml"))
        assertTrue(zipEntries.containsKey("sdk-config.json"))
        assertTrue(zipEntries.containsKey("gradle/wrapper/gradle-wrapper.jar"))

        val generatedProps = zipEntries["gradle.properties"]?.toString(Charsets.UTF_8).orEmpty()
        assertTrue(generatedProps.contains("-Xmx3072m"))
        assertTrue(generatedProps.contains("-XX:MaxMetaspaceSize=768m"))
        assertTrue(generatedProps.contains("-XX:+UseG1GC"))
        assertTrue(generatedProps.contains("-XX:+UseStringDeduplication"))
        assertTrue(generatedProps.contains("org.gradle.caching=true"))
        assertTrue(generatedProps.contains("org.gradle.parallel=true"))
        assertTrue(generatedProps.contains("org.gradle.configuration-cache=true"))
        assertTrue(generatedProps.contains("kotlin.incremental=true"))

        val bundledProps = BundledToolchainManager.loadResourceText("gradle.properties").orEmpty()
        assertTrue(bundledProps.contains("-Xmx3072m"))
        assertTrue(bundledProps.contains("-XX:MaxMetaspaceSize=768m"))
        assertTrue(bundledProps.contains("-XX:+UseG1GC"))
        assertTrue(bundledProps.contains("-XX:+UseStringDeduplication"))
        assertTrue(bundledProps.contains("org.gradle.caching=true"))
        assertTrue(bundledProps.contains("org.gradle.parallel=true"))
        assertTrue(bundledProps.contains("org.gradle.configuration-cache=true"))
        assertTrue(bundledProps.contains("kotlin.incremental=true"))
    }

    @Test
    fun settingsSearchFindsEmbeddedGradleAndSdkFiles() {
        val hits = SettingsSearchCatalog.filter("sdk gradle")
        assertTrue(hits.any { it.id == "build_embedded_toolchain" })
    }
}
