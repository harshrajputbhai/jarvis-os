package com.jarvis.os.engine.state

data class OsEvent(
    val topic: String,
    val payload: Map<String, String> = emptyMap(),
    val timestampMs: Long = System.currentTimeMillis()
)

class EventBus {
    private val listeners = ArrayList<(OsEvent) -> Unit>()
    private val history = ArrayList<OsEvent>()

    fun subscribe(listener: (OsEvent) -> Unit) {
        listeners.add(listener)
    }

    fun publish(event: OsEvent) {
        history.add(event)
        if (history.size > 200) {
            history.removeAt(0)
        }
        for (l in listeners.toList()) {
            l(event)
        }
    }

    fun recentEvents(limit: Int = 20): List<OsEvent> =
        history.takeLast(limit.coerceAtLeast(1))
}
