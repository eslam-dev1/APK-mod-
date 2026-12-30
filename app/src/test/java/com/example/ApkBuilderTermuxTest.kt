package com.example

import com.example.apkgod.data.ApkBuilder
import com.example.apkgod.ui.SettingsSearchCatalog
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress

class ApkBuilderTermuxTest {

    @Test
    fun normalizeHealthUrlHandlesBuildHealthAndBaseUrls() {
        assertEquals(
            "http://127.0.0.1:8080/health",
            ApkBuilder.normalizeBuildServerHealthUrl("http://127.0.0.1:8080/build")
        )
        assertEquals(
            "http://127.0.0.1:8080/health",
            ApkBuilder.normalizeBuildServerHealthUrl("http://127.0.0.1:8080/build/")
        )
        assertEquals(
            "http://127.0.0.1:8080/health",
            ApkBuilder.normalizeBuildServerHealthUrl("http://127.0.0.1:8080/health")
        )
        assertEquals(
            "http://127.0.0.1:8080",
            ApkBuilder.normalizeBuildServerHealthUrl("http://127.0.0.1:8080").removeSuffix("/health")
        )
        assertEquals("", ApkBuilder.normalizeBuildServerHealthUrl("   "))
    }

    @Test
    fun checkBuildServerHealthRejectsInvalidUrlsAndParsesTermuxHealthResponse() = runBlocking {
        val invalid = ApkBuilder.checkBuildServerHealth("127.0.0.1:8080/build")
        assertFalse(invalid.reachable)
        assertTrue(invalid.message.contains("http://"))

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        try {
            server.createContext("/health") { exchange ->
                val payload = """
                    {
                      "ok": true,
                      "termux": true,
                      "arch": "aarch64",
                      "gradle": "/data/data/com.termux/files/usr/bin/gradle",
                      "aapt2": "/data/data/com.termux/files/usr/bin/aapt2",
                      "android_sdk_root": "/data/data/com.termux/files/home/android-sdk",
                      "java": "openjdk version 17",
                      "release_signing_ready": true
                    }
                """.trimIndent().toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, payload.size.toLong())
                exchange.responseBody.use { it.write(payload) }
            }
            server.start()

            val port = server.address.port
            val health = ApkBuilder.checkBuildServerHealth("http://127.0.0.1:$port/build")
            assertTrue(health.reachable)
            assertTrue(health.isTermux)
            assertEquals("aarch64", health.architecture)
            assertTrue(health.gradleReady)
            assertTrue(health.aapt2Path.endsWith("/aapt2"))
            assertTrue(health.releaseSigningReady)
            assertTrue(health.message.contains("Termux local server ready"))
            assertTrue(health.message.contains("aapt2 OK"))
            assertTrue(health.message.contains("Release signing ready"))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun termuxScriptsConfigureArm64Aapt2OverrideAndMobileJvmHeap() {
        val py = ApkBuilder.BUILD_SERVER_PYTHON_SCRIPT
        assertTrue(py.contains("is_termux"))
        assertTrue(py.contains("detect_aapt2"))
        assertTrue(py.contains("-Pandroid.aapt2FromMavenOverride="))
        assertTrue(py.contains("--no-daemon"))
        assertTrue(py.contains("-Xmx{xmx}"))
        assertTrue(py.contains("'/health'"))
        assertTrue(py.contains("safe_extract_zip"))
        assertTrue(py.contains("build_type"))
        assertTrue(py.contains("KEYSTORE_PATH"))
        assertTrue(py.contains("STORE_PASSWORD"))
        assertTrue(py.contains("KEY_ALIAS"))
        assertTrue(py.contains("KEY_PASSWORD"))
        assertTrue(py.contains("assembleRelease"))
        assertFalse(py.contains("local.properties"))

        val setup = ApkBuilder.TERMUX_SETUP_SCRIPT
        assertTrue(setup.contains("openjdk-17"))
        assertTrue(setup.contains("aapt2"))
        assertTrue(setup.contains("ANDROID_SDK_ROOT"))
        assertTrue(setup.contains("http://127.0.0.1:8080/build"))
        assertFalse(setup.contains("local.properties"))
    }

    @Test
    fun settingsSearchFindsTermuxBuildServerEntry() {
        val results = SettingsSearchCatalog.filter("termux")
        assertTrue(results.any { it.id == "build_server_url" })
    }

    @Test
    fun settingsSearchFindsLowRamModeEntry() {
        val results = SettingsSearchCatalog.filter("low ram")
        assertTrue(results.any { it.id == "build_low_ram_mode" })
    }
}
