package com.allonapp.planner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

/** Month grid: filled dot = tasks due that day, hollow dot = habits checked off. Tap a day for the list. */
@Composable
fun CalendarScreen() {
    val context = LocalContext.current
    val db = remember { AppDatabase.get(context.applicationContext) }
    val todos by db.todoDao().getAll().collectAsState(initial = emptyList())
    val habits by db.habitDao().habits().collectAsState(initial = emptyList())
    val logs by db.habitDao().logs().collectAsState(initial = emptyList())
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now()

    val dueByDay = remember(todos) {
        todos.filter { it.parentId == 0 && it.reminderAt != null && !it.title.startsWith(PlanApplier.WORKOUT_PREFIX) }
            .groupBy { Instant.ofEpochMilli(it.reminderAt ?: 0L).atZone(zone).toLocalDate() }
    }
    val logsByDay = remember(logs) { logs.groupBy { LocalDate.ofEpochDay(it.day) } }
    val habitNames = remember(habits) { habits.associate { it.id to it.name } }

    val first: DayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val lead = ((month.atDay(1).dayOfWeek.value - first.value) + 7) % 7
    val cells = lead + month.lengthOfMonth()
    val rows = (cells + 6) / 7

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { month = month.minusMonths(1) }) { Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Previous month") }
            Text(
                month.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " " + month.year,
                Modifier.weight(1f), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold
            )
            IconButton(onClick = { month = month.plusMonths(1) }) { Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Next month") }
        }
        Row(Modifier.fillMaxWidth()) {
            for (i in 0 until 7) {
                Text(
                    first.plus(i.toLong()).getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val dayNum = r * 7 + c - lead + 1
                    if (dayNum < 1 || dayNum > month.lengthOfMonth()) {
                        Box(Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val date = month.atDay(dayNum)
                        val hasTasks = dueByDay[date].orEmpty().isNotEmpty()
                        val hasHabits = logsByDay[date].orEmpty().isNotEmpty()
                        val isSel = date == selected
                        Box(
                            Modifier.weight(1f).aspectRatio(1f).padding(2.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(if (isSel) MaterialTheme.colorScheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                                .then(if (date == today) Modifier.border(BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary), MaterialTheme.shapes.medium) else Modifier)
                                .clickable(role = androidx.compose.ui.semantics.Role.Button) { selected = date }
                                .semantics(mergeDescendants = true) {
                                    contentDescription = date.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())) +
                                        (if (hasTasks) ", " + dueByDay[date].orEmpty().size + " tasks due" else "") +
                                        (if (hasHabits) ", habits done" else "") +
                                        (if (isSel) ", selected" else "")
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$dayNum", fontSize = 14.sp, fontWeight = if (date == today) FontWeight.Bold else FontWeight.Normal)
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 2.dp).size(width = 16.dp, height = 6.dp)) {
                                    if (hasTasks) Box(Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                                    if (hasHabits) Box(Modifier.size(6.dp).clip(CircleShape).border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape))
                                }
                            }
                        }
                    }
                }
            }
        }

        val dayTasks = dueByDay[selected].orEmpty().sortedBy { it.reminderAt }
        val dayHabits = logsByDay[selected].orEmpty().mapNotNull { habitNames[it.habitId] }.distinct()
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(selected.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())), style = MaterialTheme.typography.titleMedium)
                if (dayTasks.isEmpty() && dayHabits.isEmpty()) {
                    Text(L.t("Nothing scheduled or logged"), style = MaterialTheme.typography.bodySmall)
                }
                if (dayTasks.isNotEmpty()) {
                    Text(L.t("Tasks due"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
                    dayTasks.forEach { t ->
                        val time = java.text.SimpleDateFormat("HH:mm", Locale.getDefault()).format(java.util.Date(t.reminderAt ?: 0L))
                        Text((if (t.done) "Done   " else "Open   ") + time + "  " + t.title, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (dayHabits.isNotEmpty()) {
                    Text(L.t("Habits done"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
                    dayHabits.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
    }
}
