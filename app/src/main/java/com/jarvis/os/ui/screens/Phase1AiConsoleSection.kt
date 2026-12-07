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
    guard: DeviceGuardSnapshot = DeviceGuardSnapshot(),
    onNavigateRoute: (String) -> Unit = {}
) {
    val orchestrator = remember { AiOrchestrator() }
    var promptInput by remember { mutableStateOf("") }
    var modelStatus by remember { mutableStateOf("Model: ${orchestrator.currentModelName()}") }
    var latestReply by remember { mutableStateOf("Offline AI Core ready. Load model or send a prompt.") }
    var suggestedRoute by remember { mutableStateOf<String?>(null) }

    val cardContainer = tokens.surface.copy(alpha = 0.94f)
    val cardBorder = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.25f))

    Card(
        colors = CardDefaults.cardColors(containerColor = cardContainer),
        border = cardBorder
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "PHASE 1 • LOCAL AI CORE",
                style = MaterialTheme.typography.titleMedium,
                color = tokens.primary
            )
            Text(
                text = "$modelStatus • RAM: ${guard.availableRamMb}MB • Threads: ${guard.recommendedThreads()}",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.text
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        when (val res = orchestrator.loadDefaultModel(guard)) {
                            is ModelLoadDecision.ReadyToLoad -> {
                                modelStatus = "Loaded: ${res.model.displayName} (${res.threads}T)"
                            }
                            is ModelLoadDecision.Blocked -> {
                                modelStatus = "Blocked [${res.reasonCode}]: ${res.reason}"
                            }
                        }
                    }
                ) {
                    Text("Load Qwen 0.5B")
                }
                Button(
                    onClick = {
                        orchestrator.unloadModel()
                        modelStatus = "Model: ${orchestrator.currentModelName()}"
                    }
                ) {
                    Text("Unload")
                }
            }

            OutlinedTextField(
                value = promptInput,
                onValueChange = { promptInput = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Ask JARVIS (Offline)") },
                singleLine = true
            )

            Button(
                onClick = {
                    if (promptInput.isNotBlank()) {
                        val turn = orchestrator.sendUserMessage(promptInput)
                        latestReply = turn.assistantTurn.content
                        suggestedRoute = turn.proposedAction?.actionId
                            ?.takeIf { it.startsWith("navigate:") }
                            ?.removePrefix("navigate:")
                        promptInput = ""
                    }
                }
            ) {
                Text("Send Prompt")
            }

            Text(
                text = latestReply,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.accent
            )

            suggestedRoute?.let { target ->
                Button(onClick = { onNavigateRoute(target) }) {
                    Text("Approve Navigation -> $target")
                }
            }
        }
    }
}
