package com.example.apkgod.data

data class ProjectFileInfo(
    val path: String,
    val lineCount: Int,
    val charCount: Int
)

data class ParsedChatMessage(
    val isProject: Boolean,
    val summary: String,
    val files: List<ProjectFileInfo>,
    val suggestions: List<String>,
    val rawText: String
)

object ProjectMessageParser {

    fun parse(
        rawContent: String,
        preferNativeAndroid: Boolean = false
    ): ParsedChatMessage {
        val clean = rawContent.trim()
        if (clean.isBlank()) {
            return ParsedChatMessage(
                isProject = false,
                summary = "",
                files = emptyList(),
                suggestions = emptyList(),
                rawText = ""
            )
        }

        val extracted = ProjectFileExtractor.extractDetailed(clean, preferNativeAndroid)
        if (extracted != null && extracted.files.isNotEmpty()) {
            val filesMap = extracted.files
            val fileInfos = filesMap.map { (path, content) ->
                ProjectFileInfo(
                    path = path,
                    lineCount = content.count { it == '\n' } + 1,
                    charCount = content.length
                )
            }
            val baseSummary = extracted.summary?.takeIf { it.isNotBlank() }
                ?: generateSmartSummary(filesMap)
            val summaryText = if (extracted.isTruncated) {
                "$baseSummary\n\nNote: The AI response was cut off before finishing all files. Recovered ${fileInfos.size} complete file(s)."
            } else {
                baseSummary
            }
            val suggestionsList = extracted.suggestions
                .ifEmpty { generateContextualSuggestions(filesMap) }
                .take(4)

            return ParsedChatMessage(
                isProject = true,
                summary = summaryText,
                files = fileInfos,
                suggestions = suggestionsList,
                rawText = clean
            )
        }

        val partialMeta = ProjectFileExtractor.extractPartialMetadata(clean)
        if (partialMeta.looksLikeProjectJson) {
            val baseSummary = partialMeta.summary?.takeIf { it.isNotBlank() }
                ?: "The AI response was cut off before completing the project files."
            val note = if (partialMeta.summary.isNullOrBlank()) {
                "Try sending the prompt again, switching to a faster/concise prompt, or increasing Max Tokens in Settings."
            } else {
                "$baseSummary\n\nNote: The response was cut off before any source files finished generating. Try again or ask for fewer files at once."
            }
            return ParsedChatMessage(
                isProject = false,
                summary = note,
                files = emptyList(),
                suggestions = partialMeta.suggestions.take(4),
                rawText = clean
            )
        }

        // Plain conversational message
        return ParsedChatMessage(
            isProject = false,
            summary = clean,
            files = emptyList(),
            suggestions = emptyList(),
            rawText = clean
        )
    }

    private fun generateSmartSummary(files: Map<String, String>): String {
        val html = files["index.html"] ?: files.values.firstOrNull { it.contains("<html", ignoreCase = true) }
        val title = if (html != null) {
            val titleMatch = Regex("<title>([^<]+)</title>", RegexOption.IGNORE_CASE).find(html)
            titleMatch?.groupValues?.get(1)?.trim()
        } else null

        val hasCss = files.keys.any { it.endsWith(".css", ignoreCase = true) }
        val hasJs = files.keys.any { it.endsWith(".js", ignoreCase = true) }
        val hasKotlin = files.keys.any { it.endsWith(".kt", ignoreCase = true) || it.endsWith(".java", ignoreCase = true) }

        return when {
            !title.isNullOrBlank() ->
                "Successfully created \"$title\" with updated project files, cohesive UI, and interactive logic ready to run."
            hasKotlin ->
                "Successfully built Native Android (Kotlin/Compose) project and Gradle configuration."
            hasCss && hasJs ->
                "Successfully built project files (HTML layout, CSS styling, and interactive JavaScript logic)."
            hasCss ->
                "Successfully generated app UI and visual styling."
            else ->
                "App files generated successfully and ready for live preview."
        }
    }

    private fun generateContextualSuggestions(files: Map<String, String>): List<String> {
        val isAndroid = files.keys.any { it.endsWith(".kt", ignoreCase = true) || it.endsWith(".java", ignoreCase = true) }
        if (isAndroid) {
            return listOf(
                "Add a Settings screen with Material 3 Dynamic Theme",
                "Add ViewModel and local data persistence",
                "Enhance Jetpack Compose transitions and animations",
                "Add unit tests and performance improvements"
            )
        }

        val html = files["index.html"].orEmpty().lowercase()
        val js = files["script.js"].orEmpty().lowercase()

        val list = mutableListOf<String>()

        if (!html.contains("dark") && !files.values.any { it.lowercase().contains("dark-theme") }) {
            list.add("Add a Dark / Light mode toggle button")
        }
        if (!js.contains("localstorage")) {
            list.add("Save notes and inputs in LocalStorage")
        }
        if (!html.contains("animation") && !files.values.any { it.lowercase().contains("keyframes") }) {
            list.add("Add smooth animations and transitions")
        }
        if (!html.contains("export") && !html.contains("download")) {
            list.add("Add an export or copy results button")
        }
        if (list.size < 4) {
            list.add("Optimize responsive layout for phones and tablets")
        }

        return list.take(4)
    }
}
