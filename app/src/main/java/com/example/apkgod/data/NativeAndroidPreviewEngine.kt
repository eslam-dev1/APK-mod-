package com.example.apkgod.data

enum class NativeButtonStyle {
    FILLED,
    TONAL,
    OUTLINED,
    TEXT
}

sealed interface NativeUiNode {
    data class TopBar(
        val title: String,
        val subtitle: String = "",
        val hasBack: Boolean = false
    ) : NativeUiNode

    data class SearchField(
        val placeholder: String
    ) : NativeUiNode

    data class ChipRow(
        val labels: List<String>
    ) : NativeUiNode

    data class Heading(
        val level: Int,
        val text: String
    ) : NativeUiNode

    data class BodyText(
        val text: String,
        val isMuted: Boolean = false
    ) : NativeUiNode

    data class TextInput(
        val id: String,
        val label: String,
        val placeholder: String,
        val isMultiline: Boolean = false
    ) : NativeUiNode

    data class ButtonNode(
        val id: String,
        val label: String,
        val style: NativeButtonStyle = NativeButtonStyle.FILLED
    ) : NativeUiNode

    data class SwitchNode(
        val id: String,
        val label: String,
        val initialChecked: Boolean = true
    ) : NativeUiNode

    data class CheckboxNode(
        val id: String,
        val label: String,
        val initialChecked: Boolean = false
    ) : NativeUiNode

    data class SliderNode(
        val id: String,
        val label: String,
        val initialValue: Float = 0.6f
    ) : NativeUiNode

    data class ProgressNode(
        val label: String,
        val progress: Float = 0.65f
    ) : NativeUiNode

    data class CardNode(
        val title: String,
        val body: String,
        val badge: String = "",
        val actionLabel: String = ""
    ) : NativeUiNode

    data class ListSection(
        val itemLabel: String,
        val sampleItems: List<Pair<String, String>>
    ) : NativeUiNode

    data class Fab(
        val label: String,
        val iconHint: String = "add"
    ) : NativeUiNode

    data class BottomNavBar(
        val tabs: List<String>
    ) : NativeUiNode
}

data class NativeAndroidScreen(
    val id: String,
    val name: String,
    val sourceFile: String,
    val isXmlLayout: Boolean,
    val nodes: List<NativeUiNode>
)

data class NativeAndroidPreviewDoc(
    val appName: String,
    val packageName: String,
    val accentColorArgb: Long,
    val isComposeProject: Boolean,
    val screens: List<NativeAndroidScreen>,
    val ktFileCount: Int,
    val xmlFileCount: Int,
    val gradleFileCount: Int,
    val totalLines: Int,
    val fileSummaries: List<Triple<String, String, Int>>
)

object NativeAndroidPreviewParser {

    private val APP_NAME_REGEX = "<string\\s+name\\s*=\\s*[\"']app_name[\"'][^>]*>([^<]+)</string>".toRegex(RegexOption.IGNORE_CASE)
    private val PACKAGE_REGEX = "^\\s*package\\s+([a-zA-Z0-9_.]+)".toRegex(RegexOption.MULTILINE)
    private val COLOR_HEX_REGEX = "Color\\(\\s*0x([0-9A-Fa-f]{8})\\s*\\)".toRegex()
    private val XML_COLOR_HEX_REGEX = "#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})".toRegex()
    private val COMPOSABLE_FN_REGEX =
        "@Composable\\s+(?:@[A-Za-z0-9_]+(?:\\([^)]*\\))?\\s+)*(?:(?:public|private|internal)\\s+)?fun\\s+([A-Za-z0-9_]+)\\s*\\(".toRegex()

    fun parse(files: Map<String, String>): NativeAndroidPreviewDoc {
        return runCatching {
            val ktFiles = files.filterKeys { it.endsWith(".kt", ignoreCase = true) || it.endsWith(".java", ignoreCase = true) }
            val xmlFiles = files.filterKeys { it.endsWith(".xml", ignoreCase = true) }
            val gradleFiles = files.filterKeys { it.endsWith(".kts", ignoreCase = true) || it.endsWith(".gradle", ignoreCase = true) }
            val totalLines = files.values.sumOf { it.count { ch -> ch == '\n' } + 1 }

            val stringsXml = xmlFiles.entries.firstOrNull { it.key.endsWith("strings.xml", ignoreCase = true) }?.value.orEmpty()
            val appName = APP_NAME_REGEX.find(stringsXml)?.groupValues?.getOrNull(1)?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: detectTopBarTitle(ktFiles.values.joinToString("\n"))
                ?: "Android App"

            val packageName = ktFiles.values.firstNotNullOfOrNull { content ->
                PACKAGE_REGEX.find(content)?.groupValues?.getOrNull(1)
            } ?: "com.apkgod.nativeapp"

            val accentArgb = detectAccentColor(ktFiles.values, xmlFiles.values)
            val isCompose = ktFiles.values.any {
                it.contains("@Composable") || it.contains("setContent") || it.contains("MaterialTheme")
            }

            val screens = mutableListOf<NativeAndroidScreen>()

            // 1. Parse Compose @Composable screens
            ktFiles.forEach { (path, content) ->
                val blocks = extractComposableBlocks(content)
                blocks.forEach { (fnName, body) ->
                    val nodes = parseComposeBody(body, appName)
                    if (nodes.isNotEmpty()) {
                        screens += NativeAndroidScreen(
                            id = "kt_${path}_$fnName",
                            name = formatScreenName(fnName),
                            sourceFile = path,
                            isXmlLayout = false,
                            nodes = nodes
                        )
                    }
                }
            }

            // 2. Parse XML layout files
            xmlFiles.filterKeys { it.contains("layout/", ignoreCase = true) }.forEach { (path, content) ->
                val nodes = parseXmlLayout(content, appName)
                if (nodes.isNotEmpty()) {
                    val layoutName = path.substringAfterLast('/').substringBeforeLast('.')
                    screens += NativeAndroidScreen(
                        id = "xml_$path",
                        name = formatScreenName(layoutName),
                        sourceFile = path,
                        isXmlLayout = true,
                        nodes = nodes
                    )
                }
            }

            // 3. Fallback: parse whole Kotlin file if no @Composable blocks matched
            if (screens.isEmpty() && ktFiles.isNotEmpty()) {
                val combinedKt = ktFiles.values.joinToString("\n")
                val fallbackNodes = parseComposeBody(combinedKt, appName)
                if (fallbackNodes.isNotEmpty()) {
                    screens += NativeAndroidScreen(
                        id = "kt_main_fallback",
                        name = appName,
                        sourceFile = ktFiles.keys.first(),
                        isXmlLayout = false,
                        nodes = fallbackNodes
                    )
                }
            }

            // 4. Synthesize a clean Android screen if project only contains boilerplate so preview is never blank
            if (screens.isEmpty()) {
                screens += NativeAndroidScreen(
                    id = "default_android_screen",
                    name = appName,
                    sourceFile = files.keys.firstOrNull().orEmpty(),
                    isXmlLayout = false,
                    nodes = listOf(
                        NativeUiNode.TopBar(title = appName, subtitle = packageName),
                        NativeUiNode.CardNode(
                            title = "$appName Ready",
                            body = "Native Android project with ${ktFiles.size} Kotlin/Java and ${xmlFiles.size} XML files.",
                            badge = if (isCompose) "COMPOSE" else "ANDROID"
                        ),
                        NativeUiNode.ButtonNode(id = "primary_action", label = "Get Started", style = NativeButtonStyle.FILLED)
                    )
                )
            }

            val summaries = files.entries.map { (path, content) ->
                val badge = when {
                    path.endsWith(".kt", ignoreCase = true) -> "KT"
                    path.endsWith(".java", ignoreCase = true) -> "JAVA"
                    path.endsWith(".xml", ignoreCase = true) -> "XML"
                    path.endsWith(".kts", ignoreCase = true) || path.endsWith(".gradle", ignoreCase = true) -> "GRADLE"
                    else -> "FILE"
                }
                Triple(path, badge, content.count { it == '\n' } + 1)
            }

            NativeAndroidPreviewDoc(
                appName = appName,
                packageName = packageName,
                accentColorArgb = accentArgb,
                isComposeProject = isCompose,
                screens = screens.distinctBy { it.name to it.sourceFile },
                ktFileCount = ktFiles.size,
                xmlFileCount = xmlFiles.size,
                gradleFileCount = gradleFiles.size,
                totalLines = totalLines,
                fileSummaries = summaries
            )
        }.getOrElse {
            val defaultScreen = NativeAndroidScreen(
                id = "default_android_fallback",
                name = "Android App",
                sourceFile = files.keys.firstOrNull().orEmpty(),
                isXmlLayout = false,
                nodes = listOf(
                    NativeUiNode.TopBar(title = "Android App", subtitle = "com.apkgod.nativeapp"),
                    NativeUiNode.CardNode(
                        title = "Native Preview Ready",
                        body = "Loaded ${files.size} project files.",
                        badge = "ANDROID"
                    )
                )
            )
            NativeAndroidPreviewDoc(
                appName = "Android App",
                packageName = "com.apkgod.nativeapp",
                accentColorArgb = 0xFF38BDF8L,
                isComposeProject = true,
                screens = listOf(defaultScreen),
                ktFileCount = files.keys.count { it.endsWith(".kt", ignoreCase = true) },
                xmlFileCount = files.keys.count { it.endsWith(".xml", ignoreCase = true) },
                gradleFileCount = files.keys.count { it.endsWith(".kts", ignoreCase = true) || it.endsWith(".gradle", ignoreCase = true) },
                totalLines = files.values.sumOf { it.count { ch -> ch == '\n' } + 1 },
                fileSummaries = emptyList()
            )
        }
    }

    private fun detectTopBarTitle(ktSource: String): String? {
        val topBarIdx = ktSource.indexOf("TopAppBar")
        if (topBarIdx == -1) return null
        val slice = ktSource.substring(topBarIdx, (topBarIdx + 350).coerceAtMost(ktSource.length))
        return extractFirstQuotedString(slice)
    }

    private fun detectAccentColor(ktValues: Collection<String>, xmlValues: Collection<String>): Long {
        ktValues.forEach { src ->
            COLOR_HEX_REGEX.findAll(src).forEach { match ->
                val hex = match.groupValues[1]
                val parsed = hex.toLongOrNull(16)
                if (parsed != null && parsed != 0xFF000000L && parsed != 0xFFFFFFFFL &&
                    parsed != 0xFF0F172AL && parsed != 0xFF1E293BL
                ) {
                    return parsed
                }
            }
        }
        xmlValues.forEach { xml ->
            if (xml.contains("primary", ignoreCase = true) || xml.contains("accent", ignoreCase = true)) {
                XML_COLOR_HEX_REGEX.find(xml)?.groupValues?.getOrNull(1)?.let { hex ->
                    val normalized = if (hex.length == 6) "FF$hex" else hex
                    normalized.toLongOrNull(16)?.let { return it }
                }
            }
        }
        return 0xFF38BDF8L
    }

    private fun extractComposableBlocks(content: String): List<Pair<String, String>> {
        val results = mutableListOf<Pair<String, String>>()
        COMPOSABLE_FN_REGEX.findAll(content).forEach { match ->
            val name = match.groupValues[1]
            val openBraceIdx = findFunctionBodyBrace(content, match.range.last)
            if (openBraceIdx != -1) {
                val closeBraceIdx = findMatchingBrace(content, openBraceIdx)
                if (closeBraceIdx > openBraceIdx) {
                    val body = content.substring(openBraceIdx + 1, closeBraceIdx)
                    results += name to body
                }
            }
        }
        return results
    }

    private fun findFunctionBodyBrace(source: String, startFrom: Int): Int {
        var parenDepth = 1
        var i = startFrom + 1
        while (i < source.length && parenDepth > 0) {
            val skipped = skipStringOrComment(source, i)
            if (skipped > i) {
                i = skipped
                continue
            }
            when (source[i]) {
                '(' -> parenDepth++
                ')' -> parenDepth--
            }
            i++
        }
        while (i < source.length) {
            val skipped = skipStringOrComment(source, i)
            if (skipped > i) {
                i = skipped
                continue
            }
            when (source[i]) {
                '{' -> return i
                '=' -> return -1 // expression body
            }
            i++
        }
        return -1
    }

    private fun findMatchingBrace(source: String, openIdx: Int): Int {
        var depth = 0
        var i = openIdx
        while (i < source.length) {
            val skipped = skipStringOrComment(source, i)
            if (skipped > i) {
                i = skipped
                continue
            }
            when (source[i]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return i
                }
            }
            i++
        }
        return -1
    }

    /**
     * If [index] starts a Kotlin string literal, char literal, line comment, or block comment,
     * returns the index immediately after it; otherwise returns [index].
     */
    private fun skipStringOrComment(source: String, index: Int): Int {
        if (index >= source.length) return index
        val ch = source[index]
        val next = source.getOrNull(index + 1)
        // Line comment //
        if (ch == '/' && next == '/') {
            val nl = source.indexOf('\n', index + 2)
            return if (nl == -1) source.length else nl + 1
        }
        // Block comment /* ... */
        if (ch == '/' && next == '*') {
            val end = source.indexOf("*/", index + 2)
            return if (end == -1) source.length else end + 2
        }
        // Triple-quoted raw string """..."""
        if (ch == '"' && source.startsWith("\"\"\"", index)) {
            val end = source.indexOf("\"\"\"", index + 3)
            return if (end == -1) source.length else end + 3
        }
        // Double-quoted string "..."
        if (ch == '"') {
            var i = index + 1
            while (i < source.length) {
                when (source[i]) {
                    '\\' -> i += 2
                    '"' -> return i + 1
                    else -> i++
                }
            }
            return source.length
        }
        // Char literal '{' or '\n'
        if (ch == '\'') {
            return if (next == '\\' && index + 3 < source.length && source[index + 3] == '\'') {
                index + 4
            } else if (index + 2 < source.length && source[index + 2] == '\'') {
                index + 3
            } else {
                index
            }
        }
        return index
    }

    private fun stripTrailingLineComment(line: String): String {
        var i = 0
        while (i < line.length) {
            if (line[i] == '/' && line.getOrNull(i + 1) == '/') {
                return line.substring(0, i).trimEnd()
            }
            val skipped = skipStringOrComment(line, i)
            i = if (skipped > i) skipped else i + 1
        }
        return line.trimEnd()
    }

    private fun computeBracketDelta(line: String): Int {
        var delta = 0
        var i = 0
        while (i < line.length) {
            val skipped = skipStringOrComment(line, i)
            if (skipped > i) {
                i = skipped
                continue
            }
            when (line[i]) {
                '(', '{' -> delta++
                ')', '}' -> delta--
            }
            i++
        }
        return delta
    }

    /**
     * Strips common Compose slot prefixes (`title = {`, `content = {`, `label = {`, etc.)
     * and explicit package qualifiers so real generated UI nodes nested inside wrappers match cleanly.
     */
    private fun normalizeComposeCandidate(trimmed: String): String {
        var s = trimmed
        val slotPrefixRegex = Regex("^(?:[A-Za-z_][A-Za-z0-9_]*\\s*=\\s*\\{\\s*)+")
        s = s.replaceFirst(slotPrefixRegex, "")
        val wrapperPrefixRegex = Regex("^(?:(?:androidx\\.compose\\.[A-Za-z0-9_.]+\\.)+)")
        s = s.replaceFirst(wrapperPrefixRegex, "")
        return s.trim()
    }

    private fun parseComposeBody(body: String, fallbackTitle: String): List<NativeUiNode> {
        val nodes = mutableListOf<NativeUiNode>()
        val lines = body.lines()
        val chipsBuffer = mutableListOf<String>()
        val navTabsBuffer = mutableListOf<String>()
        var nodeIndex = 0
        var hasTopBar = false
        var hasFab = false
        var fabNode: NativeUiNode.Fab? = null
        var inTopBar = false
        var topBarDepth = 0
        var inBottomBar = false
        var bottomBarDepth = 0
        var inFab = false
        var fabDepth = 0

        fun flushChips() {
            if (chipsBuffer.isNotEmpty()) {
                nodes += NativeUiNode.ChipRow(chipsBuffer.toList())
                chipsBuffer.clear()
            }
        }

        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("//")) {
                i++
                continue
            }

            val codeOnly = stripTrailingLineComment(trimmed)
            val candidate = normalizeComposeCandidate(codeOnly)
            val windowText = lines.subList(i, (i + 12).coerceAtMost(lines.size)).joinToString(" ")

            val trimmedNoComma = codeOnly.trimEnd(',').trimEnd()
            if (codeOnly.contains(Regex("\\b(?:TopAppBar|CenterAlignedTopAppBar|LargeTopAppBar)\\s*[({]"))) {
                inTopBar = true
                topBarDepth = 0
                if (!hasTopBar) {
                    hasTopBar = true
                    val title = extractLabelOrText(windowText) ?: fallbackTitle
                    val hasBack = windowText.contains("ArrowBack", ignoreCase = true)
                    nodes.add(0, NativeUiNode.TopBar(title = title, hasBack = hasBack))
                }
            }
            if (inTopBar) {
                topBarDepth += computeBracketDelta(codeOnly)
                if (topBarDepth <= 0 && (trimmedNoComma.endsWith(")") || trimmedNoComma.endsWith("}"))) {
                    inTopBar = false
                }
                i++
                continue
            }

            if (codeOnly.contains(Regex("\\b(?:NavigationBar|BottomNavigation|TabRow)\\s*[({]"))) {
                inBottomBar = true
                bottomBarDepth = 0
            }
            if (inBottomBar) {
                bottomBarDepth += computeBracketDelta(codeOnly)
                extractAllQuotedStrings(codeOnly).forEach { s ->
                    if (s.length in 2..18 && !s.contains("$") && s !in navTabsBuffer) {
                        navTabsBuffer += s
                    }
                }
                if (bottomBarDepth <= 0 && (trimmedNoComma.endsWith(")") || trimmedNoComma.endsWith("}"))) {
                    inBottomBar = false
                }
                i++
                continue
            }

            if (codeOnly.contains(Regex("\\b(?:FloatingActionButton|ExtendedFloatingActionButton)\\s*[({]"))) {
                inFab = true
                fabDepth = 0
                if (!hasFab) {
                    hasFab = true
                    val fabLabel = extractLabelOrText(windowText) ?: "Add"
                    val iconHint = when {
                        windowText.contains("Edit", ignoreCase = true) -> "edit"
                        windowText.contains("Send", ignoreCase = true) -> "send"
                        windowText.contains("Play", ignoreCase = true) -> "play"
                        else -> "add"
                    }
                    fabNode = NativeUiNode.Fab(label = fabLabel, iconHint = iconHint)
                }
            }
            if (inFab) {
                fabDepth += computeBracketDelta(codeOnly)
                if (fabDepth <= 0 && (trimmedNoComma.endsWith(")") || trimmedNoComma.endsWith("}"))) {
                    inFab = false
                }
                i++
                continue
            }

            when {
                candidate.startsWith("FilterChip(") || candidate.startsWith("AssistChip(") || candidate.startsWith("SuggestionChip(") -> {
                    val chipText = extractLabelOrText(windowText)
                    if (!chipText.isNullOrBlank()) {
                        chipsBuffer += cleanInterpolation(chipText)
                    }
                    i += advancePastCall(lines, i)
                    continue
                }

                candidate.startsWith("OutlinedTextField(") || candidate.startsWith("TextField(") -> {
                    flushChips()
                    val placeholder = extractNamedArgText(windowText, "placeholder")
                        ?: extractNamedArgText(windowText, "label")
                        ?: extractFirstQuotedString(windowText)
                        ?: "Enter text..."
                    val isSearch = placeholder.contains("search", ignoreCase = true) ||
                        windowText.contains("Icons.Default.Search")
                    if (isSearch) {
                        nodes += NativeUiNode.SearchField(placeholder = cleanInterpolation(placeholder))
                    } else {
                        val label = extractNamedArgText(windowText, "label") ?: placeholder
                        val multiline = windowText.contains("minLines") || windowText.contains("maxLines")
                        nodes += NativeUiNode.TextInput(
                            id = "input_${nodeIndex++}",
                            label = cleanInterpolation(label),
                            placeholder = cleanInterpolation(placeholder),
                            isMultiline = multiline
                        )
                    }
                    i += advancePastCall(lines, i)
                    continue
                }

                candidate.startsWith("Button(") ||
                    candidate.startsWith("FilledTonalButton(") ||
                    candidate.startsWith("OutlinedButton(") ||
                    candidate.startsWith("TextButton(") ||
                    candidate.startsWith("ElevatedButton(") -> {
                    flushChips()
                    val style = when {
                        candidate.startsWith("OutlinedButton(") -> NativeButtonStyle.OUTLINED
                        candidate.startsWith("FilledTonalButton(") -> NativeButtonStyle.TONAL
                        candidate.startsWith("TextButton(") -> NativeButtonStyle.TEXT
                        else -> NativeButtonStyle.FILLED
                    }
                    val label = extractLabelOrText(windowText) ?: "Action"
                    nodes += NativeUiNode.ButtonNode(
                        id = "btn_${nodeIndex++}",
                        label = cleanInterpolation(label),
                        style = style
                    )
                    i += advancePastCall(lines, i)
                    continue
                }

                candidate.startsWith("Switch(") -> {
                    flushChips()
                    val checked = !windowText.contains("checked = false")
                    nodes += NativeUiNode.SwitchNode(
                        id = "switch_${nodeIndex++}",
                        label = "Toggle option",
                        initialChecked = checked
                    )
                    i += advancePastCall(lines, i)
                    continue
                }

                candidate.startsWith("Checkbox(") -> {
                    flushChips()
                    val checked = windowText.contains("checked = true")
                    nodes += NativeUiNode.CheckboxNode(
                        id = "check_${nodeIndex++}",
                        label = "Check item",
                        initialChecked = checked
                    )
                    i += advancePastCall(lines, i)
                    continue
                }

                candidate.startsWith("Slider(") -> {
                    flushChips()
                    nodes += NativeUiNode.SliderNode(
                        id = "slider_${nodeIndex++}",
                        label = "Value",
                        initialValue = 0.6f
                    )
                    i += advancePastCall(lines, i)
                    continue
                }

                candidate.startsWith("LinearProgressIndicator") || candidate.startsWith("CircularProgressIndicator") -> {
                    flushChips()
                    nodes += NativeUiNode.ProgressNode(label = "Progress", progress = 0.65f)
                }

                candidate.startsWith("LazyColumn(") || candidate.startsWith("LazyColumn {") -> {
                    flushChips()
                    val lazySlice = lines.subList(i, (i + 35).coerceAtMost(lines.size)).joinToString("\n")
                    val listItems = extractSampleListItems(lazySlice, fallbackTitle)
                    if (listItems.isNotEmpty()) {
                        nodes += NativeUiNode.ListSection(
                            itemLabel = "Items",
                            sampleItems = listItems
                        )
                    }
                }

                candidate.startsWith("Card(") || candidate.startsWith("ElevatedCard(") || candidate.startsWith("OutlinedCard(") ||
                    candidate.startsWith("Card {") || candidate.startsWith("ElevatedCard {") || candidate.startsWith("OutlinedCard {") -> {
                    flushChips()
                    val cardSlice = lines.subList(i, (i + 18).coerceAtMost(lines.size)).joinToString(" ")
                    val quoted = extractAllQuotedStrings(cardSlice)
                        .map(::cleanInterpolation)
                        .filter { it.isNotBlank() && it.length > 1 }
                    if (quoted.isNotEmpty()) {
                        nodes += NativeUiNode.CardNode(
                            title = quoted.first(),
                            body = quoted.drop(1).take(2).joinToString(" • "),
                            badge = if (cardSlice.contains("Badge") || cardSlice.contains("FilterChip")) "CARD" else "",
                            actionLabel = if (cardSlice.contains("Button(")) "Open" else ""
                        )
                        i += advancePastCall(lines, i)
                        continue
                    }
                }

                candidate.startsWith("Text(") -> {
                    flushChips()
                    val rawText = extractFirstQuotedString(windowText)?.let(::cleanInterpolation)
                    if (!rawText.isNullOrBlank() && !isDuplicateOfRecent(nodes, rawText)) {
                        val isHeading = windowText.contains("headline", ignoreCase = true) ||
                            windowText.contains("titleLarge", ignoreCase = true) ||
                            windowText.contains("titleMedium", ignoreCase = true) ||
                            windowText.contains("display", ignoreCase = true) ||
                            windowText.contains("FontWeight.Bold") ||
                            windowText.contains("22.sp") ||
                            windowText.contains("24.sp") ||
                            windowText.contains("20.sp")
                        val isMuted = windowText.contains("onSurfaceVariant", ignoreCase = true) ||
                            windowText.contains("bodySmall", ignoreCase = true) ||
                            windowText.contains("labelSmall", ignoreCase = true)
                        if (isHeading) {
                            nodes += NativeUiNode.Heading(level = 2, text = rawText)
                        } else {
                            nodes += NativeUiNode.BodyText(text = rawText, isMuted = isMuted)
                        }
                    }
                    i += advancePastCall(lines, i)
                    continue
                }
            }
            i++
        }

        flushChips()
        if (navTabsBuffer.size >= 2) {
            nodes += NativeUiNode.BottomNavBar(tabs = navTabsBuffer.take(5))
        }
        fabNode?.let { nodes += it }

        return nodes.distinct()
    }

    private fun parseXmlLayout(xml: String, fallbackTitle: String): List<NativeUiNode> {
        val nodes = mutableListOf<NativeUiNode>()
        val tagRegex = "<([A-Za-z0-9_.]+)\\b([^>]*)/?>".toRegex()
        var idx = 0
        tagRegex.findAll(xml).forEach { match ->
            val tag = match.groupValues[1].substringAfterLast('.')
            val attrs = match.groupValues[2]
            val textAttr = extractXmlAttr(attrs, "text")
            val hintAttr = extractXmlAttr(attrs, "hint")
            val titleAttr = extractXmlAttr(attrs, "title")
            val idAttr = extractXmlAttr(attrs, "id")?.substringAfterLast('/') ?: "node_${idx++}"

            when {
                tag.contains("Toolbar", ignoreCase = true) -> {
                    nodes.add(0, NativeUiNode.TopBar(title = titleAttr ?: textAttr ?: fallbackTitle))
                }
                tag.contains("FloatingActionButton", ignoreCase = true) -> {
                    nodes += NativeUiNode.Fab(label = textAttr ?: "Add", iconHint = "add")
                }
                tag.contains("Button", ignoreCase = true) -> {
                    val style = if (tag.contains("Outlined", ignoreCase = true)) {
                        NativeButtonStyle.OUTLINED
                    } else {
                        NativeButtonStyle.FILLED
                    }
                    nodes += NativeUiNode.ButtonNode(id = idAttr, label = textAttr ?: "Button", style = style)
                }
                tag.contains("EditText", ignoreCase = true) || tag.contains("TextInput", ignoreCase = true) -> {
                    nodes += NativeUiNode.TextInput(
                        id = idAttr,
                        label = hintAttr ?: textAttr ?: "Input",
                        placeholder = hintAttr ?: "Enter value..."
                    )
                }
                tag.contains("Switch", ignoreCase = true) -> {
                    nodes += NativeUiNode.SwitchNode(id = idAttr, label = textAttr ?: "Toggle", initialChecked = true)
                }
                tag.contains("CheckBox", ignoreCase = true) -> {
                    nodes += NativeUiNode.CheckboxNode(id = idAttr, label = textAttr ?: "Option", initialChecked = false)
                }
                tag.contains("SeekBar", ignoreCase = true) -> {
                    nodes += NativeUiNode.SliderNode(id = idAttr, label = "Slider", initialValue = 0.5f)
                }
                tag.contains("ProgressBar", ignoreCase = true) -> {
                    nodes += NativeUiNode.ProgressNode(label = "Loading", progress = 0.6f)
                }
                tag.contains("RecyclerView", ignoreCase = true) -> {
                    nodes += NativeUiNode.ListSection(
                        itemLabel = "RecyclerView Items",
                        sampleItems = listOf(
                            "Sample Row 1" to "Bound via RecyclerView adapter",
                            "Sample Row 2" to "Tap item to preview interaction"
                        )
                    )
                }
                tag.contains("TextView", ignoreCase = true) && !textAttr.isNullOrBlank() -> {
                    val isLarge = attrs.contains("20sp") || attrs.contains("22sp") || attrs.contains("24sp") || attrs.contains("bold")
                    if (isLarge) {
                        nodes += NativeUiNode.Heading(level = 2, text = textAttr)
                    } else {
                        nodes += NativeUiNode.BodyText(text = textAttr)
                    }
                }
            }
        }
        return nodes
    }

    private fun extractXmlAttr(attrs: String, attrName: String): String? {
        val regex = "(?:android:|app:)$attrName\\s*=\\s*[\"']([^\"']+)[\"']".toRegex(RegexOption.IGNORE_CASE)
        val raw = regex.find(attrs)?.groupValues?.getOrNull(1)?.trim() ?: return null
        return raw.removePrefix("@string/").replace('_', ' ')
    }

    private fun extractSampleListItems(lazySlice: String, fallbackTitle: String): List<Pair<String, String>> {
        val quoted = extractAllQuotedStrings(lazySlice)
            .map(::cleanInterpolation)
            .filter { it.isNotBlank() && it.length > 2 }
            .distinct()
        return if (quoted.size >= 2) {
            listOf(
                quoted[0] to quoted.getOrElse(1) { "Sample entry" },
                "${quoted[0]} #2" to "Interactive preview item"
            )
        } else {
            listOf(
                "$fallbackTitle Item 1" to "Tap to inspect or toggle",
                "$fallbackTitle Item 2" to "Rendered from LazyColumn"
            )
        }
    }

    private fun advancePastCall(lines: List<String>, startIdx: Int): Int {
        var depth = 0
        var seenOpen = false
        for (offset in 0 until 10) {
            val idx = startIdx + offset
            if (idx >= lines.size) return offset.coerceAtLeast(1)
            val l = lines[idx]
            var c = 0
            while (c < l.length) {
                val skipped = skipStringOrComment(l, c)
                if (skipped > c) {
                    c = skipped
                    continue
                }
                when (l[c]) {
                    '(' -> {
                        depth++
                        seenOpen = true
                    }
                    ')' -> {
                        depth--
                        if (seenOpen && depth <= 0) {
                            return offset + 1
                        }
                    }
                }
                c++
            }
        }
        return 1
    }

    private fun extractNamedArgText(slice: String, argName: String): String? {
        val idx = slice.indexOf("$argName =")
        if (idx == -1) return null
        val sub = slice.substring(idx, (idx + 120).coerceAtMost(slice.length))
        return extractFirstQuotedString(sub)
    }

    private fun extractLabelOrText(slice: String): String? {
        return extractFirstQuotedString(slice)
    }

    private fun extractFirstQuotedString(text: String): String? {
        val regex = "\"([^\"\\\\]*(?:\\\\.[^\"\\\\]*)*)\"".toRegex()
        return regex.find(text)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun extractAllQuotedStrings(text: String): List<String> {
        val regex = "\"([^\"\\\\]*(?:\\\\.[^\"\\\\]*)*)\"".toRegex()
        return regex.findAll(text).map { it.groupValues[1].trim() }.toList()
    }

    private fun cleanInterpolation(raw: String): String {
        return raw
            .replace(Regex("\\$\\{[^}]*}"), "3")
            .replace(Regex("\\$[A-Za-z_][A-Za-z0-9_.]*"), "Item")
            .replace("\\n", " ")
            .replace("\\\"", "\"")
            .trim()
    }

    private fun isDuplicateOfRecent(nodes: List<NativeUiNode>, text: String): Boolean {
        val last = nodes.lastOrNull() ?: return false
        return when (last) {
            is NativeUiNode.Heading -> last.text == text
            is NativeUiNode.BodyText -> last.text == text
            is NativeUiNode.TopBar -> last.title == text
            else -> false
        }
    }

    private fun formatScreenName(raw: String): String {
        val stripped = raw
            .removeSuffix("Screen")
            .removeSuffix("Page")
            .removeSuffix("View")
            .removePrefix("activity_")
            .removePrefix("fragment_")
            .replace('_', ' ')
            .replace(Regex("([a-z])([A-Z])"), "$1 $2")
            .trim()
        return stripped.ifBlank { raw }.replaceFirstChar { it.uppercase() }
    }
}
