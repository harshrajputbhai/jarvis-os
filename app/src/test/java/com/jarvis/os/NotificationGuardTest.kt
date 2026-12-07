package com.jarvis.os

import com.jarvis.os.services.notifications.AlertDispatchResult
import com.jarvis.os.services.notifications.AlertPriority
import com.jarvis.os.services.notifications.NotificationGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationGuardTest {
    @Test
    fun notificationGuard_enforcesQuietHoursRateLimitAndCriticalBypass() {
        val guard = NotificationGuard(minIntervalMs = 5_000L)

        val quietSuppressed = guard.dispatch(
            id = "a1",
            rawTitle = "Daily Tip",
            rawBody = "Review notes",
            priority = AlertPriority.NORMAL,
            nowMs = 10_000L,
            quietHoursActive = true
        )
        assertTrue(quietSuppressed is AlertDispatchResult.Suppressed)

        val firstOk = guard.dispatch(
            id = "a2",
            rawTitle = "Task Due",
            rawBody = "Complete sprint",
            priority = AlertPriority.NORMAL,
            nowMs = 10_000L,
            quietHoursActive = false
        )
        assertTrue(firstOk is AlertDispatchResult.Delivered)

        val rateLimited = guard.dispatch(
            id = "a3",
            rawTitle = "Second Ping",
            rawBody = "Too fast",
            priority = AlertPriority.NORMAL,
            nowMs = 11_000L,
            quietHoursActive = false
        )
        assertTrue(rateLimited is AlertDispatchResult.Suppressed)

        val criticalOk = guard.dispatch(
            id = "a4",
            rawTitle = "Thermal Critical",
            rawBody = "Unloading model",
            priority = AlertPriority.CRITICAL,
            nowMs = 11_500L,
            quietHoursActive = true
        )
        assertTrue(criticalOk is AlertDispatchResult.Delivered)
        assertEquals(2, guard.recentAlerts().size)
    }
}
