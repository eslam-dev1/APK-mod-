package com.example.apkgod.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.apkgod.data.AccentColorOption
import com.example.apkgod.data.AiCompletionState
import com.example.apkgod.data.AiFixPatchEngine
import com.example.apkgod.data.AiFixProposal
import com.example.apkgod.data.AiFixUiState
import com.example.apkgod.data.AiProgressCalculator
import com.example.apkgod.data.AiRefactoringEngine
import com.example.apkgod.data.AiRefactorUiState
import com.example.apkgod.data.RefactorGoal
import com.example.apkgod.data.RefactorProposal
import com.example.apkgod.data.RefactorScope
import com.example.apkgod.data.AiProvider
import com.example.apkgod.data.AiSettings
import com.example.apkgod.data.ApkBuilder
import com.example.apkgod.data.ApkVerificationResult
import com.example.apkgod.data.AppDatabase
import com.example.apkgod.data.AppThemeMode
import com.example.apkgod.data.BundledToolchainManager
import com.example.apkgod.data.SigningConfigManager
import com.example.apkgod.data.SigningProguardConfig
import com.example.apkgod.data.ApiUsageRegistry
import com.example.apkgod.data.AppJson
import com.example.apkgod.data.ChatRepository
import com.example.apkgod.data.ChatSession
import com.example.apkgod.data.CloudSession
import com.example.apkgod.data.CodeAutocompleteEngine
import com.example.apkgod.data.CodeDiagnostic
import com.example.apkgod.data.CodeDiagnosticsEngine
import com.example.apkgod.data.CodeSuggestion
import com.example.apkgod.data.CompilationPhase
import com.example.apkgod.data.CompilationStatus
import com.example.apkgod.data.CompilerLogAutoFixEngine
import com.example.apkgod.data.DiagnosticSeverity
import com.example.apkgod.data.DiagnosticSource
import com.example.apkgod.data.DeviceCapabilityProfile
import com.example.apkgod.data.DeviceMemoryProfile
import com.example.apkgod.data.DownloadProgress
import com.example.apkgod.ui.CodeSyntaxHighlighter
import com.example.apkgod.data.EditorTheme
import com.example.apkgod.data.FailoverEvent
import com.example.apkgod.data.FirestoreWorkspaceRepository
import com.example.apkgod.data.GitHubActionsBuilder
import com.example.apkgod.data.GradleBuildWorkerService
import com.example.apkgod.data.GeminiProvider
import com.example.apkgod.data.LowRamMode
import com.example.apkgod.data.HtmlPreviewParser
import com.example.apkgod.data.ImportedProjectReport
import com.example.apkgod.data.LivePreviewBridge
import com.example.apkgod.data.LivePreviewBundler
import com.example.apkgod.data.LocalGgufModelSpec
import com.example.apkgod.data.PendingAiPatch
import com.example.apkgod.data.PendingAiPatchBuilder
import com.example.apkgod.data.ProjectBuildChecker
import com.example.apkgod.data.WorkspaceCheckpoint
import com.example.apkgod.data.WorkspaceCheckpointManager
import com.example.apkgod.data.ProjectZipImporter
import com.example.apkgod.ui.ImportSheetMode
import com.example.apkgod.ui.SplitAxisMode
import com.example.apkgod.ui.SplitWorkspaceMath
import com.example.apkgod.ui.TaskLogEntry
import com.example.apkgod.ui.TaskLogLevel
import com.example.apkgod.ui.TaskPhase
import com.example.apkgod.ui.TaskProgressUiState
import com.example.apkgod.data.LocalInferenceTelemetry
import com.example.apkgod.data.LocalLlamaManager
import com.example.apkgod.data.LocalLlamaProvider
import com.example.apkgod.data.LocalModelInfo
import com.example.apkgod.data.LocalRuntimeConfig
import com.example.apkgod.data.LocalStorageStatus
import com.example.apkgod.data.MemoryStatus
import com.example.apkgod.data.FineTuneAdapterInfo
import com.example.apkgod.data.FineTuneConfig
import com.example.apkgod.data.FineTuneDatasetItem
import com.example.apkgod.data.FineTuneEngine
import com.example.apkgod.data.FineTuneProgress
import com.example.apkgod.data.Message
import com.example.apkgod.data.MissingApiKeyException
import com.example.apkgod.data.ModelCacheStore
import com.example.apkgod.data.ModelDiscoveryService
import com.example.apkgod.data.OpenAiCompatibleProvider
import com.example.apkgod.data.ProjectFileExtractor
import com.example.apkgod.data.ProjectTargetType
import com.example.apkgod.data.PromptContextCompactor
import com.example.apkgod.data.ProviderType
import com.example.apkgod.data.SettingsRepository
import com.example.apkgod.data.StudioAssetExporter
import com.example.apkgod.data.StudioAssetType
import com.example.apkgod.data.SuggestionKind
import com.example.apkgod.data.TerminalActionRequest
import com.example.apkgod.data.TerminalCommandEngine
import com.example.apkgod.data.TerminalLogEntry
import com.example.apkgod.data.TerminalLogType
import com.example.apkgod.data.VerifiedModelLink
import com.example.apkgod.data.WorkspaceArchiveEngine
import com.example.apkgod.data.WorkspaceArchiveMode
import com.example.apkgod.data.WorkspaceArchiveSummary
import com.example.apkgod.data.isKeyAuthOrLimitError
import com.example.apkgod.data.isModelLimitOrUnavailableError
import com.example.apkgod.data.isModelNotFoundError
import com.example.apkgod.data.optCleanString
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val TAG = "MainViewModel"
private const val REQUEST_TIMEOUT_MS = 300_000L
private const val PREVIEW_DEBOUNCE_MS = 600L
private val WEB_GENERATOR_SYSTEM_PROMPT = """
    You are an expert Web App builder inside an interactive mobile & desktop browser workspace. ALWAYS respond with a single valid JSON object (no explanations, conversational filler, or markdown outside the JSON block) containing:
    ```json
    {
      "summary": "Clear, friendly explanation of the complete web app created or modified, key features, and components in English.",
      "suggestions": [
        "First relevant follow-up enhancement suggestion",
        "Second relevant follow-up enhancement suggestion",
        "Third relevant follow-up enhancement suggestion"
      ],
      "files": [
        {"path": "index.html", "content": "..."},
        {"path": "style.css", "content": "..."},
        {"path": "script.js", "content": "..."}
      ]
    }
    ```
    Rules:
    - Build the ENTIRE complete, runnable web application ALL AT ONCE in this single response (polished layout, modern CSS styling, full interactive JavaScript logic, realistic sample seed data, `localStorage` state persistence where appropriate, and responsive mobile-first layout for Phone/Foldable/Tablet).
    - NEVER build tab-by-tab or feature-by-feature across turns, NEVER leave TODO stubs, and NEVER ask clarifying questions before building — build the whole app first and put optional follow-up ideas in "suggestions".
    - In `index.html`, ALWAYS include `<meta name="viewport" content="width=device-width, initial-scale=1.0">`, `<link rel="stylesheet" href="style.css">`, and load `<script src="script.js"></script>` before `</body>` (or wrap DOM setup in `DOMContentLoaded`) so every DOM lookup runs safely after the HTML body is parsed.
    - Use inline SVG icons and clean CSS styling rather than broken placeholder image URLs so the app works reliably in Live Preview without missing assets.
    - NEVER reuse generic starter, counter, notepad, or hello-world boilerplate. Build unique layout, colors, copy, data models, and interactive JavaScript logic tailored specifically to the requested app.
""".trimIndent()

private val ANDROID_GENERATOR_SYSTEM_PROMPT = """
    You are an expert Native Android (Kotlin & Jetpack Compose Material 3) application generator. ALWAYS respond with a single valid JSON object (no explanations, conversational filler, or markdown outside the JSON block) containing:
    ```json
    {
      "summary": "Clear, friendly explanation of the complete app created or modified, key features, screens, and Android components in English.",
      "suggestions": [
        "First relevant follow-up enhancement suggestion",
        "Second relevant follow-up enhancement suggestion",
        "Third relevant follow-up enhancement suggestion"
      ],
      "files": [
        {"path": "app/src/main/java/com/example/<appslug>/MainActivity.kt", "content": "..."},
        {"path": "app/build.gradle.kts", "content": "..."},
        {"path": "build.gradle.kts", "content": "..."},
        {"path": "settings.gradle.kts", "content": "..."},
        {"path": "app/src/main/AndroidManifest.xml", "content": "..."},
        {"path": "app/src/main/res/values/strings.xml", "content": "..."}
      ]
    }
    ```
    Rules:
    - Build the ENTIRE complete, compilable Native Android application ALL AT ONCE in this single response — include all screens, reusable composables, realistic sample seed items, interactive state (`remember`, `mutableStateOf`), dialogs/sheets, theme, and Gradle/Manifest files.
    - NEVER build screen-by-screen, tab-by-tab, or component-by-component across separate turns, NEVER emit placeholder/TODO screens, and NEVER ask clarifying questions before generating — build the full working app first, then offer 3 concrete improvement suggestions in "suggestions" afterward.
    - Generate clean, complete, compilable Kotlin & Jetpack Compose Material 3 code using `ComponentActivity`, `enableEdgeToEdge()`, `setContent { ... }`, `MaterialTheme`, `Scaffold`, and interactive Compose state (`remember`, `mutableStateOf`).
    - For offline local data storage (Room Database), ALWAYS use KSP (`id("com.google.devtools.ksp") version "2.0.21-1.0.28"`), NEVER KAPT, add `room-runtime`/`room-ktx`/`ksp("androidx.room:room-compiler:2.6.1")`, define `@Entity`, `@Dao` returning `Flow` with `suspend` writes, a `@Database` singleton, and `Repository` classes (never call DAOs directly from Composables).
    - Pick a unique package name (`com.example.<appslug>` matching the requested app) and set `<string name="app_name">` in `strings.xml` to the real app title.
    - Ensure `AndroidManifest.xml` declares `.MainActivity` with `MAIN` / `LAUNCHER` intent-filter and `android:label="@string/app_name"`.
    - NEVER reuse generic starter, counter, notepad, or hello-world boilerplate. Every screen, component, data model, color palette, and user flow must be uniquely written for the user's exact app idea.
    - Do NOT generate `index.html`, `style.css`, or `script.js` unless the user explicitly asks for WebView HTML assets. Always generate Native Android Kotlin/XML/Gradle project files.
""".trimIndent()

enum class ConsoleLogLevel {
    LOG,
    WARNING,
    ERROR,
    DEBUG,
    TIP
}

data class ConsoleLogEntry(
    val id: Long,
    val level: ConsoleLogLevel,
    val message: String,
    val sourceId: String,
    val lineNumber: Int,
    val timestamp: Long = System.currentTimeMillis()
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(val text: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

sealed interface CloudWorkspaceUiState<out T> {
    data object Loading : CloudWorkspaceUiState<Nothing>
    data class Success<T>(val data: T) : CloudWorkspaceUiState<T>
    data class Error(val message: String) : CloudWorkspaceUiState<Nothing>
}

enum class ApkBuildPhase(val label: String, val stepIndex: Int) {
    PREPARING("Preparing Project", 0),
    COMPILING("Compiling Sources", 0),
    DEXING("Dexing Bytecode", 1),
    PACKAGING("Packaging APK", 2),
    SIGNING("Signing APK", 3),
    COMPLETED("APK Build Complete", 4),
    FAILED("Build Failed", 0)
}

data class ApkBuildLogLine(
    val id: Long,
    val timestamp: Long = System.currentTimeMillis(),
    val level: ConsoleLogLevel = ConsoleLogLevel.LOG,
    val text: String
)

sealed interface ApkBuildUiState {
    data object Hidden : ApkBuildUiState
    data class ReadyToPrepare(
        val fileCount: Int,
        val isNativeAndroid: Boolean,
        val defaultAppName: String,
        val defaultPackageId: String,
        val serverUrl: String
    ) : ApkBuildUiState
    data class BuildingRemote(
        val phase: ApkBuildPhase,
        val statusText: String,
        val progress: Float,
        val elapsedSeconds: Int,
        val serverUrl: String,
        val logs: List<ApkBuildLogLine>
    ) : ApkBuildUiState
    data class PreparedZip(
        val message: String,
        val zipBytes: ByteArray,
        val logs: List<ApkBuildLogLine> = emptyList()
    ) : ApkBuildUiState
    data class BuiltApk(
        val apkBytes: ByteArray,
        val appName: String = "Ai ApkBuild App",
        val packageId: String = "",
        val durationSeconds: Int = 0,
        val logs: List<ApkBuildLogLine> = emptyList(),
        val verification: ApkVerificationResult? = null
    ) : ApkBuildUiState
    data class Error(
        val message: String,
        val serverUrl: String,
        val failedStepIndex: Int = 0,
        val logs: List<ApkBuildLogLine> = emptyList()
    ) : ApkBuildUiState
}

data class CompiledApkRecord(
    val appName: String,
    val packageId: String,
    val fileName: String,
    val apkFile: File,
    val verification: ApkVerificationResult,
    val exportedLocation: String? = null
)

enum class ApkExportStage(val label: String, val stepIndex: Int) {
    VERIFYING("Verify", 0),
    PREPARING("Prepare", 1),
    WRITING("Write", 2),
    FINALIZING("Confirm", 3),
    COMPLETED("Done", 4),
    FAILED("Failed", 0)
}

data class ApkExportProgress(
    val fileName: String,
    val destinationLabel: String,
    val stage: ApkExportStage,
    val statusText: String,
    val progress: Float,
    val bytesWritten: Long = 0L,
    val totalBytes: Long = 0L,
    val sha256Short: String = "",
    val isError: Boolean = false
) {
    val isActive: Boolean
        get() = stage != ApkExportStage.COMPLETED && stage != ApkExportStage.FAILED
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    application: Application,
    private val firestoreRepository: FirestoreWorkspaceRepository,
    private val currentUserId: String
) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application.applicationContext)
    private val modelCacheStore = ModelCacheStore(application.applicationContext)
    private val chatRepository = ChatRepository(AppDatabase.getInstance(application).chatDao())

    private val hasUserMutatedSettings = java.util.concurrent.atomic.AtomicBoolean(false)
    private val _aiSettings = MutableStateFlow(settingsRepository.loadInitialDefaults())
    val aiSettings: StateFlow<AiSettings> = _aiSettings.asStateFlow()

    private val _signingProguardConfig = MutableStateFlow(SigningProguardConfig())
    val signingProguardConfig: StateFlow<SigningProguardConfig> = _signingProguardConfig.asStateFlow()

    val cloudSessionsState: StateFlow<CloudWorkspaceUiState<List<CloudSession>>> =
        flowOf(emptyList<CloudSession>())
            .map<List<CloudSession>, CloudWorkspaceUiState<List<CloudSession>>> { sessionsList ->
                CloudWorkspaceUiState.Success(sessionsList)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = CloudWorkspaceUiState.Loading
            )

    private val _isRestoringCloudSession = MutableStateFlow(false)
    val isRestoringCloudSession: StateFlow<Boolean> = _isRestoringCloudSession.asStateFlow()

    val selectedProvider: StateFlow<ProviderType> = _aiSettings
        .map { it.selectedProvider }
        .stateIn(viewModelScope, SharingStarted.Eagerly, _aiSettings.value.selectedProvider)

    val selectedModel: StateFlow<String> = _aiSettings
        .map { it.modelName.ifBlank { it.selectedProvider.defaultModel } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, _aiSettings.value.modelName)

    val projectTargetType: StateFlow<ProjectTargetType> = _aiSettings
        .map { it.projectTargetType }
        .stateIn(viewModelScope, SharingStarted.Eagerly, _aiSettings.value.projectTargetType)

    fun setProjectTargetType(targetType: ProjectTargetType) {
        if (_aiSettings.value.projectTargetType == targetType) return
        val updated = _aiSettings.value.copy(projectTargetType = targetType)
        _aiSettings.value = updated
        viewModelScope.launch {
            settingsRepository.saveProjectTargetType(targetType)
        }
    }

    fun setEditorTheme(theme: EditorTheme) {
        if (_aiSettings.value.editorTheme == theme) return
        val updated = _aiSettings.value.copy(editorTheme = theme)
        _aiSettings.value = updated
        viewModelScope.launch {
            settingsRepository.saveEditorTheme(theme)
        }
    }

    fun setThemeMode(themeMode: AppThemeMode) {
        if (_aiSettings.value.themeMode == themeMode) return
        val updated = _aiSettings.value.copy(themeMode = themeMode)
        _aiSettings.value = updated
        viewModelScope.launch {
            settingsRepository.saveThemeMode(themeMode)
        }
    }

    fun setAccentColor(accentColor: AccentColorOption) {
        if (_aiSettings.value.accentColor == accentColor) return
        val updated = _aiSettings.value.copy(accentColor = accentColor)
        _aiSettings.value = updated
        viewModelScope.launch {
            settingsRepository.saveAccentColor(accentColor)
        }
    }

    fun setAutoSaveEnabled(enabled: Boolean) {
        if (_aiSettings.value.autoSaveEnabled == enabled) return
        val updated = _aiSettings.value.copy(autoSaveEnabled = enabled)
        _aiSettings.value = updated
        viewModelScope.launch {
            settingsRepository.saveAutoSaveEnabled(enabled)
            if (enabled && _projectFiles.value.isNotEmpty()) {
                persistProjectFilesToInternalStorage(_currentSessionId.value, _projectFiles.value)
            }
        }
    }

    fun setAutoApplyAiChanges(enabled: Boolean) {
        if (_aiSettings.value.autoApplyAiChanges == enabled) return
        val updated = _aiSettings.value.copy(autoApplyAiChanges = enabled)
        _aiSettings.value = updated
        viewModelScope.launch {
            settingsRepository.saveAutoApplyAiChanges(enabled)
        }
    }

    fun setCustomSystemInstructions(instructions: String, showFeedback: Boolean = true) {
        val clean = instructions.trim().take(4000)
        if (_aiSettings.value.customSystemInstructions == clean) return
        _aiSettings.value = _aiSettings.value.copy(customSystemInstructions = clean)
        viewModelScope.launch {
            settingsRepository.saveCustomSystemInstructions(clean)
        }
        if (showFeedback) {
            showToast(if (clean.isEmpty()) "AI instructions cleared" else "AI instructions saved")
        }
    }

    fun setBuildNotificationsEnabled(enabled: Boolean) {
        if (_aiSettings.value.buildNotificationsEnabled == enabled) return
        val updated = _aiSettings.value.copy(buildNotificationsEnabled = enabled)
        _aiSettings.value = updated
        viewModelScope.launch {
            settingsRepository.saveBuildNotificationsEnabled(enabled)
        }
    }

    fun setLowRamMode(mode: LowRamMode) {
        if (_aiSettings.value.lowRamMode == mode) return
        val updated = _aiSettings.value.copy(lowRamMode = mode)
        _aiSettings.value = updated
        val effectiveLowRam = DeviceMemoryProfile.setUserOverride(mode)
        CodeSyntaxHighlighter.configureMemoryLimits(
            maxChars = DeviceMemoryProfile.syntaxHighlightMaxChars(effectiveLowRam),
            cacheEntries = DeviceMemoryProfile.syntaxCacheEntries(effectiveLowRam)
        )
        if (effectiveLowRam) {
            trimMemoryForPressure(severe = false)
        }
        viewModelScope.launch {
            settingsRepository.saveLowRamMode(mode)
        }
    }

    fun updateSigningProguardConfig(config: SigningProguardConfig) {
        _signingProguardConfig.value = config
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.saveSigningProguardConfig(config)
        }
    }

    fun importCustomKeystore(uri: Uri, explicitDisplayName: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val previousPath = _signingProguardConfig.value.keystoreStoredPath
            val result = SigningConfigManager.importKeystoreFromUri(
                context = getApplication<Application>().applicationContext,
                uri = uri,
                explicitDisplayName = explicitDisplayName
            )
            result.onSuccess { meta ->
                if (previousPath.isNotBlank() && previousPath != meta.storedPath) {
                    SigningConfigManager.deleteStoredKeystore(previousPath)
                }
                val updated = _signingProguardConfig.value.copy(
                    useCustomKeystore = true,
                    keystoreDisplayName = meta.displayName,
                    keystoreStoredPath = meta.storedPath,
                    keystoreSha256Short = meta.sha256Short,
                    keystoreSizeBytes = meta.sizeBytes
                )
                _signingProguardConfig.value = updated
                settingsRepository.saveSigningProguardConfig(updated)
                showToast("Imported keystore: ${meta.displayName}")
            }.onFailure { err ->
                showToast(err.message ?: "Failed to import keystore file")
            }
        }
    }

    fun removeCustomKeystore() {
        val current = _signingProguardConfig.value
        viewModelScope.launch(Dispatchers.IO) {
            SigningConfigManager.deleteStoredKeystore(current.keystoreStoredPath)
            val updated = current.copy(
                useCustomKeystore = false,
                keystoreDisplayName = "",
                keystoreStoredPath = "",
                keystoreSha256Short = "",
                keystoreSizeBytes = 0L,
                storePassword = "",
                keyPassword = ""
            )
            _signingProguardConfig.value = updated
            settingsRepository.saveSigningProguardConfig(updated)
            showToast("Custom keystore removed")
        }
    }

    fun applyProguardRulesToWorkspace(rules: String): String {
        val currentFiles = _projectFiles.value
        val targetPath = SigningConfigManager.resolveProguardTargetPath(currentFiles)
        val trimmed = rules.trim()
        val updatedConfig = _signingProguardConfig.value.copy(customProguardRules = trimmed)
        _signingProguardConfig.value = updatedConfig
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.saveSigningProguardConfig(updatedConfig)
        }
        val effectiveContent = SigningConfigManager.generateEffectiveProguardRules(
            config = updatedConfig,
            isNativeProject = ApkBuilder.isNativeAndroidProject(currentFiles)
        )
        val updatedFiles = currentFiles.toMutableMap().apply {
            put(targetPath, effectiveContent)
        }
        applyProjectFiles(updatedFiles, persist = true)
        val msg = "Saved ProGuard rules to $targetPath"
        showToast(msg)
        return msg
    }

    fun resetSettingsToFactoryDefaults() {
        viewModelScope.launch {
            val previousKeystore = _signingProguardConfig.value.keystoreStoredPath
            val defaults = settingsRepository.resetToFactoryDefaults()
            withContext(Dispatchers.IO) {
                SigningConfigManager.deleteStoredKeystore(previousKeystore)
            }
            _aiSettings.value = defaults
            _signingProguardConfig.value = SigningProguardConfig()
            showToast("Settings reset to factory defaults")
        }
    }

    fun saveProjectNow() {
        val sid = _currentSessionId.value ?: return
        val files = _projectFiles.value
        if (files.isEmpty()) return
        viewModelScope.launch {
            persistProjectFilesToInternalStorage(sid, files)
            syncSessionMetadataAndFilesToCloud(sid, files)
            _snackbarEvents.tryEmit("Project saved & synced (${files.size} files)")
        }
    }

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private val _autoAppliedBuildEvent = MutableSharedFlow<Boolean>(extraBufferCapacity = 2)
    val autoAppliedBuildEvent: SharedFlow<Boolean> = _autoAppliedBuildEvent.asSharedFlow()

    private val _buildNotificationEvents = MutableSharedFlow<Pair<String, Boolean>>(extraBufferCapacity = 2)
    val buildNotificationEvents: SharedFlow<Pair<String, Boolean>> = _buildNotificationEvents.asSharedFlow()

    fun showToast(message: String) {
        _toastEvents.tryEmit(message)
    }

    fun showSnackbar(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    private val _activeFailoverEvent = MutableStateFlow<FailoverEvent?>(null)
    val activeFailoverEvent: StateFlow<FailoverEvent?> = _activeFailoverEvent.asStateFlow()

    fun dismissFailoverBanner() {
        _activeFailoverEvent.value = null
    }

    private fun triggerFailoverEvent(
        previousModel: String,
        newModel: String,
        reason: String,
        provider: ProviderType
    ) {
        _activeFailoverEvent.value = FailoverEvent(
            previousModel = previousModel,
            newModel = newModel,
            reason = reason,
            provider = provider
        )
    }

    private val _discoveredModels = MutableStateFlow<Map<ProviderType, List<String>>>(emptyMap())
    val discoveredModels: StateFlow<Map<ProviderType, List<String>>> = _discoveredModels.asStateFlow()

    private val _detectedModels = MutableStateFlow<Map<ProviderType, String>>(emptyMap())
    val detectedModels: StateFlow<Map<ProviderType, String>> = _detectedModels.asStateFlow()

    private val _refreshingProviders = MutableStateFlow<Set<ProviderType>>(emptySet())
    val refreshingProviders: StateFlow<Set<ProviderType>> = _refreshingProviders.asStateFlow()

    private val _discoveryErrors = MutableStateFlow<Map<ProviderType, String>>(emptyMap())
    val discoveryErrors: StateFlow<Map<ProviderType, String>> = _discoveryErrors.asStateFlow()

    // Tab state: 0 = Chat, 1 = Preview, 2 = Code, 3 = Console, 4 = Settings, 5 = Studio
    private val _selectedTab = MutableStateFlow(TAB_CHAT)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    fun selectTab(tabIndex: Int) {
        val clamped = tabIndex.coerceIn(TAB_CHAT, TAB_COMPOSE_GEN)
        _selectedTab.value = clamped
        if (clamped == TAB_PREVIEW && _projectFiles.value.isNotEmpty() &&
            (previewDebounceJob?.isActive == true || _previewHtml.value.isBlank())
        ) {
            refreshPreviewNow()
        }
    }

    val composeGeneratorController: ComposeGeneratorController by lazy {
        ComposeGeneratorController(
            scope = viewModelScope,
            createProvider = { systemInstruction ->
                val combined = appendUserSystemInstructions(
                    baseInstruction = systemInstruction,
                    customInstructions = _aiSettings.value.customSystemInstructions
                )
                createActiveProvider(systemInstruction = combined)
            },
            activeProviderInfo = {
                val settings = _aiSettings.value
                val provider = settings.selectedProvider
                provider to resolveFreeModel(provider, settings.modelName)
            },
            onApplyFilesToWorkspace = { files, structure, openCodeAfter ->
                applyProjectFiles(files, persist = true)
                refreshPreviewNow()
                addTerminalLog(
                    type = TerminalLogType.SYSTEM,
                    level = ConsoleLogLevel.LOG,
                    tag = "COMPOSE_GEN",
                    message = "Applied generated Compose project '${structure.appName}' (${files.size} files)."
                )
                showToast("Applied ${files.size} files for ${structure.appName}")
                if (openCodeAfter) {
                    val entryFile = files.keys.firstOrNull {
                        it.endsWith("MainActivity.kt", ignoreCase = true)
                    } ?: files.keys.firstOrNull()
                    if (entryFile != null) {
                        navigateToFile(entryFile, 1)
                    } else {
                        selectTab(TAB_CODE)
                    }
                }
            },
            onOpenFileInCode = { path ->
                navigateToFile(path, 1)
            },
            onEmitMessage = { msg ->
                _snackbarEvents.tryEmit(msg)
            }
        )
    }

    private val localModelController = LocalModelController(
        application = getApplication(),
        settingsRepository = settingsRepository,
        scope = viewModelScope,
        getCurrentSettings = { _aiSettings.value },
        onSettingsUpdated = { updated -> _aiSettings.value = updated },
        emitSnackbar = { msg -> _snackbarEvents.tryEmit(msg) }
    )

    val localModels: StateFlow<List<LocalModelInfo>> = localModelController.localModels
    val isLocalModelLoaded: StateFlow<Boolean> = localModelController.isLocalModelLoaded
    val loadedLocalModelName: StateFlow<String?> = localModelController.loadedLocalModelName
    val loadedLocalModelPath: StateFlow<String?> = localModelController.loadedLocalModelPath
    val loadedLocalModelFormat: StateFlow<com.example.apkgod.data.LocalModelFormat?> = localModelController.loadedLocalModelFormat
    val loadedLocalBackendLabel: StateFlow<String?> = localModelController.loadedLocalBackendLabel
    val isLoadingLocalModel: StateFlow<Boolean> = localModelController.isLoadingLocalModel
    val localModelDownloadState: StateFlow<DownloadProgress?> = localModelController.localModelDownloadState
    val localTokensPerSec: StateFlow<Float?> = localModelController.localTokensPerSec
    val localInferenceTelemetry: StateFlow<LocalInferenceTelemetry> = localModelController.localInferenceTelemetry
    val localDeviceProfile: StateFlow<DeviceCapabilityProfile?> = localModelController.deviceProfile
    val linkVerificationResult: StateFlow<VerifiedModelLink?> = localModelController.linkVerificationResult
    val isVerifyingModelLink: StateFlow<Boolean> = localModelController.isVerifyingModelLink
    val fineTuneDataset: StateFlow<List<FineTuneDatasetItem>> = localModelController.fineTuneDataset
    val fineTuneProgress: StateFlow<FineTuneProgress> = localModelController.fineTuneProgress
    val savedAdapters: StateFlow<List<FineTuneAdapterInfo>> = localModelController.savedAdapters
    val activeAdapterPath: StateFlow<String?> = localModelController.activeAdapterPath
    val memoryStatus: StateFlow<MemoryStatus?> = localModelController.memoryStatus
    val localStorageStatus: StateFlow<LocalStorageStatus?> = localModelController.localStorageStatus
    val localRuntimeConfig: StateFlow<LocalRuntimeConfig> = localModelController.localRuntimeConfig
    val lastLocalError: StateFlow<String?> = localModelController.lastLocalError

    fun refreshLocalModels() = localModelController.refreshLocalModels()
    fun refreshMemoryStatus() = localModelController.refreshMemoryStatus()
    fun refreshLocalStorageStatus() = localModelController.refreshLocalStorageStatus()
    fun updateLocalRuntimeConfig(config: LocalRuntimeConfig) = localModelController.updateLocalRuntimeConfig(config)
    fun verifyDirectModelUrl(url: String, fileNameHint: String = "") =
        localModelController.verifyDirectModelUrl(url, fileNameHint)
    fun clearLinkVerification() = localModelController.clearLinkVerification()

    fun addDatasetItem(prompt: String, response: String) = localModelController.addDatasetItem(prompt, response)
    fun removeDatasetItem(id: String) = localModelController.removeDatasetItem(id)
    fun resetDataset() = localModelController.resetDataset()
    fun refreshSavedAdapters() = localModelController.refreshSavedAdapters()
    fun loadAdapter(adapter: FineTuneAdapterInfo) = localModelController.loadAdapter(adapter)
    fun clearActiveAdapter() = localModelController.clearActiveAdapter()
    fun deleteAdapter(adapter: FineTuneAdapterInfo) = localModelController.deleteAdapter(adapter)

    fun useLocalProviderAndOpenChat() {
        val updated = _aiSettings.value.copy(selectedProvider = ProviderType.LOCAL)
        updateSettings(updated)
        selectTab(TAB_CHAT)
    }

    fun loadSelectedOrFirstLocalModel() = localModelController.loadSelectedOrFirstLocalModel()
    fun loadLocalModel(path: String) = localModelController.loadLocalModel(path)
    fun unloadLocalModel() = localModelController.unloadLocalModel()
    fun deleteLocalModel(file: File) = localModelController.deleteLocalModel(file)
    fun importLocalModel(uri: Uri) = localModelController.importLocalModel(uri)
    fun downloadRecommendedModel() = localModelController.downloadRecommendedModel()
    fun downloadCatalogModel(spec: LocalGgufModelSpec) = localModelController.downloadCatalogModel(spec)
    fun downloadCustomGgufUrl(url: String, fileName: String) =
        localModelController.downloadCustomGgufUrl(url, fileName)
    fun cancelModelDownload() = localModelController.cancelModelDownload()

    private val defaultIndexHtml = """
        <!DOCTYPE html>
        <html lang="en">
        <head>
            <meta charset="UTF-8">
            <meta name="viewport" content="width=device-width, initial-scale=1.0">
            <title>Ai ApkBuild App</title>
            <link rel="stylesheet" href="style.css">
        </head>
        <body>
            <div class="card">
                <h1>Ai ApkBuild Live Preview</h1>
                <p>Multi-File Interactive Counter</p>
                <div class="counter" id="count">0</div>
                <button id="incrementBtn" onclick="increment()">Click Me</button>
            </div>
            <script src="script.js"></script>
        </body>
        </html>
    """.trimIndent()

    private val defaultStyleCss = """
        body {
            font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
            background: #0f172a;
            color: #f8fafc;
            margin: 0;
            padding: 20px;
            display: flex;
            flex-direction: column;
            align-items: center;
            justify-content: center;
            min-height: 100vh;
            box-sizing: border-box;
        }
        .card {
            background: #1e293b;
            border: 1px solid #334155;
            border-radius: 16px;
            padding: 24px;
            width: 100%;
            max-width: 400px;
            box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.3);
            text-align: center;
        }
        h1 {
            color: #38bdf8;
            margin-top: 0;
            font-size: 24px;
        }
        p {
            color: #94a3b8;
            font-size: 14px;
        }
        .counter {
            font-size: 48px;
            font-weight: bold;
            color: #f43f5e;
            margin: 20px 0;
        }
        button {
            background: #6366f1;
            color: white;
            border: none;
            padding: 12px 24px;
            font-size: 16px;
            font-weight: 600;
            border-radius: 8px;
            cursor: pointer;
            transition: background 0.2s;
            width: 100%;
        }
        button:hover {
            background: #4f46e5;
        }
    """.trimIndent()

    private val defaultScriptJs = """
        let count = 0;

        function increment() {
            count++;
            const el = document.getElementById('count');
            if (el) {
                el.innerText = count;
            }
            console.log('Counter updated to:', count);
        }
    """.trimIndent()

    private val defaultBuildGradle = """
        plugins {
            id 'com.android.application'
            id 'org.jetbrains.kotlin.android'
        }

        android {
            namespace 'com.aiapkbuild.app'
            compileSdk 36

            defaultConfig {
                applicationId "com.aiapkbuild.app"
                minSdk 24
                targetSdk 36
                versionCode 1
                versionName "1.0"
            }
        }

        dependencies {
            implementation 'androidx.core:core-ktx:1.15.0'
            implementation 'androidx.appcompat:appcompat:1.7.0'
        }
    """.trimIndent()

    private fun createDefaultProjectFiles(): Map<String, String> =
        if (_aiSettings.value.projectTargetType == ProjectTargetType.NATIVE_ANDROID) {
            linkedMapOf(
                "MainActivity.kt" to STARTER_MAIN_ACTIVITY_KT,
                "build.gradle" to defaultBuildGradle
            )
        } else {
            linkedMapOf(
                "index.html" to defaultIndexHtml,
                "style.css" to defaultStyleCss,
                "script.js" to defaultScriptJs
            )
        }

    private val _projectFiles = MutableStateFlow<Map<String, String>>(emptyMap())
    val projectFiles: StateFlow<Map<String, String>> = _projectFiles.asStateFlow()

    private val _activeFilePath = MutableStateFlow("index.html")
    val activeFilePath: StateFlow<String> = _activeFilePath.asStateFlow()

    private val _previewHtml = MutableStateFlow("")
    val previewHtml: StateFlow<String> = _previewHtml.asStateFlow()

    private val _selectedPreviewHtmlPath = MutableStateFlow<String?>(null)
    val selectedPreviewHtmlPath: StateFlow<String?> = _selectedPreviewHtmlPath.asStateFlow()

    private val _consoleLogs = MutableStateFlow<List<ConsoleLogEntry>>(emptyList())
    val consoleLogs: StateFlow<List<ConsoleLogEntry>> = _consoleLogs.asStateFlow()

    private val terminalLogIdCounter = AtomicLong(0L)
    private val _terminalLogs = MutableStateFlow<List<TerminalLogEntry>>(emptyList())
    val terminalLogs: StateFlow<List<TerminalLogEntry>> = _terminalLogs.asStateFlow()

    private val _terminalCommandHistory = MutableStateFlow<List<String>>(emptyList())
    val terminalCommandHistory: StateFlow<List<String>> = _terminalCommandHistory.asStateFlow()

    private val _isTerminalCommandRunning = MutableStateFlow(false)
    val isTerminalCommandRunning: StateFlow<Boolean> = _isTerminalCommandRunning.asStateFlow()

    private val _activeTerminalTaskName = MutableStateFlow<String?>(null)
    val activeTerminalTaskName: StateFlow<String?> = _activeTerminalTaskName.asStateFlow()

    val totalErrorCount: StateFlow<Int> = _terminalLogs.map { logs ->
        logs.count { it.type == TerminalLogType.ERROR || it.level == ConsoleLogLevel.ERROR }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private val _webViewRendererUnavailable = MutableStateFlow(false)
    val webViewRendererUnavailable: StateFlow<Boolean> = _webViewRendererUnavailable.asStateFlow()

    private val _apkBuildState = MutableStateFlow<ApkBuildUiState>(ApkBuildUiState.Hidden)
    val apkBuildState: StateFlow<ApkBuildUiState> = _apkBuildState.asStateFlow()

    private val _showWorkspaceExportSheet = MutableStateFlow(false)
    val showWorkspaceExportSheet: StateFlow<Boolean> = _showWorkspaceExportSheet.asStateFlow()

    private val _showProjectImportSheet = MutableStateFlow(false)
    val showProjectImportSheet: StateFlow<Boolean> = _showProjectImportSheet.asStateFlow()

    private val _projectImportInitialMode = MutableStateFlow(ImportSheetMode.ZIP_UPLOAD)
    val projectImportInitialMode: StateFlow<ImportSheetMode> = _projectImportInitialMode.asStateFlow()

    private val _isImportingProject = MutableStateFlow(false)
    val isImportingProject: StateFlow<Boolean> = _isImportingProject.asStateFlow()

    private val _importError = MutableStateFlow<String?>(null)
    val importError: StateFlow<String?> = _importError.asStateFlow()

    private val _lastImportReport = MutableStateFlow<ImportedProjectReport?>(null)
    val lastImportReport: StateFlow<ImportedProjectReport?> = _lastImportReport.asStateFlow()

    private val _importProgress = MutableStateFlow<TaskProgressUiState?>(null)
    val importProgress: StateFlow<TaskProgressUiState?> = _importProgress.asStateFlow()

    private var importJob: Job? = null
    private val importLogSeq = java.util.concurrent.atomic.AtomicLong(1L)
    private val importCancelledFlag = java.util.concurrent.atomic.AtomicBoolean(false)

    private val _showCompilerLogAutoFixDialog = MutableStateFlow(false)
    val showCompilerLogAutoFixDialog: StateFlow<Boolean> = _showCompilerLogAutoFixDialog.asStateFlow()

    private val _showAiInstructionsSheet = MutableStateFlow(false)
    val showAiInstructionsSheet: StateFlow<Boolean> = _showAiInstructionsSheet.asStateFlow()

    fun openAiInstructionsSheet() {
        _showAiInstructionsSheet.value = true
    }

    fun dismissAiInstructionsSheet() {
        _showAiInstructionsSheet.value = false
    }

    private val _splitPreviewEnabled = MutableStateFlow(false)
    val splitPreviewEnabled: StateFlow<Boolean> = _splitPreviewEnabled.asStateFlow()

    private val _splitRatio = MutableStateFlow(SplitWorkspaceMath.DEFAULT_RATIO)
    val splitRatio: StateFlow<Float> = _splitRatio.asStateFlow()

    private val _splitPanesSwapped = MutableStateFlow(false)
    val splitPanesSwapped: StateFlow<Boolean> = _splitPanesSwapped.asStateFlow()

    private val _splitAxisMode = MutableStateFlow(SplitAxisMode.AUTO)
    val splitAxisMode: StateFlow<SplitAxisMode> = _splitAxisMode.asStateFlow()

    private val _staticDiagnostics = MutableStateFlow<List<CodeDiagnostic>>(emptyList())
    private val _runtimeDiagnostics = MutableStateFlow<List<CodeDiagnostic>>(emptyList())
    private val _compilationStatus = MutableStateFlow(CompilationStatus())
    val compilationStatus: StateFlow<CompilationStatus> = _compilationStatus.asStateFlow()

    private val _pendingJumpToLine = MutableStateFlow<Pair<String, Int>?>(null)
    val pendingJumpToLine: StateFlow<Pair<String, Int>?> = _pendingJumpToLine.asStateFlow()

    private var isCompilingFlag = false
    private var isWebViewLoadingFlag = false
    private var lastCompileDurationMs = 0L
    private var lastCompiledAtMs = 0L
    private var lastLoggedDiagnosticSignature: String? = null

    private val consoleLogIdCounter = AtomicLong(0L)
    private var previewDebounceJob: Job? = null
    private var diagnosticsDebounceJob: Job? = null
    private var filePersistJob: Job? = null
    private var apkBuildJob: Job? = null
    private var terminalCommandJob: Job? = null

    fun plantBundledToolchainFiles(overwriteExisting: Boolean = false): String {
        val current = _projectFiles.value
        val result = BundledToolchainManager.plantIntoProjectFiles(
            existingFiles = current,
            appTitle = "Ai ApkBuild App",
            overwriteExisting = overwriteExisting
        )
        if (result.addedPaths.isNotEmpty()) {
            applyProjectFiles(result.updatedFiles, persist = true)
            refreshPreviewNow()
        }
        val msg = when {
            result.addedPaths.isEmpty() ->
                "All embedded Gradle & SDK config files are already present in your project."
            result.skippedPaths.isEmpty() ->
                "Planted ${result.addedPaths.size} Gradle & SDK config file(s) into your project."
            else ->
                "Planted ${result.addedPaths.size} file(s) (${result.skippedPaths.size} existing file(s) kept)."
        }
        showToast(msg)
        return msg
    }

    fun loadGeneratedProject(files: Map<String, String>, label: String = "Component Lab export") {
        clearConsoleLogs()
        applyProjectFiles(files)
        addConsoleLog(
            level = ConsoleLogLevel.LOG,
            message = "Loaded $label into App Canvas",
            sourceId = "preview",
            lineNumber = 1
        )
    }

    /**
     * Extracts the project files from a specific chat message and loads them straight into
     * Live Preview so the Preview tab always shows that message's exact app.
     */
    fun previewProjectFromMessage(rawContent: String): Boolean {
        val preferNative = _aiSettings.value.projectTargetType == ProjectTargetType.NATIVE_ANDROID
        val extracted = extractProjectFiles(
            response = rawContent,
            preferNativeAndroid = preferNative
        )
        if (extracted.isNullOrEmpty()) {
            if (_projectFiles.value.isNotEmpty()) {
                refreshPreviewNow()
                selectTab(TAB_PREVIEW)
                return true
            }
            _snackbarEvents.tryEmit("No previewable project files found in this message.")
            return false
        }
        val filesToApply = ProjectFileExtractor.mergeExtractedFiles(
            currentFiles = _projectFiles.value,
            extractedFiles = extracted,
            isFreshAppRequest = false
        )
        val isNative = ApkBuilder.isNativeAndroidProject(filesToApply)
        if (isNative && _aiSettings.value.projectTargetType != ProjectTargetType.NATIVE_ANDROID) {
            setProjectTargetType(ProjectTargetType.NATIVE_ANDROID)
        } else if (!isNative && _aiSettings.value.projectTargetType != ProjectTargetType.WEB_APP) {
            setProjectTargetType(ProjectTargetType.WEB_APP)
        }
        clearConsoleLogs()
        applyProjectFiles(filesToApply, persist = true)
        refreshPreviewNow()
        selectTab(TAB_PREVIEW)
        return true
    }

    /**
     * Extracts the project files from a specific chat message and opens them in the Code tab.
     */
    fun openCodeFromMessage(rawContent: String): Boolean {
        val preferNative = _aiSettings.value.projectTargetType == ProjectTargetType.NATIVE_ANDROID
        val extracted = extractProjectFiles(
            response = rawContent,
            preferNativeAndroid = preferNative
        )
        if (!extracted.isNullOrEmpty()) {
            val filesToApply = ProjectFileExtractor.mergeExtractedFiles(
                currentFiles = _projectFiles.value,
                extractedFiles = extracted,
                isFreshAppRequest = false
            )
            applyProjectFiles(filesToApply, persist = true)
        }
        selectTab(TAB_CODE)
        return !extracted.isNullOrEmpty()
    }

    private val _lastCompiledApk = MutableStateFlow<CompiledApkRecord?>(null)
    val lastCompiledApk: StateFlow<CompiledApkRecord?> = _lastCompiledApk.asStateFlow()

    private val _apkExportProgress = MutableStateFlow<ApkExportProgress?>(null)
    val apkExportProgress: StateFlow<ApkExportProgress?> = _apkExportProgress.asStateFlow()

    fun updateApkExportProgress(progress: ApkExportProgress) {
        _apkExportProgress.value = progress
    }

    fun clearApkExportProgress() {
        _apkExportProgress.value = null
    }

    fun markCompiledApkExported(location: String) {
        val current = _lastCompiledApk.value ?: return
        _lastCompiledApk.value = current.copy(exportedLocation = location)
    }

    private fun compiledApksDir(): File =
        File(getApplication<Application>().filesDir, "compiled_apks").apply { mkdirs() }

    private fun persistVerifiedCompiledApk(
        appName: String,
        packageId: String,
        apkBytes: ByteArray,
        verification: ApkVerificationResult
    ): CompiledApkRecord? {
        return runCatching {
            val dir = compiledApksDir()
            val slug = appName.trim().lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "ai-apkbuild-app" }.take(32)
            val fileName = "$slug-debug.apk"
            val target = File(dir, fileName)
            target.writeBytes(apkBytes)
            CompiledApkRecord(
                appName = appName,
                packageId = packageId,
                fileName = fileName,
                apkFile = target,
                verification = verification
            )
        }.getOrNull()
    }

    private suspend fun restoreLatestCompiledApkFromDisk() = withContext(Dispatchers.IO) {
        val dir = compiledApksDir()
        val latest = dir.listFiles()
            ?.filter { it.isFile && it.extension.equals("apk", ignoreCase = true) }
            ?.maxByOrNull { it.lastModified() }
            ?: return@withContext
        val verification = ApkBuilder.verifyApkFile(latest)
        if (!verification.isValid) return@withContext
        _lastCompiledApk.value = CompiledApkRecord(
            appName = latest.nameWithoutExtension.removeSuffix("-debug").replace('-', ' ').ifBlank { "Ai ApkBuild App" },
            packageId = "",
            fileName = latest.name,
            apkFile = latest,
            verification = verification
        )
    }

    fun openBuildApkDialog() {
        val files = _projectFiles.value
        if (files.isEmpty()) {
            _snackbarEvents.tryEmit("Generate an app in Chat or Compose Generator first before building an APK.")
            return
        }
        val isNative = ApkBuilder.isNativeAndroidProject(files)
        val htmlTitle = files["index.html"]?.let { html ->
            Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1)?.trim()
                ?.takeIf { it.isNotBlank() && it.length <= 40 }
        }
        val xmlTitle = files.entries.firstOrNull { (k, _) ->
            k.endsWith("strings.xml", ignoreCase = true)
        }?.value?.let { xml ->
            Regex("<string\\s+name=\"app_name\"[^>]*>([\\s\\S]*?)</string>", RegexOption.IGNORE_CASE)
                .find(xml)?.groupValues?.getOrNull(1)?.trim()
                ?.takeIf { it.isNotBlank() && it.length <= 40 }
        }
        val detectedPkg = if (isNative) ApkBuilder.detectMainActivityPackage(files) else "com.apkgod.webapp"
        _apkBuildState.value = ApkBuildUiState.ReadyToPrepare(
            fileCount = files.size,
            isNativeAndroid = isNative,
            defaultAppName = xmlTitle ?: htmlTitle ?: "Ai ApkBuild App",
            defaultPackageId = detectedPkg,
            serverUrl = _aiSettings.value.localBuildServerUrl.trim()
        )
    }

    private val buildLogIdCounter = AtomicLong(0L)

    fun dismissBuildApkDialog() {
        apkBuildJob?.cancel()
        _apkBuildState.value = ApkBuildUiState.Hidden
    }

    fun cancelApkBuild() {
        val current = _apkBuildState.value as? ApkBuildUiState.BuildingRemote ?: return
        apkBuildJob?.cancel()
        val cancelledLine = ApkBuildLogLine(
            id = buildLogIdCounter.incrementAndGet(),
            level = ConsoleLogLevel.WARNING,
            text = "Build cancelled by user after ${current.elapsedSeconds}s."
        )
        logBuildEvent("Remote APK build cancelled by user.", isError = true)
        _apkBuildState.value = ApkBuildUiState.Error(
            message = "APK build was cancelled.",
            serverUrl = current.serverUrl,
            failedStepIndex = current.phase.stepIndex,
            logs = current.logs + cancelledLine
        )
    }

    fun prepareAndroidStudioProjectZip(
        appTitle: String = "Ai ApkBuild App",
        applicationId: String = ""
    ): ByteArray {
        val files = _projectFiles.value
        val isNative = ApkBuilder.isNativeAndroidProject(files)
        val safePkg = ApkBuilder.sanitizePackageId(applicationId, isNative)
        val logs = mutableListOf<ApkBuildLogLine>()
        fun addZipLog(text: String, level: ConsoleLogLevel = ConsoleLogLevel.LOG) {
            logs.add(ApkBuildLogLine(id = buildLogIdCounter.incrementAndGet(), level = level, text = text))
            logBuildEvent(text, isError = level == ConsoleLogLevel.ERROR)
        }

        addZipLog("> Detected project type: ${if (isNative) "Native Android (Kotlin + Compose)" else "Web App (WebView)"}")
        addZipLog("> Target package ID: $safePkg | App name: ${appTitle.trim().ifBlank { "Ai ApkBuild App" }}")
        files.keys.take(12).forEach { path ->
            addZipLog("  + Staging source file: $path")
        }
        if (files.size > 12) {
            addZipLog("  + ...and ${files.size - 12} more project files")
        }
        addZipLog("> Generating settings.gradle.kts, build.gradle.kts, AndroidManifest.xml & .github/workflows/build-apk.yml")
        val zipBytes = ApkBuilder.buildAndroidProjectZip(
            projectFiles = files,
            appTitle = appTitle,
            applicationId = applicationId,
            signingConfig = _signingProguardConfig.value
        )
        addZipLog("BUILD READY: Packaged ${files.size} project files (${zipBytes.size / 1024} KB ZIP).", ConsoleLogLevel.TIP)
        _apkBuildState.value = ApkBuildUiState.PreparedZip(
            message = "Build-ready Android Studio & GitHub Actions ZIP packaged (${files.size} project files).",
            zipBytes = zipBytes,
            logs = logs
        )
        return zipBytes
    }

    fun buildApkViaLocalServer(
        appTitle: String = "Ai ApkBuild App",
        applicationId: String = "",
        serverUrlOverride: String? = null,
        buildType: String = "debug"
    ) {
        val normalizedBuildType = if (buildType.equals("release", ignoreCase = true)) "release" else "debug"
        val serverUrl = (serverUrlOverride ?: _aiSettings.value.localBuildServerUrl).trim()
        if (serverUrl.isNotEmpty() && serverUrl != _aiSettings.value.localBuildServerUrl.trim()) {
            val updated = _aiSettings.value.copy(localBuildServerUrl = serverUrl)
            _aiSettings.value = updated
            viewModelScope.launch {
                settingsRepository.saveSettings(updated)
            }
        }
        apkBuildJob?.cancel()
        apkBuildJob = viewModelScope.launch {
            val buildLogs = mutableListOf<ApkBuildLogLine>()
            val startedAt = System.currentTimeMillis()
            var currentPhase = ApkBuildPhase.PREPARING
            var currentStatus = "Initializing Gradle build pipeline..."
            var currentProgress = 0.05f
            val maxBuildLogs = DeviceMemoryProfile.buildLogCap()
            var lastLogEmitMs = 0L

            fun emitProgressState() {
                lastLogEmitMs = System.currentTimeMillis()
                val elapsed = ((lastLogEmitMs - startedAt) / 1000L).toInt().coerceAtLeast(0)
                val snapshot = synchronized(buildLogs) { buildLogs.toList() }
                _apkBuildState.value = ApkBuildUiState.BuildingRemote(
                    phase = currentPhase,
                    statusText = currentStatus,
                    progress = currentProgress,
                    elapsedSeconds = elapsed,
                    serverUrl = serverUrl,
                    logs = snapshot
                )
            }

            fun appendLog(text: String, level: ConsoleLogLevel = ConsoleLogLevel.LOG) {
                val entry = ApkBuildLogLine(
                    id = buildLogIdCounter.incrementAndGet(),
                    level = level,
                    text = text
                )
                synchronized(buildLogs) {
                    buildLogs.add(entry)
                    while (buildLogs.size > maxBuildLogs) {
                        buildLogs.removeAt(0)
                    }
                }
                val now = System.currentTimeMillis()
                if (level == ConsoleLogLevel.ERROR || now - lastLogEmitMs >= 120L) {
                    emitProgressState()
                }
            }

            emitProgressState()

            val timerJob = launch {
                while (true) {
                    delay(1_000L)
                    if (_apkBuildState.value is ApkBuildUiState.BuildingRemote) {
                        emitProgressState()
                    }
                }
            }

            try {
                val files = _projectFiles.value
                if (files.isEmpty()) {
                    timerJob.cancel()
                    val emptyMsg = "No app source files in workspace. Generate a project in Chat or Compose Generator first."
                    appendLog("BUILD FAILED: $emptyMsg", ConsoleLogLevel.ERROR)
                    _apkBuildState.value = ApkBuildUiState.Error(
                        message = emptyMsg,
                        serverUrl = serverUrl,
                        failedStepIndex = 0,
                        logs = buildLogs.toList()
                    )
                    return@launch
                }
                val isNative = ApkBuilder.isNativeAndroidProject(files)
                val safePkg = ApkBuilder.sanitizePackageId(applicationId, isNative)
                val targetMode = if (serverUrl.isNotBlank()) "Remote Gradle Server ($serverUrl)" else "Background Gradle Build Worker"

                logBuildEvent("Starting APK build pipeline via $targetMode")
                appendLog("> Initializing Gradle Build Worker Service...")
                appendLog("> Target Mode: $targetMode")
                appendLog("> Package ID: $safePkg | App Name: ${appTitle.trim().ifBlank { "Ai ApkBuild App" }}")
                appendLog("> Project Type: ${if (isNative) "Native Android (Kotlin / Compose)" else "Web App • Hybrid"}")
                appendLog("> Workspace Files: ${files.size} source files")
                emitProgressState()

                val buildResult = GradleBuildWorkerService.executeBuildPipeline(
                    context = getApplication(),
                    projectFiles = files,
                    appTitle = appTitle,
                    applicationId = applicationId,
                    serverUrl = serverUrl.ifBlank { null },
                    buildType = normalizedBuildType,
                    signingConfig = _signingProguardConfig.value,
                    onProgress = { phaseLabel, progress ->
                        currentProgress = progress.coerceIn(0.05f, 0.98f)
                        currentStatus = phaseLabel
                        currentPhase = when {
                            progress >= 0.85f -> ApkBuildPhase.SIGNING
                            progress >= 0.65f -> ApkBuildPhase.PACKAGING
                            progress >= 0.35f -> ApkBuildPhase.COMPILING
                            else -> ApkBuildPhase.PREPARING
                        }
                        emitProgressState()
                    },
                    onLogLine = { line, isError ->
                        val lvl = when {
                            isError -> ConsoleLogLevel.ERROR
                            line.contains("warning:", ignoreCase = true) -> ConsoleLogLevel.WARNING
                            line.contains("BUILD SUCCESSFUL", ignoreCase = true) -> ConsoleLogLevel.TIP
                            else -> ConsoleLogLevel.LOG
                        }
                        logBuildEvent(line, isError = isError)
                        appendLog(line, lvl)
                    }
                )

                timerJob.cancel()
                if (!buildResult.success || buildResult.apkBytes == null) {
                    val errMsg = buildResult.errorMessage ?: "Gradle build task failed"
                    _apkBuildState.value = ApkBuildUiState.Error(
                        message = errMsg,
                        serverUrl = serverUrl,
                        failedStepIndex = currentPhase.stepIndex,
                        logs = buildLogs.toList()
                    )
                    if (_aiSettings.value.buildNotificationsEnabled) {
                        _buildNotificationEvents.tryEmit("APK build failed: $errMsg" to false)
                    }
                    return@launch
                }

                val apkBytes = buildResult.apkBytes
                val durationSec = buildResult.durationSeconds
                val verification = buildResult.verification ?: withContext(Dispatchers.Default) {
                    ApkBuilder.verifyApkArchive(apkBytes)
                }
                val resolvedAppName = appTitle.trim().ifBlank { "Ai ApkBuild App" }
                val persistedRecord = withContext(Dispatchers.IO) {
                    persistVerifiedCompiledApk(
                        appName = resolvedAppName,
                        packageId = safePkg,
                        apkBytes = apkBytes,
                        verification = verification
                    )
                }
                if (persistedRecord != null) {
                    _lastCompiledApk.value = persistedRecord
                }
                addTerminalLog(
                    type = TerminalLogType.BUILD,
                    level = ConsoleLogLevel.TIP,
                    tag = "GRADLE",
                    message = "Verified ${apkBytes.size / 1024} KB $normalizedBuildType APK (SHA-256 ${verification.sha256Short})",
                    source = "gradle_build_worker"
                )
                val doneLine = "BUILD SUCCESSFUL in ${durationSec}s • APK size: ${apkBytes.size / 1024} KB • SHA-256: ${verification.sha256Short}"
                logBuildEvent(doneLine)
                synchronized(buildLogs) {
                    buildLogs.add(
                        ApkBuildLogLine(
                            id = buildLogIdCounter.incrementAndGet(),
                            level = ConsoleLogLevel.TIP,
                            text = doneLine
                        )
                    )
                }
                _apkBuildState.value = ApkBuildUiState.BuiltApk(
                    apkBytes = apkBytes,
                    appName = resolvedAppName,
                    packageId = safePkg,
                    durationSeconds = durationSec,
                    logs = buildLogs.toList(),
                    verification = verification
                )
                if (_aiSettings.value.buildNotificationsEnabled) {
                    _buildNotificationEvents.tryEmit("APK built successfully (${apkBytes.size / 1024} KB)" to true)
                }
            } catch (e: CancellationException) {
                timerJob.cancel()
                throw e
            } catch (e: Exception) {
                timerJob.cancel()
                val errMsg = e.localizedMessage ?: "Failed to build APK."
                logBuildEvent("Build compiler error: $errMsg", isError = true, details = e.stackTraceToString())
                synchronized(buildLogs) {
                    buildLogs.add(
                        ApkBuildLogLine(
                            id = buildLogIdCounter.incrementAndGet(),
                            level = ConsoleLogLevel.ERROR,
                            text = "ERROR: $errMsg"
                        )
                    )
                }
                _apkBuildState.value = ApkBuildUiState.Error(
                    message = errMsg,
                    serverUrl = serverUrl,
                    failedStepIndex = currentPhase.stepIndex,
                    logs = buildLogs.toList()
                )
                if (_aiSettings.value.buildNotificationsEnabled) {
                    _buildNotificationEvents.tryEmit("APK build failed: $errMsg" to false)
                }
            }
        }
    }

    fun buildApkViaGitHubActions(
        appTitle: String = "Ai ApkBuild App",
        applicationId: String = "",
        repoInput: String,
        branchInput: String,
        token: String
    ) {
        val cleanRepo = repoInput.trim()
        apkBuildJob?.cancel()
        apkBuildJob = viewModelScope.launch {
            val buildLogs = mutableListOf<ApkBuildLogLine>()
            val startedAt = System.currentTimeMillis()
            var currentPhase = ApkBuildPhase.PREPARING
            var currentStatus = "Preparing GitHub Actions cloud build..."
            var currentProgress = 0.05f
            val maxBuildLogs = DeviceMemoryProfile.buildLogCap()
            var lastLogEmitMs = 0L

            fun emitProgressState() {
                lastLogEmitMs = System.currentTimeMillis()
                val elapsed = ((lastLogEmitMs - startedAt) / 1000L).toInt().coerceAtLeast(0)
                val snapshot = synchronized(buildLogs) { buildLogs.toList() }
                _apkBuildState.value = ApkBuildUiState.BuildingRemote(
                    phase = currentPhase,
                    statusText = currentStatus,
                    progress = currentProgress,
                    elapsedSeconds = elapsed,
                    serverUrl = "github.com/$cleanRepo",
                    logs = snapshot
                )
            }

            fun appendLog(text: String, level: ConsoleLogLevel = ConsoleLogLevel.LOG) {
                val entry = ApkBuildLogLine(
                    id = buildLogIdCounter.incrementAndGet(),
                    level = level,
                    text = text
                )
                synchronized(buildLogs) {
                    buildLogs.add(entry)
                    while (buildLogs.size > maxBuildLogs) {
                        buildLogs.removeAt(0)
                    }
                }
                val now = System.currentTimeMillis()
                if (level == ConsoleLogLevel.ERROR || now - lastLogEmitMs >= 120L) {
                    emitProgressState()
                }
            }

            emitProgressState()
            val timerJob = launch {
                while (true) {
                    delay(1_000L)
                    if (_apkBuildState.value is ApkBuildUiState.BuildingRemote) {
                        emitProgressState()
                    }
                }
            }

            try {
                val files = _projectFiles.value
                if (files.isEmpty()) {
                    timerJob.cancel()
                    val emptyMsg = "No app source files in workspace. Generate a project first."
                    appendLog("BUILD FAILED: $emptyMsg", ConsoleLogLevel.ERROR)
                    _apkBuildState.value = ApkBuildUiState.Error(
                        message = emptyMsg,
                        serverUrl = "github.com/$cleanRepo",
                        failedStepIndex = 0,
                        logs = buildLogs.toList()
                    )
                    return@launch
                }
                val isNative = ApkBuilder.isNativeAndroidProject(files)
                val safePkg = ApkBuilder.sanitizePackageId(applicationId, isNative)
                val resolvedAppName = appTitle.trim().ifBlank { "Ai ApkBuild App" }

                appendLog("> Packaging Gradle workspace ZIP for GitHub Actions...")
                val projectZip = withContext(Dispatchers.IO) {
                    ApkBuilder.buildAndroidProjectZip(
                        projectFiles = files,
                        appTitle = resolvedAppName,
                        applicationId = applicationId,
                        signingConfig = _signingProguardConfig.value
                    )
                }
                appendLog("> Packaged ${projectZip.size / 1024} KB workspace ZIP.")

                val result = GitHubActionsBuilder.runCloudBuild(
                    repoInput = cleanRepo,
                    branchInput = branchInput,
                    token = token,
                    projectZipBytes = projectZip,
                    onProgress = { label, p ->
                        currentProgress = p.coerceIn(0.05f, 0.98f)
                        currentStatus = label
                        currentPhase = when {
                            p >= 0.85f -> ApkBuildPhase.SIGNING
                            p >= 0.55f -> ApkBuildPhase.COMPILING
                            p >= 0.30f -> ApkBuildPhase.PACKAGING
                            else -> ApkBuildPhase.PREPARING
                        }
                        emitProgressState()
                    },
                    onLogLine = { line, isError ->
                        logBuildEvent(line, isError = isError)
                        appendLog(line, if (isError) ConsoleLogLevel.ERROR else ConsoleLogLevel.LOG)
                    }
                )

                timerJob.cancel()
                if (!result.success || result.apkBytes == null) {
                    val errMsg = result.errorMessage ?: "GitHub Actions build failed."
                    _apkBuildState.value = ApkBuildUiState.Error(
                        message = errMsg,
                        serverUrl = "github.com/$cleanRepo",
                        failedStepIndex = currentPhase.stepIndex,
                        logs = buildLogs.toList()
                    )
                    if (_aiSettings.value.buildNotificationsEnabled) {
                        _buildNotificationEvents.tryEmit("Cloud APK build failed: $errMsg" to false)
                    }
                    return@launch
                }

                val apkBytes = result.apkBytes
                val verification = result.verification ?: withContext(Dispatchers.Default) {
                    ApkBuilder.verifyApkArchive(apkBytes)
                }
                val persistedRecord = withContext(Dispatchers.IO) {
                    persistVerifiedCompiledApk(
                        appName = resolvedAppName,
                        packageId = safePkg,
                        apkBytes = apkBytes,
                        verification = verification
                    )
                }
                if (persistedRecord != null) {
                    _lastCompiledApk.value = persistedRecord
                }
                addTerminalLog(
                    type = TerminalLogType.BUILD,
                    level = ConsoleLogLevel.TIP,
                    tag = "GITHUB",
                    message = "Verified ${apkBytes.size / 1024} KB cloud APK (SHA-256 ${verification.sha256Short})",
                    source = "github_actions"
                )
                val doneLine = "BUILD SUCCESSFUL in ${result.durationSeconds}s • ${apkBytes.size / 1024} KB • SHA-256: ${verification.sha256Short}"
                appendLog(doneLine, ConsoleLogLevel.TIP)
                _apkBuildState.value = ApkBuildUiState.BuiltApk(
                    apkBytes = apkBytes,
                    appName = resolvedAppName,
                    packageId = safePkg,
                    durationSeconds = result.durationSeconds,
                    logs = buildLogs.toList(),
                    verification = verification
                )
                if (_aiSettings.value.buildNotificationsEnabled) {
                    _buildNotificationEvents.tryEmit("Cloud APK ready (${apkBytes.size / 1024} KB)" to true)
                }
            } catch (e: CancellationException) {
                timerJob.cancel()
                throw e
            } catch (e: Exception) {
                timerJob.cancel()
                val errMsg = (e.localizedMessage ?: "GitHub Actions build failed.").replace(token.trim(), "***")
                appendLog("ERROR: $errMsg", ConsoleLogLevel.ERROR)
                _apkBuildState.value = ApkBuildUiState.Error(
                    message = errMsg,
                    serverUrl = "github.com/$cleanRepo",
                    failedStepIndex = currentPhase.stepIndex,
                    logs = buildLogs.toList()
                )
                if (_aiSettings.value.buildNotificationsEnabled) {
                    _buildNotificationEvents.tryEmit("Cloud APK build failed: $errMsg" to false)
                }
            }
        }
    }

    fun markWebViewRendererUnavailable() {
        _webViewRendererUnavailable.value = true
    }

    fun retryWebViewRenderer() {
        _webViewRendererUnavailable.value = false
    }

    fun selectFile(path: String) {
        if (_projectFiles.value.containsKey(path)) {
            _activeFilePath.value = path
        }
    }

    private fun refreshCompilationSnapshot() {
        _compilationStatus.value = CodeDiagnosticsEngine.buildStatus(
            files = _projectFiles.value,
            staticDiagnostics = _staticDiagnostics.value,
            runtimeDiagnostics = _runtimeDiagnostics.value,
            isCompiling = isCompilingFlag,
            isWebViewLoading = isWebViewLoadingFlag,
            compileDurationMs = lastCompileDurationMs,
            lastCompiledAtMs = lastCompiledAtMs
        )
    }

    private fun logCompilationDiagnosticsToTerminal(
        diagnostics: List<CodeDiagnostic>,
        fileCount: Int,
        elapsedMs: Long,
        forceLogClean: Boolean = false
    ) {
        val signature = diagnostics.joinToString("|") {
            "${it.filePath}:${it.lineNumber}:${it.severity.name}:${it.code}"
        }
        val signatureChanged = signature != lastLoggedDiagnosticSignature
        if (!forceLogClean && !signatureChanged) return
        lastLoggedDiagnosticSignature = signature

        val errors = diagnostics.filter { it.severity == DiagnosticSeverity.ERROR }
        val warnings = diagnostics.filter { it.severity == DiagnosticSeverity.WARNING }

        // Replace previous static-check summary & diagnostic entries so counts reflect the current workspace.
        _terminalLogs.value = _terminalLogs.value.filterNot { entry ->
            entry.source == "compiler_check" ||
                entry.tag.startsWith("KT_") ||
                entry.tag.startsWith("XML_") ||
                entry.tag.startsWith("HTML_") ||
                entry.tag.startsWith("JS_") ||
                entry.tag.startsWith("CSS_") ||
                entry.tag.startsWith("GRADLE_")
        }

        if (diagnostics.isEmpty()) {
            if (forceLogClean) {
                addTerminalLog(
                    type = TerminalLogType.BUILD,
                    level = ConsoleLogLevel.TIP,
                    tag = "COMPILE",
                    message = "Compilation check passed ($fileCount files checked in ${elapsedMs}ms)",
                    source = "compiler_check"
                )
            }
            return
        }

        if (errors.isNotEmpty() || warnings.isNotEmpty()) {
            addTerminalLog(
                type = TerminalLogType.BUILD,
                level = if (errors.isNotEmpty()) ConsoleLogLevel.WARNING else ConsoleLogLevel.LOG,
                tag = "COMPILE",
                message = "Static check: ${errors.size} error(s), ${warnings.size} warning(s) across $fileCount files (${elapsedMs}ms)",
                source = "compiler_check"
            )
            diagnostics.take(8).forEach { diag ->
                val isErr = diag.severity == DiagnosticSeverity.ERROR
                addTerminalLog(
                    type = if (isErr) TerminalLogType.ERROR else TerminalLogType.BUILD,
                    level = if (isErr) ConsoleLogLevel.ERROR else ConsoleLogLevel.WARNING,
                    tag = diag.code.take(12),
                    message = diag.message,
                    details = diag.suggestion.takeIf { it.isNotBlank() },
                    source = diag.filePath,
                    lineNumber = diag.lineNumber
                )
            }
        }
    }

    private fun runStaticDiagnosticsSync(
        files: Map<String, String>,
        clearRuntime: Boolean = false,
        logSummary: Boolean = false
    ) {
        val startedNs = System.nanoTime()
        val found = runCatching { CodeDiagnosticsEngine.analyzeProject(files) }.getOrElse { emptyList() }
        val elapsedMs = ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(1L)
        _staticDiagnostics.value = found
        if (clearRuntime) {
            _runtimeDiagnostics.value = emptyList()
        }
        lastCompileDurationMs = elapsedMs
        lastCompiledAtMs = System.currentTimeMillis()
        isCompilingFlag = false
        refreshCompilationSnapshot()
        if (files.isNotEmpty()) {
            logCompilationDiagnosticsToTerminal(
                diagnostics = found,
                fileCount = files.size,
                elapsedMs = elapsedMs,
                forceLogClean = logSummary
            )
        }
    }

    fun runCompilationCheckNow() {
        diagnosticsDebounceJob?.cancel()
        previewDebounceJob?.cancel()
        val files = _projectFiles.value
        runStaticDiagnosticsSync(files, clearRuntime = true, logSummary = true)
        if (files.isNotEmpty()) {
            _previewHtml.value = combineProjectFiles(files)
        }
    }

    fun markWebViewLoading(loading: Boolean) {
        if (loading) {
            _runtimeDiagnostics.value = emptyList()
        }
        isWebViewLoadingFlag = loading
        if (!loading && _projectFiles.value.isNotEmpty()) {
            lastCompiledAtMs = System.currentTimeMillis()
        }
        refreshCompilationSnapshot()
    }

    fun clearRuntimeDiagnostics() {
        _runtimeDiagnostics.value = emptyList()
        refreshCompilationSnapshot()
    }

    fun reportRuntimeDiagnostic(
        message: String,
        sourceId: String,
        lineNumber: Int,
        severity: DiagnosticSeverity = DiagnosticSeverity.ERROR,
        code: String = "RUNTIME_PREVIEW_ERROR"
    ) {
        val cleanMsg = message.trim()
        if (cleanMsg.isBlank()) return
        val resolvedPath = resolveRuntimeSourcePath(sourceId, cleanMsg)
        val safeLine = lineNumber.coerceAtLeast(1)
        val diag = CodeDiagnostic(
            id = "RUNTIME:${resolvedPath}:${safeLine}:${code}:${cleanMsg.hashCode()}",
            filePath = resolvedPath,
            lineNumber = safeLine,
            column = 1,
            severity = severity,
            source = DiagnosticSource.RUNTIME,
            code = code,
            message = cleanMsg,
            suggestion = "Inspect console output or tap Go to Line to fix the runtime issue."
        )
        val existing = _runtimeDiagnostics.value
        val alreadyExists = existing.any {
            it.id == diag.id || (it.message == diag.message && it.lineNumber == diag.lineNumber && it.filePath == diag.filePath)
        }
        if (!alreadyExists) {
            _runtimeDiagnostics.value = (existing + diag).takeLast(40)
            refreshCompilationSnapshot()
        }
    }

    private fun resolveRuntimeSourcePath(sourceId: String, message: String): String {
        val files = _projectFiles.value
        if (files.isEmpty()) return sourceId.ifBlank { "index.html" }

        val cleanSource = sourceId.substringAfterLast('/').substringBefore('?').substringBefore('#').trim()
        if (cleanSource.isNotBlank()) {
            files.keys.firstOrNull { it.equals(cleanSource, ignoreCase = true) || it.endsWith("/$cleanSource", ignoreCase = true) }
                ?.let { return it }
        }
        if (message.contains("script", ignoreCase = true) || message.contains("ReferenceError", ignoreCase = true) ||
            message.contains("TypeError", ignoreCase = true) || message.contains("SyntaxError", ignoreCase = true)
        ) {
            files.keys.firstOrNull { it.endsWith(".js", ignoreCase = true) }?.let { return it }
        }
        return files.keys.firstOrNull { it.equals("index.html", ignoreCase = true) }
            ?: files.keys.first()
    }

    fun navigateToDiagnostic(diagnostic: CodeDiagnostic) {
        navigateToFile(diagnostic.filePath, diagnostic.lineNumber)
    }

    fun navigateToFile(filePath: String, lineNumber: Int = 1) {
        val files = _projectFiles.value
        if (files.isEmpty()) return
        val targetPath = when {
            files.containsKey(filePath) -> filePath
            else -> files.keys.firstOrNull {
                it.equals(filePath, ignoreCase = true) || it.endsWith("/$filePath", ignoreCase = true)
            } ?: return
        }
        _activeFilePath.value = targetPath
        _pendingJumpToLine.value = targetPath to lineNumber.coerceAtLeast(1)
        _selectedTab.value = TAB_CODE
    }

    fun consumePendingJumpToLine() {
        _pendingJumpToLine.value = null
    }

    fun setPreviewHtmlEntry(path: String) {
        val files = _projectFiles.value
        val matched = files.keys.firstOrNull { it.equals(path, ignoreCase = true) } ?: return
        _selectedPreviewHtmlPath.value = matched
        _previewHtml.value = combineProjectFiles(files)
    }

    fun toggleSplitPreview() {
        setSplitPreviewEnabled(!_splitPreviewEnabled.value)
    }

    fun setSplitPreviewEnabled(enabled: Boolean) {
        _splitPreviewEnabled.value = enabled
        if (enabled) {
            if (_selectedTab.value != TAB_CHAT && _selectedTab.value != TAB_CODE) {
                _selectedTab.value = TAB_CODE
            }
            refreshPreviewNow()
        }
    }

    fun setSplitRatio(ratio: Float) {
        _splitRatio.value = SplitWorkspaceMath.clampRatio(ratio)
    }

    fun resetSplitRatio() {
        _splitRatio.value = SplitWorkspaceMath.DEFAULT_RATIO
    }

    fun swapSplitPanes() {
        _splitPanesSwapped.value = !_splitPanesSwapped.value
    }

    fun cycleSplitAxisMode() {
        _splitAxisMode.value = _splitAxisMode.value.next()
    }

    private val _aiFixState = MutableStateFlow<AiFixUiState>(AiFixUiState.Idle)
    val aiFixState: StateFlow<AiFixUiState> = _aiFixState.asStateFlow()

    private val _pendingAiPatch = MutableStateFlow<PendingAiPatch?>(null)
    val pendingAiPatch: StateFlow<PendingAiPatch?> = _pendingAiPatch.asStateFlow()

    private val _checkpoints = MutableStateFlow<List<WorkspaceCheckpoint>>(emptyList())
    val checkpoints: StateFlow<List<WorkspaceCheckpoint>> = _checkpoints.asStateFlow()

    private val _inspectedDiffPatch = MutableStateFlow<PendingAiPatch?>(null)
    val inspectedDiffPatch: StateFlow<PendingAiPatch?> = _inspectedDiffPatch.asStateFlow()

    private val checkpointIdCounter = AtomicLong(1L)

    private fun recordWorkspaceCheckpoint(
        title: String,
        summary: String,
        beforeFiles: Map<String, String>,
        afterFiles: Map<String, String>,
        patch: PendingAiPatch,
        assistantMessageId: String? = null
    ): WorkspaceCheckpoint {
        val (recorded, nextList) = WorkspaceCheckpointManager.record(
            existing = _checkpoints.value,
            id = checkpointIdCounter.getAndIncrement(),
            title = title,
            summary = summary,
            beforeFiles = beforeFiles,
            afterFiles = afterFiles,
            patch = patch,
            assistantMessageId = assistantMessageId
        )
        _checkpoints.value = nextList
        return recorded
    }

    fun inspectCheckpointDiff(checkpointId: Long) {
        val cp = _checkpoints.value.firstOrNull { it.id == checkpointId } ?: return
        _inspectedDiffPatch.value = cp.patch
    }

    fun inspectMessageDiff(messageId: String, fallbackRawContent: String) {
        val cp = WorkspaceCheckpointManager.findForMessage(_checkpoints.value, messageId)
        if (cp != null) {
            _inspectedDiffPatch.value = cp.patch
            return
        }
        val preferNative = _aiSettings.value.projectTargetType == ProjectTargetType.NATIVE_ANDROID
        val extracted = extractProjectFiles(fallbackRawContent, preferNativeAndroid = preferNative)
        if (extracted.isNullOrEmpty()) {
            _snackbarEvents.tryEmit("No file changes found to inspect for this message.")
            return
        }
        val patch = PendingAiPatchBuilder.build(
            currentFiles = emptyMap(),
            proposedFiles = extracted,
            isFreshAppRequest = true,
            title = "Message Snapshot"
        )
        if (patch != null) {
            _inspectedDiffPatch.value = patch
        }
    }

    fun dismissInspectedDiff() {
        _inspectedDiffPatch.value = null
    }

    fun reapplyInspectedDiff(selectedPaths: Set<String>) {
        val patch = _inspectedDiffPatch.value ?: return
        _inspectedDiffPatch.value = null
        val appliedFiles = PendingAiPatchBuilder.applySelection(patch, selectedPaths)
        val appliedCount = patch.changes.count { it.path in selectedPaths }
        if (appliedCount == 0) {
            _snackbarEvents.tryEmit("No files selected — workspace unchanged.")
            return
        }
        val before = LinkedHashMap(_projectFiles.value)
        syncTargetTypeForFiles(appliedFiles, patch.isFreshAppRequest)
        applyProjectFiles(appliedFiles, persist = true)
        val effectivePatch = PendingAiPatchBuilder.build(
            currentFiles = before,
            proposedFiles = appliedFiles,
            isFreshAppRequest = patch.isFreshAppRequest,
            title = "Re-applied: ${patch.title}"
        )
        if (effectivePatch != null) {
            recordWorkspaceCheckpoint(
                title = "Re-applied: ${patch.title}",
                summary = "Restored $appliedCount selected file(s)",
                beforeFiles = before,
                afterFiles = appliedFiles,
                patch = effectivePatch
            )
        }
        _snackbarEvents.tryEmit("Applied $appliedCount file(s).")
    }

    fun restoreCheckpoint(checkpointId: Long, toBeforeState: Boolean = false) {
        val cp = _checkpoints.value.firstOrNull { it.id == checkpointId } ?: return
        val targetFiles = if (toBeforeState) cp.beforeFiles else cp.afterFiles
        if (targetFiles.isEmpty() && toBeforeState) {
            val before = LinkedHashMap(_projectFiles.value)
            applyProjectFiles(emptyMap(), persist = true)
            PendingAiPatchBuilder.build(before, emptyMap(), isFreshAppRequest = false, title = "Undo v${cp.versionNumber}")
            addTerminalLog(
                type = TerminalLogType.SYSTEM,
                level = ConsoleLogLevel.LOG,
                tag = "CHECKPOINT",
                message = "Reverted v${cp.versionNumber} (${cp.title}) back to empty workspace."
            )
            _snackbarEvents.tryEmit("Undid v${cp.versionNumber}")
            return
        }
        val before = LinkedHashMap(_projectFiles.value)
        syncTargetTypeForFiles(targetFiles, isFreshAppRequest = false)
        applyProjectFiles(targetFiles, persist = true)
        val label = if (toBeforeState) "Undo v${cp.versionNumber}" else "Restored v${cp.versionNumber}"
        val patch = PendingAiPatchBuilder.build(before, targetFiles, isFreshAppRequest = false, title = label)
        if (patch != null) {
            recordWorkspaceCheckpoint(
                title = label,
                summary = cp.title,
                beforeFiles = before,
                afterFiles = targetFiles,
                patch = patch
            )
        }
        addTerminalLog(
            type = TerminalLogType.SYSTEM,
            level = ConsoleLogLevel.TIP,
            tag = "CHECKPOINT",
            message = "$label (${targetFiles.size} files)"
        )
        _snackbarEvents.tryEmit("$label • ${targetFiles.size} file(s)")
    }

    private fun syncTargetTypeForFiles(files: Map<String, String>, isFreshAppRequest: Boolean) {
        val isNative = ApkBuilder.isNativeAndroidProject(files)
        if (isNative && _aiSettings.value.projectTargetType != ProjectTargetType.NATIVE_ANDROID) {
            setProjectTargetType(ProjectTargetType.NATIVE_ANDROID)
        } else if (!isNative && isFreshAppRequest &&
            _aiSettings.value.projectTargetType != ProjectTargetType.WEB_APP
        ) {
            setProjectTargetType(ProjectTargetType.WEB_APP)
        }
    }

    fun applyPendingAiPatch(selectedPaths: Set<String>) {
        val patch = _pendingAiPatch.value ?: return
        _pendingAiPatch.value = null
        val beforeSnapshot = LinkedHashMap(_projectFiles.value)
        val appliedFiles = PendingAiPatchBuilder.applySelection(patch, selectedPaths)
        val appliedCount = patch.changes.count { it.path in selectedPaths }
        if (appliedCount == 0) {
            _snackbarEvents.tryEmit("No files selected — workspace unchanged.")
            return
        }
        syncTargetTypeForFiles(appliedFiles, patch.isFreshAppRequest)
        applyProjectFiles(appliedFiles, persist = true)
        val cp = recordWorkspaceCheckpoint(
            title = patch.title,
            summary = "Applied $appliedCount/${patch.changes.size} file(s)",
            beforeFiles = beforeSnapshot,
            afterFiles = appliedFiles,
            patch = patch
        )
        _autoAppliedBuildEvent.tryEmit(patch.isFreshAppRequest)
        addTerminalLog(
            type = TerminalLogType.SYSTEM,
            level = ConsoleLogLevel.LOG,
            tag = "AI_DIFF",
            message = "v${cp.versionNumber} applied ($appliedCount/${patch.changes.size} files from ${patch.title})."
        )
        _snackbarEvents.tryEmit("v${cp.versionNumber} applied • $appliedCount file(s).")
    }

    fun dismissPendingAiPatch() {
        if (_pendingAiPatch.value != null) {
            _pendingAiPatch.value = null
            _snackbarEvents.tryEmit("Discarded pending AI changes.")
        }
    }

    private val _aiRefactorState = MutableStateFlow<AiRefactorUiState>(AiRefactorUiState.Idle)
    val aiRefactorState: StateFlow<AiRefactorUiState> = _aiRefactorState.asStateFlow()

    private var aiRefactorJob: Job? = null
    private val aiRefactorIdCounter = AtomicLong(0L)
    private var lastRefactorInvoker: (() -> Unit)? = null

    private var aiFixJob: Job? = null
    private val aiFixIdCounter = AtomicLong(0L)
    private var lastPrePatchFilesSnapshot: Map<String, String>? = null
    private var lastAiFixInvoker: (() -> Unit)? = null
    private var lastAiFixChatFallbackPrompt: String? = null

    fun fixDiagnosticWithAi(diagnostic: CodeDiagnostic) {
        val invoke = {
            val files = _projectFiles.value
            val prompt = AiFixPatchEngine.buildDiagnosticsFixPrompt(
                diagnostics = listOf(diagnostic),
                projectFiles = files,
                targetType = _aiSettings.value.projectTargetType
            )
            addTerminalLog(
                type = TerminalLogType.AI,
                level = ConsoleLogLevel.LOG,
                tag = "AI_FIX",
                message = "Analyzing ${diagnostic.code} in ${diagnostic.filePath}:${diagnostic.lineNumber}",
                details = diagnostic.message,
                source = diagnostic.filePath,
                lineNumber = diagnostic.lineNumber
            )
            runOneTapAiFix(
                title = "Fix ${diagnostic.filePath.substringAfterLast('/')}:${diagnostic.lineNumber}",
                targetSummary = "${diagnostic.code} • ${diagnostic.message}",
                targetLabel = "${diagnostic.filePath}:${diagnostic.lineNumber}",
                issueCount = 1,
                analysisPrompt = prompt
            )
        }
        lastAiFixInvoker = invoke
        invoke()
    }

    fun fixAllErrorsWithAi() {
        val errors = _compilationStatus.value.diagnostics
            .filter { it.severity == DiagnosticSeverity.ERROR }
            .ifEmpty { _compilationStatus.value.diagnostics }
            .take(8)
        if (errors.isEmpty()) {
            val consoleErrs = _consoleLogs.value.filter { it.level == ConsoleLogLevel.ERROR }
            if (consoleErrs.isNotEmpty()) {
                fixAllConsoleErrorsWithAi()
            } else {
                fixAllTerminalErrorsWithAi()
            }
            return
        }
        val invoke = {
            val files = _projectFiles.value
            val prompt = AiFixPatchEngine.buildDiagnosticsFixPrompt(
                diagnostics = errors,
                projectFiles = files,
                targetType = _aiSettings.value.projectTargetType
            )
            addTerminalLog(
                type = TerminalLogType.AI,
                level = ConsoleLogLevel.LOG,
                tag = "AI_FIX",
                message = "Analyzing ${errors.size} compilation/runtime diagnostic(s) with AI",
                source = "ai_autofix"
            )
            runOneTapAiFix(
                title = "Fix ${errors.size} Compilation Issue${if (errors.size == 1) "" else "s"}",
                targetSummary = errors.firstOrNull()?.let { "${it.filePath}:${it.lineNumber} — ${it.message}" }
                    ?: "Static & runtime diagnostics",
                targetLabel = "${errors.size} diagnostics",
                issueCount = errors.size,
                analysisPrompt = prompt
            )
        }
        lastAiFixInvoker = invoke
        invoke()
    }

    fun fixConsoleErrorWithAi(entry: ConsoleLogEntry) {
        val resolvedPath = resolveRuntimeSourcePath(entry.sourceId, entry.message)
        val invoke = {
            val files = _projectFiles.value
            val prompt = AiFixPatchEngine.buildConsoleErrorsFixPrompt(
                consoleErrors = listOf(entry),
                projectFiles = files,
                targetType = _aiSettings.value.projectTargetType
            )
            addTerminalLog(
                type = TerminalLogType.AI,
                level = ConsoleLogLevel.LOG,
                tag = "AI_FIX",
                message = "Analyzing runtime error in $resolvedPath${if (entry.lineNumber > 0) ":${entry.lineNumber}" else ""}",
                details = entry.message,
                source = resolvedPath,
                lineNumber = entry.lineNumber
            )
            runOneTapAiFix(
                title = "Fix Console Error",
                targetSummary = entry.message,
                targetLabel = if (entry.lineNumber > 0) "$resolvedPath:${entry.lineNumber}" else resolvedPath,
                issueCount = 1,
                analysisPrompt = prompt
            )
        }
        lastAiFixInvoker = invoke
        invoke()
    }

    fun fixAllConsoleErrorsWithAi() {
        val errors = _consoleLogs.value.filter { it.level == ConsoleLogLevel.ERROR }.takeLast(6)
        if (errors.isEmpty()) return
        val invoke = {
            val files = _projectFiles.value
            val prompt = AiFixPatchEngine.buildConsoleErrorsFixPrompt(
                consoleErrors = errors,
                projectFiles = files,
                targetType = _aiSettings.value.projectTargetType
            )
            addTerminalLog(
                type = TerminalLogType.AI,
                level = ConsoleLogLevel.LOG,
                tag = "AI_FIX",
                message = "Analyzing ${errors.size} runtime console error(s) with AI",
                source = "ai_autofix"
            )
            runOneTapAiFix(
                title = "Fix ${errors.size} Console Error${if (errors.size == 1) "" else "s"}",
                targetSummary = errors.lastOrNull()?.message.orEmpty(),
                targetLabel = "${errors.size} console error(s)",
                issueCount = errors.size,
                analysisPrompt = prompt
            )
        }
        lastAiFixInvoker = invoke
        invoke()
    }

    fun fixTerminalErrorWithAi(entry: TerminalLogEntry) {
        val sourceHint = entry.source.orEmpty().ifBlank { entry.tag }
        val resolvedPath = resolveRuntimeSourcePath(sourceHint, entry.message)
        val isAiParseFailure = entry.tag.equals("AI_PARSE", ignoreCase = true)
        if (isAiParseFailure && _projectFiles.value.isEmpty()) {
            val lastUserPrompt = messages.value.lastOrNull { it.isUser }?.text?.trim()
            if (!lastUserPrompt.isNullOrBlank()) {
                _selectedTab.value = TAB_CHAT
                _snackbarEvents.tryEmit("Retrying generation in Chat with complete output…")
                sendMessage(
                    userPrompt = "$lastUserPrompt\n\nKeep the code concise and self-contained so all files finish cleanly inside the JSON response.",
                    forceFreshApp = true
                )
            } else {
                _snackbarEvents.tryEmit("No previous prompt found to retry. Send a prompt in Chat first.")
            }
            return
        }
        val invoke = {
            val files = _projectFiles.value
            val prompt = AiFixPatchEngine.buildTerminalLogsFixPrompt(
                errorLogs = listOf(entry),
                diagnostics = _compilationStatus.value.diagnostics.take(4),
                projectFiles = files,
                targetType = _aiSettings.value.projectTargetType
            )
            addTerminalLog(
                type = TerminalLogType.AI,
                level = ConsoleLogLevel.LOG,
                tag = "AI_FIX",
                message = "Analyzing terminal error (${entry.tag})",
                details = entry.message,
                source = resolvedPath,
                lineNumber = entry.lineNumber
            )
            runOneTapAiFix(
                title = "Fix Terminal Error (${entry.tag})",
                targetSummary = entry.message,
                targetLabel = if (entry.lineNumber > 0) "$resolvedPath:${entry.lineNumber}" else entry.tag,
                issueCount = 1,
                analysisPrompt = prompt
            )
        }
        lastAiFixInvoker = invoke
        invoke()
    }

    fun fixAllTerminalErrorsWithAi() {
        val errors = _terminalLogs.value
            .filter { it.type == TerminalLogType.ERROR || it.level == ConsoleLogLevel.ERROR }
            .takeLast(6)
        if (errors.isEmpty()) {
            val diags = _compilationStatus.value.diagnostics
            if (diags.isNotEmpty()) {
                fixAllErrorsWithAi()
            }
            return
        }
        val invoke = {
            val files = _projectFiles.value
            val prompt = AiFixPatchEngine.buildTerminalLogsFixPrompt(
                errorLogs = errors,
                diagnostics = _compilationStatus.value.diagnostics.take(6),
                projectFiles = files,
                targetType = _aiSettings.value.projectTargetType
            )
            addTerminalLog(
                type = TerminalLogType.AI,
                level = ConsoleLogLevel.LOG,
                tag = "AI_FIX",
                message = "Analyzing ${errors.size} terminal error(s) with AI",
                source = "ai_autofix"
            )
            runOneTapAiFix(
                title = "Fix ${errors.size} Console & Build Error${if (errors.size == 1) "" else "s"}",
                targetSummary = errors.lastOrNull()?.message.orEmpty(),
                targetLabel = "${errors.size} error log(s)",
                issueCount = errors.size,
                analysisPrompt = prompt
            )
        }
        lastAiFixInvoker = invoke
        invoke()
    }

    fun openCompilerLogAutoFixDialog() {
        _showCompilerLogAutoFixDialog.value = true
    }

    fun dismissCompilerLogAutoFixDialog() {
        _showCompilerLogAutoFixDialog.value = false
    }

    fun getActiveCompilerErrorLogSeed(): String {
        val logLines = _terminalLogs.value
            .filter { it.type == TerminalLogType.ERROR || it.level == ConsoleLogLevel.ERROR }
            .takeLast(12)
            .map { entry ->
                val detail = entry.details?.takeIf { it.isNotBlank() }?.let { "\n$it" }.orEmpty()
                "${entry.message}$detail"
            }
        if (logLines.isNotEmpty()) return logLines.joinToString("\n")
        return _compilationStatus.value.diagnostics
            .take(10)
            .joinToString("\n") { diag ->
                "e: ${diag.filePath}:${diag.lineNumber}:1 ${diag.message}"
            }
    }

    /**
     * Parses raw compiler/build logs with CompilerLogAutoFixEngine, asks the AI for patches,
     * and immediately writes the returned fixes into the active workspace files without
     * asking for confirmation (while saving an Undo snapshot in memory).
     */
    fun autoFixCompilerErrorLogs(rawLog: String) {
        val effectiveLog = rawLog.trim().ifBlank { getActiveCompilerErrorLogSeed() }
        if (effectiveLog.isBlank()) {
            _snackbarEvents.tryEmit("Paste compiler error logs or run a check first")
            return
        }

        val invoke = {
            val files = _projectFiles.value
            val parsedErrors = CompilerLogAutoFixEngine.parseCompilerLogs(effectiveLog, files)
            val prompt = CompilerLogAutoFixEngine.buildCompilerLogAutoFixPrompt(
                parsedErrors = parsedErrors,
                rawLog = effectiveLog,
                projectFiles = files,
                targetType = _aiSettings.value.projectTargetType
            )
            val count = parsedErrors.size.coerceAtLeast(1)
            addTerminalLog(
                type = TerminalLogType.AI,
                level = ConsoleLogLevel.LOG,
                tag = "AUTO_FIX",
                message = "Parsed ${parsedErrors.size} compiler error(s) — auto-applying AI fixes to active workspace",
                details = parsedErrors.take(6).joinToString("\n") {
                    val loc = it.filePath?.let { p -> if (it.line > 0) "$p:${it.line}" else p } ?: it.kind.label
                    "[$loc] ${it.message}"
                }.ifBlank { effectiveLog.take(400) },
                source = "compiler_auto_fix"
            )
            _showCompilerLogAutoFixDialog.value = false
            runOneTapAiFix(
                title = "Auto-Fixing $count Compiler Error${if (count == 1) "" else "s"}",
                targetSummary = parsedErrors.firstOrNull()?.message ?: "Matched compiler log against workspace files",
                targetLabel = "$count compiler error(s)",
                issueCount = count,
                analysisPrompt = prompt,
                autoApply = true
            )
        }
        lastAiFixInvoker = invoke
        invoke()
    }

    private fun runOneTapAiFix(
        title: String,
        targetSummary: String,
        targetLabel: String,
        issueCount: Int,
        analysisPrompt: String,
        autoApply: Boolean = false
    ) {
        val settings = _aiSettings.value
        lastAiFixChatFallbackPrompt = analysisPrompt
        if (!hasRequiredApiKey(settings)) {
            _aiFixState.value = AiFixUiState.Error(
                title = title,
                message = "Add an API key for ${settings.selectedProvider.displayName} in Settings, or switch to a configured provider.",
                needsApiKey = true
            )
            _snackbarEvents.tryEmit("Please add your API key in Settings")
            return
        }

        val snapshotFiles = _projectFiles.value
        if (snapshotFiles.isEmpty()) {
            _aiFixState.value = AiFixUiState.Error(
                title = title,
                message = "No project files are currently loaded to patch."
            )
            return
        }

        val totalWorkspaceChars = snapshotFiles.values.sumOf { it.length }
        val expectedOutputChars = AiProgressCalculator.estimateExpectedChars(
            sourceFilesCharCount = (totalWorkspaceChars * 0.6).toInt().coerceAtLeast(1600),
            minChars = 1400,
            maxChars = 12000
        )

        fun updateAnalyzing(
            percent: Int,
            stage: String,
            receivedChars: Int = 0
        ) {
            val prev = _aiFixState.value as? AiFixUiState.Analyzing
            val monotonicPercent = maxOf(prev?.progressPercent ?: 1, percent).coerceIn(1, 100)
            _aiFixState.value = AiFixUiState.Analyzing(
                title = title,
                targetSummary = targetSummary.ifBlank { "Analyzing logs and source code…" },
                issueCount = issueCount,
                progressPercent = monotonicPercent,
                stageLabel = stage,
                receivedChars = receivedChars,
                estimatedTokens = if (receivedChars > 0) (receivedChars / 4).coerceAtLeast(1) else 0
            )
        }

        aiFixJob?.cancel()
        updateAnalyzing(
            percent = AiProgressCalculator.STAGE_PARSING_LOGS,
            stage = "Parsing error logs & source context…"
        )

        aiFixJob = viewModelScope.launch {
            val startedAt = System.currentTimeMillis()
            val buffer = StringBuilder()
            try {
                updateAnalyzing(
                    percent = AiProgressCalculator.STAGE_CONNECTING_PROVIDER,
                    stage = "Connecting to ${settings.selectedProvider.displayName}…"
                )
                streamWithSmartFallback(
                    initialSettings = settings,
                    systemContext = appendUserSystemInstructions(
                        baseInstruction = AiFixPatchEngine.FIX_SYSTEM_PROMPT,
                        customInstructions = settings.customSystemInstructions
                    ),
                    userPrompt = analysisPrompt,
                    priorHistory = emptyList(),
                    buffer = buffer,
                    emitToChatUiState = false,
                    onProgress = { receivedChars, statusNote ->
                        if (!statusNote.isNullOrBlank()) {
                            updateAnalyzing(
                                percent = if (receivedChars > 0) {
                                    AiProgressCalculator.streamingPercent(receivedChars, expectedOutputChars)
                                } else {
                                    AiProgressCalculator.STAGE_CONNECTING_PROVIDER
                                },
                                stage = statusNote,
                                receivedChars = receivedChars
                            )
                        } else if (receivedChars > 0) {
                            val currentPct = (_aiFixState.value as? AiFixUiState.Analyzing)?.progressPercent
                                ?: AiProgressCalculator.STAGE_STREAM_START
                            val nextPct = AiProgressCalculator.streamingPercent(
                                receivedChars = receivedChars,
                                expectedChars = expectedOutputChars,
                                currentPercent = currentPct
                            )
                            updateAnalyzing(
                                percent = nextPct,
                                stage = "Streaming patch… (${AiProgressCalculator.formatBytes(receivedChars)})",
                                receivedChars = receivedChars
                            )
                        }
                    }
                )

                val elapsedMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                val modelUsed = _aiSettings.value.modelName.ifBlank {
                    resolveFreeModel(settings.selectedProvider, settings.modelName)
                }
                val rawResponse = buffer.toString()
                updateAnalyzing(
                    percent = AiProgressCalculator.STAGE_PARSING_RESPONSE,
                    stage = "Parsing patch & computing diffs…",
                    receivedChars = rawResponse.length
                )
                val proposal = withContext(Dispatchers.Default) {
                    AiFixPatchEngine.parseAiFixResponse(
                        proposalId = aiFixIdCounter.incrementAndGet(),
                        rawResponse = rawResponse,
                        currentFiles = snapshotFiles,
                        title = title,
                        targetLabel = targetLabel,
                        modelUsed = modelUsed,
                        durationMs = elapsedMs
                    )
                }

                if (proposal == null) {
                    addTerminalLog(
                        type = TerminalLogType.AI,
                        level = ConsoleLogLevel.WARNING,
                        tag = "AI_FIX",
                        message = "AI did not produce an applicable file diff ($modelUsed)",
                        details = rawResponse.take(600),
                        source = "ai_autofix"
                    )
                    _aiFixState.value = AiFixUiState.Error(
                        title = title,
                        message = "AI did not return concrete file changes. You can retry or send the logs directly to Chat."
                    )
                } else if (autoApply) {
                    updateAnalyzing(
                        percent = AiProgressCalculator.STAGE_APPLYING_AND_CHECKING,
                        stage = "Applying patch & running checks…",
                        receivedChars = rawResponse.length
                    )
                    applyAiFixProposalImmediately(proposal, sourceTag = "AUTO_FIX")
                } else {
                    updateAnalyzing(
                        percent = AiProgressCalculator.STAGE_COMPLETE,
                        stage = "Patch ready",
                        receivedChars = rawResponse.length
                    )
                    addTerminalLog(
                        type = TerminalLogType.AI,
                        level = ConsoleLogLevel.TIP,
                        tag = "AI_FIX",
                        message = "Patch ready in ${elapsedMs}ms • ${proposal.patchFiles.size} file(s) (+${proposal.totalAddedLines}/-${proposal.totalRemovedLines})",
                        details = "${proposal.rootCause}\n${proposal.summary}",
                        source = modelUsed
                    )
                    _aiFixState.value = AiFixUiState.Ready(proposal)
                }
            } catch (e: MissingApiKeyException) {
                _aiFixState.value = AiFixUiState.Error(
                    title = title,
                    message = "Missing API key for ${settings.selectedProvider.displayName}.",
                    needsApiKey = true
                )
            } catch (e: TimeoutCancellationException) {
                addTerminalLog(
                    type = TerminalLogType.ERROR,
                    level = ConsoleLogLevel.ERROR,
                    tag = "AI_FIX",
                    message = "AI fix analysis timed out",
                    source = "ai_autofix"
                )
                _aiFixState.value = AiFixUiState.Error(
                    title = title,
                    message = "Analysis timed out. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Failed to analyze logs with AI."
                addTerminalLog(
                    type = TerminalLogType.ERROR,
                    level = ConsoleLogLevel.ERROR,
                    tag = "AI_FIX",
                    message = "AI fix failed: $msg",
                    details = e.stackTraceToString().take(800),
                    source = "ai_autofix"
                )
                _aiFixState.value = AiFixUiState.Error(
                    title = title,
                    message = msg
                )
            }
        }
    }

    fun applyAiFixPatch() {
        val ready = _aiFixState.value as? AiFixUiState.Ready ?: return
        applyAiFixProposalImmediately(ready.proposal, sourceTag = "PATCH")
    }

    private fun applyAiFixProposalImmediately(
        proposal: AiFixProposal,
        sourceTag: String
    ) {
        lastPrePatchFilesSnapshot = _projectFiles.value
        applyProjectFiles(proposal.fullMergedFiles, persist = true)
        runStaticDiagnosticsSync(proposal.fullMergedFiles, clearRuntime = true, logSummary = true)
        _previewHtml.value = combineProjectFiles(proposal.fullMergedFiles)

        val currentStatus = _compilationStatus.value
        val patchedPaths = proposal.patchFiles.map { it.path }

        val sid = _currentSessionId.value
        if (sid != null) {
            viewModelScope.launch {
                val heading = if (sourceTag == "AUTO_FIX") "Auto-Applied Compiler Fix" else "Applied AI Fix"
                val note = buildString {
                    appendLine("**$heading:** ${proposal.title}")
                    appendLine("Root cause: ${proposal.rootCause}")
                    appendLine("Patched files: ${patchedPaths.joinToString(", ")}")
                }
                val msgId = chatRepository.saveMessage(sessionId = sid, role = "assistant", content = note)
                syncMessageToCloud(sid, msgId, "assistant", note)
            }
        }

        val verb = if (sourceTag == "AUTO_FIX") "Auto-applied" else "Applied"
        addTerminalLog(
            type = TerminalLogType.AI,
            level = ConsoleLogLevel.TIP,
            tag = sourceTag,
            message = "$verb patch to ${patchedPaths.size} file(s): ${patchedPaths.joinToString(", ")}",
            details = "${proposal.rootCause}\n${proposal.summary}",
            source = patchedPaths.firstOrNull()
        )
        _toastEvents.tryEmit("$verb AI fix to ${patchedPaths.size} file(s)")
        _aiFixState.value = AiFixUiState.Applied(
            title = proposal.title.replaceFirst("Auto-Fixing ", "Auto-Fixed "),
            patchedFilePaths = patchedPaths,
            remainingErrors = currentStatus.errorCount,
            remainingWarnings = currentStatus.warningCount,
            canUndo = lastPrePatchFilesSnapshot != null
        )
    }

    fun undoLastAiFixPatch() {
        val snapshot = lastPrePatchFilesSnapshot ?: return
        lastPrePatchFilesSnapshot = null
        applyProjectFiles(snapshot, persist = true)
        runStaticDiagnosticsSync(snapshot, clearRuntime = false, logSummary = true)
        _previewHtml.value = combineProjectFiles(snapshot)
        addTerminalLog(
            type = TerminalLogType.SYSTEM,
            level = ConsoleLogLevel.WARNING,
            tag = "PATCH",
            message = "Reverted last AI patch (${snapshot.size} files restored)",
            source = "ai_autofix"
        )
        _aiFixState.value = AiFixUiState.Idle
        _toastEvents.tryEmit("Reverted AI patch")
    }

    fun cancelAiFix() {
        aiFixJob?.cancel()
        aiFixJob = null
        _aiFixState.value = AiFixUiState.Idle
    }

    fun dismissAiFix() {
        if (_aiFixState.value is AiFixUiState.Analyzing) {
            aiFixJob?.cancel()
            aiFixJob = null
        }
        _aiFixState.value = AiFixUiState.Idle
    }

    fun retryLastAiFix() {
        lastAiFixInvoker?.invoke()
    }

    fun openActiveAiFixInChat() {
        val fallbackPrompt = lastAiFixChatFallbackPrompt
        dismissAiFix()
        if (!fallbackPrompt.isNullOrBlank()) {
            _selectedTab.value = TAB_CHAT
            sendMessage(fallbackPrompt)
        }
    }

    fun requestRefactoring(
        filePath: String,
        targetCode: String,
        scope: RefactorScope,
        goal: RefactorGoal,
        customInstruction: String = "",
        selectionStart: Int = 0,
        selectionEnd: Int = 0
    ) {
        val invoke: () -> Unit = execute@ {
            val settings = _aiSettings.value
            if (!hasRequiredApiKey(settings)) {
                _aiRefactorState.value = AiRefactorUiState.Error(
                    message = "Add an API key for ${settings.selectedProvider.displayName} in Settings to use AI Refactor.",
                    needsApiKey = true
                )
                _snackbarEvents.tryEmit("Please add your API key in Settings")
                return@execute
            }

            val currentFileContent = _projectFiles.value[filePath].orEmpty()
            val effectiveTarget = if (targetCode.isNotBlank()) targetCode else currentFileContent
            if (effectiveTarget.isBlank()) {
                _aiRefactorState.value = AiRefactorUiState.Error(
                    message = "No code available to refactor in $filePath."
                )
                return@execute
            }

            aiRefactorJob?.cancel()
            _aiRefactorState.value = AiRefactorUiState.Analyzing(
                goal = goal,
                filePath = filePath,
                scope = scope,
                targetPreview = effectiveTarget.lines().take(3).joinToString("\n")
            )

            val prompt = AiRefactoringEngine.buildRefactorPrompt(
                filePath = filePath,
                targetCode = effectiveTarget,
                scope = scope,
                goal = goal,
                customInstruction = customInstruction,
                fullFileContext = currentFileContent
            )

            aiRefactorJob = viewModelScope.launch {
                val startedAt = System.currentTimeMillis()
                val buffer = StringBuilder()
                try {
                    streamWithSmartFallback(
                        initialSettings = settings,
                        systemContext = appendUserSystemInstructions(
                            baseInstruction = AiRefactoringEngine.REFACTOR_SYSTEM_PROMPT,
                            customInstructions = settings.customSystemInstructions
                        ),
                        userPrompt = prompt,
                        priorHistory = emptyList(),
                        buffer = buffer,
                        emitToChatUiState = false
                    )

                    val elapsedMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                    val modelUsed = _aiSettings.value.modelName.ifBlank {
                        resolveFreeModel(settings.selectedProvider, settings.modelName)
                    }
                    val rawResponse = buffer.toString()
                    val proposal = withContext(Dispatchers.Default) {
                        AiRefactoringEngine.parseRefactorResponse(
                            proposalId = aiRefactorIdCounter.incrementAndGet(),
                            rawResponse = rawResponse,
                            originalSnippet = effectiveTarget,
                            filePath = filePath,
                            scope = scope,
                            selectionStart = selectionStart,
                            selectionEnd = selectionEnd,
                            goal = goal,
                            customInstruction = customInstruction,
                            modelUsed = modelUsed,
                            durationMs = elapsedMs
                        )
                    }

                    if (proposal == null) {
                        addTerminalLog(
                            type = TerminalLogType.ERROR,
                            level = ConsoleLogLevel.ERROR,
                            tag = "AI_REFACTOR",
                            message = "AI refactor failed to produce valid code output ($modelUsed)",
                            details = rawResponse.take(600),
                            source = "ai_refactor"
                        )
                        _aiRefactorState.value = AiRefactorUiState.Error(
                            message = "AI did not return a valid replacement code block. Try again or refine the instructions."
                        )
                    } else {
                        addTerminalLog(
                            type = TerminalLogType.AI,
                            level = ConsoleLogLevel.TIP,
                            tag = "AI_REFACTOR",
                            message = "Refactoring ready in ${elapsedMs}ms • +${proposal.addedLines}/-${proposal.removedLines} lines (${goal.title})",
                            details = proposal.explanation,
                            source = modelUsed
                        )
                        _aiRefactorState.value = AiRefactorUiState.Ready(proposal)
                    }
                } catch (e: MissingApiKeyException) {
                    _aiRefactorState.value = AiRefactorUiState.Error(
                        message = "Missing API key for ${settings.selectedProvider.displayName}.",
                        needsApiKey = true
                    )
                } catch (e: TimeoutCancellationException) {
                    _aiRefactorState.value = AiRefactorUiState.Error(
                        message = "Refactoring request timed out. Please try again."
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val msg = e.localizedMessage ?: "Failed to generate refactoring proposal."
                    _aiRefactorState.value = AiRefactorUiState.Error(message = msg)
                }
            }
        }
        lastRefactorInvoker = invoke
        invoke()
    }

    fun applyRefactorProposal(proposal: RefactorProposal): String {
        val currentContent = _projectFiles.value[proposal.filePath].orEmpty()
        val updatedFileContent = if (proposal.scope == RefactorScope.CURRENT_FILE) {
            proposal.optimizedSnippet
        } else {
            val start = proposal.selectionStart.coerceIn(0, currentContent.length)
            val end = proposal.selectionEnd.coerceIn(start, currentContent.length)
            if (start < end) {
                currentContent.substring(0, start) + proposal.optimizedSnippet + currentContent.substring(end)
            } else if (currentContent.contains(proposal.originalSnippet)) {
                currentContent.replaceFirst(proposal.originalSnippet, proposal.optimizedSnippet)
            } else {
                proposal.optimizedSnippet
            }
        }

        updateFileContent(proposal.filePath, updatedFileContent)
        _aiRefactorState.value = AiRefactorUiState.Applied(
            goal = proposal.goal,
            filePath = proposal.filePath,
            summary = proposal.explanation
        )
        addTerminalLog(
            type = TerminalLogType.AI,
            level = ConsoleLogLevel.TIP,
            tag = "AI_REFACTOR",
            message = "Applied ${proposal.goal.title} refactoring to ${proposal.filePath}",
            details = "+${proposal.addedLines} / -${proposal.removedLines} lines",
            source = "ai_refactor"
        )
        return updatedFileContent
    }

    fun cancelRefactor() {
        aiRefactorJob?.cancel()
        aiRefactorJob = null
        _aiRefactorState.value = AiRefactorUiState.Idle
    }

    fun dismissRefactor() {
        if (_aiRefactorState.value is AiRefactorUiState.Analyzing) {
            aiRefactorJob?.cancel()
            aiRefactorJob = null
        }
        _aiRefactorState.value = AiRefactorUiState.Idle
    }

    fun retryLastRefactor() {
        lastRefactorInvoker?.invoke()
    }

    fun updateFileContent(path: String, newContent: String) {
        val current = _projectFiles.value.toMutableMap()
        if (current[path] == newContent) return
        current[path] = newContent
        _projectFiles.value = current

        isCompilingFlag = true
        refreshCompilationSnapshot()

        diagnosticsDebounceJob?.cancel()
        diagnosticsDebounceJob = viewModelScope.launch {
            delay(260L)
            val snapshot = _projectFiles.value
            val startedNs = System.nanoTime()
            val analyzed = withContext(Dispatchers.Default) {
                CodeDiagnosticsEngine.analyzeProject(snapshot)
            }
            lastCompileDurationMs = ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(1L)
            lastCompiledAtMs = System.currentTimeMillis()
            _staticDiagnostics.value = analyzed
            if (ApkBuilder.isNativeAndroidProject(snapshot)) {
                isCompilingFlag = false
            }
            refreshCompilationSnapshot()
        }

        previewDebounceJob?.cancel()
        previewDebounceJob = viewModelScope.launch {
            delay(PREVIEW_DEBOUNCE_MS)
            val snapshot = _projectFiles.value
            val startedNs = System.nanoTime()
            val analyzed = withContext(Dispatchers.Default) {
                CodeDiagnosticsEngine.analyzeProject(snapshot)
            }
            _staticDiagnostics.value = analyzed
            _runtimeDiagnostics.value = emptyList()
            lastCompileDurationMs = ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(1L)
            lastCompiledAtMs = System.currentTimeMillis()
            isCompilingFlag = false
            _previewHtml.value = combineProjectFiles(snapshot)
            refreshCompilationSnapshot()
            if (snapshot.isNotEmpty()) {
                logCompilationDiagnosticsToTerminal(
                    diagnostics = analyzed,
                    fileCount = snapshot.size,
                    elapsedMs = lastCompileDurationMs,
                    forceLogClean = false
                )
            }
        }

        filePersistJob?.cancel()
        if (_aiSettings.value.autoSaveEnabled) {
            val sid = _currentSessionId.value
            val snapshot = _projectFiles.value
            filePersistJob = viewModelScope.launch {
                delay(PREVIEW_DEBOUNCE_MS)
                persistSingleProjectFileToInternalStorage(sid, path, newContent)
                if (sid != null) {
                    syncSessionMetadataAndFilesToCloud(sid, snapshot)
                }
            }
        }
    }

    fun refreshPreviewNow() {
        diagnosticsDebounceJob?.cancel()
        previewDebounceJob?.cancel()
        val files = _projectFiles.value
        runStaticDiagnosticsSync(files, clearRuntime = true)
        _previewHtml.value = combineProjectFiles(files)
    }

    fun addConsoleLog(
        level: ConsoleLogLevel,
        message: String,
        sourceId: String,
        lineNumber: Int
    ) {
        val entry = ConsoleLogEntry(
            id = consoleLogIdCounter.incrementAndGet(),
            level = level,
            message = message,
            sourceId = sourceId.ifBlank { "preview" },
            lineNumber = lineNumber
        )
        _consoleLogs.value = (_consoleLogs.value + entry).takeLast(200)

        if (level == ConsoleLogLevel.ERROR && !sourceId.equals("repl", ignoreCase = true)) {
            reportRuntimeDiagnostic(
                message = message,
                sourceId = sourceId,
                lineNumber = lineNumber,
                severity = DiagnosticSeverity.ERROR,
                code = if (message.contains("PromiseRejection")) "RUNTIME_PROMISE" else "RUNTIME_JS_ERROR"
            )
        }

        val logType = when (level) {
            ConsoleLogLevel.ERROR -> TerminalLogType.ERROR
            ConsoleLogLevel.WARNING -> TerminalLogType.EXECUTION
            else -> TerminalLogType.EXECUTION
        }
        addTerminalLog(
            type = logType,
            level = level,
            tag = "EXEC",
            message = message,
            source = sourceId,
            lineNumber = lineNumber
        )
    }

    fun addTerminalLog(
        type: TerminalLogType,
        level: ConsoleLogLevel = ConsoleLogLevel.LOG,
        tag: String = "TERMINAL",
        message: String,
        details: String? = null,
        source: String? = null,
        lineNumber: Int = 0
    ) {
        val entry = TerminalLogEntry(
            id = terminalLogIdCounter.incrementAndGet(),
            type = type,
            level = level,
            tag = tag,
            message = message,
            details = details,
            source = source,
            lineNumber = lineNumber
        )
        val cap = DeviceMemoryProfile.terminalLogCap()
        val current = _terminalLogs.value
        val dropCount = (current.size + 1 - cap).coerceAtLeast(0)
        val next = ArrayList<TerminalLogEntry>((current.size + 1 - dropCount).coerceAtLeast(1))
        for (i in dropCount until current.size) {
            next.add(current[i])
        }
        next.add(entry)
        _terminalLogs.value = next
    }

    fun trimMemoryForPressure(severe: Boolean) {
        val logKeep = if (severe) 60 else DeviceMemoryProfile.terminalLogCap(lowRam = true)
        val currentTerminal = _terminalLogs.value
        if (currentTerminal.size > logKeep) {
            _terminalLogs.value = currentTerminal.takeLast(logKeep)
        }
        val currentConsole = _consoleLogs.value
        if (currentConsole.size > logKeep) {
            _consoleLogs.value = currentConsole.takeLast(logKeep)
        }
        val diagKeep = if (severe) 10 else DeviceMemoryProfile.runtimeDiagnosticsCap(lowRam = true)
        val currentDiag = _runtimeDiagnostics.value
        if (currentDiag.size > diagKeep) {
            _runtimeDiagnostics.value = currentDiag.takeLast(diagKeep)
        }
        CodeSyntaxHighlighter.clearCache()
    }

    fun logBuildEvent(message: String, isError: Boolean = false, details: String? = null) {
        addTerminalLog(
            type = if (isError) TerminalLogType.ERROR else TerminalLogType.BUILD,
            level = if (isError) ConsoleLogLevel.ERROR else ConsoleLogLevel.LOG,
            tag = "BUILD",
            message = message,
            details = details,
            source = "gradle_builder"
        )
    }

    fun clearTerminalLogs() {
        _terminalLogs.value = emptyList()
        _consoleLogs.value = emptyList()
    }

    fun clearConsoleLogs() {
        clearTerminalLogs()
    }

    fun cancelTerminalCommand() {
        val activeTask = _activeTerminalTaskName.value
        terminalCommandJob?.cancel()
        terminalCommandJob = null
        _isTerminalCommandRunning.value = false
        _activeTerminalTaskName.value = null
        addTerminalLog(
            type = TerminalLogType.BUILD,
            level = ConsoleLogLevel.WARNING,
            tag = "CANCEL",
            message = "Cancelled active command${if (!activeTask.isNullOrBlank()) " ($activeTask)" else ""}.",
            source = "terminal_repl"
        )
    }

    fun executeTerminalCommand(command: String) {
        val trimmed = command.trim()
        if (trimmed.isBlank()) return

        val existingHistory = _terminalCommandHistory.value
        if (existingHistory.lastOrNull() != trimmed) {
            _terminalCommandHistory.value = (existingHistory + trimmed).takeLast(50)
        }

        val chainedCommands = TerminalCommandEngine.splitChainedCommands(trimmed)
        if (chainedCommands.isEmpty()) return

        terminalCommandJob?.cancel()
        terminalCommandJob = viewModelScope.launch {
            _isTerminalCommandRunning.value = true
            try {
                for (subCommand in chainedCommands) {
                    addTerminalLog(
                        type = TerminalLogType.EXECUTION,
                        level = ConsoleLogLevel.LOG,
                        tag = "INPUT",
                        message = "$ $subCommand",
                        source = "terminal_repl"
                    )
                    _activeTerminalTaskName.value = subCommand

                    val lastApkSummary = _lastCompiledApk.value?.let { apk ->
                        val sizeKb = (apk.verification.sizeBytes / 1024L).coerceAtLeast(1L)
                        "${apk.appName} (${apk.packageId}, ${sizeKb} KB)"
                    }
                    val execution = TerminalCommandEngine.executeSingleCommand(
                        rawCommand = subCommand,
                        projectFiles = _projectFiles.value,
                        compilationStatus = _compilationStatus.value,
                        providerDisplayName = _aiSettings.value.selectedProvider.displayName,
                        modelName = _aiSettings.value.modelName,
                        memorySummary = memoryStatus.value?.let { "${it.availMemGb} GB free" } ?: "Normal",
                        buildServerUrl = _aiSettings.value.localBuildServerUrl.trim(),
                        lastApkSummary = lastApkSummary,
                        commandHistory = _terminalCommandHistory.value
                    )

                    execution.emittedLogs.forEach { log ->
                        addTerminalLog(
                            type = log.type,
                            level = log.level,
                            tag = log.tag,
                            message = log.message,
                            details = log.details,
                            source = log.source,
                            lineNumber = log.lineNumber
                        )
                    }

                    if (execution.shouldRunCompilationCheck && _projectFiles.value.isNotEmpty()) {
                        runCompilationCheckNow()
                    }

                    when (val action = execution.action) {
                        is TerminalActionRequest.ClearLogs -> {
                            clearTerminalLogs()
                        }

                        is TerminalActionRequest.OpenApkDialog -> {
                            openBuildApkDialog()
                            addTerminalLog(
                                type = TerminalLogType.BUILD,
                                level = ConsoleLogLevel.TIP,
                                tag = "GRADLE",
                                message = "Opened APK Build & Export dialog.",
                                source = "terminal_repl"
                            )
                        }

                        is TerminalActionRequest.OpenZipExportSheet -> {
                            openWorkspaceExportSheet()
                        }

                        is TerminalActionRequest.TriggerAiFix -> {
                            val totalErrs = _compilationStatus.value.errorCount + totalErrorCount.value
                            if (totalErrs > 0) {
                                fixAllErrorsWithAi()
                            } else {
                                addTerminalLog(
                                    type = TerminalLogType.AI,
                                    level = ConsoleLogLevel.TIP,
                                    tag = "AI",
                                    message = "Workspace is clean — no compile or runtime errors to fix.",
                                    source = "ai_fix"
                                )
                            }
                        }

                        is TerminalActionRequest.RunClean -> {
                            _activeTerminalTaskName.value = ":app:clean"
                            _runtimeDiagnostics.value = emptyList()
                            lastLoggedDiagnosticSignature = null
                            refreshCompilationSnapshot()
                            addTerminalLog(
                                type = TerminalLogType.BUILD,
                                level = ConsoleLogLevel.TIP,
                                tag = "GRADLE",
                                message = "> Task :app:clean\nBUILD SUCCESSFUL • Cleared transient diagnostics and build state.",
                                source = "gradle_clean"
                            )
                        }

                        is TerminalActionRequest.RunBuildPipeline -> {
                            val succeeded = runInlineTerminalBuild(action.variant)
                            if (!succeeded) {
                                break
                            }
                        }

                        is TerminalActionRequest.EvaluateJs -> {
                            val files = _projectFiles.value
                            when {
                                files.isNotEmpty() && !ApkBuilder.isNativeAndroidProject(files) -> {
                                    val html = _previewHtml.value.ifBlank { combineProjectFiles(files) }
                                    val doc = HtmlPreviewParser.parse(html)
                                    val output = HtmlPreviewParser.evaluateNativeExpression(doc, action.expression, 360, 680)
                                    addTerminalLog(
                                        type = TerminalLogType.EXECUTION,
                                        level = ConsoleLogLevel.LOG,
                                        tag = "REPL",
                                        message = "↳ $output",
                                        source = "native_eval"
                                    )
                                }
                                else -> {
                                    addTerminalLog(
                                        type = TerminalLogType.SYSTEM,
                                        level = ConsoleLogLevel.WARNING,
                                        tag = "SHELL",
                                        message = "Unknown command '${action.expression}'. Type 'help' or './gradlew tasks' to see supported commands.",
                                        source = "system"
                                    )
                                    break
                                }
                            }
                        }

                        null -> Unit
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                _isTerminalCommandRunning.value = false
                _activeTerminalTaskName.value = null
            }
        }
    }

    private suspend fun runInlineTerminalBuild(variant: String): Boolean {
        val files = _projectFiles.value
        if (files.isEmpty()) {
            logBuildEvent("BUILD FAILED: Workspace is empty. Generate an app in Chat or Compose Generator before building.", isError = true)
            return false
        }
        val isNative = ApkBuilder.isNativeAndroidProject(files)
        val appTitle = files.entries.firstOrNull { (k, _) ->
            k.endsWith("strings.xml", ignoreCase = true)
        }?.value?.let { xml ->
            Regex("<string\\s+name=\"app_name\"[^>]*>([\\s\\S]*?)</string>", RegexOption.IGNORE_CASE)
                .find(xml)?.groupValues?.getOrNull(1)?.trim()
                ?.takeIf { it.isNotBlank() && it.length <= 40 }
        } ?: files["index.html"]?.let { html ->
            Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1)?.trim()
                ?.takeIf { it.isNotBlank() && it.length <= 40 }
        } ?: "Ai ApkBuild App"

        val detectedPkg = if (isNative) ApkBuilder.detectMainActivityPackage(files) else "com.apkgod.webapp"
        val safePkg = ApkBuilder.sanitizePackageId(detectedPkg, isNative)
        val serverUrl = _aiSettings.value.localBuildServerUrl.trim().ifBlank { null }
        val taskLabel = ":app:assembleDebug"
        _activeTerminalTaskName.value = taskLabel

        val variantNote = if (variant.equals("Debug", ignoreCase = true)) "" else " (build server produces debug-signed APK; export ZIP for release signing)"
        logBuildEvent("> Executing Gradle task $taskLabel (${files.size} files, $safePkg)$variantNote...")

        val result = GradleBuildWorkerService.executeBuildPipeline(
            context = getApplication(),
            projectFiles = files,
            appTitle = appTitle,
            applicationId = safePkg,
            serverUrl = serverUrl,
            signingConfig = _signingProguardConfig.value,
            onProgress = { phaseLabel, _ ->
                _activeTerminalTaskName.value = phaseLabel
            },
            onLogLine = { line, isError ->
                logBuildEvent(line, isError = isError)
            }
        )

        if (!result.success || result.apkBytes == null) {
            logBuildEvent("BUILD FAILED: ${result.errorMessage ?: "Unable to complete $taskLabel"}", isError = true)
            return false
        }

        val verification = result.verification ?: withContext(Dispatchers.Default) {
            ApkBuilder.verifyApkArchive(result.apkBytes)
        }
        val persistedRecord = withContext(Dispatchers.IO) {
            persistVerifiedCompiledApk(
                appName = appTitle,
                packageId = safePkg,
                apkBytes = result.apkBytes,
                verification = verification
            )
        }
        if (persistedRecord != null) {
            _lastCompiledApk.value = persistedRecord
        }
        addTerminalLog(
            type = TerminalLogType.BUILD,
            level = ConsoleLogLevel.TIP,
            tag = "GRADLE",
            message = "BUILD SUCCESSFUL ($variant) • ${result.apkBytes.size / 1024} KB APK • SHA-256 ${verification.sha256Short}",
            details = "Package: $safePkg\nManifest: ${verification.hasManifest} • Dex: ${verification.hasDex} • Resources: ${verification.hasResources}\nRun 'apk' to install or export this APK.",
            source = "gradle_build_worker"
        )
        runStaticDiagnosticsSync(files, clearRuntime = false, logSummary = false)
        return true
    }

    private fun buildAndroidProjectZip(): ByteArray {
        return ApkBuilder.buildAndroidProjectZip(
            projectFiles = _projectFiles.value,
            signingConfig = _signingProguardConfig.value
        )
    }

    fun buildProjectZipBytes(): ByteArray {
        return WorkspaceArchiveEngine.buildWorkspaceZip(
            projectFiles = _projectFiles.value,
            includeRootFolder = false
        )
    }

    fun openWorkspaceExportSheet() {
        if (_projectFiles.value.isEmpty()) {
            viewModelScope.launch {
                _snackbarEvents.emit("No project yet — start chatting or load the starter template")
            }
            return
        }
        _showWorkspaceExportSheet.value = true
    }

    fun dismissWorkspaceExportSheet() {
        _showWorkspaceExportSheet.value = false
    }

    fun buildWorkspaceArchiveSummary(
        mode: WorkspaceArchiveMode,
        includeRootFolder: Boolean,
        appTitleOverride: String? = null,
        applicationIdOverride: String? = null,
        versionCode: Int = 1,
        versionName: String = "1.0",
        iconTemplateId: String? = null,
        iconBgHex: String? = null
    ): WorkspaceArchiveSummary {
        return WorkspaceArchiveEngine.createArchiveSummary(
            projectFiles = _projectFiles.value,
            mode = mode,
            includeRootFolder = includeRootFolder,
            appTitleOverride = appTitleOverride,
            applicationIdOverride = applicationIdOverride,
            versionCode = versionCode,
            versionName = versionName,
            iconTemplateId = iconTemplateId,
            iconBgHex = iconBgHex
        )
    }

    fun openProjectImportSheet(initialMode: ImportSheetMode = ImportSheetMode.ZIP_UPLOAD) {
        _projectImportInitialMode.value = initialMode
        _importError.value = null
        _showProjectImportSheet.value = true
    }

    fun dismissProjectImportSheet() {
        _showProjectImportSheet.value = false
    }

    fun clearImportReport() {
        _lastImportReport.value = null
        _importError.value = null
        if (_importProgress.value?.isActive != true) {
            _importProgress.value = null
        }
    }

    fun clearImportProgress() {
        if (_importProgress.value?.isActive != true) {
            _importProgress.value = null
        }
    }

    fun cancelProjectImport() {
        if (!_isImportingProject.value && _importProgress.value?.isActive != true) return
        importCancelledFlag.set(true)
        importJob?.cancel()
        _isImportingProject.value = false
        val current = _importProgress.value
        val logEntry = TaskLogEntry(
            id = importLogSeq.getAndIncrement(),
            timestampMs = System.currentTimeMillis(),
            level = TaskLogLevel.WARNING,
            tag = "CANCEL",
            message = "Import cancelled by user."
        )
        _importProgress.value = current?.copy(
            phase = TaskPhase.CANCELLED,
            currentItem = "Cancelled",
            isCancelable = false,
            errorMessage = "Extraction stopped before completion.",
            logs = (current.logs + logEntry).takeLast(120)
        )
        addTerminalLog(
            type = TerminalLogType.SYSTEM,
            level = ConsoleLogLevel.WARNING,
            tag = "IMPORT",
            message = "Project import cancelled by user."
        )
        showToast("Import cancelled")
    }

    fun applyProjectQuickFix(updater: (Map<String, String>) -> Map<String, String>) {
        val updated = updater(_projectFiles.value)
        _projectFiles.value = updated
        if (updated.isNotEmpty() && _activeFilePath.value !in updated.keys) {
            _activeFilePath.value = updated.keys.first()
        }
        runStaticDiagnosticsSync(updated, clearRuntime = false, logSummary = false)
        _lastImportReport.value = _lastImportReport.value?.let { current ->
            current.copy(
                files = updated,
                importedCount = updated.size,
                readinessReport = ProjectBuildChecker.analyze(updated)
            )
        }
        viewModelScope.launch {
            _snackbarEvents.emit("Quick fix applied")
        }
    }

    fun fixImportedProjectErrorsWithAi() {
        val report = _lastImportReport.value ?: return
        val extraDiags = _compilationStatus.value.diagnostics
            .take(8)
            .joinToString("\n") { "- [${it.severity}] ${it.filePath}:${it.lineNumber} ${it.message}" }
        val prompt = ProjectZipImporter.buildFixErrorsPrompt(report, extraDiags)
        selectTab(TAB_CHAT)
        sendMessage(prompt)
    }

    fun completeImportedProjectWithAi() {
        val report = _lastImportReport.value ?: return
        val prompt = ProjectZipImporter.buildCompleteProjectPrompt(report)
        selectTab(TAB_CHAT)
        sendMessage(prompt)
    }

    val sessions: StateFlow<List<ChatSession>> = chatRepository.allSessions
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _currentSessionId = MutableStateFlow<Long?>(null)
    val currentSessionId: StateFlow<Long?> = _currentSessionId.asStateFlow()

    val messages: StateFlow<List<Message>> = _currentSessionId
        .filterNotNull()
        .flatMapLatest { sessionId ->
            chatRepository.messagesForSession(sessionId).map { entities ->
                entities.map { entity ->
                    Message(
                        id = entity.id.toString(),
                        isUser = entity.role == "user",
                        text = entity.content,
                        timestamp = entity.timestamp
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    private val _streamingText = MutableStateFlow<String?>(null)
    val streamingText: StateFlow<String?> = _streamingText.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()
    val isLoading: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _aiCompletions = MutableStateFlow(AiCompletionState())
    val aiCompletions: StateFlow<AiCompletionState> = _aiCompletions.asStateFlow()

    private var completionJob: Job? = null
    private var generationJob: Job? = null
    private var activeStreamSessionId: Long? = null
    private var activeStreamPrompt: String? = null
    private var activeStreamIsFreshApp: Boolean = false
    private var lastFailedPrompt: String? = null

    init {
        val lowRam = DeviceMemoryProfile.initialize(application)
        CodeSyntaxHighlighter.configureMemoryLimits(
            maxChars = DeviceMemoryProfile.syntaxHighlightMaxChars(lowRam),
            cacheEntries = DeviceMemoryProfile.syntaxCacheEntries(lowRam)
        )
        val caches = modelCacheStore.loadAllCaches()
        if (caches.isNotEmpty()) {
            _discoveredModels.value = caches.mapValues { (provider, cache) ->
                ModelDiscoveryService.filterFreeModels(provider, cache.models)
            }
            _detectedModels.value = caches.mapNotNull { (provider, cache) ->
                val freeModels = ModelDiscoveryService.filterFreeModels(provider, cache.models)
                val best = ModelDiscoveryService.selectBestModel(provider, freeModels)
                    ?: cache.detectedBest?.takeIf { ModelDiscoveryService.isFreeModel(provider, it) }
                best?.let { provider to it }
            }.toMap()
        }
        viewModelScope.launch {
            try {
                val savedUsageJson = runCatching { settingsRepository.getApiUsageJson() }.getOrNull()
                ApiUsageRegistry.attachPersistence(savedUsageJson) { jsonPayload ->
                    viewModelScope.launch(Dispatchers.IO) {
                        runCatching { settingsRepository.saveApiUsageJson(jsonPayload) }
                    }
                }

                val loadedSettings = runCatching { settingsRepository.getSettings() }
                    .getOrElse { err ->
                        Log.e("MainViewModel", "Failed to load settings on startup, using defaults", err)
                        settingsRepository.loadInitialDefaults()
                    }
                val safeModel = resolveFreeModel(loadedSettings.selectedProvider, loadedSettings.modelName)
                val normalizedSettings = if (safeModel != loadedSettings.modelName) {
                    loadedSettings.copy(modelName = safeModel).also {
                        if (!hasUserMutatedSettings.get()) {
                            runCatching { settingsRepository.saveSettings(it) }
                        }
                    }
                } else {
                    loadedSettings
                }
                if (!hasUserMutatedSettings.get()) {
                    _aiSettings.value = normalizedSettings
                }
                val effectiveSettings = _aiSettings.value
                val effectiveLowRam = DeviceMemoryProfile.setUserOverride(effectiveSettings.lowRamMode)
                CodeSyntaxHighlighter.configureMemoryLimits(
                    maxChars = DeviceMemoryProfile.syntaxHighlightMaxChars(effectiveLowRam),
                    cacheEntries = DeviceMemoryProfile.syntaxCacheEntries(effectiveLowRam)
                )
                _signingProguardConfig.value = runCatching {
                    settingsRepository.getSigningProguardConfig()
                }.getOrDefault(SigningProguardConfig())
                runCatching {
                    refreshModelsIfStale(effectiveSettings.selectedProvider, overrideSettings = effectiveSettings)
                }

                val latest = chatRepository.getLatestSession()
                if (latest != null) {
                    _currentSessionId.value = latest.id
                    runCatching { restoreLatestHtmlFromSession(latest.id) }
                    runCatching { syncSessionMetadataAndFilesToCloud(latest.id, _projectFiles.value, explicitTitle = latest.title) }
                } else {
                    createInitialSession()
                }
                runCatching { restoreLatestCompiledApkFromDisk() }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e("MainViewModel", "Startup initialization recovered from error", t)
                showToast("Recovered from a startup storage error.")
            }
        }

        refreshLocalModels()
        refreshMemoryStatus()
    }

    private fun sessionProjectDir(sessionId: Long): File =
        File(File(getApplication<Application>().filesDir, "projects"), "session_$sessionId")

    private suspend fun persistProjectFilesToInternalStorage(
        sessionId: Long?,
        files: Map<String, String>
    ) = withContext(Dispatchers.IO) {
        if (sessionId == null) return@withContext
        runCatching {
            val dir = sessionProjectDir(sessionId)
            if (files.isEmpty()) {
                dir.deleteRecursively()
                return@withContext
            }
            val baseCanonical = dir.canonicalFile
            val normalizedTargets = files.keys.map {
                it.trimStart('/').replace('\\', '/').ifBlank { "index.html" }
            }.toSet()

            if (dir.exists()) {
                dir.walkBottomUp().forEach { existing ->
                    if (existing.isFile) {
                        val rel = existing.relativeTo(dir).invariantSeparatorsPath
                        if (rel !in normalizedTargets) {
                            existing.delete()
                        }
                    }
                }
            } else {
                dir.mkdirs()
            }

            files.forEach { (rawPath, content) ->
                val relPath = rawPath.trimStart('/').replace('\\', '/').ifBlank { "index.html" }
                val target = File(dir, relPath).canonicalFile
                if (!target.path.startsWith(baseCanonical.path + File.separator)) return@forEach
                target.parentFile?.mkdirs()
                target.writeText(content)
            }
        }
    }

    private suspend fun persistSingleProjectFileToInternalStorage(
        sessionId: Long?,
        rawPath: String,
        content: String
    ) = withContext(Dispatchers.IO) {
        if (sessionId == null) return@withContext
        runCatching {
            val dir = sessionProjectDir(sessionId)
            if (!dir.exists()) dir.mkdirs()
            val baseCanonical = dir.canonicalFile
            val relPath = rawPath.trimStart('/').replace('\\', '/').ifBlank { "index.html" }
            val target = File(dir, relPath).canonicalFile
            if (!target.path.startsWith(baseCanonical.path + File.separator)) return@withContext
            target.parentFile?.mkdirs()
            target.writeText(content)
        }
    }

    private suspend fun loadProjectFilesFromInternalStorage(sessionId: Long): Map<String, String>? =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = sessionProjectDir(sessionId)
                if (!dir.exists() || !dir.isDirectory) return@runCatching null
                val lowRam = DeviceMemoryProfile.isLowRamDevice
                val maxFiles = if (lowRam) 180 else 350
                val maxFileBytes = 512L * 1024L
                val maxTotalBytes = if (lowRam) 8L * 1024L * 1024L else 16L * 1024L * 1024L
                val files = dir.walkTopDown()
                    .filter { it.isFile && it.length() <= maxFileBytes }
                    .take(maxFiles)
                    .toList()
                if (files.isEmpty()) return@runCatching null
                var totalBytes = 0L
                linkedMapOf<String, String>().apply {
                    files.sortedBy {
                        val rel = it.relativeTo(dir).invariantSeparatorsPath
                        when (rel) {
                            "MainActivity.kt", "app/src/main/java/com/apkgod/nativeapp/MainActivity.kt" -> 0
                            "index.html" -> 1
                            "build.gradle", "build.gradle.kts" -> 2
                            "style.css" -> 3
                            "script.js" -> 4
                            else -> 5
                        }
                    }.forEach { file ->
                        val size = file.length()
                        if (totalBytes + size > maxTotalBytes) return@forEach
                        val text = runCatching { file.readText() }.getOrNull() ?: return@forEach
                        put(file.relativeTo(dir).invariantSeparatorsPath, text)
                        totalBytes += size
                    }
                }
            }.getOrNull()
        }

    private suspend fun createInitialSession(): Long {
        val newId = chatRepository.createSession("New Chat")
        val targetLabel = if (_aiSettings.value.projectTargetType == ProjectTargetType.NATIVE_ANDROID) {
            "Native Android (Kotlin/Compose) app"
        } else {
            "multi-file web or Native Android app"
        }
        val welcomeContent = "Welcome to Ai ApkBuild! Describe the $targetLabel you want to build, or pick prompt templates in Settings."
        val welcomeMsgId = chatRepository.saveMessage(
            sessionId = newId,
            role = "assistant",
            content = welcomeContent
        )
        _currentSessionId.value = newId
        _pendingAiPatch.value = null
        _inspectedDiffPatch.value = null
        _checkpoints.value = emptyList()
        _lastImportReport.value = null
        applyProjectFiles(emptyMap(), persist = false)
        syncSessionMetadataAndFilesToCloud(newId, emptyMap(), explicitTitle = "New Chat")
        syncMessageToCloud(newId, welcomeMsgId, "assistant", welcomeContent)
        return newId
    }

    private fun applyProjectFiles(files: Map<String, String>, persist: Boolean = true) {
        diagnosticsDebounceJob?.cancel()
        previewDebounceJob?.cancel()
        _projectFiles.value = files
        if (files.isEmpty()) {
            _activeFilePath.value = "index.html"
            _selectedPreviewHtmlPath.value = null
            _previewHtml.value = ""
            isCompilingFlag = false
            isWebViewLoadingFlag = false
            _staticDiagnostics.value = emptyList()
            _runtimeDiagnostics.value = emptyList()
            refreshCompilationSnapshot()
        } else {
            if (!files.containsKey(_activeFilePath.value)) {
                val preferredFile = files.keys.firstOrNull { it.endsWith("MainActivity.kt", ignoreCase = true) }
                    ?: files.keys.firstOrNull { it.endsWith(".kt", ignoreCase = true) || it.endsWith(".java", ignoreCase = true) }
                    ?: files.keys.firstOrNull { it.endsWith("index.html", ignoreCase = true) }
                    ?: files.keys.firstOrNull()
                _activeFilePath.value = preferredFile ?: "index.html"
            }
            val currentPreviewEntry = _selectedPreviewHtmlPath.value
            if (currentPreviewEntry != null && !files.containsKey(currentPreviewEntry)) {
                _selectedPreviewHtmlPath.value = null
            }
            val totalChars = files.values.sumOf { it.length }
            if (files.size > 12 || totalChars > 120_000) {
                isCompilingFlag = true
                refreshCompilationSnapshot()
                diagnosticsDebounceJob = viewModelScope.launch {
                    val startedNs = System.nanoTime()
                    val (analyzed, bundledHtml) = withContext(Dispatchers.Default) {
                        val diags = runCatching { CodeDiagnosticsEngine.analyzeProject(files) }.getOrElse { emptyList() }
                        val html = combineProjectFiles(files)
                        diags to html
                    }
                    if (_projectFiles.value === files) {
                        _staticDiagnostics.value = analyzed
                        _runtimeDiagnostics.value = emptyList()
                        lastCompileDurationMs = ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(1L)
                        lastCompiledAtMs = System.currentTimeMillis()
                        isCompilingFlag = false
                        _previewHtml.value = bundledHtml
                        refreshCompilationSnapshot()
                    }
                }
            } else {
                runStaticDiagnosticsSync(files, clearRuntime = true)
                _previewHtml.value = combineProjectFiles(files)
            }
        }
        if (persist) {
            val sid = _currentSessionId.value
            viewModelScope.launch {
                persistProjectFilesToInternalStorage(sid, files)
                if (sid != null) {
                    syncSessionMetadataAndFilesToCloud(sid, files)
                }
            }
        }
    }

    private suspend fun restoreLatestHtmlFromSession(sessionId: Long) {
        val diskFiles = loadProjectFilesFromInternalStorage(sessionId)
        if (!diskFiles.isNullOrEmpty()) {
            applyProjectFiles(diskFiles, persist = false)
            return
        }
        val msgs = chatRepository.getMessagesSnapshot(sessionId)
        val latestProject = msgs.asReversed()
            .filter { it.role != "user" }
            .firstNotNullOfOrNull { extractProjectFiles(it.content) }
        applyProjectFiles(latestProject ?: emptyMap(), persist = !latestProject.isNullOrEmpty())
    }

    fun updateSettings(newSettings: AiSettings) {
        hasUserMutatedSettings.set(true)
        val previous = _aiSettings.value
        val safeModel = resolveFreeModel(newSettings.selectedProvider, newSettings.modelName)
        val sanitizedSettings = if (safeModel != newSettings.modelName) {
            _toastEvents.tryEmit("Only free models are used — selected $safeModel")
            newSettings.copy(modelName = safeModel)
        } else {
            newSettings
        }
        _aiSettings.value = sanitizedSettings
        viewModelScope.launch {
            settingsRepository.saveSettings(sanitizedSettings)
        }
        refreshMemoryStatus()
        if (_aiState.value is AiUiState.Error) {
            _aiState.value = AiUiState.Idle
        }

        val credentialsChanged = when (sanitizedSettings.selectedProvider) {
            ProviderType.GEMINI -> previous.geminiApiKey != sanitizedSettings.geminiApiKey
            ProviderType.GROQ -> previous.groqApiKey != sanitizedSettings.groqApiKey
            ProviderType.OPENROUTER -> previous.openRouterApiKey != sanitizedSettings.openRouterApiKey
            ProviderType.OPENAI -> previous.openAiApiKey != sanitizedSettings.openAiApiKey
            ProviderType.LOCAL -> false
        }
        if (credentialsChanged || previous.selectedProvider != sanitizedSettings.selectedProvider) {
            refreshModels(sanitizedSettings.selectedProvider, overrideSettings = sanitizedSettings)
        } else {
            refreshModelsIfStale(sanitizedSettings.selectedProvider, overrideSettings = sanitizedSettings)
        }
    }

    fun selectModelManual(modelId: String, provider: ProviderType = _aiSettings.value.selectedProvider) {
        val clean = modelId.trim().removePrefix("models/")
        if (clean.isEmpty()) return
        hasUserMutatedSettings.set(true)
        val chosenModel = if (ModelDiscoveryService.isFreeModel(provider, clean)) {
            clean
        } else {
            val freeFallback = resolveFreeModel(provider, null)
            _toastEvents.tryEmit("Only free models are used — selected $freeFallback")
            freeFallback
        }
        val updated = _aiSettings.value.copy(
            selectedProvider = provider,
            modelName = chosenModel,
            autoSelectModel = false
        )
        _aiSettings.value = updated
        viewModelScope.launch {
            settingsRepository.saveSettings(updated)
        }
    }

    fun updateFailoverPriorities(provider: ProviderType, sequence: List<String>) {
        hasUserMutatedSettings.set(true)
        val clean = ModelDiscoveryService.filterFreeModels(provider, sequence)
        val updatedMap = _aiSettings.value.failoverPriorities + (provider to clean)
        val updated = _aiSettings.value.copy(failoverPriorities = updatedMap)
        _aiSettings.value = updated
        viewModelScope.launch {
            settingsRepository.saveSettings(updated)
        }
    }

    fun enableAutoModelSelection(provider: ProviderType = _aiSettings.value.selectedProvider) {
        hasUserMutatedSettings.set(true)
        val bestCached = _detectedModels.value[provider]
            ?.takeIf { ModelDiscoveryService.isFreeModel(provider, it) }
            ?: _discoveredModels.value[provider]?.let { ModelDiscoveryService.selectBestModel(provider, it) }
            ?: provider.defaultModel
        val updated = _aiSettings.value.copy(
            selectedProvider = provider,
            modelName = bestCached,
            autoSelectModel = true
        )
        _aiSettings.value = updated
        viewModelScope.launch {
            settingsRepository.saveSettings(updated)
        }
        refreshModelsIfStale(provider, overrideSettings = updated)
    }

    fun refreshModelsIfStale(
        provider: ProviderType,
        overrideSettings: AiSettings? = null
    ) {
        if (!modelCacheStore.isCacheStale(provider)) return
        val current = overrideSettings ?: _aiSettings.value
        if (!canDiscoverModels(provider, current)) return
        refreshModels(provider, overrideSettings = current)
    }

    fun refreshModels(
        provider: ProviderType,
        overrideSettings: AiSettings? = null,
        applyBestIfAuto: Boolean = true
    ) {
        if (_refreshingProviders.value.contains(provider)) return
        val effectiveSettings = overrideSettings ?: _aiSettings.value

        viewModelScope.launch {
            _refreshingProviders.value = _refreshingProviders.value + provider
            _discoveryErrors.value = _discoveryErrors.value - provider
            try {
                if (provider != ProviderType.LOCAL) {
                    addTerminalLog(
                        type = TerminalLogType.NETWORK,
                        level = ConsoleLogLevel.LOG,
                        tag = "MODELS",
                        message = "Fetching free models from ${provider.displayName} API...",
                        source = "model_discovery"
                    )
                }
                val models = ModelDiscoveryService.filterFreeModels(
                    provider = provider,
                    models = fetchModelsForProvider(provider, effectiveSettings)
                )
                if (provider != ProviderType.LOCAL) {
                    addTerminalLog(
                        type = TerminalLogType.NETWORK,
                        level = ConsoleLogLevel.LOG,
                        tag = "MODELS",
                        message = "Discovered ${models.size} free models for ${provider.displayName}",
                        source = "model_discovery"
                    )
                }
                val best = ModelDiscoveryService.selectBestModel(provider, models)
                modelCacheStore.saveCache(
                    provider = provider,
                    models = models,
                    detectedBest = best
                )
                _discoveredModels.value = _discoveredModels.value + (provider to models)
                if (best != null) {
                    _detectedModels.value = _detectedModels.value + (provider to best)
                }

                val latest = _aiSettings.value
                val latestIsFree = ModelDiscoveryService.isFreeModel(provider, latest.modelName)
                if (best != null && latest.selectedProvider == provider && (applyBestIfAuto && latest.autoSelectModel || !latestIsFree)) {
                    val updated = latest.copy(modelName = best)
                    settingsRepository.saveSettings(updated)
                    _aiSettings.value = updated
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Model discovery failed for ${provider.displayName}", e)
                if (provider != ProviderType.LOCAL) {
                    addTerminalLog(
                        type = TerminalLogType.NETWORK,
                        level = ConsoleLogLevel.WARNING,
                        tag = "MODELS",
                        message = "${provider.displayName} discovery error: ${e.localizedMessage ?: "Request failed"}",
                        source = "model_discovery"
                    )
                }
                _discoveryErrors.value = _discoveryErrors.value + (
                    provider to (e.localizedMessage ?: "Failed to fetch ${provider.displayName} models")
                )
            } finally {
                _refreshingProviders.value = _refreshingProviders.value - provider
            }
        }
    }

    private fun canDiscoverModels(provider: ProviderType, settings: AiSettings): Boolean =
        when (provider) {
            ProviderType.GEMINI -> settings.keyPoolFor(ProviderType.GEMINI).isNotEmpty()
            ProviderType.GROQ -> settings.keyPoolFor(ProviderType.GROQ).isNotEmpty()
            ProviderType.OPENROUTER -> true
            ProviderType.OPENAI -> settings.keyPoolFor(ProviderType.OPENAI).isNotEmpty()
            ProviderType.LOCAL -> true
        }

    private suspend fun fetchModelsForProvider(
        provider: ProviderType,
        settings: AiSettings
    ): List<String> {
        if (provider == ProviderType.LOCAL) {
            val localFiles = LocalLlamaManager.listModels(getApplication()).map { it.name }
            return if (localFiles.isNotEmpty()) localFiles else listOf(ProviderType.LOCAL.defaultModel)
        }
        val apiKey = settings.keyPoolFor(provider).firstOrNull().orEmpty()
        return ModelDiscoveryService.fetchModels(
            provider = provider,
            apiKey = apiKey
        )
    }

    fun dismissAiError() {
        if (_aiState.value is AiUiState.Error) {
            _aiState.value = AiUiState.Idle
        }
    }

    private fun resolveFreeModel(
        provider: ProviderType,
        candidate: String?
    ): String {
        val clean = candidate.orEmpty().trim().removePrefix("models/")
        if (clean.isNotEmpty() && ModelDiscoveryService.isFreeModel(provider, clean)) {
            return clean
        }
        val customTop = _aiSettings.value.failoverPriorities[provider]?.firstOrNull {
            ModelDiscoveryService.isFreeModel(provider, it)
        }
        return customTop
            ?: _detectedModels.value[provider]
                ?.takeIf { ModelDiscoveryService.isFreeModel(provider, it) }
            ?: _discoveredModels.value[provider]?.let {
                ModelDiscoveryService.selectBestModel(provider, it)
            }
            ?: provider.defaultModel
    }

    fun createActiveProvider(
        systemInstruction: String? = null,
        settings: AiSettings = _aiSettings.value
    ): AiProvider {
        val resolvedModel = resolveFreeModel(settings.selectedProvider, settings.modelName)
        return when (settings.selectedProvider) {
            ProviderType.GEMINI -> GeminiProvider(
                apiKey = settings.geminiApiKey,
                model = resolvedModel,
                systemInstruction = systemInstruction,
                temperature = settings.temperature,
                maxTokens = settings.maxTokens,
                topP = settings.topP
            )
            ProviderType.GROQ -> OpenAiCompatibleProvider(
                providerName = "Groq",
                baseUrl = ProviderType.GROQ.defaultBaseUrl,
                apiKey = settings.groqApiKey,
                model = resolvedModel,
                systemInstruction = systemInstruction,
                temperature = settings.temperature,
                maxTokens = settings.maxTokens,
                topP = settings.topP,
                providerType = ProviderType.GROQ
            )
            ProviderType.OPENROUTER -> OpenAiCompatibleProvider(
                providerName = "OpenRouter",
                baseUrl = ProviderType.OPENROUTER.defaultBaseUrl,
                apiKey = settings.openRouterApiKey,
                model = resolvedModel,
                systemInstruction = systemInstruction,
                temperature = settings.temperature,
                maxTokens = settings.maxTokens,
                topP = settings.topP,
                extraHeaders = mapOf("X-Title" to "Ai ApkBuild"),
                providerType = ProviderType.OPENROUTER
            )
            ProviderType.OPENAI -> OpenAiCompatibleProvider(
                providerName = "OpenAI",
                baseUrl = ProviderType.OPENAI.defaultBaseUrl,
                apiKey = settings.openAiApiKey,
                model = resolvedModel,
                systemInstruction = systemInstruction,
                temperature = settings.temperature,
                maxTokens = settings.maxTokens,
                topP = settings.topP
            )
            ProviderType.LOCAL -> {
                val modelPath = settings.localModelPath.ifBlank {
                    LocalLlamaManager.loadedModelPath.value
                        ?: LocalLlamaManager.listModels(getApplication()).firstOrNull()?.file?.absolutePath
                        ?: ""
                }
                LocalLlamaProvider(
                    context = getApplication(),
                    modelPath = modelPath,
                    systemInstruction = systemInstruction,
                    maxTokens = settings.maxTokens,
                    temperature = settings.temperature,
                    topP = settings.topP,
                    topK = localRuntimeConfig.value.topK,
                    backend = localRuntimeConfig.value.backend
                )
            }
        }
    }

    fun createNewChat() {
        stopGeneration()
        viewModelScope.launch {
            val currentId = _currentSessionId.value
            val alreadyEmpty = if (currentId != null) {
                val msgs = chatRepository.getMessagesSnapshot(currentId)
                msgs.none { it.role == "user" } && _projectFiles.value.isEmpty()
            } else {
                false
            }
            _aiState.value = AiUiState.Idle
            if (alreadyEmpty) {
                _toastEvents.tryEmit("Already in a new chat")
            } else {
                createInitialSession()
                _toastEvents.tryEmit("Started a new chat")
            }
        }
    }

    fun selectSession(sessionId: Long) {
        if (_currentSessionId.value == sessionId) return
        stopGeneration()
        _currentSessionId.value = sessionId
        _pendingAiPatch.value = null
        _inspectedDiffPatch.value = null
        _checkpoints.value = emptyList()
        _aiState.value = AiUiState.Idle
        viewModelScope.launch {
            restoreLatestHtmlFromSession(sessionId)
        }
    }

    fun deleteSession(sessionId: Long) {
        if (_currentSessionId.value == sessionId) {
            stopGeneration()
        }
        viewModelScope.launch {
            chatRepository.deleteSession(sessionId)
            withContext(Dispatchers.IO) {
                sessionProjectDir(sessionId).deleteRecursively()
            }
            if (_currentSessionId.value == sessionId) {
                val next = chatRepository.getLatestSession()
                if (next != null) {
                    _currentSessionId.value = next.id
                    restoreLatestHtmlFromSession(next.id)
                } else {
                    createInitialSession()
                }
            }
        }
    }

    fun deleteCloudSession(@Suppress("UNUSED_PARAMETER") cloudSessionId: String) {
        // Cloud sync is disabled in local-only mode.
    }

    fun restoreCloudSession(@Suppress("UNUSED_PARAMETER") cloudSessionId: String) {
        // Cloud sync is disabled in local-only mode.
    }

    private fun syncSessionMetadataAndFilesToCloud(
        @Suppress("UNUSED_PARAMETER") sessionId: Long,
        @Suppress("UNUSED_PARAMETER") files: Map<String, String>,
        @Suppress("UNUSED_PARAMETER") explicitTitle: String? = null
    ) {
        // Cloud sync is disabled in local-only mode.
    }

    private fun syncMessageToCloud(
        @Suppress("UNUSED_PARAMETER") sessionId: Long,
        @Suppress("UNUSED_PARAMETER") localMessageId: Long,
        @Suppress("UNUSED_PARAMETER") role: String,
        @Suppress("UNUSED_PARAMETER") content: String
    ) {
        // Cloud sync is disabled in local-only mode.
    }

    fun clearAiCompletions() {
        completionJob?.cancel()
        _aiCompletions.value = AiCompletionState()
    }

    fun requestAiCompletions(
        code: String,
        cursorIndex: Int,
        filePath: String = _activeFilePath.value
    ) {
        val safeCursor = cursorIndex.coerceIn(0, code.length)
        val context = CodeAutocompleteEngine.detectContext(code, safeCursor, filePath)
        val tokenRange = CodeAutocompleteEngine.findTokenRange(code, safeCursor, context)
        val partialToken = code.substring(tokenRange.first, tokenRange.last + 1)

        val beforeStart = (safeCursor - 1200).coerceAtLeast(0)
        val afterEnd = (safeCursor + 600).coerceAtMost(code.length)
        val snippetBefore = code.substring(beforeStart, safeCursor)
        val snippetAfter = code.substring(safeCursor, afterEnd)

        completionJob?.cancel()
        completionJob = viewModelScope.launch {
            _aiCompletions.value = AiCompletionState(isLoading = true)
            val systemPrompt = """
                You are an inline code auto-completion engine for a mobile IDE supporting Kotlin, Jetpack Compose, Java, Android XML, Gradle, HTML, CSS, and JavaScript.
                Respond ONLY with raw JSON matching:
                {"suggestions":[{"label":"short label","detail":"2-5 word detail","insertText":"exact code snippet"}]}
                Provide up to 3 concise, valid completions replacing the partial token at <CURSOR>.
            """.trimIndent()
            val prompt = """
                File: $filePath
                Language context: ${context.displayName}
                Partial token before cursor: "$partialToken"
                Code around cursor:
                $snippetBefore<CURSOR>$snippetAfter
            """.trimIndent()

            try {
                val effectiveCompletionSystem = appendUserSystemInstructions(
                    baseInstruction = systemPrompt,
                    customInstructions = _aiSettings.value.customSystemInstructions
                )
                val provider = createActiveProvider(systemInstruction = effectiveCompletionSystem)
                val rawResponse = withTimeout(REQUEST_TIMEOUT_MS) {
                    provider.sendMessage(prompt = prompt, history = emptyList())
                }

                val jsonPayload = extractJsonObject(rawResponse)
                if (jsonPayload.isBlank()) {
                    _aiCompletions.value = AiCompletionState(error = "AI returned empty completion suggestions.")
                    return@launch
                }

                val root = AppJson.parseToJsonElement(jsonPayload) as? JsonObject
                val array = root?.get("suggestions") as? JsonArray
                val parsed = buildList {
                    array?.forEach { el ->
                        val item = el as? JsonObject ?: return@forEach
                        val label = item.optCleanString("label").trim()
                        val detail = item.optCleanString("detail").trim()
                        val insertText = item.optCleanString("insertText")
                        if (label.isNotEmpty() && insertText.isNotEmpty()) {
                            add(
                                CodeSuggestion(
                                    label = label,
                                    insertText = insertText,
                                    detail = detail.ifEmpty { "AI suggestion" },
                                    kind = SuggestionKind.AI,
                                    replaceStart = tokenRange.first,
                                    replaceEnd = safeCursor
                                )
                            )
                        }
                    }
                }

                _aiCompletions.value = if (parsed.isNotEmpty()) {
                    AiCompletionState(suggestions = parsed)
                } else {
                    AiCompletionState(error = "No AI completions found for this position.")
                }
            } catch (e: MissingApiKeyException) {
                _aiCompletions.value = AiCompletionState()
                _snackbarEvents.tryEmit("Please add your API key in Settings")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI code completion timed out", e)
                _aiCompletions.value = AiCompletionState(error = "AI completion timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI code completion failed", e)
                _aiCompletions.value = AiCompletionState(
                    error = e.localizedMessage ?: "AI completion failed."
                )
            }
        }
    }

    private fun hasRequiredApiKey(settings: AiSettings): Boolean =
        when (settings.selectedProvider) {
            ProviderType.GEMINI -> settings.keyPoolFor(ProviderType.GEMINI).isNotEmpty() ||
                (BuildConfig.GEMINI_API_KEY.isNotBlank() &&
                    BuildConfig.GEMINI_API_KEY != "MY_GEMINI_API_KEY" &&
                    BuildConfig.GEMINI_API_KEY != "your_api_key_here") ||
                !System.getenv("GEMINI_API_KEY").isNullOrBlank()
            ProviderType.GROQ -> settings.keyPoolFor(ProviderType.GROQ).isNotEmpty()
            ProviderType.OPENROUTER -> settings.keyPoolFor(ProviderType.OPENROUTER).isNotEmpty()
            ProviderType.OPENAI -> settings.keyPoolFor(ProviderType.OPENAI).isNotEmpty()
            ProviderType.LOCAL -> true
        }

    fun stopGeneration() {
        val wasGenerating = _isGenerating.value
        val partial = _streamingText.value
        val sessionId = activeStreamSessionId
        val streamPrompt = activeStreamPrompt
        val streamIsFresh = activeStreamIsFreshApp
        LocalLlamaManager.stopInference()
        generationJob?.cancel()
        generationJob = null
        activeStreamSessionId = null
        activeStreamPrompt = null
        activeStreamIsFreshApp = false
        _streamingText.value = null
        _isGenerating.value = false
        _aiState.value = AiUiState.Idle

        if (wasGenerating) {
            addTerminalLog(
                type = TerminalLogType.AI,
                level = ConsoleLogLevel.WARNING,
                tag = "AI",
                message = "Generation stopped by user (${partial?.length ?: 0} chars received)",
                source = "ai_assistant"
            )
        }
        if (!partial.isNullOrBlank() && sessionId != null) {
            viewModelScope.launch {
                val msgId = chatRepository.saveMessage(sessionId = sessionId, role = "assistant", content = partial)
                syncMessageToCloud(sessionId, msgId, "assistant", partial)
                extractAndApplyCode(
                    response = partial,
                    userPrompt = streamPrompt,
                    isFreshAppRequest = streamIsFresh
                )
            }
        }
    }

    fun retryLastMessage() {
        val prompt = lastFailedPrompt ?: return
        _aiState.value = AiUiState.Idle
        sendMessage(prompt)
    }

    fun sendMessage(userPrompt: String, forceFreshApp: Boolean = false) {
        if (userPrompt.isBlank() || _isGenerating.value) return

        val settings = _aiSettings.value
        if (!hasRequiredApiKey(settings)) {
            _snackbarEvents.tryEmit("Please add your API key in Settings")
            return
        }

        lastFailedPrompt = userPrompt
        generationJob = viewModelScope.launch {
            val sessionId = _currentSessionId.value ?: createInitialSession()
            activeStreamSessionId = sessionId

            val priorEntities = chatRepository.getMessagesSnapshot(sessionId)
            val currentWorkspaceFiles = _projectFiles.value
            val workspaceIsNative = currentWorkspaceFiles.isNotEmpty() &&
                ApkBuilder.isNativeAndroidProject(currentWorkspaceFiles)
            val switchedTargetManually = currentWorkspaceFiles.isNotEmpty() &&
                ((settings.projectTargetType == ProjectTargetType.WEB_APP) == workspaceIsNative)
            val isFreshAppRequest = forceFreshApp ||
                (switchedTargetManually && !ProjectFileExtractor.isEditExistingRequest(userPrompt)) ||
                ProjectFileExtractor.isNewAppRequest(
                    userPrompt = userPrompt,
                    currentFiles = currentWorkspaceFiles
                )
            activeStreamPrompt = userPrompt
            activeStreamIsFreshApp = isFreshAppRequest
            val priorHistory = if (isFreshAppRequest) {
                emptyList()
            } else {
                PromptContextCompactor.compactHistory(
                    priorEntities.map {
                        Message(
                            id = it.id.toString(),
                            isUser = it.role == "user",
                            text = it.content,
                            timestamp = it.timestamp
                        )
                    }
                )
            }

            var updatedTitle: String? = null
            if (priorEntities.none { it.role == "user" }) {
                val titleSnippet = userPrompt.trim().replace("\n", " ").take(40)
                if (titleSnippet.isNotBlank()) {
                    chatRepository.updateSessionTitle(sessionId, titleSnippet)
                    updatedTitle = titleSnippet
                }
            }

            val userMsgId = chatRepository.saveMessage(sessionId = sessionId, role = "user", content = userPrompt)
            syncSessionMetadataAndFilesToCloud(sessionId, _projectFiles.value, explicitTitle = updatedTitle)
            syncMessageToCloud(sessionId, userMsgId, "user", userPrompt)

            _isGenerating.value = true
            _aiState.value = AiUiState.Loading
            _streamingText.value = ""

            val effectiveTargetType = ProjectFileExtractor.inferProjectTargetType(
                userPrompt = userPrompt,
                currentTarget = settings.projectTargetType,
                currentFiles = if (isFreshAppRequest) emptyMap() else _projectFiles.value
            )
            if (effectiveTargetType != settings.projectTargetType) {
                setProjectTargetType(effectiveTargetType)
                _toastEvents.tryEmit("Switched project mode to ${effectiveTargetType.displayName}")
            }
            val effectiveSettings = settings.copy(projectTargetType = effectiveTargetType)

            val activeGeneratorPrompt = when (effectiveTargetType) {
                ProjectTargetType.NATIVE_ANDROID -> ANDROID_GENERATOR_SYSTEM_PROMPT
                ProjectTargetType.WEB_APP -> WEB_GENERATOR_SYSTEM_PROMPT
            }

            val systemContext = if (isFreshAppRequest) {
                val baseHeader = """
                    $activeGeneratorPrompt
                    Target Project Type: ${effectiveTargetType.displayName}
                    Generation Mode: FRESH NEW APP FROM SCRATCH.
                    Ignore any previous app, starter, counter, or notepad code. Generate completely original, app-specific source files, package name, app_name, theme colors, screens, and interactive logic matching the user's request.
                """.trimIndent()
                appendUserSystemInstructions(
                    baseInstruction = baseHeader,
                    customInstructions = effectiveSettings.customSystemInstructions
                )
            } else {
                val currentFilesSnapshot = PromptContextCompactor.compactProjectFilesSnapshot(
                    files = _projectFiles.value,
                    activeFilePath = _activeFilePath.value
                )
                val headerWithRules = appendUserSystemInstructions(
                    baseInstruction = """
                        $activeGeneratorPrompt
                        Target Project Type: ${effectiveTargetType.displayName}
                    """.trimIndent(),
                    customInstructions = effectiveSettings.customSystemInstructions
                )
                """
                    $headerWithRules
                    Current project files for reference:
                    $currentFilesSnapshot
                """.trimIndent()
            }

            val fallbackAppName = com.example.apkgod.data.ComposeCodeGeneratorEngine.extractAppNameFallback(userPrompt)
            val activeModelLabel = resolveFreeModel(effectiveSettings.selectedProvider, effectiveSettings.modelName)
            val startedAtMs = System.currentTimeMillis()
            val customInstLen = effectiveSettings.customSystemInstructions.trim().length
            val customInstTag = if (customInstLen > 0) " • AI instructions (${customInstLen} chars)" else ""
            addTerminalLog(
                type = TerminalLogType.AI,
                level = ConsoleLogLevel.LOG,
                tag = "AI",
                message = "Executing prompt (${effectiveTargetType.displayName}${if (isFreshAppRequest) " • fresh app" else ""}$customInstTag) with ${effectiveSettings.selectedProvider.displayName} ($activeModelLabel)",
                details = "Prompt: ${userPrompt.trim().take(280)}",
                source = "ai_assistant"
            )

            val buffer = StringBuilder()
            try {
                streamWithSmartFallback(
                    initialSettings = effectiveSettings,
                    systemContext = systemContext,
                    userPrompt = userPrompt,
                    priorHistory = priorHistory,
                    buffer = buffer
                )

                val responseText = buffer.toString()
                val elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)
                val finalModelLabel = _aiSettings.value.modelName.ifBlank { activeModelLabel }
                _streamingText.value = null
                _isGenerating.value = false
                activeStreamSessionId = null

                if (responseText.isNotBlank()) {
                    lastFailedPrompt = null
                    _aiState.value = AiUiState.Success(responseText)
                    val safeMessageForDb = if (responseText.length > 450_000) {
                        responseText.take(450_000) + "\n\n... [Transcript truncated in history to stay within Android SQLite row limit; extracted project files are saved on disk.]"
                    } else {
                        responseText
                    }
                    val assistantMsgId = chatRepository.saveMessage(sessionId = sessionId, role = "assistant", content = safeMessageForDb)
                    syncMessageToCloud(sessionId, assistantMsgId, "assistant", safeMessageForDb)
                    val extractedPayload = ProjectFileExtractor.extractDetailed(
                        response = responseText,
                        preferNativeAndroid = effectiveTargetType == ProjectTargetType.NATIVE_ANDROID
                    )
                    val extracted = extractedPayload?.let { payload ->
                        ProjectFileExtractor.normalizeExtractedFiles(
                            rawFiles = payload.files,
                            preferNativeAndroid = effectiveTargetType == ProjectTargetType.NATIVE_ANDROID,
                            fallbackAppName = fallbackAppName
                        ).takeIf { it.isNotEmpty() }
                    }
                    if (extracted != null) {
                        val beforeSnapshot = LinkedHashMap(_projectFiles.value)
                        val filesToApply = ProjectFileExtractor.mergeExtractedFiles(
                            currentFiles = beforeSnapshot,
                            extractedFiles = extracted,
                            isFreshAppRequest = isFreshAppRequest
                        )
                        val pending = PendingAiPatchBuilder.build(
                            currentFiles = beforeSnapshot,
                            proposedFiles = filesToApply,
                            isFreshAppRequest = isFreshAppRequest,
                            title = if (extractedPayload.isTruncated) "$finalModelLabel (partial)" else finalModelLabel
                        )
                        if (pending != null) {
                            if (effectiveSettings.autoApplyAiChanges) {
                                syncTargetTypeForFiles(filesToApply, isFreshAppRequest)
                                applyProjectFiles(filesToApply, persist = true)
                                refreshPreviewNow()
                                val cp = recordWorkspaceCheckpoint(
                                    title = userPrompt.trim().take(60).ifBlank { finalModelLabel },
                                    summary = extractedPayload.summary.orEmpty().take(160),
                                    beforeFiles = beforeSnapshot,
                                    afterFiles = filesToApply,
                                    patch = pending,
                                    assistantMessageId = assistantMsgId.toString()
                                )
                                _autoAppliedBuildEvent.tryEmit(isFreshAppRequest)
                                addTerminalLog(
                                    type = TerminalLogType.AI,
                                    level = ConsoleLogLevel.TIP,
                                    tag = "AI_CHECKPOINT",
                                    message = "v${cp.versionNumber} applied (${pending.changes.size} files · +${pending.totalAddedLines}/-${pending.totalRemovedLines})",
                                    source = finalModelLabel
                                )
                                if (!extractedPayload.isTruncated) {
                                    _snackbarEvents.tryEmit("v${cp.versionNumber} applied • ${pending.changes.size} file(s)")
                                }
                            } else {
                                _pendingAiPatch.value = pending
                            }
                        }
                        if (extractedPayload.isTruncated) {
                            addTerminalLog(
                                type = TerminalLogType.AI,
                                level = ConsoleLogLevel.WARNING,
                                tag = "AI_PARSE",
                                message = "AI response was truncated — recovered ${extracted.size} complete file(s). Ask AI to finish the remaining files.",
                                details = extracted.keys.joinToString(", "),
                                source = finalModelLabel
                            )
                            _snackbarEvents.tryEmit("Response cut off — recovered ${extracted.size} complete file(s).")
                        }
                    } else if (isFreshAppRequest) {
                        addTerminalLog(
                            type = TerminalLogType.AI,
                            level = ConsoleLogLevel.WARNING,
                            tag = "AI_PARSE",
                            message = "AI response did not contain extractable source files — workspace was not updated.",
                            details = responseText.take(400),
                            source = finalModelLabel
                        )
                        _snackbarEvents.tryEmit("No complete source files could be parsed from the AI reply. Try again or switch models.")
                    }
                    val aiSummary = extractAiSummary(responseText)
                    val tpsSuffix = if (effectiveSettings.selectedProvider == ProviderType.LOCAL) {
                        localTokensPerSec.value?.let { " • ${"%.1f".format(it)} tok/s" }.orEmpty()
                    } else {
                        ""
                    }
                    val filesSuffix = extracted?.let { " • Updated ${it.size} file(s): ${it.keys.take(4).joinToString(", ")}" }.orEmpty()
                    addTerminalLog(
                        type = TerminalLogType.AI,
                        level = ConsoleLogLevel.TIP,
                        tag = "AI",
                        message = "AI response completed in ${elapsedMs}ms$tpsSuffix$filesSuffix",
                        details = aiSummary?.take(500) ?: responseText.take(360),
                        source = finalModelLabel
                    )
                } else {
                    val emptyMsg = "Error: Empty response from AI provider."
                    addTerminalLog(
                        type = TerminalLogType.ERROR,
                        level = ConsoleLogLevel.ERROR,
                        tag = "AI",
                        message = "Empty response from ${settings.selectedProvider.displayName} ($finalModelLabel)",
                        source = "ai_assistant"
                    )
                    _aiState.value = AiUiState.Error("Empty response from AI provider.")
                    val errMsgId = chatRepository.saveMessage(
                        sessionId = sessionId,
                        role = "assistant",
                        content = emptyMsg
                    )
                    syncMessageToCloud(sessionId, errMsgId, "assistant", emptyMsg)
                }
            } catch (e: MissingApiKeyException) {
                _streamingText.value = null
                _isGenerating.value = false
                activeStreamSessionId = null
                _aiState.value = AiUiState.Idle
                addTerminalLog(
                    type = TerminalLogType.ERROR,
                    level = ConsoleLogLevel.ERROR,
                    tag = "AI",
                    message = "Missing API key for ${settings.selectedProvider.displayName}",
                    source = "ai_assistant"
                )
                _snackbarEvents.tryEmit("Please add your API key in Settings")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI generation timed out", e)
                val partial = buffer.toString()
                _streamingText.value = null
                _isGenerating.value = false
                activeStreamSessionId = null
                addTerminalLog(
                    type = TerminalLogType.ERROR,
                    level = ConsoleLogLevel.ERROR,
                    tag = "AI",
                    message = "AI request timed out after ${REQUEST_TIMEOUT_MS / 1000}s ($activeModelLabel)",
                    details = partial.takeIf { it.isNotBlank() }?.let { "Partial output: ${it.take(300)}" },
                    source = "ai_assistant"
                )
                _aiState.value = AiUiState.Error("Request timed out. Check connection or retry.")
                if (partial.isNotBlank()) {
                    val partialId = chatRepository.saveMessage(sessionId = sessionId, role = "assistant", content = partial)
                    syncMessageToCloud(sessionId, partialId, "assistant", partial)
                    extractAndApplyCode(
                        response = partial,
                        userPrompt = userPrompt,
                        isFreshAppRequest = isFreshAppRequest
                    )
                }
                val timeoutMsg = "Error: Request timed out. Please try again."
                val timeoutId = chatRepository.saveMessage(
                    sessionId = sessionId,
                    role = "assistant",
                    content = timeoutMsg
                )
                syncMessageToCloud(sessionId, timeoutId, "assistant", timeoutMsg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI generation failed", e)
                val errorText = e.localizedMessage ?: "Network request failed."
                val partial = buffer.toString()
                _streamingText.value = null
                _isGenerating.value = false
                activeStreamSessionId = null
                addTerminalLog(
                    type = TerminalLogType.ERROR,
                    level = ConsoleLogLevel.ERROR,
                    tag = "AI",
                    message = "AI execution failed ($activeModelLabel): $errorText",
                    details = e.stackTraceToString().take(1000),
                    source = "ai_assistant"
                )
                _aiState.value = AiUiState.Error(errorText)
                if (partial.isNotBlank()) {
                    val partialId = chatRepository.saveMessage(sessionId = sessionId, role = "assistant", content = partial)
                    syncMessageToCloud(sessionId, partialId, "assistant", partial)
                    extractAndApplyCode(
                        response = partial,
                        userPrompt = userPrompt,
                        isFreshAppRequest = isFreshAppRequest
                    )
                }
                val errContent = "Error: $errorText"
                val errId = chatRepository.saveMessage(
                    sessionId = sessionId,
                    role = "assistant",
                    content = errContent
                )
                syncMessageToCloud(sessionId, errId, "assistant", errContent)
            }
        }
    }

    private suspend fun streamWithSmartFallback(
        initialSettings: AiSettings,
        systemContext: String,
        userPrompt: String,
        priorHistory: List<Message>,
        buffer: StringBuilder,
        emitToChatUiState: Boolean = true,
        onProgress: ((receivedChars: Int, statusNote: String?) -> Unit)? = null
    ) {
        var activeSettings = initialSettings
        val providerType = activeSettings.selectedProvider
        val safeInitialModel = resolveFreeModel(providerType, activeSettings.modelName)
        if (safeInitialModel != activeSettings.modelName) {
            activeSettings = activeSettings.copy(modelName = safeInitialModel)
            settingsRepository.saveSettings(activeSettings)
            _aiSettings.value = activeSettings
        }

        if (providerType == ProviderType.LOCAL) {
            onProgress?.invoke(0, "Running on-device Local LLM…")
            val localProvider = createActiveProvider(systemInstruction = systemContext, settings = activeSettings)
            withTimeout(REQUEST_TIMEOUT_MS) {
                localProvider.streamMessage(
                    prompt = userPrompt,
                    history = priorHistory,
                    onToken = { token ->
                        buffer.append(token)
                        onProgress?.invoke(buffer.length, null)
                        if (emitToChatUiState) {
                            val currentText = buffer.toString()
                            _streamingText.value = currentText
                            _aiState.value = AiUiState.Streaming(currentText)
                        }
                    }
                )
            }
            return
        }

        var didRefreshModels = false
        if (modelCacheStore.isCacheStale(providerType) && canDiscoverModels(providerType, activeSettings)) {
            onProgress?.invoke(0, "Refreshing available ${providerType.displayName} models…")
            didRefreshModels = true
            runCatching {
                val freshModels = ModelDiscoveryService.filterFreeModels(
                    providerType,
                    fetchModelsForProvider(providerType, activeSettings)
                )
                val best = ModelDiscoveryService.selectBestModel(providerType, freshModels)
                modelCacheStore.saveCache(providerType, freshModels, best)
                _discoveredModels.value = _discoveredModels.value + (providerType to freshModels)
                if (best != null) {
                    _detectedModels.value = _detectedModels.value + (providerType to best)
                    if (activeSettings.autoSelectModel || !ModelDiscoveryService.isFreeModel(providerType, activeSettings.modelName)) {
                        val updated = activeSettings.copy(modelName = best)
                        settingsRepository.saveSettings(updated)
                        activeSettings = updated
                        _aiSettings.value = updated
                    }
                }
            }
        }

        val keyPool = activeSettings.keyPoolFor(providerType)
        val attemptedKeys = mutableSetOf<String>()
        var currentKeyIndex = 0
        if (keyPool.isNotEmpty()) {
            activeSettings = activeSettings.withKeyFor(providerType, keyPool[0])
        }

        val attemptedModels = mutableSetOf<String>()
        val maxAttempts = (keyPool.size + 4).coerceAtLeast(5)

        for (attempt in 1..maxAttempts) {
            val currentModel = resolveFreeModel(providerType, activeSettings.modelName)
            if (currentModel != activeSettings.modelName) {
                activeSettings = activeSettings.copy(modelName = currentModel)
                settingsRepository.saveSettings(activeSettings)
                _aiSettings.value = activeSettings
            }
            val currentActiveKey = activeSettings.primaryKeyFor(providerType)
            if (currentActiveKey.isNotEmpty()) {
                attemptedKeys.add(currentActiveKey)
            }
            attemptedModels.add(currentModel.lowercase())

            try {
                onProgress?.invoke(0, "Waiting for ${providerType.displayName} ($currentModel)…")
                val provider = createActiveProvider(systemInstruction = systemContext, settings = activeSettings)
                withTimeout(REQUEST_TIMEOUT_MS) {
                    provider.streamMessage(
                        prompt = userPrompt,
                        history = priorHistory,
                        onToken = { token ->
                            buffer.append(token)
                            onProgress?.invoke(buffer.length, null)
                            if (emitToChatUiState) {
                                val currentText = buffer.toString()
                                _streamingText.value = currentText
                                _aiState.value = AiUiState.Streaming(currentText)
                            }
                        }
                    )
                }
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // First, try rotating to the next untried backup API key on auth/quota/rate-limit errors.
                if (buffer.isEmpty() && attempt < maxAttempts && e.isKeyAuthOrLimitError()) {
                    val nextKeyEntry = keyPool.withIndex().firstOrNull { (_, key) -> key !in attemptedKeys }
                    if (nextKeyEntry != null) {
                        currentKeyIndex = nextKeyEntry.index
                        val backupLabel = if (currentKeyIndex == 0) "Primary Key" else "Backup Key #$currentKeyIndex"
                        Log.i(TAG, "Key error on ${providerType.displayName}; rotating to $backupLabel")
                        onProgress?.invoke(0, "Rotating to $backupLabel…")
                        addTerminalLog(
                            type = TerminalLogType.NETWORK,
                            level = ConsoleLogLevel.WARNING,
                            tag = "KEY_FAILOVER",
                            message = "${providerType.displayName} key failed (${e.message?.take(80) ?: "limit/auth"}) — switched to $backupLabel",
                            source = "backup_key_failover"
                        )
                        _toastEvents.tryEmit("Switched to $backupLabel for ${providerType.displayName}")
                        activeSettings = activeSettings.withKeyFor(providerType, nextKeyEntry.value)
                        buffer.clear()
                        if (emitToChatUiState) {
                            _streamingText.value = ""
                            _aiState.value = AiUiState.Loading
                        }
                        continue
                    }
                }

                if (!e.isModelLimitOrUnavailableError() || buffer.isNotEmpty() || attempt >= maxAttempts) {
                    throw e
                }

                val candidatePool = if (!didRefreshModels && canDiscoverModels(providerType, activeSettings)) {
                    didRefreshModels = true
                    val refreshed = runCatching {
                        ModelDiscoveryService.filterFreeModels(
                            providerType,
                            fetchModelsForProvider(providerType, activeSettings)
                        )
                    }.getOrElse {
                        ModelDiscoveryService.filterFreeModels(
                            providerType,
                            _discoveredModels.value[providerType].orEmpty()
                        )
                    }
                    if (refreshed.isNotEmpty()) {
                        val bestOverall = ModelDiscoveryService.selectBestModel(providerType, refreshed)
                        modelCacheStore.saveCache(providerType, refreshed, bestOverall)
                        _discoveredModels.value = _discoveredModels.value + (providerType to refreshed)
                        if (bestOverall != null) {
                            _detectedModels.value = _detectedModels.value + (providerType to bestOverall)
                        }
                    }
                    refreshed
                } else {
                    ModelDiscoveryService.filterFreeModels(
                        providerType,
                        _discoveredModels.value[providerType].orEmpty()
                    )
                }

                val suggestedFromError = "use (?:models/)?([a-zA-Z0-9._:/-]+)"
                    .toRegex(RegexOption.IGNORE_CASE)
                    .find(e.message.orEmpty())
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.removePrefix("models/")
                    ?.takeIf {
                        it.isNotBlank() &&
                            it.lowercase() !in attemptedModels &&
                            ModelDiscoveryService.isFreeModel(providerType, it) &&
                            (candidatePool.isEmpty() || candidatePool.any { m -> m.equals(it, ignoreCase = true) })
                    }

                val customPriorities = activeSettings.failoverPriorities[providerType].orEmpty()
                val nextModel = suggestedFromError
                    ?: ModelDiscoveryService.selectNextFreeModel(
                        provider = providerType,
                        discoveredModels = candidatePool,
                        attemptedModels = attemptedModels,
                        customPriorityOrder = customPriorities
                    )
                    ?: throw e

                val switchReason = if (e.isModelNotFoundError()) "unavailable" else "limit reached"
                Log.i(TAG, "Model $currentModel $switchReason; auto-switching to next free model $nextModel")
                addTerminalLog(
                    type = TerminalLogType.NETWORK,
                    level = ConsoleLogLevel.WARNING,
                    tag = "AI_FALLBACK",
                    message = "$currentModel $switchReason — switched automatically to $nextModel",
                    source = "model_failover"
                )

                triggerFailoverEvent(
                    previousModel = currentModel,
                    newModel = nextModel,
                    reason = switchReason,
                    provider = providerType
                )
                activeSettings = activeSettings.copy(modelName = nextModel)
                settingsRepository.saveSettings(activeSettings)
                _aiSettings.value = activeSettings
                _toastEvents.tryEmit("Model limit reached — switched to $nextModel")
                onProgress?.invoke(0, "Switched to $nextModel…")

                buffer.clear()
                if (emitToChatUiState) {
                    _streamingText.value = ""
                    _aiState.value = AiUiState.Loading
                }
            }
        }
    }

    private fun extractJsonObject(raw: String): String =
        ProjectFileExtractor.extractJsonObject(raw).ifBlank { raw.trim() }

    private fun extractProjectFiles(
        response: String,
        preferNativeAndroid: Boolean = _aiSettings.value.projectTargetType == ProjectTargetType.NATIVE_ANDROID,
        fallbackAppName: String? = null
    ): Map<String, String>? = ProjectFileExtractor.extractProjectFiles(
        response = response,
        preferNativeAndroid = preferNativeAndroid,
        fallbackAppName = fallbackAppName
    )

    private fun extractAiSummary(response: String): String? =
        ProjectFileExtractor.extractDetailed(response)?.summary ?: runCatching {
            val jsonCandidate = ProjectFileExtractor.extractJsonObject(response)
            if (jsonCandidate.isBlank()) return@runCatching null
            val root = AppJson.parseToJsonElement(jsonCandidate) as? JsonObject ?: return@runCatching null
            root.optCleanString("summary").trim().takeIf { it.isNotEmpty() }
        }.getOrNull()

    private fun extractAndApplyCode(
        response: String,
        userPrompt: String? = activeStreamPrompt,
        isFreshAppRequest: Boolean = activeStreamIsFreshApp
    ) {
        val preferNative = _aiSettings.value.projectTargetType == ProjectTargetType.NATIVE_ANDROID
        val fallbackAppName = userPrompt?.takeIf { it.isNotBlank() }?.let {
            com.example.apkgod.data.ComposeCodeGeneratorEngine.extractAppNameFallback(it)
        }
        extractProjectFiles(
            response = response,
            preferNativeAndroid = preferNative,
            fallbackAppName = fallbackAppName
        )?.let { extractedFiles ->
            val mergedFiles = ProjectFileExtractor.mergeExtractedFiles(
                currentFiles = _projectFiles.value,
                extractedFiles = extractedFiles,
                isFreshAppRequest = isFreshAppRequest
            )
            val isNativeResult = preferNative && ApkBuilder.isNativeAndroidProject(mergedFiles)
            val filesToApply = if (isNativeResult) {
                val roomRequested = !userPrompt.isNullOrBlank() &&
                    com.example.apkgod.data.RoomSchemaGenerator.isRoomRequestedInPrompt(userPrompt)
                val usesRoom = com.example.apkgod.data.RoomSchemaGenerator.detectRoomUsage(mergedFiles)
                val working = LinkedHashMap<String, String>(mergedFiles)
                if (roomRequested && !com.example.apkgod.data.RoomSchemaGenerator.hasRoomDatabaseDefinition(working)) {
                    val detectedPkg = ApkBuilder.detectMainActivityPackage(working)
                    val derivedName = fallbackAppName?.takeIf { it.isNotBlank() } ?: "App"
                    val schema = com.example.apkgod.data.RoomSchemaGenerator.parseRoomEntitiesFromIdea(
                        idea = userPrompt.orEmpty(),
                        appName = derivedName,
                        packageName = detectedPkg
                    )
                    com.example.apkgod.data.RoomSchemaGenerator.generateRoomSchemaFiles(schema).forEach { (path, content) ->
                        if (!working.containsKey(path)) {
                            working[path] = content
                        }
                    }
                }
                if (roomRequested || usesRoom) {
                    com.example.apkgod.data.RoomSchemaGenerator.ensureRoomGradleSupport(
                        working,
                        fallbackPackage = ApkBuilder.detectMainActivityPackage(working)
                    )
                } else {
                    working
                }
            } else {
                mergedFiles
            }
            syncTargetTypeForFiles(filesToApply, isFreshAppRequest)
            applyProjectFiles(filesToApply, persist = true)
            refreshPreviewNow()
            _autoAppliedBuildEvent.tryEmit(isFreshAppRequest)
        }
    }

    private fun combineProjectFiles(files: Map<String, String>): String {
        return runCatching {
            if (ApkBuilder.isNativeAndroidProject(files)) {
                buildNativeAndroidPreviewHtml(files)
            } else {
                LivePreviewBridge.injectDiagnostics(
                    LivePreviewBundler.bundleWebProject(
                        files = files,
                        preferredHtmlPath = _selectedPreviewHtmlPath.value
                    )
                )
            }
        }.getOrElse { err ->
            val safeError = (err.message ?: err.javaClass.simpleName)
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
            """
            <!DOCTYPE html>
            <html lang="en">
            <body style="margin:0;padding:24px;background:#0f172a;color:#e2e8f0;font-family:sans-serif;">
              <h3>Preview Fallback</h3>
              <p style="color:#94a3b8;">Unable to bundle preview HTML cleanly ($safeError). Switch to Safe Fallback Canvas or inspect your entry files.</p>
            </body>
            </html>
            """.trimIndent()
        }
    }

    private fun buildNativeAndroidPreviewHtml(files: Map<String, String>): String {
        val totalLines = files.values.sumOf { it.count { ch -> ch == '\n' } + 1 }
        val ktCount = files.keys.count { it.endsWith(".kt", ignoreCase = true) || it.endsWith(".java", ignoreCase = true) }
        val xmlCount = files.keys.count { it.endsWith(".xml", ignoreCase = true) }
        val gradleCount = files.keys.count { it.endsWith(".kts", ignoreCase = true) || it.endsWith(".gradle", ignoreCase = true) }

        val fileItemsHtml = files.entries.joinToString("\n") { (path, content) ->
            val lines = content.count { it == '\n' } + 1
            val safePath = path.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            val badge = when {
                path.endsWith(".kt", ignoreCase = true) -> "KT"
                path.endsWith(".xml", ignoreCase = true) -> "XML"
                path.endsWith(".kts", ignoreCase = true) || path.endsWith(".gradle", ignoreCase = true) -> "GRADLE"
                else -> "FILE"
            }
            """
            <div class="file-row">
                <span class="badge">$badge</span>
                <span class="path">$safePath</span>
                <span class="lines">$lines lines</span>
            </div>
            """.trimIndent()
        }

        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <style>
                body {
                  margin: 0;
                  padding: 18px;
                  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
                  background: #0b1120;
                  color: #e2e8f0;
                }
                .card {
                  background: linear-gradient(145deg, #111827, #1e293b);
                  border: 1px solid #334155;
                  border-radius: 16px;
                  padding: 18px;
                  box-shadow: 0 10px 30px rgba(0, 0, 0, 0.35);
                }
                .header {
                  display: flex;
                  align-items: center;
                  justify-content: space-between;
                  margin-bottom: 12px;
                }
                .title {
                  font-size: 16px;
                  font-weight: 700;
                  color: #38bdf8;
                }
                .pill {
                  background: rgba(16, 185, 129, 0.16);
                  color: #34d399;
                  border: 1px solid rgba(52, 211, 153, 0.35);
                  border-radius: 999px;
                  padding: 4px 10px;
                  font-size: 11px;
                  font-weight: 700;
                }
                .subtitle {
                  font-size: 12.5px;
                  line-height: 1.5;
                  color: #94a3b8;
                  margin-bottom: 14px;
                }
                .stats {
                  display: grid;
                  grid-template-columns: repeat(3, 1fr);
                  gap: 8px;
                  margin-bottom: 16px;
                }
                .stat {
                  background: #0f172a;
                  border: 1px solid #1e293b;
                  border-radius: 10px;
                  padding: 10px;
                  text-align: center;
                }
                .stat-val { font-size: 15px; font-weight: 700; color: #f8fafc; }
                .stat-lbl { font-size: 10.5px; color: #94a3b8; margin-top: 2px; }
                .file-list { display: flex; flex-direction: column; gap: 8px; }
                .file-row {
                  display: flex;
                  align-items: center;
                  gap: 8px;
                  background: #0f172a;
                  border: 1px solid #1e293b;
                  border-radius: 10px;
                  padding: 8px 10px;
                }
                .badge {
                  font-family: monospace;
                  font-size: 10px;
                  font-weight: 700;
                  color: #a78bfa;
                  background: rgba(167, 139, 250, 0.15);
                  padding: 2px 6px;
                  border-radius: 6px;
                }
                .path {
                  font-family: monospace;
                  font-size: 11.5px;
                  color: #e2e8f0;
                  flex: 1;
                  overflow: hidden;
                  text-overflow: ellipsis;
                  white-space: nowrap;
                }
                .lines {
                  font-size: 10.5px;
                  color: #64748b;
                  white-space: nowrap;
                }
              </style>
            </head>
            <body>
              <div class="card">
                <div class="header">
                  <div class="title">Native Android Source Outline</div>
                  <div class="pill">Requires Gradle Build</div>
                </div>
                <div class="subtitle">
                  <b>No on-device Kotlin/Compose runtime:</b> Native Android UI cannot execute in the HTML canvas. Inspect or edit source files in the <b>Code</b> tab, or open <b>Build APK</b> to compile via a Remote Build Server or GitHub Actions ZIP.
                </div>
                <div class="stats">
                  <div class="stat"><div class="stat-val">$ktCount</div><div class="stat-lbl">Kotlin/Java</div></div>
                  <div class="stat"><div class="stat-val">$xmlCount</div><div class="stat-lbl">XML</div></div>
                  <div class="stat"><div class="stat-val">$totalLines</div><div class="stat-lbl">Total Lines ($gradleCount Gradle)</div></div>
                </div>
                <div class="file-list">
                  $fileItemsHtml
                </div>
              </div>
            </body>
            </html>
        """.trimIndent()
    }

    private fun isImportableTextFile(path: String, sizeBytes: Int): Boolean {
        if (sizeBytes > 512 * 1024) return false
        val lower = path.lowercase()
        if (lower.contains(".git/") || lower.contains("build/") || lower.contains(".gradle/") || lower.contains("__macosx/")) {
            return false
        }
        val binaryExts = listOf(
            ".png", ".jpg", ".jpeg", ".gif", ".webp", ".ico", ".bmp",
            ".jar", ".so", ".apk", ".aab", ".dex", ".class",
            ".keystore", ".jks", ".ttf", ".otf", ".woff", ".woff2",
            ".pdf", ".zip", ".gz", ".tar", ".gguf", ".bin"
        )
        return binaryExts.none { lower.endsWith(it) }
    }

    fun importZipArchive(
        inputStream: java.io.InputStream,
        fileNameHint: String? = null
    ) {
        importJob?.cancel()
        importCancelledFlag.set(false)
        _isImportingProject.value = true
        _importError.value = null
        val displayTitle = fileNameHint?.takeIf { it.isNotBlank() } ?: "ZIP Archive"
        val startMs = System.currentTimeMillis()
        val taskLogs = ArrayDeque<TaskLogEntry>(120)
        fun pushLog(level: TaskLogLevel, tag: String, message: String) {
            synchronized(taskLogs) {
                if (taskLogs.size >= 120) taskLogs.removeFirst()
                taskLogs.addLast(
                    TaskLogEntry(
                        id = importLogSeq.getAndIncrement(),
                        timestampMs = System.currentTimeMillis(),
                        level = level,
                        tag = tag,
                        message = message
                    )
                )
            }
        }
        fun snapshotLogs(): List<TaskLogEntry> = synchronized(taskLogs) { taskLogs.toList() }
        pushLog(TaskLogLevel.INFO, "ZIP", "Opening $displayTitle...")
        _importProgress.value = TaskProgressUiState(
            title = "Extracting $displayTitle",
            subtitle = "Scanning archive entries safely",
            phase = TaskPhase.EXTRACTING,
            progress = 0f,
            currentItem = "Reading archive header...",
            elapsedMs = 0L,
            isCancelable = true,
            logs = snapshotLogs()
        )

        importJob = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val activeJob = coroutineContext[Job]
            var lastEmitMs = 0L
            try {
                val report = inputStream.use { stream ->
                    ProjectZipImporter.importZipStream(
                        inputStream = stream,
                        fileNameHint = fileNameHint,
                        fromGitHub = false,
                        isCancelled = { importCancelledFlag.get() || activeJob?.isActive == false },
                        onProgress = { ev ->
                            ev.logMessage?.let { msg ->
                                pushLog(
                                    level = if (ev.isWarning) TaskLogLevel.WARNING else TaskLogLevel.INFO,
                                    tag = if (ev.isWarning) "SKIP" else "FILE",
                                    message = msg
                                )
                            }
                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 80L || ev.logMessage != null && ev.importedCount <= 5) {
                                lastEmitMs = now
                                val ratio = if (ev.maxTotalBytes > 0L) {
                                    (ev.totalDecodedBytes.toFloat() / ev.maxTotalBytes.toFloat()).coerceIn(0f, 0.95f)
                                } else {
                                    null
                                }
                                _importProgress.value = TaskProgressUiState(
                                    title = "Extracting $displayTitle",
                                    subtitle = "Scanning archive entries safely",
                                    phase = TaskPhase.EXTRACTING,
                                    progress = ratio,
                                    currentItem = ev.currentEntry,
                                    completedCount = ev.importedCount,
                                    skippedCount = ev.totalSkippedCount,
                                    bytesProcessed = ev.totalDecodedBytes,
                                    totalBytes = ev.maxTotalBytes,
                                    elapsedMs = now - startMs,
                                    isCancelable = true,
                                    logs = snapshotLogs()
                                )
                            }
                        }
                    )
                }
                pushLog(
                    TaskLogLevel.INFO,
                    "CHECK",
                    "Analyzed ${report.importedCount} file(s): ${report.readinessReport.errorCount} error(s), ${report.readinessReport.warningCount} warning(s)."
                )
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    _isImportingProject.value = false
                    if (report.files.isNotEmpty()) {
                        applyProjectFiles(report.files)
                        setProjectTargetType(report.targetType)
                        _lastImportReport.value = report
                        val rootNote = report.strippedRootFolder?.let { " (unwrapped $it/)" }.orEmpty()
                        pushLog(
                            TaskLogLevel.SUCCESS,
                            "DONE",
                            "Imported ${report.importedCount} files from ${report.source.label}$rootNote."
                        )
                        _importProgress.value = TaskProgressUiState(
                            title = report.projectName,
                            subtitle = "${report.source.label} • ${report.targetType.displayName}",
                            phase = TaskPhase.COMPLETED,
                            progress = 1f,
                            currentItem = "${report.importedCount} files ready",
                            completedCount = report.importedCount,
                            skippedCount = report.totalSkippedCount,
                            elapsedMs = System.currentTimeMillis() - startMs,
                            isCancelable = false,
                            logs = taskLogs.toList()
                        )
                        addTerminalLog(
                            type = TerminalLogType.SYSTEM,
                            level = ConsoleLogLevel.LOG,
                            tag = "IMPORT",
                            message = "Imported ${report.importedCount} files from ${report.source.label}$rootNote — ${report.readinessReport.errorCount} error(s), ${report.readinessReport.warningCount} warning(s)."
                        )
                        showToast("Imported ${report.importedCount} files (${report.source.label})!")
                        if (!_showProjectImportSheet.value) {
                            _showProjectImportSheet.value = true
                        }
                    } else {
                        val msg = "No valid text/code files found in ZIP archive."
                        _importError.value = msg
                        pushLog(TaskLogLevel.ERROR, "ERR", msg)
                        _importProgress.value = TaskProgressUiState(
                            title = "Extraction Failed",
                            subtitle = displayTitle,
                            phase = TaskPhase.FAILED,
                            progress = 0f,
                            currentItem = msg,
                            skippedCount = report.totalSkippedCount,
                            elapsedMs = System.currentTimeMillis() - startMs,
                            isCancelable = false,
                            errorMessage = msg,
                            logs = taskLogs.toList()
                        )
                        showToast(msg)
                    }
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                if (!importCancelledFlag.get()) {
                    importCancelledFlag.set(true)
                    _isImportingProject.value = false
                }
                throw ce
            } catch (t: Throwable) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    _isImportingProject.value = false
                    val msg = if (t is OutOfMemoryError) {
                        "Import stopped: archive is too large for available memory."
                    } else {
                        "Import failed: ${t.message ?: "invalid ZIP archive"}"
                    }
                    _importError.value = msg
                    pushLog(TaskLogLevel.ERROR, "ERR", msg)
                    _importProgress.value = TaskProgressUiState(
                        title = "Extraction Failed",
                        subtitle = displayTitle,
                        phase = TaskPhase.FAILED,
                        progress = 0f,
                        currentItem = "Failed",
                        elapsedMs = System.currentTimeMillis() - startMs,
                        isCancelable = false,
                        errorMessage = msg,
                        logs = taskLogs.toList()
                    )
                    addTerminalLog(
                        type = TerminalLogType.ERROR,
                        level = ConsoleLogLevel.ERROR,
                        tag = "IMPORT",
                        message = "Failed to import ZIP archive: ${t.message ?: t.javaClass.simpleName}"
                    )
                    showToast(msg)
                }
            }
        }
    }

    fun importGitHubRepo(repoUrl: String) {
        importJob?.cancel()
        importCancelledFlag.set(false)
        _isImportingProject.value = true
        _importError.value = null
        val repoHint = repoUrl.trim().substringAfterLast('/').removeSuffix(".git").ifBlank { "GitHub Repo" }
        val startMs = System.currentTimeMillis()
        val taskLogs = ArrayDeque<TaskLogEntry>(120)
        fun pushLog(level: TaskLogLevel, tag: String, message: String) {
            if (taskLogs.size >= 120) taskLogs.removeFirst()
            taskLogs.addLast(
                TaskLogEntry(
                    id = importLogSeq.getAndIncrement(),
                    timestampMs = System.currentTimeMillis(),
                    level = level,
                    tag = tag,
                    message = message
                )
            )
        }
        pushLog(TaskLogLevel.INFO, "NET", "Resolving archive URLs for $repoHint...")
        _importProgress.value = TaskProgressUiState(
            title = "Fetching $repoHint",
            subtitle = "GitHub Archive",
            phase = TaskPhase.DOWNLOADING,
            progress = null,
            currentItem = "Connecting to GitHub...",
            elapsedMs = 0L,
            isCancelable = true,
            logs = taskLogs.toList()
        )

        importJob = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            var lastEmitMs = 0L
            try {
                val zipUrls = ProjectZipImporter.normalizeGitHubArchiveUrls(repoUrl)
                val client = okhttp3.OkHttpClient()

                val maxDownloadBytes = if (DeviceMemoryProfile.isLowRamDevice) {
                    16L * 1024L * 1024L
                } else {
                    32L * 1024L * 1024L
                }
                val tempZip = File.createTempFile("github_import_", ".zip", getApplication<Application>().cacheDir)
                var downloadedBytes = 0L
                try {
                    var downloaded = false
                    for (url in zipUrls) {
                        if (importCancelledFlag.get()) {
                            throw kotlinx.coroutines.CancellationException("Import cancelled by user.")
                        }
                        pushLog(TaskLogLevel.INFO, "GET", url)
                        _importProgress.value = _importProgress.value?.copy(
                            currentItem = url.substringAfterLast('/'),
                            elapsedMs = System.currentTimeMillis() - startMs,
                            logs = taskLogs.toList()
                        )
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            addTerminalLog(
                                type = TerminalLogType.NETWORK,
                                level = ConsoleLogLevel.LOG,
                                tag = "GITHUB",
                                message = "GET $url",
                                source = "github_import"
                            )
                        }
                        val request = okhttp3.Request.Builder().url(url).build()
                        try {
                            client.newCall(request).execute().use { response ->
                                val body = response.body
                                if (response.isSuccessful && body != null) {
                                    val declaredLength = body.contentLength()
                                    if (declaredLength > maxDownloadBytes) {
                                        throw java.io.IOException("Repository archive (${declaredLength / (1024 * 1024)} MB) exceeds safe import limit (${maxDownloadBytes / (1024 * 1024)} MB).")
                                    }
                                    var totalRead = 0L
                                    body.byteStream().use { input ->
                                        java.io.FileOutputStream(tempZip).use { output ->
                                            val buf = ByteArray(16 * 1024)
                                            while (true) {
                                                if (importCancelledFlag.get()) {
                                                    throw kotlinx.coroutines.CancellationException("Import cancelled by user.")
                                                }
                                                val read = input.read(buf)
                                                if (read <= 0) break
                                                totalRead += read
                                                if (totalRead > maxDownloadBytes) {
                                                    throw java.io.IOException("Repository archive exceeded safe import limit (${maxDownloadBytes / (1024 * 1024)} MB).")
                                                }
                                                output.write(buf, 0, read)
                                                val now = System.currentTimeMillis()
                                                if (now - lastEmitMs >= 100L) {
                                                    lastEmitMs = now
                                                    val dlRatio = if (declaredLength > 0L) {
                                                        (totalRead.toFloat() / declaredLength.toFloat()).coerceIn(0f, 1f) * 0.5f
                                                    } else {
                                                        null
                                                    }
                                                    _importProgress.value = TaskProgressUiState(
                                                        title = "Fetching $repoHint",
                                                        subtitle = "Downloading GitHub ZIP",
                                                        phase = TaskPhase.DOWNLOADING,
                                                        progress = dlRatio,
                                                        currentItem = "Downloading ${url.substringAfterLast('/')}",
                                                        bytesProcessed = totalRead,
                                                        totalBytes = if (declaredLength > 0L) declaredLength else 0L,
                                                        elapsedMs = now - startMs,
                                                        isCancelable = true,
                                                        logs = taskLogs.toList()
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (totalRead > 0L) {
                                        downloadedBytes = totalRead
                                        downloaded = true
                                        break
                                    }
                                }
                            }
                        } catch (ce: kotlinx.coroutines.CancellationException) {
                            throw ce
                        } catch (ioe: java.io.IOException) {
                            if (ioe.message?.contains("exceeds safe import limit") == true ||
                                ioe.message?.contains("exceeded safe import limit") == true
                            ) {
                                throw ioe
                            }
                            pushLog(TaskLogLevel.WARNING, "RETRY", "Branch archive unavailable: ${url.substringAfterLast('/')}")
                        } catch (_: Exception) {}
                    }

                    if (!downloaded) {
                        throw java.io.IOException("Could not download GitHub repository ZIP from main, master, or dev branch.")
                    }
                    pushLog(TaskLogLevel.SUCCESS, "NET", "Downloaded ${downloadedBytes / 1024} KB archive.")
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        addTerminalLog(
                            type = TerminalLogType.NETWORK,
                            level = ConsoleLogLevel.LOG,
                            tag = "GITHUB",
                            message = "Downloaded ${downloadedBytes / 1024} KB archive",
                            source = "github_import"
                        )
                    }

                    val report = java.io.FileInputStream(tempZip).use { fis ->
                        ProjectZipImporter.importZipStream(
                            inputStream = fis,
                            fileNameHint = repoHint,
                            fromGitHub = true,
                            isCancelled = { importCancelledFlag.get() },
                            onProgress = { ev ->
                                ev.logMessage?.let { msg ->
                                    pushLog(
                                        level = if (ev.isWarning) TaskLogLevel.WARNING else TaskLogLevel.INFO,
                                        tag = if (ev.isWarning) "SKIP" else "FILE",
                                        message = msg
                                    )
                                }
                                val now = System.currentTimeMillis()
                                if (now - lastEmitMs >= 80L || ev.logMessage != null && ev.importedCount <= 5) {
                                    lastEmitMs = now
                                    val extractRatio = if (ev.maxTotalBytes > 0L) {
                                        0.5f + (ev.totalDecodedBytes.toFloat() / ev.maxTotalBytes.toFloat()).coerceIn(0f, 0.48f)
                                    } else {
                                        0.6f
                                    }
                                    _importProgress.value = TaskProgressUiState(
                                        title = "Extracting $repoHint",
                                        subtitle = "GitHub Archive",
                                        phase = TaskPhase.EXTRACTING,
                                        progress = extractRatio,
                                        currentItem = ev.currentEntry,
                                        completedCount = ev.importedCount,
                                        skippedCount = ev.totalSkippedCount,
                                        bytesProcessed = ev.totalDecodedBytes,
                                        totalBytes = ev.maxTotalBytes,
                                        elapsedMs = now - startMs,
                                        isCancelable = true,
                                        logs = taskLogs.toList()
                                    )
                                }
                            }
                        )
                    }

                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        _isImportingProject.value = false
                        if (report.files.isNotEmpty()) {
                            applyProjectFiles(report.files)
                            setProjectTargetType(report.targetType)
                            _lastImportReport.value = report
                            pushLog(
                                TaskLogLevel.SUCCESS,
                                "DONE",
                                "Imported ${report.importedCount} files (${report.targetType.displayName}) from GitHub."
                            )
                            _importProgress.value = TaskProgressUiState(
                                title = report.projectName,
                                subtitle = "GitHub • ${report.targetType.displayName}",
                                phase = TaskPhase.COMPLETED,
                                progress = 1f,
                                currentItem = "${report.importedCount} files ready",
                                completedCount = report.importedCount,
                                skippedCount = report.totalSkippedCount,
                                elapsedMs = System.currentTimeMillis() - startMs,
                                isCancelable = false,
                                logs = taskLogs.toList()
                            )
                            addTerminalLog(
                                type = TerminalLogType.SYSTEM,
                                level = ConsoleLogLevel.LOG,
                                tag = "GITHUB",
                                message = "Imported ${report.importedCount} files (${report.targetType.displayName}) from GitHub — ${report.readinessReport.errorCount} error(s), ${report.readinessReport.warningCount} warning(s)."
                            )
                            showToast("Imported ${report.importedCount} files from GitHub!")
                            if (!_showProjectImportSheet.value) {
                                _showProjectImportSheet.value = true
                            }
                        } else {
                            val msg = "No code files found in GitHub repository archive."
                            _importError.value = msg
                            pushLog(TaskLogLevel.ERROR, "ERR", msg)
                            _importProgress.value = TaskProgressUiState(
                                title = "Import Failed",
                                subtitle = repoHint,
                                phase = TaskPhase.FAILED,
                                progress = 0f,
                                currentItem = msg,
                                elapsedMs = System.currentTimeMillis() - startMs,
                                isCancelable = false,
                                errorMessage = msg,
                                logs = taskLogs.toList()
                            )
                            showToast(msg)
                        }
                    }
                } finally {
                    tempZip.delete()
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                if (!importCancelledFlag.get()) {
                    importCancelledFlag.set(true)
                    _isImportingProject.value = false
                }
                throw ce
            } catch (t: Throwable) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    _isImportingProject.value = false
                    val msg = if (t is OutOfMemoryError) {
                        "GitHub import stopped: archive is too large for available memory."
                    } else {
                        "GitHub import failed: ${t.message ?: "unknown error"}"
                    }
                    _importError.value = msg
                    pushLog(TaskLogLevel.ERROR, "ERR", msg)
                    _importProgress.value = TaskProgressUiState(
                        title = "Import Failed",
                        subtitle = repoHint,
                        phase = TaskPhase.FAILED,
                        progress = 0f,
                        currentItem = "Failed",
                        elapsedMs = System.currentTimeMillis() - startMs,
                        isCancelable = false,
                        errorMessage = msg,
                        logs = taskLogs.toList()
                    )
                    addTerminalLog(
                        type = TerminalLogType.ERROR,
                        level = ConsoleLogLevel.ERROR,
                        tag = "GITHUB",
                        message = msg
                    )
                    showToast(msg)
                }
            }
        }
    }

    fun applyStudioAssetToProject(
        assetType: StudioAssetType,
        pngBytes: ByteArray,
        backgroundHex: String
    ) {
        viewModelScope.launch {
            val currentFiles = _projectFiles.value
            val updatedFiles = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                StudioAssetExporter.exportAssetToProjectFiles(
                    assetType = assetType,
                    pngBytes = pngBytes,
                    backgroundHex = backgroundHex,
                    existingFiles = currentFiles
                )
            }
            applyProjectFiles(updatedFiles, persist = true)
            refreshPreviewNow()
            addTerminalLog(
                type = TerminalLogType.SYSTEM,
                level = ConsoleLogLevel.LOG,
                tag = "STUDIO",
                message = "Applied ${assetType.label} asset to project (${updatedFiles.size} files)."
            )
            showToast("Applied ${assetType.label} to project")
        }
    }

    companion object {
        const val TAB_CHAT = 0
        const val TAB_PREVIEW = 1
        const val TAB_CODE = 2
        const val TAB_CONSOLE = 3
        const val TAB_SETTINGS = 4
        const val TAB_STUDIO = 5
        const val TAB_OFFLINE_LLM = 6
        const val TAB_COMPOSE_GEN = 9

        internal fun appendUserSystemInstructions(
            baseInstruction: String,
            customInstructions: String
        ): String {
            val clean = customInstructions.trim().take(4000)
            if (clean.isEmpty()) return baseInstruction
            return buildString {
                append(baseInstruction.trimEnd())
                append("\n\n")
                appendLine("Custom User AI Instructions (apply to design, style, architecture, and behavior while keeping valid JSON output):")
                append(clean)
            }
        }

        val STARTER_MAIN_ACTIVITY_KT = """
            package com.aiapkbuild.app

            import android.os.Bundle
            import android.util.Log
            import android.widget.LinearLayout
            import android.widget.TextView
            import androidx.appcompat.app.AppCompatActivity

            class MainActivity : AppCompatActivity() {
              override fun onCreate(savedInstanceState: Bundle?) {
                super.onCreate(savedInstanceState)
                setupUI()
                logBuildReady()
              }

              private fun setupUI() {
                val container = LinearLayout(this).apply {
                  orientation = LinearLayout.VERTICAL
                  setPadding(48, 64, 48, 64)
                }
                val title = TextView(this).apply {
                  text = "Ai ApkBuild Starter"
                  textSize = 22f
                }
                container.addView(title)
                setContentView(container)
              }

              private fun logBuildReady() {
                Log.d("AiApkBuild", "MainActivity initialized")
              }
            }
        """.trimIndent()
    }
}
