package com.allonapp.planner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.roundToInt

@Composable
fun SessionScreen(onExit: () -> Unit, vm: WorkoutViewModel = viewModel()) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = rememberHaptic()
    val entries by vm.entries.collectAsState()
    val plan = remember { planFromJson(UserProfile.getPlanJson(context)) }
    val day = remember { SessionOverride.take() ?: todaysWorkout(context, plan) }

    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    if (day == null || day.items.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(L.t("No workout planned today."), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onExit) { Text(L.t("Back")) }
        }
        return
    }

    var idx by remember { mutableIntStateOf(0) }
    var setNo by remember { mutableIntStateOf(1) }
    var totalSets by remember { mutableIntStateOf(0) }
    var doneExercises by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var weightText by remember { mutableStateOf("") }
    var repsText by remember { mutableStateOf("") }
    var timedLeft by remember { mutableIntStateOf(-1) }

    val item = day.items[idx.coerceAtMost(day.items.lastIndex)]
    val last = entries.firstOrNull { it.exercise.equals(item.name, ignoreCase = true) }
    val suggestion = suggestNext(entries, item)

    LaunchedEffect(idx, entries.isNotEmpty()) {
        if (weightText.isBlank() && suggestion != null && suggestion.weightKg > 0) weightText = suggestion.weightKg.toString()
    }

    fun nextExercise() {
        RestTimer.stop()
        weightText = ""
        repsText = ""
        timedLeft = -1
        setNo = 1
        if (idx >= day.items.lastIndex) finished = true else idx++
    }

    fun completeSet() {
        totalSets++
        timedLeft = -1
        if (setNo >= item.sets) {
            vm.add(item.name, item.sets, if (item.timed) item.reps else (repsText.toIntOrNull() ?: item.reps), weightText.toDoubleOrNull() ?: 0.0)
            doneExercises++
            val isLast = idx >= day.items.lastIndex
            nextExercise()
            if (!isLast) RestTimer.start(item.restSec)
        } else {
            setNo++
            RestTimer.start(item.restSec)
        }
    }

    LaunchedEffect(timedLeft) {
        if (timedLeft > 0) {
            delay(1000)
            timedLeft -= 1
        } else if (timedLeft == 0) {
            completeSet()
        }
    }

    androidx.compose.runtime.LaunchedEffect(finished) { if (finished) Confetti.fire() }
    if (finished) {
        val kcal = estimateCalories(totalSets, UserProfile.getBodyWeightKg(context)).roundToInt()
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedTrophyBadge(size = 48.sp)
            Text(L.t("Session complete"), style = MaterialTheme.typography.headlineSmall)
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${day.title}", fontWeight = FontWeight.SemiBold)
                    Text("$doneExercises of ${day.items.size} exercises \u00b7 $totalSets sets")
                    Text("~$kcal kcal estimated", style = MaterialTheme.typography.bodySmall)
                }
            }
            Button(onClick = onExit, modifier = Modifier.fillMaxWidth()) { Text(L.t("Done")) }
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Exercise ${idx + 1} of ${day.items.size} \u00b7 Set $setNo of ${item.sets}", style = MaterialTheme.typography.labelLarge)
        LinearProgressIndicator(
            progress = { ((idx * 1f) + (setNo - 1f) / item.sets) / day.items.size },
            modifier = Modifier.fillMaxWidth()
        )
        RestTimerCard()
        ExerciseAnimation(item.anim, Modifier.size(220.dp))
        Text(item.name, style = MaterialTheme.typography.headlineSmall)
        Text(
            if (item.timed) "${item.reps} seconds" else "${item.reps} reps",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(item.cue, style = MaterialTheme.typography.bodyMedium)
        if (suggestion != null) {
            Text(suggestion.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }

        if (!item.timed) {
            OutlinedTextField(
                value = repsText,
                onValueChange = { repsText = it.filter { c -> c.isDigit() }.take(3) },
                label = { Text("Reps done (target ${item.reps})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = weightText,
                onValueChange = { weightText = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text(L.t("Weight (kg, optional)")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(onClick = { haptic(); completeSet() }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(L.t("Done set")) }
        } else {
            if (timedLeft < 0) {
                Button(onClick = { timedLeft = item.reps }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Start ${item.reps}s") }
            } else {
                Text("$timedLeft s", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
                OutlinedButton(onClick = { timedLeft = -1 }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Cancel")) }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { openYoutube(context, item.name) }) { Text(L.t("Watch form")) }
            TextButton(onClick = { nextExercise() }) { Text(L.t("Skip exercise")) }
            TextButton(onClick = { if (totalSets > 0) finished = true else onExit() }) { Text(L.t("End")) }
        }
    }
}
