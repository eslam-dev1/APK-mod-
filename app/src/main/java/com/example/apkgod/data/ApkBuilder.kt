package com.example.apkgod.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ApkVerificationResult(
    val isValid: Boolean,
    val sizeBytes: Long,
    val sha256Short: String,
    val entryCount: Int,
    val hasManifest: Boolean,
    val hasDex: Boolean,
    val hasResources: Boolean,
    val isSigned: Boolean,
    val errorMessage: String? = null
)

data class BuildServerHealthResult(
    val reachable: Boolean,
    val healthUrl: String,
    val isTermux: Boolean = false,
    val architecture: String = "",
    val gradleReady: Boolean = false,
    val aapt2Path: String = "",
    val androidSdkRoot: String = "",
    val javaVersion: String = "",
    val releaseSigningReady: Boolean = false,
    val message: String = ""
)

object ApkBuilder {

    const val TERMUX_DEFAULT_BUILD_URL = "http://127.0.0.1:8080/build"
    const val EMULATOR_DEFAULT_BUILD_URL = "http://10.0.2.2:8080/build"

    private val buildClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(300, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .build()
    }

    private val healthClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .writeTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    fun normalizeBuildServerHealthUrl(serverUrl: String): String {
        val trimmed = serverUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) return ""
        return when {
            trimmed.endsWith("/health", ignoreCase = true) -> trimmed
            trimmed.endsWith("/build", ignoreCase = true) ->
                trimmed.dropLast("/build".length) + "/health"
            else -> "$trimmed/health"
        }
    }

    suspend fun checkBuildServerHealth(serverUrl: String): BuildServerHealthResult = withContext(Dispatchers.IO) {
        val trimmed = serverUrl.trim()
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            return@withContext BuildServerHealthResult(
                reachable = false,
                healthUrl = trimmed,
                message = "Enter a valid http:// or https:// build server URL first."
            )
        }
        val healthUrl = normalizeBuildServerHealthUrl(trimmed)
        runCatching {
            val request = Request.Builder()
                .url(healthUrl)
                .get()
                .build()
            executeCancellableCall(healthClient.newCall(request)) { response, _ ->
                if (!response.isSuccessful) {
                    return@executeCancellableCall BuildServerHealthResult(
                        reachable = false,
                        healthUrl = healthUrl,
                        message = "Server responded HTTP ${response.code} at $healthUrl"
                    )
                }
                val rawBody = response.body?.string().orEmpty()
                val json = runCatching {
                    AppJson.parseToJsonElement(rawBody) as? kotlinx.serialization.json.JsonObject
                }.getOrNull()
                val isOk = json?.optCleanString("ok")?.equals("true", ignoreCase = true) ?: true
                val isTermux = json?.optCleanString("termux")?.equals("true", ignoreCase = true) ?: false
                val arch = json?.optCleanString("arch").orEmpty()
                val gradleCmd = json?.optCleanString("gradle").orEmpty()
                val gradleReady = gradleCmd.isNotBlank() || isOk
                val aapt2Path = json?.optCleanString("aapt2").orEmpty()
                val sdkRoot = json?.optCleanString("android_sdk_root").orEmpty()
                val javaVer = json?.optCleanString("java").orEmpty()
                val releaseSigningReady = json?.optCleanString("release_signing_ready")
                    ?.equals("true", ignoreCase = true) ?: false

                val statusMsg = buildString {
                    append(if (isTermux) "Termux local server ready" else "Build server connected")
                    if (arch.isNotBlank()) append(" ($arch)")
                    if (isTermux && aapt2Path.isBlank()) {
                        append(" — Warning: ARM64 aapt2 not found (run: pkg install aapt2)")
                    } else if (aapt2Path.isNotBlank()) {
                        append(" · aapt2 OK")
                    }
                    if (sdkRoot.isBlank()) {
                        append(" · Set ANDROID_SDK_ROOT")
                    }
                    if (releaseSigningReady) {
                        append(" · Release signing ready")
                    }
                }
                BuildServerHealthResult(
                    reachable = isOk,
                    healthUrl = healthUrl,
                    isTermux = isTermux,
                    architecture = arch,
                    gradleReady = gradleReady,
                    aapt2Path = aapt2Path,
                    androidSdkRoot = sdkRoot,
                    javaVersion = javaVer,
                    releaseSigningReady = releaseSigningReady,
                    message = statusMsg
                )
            }
        }.getOrElse { err ->
            BuildServerHealthResult(
                reachable = false,
                healthUrl = healthUrl,
                message = "Cannot reach $healthUrl: ${err.localizedMessage ?: "connection refused"}"
            )
        }
    }

    fun isNativeAndroidProject(projectFiles: Map<String, String>): Boolean {
        val hasWebEntry = projectFiles.keys.any { raw ->
            val clean = raw.trimStart('/')
            !clean.contains("/assets/", ignoreCase = true) && (
                clean.equals("index.html", ignoreCase = true) ||
                    clean.endsWith("/index.html", ignoreCase = true)
                )
        }
        val hasAndroidSources = projectFiles.keys.any {
            it.endsWith(".kt", ignoreCase = true) ||
                it.endsWith(".java", ignoreCase = true) ||
                it.endsWith("AndroidManifest.xml", ignoreCase = true) ||
                it.endsWith("build.gradle.kts", ignoreCase = true) ||
                it.endsWith("build.gradle", ignoreCase = true)
        }
        return hasAndroidSources && !hasWebEntry
    }

    fun sanitizePackageId(raw: String, nativeProject: Boolean): String {
        val fallback = if (nativeProject) "com.apkgod.nativeapp" else "com.apkgod.webapp"
        val cleaned = raw.trim().lowercase()
            .replace(Regex("[^a-z0-9_.]"), "")
            .split('.')
            .filter { it.isNotBlank() }
            .map { seg ->
                val safeSeg = seg.trimStart { it.isDigit() || it == '_' }
                if (safeSeg.isEmpty()) "app" else safeSeg
            }
            .joinToString(".")
        return if (cleaned.contains('.')) cleaned else fallback
    }

    fun buildAndroidProjectZip(
        projectFiles: Map<String, String>,
        appTitle: String = "Ai ApkBuild App",
        applicationId: String = "",
        versionCode: Int = 1,
        versionName: String = "1.0",
        iconTemplateId: String? = null,
        iconBgHex: String? = null,
        signingConfig: SigningProguardConfig? = null
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        val nativeProject = isNativeAndroidProject(projectFiles)
        val safeTitle = appTitle.trim().ifBlank { "Ai ApkBuild App" }
        val safePackageId = sanitizePackageId(applicationId, nativeProject)
        val safeVersionCode = versionCode.coerceAtLeast(1)
        val safeVersionName = versionName.trim().ifBlank { "1.0" }.replace("\"", "")

        ZipOutputStream(baos).use { zip ->
            val addedPaths = mutableSetOf<String>()
            fun addBinaryEntry(path: String, bytes: ByteArray) {
                val normalized = path.trimStart('/')
                if (normalized.isNotBlank() && addedPaths.add(normalized)) {
                    zip.putNextEntry(ZipEntry(normalized))
                    zip.write(bytes)
                    zip.closeEntry()
                }
            }
            fun addEntry(path: String, content: String) {
                val binaryBytes = StudioAssetExporter.decodeDataUriIfImage(path, content)
                if (binaryBytes != null) {
                    addBinaryEntry(path, binaryBytes)
                } else {
                    addBinaryEntry(path, content.toByteArray(Charsets.UTF_8))
                }
            }

            if (nativeProject) {
                val usesRoom = RoomSchemaGenerator.detectRoomUsage(projectFiles)
                val exportFiles = if (usesRoom) {
                    RoomSchemaGenerator.ensureRoomGradleSupport(
                        projectFiles,
                        fallbackPackage = detectMainActivityPackage(projectFiles)
                    )
                } else {
                    projectFiles
                }
                val detectedPackage = detectMainActivityPackage(exportFiles)
                exportFiles.forEach { (rawPath, content) ->
                    val cleanPath = rawPath.trimStart('/')
                    if (cleanPath.isNotBlank()) {
                        val effectiveContent = if (
                            cleanPath.endsWith("strings.xml", ignoreCase = true) &&
                            safeTitle != "Ai ApkBuild App"
                        ) {
                            val escapedTitle = safeTitle
                                .replace("&", "&amp;")
                                .replace("<", "&lt;")
                                .replace(">", "&gt;")
                            content.replace(
                                Regex("""(<string\s+name="app_name"[^>]*>)\s*Ai ApkBuild App\s*(</string>)""")
                            ) { m -> "${m.groupValues[1]}$escapedTitle${m.groupValues[2]}" }
                        } else {
                            content
                        }
                        addEntry(cleanPath, effectiveContent)
                    }
                }
                if (!addedPaths.contains("settings.gradle.kts") && !addedPaths.contains("settings.gradle")) {
                    addEntry("settings.gradle.kts", generateSettingsGradle(safeTitle))
                }
                if (!addedPaths.contains("build.gradle.kts") && !addedPaths.contains("build.gradle")) {
                    addEntry("build.gradle.kts", generateRootComposeBuildGradle(includeRoomKsp = usesRoom))
                }
                if (!addedPaths.contains("gradle.properties")) {
                    addEntry("gradle.properties", generateGradleProperties())
                }
                if (!addedPaths.contains("app/build.gradle.kts") && !addedPaths.contains("app/build.gradle")) {
                    addEntry(
                        "app/build.gradle.kts",
                        generateNativeComposeAppBuildGradle(
                            applicationId = safePackageId,
                            namespacePackage = detectedPackage,
                            versionCode = safeVersionCode,
                            versionName = safeVersionName,
                            signingConfig = signingConfig,
                            includeRoomKsp = usesRoom
                        )
                    )
                }
                if (!addedPaths.contains("app/src/main/AndroidManifest.xml")) {
                    val hasIcon = !iconTemplateId.isNullOrBlank() ||
                        addedPaths.contains("app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml")
                    addEntry("app/src/main/AndroidManifest.xml", generateManifest(includeLauncherIcon = hasIcon))
                }
                if (!addedPaths.contains("app/src/main/res/values/strings.xml")) {
                    addEntry("app/src/main/res/values/strings.xml", generateStringsXml(safeTitle))
                }
            } else {
                addEntry("settings.gradle.kts", generateSettingsGradle(safeTitle))
                addEntry("build.gradle.kts", generateRootBuildGradle())
                addEntry("gradle.properties", generateGradleProperties())
                addEntry(
                    "app/build.gradle.kts",
                    generateAppBuildGradle(
                        applicationId = safePackageId,
                        versionCode = safeVersionCode,
                        versionName = safeVersionName,
                        signingConfig = signingConfig
                    )
                )
                val willHaveCustomIcon = !iconTemplateId.isNullOrBlank() ||
                    projectFiles.keys.any { it.trimStart('/').equals("assets/app-icon.png", ignoreCase = true) }
                addEntry("app/src/main/AndroidManifest.xml", generateManifest(includeLauncherIcon = willHaveCustomIcon))
                addEntry("app/src/main/res/values/strings.xml", generateStringsXml(safeTitle))
                addEntry(
                    "app/src/main/java/com/apkgod/webapp/MainActivity.kt",
                    generateWebViewMainActivity()
                )

                projectFiles.forEach { (rawPath, content) ->
                    val cleanPath = rawPath.trimStart('/').ifBlank { "index.html" }
                    addEntry("app/src/main/assets/$cleanPath", content)
                }

                // Promote Studio-generated web icon & splash PNGs into Android launcher/splash resources
                val webIconEntry = projectFiles.entries.firstOrNull {
                    it.key.trimStart('/').equals("assets/app-icon.png", ignoreCase = true)
                }
                val webIconBytes = webIconEntry?.let { StudioAssetExporter.decodeDataUriIfImage(it.key, it.value) }
                if (webIconBytes != null) {
                    addBinaryEntry("app/src/main/res/drawable/ic_studio_icon.png", webIconBytes)
                    addEntry(
                        "app/src/main/res/drawable/ic_launcher_background.xml",
                        AppIconGeneratorEngine.generateBackgroundXml("#0F172A")
                    )
                    val adaptiveXml = """
                        <?xml version="1.0" encoding="utf-8"?>
                        <adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
                            <background android:drawable="@drawable/ic_launcher_background" />
                            <foreground android:drawable="@drawable/ic_studio_icon" />
                        </adaptive-icon>
                    """.trimIndent()
                    addEntry("app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml", adaptiveXml)
                    addEntry("app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml", adaptiveXml)
                }

                val webSplashEntry = projectFiles.entries.firstOrNull {
                    it.key.trimStart('/').equals("assets/splash-screen.png", ignoreCase = true)
                }
                val webSplashBytes = webSplashEntry?.let { StudioAssetExporter.decodeDataUriIfImage(it.key, it.value) }
                if (webSplashBytes != null) {
                    addBinaryEntry("app/src/main/res/drawable/studio_splash_art.png", webSplashBytes)
                    addEntry(
                        "app/src/main/res/drawable/launch_background.xml",
                        """
                        <?xml version="1.0" encoding="utf-8"?>
                        <layer-list xmlns:android="http://schemas.android.com/apk/res/android">
                            <item>
                                <color android:color="#0F172A" />
                            </item>
                            <item>
                                <bitmap
                                    android:gravity="center"
                                    android:src="@drawable/studio_splash_art" />
                            </item>
                        </layer-list>
                        """.trimIndent()
                    )
                }
            }

            // Optional adaptive vector launcher icon from Export Wizard (when no custom icon exists yet)
            if (!iconTemplateId.isNullOrBlank() &&
                !addedPaths.contains("app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml")
            ) {
                val safeBgHex = iconBgHex?.trim()?.takeIf { Regex("^#[0-9A-Fa-f]{6}$").matches(it) } ?: "#2563EB"
                addEntry(
                    "app/src/main/res/drawable/ic_launcher_foreground.xml",
                    AppIconGeneratorEngine.generateForegroundXml(iconTemplateId, "#FFFFFF")
                )
                addEntry(
                    "app/src/main/res/drawable/ic_launcher_background.xml",
                    AppIconGeneratorEngine.generateBackgroundXml(safeBgHex)
                )
                val mipmapXml = AppIconGeneratorEngine.generateMipmapLauncherXml()
                addEntry("app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml", mipmapXml)
                addEntry("app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml", mipmapXml)
            }

            // Bundle Gradle wrapper, version catalog, SDK config & ProGuard rules for standalone builds
            if (!addedPaths.contains("app/proguard-rules.pro")) {
                val rules = signingConfig?.let {
                    SigningConfigManager.generateEffectiveProguardRules(it, nativeProject)
                } ?: generateProguardRules(nativeProject)
                addEntry("app/proguard-rules.pro", rules)
            }
            if (!addedPaths.contains("gradle/libs.versions.toml")) {
                BundledToolchainManager.loadResourceBytes("libs.versions.toml")?.let {
                    addBinaryEntry("gradle/libs.versions.toml", it)
                }
            }
            if (!addedPaths.contains("sdk-config.json")) {
                BundledToolchainManager.loadResourceBytes("sdk-config.json")?.let {
                    addBinaryEntry("sdk-config.json", it)
                }
            }
            addGradleWrapperEntries { path, bytes -> addBinaryEntry(path, bytes) }

            if (!addedPaths.contains(".github/workflows/build-apk.yml")) {
                addEntry(".github/workflows/build-apk.yml", generateGitHubActionsWorkflow())
            }
            if (!addedPaths.contains("README.md")) {
                addEntry("README.md", generateBuildReadme(safeTitle, safePackageId, nativeProject))
            }
        }
        return baos.toByteArray()
    }

    private fun loadBundledGradleTemplate(resourceName: String): ByteArray? =
        BundledToolchainManager.loadResourceBytes(resourceName)

    private fun addGradleWrapperEntries(addBinaryEntry: (String, ByteArray) -> Unit) {
        val wrapperFiles = listOf(
            "gradlew" to "gradlew",
            "gradlew.bat" to "gradlew.bat",
            "gradle-wrapper.properties" to "gradle/wrapper/gradle-wrapper.properties",
            "gradle-wrapper.jar.bin" to "gradle/wrapper/gradle-wrapper.jar"
        )
        wrapperFiles.forEach { (sourceName, zipPath) ->
            val bytes = loadBundledGradleTemplate(sourceName)
            if (bytes != null && bytes.isNotEmpty()) {
                addBinaryEntry(zipPath, bytes)
            }
        }
    }

    suspend fun buildViaRemoteServer(
        serverUrl: String,
        projectZipBytes: ByteArray,
        buildType: String = "debug",
        onProgress: (phaseLabel: String, progress: Float) -> Unit = { _, _ -> },
        onLogLine: (line: String, isError: Boolean) -> Unit = { _, _ -> }
    ): ByteArray = withContext(Dispatchers.IO) {
        val trimmedUrl = serverUrl.trim()
        require(trimmedUrl.startsWith("http://") || trimmedUrl.startsWith("https://")) {
            "Invalid Build Server URL. Must start with http:// or https://"
        }
        val normalizedBuildType = if (buildType.equals("release", ignoreCase = true)) "release" else "debug"

        val multipartBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "project",
                "apkgod-android-project.zip",
                projectZipBytes.toRequestBody("application/zip".toMediaType())
            )
            .addFormDataPart("build_type", normalizedBuildType)
            .build()

        val request = Request.Builder()
            .url(trimmedUrl)
            .addHeader("Accept", "application/x-ndjson, application/vnd.android.package-archive")
            .addHeader("X-Stream-Gradle-Logs", "true")
            .post(multipartBody)
            .build()

        onProgress("Uploading project archive (${projectZipBytes.size / 1024} KB)...", 0.35f)
        onLogLine("> Connecting to build server: $trimmedUrl", false)

        val call = buildClient.newCall(request)
        executeCancellableCall(call) { response, _ ->
            if (!response.isSuccessful) {
                val errBody = response.body?.string().orEmpty().take(500)
                if (errBody.isNotBlank()) {
                    errBody.lines().forEach { line ->
                        if (line.isNotBlank()) onLogLine(line, true)
                    }
                }
                throw IOException("Build server error HTTP ${response.code}: ${errBody.ifBlank { response.message }}")
            }

            val contentType = response.header("Content-Type").orEmpty().lowercase()
            if (contentType.contains("ndjson") || contentType.contains("text/event-stream")) {
                onProgress("Running Gradle compilation on server...", 0.50f)
                val body = response.body ?: throw IOException("Empty streaming response from build server.")
                var compiledApk: ByteArray? = null
                var remoteError: String? = null
                var currentProgress = 0.50f

                body.charStream().buffered().use { reader ->
                    while (true) {
                        val rawLine = reader.readLine() ?: break
                        val cleanLine = rawLine.removePrefix("data:").trim()
                        if (cleanLine.isEmpty() || cleanLine == "[DONE]") continue

                        val jsonObj = runCatching {
                            AppJson.parseToJsonElement(cleanLine) as? kotlinx.serialization.json.JsonObject
                        }.getOrNull()

                        if (jsonObj == null) {
                            onLogLine(cleanLine, cleanLine.contains("error", ignoreCase = true))
                            continue
                        }

                        when (jsonObj.optCleanString("type").lowercase()) {
                            "log" -> {
                                val logText = jsonObj.optCleanString("line")
                                val level = jsonObj.optCleanString("level").lowercase()
                                val isErr = level == "error" ||
                                    logText.contains("FAILURE:", ignoreCase = true) ||
                                    logText.contains("e: ", ignoreCase = false)
                                if (logText.isNotEmpty()) {
                                    onLogLine(logText, isErr)
                                    val updated = estimateGradleTaskProgress(logText, currentProgress)
                                    if (updated != null && updated.second > currentProgress) {
                                        currentProgress = updated.second
                                        onProgress(updated.first, currentProgress)
                                    }
                                }
                            }
                            "status" -> {
                                val phaseLabel = jsonObj.optCleanString("phase").ifBlank { "Compiling..." }
                                val p = jsonObj.optCleanString("progress").toFloatOrNull()
                                if (p != null) {
                                    currentProgress = p.coerceIn(0.4f, 0.95f)
                                }
                                onProgress(phaseLabel, currentProgress)
                            }
                            "error" -> {
                                remoteError = jsonObj.optCleanString("message").ifBlank { "Gradle compilation failed." }
                                onLogLine("ERROR: $remoteError", true)
                            }
                            "apk" -> {
                                val b64 = jsonObj.optCleanString("base64")
                                if (b64.isNotBlank()) {
                                    onProgress("Receiving compiled APK...", 0.95f)
                                    compiledApk = decodeBase64(b64)
                                }
                            }
                        }
                    }
                }

                if (remoteError != null) {
                    throw IOException(remoteError)
                }
                val apkBytes = compiledApk ?: throw IOException("Stream ended without delivering an APK binary.")
                val verification = verifyApkArchive(apkBytes)
                if (!verification.isValid) {
                    throw IOException("Build server output is not a valid APK: ${verification.errorMessage ?: "invalid archive"}")
                }
                apkBytes
            } else {
                onProgress("Awaiting remote Gradle build output...", 0.65f)
                onLogLine("> Waiting for server Gradle build response...", false)
                val apkBytes = response.body?.bytes()
                    ?: throw IOException("Build server returned an empty APK payload.")
                val verification = verifyApkArchive(apkBytes)
                if (!verification.isValid) {
                    throw IOException("Build server output is not a valid APK: ${verification.errorMessage ?: "invalid archive"}")
                }
                onProgress("Verified compiled APK (${apkBytes.size / 1024} KB • ${verification.sha256Short})...", 0.94f)
                onLogLine("> Received verified APK (${apkBytes.size / 1024} KB, SHA-256 ${verification.sha256Short}, ${verification.entryCount} entries).", false)
                apkBytes
            }
        }
    }

    fun verifyApkArchive(apkBytes: ByteArray): ApkVerificationResult {
        if (apkBytes.size < 22) {
            return ApkVerificationResult(
                isValid = false,
                sizeBytes = apkBytes.size.toLong(),
                sha256Short = "",
                entryCount = 0,
                hasManifest = false,
                hasDex = false,
                hasResources = false,
                isSigned = false,
                errorMessage = "APK payload is empty or too small (${apkBytes.size} bytes)."
            )
        }
        return verifyApkStream(
            openStream = { ByteArrayInputStream(apkBytes) },
            knownLength = apkBytes.size.toLong()
        )
    }

    fun verifyApkFile(apkFile: File): ApkVerificationResult {
        if (!apkFile.exists() || !apkFile.isFile || apkFile.length() < 22L) {
            return ApkVerificationResult(
                isValid = false,
                sizeBytes = if (apkFile.exists()) apkFile.length() else 0L,
                sha256Short = "",
                entryCount = 0,
                hasManifest = false,
                hasDex = false,
                hasResources = false,
                isSigned = false,
                errorMessage = "APK file is missing or empty."
            )
        }
        return verifyApkStream(
            openStream = { FileInputStream(apkFile) },
            knownLength = apkFile.length()
        )
    }

    private fun verifyApkStream(
        openStream: () -> InputStream,
        knownLength: Long
    ): ApkVerificationResult {
        val header = ByteArray(4)
        openStream().use { input ->
            val read = input.read(header)
            if (read < 4 ||
                header[0] != 0x50.toByte() ||
                header[1] != 0x4B.toByte() ||
                header[2] != 0x03.toByte() ||
                header[3] != 0x04.toByte()
            ) {
                return ApkVerificationResult(
                    isValid = false,
                    sizeBytes = knownLength,
                    sha256Short = "",
                    entryCount = 0,
                    hasManifest = false,
                    hasDex = false,
                    hasResources = false,
                    isSigned = false,
                    errorMessage = "Invalid APK signature: not a ZIP/APK binary."
                )
            }
        }

        val sha256Digest = MessageDigest.getInstance("SHA-256")
        val sigMagic = "APK Sig Block 42".toByteArray(Charsets.US_ASCII)
        var hasV2SigBlock = false
        var totalBytesRead = 0L

        openStream().use { raw ->
            val buf = ByteArray(64 * 1024)
            var overlap = ByteArray(0)
            while (true) {
                val n = raw.read(buf)
                if (n <= 0) break
                totalBytesRead += n
                sha256Digest.update(buf, 0, n)
                if (!hasV2SigBlock) {
                    val combined = ByteArray(overlap.size + n)
                    System.arraycopy(overlap, 0, combined, 0, overlap.size)
                    System.arraycopy(buf, 0, combined, overlap.size, n)
                    if (containsBytes(combined, sigMagic)) {
                        hasV2SigBlock = true
                    }
                    val keep = minOf(sigMagic.size - 1, combined.size)
                    overlap = combined.copyOfRange(combined.size - keep, combined.size)
                }
            }
        }

        val shaHex = sha256Digest.digest().joinToString("") { "%02x".format(it) }.take(12)

        var entryCount = 0
        var hasManifest = false
        var hasDex = false
        var hasResources = false
        var hasV1Signature = false

        val zipError = runCatching {
            openStream().use { raw ->
                ZipInputStream(raw.buffered()).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        entryCount++
                        val name = entry.name
                        if (name == "AndroidManifest.xml") {
                            hasManifest = true
                        } else if (name.endsWith(".dex", ignoreCase = true) && !name.contains('/')) {
                            hasDex = true
                        } else if (name == "resources.arsc") {
                            hasResources = true
                        } else if (name.startsWith("META-INF/", ignoreCase = true) &&
                            (name.endsWith(".RSA", ignoreCase = true) ||
                                name.endsWith(".DSA", ignoreCase = true) ||
                                name.endsWith(".EC", ignoreCase = true) ||
                                name.endsWith(".SF", ignoreCase = true))
                        ) {
                            hasV1Signature = true
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
        }.exceptionOrNull()

        if (zipError != null) {
            return ApkVerificationResult(
                isValid = false,
                sizeBytes = totalBytesRead,
                sha256Short = shaHex,
                entryCount = entryCount,
                hasManifest = hasManifest,
                hasDex = hasDex,
                hasResources = hasResources,
                isSigned = hasV1Signature || hasV2SigBlock,
                errorMessage = "Corrupt APK archive: ${zipError.localizedMessage ?: "ZIP read error"}"
            )
        }

        val isSigned = hasV1Signature || hasV2SigBlock
        val isValid = entryCount > 0 && hasManifest && (hasDex || hasResources)
        val errMsg = when {
            entryCount == 0 -> "APK archive contains no entries."
            !hasManifest -> "Missing AndroidManifest.xml inside APK."
            !hasDex && !hasResources -> "Missing compiled DEX bytecode and resources.arsc."
            else -> null
        }

        return ApkVerificationResult(
            isValid = isValid,
            sizeBytes = totalBytesRead,
            sha256Short = shaHex,
            entryCount = entryCount,
            hasManifest = hasManifest,
            hasDex = hasDex,
            hasResources = hasResources,
            isSigned = isSigned,
            errorMessage = errMsg
        )
    }

    private fun containsBytes(haystack: ByteArray, needle: ByteArray): Boolean {
        if (needle.isEmpty() || haystack.size < needle.size) return false
        outer@ for (i in 0..(haystack.size - needle.size)) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return true
        }
        return false
    }

    internal fun estimateGradleTaskProgress(line: String, current: Float): Pair<String, Float>? {
        val lower = line.lowercase()
        return when {
            lower.contains("configuring") || lower.contains(":prebuild") ||
                lower.contains("processdebugresources") || lower.contains("mergedebugresources") ->
                "Compiling resources & Gradle graph..." to maxOf(current, 0.42f)
            lower.contains("compiledebugkotlin") || lower.contains("compiledebugjava") || lower.contains("kspdebug") ->
                "Compiling Kotlin & Compose sources..." to maxOf(current, 0.54f)
            lower.contains("dexbuilder") || lower.contains("mergeprojectdex") ||
                lower.contains("mergelibdex") || lower.contains("mergeextdex") || lower.contains("desugar") ->
                "Dexing bytecode into classes.dex..." to maxOf(current, 0.68f)
            lower.contains("packagedebug") || lower.contains("mergedebugnativelibs") ||
                lower.contains("compressdebugassets") || lower.contains("processdebugmainmanifest") ->
                "Packaging APK resources & assets..." to maxOf(current, 0.82f)
            lower.contains("validatesigning") || lower.contains("writedebugsigningconfig") || lower.contains("signing") ->
                "Signing debug APK..." to maxOf(current, 0.92f)
            lower.contains("build successful") ->
                "Signed APK build successful!" to 0.96f
            else -> null
        }
    }

    internal fun decodeBase64(input: String): ByteArray {
        val clean = input.trim().filter { !it.isWhitespace() }
        if (clean.isEmpty()) return ByteArray(0)
        val table = IntArray(256) { -1 }
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        for (i in chars.indices) table[chars[i].code] = i
        table['-'.code] = 62
        table['_'.code] = 63

        val out = ByteArrayOutputStream((clean.length * 3) / 4)
        var buffer = 0
        var bitsCollected = 0
        for (ch in clean) {
            if (ch == '=') break
            val code = if (ch.code < 256) table[ch.code] else -1
            if (code == -1) continue
            buffer = (buffer shl 6) or code
            bitsCollected += 6
            if (bitsCollected >= 8) {
                bitsCollected -= 8
                out.write((buffer shr bitsCollected) and 0xFF)
            }
        }
        return out.toByteArray()
    }

    private fun generateSettingsGradle(appTitle: String): String = """
        pluginManagement {
            repositories {
                google()
                mavenCentral()
                gradlePluginPortal()
            }
        }
        dependencyResolutionManagement {
            repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
            repositories {
                google()
                mavenCentral()
            }
        }
        rootProject.name = "${appTitle.replace("\"", "")}"
        include(":app")
    """.trimIndent()

    private fun generateRootBuildGradle(): String = """
        plugins {
            id("com.android.application") version "8.7.3" apply false
            id("org.jetbrains.kotlin.android") version "2.0.21" apply false
        }
    """.trimIndent()

    private fun generateRootComposeBuildGradle(includeRoomKsp: Boolean = false): String {
        val kspLine = if (includeRoomKsp) {
            "\n            id(\"com.google.devtools.ksp\") version \"${RoomSchemaGenerator.KSP_PLUGIN_VERSION}\" apply false"
        } else {
            ""
        }
        return """
        plugins {
            id("com.android.application") version "8.7.3" apply false
            id("org.jetbrains.kotlin.android") version "2.0.21" apply false
            id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false$kspLine
        }
    """.trimIndent()
    }

    private fun generateGradleProperties(): String = """
        org.gradle.jvmargs=-Xmx3072m -XX:MaxMetaspaceSize=768m -XX:+UseG1GC -XX:+UseStringDeduplication -Dfile.encoding=UTF-8
        org.gradle.parallel=true
        org.gradle.caching=true
        org.gradle.configuration-cache=true
        org.gradle.vfs.watch=true
        kotlin.incremental=true
        android.useAndroidX=true
        kotlin.code.style=official
        android.nonTransitiveRClass=true
    """.trimIndent()

    private fun generateAppBuildGradle(
        applicationId: String,
        versionCode: Int = 1,
        versionName: String = "1.0",
        signingConfig: SigningProguardConfig? = null
    ): String {
        val signingBlock = signingConfig?.takeIf { it.useCustomKeystore }?.let {
            "\n" + SigningConfigManager.generateGradleSigningConfigsBlock(it).prependIndent("            ") + "\n"
        }.orEmpty()
        val buildTypesBlock = if (signingConfig != null) {
            SigningConfigManager.generateGradleReleaseBuildTypeBlock(signingConfig).prependIndent("            ")
        } else {
            """
            buildTypes {
                release {
                    isMinifyEnabled = false
                    proguardFiles(
                        getDefaultProguardFile("proguard-android-optimize.txt"),
                        "proguard-rules.pro"
                    )
                }
            }
            """.trimIndent().prependIndent("            ")
        }
        return """
        plugins {
            id("com.android.application")
            id("org.jetbrains.kotlin.android")
        }

        android {
            namespace = "com.apkgod.webapp"
            compileSdk = 35

            defaultConfig {
                applicationId = "$applicationId"
                minSdk = 24
                targetSdk = 35
                versionCode = $versionCode
                versionName = "$versionName"
            }
$signingBlock
$buildTypesBlock
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
        }

        kotlin {
            compilerOptions {
                jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
            }
        }

        dependencies {
            implementation("androidx.core:core-ktx:1.15.0")
            implementation("androidx.appcompat:appcompat:1.7.0")
        }
    """.trimIndent()
    }

    internal fun detectMainActivityPackage(projectFiles: Map<String, String>): String {
        val mainActivityEntry = projectFiles.entries.firstOrNull { (path, content) ->
            (path.endsWith("MainActivity.kt", ignoreCase = true) ||
                path.endsWith("MainActivity.java", ignoreCase = true)) &&
                content.contains("MainActivity")
        } ?: projectFiles.entries.firstOrNull { (path, content) ->
            (path.endsWith(".kt", ignoreCase = true) || path.endsWith(".java", ignoreCase = true)) &&
                content.contains("class MainActivity")
        }
        val pkgMatch = mainActivityEntry?.value?.let {
            Regex("""^\s*package\s+([a-zA-Z0-9_.]+)""", RegexOption.MULTILINE).find(it)
        }
        return pkgMatch?.groupValues?.getOrNull(1)?.trim()?.ifBlank { null } ?: "com.apkgod.nativeapp"
    }

    private fun generateNativeComposeAppBuildGradle(
        applicationId: String,
        namespacePackage: String = "com.apkgod.nativeapp",
        versionCode: Int = 1,
        versionName: String = "1.0",
        signingConfig: SigningProguardConfig? = null,
        includeRoomKsp: Boolean = false
    ): String {
        val kspPluginLine = if (includeRoomKsp) {
            "\n            id(\"com.google.devtools.ksp\")"
        } else {
            ""
        }
        val roomDepsBlock = if (includeRoomKsp) {
            """
            implementation("androidx.room:room-runtime:${RoomSchemaGenerator.ROOM_VERSION}")
            implementation("androidx.room:room-ktx:${RoomSchemaGenerator.ROOM_VERSION}")
            ksp("androidx.room:room-compiler:${RoomSchemaGenerator.ROOM_VERSION}")
            """.trimIndent().prependIndent("            ") + "\n"
        } else {
            ""
        }
        val signingBlock = signingConfig?.takeIf { it.useCustomKeystore }?.let {
            "\n" + SigningConfigManager.generateGradleSigningConfigsBlock(it).prependIndent("            ") + "\n"
        }.orEmpty()
        val buildTypesBlock = if (signingConfig != null) {
            SigningConfigManager.generateGradleReleaseBuildTypeBlock(signingConfig).prependIndent("            ")
        } else {
            """
            buildTypes {
                release {
                    isMinifyEnabled = false
                    proguardFiles(
                        getDefaultProguardFile("proguard-android-optimize.txt"),
                        "proguard-rules.pro"
                    )
                }
            }
            """.trimIndent().prependIndent("            ")
        }
        return """
        plugins {
            id("com.android.application")
            id("org.jetbrains.kotlin.android")
            id("org.jetbrains.kotlin.plugin.compose")$kspPluginLine
        }

        android {
            namespace = "$namespacePackage"
            compileSdk = 35

            defaultConfig {
                applicationId = "$applicationId"
                minSdk = 24
                targetSdk = 35
                versionCode = $versionCode
                versionName = "$versionName"
            }
$signingBlock
$buildTypesBlock
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
            buildFeatures {
                compose = true
            }
        }

        kotlin {
            compilerOptions {
                jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
            }
        }

        dependencies {
            implementation(platform("androidx.compose:compose-bom:2024.10.00"))
            implementation("androidx.core:core-ktx:1.15.0")
            implementation("androidx.appcompat:appcompat:1.7.0")
            implementation("androidx.activity:activity-compose:1.9.3")
            implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
            implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
            implementation("androidx.compose.ui:ui")
            implementation("androidx.compose.material3:material3")
            implementation("androidx.compose.material:material-icons-extended")
$roomDepsBlock        }
    """.trimIndent()
    }

    private fun generateManifest(includeLauncherIcon: Boolean = false): String {
        val iconAttrs = if (includeLauncherIcon) {
            "\n                android:icon=\"@mipmap/ic_launcher\"\n                android:roundIcon=\"@mipmap/ic_launcher_round\""
        } else {
            ""
        }
        return """
        <?xml version="1.0" encoding="utf-8"?>
        <manifest xmlns:android="http://schemas.android.com/apk/res/android">
            <uses-permission android:name="android.permission.INTERNET" />

            <application
                android:allowBackup="true"$iconAttrs
                android:label="@string/app_name"
                android:supportsRtl="true"
                android:theme="@android:style/Theme.Material.NoActionBar"
                android:usesCleartextTraffic="true">
                <activity
                    android:name=".MainActivity"
                    android:exported="true"
                    android:configChanges="orientation|screenSize|keyboardHidden">
                    <intent-filter>
                        <action android:name="android.intent.action.MAIN" />
                        <category android:name="android.intent.category.LAUNCHER" />
                    </intent-filter>
                </activity>
            </application>
        </manifest>
        """.trimIndent()
    }

    private fun generateStringsXml(appTitle: String): String {
        val escaped = appTitle
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        return """
            <resources>
                <string name="app_name">$escaped</string>
            </resources>
        """.trimIndent()
    }

    private fun generateProguardRules(nativeProject: Boolean): String = if (nativeProject) {
        """
        # Keep Jetpack Compose and AndroidX runtime classes safe when minify is enabled
        -keepattributes *Annotation*
        -dontwarn androidx.compose.**
        -keepclassmembers class * {
            @androidx.compose.runtime.Composable <methods>;
        }
        """.trimIndent()
    } else {
        """
        # Keep WebView JavaScript bridge methods if added
        -keepattributes JavascriptInterface
        -keepclassmembers class * {
            @android.webkit.JavascriptInterface <methods>;
        }
        """.trimIndent()
    }

    private fun generateGitHubActionsWorkflow(): String = """
        name: Build Android APK

        on:
          push:
            branches: [ main, master ]
          workflow_dispatch:

        jobs:
          build:
            runs-on: ubuntu-latest
            steps:
              - uses: actions/checkout@v4
              - uses: actions/setup-java@v4
                with:
                  distribution: temurin
                  java-version: "17"
              - uses: android-actions/setup-android@v4
                with:
                  packages: platform-tools
              - uses: gradle/actions/setup-gradle@v4
              - name: Accept Android SDK licenses
                shell: bash
                run: |
                  SDKMANAGER="${'$'}{ANDROID_HOME:-${'$'}ANDROID_SDK_ROOT}/cmdline-tools/latest/bin/sdkmanager"
                  if [ ! -x "${'$'}SDKMANAGER" ]; then
                    SDKMANAGER="${'$'}(command -v sdkmanager || true)"
                  fi
                  if [ -n "${'$'}SDKMANAGER" ]; then
                    yes | "${'$'}SDKMANAGER" --licenses >/dev/null || true
                  fi
              - name: Build Debug APK
                run: |
                  if [ -f ./gradlew ]; then
                    chmod +x ./gradlew
                    ./gradlew assembleDebug --no-daemon
                  else
                    gradle assembleDebug --no-daemon
                  fi
              - name: Upload APK Artifact
                uses: actions/upload-artifact@v4
                with:
                  name: app-debug-apk
                  path: app/build/outputs/apk/debug/*.apk
    """.trimIndent()

    private fun generateBuildReadme(
        appTitle: String,
        packageId: String,
        nativeProject: Boolean
    ): String = """
        # $appTitle

        - **Type:** ${if (nativeProject) "Native Android (Kotlin + Jetpack Compose)" else "WebView Android App"}
        - **Package ID:** `$packageId`
        - **Gradle Wrapper:** Included (`./gradlew` / `gradlew.bat`, Gradle `8.10.2`)

        ## How to Build the APK
        1. **GitHub Actions (No PC needed):** Push this project to a GitHub repository and download `app-debug-apk` from the **Actions** tab.
        2. **Android Studio:** Open this folder in Android Studio and select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
        3. **Command Line / Termux:** Run `chmod +x gradlew && ./gradlew assembleDebug` (or `gradlew.bat assembleDebug` on Windows).
    """.trimIndent()

    const val BUILD_SERVER_PYTHON_SCRIPT = """import base64, email.parser, glob, http.server, json, os, platform, shutil, subprocess, tempfile, zipfile

def is_termux():
    prefix = os.environ.get('PREFIX', '')
    home = os.environ.get('HOME', '')
    return 'com.termux' in prefix or 'com.termux' in home or os.path.exists('/data/data/com.termux/files/usr')

def detect_sdk_root():
    home = os.environ.get('HOME', '')
    prefix = os.environ.get('PREFIX', '')
    candidates = [
        os.environ.get('ANDROID_SDK_ROOT', ''),
        os.environ.get('ANDROID_HOME', ''),
        os.path.join(home, 'android-sdk') if home else '',
        os.path.join(home, 'Android', 'Sdk') if home else '',
        os.path.join(prefix, 'opt', 'android-sdk') if prefix else '',
    ]
    for c in candidates:
        if c and os.path.isdir(c):
            return c
    return ''

def detect_aapt2(sdk_root):
    prefix = os.environ.get('PREFIX', '')
    candidates = [
        os.environ.get('TERMUX_AAPT2_PATH', ''),
        shutil.which('aapt2') or '',
        os.path.join(prefix, 'bin', 'aapt2') if prefix else '',
        os.path.join(prefix, 'bin', 'arm-aapt2') if prefix else '',
    ]
    if sdk_root:
        candidates.extend(sorted(glob.glob(os.path.join(sdk_root, 'build-tools', '*', 'aapt2')), reverse=True))
    for c in candidates:
        if c and os.path.isfile(c) and os.access(c, os.X_OK):
            return c
    return ''

def detect_java_version():
    try:
        res = subprocess.run(['java', '-version'], capture_output=True, text=True, timeout=5)
        out = (res.stderr or res.stdout).strip().splitlines()
        return out[0] if out else ''
    except Exception:
        return ''

def extract_multipart_fields(headers, body):
    raw = b'Content-Type: ' + headers.get('Content-Type', '').encode() + b'\r\nMIME-Version: 1.0\r\n\r\n' + body
    msg = email.parser.BytesParser().parsebytes(raw)
    zip_bytes = None
    build_type = 'debug'
    for part in msg.walk():
        if part.get_content_disposition() == 'form-data':
            name = part.get_param('name', header='content-disposition')
            if name == 'project':
                zip_bytes = part.get_payload(decode=True)
            elif name == 'build_type':
                val = (part.get_payload(decode=True) or b'').decode('utf-8', errors='ignore').strip().lower()
                if val in ('debug', 'release'):
                    build_type = val
    if zip_bytes is None:
        raise ValueError('Missing multipart field: project')
    return zip_bytes, build_type

def check_release_signing_env():
    required = ('KEYSTORE_PATH', 'STORE_PASSWORD', 'KEY_ALIAS', 'KEY_PASSWORD')
    missing = [k for k in required if not os.environ.get(k, '').strip()]
    if missing:
        return 'Missing release signing env vars on build server: ' + ', '.join(missing)
    ks_path = os.environ.get('KEYSTORE_PATH', '').strip()
    if not os.path.isfile(ks_path):
        return f'KEYSTORE_PATH does not exist on build server: {ks_path}'
    return ''

def write_release_init_script(tmp_dir):
    init_path = os.path.join(tmp_dir, 'apkgod-release-signing.init.gradle')
    script = '''allprojects { project ->
    project.plugins.withId('com.android.application') {
        def androidExt = project.extensions.findByName('android')
        if (androidExt != null) {
            def ksPath = System.getenv('KEYSTORE_PATH')
            def storePw = System.getenv('STORE_PASSWORD')
            def keyAlias = System.getenv('KEY_ALIAS')
            def keyPw = System.getenv('KEY_PASSWORD')
            if (ksPath && storePw && keyAlias && keyPw) {
                def sc = androidExt.signingConfigs.maybeCreate('apkgodEnvRelease')
                sc.storeFile = new File(ksPath)
                sc.storePassword = storePw
                sc.keyAlias = keyAlias
                sc.keyPassword = keyPw
                androidExt.buildTypes.getByName('release').signingConfig = sc
            }
        }
    }
}
'''
    with open(init_path, 'w', encoding='utf-8') as f:
        f.write(script)
    return init_path

def safe_extract_zip(zpath, dest):
    dest_abs = os.path.abspath(dest)
    with zipfile.ZipFile(zpath) as zf:
        for member in zf.infolist():
            target = os.path.abspath(os.path.join(dest_abs, member.filename))
            if not target.startswith(dest_abs + os.sep) and target != dest_abs:
                raise ValueError(f'Unsafe zip path: {member.filename}')
        zf.extractall(dest_abs)

def build_gradle_command(project_dir, sdk_root, aapt2_path, build_type='debug', init_script=None):
    gradlew = os.path.join(project_dir, 'gradlew')
    wrapper_jar = os.path.join(project_dir, 'gradle', 'wrapper', 'gradle-wrapper.jar')
    system_gradle = shutil.which('gradle')
    if os.path.isfile(gradlew) and os.path.isfile(wrapper_jar):
        os.chmod(gradlew, 0o755)
        cmd = [gradlew]
    elif system_gradle:
        cmd = [system_gradle]
    elif os.path.isfile(gradlew):
        os.chmod(gradlew, 0o755)
        cmd = [gradlew]
    else:
        return None
    task = 'assembleRelease' if build_type == 'release' else 'assembleDebug'
    cmd.extend([task, '--no-daemon', '--console=plain'])
    if init_script:
        cmd.extend(['--init-script', init_script])
    arch = platform.machine().lower()
    if is_termux() or 'aarch64' in arch or 'arm' in arch:
        xmx = os.environ.get('TERMUX_GRADLE_XMX', '1536m')
        workers = os.environ.get('TERMUX_GRADLE_WORKERS', '2')
        cmd.extend([f'-Dorg.gradle.jvmargs=-Xmx{xmx} -Dfile.encoding=UTF-8', f'--max-workers={workers}'])
        if aapt2_path:
            cmd.append(f'-Pandroid.aapt2FromMavenOverride={aapt2_path}')
    return cmd

class BuildHandler(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        if self.path in ('/health', '/'):
            sdk_root = detect_sdk_root()
            aapt2_path = detect_aapt2(sdk_root)
            release_ready = check_release_signing_env() == ''
            payload = json.dumps({
                'ok': True,
                'termux': is_termux(),
                'arch': platform.machine(),
                'gradle': shutil.which('gradle') or '',
                'aapt2': aapt2_path,
                'android_sdk_root': sdk_root,
                'java': detect_java_version(),
                'release_signing_ready': release_ready,
            }).encode()
            self.send_response(200)
            self.send_header('Content-Type', 'application/json')
            self.send_header('Content-Length', str(len(payload)))
            self.end_headers()
            self.wfile.write(payload)
            return
        self.send_response(404)
        self.end_headers()

    def do_POST(self):
        accept = self.headers.get('Accept', '')
        stream = 'ndjson' in accept or self.headers.get('X-Stream-Gradle-Logs') == 'true'
        length = int(self.headers.get('Content-Length', 0))
        zip_bytes, build_type = extract_multipart_fields(self.headers, self.rfile.read(length))
        if build_type == 'release':
            sign_err = check_release_signing_env()
            if sign_err:
                if stream:
                    self.send_response(200)
                    self.send_header('Content-Type', 'application/x-ndjson')
                    self.end_headers()
                    self.wfile.write((json.dumps({'type': 'error', 'message': sign_err}) + '\n').encode())
                    self.wfile.flush()
                else:
                    self.send_response(400)
                    self.end_headers()
                    self.wfile.write(sign_err.encode())
                return
        sdk_root = detect_sdk_root()
        aapt2_path = detect_aapt2(sdk_root)
        env = os.environ.copy()
        if sdk_root:
            env['ANDROID_SDK_ROOT'] = sdk_root
            env['ANDROID_HOME'] = sdk_root
        apk_glob_dir = 'app/build/outputs/apk/release/*.apk' if build_type == 'release' else 'app/build/outputs/apk/debug/*.apk'
        with tempfile.TemporaryDirectory() as tmp:
            zpath = os.path.join(tmp, 'project.zip')
            with open(zpath, 'wb') as f:
                f.write(zip_bytes)
            safe_extract_zip(zpath, tmp)
            init_script = write_release_init_script(tmp) if build_type == 'release' else None
            cmd = build_gradle_command(tmp, sdk_root, aapt2_path, build_type=build_type, init_script=init_script)
            if not cmd:
                self.send_response(500)
                self.end_headers()
                self.wfile.write(b'Neither gradlew nor global gradle found on PATH')
                return
            host_tag = 'Termux' if is_termux() else platform.system()
            banner = f'> Host: {host_tag} ({platform.machine()}) | Mode: {build_type} | SDK: {sdk_root or "env"} | aapt2: {aapt2_path or "maven-default"}'
            if stream:
                self.send_response(200)
                self.send_header('Content-Type', 'application/x-ndjson')
                self.end_headers()
                self.wfile.write((json.dumps({'type': 'log', 'line': banner}) + '\n').encode())
                if is_termux() and not aapt2_path:
                    self.wfile.write((json.dumps({'type': 'log', 'level': 'warn', 'line': 'Warning: ARM64 aapt2 not found. Run: pkg install aapt2'}) + '\n').encode())
                self.wfile.flush()
                proc = subprocess.Popen(cmd, cwd=tmp, env=env, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
                for line in proc.stdout:
                    self.wfile.write((json.dumps({'type': 'log', 'line': line.rstrip()}) + '\n').encode())
                    self.wfile.flush()
                rc = proc.wait()
                apks = glob.glob(os.path.join(tmp, apk_glob_dir))
                if rc != 0 or not apks:
                    self.wfile.write((json.dumps({'type': 'error', 'message': 'Gradle build failed'}) + '\n').encode())
                else:
                    with open(apks[0], 'rb') as apk_file:
                        b64 = base64.b64encode(apk_file.read()).decode()
                    self.wfile.write((json.dumps({'type': 'apk', 'base64': b64}) + '\n').encode())
                self.wfile.flush()
                return
            res = subprocess.run(cmd, cwd=tmp, env=env, capture_output=True, text=True)
            apks = glob.glob(os.path.join(tmp, apk_glob_dir))
            if res.returncode != 0 or not apks:
                self.send_response(500)
                self.end_headers()
                self.wfile.write((res.stderr or res.stdout).encode())
                return
            with open(apks[0], 'rb') as apk_file:
                apk_data = apk_file.read()
            self.send_response(200)
            self.send_header('Content-Type', 'application/vnd.android.package-archive')
            self.send_header('Content-Length', str(len(apk_data)))
            self.end_headers()
            self.wfile.write(apk_data)

port = int(os.environ.get('PORT', os.environ.get('TERMUX_BUILD_PORT', '8080')))
print(f'Ai ApkBuild Termux/Local Server listening on http://127.0.0.1:{port}/build')
http.server.ThreadingHTTPServer(('0.0.0.0', port), BuildHandler).serve_forever()"""

    const val TERMUX_SETUP_SCRIPT = """#!/data/data/com.termux/files/usr/bin/bash
set -e

echo "[1/4] Updating Termux packages (OpenJDK 17, Gradle, Python, ARM64 aapt2)..."
pkg update -y
pkg install -y openjdk-17 python gradle aapt2 wget unzip git

SDK_DIR="${'$'}HOME/android-sdk"
if [ ! -d "${'$'}SDK_DIR/platforms/android-35" ] || [ ! -d "${'$'}SDK_DIR/build-tools" ]; then
  echo "[2/4] Setting up Android SDK command-line tools at ${'$'}SDK_DIR..."
  mkdir -p "${'$'}SDK_DIR/cmdline-tools"
  if [ ! -x "${'$'}SDK_DIR/cmdline-tools/latest/bin/sdkmanager" ]; then
    TMP_ZIP="${'$'}TMPDIR/cmdline-tools.zip"
    wget -q --show-progress -O "${'$'}TMP_ZIP" "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"
    unzip -qo "${'$'}TMP_ZIP" -d "${'$'}SDK_DIR/cmdline-tools"
    rm -rf "${'$'}SDK_DIR/cmdline-tools/latest"
    mv "${'$'}SDK_DIR/cmdline-tools/cmdline-tools" "${'$'}SDK_DIR/cmdline-tools/latest"
    rm -f "${'$'}TMP_ZIP"
  fi
  export ANDROID_SDK_ROOT="${'$'}SDK_DIR"
  export ANDROID_HOME="${'$'}SDK_DIR"
  yes | "${'$'}SDK_DIR/cmdline-tools/latest/bin/sdkmanager" --sdk_root="${'$'}SDK_DIR" --licenses >/dev/null || true
  "${'$'}SDK_DIR/cmdline-tools/latest/bin/sdkmanager" --sdk_root="${'$'}SDK_DIR" "platform-tools" "platforms;android-35" "build-tools;35.0.0"
else
  echo "[2/4] Android SDK already present at ${'$'}SDK_DIR"
fi

export ANDROID_SDK_ROOT="${'$'}SDK_DIR"
export ANDROID_HOME="${'$'}SDK_DIR"
export TERMUX_AAPT2_PATH="$(command -v aapt2 || echo "${'$'}PREFIX/bin/aapt2")"

echo "[3/4] Installing server.py into ~/apkgod-build-server..."
mkdir -p "${'$'}HOME/apkgod-build-server"
cat > "${'$'}HOME/apkgod-build-server/server.py" <<'PYEOF'
""" + BUILD_SERVER_PYTHON_SCRIPT + """
PYEOF

echo "[4/4] Starting Termux APK Build Server on http://127.0.0.1:8080/build"
echo "Paste http://127.0.0.1:8080/build in Ai ApkBuild -> Settings -> Build & Storage"
python3 "${'$'}HOME/apkgod-build-server/server.py"
"""

    private fun generateWebViewMainActivity(): String = """
        package com.apkgod.webapp

        import android.annotation.SuppressLint
        import android.os.Bundle
        import android.webkit.WebChromeClient
        import android.webkit.WebSettings
        import android.webkit.WebView
        import android.webkit.WebViewClient
        import androidx.activity.ComponentActivity
        import androidx.activity.OnBackPressedCallback

        class MainActivity : ComponentActivity() {
            private lateinit var webView: WebView

            @SuppressLint("SetJavaScriptEnabled")
            override fun onCreate(savedInstanceState: Bundle?) {
                super.onCreate(savedInstanceState)
                webView = WebView(this).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = true
                    settings.allowContentAccess = true
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    webChromeClient = WebChromeClient()
                    webViewClient = WebViewClient()
                    loadUrl("file:///android_asset/index.html")
                }
                setContentView(webView)

                onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
                    override fun handleOnBackPressed() {
                        if (webView.canGoBack()) {
                            webView.goBack()
                        } else {
                            finish()
                        }
                    }
                })
            }
        }
    """.trimIndent()
}
