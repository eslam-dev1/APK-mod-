package com.example.apkgod.data

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Debug
import android.os.StatFs
import android.provider.OpenableColumns
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import dev.ffmpegkit.llama.Llama
import dev.ffmpegkit.llama.LlamaConfig
import dev.ffmpegkit.llama.LlamaModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

enum class LocalModelFormat(val label: String, val extension: String) {
    GGUF("GGUF", ".gguf"),
    LITERTLM("LiteRT-LM", ".litertlm");

    companion object {
        fun fromFileName(fileName: String): LocalModelFormat =
            if (fileName.trim().endsWith(".litertlm", ignoreCase = true)) LITERTLM else GGUF

        fun isSupportedFileName(fileName: String): Boolean {
            val lower = fileName.trim().lowercase(Locale.US)
            return lower.endsWith(".gguf") || lower.endsWith(".litertlm")
        }
    }
}

enum class LocalAccelBackend(val label: String) {
    CPU("CPU"),
    GPU("GPU")
}

enum class LocalModelCategory(val label: String) {
    ALL("All"),
    CODING("Coding"),
    CHAT("Chat"),
    REASONING("Reasoning"),
    COMPACT("Small (<1GB)")
}

data class LocalGgufModelSpec(
    val id: String,
    val displayName: String,
    val fileName: String,
    val downloadUrl: String,
    val repoId: String,
    val quantization: String,
    val parameterLabel: String,
    val estimatedSizeBytes: Long,
    val estimatedSizeLabel: String,
    val minRamGb: Double,
    val category: LocalModelCategory,
    val description: String,
    val isRecommended: Boolean = false,
    val format: LocalModelFormat = LocalModelFormat.GGUF,
    val supportedBackends: List<LocalAccelBackend> = listOf(LocalAccelBackend.CPU)
)

data class GgufHeaderInfo(
    val isValid: Boolean,
    val version: Int = 0,
    val tensorCount: Long = 0L,
    val metadataKvCount: Long = 0L,
    val summary: String
)

data class LocalRuntimeConfig(
    val contextSize: Int = LocalAiConstants.DEFAULT_CONTEXT_SIZE,
    val threads: Int = minOf(4, Runtime.getRuntime().availableProcessors().coerceAtLeast(1)),
    val temperature: Float = 0.7f,
    val topP: Float = 0.95f,
    val topK: Int = 40,
    val backend: LocalAccelBackend = LocalAccelBackend.CPU
) {
    fun normalized(maxCores: Int = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)): LocalRuntimeConfig =
        copy(
            contextSize = contextSize.coerceIn(512, LocalAiConstants.MAX_CONTEXT_SIZE),
            threads = threads.coerceIn(1, maxCores.coerceAtLeast(1)),
            temperature = temperature.coerceIn(0f, 1f),
            topP = topP.coerceIn(0.1f, 1f),
            topK = topK.coerceIn(1, 100)
        )
}

data class LocalStorageStatus(
    val modelsTotalBytes: Long,
    val freeDeviceBytes: Long,
    val modelCount: Int
)

data class LocalInferenceResult(
    val text: String,
    val tokensGenerated: Int,
    val tokensPerSecond: Float,
    val format: LocalModelFormat,
    val backendLabel: String
)

data class TokenSample(
    val timestampMs: Long,
    val tokenCount: Int
)

data class MemorySnapshot(
    val processPssMb: Int = 0,
    val nativeHeapAllocatedMb: Int = 0,
    val jvmHeapUsedMb: Int = 0,
    val deviceAvailRamGb: Double = 0.0,
    val deviceTotalRamGb: Double = 0.0,
    val memoryPressureRatio: Float = 0f
)

data class LocalInferenceTelemetry(
    val isInferring: Boolean = false,
    val isLoading: Boolean = false,
    val modelName: String? = null,
    val format: LocalModelFormat? = null,
    val backendLabel: String? = null,
    val tokensGenerated: Int = 0,
    val instantTokensPerSec: Float = 0f,
    val averageTokensPerSec: Float = 0f,
    val peakTokensPerSec: Float = 0f,
    val timeToFirstTokenMs: Long? = null,
    val elapsedMs: Long = 0L,
    val processPssMb: Int = 0,
    val nativeHeapAllocatedMb: Int = 0,
    val jvmHeapUsedMb: Int = 0,
    val baselineProcessPssMb: Int = 0,
    val peakProcessPssMb: Int = 0,
    val inferenceDeltaMb: Int = 0,
    val deviceAvailRamGb: Double = 0.0,
    val deviceTotalRamGb: Double = 0.0,
    val memoryPressureRatio: Float = 0f,
    val updatedAtMs: Long = 0L
)

enum class DevicePerformanceTier(val label: String) {
    ENTRY("Entry (<4 GB)"),
    STANDARD("Standard (4-5 GB)"),
    HIGH("High (6-7 GB)"),
    FLAGSHIP("Flagship (8 GB+)")
}

enum class DeviceModelFit(val badge: String) {
    OPTIMAL("Recommended"),
    COMPATIBLE("Compatible"),
    HEAVY("Heavy · Tight RAM"),
    UNSUPPORTED("Incompatible")
}

data class DeviceCapabilityProfile(
    val deviceLabel: String,
    val primaryAbi: String,
    val supports64Bit: Boolean,
    val cpuCores: Int,
    val totalRamGb: Double,
    val availRamGb: Double,
    val freeStorageBytes: Long,
    val hasOpenClGpu: Boolean,
    val tier: DevicePerformanceTier
)

data class CatalogModelAssessment(
    val spec: LocalGgufModelSpec,
    val fit: DeviceModelFit,
    val score: Int,
    val reason: String,
    val preferredBackend: LocalAccelBackend
)

data class VerifiedModelLink(
    val isReachable: Boolean,
    val normalizedUrl: String,
    val resolvedUrl: String = normalizedUrl,
    val suggestedFileName: String = "",
    val format: LocalModelFormat = LocalModelFormat.GGUF,
    val contentLengthBytes: Long = -1L,
    val formattedSize: String = "Unknown",
    val supportsResume: Boolean = false,
    val isValidModelHeader: Boolean = false,
    val headerSummary: String = "",
    val httpStatus: Int = 0,
    val message: String
)

object DeviceModelAdvisor {
    fun classifyTier(totalRamGb: Double): DevicePerformanceTier = when {
        totalRamGb >= 7.5 -> DevicePerformanceTier.FLAGSHIP
        totalRamGb >= 5.5 -> DevicePerformanceTier.HIGH
        totalRamGb >= 3.5 -> DevicePerformanceTier.STANDARD
        else -> DevicePerformanceTier.ENTRY
    }

    fun assessModel(
        spec: LocalGgufModelSpec,
        totalRamGb: Double,
        availRamGb: Double,
        freeStorageBytes: Long,
        supports64Bit: Boolean,
        hasOpenClGpu: Boolean
    ): CatalogModelAssessment {
        val preferredBackend = if (hasOpenClGpu && spec.supportedBackends.contains(LocalAccelBackend.GPU)) {
            LocalAccelBackend.GPU
        } else {
            LocalAccelBackend.CPU
        }

        if (!supports64Bit && spec.estimatedSizeBytes > 650L * 1024L * 1024L) {
            return CatalogModelAssessment(
                spec = spec,
                fit = DeviceModelFit.UNSUPPORTED,
                score = -100,
                reason = "Needs 64-bit ARM device (detected 32-bit ABI)",
                preferredBackend = preferredBackend
            )
        }

        val requiredFreeStorage = spec.estimatedSizeBytes + 200L * 1024L * 1024L
        val storageTight = freeStorageBytes > 0L && freeStorageBytes < requiredFreeStorage
        val ramShortfall = totalRamGb > 0.5 && (totalRamGb + 0.2) < spec.minRamGb

        if (ramShortfall) {
            return CatalogModelAssessment(
                spec = spec,
                fit = DeviceModelFit.HEAVY,
                score = 10 - ((spec.minRamGb - totalRamGb) * 10).roundToInt(),
                reason = String.format(
                    Locale.US,
                    "Needs %.1f GB+ RAM (device has %.1f GB)",
                    spec.minRamGb,
                    totalRamGb
                ),
                preferredBackend = preferredBackend
            )
        }

        if (storageTight) {
            return CatalogModelAssessment(
                spec = spec,
                fit = DeviceModelFit.HEAVY,
                score = 20,
                reason = "Low free storage (${LocalModelCatalog.formatBytes(freeStorageBytes)} free)",
                preferredBackend = preferredBackend
            )
        }

        val tier = classifyTier(totalRamGb)
        val isGpuFastPath = spec.format == LocalModelFormat.LITERTLM && hasOpenClGpu
        val isTierMatch = when (tier) {
            DevicePerformanceTier.ENTRY -> spec.estimatedSizeBytes <= 650L * 1024L * 1024L
            DevicePerformanceTier.STANDARD -> spec.minRamGb <= 3.6
            DevicePerformanceTier.HIGH -> spec.minRamGb in 3.0..6.2
            DevicePerformanceTier.FLAGSHIP -> spec.minRamGb >= 3.0
        }

        val fit = if (isTierMatch || spec.isRecommended || isGpuFastPath) {
            DeviceModelFit.OPTIMAL
        } else {
            DeviceModelFit.COMPATIBLE
        }

        var score = if (fit == DeviceModelFit.OPTIMAL) 100 else 65
        if (spec.isRecommended) score += 15
        if (isGpuFastPath) score += 12
        if (availRamGb > 0.5 && spec.minRamGb <= availRamGb + 0.6) score += 8
        if (tier == DevicePerformanceTier.FLAGSHIP && spec.estimatedSizeBytes >= 900L * 1024L * 1024L) {
            score += 10
        }

        val reason = buildString {
            if (totalRamGb > 0.5) {
                append(String.format(Locale.US, "Fits %.1f GB RAM", totalRamGb))
            } else {
                append("Compatible")
            }
            if (isGpuFastPath) {
                append(" · OpenCL GPU ready")
            } else if (spec.format == LocalModelFormat.LITERTLM) {
                append(" · LiteRT fast CPU")
            } else {
                append(" · Offline GGUF")
            }
        }

        return CatalogModelAssessment(
            spec = spec,
            fit = fit,
            score = score,
            reason = reason,
            preferredBackend = preferredBackend
        )
    }

    fun filterAndRankForDevice(
        specs: List<LocalGgufModelSpec>,
        profile: DeviceCapabilityProfile,
        onlyDeviceCompatible: Boolean
    ): List<CatalogModelAssessment> {
        val assessed = specs.map { spec ->
            assessModel(
                spec = spec,
                totalRamGb = profile.totalRamGb,
                availRamGb = profile.availRamGb,
                freeStorageBytes = profile.freeStorageBytes,
                supports64Bit = profile.supports64Bit,
                hasOpenClGpu = profile.hasOpenClGpu
            )
        }
        val filtered = if (onlyDeviceCompatible) {
            assessed.filter { it.fit == DeviceModelFit.OPTIMAL || it.fit == DeviceModelFit.COMPATIBLE }
        } else {
            assessed
        }
        return filtered.sortedWith(
            compareByDescending<CatalogModelAssessment> { it.score }
                .thenBy { it.spec.estimatedSizeBytes }
        )
    }
}

object LocalTelemetryCalculator {
    const val DEFAULT_ROLLING_WINDOW_MS = 1200L

    fun estimateChunkTokenCount(chunk: String): Int {
        if (chunk.isEmpty()) return 0
        if (chunk.length <= 6) return 1
        return maxOf(1, (chunk.length + 2) / 4)
    }

    fun computeRollingTokensPerSec(
        samples: List<TokenSample>,
        nowMs: Long,
        windowMs: Long = DEFAULT_ROLLING_WINDOW_MS
    ): Float {
        if (samples.isEmpty()) return 0f
        val cutoff = nowMs - windowMs
        var totalTokens = 0
        var earliestTimestamp = Long.MAX_VALUE
        for (sample in samples) {
            if (sample.timestampMs in cutoff..nowMs && sample.tokenCount > 0) {
                totalTokens += sample.tokenCount
                if (sample.timestampMs < earliestTimestamp) {
                    earliestTimestamp = sample.timestampMs
                }
            }
        }
        if (totalTokens <= 0 || earliestTimestamp == Long.MAX_VALUE) return 0f
        val spanMs = (nowMs - earliestTimestamp).coerceIn(200L, windowMs)
        val rawRate = totalTokens.toFloat() / (spanMs.toFloat() / 1000f)
        return (rawRate * 10f).roundToInt() / 10f
    }

    fun computeAverageTokensPerSec(tokensGenerated: Int, elapsedMs: Long): Float {
        if (tokensGenerated <= 0 || elapsedMs <= 0L) return 0f
        val sec = (elapsedMs.toFloat() / 1000f).coerceAtLeast(0.05f)
        val rawRate = tokensGenerated.toFloat() / sec
        return (rawRate * 10f).roundToInt() / 10f
    }

    fun computeMemoryPressureRatio(availBytes: Long, totalBytes: Long): Float {
        if (totalBytes <= 0L) return 0f
        val clampedAvail = availBytes.coerceIn(0L, totalBytes)
        val usedRatio = (totalBytes - clampedAvail).toDouble() / totalBytes.toDouble()
        return usedRatio.toFloat().coerceIn(0f, 1f)
    }
}

object MemoryMetricsSampler {
    fun capture(context: Context?): MemorySnapshot {
        val processPssMb = runCatching {
            val memInfo = Debug.MemoryInfo()
            Debug.getMemoryInfo(memInfo)
            (memInfo.totalPss / 1024).coerceAtLeast(0)
        }.getOrDefault(0)

        val nativeHeapMb = runCatching {
            (Debug.getNativeHeapAllocatedSize() / (1024L * 1024L)).toInt().coerceAtLeast(0)
        }.getOrDefault(0)

        val jvmHeapUsedMb = runCatching {
            val rt = Runtime.getRuntime()
            ((rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)).toInt().coerceAtLeast(0)
        }.getOrDefault(0)

        var availRamGb = 0.0
        var totalRamGb = 0.0
        var pressureRatio = 0f
        if (context != null) {
            runCatching {
                val info = ActivityManager.MemoryInfo()
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                if (am != null) {
                    am.getMemoryInfo(info)
                    availRamGb = ((info.availMem.toDouble() / (1024.0 * 1024.0 * 1024.0)) * 10.0).roundToInt() / 10.0
                    totalRamGb = ((info.totalMem.toDouble() / (1024.0 * 1024.0 * 1024.0)) * 10.0).roundToInt() / 10.0
                    pressureRatio = LocalTelemetryCalculator.computeMemoryPressureRatio(info.availMem, info.totalMem)
                }
            }
        }

        return MemorySnapshot(
            processPssMb = processPssMb,
            nativeHeapAllocatedMb = nativeHeapMb,
            jvmHeapUsedMb = jvmHeapUsedMb,
            deviceAvailRamGb = availRamGb,
            deviceTotalRamGb = totalRamGb,
            memoryPressureRatio = pressureRatio
        )
    }
}

object LocalModelCatalog {
    val models: List<LocalGgufModelSpec> = listOf(
        LocalGgufModelSpec(
            id = "qwen25_coder_1_5b_q4km",
            displayName = "Qwen2.5-Coder 1.5B",
            fileName = "qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/resolve/main/qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",
            repoId = "Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF",
            quantization = "Q4_K_M",
            parameterLabel = "1.5B",
            estimatedSizeBytes = 986L * 1024L * 1024L,
            estimatedSizeLabel = "986 MB",
            minRamGb = 3.5,
            category = LocalModelCategory.CODING,
            description = "Best balance of speed and Kotlin/web coding accuracy on Android devices.",
            isRecommended = true,
            format = LocalModelFormat.GGUF,
            supportedBackends = listOf(LocalAccelBackend.CPU)
        ),
        LocalGgufModelSpec(
            id = "litert_qwen3_0_6b_int4",
            displayName = "Qwen3 0.6B INT4",
            fileName = "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
            downloadUrl = "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
            repoId = "litert-community/Qwen3-0.6B",
            quantization = "INT4",
            parameterLabel = "0.6B",
            estimatedSizeBytes = 344L * 1024L * 1024L,
            estimatedSizeLabel = "328 MB",
            minRamGb = 2.0,
            category = LocalModelCategory.COMPACT,
            description = "Ultra-compact LiteRT-LM build supporting fast CPU & GPU inference on Android.",
            format = LocalModelFormat.LITERTLM,
            supportedBackends = listOf(LocalAccelBackend.CPU, LocalAccelBackend.GPU)
        ),
        LocalGgufModelSpec(
            id = "litert_qwen3_0_6b_int8",
            displayName = "Qwen3 0.6B INT8",
            fileName = "Qwen3-0.6B.litertlm",
            downloadUrl = "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B.litertlm",
            repoId = "litert-community/Qwen3-0.6B",
            quantization = "INT8",
            parameterLabel = "0.6B",
            estimatedSizeBytes = 614L * 1024L * 1024L,
            estimatedSizeLabel = "586 MB",
            minRamGb = 2.5,
            category = LocalModelCategory.CHAT,
            description = "Official LiteRT-LM Qwen3 0.6B general model with hardware GPU & CPU paths.",
            format = LocalModelFormat.LITERTLM,
            supportedBackends = listOf(LocalAccelBackend.CPU, LocalAccelBackend.GPU)
        ),
        LocalGgufModelSpec(
            id = "litert_qwen3_1_7b_int4",
            displayName = "Qwen3 1.7B INT4",
            fileName = "Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm",
            downloadUrl = "https://huggingface.co/litert-community/Qwen3-1.7B/resolve/main/Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm",
            repoId = "litert-community/Qwen3-1.7B",
            quantization = "INT4",
            parameterLabel = "1.7B",
            estimatedSizeBytes = 977L * 1024L * 1024L,
            estimatedSizeLabel = "932 MB",
            minRamGb = 3.5,
            category = LocalModelCategory.REASONING,
            description = "LiteRT-LM Qwen3 1.7B reasoning & instruction model with GPU acceleration.",
            format = LocalModelFormat.LITERTLM,
            supportedBackends = listOf(LocalAccelBackend.CPU, LocalAccelBackend.GPU)
        ),
        LocalGgufModelSpec(
            id = "litert_gemma4_e2b_it",
            displayName = "Gemma 4 E2B IT",
            fileName = "gemma-4-E2B-it.litertlm",
            downloadUrl = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm",
            repoId = "litert-community/gemma-4-E2B-it-litert-lm",
            quantization = "INT4 Mix",
            parameterLabel = "E2B",
            estimatedSizeBytes = 2770L * 1024L * 1024L,
            estimatedSizeLabel = "2.58 GB",
            minRamGb = 6.0,
            category = LocalModelCategory.CHAT,
            description = "Google Gemma 4 E2B Instruct LiteRT-LM model optimized for CPU & OpenCL GPU.",
            format = LocalModelFormat.LITERTLM,
            supportedBackends = listOf(LocalAccelBackend.CPU, LocalAccelBackend.GPU)
        ),
        LocalGgufModelSpec(
            id = "qwen25_coder_0_5b_q4km",
            displayName = "Qwen2.5-Coder 0.5B",
            fileName = "qwen2.5-coder-0.5b-instruct-q4_k_m.gguf",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF/resolve/main/qwen2.5-coder-0.5b-instruct-q4_k_m.gguf",
            repoId = "Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF",
            quantization = "Q4_K_M",
            parameterLabel = "0.5B",
            estimatedSizeBytes = 398L * 1024L * 1024L,
            estimatedSizeLabel = "398 MB",
            minRamGb = 2.0,
            category = LocalModelCategory.CODING,
            description = "Ultra-lightweight coding model for quick completions on entry-level phones.",
            format = LocalModelFormat.GGUF
        ),
        LocalGgufModelSpec(
            id = "llama32_1b_q4km",
            displayName = "Llama 3.2 1B Instruct",
            fileName = "Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            downloadUrl = "https://huggingface.co/bartowski/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            repoId = "bartowski/Llama-3.2-1B-Instruct-GGUF",
            quantization = "Q4_K_M",
            parameterLabel = "1B",
            estimatedSizeBytes = 808L * 1024L * 1024L,
            estimatedSizeLabel = "808 MB",
            minRamGb = 3.0,
            category = LocalModelCategory.CHAT,
            description = "Fast general-purpose assistant for brainstorming, docs, and Q&A offline.",
            format = LocalModelFormat.GGUF
        ),
        LocalGgufModelSpec(
            id = "deepseek_r1_qwen_1_5b_q4km",
            displayName = "DeepSeek-R1 Distill 1.5B",
            fileName = "DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf",
            downloadUrl = "https://huggingface.co/bartowski/DeepSeek-R1-Distill-Qwen-1.5B-GGUF/resolve/main/DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf",
            repoId = "bartowski/DeepSeek-R1-Distill-Qwen-1.5B-GGUF",
            quantization = "Q4_K_M",
            parameterLabel = "1.5B",
            estimatedSizeBytes = 1117L * 1024L * 1024L,
            estimatedSizeLabel = "1.1 GB",
            minRamGb = 4.0,
            category = LocalModelCategory.REASONING,
            description = "Compact step-by-step reasoning model distilled from DeepSeek-R1.",
            format = LocalModelFormat.GGUF
        ),
        LocalGgufModelSpec(
            id = "llama32_3b_q4km",
            displayName = "Llama 3.2 3B Instruct",
            fileName = "Llama-3.2-3B-Instruct-Q4_K_M.gguf",
            downloadUrl = "https://huggingface.co/bartowski/Llama-3.2-3B-Instruct-GGUF/resolve/main/Llama-3.2-3B-Instruct-Q4_K_M.gguf",
            repoId = "bartowski/Llama-3.2-3B-Instruct-GGUF",
            quantization = "Q4_K_M",
            parameterLabel = "3B",
            estimatedSizeBytes = 2020L * 1024L * 1024L,
            estimatedSizeLabel = "2.0 GB",
            minRamGb = 6.0,
            category = LocalModelCategory.CHAT,
            description = "Higher quality chat and instruction following for phones with 6GB+ RAM.",
            format = LocalModelFormat.GGUF
        ),
        LocalGgufModelSpec(
            id = "phi35_mini_q4km",
            displayName = "Phi-3.5 Mini Instruct",
            fileName = "Phi-3.5-mini-instruct-Q4_K_M.gguf",
            downloadUrl = "https://huggingface.co/bartowski/Phi-3.5-mini-instruct-GGUF/resolve/main/Phi-3.5-mini-instruct-Q4_K_M.gguf",
            repoId = "bartowski/Phi-3.5-mini-instruct-GGUF",
            quantization = "Q4_K_M",
            parameterLabel = "3.8B",
            estimatedSizeBytes = 2390L * 1024L * 1024L,
            estimatedSizeLabel = "2.4 GB",
            minRamGb = 6.5,
            category = LocalModelCategory.REASONING,
            description = "Strong coding and logic capabilities for flagship devices with ample RAM.",
            format = LocalModelFormat.GGUF
        )
    )

    fun filter(
        category: LocalModelCategory,
        formatFilter: LocalModelFormat? = null
    ): List<LocalGgufModelSpec> {
        val byCategory = when (category) {
            LocalModelCategory.ALL -> models
            LocalModelCategory.COMPACT -> models.filter { it.estimatedSizeBytes < 1024L * 1024L * 1024L }
            else -> models.filter { it.category == category }
        }
        return if (formatFilter == null) byCategory else byCategory.filter { it.format == formatFilter }
    }

    private val QUANT_REGEX = Regex(
        """\b((?:I?Q\d(?:_[A-Z0-9]+){1,2})|F16|F32|BF16)\b""",
        RegexOption.IGNORE_CASE
    )

    fun parseQuantization(fileName: String): String {
        val lower = fileName.lowercase(Locale.US)
        if (lower.endsWith(".litertlm")) {
            return when {
                lower.contains("wi4") || lower.contains("int4") || lower.contains("q4") -> "INT4"
                lower.contains("wi8") || lower.contains("int8") || lower.contains("q8") -> "INT8"
                lower.contains("fp16") || lower.contains("f16") -> "FP16"
                else -> "LiteRT"
            }
        }
        val normalized = fileName.replace('-', '_').replace('.', '_')
        val token = normalized.split('_')
        val direct = QUANT_REGEX.find(fileName)?.value?.uppercase(Locale.US)
        if (direct != null) return direct
        val qIdx = token.indexOfFirst { it.matches(Regex("i?q\\d", RegexOption.IGNORE_CASE)) }
        return if (qIdx != -1) {
            token.drop(qIdx).take(3).joinToString("_").uppercase(Locale.US)
        } else {
            "GGUF"
        }
    }

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        val mb = safe.toDouble() / (1024.0 * 1024.0)
        return when {
            mb >= 1024.0 -> String.format(Locale.US, "%.2f GB", mb / 1024.0)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            safe >= 1024L -> String.format(Locale.US, "%.0f KB", safe / 1024.0)
            else -> "$safe B"
        }
    }
}

object GgufHeaderInspector {
    private val GGUF_MAGIC = byteArrayOf(0x47, 0x47, 0x55, 0x46) // "GGUF"

    fun inspect(file: File): GgufHeaderInfo {
        if (!file.exists() || !file.isFile) {
            return GgufHeaderInfo(isValid = false, summary = "File missing")
        }
        if (file.length() < 24L) {
            return GgufHeaderInfo(isValid = false, summary = "File too small for GGUF header")
        }
        return runCatching {
            val header = ByteArray(24)
            RandomAccessFile(file, "r").use { raf ->
                val read = raf.read(header)
                if (read < 24) return GgufHeaderInfo(isValid = false, summary = "Incomplete header")
            }
            inspectBytes(header)
        }.getOrElse {
            GgufHeaderInfo(isValid = false, summary = "Unreadable file")
        }
    }

    internal fun inspectBytes(header: ByteArray): GgufHeaderInfo {
        if (header.size < 24) {
            return GgufHeaderInfo(isValid = false, summary = "Header truncated")
        }
        if (!header.copyOfRange(0, 4).contentEquals(GGUF_MAGIC)) {
            return GgufHeaderInfo(isValid = false, summary = "Invalid GGUF magic")
        }
        val buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        buffer.position(4)
        val version = buffer.int
        val tensorCount = buffer.long
        val kvCount = buffer.long
        val valid = version in 1..10 && tensorCount >= 0L && kvCount >= 0L
        return if (valid) {
            GgufHeaderInfo(
                isValid = true,
                version = version,
                tensorCount = tensorCount,
                metadataKvCount = kvCount,
                summary = "GGUF v$version · $tensorCount tensors"
            )
        } else {
            GgufHeaderInfo(
                isValid = false,
                version = version,
                summary = "Unsupported GGUF v$version"
            )
        }
    }
}

object LitertlmHeaderInspector {
    private val LITERTLM_MAGIC = "LITERTLM".toByteArray(Charsets.US_ASCII)
    private val ZIP_MAGIC = byteArrayOf(0x50, 0x4B, 0x03, 0x04) // "PK\x03\x04"

    fun inspect(file: File): GgufHeaderInfo {
        if (!file.exists() || !file.isFile) {
            return GgufHeaderInfo(isValid = false, summary = "File missing")
        }
        if (file.length() < 16L) {
            return GgufHeaderInfo(isValid = false, summary = "File too small for LiteRT-LM container")
        }
        return runCatching {
            val header = ByteArray(16)
            RandomAccessFile(file, "r").use { raf ->
                val read = raf.read(header)
                if (read < 16) return GgufHeaderInfo(isValid = false, summary = "Incomplete header")
            }
            inspectBytes(header)
        }.getOrElse {
            GgufHeaderInfo(isValid = false, summary = "Unreadable LiteRT-LM file")
        }
    }

    internal fun inspectBytes(header: ByteArray): GgufHeaderInfo {
        if (header.size < 8) {
            return GgufHeaderInfo(isValid = false, summary = "LiteRT-LM header truncated")
        }
        if (header.copyOfRange(0, 8).contentEquals(LITERTLM_MAGIC)) {
            return GgufHeaderInfo(
                isValid = true,
                version = 1,
                summary = "LiteRT-LM container"
            )
        }
        if (header.copyOfRange(0, 4).contentEquals(ZIP_MAGIC)) {
            return GgufHeaderInfo(
                isValid = true,
                version = 1,
                summary = "LiteRT-LM bundle"
            )
        }
        val asciiPrefix = header.decodeToString(0, minOf(12, header.size)).trimStart().lowercase(Locale.US)
        if (asciiPrefix.startsWith("<!do") || asciiPrefix.startsWith("<htm") || asciiPrefix.startsWith("{")) {
            return GgufHeaderInfo(isValid = false, summary = "Downloaded HTML/JSON instead of model binary")
        }
        return GgufHeaderInfo(isValid = false, summary = "Invalid LiteRT-LM header")
    }
}

object LocalModelInspector {
    fun inspect(file: File): GgufHeaderInfo = when (LocalModelFormat.fromFileName(file.name)) {
        LocalModelFormat.LITERTLM -> LitertlmHeaderInspector.inspect(file)
        LocalModelFormat.GGUF -> GgufHeaderInspector.inspect(file)
    }
}

data class LocalModelInfo(
    val file: File,
    val name: String,
    val sizeBytes: Long,
    val formattedSize: String,
    val isLoaded: Boolean,
    val quantization: String = LocalModelCatalog.parseQuantization(name),
    val headerInfo: GgufHeaderInfo = GgufHeaderInfo(isValid = true, summary = "GGUF"),
    val format: LocalModelFormat = LocalModelFormat.fromFileName(name)
)

data class MemoryStatus(
    val totalMemBytes: Long,
    val availMemBytes: Long,
    val availMemGb: Double,
    val isLowMemory: Boolean,
    val thresholdWarning: Boolean
)

data class DownloadProgress(
    val isDownloading: Boolean = false,
    val progressFraction: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedText: String = "",
    val etaText: String = "",
    val elapsedMs: Long = 0L,
    val isBackgroundServiceActive: Boolean = false,
    val isResumed: Boolean = false,
    val statusLabel: String = "",
    val error: String? = null,
    val activeModelId: String? = null,
    val activeFileName: String? = null,
    val activeUrl: String? = null
)

sealed interface ModelDownloadEvent {
    data class Completed(
        val file: File,
        val modelId: String?,
        val fromBackgroundService: Boolean
    ) : ModelDownloadEvent

    data class Failed(
        val fileName: String,
        val message: String
    ) : ModelDownloadEvent

    data class Cancelled(
        val fileName: String?
    ) : ModelDownloadEvent
}

object DownloadSpeedCalculator {
    fun formatSpeed(bytesPerSec: Double): String {
        if (!bytesPerSec.isFinite() || bytesPerSec <= 0.0) return ""
        val kbPerSec = bytesPerSec / 1024.0
        return if (kbPerSec >= 1024.0) {
            String.format(Locale.US, "%.1f MB/s", kbPerSec / 1024.0)
        } else {
            String.format(Locale.US, "%.0f KB/s", kbPerSec.coerceAtLeast(1.0))
        }
    }

    fun formatEta(remainingBytes: Long, bytesPerSec: Double): String {
        if (remainingBytes <= 0L || !bytesPerSec.isFinite() || bytesPerSec <= 1.0) return ""
        val seconds = (remainingBytes.toDouble() / bytesPerSec).toLong().coerceAtLeast(0L)
        return when {
            seconds < 1L -> "< 1s left"
            seconds < 60L -> "${seconds}s left"
            seconds < 3600L -> {
                val mins = seconds / 60L
                val secs = seconds % 60L
                if (secs > 0L) "${mins}m ${secs}s left" else "${mins}m left"
            }
            else -> {
                val hrs = seconds / 3600L
                val mins = (seconds % 3600L) / 60L
                "${hrs}h ${mins}m left"
            }
        }
    }

    fun smoothRate(previousBytesPerSec: Double, instantBytesPerSec: Double): Double {
        if (!instantBytesPerSec.isFinite() || instantBytesPerSec <= 0.0) return previousBytesPerSec
        return if (previousBytesPerSec <= 0.0) {
            instantBytesPerSec
        } else {
            previousBytesPerSec * 0.65 + instantBytesPerSec * 0.35
        }
    }
}

object LocalAiConstants {
    const val RECOMMENDED_MODEL_NAME = "qwen2.5-coder-1.5b-instruct-q4_k_m.gguf"
    const val RECOMMENDED_MODEL_DISPLAY_NAME = "Qwen2.5-Coder-1.5B-Instruct (Q4_K_M)"
    const val RECOMMENDED_MODEL_URL =
        "https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/resolve/main/qwen2.5-coder-1.5b-instruct-q4_k_m.gguf"
    const val RECOMMENDED_MODEL_ESTIMATED_SIZE = "986 MB"
    const val DEFAULT_CONTEXT_SIZE = 4096
    /** Upper bound for the on-device context window (16k tokens). */
    const val MAX_CONTEXT_SIZE = 16384
    /** Context sizes offered in the UI. */
    val CONTEXT_SIZE_OPTIONS = listOf(2048, 4096, 8192, 12288, 16384)
}

object LocalLlamaManager {
    private const val TAG = "LocalLlamaManager"

    private val mutex = Mutex()
    private val modelLock = Any()

    // llama-android (.gguf) state
    private var activeGgufModel: LlamaModel? = null

    // LiteRT-LM (.litertlm) single-owner executor & state
    private val litertExecutor = Executors.newSingleThreadExecutor()
    private val litertDispatcher = litertExecutor.asCoroutineDispatcher()
    private val litertCleanupScope = CoroutineScope(SupervisorJob() + litertDispatcher)
    private var activeLitertEngine: Engine? = null
    private var activeLitertConversation: Conversation? = null
    private var activeLitertConversationSystem: String? = null
    private var activeLitertConversationTemp: Float? = null
    private var activeLitertConversationTopP: Float? = null
    @Volatile
    private var litertStreamingCancelled = false

    private var activeModelPath: String? = null
    private var activeModelFormat: LocalModelFormat? = null
    private var activeContextSize: Int = LocalAiConstants.DEFAULT_CONTEXT_SIZE
    private var activeThreads: Int = minOf(4, Runtime.getRuntime().availableProcessors().coerceAtLeast(1))
    private var activeTemperature: Float = 0.7f
    private var activeTopP: Float = 0.95f
    private var activeBackend: LocalAccelBackend = LocalAccelBackend.CPU
    private var activeCacheDir: String? = null
    @Volatile
    private var appContext: Context? = null

    private val telemetryScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val telemetryLock = Any()
    private val rollingSamples = ArrayDeque<TokenSample>()
    private var baselineMemoryMb: Int = 0

    private val _isLoadedState = MutableStateFlow(false)
    val isLoadedState: StateFlow<Boolean> = _isLoadedState.asStateFlow()

    private val _loadedModelName = MutableStateFlow<String?>(null)
    val loadedModelName: StateFlow<String?> = _loadedModelName.asStateFlow()

    private val _loadedModelPath = MutableStateFlow<String?>(null)
    val loadedModelPath: StateFlow<String?> = _loadedModelPath.asStateFlow()

    private val _loadedModelFormat = MutableStateFlow<LocalModelFormat?>(null)
    val loadedModelFormat: StateFlow<LocalModelFormat?> = _loadedModelFormat.asStateFlow()

    private val _loadedBackendLabel = MutableStateFlow<String?>(null)
    val loadedBackendLabel: StateFlow<String?> = _loadedBackendLabel.asStateFlow()

    private val _isLoadingModel = MutableStateFlow(false)
    val isLoadingModel: StateFlow<Boolean> = _isLoadingModel.asStateFlow()

    private val _lastTokensPerSec = MutableStateFlow<Float?>(null)
    val lastTokensPerSec: StateFlow<Float?> = _lastTokensPerSec.asStateFlow()

    private val _inferenceTelemetry = MutableStateFlow(LocalInferenceTelemetry())
    val inferenceTelemetry: StateFlow<LocalInferenceTelemetry> = _inferenceTelemetry.asStateFlow()

    private val _deviceProfile = MutableStateFlow<DeviceCapabilityProfile?>(null)
    val deviceProfile: StateFlow<DeviceCapabilityProfile?> = _deviceProfile.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _downloadState = MutableStateFlow<DownloadProgress?>(null)
    val downloadState: StateFlow<DownloadProgress?> = _downloadState.asStateFlow()

    private val _downloadEvents = MutableSharedFlow<ModelDownloadEvent>(extraBufferCapacity = 16)
    val downloadEvents: SharedFlow<ModelDownloadEvent> = _downloadEvents.asSharedFlow()

    private var currentDownloadJob: Job? = null
    @Volatile
    private var activeDownloadCall: Call? = null
    private var activeInferenceJob: Job? = null

    fun bindContext(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
    }

    fun refreshTelemetrySnapshot(context: Context? = null): LocalInferenceTelemetry {
        context?.let(::bindContext)
        val snap = MemoryMetricsSampler.capture(appContext)
        val prev = _inferenceTelemetry.value
        val base = if (baselineMemoryMb > 0) baselineMemoryMb else snap.processPssMb
        val peak = maxOf(prev.peakProcessPssMb, snap.processPssMb)
        val updated = prev.copy(
            modelName = _loadedModelName.value ?: prev.modelName,
            format = _loadedModelFormat.value ?: prev.format,
            backendLabel = _loadedBackendLabel.value ?: prev.backendLabel,
            processPssMb = snap.processPssMb,
            nativeHeapAllocatedMb = snap.nativeHeapAllocatedMb,
            jvmHeapUsedMb = snap.jvmHeapUsedMb,
            baselineProcessPssMb = base,
            peakProcessPssMb = peak,
            inferenceDeltaMb = (snap.processPssMb - base).coerceAtLeast(0),
            deviceAvailRamGb = snap.deviceAvailRamGb,
            deviceTotalRamGb = snap.deviceTotalRamGb,
            memoryPressureRatio = snap.memoryPressureRatio,
            updatedAtMs = System.currentTimeMillis()
        )
        _inferenceTelemetry.value = updated
        return updated
    }

    fun getModelsDir(context: Context): File {
        bindContext(context)
        val dir = File(context.filesDir, "models")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun getStorageStatus(context: Context): LocalStorageStatus {
        bindContext(context)
        val dir = getModelsDir(context)
        val modelFiles = dir.listFiles { file ->
            file.isFile && LocalModelFormat.isSupportedFileName(file.name)
        }?.toList().orEmpty()
        val totalModelBytes = modelFiles.sumOf { it.length() }
        val freeBytes = runCatching {
            val stat = StatFs(dir.absolutePath)
            stat.availableBytes
        }.getOrDefault(0L)
        return LocalStorageStatus(
            modelsTotalBytes = totalModelBytes,
            freeDeviceBytes = freeBytes,
            modelCount = modelFiles.size
        )
    }

    fun getPartialDownloadBytes(context: Context, fileName: String): Long {
        bindContext(context)
        val tempFile = File(getModelsDir(context), "$fileName.tmp")
        return if (tempFile.exists() && tempFile.isFile) tempFile.length() else 0L
    }

    fun getMemoryStatus(context: Context): MemoryStatus {
        bindContext(context)
        val memoryInfo = ActivityManager.MemoryInfo()
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        activityManager.getMemoryInfo(memoryInfo)
        val availBytes = memoryInfo.availMem
        val totalBytes = memoryInfo.totalMem
        val availGb = availBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
        refreshTelemetrySnapshot(context)
        return MemoryStatus(
            totalMemBytes = totalBytes,
            availMemBytes = availBytes,
            availMemGb = (availGb * 10.0).roundToInt() / 10.0,
            isLowMemory = memoryInfo.lowMemory,
            thresholdWarning = availGb < 4.0
        )
    }

    fun getDeviceCapabilityProfile(context: Context): DeviceCapabilityProfile {
        bindContext(context)
        val mem = getMemoryStatus(context)
        val storage = getStorageStatus(context)
        val totalRamGb = ((mem.totalMemBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)) * 10.0).roundToInt() / 10.0
        val abis = runCatching { Build.SUPPORTED_ABIS?.toList().orEmpty() }.getOrDefault(emptyList())
        val primaryAbi = abis.firstOrNull().orEmpty().ifBlank { "arm64-v8a" }
        val supports64Bit = abis.any { it.contains("64") } || abis.isEmpty()
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val hasOpenCl = supports64Bit && listOf(
            "/vendor/lib64/libOpenCL.so",
            "/system/vendor/lib64/libOpenCL.so",
            "/system/lib64/libOpenCL.so",
            "/vendor/lib64/egl/libGLES_mali.so",
            "/vendor/lib64/libOpenCL_adreno.so"
        ).any { path -> runCatching { File(path).exists() }.getOrDefault(false) }

        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val deviceLabel = listOf(manufacturer, model)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")
            .ifBlank { "Android Device" }

        return DeviceCapabilityProfile(
            deviceLabel = deviceLabel,
            primaryAbi = primaryAbi,
            supports64Bit = supports64Bit,
            cpuCores = cores,
            totalRamGb = totalRamGb,
            availRamGb = mem.availMemGb,
            freeStorageBytes = storage.freeDeviceBytes,
            hasOpenClGpu = hasOpenCl,
            tier = DeviceModelAdvisor.classifyTier(totalRamGb)
        ).also {
            _deviceProfile.value = it
        }
    }

    fun listModels(context: Context): List<LocalModelInfo> {
        bindContext(context)
        val dir = getModelsDir(context)
        val files = dir.listFiles { file ->
            file.isFile && LocalModelFormat.isSupportedFileName(file.name)
        }?.toList().orEmpty()

        val currentPath = activeModelPath
        return files.map { file ->
            val format = LocalModelFormat.fromFileName(file.name)
            LocalModelInfo(
                file = file,
                name = file.name,
                sizeBytes = file.length(),
                formattedSize = LocalModelCatalog.formatBytes(file.length()),
                isLoaded = currentPath != null && File(currentPath).absolutePath == file.absolutePath && _isLoadedState.value,
                quantization = LocalModelCatalog.parseQuantization(file.name),
                headerInfo = LocalModelInspector.inspect(file),
                format = format
            )
        }.sortedByDescending { it.sizeBytes }
    }

    suspend fun copyUriToAppStorage(context: Context, uri: Uri): Result<File> = withContext(Dispatchers.IO) {
        try {
            var fileName = "imported_model_${System.currentTimeMillis()}"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) {
                    val displayName = cursor.getString(nameIndex)
                    if (!displayName.isNullOrBlank()) {
                        fileName = displayName.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    }
                }
            }

            val modelsDir = getModelsDir(context)
            val tempImport = File(modelsDir, "import_${System.currentTimeMillis()}.tmp")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempImport).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            } ?: return@withContext Result.failure(IOException("Could not open input stream for selected model."))

            val finalName = if (LocalModelFormat.isSupportedFileName(fileName)) {
                fileName
            } else {
                val detectedExt = if (LitertlmHeaderInspector.inspect(tempImport).isValid) ".litertlm" else ".gguf"
                "$fileName$detectedExt"
            }

            val targetFile = File(modelsDir, finalName)
            val inspection = if (LocalModelFormat.fromFileName(finalName) == LocalModelFormat.LITERTLM) {
                LitertlmHeaderInspector.inspect(tempImport)
            } else {
                GgufHeaderInspector.inspect(tempImport)
            }
            if (!inspection.isValid) {
                tempImport.delete()
                return@withContext Result.failure(
                    IOException("Unsupported or corrupt model file (${inspection.summary}). Pick a valid .gguf or .litertlm model.")
                )
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempImport.renameTo(targetFile)) {
                tempImport.copyTo(targetFile, overwrite = true)
                tempImport.delete()
            }

            Result.success(targetFile)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to import model from URI: $uri", e)
            Result.failure(e)
        }
    }

    suspend fun downloadRecommendedModel(
        context: Context,
        isBackgroundService: Boolean = false
    ): Result<File> {
        val recommended = LocalModelCatalog.models.firstOrNull { it.isRecommended }
            ?: LocalModelCatalog.models.first()
        return downloadCatalogModel(context, recommended, isBackgroundService = isBackgroundService)
    }

    suspend fun downloadCatalogModel(
        context: Context,
        spec: LocalGgufModelSpec,
        isBackgroundService: Boolean = false
    ): Result<File> =
        downloadFromUrl(
            context = context,
            url = spec.downloadUrl,
            fileName = spec.fileName,
            modelId = spec.id,
            minValidBytes = (spec.estimatedSizeBytes * 0.6).toLong().coerceAtLeast(10L * 1024L * 1024L),
            isBackgroundService = isBackgroundService
        )

    internal fun normalizeDirectModelUrl(rawUrl: String): String {
        val cleaned = rawUrl.trim().trim('"', '\'', '<', '>')
        if (cleaned.isEmpty()) return ""
        // Convert Hugging Face /blob/<branch>/... browser links into /resolve/<branch>/... direct file links
        val hfBlobRegex = Regex(
            """^(https?://huggingface\.co/[^/]+/[^/]+)/blob/([^/]+/.+)$""",
            RegexOption.IGNORE_CASE
        )
        hfBlobRegex.find(cleaned)?.let { match ->
            return "${match.groupValues[1]}/resolve/${match.groupValues[2]}"
        }
        // Convert GitHub /blob/<branch>/... browser links into raw.githubusercontent.com direct links
        val ghBlobRegex = Regex(
            """^https?://github\.com/([^/]+/[^/]+)/blob/([^/]+/.+)$""",
            RegexOption.IGNORE_CASE
        )
        ghBlobRegex.find(cleaned)?.let { match ->
            return "https://raw.githubusercontent.com/${match.groupValues[1]}/${match.groupValues[2]}"
        }
        return cleaned
    }

    internal fun normalizeModelFileName(fileName: String, urlHint: String = ""): String {
        val raw = fileName.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_")
        if (LocalModelFormat.isSupportedFileName(raw)) return raw
        val hintLower = urlHint.substringBefore('?').lowercase(Locale.US)
        val ext = if (hintLower.endsWith(".litertlm")) ".litertlm" else ".gguf"
        val base = raw.ifBlank { "custom_model_${System.currentTimeMillis()}" }
        return "$base$ext"
    }

    suspend fun verifyModelDownloadUrl(
        rawUrl: String,
        fileNameHint: String = ""
    ): VerifiedModelLink = withContext(Dispatchers.IO) {
        val normalizedUrl = normalizeDirectModelUrl(rawUrl)
        if (!normalizedUrl.startsWith("https://", ignoreCase = true) &&
            !normalizedUrl.startsWith("http://", ignoreCase = true)
        ) {
            return@withContext VerifiedModelLink(
                isReachable = false,
                normalizedUrl = normalizedUrl,
                message = "Enter a valid https:// or http:// direct model link."
            )
        }

        val suggestedName = normalizeModelFileName(
            fileName = fileNameHint.ifBlank {
                normalizedUrl.substringBefore('?').substringAfterLast('/')
            },
            urlHint = normalizedUrl
        )
        val expectedFormat = LocalModelFormat.fromFileName(suggestedName)

        return@withContext try {
            val request = Request.Builder()
                .url(normalizedUrl)
                .addHeader("User-Agent", "AiApkBuild-Android/1.0")
                .addHeader("Range", "bytes=0-23")
                .get()
                .build()

            AiHttpClient.instance.newCall(request).execute().use { response ->
                val resolvedUrl = response.request.url.toString()
                val status = response.code
                if (!response.isSuccessful && status != 206) {
                    val hint = when (status) {
                        401, 403 -> "Authentication required or gated Hugging Face model (HTTP $status)."
                        404 -> "File not found at link (HTTP 404). Verify repository & filename."
                        else -> "Server returned HTTP $status ${response.message}."
                    }
                    return@withContext VerifiedModelLink(
                        isReachable = false,
                        normalizedUrl = normalizedUrl,
                        resolvedUrl = resolvedUrl,
                        suggestedFileName = suggestedName,
                        format = expectedFormat,
                        httpStatus = status,
                        message = hint
                    )
                }

                val contentType = response.header("Content-Type").orEmpty().lowercase(Locale.US)
                if (contentType.contains("text/html") || contentType.contains("application/xhtml")) {
                    return@withContext VerifiedModelLink(
                        isReachable = false,
                        normalizedUrl = normalizedUrl,
                        resolvedUrl = resolvedUrl,
                        suggestedFileName = suggestedName,
                        format = expectedFormat,
                        httpStatus = status,
                        message = "Link returned an HTML web page instead of a model binary. Use the direct /resolve/main/ download link."
                    )
                }

                val contentRange = response.header("Content-Range").orEmpty()
                val rangeTotalBytes = contentRange.substringAfterLast('/', "").toLongOrNull() ?: -1L
                val bodyLen = response.body?.contentLength() ?: -1L
                val totalBytes = when {
                    rangeTotalBytes > 0L -> rangeTotalBytes
                    status != 206 && bodyLen > 0L -> bodyLen
                    else -> -1L
                }
                val supportsResume = status == 206 ||
                    response.header("Accept-Ranges").orEmpty().contains("bytes", ignoreCase = true)

                val probeBytes = ByteArray(24)
                var readCount = 0
                val stream = response.body?.byteStream()
                if (stream != null) {
                    while (readCount < probeBytes.size) {
                        val n = stream.read(probeBytes, readCount, probeBytes.size - readCount)
                        if (n <= 0) break
                        readCount += n
                    }
                }
                val sliced = probeBytes.copyOf(readCount)
                val inspection = when (expectedFormat) {
                    LocalModelFormat.LITERTLM -> LitertlmHeaderInspector.inspectBytes(sliced)
                    LocalModelFormat.GGUF -> GgufHeaderInspector.inspectBytes(sliced)
                }
                // Cross-check opposite format if extension omitted or ambiguous
                val altInspection = if (!inspection.isValid && sliced.size >= 8) {
                    when (expectedFormat) {
                        LocalModelFormat.LITERTLM -> GgufHeaderInspector.inspectBytes(sliced)
                        LocalModelFormat.GGUF -> LitertlmHeaderInspector.inspectBytes(sliced)
                    }
                } else {
                    null
                }
                val detectedFormat = if (!inspection.isValid && altInspection?.isValid == true) {
                    if (expectedFormat == LocalModelFormat.GGUF) LocalModelFormat.LITERTLM else LocalModelFormat.GGUF
                } else {
                    expectedFormat
                }
                val finalInspection = if (altInspection?.isValid == true && !inspection.isValid) altInspection else inspection
                val finalName = if (detectedFormat != expectedFormat && fileNameHint.isBlank()) {
                    suggestedName.substringBeforeLast('.') + detectedFormat.extension
                } else {
                    suggestedName
                }

                val sizeText = if (totalBytes > 0L) LocalModelCatalog.formatBytes(totalBytes) else "Unknown size"
                val headerOk = sliced.isEmpty() || finalInspection.isValid
                VerifiedModelLink(
                    isReachable = headerOk,
                    normalizedUrl = normalizedUrl,
                    resolvedUrl = resolvedUrl,
                    suggestedFileName = finalName,
                    format = detectedFormat,
                    contentLengthBytes = totalBytes,
                    formattedSize = sizeText,
                    supportsResume = supportsResume,
                    isValidModelHeader = finalInspection.isValid,
                    headerSummary = finalInspection.summary,
                    httpStatus = status,
                    message = if (headerOk) {
                        buildString {
                            append("Verified ${detectedFormat.label}")
                            if (totalBytes > 0L) append(" · $sizeText")
                            if (finalInspection.isValid) append(" · ${finalInspection.summary}")
                            if (supportsResume) append(" · Resumable")
                        }
                    } else {
                        "Link reachable (HTTP $status), but header check failed: ${finalInspection.summary}"
                    }
                )
            }
        } catch (e: Exception) {
            VerifiedModelLink(
                isReachable = false,
                normalizedUrl = normalizedUrl,
                suggestedFileName = suggestedName,
                format = expectedFormat,
                message = "Connection error: ${e.localizedMessage ?: "Unable to reach URL"}"
            )
        }
    }

    suspend fun downloadFromUrl(
        context: Context,
        url: String,
        fileName: String,
        modelId: String? = null,
        minValidBytes: Long = 1024L * 1024L,
        isBackgroundService: Boolean = false
    ): Result<File> = withContext(Dispatchers.IO) {
        val trimmedUrl = normalizeDirectModelUrl(url)
        if (!trimmedUrl.startsWith("https://", ignoreCase = true) &&
            !trimmedUrl.startsWith("http://", ignoreCase = true)
        ) {
            return@withContext Result.failure(IllegalArgumentException("Model URL must start with https:// or http://"))
        }
        val cleanName = normalizeModelFileName(fileName, trimmedUrl)
        val expectedFormat = LocalModelFormat.fromFileName(cleanName)

        val targetFile = File(getModelsDir(context), cleanName)
        val tempFile = File(getModelsDir(context), "$cleanName.tmp")

        val existingInspection = if (targetFile.exists()) {
            when (expectedFormat) {
                LocalModelFormat.LITERTLM -> LitertlmHeaderInspector.inspect(targetFile)
                LocalModelFormat.GGUF -> GgufHeaderInspector.inspect(targetFile)
            }
        } else {
            GgufHeaderInfo(isValid = false, summary = "")
        }

        if (targetFile.exists() && targetFile.length() >= minValidBytes && existingInspection.isValid) {
            _downloadEvents.tryEmit(
                ModelDownloadEvent.Completed(
                    file = targetFile,
                    modelId = modelId,
                    fromBackgroundService = isBackgroundService
                )
            )
            return@withContext Result.success(targetFile)
        }

        val existingBytes = if (tempFile.exists()) tempFile.length() else 0L
        val downloadStartMs = System.currentTimeMillis()
        currentDownloadJob = currentCoroutineContext()[Job]
        _downloadState.value = DownloadProgress(
            isDownloading = true,
            progressFraction = 0f,
            downloadedBytes = existingBytes,
            totalBytes = 0L,
            speedText = "",
            etaText = "",
            elapsedMs = 0L,
            isBackgroundServiceActive = isBackgroundService,
            isResumed = existingBytes > 0L,
            statusLabel = if (existingBytes > 0L) "Resuming download..." else "Connecting...",
            activeModelId = modelId,
            activeFileName = cleanName,
            activeUrl = trimmedUrl
        )

        try {
            val requestBuilder = Request.Builder()
                .url(trimmedUrl)
                .addHeader("User-Agent", "AiApkBuild-Android/1.0")
            if (existingBytes > 0L) {
                requestBuilder.addHeader("Range", "bytes=$existingBytes-")
            }

            val call = AiHttpClient.downloadInstance.newCall(requestBuilder.build())
            activeDownloadCall = call

            executeCancellableCall<Result<File>?>(call) { response, ctx ->
                val contentType = response.header("Content-Type").orEmpty().lowercase(Locale.US)
                if (response.isSuccessful && (contentType.contains("text/html") || contentType.contains("application/xhtml"))) {
                    val errorMsg = "URL returned an HTML page instead of a binary model file. Copy the direct /resolve/main/ download link."
                    _downloadState.value = DownloadProgress(
                        isBackgroundServiceActive = isBackgroundService,
                        statusLabel = "Invalid link target",
                        error = errorMsg,
                        activeModelId = modelId,
                        activeFileName = cleanName,
                        activeUrl = trimmedUrl
                    )
                    _downloadEvents.tryEmit(ModelDownloadEvent.Failed(cleanName, errorMsg))
                    return@executeCancellableCall Result.failure<File>(IOException(errorMsg))
                }
                if (response.code == 416 && tempFile.exists() && tempFile.length() > 0L) {
                    // Range already complete; finalize below
                    null
                } else if (!response.isSuccessful) {
                    val errorMsg = "Download failed: HTTP ${response.code} ${response.message}"
                    _downloadState.value = DownloadProgress(
                        isBackgroundServiceActive = isBackgroundService,
                        statusLabel = "HTTP ${response.code}",
                        error = errorMsg,
                        activeModelId = modelId,
                        activeFileName = cleanName,
                        activeUrl = trimmedUrl
                    )
                    _downloadEvents.tryEmit(ModelDownloadEvent.Failed(cleanName, errorMsg))
                    return@executeCancellableCall Result.failure<File>(IOException(errorMsg))
                } else {
                    val body = response.body ?: throw IOException("Empty download response body.")
                    val isResumed = response.code == 206 && existingBytes > 0L
                    val contentLength = body.contentLength()
                    val totalBytes = when {
                        isResumed && contentLength > 0L -> existingBytes + contentLength
                        contentLength > 0L -> contentLength
                        else -> -1L
                    }
                    var downloadedBytes = if (isResumed) existingBytes else 0L
                    val initialFraction = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
                    _downloadState.value = DownloadProgress(
                        isDownloading = true,
                        progressFraction = initialFraction,
                        downloadedBytes = downloadedBytes,
                        totalBytes = totalBytes,
                        speedText = if (isResumed) "Resuming" else "Starting",
                        etaText = "",
                        elapsedMs = System.currentTimeMillis() - downloadStartMs,
                        isBackgroundServiceActive = isBackgroundService,
                        isResumed = isResumed,
                        statusLabel = if (isBackgroundService) "Background service downloading..." else "Downloading...",
                        activeModelId = modelId,
                        activeFileName = cleanName,
                        activeUrl = trimmedUrl
                    )

                    var lastUpdateMillis = System.currentTimeMillis()
                    var bytesSinceLastUpdate = 0L
                    var smoothedBytesPerSec = 0.0

                    FileOutputStream(tempFile, isResumed).use { output ->
                        body.byteStream().use { input ->
                            val buffer = ByteArray(64 * 1024)
                            var read: Int
                            while (input.read(buffer).also { read = it } != -1) {
                                ctx.ensureActive()
                                output.write(buffer, 0, read)
                                downloadedBytes += read
                                bytesSinceLastUpdate += read

                                val now = System.currentTimeMillis()
                                val elapsed = now - lastUpdateMillis
                                if (elapsed >= 250L) {
                                    val instantBps = (bytesSinceLastUpdate.toDouble() * 1000.0) / elapsed.coerceAtLeast(1L)
                                    smoothedBytesPerSec = DownloadSpeedCalculator.smoothRate(smoothedBytesPerSec, instantBps)
                                    val speedText = DownloadSpeedCalculator.formatSpeed(smoothedBytesPerSec)
                                    val etaText = if (totalBytes > 0L) {
                                        DownloadSpeedCalculator.formatEta((totalBytes - downloadedBytes).coerceAtLeast(0L), smoothedBytesPerSec)
                                    } else {
                                        ""
                                    }
                                    val progress = if (totalBytes > 0L) downloadedBytes.toFloat() / totalBytes else 0f
                                    _downloadState.value = DownloadProgress(
                                        isDownloading = true,
                                        progressFraction = progress.coerceIn(0f, 1f),
                                        downloadedBytes = downloadedBytes,
                                        totalBytes = totalBytes,
                                        speedText = speedText,
                                        etaText = etaText,
                                        elapsedMs = now - downloadStartMs,
                                        isBackgroundServiceActive = isBackgroundService,
                                        isResumed = isResumed,
                                        statusLabel = if (isBackgroundService) "Background service downloading..." else "Downloading...",
                                        activeModelId = modelId,
                                        activeFileName = cleanName,
                                        activeUrl = trimmedUrl
                                    )
                                    lastUpdateMillis = now
                                    bytesSinceLastUpdate = 0L
                                }
                            }
                            output.flush()
                        }
                    }

                    _downloadState.value = DownloadProgress(
                        isDownloading = true,
                        progressFraction = 1f,
                        downloadedBytes = downloadedBytes,
                        totalBytes = if (totalBytes > 0L) totalBytes else downloadedBytes,
                        speedText = DownloadSpeedCalculator.formatSpeed(smoothedBytesPerSec),
                        etaText = "",
                        elapsedMs = System.currentTimeMillis() - downloadStartMs,
                        isBackgroundServiceActive = isBackgroundService,
                        isResumed = isResumed,
                        statusLabel = "Verifying ${expectedFormat.label} header...",
                        activeModelId = modelId,
                        activeFileName = cleanName,
                        activeUrl = trimmedUrl
                    )
                    null
                }
            }?.let { failureResult ->
                return@withContext failureResult
            }

            if (tempFile.exists()) {
                val header = when (expectedFormat) {
                    LocalModelFormat.LITERTLM -> LitertlmHeaderInspector.inspect(tempFile)
                    LocalModelFormat.GGUF -> GgufHeaderInspector.inspect(tempFile)
                }
                if (!header.isValid) {
                    tempFile.delete()
                    val msg = "Downloaded file failed ${expectedFormat.label} check: ${header.summary}"
                    _downloadState.value = DownloadProgress(
                        isBackgroundServiceActive = isBackgroundService,
                        statusLabel = "Verification failed",
                        error = msg,
                        activeModelId = modelId,
                        activeFileName = cleanName,
                        activeUrl = trimmedUrl
                    )
                    _downloadEvents.tryEmit(ModelDownloadEvent.Failed(cleanName, msg))
                    return@withContext Result.failure(IOException(msg))
                }
                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
            }

            val finalSize = targetFile.length()
            _downloadState.value = DownloadProgress(
                isDownloading = false,
                progressFraction = 1f,
                downloadedBytes = finalSize,
                totalBytes = finalSize,
                speedText = "Completed",
                etaText = "",
                elapsedMs = System.currentTimeMillis() - downloadStartMs,
                isBackgroundServiceActive = isBackgroundService,
                statusLabel = "Completed",
                activeModelId = modelId,
                activeFileName = cleanName,
                activeUrl = trimmedUrl
            )
            _downloadEvents.tryEmit(
                ModelDownloadEvent.Completed(
                    file = targetFile,
                    modelId = modelId,
                    fromBackgroundService = isBackgroundService
                )
            )

            Result.success(targetFile)
        } catch (e: CancellationException) {
            // Keep .tmp file so user can resume later
            _downloadState.value = null
            _downloadEvents.tryEmit(ModelDownloadEvent.Cancelled(cleanName))
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error downloading model $cleanName", e)
            val msg = e.localizedMessage ?: "Download failed."
            _downloadState.value = DownloadProgress(
                isBackgroundServiceActive = isBackgroundService,
                statusLabel = "Error",
                error = msg,
                activeModelId = modelId,
                activeFileName = cleanName,
                activeUrl = trimmedUrl
            )
            _downloadEvents.tryEmit(ModelDownloadEvent.Failed(cleanName, msg))
            Result.failure(e)
        } finally {
            activeDownloadCall = null
            currentDownloadJob = null
        }
    }

    fun cancelDownload() {
        val activeName = _downloadState.value?.activeFileName
        activeDownloadCall?.cancel()
        activeDownloadCall = null
        currentDownloadJob?.cancel()
        currentDownloadJob = null
        _downloadState.value = null
        _downloadEvents.tryEmit(ModelDownloadEvent.Cancelled(activeName))
    }

    suspend fun loadModel(
        path: String,
        contextSize: Int = LocalAiConstants.DEFAULT_CONTEXT_SIZE,
        threads: Int = minOf(4, Runtime.getRuntime().availableProcessors().coerceAtLeast(1)),
        temperature: Float = 0.7f,
        topP: Float = 0.95f,
        backend: LocalAccelBackend = LocalAccelBackend.CPU,
        cacheDirPath: String? = activeCacheDir
    ): Result<Unit> = withContext(Dispatchers.Default) {
        mutex.withLock {
            val file = File(path)
            if (!file.exists()) {
                return@withContext Result.failure(IOException("Model file not found at: $path"))
            }

            val format = LocalModelFormat.fromFileName(file.name)
            val alreadyLoaded = activeModelPath == file.absolutePath &&
                activeModelFormat == format &&
                _isLoadedState.value &&
                when (format) {
                    LocalModelFormat.GGUF -> activeGgufModel != null &&
                        activeContextSize == contextSize &&
                        activeThreads == threads &&
                        activeTemperature == temperature &&
                        activeTopP == topP
                    LocalModelFormat.LITERTLM -> activeLitertEngine != null &&
                        activeBackend == backend
                }
            if (alreadyLoaded) {
                return@withContext Result.success(Unit)
            }

            releaseAllModelsLocked()
            _isLoadingModel.value = true
            _lastError.value = null
            if (!cacheDirPath.isNullOrBlank()) {
                activeCacheDir = cacheDirPath
            }

            val baselineSnap = MemoryMetricsSampler.capture(appContext)
            baselineMemoryMb = baselineSnap.processPssMb
            val loadStartMs = System.currentTimeMillis()
            _inferenceTelemetry.value = _inferenceTelemetry.value.copy(
                isLoading = true,
                isInferring = false,
                modelName = file.name,
                format = format,
                backendLabel = if (format == LocalModelFormat.LITERTLM) "LiteRT ${backend.label}" else "llama-android CPU",
                elapsedMs = 0L,
                processPssMb = baselineSnap.processPssMb,
                nativeHeapAllocatedMb = baselineSnap.nativeHeapAllocatedMb,
                jvmHeapUsedMb = baselineSnap.jvmHeapUsedMb,
                baselineProcessPssMb = baselineSnap.processPssMb,
                peakProcessPssMb = baselineSnap.processPssMb,
                inferenceDeltaMb = 0,
                deviceAvailRamGb = baselineSnap.deviceAvailRamGb,
                deviceTotalRamGb = baselineSnap.deviceTotalRamGb,
                memoryPressureRatio = baselineSnap.memoryPressureRatio,
                updatedAtMs = loadStartMs
            )

            val loadTickerJob = telemetryScope.launch {
                while (true) {
                    delay(350L)
                    val snap = MemoryMetricsSampler.capture(appContext)
                    val prev = _inferenceTelemetry.value
                    val peak = maxOf(prev.peakProcessPssMb, snap.processPssMb)
                    _inferenceTelemetry.value = prev.copy(
                        isLoading = true,
                        elapsedMs = System.currentTimeMillis() - loadStartMs,
                        processPssMb = snap.processPssMb,
                        nativeHeapAllocatedMb = snap.nativeHeapAllocatedMb,
                        jvmHeapUsedMb = snap.jvmHeapUsedMb,
                        peakProcessPssMb = peak,
                        inferenceDeltaMb = (snap.processPssMb - baselineMemoryMb).coerceAtLeast(0),
                        deviceAvailRamGb = snap.deviceAvailRamGb,
                        deviceTotalRamGb = snap.deviceTotalRamGb,
                        memoryPressureRatio = snap.memoryPressureRatio,
                        updatedAtMs = System.currentTimeMillis()
                    )
                }
            }

            try {
                when (format) {
                    LocalModelFormat.GGUF -> loadGgufLocked(file, contextSize, threads, temperature, topP)
                    LocalModelFormat.LITERTLM -> loadLitertlmLocked(file, temperature, topP, backend, cacheDirPath)
                }
            } finally {
                loadTickerJob.cancel()
                val postSnap = MemoryMetricsSampler.capture(appContext)
                val prev = _inferenceTelemetry.value
                _inferenceTelemetry.value = prev.copy(
                    isLoading = false,
                    modelName = _loadedModelName.value ?: file.name,
                    format = _loadedModelFormat.value ?: format,
                    backendLabel = _loadedBackendLabel.value ?: prev.backendLabel,
                    elapsedMs = System.currentTimeMillis() - loadStartMs,
                    processPssMb = postSnap.processPssMb,
                    nativeHeapAllocatedMb = postSnap.nativeHeapAllocatedMb,
                    jvmHeapUsedMb = postSnap.jvmHeapUsedMb,
                    peakProcessPssMb = maxOf(prev.peakProcessPssMb, postSnap.processPssMb),
                    inferenceDeltaMb = (postSnap.processPssMb - baselineMemoryMb).coerceAtLeast(0),
                    deviceAvailRamGb = postSnap.deviceAvailRamGb,
                    deviceTotalRamGb = postSnap.deviceTotalRamGb,
                    memoryPressureRatio = postSnap.memoryPressureRatio,
                    updatedAtMs = System.currentTimeMillis()
                )
            }
        }
    }

    private suspend fun loadGgufLocked(
        file: File,
        contextSize: Int,
        threads: Int,
        temperature: Float,
        topP: Float
    ): Result<Unit> {
        return try {
            val config = LlamaConfig(
                contextSize = contextSize,
                threads = threads,
                temperature = temperature,
                topP = topP
            )
            val model = Llama.loadModel(
                modelPath = file.absolutePath,
                config = config
            )

            synchronized(modelLock) {
                activeGgufModel = model
                activeModelPath = file.absolutePath
                activeModelFormat = LocalModelFormat.GGUF
                activeContextSize = contextSize
                activeThreads = threads
                activeTemperature = temperature
                activeTopP = topP
                activeBackend = LocalAccelBackend.CPU
                _isLoadedState.value = true
                _loadedModelName.value = file.name
                _loadedModelPath.value = file.absolutePath
                _loadedModelFormat.value = LocalModelFormat.GGUF
                _loadedBackendLabel.value = "llama-android CPU"
                _isLoadingModel.value = false
            }
            Log.i(TAG, "GGUF model loaded: ${file.name}")
            Result.success(Unit)
        } catch (e: UnsatisfiedLinkError) {
            _isLoadingModel.value = false
            val msg = "Native library error (architecture unsupported or missing JNI binary): ${e.message}"
            _lastError.value = msg
            Log.e(TAG, msg, e)
            Result.failure(IOException(msg))
        } catch (e: Exception) {
            _isLoadingModel.value = false
            _lastError.value = e.localizedMessage ?: e.message
            Log.e(TAG, "Failed to load GGUF model: ${file.name}", e)
            Result.failure(e)
        }
    }

    private suspend fun loadLitertlmLocked(
        file: File,
        temperature: Float,
        topP: Float,
        requestedBackend: LocalAccelBackend,
        cacheDirPath: String?
    ): Result<Unit> = withContext(litertDispatcher) {
        val resolvedCacheDir = cacheDirPath?.takeIf { it.isNotBlank() }
            ?: File(file.parentFile ?: file.absoluteFile, ".litert_cache").apply { mkdirs() }.absolutePath

        var usedBackendLabel = "LiteRT ${requestedBackend.label}"
        try {
            val engine = try {
                val primaryBackend = if (requestedBackend == LocalAccelBackend.GPU) {
                    Backend.GPU()
                } else {
                    Backend.CPU()
                }
                Engine(
                    EngineConfig(
                        modelPath = file.absolutePath,
                        backend = primaryBackend,
                        cacheDir = resolvedCacheDir
                    )
                ).also { it.initialize() }
            } catch (gpuFailure: Exception) {
                if (requestedBackend == LocalAccelBackend.GPU) {
                    Log.w(TAG, "LiteRT GPU initialization failed, falling back to CPU: ${gpuFailure.message}")
                    usedBackendLabel = "LiteRT CPU (GPU fallback)"
                    Engine(
                        EngineConfig(
                            modelPath = file.absolutePath,
                            backend = Backend.CPU(),
                            cacheDir = resolvedCacheDir
                        )
                    ).also { it.initialize() }
                } else {
                    throw gpuFailure
                }
            }

            activeLitertEngine = engine
            activeModelPath = file.absolutePath
            activeModelFormat = LocalModelFormat.LITERTLM
            activeTemperature = temperature
            activeTopP = topP
            activeBackend = requestedBackend
            _isLoadedState.value = true
            _loadedModelName.value = file.name
            _loadedModelPath.value = file.absolutePath
            _loadedModelFormat.value = LocalModelFormat.LITERTLM
            _loadedBackendLabel.value = usedBackendLabel
            _isLoadingModel.value = false
            Log.i(TAG, "LiteRT-LM model loaded ($usedBackendLabel): ${file.name}")
            Result.success(Unit)
        } catch (e: UnsatisfiedLinkError) {
            _isLoadingModel.value = false
            val msg = "LiteRT-LM native runtime unsupported on this CPU architecture: ${e.message}"
            _lastError.value = msg
            Log.e(TAG, msg, e)
            Result.failure(IOException(msg))
        } catch (e: Exception) {
            _isLoadingModel.value = false
            val msg = e.localizedMessage ?: e.message ?: "Failed to initialize LiteRT-LM engine."
            _lastError.value = msg
            Log.e(TAG, "Failed to load LiteRT-LM model: ${file.name}", e)
            Result.failure(e)
        }
    }

    fun unloadModel() {
        stopInference()
        if (mutex.tryLock()) {
            try {
                releaseAllModelsSyncAndAsync()
            } finally {
                mutex.unlock()
            }
        } else {
            releaseAllModelsSyncAndAsync()
        }
    }

    suspend fun deleteStoredModel(file: File): Boolean = withContext(Dispatchers.IO) {
        val currentActivePath = activeModelPath
        if (currentActivePath != null && File(currentActivePath).absolutePath == file.absolutePath) {
            unloadModel()
        }
        runCatching { file.exists() && file.delete() }.getOrDefault(false)
    }

    fun stopInference() {
        litertStreamingCancelled = true
        activeInferenceJob?.cancel()
        activeInferenceJob = null
        litertCleanupScope.launch {
            runCatching { activeLitertConversation?.cancelProcess() }
        }
    }

    private fun releaseAllModelsSyncAndAsync() {
        synchronized(modelLock) {
            activeGgufModel?.let { model ->
                runCatching { Llama.releaseModel(model) }
                    .onFailure { Log.w(TAG, "Error releasing GGUF model", it) }
            }
            activeGgufModel = null
        }
        activeModelPath = null
        activeModelFormat = null
        _isLoadedState.value = false
        _loadedModelName.value = null
        _loadedModelPath.value = null
        _loadedModelFormat.value = null
        _loadedBackendLabel.value = null
        _isLoadingModel.value = false
        baselineMemoryMb = 0
        val unloadedSnap = MemoryMetricsSampler.capture(appContext)
        _inferenceTelemetry.value = LocalInferenceTelemetry(
            processPssMb = unloadedSnap.processPssMb,
            nativeHeapAllocatedMb = unloadedSnap.nativeHeapAllocatedMb,
            jvmHeapUsedMb = unloadedSnap.jvmHeapUsedMb,
            baselineProcessPssMb = unloadedSnap.processPssMb,
            peakProcessPssMb = unloadedSnap.processPssMb,
            inferenceDeltaMb = 0,
            deviceAvailRamGb = unloadedSnap.deviceAvailRamGb,
            deviceTotalRamGb = unloadedSnap.deviceTotalRamGb,
            memoryPressureRatio = unloadedSnap.memoryPressureRatio,
            updatedAtMs = System.currentTimeMillis()
        )

        litertCleanupScope.launch {
            closeLitertOnExecutor()
        }
    }

    private suspend fun releaseAllModelsLocked() {
        synchronized(modelLock) {
            activeGgufModel?.let { model ->
                runCatching { Llama.releaseModel(model) }
                    .onFailure { Log.w(TAG, "Error releasing GGUF model", it) }
            }
            activeGgufModel = null
        }
        withContext(litertDispatcher) {
            closeLitertOnExecutor()
        }
        activeModelPath = null
        activeModelFormat = null
        _isLoadedState.value = false
        _loadedModelName.value = null
        _loadedModelPath.value = null
        _loadedModelFormat.value = null
        _loadedBackendLabel.value = null
        _isLoadingModel.value = false
    }

    private fun closeLitertOnExecutor() {
        litertStreamingCancelled = true
        runCatching { activeLitertConversation?.cancelProcess() }
        activeLitertConversation?.let { conv ->
            runCatching { conv.close() }
                .onFailure { Log.w(TAG, "Error closing LiteRT-LM conversation", it) }
        }
        activeLitertConversation = null
        activeLitertConversationSystem = null
        activeLitertConversationTemp = null
        activeLitertConversationTopP = null

        activeLitertEngine?.let { engine ->
            runCatching { engine.close() }
                .onFailure { Log.w(TAG, "Error closing LiteRT-LM engine", it) }
        }
        activeLitertEngine = null
    }

    suspend fun runInference(
        prompt: String,
        systemPrompt: String = "",
        history: List<Message> = emptyList(),
        modelPathOverride: String? = null,
        maxTokens: Int = 4096,
        temperature: Float = 0.7f,
        topP: Float = 0.95f,
        topK: Int = 40,
        backend: LocalAccelBackend = activeBackend,
        cacheDirPath: String? = activeCacheDir,
        onToken: (String) -> Unit
    ): LocalInferenceResult = withContext(Dispatchers.Default) {
        activeInferenceJob = currentCoroutineContext()[Job]
        _lastTokensPerSec.value = null
        litertStreamingCancelled = false
        var telemetryTickerJob: Job? = null
        var inferenceStartMs = System.currentTimeMillis()
        try {
            val targetPath = modelPathOverride ?: activeModelPath
                ?: throw IllegalStateException("No local model selected. Please select or download a .gguf or .litertlm model.")

            val file = File(targetPath)
            if (!file.exists()) {
                throw IOException("Local model file not found at: $targetPath. Please re-select or download it in Models.")
            }

            val format = LocalModelFormat.fromFileName(file.name)
            val needsLoad = when (format) {
                LocalModelFormat.GGUF -> activeGgufModel == null ||
                    activeModelPath != file.absolutePath ||
                    activeModelFormat != LocalModelFormat.GGUF ||
                    activeTemperature != temperature ||
                    activeTopP != topP ||
                    !_isLoadedState.value
                LocalModelFormat.LITERTLM -> activeLitertEngine == null ||
                    activeModelPath != file.absolutePath ||
                    activeModelFormat != LocalModelFormat.LITERTLM ||
                    activeBackend != backend ||
                    !_isLoadedState.value
            }

            if (needsLoad) {
                val loadResult = loadModel(
                    path = file.absolutePath,
                    temperature = temperature,
                    topP = topP,
                    backend = backend,
                    cacheDirPath = cacheDirPath
                )
                if (loadResult.isFailure) {
                    throw loadResult.exceptionOrNull() ?: IOException("Failed to load local model into memory.")
                }
            }

            currentCoroutineContext().ensureActive()
            val cleanSystem = systemPrompt.ifBlank {
                "You are Ai ApkBuild, an expert Android mobile developer and code assistant."
            }

            inferenceStartMs = System.currentTimeMillis()
            val startSnap = MemoryMetricsSampler.capture(appContext)
            if (baselineMemoryMb <= 0) {
                baselineMemoryMb = startSnap.processPssMb
            }
            val currentBaseline = baselineMemoryMb
            synchronized(telemetryLock) {
                rollingSamples.clear()
            }
            _inferenceTelemetry.value = LocalInferenceTelemetry(
                isInferring = true,
                isLoading = false,
                modelName = _loadedModelName.value ?: file.name,
                format = _loadedModelFormat.value ?: format,
                backendLabel = _loadedBackendLabel.value ?: if (format == LocalModelFormat.LITERTLM) "LiteRT ${backend.label}" else "llama-android CPU",
                tokensGenerated = 0,
                instantTokensPerSec = 0f,
                averageTokensPerSec = 0f,
                peakTokensPerSec = 0f,
                timeToFirstTokenMs = null,
                elapsedMs = 0L,
                processPssMb = startSnap.processPssMb,
                nativeHeapAllocatedMb = startSnap.nativeHeapAllocatedMb,
                jvmHeapUsedMb = startSnap.jvmHeapUsedMb,
                baselineProcessPssMb = currentBaseline,
                peakProcessPssMb = maxOf(_inferenceTelemetry.value.peakProcessPssMb, startSnap.processPssMb),
                inferenceDeltaMb = (startSnap.processPssMb - currentBaseline).coerceAtLeast(0),
                deviceAvailRamGb = startSnap.deviceAvailRamGb,
                deviceTotalRamGb = startSnap.deviceTotalRamGb,
                memoryPressureRatio = startSnap.memoryPressureRatio,
                updatedAtMs = inferenceStartMs
            )

            telemetryTickerJob = telemetryScope.launch {
                while (true) {
                    delay(350L)
                    val now = System.currentTimeMillis()
                    val snap = MemoryMetricsSampler.capture(appContext)
                    val rolling = synchronized(telemetryLock) {
                        val cutoff = now - LocalTelemetryCalculator.DEFAULT_ROLLING_WINDOW_MS
                        while (rollingSamples.isNotEmpty() && rollingSamples.first().timestampMs < cutoff) {
                            rollingSamples.removeFirst()
                        }
                        LocalTelemetryCalculator.computeRollingTokensPerSec(rollingSamples.toList(), now)
                    }
                    val prev = _inferenceTelemetry.value
                    val elapsed = now - inferenceStartMs
                    val avg = LocalTelemetryCalculator.computeAverageTokensPerSec(prev.tokensGenerated, elapsed)
                    val peakTps = maxOf(prev.peakTokensPerSec, rolling, avg)
                    val peakMem = maxOf(prev.peakProcessPssMb, snap.processPssMb)
                    if (rolling > 0f) {
                        _lastTokensPerSec.value = rolling
                    }
                    _inferenceTelemetry.value = prev.copy(
                        isInferring = true,
                        instantTokensPerSec = rolling,
                        averageTokensPerSec = avg,
                        peakTokensPerSec = peakTps,
                        elapsedMs = elapsed,
                        processPssMb = snap.processPssMb,
                        nativeHeapAllocatedMb = snap.nativeHeapAllocatedMb,
                        jvmHeapUsedMb = snap.jvmHeapUsedMb,
                        peakProcessPssMb = peakMem,
                        inferenceDeltaMb = (snap.processPssMb - currentBaseline).coerceAtLeast(0),
                        deviceAvailRamGb = snap.deviceAvailRamGb,
                        deviceTotalRamGb = snap.deviceTotalRamGb,
                        memoryPressureRatio = snap.memoryPressureRatio,
                        updatedAtMs = now
                    )
                }
            }

            when (format) {
                LocalModelFormat.GGUF -> runGgufInference(
                    prompt = prompt,
                    cleanSystem = cleanSystem,
                    history = history,
                    maxTokens = maxTokens,
                    inferenceStartMs = inferenceStartMs,
                    onToken = onToken
                )
                LocalModelFormat.LITERTLM -> runLitertInference(
                    prompt = prompt,
                    cleanSystem = cleanSystem,
                    history = history,
                    temperature = temperature,
                    topP = topP,
                    topK = topK,
                    inferenceStartMs = inferenceStartMs,
                    onToken = onToken
                )
            }
        } finally {
            telemetryTickerJob?.cancel()
            activeInferenceJob = null
            val endNow = System.currentTimeMillis()
            val endSnap = MemoryMetricsSampler.capture(appContext)
            val prev = _inferenceTelemetry.value
            val totalElapsed = (endNow - inferenceStartMs).coerceAtLeast(prev.elapsedMs)
            val finalAvg = if (prev.tokensGenerated > 0) {
                LocalTelemetryCalculator.computeAverageTokensPerSec(prev.tokensGenerated, totalElapsed)
            } else {
                prev.averageTokensPerSec
            }
            if (finalAvg > 0f) {
                _lastTokensPerSec.value = finalAvg
            }
            _inferenceTelemetry.value = prev.copy(
                isInferring = false,
                averageTokensPerSec = finalAvg,
                peakTokensPerSec = maxOf(prev.peakTokensPerSec, finalAvg),
                elapsedMs = totalElapsed,
                processPssMb = endSnap.processPssMb,
                nativeHeapAllocatedMb = endSnap.nativeHeapAllocatedMb,
                jvmHeapUsedMb = endSnap.jvmHeapUsedMb,
                peakProcessPssMb = maxOf(prev.peakProcessPssMb, endSnap.processPssMb),
                inferenceDeltaMb = (endSnap.processPssMb - prev.baselineProcessPssMb).coerceAtLeast(0),
                deviceAvailRamGb = endSnap.deviceAvailRamGb,
                deviceTotalRamGb = endSnap.deviceTotalRamGb,
                memoryPressureRatio = endSnap.memoryPressureRatio,
                updatedAtMs = endNow
            )
        }
    }

    private fun recordLiveTokenSample(tokenDelta: Int, inferenceStartMs: Long, exactRateOverride: Float? = null) {
        if (tokenDelta <= 0) return
        val now = System.currentTimeMillis()
        val rolling = synchronized(telemetryLock) {
            rollingSamples.addLast(TokenSample(timestampMs = now, tokenCount = tokenDelta))
            val cutoff = now - LocalTelemetryCalculator.DEFAULT_ROLLING_WINDOW_MS
            while (rollingSamples.isNotEmpty() && rollingSamples.first().timestampMs < cutoff) {
                rollingSamples.removeFirst()
            }
            LocalTelemetryCalculator.computeRollingTokensPerSec(rollingSamples.toList(), now)
        }
        val prev = _inferenceTelemetry.value
        val newTotalTokens = prev.tokensGenerated + tokenDelta
        val elapsed = (now - inferenceStartMs).coerceAtLeast(1L)
        val ttft = prev.timeToFirstTokenMs ?: elapsed
        val avg = exactRateOverride ?: LocalTelemetryCalculator.computeAverageTokensPerSec(newTotalTokens, elapsed)
        val instant = if (rolling > 0f) rolling else avg
        val peak = maxOf(prev.peakTokensPerSec, instant, avg)
        if (instant > 0f) {
            _lastTokensPerSec.value = instant
        }
        _inferenceTelemetry.value = prev.copy(
            isInferring = true,
            tokensGenerated = newTotalTokens,
            instantTokensPerSec = instant,
            averageTokensPerSec = avg,
            peakTokensPerSec = peak,
            timeToFirstTokenMs = ttft,
            elapsedMs = elapsed,
            updatedAtMs = now
        )
    }

    private suspend fun runGgufInference(
        prompt: String,
        cleanSystem: String,
        history: List<Message>,
        maxTokens: Int,
        inferenceStartMs: Long,
        onToken: (String) -> Unit
    ): LocalInferenceResult {
        val model = activeGgufModel ?: throw IllegalStateException("GGUF model is not loaded into memory.")
        val formattedPrompt = buildChatPrompt(prompt, history)
        val startTime = System.currentTimeMillis()
        val result = try {
            Llama.complete(
                model = model,
                prompt = formattedPrompt,
                systemPrompt = cleanSystem,
                maxTokens = maxTokens
            )
        } catch (e: UnsatisfiedLinkError) {
            throw IOException("Device CPU architecture does not support native llama.cpp execution: ${e.message}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw IOException("GGUF inference failed: ${e.localizedMessage ?: e.message}")
        }

        currentCoroutineContext().ensureActive()
        val fullText = result.text.trim()
        val tokPerSec = if (result.tokensPerSecond > 0f) {
            result.tokensPerSecond
        } else {
            val elapsedSec = (System.currentTimeMillis() - startTime) / 1000f
            if (elapsedSec > 0.1f) result.tokensGenerated / elapsedSec else 0f
        }
        val roundedRate = (tokPerSec * 10f).roundToInt() / 10f
        _lastTokensPerSec.value = roundedRate

        if (fullText.isNotEmpty()) {
            val chunks = fullText.split(Regex("(?<=\\s)|(?<=\\n)"))
            for (chunk in chunks) {
                currentCoroutineContext().ensureActive()
                if (chunk.isNotEmpty()) {
                    recordLiveTokenSample(
                        tokenDelta = LocalTelemetryCalculator.estimateChunkTokenCount(chunk),
                        inferenceStartMs = inferenceStartMs,
                        exactRateOverride = roundedRate
                    )
                }
                onToken(chunk)
                delay(12)
            }
        }

        val prevTelemetry = _inferenceTelemetry.value
        val finalTokens = maxOf(result.tokensGenerated, prevTelemetry.tokensGenerated)
        _inferenceTelemetry.value = prevTelemetry.copy(
            tokensGenerated = finalTokens,
            instantTokensPerSec = roundedRate,
            averageTokensPerSec = roundedRate,
            peakTokensPerSec = maxOf(prevTelemetry.peakTokensPerSec, roundedRate)
        )

        return LocalInferenceResult(
            text = fullText,
            tokensGenerated = finalTokens,
            tokensPerSecond = roundedRate,
            format = LocalModelFormat.GGUF,
            backendLabel = _loadedBackendLabel.value ?: "llama-android CPU"
        )
    }

    private suspend fun runLitertInference(
        prompt: String,
        cleanSystem: String,
        history: List<Message>,
        temperature: Float,
        topP: Float,
        topK: Int,
        inferenceStartMs: Long,
        onToken: (String) -> Unit
    ): LocalInferenceResult = withContext(litertDispatcher) {
        val engine = activeLitertEngine ?: throw IllegalStateException("LiteRT-LM engine is not initialized.")

        // Re-create conversation when sampling/system config changes or for stateless history prompt accuracy
        activeLitertConversation?.let { prev ->
            runCatching { prev.close() }
            activeLitertConversation = null
        }

        val conversation = engine.createConversation(
            ConversationConfig(
                systemInstruction = Contents.of(cleanSystem),
                samplerConfig = SamplerConfig(
                    topK = topK.coerceIn(1, 100),
                    topP = topP.coerceIn(0.1f, 1.0f).toDouble(),
                    temperature = temperature.coerceIn(0.0f, 1.0f).toDouble()
                )
            )
        )
        activeLitertConversation = conversation
        activeLitertConversationSystem = cleanSystem
        activeLitertConversationTemp = temperature
        activeLitertConversationTopP = topP

        val effectivePrompt = if (history.isEmpty()) {
            prompt
        } else {
            buildString {
                append("Previous conversation:\n")
                history.takeLast(6).forEach { msg ->
                    append(if (msg.isUser) "User: " else "Assistant: ")
                    append(msg.text.trim()).append("\n")
                }
                append("User: ").append(prompt.trim())
            }
        }

        val buffer = StringBuilder()
        var approxTokensTotal = 0
        val startTime = System.currentTimeMillis()
        try {
            conversation.sendMessageAsync(effectivePrompt).collect { chunk ->
                currentCoroutineContext().ensureActive()
                if (litertStreamingCancelled) {
                    conversation.cancelProcess()
                    throw CancellationException("Inference stopped")
                }
                val chunkText = chunk.toString()
                if (chunkText.isNotEmpty()) {
                    buffer.append(chunkText)
                    val delta = LocalTelemetryCalculator.estimateChunkTokenCount(chunkText)
                    approxTokensTotal += delta
                    recordLiveTokenSample(
                        tokenDelta = delta,
                        inferenceStartMs = inferenceStartMs
                    )
                    onToken(chunkText)
                }
            }
        } catch (e: CancellationException) {
            runCatching { conversation.cancelProcess() }
            throw e
        } catch (e: Exception) {
            throw IOException("LiteRT-LM inference failed: ${e.localizedMessage ?: e.message}")
        } finally {
            runCatching { conversation.close() }
            if (activeLitertConversation === conversation) {
                activeLitertConversation = null
            }
        }

        val elapsedMs = (System.currentTimeMillis() - startTime).coerceAtLeast(50L)
        val approxTokens = approxTokensTotal.coerceAtLeast(buffer.length / 4)
        val tokPerSec = LocalTelemetryCalculator.computeAverageTokensPerSec(approxTokens, elapsedMs)
        _lastTokensPerSec.value = tokPerSec

        LocalInferenceResult(
            text = buffer.toString().trim(),
            tokensGenerated = approxTokens,
            tokensPerSecond = tokPerSec,
            format = LocalModelFormat.LITERTLM,
            backendLabel = _loadedBackendLabel.value ?: "LiteRT CPU"
        )
    }

    private fun buildChatPrompt(prompt: String, history: List<Message>): String {
        if (history.isEmpty()) return prompt
        val sb = StringBuilder()
        history.takeLast(6).forEach { msg ->
            if (msg.isUser) {
                sb.append("<|im_start|>user\n").append(msg.text.trim()).append("<|im_end|>\n")
            } else {
                sb.append("<|im_start|>assistant\n").append(msg.text.trim()).append("<|im_end|>\n")
            }
        }
        sb.append("<|im_start|>user\n").append(prompt.trim()).append("<|im_end|>\n")
        sb.append("<|im_start|>assistant\n")
        return sb.toString()
    }
}

class LocalLlamaProvider(
    private val context: Context,
    private val modelPath: String,
    private val systemInstruction: String? = null,
    private val maxTokens: Int = 4096,
    private val temperature: Float = 0.7f,
    private val topP: Float = 0.95f,
    private val topK: Int = 40,
    private val backend: LocalAccelBackend = LocalAccelBackend.CPU
) : AiProvider {

    override suspend fun sendMessage(prompt: String, history: List<Message>): String {
        val buffer = StringBuilder()
        streamMessage(prompt, history) { token ->
            synchronized(buffer) {
                buffer.append(token)
            }
        }
        return synchronized(buffer) { buffer.toString() }
    }

    override suspend fun streamMessage(
        prompt: String,
        history: List<Message>,
        onToken: (String) -> Unit
    ) {
        val effectivePath = modelPath.ifBlank {
            LocalLlamaManager.loadedModelPath.value
                ?: LocalLlamaManager.listModels(context).firstOrNull()?.file?.absolutePath
                ?: ""
        }

        if (effectivePath.isBlank()) {
            throw IllegalStateException(
                "No local model found. Open Hub -> Offline LLM Models to download or pick a .gguf or .litertlm file."
            )
        }

        LocalLlamaManager.runInference(
            prompt = prompt,
            systemPrompt = systemInstruction.orEmpty(),
            history = history,
            modelPathOverride = effectivePath,
            maxTokens = maxTokens,
            temperature = temperature,
            topP = topP,
            topK = topK,
            backend = backend,
            cacheDirPath = context.cacheDir.path,
            onToken = onToken
        )
    }
}
