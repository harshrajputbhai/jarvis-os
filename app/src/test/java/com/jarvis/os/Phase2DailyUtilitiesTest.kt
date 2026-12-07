package com.jarvis.os

import com.jarvis.os.modules.daily.FocusPhase
import com.jarvis.os.modules.daily.FocusTimerController
import com.jarvis.os.modules.daily.SafeCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class Phase2DailyUtilitiesTest {
    @Test
    fun safeCalculator_evaluatesPrecedenceAndRejectsUnsafeInput() {
        val res = SafeCalculator.evaluateBasic("(12 + 8) * 3 / 2")
        assertNotNull(res)
        assertEquals(30.0, res!!, 0.0001)

        assertNull(SafeCalculator.evaluateBasic("10 / 0"))
        assertNull(SafeCalculator.evaluateBasic("exec('rm -rf /')"))
    }

    @Test
    fun focusTimer_transitionsFromFocusToShortBreakAfterCompletion() {
        val timer = FocusTimerController(focusSeconds = 60, shortBreakSeconds = 30)
        timer.startFocus()
        assertEquals(FocusPhase.FOCUS, timer.currentState().phase)

        val afterBreakTransition = timer.tick(60)
        assertEquals(FocusPhase.SHORT_BREAK, afterBreakTransition.phase)
        assertEquals(1, afterBreakTransition.completedFocusBlocks)
        assertEquals(30, afterBreakTransition.remainingSeconds)
    }
}
