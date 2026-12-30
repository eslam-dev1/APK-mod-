package com.example.apkgod.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Reproduces the "app closes on a big project" scenario.
 * Builds a project larger than 100 MB (many text files plus binaries and a build
 * folder) and proves the loader keeps what it reads inside its caps instead of
 * pulling everything into the heap.
 */
class ProjectFileLoaderTest {

    private fun tempProject(): File = Files.createTempDirectory("apkgod-project").toFile()

    private fun write(file: File, bytes: Int) {
        file.parentFile?.mkdirs()
        val chunk = "fun main() { println(\"hello from apkgod\") }\n"
        file.bufferedWriter().use { w ->
            var written = 0
            while (written < bytes) {
                w.write(chunk)
                written += chunk.length
            }
        }
    }

    @Test
    fun largeProjectStaysWithinMemoryCaps() {
        val dir = tempProject()

        // 300 source files, ~400 KB each => ~120 MB of text on disk.
        for (i in 0 until 300) {
            write(File(dir, "src/feature_$i/Feature$i.kt"), 400 * 1024)
        }
        // A big binary asset that must never be read as text.
        write(File(dir, "assets/big_image.png"), 30 * 1024 * 1024)
        // Build output that must be ignored completely.
        write(File(dir, "build/intermediates/huge.kt"), 20 * 1024 * 1024)
        write(File(dir, "app/src/main/java/MainActivity.kt"), 2 * 1024)

        val result = ProjectFileLoader.load(dir)

        assertTrue("project on disk is bigger than 100 MB", dirSize(dir) > 100L * 1024 * 1024)
        assertTrue("loader must not read the whole project", result.loadedBytes <= ProjectFileLoader.MAX_TOTAL_BYTES)
        assertTrue("loader must cap the file count", result.files.size <= ProjectFileLoader.MAX_FILES)
        assertTrue("loader must report truncation", result.truncated)
        assertFalse("binaries must be skipped", result.files.keys.any { it.endsWith(".png") })
        assertFalse("build output must be skipped", result.files.keys.any { it.startsWith("build/") })
        assertTrue("entry file still loads", result.files.containsKey("app/src/main/java/MainActivity.kt"))
        assertTrue("skipped files are reported", result.skippedFiles > 0)
    }

    @Test
    fun normalProjectLoadsFullyAndIsOrdered() {
        val dir = tempProject()
        write(File(dir, "src/other.kt"), 1_000)
        write(File(dir, "index.html"), 1_000)
        write(File(dir, "MainActivity.kt"), 1_000)

        val result = ProjectFileLoader.load(dir)

        assertEquals(3, result.files.size)
        assertFalse(result.truncated)
        assertEquals("MainActivity.kt", result.files.keys.first())
        assertEquals("index.html", result.files.keys.toList()[1])
    }

    @Test
    fun oversizedSingleFileIsSkipped() {
        val dir = tempProject()
        write(File(dir, "src/huge.kt"), 900 * 1024)
        write(File(dir, "src/small.kt"), 1_000)

        val result = ProjectFileLoader.load(dir)

        assertEquals(1, result.files.size)
        assertTrue(result.files.containsKey("src/small.kt"))
        assertEquals(1, result.skippedFiles)
    }

    @Test
    fun missingDirectoryIsSafe() {
        val result = ProjectFileLoader.load(File(tempProject(), "does-not-exist"))
        assertTrue(result.files.isEmpty())
        assertFalse(result.truncated)
    }

    private fun dirSize(dir: File): Long =
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
}
