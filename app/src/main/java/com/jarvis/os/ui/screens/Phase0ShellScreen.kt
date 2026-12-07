package com.jarvis.os.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jarvis.os.engine.actions.ActionEngine
import com.jarvis.os.engine.actions.ActionExecutionResult
import com.jarvis.os.engine.atoms.AtomJsonParser
import com.jarvis.os.engine.atoms.AtomParseResult
import com.jarvis.os.engine.atoms.AtomTreeEvaluator
import com.jarvis.os.engine.state.OsAction
import com.jarvis.os.engine.state.OsUiState
import com.jarvis.os.engine.state.StateStore
import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.services.diagnostics.DiagnosticsSnapshotEngine
import com.jarvis.os.services.env.DeviceGuardSnapshot
import com.jarvis.os.services.env.EnvironmentType
import com.jarvis.os.services.health.SubsystemHealth
import com.jarvis.os.services.health.SubsystemState
import com.jarvis.os.services.health.SystemHealthReport
import com.jarvis.os.services.security.AuditChain
import com.jarvis.os.services.storage.PersistentStorageEngine
import com.jarvis.os.ui.theme.JarvisTokenConfig
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Phase0ShellScreen(
    tokens: JarvisTokenConfig,
    rawAtomsJson: String,
    currentEnv: EnvironmentType = EnvironmentType.NON_ROOT,
    storageEngine: PersistentStorageEngine? = null,
    initialStatus: String = "Ready"
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val stateStore = remember(currentEnv) {
        StateStore(
            OsUiState(
                environment = currentEnv,
                accessLevel = 20,
                statusMessage = initialStatus
            )
        )
    }
    val auditChain = remember { AuditChain() }
    val guardSnapshot = remember(currentEnv) { DeviceGuardSnapshot(environment = currentEnv) }
    val dailyRepo = remember(storageEngine) {
        NotesAndTasksRepository().also { repo ->
            storageEngine?.restoreDailyState(repo)
        }
    }

    var uiState by remember { mutableStateOf(stateStore.state()) }
    var accessSlider by remember { mutableFloatStateOf(uiState.accessLevel.toFloat()) }
    var auditRevision by remember { mutableIntStateOf(0) }

    val cardContainer = tokens.surface.copy(alpha = 0.94f)
    val cardBorder = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.25f))

    val parsed = remember(rawAtomsJson) { AtomJsonParser.parseScreenAtoms(rawAtomsJson) }
    val evaluatedAtoms = remember(parsed, uiState.accessLevel) {
        when (parsed) {
            is AtomParseResult.Success -> AtomTreeEvaluator.evaluateAtoms(
                atoms = parsed.atoms,
                capabilities = emptySet(),
                accessLevel = uiState.accessLevel,
                flags = emptyMap()
            )
            is AtomParseResult.Error -> emptyList()
        }
    }

    val healthReport = remember(uiState, evaluatedAtoms.size, auditRevision) {
        SystemHealthReport(
            environment = uiState.environment,
            offlineMode = uiState.offlineMode,
            vaultLocked = uiState.vaultLocked,
            subsystems = listOf(
                SubsystemHealth("atoms", SubsystemState.READY, "Evaluated ${evaluatedAtoms.size} atoms"),
                SubsystemHealth("ai_core", SubsystemState.READY, "Offline model guard ready"),
                SubsystemHealth(
                    "security",
                    SubsystemState.READY,
                    "Audit chain valid=${auditChain.verifyChain()} (${auditChain.snapshot().size} entries)"
                ),
                SubsystemHealth("vault", SubsystemState.LOCKED, "PIN/Vault lock active")
            )
        )
    }

    val diagnostics = remember(healthReport, guardSnapshot, uiState.statusMessage, auditRevision) {
        DiagnosticsSnapshotEngine.capture(healthReport, guardSnapshot, auditChain, dailyRepo)
    }

    fun dispatchRawAction(rawAction: String, reqId: String) {
        val typed = ActionEngine.parseActionString(rawAction, requestId = reqId)
        if (typed == null) {
            auditChain.append("ACTION_BLOCKED", "req=$reqId action=$rawAction")
            auditRevision++
            uiState = stateStore.dispatch(OsAction.SetStatus("Blocked unregistered action: $rawAction"))
            return
        }
        val result = ActionEngine.authorizeAndExecute(
            action = typed,
            availableCapabilities = emptySet(),
            accessLevel = uiState.accessLevel
        )
        when (result) {
            is ActionExecutionResult.Allowed -> {
                if (rawAction.startsWith("navigate:")) {
                    val target = rawAction.removePrefix("navigate:").trim().ifEmpty { "home" }
                    stateStore.dispatch(OsAction.Navigate(target))
                }
                auditChain.append("ACTION_ALLOWED", "req=$reqId action=${typed.actionId}")
                auditRevision++
                uiState = stateStore.dispatch(OsAction.SetStatus(result.message))
            }
            is ActionExecutionResult.Denied -> {
                auditChain.append("ACTION_DENIED", "req=$reqId action=${typed.actionId} reason=${result.reasonCode}")
                auditRevision++
                uiState = stateStore.dispatch(
                    OsAction.SetStatus("Denied [${result.reasonCode}]: ${result.message}")
                )
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = tokens.surface
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "JARVIS DRAWER",
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.primary
                    )
                    Text(
                        text = "Theme: ${tokens.id} • Env: ${healthReport.environment.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.text
                    )
                    HorizontalDivider()
                    Button(
                        onClick = {
                            dispatchRawAction("navigate:home", "drawer_home")
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Home (All Modules)")
                    }
                    Button(
                        onClick = {
                            dispatchRawAction("navigate:ai", "drawer_ai")
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("AI Core Console")
                    }
                    Button(
                        onClick = {
                            dispatchRawAction("navigate:daily", "drawer_daily")
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Daily Workspace")
                    }
                    Button(
                        onClick = {
                            dispatchRawAction("navigate:modules", "drawer_modules")
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Study, Voice & Bridge")
                    }
                    Button(
                        onClick = {
                            dispatchRawAction("navigate:health", "drawer_health")
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("System Health")
                    }
                    HorizontalDivider()
                    Button(
                        onClick = {
                            val saved = storageEngine?.saveDailyState(dailyRepo) ?: false
                            uiState = stateStore.dispatch(
                                OsAction.SetStatus(if (saved) "Daily state saved to disk" else "No disk storage attached")
                            )
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Daily State Now")
                    }
                }
            }
        }
    ) {
        Scaffold(
            containerColor = tokens.surface,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "JARVIS OS",
                            color = tokens.text
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(
                                imageVector = Icons.Filled.Menu,
                                contentDescription = "Open navigation drawer",
                                tint = tokens.primary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = tokens.surface
                    )
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = cardContainer),
                        border = cardBorder
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Route: ${uiState.activeRoute} • Env: ${healthReport.environment.name}",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.primary
                            )
                            Text(
                                text = diagnostics.redactedSummaryLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.text
                            )
                            Text(
                                text = "Status: ${uiState.statusMessage}",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.accent
                            )
                        }
                    }
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = cardContainer),
                        border = cardBorder
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Access Level: ${uiState.accessLevel}%",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.text
                            )
                            Slider(
                                value = accessSlider,
                                onValueChange = { nextVal ->
                                    accessSlider = nextVal
                                    uiState = stateStore.dispatch(OsAction.SetAccessLevel(nextVal.toInt()))
                                },
                                valueRange = 0f..100f
                            )
                        }
                    }
                }

                when (uiState.activeRoute) {
                    "ai" -> {
                        item {
                            Phase1AiConsoleSection(
                                tokens = tokens,
                                guard = guardSnapshot,
                                onNavigateRoute = { target ->
                                    dispatchRawAction("navigate:$target", "ai_approved_nav")
                                }
                            )
                        }
                    }
                    "daily" -> {
                        item {
                            Phase2DailyWorkspaceSection(
                                tokens = tokens,
                                dailyRepo = dailyRepo
                            )
                        }
                    }
                    "modules" -> {
                        item {
                            Phase3To6ModulesSection(
                                tokens = tokens,
                                accessLevel = uiState.accessLevel,
                                onNavigateRoute = { target ->
                                    dispatchRawAction("navigate:$target", "module_nav")
                                }
                            )
                        }
                    }
                    "health" -> {
                        items(healthReport.subsystems, key = { it.name }) { sub ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = cardContainer),
                                border = cardBorder
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = sub.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = tokens.primary
                                        )
                                        Text(
                                            text = sub.summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.text
                                        )
                                    }
                                    Text(
                                        text = sub.state.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = tokens.accent
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        item {
                            Phase1AiConsoleSection(
                                tokens = tokens,
                                guard = guardSnapshot,
                                onNavigateRoute = { target ->
                                    dispatchRawAction("navigate:$target", "ai_approved_nav")
                                }
                            )
                        }
                        item {
                            Phase2DailyWorkspaceSection(
                                tokens = tokens,
                                dailyRepo = dailyRepo
                            )
                        }
                        item {
                            Phase3To6ModulesSection(
                                tokens = tokens,
                                accessLevel = uiState.accessLevel,
                                onNavigateRoute = { target ->
                                    dispatchRawAction("navigate:$target", "module_nav")
                                }
                            )
                        }
                        items(evaluatedAtoms.filter { it.visible }, key = { it.node.id }) { item ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = cardContainer),
                                border = cardBorder
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = item.node.id,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = tokens.primary
                                    )
                                    Text(
                                        text = "Type: ${item.node.type} • Enabled: ${item.enabled}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.text
                                    )
                                    item.lockReason?.let { reason ->
                                        Text(
                                            text = reason,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.danger
                                        )
                                    }
                                    item.node.action?.let { act ->
                                        Button(
                                            onClick = { dispatchRawAction(act, "atom_${item.node.id}") },
                                            enabled = item.enabled
                                        ) {
                                            Text(item.node.props["label"] ?: act)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
