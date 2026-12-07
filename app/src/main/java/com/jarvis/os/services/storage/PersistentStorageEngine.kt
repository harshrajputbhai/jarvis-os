package com.jarvis.os.services.storage

import com.jarvis.os.modules.daily.NotesAndTasksRepository
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class PersistentStorageEngine(private val baseDir: File) {
    private val stateFile = File(baseDir, "jarvis_daily_state.json")

    fun saveDailyState(repo: NotesAndTasksRepository): Boolean {
        return try {
            if (!baseDir.exists()) baseDir.mkdirs()
            val root = JSONObject()

            val notesArr = JSONArray()
            for (note in repo.searchNotes("")) {
                val obj = JSONObject()
                obj.put("id", note.id)
                obj.put("title", note.title)
                obj.put("body", note.body)
                obj.put("tags", JSONArray(note.tags))
                notesArr.put(obj)
            }
            root.put("notes", notesArr)

            val tasksArr = JSONArray()
            for (task in repo.listTasks(includeCompleted = true)) {
                val obj = JSONObject()
                obj.put("id", task.id)
                obj.put("title", task.title)
                obj.put("completed", task.completed)
                obj.put("priority", task.priority)
                tasksArr.put(obj)
            }
            root.put("tasks", tasksArr)

            val tmpFile = File(baseDir, "jarvis_daily_state.json.tmp")
            tmpFile.writeText(root.toString(2), Charsets.UTF_8)
            if (stateFile.exists()) stateFile.delete()
            tmpFile.renameTo(stateFile)
        } catch (_: Exception) {
            false
        }
    }

    fun restoreDailyState(repo: NotesAndTasksRepository): Boolean {
        if (!stateFile.exists()) return false
        return try {
            val raw = stateFile.readText(Charsets.UTF_8)
            val root = JSONObject(raw)

            val notesArr = root.optJSONArray("notes") ?: JSONArray()
            for (i in 0 until notesArr.length()) {
                val obj = notesArr.optJSONObject(i) ?: continue
                val tagsArr = obj.optJSONArray("tags") ?: JSONArray()
                val tags = (0 until tagsArr.length()).mapNotNull { idx -> tagsArr.optString(idx, null) }
                repo.upsertNote(
                    id = obj.optString("id", ""),
                    rawTitle = obj.optString("title", ""),
                    rawBody = obj.optString("body", ""),
                    tags = tags
                )
            }

            val tasksArr = root.optJSONArray("tasks") ?: JSONArray()
            for (i in 0 until tasksArr.length()) {
                val obj = tasksArr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "")
                val added = repo.addTask(
                    id = id,
                    rawTitle = obj.optString("title", ""),
                    priority = obj.optInt("priority", 2)
                )
                if (added != null && obj.optBoolean("completed", false)) {
                    repo.toggleTask(id)
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }
    fun writeString(key: String, value: String): Boolean {
        return try {
            if (!baseDir.exists()) baseDir.mkdirs()
            File(baseDir, "$key.txt").writeText(value, Charsets.UTF_8)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun readString(key: String): String? {
        return try {
            val f = File(baseDir, "$key.txt")
            if (f.exists()) f.readText(Charsets.UTF_8) else null
        } catch (_: Exception) {
            null
        }
    }
}
