package com.jarvis.os.services.flags

class FeatureFlagStore {
    private val flags = LinkedHashMap<String, Boolean>().apply {
        put("phase0.foundation", true)
        put("phase1.ai_core", false)
        put("phase2.daily_modules", true)
        put("phase6.automation_dry_run", true)
    }

    fun setFlag(key: String, enabled: Boolean) {
        flags[key.trim()] = enabled
    }

    fun isEnabled(key: String): Boolean = flags[key.trim()] ?: false
}
