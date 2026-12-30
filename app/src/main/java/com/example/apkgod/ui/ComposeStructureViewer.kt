package com.example.apkgod.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.apkgod.data.GeneratedComposeFile
import com.example.apkgod.data.GeneratedComposeStructure
import com.example.apkgod.ui.theme.LocalAppAccentPalette

@Composable
internal fun ComposeStructureResultCard(
    structure: GeneratedComposeStructure,
    selectedFilePath: String?,
    providerName: String,
    durationSeconds: Int,
    appliedToWorkspace: Boolean,
    editorColorScheme: EditorColorScheme,
    onSelectFile: (String) -> Unit,
    onApplyToWorkspace: () -> Unit,
    onOpenSelectedFileInCode: () -> Unit,
    onOpenPreview: () -> Unit,
    onCopyToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accentPalette = LocalAppAccentPalette.current
    val isLightMode = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val context = LocalContext.current

    val filesByPath = remember(structure.files) {
        structure.files.associateBy { it.path }
    }
    val activeFile = filesByPath[selectedFilePath] ?: structure.files.firstOrNull()
    val fileTree = remember(structure.files) {
        FileTreeBuilder.buildTree(structure.files.mapTo(LinkedHashSet()) { it.path })
    }
    val expandedDirs = remember(structure.files) {
        mutableStateMapOf<String, Boolean>().apply {
            collectDirectoryPaths(fileTree).forEach { put(it, true) }
        }
    }

    val cardBorder = BorderStroke(
        1.dp,
        MaterialTheme.colorScheme.outline.copy(alpha = if (isLightMode) 0.7f else 0.9f)
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary & Architecture Overview Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = cardBorder,
            shadowElevation = if (isLightMode) 4.dp else 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("compose_gen_result_summary")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF10B981).copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = "Generated structure",
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = structure.appName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${structure.packageName} · $providerName · ${durationSeconds}s",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            val summaryText = buildTreeClipboardText(structure)
                            copyToClipboard(context, "${structure.appName} Structure", summaryText)
                            onCopyToast("Copied file tree summary")
                        },
                        modifier = Modifier.testTag("compose_gen_copy_tree_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy project structure",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Text(
                    text = structure.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Compact metrics row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StructureMetricBadge(
                        label = "Files",
                        value = "${structure.files.size}",
                        tint = accentPalette.primary,
                        modifier = Modifier.weight(1f)
                    )
                    StructureMetricBadge(
                        label = "Kotlin",
                        value = "${structure.kotlinFileCount} .kt",
                        tint = Color(0xFF7F52FF),
                        modifier = Modifier.weight(1f)
                    )
                    StructureMetricBadge(
                        label = "Lines",
                        value = "${structure.totalLines}",
                        tint = Color(0xFF10B981),
                        modifier = Modifier.weight(1f)
                    )
                }

                if (structure.architectureNotes.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = structure.architectureNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (structure.dependencies.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        structure.dependencies.forEach { dep ->
                            val shortDep = dep.substringAfter(':').ifBlank { dep }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = accentPalette.primary.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, accentPalette.primary.copy(alpha = 0.25f))
                            ) {
                                Text(
                                    text = shortDep,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = FontFamily.Monospace,
                                    color = accentPalette.primary,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Workspace handoff actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onApplyToWorkspace,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (appliedToWorkspace) Color(0xFF10B981) else accentPalette.primary,
                            contentColor = if (appliedToWorkspace) Color.White else accentPalette.onPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .heightIn(min = 48.dp)
                            .testTag("compose_gen_apply_workspace_btn")
                    ) {
                        Icon(
                            imageVector = if (appliedToWorkspace) Icons.Default.CheckCircle else Icons.Default.Layers,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (appliedToWorkspace) {
                                stringResource(R.string.compose_gen_button_applied)
                            } else {
                                stringResource(R.string.compose_gen_button_apply)
                            },
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenSelectedFileInCode,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("compose_gen_open_code_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.compose_gen_button_open_code),
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (appliedToWorkspace) {
                    OutlinedButton(
                        onClick = onOpenPreview,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accentPalette.primary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("compose_gen_open_preview_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = null,
                            tint = accentPalette.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.compose_gen_button_preview),
                            color = accentPalette.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Adaptive Source Tree + Code Viewer
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val useSplit = maxWidth >= 700.dp
            if (useSplit) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    SourceTreePane(
                        tree = fileTree,
                        filesByPath = filesByPath,
                        selectedPath = activeFile?.path,
                        expandedDirs = expandedDirs,
                        cardBorder = cardBorder,
                        onToggleDir = { dirPath ->
                            expandedDirs[dirPath] = !(expandedDirs[dirPath] ?: true)
                        },
                        onSelectFile = onSelectFile,
                        modifier = Modifier.widthIn(min = 240.dp, max = 300.dp)
                    )
                    if (activeFile != null) {
                        CodePreviewPane(
                            file = activeFile,
                            editorColorScheme = editorColorScheme,
                            cardBorder = cardBorder,
                            onCopyFile = {
                                copyToClipboard(context, activeFile.fileName, activeFile.content)
                                onCopyToast("Copied ${activeFile.fileName}")
                            },
                            onOpenInEditor = onOpenSelectedFileInCode,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SourceTreePane(
                        tree = fileTree,
                        filesByPath = filesByPath,
                        selectedPath = activeFile?.path,
                        expandedDirs = expandedDirs,
                        cardBorder = cardBorder,
                        onToggleDir = { dirPath ->
                            expandedDirs[dirPath] = !(expandedDirs[dirPath] ?: true)
                        },
                        onSelectFile = onSelectFile,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (activeFile != null) {
                        CodePreviewPane(
                            file = activeFile,
                            editorColorScheme = editorColorScheme,
                            cardBorder = cardBorder,
                            onCopyFile = {
                                copyToClipboard(context, activeFile.fileName, activeFile.content)
                                onCopyToast("Copied ${activeFile.fileName}")
                            },
                            onOpenInEditor = onOpenSelectedFileInCode,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StructureMetricBadge(
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.22f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = tint,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SourceTreePane(
    tree: List<FileTreeNode>,
    filesByPath: Map<String, GeneratedComposeFile>,
    selectedPath: String?,
    expandedDirs: Map<String, Boolean>,
    cardBorder: BorderStroke,
    onToggleDir: (String) -> Unit,
    onSelectFile: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder,
        modifier = modifier.testTag("compose_gen_file_tree")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = null,
                    tint = LocalAppAccentPalette.current.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Source Structure",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "${filesByPath.size} files",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
            ) {
                TreeNodesList(
                    nodes = tree,
                    depth = 0,
                    filesByPath = filesByPath,
                    selectedPath = selectedPath,
                    expandedDirs = expandedDirs,
                    onToggleDir = onToggleDir,
                    onSelectFile = onSelectFile
                )
            }
        }
    }
}

@Composable
private fun TreeNodesList(
    nodes: List<FileTreeNode>,
    depth: Int,
    filesByPath: Map<String, GeneratedComposeFile>,
    selectedPath: String?,
    expandedDirs: Map<String, Boolean>,
    onToggleDir: (String) -> Unit,
    onSelectFile: (String) -> Unit
) {
    val accentPalette = LocalAppAccentPalette.current
    nodes.forEach { node ->
        when (node) {
            is FileTreeNode.DirectoryEntry -> {
                val isExpanded = expandedDirs[node.path] ?: true
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onToggleDir(node.path) }
                        .padding(start = (12 + depth * 12).dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = if (isExpanded) "Collapse ${node.name}" else "Expand ${node.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.FolderOpen else Icons.Default.Folder,
                        contentDescription = null,
                        tint = accentPalette.primary.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = node.name,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${node.fileCount}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AnimatedVisibility(visible = isExpanded) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        TreeNodesList(
                            nodes = node.children,
                            depth = depth + 1,
                            filesByPath = filesByPath,
                            selectedPath = selectedPath,
                            expandedDirs = expandedDirs,
                            onToggleDir = onToggleDir,
                            onSelectFile = onSelectFile
                        )
                    }
                }
            }
            is FileTreeNode.FileEntry -> {
                val spec = filesByPath[node.path]
                val isSelected = node.path == selectedPath
                val extColor = extensionAccentColor(node.extension, accentPalette.primary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .background(
                            if (isSelected) accentPalette.primary.copy(alpha = 0.14f) else Color.Transparent
                        )
                        .clickable { onSelectFile(node.path) }
                        .padding(start = (20 + depth * 12).dp, end = 12.dp, top = 4.dp, bottom = 4.dp)
                        .testTag("compose_gen_file_row_${node.name}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(extColor)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = node.name,
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) accentPalette.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (spec != null) {
                            Text(
                                text = "${spec.role} · ${spec.lineCount} lines",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CodePreviewPane(
    file: GeneratedComposeFile,
    editorColorScheme: EditorColorScheme,
    cardBorder: BorderStroke,
    onCopyFile: () -> Unit,
    onOpenInEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showLineNumbers by remember { mutableStateOf(true) }
    val actualLineCount = remember(file.content) {
        if (file.content.isEmpty()) 1 else file.content.lines().size.coerceAtLeast(1)
    }
    val highlighted = remember(file.path, file.content, editorColorScheme) {
        CodeSyntaxHighlighter.highlight(
            raw = file.content,
            filePath = file.path,
            isDark = editorColorScheme.isDark,
            palette = editorColorScheme.syntaxPalette
        )
    }
    val lineNumbers = remember(actualLineCount) {
        (1..actualLineCount).joinToString("\n")
    }
    val gutterMinWidth = remember(actualLineCount) {
        val digits = actualLineCount.toString().length.coerceAtLeast(2)
        (digits * 8 + 16).dp
    }
    val extColor = extensionAccentColor(file.extension, LocalAppAccentPalette.current.primary)
    val languageLabel = remember(file.extension) {
        formatLanguageLabel(file.extension)
    }
    val codeScrollState = rememberScrollState()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder,
        modifier = modifier.testTag("compose_gen_code_viewer")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // File Header Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = null,
                    tint = extColor,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = file.fileName,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$languageLabel · ${file.role} · $actualLineCount lines",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { showLineNumbers = !showLineNumbers },
                    modifier = Modifier.testTag("compose_gen_toggle_line_numbers_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.FormatListNumbered,
                        contentDescription = if (showLineNumbers) "Hide line numbers" else "Show line numbers",
                        tint = if (showLineNumbers) {
                            LocalAppAccentPalette.current.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onCopyFile,
                    modifier = Modifier.testTag("compose_gen_copy_file_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy ${file.fileName}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onOpenInEditor,
                    modifier = Modifier.testTag("compose_gen_open_file_editor_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open ${file.fileName} in editor",
                        tint = LocalAppAccentPalette.current.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(color = editorColorScheme.gutterDivider)

            // Pinned Line-Number Gutter + Selectable Syntax-Highlighted Code Canvas
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .background(editorColorScheme.editorBackground)
            ) {
                if (showLineNumbers) {
                    Box(
                        modifier = Modifier
                            .widthIn(min = gutterMinWidth)
                            .fillMaxHeight()
                            .background(editorColorScheme.gutterBackground)
                            .padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)
                            .testTag("compose_gen_line_number_gutter"),
                        contentAlignment = Alignment.TopEnd
                    ) {
                        Text(
                            text = lineNumbers,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 19.sp,
                            color = editorColorScheme.gutterText,
                            textAlign = TextAlign.End,
                            softWrap = false
                        )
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
                        .horizontalScroll(codeScrollState)
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    SelectionContainer {
                        Text(
                            text = highlighted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 19.sp,
                            color = editorColorScheme.editorText,
                            softWrap = false,
                            modifier = Modifier.testTag("compose_gen_highlighted_code")
                        )
                    }
                }
            }

            HorizontalDivider(color = editorColorScheme.gutterDivider)

            // Compact Developer Status Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(editorColorScheme.gutterBackground)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$languageLabel · UTF-8",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = editorColorScheme.gutterText,
                    maxLines = 1
                )
                Text(
                    text = "${editorColorScheme.theme.displayName} · $actualLineCount ln",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = editorColorScheme.gutterText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun formatLanguageLabel(ext: String): String = when (ext.lowercase()) {
    "kt" -> "KOTLIN"
    "kts" -> "GRADLE KTS"
    "gradle" -> "GRADLE"
    "java" -> "JAVA"
    "xml" -> "XML"
    "json" -> "JSON"
    "toml" -> "TOML"
    "properties" -> "PROPERTIES"
    "md" -> "MARKDOWN"
    "pro" -> "PROGUARD"
    else -> ext.uppercase().ifBlank { "TEXT" }
}

private fun extensionAccentColor(ext: String, fallback: Color): Color = when (ext.lowercase()) {
    "kt" -> Color(0xFF7F52FF)
    "kts", "gradle" -> Color(0xFF10B981)
    "xml" -> Color(0xFFF59E0B)
    "json" -> Color(0xFF3B82F6)
    "properties", "toml" -> Color(0xFFEC4899)
    else -> fallback
}

private fun collectDirectoryPaths(nodes: List<FileTreeNode>): List<String> = buildList {
    nodes.forEach { node ->
        if (node is FileTreeNode.DirectoryEntry) {
            add(node.path)
            addAll(collectDirectoryPaths(node.children))
        }
    }
}

private fun buildTreeClipboardText(structure: GeneratedComposeStructure): String = buildString {
    appendLine("${structure.appName} (${structure.packageName})")
    appendLine(structure.summary)
    appendLine()
    structure.files.forEach { file ->
        appendLine("- ${file.path} [${file.role}, ${file.lineCount} lines]")
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
}
