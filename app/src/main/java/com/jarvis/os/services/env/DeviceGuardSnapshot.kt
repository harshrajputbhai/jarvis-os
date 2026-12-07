package com.jarvis.os.services.env

enum class ThermalStateLevel {
    NOMINAL,
    WARM,
    HOT,
    CRITICAL
}

data class DeviceGuardSnapshot(
    val environment: EnvironmentType = EnvironmentType.NON_ROOT,
    val availableRamMb: Long = 2048L,
    val thermalState: ThermalStateLevel = ThermalStateLevel.NOMINAL,
    val batteryPercent: Int = 80,
    val powerSaveMode: Boolean = false
) {
    fun canLoadLocalModel(requiredRamMb: Long): Boolean {
        if (thermalState == ThermalStateLevel.CRITICAL) return false
        if (availableRamMb < requiredRamMb) return false
        return true
    }

    fun recommendedThreads(): Int {
        return when {
            thermalState == ThermalStateLevel.CRITICAL -> 1
            thermalState == ThermalStateLevel.HOT || powerSaveMode -> 2
            thermalState == ThermalStateLevel.WARM -> 3
            else -> 4
        }
    }
}
