package com.jarvis.os

import com.jarvis.os.services.security.VaultCipherEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VaultCipherTest {
    @Test
    fun vaultCipher_encryptsAndDecryptsWithAesGcm() {
        val key = VaultCipherEngine.generateKey()
        val wrongKey = VaultCipherEngine.generateKey()
        val secret = "offline_vault_secret_payload_2026"

        val encrypted = VaultCipherEngine.encrypt(secret, key)
        assertNotEquals(secret, encrypted)
        assertEquals(secret, VaultCipherEngine.decrypt(encrypted, key))
        assertNull(VaultCipherEngine.decrypt(encrypted, wrongKey))
    }
}
