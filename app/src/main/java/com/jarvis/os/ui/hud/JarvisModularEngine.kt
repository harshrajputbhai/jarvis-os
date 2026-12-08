package com.jarvis.os.ui.hud

import android.content.Context
import android.graphics.Typeface
import android.os.Environment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class ThemeAtoms(
    val bgVoid: Long = 0xFF040911,
    val cardSurface: Long = 0xCC0A1626,
    val primaryGlow: Long = 0xFF00E5FF,
    val secondaryAlert: Long = 0xFFFFB300,
    val dangerCrimson: Long = 0xFFFF1744,
    val textPrimary: Long = 0xFFE6F7FF,
    val textMuted: Long = 0xFF7FA6C4,
    val borderStrokeDp: Float = 1.2f,
    val cornerRadiusDp: Float = 10f,
    val gridAlpha: Float = 0.08f,
    val customFontName: String = "MONOSPACE"
)

data class ExternalModule(
    val id: String,
    val name: String,
    val trigger: String,
    val responseOrPrompt: String,
    val enabled: Boolean = true
)

object JarvisModularEngine {
    fun baseDir(context: Context): File {
        val ext = Environment.getExternalStorageDirectory()
        val dir = File(ext, "JARVIS_OS")
        return if (dir.exists() || dir.mkdirs()) dir else File(context.filesDir, "JARVIS_OS").apply { mkdirs() }
    }

    fun ensureWorkspace(context: Context): File {
        val root = baseDir(context)
        File(root, "fonts").mkdirs()
        File(root, "modules").mkdirs()
        File(root, "voices").mkdirs()
        File(root, "memory").mkdirs()

        val themeFile = File(root, "theme_atoms.json")
        if (!themeFile.exists()) {
            saveThemeAtoms(context, ThemeAtoms())
        }
        val sampleMod = File(root, "modules/tactical_core.json")
        if (!sampleMod.exists()) {
            val obj = JSONObject().apply {
                put("id", "mod_combat_diag")
                put("name", "Mark-VII Combat Diagnostics")
                put("trigger", "combat scan")
                put("responseOrPrompt", "All Mark-VII subsystems nominal. Thermal envelope stable. External module slot active.")
                put("enabled", true)
            }
            sampleMod.writeText(obj.toString(2))
        }
        val memFile = File(root, "memory/jarvis_memory.json")
        if (!memFile.exists()) {
            memFile.writeText(JSONArray().put("Commander: Harsh Rajput | Device: Galaxy M35 5G").toString(2))
        }
        return root
    }

    fun loadThemeAtoms(context: Context): ThemeAtoms {
        return try {
            val f = File(ensureWorkspace(context), "theme_atoms.json")
            val j = JSONObject(f.readText())
            ThemeAtoms(
                bgVoid = parseHex(j.optString("bgVoid", "040911"), 0xFF040911),
                cardSurface = parseHex(j.optString("cardSurface", "CC0A1626"), 0xCC0A1626),
                primaryGlow = parseHex(j.optString("primaryGlow", "00E5FF"), 0xFF00E5FF),
                secondaryAlert = parseHex(j.optString("secondaryAlert", "FFB300"), 0xFFFFB300),
                dangerCrimson = parseHex(j.optString("dangerCrimson", "FF1744"), 0xFFFF1744),
                textPrimary = parseHex(j.optString("textPrimary", "E6F7FF"), 0xFFE6F7FF),
                textMuted = parseHex(j.optString("textMuted", "7FA6C4"), 0xFF7FA6C4),
                borderStrokeDp = j.optDouble("borderStrokeDp", 1.2).toFloat().coerceIn(0f, 6f),
                cornerRadiusDp = j.optDouble("cornerRadiusDp", 10.0).toFloat().coerceIn(0f, 32f),
                gridAlpha = j.optDouble("gridAlpha", 0.08).toFloat().coerceIn(0f, 0.5f),
                customFontName = j.optString("customFontName", "MONOSPACE")
            )
        } catch (_: Exception) {
            ThemeAtoms()
        }
    }

    fun saveThemeAtoms(context: Context, atoms: ThemeAtoms) {
        val f = File(ensureWorkspace(context), "theme_atoms.json")
        val j = JSONObject().apply {
            put("bgVoid", String.format("%08X", atoms.bgVoid))
            put("cardSurface", String.format("%08X", atoms.cardSurface))
            put("primaryGlow", String.format("%08X", atoms.primaryGlow))
            put("secondaryAlert", String.format("%08X", atoms.secondaryAlert))
            put("dangerCrimson", String.format("%08X", atoms.dangerCrimson))
            put("textPrimary", String.format("%08X", atoms.textPrimary))
            put("textMuted", String.format("%08X", atoms.textMuted))
            put("borderStrokeDp", atoms.borderStrokeDp.toDouble())
            put("cornerRadiusDp", atoms.cornerRadiusDp.toDouble())
            put("gridAlpha", atoms.gridAlpha.toDouble())
            put("customFontName", atoms.customFontName)
        }
        f.writeText(j.toString(2))
    }

    fun parseHex(raw: String, fallback: Long): Long {
        val clean = raw.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
        return try {
            when (clean.length) {
                6 -> 0xFF000000L or clean.toLong(16)
                8 -> clean.toLong(16)
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }

    fun listExternalFonts(context: Context): List<String> {
        val dir = File(ensureWorkspace(context), "fonts")
        val files = dir.listFiles()?.filter { it.extension.lowercase() in listOf("ttf", "otf") }?.map { it.name } ?: emptyList()
        return listOf("MONOSPACE", "SANS_SERIF", "SERIF") + files
    }

    fun resolveFontFamily(context: Context, fontName: String): FontFamily {
        return when (fontName.uppercase()) {
            "MONOSPACE" -> FontFamily.Monospace
            "SANS_SERIF" -> FontFamily.SansSerif
            "SERIF" -> FontFamily.Serif
            else -> {
                val f = File(File(ensureWorkspace(context), "fonts"), fontName)
                if (f.exists()) {
                    try {
                        FontFamily(Typeface.createFromFile(f))
                    } catch (_: Exception) {
                        FontFamily.Monospace
                    }
                } else FontFamily.Monospace
            }
        }
    }

    fun loadExternalModules(context: Context): List<ExternalModule> {
        val dir = File(ensureWorkspace(context), "modules")
        val list = mutableListOf<ExternalModule>()
        dir.listFiles()?.filter { it.extension.lowercase() == "json" }?.forEach { file ->
            try {
                val j = JSONObject(file.readText())
                list.add(
                    ExternalModule(
                        id = j.optString("id", file.nameWithoutExtension),
                        name = j.optString("name", file.nameWithoutExtension),
                        trigger = j.optString("trigger", "").lowercase(),
                        responseOrPrompt = j.optString("responseOrPrompt", ""),
                        enabled = j.optBoolean("enabled", true)
                    )
                )
            } catch (_: Exception) { }
        }
        return list
    }

    fun addExternalModule(context: Context, name: String, trigger: String, response: String) {
        val dir = File(ensureWorkspace(context), "modules")
        val safeId = name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "custom_mod" }
        val j = JSONObject().apply {
            put("id", safeId)
            put("name", name.trim())
            put("trigger", trigger.trim().lowercase())
            put("responseOrPrompt", response.trim())
            put("enabled", true)
        }
        File(dir, "$safeId.json").writeText(j.toString(2))
    }

    fun appendMemory(context: Context, note: String) {
        val f = File(ensureWorkspace(context), "memory/jarvis_memory.json")
        val arr = try { JSONArray(f.readText()) } catch (_: Exception) { JSONArray() }
        arr.put(note.trim())
        f.writeText(arr.toString(2))
    }

    fun readMemories(context: Context): List<String> {
        val f = File(ensureWorkspace(context), "memory/jarvis_memory.json")
        return try {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).map { arr.getString(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
