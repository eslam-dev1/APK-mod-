package com.example.apkgod.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apkgod.data.AccentColorOption
import com.example.apkgod.data.ApiKeyVerificationResult
import com.example.apkgod.data.ApkBuilder
import com.example.apkgod.data.ApkVerificationResult
import com.example.apkgod.data.AppThemeMode
import com.example.apkgod.data.BiometricSecretVault
import com.example.apkgod.data.BuildServerHealthResult
import com.example.apkgod.data.BundledToolchainFile
import com.example.apkgod.data.BundledToolchainManager
import com.example.apkgod.data.DeviceCapabilityProfile
import com.example.apkgod.data.DownloadProgress
import com.example.apkgod.data.EditorTheme
import com.example.apkgod.data.ToolchainExtractionResult
import com.example.apkgod.data.ToolchainFileCategory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import com.example.apkgod.data.LocalAiConstants
import com.example.apkgod.data.LocalInferenceTelemetry
import com.example.apkgod.data.LocalModelCatalog
import com.example.apkgod.data.DeviceMemoryProfile
import com.example.apkgod.data.LocalModelInfo
import com.example.apkgod.data.LowRamMode
import com.example.apkgod.data.MemoryStatus
import com.example.apkgod.data.ModelDiscoveryService
import com.example.apkgod.data.ProviderType
import com.example.apkgod.ui.theme.LocalAppAccentPalette
import com.example.apkgod.viewmodel.CompiledApkRecord
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

import androidx.compose.ui.graphics.vector.ImageVector

internal data class PromptTemplatePreset(
    val id: String,
    val title: String,
    val prompt: String,
    val icon: ImageVector
)

internal val PROMPT_TEMPLATES: List<PromptTemplatePreset> = listOf(
    PromptTemplatePreset(
        id = "explain_code",
        title = "Explain code",
        prompt = "Please explain the current code implementation, structure, and architecture of this project in detail.",
        icon = Icons.Default.Code
    ),
    PromptTemplatePreset(
        id = "find_bugs",
        title = "Find bugs",
        prompt = "Review the current project files carefully to identify any potential bugs, edge cases, nullability issues, or syntax errors.",
        icon = Icons.Default.Warning
    ),
    PromptTemplatePreset(
        id = "refactor",
        title = "Refactor",
        prompt = "Suggest and apply clean-code refactoring improvements, performance optimizations, and better structuring to the current codebase.",
        icon = Icons.Default.Build
    ),
    PromptTemplatePreset(
        id = "m3_polish",
        title = "Material 3 polish",
        prompt = "Use clean Material 3 styling, consistent 8dp spacing, accessible 48dp touch targets, and adaptive responsive layouts.",
        icon = Icons.Default.Palette
    ),
    PromptTemplatePreset(
        id = "error_handling",
        title = "Error handling",
        prompt = "Include thorough error handling, null-safety checks, loading and empty states, and graceful recovery across all actions.",
        icon = Icons.Default.VerifiedUser
    ),
    PromptTemplatePreset(
        id = "clean_arch",
        title = "Clean architecture",
        prompt = "Keep files modular and concise, separate UI from ViewModel state and data logic, and avoid duplicating components.",
        icon = Icons.Default.Tune
    )
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AiModelsSettingsPage(
    selectedProvider: ProviderType,
    onSelectProvider: (ProviderType) -> Unit,
    modelName: String,
    autoSelectModel: Boolean,
    curatedAndDiscoveredModels: List<String>,
    detectedForSelected: String?,
    isSelectedRefreshing: Boolean,
    selectedDiscoveryError: String?,
    onSelectModel: (String) -> Unit,
    onSelectAutoModel: (String) -> Unit,
    onManualModelNameChange: (String) -> Unit,
    onRefreshModels: () -> Unit,
    geminiKey: String,
    groqKey: String,
    openRouterKey: String,
    openAiKey: String,
    onProviderKeyChange: (ProviderType, String) -> Unit,
    validationStates: Map<ProviderType, ApiKeyVerificationResult>,
    onTestProviderKey: (ProviderType) -> Unit,
    backupApiKeys: Map<ProviderType, List<String>> = emptyMap(),
    backupValidationStates: Map<String, ApiKeyVerificationResult> = emptyMap(),
    onAddBackupKey: (ProviderType, String) -> Unit = { _, _ -> },
    onRemoveBackupKey: (ProviderType, String) -> Unit = { _, _ -> },
    onPromoteBackupKey: (ProviderType, String) -> Unit = { _, _ -> },
    onTestBackupKey: (ProviderType, String) -> Unit = { _, _ -> },
    temperature: Float,
    maxTokens: Int,
    topP: Float,
    onTemperatureChange: (Float) -> Unit,
    onMaxTokensChange: (Int) -> Unit,
    onTopPChange: (Float) -> Unit,
    onSliderCommit: () -> Unit,
    onAutoTuneParameters: () -> Unit,
    localModels: List<LocalModelInfo>,
    localModelPath: String,
    loadedModelName: String?,
    onSelectLocalModelPath: (String) -> Unit,
    onOpenLocalLlmPage: () -> Unit,
    onApplyPreset: (LlmPresetProfile) -> Unit,
    failoverPriorities: Map<ProviderType, List<String>>,
    onUpdatePriorities: (List<String>) -> Unit,
    customSystemInstructions: String = "",
    onCustomSystemInstructionsChange: (String) -> Unit = {},
    onClearCustomSystemInstructions: () -> Unit = {},
    expandAdvancedSignal: Int = 0,
    cardShadow: Dp,
    cardBorder: BorderStroke
) {
    val accentPalette = LocalAppAccentPalette.current
    val isVaultUnlocked by BiometricSecretVault.isVaultUnlocked.collectAsState()
    var showVaultAuthDialog by remember { mutableStateOf(false) }
    var modelDropdownExpanded by remember { mutableStateOf(false) }
    var localModelDropdownExpanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Primary Card: Single consolidated Provider selector + Model Picker + Active API Key
        SettingsSectionCard(
            title = "AI Provider & Models",
            cardShadow = cardShadow,
            cardBorder = cardBorder,
            icon = Icons.Default.AutoAwesome
        ) {
            LlmPresetProfileSwitcher(
                selectedProvider = selectedProvider,
                selectedModel = modelName,
                onApplyPreset = onApplyPreset
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            Text(
                text = "Active Provider",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProviderType.entries.forEach { provider ->
                    val isSelected = selectedProvider == provider
                    Surface(
                        onClick = { onSelectProvider(provider) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) {
                            accentPalette.primary.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) accentPalette.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("provider_option_${provider.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = accentPalette.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = provider.displayName,
                                fontSize = 12.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) accentPalette.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (selectedProvider != ProviderType.LOCAL) {
                // Unified Model Picker
                ExposedDropdownMenuBox(
                    expanded = modelDropdownExpanded,
                    onExpandedChange = { modelDropdownExpanded = !modelDropdownExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = modelName.ifBlank { selectedProvider.defaultModel },
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = {
                            Text(
                                if (autoSelectModel) "Active Model (Auto Best Free)" else "Active Model (Free Only)"
                            )
                        },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelDropdownExpanded)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = settingsFieldColors(accentPalette.primary),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("fetched_models_dropdown")
                    )

                    ExposedDropdownMenu(
                        expanded = modelDropdownExpanded,
                        onDismissRequest = { modelDropdownExpanded = false },
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        curatedAndDiscoveredModels.forEach { candidateModel ->
                            val isCurrent = !autoSelectModel && modelName == candidateModel
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = candidateModel,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    onSelectModel(candidateModel)
                                    modelDropdownExpanded = false
                                },
                                trailingIcon = {
                                    if (isCurrent) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Selected",
                                            tint = accentPalette.primary
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("fetched_model_option_$candidateModel")
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = "Auto-Select Best Model",
                                        color = accentPalette.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = detectedForSelected ?: selectedProvider.defaultModel,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            },
                            onClick = {
                                onSelectAutoModel(detectedForSelected ?: selectedProvider.defaultModel)
                                modelDropdownExpanded = false
                            },
                            trailingIcon = {
                                if (autoSelectModel) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Auto active",
                                        tint = accentPalette.primary
                                    )
                                }
                            },
                            modifier = Modifier.testTag("fetched_model_auto_option")
                        )
                    }
                }

                // Best Free Model Badge + Refresh Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accentPalette.primary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accentPalette.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("detected_model_badge")
                    ) {
                        Text(
                            text = if (!detectedForSelected.isNullOrBlank()) {
                                "Best Free: $detectedForSelected"
                            } else {
                                "Default Free: ${selectedProvider.defaultModel}"
                            },
                            color = accentPalette.primary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }

                    OutlinedButton(
                        onClick = onRefreshModels,
                        enabled = !isSelectedRefreshing,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("refresh_models_button")
                    ) {
                        if (isSelectedRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh Models",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isSelectedRefreshing) "Refreshing..." else "Refresh",
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                }

                if (!selectedDiscoveryError.isNullOrBlank()) {
                    Text(
                        text = selectedDiscoveryError,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp
                    )
                }

                ModelFailoverPriorityCard(
                    selectedProvider = selectedProvider,
                    curatedAndDiscoveredModels = curatedAndDiscoveredModels,
                    failoverPriorities = failoverPriorities,
                    currentModelName = modelName,
                    onUpdatePriorities = onUpdatePriorities
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                BiometricVaultStatusCard(
                    isVaultUnlocked = isVaultUnlocked,
                    onUnlock = { showVaultAuthDialog = true },
                    onLock = { BiometricSecretVault.lockVault() }
                )

                // Active Provider API Key & Test Button
                when (selectedProvider) {
                    ProviderType.GEMINI -> ApiKeyTextField(
                        value = geminiKey,
                        onValueChange = { onProviderKeyChange(ProviderType.GEMINI, it) },
                        label = "API Key (Gemini)",
                        placeholder = "AIza...",
                        onPasteAndValidate = { onTestProviderKey(ProviderType.GEMINI) },
                        isVaultUnlocked = isVaultUnlocked,
                        onRequestVaultUnlock = { showVaultAuthDialog = true },
                        testTagSuffix = "gemini",
                        modifier = Modifier.testTag("gemini_api_key_input")
                    )
                    ProviderType.GROQ -> ApiKeyTextField(
                        value = groqKey,
                        onValueChange = { onProviderKeyChange(ProviderType.GROQ, it) },
                        label = "API Key (Groq)",
                        placeholder = "gsk_...",
                        onPasteAndValidate = { onTestProviderKey(ProviderType.GROQ) },
                        isVaultUnlocked = isVaultUnlocked,
                        onRequestVaultUnlock = { showVaultAuthDialog = true },
                        testTagSuffix = "groq",
                        modifier = Modifier.testTag("groq_api_key_input")
                    )
                    ProviderType.OPENROUTER -> ApiKeyTextField(
                        value = openRouterKey,
                        onValueChange = { onProviderKeyChange(ProviderType.OPENROUTER, it) },
                        label = "API Key (OpenRouter)",
                        placeholder = "sk-or-v1-...",
                        onPasteAndValidate = { onTestProviderKey(ProviderType.OPENROUTER) },
                        isVaultUnlocked = isVaultUnlocked,
                        onRequestVaultUnlock = { showVaultAuthDialog = true },
                        testTagSuffix = "openrouter",
                        modifier = Modifier.testTag("openrouter_api_key_input")
                    )
                    ProviderType.OPENAI -> ApiKeyTextField(
                        value = openAiKey,
                        onValueChange = { onProviderKeyChange(ProviderType.OPENAI, it) },
                        label = "API Key (OpenAI)",
                        placeholder = "sk-...",
                        onPasteAndValidate = { onTestProviderKey(ProviderType.OPENAI) },
                        isVaultUnlocked = isVaultUnlocked,
                        onRequestVaultUnlock = { showVaultAuthDialog = true },
                        testTagSuffix = "openai",
                        modifier = Modifier.testTag("openai_api_key_input")
                    )
                    ProviderType.LOCAL -> Unit
                }

                val activeValidation = validationStates[selectedProvider] ?: ApiKeyVerificationResult.Idle

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onTestProviderKey(selectedProvider) },
                        enabled = activeValidation !is ApiKeyVerificationResult.Verifying,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("validate_api_key_button")
                    ) {
                        if (activeValidation is ApiKeyVerificationResult.Verifying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Pinging ${selectedProvider.displayName}...", fontSize = 12.5.sp, maxLines = 1)
                        } else {
                            Icon(
                                imageVector = Icons.Default.NetworkCheck,
                                contentDescription = null,
                                tint = accentPalette.primary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Verify Key (Network Ping)",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }

                ApiKeyVerificationBanner(
                    state = activeValidation,
                    provider = selectedProvider,
                    modifier = Modifier.testTag("api_key_validation_status")
                )

                val activePrimaryKey = when (selectedProvider) {
                    ProviderType.GEMINI -> geminiKey
                    ProviderType.GROQ -> groqKey
                    ProviderType.OPENROUTER -> openRouterKey
                    ProviderType.OPENAI -> openAiKey
                    ProviderType.LOCAL -> ""
                }
                BackupApiKeysSection(
                    provider = selectedProvider,
                    primaryKey = activePrimaryKey,
                    backupKeys = backupApiKeys[selectedProvider].orEmpty(),
                    isVaultUnlocked = isVaultUnlocked,
                    onRequestVaultUnlock = { showVaultAuthDialog = true },
                    backupValidationStates = backupValidationStates,
                    onAddBackupKey = { key -> onAddBackupKey(selectedProvider, key) },
                    onRemoveBackupKey = { key -> onRemoveBackupKey(selectedProvider, key) },
                    onPromoteBackupKey = { key -> onPromoteBackupKey(selectedProvider, key) },
                    onTestBackupKey = { key -> onTestBackupKey(selectedProvider, key) }
                )
            } else {
                // Local Provider selected
                val selectedFileName = localModelPath
                    .takeIf { it.isNotBlank() }
                    ?.substringAfterLast('/')
                    ?: loadedModelName
                    ?: if (localModels.isEmpty()) "No .gguf or .litertlm model yet" else localModels.first().name

                ExposedDropdownMenuBox(
                    expanded = localModelDropdownExpanded,
                    onExpandedChange = {
                        if (localModels.isNotEmpty()) {
                            localModelDropdownExpanded = !localModelDropdownExpanded
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = selectedFileName,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Active Local Model (GGUF / LiteRT-LM)") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = localModelDropdownExpanded)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = settingsFieldColors(accentPalette.primary),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("local_model_selector_dropdown")
                    )

                    if (localModels.isNotEmpty()) {
                        ExposedDropdownMenu(
                            expanded = localModelDropdownExpanded,
                            onDismissRequest = { localModelDropdownExpanded = false },
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            localModels.forEach { candidate ->
                                val isCurrent = localModelPath == candidate.file.absolutePath ||
                                    (localModelPath.isBlank() && candidate.isLoaded)
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = candidate.name,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontSize = 13.sp,
                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                            )
                                            Text(
                                                text = candidate.formattedSize,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 11.sp
                                            )
                                        }
                                    },
                                    onClick = {
                                        onSelectLocalModelPath(candidate.file.absolutePath)
                                        localModelDropdownExpanded = false
                                    },
                                    trailingIcon = {
                                        if (isCurrent) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected",
                                                tint = accentPalette.primary
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onOpenLocalLlmPage,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Memory,
                        contentDescription = null,
                        tint = accentPalette.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Manage Downloads & RAM in On-Device LLM", fontSize = 12.5.sp)
                }
            }
        }

        // Dedicated Card: Persistent Custom AI Instructions (System Instructions)
        SettingsSectionCard(
            title = "AI Instructions",
            cardShadow = cardShadow,
            cardBorder = cardBorder,
            icon = Icons.Default.Description
        ) {
            Text(
                text = "Custom rules, design aesthetic, and coding guidelines appended to every build & edit.",
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = customSystemInstructions,
                onValueChange = { onCustomSystemInstructionsChange(it.take(4000)) },
                label = { Text("System Instructions") },
                placeholder = {
                    Text(
                        "e.g. Always use Material 3 expressive styling, mobile-first layout, and complete error handling...",
                        fontSize = 12.5.sp
                    )
                },
                minLines = 3,
                maxLines = 7,
                shape = RoundedCornerShape(14.dp),
                colors = settingsFieldColors(accentPalette.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_ai_instructions_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${customSystemInstructions.trim().length} / 4000 chars",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (customSystemInstructions.isNotBlank()) {
                    TextButton(
                        onClick = onClearCustomSystemInstructions,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("settings_clear_ai_instructions_btn")
                    ) {
                        Text("Clear", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "PROMPT TEMPLATES",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = accentPalette.primary
            )
            Text(
                text = "Tap a template to add or remove it from your AI instructions.",
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_prompt_templates_row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PROMPT_TEMPLATES.forEach { template ->
                    val isApplied = customSystemInstructions.contains(template.prompt)
                    FilterChip(
                        selected = isApplied,
                        onClick = {
                            val updated = if (isApplied) {
                                customSystemInstructions
                                    .replace(template.prompt, "")
                                    .replace(Regex("\n{2,}"), "\n")
                                    .trim()
                            } else {
                                if (customSystemInstructions.isBlank()) {
                                    template.prompt
                                } else {
                                    "${customSystemInstructions.trimEnd()}\n${template.prompt}"
                                }.take(4000)
                            }
                            onCustomSystemInstructionsChange(updated)
                        },
                        label = {
                            Text(
                                text = template.title,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isApplied) Icons.Default.Check else template.icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accentPalette.primary.copy(alpha = 0.16f),
                            selectedLabelColor = accentPalette.primary,
                            selectedLeadingIconColor = accentPalette.primary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isApplied,
                            selectedBorderColor = accentPalette.primary.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_prompt_template_${template.id}")
                    )
                }
            }
        }

        // Collapsible Advanced Section: Sampling sliders, Manual model override, Inactive keys, Failover Simulator
        if (selectedProvider != ProviderType.LOCAL) {
            SettingsCollapsibleCard(
                title = "Parameters & Advanced",
                subtitle = "Temperature, tokens, manual model ID, other keys & failover test",
                icon = Icons.Default.Tune,
                initiallyExpanded = false,
                forceExpandSignal = expandAdvancedSignal,
                testTag = "ai_advanced_expander"
            ) {
                Button(
                    onClick = onAutoTuneParameters,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("auto_tune_parameters_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Auto-Optimize Parameters for Phone", fontSize = 12.5.sp)
                }

                val formattedTemp = if ((temperature * 10f).roundToInt() / 10f == temperature) {
                    String.format(Locale.US, "%.1f", temperature)
                } else {
                    String.format(Locale.US, "%.2f", temperature)
                }

                ParameterSliderRow(
                    label = "Temperature",
                    valueLabel = formattedTemp,
                    value = temperature,
                    valueRange = 0f..1f,
                    accentColor = accentPalette.primary,
                    onValueChange = { onTemperatureChange((it * 100f).roundToInt() / 100f) },
                    onValueChangeFinished = onSliderCommit,
                    testTag = "temperature_slider"
                )

                ParameterSliderRow(
                    label = "Max Tokens",
                    valueLabel = "$maxTokens",
                    value = maxTokens.toFloat(),
                    valueRange = 1024f..32768f,
                    steps = 30,
                    accentColor = accentPalette.primary,
                    onValueChange = { raw ->
                        onMaxTokensChange(((raw / 1024f).roundToInt() * 1024).coerceIn(1024, 32768))
                    },
                    onValueChangeFinished = onSliderCommit,
                    testTag = "max_tokens_slider"
                )

                ParameterSliderRow(
                    label = "Top P",
                    valueLabel = String.format(Locale.US, "%.2f", topP),
                    value = topP,
                    valueRange = 0f..1f,
                    accentColor = accentPalette.primary,
                    onValueChange = { onTopPChange((it * 100f).roundToInt() / 100f) },
                    onValueChangeFinished = onSliderCommit,
                    testTag = "top_p_slider"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                SettingsTextField(
                    value = modelName,
                    onValueChange = onManualModelNameChange,
                    label = if (autoSelectModel) "Free Model ID Override (Auto)" else "Free Model ID Override (Manual)",
                    placeholder = selectedProvider.defaultModel,
                    modifier = Modifier.testTag("model_name_input")
                )

                Text(
                    text = "Only free models run across providers. If the active model hits a quota limit, requests automatically move to the next eligible free model.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )

                // Other Provider Keys
                Text(
                    text = "Other Provider API Keys",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (selectedProvider != ProviderType.GEMINI) {
                    SecondaryProviderKeyCard(
                        provider = ProviderType.GEMINI,
                        apiKey = geminiKey,
                        placeholder = "AIza...",
                        verificationState = validationStates[ProviderType.GEMINI] ?: ApiKeyVerificationResult.Idle,
                        onKeyChange = { onProviderKeyChange(ProviderType.GEMINI, it) },
                        onTestPing = { onTestProviderKey(ProviderType.GEMINI) },
                        inputTestTag = "gemini_api_key_input",
                        isVaultUnlocked = isVaultUnlocked,
                        onRequestVaultUnlock = { showVaultAuthDialog = true }
                    )
                }
                if (selectedProvider != ProviderType.OPENROUTER) {
                    SecondaryProviderKeyCard(
                        provider = ProviderType.OPENROUTER,
                        apiKey = openRouterKey,
                        placeholder = "sk-or-v1-...",
                        verificationState = validationStates[ProviderType.OPENROUTER] ?: ApiKeyVerificationResult.Idle,
                        onKeyChange = { onProviderKeyChange(ProviderType.OPENROUTER, it) },
                        onTestPing = { onTestProviderKey(ProviderType.OPENROUTER) },
                        inputTestTag = "openrouter_api_key_input",
                        isVaultUnlocked = isVaultUnlocked,
                        onRequestVaultUnlock = { showVaultAuthDialog = true }
                    )
                }
                if (selectedProvider != ProviderType.GROQ) {
                    SecondaryProviderKeyCard(
                        provider = ProviderType.GROQ,
                        apiKey = groqKey,
                        placeholder = "gsk_...",
                        verificationState = validationStates[ProviderType.GROQ] ?: ApiKeyVerificationResult.Idle,
                        onKeyChange = { onProviderKeyChange(ProviderType.GROQ, it) },
                        onTestPing = { onTestProviderKey(ProviderType.GROQ) },
                        inputTestTag = "groq_api_key_input",
                        isVaultUnlocked = isVaultUnlocked,
                        onRequestVaultUnlock = { showVaultAuthDialog = true }
                    )
                }
                if (selectedProvider != ProviderType.OPENAI) {
                    SecondaryProviderKeyCard(
                        provider = ProviderType.OPENAI,
                        apiKey = openAiKey,
                        placeholder = "sk-...",
                        verificationState = validationStates[ProviderType.OPENAI] ?: ApiKeyVerificationResult.Idle,
                        onKeyChange = { onProviderKeyChange(ProviderType.OPENAI, it) },
                        onTestPing = { onTestProviderKey(ProviderType.OPENAI) },
                        inputTestTag = "openai_api_key_input",
                        isVaultUnlocked = isVaultUnlocked,
                        onRequestVaultUnlock = { showVaultAuthDialog = true }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            CustomColorCreatorCard()
        }
    }

    if (showVaultAuthDialog) {
        BiometricVaultAuthDialog(
            onConfirmUnlock = {
                BiometricSecretVault.unlockVault()
                showVaultAuthDialog = false
            },
            onDismiss = { showVaultAuthDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppearanceSettingsPage(
    themeMode: AppThemeMode,
    accentColor: AccentColorOption,
    editorTheme: EditorTheme,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onAccentColorChange: (AccentColorOption) -> Unit,
    onEditorThemeChange: (EditorTheme) -> Unit,
    cardShadow: Dp,
    cardBorder: BorderStroke
) {
    val accentPalette = LocalAppAccentPalette.current
    val adaptiveSpec = LocalAdaptiveDisplaySpec.current
    var editorThemeDropdownExpanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsSectionCard(
            title = "App Theme & Accent",
            cardShadow = cardShadow,
            cardBorder = cardBorder,
            icon = Icons.Default.Palette
        ) {
            Text(
                text = "Theme Mode",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("theme_mode_selector")
            ) {
                AppThemeMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = themeMode == mode,
                        onClick = { onThemeModeChange(mode) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = AppThemeMode.entries.size
                        ),
                        modifier = Modifier.testTag("theme_mode_${mode.id}")
                    ) {
                        Text(
                            text = mode.displayName,
                            fontSize = if (adaptiveSpec.isNarrowPhone) 12.sp else 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Accent Color",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = accentColor.displayName,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AccentColorOption.entries.forEach { option ->
                        val dotColor = Color(option.primaryHex)
                        val isSelected = accentColor == option
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            width = 2.5.dp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            shape = CircleShape
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { onAccentColorChange(option) }
                                .testTag("accent_color_${option.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "${option.displayName} selected",
                                    tint = if (option.darkTextOnPrimary) Color(0xFF111111) else Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        SettingsSectionCard(
            title = "Code Editor Scheme",
            cardShadow = cardShadow,
            cardBorder = cardBorder,
            icon = Icons.Default.Code
        ) {
            ExposedDropdownMenuBox(
                expanded = editorThemeDropdownExpanded,
                onExpandedChange = { editorThemeDropdownExpanded = !editorThemeDropdownExpanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = "${editorTheme.displayName} (${editorTheme.modeLabel})",
                    onValueChange = {},
                    readOnly = true,
                    singleLine = true,
                    label = { Text("Syntax Highlighting Theme") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = editorThemeDropdownExpanded)
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = settingsFieldColors(accentPalette.primary),
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("settings_editor_theme_dropdown")
                )

                ExposedDropdownMenu(
                    expanded = editorThemeDropdownExpanded,
                    onDismissRequest = { editorThemeDropdownExpanded = false },
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    EditorTheme.entries.forEach { schemeOption ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = schemeOption.displayName,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "${schemeOption.modeLabel} · ${schemeOption.subtitle}",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                }
                            },
                            onClick = {
                                editorThemeDropdownExpanded = false
                                onEditorThemeChange(schemeOption)
                            },
                            trailingIcon = {
                                if (schemeOption == editorTheme) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = accentPalette.primary
                                    )
                                }
                            },
                            modifier = Modifier.testTag("settings_editor_theme_${schemeOption.id}")
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BuildStorageSettingsPage(
    autoSaveEnabled: Boolean,
    onAutoSaveChange: (Boolean) -> Unit,
    autoApplyAiChanges: Boolean,
    onAutoApplyAiChangesChange: (Boolean) -> Unit,
    buildNotificationsEnabled: Boolean,
    onBuildNotificationsChange: (Boolean) -> Unit,
    lowRamMode: LowRamMode,
    onLowRamModeChange: (LowRamMode) -> Unit,
    localBuildServerUrl: String,
    onLocalBuildServerUrlChange: (String) -> Unit,
    onImportZipClick: () -> Unit,
    onImportGithubClick: () -> Unit,
    lastCompiledApk: CompiledApkRecord?,
    installedApkInfo: Triple<File, String, ApkVerificationResult>?,
    exportBusy: Boolean,
    apkExportStatus: String?,
    onExportCompiledToDownloads: (CompiledApkRecord) -> Unit,
    onExportCompiledSaveAs: (CompiledApkRecord) -> Unit,
    onExportInstalledToDownloads: (File, String) -> Unit,
    onExportInstalledSaveAs: (File, String) -> Unit,
    onPlantToolchainFiles: () -> String,
    expandAdvancedSignal: Int = 0,
    cardShadow: Dp,
    cardBorder: BorderStroke
) {
    val accentPalette = LocalAppAccentPalette.current
    val adaptiveSpec = LocalAdaptiveDisplaySpec.current
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var isCheckingHealth by remember { mutableStateOf(false) }
    var serverHealthResult by remember { mutableStateOf<BuildServerHealthResult?>(null) }
    var termuxClipboardNotice by remember { mutableStateOf<String?>(null) }
    val bundledFiles = remember { BundledToolchainManager.inspectBundledFiles() }
    var isExtractingToolchain by remember { mutableStateOf(false) }
    var extractionResult by remember { mutableStateOf<ToolchainExtractionResult?>(null) }
    var toolchainStatusNotice by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsSectionCard(
            title = "Build Runner & Notifications",
            cardShadow = cardShadow,
            cardBorder = cardBorder,
            icon = Icons.Default.Build
        ) {
            SettingsToggleRow(
                title = "Auto Save Workspace",
                subtitle = "Automatically persist edited code files to storage",
                checked = autoSaveEnabled,
                onCheckedChange = onAutoSaveChange,
                testTag = "auto_save_switch"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            SettingsToggleRow(
                title = "Auto-Apply AI Code",
                subtitle = "Apply AI updates immediately with instant checkpoints instead of pausing on diff modal",
                checked = autoApplyAiChanges,
                onCheckedChange = onAutoApplyAiChangesChange,
                testTag = "auto_apply_ai_switch"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            SettingsToggleRow(
                title = "Build Notifications",
                subtitle = "Notify when APK build finishes or fails",
                checked = buildNotificationsEnabled,
                onCheckedChange = onBuildNotificationsChange,
                testTag = "build_notifications_switch"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Low-RAM Mode",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val effectiveLowRam = when (lowRamMode) {
                    LowRamMode.AUTO -> DeviceMemoryProfile.detectedLowRamDevice
                    LowRamMode.ON -> true
                    LowRamMode.OFF -> false
                }
                Text(
                    text = if (effectiveLowRam) {
                        "Active: tighter caches, ${DeviceMemoryProfile.buildLogCap(true)} log lines, ${DeviceMemoryProfile.editorUndoLimit(true)} undo steps."
                    } else {
                        "Standard: full syntax highlight window, ${DeviceMemoryProfile.buildLogCap(false)} log lines, ${DeviceMemoryProfile.editorUndoLimit(false)} undo steps."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LowRamMode.entries.forEach { mode ->
                        FilterChip(
                            selected = lowRamMode == mode,
                            onClick = { onLowRamModeChange(mode) },
                            label = {
                                Text(
                                    text = if (mode == LowRamMode.AUTO) {
                                        "Auto (${if (DeviceMemoryProfile.detectedLowRamDevice) "Low" else "Std"})"
                                    } else {
                                        mode.displayName
                                    }
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("low_ram_mode_chip_${mode.id}")
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            SettingsTextField(
                value = localBuildServerUrl,
                onValueChange = {
                    serverHealthResult = null
                    onLocalBuildServerUrlChange(it)
                },
                label = "Remote / Termux Build Server URL",
                placeholder = ApkBuilder.TERMUX_DEFAULT_BUILD_URL,
                modifier = Modifier.testTag("local_build_server_url_input")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = localBuildServerUrl.trim() == ApkBuilder.TERMUX_DEFAULT_BUILD_URL,
                    onClick = {
                        serverHealthResult = null
                        onLocalBuildServerUrlChange(ApkBuilder.TERMUX_DEFAULT_BUILD_URL)
                    },
                    label = { Text("Termux Local (127.0.0.1:8080)", fontSize = 12.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Terminal,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("preset_termux_server_chip")
                )
                FilterChip(
                    selected = localBuildServerUrl.trim() == ApkBuilder.EMULATOR_DEFAULT_BUILD_URL,
                    onClick = {
                        serverHealthResult = null
                        onLocalBuildServerUrlChange(ApkBuilder.EMULATOR_DEFAULT_BUILD_URL)
                    },
                    label = { Text("Host (10.0.2.2:8080)", fontSize = 12.sp) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("preset_emulator_server_chip")
                )
                if (localBuildServerUrl.isNotBlank()) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            serverHealthResult = null
                            onLocalBuildServerUrlChange("")
                        },
                        label = { Text("Clear (On-Device)", fontSize = 12.sp) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("preset_clear_server_chip")
                    )
                }
            }

            if (localBuildServerUrl.isBlank()) {
                Text(
                    text = "Background Gradle Task Runner is active — builds signed .apk directly on device.",
                    fontSize = 12.sp,
                    color = accentPalette.primary,
                    modifier = Modifier.testTag("build_server_url_disabled_hint")
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("termux_server_setup_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Terminal,
                            contentDescription = null,
                            tint = accentPalette.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Termux Local APK Server (ARM64)",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Compiles exported Compose & WebView projects in Termux on this phone with automatic ARM64 aapt2 override (-Pandroid.aapt2FromMavenOverride) and -Xmx1536m memory limits.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedButton(
                        onClick = {
                            if (!isCheckingHealth && localBuildServerUrl.isNotBlank()) {
                                isCheckingHealth = true
                                coroutineScope.launch {
                                    serverHealthResult = ApkBuilder.checkBuildServerHealth(localBuildServerUrl)
                                    isCheckingHealth = false
                                }
                            }
                        },
                        enabled = localBuildServerUrl.isNotBlank() && !isCheckingHealth,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("test_build_server_btn")
                    ) {
                        if (isCheckingHealth) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.NetworkCheck,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = accentPalette.primary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isCheckingHealth) "Checking /health..." else "Test Build Server Connection",
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    serverHealthResult?.let { health ->
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("build_server_health_status")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = if (health.reachable) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (health.reachable) accentPalette.primary else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = health.message,
                                    fontSize = 12.sp,
                                    color = if (health.reachable) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                                )
                            }
                            TermuxDiagnosticsSummary(
                                health = health,
                                onCopyCommand = { cmd, notice ->
                                    clipboardManager.setText(AnnotatedString(cmd))
                                    termuxClipboardNotice = notice
                                }
                            )
                        }
                    }

                    ResponsiveAdaptiveRowColumn(
                        shouldStack = adaptiveSpec.stackCompactControls,
                        spacing = 8.dp,
                        first = { btnMod ->
                            OutlinedButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(ApkBuilder.TERMUX_SETUP_SCRIPT))
                                    termuxClipboardNotice = "Copied setup-termux-server.sh — save & run in Termux, then tap Termux Local (127.0.0.1:8080)."
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = btnMod
                                    .heightIn(min = 48.dp)
                                    .testTag("copy_termux_setup_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = accentPalette.primary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy Termux Setup", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        },
                        second = { btnMod ->
                            OutlinedButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(ApkBuilder.BUILD_SERVER_PYTHON_SCRIPT))
                                    termuxClipboardNotice = "Copied Termux/ARM64 server.py — run with: python3 server.py"
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = btnMod
                                    .heightIn(min = 48.dp)
                                    .testTag("copy_termux_server_py_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Code,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = accentPalette.primary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy server.py", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    )

                    if (!termuxClipboardNotice.isNullOrBlank()) {
                        Text(
                            text = termuxClipboardNotice.orEmpty(),
                            fontSize = 12.sp,
                            color = accentPalette.primary,
                            modifier = Modifier.testTag("termux_clipboard_notice")
                        )
                    }
                }
            }
        }

        SettingsSectionCard(
            title = "Embedded Gradle & SDK Files",
            cardShadow = cardShadow,
            cardBorder = cardBorder,
            icon = Icons.Default.FolderOpen
        ) {
            EmbeddedToolchainSection(
                bundledFiles = bundledFiles,
                isExtracting = isExtractingToolchain,
                extractionResult = extractionResult,
                statusNotice = toolchainStatusNotice,
                onExtractToStorage = {
                    if (!isExtractingToolchain) {
                        isExtractingToolchain = true
                        coroutineScope.launch {
                            val targetDir = File(context.filesDir, BundledToolchainManager.INTERNAL_EXTRACT_FOLDER)
                            val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                BundledToolchainManager.extractToolchainToDir(targetDir)
                            }
                            extractionResult = res
                            toolchainStatusNotice = if (res.success) {
                                "Extracted ${res.fileCount} files (${ProjectExportHelper.formatByteSize(res.totalBytes.toInt())}) to app storage."
                            } else {
                                res.errorMessage ?: "Extraction failed."
                            }
                            isExtractingToolchain = false
                        }
                    }
                },
                onPlantInProject = {
                    toolchainStatusNotice = onPlantToolchainFiles()
                }
            )
        }

        SettingsSectionCard(
            title = "Workspace Import & Project APK",
            cardShadow = cardShadow,
            cardBorder = cardBorder,
            icon = Icons.Default.VerifiedUser
        ) {
            ResponsiveAdaptiveRowColumn(
                shouldStack = adaptiveSpec.stackCompactControls,
                spacing = 10.dp,
                first = { btnMod ->
                    OutlinedButton(
                        onClick = onImportZipClick,
                        shape = RoundedCornerShape(14.dp),
                        modifier = btnMod
                            .heightIn(min = 48.dp)
                            .testTag("import_zip_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = accentPalette.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import ZIP", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                second = { btnMod ->
                    OutlinedButton(
                        onClick = onImportGithubClick,
                        shape = RoundedCornerShape(14.dp),
                        modifier = btnMod
                            .heightIn(min = 48.dp)
                            .testTag("import_github_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = accentPalette.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import GitHub", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_apk_export_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Compiled Project APK",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )

                    if (lastCompiledApk != null) {
                        Text(
                            text = "${lastCompiledApk.fileName} (${ProjectExportHelper.formatByteSizeLong(lastCompiledApk.verification.sizeBytes)} · SHA ${lastCompiledApk.verification.sha256Short})",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                        ResponsiveAdaptiveRowColumn(
                            shouldStack = adaptiveSpec.stackCompactControls,
                            spacing = 8.dp,
                            first = { btnMod ->
                                Button(
                                    onClick = { onExportCompiledToDownloads(lastCompiledApk) },
                                    enabled = !exportBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = btnMod
                                        .heightIn(min = 48.dp)
                                        .testTag("export_compiled_apk_downloads_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (exportBusy) "Exporting..." else "Save Project APK",
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            second = { btnMod ->
                                OutlinedButton(
                                    onClick = { onExportCompiledSaveAs(lastCompiledApk) },
                                    enabled = !exportBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = btnMod
                                        .heightIn(min = 48.dp)
                                        .testTag("export_compiled_apk_folder_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FolderOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = accentPalette.primary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save As...", fontSize = 12.sp, maxLines = 1)
                                }
                            }
                        )
                    } else {
                        Text(
                            text = "No compiled project APK available in this session yet. Build your project from the Preview or Code tab first.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }

                    if (!apkExportStatus.isNullOrBlank()) {
                        Text(
                            text = apkExportStatus,
                            color = accentPalette.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.testTag("settings_apk_export_status")
                        )
                    }
                }
            }
        }

        // Collapsible Diagnostics & Base APK Export
        SettingsCollapsibleCard(
            title = "Advanced Storage & Base APK",
            subtitle = "Local storage profile and Base IDE APK export",
            icon = Icons.Default.Storage,
            initiallyExpanded = false,
            forceExpandSignal = expandAdvancedSignal,
            testTag = "build_advanced_expander"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = accentPalette.softBox,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = accentPalette.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Local Device Profile",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Room database & local project files stored securely on device",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (installedApkInfo != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                val (apkFile, fileName, verification) = installedApkInfo
                Text(
                    text = "Base IDE APK: $fileName (${ProjectExportHelper.formatByteSizeLong(verification.sizeBytes)})",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
                ResponsiveAdaptiveRowColumn(
                    shouldStack = adaptiveSpec.stackCompactControls,
                    spacing = 8.dp,
                    first = { btnMod ->
                        OutlinedButton(
                            onClick = { onExportInstalledToDownloads(apkFile, fileName) },
                            enabled = !exportBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = btnMod
                                .heightIn(min = 48.dp)
                                .testTag("export_installed_apk_downloads_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = accentPalette.primary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Base APK", fontSize = 12.sp, maxLines = 1)
                        }
                    },
                    second = { btnMod ->
                        OutlinedButton(
                            onClick = { onExportInstalledSaveAs(apkFile, fileName) },
                            enabled = !exportBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = btnMod
                                .heightIn(min = 48.dp)
                                .testTag("export_installed_apk_folder_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = accentPalette.primary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Choose Folder...", fontSize = 12.sp, maxLines = 1)
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmbeddedToolchainSection(
    bundledFiles: List<BundledToolchainFile>,
    isExtracting: Boolean,
    extractionResult: ToolchainExtractionResult?,
    statusNotice: String?,
    onExtractToStorage: () -> Unit,
    onPlantInProject: () -> Unit
) {
    val accentPalette = LocalAppAccentPalette.current
    val adaptiveSpec = LocalAdaptiveDisplaySpec.current
    var showFileList by remember { mutableStateOf(false) }

    val availableCount = remember(bundledFiles) { bundledFiles.count { it.isAvailable } }
    val totalBytes = remember(bundledFiles) { bundledFiles.sumOf { it.sizeBytes } }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("embedded_toolchain_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = if (availableCount == bundledFiles.size) accentPalette.primary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$availableCount / ${bundledFiles.size} files embedded (${ProjectExportHelper.formatByteSize(totalBytes.toInt())})",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Gradle ${BundledToolchainManager.GRADLE_VERSION} • AGP ${BundledToolchainManager.AGP_VERSION} • Kotlin ${BundledToolchainManager.KOTLIN_VERSION} • SDK ${BundledToolchainManager.COMPILE_SDK}",
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ToolchainFileCategory.entries.forEach { cat ->
                    val count = bundledFiles.count { it.spec.category == cat && it.isAvailable }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentPalette.primary.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, accentPalette.primary.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "${cat.label}: $count",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accentPalette.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = "Gradle wrapper, Kotlin DSL build scripts, version catalog, ProGuard rules, and Android SDK config manifests are planted inside this app and auto-bundled into exports. Full SDK compiler binaries (aapt2, d8, javac, platforms) are multi-GB and cannot run inside an Android APK, so compile via Termux, GitHub Actions, or Android Studio.",
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )

            ResponsiveAdaptiveRowColumn(
                shouldStack = adaptiveSpec.stackCompactControls,
                spacing = 8.dp,
                first = { btnMod ->
                    Button(
                        onClick = onPlantInProject,
                        shape = RoundedCornerShape(12.dp),
                        modifier = btnMod
                            .heightIn(min = 48.dp)
                            .testTag("plant_toolchain_in_project_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Plant in Project", fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                second = { btnMod ->
                    OutlinedButton(
                        onClick = onExtractToStorage,
                        enabled = !isExtracting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = btnMod
                            .heightIn(min = 48.dp)
                            .testTag("extract_toolchain_storage_btn")
                    ) {
                        if (isExtracting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = accentPalette.primary
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isExtracting) "Extracting..." else "Extract to Storage",
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            )

            TextButton(
                onClick = { showFileList = !showFileList },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("toggle_embedded_files_list_btn")
            ) {
                Text(
                    text = if (showFileList) "Hide Embedded File List" else "Inspect All ${bundledFiles.size} Embedded Files",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (showFileList) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }

            if (showFileList) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("embedded_toolchain_file_list")
                ) {
                    bundledFiles.forEach { entry ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (entry.isAvailable) Icons.Default.Description else Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (entry.isAvailable) accentPalette.primary else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.spec.targetPath,
                                        fontSize = 11.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = entry.spec.description,
                                        fontSize = 10.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = if (entry.isAvailable) ProjectExportHelper.formatByteSize(entry.sizeBytes.toInt()) else "Missing",
                                    fontSize = 10.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (entry.isAvailable) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            if (!statusNotice.isNullOrBlank()) {
                Text(
                    text = statusNotice,
                    fontSize = 12.sp,
                    color = accentPalette.primary,
                    modifier = Modifier.testTag("embedded_toolchain_notice")
                )
            }

            extractionResult?.takeIf { it.success }?.let { res ->
                Text(
                    text = "Saved to: ${res.directoryPath}",
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("embedded_toolchain_path")
                )
            }
        }
    }
}

@Composable
internal fun LocalLlmSettingsPage(
    memoryStatus: MemoryStatus?,
    localModels: List<LocalModelInfo>,
    localModelPath: String,
    isModelLoaded: Boolean,
    loadedModelName: String?,
    isLoadingModel: Boolean,
    downloadState: DownloadProgress?,
    onLoadSelectedOrFirst: () -> Unit,
    onUnloadModel: () -> Unit,
    onDownloadRecommended: () -> Unit,
    onCancelDownload: () -> Unit,
    onPickGgufFile: () -> Unit,
    onLoadSpecificModel: (String) -> Unit,
    onDeleteModel: (File) -> Unit,
    cardShadow: Dp,
    cardBorder: BorderStroke,
    inferenceTelemetry: LocalInferenceTelemetry = LocalInferenceTelemetry(),
    deviceProfile: DeviceCapabilityProfile? = null,
    onDownloadFromUrl: (() -> Unit)? = null
) {
    val accentPalette = LocalAppAccentPalette.current
    val adaptiveSpec = LocalAdaptiveDisplaySpec.current

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsSectionCard(
            title = "Local Models (On-Device LLM)",
            cardShadow = cardShadow,
            cardBorder = cardBorder,
            icon = Icons.Default.Memory,
            titleModifier = Modifier.testTag("local_models_section_header")
        ) {
            if (memoryStatus != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (memoryStatus.thresholdWarning) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(
                        1.dp,
                        if (memoryStatus.thresholdWarning) {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_ram_status_card")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Android,
                                contentDescription = null,
                                tint = if (memoryStatus.thresholdWarning) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    accentPalette.primary
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Available RAM: ${memoryStatus.availMemGb} GB / ${(memoryStatus.totalMemBytes / (1024 * 1024 * 1024))} GB",
                                color = if (memoryStatus.thresholdWarning) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                        Text(
                            text = buildString {
                                if (deviceProfile != null) {
                                    append("${deviceProfile.deviceLabel} (${deviceProfile.primaryAbi}, ${deviceProfile.tier.label}) · ")
                                }
                                append(
                                    if (memoryStatus.thresholdWarning) {
                                        "Less than 4GB free RAM detected. Prefer 0.5B-1.5B compact models."
                                    } else {
                                        "Catalog automatically tailors models to your device hardware."
                                    }
                                )
                            },
                            color = if (memoryStatus.thresholdWarning) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontSize = 11.sp
                        )
                    }
                }
            }

            if (inferenceTelemetry.isInferring || inferenceTelemetry.processPssMb > 0 || inferenceTelemetry.averageTokensPerSec > 0f) {
                val activeSpeed = when {
                    inferenceTelemetry.isInferring && inferenceTelemetry.instantTokensPerSec > 0f -> inferenceTelemetry.instantTokensPerSec
                    inferenceTelemetry.averageTokensPerSec > 0f -> inferenceTelemetry.averageTokensPerSec
                    else -> 0f
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(
                        1.dp,
                        if (inferenceTelemetry.isInferring) Color(0xFF10B981).copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_local_telemetry_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = buildString {
                                append(if (inferenceTelemetry.isInferring) "LIVE " else "Telemetry ")
                                if (activeSpeed > 0f) {
                                    append(String.format(Locale.US, "%.1f tok/s", activeSpeed))
                                } else {
                                    append("-- tok/s")
                                }
                                if (inferenceTelemetry.tokensGenerated > 0) {
                                    append(" · ${inferenceTelemetry.tokensGenerated} tok")
                                }
                            },
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            color = if (inferenceTelemetry.isInferring) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (inferenceTelemetry.processPssMb > 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "PSS ${inferenceTelemetry.processPssMb}M · Nat ${inferenceTelemetry.nativeHeapAllocatedMb}M",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = accentPalette.primary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(
                    1.dp,
                    if (isModelLoaded) accentPalette.primary else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val ramStatusInfo: @Composable (Modifier) -> Unit = { infoModifier ->
                        Column(modifier = infoModifier) {
                            Text(
                                text = if (isModelLoaded) {
                                    "Loaded in RAM: ${loadedModelName ?: "Active Model"}"
                                } else {
                                    "No Model Loaded in RAM"
                                },
                                color = if (isModelLoaded) accentPalette.primary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isModelLoaded) {
                                    "Ready for offline on-device chat & code generation"
                                } else {
                                    "Select or download a .gguf or .litertlm model below"
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                    }

                    val ramActionButton: @Composable (Modifier) -> Unit = { actionModifier ->
                        if (isModelLoaded) {
                            OutlinedButton(
                                onClick = onUnloadModel,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                modifier = actionModifier
                                    .heightIn(min = 48.dp)
                                    .testTag("unload_model_button")
                            ) {
                                Text("Unload", fontSize = 12.sp, maxLines = 1)
                            }
                        } else {
                            Button(
                                onClick = onLoadSelectedOrFirst,
                                enabled = !isLoadingModel && (localModels.isNotEmpty() || localModelPath.isNotBlank()),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = actionModifier
                                    .heightIn(min = 48.dp)
                                    .testTag("load_selected_model_button")
                            ) {
                                if (isLoadingModel) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = accentPalette.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Loading...", fontSize = 12.sp, maxLines = 1)
                                } else {
                                    Text("Load Model", fontSize = 12.sp, maxLines = 1)
                                }
                            }
                        }
                    }

                    if (adaptiveSpec.stackCompactControls) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ramStatusInfo(Modifier.fillMaxWidth())
                            ramActionButton(Modifier.fillMaxWidth())
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ramStatusInfo(Modifier.weight(1f))
                            ramActionButton(Modifier)
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column {
                        Text(
                            text = LocalAiConstants.RECOMMENDED_MODEL_DISPLAY_NAME,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Size: ${LocalAiConstants.RECOMMENDED_MODEL_ESTIMATED_SIZE} · Qwen 1.5B Code Instructor",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }

                    if (downloadState != null && downloadState.isDownloading) {
                        val animatedFraction by animateFloatAsState(
                            targetValue = downloadState.progressFraction.coerceIn(0f, 1f),
                            animationSpec = tween(durationMillis = 220),
                            label = "settings_download_progress"
                        )
                        val pct = (animatedFraction * 100f).roundToInt().coerceIn(0, 100)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = buildString {
                                        append(downloadState.activeFileName ?: "Model Download")
                                        if (downloadState.isBackgroundServiceActive) append(" · BG Service")
                                    },
                                    color = accentPalette.primary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (downloadState.totalBytes > 0L) {
                                    Text(
                                        text = "$pct%",
                                        color = accentPalette.primary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                            if (downloadState.totalBytes > 0L) {
                                LinearProgressIndicator(
                                    progress = { animatedFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .testTag("settings_download_progress_bar"),
                                    color = accentPalette.primary
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .testTag("settings_download_progress_bar"),
                                    color = accentPalette.primary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val sizeStr = if (downloadState.totalBytes > 0L) {
                                    "${LocalModelCatalog.formatBytes(downloadState.downloadedBytes)} / ${LocalModelCatalog.formatBytes(downloadState.totalBytes)}"
                                } else {
                                    LocalModelCatalog.formatBytes(downloadState.downloadedBytes)
                                }
                                val speedEta = listOf(downloadState.speedText, downloadState.etaText)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                Text(
                                    text = if (speedEta.isNotBlank()) "$sizeStr · $speedEta" else sizeStr,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = onCancelDownload,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Cancel", color = MaterialTheme.colorScheme.error, fontSize = 12.sp, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    } else {
                        Button(
                            onClick = onDownloadRecommended,
                            enabled = !isLoadingModel,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("download_recommended_model_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Download Recommended Model", fontSize = 13.sp)
                        }
                    }

                    val downloadError = downloadState?.error
                    if (!downloadError.isNullOrBlank()) {
                        Text(
                            text = downloadError,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onPickGgufFile,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("pick_gguf_file_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = accentPalette.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Pick .gguf or .litertlm File from Device Storage",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp
                )
            }

            if (onDownloadFromUrl != null) {
                OutlinedButton(
                    onClick = onDownloadFromUrl,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_direct_link_download_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Link,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = accentPalette.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Download from Direct Link (.gguf / .litertlm)",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp
                    )
                }
            }

            if (localModels.isNotEmpty()) {
                Text(
                    text = "Stored Local Models (${localModels.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    localModels.forEach { modelInfo ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                1.dp,
                                if (modelInfo.isLoaded) accentPalette.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = modelInfo.name,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${modelInfo.format.label} · ${modelInfo.formattedSize} · ${modelInfo.quantization}",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (modelInfo.isLoaded) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = accentPalette.primary.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = "LOADED",
                                                color = accentPalette.primary,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                            )
                                        }
                                    } else {
                                        TextButton(
                                            onClick = { onLoadSpecificModel(modelInfo.file.absolutePath) },
                                            enabled = !isLoadingModel,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("load_model_${modelInfo.name}")
                                        ) {
                                            Text(
                                                "Load",
                                                color = accentPalette.primary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onDeleteModel(modelInfo.file) },
                                        enabled = !isLoadingModel,
                                        modifier = Modifier.testTag("delete_model_${modelInfo.name}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete ${modelInfo.name}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ModelFailoverPriorityCard(
    selectedProvider: ProviderType,
    curatedAndDiscoveredModels: List<String>,
    failoverPriorities: Map<ProviderType, List<String>>,
    currentModelName: String,
    onUpdatePriorities: (List<String>) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val accentPalette = LocalAppAccentPalette.current
    val customOrder = failoverPriorities[selectedProvider].orEmpty()
    val sequence = remember(curatedAndDiscoveredModels, customOrder) {
        val merged = (customOrder + curatedAndDiscoveredModels).distinct()
        ModelDiscoveryService.filterFreeModels(selectedProvider, merged)
    }

    if (sequence.size > 1) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Free Model Failover Sequence",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Drag or use arrows to prioritize fallback order. Triggers automatically on rate limits (HTTP 429).",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        lineHeight = 15.sp
                    )
                }
                if (customOrder.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onUpdatePriorities(emptyList())
                        },
                        modifier = Modifier.testTag("reset_failover_priority_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset", fontSize = 11.sp, maxLines = 1, softWrap = false)
                    }
                }
            }

            sequence.forEachIndexed { index, modelId ->
                val isCurrent = modelId.equals(currentModelName, ignoreCase = true)
                val ordinalLabel = when (index) {
                    0 -> "1st · Primary"
                    1 -> "2nd · Fallback"
                    2 -> "3rd · Fallback"
                    else -> "${index + 1}th · Fallback"
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isCurrent) {
                        accentPalette.primary.copy(alpha = 0.12f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isCurrent) accentPalette.primary.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("failover_priority_item_$modelId")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DragHandle,
                                contentDescription = "Reorder handle",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(20.dp)
                                    .pointerInput(sequence) {
                                        detectVerticalDragGestures(
                                            onDragStart = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                                            onVerticalDrag = { change, dragAmount ->
                                                change.consume()
                                                val targetIndex = if (dragAmount > 0) index + 1 else index - 1
                                                if (targetIndex in sequence.indices) {
                                                    val mutable = sequence.toMutableList()
                                                    val item = mutable.removeAt(index)
                                                    mutable.add(targetIndex, item)
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    onUpdatePriorities(mutable)
                                                }
                                            }
                                        )
                                    }
                            )

                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isCurrent) accentPalette.primary.copy(alpha = 0.2f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = ordinalLabel,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCurrent) accentPalette.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                                if (isCurrent) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = accentPalette.primary
                                    ) {
                                        Text(
                                            text = "CURRENT",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.surface,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        if (index > 0) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            val mutable = sequence.toMutableList()
                                            val item = mutable.removeAt(index)
                                            mutable.add(index - 1, item)
                                            onUpdatePriorities(mutable)
                                        }
                                    },
                                    enabled = index > 0,
                                    modifier = Modifier.testTag("move_up_$modelId")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowUp,
                                        contentDescription = "Move up",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (index < sequence.size - 1) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            val mutable = sequence.toMutableList()
                                            val item = mutable.removeAt(index)
                                            mutable.add(index + 1, item)
                                            onUpdatePriorities(mutable)
                                        }
                                    },
                                    enabled = index < sequence.size - 1,
                                    modifier = Modifier.testTag("move_down_$modelId")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Move down",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = modelId,
                            fontSize = 12.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 42.dp, end = 12.dp, bottom = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
