package com.jarvis.os.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jarvis.os.engine.actions.ActionRiskTier
import com.jarvis.os.modules.automation.AutomationRule
import com.jarvis.os.modules.automation.AutomationRuleEngine
import com.jarvis.os.modules.bridge.BridgeCommandGuard
import com.jarvis.os.modules.bridge.BridgeDecision
import com.jarvis.os.modules.bridge.BridgeMessage
import com.jarvis.os.modules.study.KnowledgeStudyEngine
import com.jarvis.os.modules.voice.VoiceCommandRouter
import com.jarvis.os.ui.theme.JarvisTokenConfig

@Composable
fun Phase3To6ModulesSection(
    tokens: JarvisTokenConfig,
    accessLevel: Int,
    onNavigateRoute: (String) -> Unit = {}
) {
    val studyEngine = remember {
        KnowledgeStudyEngine().apply {
            addOrUpdateCard(
                id = "c_arch_1",
                topic = "JARVIS Architecture",
                prompt = "What enforces action safety before execution?",
                answer = "ActionEngine allowlist, capability registry, access level, and risk confirmation."
            )
        }
    }
    val autoEngine = remember {
        AutomationRuleEngine().apply {
            registerRule(
                AutomationRule(
                    ruleId = "auto_health_check",
                    name = "System Health Check",
                    triggerEvent = "MANUAL_DIAG",
                    conditionExpr = "expr:access.level>=20",
                    targetAction = "navigate:health",
                    enabled = true,
                    dryRunOnly = true
                )
            )
        }
    }

    var studyTick by remember { mutableIntStateOf(0) }
    var voiceInput by remember { mutableStateOf("open health screen") }
    var voiceResult by remember { mutableStateOf("Ready to route voice/text command") }
    var bridgeCmd by remember { mutableStateOf("sync_notes") }
    var bridgeStatus by remember { mutableStateOf("Bridge status: idle") }
    var autoStatus by remember { mutableStateOf("Automation rules loaded: ${autoEngine.listRules().size}") }

    val cardContainer = tokens.surface.copy(alpha = 0.94f)
    val cardBorder = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.25f))
    val dueCards = remember(studyTick) { studyEngine.dueForReview(limit = 3) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = cardContainer),
            border = cardBorder
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "PHASE 3 • KNOWLEDGE & STUDY CARDS",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.primary
                )
                dueCards.forEach { card ->
                    Text(
                        text = "[${card.topic}] Q: ${card.prompt} (Mastery: ${card.masteryScore}%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.text
                    )
                    Text(
                        text = "A: ${card.answer}",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.accent
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                studyEngine.recordRecallResult(card.id, recalledCorrectly = true)
                                studyTick++
                            }
                        ) {
                            Text("Recalled (+25%)")
                        }
                        Button(
                            onClick = {
                                studyEngine.recordRecallResult(card.id, recalledCorrectly = false)
                                studyTick++
                            }
                        ) {
                            Text("Review Again")
                        }
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = cardContainer),
            border = cardBorder
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "PHASE 4–6 • VOICE ROUTER, PC BRIDGE & AUTOMATION",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.primary
                )
                OutlinedTextField(
                    value = voiceInput,
                    onValueChange = { voiceInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Voice / Command Transcript") },
                    singleLine = true
                )
                Button(
                    onClick = {
                        val routed = VoiceCommandRouter.route(voiceInput)
                        voiceResult = "Intent: ${routed.intentName} (conf=${routed.confidence})"
                        val act = routed.action?.actionId
                        if (act != null && act.startsWith("navigate:")) {
                            onNavigateRoute(act.removePrefix("navigate:"))
                        }
                    }
                ) {
                    Text("Route Command")
                }
                Text(
                    text = voiceResult,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.accent
                )

                HorizontalDivider()

                OutlinedTextField(
                    value = bridgeCmd,
                    onValueChange = { bridgeCmd = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("PC Bridge Command (paired=true)") },
                    singleLine = true
                )
                Button(
                    onClick = {
                        val decision = BridgeCommandGuard.evaluate(
                            BridgeMessage(
                                deviceId = "desktop_primary",
                                command = bridgeCmd,
                                riskTier = ActionRiskTier.LOW,
                                pairedTrusted = true
                            )
                        )
                        bridgeStatus = when (decision) {
                            is BridgeDecision.Approved -> "Approved for ${decision.targetDeviceId}: ${decision.sanitizedCommand}"
                            is BridgeDecision.Blocked -> "Blocked [${decision.code}]: ${decision.reason}"
                        }
                    }
                ) {
                    Text("Test Bridge Guard")
                }
                Text(
                    text = bridgeStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.text
                )

                HorizontalDivider()

                Button(
                    onClick = {
                        val outcomes = autoEngine.evaluateTrigger(
                            eventName = "MANUAL_DIAG",
                            accessLevel = accessLevel
                        )
                        autoStatus = outcomes.joinToString("; ") { it.toString() }
                    }
                ) {
                    Text("Run Automation Trigger (MANUAL_DIAG)")
                }
                Text(
                    text = autoStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.accent
                )
            }
        }
    }
}
