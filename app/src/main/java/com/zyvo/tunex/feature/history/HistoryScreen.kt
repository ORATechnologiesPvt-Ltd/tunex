package com.zyvo.tunex.feature.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.zyvo.tunex.core.TuneXRuntime
import com.zyvo.tunex.database.TaskRecord
import com.zyvo.tunex.ui.theme.TextDim
import com.zyvo.tunex.ui.theme.TextPrimary
import com.zyvo.tunex.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun HistoryScreen(
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    var tasks by remember { mutableStateOf<List<TaskRecord>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var refresh by remember { mutableStateOf(0) }

    LaunchedEffect(refresh) {
        loading = true
        tasks = withContext(Dispatchers.IO) { TuneXRuntime.db.recentTasks() }
        loading = false
    }

    Column(modifier = modifier.fillMaxSize().padding(20.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("HISTORY", style = MaterialTheme.typography.labelSmall, color = TextDim)
            TextButton(onClick = { onClear(); refresh++ }) { Text("Clear", color = Color.White) }
        }
        when {
            loading -> Text("Loading…", color = TextSecondary, modifier = Modifier.padding(top = 24.dp))
            tasks.isEmpty() -> Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center
            ) {
                Text("Nothing here yet", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text("Tasks you give TUNEX will appear here.", color = TextSecondary)
            }
            else -> LazyColumn(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(tasks) { task ->
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(task.instruction.take(120), color = TextPrimary, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${task.status}  ·  ${task.steps} steps  ·  ${task.summary.take(90)}",
                            color = TextSecondary, style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}
