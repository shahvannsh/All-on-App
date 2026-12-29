package com.allonapp.planner

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

private val CARDIO_SUGGESTIONS = listOf("Running", "Walking", "Cycling", "Swimming", "Yoga", "Skipping")

/** Log any extra workout: your own exercise name, strength (sets/reps/weight) or cardio (minutes/distance), today or yesterday. */
@Composable
fun ExtraWorkoutForm(onSaved: (String) -> Unit) {
    val vm: WorkoutViewModel = viewModel()
    val entries by vm.entries.collectAsState()
    val haptic = rememberHaptic()
    var kind by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var sets by remember { mutableStateOf("") }
    var reps by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("") }
    var km by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var yesterday by remember { mutableStateOf(false) }

    fun digits(s: String) = s.filter { it.isDigit() }.take(4)
    fun decimal(s: String) = s.filter { it.isDigit() || it == '.' }.take(6)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Strength", "Cardio / timed").forEachIndexed { i, label ->
                if (kind == i) Button(onClick = { kind = i }) { Text(label) } else OutlinedButton(onClick = { kind = i }) { Text(label) }
            }
        }
        OutlinedTextField(
            value = name, onValueChange = { name = it.take(40) },
            label = { Text(L.t("Exercise name (type any exercise)")) },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        val suggestions = if (kind == 0) entries.map { it.exercise }.distinct().take(6) else CARDIO_SUGGESTIONS
        if (suggestions.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                suggestions.forEach { s ->
                    FilterChip(selected = name.equals(s, ignoreCase = true), onClick = { name = s }, label = { Text(s) })
                }
            }
        }
        if (kind == 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(sets, { sets = digits(it) }, label = { Text("Sets") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                OutlinedTextField(reps, { reps = digits(it) }, label = { Text("Reps") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                OutlinedTextField(weight, { weight = decimal(it) }, label = { Text("kg") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(minutes, { minutes = digits(it) }, label = { Text(L.t("Minutes")) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                OutlinedTextField(km, { km = decimal(it) }, label = { Text(L.t("Distance km (optional)")) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
            }
        }
        OutlinedTextField(
            value = note, onValueChange = { note = it.take(80) },
            label = { Text(L.t("Note (optional)")) }, singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!yesterday) Button(onClick = { yesterday = false }) { Text("Today") } else OutlinedButton(onClick = { yesterday = false }) { Text("Today") }
            if (yesterday) Button(onClick = { yesterday = true }) { Text(L.t("Yesterday")) } else OutlinedButton(onClick = { yesterday = true }) { Text(L.t("Yesterday")) }
        }
        val ok = name.isNotBlank() && if (kind == 0) (sets.toIntOrNull() ?: 0) > 0 && (reps.toIntOrNull() ?: 0) > 0 else (minutes.toIntOrNull() ?: 0) > 0
        Button(enabled = ok, modifier = Modifier.fillMaxWidth(), onClick = {
            haptic()
            val whenMs = System.currentTimeMillis() - if (yesterday) 24L * 60 * 60 * 1000 else 0L
            if (kind == 0) vm.add(name.trim(), sets.toInt(), reps.toInt(), weight.toDoubleOrNull() ?: 0.0, note = note.trim(), whenMs = whenMs)
            else vm.add(name.trim(), 0, 0, 0.0, durationMin = minutes.toInt(), distanceKm = km.toDoubleOrNull() ?: 0.0, note = note.trim(), whenMs = whenMs)
            onSaved("Saved: " + name.trim() + ". Add another or close.")
            name = ""; sets = ""; reps = ""; weight = ""; minutes = ""; km = ""; note = ""
        }) { Text(L.t("Save workout")) }
    }
}
