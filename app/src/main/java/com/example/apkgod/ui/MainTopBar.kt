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
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.UploadFile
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.apkgod.data.ProviderType
import com.example.apkgod.ui.theme.LocalAppAccentPalette
import com.example.apkgod.viewmodel.CompiledApkRecord
import com.example.apkgod.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainTopBar(
    selectedTab: Int,
    screenSubtitle: String,
    selectedProvider: ProviderType,
    isLightMode: Boolean,
    isNarrowPhone: Boolean,
    consoleBadgeErrors: Int,
    showOverflowMenu: Boolean,
    lastCompiledApk: CompiledApkRecord?,
    isHubSubRoute: Boolean,
    haptic: HapticFeedback,
    onBackFromSubRoute: () -> Unit,
    onTitleClick: () -> Unit,
    onOpenSessions: () -> Unit,
    onNewChat: () -> Unit,
    onOpenTerminal: () -> Unit,
    onToggleOverflowMenu: (Boolean) -> Unit,
    onOpenBuildApkDialog: () -> Unit,
    onExportApk: () -> Unit,
    onLoadSampleNotepad: () -> Unit,
    onOpenWorkspaceExportSheet: () -> Unit,
    onOpenProjectImportSheet: () -> Unit = {},
    onOpenComposeGenerator: () -> Unit = {},
    showSplitPreviewToggle: Boolean = false,
    isSplitPreviewEnabled: Boolean = false,
    onToggleSplitPreview: () -> Unit = {}
) {
    val accentPalette = LocalAppAccentPalette.current
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TopAppBar(
                navigationIcon = {
                    if (isHubSubRoute) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onBackFromSubRoute()
                            },
                            modifier = Modifier.testTag("top_bar_back_to_hub")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Workspace Hub",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onTitleClick)
                            .padding(vertical = 2.dp)
                            .testTag("active_model_subtitle")
                    ) {
                        if (!isHubSubRoute) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isLightMode) Color(0xFF1A1D24) else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, accentPalette.primary.copy(alpha = 0.45f)),
                                shadowElevation = if (isLightMode) 4.dp else 0.dp,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                                    contentDescription = "Ai ApkBuild",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(4.dp)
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
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isHubSubRoute) 18.sp else 22.sp,
                                lineHeight = if (isHubSubRoute) 22.sp else 26.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(accentPalette.primary)
                                )
                                Text(
                                    text = screenSubtitle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (selectedTab != MainViewModel.TAB_SETTINGS) {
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
                    if (showSplitPreviewToggle && (selectedTab == MainViewModel.TAB_CHAT || selectedTab == MainViewModel.TAB_CODE)) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleSplitPreview()
                            },
                            modifier = Modifier.testTag("top_bar_split_preview_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DesktopWindows,
                                contentDescription = if (isSplitPreviewEnabled) "Close Split Preview" else "Open Split Preview",
                                tint = if (isSplitPreviewEnabled) accentPalette.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    if (selectedTab == MainViewModel.TAB_CHAT && !isNarrowPhone) {
                        IconButton(
                            onClick = onOpenSessions,
                            modifier = Modifier.testTag("sessions_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = "Saved Chats",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onNewChat()
                            },
                            modifier = Modifier.testTag("new_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddComment,
                                contentDescription = "New Chat",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenTerminal()
                        },
                        modifier = Modifier.testTag("terminal_logs_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (consoleBadgeErrors > 0) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ) {
                                        Text("${consoleBadgeErrors.coerceAtMost(99)}", fontSize = 10.sp)
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Terminal,
                                contentDescription = "Console Output",
                                tint = when {
                                    selectedTab == MainViewModel.TAB_CONSOLE -> accentPalette.primary
                                    consoleBadgeErrors > 0 -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                    Box {
                        IconButton(
                            onClick = { onToggleOverflowMenu(true) },
                            modifier = Modifier.testTag("top_bar_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Project menu",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { onToggleOverflowMenu(false) },
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Saved Chats",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    onToggleOverflowMenu(false)
                                    onOpenSessions()
                                },
                                modifier = Modifier.testTag("sessions_menu_item")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "New Chat",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.AddComment,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    onToggleOverflowMenu(false)
                                    onNewChat()
                                },
                                modifier = Modifier.testTag("new_chat_menu_item")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Compose Generator",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color(0xFF7F52FF)
                                    )
                                },
                                onClick = {
                                    onToggleOverflowMenu(false)
                                    onOpenComposeGenerator()
                                },
                                modifier = Modifier.testTag("compose_generator_menu_item")
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Terminal Logs",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Terminal,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    onToggleOverflowMenu(false)
                                    onOpenTerminal()
                                },
                                modifier = Modifier.testTag("terminal_menu_item")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Build APK",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Android,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    onToggleOverflowMenu(false)
                                    onOpenBuildApkDialog()
                                },
                                modifier = Modifier.testTag("build_apk_menu_item")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (lastCompiledApk != null) "Export Compiled APK" else "Export App APK",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    onToggleOverflowMenu(false)
                                    onExportApk()
                                },
                                modifier = Modifier.testTag("export_apk_to_storage_menu_item")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Load Sample: Notepad",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    onToggleOverflowMenu(false)
                                    onLoadSampleNotepad()
                                },
                                modifier = Modifier.testTag("load_sample_notepad_menu_item")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Import ZIP / GitHub",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.UploadFile,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    onToggleOverflowMenu(false)
                                    onOpenProjectImportSheet()
                                },
                                modifier = Modifier.testTag("import_project_menu_item")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Export / Share ZIP",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Archive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    onToggleOverflowMenu(false)
                                    onOpenWorkspaceExportSheet()
                                },
                                modifier = Modifier.testTag("export_project_menu_item")
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    }
}
