package com.example.apkgod.ui

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.Log
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.R
import com.example.apkgod.data.ApkBuilder
import com.example.apkgod.data.ApkVerificationResult
import com.example.apkgod.data.BuildServerHealthResult
import com.example.apkgod.data.ChatSession
import com.example.apkgod.data.GradleLogCategory
import com.example.apkgod.data.GradleLogParserEngine
import com.example.apkgod.data.GradleTaskLogSection
import com.example.apkgod.data.GradleTaskStatus
import com.example.apkgod.data.ModelDiscoveryService
import com.example.apkgod.data.ProviderType
import com.example.apkgod.viewmodel.ApkBuildLogLine
import com.example.apkgod.viewmodel.ApkBuildPhase
import com.example.apkgod.viewmodel.ApkBuildUiState
import com.example.apkgod.viewmodel.ApkExportProgress
import com.example.apkgod.viewmodel.ApkExportStage
import com.example.apkgod.viewmodel.ConsoleLogLevel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit
) {
    val scale = remember { Animatable(0.88f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        scale.animateTo(1f, animationSpec = tween(500, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        alpha.animateTo(1f, animationSpec = tween(420))
        delay(550L)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(320))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF0E1013), Color(0xFF16191F))
                    )
                )
                .testTag("splash_overlay"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .scale(scale.value)
                    .alpha(alpha.value)
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xFF16191F),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                    modifier = Modifier.size(96.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                        contentDescription = "Ai ApkBuild Logo",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                    )
                }
                Text(
                    text = "Ai ApkBuild",
                    color = Color(0xFFF1F5F9),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp
                )
                Text(
                    text = "Native Jetpack Compose Studio",
                    color = Color(0xFF0EA5E9),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmptyProjectState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onGoToChat: () -> Unit,
    onImportProject: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val adaptiveSpec = LocalAdaptiveDisplaySpec.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = adaptiveSpec.horizontalPadding + 8.dp, vertical = adaptiveSpec.verticalPadding + 8.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.size(if (adaptiveSpec.isCompactHeight) 56.dp else 72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(if (adaptiveSpec.isCompactHeight) 28.dp else 36.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 460.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 460.dp)
        )
        Spacer(modifier = Modifier.height(18.dp))
        ResponsiveFlowActionRow(
            horizontalAlignment = Alignment.CenterHorizontally,
            horizontalSpacing = 10.dp,
            verticalSpacing = 8.dp
        ) {
            Button(
                onClick = onGoToChat,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("empty_go_to_chat_button")
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Go to Build", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (onImportProject != null) {
                OutlinedButton(
                    onClick = onImportProject,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("empty_import_zip_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.UploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Import ZIP / GitHub", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private val BUILD_TIME_FORMAT = SimpleDateFormat("HH:mm:ss", Locale.US)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ApkBuildDialog(
    state: ApkBuildUiState,
    exportProgress: ApkExportProgress? = null,
    onDismissExportProgress: () -> Unit = {},
    onPrepareZip: (appName: String, packageId: String) -> Unit,
    onBuildRemoteApk: (appName: String, packageId: String, serverUrl: String, buildType: String) -> Unit,
    onRunGitHubCloudBuild: ((appName: String, packageId: String, repo: String, branch: String, token: String) -> Unit)? = null,
    onCancelBuild: () -> Unit,
    onShareZip: (ByteArray) -> Unit,
    onDownloadApk: (apkBytes: ByteArray, appName: String, onSaved: (String) -> Unit) -> Unit,
    onSaveApkAs: (apkBytes: ByteArray, appName: String, onSaved: (String) -> Unit) -> Unit,
    onInstallApk: (apkBytes: ByteArray, appName: String) -> Unit,
    onShareApk: (apkBytes: ByteArray, appName: String) -> Unit,
    onCopyServerScript: () -> Unit,
    onCopyTermuxSetup: () -> Unit = {},
    onCopyBuildLogs: (Int) -> Unit,
    onOpenGradleConsole: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    if (state is ApkBuildUiState.Hidden) return

    val adaptiveSpec = LocalAdaptiveDisplaySpec.current
    val coroutineScope = rememberCoroutineScope()
    var appName by remember { mutableStateOf("Ai ApkBuild App") }
    var packageId by remember { mutableStateOf("com.apkgod.webapp") }
    var serverUrl by remember { mutableStateOf("") }
    var buildType by remember { mutableStateOf("debug") }
    var isCheckingHealth by remember { mutableStateOf(false) }
    var healthResult by remember { mutableStateOf<BuildServerHealthResult?>(null) }
    var lastHealthResult by remember { mutableStateOf<BuildServerHealthResult?>(null) }
    var showGitHubCloud by remember { mutableStateOf(false) }
    var ghRepo by remember { mutableStateOf("") }
    var ghBranch by remember { mutableStateOf("main") }
    var ghToken by remember { mutableStateOf("") }
    var downloadedStatusNote by remember(state) { mutableStateOf<String?>(null) }

    LaunchedEffect(healthResult) {
        if (healthResult != null) {
            lastHealthResult = healthResult
        }
    }

    LaunchedEffect(state) {
        if (state is ApkBuildUiState.ReadyToPrepare) {
            appName = state.defaultAppName
            packageId = state.defaultPackageId
            serverUrl = state.serverUrl
            healthResult = null
        }
    }

    var showServerGuide by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current
    val isBuilding = state is ApkBuildUiState.BuildingRemote

    Dialog(
        onDismissRequest = { if (!isBuilding) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isBuilding,
            dismissOnClickOutside = !isBuilding
        )
    ) {
        ResponsiveDialogSurface(
            maxWidth = 580.dp,
            modifier = Modifier.testTag("apk_build_dialog")
        ) { dialogSpec ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(if (adaptiveSpec.isNarrowPhone) 14.dp else 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val headerContainerColor by animateColorAsState(
                            targetValue = when (state) {
                                is ApkBuildUiState.Error -> MaterialTheme.colorScheme.errorContainer
                                is ApkBuildUiState.BuiltApk, is ApkBuildUiState.PreparedZip -> Color(0xFF14532D).copy(alpha = 0.25f)
                                else -> MaterialTheme.colorScheme.primaryContainer
                            },
                            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                            label = "apk_header_badge_bg"
                        )
                        val headerIconTint by animateColorAsState(
                            targetValue = when (state) {
                                is ApkBuildUiState.Error -> MaterialTheme.colorScheme.error
                                is ApkBuildUiState.BuiltApk, is ApkBuildUiState.PreparedZip -> Color(0xFF22C55E)
                                else -> MaterialTheme.colorScheme.primary
                            },
                            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                            label = "apk_header_badge_tint"
                        )
                        val headerIconKey = when (state) {
                            is ApkBuildUiState.Error -> 1
                            is ApkBuildUiState.BuiltApk, is ApkBuildUiState.PreparedZip -> 2
                            else -> 0
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = headerContainerColor,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                AnimatedContent(
                                    targetState = headerIconKey,
                                    transitionSpec = {
                                        (fadeIn(tween(220)) + scaleIn(
                                            initialScale = 0.65f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )) togetherWith (fadeOut(tween(150)) + scaleOut(
                                            targetScale = 0.75f,
                                            animationSpec = tween(150)
                                        ))
                                    },
                                    label = "apk_header_status_icon"
                                ) { key ->
                                    Icon(
                                        imageVector = when (key) {
                                            1 -> Icons.Default.Error
                                            2 -> Icons.Default.CheckCircle
                                            else -> Icons.Default.Android
                                        },
                                        contentDescription = null,
                                        tint = headerIconTint,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Build Android APK",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subtitle = when (state) {
                                is ApkBuildUiState.ReadyToPrepare ->
                                    if (state.isNativeAndroid) "Native Android • ${state.fileCount} files" else "Web App • ${state.fileCount} files"
                                is ApkBuildUiState.BuildingRemote ->
                                    "${state.phase.label} • ${state.elapsedSeconds}s"
                                is ApkBuildUiState.PreparedZip -> "Project ZIP ready"
                                is ApkBuildUiState.BuiltApk ->
                                    "Compiled in ${state.durationSeconds}s • ${ProjectExportHelper.formatByteSize(state.apkBytes.size)}"
                                is ApkBuildUiState.Error -> "Build interrupted or failed"
                                ApkBuildUiState.Hidden -> ""
                            }
                            AnimatedContent(
                                targetState = subtitle,
                                transitionSpec = {
                                    (fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 3 }) togetherWith
                                        (fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 3 })
                                },
                                label = "apk_header_subtitle"
                            ) { text ->
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (!isBuilding) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("apk_dialog_close_icon")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Body
                when (state) {
                    is ApkBuildUiState.ReadyToPrepare -> {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                        ) {
                            OutlinedTextField(
                                value = appName,
                                onValueChange = { appName = it },
                                label = { Text("App Name") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("apk_app_name_input")
                            )

                            OutlinedTextField(
                                value = packageId,
                                onValueChange = { packageId = it },
                                label = { Text("Package ID") },
                                placeholder = { Text(state.defaultPackageId) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("apk_package_id_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Build Type:",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FilterChip(
                                    selected = buildType == "debug",
                                    onClick = { buildType = "debug" },
                                    label = { Text("Debug") },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("build_type_debug_chip")
                                )
                                FilterChip(
                                    selected = buildType == "release",
                                    onClick = { buildType = "release" },
                                    label = { Text("Release") },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("build_type_release_chip")
                                )
                            }

                            AnimatedVisibility(
                                visible = buildType == "release",
                                enter = fadeIn(tween(220)) + expandVertically(tween(240, easing = FastOutSlowInEasing)),
                                exit = fadeOut(tween(160)) + shrinkVertically(tween(200, easing = FastOutSlowInEasing))
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Signed release builds require KEYSTORE_PATH, STORE_PASSWORD, KEY_ALIAS, and KEY_PASSWORD environment variables configured on your build server. Passwords are never sent from this app.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = serverUrl,
                                onValueChange = {
                                    serverUrl = it
                                    healthResult = null
                                },
                                label = { Text("Remote / Termux Build Server URL (optional)") },
                                placeholder = { Text("Optional: ${ApkBuilder.TERMUX_DEFAULT_BUILD_URL}") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("apk_server_url_input")
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FilterChip(
                                    selected = serverUrl.trim() == ApkBuilder.TERMUX_DEFAULT_BUILD_URL,
                                    onClick = {
                                        healthResult = null
                                        serverUrl = if (serverUrl.trim() == ApkBuilder.TERMUX_DEFAULT_BUILD_URL) {
                                            ""
                                        } else {
                                            ApkBuilder.TERMUX_DEFAULT_BUILD_URL
                                        }
                                    },
                                    label = { Text("Use Termux Local", fontSize = 12.sp) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Terminal,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("apk_dialog_termux_preset_chip")
                                )
                                OutlinedButton(
                                    onClick = {
                                        val target = serverUrl.trim()
                                        isCheckingHealth = true
                                        healthResult = null
                                        coroutineScope.launch {
                                            healthResult = ApkBuilder.checkBuildServerHealth(target)
                                            isCheckingHealth = false
                                        }
                                    },
                                    enabled = !isCheckingHealth && serverUrl.isNotBlank(),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("test_build_server_button")
                                ) {
                                    if (isCheckingHealth) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isCheckingHealth) "Checking..." else "Test Server", fontSize = 12.sp)
                                }
                            }

                            AnimatedVisibility(
                                visible = healthResult != null,
                                enter = fadeIn(tween(220)) + expandVertically(tween(250, easing = FastOutSlowInEasing)),
                                exit = fadeOut(tween(160)) + shrinkVertically(tween(200, easing = FastOutSlowInEasing))
                            ) {
                                lastHealthResult?.let { health ->
                                    val statusColor = if (health.reachable) Color(0xFF22C55E) else MaterialTheme.colorScheme.error
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = statusColor.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("build_server_health_status")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (health.reachable) Icons.Default.CheckCircle else Icons.Default.Error,
                                                    contentDescription = null,
                                                    tint = statusColor,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = if (health.reachable) "Server Reachable" else "Server Unreachable",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = statusColor
                                                )
                                            }
                                            Text(
                                                text = health.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            AnimatedVisibility(
                                                visible = health.reachable && buildType == "release" && !health.releaseSigningReady,
                                                enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                                                exit = fadeOut(tween(140)) + shrinkVertically(tween(160))
                                            ) {
                                                Text(
                                                    text = "Note: Release signing env vars are not set on this server yet.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = state.isNativeAndroid && serverUrl.isBlank(),
                                enter = fadeIn(tween(220)) + expandVertically(tween(240, easing = FastOutSlowInEasing)),
                                exit = fadeOut(tween(160)) + shrinkVertically(tween(200, easing = FastOutSlowInEasing))
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("native_android_build_notice_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier
                                                .padding(top = 1.dp)
                                                .size(16.dp)
                                        )
                                        Text(
                                            text = "Native Kotlin/Compose code needs the Termux Local Server (tap chip above), GitHub Actions Cloud Build below, or Export ZIP -> Android Studio to compile into a standalone APK.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    }
                                }
                            }

                            if (onRunGitHubCloudBuild != null) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showGitHubCloud = !showGitHubCloud }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "GitHub Actions Cloud Build",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Icon(
                                                imageVector = if (showGitHubCloud) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        AnimatedVisibility(visible = showGitHubCloud) {
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(
                                                    text = "Pushes this Gradle project to your GitHub repo, runs .github/workflows/build-apk.yml, and downloads the compiled debug APK directly into the app. Your token stays in memory for this session only.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                OutlinedTextField(
                                                    value = ghRepo,
                                                    onValueChange = { ghRepo = it },
                                                    label = { Text("Repository (owner/repo)") },
                                                    placeholder = { Text("username/my-android-app") },
                                                    singleLine = true,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("github_cloud_repo_input")
                                                )
                                                OutlinedTextField(
                                                    value = ghBranch,
                                                    onValueChange = { ghBranch = it },
                                                    label = { Text("Branch") },
                                                    placeholder = { Text("main") },
                                                    singleLine = true,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("github_cloud_branch_input")
                                                )
                                                OutlinedTextField(
                                                    value = ghToken,
                                                    onValueChange = { ghToken = it },
                                                    label = { Text("GitHub Token (repo + workflow)") },
                                                    placeholder = { Text("Session-only, never stored") },
                                                    singleLine = true,
                                                    visualTransformation = PasswordVisualTransformation(),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("github_cloud_token_input")
                                                )
                                                Button(
                                                    onClick = {
                                                        onRunGitHubCloudBuild(appName, packageId, ghRepo, ghBranch, ghToken)
                                                    },
                                                    enabled = ghRepo.isNotBlank() && ghToken.isNotBlank(),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 48.dp)
                                                        .testTag("run_github_cloud_build_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.UploadFile,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Run Cloud Build")
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showServerGuide = !showServerGuide }
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Guided Termux Setup Checklist",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Icon(
                                            imageVector = if (showServerGuide) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    AnimatedVisibility(visible = showServerGuide) {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = "1. Copy and run the Termux setup script (installs OpenJDK 17, Gradle, Python, ARM64 aapt2, Android SDK).\n2. Save and run server.py (listens on http://127.0.0.1:8080/build).\n3. Optional Release Signing: export KEYSTORE_PATH, STORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD in Termux before launching server.py.\n4. Tap 'Use Termux Local' and 'Test Server' above to verify /health.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            OutlinedButton(
                                                onClick = {
                                                    clipboardManager.setText(AnnotatedString(ApkBuilder.TERMUX_SETUP_SCRIPT))
                                                    onCopyTermuxSetup()
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("copy_termux_setup_script_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Terminal,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Copy Termux Setup Script", fontSize = 12.sp)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    clipboardManager.setText(AnnotatedString(ApkBuilder.BUILD_SERVER_PYTHON_SCRIPT))
                                                    onCopyServerScript()
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("copy_build_server_script_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.ContentCopy,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Copy Build Server Script (server.py)", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is ApkBuildUiState.BuildingRemote -> {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                        ) {
                            BuildPipelineProgressHeader(
                                activeStep = state.phase.stepIndex,
                                statusText = state.statusText,
                                progress = state.progress,
                                elapsedSeconds = state.elapsedSeconds,
                                isError = false
                            )
                            BuildLogOutputPanel(
                                logs = state.logs,
                                isBuildActive = true,
                                isError = false,
                                onCopyLogs = {
                                    clipboardManager.setText(AnnotatedString(state.logs.joinToString("\n") { it.text }))
                                    onCopyBuildLogs(state.logs.size)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(adaptiveSpec.maxBuildLogHeightDp.dp)
                            )
                        }
                    }

                    is ApkBuildUiState.PreparedZip -> {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            if (state.logs.isNotEmpty()) {
                                BuildLogOutputPanel(
                                    logs = state.logs,
                                    isBuildActive = false,
                                    isError = false,
                                    onCopyLogs = {
                                        clipboardManager.setText(AnnotatedString(state.logs.joinToString("\n") { it.text }))
                                        onCopyBuildLogs(state.logs.size)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height((adaptiveSpec.maxBuildLogHeightDp - 30).coerceAtLeast(120).dp)
                                )
                            }
                        }
                    }

                    is ApkBuildUiState.BuiltApk -> {
                        val sizeText = remember(state.apkBytes) {
                            ProjectExportHelper.formatByteSize(state.apkBytes.size)
                        }
                        val displayApkName = remember(state.appName) {
                            "${ProjectExportHelper.sanitizeAppSlug(state.appName)}-debug.apk"
                        }
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                        ) {
                            BuildPipelineProgressHeader(
                                activeStep = 4,
                                statusText = "Signed debug APK ready ($sizeText)",
                                progress = 1f,
                                elapsedSeconds = state.durationSeconds,
                                isError = false
                            )

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("compiled_apk_file_card")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color(0xFF14532D).copy(alpha = 0.22f),
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Android,
                                                    contentDescription = null,
                                                    tint = Color(0xFF22C55E),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = displayApkName,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val detailText = buildString {
                                                append(sizeText)
                                                if (state.packageId.isNotBlank()) {
                                                    append(" • ")
                                                    append(state.packageId)
                                                }
                                            }
                                            Text(
                                                text = detailText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    val verification = remember(state.apkBytes, state.verification) {
                                        state.verification ?: ApkBuilder.verifyApkArchive(state.apkBytes)
                                    }
                                    val verificationBadgeState = remember(state.apkBytes) {
                                        MutableTransitionState(false).apply { targetState = true }
                                    }
                                    AnimatedVisibility(
                                        visibleState = verificationBadgeState,
                                        enter = fadeIn(tween(260)) + scaleIn(
                                            initialScale = 0.92f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        ) + expandVertically(tween(240, easing = FastOutSlowInEasing)),
                                        exit = fadeOut(tween(160)) + shrinkVertically(tween(180))
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                                .testTag("apk_verification_badge")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.VerifiedUser,
                                                contentDescription = null,
                                                tint = if (verification.isValid) Color(0xFF22C55E) else MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            val checksText = buildList {
                                                if (verification.hasManifest) add("Manifest")
                                                if (verification.hasDex) add("DEX")
                                                if (verification.hasResources) add("Res")
                                                add(if (verification.isSigned) "Signed" else "Unsigned")
                                                if (verification.sha256Short.isNotBlank()) add("SHA ${verification.sha256Short}")
                                            }.joinToString(" • ")
                                            Text(
                                                text = if (verification.isValid) "Verified APK • $checksText" else (verification.errorMessage ?: "Invalid APK"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (verification.isValid) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    val isExportingApk = exportProgress?.isActive == true
                                    var lastExportProgress by remember(state) { mutableStateOf(exportProgress) }
                                    var lastDownloadedNote by remember(state) { mutableStateOf(downloadedStatusNote) }
                                    LaunchedEffect(exportProgress) {
                                        if (exportProgress != null) lastExportProgress = exportProgress
                                    }
                                    LaunchedEffect(downloadedStatusNote) {
                                        if (downloadedStatusNote != null) lastDownloadedNote = downloadedStatusNote
                                    }
                                    AnimatedVisibility(
                                        visible = exportProgress != null,
                                        enter = fadeIn(tween(220)) + expandVertically(tween(240, easing = FastOutSlowInEasing)),
                                        exit = fadeOut(tween(170)) + shrinkVertically(tween(200, easing = FastOutSlowInEasing))
                                    ) {
                                        lastExportProgress?.let { activeProgress ->
                                            ApkExportProgressCard(
                                                progress = activeProgress,
                                                onDismiss = onDismissExportProgress
                                            )
                                        }
                                    }

                                    AnimatedVisibility(
                                        visible = exportProgress == null && downloadedStatusNote != null,
                                        enter = fadeIn(tween(240)) + scaleIn(
                                            initialScale = 0.94f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        ) + expandVertically(tween(240, easing = FastOutSlowInEasing)),
                                        exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.95f, animationSpec = tween(160)) + shrinkVertically(tween(190, easing = FastOutSlowInEasing))
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFF14532D).copy(alpha = 0.20f))
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                                .testTag("apk_download_status_badge")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = Color(0xFF22C55E),
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = lastDownloadedNote.orEmpty(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF22C55E),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    ResponsiveAdaptiveRowColumn(
                                        shouldStack = dialogSpec.stackCompactControls,
                                        spacing = 8.dp,
                                        first = { btnMod ->
                                            Button(
                                                onClick = {
                                                    onDownloadApk(state.apkBytes, state.appName) { savedMsg ->
                                                        downloadedStatusNote = savedMsg
                                                    }
                                                },
                                                enabled = !isExportingApk,
                                                modifier = btnMod
                                                    .heightIn(min = 48.dp)
                                                    .testTag("download_built_apk_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Download,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (isExportingApk) "Exporting..." else "Save to Downloads",
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        },
                                        second = { btnMod ->
                                            OutlinedButton(
                                                onClick = {
                                                    onSaveApkAs(state.apkBytes, state.appName) { savedMsg ->
                                                        downloadedStatusNote = savedMsg
                                                    }
                                                },
                                                enabled = !isExportingApk,
                                                modifier = btnMod
                                                    .heightIn(min = 48.dp)
                                                    .testTag("save_apk_as_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.FolderOpen,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Choose Folder", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    )

                                    FilledTonalButton(
                                        onClick = { onShareApk(state.apkBytes, state.appName) },
                                        enabled = !isExportingApk,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("share_built_apk_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Share,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Share APK File", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }

                            if (state.logs.isNotEmpty()) {
                                BuildLogOutputPanel(
                                    logs = state.logs,
                                    isBuildActive = false,
                                    isError = false,
                                    onCopyLogs = {
                                        clipboardManager.setText(AnnotatedString(state.logs.joinToString("\n") { it.text }))
                                        onCopyBuildLogs(state.logs.size)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height((adaptiveSpec.maxBuildLogHeightDp - 60).coerceAtLeast(110).dp)
                                )
                            }
                        }
                    }

                    is ApkBuildUiState.Error -> {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                        ) {
                            BuildPipelineProgressHeader(
                                activeStep = state.failedStepIndex,
                                statusText = state.message,
                                progress = 1f,
                                elapsedSeconds = 0,
                                isError = true
                            )
                            if (state.logs.isNotEmpty()) {
                                BuildLogOutputPanel(
                                    logs = state.logs,
                                    isBuildActive = false,
                                    isError = true,
                                    onCopyLogs = {
                                        clipboardManager.setText(AnnotatedString(state.logs.joinToString("\n") { it.text }))
                                        onCopyBuildLogs(state.logs.size)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(adaptiveSpec.maxBuildLogHeightDp.dp)
                                )
                            }
                        }
                    }

                    ApkBuildUiState.Hidden -> Unit
                }

                // Footer Actions
                ResponsiveFlowActionRow(
                    horizontalAlignment = Alignment.End,
                    horizontalSpacing = 8.dp,
                    verticalSpacing = 8.dp
                ) {
                    when (state) {
                        is ApkBuildUiState.ReadyToPrepare -> {
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Close", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { onPrepareZip(appName, packageId) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("prepare_for_build_button")
                            ) {
                                Text("Export ZIP", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = { onBuildRemoteApk(appName, packageId, serverUrl, buildType) },
                                enabled = true,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("build_remote_apk_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Build,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (buildType == "release") "Build Release" else "Build APK",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        is ApkBuildUiState.BuildingRemote -> {
                            if (onOpenGradleConsole != null) {
                                OutlinedButton(
                                    onClick = onOpenGradleConsole,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("open_gradle_console_building_button")
                                ) {
                                    Text("Live Console", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            OutlinedButton(
                                onClick = onCancelBuild,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("cancel_apk_build_button")
                            ) {
                                Text("Cancel Build", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        is ApkBuildUiState.PreparedZip -> {
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Close", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = { onShareZip(state.zipBytes) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("share_android_project_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share Project ZIP", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        is ApkBuildUiState.BuiltApk -> {
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Close", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { onInstallApk(state.apkBytes, state.appName) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("install_built_apk_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.InstallMobile,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Install APK", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        is ApkBuildUiState.Error -> {
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Close", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (onOpenGradleConsole != null) {
                                OutlinedButton(
                                    onClick = onOpenGradleConsole,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("open_gradle_console_error_button")
                                ) {
                                    Text("View Console", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            OutlinedButton(
                                onClick = { onPrepareZip(appName, packageId) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("fallback_prepare_build_button")
                            ) {
                                Text("Export ZIP", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            val isGitHubError = state.serverUrl.startsWith("github.com/", ignoreCase = true)
                            if (state.serverUrl.isNotBlank() && !isGitHubError) {
                                Button(
                                    onClick = { onBuildRemoteApk(appName, packageId, state.serverUrl, buildType) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("retry_apk_build_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            } else if (isGitHubError && onRunGitHubCloudBuild != null && ghRepo.isNotBlank() && ghToken.isNotBlank()) {
                                Button(
                                    onClick = { onRunGitHubCloudBuild(appName, packageId, ghRepo, ghBranch, ghToken) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("retry_apk_build_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry Cloud", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }

                        ApkBuildUiState.Hidden -> Unit
                    }
                }
            }
        }
    }
}

private data class GradleBuildStepSpec(
    val label: String,
    val icon: ImageVector
)

private val GRADLE_BUILD_STEPS = listOf(
    GradleBuildStepSpec("Compile", Icons.Default.Code),
    GradleBuildStepSpec("Dexing", Icons.Default.Memory),
    GradleBuildStepSpec("Packaging", Icons.Default.Archive),
    GradleBuildStepSpec("Signing", Icons.Default.VerifiedUser)
)

@Composable
private fun BuildPipelineProgressHeader(
    activeStep: Int,
    statusText: String,
    progress: Float,
    elapsedSeconds: Int,
    isError: Boolean
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "apk_overall_progress"
    )
    val barColor by animateColorAsState(
        targetValue = when {
            isError -> MaterialTheme.colorScheme.error
            activeStep >= GRADLE_BUILD_STEPS.size -> Color(0xFF22C55E)
            else -> MaterialTheme.colorScheme.primary
        },
        animationSpec = tween(durationMillis = 350),
        label = "apk_progress_color"
    )

    val pulseTransition = rememberInfiniteTransition(label = "gradle_step_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gradle_step_pulse_alpha"
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedContent(
                targetState = statusText,
                transitionSpec = {
                    (fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 3 }) togetherWith
                        (fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 3 })
                },
                modifier = Modifier.weight(1f),
                label = "build_status_text"
            ) { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            AnimatedContent(
                targetState = isError,
                transitionSpec = {
                    (fadeIn(tween(200)) + scaleIn(initialScale = 0.85f, animationSpec = tween(200))) togetherWith
                        (fadeOut(tween(140)) + scaleOut(targetScale = 0.85f, animationSpec = tween(140)))
                },
                label = "build_status_percent"
            ) { failed ->
                Text(
                    text = if (failed) "Failed" else "${(animatedProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = barColor
                )
            }
        }

        LinearProgressIndicator(
            progress = { animatedProgress },
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(999.dp))
                .testTag("apk_build_progress_bar")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GRADLE_BUILD_STEPS.forEachIndexed { idx, step ->
                val isDone = !isError && activeStep > idx
                val isCurrent = activeStep == idx
                val isFailedStep = isError && isCurrent

                val stepColor by animateColorAsState(
                    targetValue = when {
                        isFailedStep -> MaterialTheme.colorScheme.error
                        isDone -> Color(0xFF22C55E)
                        isCurrent -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    },
                    animationSpec = tween(durationMillis = 320),
                    label = "step_color_$idx"
                )
                val stepScale by animateFloatAsState(
                    targetValue = if (isCurrent && !isError && activeStep < GRADLE_BUILD_STEPS.size) 1.03f else 1f,
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                    label = "step_scale_$idx"
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = stepColor.copy(alpha = if (isDone || isCurrent) 0.14f else 0.05f),
                    border = BorderStroke(if (isCurrent) 1.5.dp else 1.dp, stepColor.copy(alpha = if (isCurrent) 0.7f else 0.35f)),
                    modifier = Modifier
                        .weight(1f)
                        .scale(stepScale)
                        .testTag("gradle_step_${step.label.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(24.dp)
                        ) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = isCurrent && !isError && activeStep < GRADLE_BUILD_STEPS.size,
                                enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.7f, animationSpec = tween(220)),
                                exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.7f, animationSpec = tween(160))
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = stepColor,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            AnimatedContent(
                                targetState = Triple(isDone, isFailedStep, isCurrent),
                                transitionSpec = {
                                    (fadeIn(tween(220)) + scaleIn(initialScale = 0.8f, animationSpec = tween(220))) togetherWith
                                        (fadeOut(tween(150)) + scaleOut(targetScale = 0.8f, animationSpec = tween(150)))
                                },
                                label = "step_icon_$idx"
                            ) { (done, failed, current) ->
                                when {
                                    failed -> Icon(
                                        imageVector = Icons.Default.Error,
                                        contentDescription = "${step.label} failed",
                                        tint = stepColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    done -> Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "${step.label} completed",
                                        tint = stepColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    else -> Icon(
                                        imageVector = step.icon,
                                        contentDescription = step.label,
                                        tint = stepColor,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .alpha(if (current) pulseAlpha else 0.75f)
                                    )
                                }
                            }
                        }

                        Text(
                            text = step.label,
                            fontSize = 10.sp,
                            fontWeight = if (isDone || isCurrent) FontWeight.Bold else FontWeight.Medium,
                            color = stepColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (idx < GRADLE_BUILD_STEPS.lastIndex) {
                    val connectorActive = !isError && activeStep > idx
                    val connectorColor by animateColorAsState(
                        targetValue = if (connectorActive) Color(0xFF22C55E) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                        animationSpec = tween(durationMillis = 320),
                        label = "connector_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .width(8.dp)
                            .height(2.dp)
                            .background(connectorColor)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = elapsedSeconds > 0 && activeStep < GRADLE_BUILD_STEPS.size && !isError,
            enter = fadeIn(tween(220)) + expandVertically(tween(200, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(160)) + shrinkVertically(tween(180, easing = FastOutSlowInEasing))
        ) {
            Text(
                text = "Elapsed: ${elapsedSeconds}s",
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BuildLogOutputPanel(
    logs: List<ApkBuildLogLine>,
    isBuildActive: Boolean = false,
    isError: Boolean = false,
    onCopyLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rawListState = rememberLazyListState()
    val stepsListState = rememberLazyListState()
    var autoScroll by remember { mutableStateOf(true) }
    var groupedByStep by remember { mutableStateOf(true) }
    val expandedOverrides = remember { mutableStateMapOf<String, Boolean>() }

    val sections = remember(logs, isBuildActive, isError) {
        GradleLogParserEngine.buildTaskSectionsFromApkLogs(
            logs = logs,
            isBuildRunning = isBuildActive,
            isError = isError
        )
    }

    LaunchedEffect(logs.size, autoScroll, groupedByStep, sections.size) {
        if (!autoScroll) return@LaunchedEffect
        if (groupedByStep && sections.isNotEmpty()) {
            stepsListState.animateScrollToItem(sections.size - 1)
        } else if (!groupedByStep && logs.isNotEmpty()) {
            rawListState.animateScrollToItem(logs.size - 1)
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF0D1117),
        border = BorderStroke(1.dp, Color(0xFF30363D)),
        modifier = modifier.testTag("apk_build_log_panel")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF161B22))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Terminal,
                        contentDescription = null,
                        tint = Color(0xFF58A6FF),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (groupedByStep && sections.isNotEmpty()) {
                            "Tasks (${sections.size}) • ${logs.size} lines"
                        } else {
                            "Gradle Output (${logs.size})"
                        },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFE6EDF3),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        onClick = { groupedByStep = !groupedByStep },
                        shape = RoundedCornerShape(6.dp),
                        color = if (groupedByStep) Color(0xFF1F6FEB).copy(alpha = 0.28f) else Color(0xFF21262D),
                        border = BorderStroke(1.dp, if (groupedByStep) Color(0xFF58A6FF) else Color(0xFF30363D)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("toggle_build_log_steps_button")
                    ) {
                        Text(
                            text = if (groupedByStep) "Steps" else "Raw",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = if (groupedByStep) Color(0xFF79C0FF) else Color(0xFF8B949E),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }

                    if (groupedByStep && sections.size > 1) {
                        val allExpanded = sections.all { sec ->
                            expandedOverrides[sec.id]
                                ?: (sec.status == GradleTaskStatus.RUNNING || sec.status == GradleTaskStatus.FAILED || sec.errorCount > 0)
                        }
                        Surface(
                            onClick = {
                                val target = !allExpanded
                                sections.forEach { expandedOverrides[it.id] = target }
                            },
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF21262D),
                            border = BorderStroke(1.dp, Color(0xFF30363D)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("toggle_all_build_steps_button")
                        ) {
                            Text(
                                text = if (allExpanded) "Collapse" else "Expand",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = Color(0xFF8B949E),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = { autoScroll = !autoScroll },
                        shape = RoundedCornerShape(6.dp),
                        color = if (autoScroll) Color(0xFF238636).copy(alpha = 0.25f) else Color(0xFF21262D),
                        border = BorderStroke(1.dp, if (autoScroll) Color(0xFF3FB950) else Color(0xFF30363D)),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = if (autoScroll) "Auto" else "Paused",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = if (autoScroll) Color(0xFF3FB950) else Color(0xFF8B949E),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }

                    IconButton(
                        onClick = onCopyLogs,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("copy_apk_build_logs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy build logs",
                            tint = Color(0xFF8B949E),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = Color(0xFF21262D))

            if (logs.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize().padding(12.dp)
                ) {
                    Text(
                        text = "Waiting for Gradle output...",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = Color(0xFF6E7681)
                    )
                }
            } else if (groupedByStep && sections.isNotEmpty()) {
                LazyColumn(
                    state = stepsListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag("apk_build_step_sections_list"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(sections, key = { it.id }) { section ->
                        val defaultExpanded = section.status == GradleTaskStatus.RUNNING ||
                            section.status == GradleTaskStatus.FAILED ||
                            section.errorCount > 0 ||
                            sections.size == 1
                        val isExpanded = expandedOverrides[section.id] ?: defaultExpanded
                        CollapsibleBuildTaskSectionCard(
                            section = section,
                            expanded = isExpanded,
                            onToggle = { expandedOverrides[section.id] = !isExpanded }
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = rawListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(logs, key = { it.id }) { line ->
                        val timeText = remember(line.timestamp) {
                            BUILD_TIME_FORMAT.format(Date(line.timestamp))
                        }
                        val lineColor = when (line.level) {
                            ConsoleLogLevel.ERROR -> Color(0xFFF87171)
                            ConsoleLogLevel.WARNING -> Color(0xFFFDE047)
                            ConsoleLogLevel.TIP -> Color(0xFF3FB950)
                            else -> if (line.text.trimStart().startsWith("> Task")) Color(0xFF79C0FF) else Color(0xFFE6EDF3)
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = timeText,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = Color(0xFF6E7681)
                            )
                            Text(
                                text = line.text,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = lineColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CollapsibleBuildTaskSectionCard(
    section: GradleTaskLogSection,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val statusColor by animateColorAsState(
        targetValue = when (section.status) {
            GradleTaskStatus.RUNNING -> Color(0xFF58A6FF)
            GradleTaskStatus.COMPLETED -> Color(0xFF3FB950)
            GradleTaskStatus.FROM_CACHE -> Color(0xFFA78BFA)
            GradleTaskStatus.UP_TO_DATE, GradleTaskStatus.SKIPPED -> Color(0xFF8B949E)
            GradleTaskStatus.FAILED -> Color(0xFFF87171)
        },
        animationSpec = tween(durationMillis = 220),
        label = "build_section_color_${section.stepNumber}"
    )

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFF161B22),
        border = BorderStroke(1.dp, statusColor.copy(alpha = if (section.status == GradleTaskStatus.RUNNING || section.status == GradleTaskStatus.FAILED) 0.5f else 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gradle_log_step_${section.stepNumber}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = statusColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "#${section.stepNumber}",
                        color = statusColor,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }

                if (section.status == GradleTaskStatus.RUNNING) {
                    CircularProgressIndicator(
                        strokeWidth = 1.8.dp,
                        color = statusColor,
                        modifier = Modifier.size(13.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = section.title,
                        color = Color(0xFFE6EDF3),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaParts = buildList {
                        add("${section.lines.size} line${if (section.lines.size == 1) "" else "s"}")
                        if (section.errorCount > 0) add("${section.errorCount} err")
                        if (section.warningCount > 0) add("${section.warningCount} warn")
                        section.durationMs?.takeIf { it >= 50L }?.let { ms ->
                            add(if (ms >= 1000L) String.format(Locale.US, "%.1fs", ms / 1000f) else "${ms}ms")
                        }
                    }.joinToString(" • ")
                    Text(
                        text = metaParts,
                        color = if (section.errorCount > 0) Color(0xFFF87171) else Color(0xFF8B949E),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = statusColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = section.status.label,
                        color = statusColor,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse ${section.title}" else "Expand ${section.title}",
                    tint = Color(0xFF8B949E),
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
                        .background(Color(0xFF0D1117))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    HorizontalDivider(color = Color(0xFF21262D), modifier = Modifier.padding(bottom = 3.dp))
                    section.lines.forEach { line ->
                        val timeText = remember(line.timestamp) {
                            BUILD_TIME_FORMAT.format(Date(line.timestamp))
                        }
                        val lineColor = when (line.category) {
                            GradleLogCategory.ERROR -> Color(0xFFF87171)
                            GradleLogCategory.WARNING -> Color(0xFFFDE047)
                            GradleLogCategory.TASK -> if (line.level == ConsoleLogLevel.TIP) Color(0xFF3FB950) else Color(0xFF79C0FF)
                            GradleLogCategory.DEPENDENCY -> Color(0xFFD2A8FF)
                            else -> if (line.level == ConsoleLogLevel.TIP) Color(0xFF3FB950) else Color(0xFFE6EDF3)
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = timeText,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.5.sp,
                                color = Color(0xFF6E7681)
                            )
                            Text(
                                text = line.message,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.5.sp,
                                lineHeight = 14.5.sp,
                                color = lineColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

private val APK_EXPORT_STEPS = listOf(
    ApkExportStage.VERIFYING,
    ApkExportStage.PREPARING,
    ApkExportStage.WRITING,
    ApkExportStage.FINALIZING
)

@Composable
fun ApkExportProgressCard(
    progress: ApkExportProgress,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "apk_export_progress_value"
    )
    val isComplete = progress.stage == ApkExportStage.COMPLETED && !progress.isError
    val accentColor by animateColorAsState(
        targetValue = when {
            progress.isError -> MaterialTheme.colorScheme.error
            isComplete -> Color(0xFF22C55E)
            else -> MaterialTheme.colorScheme.primary
        },
        animationSpec = tween(durationMillis = 280),
        label = "apk_export_accent_color"
    )
    val containerColor = when {
        progress.isError -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
        isComplete -> Color(0xFF14532D).copy(alpha = 0.22f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("apk_export_progress_card")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(22.dp)
                ) {
                    val exportIconState = when {
                        progress.isError -> 1
                        isComplete -> 2
                        else -> 0
                    }
                    AnimatedContent(
                        targetState = exportIconState,
                        transitionSpec = {
                            (fadeIn(tween(220)) + scaleIn(
                                initialScale = 0.65f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            )) togetherWith (fadeOut(tween(150)) + scaleOut(
                                targetScale = 0.75f,
                                animationSpec = tween(150)
                            ))
                        },
                        label = "apk_export_status_icon"
                    ) { iconState ->
                        when (iconState) {
                            1 -> Icon(
                                imageVector = Icons.Default.Error,
                                contentDescription = "Export failed",
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            2 -> Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Export complete",
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            else -> CircularProgressIndicator(
                                strokeWidth = 2.2.dp,
                                color = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = progress.fileName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = progress.destinationLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = when {
                        progress.isError -> "Failed"
                        isComplete -> "100%"
                        else -> "${(animatedProgress * 100).toInt()}%"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    modifier = Modifier.testTag("apk_export_percentage_label")
                )

                if (!progress.isActive && onDismiss != null) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dismiss_apk_export_progress_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss export status",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                color = accentColor,
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .testTag("apk_export_progress_bar")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = progress.statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (progress.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("apk_export_status_text")
                )
                if (progress.totalBytes > 0L) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${ProjectExportHelper.formatByteSizeLong(progress.bytesWritten)} / ${ProjectExportHelper.formatByteSizeLong(progress.totalBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("apk_export_bytes_counter")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                APK_EXPORT_STEPS.forEachIndexed { idx, step ->
                    val isDone = !progress.isError && progress.stage.stepIndex > step.stepIndex
                    val isCurrent = progress.stage.stepIndex == step.stepIndex
                    val isFailed = progress.isError && isCurrent
                    val stepColor by animateColorAsState(
                        targetValue = when {
                            isFailed -> MaterialTheme.colorScheme.error
                            isDone -> Color(0xFF22C55E)
                            isCurrent -> accentColor
                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        },
                        animationSpec = tween(durationMillis = 220),
                        label = "export_step_color_$idx"
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = stepColor.copy(alpha = if (isDone || isCurrent) 0.14f else 0.04f),
                        border = BorderStroke(1.dp, stepColor.copy(alpha = if (isCurrent) 0.65f else 0.28f)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("apk_export_step_${step.label.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isDone) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "${step.label} complete",
                                    tint = stepColor,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                            }
                            Text(
                                text = step.label,
                                fontSize = 10.sp,
                                fontWeight = if (isDone || isCurrent) FontWeight.Bold else FontWeight.Medium,
                                color = stepColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (idx < APK_EXPORT_STEPS.lastIndex) {
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .height(2.dp)
                                .background(
                                    if (!progress.isError && progress.stage.stepIndex > step.stepIndex) {
                                        Color(0xFF22C55E)
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                    }
                                )
                        )
                    }
                }
            }

            if (progress.sha256Short.isNotBlank()) {
                Text(
                    text = "Verified SHA-256: ${progress.sha256Short}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

data class ApkDownloadOutcome(
    val success: Boolean,
    val fileName: String,
    val message: String,
    val savedToDownloads: Boolean,
    val needsSaveAsPicker: Boolean = false,
    val savedPathDisplay: String = "",
    val sha256Short: String = "",
    val byteCount: Long = 0L,
    val savedUri: Uri? = null
)

object ProjectExportHelper {

    private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    private const val DOWNLOADS_SUBFOLDER = "AiApkBuild"

    fun sanitizeAppSlug(appName: String): String {
        val slug = appName
            .trim()
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
        return if (slug.isNotEmpty()) slug.take(32) else "apkgod-app"
    }

    fun buildApkFileName(
        appName: String,
        timestamp: String = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
    ): String {
        val slug = sanitizeAppSlug(appName)
        return "$slug-$timestamp.apk"
    }

    fun formatByteSize(byteCount: Int): String {
        return formatByteSizeLong(byteCount.toLong())
    }

    fun formatByteSizeLong(byteCount: Long): String {
        val safeBytes = byteCount.coerceAtLeast(0L)
        return if (safeBytes >= 1024L * 1024L) {
            String.format(Locale.US, "%.2f MB", safeBytes / (1024f * 1024f))
        } else {
            "${(safeBytes / 1024L).coerceAtLeast(1L)} KB"
        }
    }

    fun saveAndShareZip(
        context: Context,
        zipBytes: ByteArray,
        prefix: String = "apkgod-project",
        openShareSheet: Boolean = true
    ): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val fileName = "$prefix-$stamp.zip"
        val savedUri = saveBytesToDownloads(context, fileName, "application/zip", zipBytes)
        val savedDownloads = savedUri != null

        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val zipFile = File(exportDir, fileName)
            zipFile.writeBytes(zipBytes)

            if (openShareSheet) {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    zipFile
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/zip"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Ai ApkBuild Project Export")
                    clipData = ClipData.newUri(context.contentResolver, fileName, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, "Share $fileName").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(chooser)
            }

            if (savedDownloads) "Saved $fileName to Downloads/$DOWNLOADS_SUBFOLDER" else "Prepared $fileName"
        } catch (e: Exception) {
            Log.e("ProjectExportHelper", "ZIP export failed", e)
            if (savedDownloads) "Saved $fileName to Downloads/$DOWNLOADS_SUBFOLDER" else "Export failed: ${e.localizedMessage}"
        }
    }

    fun downloadZipToDownloads(
        context: Context,
        zipBytes: ByteArray,
        fileName: String
    ): ApkDownloadOutcome {
        if (zipBytes.isEmpty()) {
            return ApkDownloadOutcome(
                success = false,
                fileName = fileName,
                message = "Workspace archive is empty.",
                savedToDownloads = false
            )
        }
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            File(exportDir, fileName).writeBytes(zipBytes)
        }
        val savedUri = saveBytesToDownloads(
            context = context,
            fileName = fileName,
            mimeType = "application/zip",
            bytes = zipBytes
        )
        return if (savedUri != null) {
            val savedPath = "${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOADS_SUBFOLDER/$fileName"
            ApkDownloadOutcome(
                success = true,
                fileName = fileName,
                message = "Saved $fileName to $savedPath (${formatByteSizeLong(zipBytes.size.toLong())})",
                savedToDownloads = true,
                needsSaveAsPicker = false,
                savedPathDisplay = savedPath,
                byteCount = zipBytes.size.toLong(),
                savedUri = savedUri
            )
        } else {
            ApkDownloadOutcome(
                success = false,
                fileName = fileName,
                message = "Choose a folder on device storage for $fileName",
                savedToDownloads = false,
                needsSaveAsPicker = true,
                byteCount = zipBytes.size.toLong()
            )
        }
    }

    fun saveZipToUri(
        context: Context,
        uri: Uri,
        zipBytes: ByteArray,
        fileName: String
    ): ApkDownloadOutcome {
        return try {
            context.contentResolver.openOutputStream(uri, "w")?.use { out ->
                writeBytesChunked(zipBytes, out)
                out.flush()
            } ?: error("Unable to open destination file stream")
            val displayName = queryUriDisplayName(context, uri) ?: fileName
            ApkDownloadOutcome(
                success = true,
                fileName = displayName,
                message = "Saved $displayName (${formatByteSizeLong(zipBytes.size.toLong())})",
                savedToDownloads = false,
                needsSaveAsPicker = false,
                savedPathDisplay = displayName,
                byteCount = zipBytes.size.toLong(),
                savedUri = uri
            )
        } catch (e: Exception) {
            Log.e("ProjectExportHelper", "SAF ZIP save failed", e)
            ApkDownloadOutcome(
                success = false,
                fileName = fileName,
                message = "ZIP save failed: ${e.localizedMessage ?: "Write error"}",
                savedToDownloads = false,
                needsSaveAsPicker = false
            )
        }
    }

    fun shareZipArchive(
        context: Context,
        zipBytes: ByteArray,
        fileName: String,
        subject: String = "Ai ApkBuild Workspace Archive"
    ): String {
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val zipFile = File(exportDir, fileName)
            zipFile.writeBytes(zipBytes)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                zipFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TITLE, fileName)
                clipData = ClipData.newUri(context.contentResolver, fileName, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Share $fileName").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
            "Sharing $fileName"
        } catch (e: Exception) {
            Log.e("ProjectExportHelper", "ZIP share failed", e)
            "Share failed: ${e.localizedMessage ?: "Unable to share ZIP"}"
        }
    }

    fun calculateWriteProgressFraction(bytesWritten: Long, totalBytes: Long): Float {
        if (totalBytes <= 0L) return 0f
        return (bytesWritten.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    }

    fun calculateExportProgress(bytesWritten: Long, totalBytes: Long): Float {
        val fraction = calculateWriteProgressFraction(bytesWritten, totalBytes)
        return 0.28f + (0.60f * fraction)
    }

    fun writeBytesChunked(
        bytes: ByteArray,
        out: OutputStream,
        chunkSize: Int = 64 * 1024,
        onChunkWritten: (Long) -> Unit = {}
    ) {
        val safeChunk = chunkSize.coerceAtLeast(1024)
        var offset = 0
        while (offset < bytes.size) {
            val len = minOf(safeChunk, bytes.size - offset)
            out.write(bytes, offset, len)
            offset += len
            onChunkWritten(offset.toLong())
        }
    }

    fun copyStreamChunked(
        input: InputStream,
        out: OutputStream,
        chunkSize: Int = 64 * 1024,
        onChunkWritten: (Long) -> Unit = {}
    ): Long {
        val buffer = ByteArray(chunkSize.coerceAtLeast(1024))
        var copied = 0L
        while (true) {
            val n = input.read(buffer)
            if (n <= 0) break
            out.write(buffer, 0, n)
            copied += n
            onChunkWritten(copied)
        }
        return copied
    }

    fun downloadApk(
        context: Context,
        apkBytes: ByteArray,
        appName: String = "apkgod-app",
        onProgress: (ApkExportProgress) -> Unit = {}
    ): ApkDownloadOutcome {
        val fileName = buildApkFileName(appName)
        val destinationLabel = "Downloads/$DOWNLOADS_SUBFOLDER"
        val totalBytes = apkBytes.size.toLong()
        onProgress(
            ApkExportProgress(
                fileName = fileName,
                destinationLabel = destinationLabel,
                stage = ApkExportStage.VERIFYING,
                statusText = "Verifying APK archive & signature...",
                progress = 0.08f,
                bytesWritten = 0L,
                totalBytes = totalBytes
            )
        )
        val verification = ApkBuilder.verifyApkArchive(apkBytes)
        if (!verification.isValid) {
            val errMsg = "Cannot export: ${verification.errorMessage ?: "not a valid APK archive"}"
            onProgress(
                ApkExportProgress(
                    fileName = fileName,
                    destinationLabel = destinationLabel,
                    stage = ApkExportStage.FAILED,
                    statusText = errMsg,
                    progress = 1f,
                    bytesWritten = 0L,
                    totalBytes = totalBytes,
                    isError = true
                )
            )
            return ApkDownloadOutcome(
                success = false,
                fileName = fileName,
                message = errMsg,
                savedToDownloads = false,
                needsSaveAsPicker = false
            )
        }
        onProgress(
            ApkExportProgress(
                fileName = fileName,
                destinationLabel = destinationLabel,
                stage = ApkExportStage.VERIFYING,
                statusText = "Archive verified (${formatByteSizeLong(verification.sizeBytes)})",
                progress = 0.18f,
                bytesWritten = 0L,
                totalBytes = verification.sizeBytes,
                sha256Short = verification.sha256Short
            )
        )
        runCatching { writeApkToExportCache(context, fileName, apkBytes) }
        val savedUri = saveBytesToDownloads(
            context = context,
            fileName = fileName,
            mimeType = APK_MIME_TYPE,
            bytes = apkBytes,
            onProgress = { stage, status, prog, written ->
                onProgress(
                    ApkExportProgress(
                        fileName = fileName,
                        destinationLabel = destinationLabel,
                        stage = stage,
                        statusText = status,
                        progress = prog,
                        bytesWritten = written,
                        totalBytes = verification.sizeBytes,
                        sha256Short = verification.sha256Short
                    )
                )
            }
        )
        return if (savedUri != null) {
            val savedPath = "${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOADS_SUBFOLDER/$fileName"
            val doneMessage = "Exported to $savedPath (${formatByteSizeLong(verification.sizeBytes)} • SHA ${verification.sha256Short})"
            onProgress(
                ApkExportProgress(
                    fileName = fileName,
                    destinationLabel = savedPath,
                    stage = ApkExportStage.COMPLETED,
                    statusText = "Saved to device storage",
                    progress = 1f,
                    bytesWritten = verification.sizeBytes,
                    totalBytes = verification.sizeBytes,
                    sha256Short = verification.sha256Short
                )
            )
            ApkDownloadOutcome(
                success = true,
                fileName = fileName,
                message = doneMessage,
                savedToDownloads = true,
                needsSaveAsPicker = false,
                savedPathDisplay = savedPath,
                sha256Short = verification.sha256Short,
                byteCount = verification.sizeBytes,
                savedUri = savedUri
            )
        } else {
            ApkDownloadOutcome(
                success = false,
                fileName = fileName,
                message = "Choose a destination folder on device storage for $fileName",
                savedToDownloads = false,
                needsSaveAsPicker = true,
                sha256Short = verification.sha256Short,
                byteCount = verification.sizeBytes
            )
        }
    }

    fun exportApkFileToDownloads(
        context: Context,
        sourceFile: File,
        targetFileName: String,
        onProgress: (ApkExportProgress) -> Unit = {}
    ): ApkDownloadOutcome {
        val destinationLabel = "Downloads/$DOWNLOADS_SUBFOLDER"
        val fileLength = sourceFile.length().coerceAtLeast(0L)
        onProgress(
            ApkExportProgress(
                fileName = targetFileName,
                destinationLabel = destinationLabel,
                stage = ApkExportStage.VERIFYING,
                statusText = "Verifying APK archive & signature...",
                progress = 0.08f,
                bytesWritten = 0L,
                totalBytes = fileLength
            )
        )
        val verification = ApkBuilder.verifyApkFile(sourceFile)
        if (!verification.isValid) {
            val errMsg = "Cannot export: ${verification.errorMessage ?: "source file is not a valid APK"}"
            onProgress(
                ApkExportProgress(
                    fileName = targetFileName,
                    destinationLabel = destinationLabel,
                    stage = ApkExportStage.FAILED,
                    statusText = errMsg,
                    progress = 1f,
                    bytesWritten = 0L,
                    totalBytes = fileLength,
                    isError = true
                )
            )
            return ApkDownloadOutcome(
                success = false,
                fileName = targetFileName,
                message = errMsg,
                savedToDownloads = false,
                needsSaveAsPicker = false
            )
        }
        onProgress(
            ApkExportProgress(
                fileName = targetFileName,
                destinationLabel = destinationLabel,
                stage = ApkExportStage.VERIFYING,
                statusText = "Archive verified (${formatByteSizeLong(verification.sizeBytes)})",
                progress = 0.18f,
                bytesWritten = 0L,
                totalBytes = verification.sizeBytes,
                sha256Short = verification.sha256Short
            )
        )
        val savedUri = saveFileToDownloads(
            context = context,
            sourceFile = sourceFile,
            fileName = targetFileName,
            mimeType = APK_MIME_TYPE,
            onProgress = { stage, status, prog, written ->
                onProgress(
                    ApkExportProgress(
                        fileName = targetFileName,
                        destinationLabel = destinationLabel,
                        stage = stage,
                        statusText = status,
                        progress = prog,
                        bytesWritten = written,
                        totalBytes = verification.sizeBytes,
                        sha256Short = verification.sha256Short
                    )
                )
            }
        )
        return if (savedUri != null) {
            val savedPath = "${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOADS_SUBFOLDER/$targetFileName"
            val doneMessage = "Exported to $savedPath (${formatByteSizeLong(verification.sizeBytes)} • SHA ${verification.sha256Short})"
            onProgress(
                ApkExportProgress(
                    fileName = targetFileName,
                    destinationLabel = savedPath,
                    stage = ApkExportStage.COMPLETED,
                    statusText = "Saved to device storage",
                    progress = 1f,
                    bytesWritten = verification.sizeBytes,
                    totalBytes = verification.sizeBytes,
                    sha256Short = verification.sha256Short
                )
            )
            ApkDownloadOutcome(
                success = true,
                fileName = targetFileName,
                message = doneMessage,
                savedToDownloads = true,
                needsSaveAsPicker = false,
                savedPathDisplay = savedPath,
                sha256Short = verification.sha256Short,
                byteCount = verification.sizeBytes,
                savedUri = savedUri
            )
        } else {
            ApkDownloadOutcome(
                success = false,
                fileName = targetFileName,
                message = "Choose a destination folder on device storage for $targetFileName",
                savedToDownloads = false,
                needsSaveAsPicker = true,
                sha256Short = verification.sha256Short,
                byteCount = verification.sizeBytes
            )
        }
    }

    fun saveApkToUri(
        context: Context,
        uri: Uri,
        apkBytes: ByteArray,
        fileName: String,
        onProgress: (ApkExportProgress) -> Unit = {}
    ): ApkDownloadOutcome {
        val totalBytes = apkBytes.size.toLong()
        val destinationLabel = queryUriDisplayName(context, uri) ?: "Selected storage folder"
        onProgress(
            ApkExportProgress(
                fileName = fileName,
                destinationLabel = destinationLabel,
                stage = ApkExportStage.VERIFYING,
                statusText = "Verifying APK archive & signature...",
                progress = 0.08f,
                bytesWritten = 0L,
                totalBytes = totalBytes
            )
        )
        val verification = ApkBuilder.verifyApkArchive(apkBytes)
        if (!verification.isValid) {
            val errMsg = "Cannot export: ${verification.errorMessage ?: "not a valid APK archive"}"
            onProgress(
                ApkExportProgress(
                    fileName = fileName,
                    destinationLabel = destinationLabel,
                    stage = ApkExportStage.FAILED,
                    statusText = errMsg,
                    progress = 1f,
                    isError = true
                )
            )
            return ApkDownloadOutcome(
                success = false,
                fileName = fileName,
                message = errMsg,
                savedToDownloads = false,
                needsSaveAsPicker = false
            )
        }
        return try {
            onProgress(
                ApkExportProgress(
                    fileName = fileName,
                    destinationLabel = destinationLabel,
                    stage = ApkExportStage.PREPARING,
                    statusText = "Opening storage destination...",
                    progress = 0.24f,
                    bytesWritten = 0L,
                    totalBytes = verification.sizeBytes,
                    sha256Short = verification.sha256Short
                )
            )
            context.contentResolver.openOutputStream(uri, "w")?.use { out ->
                writeBytesChunked(apkBytes, out) { written ->
                    onProgress(
                        ApkExportProgress(
                            fileName = fileName,
                            destinationLabel = destinationLabel,
                            stage = ApkExportStage.WRITING,
                            statusText = "Writing APK bytes to storage...",
                            progress = calculateExportProgress(written, verification.sizeBytes),
                            bytesWritten = written,
                            totalBytes = verification.sizeBytes,
                            sha256Short = verification.sha256Short
                        )
                    )
                }
                out.flush()
            } ?: error("Unable to open destination file stream")

            onProgress(
                ApkExportProgress(
                    fileName = fileName,
                    destinationLabel = destinationLabel,
                    stage = ApkExportStage.FINALIZING,
                    statusText = "Confirming exported file integrity...",
                    progress = 0.94f,
                    bytesWritten = verification.sizeBytes,
                    totalBytes = verification.sizeBytes,
                    sha256Short = verification.sha256Short
                )
            )
            val writtenBytes = queryUriByteSize(context, uri)
            if (writtenBytes in 0L until apkBytes.size.toLong()) {
                error("Incomplete write to storage ($writtenBytes of ${apkBytes.size} bytes)")
            }
            val displayName = queryUriDisplayName(context, uri) ?: fileName
            onProgress(
                ApkExportProgress(
                    fileName = displayName,
                    destinationLabel = displayName,
                    stage = ApkExportStage.COMPLETED,
                    statusText = "Saved to selected device folder",
                    progress = 1f,
                    bytesWritten = verification.sizeBytes,
                    totalBytes = verification.sizeBytes,
                    sha256Short = verification.sha256Short
                )
            )
            ApkDownloadOutcome(
                success = true,
                fileName = displayName,
                message = "Exported $displayName to device storage (${formatByteSizeLong(verification.sizeBytes)} • SHA ${verification.sha256Short})",
                savedToDownloads = false,
                needsSaveAsPicker = false,
                savedPathDisplay = displayName,
                sha256Short = verification.sha256Short,
                byteCount = verification.sizeBytes,
                savedUri = uri
            )
        } catch (e: Exception) {
            Log.e("ProjectExportHelper", "SAF APK save failed", e)
            val errMsg = "Export failed: ${e.localizedMessage ?: "Write error"}"
            onProgress(
                ApkExportProgress(
                    fileName = fileName,
                    destinationLabel = destinationLabel,
                    stage = ApkExportStage.FAILED,
                    statusText = errMsg,
                    progress = 1f,
                    totalBytes = verification.sizeBytes,
                    sha256Short = verification.sha256Short,
                    isError = true
                )
            )
            ApkDownloadOutcome(
                success = false,
                fileName = fileName,
                message = errMsg,
                savedToDownloads = false,
                needsSaveAsPicker = false
            )
        }
    }

    fun saveApkFileToUri(
        context: Context,
        uri: Uri,
        sourceFile: File,
        fileName: String,
        onProgress: (ApkExportProgress) -> Unit = {}
    ): ApkDownloadOutcome {
        val totalLength = sourceFile.length().coerceAtLeast(0L)
        val destinationLabel = queryUriDisplayName(context, uri) ?: "Selected storage folder"
        onProgress(
            ApkExportProgress(
                fileName = fileName,
                destinationLabel = destinationLabel,
                stage = ApkExportStage.VERIFYING,
                statusText = "Verifying APK archive & signature...",
                progress = 0.08f,
                bytesWritten = 0L,
                totalBytes = totalLength
            )
        )
        val verification = ApkBuilder.verifyApkFile(sourceFile)
        if (!verification.isValid) {
            val errMsg = "Cannot export: ${verification.errorMessage ?: "source file is not a valid APK"}"
            onProgress(
                ApkExportProgress(
                    fileName = fileName,
                    destinationLabel = destinationLabel,
                    stage = ApkExportStage.FAILED,
                    statusText = errMsg,
                    progress = 1f,
                    isError = true
                )
            )
            return ApkDownloadOutcome(
                success = false,
                fileName = fileName,
                message = errMsg,
                savedToDownloads = false,
                needsSaveAsPicker = false
            )
        }
        return try {
            onProgress(
                ApkExportProgress(
                    fileName = fileName,
                    destinationLabel = destinationLabel,
                    stage = ApkExportStage.PREPARING,
                    statusText = "Opening storage destination...",
                    progress = 0.24f,
                    bytesWritten = 0L,
                    totalBytes = verification.sizeBytes,
                    sha256Short = verification.sha256Short
                )
            )
            var copied = 0L
            context.contentResolver.openOutputStream(uri, "w")?.use { out ->
                FileInputStream(sourceFile).buffered().use { input ->
                    copied = copyStreamChunked(input, out) { written ->
                        onProgress(
                            ApkExportProgress(
                                fileName = fileName,
                                destinationLabel = destinationLabel,
                                stage = ApkExportStage.WRITING,
                                statusText = "Writing APK bytes to storage...",
                                progress = calculateExportProgress(written, verification.sizeBytes),
                                bytesWritten = written,
                                totalBytes = verification.sizeBytes,
                                sha256Short = verification.sha256Short
                            )
                        )
                    }
                }
                out.flush()
            } ?: error("Unable to open destination file stream")

            onProgress(
                ApkExportProgress(
                    fileName = fileName,
                    destinationLabel = destinationLabel,
                    stage = ApkExportStage.FINALIZING,
                    statusText = "Confirming exported file integrity...",
                    progress = 0.94f,
                    bytesWritten = copied,
                    totalBytes = verification.sizeBytes,
                    sha256Short = verification.sha256Short
                )
            )
            if (copied < sourceFile.length()) {
                error("Incomplete APK export ($copied of ${sourceFile.length()} bytes)")
            }
            val displayName = queryUriDisplayName(context, uri) ?: fileName
            onProgress(
                ApkExportProgress(
                    fileName = displayName,
                    destinationLabel = displayName,
                    stage = ApkExportStage.COMPLETED,
                    statusText = "Saved to selected device folder",
                    progress = 1f,
                    bytesWritten = verification.sizeBytes,
                    totalBytes = verification.sizeBytes,
                    sha256Short = verification.sha256Short
                )
            )
            ApkDownloadOutcome(
                success = true,
                fileName = displayName,
                message = "Exported $displayName to device storage (${formatByteSizeLong(verification.sizeBytes)} • SHA ${verification.sha256Short})",
                savedToDownloads = false,
                needsSaveAsPicker = false,
                savedPathDisplay = displayName,
                sha256Short = verification.sha256Short,
                byteCount = verification.sizeBytes,
                savedUri = uri
            )
        } catch (e: Exception) {
            Log.e("ProjectExportHelper", "SAF APK file export failed", e)
            val errMsg = "Export failed: ${e.localizedMessage ?: "Write error"}"
            onProgress(
                ApkExportProgress(
                    fileName = fileName,
                    destinationLabel = destinationLabel,
                    stage = ApkExportStage.FAILED,
                    statusText = errMsg,
                    progress = 1f,
                    totalBytes = verification.sizeBytes,
                    sha256Short = verification.sha256Short,
                    isError = true
                )
            )
            ApkDownloadOutcome(
                success = false,
                fileName = fileName,
                message = errMsg,
                savedToDownloads = false,
                needsSaveAsPicker = false
            )
        }
    }

    fun getInstalledAppApkInfo(context: Context): Triple<File, String, ApkVerificationResult>? {
        val sourcePath = context.applicationInfo.sourceDir ?: return null
        val sourceFile = File(sourcePath)
        val verification = ApkBuilder.verifyApkFile(sourceFile)
        if (!verification.isValid) return null
        val versionName = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull()?.trim()?.takeIf { it.isNotBlank() } ?: "1.0"
        val cleanVersion = versionName.replace(Regex("[^a-zA-Z0-9._-]"), "")
        val exportName = "ai-apkbuild-v$cleanVersion.apk"
        return Triple(sourceFile, exportName, verification)
    }

    fun saveAndInstallApk(
        context: Context,
        apkBytes: ByteArray,
        appName: String = "apkgod-app"
    ): String {
        val verification = ApkBuilder.verifyApkArchive(apkBytes)
        if (!verification.isValid) {
            return "Cannot install: ${verification.errorMessage ?: "not a valid APK archive"}"
        }
        val fileName = buildApkFileName(appName)
        saveBytesToDownloads(
            context = context,
            fileName = fileName,
            mimeType = APK_MIME_TYPE,
            bytes = apkBytes
        )

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
                return "Saved $fileName. Enable 'Allow from this source' in Settings, then tap Install APK again."
            }
            val apkFile = writeApkToExportCache(context, fileName, apkBytes)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, APK_MIME_TYPE)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            "Launched installer for $fileName"
        } catch (e: Exception) {
            Log.e("ProjectExportHelper", "APK install launch failed", e)
            "Saved $fileName to Downloads (installer unavailable: ${e.localizedMessage})"
        }
    }

    fun shareApk(
        context: Context,
        apkBytes: ByteArray,
        appName: String = "apkgod-app"
    ): String {
        val fileName = buildApkFileName(appName)
        return try {
            val apkFile = writeApkToExportCache(context, fileName, apkBytes)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = APK_MIME_TYPE
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                putExtra(Intent.EXTRA_TITLE, fileName)
                clipData = ClipData.newUri(context.contentResolver, fileName, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Share $fileName").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
            "Sharing $fileName"
        } catch (e: Exception) {
            Log.e("ProjectExportHelper", "APK share failed", e)
            "Share failed: ${e.localizedMessage}"
        }
    }

    private fun writeApkToExportCache(
        context: Context,
        fileName: String,
        apkBytes: ByteArray
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val apkFile = File(exportDir, fileName)
        apkFile.writeBytes(apkBytes)
        return apkFile
    }

    private fun saveBytesToDownloads(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        onProgress: (stage: ApkExportStage, status: String, progress: Float, bytesWritten: Long) -> Unit = { _, _, _, _ -> }
    ): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            onProgress(
                ApkExportStage.PREPARING,
                "Creating entry in Downloads/$DOWNLOADS_SUBFOLDER...",
                0.24f,
                0L
            )
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOADS_SUBFOLDER")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            val total = bytes.size.toLong()
            val writeOk = runCatching {
                resolver.openOutputStream(itemUri)?.use { out ->
                    writeBytesChunked(bytes, out) { written ->
                        onProgress(
                            ApkExportStage.WRITING,
                            "Writing APK to Downloads...",
                            calculateExportProgress(written, total),
                            written
                        )
                    }
                    out.flush()
                } ?: error("Null output stream")
            }.isSuccess
            if (!writeOk) {
                runCatching { resolver.delete(itemUri, null, null) }
                return null
            }
            onProgress(
                ApkExportStage.FINALIZING,
                "Finalizing file & verifying written size...",
                0.94f,
                total
            )
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(itemUri, values, null, null)
            val writtenSize = queryUriByteSize(context, itemUri)
            if (writtenSize in 0L until bytes.size.toLong()) {
                runCatching { resolver.delete(itemUri, null, null) }
                return null
            }
            itemUri
        }.getOrNull()
    }

    private fun saveFileToDownloads(
        context: Context,
        sourceFile: File,
        fileName: String,
        mimeType: String,
        onProgress: (stage: ApkExportStage, status: String, progress: Float, bytesWritten: Long) -> Unit = { _, _, _, _ -> }
    ): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            onProgress(
                ApkExportStage.PREPARING,
                "Creating entry in Downloads/$DOWNLOADS_SUBFOLDER...",
                0.24f,
                0L
            )
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOADS_SUBFOLDER")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            val total = sourceFile.length().coerceAtLeast(1L)
            var copied = 0L
            val writeOk = runCatching {
                resolver.openOutputStream(itemUri)?.use { out ->
                    FileInputStream(sourceFile).buffered().use { input ->
                        copied = copyStreamChunked(input, out) { written ->
                            onProgress(
                                ApkExportStage.WRITING,
                                "Writing APK to Downloads...",
                                calculateExportProgress(written, total),
                                written
                            )
                        }
                    }
                    out.flush()
                } ?: error("Null output stream")
            }.isSuccess
            if (!writeOk || copied < sourceFile.length()) {
                runCatching { resolver.delete(itemUri, null, null) }
                return null
            }
            onProgress(
                ApkExportStage.FINALIZING,
                "Finalizing file & verifying written size...",
                0.94f,
                copied
            )
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(itemUri, values, null, null)
            itemUri
        }.getOrNull()
    }

    private fun queryUriByteSize(context: Context, uri: Uri): Long {
        return runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                pfd.statSize
            } ?: -1L
        }.getOrDefault(-1L)
    }

    private fun queryUriDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() } else null
                } else null
            }
        }.getOrNull()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelSelectorBottomSheet(
    provider: ProviderType,
    activeModel: String,
    isAutoMode: Boolean,
    detectedBestModel: String?,
    models: List<String>,
    isRefreshing: Boolean,
    errorMessage: String?,
    onSelectAuto: () -> Unit,
    onSelectManual: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val adaptiveSpec = LocalAdaptiveDisplaySpec.current
    val sortedModels = remember(models, provider) {
        ModelDiscoveryService.filterFreeModels(
            provider = provider,
            models = models + ModelDiscoveryService.defaultModelsFor(provider)
        ).sortedByDescending { ModelDiscoveryService.scoreModel(provider, it) }
    }
    val safeDetectedBest = detectedBestModel
        ?.takeIf { ModelDiscoveryService.isFreeModel(provider, it) }
        ?: sortedModels.firstOrNull()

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
                .padding(horizontal = adaptiveSpec.horizontalPadding)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${provider.displayName} Free Models",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Free tier only · Auto-switches on limit",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!safeDetectedBest.isNullOrBlank()) {
                        Text(
                            text = "Detected: $safeDetectedBest",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.testTag("sheet_detected_model_badge")
                        )
                    }
                }
                TextButton(
                    onClick = onRefresh,
                    enabled = !isRefreshing,
                    modifier = Modifier.testTag("sheet_refresh_models_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh models",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isRefreshing) "Fetching..." else "Refresh Models")
                }
            }

            Surface(
                onClick = onSelectAuto,
                shape = RoundedCornerShape(12.dp),
                color = if (isAutoMode) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                } else {
                    MaterialTheme.colorScheme.background.copy(alpha = 0.6f)
                },
                border = BorderStroke(
                    1.dp,
                    if (isAutoMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("model_selector_auto_option")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Auto-Select Best Model",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = safeDetectedBest ?: provider.defaultModel,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (isAutoMode) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Auto active",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = errorMessage,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onOpenSettings) {
                            Text("Settings", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            if (sortedModels.isEmpty() && !isRefreshing) {
                Text(
                    text = "No cached models yet. Tap Refresh Models above or configure your API key in Settings.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = adaptiveSpec.maxSheetListHeightDp.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(sortedModels, key = { it }) { modelId ->
                        val isSelected = modelId == activeModel && !isAutoMode
                        val isBest = modelId == safeDetectedBest
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected || (modelId == activeModel && isAutoMode)) {
                                MaterialTheme.colorScheme.background
                            } else {
                                MaterialTheme.colorScheme.background.copy(alpha = 0.5f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (modelId == activeModel) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectManual(modelId) }
                                .testTag("model_sheet_item_$modelId")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ModelDiscoveryService.formatModelDisplayName(modelId),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = modelId,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (isBest) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = "Best",
                                                color = MaterialTheme.colorScheme.primary,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (modelId == activeModel) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Selected model",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatSessionsBottomSheet(
    sessions: List<ChatSession>,
    currentSessionId: Long?,
    onSelectSession: (Long) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onNewChat: () -> Unit,
    onDismiss: () -> Unit
) {
    val adaptiveSpec = LocalAdaptiveDisplaySpec.current
    val dateFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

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
                .padding(horizontal = adaptiveSpec.horizontalPadding)
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Chat History",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = onNewChat,
                    modifier = Modifier.testTag("sheet_new_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AddComment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Chat", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (sessions.isEmpty()) {
                Text(
                    text = "No saved chats yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = adaptiveSpec.maxSheetListHeightDp.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sessions, key = { it.id }) { session ->
                        val isSelected = session.id == currentSessionId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.background
                            } else {
                                MaterialTheme.colorScheme.background.copy(alpha = 0.55f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectSession(session.id) }
                                .testTag("session_item_${session.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = session.title,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = dateFormatter.format(Date(session.createdAt)),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteSession(session.id) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("delete_session_${session.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete chat",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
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
