package com.allonapp.planner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Three small goals for today, computed from what the user actually did. Claim each for bonus XP. */
@Composable
fun DailyQuestsCard() {
    val context = LocalContext.current
    val app = context.applicationContext
    val db = remember { AppDatabase.get(app) }
    val todos by db.todoDao().getAll().collectAsState(initial = emptyList())
    val logs by db.habitDao().logs().collectAsState(initial = emptyList())
    val workouts by db.workoutDao().getAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic()
    var tick by remember { mutableIntStateOf(0) }
    var gained by remember { mutableStateOf("") }
    val today = todayEpochDay()
    val goal = remember { UserProfile.load(app).goal }
    val defs = remember(today, goal) { Quests.pick(today, goal) }
    val lines = remember(todos, logs, workouts, tick, today) {
        Quests.lines(defs, QuestsStore.stats(app, today, todos, logs, workouts), QuestsStore.mask(app, today))
    }
    val allClaimed = lines.all { it.claimed }

    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(L.t("Daily quests"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("${lines.count { it.claimed }}/${lines.size}", style = MaterialTheme.typography.labelMedium)
            }
            lines.forEachIndexed { i, l ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(L.t(l.def.label), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        when {
                            l.claimed -> Text(L.t("Claimed"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            l.complete -> Button(onClick = {
                                val xp = QuestsStore.claim(app, today, lines, i)
                                if (xp > 0) {
                                    haptic()
                                    gained = "+$xp XP"
                                    tick++
                                    scope.launch { Gamification.refresh(app) }
                                }
                            }) { Text(L.t("Claim") + " +" + Quests.payout(lines, i) + " XP") }
                            else -> Text("${l.shown}/${l.def.target}", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    LinearProgressIndicator(progress = { l.shown.toFloat() / l.def.target }, modifier = Modifier.fillMaxWidth())
                }
            }
            Text(
                if (allClaimed) L.t("All quests done. Come back tomorrow!") else L.t("Finish all 3 for +25 bonus XP"),
                style = MaterialTheme.typography.bodySmall
            )
            if (gained.isNotBlank()) Text(gained, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}
