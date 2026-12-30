package com.example.apkgod.data

import java.io.File

enum class ToolchainFileCategory(val label: String) {
    WRAPPER("Wrapper"),
    GRADLE("Gradle"),
    SDK("SDK Config"),
    PROGUARD("ProGuard")
}

data class BundledToolchainSpec(
    val resourceName: String,
    val targetPath: String,
    val category: ToolchainFileCategory,
    val description: String,
    val isBinary: Boolean = false
)

data class BundledToolchainFile(
    val spec: BundledToolchainSpec,
    val sizeBytes: Long,
    val isAvailable: Boolean
)

data class ToolchainExtractionResult(
    val success: Boolean,
    val fileCount: Int,
    val totalBytes: Long,
    val directoryPath: String,
    val extractedPaths: List<String> = emptyList(),
    val errorMessage: String? = null
)

data class ToolchainPlantResult(
    val updatedFiles: Map<String, String>,
    val addedPaths: List<String>,
    val skippedPaths: List<String>
)

/**
 * Manages the Gradle wrapper, Gradle Kotlin DSL build scripts, version catalog, ProGuard rules,
 * and Android SDK configuration templates embedded directly inside the application resources.
 */
object BundledToolchainManager {

    const val RESOURCE_DIR = "gradle-template"
    const val INTERNAL_EXTRACT_FOLDER = "embedded-toolchain"

    val GRADLE_VERSION = "8.10.2"
    val AGP_VERSION = "8.7.3"
    val KOTLIN_VERSION = "2.0.21"
    val COMPILE_SDK = 35
    val BUILD_TOOLS_VERSION = "35.0.0"

    val catalog: List<BundledToolchainSpec> = listOf(
        BundledToolchainSpec(
            resourceName = "gradlew",
            targetPath = "gradlew",
            category = ToolchainFileCategory.WRAPPER,
            description = "Unix/macOS/Termux Gradle wrapper script"
        ),
        BundledToolchainSpec(
            resourceName = "gradlew.bat",
            targetPath = "gradlew.bat",
            category = ToolchainFileCategory.WRAPPER,
            description = "Windows Gradle wrapper batch script"
        ),
        BundledToolchainSpec(
            resourceName = "gradle-wrapper.properties",
            targetPath = "gradle/wrapper/gradle-wrapper.properties",
            category = ToolchainFileCategory.WRAPPER,
            description = "Pins Gradle $GRADLE_VERSION distribution"
        ),
        BundledToolchainSpec(
            resourceName = "gradle-wrapper.jar.bin",
            targetPath = "gradle/wrapper/gradle-wrapper.jar",
            category = ToolchainFileCategory.WRAPPER,
            description = "Gradle wrapper bootstrap JAR",
            isBinary = true
        ),
        BundledToolchainSpec(
            resourceName = "settings.gradle.kts",
            targetPath = "settings.gradle.kts",
            category = ToolchainFileCategory.GRADLE,
            description = "Repositories and root module configuration"
        ),
        BundledToolchainSpec(
            resourceName = "build.gradle.kts",
            targetPath = "build.gradle.kts",
            category = ToolchainFileCategory.GRADLE,
            description = "Root AGP $AGP_VERSION & Kotlin $KOTLIN_VERSION plugins"
        ),
        BundledToolchainSpec(
            resourceName = "gradle.properties",
            targetPath = "gradle.properties",
            category = ToolchainFileCategory.GRADLE,
            description = "JVM heap, build cache, parallel, and R-class flags"
        ),
        BundledToolchainSpec(
            resourceName = "libs.versions.toml",
            targetPath = "gradle/libs.versions.toml",
            category = ToolchainFileCategory.GRADLE,
            description = "Version catalog for Compose & AndroidX libraries"
        ),
        BundledToolchainSpec(
            resourceName = "app-compose-build.gradle.kts",
            targetPath = "app/build.gradle.kts",
            category = ToolchainFileCategory.GRADLE,
            description = "Native Jetpack Compose app module build script"
        ),
        BundledToolchainSpec(
            resourceName = "app-webview-build.gradle.kts",
            targetPath = "templates/app-webview-build.gradle.kts",
            category = ToolchainFileCategory.GRADLE,
            description = "WebView wrapper app module build script"
        ),
        BundledToolchainSpec(
            resourceName = "sdk-config.json",
            targetPath = "sdk-config.json",
            category = ToolchainFileCategory.SDK,
            description = "Pinned Android SDK $COMPILE_SDK & build-tools manifest"
        ),
        BundledToolchainSpec(
            resourceName = "proguard-compose.pro",
            targetPath = "app/proguard-rules.pro",
            category = ToolchainFileCategory.PROGUARD,
            description = "ProGuard / R8 keep rules for Jetpack Compose"
        ),
        BundledToolchainSpec(
            resourceName = "proguard-webview.pro",
            targetPath = "templates/proguard-webview.pro",
            category = ToolchainFileCategory.PROGUARD,
            description = "ProGuard / R8 keep rules for WebView JS bridges"
        )
    )

    fun loadResourceBytes(resourceName: String): ByteArray? {
        val path = "$RESOURCE_DIR/$resourceName"
        val classLoader = BundledToolchainManager::class.java.classLoader
        val stream = classLoader?.getResourceAsStream(path)
            ?: Thread.currentThread().contextClassLoader?.getResourceAsStream(path)
        return runCatching { stream?.use { it.readBytes() } }.getOrNull()
    }

    fun loadResourceText(resourceName: String): String? =
        loadResourceBytes(resourceName)?.toString(Charsets.UTF_8)

    fun inspectBundledFiles(): List<BundledToolchainFile> = catalog.map { spec ->
        val bytes = loadResourceBytes(spec.resourceName)
        BundledToolchainFile(
            spec = spec,
            sizeBytes = bytes?.size?.toLong() ?: 0L,
            isAvailable = bytes != null && bytes.isNotEmpty()
        )
    }

    fun buildProjectScaffoldFiles(
        appTitle: String = "Ai ApkBuild App",
        applicationId: String = "",
        nativeProject: Boolean = true,
        namespacePackage: String = ""
    ): LinkedHashMap<String, String> {
        val out = linkedMapOf<String, String>()
        val safeTitle = appTitle.trim().ifBlank { "Ai ApkBuild App" }.replace("\"", "")
        val safePkg = ApkBuilder.sanitizePackageId(applicationId, nativeProject)
        val safeNamespace = if (nativeProject && namespacePackage.isNotBlank()) {
            namespacePackage.trim()
        } else {
            safePkg
        }

        loadResourceText("settings.gradle.kts")?.let { raw ->
            out["settings.gradle.kts"] = raw.replace(
                "rootProject.name = \"AiApkBuildApp\"",
                "rootProject.name = \"$safeTitle\""
            )
        }
        loadResourceText("build.gradle.kts")?.let { out["build.gradle.kts"] = it }
        loadResourceText("gradle.properties")?.let { out["gradle.properties"] = it }
        loadResourceText("libs.versions.toml")?.let { out["gradle/libs.versions.toml"] = it }
        loadResourceText("gradle-wrapper.properties")?.let { out["gradle/wrapper/gradle-wrapper.properties"] = it }
        loadResourceText("sdk-config.json")?.let { out["sdk-config.json"] = it }

        val appGradleName = if (nativeProject) "app-compose-build.gradle.kts" else "app-webview-build.gradle.kts"
        val defaultPkg = if (nativeProject) "com.apkgod.nativeapp" else "com.apkgod.webapp"
        loadResourceText(appGradleName)?.let { raw ->
            out["app/build.gradle.kts"] = raw
                .replace("namespace = \"$defaultPkg\"", "namespace = \"$safeNamespace\"")
                .replace("applicationId = \"$defaultPkg\"", "applicationId = \"$safePkg\"")
        }

        val proguardName = if (nativeProject) "proguard-compose.pro" else "proguard-webview.pro"
        loadResourceText(proguardName)?.let { out["app/proguard-rules.pro"] = it }

        return out
    }

    /**
     * Merges embedded Gradle & SDK configuration files into an existing workspace map without
     * overwriting files the user has already customized unless [overwriteExisting] is true.
     */
    fun plantIntoProjectFiles(
        existingFiles: Map<String, String>,
        appTitle: String = "Ai ApkBuild App",
        applicationId: String = "",
        overwriteExisting: Boolean = false
    ): ToolchainPlantResult {
        val isNative = existingFiles.isEmpty() || ApkBuilder.isNativeAndroidProject(existingFiles)
        val detectedPkg = if (isNative) {
            ApkBuilder.detectMainActivityPackage(existingFiles)
        } else {
            "com.apkgod.webapp"
        }
        val scaffold = buildProjectScaffoldFiles(
            appTitle = appTitle,
            applicationId = applicationId.ifBlank { detectedPkg },
            nativeProject = isNative,
            namespacePackage = detectedPkg
        )

        val merged = LinkedHashMap<String, String>(existingFiles)
        val added = mutableListOf<String>()
        val skipped = mutableListOf<String>()

        scaffold.forEach { (path, content) ->
            val exists = merged.keys.any { it.equals(path, ignoreCase = true) }
            if (!exists || overwriteExisting) {
                merged[path] = content
                added += path
            } else {
                skipped += path
            }
        }

        return ToolchainPlantResult(
            updatedFiles = merged,
            addedPaths = added,
            skippedPaths = skipped
        )
    }

    /**
     * Extracts all embedded Gradle wrapper & Android SDK configuration template files into [targetDir].
     */
    fun extractToolchainToDir(targetDir: File): ToolchainExtractionResult {
        return runCatching {
            val canonicalBase = targetDir.canonicalFile
            if (!canonicalBase.exists() && !canonicalBase.mkdirs()) {
                return@runCatching ToolchainExtractionResult(
                    success = false,
                    fileCount = 0,
                    totalBytes = 0L,
                    directoryPath = targetDir.absolutePath,
                    errorMessage = "Unable to create directory ${targetDir.absolutePath}"
                )
            }

            var totalBytes = 0L
            val extracted = mutableListOf<String>()

            catalog.forEach { spec ->
                val bytes = loadResourceBytes(spec.resourceName) ?: return@forEach
                val outFile = File(canonicalBase, spec.targetPath).canonicalFile
                if (!outFile.path.startsWith(canonicalBase.path + File.separator)) {
                    return@forEach
                }
                outFile.parentFile?.mkdirs()
                outFile.writeBytes(bytes)
                if (spec.targetPath == "gradlew") {
                    runCatching { outFile.setExecutable(true, false) }
                }
                totalBytes += bytes.size.toLong()
                extracted += spec.targetPath
            }

            ToolchainExtractionResult(
                success = extracted.isNotEmpty(),
                fileCount = extracted.size,
                totalBytes = totalBytes,
                directoryPath = canonicalBase.absolutePath,
                extractedPaths = extracted,
                errorMessage = if (extracted.isEmpty()) "No embedded toolchain resources found." else null
            )
        }.getOrElse { err ->
            ToolchainExtractionResult(
                success = false,
                fileCount = 0,
                totalBytes = 0L,
                directoryPath = targetDir.absolutePath,
                errorMessage = err.localizedMessage ?: err.javaClass.simpleName
            )
        }
    }
}
