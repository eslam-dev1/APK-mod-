package com.example.apkgod.data

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object BiometricSecretVault {

    private const val ANDROID_KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "ApkGodApiKeyVaultSecret"
    private const val AES_GCM_NO_PADDING = "AES/GCM/NoPadding"
    private const val GCM_IV_LENGTH_BYTES = 12
    private const val GCM_TAG_LENGTH_BITS = 128
    private const val UNLOCK_SESSION_DURATION_MS = 5 * 60 * 1000L // 5 minutes

    // Fallback deterministic key for JVM tests / platforms where AndroidKeyStore provider is absent
    private val JVM_FALLBACK_KEY = SecretKeySpec(
        byteArrayOf(
            0x1A, 0x2B, 0x3C, 0x4D, 0x5E, 0x6F, 0x70.toByte(), 0x11,
            0x22, 0x33, 0x44, 0x55, 0x66, 0x77, 0x88.toByte(), 0x99.toByte(),
            0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte(), 0xDD.toByte(), 0xEE.toByte(), 0xFF.toByte(), 0x01, 0x02,
            0x03, 0x04, 0x05, 0x06, 0x07, 0x08, 0x09, 0x0A
        ),
        "AES"
    )

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private var lastUnlockTimestamp = 0L

    /**
     * Checks if device lockscreen (PIN, Pattern, Password, or Biometric) is configured.
     */
    fun isDeviceSecure(context: Context): Boolean {
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return keyguardManager?.isDeviceSecure == true
    }

    /**
     * Unlocks the secret vault for the active session.
     */
    fun unlockVault() {
        lastUnlockTimestamp = System.currentTimeMillis()
        _isVaultUnlocked.value = true
    }

    /**
     * Locks the vault immediately.
     */
    fun lockVault() {
        lastUnlockTimestamp = 0L
        _isVaultUnlocked.value = false
    }

    /**
     * Checks whether the current unlock session is still valid.
     */
    fun checkAndExpireSession(): Boolean {
        if (!_isVaultUnlocked.value) return false
        val now = System.currentTimeMillis()
        if (now - lastUnlockTimestamp > UNLOCK_SESSION_DURATION_MS) {
            lockVault()
            return false
        }
        return true
    }

    /**
     * Masks an API key for safe display unless the vault is unlocked.
     * e.g., "AIzaSyD...9876" or "••••••••••••"
     */
    fun getMaskedKey(key: String, isUnlocked: Boolean = _isVaultUnlocked.value): String {
        if (isUnlocked || key.isBlank()) return key
        val clean = key.trim()
        return if (clean.length > 8) {
            val prefix = clean.take(4)
            val suffix = clean.takeLast(4)
            "$prefix••••••••$suffix"
        } else {
            "••••••••••••"
        }
    }

    /**
     * Encrypts plaintext API key into Base64 ciphertext with AES-256 GCM.
     */
    fun encryptSecret(plainText: String): String {
        if (plainText.isEmpty()) return ""
        return try {
            val secretKey = getOrCreateSecretKey()
            val cipher = Cipher.getInstance(AES_GCM_NO_PADDING)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + cipherText.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(cipherText, 0, combined, iv.size, cipherText.size)
            base64Encode(combined)
        } catch (_: Exception) {
            // JVM fallback without AndroidKeyStore
            fallbackEncrypt(plainText)
        }
    }

    /**
     * Decrypts Base64 ciphertext back to plaintext API key.
     */
    fun decryptSecret(base64Cipher: String): String {
        if (base64Cipher.isEmpty()) return ""
        return try {
            val combined = base64Decode(base64Cipher)
            if (combined.size <= GCM_IV_LENGTH_BYTES) return ""
            val iv = ByteArray(GCM_IV_LENGTH_BYTES)
            System.arraycopy(combined, 0, iv, 0, GCM_IV_LENGTH_BYTES)
            val cipherTextSize = combined.size - GCM_IV_LENGTH_BYTES
            val cipherText = ByteArray(cipherTextSize)
            System.arraycopy(combined, GCM_IV_LENGTH_BYTES, cipherText, 0, cipherTextSize)

            val secretKey = getOrCreateSecretKey()
            val cipher = Cipher.getInstance(AES_GCM_NO_PADDING)
            val spec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)
            String(cipher.doFinal(cipherText), Charsets.UTF_8)
        } catch (_: Exception) {
            fallbackDecrypt(base64Cipher)
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER)
            keyStore.load(null)
            if (!keyStore.containsAlias(KEY_ALIAS)) {
                val keyGenerator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES,
                    ANDROID_KEYSTORE_PROVIDER
                )
                val builder = KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .setRandomizedEncryptionRequired(true)

                keyGenerator.init(builder.build())
                keyGenerator.generateKey()
            } else {
                keyStore.getKey(KEY_ALIAS, null) as SecretKey
            }
        } catch (_: Exception) {
            JVM_FALLBACK_KEY
        }
    }

    private fun fallbackEncrypt(plainText: String): String {
        val cipher = Cipher.getInstance(AES_GCM_NO_PADDING)
        cipher.init(Cipher.ENCRYPT_MODE, JVM_FALLBACK_KEY)
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + cipherText.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(cipherText, 0, combined, iv.size, cipherText.size)
        return base64Encode(combined)
    }

    private fun fallbackDecrypt(base64Cipher: String): String {
        return try {
            val combined = base64Decode(base64Cipher)
            if (combined.size <= GCM_IV_LENGTH_BYTES) return ""
            val iv = ByteArray(GCM_IV_LENGTH_BYTES)
            System.arraycopy(combined, 0, iv, 0, GCM_IV_LENGTH_BYTES)
            val cipherTextSize = combined.size - GCM_IV_LENGTH_BYTES
            val cipherText = ByteArray(cipherTextSize)
            System.arraycopy(combined, GCM_IV_LENGTH_BYTES, cipherText, 0, cipherTextSize)

            val cipher = Cipher.getInstance(AES_GCM_NO_PADDING)
            val spec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
            cipher.init(Cipher.DECRYPT_MODE, JVM_FALLBACK_KEY, spec)
            String(cipher.doFinal(cipherText), Charsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }

    private fun base64Encode(bytes: ByteArray): String {
        return java.util.Base64.getEncoder().encodeToString(bytes)
    }

    private fun base64Decode(str: String): ByteArray {
        return java.util.Base64.getDecoder().decode(str.trim())
    }
}
