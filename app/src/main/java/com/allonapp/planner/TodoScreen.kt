package com.allonapp.planner

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val timeFmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())

@Composable
fun TodoScreen(mode: ThemeMode, vm: TodoViewModel = viewModel()) {
    val allTodos by vm.todos.collectAsState()
    val horizon = System.currentTimeMillis() + 36L * 3600 * 1000
    val todos = allTodos.filter { !it.title.startsWith(PlanApplier.WORKOUT_PREFIX) || it.done || (it.reminderAt ?: 0L) <= horizon }
    var projectFilter by remember { mutableStateOf("") }
    val projects = allTodos.filter { it.parentId == 0 && it.project.isNotBlank() }.map { it.project }.distinct().sorted()
    if (projectFilter.isNotEmpty() && projectFilter !in projects) projectFilter = ""
    var dueFilter by remember { mutableStateOf(0) }
    val dueLabels = listOf("All dates", "Today", "Next 7 days", "Later", "No date")
    val endToday = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.HOUR_OF_DAY, 23); set(java.util.Calendar.MINUTE, 59); set(java.util.Calendar.SECOND, 59); set(java.util.Calendar.MILLISECOND, 999)
    }.timeInMillis
    val endWeek = endToday + 7L * 86_400_000L
    val tops = todos.filter { t ->
        t.parentId == 0 && (projectFilter.isEmpty() || t.project == projectFilter) && when (dueFilter) {
            1 -> t.reminderAt != null && t.reminderAt <= endToday
            2 -> t.reminderAt != null && t.reminderAt > endToday && t.reminderAt <= endWeek
            3 -> t.reminderAt != null && t.reminderAt > endWeek
            4 -> t.reminderAt == null
            else -> true
        }
    }
    val kids = allTodos.filter { it.parentId > 0 }.groupBy { it.parentId }
    var text by remember { mutableStateOf("") }
    var reminderOn by remember { mutableStateOf(false) }
    var priority by remember { mutableStateOf(0) }
    var repeatMode by remember { mutableStateOf(0) }
    var hourField by remember { mutableStateOf("") }
    var minuteField by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            LogoHeader(mode = mode, modifier = Modifier.fillMaxWidth(0.4f))
        }

        if (tops.isNotEmpty()) {
            val openCount = tops.count { !it.done }
            Text(
                if (openCount == 0) "All tasks done" else "$openCount task${if (openCount == 1) "" else "s"} left today",
                style = MaterialTheme.typography.titleMedium
            )
        }

        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            dueLabels.forEachIndexed { i, label ->
                FilterChip(selected = dueFilter == i, onClick = { dueFilter = i }, label = { Text(label) })
            }
        }
        if (projects.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = projectFilter.isEmpty(), onClick = { projectFilter = "" }, label = { Text(L.t("All")) })
                projects.forEach { p ->
                    FilterChip(selected = projectFilter == p, onClick = { projectFilter = if (projectFilter == p) "" else p }, label = { Text("#$p") })
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(L.t("New task")) },
                placeholder = { Text("#project") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = { priority = 1 - priority }) { Text(if (priority == 1) "High" else "Normal") }
            TextButton(onClick = { reminderOn = !reminderOn }) {
                if (reminderOn) AnimatedBellIcon(playWhen = true) else Text(L.t("Off"))
            }
        }

        if (reminderOn) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = hourField,
                    onValueChange = { v -> hourField = v.filter { it.isDigit() }.take(2) },
                    label = { Text(L.t("Hour (0-23)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    value = minuteField,
                    onValueChange = { v -> minuteField = v.filter { it.isDigit() }.take(2) },
                    label = { Text(L.t("Minute")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }
            Text(L.t("Reminds you today at this time, or tomorrow if it's already past."),
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Once", 1 to "Daily", 2 to "Weekly").forEach { (mode, label) ->
                    if (repeatMode == mode) Button(onClick = { repeatMode = mode }) { Text(label) }
                    else androidx.compose.material3.OutlinedButton(onClick = { repeatMode = mode }) { Text(label) }
                }
            }
        }

        Button(
            onClick = {
                val reminderAt = if (reminderOn) {
                    val h = (hourField.toIntOrNull() ?: 0).coerceIn(0, 23)
                    val m = (minuteField.toIntOrNull() ?: 0).coerceIn(0, 59)
                    val cal = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, h)
                        set(Calendar.MINUTE, m)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                        if (before(Calendar.getInstance())) add(Calendar.DAY_OF_YEAR, 1)
                    }
                    cal.timeInMillis
                } else null
                val (cleanText, tag) = Projects.parse(text)
                val parsed = QuickDate.parse(cleanText)
                val finalAt = reminderAt ?: parsed.at
                vm.add(if (parsed.at != null && reminderAt == null) parsed.title else cleanText, finalAt, priority, if (finalAt != null) repeatMode else 0, project = if (tag.isNotEmpty()) tag else projectFilter)
                text = ""
                priority = 0
                repeatMode = 0
                reminderOn = false
                hourField = ""
                minuteField = ""
            },
            enabled = Projects.parse(text).first.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text(L.t("Add")) }

        if (tops.isEmpty()) {
            if (dueFilter != 0 || projectFilter.isNotEmpty()) EmptyState("\u2705", "No tasks match", "Change the filters above to see other tasks.") else EmptyState("\u2705", "Nothing to do", "Add your first task above. Swipe a task left to delete it.")
        } else {
            Text(L.t("Swipe a task left to delete it"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }

        }
        }
        items(tops, key = { it.id }) { todo ->
            Column {
                SwipeToDeleteTodoRow(todo = todo, onToggle = { vm.toggle(todo) }, onDelete = { vm.remove(todo) })
                SubtaskBlock(
                    parent = todo, kids = kids[todo.id].orEmpty().sortedBy { it.createdAt },
                    onToggle = { vm.toggle(it) }, onDelete = { vm.remove(it) },
                    onAdd = { vm.add(it, parentId = todo.id) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDeleteTodoRow(todo: Todo, onToggle: () -> Unit, onDelete: () -> Unit) {
    val haptic = rememberHaptic()
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else false
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.error)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(L.t("Delete"), color = MaterialTheme.colorScheme.onError)
            }
        }
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            border = androidx.compose.foundation.BorderStroke(1.dp, glassEdge())
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedCheck(checked = todo.done, onCheckedChange = { haptic(); onToggle() })
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = (if (todo.priority == 1) "High priority: " else "") + todo.title,
                        textDecoration = if (todo.done) TextDecoration.LineThrough else null,
                        color = if (todo.done) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface
                    )
                    if (todo.project.isNotBlank()) {
                        Text("#" + todo.project, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    if (todo.reminderAt != null && !todo.done) {
                        Text(
                            "" + timeFmt.format(Date(todo.reminderAt)) +
                                when (todo.repeatMode) { 1 -> "  daily"; 2 -> "  weekly"; else -> "" },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}
