package com.jarvis.os

import com.jarvis.os.engine.state.EventBus
import com.jarvis.os.engine.state.OsEvent
import com.jarvis.os.engine.modules.ModuleManifest
import com.jarvis.os.engine.modules.ModuleManifestVerifier
import com.jarvis.os.engine.modules.ModuleVerificationResult
import com.jarvis.os.engine.state.OsAction
import com.jarvis.os.engine.state.StateStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase0CoreRuntimeTest {
    @Test
    fun eventBus_deliversEvents_andStateStore_updatesUnidirectionally() {
        val bus = EventBus()
        val received = ArrayList<String>()
        bus.subscribe { event -> received.add(event.topic) }
        bus.publish(OsEvent(topic = "NAV_CHANGED"))
        assertEquals(listOf("NAV_CHANGED"), received)

        val store = StateStore()
        val next = store.dispatch(OsAction.SetAccessLevel(150))
        assertEquals(100, next.accessLevel)
    }

    @Test
    fun moduleVerifier_rejectsUnsigned_andAcceptsSignedWithHash() {
        val validHash = "a".repeat(64)
        val unsigned = ModuleManifest(
            id = "sample.notes",
            name = "Notes",
            version = "1.0.0",
            signature = "",
            sha256 = validHash
        )
        val res1 = ModuleManifestVerifier.verify(unsigned)
        assertTrue(res1 is ModuleVerificationResult.Rejected)

        val signed = unsigned.copy(signature = "ed25519:owner_sig_demo")
        val res2 = ModuleManifestVerifier.verify(signed)
        assertTrue(res2 is ModuleVerificationResult.Verified)
    }
}
