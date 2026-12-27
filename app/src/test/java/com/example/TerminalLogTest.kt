package com.example

import com.example.apkgod.data.TerminalLogEntry
import com.example.apkgod.data.TerminalLogHelper
import com.example.apkgod.data.TerminalLogType
import com.example.apkgod.viewmodel.ConsoleLogLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalLogTest {

    private fun sampleLogs(): List<TerminalLogEntry> = listOf(
        TerminalLogEntry(
            id = 1L,
            timestamp = 1_700_000_000_000L,
            type = TerminalLogType.BUILD,
            level = ConsoleLogLevel.LOG,
            tag = "COMPILE",
            message = "Compiling Kotlin sources",
            source = "MainActivity.kt",
            lineNumber = 12
        ),
        TerminalLogEntry(
            id = 2L,
            timestamp = 1_700_000_001_000L,
            type = TerminalLogType.BUILD,
            level = ConsoleLogLevel.ERROR,
            tag = "COMPILE",
            message = "Unresolved reference: FooBar",
            details = "Check imports in MainActivity.kt",
            source = "MainActivity.kt",
            lineNumber = 28
        ),
        TerminalLogEntry(
            id = 3L,
            timestamp = 1_700_000_002_000L,
            type = TerminalLogType.AI,
            level = ConsoleLogLevel.TIP,
            tag = "AI",
            message = "AI response completed in 1420ms • Updated 2 file(s)",
            details = "Implemented Calculator UI",
            source = "gemini-2.5-flash"
        ),
        TerminalLogEntry(
            id = 4L,
            timestamp = 1_700_000_003_000L,
            type = TerminalLogType.ERROR,
            level = ConsoleLogLevel.ERROR,
            tag = "AI",
            message = "AI execution failed: timeout",
            source = "ai_assistant"
        ),
        TerminalLogEntry(
            id = 5L,
            timestamp = 1_700_000_004_000L,
            type = TerminalLogType.EXECUTION,
            level = ConsoleLogLevel.LOG,
            tag = "EXEC",
            message = "Counter incremented to 1",
            source = "script.js",
            lineNumber = 5
        )
    )

    @Test
    fun `filterLogs separates AI, BUILD, EXECUTION, and ERROR categories`() {
        val logs = sampleLogs()

        val all = TerminalLogHelper.filterLogs(logs, TerminalLogType.ALL)
        val build = TerminalLogHelper.filterLogs(logs, TerminalLogType.BUILD)
        val ai = TerminalLogHelper.filterLogs(logs, TerminalLogType.AI)
        val errors = TerminalLogHelper.filterLogs(logs, TerminalLogType.ERROR)
        val exec = TerminalLogHelper.filterLogs(logs, TerminalLogType.EXECUTION)

        assertEquals(5, all.size)
        assertEquals(2, build.size)
        assertEquals(1, ai.size)
        assertEquals("AI", ai.first().tag)
        // ERROR tab matches both explicit TerminalLogType.ERROR and ConsoleLogLevel.ERROR build errors
        assertEquals(2, errors.size)
        assertEquals(1, exec.size)
    }

    @Test
    fun `filterLogs matches search query across message, source, and details`() {
        val logs = sampleLogs()

        val byDetails = TerminalLogHelper.filterLogs(logs, TerminalLogType.ALL, "Calculator UI")
        val bySource = TerminalLogHelper.filterLogs(logs, TerminalLogType.ALL, "script.js")
        val byTag = TerminalLogHelper.filterLogs(logs, TerminalLogType.ERROR, "FooBar")

        assertEquals(1, byDetails.size)
        assertEquals(3L, byDetails.first().id)
        assertEquals(1, bySource.size)
        assertEquals(5L, bySource.first().id)
        assertEquals(1, byTag.size)
        assertEquals(2L, byTag.first().id)
    }

    @Test
    fun `countByType matches filterLogs sizes`() {
        val logs = sampleLogs()

        TerminalLogType.entries.forEach { category ->
            assertEquals(
                TerminalLogHelper.filterLogs(logs, category).size,
                TerminalLogHelper.countByType(logs, category)
            )
        }
    }

    @Test
    fun `isErrorEntry identifies both error type and error level`() {
        val buildErr = sampleLogs()[1]
        val aiSuccess = sampleLogs()[2]
        val aiErr = sampleLogs()[3]

        assertTrue(TerminalLogHelper.isErrorEntry(buildErr))
        assertFalse(TerminalLogHelper.isErrorEntry(aiSuccess))
        assertTrue(TerminalLogHelper.isErrorEntry(aiErr))
    }

    @Test
    fun `formatLogsForClipboard includes tag, source, line, message, and details`() {
        val formatted = TerminalLogHelper.formatLogsForClipboard(listOf(sampleLogs()[1], sampleLogs()[2]))

        assertTrue(formatted.contains("[BLD] COMPILE (MainActivity.kt:28): Unresolved reference: FooBar"))
        assertTrue(formatted.contains("Check imports in MainActivity.kt"))
        assertTrue(formatted.contains("[AI] AI (gemini-2.5-flash): AI response completed in 1420ms"))
        assertTrue(formatted.contains("Implemented Calculator UI"))
    }
}
