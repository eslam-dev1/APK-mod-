package com.example

import com.example.apkgod.data.BiometricSecretVault
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class BiometricSecretVaultTest {

    @Before
    fun setup() {
        BiometricSecretVault.lockVault()
    }

    @Test
    fun `encryptSecret and decryptSecret round-trip preserves API key content`() {
        val originalKey = "AIzaSyD-TestKey1234567890_GoogleGemini"
        val encrypted = BiometricSecretVault.encryptSecret(originalKey)

        assertFalse(encrypted.isEmpty())
        assertNotEquals(originalKey, encrypted)

        val decrypted = BiometricSecretVault.decryptSecret(encrypted)
        assertEquals(originalKey, decrypted)
    }

    @Test
    fun `encryptSecret and decryptSecret handles empty strings gracefully`() {
        assertEquals("", BiometricSecretVault.encryptSecret(""))
        assertEquals("", BiometricSecretVault.decryptSecret(""))
        assertEquals("", BiometricSecretVault.decryptSecret("short"))
    }

    @Test
    fun `vault state transitions between locked and unlocked`() {
        assertFalse(BiometricSecretVault.isVaultUnlocked.value)

        BiometricSecretVault.unlockVault()
        assertTrue(BiometricSecretVault.isVaultUnlocked.value)

        BiometricSecretVault.lockVault()
        assertFalse(BiometricSecretVault.isVaultUnlocked.value)
    }

    @Test
    fun `getMaskedKey masks secrets when locked and reveals when unlocked`() {
        val key = "gsk_1234567890abcdef"

        // When locked: masks middle characters
        val masked = BiometricSecretVault.getMaskedKey(key, isUnlocked = false)
        assertTrue(masked.startsWith("gsk_"))
        assertTrue(masked.endsWith("cdef"))
        assertTrue(masked.contains("••••••••"))

        // When unlocked: reveals full plain key
        val unmasked = BiometricSecretVault.getMaskedKey(key, isUnlocked = true)
        assertEquals(key, unmasked)
    }

    @Test
    fun `getMaskedKey handles short and empty keys safely`() {
        assertEquals("", BiometricSecretVault.getMaskedKey("", isUnlocked = false))
        assertEquals("••••••••••••", BiometricSecretVault.getMaskedKey("short", isUnlocked = false))
    }
}
