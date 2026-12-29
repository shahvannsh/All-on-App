package com.allonapp.planner

import android.app.TimePickerDialog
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import java.util.Calendar

private val ORDER = listOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY)
private fun idx(dow: Int) = (dow + 5) % 7

@Composable
fun TimetableScreen() {
    val context = LocalContext.current
    val haptic = rememberHaptic()
    val todayDow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
    var selected by remember { mutableIntStateOf(todayDow) }
    var classes by remember { mutableStateOf(Timetable.classes(context)) }
    var records by remember { mutableStateOf(Timetable.attendance(context)) }
    var target by remember { mutableIntStateOf(Timetable.target(context)) }
    var showAdd by remember { mutableStateOf(false) }
    var subject by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("") }
    var startMin by remember { mutableIntStateOf(9 * 60) }
    var endMin by remember { mutableIntStateOf(10 * 60) }
    var days by remember { mutableStateOf(setOf(todayDow)) }
    fun refresh() { classes = Timetable.classes(context); records = Timetable.attendance(context) }

    val selectedDate = todayEpochDay() + (idx(selected) - idx(todayDow))
    val dayClasses = classes.filter { it.dow == selected }.sortedBy { it.startMin }
    val summaries = Timetable.summary(context)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Timetable", style = MaterialTheme.typography.headlineSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ORDER.forEach { d ->
                        val on = d == selected
                        val pick = { selected = d }
                        val mod = Modifier.weight(1f)
                        if (on) Button(onClick = pick, modifier = mod, contentPadding = PaddingValues(0.dp)) { Text(dayName(d), maxLines = 1) }
                        else OutlinedButton(onClick = pick, modifier = mod, contentPadding = PaddingValues(0.dp)) { Text(dayName(d), maxLines = 1) }
                    }
                }
            }
        }
        if (dayClasses.isEmpty()) item { EmptyState("\uD83D\uDDD3", "No classes this day", "Add your timetable below. You'll get a reminder 15 minutes before each class.") }
        items(dayClasses, key = { it.id }) { slot ->
            val status = Timetable.statusOn(records, slot.subject, selectedDate)
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(slot.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(fmtMin(slot.startMin) + " - " + fmtMin(slot.endMin) + (if (slot.room.isNotBlank()) "  \u00b7  ${slot.room}" else ""), style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            when (status) { true -> "Present"; false -> "Absent"; null -> "" },
                            color = if (status == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (selectedDate <= todayEpochDay()) {
                            Button(onClick = { haptic(); Timetable.mark(context, slot.subject, selectedDate, true); refresh() }) { Text(L.t("Present")) }
                            OutlinedButton(onClick = { haptic(); Timetable.mark(context, slot.subject, selectedDate, false); refresh() }) { Text(L.t("Absent")) }
                        }
                        OutlinedButton(onClick = { Timetable.delete(context, slot.id); refresh() }) { Text("Delete") }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showAdd = !showAdd }, modifier = Modifier.fillMaxWidth()) { Text(if (showAdd) "Close" else "+ Add class") }
                if (showAdd) {
                    OutlinedTextField(subject, { subject = it.take(40) }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(room, { room = it.take(30) }, label = { Text("Room (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Repeats on", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ORDER.forEach { d ->
                            val on = d in days
                            val tog = { days = if (on) days - d else days + d }
                            val mod = Modifier.weight(1f)
                            if (on) Button(onClick = tog, modifier = mod, contentPadding = PaddingValues(0.dp)) { Text(dayName(d).take(2), maxLines = 1) }
                            else OutlinedButton(onClick = tog, modifier = mod, contentPadding = PaddingValues(0.dp)) { Text(dayName(d).take(2), maxLines = 1) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { TimePickerDialog(context, { _, h, m -> startMin = h * 60 + m; if (endMin <= startMin) endMin = startMin + 60 }, startMin / 60, startMin % 60, true).show() }) { Text("Starts ${fmtMin(startMin)}") }
                        OutlinedButton(onClick = { TimePickerDialog(context, { _, h, m -> endMin = h * 60 + m }, endMin / 60, endMin % 60, true).show() }) { Text("Ends ${fmtMin(endMin)}") }
                    }
                    Button(enabled = subject.isNotBlank() && days.isNotEmpty() && endMin > startMin, modifier = Modifier.fillMaxWidth(), onClick = {
                        Timetable.add(context, subject, days, startMin, endMin, room)
                        subject = ""; room = ""; showAdd = false; refresh()
                    }) { Text("Save class") }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Attendance", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Minimum", style = MaterialTheme.typography.bodyMedium)
                    listOf(65, 75, 80).forEach { p ->
                        val pick = { Timetable.setTarget(context, p); target = p }
                        if (target == p) Button(onClick = pick) { Text("$p%") } else OutlinedButton(onClick = pick) { Text("$p%") }
                    }
                }
                if (summaries.isEmpty()) Text("Mark Present or Absent on your classes and the totals appear here.", style = MaterialTheme.typography.bodySmall)
            }
        }
        items(summaries, key = { it.subject }) { s ->
            val ok = s.pct >= target
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = if (ok) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${s.attended}/${s.total} \u00b7 ${s.pct}%", style = MaterialTheme.typography.titleMedium)
                    }
                    TileBar(s.pct / 100f, if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    Text(
                        if (ok) "You can miss ${Timetable.canSkip(s, target)} more and stay above $target%."
                        else "Attend the next ${Timetable.mustAttend(s, target)} classes in a row to get back to $target%.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
