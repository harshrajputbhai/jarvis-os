package com.jarvis.os

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.jarvis.os.services.config.LocalAppConfig
import com.jarvis.os.services.env.EnvironmentType
import com.jarvis.os.services.runtime.GuardOutcome
import com.jarvis.os.services.runtime.RuntimeGuard
import com.jarvis.os.ui.screens.Phase0ShellScreen
import com.jarvis.os.ui.theme.JarvisTheme
import com.jarvis.os.ui.theme.loadTokensFromAssets

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appConfig = LocalAppConfig().normalized()
        val tokens = when (val outcome = RuntimeGuard.runSafely("theme_tokens") {
            loadTokensFromAssets(this, appConfig.activeThemeAsset)
        }) {
            is GuardOutcome.Success -> outcome.value
            is GuardOutcome.ContainedFailure -> loadTokensFromAssets(this, "tokens/dark.json")
        }

        val rawAtoms = when (val outcome = RuntimeGuard.runSafely("home_atoms") {
            assets.open("atoms/home_atoms.json").bufferedReader().use { it.readText() }
        }) {
            is GuardOutcome.Success -> outcome.value
            is GuardOutcome.ContainedFailure -> """{"schema_version":1,"screen":"home","atoms":[]}"""
        }

        setContent {
            JarvisTheme(tokens = tokens) {
                Phase0ShellScreen(
                    tokens = tokens,
                    rawAtomsJson = rawAtoms,
                    currentEnv = EnvironmentType.NON_ROOT
                )
            }
        }
    }
}
