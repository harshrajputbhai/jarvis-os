package com.jarvis.os.engine.errors

enum class ErrorCategory {
    SCHEMA,
    AUTHORIZATION,
    SECURITY,
    STORAGE,
    RUNTIME
}

data class JarvisError(
    val code: String,
    val category: ErrorCategory,
    val userMessage: String,
    val recoverable: Boolean = true
)

object ErrorRegistry {
    val ATOM_INVALID_SCHEMA = JarvisError(
        code = "ERR_ATOM_SCHEMA",
        category = ErrorCategory.SCHEMA,
        userMessage = "Atom definition failed schema validation.",
        recoverable = true
    )
    val ACTION_UNAUTHORIZED = JarvisError(
        code = "ERR_ACTION_AUTH",
        category = ErrorCategory.AUTHORIZATION,
        userMessage = "Action blocked by capability, level, or confirmation policy.",
        recoverable = true
    )
    val PIN_LOCKED_OUT = JarvisError(
        code = "ERR_PIN_BACKOFF",
        category = ErrorCategory.SECURITY,
        userMessage = "Too many failed PIN attempts. Try again after cooldown.",
        recoverable = true
    )
    val BACKUP_INTEGRITY_FAILED = JarvisError(
        code = "ERR_BACKUP_HASH",
        category = ErrorCategory.STORAGE,
        userMessage = "Backup integrity check failed.",
        recoverable = true
    )
    val RUNTIME_CRASH_CONTAINED = JarvisError(
        code = "ERR_RUNTIME_CONTAINED",
        category = ErrorCategory.RUNTIME,
        userMessage = "Non-critical component error contained safely.",
        recoverable = true
    )
}
