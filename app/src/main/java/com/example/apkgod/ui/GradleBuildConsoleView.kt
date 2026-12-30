package com.example.apkgod.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apkgod.data.DependencyEventStatus
import com.example.apkgod.data.DiagnosticSeverity
import com.example.apkgod.data.GradleBuildSnapshot
import com.example.apkgod.data.GradleClassifiedLine
import com.example.apkgod.data.GradleDependencyEvent
import com.example.apkgod.data.GradleIssueRecord
import com.example.apkgod.data.GradleLogCategory
import com.example.apkgod.data.GradleLogParserEngine
import com.example.apkgod.data.GradleTaskLogSection
import com.example.apkgod.data.GradleTaskStatus
import com.example.apkgod.data.TerminalLogEntry
import com.example.apkgod.viewmodel.ApkBuildUiState
import com.example.apkgod.viewmodel.ConsoleLogLevel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val GRADLE_TIME_FORMATTER = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

private val ConsoleCanvasBg = Color(0xFF0A0F18)
private val ConsoleCardBg = Color(0xFF101826)
private val ConsoleSubtleBorder = Color(0xFF243044)
private val ConsoleTextPrimary = Color(0xFFE6EDF3)
private val ConsoleTextMuted = Color(0xFF8B9AB1)
private val AccentSuccess = Color(0xFF34D399)
private val AccentInfo = Color(0xFF38BDF8)
private val AccentWarning = Color(0xFFFBBF24)
private val AccentError = Color(0xFFF87171)
private val AccentDep = Color(0xFFA78BFA)

internal enum class GradleConsoleTab(val label: String, val icon: ImageVector) {
    STREAM("Stream", Icons.Default.Terminal),
    TASKS("Tasks", Icons.Default.AccountTree),
    DEPENDENCIES("Dependencies", Icons.Default.CloudDownload),
    ERRORS("Errors", Icons.Default.ErrorOutline)
}

@Composable
internal fun GradleBuildConsoleView(
    terminalLogs: List<TerminalLogEntry>,
    projectFiles: Map<String, String>,
    apkBuildState: ApkBuildUiState,
    isCommandRunning: Boolean,
    activeTaskName: String?,
    onRunBuild: () -> Unit,
    onCancelBuild: () -> Unit,
    onClearLogs: () -> Unit,
    onOpenAutoFixLogs: () -> Unit,
    onJumpToFile: (String, Int) -> Unit,
    onFixIssueWithAi: (GradleIssueRecord) -> Unit,
    onCopiedToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboardManager = LocalClipboardManager.current
    var selectedTab by rememberSaveable { mutableStateOf(GradleConsoleTab.STREAM) }
    var streamCategory by rememberSaveable { mutableStateOf(GradleLogCategory.ALL) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var autoFollow by rememberSaveable { mutableStateOf(true) }
    var showTimestamps by rememberSaveable { mutableStateOf(true) }

    val snapshot by remember(terminalLogs, projectFiles, apkBuildState, isCommandRunning, activeTaskName) {
        derivedStateOf {
            GradleLogParserEngine.parseLogs(
                logs = terminalLogs,
                projectFiles = projectFiles,
                activeBuildState = apkBuildState,
                activeTaskName = activeTaskName,
                isCommandRunning = isCommandRunning
            )
        }
    }

    val filteredLines by remember(snapshot.lines, streamCategory, searchQuery) {
        derivedStateOf {
            GradleLogParserEngine.filterLines(snapshot.lines, streamCategory, searchQuery)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("gradle_build_console_view"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        GradleConsoleStatusHeader(
            snapshot = snapshot,
            onRunBuild = onRunBuild,
            onCancelBuild = onCancelBuild,
            onCopyReport = {
                clipboardManager.setText(AnnotatedString(GradleLogParserEngine.formatBuildReport(snapshot)))
                onCopiedToast("Copied full Gradle build report")
            },
            onClearLogs = onClearLogs,
            onSelectTab = { selectedTab = it }
        )

        GradleConsoleTabStrip(
            selectedTab = selectedTab,
            snapshot = snapshot,
            onSelectTab = { selectedTab = it }
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ConsoleCanvasBg,
            border = BorderStroke(1.dp, ConsoleSubtleBorder),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (selectedTab) {
                GradleConsoleTab.STREAM -> GradleLogStreamPane(
                    lines = filteredLines,
                    totalLineCount = snapshot.lines.size,
                    selectedCategory = streamCategory,
                    onCategoryChange = { streamCategory = it },
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    autoFollow = autoFollow,
                    onToggleAutoFollow = { autoFollow = !autoFollow },
                    showTimestamps = showTimestamps,
                    onToggleTimestamps = { showTimestamps = !showTimestamps },
                    onCopyLine = { line ->
                        clipboardManager.setText(AnnotatedString(line.message))
                        onCopiedToast("Copied log line")
                    },
                    onRunBuild = onRunBuild
                )

                GradleConsoleTab.TASKS -> GradleTasksPane(
                    taskSections = snapshot.taskSections,
                    isBuildRunning = snapshot.isBuildRunning,
                    onRunBuild = onRunBuild,
                    onCopyLine = { line ->
                        clipboardManager.setText(AnnotatedString(line.message))
                        onCopiedToast("Copied log line")
                    }
                )

                GradleConsoleTab.DEPENDENCIES -> GradleDependenciesPane(
                    events = snapshot.dependencies,
                    declaredDeps = snapshot.declaredDependencies,
                    onCopyCoordinate = { coord ->
                        clipboardManager.setText(AnnotatedString(coord))
                        onCopiedToast("Copied $coord")
                    }
                )

                GradleConsoleTab.ERRORS -> GradleErrorsPane(
                    errors = snapshot.errors,
                    warnings = snapshot.warnings,
                    onJumpToFile = onJumpToFile,
                    onFixIssueWithAi = onFixIssueWithAi,
                    onOpenAutoFixLogs = onOpenAutoFixLogs,
                    onCopyIssue = { raw ->
                        clipboardManager.setText(AnnotatedString(raw))
                        onCopiedToast("Copied compiler message")
                    }
                )
            }
        }
    }
}

@Composable
private fun GradleConsoleStatusHeader(
    snapshot: GradleBuildSnapshot,
    onRunBuild: () -> Unit,
    onCancelBuild: () -> Unit,
    onCopyReport: () -> Unit,
    onClearLogs: () -> Unit,
    onSelectTab: (GradleConsoleTab) -> Unit
) {
    val buildSucceeded = snapshot.failedTaskCount == 0 &&
        snapshot.buildOutcome?.contains("SUCCESSFUL", ignoreCase = true) == true
    val buildFailed = snapshot.failedTaskCount > 0 ||
        snapshot.buildOutcome?.contains("FAILED", ignoreCase = true) == true
    val targetStatusColor = when {
        snapshot.isBuildRunning -> AccentInfo
        buildFailed -> AccentError
        buildSucceeded && snapshot.errors.isNotEmpty() -> AccentWarning
        buildSucceeded -> AccentSuccess
        snapshot.errors.isNotEmpty() -> AccentError
        snapshot.warnings.isNotEmpty() -> AccentWarning
        else -> ConsoleTextMuted
    }
    val statusColor by animateColorAsState(
        targetValue = targetStatusColor,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "gradle_console_status_color"
    )
    val statusText = when {
        snapshot.isBuildRunning -> "BUILDING"
        buildFailed -> "FAILED"
        buildSucceeded && snapshot.errors.isNotEmpty() -> "WARNINGS"
        buildSucceeded -> "SUCCESS"
        snapshot.errors.isNotEmpty() -> "FAILED"
        snapshot.warnings.isNotEmpty() -> "WARNINGS"
        else -> "IDLE"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ConsoleCardBg,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gradle_console_header")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(statusColor.copy(alpha = 0.09f), Color.Transparent)
                    )
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        AnimatedContent(
                            targetState = statusText,
                            transitionSpec = {
                                (fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 2 }) togetherWith
                                    (fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 2 })
                            },
                            label = "gradle_console_status_label"
                        ) { label ->
                            Text(
                                text = label,
                                color = statusColor,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = snapshot.activeTask
                            ?: snapshot.buildOutcome
                            ?: "Gradle Build Console Ready",
                        color = ConsoleTextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaText = buildString {
                        if (snapshot.elapsedSeconds != null && snapshot.isBuildRunning) {
                            append("${snapshot.elapsedSeconds}s elapsed · ")
                        }
                        append("${snapshot.lines.size} log line(s)")
                    }
                    Text(
                        text = metaText,
                        color = ConsoleTextMuted,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                }

                if (snapshot.isBuildRunning) {
                    FilledTonalIconButton(
                        onClick = onCancelBuild,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = AccentError.copy(alpha = 0.18f),
                            contentColor = AccentError
                        ),
                        modifier = Modifier.testTag("gradle_console_cancel_btn")
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = "Cancel Gradle build", modifier = Modifier.size(18.dp))
                    }
                } else {
                    FilledTonalIconButton(
                        onClick = onRunBuild,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = AccentSuccess.copy(alpha = 0.18f),
                            contentColor = AccentSuccess
                        ),
                        modifier = Modifier.testTag("gradle_console_run_build_btn")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Run Gradle build", modifier = Modifier.size(20.dp))
                    }
                }

                IconButton(
                    onClick = onCopyReport,
                    modifier = Modifier.testTag("gradle_console_copy_report_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy build report",
                        tint = ConsoleTextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onClearLogs,
                    modifier = Modifier.testTag("gradle_console_clear_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Clear build logs",
                        tint = ConsoleTextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = snapshot.isBuildRunning,
                enter = fadeIn(tween(200)) + expandVertically(tween(240, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(160)) + shrinkVertically(tween(200, easing = FastOutSlowInEasing))
            ) {
                val progress = snapshot.buildProgress
                if (progress != null && progress > 0f) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        color = AccentInfo,
                        trackColor = ConsoleSubtleBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                } else {
                    LinearProgressIndicator(
                        color = AccentInfo,
                        trackColor = ConsoleSubtleBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    ConsoleKpiPill(
                        label = "Tasks",
                        value = "${snapshot.completedTaskCount}/${snapshot.tasks.size}",
                        accent = AccentInfo,
                        onClick = { onSelectTab(GradleConsoleTab.TASKS) },
                        testTag = "gradle_kpi_tasks"
                    )
                }
                item {
                    ConsoleKpiPill(
                        label = "Downloads",
                        value = snapshot.dependencies.size.toString(),
                        accent = AccentDep,
                        onClick = { onSelectTab(GradleConsoleTab.DEPENDENCIES) },
                        testTag = "gradle_kpi_deps"
                    )
                }
                item {
                    ConsoleKpiPill(
                        label = "Errors",
                        value = snapshot.errors.size.toString(),
                        accent = if (snapshot.errors.isNotEmpty()) AccentError else ConsoleTextMuted,
                        onClick = { onSelectTab(GradleConsoleTab.ERRORS) },
                        testTag = "gradle_kpi_errors"
                    )
                }
                item {
                    ConsoleKpiPill(
                        label = "Warnings",
                        value = snapshot.warnings.size.toString(),
                        accent = if (snapshot.warnings.isNotEmpty()) AccentWarning else ConsoleTextMuted,
                        onClick = { onSelectTab(GradleConsoleTab.ERRORS) },
                        testTag = "gradle_kpi_warnings"
                    )
                }
            }
        }
    }
}

@Composable
private fun ConsoleKpiPill(
    label: String,
    value: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = value,
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = label,
                color = ConsoleTextPrimary.copy(alpha = 0.85f),
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun GradleConsoleTabStrip(
    selectedTab: GradleConsoleTab,
    snapshot: GradleBuildSnapshot,
    onSelectTab: (GradleConsoleTab) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gradle_console_tab_strip")
    ) {
        items(GradleConsoleTab.entries) { tab ->
            val selected = tab == selectedTab
            val badgeCount = when (tab) {
                GradleConsoleTab.STREAM -> snapshot.lines.size
                GradleConsoleTab.TASKS -> snapshot.tasks.size
                GradleConsoleTab.DEPENDENCIES -> snapshot.dependencies.size
                GradleConsoleTab.ERRORS -> snapshot.errors.size + snapshot.warnings.size
            }
            val accent = when (tab) {
                GradleConsoleTab.STREAM -> AccentInfo
                GradleConsoleTab.TASKS -> AccentSuccess
                GradleConsoleTab.DEPENDENCIES -> AccentDep
                GradleConsoleTab.ERRORS -> if (snapshot.errors.isNotEmpty()) AccentError else AccentWarning
            }

            Surface(
                onClick = { onSelectTab(tab) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) accent.copy(alpha = 0.18f) else ConsoleCardBg,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) accent.copy(alpha = 0.65f) else ConsoleSubtleBorder
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("gradle_tab_${tab.name.lowercase(Locale.US)}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        tint = if (selected) accent else ConsoleTextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = tab.label,
                        color = if (selected) ConsoleTextPrimary else ConsoleTextMuted,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                    if (badgeCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) accent.copy(alpha = 0.28f) else ConsoleSubtleBorder
                        ) {
                            Text(
                                text = badgeCount.toString(),
                                color = if (selected) accent else ConsoleTextPrimary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GradleLogStreamPane(
    lines: List<GradleClassifiedLine>,
    totalLineCount: Int,
    selectedCategory: GradleLogCategory,
    onCategoryChange: (GradleLogCategory) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    autoFollow: Boolean,
    onToggleAutoFollow: () -> Unit,
    showTimestamps: Boolean,
    onToggleTimestamps: () -> Unit,
    onCopyLine: (GradleClassifiedLine) -> Unit,
    onRunBuild: () -> Unit
) {
    val listState = rememberLazyListState()

    LaunchedEffect(lines.size, autoFollow) {
        if (autoFollow && lines.isNotEmpty()) {
            listState.animateScrollToItem(lines.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Filter chips + auto-follow / timestamp toggles
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(GradleLogCategory.entries) { cat ->
                    val active = cat == selectedCategory
                    FilterChip(
                        selected = active,
                        onClick = { onCategoryChange(cat) },
                        label = { Text(cat.label, fontSize = 11.sp) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("gradle_filter_${cat.name.lowercase(Locale.US)}")
                    )
                }
            }

            IconButton(
                onClick = onToggleTimestamps,
                modifier = Modifier.testTag("gradle_toggle_timestamps_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = if (showTimestamps) "Hide timestamps" else "Show timestamps",
                    tint = if (showTimestamps) AccentInfo else ConsoleTextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onToggleAutoFollow,
                modifier = Modifier.testTag("gradle_toggle_follow_btn")
            ) {
                Icon(
                    imageVector = if (autoFollow) Icons.Default.VerticalAlignBottom else Icons.Default.PauseCircleOutline,
                    contentDescription = if (autoFollow) "Pause auto-scroll" else "Resume auto-scroll",
                    tint = if (autoFollow) AccentSuccess else AccentWarning,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Compact search bar
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = ConsoleCardBg,
            border = BorderStroke(1.dp, ConsoleSubtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp)
                    .heightIn(min = 44.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = ConsoleTextMuted,
                    modifier = Modifier.size(16.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Filter Gradle output, tasks, or artifacts…",
                            color = ConsoleTextMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = ConsoleTextPrimary,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        ),
                        cursorBrush = SolidColor(AccentInfo),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gradle_console_search_input")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear search",
                            tint = ConsoleTextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (lines.isEmpty()) {
            GradleEmptyState(
                icon = Icons.Default.Terminal,
                title = if (totalLineCount == 0) "No Gradle build logs yet" else "No matching log lines",
                subtitle = if (totalLineCount == 0) {
                    "Run a build to stream task execution, dependency resolution, and compiler output here in real time."
                } else {
                    "Try clearing your search or switching back to All."
                },
                actionLabel = if (totalLineCount == 0) "Run Build" else null,
                onAction = if (totalLineCount == 0) onRunBuild else null
            )
        } else {
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("gradle_stream_list")
            ) {
                items(lines, key = { it.entryId }) { line ->
                    GradleStreamLogRow(
                        line = line,
                        showTimestamp = showTimestamps,
                        onClick = { onCopyLine(line) }
                    )
                }
            }
        }
    }
}

@Composable
private fun GradleStreamLogRow(
    line: GradleClassifiedLine,
    showTimestamp: Boolean,
    onClick: () -> Unit
) {
    val badgeColor = when (line.category) {
        GradleLogCategory.ERROR -> AccentError
        GradleLogCategory.WARNING -> AccentWarning
        GradleLogCategory.TASK -> AccentInfo
        GradleLogCategory.DEPENDENCY -> AccentDep
        else -> if (line.level == ConsoleLogLevel.TIP) AccentSuccess else ConsoleTextMuted
    }
    val textColor = when (line.category) {
        GradleLogCategory.ERROR -> Color(0xFFFCA5A5)
        GradleLogCategory.WARNING -> Color(0xFFFDE68A)
        GradleLogCategory.TASK -> Color(0xFFBAE6FD)
        GradleLogCategory.DEPENDENCY -> Color(0xFFDDD6FE)
        else -> if (line.level == ConsoleLogLevel.TIP) AccentSuccess else ConsoleTextPrimary
    }
    val timeText = remember(line.timestamp) {
        synchronized(GRADLE_TIME_FORMATTER) { GRADLE_TIME_FORMATTER.format(Date(line.timestamp)) }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Top
    ) {
        if (showTimestamp) {
            Text(
                text = timeText,
                color = ConsoleTextMuted.copy(alpha = 0.72f),
                fontSize = 9.5.sp,
                fontFamily = FontFamily.Monospace
            )
        }
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = badgeColor.copy(alpha = 0.16f)
        ) {
            Text(
                text = line.category.tag,
                color = badgeColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
        Text(
            text = line.message,
            color = textColor,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            lineHeight = 15.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun GradleTasksPane(
    taskSections: List<GradleTaskLogSection>,
    isBuildRunning: Boolean,
    onRunBuild: () -> Unit,
    onCopyLine: (GradleClassifiedLine) -> Unit
) {
    if (taskSections.isEmpty()) {
        GradleEmptyState(
            icon = Icons.Default.AccountTree,
            title = "No Gradle tasks recorded",
            subtitle = "Start a build to monitor tasks like :app:lintCheck, :app:assembleRelease, and signing verification live.",
            actionLabel = if (!isBuildRunning) "Run Build" else null,
            onAction = if (!isBuildRunning) onRunBuild else null
        )
        return
    }

    val expandedOverrides = remember { mutableStateMapOf<String, Boolean>() }
    val allExpanded = taskSections.all { section ->
        expandedOverrides[section.id]
            ?: (section.status == GradleTaskStatus.RUNNING || section.status == GradleTaskStatus.FAILED || section.errorCount > 0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Step-by-Step Task Logs (${taskSections.size})",
                color = ConsoleTextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            TextButton(
                onClick = {
                    val target = !allExpanded
                    taskSections.forEach { expandedOverrides[it.id] = target }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("gradle_tasks_toggle_all_btn")
            ) {
                Text(
                    text = if (allExpanded) "Collapse all" else "Expand all",
                    fontSize = 11.5.sp,
                    color = AccentInfo
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("gradle_tasks_list"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(taskSections, key = { it.id }) { section ->
                val defaultExpanded = section.status == GradleTaskStatus.RUNNING ||
                    section.status == GradleTaskStatus.FAILED ||
                    section.errorCount > 0 ||
                    taskSections.size == 1
                val expanded = expandedOverrides[section.id] ?: defaultExpanded

                val (color, icon) = when (section.status) {
                    GradleTaskStatus.RUNNING -> AccentInfo to Icons.Default.PlayCircleOutline
                    GradleTaskStatus.COMPLETED -> AccentSuccess to Icons.Default.CheckCircle
                    GradleTaskStatus.UP_TO_DATE -> ConsoleTextMuted to Icons.Default.Cached
                    GradleTaskStatus.FROM_CACHE -> AccentDep to Icons.Default.Cached
                    GradleTaskStatus.SKIPPED -> ConsoleTextMuted to Icons.Default.SkipNext
                    GradleTaskStatus.FAILED -> AccentError to Icons.Default.ErrorOutline
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ConsoleCardBg,
                    border = BorderStroke(1.dp, color.copy(alpha = if (section.status == GradleTaskStatus.RUNNING || section.status == GradleTaskStatus.FAILED) 0.48f else 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gradle_console_task_step_${section.stepNumber}")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { expandedOverrides[section.id] = !expanded }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (section.status == GradleTaskStatus.RUNNING) {
                                CircularProgressIndicator(
                                    color = AccentInfo,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = section.status.label,
                                    tint = color,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${section.stepNumber}. ${section.title}",
                                    color = ConsoleTextPrimary,
                                    fontSize = 12.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitle = buildList {
                                    add("${section.lines.size} log line${if (section.lines.size == 1) "" else "s"}")
                                    if (section.errorCount > 0) add("${section.errorCount} error(s)")
                                    if (section.warningCount > 0) add("${section.warningCount} warning(s)")
                                    section.durationMs?.takeIf { it >= 50L }?.let { ms ->
                                        add(if (ms >= 1000L) String.format(Locale.US, "%.1fs", ms / 1000f) else "${ms}ms")
                                    }
                                }.joinToString(" · ")
                                Text(
                                    text = subtitle,
                                    color = if (section.errorCount > 0) AccentError else ConsoleTextMuted,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = color.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = section.status.label,
                                    color = color,
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            Icon(
                                imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (expanded) "Collapse task logs" else "Expand task logs",
                                tint = ConsoleTextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        AnimatedVisibility(
                            visible = expanded,
                            enter = fadeIn(tween(180)) + expandVertically(tween(220, easing = FastOutSlowInEasing)),
                            exit = fadeOut(tween(140)) + shrinkVertically(tween(180, easing = FastOutSlowInEasing))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ConsoleCanvasBg)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                HorizontalDivider(color = ConsoleSubtleBorder, modifier = Modifier.padding(bottom = 2.dp))
                                section.lines.forEach { line ->
                                    GradleStreamLogRow(
                                        line = line,
                                        showTimestamp = false,
                                        onClick = { onCopyLine(line) }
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

@Composable
private fun GradleDependenciesPane(
    events: List<GradleDependencyEvent>,
    declaredDeps: List<String>,
    onCopyCoordinate: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp)
            .testTag("gradle_dependencies_list"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(
                text = "Live Download & Resolution Feed",
                color = ConsoleTextPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }

        if (events.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ConsoleCardBg,
                    border = BorderStroke(1.dp, ConsoleSubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = null,
                            tint = AccentDep,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = "No dependency download events yet",
                            color = ConsoleTextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Artifact downloads from Google Maven, Maven Central, and Gradle Plugin Portal appear here automatically during remote or Termux builds.",
                            color = ConsoleTextMuted,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                }
            }
        } else {
            items(events, key = { it.key }) { dep ->
                val color = when (dep.status) {
                    DependencyEventStatus.DOWNLOADING -> AccentInfo
                    DependencyEventStatus.DOWNLOADED -> AccentSuccess
                    DependencyEventStatus.CACHED -> AccentDep
                    DependencyEventStatus.FAILED -> AccentError
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ConsoleCardBg,
                    border = BorderStroke(1.dp, color.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCopyCoordinate(dep.coordinate) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (dep.status == DependencyEventStatus.DOWNLOADING) {
                            CircularProgressIndicator(
                                color = AccentInfo,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (dep.status == DependencyEventStatus.FAILED) Icons.Default.ErrorOutline else Icons.Default.CloudDownload,
                                contentDescription = dep.status.label,
                                tint = color,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = dep.coordinate,
                                color = ConsoleTextPrimary,
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = buildString {
                                append(dep.repository)
                                dep.sizeLabel?.let { append(" · $it") }
                            }
                            Text(
                                text = meta,
                                color = ConsoleTextMuted,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = color.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = dep.status.label,
                                color = color,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }

        if (declaredDeps.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Declared in Project Gradle Files (${declaredDeps.size})",
                    color = ConsoleTextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
            items(declaredDeps, key = { "declared:$it" }) { coord ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ConsoleCardBg,
                    border = BorderStroke(1.dp, ConsoleSubtleBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCopyCoordinate(coord) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Inventory2,
                            contentDescription = null,
                            tint = ConsoleTextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = coord,
                            color = ConsoleTextPrimary,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GradleErrorsPane(
    errors: List<GradleIssueRecord>,
    warnings: List<GradleIssueRecord>,
    onJumpToFile: (String, Int) -> Unit,
    onFixIssueWithAi: (GradleIssueRecord) -> Unit,
    onOpenAutoFixLogs: () -> Unit,
    onCopyIssue: (String) -> Unit
) {
    val allIssues = remember(errors, warnings) { errors + warnings }
    if (allIssues.isEmpty()) {
        GradleEmptyState(
            icon = Icons.Default.CheckCircle,
            title = "Zero compilation errors or warnings",
            subtitle = "Compiler diagnostics and Gradle failure stack hints will be grouped here with one-tap navigation and AI Auto-Fix."
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp)
            .testTag("gradle_errors_list"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (errors.isNotEmpty()) {
            item {
                Button(
                    onClick = onOpenAutoFixLogs,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentError.copy(alpha = 0.22f),
                        contentColor = Color(0xFFFCA5A5)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("gradle_auto_fix_all_btn")
                ) {
                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Auto-Fix ${errors.size} Compilation Error${if (errors.size == 1) "" else "s"}", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        items(allIssues, key = { it.id }) { issue ->
            val isErr = issue.severity == DiagnosticSeverity.ERROR
            val accent = if (isErr) AccentError else AccentWarning
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ConsoleCardBg,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = accent.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = if (isErr) "ERROR" else "WARN",
                                color = accent,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        val location = issue.filePath?.let { path ->
                            if (issue.lineNumber > 0) {
                                if (issue.columnNumber > 0) "$path:${issue.lineNumber}:${issue.columnNumber}"
                                else "$path:${issue.lineNumber}"
                            } else path
                        } ?: "Gradle Build"
                        Text(
                            text = location,
                            color = ConsoleTextMuted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onCopyIssue(issue.rawLine) }) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy error message",
                                tint = ConsoleTextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Text(
                        text = issue.message,
                        color = if (isErr) Color(0xFFFCA5A5) else Color(0xFFFDE68A),
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 16.sp
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!issue.filePath.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = { onJumpToFile(issue.filePath, issue.lineNumber.coerceAtLeast(1)) },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Open File", fontSize = 11.5.sp)
                            }
                        }
                        if (isErr) {
                            OutlinedButton(
                                onClick = { onFixIssueWithAi(issue) },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFCA5A5)),
                                border = BorderStroke(1.dp, AccentError.copy(alpha = 0.45f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Fix with AI", fontSize = 11.5.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GradleEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = ConsoleCardBg,
                border = BorderStroke(1.dp, ConsoleSubtleBorder),
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = AccentInfo,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Text(
                text = title,
                color = ConsoleTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                color = ConsoleTextMuted,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                FilledTonalButton(
                    onClick = onAction,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(actionLabel)
                }
            }
        }
    }
}
