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
import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.modules.finance.BudgetLedgerEngine
import com.jarvis.os.modules.finance.LedgerEntryType
import com.jarvis.os.modules.habits.HabitTrackerEngine
import com.jarvis.os.services.security.PinLockController
import com.jarvis.os.services.security.PinUnlockResult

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
    val dailyRepo = remember { NotesAndTasksRepository().apply { addTask("t1", "Test JARVIS voice commands", 1) } }
    val habitEngine = remember { HabitTrackerEngine().apply { createHabit("h1", "Daily System Review") } }
    val budgetEngine = remember { BudgetLedgerEngine().apply { recordEntry("b1", LedgerEntryType.INCOME, "Wallet", 5000.0) } }
    val pinCtrl = remember { PinLockController() }
    val brain = remember { JarvisSmartBrain(dailyRepo, habitEngine, budgetEngine) }

    var tab by remember { mutableIntStateOf(0) }
    var ttsOn by remember { mutableStateOf(true) }
    var cmd by remember { mutableStateOf("") }
    var stats by remember { mutableStateOf(readLivePhoneStats(ctx)) }
    val msgs = remember { mutableStateListOf(HudChatMessage(1L, false, "JARVIS Online, Sir. Tap Arc Reactor or enter a command.", "BOOT")) }

    fun runCmd(raw: String) {
        stats = readLivePhoneStats(ctx)
        val q = raw.trim()
        if (q.isNotEmpty()) msgs.add(HudChatMessage(System.nanoTime(), true, q, "USER"))
        val r = brain.respond(q, stats.batteryPct, stats.isCharging, stats.freeRamMb, stats.totalRamMb)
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
                modifier = Modifier.fillMaxWidth().padding(10.dp),
                colors = CardDefaults.cardColors(containerColor = HudSurface),
                border = BorderStroke(1.dp, HudCardBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(64.dp).clip(CircleShape).clickable { runCmd("status") }, contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawCircle(HudCyanGlow, radius = (size.minDimension / 2f) * pulse)
                            drawArc(HudCyan, spin, 250f, false, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                            drawArc(HudAmber, -spin * 1.4f, 110f, false, Offset(9.dp.toPx(), 9.dp.toPx()), Size(size.width - 18.dp.toPx(), size.height - 18.dp.toPx()), style = Stroke(2.dp.toPx()))
                            drawCircle(HudCyan, radius = 8.dp.toPx() * pulse)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("J.A.R.V.I.S. OS", color = HudCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("PWR ${stats.batteryPct}% • RAM ${stats.freeRamMb}/${stats.totalRamMb}MB", color = HudTextPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        Text("OFFLINE KERNEL • SHIELD ARMED", color = HudTextMuted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    }
                    Button(
                        onClick = { ttsOn = !ttsOn },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF122C42), contentColor = HudCyan),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) { Text(if (ttsOn) "VOICE ON" else "MUTED", fontFamily = FontFamily.Monospace, fontSize = 10.sp) }
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = HudSurface) {
                listOf("HUD", "TASKS", "VAULT", "DEVICE").forEachIndexed { i, label ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Box(Modifier.size(8.dp).clip(CircleShape).background(if (tab == i) HudCyan else HudTextMuted)) },
                        label = { Text(label, fontFamily = FontFamily.Monospace, fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedTextColor = HudCyan, unselectedTextColor = HudTextMuted, indicatorColor = HudCyanGlow)
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(HudBgDeep, Color(0xFF02060C)))).padding(pad)) {
            when (tab) {
                0 -> Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("status", "time", "calc 128 * 16", "add task build apk", "note core hud", "expense 150 tea").forEach { c ->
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
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = onRequestMic, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF122C42), contentColor = HudCyan)) { Text("MIC", fontSize = 11.sp) }
                        Spacer(Modifier.width(6.dp))
                        OutlinedTextField(
                            value = cmd, onValueChange = { cmd = it }, modifier = Modifier.weight(1f), singleLine = true,
                            placeholder = { Text("Ask JARVIS...", color = HudTextMuted, fontSize = 12.sp) },
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = HudTextPrimary, unfocusedTextColor = HudTextPrimary, focusedBorderColor = HudCyan, unfocusedBorderColor = HudCardBorder)
                        )
                        Spacer(Modifier.width(6.dp))
                        Button(onClick = { val s = cmd; cmd = ""; runCmd(s) }, colors = ButtonDefaults.buttonColors(containerColor = HudCyan, contentColor = HudBgDeep)) { Text("RUN", fontWeight = FontWeight.Bold) }
                    }
                }
                1 -> {
                    var tick by remember { mutableIntStateOf(0) }
                    var taskIn by remember { mutableStateOf("") }
                    val tasks = remember(tick) { dailyRepo.listTasks(true) }
                    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row {
                            OutlinedTextField(value = taskIn, onValueChange = { taskIn = it }, modifier = Modifier.weight(1f), singleLine = true, placeholder = { Text("New task...", color = HudTextMuted) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = HudTextPrimary, unfocusedTextColor = HudTextPrimary, focusedBorderColor = HudCyan))
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = { if (taskIn.isNotBlank()) { dailyRepo.addTask("t_${System.currentTimeMillis()}", taskIn.trim(), 1); taskIn = ""; tick++ } }, colors = ButtonDefaults.buttonColors(containerColor = HudCyan, contentColor = HudBgDeep)) { Text("ADD") }
                        }
                        tasks.forEach { t ->
                            Card(colors = CardDefaults.cardColors(containerColor = HudSurface), border = BorderStroke(1.dp, HudCardBorder)) {
                                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (t.completed) "[DONE] ${t.title}" else "[OPEN] ${t.title}", color = HudTextPrimary, modifier = Modifier.weight(1f))
                                    if (!t.completed) Button(onClick = { dailyRepo.completeTask(t.id); tick++ }) { Text("DONE", fontSize = 10.sp) }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    var pin by remember { mutableStateOf("") }
                    var info by remember { mutableStateOf("PBKDF2 + AES-256-GCM Armed") }
                    val sum = budgetEngine.summary()
                    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Card(colors = CardDefaults.cardColors(containerColor = HudSurface), border = BorderStroke(1.dp, HudCardBorder)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("VAULT PIN LOCK • $info", color = HudCyan, fontSize = 12.sp)
                                OutlinedTextField(value = pin, onValueChange = { pin = it }, singleLine = true, placeholder = { Text("4-8 digit PIN", color = HudTextMuted) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = HudTextPrimary, unfocusedTextColor = HudTextPrimary, focusedBorderColor = HudCyan))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { info = if (pinCtrl.setPin(pin)) "PIN Saved" else "Use 4-8 digits" }) { Text("SET") }
                                    Button(onClick = { pinCtrl.lockNow(); info = "Locked" }) { Text("LOCK") }
                                    Button(onClick = { info = when (val r = pinCtrl.unlock(pin)) { is PinUnlockResult.Unlocked -> "Unlocked"; is PinUnlockResult.WrongPin -> "Wrong (${r.remainingAttempts} left)"; is PinUnlockResult.LockedOut -> "Locked Out"; PinUnlockResult.PinNotConfigured -> "Set PIN First" } }) { Text("UNLOCK") }
                                }
                            }
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = HudSurface), border = BorderStroke(1.dp, HudCardBorder)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                Text("LEDGER NET BALANCE: ₹${sum.netBalance.toInt()} (Expense: ₹${sum.totalExpense.toInt()})", color = HudAmber, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
                3 -> Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Card(colors = CardDefaults.cardColors(containerColor = HudSurface), border = BorderStroke(1.dp, HudCardBorder)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("LIVE PHONE TELEMETRY", color = HudCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            Text("Battery: ${stats.batteryPct}% (${if (stats.isCharging) "Charging" else "Discharging"})", color = HudTextPrimary)
                            Text("Free RAM: ${stats.freeRamMb} MB / ${stats.totalRamMb} MB", color = HudTextPrimary)
                            Button(onClick = { stats = readLivePhoneStats(ctx) }, colors = ButtonDefaults.buttonColors(containerColor = HudCyan, contentColor = HudBgDeep)) { Text("REFRESH SCAN") }
                        }
                    }
                }
            }
        }
    }
}
