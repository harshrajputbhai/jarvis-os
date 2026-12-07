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
import com.jarvis.os.modules.daily.FocusTimerController
import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.modules.daily.SafeCalculator
import com.jarvis.os.ui.theme.JarvisTokenConfig

@Composable
fun Phase2DailyWorkspaceSection(
    tokens: JarvisTokenConfig,
    dailyRepo: NotesAndTasksRepository
) {
    val timer = remember { FocusTimerController() }
    var noteTitle by remember { mutableStateOf("") }
    var noteBody by remember { mutableStateOf("") }
    var taskTitle by remember { mutableStateOf("") }
    var calcExpr by remember { mutableStateOf("(12 + 8) * 3") }
    var calcResult by remember { mutableStateOf("Result: 60.0") }
    var timerState by remember { mutableStateOf(timer.currentState()) }
    var repoVersion by remember { mutableIntStateOf(0) }

    val cardContainer = tokens.surface.copy(alpha = 0.94f)
    val cardBorder = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.25f))
    val notes = remember(repoVersion) { dailyRepo.searchNotes("") }
    val tasks = remember(repoVersion) { dailyRepo.listTasks(includeCompleted = true) }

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
                text = "PHASE 2 • DAILY WORKSPACE",
                style = MaterialTheme.typography.titleMedium,
                color = tokens.primary
            )

            OutlinedTextField(
                value = noteTitle,
                onValueChange = { noteTitle = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Note title") },
                singleLine = true
            )
            OutlinedTextField(
                value = noteBody,
                onValueChange = { noteBody = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Note body") },
                singleLine = true
            )
            Button(
                onClick = {
                    if (noteTitle.isNotBlank()) {
                        dailyRepo.upsertNote(
                            id = "note_${notes.size + 1}",
                            rawTitle = noteTitle,
                            rawBody = noteBody,
                            tags = listOf("daily")
                        )
                        noteTitle = ""
                        noteBody = ""
                        repoVersion++
                    }
                }
            ) {
                Text("Save Note (${notes.size})")
            }

            OutlinedTextField(
                value = taskTitle,
                onValueChange = { taskTitle = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Task title") },
                singleLine = true
            )
            Button(
                onClick = {
                    if (taskTitle.isNotBlank()) {
                        dailyRepo.addTask(
                            id = "task_${tasks.size + 1}",
                            rawTitle = taskTitle,
                            priority = 2
                        )
                        taskTitle = ""
                        repoVersion++
                    }
                }
            ) {
                Text("Add Task (${tasks.size})")
            }

            tasks.forEach { t ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${if (t.completed) "[x]" else "[ ]"} ${t.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.text,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            dailyRepo.toggleTask(t.id)
                            repoVersion++
                        }
                    ) {
                        Text("Toggle")
                    }
                }
            }

            OutlinedTextField(
                value = calcExpr,
                onValueChange = { calcExpr = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Safe calculator expression") },
                singleLine = true
            )
            Button(
                onClick = {
                    val value = SafeCalculator.evaluateBasic(calcExpr)
                    calcResult = if (value != null) "Result: $value" else "Invalid expression"
                }
            ) {
                Text("Evaluate")
            }
            Text(
                text = calcResult,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.accent
            )

            Text(
                text = "Focus Timer: ${timerState.phase.name} • ${timerState.remainingSeconds}s • Blocks: ${timerState.completedFocusBlocks}",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.text
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { timerState = timer.startFocus() }) {
                    Text("Start Focus")
                }
                Button(onClick = { timerState = timer.tick(60) }) {
                    Text("+60s")
                }
                Button(onClick = { timerState = timer.reset() }) {
                    Text("Reset")
                }
            }
        }
    }
}
