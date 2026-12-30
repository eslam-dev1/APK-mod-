package com.example.apkgod.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apkgod.viewmodel.ApkBuildUiState
import com.example.apkgod.viewmodel.ConsoleLogLevel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TaskPhase(val label: String) {
    DOWNLOADING("Downloading"),
    EXTRACTING("Extracting"),
    ANALYZING("Analyzing"),
    BUILDING("Building"),
    FINALIZING("Finalizing"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled")
}

enum class TaskLogLevel {
    INFO,
    SUCCESS,
    WARNING,
    ERROR
}

data class TaskLogEntry(
    val id: Long,
    val timestampMs: Long,
    val level: TaskLogLevel,
    val tag: String,
    val message: String
)

data class TaskProgressUiState(
    val title: String,
    val subtitle: String = "",
    val phase: TaskPhase,
    val progress: Float? = null,
    val currentItem: String = "",
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val skippedCount: Int = 0,
    val bytesProcessed: Long = 0L,
    val totalBytes: Long = 0L,
    val elapsedMs: Long = 0L,
    val isCancelable: Boolean = true,
    val logs: List<TaskLogEntry> = emptyList(),
    val errorMessage: String? = null
) {
    val isActive: Boolean
        get() = phase == TaskPhase.DOWNLOADING ||
            phase == TaskPhase.EXTRACTING ||
            phase == TaskPhase.ANALYZING ||
            phase == TaskPhase.BUILDING ||
            phase == TaskPhase.FINALIZING

    val errorCount: Int
        get() = logs.count { it.level == TaskLogLevel.ERROR }

    val warningCount: Int
        get() = logs.count { it.level == TaskLogLevel.WARNING }
}

/**
 * Pure Kotlin helpers for mapping existing build states and formatting log reports.
 */
object TaskProgressMapper {
    fun fromApkBuild(
        state: ApkBuildUiState.BuildingRemote,
        title: String = "Building APK"
    ): TaskProgressUiState {
        val mappedLogs = state.logs.map { line ->
            val level = when (line.level) {
                ConsoleLogLevel.ERROR -> TaskLogLevel.ERROR
                ConsoleLogLevel.WARNING -> TaskLogLevel.WARNING
                ConsoleLogLevel.TIP -> TaskLogLevel.SUCCESS
                else -> TaskLogLevel.INFO
            }
            TaskLogEntry(
                id = line.id,
                timestampMs = line.timestamp,
                level = level,
                tag = if (line.text.trimStart().startsWith("> Task")) "GRADLE" else "BUILD",
                message = line.text
            )
        }
        return TaskProgressUiState(
            title = title,
            subtitle = state.phase.label,
            phase = TaskPhase.BUILDING,
            progress = state.progress.coerceIn(0f, 1f),
            currentItem = state.statusText,
            elapsedMs = state.elapsedSeconds * 1000L,
            isCancelable = true,
            logs = mappedLogs
        )
    }

    fun formatLogsForClipboard(state: TaskProgressUiState): String {
        val timeFmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
        val header = buildString {
            appendLine("${state.title} — ${state.phase.label}")
            if (state.subtitle.isNotBlank()) appendLine(state.subtitle)
            if (state.currentItem.isNotBlank()) appendLine("Current: ${state.currentItem}")
            appendLine("Logs (${state.logs.size}):")
        }
        val body = state.logs.joinToString("\n") { entry ->
            "[${timeFmt.format(Date(entry.timestampMs))}] [${entry.level.name}] [${entry.tag}] ${entry.message}"
        }
        return header + body
    }

    fun formatDuration(elapsedMs: Long): String {
        val totalSeconds = (elapsedMs / 1000L).coerceAtLeast(0L)
        val mins = totalSeconds / 60L
        val secs = totalSeconds % 60L
        return if (mins > 0L) {
            String.format(Locale.US, "%d:%02d", mins, secs)
        } else {
            String.format(Locale.US, "%ds", secs)
        }
    }
}

private val TASK_LOG_TIME_FORMAT = SimpleDateFormat("HH:mm:ss", Locale.US)

private val LogViewportBg = Color(0xFF0D1117)
private val LogViewportHeaderBg = Color(0xFF161B22)
private val LogViewportBorder = Color(0xFF283040)
private val StatusSuccessGreen = Color(0xFF22C55E)
private val StatusWarningAmber = Color(0xFFF59E0B)
private val StatusErrorRed = Color(0xFFF87171)

/**
 * Reusable Jetpack Compose card showing real-time build or archive extraction progress,
 * file/byte telemetry, a real cancel action while active, and a collapsible monospace log console.
 */
@Composable
fun TaskProgressPanel(
    state: TaskProgressUiState,
    onCancel: () -> Unit,
    onDismiss: (() -> Unit)? = null,
    onCopiedLogs: ((Int) -> Unit)? = null,
    initiallyLogsExpanded: Boolean = true,
    modifier: Modifier = Modifier
) {
    val clipboardManager = LocalClipboardManager.current
    var logsExpanded by remember { mutableStateOf(initiallyLogsExpanded) }
    var showErrorsOnly by remember { mutableStateOf(false) }

    val targetAccent = when (state.phase) {
        TaskPhase.COMPLETED -> StatusSuccessGreen
        TaskPhase.FAILED -> MaterialTheme.colorScheme.error
        TaskPhase.CANCELLED -> StatusWarningAmber
        TaskPhase.DOWNLOADING,
        TaskPhase.EXTRACTING,
        TaskPhase.ANALYZING,
        TaskPhase.BUILDING,
        TaskPhase.FINALIZING -> MaterialTheme.colorScheme.primary
    }
    val accentColor by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 260),
        label = "task_progress_accent"
    )
    val animatedProgress by animateFloatAsState(
        targetValue = (state.progress ?: 0f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "task_progress_value"
    )

    val displayedLogs by remember(state.logs, showErrorsOnly) {
        derivedStateOf {
            if (showErrorsOnly) {
                state.logs.filter { it.level == TaskLogLevel.ERROR || it.level == TaskLogLevel.WARNING }
            } else {
                state.logs
            }
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(displayedLogs.size, logsExpanded) {
        if (logsExpanded && displayedLogs.isNotEmpty()) {
            listState.animateScrollToItem(displayedLogs.lastIndex)
        }
    }

    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerHigh
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = surfaceBg,
        border = BorderStroke(1.dp, accentColor.copy(alpha = if (state.isActive) 0.55f else 0.35f)),
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("task_progress_panel")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header with subtle radial atmosphere for active tasks
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        if (state.isActive || state.phase == TaskPhase.COMPLETED) {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(accentColor.copy(alpha = 0.14f), Color.Transparent),
                                    center = Offset(size.width * 0.12f, 0f),
                                    radius = size.width * 0.7f
                                )
                            )
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TaskPhaseIconBadge(phase = state.phase, accentColor = accentColor)

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = state.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            TaskPhaseChip(label = state.phase.label, accentColor = accentColor)
                        }
                        if (state.subtitle.isNotBlank()) {
                            Text(
                                text = state.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Right-aligned percentage or elapsed badge
                    val readoutText = when {
                        state.phase == TaskPhase.COMPLETED -> "100%"
                        state.phase == TaskPhase.CANCELLED -> "Stopped"
                        state.phase == TaskPhase.FAILED -> "Error"
                        state.progress != null -> "${(animatedProgress * 100f).toInt()}%"
                        else -> TaskProgressMapper.formatDuration(state.elapsedMs)
                    }
                    Text(
                        text = readoutText,
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.testTag("task_progress_percent")
                    )

                    if (!state.isActive && onDismiss != null) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("task_progress_dismiss_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss progress panel",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Determinate or indeterminate progress bar
                if (state.progress != null) {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        color = accentColor,
                        trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .testTag("task_progress_bar")
                    )
                } else if (state.isActive) {
                    LinearProgressIndicator(
                        color = accentColor,
                        trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .testTag("task_progress_bar")
                    )
                }

                // Live telemetry row (current item + counts + bytes + elapsed)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (state.currentItem.isNotBlank()) {
                        Text(
                            text = state.currentItem,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("task_progress_current_item")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val metrics = buildList {
                            if (state.completedCount > 0 || state.totalCount > 0) {
                                val countText = if (state.totalCount > 0) {
                                    "${state.completedCount}/${state.totalCount} files"
                                } else {
                                    "${state.completedCount} files"
                                }
                                add(countText)
                            }
                            if (state.skippedCount > 0) {
                                add("${state.skippedCount} skipped")
                            }
                            if (state.bytesProcessed > 0L) {
                                val bytesText = if (state.totalBytes > 0L) {
                                    "${ProjectExportHelper.formatByteSizeLong(state.bytesProcessed)} / ${ProjectExportHelper.formatByteSizeLong(state.totalBytes)}"
                                } else {
                                    ProjectExportHelper.formatByteSizeLong(state.bytesProcessed)
                                }
                                add(bytesText)
                            }
                        }.joinToString(" • ")

                        Text(
                            text = metrics.ifBlank { state.phase.label },
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (state.elapsedMs > 0L) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = TaskProgressMapper.formatDuration(state.elapsedMs),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Inline error summary when failed/cancelled
                AnimatedVisibility(
                    visible = !state.errorMessage.isNullOrBlank(),
                    enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                    exit = fadeOut(tween(140)) + shrinkVertically(tween(160))
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accentColor.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }

                // Primary action row: single Cancel control when active + logs toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { logsExpanded = !logsExpanded },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("task_progress_toggle_logs_button")
                    ) {
                        Icon(
                            imageVector = if (logsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        val logCountLabel = if (state.logs.isEmpty()) "Logs" else "Logs (${state.logs.size})"
                        Text(
                            text = if (logsExpanded) "Hide $logCountLabel" else "Show $logCountLabel",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    AnimatedVisibility(
                        visible = state.isActive && state.isCancelable,
                        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f),
                        exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.92f)
                    ) {
                        OutlinedButton(
                            onClick = onCancel,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("task_progress_cancel_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Cancel,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cancel", maxLines = 1)
                        }
                    }
                }
            }

            // Collapsible detailed monospace logs viewport
            AnimatedVisibility(
                visible = logsExpanded,
                enter = fadeIn(tween(200)) + expandVertically(tween(240, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(160)) + shrinkVertically(tween(200, easing = FastOutSlowInEasing))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LogViewportBg)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(LogViewportHeaderBg)
                            .padding(start = 10.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Terminal,
                            contentDescription = null,
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Activity Log",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFE6EDF3),
                            modifier = Modifier.weight(1f)
                        )

                        if (state.errorCount > 0 || state.warningCount > 0) {
                            val badgeCount = state.errorCount + state.warningCount
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (showErrorsOnly) {
                                    StatusErrorRed.copy(alpha = 0.25f)
                                } else {
                                    Color(0xFF21262D)
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .heightIn(min = 48.dp)
                                    .clickable { showErrorsOnly = !showErrorsOnly }
                                    .padding(horizontal = 8.dp)
                                    .testTag("task_progress_filter_errors_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.FilterList,
                                        contentDescription = "Filter warnings and errors",
                                        tint = if (showErrorsOnly) StatusErrorRed else Color(0xFFFDE047),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (showErrorsOnly) "Issues ($badgeCount)" else "$badgeCount issue${if (badgeCount == 1) "" else "s"}",
                                        fontSize = 10.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = if (showErrorsOnly) StatusErrorRed else Color(0xFFFDE047)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(TaskProgressMapper.formatLogsForClipboard(state)))
                                onCopiedLogs?.invoke(state.logs.size)
                            },
                            enabled = state.logs.isNotEmpty(),
                            modifier = Modifier.testTag("task_progress_copy_logs_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy activity logs",
                                tint = if (state.logs.isNotEmpty()) Color(0xFFCBD5E1) else Color(0xFF475569),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = LogViewportBorder, thickness = 1.dp)

                    if (displayedLogs.isEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(88.dp)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = if (showErrorsOnly) "No warnings or errors logged." else "Waiting for task output...",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF64748B)
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 96.dp, max = 210.dp)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("task_progress_logs_list")
                        ) {
                            items(displayedLogs, key = { it.id }) { entry ->
                                TaskLogLineRow(entry = entry)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskPhaseIconBadge(phase: TaskPhase, accentColor: Color) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(accentColor.copy(alpha = 0.14f))
    ) {
        AnimatedContent(
            targetState = phase,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(
                    initialScale = 0.7f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )) togetherWith (fadeOut(tween(130)) + scaleOut(targetScale = 0.8f))
            },
            label = "task_phase_icon"
        ) { target ->
            when (target) {
                TaskPhase.COMPLETED -> Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Task completed",
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
                TaskPhase.FAILED -> Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = "Task failed",
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
                TaskPhase.CANCELLED -> Icon(
                    imageVector = Icons.Default.Cancel,
                    contentDescription = "Task cancelled",
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
                TaskPhase.EXTRACTING, TaskPhase.DOWNLOADING -> Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = accentColor,
                        modifier = Modifier.size(28.dp)
                    )
                    Icon(
                        imageVector = Icons.Default.FolderZip,
                        contentDescription = "Extracting archive",
                        tint = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                }
                TaskPhase.BUILDING, TaskPhase.ANALYZING, TaskPhase.FINALIZING -> Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = accentColor,
                        modifier = Modifier.size(28.dp)
                    )
                    Icon(
                        imageVector = Icons.Default.Build,
                        contentDescription = "Building project",
                        tint = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskPhaseChip(label: String, accentColor: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = accentColor.copy(alpha = 0.14f)
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = accentColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun TaskLogLineRow(entry: TaskLogEntry) {
    val timeText = remember(entry.timestampMs) {
        TASK_LOG_TIME_FORMAT.format(Date(entry.timestampMs))
    }
    val messageColor = when (entry.level) {
        TaskLogLevel.ERROR -> StatusErrorRed
        TaskLogLevel.WARNING -> Color(0xFFFDE047)
        TaskLogLevel.SUCCESS -> Color(0xFF4ADE80)
        TaskLogLevel.INFO -> Color(0xFFD8E1EA)
    }
    val tagColor = when (entry.level) {
        TaskLogLevel.ERROR -> StatusErrorRed
        TaskLogLevel.WARNING -> Color(0xFFFBBF24)
        TaskLogLevel.SUCCESS -> Color(0xFF34D399)
        TaskLogLevel.INFO -> Color(0xFF60A5FA)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = timeText,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = Color(0xFF64748B)
        )
        Text(
            text = entry.tag,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = tagColor
        )
        Text(
            text = entry.message,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.5.sp,
            lineHeight = 14.sp,
            color = messageColor,
            modifier = Modifier.weight(1f)
        )
    }
}
