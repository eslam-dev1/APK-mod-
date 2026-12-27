package com.example.apkgod.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apkgod.data.ProjectBuildChecker
import com.example.apkgod.data.WorkspaceArchiveEngine
import com.example.apkgod.data.WorkspaceArchiveMode
import com.example.apkgod.data.WorkspaceArchiveSummary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceExportBottomSheet(
    isVisible: Boolean,
    projectFiles: Map<String, String>,
    onBuildSummary: (
        mode: WorkspaceArchiveMode,
        includeRootFolder: Boolean,
        appTitleOverride: String?,
        applicationIdOverride: String?,
        versionCode: Int,
        versionName: String,
        iconTemplateId: String?,
        iconBgHex: String?
    ) -> WorkspaceArchiveSummary,
    onApplyQuickFix: ((Map<String, String>) -> Map<String, String>) -> Unit = {},
    onDownloadZip: (WorkspaceArchiveSummary) -> Unit,
    onSaveZipAs: (WorkspaceArchiveSummary) -> Unit,
    onShareZip: (WorkspaceArchiveSummary) -> Unit,
    onDismiss: () -> Unit
) {
    if (!isVisible) return

    val adaptiveSpec = LocalAdaptiveDisplaySpec.current
    var selectedMode by remember { mutableStateOf(WorkspaceArchiveMode.WORKSPACE_RAW) }
    var includeRootFolder by remember { mutableStateOf(true) }
    var showEntries by remember { mutableStateOf(false) }

    val inferredTitle = remember(projectFiles) { WorkspaceArchiveEngine.inferProjectTitle(projectFiles) }
    val inferredNative = remember(projectFiles) { com.example.apkgod.data.ApkBuilder.isNativeAndroidProject(projectFiles) }
    var appTitle by remember(inferredTitle) { mutableStateOf(inferredTitle) }
    var applicationId by remember(inferredTitle, inferredNative) {
        mutableStateOf(WorkspaceArchiveEngine.defaultPackageIdFor(inferredTitle, inferredNative))
    }
    var versionName by remember { mutableStateOf("1.0") }
    var versionCodeText by remember { mutableStateOf("1") }
    var selectedIconTemplateId by remember { mutableStateOf<String?>("rocket") }
    var selectedIconBgHex by remember { mutableStateOf("#2563EB") }

    val parsedVersionCode = versionCodeText.toIntOrNull()?.coerceAtLeast(1) ?: 1
    val readinessReport = remember(projectFiles, applicationId) {
        ProjectBuildChecker.analyze(projectFiles, applicationIdOverride = applicationId)
    }

    val summary = remember(
        projectFiles,
        selectedMode,
        includeRootFolder,
        appTitle,
        applicationId,
        parsedVersionCode,
        versionName,
        selectedIconTemplateId,
        selectedIconBgHex
    ) {
        onBuildSummary(
            selectedMode,
            includeRootFolder,
            appTitle.ifBlank { null },
            applicationId.ifBlank { null },
            parsedVersionCode,
            versionName.ifBlank { "1.0" },
            if (selectedMode == WorkspaceArchiveMode.ANDROID_STUDIO_PROJECT) selectedIconTemplateId else null,
            selectedIconBgHex
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.testTag("workspace_export_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(max = (adaptiveSpec.maxDialogHeightDp * 0.90f).dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = adaptiveSpec.horizontalPadding)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Archive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Export & Share ZIP",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${summary.projectTitle} • ${if (summary.isNativeAndroid) "Native Android" else "Web App"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("close_workspace_export_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close export sheet",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Archive summary metrics card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = summary.archiveFileName,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArchiveStatBadge("${summary.fileCount} files")
                        ArchiveStatBadge(
                            "${ProjectExportHelper.formatByteSizeLong(summary.rawTotalBytes)} -> ${
                                ProjectExportHelper.formatByteSizeLong(summary.compressedSizeBytes)
                            }"
                        )
                        ArchiveStatBadge("SHA ${summary.sha256Short}")
                    }
                }
            }

            // Mode selector
            Text(
                text = "Archive Format",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )

            WorkspaceArchiveMode.entries.forEach { mode ->
                val isSelected = selectedMode == mode
                Surface(
                    onClick = { selectedMode = mode },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    },
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("export_mode_${mode.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.title,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = mode.subtitle,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Pre-build readiness checks & one-tap Quick Fixes
            BuildReadinessCard(
                report = readinessReport,
                onApplyQuickFix = onApplyQuickFix
            )

            if (selectedMode == WorkspaceArchiveMode.ANDROID_STUDIO_PROJECT) {
                ExportCustomizationSection(
                    appTitle = appTitle,
                    onAppTitleChange = { appTitle = it },
                    applicationId = applicationId,
                    onApplicationIdChange = { applicationId = it },
                    versionName = versionName,
                    onVersionNameChange = { versionName = it },
                    versionCodeText = versionCodeText,
                    onVersionCodeChange = { versionCodeText = it },
                    selectedIconTemplateId = selectedIconTemplateId,
                    onIconTemplateSelected = { selectedIconTemplateId = it },
                    selectedIconBgHex = selectedIconBgHex,
                    onIconBgSelected = { selectedIconBgHex = it }
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { includeRootFolder = !includeRootFolder }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Wrap inside project folder",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Keeps extracted files inside a clean subfolder",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = includeRootFolder,
                            onCheckedChange = { includeRootFolder = it },
                            modifier = Modifier.testTag("export_zip_root_folder_switch")
                        )
                    }
                }
            }

            // Expandable file manifest
            Surface(
                onClick = { showEntries = !showEntries },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("export_zip_toggle_manifest")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Archive Contents (${summary.entryPaths.size} files)",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Icon(
                            imageVector = if (showEntries) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (showEntries) "Hide archive files" else "Show archive files",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    AnimatedVisibility(visible = showEntries) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                            Spacer(modifier = Modifier.height(4.dp))
                            summary.entryPaths.take(40).forEach { entryPath ->
                                Text(
                                    text = "• $entryPath",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (summary.entryPaths.size > 40) {
                                Text(
                                    text = "...and ${summary.entryPaths.size - 40} more files",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // Primary actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onDownloadZip(summary) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("export_zip_download_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Download", fontWeight = FontWeight.Bold, maxLines = 1)
                }

                FilledTonalButton(
                    onClick = { onShareZip(summary) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("export_zip_share_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share", fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }

            OutlinedButton(
                onClick = { onSaveZipAs(summary) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("export_zip_save_as_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save As to Device Folder...", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ArchiveStatBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Text(
            text = text,
            fontSize = 10.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}
