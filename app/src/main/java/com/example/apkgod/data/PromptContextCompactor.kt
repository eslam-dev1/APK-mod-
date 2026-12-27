package com.example.apkgod.data

import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

object PromptContextCompactor {

    private const val DEFAULT_MAX_HISTORY_MESSAGES = 10
    private const val DEFAULT_MAX_HISTORY_CHARS = 6_000
    private const val DEFAULT_MAX_SNAPSHOT_CHARS = 12_000
    private const val TRUNCATION_NOTICE = "\n// ... [truncated to fit prompt token budget]"

    fun compactHistory(
        messages: List<Message>,
        maxMessages: Int = DEFAULT_MAX_HISTORY_MESSAGES,
        maxTotalChars: Int = DEFAULT_MAX_HISTORY_CHARS
    ): List<Message> {
        if (messages.isEmpty() || maxMessages <= 0 || maxTotalChars <= 0) return emptyList()

        val selected = mutableListOf<Message>()
        var usedChars = 0

        for (msg in messages.asReversed()) {
            if (selected.size >= maxMessages) break
            val raw = msg.text.trim()
            if (raw.isEmpty()) continue
            if (!msg.isUser && raw.startsWith("Error:", ignoreCase = true)) continue

            val compactedText = if (msg.isUser) {
                if (raw.length > 1_500) raw.take(1_460) + "..." else raw
            } else {
                compactAssistantMessage(raw)
            }

            if (usedChars + compactedText.length > maxTotalChars) {
                if (selected.isEmpty() && compactedText.isNotEmpty()) {
                    selected.add(0, msg.copy(text = compactedText.take(maxTotalChars)))
                }
                break
            }
            selected.add(0, msg.copy(text = compactedText))
            usedChars += compactedText.length
        }

        return selected
    }

    private fun compactAssistantMessage(rawText: String): String {
        val parsed = ProjectMessageParser.parse(rawText)
        if (parsed.isProject) {
            val fileList = parsed.files.joinToString(", ") { it.path }
            val summary = parsed.summary.trim().ifBlank { "Updated project files." }
            return if (fileList.isNotBlank()) {
                "$summary [Files updated: $fileList]"
            } else {
                summary
            }
        }
        return if (rawText.length > 1_000) {
            rawText.take(960) + "..."
        } else {
            rawText
        }
    }

    fun compactProjectFilesSnapshot(
        files: Map<String, String>,
        activeFilePath: String? = null,
        maxTotalChars: Int = DEFAULT_MAX_SNAPSHOT_CHARS
    ): String {
        if (files.isEmpty()) {
            return buildJsonObject { putJsonArray("files") {} }.toString()
        }

        val orderedEntries = files.entries.sortedWith(
            compareBy<Map.Entry<String, String>> { entry ->
                filePriority(entry.key, activeFilePath)
            }.thenBy { it.key }
        )

        var usedChars = 0
        val included = mutableListOf<Pair<String, String>>()
        val omitted = mutableListOf<String>()

        for ((path, content) in orderedEntries) {
            val remaining = maxTotalChars - usedChars
            if (remaining <= 200) {
                omitted.add(path)
                continue
            }
            if (content.length <= remaining) {
                included.add(path to content)
                usedChars += content.length + path.length + 32
            } else if (remaining >= 600) {
                val sliceLen = (remaining - TRUNCATION_NOTICE.length).coerceAtLeast(250)
                val truncated = content.take(sliceLen) + TRUNCATION_NOTICE
                included.add(path to truncated)
                usedChars = maxTotalChars
            } else {
                omitted.add(path)
            }
        }

        return buildJsonObject {
            putJsonArray("files") {
                included.forEach { (path, content) ->
                    addJsonObject {
                        put("path", path)
                        put("content", content)
                    }
                }
            }
            if (omitted.isNotEmpty()) {
                putJsonArray("omittedFiles") {
                    omitted.forEach { add(it) }
                }
            }
        }.toString()
    }

    private fun filePriority(path: String, activeFilePath: String?): Int {
        if (!activeFilePath.isNullOrBlank() && path == activeFilePath) return 0
        return when {
            path == "index.html" -> 1
            path == "style.css" -> 2
            path == "script.js" -> 3
            path.endsWith("MainActivity.kt") -> 4
            path.endsWith("AndroidManifest.xml") -> 5
            path.endsWith("build.gradle.kts") -> 6
            else -> 10
        }
    }
}
