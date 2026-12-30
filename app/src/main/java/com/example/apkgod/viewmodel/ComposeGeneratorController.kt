package com.example.apkgod.viewmodel

import com.example.apkgod.data.AiProvider
import com.example.apkgod.data.ComposeArchitectureStyle
import com.example.apkgod.data.ComposeBlueprintPreset
import com.example.apkgod.data.ComposeCodeGeneratorEngine
import com.example.apkgod.data.ComposeFeatureModule
import com.example.apkgod.data.ComposeGenUiState
import com.example.apkgod.data.GeneratedComposeStructure
import com.example.apkgod.data.MissingApiKeyException
import com.example.apkgod.data.ProviderType
import com.example.apkgod.data.isKeyAuthOrLimitError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ComposeGeneratorController(
    private val scope: CoroutineScope,
    private val createProvider: (systemInstruction: String) -> AiProvider,
    private val activeProviderInfo: () -> Pair<ProviderType, String>,
    private val onApplyFilesToWorkspace: (Map<String, String>, GeneratedComposeStructure, Boolean) -> Unit,
    private val onOpenFileInCode: (String) -> Unit,
    private val onEmitMessage: (String) -> Unit
) {
    private val _uiState = MutableStateFlow<ComposeGenUiState>(ComposeGenUiState.Idle)
    val uiState: StateFlow<ComposeGenUiState> = _uiState.asStateFlow()

    private val _ideaInput = MutableStateFlow("")
    val ideaInput: StateFlow<String> = _ideaInput.asStateFlow()

    private val _appNameInput = MutableStateFlow("")
    val appNameInput: StateFlow<String> = _appNameInput.asStateFlow()

    private val _packageNameInput = MutableStateFlow("com.example.composeapp")
    val packageNameInput: StateFlow<String> = _packageNameInput.asStateFlow()

    private val _selectedArchitecture = MutableStateFlow(ComposeArchitectureStyle.MVVM)
    val selectedArchitecture: StateFlow<ComposeArchitectureStyle> = _selectedArchitecture.asStateFlow()

    private val _selectedFeatures = MutableStateFlow(
        setOf(
            ComposeFeatureModule.MATERIAL3_THEME,
            ComposeFeatureModule.STATE_FLOW
        )
    )
    val selectedFeatures: StateFlow<Set<ComposeFeatureModule>> = _selectedFeatures.asStateFlow()

    private val _selectedFilePath = MutableStateFlow<String?>(null)
    val selectedFilePath: StateFlow<String?> = _selectedFilePath.asStateFlow()

    private val _refinementInput = MutableStateFlow("")
    val refinementInput: StateFlow<String> = _refinementInput.asStateFlow()

    private var generationJob: Job? = null
    private var timerJob: Job? = null

    fun updateIdea(value: String) {
        _ideaInput.value = value
    }

    fun updateAppName(value: String) {
        _appNameInput.value = value
        val slug = value.lowercase().replace(Regex("[^a-z0-9]"), "")
        if (slug.isNotBlank() && (_packageNameInput.value.isBlank() || _packageNameInput.value.startsWith("com.example."))) {
            _packageNameInput.value = ComposeCodeGeneratorEngine.sanitizePackageName("com.example.$slug")
        }
    }

    fun updatePackageName(value: String) {
        _packageNameInput.value = value
    }

    fun selectArchitecture(style: ComposeArchitectureStyle) {
        _selectedArchitecture.value = style
    }

    fun toggleFeature(feature: ComposeFeatureModule) {
        val current = _selectedFeatures.value
        _selectedFeatures.value = if (current.contains(feature)) {
            current - feature
        } else {
            current + feature
        }
    }

    fun updateRefinementInput(value: String) {
        _refinementInput.value = value
    }

    fun selectFile(path: String) {
        _selectedFilePath.value = path
    }

    fun applyPreset(preset: ComposeBlueprintPreset) {
        _ideaInput.value = preset.idea
        _appNameInput.value = preset.appName
        _packageNameInput.value = "com.example.${preset.packageSuffix}"
        _selectedArchitecture.value = preset.architecture
        _selectedFeatures.value = preset.features
    }

    fun generate(refinementOverride: String? = null) {
        val idea = _ideaInput.value.trim()
        if (idea.isBlank()) {
            onEmitMessage("Describe your app idea first.")
            return
        }

        val currentSuccess = _uiState.value as? ComposeGenUiState.Success
        val refinement = refinementOverride?.trim()?.takeIf { it.isNotBlank() }
        val isRefining = refinement != null && currentSuccess != null

        cancelGeneration()

        val targetAppName = _appNameInput.value.trim()
            .ifBlank { ComposeCodeGeneratorEngine.extractAppNameFallback(idea) }
        val targetPackage = ComposeCodeGeneratorEngine.sanitizePackageName(
            _packageNameInput.value.trim().ifBlank { "com.example.${targetAppName.lowercase()}" }
        )

        val (providerType, modelName) = activeProviderInfo()
        val systemInstruction = ComposeCodeGeneratorEngine.buildSystemInstruction()
        val userPrompt = ComposeCodeGeneratorEngine.buildUserPrompt(
            idea = idea,
            appName = targetAppName,
            packageName = targetPackage,
            architecture = _selectedArchitecture.value,
            features = _selectedFeatures.value,
            refinementInstruction = if (isRefining) refinement else null,
            existingFiles = if (isRefining) currentSuccess.structure.files else emptyList()
        )

        if (isRefining) {
            _refinementInput.value = ""
        }

        val startedAtMs = System.currentTimeMillis()
        val expectedOutputChars = when (_selectedArchitecture.value) {
            ComposeArchitectureStyle.SINGLE_SCREEN -> 4200
            ComposeArchitectureStyle.MVVM -> 7500
            ComposeArchitectureStyle.MULTI_SCREEN -> 10500
        }
        _uiState.value = ComposeGenUiState.Generating(
            stageLabel = if (isRefining) "Preparing refinement request…" else "Connecting to ${providerType.displayName}…",
            elapsedSeconds = 0,
            progressPercent = com.example.apkgod.data.AiProgressCalculator.STAGE_CONNECTING_PROVIDER
        )

        timerJob = scope.launch {
            var elapsed = 0
            while (true) {
                delay(1_000L)
                elapsed += 1
                var stillGenerating = false
                _uiState.update { cur ->
                    if (cur is ComposeGenUiState.Generating) {
                        stillGenerating = true
                        // Only updates the real elapsed clock — never fakes progressPercent or stages.
                        cur.copy(elapsedSeconds = elapsed)
                    } else {
                        cur
                    }
                }
                if (!stillGenerating) break
            }
        }

        generationJob = scope.launch {
            try {
                val rawResponse = withContext(Dispatchers.IO) {
                    val provider = createProvider(systemInstruction)
                    val buffer = StringBuilder()
                    var lastEmitMs = 0L
                    provider.streamMessage(userPrompt, emptyList()) { token ->
                        buffer.append(token)
                        val now = System.currentTimeMillis()
                        if (now - lastEmitMs > 180L) {
                            lastEmitMs = now
                            val totalChars = buffer.length
                            val snapshot = buffer.toString()
                            val tail = if (snapshot.length > 480) snapshot.takeLast(480) else snapshot
                            _uiState.update { cur ->
                                if (cur is ComposeGenUiState.Generating) {
                                    val nextPct = com.example.apkgod.data.AiProgressCalculator.streamingPercent(
                                        receivedChars = totalChars,
                                        expectedChars = expectedOutputChars,
                                        currentPercent = cur.progressPercent
                                    )
                                    cur.copy(
                                        stageLabel = "Streaming code… (${com.example.apkgod.data.AiProgressCalculator.formatBytes(totalChars)})",
                                        progressPercent = nextPct,
                                        receivedChars = totalChars,
                                        estimatedTokens = (totalChars / 4).coerceAtLeast(1),
                                        partialPreview = tail
                                    )
                                } else {
                                    cur
                                }
                            }
                        }
                    }
                    buffer.toString()
                }

                val curBeforeParse = _uiState.value as? ComposeGenUiState.Generating
                _uiState.value = ComposeGenUiState.Generating(
                    stageLabel = "Parsing generated Kotlin & Gradle files…",
                    elapsedSeconds = curBeforeParse?.elapsedSeconds ?: 0,
                    progressPercent = com.example.apkgod.data.AiProgressCalculator.STAGE_PARSING_RESPONSE,
                    receivedChars = rawResponse.length,
                    estimatedTokens = (rawResponse.length / 4).coerceAtLeast(1),
                    partialPreview = rawResponse.takeLast(480)
                )

                val includeRoom = _selectedFeatures.value.contains(ComposeFeatureModule.ROOM_DATABASE) ||
                    com.example.apkgod.data.RoomSchemaGenerator.isRoomRequestedInPrompt(idea)
                val parsed = withContext(Dispatchers.Default) {
                    ComposeCodeGeneratorEngine.parseResponse(
                        rawResponse = rawResponse,
                        fallbackAppName = targetAppName,
                        fallbackPackageName = targetPackage,
                        includeRoomDatabase = includeRoom,
                        ideaHint = idea
                    )
                }

                timerJob?.cancel()
                val durationSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).toInt().coerceAtLeast(1)

                if (parsed == null || parsed.files.isEmpty()) {
                    _uiState.value = ComposeGenUiState.Error(
                        message = "The model returned a response that could not be parsed into Jetpack Compose source files. Try again or switch to a stronger coding model.",
                        isMissingApiKey = false,
                        rawOutput = rawResponse.take(2_000)
                    )
                } else {
                    val preferredPath = parsed.files.firstOrNull {
                        it.fileName.equals("MainActivity.kt", ignoreCase = true)
                    }?.path ?: parsed.files.first().path
                    _selectedFilePath.value = preferredPath
                    _uiState.value = ComposeGenUiState.Success(
                        structure = parsed,
                        providerName = providerType.displayName,
                        modelName = modelName,
                        durationSeconds = durationSec,
                        appliedToWorkspace = false
                    )
                    onEmitMessage("Generated ${parsed.files.size} Jetpack Compose files for ${parsed.appName}.")
                }
            } catch (_: CancellationException) {
                timerJob?.cancel()
                if (_uiState.value is ComposeGenUiState.Generating) {
                    _uiState.value = ComposeGenUiState.Idle
                }
            } catch (e: Throwable) {
                timerJob?.cancel()
                val msg = e.message?.takeIf { it.isNotBlank() } ?: "Code generation failed. Please try again."
                val missingKey = e is MissingApiKeyException ||
                    msg.contains("api key is missing", ignoreCase = true) ||
                    msg.contains("please add your api key", ignoreCase = true) ||
                    (providerType != ProviderType.LOCAL && e.isKeyAuthOrLimitError() && msg.contains("invalid", ignoreCase = true))
                _uiState.value = ComposeGenUiState.Error(
                    message = if (missingKey) {
                        "API key needed for ${providerType.displayName}. Open Settings to add your key or switch to a Local LLM."
                    } else {
                        msg
                    },
                    isMissingApiKey = missingKey
                )
            }
        }
    }

    fun cancelGeneration() {
        generationJob?.cancel()
        generationJob = null
        timerJob?.cancel()
        timerJob = null
        if (_uiState.value is ComposeGenUiState.Generating) {
            _uiState.value = ComposeGenUiState.Idle
        }
    }

    fun applyToWorkspace(openCodeAfter: Boolean = false) {
        val current = _uiState.value as? ComposeGenUiState.Success ?: return
        onApplyFilesToWorkspace(current.structure.filesAsMap, current.structure, openCodeAfter)
        _uiState.value = current.copy(appliedToWorkspace = true)
    }

    fun openSelectedFileInCode() {
        val current = _uiState.value as? ComposeGenUiState.Success ?: return
        val targetPath = _selectedFilePath.value
            ?: current.structure.files.firstOrNull()?.path
            ?: return
        if (!current.appliedToWorkspace) {
            onApplyFilesToWorkspace(current.structure.filesAsMap, current.structure, false)
            _uiState.value = current.copy(appliedToWorkspace = true)
        }
        onOpenFileInCode(targetPath)
    }

    fun clearResult() {
        cancelGeneration()
        _uiState.value = ComposeGenUiState.Idle
        _selectedFilePath.value = null
        _refinementInput.value = ""
    }
}
