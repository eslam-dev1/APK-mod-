package com.example.apkgod.data

import android.util.Base64
import java.net.URI

data class LocalPreviewResource(
    val bytes: ByteArray,
    val mimeType: String,
    val encoding: String? = "UTF-8",
    val headers: Map<String, String> = mapOf(
        "Access-Control-Allow-Origin" to "*",
        "Cache-Control" to "no-store"
    )
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LocalPreviewResource) return false
        return bytes.contentEquals(other.bytes) &&
            mimeType == other.mimeType &&
            encoding == other.encoding &&
            headers == other.headers
    }

    override fun hashCode(): Int {
        var result = bytes.contentHashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + (encoding?.hashCode() ?: 0)
        result = 31 * result + headers.hashCode()
        return result
    }
}

object LivePreviewBundler {

    const val PREVIEW_HOST = "codecraft.local"
    const val PREVIEW_BASE_URL = "https://$PREVIEW_HOST/"
    private const val MAX_INLINE_BUNDLE_CHARS = 1_100_000
    private const val MAX_INLINE_BUNDLE_CHARS_LOW_RAM = 650_000

    private val HEAD_CLOSE_REGEX = "</head\\s*>".toRegex(RegexOption.IGNORE_CASE)
    private val BODY_CLOSE_REGEX = "</body\\s*>".toRegex(RegexOption.IGNORE_CASE)
    private val VIEWPORT_META_REGEX = "<meta\\b[^>]*\\bname\\s*=\\s*[\"']?viewport[\"']?[^>]*>".toRegex(RegexOption.IGNORE_CASE)
    private val DEFER_ATTR_REGEX = "(?:^|\\s)defer(?:\\s*=|\\s|$)".toRegex(RegexOption.IGNORE_CASE)
    private val ASYNC_ATTR_REGEX = "(?:^|\\s)async(?:\\s*=|\\s|$)".toRegex(RegexOption.IGNORE_CASE)
    private val LINK_TAG_REGEX = "<link\\b([^>]*)>".toRegex(RegexOption.IGNORE_CASE)
    private val SCRIPT_TAG_REGEX = "<script\\b([^>]*)>([\\s\\S]*?)</script\\s*>".toRegex(RegexOption.IGNORE_CASE)
    private val CLOSING_SCRIPT_REGEX = "</script".toRegex(RegexOption.IGNORE_CASE)
    private val CLOSING_STYLE_REGEX = "</style".toRegex(RegexOption.IGNORE_CASE)

    /**
     * Inserts [snippet] literally immediately before the first match of [tagRegex] without
     * interpreting `$` or `\` backreferences. Falls back to [appendIfMissing] behavior.
     */
    fun insertBeforeTagLiteral(
        html: String,
        tagRegex: Regex,
        snippet: String,
        appendIfMissing: Boolean = true
    ): String {
        val match = tagRegex.find(html)
        return if (match != null) {
            buildString(html.length + snippet.length + 1) {
                append(html, 0, match.range.first)
                append(snippet)
                append('\n')
                append(html, match.range.first, html.length)
            }
        } else if (appendIfMissing) {
            "$html\n$snippet"
        } else {
            "$snippet\n$html"
        }
    }

    /**
     * Safely replaces matches using a literal result string (immune to `$` and `\`).
     */
    fun replaceWithLiteral(input: String, regex: Regex, transform: (MatchResult) -> String): String {
        val matches = regex.findAll(input).toList()
        if (matches.isEmpty()) return input
        return buildString(input.length + 64) {
            var cursor = 0
            for (m in matches) {
                append(input, cursor, m.range.first)
                append(transform(m))
                cursor = m.range.last + 1
            }
            append(input, cursor, input.length)
        }
    }

    fun bundleWebProject(
        files: Map<String, String>,
        preferredHtmlPath: String? = null
    ): String {
        if (files.isEmpty()) {
            return "<!DOCTYPE html><html><head><meta charset=\"UTF-8\"></head><body></body></html>"
        }

        val normalizedFiles = LinkedHashMap<String, String>(files.size)
        files.forEach { (rawPath, content) ->
            normalizePath(rawPath)?.let { norm ->
                normalizedFiles[norm] = content
            }
        }

        val htmlEntryPath = preferredHtmlPath
            ?.let(::normalizePath)
            ?.takeIf { findCaseInsensitiveKey(normalizedFiles, it) != null }
            ?.let { findCaseInsensitiveKey(normalizedFiles, it) }
            ?: findCaseInsensitiveKey(normalizedFiles, "index.html")
            ?: normalizedFiles.keys
                .filter { it.endsWith("/index.html", ignoreCase = true) && !it.contains("/assets/", ignoreCase = true) }
                .minByOrNull { it.length }
            ?: normalizedFiles.keys
                .filter {
                    (it.endsWith(".html", ignoreCase = true) || it.endsWith(".htm", ignoreCase = true)) &&
                        !it.contains("/assets/", ignoreCase = true)
                }
                .minByOrNull { it.length }
            ?: normalizedFiles.keys.firstOrNull { it.endsWith(".html", ignoreCase = true) || it.endsWith(".htm", ignoreCase = true) }

        val rawHtml = htmlEntryPath?.let { normalizedFiles[it] }
            ?: "<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\"></head><body><div id=\"root\"></div></body></html>"

        if (ReactTsxPreviewBundler.requiresTsxTranspilation(normalizedFiles)) {
            return ReactTsxPreviewBundler.bundleReactProject(
                normalizedFiles = normalizedFiles,
                rawHtml = rawHtml,
                htmlEntryPath = htmlEntryPath
            )
        }

        val maxBundleChars = if (DeviceMemoryProfile.isLowRamDevice) {
            MAX_INLINE_BUNDLE_CHARS_LOW_RAM
        } else {
            MAX_INLINE_BUNDLE_CHARS
        }
        if (rawHtml.length > maxBundleChars) {
            return buildOversizedWebPreviewFallbackHtml(normalizedFiles.size, htmlEntryPath)
        }

        val baseDir = htmlEntryPath?.substringBeforeLast('/', missingDelimiterValue = "") ?: ""

        var hasLocalCssRef = false
        var hasLocalJsRef = false
        var hasLocalModuleJs = false
        var inlinedAssetChars = rawHtml.length.toLong()
        var exceededInlineBudget = false
        val deferredLocalScripts = mutableListOf<String>()

        // 1. Inline referenced local stylesheets in place to preserve cascade order.
        var result = replaceWithLiteral(rawHtml, LINK_TAG_REGEX) { match ->
            val attrs = match.groupValues[1]
            val rel = extractAttr(attrs, "rel").lowercase()
            val href = extractAttr(attrs, "href")
            if (href.isBlank() || isExternalOrSpecialUrl(href)) {
                return@replaceWithLiteral match.value
            }
            val isStylesheet = rel.isEmpty() || rel.contains("stylesheet") ||
                href.substringBefore('?').substringBefore('#').endsWith(".css", ignoreCase = true)
            if (!isStylesheet) {
                return@replaceWithLiteral match.value
            }
            val resolved = resolveRelativePath(baseDir, href)
            val key = resolved?.let { findCaseInsensitiveKey(normalizedFiles, it) }
                ?: findCaseInsensitiveKey(normalizedFiles, href.substringBefore('?').substringBefore('#').trimStart('/'))
                ?: findUniqueBasenameKey(normalizedFiles, href)
            if (key != null) {
                hasLocalCssRef = true
                val rawCss = normalizedFiles[key].orEmpty()
                if (inlinedAssetChars + rawCss.length > maxBundleChars) {
                    exceededInlineBudget = true
                    return@replaceWithLiteral "<link rel=\"stylesheet\" href=\"${PREVIEW_BASE_URL}${key}\">"
                }
                inlinedAssetChars += rawCss.length
                val cssContent = escapeClosingStyle(rawCss)
                "<style data-source=\"${escapeHtmlAttr(key)}\">\n$cssContent\n</style>"
            } else {
                match.value
            }
        }

        // 1b. Ensure mobile-first viewport scaling when WebView useWideViewPort is enabled.
        if (!VIEWPORT_META_REGEX.containsMatchIn(result) && HEAD_CLOSE_REGEX.containsMatchIn(result)) {
            result = insertBeforeTagLiteral(
                html = result,
                tagRegex = HEAD_CLOSE_REGEX,
                snippet = "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">",
                appendIfMissing = false
            )
        }

        // 2. Inline referenced classic local scripts in place (or move `defer` scripts before </body>
        // so DOM elements exist before execution); leave ES modules (`type="module"`) pointing at
        // https://codecraft.local/<path> so WebView shouldInterceptRequest resolves imports.
        result = replaceWithLiteral(result, SCRIPT_TAG_REGEX) { match ->
            val attrs = match.groupValues[1]
            val src = extractAttr(attrs, "src")
            if (src.isBlank() || isExternalOrSpecialUrl(src)) {
                return@replaceWithLiteral match.value
            }
            val scriptType = extractAttr(attrs, "type").lowercase()
            val isModule = scriptType == "module"
            val resolved = resolveRelativePath(baseDir, src)
            val key = resolved?.let { findCaseInsensitiveKey(normalizedFiles, it) }
                ?: findCaseInsensitiveKey(normalizedFiles, src.substringBefore('?').substringBefore('#').trimStart('/'))
                ?: findUniqueBasenameKey(normalizedFiles, src)

            if (key != null) {
                hasLocalJsRef = true
                if (isModule) {
                    hasLocalModuleJs = true
                    "<script type=\"module\" src=\"${PREVIEW_BASE_URL}${key}\"></script>"
                } else {
                    val rawJs = normalizedFiles[key].orEmpty()
                    if (inlinedAssetChars + rawJs.length > maxBundleChars) {
                        exceededInlineBudget = true
                        return@replaceWithLiteral "<script src=\"${PREVIEW_BASE_URL}${key}\"></script>"
                    }
                    inlinedAssetChars += rawJs.length
                    val jsContent = escapeClosingScript(rawJs)
                    val inlinedScript = "<script data-source=\"${escapeHtmlAttr(key)}\">\n$jsContent\n</script>"
                    val isDeferred = DEFER_ATTR_REGEX.containsMatchIn(attrs) && !ASYNC_ATTR_REGEX.containsMatchIn(attrs)
                    if (isDeferred) {
                        deferredLocalScripts.add(inlinedScript)
                        ""
                    } else {
                        inlinedScript
                    }
                }
            } else {
                match.value
            }
        }

        if (deferredLocalScripts.isNotEmpty()) {
            result = insertBeforeTagLiteral(
                html = result,
                tagRegex = BODY_CLOSE_REGEX,
                snippet = deferredLocalScripts.joinToString("\n"),
                appendIfMissing = true
            )
        }

        // 3. Fallback: if the HTML didn't reference any local CSS/JS (e.g. a quick snippet where
        // the model forgot <link>/<script>), inject root-level CSS/JS files safely up to the budget.
        if (!hasLocalCssRef && !exceededInlineBudget) {
            val cssBudgetRemaining = (maxBundleChars - result.length).coerceAtLeast(0)
            val fallbackCss = buildBoundedAssetBlock(
                entries = normalizedFiles.entries.filter {
                    it.key.endsWith(".css", ignoreCase = true) && it.value.isNotBlank()
                },
                maxChars = cssBudgetRemaining
            ) { path, css ->
                "/* $path */\n${escapeClosingStyle(css)}"
            }
            if (fallbackCss.isNotBlank()) {
                result = insertBeforeTagLiteral(
                    html = result,
                    tagRegex = HEAD_CLOSE_REGEX,
                    snippet = "<style>\n$fallbackCss\n</style>",
                    appendIfMissing = false
                )
            }
        }

        if (!hasLocalJsRef && !hasLocalModuleJs && !exceededInlineBudget) {
            val jsBudgetRemaining = (maxBundleChars - result.length).coerceAtLeast(0)
            val fallbackJs = buildBoundedAssetBlock(
                entries = normalizedFiles.entries.filter {
                    (it.key.endsWith(".js", ignoreCase = true) || it.key.endsWith(".mjs", ignoreCase = true)) &&
                        it.value.isNotBlank()
                },
                maxChars = jsBudgetRemaining
            ) { path, js ->
                "// $path\n${escapeClosingScript(js)}"
            }
            if (fallbackJs.isNotBlank()) {
                result = insertBeforeTagLiteral(
                    html = result,
                    tagRegex = BODY_CLOSE_REGEX,
                    snippet = "<script>\n$fallbackJs\n</script>",
                    appendIfMissing = true
                )
            }
        }

        return result
    }

    private fun buildBoundedAssetBlock(
        entries: List<Map.Entry<String, String>>,
        maxChars: Int,
        formatter: (String, String) -> String
    ): String {
        if (entries.isEmpty() || maxChars <= 0) return ""
        val sb = StringBuilder(minOf(maxChars, 16_384))
        for ((path, content) in entries) {
            val separatorLen = if (sb.isNotEmpty()) 2 else 0
            if (sb.length.toLong() + separatorLen + path.length + content.length + 12L > maxChars) {
                break
            }
            if (separatorLen > 0) sb.append("\n\n")
            sb.append(formatter(path, content))
        }
        return sb.toString()
    }

    private fun buildOversizedWebPreviewFallbackHtml(fileCount: Int, entryPath: String?): String {
        val safeEntry = (entryPath ?: "index.html")
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        return """
            <!DOCTYPE html>
            <html lang="en">
            <body style="margin:0;padding:24px;background:#0f172a;color:#e2e8f0;font-family:system-ui,-apple-system,sans-serif;line-height:1.5;">
              <h3 style="margin:0 0 8px 0;color:#f8fafc;">Project Too Large for Live Preview</h3>
              <p style="margin:0 0 10px 0;color:#cbd5e1;font-size:14px;">
                This project ($fileCount files, entry: <code>$safeEntry</code>) exceeds the safe in-memory preview limit.
              </p>
              <p style="margin:0;color:#94a3b8;font-size:13px;">
                Your files are still loaded safely. Open the <b>Code</b> tab to inspect or edit files, or build the APK normally.
              </p>
            </body>
            </html>
        """.trimIndent()
    }

    /**
     * Resolves a WebView request URL targeting `https://codecraft.local/...` against [files].
     * Returns null for external URLs or unknown local paths so WebView can handle them normally.
     */
    fun resolveLocalResource(
        urlString: String,
        files: Map<String, String>
    ): LocalPreviewResource? {
        if (urlString.isBlank() || files.isEmpty()) return null
        val parsedPath = extractHostAndPath(urlString) ?: return null
        val (host, rawPath) = parsedPath
        if (!host.equals(PREVIEW_HOST, ignoreCase = true)) return null

        val cleanPath = normalizePath(rawPath.ifBlank { "index.html" }) ?: return null
        val matchedEntry = files.entries.firstOrNull { (k, _) ->
            normalizePath(k)?.equals(cleanPath, ignoreCase = true) == true
        } ?: return null

        val path = matchedEntry.key
        val content = matchedEntry.value
        val ext = path.substringAfterLast('.', missingDelimiterValue = "").lowercase()

        // If an image/binary asset was stored as a data URI string inside projectFiles, decode it.
        if (content.startsWith("data:") && content.contains(";base64,")) {
            val header = content.substringBefore(";base64,").removePrefix("data:")
            val mime = header.ifBlank { mimeTypeForExtension(ext) }
            val b64 = content.substringAfter(";base64,").trim()
            val decoded = decodeBase64Safely(b64)
            if (decoded != null) {
                return LocalPreviewResource(
                    bytes = decoded,
                    mimeType = mime,
                    encoding = null
                )
            }
        }

        val mimeType = mimeTypeForExtension(ext)
        val bodyText = if (ext == "html" || ext == "htm") {
            LivePreviewBridge.injectDiagnostics(bundleWebProject(files, preferredHtmlPath = path))
        } else {
            content
        }

        return LocalPreviewResource(
            bytes = bodyText.toByteArray(Charsets.UTF_8),
            mimeType = mimeType,
            encoding = "UTF-8"
        )
    }

    /**
     * Returns the normalized local HTML file path if [urlString] navigates to a local HTML page
     * on `codecraft.local`, or null otherwise.
     */
    fun extractLocalHtmlNavigationTarget(
        urlString: String,
        files: Map<String, String>
    ): String? {
        val (host, rawPath) = extractHostAndPath(urlString) ?: return null
        if (!host.equals(PREVIEW_HOST, ignoreCase = true)) return null
        val cleanPath = normalizePath(rawPath.ifBlank { "index.html" }) ?: return null
        if (!cleanPath.endsWith(".html", ignoreCase = true) && !cleanPath.endsWith(".htm", ignoreCase = true)) {
            return null
        }
        return files.keys.firstOrNull { normalizePath(it)?.equals(cleanPath, ignoreCase = true) == true }
    }

    fun resolveRelativePath(baseDir: String, rawRef: String): String? {
        val cleanRef = rawRef.substringBefore('?').substringBefore('#').trim()
        if (cleanRef.isEmpty()) return null
        val combined = if (cleanRef.startsWith("/")) {
            cleanRef.trimStart('/')
        } else if (baseDir.isBlank()) {
            cleanRef
        } else {
            "$baseDir/$cleanRef"
        }
        return normalizePath(combined)
    }

    fun normalizePath(raw: String): String? {
        val stripped = raw
            .replace('\\', '/')
            .substringBefore('?')
            .substringBefore('#')
            .trim()
            .trimStart('/')
        if (stripped.isEmpty()) return null
        val segments = mutableListOf<String>()
        for (part in stripped.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> {
                    if (segments.isEmpty()) return null // Prevent path traversal above root
                    segments.removeAt(segments.lastIndex)
                }
                else -> segments.add(part)
            }
        }
        return segments.takeIf { it.isNotEmpty() }?.joinToString("/")
    }

    fun isExternalOrSpecialUrl(url: String): Boolean {
        val trimmed = url.trim().lowercase()
        return trimmed.startsWith("http://") ||
            trimmed.startsWith("https://") ||
            trimmed.startsWith("//") ||
            trimmed.startsWith("data:") ||
            trimmed.startsWith("blob:") ||
            trimmed.startsWith("mailto:") ||
            trimmed.startsWith("tel:") ||
            trimmed.startsWith("javascript:") ||
            trimmed.startsWith("#")
    }

    fun mimeTypeForExtension(ext: String): String = when (ext.lowercase()) {
        "html", "htm" -> "text/html"
        "css" -> "text/css"
        "js", "mjs" -> "text/javascript"
        "json", "map" -> "application/json"
        "svg" -> "image/svg+xml"
        "xml" -> "application/xml"
        "txt", "md", "log" -> "text/plain"
        "csv" -> "text/csv"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "ico" -> "image/x-icon"
        "woff" -> "font/woff"
        "woff2" -> "font/woff2"
        "ttf" -> "font/ttf"
        else -> "text/plain"
    }

    private fun decodeBase64Safely(input: String): ByteArray? {
        return runCatching { Base64.decode(input, Base64.DEFAULT) }.getOrNull()
            ?: runCatching { java.util.Base64.getMimeDecoder().decode(input) }.getOrNull()
    }

    private fun extractHostAndPath(urlString: String): Pair<String, String>? {
        return runCatching {
            val uri = URI(urlString)
            val host = uri.host ?: return@runCatching null
            val path = uri.path.orEmpty().trimStart('/')
            host to path
        }.getOrNull()
    }

    private fun findCaseInsensitiveKey(map: Map<String, String>, target: String): String? {
        if (map.containsKey(target)) return target
        return map.keys.firstOrNull { it.equals(target, ignoreCase = true) }
    }

    private fun findUniqueBasenameKey(map: Map<String, String>, rawRef: String): String? {
        val clean = rawRef.substringBefore('?').substringBefore('#').trim().trimStart('/')
        val base = clean.substringAfterLast('/', missingDelimiterValue = clean)
        if (base.isBlank()) return null
        val matches = map.keys.filter { it.substringAfterLast('/').equals(base, ignoreCase = true) }
        return matches.singleOrNull()
    }

    private fun escapeClosingScript(js: String): String =
        replaceWithLiteral(js, CLOSING_SCRIPT_REGEX) { "<\\/script" }

    private fun escapeClosingStyle(css: String): String =
        replaceWithLiteral(css, CLOSING_STYLE_REGEX) { "<\\/style" }

    private fun escapeHtmlAttr(value: String): String =
        value
            .replace("&", "&amp;")
            .replace("\"", "&quot;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

    private fun extractAttr(attrs: String, name: String): String {
        val regex = "\\b${Regex.escape(name)}\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))"
            .toRegex(RegexOption.IGNORE_CASE)
        val m = regex.find(attrs) ?: return ""
        return (m.groupValues[1].ifEmpty { m.groupValues[2] }.ifEmpty { m.groupValues[3] }).trim()
    }
}
