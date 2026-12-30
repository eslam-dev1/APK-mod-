package com.example.apkgod.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

class CodeSyntaxHighlighter(
    private val filePath: String,
    private val isDark: Boolean = true,
    private val colors: SyntaxPalette = if (isDark) DarkSyntaxPalette else LightSyntaxPalette
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val highlighted = highlight(text.text, filePath, isDark, colors)
        return TransformedText(highlighted, OffsetMapping.Identity)
    }

    private enum class LexTokenKind {
        COMMENT,
        DOC_COMMENT,
        STRING,
        TRIPLE_STRING,
        CHAR,
        BACKTICK_IDENT
    }

    private data class LexRegion(
        val range: IntRange,
        val kind: LexTokenKind
    )

    private data class CacheKey(
        val filePath: String,
        val isDark: Boolean,
        val palette: SyntaxPalette,
        val textHash: Int,
        val textLength: Int,
        val text: String
    )

    companion object {

        @Volatile
        private var maxHighlightChars: Int = 40_000

        @Volatile
        private var maxCacheEntries: Int = 8

        private val cacheLock = Any()
        private val highlightCache = object : LinkedHashMap<CacheKey, AnnotatedString>(12, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<CacheKey, AnnotatedString>?): Boolean {
                return size > maxCacheEntries
            }
        }

        fun configureMemoryLimits(maxChars: Int, cacheEntries: Int) {
            maxHighlightChars = maxChars.coerceAtLeast(4_000)
            val safeEntries = cacheEntries.coerceIn(1, 16)
            synchronized(cacheLock) {
                maxCacheEntries = safeEntries
                while (highlightCache.size > safeEntries) {
                    val it = highlightCache.entries.iterator()
                    if (it.hasNext()) {
                        it.next()
                        it.remove()
                    } else {
                        break
                    }
                }
            }
        }

        fun clearCache() {
            synchronized(cacheLock) {
                highlightCache.clear()
            }
        }

        // Precompiled regexes to avoid recompiling dozens of patterns on every keystroke/recomposition.
        private val DOC_TAG_REGEX = Regex("@(param|return|throws|exception|see|since|author|deprecated|property|receiver|constructor)\\b")
        private val KT_ANNOTATION_REGEX = Regex("@(?:[a-z]+:)?[A-Za-z_][A-Za-z0-9_]*")
        private val KT_HEX_BIN_REGEX = Regex("\\b0(?:[xX][0-9a-fA-F_]+|[bB][01_]+)[uUlL]*\\b")
        private val KT_NUMBER_UNIT_REGEX = Regex("\\b(\\d[\\d_]*(?:\\.[\\d_]+)?)(?:\\.(dp|sp|em)\\b)?")
        private val KT_NUMBER_FALLBACK_REGEX = Regex("\\b\\d[\\d_]*(\\.[\\d_]+)?([eE][+-]?\\d+)?[fFlLuUdD]?\\b")
        private val KT_NAMED_ARG_REGEX = Regex("([a-z_][A-Za-z0-9_]*)\\s*=[^=]")
        private val IDENT_WORD_REGEX = Regex("\\b[A-Za-z_][A-Za-z0-9_]*\\b")
        private val KT_FUNC_CALL_REGEX = Regex("\\b([a-z_][A-Za-z0-9_]*)(?=\\s*(?:<[^>\\n]*>)?\\s*[\\(\\{])")
        private val KT_PUNCTUATION_REGEX = Regex("[\\{\\}\\(\\)\\[\\]]|->|::|\\?\\.|\\?:")

        private val JAVA_ANNOTATION_REGEX = Regex("@[A-Za-z_][A-Za-z0-9_]*")
        private val JAVA_HEX_BIN_REGEX = Regex("\\b0(?:[xX][0-9a-fA-F_]+|[bB][01_]+)[lL]?\\b")
        private val JAVA_NUMBER_REGEX = Regex("\\b\\d[\\d_]*(\\.[\\d_]+)?([eE][+-]?\\d+)?[fFlLdD]?\\b")
        private val JAVA_METHOD_CALL_REGEX = Regex("\\b([a-z_][A-Za-z0-9_]*)(?=\\s*\\()")
        private val JAVA_PUNCTUATION_REGEX = Regex("[\\{\\}\\(\\)\\[\\];]|->|::")

        private val XML_COMMENT_REGEX = Regex("<!--[\\s\\S]*?-->")
        private val XML_CDATA_REGEX = Regex("<!\\[CDATA\\[[\\s\\S]*?\\]\\]>")
        private val XML_ENTITY_REGEX = Regex("&(?:#x[0-9a-fA-F]+|#\\d+|[a-zA-Z][a-zA-Z0-9_-]*);")
        private val XML_PI_REGEX = Regex("^<\\?[a-zA-Z0-9._:-]+")
        private val XML_DOC_REGEX = Regex("^<![A-Za-z0-9_-]+")
        private val XML_TAG_NAME_REGEX = Regex("^(</?)([a-zA-Z0-9._:-]+)")
        private val XML_ATTR_REGEX = Regex("(?:([a-zA-Z0-9_-]+):)?([a-zA-Z0-9._-]+)\\s*=\\s*(\"[^\"]*\"|'[^']*')")
        private val XML_CLOSE_TAG_REGEX = Regex("[/?]?>$")

        private val HTML_STYLE_BLOCK_REGEX = Regex("(?is)<style[^>]*>(.*?)</style>")
        private val HTML_SCRIPT_BLOCK_REGEX = Regex("(?is)<script[^>]*>(.*?)</script>")
        private val HTML_TAG_REGEX = Regex("</?[a-zA-Z0-9:-]+")
        private val HTML_ATTR_REGEX = Regex("([a-zA-Z0-9:-]+)\\s*=\\s*(\"[^\"]*\"|'[^']*')")
        private val HTML_CLOSE_REGEX = Regex("/?>")

        private val CSS_COMMENT_REGEX = Regex("/\\*[\\s\\S]*?\\*/")
        private val CSS_STRING_REGEX = Regex("\"[^\"]*\"|'[^']*'")
        private val CSS_AT_RULE_REGEX = Regex("@[a-zA-Z-]+")
        private val CSS_PROP_REGEX = Regex("(?<=^|[;{])\\s*([a-zA-Z0-9-]+)\\s*(?=:)")
        private val CSS_HEX_COLOR_REGEX = Regex("#[0-9a-fA-F]{3,8}\\b")
        private val CSS_NUMBER_REGEX = Regex("\\b\\d+(\\.\\d+)?(px|rem|em|%|vh|vw|s|ms|deg|fr)?\\b")

        private val JS_LINE_COMMENT_REGEX = Regex("//[^\\n]*")
        private val JS_KEYWORD_REGEX = Regex(
            "\\b(const|let|var|function|return|if|else|for|while|do|switch|case|break|continue|" +
                "default|new|class|extends|this|super|import|export|from|as|try|catch|finally|" +
                "throw|typeof|instanceof|in|of|void|delete|async|await|yield)\\b"
        )
        private val JS_LITERAL_REGEX = Regex("\\b(true|false|null|undefined|NaN|Infinity)\\b")
        private val JS_BUILTIN_REGEX = Regex(
            "\\b(document|window|console|localStorage|sessionStorage|Math|JSON|" +
                "Array|Object|Promise|String|Number|Boolean|Set|Map|setTimeout|setInterval|" +
                "clearTimeout|clearInterval|addEventListener|removeEventListener|getElementById|querySelector|querySelectorAll)\\b"
        )
        private val JS_NUMBER_REGEX = Regex("\\b\\d+(\\.\\d+)?\\b")
        private val JS_METHOD_CALL_REGEX = Regex("\\.([a-zA-Z0-9_$]+)(?=\\()")

        private val JSON_NUMBER_REGEX = Regex("\\b-?\\d+(\\.\\d+)?([eE][+-]?\\d+)?\\b")
        private val JSON_LITERAL_REGEX = Regex("\\b(true|false|null)\\b")
        private val JSON_PUNCTUATION_REGEX = Regex("[\\{\\}\\[\\]\\:,]")

        private val PROPS_COMMENT_REGEX = Regex("#[^\\n]*|//[^\\n]*")
        private val PROPS_KV_REGEX = Regex("(?m)^\\s*([A-Za-z0-9._-]+)\\s*([:=])\\s*(.*)$")

        private val KOTLIN_KEYWORDS = setOf(
            "package", "import", "class", "interface", "object", "data", "sealed", "enum",
            "annotation", "fun", "val", "var", "const", "lateinit", "private", "public",
            "protected", "internal", "open", "abstract", "override", "final", "companion",
            "init", "constructor", "if", "else", "when", "for", "while", "do", "return",
            "break", "continue", "throw", "try", "catch", "finally", "in", "is", "as",
            "by", "suspend", "inline", "noinline", "crossinline", "reified", "operator",
            "infix", "tailrec", "vararg", "this", "super", "typealias", "where", "get",
            "set", "out", "expect", "actual", "inner", "value", "external", "field",
            "param", "property", "receiver", "delegate", "file", "setparam", "dynamic"
        )

        private val JAVA_KEYWORDS = setOf(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char",
            "class", "const", "continue", "default", "do", "double", "else", "enum",
            "extends", "final", "finally", "float", "for", "goto", "if", "implements",
            "import", "instanceof", "int", "interface", "long", "native", "new", "package",
            "private", "protected", "public", "return", "short", "static", "strictfp",
            "super", "switch", "synchronized", "this", "throw", "throws", "transient",
            "try", "void", "volatile", "while", "record", "sealed", "non-sealed",
            "permits", "var", "yield", "module", "requires", "exports"
        )

        private val GRADLE_BLOCKS = setOf(
            "plugins", "android", "defaultConfig", "buildTypes", "buildFeatures",
            "compileOptions", "kotlinOptions", "dependencies", "implementation",
            "testImplementation", "androidTestImplementation", "debugImplementation",
            "releaseImplementation", "ksp", "kapt", "alias", "id", "namespace",
            "compileSdk", "minSdk", "targetSdk", "signingConfigs", "packaging"
        )

        private val COMPOSE_UI_SYMBOLS = setOf(
            "Scaffold", "Column", "Row", "Box", "LazyColumn", "LazyRow", "LazyVerticalGrid",
            "Surface", "Card", "ElevatedCard", "OutlinedCard", "Text", "Button",
            "OutlinedButton", "TextButton", "FilledTonalButton", "ElevatedButton",
            "FloatingActionButton", "ExtendedFloatingActionButton", "IconButton", "Icon",
            "Image", "TextField", "OutlinedTextField", "TopAppBar", "CenterAlignedTopAppBar",
            "NavigationBar", "NavigationBarItem", "NavigationRail", "NavigationRailItem",
            "ModalBottomSheet", "AlertDialog", "Dialog", "AssistChip", "FilterChip",
            "SuggestionChip", "InputChip", "Switch", "Checkbox", "RadioButton", "Slider",
            "Spacer", "HorizontalDivider", "VerticalDivider", "CircularProgressIndicator",
            "LinearProgressIndicator", "AnimatedVisibility", "AnimatedContent", "Crossfade",
            "Modifier", "MaterialTheme", "Arrangement", "Alignment", "Icons",
            "PaddingValues", "RoundedCornerShape", "CircleShape", "BorderStroke",
            "LocalContext", "LocalHapticFeedback", "LocalClipboardManager"
        )

        private val COMPOSE_RUNTIME_FUNCTIONS = setOf(
            "remember", "rememberSaveable", "mutableStateOf", "mutableIntStateOf",
            "mutableLongStateOf", "mutableFloatStateOf", "mutableStateListOf",
            "mutableStateMapOf", "derivedStateOf", "LaunchedEffect", "DisposableEffect",
            "SideEffect", "rememberCoroutineScope", "collectAsState",
            "collectAsStateWithLifecycle", "rememberScrollState", "rememberLazyListState"
        )

        fun highlight(
            raw: String,
            filePath: String,
            isDark: Boolean = true,
            palette: SyntaxPalette = if (isDark) DarkSyntaxPalette else LightSyntaxPalette
        ): AnnotatedString {
            if (raw.isEmpty() || raw.length > maxHighlightChars) {
                return AnnotatedString(raw)
            }
            val key = CacheKey(
                filePath = filePath,
                isDark = isDark,
                palette = palette,
                textHash = raw.hashCode(),
                textLength = raw.length,
                text = raw
            )
            synchronized(cacheLock) {
                highlightCache[key]?.let { return it }
            }
            val lowerPath = filePath.lowercase()
            val built = try {
                buildAnnotatedString {
                    append(raw)
                    when {
                        lowerPath.endsWith(".html") || lowerPath.endsWith(".htm") ->
                            highlightHtml(raw, this, palette)
                        lowerPath.endsWith(".xml") || lowerPath.endsWith(".svg") || lowerPath.endsWith(".xsd") ->
                            highlightXml(raw, this, palette)
                        lowerPath.endsWith(".kt") || lowerPath.endsWith(".kts") ->
                            highlightKotlin(raw, this, palette, isGradleScript = lowerPath.endsWith(".kts"))
                        lowerPath.endsWith(".java") ->
                            highlightJava(raw, this, palette)
                        lowerPath.endsWith(".gradle") ->
                            highlightKotlin(raw, this, palette, isGradleScript = true)
                        lowerPath.endsWith(".json") ->
                            highlightJson(raw, this, palette)
                        lowerPath.endsWith(".properties") || lowerPath.endsWith(".env") || lowerPath.endsWith(".toml") ->
                            highlightProperties(raw, this, palette)
                        lowerPath.endsWith(".css") ->
                            highlightCss(raw, this, palette)
                        lowerPath.endsWith(".js") || lowerPath.endsWith(".mjs") ||
                            lowerPath.endsWith(".ts") || lowerPath.endsWith(".tsx") || lowerPath.endsWith(".jsx") ->
                            highlightJavascript(raw, this, palette)
                        else -> Unit
                    }
                }
            } catch (_: Throwable) {
                return AnnotatedString(raw)
            }
            synchronized(cacheLock) {
                highlightCache[key] = built
                var cachedChars = highlightCache.keys.sumOf { it.textLength }
                val maxCachedChars = (maxHighlightChars * 3).coerceAtMost(160_000)
                val it = highlightCache.entries.iterator()
                while (highlightCache.size > 1 && cachedChars > maxCachedChars && it.hasNext()) {
                    cachedChars -= it.next().key.textLength
                    it.remove()
                }
            }
            return built
        }

        private fun scanStringLiteralRanges(
            code: String,
            quoteChars: String,
            allowMultiline: Boolean
        ): List<IntRange> {
            val ranges = mutableListOf<IntRange>()
            val len = code.length
            var i = 0
            while (i < len) {
                val ch = code[i]
                if (ch in quoteChars) {
                    val start = i
                    i++
                    while (i < len) {
                        val c = code[i]
                        if (c == '\\' && i + 1 < len) {
                            i += 2
                            continue
                        }
                        if (!allowMultiline && c == '\n') {
                            break
                        }
                        if (c == ch) {
                            i++
                            ranges.add(start until i)
                            break
                        }
                        i++
                    }
                } else {
                    i++
                }
            }
            return ranges
        }

        private fun isCoveredBy(ranges: List<IntRange>, start: Int, end: Int): Boolean {
            if (start >= end) return true
            val last = end - 1
            for (i in ranges.indices) {
                val range = ranges[i]
                if (start in range || last in range) return true
            }
            return false
        }

        private fun scanNumericLiteralEnd(code: String, start: Int): Int {
            val len = code.length
            var i = start
            while (i < len && (code[i].isDigit() || code[i] == '_')) i++
            if (i < len && code[i] == '.' && i + 1 < len && (code[i + 1].isDigit() || code[i + 1] == '_')) {
                i++
                while (i < len && (code[i].isDigit() || code[i] == '_')) i++
            }
            if (i < len && (code[i] == 'e' || code[i] == 'E')) {
                var exp = i + 1
                if (exp < len && (code[exp] == '+' || code[exp] == '-')) exp++
                if (exp < len && code[exp].isDigit()) {
                    i = exp
                    while (i < len && code[i].isDigit()) i++
                }
            }
            if (i < len && code[i] in "fFlLuUdD") i++
            return i
        }

        private fun isFollowedByColon(code: String, startIndex: Int): Boolean {
            var i = startIndex
            val len = code.length
            while (i < len && code[i].isWhitespace()) i++
            return i < len && code[i] == ':'
        }

        /**
         * Single-pass lexical scanner for Kotlin & Java comments, strings, text blocks,
         * char literals, and backtick identifiers so URLs inside strings ("https://...")
         * or comment markers inside strings ("/* ... */") never collide.
         */
        private fun scanJvmLexRegions(
            code: String,
            allowNestedBlockComments: Boolean,
            allowBacktickIdentifiers: Boolean,
            allowTripleStrings: Boolean
        ): List<LexRegion> {
            val regions = mutableListOf<LexRegion>()
            val len = code.length
            var i = 0
            while (i < len) {
                val ch = code[i]
                val next = if (i + 1 < len) code[i + 1] else '\u0000'
                val next2 = if (i + 2 < len) code[i + 2] else '\u0000'

                when {
                    // Line comment // ...
                    ch == '/' && next == '/' -> {
                        val start = i
                        i += 2
                        while (i < len && code[i] != '\n') i++
                        regions += LexRegion(start until i, LexTokenKind.COMMENT)
                    }
                    // Block or KDoc/Javadoc comment /* ... */
                    ch == '/' && next == '*' -> {
                        val start = i
                        val isDoc = next2 == '*' && (i + 3 >= len || code[i + 3] != '/')
                        var depth = 1
                        i += 2
                        while (i < len && depth > 0) {
                            if (allowNestedBlockComments && code[i] == '/' && i + 1 < len && code[i + 1] == '*') {
                                depth++
                                i += 2
                            } else if (code[i] == '*' && i + 1 < len && code[i + 1] == '/') {
                                depth--
                                i += 2
                            } else {
                                i++
                            }
                        }
                        regions += LexRegion(
                            start until i,
                            if (isDoc) LexTokenKind.DOC_COMMENT else LexTokenKind.COMMENT
                        )
                    }
                    // Triple-quoted string / Java text block """ ... """
                    allowTripleStrings && ch == '"' && next == '"' && next2 == '"' -> {
                        val start = i
                        i += 3
                        while (i < len) {
                            if (code[i] == '"' && i + 2 < len && code[i + 1] == '"' && code[i + 2] == '"') {
                                i += 3
                                while (i < len && code[i] == '"') i++
                                break
                            }
                            i++
                        }
                        regions += LexRegion(start until i, LexTokenKind.TRIPLE_STRING)
                    }
                    // Single-line double-quoted string "..."
                    ch == '"' -> {
                        val start = i
                        i++
                        while (i < len) {
                            val c = code[i]
                            if (c == '\\') {
                                i += if (i + 1 < len) 2 else 1
                            } else if (c == '"') {
                                i++
                                break
                            } else if (c == '\n') {
                                break
                            } else {
                                i++
                            }
                        }
                        regions += LexRegion(start until i, LexTokenKind.STRING)
                    }
                    // Char literal '...'
                    ch == '\'' -> {
                        val start = i
                        i++
                        while (i < len) {
                            val c = code[i]
                            if (c == '\\') {
                                i += if (i + 1 < len) 2 else 1
                            } else if (c == '\'') {
                                i++
                                break
                            } else if (c == '\n') {
                                break
                            } else {
                                i++
                            }
                        }
                        regions += LexRegion(start until i, LexTokenKind.CHAR)
                    }
                    // Kotlin backtick identifier `...`
                    allowBacktickIdentifiers && ch == '`' -> {
                        val start = i
                        i++
                        while (i < len && code[i] != '`' && code[i] != '\n') {
                            i++
                        }
                        if (i < len && code[i] == '`') i++
                        regions += LexRegion(start until i, LexTokenKind.BACKTICK_IDENT)
                    }
                    else -> i++
                }
            }
            return regions
        }

        private fun applyDocTagsInComment(
            code: String,
            commentRange: IntRange,
            builder: AnnotatedString.Builder,
            colors: SyntaxPalette
        ) {
            val slice = code.substring(commentRange.first, commentRange.last + 1)
            DOC_TAG_REGEX
                .findAll(slice)
                .forEach { match ->
                    builder.addStyle(
                        SpanStyle(
                            color = colors.property,
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.SemiBold
                        ),
                        commentRange.first + match.range.first,
                        commentRange.first + match.range.last + 1
                    )
                }
        }

        private fun applyKotlinStringTemplates(
            code: String,
            stringRange: IntRange,
            builder: AnnotatedString.Builder,
            colors: SyntaxPalette
        ) {
            val slice = code.substring(stringRange.first, stringRange.last + 1)
            val baseOffset = stringRange.first
            var i = 0
            while (i < slice.length) {
                val ch = slice[i]
                if (ch == '\\') {
                    // Highlight escape sequence subtly
                    val escEnd = (i + 2).coerceAtMost(slice.length)
                    builder.addStyle(
                        SpanStyle(color = colors.literal, fontWeight = FontWeight.Medium),
                        baseOffset + i,
                        baseOffset + escEnd
                    )
                    i = escEnd
                    continue
                }
                if (ch == '$' && i + 1 < slice.length) {
                    val next = slice[i + 1]
                    if (next == '{') {
                        var depth = 1
                        var j = i + 2
                        while (j < slice.length && depth > 0) {
                            when (slice[j]) {
                                '{' -> depth++
                                '}' -> depth--
                            }
                            j++
                        }
                        builder.addStyle(
                            SpanStyle(color = colors.literal, fontWeight = FontWeight.SemiBold),
                            baseOffset + i,
                            baseOffset + j
                        )
                        i = j
                        continue
                    } else if (next.isLetter() || next == '_') {
                        var j = i + 2
                        while (j < slice.length && (slice[j].isLetterOrDigit() || slice[j] == '_')) {
                            j++
                        }
                        builder.addStyle(
                            SpanStyle(color = colors.literal, fontWeight = FontWeight.SemiBold),
                            baseOffset + i,
                            baseOffset + j
                        )
                        i = j
                        continue
                    }
                }
                i++
            }
        }

        private fun highlightKotlin(
            code: String,
            builder: AnnotatedString.Builder,
            colors: SyntaxPalette,
            isGradleScript: Boolean = false
        ) {
            val lexRegions = scanJvmLexRegions(
                code = code,
                allowNestedBlockComments = true,
                allowBacktickIdentifiers = true,
                allowTripleStrings = true
            )
            val protectedRanges = mutableListOf<IntRange>()

            lexRegions.forEach { region ->
                val start = region.range.first
                val end = region.range.last + 1
                protectedRanges += region.range
                when (region.kind) {
                    LexTokenKind.COMMENT -> {
                        builder.addStyle(
                            SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic),
                            start,
                            end
                        )
                    }
                    LexTokenKind.DOC_COMMENT -> {
                        builder.addStyle(
                            SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic),
                            start,
                            end
                        )
                        applyDocTagsInComment(code, region.range, builder, colors)
                    }
                    LexTokenKind.STRING, LexTokenKind.TRIPLE_STRING -> {
                        builder.addStyle(SpanStyle(color = colors.string), start, end)
                        applyKotlinStringTemplates(code, region.range, builder, colors)
                    }
                    LexTokenKind.CHAR -> {
                        builder.addStyle(SpanStyle(color = colors.string), start, end)
                    }
                    LexTokenKind.BACKTICK_IDENT -> {
                        builder.addStyle(
                            SpanStyle(color = colors.method, fontWeight = FontWeight.Medium),
                            start,
                            end
                        )
                    }
                }
            }

            // Annotations (@Composable, @file:JvmName, @get:Rule)
            KT_ANNOTATION_REGEX.findAll(code).forEach { match ->
                val start = match.range.first
                val end = match.range.last + 1
                if (!isCoveredBy(protectedRanges, start, end)) {
                    builder.addStyle(
                        SpanStyle(color = colors.literal, fontWeight = FontWeight.SemiBold),
                        start,
                        end
                    )
                    protectedRanges += match.range
                }
            }

            // Hex & binary numbers (0xFF38BDF8, 0b1010_0101)
            KT_HEX_BIN_REGEX.findAll(code).forEach { match ->
                val start = match.range.first
                val end = match.range.last + 1
                if (!isCoveredBy(protectedRanges, start, end)) {
                    builder.addStyle(
                        SpanStyle(color = colors.colorHex, fontWeight = FontWeight.Bold),
                        start,
                        end
                    )
                    protectedRanges += match.range
                }
            }

            // Numeric literals (16, 12.5f, 1_000L, 1.2e4) and Compose .dp / .sp / .em units
            KT_NUMBER_UNIT_REGEX.findAll(code).forEach { match ->
                val numGroup = match.groups[1] ?: return@forEach
                val numStart = numGroup.range.first
                val numEnd = numGroup.range.last + 1
                if (!isCoveredBy(protectedRanges, numStart, numEnd)) {
                    val actualEnd = scanNumericLiteralEnd(code, numStart)
                    builder.addStyle(SpanStyle(color = colors.number), numStart, actualEnd)
                    protectedRanges += numStart until actualEnd
                }
                val unitGroup = match.groups[2]
                if (unitGroup != null) {
                    val uStart = unitGroup.range.first
                    val uEnd = unitGroup.range.last + 1
                    if (!isCoveredBy(protectedRanges, uStart, uEnd)) {
                        builder.addStyle(
                            SpanStyle(color = colors.attribute, fontWeight = FontWeight.SemiBold),
                            uStart,
                            uEnd
                        )
                        protectedRanges += unitGroup.range
                    }
                }
            }

            // Remaining standalone numeric suffixes like 1e4f not matched above
            KT_NUMBER_FALLBACK_REGEX.findAll(code).forEach { match ->
                val start = match.range.first
                val end = match.range.last + 1
                if (!isCoveredBy(protectedRanges, start, end)) {
                    builder.addStyle(SpanStyle(color = colors.number), start, end)
                    protectedRanges += match.range
                }
            }

            // Named arguments in calls (e.g., text = msg, modifier = Modifier)
            KT_NAMED_ARG_REGEX.findAll(code).forEach { match ->
                val nameGroup = match.groups[1] ?: return@forEach
                val token = nameGroup.value
                if (token in KOTLIN_KEYWORDS || (isGradleScript && token in GRADLE_BLOCKS)) return@forEach
                val start = nameGroup.range.first
                val end = nameGroup.range.last + 1
                if (!isCoveredBy(protectedRanges, start, end)) {
                    builder.addStyle(
                        SpanStyle(color = colors.property),
                        start,
                        end
                    )
                }
            }

            // Keywords, literals, Gradle DSL blocks, Compose UI types/hooks, UPPER_SNAKE constants, and PascalCase types
            IDENT_WORD_REGEX.findAll(code).forEach { match ->
                val start = match.range.first
                val end = match.range.last + 1
                if (isCoveredBy(protectedRanges, start, end)) return@forEach

                val token = match.value
                when {
                    token in KOTLIN_KEYWORDS -> {
                        builder.addStyle(
                            SpanStyle(color = colors.keyword, fontWeight = FontWeight.Bold),
                            start,
                            end
                        )
                    }
                    token == "true" || token == "false" || token == "null" -> {
                        builder.addStyle(
                            SpanStyle(color = colors.literal, fontWeight = FontWeight.SemiBold),
                            start,
                            end
                        )
                    }
                    isGradleScript && token in GRADLE_BLOCKS -> {
                        builder.addStyle(
                            SpanStyle(color = colors.property, fontWeight = FontWeight.SemiBold),
                            start,
                            end
                        )
                    }
                    token in COMPOSE_UI_SYMBOLS -> {
                        builder.addStyle(
                            SpanStyle(color = colors.tag, fontWeight = FontWeight.SemiBold),
                            start,
                            end
                        )
                    }
                    token in COMPOSE_RUNTIME_FUNCTIONS -> {
                        builder.addStyle(
                            SpanStyle(color = colors.method, fontWeight = FontWeight.Medium),
                            start,
                            end
                        )
                    }
                    token.length >= 2 && token.all { it.isUpperCase() || it.isDigit() || it == '_' } &&
                        token.any { it.isLetter() } -> {
                        builder.addStyle(
                            SpanStyle(color = colors.literal, fontWeight = FontWeight.Medium),
                            start,
                            end
                        )
                    }
                    token.first().isUpperCase() -> {
                        builder.addStyle(
                            SpanStyle(color = colors.builtIn, fontWeight = FontWeight.Medium),
                            start,
                            end
                        )
                    }
                }
            }

            // Function declarations, calls, and trailing-lambda calls: foo( or clickable {
            KT_FUNC_CALL_REGEX.findAll(code).forEach { match ->
                val group = match.groups[1] ?: return@forEach
                val token = group.value
                if (token in KOTLIN_KEYWORDS || (isGradleScript && token in GRADLE_BLOCKS)) return@forEach
                val start = group.range.first
                val end = group.range.last + 1
                if (!isCoveredBy(protectedRanges, start, end)) {
                    builder.addStyle(SpanStyle(color = colors.method), start, end)
                }
            }

            // Structural punctuation & Kotlin operators
            KT_PUNCTUATION_REGEX.findAll(code).forEach { match ->
                val start = match.range.first
                val end = match.range.last + 1
                if (!isCoveredBy(protectedRanges, start, end)) {
                    builder.addStyle(SpanStyle(color = colors.punctuation), start, end)
                }
            }
        }

        private fun highlightJava(
            code: String,
            builder: AnnotatedString.Builder,
            colors: SyntaxPalette
        ) {
            val lexRegions = scanJvmLexRegions(
                code = code,
                allowNestedBlockComments = false,
                allowBacktickIdentifiers = false,
                allowTripleStrings = true
            )
            val protectedRanges = mutableListOf<IntRange>()

            lexRegions.forEach { region ->
                val start = region.range.first
                val end = region.range.last + 1
                protectedRanges += region.range
                when (region.kind) {
                    LexTokenKind.COMMENT -> {
                        builder.addStyle(
                            SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic),
                            start,
                            end
                        )
                    }
                    LexTokenKind.DOC_COMMENT -> {
                        builder.addStyle(
                            SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic),
                            start,
                            end
                        )
                        applyDocTagsInComment(code, region.range, builder, colors)
                    }
                    LexTokenKind.STRING, LexTokenKind.TRIPLE_STRING, LexTokenKind.CHAR -> {
                        builder.addStyle(SpanStyle(color = colors.string), start, end)
                    }
                    LexTokenKind.BACKTICK_IDENT -> Unit
                }
            }

            // Annotations (@Override, @NonNull, @SuppressWarnings)
            JAVA_ANNOTATION_REGEX.findAll(code).forEach { match ->
                val start = match.range.first
                val end = match.range.last + 1
                if (!isCoveredBy(protectedRanges, start, end)) {
                    builder.addStyle(
                        SpanStyle(color = colors.literal, fontWeight = FontWeight.SemiBold),
                        start,
                        end
                    )
                    protectedRanges += match.range
                }
            }

            // Hex & binary numbers (0xFF00FF00, 0b1010)
            JAVA_HEX_BIN_REGEX.findAll(code).forEach { match ->
                val start = match.range.first
                val end = match.range.last + 1
                if (!isCoveredBy(protectedRanges, start, end)) {
                    builder.addStyle(
                        SpanStyle(color = colors.colorHex, fontWeight = FontWeight.Bold),
                        start,
                        end
                    )
                    protectedRanges += match.range
                }
            }

            // Numeric literals (16, 12.5f, 1_000L, 1.5e-3d)
            JAVA_NUMBER_REGEX.findAll(code).forEach { match ->
                val start = match.range.first
                val end = match.range.last + 1
                if (!isCoveredBy(protectedRanges, start, end)) {
                    builder.addStyle(SpanStyle(color = colors.number), start, end)
                    protectedRanges += match.range
                }
            }

            // Keywords, literals, UPPER_SNAKE constants, and PascalCase types
            IDENT_WORD_REGEX.findAll(code).forEach { match ->
                val start = match.range.first
                val end = match.range.last + 1
                if (isCoveredBy(protectedRanges, start, end)) return@forEach

                val token = match.value
                when {
                    token in JAVA_KEYWORDS -> {
                        builder.addStyle(
                            SpanStyle(color = colors.keyword, fontWeight = FontWeight.Bold),
                            start,
                            end
                        )
                    }
                    token == "true" || token == "false" || token == "null" -> {
                        builder.addStyle(
                            SpanStyle(color = colors.literal, fontWeight = FontWeight.SemiBold),
                            start,
                            end
                        )
                    }
                    token.length >= 2 && token.all { it.isUpperCase() || it.isDigit() || it == '_' } &&
                        token.any { it.isLetter() } -> {
                        builder.addStyle(
                            SpanStyle(color = colors.literal, fontWeight = FontWeight.Medium),
                            start,
                            end
                        )
                    }
                    token.first().isUpperCase() -> {
                        builder.addStyle(
                            SpanStyle(color = colors.builtIn, fontWeight = FontWeight.Medium),
                            start,
                            end
                        )
                    }
                }
            }

            // Method declarations & calls: foo(
            JAVA_METHOD_CALL_REGEX.findAll(code).forEach { match ->
                val group = match.groups[1] ?: return@forEach
                val token = group.value
                if (token in JAVA_KEYWORDS) return@forEach
                val start = group.range.first
                val end = group.range.last + 1
                if (!isCoveredBy(protectedRanges, start, end)) {
                    builder.addStyle(SpanStyle(color = colors.method), start, end)
                }
            }

            // Structural punctuation & Java operators
            JAVA_PUNCTUATION_REGEX.findAll(code).forEach { match ->
                val start = match.range.first
                val end = match.range.last + 1
                if (!isCoveredBy(protectedRanges, start, end)) {
                    builder.addStyle(SpanStyle(color = colors.punctuation), start, end)
                }
            }
        }

        private fun highlightXml(
            code: String,
            builder: AnnotatedString.Builder,
            colors: SyntaxPalette
        ) {
            val protectedRanges = mutableListOf<IntRange>()

            // 1. XML Comments <!-- ... -->
            XML_COMMENT_REGEX.findAll(code).forEach { match ->
                val start = match.range.first
                val end = match.range.last + 1
                builder.addStyle(
                    SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic),
                    start,
                    end
                )
                protectedRanges += match.range
            }

            // 2. CDATA blocks <![CDATA[ ... ]]>
            XML_CDATA_REGEX.findAll(code).forEach { match ->
                val start = match.range.first
                val end = match.range.last + 1
                if (!isCoveredBy(protectedRanges, start, end)) {
                    builder.addStyle(SpanStyle(color = colors.string), start, end)
                    protectedRanges += match.range
                }
            }

            // 3. Scan actual XML tags (<...>, </...>, <?...?>, <!DOCTYPE ...>) so attributes
            //    are ONLY highlighted inside tags and never inside XML text body content.
            val len = code.length
            var i = 0
            while (i < len) {
                if (code[i] == '<') {
                    val existing = protectedRanges.firstOrNull { i in it }
                    if (existing != null) {
                        i = existing.last + 1
                        continue
                    }

                    val tagStart = i
                    var j = i + 1
                    var inQuote: Char? = null
                    while (j < len) {
                        val c = code[j]
                        if (inQuote != null) {
                            if (c == inQuote) inQuote = null
                        } else {
                            if (c == '"' || c == '\'') {
                                inQuote = c
                            } else if (c == '>') {
                                j++
                                break
                            }
                        }
                        j++
                    }
                    val tagEnd = j
                    val tagText = code.substring(tagStart, tagEnd)
                    highlightXmlTagSpan(tagText, tagStart, builder, colors)
                    protectedRanges += tagStart until tagEnd
                    i = tagEnd
                } else {
                    i++
                }
            }

            // 4. XML character & entity references (&amp;, &lt;, &#10;, &#x1F600;) in body text
            XML_ENTITY_REGEX.findAll(code).forEach { match ->
                val start = match.range.first
                val end = match.range.last + 1
                if (!isCoveredBy(protectedRanges, start, end)) {
                    builder.addStyle(
                        SpanStyle(color = colors.literal, fontWeight = FontWeight.SemiBold),
                        start,
                        end
                    )
                }
            }
        }

        private fun highlightXmlTagSpan(
            tagText: String,
            offset: Int,
            builder: AnnotatedString.Builder,
            colors: SyntaxPalette
        ) {
            if (tagText.isEmpty()) return

            // Processing instruction <?xml ... ?> or <!DOCTYPE ...>
            when {
                tagText.startsWith("<?") -> {
                    val piMatch = XML_PI_REGEX.find(tagText)
                    if (piMatch != null) {
                        builder.addStyle(
                            SpanStyle(color = colors.keyword, fontWeight = FontWeight.SemiBold),
                            offset,
                            offset + piMatch.range.last + 1
                        )
                    }
                }
                tagText.startsWith("<!") -> {
                    val docMatch = XML_DOC_REGEX.find(tagText)
                    if (docMatch != null) {
                        builder.addStyle(
                            SpanStyle(color = colors.keyword, fontWeight = FontWeight.SemiBold),
                            offset,
                            offset + docMatch.range.last + 1
                        )
                    }
                }
                else -> {
                    // Standard opening/closing tag: </?tagName
                    val nameMatch = XML_TAG_NAME_REGEX.find(tagText)
                    if (nameMatch != null) {
                        val bracket = nameMatch.groups[1]
                        val name = nameMatch.groups[2]
                        if (bracket != null) {
                            builder.addStyle(
                                SpanStyle(color = colors.punctuation),
                                offset + bracket.range.first,
                                offset + bracket.range.last + 1
                            )
                        }
                        if (name != null) {
                            builder.addStyle(
                                SpanStyle(color = colors.tag, fontWeight = FontWeight.SemiBold),
                                offset + name.range.first,
                                offset + name.range.last + 1
                            )
                        }
                    }
                }
            }

            // Attributes inside this tag: optional ns: + attrName = "value"
            XML_ATTR_REGEX.findAll(tagText).forEach { match ->
                val nsGroup = match.groups[1]
                val attrGroup = match.groups[2]
                val valGroup = match.groups[3]

                if (nsGroup != null) {
                    builder.addStyle(
                        SpanStyle(color = colors.property),
                        offset + nsGroup.range.first,
                        offset + nsGroup.range.last + 2 // include ':'
                    )
                }
                if (attrGroup != null) {
                    builder.addStyle(
                        SpanStyle(color = colors.attribute),
                        offset + attrGroup.range.first,
                        offset + attrGroup.range.last + 1
                    )
                }
                if (valGroup != null) {
                    builder.addStyle(
                        SpanStyle(color = colors.string),
                        offset + valGroup.range.first,
                        offset + valGroup.range.last + 1
                    )
                }
            }

            // Closing tag bracket: >, />, or ?>
            XML_CLOSE_TAG_REGEX.find(tagText)?.let { closeMatch ->
                builder.addStyle(
                    SpanStyle(color = colors.punctuation),
                    offset + closeMatch.range.first,
                    offset + closeMatch.range.last + 1
                )
            }
        }

        private fun highlightHtml(
            code: String,
            builder: AnnotatedString.Builder,
            colors: SyntaxPalette
        ) {
            val commentRanges = mutableListOf<IntRange>()
            XML_COMMENT_REGEX.findAll(code).forEach { match ->
                builder.addStyle(
                    SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic),
                    match.range.first,
                    match.range.last + 1
                )
                commentRanges.add(match.range)
            }

            fun isCovered(start: Int, end: Int): Boolean = isCoveredBy(commentRanges, start, end)

            HTML_STYLE_BLOCK_REGEX.findAll(code).forEach { match ->
                val contentGroup = match.groups[1]
                if (contentGroup != null && !isCovered(contentGroup.range.first, contentGroup.range.last + 1)) {
                    highlightCssSnippet(contentGroup.value, contentGroup.range.first, builder, colors)
                }
            }

            HTML_SCRIPT_BLOCK_REGEX.findAll(code).forEach { match ->
                val contentGroup = match.groups[1]
                if (contentGroup != null && !isCovered(contentGroup.range.first, contentGroup.range.last + 1)) {
                    highlightJavascriptSnippet(contentGroup.value, contentGroup.range.first, builder, colors)
                }
            }

            HTML_TAG_REGEX.findAll(code).forEach { match ->
                if (!isCovered(match.range.first, match.range.last + 1)) {
                    builder.addStyle(
                        SpanStyle(color = colors.tag, fontWeight = FontWeight.SemiBold),
                        match.range.first,
                        match.range.last + 1
                    )
                }
            }

            HTML_ATTR_REGEX.findAll(code).forEach { match ->
                if (!isCovered(match.range.first, match.range.last + 1)) {
                    val nameGroup = match.groups[1]
                    val valGroup = match.groups[2]
                    if (nameGroup != null) {
                        builder.addStyle(
                            SpanStyle(color = colors.attribute),
                            nameGroup.range.first,
                            nameGroup.range.last + 1
                        )
                    }
                    if (valGroup != null) {
                        builder.addStyle(
                            SpanStyle(color = colors.string),
                            valGroup.range.first,
                            valGroup.range.last + 1
                        )
                    }
                }
            }

            HTML_CLOSE_REGEX.findAll(code).forEach { match ->
                if (!isCovered(match.range.first, match.range.last + 1)) {
                    builder.addStyle(
                        SpanStyle(color = colors.punctuation),
                        match.range.first,
                        match.range.last + 1
                    )
                }
            }
        }

        private fun highlightCss(
            code: String,
            builder: AnnotatedString.Builder,
            colors: SyntaxPalette
        ) {
            highlightCssSnippet(code, 0, builder, colors)
        }

        private fun highlightCssSnippet(
            code: String,
            offset: Int,
            builder: AnnotatedString.Builder,
            colors: SyntaxPalette
        ) {
            val commentRanges = mutableListOf<IntRange>()
            CSS_COMMENT_REGEX.findAll(code).forEach { match ->
                val start = offset + match.range.first
                val end = offset + match.range.last + 1
                builder.addStyle(
                    SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic),
                    start,
                    end
                )
                commentRanges.add(start until end)
            }

            fun isCovered(start: Int, end: Int): Boolean = isCoveredBy(commentRanges, start, end)

            CSS_STRING_REGEX.findAll(code).forEach { match ->
                val start = offset + match.range.first
                val end = offset + match.range.last + 1
                if (!isCovered(start, end)) {
                    builder.addStyle(SpanStyle(color = colors.string), start, end)
                }
            }

            CSS_AT_RULE_REGEX.findAll(code).forEach { match ->
                val start = offset + match.range.first
                val end = offset + match.range.last + 1
                if (!isCovered(start, end)) {
                    builder.addStyle(
                        SpanStyle(color = colors.keyword, fontWeight = FontWeight.Bold),
                        start,
                        end
                    )
                }
            }

            CSS_PROP_REGEX.findAll(code).forEach { match ->
                val group = match.groups[1]
                if (group != null) {
                    val start = offset + group.range.first
                    val end = offset + group.range.last + 1
                    if (!isCovered(start, end)) {
                        builder.addStyle(
                            SpanStyle(color = colors.property, fontWeight = FontWeight.Medium),
                            start,
                            end
                        )
                    }
                }
            }

            CSS_HEX_COLOR_REGEX.findAll(code).forEach { match ->
                val start = offset + match.range.first
                val end = offset + match.range.last + 1
                if (!isCovered(start, end)) {
                    builder.addStyle(SpanStyle(color = colors.colorHex, fontWeight = FontWeight.Bold), start, end)
                }
            }

            CSS_NUMBER_REGEX.findAll(code).forEach { match ->
                val start = offset + match.range.first
                val end = offset + match.range.last + 1
                if (!isCovered(start, end)) {
                    builder.addStyle(SpanStyle(color = colors.number), start, end)
                }
            }
        }

        private fun highlightJavascript(
            code: String,
            builder: AnnotatedString.Builder,
            colors: SyntaxPalette
        ) {
            highlightJavascriptSnippet(code, 0, builder, colors)
        }

        private fun highlightJavascriptSnippet(
            code: String,
            offset: Int,
            builder: AnnotatedString.Builder,
            colors: SyntaxPalette
        ) {
            val commentRanges = mutableListOf<IntRange>()
            JS_LINE_COMMENT_REGEX.findAll(code).forEach { match ->
                val start = offset + match.range.first
                val end = offset + match.range.last + 1
                builder.addStyle(
                    SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic),
                    start,
                    end
                )
                commentRanges.add(start until end)
            }

            CSS_COMMENT_REGEX.findAll(code).forEach { match ->
                val start = offset + match.range.first
                val end = offset + match.range.last + 1
                builder.addStyle(
                    SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic),
                    start,
                    end
                )
                commentRanges.add(start until end)
            }

            fun isCovered(start: Int, end: Int): Boolean = isCoveredBy(commentRanges, start, end)

            scanStringLiteralRanges(code, "\"'`", allowMultiline = true).forEach { range ->
                val start = offset + range.first
                val end = offset + range.last + 1
                if (!isCovered(start, end)) {
                    builder.addStyle(SpanStyle(color = colors.string), start, end)
                }
            }

            JS_KEYWORD_REGEX.findAll(code).forEach { match ->
                val start = offset + match.range.first
                val end = offset + match.range.last + 1
                if (!isCovered(start, end)) {
                    builder.addStyle(
                        SpanStyle(color = colors.keyword, fontWeight = FontWeight.Bold),
                        start,
                        end
                    )
                }
            }

            JS_LITERAL_REGEX.findAll(code).forEach { match ->
                val start = offset + match.range.first
                val end = offset + match.range.last + 1
                if (!isCovered(start, end)) {
                    builder.addStyle(SpanStyle(color = colors.literal, fontWeight = FontWeight.SemiBold), start, end)
                }
            }

            JS_BUILTIN_REGEX.findAll(code).forEach { match ->
                val start = offset + match.range.first
                val end = offset + match.range.last + 1
                if (!isCovered(start, end)) {
                    builder.addStyle(SpanStyle(color = colors.builtIn), start, end)
                }
            }

            JS_NUMBER_REGEX.findAll(code).forEach { match ->
                val start = offset + match.range.first
                val end = offset + match.range.last + 1
                if (!isCovered(start, end)) {
                    builder.addStyle(SpanStyle(color = colors.number), start, end)
                }
            }

            JS_METHOD_CALL_REGEX.findAll(code).forEach { match ->
                val group = match.groups[1]
                if (group != null) {
                    val start = offset + group.range.first
                    val end = offset + group.range.last + 1
                    if (!isCovered(start, end)) {
                        builder.addStyle(SpanStyle(color = colors.method), start, end)
                    }
                }
            }
        }

        private fun highlightJson(
            code: String,
            builder: AnnotatedString.Builder,
            colors: SyntaxPalette
        ) {
            val protectedRanges = mutableListOf<IntRange>()

            // 1. JSON Strings ("key" or "value") via iterative scanner (no regex recursion)
            scanStringLiteralRanges(code, "\"", allowMultiline = false).forEach { range ->
                val start = range.first
                val end = range.last + 1
                val isKey = isFollowedByColon(code, end)

                if (isKey) {
                    builder.addStyle(
                        SpanStyle(color = colors.property, fontWeight = FontWeight.SemiBold),
                        start,
                        end
                    )
                } else {
                    builder.addStyle(
                        SpanStyle(color = colors.string),
                        start,
                        end
                    )
                }
                protectedRanges.add(start until end)
            }

            // 2. Numbers
            JSON_NUMBER_REGEX.findAll(code).forEach { match ->
                val start = match.range.first
                val end = match.range.last + 1
                if (!isCoveredBy(protectedRanges, start, end)) {
                    builder.addStyle(SpanStyle(color = colors.number), start, end)
                }
            }

            // 3. Literals (true, false, null)
            JSON_LITERAL_REGEX.findAll(code).forEach { match ->
                val start = match.range.first
                val end = match.range.last + 1
                if (!isCoveredBy(protectedRanges, start, end)) {
                    builder.addStyle(
                        SpanStyle(color = colors.literal, fontWeight = FontWeight.Bold),
                        start,
                        end
                    )
                }
            }

            // 4. Structural punctuation
            JSON_PUNCTUATION_REGEX.findAll(code).forEach { match ->
                val start = match.range.first
                val end = match.range.last + 1
                if (!isCoveredBy(protectedRanges, start, end)) {
                    builder.addStyle(SpanStyle(color = colors.punctuation), start, end)
                }
            }
        }

        private fun highlightProperties(
            code: String,
            builder: AnnotatedString.Builder,
            colors: SyntaxPalette
        ) {
            val protectedRanges = mutableListOf<IntRange>()

            // 1. Comments # ...
            PROPS_COMMENT_REGEX.findAll(code).forEach { match ->
                val start = match.range.first
                val end = match.range.last + 1
                builder.addStyle(
                    SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic),
                    start,
                    end
                )
                protectedRanges.add(start until end)
            }

            // 2. Key = Value lines
            PROPS_KV_REGEX.findAll(code).forEach { match ->
                val keyGroup = match.groups[1]
                val eqGroup = match.groups[2]
                val valGroup = match.groups[3]

                if (keyGroup != null && !isCoveredBy(protectedRanges, keyGroup.range.first, keyGroup.range.last + 1)) {
                    builder.addStyle(
                        SpanStyle(color = colors.property, fontWeight = FontWeight.Bold),
                        keyGroup.range.first,
                        keyGroup.range.last + 1
                    )
                }
                if (eqGroup != null && !isCoveredBy(protectedRanges, eqGroup.range.first, eqGroup.range.last + 1)) {
                    builder.addStyle(
                        SpanStyle(color = colors.punctuation),
                        eqGroup.range.first,
                        eqGroup.range.last + 1
                    )
                }
                if (valGroup != null && valGroup.value.isNotBlank() && !isCoveredBy(protectedRanges, valGroup.range.first, valGroup.range.last + 1)) {
                    builder.addStyle(
                        SpanStyle(color = colors.string),
                        valGroup.range.first,
                        valGroup.range.last + 1
                    )
                }
            }
        }
    }
}

data class SyntaxPalette(
    val keyword: Color,
    val tag: Color,
    val attribute: Color,
    val property: Color,
    val string: Color,
    val number: Color,
    val literal: Color,
    val comment: Color,
    val punctuation: Color,
    val builtIn: Color,
    val method: Color,
    val colorHex: Color
)

val DarkSyntaxPalette = SyntaxPalette(
    keyword = Color(0xFFC792EA),    // Purple Keywords
    tag = Color(0xFF38BDF8),        // Sky Blue
    attribute = Color(0xFFA78BFA),  // Violet
    property = Color(0xFF818CF8),   // Indigo
    string = Color(0xFFC3E88D),     // Green Strings
    number = Color(0xFFFBBF24),     // Amber
    literal = Color(0xFFFB923C),    // Orange
    comment = Color(0xFF7A7A7A),    // Muted Grey Comments
    punctuation = Color(0xFFB8BCC6),// Subtle Light Slate
    builtIn = Color(0xFF38BDF8),    // Sky
    method = Color(0xFF60A5FA),     // Blue
    colorHex = Color(0xFFF43F5E)    // Rose
)

val LightSyntaxPalette = SyntaxPalette(
    keyword = Color(0xFFBE185D),    // Dark Pink
    tag = Color(0xFF0284C7),        // Dark Sky Blue
    attribute = Color(0xFF7C3AED),  // Dark Violet
    property = Color(0xFF4F46E5),   // Dark Indigo
    string = Color(0xFF059669),     // Dark Emerald
    number = Color(0xFFD97706),     // Dark Amber
    literal = Color(0xFFEA580C),    // Dark Orange
    comment = Color(0xFF6B7280),    // Muted Gray
    punctuation = Color(0xFF475569),// Slate
    builtIn = Color(0xFF0369A1),    // Deep Sky
    method = Color(0xFF2563EB),     // Blue
    colorHex = Color(0xFFE11D48)    // Rose
)
