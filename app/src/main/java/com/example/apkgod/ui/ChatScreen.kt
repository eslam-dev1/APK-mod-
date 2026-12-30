package com.example.apkgod.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apkgod.data.Message
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.apkgod.data.ParsedChatMessage
import com.example.apkgod.data.ProjectFileInfo
import com.example.apkgod.data.ProjectMessageParser
import com.example.apkgod.data.ProjectTargetType
import com.example.apkgod.data.ProviderType
import com.example.apkgod.data.WorkspaceCheckpoint
import com.example.apkgod.data.WorkspaceCheckpointManager
import com.example.apkgod.ui.theme.JetBrainsMonoFontFamily
import com.example.apkgod.ui.theme.LocalAppAccentPalette
import com.example.apkgod.ui.theme.PlusJakartaSansFontFamily
import com.example.apkgod.ui.theme.SpaceGroteskFontFamily
import com.example.apkgod.viewmodel.AiUiState
import com.example.apkgod.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: MainViewModel,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val streamingText by viewModel.streamingText.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isLoading.collectAsStateWithLifecycle()
    val aiSettings by viewModel.aiSettings.collectAsStateWithLifecycle()
    val localTokensPerSec by viewModel.localTokensPerSec.collectAsStateWithLifecycle()
    val memoryStatus by viewModel.memoryStatus.collectAsStateWithLifecycle()
    val isLocalModelLoaded by viewModel.isLocalModelLoaded.collectAsStateWithLifecycle()
    val isLoadingLocalModel by viewModel.isLoadingLocalModel.collectAsStateWithLifecycle()
    val projectTargetType by viewModel.projectTargetType.collectAsStateWithLifecycle()
    val projectFiles by viewModel.projectFiles.collectAsStateWithLifecycle()
    val compilationStatus by viewModel.compilationStatus.collectAsStateWithLifecycle()
    val checkpoints by viewModel.checkpoints.collectAsStateWithLifecycle()
    val splitPreviewEnabled by viewModel.splitPreviewEnabled.collectAsStateWithLifecycle()

    var inputPrompt by remember { mutableStateOf("") }
    var showSnippetDialog by remember { mutableStateOf(false) }
    val promptFocusRequester = remember { FocusRequester() }

    val adaptiveSpec = LocalAdaptiveDisplaySpec.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val imeBottom = WindowInsets.ime.getBottom(density)
    val hasConversation = messages.any { it.isUser } || isGenerating

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            val totalItems = 1 + messages.size + (if (isGenerating) 1 else 0)
            listState.animateScrollToItem((totalItems - 1).coerceAtLeast(0))
        }
    }

    LaunchedEffect(imeBottom) {
        if (imeBottom > 0 && messages.isNotEmpty()) {
            val totalItems = 1 + messages.size + (if (isGenerating) 1 else 0)
            listState.animateScrollToItem((totalItems - 1).coerceAtLeast(0))
        }
    }

    LaunchedEffect(streamingText) {
        if (!streamingText.isNullOrEmpty()) {
            val totalItems = 1 + messages.size + 1
            listState.scrollToItem((totalItems - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("chat_screen")
    ) {
        // Single Web / Native Android target switcher in the app
        TargetSwitcherBar(
            selectedTarget = projectTargetType,
            enabled = !isGenerating,
            onSelectTarget = { target ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.setProjectTargetType(target)
            },
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 8.dp)
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!hasConversation) {
                item(key = "chat_empty_hint") {
                    BuildEmptyStateCard(
                        projectTargetType = projectTargetType,
                        onPrimaryAction = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (projectTargetType == ProjectTargetType.NATIVE_ANDROID) {
                                viewModel.selectTab(MainViewModel.TAB_COMPOSE_GEN)
                            } else {
                                runCatching { promptFocusRequester.requestFocus() }
                            }
                        },
                        onImportZip = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.openProjectImportSheet(ImportSheetMode.ZIP_UPLOAD)
                        }
                    )
                }

                if (projectFiles.isNotEmpty()) {
                    item(key = "empty_quick_chips") {
                        QuickActionChipsRow(
                            enabled = !isGenerating,
                            errorCount = compilationStatus.errorCount,
                            onFixErrors = { viewModel.fixAllErrorsWithAi() },
                            onOpenPreview = {
                                viewModel.refreshPreviewNow()
                                viewModel.selectTab(MainViewModel.TAB_PREVIEW)
                            },
                            onOpenCode = { viewModel.selectTab(MainViewModel.TAB_CODE) },
                            onSelectChip = { prompt ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                inputPrompt = prompt
                            }
                        )
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                val turnCheckpoint = remember(checkpoints, msg.id) {
                    WorkspaceCheckpointManager.findForMessage(checkpoints, msg.id)
                }
                ChatBubble(
                    message = msg,
                    preferNativeAndroid = aiSettings.projectTargetType == ProjectTargetType.NATIVE_ANDROID,
                    checkpoint = turnCheckpoint,
                    isSplitPreviewActive = splitPreviewEnabled,
                    onSelectTab = { tab -> viewModel.selectTab(tab) },
                    onPreviewMessage = { raw -> viewModel.previewProjectFromMessage(raw) },
                    onOpenCodeMessage = { raw -> viewModel.openCodeFromMessage(raw) },
                    onOpenFile = { path -> viewModel.navigateToFile(path, 1) },
                    onOpenSplit = {
                        viewModel.refreshPreviewNow()
                        viewModel.setSplitPreviewEnabled(true)
                    },
                    onInspectDiff = {
                        viewModel.inspectMessageDiff(msg.id, msg.text)
                    },
                    onUndoCheckpoint = turnCheckpoint?.let { cp ->
                        { viewModel.restoreCheckpoint(cp.id, toBeforeState = true) }
                    },
                    onSendPrompt = { prompt ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        inputPrompt = prompt
                        viewModel.sendMessage(prompt)
                    }
                )
            }

            if (isGenerating) {
                item(key = "streaming_building_card") {
                    GeneratingStatusCard(
                        streamingText = streamingText,
                        localTokensPerSec = localTokensPerSec,
                        projectTargetType = projectTargetType,
                        onStop = { viewModel.stopGeneration() }
                    )
                }
            }
        }

        // Error Banner
        val errorState = aiState as? AiUiState.Error
        AnimatedVisibility(
            visible = errorState != null,
            enter = fadeIn() + slideInVertically { it / 3 },
            exit = fadeOut()
        ) {
            if (errorState != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("chat_error_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = errorState.message,
                                fontFamily = PlusJakartaSansFontFamily,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    textDirection = TextDirection.Content,
                                    lineHeight = 18.sp
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.dismissAiError() }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss error",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { viewModel.retryLastMessage() },
                                modifier = Modifier.testTag("retry_ai_button")
                            ) {
                                Text(
                                    text = "Retry",
                                    fontFamily = SpaceGroteskFontFamily,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            TextButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("error_open_settings_button")
                            ) {
                                Text(
                                    text = "Settings",
                                    fontFamily = SpaceGroteskFontFamily,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Local LLM telemetry strip
        if (aiSettings.selectedProvider == ProviderType.LOCAL) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isLocalModelLoaded) {
                    FilledTonalButton(
                        onClick = { viewModel.loadSelectedOrFirstLocalModel() },
                        enabled = !isLoadingLocalModel,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("chat_load_model_button")
                    ) {
                        if (isLoadingLocalModel) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Loading...", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        } else {
                            Text("Load Model", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                if (isGenerating) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.testTag("chat_tokens_per_sec_badge")
                    ) {
                        Text(
                            text = if (localTokensPerSec != null) "$localTokensPerSec tok/s" else "Measuring tok/s...",
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontSize = 11.sp,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                memoryStatus?.let { status ->
                    val lowRam = status.thresholdWarning
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (lowRam) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.testTag("chat_ram_usage_badge")
                    ) {
                        Text(
                            text = if (lowRam) "Low RAM: ${status.availMemGb} GB free" else "RAM: ${status.availMemGb} GB free",
                            color = if (lowRam) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontFamily = JetBrainsMonoFontFamily,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // Quick action chips when active conversation + project files exist
        if (hasConversation && projectFiles.isNotEmpty()) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                QuickActionChipsRow(
                    enabled = !isGenerating,
                    errorCount = compilationStatus.errorCount,
                    onFixErrors = { viewModel.fixAllErrorsWithAi() },
                    onOpenPreview = {
                        viewModel.refreshPreviewNow()
                        viewModel.selectTab(MainViewModel.TAB_PREVIEW)
                    },
                    onOpenCode = { viewModel.selectTab(MainViewModel.TAB_CODE) },
                    onSelectChip = { prompt ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        inputPrompt = prompt
                    }
                )
            }
        }

        // Command Dock
        BuildCommandDock(
            inputPrompt = inputPrompt,
            isGenerating = isGenerating,
            isCompactHeight = adaptiveSpec.isCompactHeight,
            focusRequester = promptFocusRequester,
            onInputChange = { inputPrompt = it },
            onOpenSnippetDialog = { showSnippetDialog = true },
            onSend = {
                if (inputPrompt.isNotBlank()) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val prompt = inputPrompt
                    inputPrompt = ""
                    viewModel.sendMessage(prompt)
                }
            },
            onStop = { viewModel.stopGeneration() }
        )

        if (showSnippetDialog) {
            CodeSnippetGeneratorDialog(
                projectTargetType = projectTargetType,
                onDismiss = { showSnippetDialog = false },
                onGenerate = { prompt ->
                    showSnippetDialog = false
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.sendMessage(prompt)
                }
            )
        }
    }
}

@Composable
private fun TargetSwitcherBar(
    selectedTarget: ProjectTargetType,
    enabled: Boolean,
    onSelectTarget: (ProjectTargetType) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalAppAccentPalette.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("project_target_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
                .testTag("project_target_selector"),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ProjectTargetType.entries.forEach { target ->
                val isSelected = target == selectedTarget
                val icon = if (target == ProjectTargetType.WEB_APP) Icons.Default.Language else Icons.Default.Android
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) accent.primary else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = enabled) {
                            if (!isSelected) onSelectTarget(target)
                        }
                        .testTag("target_type_${target.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSelected) accent.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = target.displayName,
                            color = if (isSelected) accent.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontFamily = SpaceGroteskFontFamily,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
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
private fun BuildEmptyStateCard(
    projectTargetType: ProjectTargetType,
    onPrimaryAction: () -> Unit,
    onImportZip: () -> Unit
) {
    val accent = LocalAppAccentPalette.current
    val isNative = projectTargetType == ProjectTargetType.NATIVE_ANDROID

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .testTag("build_empty_card")
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.primary.copy(alpha = 0.14f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isNative) Icons.Default.Android else Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = accent.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Text(
                text = if (isNative) "Build a Native Android App" else "Build a Web App",
                fontFamily = SpaceGroteskFontFamily,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (isNative) {
                    "Describe your Jetpack Compose screens, offline Room database, or import an existing project."
                } else {
                    "Describe your app idea below or import a ZIP or GitHub repository to start editing."
                },
                fontFamily = PlusJakartaSansFontFamily,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 21.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onPrimaryAction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.primary,
                        contentColor = accent.onPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("build_empty_primary_btn")
                ) {
                    Icon(
                        imageVector = if (isNative) Icons.Default.AutoAwesome else Icons.Default.Build,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isNative) "Compose Generator" else "Write Prompt",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onImportZip,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("build_empty_import_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.UploadFile,
                        contentDescription = "Import ZIP or GitHub",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun GeneratingStatusCard(
    streamingText: String?,
    localTokensPerSec: Float?,
    projectTargetType: ProjectTargetType,
    onStop: () -> Unit
) {
    val accent = LocalAppAccentPalette.current
    val previewTail = remember(streamingText) {
        streamingText.orEmpty().trim().takeLast(280)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_generating_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    color = accent.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Generating ${projectTargetType.displayName}...",
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (localTokensPerSec != null) {
                        Text(
                            text = "$localTokensPerSec tok/s",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = onStop,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("stop_generation_card_btn")
                ) {
                    Text("Stop", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                }
            }
            if (previewTail.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = previewTail,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BuildCommandDock(
    inputPrompt: String,
    isGenerating: Boolean,
    isCompactHeight: Boolean,
    focusRequester: FocusRequester,
    onInputChange: (String) -> Unit,
    onOpenSnippetDialog: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit
) {
    val accent = LocalAppAccentPalette.current
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = if (isCompactHeight) 6.dp else 10.dp)
                    .testTag("chat_input_container")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onOpenSnippetDialog,
                        enabled = !isGenerating,
                        modifier = Modifier.testTag("open_snippet_dialog_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = "Generate code snippet",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp, max = 140.dp)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (inputPrompt.isEmpty()) {
                            Text(
                                text = "Describe what to build or change...",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontFamily = PlusJakartaSansFontFamily
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = inputPrompt,
                            onValueChange = onInputChange,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontFamily = PlusJakartaSansFontFamily,
                                textDirection = TextDirection.Content
                            ),
                            cursorBrush = SolidColor(accent.primary),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Default
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("chat_prompt_input")
                        )
                    }

                    if (isGenerating) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onStop)
                                .testTag("stop_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Stop,
                                    contentDescription = "Stop generation",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else {
                        val canSend = inputPrompt.isNotBlank()
                        Surface(
                            shape = CircleShape,
                            color = if (canSend) accent.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(enabled = canSend, onClick = onSend)
                                .testTag("send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send prompt",
                                    tint = if (canSend) accent.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
private fun QuickActionChipsRow(
    enabled: Boolean,
    errorCount: Int = 0,
    onFixErrors: () -> Unit = {},
    onOpenPreview: () -> Unit = {},
    onOpenCode: () -> Unit = {},
    onSelectChip: (String) -> Unit
) {
    val accent = LocalAppAccentPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("quick_action_chips_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (errorCount > 0) {
            Surface(
                onClick = { if (enabled) onFixErrors() },
                enabled = enabled,
                shape = RoundedCornerShape(100.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(38.dp)
                    .testTag("quick_action_fix_errors")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Fix $errorCount Err",
                        fontFamily = SpaceGroteskFontFamily,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        ActionPillChip(
            label = "Preview",
            icon = Icons.Default.Visibility,
            iconTint = accent.primary,
            onClick = onOpenPreview,
            tag = "quick_action_preview"
        )
        ActionPillChip(
            label = "Code",
            icon = Icons.Default.Code,
            iconTint = accent.primary,
            onClick = onOpenCode,
            tag = "quick_action_code"
        )

        QUICK_ACTION_CHIPS.forEach { chip ->
            ActionPillChip(
                label = chip.title,
                icon = chip.icon,
                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                enabled = enabled,
                onClick = { onSelectChip(chip.prompt) },
                tag = "quick_action_chip_${chip.title.lowercase().replace(" ", "_")}"
            )
        }
    }
}

@Composable
private fun ActionPillChip(
    label: String,
    icon: ImageVector,
    iconTint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(100.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(38.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                fontFamily = PlusJakartaSansFontFamily,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatBubble(
    message: Message,
    preferNativeAndroid: Boolean = false,
    checkpoint: WorkspaceCheckpoint? = null,
    isSplitPreviewActive: Boolean = false,
    onSelectTab: (Int) -> Unit = {},
    onPreviewMessage: (String) -> Unit = { onSelectTab(MainViewModel.TAB_PREVIEW) },
    onOpenCodeMessage: (String) -> Unit = { onSelectTab(MainViewModel.TAB_CODE) },
    onOpenFile: (String) -> Unit = {},
    onOpenSplit: () -> Unit = {},
    onInspectDiff: () -> Unit = {},
    onUndoCheckpoint: (() -> Unit)? = null,
    onSendPrompt: (String) -> Unit = {}
) {
    val isUser = message.isUser
    val adaptiveSpec = LocalAdaptiveDisplaySpec.current
    val accentPalette = LocalAppAccentPalette.current

    if (isUser) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val maxBubbleWidth = (maxWidth * 0.84f).coerceAtMost(460.dp)
            Surface(
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = 18.dp,
                    bottomEnd = 4.dp
                ),
                color = accentPalette.primary,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .widthIn(max = maxBubbleWidth)
                    .testTag("chat_bubble_user")
            ) {
                Text(
                    text = message.text,
                    fontFamily = PlusJakartaSansFontFamily,
                    color = accentPalette.onPrimary,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 21.sp,
                        textDirection = TextDirection.Content
                    ),
                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp)
                )
            }
        }
    } else {
        val parsed: ParsedChatMessage = remember(message.text, preferNativeAndroid) {
            ProjectMessageParser.parse(message.text, preferNativeAndroid = preferNativeAndroid)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start
        ) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 4.dp,
                    topEnd = 18.dp,
                    bottomStart = 18.dp,
                    bottomEnd = 18.dp
                ),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth(if (adaptiveSpec.isCompactWidth) 0.96f else 0.90f)
                    .testTag("chat_bubble_assistant")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val displayText = parsed.summary.ifBlank { parsed.rawText }
                    if (displayText.isNotBlank()) {
                        Text(
                            text = displayText,
                            fontFamily = PlusJakartaSansFontFamily,
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                lineHeight = 21.sp,
                                textDirection = TextDirection.Content
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (parsed.isProject && parsed.files.isNotEmpty()) {
                        ProjectArtifactCard(
                            files = parsed.files,
                            checkpoint = checkpoint,
                            isSplitPreviewActive = isSplitPreviewActive,
                            onOpenPreview = { onPreviewMessage(message.text) },
                            onOpenCode = { onOpenCodeMessage(message.text) },
                            onOpenFile = onOpenFile,
                            onOpenSplit = onOpenSplit,
                            onInspectDiff = onInspectDiff,
                            onUndoCheckpoint = onUndoCheckpoint
                        )
                    }

                    if (parsed.suggestions.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            parsed.suggestions.take(4).forEachIndexed { idx, suggestion ->
                                Surface(
                                    onClick = { onSendPrompt(suggestion) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.background,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 44.dp)
                                        .testTag("chat_suggestion_$idx")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accentPalette.primary
                                        )
                                        Text(
                                            text = suggestion,
                                            fontFamily = PlusJakartaSansFontFamily,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                textDirection = TextDirection.Content
                                            ),
                                            modifier = Modifier.weight(1f)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectArtifactCard(
    files: List<ProjectFileInfo>,
    checkpoint: WorkspaceCheckpoint?,
    isSplitPreviewActive: Boolean,
    onOpenPreview: () -> Unit,
    onOpenCode: () -> Unit,
    onOpenFile: (String) -> Unit,
    onOpenSplit: () -> Unit,
    onInspectDiff: () -> Unit,
    onUndoCheckpoint: (() -> Unit)?
) {
    val accent = LocalAppAccentPalette.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_project_details_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = null,
                    tint = accent.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${files.size} project ${if (files.size == 1) "file" else "files"}",
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                files.take(8).forEach { fileInfo ->
                    Surface(
                        onClick = { onOpenFile(fileInfo.path) },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = fileInfo.path.substringAfterLast('/'),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenPreview,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.primary,
                        contentColor = accent.onPrimary
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .testTag("chat_preview_app_btn")
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Preview", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onOpenCode,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .testTag("chat_inspect_code_btn")
                ) {
                    Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Code", fontSize = 12.5.sp)
                }
                if (!isSplitPreviewActive) {
                    OutlinedButton(
                        onClick = onOpenSplit,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 42.dp)
                    ) {
                        Icon(Icons.Default.ViewColumn, contentDescription = "Split view", modifier = Modifier.size(15.dp))
                    }
                }
                if (checkpoint != null) {
                    OutlinedButton(
                        onClick = onInspectDiff,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 42.dp)
                    ) {
                        Icon(Icons.Default.CompareArrows, contentDescription = "View diff", modifier = Modifier.size(15.dp))
                    }
                }
                if (onUndoCheckpoint != null) {
                    OutlinedButton(
                        onClick = onUndoCheckpoint,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 42.dp)
                    ) {
                        Icon(Icons.Default.Undo, contentDescription = "Undo change", modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
    }
}

data class QuickActionChipData(
    val title: String,
    val prompt: String,
    val icon: ImageVector
)

val QUICK_ACTION_CHIPS: List<QuickActionChipData> = listOf(
    QuickActionChipData(
        title = "Explain code",
        prompt = "Please explain the current code implementation, structure, and architecture of this project in detail.",
        icon = Icons.Default.Code
    ),
    QuickActionChipData(
        title = "Find bugs",
        prompt = "Review the current project files carefully to identify any potential bugs, edge cases, nullability issues, or syntax errors.",
        icon = Icons.Default.Warning
    ),
    QuickActionChipData(
        title = "Refactor",
        prompt = "Suggest and apply clean-code refactoring improvements, performance optimizations, and better structuring to the current codebase.",
        icon = Icons.Default.Build
    )
)

@Composable
private fun CodeSnippetGeneratorDialog(
    projectTargetType: ProjectTargetType,
    onDismiss: () -> Unit,
    onGenerate: (String) -> Unit
) {
    var description by remember { mutableStateOf("") }
    val presets = if (projectTargetType == ProjectTargetType.NATIVE_ANDROID) {
        listOf(
            "Jetpack Compose Card & List",
            "Material 3 Bottom Sheet Form",
            "ViewModel & StateFlow Handler",
            "Room Entity & DAO Repository"
        )
    } else {
        listOf(
            "Interactive UI Component (HTML/JS)",
            "Advanced CSS Styling & Grid Layout",
            "Form Validation & State Handler",
            "Fetch API & Data Parser Helper"
        )
    }

    val adaptiveSpec = LocalAdaptiveDisplaySpec.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Code,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Generate ${projectTargetType.displayName} Snippet",
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = (adaptiveSpec.maxDialogHeightDp * 0.6f).dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Describe the code snippet or module you want to generate for your ${projectTargetType.displayName} project.",
                    fontFamily = PlusJakartaSansFontFamily,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    placeholder = {
                        Text(
                            text = if (projectTargetType == ProjectTargetType.NATIVE_ANDROID) {
                                "e.g. Compose settings screen with dark mode switch..."
                            } else {
                                "e.g. Dark mode toggle switch with local storage..."
                            },
                            fontFamily = PlusJakartaSansFontFamily
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("snippet_desc_input"),
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp)
                )
                Text(
                    text = "PRESETS",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(presets) { preset ->
                        AssistChip(
                            onClick = { description = preset },
                            label = {
                                Text(
                                    text = preset,
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("preset_chip_${preset.take(6)}")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (description.isNotBlank()) {
                        onGenerate(
                            "Generate a complete, production-ready ${projectTargetType.displayName} code snippet and full implementation for: $description"
                        )
                    }
                },
                enabled = description.isNotBlank(),
                modifier = Modifier.testTag("generate_snippet_confirm_btn")
            ) {
                Text(
                    text = "Generate Code",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", fontFamily = PlusJakartaSansFontFamily)
            }
        },
        shape = RoundedCornerShape(20.dp)
    )
}
