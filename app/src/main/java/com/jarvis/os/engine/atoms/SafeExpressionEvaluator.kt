package com.jarvis.os.engine.atoms

/**
 * Safe, read-only expression evaluator for Atom visibility/enabled conditions.
 * No code execution, no loops, no I/O.
 */
object SafeExpressionEvaluator {
    private val allowedTypes = setOf(
        "container", "row", "column", "stack", "grid", "list", "scroll", "spacer",
        "text", "icon", "image", "divider", "badge",
        "button", "icon_button", "text_field", "toggle", "slider", "chip", "select",
        "card", "glass_card", "sheet", "drawer", "dialog",
        "hud_core", "wave", "chart", "terminal", "webview"
    )

    fun isSupportedAtomType(type: String): Boolean = type.trim().lowercase() in allowedTypes

    fun evaluate(
        expr: String,
        capabilities: Set<String> = emptySet(),
        accessLevel: Int = 0,
        flags: Map<String, Boolean> = emptyMap(),
        depth: Int = 0
    ): Boolean {
        if (depth > 8) return false
        val cleaned = expr.trim()
        val body = when {
            cleaned.startsWith("expr:", ignoreCase = true) -> cleaned.substringAfter(":").trim()
            else -> cleaned
        }
        return when {
            body.equals("true", ignoreCase = true) -> true
            body.equals("false", ignoreCase = true) -> false
            body.startsWith("not(") && body.endsWith(")") -> {
                val inner = body.removePrefix("not(").removeSuffix(")").trim()
                !evaluate(inner, capabilities, accessLevel, flags, depth + 1)
            }
            body.startsWith("and(") && body.endsWith(")") -> {
                val parts = splitTopLevelArgs(body.removePrefix("and(").removeSuffix(")"))
                parts.isNotEmpty() && parts.all { evaluate(it, capabilities, accessLevel, flags, depth + 1) }
            }
            body.startsWith("or(") && body.endsWith(")") -> {
                val parts = splitTopLevelArgs(body.removePrefix("or(").removeSuffix(")"))
                parts.any { evaluate(it, capabilities, accessLevel, flags, depth + 1) }
            }
            body.startsWith("env.has(") && body.endsWith(")") -> {
                val cap = body.removePrefix("env.has(").removeSuffix(")").trim().trim('\'', '"')
                cap in capabilities
            }
            body.startsWith("access.level>=") -> {
                val threshold = body.removePrefix("access.level>=").trim().toIntOrNull() ?: 100
                accessLevel >= threshold
            }
            body.startsWith("flag.") && body.contains("==") -> {
                val parts = body.split("==", limit = 2)
                val flagKey = parts[0].removePrefix("flag.").trim()
                val expected = parts[1].trim().equals("true", ignoreCase = true)
                (flags[flagKey] ?: false) == expected
            }
            else -> false
        }
    }

    private fun splitTopLevelArgs(input: String): List<String> {
        val result = ArrayList<String>()
        val current = StringBuilder()
        var parenDepth = 0
        for (ch in input) {
            when (ch) {
                '(' -> {
                    parenDepth++
                    current.append(ch)
                }
                ')' -> {
                    parenDepth = (parenDepth - 1).coerceAtLeast(0)
                    current.append(ch)
                }
                ',' -> {
                    if (parenDepth == 0) {
                        val token = current.toString().trim()
                        if (token.isNotEmpty()) result.add(token)
                        current.clear()
                    } else {
                        current.append(ch)
                    }
                }
                else -> current.append(ch)
            }
        }
        val tail = current.toString().trim()
        if (tail.isNotEmpty()) result.add(tail)
        return result
    }
}
