package com.example

import com.example.apkgod.data.ApkBuilder
import com.example.apkgod.data.KeystoreType
import com.example.apkgod.data.ProGuardGeneratorEngine
import com.example.apkgod.data.SigningConfigManager
import com.example.apkgod.data.SigningProguardConfig
import com.example.apkgod.ui.SettingsSearchCatalog
import com.example.apkgod.ui.SettingsSubPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class SigningProguardConfigTest {

    @Test
    fun storageCodecEncryptsPasswordsAndRoundTrips() {
        val original = SigningProguardConfig(
            useCustomKeystore = true,
            keystoreDisplayName = "release.jks",
            keystoreStoredPath = "/data/user/0/app/files/keystores/release.jks",
            keystoreSha256Short = "AA:BB:CC:DD:EE:FF:00:11",
            keystoreSizeBytes = 2480L,
            keystoreType = KeystoreType.PKCS12,
            keyAlias = "my_release_alias",
            storePassword = "SuperSecretStorePassword!42",
            keyPassword = "SuperSecretKeyPassword!99",
            enableV1Signing = true,
            enableV2Signing = true,
            enableV3Signing = true,
            enableV4Signing = true,
            minifyEnabled = true,
            shrinkResources = true,
            optimizeProguard = false,
            customProguardRules = "-keep class com.example.api.** { *; }"
        )

        val encoded = SigningConfigManager.encodeForStorage(original)
        assertFalse("Encoded JSON must not contain plaintext store password", encoded.contains("SuperSecretStorePassword!42"))
        assertFalse("Encoded JSON must not contain plaintext key password", encoded.contains("SuperSecretKeyPassword!99"))

        val decoded = SigningConfigManager.decodeFromStorage(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun validationFlagsMissingFieldsAndShrinkWithoutMinify() {
        val invalidCustom = SigningProguardConfig(
            useCustomKeystore = true,
            keyAlias = "",
            storePassword = "",
            enableV1Signing = false,
            enableV2Signing = false,
            enableV3Signing = false,
            enableV4Signing = false,
            minifyEnabled = false,
            shrinkResources = true
        )
        val issues = SigningConfigManager.validate(invalidCustom)
        assertTrue(SigningConfigManager.hasBlockingErrors(invalidCustom))
        assertTrue(issues.any { it.message.contains("Import a .jks") })
        assertTrue(issues.any { it.message.contains("Key alias") })
        assertTrue(issues.any { it.message.contains("signature scheme") })
        assertTrue(issues.any { it.message.contains("Resource shrinking") })

        val validCustom = SigningProguardConfig(
            useCustomKeystore = true,
            keystoreDisplayName = "upload.jks",
            keystoreStoredPath = "/files/keystores/upload.jks",
            keyAlias = "upload",
            storePassword = "strongpassword",
            keyPassword = "strongpassword",
            minifyEnabled = true,
            shrinkResources = true
        )
        assertTrue(SigningConfigManager.validate(validCustom).isEmpty())
    }

    @Test
    fun gradleSigningSnippetUsesEnvVarsAndNeverLeaksPasswords() {
        val config = SigningProguardConfig(
            useCustomKeystore = true,
            keystoreDisplayName = "upload.p12",
            keystoreType = KeystoreType.PKCS12,
            keyAlias = "upload_alias",
            storePassword = "DO_NOT_LEAK_STORE_PASS",
            keyPassword = "DO_NOT_LEAK_KEY_PASS",
            enableV1Signing = false,
            enableV2Signing = true,
            enableV3Signing = true,
            enableV4Signing = false,
            minifyEnabled = true,
            shrinkResources = true,
            optimizeProguard = true
        )

        val snippet = SigningConfigManager.generateGradlePreviewSnippet(config)
        assertTrue(snippet.contains("System.getenv(\"KEYSTORE_PATH\")"))
        assertTrue(snippet.contains("System.getenv(\"STORE_PASSWORD\")"))
        assertTrue(snippet.contains("System.getenv(\"KEY_PASSWORD\")"))
        assertTrue(snippet.contains("storeType = \"PKCS12\""))
        assertTrue(snippet.contains("enableV1Signing = false"))
        assertTrue(snippet.contains("enableV2Signing = true"))
        assertTrue(snippet.contains("isMinifyEnabled = true"))
        assertTrue(snippet.contains("isShrinkResources = true"))
        assertTrue(snippet.contains("signingConfig = signingConfigs.getByName(\"release\")"))
        assertFalse(snippet.contains("DO_NOT_LEAK_STORE_PASS"))
        assertFalse(snippet.contains("DO_NOT_LEAK_KEY_PASS"))
    }

    @Test
    fun apkBuilderAppliesCustomSigningAndProguardRulesWhenConfigured() {
        val customConfig = SigningProguardConfig(
            useCustomKeystore = true,
            keystoreDisplayName = "release.jks",
            keystoreStoredPath = "/tmp/keystores/release.jks",
            keyAlias = "prod",
            storePassword = "secret_password_123",
            keyPassword = "secret_password_123",
            minifyEnabled = true,
            shrinkResources = true,
            optimizeProguard = false,
            customProguardRules = "-keep class com.demo.models.** { *; }"
        )

        val zipBytes = ApkBuilder.buildAndroidProjectZip(
            projectFiles = mapOf("index.html" to "<html><body>Hi</body></html>"),
            appTitle = "Release Demo",
            applicationId = "com.example.releasedemo",
            signingConfig = customConfig
        )
        val entries = unzipEntries(zipBytes)
        val appGradle = entries["app/build.gradle.kts"].orEmpty()
        val proguard = entries["app/proguard-rules.pro"].orEmpty()

        assertTrue(appGradle.contains("signingConfigs {"))
        assertTrue(appGradle.contains("isMinifyEnabled = true"))
        assertTrue(appGradle.contains("isShrinkResources = true"))
        assertTrue(appGradle.contains("proguard-android.txt"))
        assertFalse(appGradle.contains("secret_password_123"))
        assertEquals("-keep class com.demo.models.** { *; }", proguard.trim())
    }

    @Test
    fun apkBuilderPreservesDefaultDebugConfigWhenSigningConfigIsNull() {
        val zipBytes = ApkBuilder.buildAndroidProjectZip(
            projectFiles = mapOf("index.html" to "<html><body>Hi</body></html>"),
            appTitle = "Debug Demo",
            applicationId = "com.example.debugdemo"
        )
        val entries = unzipEntries(zipBytes)
        val appGradle = entries["app/build.gradle.kts"].orEmpty()

        assertFalse(appGradle.contains("signingConfigs {"))
        assertTrue(appGradle.contains("isMinifyEnabled = false"))
        assertTrue(appGradle.contains("proguard-android-optimize.txt"))
    }

    @Test
    fun proguardAutoDetectProducesValidRoomRule() {
        val (libs, rules) = ProGuardGeneratorEngine.analyzeAndGenerateRules(
            mapOf("app/build.gradle.kts" to "implementation(\"androidx.room:room-runtime:2.6.1\")")
        )
        assertTrue(libs.any { it.identifier == "room" })
        assertTrue(rules.contains("-keep class androidx.room.** { *; }"))
        assertFalse(rules.contains("-keepandroidx.room.**"))
    }

    @Test
    fun settingsSearchCatalogFindsSigningAndProguardPage() {
        val keystoreHits = SettingsSearchCatalog.filter("keystore")
        assertTrue(keystoreHits.any { it.subPage == SettingsSubPage.SIGNING_PROGUARD })

        val proguardHits = SettingsSearchCatalog.filter("proguard r8")
        assertTrue(proguardHits.any { it.subPage == SettingsSubPage.SIGNING_PROGUARD })

        val minifyHits = SettingsSearchCatalog.filter("minify")
        assertTrue(minifyHits.any { it.subPage == SettingsSubPage.SIGNING_PROGUARD })
    }

    private fun unzipEntries(bytes: ByteArray): Map<String, String> {
        val result = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    result[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                }
                entry = zis.nextEntry
            }
        }
        return result
    }
}
