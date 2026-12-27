package com.example.apkgod.data

import com.example.apkgod.viewmodel.ConsoleLogLevel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TerminalLogType(val tag: String, val displayName: String) {
    ALL("ALL", "ALL"),
    BUILD("BLD", "BUILD"),
    ERROR("ERR", "ERROR"),
    AI("AI", "AI"),
    EXECUTION("EXEC", "EXECUTION"),
    NETWORK("NET", "NETWORK"),
    SYSTEM("SYS", "SYSTEM")
}

data class TerminalLogEntry(
    val id: Long = System.nanoTime(),
    val timestamp: Long = System.currentTimeMillis(),
    val type: TerminalLogType,
    val level: ConsoleLogLevel = ConsoleLogLevel.LOG,
    val tag: String = "APP",
    val message: String,
    val details: String? = null,
    val source: String? = null,
    val lineNumber: Int = 0
)

object TerminalLogHelper {
    private val clipboardTimeFormatter = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    fun isErrorEntry(entry: TerminalLogEntry): Boolean =
        entry.type == TerminalLogType.ERROR || entry.level == ConsoleLogLevel.ERROR

    fun matchesFilter(
        entry: TerminalLogEntry,
        selectedType: TerminalLogType,
        searchQuery: String = ""
    ): Boolean {
        val matchesType = when (selectedType) {
            TerminalLogType.ALL -> true
            TerminalLogType.ERROR -> isErrorEntry(entry)
            else -> entry.type == selectedType
        }
        if (!matchesType) return false
        if (searchQuery.isBlank()) return true
        return entry.message.contains(searchQuery, ignoreCase = true) ||
            entry.tag.contains(searchQuery, ignoreCase = true) ||
            (entry.source?.contains(searchQuery, ignoreCase = true) == true) ||
            (entry.details?.contains(searchQuery, ignoreCase = true) == true)
    }

    fun filterLogs(
        logs: List<TerminalLogEntry>,
        selectedType: TerminalLogType,
        searchQuery: String = ""
    ): List<TerminalLogEntry> = logs.filter { matchesFilter(it, selectedType, searchQuery) }

    fun countByType(logs: List<TerminalLogEntry>, type: TerminalLogType): Int =
        when (type) {
            TerminalLogType.ALL -> logs.size
            TerminalLogType.ERROR -> logs.count { isErrorEntry(it) }
            else -> logs.count { it.type == type }
        }

    fun formatLogsForClipboard(logs: List<TerminalLogEntry>): String =
        logs.joinToString("\n") { entry ->
            val time = synchronized(clipboardTimeFormatter) {
                clipboardTimeFormatter.format(Date(entry.timestamp))
            }
            val src = entry.source?.takeIf { it.isNotBlank() }?.let { s ->
                if (entry.lineNumber > 0) " ($s:${entry.lineNumber})" else " ($s)"
            }.orEmpty()
            "[$time] [${entry.type.tag}] ${entry.tag}$src: ${entry.message}" +
                (entry.details?.takeIf { it.isNotBlank() }?.let { "\n$it" } ?: "")
        }
}
