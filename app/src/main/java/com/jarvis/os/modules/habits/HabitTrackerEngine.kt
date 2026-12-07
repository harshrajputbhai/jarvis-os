package com.jarvis.os.modules.habits

import com.jarvis.os.services.security.SecretRedactor

data class HabitEntry(
    val id: String,
    val title: String,
    val completedDayIndices: Set<Int> = emptySet()
) {
    fun currentStreak(asOfDayIndex: Int): Int {
        var streak = 0
        var day = asOfDayIndex
        while (day in completedDayIndices) {
            streak++
            day--
        }
        return streak
    }
}

class HabitTrackerEngine {
    private val habits = LinkedHashMap<String, HabitEntry>()

    fun createHabit(id: String, rawTitle: String): HabitEntry? {
        val cleanId = id.trim()
        val cleanTitle = SecretRedactor.redact(rawTitle.trim())
        if (cleanId.isEmpty() || cleanTitle.isEmpty()) return null
        val entry = HabitEntry(id = cleanId, title = cleanTitle)
        habits[cleanId] = entry
        return entry
    }

    fun markCompleted(id: String, dayIndex: Int): HabitEntry? {
        val existing = habits[id.trim()] ?: return null
        if (dayIndex < 0) return existing
        val updated = existing.copy(completedDayIndices = existing.completedDayIndices + dayIndex)
        habits[existing.id] = updated
        return updated
    }

    fun listHabits(): List<HabitEntry> = habits.values.toList()
}
