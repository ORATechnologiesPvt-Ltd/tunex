package com.zyvo.tunex.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ViewKanban
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.zyvo.tunex.core.AgentSnapshot
import com.zyvo.tunex.core.AgentState
import com.zyvo.tunex.ui.components.TuneXOrb
import com.zyvo.tunex.ui.theme.Accent
import com.zyvo.tunex.ui.theme.Danger
import com.zyvo.tunex.ui.theme.Line
import com.zyvo.tunex.ui.theme.TextDim
import com.zyvo.tunex.ui.theme.TextPrimary
import com.zyvo.tunex.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    snapshot: AgentSnapshot,
    voiceListening: Boolean,
    onSend: (String) -> Unit,
    onVoice: () -> Unit,
    onStop: () -> Unit,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var input by remember { mutableStateOf("") }
    val running = snapshot.state !in setOf(
        AgentState.STANDBY, AgentState.COMPLETED, AgentState.ERROR
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("TUNEX", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Text("computer-use agent", style = MaterialTheme.typography.labelSmall, color = TextDim)
            }
            IconButton(onClick = { onNavigate("task") }) {
                Icon(Icons.Filled.ViewKanban, contentDescription = "Task activity", tint = TextSecondary)
            }
            IconButton(onClick = { onNavigate("history") }) {
                Icon(Icons.Filled.History, contentDescription = "History", tint = TextSecondary)
            }
            IconButton(onClick = { onNavigate("settings") }) {
                Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = TextSecondary)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(260.dp)
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                TuneXOrb(snapshot.state, modifier = Modifier.fillMaxSize())
            }
            Spacer(Modifier.height(30.dp))
            Text(
                text = when {
                    voiceListening -> "LISTENING"
                    else -> snapshot.state.name.replace('_', ' ')
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (snapshot.state == AgentState.ERROR) Danger else Accent
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = snapshot.statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 2,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            if (snapshot.currentTask != null) {
                Spacer(Modifier.height(20.dp))
                Text(
                    text = "${snapshot.stepCount}/${snapshot.maxSteps} steps  ·  ${snapshot.currentTask}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextDim,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.fillMaxWidth().height(58.dp),
                placeholder = { Text("Tell TUNEX what to do…", color = TextDim) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    if (input.isNotBlank()) { onSend(input.trim()); input = "" }
                }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedIndicatorColor = Line,
                    unfocusedIndicatorColor = Line,
                    cursorColor = Accent
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onVoice,
                    modifier = Modifier.size(52.dp)
                ) {
                    Icon(
                        Icons.Filled.Mic,
                        contentDescription = "Voice input",
                        tint = if (voiceListening) Danger else TextSecondary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                if (running) {
                    IconButton(onClick = onStop, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Filled.Stop, contentDescription = "Stop", tint = Danger, modifier = Modifier.size(24.dp))
                    }
                }
                Spacer(Modifier.weight(1f))
                androidx.compose.material3.FloatingActionButton(
                    onClick = {
                        if (input.isNotBlank()) { onSend(input.trim()); input = "" }
                    },
                    containerColor = Accent,
                    contentColor = Color.Black
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                }
            }
        }
    }
}
