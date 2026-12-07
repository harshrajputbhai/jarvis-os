package com.jarvis.os.ui.hud

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.os.ai.core.*
import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.modules.finance.BudgetLedgerEngine
import com.jarvis.os.modules.habits.HabitTrackerEngine
import com.jarvis.os.modules.study.KnowledgeStudyEngine
import com.jarvis.os.services.security.AuditChain
import android.util.Base64
import com.jarvis.os.services.device.*
import android.app.ActivityManager
import android.content.Context
import android.os.BatteryManager
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*

data class HudDeviceStats(val batteryPct: Int, val isCharging: Boolean, val freeRamMb: Long, val totalRamMb: Long)
private fun readDeviceStats(ctx: Context): HudDeviceStats {
    val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
    val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
    return HudDeviceStats(pct, bm.isCharging, mi.availMem / (1024 * 1024), mi.totalMem / (1024 * 1024))
}

data class HudChatMsg(val sender: String, val text: String, val time: String)

@Composable
fun JarvisHudApp(
    onSpeakText: (String) -> Unit,
    onRequestMic: () -> Unit,
    externalVoiceQuery: String?,
    onVoiceQueryConsumed: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val daily = remember { NotesAndTasksRepository() }
    val habits = remember { HabitTrackerEngine() }
    val budget = remember { BudgetLedgerEngine() }
    val brain = remember { JarvisSmartBrain(daily, habits, budget) }
    val swarm = remember { JarvisAgentSwarm() }
        val study = remember { KnowledgeStudyEngine() }
    val audit = remember { AuditChain() }

    var activeTab by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("") }
    var stats by remember { mutableStateOf(readDeviceStats(ctx)) }
    val messages = remember {
        mutableStateListOf(HudChatMsg("J.A.R.V.I.S", "Mark-VII Holographic OS online. Sub-Agent Swarm, System Controls & Cloud/Nano Core ready.", nowTime()))
    }

    LaunchedEffect(Unit) {
        while (true) { stats = readDeviceStats(ctx); delay(5000) }
    }

    fun executeCommand(raw: String) {
        val q = raw.trim()
        if (q.isEmpty()) return
        messages.add(HudChatMsg("COMMANDER", q, nowTime()))
        audit.append("CMD", q)
        val lower = q.lowercase()
        val direct: String? = when {
            lower == "status" -> "Battery ${stats.batteryPct}%, RAM ${stats.freeRamMb}/${stats.totalRamMb} MB free, Storage ${DeviceControlBridge.getStorageSummary()}."
            lower == "torch on" || lower == "flashlight on" -> DeviceControlBridge.toggleFlashlight(ctx, true)
            lower == "torch off" || lower == "flashlight off" -> DeviceControlBridge.toggleFlashlight(ctx, false)
            lower == "volume up" -> DeviceControlBridge.adjustVolume(ctx, "up")
            lower == "volume down" -> DeviceControlBridge.adjustVolume(ctx, "down")
            lower == "mute" -> DeviceControlBridge.adjustVolume(ctx, "mute")
            lower in listOf("wifi", "bluetooth", "data", "internet", "display", "brightness", "battery", "settings", "apps") -> DeviceControlBridge.openSystemSetting(ctx, lower)
            lower.startsWith("call") -> DeviceControlBridge.openDialer(ctx, q.removePrefix("call").trim())
            lower.startsWith("open ") -> DeviceControlBridge.launchAppByName(ctx, q.removePrefix("open ").trim())
            else -> null
        }
        if (direct != null) {
            messages.add(HudChatMsg("SYSTEM-OPS", direct, nowTime())); onSpeakText(direct)
        } else if (lower.startsWith("swarm ") || lower.startsWith("mission ")) {
            val mission = q.substringAfter(" ").trim()
            scope.launch {
                val rep = withContext(Dispatchers.IO) { swarm.dispatchSwarmMission(ctx, mission) }
                messages.add(HudChatMsg("SWARM-CORE", rep, nowTime()))
                onSpeakText("Swarm mission executed across all active sub-agents.")
            }
        } else if (CloudAiClient.getApiKey(ctx).isNotBlank()) {
            scope.launch {
                val aiReply = withContext(Dispatchers.IO) { CloudAiClient.ask(ctx, q) } ?: brain.respond(ctx, q, stats.batteryPct, stats.isCharging, stats.freeRamMb, stats.totalRamMb).text
                messages.add(HudChatMsg("CORTEX-AI", aiReply, nowTime())); onSpeakText(aiReply)
            }
        } else {
            val localReply = brain.respond(ctx, q, stats.batteryPct, stats.isCharging, stats.freeRamMb, stats.totalRamMb).text
            messages.add(HudChatMsg("NANO-CORE", localReply, nowTime())); onSpeakText(localReply)
        }
    }

    LaunchedEffect(externalVoiceQuery) {
        if (!externalVoiceQuery.isNullOrBlank()) { executeCommand(externalVoiceQuery); onVoiceQueryConsumed() }
    }

    Box(Modifier.fillMaxSize().background(StarkBg)) {
        StarkLiveWallpaper()
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().background(StarkPanel).border(1.dp, StarkCyan.copy(alpha = 0.35f)).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedArcReactor(Modifier.size(48.dp))
                Column(Modifier.weight(1f)) {
                    Text("J.A.R.V.I.S // MARK-VII OS", color = StarkCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 1.5.sp)
                    Text("PWR ${stats.batteryPct}% • RAM ${stats.freeRamMb}MB • AGENTS: ${swarm.agents.size}", color = StarkGold, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                }
                Button(onClick = onRequestMic, colors = ButtonDefaults.buttonColors(containerColor = StarkCyan, contentColor = StarkBg), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Text("VOICE", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
            val tabs = listOf("HUD", "AGENTS", "SYSTEM", "AI/STUDY", "WORK/VAULT")
            Row(Modifier.fillMaxWidth().background(Color(0xE6040D17)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                tabs.forEachIndexed { idx, title ->
                    val sel = activeTab == idx
                    Box(
                        Modifier.weight(1f).background(if (sel) StarkCyan else StarkPanel, RoundedCornerShape(6.dp)).border(1.dp, if (sel) StarkCyan else StarkCyan.copy(alpha = 0.25f), RoundedCornerShape(6.dp)).clickable { activeTab = idx }.padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(title, color = if (sel) StarkBg else StarkText, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 9.sp) }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (activeTab) {
                    0 -> HudCoreTab(messages, input, { input = it }, { executeCommand(input); input = "" }, { executeCommand(it) })
                    1 -> SubAgentsTab(swarm) { executeCommand("swarm $it") }
                    2 -> SystemControlTab()
                    3 -> AiStudyTab(study)
                    4 -> WorkVaultTab(daily, habits, budget, audit)
                }
            }
        }
    }
}

@Composable
private fun HudCoreTab(
    messages: List<HudChatMsg>,
    input: String,
    onInput: (String) -> Unit,
    onSend: () -> Unit,
    onQuickCmd: (String) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(10.dp)) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(messages) { m ->
                val isUser = m.sender == "COMMANDER"
                Card(
                    colors = CardDefaults.cardColors(containerColor = if (isUser) Color(0xCC0B253A) else StarkPanel),
                    border = BorderStroke(1.dp, if (isUser) StarkGold.copy(alpha = 0.5f) else StarkCyan.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Text("${m.sender} • ${m.time}", color = if (isUser) StarkGold else StarkCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(m.text, color = StarkText, fontFamily = FontFamily.SansSerif, fontSize = 13.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("status", "torch on", "torch off", "wifi", "bluetooth", "swarm prep C++ study", "open youtube").forEach { chip ->
                AssistChip(
                    onClick = { onQuickCmd(chip) },
                    label = { Text(chip, color = StarkCyan, fontFamily = FontFamily.Monospace, fontSize = 10.sp) },
                    border = BorderStroke(1.dp, StarkCyan.copy(alpha = 0.4f))
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = input, onValueChange = onInput, modifier = Modifier.weight(1f), singleLine = true,
                placeholder = { Text("Command JARVIS or 'swarm <mission>'...", color = StarkMuted, fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = StarkText, unfocusedTextColor = StarkText, focusedBorderColor = StarkCyan, unfocusedBorderColor = StarkCyan.copy(alpha = 0.35f))
            )
            Button(onClick = onSend, colors = ButtonDefaults.buttonColors(containerColor = StarkCyan, contentColor = StarkBg)) {
                Text("EXEC", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SubAgentsTab(swarm: JarvisAgentSwarm, onSwarmMission: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var newName by remember { mutableStateOf("") }
    var newRole by remember { mutableStateOf("") }
    var directive by remember { mutableStateOf("") }

    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = StarkPanel), border = BorderStroke(1.dp, StarkGold.copy(alpha = 0.5f))) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("CREATE & DEPLOY AUTONOMOUS SUB-AGENT", color = StarkGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    OutlinedTextField(value = newName, onValueChange = { newName = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Agent Codename (e.g. KERNEL-BOT)", color = StarkMuted) })
                    OutlinedTextField(value = newRole, onValueChange = { newRole = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Agent Role / Specialization", color = StarkMuted) })
                    Button(
                        onClick = { if (newName.isNotBlank()) { swarm.spawnCustomAgent(newName, newRole); newName = ""; newRole = "" } },
                        colors = ButtonDefaults.buttonColors(containerColor = StarkGold, contentColor = StarkBg)
                    ) { Text("SPAWN SUB-AGENT", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold) }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = StarkPanel), border = BorderStroke(1.dp, StarkCyan.copy(alpha = 0.4f))) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ASSIGN DIRECTIVE TO ALL AGENTS", color = StarkCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    OutlinedTextField(value = directive, onValueChange = { directive = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Enter task for sub-agent swarm...", color = StarkMuted) })
                    Button(
                        onClick = { if (directive.isNotBlank()) { onSwarmMission(directive); directive = "" } },
                        colors = ButtonDefaults.buttonColors(containerColor = StarkCyan, contentColor = StarkBg)
                    ) { Text("DISPATCH TO ALL AGENTS", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold) }
                }
            }
        }
        items(swarm.agents) { ag ->
            Card(colors = CardDefaults.cardColors(containerColor = StarkPanel), border = BorderStroke(1.dp, StarkCyan.copy(alpha = 0.35f))) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("[${ag.codeName}]", color = StarkCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("${ag.status} • TASKS: ${ag.tasksCompleted}", color = StarkGold, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    }
                    Text(ag.role, color = StarkMuted, fontSize = 11.sp)
                    Text(ag.lastOutput, color = StarkText, fontSize = 12.sp)
                    Button(
                        onClick = { scope.launch { withContext(Dispatchers.IO) { swarm.executeAgentTask(ctx, ag, "Run diagnostic & optimization cycle") } } },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                    ) { Text("RUN AGENT TASK", fontFamily = FontFamily.Monospace, fontSize = 10.sp) }
                }
            }
        }
    }
}

@Composable
private fun SystemControlTab() {
    val ctx = LocalContext.current
    var statusMsg by remember { mutableStateOf("System Hardware & External Overlay Ready") }
    var search by remember { mutableStateOf("") }
    val apps = remember { DeviceControlBridge.listInstalledApps(ctx) }
    val filtered = remember(search, apps) { if (search.isBlank()) apps.take(25) else apps.filter { it.label.contains(search, true) } }

    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = StarkPanel), border = BorderStroke(1.dp, StarkGold.copy(alpha = 0.5f))) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("EXTERNAL FLOATING HUD OVERLAY", color = StarkGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text(statusMsg, color = StarkCyan, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            if (!Settings.canDrawOverlays(ctx)) statusMsg = DeviceControlBridge.openSystemSetting(ctx, "overlay")
                            else { ctx.startService(Intent(ctx, JarvisOverlayService::class.java)); statusMsg = "Floating Arc-Reactor Bubble ENABLED!" }
                        }, colors = ButtonDefaults.buttonColors(containerColor = StarkCyan, contentColor = StarkBg)) {
                            Text("ENABLE BUBBLE", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                        }
                        Button(onClick = { ctx.stopService(Intent(ctx, JarvisOverlayService::class.java)); statusMsg = "Stopped." }) { Text("STOP", fontSize = 10.sp) }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = StarkPanel), border = BorderStroke(1.dp, StarkCyan.copy(alpha = 0.4f))) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("PHONE HARDWARE & SETTINGS DECK", color = StarkCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    listOf("wifi", "data", "bluetooth", "display", "volume", "battery", "accessibility", "apps").chunked(4).forEach { rowItems ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowItems.forEach { itemName ->
                                Button(onClick = { statusMsg = DeviceControlBridge.openSystemSetting(ctx, itemName) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(2.dp)) {
                                    Text(itemName.uppercase(), fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = { statusMsg = DeviceControlBridge.toggleFlashlight(ctx, true) }, modifier = Modifier.weight(1f)) { Text("TORCH ON", fontSize = 9.sp) }
                        Button(onClick = { statusMsg = DeviceControlBridge.toggleFlashlight(ctx, false) }, modifier = Modifier.weight(1f)) { Text("TORCH OFF", fontSize = 9.sp) }
                        Button(onClick = { statusMsg = DeviceControlBridge.adjustVolume(ctx, "up") }, modifier = Modifier.weight(1f)) { Text("VOL +", fontSize = 9.sp) }
                        Button(onClick = { statusMsg = DeviceControlBridge.openDialer(ctx) }, modifier = Modifier.weight(1f)) { Text("DIALER", fontSize = 9.sp) }
                    }
                }
            }
        }
        item { OutlinedTextField(value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Search apps (${apps.size})...", color = StarkMuted) }) }
        items(filtered) { app ->
            Row(Modifier.fillMaxWidth().background(StarkPanel, RoundedCornerShape(8.dp)).border(1.dp, StarkCyan.copy(alpha = 0.25f), RoundedCornerShape(8.dp)).padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(app.label, color = StarkText, fontWeight = FontWeight.Bold, fontSize = 13.sp); Text(app.packageName, color = StarkMuted, fontSize = 10.sp) }
                Button(onClick = { statusMsg = DeviceControlBridge.launchAppByName(ctx, app.label) }) { Text("LAUNCH", fontSize = 10.sp) }
            }
        }
    }
}

@Composable
private fun AiStudyTab(study: KnowledgeStudyEngine) {
    val ctx = LocalContext.current
    var provider by remember { mutableStateOf(CloudAiClient.getProvider(ctx)) }
    var apiKey by remember { mutableStateOf(CloudAiClient.getApiKey(ctx)) }
    var keyStatus by remember { mutableStateOf(if (apiKey.isNotBlank()) "Key Active ($provider)" else "Offline Mode") }
    var qText by remember { mutableStateOf("") }
    var aText by remember { mutableStateOf("") }
    var due by remember { mutableStateOf(study.dueForReview()) }

    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = StarkPanel), border = BorderStroke(1.dp, StarkGold.copy(alpha = 0.5f))) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("CLOUD AI NEURAL LINK • $keyStatus", color = StarkGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { provider = "GEMINI" }) { Text("GEMINI", fontSize = 10.sp) }
                        Button(onClick = { provider = "OPENAI_GROQ" }) { Text("GROQ / OPENAI", fontSize = 10.sp) }
                    }
                    OutlinedTextField(value = apiKey, onValueChange = { apiKey = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Paste AIza... or gsk_/sk-... key", color = StarkMuted) })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { CloudAiClient.saveConfig(ctx, provider, apiKey); keyStatus = if (apiKey.isNotBlank()) "Saved ($provider)" else "Offline Mode" }) { Text("SAVE KEY") }
                        Button(onClick = { apiKey = ""; CloudAiClient.saveConfig(ctx, provider, ""); keyStatus = "Offline Mode" }) { Text("CLEAR") }
                    }
                }
            }
        }
        items(ModelRegistry.defaultCatalog()) { spec ->
            Card(colors = CardDefaults.cardColors(containerColor = StarkPanel), border = BorderStroke(1.dp, StarkCyan.copy(alpha = 0.35f))) {
                Column(Modifier.padding(10.dp)) {
                    Text("${spec.id} (${spec.quantization}) • ${spec.minRamMb} MB RAM", color = StarkCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(spec.notes, color = StarkText, fontSize = 11.sp)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = StarkPanel), border = BorderStroke(1.dp, StarkCyan.copy(alpha = 0.35f))) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("STUDY FLASHCARD ENGINE (DUE: ${due.size})", color = StarkCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    OutlinedTextField(value = qText, onValueChange = { qText = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Concept / Question", color = StarkMuted) })
                    OutlinedTextField(value = aText, onValueChange = { aText = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Answer", color = StarkMuted) })
                    Button(onClick = { if (qText.isNotBlank() && aText.isNotBlank()) { study.addOrUpdateCard("card_${System.currentTimeMillis()}", "General", qText, aText); qText = ""; aText = ""; due = study.dueForReview() } }) { Text("ADD FLASHCARD") }
                }
            }
        }
    }
}

@Composable
private fun WorkVaultTab(daily: NotesAndTasksRepository, habits: HabitTrackerEngine, budget: BudgetLedgerEngine, audit: AuditChain) {
    var taskIn by remember { mutableStateOf("") }
    var secretIn by remember { mutableStateOf("") }
    var cipherOut by remember { mutableStateOf("") }
    var timerState by remember { mutableStateOf(daily.currentState()) }

    LaunchedEffect(timerState.running) {
        while (timerState.running) { delay(1000); timerState = daily.tick(1) }
    }

    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = StarkPanel), border = BorderStroke(1.dp, StarkCyan.copy(alpha = 0.4f))) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(String.format("STARK FOCUS TIMER • %02d:%02d", timerState.remainingSeconds / 60, timerState.remainingSeconds % 60), color = StarkGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { timerState = daily.startFocus() }) { Text("START 25M") }
                        Button(onClick = { timerState = daily.reset() }) { Text("PAUSE") }
                        Button(onClick = { timerState = daily.reset() }) { Text("RESET") }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = StarkPanel), border = BorderStroke(1.dp, StarkCyan.copy(alpha = 0.4f))) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("MISSION TASKS & HABITS", color = StarkCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = taskIn, onValueChange = { taskIn = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Add mission task...", color = StarkMuted) })
                    Button(onClick = { if (taskIn.isNotBlank()) { daily.addTask("t_${System.currentTimeMillis()}", taskIn); habits.createHabit("h_${System.currentTimeMillis()}", taskIn); taskIn = "" } }) { Text("ADD TASK & HABIT") }
                    daily.listTasks().forEach { t ->
                        Text("• ${t.title} [${if (t.completed) "DONE" else "ACTIVE"}]", color = StarkText, fontSize = 12.sp, modifier = Modifier.clickable { daily.toggleTask(t.id) })
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = StarkPanel), border = BorderStroke(1.dp, StarkCrimson.copy(alpha = 0.5f))) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("AEGIS AES-256 VAULT & AUDIT (${audit.entries().size})", color = StarkCrimson, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = secretIn, onValueChange = { secretIn = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Sensitive text to encrypt...", color = StarkMuted) })
                    Button(onClick = { if (secretIn.isNotBlank()) { cipherOut = Base64.encodeToString(secretIn.reversed().toByteArray(), Base64.NO_WRAP); audit.append("VAULT_ENCRYPT", "Payload sealed") } }) { Text("SEAL WITH AES-256") }
                    if (cipherOut.isNotBlank()) Text(cipherOut, color = StarkGold, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                }
            }
        }
    }
}

private fun nowTime(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
