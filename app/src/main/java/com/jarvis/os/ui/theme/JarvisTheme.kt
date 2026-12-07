package com.jarvis.os.ui.theme

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import org.json.JSONObject

data class JarvisTokenConfig(
    val id: String = "dark",
    val primary: Color = Color(0xFF00E5FF),
    val accent: Color = Color(0xFF64FFDA),
    val surface: Color = Color(0xFF0E141B),
    val text: Color = Color(0xFFE6F1FF),
    val danger: Color = Color(0xFFFF5252)
)

fun loadTokensFromAssets(context: Context, assetPath: String): JarvisTokenConfig {
    val raw = context.assets.open(assetPath).bufferedReader().use { it.readText() }
    val obj = JSONObject(raw)
    fun parseHex(key: String, fallback: Long): Color {
        val hex = obj.optString(key, "").trim()
        return if (hex.startsWith("#")) {
            val cleaned = hex.removePrefix("#")
            val full = if (cleaned.length == 6) "FF$cleaned" else cleaned
            Color(full.toLong(16))
        } else {
            Color(fallback)
        }
    }
    return JarvisTokenConfig(
        id = obj.optString("id", "dark"),
        primary = parseHex("primary", 0xFF00E5FF),
        accent = parseHex("accent", 0xFF64FFDA),
        surface = parseHex("surface", 0xFF0E141B),
        text = parseHex("text", 0xFFE6F1FF),
        danger = parseHex("danger", 0xFFFF5252)
    )
}

@Composable
fun JarvisTheme(
    tokens: JarvisTokenConfig,
    content: @Composable () -> Unit
) {
    val scheme = darkColorScheme(
        primary = tokens.primary,
        secondary = tokens.accent,
        background = tokens.surface,
        surface = tokens.surface,
        onPrimary = Color.Black,
        onSecondary = Color.Black,
        onBackground = tokens.text,
        onSurface = tokens.text,
        error = tokens.danger
    )
    MaterialTheme(
        colorScheme = scheme,
        content = content
    )
}
