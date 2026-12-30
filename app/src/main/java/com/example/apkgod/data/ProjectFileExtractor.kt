package com.example.apkgod.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

data class ExtractedProjectPayload(
    val files: Map<String, String>,
    val summary: String?,
    val suggestions: List<String>,
    val isTruncated: Boolean = false
)

data class PartialJsonMetadata(
    val looksLikeProjectJson: Boolean,
    val summary: String?,
    val suggestions: List<String>
)

data class StreamingFileProgress(
    val path: String,
    val lineCount: Int,
    val isComplete: Boolean
)

data class StreamingBuildProgress(
    val summary: String? = null,
    val files: List<StreamingFileProgress> = emptyList(),
    val activeFilePath: String? = null,
    val activeLineCount: Int = 0,
    val stageLabel: String = "Thinking..."
) {
    val completedCount: Int get() = files.count { it.isComplete }
}

object ProjectFileExtractor {

    private val NATIVE_ANDROID_PROMPT_REGEX = Regex(
        """\b(native\s+android|android\s+app|android\s+studio|jetpack\s+compose|kotlin|composable|mainactivity|androidmanifest|build\.gradle|material\s*3\s+android|room\s+database|viewmodel)\b""",
        RegexOption.IGNORE_CASE
    )

    private val WEB_APP_PROMPT_REGEX = Regex(
        """\b(web\s*app|website|webpage|landing\s+page|html5?|css3?|javascript|react|tsx|jsx|tailwind|webview|browser\s+app|spa)\b""",
        RegexOption.IGNORE_CASE
    )

    private val FILE_FENCE_REGEX = Regex("```file:([^\\r\\n]+)\\r?\\n([\\s\\S]*?)```")

    private val LABELED_CODE_BLOCK_REGEX = Regex(
        """(?:^|\n)\s*(?:[-*•]\s*|\d+\.\s*)?(?:#{1,4}\s*|\*\*|__|`|(?:File|Path)\s*:\s*)?([A-Za-z0-9_./-]+\.(?:kt|java|xml|kts|gradle|properties|toml|html|css|js|mjs|ts|tsx|jsx|json|pro))(?:\*\*|__|`)?\s*:?\s*\r?\n```[a-zA-Z0-9_-]*\s*\r?\n([\s\S]*?)```"""
    )

    private val ANY_CODE_FENCE_REGEX = Regex("```([a-zA-Z0-9_-]*)\\s*\\r?\\n([\\s\\S]*?)```")

    private val NEW_APP_REQUEST_REGEX = Regex(
        """\b(build|create|generate|make|design|develop|scaffold|write)\s+(?:me\s+|us\s+)?(?:a|an|new|brand\s+new|another|complete|full|simple|modern|custom|native|fresh)\b|\b(?:build|create|generate|make|scaffold|write)\s+(?:[a-z0-9-]+\s+){0,3}(?:app|application|website|webpage|game|calculator|dashboard|tracker|timer|converter|planner|chat|studio|clone|tool)\b""",
        RegexOption.IGNORE_CASE
    )

    private val EDIT_EXISTING_REQUEST_REGEX = Regex(
        """\b(update|modify|edit|fix|debug|refactor|rename|change|tweak|improve|adjust|replace|remove|delete|polish|add\s+(?:a|an|the|this|dark\s+mode|search|filter|button|screen|tab|feature|setting|animation|chart|export|toggle))\b""",
        RegexOption.IGNORE_CASE
    )

    fun isNewAppRequest(
        userPrompt: String,
        currentFiles: Map<String, String>
    ): Boolean {
        val clean = userPrompt.trim()
        if (clean.isEmpty()) return false
        if (currentFiles.isEmpty()) return true
        val asksForNew = NEW_APP_REQUEST_REGEX.containsMatchIn(clean)
        val explicitlyStartsFresh = Regex(
            """\b(from\s+scratch|brand\s+new|new\s+app|new\s+project|different\s+app|instead\s+of|start\s+over)\b""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(clean)
        if (explicitlyStartsFresh) return true
        val mentionsEditExisting = EDIT_EXISTING_REQUEST_REGEX.containsMatchIn(clean) &&
            Regex("""\b(this|current|existing|above|previous|the\s+app|notepad|counter)\b""", RegexOption.IGNORE_CASE)
                .containsMatchIn(clean)
        return asksForNew && !mentionsEditExisting
    }

    fun isEditExistingRequest(userPrompt: String): Boolean {
        val clean = userPrompt.trim()
        if (clean.isEmpty()) return false
        val explicitlyStartsFresh = Regex(
            """\b(from\s+scratch|brand\s+new|new\s+app|new\s+project|different\s+app|instead\s+of|start\s+over)\b""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(clean)
        return !explicitlyStartsFresh && EDIT_EXISTING_REQUEST_REGEX.containsMatchIn(clean)
    }

    fun inferProjectTargetType(
        userPrompt: String,
        currentTarget: ProjectTargetType,
        currentFiles: Map<String, String>
    ): ProjectTargetType {
        val clean = userPrompt.trim()
        val mentionsNative = NATIVE_ANDROID_PROMPT_REGEX.containsMatchIn(clean)
        val mentionsWeb = WEB_APP_PROMPT_REGEX.containsMatchIn(clean)

        return when {
            mentionsNative && !mentionsWeb -> ProjectTargetType.NATIVE_ANDROID
            mentionsWeb && !mentionsNative -> ProjectTargetType.WEB_APP
            currentFiles.isNotEmpty() && ApkBuilder.isNativeAndroidProject(currentFiles) && !mentionsWeb ->
                ProjectTargetType.NATIVE_ANDROID
            else -> currentTarget
        }
    }

    fun extractProjectFiles(
        response: String,
        preferNativeAndroid: Boolean = false,
        fallbackAppName: String? = null
    ): Map<String, String>? {
        val payload = extractDetailed(response, preferNativeAndroid) ?: return null
        val normalized = normalizeExtractedFiles(payload.files, preferNativeAndroid, fallbackAppName)
        return normalized.takeIf { it.isNotEmpty() }
    }

    /**
     * Merges [extractedFiles] with [currentFiles] for incremental edits so single-file updates
     * (e.g. only `script.js`, `style.css`, or a secondary `.kt` file) do not wipe out the rest
     * of the app and break Live Preview. Full-project responses and fresh-app requests replace.
     */
    fun mergeExtractedFiles(
        currentFiles: Map<String, String>,
        extractedFiles: Map<String, String>,
        isFreshAppRequest: Boolean
    ): Map<String, String> {
        if (isFreshAppRequest || currentFiles.isEmpty() || extractedFiles.isEmpty()) {
            return extractedFiles
        }
        val currentIsNative = ApkBuilder.isNativeAndroidProject(currentFiles)
        val extractedHasWebEntry = extractedFiles.keys.any { raw ->
            val clean = raw.trimStart('/')
            (!clean.contains("/assets/", ignoreCase = true) && (
                clean.equals("index.html", ignoreCase = true) ||
                    clean.endsWith("/index.html", ignoreCase = true)
                )) ||
                clean.endsWith(".tsx", ignoreCase = true) ||
                clean.endsWith(".jsx", ignoreCase = true)
        }
        val extractedHasNativeEntry = extractedFiles.keys.any {
            it.endsWith("MainActivity.kt", ignoreCase = true) ||
                it.endsWith("MainActivity.java", ignoreCase = true)
        } && extractedFiles.keys.any { it.endsWith("AndroidManifest.xml", ignoreCase = true) }

        val extractedIsNative = ApkBuilder.isNativeAndroidProject(extractedFiles)
        val targetSwitched = (currentIsNative && extractedHasWebEntry && !extractedIsNative) ||
            (!currentIsNative && extractedHasNativeEntry)
        val isCompleteProject = targetSwitched ||
            (currentIsNative && extractedHasNativeEntry && extractedFiles.size >= 3)

        if (isCompleteProject) {
            return extractedFiles
        }

        val merged = LinkedHashMap<String, String>(currentFiles)
        val singleMainActivityUpdate = extractedFiles.keys.count {
            it.equals("MainActivity.kt", ignoreCase = true) || it.endsWith("/MainActivity.kt", ignoreCase = true)
        } == 1
        extractedFiles.forEach { (path, content) ->
            // Skip auto-synthesized placeholder scaffolds when merging a partial edit into an existing native app,
            // while always preserving explicit user/AI edits to real manifest, strings, or Gradle files.
            val isAutoScaffold = currentIsNative &&
                extractedFiles.size <= 4 &&
                merged.keys.any { it.equals(path, ignoreCase = true) } &&
                when {
                    path.endsWith("strings.xml", ignoreCase = true) ->
                        content.lines().size <= 4 && content.contains("<string name=\"app_name\">")
                    path.endsWith("AndroidManifest.xml", ignoreCase = true) ->
                        content.contains("android:theme=\"@android:style/Theme.Material.NoActionBar\"") &&
                            !content.contains("uses-permission") &&
                            !content.contains("service") &&
                            !content.contains("provider")
                    path.equals("app/build.gradle.kts", ignoreCase = true) ->
                        content.contains("androidx.compose:compose-bom:2024.10.00") &&
                            content.contains("androidx.core:core-ktx:1.15.0") &&
                            content.contains("androidx.appcompat:appcompat:1.7.0")
                    else -> false
                }
            if (!isAutoScaffold) {
                val existingKey = merged.keys.firstOrNull { it.equals(path, ignoreCase = true) }
                if (existingKey != null && existingKey != path) {
                    merged.remove(existingKey)
                }
                if (singleMainActivityUpdate &&
                    (path.equals("MainActivity.kt", ignoreCase = true) || path.endsWith("/MainActivity.kt", ignoreCase = true))
                ) {
                    merged.keys
                        .filter {
                            !it.equals(path, ignoreCase = true) &&
                                (it.equals("MainActivity.kt", ignoreCase = true) || it.endsWith("/MainActivity.kt", ignoreCase = true))
                        }
                        .toList()
                        .forEach { merged.remove(it) }
                }
                merged[path] = content
            }
        }
        return merged
    }

    fun extractDetailed(
        response: String,
        preferNativeAndroid: Boolean = false
    ): ExtractedProjectPayload? {
        val clean = response.trim()
        if (clean.isBlank()) return null

        // 1. Strict JSON object (and sanitized newline JSON fallback)
        extractFromJson(clean)?.let { return it }

        // 2. ```file:path fenced blocks
        val fileFenceMatches = FILE_FENCE_REGEX.findAll(clean).toList()
        if (fileFenceMatches.isNotEmpty()) {
            val map = linkedMapOf<String, String>()
            fileFenceMatches.forEach { match ->
                val path = match.groupValues[1].trim().trimStart('/')
                val body = match.groupValues[2].trimEnd()
                if (path.isNotBlank()) {
                    map[path] = body
                }
            }
            if (map.isNotEmpty()) {
                val prose = clean.replace(FILE_FENCE_REGEX, "").trim().takeIf { it.isNotBlank() }
                return ExtractedProjectPayload(
                    files = map,
                    summary = prose,
                    suggestions = emptyList()
                )
            }
        }

        // 3. Markdown file-path headers directly above fenced code blocks
        val labeledMatches = LABELED_CODE_BLOCK_REGEX.findAll(clean).toList()
        if (labeledMatches.isNotEmpty()) {
            val map = linkedMapOf<String, String>()
            labeledMatches.forEach { match ->
                val path = match.groupValues[1].trim().trimStart('/')
                val body = match.groupValues[2].trimEnd()
                if (path.isNotBlank() && body.isNotBlank()) {
                    map[path] = body
                }
            }
            if (map.isNotEmpty()) {
                return ExtractedProjectPayload(
                    files = map,
                    summary = clean.substringBefore("```").trim().takeIf { it.isNotBlank() && it.length <= 600 },
                    suggestions = emptyList()
                )
            }
        }

        // 4. Unlabeled fenced Kotlin / Android XML / Gradle code blocks
        extractFromUnlabeledAndroidFences(clean, preferNativeAndroid)?.let { return it }

        // 4b. Unlabeled fenced Web (HTML / CSS / JS / TSX / JSX) code blocks
        extractFromUnlabeledWebFences(clean)?.let { return it }

        // 5. Fallback HTML block
        val htmlBlock = extractHtmlBlock(clean)
        if (!htmlBlock.isNullOrBlank()) {
            return ExtractedProjectPayload(
                files = linkedMapOf("index.html" to htmlBlock),
                summary = null,
                suggestions = emptyList()
            )
        }

        // 6. Legacy fallback for code-like raw block with HTML clues
        if (clean.startsWith("```") || (clean.startsWith("{") && clean.endsWith("}"))) {
            val withoutCodeFences = clean.replace(Regex("```[a-zA-Z]*"), "").replace("```", "").trim()
            val hasHtmlClues = withoutCodeFences.contains("<html", ignoreCase = true) ||
                withoutCodeFences.contains("function ", ignoreCase = true) ||
                withoutCodeFences.contains("<!DOCTYPE", ignoreCase = true)
            if (hasHtmlClues) {
                return ExtractedProjectPayload(
                    files = linkedMapOf("index.html" to withoutCodeFences),
                    summary = null,
                    suggestions = emptyList()
                )
            }
        }

        return null
    }

    private fun extractFromJson(clean: String): ExtractedProjectPayload? {
        val jsonCandidate = extractJsonObject(clean)
        val attempts = buildList {
            if (jsonCandidate.isNotBlank()) {
                add(jsonCandidate)
                add(sanitizeUnescapedJsonControlChars(jsonCandidate))
                add(stripTrailingCommas(sanitizeUnescapedJsonControlChars(jsonCandidate)))
            }
        }.distinct()
        for (candidate in attempts) {
            val parsed = runCatching {
                val root = AppJson.parseToJsonElement(candidate) as? JsonObject ?: return@runCatching null
                val map = linkedMapOf<String, String>()
                val filesElement = root["files"]
                when (filesElement) {
                    is JsonArray -> {
                        filesElement.forEach { el ->
                            val item = el as? JsonObject ?: return@forEach
                            val path = item.optCleanString("path").trim().trimStart('/')
                            if (path.isNotEmpty() && item.containsKey("content")) {
                                map[path] = item.optCleanString("content")
                            }
                        }
                    }
                    is JsonObject -> {
                        filesElement.forEach { (rawKey, rawVal) ->
                            val path = rawKey.trim().trimStart('/')
                            if (path.isNotEmpty()) {
                                when (rawVal) {
                                    is JsonObject -> {
                                        if (rawVal.containsKey("content")) {
                                            map[path] = rawVal.optCleanString("content")
                                        }
                                    }
                                    else -> {
                                        val content = runCatching { rawVal.jsonPrimitive.content }.getOrNull()
                                        if (content != null) {
                                            map[path] = content
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> return@runCatching null
                }
                if (map.isEmpty()) return@runCatching null
                val explicitSummary = root["summary"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotBlank() }
                val suggestionsList = mutableListOf<String>()
                (root["suggestions"] as? JsonArray)?.forEach { item ->
                    val s = runCatching { item.jsonPrimitive.content.trim() }.getOrDefault("")
                    if (s.isNotEmpty()) suggestionsList.add(s)
                }
                ExtractedProjectPayload(
                    files = map,
                    summary = explicitSummary,
                    suggestions = suggestionsList,
                    isTruncated = false
                )
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return extractPartialFilesFromJson(clean)
    }

    internal fun extractPartialMetadata(raw: String): PartialJsonMetadata {
        val stripped = stripJsonFencePrefix(raw)
        val startsLikeJson = stripped.startsWith("{") ||
            Regex("""\{\s*"(?:summary|suggestions|files)"\s*:""").containsMatchIn(stripped)
        val hasFilesKey = Regex(""""files"\s*:\s*\[""").containsMatchIn(stripped)
        if (!startsLikeJson || !hasFilesKey) {
            return PartialJsonMetadata(
                looksLikeProjectJson = false,
                summary = null,
                suggestions = emptyList()
            )
        }
        val summary = readTopLevelJsonStringField(stripped, "summary")?.trim()?.takeIf { it.isNotBlank() }
        val suggestions = readTopLevelJsonStringArray(stripped, "suggestions")
        return PartialJsonMetadata(
            looksLikeProjectJson = true,
            summary = summary,
            suggestions = suggestions
        )
    }

    fun extractStreamingProgress(raw: String): StreamingBuildProgress {
        if (raw.isBlank()) {
            return StreamingBuildProgress(stageLabel = "Connecting to AI...")
        }
        val stripped = stripJsonFencePrefix(raw)
        val looksLikeJson = stripped.startsWith("{") ||
            Regex("""\{\s*"(?:summary|suggestions|files)"\s*:""").containsMatchIn(stripped)
        if (looksLikeJson) {
            return extractStreamingJsonProgress(stripped)
        }
        return extractStreamingFenceProgress(raw)
    }

    private fun extractStreamingJsonProgress(stripped: String): StreamingBuildProgress {
        val summary = (readTopLevelJsonStringField(stripped, "summary")
            ?: readPartialTopLevelJsonStringField(stripped, "summary"))
            ?.trim()
            ?.takeIf { it.isNotBlank() }

        val filesList = mutableListOf<StreamingFileProgress>()
        val seenPaths = linkedSetOf<String>()
        var activePath: String? = null
        var activeLines = 0
        var sawFilesArrayClose = false

        val filesMatch = Regex(""""files"\s*:\s*\[""").find(stripped)
        if (filesMatch != null) {
            var i = filesMatch.range.last + 1
            while (i < stripped.length) {
                i = skipJsonWhitespaceAndCommas(stripped, i)
                if (i >= stripped.length) break
                if (stripped[i] == ']') {
                    sawFilesArrayClose = true
                    break
                }
                if (stripped[i] != '{') break

                val parsedObj = readFileEntryObject(stripped, i)
                if (parsedObj == null) {
                    val tail = stripped.substring(i)
                    val partialPath = (readTopLevelJsonStringField(tail, "path")
                        ?: readPartialTopLevelJsonStringField(tail, "path"))
                        ?.trim()
                        ?.trimStart('/')
                        ?.takeIf { it.isNotBlank() }
                    val partialContent = readTopLevelJsonStringField(tail, "content")
                        ?: readPartialTopLevelJsonStringField(tail, "content")
                    if (partialPath != null) {
                        val lines = if (partialContent.isNullOrEmpty()) 0 else countLines(partialContent)
                        activePath = partialPath
                        activeLines = lines
                        if (seenPaths.add(partialPath)) {
                            filesList.add(
                                StreamingFileProgress(
                                    path = partialPath,
                                    lineCount = lines,
                                    isComplete = false
                                )
                            )
                        }
                    }
                    break
                }

                val (nextIndex, path, content) = parsedObj
                val cleanPath = path?.trim()?.trimStart('/')
                if (!cleanPath.isNullOrBlank() && content != null && seenPaths.add(cleanPath)) {
                    filesList.add(
                        StreamingFileProgress(
                            path = cleanPath,
                            lineCount = countLines(content),
                            isComplete = true
                        )
                    )
                }
                i = nextIndex
            }
        }

        val stage = when {
            sawFilesArrayClose -> "Finalizing project"
            activePath != null -> "Writing ${activePath.substringAfterLast('/')}"
            filesList.isNotEmpty() -> "Writing project files"
            !summary.isNullOrBlank() -> "Planning architecture"
            else -> "Drafting response"
        }
        return StreamingBuildProgress(
            summary = summary,
            files = filesList,
            activeFilePath = activePath,
            activeLineCount = activeLines,
            stageLabel = stage
        )
    }

    private fun extractStreamingFenceProgress(raw: String): StreamingBuildProgress {
        val clean = raw.trim()
        val filesList = mutableListOf<StreamingFileProgress>()
        val seenPaths = linkedSetOf<String>()
        var lastConsumedEnd = 0

        FILE_FENCE_REGEX.findAll(clean).forEach { match ->
            val path = match.groupValues[1].trim().trimStart('/')
            val body = match.groupValues[2].trimEnd()
            if (path.isNotBlank() && seenPaths.add(path)) {
                filesList.add(StreamingFileProgress(path = path, lineCount = countLines(body), isComplete = true))
            }
            if (match.range.last + 1 > lastConsumedEnd) {
                lastConsumedEnd = match.range.last + 1
            }
        }

        LABELED_CODE_BLOCK_REGEX.findAll(clean).forEach { match ->
            val path = match.groupValues[1].trim().trimStart('/')
            val body = match.groupValues[2].trimEnd()
            if (path.isNotBlank() && seenPaths.add(path)) {
                filesList.add(StreamingFileProgress(path = path, lineCount = countLines(body), isComplete = true))
            }
            if (match.range.last + 1 > lastConsumedEnd) {
                lastConsumedEnd = match.range.last + 1
            }
        }

        var activePath: String? = null
        var activeLines = 0
        val tail = clean.substring(lastConsumedEnd.coerceIn(0, clean.length))
        val openFileFence = Regex("""```file:([^\r\n]+)\r?\n([\s\S]*)$""").find(tail)
        if (openFileFence != null && !openFileFence.groupValues[2].contains("```")) {
            val path = openFileFence.groupValues[1].trim().trimStart('/')
            val body = openFileFence.groupValues[2]
            if (path.isNotBlank() && seenPaths.add(path)) {
                activePath = path
                activeLines = if (body.isEmpty()) 0 else countLines(body)
                filesList.add(StreamingFileProgress(path = path, lineCount = activeLines, isComplete = false))
            }
        }

        val summary = clean.substringBefore("```").trim()
            .takeIf { it.isNotBlank() && !it.startsWith("{") }
            ?.take(280)
        val stage = when {
            activePath != null -> "Writing ${activePath.substringAfterLast('/')}"
            filesList.isNotEmpty() -> "Writing project files"
            !summary.isNullOrBlank() -> "Planning solution"
            else -> "Thinking..."
        }
        return StreamingBuildProgress(
            summary = summary,
            files = filesList,
            activeFilePath = activePath,
            activeLineCount = activeLines,
            stageLabel = stage
        )
    }

    private fun countLines(text: String): Int =
        if (text.isEmpty()) 0 else text.count { it == '\n' } + 1

    private fun readPartialTopLevelJsonStringField(src: String, fieldName: String): String? {
        val match = Regex(""""$fieldName"\s*:\s*"""").find(src) ?: return null
        val quoteStart = match.range.last
        return readPartialJsonString(src, quoteStart)
    }

    private fun readPartialJsonString(src: String, startQuoteIdx: Int): String? {
        if (startQuoteIdx >= src.length || src[startQuoteIdx] != '"') return null
        val sb = StringBuilder()
        var i = startQuoteIdx + 1
        while (i < src.length) {
            val ch = src[i]
            if (ch == '\\') {
                if (i + 1 >= src.length) break
                when (val next = src[i + 1]) {
                    '"' -> sb.append('"')
                    '\\' -> sb.append('\\')
                    '/' -> sb.append('/')
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000C')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'u' -> {
                        if (i + 5 >= src.length) break
                        val code = src.substring(i + 2, i + 6).toIntOrNull(16)
                        if (code != null) sb.append(code.toChar())
                        i += 4
                    }
                    else -> sb.append(next)
                }
                i += 2
            } else if (ch == '"') {
                return sb.toString()
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }

    private fun extractPartialFilesFromJson(raw: String): ExtractedProjectPayload? {
        val stripped = stripJsonFencePrefix(raw)
        val filesMatch = Regex(""""files"\s*:\s*\[""").find(stripped) ?: return null
        val filesStart = filesMatch.range.last + 1
        val map = linkedMapOf<String, String>()
        var i = filesStart
        var sawIncompleteEntry = false
        var sawFilesArrayClose = false

        while (i < stripped.length) {
            i = skipJsonWhitespaceAndCommas(stripped, i)
            if (i >= stripped.length) {
                sawIncompleteEntry = true
                break
            }
            if (stripped[i] == ']') {
                sawFilesArrayClose = true
                break
            }
            if (stripped[i] != '{') {
                sawIncompleteEntry = true
                break
            }
            val parsedObj = readFileEntryObject(stripped, i)
            if (parsedObj == null) {
                sawIncompleteEntry = true
                break
            }
            val (nextIndex, path, content) = parsedObj
            val cleanPath = path?.trim()?.trimStart('/')
            if (!cleanPath.isNullOrBlank() && content != null) {
                map[cleanPath] = content
            }
            i = nextIndex
        }

        if (map.isEmpty()) return null
        val summary = readTopLevelJsonStringField(stripped, "summary")?.trim()?.takeIf { it.isNotBlank() }
        val suggestions = readTopLevelJsonStringArray(stripped, "suggestions")
        val truncated = sawIncompleteEntry || !sawFilesArrayClose || !stripped.trimEnd().endsWith("}")
        return ExtractedProjectPayload(
            files = map,
            summary = summary,
            suggestions = suggestions,
            isTruncated = truncated
        )
    }

    private fun stripJsonFencePrefix(raw: String): String {
        val trimmed = raw.trim()
        val withoutOpenFence = if (trimmed.startsWith("```json", ignoreCase = true)) {
            trimmed.substring(7).trimStart()
        } else if (trimmed.startsWith("```")) {
            trimmed.substring(3).trimStart()
        } else {
            trimmed
        }
        return if (withoutOpenFence.endsWith("```")) {
            withoutOpenFence.dropLast(3).trimEnd()
        } else {
            withoutOpenFence
        }
    }

    private fun readFileEntryObject(src: String, openBraceIdx: Int): Triple<Int, String?, String?>? {
        var i = openBraceIdx + 1
        var path: String? = null
        var content: String? = null
        while (i < src.length) {
            i = skipJsonWhitespaceAndCommas(src, i)
            if (i >= src.length) return null
            if (src[i] == '}') {
                return Triple(i + 1, path, content)
            }
            if (src[i] != '"') return null
            val keyRes = readJsonString(src, i) ?: return null
            val key = keyRes.first
            i = skipJsonWhitespace(src, keyRes.second)
            if (i >= src.length || src[i] != ':') return null
            i = skipJsonWhitespace(src, i + 1)
            if (i >= src.length) return null
            if (src[i] == '"') {
                val valRes = readJsonString(src, i) ?: return null
                when (key) {
                    "path" -> path = valRes.first
                    "content" -> content = valRes.first
                }
                i = valRes.second
            } else {
                val skipIdx = skipJsonScalarOrNested(src, i) ?: return null
                i = skipIdx
            }
        }
        return null
    }

    private fun readTopLevelJsonStringField(src: String, fieldName: String): String? {
        val match = Regex(""""$fieldName"\s*:\s*"""").find(src) ?: return null
        val quoteStart = match.range.last
        return readJsonString(src, quoteStart)?.first
    }

    private fun readTopLevelJsonStringArray(src: String, fieldName: String): List<String> {
        val match = Regex(""""$fieldName"\s*:\s*\[""").find(src) ?: return emptyList()
        var i = match.range.last + 1
        val result = mutableListOf<String>()
        while (i < src.length) {
            i = skipJsonWhitespaceAndCommas(src, i)
            if (i >= src.length || src[i] == ']') break
            if (src[i] != '"') break
            val itemRes = readJsonString(src, i) ?: break
            val clean = itemRes.first.trim()
            if (clean.isNotEmpty()) result.add(clean)
            i = itemRes.second
        }
        return result
    }

    private fun readJsonString(src: String, startQuoteIdx: Int): Pair<String, Int>? {
        if (startQuoteIdx >= src.length || src[startQuoteIdx] != '"') return null
        val sb = StringBuilder()
        var i = startQuoteIdx + 1
        while (i < src.length) {
            val ch = src[i]
            if (ch == '\\') {
                if (i + 1 >= src.length) return null
                val next = src[i + 1]
                when (next) {
                    '"' -> sb.append('"')
                    '\\' -> sb.append('\\')
                    '/' -> sb.append('/')
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000C')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'u' -> {
                        if (i + 5 >= src.length) return null
                        val hex = src.substring(i + 2, i + 6)
                        val code = hex.toIntOrNull(16)
                        if (code != null) {
                            sb.append(code.toChar())
                            i += 4
                        } else {
                            sb.append("\\u").append(hex)
                            i += 4
                        }
                    }
                    else -> sb.append(next)
                }
                i += 2
            } else if (ch == '"') {
                return sb.toString() to (i + 1)
            } else {
                sb.append(ch)
                i++
            }
        }
        return null
    }

    private fun skipJsonWhitespace(src: String, start: Int): Int {
        var i = start
        while (i < src.length && src[i].isWhitespace()) i++
        return i
    }

    private fun skipJsonWhitespaceAndCommas(src: String, start: Int): Int {
        var i = start
        while (i < src.length && (src[i].isWhitespace() || src[i] == ',')) i++
        return i
    }

    private fun skipJsonScalarOrNested(src: String, start: Int): Int? {
        var i = start
        val first = src[i]
        if (first == '{' || first == '[') {
            var depth = 0
            var inStr = false
            var escaped = false
            while (i < src.length) {
                val c = src[i]
                if (inStr) {
                    if (escaped) escaped = false
                    else if (c == '\\') escaped = true
                    else if (c == '"') inStr = false
                } else {
                    when (c) {
                        '"' -> inStr = true
                        '{', '[' -> depth++
                        '}', ']' -> {
                            depth--
                            if (depth == 0) return i + 1
                        }
                    }
                }
                i++
            }
            return null
        }
        while (i < src.length && src[i] != ',' && src[i] != '}' && src[i] != ']' && !src[i].isWhitespace()) {
            i++
        }
        return i
    }

    private fun stripTrailingCommas(input: String): String {
        val sb = StringBuilder(input.length)
        var inString = false
        var escaped = false
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (inString) {
                sb.append(ch)
                if (escaped) escaped = false
                else if (ch == '\\') escaped = true
                else if (ch == '"') inString = false
            } else {
                if (ch == '"') {
                    inString = true
                    sb.append(ch)
                } else if (ch == ',') {
                    val nextIdx = skipJsonWhitespace(input, i + 1)
                    if (nextIdx < input.length && (input[nextIdx] == '}' || input[nextIdx] == ']')) {
                        // Drop trailing comma before closing bracket/brace
                    } else {
                        sb.append(ch)
                    }
                } else {
                    sb.append(ch)
                }
            }
            i++
        }
        return sb.toString()
    }

    private fun extractFromUnlabeledAndroidFences(
        clean: String,
        preferNativeAndroid: Boolean
    ): ExtractedProjectPayload? {
        val blocks = ANY_CODE_FENCE_REGEX.findAll(clean).toList()
        if (blocks.isEmpty()) return null

        val map = linkedMapOf<String, String>()
        var extraKtIndex = 1

        blocks.forEach { match ->
            val lang = match.groupValues[1].trim().lowercase()
            val body = match.groupValues[2].trim()
            if (body.isBlank()) return@forEach

            val firstLinePath = body.lineSequence().firstOrNull()?.let { firstLine ->
                Regex("""^(?://|#|<!--)\s*([A-Za-z0-9_./-]+\.(?:kt|java|xml|kts|gradle|properties|pro))""")
                    .find(firstLine.trim())
                    ?.groupValues?.getOrNull(1)
            }

            if (!firstLinePath.isNullOrBlank()) {
                map[firstLinePath.trimStart('/')] = body
                return@forEach
            }

            val looksLikeKotlinAndroid = lang in setOf("kotlin", "kt") ||
                body.contains("@Composable") ||
                body.contains("ComponentActivity") ||
                body.contains("AppCompatActivity") ||
                body.contains("import androidx.")

            val looksLikeGradle = lang in setOf("gradle", "kts", "groovy") ||
                body.contains("id(\"com.android.application\")") ||
                body.contains("android {") && body.contains("dependencies {") ||
                body.contains("include(\":app\")")

            val looksLikeAndroidXml = (lang == "xml" || body.startsWith("<")) &&
                (body.contains("<manifest") || body.contains("<resources") || body.contains("schemas.android.com/apk/res/android"))

            when {
                looksLikeKotlinAndroid -> {
                    val pkg = Regex("""^\s*package\s+([a-zA-Z0-9_.]+)""", RegexOption.MULTILINE)
                        .find(body)?.groupValues?.getOrNull(1)
                        ?.takeIf { it.isNotBlank() } ?: "com.apkgod.nativeapp"
                    val pkgPath = pkg.replace('.', '/')
                    val classMatch = Regex("""class\s+([A-Z][A-Za-z0-9_]*)""").find(body)?.groupValues?.getOrNull(1)
                    val fileName = when {
                        classMatch != null -> "$classMatch.kt"
                        extraKtIndex == 1 && (preferNativeAndroid || body.contains("setContent")) -> "MainActivity.kt"
                        else -> "Screen${extraKtIndex++}.kt"
                    }
                    val targetPath = "app/src/main/java/$pkgPath/$fileName"
                    if (!map.containsKey(targetPath)) {
                        map[targetPath] = body
                    }
                }
                looksLikeGradle -> {
                    val path = when {
                        body.contains("include(\":app\")") || body.contains("include(':app')") -> "settings.gradle.kts"
                        body.contains("apply false") -> "build.gradle.kts"
                        else -> "app/build.gradle.kts"
                    }
                    if (!map.containsKey(path)) map[path] = body
                }
                looksLikeAndroidXml -> {
                    val path = when {
                        body.contains("<manifest") -> "app/src/main/AndroidManifest.xml"
                        body.contains("<resources") -> "app/src/main/res/values/strings.xml"
                        else -> "app/src/main/res/layout/activity_main.xml"
                    }
                    if (!map.containsKey(path)) map[path] = body
                }
            }
        }

        val hasNativeFiles = map.keys.any {
            it.endsWith(".kt", ignoreCase = true) ||
                it.endsWith(".java", ignoreCase = true) ||
                it.endsWith("AndroidManifest.xml", ignoreCase = true)
        }
        if (!hasNativeFiles) return null

        val proseBeforeFence = clean.substringBefore("```").trim().takeIf { it.isNotBlank() && it.length <= 600 }
        return ExtractedProjectPayload(
            files = map,
            summary = proseBeforeFence,
            suggestions = emptyList()
        )
    }

    private fun extractFromUnlabeledWebFences(clean: String): ExtractedProjectPayload? {
        val blocks = ANY_CODE_FENCE_REGEX.findAll(clean).toList()
        if (blocks.isEmpty()) return null

        val map = linkedMapOf<String, String>()
        var extraHtml = 2
        var extraCss = 2
        var extraJs = 2
        var extraTsx = 2

        blocks.forEach { match ->
            val lang = match.groupValues[1].trim().lowercase()
            val body = match.groupValues[2].trim()
            if (body.isBlank()) return@forEach

            val firstLinePath = body.lineSequence().firstOrNull()?.let { firstLine ->
                Regex("""^(?://|/\*|<!--)\s*([A-Za-z0-9_./-]+\.(?:html?|css|mjs|js|tsx|jsx|ts|json|svg))""")
                    .find(firstLine.trim())
                    ?.groupValues?.getOrNull(1)
            }
            if (!firstLinePath.isNullOrBlank()) {
                val normalized = firstLinePath.trimStart('/')
                if (!map.containsKey(normalized)) {
                    map[normalized] = body
                }
                return@forEach
            }

            val targetPath = when {
                lang in setOf("html", "htm") ||
                    body.contains("<!DOCTYPE html", ignoreCase = true) ||
                    body.contains("<html", ignoreCase = true) -> {
                    if (!map.containsKey("index.html")) "index.html" else "page${extraHtml++}.html"
                }
                lang == "css" -> {
                    if (!map.containsKey("style.css")) "style.css" else "style${extraCss++}.css"
                }
                lang in setOf("js", "javascript", "mjs") -> {
                    if (!map.containsKey("script.js")) "script.js" else "script${extraJs++}.js"
                }
                lang in setOf("tsx", "jsx") -> {
                    if (!map.containsKey("src/App.$lang")) "src/App.$lang" else "src/Component${extraTsx++}.$lang"
                }
                lang == "json" && body.contains("\"dependencies\"") -> {
                    if (!map.containsKey("package.json")) "package.json" else null
                }
                else -> null
            }

            if (targetPath != null && !map.containsKey(targetPath)) {
                map[targetPath] = body
            }
        }

        val hasWebFiles = map.keys.any { path ->
            val lower = path.lowercase()
            lower.endsWith(".html") ||
                lower.endsWith(".htm") ||
                lower.endsWith(".css") ||
                lower.endsWith(".js") ||
                lower.endsWith(".mjs") ||
                lower.endsWith(".tsx") ||
                lower.endsWith(".jsx")
        }
        if (!hasWebFiles) return null

        val proseBeforeFence = clean.substringBefore("```").trim().takeIf { it.isNotBlank() && it.length <= 600 }
        return ExtractedProjectPayload(
            files = map,
            summary = proseBeforeFence,
            suggestions = emptyList()
        )
    }

    internal fun normalizeExtractedFiles(
        rawFiles: Map<String, String>,
        preferNativeAndroid: Boolean,
        fallbackAppName: String? = null
    ): Map<String, String> {
        if (rawFiles.isEmpty()) return rawFiles
        val cleaned = linkedMapOf<String, String>()
        rawFiles.forEach { (k, v) ->
            val path = k.trim().trimStart('/').replace('\\', '/')
            if (path.isNotBlank()) {
                cleaned[path] = v
            }
        }

        val hasKtOrJava = cleaned.keys.any {
            it.endsWith(".kt", ignoreCase = true) || it.endsWith(".java", ignoreCase = true)
        }
        val hasManifest = cleaned.keys.any { it.endsWith("AndroidManifest.xml", ignoreCase = true) }
        val usesWebViewAssets = cleaned.values.any { it.contains("file:///android_asset/", ignoreCase = true) }

        if ((hasKtOrJava || (preferNativeAndroid && hasManifest)) && !usesWebViewAssets) {
            // Strip stray web files if a Native Android response accidentally included boilerplate index.html
            cleaned.remove("index.html")
            cleaned.remove("style.css")
            cleaned.remove("script.js")

            // Ensure essential Native Android scaffold files exist so compilation, diagnostics & export succeed
            val hasStringsXml = cleaned.keys.any { it.endsWith("strings.xml", ignoreCase = true) }
            if (!hasStringsXml) {
                val resolvedLabel = fallbackAppName?.trim()?.takeIf { it.isNotBlank() }
                    ?: deriveAppNameFromPackage(ApkBuilder.detectMainActivityPackage(cleaned))
                    ?: "Android App"
                val escapedLabel = resolvedLabel
                    .replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                cleaned["app/src/main/res/values/strings.xml"] = """
                    <resources>
                        <string name="app_name">$escapedLabel</string>
                    </resources>
                """.trimIndent()
            }
            if (!hasManifest) {
                cleaned["app/src/main/AndroidManifest.xml"] = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                        <application
                            android:allowBackup="true"
                            android:label="@string/app_name"
                            android:supportsRtl="true"
                            android:theme="@android:style/Theme.Material.NoActionBar">
                            <activity
                                android:name=".MainActivity"
                                android:exported="true">
                                <intent-filter>
                                    <action android:name="android.intent.action.MAIN" />
                                    <category android:name="android.intent.category.LAUNCHER" />
                                </intent-filter>
                            </activity>
                        </application>
                    </manifest>
                """.trimIndent()
            }
            val hasAppGradle = cleaned.keys.any {
                it.equals("app/build.gradle.kts", ignoreCase = true) || it.equals("app/build.gradle", ignoreCase = true)
            }
            if (!hasAppGradle) {
                val detectedPkg = ApkBuilder.detectMainActivityPackage(cleaned)
                val safePkg = ApkBuilder.sanitizePackageId(detectedPkg, nativeProject = true)
                cleaned["app/build.gradle.kts"] = """
                    plugins {
                        id("com.android.application")
                        id("org.jetbrains.kotlin.android")
                        id("org.jetbrains.kotlin.plugin.compose")
                    }

                    android {
                        namespace = "$safePkg"
                        compileSdk = 35

                        defaultConfig {
                            applicationId = "$safePkg"
                            minSdk = 24
                            targetSdk = 35
                            versionCode = 1
                            versionName = "1.0"
                        }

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
                    }
                """.trimIndent()
            }
        }

        return cleaned
    }

    private fun deriveAppNameFromPackage(pkg: String): String? {
        val last = pkg.substringAfterLast('.').trim()
        if (last.isBlank() || last.equals("nativeapp", ignoreCase = true) || last.equals("webapp", ignoreCase = true) || last.equals("app", ignoreCase = true)) {
            return null
        }
        return last
            .replace(Regex("([a-z])([A-Z])"), "$1 $2")
            .replace('_', ' ')
            .replaceFirstChar { it.uppercaseChar() }
    }

    internal fun extractJsonObject(raw: String): String {
        val clean = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val start = clean.indexOf('{')
        val end = clean.lastIndexOf('}')
        return if (start != -1 && end > start) clean.substring(start, end + 1) else ""
    }

    internal fun extractHtmlBlock(response: String): String? {
        val htmlRegex = "```html\\s*([\\s\\S]*?)```".toRegex(RegexOption.IGNORE_CASE)
        val match = htmlRegex.find(response)
        if (match != null && match.groupValues.size > 1) {
            val extracted = match.groupValues[1].trim()
            if (extracted.isNotEmpty()) return extracted
        }
        val genericRegex = "```\\s*([\\s\\S]*?)```".toRegex()
        val genericMatch = genericRegex.find(response)
        if (genericMatch != null && genericMatch.groupValues.size > 1) {
            val code = genericMatch.groupValues[1].trim()
            if (code.contains("<!DOCTYPE html", ignoreCase = true) || code.contains("<html", ignoreCase = true)) {
                return code
            }
        }
        val trimmed = response.trim()
        if (trimmed.startsWith("<!DOCTYPE html", ignoreCase = true) || trimmed.startsWith("<html", ignoreCase = true)) {
            return trimmed
        }
        return null
    }

    private fun sanitizeUnescapedJsonControlChars(input: String): String {
        val sb = StringBuilder(input.length + 32)
        var inString = false
        var escaped = false
        for (ch in input) {
            if (!inString) {
                if (ch == '"') inString = true
                sb.append(ch)
            } else {
                if (escaped) {
                    sb.append(ch)
                    escaped = false
                } else {
                    when (ch) {
                        '\\' -> {
                            sb.append(ch)
                            escaped = true
                        }
                        '"' -> {
                            inString = false
                            sb.append(ch)
                        }
                        '\n' -> sb.append("\\n")
                        '\r' -> sb.append("\\r")
                        '\t' -> sb.append("\\t")
                        else -> sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }
}
