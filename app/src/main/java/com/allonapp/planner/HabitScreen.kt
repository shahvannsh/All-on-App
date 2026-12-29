package com.allonapp.planner

import androidx.compose.foundation.layout.widthIn

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.layout.heightIn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun HabitScreen(vm: HabitViewModel = viewModel()) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var freezes by remember { mutableStateOf(UserProfile.freezesLeft(context)) }
    val habits by vm.habits.collectAsState()
    val dayCounts by vm.dayCounts.collectAsState()
    var text by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(L.t("New habit")) },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    vm.add(text)
                    text = ""
                },
                enabled = text.isNotBlank()
            ) { Text(L.t("Add")) }
        }

        if (habits.isNotEmpty()) {
            val scheduled = habits.filter { it.scheduledToday }
            val doneCount = scheduled.count { it.doneToday }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DailyProgressRing(done = doneCount, total = scheduled.size)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (doneCount == scheduled.size) "All done for today" else "Today's progress",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else {
            EmptyState("\uD83C\uDF31", "No habits yet", "Add one above to start building a streak.")
        }

        if (habits.isNotEmpty()) {
            Text(L.t("Last 12 weeks"), style = MaterialTheme.typography.labelMedium)
            HabitHeatmap(dayCounts, habits.size)
        }

        }
        }
        run {
            items(habits, key = { it.habit.id }) { ui ->
                HabitCard(ui = ui, onAddProgress = { vm.addProgress(ui.habit, it) }, onSetSchedule = { vm.setSchedule(ui.habit, it) }, freezesLeft = freezes, onFreeze = { vm.freeze(ui); freezes = (freezes - 1).coerceAtLeast(0) }, onToggle = { vm.toggleToday(ui) }, onDelete = { vm.remove(ui) },
                    onSetReminder = { h, m -> vm.setReminder(ui.habit, h, m) },
                    onClearReminder = { vm.clearReminder(ui.habit) })
            }
        }
    }
}

@Composable
private fun HabitCard(
    ui: HabitUi,
    onAddProgress: (Int) -> Unit,
    onSetSchedule: (Int) -> Unit,
    freezesLeft: Int,
    onFreeze: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onSetReminder: (Int, Int) -> Unit,
    onClearReminder: () -> Unit
) {
    val haptic = rememberHaptic()
    var editingReminder by remember { mutableStateOf(false) }
    var hourField by remember { mutableStateOf(ui.habit.reminderHour?.toString() ?: "") }
    var minuteField by remember { mutableStateOf(ui.habit.reminderMinute?.toString()?.padStart(2, '0') ?: "") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (ui.doneToday) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedCheck(checked = ui.doneToday, onCheckedChange = { haptic(); onToggle() })
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(ui.habit.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Streak: ${ui.streak} days  |  Best: ${ui.best}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 0 to "S").forEach { (bit, label) ->
                            val on = ((ui.habit.scheduleMask shr bit) and 1) == 1
                            Text(
                                label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                                color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                modifier = Modifier
                                    .semantics {
                                        contentDescription = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")[bit] +
                                            if (on) ", scheduled" else ", not scheduled"
                                        role = Role.Checkbox
                                    }
                                    .clickable { onSetSchedule(ui.habit.scheduleMask xor (1 shl bit)) }
                                    .heightIn(min = 44.dp)
                                    .widthIn(min = 40.dp)
                                    .padding(horizontal = 7.dp, vertical = 12.dp)
                            )
                        }
                    }
                    if (ui.habit.targetAmount > 0) {
                        val pctx = androidx.compose.ui.platform.LocalContext.current
                        var prog by remember(ui.habit.id, ui.doneToday) { mutableStateOf(HabitProgress.get(pctx, ui.habit.id)) }
                        val step = HabitProgress.stepFor(ui.habit.unit)
                        Text("$prog / ${ui.habit.targetAmount} ${ui.habit.unit}", style = MaterialTheme.typography.bodySmall)
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { (prog.toFloat() / ui.habit.targetAmount).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            androidx.compose.material3.OutlinedButton(onClick = { onAddProgress(-step); prog = (prog - step).coerceAtLeast(0) }) { Text("-$step") }
                            androidx.compose.material3.Button(onClick = { onAddProgress(step); prog += step }) { Text("+$step") }
                        }
                    }
                    if (ui.atRisk && freezesLeft > 0) {
                        androidx.compose.material3.TextButton(onClick = onFreeze) { Text("Missed yesterday - use streak freeze ($freezesLeft left)") }
                    } else if (ui.atRisk) {
                        Text(L.t("Missed yesterday - streak at risk"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    if (ui.habit.reminderHour != null) {
                        Text(
                            "Daily at %02d:%02d".format(ui.habit.reminderHour, ui.habit.reminderMinute ?: 0),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete")
                }
            }
            Row {
                TextButton(onClick = { editingReminder = !editingReminder }) {
                    Text(if (ui.habit.reminderHour != null) "Change reminder" else "Set reminder")
                }
                if (ui.habit.reminderHour != null) {
                    TextButton(onClick = onClearReminder) { Text(L.t("Remove reminder")) }
                }
            }
            if (editingReminder) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = hourField,
                        onValueChange = { v -> hourField = v.filter { it.isDigit() }.take(2) },
                        label = { Text(L.t("Hour")) },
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
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        val h = (hourField.toIntOrNull() ?: 8).coerceIn(0, 23)
                        val m = (minuteField.toIntOrNull() ?: 0).coerceIn(0, 59)
                        onSetReminder(h, m)
                        editingReminder = false
                    }) { Text(L.t("Save")) }
                }
            }
        }
    }
}
