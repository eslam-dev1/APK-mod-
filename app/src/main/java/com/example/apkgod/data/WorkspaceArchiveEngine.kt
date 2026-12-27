package com.example.apkgod.data

import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class WorkspaceArchiveMode(
    val title: String,
    val subtitle: String
) {
    WORKSPACE_RAW(
        title = "Workspace Files",
        subtitle = "Exact source files from your current IDE workspace"
    ),
    ANDROID_STUDIO_PROJECT(
        title = "Android Studio Project",
        subtitle = "Complete Gradle wrapper config, Manifest & build workflow"
    )
}

data class WorkspaceArchiveSummary(
    val archiveFileName: String,
    val projectTitle: String,
    val fileCount: Int,
    val rawTotalBytes: Long,
    val zipBytes: ByteArray,
    val compressedSizeBytes: Long,
    val sha256Short: String,
    val isNativeAndroid: Boolean,
    val entryPaths: List<String>,
    val applicationId: String = "",
    val versionName: String = "1.0",
    val versionCode: Int = 1
)

object WorkspaceArchiveEngine {

    fun sanitizeArchivePath(rawPath: String): String {
        val normalized = rawPath
            .replace('\\', '/')
            .split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "." && it != ".." }
            .joinToString("/")
        return normalized
    }

    fun sanitizeSlug(rawTitle: String): String {
        val slug = rawTitle
            .trim()
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
        return if (slug.isNotEmpty()) slug.take(32) else "workspace"
    }

    fun defaultPackageIdFor(projectTitle: String, isNative: Boolean): String {
        val baseSlug = sanitizeSlug(projectTitle).replace("-", "").ifBlank { "app" }
        val suffix = if (isNative) "native" else "web"
        return ApkBuilder.sanitizePackageId("com.apkgod.$baseSlug.$suffix", isNative)
    }

    fun inferProjectTitle(projectFiles: Map<String, String>): String {
        val stringsXml = projectFiles.entries
            .firstOrNull { it.key.endsWith("strings.xml", ignoreCase = true) }
            ?.value
        if (!stringsXml.isNullOrBlank()) {
            val appName = Regex("""<string\s+name\s*=\s*["']app_name["'][^>]*>(.*?)</string>""", RegexOption.IGNORE_CASE)
                .find(stringsXml)?.groupValues?.getOrNull(1)?.trim()
            if (!appName.isNullOrBlank()) return appName
        }

        val settingsGradle = projectFiles["settings.gradle.kts"] ?: projectFiles["settings.gradle"]
        if (!settingsGradle.isNullOrBlank()) {
            val rootName = Regex("""rootProject\.name\s*=\s*["']([^"']+)["']""")
                .find(settingsGradle)?.groupValues?.getOrNull(1)?.trim()
            if (!rootName.isNullOrBlank()) return rootName
        }

        val indexHtml = projectFiles["index.html"]
            ?: projectFiles.entries.firstOrNull { it.key.endsWith(".html", ignoreCase = true) }?.value
        if (!indexHtml.isNullOrBlank()) {
            val htmlTitle = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(indexHtml)?.groupValues?.getOrNull(1)?.replace(Regex("\\s+"), " ")?.trim()
            if (!htmlTitle.isNullOrBlank()) return htmlTitle
        }

        return "Ai ApkBuild Workspace"
    }

    fun buildArchiveFileName(
        projectTitle: String,
        mode: WorkspaceArchiveMode,
        timestamp: String = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
    ): String {
        val slug = sanitizeSlug(projectTitle)
        val suffix = when (mode) {
            WorkspaceArchiveMode.WORKSPACE_RAW -> "workspace"
            WorkspaceArchiveMode.ANDROID_STUDIO_PROJECT -> "android-project"
        }
        return "$slug-$suffix-$timestamp.zip"
    }

    fun buildWorkspaceZip(
        projectFiles: Map<String, String>,
        includeRootFolder: Boolean = false,
        rootFolderName: String? = null
    ): ByteArray {
        val folderPrefix = if (includeRootFolder) {
            val folder = sanitizeSlug(rootFolderName ?: inferProjectTitle(projectFiles))
            "$folder/"
        } else {
            ""
        }

        val sortedEntries = projectFiles.entries
            .mapNotNull { (rawPath, content) ->
                val clean = sanitizeArchivePath(rawPath)
                if (clean.isBlank()) null else clean to content
            }
            .sortedBy { it.first.lowercase(Locale.US) }

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            val seenPaths = mutableSetOf<String>()
            sortedEntries.forEach { (cleanPath, content) ->
                val entryPath = "$folderPrefix$cleanPath"
                if (seenPaths.add(entryPath)) {
                    val binaryBytes = StudioAssetExporter.decodeDataUriIfImage(cleanPath, content)
                    zip.putNextEntry(ZipEntry(entryPath))
                    zip.write(binaryBytes ?: content.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
            }
        }
        return baos.toByteArray()
    }

    fun createArchiveSummary(
        projectFiles: Map<String, String>,
        mode: WorkspaceArchiveMode = WorkspaceArchiveMode.WORKSPACE_RAW,
        includeRootFolder: Boolean = true,
        timestamp: String = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()),
        appTitleOverride: String? = null,
        applicationIdOverride: String? = null,
        versionCode: Int = 1,
        versionName: String = "1.0",
        iconTemplateId: String? = null,
        iconBgHex: String? = null
    ): WorkspaceArchiveSummary {
        val projectTitle = appTitleOverride?.trim()?.ifBlank { null } ?: inferProjectTitle(projectFiles)
        val isNative = ApkBuilder.isNativeAndroidProject(projectFiles)
        val resolvedAppId = applicationIdOverride?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { ApkBuilder.sanitizePackageId(it, isNative) }
            ?: defaultPackageIdFor(projectTitle, isNative)
        val safeVersionCode = versionCode.coerceAtLeast(1)
        val safeVersionName = versionName.trim().ifBlank { "1.0" }
        val fileName = buildArchiveFileName(projectTitle, mode, timestamp)

        val zipBytes = when (mode) {
            WorkspaceArchiveMode.WORKSPACE_RAW -> buildWorkspaceZip(
                projectFiles = projectFiles,
                includeRootFolder = includeRootFolder,
                rootFolderName = projectTitle
            )
            WorkspaceArchiveMode.ANDROID_STUDIO_PROJECT -> ApkBuilder.buildAndroidProjectZip(
                projectFiles = projectFiles,
                appTitle = projectTitle,
                applicationId = resolvedAppId,
                versionCode = safeVersionCode,
                versionName = safeVersionName,
                iconTemplateId = iconTemplateId,
                iconBgHex = iconBgHex
            )
        }

        val entryPaths = listZipEntries(zipBytes)
        val rawTotalBytes = projectFiles.values.sumOf { it.toByteArray(Charsets.UTF_8).size.toLong() }
        val sha256Short = computeSha256Short(zipBytes)

        return WorkspaceArchiveSummary(
            archiveFileName = fileName,
            projectTitle = projectTitle,
            fileCount = entryPaths.size,
            rawTotalBytes = rawTotalBytes,
            zipBytes = zipBytes,
            compressedSizeBytes = zipBytes.size.toLong(),
            sha256Short = sha256Short,
            isNativeAndroid = isNative,
            entryPaths = entryPaths,
            applicationId = resolvedAppId,
            versionName = safeVersionName,
            versionCode = safeVersionCode
        )
    }

    fun listZipEntries(zipBytes: ByteArray): List<String> {
        if (zipBytes.isEmpty()) return emptyList()
        val entries = mutableListOf<String>()
        ZipInputStream(zipBytes.inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries.add(entry.name)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return entries
    }

    private fun computeSha256Short(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.take(6).joinToString("") { "%02x".format(it) }
    }
}
