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
import com.jarvis.os.modules.daily.FocusTimerController
import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.modules.daily.SafeCalculator
import com.jarvis.os.ui.theme.JarvisTokenConfig

@Composable
fun Phase2DailyWorkspaceSection(
    tokens: JarvisTokenConfig,
    dailyRepo: NotesAndTasksRepository = remember { NotesAndTasksRepository() }
) {
    val focusTimer = remember { FocusTimerController() }
    var focusState by remember { mutableStateOf(focusTimer.currentState()) }

    var noteTitle by remember { mutableStateOf("") }
    var noteBody by remember { mutableStateOf("") }
    var taskInput by remember { mutableStateOf("") }
    var calcInput by remember { mutableStateOf("(25 * 4) + 18") }
    var calcOutput by remember { mutableStateOf("Result: 118.0") }
    var refreshTick by remember { mutableIntStateOf(0) }

    val cardContainer = tokens.surface.copy(alpha = 0.94f)
    val cardBorder = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.25f))

    val notesList = remember(refreshTick) { dailyRepo.searchNotes("") }
    val tasksList = remember(refreshTick) { dailyRepo.listTasks(includeCompleted = true) }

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
                    text = "PHASE 2 • FOCUS TIMER & SAFE CALCULATOR",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.primary
                )
                Text(
                    text = "Focus Phase: ${focusState.phase.name} • Remaining: ${focusState.remainingSeconds}s • Completed: ${focusState.completedFocusBlocks}",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.text
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { focusState = focusTimer.startFocus() }) {
                        Text("Start 25m")
                    }
                    Button(onClick = { focusState = focusTimer.tick(60) }) {
                        Text("-1m Tick")
                    }
                    Button(onClick = { focusState = focusTimer.reset() }) {
                        Text("Reset")
                    }
                }

                HorizontalDivider()

                OutlinedTextField(
                    value = calcInput,
                    onValueChange = { calcInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Safe Math Expression") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val res = SafeCalculator.evaluateBasic(calcInput)
                            calcOutput = if (res != null) "Result: $res" else "Invalid or unsafe expression"
                        }
                    ) {
                        Text("Evaluate")
                    }
                }
                Text(
                    text = calcOutput,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.accent
                )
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
                    text = "PHASE 2 • NOTES & TASKS (${notesList.size} notes,${tasksList.size} tasks)",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.primary
                )
                OutlinedTextField(
                    value = noteTitle,
                    onValueChange = { noteTitle = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Quick Note Title") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = noteBody,
                    onValueChange = { noteBody = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Note Content (auto-redacted)") },
                    singleLine = true
                )
                Button(
                    onClick = {
                        if (noteTitle.isNotBlank()) {
                            dailyRepo.upsertNote(
                                id = "note_${System.currentTimeMillis()}",
                                rawTitle = noteTitle,
                                rawBody = noteBody
                            )
                            noteTitle = ""
                            noteBody = ""
                            refreshTick++
                        }
                    }
                ) {
                    Text("Save Note")
                }

                notesList.takeLast(3).forEach { note ->
                    Text(
                        text = "• ${note.title}:${note.body}",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.text
                    )
                }

                HorizontalDivider()

                OutlinedTextField(
                    value = taskInput,
                    onValueChange = { taskInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("New Task") },
                    singleLine = true
                )
                Button(
                    onClick = {
                        if (taskInput.isNotBlank()) {
                            dailyRepo.addTask(
                                id = "task_${System.currentTimeMillis()}",
                                rawTitle = taskInput,
                                priority = 1
                            )
                            taskInput = ""
                            refreshTick++
                        }
                    }
                ) {
                    Text("Add Task")
                }

                tasksList.take(4).forEach { task ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (task.completed) "[Done] ${task.title}" else "[Open] ${task.title}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (task.completed) tokens.accent else tokens.text,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                dailyRepo.toggleTask(task.id)
                                refreshTick++
                            }
                        ) {
                            Text("Toggle")
                        }
                    }
                }
            }
        }
    }
}
