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
import com.jarvis.os.ai.core.AiOrchestrator
import com.jarvis.os.ai.core.ModelLoadDecision
import com.jarvis.os.services.env.DeviceGuardSnapshot
import com.jarvis.os.ui.theme.JarvisTokenConfig

@Composable
fun Phase1AiConsoleSection(
    tokens: JarvisTokenConfig,
    guard: DeviceGuardSnapshot,
    onNavigateRoute: (String) -> Unit = {}
) {
    val orchestrator = remember { AiOrchestrator() }
    var promptText by remember { mutableStateOf("open health screen") }
    var statusText by remember { mutableStateOf("Model: ${orchestrator.currentModelName()}") }
    var lastReply by remember { mutableStateOf("Load a local model or send a prompt to test offline AI guard.") }
    var historyTick by remember { mutableIntStateOf(0) }

    val cardContainer = tokens.surface.copy(alpha = 0.94f)
    val cardBorder = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.25f))
    val turns = remember(historyTick) { orchestrator.history() }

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
                text = "PHASE 1 • OFFLINE AI CONSOLE",
                style = MaterialTheme.typography.titleMedium,
                color = tokens.primary
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.accent
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val decision = orchestrator.loadDefaultModel(guard)
                        statusText = when (decision) {
                            is ModelLoadDecision.ReadyToLoad ->
                                "Loaded ${decision.model.displayName} (threads=${decision.threads}, ctx=${decision.contextTokens})"
                            is ModelLoadDecision.Blocked ->
                                "Blocked [${decision.reasonCode}]: ${decision.reason}"
                        }
                    }
                ) {
                    Text("Load Default Model")
                }
                Button(
                    onClick = {
                        orchestrator.unloadModel()
                        statusText = "Model: ${orchestrator.currentModelName()}"
                    }
                ) {
                    Text("Unload")
                }
            }

            OutlinedTextField(
                value = promptText,
                onValueChange = { promptText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Prompt (auto-redacted)") },
                singleLine = true
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (promptText.isNotBlank()) {
                            val res = orchestrator.sendUserMessage(promptText)
                            lastReply = res.assistantTurn.content
                            historyTick++
                            val proposed = res.proposedAction?.actionId
                            if (proposed != null && proposed.startsWith("navigate:")) {
                                onNavigateRoute(proposed.removePrefix("navigate:"))
                            }
                        }
                    }
                ) {
                    Text("Send Prompt")
                }
                Button(
                    onClick = {
                        orchestrator.clearSession()
                        historyTick++
                        lastReply = "Session cleared."
                    }
                ) {
                    Text("Clear")
                }
            }

            Text(
                text = lastReply,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.text
            )

            if (turns.isNotEmpty()) {
                Text(
                    text = "Session turns: ${turns.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.primary
                )
            }
        }
    }
}
