package com.example.apkgod.viewmodel

import android.app.Application
import android.net.Uri
import com.example.apkgod.data.AiSettings
import com.example.apkgod.data.DeviceCapabilityProfile
import com.example.apkgod.data.DownloadProgress
import com.example.apkgod.data.FineTuneAdapterInfo
import com.example.apkgod.data.FineTuneConfig
import com.example.apkgod.data.FineTuneDatasetItem
import com.example.apkgod.data.FineTuneEngine
import com.example.apkgod.data.FineTuneProgress
import com.example.apkgod.data.LocalGgufModelSpec
import com.example.apkgod.data.LocalInferenceTelemetry
import com.example.apkgod.data.LocalLlamaManager
import com.example.apkgod.data.LocalModelInfo
import com.example.apkgod.data.LocalRuntimeConfig
import com.example.apkgod.data.LocalStorageStatus
import com.example.apkgod.data.MemoryStatus
import com.example.apkgod.data.ModelDownloadEvent
import com.example.apkgod.data.ModelDownloadForegroundService
import com.example.apkgod.data.SettingsRepository
import com.example.apkgod.data.VerifiedModelLink
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

/**
 * Coordinates on-device GGUF model discovery, downloads, imports, memory/storage status,
 * and llama-android runtime configuration independently from [MainViewModel].
 */
class LocalModelController(
    private val application: Application,
    private val settingsRepository: SettingsRepository,
    private val scope: CoroutineScope,
    private val getCurrentSettings: () -> AiSettings,
    private val onSettingsUpdated: (AiSettings) -> Unit,
    private val emitSnackbar: (String) -> Unit
) {
    private val _localModels = MutableStateFlow<List<LocalModelInfo>>(emptyList())
    val localModels: StateFlow<List<LocalModelInfo>> = _localModels.asStateFlow()

    val isLocalModelLoaded: StateFlow<Boolean> = LocalLlamaManager.isLoadedState
    val loadedLocalModelName: StateFlow<String?> = LocalLlamaManager.loadedModelName
    val loadedLocalModelPath: StateFlow<String?> = LocalLlamaManager.loadedModelPath
    val loadedLocalModelFormat: StateFlow<com.example.apkgod.data.LocalModelFormat?> = LocalLlamaManager.loadedModelFormat
    val loadedLocalBackendLabel: StateFlow<String?> = LocalLlamaManager.loadedBackendLabel
    val isLoadingLocalModel: StateFlow<Boolean> = LocalLlamaManager.isLoadingModel
    val localModelDownloadState: StateFlow<DownloadProgress?> = LocalLlamaManager.downloadState
    val localTokensPerSec: StateFlow<Float?> = LocalLlamaManager.lastTokensPerSec
    val localInferenceTelemetry: StateFlow<LocalInferenceTelemetry> = LocalLlamaManager.inferenceTelemetry
    val deviceProfile: StateFlow<DeviceCapabilityProfile?> = LocalLlamaManager.deviceProfile
    val lastLocalError: StateFlow<String?> = LocalLlamaManager.lastError

    private val _memoryStatus = MutableStateFlow<MemoryStatus?>(null)
    val memoryStatus: StateFlow<MemoryStatus?> = _memoryStatus.asStateFlow()

    private val _localStorageStatus = MutableStateFlow<LocalStorageStatus?>(null)
    val localStorageStatus: StateFlow<LocalStorageStatus?> = _localStorageStatus.asStateFlow()

    private val _localRuntimeConfig = MutableStateFlow(LocalRuntimeConfig().normalized())
    val localRuntimeConfig: StateFlow<LocalRuntimeConfig> = _localRuntimeConfig.asStateFlow()

    private val _linkVerificationResult = MutableStateFlow<VerifiedModelLink?>(null)
    val linkVerificationResult: StateFlow<VerifiedModelLink?> = _linkVerificationResult.asStateFlow()

    private val _isVerifyingModelLink = MutableStateFlow(false)
    val isVerifyingModelLink: StateFlow<Boolean> = _isVerifyingModelLink.asStateFlow()

    private val _fineTuneDataset = MutableStateFlow<List<FineTuneDatasetItem>>(FineTuneEngine.sampleDataset)
    val fineTuneDataset: StateFlow<List<FineTuneDatasetItem>> = _fineTuneDataset.asStateFlow()

    val fineTuneProgress: StateFlow<FineTuneProgress> = FineTuneEngine.trainingState
    val savedAdapters: StateFlow<List<FineTuneAdapterInfo>> = FineTuneEngine.savedAdapters
    val activeAdapterPath: StateFlow<String?> = FineTuneEngine.activeAdapterPath

    private var modelDownloadJob: Job? = null
    private var fineTuneJob: Job? = null

    init {
        LocalLlamaManager.bindContext(application)
        LocalLlamaManager.refreshTelemetrySnapshot(application)
        scope.launch(Dispatchers.IO) {
            LocalLlamaManager.getDeviceCapabilityProfile(application)
            FineTuneEngine.refreshAdapters(application)
        }
        scope.launch {
            LocalLlamaManager.downloadEvents.collect { event ->
                when (event) {
                    is ModelDownloadEvent.Completed -> {
                        if (event.fromBackgroundService) {
                            settingsRepository.saveSelectedLocalModelPath(event.file.absolutePath)
                            emitSnackbar("Downloaded ${event.file.name}")
                            refreshLocalModels()
                            refreshMemoryStatus()
                            if (!LocalLlamaManager.isLoadedState.value) {
                                loadLocalModel(event.file.absolutePath)
                            }
                        }
                    }
                    is ModelDownloadEvent.Failed -> {
                        refreshLocalStorageStatus()
                    }
                    is ModelDownloadEvent.Cancelled -> {
                        refreshLocalStorageStatus()
                    }
                }
            }
        }
    }

    fun refreshLocalModels() {
        scope.launch(Dispatchers.IO) {
            _localModels.value = LocalLlamaManager.listModels(application)
            _localStorageStatus.value = LocalLlamaManager.getStorageStatus(application)
            LocalLlamaManager.getDeviceCapabilityProfile(application)
        }
    }

    fun refreshMemoryStatus() {
        _memoryStatus.value = LocalLlamaManager.getMemoryStatus(application)
        LocalLlamaManager.refreshTelemetrySnapshot(application)
        scope.launch(Dispatchers.IO) {
            LocalLlamaManager.getDeviceCapabilityProfile(application)
        }
    }

    fun clearLinkVerification() {
        _linkVerificationResult.value = null
    }

    fun verifyDirectModelUrl(url: String, fileNameHint: String = "") {
        scope.launch {
            _isVerifyingModelLink.value = true
            try {
                _linkVerificationResult.value = LocalLlamaManager.verifyModelDownloadUrl(url, fileNameHint)
            } finally {
                _isVerifyingModelLink.value = false
            }
        }
    }

    fun refreshLocalStorageStatus() {
        scope.launch(Dispatchers.IO) {
            _localStorageStatus.value = LocalLlamaManager.getStorageStatus(application)
        }
    }

    fun updateLocalRuntimeConfig(config: LocalRuntimeConfig) {
        _localRuntimeConfig.value = config.normalized()
    }

    fun loadSelectedOrFirstLocalModel() {
        scope.launch {
            val savedPath = settingsRepository.getSettings().localModelPath
                .ifBlank { getCurrentSettings().localModelPath }
            val candidate = savedPath.takeIf { it.isNotBlank() && File(it).exists() }
                ?: LocalLlamaManager.listModels(application).firstOrNull()?.file?.absolutePath
            if (candidate != null) {
                loadLocalModel(candidate)
            } else {
                emitSnackbar("No local model stored yet. Download or import a .gguf or .litertlm model.")
            }
        }
    }

    fun loadLocalModel(path: String) {
        scope.launch {
            refreshMemoryStatus()
            val config = _localRuntimeConfig.value.normalized()
            val result = LocalLlamaManager.loadModel(
                path = path,
                contextSize = config.contextSize,
                threads = config.threads,
                temperature = config.temperature,
                topP = config.topP,
                backend = config.backend,
                cacheDirPath = application.cacheDir.path
            )
            if (result.isSuccess) {
                val formatLabel = LocalLlamaManager.loadedModelFormat.value?.label ?: "Local"
                emitSnackbar("$formatLabel model loaded")
                val fileName = File(path).name
                val updated = getCurrentSettings().copy(localModelPath = path, modelName = fileName)
                settingsRepository.saveSettings(updated)
                onSettingsUpdated(updated)
                refreshLocalModels()
            } else {
                emitSnackbar("Failed to load model: ${result.exceptionOrNull()?.localizedMessage}")
            }
        }
    }

    fun unloadLocalModel() {
        LocalLlamaManager.unloadModel()
        emitSnackbar("Model unloaded from RAM")
        refreshLocalModels()
        refreshMemoryStatus()
    }

    fun deleteLocalModel(file: File) {
        scope.launch {
            val deleted = LocalLlamaManager.deleteStoredModel(file)
            if (deleted) {
                val current = getCurrentSettings()
                if (current.localModelPath == file.absolutePath) {
                    val updated = current.copy(localModelPath = "")
                    settingsRepository.saveSettings(updated)
                    onSettingsUpdated(updated)
                }
                emitSnackbar("Removed ${file.name}")
                refreshLocalModels()
                refreshMemoryStatus()
            } else {
                emitSnackbar("Could not remove ${file.name}")
            }
        }
    }

    fun importLocalModel(uri: Uri) {
        scope.launch {
            emitSnackbar("Importing model from device...")
            val result = LocalLlamaManager.copyUriToAppStorage(application, uri)
            if (result.isSuccess) {
                val file = result.getOrThrow()
                settingsRepository.saveSelectedLocalModelPath(file.absolutePath)
                emitSnackbar("Imported ${file.name} successfully")
                refreshLocalModels()
                loadLocalModel(file.absolutePath)
            } else {
                emitSnackbar("Import failed: ${result.exceptionOrNull()?.localizedMessage}")
            }
        }
    }

    private fun isDownloadActive(): Boolean =
        modelDownloadJob?.isActive == true || LocalLlamaManager.downloadState.value?.isDownloading == true

    fun downloadRecommendedModel() {
        val recommended = com.example.apkgod.data.LocalModelCatalog.models.firstOrNull { it.isRecommended }
            ?: com.example.apkgod.data.LocalModelCatalog.models.first()
        downloadCatalogModel(recommended)
    }

    fun downloadCatalogModel(spec: LocalGgufModelSpec) {
        if (isDownloadActive()) {
            emitSnackbar("Another model download is already in progress")
            return
        }
        val minBytes = (spec.estimatedSizeBytes * 0.6).toLong().coerceAtLeast(10L * 1024L * 1024L)
        emitSnackbar("Downloading ${spec.displayName} (${spec.estimatedSizeLabel}) in background...")
        val serviceStarted = ModelDownloadForegroundService.enqueueDownload(
            context = application,
            url = spec.downloadUrl,
            fileName = spec.fileName,
            modelId = spec.id,
            minValidBytes = minBytes
        )
        if (serviceStarted) return

        modelDownloadJob = scope.launch {
            try {
                val result = LocalLlamaManager.downloadCatalogModel(application, spec)
                if (result.isSuccess) {
                    val file = result.getOrThrow()
                    settingsRepository.saveSelectedLocalModelPath(file.absolutePath)
                    emitSnackbar("Downloaded ${file.name}")
                    refreshLocalModels()
                    refreshMemoryStatus()
                    loadLocalModel(file.absolutePath)
                } else {
                    val error = result.exceptionOrNull()
                    if (error !is CancellationException) {
                        emitSnackbar("Download error: ${error?.localizedMessage ?: "Unknown error"}")
                    }
                    refreshLocalStorageStatus()
                }
            } finally {
                modelDownloadJob = null
            }
        }
    }

    fun downloadCustomGgufUrl(url: String, fileName: String) {
        if (isDownloadActive()) {
            emitSnackbar("Another model download is already in progress")
            return
        }
        val cleanUrl = LocalLlamaManager.normalizeDirectModelUrl(url)
        val inferredName = LocalLlamaManager.normalizeModelFileName(
            fileName = fileName.trim().ifBlank { cleanUrl.substringBefore('?').substringAfterLast('/') },
            urlHint = cleanUrl
        )
        emitSnackbar("Background download started: $inferredName")
        val serviceStarted = ModelDownloadForegroundService.enqueueDownload(
            context = application,
            url = cleanUrl,
            fileName = inferredName,
            modelId = null,
            minValidBytes = 1024L * 1024L
        )
        if (serviceStarted) return

        modelDownloadJob = scope.launch {
            try {
                val result = LocalLlamaManager.downloadFromUrl(
                    context = application,
                    url = cleanUrl,
                    fileName = inferredName
                )
                if (result.isSuccess) {
                    val file = result.getOrThrow()
                    settingsRepository.saveSelectedLocalModelPath(file.absolutePath)
                    emitSnackbar("Downloaded ${file.name}")
                    refreshLocalModels()
                    refreshMemoryStatus()
                    if (!LocalLlamaManager.isLoadedState.value) {
                        loadLocalModel(file.absolutePath)
                    }
                } else {
                    val error = result.exceptionOrNull()
                    if (error !is CancellationException) {
                        emitSnackbar("Download error: ${error?.localizedMessage ?: "Unknown error"}")
                    }
                    refreshLocalStorageStatus()
                }
            } finally {
                modelDownloadJob = null
            }
        }
    }

    fun addDatasetItem(prompt: String, response: String) {
        if (prompt.isBlank() || response.isBlank()) {
            emitSnackbar("Prompt and response cannot be empty")
            return
        }
        val item = FineTuneDatasetItem(prompt = prompt.trim(), response = response.trim())
        _fineTuneDataset.value = _fineTuneDataset.value + item
        emitSnackbar("Added training example")
    }

    fun removeDatasetItem(id: String) {
        _fineTuneDataset.value = _fineTuneDataset.value.filterNot { it.id == id }
        emitSnackbar("Removed training example")
    }

    fun resetDataset() {
        _fineTuneDataset.value = FineTuneEngine.sampleDataset
        emitSnackbar("Reset dataset to default examples")
    }

    fun startFineTuning(targetModelPath: String, config: FineTuneConfig) {
        if (fineTuneJob?.isActive == true) {
            emitSnackbar("Fine-tuning is already running")
            return
        }
        val dataset = _fineTuneDataset.value
        if (dataset.isEmpty()) {
            emitSnackbar("Add at least one training example to begin fine-tuning")
            return
        }
        val modelFile = File(targetModelPath)
        if (!modelFile.exists()) {
            emitSnackbar("Target model file not found. Load or select a model first.")
            return
        }

        fineTuneJob = scope.launch(Dispatchers.Default) {
            try {
                val unavailableMessage =
                    "On-device LoRA/QLoRA gradient training is not supported in this Android runtime (only local inference is real). " +
                        "Export your dataset (${dataset.size} pairs) to train with Unsloth / PEFT on a GPU, then import the resulting model."
                FineTuneEngine.updateState {
                    it.copy(
                        isTraining = false,
                        overallProgress = 0f,
                        epochProgress = 0f,
                        currentLoss = 0f,
                        bestLoss = Float.MAX_VALUE,
                        lossHistory = emptyList(),
                        statusText = "Real GPU training backend required",
                        error = unavailableMessage
                    )
                }
                emitSnackbar(unavailableMessage)
            } catch (e: CancellationException) {
                FineTuneEngine.updateState {
                    it.copy(isTraining = false, statusText = "Fine-tuning cancelled.")
                }
                throw e
            } catch (e: Exception) {
                FineTuneEngine.updateState {
                    it.copy(isTraining = false, error = e.localizedMessage ?: "Training unavailable", statusText = "Error")
                }
                emitSnackbar("Fine-tuning error: ${e.localizedMessage}")
            } finally {
                fineTuneJob = null
            }
        }
    }

    fun refreshSavedAdapters() {
        scope.launch(Dispatchers.IO) {
            FineTuneEngine.refreshAdapters(application)
        }
    }

    fun loadAdapter(adapter: FineTuneAdapterInfo) {
        FineTuneEngine.setActiveAdapter(adapter.filePath)
        if (adapter.lossHistory.isNotEmpty()) {
            FineTuneEngine.updateState {
                it.copy(
                    currentLoss = adapter.finalLoss,
                    bestLoss = adapter.lossHistory.minOrNull() ?: adapter.finalLoss,
                    lossHistory = adapter.lossHistory,
                    generatedAdapterPath = adapter.filePath,
                    statusText = "Loaded adapter: ${adapter.fileName}"
                )
            }
        }
        emitSnackbar("Activated adapter: ${adapter.fileName}")
    }

    fun clearActiveAdapter() {
        FineTuneEngine.setActiveAdapter(null)
        emitSnackbar("Cleared active LoRA adapter")
    }

    fun deleteAdapter(adapter: FineTuneAdapterInfo) {
        scope.launch(Dispatchers.IO) {
            val ok = FineTuneEngine.deleteAdapter(application, adapter.filePath)
            emitSnackbar(if (ok) "Deleted ${adapter.fileName}" else "Could not delete adapter")
        }
    }

    fun cancelFineTuning() {
        fineTuneJob?.cancel()
        fineTuneJob = null
        FineTuneEngine.updateState {
            it.copy(isTraining = false, statusText = "Training paused.")
        }
        emitSnackbar("Fine-tuning cancelled")
    }

    fun cancelModelDownload() {
        modelDownloadJob?.cancel()
        modelDownloadJob = null
        ModelDownloadForegroundService.cancelDownload(application)
        refreshLocalStorageStatus()
        emitSnackbar("Download paused (progress saved)")
    }
}
