package com.jarvis.os.engine.state

import com.jarvis.os.services.env.EnvironmentType

data class OsUiState(
    val activeRoute: String = "home",
    val environment: EnvironmentType = EnvironmentType.NON_ROOT,
    val accessLevel: Int = 20,
    val offlineMode: Boolean = true,
    val vaultLocked: Boolean = true,
    val statusMessage: String = "Phase 0 ready"
)

sealed class OsAction {
    data class Navigate(val route: String) : OsAction()
    data class SetAccessLevel(val level: Int) : OsAction()
    data class SetOfflineMode(val enabled: Boolean) : OsAction()
    data class SetVaultLocked(val locked: Boolean) : OsAction()
    data class SetEnvironment(val env: EnvironmentType) : OsAction()
    data class SetStatus(val message: String) : OsAction()
}

class StateStore(initial: OsUiState = OsUiState()) {
    private var current: OsUiState = initial

    fun state(): OsUiState = current

    fun dispatch(action: OsAction): OsUiState {
        current = when (action) {
            is OsAction.Navigate -> current.copy(
                activeRoute = action.route.trim().ifEmpty { "home" },
                statusMessage = "Route -> ${action.route.trim().ifEmpty { "home" }}"
            )
            is OsAction.SetAccessLevel -> current.copy(
                accessLevel = action.level.coerceIn(0, 100),
                statusMessage = "Access level -> ${action.level.coerceIn(0, 100)}%"
            )
            is OsAction.SetOfflineMode -> current.copy(
                offlineMode = action.enabled,
                statusMessage = "Offline mode -> ${action.enabled}"
            )
            is OsAction.SetVaultLocked -> current.copy(
                vaultLocked = action.locked,
                statusMessage = if (action.locked) "Vault locked" else "Vault unlocked"
            )
            is OsAction.SetEnvironment -> current.copy(
                environment = action.env,
                statusMessage = "Environment -> ${action.env.name}"
            )
            is OsAction.SetStatus -> current.copy(
                statusMessage = action.message
            )
        }
        return current
    }
}
