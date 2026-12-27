package com.example.apkgod.ui

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.RequiresApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.apkgod.data.ApkBuilder
import com.example.apkgod.data.DiagnosticSeverity
import com.example.apkgod.data.HtmlPreviewDocument
import com.example.apkgod.data.HtmlPreviewNode
import com.example.apkgod.data.HtmlPreviewParser
import com.example.apkgod.data.LivePreviewBundler
import com.example.apkgod.data.NativeAndroidPreviewParser
import com.example.apkgod.ui.theme.LocalAppAccentPalette
import com.example.apkgod.viewmodel.ConsoleLogLevel
import com.example.apkgod.viewmodel.MainViewModel
import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.delay

private class WebViewLoadTracker(
    var code: String? = null,
    var baseUrl: String? = null,
    var refreshKey: Int = -1,
    var isDestroyed: Boolean = false
)

@Composable
fun PreviewScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val runningOnEmulator = remember(context) { isLikelyEmulator(context) }
    var useWebViewEngine by rememberSaveable(runningOnEmulator) { mutableStateOf(!runningOnEmulator) }

    val projectFiles by viewModel.projectFiles.collectAsState()
    val liveCode by viewModel.previewHtml.collectAsState()
    val webViewUnavailable by viewModel.webViewRendererUnavailable.collectAsState()
    val selectedPreviewHtmlPath by viewModel.selectedPreviewHtmlPath.collectAsState()

    var refreshKey by remember { mutableIntStateOf(0) }
    var webViewEpoch by remember { mutableIntStateOf(0) }
    val loadTracker = remember(webViewEpoch) { WebViewLoadTracker() }
    var activeWebView by remember { mutableStateOf<WebView?>(null) }
    var isPageLoaded by remember { mutableStateOf(false) }

    val isNativeAndroid = remember(projectFiles) { ApkBuilder.isNativeAndroidProject(projectFiles) }
    val htmlEntryPaths = remember(projectFiles, isNativeAndroid) {
        if (isNativeAndroid) {
            emptyList()
        } else {
            projectFiles.keys
                .filter { it.endsWith(".html", ignoreCase = true) }
                .sortedWith(compareBy<String> { !it.equals("index.html", ignoreCase = true) }.thenBy { it.lowercase() })
        }
    }
    val activeHtmlPath = remember(htmlEntryPaths, selectedPreviewHtmlPath) {
        selectedPreviewHtmlPath?.takeIf { path -> htmlEntryPaths.any { it.equals(path, ignoreCase = true) } }
            ?: htmlEntryPaths.firstOrNull()
    }
    val nativeAndroidDoc = remember(projectFiles, isNativeAndroid) {
        if (isNativeAndroid) {
            runCatching { NativeAndroidPreviewParser.parse(projectFiles) }.getOrNull()
        } else {
            null
        }
    }
    val webViewProviderAvailable = remember {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || runCatching {
            WebView.getCurrentWebViewPackage() != null
        }.getOrDefault(false)
    }
    val useNativeCanvas = isNativeAndroid || !webViewProviderAvailable || webViewUnavailable || !useWebViewEngine

    val projectFilesRef = remember { AtomicReference(projectFiles) }
    SideEffect { projectFilesRef.set(projectFiles) }

    val previewBaseUrl = remember(activeHtmlPath) {
        val normalized = activeHtmlPath?.let { LivePreviewBundler.normalizePath(it) }
        val dir = normalized?.substringBeforeLast('/', missingDelimiterValue = "")
        if (dir.isNullOrBlank()) {
            LivePreviewBundler.PREVIEW_BASE_URL
        } else {
            "${LivePreviewBundler.PREVIEW_BASE_URL}$dir/"
        }
    }

    var debouncedHtml by remember { mutableStateOf(liveCode) }
    var lastAppliedRefreshKey by remember { mutableIntStateOf(refreshKey) }
    LaunchedEffect(liveCode, refreshKey) {
        val isManualRefresh = refreshKey != lastAppliedRefreshKey
        if (isManualRefresh || debouncedHtml.isBlank()) {
            lastAppliedRefreshKey = refreshKey
            debouncedHtml = liveCode
        } else {
            delay(180L)
            debouncedHtml = liveCode
        }
    }

    val parsedNativeDoc = remember(liveCode) {
        runCatching { HtmlPreviewParser.parse(liveCode) }.getOrElse {
            HtmlPreviewDocument(
                title = "HTML Preview",
                nodes = emptyList(),
                buttonCount = 0,
                inputCount = 0,
                totalTagCount = 0,
                missingAltCount = 0
            )
        }
    }

    val latestNavigateLocalHtml by rememberUpdatedState<(String) -> Unit> { localPath ->
        viewModel.setPreviewHtmlEntry(localPath)
        refreshKey++
    }

    LaunchedEffect(useNativeCanvas) {
        if (useNativeCanvas) {
            viewModel.markWebViewLoading(false)
        }
    }

    if (projectFiles.isEmpty()) {
        PreviewEmptyState(
            onStartBuilding = { viewModel.selectTab(MainViewModel.TAB_CHAT) },
            modifier = modifier.testTag("preview_empty_state")
        )
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("preview_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!isNativeAndroid && htmlEntryPaths.size >= 2) {
                var showHtmlPagesMenu by remember { mutableStateOf(false) }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start
                    ) {
                        Box {
                            AssistChip(
                                onClick = { showHtmlPagesMenu = true },
                                label = {
                                    Text(
                                        text = activeHtmlPath?.substringAfterLast('/') ?: "Page",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = "Switch HTML page",
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("preview_page_selector_chip")
                            )
                            DropdownMenu(
                                expanded = showHtmlPagesMenu,
                                onDismissRequest = { showHtmlPagesMenu = false }
                            ) {
                                htmlEntryPaths.forEach { path ->
                                    val isSelectedPage = path.equals(activeHtmlPath, ignoreCase = true)
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = path,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 12.sp,
                                                fontWeight = if (isSelectedPage) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            showHtmlPagesMenu = false
                                            viewModel.setPreviewHtmlEntry(path)
                                            refreshKey++
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (isNativeAndroid && nativeAndroidDoc != null) {
                    NativeAndroidComposePreview(
                        doc = nativeAndroidDoc,
                        refreshKey = refreshKey,
                        onLogEvent = { level, msg ->
                            viewModel.addConsoleLog(level, msg, "compose-preview", 1)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (useNativeCanvas) {
                    NativeHtmlPreview(
                        doc = parsedNativeDoc,
                        refreshKey = refreshKey,
                        allowWebViewRetry = webViewProviderAvailable && !(runningOnEmulator && webViewUnavailable),
                        onLogEvent = { level, msg ->
                            viewModel.addConsoleLog(level, msg, "preview", 1)
                        },
                        onEnableWebView = {
                            if (webViewProviderAvailable && !(runningOnEmulator && webViewUnavailable)) {
                                viewModel.retryWebViewRenderer()
                                useWebViewEngine = true
                                webViewEpoch++
                            }
                        }
                    )
                } else {
                    key(webViewEpoch) {
                        AndroidView<View>(
                            factory = { ctx ->
                                try {
                                    createConfiguredWebView(
                                        context = ctx,
                                        useSoftwareLayer = runningOnEmulator,
                                        projectFilesProvider = { projectFilesRef.get() },
                                        onNavigateLocalHtml = { localPath ->
                                            latestNavigateLocalHtml(localPath)
                                        },
                                        onConsoleLog = { level, message, sourceId, line ->
                                            viewModel.addConsoleLog(level, message, sourceId, line)
                                        },
                                        onPageStarted = {
                                            isPageLoaded = false
                                            viewModel.markWebViewLoading(true)
                                        },
                                        onPageFinished = {
                                            isPageLoaded = true
                                            viewModel.markWebViewLoading(false)
                                        },
                                        onWebError = { message, sourceUrl, severity, code ->
                                            viewModel.reportRuntimeDiagnostic(
                                                message = message,
                                                sourceId = sourceUrl,
                                                lineNumber = 1,
                                                severity = severity,
                                                code = code
                                            )
                                            viewModel.addConsoleLog(
                                                level = if (severity == DiagnosticSeverity.ERROR) ConsoleLogLevel.ERROR else ConsoleLogLevel.WARNING,
                                                message = message,
                                                sourceId = sourceUrl,
                                                lineNumber = 1
                                            )
                                        },
                                        onRendererGone = { deadView, didCrash ->
                                            Log.w("PreviewScreen", "WebView renderer process gone (didCrash=$didCrash)")
                                            loadTracker.isDestroyed = true
                                            disposeWebViewSafely(deadView, rendererAlreadyGone = true)
                                            Handler(Looper.getMainLooper()).post {
                                                isPageLoaded = false
                                                viewModel.markWebViewLoading(false)
                                                if (activeWebView === deadView) {
                                                    activeWebView = null
                                                }
                                                useWebViewEngine = false
                                                viewModel.markWebViewRendererUnavailable()
                                            }
                                        }
                                    )
                                } catch (t: Throwable) {
                                    Log.w("PreviewScreen", "WebView creation failed, falling back to Safe Native Canvas", t)
                                    loadTracker.isDestroyed = true
                                    Handler(Looper.getMainLooper()).post {
                                        isPageLoaded = false
                                        activeWebView = null
                                        viewModel.markWebViewLoading(false)
                                        useWebViewEngine = false
                                        viewModel.markWebViewRendererUnavailable()
                                    }
                                    View(ctx).apply {
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                        setBackgroundColor(android.graphics.Color.rgb(15, 23, 42))
                                    }
                                }
                            },
                            update = { view ->
                                val webView = view as? WebView ?: return@AndroidView
                                if (!loadTracker.isDestroyed) {
                                    if (activeWebView !== webView) {
                                        activeWebView = webView
                                    }
                                    if (loadTracker.code != debouncedHtml ||
                                        loadTracker.baseUrl != previewBaseUrl ||
                                        loadTracker.refreshKey != lastAppliedRefreshKey
                                    ) {
                                        isPageLoaded = false
                                        loadTracker.code = debouncedHtml
                                        loadTracker.baseUrl = previewBaseUrl
                                        loadTracker.refreshKey = lastAppliedRefreshKey
                                        webView.post {
                                            if (!loadTracker.isDestroyed) {
                                                runCatching {
                                                    webView.loadDataWithBaseURL(
                                                        previewBaseUrl,
                                                        debouncedHtml,
                                                        "text/html",
                                                        "UTF-8",
                                                        null
                                                    )
                                                }.onFailure { err ->
                                                    Log.w("PreviewScreen", "WebView loadDataWithBaseURL failed", err)
                                                    viewModel.markWebViewLoading(false)
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            onRelease = { view ->
                                isPageLoaded = false
                                val webView = view as? WebView ?: return@AndroidView
                                if (activeWebView === webView) {
                                    activeWebView = null
                                }
                                if (!loadTracker.isDestroyed) {
                                    loadTracker.isDestroyed = true
                                    disposeWebViewSafely(webView, rendererAlreadyGone = false)
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("preview_webview")
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                viewModel.refreshPreviewNow()
                if (webViewUnavailable && !runningOnEmulator && webViewProviderAvailable) {
                    viewModel.retryWebViewRenderer()
                    webViewEpoch++
                } else {
                    refreshKey++
                }
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("refresh_preview_fab")
        ) {
            Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh Preview")
        }
    }
}

internal fun isEmulatorBuild(
    brand: String = Build.BRAND.orEmpty(),
    device: String = Build.DEVICE.orEmpty(),
    fingerprint: String = Build.FINGERPRINT.orEmpty(),
    hardware: String = Build.HARDWARE.orEmpty(),
    model: String = Build.MODEL.orEmpty(),
    manufacturer: String = Build.MANUFACTURER.orEmpty(),
    product: String = Build.PRODUCT.orEmpty(),
    board: String = Build.BOARD.orEmpty(),
    bootloader: String = Build.BOOTLOADER.orEmpty(),
    host: String = Build.HOST.orEmpty(),
    supportedAbis: Array<String> = Build.SUPPORTED_ABIS ?: emptyArray(),
    isChromeOs: Boolean = false,
    qemuProp: String = "",
    bootQemuProp: String = "",
    virtualDeviceProp: String = "",
    characteristicsProp: String = "",
    eglProp: String = "",
    vulkanProp: String = "",
    bootHardwareProp: String = "",
    hasQemuDeviceNode: Boolean = false,
    grallocProp: String = "",
    hasEmulatorSensors: Boolean = false,
    isUserTestHarness: Boolean = false,
    socManufacturer: String = ""
): Boolean {
    val isX86Abi = !isChromeOs && supportedAbis.any { abi ->
        abi.equals("x86_64", ignoreCase = true) || abi.equals("x86", ignoreCase = true)
    }
    return isX86Abi ||
        hasQemuDeviceNode ||
        hasEmulatorSensors ||
        isUserTestHarness ||
        qemuProp == "1" ||
        bootQemuProp == "1" ||
        virtualDeviceProp == "1" ||
        characteristicsProp.contains("emulator", ignoreCase = true) ||
        eglProp.contains("emulation", ignoreCase = true) ||
        eglProp.contains("swiftshader", ignoreCase = true) ||
        eglProp.contains("llvmpipe", ignoreCase = true) ||
        eglProp.contains("lavapipe", ignoreCase = true) ||
        eglProp.contains("virgl", ignoreCase = true) ||
        eglProp.contains("mesa", ignoreCase = true) ||
        vulkanProp.contains("pastel", ignoreCase = true) ||
        vulkanProp.contains("swiftshader", ignoreCase = true) ||
        vulkanProp.contains("lavapipe", ignoreCase = true) ||
        vulkanProp.contains("llvmpipe", ignoreCase = true) ||
        vulkanProp.contains("virtio", ignoreCase = true) ||
        vulkanProp.contains("venus", ignoreCase = true) ||
        grallocProp.contains("minigbm", ignoreCase = true) ||
        grallocProp.contains("llvmpipe", ignoreCase = true) ||
        grallocProp.contains("lavapipe", ignoreCase = true) ||
        grallocProp.contains("virgl", ignoreCase = true) ||
        grallocProp.contains("mesa", ignoreCase = true) ||
        grallocProp.contains("swiftshader", ignoreCase = true) ||
        grallocProp.contains("goldfish", ignoreCase = true) ||
        grallocProp.contains("ranchu", ignoreCase = true) ||
        grallocProp.contains("cutf", ignoreCase = true) ||
        grallocProp.contains("crosvm", ignoreCase = true) ||
        bootHardwareProp.contains("ranchu", ignoreCase = true) ||
        bootHardwareProp.contains("goldfish", ignoreCase = true) ||
        bootHardwareProp.contains("cutf", ignoreCase = true) ||
        bootHardwareProp.contains("vsoc", ignoreCase = true) ||
        bootHardwareProp.contains("crosvm", ignoreCase = true) ||
        bootHardwareProp.contains("virtio", ignoreCase = true) ||
        bootHardwareProp.contains("emulator", ignoreCase = true) ||
        bootHardwareProp.contains("qemu", ignoreCase = true) ||
        socManufacturer.contains("qemu", ignoreCase = true) ||
        socManufacturer.contains("cuttlefish", ignoreCase = true) ||
        socManufacturer.contains("crosvm", ignoreCase = true) ||
        socManufacturer.contains("vbox", ignoreCase = true) ||
        socManufacturer.equals("unknown", ignoreCase = true) ||
        bootloader.equals("unknown", ignoreCase = true) ||
        bootloader.contains("ranchu", ignoreCase = true) ||
        bootloader.contains("cutf", ignoreCase = true) ||
        bootloader.contains("crosvm", ignoreCase = true) ||
        host.contains("qemu", ignoreCase = true) ||
        (brand.startsWith("generic", ignoreCase = true) && device.startsWith("generic", ignoreCase = true)) ||
        device.contains("emu64", ignoreCase = true) ||
        device.contains("vsoc", ignoreCase = true) ||
        device.contains("generic", ignoreCase = true) ||
        device.contains("crosvm", ignoreCase = true) ||
        device.contains("gce", ignoreCase = true) ||
        device.contains("sdk_phone", ignoreCase = true) ||
        device.contains("emulator", ignoreCase = true) ||
        device.contains("_atd", ignoreCase = true) ||
        device.startsWith("atd_", ignoreCase = true) ||
        device.contains("redroid", ignoreCase = true) ||
        fingerprint.startsWith("generic", ignoreCase = true) ||
        fingerprint.startsWith("unknown", ignoreCase = true) ||
        fingerprint.contains("emulator", ignoreCase = true) ||
        fingerprint.contains("sdk_gphone", ignoreCase = true) ||
        fingerprint.contains("sdk_phone", ignoreCase = true) ||
        fingerprint.contains("aosp_cf", ignoreCase = true) ||
        fingerprint.contains("aosp_arm64", ignoreCase = true) ||
        fingerprint.contains("aosp_x86", ignoreCase = true) ||
        fingerprint.contains("vsoc", ignoreCase = true) ||
        fingerprint.contains("redroid", ignoreCase = true) ||
        fingerprint.contains("_atd", ignoreCase = true) ||
        hardware.contains("goldfish", ignoreCase = true) ||
        hardware.contains("ranchu", ignoreCase = true) ||
        hardware.contains("cutf", ignoreCase = true) ||
        hardware.contains("vsoc", ignoreCase = true) ||
        hardware.contains("swiftshader", ignoreCase = true) ||
        hardware.contains("crosvm", ignoreCase = true) ||
        hardware.contains("virtio", ignoreCase = true) ||
        hardware.contains("qemu", ignoreCase = true) ||
        hardware.contains("gce", ignoreCase = true) ||
        hardware.contains("emulator", ignoreCase = true) ||
        hardware.contains("android_x86", ignoreCase = true) ||
        hardware.contains("vbox", ignoreCase = true) ||
        hardware.contains("redroid", ignoreCase = true) ||
        hardware.contains("minigbm", ignoreCase = true) ||
        board.contains("cutf", ignoreCase = true) ||
        board.contains("vsoc", ignoreCase = true) ||
        board.contains("goldfish", ignoreCase = true) ||
        board.contains("crosvm", ignoreCase = true) ||
        board.contains("emulator", ignoreCase = true) ||
        board.contains("virtio", ignoreCase = true) ||
        board.contains("redroid", ignoreCase = true) ||
        model.contains("google_sdk", ignoreCase = true) ||
        model.contains("Emulator", ignoreCase = true) ||
        model.contains("Android SDK built for", ignoreCase = true) ||
        model.contains("Cuttlefish", ignoreCase = true) ||
        model.contains("AOSP on", ignoreCase = true) ||
        model.contains("sdk_gphone", ignoreCase = true) ||
        model.contains("sdk_phone", ignoreCase = true) ||
        model.contains("redroid", ignoreCase = true) ||
        manufacturer.contains("Genymotion", ignoreCase = true) ||
        manufacturer.equals("unknown", ignoreCase = true) ||
        product.contains("sdk_gphone", ignoreCase = true) ||
        product.contains("sdk_phone", ignoreCase = true) ||
        product.contains("sdk_google", ignoreCase = true) ||
        product.contains("vbox86p", ignoreCase = true) ||
        product.contains("emulator", ignoreCase = true) ||
        product.contains("simulator", ignoreCase = true) ||
        product.contains("cuttlefish", ignoreCase = true) ||
        product.contains("_cf_", ignoreCase = true) ||
        product.startsWith("cf_", ignoreCase = true) ||
        product.startsWith("gce_", ignoreCase = true) ||
        product.startsWith("aosp_", ignoreCase = true) ||
        product.contains("_atd", ignoreCase = true) ||
        product.startsWith("atd_", ignoreCase = true) ||
        product.contains("redroid", ignoreCase = true)
}

@SuppressLint("PrivateApi")
private fun readSystemProperty(key: String): String {
    return runCatching {
        val sysProps = Class.forName("android.os.SystemProperties")
        val getMethod = sysProps.getMethod("get", String::class.java, String::class.java)
        (getMethod.invoke(null, key, "") as? String).orEmpty().trim()
    }.getOrDefault("")
}

private fun hasQemuOrVirtioDeviceNode(): Boolean {
    return runCatching {
        File("/dev/qemu_pipe").exists() ||
            File("/dev/goldfish_pipe").exists() ||
            File("/dev/socket/qemud").exists() ||
            File("/sys/qemu_trace").exists()
    }.getOrDefault(false)
}

private fun hasEmulatorSensorSignature(context: Context): Boolean {
    return runCatching {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return false
        sensorManager.getSensorList(Sensor.TYPE_ALL).any { sensor ->
            val combined = "${sensor.name} ${sensor.vendor}".lowercase()
            combined.contains("goldfish") ||
                combined.contains("ranchu") ||
                combined.contains("qemu") ||
                combined.contains("cuttlefish") ||
                combined.contains("crosvm")
        }
    }.getOrDefault(false)
}

private fun isLikelyEmulator(context: Context): Boolean {
    val isChromeOs = runCatching {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_PC) ||
            context.packageManager.hasSystemFeature("org.chromium.arc")
    }.getOrDefault(false)
    val isUserTestHarness = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        runCatching { ActivityManager.isRunningInUserTestHarness() }.getOrDefault(false)
    } else {
        false
    }
    val socManufacturer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Build.SOC_MANUFACTURER.orEmpty()
    } else {
        ""
    }
    val eglProp = readSystemProperty("ro.hardware.egl").ifBlank {
        readSystemProperty("ro.boot.hardware.egl")
    }
    val vulkanProp = readSystemProperty("ro.hardware.vulkan").ifBlank {
        readSystemProperty("ro.boot.hardware.vulkan")
    }
    val bootHardwareProp = readSystemProperty("ro.boot.hardware").ifBlank {
        readSystemProperty("ro.hardware")
    }
    return isEmulatorBuild(
        isChromeOs = isChromeOs,
        qemuProp = readSystemProperty("ro.kernel.qemu"),
        bootQemuProp = readSystemProperty("ro.boot.qemu"),
        virtualDeviceProp = readSystemProperty("ro.hardware.virtual_device"),
        characteristicsProp = readSystemProperty("ro.build.characteristics"),
        eglProp = eglProp,
        vulkanProp = vulkanProp,
        bootHardwareProp = bootHardwareProp,
        hasQemuDeviceNode = hasQemuOrVirtioDeviceNode(),
        grallocProp = readSystemProperty("ro.hardware.gralloc"),
        hasEmulatorSensors = hasEmulatorSensorSignature(context),
        isUserTestHarness = isUserTestHarness,
        socManufacturer = socManufacturer
    )
}

private fun disposeWebViewSafely(webView: WebView?, rendererAlreadyGone: Boolean = false) {
    if (webView == null) return
    runCatching {
        if (!rendererAlreadyGone) {
            webView.onPause()
            webView.stopLoading()
            webView.clearHistory()
        }
        webView.webChromeClient = null
        webView.webViewClient = WebViewClient()
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.removeAllViews()
        webView.destroy()
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createConfiguredWebView(
    context: Context,
    useSoftwareLayer: Boolean = false,
    projectFilesProvider: () -> Map<String, String>,
    onNavigateLocalHtml: (String) -> Unit,
    onConsoleLog: (ConsoleLogLevel, String, String, Int) -> Unit,
    onPageStarted: () -> Unit,
    onPageFinished: (WebView) -> Unit,
    onWebError: (String, String, DiagnosticSeverity, String) -> Unit,
    onRendererGone: (WebView?, Boolean) -> Unit
): WebView {
    return WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        setBackgroundColor(android.graphics.Color.rgb(15, 23, 42))
        if (useSoftwareLayer) {
            setLayerType(View.LAYER_TYPE_SOFTWARE, null)
        }
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        settings.setSupportZoom(false)
        settings.builtInZoomControls = false
        settings.displayZoomControls = false
        settings.cacheMode = WebSettings.LOAD_NO_CACHE
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { settings.safeBrowsingEnabled = false }
            runCatching { setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true) }
        }
        runCatching { onResume() }
        webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                if (consoleMessage != null) {
                    val level = when (consoleMessage.messageLevel()) {
                        ConsoleMessage.MessageLevel.ERROR -> ConsoleLogLevel.ERROR
                        ConsoleMessage.MessageLevel.WARNING -> ConsoleLogLevel.WARNING
                        ConsoleMessage.MessageLevel.DEBUG -> ConsoleLogLevel.DEBUG
                        ConsoleMessage.MessageLevel.TIP -> ConsoleLogLevel.TIP
                        else -> ConsoleLogLevel.LOG
                    }
                    onConsoleLog(
                        level,
                        consoleMessage.message().orEmpty(),
                        consoleMessage.sourceId().orEmpty(),
                        consoleMessage.lineNumber()
                    )
                }
                return true
            }
        }
        webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val url = request?.url?.toString().orEmpty()
                if (url.isBlank()) return super.shouldInterceptRequest(view, request)
                val resource = LivePreviewBundler.resolveLocalResource(url, projectFilesProvider())
                    ?: return super.shouldInterceptRequest(view, request)
                return WebResourceResponse(
                    resource.mimeType,
                    resource.encoding,
                    200,
                    "OK",
                    resource.headers,
                    ByteArrayInputStream(resource.bytes)
                )
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString().orEmpty()
                if (url.isBlank()) return false
                val targetHtml = LivePreviewBundler.extractLocalHtmlNavigationTarget(url, projectFilesProvider())
                if (targetHtml != null) {
                    view?.post { onNavigateLocalHtml(targetHtml) }
                    return true
                }
                return super.shouldOverrideUrlLoading(view, request)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                onPageStarted()
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (view != null) {
                    onPageFinished(view)
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                val url = request?.url?.toString().orEmpty()
                if (url.endsWith("favicon.ico", ignoreCase = true)) return
                val desc = error?.description?.toString().orEmpty().ifBlank { "Resource load failed" }
                val isMain = request?.isForMainFrame == true
                onWebError(
                    if (isMain) "Preview load failed: $desc" else "Failed resource '$url': $desc",
                    url.ifBlank { "index.html" },
                    if (isMain) DiagnosticSeverity.ERROR else DiagnosticSeverity.WARNING,
                    "WEBVIEW_RESOURCE_ERROR"
                )
            }

            override fun onReceivedHttpError(
                view: WebView?,
                request: WebResourceRequest?,
                errorResponse: WebResourceResponse?
            ) {
                super.onReceivedHttpError(view, request, errorResponse)
                val url = request?.url?.toString().orEmpty()
                if (url.endsWith("favicon.ico", ignoreCase = true)) return
                val status = errorResponse?.statusCode ?: return
                if (status >= 400) {
                    onWebError(
                        "HTTP $status loading '$url'",
                        url.ifBlank { "index.html" },
                        if (request?.isForMainFrame == true) DiagnosticSeverity.ERROR else DiagnosticSeverity.WARNING,
                        "WEBVIEW_HTTP_$status"
                    )
                }
            }

            @RequiresApi(Build.VERSION_CODES.O)
            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?
            ): Boolean {
                onRendererGone(view, detail?.didCrash() == true)
                return true
            }
        }
    }
}

@Composable
private fun NativeHtmlPreview(
    doc: HtmlPreviewDocument,
    refreshKey: Int,
    allowWebViewRetry: Boolean,
    onLogEvent: (ConsoleLogLevel, String) -> Unit,
    onEnableWebView: () -> Unit
) {
    var dynamicCounter by remember(doc, refreshKey) { mutableIntStateOf(0) }
    var lastActionFeedback by remember(doc, refreshKey) { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (allowWebViewRetry) {
            Row(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onEnableWebView,
                    modifier = Modifier.testTag("retry_webview_button")
                ) {
                    Text(
                        text = "Use WebView",
                        color = Color(0xFF38BDF8),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF1E293B),
            border = BorderStroke(1.dp, Color(0xFF334155)),
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .testTag("native_preview_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = doc.title,
                    color = Color(0xFF38BDF8),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace
                )

                doc.nodes.forEachIndexed { idx, node ->
                    when (node) {
                        is HtmlPreviewNode.Badge -> {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFF38BDF8).copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = node.text,
                                    color = Color(0xFF38BDF8),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        is HtmlPreviewNode.Heading -> {
                            val fontSize = when (node.level) {
                                1 -> 22.sp
                                2 -> 17.sp
                                else -> 15.sp
                            }
                            Text(
                                text = node.text,
                                color = Color(0xFFF8FAFC),
                                fontSize = fontSize,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        is HtmlPreviewNode.Paragraph -> {
                            Text(
                                text = node.text,
                                color = if (node.isMuted) Color(0xFF94A3B8) else Color(0xFFE2E8F0),
                                fontSize = if (node.isMuted) 13.sp else 14.sp,
                                lineHeight = 20.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        is HtmlPreviewNode.MetricValue -> {
                            val baseInt = node.text.toIntOrNull()
                            val displayValue = if (baseInt != null && (node.id == "count" || idx <= 4)) {
                                (baseInt + dynamicCounter).toString()
                            } else {
                                node.text
                            }
                            Text(
                                text = displayValue,
                                color = if (node.id == "count") Color(0xFFF43F5E) else Color(0xFF38BDF8),
                                fontSize = if (node.id == "count") 40.sp else 24.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        is HtmlPreviewNode.ButtonItem -> {
                            if (node.isPrimary) {
                                Button(
                                    onClick = {
                                        if (node.onClickExpr.contains("increment", ignoreCase = true) ||
                                            node.label.contains("click", ignoreCase = true)
                                        ) {
                                            dynamicCounter++
                                        }
                                        lastActionFeedback = "Triggered: ${node.label}"
                                        onLogEvent(ConsoleLogLevel.LOG, "[NativePreview] Button '${node.label}' clicked")
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF6366F1),
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text(node.label, fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        lastActionFeedback = "Triggered: ${node.label}"
                                        onLogEvent(ConsoleLogLevel.LOG, "[NativePreview] Button '${node.label}' clicked")
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, Color(0xFF475569)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text(node.label, color = Color(0xFFE2E8F0), fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        is HtmlPreviewNode.SwitchItem -> {
                            var checked by remember(node.id, refreshKey) { mutableStateOf(node.initialChecked) }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = node.id.ifEmpty { "Toggle control" },
                                    color = Color(0xFFE2E8F0),
                                    fontSize = 13.sp
                                )
                                Switch(
                                    checked = checked,
                                    onCheckedChange = { next ->
                                        checked = next
                                        lastActionFeedback = "${node.id.ifEmpty { "Switch" }}: ${if (next) "ON" else "OFF"}"
                                        onLogEvent(ConsoleLogLevel.LOG, "[NativePreview] Switch ${node.id}=$next")
                                    }
                                )
                            }
                        }

                        is HtmlPreviewNode.SliderItem -> {
                            val safeMin = node.min.takeIf { it.isFinite() } ?: 0f
                            val safeMax = (node.max.takeIf { it.isFinite() } ?: 100f).coerceAtLeast(safeMin + 1f)
                            val safeInitial = (node.initialValue.takeIf { it.isFinite() } ?: ((safeMin + safeMax) / 2f))
                                .coerceIn(safeMin, safeMax)
                            var sliderVal by remember(node.id, safeMin, safeMax, safeInitial, refreshKey) {
                                mutableFloatStateOf(safeInitial)
                            }
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = node.id.ifEmpty { "Range" },
                                        color = Color(0xFF94A3B8),
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = "${sliderVal.toInt()}",
                                        color = Color(0xFF38BDF8),
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                                Slider(
                                    value = sliderVal.coerceIn(safeMin, safeMax),
                                    onValueChange = { next ->
                                        if (next.isFinite()) {
                                            val clamped = next.coerceIn(safeMin, safeMax)
                                            sliderVal = clamped
                                            lastActionFeedback = "Slider: ${clamped.toInt()}"
                                        }
                                    },
                                    valueRange = safeMin..safeMax
                                )
                            }
                        }

                        is HtmlPreviewNode.TextFieldItem -> {
                            var value by remember(node.id, idx, refreshKey) { mutableStateOf("") }
                            OutlinedTextField(
                                value = value,
                                onValueChange = { value = it },
                                placeholder = {
                                    Text(node.placeholder, color = Color(0xFF64748B), fontSize = 13.sp)
                                },
                                visualTransformation = if (node.isPassword) {
                                    PasswordVisualTransformation()
                                } else {
                                    VisualTransformation.None
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFF38BDF8),
                                    unfocusedBorderColor = Color(0xFF475569),
                                    focusedTextColor = Color(0xFFF8FAFC),
                                    unfocusedTextColor = Color(0xFFF8FAFC),
                                    focusedContainerColor = Color(0xFF0F172A),
                                    unfocusedContainerColor = Color(0xFF0F172A)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                lastActionFeedback?.let { feedback ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF10B981).copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = feedback,
                            color = Color(0xFF6EE7B7),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewEmptyState(
    onStartBuilding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val accentPalette = LocalAppAccentPalette.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.PhoneAndroid,
                        contentDescription = null,
                        tint = accentPalette.primary,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            Text(
                text = "No live preview yet",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Generate or select a project in Chat to render its live UI here.",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Surface(
                onClick = onStartBuilding,
                shape = RoundedCornerShape(14.dp),
                color = Color.Transparent,
                shadowElevation = if (isLight) 4.dp else 0.dp,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("empty_go_to_chat_button")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(accentPalette.primary, accentPalette.gradientEnd)
                            )
                        )
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.RocketLaunch,
                            contentDescription = null,
                            tint = accentPalette.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Open Chat",
                            color = accentPalette.onPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
