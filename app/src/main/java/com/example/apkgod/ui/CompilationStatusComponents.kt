package com.example.apkgod.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apkgod.data.CodeDiagnostic
import com.example.apkgod.data.CompilationPhase
import com.example.apkgod.data.CompilationStatus
import com.example.apkgod.data.DiagnosticSeverity
import com.example.apkgod.data.DiagnosticSource

private enum class DiagnosticFilter(val label: String) {
    ALL("All"),
    ERRORS("Errors"),
    WARNINGS("Warnings"),
    RUNTIME("Runtime")
}

@Composable
fun CompilationStatusBar(
    status: CompilationStatus,
    onOpenReport: () -> Unit,
    onRecompile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isBusy = status.isCompiling || status.isWebViewLoading
    val targetAccent = when {
        isBusy -> MaterialTheme.colorScheme.primary
        status.errorCount > 0 -> MaterialTheme.colorScheme.error
        status.warningCount > 0 -> Color(0xFFF59E0B)
        status.phase == CompilationPhase.READY -> Color(0xFF10B981)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val accent by animateColorAsState(targetValue = targetAccent, label = "compile_accent")

    val bgColor = when {
        isBusy -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        status.errorCount > 0 -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
        status.warningCount > 0 -> Color(0xFFF59E0B).copy(alpha = 0.12f)
        status.phase == CompilationPhase.READY -> Color(0xFF10B981).copy(alpha = 0.10f)
        else -> MaterialTheme.colorScheme.surface
    }

    Surface(
        color = bgColor,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(onClick = onOpenReport)
            .testTag("compilation_status_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = accent
                    )
                } else {
                    val icon = when {
                        status.errorCount > 0 -> Icons.Default.Error
                        status.warningCount > 0 -> Icons.Default.Warning
                        else -> Icons.Default.CheckCircle
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = status.phase.label,
                        tint = accent,
                        modifier = Modifier.size(17.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = status.statusHeadline,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subLabel = when {
                        status.isCompiling -> "Validating ${status.fileCount} files…"
                        status.isWebViewLoading -> "Syncing DOM & script runtime…"
                        status.runtimeErrorCount > 0 -> "${status.runtimeErrorCount} runtime • ${status.staticErrorCount} static"
                        status.isNativeProject -> "Kotlin/XML static check • ${status.fileCount} files"
                        else -> "${status.fileCount} files • Tap for report"
                    }
                    Text(
                        text = subLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (status.errorCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("compilation_error_count_badge")
                    ) {
                        Text(
                            text = "${status.errorCount} Err",
                            color = MaterialTheme.colorScheme.onError,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (status.warningCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFFF59E0B).copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.55f)),
                        modifier = Modifier.testTag("compilation_warning_count_badge")
                    ) {
                        Text(
                            text = "${status.warningCount} Warn",
                            color = Color(0xFFF59E0B),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onRecompile,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("recompile_check_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Re-check compilation",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CompactCompilationPill(
    status: CompilationStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isBusy = status.isCompiling || status.isWebViewLoading
    val accent = when {
        isBusy -> MaterialTheme.colorScheme.primary
        status.errorCount > 0 -> MaterialTheme.colorScheme.error
        status.warningCount > 0 -> Color(0xFFF59E0B)
        status.phase == CompilationPhase.READY -> Color(0xFF10B981)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val label = when {
        isBusy -> "Checking…"
        status.errorCount > 0 -> "${status.errorCount} Err"
        status.warningCount > 0 -> "${status.warningCount} Warn"
        else -> "Clean"
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .testTag("code_compilation_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.8.dp,
                    color = accent
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
            Text(
                text = label,
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LivePreviewErrorBanner(
    topError: CodeDiagnostic,
    totalErrors: Int,
    onOpenDetails: () -> Unit,
    onGoToLine: (CodeDiagnostic) -> Unit,
    onFixWithAi: (CodeDiagnostic) -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("preview_live_error_banner")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Error,
                    contentDescription = "Compilation error",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${topError.filePath}:${topError.lineNumber} • ${topError.source.label}",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = topError.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dismiss_live_error_banner")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss error banner",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(
                    onClick = { onGoToLine(topError) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("banner_go_to_line_button")
                ) {
                    Text(
                        text = "Go to Line",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                FilledTonalButton(
                    onClick = { onFixWithAi(topError) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("banner_fix_ai_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Fix AI",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Button(
                    onClick = onOpenDetails,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("banner_view_report_button")
                ) {
                    Text(
                        text = if (totalErrors > 1) "All ($totalErrors)" else "Report",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CompilationReportBottomSheet(
    status: CompilationStatus,
    onRecompile: () -> Unit,
    onClearRuntime: () -> Unit,
    onOpenTerminal: () -> Unit,
    onGoToDiagnostic: (CodeDiagnostic) -> Unit,
    onFixWithAi: (CodeDiagnostic) -> Unit,
    onFixAllWithAi: () -> Unit,
    onCopiedMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val adaptiveSpec = LocalAdaptiveDisplaySpec.current
    var selectedFilter by remember { mutableStateOf(DiagnosticFilter.ALL) }
    val clipboard = LocalClipboardManager.current

    val filteredDiagnostics = remember(status.diagnostics, selectedFilter) {
        when (selectedFilter) {
            DiagnosticFilter.ALL -> status.diagnostics
            DiagnosticFilter.ERRORS -> status.diagnostics.filter { it.severity == DiagnosticSeverity.ERROR }
            DiagnosticFilter.WARNINGS -> status.diagnostics.filter { it.severity == DiagnosticSeverity.WARNING }
            DiagnosticFilter.RUNTIME -> status.diagnostics.filter { it.source == DiagnosticSource.RUNTIME }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = adaptiveSpec.horizontalPadding)
                .padding(bottom = 20.dp)
                .testTag("compilation_report_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Compilation & Error Report",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${status.statusHeadline} • ${status.fileCount} project files",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onRecompile,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("sheet_recompile_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Re-run compilation diagnostics",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Summary metrics row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricPillCard(
                    title = "Errors",
                    value = status.errorCount.toString(),
                    accent = if (status.errorCount > 0) MaterialTheme.colorScheme.error else Color(0xFF10B981),
                    modifier = Modifier.weight(1f)
                )
                MetricPillCard(
                    title = "Warnings",
                    value = status.warningCount.toString(),
                    accent = if (status.warningCount > 0) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                MetricPillCard(
                    title = "Runtime",
                    value = status.runtimeErrorCount.toString(),
                    accent = if (status.runtimeErrorCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }

            // Filter chips + Quick Actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DiagnosticFilter.entries.forEach { filter ->
                    val count = when (filter) {
                        DiagnosticFilter.ALL -> status.diagnostics.size
                        DiagnosticFilter.ERRORS -> status.errorCount
                        DiagnosticFilter.WARNINGS -> status.warningCount
                        DiagnosticFilter.RUNTIME -> status.runtimeErrorCount
                    }
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text("${filter.label} ($count)", fontSize = 11.5.sp) },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .testTag("diagnostic_filter_${filter.name.lowercase()}")
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (status.errorCount > 0 || status.warningCount > 0) {
                    FilledTonalButton(
                        onClick = {
                            onDismiss()
                            onFixAllWithAi()
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("fix_all_ai_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Fix with AI", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (status.runtimeErrorCount > 0) {
                    OutlinedButton(
                        onClick = onClearRuntime,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("clear_runtime_errors_button")
                    ) {
                        Text("Clear Runtime", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenTerminal()
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("open_terminal_from_report_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Terminal,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Terminal", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // Diagnostics List or Clean State
            if (filteredDiagnostics.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF10B981).copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("compilation_clean_state")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = if (status.diagnostics.isEmpty()) {
                                    "All checks passed!"
                                } else {
                                    "No ${selectedFilter.label.lowercase()} found"
                                },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (status.diagnostics.isEmpty()) {
                                    "Compiled ${status.fileCount} files in ${status.compileDurationMs.coerceAtLeast(1)}ms with zero issues."
                                } else {
                                    "Switch filter tabs above to inspect other diagnostic categories."
                                },
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = adaptiveSpec.maxSheetListHeightDp.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredDiagnostics, key = { it.id }) { diag ->
                        DiagnosticItemCard(
                            diagnostic = diag,
                            onGoToLine = {
                                onDismiss()
                                onGoToDiagnostic(diag)
                            },
                            onFixWithAi = {
                                onDismiss()
                                onFixWithAi(diag)
                            },
                            onCopy = {
                                val text = "[${diag.severity.label}] ${diag.filePath}:${diag.lineNumber} (${diag.code}) - ${diag.message}"
                                clipboard.setText(AnnotatedString(text))
                                onCopiedMessage("Copied error details")
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricPillCard(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                color = accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiagnosticItemCard(
    diagnostic: CodeDiagnostic,
    onGoToLine: () -> Unit,
    onFixWithAi: () -> Unit,
    onCopy: () -> Unit
) {
    val accent = when (diagnostic.severity) {
        DiagnosticSeverity.ERROR -> MaterialTheme.colorScheme.error
        DiagnosticSeverity.WARNING -> Color(0xFFF59E0B)
        DiagnosticSeverity.INFO -> MaterialTheme.colorScheme.primary
    }
    val icon = when (diagnostic.severity) {
        DiagnosticSeverity.ERROR -> Icons.Default.Error
        DiagnosticSeverity.WARNING -> Icons.Default.Warning
        DiagnosticSeverity.INFO -> Icons.Default.Info
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("diagnostic_card_${diagnostic.code}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = diagnostic.severity.label,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = accent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "${diagnostic.filePath} : Ln ${diagnostic.lineNumber}",
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = diagnostic.source.label.uppercase(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = diagnostic.code,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 9.5.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = diagnostic.message,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium
            )

            if (diagnostic.suggestion.isNotBlank()) {
                Text(
                    text = "Tip: ${diagnostic.suggestion}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy error message",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
                TextButton(
                    onClick = onFixWithAi,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Ask AI", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onGoToLine,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Go to Line", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}
