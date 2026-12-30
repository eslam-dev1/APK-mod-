package com.example.apkgod.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.apkgod.data.AiRefactorUiState
import com.example.apkgod.data.AppIconGeneratorEngine
import com.example.apkgod.data.AppThemeMode
import com.example.apkgod.data.CodeAutocompleteEngine
import com.example.apkgod.data.CodeFormatter
import com.example.apkgod.data.CodeSuggestion
import com.example.apkgod.data.DeviceMemoryProfile
import com.example.apkgod.data.DiagnosticSeverity
import com.example.apkgod.data.EditorTheme
import com.example.apkgod.data.SuggestionKind
import com.example.apkgod.ui.theme.LocalAppAccentPalette
import com.example.apkgod.viewmodel.MainViewModel
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val QUICK_SYMBOLS = listOf(
    "<", ">", "/", "=", "\"", "'", "{", "}", "(", ")", "[", "]", ";", ":", ".", "#", "$", "!", "-", "_", "Tab"
)

@Composable
fun CodeScreen(
    viewModel: MainViewModel,
    onOpenTerminal: () -> Unit = {},
    isSplitPreviewActive: Boolean = false,
    onOpenCheckpoints: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val projectFiles by viewModel.projectFiles.collectAsStateWithLifecycle()
    val activeFilePath by viewModel.activeFilePath.collectAsStateWithLifecycle()
    val aiCompletionState by viewModel.aiCompletions.collectAsStateWithLifecycle()
    val aiSettings by viewModel.aiSettings.collectAsStateWithLifecycle()
    val compilationStatus by viewModel.compilationStatus.collectAsStateWithLifecycle()
    val aiRefactorState by viewModel.aiRefactorState.collectAsStateWithLifecycle()
    val checkpoints by viewModel.checkpoints.collectAsStateWithLifecycle()
    val adaptiveSpec = LocalAdaptiveDisplaySpec.current
    val haptic = LocalHapticFeedback.current
    val clipboardManager = LocalClipboardManager.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    val systemDark = isSystemInDarkTheme()
    val isDark = when (aiSettings.themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
    }

    val adaptiveSurface = MaterialTheme.colorScheme.surface
    val adaptiveOnSurface = MaterialTheme.colorScheme.onSurface
    val adaptiveSurfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val adaptiveOnSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val adaptiveOutline = MaterialTheme.colorScheme.outline
    val adaptivePrimary = MaterialTheme.colorScheme.primary

    val editorColorScheme = remember(
        aiSettings.editorTheme,
        isDark,
        adaptiveSurface,
        adaptiveOnSurface,
        adaptiveSurfaceVariant,
        adaptiveOnSurfaceVariant,
        adaptiveOutline,
        adaptivePrimary
    ) {
        resolveEditorColorScheme(
            theme = aiSettings.editorTheme,
            isAppDark = isDark,
            adaptiveSurface = adaptiveSurface,
            adaptiveOnSurface = adaptiveOnSurface,
            adaptiveSurfaceVariant = adaptiveSurfaceVariant,
            adaptiveOnSurfaceVariant = adaptiveOnSurfaceVariant,
            adaptiveOutline = adaptiveOutline,
            adaptivePrimary = adaptivePrimary
        )
    }

    val syntaxHighlighter = remember(activeFilePath, editorColorScheme) {
        CodeSyntaxHighlighter(
            filePath = activeFilePath,
            isDark = editorColorScheme.isDark,
            colors = editorColorScheme.syntaxPalette
        )
    }

    if (projectFiles.isEmpty()) {
        EmptyProjectState(
            icon = Icons.Default.Code,
            title = "No project yet",
            subtitle = "Start a build or import a project to edit code.",
            onGoToChat = { viewModel.selectTab(0) },
            onImportProject = { viewModel.openProjectImportSheet() },
            modifier = modifier.testTag("code_empty_state")
        )
        return
    }

    val activeContent = projectFiles[activeFilePath].orEmpty()
    var textFieldValue by remember(activeFilePath) {
        mutableStateOf(TextFieldValue(text = activeContent))
    }

    LaunchedEffect(activeFilePath, activeContent) {
        if (activeContent != textFieldValue.text) {
            val clampedCursor = textFieldValue.selection.end.coerceIn(0, activeContent.length)
            textFieldValue = TextFieldValue(
                text = activeContent,
                selection = TextRange(clampedCursor)
            )
        }
    }

    val undoStack = remember(activeFilePath) { mutableStateListOf<TextFieldValue>() }
    val redoStack = remember(activeFilePath) { mutableStateListOf<TextFieldValue>() }
    var isUndoRedoAction by remember { mutableStateOf(false) }

    val undoLimitForCurrentFile: (Int) -> Int = { length ->
        val base = DeviceMemoryProfile.editorUndoLimit()
        when {
            length > 250_000 -> base.coerceAtMost(5)
            length > 100_000 -> base.coerceAtMost(10)
            else -> base
        }
    }

    val pushUndoSnapshot: (TextFieldValue) -> Unit = { snapshot ->
        val limit = undoLimitForCurrentFile(snapshot.text.length)
        while (undoStack.size >= limit) {
            undoStack.removeAt(0)
        }
        undoStack.add(snapshot)
    }

    var showFindReplace by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var matchCase by remember { mutableStateOf(false) }

    val handleUndo: () -> Unit = {
        if (undoStack.isNotEmpty()) {
            isUndoRedoAction = true
            val limit = undoLimitForCurrentFile(textFieldValue.text.length)
            while (redoStack.size >= limit) {
                redoStack.removeAt(0)
            }
            redoStack.add(textFieldValue)
            val prev = undoStack.removeLast()
            textFieldValue = prev
            viewModel.updateFileContent(activeFilePath, prev.text)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val handleRedo: () -> Unit = {
        if (redoStack.isNotEmpty()) {
            isUndoRedoAction = true
            pushUndoSnapshot(textFieldValue)
            val next = redoStack.removeLast()
            textFieldValue = next
            viewModel.updateFileContent(activeFilePath, next.text)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val handleCreateFile: (String) -> Unit = { newPath ->
        val clean = newPath.trim().trimStart('/')
        if (clean.isNotBlank()) {
            val updated = projectFiles.toMutableMap()
            if (!updated.containsKey(clean)) {
                val starterContent = when {
                    clean.endsWith(".kt") -> "// $clean\npackage com.example\n\n"
                    clean.endsWith(".html") -> "<!DOCTYPE html>\n<html>\n<head><title>New File</title></head>\n<body>\n</body>\n</html>\n"
                    clean.endsWith(".css") -> "/* $clean */\n"
                    clean.endsWith(".js") -> "// $clean\n"
                    clean.endsWith(".json") -> "{\n}\n"
                    else -> ""
                }
                updated[clean] = starterContent
                viewModel.loadGeneratedProject(updated, "Created $clean")
                viewModel.selectFile(clean)
                viewModel.showToast("Created $clean")
            } else {
                viewModel.showToast("File '$clean' already exists")
            }
        }
    }

    val handleRenameFile: (String, String) -> Unit = { oldPath, newPath ->
        val cleanNew = newPath.trim().trimStart('/')
        if (cleanNew.isNotBlank() && cleanNew != oldPath) {
            val updated = projectFiles.toMutableMap()
            val content = updated.remove(oldPath) ?: ""
            updated[cleanNew] = content
            viewModel.loadGeneratedProject(updated, "Renamed $oldPath to $cleanNew")
            viewModel.selectFile(cleanNew)
            viewModel.showToast("Renamed to $cleanNew")
        }
    }

    val handleDeleteFile: (String) -> Unit = { pathToDelete ->
        if (projectFiles.size > 1) {
            val updated = projectFiles.toMutableMap()
            updated.remove(pathToDelete)
            viewModel.loadGeneratedProject(updated, "Deleted $pathToDelete")
            if (activeFilePath == pathToDelete) {
                viewModel.selectFile(updated.keys.firstOrNull() ?: "index.html")
            }
            viewModel.showToast("Deleted $pathToDelete")
        } else {
            viewModel.showToast("Cannot delete the only file in the project")
        }
    }

    val (activeContext, localSuggestions) = remember(
        textFieldValue.text,
        textFieldValue.selection,
        activeFilePath,
        projectFiles
    ) {
        if (textFieldValue.text.length > 120_000) {
            CodeAutocompleteEngine.detectContext(
                code = textFieldValue.text.take(4096),
                cursor = 0,
                filePath = activeFilePath
            ) to emptyList()
        } else {
            CodeAutocompleteEngine.getSuggestions(
                code = textFieldValue.text,
                cursor = textFieldValue.selection.end,
                filePath = activeFilePath,
                projectFiles = projectFiles
            )
        }
    }

    val typedPrefix = remember(textFieldValue.text, textFieldValue.selection, activeContext) {
        if (textFieldValue.text.length > 120_000) {
            ""
        } else {
            val safeCursor = textFieldValue.selection.end.coerceIn(0, textFieldValue.text.length)
            val range = CodeAutocompleteEngine.findTokenRange(textFieldValue.text, safeCursor, activeContext)
            textFieldValue.text.substring(range.first, range.last + 1).trimStart()
        }
    }

    val mergedSuggestions = remember(aiCompletionState.suggestions, localSuggestions) {
        val aiLabels = aiCompletionState.suggestions.map { it.label }.toSet()
        aiCompletionState.suggestions + localSuggestions.filterNot { it.label in aiLabels }
    }

    val lineCount = remember(textFieldValue.text) {
        textFieldValue.text.count { it == '\n' } + 1
    }
    val currentLine = remember(textFieldValue.text, textFieldValue.selection) {
        val safeEnd = textFieldValue.selection.end.coerceIn(0, textFieldValue.text.length)
        textFieldValue.text.substring(0, safeEnd).count { it == '\n' } + 1
    }

    val editorVerticalScroll = rememberScrollState()
    val editorHorizontalScroll = rememberScrollState()

    var showFileTreeSidebar by remember { mutableStateOf(false) }
    var showLineNumbers by remember { mutableStateOf(true) }
    var showCompilationReportSheet by remember { mutableStateOf(false) }
    var showThemePickerSheet by remember { mutableStateOf(false) }
    var showDependencyManagerDialog by remember { mutableStateOf(false) }
    var showDiagnosticsDashboardDialog by remember { mutableStateOf(false) }
    var showRefactorPanel by remember { mutableStateOf(false) }
    var showCompletionDropdown by remember(activeFilePath) { mutableStateOf(false) }
    var textLayoutResult by remember(activeFilePath) { mutableStateOf<TextLayoutResult?>(null) }

    val selMin = min(textFieldValue.selection.start, textFieldValue.selection.end)
    val selMax = max(textFieldValue.selection.start, textFieldValue.selection.end)
    val selectedSnippet = remember(textFieldValue.text, selMin, selMax) {
        if (selMax > selMin && selMax <= textFieldValue.text.length) {
            textFieldValue.text.substring(selMin, selMax)
        } else {
            ""
        }
    }

    val activeFileDiagnostics = remember(compilationStatus.diagnostics, activeFilePath) {
        compilationStatus.diagnosticsForFile(activeFilePath)
    }
    val diagnosticsByLine = remember(activeFileDiagnostics) {
        activeFileDiagnostics.groupBy { it.lineNumber }
    }

    val pendingJumpToLine by viewModel.pendingJumpToLine.collectAsStateWithLifecycle()

    LaunchedEffect(pendingJumpToLine, activeFilePath, activeContent) {
        val target = pendingJumpToLine
        if (target != null && target.first.equals(activeFilePath, ignoreCase = true)) {
            val offset = lineStartOffset(activeContent, target.second)
            textFieldValue = TextFieldValue(text = activeContent, selection = TextRange(offset))
            val lineHeightPx = with(density) { 22.sp.toPx() }
            val targetScrollPx = ((target.second - 3).coerceAtLeast(0) * lineHeightPx).toInt()
            editorVerticalScroll.animateScrollTo(targetScrollPx)
            viewModel.consumePendingJumpToLine()
        }
    }

    if (showCompilationReportSheet) {
        CompilationReportBottomSheet(
            status = compilationStatus,
            onRecompile = {
                viewModel.runCompilationCheckNow()
                viewModel.showToast("Re-checked project compilation")
            },
            onClearRuntime = { viewModel.clearRuntimeDiagnostics() },
            onOpenTerminal = onOpenTerminal,
            onGoToDiagnostic = { diag -> viewModel.navigateToDiagnostic(diag) },
            onFixWithAi = { diag -> viewModel.fixDiagnosticWithAi(diag) },
            onFixAllWithAi = { viewModel.fixAllErrorsWithAi() },
            onCopiedMessage = { msg -> viewModel.showToast(msg) },
            onDismiss = { showCompilationReportSheet = false }
        )
    }

    if (showThemePickerSheet) {
        EditorThemePickerSheet(
            selectedTheme = aiSettings.editorTheme,
            isAppDark = isDark,
            onSelectTheme = { theme ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.setEditorTheme(theme)
                viewModel.showToast("Editor theme: ${theme.displayName}")
            },
            onDismiss = { showThemePickerSheet = false }
        )
    }

    if (showDependencyManagerDialog) {
        DependencyManagerDialog(
            isVisible = showDependencyManagerDialog,
            projectFiles = projectFiles,
            onAddDependency = { name, snippet ->
                val gradleEntry = projectFiles.entries.firstOrNull { it.key.endsWith("build.gradle.kts", ignoreCase = true) }
                if (gradleEntry != null) {
                    val content = gradleEntry.value
                    if (!content.contains(snippet)) {
                        val targetMarker = "dependencies {"
                        val updatedContent = if (content.contains(targetMarker)) {
                            content.replace(targetMarker, "$targetMarker\n    $snippet")
                        } else {
                            content + "\n\ndependencies {\n    $snippet\n}\n"
                        }
                        viewModel.updateFileContent(gradleEntry.key, updatedContent)
                        viewModel.showToast("Added $name to build.gradle.kts")
                        viewModel.runCompilationCheckNow()
                    } else {
                        viewModel.showToast("$name is already in build.gradle.kts")
                    }
                } else {
                    viewModel.showToast("No build.gradle.kts found in project")
                }
                showDependencyManagerDialog = false
            },
            onDismiss = { showDependencyManagerDialog = false }
        )
    }

    if (showDiagnosticsDashboardDialog) {
        DiagnosticsDashboardDialog(
            isVisible = showDiagnosticsDashboardDialog,
            compilationStatus = compilationStatus,
            onSelectFile = { path -> viewModel.selectFile(path) },
            onDismiss = { showDiagnosticsDashboardDialog = false }
        )
    }

    var showProGuardDialog by remember { mutableStateOf(false) }

    if (showProGuardDialog) {
        ProGuardGeneratorDialog(
            isVisible = showProGuardDialog,
            projectFiles = projectFiles,
            onSaveRules = { rules ->
                val pgPath = "proguard-rules.pro"
                val updated = projectFiles.toMutableMap()
                updated[pgPath] = rules
                viewModel.loadGeneratedProject(updated, "Updated ProGuard / R8 rules")
                viewModel.showToast("Saved ProGuard / R8 rules to proguard-rules.pro")
            },
            onDismiss = { showProGuardDialog = false }
        )
    }

    var showAppIconDialog by remember { mutableStateOf(false) }

    if (showAppIconDialog) {
        AppIconGeneratorDialog(
            isVisible = showAppIconDialog,
            onExportIcon = { templateId, fgColor, bgColor ->
                val updated = AppIconGeneratorEngine.exportAppIconFiles(templateId, fgColor, bgColor, projectFiles)
                viewModel.loadGeneratedProject(updated, "Generated adaptive launcher icon ($templateId)")
                viewModel.showToast("Exported adaptive launcher icon files to res/mipmap & res/drawable!")
            },
            onDismiss = { showAppIconDialog = false }
        )
    }

    val accentPalette = LocalAppAccentPalette.current
    val isLightMode = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val isCompactPane = adaptiveSpec.isCompactHeight || isSplitPreviewActive

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                horizontal = if (isCompactPane) 10.dp else 20.dp,
                vertical = if (isCompactPane) 6.dp else 12.dp
            )
            .testTag("code_screen")
    ) {
        // 1. File Tabs: Height 44.dp (38.dp in compact split), Corner 14.dp
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = if (isCompactPane) 6.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = { showFileTreeSidebar = !showFileTreeSidebar },
                shape = RoundedCornerShape(14.dp),
                color = if (showFileTreeSidebar) accentPalette.softBox else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    1.dp,
                    if (showFileTreeSidebar) accentPalette.primary else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(if (isCompactPane) 38.dp else 44.dp)
                    .testTag("toggle_file_tree_sidebar_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = "Toggle File Tree",
                        modifier = Modifier.size(16.dp),
                        tint = accentPalette.primary
                    )
                    Text(
                        text = if (showFileTreeSidebar) "Files" else "Tree",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            LazyRow(
                modifier = Modifier
                    .weight(1f)
                    .testTag("file_tree_row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(projectFiles.keys.toList(), key = { it }) { path ->
                    val isSelected = path == activeFilePath
                    val tabBg = if (isSelected) accentPalette.primary else MaterialTheme.colorScheme.surfaceVariant
                    val tabTextColor = if (isSelected) accentPalette.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant

                    Surface(
                        onClick = {
                            if (!isSelected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.selectFile(path)
                                viewModel.clearAiCompletions()
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = tabBg,
                        border = if (isSelected || isLightMode) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(if (isCompactPane) 38.dp else 44.dp)
                            .testTag("file_chip_$path")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = path.substringAfterLast('/'),
                                color = tabTextColor,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                            val fileDiags = compilationStatus.diagnosticsForFile(path)
                            val fileHasError = fileDiags.any { it.severity == DiagnosticSeverity.ERROR }
                            val fileHasWarning = fileDiags.any { it.severity == DiagnosticSeverity.WARNING }
                            if (fileHasError || fileHasWarning) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (fileHasError) MaterialTheme.colorScheme.error else Color(0xFFF59E0B))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Row 2: File Meta + Formatting Tools Bar
        val fileMetaRow: @Composable (Modifier) -> Unit = { rowMod ->
            Row(
                modifier = rowMod,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = activeFilePath,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (showCompletionDropdown) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        1.dp,
                        if (showCompletionDropdown) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { showCompletionDropdown = !showCompletionDropdown }
                        .testTag("code_context_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = activeContext.displayName,
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (CodeAutocompleteEngine.isKotlinOrXmlFile(activeFilePath)) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Toggle completion dropdown",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
                Surface(
                    onClick = { showCompilationReportSheet = true },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.testTag("basic_checks_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (compilationStatus.errorCount > 0) MaterialTheme.colorScheme.error else Color(0xFF10B981))
                        )
                        Text(
                            text = "Basic Checks",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                CompactCompilationPill(
                    status = compilationStatus,
                    onClick = { showCompilationReportSheet = true }
                )
                if (checkpoints.isNotEmpty()) {
                    val latestVersion = checkpoints.last().versionNumber
                    Surface(
                        onClick = onOpenCheckpoints,
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minHeight = 36.dp)
                            .testTag("code_checkpoints_btn")
                    ) {
                        Text(
                            text = "v$latestVersion",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
                if (!isSplitPreviewActive) {
                    Surface(
                        onClick = {
                            viewModel.refreshPreviewNow()
                            viewModel.selectTab(1)
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = accentPalette.primary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accentPalette.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minHeight = 36.dp)
                            .testTag("code_quick_preview_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Open Preview",
                                tint = accentPalette.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Preview",
                                color = accentPalette.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        val formattingToolsRow: @Composable (Modifier) -> Unit = { toolsMod ->
            Row(
                modifier = toolsMod.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                IconButton(
                    onClick = handleUndo,
                    enabled = undoStack.isNotEmpty(),
                    modifier = Modifier.testTag("editor_undo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Undo",
                        tint = if (undoStack.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = handleRedo,
                    enabled = redoStack.isNotEmpty(),
                    modifier = Modifier.testTag("editor_redo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Redo",
                        tint = if (redoStack.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = { showFindReplace = !showFindReplace },
                    modifier = Modifier.testTag("editor_find_replace_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Find & Replace",
                        tint = if (showFindReplace) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = { showThemePickerSheet = true },
                    modifier = Modifier.testTag("editor_theme_picker_button")
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = "Choose editor color theme",
                            tint = if (aiSettings.editorTheme != EditorTheme.AUTO) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(editorColorScheme.syntaxPalette.keyword)
                        )
                    }
                }
                IconButton(
                    onClick = { showDependencyManagerDialog = true },
                    modifier = Modifier.testTag("open_dependency_manager_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Extension,
                        contentDescription = "Interactive Dependency Manager",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = { showDiagnosticsDashboardDialog = true },
                    modifier = Modifier.testTag("open_diagnostics_dashboard_btn")
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Icon(
                            imageVector = Icons.Default.BugReport,
                            contentDescription = "Diagnostics Dashboard",
                            tint = if (compilationStatus.errorCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        if (compilationStatus.errorCount > 0) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.error)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = { showProGuardDialog = true },
                    modifier = Modifier.testTag("open_proguard_generator_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = "AI ProGuard & R8 Rules Generator",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = {
                        showRefactorPanel = !showRefactorPanel
                        if (showRefactorPanel) {
                            showCompletionDropdown = false
                        }
                    },
                    modifier = Modifier.testTag("code_refactor_toggle_btn")
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "AI Code Refactor Assistant",
                            tint = if (showRefactorPanel || aiRefactorState !is AiRefactorUiState.Idle) {
                                accentPalette.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        if (aiRefactorState is AiRefactorUiState.Ready) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(accentPalette.primary)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = {
                        val formatted = CodeFormatter.format(textFieldValue.text, activeFilePath)
                        if (formatted != textFieldValue.text) {
                            val currentPos = textFieldValue.selection.end.coerceIn(0, formatted.length)
                            textFieldValue = TextFieldValue(text = formatted, selection = TextRange(currentPos))
                            viewModel.updateFileContent(activeFilePath, formatted)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.showToast("Formatted $activeFilePath")
                        } else {
                            viewModel.showToast("Code already formatted")
                        }
                    },
                    modifier = Modifier.testTag("format_code_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoFixHigh,
                        contentDescription = "Format code",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = {
                        val (newCode, newSelection) = CodeFormatter.toggleComment(
                            code = textFieldValue.text,
                            selection = textFieldValue.selection,
                            filePath = activeFilePath
                        )
                        textFieldValue = TextFieldValue(text = newCode, selection = newSelection)
                        viewModel.updateFileContent(activeFilePath, newCode)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.showToast("Toggled comment")
                    },
                    modifier = Modifier.testTag("toggle_comment_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Comment,
                        contentDescription = "Toggle line comment",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = {
                        val (newCode, newSelection) = CodeFormatter.indentLines(
                            code = textFieldValue.text,
                            selection = textFieldValue.selection,
                            outdent = true
                        )
                        textFieldValue = TextFieldValue(text = newCode, selection = newSelection)
                        viewModel.updateFileContent(activeFilePath, newCode)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    modifier = Modifier.testTag("outdent_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.FormatIndentDecrease,
                        contentDescription = "Outdent lines",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = {
                        val (newCode, newSelection) = CodeFormatter.indentLines(
                            code = textFieldValue.text,
                            selection = textFieldValue.selection,
                            outdent = false
                        )
                        textFieldValue = TextFieldValue(text = newCode, selection = newSelection)
                        viewModel.updateFileContent(activeFilePath, newCode)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    modifier = Modifier.testTag("indent_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.FormatIndentIncrease,
                        contentDescription = "Indent lines",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = {
                        showLineNumbers = !showLineNumbers
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.showToast(if (showLineNumbers) "Line numbers shown" else "Line numbers hidden")
                    },
                    modifier = Modifier.testTag("toggle_line_numbers_button")
                ) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (showLineNumbers) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        border = BorderStroke(1.dp, if (showLineNumbers) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "123",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = if (showLineNumbers) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        val textToCopy = if (!textFieldValue.selection.collapsed) {
                            val s = textFieldValue.selection.min.coerceIn(0, textFieldValue.text.length)
                            val e = textFieldValue.selection.max.coerceIn(0, textFieldValue.text.length)
                            textFieldValue.text.substring(s, e)
                        } else {
                            textFieldValue.text
                        }
                        clipboardManager.setText(AnnotatedString(textToCopy))
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.showToast(
                            if (textFieldValue.selection.collapsed) "Copied $activeFilePath" else "Copied selection"
                        )
                    },
                    modifier = Modifier.testTag("copy_code_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy code to clipboard",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = { viewModel.openWorkspaceExportSheet() },
                    modifier = Modifier.testTag("code_export_zip_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Archive,
                        contentDescription = "Export or Share Workspace ZIP",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val stackMetaAndTools = maxWidth < 520.dp
            if (stackMetaAndTools) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    fileMetaRow(Modifier.fillMaxWidth())
                    formattingToolsRow(Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = if (isCompactPane) 4.dp else 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    fileMetaRow(Modifier.weight(1f))
                    Spacer(modifier = Modifier.width(6.dp))
                    formattingToolsRow(Modifier)
                }
            }
        }

        // Row 3: Quick Symbols Accessory Strip
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp)
                .testTag("quick_symbols_strip")
        ) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(QUICK_SYMBOLS) { sym ->
                    Surface(
                        onClick = {
                            val updated = CodeAutocompleteEngine.insertSymbol(textFieldValue, sym)
                            textFieldValue = updated
                            viewModel.updateFileContent(activeFilePath, updated.text)
                            showCompletionDropdown = CodeAutocompleteEngine.shouldAutoTriggerDropdown(
                                code = updated.text,
                                cursor = updated.selection.end,
                                filePath = activeFilePath
                            )
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minWidth = 32.dp, minHeight = 32.dp)
                            .testTag("symbol_key_$sym")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = sym,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Row 4: AI Suggest & Autocomplete chips
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item(key = "complete_dropdown_trigger") {
                        OutlinedButton(
                            onClick = { showCompletionDropdown = !showCompletionDropdown },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                if (showCompletionDropdown) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .defaultMinSize(minHeight = 36.dp)
                                .testTag("toggle_completion_dropdown_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Code,
                                contentDescription = "Toggle code completion dropdown",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Complete",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    item(key = "ai_suggest_trigger") {
                        FilledTonalButton(
                            onClick = {
                                showCompletionDropdown = true
                                viewModel.requestAiCompletions(
                                    code = textFieldValue.text,
                                    cursorIndex = textFieldValue.selection.end,
                                    filePath = activeFilePath
                                )
                            },
                            enabled = !aiCompletionState.isLoading,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f),
                                contentColor = MaterialTheme.colorScheme.secondary
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .defaultMinSize(minHeight = 36.dp)
                                .testTag("ai_autocomplete_button")
                        ) {
                            if (aiCompletionState.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "Generate AI code completions",
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (aiCompletionState.isLoading) "Thinking..." else "AI Suggest",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    itemsIndexed(
                        items = mergedSuggestions,
                        key = { index, item -> "${item.kind.name}_${item.label}_$index" }
                    ) { index, suggestion ->
                        CodeSuggestionChip(
                            suggestion = suggestion,
                            onClick = {
                                val updated = CodeAutocompleteEngine.applySuggestion(
                                    current = textFieldValue,
                                    suggestion = suggestion
                                )
                                textFieldValue = updated
                                viewModel.updateFileContent(activeFilePath, updated.text)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (aiCompletionState.suggestions.isNotEmpty()) {
                                    viewModel.clearAiCompletions()
                                }
                            },
                            modifier = Modifier.testTag("autocomplete_chip_$index")
                        )
                    }
                }

                aiCompletionState.error?.let { errorMsg ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = errorMsg,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.clearAiCompletions() }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss completion error",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Row 4.5: Inline Active File / Project Diagnostic Banner
        val activeDiagnostic = remember(diagnosticsByLine, currentLine, activeFileDiagnostics, compilationStatus.diagnostics) {
            diagnosticsByLine[currentLine]?.firstOrNull()
                ?: activeFileDiagnostics.firstOrNull()
                ?: compilationStatus.diagnostics.firstOrNull { it.severity == DiagnosticSeverity.ERROR }
        }
        AnimatedVisibility(visible = activeDiagnostic != null) {
            activeDiagnostic?.let { diag ->
                val isError = diag.severity == DiagnosticSeverity.ERROR
                val isCurrentFile = diag.filePath.equals(activeFilePath, ignoreCase = true)
                val accent = if (isError) MaterialTheme.colorScheme.error else Color(0xFFF59E0B)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clickable { showCompilationReportSheet = true }
                        .testTag("code_inline_diagnostic_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isError) Icons.Default.Error else Icons.Default.Warning,
                            contentDescription = diag.severity.label,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isCurrentFile) {
                                "Ln ${diag.lineNumber}: ${diag.message}"
                            } else {
                                "${diag.filePath.substringAfterLast('/')}:${diag.lineNumber}: ${diag.message}"
                            },
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { viewModel.fixDiagnosticWithAi(diag) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .defaultMinSize(minHeight = 36.dp)
                                .testTag("code_inline_ai_fix_button")
                        ) {
                            Text(
                                text = "AI Fix",
                                color = accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (compilationStatus.errorCount > 1) {
                            TextButton(
                                onClick = { viewModel.fixAllErrorsWithAi() },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .defaultMinSize(minHeight = 36.dp)
                                    .testTag("code_inline_fix_all_button")
                            ) {
                                Text(
                                    text = "Fix All",
                                    color = accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Row 5: Optional File Tree Sidebar + Line numbers + Code Editor
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = 4.dp)
        ) {
            val overlaySidebar = maxWidth < 460.dp
            val sidebarWidth = if (overlaySidebar) {
                (maxWidth * 0.72f).coerceIn(180.dp, 260.dp)
            } else {
                (maxWidth * 0.34f).coerceIn(170.dp, 250.dp)
            }
            val overlayRefactorPanel = maxWidth < 680.dp
            val refactorPanelWidth = if (overlayRefactorPanel) {
                (maxWidth * 0.90f).coerceIn(280.dp, 390.dp)
            } else {
                (maxWidth * 0.38f).coerceIn(290.dp, 400.dp)
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(visible = showFileTreeSidebar && !overlaySidebar) {
                    FileTreeSidebar(
                        projectFiles = projectFiles,
                        activeFilePath = activeFilePath,
                        onSelectFile = { path ->
                            viewModel.selectFile(path)
                            viewModel.clearAiCompletions()
                        },
                        onCreateFile = handleCreateFile,
                        onRenameFile = handleRenameFile,
                        onDeleteFile = handleDeleteFile,
                        onExportZip = { viewModel.openWorkspaceExportSheet() },
                        modifier = Modifier
                            .width(sidebarWidth)
                            .fillMaxHeight()
                    )
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = editorColorScheme.editorBackground,
                    border = BorderStroke(1.dp, editorColorScheme.borderColor),
                    shadowElevation = if (isLightMode) 6.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("code_editor_surface")
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Editor Card Header: File name Bold | "Language - X lines" Amber Bold
                        val langLabel = remember(activeFilePath, activeContent) {
                            when {
                                activeFilePath.endsWith(".kt", ignoreCase = true) -> {
                                    val isComposeFile = activeContent.contains("@Composable") ||
                                        activeContent.contains("androidx.compose")
                                    if (isComposeFile) "Kotlin · Compose" else "Kotlin"
                                }
                                activeFilePath.endsWith(".java", ignoreCase = true) -> "Java"
                                activeFilePath.endsWith(".tsx", ignoreCase = true) -> "React TSX"
                                activeFilePath.endsWith(".jsx", ignoreCase = true) -> "React JSX"
                                activeFilePath.endsWith(".ts", ignoreCase = true) -> "TypeScript"
                                activeFilePath.endsWith(".html", ignoreCase = true) -> "HTML"
                                activeFilePath.endsWith(".css", ignoreCase = true) -> "CSS"
                                activeFilePath.endsWith(".js", ignoreCase = true) -> "JavaScript"
                                activeFilePath.endsWith(".xml", ignoreCase = true) -> "XML"
                                activeFilePath.endsWith(".gradle", ignoreCase = true) || activeFilePath.endsWith(".kts", ignoreCase = true) -> "Gradle"
                                else -> "Code"
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = activeFilePath.substringAfterLast('/'),
                                color = editorColorScheme.editorText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!aiSettings.autoSaveEnabled) {
                                    Surface(
                                        onClick = { viewModel.saveProjectNow() },
                                        shape = RoundedCornerShape(8.dp),
                                        color = accentPalette.primary.copy(alpha = 0.16f),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("manual_save_button")
                                    ) {
                                        Text(
                                            text = "Save",
                                            color = accentPalette.primary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "$langLabel - $lineCount lines",
                                    color = accentPalette.primary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        HorizontalDivider(color = editorColorScheme.gutterDivider)

                        AnimatedVisibility(visible = showFindReplace) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .testTag("find_replace_bar")
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it },
                                            placeholder = { Text("Find...", fontSize = 12.sp) },
                                            singleLine = true,
                                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("find_input"),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        val ignoreCaseFlag = !matchCase
                                        val matchesCount = remember(searchQuery, textFieldValue.text, ignoreCaseFlag) {
                                            if (searchQuery.isBlank()) 0 else {
                                                var count = 0
                                                var idx = 0
                                                while (idx != -1) {
                                                    idx = textFieldValue.text.indexOf(searchQuery, idx, ignoreCase = ignoreCaseFlag)
                                                    if (idx != -1) {
                                                        count++
                                                        idx += searchQuery.length
                                                    }
                                                }
                                                count
                                            }
                                        }
                                        if (searchQuery.isNotBlank()) {
                                            Text(
                                                text = "$matchesCount found",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 2.dp)
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        val ignoreCaseFlag = !matchCase
                                        FilterChip(
                                            selected = matchCase,
                                            onClick = { matchCase = !matchCase },
                                            label = { Text("Aa", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) },
                                            modifier = Modifier.minimumInteractiveComponentSize().testTag("find_match_case_chip")
                                        )
                                        Spacer(modifier = Modifier.weight(1f))
                                        IconButton(
                                            onClick = {
                                                if (searchQuery.isNotBlank()) {
                                                    val curPos = (textFieldValue.selection.start - 1).coerceAtLeast(0)
                                                    var prevIdx = textFieldValue.text.lastIndexOf(searchQuery, curPos, ignoreCase = ignoreCaseFlag)
                                                    if (prevIdx == -1) {
                                                        prevIdx = textFieldValue.text.lastIndexOf(searchQuery, ignoreCase = ignoreCaseFlag)
                                                    }
                                                    if (prevIdx != -1) {
                                                        textFieldValue = textFieldValue.copy(
                                                            selection = TextRange(prevIdx, prevIdx + searchQuery.length)
                                                        )
                                                        val line = textFieldValue.text.substring(0, prevIdx).count { it == '\n' } + 1
                                                        val lineHeightPx = with(density) { 22.sp.toPx() }
                                                        val targetScroll = ((line - 3).coerceAtLeast(0) * lineHeightPx).toInt()
                                                        coroutineScope.launch {
                                                            editorVerticalScroll.scrollTo(targetScroll)
                                                        }
                                                    } else {
                                                        viewModel.showToast("No matches for '$searchQuery'")
                                                    }
                                                }
                                            },
                                            modifier = Modifier.testTag("find_prev_button")
                                        ) {
                                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Find Previous", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                if (searchQuery.isNotBlank()) {
                                                    val curPos = textFieldValue.selection.end
                                                    var nextIdx = textFieldValue.text.indexOf(searchQuery, curPos, ignoreCase = ignoreCaseFlag)
                                                    if (nextIdx == -1) {
                                                        nextIdx = textFieldValue.text.indexOf(searchQuery, 0, ignoreCase = ignoreCaseFlag)
                                                    }
                                                    if (nextIdx != -1) {
                                                        textFieldValue = textFieldValue.copy(
                                                            selection = TextRange(nextIdx, nextIdx + searchQuery.length)
                                                        )
                                                        val line = textFieldValue.text.substring(0, nextIdx).count { it == '\n' } + 1
                                                        val lineHeightPx = with(density) { 22.sp.toPx() }
                                                        val targetScroll = ((line - 3).coerceAtLeast(0) * lineHeightPx).toInt()
                                                        coroutineScope.launch {
                                                            editorVerticalScroll.scrollTo(targetScroll)
                                                        }
                                                    } else {
                                                        viewModel.showToast("No matches for '$searchQuery'")
                                                    }
                                                }
                                            },
                                            modifier = Modifier.testTag("find_next_button")
                                        ) {
                                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Find Next", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { showFindReplace = false },
                                            modifier = Modifier.testTag("close_find_replace_button")
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Close", modifier = Modifier.size(16.dp))
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = replaceQuery,
                                            onValueChange = { replaceQuery = it },
                                            placeholder = { Text("Replace with...", fontSize = 12.sp) },
                                            singleLine = true,
                                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("replace_input"),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                if (searchQuery.isNotBlank()) {
                                                    val ignoreCase = !matchCase
                                                    val selectedText = if (!textFieldValue.selection.collapsed) {
                                                        val s = textFieldValue.selection.min.coerceIn(0, textFieldValue.text.length)
                                                        val e = textFieldValue.selection.max.coerceIn(0, textFieldValue.text.length)
                                                        textFieldValue.text.substring(s, e)
                                                    } else ""
                                                    if (selectedText.equals(searchQuery, ignoreCase = ignoreCase)) {
                                                        pushUndoSnapshot(textFieldValue)
                                                        redoStack.clear()
                                                        val start = textFieldValue.selection.min
                                                        val end = textFieldValue.selection.max
                                                        val newText = textFieldValue.text.substring(0, start) + replaceQuery + textFieldValue.text.substring(end)
                                                        textFieldValue = TextFieldValue(
                                                            text = newText,
                                                            selection = TextRange(start + replaceQuery.length)
                                                        )
                                                        viewModel.updateFileContent(activeFilePath, newText)
                                                    }
                                                    val curPos = textFieldValue.selection.end
                                                    var nextIdx = textFieldValue.text.indexOf(searchQuery, curPos, ignoreCase = ignoreCase)
                                                    if (nextIdx == -1) nextIdx = textFieldValue.text.indexOf(searchQuery, 0, ignoreCase = ignoreCase)
                                                    if (nextIdx != -1) {
                                                        textFieldValue = textFieldValue.copy(
                                                            selection = TextRange(nextIdx, nextIdx + searchQuery.length)
                                                        )
                                                    }
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            modifier = Modifier.heightIn(min = 48.dp).testTag("replace_button")
                                        ) {
                                            Text("Replace", fontSize = 11.sp, maxLines = 1, softWrap = false)
                                        }
                                        Button(
                                            onClick = {
                                                val ignoreCase = !matchCase
                                                if (searchQuery.isNotBlank() && textFieldValue.text.contains(searchQuery, ignoreCase = ignoreCase)) {
                                                    pushUndoSnapshot(textFieldValue)
                                                    redoStack.clear()
                                                    val newText = textFieldValue.text.replace(searchQuery, replaceQuery, ignoreCase = ignoreCase)
                                                    textFieldValue = TextFieldValue(text = newText, selection = TextRange(0))
                                                    viewModel.updateFileContent(activeFilePath, newText)
                                                    viewModel.showToast("Replaced all occurrences")
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            modifier = Modifier.heightIn(min = 48.dp).testTag("replace_all_button")
                                        ) {
                                            Text("All", fontSize = 11.sp, maxLines = 1, softWrap = false)
                                        }
                                    }

                                    // Language-aware quick snippets strip
                                    val snippets = remember(activeFilePath) {
                                        val ext = activeFilePath.substringAfterLast('.', "").lowercase()
                                        when (ext) {
                                            "html", "htm" -> listOf(
                                                "Card Div" to "<section class=\"card\">\n  <h2>Title</h2>\n  <p>Description</p>\n</section>\n",
                                                "Button" to "<button type=\"button\" onclick=\"\">Action</button>\n",
                                                "Flex Row" to "<div style=\"display:flex;gap:12px;align-items:center;\">\n  \n</div>\n"
                                            )
                                            "css" -> listOf(
                                                "Flex Center" to "display: flex;\nalign-items: center;\njustify-content: center;\n",
                                                "Grid 2-Col" to "display: grid;\ngrid-template-columns: repeat(2, 1fr);\ngap: 12px;\n",
                                                "Media Phone" to "@media (max-width: 600px) {\n  \n}\n"
                                            )
                                            "js", "mjs", "ts" -> listOf(
                                                "Fetch JSON" to "async function loadData(url) {\n  const res = await fetch(url);\n  if (!res.ok) throw new Error(res.statusText);\n  return res.json();\n}\n",
                                                "Click Handler" to "document.querySelector('#btn')?.addEventListener('click', () => {\n  \n});\n",
                                                "Try/Catch" to "try {\n  \n} catch (err) {\n  console.error(err);\n}\n"
                                            )
                                            "kt" -> listOf(
                                                "Composable" to "@Composable\nfun MySection(modifier: Modifier = Modifier) {\n    Column(\n        modifier = modifier.padding(16.dp),\n        verticalArrangement = Arrangement.spacedBy(8.dp)\n    ) {\n        Text(\"Hello Compose\")\n    }\n}\n",
                                                "Scaffold" to "Scaffold(\n    topBar = { TopAppBar(title = { Text(\"Screen\") }) }\n) { innerPadding ->\n    Column(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp)) {\n        \n    }\n}\n",
                                                "LazyColumn" to "LazyColumn(\n    contentPadding = PaddingValues(16.dp),\n    verticalArrangement = Arrangement.spacedBy(8.dp)\n) {\n    items(items) { item ->\n        Text(text = item.toString())\n    }\n}\n",
                                                "TextField" to "OutlinedTextField(\n    value = text,\n    onValueChange = { text = it },\n    label = { Text(\"Label\") },\n    singleLine = true,\n    modifier = Modifier.fillMaxWidth()\n)\n",
                                                "State" to "var value by remember { mutableStateOf(\"\") }\n",
                                                "Launch" to "LaunchedEffect(Unit) {\n    \n}\n"
                                            )
                                            else -> listOf(
                                                "Comment" to "/* TODO: implement */\n"
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Snippets:",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        snippets.forEach { (label, body) ->
                                            AssistChip(
                                                onClick = {
                                                    pushUndoSnapshot(textFieldValue)
                                                    redoStack.clear()
                                                    val pos = textFieldValue.selection.start.coerceIn(0, textFieldValue.text.length)
                                                    val updated = textFieldValue.text.substring(0, pos) + body + textFieldValue.text.substring(pos)
                                                    textFieldValue = TextFieldValue(
                                                        text = updated,
                                                        selection = TextRange(pos + body.length)
                                                    )
                                                    viewModel.updateFileContent(activeFilePath, updated)
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    viewModel.showToast("Inserted $label snippet")
                                                },
                                                label = { Text(label, fontSize = 11.sp) },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            val gutterWidth = when {
                                !showLineNumbers -> 0.dp
                                lineCount >= 1000 -> 46.dp
                                lineCount >= 100 -> 38.dp
                                else -> 32.dp
                            }
                            val minEditorWidth = (maxWidth - gutterWidth - 20.dp).coerceAtLeast(180.dp)

                            val lineHeightSp = 22.sp
                            val lineHeightPx = with(density) { lineHeightSp.toPx() }
                            val errorColor = MaterialTheme.colorScheme.error
                            val warnColor = Color(0xFFF59E0B)

                            val gutterLazyListState = rememberLazyListState()

                            LaunchedEffect(editorVerticalScroll.value, lineHeightPx) {
                                if (lineHeightPx > 0f) {
                                    val lineIndex = (editorVerticalScroll.value / lineHeightPx).toInt()
                                    val scrollOffset = (editorVerticalScroll.value % lineHeightPx).toInt()
                                    gutterLazyListState.scrollToItem(lineIndex, scrollOffset)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (showLineNumbers) {
                                    LazyColumn(
                                        state = gutterLazyListState,
                                        userScrollEnabled = false,
                                        modifier = Modifier
                                            .width(gutterWidth)
                                            .fillMaxHeight()
                                            .background(editorColorScheme.gutterBackground)
                                            .testTag("code_line_numbers"),
                                        contentPadding = PaddingValues(top = 12.dp, bottom = 12.dp)
                                    ) {
                                        items(lineCount, key = { it }) { index ->
                                            val lineNum = index + 1
                                            val isCurrentLine = lineNum == currentLine
                                            val diags = diagnosticsByLine[lineNum]
                                            val hasErr = diags?.any { it.severity == DiagnosticSeverity.ERROR } == true
                                            val hasWarn = diags?.any { it.severity == DiagnosticSeverity.WARNING } == true

                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(with(density) { lineHeightPx.toDp() })
                                                    .background(
                                                        when {
                                                            hasErr -> errorColor.copy(alpha = 0.22f)
                                                            hasWarn -> warnColor.copy(alpha = 0.22f)
                                                            isCurrentLine -> editorColorScheme.gutterCurrentLineBackground
                                                            else -> Color.Transparent
                                                        }
                                                    )
                                                    .padding(end = 8.dp),
                                                contentAlignment = Alignment.CenterEnd
                                            ) {
                                                Text(
                                                    text = "$lineNum",
                                                    color = if (isCurrentLine) editorColorScheme.editorText else editorColorScheme.gutterText,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 14.sp,
                                                    lineHeight = lineHeightSp,
                                                    textAlign = TextAlign.End
                                                )
                                            }
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .fillMaxHeight()
                                            .background(editorColorScheme.gutterDivider)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .verticalScroll(editorVerticalScroll)
                                        .horizontalScroll(editorHorizontalScroll)
                                        .padding(horizontal = 12.dp, vertical = 12.dp)
                                ) {
                                    BasicTextField(
                                        value = textFieldValue,
                                        onValueChange = { newValue ->
                                            val textChanged = newValue.text != textFieldValue.text
                                            if (!isUndoRedoAction && textChanged) {
                                                pushUndoSnapshot(textFieldValue)
                                                redoStack.clear()
                                            }
                                            isUndoRedoAction = false
                                            textFieldValue = newValue
                                            if (textChanged) {
                                                viewModel.updateFileContent(activeFilePath, newValue.text)
                                                if (aiCompletionState.suggestions.isNotEmpty() || aiCompletionState.error != null) {
                                                    viewModel.clearAiCompletions()
                                                }
                                                showCompletionDropdown = CodeAutocompleteEngine.shouldAutoTriggerDropdown(
                                                    code = newValue.text,
                                                    cursor = newValue.selection.end,
                                                    filePath = activeFilePath
                                                )
                                            } else if (showCompletionDropdown && newValue.selection != textFieldValue.selection) {
                                                showCompletionDropdown = CodeAutocompleteEngine.shouldAutoTriggerDropdown(
                                                    code = newValue.text,
                                                    cursor = newValue.selection.end,
                                                    filePath = activeFilePath
                                                )
                                            }
                                        },
                                        onTextLayout = { textLayoutResult = it },
                                        visualTransformation = syntaxHighlighter,
                                        textStyle = TextStyle(
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 14.sp,
                                            lineHeight = 22.sp,
                                            color = editorColorScheme.editorText
                                        ),
                                        cursorBrush = SolidColor(editorColorScheme.cursorColor),
                                        modifier = Modifier
                                            .widthIn(min = minEditorWidth)
                                            .fillMaxSize()
                                            .testTag("code_editor")
                                    )
                                }
                            }

                            val editorWidthPx = with(density) { maxWidth.toPx() }
                            val editorHeightPx = with(density) { maxHeight.toPx() }
                            val dropdownWidthDp = (maxWidth.value.toInt() - 16).coerceAtLeast(160).coerceAtMost(320)
                            val maxDropdownHeightDp = (maxHeight.value.toInt() * 0.55f).roundToInt().coerceIn(120, 230)
                            val dropdownWidthPx = with(density) { dropdownWidthDp.dp.toPx() }
                            val estimatedDropdownHeightPx = with(density) { (maxDropdownHeightDp + 34).dp.toPx() }
                            val gutterOffsetPx = with(density) { (if (showLineNumbers) gutterWidth + 1.dp else 0.dp).toPx() }
                            val contentPaddingX = with(density) { 12.dp.toPx() }
                            val contentPaddingY = with(density) { 12.dp.toPx() }
                            val minPadPx = with(density) { 8.dp.toPx() }

                            val dropdownOffset = remember(
                                textLayoutResult,
                                textFieldValue.selection,
                                editorVerticalScroll.value,
                                editorHorizontalScroll.value,
                                gutterOffsetPx,
                                editorWidthPx,
                                editorHeightPx,
                                dropdownWidthPx,
                                estimatedDropdownHeightPx
                            ) {
                                val safeCursor = textFieldValue.selection.end.coerceIn(0, textFieldValue.text.length)
                                val layout = textLayoutResult
                                if (layout != null && safeCursor <= layout.layoutInput.text.length) {
                                    val rect = layout.getCursorRect(safeCursor)
                                    val caretX = gutterOffsetPx + contentPaddingX + rect.left - editorHorizontalScroll.value
                                    val caretTop = contentPaddingY + rect.top - editorVerticalScroll.value
                                    val caretBottom = contentPaddingY + rect.bottom - editorVerticalScroll.value
                                    val x = caretX.coerceIn(minPadPx, (editorWidthPx - dropdownWidthPx - minPadPx).coerceAtLeast(minPadPx))
                                    val placeBelow = caretBottom + estimatedDropdownHeightPx <= editorHeightPx || caretTop < editorHeightPx * 0.45f
                                    val y = if (placeBelow) {
                                        (caretBottom + 4f).coerceIn(minPadPx, (editorHeightPx - minPadPx - 100f).coerceAtLeast(minPadPx))
                                    } else {
                                        (caretTop - estimatedDropdownHeightPx - 4f).coerceAtLeast(minPadPx)
                                    }
                                    IntOffset(x.roundToInt(), y.roundToInt())
                                } else {
                                    IntOffset(
                                        (gutterOffsetPx + contentPaddingX).roundToInt(),
                                        with(density) { 36.dp.toPx() }.roundToInt()
                                    )
                                }
                            }

                            EditorCompletionDropdown(
                                visible = showCompletionDropdown,
                                context = activeContext,
                                suggestions = mergedSuggestions,
                                typedPrefix = typedPrefix,
                                isAiLoading = aiCompletionState.isLoading,
                                offset = dropdownOffset,
                                dropdownWidthDp = dropdownWidthDp,
                                maxListHeightDp = maxDropdownHeightDp,
                                editorScheme = editorColorScheme,
                                onSelectSuggestion = { suggestion ->
                                    val updated = CodeAutocompleteEngine.applySuggestion(
                                        current = textFieldValue,
                                        suggestion = suggestion
                                    )
                                    textFieldValue = updated
                                    viewModel.updateFileContent(activeFilePath, updated.text)
                                    showCompletionDropdown = false
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (aiCompletionState.suggestions.isNotEmpty()) {
                                        viewModel.clearAiCompletions()
                                    }
                                },
                                onRequestAi = {
                                    viewModel.requestAiCompletions(
                                        code = textFieldValue.text,
                                        cursorIndex = textFieldValue.selection.end,
                                        filePath = activeFilePath
                                    )
                                },
                                onDismiss = { showCompletionDropdown = false }
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = showRefactorPanel && !overlayRefactorPanel) {
                    CodeRefactorSidePanel(
                        activeFilePath = activeFilePath,
                        fullCode = textFieldValue.text,
                        selectedCode = selectedSnippet,
                        selectionStart = selMin,
                        selectionEnd = selMax,
                        state = aiRefactorState,
                        onRequestRefactor = { path, code, scope, goal, custom, sStart, sEnd ->
                            viewModel.requestRefactoring(path, code, scope, goal, custom, sStart, sEnd)
                        },
                        onApplyProposal = { proposal ->
                            pushUndoSnapshot(textFieldValue)
                            val updated = viewModel.applyRefactorProposal(proposal)
                            textFieldValue = TextFieldValue(text = updated)
                            viewModel.showToast("Refactoring applied to $activeFilePath")
                        },
                        onCancelRefactor = { viewModel.cancelRefactor() },
                        onDismissPanel = {
                            showRefactorPanel = false
                            viewModel.dismissRefactor()
                        },
                        onRetryRefactor = { viewModel.retryLastRefactor() },
                        onShowToast = { viewModel.showToast(it) },
                        modifier = Modifier
                            .width(refactorPanelWidth)
                            .fillMaxHeight()
                    )
                }
            }

            if (overlaySidebar && showFileTreeSidebar) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black.copy(alpha = 0.42f))
                        .clickable { showFileTreeSidebar = false }
                ) {
                    FileTreeSidebar(
                        projectFiles = projectFiles,
                        activeFilePath = activeFilePath,
                        onSelectFile = { path ->
                            viewModel.selectFile(path)
                            viewModel.clearAiCompletions()
                            showFileTreeSidebar = false
                        },
                        onCreateFile = handleCreateFile,
                        onRenameFile = handleRenameFile,
                        onDeleteFile = handleDeleteFile,
                        onExportZip = { viewModel.openWorkspaceExportSheet() },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .width(sidebarWidth)
                            .fillMaxHeight()
                            .clickable(enabled = false) {}
                    )
                }
            }

            if (overlayRefactorPanel && showRefactorPanel) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black.copy(alpha = 0.42f))
                        .clickable {
                            showRefactorPanel = false
                            viewModel.dismissRefactor()
                        }
                ) {
                    CodeRefactorSidePanel(
                        activeFilePath = activeFilePath,
                        fullCode = textFieldValue.text,
                        selectedCode = selectedSnippet,
                        selectionStart = selMin,
                        selectionEnd = selMax,
                        state = aiRefactorState,
                        onRequestRefactor = { path, code, scope, goal, custom, sStart, sEnd ->
                            viewModel.requestRefactoring(path, code, scope, goal, custom, sStart, sEnd)
                        },
                        onApplyProposal = { proposal ->
                            pushUndoSnapshot(textFieldValue)
                            val updated = viewModel.applyRefactorProposal(proposal)
                            textFieldValue = TextFieldValue(text = updated)
                            viewModel.showToast("Refactoring applied to $activeFilePath")
                        },
                        onCancelRefactor = { viewModel.cancelRefactor() },
                        onDismissPanel = {
                            showRefactorPanel = false
                            viewModel.dismissRefactor()
                        },
                        onRetryRefactor = { viewModel.retryLastRefactor() },
                        onShowToast = { viewModel.showToast(it) },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(refactorPanelWidth)
                            .fillMaxHeight()
                            .clickable(enabled = false) {}
                    )
                }
            }
        }

        // Bottom status indicator
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Ln $currentLine, Col ${(textFieldValue.selection.end - textFieldValue.text.lastIndexOf('\n', (textFieldValue.selection.end - 1).coerceAtLeast(0))).coerceAtLeast(1)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    maxLines = 1,
                    softWrap = false,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { showThemePickerSheet = true }
                        .testTag("editor_theme_status_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(editorColorScheme.syntaxPalette.keyword)
                        )
                        Text(
                            text = aiSettings.editorTheme.displayName,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(start = 8.dp)
            ) {
                Text(
                    text = "$lineCount lines · ${activeContent.length} chars · ${compilationStatus.statusHeadline}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = if (compilationStatus.errorCount > 0) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Basic syntax checks only - not a real compiler",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 4. Buttons Row: 56.dp each, Corner 16.dp, 12.dp spacing, equal weight 1f
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Outline Amber, Play icon + "Run Preview" White/Black
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.refreshPreviewNow()
                    viewModel.selectTab(1)
                },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.5.dp, accentPalette.primary),
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .testTag("code_run_preview_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = accentPalette.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Run Preview",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Right: Filled Amber, Download icon + "Build APK" Black Bold
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.openBuildApkDialog()
                },
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                shadowElevation = if (isLightMode) 4.dp else 0.dp,
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .testTag("code_build_apk_button")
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
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            tint = accentPalette.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Build APK",
                            color = accentPalette.onPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun lineStartOffset(text: String, targetLine: Int): Int {
    if (targetLine <= 1 || text.isEmpty()) return 0
    var line = 1
    for (i in text.indices) {
        if (text[i] == '\n') {
            line++
            if (line == targetLine) {
                return (i + 1).coerceAtMost(text.length)
            }
        }
    }
    return text.length
}

@Composable
fun CodeSuggestionChip(
    suggestion: CodeSuggestion,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAi = suggestion.kind == SuggestionKind.AI
    val badgeColor = if (isAi) MaterialTheme.colorScheme.secondary else suggestionKindColor(suggestion.kind)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (isAi) {
            MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.background
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isAi) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = 36.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = suggestion.kind.badge,
                color = badgeColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Column {
                Text(
                    text = suggestion.label,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = suggestion.detail,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
