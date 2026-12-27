package com.example

import com.example.apkgod.data.AiRefactoringEngine
import com.example.apkgod.data.DiffLineKind
import com.example.apkgod.data.RefactorGoal
import com.example.apkgod.data.RefactorScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiRefactoringEngineTest {

    @Test
    fun `buildRefactorPrompt includes file path, scope, goal, and code snippet`() {
        val prompt = AiRefactoringEngine.buildRefactorPrompt(
            filePath = "MainActivity.kt",
            targetCode = "fun calculate() {\n    val sum = 1 + 2\n}",
            scope = RefactorScope.SELECTION,
            goal = RefactorGoal.OPTIMIZE_PERFORMANCE,
            customInstruction = "Use inline value class",
            fullFileContext = "package com.example\nfun calculate() {\n    val sum = 1 + 2\n}\n"
        )

        assertTrue(prompt.contains("MainActivity.kt"))
        assertTrue(prompt.contains(RefactorScope.SELECTION.label))
        assertTrue(prompt.contains("Performance"))
        assertTrue(prompt.contains("Use inline value class"))
        assertTrue(prompt.contains("val sum = 1 + 2"))
    }

    @Test
    fun `parseRefactorResponse correctly parses structured JSON proposal`() {
        val originalCode = """
            fun slowList(items: List<Int>): List<String> {
                val result = ArrayList<String>()
                for (i in 0 until items.size) {
                    result.add("Item: " + items[i].toString())
                }
                return result
            }
        """.trimIndent()

        val jsonResponse = """
            ```json
            {
              "explanation": "Optimized list transformation using map and String template to avoid manual indexing and allocations.",
              "keyImprovements": [
                "Used idiomatic items.map transform",
                "Eliminated manual index traversal and bounds lookups",
                "Reduced interim allocations"
              ],
              "optimizedCode": "fun slowList(items: List<Int>): List<String> = items.map { it.toString() }"
            }
            ```
        """.trimIndent()

        val proposal = AiRefactoringEngine.parseRefactorResponse(
            proposalId = 101L,
            rawResponse = jsonResponse,
            originalSnippet = originalCode,
            filePath = "Utils.kt",
            scope = RefactorScope.SELECTION,
            selectionStart = 10,
            selectionEnd = 150,
            goal = RefactorGoal.OPTIMIZE_PERFORMANCE,
            customInstruction = "",
            modelUsed = "gemini-2.5-flash",
            durationMs = 450L
        )

        assertNotNull(proposal)
        proposal!!
        assertEquals(101L, proposal.id)
        assertEquals("Utils.kt", proposal.filePath)
        assertEquals(RefactorGoal.OPTIMIZE_PERFORMANCE, proposal.goal)
        assertTrue(proposal.explanation.contains("Optimized list transformation"))
        assertEquals(3, proposal.keyImprovements.size)
        assertTrue(proposal.keyImprovements[0].contains("items.map"))
        assertEquals("fun slowList(items: List<Int>): List<String> = items.map { it.toString() }", proposal.optimizedSnippet)
        assertTrue(proposal.removedLines > 0)
        assertTrue(proposal.diffLines.any { it.kind == DiffLineKind.REMOVED })
        assertTrue(proposal.diffLines.any { it.kind == DiffLineKind.ADDED })
    }

    @Test
    fun `parseRefactorResponse handles fallback markdown code block without JSON wrapper`() {
        val original = "var x = 10\nvar y = 20"
        val markdownResponse = """
            Here is the optimized code:
            ```kotlin
            val x = 10
            val y = 20
            ```
        """.trimIndent()

        val proposal = AiRefactoringEngine.parseRefactorResponse(
            proposalId = 102L,
            rawResponse = markdownResponse,
            originalSnippet = original,
            filePath = "Variables.kt",
            scope = RefactorScope.SELECTION,
            goal = RefactorGoal.CLEAN_ARCHITECTURE,
            modelUsed = "deepseek-coder",
            durationMs = 320L
        )

        assertNotNull(proposal)
        proposal!!
        assertEquals("val x = 10\nval y = 20", proposal.optimizedSnippet)
        assertEquals(RefactorGoal.CLEAN_ARCHITECTURE, proposal.goal)
        assertTrue(proposal.diffLines.isNotEmpty())
    }

    @Test
    fun `parseRefactorResponse returns null for empty or invalid responses`() {
        val emptyProposal = AiRefactoringEngine.parseRefactorResponse(
            proposalId = 103L,
            rawResponse = "   ",
            originalSnippet = "fun main() {}",
            filePath = "Main.kt",
            scope = RefactorScope.CURRENT_FILE,
            goal = RefactorGoal.MODERNIZE_COMPOSE,
            modelUsed = "test-model",
            durationMs = 10L
        )
        assertNull(emptyProposal)
    }

    @Test
    fun `RefactorGoal entries contain correct titles and descriptions`() {
        val allGoals = RefactorGoal.entries
        assertEquals(6, allGoals.size)
        assertTrue(allGoals.any { it.id == "perf" && it.title == "Performance" })
        assertTrue(allGoals.any { it.id == "clean" && it.title == "Clean Code" })
        assertTrue(allGoals.any { it.id == "robust" && it.title == "Bug Proofing" })
        assertTrue(allGoals.any { it.id == "compose" && it.title == "Modern Compose" })
        assertTrue(allGoals.any { it.id == "docs" && it.title == "Docs & Types" })
        assertTrue(allGoals.any { it.id == "custom" && it.title == "Custom" })
    }
}
