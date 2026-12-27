package com.example.apkgod.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apkgod.data.CodeDiagnostic
import com.example.apkgod.data.CompilationPhase
import com.example.apkgod.data.CompilationStatus
import com.example.apkgod.data.DiagnosticSeverity
import com.example.apkgod.data.TerminalCommandEngine
import com.example.apkgod.data.TerminalLogEntry
import com.example.apkgod.data.TerminalLogHelper
import com.example.apkgod.data.TerminalLogType
import com.example.apkgod.viewmodel.ConsoleLogLevel
import com.example.apkgod.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val TERMINAL_TIME_FORMATTER = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

private val CONSOLE_QUICK_PRESETS = listOf(
    "./gradlew assembleRelease",
    "./gradlew lint",
    "./gradlew test",
    "check",
    "status",
    "ls",
    "tree",
    "help",
    "clear"
)

private val CONSOLE_FILTER_TYPES = listOf(
    TerminalLogType.ALL,
    TerminalLogType.BUILD,
    TerminalLogType.ERROR,
    TerminalLogType.AI,
    TerminalLogType.EXECUTION,
    TerminalLogType.NETWORK,
    TerminalLogType.SYSTEM
)

private enum class ConsoleViewMode(val label: String) {
    GRADLE_CONSOLE("Gradle Console"),
    SHELL_TERMINAL("Shell Terminal")
}

private object TerminalPalette {
    val ShellBg = Color(0xFF0A0F18)
    val CardBg = Color(0xFF0D131F)
    val ViewportBg = Color(0xFF050911)
    val DockBg = Color(0xFF0B111D)
    val SurfaceElevated = Color(0xFF141C2B)
    val Border = Color(0xFF232E42)
    val BorderFocused = Color(0xFF3FB950)
    val TextPrimary = Color(0xFFF0F6FC)
    val TextSecondary = Color(0xFF8B99AE)
    val TextMuted = Color(0xFF5D6B82)
    val AccentCyan = Color(0xFF38BDF8)
    val AccentGreen = Color(0xFF3FB950)
    val AccentGreenDeep = Color(0xFF16A34A)
    val AccentRed = Color(0xFFF87171)
    val AccentAmber = Color(0xFFFBBF24)
}

@Composable
fun TerminalScreen(
    viewModel: MainViewModel,
    isImeVisible: Boolean = false,
    modifier: Modifier = Modifier
) {
    val terminalLogs by viewModel.terminalLogs.collectAsState()
    val totalErrors by viewModel.totalErrorCount.collectAsState()
    val compilationStatus by viewModel.compilationStatus.collectAsState()
    val projectFiles by viewModel.projectFiles.collectAsState()
    val commandHistory by viewModel.terminalCommandHistory.collectAsState()
    val isCommandRunning by viewModel.isTerminalCommandRunning.collectAsState()
    val activeTaskName by viewModel.activeTerminalTaskName.collectAsState()
    val apkBuildState by viewModel.apkBuildState.collectAsState()
    val adaptiveSpec = LocalAdaptiveDisplaySpec.current

    var viewMode by rememberSaveable { mutableStateOf(ConsoleViewMode.GRADLE_CONSOLE) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(
                horizontal = if (adaptiveSpec.isNarrowPhone) 8.dp else 12.dp,
                vertical = if (isImeVisible) 4.dp else 8.dp
            ),
        verticalArrangement = Arrangement.spacedBy(if (isImeVisible) 6.dp else 8.dp)
    ) {
        // Mode switcher stays accessible even when typing so users can switch cleanly
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = TerminalPalette.CardBg,
            border = BorderStroke(1.dp, TerminalPalette.Border),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("console_mode_switcher")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ConsoleViewMode.entries.forEach { mode ->
                    val selected = viewMode == mode
                    val icon = if (mode == ConsoleViewMode.GRADLE_CONSOLE) {
                        Icons.Default.AccountTree
                    } else {
                        Icons.Default.Terminal
                    }
                    Surface(
                        onClick = { viewMode = mode },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) Color(0xFF162235) else Color.Transparent,
                        border = if (selected) {
                            BorderStroke(1.dp, TerminalPalette.AccentCyan.copy(alpha = 0.6f))
                        } else {
                            null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag(
                                if (mode == ConsoleViewMode.GRADLE_CONSOLE) "console_mode_gradle_btn"
                                else "console_mode_shell_btn"
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) TerminalPalette.AccentCyan else TerminalPalette.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = mode.label,
                                color = if (selected) TerminalPalette.TextPrimary else TerminalPalette.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (mode == ConsoleViewMode.GRADLE_CONSOLE && totalErrors > 0) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(TerminalPalette.AccentRed)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (viewMode == ConsoleViewMode.GRADLE_CONSOLE) {
            GradleBuildConsoleView(
                terminalLogs = terminalLogs,
                projectFiles = projectFiles,
                apkBuildState = apkBuildState,
                isCommandRunning = isCommandRunning,
                activeTaskName = activeTaskName,
                onRunBuild = { viewModel.executeTerminalCommand("./gradlew assembleRelease") },
                onCancelBuild = {
                    if (isCommandRunning) {
                        viewModel.cancelTerminalCommand()
                    } else {
                        viewModel.cancelApkBuild()
                    }
                },
                onClearLogs = {
                    viewModel.clearTerminalLogs()
                    viewModel.showToast("Gradle console logs cleared")
                },
                onOpenAutoFixLogs = { viewModel.openCompilerLogAutoFixDialog() },
                onJumpToFile = { file, line -> viewModel.navigateToFile(file, line) },
                onFixIssueWithAi = { issue ->
                    val entry = TerminalLogEntry(
                        type = TerminalLogType.ERROR,
                        level = ConsoleLogLevel.ERROR,
                        tag = "GRADLE",
                        message = issue.rawLine,
                        source = issue.filePath,
                        lineNumber = issue.lineNumber
                    )
                    viewModel.fixTerminalErrorWithAi(entry)
                },
                onCopiedToast = { msg -> viewModel.showToast(msg) },
                modifier = Modifier.weight(1f)
            )
        } else {
            // Compact single-row workspace strip auto-collapses while keyboard is open
            AnimatedVisibility(
                visible = !isImeVisible,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                CompactWorkspaceActionBar(
                    status = compilationStatus,
                    hasProjectFiles = projectFiles.isNotEmpty(),
                    terminalErrorCount = totalErrors,
                    isCommandRunning = isCommandRunning,
                    activeTaskName = activeTaskName,
                    onRunCheck = { viewModel.executeTerminalCommand("check") },
                    onRunGradleBuild = { viewModel.executeTerminalCommand("./gradlew assembleRelease") },
                    onRunLint = { viewModel.executeTerminalCommand("./gradlew lint") },
                    onRunTest = { viewModel.executeTerminalCommand("./gradlew test") },
                    onBuildApk = { viewModel.openBuildApkDialog() },
                    onFixAllWithAi = { viewModel.fixAllErrorsWithAi() },
                    onOpenAutoFixLogs = { viewModel.openCompilerLogAutoFixDialog() },
                    onJumpToDiagnostic = { viewModel.navigateToDiagnostic(it) },
                    onFixDiagnosticWithAi = { viewModel.fixDiagnosticWithAi(it) }
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TerminalPalette.CardBg,
                border = BorderStroke(1.dp, TerminalPalette.Border),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("terminal_tab_surface")
            ) {
                TerminalConsoleContent(
                    terminalLogs = terminalLogs,
                    totalErrors = totalErrors,
                    projectFiles = projectFiles,
                    commandHistory = commandHistory,
                    isCommandRunning = isCommandRunning,
                    activeTaskName = activeTaskName,
                    isImeVisible = isImeVisible,
                    showHeader = true,
                    onClose = null,
                    onClearLogs = {
                        viewModel.clearTerminalLogs()
                        viewModel.showToast("Terminal logs cleared")
                    },
                    onCancelCommand = { viewModel.cancelTerminalCommand() },
                    onFixAllErrorsWithAi = { viewModel.fixAllTerminalErrorsWithAi() },
                    onFixSingleErrorWithAi = { entry -> viewModel.fixTerminalErrorWithAi(entry) },
                    onNavigateToSource = { file, line -> viewModel.navigateToFile(file, line) },
                    onExecuteCommand = { cmd -> viewModel.executeTerminalCommand(cmd) },
                    onCopiedToast = { msg -> viewModel.showToast(msg) },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun CompactWorkspaceActionBar(
    status: CompilationStatus,
    hasProjectFiles: Boolean,
    terminalErrorCount: Int,
    isCommandRunning: Boolean,
    activeTaskName: String?,
    onRunCheck: () -> Unit,
    onRunGradleBuild: () -> Unit,
    onRunLint: () -> Unit,
    onRunTest: () -> Unit,
    onBuildApk: () -> Unit,
    onFixAllWithAi: () -> Unit,
    onOpenAutoFixLogs: () -> Unit,
    onJumpToDiagnostic: (CodeDiagnostic) -> Unit,
    onFixDiagnosticWithAi: (CodeDiagnostic) -> Unit
) {
    var showDiagnostics by remember { mutableStateOf(false) }

    LaunchedEffect(status.errorCount) {
        if (status.errorCount > 0) {
            showDiagnostics = true
        }
    }

    val (accentColor, statusLabel, statusIcon) = when {
        isCommandRunning ->
            Triple(TerminalPalette.AccentCyan, activeTaskName?.take(14) ?: "Running…", Icons.Default.Terminal)
        status.phase == CompilationPhase.COMPILING || status.isWebViewLoading ->
            Triple(Color(0xFF58A6FF), "Checking…", Icons.Default.Terminal)
        status.errorCount > 0 ->
            Triple(TerminalPalette.AccentRed, "${status.errorCount} Err", Icons.Default.ErrorOutline)
        status.warningCount > 0 ->
            Triple(TerminalPalette.AccentAmber, "${status.warningCount} Warn", Icons.Default.WarningAmber)
        hasProjectFiles ->
            Triple(TerminalPalette.AccentGreen, "Clean", Icons.Default.CheckCircle)
        else ->
            Triple(TerminalPalette.TextSecondary, "Idle", Icons.Default.Terminal)
    }

    val anyFixableIssues = status.errorCount > 0 || status.warningCount > 0 || terminalErrorCount > 0

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TerminalPalette.ShellBg,
        border = BorderStroke(1.dp, if (status.errorCount > 0) accentColor.copy(alpha = 0.5f) else TerminalPalette.Border),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("console_compile_summary_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accentColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(enabled = status.diagnostics.isNotEmpty()) {
                            showDiagnostics = !showDiagnostics
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = statusLabel,
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = statusLabel,
                            color = accentColor,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (status.diagnostics.isNotEmpty()) {
                            Icon(
                                imageVector = if (showDiagnostics) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (showDiagnostics) "Hide diagnostics" else "Show diagnostics",
                                tint = accentColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(22.dp)
                        .background(TerminalPalette.Border)
                )

                BuildTaskActionChip(
                    label = "Build",
                    icon = Icons.Default.PlayArrow,
                    contentDescription = "Run Gradle assembleRelease build",
                    tint = TerminalPalette.AccentGreen,
                    containerColor = Color(0xFF064E3B).copy(alpha = 0.55f),
                    borderColor = TerminalPalette.AccentGreen.copy(alpha = 0.45f),
                    enabled = !isCommandRunning,
                    onClick = onRunGradleBuild,
                    testTag = "terminal_run_gradle_build_btn"
                )

                BuildTaskActionChip(
                    label = "Lint",
                    icon = Icons.Default.Verified,
                    contentDescription = "Run Gradle lint check",
                    tint = TerminalPalette.AccentCyan,
                    containerColor = TerminalPalette.SurfaceElevated,
                    borderColor = TerminalPalette.Border,
                    enabled = hasProjectFiles && !isCommandRunning,
                    onClick = onRunLint,
                    testTag = "terminal_run_lint_btn"
                )

                BuildTaskActionChip(
                    label = "Test",
                    icon = Icons.Default.Science,
                    contentDescription = "Run workspace verification tests",
                    tint = TerminalPalette.AccentAmber,
                    containerColor = TerminalPalette.SurfaceElevated,
                    borderColor = TerminalPalette.Border,
                    enabled = hasProjectFiles && !isCommandRunning,
                    onClick = onRunTest,
                    testTag = "terminal_run_test_btn"
                )

                BuildTaskActionChip(
                    label = "Check",
                    icon = Icons.Default.Refresh,
                    contentDescription = "Run compilation check",
                    tint = Color(0xFF60A5FA),
                    containerColor = TerminalPalette.SurfaceElevated,
                    borderColor = TerminalPalette.Border,
                    enabled = hasProjectFiles,
                    onClick = onRunCheck,
                    testTag = "console_run_check_btn"
                )

                BuildTaskActionChip(
                    label = "APK",
                    icon = Icons.Default.Android,
                    contentDescription = "Open APK build dialog",
                    tint = Color(0xFFC084FC),
                    containerColor = Color(0xFF2E1065).copy(alpha = 0.65f),
                    borderColor = Color(0xFFA855F7).copy(alpha = 0.5f),
                    enabled = true,
                    onClick = onBuildApk,
                    testTag = "console_build_apk_btn"
                )

                if (anyFixableIssues) {
                    BuildTaskActionChip(
                        label = "Fix AI",
                        icon = Icons.Default.AutoAwesome,
                        contentDescription = "Fix issues with AI",
                        tint = Color(0xFFFCA5A5),
                        containerColor = Color(0xFF7F1D1D),
                        borderColor = TerminalPalette.AccentRed.copy(alpha = 0.55f),
                        enabled = true,
                        onClick = onFixAllWithAi,
                        testTag = "console_fix_all_ai_btn"
                    )
                }

                BuildTaskActionChip(
                    label = "Auto-Fix",
                    icon = Icons.Default.AutoFixHigh,
                    contentDescription = "Parse compiler logs and auto-apply AI fixes",
                    tint = Color(0xFF5EEAD4),
                    containerColor = Color(0xFF134E4A).copy(alpha = 0.7f),
                    borderColor = Color(0xFF2DD4BF).copy(alpha = 0.5f),
                    enabled = hasProjectFiles,
                    onClick = onOpenAutoFixLogs,
                    testTag = "terminal_auto_fix_logs_btn"
                )
            }

            AnimatedVisibility(visible = showDiagnostics && status.diagnostics.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 160.dp)
                        .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(TerminalPalette.ViewportBg)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(status.diagnostics, key = { it.id }) { diag ->
                            val isErr = diag.severity == DiagnosticSeverity.ERROR
                            val diagColor = when (diag.severity) {
                                DiagnosticSeverity.ERROR -> TerminalPalette.AccentRed
                                DiagnosticSeverity.WARNING -> TerminalPalette.AccentAmber
                                DiagnosticSeverity.INFO -> Color(0xFF60A5FA)
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = diagColor.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, diagColor.copy(alpha = 0.32f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = diagColor.copy(alpha = 0.18f)
                                    ) {
                                        Text(
                                            text = if (isErr) "ERR" else "WARN",
                                            color = diagColor,
                                            fontSize = 9.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${diag.filePath}:${diag.lineNumber} • ${diag.code}",
                                            color = TerminalPalette.TextSecondary,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = diag.message,
                                            color = if (isErr) Color(0xFFFCA5A5) else Color(0xFFFDE68A),
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        onClick = { onJumpToDiagnostic(diag) },
                                        shape = RoundedCornerShape(6.dp),
                                        color = TerminalPalette.SurfaceElevated,
                                        border = BorderStroke(1.dp, TerminalPalette.Border),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Code,
                                                contentDescription = "Go to ${diag.filePath}",
                                                tint = Color(0xFF60A5FA),
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "Go",
                                                color = Color(0xFF93C5FD),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Surface(
                                        onClick = { onFixDiagnosticWithAi(diag) },
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFF7F1D1D),
                                        border = BorderStroke(1.dp, TerminalPalette.AccentRed.copy(alpha = 0.55f)),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AutoAwesome,
                                                contentDescription = "Fix diagnostic with AI",
                                                tint = Color(0xFFFCA5A5),
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "Fix",
                                                color = Color(0xFFFCA5A5),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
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
}

@Composable
private fun BuildTaskActionChip(
    label: String,
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    containerColor: Color,
    borderColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        color = if (enabled) containerColor else containerColor.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, if (enabled) borderColor else borderColor.copy(alpha = 0.3f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) tint else tint.copy(alpha = 0.45f),
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                color = if (enabled) Color(0xFFE2E8F0) else Color(0xFF64748B),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun TerminalConsoleContent(
    terminalLogs: List<TerminalLogEntry>,
    totalErrors: Int,
    projectFiles: Map<String, String> = emptyMap(),
    commandHistory: List<String> = emptyList(),
    isCommandRunning: Boolean = false,
    activeTaskName: String? = null,
    isImeVisible: Boolean = false,
    showHeader: Boolean = true,
    onClose: (() -> Unit)? = null,
    onClearLogs: () -> Unit,
    onCancelCommand: (() -> Unit)? = null,
    onFixAllErrorsWithAi: () -> Unit,
    onFixSingleErrorWithAi: (TerminalLogEntry) -> Unit,
    onNavigateToSource: ((String, Int) -> Unit)? = null,
    onExecuteCommand: (String) -> Unit,
    onCopiedToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboardManager = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val adaptiveSpec = LocalAdaptiveDisplaySpec.current

    var selectedCategory by remember { mutableStateOf(TerminalLogType.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var filtersExpanded by rememberSaveable { mutableStateOf(false) }
    var commandInput by remember { mutableStateOf("") }
    var isCommandFocused by remember { mutableStateOf(false) }
    var historyCursor by remember(commandHistory) { mutableIntStateOf(commandHistory.size) }
    var autoScrollEnabled by remember { mutableStateOf(true) }
    var showTimestamps by remember { mutableStateOf(false) }

    val projectFileKeys = remember(projectFiles) { projectFiles.keys }
    val filteredLogs = remember(terminalLogs, selectedCategory, searchQuery) {
        TerminalLogHelper.filterLogs(terminalLogs, selectedCategory, searchQuery)
    }

    val completionSuggestions = remember(commandInput, projectFiles) {
        if (commandInput.isBlank()) {
            emptyList()
        } else {
            TerminalCommandEngine.suggestCompletions(commandInput, projectFiles, limit = 6)
        }
    }

    val listState = rememberLazyListState()
    val hasActiveFilter = selectedCategory != TerminalLogType.ALL || searchQuery.isNotBlank()

    LaunchedEffect(filteredLogs.size, autoScrollEnabled, isImeVisible) {
        if (autoScrollEnabled && filteredLogs.isNotEmpty()) {
            listState.animateScrollToItem(filteredLogs.size - 1)
        }
    }

    // Automatically tuck the filter drawer away when typing a shell command so logs stay visible
    LaunchedEffect(isCommandFocused) {
        if (isCommandFocused && searchQuery.isBlank()) {
            filtersExpanded = false
        }
    }

    val submitCommand: (String) -> Unit = { raw ->
        val cmd = raw.trim()
        if (cmd.isNotEmpty()) {
            commandInput = ""
            historyCursor = commandHistory.size + 1
            onExecuteCommand(cmd)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    Column(modifier = modifier) {
        // 1. Sleek single-row header bar
        if (showHeader) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF111A2B), TerminalPalette.CardBg)
                        )
                    )
                    .padding(
                        start = if (adaptiveSpec.isNarrowPhone) 10.dp else 12.dp,
                        end = 4.dp,
                        top = 2.dp,
                        bottom = 2.dp
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(TerminalPalette.SurfaceElevated)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Terminal,
                            contentDescription = null,
                            tint = when {
                                isCommandRunning -> TerminalPalette.AccentCyan
                                totalErrors > 0 -> TerminalPalette.AccentRed
                                else -> TerminalPalette.AccentGreen
                            },
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Shell",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TerminalPalette.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isCommandRunning -> TerminalPalette.AccentCyan
                                            totalErrors > 0 -> TerminalPalette.AccentRed
                                            else -> TerminalPalette.AccentGreen
                                        }
                                    )
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = TerminalPalette.SurfaceElevated,
                                border = BorderStroke(1.dp, TerminalPalette.Border)
                            ) {
                                Text(
                                    text = "${filteredLogs.size} lines",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    color = TerminalPalette.TextSecondary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                        if (!isImeVisible) {
                            Text(
                                text = if (isCommandRunning && !activeTaskName.isNullOrBlank()) {
                                    "Running: $activeTaskName"
                                } else {
                                    "Workspace CLI • live output"
                                },
                                fontSize = 10.5.sp,
                                color = if (isCommandRunning) Color(0xFF7DD3FC) else TerminalPalette.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isCommandRunning && onCancelCommand != null) {
                        Surface(
                            onClick = onCancelCommand,
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF7F1D1D),
                            border = BorderStroke(1.dp, TerminalPalette.AccentRed.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("terminal_cancel_task_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Stop,
                                    contentDescription = "Cancel running build command",
                                    tint = Color(0xFFFCA5A5),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Stop",
                                    color = Color(0xFFFCA5A5),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    } else if (totalErrors > 0 && onClose != null) {
                        Surface(
                            onClick = onFixAllErrorsWithAi,
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF7F1D1D),
                            border = BorderStroke(1.dp, TerminalPalette.AccentRed.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("terminal_fix_all_ai_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "Fix terminal errors with AI",
                                    tint = Color(0xFFFCA5A5),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Fix AI",
                                    color = Color(0xFFFCA5A5),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { filtersExpanded = !filtersExpanded },
                        modifier = Modifier.testTag("terminal_toggle_filters_btn")
                    ) {
                        BadgedBox(
                            badge = {
                                if (hasActiveFilter) {
                                    Badge(
                                        containerColor = TerminalPalette.AccentCyan,
                                        modifier = Modifier.size(7.dp)
                                    )
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = if (filtersExpanded) "Hide log filters" else "Filter and search logs",
                                tint = if (filtersExpanded || hasActiveFilter) TerminalPalette.AccentCyan else TerminalPalette.TextSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            val allText = TerminalLogHelper.formatLogsForClipboard(filteredLogs)
                            clipboardManager.setText(AnnotatedString(allText))
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onCopiedToast("Copied ${filteredLogs.size} log lines")
                        },
                        modifier = Modifier.testTag("terminal_copy_all_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy logs",
                            tint = TerminalPalette.TextSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClearLogs()
                        },
                        modifier = Modifier.testTag("terminal_clear_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Clear logs",
                            tint = TerminalPalette.TextSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    if (onClose != null) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("terminal_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close terminal",
                                tint = TerminalPalette.TextPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = TerminalPalette.Border)
        }

        // 2. Collapsible Filter & Search drawer (keeps viewport clean and spacious)
        AnimatedVisibility(
            visible = filtersExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TerminalPalette.ShellBg)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(CONSOLE_FILTER_TYPES) { tab ->
                        val isSelected = selectedCategory == tab
                        val count = remember(terminalLogs, tab) {
                            TerminalLogHelper.countByType(terminalLogs, tab)
                        }
                        val badgeColor = terminalCategoryColor(tab)

                        Surface(
                            onClick = {
                                selectedCategory = tab
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) badgeColor.copy(alpha = 0.18f) else TerminalPalette.SurfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) badgeColor else TerminalPalette.Border
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("terminal_tab_${tab.name}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(badgeColor)
                                )
                                Text(
                                    text = tab.displayName,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) TerminalPalette.TextPrimary else TerminalPalette.TextSecondary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = "$count",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = badgeColor,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TerminalPalette.SurfaceElevated,
                        border = BorderStroke(1.dp, TerminalPalette.Border),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 42.dp)
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search logs",
                                tint = TerminalPalette.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                cursorBrush = SolidColor(TerminalPalette.AccentCyan),
                                textStyle = TextStyle(
                                    color = TerminalPalette.TextPrimary,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace
                                ),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("terminal_search_input"),
                                decorationBox = { innerTextField ->
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Filter logs…",
                                            color = TerminalPalette.TextMuted,
                                            fontSize = 11.5.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                    innerTextField()
                                }
                            )
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear search",
                                        tint = TerminalPalette.TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    FilterChip(
                        selected = showTimestamps,
                        onClick = { showTimestamps = !showTimestamps },
                        label = {
                            Text(
                                text = "Time",
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF1F6FEB).copy(alpha = 0.25f),
                            selectedLabelColor = Color(0xFF7DD3FC),
                            containerColor = TerminalPalette.SurfaceElevated,
                            labelColor = TerminalPalette.TextSecondary
                        ),
                        border = BorderStroke(1.dp, TerminalPalette.Border),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("terminal_timestamps_toggle")
                    )

                    FilterChip(
                        selected = autoScrollEnabled,
                        onClick = { autoScrollEnabled = !autoScrollEnabled },
                        label = {
                            Text(
                                text = "Follow",
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TerminalPalette.AccentGreenDeep,
                            selectedLabelColor = Color.White,
                            containerColor = TerminalPalette.SurfaceElevated,
                            labelColor = TerminalPalette.TextSecondary
                        ),
                        border = BorderStroke(1.dp, TerminalPalette.Border),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("terminal_autoscroll_toggle")
                    )
                }
            }
            HorizontalDivider(thickness = 1.dp, color = TerminalPalette.Border)
        }

        // 3. Full-bleed dark log viewport — guaranteed readable space
        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 84.dp)
                .fillMaxWidth()
                .background(TerminalPalette.ViewportBg)
                .testTag("terminal_log_output_container")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(visible = isCommandRunning) {
                    LinearProgressIndicator(
                        color = TerminalPalette.AccentCyan,
                        trackColor = TerminalPalette.SurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                    )
                }

                if (filteredLogs.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Terminal,
                                contentDescription = null,
                                tint = TerminalPalette.AccentGreen.copy(alpha = 0.8f),
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = if (searchQuery.isNotBlank()) "No logs matching '$searchQuery'" else "Shell Ready",
                                color = TerminalPalette.TextPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            if (!isImeVisible) {
                                Text(
                                    text = "Type a command below or tap a quick task.",
                                    color = TerminalPalette.TextSecondary,
                                    fontSize = 11.5.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(filteredLogs, key = { _, item -> item.id }) { index, entry ->
                            val sourceJumpable = onNavigateToSource != null &&
                                !entry.source.isNullOrBlank() &&
                                projectFileKeys.any {
                                    it.equals(entry.source, ignoreCase = true) ||
                                        it.endsWith("/${entry.source}", ignoreCase = true)
                                }
                            ColorCodedTerminalLogRow(
                                entry = entry,
                                showTimestamp = showTimestamps,
                                canJumpToSource = sourceJumpable,
                                onJumpToSource = {
                                    val src = entry.source
                                    if (src != null && onNavigateToSource != null) {
                                        onNavigateToSource(src, entry.lineNumber.coerceAtLeast(1))
                                    }
                                },
                                onCopy = {
                                    val lineText = TerminalLogHelper.formatLogsForClipboard(listOf(entry))
                                    clipboardManager.setText(AnnotatedString(lineText))
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onCopiedToast("Copied line to clipboard")
                                },
                                onFixWithAi = { onFixSingleErrorWithAi(entry) },
                                modifier = Modifier.testTag("terminal_row_$index")
                            )
                        }
                    }
                }
            }
        }

        // 4. Pinned Command Dock (quick chips + crisp, un-crushable REPL prompt line)
        HorizontalDivider(thickness = 1.dp, color = TerminalPalette.Border)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(TerminalPalette.DockBg)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val barItems = if (completionSuggestions.isNotEmpty()) completionSuggestions else CONSOLE_QUICK_PRESETS
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 38.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(barItems) { cmd ->
                    val isCompletion = completionSuggestions.isNotEmpty()
                    Surface(
                        onClick = {
                            if (isCompletion && !cmd.contains("<")) {
                                commandInput = cmd
                            } else if (isCompletion) {
                                commandInput = cmd.substringBefore("<")
                            } else {
                                submitCommand(cmd)
                            }
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isCompletion) Color(0xFF17253D) else TerminalPalette.SurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (isCompletion) TerminalPalette.AccentCyan.copy(alpha = 0.6f) else TerminalPalette.Border
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("terminal_preset_$cmd")
                    ) {
                        Text(
                            text = if (isCompletion) cmd else "$ $cmd",
                            color = if (isCompletion) Color(0xFF7DD3FC) else Color(0xFF60A5FA),
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // Prominent, always-visible Terminal Prompt Line
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TerminalPalette.ViewportBg,
                border = BorderStroke(
                    width = if (isCommandFocused) 1.5.dp else 1.dp,
                    color = if (isCommandFocused) TerminalPalette.BorderFocused else TerminalPalette.Border
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = TerminalPalette.AccentGreen.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = if (adaptiveSpec.isNarrowPhone) "$" else "~/ws $",
                            color = TerminalPalette.AccentGreen,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }

                    BasicTextField(
                        value = commandInput,
                        onValueChange = { commandInput = it },
                        cursorBrush = SolidColor(TerminalPalette.AccentGreen),
                        textStyle = TextStyle(
                            color = TerminalPalette.TextPrimary,
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace
                        ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = { submitCommand(commandInput) }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp, vertical = 10.dp)
                            .onFocusChanged { isCommandFocused = it.isFocused }
                            .testTag("terminal_command_input"),
                        decorationBox = { innerTextField ->
                            if (commandInput.isEmpty()) {
                                Text(
                                    text = "Enter command (help, ls, check, ./gradlew…)",
                                    color = TerminalPalette.TextMuted,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }
                    )

                    if (commandInput.isNotEmpty()) {
                        IconButton(onClick = { commandInput = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear command",
                                tint = TerminalPalette.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else if (commandHistory.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                val nextIdx = (historyCursor - 1).coerceAtLeast(0)
                                historyCursor = nextIdx
                                commandInput = commandHistory[nextIdx]
                            },
                            enabled = historyCursor > 0,
                            modifier = Modifier.testTag("terminal_history_prev_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowUp,
                                contentDescription = "Previous command",
                                tint = if (historyCursor > 0) TerminalPalette.TextSecondary else TerminalPalette.TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                val nextIdx = (historyCursor + 1).coerceAtMost(commandHistory.size)
                                historyCursor = nextIdx
                                commandInput = if (nextIdx < commandHistory.size) commandHistory[nextIdx] else ""
                            },
                            enabled = historyCursor < commandHistory.size,
                            modifier = Modifier.testTag("terminal_history_next_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Next command",
                                tint = if (historyCursor < commandHistory.size) TerminalPalette.TextSecondary else TerminalPalette.TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { submitCommand(commandInput) },
                        enabled = commandInput.isNotBlank(),
                        modifier = Modifier.testTag("terminal_send_command_btn")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (commandInput.isNotBlank()) TerminalPalette.AccentGreenDeep
                                    else TerminalPalette.SurfaceElevated
                                )
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Run command",
                                tint = if (commandInput.isNotBlank()) Color.White else TerminalPalette.TextMuted,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun terminalCategoryColor(type: TerminalLogType): Color = when (type) {
    TerminalLogType.BUILD -> Color(0xFFC084FC)
    TerminalLogType.ERROR -> Color(0xFFF87171)
    TerminalLogType.AI -> Color(0xFF2DD4BF)
    TerminalLogType.EXECUTION -> Color(0xFF3FB950)
    TerminalLogType.NETWORK -> Color(0xFF38BDF8)
    TerminalLogType.SYSTEM -> Color(0xFF60A5FA)
    TerminalLogType.ALL -> Color(0xFF94A3B8)
}

@Composable
private fun ColorCodedTerminalLogRow(
    entry: TerminalLogEntry,
    showTimestamp: Boolean,
    canJumpToSource: Boolean,
    onJumpToSource: () -> Unit,
    onCopy: () -> Unit,
    onFixWithAi: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedDetails by remember { mutableStateOf(false) }

    val formattedTime = remember(entry.timestamp) {
        synchronized(TERMINAL_TIME_FORMATTER) {
            TERMINAL_TIME_FORMATTER.format(Date(entry.timestamp))
        }
    }

    val isErrorEntry = TerminalLogHelper.isErrorEntry(entry)
    val isWarningEntry = entry.level == ConsoleLogLevel.WARNING
    val isSuccessEntry = entry.level == ConsoleLogLevel.TIP

    val typeColor = when {
        isErrorEntry -> TerminalPalette.AccentRed
        isWarningEntry && entry.type == TerminalLogType.BUILD -> TerminalPalette.AccentAmber
        else -> terminalCategoryColor(entry.type)
    }

    val messageColor = when {
        isErrorEntry -> Color(0xFFFCA5A5)
        isWarningEntry -> Color(0xFFFDE047)
        isSuccessEntry -> Color(0xFF86EFAC)
        entry.type == TerminalLogType.BUILD -> Color(0xFFE9D5FF)
        entry.type == TerminalLogType.AI -> Color(0xFF99F6E4)
        entry.type == TerminalLogType.EXECUTION -> Color(0xFFDCFCE7)
        entry.type == TerminalLogType.NETWORK -> Color(0xFFBAE6FD)
        else -> Color(0xFFE6EDF3)
    }

    val rowBackground = when {
        isErrorEntry -> Color(0xFF7F1D1D).copy(alpha = 0.18f)
        isWarningEntry -> Color(0xFF78350F).copy(alpha = 0.15f)
        entry.type == TerminalLogType.AI && isSuccessEntry -> Color(0xFF064E3B).copy(alpha = 0.18f)
        entry.type == TerminalLogType.BUILD && isSuccessEntry -> Color(0xFF3B0764).copy(alpha = 0.18f)
        else -> Color.Transparent
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(rowBackground)
            .clickable(onClick = { if (entry.details != null) expandedDetails = !expandedDetails else onCopy() }),
        verticalAlignment = Alignment.Top
    ) {
        if (isErrorEntry || isWarningEntry || entry.type == TerminalLogType.AI || entry.type == TerminalLogType.BUILD) {
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(22.dp)
                    .padding(top = 4.dp)
                    .background(typeColor.copy(alpha = 0.85f), RoundedCornerShape(2.dp))
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 5.dp, horizontal = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (showTimestamp) {
                    Text(
                        text = formattedTime,
                        color = TerminalPalette.TextMuted,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = typeColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, typeColor.copy(alpha = 0.4f)),
                    modifier = Modifier.padding(top = 1.dp)
                ) {
                    Text(
                        text = entry.type.tag,
                        color = typeColor,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }

                if (!entry.source.isNullOrBlank()) {
                    val locLabel = "${entry.source}${if (entry.lineNumber > 0) ":${entry.lineNumber}" else ""}"
                    if (canJumpToSource) {
                        Surface(
                            onClick = onJumpToSource,
                            shape = RoundedCornerShape(4.dp),
                            color = TerminalPalette.SurfaceElevated,
                            border = BorderStroke(1.dp, TerminalPalette.AccentCyan.copy(alpha = 0.45f)),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = locLabel,
                                color = Color(0xFF7DD3FC),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    } else {
                        Text(
                            text = locLabel,
                            color = TerminalPalette.TextSecondary,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }

                Text(
                    text = entry.message,
                    color = messageColor,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 16.sp,
                    modifier = Modifier.weight(1f)
                )

                if (isErrorEntry) {
                    Surface(
                        onClick = onFixWithAi,
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF7F1D1D),
                        border = BorderStroke(1.dp, TerminalPalette.AccentRed.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("terminal_row_fix_ai_${entry.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Fix error with AI",
                                tint = Color(0xFFFCA5A5),
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "Fix",
                                color = Color(0xFFFCA5A5),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (entry.details != null) {
                    Icon(
                        imageVector = if (expandedDetails) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (expandedDetails) "Hide details" else "Show details",
                        tint = TerminalPalette.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            AnimatedVisibility(visible = expandedDetails && entry.details != null) {
                entry.details?.let { detailsText ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TerminalPalette.CardBg,
                        border = BorderStroke(1.dp, typeColor.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = when (entry.type) {
                                        TerminalLogType.AI -> "AI Execution Output"
                                        TerminalLogType.BUILD -> "Build Details"
                                        else -> "Trace Details"
                                    },
                                    color = typeColor,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(onClick = onCopy) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copy details",
                                        tint = TerminalPalette.TextSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                Text(
                                    text = detailsText,
                                    color = if (isErrorEntry) Color(0xFFFCA5A5) else Color(0xFFCBD5E1),
                                    fontSize = 10.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 15.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
