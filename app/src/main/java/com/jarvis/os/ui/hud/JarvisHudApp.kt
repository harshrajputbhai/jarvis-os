package com.jarvis.os.ui.hud

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.jarvis.os.ai.core.CloudAiClient
import com.jarvis.os.ai.core.ModelRegistry
import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.modules.habits.HabitTrackerEngine
import com.jarvis.os.modules.finance.BudgetLedgerEngine
import com.jarvis.os.services.security.AuditChain
import com.jarvis.os.services.security.VaultCipherEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val HudTabs = listOf("HUD", "VISION", "SYSTEM", "VAULT")

@Composable
fun JarvisHudApp(onSpeakText: (String) -> Unit = {}, onRequestMic: () -> Unit = {}, externalVoiceQuery: String? = null, onVoiceQueryConsumed: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { JarvisModularEngine.ensureWorkspace(context) }

    var atoms by remember { mutableStateOf(JarvisModularEngine.loadThemeAtoms(context)) }
    val activeFont = remember(atoms.customFontName) { JarvisModularEngine.resolveFontFamily(context, atoms.customFontName) }

    val bgVoid = Color(atoms.bgVoid)
    val cardSurface = Color(atoms.cardSurface)
    val primaryGlow = Color(atoms.primaryGlow)
    val secondaryAlert = Color(atoms.secondaryAlert)
    val dangerCrimson = Color(atoms.dangerCrimson)
    val textPrimary = Color(atoms.textPrimary)
    val textMuted = Color(atoms.textMuted)
    val cardShape = RoundedCornerShape(atoms.cornerRadiusDp.dp)

    var selectedTab by remember { mutableIntStateOf(0) }
    var showMasterSettings by remember { mutableStateOf(false) }

    var batteryPct by remember { mutableIntStateOf(85) }
    var batteryTempC by remember { mutableFloatStateOf(33.5f) }
    var freeRamMb by remember { mutableLongStateOf(2048L) }

    var cameraEnabled by remember { mutableStateOf(false) }
    var hasCameraPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var telemetry by remember { mutableStateOf(BiometricTelemetry()) }
    var lastAlertTime by remember { mutableLongStateOf(0L) }

    var isVoiceMode by remember { mutableStateOf(true) }
    var continuousListen by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }
    var proactiveIntervalSec by remember { mutableIntStateOf(180) }
    var voicePitch by remember { mutableFloatStateOf(0.92f) }
    var voiceRate by remember { mutableFloatStateOf(1.02f) }
    var availableVoices by remember { mutableStateOf<List<Voice>>(emptyList()) }
    var selectedVoiceName by remember { mutableStateOf("") }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var externalModules by remember { mutableStateOf(JarvisModularEngine.loadExternalModules(context)) }
    var memories by remember { mutableStateOf(JarvisModularEngine.readMemories(context)) }

    var cloudProvider by remember { mutableStateOf(CloudAiClient.getProvider(context)) }
    var cloudKeyInput by remember { mutableStateOf(CloudAiClient.getApiKey(context)) }
    var personaDirective by remember {
        mutableStateOf("You are J.A.R.V.I.S., Mark-VII AI. Speak naturally like a human partner—sharp, witty, loyal. Address user as Sir.")
    }

    val daily = remember { NotesAndTasksRepository() }
    val habits = remember { HabitTrackerEngine() }
    val budget = remember { BudgetLedgerEngine() }
    val brain = remember { JarvisSmartBrain(daily, habits, budget) }
    val vaultKey = remember { VaultCipherEngine.generateKey() }
    val audit = remember { AuditChain() }

    val messages = remember {
        mutableStateListOf(
            HudChatMessage(1L, false, "Mark-VII Core online, Sir. Modular atoms loaded from /JARVIS_OS/. Biometric scanner is in standby.", "CORE")
        )
    }
    var inputText by remember { mutableStateOf("") }

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.UK
                val voices = engine?.voices?.filter { !it.isNetworkConnectionRequired }?.sortedBy { it.name } ?: emptyList()
                availableVoices = voices
                if (voices.isNotEmpty() && selectedVoiceName.isEmpty()) selectedVoiceName = voices.first().name
            }
        }
        tts = engine
        onDispose { engine.shutdown() }
    }

    fun speak(text: String) {
        if (!isVoiceMode) return
        tts?.let { engine ->
            engine.setPitch(voicePitch)
            engine.setSpeechRate(voiceRate)
            availableVoices.firstOrNull { it.name == selectedVoiceName }?.let { engine.voice = it }
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "JARVIS_OUT")
        }
    }

    fun postJarvisMessage(replyText: String, tag: String, shouldSpeak: Boolean = true) {
        messages.add(HudChatMessage(System.currentTimeMillis(), false, replyText, tag))
        if (shouldSpeak) speak(replyText)
    }


    LaunchedEffect(cameraEnabled, telemetry) {
        while (true) {
            val bIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val lvl = bIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scl = bIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (lvl >= 0 && scl > 0) batteryPct = (lvl * 100) / scl
            batteryTempC = (bIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 330) ?: 330) / 10f

            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            freeRamMb = mi.availMem / (1024L * 1024L)

            val now = System.currentTimeMillis()
            if (cameraEnabled && telemetry.faceDetected && now - lastAlertTime > 45000L) {
                if (telemetry.drowsinessScore >= 68) {
                    lastAlertTime = now
                    postJarvisMessage("Sir, ocular tracking shows heavy drowsiness (${telemetry.drowsinessScore}%). Please take a short rest.", "VISION-ALERT")
                } else if (telemetry.stressScore >= 75) {
                    lastAlertTime = now
                    postJarvisMessage("Sir, facial tension indicates elevated stress (${telemetry.stressScore}%). Take a deep breath.", "BIOMETRIC")
                }
            }
            delay(3500L)
        }
    }

    LaunchedEffect(proactiveIntervalSec, isVoiceMode) {
        while (true) {
            delay(15000L)
            if (proactiveIntervalSec > 0 && (System.currentTimeMillis() - lastInteractionMs) / 1000L >= proactiveIntervalSec) {
                lastInteractionMs = System.currentTimeMillis()
                val hour = SimpleDateFormat("HH", Locale.getDefault()).format(Date()).toIntOrNull() ?: 12
                val line = when {
                    batteryPct <= 20 -> "Sir, power reserves are down to $batteryPct%. Shall I advise connecting power?"
                    batteryTempC >= 41.0f -> "Chassis temperature is ${batteryTempC}°C, Sir. A brief cooldown is recommended."
                    cameraEnabled && telemetry.faceDetected && telemetry.drowsinessScore > 50 -> "Your eye openness is dropping, Sir. Everything alright?"
                    hour >= 23 || hour < 4 -> "It is past midnight, Sir. Let me know if you want to wrap up for tonight."
                    else -> "All Mark-VII diagnostics steady at $batteryPct% power and${freeRamMb} MB free RAM, Sir."
                }
                postJarvisMessage(line, "AUTONOMOUS")
            }
        }
    }

    fun executeCommand(raw: String) {
        val clean = raw.trim()
        if (clean.isEmpty()) return
        lastInteractionMs = System.currentTimeMillis()
        messages.add(HudChatMessage(System.currentTimeMillis(), true, clean, "SIR"))
        val lower = clean.lowercase()

        if (lower.startsWith("remember ") || lower.startsWith("yaad rakhna ")) {
            val fact = clean.substringAfter(" ").trim()
            JarvisModularEngine.appendMemory(context, fact)
            memories = JarvisModularEngine.readMemories(context)
            postJarvisMessage("Committed to persistent memory, Sir: '$fact'.", "MEMORY")
            return
        }
        if (lower.contains("house party") || lower.contains("red alert")) {
            atoms = atoms.copy(primaryGlow = 0xFFFF1744, secondaryAlert = 0xFFFF9100)
            JarvisModularEngine.saveThemeAtoms(context, atoms)
            postJarvisMessage("Initiating House Party Combat Protocol. HUD shifted to crimson tactical mode.", "PROTOCOL")
            return
        }
        if (lower.contains("camera on") || lower.contains("scanner on")) {
            cameraEnabled = true; selectedTab = 1
            postJarvisMessage("Front biometric scanner activated, Sir.", "VISION")
            return
        }
        if (lower.contains("camera off") || lower.contains("scanner off")) {
            cameraEnabled = false
            postJarvisMessage("Biometric camera powered down, Sir.", "VISION")
            return
        }

        val matchedMod = externalModules.firstOrNull { it.enabled && it.trigger.isNotEmpty() && lower.contains(it.trigger) }
        if (matchedMod != null) {
            postJarvisMessage(matchedMod.responseOrPrompt, "MOD:${matchedMod.name.uppercase()}")
            return
        }

        val reply = brain.respond(context, clean, batteryPct, false, freeRamMb, 6144L)
        if (reply.navigateToTab != null && reply.navigateToTab in HudTabs.indices) selectedTab = reply.navigateToTab

        val apiKey = CloudAiClient.getApiKey(context)
        if (reply.tag == "NEURAL" && apiKey.isNotBlank() && !apiKey.startsWith("ghp_")) {
            scope.launch {
                val memCtx = memories.takeLast(6).joinToString(" | ")
                val bioCtx = if (cameraEnabled && telemetry.faceDetected) "Drowsiness=${telemetry.drowsinessScore}%, Stress=${telemetry.stressScore}%." else ""
                val cloudRes = withContext(Dispatchers.IO) {
                    CloudAiClient.ask(context, "$personaDirective\nMemory:$memCtx\n$bioCtx\nUser:$clean")
                }
                postJarvisMessage(cloudRes ?: reply.displayText, "CLOUD-AI")
            }
        } else {
            val hint = if (reply.tag == "NEURAL" && apiKey.startsWith("ghp_")) {
                "Sir, you entered a GitHub token (ghp_) instead of a Gemini (AIza...) or Groq (gsk_...) API key. Update it in Master Settings."
            } else reply.displayText
            postJarvisMessage(hint, reply.tag)
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        hasCameraPerm = grants[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (hasCameraPerm && !cameraEnabled) cameraEnabled = true
    }

    fun startSpeechCapture() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            postJarvisMessage("Speech recognizer unavailable on this device, Sir.", "VOICE"); return
        }
        val sr = SpeechRecognizer.createSpeechRecognizer(context)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
        }
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { isListening = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false }
            override fun onError(error: Int) { isListening = false; sr.destroy() }
            override fun onResults(results: Bundle?) {
                isListening = false
                val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                sr.destroy()
                if (!heard.isNullOrBlank()) {
                    executeCommand(heard)
                    if (continuousListen) scope.launch { delay(2800L); startSpeechCapture() }
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        sr.startListening(intent)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "arc")
    val reactorAngle by infiniteTransition.animateFloat(0f, 360f, infiniteRepeatable(tween(7000, easing = LinearEasing)), label = "rot")
    val hudStyle = TextStyle(fontFamily = activeFont, color = textPrimary)

    Box(modifier = Modifier.fillMaxSize().background(bgVoid).statusBarsPadding().navigationBarsPadding()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 36.dp.toPx()
            var x = 0f; while (x < size.width) { drawLine(primaryGlow.copy(alpha = atoms.gridAlpha), Offset(x, 0f), Offset(x, size.height), 1f); x += step }
            var y = 0f; while (y < size.height) { drawLine(primaryGlow.copy(alpha = atoms.gridAlpha), Offset(0f, y), Offset(size.width, y), 1f); y += step }
        }

        Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Canvas(modifier = Modifier.size(44.dp)) {
                        drawCircle(primaryGlow.copy(alpha = 0.22f), radius = size.minDimension / 2f)
                        drawArc(primaryGlow, reactorAngle, 220f, false, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                        drawCircle(primaryGlow, radius = size.minDimension / 5f)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("J.A.R.V.I.S // MARK-VII OS", style = hudStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold))
                        Text("PWR $batteryPct% • ${batteryTempC}°C • RAM ${freeRamMb}MB", style = hudStyle.copy(fontSize = 11.sp, color = secondaryAlert))
                    }
                }
                Button(
                    onClick = {
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                            permLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                        } else startSpeechCapture()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = if (isListening) dangerCrimson else primaryGlow, contentColor = bgVoid),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = cardShape
                ) { Text(if (isListening) "LISTENING" else "MIC", fontFamily = activeFont, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = { showMasterSettings = true },
                    modifier = Modifier.size(40.dp).border(atoms.borderStrokeDp.dp, primaryGlow, cardShape).background(cardSurface, cardShape)
                ) { Icon(Icons.Default.Settings, contentDescription = "Master Settings", tint = primaryGlow) }
            }

            Spacer(Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HudTabs.forEachIndexed { idx, title ->
                    val active = selectedTab == idx
                    Box(
                        modifier = Modifier.weight(1f).clip(cardShape).background(if (active) primaryGlow else cardSurface)
                            .border(atoms.borderStrokeDp.dp, if (active) primaryGlow else primaryGlow.copy(alpha = 0.35f), cardShape)
                            .clickable { selectedTab = idx }.padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(title, style = hudStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (active) bgVoid else textPrimary)) }
                }
            }

            Spacer(Modifier.height(10.dp))

            when (selectedTab) {
                0 -> {
                    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(messages) { msg ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = cardSurface),
                                border = BorderStroke(atoms.borderStrokeDp.dp, if (msg.isUser) secondaryAlert else primaryGlow.copy(alpha = 0.6f)),
                                shape = cardShape, modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("${if (msg.isUser) "COMMANDER" else "J.A.R.V.I.S"} • ${msg.tag} •${msg.timestamp}",
                                        style = hudStyle.copy(fontSize = 10.sp, color = if (msg.isUser) secondaryAlert else primaryGlow, fontWeight = FontWeight.Bold))
                                    Spacer(Modifier.height(4.dp))
                                    Text(msg.text, style = hudStyle.copy(fontSize = 14.sp, lineHeight = 20.sp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("status", "camera on", "torch on", "torch off", "combat scan", "red alert").forEach { cmd ->
                            Box(
                                modifier = Modifier.clip(cardShape).background(cardSurface)
                                    .border(atoms.borderStrokeDp.dp, primaryGlow.copy(alpha = 0.5f), cardShape)
                                    .clickable { executeCommand(cmd) }.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) { Text(cmd, style = hudStyle.copy(fontSize = 11.sp, color = primaryGlow)) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = inputText, onValueChange = { inputText = it },
                            placeholder = { Text("Command J.A.R.V.I.S or 'remember <fact>'...", style = hudStyle.copy(fontSize = 13.sp, color = textMuted)) },
                            textStyle = hudStyle.copy(fontSize = 14.sp), modifier = Modifier.weight(1f), singleLine = true, shape = cardShape
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { val t = inputText; inputText = ""; executeCommand(t) },
                            colors = ButtonDefaults.buttonColors(containerColor = primaryGlow, contentColor = bgVoid),
                            shape = cardShape, modifier = Modifier.height(54.dp)
                        ) { Text("EXEC", fontFamily = activeFont, fontWeight = FontWeight.Bold) }
                    }
                }
                1 -> {
                    Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Card(colors = CardDefaults.cardColors(containerColor = cardSurface), border = BorderStroke(atoms.borderStrokeDp.dp, primaryGlow), shape = cardShape) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("BIOMETRIC OPTIC SCANNER", style = hudStyle.copy(fontWeight = FontWeight.Bold, color = primaryGlow, fontSize = 14.sp))
                                        Text(if (cameraEnabled) "Front sensor active • Measuring eye openness & stress" else "Camera OFF • Tap switch to authorize selfie scan",
                                            style = hudStyle.copy(fontSize = 11.sp, color = textMuted))
                                    }
                                    Switch(checked = cameraEnabled, onCheckedChange = { wantOn ->
                                        if (wantOn && !hasCameraPerm) permLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                                        else { cameraEnabled = wantOn; if (!wantOn) telemetry = BiometricTelemetry() }
                                    })
                                }
                                if (cameraEnabled && hasCameraPerm) {
                                    Spacer(Modifier.height(10.dp))
                                    Box(modifier = Modifier.fillMaxWidth().height(230.dp).clip(cardShape)
                                        .border(2.dp, if (telemetry.drowsinessScore > 65 || telemetry.stressScore > 72) dangerCrimson else primaryGlow, cardShape)) {
                                        SelfieBiometricCameraView(modifier = Modifier.fillMaxSize(), onTelemetryUpdate = { telemetry = it })
                                        Text(telemetry.statusLabel, style = hudStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = bgVoid),
                                            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(primaryGlow.copy(alpha = 0.85f)).padding(6.dp))
                                    }
                                }
                            }
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = cardSurface), border = BorderStroke(atoms.borderStrokeDp.dp, secondaryAlert), shape = cardShape) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("LIVE OCULAR & STRESS TELEMETRY", style = hudStyle.copy(fontWeight = FontWeight.Bold, color = secondaryAlert, fontSize = 13.sp))
                                Text("• Face Lock: ${if (telemetry.faceDetected) "LOCKED" else "NO TARGET"}", style = hudStyle.copy(fontSize = 13.sp))
                                Text("• Eyes Open: Left ${telemetry.leftEyeOpenPct}% vert{} Right${telemetry.rightEyeOpenPct}%", style = hudStyle.copy(fontSize = 13.sp))
                                Text("• Drowsiness / Neend Level: ${telemetry.drowsinessScore}%", style = hudStyle.copy(fontSize = 13.sp, color = if (telemetry.drowsinessScore > 65) dangerCrimson else textPrimary))
                                Text("• Behavioral Stress Index: ${telemetry.stressScore}%", style = hudStyle.copy(fontSize = 13.sp, color = if (telemetry.stressScore > 72) dangerCrimson else textPrimary))
                                Text("• Head Tilt Offset: ${telemetry.headTiltDeg}°", style = hudStyle.copy(fontSize = 13.sp))
                            }
                        }
                    }
                }
                2 -> {
                    Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Card(colors = CardDefaults.cardColors(containerColor = cardSurface), border = BorderStroke(atoms.borderStrokeDp.dp, primaryGlow), shape = cardShape) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("CHASSIS & THERMAL DIAGNOSTICS", style = hudStyle.copy(fontWeight = FontWeight.Bold, color = primaryGlow))
                                Text("• Power Cell: $batteryPct% (${batteryTempC}°C)", style = hudStyle.copy(fontSize = 13.sp))
                                Text("• Available RAM: ${freeRamMb} MB", style = hudStyle.copy(fontSize = 13.sp))
                                Text("• External Workspace: /sdcard/JARVIS_OS/", style = hudStyle.copy(fontSize = 12.sp, color = secondaryAlert))
                                Text("• Loaded External Modules: ${externalModules.size}", style = hudStyle.copy(fontSize = 13.sp))
                                Text("• Persistent Memory Nodes: ${memories.size}", style = hudStyle.copy(fontSize = 13.sp))
                            }
                        }
                        Text("LOCAL GGUF NANO CORES", style = hudStyle.copy(fontWeight = FontWeight.Bold, color = secondaryAlert, fontSize = 13.sp))
                        ModelRegistry.defaultCatalog().forEach { spec ->
                            Card(colors = CardDefaults.cardColors(containerColor = cardSurface), border = BorderStroke(atoms.borderStrokeDp.dp, primaryGlow.copy(alpha = 0.5f)), shape = cardShape, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("${spec.modelId} (GGUF-Q4) •${spec.minRamMb} MB RAM", style = hudStyle.copy(fontWeight = FontWeight.Bold, color = primaryGlow, fontSize = 13.sp))
                                    Text("${spec.sizeMb} MB vert{} Ctx:${spec.contextTokens}", style = hudStyle.copy(fontSize = 12.sp, color = textMuted))
                                }
                            }
                        }
                    }
                }
                3 -> {
                    var secretInput by remember { mutableStateOf("") }
                    var encryptedPreview by remember { mutableStateOf("") }
                    Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Card(colors = CardDefaults.cardColors(containerColor = cardSurface), border = BorderStroke(atoms.borderStrokeDp.dp, primaryGlow), shape = cardShape) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("AEGIS AES-256 VAULT & AUDIT (${audit.snapshot().size})", style = hudStyle.copy(fontWeight = FontWeight.Bold, color = primaryGlow))
                                OutlinedTextField(value = secretInput, onValueChange = { secretInput = it }, placeholder = { Text("Sensitive text to encrypt...", style = hudStyle.copy(color = textMuted)) },
                                    textStyle = hudStyle.copy(fontSize = 14.sp), modifier = Modifier.fillMaxWidth(), shape = cardShape)
                                Button(
                                    onClick = {
                                        if (secretInput.isNotBlank()) {
                                            encryptedPreview = VaultCipherEngine.encrypt(secretInput, vaultKey).take(64) + "..."
                                            audit.append("VAULT_SEAL", "Encrypted payload sealed"); secretInput = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = primaryGlow, contentColor = bgVoid), shape = cardShape
                                ) { Text("SEAL WITH AES-256", fontFamily = activeFont, fontWeight = FontWeight.Bold) }
                                if (encryptedPreview.isNotEmpty()) Text("CIPHERTEXT: $encryptedPreview", style = hudStyle.copy(fontSize = 11.sp, color = secondaryAlert))
                            }
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = cardSurface), border = BorderStroke(atoms.borderStrokeDp.dp, secondaryAlert), shape = cardShape) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("PERSISTENT NEURAL MEMORY (${memories.size})", style = hudStyle.copy(fontWeight = FontWeight.Bold, color = secondaryAlert))
                                memories.forEach { m -> Text("• $m", style = hudStyle.copy(fontSize = 12.sp)) }
                            }
                        }
                    }
                }
            }
        }

        if (showMasterSettings) {
            var hexPrimary by remember { mutableStateOf(String.format("%08X", atoms.primaryGlow)) }
            var hexSecondary by remember { mutableStateOf(String.format("%08X", atoms.secondaryAlert)) }
            var hexBg by remember { mutableStateOf(String.format("%08X", atoms.bgVoid)) }
            var hexCard by remember { mutableStateOf(String.format("%08X", atoms.cardSurface)) }
            var hexText by remember { mutableStateOf(String.format("%08X", atoms.textPrimary)) }
            var modName by remember { mutableStateOf("") }
            var modTrigger by remember { mutableStateOf("") }
            var modResponse by remember { mutableStateOf("") }
            val fontList = remember { JarvisModularEngine.listExternalFonts(context) }

            Surface(modifier = Modifier.fillMaxSize(), color = bgVoid.copy(alpha = 0.98f)) {
                Column(modifier = Modifier.fillMaxSize().padding(14.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("MASTER OS SETTINGS & ATOMS", style = hudStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = primaryGlow))
                        Button(onClick = { showMasterSettings = false }, colors = ButtonDefaults.buttonColors(containerColor = dangerCrimson, contentColor = Color.White), shape = cardShape) {
                            Text("CLOSE", fontFamily = activeFont, fontWeight = FontWeight.Bold)
                        }
                    }

                    Card(colors = CardDefaults.cardColors(containerColor = cardSurface), border = BorderStroke(1.dp, primaryGlow), shape = cardShape) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("1. CLOUD AI NEURAL LINK (GEMINI / GROQ)", style = hudStyle.copy(fontWeight = FontWeight.Bold, color = secondaryAlert))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { cloudProvider = "GEMINI" }, colors = ButtonDefaults.buttonColors(containerColor = if (cloudProvider == "GEMINI") primaryGlow else cardSurface, contentColor = if (cloudProvider == "GEMINI") bgVoid else textPrimary)) { Text("GEMINI (AIza...)", fontFamily = activeFont, fontSize = 11.sp) }
                                Button(onClick = { cloudProvider = "GROQ" }, colors = ButtonDefaults.buttonColors(containerColor = if (cloudProvider == "GROQ") primaryGlow else cardSurface, contentColor = if (cloudProvider == "GROQ") bgVoid else textPrimary)) { Text("GROQ (gsk_...)", fontFamily = activeFont, fontSize = 11.sp) }
                            }
                            OutlinedTextField(value = cloudKeyInput, onValueChange = { cloudKeyInput = it }, placeholder = { Text("Paste AIza... or gsk_... key", style = hudStyle.copy(fontSize = 11.sp)) }, textStyle = hudStyle.copy(fontSize = 12.sp), modifier = Modifier.fillMaxWidth(), singleLine = true)
                            OutlinedTextField(value = personaDirective, onValueChange = { personaDirective = it }, placeholder = { Text("J.A.R.V.I.S. Personality Prompt", style = hudStyle.copy(fontSize = 11.sp)) }, textStyle = hudStyle.copy(fontSize = 12.sp), modifier = Modifier.fillMaxWidth())
                            Button(onClick = { CloudAiClient.saveConfig(context, cloudProvider, cloudKeyInput.trim()); postJarvisMessage("Neural Link updated for $cloudProvider, Sir.", "SETTINGS") },
                                colors = ButtonDefaults.buttonColors(containerColor = primaryGlow, contentColor = bgVoid)) { Text("SAVE NEURAL KEY", fontFamily = activeFont, fontWeight = FontWeight.Bold) }
                        }
                    }

                    Card(colors = CardDefaults.cardColors(containerColor = cardSurface), border = BorderStroke(1.dp, primaryGlow), shape = cardShape) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("2. MULTI-VOICE & AUTONOMOUS TALK", style = hudStyle.copy(fontWeight = FontWeight.Bold, color = secondaryAlert))
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("Voice Output Enabled", style = hudStyle.copy(fontSize = 13.sp)); Switch(checked = isVoiceMode, onCheckedChange = { isVoiceMode = it })
                            }
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("Hands-Free Continuous Loop", style = hudStyle.copy(fontSize = 13.sp)); Switch(checked = continuousListen, onCheckedChange = { continuousListen = it })
                            }
                            Text("Pitch: ${String.format("%.2f", voicePitch)} | Speed: ${String.format("%.2f", voiceRate)}", style = hudStyle.copy(fontSize = 12.sp))
                            Slider(value = voicePitch, onValueChange = { voicePitch = it }, valueRange = 0.5f..1.6f)
                            Slider(value = voiceRate, onValueChange = { voiceRate = it }, valueRange = 0.6f..1.6f)
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                availableVoices.take(12).forEach { v ->
                                    val sel = v.name == selectedVoiceName
                                    Box(modifier = Modifier.clip(cardShape).background(if (sel) primaryGlow else bgVoid).border(1.dp, primaryGlow, cardShape)
                                        .clickable { selectedVoiceName = v.name; speak("Voice core switched, Sir.") }.padding(8.dp)) {
                                        Text(v.name.takeLast(14), style = hudStyle.copy(fontSize = 11.sp, color = if (sel) bgVoid else textPrimary))
                                    }
                                }
                            }
                            Text("Idle Talk Timer: ${if (proactiveIntervalSec == 0) "OFF" else "${proactiveIntervalSec}s"}", style = hudStyle.copy(fontSize = 12.sp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(0, 60, 180, 600).forEach { sec ->
                                    Button(onClick = { proactiveIntervalSec = sec }, colors = ButtonDefaults.buttonColors(containerColor = if (proactiveIntervalSec == sec) primaryGlow else bgVoid, contentColor = if (proactiveIntervalSec == sec) bgVoid else textPrimary),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) { Text(if (sec == 0) "OFF" else "${sec / 60}m", fontFamily = activeFont, fontSize = 11.sp) }
                                }
                            }
                        }
                    }

                    Card(colors = CardDefaults.cardColors(containerColor = cardSurface), border = BorderStroke(1.dp, primaryGlow), shape = cardShape) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("3. ATOM-LEVEL UI & EXTERNAL FONTS (/JARVIS_OS/)", style = hudStyle.copy(fontWeight = FontWeight.Bold, color = secondaryAlert))
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                fontList.forEach { fn ->
                                    val sel = atoms.customFontName == fn
                                    Box(modifier = Modifier.clip(cardShape).background(if (sel) primaryGlow else bgVoid).border(1.dp, primaryGlow, cardShape)
                                        .clickable { atoms = atoms.copy(customFontName = fn); JarvisModularEngine.saveThemeAtoms(context, atoms) }.padding(8.dp)) {
                                        Text(fn, style = hudStyle.copy(fontSize = 11.sp, color = if (sel) bgVoid else textPrimary))
                                    }
                                }
                            }
                            Text("Radius: ${atoms.cornerRadiusDp.toInt()}dp | Border: ${String.format("%.1f", atoms.borderStrokeDp)}dp | Grid: ${(atoms.gridAlpha * 100).toInt()}%", style = hudStyle.copy(fontSize = 12.sp))
                            Slider(value = atoms.cornerRadiusDp, onValueChange = { atoms = atoms.copy(cornerRadiusDp = it) }, valueRange = 0f..28f)
                            Slider(value = atoms.borderStrokeDp, onValueChange = { atoms = atoms.copy(borderStrokeDp = it) }, valueRange = 0f..5f)
                            Slider(value = atoms.gridAlpha, onValueChange = { atoms = atoms.copy(gridAlpha = it) }, valueRange = 0f..0.4f)
                            OutlinedTextField(value = hexPrimary, onValueChange = { hexPrimary = it }, placeholder = { Text("Primary Glow HEX") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = hexSecondary, onValueChange = { hexSecondary = it }, placeholder = { Text("Secondary Alert HEX") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = hexBg, onValueChange = { hexBg = it }, placeholder = { Text("Background Void HEX") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = hexCard, onValueChange = { hexCard = it }, placeholder = { Text("Card Surface HEX") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = hexText, onValueChange = { hexText = it }, placeholder = { Text("Primary Text HEX") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    val updated = atoms.copy(
                                        primaryGlow = JarvisModularEngine.parseHex(hexPrimary, atoms.primaryGlow),
                                        secondaryAlert = JarvisModularEngine.parseHex(hexSecondary, atoms.secondaryAlert),
                                        bgVoid = JarvisModularEngine.parseHex(hexBg, atoms.bgVoid),
                                        cardSurface = JarvisModularEngine.parseHex(hexCard, atoms.cardSurface),
                                        textPrimary = JarvisModularEngine.parseHex(hexText, atoms.textPrimary)
                                    )
                                    atoms = updated; JarvisModularEngine.saveThemeAtoms(context, updated)
                                }, colors = ButtonDefaults.buttonColors(containerColor = primaryGlow, contentColor = bgVoid)) { Text("APPLY & SAVE ATOMS", fontFamily = activeFont, fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                                Button(onClick = {
                                    atoms = JarvisModularEngine.loadThemeAtoms(context)
                                    hexPrimary = String.format("%08X", atoms.primaryGlow); hexSecondary = String.format("%08X", atoms.secondaryAlert)
                                    hexBg = String.format("%08X", atoms.bgVoid); hexCard = String.format("%08X", atoms.cardSurface); hexText = String.format("%08X", atoms.textPrimary)
                                }, colors = ButtonDefaults.buttonColors(containerColor = secondaryAlert, contentColor = bgVoid)) { Text("RELOAD FILE", fontFamily = activeFont, fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                            }
                        }
                    }

                    Card(colors = CardDefaults.cardColors(containerColor = cardSurface), border = BorderStroke(1.dp, primaryGlow), shape = cardShape) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("4. EXTERNAL MODULES (/JARVIS_OS/modules/)", style = hudStyle.copy(fontWeight = FontWeight.Bold, color = secondaryAlert))
                            OutlinedTextField(value = modName, onValueChange = { modName = it }, placeholder = { Text("Module Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = modTrigger, onValueChange = { modTrigger = it }, placeholder = { Text("Trigger Word") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = modResponse, onValueChange = { modResponse = it }, placeholder = { Text("Response / Action") }, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    if (modName.isNotBlank() && modTrigger.isNotBlank() && modResponse.isNotBlank()) {
                                        JarvisModularEngine.addExternalModule(context, modName, modTrigger, modResponse)
                                        externalModules = JarvisModularEngine.loadExternalModules(context)
                                        modName = ""; modTrigger = ""; modResponse = ""
                                    }
                                }, colors = ButtonDefaults.buttonColors(containerColor = primaryGlow, contentColor = bgVoid)) { Text("SAVE MODULE", fontFamily = activeFont, fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                                Button(onClick = { externalModules = JarvisModularEngine.loadExternalModules(context) },
                                    colors = ButtonDefaults.buttonColors(containerColor = secondaryAlert, contentColor = bgVoid)) { Text("SCAN FOLDER", fontFamily = activeFont, fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                            }
                            externalModules.forEach { m -> Text("• [${m.name}] trigger: '${m.trigger}'", style = hudStyle.copy(fontSize = 12.sp)) }
                        }
                    }
                }
            }
        }
    }
}
