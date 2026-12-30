package com.example.apkgod.data

import kotlinx.serialization.SerializationException

enum class DiagnosticSeverity(val label: String) {
    ERROR("Error"),
    WARNING("Warning"),
    INFO("Info")
}

enum class DiagnosticSource(val label: String) {
    STATIC("Static"),
    RUNTIME("Runtime")
}

enum class CompilationPhase(val label: String) {
    IDLE("Idle"),
    COMPILING("Basic Checks…"),
    READY("Basic Checks: Clean"),
    WARNINGS("Basic Checks: Warnings"),
    ERROR("Basic Checks: Issues")
}

data class CodeDiagnostic(
    val id: String,
    val filePath: String,
    val lineNumber: Int,
    val column: Int = 1,
    val severity: DiagnosticSeverity,
    val source: DiagnosticSource = DiagnosticSource.STATIC,
    val code: String,
    val message: String,
    val suggestion: String = ""
)

data class CompilationStatus(
    val phase: CompilationPhase = CompilationPhase.IDLE,
    val diagnostics: List<CodeDiagnostic> = emptyList(),
    val isCompiling: Boolean = false,
    val isWebViewLoading: Boolean = false,
    val isNativeProject: Boolean = false,
    val compileDurationMs: Long = 0L,
    val lastCompiledAtMs: Long = 0L,
    val fileCount: Int = 0
) {
    val disclaimer: String = "Basic syntax checks only - not a real compiler"

    val errorCount: Int
        get() = diagnostics.count { it.severity == DiagnosticSeverity.ERROR }

    val warningCount: Int
        get() = diagnostics.count { it.severity == DiagnosticSeverity.WARNING }

    val runtimeErrorCount: Int
        get() = diagnostics.count { it.source == DiagnosticSource.RUNTIME && it.severity == DiagnosticSeverity.ERROR }

    val staticErrorCount: Int
        get() = diagnostics.count { it.source == DiagnosticSource.STATIC && it.severity == DiagnosticSeverity.ERROR }

    fun diagnosticsForFile(path: String): List<CodeDiagnostic> =
        diagnostics.filter { it.filePath.equals(path, ignoreCase = true) }

    val statusHeadline: String
        get() = when {
            fileCount == 0 -> "No active project"
            isCompiling -> "Basic Checks: Validating…"
            isWebViewLoading -> "Rendering live preview…"
            errorCount > 0 -> "Basic Checks: $errorCount ${if (errorCount == 1) "issue" else "issues"}" +
                if (warningCount > 0) ", $warningCount warn" else ""
            warningCount > 0 -> "Basic Checks: $warningCount ${if (warningCount == 1) "warning" else "warnings"}"
            else -> "Basic Checks: Clean • ${compileDurationMs.coerceAtLeast(1)}ms"
        }
}

object CodeDiagnosticsEngine {

    private val VOID_HTML_TAGS = setOf(
        "area", "base", "br", "col", "embed", "hr", "img", "input",
        "link", "meta", "param", "source", "track", "wbr", "!doctype"
    )

    private val HTML_TAG_REGEX = Regex(
        """<(/?)([a-zA-Z!][a-zA-Z0-9:-]*)\b([^<>]*?)(/?)>"""
    )
    private val HTML_LOCAL_REF_REGEX = Regex(
        """<(?:link|script|img)\b[^>]*(?:href|src)\s*=\s*["']([^"']+)["'][^>]*>""",
        RegexOption.IGNORE_CASE
    )
    private val HTML_STYLE_BLOCK_REGEX = Regex(
        """<style\b[^>]*>([\s\S]*?)</style>""",
        RegexOption.IGNORE_CASE
    )
    private val HTML_SCRIPT_BLOCK_REGEX = Regex(
        """<script\b([^>]*)>([\s\S]*?)</script>""",
        RegexOption.IGNORE_CASE
    )

    private const val MAX_DIAGNOSTIC_FILE_CHARS = 250_000
    private const val MAX_PROJECT_DIAGNOSTICS = 200

    fun analyzeProject(files: Map<String, String>): List<CodeDiagnostic> {
        if (files.isEmpty()) return emptyList()

        val results = mutableListOf<CodeDiagnostic>()
        val isNative = ApkBuilder.isNativeAndroidProject(files)

        for ((path, content) in files) {
            if (results.size >= MAX_PROJECT_DIAGNOSTICS) break
            if (content.length > MAX_DIAGNOSTIC_FILE_CHARS) {
                results += diagnostic(
                    filePath = path,
                    lineNumber = 1,
                    severity = DiagnosticSeverity.INFO,
                    code = "DIAG_LARGE_FILE_SKIPPED",
                    message = "Skipped deep static scan for large file ($path, ${content.length / 1024} KB)."
                )
                continue
            }
            val lower = path.lowercase()
            try {
                when {
                    lower.endsWith(".html") || lower.endsWith(".htm") -> {
                        results += analyzeHtml(path, content, files.keys)
                    }
                    lower.endsWith(".css") -> {
                        results += analyzeCss(path, content)
                    }
                    lower.endsWith(".js") || lower.endsWith(".mjs") ||
                        lower.endsWith(".jsx") || lower.endsWith(".ts") || lower.endsWith(".tsx") -> {
                        results += analyzeJsLike(path, content)
                    }
                    lower.endsWith(".json") -> {
                        results += analyzeJson(path, content)
                    }
                    lower.endsWith(".xml") -> {
                        results += analyzeXml(path, content)
                    }
                    lower.endsWith(".kt") || lower.endsWith(".kts") ||
                        lower.endsWith(".java") || lower.endsWith(".gradle") -> {
                        results += analyzeKotlinOrGradle(path, content, isNative)
                    }
                }
            } catch (err: Throwable) {
                if (err is OutOfMemoryError) break
                results += diagnostic(
                    filePath = path,
                    lineNumber = 1,
                    severity = DiagnosticSeverity.WARNING,
                    code = "DIAG_ANALYZER_WARN",
                    message = "Skipped static check for $path (${err.javaClass.simpleName})."
                )
            }
        }

        if (!isNative && !files.keys.any { it.endsWith(".html", ignoreCase = true) }) {
            val firstPath = files.keys.firstOrNull() ?: "project"
            results += diagnostic(
                filePath = firstPath,
                lineNumber = 1,
                severity = DiagnosticSeverity.WARNING,
                code = "WEB_MISSING_HTML",
                message = "No index.html entry file found in Web project.",
                suggestion = "Add an index.html file so Live Preview can render the app root."
            )
        }

        return results
            .sortedWith(
                compareBy<CodeDiagnostic>(
                    { severityWeight(it.severity) },
                    { it.filePath },
                    { it.lineNumber },
                    { it.column }
                )
            )
            .take(MAX_PROJECT_DIAGNOSTICS)
    }

    fun buildStatus(
        files: Map<String, String>,
        staticDiagnostics: List<CodeDiagnostic>,
        runtimeDiagnostics: List<CodeDiagnostic>,
        isCompiling: Boolean,
        isWebViewLoading: Boolean,
        compileDurationMs: Long,
        lastCompiledAtMs: Long = System.currentTimeMillis()
    ): CompilationStatus {
        val seenIds = HashSet<String>()
        val merged = (runtimeDiagnostics + staticDiagnostics)
            .distinctBy { "${it.source}|${it.filePath}|${it.lineNumber}|${it.code}|${it.message}" }
            .sortedWith(
                compareBy<CodeDiagnostic>(
                    { severityWeight(it.severity) },
                    { if (it.source == DiagnosticSource.RUNTIME) 0 else 1 },
                    { it.filePath },
                    { it.lineNumber }
                )
            )
            .mapIndexed { index, diag ->
                if (seenIds.add(diag.id)) {
                    diag
                } else {
                    val uniqueId = "${diag.id}#$index"
                    seenIds.add(uniqueId)
                    diag.copy(id = uniqueId)
                }
            }

        val hasErrors = merged.any { it.severity == DiagnosticSeverity.ERROR }
        val hasWarnings = merged.any { it.severity == DiagnosticSeverity.WARNING }

        val phase = when {
            files.isEmpty() -> CompilationPhase.IDLE
            isCompiling || isWebViewLoading -> CompilationPhase.COMPILING
            hasErrors -> CompilationPhase.ERROR
            hasWarnings -> CompilationPhase.WARNINGS
            else -> CompilationPhase.READY
        }

        return CompilationStatus(
            phase = phase,
            diagnostics = merged,
            isCompiling = isCompiling,
            isWebViewLoading = isWebViewLoading,
            isNativeProject = ApkBuilder.isNativeAndroidProject(files),
            compileDurationMs = compileDurationMs,
            lastCompiledAtMs = lastCompiledAtMs,
            fileCount = files.size
        )
    }

    fun analyzeHtml(
        path: String,
        content: String,
        projectKeys: Set<String> = emptySet()
    ): List<CodeDiagnostic> {
        if (content.isBlank()) {
            return listOf(
                diagnostic(
                    filePath = path,
                    lineNumber = 1,
                    severity = DiagnosticSeverity.WARNING,
                    code = "HTML_EMPTY_FILE",
                    message = "$path is empty.",
                    suggestion = "Add HTML markup or load a starter template."
                )
            )
        }

        val diagnostics = mutableListOf<CodeDiagnostic>()

        if (!content.contains("<!doctype", ignoreCase = true)) {
            diagnostics += diagnostic(
                filePath = path,
                lineNumber = 1,
                severity = DiagnosticSeverity.WARNING,
                code = "HTML_MISSING_DOCTYPE",
                message = "Missing <!DOCTYPE html> declaration.",
                suggestion = "Add <!DOCTYPE html> on line 1 to ensure standards-mode rendering."
            )
        }
        if (!content.contains("<html", ignoreCase = true)) {
            diagnostics += diagnostic(
                filePath = path,
                lineNumber = 1,
                severity = DiagnosticSeverity.WARNING,
                code = "HTML_MISSING_ROOT",
                message = "Missing <html> root element.",
                suggestion = "Wrap document sections in <html>...</html>."
            )
        }

        // Check unclosed HTML comments
        var searchIdx = 0
        while (searchIdx < content.length) {
            val openComment = content.indexOf("<!--", startIndex = searchIdx)
            if (openComment == -1) break
            val closeComment = content.indexOf("-->", startIndex = openComment + 4)
            if (closeComment == -1) {
                val (line, col) = lineAndColumnAt(content, openComment)
                diagnostics += diagnostic(
                    filePath = path,
                    lineNumber = line,
                    column = col,
                    severity = DiagnosticSeverity.ERROR,
                    code = "HTML_UNCLOSED_COMMENT",
                    message = "Unclosed HTML comment '<!--'.",
                    suggestion = "Close the comment block with '-->'."
                )
                break
            }
            searchIdx = closeComment + 3
        }

        // Mask comments, <script>, and <style> contents so HTML tag matching doesn't inspect JS/CSS '<' operators
        val maskedForTags = maskHtmlNonMarkupRegions(content)

        val tagStack = ArrayDeque<Pair<String, Int>>()
        HTML_TAG_REGEX.findAll(maskedForTags).forEach { match ->
            val isClosing = match.groupValues[1] == "/"
            val rawName = match.groupValues[2]
            val tagName = rawName.lowercase()
            val attrs = match.groupValues[3]
            val isSelfClosing = match.groupValues[4] == "/"

            if (tagName in VOID_HTML_TAGS) return@forEach

            val line = lineAt(content, match.range.first)

            // Check unclosed quotes inside tag attributes (outside script/style)
            if (!isClosing && hasUnbalancedQuotesInTagAttrs(attrs)) {
                diagnostics += diagnostic(
                    filePath = path,
                    lineNumber = line,
                    severity = DiagnosticSeverity.ERROR,
                    code = "HTML_UNCLOSED_ATTR_QUOTE",
                    message = "Unclosed attribute quote inside <$rawName> tag.",
                    suggestion = "Ensure every attribute value has a matching opening and closing quote."
                )
            }

            if (isClosing) {
                if (tagStack.isEmpty()) {
                    diagnostics += diagnostic(
                        filePath = path,
                        lineNumber = line,
                        severity = DiagnosticSeverity.ERROR,
                        code = "HTML_UNEXPECTED_CLOSING_TAG",
                        message = "Unexpected closing tag </$rawName> with no matching opening tag.",
                        suggestion = "Remove </$rawName> or add a matching <$rawName> tag."
                    )
                } else {
                    val top = tagStack.last()
                    if (top.first == tagName) {
                        tagStack.removeLast()
                    } else {
                        val matchIdx = tagStack.indexOfLast { it.first == tagName }
                        if (matchIdx != -1) {
                            while (tagStack.size - 1 > matchIdx) {
                                val unclosed = tagStack.removeLast()
                                diagnostics += diagnostic(
                                    filePath = path,
                                    lineNumber = unclosed.second,
                                    severity = DiagnosticSeverity.ERROR,
                                    code = "HTML_UNCLOSED_TAG",
                                    message = "Unclosed <${unclosed.first}> tag before </$rawName> on line $line.",
                                    suggestion = "Close <${unclosed.first}> with </${unclosed.first}>."
                                )
                            }
                            tagStack.removeLast()
                        } else {
                            diagnostics += diagnostic(
                                filePath = path,
                                lineNumber = line,
                                severity = DiagnosticSeverity.ERROR,
                                code = "HTML_MISMATCHED_TAG",
                                message = "Mismatched closing tag </$rawName>; expected </${top.first}>.",
                                suggestion = "Change </$rawName> to </${top.first}> or close <${top.first}> first."
                            )
                        }
                    }
                }
            } else if (!isSelfClosing) {
                tagStack.addLast(tagName to line)
            }
        }

        while (tagStack.isNotEmpty()) {
            val unclosed = tagStack.removeLast()
            diagnostics += diagnostic(
                filePath = path,
                lineNumber = unclosed.second,
                severity = DiagnosticSeverity.ERROR,
                code = "HTML_UNCLOSED_TAG",
                message = "Unclosed <${unclosed.first}> tag.",
                suggestion = "Add </${unclosed.first}> to close this element."
            )
        }

        // Check missing local resource references
        if (projectKeys.isNotEmpty()) {
            val normalizedKeys = projectKeys.map { it.trimStart('/').lowercase() }.toSet()
            HTML_LOCAL_REF_REGEX.findAll(maskedForTags).forEach { match ->
                val ref = match.groupValues[1].trim()
                if (ref.isNotEmpty() &&
                    !ref.startsWith("http://", ignoreCase = true) &&
                    !ref.startsWith("https://", ignoreCase = true) &&
                    !ref.startsWith("//") &&
                    !ref.startsWith("data:", ignoreCase = true) &&
                    !ref.startsWith("#") &&
                    !ref.startsWith("javascript:", ignoreCase = true)
                ) {
                    val cleanRef = ref.substringBefore('?').substringBefore('#').removePrefix("./").trimStart('/').lowercase()
                    if (cleanRef.isNotEmpty() && cleanRef !in normalizedKeys) {
                        val line = lineAt(content, match.range.first)
                        diagnostics += diagnostic(
                            filePath = path,
                            lineNumber = line,
                            severity = DiagnosticSeverity.WARNING,
                            code = "HTML_MISSING_ASSET",
                            message = "Referenced local file '$ref' was not found in project.",
                            suggestion = "Create '$cleanRef' or update the path."
                        )
                    }
                }
            }
        }

        // Analyze inline <style> blocks
        HTML_STYLE_BLOCK_REGEX.findAll(content).forEach { match ->
            val cssBody = match.groupValues[1]
            if (cssBody.isNotBlank()) {
                val baseLine = lineAt(content, match.groups[1]?.range?.first ?: match.range.first) - 1
                diagnostics += analyzeCss(path, cssBody, lineOffset = baseLine)
            }
        }

        // Analyze inline <script> blocks (without src)
        HTML_SCRIPT_BLOCK_REGEX.findAll(content).forEach { match ->
            val attrs = match.groupValues[1]
            val jsBody = match.groupValues[2]
            if (!attrs.contains("src=", ignoreCase = true) && jsBody.isNotBlank()) {
                val baseLine = lineAt(content, match.groups[2]?.range?.first ?: match.range.first) - 1
                diagnostics += analyzeJsLike(path, jsBody, lineOffset = baseLine)
            }
        }

        return diagnostics
    }

    fun analyzeCss(
        path: String,
        content: String,
        lineOffset: Int = 0
    ): List<CodeDiagnostic> {
        if (content.isBlank()) return emptyList()
        val diagnostics = mutableListOf<CodeDiagnostic>()

        var line = 1 + lineOffset
        var col = 1
        var braceDepth = 0
        val braceOpenLines = ArrayDeque<Int>()
        var inBlockComment = false
        var commentStartLine = 1 + lineOffset
        var inStringQuote: Char? = null
        var stringStartLine = 1 + lineOffset

        var i = 0
        while (i < content.length) {
            val ch = content[i]
            val next = content.getOrNull(i + 1)

            if (inBlockComment) {
                if (ch == '*' && next == '/') {
                    inBlockComment = false
                    i += 2
                    col += 2
                    continue
                }
            } else if (inStringQuote != null) {
                if (ch == '\\' && next != null) {
                    i += 2
                    col += 2
                    continue
                }
                if (ch == '\n') {
                    diagnostics += diagnostic(
                        filePath = path,
                        lineNumber = stringStartLine,
                        severity = DiagnosticSeverity.ERROR,
                        code = "CSS_UNCLOSED_STRING",
                        message = "Unclosed CSS string literal ($inStringQuote).",
                        suggestion = "Close the string with $inStringQuote."
                    )
                    inStringQuote = null
                } else if (ch == inStringQuote) {
                    inStringQuote = null
                }
            } else {
                when {
                    ch == '/' && next == '*' -> {
                        inBlockComment = true
                        commentStartLine = line
                        i += 2
                        col += 2
                        continue
                    }
                    ch == '"' || ch == '\'' -> {
                        inStringQuote = ch
                        stringStartLine = line
                    }
                    ch == '{' -> {
                        braceDepth++
                        braceOpenLines.addLast(line)
                    }
                    ch == '}' -> {
                        if (braceDepth == 0) {
                            diagnostics += diagnostic(
                                filePath = path,
                                lineNumber = line,
                                column = col,
                                severity = DiagnosticSeverity.ERROR,
                                code = "CSS_UNEXPECTED_BRACE",
                                message = "Unexpected closing brace '}' with no matching '{'.",
                                suggestion = "Remove the extra '}' or add a matching selector block."
                            )
                        } else {
                            braceDepth--
                            if (braceOpenLines.isNotEmpty()) braceOpenLines.removeLast()
                        }
                    }
                }
            }

            if (ch == '\n') {
                line++
                col = 1
            } else {
                col++
            }
            i++
        }

        if (inBlockComment) {
            diagnostics += diagnostic(
                filePath = path,
                lineNumber = commentStartLine,
                severity = DiagnosticSeverity.ERROR,
                code = "CSS_UNCLOSED_COMMENT",
                message = "Unclosed CSS comment '/*'.",
                suggestion = "Close the comment block with '*/'."
            )
        }
        if (inStringQuote != null) {
            diagnostics += diagnostic(
                filePath = path,
                lineNumber = stringStartLine,
                severity = DiagnosticSeverity.ERROR,
                code = "CSS_UNCLOSED_STRING",
                message = "Unclosed CSS string literal.",
                suggestion = "Add the closing quote."
            )
        }
        while (braceOpenLines.isNotEmpty()) {
            val openLine = braceOpenLines.removeLast()
            diagnostics += diagnostic(
                filePath = path,
                lineNumber = openLine,
                severity = DiagnosticSeverity.ERROR,
                code = "CSS_UNCLOSED_BRACE",
                message = "Unclosed CSS rule block '{'.",
                suggestion = "Add a matching '}' to close the CSS block."
            )
        }

        return diagnostics
    }

    fun analyzeJsLike(
        path: String,
        content: String,
        lineOffset: Int = 0
    ): List<CodeDiagnostic> {
        if (content.isBlank()) return emptyList()
        val diagnostics = mutableListOf<CodeDiagnostic>()

        data class BracketEntry(val openChar: Char, val line: Int, val col: Int)
        val stack = ArrayDeque<BracketEntry>()

        var line = 1 + lineOffset
        var col = 1
        var inLineComment = false
        var inBlockComment = false
        var commentStartLine = line
        var inQuote: Char? = null
        var quoteStartLine = line
        var inTemplate = false
        var templateStartLine = line
        var templateExprDepth = 0
        var inRegex = false
        var inRegexCharClass = false
        var prevNonSpace: Char? = null

        var i = 0
        while (i < content.length) {
            val ch = content[i]
            val next = content.getOrNull(i + 1)

            when {
                inLineComment -> {
                    if (ch == '\n') {
                        inLineComment = false
                    }
                }
                inBlockComment -> {
                    if (ch == '*' && next == '/') {
                        inBlockComment = false
                        i += 2
                        col += 2
                        continue
                    }
                }
                inQuote != null -> {
                    if (ch == '\\' && next != null) {
                        i += 2
                        col += 2
                        if (next == '\n') {
                            line++
                            col = 1
                        }
                        continue
                    }
                    if (ch == '\n') {
                        diagnostics += diagnostic(
                            filePath = path,
                            lineNumber = quoteStartLine,
                            severity = DiagnosticSeverity.ERROR,
                            code = "JS_UNCLOSED_STRING",
                            message = "Unclosed string literal starting on line $quoteStartLine.",
                            suggestion = "Close the string with $inQuote before the end of the line."
                        )
                        inQuote = null
                    } else if (ch == inQuote) {
                        inQuote = null
                        prevNonSpace = ch
                    }
                }
                inRegex -> {
                    if (ch == '\\' && next != null) {
                        i += 2
                        col += 2
                        continue
                    }
                    if (ch == '\n') {
                        inRegex = false
                        inRegexCharClass = false
                    } else if (ch == '[') {
                        inRegexCharClass = true
                    } else if (ch == ']') {
                        inRegexCharClass = false
                    } else if (ch == '/' && !inRegexCharClass) {
                        inRegex = false
                        prevNonSpace = ')'
                    }
                }
                inTemplate && templateExprDepth == 0 -> {
                    if (ch == '\\' && next != null) {
                        i += 2
                        col += 2
                        if (next == '\n') {
                            line++
                            col = 1
                        }
                        continue
                    }
                    if (ch == '$' && next == '{') {
                        templateExprDepth = 1
                        stack.addLast(BracketEntry('{', line, col))
                        i += 2
                        col += 2
                        prevNonSpace = '{'
                        continue
                    }
                    if (ch == '`') {
                        inTemplate = false
                        prevNonSpace = '`'
                    }
                }
                else -> {
                    when {
                        ch == '/' && next == '/' -> {
                            inLineComment = true
                            i += 2
                            col += 2
                            continue
                        }
                        ch == '/' && next == '*' -> {
                            inBlockComment = true
                            commentStartLine = line
                            i += 2
                            col += 2
                            continue
                        }
                        ch == '/' && canStartRegexLiteral(prevNonSpace) -> {
                            inRegex = true
                            inRegexCharClass = false
                        }
                        ch == '\'' || ch == '"' -> {
                            inQuote = ch
                            quoteStartLine = line
                        }
                        ch == '`' -> {
                            inTemplate = true
                            templateStartLine = line
                        }
                        ch == '(' || ch == '{' || ch == '[' -> {
                            if (inTemplate && ch == '{') templateExprDepth++
                            stack.addLast(BracketEntry(ch, line, col))
                            prevNonSpace = ch
                        }
                        ch == ')' || ch == '}' || ch == ']' -> {
                            val expectedOpen = when (ch) {
                                ')' -> '('
                                '}' -> '{'
                                else -> '['
                            }
                            if (stack.isEmpty()) {
                                diagnostics += diagnostic(
                                    filePath = path,
                                    lineNumber = line,
                                    column = col,
                                    severity = DiagnosticSeverity.ERROR,
                                    code = "JS_UNEXPECTED_TOKEN",
                                    message = "Unexpected '$ch' with no matching '$expectedOpen'.",
                                    suggestion = "Remove the stray '$ch' or check surrounding blocks."
                                )
                            } else {
                                val top = stack.last()
                                if (top.openChar == expectedOpen) {
                                    stack.removeLast()
                                    if (inTemplate && ch == '}' && templateExprDepth > 0) {
                                        templateExprDepth--
                                    }
                                } else {
                                    diagnostics += diagnostic(
                                        filePath = path,
                                        lineNumber = line,
                                        column = col,
                                        severity = DiagnosticSeverity.ERROR,
                                        code = "JS_MISMATCHED_BRACKET",
                                        message = "Mismatched '$ch'; expected closing match for '${top.openChar}' from line ${top.line}.",
                                        suggestion = "Close '${top.openChar}' before '$ch'."
                                    )
                                    val matchIdx = stack.indexOfLast { it.openChar == expectedOpen }
                                    if (matchIdx != -1) {
                                        while (stack.size > matchIdx) {
                                            val popped = stack.removeLast()
                                            if (inTemplate && popped.openChar == '{' && templateExprDepth > 0) {
                                                templateExprDepth--
                                            }
                                        }
                                    }
                                }
                            }
                            prevNonSpace = ch
                        }
                        !ch.isWhitespace() -> {
                            prevNonSpace = ch
                        }
                    }
                }
            }

            if (ch == '\n') {
                line++
                col = 1
            } else {
                col++
            }
            i++
        }

        if (inBlockComment) {
            diagnostics += diagnostic(
                filePath = path,
                lineNumber = commentStartLine,
                severity = DiagnosticSeverity.ERROR,
                code = "JS_UNCLOSED_COMMENT",
                message = "Unclosed block comment '/*'.",
                suggestion = "Add '*/' to close the comment."
            )
        }
        if (inQuote != null) {
            diagnostics += diagnostic(
                filePath = path,
                lineNumber = quoteStartLine,
                severity = DiagnosticSeverity.ERROR,
                code = "JS_UNCLOSED_STRING",
                message = "Unclosed string literal.",
                suggestion = "Add the closing quote."
            )
        }
        if (inTemplate) {
            diagnostics += diagnostic(
                filePath = path,
                lineNumber = templateStartLine,
                severity = DiagnosticSeverity.ERROR,
                code = "JS_UNCLOSED_TEMPLATE",
                message = "Unclosed template literal '`'.",
                suggestion = "Add a closing backtick '`' for the template string."
            )
        }
        while (stack.isNotEmpty()) {
            val unclosed = stack.removeLast()
            val closer = when (unclosed.openChar) {
                '(' -> ')'
                '{' -> '}'
                else -> ']'
            }
            diagnostics += diagnostic(
                filePath = path,
                lineNumber = unclosed.line,
                column = unclosed.col,
                severity = DiagnosticSeverity.ERROR,
                code = "JS_UNCLOSED_BRACKET",
                message = "Unclosed '${unclosed.openChar}'.",
                suggestion = "Add a matching '$closer'."
            )
        }

        return diagnostics
    }

    fun analyzeJson(path: String, content: String): List<CodeDiagnostic> {
        if (content.isBlank()) {
            return listOf(
                diagnostic(
                    filePath = path,
                    lineNumber = 1,
                    severity = DiagnosticSeverity.ERROR,
                    code = "JSON_EMPTY",
                    message = "JSON file is empty.",
                    suggestion = "Provide a valid JSON object or array (e.g. {})."
                )
            )
        }
        return try {
            AppJson.parseToJsonElement(content)
            emptyList()
        } catch (e: SerializationException) {
            val rawMsg = e.message.orEmpty()
            val offset = Regex("offset\\s+(\\d+)", RegexOption.IGNORE_CASE)
                .find(rawMsg)?.groupValues?.getOrNull(1)?.toIntOrNull()
            val lineFromMsg = Regex("line\\s+(\\d+)", RegexOption.IGNORE_CASE)
                .find(rawMsg)?.groupValues?.getOrNull(1)?.toIntOrNull()
            val (line, col) = when {
                lineFromMsg != null -> lineFromMsg to 1
                offset != null -> lineAndColumnAt(content, offset.coerceIn(0, content.length))
                else -> 1 to 1
            }
            listOf(
                diagnostic(
                    filePath = path,
                    lineNumber = line,
                    column = col,
                    severity = DiagnosticSeverity.ERROR,
                    code = "JSON_SYNTAX",
                    message = rawMsg.lineSequence().firstOrNull()?.take(140) ?: "Invalid JSON syntax.",
                    suggestion = "Check for trailing commas, missing quotes around keys, or unclosed braces."
                )
            )
        } catch (e: Exception) {
            listOf(
                diagnostic(
                    filePath = path,
                    lineNumber = 1,
                    severity = DiagnosticSeverity.ERROR,
                    code = "JSON_SYNTAX",
                    message = e.localizedMessage ?: "Invalid JSON syntax.",
                    suggestion = "Validate JSON syntax."
                )
            )
        }
    }

    fun analyzeXml(path: String, content: String): List<CodeDiagnostic> {
        if (content.isBlank()) {
            return listOf(
                diagnostic(
                    filePath = path,
                    lineNumber = 1,
                    severity = DiagnosticSeverity.WARNING,
                    code = "XML_EMPTY",
                    message = "$path is empty.",
                    suggestion = "Add a root XML element."
                )
            )
        }

        val diagnostics = mutableListOf<CodeDiagnostic>()

        var searchIdx = 0
        while (searchIdx < content.length) {
            val openComment = content.indexOf("<!--", startIndex = searchIdx)
            if (openComment == -1) break
            val closeComment = content.indexOf("-->", startIndex = openComment + 4)
            if (closeComment == -1) {
                diagnostics += diagnostic(
                    filePath = path,
                    lineNumber = lineAt(content, openComment),
                    severity = DiagnosticSeverity.ERROR,
                    code = "XML_UNCLOSED_COMMENT",
                    message = "Unclosed XML comment '<!--'.",
                    suggestion = "Close the comment with '-->'."
                )
                break
            }
            searchIdx = closeComment + 3
        }

        val cleaned = maskRegions(content, Regex("""<!--[\s\S]*?-->|<!\[CDATA\[[\s\S]*?\]\]>|<\?[\s\S]*?\?>"""))
        val stack = ArrayDeque<Pair<String, Int>>()
        var rootCount = 0

        HTML_TAG_REGEX.findAll(cleaned).forEach { match ->
            val isClosing = match.groupValues[1] == "/"
            val tagName = match.groupValues[2]
            val attrs = match.groupValues[3]
            val isSelfClosing = match.groupValues[4] == "/"
            if (tagName.startsWith("!")) return@forEach

            val line = lineAt(content, match.range.first)
            if (!isClosing && hasUnbalancedQuotesInTagAttrs(attrs)) {
                diagnostics += diagnostic(
                    filePath = path,
                    lineNumber = line,
                    severity = DiagnosticSeverity.ERROR,
                    code = "XML_UNCLOSED_ATTR_QUOTE",
                    message = "Unclosed attribute quote in <$tagName>.",
                    suggestion = "Add matching opening and closing quotes."
                )
            }

            if (isClosing) {
                if (stack.isEmpty()) {
                    diagnostics += diagnostic(
                        filePath = path,
                        lineNumber = line,
                        severity = DiagnosticSeverity.ERROR,
                        code = "XML_UNEXPECTED_CLOSING_TAG",
                        message = "Unexpected closing tag </$tagName>.",
                        suggestion = "Remove </$tagName> or add matching <$tagName>."
                    )
                } else if (stack.last().first == tagName) {
                    stack.removeLast()
                } else {
                    val top = stack.last()
                    diagnostics += diagnostic(
                        filePath = path,
                        lineNumber = line,
                        severity = DiagnosticSeverity.ERROR,
                        code = "XML_MISMATCHED_TAG",
                        message = "Mismatched XML tag </$tagName>; expected </${top.first}>.",
                        suggestion = "Close <${top.first}> before </$tagName>."
                    )
                    val idx = stack.indexOfLast { it.first == tagName }
                    if (idx != -1) {
                        while (stack.size > idx) stack.removeLast()
                    }
                }
            } else if (!isSelfClosing) {
                if (stack.isEmpty()) rootCount++
                stack.addLast(tagName to line)
            } else {
                if (stack.isEmpty()) rootCount++
            }
        }

        while (stack.isNotEmpty()) {
            val unclosed = stack.removeLast()
            diagnostics += diagnostic(
                filePath = path,
                lineNumber = unclosed.second,
                severity = DiagnosticSeverity.ERROR,
                code = "XML_UNCLOSED_TAG",
                message = "Unclosed XML tag <${unclosed.first}>.",
                suggestion = "Add </${unclosed.first}>."
            )
        }

        if (rootCount == 0 && diagnostics.none { it.severity == DiagnosticSeverity.ERROR }) {
            diagnostics += diagnostic(
                filePath = path,
                lineNumber = 1,
                severity = DiagnosticSeverity.ERROR,
                code = "XML_NO_ROOT",
                message = "XML file has no root element.",
                suggestion = "Add a root tag such as <resources> or <manifest>."
            )
        }

        return diagnostics
    }

    fun analyzeKotlinOrGradle(
        path: String,
        content: String,
        isNativeProject: Boolean = true
    ): List<CodeDiagnostic> {
        if (content.isBlank()) {
            return listOf(
                diagnostic(
                    filePath = path,
                    lineNumber = 1,
                    severity = DiagnosticSeverity.WARNING,
                    code = "KT_EMPTY_FILE",
                    message = "$path is empty.",
                    suggestion = "Add Kotlin or Gradle configuration code."
                )
            )
        }

        val diagnostics = mutableListOf<CodeDiagnostic>()
        data class BracketEntry(val openChar: Char, val line: Int, val col: Int)
        val stack = ArrayDeque<BracketEntry>()

        var line = 1
        var col = 1
        var inLineComment = false
        var blockCommentDepth = 0
        var blockCommentStartLine = 1
        var inTripleString = false
        var tripleStringStartLine = 1
        var inQuote: Char? = null
        var quoteStartLine = 1
        data class TemplateFrame(val resumeTriple: Boolean, var braceDepth: Int)
        val templateStack = ArrayDeque<TemplateFrame>()

        var i = 0
        while (i < content.length) {
            val ch = content[i]
            val next = content.getOrNull(i + 1)
            val next2 = content.getOrNull(i + 2)

            when {
                inLineComment -> {
                    if (ch == '\n') inLineComment = false
                }
                blockCommentDepth > 0 -> {
                    if (ch == '/' && next == '*') {
                        blockCommentDepth++
                        i += 2
                        col += 2
                        continue
                    } else if (ch == '*' && next == '/') {
                        blockCommentDepth--
                        i += 2
                        col += 2
                        continue
                    }
                }
                inTripleString -> {
                    if (ch == '"' && next == '"' && next2 == '"') {
                        inTripleString = false
                        i += 3
                        col += 3
                        continue
                    } else if (ch == '$' && next == '{') {
                        templateStack.addLast(TemplateFrame(resumeTriple = true, braceDepth = 1))
                        stack.addLast(BracketEntry('{', line, col + 1))
                        inTripleString = false
                        i += 2
                        col += 2
                        continue
                    }
                }
                inQuote != null -> {
                    if (ch == '\\' && next != null) {
                        i += 2
                        col += 2
                        continue
                    }
                    if (inQuote == '"' && ch == '$' && next == '{') {
                        templateStack.addLast(TemplateFrame(resumeTriple = false, braceDepth = 1))
                        stack.addLast(BracketEntry('{', line, col + 1))
                        inQuote = null
                        i += 2
                        col += 2
                        continue
                    }
                    if (ch == '\n') {
                        diagnostics += diagnostic(
                            filePath = path,
                            lineNumber = quoteStartLine,
                            severity = DiagnosticSeverity.ERROR,
                            code = "KT_UNCLOSED_STRING",
                            message = "Unclosed string or character literal on line $quoteStartLine.",
                            suggestion = "Close the literal with $inQuote."
                        )
                        inQuote = null
                    } else if (ch == inQuote) {
                        inQuote = null
                    }
                }
                else -> {
                    when {
                        ch == '/' && next == '/' -> {
                            inLineComment = true
                            i += 2
                            col += 2
                            continue
                        }
                        ch == '/' && next == '*' -> {
                            blockCommentDepth = 1
                            blockCommentStartLine = line
                            i += 2
                            col += 2
                            continue
                        }
                        ch == '"' && next == '"' && next2 == '"' -> {
                            inTripleString = true
                            tripleStringStartLine = line
                            i += 3
                            col += 3
                            continue
                        }
                        ch == '"' || ch == '\'' -> {
                            inQuote = ch
                            quoteStartLine = line
                        }
                        ch == '{' || ch == '(' || ch == '[' -> {
                            if (ch == '{' && templateStack.isNotEmpty()) {
                                templateStack.last().braceDepth++
                            }
                            stack.addLast(BracketEntry(ch, line, col))
                        }
                        ch == '}' || ch == ')' || ch == ']' -> {
                            val expectedOpen = when (ch) {
                                '}' -> '{'
                                ')' -> '('
                                else -> '['
                            }
                            if (stack.isEmpty()) {
                                diagnostics += diagnostic(
                                    filePath = path,
                                    lineNumber = line,
                                    column = col,
                                    severity = DiagnosticSeverity.ERROR,
                                    code = "KT_UNEXPECTED_BRACKET",
                                    message = "Unexpected '$ch' with no matching '$expectedOpen'.",
                                    suggestion = "Remove the stray '$ch'."
                                )
                            } else {
                                val top = stack.last()
                                if (top.openChar == expectedOpen) {
                                    stack.removeLast()
                                    if (ch == '}' && templateStack.isNotEmpty()) {
                                        val frame = templateStack.last()
                                        frame.braceDepth--
                                        if (frame.braceDepth == 0) {
                                            templateStack.removeLast()
                                            if (frame.resumeTriple) {
                                                inTripleString = true
                                                tripleStringStartLine = line
                                            } else {
                                                inQuote = '"'
                                                quoteStartLine = line
                                            }
                                        }
                                    }
                                } else {
                                    diagnostics += diagnostic(
                                        filePath = path,
                                        lineNumber = line,
                                        column = col,
                                        severity = DiagnosticSeverity.ERROR,
                                        code = "KT_MISMATCHED_BRACKET",
                                        message = "Mismatched '$ch'; expected match for '${top.openChar}' from line ${top.line}.",
                                        suggestion = "Check braces or parentheses around line ${top.line}."
                                    )
                                    val idx = stack.indexOfLast { it.openChar == expectedOpen }
                                    if (idx != -1) {
                                        while (stack.size > idx) stack.removeLast()
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (ch == '\n') {
                line++
                col = 1
            } else {
                col++
            }
            i++
        }

        if (blockCommentDepth > 0) {
            diagnostics += diagnostic(
                filePath = path,
                lineNumber = blockCommentStartLine,
                severity = DiagnosticSeverity.ERROR,
                code = "KT_UNCLOSED_COMMENT",
                message = "Unclosed block comment '/*'.",
                suggestion = "Add '*/' to close the comment."
            )
        }
        if (inTripleString) {
            diagnostics += diagnostic(
                filePath = path,
                lineNumber = tripleStringStartLine,
                severity = DiagnosticSeverity.ERROR,
                code = "KT_UNCLOSED_MULTILINE_STRING",
                message = "Unclosed multi-line string '\"\"\"'.",
                suggestion = "Close with '\"\"\"'."
            )
        }
        if (inQuote != null) {
            diagnostics += diagnostic(
                filePath = path,
                lineNumber = quoteStartLine,
                severity = DiagnosticSeverity.ERROR,
                code = "KT_UNCLOSED_STRING",
                message = "Unclosed literal.",
                suggestion = "Close the string literal."
            )
        }
        while (stack.isNotEmpty()) {
            val unclosed = stack.removeLast()
            val closer = when (unclosed.openChar) {
                '{' -> '}'
                '(' -> ')'
                else -> ']'
            }
            diagnostics += diagnostic(
                filePath = path,
                lineNumber = unclosed.line,
                column = unclosed.col,
                severity = DiagnosticSeverity.ERROR,
                code = "KT_UNCLOSED_BRACKET",
                message = "Unclosed '${unclosed.openChar}'.",
                suggestion = "Add matching '$closer'."
            )
        }

        if (isNativeProject && path.endsWith(".kt", ignoreCase = true) &&
            !content.lineSequence().any { it.trimStart().startsWith("package ") }
        ) {
            diagnostics += diagnostic(
                filePath = path,
                lineNumber = 1,
                severity = DiagnosticSeverity.WARNING,
                code = "KT_MISSING_PACKAGE",
                message = "Kotlin file is missing a package declaration.",
                suggestion = "Add 'package com.apkgod.nativeapp' at the top of the file."
            )
        }

        return diagnostics
    }

    private fun maskHtmlNonMarkupRegions(content: String): String {
        var result = maskRegions(content, Regex("""<!--[\s\S]*?-->"""))
        result = maskTagBodies(result, "script")
        result = maskTagBodies(result, "style")
        return result
    }

    private fun maskTagBodies(content: String, tagName: String): String {
        val regex = Regex("""(<$tagName\b[^>]*>)([\s\S]*?)(</$tagName>)""", RegexOption.IGNORE_CASE)
        val sb = StringBuilder(content)
        regex.findAll(content).forEach { match ->
            val bodyGroup = match.groups[2] ?: return@forEach
            for (idx in bodyGroup.range) {
                if (sb[idx] != '\n') sb[idx] = ' '
            }
        }
        return sb.toString()
    }

    private fun maskRegions(content: String, regex: Regex): String {
        val sb = StringBuilder(content)
        regex.findAll(content).forEach { match ->
            for (idx in match.range) {
                if (sb[idx] != '\n') sb[idx] = ' '
            }
        }
        return sb.toString()
    }

    private fun hasUnbalancedQuotesInTagAttrs(attrs: String): Boolean {
        var quote: Char? = null
        for (ch in attrs) {
            if (quote == null) {
                if (ch == '"' || ch == '\'') quote = ch
            } else if (ch == quote) {
                quote = null
            }
        }
        return quote != null
    }

    private fun canStartRegexLiteral(prevNonSpace: Char?): Boolean =
        prevNonSpace == null || prevNonSpace in setOf('(', '[', '{', ',', ';', ':', '=', '!', '&', '|', '?', '~', '+', '-', '*', '%')

    private fun lineAt(text: String, offset: Int): Int {
        val safe = offset.coerceIn(0, text.length)
        var line = 1
        for (i in 0 until safe) {
            if (text[i] == '\n') line++
        }
        return line
    }

    private fun lineAndColumnAt(text: String, offset: Int): Pair<Int, Int> {
        val safe = offset.coerceIn(0, text.length)
        var line = 1
        var lastNl = -1
        for (i in 0 until safe) {
            if (text[i] == '\n') {
                line++
                lastNl = i
            }
        }
        return line to ((safe - lastNl).coerceAtLeast(1))
    }

    private fun severityWeight(severity: DiagnosticSeverity): Int = when (severity) {
        DiagnosticSeverity.ERROR -> 0
        DiagnosticSeverity.WARNING -> 1
        DiagnosticSeverity.INFO -> 2
    }

    private fun diagnostic(
        filePath: String,
        lineNumber: Int,
        column: Int = 1,
        severity: DiagnosticSeverity,
        code: String,
        message: String,
        suggestion: String = ""
    ): CodeDiagnostic {
        val safeLine = lineNumber.coerceAtLeast(1)
        val safeColumn = column.coerceAtLeast(1)
        return CodeDiagnostic(
            id = "STATIC:${filePath}:${safeLine}:${safeColumn}:${code}:${message.hashCode()}",
            filePath = filePath,
            lineNumber = safeLine,
            column = safeColumn,
            severity = severity,
            source = DiagnosticSource.STATIC,
            code = code,
            message = message,
            suggestion = suggestion
        )
    }
}
