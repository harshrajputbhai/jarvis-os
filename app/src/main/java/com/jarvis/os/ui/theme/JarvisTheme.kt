package com.jarvis.os.ui.theme

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import org.json.JSONObject

data class JarvisTokenConfig(
    val id: String = "theme.dark",
    val primary: Color = Color(0xFF4EA8DE),
    val surface: Color = Color(0xFF0E131A),
    val accent: Color = Color(0xFF64DFDF),
    val danger: Color = Color(0xFFFF5964),
    val success: Color = Color(0xFF38B000),
    val text: Color = Color(0xFFF1F5F9),
    val glassBlur: Int = 24
)

fun loadTokensFromAssets(context: Context, assetFile: String = "tokens/dark.json"): JarvisTokenConfig {
    return try {
        val raw = context.assets.open(assetFile).bufferedReader().use { it.readText() }
        val root = JSONObject(raw)
        val colorObj = root.optJSONObject("color")
        val blurObj = root.optJSONObject("blur")
        JarvisTokenConfig(
            id = root.optString("id", "theme.dark"),
            primary = parseHexColor(colorObj?.optString("primary"), Color(0xFF4EA8DE)),
            surface = parseHexColor(colorObj?.optString("surface"), Color(0xFF0E131A)),
            accent = parseHexColor(colorObj?.optString("accent"), Color(0xFF64DFDF)),
            danger = parseHexColor(colorObj?.optString("danger"), Color(0xFFFF5964)),
            success = parseHexColor(colorObj?.optString("success"), Color(0xFF38B000)),
            text = parseHexColor(colorObj?.optString("text"), Color(0xFFF1F5F9)),
            glassBlur = blurObj?.optInt("glass", 24) ?: 24
        )
    } catch (_: Exception) {
        JarvisTokenConfig()
    }
}

private fun parseHexColor(hex: String?, fallback: Color): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        Color(android.graphics.Color.parseColor(hex.trim()))
    } catch (_: IllegalArgumentException) {
        fallback
    }
}

@Composable
fun JarvisTheme(
    tokens: JarvisTokenConfig = JarvisTokenConfig(),
    content: @Composable () -> Unit
) {
    val scheme = darkColorScheme(
        primary = tokens.primary,
        surface = tokens.surface,
        background = tokens.surface,
        secondary = tokens.accent,
        onBackground = tokens.text,
        onSurface = tokens.text
    )
    MaterialTheme(
        colorScheme = scheme,
        content = content
    )
}
