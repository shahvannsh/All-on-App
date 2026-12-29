package com.allonapp.planner

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

/** Build your own exercise (any name, sets, reps or seconds, rest) to put into a routine. */
@Composable
fun CustomExerciseDialog(onDismiss: () -> Unit, onCreate: (PlanItem) -> Unit) {
    var name by remember { mutableStateOf("") }
    var timed by remember { mutableStateOf(false) }
    var sets by remember { mutableStateOf("3") }
    var amount by remember { mutableStateOf("10") }
    var rest by remember { mutableStateOf("60") }
    var cue by remember { mutableStateOf("") }
    fun digits(s: String) = s.filter { it.isDigit() }.take(4)

    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(28.dp)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(L.t("Create my own exercise"), style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(name, { name = it.take(40) }, label = { Text(L.t("Exercise name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!timed) Button(onClick = { timed = false; amount = "10" }) { Text("Reps") } else OutlinedButton(onClick = { timed = false; amount = "10" }) { Text("Reps") }
                    if (timed) Button(onClick = { timed = true; amount = "40" }) { Text(L.t("Timed (seconds)")) } else OutlinedButton(onClick = { timed = true; amount = "40" }) { Text(L.t("Timed (seconds)")) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(sets, { sets = digits(it) }, label = { Text("Sets") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(amount, { amount = digits(it) }, label = { Text(if (timed) "Seconds" else "Reps") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(rest, { rest = digits(it) }, label = { Text(L.t("Rest (s)")) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(cue, { cue = it.take(80) }, label = { Text(L.t("Tip or note (optional)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                val ok = name.isNotBlank() && (sets.toIntOrNull() ?: 0) > 0 && (amount.toIntOrNull() ?: 0) > 0
                Button(enabled = ok, modifier = Modifier.fillMaxWidth(), onClick = {
                    onCreate(PlanItem(name.trim(), sets.toInt(), amount.toInt(), (rest.toIntOrNull() ?: 60).coerceAtLeast(0), timed, "CUSTOM", cue.trim().ifBlank { "Your own exercise" }))
                }) { Text(L.t("Add to my new routine")) }
                OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
            }
        }
    }
}
