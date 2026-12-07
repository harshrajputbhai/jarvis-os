package com.jarvis.os.engine.capabilities

enum class LockState {
    UNLOCKED,
    LOCKED_PERMISSION,
    LOCKED_ENVIRONMENT,
    LOCKED_POLICY
}

data class CapabilityEntry(
    val id: String,
    val description: String,
    val state: LockState
)

class CapabilityRegistry {
    private val entries = LinkedHashMap<String, CapabilityEntry>()

    fun register(id: String, description: String, state: LockState) {
        val cleanId = id.trim()
        if (cleanId.isEmpty()) return
        entries[cleanId] = CapabilityEntry(cleanId, description.trim(), state)
    }

    fun stateOf(id: String): LockState =
        entries[id.trim()]?.state ?: LockState.LOCKED_POLICY

    fun unlockedSet(): Set<String> =
        entries.values.filter { it.state == LockState.UNLOCKED }.map { it.id }.toSet()

    fun listAll(): List<CapabilityEntry> = entries.values.toList()
}
