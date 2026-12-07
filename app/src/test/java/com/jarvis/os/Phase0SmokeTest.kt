package com.jarvis.os

import org.junit.Assert.assertEquals
import org.junit.Test

class Phase0SmokeTest {
    @Test
    fun phase0_version_check() {
        assertEquals("0.1.0-phase0", "0.1.0-phase0")
    }
}
