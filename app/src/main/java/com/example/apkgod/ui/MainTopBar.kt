package com.example.apkgod.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.apkgod.ui.theme.LocalAppAccentPalette
import com.example.apkgod.viewmodel.CompiledApkRecord
import com.example.apkgod.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainTopBar(
    selectedTab: Int,
    screenSubtitle: String,
    isNarrowPhone: Boolean,
    consoleBadgeErrors: Int,
    showOverflowMenu: Boolean,
    lastCompiledApk: CompiledApkRecord?,
    isSubRoute: Boolean,
    haptic: HapticFeedback,
    onBackFromSubRoute: () -> Unit,
    onTitleClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSessions: () -> Unit,
    onNewChat: () -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenOfflineModels: () -> Unit,
    onToggleOverflowMenu: (Boolean) -> Unit,
    onOpenBuildApkDialog: () -> Unit,
    onExportApk: () -> Unit,
    onOpenWorkspaceExportSheet: () -> Unit,
    onOpenProjectImportSheet: () -> Unit = {},
    onOpenComposeGenerator: () -> Unit = {},
    showSplitPreviewToggle: Boolean = false,
    isSplitPreviewEnabled: Boolean = false,
    onToggleSplitPreview: () -> Unit = {},
    checkpointsCount: Int = 0,
    onOpenCheckpoints: () -> Unit = {}
) {
    val accentPalette = LocalAppAccentPalette.current
    val isSettingsRoute = selectedTab == MainViewModel.TAB_SETTINGS
    val isBuildTab = selectedTab == MainViewModel.TAB_CHAT

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TopAppBar(
                navigationIcon = {
                    if (isSubRoute) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onBackFromSubRoute()
                            },
                            modifier = Modifier.testTag("top_bar_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Build",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (isNarrowPhone) 10.dp else 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = isBuildTab, onClick = onTitleClick)
                            .padding(vertical = 2.dp)
                            .testTag("active_model_subtitle")
                    ) {
                        if (!isSubRoute) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.size(if (isNarrowPhone) 32.dp else 36.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                                    contentDescription = "Ai ApkBuild",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(3.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = "Ai ApkBuild",
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = if (isSubRoute) 17.sp else if (isNarrowPhone) 16.sp else 18.sp,
                                lineHeight = 20.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(accentPalette.primary)
                                )
                                Text(
                                    text = screenSubtitle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isBuildTab) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Switch model",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                },
                actions = {
                    if (!isSettingsRoute) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenSettings()
                            },
                            modifier = Modifier.testTag("top_bar_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Box {
                        IconButton(
                            onClick = { onToggleOverflowMenu(true) },
                            modifier = Modifier.testTag("top_bar_menu_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (consoleBadgeErrors > 0) {
                                        Badge(containerColor = MaterialTheme.colorScheme.error)
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "More tools",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { onToggleOverflowMenu(false) },
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            MenuSectionHeader("Create")
                            DropdownMenuItem(
                                text = { Text("New Chat", color = MaterialTheme.colorScheme.onSurface) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.AddComment,
                                        contentDescription = null,
                                        tint = accentPalette.primary
                                    )
                                },
                                onClick = {
                                    onToggleOverflowMenu(false)
                                    onNewChat()
                                },
                                modifier = Modifier.testTag("new_chat_menu_item")
                            )
                            DropdownMenuItem(
                                text = { Text("Saved Chats", color = MaterialTheme.colorScheme.onSurface) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = {
                                    onToggleOverflowMenu(false)
                                    onOpenSessions()
                                },
                                modifier = Modifier.testTag("sessions_menu_item")
                            )
                            DropdownMenuItem(
                                text = { Text("Compose Generator", color = MaterialTheme.colorScheme.onSurface) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = accentPalette.primary
                                    )
                                },
                                onClick = {
                                    onToggleOverflowMenu(false)
                                    onOpenComposeGenerator()
                                },
                                modifier = Modifier.testTag("compose_generator_menu_item")
                            )
                            if (showSplitPreviewToggle &&
                                (selectedTab == MainViewModel.TAB_CHAT || selectedTab == MainViewModel.TAB_CODE)
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (isSplitPreviewEnabled) "Close Split Preview" else "Split Preview",
                                            color = if (isSplitPreviewEnabled) accentPalette.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.ViewColumn,
                                            contentDescription = null,
                                            tint = if (isSplitPreviewEnabled) accentPalette.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        onToggleOverflowMenu(false)
                                        onToggleSplitPreview()
                                    },
                                    modifier = Modifier.testTag("split_preview_menu_item")
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            MenuSectionHeader("Tools")
                            DropdownMenuItem(
                                text = { Text("Icon & Splash Studio", color = MaterialTheme.colorScheme.onSurface) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Palette,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = {
                                    onToggleOverflowMenu(false)
                                    onOpenStudio()
                                },
                                modifier = Modifier.testTag("studio_menu_item")
                            )
                            DropdownMenuItem(
                                text = { Text("Offline LLM Manager", color = MaterialTheme.colorScheme.onSurface) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Memory,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = {
                                    onToggleOverflowMenu(false)
                                    onOpenOfflineModels()
                                },
                                modifier = Modifier.testTag("offline_llm_menu_item")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (consoleBadgeErrors > 0) "Console & Logs ($consoleBadgeErrors)" else "Console & Logs",
                                        color = if (consoleBadgeErrors > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Terminal,
                                        contentDescription = null,
                                        tint = if (consoleBadgeErrors > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = {
                                    onToggleOverflowMenu(false)
                                    onOpenTerminal()
                                },
                                modifier = Modifier.testTag("console_menu_item")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (checkpointsCount > 0) "Build Checkpoints ($checkpointsCount)" else "Build Checkpoints",
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = {
                                    onToggleOverflowMenu(false)
                                    onOpenCheckpoints()
                                },
                                modifier = Modifier.testTag("checkpoints_menu_item")
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            MenuSectionHeader("Project")
                            DropdownMenuItem(
                                text = { Text("Import ZIP / GitHub", color = MaterialTheme.colorScheme.onSurface) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.UploadFile,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = {
                                    onToggleOverflowMenu(false)
                                    onOpenProjectImportSheet()
                                },
                                modifier = Modifier.testTag("import_project_menu_item")
                            )
                            DropdownMenuItem(
                                text = { Text("Export ZIP", color = MaterialTheme.colorScheme.onSurface) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Archive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = {
                                    onToggleOverflowMenu(false)
                                    onOpenWorkspaceExportSheet()
                                },
                                modifier = Modifier.testTag("export_project_menu_item")
                            )
                            DropdownMenuItem(
                                text = { Text("Build APK", color = MaterialTheme.colorScheme.onSurface) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Android,
                                        contentDescription = null,
                                        tint = accentPalette.primary
                                    )
                                },
                                onClick = {
                                    onToggleOverflowMenu(false)
                                    onOpenBuildApkDialog()
                                },
                                modifier = Modifier.testTag("build_apk_menu_item")
                            )
                            if (lastCompiledApk != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Export Compiled APK",
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Download,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        onToggleOverflowMenu(false)
                                        onExportApk()
                                    },
                                    modifier = Modifier.testTag("export_apk_to_storage_menu_item")
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
private fun MenuSectionHeader(label: String) {
    Text(
        text = label.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
    )
}
