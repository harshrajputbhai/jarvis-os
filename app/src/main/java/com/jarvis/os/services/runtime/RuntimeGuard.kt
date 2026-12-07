package com.jarvis.os.services.runtime

import com.jarvis.os.engine.errors.ErrorRegistry
import com.jarvis.os.engine.errors.JarvisError
import com.jarvis.os.services.security.SecretRedactor

sealed class GuardOutcome<out T> {
    data class Success<T>(val value: T) : GuardOutcome<T>()
    data class ContainedFailure(
        val error: JarvisError,
        val redactedDetail: String
    ) : GuardOutcome<Nothing>()
}

object RuntimeGuard {
    fun <T> runSafely(
        componentName: String,
        fallbackError: JarvisError = ErrorRegistry.RUNTIME_CRASH_CONTAINED,
        block: () -> T
    ): GuardOutcome<T> {
        return try {
            GuardOutcome.Success(block())
        } catch (ex: Throwable) {
            val cleanMsg = SecretRedactor.redact(ex.message ?: "unexpected error")
            GuardOutcome.ContainedFailure(
                error = fallbackError,
                redactedDetail = "[$componentName] $cleanMsg"
            )
        }
    }
}
