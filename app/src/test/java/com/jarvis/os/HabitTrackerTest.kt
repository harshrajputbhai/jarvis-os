package com.jarvis.os

import com.jarvis.os.modules.habits.HabitTrackerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class HabitTrackerTest {
    @Test
    fun habitTracker_computesConsecutiveDayStreaksAccurately() {
        val engine = HabitTrackerEngine()
        val created = engine.createHabit("h1", "Systems Reading 45m")
        assertNotNull(created)

        engine.markCompleted("h1", 10)
        engine.markCompleted("h1", 11)
        val afterDay12 = engine.markCompleted("h1", 12)

        assertNotNull(afterDay12)
        assertEquals(3, afterDay12!!.currentStreak(asOfDayIndex = 12))
        assertEquals(0, afterDay12.currentStreak(asOfDayIndex = 14))
        assertEquals(1, engine.listHabits().size)
    }
}
