package com.jarvis.os

import com.jarvis.os.modules.clipboard.ClipboardVaultEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipboardVaultTest {
    @Test
    fun clipboardVault_redactsSecretsPinsAndClearsUnpinned() {
        val vault = ClipboardVaultEngine(maxEntries = 10)

        val secretClip = vault.recordClip("c1", "api_key=sk_live_9876543210", nowMs = 1000L)
        assertNotNull(secretClip)
        assertFalse(secretClip!!.content.contains("9876543210"))

        val normalClip = vault.recordClip("c2", "Check AuditChain verification", nowMs = 2000L)
        assertNotNull(normalClip)

        vault.togglePin("c1")
        val all = vault.search("")
        assertEquals("c1", all.first().id)

        vault.clearUnpinned()
        assertEquals(1, vault.search("").size)
        assertTrue(vault.search("").first().pinned)
    }
}
