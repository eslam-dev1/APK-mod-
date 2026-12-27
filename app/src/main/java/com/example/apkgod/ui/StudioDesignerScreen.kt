package com.example.apkgod.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apkgod.data.DownloadProgress
import com.example.apkgod.data.HuggingFaceImageModel
import com.example.apkgod.data.HuggingFaceStudioClient
import com.example.apkgod.data.IconPreviewMask
import com.example.apkgod.data.StudioAiMode
import com.example.apkgod.data.StudioAssetExporter
import com.example.apkgod.data.StudioAssetType
import com.example.apkgod.data.StudioCloudProvider
import com.example.apkgod.data.StudioGalleryItem
import com.example.apkgod.data.StudioGenerationParams
import com.example.apkgod.data.StudioLocalModel
import com.example.apkgod.data.StudioPersistedState
import com.example.apkgod.data.StudioPreferencesRepository
import com.example.apkgod.data.StudioPresets
import com.example.apkgod.data.StudioPromptTemplate
import com.example.apkgod.data.StudioRepoFile
import com.example.apkgod.data.StudioStylePreset
import com.example.apkgod.data.StudioVariantResult
import com.example.apkgod.ui.theme.LocalAppAccentPalette
import com.example.apkgod.viewmodel.MainViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioDesignerScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val accentPalette = LocalAppAccentPalette.current
    val prefsRepo = remember(context) { StudioPreferencesRepository(context) }
    val persisted by prefsRepo.stateFlow.collectAsState(initial = StudioPersistedState())

    val aiSettings by viewModel.aiSettings.collectAsStateWithLifecycle()

    var assetType by remember { mutableStateOf(StudioAssetType.APP_ICON) }
    var aiMode by remember { mutableStateOf(StudioAiMode.CLOUD_HF) }
    var cloudProvider by remember { mutableStateOf(StudioCloudProvider.HUGGING_FACE) }
    var selectedHfModelId by remember { mutableStateOf(StudioPresets.RECOMMENDED_HF_MODELS.first().id) }
    var openAiImageModel by remember { mutableStateOf(StudioCloudProvider.OPENAI_IMAGES.defaultModel) }
    var geminiImageModel by remember { mutableStateOf(StudioCloudProvider.GEMINI_IMAGEN.defaultModel) }
    var selectedLocalModelPath by remember { mutableStateOf("") }
    var hfToken by remember { mutableStateOf("") }
    var openAiKeyOverride by remember { mutableStateOf("") }
    var geminiKeyOverride by remember { mutableStateOf("") }
    var tokenVisible by remember { mutableStateOf(false) }

    var prompt by remember { mutableStateOf("") }
    var negativePrompt by remember { mutableStateOf(StudioPersistedState().negativePrompt) }
    var stylePreset by remember { mutableStateOf(StudioStylePreset.GRADIENT_VECTOR) }
    var guidanceScale by remember { mutableFloatStateOf(7.5f) }
    var inferenceSteps by remember { mutableIntStateOf(20) }
    var strength by remember { mutableFloatStateOf(0.8f) }
    var selectedWidth by remember { mutableIntStateOf(1024) }
    var selectedHeight by remember { mutableIntStateOf(1024) }
    var seedText by remember { mutableStateOf("") }
    var iconMask by remember { mutableStateOf(IconPreviewMask.SQUIRCLE) }
    var bgHex by remember { mutableStateOf("#0F172A") }
    var bgHexEnd by remember { mutableStateOf("#312E81") }
    var useGradientBackground by remember { mutableStateOf(false) }
    var foregroundScale by remember { mutableFloatStateOf(0.88f) }
    var overlayTitle by remember { mutableStateOf("") }
    var overlaySubtitle by remember { mutableStateOf("") }
    var paramsExpanded by remember { mutableStateOf(true) }
    var promptHistory by remember { mutableStateOf<List<String>>(emptyList()) }
    var savedTemplates by remember { mutableStateOf<List<StudioPromptTemplate>>(emptyList()) }

    var prefsInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(persisted) {
        if (!prefsInitialized) {
            prefsInitialized = true
            aiMode = persisted.aiMode
            cloudProvider = persisted.cloudProvider
            selectedHfModelId = persisted.selectedHfModelId
            openAiImageModel = persisted.openAiImageModel
            geminiImageModel = persisted.geminiImageModel
            selectedLocalModelPath = persisted.selectedLocalModelPath
            hfToken = persisted.hfToken
            openAiKeyOverride = persisted.openAiKeyOverride
            geminiKeyOverride = persisted.geminiKeyOverride
            guidanceScale = persisted.guidanceScale
            inferenceSteps = persisted.inferenceSteps
            strength = persisted.strength
            negativePrompt = persisted.negativePrompt
            stylePreset = StudioStylePreset.entries.firstOrNull { it.id == persisted.stylePresetId }
                ?: StudioStylePreset.GRADIENT_VECTOR
            promptHistory = persisted.promptHistory
            savedTemplates = persisted.savedTemplates
        }
    }

    fun savePrefs(
        historyOverride: List<String> = promptHistory,
        templatesOverride: List<StudioPromptTemplate> = savedTemplates
    ) {
        val snapshot = StudioPersistedState(
            aiMode = aiMode,
            cloudProvider = cloudProvider,
            selectedHfModelId = selectedHfModelId,
            openAiImageModel = openAiImageModel,
            geminiImageModel = geminiImageModel,
            selectedLocalModelPath = selectedLocalModelPath,
            hfToken = hfToken,
            openAiKeyOverride = openAiKeyOverride,
            geminiKeyOverride = geminiKeyOverride,
            guidanceScale = guidanceScale,
            inferenceSteps = inferenceSteps,
            strength = strength,
            negativePrompt = negativePrompt,
            stylePresetId = stylePreset.id,
            promptHistory = historyOverride,
            savedTemplates = templatesOverride
        )
        scope.launch { prefsRepo.save(snapshot) }
    }

    // Asset & Variant state
    var generatedPngBytes by remember { mutableStateOf<ByteArray?>(null) }
    var variants by remember { mutableStateOf<List<StudioVariantResult>>(emptyList()) }
    var selectedVariantId by remember { mutableStateOf<String?>(null) }
    val previewBitmap = remember(generatedPngBytes) {
        generatedPngBytes?.let { StudioAssetExporter.decodeBitmap(it)?.asImageBitmap() }
    }
    var isGenerating by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Model Hub & Local Library state
    var localModels by remember { mutableStateOf<List<StudioLocalModel>>(emptyList()) }
    var galleryItems by remember { mutableStateOf<List<StudioGalleryItem>>(emptyList()) }
    var hfModels by remember { mutableStateOf<List<HuggingFaceImageModel>>(emptyList()) }
    var isSearchingHf by remember { mutableStateOf(false) }
    var hfSearchError by remember { mutableStateOf<String?>(null) }
    val repoFilesMap = remember { mutableStateMapOf<String, List<StudioRepoFile>>() }
    var loadingFilesForRepo by remember { mutableStateOf<String?>(null) }
    var downloadProgress by remember { mutableStateOf<DownloadProgress?>(null) }
    var downloadingLabel by remember { mutableStateOf<String?>(null) }

    var showHubSheet by remember { mutableStateOf(false) }
    var hubInitialTab by remember { mutableIntStateOf(0) }
    var showGallerySheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            localModels = StudioAssetExporter.listLocalModels(context)
            galleryItems = StudioAssetExporter.loadGalleryItems(context)
        }
    }

    // Zero-permission SAF model upload launcher (phone storage -> app studio_models dir)
    val modelUploadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                statusMessage = "Importing model from phone storage..."
                errorMessage = null
                val result = StudioAssetExporter.importModelFromUri(context, uri)
                result.onSuccess { imported ->
                    localModels = withContext(Dispatchers.IO) {
                        StudioAssetExporter.listLocalModels(context)
                    }
                    selectedLocalModelPath = imported.filePath
                    aiMode = StudioAiMode.LOCAL_MODEL
                    savePrefs()
                    statusMessage = "Imported ${imported.name} (${imported.formattedSize})"
                    viewModel.showToast("Uploaded ${imported.name}")
                }.onFailure { err ->
                    errorMessage = "Upload failed: ${err.message}"
                    statusMessage = null
                    viewModel.showToast("Failed to import model")
                }
            }
        }
    }

    // Zero-permission SAF PNG export launcher
    val savePngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val bytes = generatedPngBytes
        if (uri != null && bytes != null) {
            val exportParams = StudioGenerationParams(
                assetType = assetType,
                backgroundHex = bgHex,
                backgroundHexEnd = bgHexEnd,
                useGradientBackground = useGradientBackground,
                foregroundScale = foregroundScale,
                overlayTitle = overlayTitle,
                overlaySubtitle = overlaySubtitle
            )
            scope.launch(Dispatchers.IO) {
                runCatching {
                    val finalBytes = StudioAssetExporter.compositeStudioAssetPng(bytes, exportParams)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(finalBytes)
                        out.flush()
                    }
                }.onSuccess {
                    withContext(Dispatchers.Main) {
                        viewModel.showToast("Saved composited PNG to device")
                    }
                }.onFailure { err ->
                    withContext(Dispatchers.Main) {
                        viewModel.showToast("Save failed: ${err.message}")
                    }
                }
            }
        }
    }

    val activeLocalModel = remember(localModels, selectedLocalModelPath) {
        localModels.firstOrNull { it.filePath == selectedLocalModelPath }
    }

    fun currentEffectiveApiKey(): String = when (cloudProvider) {
        StudioCloudProvider.HUGGING_FACE -> hfToken.trim()
        StudioCloudProvider.OPENAI_IMAGES -> openAiKeyOverride.trim().ifBlank { aiSettings.openAiApiKey.trim() }
        StudioCloudProvider.GEMINI_IMAGEN -> geminiKeyOverride.trim().ifBlank { aiSettings.geminiApiKey.trim() }
    }

    fun currentModelLabel(): String = when (cloudProvider) {
        StudioCloudProvider.HUGGING_FACE -> selectedHfModelId.substringAfterLast('/')
        StudioCloudProvider.OPENAI_IMAGES -> openAiImageModel.ifBlank { StudioCloudProvider.OPENAI_IMAGES.defaultModel }
        StudioCloudProvider.GEMINI_IMAGEN -> geminiImageModel.ifBlank { StudioCloudProvider.GEMINI_IMAGEN.defaultModel }
    }

    fun triggerGenerate(variantCount: Int = 1) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        errorMessage = null
        statusMessage = null

        val baseSeed = seedText.trim().toLongOrNull() ?: Random.nextLong(1000L, 9_999_999L)
        val params = StudioGenerationParams(
            assetType = assetType,
            prompt = prompt,
            negativePrompt = negativePrompt,
            stylePreset = stylePreset,
            guidanceScale = guidanceScale,
            inferenceSteps = inferenceSteps,
            width = selectedWidth,
            height = selectedHeight,
            strength = strength,
            seed = baseSeed,
            iconMask = iconMask,
            backgroundHex = bgHex,
            backgroundHexEnd = bgHexEnd,
            useGradientBackground = useGradientBackground,
            foregroundScale = foregroundScale,
            overlayTitle = overlayTitle,
            overlaySubtitle = overlaySubtitle
        ).normalized()

        if (aiMode == StudioAiMode.LOCAL_MODEL) {
            if (activeLocalModel == null) {
                errorMessage = "Upload a model from phone storage or download one from Hugging Face first."
            } else {
                errorMessage = "Local model '${activeLocalModel.name}' (${activeLocalModel.headerStatus}) is stored and parameterized, " +
                    "but offline diffusion rendering requires an on-device SD/ONNX/NCNN runtime. Switch to Cloud AI to generate images now."
            }
            return
        }

        val cleanPrompt = params.prompt
        if (cleanPrompt.isNotBlank()) {
            val updatedHistory = (listOf(cleanPrompt) + promptHistory.filterNot { it.equals(cleanPrompt, ignoreCase = true) }).take(15)
            promptHistory = updatedHistory
            savePrefs(historyOverride = updatedHistory)
        }

        val apiKey = currentEffectiveApiKey()
        val modelLabel = currentModelLabel()
        isGenerating = true
        if (variantCount > 1) {
            variants = emptyList()
            selectedVariantId = null
        }

        scope.launch {
            val collected = mutableListOf<StudioVariantResult>()
            var lastError: String? = null

            for (idx in 0 until variantCount) {
                val iterSeed = baseSeed + idx * 137L
                val iterParams = params.copy(seed = iterSeed)
                statusMessage = if (variantCount > 1) {
                    "Generating variant ${idx + 1}/$variantCount with $modelLabel..."
                } else {
                    "Generating with $modelLabel..."
                }

                val result = when (cloudProvider) {
                    StudioCloudProvider.HUGGING_FACE -> HuggingFaceStudioClient.generateImageCloud(
                        modelId = selectedHfModelId,
                        hfToken = apiKey,
                        params = iterParams
                    )
                    StudioCloudProvider.OPENAI_IMAGES -> HuggingFaceStudioClient.generateImageOpenAi(
                        modelId = openAiImageModel,
                        apiKey = apiKey,
                        params = iterParams
                    )
                    StudioCloudProvider.GEMINI_IMAGEN -> HuggingFaceStudioClient.generateImageGeminiImagen(
                        modelId = geminiImageModel,
                        apiKey = apiKey,
                        params = iterParams
                    )
                }

                result.onSuccess { rawBytes ->
                    val pngBytes = withContext(Dispatchers.Default) {
                        StudioAssetExporter.normalizeToPngBytes(rawBytes)
                    }
                    val variant = StudioVariantResult(
                        id = "v_${idx}_$iterSeed",
                        pngBytes = pngBytes,
                        seed = iterSeed,
                        label = "Variant ${idx + 1}"
                    )
                    collected.add(variant)
                    if (variantCount > 1) {
                        variants = collected.toList()
                    }
                    if (idx == 0 || generatedPngBytes == null) {
                        generatedPngBytes = pngBytes
                        selectedVariantId = variant.id
                    }
                    val saved = StudioAssetExporter.saveImageToGallery(
                        context = context,
                        pngBytes = pngBytes,
                        assetType = assetType,
                        prompt = params.prompt.ifBlank { params.stylePreset.label },
                        modelLabel = modelLabel,
                        width = params.width,
                        height = params.height,
                        providerId = cloudProvider.id,
                        stylePresetId = params.stylePreset.id,
                        seed = iterSeed
                    )
                    galleryItems = listOf(saved) + galleryItems.filterNot { it.id == saved.id }
                }.onFailure { err ->
                    lastError = err.message ?: "Image generation failed"
                    if (idx == 0 && variantCount > 1) {
                        // Fail fast if credentials or endpoint fail on first attempt
                        break
                    }
                }
            }

            isGenerating = false
            if (collected.isNotEmpty()) {
                statusMessage = if (variantCount > 1) {
                    "Generated ${collected.size} variants · tap one below to compare"
                } else {
                    "Generated ${params.width}×${params.height} ${assetType.label} ($modelLabel)"
                }
                if (lastError != null && collected.size < variantCount) {
                    errorMessage = "Partial batch (${collected.size}/$variantCount): $lastError"
                } else {
                    viewModel.showToast(
                        if (collected.size > 1) "${collected.size} variants saved to Gallery"
                        else "${assetType.label} generated & saved to Gallery"
                    )
                }
            } else {
                errorMessage = lastError ?: "Image generation failed"
                statusMessage = null
            }
        }
    }

    val generateBtnScale by animateFloatAsState(
        targetValue = if (isGenerating) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "studio_gen_scale"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("studio_designer_screen")
    ) {
        val isWideLayout = maxWidth >= 720.dp

        val previewPane: @Composable () -> Unit = {
            StudioPreviewStage(
                assetType = assetType,
                iconMask = iconMask,
                onIconMaskChange = { iconMask = it },
                backgroundHex = bgHex,
                backgroundHexEnd = bgHexEnd,
                useGradientBackground = useGradientBackground,
                foregroundScale = foregroundScale,
                overlayTitle = overlayTitle,
                overlaySubtitle = overlaySubtitle,
                previewBitmap = previewBitmap,
                variants = variants,
                selectedVariantId = selectedVariantId,
                onSelectVariant = { variant ->
                    selectedVariantId = variant.id
                    generatedPngBytes = variant.pngBytes
                    seedText = variant.seed.toString()
                    statusMessage = "Selected ${variant.label} (seed ${variant.seed})"
                },
                isGenerating = isGenerating,
                statusMessage = statusMessage,
                errorMessage = errorMessage,
                generateBtnScale = generateBtnScale,
                onGenerateClick = { triggerGenerate(1) },
                onGenerateVariantsClick = { triggerGenerate(4) },
                onApplyToProject = {
                    val bytes = generatedPngBytes
                    if (bytes == null) {
                        viewModel.showToast("Generate an image first before applying")
                    } else {
                        val exportParams = StudioGenerationParams(
                            assetType = assetType,
                            backgroundHex = bgHex,
                            backgroundHexEnd = bgHexEnd,
                            useGradientBackground = useGradientBackground,
                            foregroundScale = foregroundScale,
                            overlayTitle = overlayTitle,
                            overlaySubtitle = overlaySubtitle
                        )
                        scope.launch {
                            val composited = withContext(Dispatchers.Default) {
                                StudioAssetExporter.compositeStudioAssetPng(bytes, exportParams)
                            }
                            viewModel.applyStudioAssetToProject(
                                assetType = assetType,
                                pngBytes = composited,
                                backgroundHex = bgHex
                            )
                        }
                    }
                },
                onSavePng = {
                    val bytes = generatedPngBytes
                    if (bytes == null) {
                        viewModel.showToast("Generate an image first before saving")
                    } else {
                        val fileName = "${assetType.id}_${System.currentTimeMillis()}.png"
                        savePngLauncher.launch(fileName)
                    }
                }
            )
        }

        val controlsPane: @Composable () -> Unit = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Prompt, History, Templates & Layer Controls Card
                StudioPromptCard(
                    assetType = assetType,
                    prompt = prompt,
                    onPromptChange = { prompt = it },
                    stylePreset = stylePreset,
                    onStylePresetChange = {
                        stylePreset = it
                        savePrefs()
                    },
                    bgHex = bgHex,
                    onBgHexChange = { bgHex = it },
                    bgHexEnd = bgHexEnd,
                    onBgHexEndChange = { bgHexEnd = it },
                    useGradientBackground = useGradientBackground,
                    onUseGradientChange = { useGradientBackground = it },
                    foregroundScale = foregroundScale,
                    onForegroundScaleChange = { foregroundScale = it },
                    overlayTitle = overlayTitle,
                    onOverlayTitleChange = { overlayTitle = it },
                    overlaySubtitle = overlaySubtitle,
                    onOverlaySubtitleChange = { overlaySubtitle = it },
                    promptHistory = promptHistory,
                    savedTemplates = savedTemplates,
                    onSaveTemplate = {
                        val trimmed = prompt.trim()
                        if (trimmed.isBlank()) {
                            viewModel.showToast("Write a prompt first to save it as a template")
                        } else {
                            val tpl = StudioPromptTemplate(
                                id = "tpl_${System.currentTimeMillis()}",
                                name = trimmed.take(22),
                                prompt = trimmed,
                                stylePresetId = stylePreset.id,
                                assetTypeId = assetType.id
                            )
                            val updated = (listOf(tpl) + savedTemplates.filterNot { it.prompt.equals(trimmed, true) }).take(20)
                            savedTemplates = updated
                            savePrefs(templatesOverride = updated)
                            viewModel.showToast("Saved template '${tpl.name}'")
                        }
                    },
                    onApplyTemplate = { tpl ->
                        prompt = tpl.prompt
                        StudioStylePreset.entries.firstOrNull { it.id == tpl.stylePresetId }?.let { stylePreset = it }
                        StudioAssetType.entries.firstOrNull { it.id == tpl.assetTypeId }?.let { assetType = it }
                        savePrefs()
                    },
                    onDeleteTemplate = { tpl ->
                        val updated = savedTemplates.filterNot { it.id == tpl.id }
                        savedTemplates = updated
                        savePrefs(templatesOverride = updated)
                    }
                )

                // Engine & Multi-Provider / Hugging Face / Storage Model Card
                StudioModelEngineCard(
                    aiMode = aiMode,
                    onAiModeChange = {
                        aiMode = it
                        savePrefs()
                    },
                    cloudProvider = cloudProvider,
                    onCloudProviderChange = {
                        cloudProvider = it
                        savePrefs()
                    },
                    selectedHfModelId = selectedHfModelId,
                    openAiImageModel = openAiImageModel,
                    onOpenAiModelChange = {
                        openAiImageModel = it
                        savePrefs()
                    },
                    geminiImageModel = geminiImageModel,
                    onGeminiModelChange = {
                        geminiImageModel = it
                        savePrefs()
                    },
                    activeLocalModel = activeLocalModel,
                    hfToken = hfToken,
                    openAiKeyOverride = openAiKeyOverride,
                    geminiKeyOverride = geminiKeyOverride,
                    hasSettingsOpenAiKey = aiSettings.openAiApiKey.isNotBlank(),
                    hasSettingsGeminiKey = aiSettings.geminiApiKey.isNotBlank(),
                    tokenVisible = tokenVisible,
                    onTokenChange = { newVal ->
                        when (cloudProvider) {
                            StudioCloudProvider.HUGGING_FACE -> hfToken = newVal
                            StudioCloudProvider.OPENAI_IMAGES -> openAiKeyOverride = newVal
                            StudioCloudProvider.GEMINI_IMAGEN -> geminiKeyOverride = newVal
                        }
                        savePrefs()
                    },
                    onToggleTokenVisible = { tokenVisible = !tokenVisible },
                    localModelCount = localModels.size,
                    downloadProgress = downloadProgress,
                    downloadingLabel = downloadingLabel,
                    onOpenHub = { tab ->
                        hubInitialTab = tab
                        showHubSheet = true
                    },
                    onUploadFromStorage = {
                        modelUploadLauncher.launch(arrayOf("*/*"))
                    }
                )

                // Tunable Model Parameters Card
                StudioParametersCard(
                    assetType = assetType,
                    expanded = paramsExpanded,
                    onToggleExpand = { paramsExpanded = !paramsExpanded },
                    guidanceScale = guidanceScale,
                    onGuidanceChange = {
                        guidanceScale = (it * 2f).roundToInt() / 2f
                        savePrefs()
                    },
                    inferenceSteps = inferenceSteps,
                    onStepsChange = {
                        inferenceSteps = it
                        savePrefs()
                    },
                    strength = strength,
                    onStrengthChange = {
                        strength = (it * 20f).roundToInt() / 20f
                        savePrefs()
                    },
                    selectedWidth = selectedWidth,
                    selectedHeight = selectedHeight,
                    onSelectResolution = { w, h ->
                        selectedWidth = w
                        selectedHeight = h
                    },
                    seedText = seedText,
                    onSeedChange = { seedText = it.filter { ch -> ch.isDigit() }.take(12) },
                    onRandomSeed = { seedText = Random.nextInt(1, Int.MAX_VALUE).toString() },
                    negativePrompt = negativePrompt,
                    onNegativePromptChange = {
                        negativePrompt = it
                        savePrefs()
                    },
                    onResetDefaults = {
                        guidanceScale = 7.5f
                        inferenceSteps = 20
                        strength = 0.8f
                        selectedWidth = assetType.defaultWidth
                        selectedHeight = assetType.defaultHeight
                        seedText = ""
                        negativePrompt = StudioPersistedState().negativePrompt
                        savePrefs()
                        viewModel.showToast("Reset studio parameters")
                    }
                )
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Mode Switcher Bar (App Icon / Splash + Gallery)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("studio_asset_type_switcher")
                ) {
                    StudioAssetType.entries.forEachIndexed { idx, type ->
                        SegmentedButton(
                            selected = assetType == type,
                            onClick = {
                                assetType = type
                                selectedWidth = type.defaultWidth
                                selectedHeight = type.defaultHeight
                                errorMessage = null
                            },
                            shape = SegmentedButtonDefaults.itemShape(idx, StudioAssetType.entries.size),
                            icon = {
                                Icon(
                                    imageVector = if (type == StudioAssetType.APP_ICON) Icons.Default.RocketLaunch else Icons.Default.PhoneAndroid,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("studio_type_${type.id}")
                        ) {
                            Text("${type.label} (${type.aspectRatioLabel})", maxLines = 1, fontSize = 12.sp)
                        }
                    }
                }

                FilledTonalIconButton(
                    onClick = { showGallerySheet = true },
                    modifier = Modifier.testTag("studio_gallery_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (galleryItems.isNotEmpty()) {
                                Badge(containerColor = accentPalette.primary, contentColor = accentPalette.onPrimary) {
                                    Text("${galleryItems.size}", fontSize = 9.sp)
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Collections,
                            contentDescription = "Studio Gallery"
                        )
                    }
                }
            }

            if (isWideLayout) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 24.dp)
                    ) {
                        previewPane()
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 24.dp)
                    ) {
                        controlsPane()
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    previewPane()
                    controlsPane()
                }
            }
        }
    }

    StudioModelHubSheet(
        isVisible = showHubSheet,
        initialTab = hubInitialTab,
        hfModels = hfModels,
        isSearching = isSearchingHf,
        searchError = hfSearchError,
        selectedHfModelId = selectedHfModelId,
        localModels = localModels,
        selectedLocalModelPath = selectedLocalModelPath,
        repoFilesMap = repoFilesMap,
        loadingFilesForRepo = loadingFilesForRepo,
        downloadProgress = downloadProgress,
        downloadingLabel = downloadingLabel,
        onSearchHf = { query ->
            isSearchingHf = true
            hfSearchError = null
            scope.launch {
                HuggingFaceStudioClient.fetchTextToImageModels(query = query, hfToken = hfToken)
                    .onSuccess { hfModels = it }
                    .onFailure { hfSearchError = it.message ?: "Failed to search Hugging Face" }
                isSearchingHf = false
            }
        },
        onSelectHfModel = { model ->
            selectedHfModelId = model.id
            aiMode = StudioAiMode.CLOUD_HF
            savePrefs()
            showHubSheet = false
            viewModel.showToast("Selected ${model.displayName}")
        },
        onInspectRepoFiles = { repoId ->
            loadingFilesForRepo = repoId
            scope.launch {
                HuggingFaceStudioClient.fetchDownloadableFiles(repoId, hfToken)
                    .onSuccess { repoFilesMap[repoId] = it }
                    .onFailure { hfSearchError = it.message }
                loadingFilesForRepo = null
            }
        },
        onDownloadRepoFile = { repoId, file ->
            downloadingLabel = file.fileName
            scope.launch {
                HuggingFaceStudioClient.downloadModelFile(
                    context = context,
                    repoFile = file,
                    hfToken = hfToken,
                    onProgress = { downloadProgress = it }
                ).onSuccess { downloaded ->
                    localModels = withContext(Dispatchers.IO) {
                        StudioAssetExporter.listLocalModels(context)
                    }
                    selectedLocalModelPath = downloaded.absolutePath
                    aiMode = StudioAiMode.LOCAL_MODEL
                    savePrefs()
                    viewModel.showToast("Downloaded ${downloaded.name}")
                }.onFailure { err ->
                    viewModel.showToast("Download failed: ${err.message}")
                }
            }
        },
        onUploadFromStorage = {
            modelUploadLauncher.launch(arrayOf("*/*"))
        },
        onSelectLocalModel = { local ->
            selectedLocalModelPath = local.filePath
            aiMode = StudioAiMode.LOCAL_MODEL
            savePrefs()
            showHubSheet = false
            viewModel.showToast("Selected local model ${local.name}")
        },
        onDeleteLocalModel = { local ->
            StudioAssetExporter.deleteLocalModel(local)
            localModels = localModels.filterNot { it.id == local.id }
            if (selectedLocalModelPath == local.filePath) {
                selectedLocalModelPath = ""
                savePrefs()
            }
            viewModel.showToast("Deleted ${local.name}")
        },
        onDismiss = { showHubSheet = false }
    )

    if (showGallerySheet) {
        StudioGallerySheet(
            items = galleryItems,
            onSelectItem = { item ->
                val bytes = runCatching { File(item.filePath).readBytes() }.getOrNull()
                if (bytes != null) {
                    assetType = item.assetType
                    generatedPngBytes = bytes
                    if (item.prompt.isNotBlank()) prompt = item.prompt
                    item.seed?.let { seedText = it.toString() }
                    StudioStylePreset.entries.firstOrNull { it.id == item.stylePresetId }?.let { stylePreset = it }
                    cloudProvider = StudioCloudProvider.fromId(item.providerId)
                    statusMessage = "Loaded from Gallery (${item.modelLabel})"
                    showGallerySheet = false
                }
            },
            onDeleteItem = { item ->
                galleryItems = StudioAssetExporter.deleteGalleryItem(context, item)
            },
            onDismiss = { showGallerySheet = false }
        )
    }
}

@Composable
private fun StudioPreviewStage(
    assetType: StudioAssetType,
    iconMask: IconPreviewMask,
    onIconMaskChange: (IconPreviewMask) -> Unit,
    backgroundHex: String,
    backgroundHexEnd: String,
    useGradientBackground: Boolean,
    foregroundScale: Float,
    overlayTitle: String,
    overlaySubtitle: String,
    previewBitmap: androidx.compose.ui.graphics.ImageBitmap?,
    variants: List<StudioVariantResult>,
    selectedVariantId: String?,
    onSelectVariant: (StudioVariantResult) -> Unit,
    isGenerating: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    generateBtnScale: Float,
    onGenerateClick: () -> Unit,
    onGenerateVariantsClick: () -> Unit,
    onApplyToProject: () -> Unit,
    onSavePng: () -> Unit
) {
    val accentPalette = LocalAppAccentPalette.current
    val bgColor = remember(backgroundHex) {
        runCatching { Color(android.graphics.Color.parseColor(backgroundHex)) }.getOrDefault(Color(0xFF0F172A))
    }
    val bgColorEnd = remember(backgroundHexEnd) {
        runCatching { Color(android.graphics.Color.parseColor(backgroundHexEnd)) }.getOrDefault(Color(0xFF312E81))
    }
    val stageBrush = remember(bgColor, bgColorEnd, useGradientBackground) {
        if (useGradientBackground) Brush.linearGradient(listOf(bgColor, bgColorEnd))
        else Brush.linearGradient(listOf(bgColor, bgColor))
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Atmospheric studio canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (assetType == StudioAssetType.APP_ICON) 230.dp else 290.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accentPalette.primary.copy(alpha = 0.16f),
                                MaterialTheme.colorScheme.background
                            )
                        )
                    )
                    .drawBehind {
                        val step = 28.dp.toPx()
                        val gridColor = Color.White.copy(alpha = 0.05f)
                        var x = step
                        while (x < size.width) {
                            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1f)
                            x += step
                        }
                        var y = step
                        while (y < size.height) {
                            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1f)
                            y += step
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (assetType == StudioAssetType.APP_ICON) {
                    val shape = when (iconMask) {
                        IconPreviewMask.CIRCLE -> CircleShape
                        IconPreviewMask.SQUIRCLE -> RoundedCornerShape(38.dp)
                        IconPreviewMask.ROUNDED -> RoundedCornerShape(24.dp)
                        IconPreviewMask.RAW -> RoundedCornerShape(6.dp)
                    }
                    Box(
                        modifier = Modifier
                            .size(152.dp)
                            .clip(shape)
                            .background(stageBrush)
                            .border(1.5.dp, Color.White.copy(alpha = 0.2f), shape)
                            .testTag("studio_icon_preview"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (previewBitmap != null) {
                            Image(
                                bitmap = previewBitmap,
                                contentDescription = "Generated app icon preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize(foregroundScale.coerceIn(0.5f, 1.0f))
                                    .clip(if (foregroundScale < 0.99f) RoundedCornerShape(22.dp) else RoundedCornerShape(0.dp))
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Brush,
                                    contentDescription = null,
                                    tint = accentPalette.primary,
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = "1:1 Icon",
                                    fontSize = 11.5.sp,
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                } else {
                    // 9:16 Splash Phone Frame
                    Box(
                        modifier = Modifier
                            .width(142.dp)
                            .height(254.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(stageBrush)
                            .border(3.dp, Color(0xFF334155), RoundedCornerShape(22.dp))
                            .testTag("studio_splash_preview"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (previewBitmap != null) {
                            Image(
                                bitmap = previewBitmap,
                                contentDescription = "Generated splash screen preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhoneAndroid,
                                    contentDescription = null,
                                    tint = accentPalette.primary,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = "9:16 Splash",
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 8.dp)
                                .width(36.dp)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                        )
                        if (overlayTitle.isNotBlank() || overlaySubtitle.isNotBlank()) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                        )
                                    )
                                    .padding(horizontal = 10.dp, vertical = 18.dp)
                            ) {
                                if (overlayTitle.isNotBlank()) {
                                    Text(
                                        text = overlayTitle,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (overlaySubtitle.isNotBlank()) {
                                    Text(
                                        text = overlaySubtitle,
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 9.5.sp,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 7.dp)
                                .width(44.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.55f))
                        )
                    }
                }

                if (isGenerating) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.52f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = accentPalette.primary)
                            Text(
                                text = "Generating ${assetType.label}...",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            if (assetType == StudioAssetType.APP_ICON) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconPreviewMask.entries.forEach { mask ->
                        FilterChip(
                            selected = iconMask == mask,
                            onClick = { onIconMaskChange(mask) },
                            label = { Text(mask.label, fontSize = 11.5.sp) },
                            modifier = Modifier.testTag("icon_mask_${mask.id}")
                        )
                    }
                }
            }

            // Side-by-side 4-variant comparison grid
            if (variants.size > 1) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Compare Variants (tap to select)",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        variants.take(4).forEach { variant ->
                            val bmp = remember(variant.id) {
                                StudioAssetExporter.decodeBitmap(variant.pngBytes)?.asImageBitmap()
                            }
                            val isSelected = variant.id == selectedVariantId
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(if (assetType == StudioAssetType.APP_ICON) 1f else 0.72f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) accentPalette.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { onSelectVariant(variant) }
                                    .testTag("studio_variant_${variant.label.lowercase().replace(' ', '_')}"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = variant.label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected variant",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(16.dp)
                                            .background(accentPalette.primary, CircleShape)
                                            .padding(2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Text(
                    text = statusMessage,
                    fontSize = 12.sp,
                    color = accentPalette.primary,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }
            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(10.dp),
                        lineHeight = 16.sp
                    )
                }
            }

            // Primary actions: single + 4-variant compare
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onGenerateClick,
                    enabled = !isGenerating,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .scale(generateBtnScale)
                        .testTag("studio_generate_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isGenerating) "Generating..." else "Generate",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalButton(
                    onClick = onGenerateVariantsClick,
                    enabled = !isGenerating,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 50.dp)
                        .testTag("studio_generate_4_button")
                ) {
                    Text(
                        text = "4 Variants",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onApplyToProject,
                    enabled = previewBitmap != null && !isGenerating,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("studio_apply_project_button")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Use in App", fontSize = 11.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onSavePng,
                    enabled = previewBitmap != null && !isGenerating,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("studio_save_png_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save PNG", fontSize = 11.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun StudioPromptCard(
    assetType: StudioAssetType,
    prompt: String,
    onPromptChange: (String) -> Unit,
    stylePreset: StudioStylePreset,
    onStylePresetChange: (StudioStylePreset) -> Unit,
    bgHex: String,
    onBgHexChange: (String) -> Unit,
    bgHexEnd: String,
    onBgHexEndChange: (String) -> Unit,
    useGradientBackground: Boolean,
    onUseGradientChange: (Boolean) -> Unit,
    foregroundScale: Float,
    onForegroundScaleChange: (Float) -> Unit,
    overlayTitle: String,
    onOverlayTitleChange: (String) -> Unit,
    overlaySubtitle: String,
    onOverlaySubtitleChange: (String) -> Unit,
    promptHistory: List<String>,
    savedTemplates: List<StudioPromptTemplate>,
    onSaveTemplate: () -> Unit,
    onApplyTemplate: (StudioPromptTemplate) -> Unit,
    onDeleteTemplate: (StudioPromptTemplate) -> Unit
) {
    val accentPalette = LocalAppAccentPalette.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Prompt, Layers & Templates",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onSaveTemplate,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.testTag("studio_save_template_btn")
                ) {
                    Text("Save Template", fontSize = 11.5.sp, maxLines = 1, softWrap = false)
                }
            }

            OutlinedTextField(
                value = prompt,
                onValueChange = onPromptChange,
                label = { Text("Describe your ${assetType.label.lowercase()}") },
                placeholder = {
                    Text(
                        if (assetType == StudioAssetType.APP_ICON) {
                            "e.g. glowing golden lightning bolt inside a rounded sapphire emblem"
                        } else {
                            "e.g. serene deep-space nebula horizon with soft amber glow in center"
                        }
                    )
                },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_prompt_input")
            )

            if (savedTemplates.isNotEmpty()) {
                Text(
                    text = "Saved Templates",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    savedTemplates.forEach { tpl ->
                        InputChip(
                            selected = false,
                            onClick = { onApplyTemplate(tpl) },
                            label = { Text(tpl.name, fontSize = 11.sp, maxLines = 1) },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Delete template",
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clickable { onDeleteTemplate(tpl) }
                                )
                            }
                        )
                    }
                }
            }

            if (promptHistory.isNotEmpty()) {
                Text(
                    text = "Recent Prompts",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    promptHistory.take(8).forEach { entry ->
                        AssistChip(
                            onClick = { onPromptChange(entry) },
                            label = { Text(entry.take(26), fontSize = 11.sp, maxLines = 1) }
                        )
                    }
                }
            }

            Text(
                text = "Style Preset",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StudioStylePreset.entries.forEach { preset ->
                    FilterChip(
                        selected = stylePreset == preset,
                        onClick = { onStylePresetChange(preset) },
                        label = { Text(preset.label, fontSize = 11.5.sp) },
                        modifier = Modifier.testTag("studio_style_${preset.id}")
                    )
                }
            }

            if (assetType == StudioAssetType.APP_ICON) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Foreground Layer Scale",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${(foregroundScale * 100).roundToInt()}%",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accentPalette.primary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Slider(
                        value = foregroundScale,
                        onValueChange = onForegroundScaleChange,
                        valueRange = 0.5f..1.0f,
                        modifier = Modifier.testTag("studio_fg_scale_slider")
                    )
                }
            } else {
                OutlinedTextField(
                    value = overlayTitle,
                    onValueChange = onOverlayTitleChange,
                    label = { Text("Splash Title Overlay (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = overlaySubtitle,
                    onValueChange = onOverlaySubtitleChange,
                    label = { Text("Splash Subtitle (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Background Layer",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Gradient", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                    Switch(
                        checked = useGradientBackground,
                        onCheckedChange = onUseGradientChange,
                        modifier = Modifier.testTag("studio_gradient_switch")
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StudioPresets.BACKGROUND_SWATCHES.forEach { hex ->
                    val color = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Black)
                    val selected = hex.equals(bgHex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) accentPalette.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                shape = CircleShape
                            )
                            .clickable { onBgHexChange(hex) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected start tint $hex",
                                tint = if (hex.equals("#F8FAFC", true)) Color.Black else Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            if (useGradientBackground) {
                Text(
                    text = "Gradient End Tint",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudioPresets.BACKGROUND_SWATCHES.forEach { hex ->
                        val color = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Black)
                        val selected = hex.equals(bgHexEnd, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) accentPalette.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                    shape = CircleShape
                                )
                                .clickable { onBgHexEndChange(hex) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected end tint $hex",
                                    tint = if (hex.equals("#F8FAFC", true)) Color.Black else Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioModelEngineCard(
    aiMode: StudioAiMode,
    onAiModeChange: (StudioAiMode) -> Unit,
    cloudProvider: StudioCloudProvider,
    onCloudProviderChange: (StudioCloudProvider) -> Unit,
    selectedHfModelId: String,
    openAiImageModel: String,
    onOpenAiModelChange: (String) -> Unit,
    geminiImageModel: String,
    onGeminiModelChange: (String) -> Unit,
    activeLocalModel: StudioLocalModel?,
    hfToken: String,
    openAiKeyOverride: String,
    geminiKeyOverride: String,
    hasSettingsOpenAiKey: Boolean,
    hasSettingsGeminiKey: Boolean,
    tokenVisible: Boolean,
    onTokenChange: (String) -> Unit,
    onToggleTokenVisible: () -> Unit,
    localModelCount: Int,
    downloadProgress: DownloadProgress?,
    downloadingLabel: String?,
    onOpenHub: (Int) -> Unit,
    onUploadFromStorage: () -> Unit
) {
    val accentPalette = LocalAppAccentPalette.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "AI Image Model Source",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_ai_mode_switcher")
            ) {
                StudioAiMode.entries.forEachIndexed { idx, mode ->
                    SegmentedButton(
                        selected = aiMode == mode,
                        onClick = { onAiModeChange(mode) },
                        shape = SegmentedButtonDefaults.itemShape(idx, StudioAiMode.entries.size),
                        icon = {
                            Icon(
                                imageVector = if (mode == StudioAiMode.CLOUD_HF) Icons.Default.Cloud else Icons.Default.Storage,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("studio_mode_${mode.id}")
                    ) {
                        Text(
                            text = if (mode == StudioAiMode.CLOUD_HF) "Cloud AI" else "Local ($localModelCount)",
                            maxLines = 1,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            if (aiMode == StudioAiMode.CLOUD_HF) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudioCloudProvider.entries.forEach { provider ->
                        FilterChip(
                            selected = cloudProvider == provider,
                            onClick = { onCloudProviderChange(provider) },
                            label = { Text(provider.shortLabel, fontSize = 11.5.sp, maxLines = 1) },
                            modifier = Modifier.testTag("studio_provider_${provider.id}")
                        )
                    }
                }
            }

            // Active Model Summary
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accentPalette.primary.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, accentPalette.primary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (aiMode == StudioAiMode.CLOUD_HF) {
                            when (cloudProvider) {
                                StudioCloudProvider.HUGGING_FACE -> selectedHfModelId.substringAfterLast('/')
                                StudioCloudProvider.OPENAI_IMAGES -> openAiImageModel
                                StudioCloudProvider.GEMINI_IMAGEN -> geminiImageModel
                            }
                        } else {
                            activeLocalModel?.name ?: "No local model selected"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (aiMode == StudioAiMode.CLOUD_HF) {
                            when (cloudProvider) {
                                StudioCloudProvider.HUGGING_FACE -> selectedHfModelId
                                StudioCloudProvider.OPENAI_IMAGES -> "OpenAI Images API"
                                StudioCloudProvider.GEMINI_IMAGEN -> "Google Gemini Imagen API"
                            }
                        } else {
                            activeLocalModel?.let { "${it.formattedSize} · ${it.headerStatus}" }
                                ?: "Upload a model from phone or download from Hugging Face"
                        },
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = { onOpenHub(if (aiMode == StudioAiMode.CLOUD_HF) 0 else 1) },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("studio_browse_hf_button")
                ) {
                    Icon(Icons.Default.Cloud, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Hugging Face", fontSize = 11.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onUploadFromStorage,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("studio_upload_model_button")
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Upload Model", fontSize = 11.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }

            if (aiMode == StudioAiMode.CLOUD_HF) {
                if (cloudProvider == StudioCloudProvider.OPENAI_IMAGES) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("gpt-image-1", "dall-e-3").forEach { m ->
                            FilterChip(
                                selected = openAiImageModel == m,
                                onClick = { onOpenAiModelChange(m) },
                                label = { Text(m, fontSize = 11.sp, maxLines = 1) }
                            )
                        }
                    }
                } else if (cloudProvider == StudioCloudProvider.GEMINI_IMAGEN) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("imagen-3.0-generate-002", "imagen-3.0-fast-generate-001").forEach { m ->
                            FilterChip(
                                selected = geminiImageModel == m,
                                onClick = { onGeminiModelChange(m) },
                                label = { Text(if (m.contains("fast")) "Imagen 3 Fast" else "Imagen 3", fontSize = 11.sp) }
                            )
                        }
                    }
                }

                val currentKeyVal = when (cloudProvider) {
                    StudioCloudProvider.HUGGING_FACE -> hfToken
                    StudioCloudProvider.OPENAI_IMAGES -> openAiKeyOverride
                    StudioCloudProvider.GEMINI_IMAGEN -> geminiKeyOverride
                }
                val reuseNote = when {
                    cloudProvider == StudioCloudProvider.OPENAI_IMAGES && openAiKeyOverride.isBlank() && hasSettingsOpenAiKey ->
                        "Using your OpenAI key from Settings"
                    cloudProvider == StudioCloudProvider.GEMINI_IMAGEN && geminiKeyOverride.isBlank() && hasSettingsGeminiKey ->
                        "Using your Gemini key from Settings"
                    else -> cloudProvider.keyHint
                }
                OutlinedTextField(
                    value = currentKeyVal,
                    onValueChange = onTokenChange,
                    label = { Text("${cloudProvider.label} Key") },
                    placeholder = { Text(reuseNote) },
                    singleLine = true,
                    visualTransformation = if (tokenVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = onToggleTokenVisible) {
                            Icon(
                                imageVector = if (tokenVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (tokenVisible) "Hide token" else "Show token"
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_hf_token_input")
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = accentPalette.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Uploaded or downloaded .safetensors, .onnx, .gguf, .ckpt, and .tflite files are stored and header-checked locally. Offline image synthesis requires a native diffusion runtime (ONNX/NCNN/MNN); switch to Cloud AI to generate immediately.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 15.sp
                        )
                    }
                }
            }

            if (downloadProgress?.isDownloading == true) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Downloading ${downloadingLabel ?: "model"} · ${downloadProgress.speedText}",
                        fontSize = 11.sp,
                        color = accentPalette.primary
                    )
                    LinearProgressIndicator(
                        progress = { downloadProgress.progressFraction.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioParametersCard(
    assetType: StudioAssetType,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    guidanceScale: Float,
    onGuidanceChange: (Float) -> Unit,
    inferenceSteps: Int,
    onStepsChange: (Int) -> Unit,
    strength: Float,
    onStrengthChange: (Float) -> Unit,
    selectedWidth: Int,
    selectedHeight: Int,
    onSelectResolution: (Int, Int) -> Unit,
    seedText: String,
    onSeedChange: (String) -> Unit,
    onRandomSeed: () -> Unit,
    negativePrompt: String,
    onNegativePromptChange: (String) -> Unit,
    onResetDefaults: () -> Unit
) {
    val accentPalette = LocalAppAccentPalette.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() }
                    .padding(vertical = 4.dp)
                    .testTag("studio_params_header"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = accentPalette.primary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Model Parameters",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse parameters" else "Expand parameters"
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Resolution presets
                    Text(
                        text = "Resolution",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        assetType.resolutionPresets.forEach { (w, h) ->
                            val selected = selectedWidth == w && selectedHeight == h
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectResolution(w, h) },
                                label = { Text("${w}×${h}", fontSize = 11.5.sp, fontFamily = FontFamily.Monospace) }
                            )
                        }
                    }

                    // Guidance Scale
                    StudioSliderRow(
                        label = "Guidance Scale (CFG)",
                        valueLabel = String.format(Locale.US, "%.1f", guidanceScale),
                        value = guidanceScale,
                        range = 1.0f..15.0f,
                        onValueChange = onGuidanceChange,
                        testTag = "studio_guidance_slider"
                    )

                    // Inference Steps
                    StudioSliderRow(
                        label = "Inference Steps",
                        valueLabel = "$inferenceSteps",
                        value = inferenceSteps.toFloat(),
                        range = 1f..50f,
                        onValueChange = { onStepsChange(it.roundToInt().coerceIn(1, 50)) },
                        testTag = "studio_steps_slider"
                    )

                    // Strength
                    StudioSliderRow(
                        label = "Creativity / Strength",
                        valueLabel = String.format(Locale.US, "%.2f", strength),
                        value = strength,
                        range = 0.2f..1.0f,
                        onValueChange = onStrengthChange,
                        testTag = "studio_strength_slider"
                    )

                    // Seed input
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = seedText,
                            onValueChange = onSeedChange,
                            label = { Text("Seed (blank = random)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("studio_seed_input")
                        )
                        FilledTonalIconButton(
                            onClick = onRandomSeed,
                            modifier = Modifier.testTag("studio_random_seed_btn")
                        ) {
                            Icon(Icons.Default.Casino, contentDescription = "Randomize seed")
                        }
                    }

                    OutlinedTextField(
                        value = negativePrompt,
                        onValueChange = onNegativePromptChange,
                        label = { Text("Negative Prompt") },
                        minLines = 2,
                        maxLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_negative_prompt_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onResetDefaults,
                            modifier = Modifier.testTag("studio_reset_params_btn")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset Defaults", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    val accentPalette = LocalAppAccentPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = valueLabel,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = accentPalette.primary
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudioGallerySheet(
    items: List<StudioGalleryItem>,
    onSelectItem: (StudioGalleryItem) -> Unit,
    onDeleteItem: (StudioGalleryItem) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("studio_gallery_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.75f)
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Studio Gallery (${items.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close gallery")
                }
            }

            if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Generated icons and splash screens appear here.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(130.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(items, key = { it.id }) { item ->
                        val bmp = remember(item.filePath) {
                            runCatching { BitmapFactory.decodeFile(item.filePath)?.asImageBitmap() }.getOrNull()
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                            modifier = Modifier.clickable { onSelectItem(item) }
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = item.prompt,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteItem(item) },
                                        modifier = Modifier.align(Alignment.TopEnd)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete item",
                                            tint = Color.White,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                                                .padding(3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${item.assetType.label} · ${item.width}×${item.height}",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
