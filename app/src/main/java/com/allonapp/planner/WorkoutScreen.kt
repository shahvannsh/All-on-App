package com.allonapp.planner

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val dateFmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())

@Composable
fun WorkoutScreen(onOpenPlan: () -> Unit = {}, onStartSession: () -> Unit = {}, onOpenLibrary: () -> Unit = {}, vm: WorkoutViewModel = viewModel()) {
    val context = LocalContext.current
    val entries by vm.entries.collectAsState()
    val lastForExercise by vm.lastForExercise.collectAsState()
    val justPr by vm.justLoggedPr.collectAsState()
    androidx.compose.runtime.LaunchedEffect(justPr) { if (justPr) Confetti.fire() }
    val bodyWeight = UserProfile.getBodyWeightKg(context)

    var editingId by remember { mutableStateOf<Int?>(null) }
    var exercise by remember { mutableStateOf("") }
    var sets by remember { mutableStateOf("") }
    var reps by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var showHistory by remember { mutableStateOf(true) }
    var expandedPlan by remember { mutableStateOf(false) }
    val setupDone = UserProfile.isSetupDone(context)
    val plan = remember(setupDone, entries.size) { planFromJson(UserProfile.getPlanJson(context)) }
    val todayDow = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)
    val todayPlan = todaysWorkout(context, plan)
    val restSec = UserProfile.getRestSeconds(context)

    LaunchedEffect(exercise) { vm.lookupLast(exercise) }
    LaunchedEffect(setupDone) {
        if (setupDone) {
            val p = planFromJson(UserProfile.getPlanJson(context))
            if (p.isNotEmpty()) PlanApplier.syncWorkoutTodos(context, UserProfile.load(context), p, replace = false)
        }
    }

    fun resetForm() {
        editingId = null
        exercise = ""; sets = ""; reps = ""; weight = ""
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = { QuickAddRequest.open(4) }, modifier = Modifier.fillMaxWidth()) { Text(L.t("+  Log an extra workout")) }
        WorkoutMusicCard()
        if (entries.isNotEmpty()) {
            val weekAgo = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
            val sessionDaysThisWeek = entries
                .filter { it.createdAt >= weekAgo }
                .map { java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(it.createdAt)) }
                .distinct()
                .size
            val goal = UserProfile.getWeeklyWorkoutGoal(context)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DailyProgressRing(done = sessionDaysThisWeek.coerceAtMost(goal), total = goal)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (sessionDaysThisWeek >= goal) "Weekly goal hit" else "Sessions this week",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        if (setupDone) MissedWorkoutBanner()

        if (!setupDone) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(L.t("Get your personal plan"), fontWeight = FontWeight.Bold)
                    Text(L.t("Answer a few questions and All on App builds a weekly workout, daily habits and reminders at your times."), style = MaterialTheme.typography.bodySmall)
                    Button(onClick = onOpenPlan) { Text(L.t("Create my plan")) }
                }
            }
        } else {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (todayPlan != null) "Today: ${todayPlan.title}" else "Today: rest day", fontWeight = FontWeight.Bold)
                        TextButton(onClick = onOpenPlan) { Text(L.t("Edit plan")) }
                    }
                    if (todayPlan == null) {
                        val next = plan.sortedBy { (it.dayOfWeek - todayDow + 7) % 7 }.firstOrNull()
                        Text(if (next != null) "Next workout: ${dayName(next.dayOfWeek)} - ${next.title}" else "No workout days set.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Button(onClick = onStartSession, modifier = Modifier.fillMaxWidth()) { Text(L.t("Start guided session")) }
                        todayPlan.items.forEachIndexed { idx, item ->
                            val last = entries.firstOrNull { it.exercise.equals(item.name, ignoreCase = true) }
                            val hint = suggestNext(entries, item)?.note
                            ExerciseDemoCard(item, hint, onSwap = { LibraryRequest.swap = todayPlan.title to idx; onOpenLibrary() }) {
                                vm.add(item.name, item.sets, item.reps, suggestNext(entries, item)?.weightKg ?: last?.weightKg ?: 0.0)
                                RestTimer.start(item.restSec)
                            }
                        }
                    }
                    TextButton(onClick = onOpenLibrary) { Text(L.t("Exercise library and my routines")) }
                    TextButton(onClick = { expandedPlan = !expandedPlan }) { Text(if (expandedPlan) "Hide week" else "Show full week") }
                    if (expandedPlan) {
                        plan.forEach { d ->
                            Text("${dayName(d.dayOfWeek)} - ${d.title}: " + d.items.joinToString(", ") { it.name }, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        if (editingId != null) {
            Text(L.t("Editing entry"), style = MaterialTheme.typography.labelMedium)
        }
        OutlinedTextField(
            value = exercise,
            onValueChange = { exercise = it },
            label = { Text(L.t("Exercise (e.g. Bench Press)")) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        // "Don't make me re-enter what I already told you" - prefill from last session.
        if (editingId == null && lastForExercise != null) {
            val last = lastForExercise!!
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Last time: ${last.sets}x${last.reps}" +
                        if (last.weightKg > 0) " @ ${last.weightKg}kg" else "",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    sets = last.sets.toString()
                    reps = last.reps.toString()
                    weight = if (last.weightKg > 0) last.weightKg.toString() else ""
                }) { Text(L.t("Use same")) }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = sets,
                onValueChange = { sets = it.filter { c -> c.isDigit() } },
                label = { Text(L.t("Sets")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            OutlinedTextField(
                value = reps,
                onValueChange = { reps = it.filter { c -> c.isDigit() } },
                label = { Text(L.t("Reps")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            OutlinedTextField(
                value = weight,
                onValueChange = { weight = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text(L.t("Kg")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
        }
        if (reps.toIntOrNull() != null) {
            Text(repRangeLabel(reps.toInt()), style = MaterialTheme.typography.bodySmall)
        }
        val currentPr = if (exercise.isNotBlank()) vm.personalRecord(exercise) else 0.0
        val enteredWeight = weight.toDoubleOrNull() ?: 0.0
        if (exercise.isNotBlank() && enteredWeight > 0 && enteredWeight > currentPr) {
            Text(L.t("This would be a new personal record!"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val s = sets.toIntOrNull() ?: 0
                    val r = reps.toIntOrNull() ?: 0
                    val w = weight.toDoubleOrNull() ?: 0.0
                    val id = editingId
                    if (id == null) {
                        vm.add(exercise, s, r, w)
                        RestTimer.start(restSec)
                    } else {
                        val entry = entries.find { it.id == id }
                        if (entry != null) vm.update(entry, exercise, s, r, w)
                    }
                    resetForm()
                },
                enabled = exercise.isNotBlank() && sets.isNotBlank() && reps.isNotBlank(),
                modifier = Modifier.weight(1f)
            ) { Text(if (editingId == null) "Log set" else "Save changes") }
            if (editingId != null) {
                TextButton(onClick = { resetForm() }) { Text(L.t("Cancel")) }
            }
        }

        if (justPr) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AnimatedTrophyBadge()
                        Text(" New personal record!", fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = { vm.clearPrFlag() }) { Text(L.t("Nice")) }
                }
            }
        }

        RestTimerCard()

        if (entries.isNotEmpty()) {
            val weekAgo = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
            val thisWeek = entries.filter { it.createdAt >= weekAgo }
            val totalSets = thisWeek.sumOf { it.sets }
            val uniqueExercises = thisWeek.map { it.exercise }.distinct().size
            val totalKcal = thisWeek.sumOf { estimateCalories(it.sets, bodyWeight) }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(L.t("This week"), fontWeight = FontWeight.Bold)
                    Text("${thisWeek.size} sessions \u00b7 $totalSets sets \u00b7 $uniqueExercises exercises")
                    Text("~${totalKcal.roundToInt()} kcal estimated (set your weight in Settings for accuracy)")
                }
            }
            // Progress chart for whichever exercise has the most logged sessions
            val mostLogged = entries.groupBy { it.exercise }
                .maxByOrNull { it.value.size }
            if (mostLogged != null && mostLogged.value.size >= 2) {
                val weights = mostLogged.value
                    .sortedBy { it.createdAt }
                    .takeLast(8)
                    .map { it.weightKg }
                if (weights.any { it > 0 }) {
                    ExerciseProgressChart(exercise = mostLogged.key, points = weights)
                }
            }
        } else {
            Text(L.t("No workouts logged yet. Log your first set above to start tracking progress and PRs."),
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (entries.isNotEmpty()) {
            TextButton(onClick = { showHistory = !showHistory }) {
                Text(if (showHistory) "Hide history" else "Show history (${entries.size})")
            }
        }

        }
        }
        if (entries.isEmpty()) {
            item { EmptyState("\uD83C\uDFCB", "No workouts logged", "Log a set above or start a guided session.") }
        }
        if (showHistory) {
            items(entries, key = { it.id }) { e ->
                val isAllTimePr = e.weightKg > 0 && e.weightKg >= vm.personalRecord(e.exercise)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (editingId == e.id) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            Modifier.weight(1f).clickable(onClickLabel = "Edit this entry") {
                                editingId = e.id
                                exercise = e.exercise
                                sets = e.sets.toString()
                                reps = e.reps.toString()
                                weight = if (e.weightKg > 0) e.weightKg.toString() else ""
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(e.exercise, fontWeight = FontWeight.Bold)
                                if (isAllTimePr) {
                                    Spacer(Modifier.width(4.dp))
                                    AnimatedTrophyBadge(size = 16.sp)
                                }
                            }
                            if (e.durationMin > 0) {
                                Text("${e.durationMin} min" + (if (e.distanceKm > 0) " \u00b7 ${e.distanceKm} km" else ""))
                                Text("~${estimateCardioCalories(e.exercise, e.durationMin, bodyWeight).roundToInt()} kcal", style = MaterialTheme.typography.bodySmall)
                            } else {
                                val weightStr = if (e.weightKg > 0) " x ${e.weightKg}kg" else ""
                                Text("${e.sets} sets x ${e.reps} reps$weightStr")
                                Text(
                                    "~${estimateCalories(e.sets, bodyWeight).roundToInt()} kcal \u00b7 ${repRangeLabel(e.reps)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (e.note.isNotBlank()) Text(e.note, style = MaterialTheme.typography.bodySmall)
                            Text(
                                dateFmt.format(Date(e.createdAt)),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        IconButton(onClick = { vm.remove(e) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete")
                        }
                    }
                }
            }
        }
    }
}
