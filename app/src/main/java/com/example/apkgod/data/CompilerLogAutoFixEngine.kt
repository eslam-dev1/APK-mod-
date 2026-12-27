package com.example.apkgod.data

import java.util.Locale

enum class CompilerLogKind(val label: String) {
    KOTLIN("Kotlin"),
    JAVA("Java"),
    GRADLE_AAPT2("AAPT2/Gradle"),
    TYPESCRIPT("TypeScript"),
    JAVASCRIPT("JavaScript"),
    XML("XML"),
    UNKNOWN("Compiler")
}

data class ParsedCompilerError(
    val kind: CompilerLogKind,
    val filePath: String? = null,
    val line: Int = 0,
    val column: Int = 0,
    val code: String? = null,
    val message: String,
    val rawLine: String
)

/**
 * Pure Kotlin parser for raw compiler/build logs (Kotlin, Java, Gradle/AAPT2,
 * TypeScript, JavaScript, XML) that extracts structured errors and builds a
 * high-signal prompt for automatic AI patching.
 */
object CompilerLogAutoFixEngine {

    private val KOTLIN_FILE_URL_REGEX = Regex(
        """^\s*e:\s*(?:file://)?([^\s:()]+\.kts?):(\d+)(?::(\d+))?\s+(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val KOTLIN_PAREN_REGEX = Regex(
        """^\s*e:\s*([^\s:()]+\.kts?):\s*\((\d+),\s*(\d+)\):\s*(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val JAVA_ERROR_REGEX = Regex(
        """^\s*([^\s:()]+\.java):(\d+):\s*error:\s*(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val AAPT2_ERROR_REGEX = Regex(
        """(?:ERROR:\s*|AAPT:\s*error:\s*)([^\s:()]+\.xml)(?::(\d+))?(?::(\d+))?:?\s*(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val TS_PAREN_REGEX = Regex(
        """^\s*([^\s:()]+\.[tj]sx?)\((\d+),(\d+)\):\s*error\s+(TS\d+):\s*(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val TS_COLON_REGEX = Regex(
        """^\s*([^\s:()]+\.[tj]sx?):(\d+):(\d+)\s*-\s*error\s+(TS\d+):\s*(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val JS_STACK_REGEX = Regex(
        """\(?([^\s:()]+\.(?:m?js|jsx|ts|tsx)):(\d+)(?::(\d+))?\)?""",
        RegexOption.IGNORE_CASE
    )
    private val JS_RUNTIME_ERROR_REGEX = Regex(
        """^\s*(SyntaxError|ReferenceError|TypeError|RangeError|URIError|EvalError|Error):\s*(.+)$"""
    )
    private val GRADLE_FAILURE_REGEX = Regex(
        """(Execution failed for task\s+'[^']+'|FAILURE:\s*Build failed.+|Unresolved reference[:\s].+|Cannot find symbol.+|Compilation error.*)""",
        RegexOption.IGNORE_CASE
    )

    fun parseCompilerLogs(
        rawLog: String,
        projectFiles: Map<String, String> = emptyMap(),
        maxErrors: Int = 20
    ): List<ParsedCompilerError> {
        if (rawLog.isBlank()) return emptyList()

        val results = mutableListOf<ParsedCompilerError>()
        val dedupe = mutableSetOf<String>()
        var lastRuntimeHeader: String? = null
        var lastRuntimeCode: String? = null

        fun flushPendingRuntimeError() {
            val header = lastRuntimeHeader ?: return
            if (results.size < maxErrors) {
                val key = "|0|${header.lowercase(Locale.US)}"
                if (dedupe.add(key)) {
                    results.add(
                        ParsedCompilerError(
                            kind = CompilerLogKind.JAVASCRIPT,
                            code = lastRuntimeCode,
                            message = header,
                            rawLine = header
                        )
                    )
                }
            }
            lastRuntimeHeader = null
            lastRuntimeCode = null
        }

        rawLog.lineSequence().forEach { originalLine ->
            if (results.size >= maxErrors) return@forEach
            val line = originalLine.trim()
            if (line.isEmpty()) return@forEach

            val runtimeMatch = JS_RUNTIME_ERROR_REGEX.find(line)
            if (runtimeMatch != null) {
                flushPendingRuntimeError()
                lastRuntimeCode = runtimeMatch.groupValues[1]
                lastRuntimeHeader = "${runtimeMatch.groupValues[1]}: ${runtimeMatch.groupValues[2].trim()}"
                return@forEach
            }

            val parsed = parseSingleLine(line, projectFiles, lastRuntimeHeader, lastRuntimeCode)
            if (parsed != null) {
                if (parsed.kind == CompilerLogKind.JAVASCRIPT && parsed.filePath != null && lastRuntimeHeader != null) {
                    lastRuntimeHeader = null
                    lastRuntimeCode = null
                } else {
                    flushPendingRuntimeError()
                }
                val key = "${parsed.filePath.orEmpty()}|${parsed.line}|${parsed.message.lowercase(Locale.US)}"
                if (dedupe.add(key)) {
                    results.add(parsed)
                }
            } else if (!line.startsWith("at ")) {
                flushPendingRuntimeError()
            }
        }

        flushPendingRuntimeError()

        return results
    }

    private fun parseSingleLine(
        line: String,
        projectFiles: Map<String, String>,
        pendingRuntimeHeader: String?,
        pendingRuntimeCode: String?
    ): ParsedCompilerError? {
        KOTLIN_FILE_URL_REGEX.find(line)?.let { m ->
            return ParsedCompilerError(
                kind = CompilerLogKind.KOTLIN,
                filePath = resolveWorkspacePath(m.groupValues[1], projectFiles),
                line = m.groupValues[2].toIntOrNull() ?: 0,
                column = m.groupValues[3].toIntOrNull() ?: 0,
                code = inferKotlinErrorCode(m.groupValues[4]),
                message = m.groupValues[4].trim(),
                rawLine = line
            )
        }

        KOTLIN_PAREN_REGEX.find(line)?.let { m ->
            return ParsedCompilerError(
                kind = CompilerLogKind.KOTLIN,
                filePath = resolveWorkspacePath(m.groupValues[1], projectFiles),
                line = m.groupValues[2].toIntOrNull() ?: 0,
                column = m.groupValues[3].toIntOrNull() ?: 0,
                code = inferKotlinErrorCode(m.groupValues[4]),
                message = m.groupValues[4].trim(),
                rawLine = line
            )
        }

        JAVA_ERROR_REGEX.find(line)?.let { m ->
            return ParsedCompilerError(
                kind = CompilerLogKind.JAVA,
                filePath = resolveWorkspacePath(m.groupValues[1], projectFiles),
                line = m.groupValues[2].toIntOrNull() ?: 0,
                message = m.groupValues[3].trim(),
                rawLine = line
            )
        }

        AAPT2_ERROR_REGEX.find(line)?.let { m ->
            val path = m.groupValues[1]
            val kind = if (path.endsWith(".xml", ignoreCase = true)) CompilerLogKind.XML else CompilerLogKind.GRADLE_AAPT2
            return ParsedCompilerError(
                kind = kind,
                filePath = resolveWorkspacePath(path, projectFiles),
                line = m.groupValues[2].toIntOrNull() ?: 0,
                column = m.groupValues[3].toIntOrNull() ?: 0,
                code = "AAPT2",
                message = m.groupValues[4].trim().ifBlank { line },
                rawLine = line
            )
        }

        TS_PAREN_REGEX.find(line)?.let { m ->
            return ParsedCompilerError(
                kind = CompilerLogKind.TYPESCRIPT,
                filePath = resolveWorkspacePath(m.groupValues[1], projectFiles),
                line = m.groupValues[2].toIntOrNull() ?: 0,
                column = m.groupValues[3].toIntOrNull() ?: 0,
                code = m.groupValues[4],
                message = m.groupValues[5].trim(),
                rawLine = line
            )
        }

        TS_COLON_REGEX.find(line)?.let { m ->
            return ParsedCompilerError(
                kind = CompilerLogKind.TYPESCRIPT,
                filePath = resolveWorkspacePath(m.groupValues[1], projectFiles),
                line = m.groupValues[2].toIntOrNull() ?: 0,
                column = m.groupValues[3].toIntOrNull() ?: 0,
                code = m.groupValues[4],
                message = m.groupValues[5].trim(),
                rawLine = line
            )
        }

        if (pendingRuntimeHeader != null && line.startsWith("at ")) {
            JS_STACK_REGEX.find(line)?.let { m ->
                return ParsedCompilerError(
                    kind = CompilerLogKind.JAVASCRIPT,
                    filePath = resolveWorkspacePath(m.groupValues[1], projectFiles),
                    line = m.groupValues[2].toIntOrNull() ?: 0,
                    column = m.groupValues[3].toIntOrNull() ?: 0,
                    code = pendingRuntimeCode,
                    message = pendingRuntimeHeader,
                    rawLine = "$pendingRuntimeHeader ($line)"
                )
            }
        }

        if (line.startsWith("e: ") || line.startsWith("ERROR:") || line.contains("Execution failed for task")) {
            GRADLE_FAILURE_REGEX.find(line)?.let { m ->
                return ParsedCompilerError(
                    kind = CompilerLogKind.GRADLE_AAPT2,
                    message = m.value.trim(),
                    rawLine = line
                )
            }
        }

        return null
    }

    fun buildCompilerLogAutoFixPrompt(
        parsedErrors: List<ParsedCompilerError>,
        rawLog: String,
        projectFiles: Map<String, String>,
        targetType: ProjectTargetType
    ): String = buildString {
        appendLine("Project Target: ${targetType.displayName}")
        appendLine("AUTO-FIX MODE: Fixes returned by you will be automatically written to the active project files immediately.")
        appendLine("Fix EVERY reported compiler/build error cleanly while keeping all working features intact.")
        appendLine()

        if (parsedErrors.isNotEmpty()) {
            appendLine("Parsed compiler errors (${parsedErrors.size}):")
            parsedErrors.forEachIndexed { idx, err ->
                val loc = buildString {
                    if (!err.filePath.isNullOrBlank()) {
                        append("`${err.filePath}")
                        if (err.line > 0) append(":${err.line}")
                        if (err.column > 0) append(":${err.column}")
                        append("`")
                    } else {
                        append(err.kind.label)
                    }
                }
                val codeSuffix = err.code?.let { " [$it]" }.orEmpty()
                appendLine("${idx + 1}. [$loc]$codeSuffix ${err.message}")
            }
            appendLine()
        }

        appendLine("Raw compiler log excerpt:")
        appendLine(rawLog.trim().take(3500))
        appendLine()

        if (projectFiles.isNotEmpty()) {
            val prioritized = mutableListOf<String>()
            parsedErrors.mapNotNull { it.filePath }.distinct().forEach { path ->
                if (projectFiles.containsKey(path) && path !in prioritized) {
                    prioritized.add(path)
                }
            }
            projectFiles.keys.sorted().forEach { path ->
                if (prioritized.size < 8 && path !in prioritized) {
                    prioritized.add(path)
                }
            }
            appendLine("Active project files (${projectFiles.size} total, showing ${prioritized.size}):")
            prioritized.forEach { path ->
                appendLine("--- FILE: $path ---")
                appendLine(projectFiles[path].orEmpty().take(4500))
            }
        }
    }

    internal fun resolveWorkspacePath(
        rawPath: String,
        projectFiles: Map<String, String>
    ): String {
        val cleaned = WorkspaceArchiveEngine.sanitizeArchivePath(rawPath)
        if (cleaned.isBlank()) return rawPath.trim()
        if (projectFiles.containsKey(cleaned)) return cleaned

        projectFiles.keys.firstOrNull {
            it.equals(cleaned, ignoreCase = true) ||
                cleaned.endsWith("/$it", ignoreCase = true) ||
                it.endsWith("/$cleaned", ignoreCase = true)
        }?.let { return it }

        val baseName = cleaned.substringAfterLast('/')
        if (baseName.isNotBlank()) {
            projectFiles.keys.firstOrNull {
                it.substringAfterLast('/').equals(baseName, ignoreCase = true)
            }?.let { return it }
        }
        return cleaned
    }

    private fun inferKotlinErrorCode(message: String): String? {
        val lower = message.lowercase(Locale.US)
        return when {
            lower.contains("unresolved reference") -> "UNRESOLVED_REFERENCE"
            lower.contains("type mismatch") -> "TYPE_MISMATCH"
            lower.contains("no value passed for parameter") -> "MISSING_PARAMETER"
            lower.contains("expecting") -> "SYNTAX_ERROR"
            lower.contains("overrides nothing") -> "NOTHING_TO_OVERRIDE"
            else -> null
        }
    }
}
