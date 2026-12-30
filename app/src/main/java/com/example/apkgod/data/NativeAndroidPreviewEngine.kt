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
        val style: NativeButtonStyle = NativeButtonStyle.FILLED,
        val navTargetHint: String? = null,
        val navTargetScreenId: String? = null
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
        val actionLabel: String = "",
        val navTargetHint: String? = null,
        val navTargetScreenId: String? = null
    ) : NativeUiNode

    data class ListSection(
        val itemLabel: String,
        val sampleItems: List<Pair<String, String>>
    ) : NativeUiNode

    data class Fab(
        val label: String,
        val iconHint: String = "add",
        val navTargetHint: String? = null,
        val navTargetScreenId: String? = null
    ) : NativeUiNode

    data class BottomNavBar(
        val tabs: List<String>,
        val tabTargets: Map<Int, String> = emptyMap()
    ) : NativeUiNode

    data class DialogNode(
        val title: String,
        val body: String,
        val confirmLabel: String = "OK",
        val dismissLabel: String = "Cancel"
    ) : NativeUiNode

    data class BottomSheetNode(
        val title: String,
        val body: String,
        val actionLabel: String = "Done",
        val inputLabels: List<String> = emptyList()
    ) : NativeUiNode

    data class GridSection(
        val columns: Int,
        val items: List<String>
    ) : NativeUiNode

    data class ImagePlaceholder(
        val description: String,
        val isCircular: Boolean = false
    ) : NativeUiNode

    data class DisplayPanel(
        val expression: String,
        val result: String,
        val modeBadge: String = ""
    ) : NativeUiNode

    data class ButtonRowItem(
        val label: String,
        val isAccent: Boolean = false,
        val isSecondary: Boolean = false
    )

    data class ButtonRow(
        val buttons: List<ButtonRowItem>
    ) : NativeUiNode
}

data class NativeAndroidScreen(
    val id: String,
    val name: String,
    val sourceFile: String,
    val isXmlLayout: Boolean,
    val nodes: List<NativeUiNode>,
    val route: String? = null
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

            // 1. Collect all @Composable blocks first so helper components (cards, sheets, rows)
            //    inline directly into parent screens instead of spawning separate tabs.
            val rawBlocks = mutableListOf<Triple<String, String, String>>() // path, fnName, body
            ktFiles.forEach { (path, content) ->
                extractComposableBlocks(content).forEach { (fnName, body) ->
                    rawBlocks += Triple(path, fnName, body)
                }
            }

            val composableBodies = linkedMapOf<String, String>()
            rawBlocks.forEach { (_, fnName, body) ->
                val existing = composableBodies[fnName]
                if (existing == null || body.length > existing.length) {
                    composableBodies[fnName] = body
                }
            }

            val navRouteTargets = mutableSetOf<String>()
            ktFiles.values.forEach { src ->
                COMPOSABLE_ROUTE_REGEX.findAll(src).forEach { match ->
                    match.groupValues[2].trim().takeIf { it.isNotEmpty() }?.let { navRouteTargets += it }
                }
            }

            val calledByOtherComposable = mutableSetOf<String>()
            rawBlocks.forEach { (_, parentName, parentBody) ->
                CALLED_COMPOSABLE_REGEX.findAll(parentBody).forEach { m ->
                    val called = m.groupValues[1]
                    if (called != parentName && composableBodies.containsKey(called)) {
                        calledByOtherComposable += called
                    }
                }
            }

            val seedItems = extractProjectSeedItems(ktFiles.values)
            val buttonLists = extractButtonRowLists(ktFiles.values)
            val stateDefaults = extractStateDefaults(ktFiles.values)

            val parsedBlocks = rawBlocks.mapNotNull { (path, fnName, body) ->
                val nodes = parseComposeBody(
                    body = body,
                    fallbackTitle = appName,
                    composableBodies = composableBodies,
                    seedItems = seedItems,
                    buttonLists = buttonLists,
                    stateDefaults = stateDefaults,
                    callStack = setOf(fnName)
                )
                if (nodes.isNotEmpty()) Triple(path, fnName, nodes) else null
            }

            val screenBlocks = parsedBlocks.filter { (_, fnName, _) ->
                !isHelperComposable(
                    fnName = fnName,
                    calledByAnother = fnName in calledByOtherComposable,
                    isNavTarget = fnName in navRouteTargets
                )
            }
            val effectiveBlocks = screenBlocks.ifEmpty {
                parsedBlocks.filter { (_, fnName, _) ->
                    !fnName.endsWith("Theme") && !fnName.endsWith("Preview")
                }
            }.ifEmpty { parsedBlocks }

            effectiveBlocks.forEach { (path, fnName, nodes) ->
                val enrichedNodes = if (nodes.none {
                        it !is NativeUiNode.TopBar && it !is NativeUiNode.BottomNavBar && it !is NativeUiNode.Fab
                    }
                ) {
                    nodes + NativeUiNode.CardNode(
                        title = formatScreenName(fnName),
                        body = "Interactive Jetpack Compose screen parsed from ${path.substringAfterLast('/')}.",
                        badge = "COMPOSE"
                    )
                } else {
                    nodes
                }
                screens += NativeAndroidScreen(
                    id = "kt_${path}_$fnName",
                    name = formatScreenName(fnName),
                    sourceFile = path,
                    isXmlLayout = false,
                    nodes = enrichedNodes
                )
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

            val distinctScreens = screens.distinctBy { it.name to it.sourceFile }
            val resolvedScreens = resolveNavigationLinks(distinctScreens, ktFiles.values)

            NativeAndroidPreviewDoc(
                appName = appName,
                packageName = packageName,
                accentColorArgb = accentArgb,
                isComposeProject = isCompose,
                screens = resolvedScreens,
                ktFileCount = ktFiles.size,
                xmlFileCount = xmlFiles.size,
                gradleFileCount = gradleFiles.size,
                totalLines = totalLines,
                fileSummaries = summaries
            )
        }.getOrElse { err ->
            runCatching { android.util.Log.e("NativePreviewParser", "Failed to parse Native Android preview", err) }
            val ktCount = files.keys.count { it.endsWith(".kt", ignoreCase = true) }
            val xmlCount = files.keys.count { it.endsWith(".xml", ignoreCase = true) }
            val gradleCount = files.keys.count { it.endsWith(".kts", ignoreCase = true) || it.endsWith(".gradle", ignoreCase = true) }
            val fallbackStrings = files.entries.firstOrNull { it.key.endsWith("strings.xml", ignoreCase = true) }?.value.orEmpty()
            val fallbackAppName = APP_NAME_REGEX.find(fallbackStrings)?.groupValues?.getOrNull(1)?.trim()
                ?.takeIf { it.isNotBlank() } ?: "Android App"
            val fallbackPkg = files.values.firstNotNullOfOrNull { content ->
                PACKAGE_REGEX.find(content)?.groupValues?.getOrNull(1)
            } ?: "com.apkgod.nativeapp"
            val defaultScreen = NativeAndroidScreen(
                id = "default_android_fallback",
                name = fallbackAppName,
                sourceFile = files.keys.firstOrNull().orEmpty(),
                isXmlLayout = false,
                nodes = listOf(
                    NativeUiNode.TopBar(title = fallbackAppName, subtitle = fallbackPkg),
                    NativeUiNode.CardNode(
                        title = "Preview Parser Error",
                        body = "Loaded ${files.size} project files, but failed to parse UI: ${err.javaClass.simpleName}: ${err.message.orEmpty().take(120)}",
                        badge = "ANDROID"
                    )
                )
            )
            NativeAndroidPreviewDoc(
                appName = fallbackAppName,
                packageName = fallbackPkg,
                accentColorArgb = 0xFF38BDF8L,
                isComposeProject = true,
                screens = listOf(defaultScreen),
                ktFileCount = ktCount,
                xmlFileCount = xmlCount,
                gradleFileCount = gradleCount,
                totalLines = files.values.sumOf { it.count { ch -> ch == '\n' } + 1 },
                fileSummaries = emptyList()
            )
        }
    }

    private fun detectTopBarTitle(ktSource: String): String? {
        val topBarIdx = ktSource.indexOf("TopAppBar")
        if (topBarIdx == -1) return null
        val slice = ktSource.substring(topBarIdx, (topBarIdx + 350).coerceAtMost(ktSource.length))
        return extractTitleText(slice)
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
            val body = extractFunctionBody(content, match.range.last)
            if (!body.isNullOrBlank()) {
                results += name to body
            }
        }
        return results
    }

    private fun extractFunctionBody(source: String, startFrom: Int): String? {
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
                '{' -> {
                    val closeBraceIdx = findMatchingBrace(source, i)
                    return if (closeBraceIdx > i) source.substring(i + 1, closeBraceIdx) else null
                }
                '=' -> {
                    return extractExpressionBody(source, i + 1)
                }
            }
            i++
        }
        return null
    }

    private fun extractExpressionBody(source: String, exprStart: Int): String? {
        var i = exprStart
        while (i < source.length && source[i].isWhitespace()) i++
        if (i >= source.length) return null
        val start = i
        var parenDepth = 0
        var braceDepth = 0
        var enteredDelimiter = false
        while (i < source.length) {
            val skipped = skipStringOrComment(source, i)
            if (skipped > i) {
                i = skipped
                continue
            }
            val c = source[i]
            when (c) {
                '(' -> {
                    parenDepth++
                    enteredDelimiter = true
                }
                ')' -> {
                    if (parenDepth > 0) parenDepth--
                }
                '{' -> {
                    braceDepth++
                    enteredDelimiter = true
                }
                '}' -> {
                    if (braceDepth > 0) {
                        braceDepth--
                        if (enteredDelimiter && parenDepth == 0 && braceDepth == 0) {
                            return source.substring(start, i + 1)
                        }
                    } else if (enteredDelimiter) {
                        return source.substring(start, i)
                    }
                }
                '\n' -> {
                    if (enteredDelimiter && parenDepth == 0 && braceDepth == 0) {
                        // Look ahead past spaces/comments to see if trailing lambda `{` follows (e.g., `Surface(\n) {\n ... }`)
                        var look = i + 1
                        while (look < source.length && (source[look] == ' ' || source[look] == '\t' || source[look] == '\r')) {
                            look++
                        }
                        if (look >= source.length || source[look] != '{') {
                            return source.substring(start, i)
                        }
                    }
                }
            }
            i++
        }
        return source.substring(start).takeIf { it.isNotBlank() }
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
        val branchArrowRegex = Regex("^[^\"']{1,60}->\\s*(?=[A-Z][A-Za-z0-9_]*\\s*[({])")
        s = s.replaceFirst(branchArrowRegex, "")
        val conditionalInlineRegex = Regex("^(?:if\\s*\\([^)]*\\)|else\\s+if\\s*\\([^)]*\\)|else)\\s*\\{\\s*(?=[A-Z][A-Za-z0-9_]*\\s*[({])")
        s = s.replaceFirst(conditionalInlineRegex, "")
        val singleLineContainerRegex = Regex("^(?:item|Box|Surface|Column|AnimatedVisibility|Crossfade)(?:\\s*\\([^)]*\\))?\\s*\\{\\s*(?=[A-Z][A-Za-z0-9_]*\\s*[({])")
        s = s.replaceFirst(singleLineContainerRegex, "")
        return s.trim()
    }

    private val HELPER_COMPONENT_SUFFIXES = setOf(
        "Theme", "Preview", "Card", "Item", "Row", "Column", "Header", "Footer",
        "TopBar", "BottomBar", "AppBar", "NavBar", "Rail", "BottomSheet", "Sheet",
        "Modal", "Chip", "Badge", "Button", "Section", "Banner", "Bar",
        "Indicator", "Tile", "Placeholder", "Avatar", "Content", "Body",
        "EmptyState", "Fab", "Widget"
    )

    private val CALLED_COMPOSABLE_REGEX = Regex("\\b([A-Z][A-Za-z0-9_]*)\\s*[({]")
    private val HELPER_CALL_LINE_REGEX = Regex("^([A-Z][A-Za-z0-9_]*)\\s*[({]")

    private fun isHelperComposable(
        fnName: String,
        calledByAnother: Boolean,
        isNavTarget: Boolean
    ): Boolean {
        if (fnName.endsWith("Theme") || fnName.endsWith("Preview")) return true
        if (isNavTarget) return false
        if (HELPER_COMPONENT_SUFFIXES.any { fnName.endsWith(it) }) return true
        if (calledByAnother &&
            !fnName.endsWith("Screen") &&
            !fnName.endsWith("Page") &&
            !fnName.endsWith("Tab") &&
            !fnName.endsWith("Dialog") &&
            !fnName.endsWith("App")
        ) {
            return true
        }
        return false
    }

    private fun parseComposeBody(
        body: String,
        fallbackTitle: String,
        composableBodies: Map<String, String> = emptyMap(),
        seedItems: List<Pair<String, String>> = emptyList(),
        buttonLists: Map<String, List<List<String>>> = emptyMap(),
        stateDefaults: Map<String, String> = emptyMap(),
        callStack: Set<String> = emptySet()
    ): List<NativeUiNode> {
        val nodes = mutableListOf<NativeUiNode>()
        val lines = body.lines()
        val chipsBuffer = mutableListOf<String>()
        val navTabsBuffer = mutableListOf<String>()
        val navBlockLines = StringBuilder()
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
        val pendingDisplayTexts = mutableListOf<Pair<String, String>>() // varName -> resolvedText

        fun flushDisplayIfNeeded() {
            if (pendingDisplayTexts.isEmpty()) return
            val hasMode = body.contains("\"DEG\"") || body.contains("\"RAD\"") || body.contains("isDegrees")
            val modeBadge = if (hasMode) "DEG" else ""
            if (pendingDisplayTexts.size >= 2) {
                val expr = pendingDisplayTexts[0].second
                val res = pendingDisplayTexts[1].second
                nodes += NativeUiNode.DisplayPanel(
                    expression = expr,
                    result = res,
                    modeBadge = modeBadge
                )
            } else {
                val (varName, res) = pendingDisplayTexts[0]
                val expr = if (varName.contains("expr", ignoreCase = true)) res else ""
                val displayRes = if (varName.contains("expr", ignoreCase = true)) (stateDefaults["result"] ?: "0") else res
                nodes += NativeUiNode.DisplayPanel(
                    expression = expr,
                    result = displayRes,
                    modeBadge = modeBadge
                )
            }
            pendingDisplayTexts.clear()
        }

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
                    val title = extractTitleText(windowText) ?: fallbackTitle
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
                navBlockLines.append(codeOnly).append('\n')
                if (bottomBarDepth <= 0 && (trimmedNoComma.endsWith(")") || trimmedNoComma.endsWith("}"))) {
                    inBottomBar = false
                    extractNavTabLabels(navBlockLines.toString()).forEach { label ->
                        if (label !in navTabsBuffer) {
                            navTabsBuffer += label
                        }
                    }
                    navBlockLines.clear()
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
                    fabNode = NativeUiNode.Fab(
                        label = fabLabel,
                        iconHint = iconHint,
                        navTargetHint = extractNavigationHint(windowText)
                    )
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
                    val label = extractTextCall(windowText) ?: extractLabelOrText(windowText) ?: "Action"
                    nodes += NativeUiNode.ButtonNode(
                        id = "btn_${nodeIndex++}",
                        label = cleanInterpolation(label),
                        style = style,
                        navTargetHint = extractNavigationHint(windowText)
                    )
                    i += advancePastCall(lines, i)
                    continue
                }

                candidate.startsWith("Switch(") -> {
                    flushChips()
                    val checked = when {
                        windowText.contains("checked = true") -> true
                        windowText.contains("checked = false") -> false
                        else -> false
                    }
                    val label = extractAdjacentLabel(lines, i)
                        ?: extractNamedArgText(windowText, "contentDescription")
                        ?: "Switch"
                    nodes += NativeUiNode.SwitchNode(
                        id = "switch_${nodeIndex++}",
                        label = cleanInterpolation(label),
                        initialChecked = checked
                    )
                    i += advancePastCall(lines, i)
                    continue
                }

                candidate.startsWith("Checkbox(") -> {
                    flushChips()
                    val checked = windowText.contains("checked = true")
                    val label = extractAdjacentLabel(lines, i)
                        ?: extractNamedArgText(windowText, "contentDescription")
                        ?: "Checkbox"
                    nodes += NativeUiNode.CheckboxNode(
                        id = "check_${nodeIndex++}",
                        label = cleanInterpolation(label),
                        initialChecked = checked
                    )
                    i += advancePastCall(lines, i)
                    continue
                }

                candidate.startsWith("Slider(") -> {
                    flushChips()
                    val label = extractAdjacentLabel(lines, i) ?: "Slider"
                    val parsedValue = extractSliderInitialValue(windowText)
                    nodes += NativeUiNode.SliderNode(
                        id = "slider_${nodeIndex++}",
                        label = cleanInterpolation(label),
                        initialValue = parsedValue
                    )
                    i += advancePastCall(lines, i)
                    continue
                }

                candidate.startsWith("LinearProgressIndicator") || candidate.startsWith("CircularProgressIndicator") -> {
                    flushChips()
                    val parsedProgress = extractProgressValue(windowText)
                    val label = if (parsedProgress != null) {
                        "Progress (${(parsedProgress * 100).toInt()}%)"
                    } else {
                        "Indeterminate progress"
                    }
                    nodes += NativeUiNode.ProgressNode(
                        label = label,
                        progress = parsedProgress ?: 0.5f
                    )
                }

                candidate.startsWith("AlertDialog(") || candidate.startsWith("Dialog(") -> {
                    flushChips()
                    val blockLen = advancePastBlock(lines, i)
                    val dialogSlice = lines.subList(i, (i + blockLen).coerceAtMost(lines.size)).joinToString("\n")
                    val title = extractTitleText(dialogSlice) ?: "Dialog"
                    val body = extractNamedSlotText(dialogSlice, "text")
                        ?: extractUiQuotedStrings(dialogSlice).firstOrNull { it != title }
                        ?: "Modal dialog parsed from Compose code."
                    val confirmLabel = extractNamedSlotText(dialogSlice, "confirmButton") ?: "Confirm"
                    val dismissLabel = extractNamedSlotText(dialogSlice, "dismissButton") ?: "Dismiss"
                    nodes += NativeUiNode.DialogNode(
                        title = cleanInterpolation(title),
                        body = cleanInterpolation(body),
                        confirmLabel = cleanInterpolation(confirmLabel),
                        dismissLabel = cleanInterpolation(dismissLabel)
                    )
                    val isDedicatedDialogScreen = callStack.size == 1 &&
                        callStack.first().endsWith("Dialog")
                    if (isDedicatedDialogScreen) {
                        i++
                    } else {
                        i += blockLen
                    }
                    continue
                }

                candidate.startsWith("ModalBottomSheet(") -> {
                    flushChips()
                    val blockLen = advancePastBlock(lines, i)
                    val sheetSlice = lines.subList(i, (i + blockLen).coerceAtMost(lines.size)).joinToString("\n")
                    nodes += buildBottomSheetNode(sheetSlice)
                    i += blockLen
                    continue
                }

                candidate.startsWith("LazyVerticalGrid(") || candidate.startsWith("LazyHorizontalGrid(") -> {
                    flushChips()
                    val blockLen = advancePastBlock(lines, i)
                    val gridSlice = lines.subList(i, (i + blockLen).coerceAtMost(lines.size)).joinToString("\n")
                    val cols = GRID_FIXED_COLS_REGEX.find(gridSlice)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        ?.coerceIn(2, 4) ?: 2
                    val quoted = extractUiQuotedStrings(gridSlice)
                        .map(::cleanInterpolation)
                        .filter { it.isNotBlank() && it.length > 1 }
                        .distinct()
                        .take(8)
                    val items = if (quoted.isNotEmpty()) {
                        quoted
                    } else {
                        listOf("Grid Item 1", "Grid Item 2", "Grid Item 3", "Grid Item 4")
                    }
                    nodes += NativeUiNode.GridSection(
                        columns = cols,
                        items = items
                    )
                    i += blockLen
                    continue
                }

                candidate.startsWith("Image(") || candidate.startsWith("AsyncImage(") -> {
                    flushChips()
                    val desc = extractNamedArgText(windowText, "contentDescription")
                        ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                        ?: "Image asset"
                    val isCircular = windowText.contains("CircleShape")
                    nodes += NativeUiNode.ImagePlaceholder(
                        description = cleanInterpolation(desc),
                        isCircular = isCircular
                    )
                    i += advancePastCall(lines, i)
                    continue
                }

                candidate.startsWith("LazyColumn(") || candidate.startsWith("LazyColumn {") -> {
                    flushChips()
                    val lazyBlockLen = advancePastBlock(lines, i)
                    val lazySlice = lines.subList(i, (i + lazyBlockLen.coerceAtLeast(35)).coerceAtMost(lines.size)).joinToString("\n")
                    if (!lazySlice.contains("items(") && !lazySlice.contains("itemsIndexed(")) {
                        val listItems = extractSampleListItems(lazySlice, seedItems)
                        if (listItems.isNotEmpty() && listItems.first().first != "Dynamic LazyColumn") {
                            nodes += NativeUiNode.ListSection(
                                itemLabel = "Items",
                                sampleItems = listItems
                            )
                        }
                    }
                }

                candidate.startsWith("items(") || candidate.startsWith("itemsIndexed(") -> {
                    flushChips()
                    flushDisplayIfNeeded()
                    val itemsBlockLen = advancePastBlock(lines, i)
                    val itemsSlice = lines.subList(i, (i + itemsBlockLen).coerceAtMost(lines.size)).joinToString("\n")
                    val isEmptyHistory = itemsSlice.contains("history", ignoreCase = true) &&
                        body.contains("No history", ignoreCase = true)
                    val listItems = if (isEmptyHistory) {
                        emptyList()
                    } else {
                        extractSampleListItems(itemsSlice, seedItems)
                    }
                    if (listItems.isNotEmpty()) {
                        nodes += NativeUiNode.ListSection(
                            itemLabel = "Items",
                            sampleItems = listItems
                        )
                    }
                    i += itemsBlockLen
                    continue
                }

                FOR_EACH_CALL_REGEX.containsMatchIn(candidate) -> {
                    val varMatch = FOR_EACH_VAR_REGEX.find(candidate)?.groupValues?.getOrNull(1)
                    val keyName = varMatch?.substringAfterLast('.')
                    val mappedRows = keyName?.let { buttonLists[it] }
                    val inlineRows = if (mappedRows == null && candidate.contains("listOf(")) {
                        extractRowsFromListSlice(windowText)
                    } else {
                        null
                    }
                    val resolvedRows = mappedRows ?: inlineRows
                    if (!resolvedRows.isNullOrEmpty()) {
                        flushChips()
                        flushDisplayIfNeeded()
                        resolvedRows.forEach { rowLabels ->
                            if (rowLabels.isNotEmpty()) {
                                nodes += buildButtonRow(rowLabels)
                            }
                        }
                        i += advancePastBlock(lines, i)
                        continue
                    }
                }

                candidate.startsWith("Row(") || candidate.startsWith("Row {") -> {
                    val rowLen = advancePastBlock(lines, i)
                    val rowSlice = lines.subList(i, (i + rowLen).coerceAtMost(lines.size)).joinToString("\n")
                    val hasForEachInside = rowSlice.contains(".forEach")
                    val hasInputControls = rowSlice.contains("Switch(") ||
                        rowSlice.contains("Checkbox(") ||
                        rowSlice.contains("Slider(") ||
                        rowSlice.contains("OutlinedTextField(")
                    if (!hasForEachInside && !hasInputControls) {
                        val rowButtons = extractRowButtonLabels(rowSlice)
                        if (rowButtons.size >= 2) {
                            flushChips()
                            flushDisplayIfNeeded()
                            nodes += buildButtonRow(rowButtons)
                            i += rowLen
                            continue
                        }
                    }
                }

                candidate.startsWith("Card(") || candidate.startsWith("ElevatedCard(") || candidate.startsWith("OutlinedCard(") ||
                    candidate.startsWith("Card {") || candidate.startsWith("ElevatedCard {") || candidate.startsWith("OutlinedCard {") -> {
                    flushChips()
                    val cardSlice = lines.subList(i, (i + 18).coerceAtMost(lines.size)).joinToString(" ")
                    val quoted = extractUiQuotedStrings(cardSlice)
                        .map(::cleanInterpolation)
                        .filter { it.isNotBlank() && it.length > 1 }
                    if (quoted.isNotEmpty()) {
                        flushDisplayIfNeeded()
                        nodes += NativeUiNode.CardNode(
                            title = quoted.first(),
                            body = quoted.drop(1).take(2).joinToString(" • "),
                            badge = if (cardSlice.contains("Badge") || cardSlice.contains("FilterChip")) "CARD" else "",
                            actionLabel = if (cardSlice.contains("Button(")) "Open" else "",
                            navTargetHint = extractNavigationHint(cardSlice)
                        )
                        i += advancePastCall(lines, i)
                        continue
                    }
                }

                candidate.startsWith("Text(") -> {
                    flushChips()
                    val rawText = (extractTextCall(windowText) ?: extractLabelOrText(windowText))
                        ?.let(::cleanInterpolation)
                    if (!rawText.isNullOrBlank() && !isDuplicateOfRecent(nodes, rawText)) {
                        flushDisplayIfNeeded()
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
                    } else if (rawText.isNullOrBlank()) {
                        val varExpr = DYNAMIC_TEXT_VAR_REGEX.find(windowText)?.groupValues?.getOrNull(1)
                        val shortVar = varExpr?.substringAfterLast('.')?.lowercase().orEmpty()
                        val looksLikeDisplay = shortVar in DISPLAY_STATE_VAR_NAMES ||
                            windowText.contains("display", ignoreCase = true) ||
                            windowText.contains("headline", ignoreCase = true) ||
                            windowText.contains("TextAlign.End") ||
                            windowText.contains("32.sp") ||
                            windowText.contains("36.sp") ||
                            windowText.contains("40.sp") ||
                            windowText.contains("48.sp")
                        if (!varExpr.isNullOrBlank() && looksLikeDisplay) {
                            val defaultVal = stateDefaults[varExpr.substringAfterLast('.')]
                                ?: stateDefaults[varExpr]
                                ?: if (shortVar.contains("expr")) "" else "0"
                            pendingDisplayTexts += varExpr.substringAfterLast('.') to defaultVal
                        }
                    }
                    i += advancePastCall(lines, i)
                    continue
                }

                else -> {
                    val helperName = HELPER_CALL_LINE_REGEX.find(candidate)?.groupValues?.getOrNull(1)
                    val helperBody = helperName?.let { composableBodies[it] }
                    if (helperName != null &&
                        helperBody != null &&
                        helperName !in callStack &&
                        callStack.size < 6 &&
                        !helperName.endsWith("Theme") &&
                        !helperName.endsWith("Preview")
                    ) {
                        flushChips()
                        flushDisplayIfNeeded()
                        val isSheetHelper = helperName.endsWith("BottomSheet") ||
                            helperName.endsWith("Sheet") ||
                            helperBody.contains("ModalBottomSheet")
                        if (isSheetHelper) {
                            nodes += buildBottomSheetNode(helperBody, fallbackTitle = formatScreenName(helperName))
                        } else {
                            val childNodes = parseComposeBody(
                                body = helperBody,
                                fallbackTitle = fallbackTitle,
                                composableBodies = composableBodies,
                                seedItems = seedItems,
                                buttonLists = buttonLists,
                                stateDefaults = stateDefaults,
                                callStack = callStack + helperName
                            )
                            childNodes.forEach { child ->
                                when (child) {
                                    is NativeUiNode.TopBar -> if (!hasTopBar) {
                                        hasTopBar = true
                                        nodes.add(0, child)
                                    }
                                    is NativeUiNode.Fab -> if (!hasFab) {
                                        hasFab = true
                                        fabNode = child
                                    }
                                    is NativeUiNode.BottomNavBar -> {
                                        child.tabs.forEach { tab ->
                                            if (tab !in navTabsBuffer) navTabsBuffer += tab
                                        }
                                    }
                                    else -> nodes += child
                                }
                            }
                        }
                        i += advancePastCall(lines, i)
                        continue
                    }
                }
            }
            i++
        }

        flushChips()
        flushDisplayIfNeeded()
        if (navBlockLines.isNotEmpty()) {
            extractNavTabLabels(navBlockLines.toString()).forEach { label ->
                if (label !in navTabsBuffer) {
                    navTabsBuffer += label
                }
            }
        }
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
                        itemLabel = "RecyclerView",
                        sampleItems = listOf(
                            "RecyclerView ($idAttr)" to "Bound to adapter at runtime"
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

    private fun buildBottomSheetNode(
        sheetSlice: String,
        fallbackTitle: String = "Bottom Sheet"
    ): NativeUiNode.BottomSheetNode {
        val texts = TEXT_CALL_REGEX.findAll(sheetSlice)
            .map { cleanInterpolation(it.groupValues[1]) }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()
        val inputLabels = Regex("(?:label|placeholder)\\s*=\\s*\\{[\\s\\S]{0,100}?\\bText\\s*\\(\\s*(?:text\\s*=\\s*)?\"([^\"]+)\"")
            .findAll(sheetSlice)
            .map { cleanInterpolation(it.groupValues[1]) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(4)
            .toList()
        val title = texts.firstOrNull() ?: fallbackTitle
        val body = texts.drop(1).filterNot { it in inputLabels }.take(2).joinToString(" • ")
            .ifBlank { "Tap below to complete action." }
        val action = if (sheetSlice.contains("Button(")) {
            texts.lastOrNull { it != title }.orEmpty().ifBlank { "Save" }
        } else {
            "Done"
        }
        return NativeUiNode.BottomSheetNode(
            title = title,
            body = body,
            actionLabel = action,
            inputLabels = inputLabels
        )
    }

    private val NON_SEED_LIST_REGEX = Regex(
        """(?:button|btn|key|pad|operator|memory|sci|func|tab|nav|color|palette|theme|chip|symbol)""",
        RegexOption.IGNORE_CASE
    )
    private val SHORT_KEY_TOKENS = setOf(
        "mc", "mr", "m+", "m-", "ms", "sin", "cos", "tan", "asin", "acos", "atan",
        "log", "ln", "sqrt", "√", "^", "!", "π", "pi", "e", "c", "ac", "ce", "del",
        "⌫", "%", "(", ")", "÷", "×", "/", "*", "-", "+", "=", ".", "+/-", "±"
    )
    private val DISPLAY_STATE_VAR_NAMES = setOf(
        "expression", "expr", "result", "display", "displaytext", "displayvalue",
        "input", "output", "formula", "equation", "answer", "currentinput", "value"
    )
    private val FOR_EACH_CALL_REGEX = Regex("""\.forEach(?:Indexed)?\s*\{""")
    private val FOR_EACH_VAR_REGEX = Regex("""([A-Za-z_][A-Za-z0-9_.]*)\s*\.forEach""")
    private val DYNAMIC_TEXT_VAR_REGEX = Regex("""\bText\s*\(\s*(?:text\s*=\s*)?([A-Za-z_][A-Za-z0-9_.]*)""")

    private fun extractStateDefaults(ktSources: Collection<String>): Map<String, String> {
        val map = linkedMapOf<String, String>()
        val stateRegex = Regex("""(?:val|var)\s+([A-Za-z_][A-Za-z0-9_]*)\s*(?::\s*String\s*)?(?:by\s+remember\s*\{\s*mutableStateOf\(\s*"([^"]*)"\s*\)\s*\}|=\s*"([^"]*)")""")
        ktSources.forEach { src ->
            stateRegex.findAll(src).forEach { m ->
                val name = m.groupValues[1]
                val v1 = m.groupValues[2]
                val v2 = m.groupValues[3]
                val value = v1.ifEmpty { v2 }
                map.putIfAbsent(name, value)
            }
        }
        return map
    }

    private fun extractButtonRowLists(ktSources: Collection<String>): Map<String, List<List<String>>> {
        val result = linkedMapOf<String, List<List<String>>>()
        val declRegex = Regex("""(?:val|var)\s+([A-Za-z_][A-Za-z0-9_]*)\s*(?::[^=]+)?=\s*listOf\s*\(""")
        ktSources.forEach { src ->
            declRegex.findAll(src).forEach { match ->
                val varName = match.groupValues[1]
                val openParenIdx = match.range.last
                val closeParenIdx = findMatchingParen(src, openParenIdx)
                if (closeParenIdx > openParenIdx) {
                    val inner = src.substring(openParenIdx + 1, closeParenIdx)
                    val rows = extractRowsFromListSlice("listOf($inner)")
                    if (rows.isNotEmpty()) {
                        result[varName] = rows
                    }
                }
            }
        }
        return result
    }

    private fun extractRowsFromListSlice(slice: String): List<List<String>> {
        val innerContent = slice.removePrefix("listOf(").removeSuffix(")")
        val innerListPrefix = Regex("""listOf\s*\(""")
        val nestedRows = mutableListOf<List<String>>()
        var searchFrom = 0
        while (searchFrom < innerContent.length) {
            val m = innerListPrefix.find(innerContent, searchFrom) ?: break
            val openParenIdx = m.range.last
            val closeParenIdx = findMatchingParen(innerContent, openParenIdx)
            if (closeParenIdx > openParenIdx) {
                val rowBody = innerContent.substring(openParenIdx + 1, closeParenIdx)
                val rowStrings = extractAllQuotedStrings(rowBody)
                    .map(::cleanInterpolation)
                    .filter { it.isNotBlank() && it.length <= 16 && !it.contains('{') }
                if (rowStrings.size >= 2) {
                    nestedRows += rowStrings
                }
                searchFrom = closeParenIdx + 1
            } else {
                searchFrom = m.range.last + 1
            }
        }
        if (nestedRows.isNotEmpty()) return nestedRows

        // Single 1D list of short strings or button objects (e.g., listOf("MC", "MR", "M+", "M-"))
        val flatStrings = extractAllQuotedStrings(innerContent)
            .map(::cleanInterpolation)
            .filter { it.isNotBlank() && it.length <= 14 && !it.contains('{') }
        if (flatStrings.size >= 2) {
            val looksLikeKeySet = flatStrings.count { it.length <= 6 || it.lowercase() in SHORT_KEY_TOKENS } >=
                (flatStrings.size * 0.6f)
            if (looksLikeKeySet) {
                return if (flatStrings.size <= 5) {
                    listOf(flatStrings)
                } else {
                    flatStrings.chunked(5)
                }
            }
        }
        return emptyList()
    }

    private fun extractRowButtonLabels(rowSlice: String): List<String> {
        val labels = mutableListOf<String>()
        val buttonCallRegex = Regex(
            """\b(?:[A-Za-z0-9_]*Button|Surface|Card|ElevatedCard|FilledTonalButton|OutlinedButton|TextButton)\s*\(([^)]{0,240})\)"""
        )
        val lines = rowSlice.lines()
        lines.forEachIndexed { idx, line ->
            val trimmed = line.trim()
            if (trimmed.contains("Button(") ||
                trimmed.contains("Key(") ||
                trimmed.contains("Surface(onClick") ||
                trimmed.contains("clickable")
            ) {
                val window = lines.subList(idx, (idx + 5).coerceAtMost(lines.size)).joinToString(" ")
                val quoted = extractUiQuotedStrings(window)
                    .map(::cleanInterpolation)
                    .firstOrNull { it.isNotBlank() && it.length <= 18 && !it.contains('{') }
                if (!quoted.isNullOrBlank()) {
                    labels += quoted
                }
            }
        }
        if (labels.size >= 2) return labels.distinct()
        buttonCallRegex.findAll(rowSlice).forEach { m ->
            extractUiQuotedStrings(m.groupValues[1])
                .map(::cleanInterpolation)
                .firstOrNull { it.isNotBlank() && it.length <= 18 }
                ?.let { labels += it }
        }
        return labels.distinct()
    }

    private fun buildButtonRow(labels: List<String>): NativeUiNode.ButtonRow {
        val accentTokens = setOf("=", "+", "-", "×", "÷", "*", "/", "c", "ac", "ce", "⌫", "del")
        val secondaryTokens = setOf("mc", "mr", "m+", "m-", "ms", "sin", "cos", "tan", "asin", "acos", "atan", "log", "ln", "√", "^", "!", "π", "e", "%", "(", ")")
        return NativeUiNode.ButtonRow(
            buttons = labels.map { label ->
                val lower = label.trim().lowercase()
                NativeUiNode.ButtonRowItem(
                    label = label,
                    isAccent = lower in accentTokens,
                    isSecondary = lower in secondaryTokens
                )
            }
        )
    }

    private fun findMatchingParen(source: String, openIdx: Int): Int {
        if (openIdx < 0 || openIdx >= source.length || source[openIdx] != '(') return -1
        var depth = 0
        var i = openIdx
        while (i < source.length) {
            val skipped = skipStringOrComment(source, i)
            if (skipped > i) {
                i = skipped
                continue
            }
            when (source[i]) {
                '(' -> depth++
                ')' -> {
                    depth--
                    if (depth == 0) return i
                }
            }
            i++
        }
        return -1
    }

    private fun extractProjectSeedItems(ktSources: Collection<String>): List<Pair<String, String>> {
        val listDeclRegex = Regex("""(?:(?:val|var)\s+([A-Za-z_][A-Za-z0-9_]*)\s*(?::[^=]+)?=\s*)?(?:mutableStateListOf|listOf)\s*\(""")
        val ctorRegex = Regex("""\b([A-Z][A-Za-z0-9_]*)\s*\(([^()]{6,220})\)""")
        val fieldIgnoreRegex = Regex("""^(?:com\.|androidx\.|http|#|0x)""", RegexOption.IGNORE_CASE)
        val items = mutableListOf<Pair<String, String>>()
        ktSources.forEach { src ->
            listDeclRegex.findAll(src).forEach { match ->
                val varName = match.groupValues[1]
                if (varName.isNotBlank() && NON_SEED_LIST_REGEX.containsMatchIn(varName)) {
                    return@forEach
                }
                val openIdx = match.range.last
                val closeIdx = findMatchingParen(src, openIdx)
                val searchRegion = if (closeIdx > openIdx) {
                    src.substring(openIdx + 1, closeIdx.coerceAtMost(openIdx + 2400))
                } else {
                    src.substring(openIdx + 1, (openIdx + 1600).coerceAtMost(src.length))
                }
                val candidateItems = mutableListOf<Pair<String, String>>()
                ctorRegex.findAll(searchRegion).forEach { ctorMatch ->
                    val typeName = ctorMatch.groupValues[1]
                    if (NON_SEED_LIST_REGEX.containsMatchIn(typeName)) return@forEach
                    val args = ctorMatch.groupValues[2]
                    val strings = extractAllQuotedStrings(args)
                        .map(::cleanInterpolation)
                        .filter { str ->
                            str.length in 2..60 &&
                                !fieldIgnoreRegex.containsMatchIn(str) &&
                                !str.contains('{')
                        }
                    if (strings.isNotEmpty()) {
                        val title = strings.first()
                        val subtitle = strings.drop(1).take(2).joinToString(" • ")
                        candidateItems += title to subtitle
                    }
                }
                val shortKeyCount = candidateItems.count { (t, s) ->
                    s.isBlank() && (t.length <= 4 || t.lowercase() in SHORT_KEY_TOKENS)
                }
                if (candidateItems.isNotEmpty() && shortKeyCount * 2 < candidateItems.size) {
                    items += candidateItems
                }
            }
        }
        return items.distinctBy { it.first }.take(6)
    }

    private fun extractSampleListItems(
        lazySlice: String,
        seedItems: List<Pair<String, String>> = emptyList()
    ): List<Pair<String, String>> {
        val quoted = extractUiQuotedStrings(lazySlice)
            .map(::cleanInterpolation)
            .filter { it.isNotBlank() && it.length > 2 && !it.contains('{') }
            .distinct()
        if (seedItems.isNotEmpty() && quoted.size <= 1) {
            return seedItems
        }
        return when {
            quoted.size >= 2 -> quoted.take(6).chunked(2).map { pair ->
                pair[0] to pair.getOrElse(1) { "" }
            }
            seedItems.isNotEmpty() -> seedItems
            quoted.size == 1 -> listOf(quoted[0] to "Parsed from LazyColumn")
            else -> listOf("Dynamic LazyColumn" to "Bound to runtime list data")
        }
    }

    private fun advancePastCall(lines: List<String>, startIdx: Int): Int {
        var depth = 0
        var seenOpen = false
        for (offset in 0 until 24) {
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

    private fun advancePastBlock(lines: List<String>, startIdx: Int): Int {
        var depth = 0
        var seenOpen = false
        for (offset in 0 until 220) {
            val idx = startIdx + offset
            if (idx >= lines.size) return offset.coerceAtLeast(1)
            val l = stripTrailingLineComment(lines[idx])
            val delta = computeBracketDelta(l)
            if (delta > 0 || l.contains('(') || l.contains('{')) {
                seenOpen = true
            }
            depth += delta
            if (seenOpen && depth <= 0) {
                return offset + 1
            }
        }
        return advancePastCall(lines, startIdx)
    }

    private fun extractNamedSlotText(slice: String, slotName: String): String? {
        val regex = Regex("\\b$slotName\\s*=\\s*\\{[\\s\\S]{0,200}?\\bText\\s*\\(\\s*(?:text\\s*=\\s*)?\"([^\"\\\\]*(?:\\\\.[^\"\\\\]*)*)\"")
        return regex.find(slice)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    private val GRID_FIXED_COLS_REGEX = Regex("GridCells\\.Fixed\\s*\\(\\s*(\\d+)\\s*\\)")
    private val METADATA_STRING_REGEX =
        Regex("(?:testTag\\s*\\(|contentDescription\\s*=|route\\s*=|tag\\s*=|key\\s*=)\\s*\"([^\"\\\\]*(?:\\\\.[^\"\\\\]*)*)\"")
    private val TEXT_CALL_REGEX =
        Regex("\\bText\\s*\\(\\s*(?:text\\s*=\\s*)?\"([^\"\\\\]*(?:\\\\.[^\"\\\\]*)*)\"")
    private val TITLE_SLOT_REGEX =
        Regex("\\btitle\\s*=\\s*\\{[\\s\\S]{0,160}?\\bText\\s*\\(\\s*(?:text\\s*=\\s*)?\"([^\"\\\\]*(?:\\\\.[^\"\\\\]*)*)\"")
    private val LABEL_SLOT_REGEX =
        Regex("\\blabel\\s*=\\s*\\{[\\s\\S]{0,120}?\\bText\\s*\\(\\s*(?:text\\s*=\\s*)?\"([^\"\\\\]*(?:\\\\.[^\"\\\\]*)*)\"")
    private val FLOAT_VALUE_REGEX =
        Regex("\\bvalue\\s*=\\s*(-?\\d+(?:\\.\\d+)?)f?\\b")
    private val VALUE_RANGE_REGEX =
        Regex("\\bvalueRange\\s*=\\s*(-?\\d+(?:\\.\\d+)?)f?\\s*\\.\\.\\s*(-?\\d+(?:\\.\\d+)?)f?")
    private val PROGRESS_VALUE_REGEX =
        Regex("\\bprogress\\s*=\\s*(?:\\{\\s*)?(\\d+(?:\\.\\d+)?)f?")

    private fun extractTitleText(slice: String): String? {
        TITLE_SLOT_REGEX.find(slice)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        return extractTextCall(slice) ?: extractLabelOrText(slice)
    }

    private fun extractTextCall(slice: String): String? {
        return TEXT_CALL_REGEX.find(slice)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun extractNavTabLabels(block: String): List<String> {
        val fromLabels = LABEL_SLOT_REGEX.findAll(block)
            .map { cleanInterpolation(it.groupValues[1]) }
            .filter { it.length in 1..20 }
            .distinct()
            .toList()
        if (fromLabels.isNotEmpty()) return fromLabels

        val fromTexts = TEXT_CALL_REGEX.findAll(block)
            .map { cleanInterpolation(it.groupValues[1]) }
            .filter { it.length in 1..20 }
            .distinct()
            .toList()
        if (fromTexts.isNotEmpty()) return fromTexts

        return extractUiQuotedStrings(block)
            .map(::cleanInterpolation)
            .filter { it.length in 2..18 && !it.contains("{") }
            .distinct()
    }

    private fun extractAdjacentLabel(lines: List<String>, currentIdx: Int): String? {
        val backStart = (currentIdx - 4).coerceAtLeast(0)
        for (j in currentIdx - 1 downTo backStart) {
            val l = stripTrailingLineComment(lines[j].trim())
            if (l.startsWith("Switch(") || l.startsWith("Checkbox(") || l.startsWith("Slider(") || l.startsWith("Button(")) {
                break
            }
            extractTextCall(l)?.takeIf { it.length in 1..48 }?.let { return it }
        }
        val forwardEnd = (currentIdx + 3).coerceAtMost(lines.size)
        for (j in currentIdx + 1 until forwardEnd) {
            val l = stripTrailingLineComment(lines[j].trim())
            if (l.startsWith("Switch(") || l.startsWith("Checkbox(") || l.startsWith("Slider(") || l.startsWith("Button(")) {
                break
            }
            extractTextCall(l)?.takeIf { it.length in 1..48 }?.let { return it }
        }
        return null
    }

    private fun extractSliderInitialValue(windowText: String): Float {
        val raw = FLOAT_VALUE_REGEX.find(windowText)?.groupValues?.getOrNull(1)?.toFloatOrNull()
            ?.takeIf { it.isFinite() } ?: return 0.5f
        val rangeMatch = VALUE_RANGE_REGEX.find(windowText)
        if (rangeMatch != null) {
            val min = rangeMatch.groupValues[1].toFloatOrNull()
            val max = rangeMatch.groupValues[2].toFloatOrNull()
            if (min != null && max != null && min.isFinite() && max.isFinite() && max > min) {
                return ((raw - min) / (max - min)).coerceIn(0f, 1f)
            }
        }
        return raw.coerceIn(0f, 1f)
    }

    private fun extractProgressValue(windowText: String): Float? {
        return PROGRESS_VALUE_REGEX.find(windowText)
            ?.groupValues?.getOrNull(1)
            ?.toFloatOrNull()
            ?.takeIf { it.isFinite() }
            ?.coerceIn(0f, 1f)
    }

    private val NAV_ROUTE_CALL_REGEX =
        Regex("\\bnavigate\\s*\\(\\s*\"([^\"]+)\"")
    private val NAV_CALLBACK_REGEX =
        Regex("\\b(?:onNavigateTo|navigateTo|open|show|goTo)([A-Z][A-Za-z0-9_]*)\\s*(?:\\(|=)")
    private val COMPOSABLE_ROUTE_REGEX =
        Regex("\\bcomposable\\s*\\(\\s*(?:route\\s*=\\s*)?\"([^\"]+)\"[^\\{]*\\{[\\s\\S]{0,450}?\\b([A-Z][A-Za-z0-9_]*)\\s*\\(")
    private val TYPED_COMPOSABLE_ROUTE_REGEX =
        Regex("\\bcomposable\\s*<\\s*([A-Za-z0-9_.]+)\\s*>\\s*(?:\\([^)]*\\))?\\s*\\{[\\s\\S]{0,450}?\\b([A-Z][A-Za-z0-9_]*)\\s*\\(")

    private fun extractNavigationHint(slice: String): String? {
        NAV_ROUTE_CALL_REGEX.find(slice)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        NAV_CALLBACK_REGEX.find(slice)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        return null
    }

    private fun normalizeNavKey(raw: String): String =
        raw.lowercase()
            .substringBefore('/')
            .substringBefore('?')
            .removePrefix("route_")
            .removeSuffix("screen")
            .removeSuffix("page")
            .removeSuffix("view")
            .removeSuffix("dialog")
            .replace(Regex("[^a-z0-9]"), "")

    private fun resolveNavigationLinks(
        screens: List<NativeAndroidScreen>,
        ktSources: Collection<String>
    ): List<NativeAndroidScreen> {
        if (screens.size < 2) return screens

        val routeByScreenKey = mutableMapOf<String, String>()
        ktSources.forEach { src ->
            COMPOSABLE_ROUTE_REGEX.findAll(src).forEach { match ->
                val route = match.groupValues[1].trim()
                val fnName = match.groupValues[2].trim()
                if (route.isNotEmpty() && fnName.isNotEmpty()) {
                    routeByScreenKey.putIfAbsent(normalizeNavKey(fnName), route)
                }
            }
            TYPED_COMPOSABLE_ROUTE_REGEX.findAll(src).forEach { match ->
                val route = match.groupValues[1].substringAfterLast('.').trim()
                val fnName = match.groupValues[2].trim()
                if (route.isNotEmpty() && fnName.isNotEmpty()) {
                    routeByScreenKey.putIfAbsent(normalizeNavKey(fnName), route)
                }
            }
        }

        val withRoutes = screens.map { screen ->
            val rawFn = screen.id.substringAfterLast('_')
            val matchedRoute = routeByScreenKey[normalizeNavKey(screen.name)]
                ?: routeByScreenKey[normalizeNavKey(rawFn)]
            screen.copy(route = matchedRoute)
        }

        fun findScreenId(hint: String?, currentId: String): String? {
            if (hint.isNullOrBlank()) return null
            val targetKey = normalizeNavKey(hint)
            if (targetKey.length < 2) return null
            val exact = withRoutes.firstOrNull { screen ->
                screen.id != currentId && (
                    normalizeNavKey(screen.route.orEmpty()) == targetKey ||
                        normalizeNavKey(screen.name) == targetKey ||
                        normalizeNavKey(screen.id.substringAfterLast('_')) == targetKey
                    )
            }
            if (exact != null) return exact.id
            return withRoutes.firstOrNull { screen ->
                if (screen.id == currentId) return@firstOrNull false
                val screenKey = normalizeNavKey(screen.name)
                val routeKey = normalizeNavKey(screen.route.orEmpty())
                (screenKey.isNotEmpty() && (screenKey.contains(targetKey) || targetKey.contains(screenKey))) ||
                    (routeKey.isNotEmpty() && (routeKey.contains(targetKey) || targetKey.contains(routeKey)))
            }?.id
        }

        return withRoutes.map { screen ->
            val resolvedNodes = screen.nodes.map { node ->
                when (node) {
                    is NativeUiNode.ButtonNode -> node.copy(
                        navTargetScreenId = findScreenId(node.navTargetHint, screen.id)
                            ?: findScreenId(node.label, screen.id)
                    )
                    is NativeUiNode.CardNode -> node.copy(
                        navTargetScreenId = findScreenId(node.navTargetHint, screen.id)
                    )
                    is NativeUiNode.Fab -> node.copy(
                        navTargetScreenId = findScreenId(node.navTargetHint, screen.id)
                            ?: findScreenId(node.label, screen.id)
                            ?: withRoutes.firstOrNull { s ->
                                s.id != screen.id && (
                                    s.name.contains("Editor", ignoreCase = true) ||
                                        s.name.contains("Add", ignoreCase = true) ||
                                        s.name.contains("Create", ignoreCase = true) ||
                                        s.name.contains("New", ignoreCase = true)
                                    )
                            }?.id
                    )
                    is NativeUiNode.BottomNavBar -> {
                        val map = buildMap {
                            node.tabs.forEachIndexed { idx, tabLabel ->
                                val matched = withRoutes.firstOrNull { s ->
                                    normalizeNavKey(s.name) == normalizeNavKey(tabLabel) ||
                                        normalizeNavKey(s.route.orEmpty()) == normalizeNavKey(tabLabel)
                                } ?: withRoutes.firstOrNull { s ->
                                    val tk = normalizeNavKey(tabLabel)
                                    val sk = normalizeNavKey(s.name)
                                    tk.length >= 3 && sk.length >= 3 && (sk.contains(tk) || tk.contains(sk))
                                }
                                if (matched != null) put(idx, matched.id)
                            }
                        }
                        node.copy(tabTargets = map)
                    }
                    else -> node
                }
            }
            screen.copy(nodes = resolvedNodes)
        }
    }

    private fun extractUiQuotedStrings(slice: String): List<String> {
        val stripped = METADATA_STRING_REGEX.replace(slice, "")
        return extractAllQuotedStrings(stripped)
    }

    private fun extractNamedArgText(slice: String, argName: String): String? {
        val idx = slice.indexOf("$argName =")
        if (idx == -1) return null
        val sub = slice.substring(idx, (idx + 120).coerceAtMost(slice.length))
        return extractFirstQuotedString(sub)
    }

    private fun extractLabelOrText(slice: String): String? {
        return extractUiQuotedStrings(slice).firstOrNull()
    }

    private fun extractFirstQuotedString(text: String): String? {
        val regex = "\"([^\"\\\\]*(?:\\\\.[^\"\\\\]*)*)\"".toRegex()
        return regex.find(text)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun extractAllQuotedStrings(text: String): List<String> {
        val regex = "\"([^\"\\\\]*(?:\\\\.[^\"\\\\]*)*)\"".toRegex()
        return regex.findAll(text).map { it.groupValues[1].trim() }.toList()
    }

    private val TEMPLATE_EXPR_REGEX = Regex("\\$\\{([^\\}]*)\\}")
    private val TEMPLATE_VAR_REGEX = Regex("\\$([A-Za-z_][A-Za-z0-9_.]*)")

    private fun cleanInterpolation(raw: String): String {
        return raw
            .replace(TEMPLATE_EXPR_REGEX) { "{${it.groupValues[1].trim()}}" }
            .replace(TEMPLATE_VAR_REGEX) { "{${it.groupValues[1]}}" }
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
