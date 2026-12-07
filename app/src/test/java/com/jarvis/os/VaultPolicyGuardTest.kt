package com.jarvis.os

import com.jarvis.os.services.security.VaultPolicyGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultPolicyGuardTest {
    @Test
    fun vaultGuard_rejectsEmptyKeyAndRedactsSensitivePayload() {
        val bad = VaultPolicyGuard.validateForStorage("", "value")
        assertFalse(bad.allowed)
        assertEquals("VAULT_INVALID_KEY", bad.reasonCode)

        val ok = VaultPolicyGuard.validateForStorage(
            key = "bridge_token",
            rawValue = "token=secret_vault_value_777"
        )
        assertTrue(ok.allowed)
        assertFalse(ok.sanitizedValue.contains("secret_vault_value_777"))
        assertTrue(ok.sanitizedValue.contains("[REDACTED]"))
    }
}
