package com.example.apkgod.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

enum class RefactorGoal(
    val id: String,
    val title: String,
    val description: String
) {
    OPTIMIZE_PERFORMANCE(
        id = "perf",
        title = "Performance",
        description = "Reduce allocations, optimize loops, cache heavy computations, and minimize recompositions."
    ),
    CLEAN_ARCHITECTURE(
        id = "clean",
        title = "Clean Code",
        description = "Improve readability, eliminate code duplication, extract helper functions, and enforce SRP."
    ),
    BUG_PROOFING(
        id = "robust",
        title = "Bug Proofing",
        description = "Harden null safety, handle edge cases and empty states, add bounds checks and error handling."
    ),
    MODERNIZE_COMPOSE(
        id = "compose",
        title = "Modern Compose",
        description = "Adopt remember & derivedStateOf, state hoisting, modern M3 APIs, and accessibility."
    ),
    ADD_DOCS(
        id = "docs",
        title = "Docs & Types",
        description = "Add informative KDoc / comments, explicit return types, and parameter documentation."
    ),
    CUSTOM(
        id = "custom",
        title = "Custom",
        description = "Apply specific refactoring instructions provided by you."
    )
}

enum class RefactorScope(val label: String) {
    SELECTION("Selected Code"),
    CURRENT_FILE("Full File")
}

data class RefactorProposal(
    val id: Long,
    val goal: RefactorGoal,
    val customInstruction: String,
    val filePath: String,
    val scope: RefactorScope,
    val selectionStart: Int = 0,
    val selectionEnd: Int = 0,
    val originalSnippet: String,
    val optimizedSnippet: String,
    val explanation: String,
    val keyImprovements: List<String>,
    val addedLines: Int,
    val removedLines: Int,
    val diffLines: List<DiffLine>,
    val modelUsed: String,
    val durationMs: Long
) {
    val totalChangedLines: Int get() = addedLines + removedLines
}

sealed interface AiRefactorUiState {
    data object Idle : AiRefactorUiState
    data class Analyzing(
        val goal: RefactorGoal,
        val filePath: String,
        val scope: RefactorScope,
        val targetPreview: String
    ) : AiRefactorUiState
    data class Ready(val proposal: RefactorProposal) : AiRefactorUiState
    data class Applied(
        val goal: RefactorGoal,
        val filePath: String,
        val summary: String
    ) : AiRefactorUiState
    data class Error(
        val message: String,
        val needsApiKey: Boolean = false
    ) : AiRefactorUiState
}

object AiRefactoringEngine {

    val REFACTOR_SYSTEM_PROMPT: String = """
        You are an expert mobile IDE AI code refactoring assistant specializing in Android Kotlin, Jetpack Compose, XML/Gradle, HTML, CSS, and JavaScript.
        Analyze the provided target code snippet or complete file and produce an optimized, cleaner, more robust, or modern implementation according to the requested refactoring goal.

        ALWAYS respond with a single valid JSON object matching:
        ```json
        {
          "explanation": "Clear 2-3 sentence overview of why and how the code was refactored.",
          "keyImprovements": [
            "Bullet point 1 detailing specific improvement",
            "Bullet point 2 detailing specific improvement",
            "Bullet point 3 detailing specific improvement"
          ],
          "optimizedCode": "Complete replacement code for the target snippet or file"
        }
        ```

        Rules:
        1. "optimizedCode" MUST contain the complete, valid, syntactically correct replacement for the requested target code—never truncate or omit lines with placeholder comments like "// rest of code remains unchanged".
        2. Preserve existing business logic and external contracts unless the goal explicitly requests restructuring.
        3. Follow modern Android/Kotlin/M3 best practices and idiomatic patterns.
        4. If refactoring a selection snippet, ensure the resulting code directly slots back into the original selection without introducing syntax errors or unmatched braces.
    """.trimIndent()

    fun buildRefactorPrompt(
        filePath: String,
        targetCode: String,
        scope: RefactorScope,
        goal: RefactorGoal,
        customInstruction: String = "",
        fullFileContext: String? = null
    ): String = buildString {
        appendLine("File: `$filePath`")
        appendLine("Refactoring Scope: ${scope.label}")
        appendLine("Refactoring Goal: ${goal.title} (${goal.description})")
        if (customInstruction.isNotBlank()) {
            appendLine("User Specific Instructions: $customInstruction")
        }
        appendLine()

        if (scope == RefactorScope.SELECTION && !fullFileContext.isNullOrBlank() && fullFileContext != targetCode) {
            appendLine("=== Surrounding File Context ===")
            appendLine("```")
            appendLine(fullFileContext.take(1500))
            if (fullFileContext.length > 1500) appendLine("// ... remaining context omitted for brevity")
            appendLine("```")
            appendLine()
        }

        appendLine("=== Target Code to Refactor (${targetCode.lines().size} lines) ===")
        appendLine("```")
        appendLine(targetCode)
        appendLine("```")
        appendLine()
        appendLine("Return your response as the JSON object specified in the system prompt with 'explanation', 'keyImprovements', and 'optimizedCode'.")
    }

    fun parseRefactorResponse(
        proposalId: Long,
        rawResponse: String,
        originalSnippet: String,
        filePath: String,
        scope: RefactorScope,
        selectionStart: Int = 0,
        selectionEnd: Int = 0,
        goal: RefactorGoal,
        customInstruction: String = "",
        modelUsed: String,
        durationMs: Long
    ): RefactorProposal? {
        val trimmed = rawResponse.trim()
        if (trimmed.isEmpty()) return null

        var parsedExplanation = ""
        val parsedImprovements = mutableListOf<String>()
        var parsedOptimizedCode = ""

        val jsonCandidate = extractJsonObject(trimmed)
        if (jsonCandidate.isNotBlank()) {
            runCatching {
                val root = AppJson.parseToJsonElement(jsonCandidate) as? JsonObject
                if (root != null) {
                    parsedExplanation = root.optCleanString("explanation").trim()
                    parsedOptimizedCode = root.optCleanString("optimizedCode").trim()

                    val improvementsArr = root["keyImprovements"] as? JsonArray
                    improvementsArr?.forEach { el ->
                        val text = when (el) {
                            is JsonPrimitive -> el.content.trim()
                            else -> el.toString().trim().trim('"')
                        }
                        if (text.isNotBlank()) {
                            parsedImprovements.add(text)
                        }
                    }
                }
            }
        }

        // Fallback: If JSON parsing didn't extract optimized code, check for markdown code blocks
        if (parsedOptimizedCode.isBlank()) {
            val codeBlockRegex = Regex("```(?:[a-zA-Z0-9_-]+)?\\s*\\n([\\s\\S]*?)```")
            val match = codeBlockRegex.find(trimmed)
            if (match != null) {
                parsedOptimizedCode = match.groupValues[1].trim()
                // Check if explanation was text outside code block
                val beforeBlock = trimmed.substring(0, match.range.first).trim()
                if (beforeBlock.isNotBlank() && parsedExplanation.isBlank()) {
                    parsedExplanation = beforeBlock.lines().filter { !it.startsWith("#") }.take(3).joinToString(" ")
                }
            }
        }

        if (parsedOptimizedCode.isBlank()) {
            return null
        }

        val (addedCount, removedCount, diffLines) = AiFixPatchEngine.computeCompactDiff(
            before = originalSnippet,
            after = parsedOptimizedCode
        )

        val finalExplanation = parsedExplanation.ifBlank {
            "Refactored code to improve ${goal.title.lowercase()} with idiomatic patterns and cleaner structure."
        }

        if (parsedImprovements.isEmpty()) {
            parsedImprovements.add("Optimized code structure and readability according to ${goal.title}")
            if (addedCount > 0 || removedCount > 0) {
                parsedImprovements.add("Applied changes: +$addedCount lines / -$removedCount lines")
            }
        }

        return RefactorProposal(
            id = proposalId,
            goal = goal,
            customInstruction = customInstruction,
            filePath = filePath,
            scope = scope,
            selectionStart = selectionStart,
            selectionEnd = selectionEnd,
            originalSnippet = originalSnippet,
            optimizedSnippet = parsedOptimizedCode,
            explanation = finalExplanation,
            keyImprovements = parsedImprovements,
            addedLines = addedCount,
            removedLines = removedCount,
            diffLines = diffLines,
            modelUsed = modelUsed,
            durationMs = durationMs
        )
    }

    private fun extractJsonObject(raw: String): String {
        val clean = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = clean.indexOf('{')
        val end = clean.lastIndexOf('}')
        return if (start != -1 && end > start) clean.substring(start, end + 1) else clean
    }
}
