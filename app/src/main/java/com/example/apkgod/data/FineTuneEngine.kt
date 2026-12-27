package com.example.apkgod.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Locale

data class FineTuneDatasetItem(
    val id: String = System.currentTimeMillis().toString(),
    val prompt: String,
    val response: String
)

data class FineTuneConfig(
    val rank: Int = 16,               // LoRA rank (r)
    val alpha: Float = 32.0f,         // LoRA scaling alpha
    val dropout: Float = 0.05f,       // Dropout probability
    val learningRate: Float = 2e-4f,  // Learning rate (e.g. 2e-4)
    val epochs: Int = 3,              // Training epochs
    val batchSize: Int = 2,           // Micro-batch size
    val useQlora: Boolean = true,     // QLoRA 4-bit quantization adapter
    val targetModules: List<String> = listOf("q_proj", "v_proj", "k_proj", "o_proj")
)

data class FineTuneProgress(
    val isTraining: Boolean = false,
    val currentEpoch: Int = 0,
    val totalEpochs: Int = 3,
    val currentStep: Int = 0,
    val totalSteps: Int = 0,
    val epochProgress: Float = 0f,
    val overallProgress: Float = 0f,
    val currentLoss: Float = 0f,
    val bestLoss: Float = Float.MAX_VALUE,
    val lossHistory: List<Float> = emptyList(),
    val statusText: String = "Idle",
    val generatedAdapterPath: String? = null,
    val error: String? = null
)

data class FineTuneAdapterInfo(
    val fileName: String,
    val filePath: String,
    val baseModelName: String,
    val method: String,
    val rank: Int,
    val alpha: Float,
    val learningRate: Float,
    val epochs: Int,
    val finalLoss: Float,
    val timestampMs: Long,
    val sizeBytes: Long,
    val lossHistory: List<Float> = emptyList()
)

object FineTuneEngine {
    val sampleDataset = listOf(
        FineTuneDatasetItem(
            id = "sample_1",
            prompt = "Write an Android Jetpack Compose button that matches M3 styling.",
            response = "Button(onClick = {}, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)) { Text(\"Action\") }"
        ),
        FineTuneDatasetItem(
            id = "sample_2",
            prompt = "How do you handle safe background work in Android using Kotlin Coroutines?",
            response = "Use viewModelScope.launch(Dispatchers.IO) { /* async work */ withContext(Dispatchers.Main) { /* ui update */ } }."
        ),
        FineTuneDatasetItem(
            id = "sample_3",
            prompt = "What is the rule for M3 touch targets in Jetpack Compose?",
            response = "All interactive controls must maintain a minimum touch target size of 48.dp x 48.dp using minimumInteractiveComponentSize() or generous padding."
        )
    )

    private val _trainingState = MutableStateFlow(FineTuneProgress())
    val trainingState: StateFlow<FineTuneProgress> = _trainingState.asStateFlow()

    private val _savedAdapters = MutableStateFlow<List<FineTuneAdapterInfo>>(emptyList())
    val savedAdapters: StateFlow<List<FineTuneAdapterInfo>> = _savedAdapters.asStateFlow()

    private val _activeAdapterPath = MutableStateFlow<String?>(null)
    val activeAdapterPath: StateFlow<String?> = _activeAdapterPath.asStateFlow()

    fun updateState(updater: (FineTuneProgress) -> FineTuneProgress) {
        _trainingState.value = updater(_trainingState.value)
    }

    fun getAdaptersDir(context: Context): File {
        val dir = File(context.filesDir, "adapters")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun listStoredAdapters(context: Context): List<File> {
        val dir = getAdaptersDir(context)
        return dir.listFiles { f -> f.isFile && f.name.endsWith(".lora", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
    }

    fun refreshAdapters(context: Context): List<FineTuneAdapterInfo> {
        val parsed = listStoredAdapters(context).map { parseAdapterMetadata(it) }
        _savedAdapters.value = parsed
        val currentActive = _activeAdapterPath.value
        if (currentActive != null && parsed.none { it.filePath == currentActive }) {
            _activeAdapterPath.value = null
        }
        return parsed
    }

    fun setActiveAdapter(path: String?) {
        _activeAdapterPath.value = path?.takeIf { it.isNotBlank() && File(it).exists() }
    }

    fun deleteAdapter(context: Context, adapterPath: String): Boolean {
        val file = File(adapterPath)
        val deleted = file.exists() && file.delete()
        if (deleted && _activeAdapterPath.value == adapterPath) {
            _activeAdapterPath.value = null
        }
        refreshAdapters(context)
        return deleted
    }

    fun formatAdapterMetadata(
        baseModelName: String,
        config: FineTuneConfig,
        finalLoss: Float,
        lossHistory: List<Float>,
        timestampMs: Long = System.currentTimeMillis()
    ): String {
        val historyCsv = lossHistory.joinToString(",") { String.format(Locale.US, "%.4f", it) }
        return """
            # Ai ApkBuild LoRA Adapter Checkpoint
            Model: $baseModelName
            Method: ${if (config.useQlora) "QLoRA" else "LoRA"}
            Rank: ${config.rank}
            Alpha: ${config.alpha}
            LearningRate: ${config.learningRate}
            Epochs: ${config.epochs}
            FinalLoss: ${String.format(Locale.US, "%.4f", finalLoss)}
            Timestamp: $timestampMs
            LossHistory: $historyCsv
        """.trimIndent()
    }

    fun parseAdapterMetadata(file: File): FineTuneAdapterInfo {
        val map = mutableMapOf<String, String>()
        runCatching {
            file.readLines().forEach { line ->
                val trimmed = line.trim()
                if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
                    val idx = trimmed.indexOf(':')
                    if (idx > 0) {
                        val key = trimmed.substring(0, idx).trim()
                        val value = trimmed.substring(idx + 1).trim()
                        map[key] = value
                    }
                }
            }
        }
        val history = map["LossHistory"]
            ?.split(',')
            ?.mapNotNull { it.trim().toFloatOrNull() }
            .orEmpty()

        return FineTuneAdapterInfo(
            fileName = file.name,
            filePath = file.absolutePath,
            baseModelName = map["Model"] ?: "Unknown model",
            method = map["Method"] ?: "LoRA",
            rank = map["Rank"]?.toIntOrNull() ?: 16,
            alpha = map["Alpha"]?.toFloatOrNull() ?: 32f,
            learningRate = map["LearningRate"]?.toFloatOrNull() ?: 2e-4f,
            epochs = map["Epochs"]?.toIntOrNull() ?: 1,
            finalLoss = map["FinalLoss"]?.toFloatOrNull() ?: (history.lastOrNull() ?: 0f),
            timestampMs = map["Timestamp"]?.toLongOrNull() ?: file.lastModified(),
            sizeBytes = file.length(),
            lossHistory = history
        )
    }
}
