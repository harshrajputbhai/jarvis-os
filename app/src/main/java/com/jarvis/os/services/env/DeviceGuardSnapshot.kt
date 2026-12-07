package com.jarvis.os.services.env

enum class ThermalStateLevel {
    NOMINAL,
    HOT,
    CRITICAL
}

data class DeviceGuardSnapshot(
    val environment: EnvironmentType = EnvironmentType.NON_ROOT,
    val availableRamMb: Long = 2048L,
    val thermalState: ThermalStateLevel = ThermalStateLevel.NOMINAL,
    val powerSaveMode: Boolean = false,
    val cpuCores: Int = 4
) {
    fun canLoadLocalModel(requiredRamMb: Long): Boolean {
        if (thermalState == ThermalStateLevel.CRITICAL) return false
        val safeBudget = (availableRamMb * 0.75).toLong()
        return safeBudget >= requiredRamMb
    }

    fun recommendedThreads(): Int {
        val base = when {
            thermalState == ThermalStateLevel.HOT || powerSaveMode -> 2
            cpuCores >= 6 -> 4
            else -> 2
        }
        return base.coerceIn(1, 8)
    }
}
