package com.jarvis.os.ai.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object CloudAiClient {
    private const val PREFS = "jarvis_ai_prefs"
    private const val KEY_API = "cloud_api_key"
    private const val KEY_PROVIDER = "cloud_provider"

    fun saveConfig(context: Context, provider: String, apiKey: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_PROVIDER, provider.trim())
            .putString(KEY_API, apiKey.trim())
            .apply()
    }

    fun getApiKey(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_API, "") ?: ""

    fun getProvider(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PROVIDER, "GEMINI") ?: "GEMINI"

    fun ask(context: Context, prompt: String): String? {
        val key = getApiKey(context)
        if (key.isBlank()) return null
        val provider = getProvider(context)
        return runCatching {
            if (provider == "GEMINI") callGemini(key, prompt) else callOpenAiCompatible(key, prompt)
        }.getOrElse { "Cloud AI error: ${it.message}" }
    }

    private fun callGemini(apiKey: String, prompt: String): String {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=$apiKey")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
            connectTimeout = 10000
            readTimeout = 15000
            doOutput = true
        }
        val body = JSONObject().put(
            "contents",
            JSONArray().put(
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", "You are JARVIS OS assistant. Reply concisely and clearly: $prompt"))
                )
            )
        )
        conn.outputStream.use { it.write(body.toString().toByteArray()) }
        val resp = conn.inputStream.bufferedReader().readText()
        val json = JSONObject(resp)
        return json.getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text").trim()
    }

    private fun callOpenAiCompatible(apiKey: String, prompt: String): String {
        val endpoint = if (apiKey.startsWith("gsk_")) "https://api.groq.com/openai/v1/chat/completions" else "https://api.openai.com/v1/chat/completions"
        val model = if (apiKey.startsWith("gsk_")) "llama-3.1-8b-instant" else "gpt-4o-mini"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer $apiKey")
            connectTimeout = 10000
            readTimeout = 15000
            doOutput = true
        }
        val body = JSONObject().put("model", model).put(
            "messages",
            JSONArray().put(JSONObject().put("role", "user").put("content", prompt))
        )
        conn.outputStream.use { it.write(body.toString().toByteArray()) }
        val resp = conn.inputStream.bufferedReader().readText()
        return JSONObject(resp).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
    }
}
