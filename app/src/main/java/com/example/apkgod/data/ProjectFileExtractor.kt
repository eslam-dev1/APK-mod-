package com.example.apkgod.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

data class ExtractedProjectPayload(
    val files: Map<String, String>,
    val summary: String?,
    val suggestions: List<String>
)

object ProjectFileExtractor {

    private val NATIVE_ANDROID_PROMPT_REGEX = Regex(
        """\b(native\s+android|android\s+app|android\s+studio|jetpack\s+compose|kotlin|composable|mainactivity|androidmanifest|build\.gradle|material\s*3\s+android|room\s+database|viewmodel)\b""",
        RegexOption.IGNORE_CASE
    )

    private val WEB_APP_PROMPT_REGEX = Regex(
        """\b(web\s*app|website|webpage|landing\s+page|html5?|css3?|javascript|react|tsx|jsx|tailwind|webview|browser\s+app|spa)\b""",
        RegexOption.IGNORE_CASE
    )

    private val FILE_FENCE_REGEX = Regex("```file:([^\\r\\n]+)\\r?\\n([\\s\\S]*?)```")

    private val LABELED_CODE_BLOCK_REGEX = Regex(
        """(?:^|\n)\s*(?:[-*•]\s*|\d+\.\s*)?(?:#{1,4}\s*|\*\*|__|`|(?:File|Path)\s*:\s*)?([A-Za-z0-9_./-]+\.(?:kt|java|xml|kts|gradle|properties|toml|html|css|js|mjs|ts|tsx|jsx|json|pro))(?:\*\*|__|`)?\s*:?\s*\r?\n```[a-zA-Z0-9_-]*\s*\r?\n([\s\S]*?)```"""
    )

    private val ANY_CODE_FENCE_REGEX = Regex("```([a-zA-Z0-9_-]*)\\s*\\r?\\n([\\s\\S]*?)```")

    private val NEW_APP_REQUEST_REGEX = Regex(
        """\b(build|create|generate|make|design|develop|scaffold|write)\s+(?:me\s+|us\s+)?(?:a|an|new|brand\s+new|another|complete|full|simple|modern|custom|native|fresh)\b""",
        RegexOption.IGNORE_CASE
    )

    private val EDIT_EXISTING_REQUEST_REGEX = Regex(
        """\b(update|modify|edit|fix|debug|refactor|rename|change|tweak|improve|adjust|replace|remove|delete|polish|add\s+(?:a|an|the|this|dark\s+mode|search|filter|button|screen|tab|feature|setting|animation|chart|export|toggle))\b""",
        RegexOption.IGNORE_CASE
    )

    fun isNewAppRequest(
        userPrompt: String,
        currentFiles: Map<String, String>
    ): Boolean {
        val clean = userPrompt.trim()
        if (clean.isEmpty()) return false
        if (currentFiles.isEmpty()) return true
        val asksForNew = NEW_APP_REQUEST_REGEX.containsMatchIn(clean)
        val explicitlyStartsFresh = Regex(
            """\b(from\s+scratch|brand\s+new|new\s+app|new\s+project|different\s+app|instead\s+of|start\s+over)\b""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(clean)
        if (explicitlyStartsFresh) return true
        val mentionsEditExisting = EDIT_EXISTING_REQUEST_REGEX.containsMatchIn(clean) &&
            Regex("""\b(this|current|existing|above|previous|the\s+app|notepad|counter)\b""", RegexOption.IGNORE_CASE)
                .containsMatchIn(clean)
        return asksForNew && !mentionsEditExisting
    }

    fun inferProjectTargetType(
        userPrompt: String,
        currentTarget: ProjectTargetType,
        currentFiles: Map<String, String>
    ): ProjectTargetType {
        val clean = userPrompt.trim()
        val mentionsNative = NATIVE_ANDROID_PROMPT_REGEX.containsMatchIn(clean)
        val mentionsWeb = WEB_APP_PROMPT_REGEX.containsMatchIn(clean)

        return when {
            mentionsNative && !mentionsWeb -> ProjectTargetType.NATIVE_ANDROID
            mentionsWeb && !mentionsNative -> ProjectTargetType.WEB_APP
            currentFiles.isNotEmpty() && ApkBuilder.isNativeAndroidProject(currentFiles) && !mentionsWeb ->
                ProjectTargetType.NATIVE_ANDROID
            else -> currentTarget
        }
    }

    fun extractProjectFiles(
        response: String,
        preferNativeAndroid: Boolean = false,
        fallbackAppName: String? = null
    ): Map<String, String>? {
        val payload = extractDetailed(response, preferNativeAndroid) ?: return null
        val normalized = normalizeExtractedFiles(payload.files, preferNativeAndroid, fallbackAppName)
        return normalized.takeIf { it.isNotEmpty() }
    }

    /**
     * Merges [extractedFiles] with [currentFiles] for incremental edits so single-file updates
     * (e.g. only `script.js`, `style.css`, or a secondary `.kt` file) do not wipe out the rest
     * of the app and break Live Preview. Full-project responses and fresh-app requests replace.
     */
    fun mergeExtractedFiles(
        currentFiles: Map<String, String>,
        extractedFiles: Map<String, String>,
        isFreshAppRequest: Boolean
    ): Map<String, String> {
        if (isFreshAppRequest || currentFiles.isEmpty() || extractedFiles.isEmpty()) {
            return extractedFiles
        }
        val currentIsNative = ApkBuilder.isNativeAndroidProject(currentFiles)
        val extractedHasWebEntry = extractedFiles.keys.any {
            it.equals("index.html", ignoreCase = true)
        }
        val extractedHasNativeEntry = extractedFiles.keys.any {
            it.endsWith("MainActivity.kt", ignoreCase = true) ||
                it.endsWith("MainActivity.java", ignoreCase = true)
        } && extractedFiles.keys.any { it.endsWith("AndroidManifest.xml", ignoreCase = true) }

        val extractedIsNative = ApkBuilder.isNativeAndroidProject(extractedFiles)
        val targetSwitched = (currentIsNative && extractedHasWebEntry && !extractedIsNative) ||
            (!currentIsNative && extractedHasNativeEntry)
        val isCompleteProject = targetSwitched ||
            (!currentIsNative && extractedHasWebEntry) ||
            (currentIsNative && extractedHasNativeEntry && extractedFiles.size >= 3)

        if (isCompleteProject) {
            return extractedFiles
        }

        val merged = LinkedHashMap<String, String>(currentFiles)
        extractedFiles.forEach { (path, content) ->
            // Skip auto-synthesized placeholder scaffolds when merging a partial edit into an existing native app,
            // while always preserving explicit user/AI edits to real manifest, strings, or Gradle files.
            val isAutoScaffold = currentIsNative &&
                extractedFiles.size <= 4 &&
                merged.keys.any { it.equals(path, ignoreCase = true) } &&
                when {
                    path.endsWith("strings.xml", ignoreCase = true) ->
                        content.lines().size <= 4 && content.contains("<string name=\"app_name\">")
                    path.endsWith("AndroidManifest.xml", ignoreCase = true) ->
                        content.contains("android:theme=\"@android:style/Theme.Material.NoActionBar\"") &&
                            !content.contains("uses-permission") &&
                            !content.contains("service") &&
                            !content.contains("provider")
                    path.equals("app/build.gradle.kts", ignoreCase = true) ->
                        content.contains("androidx.compose:compose-bom:2024.10.00") &&
                            content.contains("androidx.core:core-ktx:1.15.0") &&
                            content.contains("androidx.appcompat:appcompat:1.7.0")
                    else -> false
                }
            if (!isAutoScaffold) {
                val existingKey = merged.keys.firstOrNull { it.equals(path, ignoreCase = true) }
                if (existingKey != null && existingKey != path) {
                    merged.remove(existingKey)
                }
                merged[path] = content
            }
        }
        return merged
    }

    fun extractDetailed(
        response: String,
        preferNativeAndroid: Boolean = false
    ): ExtractedProjectPayload? {
        val clean = response.trim()
        if (clean.isBlank()) return null

        // 1. Strict JSON object (and sanitized newline JSON fallback)
        extractFromJson(clean)?.let { return it }

        // 2. ```file:path fenced blocks
        val fileFenceMatches = FILE_FENCE_REGEX.findAll(clean).toList()
        if (fileFenceMatches.isNotEmpty()) {
            val map = linkedMapOf<String, String>()
            fileFenceMatches.forEach { match ->
                val path = match.groupValues[1].trim().trimStart('/')
                val body = match.groupValues[2].trimEnd()
                if (path.isNotBlank()) {
                    map[path] = body
                }
            }
            if (map.isNotEmpty()) {
                val prose = clean.replace(FILE_FENCE_REGEX, "").trim().takeIf { it.isNotBlank() }
                return ExtractedProjectPayload(
                    files = map,
                    summary = prose,
                    suggestions = emptyList()
                )
            }
        }

        // 3. Markdown file-path headers directly above fenced code blocks
        val labeledMatches = LABELED_CODE_BLOCK_REGEX.findAll(clean).toList()
        if (labeledMatches.isNotEmpty()) {
            val map = linkedMapOf<String, String>()
            labeledMatches.forEach { match ->
                val path = match.groupValues[1].trim().trimStart('/')
                val body = match.groupValues[2].trimEnd()
                if (path.isNotBlank() && body.isNotBlank()) {
                    map[path] = body
                }
            }
            if (map.isNotEmpty()) {
                return ExtractedProjectPayload(
                    files = map,
                    summary = clean.substringBefore("```").trim().takeIf { it.isNotBlank() && it.length <= 600 },
                    suggestions = emptyList()
                )
            }
        }

        // 4. Unlabeled fenced Kotlin / Android XML / Gradle code blocks
        extractFromUnlabeledAndroidFences(clean, preferNativeAndroid)?.let { return it }

        // 5. Fallback HTML block
        val htmlBlock = extractHtmlBlock(clean)
        if (!htmlBlock.isNullOrBlank()) {
            return ExtractedProjectPayload(
                files = linkedMapOf("index.html" to htmlBlock),
                summary = null,
                suggestions = emptyList()
            )
        }

        // 6. Legacy fallback for code-like raw block with HTML clues
        if (clean.startsWith("```") || (clean.startsWith("{") && clean.endsWith("}"))) {
            val withoutCodeFences = clean.replace(Regex("```[a-zA-Z]*"), "").replace("```", "").trim()
            val hasHtmlClues = withoutCodeFences.contains("<html", ignoreCase = true) ||
                withoutCodeFences.contains("function ", ignoreCase = true) ||
                withoutCodeFences.contains("<!DOCTYPE", ignoreCase = true)
            if (hasHtmlClues) {
                return ExtractedProjectPayload(
                    files = linkedMapOf("index.html" to withoutCodeFences),
                    summary = null,
                    suggestions = emptyList()
                )
            }
        }

        return null
    }

    private fun extractFromJson(clean: String): ExtractedProjectPayload? {
        val jsonCandidate = extractJsonObject(clean)
        if (jsonCandidate.isBlank()) return null

        val attempts = listOf(jsonCandidate, sanitizeUnescapedJsonControlChars(jsonCandidate))
        for (candidate in attempts) {
            val parsed = runCatching {
                val root = AppJson.parseToJsonElement(candidate) as? JsonObject ?: return@runCatching null
                val filesArray = root["files"] as? JsonArray ?: return@runCatching null
                val map = linkedMapOf<String, String>()
                filesArray.forEach { el ->
                    val item = el as? JsonObject ?: return@forEach
                    val path = item.optCleanString("path").trim().trimStart('/')
                    if (path.isNotEmpty() && item.containsKey("content")) {
                        map[path] = item.optCleanString("content")
                    }
                }
                if (map.isEmpty()) return@runCatching null
                val explicitSummary = root["summary"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotBlank() }
                val suggestionsList = mutableListOf<String>()
                (root["suggestions"] as? JsonArray)?.forEach { item ->
                    val s = runCatching { item.jsonPrimitive.content.trim() }.getOrDefault("")
                    if (s.isNotEmpty()) suggestionsList.add(s)
                }
                ExtractedProjectPayload(
                    files = map,
                    summary = explicitSummary,
                    suggestions = suggestionsList
                )
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    private fun extractFromUnlabeledAndroidFences(
        clean: String,
        preferNativeAndroid: Boolean
    ): ExtractedProjectPayload? {
        val blocks = ANY_CODE_FENCE_REGEX.findAll(clean).toList()
        if (blocks.isEmpty()) return null

        val map = linkedMapOf<String, String>()
        var extraKtIndex = 1

        blocks.forEach { match ->
            val lang = match.groupValues[1].trim().lowercase()
            val body = match.groupValues[2].trim()
            if (body.isBlank()) return@forEach

            val firstLinePath = body.lineSequence().firstOrNull()?.let { firstLine ->
                Regex("""^(?://|#|<!--)\s*([A-Za-z0-9_./-]+\.(?:kt|java|xml|kts|gradle|properties|pro))""")
                    .find(firstLine.trim())
                    ?.groupValues?.getOrNull(1)
            }

            if (!firstLinePath.isNullOrBlank()) {
                map[firstLinePath.trimStart('/')] = body
                return@forEach
            }

            val looksLikeKotlinAndroid = lang in setOf("kotlin", "kt") ||
                body.contains("@Composable") ||
                body.contains("ComponentActivity") ||
                body.contains("AppCompatActivity") ||
                body.contains("import androidx.")

            val looksLikeGradle = lang in setOf("gradle", "kts", "groovy") ||
                body.contains("id(\"com.android.application\")") ||
                body.contains("android {") && body.contains("dependencies {") ||
                body.contains("include(\":app\")")

            val looksLikeAndroidXml = (lang == "xml" || body.startsWith("<")) &&
                (body.contains("<manifest") || body.contains("<resources") || body.contains("schemas.android.com/apk/res/android"))

            when {
                looksLikeKotlinAndroid -> {
                    val pkg = Regex("""^\s*package\s+([a-zA-Z0-9_.]+)""", RegexOption.MULTILINE)
                        .find(body)?.groupValues?.getOrNull(1)
                        ?.takeIf { it.isNotBlank() } ?: "com.apkgod.nativeapp"
                    val pkgPath = pkg.replace('.', '/')
                    val classMatch = Regex("""class\s+([A-Z][A-Za-z0-9_]*)""").find(body)?.groupValues?.getOrNull(1)
                    val fileName = when {
                        classMatch != null -> "$classMatch.kt"
                        extraKtIndex == 1 && (preferNativeAndroid || body.contains("setContent")) -> "MainActivity.kt"
                        else -> "Screen${extraKtIndex++}.kt"
                    }
                    val targetPath = "app/src/main/java/$pkgPath/$fileName"
                    if (!map.containsKey(targetPath)) {
                        map[targetPath] = body
                    }
                }
                looksLikeGradle -> {
                    val path = when {
                        body.contains("include(\":app\")") || body.contains("include(':app')") -> "settings.gradle.kts"
                        body.contains("apply false") -> "build.gradle.kts"
                        else -> "app/build.gradle.kts"
                    }
                    if (!map.containsKey(path)) map[path] = body
                }
                looksLikeAndroidXml -> {
                    val path = when {
                        body.contains("<manifest") -> "app/src/main/AndroidManifest.xml"
                        body.contains("<resources") -> "app/src/main/res/values/strings.xml"
                        else -> "app/src/main/res/layout/activity_main.xml"
                    }
                    if (!map.containsKey(path)) map[path] = body
                }
            }
        }

        val hasNativeFiles = map.keys.any {
            it.endsWith(".kt", ignoreCase = true) ||
                it.endsWith(".java", ignoreCase = true) ||
                it.endsWith("AndroidManifest.xml", ignoreCase = true)
        }
        if (!hasNativeFiles) return null

        val proseBeforeFence = clean.substringBefore("```").trim().takeIf { it.isNotBlank() && it.length <= 600 }
        return ExtractedProjectPayload(
            files = map,
            summary = proseBeforeFence,
            suggestions = emptyList()
        )
    }

    internal fun normalizeExtractedFiles(
        rawFiles: Map<String, String>,
        preferNativeAndroid: Boolean,
        fallbackAppName: String? = null
    ): Map<String, String> {
        if (rawFiles.isEmpty()) return rawFiles
        val cleaned = linkedMapOf<String, String>()
        rawFiles.forEach { (k, v) ->
            val path = k.trim().trimStart('/').replace('\\', '/')
            if (path.isNotBlank()) {
                cleaned[path] = v
            }
        }

        val hasKtOrJava = cleaned.keys.any {
            it.endsWith(".kt", ignoreCase = true) || it.endsWith(".java", ignoreCase = true)
        }
        val hasManifest = cleaned.keys.any { it.endsWith("AndroidManifest.xml", ignoreCase = true) }
        val usesWebViewAssets = cleaned.values.any { it.contains("file:///android_asset/", ignoreCase = true) }

        if ((hasKtOrJava || (preferNativeAndroid && hasManifest)) && !usesWebViewAssets) {
            // Strip stray web files if a Native Android response accidentally included boilerplate index.html
            cleaned.remove("index.html")
            cleaned.remove("style.css")
            cleaned.remove("script.js")

            // Ensure essential Native Android scaffold files exist so compilation, diagnostics & export succeed
            val hasStringsXml = cleaned.keys.any { it.endsWith("strings.xml", ignoreCase = true) }
            if (!hasStringsXml) {
                val resolvedLabel = fallbackAppName?.trim()?.takeIf { it.isNotBlank() }
                    ?: deriveAppNameFromPackage(ApkBuilder.detectMainActivityPackage(cleaned))
                    ?: "Android App"
                val escapedLabel = resolvedLabel
                    .replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                cleaned["app/src/main/res/values/strings.xml"] = """
                    <resources>
                        <string name="app_name">$escapedLabel</string>
                    </resources>
                """.trimIndent()
            }
            if (!hasManifest) {
                cleaned["app/src/main/AndroidManifest.xml"] = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                        <application
                            android:allowBackup="true"
                            android:label="@string/app_name"
                            android:supportsRtl="true"
                            android:theme="@android:style/Theme.Material.NoActionBar">
                            <activity
                                android:name=".MainActivity"
                                android:exported="true">
                                <intent-filter>
                                    <action android:name="android.intent.action.MAIN" />
                                    <category android:name="android.intent.category.LAUNCHER" />
                                </intent-filter>
                            </activity>
                        </application>
                    </manifest>
                """.trimIndent()
            }
            val hasAppGradle = cleaned.keys.any {
                it.equals("app/build.gradle.kts", ignoreCase = true) || it.equals("app/build.gradle", ignoreCase = true)
            }
            if (!hasAppGradle) {
                val detectedPkg = ApkBuilder.detectMainActivityPackage(cleaned)
                val safePkg = ApkBuilder.sanitizePackageId(detectedPkg, nativeProject = true)
                cleaned["app/build.gradle.kts"] = """
                    plugins {
                        id("com.android.application")
                        id("org.jetbrains.kotlin.android")
                        id("org.jetbrains.kotlin.plugin.compose")
                    }

                    android {
                        namespace = "$safePkg"
                        compileSdk = 35

                        defaultConfig {
                            applicationId = "$safePkg"
                            minSdk = 24
                            targetSdk = 35
                            versionCode = 1
                            versionName = "1.0"
                        }

                        compileOptions {
                            sourceCompatibility = JavaVersion.VERSION_17
                            targetCompatibility = JavaVersion.VERSION_17
                        }
                        buildFeatures {
                            compose = true
                        }
                    }

                    kotlin {
                        compilerOptions {
                            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
                        }
                    }

                    dependencies {
                        implementation(platform("androidx.compose:compose-bom:2024.10.00"))
                        implementation("androidx.core:core-ktx:1.15.0")
                        implementation("androidx.appcompat:appcompat:1.7.0")
                        implementation("androidx.activity:activity-compose:1.9.3")
                        implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
                        implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
                        implementation("androidx.compose.ui:ui")
                        implementation("androidx.compose.material3:material3")
                        implementation("androidx.compose.material:material-icons-extended")
                    }
                """.trimIndent()
            }
        }

        return cleaned
    }

    private fun deriveAppNameFromPackage(pkg: String): String? {
        val last = pkg.substringAfterLast('.').trim()
        if (last.isBlank() || last.equals("nativeapp", ignoreCase = true) || last.equals("webapp", ignoreCase = true) || last.equals("app", ignoreCase = true)) {
            return null
        }
        return last
            .replace(Regex("([a-z])([A-Z])"), "$1 $2")
            .replace('_', ' ')
            .replaceFirstChar { it.uppercaseChar() }
    }

    internal fun extractJsonObject(raw: String): String {
        val clean = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val start = clean.indexOf('{')
        val end = clean.lastIndexOf('}')
        return if (start != -1 && end > start) clean.substring(start, end + 1) else ""
    }

    internal fun extractHtmlBlock(response: String): String? {
        val htmlRegex = "```html\\s*([\\s\\S]*?)```".toRegex(RegexOption.IGNORE_CASE)
        val match = htmlRegex.find(response)
        if (match != null && match.groupValues.size > 1) {
            val extracted = match.groupValues[1].trim()
            if (extracted.isNotEmpty()) return extracted
        }
        val genericRegex = "```\\s*([\\s\\S]*?)```".toRegex()
        val genericMatch = genericRegex.find(response)
        if (genericMatch != null && genericMatch.groupValues.size > 1) {
            val code = genericMatch.groupValues[1].trim()
            if (code.contains("<!DOCTYPE html", ignoreCase = true) || code.contains("<html", ignoreCase = true)) {
                return code
            }
        }
        val trimmed = response.trim()
        if (trimmed.startsWith("<!DOCTYPE html", ignoreCase = true) || trimmed.startsWith("<html", ignoreCase = true)) {
            return trimmed
        }
        return null
    }

    private fun sanitizeUnescapedJsonControlChars(input: String): String {
        val sb = StringBuilder(input.length + 32)
        var inString = false
        var escaped = false
        for (ch in input) {
            if (!inString) {
                if (ch == '"') inString = true
                sb.append(ch)
            } else {
                if (escaped) {
                    sb.append(ch)
                    escaped = false
                } else {
                    when (ch) {
                        '\\' -> {
                            sb.append(ch)
                            escaped = true
                        }
                        '"' -> {
                            inString = false
                            sb.append(ch)
                        }
                        '\n' -> sb.append("\\n")
                        '\r' -> sb.append("\\r")
                        '\t' -> sb.append("\\t")
                        else -> sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }
}
