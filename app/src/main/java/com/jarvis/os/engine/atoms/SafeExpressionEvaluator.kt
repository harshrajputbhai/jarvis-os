package com.jarvis.os.engine.atoms

object SafeExpressionEvaluator {
    private val supportedTypes = setOf("button", "card", "text", "badge")

    fun isSupportedAtomType(type: String): Boolean = type.trim().lowercase() in supportedTypes

    fun evaluate(
        expr: String,
        capabilities: Set<String> = emptySet(),
        accessLevel: Int = 0,
        flags: Map<String, Boolean> = emptyMap()
    ): Boolean {
        val cleaned = expr.trim()
        val body = if (cleaned.startsWith("expr:", ignoreCase = true)) {
            cleaned.substring(5).trim()
        } else {
            cleaned
        }
        if (body.isEmpty() || body.equals("true", ignoreCase = true)) return true
        if (body.equals("false", ignoreCase = true)) return false

        if (body.startsWith("not ", ignoreCase = true)) {
            return !evaluate(body.substring(4), capabilities, accessLevel, flags)
        }
        if (body.contains(" and ", ignoreCase = true)) {
            return body.split(Regex("(?i)\\s+and\\s+"))
                .all { evaluate(it, capabilities, accessLevel, flags) }
        }
        if (body.contains(" or ", ignoreCase = true)) {
            return body.split(Regex("(?i)\\s+or\\s+"))
                .any { evaluate(it, capabilities, accessLevel, flags) }
        }

        val lvlMatch = Regex("""(?i)^access\.level\s*(>=|<=|>|<|==)\s*(\d+)$""").matchEntire(body)
        if (lvlMatch != null) {
            val op = lvlMatch.groupValues[1]
            val target = lvlMatch.groupValues[2].toIntOrNull() ?: return false
            return when (op) {
                ">=" -> accessLevel >= target
                "<=" -> accessLevel <= target
                ">" -> accessLevel > target
                "<" -> accessLevel < target
                "==" -> accessLevel == target
                else -> false
            }
        }

        if (body.startsWith("cap:", ignoreCase = true)) {
            val capName = body.substring(4).trim()
            return capName in capabilities
        }

        if (body.startsWith("flag:", ignoreCase = true)) {
            val flagKey = body.substring(5).trim()
            return flags[flagKey] ?: false
        }

        return false
    }
}
