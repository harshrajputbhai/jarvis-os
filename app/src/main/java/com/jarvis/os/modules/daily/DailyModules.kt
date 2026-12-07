package com.jarvis.os.modules.daily

import com.jarvis.os.services.security.SecretRedactor

data class QuickNote(
    val id: String,
    val title: String,
    val body: String,
    val tags: List<String> = emptyList(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class TaskItem(
    val id: String,
    val title: String,
    val completed: Boolean = false,
    val priority: Int = 2,
    val dueAtMs: Long? = null
)

class NotesAndTasksRepository {
    private val notes = LinkedHashMap<String, QuickNote>()
    private val tasks = LinkedHashMap<String, TaskItem>()

    fun upsertNote(id: String, rawTitle: String, rawBody: String, tags: List<String> = emptyList()): QuickNote? {
        val cleanId = id.trim()
        val cleanTitle = SecretRedactor.redact(rawTitle.trim()).take(120)
        if (cleanId.isEmpty() || cleanTitle.isEmpty()) return null
        val cleanBody = SecretRedactor.redact(rawBody.trim()).take(4000)
        val cleanTags = tags.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().take(10)
        val note = QuickNote(
            id = cleanId,
            title = cleanTitle,
            body = cleanBody,
            tags = cleanTags
        )
        notes[cleanId] = note
        return note
    }

    fun deleteNote(id: String): Boolean = notes.remove(id.trim()) != null

    fun searchNotes(query: String): List<QuickNote> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return notes.values.toList()
        return notes.values.filter {
            it.title.lowercase().contains(q) ||
                it.body.lowercase().contains(q) ||
                it.tags.any { tag -> tag.contains(q) }
        }
    }

    fun addTask(id: String, rawTitle: String, priority: Int = 2, dueAtMs: Long? = null): TaskItem? {
        val cleanId = id.trim()
        val cleanTitle = SecretRedactor.redact(rawTitle.trim()).take(160)
        if (cleanId.isEmpty() || cleanTitle.isEmpty()) return null
        val task = TaskItem(
            id = cleanId,
            title = cleanTitle,
            completed = false,
            priority = priority.coerceIn(1, 3),
            dueAtMs = dueAtMs
        )
        tasks[cleanId] = task
        return task
    }

    fun toggleTask(id: String): TaskItem? {
        val existing = tasks[id.trim()] ?: return null
        val updated = existing.copy(completed = !existing.completed)
        tasks[updated.id] = updated
        return updated
    }

    fun listTasks(includeCompleted: Boolean = true): List<TaskItem> {
        return tasks.values
            .filter { includeCompleted || !it.completed }
            .sortedWith(compareBy<TaskItem> { it.completed }.thenBy { it.priority })
    }
}
