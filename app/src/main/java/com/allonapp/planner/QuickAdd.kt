package com.allonapp.planner

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import org.json.JSONObject

/** The "+" button: add a task, habit, water or weight in two taps from any main screen. */
@Composable
fun QuickAddDialog(startTab: Int = 0, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic()
    var tab by remember { mutableIntStateOf(startTab) }
    var text by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(28.dp)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(L.t("Quick add"), style = MaterialTheme.typography.titleLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Task", "Habit", "Water", "Weight", "Workout").forEachIndexed { i, label ->
                        val pick = { tab = i; text = ""; msg = "" }
                        if (tab == i) Button(onClick = pick, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)) { Text(label, maxLines = 1) }
                        else OutlinedButton(onClick = pick, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)) { Text(label, maxLines = 1) }
                    }
                }
                when (tab) {
                    0, 1 -> {
                        OutlinedTextField(
                            value = text, onValueChange = { text = it },
                            label = { Text(if (tab == 0) "Task (try: call mom tomorrow 5pm)" else "Habit (try: Read 30 min)") },
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                        Button(enabled = text.isNotBlank(), modifier = Modifier.fillMaxWidth(), onClick = {
                            haptic()
                            val t = text.trim()
                            scope.launch {
                                val action = if (tab == 0) JarvisAction("add_task", JSONObject().put("title", t))
                                else JarvisAction("add_habit", JSONObject().put("name", t))
                                val out = JarvisActions.run(context, action)
                                msg = out.feedback ?: if (tab == 0) "Task added." else "Habit added."
                                text = ""
                            }
                        }) { Text(if (tab == 0) "Add task" else "Add habit") }
                    }
                    2 -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(250, 500).forEach { ml ->
                                Button(onClick = {
                                    haptic()
                                    val total = IntakeLog.addWater(context, ml)
                                    scope.launch { IntakeLog.syncWaterHabit(context, (computeTargets(UserProfile.load(context)).waterL * 1000).toInt()) }
                                    msg = "Water today: $total ml"
                                }, modifier = Modifier.weight(1f)) { Text("+$ml ml") }
                            }
                        }
                    }
                    3 -> {
                        OutlinedTextField(
                            value = text, onValueChange = { text = it.filter { c -> c.isDigit() || c == '.' }.take(6) },
                            label = { Text(L.t("Weight (kg)")) }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
                        )
                        Button(enabled = text.toDoubleOrNull() != null, modifier = Modifier.fillMaxWidth(), onClick = {
                            haptic()
                            WeightLog.add(context, text.toDouble())
                            msg = "Saved."; text = ""
                        }) { Text(L.t("Save weight")) }
                    }
                    else -> ExtraWorkoutForm(onSaved = { msg = it })
                }
                if (msg.isNotBlank()) Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text(L.t("Close")) }
            }
        }
    }
}
