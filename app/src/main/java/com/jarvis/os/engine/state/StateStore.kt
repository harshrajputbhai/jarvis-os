package com.jarvis.os.engine.state

import com.jarvis.os.services.env.EnvironmentType

data class OsUiState(
    val activeRoute: String = "home",
    val environment: EnvironmentType = EnvironmentType.NON_ROOT,
    val accessLevel: Int = 20,
    val offlineMode: Boolean = true,
    val vaultLocked: Boolean = true,
    val statusMessage: String = "Ready"
)

sealed class OsAction {
    data class Navigate(val route: String) : OsAction()
    data class SetAccessLevel(val level: Int) : OsAction()
    data class SetVaultLocked(val locked: Boolean) : OsAction()
    data class SetStatus(val message: String) : OsAction()
}

class StateStore(
    initialState: OsUiState = OsUiState(),
    private val eventBus: EventBus = EventBus()
) {
    private var current: OsUiState = initialState

    fun state(): OsUiState = current

    fun dispatch(action: OsAction): OsUiState {
        current = when (action) {
            is OsAction.Navigate -> {
                val r = action.route.trim().ifEmpty { "home" }
                eventBus.publish(OsEvent("NAVIGATE", mapOf("route" to r)))
                current.copy(activeRoute = r)
            }
            is OsAction.SetAccessLevel -> {
                val lvl = action.level.coerceIn(0, 100)
                eventBus.publish(OsEvent("ACCESS_LEVEL", mapOf("level" to lvl.toString())))
                current.copy(accessLevel = lvl)
            }
            is OsAction.SetVaultLocked -> {
                eventBus.publish(OsEvent("VAULT_LOCK", mapOf("locked" to action.locked.toString())))
                current.copy(vaultLocked = action.locked)
            }
            is OsAction.SetStatus -> current.copy(statusMessage = action.message)
        }
        return current
    }
}
