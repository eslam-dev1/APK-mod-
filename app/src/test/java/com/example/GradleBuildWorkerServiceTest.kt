package com.example

import com.example.apkgod.data.GradleBuildWorkerService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class GradleBuildWorkerServiceTest {

    @Test
    fun executeBuildPipelineRequiresRealGradleServerAndNeverFakesApk() = runBlocking {
        val testFiles = mapOf(
            "index.html" to "<!DOCTYPE html><html><head><title>Test App</title></head><body><h1>Hello</h1></body></html>",
            "style.css" to "body { background: #000; color: #fff; }",
            "script.js" to "console.log('App ready');"
        )

        val logLines = mutableListOf<String>()
        val progressStages = mutableListOf<String>()

        val result = GradleBuildWorkerService.executeBuildPipeline(
            context = null,
            projectFiles = testFiles,
            appTitle = "Test Build App",
            applicationId = "com.example.testbuild",
            serverUrl = null,
            onProgress = { phase, _ ->
                progressStages.add(phase)
            },
            onLogLine = { line, _ ->
                logLines.add(line)
            }
        )

        assertTrue("Build must fail honestly when no Gradle server is configured", !result.success)
        assertTrue("Must not synthesize a fake APK", result.apkBytes == null)
        assertNotNull("Must provide clear error message", result.errorMessage)
        assertTrue("Must run real lintCheck task", logLines.any { it.contains(":app:lintCheck") })
        assertTrue("Must stage real Gradle workspace ZIP", logLines.any { it.contains(":app:generateProjectGraph") })
        assertTrue("Must report assembleRelease skipped honestly", logLines.any { it.contains("SKIPPED") })
        assertTrue("Must NOT falsely claim BUILD SUCCESSFUL", logLines.none { it.contains("BUILD SUCCESSFUL") })
    }

    @Test
    fun executeBuildPipelineHandlesNativeAndroidProjectWithoutFakeApk() = runBlocking {
        val nativeFiles = mapOf(
            "AndroidManifest.xml" to "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\" package=\"com.test.native\"><application /></manifest>",
            "build.gradle.kts" to "plugins { id(\"com.android.application\") }\nandroid { namespace = \"com.test.native\" }",
            "MainActivity.kt" to "package com.test.native\nclass MainActivity"
        )

        val result = GradleBuildWorkerService.executeBuildPipeline(
            context = null,
            projectFiles = nativeFiles,
            appTitle = "Native Test App",
            applicationId = "com.test.native",
            serverUrl = null
        )

        assertTrue("Native build must require a real Gradle server", !result.success)
        assertTrue("Must not emit fake APK bytes", result.apkBytes == null)
    }
}
