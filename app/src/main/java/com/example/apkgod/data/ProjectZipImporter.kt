package com.example.apkgod.data

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipInputStream

enum class ImportedProjectSource(val label: String) {
    AI_STUDIO("AI Studio"),
    ANDROID_STUDIO("Android Studio"),
    GITHUB_ARCHIVE("GitHub"),
    WEB_APP("Web Project"),
    UNKNOWN("Archive")
}

data class ExtractionProgressEvent(
    val currentEntry: String,
    val importedCount: Int,
    val skippedBinaryCount: Int,
    val skippedBuildArtifactCount: Int,
    val skippedOversizedCount: Int,
    val totalDecodedBytes: Long,
    val maxTotalBytes: Long,
    val logMessage: String? = null,
    val isWarning: Boolean = false
) {
    val totalSkippedCount: Int
        get() = skippedBinaryCount + skippedBuildArtifactCount + skippedOversizedCount
}

data class ImportedProjectReport(
    val projectName: String,
    val source: ImportedProjectSource,
    val targetType: ProjectTargetType,
    val files: Map<String, String>,
    val importedCount: Int,
    val skippedBinaryCount: Int,
    val skippedBuildArtifactCount: Int,
    val skippedOversizedCount: Int,
    val strippedRootFolder: String?,
    val readinessReport: BuildReadinessReport,
    val sourceFileName: String? = null
) {
    val totalSkippedCount: Int
        get() = skippedBinaryCount + skippedBuildArtifactCount + skippedOversizedCount
}

/**
 * Pure Kotlin ZIP importer supporting exports from Google AI Studio, Android Studio,
 * and GitHub repository archives. Handles smart root-folder stripping, path sanitization,
 * build-artifact filtering, source detection, readiness analysis, and AI fix/complete prompts.
 */
object ProjectZipImporter {

    private const val MAX_FILE_BYTES = 512 * 1024
    private const val MAX_TOTAL_BYTES = 16 * 1024 * 1024
    private const val MAX_TOTAL_BYTES_LOW_RAM = 8 * 1024 * 1024
    private const val MAX_IMPORTED_FILES = 350
    private const val MAX_IMPORTED_FILES_LOW_RAM = 180

    private val IGNORED_PATH_SEGMENTS = listOf(
        ".git/",
        ".gradle/",
        ".idea/",
        "node_modules/",
        "__macosx/",
        "/build/",
        "app/build/",
        ".kotlin/",
        "dist/"
    )

    private val BINARY_EXTENSIONS = listOf(
        ".png", ".jpg", ".jpeg", ".gif", ".webp", ".ico", ".bmp", ".svgz",
        ".jar", ".so", ".apk", ".aab", ".dex", ".class", ".aar",
        ".keystore", ".jks", ".ttf", ".otf", ".woff", ".woff2",
        ".pdf", ".zip", ".gz", ".tar", ".7z", ".gguf", ".bin",
        ".mp3", ".mp4", ".wav", ".ogg", ".webm", ".db", ".sqlite"
    )

    fun importZipBytes(
        zipBytes: ByteArray,
        fileNameHint: String? = null,
        fromGitHub: Boolean = false
    ): ImportedProjectReport {
        return importZipStream(
            inputStream = ByteArrayInputStream(zipBytes),
            fileNameHint = fileNameHint,
            fromGitHub = fromGitHub
        )
    }

    fun importZipStream(
        inputStream: InputStream,
        fileNameHint: String? = null,
        fromGitHub: Boolean = false,
        isCancelled: () -> Boolean = { false },
        onProgress: ((ExtractionProgressEvent) -> Unit)? = null
    ): ImportedProjectReport {
        val lowRam = DeviceMemoryProfile.isLowRamDevice
        val maxTotalBytes = if (lowRam) MAX_TOTAL_BYTES_LOW_RAM else MAX_TOTAL_BYTES
        val maxImportedFiles = if (lowRam) MAX_IMPORTED_FILES_LOW_RAM else MAX_IMPORTED_FILES

        val rawTextEntries = linkedMapOf<String, String>()
        var skippedBinary = 0
        var skippedArtifacts = 0
        var skippedOversized = 0
        var totalDecodedBytes = 0L

        val buffer = ByteArray(8192)
        val scratchOut = java.io.ByteArrayOutputStream(8192)
        var stoppedForMemory = false

        ZipInputStream(inputStream.buffered()).use { zis ->
            var entry = runCatching { zis.nextEntry }.getOrNull()
            while (entry != null && !stoppedForMemory) {
                if (isCancelled()) {
                    throw java.util.concurrent.CancellationException("Extraction cancelled by user.")
                }
                if (!entry.isDirectory) {
                    val sanitized = WorkspaceArchiveEngine.sanitizeArchivePath(entry.name)
                    if (sanitized.isNotBlank()) {
                        val lower = sanitized.lowercase(Locale.US)
                        val declaredSize = entry.size
                        var entryLog: String? = null
                        var entryWarn = false
                        when {
                            isIgnoredArtifactPath(lower) -> {
                                skippedArtifacts++
                                if (skippedArtifacts <= 5 || skippedArtifacts % 50 == 0) {
                                    entryLog = "Skipped build artifact: $sanitized"
                                }
                            }
                            isBinaryExtension(lower) -> {
                                skippedBinary++
                                if (skippedBinary <= 5 || skippedBinary % 25 == 0) {
                                    entryLog = "Skipped binary asset: $sanitized"
                                }
                            }
                            rawTextEntries.size >= maxImportedFiles ||
                                totalDecodedBytes >= maxTotalBytes ||
                                (declaredSize > MAX_FILE_BYTES) ||
                                (declaredSize > 0L && totalDecodedBytes + declaredSize > maxTotalBytes) -> {
                                skippedOversized++
                                entryWarn = skippedOversized <= 10
                                if (skippedOversized <= 10 || skippedOversized % 25 == 0) {
                                    entryLog = "Skipped oversized/excess file: $sanitized"
                                }
                            }
                            else -> {
                                try {
                                    val bytes = readBoundedBytes(zis, MAX_FILE_BYTES + 1, buffer, scratchOut)
                                    if (bytes.size > MAX_FILE_BYTES || totalDecodedBytes + bytes.size > maxTotalBytes) {
                                        skippedOversized++
                                        entryWarn = true
                                        entryLog = "Skipped oversized file: $sanitized"
                                    } else if (looksBinaryPayload(bytes)) {
                                        skippedBinary++
                                        entryLog = "Skipped binary payload: $sanitized"
                                    } else {
                                        rawTextEntries[sanitized] = bytes.toString(Charsets.UTF_8)
                                        totalDecodedBytes += bytes.size
                                        entryLog = "Extracted $sanitized (${bytes.size / 1024} KB)"
                                    }
                                } catch (_: OutOfMemoryError) {
                                    scratchOut.reset()
                                    skippedOversized++
                                    stoppedForMemory = true
                                    entryWarn = true
                                    entryLog = "Stopped extracting early to preserve memory."
                                } catch (_: Exception) {
                                    skippedOversized++
                                    entryWarn = true
                                    entryLog = "Skipped unreadable entry: $sanitized"
                                }
                            }
                        }
                        onProgress?.invoke(
                            ExtractionProgressEvent(
                                currentEntry = sanitized,
                                importedCount = rawTextEntries.size,
                                skippedBinaryCount = skippedBinary,
                                skippedBuildArtifactCount = skippedArtifacts,
                                skippedOversizedCount = skippedOversized,
                                totalDecodedBytes = totalDecodedBytes,
                                maxTotalBytes = maxTotalBytes.toLong(),
                                logMessage = entryLog,
                                isWarning = entryWarn
                            )
                        )
                    }
                }
                runCatching { zis.closeEntry() }
                if (!stoppedForMemory) {
                    entry = runCatching { zis.nextEntry }.getOrNull()
                }
            }
        }

        if (isCancelled()) {
            throw java.util.concurrent.CancellationException("Extraction cancelled by user.")
        }

        val (files, strippedRoot) = stripCommonRootFolder(rawTextEntries)
        val isNative = ApkBuilder.isNativeAndroidProject(files)
        val targetType = if (isNative) ProjectTargetType.NATIVE_ANDROID else ProjectTargetType.WEB_APP
        val source = detectSource(
            files = files,
            isNative = isNative,
            fromGitHub = fromGitHub,
            strippedRootFolder = strippedRoot
        )
        val projectName = inferImportedProjectName(
            files = files,
            strippedRootFolder = strippedRoot,
            fileNameHint = fileNameHint
        )
        val readiness = ProjectBuildChecker.analyze(files)

        return ImportedProjectReport(
            projectName = projectName,
            source = source,
            targetType = targetType,
            files = files,
            importedCount = files.size,
            skippedBinaryCount = skippedBinary,
            skippedBuildArtifactCount = skippedArtifacts,
            skippedOversizedCount = skippedOversized,
            strippedRootFolder = strippedRoot,
            readinessReport = readiness,
            sourceFileName = fileNameHint
        )
    }

    /**
     * Converts a GitHub URL or `owner/repo` shorthand into candidate archive ZIP URLs.
     */
    fun normalizeGitHubArchiveUrls(rawInput: String): List<String> {
        val trimmed = rawInput.trim().removeSuffix("/").removeSuffix(".git").removeSuffix("/")
        if (trimmed.isBlank()) {
            throw IllegalArgumentException("Enter a GitHub repository URL or owner/repo.")
        }

        val ownerRepo = when {
            trimmed.contains("github.com/", ignoreCase = true) -> {
                val afterHost = trimmed.substringAfter("github.com/").substringBefore('?').substringBefore('#')
                val segments = afterHost.split('/').filter { it.isNotBlank() }
                if (segments.size < 2) {
                    throw IllegalArgumentException("Invalid GitHub repository URL format.")
                }
                "${segments[0]}/${segments[1].removeSuffix(".git")}"
            }
            trimmed.matches(Regex("""^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$""")) -> trimmed
            else -> throw IllegalArgumentException("Enter a valid GitHub URL or owner/repo.")
        }

        return listOf(
            "https://github.com/$ownerRepo/archive/refs/heads/main.zip",
            "https://github.com/$ownerRepo/archive/refs/heads/master.zip",
            "https://github.com/$ownerRepo/archive/refs/heads/dev.zip"
        )
    }

    fun detectSource(
        files: Map<String, String>,
        isNative: Boolean,
        fromGitHub: Boolean,
        strippedRootFolder: String?
    ): ImportedProjectSource {
        if (fromGitHub) return ImportedProjectSource.GITHUB_ARCHIVE
        val lowerKeys = files.keys.map { it.lowercase(Locale.US) }

        val metadataJson = files.entries.firstOrNull {
            it.key.equals("metadata.json", ignoreCase = true)
        }?.value.orEmpty()
        val hasAiStudioMarkers = metadataJson.contains("majorCapabilities") ||
            metadataJson.contains("requestFramePermissions") ||
            files.containsKey("aistudio.json") ||
            (lowerKeys.any { it == "vite.config.ts" || it == "vite.config.js" } &&
                lowerKeys.any { it == "package.json" } &&
                metadataJson.isNotBlank())

        if (hasAiStudioMarkers) return ImportedProjectSource.AI_STUDIO

        val hasGradleOrManifest = lowerKeys.any {
            it.endsWith("build.gradle.kts") ||
                it.endsWith("build.gradle") ||
                it.endsWith("settings.gradle.kts") ||
                it.endsWith("androidmanifest.xml")
        }
        if (isNative || hasGradleOrManifest) return ImportedProjectSource.ANDROID_STUDIO

        val looksLikeGitHubWrapper = strippedRootFolder != null &&
            Regex(""".*-(main|master|dev|develop|release)$""", RegexOption.IGNORE_CASE).matches(strippedRootFolder)
        if (looksLikeGitHubWrapper) return ImportedProjectSource.GITHUB_ARCHIVE

        if (lowerKeys.any { it == "index.html" || it == "package.json" || it.endsWith(".html") || it.endsWith(".js") }) {
            return ImportedProjectSource.WEB_APP
        }
        return ImportedProjectSource.UNKNOWN
    }

    fun buildFixErrorsPrompt(
        report: ImportedProjectReport,
        extraDiagnosticsSummary: String = ""
    ): String {
        val fileList = report.files.keys.sorted().take(40).joinToString("\n") { "- $it" }
        val issueList = report.readinessReport.issues
            .filter { it.severity != BuildCheckSeverity.INFO }
            .joinToString("\n") { issue ->
                val location = issue.filePath?.let { " ($it)" }.orEmpty()
                "- [${issue.severity}] ${issue.title}$location: ${issue.detail}"
            }
            .ifBlank { "- Review the codebase carefully for syntax, import, layout, runtime, and build errors." }

        val extraBlock = if (extraDiagnosticsSummary.isNotBlank()) {
            "\nAdditional diagnostics:\n$extraDiagnosticsSummary\n"
        } else {
            ""
        }

        return """
            I just imported the "${report.projectName}" project from ${report.source.label} (${report.targetType.displayName}, ${report.importedCount} files).
            Please audit and fix all errors so it builds and runs cleanly without breaking existing features.

            Detected issues:
            $issueList
            $extraBlock
            Project files (${report.importedCount} total, showing up to 40):
            $fileList

            Return complete updated file blocks for every file you fix or create.
        """.trimIndent()
    }

    fun buildCompleteProjectPrompt(report: ImportedProjectReport): String {
        val fileList = report.files.keys.sorted().take(40).joinToString("\n") { "- $it" }
        val issueSummary = report.readinessReport.issues
            .filter { it.severity != BuildCheckSeverity.INFO }
            .joinToString("\n") { "- [${it.severity}] ${it.title}: ${it.detail}" }
        val issuesSection = if (issueSummary.isNotBlank()) {
            "\nFix these detected issues first:\n$issueSummary\n"
        } else {
            ""
        }

        return """
            I imported the "${report.projectName}" project from ${report.source.label} (${report.targetType.displayName}, ${report.importedCount} files).
            Please complete any unfinished screens, TODOs, missing wiring, entry files, or broken interactions, and ensure the project builds cleanly and follows modern responsive design.
            $issuesSection
            Project files (${report.importedCount} total, showing up to 40):
            $fileList

            Return complete updated file blocks for every file you modify or add, plus a brief summary of what you completed.
        """.trimIndent()
    }

    internal fun stripCommonRootFolder(entries: Map<String, String>): Pair<Map<String, String>, String?> {
        if (entries.isEmpty()) return entries to null
        val firstSegments = entries.keys.map { path ->
            val slash = path.indexOf('/')
            if (slash <= 0) return entries to null
            path.substring(0, slash)
        }.toSet()

        if (firstSegments.size != 1) return entries to null
        val commonRoot = firstSegments.first()
        val prefix = "$commonRoot/"
        val stripped = linkedMapOf<String, String>()
        entries.forEach { (path, content) ->
            val relative = path.removePrefix(prefix)
            if (relative.isNotBlank()) {
                stripped[relative] = content
            }
        }
        return if (stripped.isNotEmpty()) stripped to commonRoot else entries to null
    }

    private fun inferImportedProjectName(
        files: Map<String, String>,
        strippedRootFolder: String?,
        fileNameHint: String?
    ): String {
        val inferred = WorkspaceArchiveEngine.inferProjectTitle(files)
        if (inferred != "Ai ApkBuild Workspace") return inferred

        if (!strippedRootFolder.isNullOrBlank()) {
            return strippedRootFolder
                .replace(Regex("-(main|master|dev|develop|release)$", RegexOption.IGNORE_CASE), "")
                .replace(Regex("[-_]+"), " ")
                .trim()
                .ifBlank { strippedRootFolder }
        }
        if (!fileNameHint.isNullOrBlank()) {
            return fileNameHint
                .substringBeforeLast('.')
                .replace(Regex("[-_]+"), " ")
                .trim()
                .ifBlank { "Imported Project" }
        }
        return "Imported Project"
    }

    private fun isIgnoredArtifactPath(lowerPath: String): Boolean {
        if (lowerPath.startsWith("build/") || lowerPath.startsWith(".git/") ||
            lowerPath.startsWith(".gradle/") || lowerPath.startsWith(".idea/") ||
            lowerPath.startsWith("node_modules/") || lowerPath.startsWith("__macosx/") ||
            lowerPath.startsWith(".kotlin/")
        ) {
            return true
        }
        return IGNORED_PATH_SEGMENTS.any { lowerPath.contains(it) }
    }

    private fun isBinaryExtension(lowerPath: String): Boolean {
        return BINARY_EXTENSIONS.any { lowerPath.endsWith(it) }
    }

    private fun looksBinaryPayload(bytes: ByteArray): Boolean {
        val sampleLen = bytes.size.coerceAtMost(1024)
        for (i in 0 until sampleLen) {
            if (bytes[i] == 0.toByte()) return true
        }
        return false
    }

    private fun readBoundedBytes(
        input: InputStream,
        maxBytes: Int,
        buffer: ByteArray,
        out: java.io.ByteArrayOutputStream
    ): ByteArray {
        out.reset()
        var total = 0
        while (total < maxBytes) {
            val remaining = maxBytes - total
            val read = input.read(buffer, 0, remaining.coerceAtMost(buffer.size))
            if (read <= 0) break
            out.write(buffer, 0, read)
            total += read
        }
        return out.toByteArray()
    }
}
