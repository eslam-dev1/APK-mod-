package com.example

import com.example.apkgod.data.GitHubActionsBuilder
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class GitHubActionsBuilderTest {

    @Test
    fun parseRepoSlugAcceptsOwnerRepoAndUrlsAndRejectsTraversal() {
        assertEquals("octocat" to "hello-world", GitHubActionsBuilder.parseRepoSlug("octocat/hello-world"))
        assertEquals("octocat" to "hello-world", GitHubActionsBuilder.parseRepoSlug("https://github.com/octocat/hello-world.git"))
        assertEquals("octocat" to "hello-world", GitHubActionsBuilder.parseRepoSlug("https://github.com/octocat/hello-world/"))
        assertNull(GitHubActionsBuilder.parseRepoSlug("../evil"))
        assertNull(GitHubActionsBuilder.parseRepoSlug("only-one-part"))
        assertNull(GitHubActionsBuilder.parseRepoSlug("a/b/c"))
    }

    @Test
    fun extractApkFromArtifactZipSkipsUnsafePathsAndExtractsApk() {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            zos.putNextEntry(ZipEntry("../evil.apk"))
            zos.write("bad".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("app-debug.apk"))
            zos.write(buildMinimalValidApkBytes())
            zos.closeEntry()
        }
        val apk = GitHubActionsBuilder.extractApkFromArtifactZip(out.toByteArray())
        assertNotNull(apk)
        assertTrue(apk!!.size > 22)
    }

    @Test
    fun runCloudBuildExecutesFullGitDataAndArtifactFlow() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val port = server.address.port
        val baseUrl = "http://127.0.0.1:$port"
        val validApk = buildMinimalValidApkBytes()
        val artifactZip = wrapSingleEntryZip("app-debug.apk", validApk)
        val projectZip = wrapSingleEntryZip("app/src/main/assets/index.html", "<h1>Hi</h1>".toByteArray())
        var blobCount = 0
        var authHeaderSeenOnArtifactRedirect = false

        try {
            server.createContext("/repos/acme/demo") { ex ->
                val path = ex.requestURI.path
                val method = ex.requestMethod
                val body = when {
                    path == "/repos/acme/demo" && method == "GET" ->
                        """{"default_branch":"main"}"""
                    path == "/repos/acme/demo/git/ref/heads/main" && method == "GET" ->
                        """{"object":{"sha":"basecommit123"}}"""
                    path == "/repos/acme/demo/git/commits/basecommit123" && method == "GET" ->
                        """{"tree":{"sha":"basetree123"}}"""
                    path == "/repos/acme/demo/git/blobs" && method == "POST" -> {
                        blobCount++
                        """{"sha":"blobsha$blobCount"}"""
                    }
                    path == "/repos/acme/demo/git/trees" && method == "POST" ->
                        """{"sha":"newtree456"}"""
                    path == "/repos/acme/demo/git/commits" && method == "POST" ->
                        """{"sha":"newcommit789"}"""
                    path == "/repos/acme/demo/git/refs/heads/main" && method == "PATCH" ->
                        """{"object":{"sha":"newcommit789"}}"""
                    path == "/repos/acme/demo/actions/runs" && method == "GET" ->
                        """{"workflow_runs":[{"id":42,"status":"completed","conclusion":"success","html_url":"https://github.com/acme/demo/actions/runs/42"}]}"""
                    path == "/repos/acme/demo/actions/runs/42/artifacts" && method == "GET" ->
                        """{"artifacts":[{"id":99,"name":"app-debug-apk","expired":false}]}"""
                    path == "/repos/acme/demo/actions/artifacts/99/zip" && method == "GET" -> {
                        ex.responseHeaders.add("Location", "$baseUrl/blob-download/app-debug-apk.zip")
                        ex.sendResponseHeaders(302, -1)
                        ex.close()
                        return@createContext
                    }
                    else -> {
                        ex.sendResponseHeaders(404, -1)
                        ex.close()
                        return@createContext
                    }
                }.toByteArray(Charsets.UTF_8)
                ex.responseHeaders.add("Content-Type", "application/json")
                ex.sendResponseHeaders(200, body.size.toLong())
                ex.responseBody.use { it.write(body) }
            }
            server.createContext("/blob-download/app-debug-apk.zip") { ex ->
                authHeaderSeenOnArtifactRedirect = ex.requestHeaders.containsKey("Authorization")
                ex.responseHeaders.add("Content-Type", "application/zip")
                ex.sendResponseHeaders(200, artifactZip.size.toLong())
                ex.responseBody.use { it.write(artifactZip) }
            }
            server.start()

            val result = GitHubActionsBuilder.runCloudBuild(
                repoInput = "acme/demo",
                branchInput = "main",
                token = "ghp_test_token_value",
                projectZipBytes = projectZip,
                apiBaseUrl = baseUrl,
                pollIntervalMs = 10L,
                maxPollAttempts = 5
            )
            assertTrue("Expected success but got: ${result.errorMessage}", result.success)
            assertEquals(1, blobCount)
            assertEquals("newcommit789", result.commitSha)
            assertFalse("PAT must not be forwarded to artifact redirect host", authHeaderSeenOnArtifactRedirect)
            assertNotNull(result.apkBytes)
            assertTrue(result.verification?.isValid == true)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun runCloudBuildRedactsTokenInErrorMessages() = runBlocking {
        val secret = "ghp_super_secret_should_not_leak"
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val baseUrl = "http://127.0.0.1:${server.address.port}"
        try {
            server.createContext("/repos/acme/demo") { ex ->
                val payload = """{"message":"Denied for $secret"}""".toByteArray(Charsets.UTF_8)
                ex.sendResponseHeaders(401, payload.size.toLong())
                ex.responseBody.use { it.write(payload) }
            }
            server.start()
            val result = GitHubActionsBuilder.runCloudBuild(
                repoInput = "acme/demo",
                branchInput = "main",
                token = secret,
                projectZipBytes = wrapSingleEntryZip("index.html", "<p>x</p>".toByteArray()),
                apiBaseUrl = baseUrl
            )
            assertFalse(result.success)
            assertFalse(result.errorMessage.orEmpty().contains(secret))
        } finally {
            server.stop(0)
        }
    }

    private fun wrapSingleEntryZip(entryName: String, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            zos.putNextEntry(ZipEntry(entryName))
            zos.write(content)
            zos.closeEntry()
        }
        return out.toByteArray()
    }

    private fun buildMinimalValidApkBytes(): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zos.write(byteArrayOf(0x03, 0x00, 0x08, 0x00))
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("classes.dex"))
            zos.write("dex\n035\u0000".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("resources.arsc"))
            zos.write(byteArrayOf(0x02, 0x00, 0x0C, 0x00))
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("META-INF/CERT.RSA"))
            zos.write(byteArrayOf(0x30, 0x82.toByte()))
            zos.closeEntry()
        }
        return out.toByteArray()
    }
}
