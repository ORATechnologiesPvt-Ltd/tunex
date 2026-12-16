package com.zyvo.tunex.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.zyvo.tunex.core.AiSettings
import com.zyvo.tunex.core.TuneXRuntime
import com.zyvo.tunex.feature.history.HistoryScreen
import com.zyvo.tunex.feature.home.HomeScreen
import com.zyvo.tunex.feature.settings.SettingsScreen
import com.zyvo.tunex.feature.task.TaskScreen

@Composable
fun TuneXNavGraph(
    voiceListening: Boolean,
    onSend: (String) -> Unit,
    onVoice: () -> Unit,
    onStop: () -> Unit,
    onApprove: (Boolean) -> Unit,
    onRequestCapture: () -> Unit,
    onSaveSettings: (AiSettings, String?) -> Unit,
    onClearHistory: () -> Unit,
    navController: NavHostController = rememberNavController()
) {
    val snap by TuneXRuntime.snapshot.collectAsState()
    val conf by TuneXRuntime.settings.collectAsState()

    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            HomeScreen(
                snapshot = snap,
                voiceListening = voiceListening,
                onSend = onSend,
                onVoice = onVoice,
                onStop = onStop,
                onNavigate = { navController.navigate(it) }
            )
        }
        composable("task") {
            TaskScreen(snapshot = snap, onApprove = onApprove, onCancel = onStop)
        }
        composable("settings") {
            SettingsScreen(
                settings = conf,
                onSave = onSaveSettings,
                onRequestCapture = onRequestCapture,
                onClearHistory = onClearHistory
            )
        }
        composable("history") {
            HistoryScreen(onClear = onClearHistory)
        }
    }
}
