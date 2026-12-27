package com.example.apkgod

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.apkgod.data.FirestoreWorkspaceRepository
import com.example.apkgod.data.ModelDiscoveryService
import com.example.apkgod.data.ProviderType
import com.example.apkgod.ui.AiFixBottomSheet
import com.example.apkgod.ui.ApkBuildDialog
import com.example.apkgod.ui.ApkExportProgressCard
import com.example.apkgod.ui.ChatScreen
import com.example.apkgod.ui.ChatSessionsBottomSheet
import com.example.apkgod.ui.CodeScreen
import com.example.apkgod.ui.CompilerLogAutoFixSheet
import com.example.apkgod.ui.FailoverBanner
import com.example.apkgod.ui.LocalAdaptiveDisplaySpec
import com.example.apkgod.ui.ProjectImportBottomSheet
import com.example.apkgod.ui.MainTopBar
import com.example.apkgod.ui.ModelSelectorBottomSheet
import com.example.apkgod.ui.OfflineLlmTabScreen
import com.example.apkgod.ui.PreviewScreen
import com.example.apkgod.ui.PromptTemplatesScreen
import com.example.apkgod.ui.ProjectExportHelper
import com.example.apkgod.ui.ResponsiveLayoutWrapper
import com.example.apkgod.ui.SettingsScreen
import com.example.apkgod.ui.SplashOverlay
import com.example.apkgod.ui.StudioDesignerScreen
import com.example.apkgod.ui.TerminalScreen
import com.example.apkgod.ui.WorkspaceExportBottomSheet
import com.example.apkgod.ui.ComposeGeneratorScreen
import com.example.apkgod.ui.WorkspaceHubScreen
import com.example.apkgod.ui.rememberAdaptiveDisplaySpec
import com.example.apkgod.ui.theme.ApkGodTheme
import com.example.apkgod.ui.theme.LocalAppAccentPalette
import com.example.apkgod.viewmodel.ApkBuildUiState
import com.example.apkgod.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val BUILD_NOTIFICATION_CHANNEL_ID = "apk_build_status"

private data class NavTabItem(
    val index: Int,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

private val HUB_SUB_TABS = setOf(
    MainViewModel.TAB_STUDIO,
    MainViewModel.TAB_TEMPLATES,
    MainViewModel.TAB_OFFLINE_LLM,
    MainViewModel.TAB_CONSOLE,
    MainViewModel.TAB_COMPOSE_GEN
)

private val NAV_TABS = listOf(
    NavTabItem(MainViewModel.TAB_CHAT, "Chat", Icons.AutoMirrored.Filled.Message, "nav_tab_chat"),
    NavTabItem(MainViewModel.TAB_PREVIEW, "Preview", Icons.Default.Visibility, "nav_tab_preview"),
    NavTabItem(MainViewModel.TAB_CODE, "Code", Icons.Default.Code, "nav_tab_code"),
    NavTabItem(MainViewModel.TAB_HUB, "Hub", Icons.Default.Widgets, "nav_tab_hub"),
    NavTabItem(MainViewModel.TAB_SETTINGS, "Settings", Icons.Default.Settings, "nav_tab_settings")
)

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        createBuildNotificationChannel(this)

        setContent {
            val app = LocalContext.current.applicationContext as Application
            val uid = "local_user"
            key(uid) {
                val firestoreRepository = FirestoreWorkspaceRepository(null, null)
                val viewModel: MainViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            MainViewModel(
                                application = app,
                                firestoreRepository = firestoreRepository,
                                currentUserId = uid
                            )
                        }
                    }
                )
                val selectedTab by viewModel.selectedTab.collectAsState()
                val aiSettings by viewModel.aiSettings.collectAsState()
                val selectedProvider by viewModel.selectedProvider.collectAsState()
                val selectedModel by viewModel.selectedModel.collectAsState()
                val sessions by viewModel.sessions.collectAsState()
                val currentSessionId by viewModel.currentSessionId.collectAsState()
                val projectFiles by viewModel.projectFiles.collectAsState()
                val apkBuildState by viewModel.apkBuildState.collectAsState()
                val discoveredModels by viewModel.discoveredModels.collectAsState()
                val detectedModels by viewModel.detectedModels.collectAsState()
                val refreshingProviders by viewModel.refreshingProviders.collectAsState()
                val discoveryErrors by viewModel.discoveryErrors.collectAsState()
                val loadedLocalModelName by viewModel.loadedLocalModelName.collectAsState()
                val activeFailoverEvent by viewModel.activeFailoverEvent.collectAsStateWithLifecycle()

                ApkGodTheme(
                    themeMode = aiSettings.themeMode,
                    accentColor = aiSettings.accentColor
                ) {
                    val adaptiveSpec = rememberAdaptiveDisplaySpec()
                    val accentPalette = LocalAppAccentPalette.current
                    val isLightMode = MaterialTheme.colorScheme.background.luminance() > 0.5f

                    CompositionLocalProvider(LocalAdaptiveDisplaySpec provides adaptiveSpec) {
                        var showSessionsSheet by remember { mutableStateOf(false) }
                        var showModelSelectorSheet by remember { mutableStateOf(false) }
                        var showOverflowMenu by remember { mutableStateOf(false) }
                        var showSplash by remember { mutableStateOf(true) }
                        val totalErrors by viewModel.totalErrorCount.collectAsState()
                        val compilationStatus by viewModel.compilationStatus.collectAsState()
                        val aiFixState by viewModel.aiFixState.collectAsStateWithLifecycle()
                        val consoleBadgeErrors = totalErrors + compilationStatus.errorCount
                        val snackbarHostState = remember { SnackbarHostState() }
                        val coroutineScope = rememberCoroutineScope()
                        val context = LocalContext.current
                        val haptic = LocalHapticFeedback.current

                        val isHubSubRoute = selectedTab in HUB_SUB_TABS
                        BackHandler(enabled = selectedTab != MainViewModel.TAB_CHAT) {
                            if (isHubSubRoute) {
                                viewModel.selectTab(MainViewModel.TAB_HUB)
                            } else {
                                viewModel.selectTab(MainViewModel.TAB_CHAT)
                            }
                        }

                        val lastCompiledApk by viewModel.lastCompiledApk.collectAsState()
                        val apkExportProgress by viewModel.apkExportProgress.collectAsState()
                        var pendingApkDownloadBytes by remember { mutableStateOf<ByteArray?>(null) }
                        var pendingApkDownloadFile by remember { mutableStateOf<File?>(null) }
                        var pendingApkDownloadName by remember { mutableStateOf("ai-apkbuild-app.apk") }
                        var pendingApkDownloadCallback by remember { mutableStateOf<((String) -> Unit)?>(null) }

                        val saveApkLauncher = rememberLauncherForActivityResult(
                            contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
                        ) { uri ->
                            val bytes = pendingApkDownloadBytes
                            val file = pendingApkDownloadFile
                            val fileName = pendingApkDownloadName
                            val onSaved = pendingApkDownloadCallback
                            pendingApkDownloadBytes = null
                            pendingApkDownloadFile = null
                            pendingApkDownloadCallback = null
                            if (uri != null && (bytes != null || file != null)) {
                                coroutineScope.launch {
                                    val outcome = withContext(Dispatchers.IO) {
                                        if (bytes != null) {
                                            ProjectExportHelper.saveApkToUri(
                                                context = context,
                                                uri = uri,
                                                apkBytes = bytes,
                                                fileName = fileName,
                                                onProgress = { viewModel.updateApkExportProgress(it) }
                                            )
                                        } else {
                                            ProjectExportHelper.saveApkFileToUri(
                                                context = context,
                                                uri = uri,
                                                sourceFile = file!!,
                                                fileName = fileName,
                                                onProgress = { viewModel.updateApkExportProgress(it) }
                                            )
                                        }
                                    }
                                    if (outcome.success) {
                                        viewModel.markCompiledApkExported(outcome.savedPathDisplay.ifBlank { outcome.fileName })
                                        onSaved?.invoke(outcome.message)
                                    }
                                    snackbarHostState.showSnackbar(outcome.message)
                                }
                            }
                        }

                        val showWorkspaceExportSheet by viewModel.showWorkspaceExportSheet.collectAsState()
                        val showProjectImportSheet by viewModel.showProjectImportSheet.collectAsState()
                        val projectImportInitialMode by viewModel.projectImportInitialMode.collectAsState()
                        val isImportingProject by viewModel.isImportingProject.collectAsState()
                        val importError by viewModel.importError.collectAsState()
                        val lastImportReport by viewModel.lastImportReport.collectAsState()
                        val showCompilerLogAutoFixDialog by viewModel.showCompilerLogAutoFixDialog.collectAsState()
                        val splitPreviewEnabled by viewModel.splitPreviewEnabled.collectAsState()
                        var pendingZipDownloadBytes by remember { mutableStateOf<ByteArray?>(null) }
                        var pendingZipDownloadName by remember { mutableStateOf("workspace.zip") }
                        val saveZipLauncher = rememberLauncherForActivityResult(
                            contract = ActivityResultContracts.CreateDocument("application/zip")
                        ) { uri ->
                            val bytes = pendingZipDownloadBytes
                            val fileName = pendingZipDownloadName
                            pendingZipDownloadBytes = null
                            if (uri != null && bytes != null) {
                                coroutineScope.launch {
                                    val outcome = withContext(Dispatchers.IO) {
                                        ProjectExportHelper.saveZipToUri(
                                            context = context,
                                            uri = uri,
                                            zipBytes = bytes,
                                            fileName = fileName
                                        )
                                    }
                                    if (outcome.success) {
                                        viewModel.dismissWorkspaceExportSheet()
                                    }
                                    snackbarHostState.showSnackbar(outcome.message)
                                }
                            }
                        }

                        LaunchedEffect(viewModel) {
                            viewModel.snackbarEvents.collect { message ->
                                val result = snackbarHostState.showSnackbar(
                                    message = message,
                                    actionLabel = if (message.contains("Settings", ignoreCase = true)) "Settings" else null,
                                    duration = SnackbarDuration.Short
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    viewModel.selectTab(MainViewModel.TAB_SETTINGS)
                                }
                            }
                        }

                        LaunchedEffect(viewModel, context) {
                            viewModel.toastEvents.collect { toastMsg ->
                                Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                            }
                        }

                        LaunchedEffect(viewModel, context) {
                            viewModel.buildNotificationEvents.collect { (message, isSuccess) ->
                                postBuildStatusNotification(
                                    context = context,
                                    message = message,
                                    isSuccess = isSuccess
                                )
                            }
                        }

                        if (showSessionsSheet) {
                            ChatSessionsBottomSheet(
                                sessions = sessions,
                                currentSessionId = currentSessionId,
                                onSelectSession = { sessionId ->
                                    viewModel.selectSession(sessionId)
                                    showSessionsSheet = false
                                },
                                onDeleteSession = { sessionId ->
                                    viewModel.deleteSession(sessionId)
                                },
                                onNewChat = {
                                    viewModel.createNewChat()
                                    showSessionsSheet = false
                                },
                                onDismiss = { showSessionsSheet = false }
                            )
                        }

                        if (showModelSelectorSheet) {
                            ModelSelectorBottomSheet(
                                provider = selectedProvider,
                                activeModel = selectedModel,
                                isAutoMode = aiSettings.autoSelectModel,
                                detectedBestModel = detectedModels[selectedProvider],
                                models = discoveredModels[selectedProvider].orEmpty(),
                                isRefreshing = refreshingProviders.contains(selectedProvider),
                                errorMessage = discoveryErrors[selectedProvider],
                                onSelectAuto = {
                                    viewModel.enableAutoModelSelection(selectedProvider)
                                    showModelSelectorSheet = false
                                },
                                onSelectManual = { chosen ->
                                    viewModel.selectModelManual(chosen, selectedProvider)
                                    showModelSelectorSheet = false
                                },
                                onRefresh = { viewModel.refreshModels(selectedProvider) },
                                onOpenSettings = {
                                    showModelSelectorSheet = false
                                    viewModel.selectTab(MainViewModel.TAB_SETTINGS)
                                },
                                onDismiss = { showModelSelectorSheet = false }
                            )
                        }

                        AiFixBottomSheet(
                            state = aiFixState,
                            onApplyPatch = { viewModel.applyAiFixPatch() },
                            onUndoPatch = { viewModel.undoLastAiFixPatch() },
                            onRetry = { viewModel.retryLastAiFix() },
                            onCancel = { viewModel.cancelAiFix() },
                            onDismiss = { viewModel.dismissAiFix() },
                            onOpenSettings = {
                                viewModel.dismissAiFix()
                                viewModel.selectTab(MainViewModel.TAB_SETTINGS)
                            },
                            onSendToChat = { viewModel.openActiveAiFixInChat() },
                            onOpenFileInCode = { path ->
                                viewModel.dismissAiFix()
                                viewModel.navigateToFile(path, 1)
                            },
                            onOpenPreview = {
                                viewModel.dismissAiFix()
                                viewModel.selectTab(MainViewModel.TAB_PREVIEW)
                            }
                        )

                        CompilerLogAutoFixSheet(
                            isVisible = showCompilerLogAutoFixDialog,
                            initialLogSeed = remember(showCompilerLogAutoFixDialog) {
                                if (showCompilerLogAutoFixDialog) viewModel.getActiveCompilerErrorLogSeed() else ""
                            },
                            projectFiles = projectFiles,
                            onRunAutoFix = { rawLog -> viewModel.autoFixCompilerErrorLogs(rawLog) },
                            onDismiss = { viewModel.dismissCompilerLogAutoFixDialog() }
                        )

                        WorkspaceExportBottomSheet(
                            isVisible = showWorkspaceExportSheet,
                            projectFiles = projectFiles,
                            onBuildSummary = { mode, includeRootFolder, title, appId, vCode, vName, iconTpl, iconBg ->
                                viewModel.buildWorkspaceArchiveSummary(
                                    mode = mode,
                                    includeRootFolder = includeRootFolder,
                                    appTitleOverride = title,
                                    applicationIdOverride = appId,
                                    versionCode = vCode,
                                    versionName = vName,
                                    iconTemplateId = iconTpl,
                                    iconBgHex = iconBg
                                )
                            },
                            onApplyQuickFix = { updater -> viewModel.applyProjectQuickFix(updater) },
                            onDownloadZip = { summary ->
                                coroutineScope.launch {
                                    val outcome = withContext(Dispatchers.IO) {
                                        ProjectExportHelper.downloadZipToDownloads(
                                            context = context,
                                            zipBytes = summary.zipBytes,
                                            fileName = summary.archiveFileName
                                        )
                                    }
                                    if (outcome.needsSaveAsPicker) {
                                        pendingZipDownloadBytes = summary.zipBytes
                                        pendingZipDownloadName = summary.archiveFileName
                                        saveZipLauncher.launch(summary.archiveFileName)
                                    } else {
                                        if (outcome.success) {
                                            viewModel.dismissWorkspaceExportSheet()
                                        }
                                        snackbarHostState.showSnackbar(outcome.message)
                                    }
                                }
                            },
                            onSaveZipAs = { summary ->
                                pendingZipDownloadBytes = summary.zipBytes
                                pendingZipDownloadName = summary.archiveFileName
                                saveZipLauncher.launch(summary.archiveFileName)
                            },
                            onShareZip = { summary ->
                                val statusMsg = ProjectExportHelper.shareZipArchive(
                                    context = context,
                                    zipBytes = summary.zipBytes,
                                    fileName = summary.archiveFileName,
                                    subject = "${summary.projectTitle} Workspace ZIP"
                                )
                                viewModel.dismissWorkspaceExportSheet()
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(statusMsg)
                                }
                            },
                            onDismiss = { viewModel.dismissWorkspaceExportSheet() }
                        )

                        ProjectImportBottomSheet(
                            isVisible = showProjectImportSheet,
                            initialMode = projectImportInitialMode,
                            isImporting = isImportingProject,
                            importError = importError,
                            lastReport = lastImportReport,
                            onImportZipStream = { stream, fileNameHint ->
                                viewModel.importZipArchive(stream, fileNameHint)
                            },
                            onImportGitHubRepo = { repoUrl ->
                                viewModel.importGitHubRepo(repoUrl)
                            },
                            onApplyQuickFix = { updater -> viewModel.applyProjectQuickFix(updater) },
                            onFixErrorsWithAi = { viewModel.fixImportedProjectErrorsWithAi() },
                            onCompleteWithAi = { viewModel.completeImportedProjectWithAi() },
                            onOpenCodeEditor = { viewModel.selectTab(MainViewModel.TAB_CODE) },
                            onResetReport = { viewModel.clearImportReport() },
                            onDismiss = { viewModel.dismissProjectImportSheet() }
                        )

                        ApkBuildDialog(
                            state = apkBuildState,
                            exportProgress = apkExportProgress,
                            onDismissExportProgress = { viewModel.clearApkExportProgress() },
                            onPrepareZip = { appName, packageId ->
                                val zipBytes = viewModel.prepareAndroidStudioProjectZip(
                                    appTitle = appName,
                                    applicationId = packageId
                                )
                                ProjectExportHelper.saveAndShareZip(
                                    context = context,
                                    zipBytes = zipBytes,
                                    prefix = "ai-apkbuild-project",
                                    openShareSheet = false
                                )
                            },
                            onBuildRemoteApk = { appName, packageId, serverUrl ->
                                viewModel.buildApkViaLocalServer(
                                    appTitle = appName,
                                    applicationId = packageId,
                                    serverUrlOverride = serverUrl
                                )
                            },
                            onCancelBuild = { viewModel.cancelApkBuild() },
                            onShareZip = { zipBytes ->
                                val statusMsg = ProjectExportHelper.saveAndShareZip(
                                    context = context,
                                    zipBytes = zipBytes,
                                    prefix = "ai-apkbuild-project",
                                    openShareSheet = true
                                )
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(statusMsg)
                                }
                            },
                            onDownloadApk = { apkBytes, appName, onSaved ->
                                coroutineScope.launch {
                                    val outcome = withContext(Dispatchers.IO) {
                                        ProjectExportHelper.downloadApk(
                                            context = context,
                                            apkBytes = apkBytes,
                                            appName = appName,
                                            onProgress = { viewModel.updateApkExportProgress(it) }
                                        )
                                    }
                                    if (outcome.success) {
                                        viewModel.markCompiledApkExported(outcome.savedPathDisplay.ifBlank { outcome.fileName })
                                        onSaved(outcome.message)
                                        snackbarHostState.showSnackbar(outcome.message)
                                    } else if (outcome.needsSaveAsPicker) {
                                        viewModel.clearApkExportProgress()
                                        pendingApkDownloadBytes = apkBytes
                                        pendingApkDownloadFile = null
                                        pendingApkDownloadName = outcome.fileName
                                        pendingApkDownloadCallback = onSaved
                                        saveApkLauncher.launch(outcome.fileName)
                                    } else {
                                        snackbarHostState.showSnackbar(outcome.message)
                                    }
                                }
                            },
                            onSaveApkAs = { apkBytes, appName, onSaved ->
                                val fileName = ProjectExportHelper.buildApkFileName(appName)
                                pendingApkDownloadBytes = apkBytes
                                pendingApkDownloadFile = null
                                pendingApkDownloadName = fileName
                                pendingApkDownloadCallback = { msg ->
                                    viewModel.markCompiledApkExported(fileName)
                                    onSaved(msg)
                                }
                                saveApkLauncher.launch(fileName)
                            },
                            onInstallApk = { apkBytes, appName ->
                                val statusMsg = ProjectExportHelper.saveAndInstallApk(context, apkBytes, appName)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(statusMsg)
                                }
                            },
                            onShareApk = { apkBytes, appName ->
                                val statusMsg = ProjectExportHelper.shareApk(context, apkBytes, appName)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(statusMsg)
                                }
                            },
                            onCopyServerScript = {
                                viewModel.showToast("Copied server.py build script")
                            },
                            onCopyTermuxSetup = {
                                viewModel.showToast("Copied Termux setup script (setup-termux-server.sh)")
                            },
                            onCopyBuildLogs = { count ->
                                viewModel.showToast("Copied $count build log lines")
                            },
                            onOpenGradleConsole = {
                                viewModel.dismissBuildApkDialog()
                                viewModel.selectTab(MainViewModel.TAB_CONSOLE)
                            },
                            onDismiss = {
                                viewModel.clearApkExportProgress()
                                viewModel.dismissBuildApkDialog()
                            }
                        )

                        val rootDensity = LocalDensity.current
                        val isImeVisible = WindowInsets.ime.getBottom(rootDensity) > 0
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .imePadding()
                        ) {
                            Scaffold(
                                modifier = Modifier.fillMaxSize(),
                                containerColor = MaterialTheme.colorScheme.background,
                                contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
                                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                                topBar = {
                                    val isLocal = selectedProvider == ProviderType.LOCAL
                                    val screenSubtitle = when (selectedTab) {
                                        MainViewModel.TAB_PREVIEW -> "Preview"
                                        MainViewModel.TAB_CODE -> "Code"
                                        MainViewModel.TAB_STUDIO -> "Icon & Splash Studio"
                                        MainViewModel.TAB_TEMPLATES -> "Prompt Templates"
                                        MainViewModel.TAB_COMPOSE_GEN -> "AI Compose Generator"
                                        MainViewModel.TAB_OFFLINE_LLM -> "Offline LLM Manager"
                                        MainViewModel.TAB_HUB -> "Workspace Hub"
                                        MainViewModel.TAB_CONSOLE -> "Integrated Terminal & Build Logs"
                                        MainViewModel.TAB_SETTINGS -> "Settings"
                                        else -> {
                                            if (isLocal) {
                                                val modelDisplayName = loadedLocalModelName
                                                    ?: (if (aiSettings.localModelPath.isNotBlank()) File(aiSettings.localModelPath).name else "No model")
                                                "On device · $modelDisplayName"
                                            } else {
                                                val formattedName = ModelDiscoveryService.formatModelDisplayName(selectedModel)
                                                "$formattedName · ${selectedProvider.displayName}"
                                            }
                                        }
                                    }

                                    MainTopBar(
                                        selectedTab = selectedTab,
                                        screenSubtitle = screenSubtitle,
                                        selectedProvider = selectedProvider,
                                        isLightMode = isLightMode,
                                        isNarrowPhone = adaptiveSpec.isNarrowPhone,
                                        consoleBadgeErrors = consoleBadgeErrors,
                                        showOverflowMenu = showOverflowMenu,
                                        lastCompiledApk = lastCompiledApk,
                                        isHubSubRoute = isHubSubRoute,
                                        haptic = haptic,
                                        onBackFromSubRoute = { viewModel.selectTab(MainViewModel.TAB_HUB) },
                                        onTitleClick = {
                                            if (selectedTab != MainViewModel.TAB_SETTINGS) {
                                                if (isLocal) {
                                                    viewModel.selectTab(MainViewModel.TAB_SETTINGS)
                                                } else {
                                                    viewModel.refreshModelsIfStale(selectedProvider)
                                                    showModelSelectorSheet = true
                                                }
                                            }
                                        },
                                        onOpenSessions = { showSessionsSheet = true },
                                        onNewChat = {
                                            viewModel.createNewChat()
                                            viewModel.selectTab(MainViewModel.TAB_CHAT)
                                        },
                                        onOpenTerminal = { viewModel.selectTab(MainViewModel.TAB_CONSOLE) },
                                        onToggleOverflowMenu = { showOverflowMenu = it },
                                        onOpenBuildApkDialog = { viewModel.openBuildApkDialog() },
                                        onExportApk = {
                                            val compiled = lastCompiledApk
                                            coroutineScope.launch {
                                                if (compiled != null) {
                                                    val outcome = withContext(Dispatchers.IO) {
                                                        ProjectExportHelper.exportApkFileToDownloads(
                                                            context = context,
                                                            sourceFile = compiled.apkFile,
                                                            targetFileName = compiled.fileName,
                                                            onProgress = { viewModel.updateApkExportProgress(it) }
                                                        )
                                                    }
                                                    if (outcome.success) {
                                                        viewModel.markCompiledApkExported(outcome.savedPathDisplay.ifBlank { outcome.fileName })
                                                        snackbarHostState.showSnackbar(outcome.message)
                                                    } else if (outcome.needsSaveAsPicker) {
                                                        viewModel.clearApkExportProgress()
                                                        pendingApkDownloadBytes = null
                                                        pendingApkDownloadFile = compiled.apkFile
                                                        pendingApkDownloadName = compiled.fileName
                                                        pendingApkDownloadCallback = null
                                                        saveApkLauncher.launch(compiled.fileName)
                                                    } else {
                                                        snackbarHostState.showSnackbar(outcome.message)
                                                    }
                                                } else {
                                                    val installed = withContext(Dispatchers.IO) {
                                                        ProjectExportHelper.getInstalledAppApkInfo(context)
                                                    }
                                                    if (installed == null) {
                                                        snackbarHostState.showSnackbar("Unable to locate compiled APK on device.")
                                                    } else {
                                                        val (apkFile, exportName, _) = installed
                                                        val outcome = withContext(Dispatchers.IO) {
                                                            ProjectExportHelper.exportApkFileToDownloads(
                                                                context = context,
                                                                sourceFile = apkFile,
                                                                targetFileName = exportName,
                                                                onProgress = { viewModel.updateApkExportProgress(it) }
                                                            )
                                                        }
                                                        if (outcome.success) {
                                                            snackbarHostState.showSnackbar(outcome.message)
                                                        } else if (outcome.needsSaveAsPicker) {
                                                            viewModel.clearApkExportProgress()
                                                            pendingApkDownloadBytes = null
                                                            pendingApkDownloadFile = apkFile
                                                            pendingApkDownloadName = exportName
                                                            pendingApkDownloadCallback = null
                                                            saveApkLauncher.launch(exportName)
                                                        } else {
                                                            snackbarHostState.showSnackbar(outcome.message)
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                        onLoadSampleNotepad = { viewModel.loadSampleNotepadProject(openBuildDialog = false) },
                                        onOpenWorkspaceExportSheet = { viewModel.openWorkspaceExportSheet() },
                                        onOpenProjectImportSheet = { viewModel.openProjectImportSheet() },
                                        onOpenComposeGenerator = { viewModel.selectTab(MainViewModel.TAB_COMPOSE_GEN) },
                                        showSplitPreviewToggle = adaptiveSpec.useNavigationRail,
                                        isSplitPreviewEnabled = splitPreviewEnabled,
                                        onToggleSplitPreview = { viewModel.toggleSplitPreview() }
                                    )
                                },
                                bottomBar = {
                                    val hideBottomBarForTerminalIme =
                                        isImeVisible && selectedTab == MainViewModel.TAB_CONSOLE
                                    if (!adaptiveSpec.useNavigationRail && !hideBottomBarForTerminalIme) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shadowElevation = if (isLightMode) 6.dp else 0.dp,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .navigationBarsPadding()
                                            ) {
                                                HorizontalDivider(
                                                    thickness = 1.dp,
                                                    color = MaterialTheme.colorScheme.outline.copy(alpha = if (isLightMode) 0.7f else 1f)
                                                )
                                                BoxWithConstraints(
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    val isCompactBar = maxWidth < 360.dp
                                                    val tabIconSize = if (isCompactBar) 18.dp else 20.dp
                                                    val tabFontSize = if (isCompactBar) 10.sp else 11.sp
                                                    val barPadH = if (isCompactBar) 2.dp else 6.dp

                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 64.dp)
                                                            .padding(horizontal = barPadH, vertical = 2.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(if (isCompactBar) 2.dp else 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        NAV_TABS.forEach { tab ->
                                                            val isSelected = selectedTab == tab.index ||
                                                                (tab.index == MainViewModel.TAB_HUB && isHubSubRoute)
                                                            val pillColor = if (isSelected) {
                                                                if (isLightMode) {
                                                                    accentPalette.softBox.copy(alpha = 0.78f)
                                                                } else {
                                                                    accentPalette.primary.copy(alpha = 0.16f)
                                                                }
                                                            } else {
                                                                Color.Transparent
                                                            }
                                                            val contentColor = if (isSelected) {
                                                                accentPalette.primary
                                                            } else {
                                                                MaterialTheme.colorScheme.onSurfaceVariant
                                                            }
                                                            val showHubAlertBadge =
                                                                tab.index == MainViewModel.TAB_HUB && consoleBadgeErrors > 0

                                                            Column(
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .heightIn(min = 58.dp)
                                                                    .padding(vertical = 3.dp, horizontal = 1.dp)
                                                                    .clip(RoundedCornerShape(14.dp))
                                                                    .background(pillColor)
                                                                    .clickable {
                                                                        if (selectedTab != tab.index) {
                                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                            viewModel.selectTab(tab.index)
                                                                        }
                                                                    }
                                                                    .padding(vertical = 6.dp, horizontal = 4.dp)
                                                                    .testTag(tab.testTag),
                                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                                verticalArrangement = Arrangement.Center
                                                            ) {
                                                                BadgedBox(
                                                                    badge = {
                                                                        if (showHubAlertBadge) {
                                                                            Badge(
                                                                                containerColor = MaterialTheme.colorScheme.error,
                                                                                contentColor = MaterialTheme.colorScheme.onError
                                                                            ) {
                                                                                Text("${consoleBadgeErrors.coerceAtMost(99)}", fontSize = 9.sp)
                                                                            }
                                                                        }
                                                                    }
                                                                ) {
                                                                    Icon(
                                                                        imageVector = tab.icon,
                                                                        contentDescription = tab.label,
                                                                        tint = if (showHubAlertBadge && !isSelected) MaterialTheme.colorScheme.error else contentColor,
                                                                        modifier = Modifier.size(tabIconSize)
                                                                    )
                                                                }
                                                                Spacer(modifier = Modifier.height(2.dp))
                                                                Text(
                                                                    text = tab.label,
                                                                    color = contentColor,
                                                                    fontSize = tabFontSize,
                                                                    letterSpacing = if (isCompactBar) (-0.2).sp else 0.sp,
                                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                                    maxLines = 1,
                                                                    softWrap = false,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                Spacer(modifier = Modifier.height(2.dp))
                                                                Box(
                                                                    modifier = Modifier
                                                                        .size(width = 16.dp, height = 2.5.dp)
                                                                        .clip(CircleShape)
                                                                        .background(
                                                                            if (isSelected) accentPalette.primary else Color.Transparent
                                                                        )
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            ) { innerPadding ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                        .consumeWindowInsets(innerPadding)
                                        .background(MaterialTheme.colorScheme.background)
                                ) {
                                    if (adaptiveSpec.useNavigationRail) {
                                        NavigationRail(
                                            containerColor = MaterialTheme.colorScheme.surface,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            windowInsets = WindowInsets(0, 0, 0, 0),
                                            modifier = Modifier.fillMaxHeight()
                                        ) {
                                            val railColors = NavigationRailItemDefaults.colors(
                                                selectedIconColor = accentPalette.primary,
                                                selectedTextColor = accentPalette.primary,
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                indicatorColor = if (isLightMode) {
                                                    accentPalette.softBox.copy(alpha = 0.75f)
                                                } else {
                                                    accentPalette.primary.copy(alpha = 0.16f)
                                                }
                                            )
                                            Spacer(modifier = Modifier.weight(1f))
                                            NAV_TABS.forEach { tab ->
                                                val showHubAlertBadge =
                                                    tab.index == MainViewModel.TAB_HUB && consoleBadgeErrors > 0
                                                NavigationRailItem(
                                                    selected = selectedTab == tab.index ||
                                                        (tab.index == MainViewModel.TAB_HUB && isHubSubRoute),
                                                    onClick = {
                                                        if (selectedTab != tab.index) {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            viewModel.selectTab(tab.index)
                                                        }
                                                    },
                                                    icon = {
                                                        BadgedBox(
                                                            badge = {
                                                                if (showHubAlertBadge) {
                                                                    Badge(
                                                                        containerColor = MaterialTheme.colorScheme.error,
                                                                        contentColor = MaterialTheme.colorScheme.onError
                                                                    ) {
                                                                        Text("${consoleBadgeErrors.coerceAtMost(99)}", fontSize = 9.sp)
                                                                    }
                                                                }
                                                            }
                                                        ) {
                                                            Icon(tab.icon, contentDescription = tab.label)
                                                        }
                                                    },
                                                    label = { Text(tab.label, maxLines = 1) },
                                                    colors = railColors,
                                                    modifier = Modifier.testTag(tab.testTag)
                                                )
                                            }
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                        VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                    }

                                    ResponsiveLayoutWrapper(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                        contentAlignment = Alignment.TopCenter
                                    ) { paneSpec ->
                                        val isSplitActive = splitPreviewEnabled &&
                                            adaptiveSpec.useNavigationRail &&
                                            (selectedTab == MainViewModel.TAB_CHAT || selectedTab == MainViewModel.TAB_CODE)

                                        if (isSplitActive) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .testTag("split_workbench_container")
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight()
                                                ) {
                                                    if (selectedTab == MainViewModel.TAB_CHAT) {
                                                        ChatScreen(
                                                            viewModel = viewModel,
                                                            onOpenSettings = { viewModel.selectTab(MainViewModel.TAB_SETTINGS) },
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                    } else {
                                                        CodeScreen(
                                                            viewModel = viewModel,
                                                            onOpenTerminal = { viewModel.selectTab(MainViewModel.TAB_CONSOLE) },
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                    }
                                                }
                                                VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight()
                                                        .testTag("split_preview_pane")
                                                ) {
                                                    PreviewScreen(
                                                        viewModel = viewModel,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                            }
                                        } else {
                                            when (selectedTab) {
                                                MainViewModel.TAB_CHAT -> ChatScreen(
                                                    viewModel = viewModel,
                                                    onOpenSettings = { viewModel.selectTab(MainViewModel.TAB_SETTINGS) },
                                                    modifier = Modifier
                                                        .widthIn(max = paneSpec.contentMaxWidthDp.dp)
                                                        .fillMaxSize()
                                                )
                                                MainViewModel.TAB_PREVIEW -> PreviewScreen(
                                                    viewModel = viewModel,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                                MainViewModel.TAB_CODE -> CodeScreen(
                                                    viewModel = viewModel,
                                                    onOpenTerminal = { viewModel.selectTab(MainViewModel.TAB_CONSOLE) },
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            MainViewModel.TAB_HUB -> WorkspaceHubScreen(
                                                viewModel = viewModel,
                                                onOpenTemplates = { viewModel.selectTab(MainViewModel.TAB_TEMPLATES) },
                                                onOpenStudio = { viewModel.selectTab(MainViewModel.TAB_STUDIO) },
                                                onOpenOfflineModels = { viewModel.selectTab(MainViewModel.TAB_OFFLINE_LLM) },
                                                onOpenTerminal = { viewModel.selectTab(MainViewModel.TAB_CONSOLE) },
                                                onOpenBuildDialog = { viewModel.openBuildApkDialog() },
                                                onOpenSettings = { viewModel.selectTab(MainViewModel.TAB_SETTINGS) },
                                                onOpenComposeGenerator = { viewModel.selectTab(MainViewModel.TAB_COMPOSE_GEN) },
                                                modifier = Modifier
                                                    .widthIn(max = paneSpec.contentMaxWidthDp.dp)
                                                    .fillMaxSize()
                                            )
                                            MainViewModel.TAB_COMPOSE_GEN -> ComposeGeneratorScreen(
                                                viewModel = viewModel,
                                                onOpenSettings = { viewModel.selectTab(MainViewModel.TAB_SETTINGS) },
                                                onOpenPreview = { viewModel.selectTab(MainViewModel.TAB_PREVIEW) },
                                                modifier = Modifier
                                                    .widthIn(max = paneSpec.contentMaxWidthDp.dp)
                                                    .fillMaxSize()
                                            )
                                            MainViewModel.TAB_STUDIO -> StudioDesignerScreen(
                                                viewModel = viewModel,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            MainViewModel.TAB_TEMPLATES -> PromptTemplatesScreen(
                                                viewModel = viewModel,
                                                modifier = Modifier
                                                    .widthIn(max = paneSpec.contentMaxWidthDp.dp)
                                                    .fillMaxSize()
                                            )
                                            MainViewModel.TAB_OFFLINE_LLM -> OfflineLlmTabScreen(
                                                viewModel = viewModel,
                                                onUseInChat = { viewModel.useLocalProviderAndOpenChat() },
                                                modifier = Modifier
                                                    .widthIn(max = paneSpec.contentMaxWidthDp.dp)
                                                    .fillMaxSize()
                                            )
                                            MainViewModel.TAB_CONSOLE -> TerminalScreen(
                                                viewModel = viewModel,
                                                isImeVisible = isImeVisible,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            MainViewModel.TAB_SETTINGS -> SettingsScreen(
                                                viewModel = viewModel,
                                                currentSettings = aiSettings,
                                                discoveredModels = discoveredModels,
                                                detectedModels = detectedModels,
                                                refreshingProviders = refreshingProviders,
                                                discoveryErrors = discoveryErrors,
                                                onRefreshModels = { provider, draftSettings ->
                                                    viewModel.refreshModels(
                                                        provider = provider,
                                                        overrideSettings = draftSettings,
                                                        applyBestIfAuto = true
                                                    )
                                                },
                                                onSave = { updated ->
                                                    viewModel.updateSettings(updated)
                                                },
                                                onBack = { viewModel.selectTab(MainViewModel.TAB_CHAT) },
                                                modifier = Modifier
                                                    .widthIn(max = paneSpec.contentMaxWidthDp.dp)
                                                    .fillMaxSize()
                                            )
                                            }
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = apkExportProgress != null && apkBuildState is ApkBuildUiState.Hidden && selectedTab != MainViewModel.TAB_SETTINGS,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .statusBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 68.dp)
                                    .widthIn(max = 520.dp)
                            ) {
                                apkExportProgress?.let { activeProgress ->
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        shadowElevation = 8.dp,
                                        color = MaterialTheme.colorScheme.surface
                                    ) {
                                        ApkExportProgressCard(
                                            progress = activeProgress,
                                            onDismiss = { viewModel.clearApkExportProgress() }
                                        )
                                    }
                                }
                            }

                            FailoverBanner(
                                event = activeFailoverEvent,
                                onDismiss = { viewModel.dismissFailoverBanner() },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .statusBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .widthIn(max = 520.dp)
                            )

                            SplashOverlay(
                                visible = showSplash,
                                onFinished = { showSplash = false }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun createBuildNotificationChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            BUILD_NOTIFICATION_CHANNEL_ID,
            "APK Build Status",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifications when APK compilation finishes or encounters an error"
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.createNotificationChannel(channel)
    }
}

private fun postBuildStatusNotification(
    context: Context,
    message: String,
    isSuccess: Boolean
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val granted = ActivityCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
    }
    val notification = NotificationCompat.Builder(context, BUILD_NOTIFICATION_CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentTitle(if (isSuccess) "APK Build Complete" else "APK Build Failed")
        .setContentText(message)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setAutoCancel(true)
        .build()

    runCatching {
        NotificationManagerCompat.from(context).notify(if (isSuccess) 2001 else 2002, notification)
    }
}
