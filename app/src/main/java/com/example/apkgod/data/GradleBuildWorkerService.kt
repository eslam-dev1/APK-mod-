package com.example.apkgod.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object GradleBuildWorkerService {

    data class BuildTaskResult(
        val success: Boolean,
        val apkBytes: ByteArray?,
        val verification: ApkVerificationResult?,
        val durationSeconds: Int,
        val errorMessage: String? = null
    )

    suspend fun executeBuildPipeline(
        context: Context? = null,
        projectFiles: Map<String, String>,
        appTitle: String,
        applicationId: String,
        serverUrl: String? = null,
        buildType: String = "debug",
        signingConfig: SigningProguardConfig? = null,
        onProgress: (phaseLabel: String, progress: Float) -> Unit = { _, _ -> },
        onLogLine: (line: String, isError: Boolean) -> Unit = { _, _ -> }
    ): BuildTaskResult = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        val isNative = ApkBuilder.isNativeAndroidProject(projectFiles)
        val safePkg = ApkBuilder.sanitizePackageId(applicationId, isNative)
        val cleanServerUrl = serverUrl?.trim().orEmpty()
        val normalizedBuildType = if (buildType.equals("release", ignoreCase = true)) "release" else "debug"
        val gradleTask = if (normalizedBuildType == "release") ":app:assembleRelease" else ":app:assembleDebug"

        try {
            // Task 1: :app:lintCheck (real static validation)
            onProgress("Running :app:lintCheck (static syntax validation)…", 0.15f)
            onLogLine("> Task :app:lintCheck", false)
            val diagnostics = CodeDiagnosticsEngine.analyzeProject(projectFiles)
            val errorCount = diagnostics.count { it.severity == DiagnosticSeverity.ERROR }
            val warnCount = diagnostics.count { it.severity == DiagnosticSeverity.WARNING }

            diagnostics.take(8).forEach { diag ->
                val prefix = if (diag.severity == DiagnosticSeverity.ERROR) "e: " else "w: "
                onLogLine("$prefix${diag.filePath}:${diag.lineNumber}: ${diag.message}", diag.severity == DiagnosticSeverity.ERROR)
            }
            if (errorCount > 0) {
                onLogLine("> :app:lintCheck reported $errorCount errors, $warnCount warnings.", true)
            } else {
                onLogLine("> :app:lintCheck passed ($warnCount warnings).", false)
            }

            // Task 2: :app:generateProjectGraph (real Android Studio ZIP packaging)
            onProgress("Packaging Android Gradle workspace archive…", 0.35f)
            onLogLine("> Task :app:generateProjectGraph", false)
            onLogLine("  + Configuring rootProject.name = \"${appTitle.trim().ifBlank { "Ai ApkBuild App" }}\"", false)
            onLogLine("  + Configuring applicationId = \"$safePkg\"", false)
            onLogLine("  + Packaging ${projectFiles.size} project source files…", false)

            val projectZip = ApkBuilder.buildAndroidProjectZip(
                projectFiles = projectFiles,
                appTitle = appTitle,
                applicationId = applicationId,
                signingConfig = signingConfig
            )
            onLogLine("> Staged real Gradle workspace archive (${projectZip.size / 1024} KB).", false)

            // Task 3: :app:assembleDebug / :app:assembleRelease (real compilation ONLY via connected Gradle build server)
            if (cleanServerUrl.isBlank()) {
                val msg = "No Gradle build server configured. Real APK compilation requires a connected Gradle runner (e.g. Termux server.py), GitHub Actions Cloud Build, or exporting the Android Studio ZIP."
                onProgress("Build stopped — Gradle build server required", 0f)
                onLogLine("> Task $gradleTask SKIPPED (no real Gradle server URL configured)", true)
                onLogLine("BUILD FAILED: $msg", true)
                return@withContext BuildTaskResult(
                    success = false,
                    apkBytes = null,
                    verification = null,
                    durationSeconds = ((System.currentTimeMillis() - startedAt) / 1000L).toInt().coerceAtLeast(1),
                    errorMessage = msg
                )
            }

            onProgress("Dispatching real $normalizedBuildType build to $cleanServerUrl…", 0.45f)
            onLogLine("> Task $gradleTask via remote Gradle build server", false)
            val apkBytes = ApkBuilder.buildViaRemoteServer(
                serverUrl = cleanServerUrl,
                projectZipBytes = projectZip,
                buildType = normalizedBuildType,
                onProgress = onProgress,
                onLogLine = onLogLine
            )

            // Task 4: :app:validateSigningAndIntegrity (real ZIP / DEX / manifest / signature verification)
            onProgress("Running :app:validateSigningAndIntegrity…", 0.90f)
            onLogLine("> Task :app:validateSigningAndIntegrity", false)
            val verification = ApkBuilder.verifyApkArchive(apkBytes)

            if (!verification.isValid) {
                val err = "APK verification failed: ${verification.errorMessage ?: "invalid archive"}"
                onLogLine("BUILD FAILED: $err", true)
                return@withContext BuildTaskResult(
                    success = false,
                    apkBytes = null,
                    verification = verification,
                    durationSeconds = ((System.currentTimeMillis() - startedAt) / 1000L).toInt().coerceAtLeast(1),
                    errorMessage = err
                )
            }

            onLogLine("> SHA-256 Checksum: ${verification.sha256Short}", false)
            onLogLine("> Manifest: Present, Classes.dex: ${verification.hasDex}, Resources: ${verification.hasResources}", false)
            onLogLine("> Signatures: ${if (verification.isSigned) "Signed" else "Unsigned"}", false)

            val durationSeconds = ((System.currentTimeMillis() - startedAt) / 1000L).toInt().coerceAtLeast(1)
            onProgress("BUILD SUCCESSFUL in ${durationSeconds}s (${apkBytes.size / 1024} KB)", 1f)
            onLogLine("BUILD SUCCESSFUL in ${durationSeconds}s", false)

            BuildTaskResult(
                success = true,
                apkBytes = apkBytes,
                verification = verification,
                durationSeconds = durationSeconds
            )
        } catch (e: Exception) {
            val err = e.localizedMessage ?: "Gradle build task failed"
            onLogLine("BUILD FAILED: $err", true)
            BuildTaskResult(
                success = false,
                apkBytes = null,
                verification = null,
                durationSeconds = ((System.currentTimeMillis() - startedAt) / 1000L).toInt().coerceAtLeast(1),
                errorMessage = err
            )
        }
    }
}
