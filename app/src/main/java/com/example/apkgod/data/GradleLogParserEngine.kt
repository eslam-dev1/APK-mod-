package com.example.apkgod.data

import com.example.apkgod.viewmodel.ApkBuildLogLine
import com.example.apkgod.viewmodel.ApkBuildUiState
import com.example.apkgod.viewmodel.ConsoleLogLevel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class GradleLogCategory(val label: String, val tag: String) {
    ALL("All", "ALL"),
    TASK("Tasks", "TASK"),
    DEPENDENCY("Deps", "DEP"),
    ERROR("Errors", "ERR"),
    WARNING("Warnings", "WARN"),
    OUTPUT("Output", "OUT")
}

enum class GradleTaskStatus(val label: String) {
    RUNNING("RUNNING"),
    COMPLETED("DONE"),
    UP_TO_DATE("UP-TO-DATE"),
    FROM_CACHE("FROM-CACHE"),
    SKIPPED("SKIPPED"),
    FAILED("FAILED")
}

enum class DependencyEventStatus(val label: String) {
    DOWNLOADING("DOWNLOADING"),
    DOWNLOADED("DOWNLOADED"),
    CACHED("CACHED"),
    FAILED("FAILED")
}

data class GradleTaskRecord(
    val name: String,
    val status: GradleTaskStatus,
    val rawLine: String,
    val timestamp: Long,
    val detail: String? = null
)

data class GradleTaskLogSection(
    val id: String,
    val stepNumber: Int,
    val title: String,
    val status: GradleTaskStatus,
    val lines: List<GradleClassifiedLine>,
    val errorCount: Int,
    val warningCount: Int,
    val durationMs: Long?
)

data class GradleDependencyEvent(
    val key: String,
    val coordinate: String,
    val repository: String,
    val url: String,
    val sizeLabel: String?,
    val status: DependencyEventStatus,
    val timestamp: Long
)

data class GradleIssueRecord(
    val id: String,
    val severity: DiagnosticSeverity,
    val filePath: String?,
    val lineNumber: Int,
    val columnNumber: Int,
    val message: String,
    val rawLine: String,
    val timestamp: Long
)

data class GradleClassifiedLine(
    val entryId: Long,
    val timestamp: Long,
    val category: GradleLogCategory,
    val level: ConsoleLogLevel,
    val tag: String,
    val message: String,
    val source: String?,
    val lineNumber: Int
)

data class GradleBuildSnapshot(
    val tasks: List<GradleTaskRecord> = emptyList(),
    val taskSections: List<GradleTaskLogSection> = emptyList(),
    val dependencies: List<GradleDependencyEvent> = emptyList(),
    val declaredDependencies: List<String> = emptyList(),
    val errors: List<GradleIssueRecord> = emptyList(),
    val warnings: List<GradleIssueRecord> = emptyList(),
    val lines: List<GradleClassifiedLine> = emptyList(),
    val isBuildRunning: Boolean = false,
    val activeTask: String? = null,
    val buildProgress: Float? = null,
    val elapsedSeconds: Int? = null,
    val buildOutcome: String? = null
) {
    val completedTaskCount: Int
        get() = tasks.count {
            it.status == GradleTaskStatus.COMPLETED ||
                it.status == GradleTaskStatus.UP_TO_DATE ||
                it.status == GradleTaskStatus.FROM_CACHE ||
                it.status == GradleTaskStatus.SKIPPED
        }
    val failedTaskCount: Int
        get() = tasks.count { it.status == GradleTaskStatus.FAILED }
    val downloadingDependencyCount: Int
        get() = dependencies.count { it.status == DependencyEventStatus.DOWNLOADING }
}

object GradleLogParserEngine {

    private val TASK_REGEX = Regex("""^>?\s*Task\s+(:[A-Za-z0-9_.:-]+)(?:\s+(UP-TO-DATE|FROM-CACHE|NO-SOURCE|SKIPPED|FAILED))?(.*)$""")
    private val DOWNLOAD_URL_REGEX = Regex("""(?i)\b(downloading|download|downloaded|fetched|resolving|resolved|cached)\b.*?(https?://[^\s)>"]+)""")
    private val MAVEN_COORD_REGEX = Regex("""([a-zA-Z0-9_.-]+:[a-zA-Z0-9_.-]+:[0-9][a-zA-Z0-9_.+-]*)""")
    private val BYTE_SIZE_REGEX = Regex("""(?i)\b(\d+(?:\.\d+)?\s*(?:B|KB|MB|GB|KiB|MiB))\b""")
    private val KOTLIN_ISSUE_REGEX = Regex("""^([ew]):\s*(?:file://)?([^\s:]+):(\d+)(?::(\d+))?:\s*(.+)$""")
    private val GENERIC_FILE_ISSUE_REGEX = Regex("""^([A-Za-z0-9_./-]+\.(?:kt|kts|java|xml|gradle|html|js|ts|tsx|css)):(\d+)(?::(\d+))?:\s*(?:(error|warning):\s*)?(.+)$""", RegexOption.IGNORE_CASE)
    private val DECLARED_DEP_REGEX = Regex("""(?:implementation|api|compileOnly|runtimeOnly|testImplementation|androidTestImplementation|ksp|kapt)\s*\(?\s*["']([a-zA-Z0-9_.-]+:[a-zA-Z0-9_.-]+(?::[^"']+)?)["']""")
    private val TIME_FORMATTER = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    private val NON_BUILD_TAGS = setOf("AI", "AI_PARSE", "AI_FIX", "AI_CHAT", "PREVIEW")
    private val SOURCE_FILE_EXT_REGEX = Regex(
        """\.(?:kt|kts|java|xml|gradle|properties|toml|html|css|js|mjs|ts|tsx|jsx|json|pro)$""",
        RegexOption.IGNORE_CASE
    )

    private fun looksLikeSourceFilePath(source: String?): Boolean {
        val clean = source?.trim().orEmpty()
        if (clean.isBlank()) return false
        return clean.contains('/') || SOURCE_FILE_EXT_REGEX.containsMatchIn(clean)
    }

    private fun isBuildRelevant(entry: TerminalLogEntry): Boolean {
        if (entry.tag.uppercase(Locale.US) in NON_BUILD_TAGS) return false
        if (entry.type == TerminalLogType.BUILD || entry.type == TerminalLogType.ERROR) return true
        val msg = entry.message
        return entry.tag.equals("BUILD", ignoreCase = true) ||
            entry.tag.equals("GRADLE", ignoreCase = true) ||
            msg.contains("> Task :", ignoreCase = false) ||
            msg.contains("BUILD SUCCESSFUL", ignoreCase = true) ||
            msg.contains("BUILD FAILED", ignoreCase = true) ||
            msg.contains("FAILURE:", ignoreCase = true) ||
            DOWNLOAD_URL_REGEX.containsMatchIn(msg) ||
            KOTLIN_ISSUE_REGEX.containsMatchIn(msg.trim())
    }

    fun classifyLine(
        message: String,
        level: ConsoleLogLevel = ConsoleLogLevel.LOG,
        isError: Boolean = false
    ): GradleLogCategory {
        val trimmed = message.trim()
        return when {
            isError ||
                level == ConsoleLogLevel.ERROR ||
                trimmed.startsWith("e: ") ||
                trimmed.startsWith("FAILURE:", ignoreCase = true) ||
                trimmed.startsWith("BUILD FAILED", ignoreCase = true) ||
                trimmed.startsWith("ERROR:", ignoreCase = true) ||
                trimmed.contains("Execution failed for task", ignoreCase = true) ||
                trimmed.contains("Unresolved reference", ignoreCase = true) ||
                trimmed.contains("Compilation error", ignoreCase = true) -> GradleLogCategory.ERROR

            level == ConsoleLogLevel.WARNING ||
                trimmed.startsWith("w: ") ||
                trimmed.startsWith("warning:", ignoreCase = true) ||
                trimmed.contains("deprecated", ignoreCase = true) -> GradleLogCategory.WARNING

            trimmed.startsWith("> Task :") ||
                trimmed.startsWith("Task :") ||
                trimmed.contains("BUILD SUCCESSFUL", ignoreCase = true) -> GradleLogCategory.TASK

            DOWNLOAD_URL_REGEX.containsMatchIn(trimmed) ||
                trimmed.startsWith("Download ", ignoreCase = true) ||
                trimmed.startsWith("Downloading ", ignoreCase = true) ||
                trimmed.contains("Resolving dependencies", ignoreCase = true) ||
                trimmed.contains("Could not resolve", ignoreCase = true) ||
                trimmed.contains("Could not find", ignoreCase = true) -> GradleLogCategory.DEPENDENCY

            else -> GradleLogCategory.OUTPUT
        }
    }

    fun extractDeclaredDependencies(projectFiles: Map<String, String>): List<String> {
        val deps = linkedSetOf<String>()
        projectFiles.forEach { (path, content) ->
            val lower = path.lowercase(Locale.US)
            if (lower.endsWith("build.gradle.kts") || lower.endsWith("build.gradle")) {
                DECLARED_DEP_REGEX.findAll(content).forEach { match ->
                    match.groupValues.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let(deps::add)
                }
            }
        }
        return deps.toList()
    }

    fun parseLogs(
        logs: List<TerminalLogEntry>,
        projectFiles: Map<String, String> = emptyMap(),
        activeBuildState: ApkBuildUiState = ApkBuildUiState.Hidden,
        activeTaskName: String? = null,
        isCommandRunning: Boolean = false
    ): GradleBuildSnapshot {
        val relevantLogs = logs.filter { isBuildRelevant(it) }
        val taskMap = linkedMapOf<String, GradleTaskRecord>()
        val depMap = linkedMapOf<String, GradleDependencyEvent>()
        val errors = mutableListOf<GradleIssueRecord>()
        val warnings = mutableListOf<GradleIssueRecord>()
        val classified = mutableListOf<GradleClassifiedLine>()
        val seenIssueKeys = mutableSetOf<String>()

        var lastTaskKey: String? = null
        var buildOutcome: String? = null

        val sourceEntries = if (relevantLogs.isNotEmpty()) {
            relevantLogs
        } else {
            // Fall back to logs from active ApkBuildUiState if terminal buffer was cleared
            when (activeBuildState) {
                is ApkBuildUiState.BuildingRemote -> activeBuildState.logs.map {
                    TerminalLogEntry(
                        id = it.id,
                        timestamp = it.timestamp,
                        type = if (it.level == ConsoleLogLevel.ERROR) TerminalLogType.ERROR else TerminalLogType.BUILD,
                        level = it.level,
                        tag = "GRADLE",
                        message = it.text
                    )
                }
                is ApkBuildUiState.Error -> activeBuildState.logs.map {
                    TerminalLogEntry(
                        id = it.id,
                        timestamp = it.timestamp,
                        type = if (it.level == ConsoleLogLevel.ERROR) TerminalLogType.ERROR else TerminalLogType.BUILD,
                        level = it.level,
                        tag = "GRADLE",
                        message = it.text
                    )
                }
                is ApkBuildUiState.BuiltApk -> activeBuildState.logs.map {
                    TerminalLogEntry(
                        id = it.id,
                        timestamp = it.timestamp,
                        type = if (it.level == ConsoleLogLevel.ERROR) TerminalLogType.ERROR else TerminalLogType.BUILD,
                        level = it.level,
                        tag = "GRADLE",
                        message = it.text
                    )
                }
                else -> emptyList()
            }
        }

        val isRunning = isCommandRunning || activeBuildState is ApkBuildUiState.BuildingRemote

        sourceEntries.forEach { entry ->
            val trimmed = entry.message.trim()
            val isErr = TerminalLogHelper.isErrorEntry(entry)
            val category = classifyLine(trimmed, entry.level, isErr)
            classified.add(
                GradleClassifiedLine(
                    entryId = entry.id,
                    timestamp = entry.timestamp,
                    category = category,
                    level = entry.level,
                    tag = entry.tag,
                    message = entry.message,
                    source = entry.source,
                    lineNumber = entry.lineNumber
                )
            )

            // 1. Track Gradle tasks
            val taskMatch = TASK_REGEX.find(trimmed)
            if (taskMatch != null) {
                val taskName = taskMatch.groupValues[1]
                val flag = taskMatch.groupValues[2].uppercase(Locale.US)
                val suffix = taskMatch.groupValues[3].trim().takeIf { it.isNotEmpty() }

                // Mark previous running task completed when the next task begins
                val prevKey = lastTaskKey
                if (prevKey != null && prevKey != taskName) {
                    val prev = taskMap[prevKey]
                    if (prev != null && prev.status == GradleTaskStatus.RUNNING) {
                        taskMap[prevKey] = prev.copy(status = GradleTaskStatus.COMPLETED)
                    }
                }

                val status = when (flag) {
                    "UP-TO-DATE" -> GradleTaskStatus.UP_TO_DATE
                    "FROM-CACHE" -> GradleTaskStatus.FROM_CACHE
                    "NO-SOURCE", "SKIPPED" -> GradleTaskStatus.SKIPPED
                    "FAILED" -> GradleTaskStatus.FAILED
                    else -> if (isErr) GradleTaskStatus.FAILED else GradleTaskStatus.RUNNING
                }
                taskMap[taskName] = GradleTaskRecord(
                    name = taskName,
                    status = status,
                    rawLine = trimmed,
                    timestamp = entry.timestamp,
                    detail = suffix ?: taskMap[taskName]?.detail
                )
                lastTaskKey = taskName
            } else if (trimmed.contains("passed successfully", ignoreCase = true) && lastTaskKey != null) {
                lastTaskKey?.let { key ->
                    taskMap[key]?.let {
                        taskMap[key] = it.copy(status = GradleTaskStatus.COMPLETED, detail = trimmed)
                    }
                }
            } else if (trimmed.contains("Execution failed for task", ignoreCase = true)) {
                val failedTask = Regex("""'(:[A-Za-z0-9_.:-]+)'""").find(trimmed)?.groupValues?.getOrNull(1)
                if (failedTask != null) {
                    taskMap[failedTask] = GradleTaskRecord(
                        name = failedTask,
                        status = GradleTaskStatus.FAILED,
                        rawLine = trimmed,
                        timestamp = entry.timestamp,
                        detail = trimmed
                    )
                } else {
                    lastTaskKey?.let { key ->
                        taskMap[key]?.let {
                            taskMap[key] = it.copy(status = GradleTaskStatus.FAILED, detail = trimmed)
                        }
                    }
                }
            } else if (trimmed.startsWith("BUILD SUCCESSFUL", ignoreCase = true)) {
                buildOutcome = trimmed
                lastTaskKey?.let { key ->
                    val prev = taskMap[key]
                    if (prev != null && prev.status == GradleTaskStatus.RUNNING) {
                        taskMap[key] = prev.copy(status = GradleTaskStatus.COMPLETED)
                    }
                }
            } else if (trimmed.startsWith("BUILD FAILED", ignoreCase = true)) {
                buildOutcome = trimmed
                lastTaskKey?.let { key ->
                    val prev = taskMap[key]
                    if (prev != null && prev.status == GradleTaskStatus.RUNNING) {
                        taskMap[key] = prev.copy(status = GradleTaskStatus.FAILED)
                    }
                }
            }

            // 2. Track Dependency download/resolution events
            val urlMatch = DOWNLOAD_URL_REGEX.find(trimmed)
            val coordMatch = MAVEN_COORD_REGEX.find(trimmed)
            if (urlMatch != null ||
                trimmed.startsWith("Could not resolve ", ignoreCase = true) ||
                trimmed.startsWith("Could not find ", ignoreCase = true)
            ) {
                val verb = urlMatch?.groupValues?.getOrNull(1)?.lowercase(Locale.US).orEmpty()
                val url = urlMatch?.groupValues?.getOrNull(2).orEmpty()
                val sizeLabel = BYTE_SIZE_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
                val coordinate = coordMatch?.groupValues?.getOrNull(1)
                    ?: url.substringAfterLast('/').takeIf { it.isNotBlank() }
                    ?: trimmed.removePrefix("Could not resolve ").removePrefix("Could not find ").trim().take(60)
                val repository = if (url.isNotBlank()) {
                    url.substringAfter("://").substringBefore('/')
                } else {
                    "gradle-cache"
                }
                val depStatus = when {
                    isErr || trimmed.startsWith("Could not", ignoreCase = true) -> DependencyEventStatus.FAILED
                    verb == "cached" -> DependencyEventStatus.CACHED
                    verb == "downloaded" || verb == "fetched" || verb == "resolved" -> DependencyEventStatus.DOWNLOADED
                    isRunning -> DependencyEventStatus.DOWNLOADING
                    else -> DependencyEventStatus.DOWNLOADED
                }
                val key = coordinate.lowercase(Locale.US)
                val existing = depMap[key]
                depMap[key] = GradleDependencyEvent(
                    key = key,
                    coordinate = coordinate,
                    repository = repository,
                    url = url.ifBlank { existing?.url.orEmpty() },
                    sizeLabel = sizeLabel ?: existing?.sizeLabel,
                    status = depStatus,
                    timestamp = entry.timestamp
                )
            }

            // 3. Track Compilation Errors & Warnings
            val kotlinMatch = KOTLIN_ISSUE_REGEX.find(trimmed)
            val genericMatch = if (kotlinMatch == null) GENERIC_FILE_ISSUE_REGEX.find(trimmed) else null

            if (kotlinMatch != null) {
                val sev = if (kotlinMatch.groupValues[1].equals("e", ignoreCase = true)) {
                    DiagnosticSeverity.ERROR
                } else {
                    DiagnosticSeverity.WARNING
                }
                val file = kotlinMatch.groupValues[2].trim()
                val lineNo = kotlinMatch.groupValues[3].toIntOrNull() ?: 0
                val colNo = kotlinMatch.groupValues[4].toIntOrNull() ?: 0
                val msg = kotlinMatch.groupValues[5].trim()
                val dedupeKey = "${sev.name}:$file:$lineNo:$msg"
                if (seenIssueKeys.add(dedupeKey)) {
                    val issue = GradleIssueRecord(
                        id = "${entry.id}:$dedupeKey",
                        severity = sev,
                        filePath = file,
                        lineNumber = lineNo,
                        columnNumber = colNo,
                        message = msg,
                        rawLine = trimmed,
                        timestamp = entry.timestamp
                    )
                    if (sev == DiagnosticSeverity.ERROR) errors.add(issue) else warnings.add(issue)
                }
            } else if (genericMatch != null && (isErr || category == GradleLogCategory.ERROR || category == GradleLogCategory.WARNING)) {
                val file = genericMatch.groupValues[1].trim()
                val lineNo = genericMatch.groupValues[2].toIntOrNull() ?: 0
                val colNo = genericMatch.groupValues[3].toIntOrNull() ?: 0
                val explicitSev = genericMatch.groupValues[4].lowercase(Locale.US)
                val msg = genericMatch.groupValues[5].trim()
                val sev = when {
                    explicitSev == "warning" || category == GradleLogCategory.WARNING -> DiagnosticSeverity.WARNING
                    else -> DiagnosticSeverity.ERROR
                }
                val dedupeKey = "${sev.name}:$file:$lineNo:$msg"
                if (seenIssueKeys.add(dedupeKey)) {
                    val issue = GradleIssueRecord(
                        id = "${entry.id}:$dedupeKey",
                        severity = sev,
                        filePath = file,
                        lineNumber = lineNo,
                        columnNumber = colNo,
                        message = msg,
                        rawLine = trimmed,
                        timestamp = entry.timestamp
                    )
                    if (sev == DiagnosticSeverity.ERROR) errors.add(issue) else warnings.add(issue)
                }
            } else if (category == GradleLogCategory.ERROR && trimmed.isNotBlank()) {
                val dedupeKey = "ERR:${entry.source.orEmpty()}:${entry.lineNumber}:$trimmed"
                if (seenIssueKeys.add(dedupeKey)) {
                    errors.add(
                        GradleIssueRecord(
                            id = "${entry.id}:$dedupeKey",
                            severity = DiagnosticSeverity.ERROR,
                            filePath = entry.source?.takeIf { looksLikeSourceFilePath(it) },
                            lineNumber = entry.lineNumber,
                            columnNumber = 0,
                            message = trimmed,
                            rawLine = trimmed,
                            timestamp = entry.timestamp
                        )
                    )
                }
            } else if (category == GradleLogCategory.WARNING && trimmed.isNotBlank()) {
                val dedupeKey = "WARN:${entry.source.orEmpty()}:${entry.lineNumber}:$trimmed"
                if (seenIssueKeys.add(dedupeKey)) {
                    warnings.add(
                        GradleIssueRecord(
                            id = "${entry.id}:$dedupeKey",
                            severity = DiagnosticSeverity.WARNING,
                            filePath = entry.source?.takeIf { looksLikeSourceFilePath(it) },
                            lineNumber = entry.lineNumber,
                            columnNumber = 0,
                            message = trimmed,
                            rawLine = trimmed,
                            timestamp = entry.timestamp
                        )
                    )
                }
            }
        }

        // If build is not running anymore and there was no explicit failure, close lingering RUNNING tasks
        if (!isRunning) {
            val closedStatus = if (buildOutcome?.contains("FAILED", ignoreCase = true) == true || errors.isNotEmpty()) {
                GradleTaskStatus.FAILED
            } else {
                GradleTaskStatus.COMPLETED
            }
            taskMap.keys.toList().forEach { key ->
                val item = taskMap[key]
                if (item != null && item.status == GradleTaskStatus.RUNNING) {
                    taskMap[key] = item.copy(status = closedStatus)
                }
            }
        }

        val currentActiveTask = when {
            activeBuildState is ApkBuildUiState.BuildingRemote -> activeBuildState.statusText
            !activeTaskName.isNullOrBlank() -> activeTaskName
            isRunning -> taskMap.values.lastOrNull { it.status == GradleTaskStatus.RUNNING }?.name
            else -> null
        }

        val buildProgress = (activeBuildState as? ApkBuildUiState.BuildingRemote)?.progress
        val elapsedSeconds = (activeBuildState as? ApkBuildUiState.BuildingRemote)?.elapsedSeconds

        val taskSections = buildTaskSectionsFromClassified(
            lines = classified,
            isBuildRunning = isRunning,
            hasBuildFailed = buildOutcome?.contains("FAILED", ignoreCase = true) == true || errors.isNotEmpty()
        )

        return GradleBuildSnapshot(
            tasks = taskMap.values.toList(),
            taskSections = taskSections,
            dependencies = depMap.values.toList(),
            declaredDependencies = extractDeclaredDependencies(projectFiles),
            errors = errors,
            warnings = warnings,
            lines = classified,
            isBuildRunning = isRunning,
            activeTask = currentActiveTask,
            buildProgress = buildProgress,
            elapsedSeconds = elapsedSeconds,
            buildOutcome = buildOutcome
        )
    }

    fun buildTaskSectionsFromApkLogs(
        logs: List<ApkBuildLogLine>,
        isBuildRunning: Boolean = false,
        isError: Boolean = false
    ): List<GradleTaskLogSection> {
        val classified = logs.map { line ->
            val category = classifyLine(
                message = line.text,
                level = line.level,
                isError = line.level == ConsoleLogLevel.ERROR
            )
            GradleClassifiedLine(
                entryId = line.id,
                timestamp = line.timestamp,
                category = category,
                level = line.level,
                tag = "GRADLE",
                message = line.text,
                source = null,
                lineNumber = 0
            )
        }
        return buildTaskSectionsFromClassified(
            lines = classified,
            isBuildRunning = isBuildRunning,
            hasBuildFailed = isError
        )
    }

    fun buildTaskSectionsFromClassified(
        lines: List<GradleClassifiedLine>,
        isBuildRunning: Boolean = false,
        hasBuildFailed: Boolean = false
    ): List<GradleTaskLogSection> {
        if (lines.isEmpty()) return emptyList()

        data class MutableSection(
            val id: String,
            val stepNumber: Int,
            val title: String,
            var status: GradleTaskStatus,
            val lines: MutableList<GradleClassifiedLine> = mutableListOf(),
            var errorCount: Int = 0,
            var warningCount: Int = 0
        )

        val sections = mutableListOf<MutableSection>()
        var current: MutableSection? = null

        lines.forEach { line ->
            val trimmed = line.message.trim()
            val taskMatch = TASK_REGEX.find(trimmed)
            if (taskMatch != null) {
                current?.let { prev ->
                    if (prev.status == GradleTaskStatus.RUNNING) {
                        prev.status = GradleTaskStatus.COMPLETED
                    }
                }
                val taskName = taskMatch.groupValues[1]
                val flag = taskMatch.groupValues[2].uppercase(Locale.US)
                val status = when (flag) {
                    "UP-TO-DATE" -> GradleTaskStatus.UP_TO_DATE
                    "FROM-CACHE" -> GradleTaskStatus.FROM_CACHE
                    "NO-SOURCE", "SKIPPED" -> GradleTaskStatus.SKIPPED
                    "FAILED" -> GradleTaskStatus.FAILED
                    else -> if (line.category == GradleLogCategory.ERROR) GradleTaskStatus.FAILED else GradleTaskStatus.RUNNING
                }
                val stepNo = sections.size + 1
                current = MutableSection(
                    id = "step_${stepNo}_$taskName",
                    stepNumber = stepNo,
                    title = taskName,
                    status = status
                ).also { sections.add(it) }
            } else if (current == null) {
                val stepNo = sections.size + 1
                current = MutableSection(
                    id = "step_${stepNo}_setup",
                    stepNumber = stepNo,
                    title = "Setup & Configuration",
                    status = GradleTaskStatus.RUNNING
                ).also { sections.add(it) }
            }

            val target = current!!
            target.lines.add(line)
            if (line.category == GradleLogCategory.ERROR) {
                target.errorCount += 1
            } else if (line.category == GradleLogCategory.WARNING) {
                target.warningCount += 1
            }

            if (trimmed.contains("Execution failed for task", ignoreCase = true)) {
                val failedTaskName = Regex("""'(:[A-Za-z0-9_.:-]+)'""").find(trimmed)?.groupValues?.getOrNull(1)
                val matchSection = failedTaskName?.let { name -> sections.lastOrNull { it.title == name } }
                (matchSection ?: target).status = GradleTaskStatus.FAILED
            } else if (trimmed.startsWith("BUILD FAILED", ignoreCase = true)) {
                if (target.status == GradleTaskStatus.RUNNING) {
                    target.status = GradleTaskStatus.FAILED
                }
            } else if (trimmed.startsWith("BUILD SUCCESSFUL", ignoreCase = true)) {
                if (target.status == GradleTaskStatus.RUNNING) {
                    target.status = GradleTaskStatus.COMPLETED
                }
            }
        }

        if (!isBuildRunning) {
            val closedStatus = if (hasBuildFailed) GradleTaskStatus.FAILED else GradleTaskStatus.COMPLETED
            sections.forEachIndexed { index, sec ->
                if (sec.status == GradleTaskStatus.RUNNING) {
                    sec.status = if (index == sections.lastIndex && (hasBuildFailed || sec.errorCount > 0)) {
                        closedStatus
                    } else if (sec.errorCount > 0 && hasBuildFailed) {
                        GradleTaskStatus.FAILED
                    } else {
                        GradleTaskStatus.COMPLETED
                    }
                }
            }
        }

        return sections.map { sec ->
            val firstTs = sec.lines.firstOrNull()?.timestamp ?: 0L
            val lastTs = sec.lines.lastOrNull()?.timestamp ?: firstTs
            val durationMs = if (sec.status != GradleTaskStatus.RUNNING && lastTs > firstTs) {
                lastTs - firstTs
            } else {
                null
            }
            GradleTaskLogSection(
                id = sec.id,
                stepNumber = sec.stepNumber,
                title = sec.title,
                status = sec.status,
                lines = sec.lines.toList(),
                errorCount = sec.errorCount,
                warningCount = sec.warningCount,
                durationMs = durationMs
            )
        }
    }

    fun filterLines(
        lines: List<GradleClassifiedLine>,
        category: GradleLogCategory,
        query: String
    ): List<GradleClassifiedLine> {
        val cleanQuery = query.trim()
        return lines.filter { line ->
            val matchesCat = category == GradleLogCategory.ALL || line.category == category
            if (!matchesCat) return@filter false
            if (cleanQuery.isEmpty()) return@filter true
            line.message.contains(cleanQuery, ignoreCase = true) ||
                line.tag.contains(cleanQuery, ignoreCase = true) ||
                (line.source?.contains(cleanQuery, ignoreCase = true) == true)
        }
    }

    fun formatBuildReport(snapshot: GradleBuildSnapshot): String = buildString {
        appendLine("=== Gradle Build Console Report ===")
        appendLine("Outcome: ${snapshot.buildOutcome ?: if (snapshot.isBuildRunning) "RUNNING" else "IDLE"}")
        appendLine("Tasks: ${snapshot.completedTaskCount}/${snapshot.tasks.size} completed (${snapshot.failedTaskCount} failed)")
        appendLine("Dependencies: ${snapshot.dependencies.size} download events | ${snapshot.declaredDependencies.size} declared")
        appendLine("Errors: ${snapshot.errors.size} | Warnings: ${snapshot.warnings.size}")
        if (snapshot.errors.isNotEmpty()) {
            appendLine()
            appendLine("--- Errors ---")
            snapshot.errors.forEach { err ->
                val loc = err.filePath?.let { "$it:${err.lineNumber}: " }.orEmpty()
                appendLine("e: $loc${err.message}")
            }
        }
        appendLine()
        appendLine("--- Log Stream ---")
        snapshot.lines.forEach { line ->
            val ts = synchronized(TIME_FORMATTER) { TIME_FORMATTER.format(Date(line.timestamp)) }
            appendLine("[$ts] [${line.category.tag}] ${line.message}")
        }
    }
}
