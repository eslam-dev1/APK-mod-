package com.example

import com.example.apkgod.data.DeviceCapabilityProfile
import com.example.apkgod.data.DeviceModelAdvisor
import com.example.apkgod.data.DeviceModelFit
import com.example.apkgod.data.DevicePerformanceTier
import com.example.apkgod.data.GgufHeaderInspector
import com.example.apkgod.data.LitertlmHeaderInspector
import com.example.apkgod.data.LocalAccelBackend
import com.example.apkgod.data.LocalInferenceTelemetry
import com.example.apkgod.data.LocalLlamaManager
import com.example.apkgod.data.LocalModelCatalog
import com.example.apkgod.data.LocalModelCategory
import com.example.apkgod.data.LocalModelFormat
import com.example.apkgod.data.LocalRuntimeConfig
import com.example.apkgod.data.LocalTelemetryCalculator
import com.example.apkgod.data.AiHttpClient
import com.example.apkgod.data.DownloadProgress
import com.example.apkgod.data.DownloadSpeedCalculator
import com.example.apkgod.data.ModelDownloadForegroundService
import com.example.apkgod.data.TokenSample
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileOutputStream
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files

class OfflineLlmManagerTest {

    @Test
    fun catalogHasUniqueIdsValidHttpsUrlsBothFormatsAndRecommendedModel() {
        val models = LocalModelCatalog.models
        assertTrue(models.isNotEmpty())
        assertEquals(models.size, models.map { it.id }.toSet().size)
        assertTrue(models.any { it.isRecommended })
        assertTrue(models.any { it.format == LocalModelFormat.GGUF })
        assertTrue(models.any { it.format == LocalModelFormat.LITERTLM })
        models.forEach { spec ->
            assertTrue("URL must be HTTPS for ${spec.id}", spec.downloadUrl.startsWith("https://"))
            assertTrue(
                "File name must end with ${spec.format.extension} for ${spec.id}",
                spec.fileName.endsWith(spec.format.extension, ignoreCase = true)
            )
            assertTrue(LocalModelFormat.isSupportedFileName(spec.fileName))
            assertTrue("Estimated size must be positive for ${spec.id}", spec.estimatedSizeBytes > 0L)
            assertTrue("minRamGb must be positive for ${spec.id}", spec.minRamGb > 0.0)
        }
    }

    @Test
    fun catalogFilterMatchesCategoriesFormatAndCompactSizeThreshold() {
        assertEquals(LocalModelCatalog.models.size, LocalModelCatalog.filter(LocalModelCategory.ALL).size)

        val litertModels = LocalModelCatalog.filter(LocalModelCategory.ALL, LocalModelFormat.LITERTLM)
        assertTrue(litertModels.isNotEmpty())
        assertTrue(litertModels.all { it.format == LocalModelFormat.LITERTLM })

        val ggufModels = LocalModelCatalog.filter(LocalModelCategory.ALL, LocalModelFormat.GGUF)
        assertTrue(ggufModels.isNotEmpty())
        assertTrue(ggufModels.all { it.format == LocalModelFormat.GGUF })

        val compact = LocalModelCatalog.filter(LocalModelCategory.COMPACT)
        assertTrue(compact.isNotEmpty())
        assertTrue(compact.all { it.estimatedSizeBytes < 1024L * 1024L * 1024L })

        val coding = LocalModelCatalog.filter(LocalModelCategory.CODING)
        assertTrue(coding.isNotEmpty())
        assertTrue(coding.all { it.category == LocalModelCategory.CODING })

        val chat = LocalModelCatalog.filter(LocalModelCategory.CHAT)
        assertTrue(chat.all { it.category == LocalModelCategory.CHAT })

        val reasoning = LocalModelCatalog.filter(LocalModelCategory.REASONING)
        assertTrue(reasoning.all { it.category == LocalModelCategory.REASONING })
    }

    @Test
    fun parseQuantizationDetectsGgufAndLitertlmVariants() {
        assertEquals("Q4_K_M", LocalModelCatalog.parseQuantization("qwen2.5-coder-1.5b-instruct-q4_k_m.gguf"))
        assertEquals("Q8_0", LocalModelCatalog.parseQuantization("Llama-3.2-1B-Instruct-Q8_0.gguf"))
        assertEquals("Q5_K_S", LocalModelCatalog.parseQuantization("model_q5_k_s.gguf"))
        assertEquals("F16", LocalModelCatalog.parseQuantization("tiny-model-f16.gguf"))
        assertEquals("GGUF", LocalModelCatalog.parseQuantization("custom-weights.gguf"))

        assertEquals("INT4", LocalModelCatalog.parseQuantization("Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm"))
        assertEquals("INT8", LocalModelCatalog.parseQuantization("model-int8.litertlm"))
        assertEquals("FP16", LocalModelCatalog.parseQuantization("gemma-fp16.litertlm"))
        assertEquals("LiteRT", LocalModelCatalog.parseQuantization("Qwen3-0.6B.litertlm"))
    }

    @Test
    fun localModelFormatAndFileNameNormalizationWorkForGgufAndLitertlm() {
        assertEquals(LocalModelFormat.LITERTLM, LocalModelFormat.fromFileName("gemma-4-E2B-it.litertlm"))
        assertEquals(LocalModelFormat.GGUF, LocalModelFormat.fromFileName("qwen.gguf"))
        assertTrue(LocalModelFormat.isSupportedFileName("MODEL.LITERTLM"))
        assertTrue(LocalModelFormat.isSupportedFileName("model.gguf"))
        assertFalse(LocalModelFormat.isSupportedFileName("model.bin"))

        assertEquals(
            "custom_qwen.litertlm",
            LocalLlamaManager.normalizeModelFileName(
                "custom qwen",
                "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B.litertlm"
            )
        )
        assertEquals(
            "Qwen3-0.6B.litertlm",
            LocalLlamaManager.normalizeModelFileName("Qwen3-0.6B.litertlm", "https://example.com/file")
        )
    }

    @Test
    fun litertlmHeaderInspectorValidatesMagicAndRejectsHtmlOrBadHeaders() {
        val validMagic = "LITERTLM\u0001\u0000\u0000\u0000\u0000\u0000\u0000\u0000".toByteArray(Charsets.US_ASCII)
        val validInfo = LitertlmHeaderInspector.inspectBytes(validMagic)
        assertTrue(validInfo.isValid)
        assertTrue(validInfo.summary.contains("LiteRT-LM"))

        val validZipBundle = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0, 0, 0, 0, 0, 0, 0, 0)
        assertTrue(LitertlmHeaderInspector.inspectBytes(validZipBundle).isValid)

        val htmlError = "<!DOCTYPE html><html>404".toByteArray(Charsets.US_ASCII)
        val htmlInfo = LitertlmHeaderInspector.inspectBytes(htmlError)
        assertFalse(htmlInfo.isValid)
        assertTrue(htmlInfo.summary.contains("HTML"))

        assertFalse(LitertlmHeaderInspector.inspectBytes("BAD!".toByteArray(Charsets.US_ASCII)).isValid)
    }

    @Test
    fun ggufHeaderInspectorValidatesWellFormedHeader() {
        val header = buildGgufHeader(version = 3, tensorCount = 338L, kvCount = 26L)
        val info = GgufHeaderInspector.inspectBytes(header)
        assertTrue(info.isValid)
        assertEquals(3, info.version)
        assertEquals(338L, info.tensorCount)
        assertEquals(26L, info.metadataKvCount)
        assertTrue(info.summary.contains("v3"))
        assertTrue(info.summary.contains("338"))
    }

    @Test
    fun ggufHeaderInspectorRejectsBadMagicTruncatedAndUnsupportedVersions() {
        val truncated = byteArrayOf(0x47, 0x47, 0x55, 0x46, 3, 0)
        assertFalse(GgufHeaderInspector.inspectBytes(truncated).isValid)

        val badMagic = buildGgufHeader(magic = "NOPE", version = 3, tensorCount = 10L, kvCount = 5L)
        assertFalse(GgufHeaderInspector.inspectBytes(badMagic).isValid)

        val unsupportedVersion = buildGgufHeader(version = 99, tensorCount = 10L, kvCount = 5L)
        assertFalse(GgufHeaderInspector.inspectBytes(unsupportedVersion).isValid)

        val negativeTensors = buildGgufHeader(version = 3, tensorCount = -1L, kvCount = 5L)
        assertFalse(GgufHeaderInspector.inspectBytes(negativeTensors).isValid)
    }

    @Test
    fun runtimeConfigNormalizedClampsAllBoundsAndPreservesBackend() {
        val low = LocalRuntimeConfig(
            contextSize = 128,
            threads = 0,
            temperature = -0.5f,
            topP = 0.0f,
            topK = 0,
            backend = LocalAccelBackend.GPU
        ).normalized(maxCores = 8)
        assertEquals(512, low.contextSize)
        assertEquals(1, low.threads)
        assertEquals(0f, low.temperature, 0.0001f)
        assertEquals(0.1f, low.topP, 0.0001f)
        assertEquals(1, low.topK)
        assertEquals(LocalAccelBackend.GPU, low.backend)

        val high = LocalRuntimeConfig(
            contextSize = 65536,
            threads = 64,
            temperature = 2.0f,
            topP = 1.5f,
            topK = 500
        ).normalized(maxCores = 8)
        assertEquals(32768, high.contextSize)
        assertEquals(8, high.threads)
        assertEquals(1f, high.temperature, 0.0001f)
        assertEquals(1f, high.topP, 0.0001f)
        assertEquals(100, high.topK)
        assertEquals(LocalAccelBackend.CPU, high.backend)

        val extended = LocalRuntimeConfig(contextSize = 16384).normalized(maxCores = 8)
        assertEquals(16384, extended.contextSize)
    }

    @Test
    fun formatBytesScalesAcrossUnits() {
        assertEquals("0 B", LocalModelCatalog.formatBytes(-50L))
        assertEquals("512 B", LocalModelCatalog.formatBytes(512L))
        assertEquals("4 KB", LocalModelCatalog.formatBytes(4096L))
        assertEquals("10.0 MB", LocalModelCatalog.formatBytes(10L * 1024L * 1024L))
        assertEquals("1.50 GB", LocalModelCatalog.formatBytes((1.5 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun telemetryCalculatorComputesRollingAverageChunkTokensAndMemoryPressure() {
        assertEquals(0, LocalTelemetryCalculator.estimateChunkTokenCount(""))
        assertEquals(1, LocalTelemetryCalculator.estimateChunkTokenCount("fun"))
        assertTrue(LocalTelemetryCalculator.estimateChunkTokenCount("Hello world from offline LLM") >= 5)

        val samples = listOf(
            TokenSample(timestampMs = 500L, tokenCount = 10),   // Outside 1200ms window at now=2200
            TokenSample(timestampMs = 1200L, tokenCount = 8),
            TokenSample(timestampMs = 1700L, tokenCount = 8),
            TokenSample(timestampMs = 2200L, tokenCount = 8)
        )
        // Window [1000..2200]: 24 tokens over 1000ms (2200 - 1200) -> 24.0 tok/s
        val rolling = LocalTelemetryCalculator.computeRollingTokensPerSec(
            samples = samples,
            nowMs = 2200L,
            windowMs = 1200L
        )
        assertEquals(24.0f, rolling, 0.05f)
        assertEquals(0f, LocalTelemetryCalculator.computeRollingTokensPerSec(emptyList(), 2200L), 0.01f)

        assertEquals(15.0f, LocalTelemetryCalculator.computeAverageTokensPerSec(30, 2000L), 0.05f)
        assertEquals(0f, LocalTelemetryCalculator.computeAverageTokensPerSec(0, 2000L), 0.01f)

        assertEquals(0.75f, LocalTelemetryCalculator.computeMemoryPressureRatio(2_000_000_000L, 8_000_000_000L), 0.001f)
        assertEquals(0f, LocalTelemetryCalculator.computeMemoryPressureRatio(100L, 0L), 0.001f)

        val defaultTelemetry = LocalInferenceTelemetry()
        assertFalse(defaultTelemetry.isInferring)
        assertEquals(0, defaultTelemetry.tokensGenerated)
    }

    @Test
    fun normalizeDirectModelUrlConvertsBlobLinksToDirectDownloads() {
        assertEquals(
            "https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/resolve/main/qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",
            LocalLlamaManager.normalizeDirectModelUrl(
                " https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/blob/main/qwen2.5-coder-1.5b-instruct-q4_k_m.gguf "
            )
        )
        assertEquals(
            "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B.litertlm",
            LocalLlamaManager.normalizeDirectModelUrl(
                "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B.litertlm"
            )
        )
        assertEquals(
            "https://raw.githubusercontent.com/org/repo/main/model.gguf",
            LocalLlamaManager.normalizeDirectModelUrl(
                "https://github.com/org/repo/blob/main/model.gguf"
            )
        )
    }

    @Test
    fun deviceModelAdvisorAdaptsCatalogToDeviceRamAbiAndGpu() {
        val entryPhone = DeviceCapabilityProfile(
            deviceLabel = "Entry Phone",
            primaryAbi = "arm64-v8a",
            supports64Bit = true,
            cpuCores = 4,
            totalRamGb = 2.8,
            availRamGb = 1.4,
            freeStorageBytes = 8L * 1024L * 1024L * 1024L,
            hasOpenClGpu = false,
            tier = DeviceModelAdvisor.classifyTier(2.8)
        )
        assertEquals(DevicePerformanceTier.ENTRY, entryPhone.tier)

        val entryCompatible = DeviceModelAdvisor.filterAndRankForDevice(
            specs = LocalModelCatalog.models,
            profile = entryPhone,
            onlyDeviceCompatible = true
        )
        assertTrue(entryCompatible.isNotEmpty())
        assertTrue(entryCompatible.all { it.spec.minRamGb <= 3.0 })
        assertTrue(entryCompatible.none { it.spec.id == "litert_gemma4_e2b_it" })

        val flagshipPhone = DeviceCapabilityProfile(
            deviceLabel = "Flagship Phone",
            primaryAbi = "arm64-v8a",
            supports64Bit = true,
            cpuCores = 8,
            totalRamGb = 12.0,
            availRamGb = 7.5,
            freeStorageBytes = 64L * 1024L * 1024L * 1024L,
            hasOpenClGpu = true,
            tier = DeviceModelAdvisor.classifyTier(12.0)
        )
        assertEquals(DevicePerformanceTier.FLAGSHIP, flagshipPhone.tier)

        val flagshipCompatible = DeviceModelAdvisor.filterAndRankForDevice(
            specs = LocalModelCatalog.models,
            profile = flagshipPhone,
            onlyDeviceCompatible = true
        )
        assertEquals(LocalModelCatalog.models.size, flagshipCompatible.size)
        val gemmaAssessment = flagshipCompatible.first { it.spec.id == "litert_gemma4_e2b_it" }
        assertEquals(LocalAccelBackend.GPU, gemmaAssessment.preferredBackend)
        assertEquals(DeviceModelFit.OPTIMAL, gemmaAssessment.fit)

        val arm32Phone = flagshipPhone.copy(
            primaryAbi = "armeabi-v7a",
            supports64Bit = false,
            hasOpenClGpu = false
        )
        val arm32Filtered = DeviceModelAdvisor.filterAndRankForDevice(
            specs = LocalModelCatalog.models,
            profile = arm32Phone,
            onlyDeviceCompatible = true
        )
        assertTrue(arm32Filtered.all { it.spec.estimatedSizeBytes <= 650L * 1024L * 1024L })
    }

    @Test
    fun downloadSpeedCalculatorFormatsSpeedEtaAndSmoothRate() {
        assertEquals("", DownloadSpeedCalculator.formatSpeed(0.0))
        assertEquals("500 KB/s", DownloadSpeedCalculator.formatSpeed(500.0 * 1024.0))
        assertEquals("12.5 MB/s", DownloadSpeedCalculator.formatSpeed(12.5 * 1024.0 * 1024.0))

        assertEquals("", DownloadSpeedCalculator.formatEta(0L, 1024.0))
        assertEquals("< 1s left", DownloadSpeedCalculator.formatEta(512L, 1024.0))
        assertEquals("45s left", DownloadSpeedCalculator.formatEta(45_000L, 1_000.0))
        assertEquals("2m 5s left", DownloadSpeedCalculator.formatEta(125_000L, 1_000.0))
        assertEquals("1h 1m left", DownloadSpeedCalculator.formatEta(3_660_000L, 1_000.0))

        assertEquals(1000.0, DownloadSpeedCalculator.smoothRate(0.0, 1000.0), 0.01)
        assertEquals(1350.0, DownloadSpeedCalculator.smoothRate(1000.0, 2000.0), 0.01)

        val dp = DownloadProgress(
            isDownloading = true,
            progressFraction = 0.5f,
            downloadedBytes = 500L,
            totalBytes = 1000L,
            speedText = "10.0 MB/s",
            etaText = "42s left",
            isBackgroundServiceActive = true,
            isResumed = true,
            statusLabel = "Background service downloading...",
            activeFileName = "qwen3-0.6b.litertlm"
        )
        assertTrue(dp.isBackgroundServiceActive)
        assertTrue(dp.isResumed)
        assertEquals("42s left", dp.etaText)
        assertEquals("com.example.apkgod.action.START_MODEL_DOWNLOAD", ModelDownloadForegroundService.ACTION_START_DOWNLOAD)
        assertEquals("com.example.apkgod.action.CANCEL_MODEL_DOWNLOAD", ModelDownloadForegroundService.ACTION_CANCEL_DOWNLOAD)
    }

    @Test
    fun okHttpDownloadInstanceStreamsAndResumesLargeModelPayload() = runBlocking {
        val header = "LITERTLM\u0001\u0000\u0000\u0000\u0000\u0000\u0000\u0000".toByteArray(Charsets.US_ASCII)
        val payload = ByteArray(128 * 1024) { idx -> if (idx < header.size) header[idx] else (idx % 251).toByte() }
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val tempDir = Files.createTempDirectory("model-dl-test").toFile()
        val partialFile = File(tempDir, "test-model.litertlm.tmp")
        try {
            server.createContext("/model.litertlm") { exchange ->
                val rangeHeader = exchange.requestHeaders.getFirst("Range")
                if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
                    val start = rangeHeader.removePrefix("bytes=").substringBefore('-').toIntOrNull() ?: 0
                    val slice = payload.copyOfRange(start, payload.size)
                    exchange.responseHeaders.add("Content-Type", "application/octet-stream")
                    exchange.responseHeaders.add("Content-Range", "bytes $start-${payload.size - 1}/${payload.size}")
                    exchange.sendResponseHeaders(206, slice.size.toLong())
                    exchange.responseBody.use { it.write(slice) }
                } else {
                    exchange.responseHeaders.add("Content-Type", "application/octet-stream")
                    exchange.sendResponseHeaders(200, payload.size.toLong())
                    exchange.responseBody.use { it.write(payload) }
                }
            }
            server.start()

            // Seed first 32 KB to exercise HTTP 206 resume path
            val splitPoint = 32 * 1024
            partialFile.writeBytes(payload.copyOfRange(0, splitPoint))

            val url = "http://127.0.0.1:${server.address.port}/model.litertlm"
            val req = Request.Builder()
                .url(url)
                .addHeader("Range", "bytes=$splitPoint-")
                .build()

            withContext(Dispatchers.IO) {
                AiHttpClient.downloadInstance.newCall(req).execute().use { resp ->
                    assertEquals(206, resp.code)
                    val remaining = resp.body!!.byteStream()
                    FileOutputStream(partialFile, true).use { out ->
                        remaining.copyTo(out)
                    }
                }
            }

            assertEquals(payload.size.toLong(), partialFile.length())
            assertTrue(LitertlmHeaderInspector.inspect(partialFile).isValid)
        } finally {
            server.stop(0)
            tempDir.deleteRecursively()
        }
    }

    private fun buildGgufHeader(
        magic: String = "GGUF",
        version: Int,
        tensorCount: Long,
        kvCount: Long
    ): ByteArray {
        val buffer = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put(magic.toByteArray(Charsets.US_ASCII))
        buffer.putInt(version)
        buffer.putLong(tensorCount)
        buffer.putLong(kvCount)
        return buffer.array()
    }
}
