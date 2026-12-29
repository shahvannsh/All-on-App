package com.allonapp.planner

import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale

@Composable
fun FactCheckerScreen(vm: FactCheckerViewModel = viewModel()) {
    val context = LocalContext.current
    val messages by vm.messages.collectAsState()
    val settings by vm.settings.collectAsState()
    val sending by vm.sending.collectAsState()
    val error by vm.error.collectAsState()
    var input by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var keyField by remember { mutableStateOf(settings.nvidiaKey) }
    var modelField by remember { mutableStateOf(settings.nvidiaModel) }
    val listState = rememberLazyListState()

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val text = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (text != null) input = text
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.provider == FactProviderType.WIKIPEDIA,
                    onClick = { vm.setProvider(FactProviderType.WIKIPEDIA) },
                    label = { Text(L.t("Wikipedia")) }
                )
                FilterChip(
                    selected = settings.provider == FactProviderType.NVIDIA,
                    onClick = { vm.setProvider(FactProviderType.NVIDIA) },
                    label = { Text("NVIDIA AI") }
                )
            }
            TextButton(onClick = { showSettings = !showSettings }) { Text(if (showSettings) "Hide" else "Setup") }
        }

        if (showSettings) {
            Spacer(Modifier.height(8.dp))
            when (settings.provider) {
                FactProviderType.WIKIPEDIA -> Text(L.t("Free, no key, pulls article summaries from Wikipedia."),
                    style = MaterialTheme.typography.bodySmall
                )
                FactProviderType.NVIDIA -> {
                    OutlinedTextField(
                        value = keyField,
                        onValueChange = { keyField = it },
                        label = { Text("NVIDIA API key") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = modelField,
                        onValueChange = { modelField = it },
                        label = { Text("Model") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = {
                        vm.saveNvidia(keyField.trim(), modelField.trim())
                        showSettings = false
                    }, enabled = keyField.isNotBlank() && modelField.isNotBlank()) { Text(L.t("Save")) }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Real reasoning, not just lookups - uses your own NVIDIA NIM quota, " +
                            "so usage limits depend on your account there, not this app.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (messages.isEmpty()) {
            Text(
                if (settings.provider == FactProviderType.WIKIPEDIA)
                    "Ask about a topic, e.g. \"tell me about the Eiffel Tower\" or just \"black holes\"."
                else
                    "Ask anything - this is a full AI model, not just lookups.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            val suggestions = listOf("Black holes", "The Roman Empire", "Photosynthesis", "World War II")
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                suggestions.take(2).forEach { s ->
                    FilterChip(selected = false, onClick = { input = s }, label = { Text(s) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                suggestions.drop(2).forEach { s ->
                    FilterChip(selected = false, onClick = { input = s }, label = { Text(s) })
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages, key = { it.id }) { m ->
                val isUser = m.role == "user"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                ) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isUser) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Text(m.content, modifier = Modifier.padding(10.dp))
                    }
                }
            }
            if (sending) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                        CircularProgressIndicator(modifier = Modifier.padding(8.dp))
                    }
                }
            }
        }

        if (error != null) {
            Text(error ?: "", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
        }

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            TextButton(onClick = {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                }
                try {
                    voiceLauncher.launch(intent)
                } catch (e: Exception) {
                    Toast.makeText(context, "No voice recognizer app found", Toast.LENGTH_SHORT).show()
                }
            }) { androidx.compose.material3.Icon(AppIcons.Mic, contentDescription = "Voice input") }
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text(L.t("Ask about a topic")) },
                singleLine = true
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { vm.ask(input); input = "" },
                enabled = !sending && input.isNotBlank()
            ) { Text(L.t("Ask")) }
        }
    }
}
