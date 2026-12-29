package com.allonapp.planner

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.util.Calendar

private const val STEPS = 7

@Composable
private fun Choices(options: List<Pair<String, String>>, selected: Set<String>, multi: Boolean, onChange: (Set<String>) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { (key, label) ->
                    val on = key in selected
                    val click = {
                        onChange(if (multi) (if (on) selected - key else selected + key) else setOf(key))
                    }
                    if (on) Button(onClick = click, modifier = Modifier.weight(1f)) { Text(L.t(label)) }
                    else OutlinedButton(onClick = click, modifier = Modifier.weight(1f)) { Text(L.t(label)) }
                }
                if (row.size == 1) androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TimeRow(label: String, hour: Int, minute: Int, onPick: (Int, Int) -> Unit) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = {
            TimePickerDialog(context, { _, h, m -> onPick(h, m) }, hour, minute, true).show()
        }) { Text("%02d:%02d".format(hour, minute)) }
    }
}

@Composable
fun PlanSetupScreen(onFinished: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pf by remember { mutableStateOf(UserProfile.load(context)) }
    var step by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    var ageText by remember { mutableStateOf(pf.age.toString()) }
    var heightText by remember { mutableStateOf(pf.heightCm.toString()) }
    var weightText by remember { mutableStateOf(pf.weightKg.toInt().toString()) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Step ${step + 1} of $STEPS", style = MaterialTheme.typography.labelMedium)

        when (step) {
            0 -> {
                Text(L.t("About you"), style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(pf.name, { pf = pf.copy(name = it.take(20)) }, label = { Text(L.t("Your name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(ageText, { ageText = it.filter(Char::isDigit).take(2); ageText.toIntOrNull()?.let { a -> pf = pf.copy(age = a) } },
                        label = { Text(L.t("Age")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(heightText, { heightText = it.filter(Char::isDigit).take(3); heightText.toIntOrNull()?.let { h -> pf = pf.copy(heightCm = h) } },
                        label = { Text(L.t("Height cm")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(weightText, { weightText = it.filter(Char::isDigit).take(3); weightText.toDoubleOrNull()?.let { w -> pf = pf.copy(weightKg = w) } },
                        label = { Text(L.t("Weight kg")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                Text(L.t("Sex (used only for calorie estimates)"), style = MaterialTheme.typography.bodySmall)
                Choices(listOf("male" to "Male", "female" to "Female", "other" to "Prefer not to say"), setOf(pf.sex), false) { pf = pf.copy(sex = it.first()) }
            }
            1 -> {
                Text(L.t("Goal and experience"), style = MaterialTheme.typography.titleLarge)
                Text(L.t("Main goal"))
                Choices(listOf("fat_loss" to "Lose fat", "muscle" to "Build muscle", "strength" to "Get stronger", "endurance" to "Stamina", "general" to "Stay fit"), setOf(pf.goal), false) { pf = pf.copy(goal = it.first()) }
                Text(L.t("Experience"))
                Choices(listOf("beginner" to "Beginner", "intermediate" to "Intermediate", "advanced" to "Advanced"), setOf(pf.level), false) { pf = pf.copy(level = it.first()) }
            }
            2 -> {
                Text(L.t("Your setup"), style = MaterialTheme.typography.titleLarge)
                Text(L.t("Equipment"))
                Choices(listOf("none" to "No equipment", "dumbbell" to "Dumbbells", "gym" to "Full gym"), setOf(pf.equipment), false) { pf = pf.copy(equipment = it.first()) }
                Text(L.t("Any pain or limits? (we avoid risky moves)"))
                Choices(listOf("knee" to "Knee", "back" to "Lower back", "shoulder" to "Shoulder"), pf.limits, true) { pf = pf.copy(limits = it) }
                Text(L.t("Time per session"))
                Choices(listOf("20" to "20 min", "30" to "30 min", "45" to "45 min", "60" to "60 min"), setOf(pf.sessionMin.toString()), false) { pf = pf.copy(sessionMin = it.first().toInt()) }
                Text(L.t("How busy are your days?"))
                Choices(listOf("light" to "Light", "normal" to "Normal", "packed" to "Packed"), setOf(pf.busy), false) { pf = pf.copy(busy = it.first()) }
            }
            3 -> {
                Text(L.t("Workout days"), style = MaterialTheme.typography.titleLarge)
                Text(L.t("Pick the days you can train (2-5 is ideal)."))
                val order = listOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY)
                Choices(order.map { it.toString() to dayName(it) }, pf.days.map { it.toString() }.toSet(), true) { sel ->
                    pf = pf.copy(days = sel.map { it.toInt() }.toSet())
                }
            }
            4 -> {
                Text(L.t("Your daily schedule"), style = MaterialTheme.typography.titleLarge)
                TimeRow("Wake up", pf.wakeHour, pf.wakeMinute) { h, m -> pf = pf.copy(wakeHour = h, wakeMinute = m) }
                TimeRow("Workout time", pf.workoutHour, pf.workoutMinute) { h, m -> pf = pf.copy(workoutHour = h, workoutMinute = m) }
                TimeRow("Daily briefing", pf.briefHour, pf.briefMinute) { h, m -> pf = pf.copy(briefHour = h, briefMinute = m) }
                TimeRow("Bedtime", pf.sleepHour, pf.sleepMinute) { h, m -> pf = pf.copy(sleepHour = h, sleepMinute = m) }
                Text(L.t("Workout reminders, habit reminders and a morning summary of tasks, habits and workout are scheduled around these times."), style = MaterialTheme.typography.bodySmall)
            }
            5 -> {
                Text(L.t("Daily habits to build"), style = MaterialTheme.typography.titleLarge)
                Choices(
                    listOf("water" to "Drink water", "stretch" to "Stretch", "meditate" to "Meditate", "walk" to "Walk 8k steps",
                        "read" to "Read", "journal" to "Journal", "sleep" to "Sleep on time", "nosugar" to "No sugar"),
                    pf.focus, true
                ) { pf = pf.copy(focus = it) }
            }
            else -> {
                val plan = remember(pf) { generatePlan(pf) }
                val t = remember(pf) { computeTargets(pf) }
                Text(L.t("Your plan"), style = MaterialTheme.typography.titleLarge)
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(L.t("Daily targets (estimates)"), fontWeight = FontWeight.Bold)
                        Text("${t.calories} kcal \u00b7 ${t.proteinG} g protein \u00b7 ${t.waterL} L water")
                        Text(L.t("Not medical advice. Check with a doctor if you have a health condition."), style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (plan.isEmpty()) Text(L.t("Pick at least one workout day."))
                plan.forEach { d ->
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(12.dp)) {
                            Text("${dayName(d.dayOfWeek)} - ${d.title}", fontWeight = FontWeight.Bold)
                            Text(d.items.joinToString(", ") { it.name }, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            if (step > 0) TextButton(onClick = { step-- }) { Text(L.t("Back")) } else TextButton(onClick = onFinished) { Text(L.t("Cancel")) }
            if (step < STEPS - 1) {
                Button(onClick = { step++ }, enabled = !(step == 3 && pf.days.isEmpty())) { Text(L.t("Next")) }
            } else {
                Button(enabled = !saving && pf.days.isNotEmpty(), onClick = {
                    saving = true
                    scope.launch {
                        val plan = generatePlan(pf)
                        UserProfile.save(context, pf)
                        UserProfile.setPlanJson(context, planToJson(plan))
                        UserProfile.setRestSeconds(context, restForGoal(pf.goal))
                        PlanApplier.apply(context, pf, plan)
                        onFinished()
                    }
                }) { Text(if (saving) "Saving..." else "Create my plan") }
            }
        }
    }
}
