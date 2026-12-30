package com.example.apkgod.data

import java.io.File

/**
 * Reads a project folder from disk into memory with hard guards.
 *
 * Before this existed the whole project (including build output and binary assets)
 * was read with readText() into a single Map<String, String>. A project with many
 * files therefore multiplied the heap: the map, a normalized copy inside the
 * preview bundler, the bundled preview HTML and the WebView's own copy of it.
 * That is what killed the process ("the app closes") once a project grew large.
 *
 * The loader now:
 *  - never descends into build output, VCS or dependency folders,
 *  - never reads binary assets as text,
 *  - skips any single file bigger than [MAX_FILE_BYTES],
 *  - stops at [MAX_TOTAL_BYTES] and [MAX_FILES] so the heap stays bounded.
 */
object ProjectFileLoader {

    const val MAX_FILE_BYTES = 512 * 1024
    const val MAX_TOTAL_BYTES = 24 * 1024 * 1024
    const val MAX_FILES = 1_500

    private val SKIPPED_DIRS = setOf(
        "build", ".git", ".gradle", ".idea", "node_modules", "__pycache__",
        "captures", ".cxx", "intermediates", "outputs", "tmp", "cache"
    )

    private val SKIPPED_EXTENSIONS = setOf(
        "png", "jpg", "jpeg", "webp", "gif", "bmp", "ico", "tiff",
        "ttf", "otf", "woff", "woff2", "eot",
        "mp3", "mp4", "wav", "ogg", "m4a", "webm", "mov", "avi",
        "zip", "rar", "7z", "gz", "tar", "jar", "aar", "apk", "aab", "dex",
        "so", "dylib", "class", "bin", "exe", "dll", "pdf", "jks", "keystore",
        "db", "sqlite", "realm", "hprof"
    )

    fun isSkippedDir(name: String): Boolean = name.lowercase() in SKIPPED_DIRS

    fun isBinaryName(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext.isNotEmpty() && ext in SKIPPED_EXTENSIONS
    }

    data class LoadResult(
        val files: Map<String, String>,
        val loadedBytes: Long,
        val skippedFiles: Int,
        val skippedBytes: Long,
        val truncated: Boolean
    )

    fun load(
        dir: File,
        maxFileBytes: Int = MAX_FILE_BYTES,
        maxTotalBytes: Int = MAX_TOTAL_BYTES,
        maxFiles: Int = MAX_FILES
    ): LoadResult {
        if (!dir.exists() || !dir.isDirectory) {
            return LoadResult(emptyMap(), 0L, 0, 0L, false)
        }

        var skippedFiles = 0
        var skippedBytes = 0L
        var totalBytes = 0L
        var truncated = false

        val collected = mutableListOf<Pair<String, File>>()
        val stack = ArrayDeque<File>()
        stack.addLast(dir)

        while (stack.isNotEmpty()) {
            val current = stack.removeLast()
            val children = current.listFiles() ?: continue
            for (child in children) {
                when {
                    child.isDirectory -> {
                        if (!isSkippedDir(child.name)) stack.addLast(child)
                    }
                    child.isFile -> {
                        if (isBinaryName(child.name)) {
                            skippedFiles++
                            skippedBytes += child.length()
                            continue
                        }
                        val size = child.length()
                        if (size > maxFileBytes) {
                            skippedFiles++
                            skippedBytes += size
                            continue
                        }
                        if (collected.size >= maxFiles || totalBytes + size > maxTotalBytes) {
                            truncated = true
                            skippedFiles++
                            skippedBytes += size
                            continue
                        }
                        totalBytes += size
                        collected += child.relativeTo(dir).invariantSeparatorsPath to child
                    }
                }
            }
        }

        val ordered = collected.sortedBy { (path, _) ->
            when (path) {
                "MainActivity.kt", "app/src/main/java/com/apkgod/nativeapp/MainActivity.kt" -> 0
                "index.html" -> 1
                "build.gradle", "build.gradle.kts" -> 2
                "style.css" -> 3
                "script.js" -> 4
                else -> 5
            }
        }

        val files = LinkedHashMap<String, String>(ordered.size)
        var loadedBytes = 0L
        for ((path, file) in ordered) {
            val text = runCatching { file.readText() }.getOrNull()
            if (text == null) {
                skippedFiles++
                continue
            }
            files[path] = text
            loadedBytes += file.length()
        }

        return LoadResult(
            files = files,
            loadedBytes = loadedBytes,
            skippedFiles = skippedFiles,
            skippedBytes = skippedBytes,
            truncated = truncated
        )
    }
}
