package com.jarvis.os.services.errors

data class OsErrorEntry(
    val code: String,
    val category: String,
    val userMessage: String,
    val recoverable: Boolean = true
)

object ErrorRegistry {
    private val catalog = mapOf(
        "ACTION_NOT_ALLOWLISTED" to OsErrorEntry("ACTION_NOT_ALLOWLISTED", "ACTION", "Requested action is blocked by policy.", true),
        "ACCESS_LEVEL_LOW" to OsErrorEntry("ACCESS_LEVEL_LOW", "AUTH", "Current access level is too low for this action.", true),
        "MODEL_LOW_RAM" to OsErrorEntry("MODEL_LOW_RAM", "AI", "Not enough free RAM to load selected model.", true),
        "BRIDGE_UNPAIRED" to OsErrorEntry("BRIDGE_UNPAIRED", "BRIDGE", "Bridge device must be paired before commands run.", true),
        "VAULT_INVALID_KEY" to OsErrorEntry("VAULT_INVALID_KEY", "VAULT", "Vault key name is invalid.", true)
    )

    fun resolve(code: String): OsErrorEntry =
        catalog[code] ?: OsErrorEntry(code, "GENERAL", "Operation could not complete ($code).", true)
}
