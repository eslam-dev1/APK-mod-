package com.example.apkgod.data

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

enum class CodeContext(val displayName: String) {
    HTML("HTML"),
    HTML_TAG("TAG ATTR"),
    CSS("CSS"),
    JAVASCRIPT("JS"),
    XML("XML"),
    XML_TAG("XML ATTR"),
    XML_ATTR_VALUE("XML VAL"),
    KOTLIN("KOTLIN"),
    JAVA("JAVA"),
    GRADLE("GRADLE"),
    JSON("JSON")
}

enum class SuggestionKind(val badge: String) {
    TAG("TAG"),
    ATTRIBUTE("ATTR"),
    CSS_PROPERTY("CSS"),
    CSS_VALUE("VAL"),
    JS_SNIPPET("JS"),
    KOTLIN_SNIPPET("KT"),
    KOTLIN_KEYWORD("KW"),
    KOTLIN_SYMBOL("SYM"),
    KOTLIN_MEMBER("MEM"),
    KOTLIN_ANNOTATION("ANN"),
    JAVA_SNIPPET("JAVA"),
    XML_SNIPPET("XML"),
    XML_VALUE("VAL"),
    AI("AI")
}

data class CodeSuggestion(
    val label: String,
    val insertText: String,
    val detail: String,
    val kind: SuggestionKind,
    val replaceStart: Int,
    val replaceEnd: Int,
    val cursorOffsetFromStart: Int = insertText.length
)

data class AiCompletionState(
    val suggestions: List<CodeSuggestion> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

private data class SuggestionTemplate(
    val label: String,
    val insertText: String,
    val detail: String,
    val kind: SuggestionKind,
    val cursorOffset: Int = insertText.length
)

private data class XmlCursorMeta(
    val subContext: CodeContext,
    val enclosingTag: String,
    val attributeName: String,
    val existingAttributes: Set<String>
)

object CodeAutocompleteEngine {

    private val htmlTagSnippets = listOf(
        SuggestionTemplate("<div>", "<div>\n    \n</div>", "Container block", SuggestionKind.TAG, 10),
        SuggestionTemplate("<button>", "<button onclick=\"\">\n    Click\n</button>", "Interactive button", SuggestionKind.TAG, 17),
        SuggestionTemplate("<section>", "<section class=\"\">\n    \n</section>", "Page section", SuggestionKind.TAG, 16),
        SuggestionTemplate("<header>", "<header>\n    \n</header>", "Header section", SuggestionKind.TAG, 13),
        SuggestionTemplate("<main>", "<main>\n    \n</main>", "Main content", SuggestionKind.TAG, 11),
        SuggestionTemplate("<h1>", "<h1></h1>", "Primary heading", SuggestionKind.TAG, 4),
        SuggestionTemplate("<h2>", "<h2></h2>", "Secondary heading", SuggestionKind.TAG, 4),
        SuggestionTemplate("<p>", "<p></p>", "Paragraph", SuggestionKind.TAG, 3),
        SuggestionTemplate("<span>", "<span></span>", "Inline span", SuggestionKind.TAG, 6),
        SuggestionTemplate("<input>", "<input type=\"text\" placeholder=\"\" />", "Text input", SuggestionKind.TAG, 33),
        SuggestionTemplate("<a href>", "<a href=\"#\"></a>", "Anchor link", SuggestionKind.TAG, 9),
        SuggestionTemplate("<img>", "<img src=\"\" alt=\"\" />", "Image element", SuggestionKind.TAG, 10),
        SuggestionTemplate("<ul>", "<ul>\n    <li></li>\n</ul>", "Unordered list", SuggestionKind.TAG, 13),
        SuggestionTemplate("<li>", "<li></li>", "List item", SuggestionKind.TAG, 4),
        SuggestionTemplate("<form>", "<form onsubmit=\"return false;\">\n    \n</form>", "Form wrapper", SuggestionKind.TAG, 36),
        SuggestionTemplate("<canvas>", "<canvas id=\"canvas\"></canvas>", "Drawing canvas", SuggestionKind.TAG, 12),
        SuggestionTemplate("<style>", "<style>\n    \n</style>", "Embedded CSS", SuggestionKind.TAG, 12),
        SuggestionTemplate("<script>", "<script>\n    \n</script>", "Embedded JS", SuggestionKind.TAG, 13)
    )

    private val htmlAttributeSnippets = listOf(
        SuggestionTemplate("class=\"\"", "class=\"\"", "CSS class list", SuggestionKind.ATTRIBUTE, 7),
        SuggestionTemplate("id=\"\"", "id=\"\"", "Unique element ID", SuggestionKind.ATTRIBUTE, 4),
        SuggestionTemplate("style=\"\"", "style=\"\"", "Inline styles", SuggestionKind.ATTRIBUTE, 7),
        SuggestionTemplate("onclick=\"\"", "onclick=\"\"", "Click handler", SuggestionKind.ATTRIBUTE, 9),
        SuggestionTemplate("oninput=\"\"", "oninput=\"\"", "Input change handler", SuggestionKind.ATTRIBUTE, 9),
        SuggestionTemplate("placeholder=\"\"", "placeholder=\"\"", "Input hint text", SuggestionKind.ATTRIBUTE, 13),
        SuggestionTemplate("type=\"text\"", "type=\"text\"", "Input type", SuggestionKind.ATTRIBUTE, 11),
        SuggestionTemplate("value=\"\"", "value=\"\"", "Control value", SuggestionKind.ATTRIBUTE, 7),
        SuggestionTemplate("href=\"#\"", "href=\"#\"", "Link target URL", SuggestionKind.ATTRIBUTE, 7),
        SuggestionTemplate("src=\"\"", "src=\"\"", "Resource URL", SuggestionKind.ATTRIBUTE, 5),
        SuggestionTemplate("alt=\"\"", "alt=\"\"", "Accessible alt text", SuggestionKind.ATTRIBUTE, 5),
        SuggestionTemplate("aria-label=\"\"", "aria-label=\"\"", "Accessibility label", SuggestionKind.ATTRIBUTE, 12)
    )

    private val cssPropertySnippets = listOf(
        SuggestionTemplate("display: flex;", "display: flex;", "Flexbox container", SuggestionKind.CSS_PROPERTY),
        SuggestionTemplate("display: grid;", "display: grid;", "CSS Grid container", SuggestionKind.CSS_PROPERTY),
        SuggestionTemplate("justify-content: center;", "justify-content: center;", "Center main axis", SuggestionKind.CSS_PROPERTY),
        SuggestionTemplate("align-items: center;", "align-items: center;", "Center cross axis", SuggestionKind.CSS_PROPERTY),
        SuggestionTemplate("flex-direction: column;", "flex-direction: column;", "Vertical flex stack", SuggestionKind.CSS_PROPERTY),
        SuggestionTemplate("gap: 12px;", "gap: 12px;", "Grid/flex spacing", SuggestionKind.CSS_PROPERTY, 5),
        SuggestionTemplate("padding: 16px;", "padding: 16px;", "Inner spacing", SuggestionKind.CSS_PROPERTY, 9),
        SuggestionTemplate("margin: 0 auto;", "margin: 0 auto;", "Center block horizontally", SuggestionKind.CSS_PROPERTY),
        SuggestionTemplate("background: #1e293b;", "background: #1e293b;", "Surface fill", SuggestionKind.CSS_PROPERTY, 12),
        SuggestionTemplate("background: linear-gradient(...);", "background: linear-gradient(135deg, #38bdf8, #6366f1);", "Gradient background", SuggestionKind.CSS_PROPERTY),
        SuggestionTemplate("color: #f8fafc;", "color: #f8fafc;", "Text color", SuggestionKind.CSS_PROPERTY, 7),
        SuggestionTemplate("border-radius: 12px;", "border-radius: 12px;", "Rounded corners", SuggestionKind.CSS_PROPERTY, 15),
        SuggestionTemplate("border: 1px solid #334155;", "border: 1px solid #334155;", "Subtle border", SuggestionKind.CSS_PROPERTY),
        SuggestionTemplate("box-shadow", "box-shadow: 0 10px 25px rgba(0, 0, 0, 0.3);", "Elevation shadow", SuggestionKind.CSS_PROPERTY),
        SuggestionTemplate("backdrop-filter: blur(12px);", "backdrop-filter: blur(12px);", "Glassmorphism blur", SuggestionKind.CSS_PROPERTY),
        SuggestionTemplate("font-size: 16px;", "font-size: 16px;", "Text size", SuggestionKind.CSS_PROPERTY, 11),
        SuggestionTemplate("font-weight: 600;", "font-weight: 600;", "Semi-bold weight", SuggestionKind.CSS_PROPERTY, 13),
        SuggestionTemplate("transition: all 0.2s ease;", "transition: all 0.2s ease;", "Smooth animation", SuggestionKind.CSS_PROPERTY),
        SuggestionTemplate("cursor: pointer;", "cursor: pointer;", "Interactive pointer", SuggestionKind.CSS_PROPERTY),
        SuggestionTemplate("width: 100%;", "width: 100%;", "Full container width", SuggestionKind.CSS_PROPERTY),
        SuggestionTemplate("@media (max-width: 600px)", "@media (max-width: 600px) {\n    \n}", "Responsive breakpoint", SuggestionKind.CSS_PROPERTY, 32)
    )

    private val cssValueSnippets = listOf(
        SuggestionTemplate("flex", "flex;", "Flexbox layout", SuggestionKind.CSS_VALUE),
        SuggestionTemplate("grid", "grid;", "Grid layout", SuggestionKind.CSS_VALUE),
        SuggestionTemplate("center", "center;", "Center alignment", SuggestionKind.CSS_VALUE),
        SuggestionTemplate("space-between", "space-between;", "Space items apart", SuggestionKind.CSS_VALUE),
        SuggestionTemplate("column", "column;", "Vertical direction", SuggestionKind.CSS_VALUE),
        SuggestionTemplate("100%", "100%;", "Full size", SuggestionKind.CSS_VALUE),
        SuggestionTemplate("1rem", "1rem;", "Root em unit", SuggestionKind.CSS_VALUE),
        SuggestionTemplate("pointer", "pointer;", "Pointer cursor", SuggestionKind.CSS_VALUE),
        SuggestionTemplate("none", "none;", "Disable property", SuggestionKind.CSS_VALUE),
        SuggestionTemplate("#38bdf8", "#38bdf8;", "Sky accent hex", SuggestionKind.CSS_VALUE),
        SuggestionTemplate("border-box", "border-box;", "Box sizing value", SuggestionKind.CSS_VALUE),
        SuggestionTemplate("relative", "relative;", "Position relative", SuggestionKind.CSS_VALUE),
        SuggestionTemplate("absolute", "absolute;", "Position absolute", SuggestionKind.CSS_VALUE),
        SuggestionTemplate("hidden", "hidden;", "Overflow hidden", SuggestionKind.CSS_VALUE),
        SuggestionTemplate("transparent", "transparent;", "Clear fill", SuggestionKind.CSS_VALUE)
    )

    private val jsSnippets = listOf(
        SuggestionTemplate("document.getElementById()", "document.getElementById('')", "Select element by ID", SuggestionKind.JS_SNIPPET, 25),
        SuggestionTemplate("document.querySelector()", "document.querySelector('')", "Select via CSS selector", SuggestionKind.JS_SNIPPET, 24),
        SuggestionTemplate("document.querySelectorAll()", "document.querySelectorAll('')", "Select all matching elements", SuggestionKind.JS_SNIPPET, 27),
        SuggestionTemplate("addEventListener()", "addEventListener('click', (e) => {\n    \n});", "Attach DOM listener", SuggestionKind.JS_SNIPPET, 39),
        SuggestionTemplate("const ", "const name = ;", "Immutable binding", SuggestionKind.JS_SNIPPET, 6),
        SuggestionTemplate("let ", "let value = ;", "Mutable binding", SuggestionKind.JS_SNIPPET, 4),
        SuggestionTemplate("function ()", "function handleAction() {\n    \n}", "Function declaration", SuggestionKind.JS_SNIPPET, 9),
        SuggestionTemplate("async function ()", "async function fetchData() {\n    try {\n        \n    } catch (e) {\n        console.error(e);\n    }\n}", "Asynchronous function", SuggestionKind.JS_SNIPPET, 47),
        SuggestionTemplate("() => {}", "() => {\n    \n}", "Arrow function", SuggestionKind.JS_SNIPPET, 12),
        SuggestionTemplate("console.log()", "console.log();", "Debug log output", SuggestionKind.JS_SNIPPET, 12),
        SuggestionTemplate("textContent", "textContent = ''", "Update element text", SuggestionKind.JS_SNIPPET, 15),
        SuggestionTemplate("innerHTML", "innerHTML = ``", "Set template HTML", SuggestionKind.JS_SNIPPET, 13),
        SuggestionTemplate("classList.toggle()", "classList.toggle('')", "Toggle CSS class", SuggestionKind.JS_SNIPPET, 18),
        SuggestionTemplate("localStorage.setItem()", "localStorage.setItem('key', JSON.stringify());", "Save local state", SuggestionKind.JS_SNIPPET, 42),
        SuggestionTemplate("localStorage.getItem()", "JSON.parse(localStorage.getItem('key') || 'null')", "Load local state", SuggestionKind.JS_SNIPPET, 38),
        SuggestionTemplate("fetch()", "fetch('')\n    .then(res => res.json())\n    .then(data => {\n        \n    });", "HTTP GET request", SuggestionKind.JS_SNIPPET, 7),
        SuggestionTemplate("try / catch", "try {\n    \n} catch (error) {\n    console.error(error);\n}", "Error handling block", SuggestionKind.JS_SNIPPET, 10),
        SuggestionTemplate("if / else", "if () {\n    \n} else {\n    \n}", "Conditional branching", SuggestionKind.JS_SNIPPET, 4),
        SuggestionTemplate("setTimeout()", "setTimeout(() => {\n    \n}, 300);", "Delayed callback", SuggestionKind.JS_SNIPPET, 23),
        SuggestionTemplate("forEach()", "forEach((item) => {\n    \n});", "Iterate array items", SuggestionKind.JS_SNIPPET, 24)
    )

    private val javaSnippets = listOf(
        SuggestionTemplate("@Override", "@Override\npublic void method() {\n    \n}", "Override superclass method", SuggestionKind.JAVA_SNIPPET, 22),
        SuggestionTemplate("public class", "public class ClassName {\n    \n}", "Class declaration", SuggestionKind.JAVA_SNIPPET, 13),
        SuggestionTemplate("public void", "public void action() {\n    \n}", "Void method", SuggestionKind.JAVA_SNIPPET, 12),
        SuggestionTemplate("try / catch", "try {\n    \n} catch (Exception e) {\n    e.printStackTrace();\n}", "Exception handler", SuggestionKind.JAVA_SNIPPET, 10),
        SuggestionTemplate("Log.d()", "Log.d(TAG, \"\");", "Android debug log", SuggestionKind.JAVA_SNIPPET, 12)
    )

    private val gradleSnippets = listOf(
        SuggestionTemplate("implementation()", "implementation(\"\")", "Add library dependency", SuggestionKind.KOTLIN_SNIPPET, 16),
        SuggestionTemplate("testImplementation()", "testImplementation(\"\")", "Add unit test dependency", SuggestionKind.KOTLIN_SNIPPET, 20),
        SuggestionTemplate("android { }", "android {\n    compileSdk = 36\n}", "Android config block", SuggestionKind.KOTLIN_SNIPPET, 14),
        SuggestionTemplate("compileSdk", "compileSdk = 36", "Target compile SDK", SuggestionKind.KOTLIN_SNIPPET),
        SuggestionTemplate("minSdk", "minSdk = 24", "Minimum Android SDK", SuggestionKind.KOTLIN_SNIPPET)
    )

    private val jsonSnippets = listOf(
        SuggestionTemplate("\"key\": \"value\"", "\"key\": \"value\"", "JSON string property", SuggestionKind.ATTRIBUTE, 1)
    )

    private val selfClosingHtmlTags = setOf(
        "area", "base", "br", "col", "embed", "hr", "img", "input",
        "link", "meta", "param", "source", "track", "wbr"
    )

    fun isKotlinOrXmlFile(filePath: String): Boolean {
        val lower = filePath.lowercase()
        return lower.endsWith(".kt") || lower.endsWith(".kts") || lower.endsWith(".gradle") ||
            lower.endsWith(".xml") || lower.endsWith(".svg") || lower.endsWith(".xsd")
    }

    fun shouldAutoTriggerDropdown(code: String, cursor: Int, filePath: String): Boolean {
        if (!isKotlinOrXmlFile(filePath) || code.isEmpty()) return false
        val safeCursor = cursor.coerceIn(0, code.length)
        if (safeCursor == 0) return false
        val context = detectContext(code, safeCursor, filePath)

        // Do not auto-pop inside Kotlin line/block comments or XML comments
        if (context == CodeContext.KOTLIN || context == CodeContext.GRADLE) {
            if (isInsideKotlinComment(code, safeCursor)) return false
            val ch = code[safeCursor - 1]
            if (ch == '.' || ch == '@') return true
            if (ch == '(' && safeCursor >= 2) {
                val beforeParen = code.substring(0, safeCursor - 1).trimEnd()
                val callName = Regex("([A-Z][A-Za-z0-9_]*)$").find(beforeParen)?.groupValues?.getOrNull(1)
                if (callName != null && callName in KotlinXmlCompletionCatalog.composeParameterMap) {
                    return true
                }
            }
            val tokenRange = findTokenRange(code, safeCursor, context)
            val tokenLen = tokenRange.last - tokenRange.first + 1
            return tokenLen >= 2 && (ch.isLetterOrDigit() || ch == '_')
        }

        if (context == CodeContext.XML || context == CodeContext.XML_TAG || context == CodeContext.XML_ATTR_VALUE) {
            if (isInsideXmlComment(code, safeCursor)) return false
            val ch = code[safeCursor - 1]
            if (ch == '<' || ch == ':' || (context == CodeContext.XML_ATTR_VALUE && (ch == '"' || ch == '/' || ch == '@'))) {
                return true
            }
            val tokenRange = findTokenRange(code, safeCursor, context)
            val tokenLen = tokenRange.last - tokenRange.first + 1
            return when {
                context == CodeContext.XML -> tokenLen >= 2 && (ch.isLetterOrDigit() || ch == '/')
                context == CodeContext.XML_TAG -> tokenLen >= 1 && (ch.isLetterOrDigit() || ch == '_' || ch == ':')
                else -> tokenLen >= 1
            }
        }
        return false
    }

    fun insertSymbol(current: TextFieldValue, symbol: String): TextFieldValue {
        val text = current.text
        val safeStart = current.selection.min.coerceIn(0, text.length)
        val safeEnd = current.selection.max.coerceIn(safeStart, text.length)
        val insertion = if (symbol == "Tab") "  " else symbol
        val updatedText = buildString {
            append(text.substring(0, safeStart))
            append(insertion)
            append(text.substring(safeEnd))
        }
        val targetCursor = (safeStart + insertion.length).coerceIn(0, updatedText.length)
        return TextFieldValue(
            text = updatedText,
            selection = TextRange(targetCursor)
        )
    }

    fun detectContext(code: String, cursor: Int, filePath: String = "index.html"): CodeContext {
        val lowerPath = filePath.lowercase()
        if (lowerPath.endsWith(".css")) return CodeContext.CSS
        if (lowerPath.endsWith(".js") || lowerPath.endsWith(".mjs") || lowerPath.endsWith(".ts")) return CodeContext.JAVASCRIPT
        if (lowerPath.endsWith(".kt")) return CodeContext.KOTLIN
        if (lowerPath.endsWith(".kts") || lowerPath.endsWith(".gradle")) return CodeContext.GRADLE
        if (lowerPath.endsWith(".java")) return CodeContext.JAVA
        if (lowerPath.endsWith(".xml") || lowerPath.endsWith(".svg") || lowerPath.endsWith(".xsd")) {
            return inspectXmlCursorMeta(code, cursor).subContext
        }
        if (lowerPath.endsWith(".json")) return CodeContext.JSON

        val safeCursor = cursor.coerceIn(0, code.length)
        val before = code.substring(0, safeCursor)
        val lower = before.lowercase()

        val lastStyleOpen = lower.lastIndexOf("<style")
        val lastStyleClose = lower.lastIndexOf("</style>")
        if (lastStyleOpen > lastStyleClose) {
            val tagEnd = lower.indexOf('>', lastStyleOpen)
            if (tagEnd != -1 && tagEnd < safeCursor) return CodeContext.CSS
        }

        val lastScriptOpen = lower.lastIndexOf("<script")
        val lastScriptClose = lower.lastIndexOf("</script>")
        if (lastScriptOpen > lastScriptClose) {
            val tagEnd = lower.indexOf('>', lastScriptOpen)
            if (tagEnd != -1 && tagEnd < safeCursor) return CodeContext.JAVASCRIPT
        }

        val lastLt = before.lastIndexOf('<')
        val lastGt = before.lastIndexOf('>')
        if (lastLt > lastGt && !before.substring(lastLt).startsWith("<!--")) {
            return CodeContext.HTML_TAG
        }

        return CodeContext.HTML
    }

    fun findTokenRange(code: String, cursor: Int, context: CodeContext): IntRange {
        val safeCursor = cursor.coerceIn(0, code.length)
        var start = safeCursor
        while (start > 0) {
            val ch = code[start - 1]
            val isTokenChar = when (context) {
                CodeContext.HTML, CodeContext.XML -> ch.isLetterOrDigit() || ch == '<' || ch == '/' || ch == '-' || ch == ':' || ch == '.'
                CodeContext.HTML_TAG, CodeContext.XML_TAG -> ch.isLetterOrDigit() || ch == '-' || ch == ':' || ch == '_'
                CodeContext.XML_ATTR_VALUE -> ch.isLetterOrDigit() || ch == '_' || ch == '-' || ch == '.' || ch == '@' || ch == '+' || ch == '/' || ch == '#'
                CodeContext.CSS -> ch.isLetterOrDigit() || ch == '-' || ch == '@' || ch == ':' || ch == '#'
                CodeContext.JAVASCRIPT, CodeContext.JAVA, CodeContext.GRADLE ->
                    ch.isLetterOrDigit() || ch == '_' || ch == '$' || ch == '.' || ch == '@'
                CodeContext.KOTLIN -> {
                    if (ch == '.') break
                    ch.isLetterOrDigit() || ch == '_' || ch == '$' || ch == '@'
                }
                CodeContext.JSON -> ch.isLetterOrDigit() || ch == '"' || ch == '_'
            }
            if (!isTokenChar) break
            if ((context == CodeContext.HTML || context == CodeContext.XML) && ch == '<') {
                start--
                break
            }
            if (context == CodeContext.KOTLIN && ch == '@') {
                start--
                break
            }
            start--
        }
        return start until safeCursor
    }

    fun getSuggestions(
        code: String,
        cursor: Int,
        filePath: String = "index.html",
        projectFiles: Map<String, String> = emptyMap()
    ): Pair<CodeContext, List<CodeSuggestion>> {
        val safeCursor = cursor.coerceIn(0, code.length)
        val context = detectContext(code, safeCursor, filePath)
        val tokenRange = findTokenRange(code, safeCursor, context)
        val prefix = code.substring(tokenRange.first, tokenRange.last + 1).trimStart()

        return when (context) {
            CodeContext.KOTLIN -> context to getKotlinSuggestions(
                code = code,
                cursor = safeCursor,
                tokenRange = tokenRange,
                prefix = prefix,
                projectFiles = projectFiles
            )
            CodeContext.XML, CodeContext.XML_TAG, CodeContext.XML_ATTR_VALUE -> context to getXmlSuggestions(
                code = code,
                cursor = safeCursor,
                filePath = filePath,
                xmlMeta = inspectXmlCursorMeta(code, safeCursor),
                tokenRange = tokenRange,
                prefix = prefix,
                projectFiles = projectFiles
            )
            else -> context to getStandardSuggestions(
                code = code,
                cursor = safeCursor,
                context = context,
                tokenRange = tokenRange,
                prefix = prefix
            )
        }
    }

    private fun getKotlinSuggestions(
        code: String,
        cursor: Int,
        tokenRange: IntRange,
        prefix: String,
        projectFiles: Map<String, String>
    ): List<CodeSuggestion> {
        val lineStart = code.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)) + 1
        val lineBefore = code.substring(lineStart, cursor)
        val trimmedLine = lineBefore.trimStart()

        // 1. Import line completion
        if (trimmedLine.startsWith("import ")) {
            val importPrefix = trimmedLine.removePrefix("import").trimStart()
            val importReplaceStart = cursor - importPrefix.length
            return scoreAndBuild(
                templates = KotlinXmlCompletionCatalog.kotlinImports.map { it.toTemplate() },
                prefix = importPrefix,
                replaceStart = importReplaceStart.coerceIn(0, cursor),
                replaceEnd = cursor,
                limit = 12
            )
        }

        // 2. Dot / Member completion (e.g., Modifier.fillMaxWidth().pad, MaterialTheme.colorScheme., items.)
        val dotIndex = tokenRange.first - 1
        if (dotIndex >= 0 && code[dotIndex] == '.') {
            val receiverChain = extractKotlinReceiverChain(code, dotIndex)
            val specificMembers = when {
                receiverChain == "Modifier" || receiverChain.startsWith("Modifier.") ->
                    KotlinXmlCompletionCatalog.kotlinMemberMap["Modifier"]
                else -> KotlinXmlCompletionCatalog.kotlinMemberMap.entries
                    .firstOrNull { (key, _) ->
                        receiverChain == key || receiverChain.endsWith(".$key")
                    }?.value
            }

            val inferredMembers = if (specificMembers != null) {
                specificMembers
            } else {
                val localTypes = extractKotlinLocalTypes(code)
                val baseReceiver = receiverChain.substringAfterLast('.')
                val inferredType = localTypes[baseReceiver]
                val byType = inferredType?.let { KotlinXmlCompletionCatalog.kotlinMemberMap[it] }
                byType ?: KotlinXmlCompletionCatalog.kotlinExtensionMembers
            }

            val templates = (inferredMembers + KotlinXmlCompletionCatalog.kotlinExtensionMembers)
                .distinctBy { it.label }
                .map { it.toTemplate() }

            return scoreAndBuild(
                templates = templates,
                prefix = prefix,
                replaceStart = tokenRange.first,
                replaceEnd = cursor,
                limit = 12
            )
        }

        // 3. Annotation completion (@Composable, @Preview, ...)
        if (prefix.startsWith("@")) {
            return scoreAndBuild(
                templates = KotlinXmlCompletionCatalog.kotlinAnnotations.map { it.toTemplate() },
                prefix = prefix,
                replaceStart = tokenRange.first,
                replaceEnd = cursor,
                limit = 12
            )
        }

        // 4. Jetpack Compose named parameter completion inside Composable(...) calls
        val enclosingComposeCall = detectEnclosingComposeCall(code, cursor)
        val composeParamTemplates = if (enclosingComposeCall != null) {
            KotlinXmlCompletionCatalog.composeParameterMap[enclosingComposeCall.callName]
                .orEmpty()
                .filterNot { entry ->
                    val paramName = entry.label.substringBefore('=').trim()
                    paramName in enclosingComposeCall.existingParams
                }
        } else {
            emptyList()
        }

        // 5. Local & project-wide Kotlin symbols + Compose/stdlib snippets
        val dynamicSymbols = extractKotlinSymbols(code, projectFiles)
        val allTemplates = (composeParamTemplates + dynamicSymbols + KotlinXmlCompletionCatalog.kotlinGeneralSnippets)
            .distinctBy { it.label }
            .map { it.toTemplate() }

        return scoreAndBuild(
            templates = allTemplates,
            prefix = prefix,
            replaceStart = tokenRange.first,
            replaceEnd = cursor,
            limit = 14
        )
    }

    private fun getXmlSuggestions(
        code: String,
        cursor: Int,
        filePath: String,
        xmlMeta: XmlCursorMeta,
        tokenRange: IntRange,
        prefix: String,
        projectFiles: Map<String, String>
    ): List<CodeSuggestion> {
        val lowerPath = filePath.lowercase()
        val rootTag = detectXmlRootTag(code)

        return when (xmlMeta.subContext) {
            CodeContext.XML_ATTR_VALUE -> {
                val strings = extractXmlResourceNames(code, projectFiles, "string")
                val colors = extractXmlResourceNames(code, projectFiles, "color")
                val ids = extractXmlIds(code, projectFiles)
                val candidates = KotlinXmlCompletionCatalog.xmlAttributeValuesFor(
                    attributeName = xmlMeta.attributeName,
                    enclosingTag = xmlMeta.enclosingTag,
                    projectStrings = strings,
                    projectColors = colors,
                    projectIds = ids
                ).map { it.toTemplate() }

                scoreAndBuild(
                    templates = candidates,
                    prefix = prefix,
                    replaceStart = tokenRange.first,
                    replaceEnd = cursor,
                    limit = 12
                )
            }

            CodeContext.XML_TAG -> {
                val attrTemplates = when {
                    lowerPath.contains("manifest") || rootTag == "manifest" ->
                        KotlinXmlCompletionCatalog.xmlManifestAttributes
                    lowerPath.contains("strings") || lowerPath.contains("colors") ||
                        lowerPath.contains("themes") || lowerPath.contains("styles") || rootTag == "resources" ->
                        KotlinXmlCompletionCatalog.xmlResourceAttributes
                    rootTag == "vector" || rootTag == "path" ->
                        KotlinXmlCompletionCatalog.xmlVectorAttributes
                    else -> KotlinXmlCompletionCatalog.xmlLayoutAttributes
                }.filterNot { it.label in xmlMeta.existingAttributes }
                    .map { it.toTemplate() }

                scoreAndBuild(
                    templates = attrTemplates,
                    prefix = prefix,
                    replaceStart = tokenRange.first,
                    replaceEnd = cursor,
                    limit = 12
                )
            }

            else -> {
                val results = mutableListOf<CodeSuggestion>()
                findUnclosedTagBeforeCursor(code, cursor, preserveCase = true)?.let { tagName ->
                    val closingTag = "</$tagName>"
                    if (prefix.isEmpty() || closingTag.startsWith(prefix, ignoreCase = true) || prefix == "</") {
                        results += CodeSuggestion(
                            label = closingTag,
                            insertText = closingTag,
                            detail = "Close <$tagName>",
                            kind = SuggestionKind.TAG,
                            replaceStart = tokenRange.first,
                            replaceEnd = cursor
                        )
                    }
                }

                val tagCatalog = when {
                    lowerPath.contains("manifest") || rootTag == "manifest" ->
                        KotlinXmlCompletionCatalog.xmlManifestTags
                    lowerPath.contains("strings") || lowerPath.contains("colors") ||
                        lowerPath.contains("themes") || lowerPath.contains("styles") || rootTag == "resources" ->
                        KotlinXmlCompletionCatalog.xmlResourceTags
                    else -> KotlinXmlCompletionCatalog.xmlLayoutTags
                }.map { it.toTemplate() }

                val scored = scoreAndBuild(
                    templates = tagCatalog,
                    prefix = prefix,
                    replaceStart = tokenRange.first,
                    replaceEnd = cursor,
                    limit = 12
                )
                scored.forEach { item ->
                    if (results.none { it.label == item.label }) {
                        results += item
                    }
                }
                results.take(12)
            }
        }
    }

    private fun getStandardSuggestions(
        code: String,
        cursor: Int,
        context: CodeContext,
        tokenRange: IntRange,
        prefix: String
    ): List<CodeSuggestion> {
        val results = mutableListOf<CodeSuggestion>()

        if (context == CodeContext.HTML) {
            findUnclosedTagBeforeCursor(code, cursor, preserveCase = false)?.let { tagName ->
                val closingTag = "</$tagName>"
                if (prefix.isEmpty() || closingTag.startsWith(prefix, ignoreCase = true) || prefix == "</") {
                    results += CodeSuggestion(
                        label = closingTag,
                        insertText = closingTag,
                        detail = "Close <$tagName>",
                        kind = SuggestionKind.TAG,
                        replaceStart = tokenRange.first,
                        replaceEnd = cursor
                    )
                }
            }
        }

        val templates = when (context) {
            CodeContext.HTML -> htmlTagSnippets
            CodeContext.HTML_TAG -> htmlAttributeSnippets
            CodeContext.CSS -> {
                val lineStart = code.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)) + 1
                val lineBeforeCursor = code.substring(lineStart, cursor)
                val colonIndex = lineBeforeCursor.lastIndexOf(':')
                val semicolonIndex = lineBeforeCursor.lastIndexOf(';')
                if (colonIndex > semicolonIndex && colonIndex != -1) cssValueSnippets else cssPropertySnippets
            }
            CodeContext.JAVASCRIPT -> jsSnippets
            CodeContext.JAVA -> javaSnippets
            CodeContext.GRADLE -> gradleSnippets
            CodeContext.JSON -> jsonSnippets
            else -> emptyList()
        }

        val scored = scoreAndBuild(
            templates = templates,
            prefix = prefix,
            replaceStart = tokenRange.first,
            replaceEnd = cursor,
            limit = 10
        )
        scored.forEach { item ->
            if (results.none { it.label == item.label }) {
                results += item
            }
        }
        return results.take(10)
    }

    private fun scoreAndBuild(
        templates: List<SuggestionTemplate>,
        prefix: String,
        replaceStart: Int,
        replaceEnd: Int,
        limit: Int
    ): List<CodeSuggestion> {
        val scored = if (prefix.isBlank()) {
            templates.mapIndexed { idx, template -> idx to template }
        } else {
            val cleanPrefix = prefix.removePrefix("<")
            templates.mapNotNull { template ->
                val label = template.label
                val cleanLabel = label.removePrefix("<")
                val score = when {
                    label.equals(prefix, ignoreCase = true) -> 0
                    label.startsWith(prefix) -> 1
                    label.startsWith(prefix, ignoreCase = true) -> 2
                    cleanLabel.startsWith(cleanPrefix, ignoreCase = true) -> 3
                    template.insertText.startsWith(prefix, ignoreCase = true) -> 4
                    label.contains(cleanPrefix, ignoreCase = true) -> 5
                    template.detail.contains(cleanPrefix, ignoreCase = true) -> 6
                    else -> -1
                }
                if (score >= 0) score to template else null
            }.sortedBy { it.first }
        }

        return scored.take(limit).map { (_, template) ->
            CodeSuggestion(
                label = template.label,
                insertText = template.insertText,
                detail = template.detail,
                kind = template.kind,
                replaceStart = replaceStart,
                replaceEnd = replaceEnd,
                cursorOffsetFromStart = template.cursorOffset
            )
        }
    }

    private fun CompletionCatalogEntry.toTemplate() = SuggestionTemplate(
        label = label,
        insertText = insertText,
        detail = detail,
        kind = kind,
        cursorOffset = cursorOffset
    )

    private data class ComposeCallContext(
        val callName: String,
        val existingParams: Set<String>
    )

    private fun detectEnclosingComposeCall(code: String, cursor: Int): ComposeCallContext? {
        val safeCursor = cursor.coerceIn(0, code.length)
        var parenDepth = 0
        var braceDepth = 0
        var i = safeCursor - 1
        while (i >= 0) {
            when (code[i]) {
                ')' -> parenDepth++
                '(' -> {
                    if (parenDepth == 0 && braceDepth == 0) {
                        val headerBefore = code.substring(0, i).trimEnd()
                        val name = Regex("([A-Z][A-Za-z0-9_]*)$").find(headerBefore)?.groupValues?.getOrNull(1)
                            ?: return null
                        if (name !in KotlinXmlCompletionCatalog.composeParameterMap) return null
                        val argsSlice = code.substring(i + 1, safeCursor)
                        val existingParams = Regex("([a-z_][A-Za-z0-9_]*)\\s*=").findAll(argsSlice)
                            .map { it.groupValues[1] }
                            .toSet()
                        return ComposeCallContext(callName = name, existingParams = existingParams)
                    }
                    if (parenDepth > 0) parenDepth--
                }
                '}' -> braceDepth++
                '{' -> {
                    if (braceDepth == 0) return null
                    braceDepth--
                }
            }
            i--
        }
        return null
    }

    private fun extractKotlinReceiverChain(code: String, dotIndex: Int): String {
        var i = dotIndex - 1
        while (i >= 0 && code[i].isWhitespace()) i--
        // Skip chained calls like Modifier.fillMaxWidth(). or Modifier.clickable { }.
        val segments = mutableListOf<String>()
        while (i >= 0) {
            while (i >= 0 && (code[i] == ')' || code[i] == '}')) {
                val closeCh = code[i]
                val openCh = if (closeCh == ')') '(' else '{'
                var depth = 1
                i--
                while (i >= 0 && depth > 0) {
                    if (code[i] == closeCh) depth++ else if (code[i] == openCh) depth--
                    i--
                }
                while (i >= 0 && code[i].isWhitespace()) i--
            }
            val end = i + 1
            while (i >= 0 && (code[i].isLetterOrDigit() || code[i] == '_')) i--
            val ident = code.substring(i + 1, end)
            if (ident.isEmpty()) break
            segments.add(0, ident)
            if (i >= 0 && code[i] == '.') {
                i--
            } else {
                break
            }
        }
        return segments.joinToString(".")
    }

    private fun extractKotlinLocalTypes(code: String): Map<String, String> {
        val types = mutableMapOf<String, String>()
        Regex("\\b(?:val|var)\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*:\\s*([A-Za-z_][A-Za-z0-9_]*)")
            .findAll(code)
            .forEach { m ->
                types[m.groupValues[1]] = m.groupValues[2]
            }
        Regex("\\b(?:val|var)\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*=\\s*([A-Z][A-Za-z0-9_]*)")
            .findAll(code)
            .forEach { m ->
                types.putIfAbsent(m.groupValues[1], m.groupValues[2])
            }
        return types
    }

    private fun extractKotlinSymbols(
        code: String,
        projectFiles: Map<String, String>
    ): List<CompletionCatalogEntry> {
        val symbols = mutableListOf<CompletionCatalogEntry>()
        val seen = mutableSetOf<String>()

        fun addSymbol(label: String, insertText: String, detail: String, cursorOffset: Int = insertText.length) {
            if (seen.add(label)) {
                symbols += CompletionCatalogEntry(
                    label = label,
                    insertText = insertText,
                    detail = detail,
                    kind = SuggestionKind.KOTLIN_SYMBOL,
                    cursorOffset = cursorOffset
                )
            }
        }

        // Functions in active file
        Regex("(?m)^\\s*(?:private\\s+|internal\\s+|override\\s+|suspend\\s+)*fun\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*\\(([^)]*)\\)")
            .findAll(code)
            .forEach { match ->
                val name = match.groupValues[1]
                val params = match.groupValues[2].trim()
                val hasParams = params.isNotEmpty()
                val insert = "$name()"
                addSymbol(
                    label = "$name(${if (hasParams) "..." else ""})",
                    insertText = insert,
                    detail = if (hasParams) "fun $name($params)" else "Local function",
                    cursorOffset = if (hasParams) insert.length - 1 else insert.length
                )
            }

        // Variables / properties in active file
        Regex("\\b(?:val|var)\\s+([A-Za-z_][A-Za-z0-9_]*)")
            .findAll(code)
            .forEach { match ->
                val name = match.groupValues[1]
                addSymbol(
                    label = name,
                    insertText = name,
                    detail = "Local property"
                )
            }

        // Types across active file and other Kotlin project files
        val allSources = buildList {
            add(code)
            projectFiles.forEach { (path, content) ->
                if (path.endsWith(".kt", ignoreCase = true) && content != code) {
                    add(content)
                }
            }
        }
        allSources.forEach { source ->
            Regex("\\b(?:data\\s+class|sealed\\s+class|sealed\\s+interface|enum\\s+class|class|interface|object)\\s+([A-Z][A-Za-z0-9_]*)")
                .findAll(source)
                .forEach { match ->
                    val name = match.groupValues[1]
                    addSymbol(
                        label = name,
                        insertText = name,
                        detail = "Project type"
                    )
                }
        }

        return symbols
    }

    private fun inspectXmlCursorMeta(code: String, cursor: Int): XmlCursorMeta {
        val safeCursor = cursor.coerceIn(0, code.length)
        val before = code.substring(0, safeCursor)
        val lastLt = before.lastIndexOf('<')
        val lastGt = before.lastIndexOf('>')

        if (lastLt > lastGt && lastLt >= 0) {
            val tagFragment = before.substring(lastLt)
            if (!tagFragment.startsWith("<!--") && !tagFragment.startsWith("<?") &&
                !tagFragment.startsWith("<!") && !tagFragment.startsWith("</")
            ) {
                val tagName = Regex("^<([A-Za-z0-9._:-]+)").find(tagFragment)?.groupValues?.get(1).orEmpty()
                if (tagName.isNotEmpty() && tagFragment.length > tagName.length + 1) {
                    // Check if cursor is inside an open attribute quote: attr="...
                    var quoteChar: Char? = null
                    var lastQuoteStart = -1
                    for (idx in tagFragment.indices) {
                        val c = tagFragment[idx]
                        if (quoteChar == null && (c == '"' || c == '\'')) {
                            quoteChar = c
                            lastQuoteStart = idx
                        } else if (quoteChar != null && c == quoteChar) {
                            quoteChar = null
                        }
                    }

                    val existingAttrs = Regex("([A-Za-z0-9._:-]+)\\s*=").findAll(tagFragment)
                        .map { it.groupValues[1] }
                        .toSet()

                    if (quoteChar != null && lastQuoteStart > 0) {
                        val beforeQuote = tagFragment.substring(0, lastQuoteStart)
                        val attrMatch = Regex("([A-Za-z0-9._:-]+)\\s*=\\s*$").find(beforeQuote)
                        val attrName = attrMatch?.groupValues?.get(1).orEmpty()
                        return XmlCursorMeta(
                            subContext = CodeContext.XML_ATTR_VALUE,
                            enclosingTag = tagName,
                            attributeName = attrName,
                            existingAttributes = existingAttrs
                        )
                    }

                    return XmlCursorMeta(
                        subContext = CodeContext.XML_TAG,
                        enclosingTag = tagName,
                        attributeName = "",
                        existingAttributes = existingAttrs
                    )
                }
            }
        }

        return XmlCursorMeta(
            subContext = CodeContext.XML,
            enclosingTag = "",
            attributeName = "",
            existingAttributes = emptySet()
        )
    }

    private fun detectXmlRootTag(code: String): String {
        val match = Regex("<([A-Za-z0-9._:-]+)(?=[\\s/>])").findAll(code)
            .firstOrNull { !it.value.startsWith("<?") && !it.value.startsWith("<!") }
        return match?.groupValues?.get(1)?.lowercase().orEmpty()
    }

    private fun extractXmlResourceNames(
        activeCode: String,
        projectFiles: Map<String, String>,
        tagName: String
    ): List<String> {
        val regex = Regex("<$tagName\\b[^>]*\\bname\\s*=\\s*\"([^\"]+)\"")
        val names = linkedSetOf<String>()
        regex.findAll(activeCode).forEach { names += it.groupValues[1] }
        projectFiles.forEach { (path, content) ->
            if (path.endsWith(".xml", ignoreCase = true)) {
                regex.findAll(content).forEach { names += it.groupValues[1] }
            }
        }
        return names.toList()
    }

    private fun extractXmlIds(
        activeCode: String,
        projectFiles: Map<String, String>
    ): List<String> {
        val regex = Regex("@\\+?id/([A-Za-z0-9_]+)")
        val ids = linkedSetOf<String>()
        regex.findAll(activeCode).forEach { ids += it.groupValues[1] }
        projectFiles.forEach { (path, content) ->
            if (path.endsWith(".xml", ignoreCase = true)) {
                regex.findAll(content).forEach { ids += it.groupValues[1] }
            }
        }
        return ids.toList()
    }

    private fun isInsideKotlinComment(code: String, cursor: Int): Boolean {
        val lineStart = code.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)) + 1
        val lineBefore = code.substring(lineStart, cursor)
        if (lineBefore.contains("//") && !lineBefore.contains("://")) return true
        val before = code.substring(0, cursor)
        val lastOpen = before.lastIndexOf("/*")
        val lastClose = before.lastIndexOf("*/")
        return lastOpen > lastClose
    }

    private fun isInsideXmlComment(code: String, cursor: Int): Boolean {
        val before = code.substring(0, cursor)
        val lastOpen = before.lastIndexOf("<!--")
        val lastClose = before.lastIndexOf("-->")
        return lastOpen > lastClose
    }

    private fun findUnclosedTagBeforeCursor(
        code: String,
        cursor: Int,
        preserveCase: Boolean
    ): String? {
        val before = code.substring(0, cursor)
        val tagRegex = Regex("<(/?)([A-Za-z][A-Za-z0-9._:-]*)\\b[^>]*?(/?)>")
        val stack = ArrayDeque<String>()
        for (match in tagRegex.findAll(before)) {
            val isClosing = match.groupValues[1] == "/"
            val rawName = match.groupValues[2]
            val tagName = if (preserveCase) rawName else rawName.lowercase()
            val isSelfClosing = match.groupValues[3] == "/" || (!preserveCase && tagName in selfClosingHtmlTags)
            if (isSelfClosing) continue
            if (isClosing) {
                val idx = stack.lastIndexOf(tagName)
                if (idx != -1) {
                    while (stack.size > idx) stack.removeLast()
                }
            } else {
                stack.addLast(tagName)
            }
        }
        return stack.lastOrNull()
    }

    fun applySuggestion(current: TextFieldValue, suggestion: CodeSuggestion): TextFieldValue {
        val text = current.text
        val safeStart = suggestion.replaceStart.coerceIn(0, text.length)
        val safeEnd = suggestion.replaceEnd.coerceIn(safeStart, text.length)
        val updatedText = buildString {
            append(text.substring(0, safeStart))
            append(suggestion.insertText)
            append(text.substring(safeEnd))
        }
        val targetCursor = (safeStart + suggestion.cursorOffsetFromStart).coerceIn(0, updatedText.length)
        return TextFieldValue(
            text = updatedText,
            selection = TextRange(targetCursor)
        )
    }
}
