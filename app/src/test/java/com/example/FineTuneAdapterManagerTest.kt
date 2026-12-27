package com.example

import com.example.apkgod.data.FineTuneConfig
import com.example.apkgod.data.FineTuneEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class FineTuneAdapterManagerTest {

    @Test
    fun `formatAdapterMetadata and parseAdapterMetadata round-trip accurately`() {
        val tempFile = File.createTempFile("adapter_roundtrip", ".lora")
        try {
            val config = FineTuneConfig(
                rank = 32,
                alpha = 64.0f,
                dropout = 0.1f,
                learningRate = 1.5e-4f,
                epochs = 4,
                batchSize = 4,
                useQlora = true
            )
            val history = listOf(2.412f, 1.985f, 1.540f, 1.123f, 0.876f)
            val raw = FineTuneEngine.formatAdapterMetadata(
                baseModelName = "Qwen2.5-Coder-3B",
                config = config,
                finalLoss = 0.876f,
                lossHistory = history,
                timestampMs = 1766750000000L
            )
            tempFile.writeText(raw)

            val parsed = FineTuneEngine.parseAdapterMetadata(tempFile)
            assertEquals(tempFile.name, parsed.fileName)
            assertEquals(tempFile.absolutePath, parsed.filePath)
            assertEquals("Qwen2.5-Coder-3B", parsed.baseModelName)
            assertEquals("QLoRA", parsed.method)
            assertEquals(32, parsed.rank)
            assertEquals(64.0f, parsed.alpha, 0.001f)
            assertEquals(1.5e-4f, parsed.learningRate, 1e-6f)
            assertEquals(4, parsed.epochs)
            assertEquals(0.876f, parsed.finalLoss, 0.001f)
            assertEquals(1766750000000L, parsed.timestampMs)
            assertTrue(parsed.sizeBytes > 0L)
            assertEquals(5, parsed.lossHistory.size)
            assertEquals(2.412f, parsed.lossHistory.first(), 0.001f)
            assertEquals(0.876f, parsed.lossHistory.last(), 0.001f)
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun `parseAdapterMetadata falls back gracefully on minimal or malformed file`() {
        val tempFile = File.createTempFile("adapter_minimal", ".lora")
        try {
            tempFile.writeText(
                """
                # Comment only line
                InvalidLineWithoutColon
                Method: LoRA
                LossHistory: 1.5, not_a_number, 0.9
                """.trimIndent()
            )
            val parsed = FineTuneEngine.parseAdapterMetadata(tempFile)
            assertEquals("Unknown model", parsed.baseModelName)
            assertEquals("LoRA", parsed.method)
            assertEquals(16, parsed.rank)
            assertEquals(32f, parsed.alpha, 0.001f)
            assertEquals(listOf(1.5f, 0.9f), parsed.lossHistory)
            assertEquals(0.9f, parsed.finalLoss, 0.001f)
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun `setActiveAdapter ignores missing files and accepts existing files`() {
        val tempDir = Files.createTempDirectory("lora_active_test").toFile()
        val existingFile = File(tempDir, "demo.lora").apply { writeText("Model: TinyLlama") }
        try {
            FineTuneEngine.setActiveAdapter(null)
            assertNull(FineTuneEngine.activeAdapterPath.value)

            FineTuneEngine.setActiveAdapter(File(tempDir, "does_not_exist.lora").absolutePath)
            assertNull(FineTuneEngine.activeAdapterPath.value)

            FineTuneEngine.setActiveAdapter(existingFile.absolutePath)
            assertEquals(existingFile.absolutePath, FineTuneEngine.activeAdapterPath.value)

            FineTuneEngine.setActiveAdapter("")
            assertNull(FineTuneEngine.activeAdapterPath.value)
            assertFalse(FineTuneEngine.activeAdapterPath.value != null)
        } finally {
            FineTuneEngine.setActiveAdapter(null)
            tempDir.deleteRecursively()
        }
    }
}
