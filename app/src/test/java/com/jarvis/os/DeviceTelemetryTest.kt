package com.jarvis.os

import com.jarvis.os.services.env.ThermalStateLevel
import com.jarvis.os.services.telemetry.DeviceTelemetryMonitor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceTelemetryTest {
    @Test
    fun telemetryMonitor_derivesThermalAndPowerSaveGuardSnapshots() {
        val nominal = DeviceTelemetryMonitor.assess(
            batteryPercent = 78,
            isCharging = false,
            temperatureCelsius = 33.5f
        )
        assertEquals(ThermalStateLevel.NOMINAL, nominal.derivedThermalState)
        assertFalse(nominal.powerSaveRecommended)

        val hotLowBattery = DeviceTelemetryMonitor.assess(
            batteryPercent = 14,
            isCharging = false,
            temperatureCelsius = 46.2f
        )
        assertEquals(ThermalStateLevel.CRITICAL, hotLowBattery.derivedThermalState)
        assertTrue(hotLowBattery.powerSaveRecommended)

        val guard = DeviceTelemetryMonitor.toGuardSnapshot(hotLowBattery, availableRamMb = 4096L)
        assertFalse(guard.canLoadLocalModel(requiredRamMb = 1536L))
    }
}
