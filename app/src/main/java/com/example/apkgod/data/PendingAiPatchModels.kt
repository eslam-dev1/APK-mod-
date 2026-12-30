package com.example.apkgod.data

enum class PendingFileStatus {
    ADDED,
    MODIFIED
}

data class PendingFileChange(
    val path: String,
    val status: PendingFileStatus,
    val afterContent: String,
    val addedLines: Int,
    val removedLines: Int,
    val diffLines: List<DiffLine>
)

data class PendingAiPatch(
    val title: String,
    val isFreshAppRequest: Boolean,
    val currentFilesSnapshot: Map<String, String>,
    val proposedFiles: Map<String, String>,
    val changes: List<PendingFileChange>
) {
    val totalAddedLines: Int get() = changes.sumOf { it.addedLines }
    val totalRemovedLines: Int get() = changes.sumOf { it.removedLines }
}

object PendingAiPatchBuilder {
    fun build(
        currentFiles: Map<String, String>,
        proposedFiles: Map<String, String>,
        isFreshAppRequest: Boolean,
        title: String
    ): PendingAiPatch? {
        if (proposedFiles.isEmpty()) return null
        val changes = proposedFiles.entries.mapNotNull { (path, after) ->
            val before = currentFiles[path]
            if (before != null && before == after) return@mapNotNull null
            val (added, removed, diffLines) = AiFixPatchEngine.computeCompactDiff(
                before = before,
                after = after,
                contextLines = 2,
                maxDisplayLines = 120
            )
            PendingFileChange(
                path = path,
                status = if (before == null) PendingFileStatus.ADDED else PendingFileStatus.MODIFIED,
                afterContent = after,
                addedLines = added,
                removedLines = removed,
                diffLines = diffLines
            )
        }.sortedWith(compareBy<PendingFileChange> { if (it.status == PendingFileStatus.MODIFIED) 0 else 1 }.thenBy { it.path.lowercase() })

        if (changes.isEmpty()) return null
        return PendingAiPatch(
            title = title,
            isFreshAppRequest = isFreshAppRequest,
            currentFilesSnapshot = currentFiles,
            proposedFiles = proposedFiles,
            changes = changes
        )
    }

    fun applySelection(
        patch: PendingAiPatch,
        selectedPaths: Set<String>
    ): Map<String, String> {
        val selectedChanges = patch.changes.filter { it.path in selectedPaths }
        if (selectedChanges.isEmpty()) return patch.currentFilesSnapshot
        val base = if (patch.isFreshAppRequest) {
            LinkedHashMap<String, String>()
        } else {
            LinkedHashMap(patch.currentFilesSnapshot)
        }
        selectedChanges.forEach { change ->
            base[change.path] = change.afterContent
        }
        return base
    }
}

data class WorkspaceCheckpoint(
    val id: Long,
    val versionNumber: Int,
    val title: String,
    val summary: String,
    val timestampMs: Long,
    val beforeFiles: Map<String, String>,
    val afterFiles: Map<String, String>,
    val patch: PendingAiPatch,
    val assistantMessageId: String? = null
)

object WorkspaceCheckpointManager {
    const val MAX_CHECKPOINTS = 25

    fun maxRetainedChars(): Long =
        if (DeviceMemoryProfile.isLowRamDevice) 2_000_000L else 6_000_000L

    fun record(
        existing: List<WorkspaceCheckpoint>,
        id: Long,
        title: String,
        summary: String,
        beforeFiles: Map<String, String>,
        afterFiles: Map<String, String>,
        patch: PendingAiPatch,
        assistantMessageId: String? = null,
        timestampMs: Long = System.currentTimeMillis(),
        maxTotalChars: Long = maxRetainedChars()
    ): Pair<WorkspaceCheckpoint, List<WorkspaceCheckpoint>> {
        val nextVersion = (existing.maxOfOrNull { it.versionNumber } ?: 0) + 1
        val checkpoint = WorkspaceCheckpoint(
            id = id,
            versionNumber = nextVersion,
            title = title.ifBlank { "Build v$nextVersion" },
            summary = summary,
            timestampMs = timestampMs,
            beforeFiles = LinkedHashMap(beforeFiles),
            afterFiles = LinkedHashMap(afterFiles),
            patch = patch,
            assistantMessageId = assistantMessageId
        )
        val combined = (existing + checkpoint).takeLast(MAX_CHECKPOINTS).toMutableList()
        var totalChars = combined.sumOf { estimateCheckpointChars(it) }
        while (combined.size > 1 && totalChars > maxTotalChars) {
            val evicted = combined.removeAt(0)
            totalChars -= estimateCheckpointChars(evicted)
        }
        return checkpoint to combined
    }

    private fun estimateCheckpointChars(checkpoint: WorkspaceCheckpoint): Long {
        var total = 0L
        checkpoint.beforeFiles.values.forEach { total += it.length }
        checkpoint.afterFiles.values.forEach { total += it.length }
        return total
    }

    fun findForMessage(
        checkpoints: List<WorkspaceCheckpoint>,
        messageId: String
    ): WorkspaceCheckpoint? =
        checkpoints.lastOrNull { it.assistantMessageId == messageId }
}

