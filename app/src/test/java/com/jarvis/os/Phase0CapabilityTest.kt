package com.jarvis.os

import com.jarvis.os.services.env.CapabilityRegistry
import com.jarvis.os.services.env.CapabilitySpec
import com.jarvis.os.services.env.EnvironmentType
import com.jarvis.os.services.env.LockState
import com.jarvis.os.services.security.SecretRedactor
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase0CapabilityTest {
    @Test
    fun capabilityRegistry_returnsClearLockReasons() {
        val rootSpec = CapabilitySpec(
            id = "root.firewall",
            requiredEnv = EnvironmentType.ROOT,
            minAccessLevel = 86
        )
        val nonRootResult = CapabilityRegistry.evaluate(
            spec = rootSpec,
            currentEnv = EnvironmentType.NON_ROOT,
            accessLevel = 20,
            grantedPermissions = emptySet(),
            flags = emptyMap()
        )
        assertTrue(nonRootResult is LockState.LockedEnv)
    }

    @Test
    fun secretRedactor_masksSensitiveFields() {
        val raw = "token=abc123xyz Bearer secret_tok_999"
        val clean = SecretRedactor.redact(raw)
        assertFalse(clean.contains("abc123xyz"))
        assertFalse(clean.contains("secret_tok_999"))
        assertTrue(clean.contains("[REDACTED]"))
    }
}
