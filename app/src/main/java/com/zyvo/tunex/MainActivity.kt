package com.zyvo.tunex

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.zyvo.tunex.core.AgentState
import com.zyvo.tunex.core.TuneXRuntime
import com.zyvo.tunex.server.TuneXForegroundService
import com.zyvo.tunex.ui.navigation.TuneXNavGraph
import com.zyvo.tunex.ui.theme.TuneXTheme
import com.zyvo.tunex.voice.VoiceController

class MainActivity : ComponentActivity() {
    private lateinit var voice: VoiceController
    private lateinit var captureLauncher: androidx.activity.result.ActivityResultLauncher<Intent>
    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { /* no-op */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TuneXRuntime.init(applicationContext)
        voice = VoiceController(this)

        captureLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                TuneXRuntime.capture.setResult(result.resultCode, result.data!!)
                TuneXRuntime.setCaptureConsent(true)
                TuneXRuntime.emit(AgentState.STANDBY, "Screen capture ready")
            }
        }

        runCatching { TuneXForegroundService.start(this) }
        requestCorePermissions()

        setContent {
            TuneXTheme {
                val listening by voice.listening.collectAsState()
                var lastSpoken by remember { mutableStateOf("") }

                LaunchedEffect(Unit) {
                    voice.transcript.collect { text -> TuneXRuntime.engine.start(text) }
                }
                LaunchedEffect(Unit) {
                    voice.errors.collect { msg ->
                        TuneXRuntime.emit(AgentState.ERROR, msg)
                    }
                }
                LaunchedEffect(Unit) {
                    TuneXRuntime.snapshot.collect { snap ->
                        if (snap.state == AgentState.COMPLETED &&
                            snap.currentTask != null &&
                            snap.currentTask != lastSpoken &&
                            TuneXRuntime.settings.value.speakResults
                        ) {
                            lastSpoken = snap.currentTask.orEmpty()
                            voice.speak(snap.statusText)
                        }
                    }
                }

                TuneXNavGraph(
                    voiceListening = listening,
                    onSend = { text ->
                        voice.stopListening()
                        TuneXRuntime.engine.start(text)
                    },
                    onVoice = {
                        if (voice.canListen()) voice.startListening()
                        else permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                    },
                    onStop = {
                        voice.stopListening()
                        voice.stopSpeaking()
                        TuneXRuntime.engine.cancel()
                    },
                    onApprove = { approved -> TuneXRuntime.approvals.answer(approved) },
                    onRequestCapture = {
                        captureLauncher.launch(TuneXRuntime.capture.permissionIntent())
                    },
                    onSaveSettings = { settings, key ->
                        TuneXRuntime.saveSettings(
                            providerId = settings.providerId,
                            baseUrl = settings.baseUrl,
                            model = settings.model,
                            useVision = settings.useVision,
                            apiKey = key,
                            voiceEnabled = settings.voiceEnabled,
                            speakResults = settings.speakResults
                        )
                    },
                    onClearHistory = { TuneXRuntime.clearHistory() }
                )
            }
        }
    }

    override fun onDestroy() {
        voice.destroy()
        super.onDestroy()
    }

    private fun requestCorePermissions() {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) needed.add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) needed.add(Manifest.permission.POST_NOTIFICATIONS)
        if (needed.isNotEmpty()) permissionLauncher.launch(needed.toTypedArray())
    }
}
