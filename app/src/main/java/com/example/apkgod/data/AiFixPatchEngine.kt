package com.example.apkgod.data

import com.example.apkgod.viewmodel.ConsoleLogEntry
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlin.math.max
import kotlin.math.min

enum class DiffLineKind {
    UNCHANGED,
    ADDED,
    REMOVED
}

data class DiffLine(
    val kind: DiffLineKind,
    val lineNumber: Int,
    val text: String
)

data class AiPatchFileChange(
    val path: String,
    val isNewFile: Boolean,
    val beforeContent: String?,
    val afterContent: String,
    val addedLines: Int,
    val removedLines: Int,
    val diffLines: List<DiffLine>
)

data class AiFixProposal(
    val id: Long,
    val title: String,
    val targetLabel: String,
    val rootCause: String,
    val summary: String,
    val patchFiles: List<AiPatchFileChange>,
    val fullMergedFiles: Map<String, String>,
    val modelUsed: String,
    val durationMs: Long
) {
    val totalAddedLines: Int get() = patchFiles.sumOf { it.addedLines }
    val totalRemovedLines: Int get() = patchFiles.sumOf { it.removedLines }
}

sealed interface AiFixUiState {
    data object Idle : AiFixUiState
    data class Analyzing(
        val title: String,
        val targetSummary: String,
        val issueCount: Int,
        val progressPercent: Int = 1,
        val stageLabel: String = "Preparing analysis…",
        val receivedChars: Int = 0,
        val estimatedTokens: Int = 0
    ) : AiFixUiState
    data class Ready(val proposal: AiFixProposal) : AiFixUiState
    data class Applied(
        val title: String,
        val patchedFilePaths: List<String>,
        val remainingErrors: Int,
        val remainingWarnings: Int,
        val canUndo: Boolean
    ) : AiFixUiState
    data class Error(
        val title: String,
        val message: String,
        val needsApiKey: Boolean = false
    ) : AiFixUiState
}

/**
 * Computes strictly monotonic, real-data-driven progress percentages (1..100)
 * from actual pipeline milestones and streamed character counts. Never uses fake timers.
 */
object AiProgressCalculator {
    const val STAGE_PARSING_LOGS = 5
    const val STAGE_BUILDING_PROMPT = 10
    const val STAGE_CONNECTING_PROVIDER = 16
    const val STAGE_STREAM_START = 20
    const val STAGE_STREAM_MAX = 88
    const val STAGE_PARSING_RESPONSE = 92
    const val STAGE_APPLYING_AND_CHECKING = 97
    const val STAGE_COMPLETE = 100

    fun estimateExpectedChars(sourceFilesCharCount: Int, minChars: Int = 1200, maxChars: Int = 14000): Int =
        sourceFilesCharCount.coerceIn(minChars, maxChars)

    fun streamingPercent(
        receivedChars: Int,
        expectedChars: Int,
        currentPercent: Int = STAGE_STREAM_START
    ): Int {
        if (receivedChars <= 0) return currentPercent.coerceIn(1, STAGE_STREAM_MAX)
        val safeExpected = expectedChars.coerceAtLeast(400).toDouble()
        val ratio = receivedChars.toDouble() / safeExpected
        // Asymptotic real-bytes curve: advances briskly with real tokens and approaches 88%
        // without hitting 100% until the response stream actually ends and parses cleanly.
        val curve = 1.0 - kotlin.math.exp(-ratio * 1.65)
        val computed = (STAGE_STREAM_START + (curve * (STAGE_STREAM_MAX - STAGE_STREAM_START)).toInt())
            .coerceIn(STAGE_STREAM_START, STAGE_STREAM_MAX)
        return maxOf(currentPercent.coerceIn(1, STAGE_STREAM_MAX), computed)
    }

    fun formatBytes(chars: Int): String = when {
        chars <= 0 -> "0 B"
        chars < 1024 -> "$chars B"
        else -> String.format(java.util.Locale.US, "%.1f KB", chars / 1024.0)
    }
}

object AiFixPatchEngine {

    val FIX_SYSTEM_PROMPT: String = """
        You are an expert mobile IDE debugging & code-patching assistant for Kotlin, Jetpack Compose, Android XML/Gradle, HTML, CSS, and JavaScript.
        Analyze the supplied compilation diagnostics, console errors, terminal logs, and project files.
        ALWAYS respond with a single valid JSON object matching ONE of these shapes:
        ```json
        {
          "rootCause": "Concise 1-2 sentence explanation of why the error happened.",
          "summary": "Brief summary of the exact fix applied.",
          "patches": [
            {"path": "exact/relative/path.ext", "search": "exact existing snippet", "replace": "fixed snippet"}
          ]
        }
        ```
        OR (for small files or full rewrites):
        ```json
        {
          "rootCause": "Concise 1-2 sentence explanation of why the error happened.",
          "summary": "Brief summary of the exact fix applied.",
          "files": [
            {"path": "exact/relative/path.ext", "content": "Complete fixed file contents"}
          ]
        }
        ```
        Rules:
        1. Prefer targeted "patches" (exact unique search/replace snippets) for large files so fixes are concise and never truncate.
        2. If you use "files", each entry MUST contain the complete, valid, ready-to-save source content—never omit lines with "// ...".
        3. Only include files that actually need changes, and preserve existing package names, element IDs, and working features.
    """.trimIndent()

    fun buildDiagnosticsFixPrompt(
        diagnostics: List<CodeDiagnostic>,
        projectFiles: Map<String, String>,
        targetType: ProjectTargetType
    ): String = buildString {
        appendLine("Project Target: ${targetType.displayName}")
        appendLine("Analyze and fix these compilation/runtime diagnostics:")
        diagnostics.forEachIndexed { index, diag ->
            appendLine("${index + 1}. [${diag.severity.label}] `${diag.filePath}` line ${diag.lineNumber} (${diag.code}): ${diag.message}")
            if (diag.suggestion.isNotBlank()) {
                appendLine("   Hint: ${diag.suggestion}")
            }
        }
        appendLine()
        appendRelevantFileContext(
            targetPaths = diagnostics.map { it.filePath }.distinct(),
            projectFiles = projectFiles
        )
    }

    fun buildTerminalLogsFixPrompt(
        errorLogs: List<TerminalLogEntry>,
        diagnostics: List<CodeDiagnostic>,
        projectFiles: Map<String, String>,
        targetType: ProjectTargetType
    ): String = buildString {
        appendLine("Project Target: ${targetType.displayName}")
        appendLine("Analyze these terminal build/runtime error logs and fix the root cause in the project:")
        errorLogs.forEachIndexed { index, entry ->
            val loc = entry.source?.takeIf { it.isNotBlank() }?.let { s ->
                if (entry.lineNumber > 0) "$s:${entry.lineNumber}" else s
            } ?: entry.tag
            appendLine("${index + 1}. [${entry.type.displayName}] ($loc): ${entry.message}")
            if (!entry.details.isNullOrBlank()) {
                appendLine("   Trace/Details: ${entry.details.take(900)}")
            }
        }
        if (diagnostics.isNotEmpty()) {
            appendLine()
            appendLine("Related active compilation diagnostics:")
            diagnostics.take(6).forEach { diag ->
                appendLine("- `${diag.filePath}:${diag.lineNumber}` (${diag.code}): ${diag.message}")
            }
        }
        val mentionedFiles = buildList {
            errorLogs.mapNotNull { it.source }.forEach { add(it) }
            diagnostics.map { it.filePath }.forEach { add(it) }
        }.distinct()
        appendLine()
        appendRelevantFileContext(
            targetPaths = mentionedFiles,
            projectFiles = projectFiles
        )
    }

    fun buildConsoleErrorsFixPrompt(
        consoleErrors: List<ConsoleLogEntry>,
        projectFiles: Map<String, String>,
        targetType: ProjectTargetType
    ): String = buildString {
        appendLine("Project Target: ${targetType.displayName}")
        appendLine("Analyze and fix these runtime console errors from the live preview:")
        consoleErrors.forEachIndexed { index, entry ->
            val loc = if (entry.lineNumber > 0) "${entry.sourceId}:${entry.lineNumber}" else entry.sourceId
            appendLine("${index + 1}. [$loc] ${entry.message}")
        }
        appendLine()
        appendRelevantFileContext(
            targetPaths = consoleErrors.map { it.sourceId }.distinct(),
            projectFiles = projectFiles
        )
    }

    private fun StringBuilder.appendRelevantFileContext(
        targetPaths: List<String>,
        projectFiles: Map<String, String>
    ) {
        if (projectFiles.isEmpty()) return
        val maxTargetFileChars = 60_000
        val maxSupportingFileChars = 16_000
        val maxTotalContextChars = 120_000

        val targetSet = LinkedHashSet<String>()
        targetPaths.forEach { hint ->
            val cleanHint = hint.trim().substringBefore(':').trim()
            if (cleanHint.isEmpty()) return@forEach
            projectFiles.keys.firstOrNull {
                it.equals(cleanHint, ignoreCase = true) ||
                    it.endsWith("/$cleanHint", ignoreCase = true) ||
                    it.startsWith(cleanHint.removeSuffix("..."), ignoreCase = true)
            }?.let { match -> targetSet.add(match) }
        }
        val prioritized = targetSet.toMutableList()
        projectFiles.keys.forEach { path ->
            if (prioritized.size < 6 && path !in prioritized) {
                prioritized.add(path)
            }
        }
        appendLine("Project files:")
        var remainingBudget = maxTotalContextChars
        prioritized.forEach { path ->
            if (remainingBudget <= 0) return@forEach
            val isTarget = path in targetSet
            val content = projectFiles[path].orEmpty()
            val limit = min(if (isTarget) maxTargetFileChars else maxSupportingFileChars, remainingBudget)
            if (content.length <= limit) {
                appendLine("--- FILE: $path ---")
                appendLine(content)
                remainingBudget -= content.length
            } else {
                appendLine("--- FILE: $path ---")
                appendLine("// [excerpt: ${content.length} chars; use \"patches\" search/replace to edit safely]")
                val headLen = (limit * 0.45).toInt()
                val tailLen = (limit * 0.45).toInt()
                appendLine(content.take(headLen))
                appendLine("\n// ... [middle omitted due to size; target line is near the excerpt below] ...\n")
                appendLine(content.takeLast(tailLen))
                remainingBudget = 0
            }
        }
    }

    fun parseAiFixResponse(
        proposalId: Long,
        rawResponse: String,
        currentFiles: Map<String, String>,
        title: String,
        targetLabel: String,
        modelUsed: String,
        durationMs: Long
    ): AiFixProposal? {
        val jsonCandidate = extractJsonObject(rawResponse)
        var parsedRootCause = ""
        var parsedSummary = ""
        val extractedUpdates = linkedMapOf<String, String>()

        if (jsonCandidate.isNotBlank()) {
            val sanitized = sanitizeUnescapedJsonControlChars(jsonCandidate)
            val attempts = listOf(jsonCandidate, sanitized, stripTrailingCommas(sanitized)).distinct()
            for (candidate in attempts) {
                val parsedOk = runCatching {
                    val root = AppJson.parseToJsonElement(candidate) as? JsonObject ?: return@runCatching false
                    parsedRootCause = root.optCleanString("rootCause").trim()
                    parsedSummary = root.optCleanString("summary").trim()

                    val filesArray = root["files"] as? JsonArray
                    filesArray?.forEach { el ->
                        val item = el as? JsonObject ?: return@forEach
                        val rawPath = item.optCleanString("path").trim().trimStart('/')
                        if (rawPath.isNotEmpty() && item.containsKey("content")) {
                            val resolvedPath = resolveTargetPath(rawPath, currentFiles)
                            extractedUpdates[resolvedPath] = item.optCleanString("content")
                        }
                    }

                    // Support targeted search/replace patches if returned alongside or instead of full files
                    val patchesArray = root["patches"] as? JsonArray
                    patchesArray?.forEach { el ->
                        val item = el as? JsonObject ?: return@forEach
                        val rawPath = item.optCleanString("path").trim().trimStart('/')
                        val search = item.optCleanString("search")
                        val replace = item.optCleanString("replace")
                        if (rawPath.isNotEmpty() && search.isNotEmpty()) {
                            val resolvedPath = resolveTargetPath(rawPath, currentFiles)
                            val base = extractedUpdates[resolvedPath] ?: currentFiles[resolvedPath]
                            if (base != null) {
                                applyTargetedPatch(base, search, replace)?.let { patched ->
                                    extractedUpdates[resolvedPath] = patched
                                }
                            }
                        }
                    }
                    true
                }.getOrDefault(false)
                if (parsedOk && extractedUpdates.isNotEmpty()) break
            }
        }

        // Fallback: ProjectFileExtractor (recovers complete files from JSON, ```file:path```, or labeled code fences)
        // Skip truncated payloads so we never overwrite a working file with half a file.
        if (extractedUpdates.isEmpty()) {
            val extracted = ProjectFileExtractor.extractDetailed(rawResponse)
            if (extracted != null && !extracted.isTruncated) {
                if (parsedSummary.isBlank() && !extracted.summary.isNullOrBlank()) {
                    parsedSummary = extracted.summary
                }
                extracted.files.forEach { (rawPath, content) ->
                    if (rawPath.isNotBlank() && content.isNotBlank()) {
                        val resolvedPath = resolveTargetPath(rawPath, currentFiles)
                        extractedUpdates[resolvedPath] = content
                    }
                }
            }
        }

        if (extractedUpdates.isEmpty()) return null

        val merged = LinkedHashMap(currentFiles)
        val patchChanges = mutableListOf<AiPatchFileChange>()

        extractedUpdates.forEach { (path, after) ->
            val before = currentFiles[path]
            merged[path] = after
            if (before != after) {
                val (added, removed, diffLines) = computeCompactDiff(before, after)
                patchChanges.add(
                    AiPatchFileChange(
                        path = path,
                        isNewFile = before == null,
                        beforeContent = before,
                        afterContent = after,
                        addedLines = added,
                        removedLines = removed,
                        diffLines = diffLines
                    )
                )
            }
        }

        // Fallback if AI returned identical content — still surface an empty-diff indicator or ignore
        if (patchChanges.isEmpty()) return null

        val effectiveRootCause = parsedRootCause.ifBlank {
            parsedSummary.ifBlank { "Resolved reported errors and updated ${patchChanges.size} file(s)." }
        }
        val effectiveSummary = parsedSummary.ifBlank { effectiveRootCause }

        return AiFixProposal(
            id = proposalId,
            title = title,
            targetLabel = targetLabel,
            rootCause = effectiveRootCause,
            summary = effectiveSummary,
            patchFiles = patchChanges,
            fullMergedFiles = merged,
            modelUsed = modelUsed,
            durationMs = durationMs
        )
    }

    fun computeCompactDiff(
        before: String?,
        after: String,
        contextLines: Int = 2,
        maxDisplayLines: Int = 90
    ): Triple<Int, Int, List<DiffLine>> {
        val oldLines = before?.lines().orEmpty()
        val newLines = after.lines()

        if (before == null) {
            val shown = newLines.take(maxDisplayLines).mapIndexed { idx, line ->
                DiffLine(DiffLineKind.ADDED, idx + 1, line)
            }
            return Triple(newLines.size, 0, shown)
        }

        // Guard large files with fast prefix/suffix diffing before LCS
        val m = oldLines.size
        val n = newLines.size
        var prefix = 0
        while (prefix < m && prefix < n && oldLines[prefix] == newLines[prefix]) {
            prefix++
        }
        var suffix = 0
        while (suffix < (m - prefix) && suffix < (n - prefix) &&
            oldLines[m - 1 - suffix] == newLines[n - 1 - suffix]
        ) {
            suffix++
        }

        val oldMid = oldLines.subList(prefix, m - suffix)
        val newMid = newLines.subList(prefix, n - suffix)

        val rawDiff = mutableListOf<DiffLine>()
        val preCtxStart = max(0, prefix - contextLines)
        for (i in preCtxStart until prefix) {
            rawDiff.add(DiffLine(DiffLineKind.UNCHANGED, i + 1, oldLines[i]))
        }

        var addedCount = 0
        var removedCount = 0

        if (oldMid.size * newMid.size <= 160_000) {
            val om = oldMid.size
            val nm = newMid.size
            val dp = Array(om + 1) { IntArray(nm + 1) }
            for (i in om - 1 downTo 0) {
                for (j in nm - 1 downTo 0) {
                    dp[i][j] = if (oldMid[i] == newMid[j]) {
                        dp[i + 1][j + 1] + 1
                    } else {
                        max(dp[i + 1][j], dp[i][j + 1])
                    }
                }
            }
            var i = 0
            var j = 0
            while (i < om || j < nm) {
                when {
                    i < om && j < nm && oldMid[i] == newMid[j] -> {
                        rawDiff.add(DiffLine(DiffLineKind.UNCHANGED, prefix + j + 1, newMid[j]))
                        i++
                        j++
                    }
                    i < om && (j == nm || dp[i + 1][j] >= dp[i][j + 1]) -> {
                        rawDiff.add(DiffLine(DiffLineKind.REMOVED, prefix + i + 1, oldMid[i]))
                        removedCount++
                        i++
                    }
                    else -> {
                        rawDiff.add(DiffLine(DiffLineKind.ADDED, prefix + j + 1, newMid[j]))
                        addedCount++
                        j++
                    }
                }
            }
        } else {
            oldMid.forEachIndexed { idx, line ->
                rawDiff.add(DiffLine(DiffLineKind.REMOVED, prefix + idx + 1, line))
                removedCount++
            }
            newMid.forEachIndexed { idx, line ->
                rawDiff.add(DiffLine(DiffLineKind.ADDED, prefix + idx + 1, line))
                addedCount++
            }
        }

        val postCtxEnd = min(n, (n - suffix) + contextLines)
        for (i in (n - suffix) until postCtxEnd) {
            rawDiff.add(DiffLine(DiffLineKind.UNCHANGED, i + 1, newLines[i]))
        }

        // Collapse long runs of unchanged context inside the middle section
        val compacted = compactContextRuns(rawDiff, contextLines).take(maxDisplayLines)
        return Triple(addedCount, removedCount, compacted)
    }

    private fun compactContextRuns(lines: List<DiffLine>, contextLines: Int): List<DiffLine> {
        if (lines.size <= contextLines * 2 + 4) return lines
        val keep = BooleanArray(lines.size)
        lines.forEachIndexed { idx, line ->
            if (line.kind != DiffLineKind.UNCHANGED) {
                val from = max(0, idx - contextLines)
                val to = min(lines.lastIndex, idx + contextLines)
                for (k in from..to) keep[k] = true
            }
        }
        return lines.filterIndexed { idx, _ -> keep[idx] }
    }

    private fun resolveTargetPath(rawPath: String, currentFiles: Map<String, String>): String {
        val sanitized = WorkspaceArchiveEngine.sanitizeArchivePath(rawPath).ifBlank { return rawPath.trim() }
        if (currentFiles.containsKey(sanitized)) return sanitized
        return currentFiles.keys.firstOrNull {
            it.equals(sanitized, ignoreCase = true) || it.endsWith("/$sanitized", ignoreCase = true)
        } ?: sanitized
    }

    private fun applyTargetedPatch(base: String, search: String, replace: String): String? {
        if (base.contains(search)) {
            return base.replaceFirst(search, replace)
        }
        val normBase = base.replace("\r\n", "\n")
        val normSearch = search.replace("\r\n", "\n")
        val normReplace = replace.replace("\r\n", "\n")
        if (normBase.contains(normSearch)) {
            return normBase.replaceFirst(normSearch, normReplace)
        }
        // Safe unique trimmed-line block fallback for minor indentation/trailing-space drift
        val baseLines = normBase.lines()
        val searchLines = normSearch.lines().map { it.trim() }
        if (searchLines.isEmpty() || searchLines.all { it.isEmpty() }) return null
        val matchIndices = mutableListOf<Int>()
        for (start in 0..(baseLines.size - searchLines.size)) {
            var matched = true
            for (k in searchLines.indices) {
                if (baseLines[start + k].trim() != searchLines[k]) {
                    matched = false
                    break
                }
            }
            if (matched) matchIndices.add(start)
        }
        if (matchIndices.size != 1) return null
        val start = matchIndices.first()
        val updated = buildList {
            addAll(baseLines.subList(0, start))
            addAll(normReplace.lines())
            addAll(baseLines.subList(start + searchLines.size, baseLines.size))
        }
        return updated.joinToString("\n")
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
            } else if (ch == '"') {
                inString = true
                sb.append(ch)
            } else if (ch == ',') {
                var nextIdx = i + 1
                while (nextIdx < input.length && input[nextIdx].isWhitespace()) nextIdx++
                if (nextIdx >= input.length || (input[nextIdx] != '}' && input[nextIdx] != ']')) {
                    sb.append(ch)
                }
            } else {
                sb.append(ch)
            }
            i++
        }
        return sb.toString()
    }

    private fun extractJsonObject(raw: String): String {
        val clean = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val start = clean.indexOf('{')
        val end = clean.lastIndexOf('}')
        return if (start != -1 && end > start) clean.substring(start, end + 1) else clean
    }
}
