package com.jarvis.os.services.flags

data class FeatureFlagStore(
    private val flags: Map<String, Boolean> = defaultFlags()
) {
    fun isEnabled(key: String): Boolean = flags[key] ?: false

    fun withFlag(key: String, enabled: Boolean): FeatureFlagStore {
        val updated = flags.toMutableMap()
        updated[key] = enabled
        return FeatureFlagStore(updated)
    }

    fun allFlags(): Map<String, Boolean> = flags.toMap()

    companion object {
        fun defaultFlags(): Map<String, Boolean> = mapOf(
            "phase0.foundation" to true,
            "phase0.god_mode_inspector" to false,
            "phase1.ai_core" to false,
            "phase2.daily_modules" to false,
            "phase3.study_osint" to false,
            "phase4.voice_vision_wiki" to false,
            "phase5.pc_bridge" to false,
            "phase6.automation_agent" to false
        )
    }
}
