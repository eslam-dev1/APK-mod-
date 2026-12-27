package com.example.apkgod.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.File
import java.security.MessageDigest
import java.util.Locale

enum class KeystoreType(val id: String, val displayName: String, val extension: String) {
    JKS("jks", "JKS", "jks"),
    PKCS12("pkcs12", "PKCS12", "p12");

    companion object {
        fun fromId(id: String?): KeystoreType =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: JKS
    }
}

data class SigningProguardConfig(
    val useCustomKeystore: Boolean = false,
    val keystoreDisplayName: String = "",
    val keystoreStoredPath: String = "",
    val keystoreSha256Short: String = "",
    val keystoreSizeBytes: Long = 0L,
    val keystoreType: KeystoreType = KeystoreType.JKS,
    val keyAlias: String = "",
    val storePassword: String = "",
    val keyPassword: String = "",
    val enableV1Signing: Boolean = true,
    val enableV2Signing: Boolean = true,
    val enableV3Signing: Boolean = true,
    val enableV4Signing: Boolean = false,
    val minifyEnabled: Boolean = false,
    val shrinkResources: Boolean = false,
    val optimizeProguard: Boolean = true,
    val customProguardRules: String = ""
) {
    val hasImportedKeystore: Boolean
        get() = keystoreStoredPath.isNotBlank() && keystoreDisplayName.isNotBlank()

    val summaryLabel: String
        get() = buildString {
            append(if (useCustomKeystore) "Release Keystore" else "Debug Signing")
            append(" · ")
            append(if (minifyEnabled) "R8 On" else "R8 Off")
        }
}

data class SigningValidationIssue(
    val message: String,
    val isError: Boolean
)

data class ImportedKeystoreMetadata(
    val displayName: String,
    val storedPath: String,
    val sha256Short: String,
    val sizeBytes: Long
)

object SigningConfigManager {

    const val KEYSTORE_DIR_NAME = "keystores"
    const val MAX_KEYSTORE_BYTES = 10L * 1024L * 1024L // 10 MB safety limit

    fun encodeForStorage(config: SigningProguardConfig): String {
        val encryptedStore = if (config.storePassword.isEmpty()) "" else BiometricSecretVault.encryptSecret(config.storePassword)
        val encryptedKey = if (config.keyPassword.isEmpty()) "" else BiometricSecretVault.encryptSecret(config.keyPassword)
        return buildJsonObject {
            put("useCustomKeystore", config.useCustomKeystore)
            put("keystoreDisplayName", config.keystoreDisplayName.trim())
            put("keystoreStoredPath", config.keystoreStoredPath.trim())
            put("keystoreSha256Short", config.keystoreSha256Short.trim())
            put("keystoreSizeBytes", config.keystoreSizeBytes.coerceAtLeast(0L))
            put("keystoreTypeId", config.keystoreType.id)
            put("keyAlias", config.keyAlias.trim())
            put("encryptedStorePassword", encryptedStore)
            put("encryptedKeyPassword", encryptedKey)
            put("enableV1Signing", config.enableV1Signing)
            put("enableV2Signing", config.enableV2Signing)
            put("enableV3Signing", config.enableV3Signing)
            put("enableV4Signing", config.enableV4Signing)
            put("minifyEnabled", config.minifyEnabled)
            put("shrinkResources", config.shrinkResources)
            put("optimizeProguard", config.optimizeProguard)
            put("customProguardRules", config.customProguardRules)
        }.toString()
    }

    fun decodeFromStorage(rawJson: String?): SigningProguardConfig {
        if (rawJson.isNullOrBlank()) return SigningProguardConfig()
        val obj = runCatching {
            AppJson.parseToJsonElement(rawJson) as? JsonObject
        }.getOrNull() ?: return SigningProguardConfig()

        fun str(key: String): String = (obj[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
        fun bool(key: String, default: Boolean): Boolean =
            (obj[key] as? JsonPrimitive)?.booleanOrNull ?: default
        fun lng(key: String, default: Long): Long =
            (obj[key] as? JsonPrimitive)?.longOrNull ?: default

        val encryptedStore = str("encryptedStorePassword")
        val encryptedKey = str("encryptedKeyPassword")
        return SigningProguardConfig(
            useCustomKeystore = bool("useCustomKeystore", false),
            keystoreDisplayName = str("keystoreDisplayName"),
            keystoreStoredPath = str("keystoreStoredPath"),
            keystoreSha256Short = str("keystoreSha256Short"),
            keystoreSizeBytes = lng("keystoreSizeBytes", 0L).coerceAtLeast(0L),
            keystoreType = KeystoreType.fromId(str("keystoreTypeId")),
            keyAlias = str("keyAlias"),
            storePassword = if (encryptedStore.isEmpty()) "" else BiometricSecretVault.decryptSecret(encryptedStore),
            keyPassword = if (encryptedKey.isEmpty()) "" else BiometricSecretVault.decryptSecret(encryptedKey),
            enableV1Signing = bool("enableV1Signing", true),
            enableV2Signing = bool("enableV2Signing", true),
            enableV3Signing = bool("enableV3Signing", true),
            enableV4Signing = bool("enableV4Signing", false),
            minifyEnabled = bool("minifyEnabled", false),
            shrinkResources = bool("shrinkResources", false),
            optimizeProguard = bool("optimizeProguard", true),
            customProguardRules = str("customProguardRules")
        )
    }

    fun validate(config: SigningProguardConfig): List<SigningValidationIssue> {
        val issues = mutableListOf<SigningValidationIssue>()
        if (config.useCustomKeystore) {
            if (!config.hasImportedKeystore) {
                issues.add(
                    SigningValidationIssue(
                        message = "Import a .jks, .keystore, or .p12 file to sign release builds.",
                        isError = true
                    )
                )
            }
            if (config.keyAlias.isBlank()) {
                issues.add(
                    SigningValidationIssue(
                        message = "Key alias is required for custom release signing.",
                        isError = true
                    )
                )
            }
            if (config.storePassword.length < 6) {
                issues.add(
                    SigningValidationIssue(
                        message = "Keystore password should be at least 6 characters.",
                        isError = config.storePassword.isEmpty()
                    )
                )
            }
            if (config.keyPassword.isBlank()) {
                issues.add(
                    SigningValidationIssue(
                        message = "Key password is empty; release builds will need KEY_PASSWORD at build time.",
                        isError = false
                    )
                )
            }
            if (!config.enableV1Signing && !config.enableV2Signing && !config.enableV3Signing && !config.enableV4Signing) {
                issues.add(
                    SigningValidationIssue(
                        message = "Enable at least one APK signature scheme (V1, V2, or V3).",
                        isError = true
                    )
                )
            }
        }
        if (config.shrinkResources && !config.minifyEnabled) {
            issues.add(
                SigningValidationIssue(
                    message = "Resource shrinking requires R8 code shrinking (isMinifyEnabled) to be enabled.",
                    isError = true
                )
            )
        }
        return issues
    }

    fun hasBlockingErrors(config: SigningProguardConfig): Boolean =
        validate(config).any { it.isError }

    fun computeSha256Short(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.take(8).joinToString(":") { "%02X".format(Locale.US, it) }
    }

    fun formatByteSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", safe / (1024.0 * 1024.0))
        }
    }

    fun sanitizeKeystoreFileName(rawName: String, fallbackExt: String = "jks"): String {
        val stripped = rawName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .trim()
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_')
        if (stripped.isBlank()) return "release_keystore.$fallbackExt"
        val lower = stripped.lowercase(Locale.US)
        val hasValidExt = lower.endsWith(".jks") || lower.endsWith(".keystore") || lower.endsWith(".p12") || lower.endsWith(".pfx")
        return if (hasValidExt) stripped else "$stripped.$fallbackExt"
    }

    /**
     * Generates an environment-variable-backed Gradle Kotlin DSL `signingConfigs` block.
     * Raw passwords are NEVER embedded in exported Gradle scripts.
     */
    fun generateGradleSigningConfigsBlock(config: SigningProguardConfig): String {
        if (!config.useCustomKeystore) return ""
        val aliasComment = config.keyAlias.trim().replace("\"", "").replace("\n", " ")
        val storeHint = config.keystoreDisplayName.trim().ifBlank { "release.jks" }
        return """
            signingConfigs {
                create("release") {
                    val keystorePath = System.getenv("KEYSTORE_PATH") ?: "$storeHint"
                    storeFile = file(keystorePath)
                    storeType = "${config.keystoreType.name}"
                    storePassword = System.getenv("STORE_PASSWORD") ?: ""
                    keyAlias = System.getenv("KEY_ALIAS") ?: "$aliasComment"
                    keyPassword = System.getenv("KEY_PASSWORD") ?: ""
                    enableV1Signing = ${config.enableV1Signing}
                    enableV2Signing = ${config.enableV2Signing}
                    enableV3Signing = ${config.enableV3Signing}
                    enableV4Signing = ${config.enableV4Signing}
                }
            }
        """.trimIndent()
    }

    /**
     * Generates the `buildTypes` block applying minify, shrinkResources, ProGuard file selection,
     * and optional release signingConfig reference.
     */
    fun generateGradleReleaseBuildTypeBlock(config: SigningProguardConfig): String {
        val effectiveMinify = config.minifyEnabled
        val effectiveShrink = config.shrinkResources && config.minifyEnabled
        val defaultProguardFile = if (config.optimizeProguard) {
            "proguard-android-optimize.txt"
        } else {
            "proguard-android.txt"
        }
        val signingLine = if (config.useCustomKeystore) {
            "\n            signingConfig = signingConfigs.getByName(\"release\")"
        } else {
            ""
        }
        val shrinkLine = if (effectiveShrink) {
            "\n            isShrinkResources = true"
        } else {
            ""
        }
        return """
            buildTypes {
                release {
                    isMinifyEnabled = $effectiveMinify$shrinkLine$signingLine
                    proguardFiles(
                        getDefaultProguardFile("$defaultProguardFile"),
                        "proguard-rules.pro"
                    )
                }
            }
        """.trimIndent()
    }

    fun generateGradlePreviewSnippet(config: SigningProguardConfig): String {
        val signing = generateGradleSigningConfigsBlock(config)
        val buildTypes = generateGradleReleaseBuildTypeBlock(config)
        return if (signing.isBlank()) {
            buildTypes
        } else {
            "$signing\n\n$buildTypes"
        }
    }

    fun generateEffectiveProguardRules(
        config: SigningProguardConfig,
        isNativeProject: Boolean
    ): String {
        val custom = config.customProguardRules.trim()
        if (custom.isNotEmpty()) return custom
        return if (isNativeProject) {
            """
            # Keep Jetpack Compose and AndroidX runtime classes safe when minify is enabled
            -keepattributes *Annotation*
            -dontwarn androidx.compose.**
            -keepclassmembers class * {
                @androidx.compose.runtime.Composable <methods>;
            }
            """.trimIndent()
        } else {
            """
            # Keep WebView JavaScript bridge methods if added
            -keepattributes JavascriptInterface
            -keepclassmembers class * {
                @android.webkit.JavascriptInterface <methods>;
            }
            """.trimIndent()
        }
    }

    fun resolveProguardTargetPath(projectFiles: Map<String, String>): String {
        val existing = projectFiles.keys.firstOrNull { path ->
            val norm = path.trimStart('/')
            norm.equals("app/proguard-rules.pro", ignoreCase = true) ||
                norm.equals("proguard-rules.pro", ignoreCase = true)
        }
        return existing?.trimStart('/') ?: "app/proguard-rules.pro"
    }

    fun importKeystoreFromUri(
        context: Context,
        uri: Uri,
        explicitDisplayName: String? = null
    ): Result<ImportedKeystoreMetadata> = runCatching {
        val resolver = context.contentResolver
        val queriedName = explicitDisplayName?.takeIf { it.isNotBlank() } ?: runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        }.getOrNull() ?: "release_keystore.jks"

        val safeName = sanitizeKeystoreFileName(queriedName)
        val bytes = resolver.openInputStream(uri)?.use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > MAX_KEYSTORE_BYTES) {
                    throw IllegalArgumentException("Keystore file exceeds the 10 MB safety limit.")
                }
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        } ?: throw IllegalStateException("Could not open the selected keystore file.")

        if (bytes.isEmpty()) {
            throw IllegalArgumentException("Selected keystore file is empty.")
        }

        val keystoreDir = File(context.filesDir, KEYSTORE_DIR_NAME).apply { mkdirs() }
        // Remove previous files with same name to keep storage clean
        val targetFile = File(keystoreDir, safeName)
        val canonicalDir = keystoreDir.canonicalPath
        val canonicalTarget = targetFile.canonicalPath
        require(canonicalTarget.startsWith(canonicalDir + File.separator)) {
            "Invalid keystore filename."
        }
        targetFile.writeBytes(bytes)

        ImportedKeystoreMetadata(
            displayName = safeName,
            storedPath = canonicalTarget,
            sha256Short = computeSha256Short(bytes),
            sizeBytes = bytes.size.toLong()
        )
    }

    fun deleteStoredKeystore(path: String): Boolean {
        val clean = path.trim()
        if (clean.isEmpty()) return false
        return runCatching {
            val file = File(clean)
            if (file.parentFile?.name != KEYSTORE_DIR_NAME) return@runCatching false
            if (file.exists()) file.delete() else false
        }.getOrDefault(false)
    }
}
