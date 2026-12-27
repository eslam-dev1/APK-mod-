package com.example.apkgod.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apkgod.data.Message
import com.example.apkgod.data.ParsedChatMessage
import com.example.apkgod.data.ProjectFileInfo
import com.example.apkgod.data.ProjectMessageParser
import com.example.apkgod.data.ProjectTargetType
import com.example.apkgod.data.ProviderType
import com.example.apkgod.ui.theme.BlueIconBox
import com.example.apkgod.ui.theme.BlueIconTint
import com.example.apkgod.ui.theme.LocalAppAccentPalette
import com.example.apkgod.viewmodel.AiUiState
import com.example.apkgod.viewmodel.MainViewModel

// --- Editable Configuration: Greeting Message & Welcome Templates ---
private const val CHAT_GREETING_MESSAGE = "Hi! What app do you want to build today?"
private val CHAT_WEB_WELCOME_TEMPLATES = PROMPT_TEMPLATES
private val CHAT_ANDROID_WELCOME_TEMPLATES = ANDROID_PROMPT_TEMPLATES

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: MainViewModel,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val messages by viewModel.messages.collectAsState()
    val aiState by viewModel.aiState.collectAsState()
    val streamingText by viewModel.streamingText.collectAsState()
    val isGenerating by viewModel.isLoading.collectAsState()
    val aiSettings by viewModel.aiSettings.collectAsState()
    val localTokensPerSec by viewModel.localTokensPerSec.collectAsState()
    val memoryStatus by viewModel.memoryStatus.collectAsState()
    val isLocalModelLoaded by viewModel.isLocalModelLoaded.collectAsState()
    val isLoadingLocalModel by viewModel.isLoadingLocalModel.collectAsState()
    val projectTargetType by viewModel.projectTargetType.collectAsState()
    val projectFiles by viewModel.projectFiles.collectAsState()
    val compilationStatus by viewModel.compilationStatus.collectAsState()
    val pendingChatDraft by viewModel.pendingChatDraft.collectAsState()

    var inputPrompt by remember { mutableStateOf("") }
    var showSnippetDialog by remember { mutableStateOf(false) }

    LaunchedEffect(pendingChatDraft) {
        val draft = pendingChatDraft
        if (!draft.isNullOrBlank()) {
            inputPrompt = draft
            viewModel.consumePendingChatDraft()
        }
    }
    val adaptiveSpec = LocalAdaptiveDisplaySpec.current
    val accentPalette = LocalAppAccentPalette.current
    val isLightMode = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val cardShadow = if (isLightMode) 6.dp else 0.dp
    val cardBorder = if (isLightMode) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    }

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

    val activeTemplates = if (projectTargetType == ProjectTargetType.NATIVE_ANDROID) {
        CHAT_ANDROID_WELCOME_TEMPLATES
    } else {
        CHAT_WEB_WELCOME_TEMPLATES
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("chat_screen")
    ) {
        // 1. Segmented Control: 52.dp height, 16.dp corner, #F0F0EE light / #23262F dark, selected accent
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 10.dp)
                .testTag("project_target_bar")
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = if (isLightMode) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("project_target_selector")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProjectTargetType.entries.forEach { target ->
                        val isSelected = projectTargetType == target
                        val selectedBg = if (isSelected) accentPalette.primary else Color.Transparent
                        val labelColor = if (isSelected) accentPalette.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant

                        Surface(
                            onClick = {
                                if (!isSelected && !isGenerating) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.setProjectTargetType(target)
                                }
                            },
                            enabled = !isGenerating,
                            shape = RoundedCornerShape(12.dp),
                            color = selectedBg,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("target_type_${target.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (target == ProjectTargetType.NATIVE_ANDROID) {
                                        Icons.Default.Android
                                    } else {
                                        Icons.Default.Language
                                    },
                                    contentDescription = null,
                                    tint = labelColor,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = target.displayName,
                                    color = labelColor,
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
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

        // Scrollable chat content / empty studio canvas
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!hasConversation) {
                // 2. AI Code Assistant Card (16.dp padding, 20.dp corner, 6.dp shadow)
                item(key = "chat_empty_hint") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = cardBorder,
                        shadowElevation = cardShadow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_empty_state")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = accentPalette.softBox,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = accentPalette.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "AI Code Assistant",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (projectTargetType == ProjectTargetType.NATIVE_ANDROID) {
                                            "Native Android · Kotlin & Compose"
                                        } else {
                                            "Web App Studio · HTML, CSS & JS"
                                        },
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Text(
                                text = if (projectTargetType == ProjectTargetType.NATIVE_ANDROID) {
                                    "Describe the Android app you want to build and generate clean Kotlin, Jetpack Compose, and Gradle files."
                                } else {
                                    "Describe the app you want to build and generate interactive UI, styling, logic, and live preview."
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 14.sp,
                                lineHeight = 20.sp
                            )

                            // 3. Primary CTA Button: Full width, 64.dp height, 18.dp corner, Amber gradient, 20.sp Bold
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.selectTab(MainViewModel.TAB_COMPOSE_GEN)
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = Color.Transparent,
                                shadowElevation = if (isLightMode) 4.dp else 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                                    .testTag("open_compose_generator_cta")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    accentPalette.primary,
                                                    accentPalette.gradientEnd
                                                )
                                            )
                                        )
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.RocketLaunch,
                                            contentDescription = null,
                                            tint = accentPalette.onPrimary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = "Generate Compose App \u2192",
                                            color = accentPalette.onPrimary,
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            // 4. Secondary Button: 52.dp height, 18.dp corner, Optional Demo Sample
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.loadSampleNotepadProject(
                                        targetType = projectTargetType,
                                        openBuildDialog = false
                                    )
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("try_sample_notepad_button")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Load Sample Notepad (Demo)",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.openProjectImportSheet(ImportSheetMode.ZIP_UPLOAD)
                                },
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, accentPalette.primary.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("chat_import_zip_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.UploadFile,
                                    contentDescription = null,
                                    tint = accentPalette.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Import ZIP / GitHub to Fix & Complete",
                                    color = accentPalette.primary,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 5. Welcome Bubble: 16.dp padding, "Hi! What app do you want to build today?" 16.sp
                item(key = "welcome_bubble") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = cardBorder,
                        shadowElevation = cardShadow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_welcome_bubble")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(accentPalette.primary)
                            )
                            Text(
                                text = CHAT_GREETING_MESSAGE,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                lineHeight = 22.sp
                            )
                        }
                    }
                }

                // 6. Quick Chips: Explain code / Find bugs / Refactor (40.dp visual height, 20.dp corner, 14.sp)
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

                // 7. Templates Grid 2x2+: Landing Page / Todo App / Calculator / Quiz (+ Show all)
                item(key = "templates_grid") {
                    var showAllTemplates by remember { mutableStateOf(true) }
                    val gridTemplates = if (showAllTemplates) activeTemplates else activeTemplates.take(4)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prompt_templates_row"),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Starter Templates",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (activeTemplates.size > 4) {
                                TextButton(
                                    onClick = { showAllTemplates = !showAllTemplates },
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("toggle_all_templates_button")
                                ) {
                                    Text(
                                        text = if (showAllTemplates) "Show less" else "Show all (${activeTemplates.size})",
                                        color = accentPalette.primary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val columns = if (maxWidth < 320.dp) 1 else 2
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                gridTemplates.chunked(columns).forEach { rowTemplates ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        rowTemplates.forEachIndexed { colIndex, template ->
                                            val globalIndex = activeTemplates.indexOf(template)
                                            TemplateGridCard(
                                                template = template,
                                                cardIndex = globalIndex,
                                                isLightMode = isLightMode,
                                                cardShadow = cardShadow,
                                                cardBorder = cardBorder,
                                                onClick = {
                                                    if (!isGenerating) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        inputPrompt = template.prompt
                                                    }
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (columns == 2 && rowTemplates.size < 2) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                ChatBubble(
                    message = msg,
                    preferNativeAndroid = aiSettings.projectTargetType == ProjectTargetType.NATIVE_ANDROID,
                    onSelectTab = { tab -> viewModel.selectTab(tab) },
                    onPreviewMessage = { raw -> viewModel.previewProjectFromMessage(raw) },
                    onOpenCodeMessage = { raw -> viewModel.openCodeFromMessage(raw) },
                    onSendPrompt = { prompt ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        inputPrompt = prompt
                        viewModel.sendMessage(prompt)
                    }
                )
            }

            if (isGenerating) {
                item(key = "streaming_building_card") {
                    LiveGeneratingCard(
                        streamingText = streamingText,
                        localTokensPerSec = localTokensPerSec,
                        projectTargetType = projectTargetType,
                        onStop = { viewModel.stopGeneration() }
                    )
                }
            }
        }

        val errorState = aiState as? AiUiState.Error
        AnimatedVisibility(visible = errorState != null) {
            if (errorState != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .testTag("chat_error_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = errorState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.dismissAiError() }
                            ) {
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
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("retry_ai_button")
                            ) {
                                Text("Retry", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            }
                            TextButton(
                                onClick = onOpenSettings,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("error_open_settings_button")
                            ) {
                                Text("Settings", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        if (aiSettings.selectedProvider == ProviderType.LOCAL) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isLocalModelLoaded) {
                    FilledTonalButton(
                        onClick = { viewModel.loadSelectedOrFirstLocalModel() },
                        enabled = !isLoadingLocalModel,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("chat_load_model_button")
                    ) {
                        if (isLoadingLocalModel) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Loading...", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        } else {
                            Text("Load Model", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                if (isGenerating) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.testTag("chat_tokens_per_sec_badge")
                    ) {
                        Text(
                            text = if (localTokensPerSec != null) "${localTokensPerSec} tok/s" else "On-device tok/s...",
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (memoryStatus != null) {
                    val lowRam = memoryStatus!!.thresholdWarning
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (lowRam) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.testTag("chat_ram_usage_badge")
                    ) {
                        Text(
                            text = if (lowRam) "Low RAM (<4GB): ${memoryStatus!!.availMemGb} GB free" else "RAM: ${memoryStatus!!.availMemGb} GB free",
                            color = if (lowRam) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        // During active conversation keep quick chips easily reachable above the input bar
        if (hasConversation && projectFiles.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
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
            Spacer(modifier = Modifier.height(8.dp))
        } else {
            Spacer(modifier = Modifier.height(8.dp))
        }

        // 8. Bottom Input Bar: 60.dp height, 30.dp corner, hint "Ask to build...", 48.dp circle Amber Send button
        var isInputFocused by remember { mutableStateOf(false) }

        Surface(
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = if (isLightMode) 6.dp else 0.dp,
            border = BorderStroke(
                width = if (isInputFocused) 1.5.dp else 1.dp,
                color = if (isInputFocused) accentPalette.primary else MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = if (adaptiveSpec.isCompactHeight) 8.dp else 14.dp)
                .heightIn(min = 60.dp)
                .testTag("chat_input_container")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { showSnippetDialog = true },
                    enabled = !isGenerating,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .testTag("open_snippet_generator_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Code,
                        contentDescription = "Generate Code Snippet",
                        tint = if (isGenerating) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        } else {
                            accentPalette.primary
                        }
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (inputPrompt.isEmpty()) {
                        Text(
                            text = "Ask to build...",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(textDirection = TextDirection.Content),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    BasicTextField(
                        value = inputPrompt,
                        onValueChange = { inputPrompt = it },
                        enabled = !isGenerating,
                        maxLines = 4,
                        cursorBrush = SolidColor(accentPalette.primary),
                        textStyle = TextStyle(
                            color = if (isGenerating) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            textDirection = TextDirection.Content
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { isInputFocused = it.isFocused }
                            .testTag("chat_input")
                    )
                }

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

                if (isGenerating) {
                    IconButton(
                        onClick = { viewModel.stopGeneration() },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error)
                            .testTag("stop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = "Stop generation",
                            tint = Color.White
                        )
                    }
                } else {
                    val isSendEnabled = inputPrompt.isNotBlank()
                    IconButton(
                        onClick = {
                            if (isSendEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val prompt = inputPrompt
                                inputPrompt = ""
                                viewModel.sendMessage(prompt)
                            }
                        },
                        enabled = isSendEnabled,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                color = if (isSendEnabled) accentPalette.primary else accentPalette.primary.copy(alpha = 0.25f)
                            )
                            .testTag("send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint = if (isSendEnabled) accentPalette.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
    val isLightMode = MaterialTheme.colorScheme.background.luminance() > 0.5f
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
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(40.dp)
                    .testTag("quick_action_fix_errors")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Fix $errorCount Err",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Surface(
            onClick = onOpenPreview,
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = if (isLightMode) 2.dp else 0.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(40.dp)
                .testTag("quick_action_preview")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Visibility,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Preview",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Surface(
            onClick = onOpenCode,
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = if (isLightMode) 2.dp else 0.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(40.dp)
                .testTag("quick_action_code")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Code,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Code",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        QUICK_ACTION_CHIPS.forEach { chip ->
            Surface(
                onClick = { if (enabled) onSelectChip(chip.prompt) },
                enabled = enabled,
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (isLightMode) 2.dp else 0.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(40.dp)
                    .testTag("quick_action_chip_${chip.title.lowercase().replace(" ", "_")}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = chip.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = chip.title,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun TemplateGridCard(
    template: PromptTemplate,
    cardIndex: Int,
    isLightMode: Boolean,
    cardShadow: androidx.compose.ui.unit.Dp,
    cardBorder: BorderStroke,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentPalette = LocalAppAccentPalette.current
    val icon: ImageVector
    val boxColor: Color
    val iconTint: Color
    val subtitleText: String

    when (cardIndex) {
        0 -> {
            icon = Icons.Default.Language
            boxColor = accentPalette.softBox
            iconTint = accentPalette.primary
            subtitleText = "Hero, features & CTA"
        }
        1 -> {
            icon = Icons.Default.Checklist
            boxColor = if (isLightMode) BlueIconBox else Color(0xFF202945)
            iconTint = if (isLightMode) BlueIconTint else Color(0xFF8C9EFF)
            subtitleText = "Tasks, tags & filters"
        }
        2 -> {
            icon = Icons.Default.Calculate
            boxColor = if (isLightMode) Color(0xFFD1FAE5) else Color(0xFF0E2B22)
            iconTint = Color(0xFF10B981)
            subtitleText = "Scientific & history"
        }
        else -> {
            icon = Icons.Default.Quiz
            boxColor = if (isLightMode) Color(0xFFEDE9FE) else Color(0xFF261C45)
            iconTint = Color(0xFF8B5CF6)
            subtitleText = "Timer & score cards"
        }
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder,
        shadowElevation = cardShadow,
        modifier = modifier.testTag("template_chip_${template.title}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = boxColor,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = template.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitleText,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ChatBubble(
    message: Message,
    preferNativeAndroid: Boolean = false,
    onSelectTab: (Int) -> Unit = {},
    onPreviewMessage: (String) -> Unit = { onSelectTab(MainViewModel.TAB_PREVIEW) },
    onOpenCodeMessage: (String) -> Unit = { onSelectTab(MainViewModel.TAB_CODE) },
    onSendPrompt: (String) -> Unit = {}
) {
    val isUser = message.isUser
    val adaptiveSpec = LocalAdaptiveDisplaySpec.current
    val accentPalette = LocalAppAccentPalette.current
    val isLightMode = MaterialTheme.colorScheme.background.luminance() > 0.5f

    if (isUser) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val maxBubbleWidth = (maxWidth * 0.84f).coerceAtMost(460.dp)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = accentPalette.primary,
                shadowElevation = if (isLightMode) 4.dp else 0.dp,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .widthIn(max = maxBubbleWidth)
                    .testTag("chat_bubble_user")
            ) {
                Text(
                    text = message.text,
                    color = accentPalette.onPrimary,
                    modifier = Modifier.padding(16.dp),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 21.sp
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
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shadowElevation = if (isLightMode) 6.dp else 0.dp,
                modifier = Modifier
                    .fillMaxWidth(if (adaptiveSpec.isCompactWidth) 0.96f else 0.90f)
                    .testTag("chat_bubble_assistant")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val displayText = parsed.summary.ifBlank { parsed.rawText }
                    if (displayText.isNotBlank()) {
                        Text(
                            text = displayText,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (parsed.isProject && parsed.files.isNotEmpty()) {
                        ProjectDetailsCard(
                            files = parsed.files,
                            onOpenPreview = { onPreviewMessage(message.text) },
                            onOpenCode = { onOpenCodeMessage(message.text) }
                        )
                    }

                    if (parsed.suggestions.isNotEmpty()) {
                        SuggestionsSection(
                            suggestions = parsed.suggestions,
                            onSelectSuggestion = onSendPrompt
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectDetailsCard(
    files: List<ProjectFileInfo>,
    onOpenPreview: () -> Unit,
    onOpenCode: () -> Unit
) {
    val totalLines = remember(files) { files.sumOf { it.lineCount } }
    val adaptiveSpec = LocalAdaptiveDisplaySpec.current
    val accentPalette = LocalAppAccentPalette.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accentPalette.softBox.copy(alpha = 0.25f),
        border = BorderStroke(1.dp, accentPalette.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_project_details_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = accentPalette.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Project File Details",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accentPalette.primary.copy(alpha = 0.16f),
                    modifier = Modifier.padding(start = 6.dp)
                ) {
                    Text(
                        text = "${files.size} files • $totalLines lines",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accentPalette.primary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(files, key = { it.path }) { file ->
                    val fileAccent = when {
                        file.path.endsWith(".html", ignoreCase = true) -> Color(0xFFF97316)
                        file.path.endsWith(".css", ignoreCase = true) -> Color(0xFF38BDF8)
                        file.path.endsWith(".js", ignoreCase = true) -> Color(0xFFFACC15)
                        file.path.endsWith(".kt", ignoreCase = true) || file.path.endsWith(".java", ignoreCase = true) -> Color(0xFFC792EA)
                        file.path.endsWith(".xml", ignoreCase = true) -> Color(0xFF34D399)
                        file.path.endsWith(".kts", ignoreCase = true) || file.path.endsWith(".gradle", ignoreCase = true) -> Color(0xFF22D3EE)
                        else -> Color(0xFFA78BFA)
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.testTag("chat_file_chip_${file.path}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                tint = fileAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = file.path,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "(${file.lineCount})",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            val previewActionBtn: @Composable (Modifier) -> Unit = { btnMod ->
                Button(
                    onClick = onOpenPreview,
                    modifier = btnMod
                        .heightIn(min = 48.dp)
                        .testTag("chat_open_preview_btn"),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentPalette.primary,
                        contentColor = accentPalette.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = "Preview",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Preview App",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            val codeActionBtn: @Composable (Modifier) -> Unit = { btnMod ->
                OutlinedButton(
                    onClick = onOpenCode,
                    modifier = btnMod
                        .heightIn(min = 48.dp)
                        .testTag("chat_open_code_btn"),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = accentPalette.primary
                    ),
                    border = BorderStroke(1.dp, accentPalette.primary)
                ) {
                    Icon(
                        imageVector = Icons.Default.Code,
                        contentDescription = "Code",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Inspect Code",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (adaptiveSpec.stackCompactControls) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    previewActionBtn(Modifier.fillMaxWidth())
                    codeActionBtn(Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    previewActionBtn(Modifier.weight(1f))
                    codeActionBtn(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SuggestionsSection(
    suggestions: List<String>,
    onSelectSuggestion: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_suggestions_section"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Suggested Next Steps",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            suggestions.forEachIndexed { index, suggestion ->
                Surface(
                    onClick = { onSelectSuggestion(suggestion) },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("suggestion_chip_$index")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = suggestion,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveGeneratingCard(
    streamingText: String?,
    localTokensPerSec: Float?,
    projectTargetType: ProjectTargetType,
    onStop: () -> Unit
) {
    val isLightMode = MaterialTheme.colorScheme.background.luminance() > 0.5f
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        shadowElevation = if (isLightMode) 6.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth(0.96f)
            .testTag("chat_live_generating_card")
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.5.dp,
                color = MaterialTheme.colorScheme.primary
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (projectTargetType == ProjectTargetType.NATIVE_ANDROID) {
                        "Generating Native Android project..."
                    } else {
                        "Generating Web App project..."
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val statusText = if (localTokensPerSec != null) {
                    val stackLabel = if (projectTargetType == ProjectTargetType.NATIVE_ANDROID) {
                        "Kotlin, Compose & Gradle"
                    } else {
                        "HTML, CSS & JS"
                    }
                    "${localTokensPerSec} tok/s · Writing $stackLabel files"
                } else {
                    val count = streamingText?.length ?: 0
                    if (count > 0) "Processed $count chars · Preparing project details" else "Preparing UI & app logic..."
                }
                Text(
                    text = statusText,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onStop,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f))
                    .testTag("live_generation_stop_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Stop,
                    contentDescription = "Stop",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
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
                    fontSize = 16.sp,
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
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    placeholder = {
                        Text(
                            if (projectTargetType == ProjectTargetType.NATIVE_ANDROID) {
                                "e.g. Compose settings screen with dark mode switch..."
                            } else {
                                "e.g. Dark mode toggle switch with local storage..."
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("snippet_desc_input"),
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp)
                )
                Text(
                    text = "Quick Presets:",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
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
                                    fontSize = 11.sp,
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
                Text("Generate Code")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        shape = RoundedCornerShape(20.dp)
    )
}
