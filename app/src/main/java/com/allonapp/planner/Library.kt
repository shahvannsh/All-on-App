package com.allonapp.planner

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Set before opening the library from a plan card: (day title, item index) to replace. */
object LibraryRequest { var swap: Pair<String, Int>? = null }

/** Set before opening the session screen to run a custom routine instead of today's plan. */
object SessionOverride {
    var day: PlanDay? = null
    fun take(): PlanDay? { val d = day; day = null; return d }
}

object Routines {
    private const val KEY = "routines_json"
    private fun prefs(c: Context) = c.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)
    fun all(c: Context): List<PlanDay> = planFromJson(prefs(c).getString(KEY, null))
    private fun write(c: Context, list: List<PlanDay>) { prefs(c).edit().putString(KEY, planToJson(list)).apply() }
    fun save(c: Context, routine: PlanDay) { write(c, all(c).filter { it.title != routine.title } + routine) }
    fun delete(c: Context, title: String) { write(c, all(c).filter { it.title != title }) }
}

fun Exercise.toItem() = PlanItem(name, 3, if (timed) 40 else 10, 60, timed, anim, cue)

private val GROUPS = listOf("all", "chest", "back", "shoulders", "arms", "quads", "hams", "core", "cardio")
private fun tierName(t: Int) = when (t) { 2 -> "gym"; 1 -> "dumbbells"; else -> "no equipment" }

@Composable
fun LibraryScreen(onDone: () -> Unit, onStartRoutine: () -> Unit) {
    val context = LocalContext.current
    val pf = remember { UserProfile.load(context) }
    val swap = remember { LibraryRequest.swap }
    DisposableEffect(Unit) { onDispose { LibraryRequest.swap = null } }

    var query by remember { mutableStateOf("") }
    var group by remember { mutableStateOf("all") }
    var showAll by remember { mutableStateOf(false) }
    var routines by remember { mutableStateOf(Routines.all(context)) }
    val draft = remember { mutableStateListOf<PlanItem>() }
    var draftName by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }

    val tier = when (pf.equipment) { "gym" -> 2; "dumbbell" -> 1; else -> 0 }
    val list = EXERCISES.filter {
        (showAll || (it.tier <= tier && it.avoid.none { a -> a in pf.limits })) &&
            (group == "all" || it.group == group) &&
            (query.isBlank() || it.name.contains(query, ignoreCase = true))
    }

    fun applySwap(ex: Exercise) {
        val target = swap ?: return
        val plan = planFromJson(UserProfile.getPlanJson(context)).toMutableList()
        val di = plan.indexOfFirst { it.title == target.first }
        if (di >= 0 && target.second in plan[di].items.indices) {
            val day = plan[di]
            val old = day.items[target.second]
            val newItem = ex.toItem().copy(
                sets = old.sets,
                reps = if (ex.timed == old.timed) old.reps else if (ex.timed) 40 else 10,
                restSec = old.restSec
            )
            val items = day.items.toMutableList().also { it[target.second] = newItem }
            plan[di] = day.copy(items = items)
            UserProfile.setPlanJson(context, planToJson(plan))
        }
        LibraryRequest.swap = null
        onDone()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (swap != null) {
            item {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(L.t("Swap an exercise"), fontWeight = FontWeight.SemiBold)
                        Text(L.t("Pick a replacement. It replaces the move in that day of your plan, keeping sets and rest."), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        } else {
            item {
                Column {
                    Text(L.t("My routines"), style = MaterialTheme.typography.titleMedium)
                    if (routines.isEmpty()) Text(L.t("None yet. Add exercises below with + Routine, name it and save."), style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                var showCustom by remember { mutableStateOf(false) }
                OutlinedButton(onClick = { showCustom = true }, modifier = Modifier.fillMaxWidth()) { Text(L.t("+ Create my own exercise")) }
                if (showCustom) CustomExerciseDialog(onDismiss = { showCustom = false }) { item ->
                    if (draft.none { it.name.equals(item.name, ignoreCase = true) }) draft.add(item)
                    showCustom = false
                    status = "Added to your new routine. Name it and save it below."
                }
            }
            items(routines, key = { it.title }) { r ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(r.title, fontWeight = FontWeight.SemiBold)
                        Text(r.items.joinToString(", ") { it.name }, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { SessionOverride.day = r; onStartRoutine() }) { Text(L.t("Start")) }
                            OutlinedButton(onClick = { Routines.delete(context, r.title); routines = Routines.all(context) }) { Text(L.t("Delete")) }
                        }
                    }
                }
            }
            if (draft.isNotEmpty()) {
                item {
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("New routine (${draft.size} exercises)", fontWeight = FontWeight.SemiBold)
                            draft.toList().forEach { d ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(d.name, style = MaterialTheme.typography.bodyMedium)
                                    TextButton(onClick = { draft.remove(d) }) { Text(L.t("Remove")) }
                                }
                            }
                            OutlinedTextField(draftName, { draftName = it.take(30) }, label = { Text(L.t("Routine name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(enabled = draftName.isNotBlank(), onClick = {
                                    Routines.save(context, PlanDay(0, draftName.trim(), draft.toList()))
                                    routines = Routines.all(context); draft.clear(); draftName = ""; status = "Routine saved"
                                }) { Text(L.t("Save routine")) }
                                OutlinedButton(onClick = { draft.clear() }) { Text(L.t("Clear")) }
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Exercises (${list.size})", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(query, { query = it }, label = { Text(L.t("Search")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GROUPS) { g ->
                        if (group == g) Button(onClick = { group = g }) { Text(L.t(g)) } else OutlinedButton(onClick = { group = g }) { Text(L.t(g)) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Switch(checked = showAll, onCheckedChange = { showAll = it })
                    Text(L.t("Show all equipment and moves I'd normally avoid"), style = MaterialTheme.typography.bodySmall)
                }
                if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
            }
        }

        items(list, key = { it.name }) { ex ->
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    ExerciseAnimation(ex.anim, Modifier.size(88.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(ex.name, fontWeight = FontWeight.SemiBold)
                        Text("${ex.group} \u00b7 ${tierName(ex.tier)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
                        Text(ex.cue, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { openYoutube(context, ex.name) }) { Text(L.t("YouTube")) }
                            if (swap != null) Button(onClick = { applySwap(ex) }) { Text(L.t("Use this")) }
                            else OutlinedButton(onClick = { if (draft.none { it.name == ex.name }) draft.add(ex.toItem()) }) { Text(L.t("+ Routine")) }
                        }
                    }
                }
            }
        }
    }
}
