package com.zyvo.tunex.feature.task

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.zyvo.tunex.core.AgentEvent
import com.zyvo.tunex.core.AgentSnapshot
import com.zyvo.tunex.core.AgentState
import com.zyvo.tunex.ui.theme.Danger
import com.zyvo.tunex.ui.theme.Line
import com.zyvo.tunex.ui.theme.SurfaceRaised
import com.zyvo.tunex.ui.theme.TextDim
import com.zyvo.tunex.ui.theme.TextPrimary
import com.zyvo.tunex.ui.theme.TextSecondary

@Composable
fun TaskScreen(
    snapshot: AgentSnapshot,
    onApprove: (Boolean) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize().padding(20.dp)) {
        Text("TASK ACTIVITY", style = MaterialTheme.typography.labelSmall, color = TextDim)
        Text(
            snapshot.currentTask ?: "No active task",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            modifier = Modifier.padding(top = 8.dp)
        )
        Text(
            "${snapshot.state.name.replace('_', ' ')}  ·  ${snapshot.stepCount}/${snapshot.maxSteps} steps",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            modifier = Modifier.padding(top = 4.dp)
        )

        snapshot.currentStep?.let {
            Text(
                "CURRENT: $it",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
                    .padding(12.dp)
            )
        }

        snapshot.lastVerification?.let {
            Text(
                "VERIFY: $it",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.padding(top = 12.dp)
            )
        }

        snapshot.approval?.let { approval ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("APPROVAL REQUIRED", style = MaterialTheme.typography.labelSmall, color = Danger)
                Text(approval.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(approval.detail, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { onApprove(true) }, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)) {
                        Text("Approve")
                    }
                    OutlinedButton(onClick = { onApprove(false) }) { Text("Reject") }
                }
            }
        }

        if (snapshot.state !in setOf(AgentState.STANDBY, AgentState.COMPLETED, AgentState.ERROR)) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Danger)
            ) { Text("Cancel task") }
        }

        Text(
            "RECENT ACTIONS",
            style = MaterialTheme.typography.labelSmall,
            color = TextDim,
            modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(snapshot.events.reversed()) { event ->
                EventRow(event)
            }
        }
    }
}

@Composable
private fun EventRow(event: AgentEvent) {
    val color = when (event.kind) {
        AgentEvent.Kind.ERROR -> Danger
        AgentEvent.Kind.SUCCESS -> Color.White
        AgentEvent.Kind.APPROVAL -> Color(0xFFDDDDDD)
        else -> TextSecondary
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp)
    ) {
        Text(event.state.name, style = MaterialTheme.typography.labelSmall, color = TextDim)
        Text(event.message, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}
