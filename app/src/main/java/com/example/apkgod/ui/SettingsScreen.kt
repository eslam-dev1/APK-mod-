package com.example.apkgod.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.apkgod.data.AiSettings
import com.example.apkgod.data.ApiKeyPool
import com.example.apkgod.data.ApiKeyVerificationResult
import com.example.apkgod.data.ApiKeyVerifier
import com.example.apkgod.data.ApkVerificationResult
import com.example.apkgod.data.ModelDiscoveryService
import com.example.apkgod.data.ProviderType
import com.example.apkgod.ui.theme.LocalAppAccentPalette
import com.example.apkgod.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    currentSettings: AiSettings,
    discoveredModels: Map<ProviderType, List<String>> = emptyMap(),
    detectedModels: Map<ProviderType, String> = emptyMap(),
    refreshingProviders: Set<ProviderType> = emptySet(),
    discoveryErrors: Map<ProviderType, String> = emptyMap(),
    onRefreshModels: (ProviderType, AiSettings) -> Unit = { _, _ -> },
    onSave: (AiSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val localModels by viewModel.localModels.collectAsStateWithLifecycle()
    val isModelLoaded by viewModel.isLocalModelLoaded.collectAsStateWithLifecycle()
    val loadedModelName by viewModel.loadedLocalModelName.collectAsStateWithLifecycle()
    val isLoadingModel by viewModel.isLoadingLocalModel.collectAsStateWithLifecycle()
    val downloadState by viewModel.localModelDownloadState.collectAsStateWithLifecycle()
    val memoryStatus by viewModel.memoryStatus.collectAsStateWithLifecycle()
    val localTelemetry by viewModel.localInferenceTelemetry.collectAsStateWithLifecycle()
    val localDeviceProfile by viewModel.localDeviceProfile.collectAsStateWithLifecycle()
    val linkVerificationResult by viewModel.linkVerificationResult.collectAsStateWithLifecycle()
    val isVerifyingModelLink by viewModel.isVerifyingModelLink.collectAsStateWithLifecycle()
    val lastCompiledApk by viewModel.lastCompiledApk.collectAsStateWithLifecycle()
    val apkExportProgress by viewModel.apkExportProgress.collectAsStateWithLifecycle()
    val signingProguardConfig by viewModel.signingProguardConfig.collectAsStateWithLifecycle()
    val projectFiles by viewModel.projectFiles.collectAsStateWithLifecycle()

    var activeSubPage by rememberSaveable { mutableStateOf<SettingsSubPage?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var aiAdvancedExpandSignal by rememberSaveable { mutableIntStateOf(0) }
    var buildAdvancedExpandSignal by rememberSaveable { mutableIntStateOf(0) }
    var showLocalUrlDownloadDialog by remember { mutableStateOf(false) }
    val searchResults by remember(searchQuery) {
        derivedStateOf { SettingsSearchCatalog.filter(searchQuery) }
    }

    // Local draft state for AI & build-server settings (debounced or immediate auto-save)
    var selectedProvider by remember { mutableStateOf(currentSettings.selectedProvider) }
    var geminiKey by remember { mutableStateOf(currentSettings.geminiApiKey) }
    var groqKey by remember { mutableStateOf(currentSettings.groqApiKey) }
    var openRouterKey by remember { mutableStateOf(currentSettings.openRouterApiKey) }
    var openAiKey by remember { mutableStateOf(currentSettings.openAiApiKey) }
    var modelName by remember { mutableStateOf(currentSettings.modelName) }
    var autoSelectModel by remember { mutableStateOf(currentSettings.autoSelectModel) }
    var temperature by remember { mutableFloatStateOf(currentSettings.temperature) }
    var maxTokens by remember { mutableIntStateOf(currentSettings.maxTokens) }
    var topP by remember { mutableFloatStateOf(currentSettings.topP) }
    var localBuildServerUrl by remember { mutableStateOf(currentSettings.localBuildServerUrl) }
    var localModelPath by remember { mutableStateOf(currentSettings.localModelPath) }
    var customSystemInstructions by remember { mutableStateOf(currentSettings.customSystemInstructions) }

    var hasPendingTextDraft by remember { mutableStateOf(false) }
    var saveStatus by remember { mutableStateOf(SettingsSaveStatus.SAVED) }

    var backupApiKeys by remember { mutableStateOf(currentSettings.backupApiKeys) }
    val keyValidationStates = remember { mutableStateMapOf<ProviderType, ApiKeyVerificationResult>() }
    val backupKeyValidationStates = remember { mutableStateMapOf<String, ApiKeyVerificationResult>() }

    var installedApkInfo by remember { mutableStateOf<Triple<File, String, ApkVerificationResult>?>(null) }
    var apkExportStatus by remember { mutableStateOf<String?>(null) }
    var isExportingApk by remember { mutableStateOf(false) }
    var pendingExportFile by remember { mutableStateOf<File?>(null) }
    var pendingExportName by remember { mutableStateOf("ai-apkbuild.apk") }
    var pendingExportIsCompiledProject by remember { mutableStateOf(false) }
    var showFactoryResetDialog by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val accentPalette = LocalAppAccentPalette.current
    val isLightMode = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val cardShadow = if (isLightMode) 4.dp else 0.dp
    val cardBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    val exportBusy = isExportingApk || (apkExportProgress?.isActive == true)

    val latestCurrentSettings by rememberUpdatedState(currentSettings)
    val latestOnSave by rememberUpdatedState(onSave)

    fun buildDraftSettings(base: AiSettings = latestCurrentSettings): AiSettings = AiSettings(
        selectedProvider = selectedProvider,
        geminiApiKey = geminiKey,
        groqApiKey = groqKey,
        openRouterApiKey = openRouterKey,
        openAiApiKey = openAiKey,
        modelName = modelName,
        autoSelectModel = autoSelectModel,
        temperature = temperature,
        maxTokens = maxTokens,
        topP = topP,
        themeMode = base.themeMode,
        accentColor = base.accentColor,
        editorTheme = base.editorTheme,
        autoSaveEnabled = base.autoSaveEnabled,
        autoApplyAiChanges = base.autoApplyAiChanges,
        buildNotificationsEnabled = base.buildNotificationsEnabled,
        lowRamMode = base.lowRamMode,
        localBuildServerUrl = localBuildServerUrl,
        localModelPath = localModelPath,
        projectTargetType = base.projectTargetType,
        failoverPriorities = base.failoverPriorities,
        backupApiKeys = backupApiKeys,
        customSystemInstructions = customSystemInstructions
    )

    fun commitImmediately() {
        hasPendingTextDraft = false
        saveStatus = SettingsSaveStatus.SAVED
        latestOnSave(buildDraftSettings())
    }

    // Keep drafts aligned when external DataStore state updates (unless user is mid-typing)
    LaunchedEffect(currentSettings) {
        if (!hasPendingTextDraft) {
            selectedProvider = currentSettings.selectedProvider
            geminiKey = currentSettings.geminiApiKey
            groqKey = currentSettings.groqApiKey
            openRouterKey = currentSettings.openRouterApiKey
            openAiKey = currentSettings.openAiApiKey
            modelName = currentSettings.modelName
            autoSelectModel = currentSettings.autoSelectModel
            temperature = currentSettings.temperature
            maxTokens = currentSettings.maxTokens
            topP = currentSettings.topP
            localBuildServerUrl = currentSettings.localBuildServerUrl
            localModelPath = currentSettings.localModelPath
            backupApiKeys = currentSettings.backupApiKeys
            customSystemInstructions = currentSettings.customSystemInstructions
        }
    }

    // Debounced auto-save for text inputs (API keys, manual model ID, remote build URL, AI instructions)
    LaunchedEffect(
        hasPendingTextDraft,
        geminiKey,
        groqKey,
        openRouterKey,
        openAiKey,
        modelName,
        localBuildServerUrl,
        customSystemInstructions
    ) {
        if (hasPendingTextDraft) {
            saveStatus = SettingsSaveStatus.SAVING
            delay(350L)
            hasPendingTextDraft = false
            latestOnSave(buildDraftSettings())
            saveStatus = SettingsSaveStatus.SAVED
        }
    }

    // Flush any uncommitted text draft immediately when leaving Settings or backgrounding the app
    val latestPendingFlag by rememberUpdatedState(hasPendingTextDraft)
    val latestDraftBuilder by rememberUpdatedState({ buildDraftSettings() })
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP && latestPendingFlag) {
                hasPendingTextDraft = false
                latestOnSave(latestDraftBuilder())
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (latestPendingFlag) {
                latestOnSave(latestDraftBuilder())
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshMemoryStatus()
        viewModel.refreshLocalModels()
        installedApkInfo = withContext(Dispatchers.IO) {
            ProjectExportHelper.getInstalledAppApkInfo(context)
        }
    }

    val curatedAndDiscoveredModels = remember(discoveredModels, selectedProvider) {
        val merged = ModelDiscoveryService.defaultModelsFor(selectedProvider) +
            discoveredModels[selectedProvider].orEmpty()
        ModelDiscoveryService.filterFreeModels(selectedProvider, merged)
            .sortedByDescending { ModelDiscoveryService.scoreModel(selectedProvider, it) }
    }
    val detectedForSelected = detectedModels[selectedProvider]
        ?.takeIf { ModelDiscoveryService.isFreeModel(selectedProvider, it) }
        ?: curatedAndDiscoveredModels.firstOrNull()
    val isSelectedRefreshing = refreshingProviders.contains(selectedProvider)
    val selectedDiscoveryError = discoveryErrors[selectedProvider]

    LaunchedEffect(detectedForSelected, selectedProvider, autoSelectModel) {
        if (autoSelectModel && !detectedForSelected.isNullOrBlank()) {
            modelName = detectedForSelected
        } else if (!ModelDiscoveryService.isFreeModel(selectedProvider, modelName)) {
            modelName = detectedForSelected ?: selectedProvider.defaultModel
        }
    }

    // Activity Result Launchers
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setBuildNotificationsEnabled(true)
            viewModel.showToast("Build notifications enabled")
        } else {
            viewModel.setBuildNotificationsEnabled(false)
            viewModel.showToast("Notification permission denied")
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importLocalModel(uri)
        }
    }

    val settingsApkSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri ->
        val targetFile = pendingExportFile
        val targetName = pendingExportName
        val isCompiled = pendingExportIsCompiledProject
        pendingExportFile = null
        if (uri != null && targetFile != null) {
            isExportingApk = true
            coroutineScope.launch {
                val outcome = withContext(Dispatchers.IO) {
                    ProjectExportHelper.saveApkFileToUri(
                        context = context,
                        uri = uri,
                        sourceFile = targetFile,
                        fileName = targetName,
                        onProgress = { viewModel.updateApkExportProgress(it) }
                    )
                }
                isExportingApk = false
                apkExportStatus = outcome.message
                if (outcome.success && isCompiled) {
                    viewModel.markCompiledApkExported(outcome.savedPathDisplay.ifBlank { outcome.fileName })
                }
                viewModel.showToast(outcome.message)
            }
        }
    }

    @Composable
    fun renderDetailContent(page: SettingsSubPage) {
        when (page) {
            SettingsSubPage.AI_MODELS -> {
                AiModelsSettingsPage(
                    selectedProvider = selectedProvider,
                    onSelectProvider = { provider ->
                        val previousDefault = selectedProvider.defaultModel
                        val previousDetected = detectedModels[selectedProvider]
                        selectedProvider = provider
                        val providerDetected = detectedModels[provider]
                            ?.takeIf { ModelDiscoveryService.isFreeModel(provider, it) }
                        if (autoSelectModel && !providerDetected.isNullOrBlank()) {
                            modelName = providerDetected
                        } else if (modelName.isBlank() ||
                            modelName == previousDefault ||
                            modelName == previousDetected ||
                            !ModelDiscoveryService.isFreeModel(provider, modelName)
                        ) {
                            modelName = providerDetected ?: provider.defaultModel
                        }
                        commitImmediately()
                    },
                    modelName = modelName,
                    autoSelectModel = autoSelectModel,
                    curatedAndDiscoveredModels = curatedAndDiscoveredModels,
                    detectedForSelected = detectedForSelected,
                    isSelectedRefreshing = isSelectedRefreshing,
                    selectedDiscoveryError = selectedDiscoveryError,
                    onSelectModel = { candidate ->
                        autoSelectModel = false
                        modelName = candidate
                        commitImmediately()
                    },
                    onSelectAutoModel = { resolvedModel ->
                        autoSelectModel = true
                        modelName = resolvedModel
                        commitImmediately()
                    },
                    onManualModelNameChange = { input ->
                        autoSelectModel = false
                        modelName = input
                        hasPendingTextDraft = true
                        saveStatus = SettingsSaveStatus.SAVING
                    },
                    onRefreshModels = { onRefreshModels(selectedProvider, buildDraftSettings()) },
                    geminiKey = geminiKey,
                    groqKey = groqKey,
                    openRouterKey = openRouterKey,
                    openAiKey = openAiKey,
                    onProviderKeyChange = { provider, value ->
                        when (provider) {
                            ProviderType.GEMINI -> geminiKey = value
                            ProviderType.GROQ -> groqKey = value
                            ProviderType.OPENROUTER -> openRouterKey = value
                            ProviderType.OPENAI -> openAiKey = value
                            ProviderType.LOCAL -> Unit
                        }
                        keyValidationStates.remove(provider)
                        hasPendingTextDraft = true
                        saveStatus = SettingsSaveStatus.SAVING
                    },
                    validationStates = keyValidationStates,
                    onTestProviderKey = { targetProvider ->
                        val keyToVerify = when (targetProvider) {
                            ProviderType.GEMINI -> geminiKey
                            ProviderType.GROQ -> groqKey
                            ProviderType.OPENROUTER -> openRouterKey
                            ProviderType.OPENAI -> openAiKey
                            ProviderType.LOCAL -> ""
                        }
                        keyValidationStates[targetProvider] = ApiKeyVerificationResult.Verifying
                        coroutineScope.launch {
                            keyValidationStates[targetProvider] = ApiKeyVerifier.verify(
                                provider = targetProvider,
                                apiKey = keyToVerify
                            )
                        }
                    },
                    backupApiKeys = backupApiKeys,
                    backupValidationStates = backupKeyValidationStates,
                    onAddBackupKey = { targetProvider, newKey ->
                        val primary = when (targetProvider) {
                            ProviderType.GEMINI -> geminiKey
                            ProviderType.GROQ -> groqKey
                            ProviderType.OPENROUTER -> openRouterKey
                            ProviderType.OPENAI -> openAiKey
                            ProviderType.LOCAL -> ""
                        }
                        val nextList = ApiKeyPool.sanitizeBackups(
                            primaryKey = primary,
                            rawBackups = backupApiKeys[targetProvider].orEmpty() + newKey
                        )
                        backupApiKeys = backupApiKeys + (targetProvider to nextList)
                        commitImmediately()
                        viewModel.showToast("Added backup key for ${targetProvider.displayName}")
                    },
                    onRemoveBackupKey = { targetProvider, keyToRemove ->
                        val nextList = backupApiKeys[targetProvider].orEmpty()
                            .filterNot { it.trim() == keyToRemove.trim() }
                        backupApiKeys = if (nextList.isEmpty()) {
                            backupApiKeys - targetProvider
                        } else {
                            backupApiKeys + (targetProvider to nextList)
                        }
                        backupKeyValidationStates.remove("${targetProvider.id}:$keyToRemove")
                        commitImmediately()
                        viewModel.showToast("Removed backup key for ${targetProvider.displayName}")
                    },
                    onPromoteBackupKey = { targetProvider, keyToPromote ->
                        val currentPrimary = when (targetProvider) {
                            ProviderType.GEMINI -> geminiKey
                            ProviderType.GROQ -> groqKey
                            ProviderType.OPENROUTER -> openRouterKey
                            ProviderType.OPENAI -> openAiKey
                            ProviderType.LOCAL -> ""
                        }
                        val (newPrimary, newBackups) = ApiKeyPool.promoteBackup(
                            primaryKey = currentPrimary,
                            currentBackups = backupApiKeys[targetProvider].orEmpty(),
                            backupToPromote = keyToPromote
                        )
                        when (targetProvider) {
                            ProviderType.GEMINI -> geminiKey = newPrimary
                            ProviderType.GROQ -> groqKey = newPrimary
                            ProviderType.OPENROUTER -> openRouterKey = newPrimary
                            ProviderType.OPENAI -> openAiKey = newPrimary
                            ProviderType.LOCAL -> Unit
                        }
                        backupApiKeys = if (newBackups.isEmpty()) {
                            backupApiKeys - targetProvider
                        } else {
                            backupApiKeys + (targetProvider to newBackups)
                        }
                        keyValidationStates.remove(targetProvider)
                        commitImmediately()
                        viewModel.showToast("Promoted backup key to primary for ${targetProvider.displayName}")
                    },
                    onTestBackupKey = { targetProvider, keyToVerify ->
                        val stateKey = "${targetProvider.id}:$keyToVerify"
                        backupKeyValidationStates[stateKey] = ApiKeyVerificationResult.Verifying
                        coroutineScope.launch {
                            backupKeyValidationStates[stateKey] = ApiKeyVerifier.verify(
                                provider = targetProvider,
                                apiKey = keyToVerify
                            )
                        }
                    },
                    temperature = temperature,
                    maxTokens = maxTokens,
                    topP = topP,
                    onTemperatureChange = { temperature = it },
                    onMaxTokensChange = { maxTokens = it },
                    onTopPChange = { topP = it },
                    onSliderCommit = { commitImmediately() },
                    onAutoTuneParameters = {
                        temperature = 0.7f
                        topP = 0.95f
                        maxTokens = 4096
                        commitImmediately()
                        viewModel.showToast("Auto-tuned parameters for your device & model")
                    },
                    localModels = localModels,
                    localModelPath = localModelPath,
                    loadedModelName = loadedModelName,
                    onSelectLocalModelPath = { path ->
                        localModelPath = path
                        commitImmediately()
                    },
                    onOpenLocalLlmPage = { activeSubPage = SettingsSubPage.LOCAL_LLM },
                    onApplyPreset = { preset ->
                        selectedProvider = preset.provider
                        modelName = preset.modelName
                        autoSelectModel = preset.autoSelectModel
                        temperature = preset.temperature
                        maxTokens = preset.maxTokens
                        topP = preset.topP
                        commitImmediately()
                        viewModel.showToast("Applied preset: ${preset.title}")
                    },
                    failoverPriorities = currentSettings.failoverPriorities,
                    onUpdatePriorities = { sequence ->
                        viewModel.updateFailoverPriorities(selectedProvider, sequence)
                        commitImmediately()
                    },
                    customSystemInstructions = customSystemInstructions,
                    onCustomSystemInstructionsChange = { value ->
                        customSystemInstructions = value.take(4000)
                        hasPendingTextDraft = true
                        saveStatus = SettingsSaveStatus.SAVING
                    },
                    onClearCustomSystemInstructions = {
                        customSystemInstructions = ""
                        commitImmediately()
                    },
                    expandAdvancedSignal = aiAdvancedExpandSignal,
                    cardShadow = cardShadow,
                    cardBorder = cardBorder
                )
            }

            SettingsSubPage.APPEARANCE -> {
                AppearanceSettingsPage(
                    themeMode = currentSettings.themeMode,
                    accentColor = currentSettings.accentColor,
                    editorTheme = currentSettings.editorTheme,
                    onThemeModeChange = { viewModel.setThemeMode(it) },
                    onAccentColorChange = { viewModel.setAccentColor(it) },
                    onEditorThemeChange = { viewModel.setEditorTheme(it) },
                    cardShadow = cardShadow,
                    cardBorder = cardBorder
                )
            }

            SettingsSubPage.BUILD_STORAGE -> {
                BuildStorageSettingsPage(
                    autoSaveEnabled = currentSettings.autoSaveEnabled,
                    onAutoSaveChange = { viewModel.setAutoSaveEnabled(it) },
                    autoApplyAiChanges = currentSettings.autoApplyAiChanges,
                    onAutoApplyAiChangesChange = { viewModel.setAutoApplyAiChanges(it) },
                    buildNotificationsEnabled = currentSettings.buildNotificationsEnabled,
                    onBuildNotificationsChange = { checked ->
                        if (!checked) {
                            viewModel.setBuildNotificationsEnabled(false)
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.setBuildNotificationsEnabled(true)
                        }
                    },
                    lowRamMode = currentSettings.lowRamMode,
                    onLowRamModeChange = { viewModel.setLowRamMode(it) },
                    localBuildServerUrl = localBuildServerUrl,
                    onLocalBuildServerUrlChange = { url ->
                        localBuildServerUrl = url
                        hasPendingTextDraft = true
                        saveStatus = SettingsSaveStatus.SAVING
                    },
                    onImportZipClick = {
                        viewModel.openProjectImportSheet(ImportSheetMode.ZIP_UPLOAD)
                    },
                    onImportGithubClick = {
                        viewModel.openProjectImportSheet(ImportSheetMode.GITHUB_URL)
                    },
                    lastCompiledApk = lastCompiledApk,
                    installedApkInfo = installedApkInfo,
                    exportBusy = exportBusy,
                    apkExportStatus = apkExportStatus,
                    onExportCompiledToDownloads = { artifact ->
                        isExportingApk = true
                        coroutineScope.launch {
                            val outcome = withContext(Dispatchers.IO) {
                                ProjectExportHelper.exportApkFileToDownloads(
                                    context = context,
                                    sourceFile = artifact.apkFile,
                                    targetFileName = artifact.fileName,
                                    onProgress = { viewModel.updateApkExportProgress(it) }
                                )
                            }
                            isExportingApk = false
                            if (outcome.success) {
                                apkExportStatus = outcome.message
                                viewModel.markCompiledApkExported(outcome.savedPathDisplay.ifBlank { outcome.fileName })
                                viewModel.showToast(outcome.message)
                            } else if (outcome.needsSaveAsPicker) {
                                viewModel.clearApkExportProgress()
                                pendingExportFile = artifact.apkFile
                                pendingExportName = artifact.fileName
                                pendingExportIsCompiledProject = true
                                settingsApkSafLauncher.launch(artifact.fileName)
                            } else {
                                apkExportStatus = outcome.message
                                viewModel.showToast(outcome.message)
                            }
                        }
                    },
                    onExportCompiledSaveAs = { artifact ->
                        pendingExportFile = artifact.apkFile
                        pendingExportName = artifact.fileName
                        pendingExportIsCompiledProject = true
                        settingsApkSafLauncher.launch(artifact.fileName)
                    },
                    onExportInstalledToDownloads = { apkFile, fileName ->
                        isExportingApk = true
                        coroutineScope.launch {
                            val outcome = withContext(Dispatchers.IO) {
                                ProjectExportHelper.exportApkFileToDownloads(
                                    context = context,
                                    sourceFile = apkFile,
                                    targetFileName = fileName,
                                    onProgress = { viewModel.updateApkExportProgress(it) }
                                )
                            }
                            isExportingApk = false
                            apkExportStatus = outcome.message
                            viewModel.showToast(outcome.message)
                        }
                    },
                    onExportInstalledSaveAs = { apkFile, fileName ->
                        pendingExportFile = apkFile
                        pendingExportName = fileName
                        pendingExportIsCompiledProject = false
                        settingsApkSafLauncher.launch(fileName)
                    },
                    onPlantToolchainFiles = { viewModel.plantBundledToolchainFiles() },
                    expandAdvancedSignal = buildAdvancedExpandSignal,
                    cardShadow = cardShadow,
                    cardBorder = cardBorder
                )
            }

            SettingsSubPage.SIGNING_PROGUARD -> {
                SigningProguardSettingsPage(
                    config = signingProguardConfig,
                    projectFiles = projectFiles,
                    onConfigChange = { viewModel.updateSigningProguardConfig(it) },
                    onImportKeystoreUri = { uri -> viewModel.importCustomKeystore(uri) },
                    onRemoveKeystore = { viewModel.removeCustomKeystore() },
                    onApplyProguardToWorkspace = { rules -> viewModel.applyProguardRulesToWorkspace(rules) },
                    onNotify = { msg -> viewModel.showToast(msg) },
                    cardShadow = cardShadow,
                    cardBorder = cardBorder
                )
            }

            SettingsSubPage.LOCAL_LLM -> {
                LocalLlmSettingsPage(
                    memoryStatus = memoryStatus,
                    localModels = localModels,
                    localModelPath = localModelPath,
                    isModelLoaded = isModelLoaded,
                    loadedModelName = loadedModelName,
                    isLoadingModel = isLoadingModel,
                    downloadState = downloadState,
                    onLoadSelectedOrFirst = { viewModel.loadSelectedOrFirstLocalModel() },
                    onUnloadModel = { viewModel.unloadLocalModel() },
                    onDownloadRecommended = { viewModel.downloadRecommendedModel() },
                    onCancelDownload = { viewModel.cancelModelDownload() },
                    onPickGgufFile = { filePickerLauncher.launch(arrayOf("*/*")) },
                    onLoadSpecificModel = { path ->
                        localModelPath = path
                        commitImmediately()
                        viewModel.loadLocalModel(path)
                    },
                    onDeleteModel = { viewModel.deleteLocalModel(it) },
                    cardShadow = cardShadow,
                    cardBorder = cardBorder,
                    inferenceTelemetry = localTelemetry,
                    deviceProfile = localDeviceProfile,
                    onDownloadFromUrl = {
                        viewModel.clearLinkVerification()
                        showLocalUrlDownloadDialog = true
                    }
                )
                if (showLocalUrlDownloadDialog) {
                    UrlDownloadDialog(
                        verificationResult = linkVerificationResult,
                        isVerifying = isVerifyingModelLink,
                        onVerifyUrl = { url, fileName -> viewModel.verifyDirectModelUrl(url, fileName) },
                        onDismiss = {
                            viewModel.clearLinkVerification()
                            showLocalUrlDownloadDialog = false
                        },
                        onStartDownload = { url, fileName ->
                            viewModel.clearLinkVerification()
                            showLocalUrlDownloadDialog = false
                            viewModel.downloadCustomGgufUrl(url, fileName)
                        }
                    )
                }
            }

            SettingsSubPage.API_USAGE -> {
                val activeModelsMap = remember(selectedProvider, modelName, detectedModels) {
                    mapOf(
                        ProviderType.GEMINI to (
                            if (selectedProvider == ProviderType.GEMINI && modelName.isNotBlank()) modelName
                            else detectedModels[ProviderType.GEMINI] ?: ProviderType.GEMINI.defaultModel
                        ),
                        ProviderType.GROQ to (
                            if (selectedProvider == ProviderType.GROQ && modelName.isNotBlank()) modelName
                            else detectedModels[ProviderType.GROQ] ?: ProviderType.GROQ.defaultModel
                        ),
                        ProviderType.OPENROUTER to (
                            if (selectedProvider == ProviderType.OPENROUTER && modelName.isNotBlank()) modelName
                            else detectedModels[ProviderType.OPENROUTER] ?: ProviderType.OPENROUTER.defaultModel
                        )
                    )
                }
                ApiUsageMonitorPage(
                    activeModels = activeModelsMap,
                    cardShadow = cardShadow,
                    cardBorder = cardBorder
                )
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen")
    ) {
        val isTwoPane = maxWidth >= 680.dp

        if (isTwoPane) {
            BackHandler { onBack() }
            val currentDetail = activeSubPage ?: SettingsSubPage.AI_MODELS

            Row(modifier = Modifier.fillMaxSize()) {
                SettingsHubColumn(
                    selectedSubPage = currentDetail,
                    selectedProvider = selectedProvider,
                    modelName = modelName.ifBlank { selectedProvider.defaultModel },
                    currentSettings = currentSettings,
                    localModelsCount = localModels.size,
                    isModelLoaded = isModelLoaded,
                    signingSummary = signingProguardConfig.summaryLabel,
                    signingBadge = if (signingProguardConfig.useCustomKeystore) "CUSTOM" else null,
                    saveStatus = saveStatus,
                    searchQuery = searchQuery,
                    searchResults = searchResults,
                    onSearchQueryChange = { searchQuery = it },
                    onClearSearch = { searchQuery = "" },
                    onSelectSearchResult = { entry ->
                        if (entry.expandsAiAdvanced) aiAdvancedExpandSignal++
                        if (entry.expandsBuildAdvanced) buildAdvancedExpandSignal++
                        activeSubPage = entry.subPage
                    },
                    cardShadow = cardShadow,
                    cardBorder = cardBorder,
                    onSelectPage = { activeSubPage = it },
                    onFactoryResetClick = { showFactoryResetDialog = true },
                    modifier = Modifier
                        .width(310.dp)
                        .fillMaxHeight()
                )

                VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SettingsSubPageHeader(
                        subPage = currentDetail,
                        showBackButton = false,
                        saveStatus = saveStatus,
                        onBack = {}
                    )
                    renderDetailContent(currentDetail)
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        } else {
            BackHandler {
                when {
                    activeSubPage != null -> activeSubPage = null
                    searchQuery.isNotEmpty() -> searchQuery = ""
                    else -> onBack()
                }
            }

            AnimatedContent(
                targetState = activeSubPage,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "settings_subpage_nav",
                modifier = Modifier.fillMaxSize()
            ) { page ->
                if (page == null) {
                    SettingsHubColumn(
                        selectedSubPage = null,
                        selectedProvider = selectedProvider,
                        modelName = modelName.ifBlank { selectedProvider.defaultModel },
                        currentSettings = currentSettings,
                        localModelsCount = localModels.size,
                        isModelLoaded = isModelLoaded,
                        signingSummary = signingProguardConfig.summaryLabel,
                        signingBadge = if (signingProguardConfig.useCustomKeystore) "CUSTOM" else null,
                        saveStatus = saveStatus,
                        searchQuery = searchQuery,
                        searchResults = searchResults,
                        onSearchQueryChange = { searchQuery = it },
                        onClearSearch = { searchQuery = "" },
                        onSelectSearchResult = { entry ->
                            if (entry.expandsAiAdvanced) aiAdvancedExpandSignal++
                            if (entry.expandsBuildAdvanced) buildAdvancedExpandSignal++
                            activeSubPage = entry.subPage
                        },
                        cardShadow = cardShadow,
                        cardBorder = cardBorder,
                        onSelectPage = { activeSubPage = it },
                        onFactoryResetClick = { showFactoryResetDialog = true },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SettingsSubPageHeader(
                            subPage = page,
                            showBackButton = true,
                            saveStatus = saveStatus,
                            onBack = { activeSubPage = null }
                        )
                        renderDetailContent(page)
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    if (showFactoryResetDialog) {
        FactoryResetConfirmationDialog(
            onConfirm = {
                showFactoryResetDialog = false
                viewModel.resetSettingsToFactoryDefaults()
            },
            onDismiss = { showFactoryResetDialog = false }
        )
    }
}

@Composable
private fun SettingsHubColumn(
    selectedSubPage: SettingsSubPage?,
    selectedProvider: ProviderType,
    modelName: String,
    currentSettings: AiSettings,
    localModelsCount: Int,
    isModelLoaded: Boolean,
    signingSummary: String,
    signingBadge: String?,
    saveStatus: SettingsSaveStatus,
    searchQuery: String,
    searchResults: List<SettingsSearchEntry>,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSelectSearchResult: (SettingsSearchEntry) -> Unit,
    cardShadow: Dp,
    cardBorder: BorderStroke,
    onSelectPage: (SettingsSubPage) -> Unit,
    onFactoryResetClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentPalette = LocalAppAccentPalette.current

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsHubSearchBar(
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
            onClear = onClearSearch
        )

        if (searchQuery.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = cardBorder,
                shadowElevation = cardShadow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_search_results_card")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (searchResults.isEmpty()) {
                                "No Matching Settings"
                            } else {
                                "${searchResults.size} Matching Option${if (searchResults.size == 1) "" else "s"}"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = onClearSearch,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Reset", fontSize = 12.sp, color = accentPalette.primary)
                        }
                    }

                    if (searchResults.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp, horizontal = 12.dp)
                                .testTag("settings_search_empty_state"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SearchOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "Nothing matched \"${searchQuery.trim()}\"",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Try keywords like API key, ping, theme, accent, APK, server, or GGUF.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        searchResults.forEach { entry ->
                            SettingsSearchResultRow(
                                entry = entry,
                                selected = selectedSubPage == entry.subPage,
                                onClick = { onSelectSearchResult(entry) }
                            )
                        }
                    }
                }
            }
        } else {
            SettingsHubHeaderCard(
                selectedProvider = selectedProvider,
                activeModel = modelName,
                saveStatus = saveStatus,
                accentColor = accentPalette.primary,
                cardBorder = cardBorder,
                cardShadow = cardShadow
            )

            SettingsHubLiveUsageStrip(
                onOpenMonitor = { onSelectPage(SettingsSubPage.API_USAGE) },
                cardShadow = cardShadow,
                cardBorder = cardBorder
            )

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = cardBorder,
                shadowElevation = cardShadow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SettingsHubNavRow(
                        title = SettingsSubPage.AI_MODELS.title,
                        subtitle = "${selectedProvider.displayName} · $modelName",
                        icon = SettingsSubPage.AI_MODELS.icon,
                        selected = selectedSubPage == SettingsSubPage.AI_MODELS,
                        badgeText = selectedProvider.displayName,
                        onClick = { onSelectPage(SettingsSubPage.AI_MODELS) },
                        testTag = "settings_hub_ai_models"
                    )

                    SettingsHubNavRow(
                        title = SettingsSubPage.API_USAGE.title,
                        subtitle = "Rate limits, live tok/s & cost estimator",
                        icon = SettingsSubPage.API_USAGE.icon,
                        selected = selectedSubPage == SettingsSubPage.API_USAGE,
                        badgeText = "LIVE",
                        onClick = { onSelectPage(SettingsSubPage.API_USAGE) },
                        testTag = "settings_hub_api_usage"
                    )

                    SettingsHubNavRow(
                        title = SettingsSubPage.APPEARANCE.title,
                        subtitle = "${currentSettings.themeMode.displayName} · ${currentSettings.accentColor.displayName} · ${currentSettings.editorTheme.displayName}",
                        icon = SettingsSubPage.APPEARANCE.icon,
                        selected = selectedSubPage == SettingsSubPage.APPEARANCE,
                        onClick = { onSelectPage(SettingsSubPage.APPEARANCE) },
                        testTag = "settings_hub_appearance"
                    )

                    SettingsHubNavRow(
                        title = SettingsSubPage.BUILD_STORAGE.title,
                        subtitle = if (currentSettings.autoSaveEnabled) {
                            "Auto-save on · Workspace & APK export"
                        } else {
                            "Auto-save off · Workspace & APK export"
                        },
                        icon = SettingsSubPage.BUILD_STORAGE.icon,
                        selected = selectedSubPage == SettingsSubPage.BUILD_STORAGE,
                        onClick = { onSelectPage(SettingsSubPage.BUILD_STORAGE) },
                        testTag = "settings_hub_build_storage"
                    )

                    SettingsHubNavRow(
                        title = SettingsSubPage.SIGNING_PROGUARD.title,
                        subtitle = signingSummary,
                        icon = SettingsSubPage.SIGNING_PROGUARD.icon,
                        selected = selectedSubPage == SettingsSubPage.SIGNING_PROGUARD,
                        badgeText = signingBadge,
                        onClick = { onSelectPage(SettingsSubPage.SIGNING_PROGUARD) },
                        testTag = "settings_hub_signing_proguard"
                    )

                    SettingsHubNavRow(
                        title = SettingsSubPage.LOCAL_LLM.title,
                        subtitle = when {
                            isModelLoaded -> "Model active in RAM · $localModelsCount stored"
                            localModelsCount > 0 -> "$localModelsCount GGUF model(s) ready"
                            else -> "Download or import GGUF models"
                        },
                        icon = SettingsSubPage.LOCAL_LLM.icon,
                        selected = selectedSubPage == SettingsSubPage.LOCAL_LLM,
                        badgeText = if (isModelLoaded) "LOADED" else null,
                        onClick = { onSelectPage(SettingsSubPage.LOCAL_LLM) },
                        testTag = "settings_hub_local_llm"
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            SettingsFactoryResetButton(onClick = onFactoryResetClick)
        }

        Text(
            text = "Ai ApkBuild Studio v1.0 • Designed for Mobile",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .testTag("settings_version_info")
        )
    }
}

@Composable
private fun SettingsSubPageHeader(
    subPage: SettingsSubPage,
    showBackButton: Boolean,
    saveStatus: SettingsSaveStatus,
    onBack: () -> Unit
) {
    val accentPalette = LocalAppAccentPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showBackButton) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_subpage_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Settings",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = subPage.title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subPage.description,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (showBackButton) {
            Spacer(modifier = Modifier.width(8.dp))
            SettingsSaveStatusPill(saveStatus = saveStatus, accentColor = accentPalette.primary)
        }
    }
}
