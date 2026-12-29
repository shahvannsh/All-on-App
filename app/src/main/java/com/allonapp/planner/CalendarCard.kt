package com.allonapp.planner

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TodayCalendarCard() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("autopilot_prefs", android.content.Context.MODE_PRIVATE) }
    var granted by remember { mutableStateOf(CalendarEvents.granted(context)) }
    var dismissed by remember { mutableStateOf(prefs.getBoolean("study_cal_dismiss", false)) }
    var events by remember { mutableStateOf<List<CalEvent>>(emptyList()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> granted = ok }

    LaunchedEffect(granted) {
        events = if (granted) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { CalendarEvents.today(context) } else emptyList()
    }

    if (!granted) {
        if (dismissed) return
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(L.t("Show today's calendar events"), style = MaterialTheme.typography.titleMedium)
                Text(L.t("Reads events on this device only. Nothing is uploaded."), style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { launcher.launch(Manifest.permission.READ_CALENDAR) }) { Text(L.t("Allow")) }
                    TextButton(onClick = { dismissed = true; prefs.edit().putBoolean("study_cal_dismiss", true).apply() }) { Text(L.t("Not now")) }
                }
            }
        }
        return
    }
    if (events.isEmpty()) return
    val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(L.t("Calendar today"), style = MaterialTheme.typography.titleMedium)
            events.take(5).forEach { e ->
                val time = if (e.allDay) "All day" else fmt.format(Date(e.begin))
                Text("$time  ${e.title}", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            if (events.size > 5) Text("+${events.size - 5} more", style = MaterialTheme.typography.bodySmall)
        }
    }
}
