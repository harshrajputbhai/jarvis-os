package com.jarvis.os

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.remember
import com.jarvis.os.services.config.LocalAppConfig
import com.jarvis.os.services.env.EnvironmentType
import com.jarvis.os.ui.screens.Phase0ShellScreen
import com.jarvis.os.ui.theme.JarvisTheme
import com.jarvis.os.ui.theme.loadTokensFromAssets

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val config = LocalAppConfig().normalized()
        val rawAtoms = assets.open("atoms/home_atoms.json").bufferedReader().use { it.readText() }

        setContent {
            val tokens = remember(config.activeThemeAsset) {
                loadTokensFromAssets(this, config.activeThemeAsset)
            }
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
