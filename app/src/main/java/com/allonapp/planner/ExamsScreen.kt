package com.allonapp.planner

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

@Composable
fun ExamsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic()
    var exams by remember { mutableStateOf(Exams.all(context)) }
    var examMode by remember { mutableStateOf(ExamMode.enabled(context)) }
    var subject by remember { mutableStateOf("") }
    var pickedDay by remember { mutableStateOf<Long?>(null) }
    fun refresh() { exams = Exams.all(context) }
    val fmt = remember { SimpleDateFormat("EEE d MMM yyyy", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(L.t("Exam-week mode"), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            "Shorter workouts (3 exercises), a bedtime reminder, and one Revise to-do a day for your nearest exam.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Switch(checked = examMode, onCheckedChange = { on -> examMode = on; scope.launch { ExamMode.set(context, on) } })
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Add an exam", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(subject, { subject = it.take(40) }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = {
                            val d = LocalDate.now().plusDays(7)
                            DatePickerDialog(context, { _, y, m, day -> pickedDay = LocalDate.of(y, m + 1, day).toEpochDay() }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                        }) { Text(pickedDay?.let { fmt.format(Date(it * 86_400_000L)) } ?: "Pick date") }
                        Button(enabled = subject.isNotBlank() && pickedDay != null, onClick = {
                            Exams.add(context, subject, pickedDay!!); subject = ""; pickedDay = null; refresh()
                            scope.launch { ExamMode.syncRevision(context) }
                        }) { Text("Add") }
                    }
                }
            }
        }
        if (exams.isEmpty()) {
            item { EmptyState("\uD83D\uDCDD", "No exams yet", "Add one above, then paste your syllabus topics and tick them off as you revise.") }
        }
        items(exams, key = { it.id }) { exam ->
            var newTopics by remember(exam.id) { mutableStateOf("") }
            val days = exam.daysLeft()
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(exam.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(fmt.format(Date(exam.epochDay * 86_400_000L)), style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            when { days < 0 -> "Done"; days == 0L -> "Today"; days == 1L -> "Tomorrow"; else -> "In $days days" },
                            style = MaterialTheme.typography.titleMedium,
                            color = if (days in 0..7) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                    if (exam.topics.isNotEmpty()) {
                        TileBar(exam.fraction, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        Text(
                            "${exam.doneCount} of ${exam.topics.size} topics done" + if (days >= 0 && exam.topicsPerDay() > 0) " \u00b7 aim for ${exam.topicsPerDay()} a day" else "",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    exam.topics.forEachIndexed { i, topic ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            AnimatedCheck(checked = topic.done, onCheckedChange = { on ->
                                haptic()
                                val updated = exam.copy(topics = exam.topics.mapIndexed { k, t -> if (k == i) t.copy(done = on) else t })
                                Exams.update(context, updated); refresh()
                                if (on && updated.topics.all { it.done }) Confetti.fire()
                                scope.launch { ExamMode.syncRevision(context) }
                            }, size = 24.dp)
                            Text(topic.name, modifier = Modifier.weight(1f).padding(start = 4.dp), style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = { Exams.update(context, exam.copy(topics = exam.topics.filterIndexed { k, _ -> k != i })); refresh() }) { Text("Remove") }
                        }
                    }
                    OutlinedTextField(
                        newTopics, { newTopics = it }, label = { Text("Add topics (comma or new line)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = newTopics.isNotBlank(), onClick = { Exams.addTopics(context, exam, newTopics); newTopics = ""; refresh() }) { Text("Add topics") }
                        OutlinedButton(onClick = { Exams.delete(context, exam.id); refresh() }) { Text("Delete exam") }
                    }
                }
            }
        }
    }
}
