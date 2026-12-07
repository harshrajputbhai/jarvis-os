package com.jarvis.os.services.telemetry

import com.jarvis.os.services.env.DeviceGuardSnapshot
import com.jarvis.os.services.env.EnvironmentType
import com.jarvis.os.services.env.ThermalStateLevel

data class BatteryTelemetry(
    val batteryPercent: Int,
    val isCharging: Boolean,
    val temperatureCelsius: Float
)

data class TelemetryAssessment(
    val telemetry: BatteryTelemetry,
    val powerSaveRecommended: Boolean,
    val derivedThermalState: ThermalStateLevel,
    val statusSummary: String
)

object DeviceTelemetryMonitor {
    fun assess(
        batteryPercent: Int,
        isCharging: Boolean,
        temperatureCelsius: Float
    ): TelemetryAssessment {
        val clampedPct = batteryPercent.coerceIn(0, 100)
        val clampedTemp = temperatureCelsius.coerceIn(-20f, 95f)

        val thermal = when {
            clampedTemp >= 45.0f -> ThermalStateLevel.CRITICAL
            clampedTemp >= 39.5f -> ThermalStateLevel.HOT
            else -> ThermalStateLevel.NOMINAL
        }
        val powerSave = (!isCharging && clampedPct <= 20) || thermal != ThermalStateLevel.NOMINAL

        val clean = BatteryTelemetry(
            batteryPercent = clampedPct,
            isCharging = isCharging,
            temperatureCelsius = clampedTemp
        )
        val summary = "Battery=$clampedPct% (charging=$isCharging) • Temp=${clampedTemp}C • Thermal=${thermal.name}"
        return TelemetryAssessment(
            telemetry = clean,
            powerSaveRecommended = powerSave,
            derivedThermalState = thermal,
            statusSummary = summary
        )
    }

    fun toGuardSnapshot(
        assessment: TelemetryAssessment,
        availableRamMb: Long,
        environment: EnvironmentType = EnvironmentType.NON_ROOT,
        cpuCores: Int = 4
    ): DeviceGuardSnapshot = DeviceGuardSnapshot(
        environment = environment,
        availableRamMb = availableRamMb.coerceAtLeast(256L),
        thermalState = assessment.derivedThermalState,
        powerSaveMode = assessment.powerSaveRecommended,
        cpuCores = cpuCores.coerceIn(1, 16)
    )
}
