package com.jarvis.os.ui.hud

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.os.ai.core.CloudAiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.jarvis.os.ai.core.ModelRegistry
import com.jarvis.os.modules.daily.FocusTimerController
import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.modules.finance.BudgetLedgerEngine
import com.jarvis.os.modules.finance.LedgerEntryType
import com.jarvis.os.modules.habits.HabitTrackerEngine
import com.jarvis.os.modules.study.KnowledgeStudyEngine
import com.jarvis.os.services.backup.WorkspaceSnapshotExporter
import com.jarvis.os.services.device.DeviceControlBridge
import com.jarvis.os.services.security.AuditChain
import com.jarvis.os.services.security.PinLockController
import com.jarvis.os.services.security.PinUnlockResult
import com.jarvis.os.services.security.VaultCipherEngine

private val HudBgDeep = Color(0xFF040B14)
private val HudSurface = Color(0xFF0A1626)
private val HudCardBorder = Color(0xFF163A59)
private val HudCyan = Color(0xFF00E5FF)
private val HudCyanGlow = Color(0x4400E5FF)
private val HudAmber = Color(0xFFFFB300)
private val HudTextPrimary = Color(0xFFE6F7FF)
private val HudTextMuted = Color(0xFF7FA6C2)

data class LivePhoneStats(val batteryPct: Int, val isCharging: Boolean, val freeRamMb: Long, val totalRamMb: Long)

fun readLivePhoneStats(context: Context): LivePhoneStats {
    val bat = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val lvl = bat?.getIntExtra(BatteryManager.EXTRA_LEVEL, 80) ?: 80
    val scl = bat?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val st = bat?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val pct = ((lvl * 100f) / scl.coerceAtLeast(1)).toInt().coerceIn(0, 100)
    val chg = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val mi = ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
    return LivePhoneStats(pct, chg, (mi.availMem / 1048576L).coerceAtLeast(256L), (mi.totalMem / 1048576L).coerceAtLeast(1024L))
}

@Composable
fun JarvisHudApp(
    onSpeakText: (String) -> Unit,
    onRequestMic: () -> Unit,
    externalVoiceQuery: String?,
    onVoiceQueryConsumed: () -> Unit
) {
    val ctx = LocalContext.current
    val dailyRepo = remember { NotesAndTasksRepository().apply { addTask("t1", "Verify JARVIS Nano & HUD", 1) } }
    val habitEngine = remember { HabitTrackerEngine().apply { createHabit("h1", "Systems & Kernel Study") } }
    val budgetEngine = remember { BudgetLedgerEngine().apply { recordEntry("b1", LedgerEntryType.INCOME, "Wallet", 5000.0) } }
    val focusTimer = remember { FocusTimerController() }
    val studyEngine = remember { KnowledgeStudyEngine().apply { addOrUpdateCard("s1", "C++20 Kernel", "Core I/O", "Zero-copy ring buffers and io_uring") } }
    val auditChain = remember { AuditChain().apply { append("BOOT", "HUD_INIT_SUCCESS") } }
    val pinCtrl = remember { PinLockController() }
    val brain = remember { JarvisSmartBrain(dailyRepo, habitEngine, budgetEngine) }

    var tab by remember { mutableIntStateOf(0) }
    var ttsOn by remember { mutableStateOf(true) }
    var cmd by remember { mutableStateOf("") }
    var stats by remember { mutableStateOf(readLivePhoneStats(ctx)) }
    val msgs = remember { mutableStateListOf(HudChatMessage(1L, false, "JARVIS Nano 0.5B Online, Sir. All 5 subsystems active.", "BOOT")) }

    fun runCmd(raw: String) {
        stats = readLivePhoneStats(ctx)
        val q = raw.trim()
        if (q.isNotEmpty()) {
            msgs.add(HudChatMessage(System.nanoTime(), true, q, "USER"))
            auditChain.append("CMD", q.take(32))
        }
        val r = brain.respond(ctx, q, stats.batteryPct, stats.isCharging, stats.freeRamMb, stats.totalRamMb)
        msgs.add(HudChatMessage(System.nanoTime() + 1L, false, r.displayText, r.tag))
        if (ttsOn) onSpeakText(r.spokenText)
        r.navigateToTab?.let { tab = it }
    }

    if (!externalVoiceQuery.isNullOrBlank()) {
        val v = externalVoiceQuery
        onVoiceQueryConsumed()
        runCmd(v)
    }

    val inf = rememberInfiniteTransition(label = "arc")
    val spin by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(6500, easing = LinearEasing)), label = "spin")
    val pulse by inf.animateFloat(0.75f, 1f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "pulse")

    Scaffold(
        containerColor = HudBgDeep,
        topBar = {
            Card(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                colors = CardDefaults.cardColors(containerColor = HudSurface),
                border = BorderStroke(1.dp, HudCardBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(58.dp).clip(CircleShape).clickable { runCmd("status") }, contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawCircle(HudCyanGlow, radius = (size.minDimension / 2f) * pulse)
                            drawArc(HudCyan, spin, 250f, false, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                            drawArc(HudAmber, -spin * 1.4f, 110f, false, Offset(8.dp.toPx(), 8.dp.toPx()), Size(size.width - 16.dp.toPx(), size.height - 16.dp.toPx()), style = Stroke(2.dp.toPx()))
                            drawCircle(HudCyan, radius = 7.dp.toPx() * pulse)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("J.A.R.V.I.S. OS • NANO 0.5B", color = HudCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("PWR ${stats.batteryPct}% • RAM ${stats.freeRamMb}/${stats.totalRamMb}MB", color = HudTextPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        Text("ALL MODULES UNIFIED • SHIELD ON", color = HudTextMuted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    }
                    Button(
                        onClick = { ttsOn = !ttsOn },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF122C42), contentColor = HudCyan),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) { Text(if (ttsOn) "VOICE" else "MUTE", fontFamily = FontFamily.Monospace, fontSize = 10.sp) }
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = HudSurface) {
                listOf("HUD", "AI/STUDY", "WORK", "VAULT", "DEVICE").forEachIndexed { i, label ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Box(Modifier.size(7.dp).clip(CircleShape).background(if (tab == i) HudCyan else HudTextMuted)) },
                        label = { Text(label, fontFamily = FontFamily.Monospace, fontSize = 9.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedTextColor = HudCyan, unselectedTextColor = HudTextMuted, indicatorColor = HudCyanGlow)
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(HudBgDeep, Color(0xFF02060C)))).padding(pad)) {
            when (tab) {
                0 -> Column(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("status", "torch on", "torch off", "open youtube", "open settings", "calc 128*16").forEach { c ->
                            FilterChip(selected = false, onClick = { runCmd(c) }, label = { Text(c, color = HudCyan, fontFamily = FontFamily.Monospace, fontSize = 11.sp) })
                        }
                    }
                    LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(msgs, key = { it.id }) { m ->
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = if (m.isUser) Alignment.End else Alignment.Start) {
                                Card(colors = CardDefaults.cardColors(containerColor = if (m.isUser) Color(0xFF102A42) else HudSurface), border = BorderStroke(1.dp, HudCardBorder)) {
                                    Column(Modifier.padding(10.dp)) {
                                        Text("[${m.tag}] ${m.timestamp}", color = if (m.isUser) HudAmber else HudCyan, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                                        Text(m.text, color = HudTextPrimary, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = onRequestMic, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF122C42), contentColor = HudCyan)) { Text("MIC", fontSize = 11.sp) }
                        Spacer(Modifier.width(6.dp))
                        OutlinedTextField(
                            value = cmd, onValueChange = { cmd = it }, modifier = Modifier.weight(1f), singleLine = true,
                            placeholder = { Text("Command JARVIS Nano...", color = HudTextMuted, fontSize = 12.sp) },
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = HudTextPrimary, unfocusedTextColor = HudTextPrimary, focusedBorderColor = HudCyan, unfocusedBorderColor = HudCardBorder)
                        )
                        Spacer(Modifier.width(6.dp))
                        Button(onClick = { val s = cmd; cmd = ""; runCmd(s) }, colors = ButtonDefaults.buttonColors(containerColor = HudCyan, contentColor = HudBgDeep)) { Text("RUN", fontWeight = FontWeight.Bold) }
                    }
                }
                1 -> AiAndStudyHudTab(studyEngine = studyEngine)
                2 -> WorkspaceFullTab(dailyRepo = dailyRepo, habitEngine = habitEngine, focusTimer = focusTimer)
                3 -> VaultAndAuditFullTab(pinCtrl = pinCtrl, budgetEngine = budgetEngine, auditChain = auditChain, dailyRepo = dailyRepo, habitEngine = habitEngine)
                4 -> DeviceAndAppsFullTab(ctx = ctx, stats = stats, onRefresh = { stats = readLivePhoneStats(ctx) })
            }
        }
    }
}

@Composable
private fun AiAndStudyHudTab(studyEngine: KnowledgeStudyEngine) {
    val ctx = LocalContext.current
    var provider by remember { mutableStateOf(CloudAiClient.getProvider(ctx)) }
    var apiKey by remember { mutableStateOf(CloudAiClient.getApiKey(ctx)) }
    var keyStatus by remember { mutableStateOf(if (apiKey.isNotBlank()) "Key Active ($provider)" else "Offline Mode (No Key)") }
    var topic by remember { mutableStateOf("") }
    var noteBody by remember { mutableStateOf("") }
    var tick by remember { mutableIntStateOf(0) }
    val models = remember { ModelRegistry.defaultCatalog() }
    val studyNotes = remember(tick) { studyEngine.dueForReview(50) }

    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = HudSurface), border = BorderStroke(1.dp, HudCardBorder)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("CLOUD AI API KEY • $keyStatus", color = HudAmber, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { provider = "GEMINI" }) { Text("GEMINI", fontSize = 10.sp) }
                        Button(onClick = { provider = "OPENAI_GROQ" }) { Text("GROQ / OPENAI", fontSize = 10.sp) }
                    }
                    OutlinedTextField(
                        value = apiKey, onValueChange = { apiKey = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                        placeholder = { Text("Paste AIza... or gsk_/sk-... key", color = HudTextMuted) },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = HudTextPrimary, unfocusedTextColor = HudTextPrimary, focusedBorderColor = HudCyan)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            CloudAiClient.saveConfig(ctx, provider, apiKey)
                            keyStatus = if (apiKey.isNotBlank()) "Saved ($provider)" else "Cleared (Offline Mode)"
                        }) { Text("SAVE KEY") }
                        Button(onClick = {
                            apiKey = ""
                            CloudAiClient.saveConfig(ctx, provider, "")
                            keyStatus = "Cleared (Offline Mode)"
                        }) { Text("CLEAR") }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("OFFLINE AI MODEL REGISTRY (DEFAULT: JARVIS NANO 0.5B)", color = HudCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        items(models) { m ->
            Card(colors = CardDefaults.cardColors(containerColor = HudSurface), border = BorderStroke(1.dp, HudCardBorder)) {
                Column(Modifier.fillMaxWidth().padding(10.dp)) {
                    Text("${m.displayName} (${m.modelId})", color = HudAmber, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("RAM Required: ${m.minRamMb} MB • Ctx: ${m.contextTokens}", color = HudTextMuted, fontSize = 11.sp)
                }
            }
        }
        item {
            Spacer(Modifier.height(4.dp))
            Text("KNOWLEDGE & STUDY ENGINE", color = HudCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            OutlinedTextField(value = topic, onValueChange = { topic = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Study topic...", color = HudTextMuted) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = HudTextPrimary, unfocusedTextColor = HudTextPrimary, focusedBorderColor = HudCyan))
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = noteBody, onValueChange = { noteBody = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Key concept / summary...", color = HudTextMuted) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = HudTextPrimary, unfocusedTextColor = HudTextPrimary, focusedBorderColor = HudCyan))
            Spacer(Modifier.height(6.dp))
            Button(onClick = {
                if (topic.isNotBlank() && noteBody.isNotBlank()) {
                    studyEngine.addOrUpdateCard("st_${System.currentTimeMillis()}", topic.trim(), "Note", noteBody.trim())
                    topic = ""; noteBody = ""; tick++
                }
            }, colors = ButtonDefaults.buttonColors(containerColor = HudCyan, contentColor = HudBgDeep)) { Text("SAVE STUDY CARD", fontWeight = FontWeight.Bold) }
        }
        items(studyNotes) { sn ->
            Card(colors = CardDefaults.cardColors(containerColor = HudSurface), border = BorderStroke(1.dp, HudCardBorder)) {
                Column(Modifier.fillMaxWidth().padding(10.dp)) {
                    Text(sn.topic, color = HudCyan, fontWeight = FontWeight.Bold)
                    Text(sn.answer, color = HudTextPrimary, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun WorkspaceFullTab(dailyRepo: NotesAndTasksRepository, habitEngine: HabitTrackerEngine, focusTimer: FocusTimerController) {
    var tick by remember { mutableIntStateOf(0) }
    var taskIn by remember { mutableStateOf("") }
    var focusState by remember { mutableStateOf(focusTimer.currentState()) }
    val tasks = remember(tick) { dailyRepo.listTasks(true) }
    val notes = remember(tick) { dailyRepo.searchNotes("") }
    val habits = remember(tick) { habitEngine.listHabits() }

    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = HudSurface), border = BorderStroke(1.dp, HudCardBorder)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("FOCUS TIMER: ${focusState.remainingSeconds / 60}m ${focusState.remainingSeconds % 60}s (${focusState.phase})", color = HudAmber, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { focusState = focusTimer.startFocus() }) { Text("START") }
                        Button(onClick = { focusState = focusTimer.tick(60) }) { Text("-1 MIN") }
                        Button(onClick = { focusState = focusTimer.reset() }) { Text("RESET") }
                    }
                }
            }
        }
        item {
            Row {
                OutlinedTextField(value = taskIn, onValueChange = { taskIn = it }, modifier = Modifier.weight(1f), singleLine = true, placeholder = { Text("Add mission task...", color = HudTextMuted) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = HudTextPrimary, unfocusedTextColor = HudTextPrimary, focusedBorderColor = HudCyan))
                Spacer(Modifier.width(8.dp))
                Button(onClick = { if (taskIn.isNotBlank()) { dailyRepo.addTask("t_${System.currentTimeMillis()}", taskIn.trim(), 1); taskIn = ""; tick++ } }, colors = ButtonDefaults.buttonColors(containerColor = HudCyan, contentColor = HudBgDeep)) { Text("ADD") }
            }
        }
        items(tasks, key = { it.id }) { t ->
            Card(colors = CardDefaults.cardColors(containerColor = HudSurface), border = BorderStroke(1.dp, HudCardBorder)) {
                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (t.completed) "[DONE] ${t.title}" else "[OPEN] ${t.title}", color = HudTextPrimary, modifier = Modifier.weight(1f))
                    if (!t.completed) Button(onClick = { dailyRepo.toggleTask(t.id); tick++ }) { Text("DONE", fontSize = 10.sp) }
                }
            }
        }
        item {
            Text("NOTES (${notes.size}) • HABITS (${habits.size})", color = HudCyan, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        }
        items(habits, key = { it.id }) { h ->
            Card(colors = CardDefaults.cardColors(containerColor = HudSurface), border = BorderStroke(1.dp, HudCardBorder)) {
                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${h.title} • Streak: ${h.completedDayIndices.size}d", color = HudTextPrimary, modifier = Modifier.weight(1f))
                    Button(onClick = { habitEngine.markCompleted(h.id, h.completedDayIndices.size + 1); tick++ }) { Text("+1 DAY", fontSize = 10.sp) }
                }
            }
        }
    }
}

@Composable
private fun VaultAndAuditFullTab(
    pinCtrl: PinLockController,
    budgetEngine: BudgetLedgerEngine,
    auditChain: AuditChain,
    dailyRepo: NotesAndTasksRepository,
    habitEngine: HabitTrackerEngine
) {
    var pin by remember { mutableStateOf("") }
    var info by remember { mutableStateOf("PBKDF2 + AES-256-GCM Ready") }
    var plainText by remember { mutableStateOf("secret_kernel_note") }
    var cipherOut by remember { mutableStateOf("") }
    val aesKey = remember { VaultCipherEngine.generateKey() }
    var backupPreview by remember { mutableStateOf("") }
    val sum = budgetEngine.summary()

    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = HudSurface), border = BorderStroke(1.dp, HudCardBorder)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("PIN VAULT LOCK • $info", color = HudCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = pin, onValueChange = { pin = it }, singleLine = true, placeholder = { Text("4-8 digit PIN", color = HudTextMuted) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = HudTextPrimary, unfocusedTextColor = HudTextPrimary, focusedBorderColor = HudCyan))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { info = if (pinCtrl.setPin(pin)) "PIN Configured" else "Use 4-8 digits" }) { Text("SET") }
                        Button(onClick = { pinCtrl.lockNow(); info = "Locked" }) { Text("LOCK") }
                        Button(onClick = { info = when (val r = pinCtrl.unlock(pin)) { is PinUnlockResult.Unlocked -> "Unlocked"; is PinUnlockResult.WrongPin -> "Wrong (${r.remainingAttempts} left)"; is PinUnlockResult.LockedOut -> "Locked Out"; PinUnlockResult.PinNotConfigured -> "Set PIN First" } }) { Text("UNLOCK") }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = HudSurface), border = BorderStroke(1.dp, HudCardBorder)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("AES-256-GCM LIVE VAULT CIPHER", color = HudAmber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = plainText, onValueChange = { plainText = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = HudTextPrimary, unfocusedTextColor = HudTextPrimary, focusedBorderColor = HudCyan))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { cipherOut = VaultCipherEngine.encrypt(plainText, aesKey) }) { Text("ENCRYPT") }
                        Button(onClick = { cipherOut = VaultCipherEngine.decrypt(cipherOut, aesKey) ?: "Decrypt failed" }) { Text("DECRYPT") }
                    }
                    if (cipherOut.isNotEmpty()) Text(cipherOut, color = HudTextPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = HudSurface), border = BorderStroke(1.dp, HudCardBorder)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("LEDGER: ₹${sum.netBalance.toInt()} • AUDIT CHAIN: ${auditChain.snapshot().size} entries (valid=${auditChain.verifyChain()})", color = HudCyan, fontSize = 11.sp)
                    Button(onClick = {
                        backupPreview = WorkspaceSnapshotExporter.exportToJson(dailyRepo, habitEngine, budgetEngine).take(180) + "..."
                    }) { Text("EXPORT JSON SNAPSHOT") }
                    if (backupPreview.isNotEmpty()) Text(backupPreview, color = HudTextMuted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun DeviceAndAppsFullTab(ctx: Context, stats: LivePhoneStats, onRefresh: () -> Unit) {
    var appFilter by remember { mutableStateOf("") }
    var hwStatus by remember { mutableStateOf("Ready") }
    val allApps = remember { DeviceControlBridge.listLaunchableApps(ctx) }
    val filtered = remember(appFilter, allApps) {
        if (appFilter.isBlank()) allApps.take(25)
        else allApps.filter { it.label.lowercase().contains(appFilter.lowercase()) }.take(25)
    }

    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = HudSurface), border = BorderStroke(1.dp, HudCardBorder)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("HARDWARE & TELEMETRY • $hwStatus", color = HudCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("Battery: ${stats.batteryPct}% • RAM: ${stats.freeRamMb}/${stats.totalRamMb} MB • ${DeviceControlBridge.getStorageSummary()}", color = HudTextPrimary, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onRefresh) { Text("SCAN") }
                        Button(onClick = { hwStatus = DeviceControlBridge.toggleFlashlight(ctx, true) }) { Text("TORCH ON") }
                        Button(onClick = { hwStatus = DeviceControlBridge.toggleFlashlight(ctx, false) }) { Text("TORCH OFF") }
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = appFilter, onValueChange = { appFilter = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Search installed apps (${allApps.size})...", color = HudTextMuted) },
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = HudTextPrimary, unfocusedTextColor = HudTextPrimary, focusedBorderColor = HudCyan)
            )
        }
        items(filtered, key = { it.packageName }) { app ->
            Card(colors = CardDefaults.cardColors(containerColor = HudSurface), border = BorderStroke(1.dp, HudCardBorder)) {
                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(app.label, color = HudTextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(app.packageName, color = HudTextMuted, fontSize = 10.sp)
                    }
                    Button(onClick = { hwStatus = DeviceControlBridge.launchAppByName(ctx, app.label) }, colors = ButtonDefaults.buttonColors(containerColor = HudCyan, contentColor = HudBgDeep)) {
                        Text("OPEN", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
