package com.example.apkgod.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Switch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.apkgod.data.CatalogModelAssessment
import com.example.apkgod.data.DeviceCapabilityProfile
import com.example.apkgod.data.DeviceMemoryProfile
import com.example.apkgod.data.DeviceModelAdvisor
import com.example.apkgod.data.DeviceModelFit
import com.example.apkgod.data.DownloadProgress
import com.example.apkgod.data.LocalAccelBackend
import com.example.apkgod.data.LocalGgufModelSpec
import com.example.apkgod.data.LocalInferenceTelemetry
import com.example.apkgod.data.LocalLlamaManager
import com.example.apkgod.data.LocalModelCatalog
import com.example.apkgod.data.LocalModelCategory
import com.example.apkgod.data.LocalModelFormat
import com.example.apkgod.data.LocalModelInfo
import com.example.apkgod.data.LocalAiConstants
import com.example.apkgod.data.LocalRuntimeConfig
import com.example.apkgod.data.LocalStorageStatus
import com.example.apkgod.data.MemoryStatus
import com.example.apkgod.data.VerifiedModelLink
import com.example.apkgod.data.FineTuneConfig
import com.example.apkgod.data.FineTuneDatasetItem
import com.example.apkgod.data.FineTuneEngine
import com.example.apkgod.data.FineTuneProgress
import com.example.apkgod.ui.theme.LocalAppAccentPalette
import com.example.apkgod.viewmodel.MainViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

private enum class OfflineTabSection(val label: String) {
    LIBRARY("Library"),
    CATALOG("Catalog"),
    RUNTIME("Runtime"),
    FINETUNE("Fine-Tune")
}

@Composable
fun OfflineLlmTabScreen(
    viewModel: MainViewModel,
    onUseInChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accentPalette = LocalAppAccentPalette.current
    val isLightMode = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val cardShadow = if (isLightMode) 4.dp else 0.dp
    val cardBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))

    val localModels by viewModel.localModels.collectAsStateWithLifecycle()
    val isModelLoaded by viewModel.isLocalModelLoaded.collectAsStateWithLifecycle()
    val loadedModelName by viewModel.loadedLocalModelName.collectAsStateWithLifecycle()
    val loadedModelPath by viewModel.loadedLocalModelPath.collectAsStateWithLifecycle()
    val loadedModelFormat by viewModel.loadedLocalModelFormat.collectAsStateWithLifecycle()
    val loadedBackendLabel by viewModel.loadedLocalBackendLabel.collectAsStateWithLifecycle()
    val isLoadingModel by viewModel.isLoadingLocalModel.collectAsStateWithLifecycle()
    val downloadState by viewModel.localModelDownloadState.collectAsStateWithLifecycle()
    val memoryStatus by viewModel.memoryStatus.collectAsStateWithLifecycle()
    val storageStatus by viewModel.localStorageStatus.collectAsStateWithLifecycle()
    val lastTokensPerSec by viewModel.localTokensPerSec.collectAsStateWithLifecycle()
    val telemetry by viewModel.localInferenceTelemetry.collectAsStateWithLifecycle()
    val deviceProfile by viewModel.localDeviceProfile.collectAsStateWithLifecycle()
    val linkVerificationResult by viewModel.linkVerificationResult.collectAsStateWithLifecycle()
    val isVerifyingModelLink by viewModel.isVerifyingModelLink.collectAsStateWithLifecycle()
    val runtimeConfig by viewModel.localRuntimeConfig.collectAsStateWithLifecycle()
    val lastError by viewModel.lastLocalError.collectAsStateWithLifecycle()

    var activeSection by rememberSaveable { mutableStateOf(OfflineTabSection.LIBRARY) }
    var catalogCategory by rememberSaveable { mutableStateOf(LocalModelCategory.ALL) }
    var catalogFormatFilter by rememberSaveable { mutableStateOf<LocalModelFormat?>(null) }
    var onlyCompatibleModels by rememberSaveable { mutableStateOf(true) }
    var pendingDeleteModel by remember { mutableStateOf<LocalModelInfo?>(null) }
    var showUrlDownloadDialog by remember { mutableStateOf(false) }

    // Sandbox benchmark state
    var testPrompt by rememberSaveable { mutableStateOf("Write a concise Kotlin function that reverses a string.") }
    var testOutput by remember { mutableStateOf("") }
    var testError by remember { mutableStateOf<String?>(null) }
    var isRunningTest by remember { mutableStateOf(false) }
    var testJob by remember { mutableStateOf<Job?>(null) }

    val ggufPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importLocalModel(uri)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val ensureNotificationPermissionIfNeeded = remember(context) {
        {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshLocalModels()
        viewModel.refreshMemoryStatus()
        viewModel.refreshLocalStorageStatus()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("offline_llm_tab_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Hero Runtime & Device Telemetry Card
        OfflineHeroStatusCard(
            isModelLoaded = isModelLoaded,
            loadedModelName = loadedModelName,
            loadedModelFormat = loadedModelFormat,
            loadedBackendLabel = loadedBackendLabel,
            isLoadingModel = isLoadingModel,
            memoryStatus = memoryStatus,
            storageStatus = storageStatus,
            lastTokensPerSec = lastTokensPerSec,
            telemetry = telemetry,
            lastError = lastError,
            hasStoredModels = localModels.isNotEmpty(),
            onLoadOrUnload = {
                if (isModelLoaded) {
                    viewModel.unloadLocalModel()
                } else {
                    viewModel.loadSelectedOrFirstLocalModel()
                }
            },
            onRefreshStats = {
                viewModel.refreshLocalModels()
                viewModel.refreshMemoryStatus()
                viewModel.refreshLocalStorageStatus()
            },
            onUseInChat = onUseInChat,
            cardShadow = cardShadow,
            cardBorder = cardBorder
        )

        if (DeviceMemoryProfile.isLowRamDevice || memoryStatus?.thresholdWarning == true) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("offline_llm_low_ram_guardrail")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val freeLabel = memoryStatus?.availMemGb?.let { " ($it GB free)" }.orEmpty()
                        Text(
                            text = "Low-RAM Guardrail Active$freeLabel",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = "Stick to small Q4 quantized models (under 1.5 GB) and close Preview tabs before loading to prevent Android from killing the app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        LiveInferenceTelemetryPanel(
            telemetry = telemetry,
            memoryStatus = memoryStatus,
            cardShadow = cardShadow,
            cardBorder = cardBorder
        )

        // Active Download Progress Banner
        val activeDownload = downloadState
        AnimatedVisibility(visible = activeDownload != null && (activeDownload.isDownloading || activeDownload.error != null)) {
            if (activeDownload != null) {
                DownloadProgressBanner(
                    progress = activeDownload,
                    onCancel = { viewModel.cancelModelDownload() },
                    onDismissError = { LocalLlamaManager.cancelDownload() },
                    cardBorder = cardBorder
                )
            }
        }

        // 2. Section Switcher Pills
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("offline_llm_section_switcher")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OfflineTabSection.entries.forEach { section ->
                    val selected = activeSection == section
                    Surface(
                        onClick = { activeSection = section },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) accentPalette.primary else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("offline_section_${section.name.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                            Text(
                                text = section.label,
                                fontSize = 12.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) accentPalette.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 3. Active Section Body
        when (activeSection) {
            OfflineTabSection.LIBRARY -> {
                // Action strip: Import .gguf / Download by URL
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { ggufPickerLauncher.launch(arrayOf("*/*")) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("offline_import_gguf_btn")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import Model", fontSize = 12.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { showUrlDownloadDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("offline_url_download_btn")
                    ) {
                        Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("From URL", fontSize = 12.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (localModels.isEmpty()) {
                    EmptyLibraryCard(
                        onOpenCatalog = { activeSection = OfflineTabSection.CATALOG },
                        onImportFile = { ggufPickerLauncher.launch(arrayOf("*/*")) },
                        cardShadow = cardShadow,
                        cardBorder = cardBorder
                    )
                } else {
                    localModels.forEach { info ->
                        StoredModelCard(
                            model = info,
                            isLoading = isLoadingModel,
                            onLoad = { viewModel.loadLocalModel(info.file.absolutePath) },
                            onUnload = { viewModel.unloadLocalModel() },
                            onUseInChat = {
                                if (!info.isLoaded) {
                                    viewModel.loadLocalModel(info.file.absolutePath)
                                }
                                onUseInChat()
                            },
                            onDelete = { pendingDeleteModel = info },
                            cardShadow = cardShadow,
                            cardBorder = cardBorder
                        )
                    }
                }
            }

            OfflineTabSection.CATALOG -> {
                val effectiveProfile = remember(deviceProfile, memoryStatus, storageStatus) {
                    deviceProfile ?: DeviceCapabilityProfile(
                        deviceLabel = android.os.Build.MODEL ?: "Android Device",
                        primaryAbi = android.os.Build.SUPPORTED_ABIS?.firstOrNull() ?: "arm64-v8a",
                        supports64Bit = true,
                        cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
                        totalRamGb = (memoryStatus?.totalMemBytes ?: 0L).toDouble() / (1024.0 * 1024.0 * 1024.0),
                        availRamGb = memoryStatus?.availMemGb ?: 0.0,
                        freeStorageBytes = storageStatus?.freeDeviceBytes ?: 0L,
                        hasOpenClGpu = false,
                        tier = DeviceModelAdvisor.classifyTier(
                            (memoryStatus?.totalMemBytes ?: 0L).toDouble() / (1024.0 * 1024.0 * 1024.0)
                        )
                    )
                }
                val baseCategorySpecs = remember(catalogCategory, catalogFormatFilter) {
                    LocalModelCatalog.filter(catalogCategory, catalogFormatFilter)
                }
                val compatibleAssessments = remember(baseCategorySpecs, effectiveProfile) {
                    DeviceModelAdvisor.filterAndRankForDevice(
                        specs = baseCategorySpecs,
                        profile = effectiveProfile,
                        onlyDeviceCompatible = true
                    )
                }
                val displayedAssessments = remember(baseCategorySpecs, effectiveProfile, onlyCompatibleModels) {
                    DeviceModelAdvisor.filterAndRankForDevice(
                        specs = baseCategorySpecs,
                        profile = effectiveProfile,
                        onlyDeviceCompatible = onlyCompatibleModels
                    )
                }

                DeviceCompatibilityBanner(
                    profile = effectiveProfile,
                    onlyCompatibleModels = onlyCompatibleModels,
                    compatibleCount = compatibleAssessments.size,
                    totalCount = baseCategorySpecs.size,
                    onToggleDeviceFilter = { onlyCompatibleModels = !onlyCompatibleModels },
                    onOpenDirectLink = {
                        viewModel.clearLinkVerification()
                        showUrlDownloadDialog = true
                    },
                    cardShadow = cardShadow,
                    cardBorder = cardBorder
                )

                // Format switcher chips (All / LiteRT-LM / GGUF)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val formatOptions: List<Pair<LocalModelFormat?, String>> = listOf(
                        null to "All Formats",
                        LocalModelFormat.LITERTLM to "LiteRT-LM (.litertlm)",
                        LocalModelFormat.GGUF to "GGUF (.gguf)"
                    )
                    formatOptions.forEach { (fmt, label) ->
                        FilterChip(
                            selected = catalogFormatFilter == fmt,
                            onClick = { catalogFormatFilter = fmt },
                            label = {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF10B981).copy(alpha = 0.2f),
                                selectedLabelColor = Color(0xFF10B981)
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("offline_format_filter_${fmt?.name?.lowercase() ?: "all"}")
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LocalModelCategory.entries.forEach { category ->
                        FilterChip(
                            selected = catalogCategory == category,
                            onClick = { catalogCategory = category },
                            label = {
                                Text(
                                    text = category.label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accentPalette.primary.copy(alpha = 0.2f),
                                selectedLabelColor = accentPalette.primary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("offline_catalog_filter_${category.name.lowercase()}")
                        )
                    }
                }

                if (displayedAssessments.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = cardBorder,
                        shadowElevation = cardShadow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offline_catalog_empty_filter")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "No matching models for this filter",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Try showing all models regardless of device RAM/storage limits, or paste a direct .litertlm / .gguf download link.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        catalogCategory = LocalModelCategory.ALL
                                        catalogFormatFilter = null
                                        onlyCompatibleModels = false
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("Show All Models", fontSize = 12.sp, maxLines = 1, softWrap = false)
                                }
                                Button(
                                    onClick = {
                                        viewModel.clearLinkVerification()
                                        showUrlDownloadDialog = true
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accentPalette.primary,
                                        contentColor = accentPalette.onPrimary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("Direct Link", fontSize = 12.sp, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                } else {
                    displayedAssessments.forEach { assessment ->
                        val spec = assessment.spec
                        val storedFile = localModels.firstOrNull { it.name.equals(spec.fileName, ignoreCase = true) }
                        val isDownloadingThis = downloadState?.isDownloading == true &&
                            (downloadState?.activeModelId == spec.id || downloadState?.activeFileName == spec.fileName)
                        val partialBytes = remember(spec.fileName, downloadState?.isDownloading) {
                            LocalLlamaManager.getPartialDownloadBytes(context, spec.fileName)
                        }

                        CatalogModelCard(
                            spec = spec,
                            assessment = assessment,
                            storedModel = storedFile,
                            isDownloading = isDownloadingThis,
                            anyDownloadActive = downloadState?.isDownloading == true,
                            downloadProgress = if (isDownloadingThis) downloadState else null,
                            partialBytes = partialBytes,
                            onDownload = {
                                ensureNotificationPermissionIfNeeded()
                                viewModel.downloadCatalogModel(spec)
                            },
                            onCancelDownload = { viewModel.cancelModelDownload() },
                            onLoad = {
                                if (spec.format == LocalModelFormat.LITERTLM &&
                                    assessment.preferredBackend == LocalAccelBackend.GPU &&
                                    runtimeConfig.backend != LocalAccelBackend.GPU
                                ) {
                                    viewModel.updateLocalRuntimeConfig(runtimeConfig.copy(backend = LocalAccelBackend.GPU))
                                }
                                storedFile?.let { viewModel.loadLocalModel(it.file.absolutePath) }
                            },
                            onUnload = { viewModel.unloadLocalModel() },
                            cardShadow = cardShadow,
                            cardBorder = cardBorder
                        )
                    }
                }
            }

            OfflineTabSection.RUNTIME -> {
                RuntimeConfigCard(
                    config = runtimeConfig,
                    isModelLoaded = isModelLoaded,
                    loadedModelPath = loadedModelPath,
                    loadedModelFormat = loadedModelFormat,
                    onUpdateConfig = { updated -> viewModel.updateLocalRuntimeConfig(updated) },
                    onApplyAndReload = {
                        val targetPath = loadedModelPath ?: localModels.firstOrNull()?.file?.absolutePath
                        if (!targetPath.isNullOrBlank()) {
                            viewModel.loadLocalModel(targetPath)
                        } else {
                            viewModel.showToast("Download or import a .gguf or .litertlm model first")
                        }
                    },
                    cardShadow = cardShadow,
                    cardBorder = cardBorder
                )

                LocalPromptSandboxCard(
                    prompt = testPrompt,
                    onPromptChange = { testPrompt = it },
                    output = testOutput,
                    error = testError,
                    isRunning = isRunningTest,
                    tokensPerSec = lastTokensPerSec,
                    telemetry = telemetry,
                    isModelLoaded = isModelLoaded,
                    hasStoredModels = localModels.isNotEmpty(),
                    onRunTest = {
                        val targetPath = loadedModelPath ?: localModels.firstOrNull()?.file?.absolutePath
                        if (targetPath.isNullOrBlank()) {
                            testError = "Download or import a .gguf or .litertlm model from Library or Catalog first."
                            return@LocalPromptSandboxCard
                        }
                        testJob?.cancel()
                        testOutput = ""
                        testError = null
                        isRunningTest = true
                        testJob = scope.launch {
                            try {
                                val buffer = StringBuilder()
                                LocalLlamaManager.runInference(
                                    prompt = testPrompt.trim(),
                                    modelPathOverride = targetPath,
                                    maxTokens = 384,
                                    temperature = runtimeConfig.temperature,
                                    topP = runtimeConfig.topP,
                                    topK = runtimeConfig.topK,
                                    backend = runtimeConfig.backend,
                                    cacheDirPath = context.cacheDir.path,
                                    onToken = { tok ->
                                        val latest = synchronized(buffer) {
                                            buffer.append(tok)
                                            buffer.toString()
                                        }
                                        scope.launch {
                                            testOutput = latest
                                        }
                                    }
                                )
                                viewModel.refreshLocalModels()
                            } catch (e: CancellationException) {
                                testError = "Stopped."
                            } catch (e: Exception) {
                                testError = e.localizedMessage ?: "On-device inference failed."
                            } finally {
                                isRunningTest = false
                                testJob = null
                            }
                        }
                    },
                    onStopTest = {
                        testJob?.cancel()
                        LocalLlamaManager.stopInference()
                        isRunningTest = false
                    },
                    cardShadow = cardShadow,
                    cardBorder = cardBorder
                )
            }

            OfflineTabSection.FINETUNE -> {
                val fineTuneDataset by viewModel.fineTuneDataset.collectAsStateWithLifecycle()
                val fineTuneProgress by viewModel.fineTuneProgress.collectAsStateWithLifecycle()
                val savedAdapters by viewModel.savedAdapters.collectAsStateWithLifecycle()
                val activeAdapterPath by viewModel.activeAdapterPath.collectAsStateWithLifecycle()

                FineTuneStudioCard(
                    localModels = localModels,
                    loadedModelPath = loadedModelPath,
                    dataset = fineTuneDataset,
                    progress = fineTuneProgress,
                    savedAdapters = savedAdapters,
                    activeAdapterPath = activeAdapterPath,
                    onAddDatasetItem = { p, r -> viewModel.addDatasetItem(p, r) },
                    onRemoveDatasetItem = { id -> viewModel.removeDatasetItem(id) },
                    onResetDataset = { viewModel.resetDataset() },
                    onShowMessage = { msg -> viewModel.showToast(msg) },
                    onRefreshAdapters = { viewModel.refreshSavedAdapters() },
                    onLoadAdapter = { adapter -> viewModel.loadAdapter(adapter) },
                    onClearActiveAdapter = { viewModel.clearActiveAdapter() },
                    onDeleteAdapter = { adapter -> viewModel.deleteAdapter(adapter) },
                    cardShadow = cardShadow,
                    cardBorder = cardBorder
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    pendingDeleteModel?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteModel = null },
            title = { Text("Delete Local Model?") },
            text = {
                Text("Remove ${target.name} (${target.formattedSize}) from device storage? You can download it again anytime.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteModel = null
                        viewModel.deleteLocalModel(target.file)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("offline_confirm_delete_btn")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteModel = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showUrlDownloadDialog) {
        UrlDownloadDialog(
            verificationResult = linkVerificationResult,
            isVerifying = isVerifyingModelLink,
            onVerifyUrl = { url, fileName -> viewModel.verifyDirectModelUrl(url, fileName) },
            onDismiss = {
                viewModel.clearLinkVerification()
                showUrlDownloadDialog = false
            },
            onStartDownload = { url, fileName ->
                viewModel.clearLinkVerification()
                showUrlDownloadDialog = false
                ensureNotificationPermissionIfNeeded()
                viewModel.downloadCustomGgufUrl(url, fileName)
                activeSection = OfflineTabSection.CATALOG
            }
        )
    }
}

@Composable
private fun OfflineHeroStatusCard(
    isModelLoaded: Boolean,
    loadedModelName: String?,
    loadedModelFormat: LocalModelFormat?,
    loadedBackendLabel: String?,
    isLoadingModel: Boolean,
    memoryStatus: MemoryStatus?,
    storageStatus: LocalStorageStatus?,
    lastTokensPerSec: Float?,
    telemetry: LocalInferenceTelemetry,
    lastError: String?,
    hasStoredModels: Boolean,
    onLoadOrUnload: () -> Unit,
    onRefreshStats: () -> Unit,
    onUseInChat: () -> Unit,
    cardShadow: Dp,
    cardBorder: BorderStroke
) {
    val accentPalette = LocalAppAccentPalette.current
    val statusColor = when {
        telemetry.isInferring -> Color(0xFF10B981)
        isLoadingModel || telemetry.isLoading -> Color(0xFFF59E0B)
        isModelLoaded -> Color(0xFF10B981)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusLabel = when {
        telemetry.isInferring -> "INFERRING"
        isLoadingModel || telemetry.isLoading -> "LOADING"
        isModelLoaded -> "LOADED"
        else -> "IDLE"
    }
    val runtimeTitle = when {
        isModelLoaded && loadedModelFormat == LocalModelFormat.LITERTLM ->
            loadedBackendLabel ?: "LiteRT-LM Runtime"
        isModelLoaded && loadedModelFormat == LocalModelFormat.GGUF ->
            loadedBackendLabel ?: "llama-android Runtime"
        else -> "On-Device AI (GGUF + LiteRT-LM)"
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder,
        shadowElevation = cardShadow,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offline_hero_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(statusColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Memory,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = runtimeTitle,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = loadedModelName ?: "No .gguf or .litertlm model loaded",
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = statusLabel,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                IconButton(
                    onClick = onRefreshStats,
                    modifier = Modifier.testTag("offline_refresh_stats_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh device stats",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Telemetry row: RAM, Storage, Speed
            val totalRamGb = if (telemetry.deviceTotalRamGb > 0.1) {
                telemetry.deviceTotalRamGb
            } else {
                (memoryStatus?.totalMemBytes ?: 0L).toDouble() / (1024.0 * 1024.0 * 1024.0)
            }
            val availRamGb = if (telemetry.deviceTotalRamGb > 0.1) {
                telemetry.deviceAvailRamGb
            } else {
                memoryStatus?.availMemGb ?: 0.0
            }
            val liveSpeed = when {
                telemetry.isInferring && telemetry.instantTokensPerSec > 0f -> telemetry.instantTokensPerSec
                telemetry.averageTokensPerSec > 0f -> telemetry.averageTokensPerSec
                else -> lastTokensPerSec
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OfflineStatPill(
                    label = "FREE RAM",
                    value = if (totalRamGb > 0.1) String.format(Locale.US, "%.1f/%.0fG", availRamGb, totalRamGb) else "--",
                    valueColor = if (memoryStatus?.isLowMemory == true || memoryStatus?.thresholdWarning == true) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                OfflineStatPill(
                    label = "MODELS",
                    value = LocalModelCatalog.formatBytes(storageStatus?.modelsTotalBytes ?: 0L),
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                OfflineStatPill(
                    label = if (telemetry.isInferring) "LIVE SPD" else "SPEED",
                    value = liveSpeed?.takeIf { it > 0f }?.let { String.format(Locale.US, "%.1f t/s", it) } ?: "--",
                    valueColor = if (telemetry.isInferring) Color(0xFF10B981) else accentPalette.primary,
                    modifier = Modifier.weight(1f)
                )
            }

            if (memoryStatus?.isLowMemory == true || memoryStatus?.thresholdWarning == true) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF59E0B).copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Low free RAM (${availRamGb} GB). Prefer 0.5B–1.5B Q4_K_M models.",
                            fontSize = 11.sp,
                            color = Color(0xFFF59E0B),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (!lastError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = lastError,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onLoadOrUnload,
                    enabled = !isLoadingModel && (isModelLoaded || hasStoredModels),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isModelLoaded) MaterialTheme.colorScheme.error else accentPalette.primary,
                        contentColor = if (isModelLoaded) MaterialTheme.colorScheme.onError else accentPalette.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("offline_hero_load_toggle_btn")
                ) {
                    if (isLoadingModel) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Loading...", fontSize = 12.5.sp, maxLines = 1, softWrap = false)
                    } else {
                        Icon(
                            imageVector = if (isModelLoaded) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isModelLoaded) "Unload RAM" else "Load Model",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = onUseInChat,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("offline_use_in_chat_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Use in Chat",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflineStatPill(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(
                text = label,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = value,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = valueColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LiveInferenceTelemetryPanel(
    telemetry: LocalInferenceTelemetry,
    memoryStatus: MemoryStatus?,
    cardShadow: Dp,
    cardBorder: BorderStroke
) {
    val accentPalette = LocalAppAccentPalette.current
    val pressureRatio = if (telemetry.deviceTotalRamGb > 0.1) {
        telemetry.memoryPressureRatio
    } else {
        val total = memoryStatus?.totalMemBytes ?: 0L
        val avail = memoryStatus?.availMemBytes ?: 0L
        if (total > 0L) ((total - avail.coerceIn(0L, total)).toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
    }
    val pressureColor = when {
        pressureRatio >= 0.85f -> MaterialTheme.colorScheme.error
        pressureRatio >= 0.70f -> Color(0xFFF59E0B)
        else -> Color(0xFF10B981)
    }
    val stateColor = when {
        telemetry.isInferring -> Color(0xFF10B981)
        telemetry.isLoading -> Color(0xFFF59E0B)
        telemetry.tokensGenerated > 0 -> accentPalette.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val stateBadge = when {
        telemetry.isInferring -> "STREAMING"
        telemetry.isLoading -> "LOADING"
        telemetry.tokensGenerated > 0 -> "LAST RUN"
        else -> "STANDBY"
    }
    val liveRate = when {
        telemetry.isInferring && telemetry.instantTokensPerSec > 0f -> telemetry.instantTokensPerSec
        telemetry.averageTokensPerSec > 0f -> telemetry.averageTokensPerSec
        else -> 0f
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = if (telemetry.isInferring) {
            BorderStroke(1.2.dp, Color(0xFF10B981).copy(alpha = 0.6f))
        } else {
            cardBorder
        },
        shadowElevation = cardShadow,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offline_live_telemetry_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = null,
                        tint = stateColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Real-Time Inference & Memory Monitor",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = stateColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = stateBadge,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = stateColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Throughput metrics row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OfflineStatPill(
                    label = "LIVE TOK/S",
                    value = if (liveRate > 0f) String.format(Locale.US, "%.1f t/s", liveRate) else "--",
                    valueColor = if (telemetry.isInferring) Color(0xFF10B981) else accentPalette.primary,
                    modifier = Modifier.weight(1f)
                )
                OfflineStatPill(
                    label = "AVG / PEAK",
                    value = if (telemetry.peakTokensPerSec > 0f || telemetry.averageTokensPerSec > 0f) {
                        String.format(Locale.US, "%.1f / %.1f", telemetry.averageTokensPerSec, telemetry.peakTokensPerSec)
                    } else {
                        "--"
                    },
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                OfflineStatPill(
                    label = "TOKENS · TIME",
                    value = if (telemetry.tokensGenerated > 0 || telemetry.elapsedMs > 0L) {
                        String.format(Locale.US, "%d · %.1fs", telemetry.tokensGenerated, telemetry.elapsedMs / 1000f)
                    } else {
                        "0 · 0.0s"
                    },
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }

            // Memory footprint breakdown row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OfflineStatPill(
                    label = "PROCESS PSS",
                    value = if (telemetry.processPssMb > 0) "${telemetry.processPssMb} MB" else "--",
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                OfflineStatPill(
                    label = "NATIVE C++",
                    value = if (telemetry.nativeHeapAllocatedMb > 0) "${telemetry.nativeHeapAllocatedMb} MB" else "--",
                    valueColor = Color(0xFF0EA5E9),
                    modifier = Modifier.weight(1f)
                )
                OfflineStatPill(
                    label = "PEAK / DELTA",
                    value = if (telemetry.peakProcessPssMb > 0) {
                        "${telemetry.peakProcessPssMb} (+${telemetry.inferenceDeltaMb})M"
                    } else {
                        "--"
                    },
                    valueColor = if (telemetry.inferenceDeltaMb > 512) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }

            // Device RAM usage pressure gauge
            val availRamGb = if (telemetry.deviceTotalRamGb > 0.1) telemetry.deviceAvailRamGb else (memoryStatus?.availMemGb ?: 0.0)
            val totalRamGb = if (telemetry.deviceTotalRamGb > 0.1) {
                telemetry.deviceTotalRamGb
            } else {
                (memoryStatus?.totalMemBytes ?: 0L).toDouble() / (1024.0 * 1024.0 * 1024.0)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = buildString {
                            append("Device RAM Pressure (${(pressureRatio * 100f).roundToInt()}%)")
                            telemetry.timeToFirstTokenMs?.let { append(" · TTFT ${it}ms") }
                        },
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (totalRamGb > 0.1) {
                        Text(
                            text = String.format(Locale.US, "%.1f / %.1f GB free", availRamGb, totalRamGb),
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            color = pressureColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { pressureRatio },
                    color = pressureColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }
    }
}

@Composable
private fun DownloadProgressBanner(
    progress: DownloadProgress,
    onCancel: () -> Unit,
    onDismissError: () -> Unit,
    cardBorder: BorderStroke
) {
    val accentPalette = LocalAppAccentPalette.current
    val isError = !progress.error.isNullOrBlank() && !progress.isDownloading
    val animatedFraction by animateFloatAsState(
        targetValue = progress.progressFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 220),
        label = "download_banner_progress"
    )
    val percent = (animatedFraction * 100f).roundToInt().coerceIn(0, 100)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isError) MaterialTheme.colorScheme.error.copy(alpha = 0.1f) else accentPalette.primary.copy(alpha = 0.1f),
        border = cardBorder,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offline_download_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isError) Icons.Default.ErrorOutline else Icons.Default.CloudDownload,
                    contentDescription = null,
                    tint = if (isError) MaterialTheme.colorScheme.error else accentPalette.primary,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = progress.activeFileName ?: "Model Download",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!isError) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (progress.isBackgroundServiceActive) {
                                TagBadge(text = "BG Service", tint = Color(0xFF10B981))
                            }
                            if (progress.isResumed) {
                                TagBadge(text = "Resumed", tint = accentPalette.primary)
                            }
                            if (progress.statusLabel.isNotBlank()) {
                                Text(
                                    text = progress.statusLabel,
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (!isError && progress.totalBytes > 0L) {
                    Text(
                        text = "$percent%",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = accentPalette.primary,
                        modifier = Modifier.testTag("offline_download_percent")
                    )
                }
                TextButton(
                    onClick = if (isError) onDismissError else onCancel,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = if (isError) "Dismiss" else "Cancel",
                        fontSize = 12.sp,
                        color = if (isError) MaterialTheme.colorScheme.error else accentPalette.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            if (isError) {
                Text(
                    text = progress.error.orEmpty(),
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                if (progress.totalBytes > 0L) {
                    LinearProgressIndicator(
                        progress = { animatedFraction },
                        color = accentPalette.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .testTag("offline_download_progress_bar")
                    )
                } else {
                    LinearProgressIndicator(
                        color = accentPalette.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .testTag("offline_download_progress_bar")
                    )
                }
                val sizeLabel = if (progress.totalBytes > 0L) {
                    "${LocalModelCatalog.formatBytes(progress.downloadedBytes)} / ${LocalModelCatalog.formatBytes(progress.totalBytes)}"
                } else {
                    LocalModelCatalog.formatBytes(progress.downloadedBytes)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = sizeLabel,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val speedAndEta = listOf(progress.speedText, progress.etaText)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                    if (speedAndEta.isNotBlank()) {
                        Text(
                            text = speedAndEta,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            color = accentPalette.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    onOpenCatalog: () -> Unit,
    onImportFile: () -> Unit,
    cardShadow: Dp,
    cardBorder: BorderStroke
) {
    val accentPalette = LocalAppAccentPalette.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder,
        shadowElevation = cardShadow,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offline_empty_library_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Storage,
                contentDescription = null,
                tint = accentPalette.primary,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = "No Offline Models Stored",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Download a quantized .litertlm (LiteRT-LM) or .gguf (llama-android) model from Catalog, or import one from phone storage.",
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenCatalog,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentPalette.primary,
                        contentColor = accentPalette.onPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Browse Catalog", fontSize = 12.5.sp, maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onImportFile,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Pick File", fontSize = 12.5.sp, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun StoredModelCard(
    model: LocalModelInfo,
    isLoading: Boolean,
    onLoad: () -> Unit,
    onUnload: () -> Unit,
    onUseInChat: () -> Unit,
    onDelete: () -> Unit,
    cardShadow: Dp,
    cardBorder: BorderStroke
) {
    val accentPalette = LocalAppAccentPalette.current
    val valid = model.headerInfo.isValid
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = if (model.isLoaded) BorderStroke(1.5.dp, Color(0xFF10B981)) else cardBorder,
        shadowElevation = cardShadow,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offline_stored_model_${model.name}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (valid) Icons.Default.Verified else Icons.Default.WarningAmber,
                    contentDescription = if (valid) "Valid ${model.format.label}" else "Invalid ${model.format.label} header",
                    tint = if (valid) Color(0xFF10B981) else Color(0xFFF59E0B),
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = model.name,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${model.formattedSize} · ${model.headerInfo.summary}",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val formatTint = if (model.format == LocalModelFormat.LITERTLM) Color(0xFF10B981) else Color(0xFF3B82F6)
                    TagBadge(text = model.format.label, tint = formatTint)
                    TagBadge(text = model.quantization, tint = accentPalette.primary)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (model.isLoaded) {
                    OutlinedButton(
                        onClick = onUnload,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Unload", fontSize = 12.sp, color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = onUseInChat,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981), contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Chat Now", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                } else {
                    Button(
                        onClick = onLoad,
                        enabled = !isLoading && valid,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentPalette.primary,
                            contentColor = accentPalette.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Load", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("offline_delete_model_${model.name}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete ${model.name}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceCompatibilityBanner(
    profile: DeviceCapabilityProfile,
    onlyCompatibleModels: Boolean,
    compatibleCount: Int,
    totalCount: Int,
    onToggleDeviceFilter: () -> Unit,
    onOpenDirectLink: () -> Unit,
    cardShadow: Dp,
    cardBorder: BorderStroke
) {
    val accentPalette = LocalAppAccentPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accentPalette.primary.copy(alpha = 0.4f)),
        shadowElevation = cardShadow,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offline_device_compatibility_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.deviceLabel,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(profile.primaryAbi)
                            if (profile.totalRamGb > 0.1) {
                                append(String.format(Locale.US, " · %.1f GB RAM", profile.totalRamGb))
                            }
                            append(" · ${profile.cpuCores} cores")
                            if (profile.hasOpenClGpu) append(" · OpenCL GPU")
                        },
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TagBadge(text = profile.tier.label, tint = Color(0xFF10B981))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = onlyCompatibleModels,
                    onClick = onToggleDeviceFilter,
                    label = {
                        Text(
                            text = if (onlyCompatibleModels) {
                                "For This Device ($compatibleCount/$totalCount)"
                            } else {
                                "Showing All ($totalCount)"
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFF10B981).copy(alpha = 0.2f),
                        selectedLabelColor = Color(0xFF10B981)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("offline_device_filter_chip")
                )

                OutlinedButton(
                    onClick = onOpenDirectLink,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("offline_catalog_direct_link_btn")
                ) {
                    Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Direct Link", fontSize = 12.sp, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun CatalogModelCard(
    spec: LocalGgufModelSpec,
    assessment: CatalogModelAssessment,
    storedModel: LocalModelInfo?,
    isDownloading: Boolean,
    anyDownloadActive: Boolean,
    downloadProgress: DownloadProgress?,
    partialBytes: Long,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onLoad: () -> Unit,
    onUnload: () -> Unit,
    cardShadow: Dp,
    cardBorder: BorderStroke
) {
    val accentPalette = LocalAppAccentPalette.current
    val fitTint = when (assessment.fit) {
        DeviceModelFit.OPTIMAL -> Color(0xFF10B981)
        DeviceModelFit.COMPATIBLE -> Color(0xFF0EA5E9)
        DeviceModelFit.HEAVY -> Color(0xFFF59E0B)
        DeviceModelFit.UNSUPPORTED -> MaterialTheme.colorScheme.error
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = if (assessment.fit == DeviceModelFit.OPTIMAL || spec.isRecommended) {
            BorderStroke(1.2.dp, fitTint.copy(alpha = 0.55f))
        } else {
            cardBorder
        },
        shadowElevation = cardShadow,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offline_catalog_card_${spec.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = spec.displayName,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = spec.repoId,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TagBadge(text = assessment.fit.badge, tint = fitTint)
            }

            Text(
                text = assessment.reason,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = fitTint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = spec.description,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val formatTint = if (spec.format == LocalModelFormat.LITERTLM) Color(0xFF10B981) else Color(0xFF3B82F6)
                TagBadge(text = spec.format.label, tint = formatTint)
                TagBadge(text = spec.parameterLabel, tint = MaterialTheme.colorScheme.onSurface)
                TagBadge(text = spec.quantization, tint = accentPalette.primary)
                TagBadge(text = spec.estimatedSizeLabel, tint = MaterialTheme.colorScheme.onSurface)
                if (spec.supportedBackends.contains(LocalAccelBackend.GPU)) {
                    TagBadge(
                        text = if (assessment.preferredBackend == LocalAccelBackend.GPU) "GPU Ready" else "CPU/GPU",
                        tint = Color(0xFF8B5CF6)
                    )
                }
                TagBadge(
                    text = "${spec.minRamGb}GB+ RAM",
                    tint = if (assessment.fit == DeviceModelFit.HEAVY || assessment.fit == DeviceModelFit.UNSUPPORTED) Color(0xFFF59E0B) else Color(0xFF10B981)
                )
            }

            if (isDownloading && downloadProgress != null) {
                val animatedCardFraction by animateFloatAsState(
                    targetValue = downloadProgress.progressFraction.coerceIn(0f, 1f),
                    animationSpec = tween(durationMillis = 220),
                    label = "catalog_card_download_progress"
                )
                if (downloadProgress.totalBytes > 0L) {
                    LinearProgressIndicator(
                        progress = { animatedCardFraction },
                        color = accentPalette.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .testTag("offline_catalog_progress_${spec.id}")
                    )
                } else {
                    LinearProgressIndicator(
                        color = accentPalette.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .testTag("offline_catalog_progress_${spec.id}")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val bytesInfo = if (downloadProgress.totalBytes > 0L) {
                        "${(animatedCardFraction * 100f).roundToInt()}% · ${LocalModelCatalog.formatBytes(downloadProgress.downloadedBytes)} / ${LocalModelCatalog.formatBytes(downloadProgress.totalBytes)}"
                    } else {
                        LocalModelCatalog.formatBytes(downloadProgress.downloadedBytes)
                    }
                    val speedEtaInfo = listOf(downloadProgress.speedText, downloadProgress.etaText)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                    Text(
                        text = if (speedEtaInfo.isNotBlank()) "$bytesInfo · $speedEtaInfo" else bytesInfo,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = accentPalette.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onCancelDownload,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Cancel", fontSize = 12.sp, color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false)
                    }
                }
            } else {
                when {
                    storedModel?.isLoaded == true -> {
                        OutlinedButton(
                            onClick = onUnload,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Loaded · Tap to Unload", fontSize = 12.5.sp, maxLines = 1, softWrap = false)
                        }
                    }
                    storedModel != null -> {
                        Button(
                            onClick = onLoad,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF10B981),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Load Downloaded Model", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                    }
                    else -> {
                        Button(
                            onClick = onDownload,
                            enabled = !anyDownloadActive,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentPalette.primary,
                                contentColor = accentPalette.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("offline_download_btn_${spec.id}")
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (partialBytes > 0L) {
                                    "Resume (${LocalModelCatalog.formatBytes(partialBytes)})"
                                } else {
                                    "Download (${spec.estimatedSizeLabel})"
                                },
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TagBadge(text: String, tint: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = tint.copy(alpha = 0.12f)
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun RuntimeConfigCard(
    config: LocalRuntimeConfig,
    isModelLoaded: Boolean,
    loadedModelPath: String?,
    loadedModelFormat: LocalModelFormat?,
    onUpdateConfig: (LocalRuntimeConfig) -> Unit,
    onApplyAndReload: () -> Unit,
    cardShadow: Dp,
    cardBorder: BorderStroke
) {
    val accentPalette = LocalAppAccentPalette.current
    val maxCores = remember { Runtime.getRuntime().availableProcessors().coerceIn(2, 8) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder,
        shadowElevation = cardShadow,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offline_runtime_config_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Tune, contentDescription = null, tint = accentPalette.primary, modifier = Modifier.size(18.dp))
                Text(
                    text = when (loadedModelFormat) {
                        LocalModelFormat.LITERTLM -> "LiteRT-LM Runtime Parameters"
                        LocalModelFormat.GGUF -> "llama-android Parameters"
                        null -> "On-Device Runtime Parameters"
                    },
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Hardware Backend chips (for LiteRT-LM .litertlm acceleration)
            Text(
                text = "Execution Backend (.litertlm CPU / OpenCL GPU)",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LocalAccelBackend.entries.forEach { backend ->
                    FilterChip(
                        selected = config.backend == backend,
                        onClick = { onUpdateConfig(config.copy(backend = backend)) },
                        label = {
                            Text(
                                text = if (backend == LocalAccelBackend.GPU) "GPU (OpenCL)" else "CPU",
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF10B981).copy(alpha = 0.2f),
                            selectedLabelColor = Color(0xFF10B981)
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("offline_backend_${backend.name.lowercase()}")
                    )
                }
            }

            // Context window chips
            Text(
                text = "Context Window (tokens · GGUF)",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LocalAiConstants.CONTEXT_SIZE_OPTIONS.forEach { ctx ->
                    FilterChip(
                        selected = config.contextSize == ctx,
                        onClick = { onUpdateConfig(config.copy(contextSize = ctx)) },
                        label = { Text("$ctx", fontSize = 12.sp, maxLines = 1, softWrap = false) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accentPalette.primary.copy(alpha = 0.2f),
                            selectedLabelColor = accentPalette.primary
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("local_context_chip_$ctx")
                    )
                }
            }
            if (config.contextSize >= 16384) {
                Text(
                    text = "High context (${config.contextSize} tokens) lets the model handle large files but uses significantly more RAM.",
                    fontSize = 11.sp,
                    color = Color(0xFFF59E0B)
                )
            }

            // CPU Threads slider
            RuntimeSliderRow(
                label = "CPU Threads",
                valueLabel = "${config.threads} / $maxCores",
                value = config.threads.toFloat(),
                range = 1f..maxCores.toFloat(),
                color = accentPalette.primary,
                onValueChange = { onUpdateConfig(config.copy(threads = it.roundToInt())) }
            )

            RuntimeSliderRow(
                label = "Temperature",
                valueLabel = String.format(Locale.US, "%.2f", config.temperature),
                value = config.temperature,
                range = 0f..1f,
                color = accentPalette.primary,
                onValueChange = { onUpdateConfig(config.copy(temperature = it)) }
            )

            RuntimeSliderRow(
                label = "Top-P",
                valueLabel = String.format(Locale.US, "%.2f", config.topP),
                value = config.topP,
                range = 0.1f..1f,
                color = accentPalette.primary,
                onValueChange = { onUpdateConfig(config.copy(topP = it)) }
            )

            RuntimeSliderRow(
                label = "Top-K (LiteRT-LM)",
                valueLabel = "${config.topK}",
                value = config.topK.toFloat(),
                range = 1f..100f,
                color = Color(0xFF10B981),
                onValueChange = { onUpdateConfig(config.copy(topK = it.roundToInt())) }
            )

            Button(
                onClick = onApplyAndReload,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentPalette.primary,
                    contentColor = accentPalette.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("offline_apply_runtime_btn")
            ) {
                Text(
                    text = if (isModelLoaded) "Apply & Reload Model" else "Save & Load Model",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun RuntimeSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    color: Color,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = valueLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = color,
                maxLines = 1,
                softWrap = false
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LocalPromptSandboxCard(
    prompt: String,
    onPromptChange: (String) -> Unit,
    output: String,
    error: String?,
    isRunning: Boolean,
    tokensPerSec: Float?,
    telemetry: LocalInferenceTelemetry,
    isModelLoaded: Boolean,
    hasStoredModels: Boolean,
    onRunTest: () -> Unit,
    onStopTest: () -> Unit,
    cardShadow: Dp,
    cardBorder: BorderStroke
) {
    val accentPalette = LocalAppAccentPalette.current
    val presets = listOf(
        "Kotlin hello world" to "Write a concise Kotlin function that prints Hello Offline AI.",
        "Explain MVVM" to "Explain Android MVVM architecture in 3 short bullet points.",
        "HTML card" to "Create a minimal dark-mode HTML/CSS profile card."
    )
    val badgeRate = when {
        isRunning && telemetry.instantTokensPerSec > 0f -> telemetry.instantTokensPerSec
        telemetry.averageTokensPerSec > 0f -> telemetry.averageTokensPerSec
        else -> tokensPerSec
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder,
        shadowElevation = cardShadow,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offline_sandbox_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Speed, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(18.dp))
                    Text(
                        text = "On-Device Prompt Test",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (badgeRate != null && badgeRate > 0f) {
                    TagBadge(text = String.format(Locale.US, "%.1f tok/s", badgeRate), tint = Color(0xFF10B981))
                }
            }

            if (isRunning || telemetry.tokensGenerated > 0 || telemetry.processPssMb > 0) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("offline_sandbox_live_metrics")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = buildString {
                                append(if (isRunning) "LIVE " else "")
                                append(String.format(Locale.US, "%.1f t/s", badgeRate ?: 0f))
                                append(" · ${telemetry.tokensGenerated} tok")
                                if (telemetry.elapsedMs > 0L) {
                                    append(String.format(Locale.US, " · %.1fs", telemetry.elapsedMs / 1000f))
                                }
                            },
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isRunning) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (telemetry.processPssMb > 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "PSS ${telemetry.processPssMb}M · Nat ${telemetry.nativeHeapAllocatedMb}M",
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF0EA5E9),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                presets.forEach { (label, text) ->
                    FilterChip(
                        selected = false,
                        onClick = { onPromptChange(text) },
                        label = { Text(label, fontSize = 11.5.sp, maxLines = 1, softWrap = false) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            OutlinedTextField(
                value = prompt,
                onValueChange = onPromptChange,
                label = { Text("Test prompt") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
                colors = settingsFieldColors(accentPalette.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("offline_sandbox_prompt_input")
            )

            Button(
                onClick = if (isRunning) onStopTest else onRunTest,
                enabled = isRunning || (prompt.isNotBlank() && (isModelLoaded || hasStoredModels)),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRunning) MaterialTheme.colorScheme.error else Color(0xFF10B981),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("offline_sandbox_run_btn")
            ) {
                Icon(
                    imageVector = if (isRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isRunning) "Stop Inference" else "Run On-Device Test",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }

            if (!error.isNullOrBlank()) {
                Text(
                    text = error,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (output.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = output,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun UrlDownloadDialog(
    verificationResult: VerifiedModelLink? = null,
    isVerifying: Boolean = false,
    onVerifyUrl: (url: String, fileName: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
    onStartDownload: (url: String, fileName: String) -> Unit
) {
    val accentPalette = LocalAppAccentPalette.current
    var url by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(verificationResult) {
        if (verificationResult != null && verificationResult.suggestedFileName.isNotBlank() && fileName.isBlank()) {
            fileName = verificationResult.suggestedFileName
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Download Model from Direct Link") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste a direct HTTPS URL to a .litertlm or .gguf file. Hugging Face or GitHub /blob/ links are automatically converted to direct downloads.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        error = null
                        if (fileName.isBlank()) {
                            val normalized = LocalLlamaManager.normalizeDirectModelUrl(it)
                            val inferred = normalized.substringAfterLast('/').substringBefore('?')
                            if (LocalModelFormat.isSupportedFileName(inferred)) {
                                fileName = inferred
                            }
                        }
                    },
                    label = { Text("Direct Model URL") },
                    placeholder = { Text("https://huggingface.co/.../resolve/main/model.litertlm") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = settingsFieldColors(accentPalette.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("offline_url_input")
                )
                OutlinedTextField(
                    value = fileName,
                    onValueChange = {
                        fileName = it
                        error = null
                    },
                    label = { Text("Save as (.litertlm or .gguf)") },
                    placeholder = { Text("qwen3-0.6b.litertlm") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = settingsFieldColors(accentPalette.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("offline_url_filename_input")
                )

                OutlinedButton(
                    onClick = {
                        val trimmed = LocalLlamaManager.normalizeDirectModelUrl(url)
                        if (!trimmed.startsWith("https://", ignoreCase = true) &&
                            !trimmed.startsWith("http://", ignoreCase = true)
                        ) {
                            error = "Enter a valid https:// or http:// URL."
                        } else {
                            url = trimmed
                            error = null
                            onVerifyUrl(trimmed, fileName.trim())
                        }
                    },
                    enabled = !isVerifying && url.isNotBlank(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("offline_verify_url_btn")
                ) {
                    if (isVerifying) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Checking Link & Model Header...", fontSize = 12.sp)
                    } else {
                        Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Verify Direct Link", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                if (verificationResult != null) {
                    val ok = verificationResult.isReachable
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (ok) Color(0xFF10B981).copy(alpha = 0.12f) else MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        border = BorderStroke(
                            1.dp,
                            if (ok) Color(0xFF10B981).copy(alpha = 0.45f) else MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offline_url_verification_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = if (ok) Color(0xFF10B981) else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = verificationResult.message,
                                fontSize = 11.5.sp,
                                color = if (ok) Color(0xFF10B981) else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                if (error != null) {
                    Text(error.orEmpty(), fontSize = 11.5.sp, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanUrl = LocalLlamaManager.normalizeDirectModelUrl(url)
                    val cleanName = LocalLlamaManager.normalizeModelFileName(
                        fileName = fileName.trim().ifBlank { cleanUrl.substringAfterLast('/').substringBefore('?') },
                        urlHint = cleanUrl
                    )
                    when {
                        !cleanUrl.startsWith("https://", ignoreCase = true) &&
                            !cleanUrl.startsWith("http://", ignoreCase = true) -> {
                            error = "Enter a valid https:// or http:// URL."
                        }
                        else -> onStartDownload(cleanUrl, cleanName)
                    }
                },
                enabled = !isVerifying,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentPalette.primary,
                    contentColor = accentPalette.onPrimary
                ),
                modifier = Modifier.testTag("offline_start_url_download_btn")
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Download")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}


