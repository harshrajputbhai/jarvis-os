package com.jarvis.os.services.runtime

sealed class GuardOutcome<out T> {
    data class Success<T>(val value: T) : GuardOutcome<T>()
    data class ContainedFailure(val tag: String, val errorMessage: String) : GuardOutcome<Nothing>()
}

object RuntimeGuard {
    inline fun <T> runSafely(tag: String, block: () -> T): GuardOutcome<T> {
        return try {
            GuardOutcome.Success(block())
        } catch (ex: Throwable) {
            GuardOutcome.ContainedFailure(tag, ex.message ?: ex::class.java.simpleName)
        }
    }
}
