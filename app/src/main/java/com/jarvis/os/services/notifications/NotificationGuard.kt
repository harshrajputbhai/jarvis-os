package com.jarvis.os.services.notifications

import com.jarvis.os.services.security.SecretRedactor

enum class AlertPriority {
    LOW,
    NORMAL,
    HIGH,
    CRITICAL
}

data class JarvisAlert(
    val id: String,
    val title: String,
    val body: String,
    val priority: AlertPriority,
    val timestampMs: Long
)

sealed class AlertDispatchResult {
    data class Delivered(val alert: JarvisAlert) : AlertDispatchResult()
    data class Suppressed(val code: String, val reason: String) : AlertDispatchResult()
}

class NotificationGuard(
    private val minIntervalMs: Long = 2_000L,
    private val maxHistory: Int = 50
) {
    private val delivered = ArrayList<JarvisAlert>()
    private var lastDispatchMs: Long = -1L

    fun dispatch(
        id: String,
        rawTitle: String,
        rawBody: String,
        priority: AlertPriority = AlertPriority.NORMAL,
        nowMs: Long = System.currentTimeMillis(),
        quietHoursActive: Boolean = false
    ): AlertDispatchResult {
        val cleanId = id.trim()
        if (cleanId.isEmpty() || rawTitle.isBlank()) {
            return AlertDispatchResult.Suppressed("ALERT_INVALID", "Alert ID or title is empty.")
        }
        if (quietHoursActive && priority != AlertPriority.CRITICAL) {
            return AlertDispatchResult.Suppressed("ALERT_QUIET_HOURS", "Non-critical alert suppressed during quiet hours.")
        }
        if (priority != AlertPriority.CRITICAL && lastDispatchMs >= 0L && (nowMs - lastDispatchMs) < minIntervalMs) {
            return AlertDispatchResult.Suppressed("ALERT_RATE_LIMITED", "Alert dispatched too quickly.")
        }

        val alert = JarvisAlert(
            id = cleanId,
            title = SecretRedactor.redact(rawTitle.trim()),
            body = SecretRedactor.redact(rawBody.trim()),
            priority = priority,
            timestampMs = nowMs
        )
        delivered.add(alert)
        lastDispatchMs = nowMs
        while (delivered.size > maxHistory.coerceAtLeast(5)) {
            delivered.removeAt(0)
        }
        return AlertDispatchResult.Delivered(alert)
    }

    fun recentAlerts(): List<JarvisAlert> = delivered.toList()
}
