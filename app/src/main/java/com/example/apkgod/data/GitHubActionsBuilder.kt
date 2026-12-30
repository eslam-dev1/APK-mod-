package com.example.apkgod.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Base64
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

/**
 * Result of a real GitHub Actions cloud APK build.
 */
data class GitHubCloudBuildResult(
    val success: Boolean,
    val apkBytes: ByteArray? = null,
    val verification: ApkVerificationResult? = null,
    val runUrl: String? = null,
    val commitSha: String? = null,
    val durationSeconds: Int = 0,
    val errorMessage: String? = null
)

/**
 * Real GitHub REST API client that pushes a generated Android project ZIP to a
 * repository via the Git Data API, triggers/polls `.github/workflows/build-apk.yml`,
 * downloads the resulting artifact ZIP, extracts the APK, and verifies it.
 *
 * Security notes:
 * - Tokens are passed per call and never logged or persisted in plaintext.
 * - Redirects follow GitHub's artifact download URL without forwarding the PAT
 *   to third-party storage hosts.
 */
object GitHubActionsBuilder {

    const val DEFAULT_API_BASE_URL = "https://api.github.com"
    const val WORKFLOW_FILE_NAME = "build-apk.yml"

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val REPO_SEGMENT_REGEX = Regex("^[A-Za-z0-9._-]+$")
    private val SAFE_BRANCH_REGEX = Regex("^[A-Za-z0-9._/-]+$")

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    private val artifactClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .build()
    }

    fun parseRepoSlug(rawInput: String): Pair<String, String>? {
        val cleaned = rawInput.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .removeSuffix(".git")
            .trim('/')
        val parts = cleaned.split('/').filter { it.isNotBlank() }
        if (parts.size != 2) return null
        val owner = parts[0]
        val repo = parts[1]
        if (!REPO_SEGMENT_REGEX.matches(owner) || !REPO_SEGMENT_REGEX.matches(repo)) return null
        if (owner == "." || owner == ".." || repo == "." || repo == "..") return null
        return owner to repo
    }

    fun extractApkFromArtifactZip(zipBytes: ByteArray): ByteArray? {
        if (zipBytes.isEmpty()) return null
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val name = entry.name.replace('\\', '/')
                if (!entry.isDirectory &&
                    !name.contains("..") &&
                    name.lowercase().endsWith(".apk")
                ) {
                    val out = ByteArrayOutputStream()
                    zis.copyTo(out)
                    val bytes = out.toByteArray()
                    if (bytes.isNotEmpty()) return bytes
                }
                zis.closeEntry()
            }
        }
        return null
    }

    internal fun unzipProjectEntries(projectZipBytes: ByteArray): List<Pair<String, ByteArray>> {
        val entries = mutableListOf<Pair<String, ByteArray>>()
        ZipInputStream(ByteArrayInputStream(projectZipBytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val rawName = entry.name.replace('\\', '/').trimStart('/')
                if (!entry.isDirectory &&
                    rawName.isNotBlank() &&
                    !rawName.startsWith("/") &&
                    !rawName.split('/').any { it == ".." }
                ) {
                    val out = ByteArrayOutputStream()
                    zis.copyTo(out)
                    entries.add(rawName to out.toByteArray())
                }
                zis.closeEntry()
            }
        }
        return entries
    }

    suspend fun runCloudBuild(
        repoInput: String,
        branchInput: String,
        token: String,
        projectZipBytes: ByteArray,
        apiBaseUrl: String = DEFAULT_API_BASE_URL,
        pollIntervalMs: Long = 5_000L,
        maxPollAttempts: Int = 90,
        onProgress: (phaseLabel: String, progress: Float) -> Unit = { _, _ -> },
        onLogLine: (line: String, isError: Boolean) -> Unit = { _, _ -> }
    ): GitHubCloudBuildResult = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        fun elapsedSec(): Int = ((System.currentTimeMillis() - startedAt) / 1000L).toInt().coerceAtLeast(1)

        val slug = parseRepoSlug(repoInput)
            ?: return@withContext GitHubCloudBuildResult(
                success = false,
                durationSeconds = elapsedSec(),
                errorMessage = "Enter a valid GitHub repository as owner/repo."
            )
        val (owner, repo) = slug
        val cleanToken = token.trim()
        if (cleanToken.isEmpty()) {
            return@withContext GitHubCloudBuildResult(
                success = false,
                durationSeconds = elapsedSec(),
                errorMessage = "Enter a GitHub Personal Access Token with repo and workflow permissions."
            )
        }
        val cleanBase = apiBaseUrl.trim().trimEnd('/')
        if (!cleanBase.startsWith("https://") && !cleanBase.startsWith("http://")) {
            return@withContext GitHubCloudBuildResult(
                success = false,
                durationSeconds = elapsedSec(),
                errorMessage = "Invalid GitHub API base URL."
            )
        }

        try {
            onProgress("Checking GitHub repository $owner/$repo...", 0.10f)
            onLogLine("> Connecting to GitHub repository: $owner/$repo", false)
            val repoObj = getJson("$cleanBase/repos/$owner/$repo", cleanToken)
            val branch = branchInput.trim().ifBlank {
                repoObj.optStr("default_branch").ifBlank { "main" }
            }
            if (!SAFE_BRANCH_REGEX.matches(branch) || branch.contains("..")) {
                throw IOException("Invalid branch name: $branch")
            }

            onProgress("Reading branch $branch HEAD...", 0.18f)
            val refObj = getJson("$cleanBase/repos/$owner/$repo/git/ref/heads/$branch", cleanToken)
            val baseCommitSha = (refObj["object"] as? JsonObject)?.optStr("sha").orEmpty()
            if (baseCommitSha.isBlank()) {
                throw IOException("Branch '$branch' has no commits yet. Initialize the repo with a README first.")
            }
            val commitObj = getJson("$cleanBase/repos/$owner/$repo/git/commits/$baseCommitSha", cleanToken)
            val baseTreeSha = (commitObj["tree"] as? JsonObject)?.optStr("sha").orEmpty()
            if (baseTreeSha.isBlank()) {
                throw IOException("Could not resolve base git tree for branch '$branch'.")
            }

            val projectEntries = unzipProjectEntries(projectZipBytes)
            if (projectEntries.isEmpty()) {
                throw IOException("Generated project ZIP contains no files.")
            }
            onProgress("Uploading ${projectEntries.size} project files to $owner/$repo...", 0.25f)
            onLogLine("> Uploading ${projectEntries.size} files to branch '$branch'...", false)

            val treeItems = buildJsonArray {
                projectEntries.forEachIndexed { idx, (path, bytes) ->
                    val b64 = Base64.getEncoder().encodeToString(bytes)
                    val blobReq = buildJsonObject {
                        put("content", b64)
                        put("encoding", "base64")
                    }
                    val blobResp = postJson("$cleanBase/repos/$owner/$repo/git/blobs", cleanToken, blobReq.toString())
                    val blobSha = blobResp.optStr("sha")
                    if (blobSha.isBlank()) {
                        throw IOException("Failed to create git blob for $path")
                    }
                    val mode = if (path == "gradlew" || path.endsWith(".sh")) "100755" else "100644"
                    add(
                        buildJsonObject {
                            put("path", path)
                            put("mode", mode)
                            put("type", "blob")
                            put("sha", blobSha)
                        }
                    )
                    if (idx == projectEntries.lastIndex || (idx + 1) % 5 == 0) {
                        val frac = 0.25f + (0.20f * (idx + 1).toFloat() / projectEntries.size.toFloat())
                        onProgress("Uploaded ${idx + 1}/${projectEntries.size} files...", frac)
                    }
                }
            }

            val treeBody = buildJsonObject {
                put("base_tree", baseTreeSha)
                put("tree", treeItems)
            }
            val newTree = postJson("$cleanBase/repos/$owner/$repo/git/trees", cleanToken, treeBody.toString())
            val newTreeSha = newTree.optStr("sha").ifBlank { throw IOException("Git tree creation failed.") }

            val newCommitBody = buildJsonObject {
                put("message", "Ai ApkBuild cloud APK build")
                put("tree", newTreeSha)
                put("parents", buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive(baseCommitSha)) })
            }
            val newCommit = postJson("$cleanBase/repos/$owner/$repo/git/commits", cleanToken, newCommitBody.toString())
            val newCommitSha = newCommit.optStr("sha").ifBlank { throw IOException("Git commit creation failed.") }

            val updateRefBody = buildJsonObject {
                put("sha", newCommitSha)
                put("force", false)
            }
            patchJson("$cleanBase/repos/$owner/$repo/git/refs/heads/$branch", cleanToken, updateRefBody.toString())
            onLogLine("> Committed ${newCommitSha.take(7)} to $owner/$repo@$branch", false)

            var dispatchedManually = false
            if (branch != "main" && branch != "master") {
                dispatchWorkflow(cleanBase, owner, repo, branch, cleanToken)
                dispatchedManually = true
                onLogLine("> Dispatched $WORKFLOW_FILE_NAME on branch '$branch'", false)
            }

            onProgress("Waiting for GitHub Actions runner...", 0.50f)
            onLogLine("> Polling GitHub Actions workflow status...", false)

            var matchedRunId: Long? = null
            var matchedRunUrl: String? = null
            var finalConclusion: String? = null

            for (attempt in 1..maxPollAttempts) {
                if (attempt == 3 && matchedRunId == null && !dispatchedManually) {
                    runCatching {
                        dispatchWorkflow(cleanBase, owner, repo, branch, cleanToken)
                        dispatchedManually = true
                        onLogLine("> Triggered $WORKFLOW_FILE_NAME via workflow_dispatch", false)
                    }
                }
                val runsObj = getJson(
                    "$cleanBase/repos/$owner/$repo/actions/runs?head_sha=$newCommitSha&per_page=5",
                    cleanToken
                )
                val runs = runsObj["workflow_runs"] as? JsonArray
                val runObj = runs?.firstOrNull()?.let { it as? JsonObject }
                if (runObj != null) {
                    matchedRunId = runObj.optStr("id").toLongOrNull()
                    matchedRunUrl = runObj.optStr("html_url").ifBlank { null }
                    val status = runObj.optStr("status").lowercase()
                    val conclusion = runObj.optStr("conclusion").lowercase()
                    onLogLine("  • Run #${matchedRunId ?: "?"}: $status${if (conclusion.isNotBlank()) " ($conclusion)" else ""}", false)
                    val p = when (status) {
                        "queued" -> 0.55f
                        "in_progress" -> (0.60f + (attempt.coerceAtMost(20) * 0.012f)).coerceAtMost(0.84f)
                        "completed" -> 0.86f
                        else -> 0.52f
                    }
                    onProgress("GitHub Actions: $status...", p)
                    if (status == "completed") {
                        finalConclusion = conclusion
                        break
                    }
                }
                delay(pollIntervalMs)
            }

            val runId = matchedRunId ?: throw IOException(
                "Timed out waiting for GitHub Actions run to start for commit ${newCommitSha.take(7)}."
            )
            if (finalConclusion == null) {
                throw IOException("Timed out waiting for GitHub Actions run #$runId to finish.")
            }
            if (finalConclusion != "success") {
                val urlSuffix = matchedRunUrl?.let { " Logs: $it" }.orEmpty()
                throw IOException("GitHub Actions build finished with '$finalConclusion'.$urlSuffix")
            }

            onProgress("Downloading APK artifact...", 0.88f)
            onLogLine("> Build succeeded on GitHub Actions. Downloading artifact...", false)
            val artifactsObj = getJson(
                "$cleanBase/repos/$owner/$repo/actions/runs/$runId/artifacts",
                cleanToken
            )
            val artifacts = artifactsObj["artifacts"] as? JsonArray
            val targetArtifact = artifacts
                ?.mapNotNull { it as? JsonObject }
                ?.firstOrNull { !it.optStr("expired").equals("true", ignoreCase = true) &&
                    (it.optStr("name").contains("apk", ignoreCase = true) || artifacts.size == 1)
                }
                ?: throw IOException("No APK artifact found on GitHub Actions run #$runId.")

            val artifactId = targetArtifact.optStr("id").toLongOrNull()
                ?: throw IOException("Invalid artifact ID returned by GitHub.")
            val artifactZipBytes = downloadArtifactZip(
                "$cleanBase/repos/$owner/$repo/actions/artifacts/$artifactId/zip",
                cleanToken
            )
            val apkBytes = extractApkFromArtifactZip(artifactZipBytes)
                ?: throw IOException("Downloaded artifact ZIP did not contain an .apk file.")

            onProgress("Verifying compiled APK...", 0.94f)
            val verification = ApkBuilder.verifyApkArchive(apkBytes)
            if (!verification.isValid) {
                throw IOException("Downloaded APK failed verification: ${verification.errorMessage ?: "invalid archive"}")
            }

            onLogLine("> Verified cloud APK (${apkBytes.size / 1024} KB, SHA-256 ${verification.sha256Short}).", false)
            GitHubCloudBuildResult(
                success = true,
                apkBytes = apkBytes,
                verification = verification,
                runUrl = matchedRunUrl,
                commitSha = newCommitSha,
                durationSeconds = elapsedSec()
            )
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            val safeMsg = (e.localizedMessage ?: "GitHub Actions cloud build failed.")
                .replace(cleanToken, "***")
            onLogLine("BUILD FAILED: $safeMsg", true)
            GitHubCloudBuildResult(
                success = false,
                durationSeconds = elapsedSec(),
                errorMessage = safeMsg
            )
        }
    }

    private fun dispatchWorkflow(baseUrl: String, owner: String, repo: String, branch: String, token: String) {
        val body = buildJsonObject { put("ref", branch) }.toString()
        val req = Request.Builder()
            .url("$baseUrl/repos/$owner/$repo/actions/workflows/$WORKFLOW_FILE_NAME/dispatches")
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .post(body.toRequestBody(JSON_MEDIA))
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful && resp.code != 204) {
                throw IOException("GitHub workflow_dispatch failed (HTTP ${resp.code}): ${resp.message}")
            }
        }
    }

    private fun getJson(url: String, token: String): JsonObject {
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .get()
            .build()
        return executeJson(req)
    }

    private fun postJson(url: String, token: String, body: String): JsonObject {
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .post(body.toRequestBody(JSON_MEDIA))
            .build()
        return executeJson(req)
    }

    private fun patchJson(url: String, token: String, body: String): JsonObject {
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .patch(body.toRequestBody(JSON_MEDIA))
            .build()
        return executeJson(req)
    }

    private fun executeJson(req: Request): JsonObject {
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val msg = runCatching {
                    AppJson.parseToJsonElement(raw).jsonObject["message"]?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IOException("GitHub API HTTP ${resp.code}: ${msg ?: resp.message}")
            }
            if (raw.isBlank()) return buildJsonObject {}
            return AppJson.parseToJsonElement(raw).jsonObject
        }
    }

    private fun downloadArtifactZip(url: String, token: String): ByteArray {
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.code in 300..399) {
                val location = resp.header("Location")
                    ?: throw IOException("GitHub artifact redirect missing Location header.")
                if (!location.startsWith("https://") && !location.startsWith("http://")) {
                    throw IOException("Refusing unsafe artifact redirect scheme.")
                }
                val dlReq = Request.Builder().url(location).get().build()
                artifactClient.newCall(dlReq).execute().use { dlResp ->
                    if (!dlResp.isSuccessful) {
                        throw IOException("Artifact download failed (HTTP ${dlResp.code}).")
                    }
                    return dlResp.body?.bytes() ?: throw IOException("Empty artifact payload.")
                }
            }
            if (!resp.isSuccessful) {
                throw IOException("GitHub artifact download failed (HTTP ${resp.code}).")
            }
            return resp.body?.bytes() ?: throw IOException("Empty artifact payload.")
        }
    }

    private fun JsonObject.optStr(key: String): String =
        (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull.orEmpty()
}
