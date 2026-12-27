package com.example.apkgod.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

data class CloudUserProfile(
    val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null
)

data class CloudSession(
    val id: String = "",
    val userId: String = "",
    val localSessionId: Long = 0L,
    val title: String = "",
    val projectTargetType: String = ProjectTargetType.WEB_APP.id,
    val filesCount: Long = 0L
)

data class CloudMessage(
    val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val content: String = ""
)

data class CloudProjectFile(
    val id: String = "",
    val userId: String = "",
    val path: String = "",
    val content: String = ""
)

data class RestoredCloudWorkspace(
    val session: CloudSession,
    val messages: List<CloudMessage>,
    val files: Map<String, String>
)

class FirestoreWorkspaceRepository(
    db: Any?,
    auth: Any?
) {
    suspend fun upsertUserProfile(userId: String, displayName: String, email: String?, photoUrl: String?): Result<Unit> = Result.success(Unit)

    suspend fun saveSessionSnapshot(
        userId: String,
        sessionId: String,
        localSessionId: Long,
        title: String,
        targetType: ProjectTargetType,
        messages: List<Pair<String, String>>,
        files: Map<String, String>
    ): Result<Unit> = Result.success(Unit)

    fun streamUserSessions(userId: String): Flow<List<CloudSession>> = flowOf(emptyList())

    fun observeSessions(userId: String): Flow<List<CloudSession>> = flowOf(emptyList())

    suspend fun deleteCloudSession(userId: String, sessionId: String): Result<Unit> = Result.success(Unit)

    suspend fun deleteCloudSessionById(userId: String, sessionId: String): Result<Unit> = Result.success(Unit)

    suspend fun restoreSessionWorkspace(userId: String, sessionId: String): Result<RestoredCloudWorkspace> {
        return Result.failure(IllegalStateException("No cloud sessions in local-only mode"))
    }

    suspend fun loadCloudWorkspace(userId: String, sessionId: String): Result<RestoredCloudWorkspace> {
        return Result.failure(IllegalStateException("No cloud sessions in local-only mode"))
    }

    suspend fun syncSession(userId: String, localSessionId: Long, title: String, projectTargetType: ProjectTargetType, filesCount: Int): Result<Unit> = Result.success(Unit)

    suspend fun syncProjectFiles(userId: String, localSessionId: Long, files: Map<String, String>): Result<Unit> = Result.success(Unit)

    suspend fun syncMessage(userId: String, localSessionId: Long, localMessageId: Long, role: String, content: String): Result<Unit> = Result.success(Unit)
}
