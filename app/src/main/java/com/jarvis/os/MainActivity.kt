package com.jarvis.os

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.os.ui.hud.JarvisHudApp
import com.jarvis.os.services.storage.PersistentStorageEngine
import com.jarvis.os.ui.screens.Phase0ShellScreen
import com.jarvis.os.ui.theme.JarvisTokenConfig
import java.io.File
import java.util.Locale

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingVoice by mutableStateOf<String?>(null)

    private val micLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let {
                if (it.isNotBlank()) pendingVoice = it
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        setContent {
            var classicMode by remember { mutableStateOf(false) }
            Column(Modifier.fillMaxSize().background(Color(0xFF040B14))) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { classicMode = false },
                        modifier = Modifier.weight(1f).height(32.dp),
                        contentPadding = PaddingValues(0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (!classicMode) Color(0xFF00E5FF) else Color(0xFF0A1626),
                            contentColor = if (!classicMode) Color(0xFF040B14) else Color(0xFF00E5FF)
                        )
                    ) { Text("ARC-REACTOR HUD", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = { classicMode = true },
                        modifier = Modifier.weight(1f).height(32.dp),
                        contentPadding = PaddingValues(0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (classicMode) Color(0xFF00E5FF) else Color(0xFF0A1626),
                            contentColor = if (classicMode) Color(0xFF040B14) else Color(0xFF00E5FF)
                        )
                    ) { Text("CLASSIC PHASE 0-6 OS", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (classicMode) {
                        val rawAtoms = remember { runCatching { assets.open("atoms/home_atoms.json").bufferedReader().use { it.readText() } }.getOrDefault("[]") }
                        val storage = remember { PersistentStorageEngine(File(filesDir, "jarvis_state.json")) }
                        Phase0ShellScreen(
                            tokens = JarvisTokenConfig(),
                            rawAtomsJson = rawAtoms,
                            storageEngine = storage
                        )
                    } else {
                        JarvisHudApp(
                            onSpeakText = { text -> if (ttsReady) tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis") },
                            onRequestMic = {
                                val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                }
                                runCatching { micLauncher.launch(i) }
                            },
                            externalVoiceQuery = pendingVoice,
                            onVoiceQueryConsumed = { pendingVoice = null }
                        )
                    }
                }
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.UK
            tts?.setPitch(0.95f)
            ttsReady = true
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
