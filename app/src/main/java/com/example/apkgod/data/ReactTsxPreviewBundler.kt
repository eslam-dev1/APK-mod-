package com.example.apkgod.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale

/**
 * Bundles AI Studio / Vite React + TypeScript + JSX + Tailwind workspaces so they can
 * transpile and execute live inside the embedded Android WebView using an import map and
 * `@babel/standalone` without requiring a cloud Node/Vite container.
 */
object ReactTsxPreviewBundler {

    private const val MAX_INLINE_VFS_CHARS = 1_000_000
    private const val MAX_INLINE_VFS_CHARS_LOW_RAM = 600_000

    private val ENTRY_CANDIDATES = listOf(
        "src/main.tsx",
        "src/main.jsx",
        "src/main.ts",
        "src/main.js",
        "src/index.tsx",
        "src/index.jsx",
        "index.tsx",
        "index.jsx",
        "src/App.tsx",
        "src/App.jsx",
        "App.tsx",
        "App.jsx"
    )

    private val LOCAL_SCRIPT_SRC_REGEX =
        "<script\\b[^>]*\\bsrc\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))[^>]*>[\\s\\S]*?</script\\s*>"
            .toRegex(RegexOption.IGNORE_CASE)
    private val IMPORTMAP_SCRIPT_REGEX =
        "<script\\b[^>]*\\btype\\s*=\\s*(?:\"importmap\"|'importmap'|importmap)[^>]*>([\\s\\S]*?)</script\\s*>"
            .toRegex(RegexOption.IGNORE_CASE)
    private val HEAD_CLOSE_REGEX = "</head\\s*>".toRegex(RegexOption.IGNORE_CASE)
    private val BODY_OPEN_REGEX = "<body\\b[^>]*>".toRegex(RegexOption.IGNORE_CASE)
    private val VIEWPORT_META_REGEX = "<meta\\b[^>]*\\bname\\s*=\\s*[\"']?viewport[\"']?[^>]*>".toRegex(RegexOption.IGNORE_CASE)
    private val ROOT_ID_REGEX = """\bid\s*=\s*["']root["']""".toRegex(RegexOption.IGNORE_CASE)
    private val TAILWIND_TAG_REGEX = """cdn\.tailwindcss\.com|tailwindcss""".toRegex(RegexOption.IGNORE_CASE)

    fun requiresTsxTranspilation(files: Map<String, String>): Boolean {
        if (files.isEmpty()) return false
        val hasTsxOrJsx = files.keys.any { raw ->
            val lower = raw.lowercase(Locale.US)
            (lower.endsWith(".tsx") || lower.endsWith(".jsx") ||
                (lower.endsWith(".ts") && !lower.endsWith(".d.ts") && !lower.endsWith("vite.config.ts")))
        }
        if (hasTsxOrJsx) return true

        return files.entries.any { (rawPath, content) ->
            val lower = rawPath.trimStart('/').lowercase(Locale.US)
            val isHtml = lower == "index.html" || lower.endsWith("/index.html") || lower.endsWith(".html")
            isHtml && (
                content.contains(".tsx", ignoreCase = true) ||
                    content.contains(".jsx", ignoreCase = true) ||
                    content.contains(".ts\"", ignoreCase = true)
                )
        }
    }

    fun detectEntryModule(
        normalizedFiles: Map<String, String>,
        rawHtml: String,
        htmlEntryPath: String? = null
    ): String? {
        val htmlBaseDir = htmlEntryPath?.substringBeforeLast('/', missingDelimiterValue = "") ?: ""

        LOCAL_SCRIPT_SRC_REGEX.findAll(rawHtml).forEach { match ->
            val src = (match.groupValues[1].ifEmpty { match.groupValues[2] }.ifEmpty { match.groupValues[3] }).trim()
            if (src.isNotBlank() && !LivePreviewBundler.isExternalOrSpecialUrl(src)) {
                val resolved = LivePreviewBundler.resolveRelativePath(htmlBaseDir, src)
                val rootCleaned = LivePreviewBundler.normalizePath(src.removePrefix("/"))
                val candidatePath = listOfNotNull(resolved, rootCleaned)
                    .firstOrNull { !it.contains("@vite/") }
                if (candidatePath != null) {
                    val matched = normalizedFiles.keys.firstOrNull { it.equals(candidatePath, ignoreCase = true) }
                        ?: candidatePath.substringAfterLast('/').let { base ->
                            normalizedFiles.keys.filter { it.substringAfterLast('/').equals(base, ignoreCase = true) }
                                .singleOrNull()
                        }
                    if (matched != null && isScriptModulePath(matched)) {
                        return matched
                    }
                }
            }
        }

        val prefixes = if (htmlBaseDir.isNotBlank()) listOf("$htmlBaseDir/", "") else listOf("")
        for (prefix in prefixes) {
            for (candidate in ENTRY_CANDIDATES) {
                val fullCandidate = "$prefix$candidate"
                normalizedFiles.keys.firstOrNull { it.equals(fullCandidate, ignoreCase = true) }?.let { return it }
            }
        }

        return normalizedFiles.keys.firstOrNull { path ->
            val lower = path.lowercase(Locale.US)
            (lower.endsWith(".tsx") || lower.endsWith(".jsx")) && !lower.endsWith(".d.ts")
        } ?: normalizedFiles.keys.firstOrNull { path ->
            val lower = path.lowercase(Locale.US)
            lower.endsWith(".ts") && !lower.endsWith(".d.ts") && !lower.endsWith("vite.config.ts")
        }
    }

    fun bundleReactProject(
        normalizedFiles: Map<String, String>,
        rawHtml: String,
        htmlEntryPath: String? = null
    ): String {
        val entryPath = detectEntryModule(normalizedFiles, rawHtml, htmlEntryPath) ?: return rawHtml
        val htmlBaseDir = htmlEntryPath?.substringBeforeLast('/', missingDelimiterValue = "") ?: ""
        val fallbackAppPath = listOf("src/App.tsx", "src/App.jsx", "App.tsx", "App.jsx")
            .flatMap { candidate ->
                if (htmlBaseDir.isNotBlank()) listOf("$htmlBaseDir/$candidate", candidate) else listOf(candidate)
            }
            .firstNotNullOfOrNull { candidate ->
                normalizedFiles.keys.firstOrNull { it.equals(candidate, ignoreCase = true) }
            }
            ?.takeUnless { it.equals(entryPath, ignoreCase = true) }
        val packageJson = (if (htmlBaseDir.isNotBlank()) {
            normalizedFiles.entries.firstOrNull { it.key.equals("$htmlBaseDir/package.json", ignoreCase = true) }
        } else null)?.value
            ?: normalizedFiles.entries.firstOrNull {
                it.key.equals("package.json", ignoreCase = true)
            }?.value
        val existingImports = extractExistingImportMap(rawHtml)

        // Strip any pre-existing importmap scripts (they are merged below into a single <head>
        // importmap so Chromium/WebView never rejects duplicate import maps) and strip local
        // TypeScript/JSX module script tags that browsers cannot fetch/execute raw.
        var html = LivePreviewBundler.replaceWithLiteral(rawHtml, IMPORTMAP_SCRIPT_REGEX) { "" }
        html = LivePreviewBundler.replaceWithLiteral(html, LOCAL_SCRIPT_SRC_REGEX) { match ->
            val src = (match.groupValues[1].ifEmpty { match.groupValues[2] }.ifEmpty { match.groupValues[3] }).trim()
            val clean = src.substringBefore('?').substringBefore('#').lowercase(Locale.US)
            val isLocalTsModule = !LivePreviewBundler.isExternalOrSpecialUrl(src) && (
                clean.endsWith(".tsx") || clean.endsWith(".jsx") || clean.endsWith(".ts") ||
                    clean.contains("@vite/") || clean.endsWith("/main.js") || clean.endsWith("main.js")
                )
            if (isLocalTsModule) "" else match.value
        }

        if (!ROOT_ID_REGEX.containsMatchIn(html)) {
            html = injectRootMountContainer(html)
        }
        if (!VIEWPORT_META_REGEX.containsMatchIn(html) && HEAD_CLOSE_REGEX.containsMatchIn(html)) {
            html = LivePreviewBundler.insertBeforeTagLiteral(
                html = html,
                tagRegex = HEAD_CLOSE_REGEX,
                snippet = "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">",
                appendIfMissing = false
            )
        }

        val importMapJson = buildImportMapJson(packageJson, existingImports)
            .replace("</", "<\\/")
        val importMapTag = "<script type=\"importmap\">\n$importMapJson\n</script>"
        html = LivePreviewBundler.insertBeforeTagLiteral(
            html = html,
            tagRegex = HEAD_CLOSE_REGEX,
            snippet = importMapTag,
            appendIfMissing = false
        )

        val usesTailwind = TAILWIND_TAG_REGEX.containsMatchIn(html) ||
            normalizedFiles.values.any {
                it.contains("@tailwind", ignoreCase = true) ||
                    it.contains("@import \"tailwindcss", ignoreCase = true) ||
                    it.contains("className=") ||
                    it.contains("className:")
            }

        if (usesTailwind && !html.contains("cdn.tailwindcss.com", ignoreCase = true)) {
            html = LivePreviewBundler.insertBeforeTagLiteral(
                html = html,
                tagRegex = HEAD_CLOSE_REGEX,
                snippet = "<script src=\"https://cdn.tailwindcss.com\"></script>",
                appendIfMissing = false
            )
        }

        val maxVfsChars = if (DeviceMemoryProfile.isLowRamDevice) {
            MAX_INLINE_VFS_CHARS_LOW_RAM
        } else {
            MAX_INLINE_VFS_CHARS
        }
        val vfsPayload = buildVfsJsonPayload(normalizedFiles, maxVfsChars)
            ?: return buildOversizedPreviewFallbackHtml(normalizedFiles.size, entryPath)

        val runtimeLoader = buildRuntimeLoaderScript(entryPath, fallbackAppPath, htmlBaseDir)
        val runtimeBootstrap = buildString(vfsPayload.length + runtimeLoader.length + 96) {
            append("<script id=\"__apkgod_vfs_bundle\" type=\"application/json\">")
            append(vfsPayload)
            append("</script>\n")
            append(runtimeLoader)
            append('\n')
        }

        return LivePreviewBundler.insertBeforeTagLiteral(
            html = html,
            tagRegex = "</body\\s*>".toRegex(RegexOption.IGNORE_CASE),
            snippet = runtimeBootstrap,
            appendIfMissing = true
        )
    }

    private fun buildOversizedPreviewFallbackHtml(fileCount: Int, entryPath: String): String {
        val safeEntry = entryPath.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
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

    internal fun extractExistingImportMap(rawHtml: String): LinkedHashMap<String, String> {
        val merged = linkedMapOf<String, String>()
        IMPORTMAP_SCRIPT_REGEX.findAll(rawHtml).forEach { match ->
            val body = match.groupValues[1].trim()
            if (body.isNotEmpty()) {
                runCatching {
                    val root = AppJson.parseToJsonElement(body) as? JsonObject ?: return@runCatching
                    val importsObj = root["imports"] as? JsonObject ?: return@runCatching
                    importsObj.forEach { (key, valueEl) ->
                        val url = runCatching { valueEl.jsonPrimitive.content }.getOrDefault("").trim()
                        if (key.isNotBlank() && url.isNotBlank()) {
                            merged[key] = url
                        }
                    }
                }
            }
        }
        return merged
    }

    internal fun buildImportMapJson(
        packageJsonText: String?,
        existingImports: Map<String, String> = emptyMap()
    ): String {
        val deps = linkedMapOf<String, String>()
        if (!packageJsonText.isNullOrBlank()) {
            runCatching {
                val root = AppJson.parseToJsonElement(packageJsonText) as? JsonObject ?: return@runCatching
                val depsObj = root["dependencies"] as? JsonObject
                depsObj?.forEach { (name, verEl) ->
                    val rawVer = runCatching { verEl.jsonPrimitive.content }.getOrDefault("").trim()
                    val cleanVer = cleanNpmVersion(rawVer)
                    if (name.isNotBlank()) {
                        deps[name] = cleanVer
                    }
                }
            }
        }

        val inferredReactFromImportMap = existingImports["react"]?.let { url ->
            Regex("""esm\.sh/react@([^/?&#]+)""").find(url)?.groupValues?.getOrNull(1)?.let(::cleanNpmVersion)
        }.orEmpty()
        val reactVer = deps["react"]?.ifBlank { inferredReactFromImportMap }?.ifBlank { "18.3.1" }
            ?: inferredReactFromImportMap.ifBlank { "18.3.1" }
        val reactDomVer = deps["react-dom"]?.ifBlank { reactVer } ?: reactVer

        val imports = linkedMapOf<String, String>()
        existingImports.forEach { (pkg, url) ->
            if (pkg.isNotBlank() && url.isNotBlank()) {
                imports[pkg] = url
            }
        }

        if ("react" !in imports) {
            imports["react"] = "https://esm.sh/react@$reactVer"
        }
        if ("react/jsx-runtime" !in imports && "react/" !in imports) {
            imports["react/jsx-runtime"] = "https://esm.sh/react@$reactVer/jsx-runtime"
        }
        if ("react/jsx-dev-runtime" !in imports && "react/" !in imports) {
            imports["react/jsx-dev-runtime"] = "https://esm.sh/react@$reactVer/jsx-dev-runtime"
        }
        if ("react-dom" !in imports) {
            imports["react-dom"] = "https://esm.sh/react-dom@$reactDomVer"
        }
        if ("react-dom/client" !in imports && "react-dom/" !in imports) {
            imports["react-dom/client"] = "https://esm.sh/react-dom@$reactDomVer/client"
        }

        deps.forEach { (pkg, ver) ->
            if (pkg !in imports && !pkg.startsWith("@types/") && pkg != "typescript" && pkg != "vite") {
                val versionSuffix = if (ver.isNotBlank()) "@$ver" else ""
                val depsParam = if (pkg == "lucide-react" || pkg.contains("react")) "?deps=react@$reactVer" else ""
                val baseUrl = "https://esm.sh/$pkg$versionSuffix$depsParam"
                imports[pkg] = baseUrl
                if ("$pkg/" !in imports) {
                    imports["$pkg/"] = "https://esm.sh/$pkg$versionSuffix/"
                }
            }
        }

        if ("lucide-react" !in imports) {
            imports["lucide-react"] = "https://esm.sh/lucide-react@0.454.0?deps=react@$reactVer"
        }

        val entriesJson = imports.entries.joinToString(",\n    ") { (k, v) ->
            "\"${escapeJsonString(k)}\": \"${escapeJsonString(v)}\""
        }
        return "{\n  \"imports\": {\n    $entriesJson\n  }\n}"
    }

    internal fun buildVfsJsonPayload(
        normalizedFiles: Map<String, String>,
        maxPayloadChars: Int = Int.MAX_VALUE
    ): String? {
        val bundledEntries = normalizedFiles.entries.filter { (path, _) ->
            val lower = path.lowercase(Locale.US)
            !lower.endsWith(".d.ts") && (
                lower.endsWith(".ts") ||
                    lower.endsWith(".tsx") ||
                    lower.endsWith(".jsx") ||
                    lower.endsWith(".js") ||
                    lower.endsWith(".mjs") ||
                    lower.endsWith(".css") ||
                    lower.endsWith(".json")
                )
        }
        if (maxPayloadChars < Int.MAX_VALUE) {
            var estimatedRawChars = 2L
            for ((path, content) in bundledEntries) {
                estimatedRawChars += path.length + content.length + 6L
                if (estimatedRawChars > maxPayloadChars) {
                    return null
                }
            }
        }
        val initialCap = if (maxPayloadChars < Int.MAX_VALUE) {
            maxPayloadChars.coerceAtMost(256 * 1024)
        } else {
            1024
        }
        val sb = StringBuilder(initialCap)
        sb.append('{')
        var first = true
        for ((path, content) in bundledEntries) {
            if (!first) sb.append(',')
            first = false
            sb.append('"')
            if (!appendEscapedJsonString(sb, path, maxPayloadChars)) return null
            sb.append("\":\"")
            if (!appendEscapedJsonString(sb, content, maxPayloadChars)) return null
            sb.append('"')
            if (sb.length > maxPayloadChars) return null
        }
        sb.append('}')
        return sb.toString()
    }

    private fun buildRuntimeLoaderScript(
        entryPath: String,
        fallbackAppPath: String? = null,
        htmlBaseDir: String = ""
    ): String {
        val safeEntry = escapeJsonString(entryPath)
        val safeFallbackApp = escapeJsonString(fallbackAppPath.orEmpty())
        val safeBaseDir = escapeJsonString(htmlBaseDir)
        return """
            <script>
            (function() {
              var ENTRY = "$safeEntry";
              var FALLBACK_APP = "$safeFallbackApp";
              var BASE_DIR = "$safeBaseDir";
              function findRootHost() {
                return document.getElementById("root") || document.getElementById("app");
              }
              function showBootingBadge() {
                var host = findRootHost() || document.body;
                if (!host || host.childElementCount > 0) return;
                var el = document.createElement("div");
                el.id = "__apkgod_react_booting";
                el.style.cssText = "display:flex;align-items:center;justify-content:center;min-height:140px;padding:16px;color:#94a3b8;font-family:system-ui,-apple-system,sans-serif;font-size:13px;";
                el.textContent = "Starting preview runtime...";
                host.appendChild(el);
              }
              function clearBootingBadge() {
                var b = document.getElementById("__apkgod_react_booting");
                if (b && b.parentNode) b.parentNode.removeChild(b);
              }
              function hasRenderedUi(el) {
                if (!el) return false;
                for (var i = 0; i < el.children.length; i++) {
                  if (el.children[i].id !== "__apkgod_react_booting") return true;
                }
                return el.textContent && el.textContent.replace(/Starting preview runtime\.\.\./g, "").trim().length > 0;
              }
              function showOverlay(title, detail) {
                clearBootingBadge();
                console.error("[ReactPreview] " + title + ": " + detail);
                var host = findRootHost() || document.body || document.documentElement;
                if (!host) return;
                var box = document.createElement("div");
                box.style.cssText = "margin:16px;padding:16px;border-radius:12px;background:#1e1b4b;color:#e0e7ff;border:1px solid #6366f1;font-family:monospace;font-size:12px;line-height:1.5;white-space:pre-wrap;";
                box.textContent = title + "\n\n" + detail;
                host.innerHTML = "";
                host.appendChild(box);
              }
              function loadScript(src) {
                return new Promise(function(resolve, reject) {
                  var done = false;
                  var timer = setTimeout(function() {
                    if (!done) {
                      done = true;
                      reject(new Error("Timed out loading " + src));
                    }
                  }, 15000);
                  var s = document.createElement("script");
                  s.src = src;
                  s.async = true;
                  s.onload = function() {
                    if (!done) {
                      done = true;
                      clearTimeout(timer);
                      resolve();
                    }
                  };
                  s.onerror = function() {
                    if (!done) {
                      done = true;
                      clearTimeout(timer);
                      reject(new Error("Failed to load " + src));
                    }
                  };
                  document.head.appendChild(s);
                });
              }
              function ensureBabel() {
                if (window.Babel) return Promise.resolve(window.Babel);
                return loadScript("https://cdn.jsdelivr.net/npm/@babel/standalone@7.26.4/babel.min.js")
                  .catch(function() {
                    return loadScript("https://unpkg.com/@babel/standalone@7.26.4/babel.min.js");
                  })
                  .then(function() {
                    if (!window.Babel) throw new Error("Babel standalone unavailable");
                    return window.Babel;
                  });
              }
              function cleanPath(p) {
                var parts = (p || "").replace(/\\/g, "/").split("/");
                var out = [];
                for (var i = 0; i < parts.length; i++) {
                  var seg = parts[i];
                  if (!seg || seg === ".") continue;
                  if (seg === "..") { if (out.length) out.pop(); }
                  else out.push(seg);
                }
                return out.join("/");
              }
              function resolveVfs(vfs, fromPath, spec) {
                if (!spec) return null;
                var candidates = [];
                if (spec.startsWith("@/")) {
                  var trimmed = spec.slice(2);
                  if (BASE_DIR) {
                    candidates.push(cleanPath(BASE_DIR + "/src/" + trimmed));
                    candidates.push(cleanPath(BASE_DIR + "/" + trimmed));
                  }
                  candidates.push(cleanPath("src/" + trimmed));
                  candidates.push(cleanPath(trimmed));
                } else if (spec.startsWith("./") || spec.startsWith("../") || spec.startsWith("/")) {
                  var baseDir = spec.startsWith("/") ? "" : (fromPath.indexOf("/") >= 0 ? fromPath.slice(0, fromPath.lastIndexOf("/")) : "");
                  candidates.push(cleanPath((baseDir ? baseDir + "/" : "") + spec));
                  if (spec.startsWith("/") && BASE_DIR) {
                    candidates.push(cleanPath(BASE_DIR + spec));
                  }
                } else {
                  return null;
                }
                var exts = ["", ".tsx", ".ts", ".jsx", ".js", ".mjs", "/index.tsx", "/index.ts", "/index.jsx", "/index.js", ".css", ".json"];
                for (var c = 0; c < candidates.length; c++) {
                  var candidate = candidates[c];
                  if (!candidate) continue;
                  for (var i = 0; i < exts.length; i++) {
                    var k = candidate + exts[i];
                    if (Object.prototype.hasOwnProperty.call(vfs, k)) return k;
                  }
                }
                return null;
              }
              function pickExportedComponent(mod) {
                if (!mod) return null;
                if (typeof mod.default === "function") return mod.default;
                if (typeof mod.App === "function") return mod.App;
                if (typeof mod.Main === "function") return mod.Main;
                if (typeof mod.Root === "function") return mod.Root;
                var keys = Object.keys(mod);
                for (var i = 0; i < keys.length; i++) {
                  var k = keys[i];
                  if (/^[A-Z]/.test(k) && typeof mod[k] === "function") {
                    return mod[k];
                  }
                }
                return null;
              }
              function stripTailwindAtRules(css) {
                return css
                  .replace(/@tailwind\s+[^;]+;/g, "")
                  .replace(/@import\s+["']tailwindcss[^"']*["']\s*;/g, "");
              }
              async function boot() {
                try {
                  showBootingBadge();
                  var rawEl = document.getElementById("__apkgod_vfs_bundle");
                  var vfs = rawEl ? JSON.parse(rawEl.textContent || "{}") : {};
                  Object.keys(vfs).forEach(function(k) {
                    if (k.toLowerCase().endsWith(".css")) {
                      var styleEl = document.createElement("style");
                      styleEl.setAttribute("data-vfs-css", k);
                      styleEl.textContent = stripTailwindAtRules(vfs[k] || "");
                      document.head.appendChild(styleEl);
                    }
                  });
                  var Babel = await ensureBabel();
                  var compiling = new Set();
                  var blobCache = {};
                  var createdUrls = [];
                  function createTrackedBlobUrl(code) {
                    var url = URL.createObjectURL(new Blob([code], { type: "text/javascript" }));
                    createdUrls.push(url);
                    return url;
                  }
                  window.addEventListener("pagehide", function() {
                    for (var i = 0; i < createdUrls.length; i++) {
                      try { URL.revokeObjectURL(createdUrls[i]); } catch (_) {}
                    }
                    createdUrls = [];
                  }, { once: true });
                  function compileModule(path) {
                    if (blobCache[path]) return blobCache[path];
                    if (compiling.has(path)) return "";
                    compiling.add(path);
                    var lower = path.toLowerCase();
                    if (lower.endsWith(".css")) {
                      var cssUrl = createTrackedBlobUrl("export default {};");
                      blobCache[path] = cssUrl;
                      compiling.delete(path);
                      return cssUrl;
                    }
                    if (lower.endsWith(".json")) {
                      var jsonUrl = createTrackedBlobUrl("export default " + (vfs[path] || "{}") + ";");
                      blobCache[path] = jsonUrl;
                      compiling.delete(path);
                      return jsonUrl;
                    }
                    var source = vfs[path] || "";
                    var deps = [];
                    var depSeen = {};
                    var rewritePlugin = function() {
                      function rewriteNode(node) {
                        if (!node || !node.value) return;
                        var resolved = resolveVfs(vfs, path, node.value);
                        if (resolved) {
                          if (!depSeen[resolved]) {
                            depSeen[resolved] = true;
                            deps.push(resolved);
                          }
                          node.value = "__APKGOD_MOD__" + resolved + "__END__";
                        }
                      }
                      return {
                        visitor: {
                          ImportDeclaration: function(p) { rewriteNode(p.node.source); },
                          ExportNamedDeclaration: function(p) { rewriteNode(p.node.source); },
                          ExportAllDeclaration: function(p) { rewriteNode(p.node.source); },
                          CallExpression: function(p) {
                            if (p.node.callee && p.node.callee.type === "Import" && p.node.arguments && p.node.arguments[0] && p.node.arguments[0].type === "StringLiteral") {
                              rewriteNode(p.node.arguments[0]);
                            }
                          }
                        }
                      };
                    };
                    var isJsxModule = lower.endsWith(".tsx") || lower.endsWith(".jsx");
                    var out = Babel.transform(source, {
                      filename: path,
                      presets: [
                        ["react", { runtime: "automatic" }],
                        ["typescript", { allExtensions: true, isTSX: isJsxModule }]
                      ],
                      plugins: [rewritePlugin]
                    });
                    var compiledCode = out.code || "";
                    for (var d = 0; d < deps.length; d++) {
                      var depPath = deps[d];
                      var depBlob = compileModule(depPath);
                      compiledCode = compiledCode.split("__APKGOD_MOD__" + depPath + "__END__").join(depBlob || "");
                    }
                    var blobUrl = createTrackedBlobUrl(compiledCode);
                    blobCache[path] = blobUrl;
                    compiling.delete(path);
                    return blobUrl;
                  }
                  clearBootingBadge();
                  var entryBlob = compileModule(ENTRY);
                  var mod = await import(entryBlob);
                  var rootEl = findRootHost();
                  if (rootEl && !hasRenderedUi(rootEl)) {
                    var Component = pickExportedComponent(mod);
                    if (!Component && FALLBACK_APP && Object.prototype.hasOwnProperty.call(vfs, FALLBACK_APP)) {
                      var appBlob = compileModule(FALLBACK_APP);
                      var appMod = await import(appBlob);
                      Component = pickExportedComponent(appMod);
                    }
                    if (Component) {
                      var reactMod = await import("react");
                      var createEl = reactMod && (reactMod.createElement || (reactMod.default && reactMod.default.createElement));
                      var rdc = await import("react-dom/client");
                      var createRootFn = rdc && (rdc.createRoot || (rdc.default && rdc.default.createRoot));
                      if (typeof createEl === "function" && typeof createRootFn === "function") {
                        rootEl.innerHTML = "";
                        createRootFn(rootEl).render(createEl(Component));
                      } else {
                        throw new Error("React createElement/createRoot unavailable");
                      }
                    } else if (!hasRenderedUi(rootEl)) {
                      showOverlay("Live TSX Preview", "Entry module '" + ENTRY + "' executed without rendering into #root or exporting a React component.");
                    }
                  }
                } catch (err) {
                  showOverlay("Live TSX Preview Error", (err && err.stack) ? err.stack : String(err));
                }
              }
              if (document.readyState === "loading") {
                document.addEventListener("DOMContentLoaded", boot);
              } else {
                boot();
              }
            })();
            </script>
        """.trimIndent()
    }

    private fun injectRootMountContainer(html: String): String {
        val bodyMatch = BODY_OPEN_REGEX.find(html)
        return if (bodyMatch != null) {
            buildString(html.length + 32) {
                append(html, 0, bodyMatch.range.last + 1)
                append("\n<div id=\"root\"></div>")
                append(html, bodyMatch.range.last + 1, html.length)
            }
        } else {
            LivePreviewBundler.insertBeforeTagLiteral(
                html = html,
                tagRegex = "</body\\s*>".toRegex(RegexOption.IGNORE_CASE),
                snippet = "<div id=\"root\"></div>",
                appendIfMissing = true
            )
        }
    }

    private fun isScriptModulePath(path: String): Boolean {
        val lower = path.lowercase(Locale.US)
        return lower.endsWith(".tsx") ||
            lower.endsWith(".ts") ||
            lower.endsWith(".jsx") ||
            lower.endsWith(".js") ||
            lower.endsWith(".mjs")
    }

    private fun cleanNpmVersion(raw: String): String {
        val candidate = raw.trim()
            .removePrefix("workspace:")
            .removePrefix("npm:")
            .trim()
        if (candidate.isEmpty() || candidate == "*" || candidate.equals("latest", ignoreCase = true)) {
            return ""
        }
        val firstToken = candidate
            .split("||")
            .firstOrNull()
            ?.trim()
            ?.split(Regex("\\s+"))
            ?.firstOrNull()
            .orEmpty()
            .trimStart('^', '~', '>', '<', '=', 'v', 'V')
        return if (firstToken.isEmpty() || firstToken == "*" || firstToken.equals("latest", ignoreCase = true)) {
            ""
        } else {
            firstToken
        }
    }

    private fun appendEscapedJsonString(
        sb: StringBuilder,
        raw: String,
        maxLength: Int = Int.MAX_VALUE
    ): Boolean {
        for (ch in raw) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '<' -> sb.append("\\u003C")
                '>' -> sb.append("\\u003E")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u00")
                        sb.append(HEX_DIGITS[(ch.code ushr 4) and 0xF])
                        sb.append(HEX_DIGITS[ch.code and 0xF])
                    } else {
                        sb.append(ch)
                    }
                }
            }
            if (sb.length > maxLength) return false
        }
        return true
    }

    private fun escapeJsonString(raw: String): String {
        val sb = StringBuilder(raw.length + 16)
        appendEscapedJsonString(sb, raw)
        return sb.toString()
    }

    private const val HEX_DIGITS = "0123456789abcdef"
}
