package com.allonapp.planner

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun SleepScreen() {
    val context = LocalContext.current
    var on by remember { mutableStateOf(Sleep.enabled(context)) }
    var bed by remember { mutableIntStateOf(Sleep.bedMin(context)) }
    var wake by remember { mutableIntStateOf(Sleep.wakeMin(context)) }
    var wind by remember { mutableIntStateOf(Sleep.windMin(context)) }
    var slept by remember { mutableStateOf<Long?>(null) }
    val goal = ((wake - bed) % 1440 + 1440) % 1440

    LaunchedEffect(Unit) {
        if (HealthSteps.SLEEP in HealthSteps.grantedSet(context)) slept = HealthSteps.sleepMinutes(context)
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(L.t("Sleep"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(L.t("Bedtime reminder"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Switch(checked = on, onCheckedChange = { on = it; Sleep.save(context, on, bed, wake, wind) })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        TimePickerDialog(context, { _, h, m -> bed = h * 60 + m; Sleep.save(context, on, bed, wake, wind) }, bed / 60, bed % 60, true).show()
                    }) { Text("Bed " + fmtMin(bed)) }
                    OutlinedButton(onClick = {
                        TimePickerDialog(context, { _, h, m -> wake = h * 60 + m; Sleep.save(context, on, bed, wake, wind) }, wake / 60, wake % 60, true).show()
                    }) { Text("Wake " + fmtMin(wake)) }
                }
                Text(L.t("Wind-down reminder before bed:"), style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60).forEach { w ->
                        val pick = { wind = w; Sleep.save(context, on, bed, wake, wind) }
                        if (wind == w) Button(onClick = pick) { Text("$w min") } else OutlinedButton(onClick = pick) { Text("$w min") }
                    }
                }
                Text("Sleep goal: %dh %02dm".format(goal / 60, goal % 60), style = MaterialTheme.typography.bodyMedium)
            }
        }
        val s = slept
        if (s != null) {
            val diff = s - goal
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Last night: %dh %02dm".format(s / 60, s % 60), style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (diff >= 0) "Goal met" else "Sleep debt: %dh %02dm".format(-diff / 60, -diff % 60),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            Text(L.t("Connect Health Connect sleep in Settings to see last night and sleep debt."), style = MaterialTheme.typography.bodySmall)
        }
    }
}
