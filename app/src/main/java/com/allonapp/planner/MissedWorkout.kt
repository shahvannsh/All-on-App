package com.allonapp.planner

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Offers to move or skip the most recent planned workout that was missed in the last 7 days. */
@Composable
fun MissedWorkoutBanner(vm: TodoViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val todos by vm.todos.collectAsState()
    val startToday = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val missed = todos
        .filter { it.title.startsWith(PlanApplier.WORKOUT_PREFIX) && !it.done }
        .filter { val at = it.reminderAt ?: return@filter false; at < startToday && at >= startToday - 7L * 86_400_000L }
        .minByOrNull { it.reminderAt ?: Long.MAX_VALUE } ?: return

    val name = missed.title.removePrefix(PlanApplier.WORKOUT_PREFIX).substringBefore(" (")
    val whenLabel = SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(Date(missed.reminderAt ?: 0L))

    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(L.t("Missed workout"), fontWeight = FontWeight.SemiBold)
            Text("$name on $whenLabel. Move it to your next free day?", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    scope.launch {
                        val label = PlanApplier.moveMissed(context, missed)
                        Toast.makeText(context, if (label != null) "Moved to $label" else "No free day in the next week", Toast.LENGTH_SHORT).show()
                    }
                }) { Text(L.t("Move it")) }
                OutlinedButton(onClick = { scope.launch { PlanApplier.skipMissed(context, missed) } }) { Text(L.t("Skip it")) }
            }
        }
    }
}
