package com.example.apkgod.data

/**
 * Severity level for fast in-app pre-build readiness checks.
 */
enum class BuildCheckSeverity {
    ERROR,
    WARNING,
    INFO
}

/**
 * An automated one-tap patch that fixes a pre-build readiness issue in the workspace files.
 */
data class BuildQuickFix(
    val label: String,
    val apply: (Map<String, String>) -> Map<String, String>
)

data class BuildCheckIssue(
    val id: String,
    val severity: BuildCheckSeverity,
    val title: String,
    val detail: String,
    val filePath: String? = null,
    val quickFix: BuildQuickFix? = null
)

data class BuildReadinessReport(
    val isNativeAndroid: Boolean,
    val issues: List<BuildCheckIssue>
) {
    val errorCount: Int get() = issues.count { it.severity == BuildCheckSeverity.ERROR }
    val warningCount: Int get() = issues.count { it.severity == BuildCheckSeverity.WARNING }
    val isReadyToBuild: Boolean get() = errorCount == 0
}

/**
 * Pure Kotlin static pre-build validator for WebView and Native Compose workspaces.
 * Surfaces actionable issues and one-tap Quick Fixes before Gradle or ZIP export runs.
 */
object ProjectBuildChecker {

    private const val MAX_BRACE_CHECK_FILE_CHARS = 250_000
    private const val MAX_BRACE_WARNINGS = 50
    private val UNESCAPED_AMP_REGEX = Regex("""&(?!amp;|lt;|gt;|quot;|apos;|#\d+;|#x[0-9A-Fa-f]+;)""")
    private val APP_ID_REGEX = Regex("""^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$""")

    fun analyze(
        projectFiles: Map<String, String>,
        applicationIdOverride: String? = null
    ): BuildReadinessReport {
        val issues = mutableListOf<BuildCheckIssue>()
        if (projectFiles.isEmpty()) {
            issues.add(
                BuildCheckIssue(
                    id = "empty_workspace",
                    severity = BuildCheckSeverity.ERROR,
                    title = "Workspace is empty",
                    detail = "Generate an app in Build or import a project before building an APK.",
                    quickFix = null
                )
            )
            return BuildReadinessReport(isNativeAndroid = false, issues = issues)
        }

        val isNative = ApkBuilder.isNativeAndroidProject(projectFiles)

        if (isNative) {
            checkNativeProject(projectFiles, issues)
        } else {
            checkWebProject(projectFiles, issues)
        }

        val stringsEntry = projectFiles.entries.firstOrNull {
            it.key.endsWith("strings.xml", ignoreCase = true)
        }
        if (stringsEntry != null && UNESCAPED_AMP_REGEX.containsMatchIn(stringsEntry.value)) {
            val targetPath = stringsEntry.key
            issues.add(
                BuildCheckIssue(
                    id = "unescaped_xml_amp",
                    severity = BuildCheckSeverity.ERROR,
                    title = "Unescaped '&' in strings.xml",
                    detail = "Android resource compilation (aapt2) fails on raw '&' characters.",
                    filePath = targetPath,
                    quickFix = BuildQuickFix("Escape XML entities") { files ->
                        val updated = files.toMutableMap()
                        val raw = updated[targetPath].orEmpty()
                        updated[targetPath] = UNESCAPED_AMP_REGEX.replace(raw, "&amp;")
                        updated
                    }
                )
            )
        }

        // Validate custom applicationId if entered
        val trimmedAppId = applicationIdOverride?.trim().orEmpty()
        if (trimmedAppId.isNotEmpty() && !APP_ID_REGEX.matches(trimmedAppId)) {
            issues.add(
                BuildCheckIssue(
                    id = "invalid_application_id",
                    severity = BuildCheckSeverity.WARNING,
                    title = "Package ID will be auto-sanitized",
                    detail = "\"$trimmedAppId\" contains invalid characters or lacks a dot segment.",
                )
            )
        }

        // Check balanced braces in Kotlin/JS source files (bounded for huge archives)
        var braceWarnings = 0
        for ((path, content) in projectFiles) {
            if (braceWarnings >= MAX_BRACE_WARNINGS) break
            if ((path.endsWith(".kt", ignoreCase = true) || path.endsWith(".js", ignoreCase = true)) &&
                content.length <= MAX_BRACE_CHECK_FILE_CHARS
            ) {
                val delta = countBraceDelta(content)
                if (delta != 0) {
                    braceWarnings++
                    issues.add(
                        BuildCheckIssue(
                            id = "unbalanced_braces_$path",
                            severity = BuildCheckSeverity.WARNING,
                            title = "Unbalanced braces in ${path.substringAfterLast('/')}",
                            detail = if (delta > 0) {
                                "$delta missing closing '}' brace(s) detected."
                            } else {
                                "${-delta} extra closing '}' brace(s) detected."
                            },
                            filePath = path
                        )
                    )
                }
            }
        }

        // Adaptive launcher icon hint
        val hasLauncherIcon = projectFiles.keys.any {
            it.endsWith("ic_launcher.xml", ignoreCase = true) ||
                it.trimStart('/').equals("assets/app-icon.png", ignoreCase = true)
        }
        if (!hasLauncherIcon) {
            issues.add(
                BuildCheckIssue(
                    id = "missing_launcher_icon",
                    severity = BuildCheckSeverity.INFO,
                    title = "No custom launcher icon",
                    detail = "Select an adaptive icon style in the Export Wizard to include one in the APK."
                )
            )
        }

        return BuildReadinessReport(isNativeAndroid = isNative, issues = issues)
    }

    private fun checkWebProject(
        projectFiles: Map<String, String>,
        issues: MutableList<BuildCheckIssue>
    ) {
        val hasIndex = projectFiles.keys.any { it.trimStart('/').equals("index.html", ignoreCase = true) }
        if (!hasIndex) {
            issues.add(
                BuildCheckIssue(
                    id = "missing_index_html",
                    severity = BuildCheckSeverity.ERROR,
                    title = "Missing index.html entry file",
                    detail = "WebView APKs load file:///android_asset/index.html at startup.",
                    filePath = "index.html",
                    quickFix = BuildQuickFix("Create index.html") { files ->
                        val updated = files.toMutableMap()
                        updated["index.html"] = """
                            <!DOCTYPE html>
                            <html lang="en">
                            <head>
                              <meta charset="UTF-8" />
                              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                              <title>Ai ApkBuild App</title>
                            </head>
                            <body>
                              <h1>Hello from Ai ApkBuild!</h1>
                            </body>
                            </html>
                        """.trimIndent()
                        updated
                    }
                )
            )
        }
    }

    private fun checkNativeProject(
        projectFiles: Map<String, String>,
        issues: MutableList<BuildCheckIssue>
    ) {
        val hasMainActivity = projectFiles.entries.any { (path, content) ->
            (path.endsWith("MainActivity.kt", ignoreCase = true) ||
                path.endsWith("MainActivity.java", ignoreCase = true)) &&
                content.contains("MainActivity")
        }
        if (!hasMainActivity) {
            issues.add(
                BuildCheckIssue(
                    id = "missing_main_activity",
                    severity = BuildCheckSeverity.ERROR,
                    title = "Missing MainActivity entry point",
                    detail = "AndroidManifest.xml launches .MainActivity on app start.",
                    filePath = "app/src/main/java/com/apkgod/nativeapp/MainActivity.kt",
                    quickFix = BuildQuickFix("Scaffold MainActivity") { files ->
                        val updated = files.toMutableMap()
                        updated["app/src/main/java/com/apkgod/nativeapp/MainActivity.kt"] = """
                            package com.apkgod.nativeapp

                            import android.os.Bundle
                            import androidx.activity.ComponentActivity
                            import androidx.activity.compose.setContent
                            import androidx.compose.material3.MaterialTheme
                            import androidx.compose.material3.Text

                            class MainActivity : ComponentActivity() {
                                override fun onCreate(savedInstanceState: Bundle?) {
                                    super.onCreate(savedInstanceState)
                                    setContent {
                                        MaterialTheme {
                                            Text("Hello Android")
                                        }
                                    }
                                }
                            }
                        """.trimIndent()
                        updated
                    }
                )
            )
        }

        val hasStringsXml = projectFiles.keys.any { it.endsWith("strings.xml", ignoreCase = true) }
        if (!hasStringsXml) {
            issues.add(
                BuildCheckIssue(
                    id = "missing_strings_xml",
                    severity = BuildCheckSeverity.WARNING,
                    title = "Missing strings.xml resource",
                    detail = "Export will auto-generate a default app_name resource.",
                    filePath = "app/src/main/res/values/strings.xml",
                    quickFix = BuildQuickFix("Add strings.xml") { files ->
                        val updated = files.toMutableMap()
                        updated["app/src/main/res/values/strings.xml"] = """
                            <resources>
                                <string name="app_name">Ai ApkBuild App</string>
                            </resources>
                        """.trimIndent()
                        updated
                    }
                )
            )
        }
    }

    internal fun countBraceDelta(source: String): Int {
        var delta = 0
        var inSingleQuote = false
        var inDoubleQuote = false
        var inLineComment = false
        var inBlockComment = false
        var i = 0
        while (i < source.length) {
            val ch = source[i]
            val next = source.getOrNull(i + 1)
            when {
                inLineComment -> if (ch == '\n') inLineComment = false
                inBlockComment -> if (ch == '*' && next == '/') {
                    inBlockComment = false
                    i++
                }
                inSingleQuote -> {
                    if (ch == '\\') i++ else if (ch == '\'') inSingleQuote = false
                }
                inDoubleQuote -> {
                    if (ch == '\\') i++ else if (ch == '"') inDoubleQuote = false
                }
                else -> when {
                    ch == '/' && next == '/' -> {
                        inLineComment = true
                        i++
                    }
                    ch == '/' && next == '*' -> {
                        inBlockComment = true
                        i++
                    }
                    ch == '\'' -> inSingleQuote = true
                    ch == '"' -> inDoubleQuote = true
                    ch == '{' -> delta++
                    ch == '}' -> delta--
                }
            }
            i++
        }
        return delta
    }
}
