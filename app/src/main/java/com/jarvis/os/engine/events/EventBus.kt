package com.jarvis.os.engine.events

data class JarvisEvent(
    val name: String,
    val source: String,
    val payload: Map<String, String> = emptyMap(),
    val timestampMs: Long = System.currentTimeMillis()
)

fun interface JarvisEventListener {
    fun onEvent(event: JarvisEvent)
}

class EventBus {
    private val listeners = ArrayList<JarvisEventListener>()

    @Synchronized
    fun subscribe(listener: JarvisEventListener) {
        if (listener !in listeners) {
            listeners.add(listener)
        }
    }

    @Synchronized
    fun unsubscribe(listener: JarvisEventListener) {
        listeners.remove(listener)
    }

    fun emit(event: JarvisEvent) {
        val snapshot: List<JarvisEventListener> = synchronized(this) { listeners.toList() }
        for (listener in snapshot) {
            listener.onEvent(event)
        }
    }
}
