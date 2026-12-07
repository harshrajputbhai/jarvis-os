package com.jarvis.os.modules.clipboard

import com.jarvis.os.services.security.SecretRedactor

data class ClipboardSnippet(
    val id: String,
    val content: String,
    val pinned: Boolean = false,
    val timestampMs: Long
)

class ClipboardVaultEngine(private val maxEntries: Int = 30) {
    private val items = ArrayList<ClipboardSnippet>()

    fun recordClip(
        id: String,
        rawText: String,
        nowMs: Long = System.currentTimeMillis()
    ): ClipboardSnippet? {
        val cleanId = id.trim()
        val trimmed = rawText.trim()
        if (cleanId.isEmpty() || trimmed.isEmpty()) return null

        val safeText = SecretRedactor.redact(trimmed.take(2000))
        items.removeAll { it.id == cleanId }
        val entry = ClipboardSnippet(
            id = cleanId,
            content = safeText,
            pinned = false,
            timestampMs = nowMs
        )
        items.add(0, entry)
        trimUnpinned()
        return entry
    }

    fun togglePin(id: String): ClipboardSnippet? {
        val idx = items.indexOfFirst { it.id == id.trim() }
        if (idx < 0) return null
        val updated = items[idx].copy(pinned = !items[idx].pinned)
        items[idx] = updated
        return updated
    }

    fun search(query: String): List<ClipboardSnippet> {
        val q = query.trim().lowercase()
        val ordered = items.sortedWith(
            compareByDescending<ClipboardSnippet> { it.pinned }
                .thenByDescending { it.timestampMs }
        )
        if (q.isEmpty()) return ordered
        return ordered.filter { it.content.lowercase().contains(q) }
    }

    fun clearUnpinned() {
        items.removeAll { !it.pinned }
    }

    private fun trimUnpinned() {
        while (items.size > maxEntries.coerceAtLeast(5)) {
            val lastUnpinnedIdx = items.indexOfLast { !it.pinned }
            if (lastUnpinnedIdx >= 0) {
                items.removeAt(lastUnpinnedIdx)
            } else {
                items.removeAt(items.lastIndex)
            }
        }
    }
}
