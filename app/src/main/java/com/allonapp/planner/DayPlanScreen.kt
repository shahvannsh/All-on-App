package com.allonapp.planner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun clock(m: Int): String = "%02d:%02d".format((m / 60) % 24, m % 60)

/** Today as a timeline: fixed items (events, timed tasks, workout) plus suggested slots for everything else. */
@Composable
fun DayPlanScreen() {
    val context = LocalContext.current
    var result by remember { mutableStateOf<DayPlanResult?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) { result = withContext(Dispatchers.IO) { DayPlanBuilder.build(context) } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(L.t("Plan my day"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            L.t("Built from your calendar, tasks, habits, workout and bedtime. Suggested times are a starting point."),
            style = MaterialTheme.typography.bodySmall
        )
        OutlinedButton(onClick = { tick++ }) { Text(L.t("Refresh")) }

        val r = result
        if (r == null) {
            Text(L.t("Planning..."))
        } else {
            if (r.needsCalendar) {
                Text(L.t("Allow calendar access on the Today screen to include your events."), style = MaterialTheme.typography.bodySmall)
            }
            val shown = r.plan.blocks
            if (shown.none { it.kind != BlockKind.WIND_DOWN }) {
                Text(L.t("Nothing planned yet. Add tasks or events."))
            }
            shown.forEach { b ->
                val suggested = !b.fixed
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (suggested) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(clock(b.startMin) + " - " + clock(b.endMin), style = MaterialTheme.typography.titleSmall, modifier = Modifier.widthIn(min = 110.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (b.kind == BlockKind.WIND_DOWN) L.t("Wind down") else b.title, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                when {
                                    suggested -> L.t("Suggested")
                                    b.kind == BlockKind.EVENT -> L.t("Event")
                                    b.kind == BlockKind.WORKOUT -> L.t("Workout")
                                    b.kind == BlockKind.WIND_DOWN -> L.t("Bedtime reminder")
                                    else -> L.t("At a set time")
                                },
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
            if (r.anytime.isNotEmpty()) {
                Text(L.t("Anytime habits"), style = MaterialTheme.typography.titleMedium)
                Text(r.anytime.joinToString(", "), style = MaterialTheme.typography.bodyMedium)
            }
            if (r.plan.unscheduled.isNotEmpty()) {
                Text(L.t("Could not fit today"), style = MaterialTheme.typography.titleMedium)
                Text(r.plan.unscheduled.joinToString(", "), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
