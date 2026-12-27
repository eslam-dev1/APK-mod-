package com.example.apkgod.data

import androidx.compose.ui.text.TextRange

object CodeFormatter {

    fun format(code: String, filePath: String): String {
        if (code.isBlank()) return code
        val lower = filePath.lowercase()
        return when {
            lower.endsWith(".html") -> formatHtml(code)
            lower.endsWith(".css") -> formatCss(code)
            lower.endsWith(".js") -> formatJavascript(code)
            lower.endsWith(".kt") || lower.endsWith(".java") || lower.endsWith(".xml") || lower.endsWith(".gradle") || lower.endsWith(".kts") -> formatGenericCode(code)
            else -> formatGenericCode(code)
        }
    }

    fun formatGenericCode(code: String): String {
        val lines = code.replace("\r\n", "\n").replace("\r", "\n").lines()
        val out = StringBuilder()
        var indentLevel = 0
        val indentStr = "    "

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                if (out.isNotEmpty() && !out.endsWith("\n\n")) {
                    out.append("\n")
                }
                continue
            }

            if (line.startsWith("}") || line.startsWith(")") || line.startsWith("]") || line.startsWith("</")) {
                indentLevel = (indentLevel - 1).coerceAtLeast(0)
            }

            out.append(indentStr.repeat(indentLevel)).append(line).append("\n")

            val openCount = line.count { it == '{' || it == '(' || it == '[' }
            val closeCount = line.count { it == '}' || it == ')' || it == ']' }
            val net = openCount - closeCount

            if (line.startsWith("}") || line.startsWith(")") || line.startsWith("]")) {
                if (net > 0) {
                    indentLevel += net
                }
            } else if (net > 0) {
                indentLevel += net
            }
        }

        return out.toString().trimEnd() + "\n"
    }

    fun formatHtml(html: String): String {
        val lines = html.lines()
        val out = StringBuilder()
        var indentLevel = 0
        val indentStr = "  "
        val voidElements = setOf(
            "area", "base", "br", "col", "embed", "hr", "img", "input",
            "link", "meta", "param", "source", "track", "wbr", "!doctype"
        )

        var inScript = false
        var inStyle = false
        val scriptBuffer = StringBuilder()
        val styleBuffer = StringBuilder()

        var i = 0
        while (i < lines.size) {
            val rawLine = lines[i].trim()
            if (rawLine.isEmpty()) {
                if (out.isNotEmpty() && !out.endsWith("\n\n")) {
                    out.append("\n")
                }
                i++
                continue
            }

            val lowerLine = rawLine.lowercase()

            if (inScript) {
                if (lowerLine.contains("</script>")) {
                    inScript = false
                    val formattedJs = formatJavascript(scriptBuffer.toString().trim())
                    val scriptIndented = formattedJs.lines().joinToString("\n") { line ->
                        if (line.isBlank()) "" else indentStr.repeat(indentLevel) + line
                    }
                    if (scriptIndented.isNotBlank()) {
                        out.append(scriptIndented).append("\n")
                    }
                    scriptBuffer.clear()
                    indentLevel = (indentLevel - 1).coerceAtLeast(0)
                    out.append(indentStr.repeat(indentLevel)).append("</script>\n")
                } else {
                    scriptBuffer.append(rawLine).append("\n")
                }
                i++
                continue
            }

            if (inStyle) {
                if (lowerLine.contains("</style>")) {
                    inStyle = false
                    val formattedCss = formatCss(styleBuffer.toString().trim())
                    val styleIndented = formattedCss.lines().joinToString("\n") { line ->
                        if (line.isBlank()) "" else indentStr.repeat(indentLevel) + line
                    }
                    if (styleIndented.isNotBlank()) {
                        out.append(styleIndented).append("\n")
                    }
                    styleBuffer.clear()
                    indentLevel = (indentLevel - 1).coerceAtLeast(0)
                    out.append(indentStr.repeat(indentLevel)).append("</style>\n")
                } else {
                    styleBuffer.append(rawLine).append("\n")
                }
                i++
                continue
            }

            if (lowerLine.startsWith("<script") && !lowerLine.contains("</script>")) {
                out.append(indentStr.repeat(indentLevel)).append(rawLine).append("\n")
                indentLevel++
                inScript = true
                scriptBuffer.clear()
                i++
                continue
            }

            if (lowerLine.startsWith("<style") && !lowerLine.contains("</style>")) {
                out.append(indentStr.repeat(indentLevel)).append(rawLine).append("\n")
                indentLevel++
                inStyle = true
                styleBuffer.clear()
                i++
                continue
            }

            // Normal HTML line
            val isClosingTag = rawLine.startsWith("</")
            val isOpeningTag = rawLine.startsWith("<") && !isClosingTag && !rawLine.startsWith("<!--") && !rawLine.startsWith("<!")
            val isComment = rawLine.startsWith("<!--")

            if (isClosingTag) {
                indentLevel = (indentLevel - 1).coerceAtLeast(0)
            }

            out.append(indentStr.repeat(indentLevel)).append(rawLine).append("\n")

            if (isOpeningTag && !isComment) {
                val tagMatch = Regex("<([a-zA-Z0-9!?-]+)").find(rawLine)
                val tagName = tagMatch?.groupValues?.get(1)?.lowercase() ?: ""
                val isSelfClosing = rawLine.endsWith("/>") || tagName in voidElements
                val hasMatchingClose = rawLine.contains("</$tagName>", ignoreCase = true)

                if (!isSelfClosing && !hasMatchingClose && tagName.isNotBlank()) {
                    indentLevel++
                }
            }

            i++
        }

        return out.toString().trimEnd() + "\n"
    }

    fun formatCss(css: String): String {
        val out = StringBuilder()
        var indentLevel = 0
        val indentStr = "  "

        val cleaned = css.replace("\r\n", "\n").replace("\r", "\n")
        val lines = cleaned.lines()

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                if (out.isNotEmpty() && !out.endsWith("\n\n")) {
                    out.append("\n")
                }
                continue
            }

            if (line.startsWith("}")) {
                indentLevel = (indentLevel - 1).coerceAtLeast(0)
            }

            val formattedLine = when {
                line.contains(":") && !line.startsWith("@") && !line.startsWith("/*") && indentLevel > 0 -> {
                    val parts = line.split(":", limit = 2)
                    if (parts.size == 2) {
                        val prop = parts[0].trim()
                        val value = parts[1].trim()
                        "$prop: $value"
                    } else {
                        line
                    }
                }
                line.endsWith("{") -> {
                    val selector = line.removeSuffix("{").trim()
                    "$selector {"
                }
                else -> line
            }

            out.append(indentStr.repeat(indentLevel)).append(formattedLine).append("\n")

            if (line.endsWith("{")) {
                indentLevel++
            }
        }

        return out.toString().trimEnd() + "\n"
    }

    fun formatJavascript(js: String): String {
        val out = StringBuilder()
        var indentLevel = 0
        val indentStr = "  "

        val cleaned = js.replace("\r\n", "\n").replace("\r", "\n")
        val lines = cleaned.lines()

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                if (out.isNotEmpty() && !out.endsWith("\n\n")) {
                    out.append("\n")
                }
                continue
            }

            if (line.startsWith("}") || line.startsWith("]") || line.startsWith(");") || line.startsWith("})")) {
                indentLevel = (indentLevel - 1).coerceAtLeast(0)
            }

            out.append(indentStr.repeat(indentLevel)).append(line).append("\n")

            val openCount = line.count { it == '{' || it == '[' }
            val closeCount = line.count { it == '}' || it == ']' }
            val netOpen = openCount - closeCount

            if (line.startsWith("}") || line.startsWith("]")) {
                if (netOpen > 0) {
                    indentLevel += netOpen
                }
            } else if (netOpen > 0) {
                indentLevel += netOpen
            }
        }

        return out.toString().trimEnd() + "\n"
    }

    fun toggleComment(
        code: String,
        selection: TextRange,
        filePath: String
    ): Pair<String, TextRange> {
        val lower = filePath.lowercase()
        val lines = code.lines().toMutableList()
        val isHtml = lower.endsWith(".html")
        val isCss = lower.endsWith(".css")

        val safeStart = selection.min.coerceIn(0, code.length)
        val safeEnd = selection.max.coerceIn(0, code.length)

        val startLine = code.substring(0, safeStart).count { it == '\n' }
        val endLine = code.substring(0, safeEnd).count { it == '\n' }

        var offsetShift = 0

        for (idx in startLine..endLine.coerceAtMost(lines.lastIndex)) {
            val line = lines[idx]
            val trimmed = line.trimStart()
            val leadingWhitespace = line.substring(0, line.length - trimmed.length)

            val newLine = when {
                isHtml -> {
                    if (trimmed.startsWith("<!--") && trimmed.endsWith("-->")) {
                        val unwrapped = trimmed.removePrefix("<!--").removeSuffix("-->").trim()
                        leadingWhitespace + unwrapped
                    } else {
                        "$leadingWhitespace<!-- $trimmed -->"
                    }
                }
                isCss -> {
                    if (trimmed.startsWith("/*") && trimmed.endsWith("*/")) {
                        val unwrapped = trimmed.removePrefix("/*").removeSuffix("*/").trim()
                        leadingWhitespace + unwrapped
                    } else {
                        "$leadingWhitespace/* $trimmed */"
                    }
                }
                else -> {
                    if (trimmed.startsWith("//")) {
                        leadingWhitespace + trimmed.removePrefix("//").trimStart()
                    } else {
                        "$leadingWhitespace// $trimmed"
                    }
                }
            }
            offsetShift += (newLine.length - line.length)
            lines[idx] = newLine
        }

        val updatedCode = lines.joinToString("\n")
        val newEnd = (safeEnd + offsetShift).coerceIn(0, updatedCode.length)
        return updatedCode to TextRange(safeStart, newEnd)
    }

    fun indentLines(
        code: String,
        selection: TextRange,
        outdent: Boolean = false
    ): Pair<String, TextRange> {
        val lines = code.lines().toMutableList()
        val safeStart = selection.min.coerceIn(0, code.length)
        val safeEnd = selection.max.coerceIn(0, code.length)

        val startLine = code.substring(0, safeStart).count { it == '\n' }
        val endLine = code.substring(0, safeEnd).count { it == '\n' }

        var shift = 0
        val indentUnit = "  "

        for (idx in startLine..endLine.coerceAtMost(lines.lastIndex)) {
            val line = lines[idx]
            val newLine = if (outdent) {
                if (line.startsWith(indentUnit)) {
                    shift -= indentUnit.length
                    line.removePrefix(indentUnit)
                } else if (line.startsWith(" ")) {
                    shift -= 1
                    line.removePrefix(" ")
                } else {
                    line
                }
            } else {
                shift += indentUnit.length
                indentUnit + line
            }
            lines[idx] = newLine
        }

        val updatedCode = lines.joinToString("\n")
        val newStart = (safeStart + if (outdent) -indentUnit.length else indentUnit.length).coerceIn(0, updatedCode.length)
        val newEnd = (safeEnd + shift).coerceIn(newStart, updatedCode.length)
        return updatedCode to TextRange(newStart, newEnd)
    }
}
