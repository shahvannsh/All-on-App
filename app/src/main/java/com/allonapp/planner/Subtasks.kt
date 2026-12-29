package com.allonapp.planner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

/** Checklist under a task: tick, remove, or add steps ("+ Subtask"). */
@Composable
fun SubtaskBlock(
    parent: Todo,
    kids: List<Todo>,
    onToggle: (Todo) -> Unit,
    onDelete: (Todo) -> Unit,
    onAdd: (String) -> Unit
) {
    var adding by remember(parent.id) { mutableStateOf(false) }
    var text by remember(parent.id) { mutableStateOf("") }
    val haptic = rememberHaptic()
    Column(Modifier.fillMaxWidth().padding(start = 32.dp, top = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        kids.forEach { k ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AnimatedCheck(checked = k.done, onCheckedChange = { haptic(); onToggle(k) }, size = 22.dp)
                Text(
                    k.title, modifier = Modifier.weight(1f).padding(start = 2.dp), style = MaterialTheme.typography.bodyMedium,
                    textDecoration = if (k.done) TextDecoration.LineThrough else null,
                    color = if (k.done) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface
                )
                TextButton(onClick = { onDelete(k) }) { Text("Remove", style = MaterialTheme.typography.labelSmall) }
            }
        }
        if (adding) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(text, { text = it.take(80) }, label = { Text("Subtask") }, singleLine = true, modifier = Modifier.weight(1f))
                TextButton(enabled = text.isNotBlank(), onClick = { onAdd(text.trim()); text = "" }) { Text("Add") }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (kids.isNotEmpty()) Text("${kids.count { it.done }}/${kids.size} subtasks", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
            TextButton(onClick = { adding = !adding }) { Text(if (adding) "Close" else "+ Subtask", style = MaterialTheme.typography.labelMedium) }
        }
    }
}
