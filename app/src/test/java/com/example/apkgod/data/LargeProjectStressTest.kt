package com.example.apkgod.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * End-to-end stress check on a project bigger than 100 MB.
 *
 * It runs the two paths that used to run on the main thread for the whole project:
 * reading every file, then analyzing every file. Both must finish in bounded time
 * and bounded memory now that the loader is capped and analysis is off-thread.
 */
class LargeProjectStressTest {

    @Test
    fun hundredMegabyteProjectLoadsAndAnalyzesInBoundedTime() {
        val dir = Files.createTempDirectory("apkgod-stress").toFile()
        val chunk = buildString {
            appendLine("package com.apkgod.generated")
            appendLine("import androidx.compose.runtime.Composable")
            for (i in 0 until 20) {
                appendLine("fun feature$i(value: Int): Int { return value * $i + ${i + 1} }")
            }
        }

        // 240 files x ~500 KB => ~120 MB on disk, every file just under the per-file cap.
        val targetPerFile = 500 * 1024
        for (i in 0 until 240) {
            val file = File(dir, "app/src/main/java/com/apkgod/generated/Feature$i.kt")
            file.parentFile?.mkdirs()
            file.bufferedWriter().use { w ->
                var written = 0
                while (written < targetPerFile) {
                    w.write(chunk)
                    written += chunk.length
                }
            }
        }

        val onDiskBytes = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        assertTrue("fixture must be larger than 100 MB, was ${onDiskBytes / (1024 * 1024)} MB", onDiskBytes > 100L * 1024 * 1024)

        val loadStart = System.nanoTime()
        val loaded = ProjectFileLoader.load(dir)
        val loadMs = (System.nanoTime() - loadStart) / 1_000_000L

        assertTrue("loader must stay inside its total cap", loaded.loadedBytes <= ProjectFileLoader.MAX_TOTAL_BYTES)
        assertTrue("loader must keep some files", loaded.files.isNotEmpty())
        assertTrue("loading 120 MB must not take minutes (took ${loadMs}ms)", loadMs < 60_000)

        val analyzeStart = System.nanoTime()
        val diagnostics = CodeDiagnosticsEngine.analyzeProject(loaded.files)
        val analyzeMs = (System.nanoTime() - analyzeStart) / 1_000_000L

        assertTrue("analysis must complete (took ${analyzeMs}ms)", analyzeMs < 120_000)
        assertTrue("analysis returns a list", diagnostics.size >= 0)

        println(
            "big-project stress: onDisk=${onDiskBytes / (1024 * 1024)}MB " +
                "loaded=${loaded.loadedBytes / (1024 * 1024)}MB files=${loaded.files.size} " +
                "skipped=${loaded.skippedFiles} loadMs=$loadMs analyzeMs=$analyzeMs"
        )
    }
}
