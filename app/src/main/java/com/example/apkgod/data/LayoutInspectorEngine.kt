package com.example.apkgod.data

data class LayoutTreeNode(
    val id: String,
    val tagName: String,
    val attributes: Map<String, String>,
    val children: List<LayoutTreeNode>,
    val padding: String = "8dp",
    val margin: String = "0dp",
    val depth: Int = 0,
    val summary: String = "",
    val sourceFile: String = "",
    val sourceLine: Int = 1
)

object LayoutInspectorEngine {

    private val VOID_HTML_TAGS = setOf(
        "area", "base", "br", "col", "embed", "hr", "img", "input",
        "link", "meta", "param", "source", "track", "wbr", "!doctype"
    )

    private val HTML_TOKEN_REGEX = Regex("""<(/?)([a-zA-Z][a-zA-Z0-9-]*)\b([^>]*)>""")

    fun parseProjectToLayoutTree(
        projectFiles: Map<String, String>,
        preferredHtmlPath: String? = null
    ): List<LayoutTreeNode> {
        if (projectFiles.isEmpty()) {
            return parseHtmlToLayoutTree("")
        }
        if (ApkBuilder.isNativeAndroidProject(projectFiles)) {
            return parseNativeAndroidToLayoutTree(projectFiles)
        }
        val htmlEntry = preferredHtmlPath
            ?.let { path -> projectFiles.entries.firstOrNull { it.key.equals(path, ignoreCase = true) } }
            ?: projectFiles.entries.firstOrNull { it.key.equals("index.html", ignoreCase = true) }
            ?: projectFiles.entries.firstOrNull { it.key.endsWith(".html", ignoreCase = true) }
        return parseHtmlToLayoutTree(
            htmlContent = htmlEntry?.value.orEmpty(),
            sourceFile = htmlEntry?.key.orEmpty()
        )
    }

    fun parseNativeAndroidToLayoutTree(projectFiles: Map<String, String>): List<LayoutTreeNode> {
        val doc = NativeAndroidPreviewParser.parse(projectFiles)
        var counter = 1
        fun nextId(prefix: String): String = "$prefix-${counter++}"

        val screenNodes = doc.screens.map { screen ->
            val fileContent = projectFiles[screen.sourceFile].orEmpty()
            val screenLine = findLineInSource(fileContent, screen.name.replace(" ", ""))
                ?: findLineInSource(fileContent, "@Composable")
                ?: 1

            val topBarNodes = screen.nodes.filterIsInstance<NativeUiNode.TopBar>()
            val bottomNavNodes = screen.nodes.filterIsInstance<NativeUiNode.BottomNavBar>()
            val fabNodes = screen.nodes.filterIsInstance<NativeUiNode.Fab>()
            val bodyUiNodes = screen.nodes.filter {
                it !is NativeUiNode.TopBar &&
                    it !is NativeUiNode.BottomNavBar &&
                    it !is NativeUiNode.Fab
            }

            val bodyChildren = bodyUiNodes.map { node ->
                nativeNodeToLayoutTreeNode(
                    node = node,
                    depth = 3,
                    sourceFile = screen.sourceFile,
                    fileContent = fileContent,
                    idProvider = { nextId("compose") }
                )
            }

            val scaffoldChildren = buildList {
                topBarNodes.forEach { top ->
                    add(
                        LayoutTreeNode(
                            id = nextId("topbar"),
                            tagName = if (screen.isXmlLayout) "<Toolbar>" else "TopAppBar",
                            attributes = buildMap {
                                put("title", top.title)
                                if (top.subtitle.isNotBlank()) put("subtitle", top.subtitle)
                                if (top.hasBack) put("navigationIcon", "ArrowBack")
                            },
                            children = emptyList(),
                            padding = "12dp",
                            margin = "0dp",
                            depth = 2,
                            summary = top.title,
                            sourceFile = screen.sourceFile,
                            sourceLine = findLineInSource(fileContent, top.title) ?: screenLine
                        )
                    )
                }

                add(
                    LayoutTreeNode(
                        id = nextId("body"),
                        tagName = if (screen.isXmlLayout) "<LinearLayout>" else "Column",
                        attributes = mapOf(
                            "modifier" to "fillMaxSize()",
                            "verticalArrangement" to "spacedBy(10.dp)"
                        ),
                        children = bodyChildren,
                        padding = "14dp",
                        margin = "0dp",
                        depth = 2,
                        summary = "${bodyChildren.size} components",
                        sourceFile = screen.sourceFile,
                        sourceLine = screenLine
                    )
                )

                bottomNavNodes.forEach { nav ->
                    add(
                        LayoutTreeNode(
                            id = nextId("nav"),
                            tagName = "NavigationBar",
                            attributes = mapOf("tabs" to nav.tabs.joinToString(", ")),
                            children = nav.tabs.map { tab ->
                                LayoutTreeNode(
                                    id = nextId("navitem"),
                                    tagName = "NavigationBarItem",
                                    attributes = mapOf("label" to tab),
                                    children = emptyList(),
                                    padding = "8dp",
                                    margin = "0dp",
                                    depth = 3,
                                    summary = tab,
                                    sourceFile = screen.sourceFile,
                                    sourceLine = findLineInSource(fileContent, tab) ?: screenLine
                                )
                            },
                            padding = "8dp",
                            margin = "0dp",
                            depth = 2,
                            summary = "${nav.tabs.size} tabs",
                            sourceFile = screen.sourceFile,
                            sourceLine = findLineInSource(fileContent, "NavigationBar") ?: screenLine
                        )
                    )
                }

                fabNodes.forEach { fab ->
                    add(
                        LayoutTreeNode(
                            id = nextId("fab"),
                            tagName = "FloatingActionButton",
                            attributes = mapOf("icon" to fab.iconHint, "contentDescription" to fab.label),
                            children = emptyList(),
                            padding = "16dp",
                            margin = "16dp",
                            depth = 2,
                            summary = fab.label,
                            sourceFile = screen.sourceFile,
                            sourceLine = findLineInSource(fileContent, "FloatingActionButton") ?: screenLine
                        )
                    )
                }
            }

            LayoutTreeNode(
                id = nextId("screen"),
                tagName = if (screen.isXmlLayout) "<${screen.sourceFile.substringAfterLast('/')}>" else "${screen.name.replace(" ", "")}()",
                attributes = buildMap {
                    put("file", screen.sourceFile)
                    put("type", if (screen.isXmlLayout) "Android XML Layout" else "Jetpack Compose")
                    put("nodes", "${screen.nodes.size}")
                },
                children = listOf(
                    LayoutTreeNode(
                        id = nextId("scaffold"),
                        tagName = if (screen.isXmlLayout) "<ViewGroup>" else "Scaffold",
                        attributes = mapOf("theme" to "Material3"),
                        children = scaffoldChildren,
                        padding = "0dp",
                        margin = "0dp",
                        depth = 1,
                        summary = screen.name,
                        sourceFile = screen.sourceFile,
                        sourceLine = screenLine
                    )
                ),
                padding = "0dp",
                margin = "0dp",
                depth = 1,
                summary = screen.name,
                sourceFile = screen.sourceFile,
                sourceLine = screenLine
            )
        }

        val accentHex = String.format("#%08X", doc.accentColorArgb)
        return listOf(
            LayoutTreeNode(
                id = "root-android-app",
                tagName = "Application(\"${doc.appName}\")",
                attributes = mapOf(
                    "package" to doc.packageName,
                    "accent" to accentHex,
                    "screens" to "${doc.screens.size}",
                    "ktFiles" to "${doc.ktFileCount}",
                    "xmlFiles" to "${doc.xmlFileCount}"
                ),
                children = screenNodes,
                padding = "0dp",
                margin = "0dp",
                depth = 0,
                summary = "${doc.screens.size} screens",
                sourceFile = doc.screens.firstOrNull()?.sourceFile.orEmpty(),
                sourceLine = 1
            )
        )
    }

    private fun nativeNodeToLayoutTreeNode(
        node: NativeUiNode,
        depth: Int,
        sourceFile: String,
        fileContent: String,
        idProvider: () -> String
    ): LayoutTreeNode {
        return when (node) {
            is NativeUiNode.SearchField -> LayoutTreeNode(
                id = idProvider(),
                tagName = "OutlinedTextField",
                attributes = mapOf("role" to "search", "placeholder" to node.placeholder),
                children = emptyList(),
                padding = "12dp",
                margin = "4dp",
                depth = depth,
                summary = node.placeholder,
                sourceFile = sourceFile,
                sourceLine = findLineInSource(fileContent, node.placeholder) ?: 1
            )
            is NativeUiNode.ChipRow -> LayoutTreeNode(
                id = idProvider(),
                tagName = "ChipRow",
                attributes = mapOf("count" to "${node.labels.size}"),
                children = node.labels.map { lbl ->
                    LayoutTreeNode(
                        id = idProvider(),
                        tagName = "FilterChip",
                        attributes = mapOf("label" to lbl),
                        children = emptyList(),
                        padding = "8dp",
                        margin = "4dp",
                        depth = depth + 1,
                        summary = lbl,
                        sourceFile = sourceFile,
                        sourceLine = findLineInSource(fileContent, lbl) ?: 1
                    )
                },
                padding = "4dp",
                margin = "4dp",
                depth = depth,
                summary = node.labels.joinToString(" · "),
                sourceFile = sourceFile,
                sourceLine = findLineInSource(fileContent, node.labels.firstOrNull().orEmpty()) ?: 1
            )
            is NativeUiNode.Heading -> LayoutTreeNode(
                id = idProvider(),
                tagName = "Text",
                attributes = mapOf("style" to "titleLarge", "level" to "${node.level}", "text" to node.text),
                children = emptyList(),
                padding = "2dp",
                margin = "4dp",
                depth = depth,
                summary = node.text,
                sourceFile = sourceFile,
                sourceLine = findLineInSource(fileContent, node.text) ?: 1
            )
            is NativeUiNode.BodyText -> LayoutTreeNode(
                id = idProvider(),
                tagName = "Text",
                attributes = mapOf("style" to if (node.isMuted) "bodySmall" else "bodyMedium", "text" to node.text),
                children = emptyList(),
                padding = "2dp",
                margin = "4dp",
                depth = depth,
                summary = node.text,
                sourceFile = sourceFile,
                sourceLine = findLineInSource(fileContent, node.text) ?: 1
            )
            is NativeUiNode.TextInput -> LayoutTreeNode(
                id = idProvider(),
                tagName = "OutlinedTextField",
                attributes = mapOf("id" to node.id, "label" to node.label, "placeholder" to node.placeholder),
                children = emptyList(),
                padding = "12dp",
                margin = "4dp",
                depth = depth,
                summary = node.label,
                sourceFile = sourceFile,
                sourceLine = findLineInSource(fileContent, node.label) ?: 1
            )
            is NativeUiNode.ButtonNode -> LayoutTreeNode(
                id = idProvider(),
                tagName = when (node.style) {
                    NativeButtonStyle.FILLED -> "Button"
                    NativeButtonStyle.TONAL -> "FilledTonalButton"
                    NativeButtonStyle.OUTLINED -> "OutlinedButton"
                    NativeButtonStyle.TEXT -> "TextButton"
                },
                attributes = mapOf("id" to node.id, "label" to node.label, "minHeight" to "48dp"),
                children = emptyList(),
                padding = "16dp",
                margin = "4dp",
                depth = depth,
                summary = node.label,
                sourceFile = sourceFile,
                sourceLine = findLineInSource(fileContent, node.label) ?: 1
            )
            is NativeUiNode.SwitchNode -> LayoutTreeNode(
                id = idProvider(),
                tagName = "Switch",
                attributes = mapOf("id" to node.id, "label" to node.label, "checked" to "${node.initialChecked}"),
                children = emptyList(),
                padding = "12dp",
                margin = "4dp",
                depth = depth,
                summary = node.label,
                sourceFile = sourceFile,
                sourceLine = findLineInSource(fileContent, "Switch") ?: 1
            )
            is NativeUiNode.CheckboxNode -> LayoutTreeNode(
                id = idProvider(),
                tagName = "Checkbox",
                attributes = mapOf("id" to node.id, "label" to node.label, "checked" to "${node.initialChecked}"),
                children = emptyList(),
                padding = "8dp",
                margin = "4dp",
                depth = depth,
                summary = node.label,
                sourceFile = sourceFile,
                sourceLine = findLineInSource(fileContent, "Checkbox") ?: 1
            )
            is NativeUiNode.SliderNode -> LayoutTreeNode(
                id = idProvider(),
                tagName = "Slider",
                attributes = mapOf("id" to node.id, "value" to "${(node.initialValue * 100).toInt()}%"),
                children = emptyList(),
                padding = "8dp",
                margin = "4dp",
                depth = depth,
                summary = node.label,
                sourceFile = sourceFile,
                sourceLine = findLineInSource(fileContent, "Slider") ?: 1
            )
            is NativeUiNode.ProgressNode -> LayoutTreeNode(
                id = idProvider(),
                tagName = "LinearProgressIndicator",
                attributes = mapOf("progress" to "${(node.progress * 100).toInt()}%"),
                children = emptyList(),
                padding = "4dp",
                margin = "4dp",
                depth = depth,
                summary = node.label,
                sourceFile = sourceFile,
                sourceLine = findLineInSource(fileContent, "ProgressIndicator") ?: 1
            )
            is NativeUiNode.CardNode -> LayoutTreeNode(
                id = idProvider(),
                tagName = "Card",
                attributes = buildMap {
                    put("title", node.title)
                    if (node.body.isNotBlank()) put("body", node.body)
                    if (node.badge.isNotBlank()) put("badge", node.badge)
                },
                children = emptyList(),
                padding = "14dp",
                margin = "4dp",
                depth = depth,
                summary = node.title,
                sourceFile = sourceFile,
                sourceLine = findLineInSource(fileContent, node.title) ?: 1
            )
            is NativeUiNode.ListSection -> LayoutTreeNode(
                id = idProvider(),
                tagName = "LazyColumn",
                attributes = mapOf("items" to "${node.sampleItems.size}"),
                children = node.sampleItems.map { (title, sub) ->
                    LayoutTreeNode(
                        id = idProvider(),
                        tagName = "ListItem",
                        attributes = mapOf("headline" to title, "supportingText" to sub),
                        children = emptyList(),
                        padding = "12dp",
                        margin = "4dp",
                        depth = depth + 1,
                        summary = title,
                        sourceFile = sourceFile,
                        sourceLine = findLineInSource(fileContent, title) ?: 1
                    )
                },
                padding = "8dp",
                margin = "4dp",
                depth = depth,
                summary = "${node.sampleItems.size} items",
                sourceFile = sourceFile,
                sourceLine = findLineInSource(fileContent, "LazyColumn") ?: 1
            )
            is NativeUiNode.TopBar,
            is NativeUiNode.Fab,
            is NativeUiNode.BottomNavBar -> LayoutTreeNode(
                id = idProvider(),
                tagName = "Node",
                attributes = emptyMap(),
                children = emptyList(),
                depth = depth,
                sourceFile = sourceFile,
                sourceLine = 1
            )
        }
    }

    fun parseHtmlToLayoutTree(
        htmlContent: String,
        sourceFile: String = "index.html"
    ): List<LayoutTreeNode> {
        if (htmlContent.isBlank()) {
            return listOf(
                LayoutTreeNode(
                    id = "root-empty",
                    tagName = "<html>",
                    attributes = emptyMap(),
                    children = emptyList(),
                    depth = 0,
                    sourceFile = sourceFile,
                    sourceLine = 1
                )
            )
        }

        val cleaned = htmlContent
            .replace(Regex("<!--[\\s\\S]*?-->"), "")
            .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE)) { m ->
                "\n".repeat(m.value.count { it == '\n' })
            }
            .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE)) { m ->
                "\n".repeat(m.value.count { it == '\n' })
            }

        val bodyMatch = Regex("""<body\b[^>]*>([\s\S]*?)</body>""", RegexOption.IGNORE_CASE).find(cleaned)
        val snippet = bodyMatch?.groupValues?.getOrNull(1) ?: cleaned
        val baseLineOffset = if (bodyMatch != null) {
            cleaned.substring(0, bodyMatch.range.first).count { it == '\n' }
        } else {
            0
        }

        data class MutableNode(
            val id: String,
            val tag: String,
            val tagName: String,
            val attrs: Map<String, String>,
            val padding: String,
            val margin: String,
            val summary: String,
            val sourceLine: Int,
            val children: MutableList<MutableNode> = mutableListOf()
        )

        val bodyRoot = MutableNode(
            id = "node-body",
            tag = "body",
            tagName = "<body>",
            attrs = mapOf("class" to "viewport-root"),
            padding = "16px",
            margin = "0px",
            summary = sourceFile.ifBlank { "Document Body" },
            sourceLine = baseLineOffset + 1
        )

        val stack = ArrayDeque<MutableNode>()
        stack.addLast(bodyRoot)

        var counter = 1
        val matches = HTML_TOKEN_REGEX.findAll(snippet).take(120).toList()
        for (idx in matches.indices) {
            val match = matches[idx]
            val isClosing = match.groupValues[1] == "/"
            val rawTag = match.groupValues[2].lowercase()
            val attrStr = match.groupValues[3]
            val isSelfClosing = attrStr.trimEnd().endsWith("/") || rawTag in VOID_HTML_TAGS

            if (rawTag in setOf("html", "head", "body", "meta", "link", "script", "style", "title")) {
                continue
            }

            if (isClosing) {
                while (stack.size > 1) {
                    val popped = stack.removeLast()
                    if (popped.tag == rawTag) break
                }
                continue
            }

            val attrs = parseAttributes(attrStr)
            val lineNum = baseLineOffset + snippet.substring(0, match.range.first).count { it == '\n' } + 1

            // Grab immediate text before the next tag for a helpful summary
            val nextStart = matches.getOrNull(idx + 1)?.range?.first ?: snippet.length
            val rawInner = if (nextStart > match.range.last + 1) {
                snippet.substring(match.range.last + 1, nextStart)
                    .replace(Regex("\\s+"), " ")
                    .trim()
            } else {
                ""
            }
            val summary = when {
                !attrs["id"].isNullOrBlank() -> "#${attrs["id"]}"
                rawInner.isNotBlank() -> rawInner.take(36)
                !attrs["placeholder"].isNullOrBlank() -> attrs["placeholder"]!!
                !attrs["class"].isNullOrBlank() -> ".${attrs["class"]!!.split(" ").first()}"
                else -> ""
            }

            val styleAttr = attrs["style"].orEmpty()
            val padding = extractCssProp(styleAttr, "padding") ?: attrs["padding"] ?: defaultPaddingForTag(rawTag)
            val margin = extractCssProp(styleAttr, "margin") ?: attrs["margin"] ?: "0px"

            val node = MutableNode(
                id = "node-${counter++}",
                tag = rawTag,
                tagName = "<$rawTag>",
                attrs = attrs,
                padding = padding,
                margin = margin,
                summary = summary,
                sourceLine = lineNum
            )
            stack.last().children.add(node)
            if (!isSelfClosing && stack.size < 10) {
                stack.addLast(node)
            }
        }

        fun freeze(node: MutableNode, depth: Int): LayoutTreeNode = LayoutTreeNode(
            id = node.id,
            tagName = node.tagName,
            attributes = node.attrs,
            children = node.children.map { freeze(it, depth + 1) },
            padding = node.padding,
            margin = node.margin,
            depth = depth,
            summary = node.summary,
            sourceFile = sourceFile,
            sourceLine = node.sourceLine
        )

        val frozenBody = freeze(bodyRoot, 1)
        val finalBody = if (frozenBody.children.isEmpty()) {
            frozenBody.copy(
                children = listOf(
                    LayoutTreeNode(
                        id = "node-default",
                        tagName = "<Column>",
                        attributes = mapOf("modifier" to "fillMaxSize"),
                        children = emptyList(),
                        depth = 2,
                        sourceFile = sourceFile,
                        sourceLine = 1
                    )
                )
            )
        } else {
            frozenBody
        }

        val headTitle = Regex("""<title[^>]*>([\s\S]*?)</title>""", RegexOption.IGNORE_CASE)
            .find(htmlContent)?.groupValues?.getOrNull(1)?.trim().orEmpty()

        return listOf(
            LayoutTreeNode(
                id = "root-html",
                tagName = "<html>",
                attributes = mapOf("lang" to "en", "file" to sourceFile),
                children = listOf(
                    LayoutTreeNode(
                        id = "node-head",
                        tagName = "<head>",
                        attributes = if (headTitle.isNotBlank()) mapOf("title" to headTitle) else emptyMap(),
                        children = emptyList(),
                        depth = 1,
                        summary = headTitle,
                        sourceFile = sourceFile,
                        sourceLine = 1
                    ),
                    finalBody
                ),
                depth = 0,
                summary = headTitle.ifBlank { sourceFile },
                sourceFile = sourceFile,
                sourceLine = 1
            )
        )
    }

    private fun extractCssProp(style: String, prop: String): String? {
        if (style.isBlank()) return null
        val match = Regex("""\b$prop\s*:\s*([^;]+)""", RegexOption.IGNORE_CASE).find(style)
        return match?.groupValues?.getOrNull(1)?.trim()
    }

    private fun defaultPaddingForTag(tag: String): String = when (tag) {
        "button", "a" -> "10px 14px"
        "input", "textarea", "select" -> "10px 12px"
        "section", "article", "form", "div", "main" -> "12px"
        else -> "4px"
    }

    private fun findLineInSource(source: String, token: String): Int? {
        if (source.isBlank() || token.isBlank()) return null
        val lines = source.lines()
        val idx = lines.indexOfFirst { it.contains(token, ignoreCase = true) }
        return if (idx >= 0) idx + 1 else null
    }

    private fun parseAttributes(attrStr: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val attrRegex = Regex("""([a-zA-Z0-9_-]+)\s*=\s*(["'])(.*?)\2""")
        attrRegex.findAll(attrStr).forEach { m ->
            map[m.groupValues[1]] = m.groupValues[3]
        }
        return map
    }
}
