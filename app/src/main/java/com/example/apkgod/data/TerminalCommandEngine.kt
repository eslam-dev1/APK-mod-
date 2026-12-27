package com.example.apkgod.data

import com.example.apkgod.viewmodel.ConsoleLogLevel
import java.util.Locale

data class TerminalCommandDescriptor(
    val command: String,
    val summary: String,
    val category: String
)

sealed interface TerminalActionRequest {
    data object ClearLogs : TerminalActionRequest
    data class RunBuildPipeline(val variant: String) : TerminalActionRequest
    data object RunClean : TerminalActionRequest
    data object OpenApkDialog : TerminalActionRequest
    data object OpenZipExportSheet : TerminalActionRequest
    data object TriggerAiFix : TerminalActionRequest
    data class EvaluateJs(val expression: String) : TerminalActionRequest
}

data class TerminalCommandExecution(
    val emittedLogs: List<TerminalLogEntry> = emptyList(),
    val action: TerminalActionRequest? = null,
    val shouldRunCompilationCheck: Boolean = false
)

object TerminalCommandEngine {

    val builtInCommands: List<TerminalCommandDescriptor> = listOf(
        TerminalCommandDescriptor("./gradlew assembleRelease", "Run Gradle release build pipeline & sign APK", "Build"),
        TerminalCommandDescriptor("./gradlew assembleDebug", "Run Gradle debug build pipeline", "Build"),
        TerminalCommandDescriptor("./gradlew lint", "Run static lint & syntax diagnostics", "Build"),
        TerminalCommandDescriptor("./gradlew test", "Run workspace structural & sanity tests", "Build"),
        TerminalCommandDescriptor("./gradlew clean", "Clean build cache & transient diagnostics", "Build"),
        TerminalCommandDescriptor("./gradlew tasks", "List available Gradle tasks", "Build"),
        TerminalCommandDescriptor("./gradlew dependencies", "Inspect project dependencies", "Build"),
        TerminalCommandDescriptor("check", "Run compiler diagnostics across workspace", "Build"),
        TerminalCommandDescriptor("build", "Run full release APK build inline", "Build"),
        TerminalCommandDescriptor("apk", "Open APK build & export dialog", "Build"),
        TerminalCommandDescriptor("zip", "Summarize or export workspace ZIP archive", "Workspace"),
        TerminalCommandDescriptor("ls", "List workspace files with sizes and line counts", "Workspace"),
        TerminalCommandDescriptor("tree", "Display directory tree of active project", "Workspace"),
        TerminalCommandDescriptor("cat <file>", "Print contents of a workspace file", "Workspace"),
        TerminalCommandDescriptor("grep <pattern>", "Search for text across workspace files", "Workspace"),
        TerminalCommandDescriptor("find <query>", "Find workspace files by path", "Workspace"),
        TerminalCommandDescriptor("wc [file]", "Count lines, words, and characters", "Workspace"),
        TerminalCommandDescriptor("status", "Show workspace, compiler, AI & memory status", "System"),
        TerminalCommandDescriptor("env", "Show IDE toolchain & environment details", "System"),
        TerminalCommandDescriptor("pwd", "Print active workspace path", "System"),
        TerminalCommandDescriptor("history", "Print command history for this session", "System"),
        TerminalCommandDescriptor("fix", "Open AI auto-fix for active errors", "AI"),
        TerminalCommandDescriptor("help", "Show all terminal commands", "System"),
        TerminalCommandDescriptor("clear", "Clear terminal output buffer", "System")
    )

    fun splitChainedCommands(rawInput: String): List<String> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return emptyList()
        val segments = mutableListOf<String>()
        val current = StringBuilder()
        var inSingleQuote = false
        var inDoubleQuote = false
        var i = 0
        while (i < trimmed.length) {
            val ch = trimmed[i]
            when {
                ch == '\'' && !inDoubleQuote -> {
                    inSingleQuote = !inSingleQuote
                    current.append(ch)
                }
                ch == '"' && !inSingleQuote -> {
                    inDoubleQuote = !inDoubleQuote
                    current.append(ch)
                }
                !inSingleQuote && !inDoubleQuote && ch == '&' && i + 1 < trimmed.length && trimmed[i + 1] == '&' -> {
                    val part = current.toString().trim()
                    if (part.isNotEmpty()) segments.add(part)
                    current.clear()
                    i++
                }
                !inSingleQuote && !inDoubleQuote && ch == ';' -> {
                    val part = current.toString().trim()
                    if (part.isNotEmpty()) segments.add(part)
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        val tail = current.toString().trim()
        if (tail.isNotEmpty()) segments.add(tail)
        return segments
    }

    fun suggestCompletions(
        input: String,
        projectFiles: Map<String, String>,
        limit: Int = 6
    ): List<String> {
        val trimmedStart = input.trimStart()
        if (trimmedStart.isEmpty()) {
            return listOf(
                "./gradlew assembleRelease",
                "./gradlew lint",
                "./gradlew test",
                "check",
                "ls",
                "status"
            ).take(limit)
        }

        val tokens = tokenizeCommand(trimmedStart)
        if (tokens.isNotEmpty()) {
            val head = tokens[0].lowercase(Locale.US)
            if ((head == "cat" || head == "head" || head == "tail" || head == "wc") && trimmedStart.contains(' ')) {
                val argPrefix = tokens.getOrElse(1) { "" }
                return projectFiles.keys
                    .sorted()
                    .filter {
                        argPrefix.isBlank() ||
                            it.contains(argPrefix, ignoreCase = true) ||
                            it.substringAfterLast('/').startsWith(argPrefix, ignoreCase = true)
                    }
                    .take(limit)
                    .map { "$head $it" }
            }
        }

        val cmdMatches = builtInCommands
            .map { it.command }
            .filter { cmd ->
                val base = cmd.substringBefore(" <").substringBefore(" [")
                base.startsWith(trimmedStart, ignoreCase = true) ||
                    base.contains(trimmedStart, ignoreCase = true)
            }
        if (cmdMatches.isNotEmpty()) {
            return cmdMatches.take(limit)
        }
        return emptyList()
    }

    fun executeSingleCommand(
        rawCommand: String,
        projectFiles: Map<String, String>,
        compilationStatus: CompilationStatus,
        providerDisplayName: String,
        modelName: String,
        memorySummary: String,
        buildServerUrl: String,
        lastApkSummary: String?,
        commandHistory: List<String>
    ): TerminalCommandExecution {
        val trimmed = rawCommand.trim()
        if (trimmed.isBlank()) return TerminalCommandExecution()

        val tokens = tokenizeCommand(trimmed)
        if (tokens.isEmpty()) return TerminalCommandExecution()

        val cmdLower = tokens[0].lowercase(Locale.US)
        val args = tokens.drop(1)

        // Normalize `./gradlew <task...>` or `gradle <task...>`
        if (cmdLower == "./gradlew" || cmdLower == "gradlew" || cmdLower == "gradle") {
            return handleGradleCommand(args, projectFiles)
        }

        return when (cmdLower) {
            "help", "?" -> TerminalCommandExecution(
                emittedLogs = listOf(
                    sysLog(
                        tag = "HELP",
                        message = buildString {
                            appendLine("Integrated IDE Terminal Commands:")
                            builtInCommands.forEach { item ->
                                appendLine("  • ${item.command.padEnd(28)} ${item.summary}")
                            }
                            append("Tip: Chain commands with '&&' (e.g. ./gradlew lint && ./gradlew assembleRelease) or run JS expressions on web projects.")
                        }
                    )
                )
            )

            "clear", "cls" -> TerminalCommandExecution(action = TerminalActionRequest.ClearLogs)

            "pwd" -> {
                val root = if (ApkBuilder.isNativeAndroidProject(projectFiles)) "/workspace/android" else "/workspace/web"
                TerminalCommandExecution(
                    emittedLogs = listOf(sysLog(tag = "PWD", message = root, source = "shell"))
                )
            }

            "env", "version" -> {
                val isNative = ApkBuilder.isNativeAndroidProject(projectFiles)
                TerminalCommandExecution(
                    emittedLogs = listOf(
                        sysLog(
                            tag = "ENV",
                            message = buildString {
                                appendLine("Ai ApkBuild Integrated Terminal")
                                appendLine("  Toolchain : Gradle 8.13 Worker • Android SDK 36 • Kotlin 2.x")
                                appendLine("  Workspace : ${if (isNative) "Native Android (Kotlin + Compose)" else "Hybrid / Web App"}")
                                appendLine("  Files     : ${projectFiles.size} active file(s)")
                                appendLine("  AI Engine : $providerDisplayName (${modelName.ifBlank { "auto" }})")
                                append("  Build Node: ${buildServerUrl.ifBlank { "On-Device Gradle Build Worker" }}")
                            },
                            source = "env"
                        )
                    )
                )
            }

            "status" -> {
                val totalLines = projectFiles.values.sumOf { it.count { c -> c == '\n' } + 1 }
                val totalBytes = projectFiles.values.sumOf { it.toByteArray(Charsets.UTF_8).size }
                TerminalCommandExecution(
                    emittedLogs = listOf(
                        sysLog(
                            tag = "STATUS",
                            message = buildString {
                                appendLine("Workspace Status:")
                                appendLine("  Files       : ${projectFiles.size} ($totalLines lines, ${formatByteSize(totalBytes)})")
                                appendLine("  Diagnostics : ${compilationStatus.errorCount} error(s), ${compilationStatus.warningCount} warning(s), ${compilationStatus.runtimeErrorCount} runtime")
                                appendLine("  Last APK    : ${lastApkSummary ?: "Not built in this session"}")
                                appendLine("  AI Provider : $providerDisplayName (${modelName.ifBlank { "default" }})")
                                appendLine("  Memory      : $memorySummary")
                                append("  Remote Host : ${buildServerUrl.ifBlank { "None (Local Worker)" }}")
                            },
                            source = "status"
                        )
                    )
                )
            }

            "check", "compile" -> {
                if (projectFiles.isEmpty()) {
                    TerminalCommandExecution(
                        emittedLogs = listOf(
                            sysLog(
                                tag = "COMPILE",
                                level = ConsoleLogLevel.WARNING,
                                message = "No project files loaded to check. Create or load a project first.",
                                source = "compiler_check"
                            )
                        )
                    )
                } else {
                    TerminalCommandExecution(shouldRunCompilationCheck = true)
                }
            }

            "diag", "diagnostics", "errors", "warnings" -> handleDiagnosticsQuery(
                mode = cmdLower,
                projectFiles = projectFiles,
                compilationStatus = compilationStatus
            )

            "lint" -> handleGradleCommand(listOf("lint"), projectFiles)

            "test" -> handleGradleCommand(listOf("test"), projectFiles)

            "clean" -> TerminalCommandExecution(action = TerminalActionRequest.RunClean)

            "tasks" -> handleGradleCommand(listOf("tasks"), projectFiles)

            "dependencies", "deps" -> handleGradleCommand(listOf("dependencies"), projectFiles)

            "build" -> {
                val lowerArgs = args.map { it.lowercase(Locale.US) }
                when {
                    lowerArgs.contains("--dialog") -> TerminalCommandExecution(action = TerminalActionRequest.OpenApkDialog)
                    lowerArgs.contains("--debug") || lowerArgs.contains("debug") ->
                        TerminalCommandExecution(action = TerminalActionRequest.RunBuildPipeline("Debug"))
                    else ->
                        TerminalCommandExecution(action = TerminalActionRequest.RunBuildPipeline("Release"))
                }
            }

            "apk" -> TerminalCommandExecution(action = TerminalActionRequest.OpenApkDialog)

            "zip", "export", "archive" -> handleZipCommand(args, projectFiles)

            "fix" -> TerminalCommandExecution(action = TerminalActionRequest.TriggerAiFix)

            "files", "ls", "dir" -> handleListFiles(args.firstOrNull(), projectFiles)

            "tree" -> handleTreeCommand(projectFiles)

            "cat", "head", "tail" -> handleReadFileCommand(cmdLower, args, projectFiles)

            "grep", "search" -> handleGrepCommand(args, projectFiles)

            "find" -> handleFindCommand(args.firstOrNull().orEmpty(), projectFiles)

            "wc" -> handleWordCountCommand(args.firstOrNull(), projectFiles)

            "history" -> {
                val lines = if (commandHistory.isEmpty()) {
                    "No commands executed yet in this session."
                } else {
                    commandHistory.mapIndexed { idx, item -> "  ${(idx + 1).toString().padStart(3)}  $item" }
                        .joinToString("\n")
                }
                TerminalCommandExecution(
                    emittedLogs = listOf(sysLog(tag = "HIST", message = lines, source = "history"))
                )
            }

            "echo" -> TerminalCommandExecution(
                emittedLogs = listOf(
                    TerminalLogEntry(
                        type = TerminalLogType.EXECUTION,
                        level = ConsoleLogLevel.LOG,
                        tag = "ECHO",
                        message = args.joinToString(" "),
                        source = "shell"
                    )
                )
            )

            else -> TerminalCommandExecution(
                action = TerminalActionRequest.EvaluateJs(trimmed)
            )
        }
    }

    private fun handleGradleCommand(
        args: List<String>,
        projectFiles: Map<String, String>
    ): TerminalCommandExecution {
        val taskArg = args.firstOrNull { !it.startsWith("-") }?.lowercase(Locale.US) ?: "tasks"
        return when {
            taskArg == "tasks" -> TerminalCommandExecution(
                emittedLogs = listOf(
                    TerminalLogEntry(
                        type = TerminalLogType.BUILD,
                        level = ConsoleLogLevel.LOG,
                        tag = "GRADLE",
                        message = buildString {
                            appendLine("> Task :tasks")
                            appendLine("Build tasks")
                            appendLine("-----------")
                            appendLine("assembleRelease - Assembles and verifies release APK package")
                            appendLine("assembleDebug   - Assembles debug APK package")
                            appendLine("build           - Assembles and checks the workspace")
                            appendLine("clean           - Clears build cache and transient diagnostics")
                            appendLine("")
                            appendLine("Verification tasks")
                            appendLine("------------------")
                            appendLine("lint            - Runs static code & manifest diagnostics")
                            appendLine("test            - Runs workspace structural & syntax verification")
                            appendLine("")
                            appendLine("Help & Export tasks")
                            appendLine("-------------------")
                            appendLine("dependencies    - Prints workspace dependencies")
                            append("exportZip       - Packages workspace files into a ZIP archive")
                        },
                        source = "gradle_tasks"
                    )
                )
            )

            taskArg == "clean" -> TerminalCommandExecution(action = TerminalActionRequest.RunClean)

            taskArg == "lint" || taskArg == ":app:lintcheck" || taskArg == "lintcheck" || taskArg == "check" -> {
                if (projectFiles.isEmpty()) {
                    TerminalCommandExecution(
                        emittedLogs = listOf(
                            TerminalLogEntry(
                                type = TerminalLogType.BUILD,
                                level = ConsoleLogLevel.WARNING,
                                tag = "GRADLE",
                                message = "> Task :app:lintCheck SKIPPED (no workspace files loaded)",
                                source = "gradle_lint"
                            )
                        )
                    )
                } else {
                    val diagnostics = CodeDiagnosticsEngine.analyzeProject(projectFiles)
                    val errors = diagnostics.count { it.severity == DiagnosticSeverity.ERROR }
                    val warnings = diagnostics.count { it.severity == DiagnosticSeverity.WARNING }
                    val logs = mutableListOf<TerminalLogEntry>()
                    logs.add(
                        TerminalLogEntry(
                            type = TerminalLogType.BUILD,
                            level = ConsoleLogLevel.LOG,
                            tag = "GRADLE",
                            message = "> Task :app:lintCheck (${projectFiles.size} file(s))",
                            source = "gradle_lint"
                        )
                    )
                    diagnostics.take(25).forEach { diag ->
                        val isErr = diag.severity == DiagnosticSeverity.ERROR
                        logs.add(
                            TerminalLogEntry(
                                type = if (isErr) TerminalLogType.ERROR else TerminalLogType.BUILD,
                                level = if (isErr) ConsoleLogLevel.ERROR else ConsoleLogLevel.WARNING,
                                tag = if (isErr) "LINT_ERR" else "LINT_WARN",
                                message = "${if (isErr) "e" else "w"}: ${diag.message}",
                                details = "${diag.filePath}:${diag.lineNumber}:${diag.column} [${diag.code}]\n${diag.suggestion}",
                                source = diag.filePath,
                                lineNumber = diag.lineNumber
                            )
                        )
                    }
                    logs.add(
                        TerminalLogEntry(
                            type = if (errors > 0) TerminalLogType.ERROR else TerminalLogType.BUILD,
                            level = if (errors > 0) ConsoleLogLevel.ERROR else ConsoleLogLevel.TIP,
                            tag = "GRADLE",
                            message = if (errors > 0) {
                                "FAILURE: :app:lintCheck found $errors error(s), $warnings warning(s)."
                            } else {
                                "BUILD SUCCESSFUL • :app:lintCheck passed ($warnings warning(s))"
                            },
                            source = "gradle_lint"
                        )
                    )
                    TerminalCommandExecution(emittedLogs = logs, shouldRunCompilationCheck = true)
                }
            }

            taskArg == "test" || taskArg == ":app:testdebugunittest" || taskArg == "testdebugunittest" -> {
                runWorkspaceVerificationTests(projectFiles)
            }

            taskArg == "dependencies" || taskArg == ":app:dependencies" -> {
                TerminalCommandExecution(
                    emittedLogs = listOf(buildDependenciesReport(projectFiles))
                )
            }

            taskArg == "exportzip" || taskArg == ":app:exportzip" -> {
                handleZipCommand(args, projectFiles)
            }

            taskArg == "assembledebug" || taskArg == ":app:assembledebug" -> {
                TerminalCommandExecution(action = TerminalActionRequest.RunBuildPipeline("Debug"))
            }

            taskArg == "assemblerelease" || taskArg == ":app:assemblerelease" || taskArg == "build" || taskArg == "assemble" -> {
                TerminalCommandExecution(action = TerminalActionRequest.RunBuildPipeline("Release"))
            }

            else -> TerminalCommandExecution(
                emittedLogs = listOf(
                    TerminalLogEntry(
                        type = TerminalLogType.ERROR,
                        level = ConsoleLogLevel.ERROR,
                        tag = "GRADLE",
                        message = "Task '$taskArg' not found in root project. Run './gradlew tasks' to list supported tasks.",
                        source = "gradle"
                    )
                )
            )
        }
    }

    internal fun runWorkspaceVerificationTests(projectFiles: Map<String, String>): TerminalCommandExecution {
        if (projectFiles.isEmpty()) {
            return TerminalCommandExecution(
                emittedLogs = listOf(
                    TerminalLogEntry(
                        type = TerminalLogType.BUILD,
                        level = ConsoleLogLevel.WARNING,
                        tag = "TEST",
                        message = "> Task :app:testDebugUnitTest SKIPPED (workspace is empty)",
                        source = "gradle_test"
                    )
                )
            )
        }

        val diagnostics = CodeDiagnosticsEngine.analyzeProject(projectFiles)
        val syntaxErrors = diagnostics.filter { it.severity == DiagnosticSeverity.ERROR }
        val isNative = ApkBuilder.isNativeAndroidProject(projectFiles)

        data class TestCaseCheck(val name: String, val passed: Boolean, val detail: String, val source: String? = null)

        val checks = mutableListOf<TestCaseCheck>()
        checks.add(
            TestCaseCheck(
                name = "workspace_non_empty_and_valid_paths",
                passed = projectFiles.keys.all { it.isNotBlank() && !it.contains("..") },
                detail = "${projectFiles.size} valid workspace path(s)"
            )
        )

        if (isNative) {
            val hasKt = projectFiles.keys.any { it.endsWith(".kt", ignoreCase = true) }
            val hasEntryComposable = projectFiles.values.any {
                it.contains("@Composable") || it.contains("setContent") || it.contains("MainActivity")
            }
            val manifestPath = projectFiles.keys.firstOrNull { it.endsWith("AndroidManifest.xml", ignoreCase = true) }
            val manifestValid = manifestPath == null ||
                (projectFiles[manifestPath].orEmpty().contains("<manifest") &&
                    projectFiles[manifestPath].orEmpty().contains("</manifest>"))
            checks.add(TestCaseCheck("kotlin_sources_present", hasKt, if (hasKt) "Kotlin sources found" else "Missing .kt entry file"))
            checks.add(TestCaseCheck("compose_or_activity_entry", hasEntryComposable, if (hasEntryComposable) "Entry UI detected" else "Missing MainActivity / @Composable entry"))
            checks.add(TestCaseCheck("android_manifest_structure", manifestValid, if (manifestValid) "Manifest XML valid" else "Unclosed <manifest> tag", manifestPath))
        } else {
            val htmlPath = projectFiles.keys.firstOrNull { it.endsWith(".html", ignoreCase = true) }
            val htmlContent = htmlPath?.let { projectFiles[it] }.orEmpty()
            val hasHtml = htmlPath != null && htmlContent.isNotBlank()
            val parsedHtml = HtmlPreviewParser.parse(htmlContent)
            checks.add(TestCaseCheck("html_entry_present", hasHtml, if (hasHtml) "Entry '$htmlPath' (${parsedHtml.totalTagCount} tags)" else "No .html entry file found", htmlPath))
            checks.add(TestCaseCheck("dom_interactive_elements", parsedHtml.nodes.isNotEmpty(), "${parsedHtml.nodes.size} rendered node(s) detected", htmlPath))
        }

        checks.add(
            TestCaseCheck(
                name = "static_diagnostics_error_free",
                passed = syntaxErrors.isEmpty(),
                detail = if (syntaxErrors.isEmpty()) "0 compiler/syntax errors" else "${syntaxErrors.size} error(s): ${syntaxErrors.first().message}",
                source = syntaxErrors.firstOrNull()?.filePath
            )
        )

        val passedCount = checks.count { it.passed }
        val failedCount = checks.size - passedCount
        val logs = mutableListOf<TerminalLogEntry>()
        logs.add(
            TerminalLogEntry(
                type = TerminalLogType.BUILD,
                level = ConsoleLogLevel.LOG,
                tag = "TEST",
                message = "> Task :app:testDebugUnitTest (${checks.size} checks)",
                source = "gradle_test"
            )
        )
        checks.forEach { check ->
            logs.add(
                TerminalLogEntry(
                    type = if (check.passed) TerminalLogType.BUILD else TerminalLogType.ERROR,
                    level = if (check.passed) ConsoleLogLevel.TIP else ConsoleLogLevel.ERROR,
                    tag = if (check.passed) "PASS" else "FAIL",
                    message = "${if (check.passed) "✓" else "✗"} ${check.name} — ${check.detail}",
                    source = check.source ?: "test_runner"
                )
            )
        }
        logs.add(
            TerminalLogEntry(
                type = if (failedCount == 0) TerminalLogType.BUILD else TerminalLogType.ERROR,
                level = if (failedCount == 0) ConsoleLogLevel.TIP else ConsoleLogLevel.ERROR,
                tag = "TEST",
                message = if (failedCount == 0) {
                    "BUILD SUCCESSFUL • $passedCount/${checks.size} verification tests passed"
                } else {
                    "BUILD FAILED • $failedCount/${checks.size} verification test(s) failed"
                },
                source = "gradle_test"
            )
        )
        return TerminalCommandExecution(emittedLogs = logs)
    }

    private fun buildDependenciesReport(projectFiles: Map<String, String>): TerminalLogEntry {
        val gradleEntries = projectFiles.entries
            .filter { it.key.endsWith("build.gradle", ignoreCase = true) || it.key.endsWith("build.gradle.kts", ignoreCase = true) || it.key.endsWith("libs.versions.toml", ignoreCase = true) }
        val deps = mutableListOf<String>()
        val depRegex = Regex("""(?:implementation|api|ksp|testImplementation|androidTestImplementation)\s*\(\s*["']([^"']+)["']\s*\)|(?:implementation|api)\s+["']([^"']+)["']""")
        gradleEntries.forEach { (path, content) ->
            depRegex.findAll(content).forEach { match ->
                val coord = match.groupValues.drop(1).firstOrNull { it.isNotBlank() }
                if (coord != null) deps.add("$coord ($path)")
            }
        }
        val scriptDeps = mutableListOf<String>()
        val cdnRegex = Regex("""<(?:script[^>]+src|link[^>]+href)=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
        projectFiles.filterKeys { it.endsWith(".html", ignoreCase = true) }.forEach { (path, content) ->
            cdnRegex.findAll(content).forEach { match ->
                scriptDeps.add("${match.groupValues[1]} ($path)")
            }
        }

        val message = buildString {
            appendLine("> Task :app:dependencies")
            if (deps.isEmpty() && scriptDeps.isEmpty()) {
                append("No external Gradle or CDN dependencies declared in active workspace.")
            } else {
                deps.distinct().forEach { appendLine("+--- $it") }
                scriptDeps.distinct().forEach { appendLine("+--- [web] $it") }
            }
        }.trimEnd()

        return TerminalLogEntry(
            type = TerminalLogType.BUILD,
            level = ConsoleLogLevel.LOG,
            tag = "DEPS",
            message = message,
            source = "gradle_deps"
        )
    }

    private fun handleDiagnosticsQuery(
        mode: String,
        projectFiles: Map<String, String>,
        compilationStatus: CompilationStatus
    ): TerminalCommandExecution {
        val all = if (projectFiles.isNotEmpty() && compilationStatus.diagnostics.isEmpty()) {
            CodeDiagnosticsEngine.analyzeProject(projectFiles)
        } else {
            compilationStatus.diagnostics
        }
        val filtered = when (mode) {
            "errors" -> all.filter { it.severity == DiagnosticSeverity.ERROR }
            "warnings" -> all.filter { it.severity == DiagnosticSeverity.WARNING }
            else -> all
        }
        if (filtered.isEmpty()) {
            return TerminalCommandExecution(
                emittedLogs = listOf(
                    TerminalLogEntry(
                        type = TerminalLogType.BUILD,
                        level = ConsoleLogLevel.TIP,
                        tag = "DIAG",
                        message = "No ${if (mode == "errors" || mode == "warnings") mode else "diagnostics"} found.",
                        source = "diagnostics"
                    )
                )
            )
        }
        val logs = filtered.take(30).map { diag ->
            val isErr = diag.severity == DiagnosticSeverity.ERROR
            TerminalLogEntry(
                type = if (isErr) TerminalLogType.ERROR else TerminalLogType.BUILD,
                level = if (isErr) ConsoleLogLevel.ERROR else ConsoleLogLevel.WARNING,
                tag = diag.code,
                message = diag.message,
                details = diag.suggestion,
                source = diag.filePath,
                lineNumber = diag.lineNumber
            )
        }
        return TerminalCommandExecution(emittedLogs = logs)
    }

    private fun handleZipCommand(
        args: List<String>,
        projectFiles: Map<String, String>
    ): TerminalCommandExecution {
        if (projectFiles.isEmpty()) {
            return TerminalCommandExecution(
                emittedLogs = listOf(
                    sysLog(
                        tag = "ZIP",
                        level = ConsoleLogLevel.WARNING,
                        message = "No workspace files available to package into ZIP.",
                        source = "archive"
                    )
                )
            )
        }
        val summary = WorkspaceArchiveEngine.createArchiveSummary(
            projectFiles = projectFiles,
            mode = WorkspaceArchiveMode.WORKSPACE_RAW,
            includeRootFolder = true
        )
        val shouldOpenSheet = args.any { it.equals("--open", true) || it.equals("--export", true) }
        return TerminalCommandExecution(
            emittedLogs = listOf(
                TerminalLogEntry(
                    type = TerminalLogType.BUILD,
                    level = ConsoleLogLevel.TIP,
                    tag = "ZIP",
                    message = "Prepared '${summary.archiveFileName}' (${summary.fileCount} files, ${formatByteSize(summary.compressedSizeBytes)}, SHA-256 ${summary.sha256Short})",
                    details = summary.entryPaths.take(25).joinToString("\n") { "  $it" },
                    source = "archive"
                )
            ),
            action = if (shouldOpenSheet) TerminalActionRequest.OpenZipExportSheet else null
        )
    }

    private fun handleListFiles(
        prefixFilter: String?,
        projectFiles: Map<String, String>
    ): TerminalCommandExecution {
        if (projectFiles.isEmpty()) {
            return TerminalCommandExecution(
                emittedLogs = listOf(sysLog(tag = "LS", level = ConsoleLogLevel.WARNING, message = "(empty workspace)", source = "shell"))
            )
        }
        val matching = projectFiles.entries
            .filter { (path, _) -> prefixFilter.isNullOrBlank() || path.contains(prefixFilter, ignoreCase = true) }
            .sortedBy { it.key.lowercase(Locale.US) }

        if (matching.isEmpty()) {
            return TerminalCommandExecution(
                emittedLogs = listOf(sysLog(tag = "LS", level = ConsoleLogLevel.WARNING, message = "No files matching '$prefixFilter'", source = "shell"))
            )
        }

        val listing = matching.joinToString("\n") { (path, content) ->
            val lines = content.count { it == '\n' } + 1
            val bytes = content.toByteArray(Charsets.UTF_8).size
            "  ${formatByteSize(bytes).padStart(8)}  ${lines.toString().padStart(4)}L  $path"
        }
        return TerminalCommandExecution(
            emittedLogs = listOf(
                sysLog(
                    tag = "LS",
                    message = "${matching.size} file(s):\n$listing",
                    source = "shell"
                )
            )
        )
    }

    private fun handleTreeCommand(projectFiles: Map<String, String>): TerminalCommandExecution {
        if (projectFiles.isEmpty()) {
            return TerminalCommandExecution(
                emittedLogs = listOf(sysLog(tag = "TREE", level = ConsoleLogLevel.WARNING, message = "(empty workspace)", source = "shell"))
            )
        }
        val sortedPaths = projectFiles.keys.sortedBy { it.lowercase(Locale.US) }
        val lines = sortedPaths.mapIndexed { idx, path ->
            val connector = if (idx == sortedPaths.lastIndex) "└── " else "├── "
            "$connector$path"
        }
        return TerminalCommandExecution(
            emittedLogs = listOf(
                sysLog(
                    tag = "TREE",
                    message = "workspace/\n${lines.joinToString("\n")}",
                    source = "shell"
                )
            )
        )
    }

    private fun handleReadFileCommand(
        mode: String,
        args: List<String>,
        projectFiles: Map<String, String>
    ): TerminalCommandExecution {
        val targetArg = args.firstOrNull { !it.startsWith("-") }
        if (targetArg.isNullOrBlank()) {
            return TerminalCommandExecution(
                emittedLogs = listOf(
                    sysLog(tag = mode.uppercase(Locale.US), level = ConsoleLogLevel.WARNING, message = "Usage: $mode <file-path>", source = "shell")
                )
            )
        }
        val match = resolveProjectFile(targetArg, projectFiles)
        if (match == null) {
            return TerminalCommandExecution(
                emittedLogs = listOf(
                    TerminalLogEntry(
                        type = TerminalLogType.ERROR,
                        level = ConsoleLogLevel.ERROR,
                        tag = mode.uppercase(Locale.US),
                        message = "$mode: $targetArg: No such file in workspace",
                        source = "shell"
                    )
                )
            )
        }
        val (path, content) = match
        val allLines = content.lines()
        val slice = when (mode) {
            "head" -> allLines.take(20)
            "tail" -> allLines.takeLast(20)
            else -> allLines.take(80)
        }
        val startLineNo = if (mode == "tail") (allLines.size - slice.size + 1).coerceAtLeast(1) else 1
        val numbered = slice.mapIndexed { idx, line ->
            "${(startLineNo + idx).toString().padStart(4)} | $line"
        }.joinToString("\n")
        val truncatedNote = if (mode == "cat" && allLines.size > 80) "\n... (${allLines.size - 80} more lines)" else ""
        return TerminalCommandExecution(
            emittedLogs = listOf(
                TerminalLogEntry(
                    type = TerminalLogType.EXECUTION,
                    level = ConsoleLogLevel.LOG,
                    tag = mode.uppercase(Locale.US),
                    message = "$path (${allLines.size} lines)",
                    details = numbered + truncatedNote,
                    source = path,
                    lineNumber = startLineNo
                )
            )
        )
    }

    private fun handleGrepCommand(
        args: List<String>,
        projectFiles: Map<String, String>
    ): TerminalCommandExecution {
        val pattern = args.firstOrNull().orEmpty()
        if (pattern.isBlank()) {
            return TerminalCommandExecution(
                emittedLogs = listOf(
                    sysLog(tag = "GREP", level = ConsoleLogLevel.WARNING, message = "Usage: grep <pattern> [file-filter]", source = "shell")
                )
            )
        }
        val fileFilter = args.getOrNull(1)
        val matches = mutableListOf<TerminalLogEntry>()
        projectFiles.entries
            .filter { (path, _) -> fileFilter.isNullOrBlank() || path.contains(fileFilter, ignoreCase = true) }
            .sortedBy { it.key.lowercase(Locale.US) }
            .forEach { (path, content) ->
                content.lines().forEachIndexed { idx, line ->
                    if (line.contains(pattern, ignoreCase = true) && matches.size < 25) {
                        matches.add(
                            TerminalLogEntry(
                                type = TerminalLogType.EXECUTION,
                                level = ConsoleLogLevel.LOG,
                                tag = "MATCH",
                                message = line.trim().take(160),
                                source = path,
                                lineNumber = idx + 1
                            )
                        )
                    }
                }
            }
        return if (matches.isEmpty()) {
            TerminalCommandExecution(
                emittedLogs = listOf(
                    sysLog(tag = "GREP", message = "No matches for '$pattern' across ${projectFiles.size} file(s).", source = "shell")
                )
            )
        } else {
            TerminalCommandExecution(
                emittedLogs = listOf(
                    sysLog(tag = "GREP", message = "Found ${matches.size}${if (matches.size == 25) "+" else ""} match(es) for '$pattern':", source = "shell")
                ) + matches
            )
        }
    }

    private fun handleFindCommand(
        query: String,
        projectFiles: Map<String, String>
    ): TerminalCommandExecution {
        if (query.isBlank()) return handleListFiles(null, projectFiles)
        val matches = projectFiles.keys.filter { it.contains(query, ignoreCase = true) }.sorted()
        return if (matches.isEmpty()) {
            TerminalCommandExecution(
                emittedLogs = listOf(sysLog(tag = "FIND", message = "No files matching '$query'.", source = "shell"))
            )
        } else {
            TerminalCommandExecution(
                emittedLogs = listOf(
                    sysLog(tag = "FIND", message = matches.joinToString("\n") { "  • $it" }, source = "shell")
                )
            )
        }
    }

    private fun handleWordCountCommand(
        fileArg: String?,
        projectFiles: Map<String, String>
    ): TerminalCommandExecution {
        val entries = if (!fileArg.isNullOrBlank()) {
            val resolved = resolveProjectFile(fileArg, projectFiles)
            if (resolved == null) {
                return TerminalCommandExecution(
                    emittedLogs = listOf(
                        TerminalLogEntry(
                            type = TerminalLogType.ERROR,
                            level = ConsoleLogLevel.ERROR,
                            tag = "WC",
                            message = "wc: $fileArg: No such file in workspace",
                            source = "shell"
                        )
                    )
                )
            }
            listOf(resolved.toPair())
        } else {
            projectFiles.entries.map { it.key to it.value }.sortedBy { it.first }
        }
        var totalLines = 0
        var totalWords = 0
        var totalChars = 0
        val rows = entries.map { (path, content) ->
            val lines = if (content.isEmpty()) 0 else content.count { it == '\n' } + 1
            val words = content.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
            val chars = content.length
            totalLines += lines
            totalWords += words
            totalChars += chars
            "  ${lines.toString().padStart(5)}  ${words.toString().padStart(6)}  ${chars.toString().padStart(7)}  $path"
        }
        val footer = if (entries.size > 1) {
            "\n  ${totalLines.toString().padStart(5)}  ${totalWords.toString().padStart(6)}  ${totalChars.toString().padStart(7)}  total"
        } else {
            ""
        }
        return TerminalCommandExecution(
            emittedLogs = listOf(
                sysLog(tag = "WC", message = "  lines   words    chars  file\n${rows.joinToString("\n")}$footer", source = "shell")
            )
        )
    }

    private fun resolveProjectFile(query: String, projectFiles: Map<String, String>): Map.Entry<String, String>? {
        return projectFiles.entries.firstOrNull { it.key.equals(query, ignoreCase = true) }
            ?: projectFiles.entries.firstOrNull { it.key.endsWith("/$query", ignoreCase = true) }
            ?: projectFiles.entries.firstOrNull { it.key.contains(query, ignoreCase = true) }
    }

    private fun tokenizeCommand(input: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var quoteChar: Char? = null
        for (ch in input) {
            when {
                quoteChar != null && ch == quoteChar -> quoteChar = null
                quoteChar == null && (ch == '"' || ch == '\'') -> quoteChar = ch
                quoteChar == null && ch.isWhitespace() -> {
                    if (current.isNotEmpty()) {
                        result.add(current.toString())
                        current.clear()
                    }
                }
                else -> current.append(ch)
            }
        }
        if (current.isNotEmpty()) result.add(current.toString())
        return result
    }

    private fun formatByteSize(bytes: Long): String = when {
        bytes < 1024L -> "${bytes}B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1fKB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2fMB", bytes / (1024.0 * 1024.0))
    }

    private fun formatByteSize(bytes: Int): String = formatByteSize(bytes.toLong())

    private fun sysLog(
        tag: String,
        message: String,
        level: ConsoleLogLevel = ConsoleLogLevel.LOG,
        source: String = "system"
    ) = TerminalLogEntry(
        type = TerminalLogType.SYSTEM,
        level = level,
        tag = tag,
        message = message,
        source = source
    )
}
