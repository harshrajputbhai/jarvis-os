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
import com.jarvis.os.modules.automation.AutomationRule
import com.jarvis.os.modules.bridge.BridgeDecision
import com.jarvis.os.services.orchestration.AppServicesCoordinator
import com.jarvis.os.ui.theme.JarvisTokenConfig

@Composable
fun Phase3To6ModulesSection(
    tokens: JarvisTokenConfig,
    accessLevel: Int,
    onNavigateRoute: (String) -> Unit = {}
) {
    val coordinator = remember {
        AppServicesCoordinator().apply {
            seedDefaultStudyCards()
            registerAutomationRule(
                AutomationRule(
                    ruleId = "rule_health_check",
                    name = "Health Trigger Rule",
                    triggerEvent = "SYSTEM_CHECK",
                    conditionExpr = "expr:access.level>=10",
                    targetAction = "navigate:health",
                    dryRunOnly = true
                )
            )
        }
    }

    var voiceTranscript by remember { mutableStateOf("open health screen") }
    var voiceSummary by remember { mutableStateOf("Voice router ready") }
    var bridgeCmd by remember { mutableStateOf("status") }
    var bridgeSummary by remember { mutableStateOf("Bridge guard ready") }
    var studyTick by remember { mutableIntStateOf(0) }
    var autoSummary by remember { mutableStateOf("Automation ready (dry-run)") }

    val cardContainer = tokens.surface.copy(alpha = 0.94f)
    val cardBorder = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.25f))
    val dueCards = remember(studyTick) { coordinator.dueStudyCards(limit = 3) }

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
                text = "PHASES 3–6 • STUDY, VOICE, BRIDGE & AUTOMATION",
                style = MaterialTheme.typography.titleMedium,
                color = tokens.primary
            )

            Text(
                text = "Study Cards Due: ${dueCards.size}",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.text
            )
            dueCards.forEach { card ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "[${card.topic}] ${card.prompt} (Mastery ${card.masteryScore}%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.accent
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                coordinator.studyEngine.recordRecallResult(card.id, true)
                                studyTick++
                            }
                        ) {
                            Text("Recalled")
                        }
                        Button(
                            onClick = {
                                coordinator.studyEngine.recordRecallResult(card.id, false)
                                studyTick++
                            }
                        ) {
                            Text("Missed")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = voiceTranscript,
                onValueChange = { voiceTranscript = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Voice command transcript") },
                singleLine = true
            )
            Button(
                onClick = {
                    val routed = coordinator.routeVoice(voiceTranscript)
                    voiceSummary = "Intent=${routed.intentName} (conf=${routed.confidence}) -> ${routed.action?.actionId ?: "none"}"
                    val actId = routed.action?.actionId
                    if (actId != null && actId.startsWith("navigate:")) {
                        onNavigateRoute(actId.removePrefix("navigate:"))
                    }
                }
            ) {
                Text("Route Voice")
            }
            Text(
                text = voiceSummary,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.text
            )

            OutlinedTextField(
                value = bridgeCmd,
                onValueChange = { bridgeCmd = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Bridge command (ping/status/sync_notes/list_tasks)") },
                singleLine = true
            )
            Button(
                onClick = {
                    val decision = coordinator.dispatchBridge(
                        deviceId = "local_peer_1",
                        command = bridgeCmd,
                        pairedTrusted = true
                    )
                    bridgeSummary = when (decision) {
                        is BridgeDecision.Approved ->
                            "Approved [${decision.targetDeviceId}]: ${decision.sanitizedCommand}"
                        is BridgeDecision.Blocked ->
                            "Blocked [${decision.code}]: ${decision.reason}"
                    }
                }
            ) {
                Text("Send Bridge Cmd")
            }
            Text(
                text = bridgeSummary,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.text
            )

            Button(
                onClick = {
                    val runs = coordinator.triggerAutomation("SYSTEM_CHECK", accessLevel = accessLevel)
                    autoSummary = if (runs.isEmpty()) {
                        "No matching rules for SYSTEM_CHECK"
                    } else {
                        runs.joinToString("; ") { "${it.ruleId}: matched=${it.conditionMatched}, res=${it.executionResult}" }
                    }
                }
            ) {
                Text("Run Automation Trigger")
            }
            Text(
                text = autoSummary,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.accent
            )
        }
    }
}
