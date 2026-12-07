package com.jarvis.os.services.env

enum class EnvironmentType {
    NON_ROOT,
    SHIZUKU,
    ROOT
}

sealed class LockState {
    data object Unlocked : LockState()
    data class LockedEnv(val requiredEnv: EnvironmentType, val reason: String) : LockState()
    data class LockedLevel(val requiredLevel: Int, val currentLevel: Int, val reason: String) : LockState()
    data class LockedPermission(val permission: String, val reason: String) : LockState()
    data class LockedFlag(val flagName: String, val reason: String) : LockState()
    data class Disabled(val reason: String) : LockState()
}

data class CapabilitySpec(
    val id: String,
    val requiredEnv: EnvironmentType? = null,
    val minAccessLevel: Int = 0,
    val requiredPermission: String? = null,
    val featureFlag: String? = null,
    val enabledByUser: Boolean = true
)

object CapabilityRegistry {
    fun evaluate(
        spec: CapabilitySpec,
        currentEnv: EnvironmentType,
        accessLevel: Int,
        grantedPermissions: Set<String>,
        flags: Map<String, Boolean>
    ): LockState {
        if (!spec.enabledByUser) {
            return LockState.Disabled("Feature '${spec.id}' is disabled by user.")
        }
        spec.featureFlag?.let { flag ->
            if (flags[flag] != true) {
                return LockState.LockedFlag(flag, "Feature flag '$flag' is off.")
            }
        }
        spec.requiredEnv?.let { reqEnv ->
            if (reqEnv == EnvironmentType.ROOT && currentEnv != EnvironmentType.ROOT) {
                return LockState.LockedEnv(reqEnv, "Root environment required.")
            }
            if (reqEnv == EnvironmentType.SHIZUKU &&
                currentEnv != EnvironmentType.SHIZUKU &&
                currentEnv != EnvironmentType.ROOT
            ) {
                return LockState.LockedEnv(reqEnv, "Shizuku or Root environment required.")
            }
        }
        spec.requiredPermission?.let { perm ->
            if (perm !in grantedPermissions) {
                return LockState.LockedPermission(perm, "Permission '$perm' required.")
            }
        }
        if (accessLevel < spec.minAccessLevel) {
            return LockState.LockedLevel(
                requiredLevel = spec.minAccessLevel,
                currentLevel = accessLevel,
                reason = "Access level ${spec.minAccessLevel}% required (current: $accessLevel%)."
            )
        }
        return LockState.Unlocked
    }
}
