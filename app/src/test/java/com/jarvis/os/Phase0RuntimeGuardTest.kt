package com.jarvis.os

import com.jarvis.os.services.runtime.GuardOutcome
import com.jarvis.os.services.runtime.RuntimeGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase0RuntimeGuardTest {
    @Test
    fun runtimeGuard_returnsSuccessWhenNormal_andContainsExceptionWithRedaction() {
        val ok = RuntimeGuard.runSafely("parser") { 42 }
        assertTrue(ok is GuardOutcome.Success)
        assertEquals(42, (ok as GuardOutcome.Success).value)

        val fail = RuntimeGuard.runSafely("bridge") {
            error("token=secret_leak_123 failed")
        }
        assertTrue(fail is GuardOutcome.ContainedFailure)
        val detail = (fail as GuardOutcome.ContainedFailure).redactedDetail
        assertFalse(detail.contains("secret_leak_123"))
        assertTrue(detail.contains("[REDACTED]"))
    }
}
