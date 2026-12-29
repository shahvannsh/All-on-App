package com.allonapp.planner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun FlashcardsScreen() {
    val context = LocalContext.current
    var decks by remember { mutableStateOf(Flash.decks(context)) }
    var cards by remember { mutableStateOf(Flash.all(context)) }
    var reviewing by remember { mutableStateOf(false) }
    var reviewDeck by remember { mutableStateOf<String?>(null) }
    fun refresh() { decks = Flash.decks(context); cards = Flash.all(context) }

    LaunchedEffect(Unit) {
        if (FlashRequest.autoStart) {
            reviewDeck = FlashRequest.deck; reviewing = true
            FlashRequest.autoStart = false; FlashRequest.deck = null
        }
    }

    if (reviewing) {
        ReviewSession(deck = reviewDeck, onExit = { reviewing = false; refresh() })
        return
    }

    val haptic = rememberHaptic()
    var newDeck by remember { mutableStateOf("") }
    var openDeck by remember { mutableStateOf<String?>(null) }
    var bulk by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    val today = todayEpochDay()
    val totalDue = cards.count { it.due <= today }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Flashcards", style = MaterialTheme.typography.headlineSmall)
                Text("Spaced repetition: cards you know come back later, cards you miss come back soon. Add cards as \"question :: answer\", one per line. Tip: ask Saathi to \"make flashcards about photosynthesis\" (needs an AI key).", style = MaterialTheme.typography.bodySmall)
                if (totalDue > 0) Button(onClick = { haptic(); reviewDeck = null; reviewing = true }, modifier = Modifier.fillMaxWidth()) { Text("Review $totalDue due cards") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(newDeck, { newDeck = it.take(40) }, label = { Text("New deck (e.g. Biology)") }, singleLine = true, modifier = Modifier.weight(1f))
                    Button(enabled = newDeck.isNotBlank(), onClick = { Flash.createDeck(context, newDeck); openDeck = newDeck.trim(); newDeck = ""; refresh() }) { Text("Create") }
                }
            }
        }
        if (decks.isEmpty()) item { EmptyState("\uD83C\uDCCF", "No decks yet", "Create a deck above, then paste your notes as question :: answer lines.") }
        items(decks, key = { it }) { deck ->
            val inDeck = cards.filter { it.deck == deck }
            val due = inDeck.count { it.due <= today }
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(deck, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${inDeck.size} cards \u00b7 $due due", style = MaterialTheme.typography.bodyMedium, color = if (due > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = due > 0, onClick = { haptic(); reviewDeck = deck; reviewing = true }) { Text("Review") }
                        OutlinedButton(onClick = { openDeck = if (openDeck == deck) null else deck; msg = "" }) { Text(if (openDeck == deck) "Close" else "Add cards") }
                        OutlinedButton(onClick = { Flash.deleteDeck(context, deck); refresh() }) { Text("Delete") }
                    }
                    if (openDeck == deck) {
                        OutlinedTextField(bulk, { bulk = it }, label = { Text("question :: answer (one per line)") }, minLines = 4, modifier = Modifier.fillMaxWidth())
                        Button(enabled = bulk.isNotBlank(), onClick = {
                            val (added, skipped) = Flash.addFromText(context, deck, bulk)
                            msg = "Added $added" + if (skipped > 0) ", skipped $skipped lines without ::" else ""
                            if (added > 0) bulk = ""
                            refresh()
                        }) { Text("Add") }
                        if (msg.isNotBlank()) Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewSession(deck: String?, onExit: () -> Unit) {
    val context = LocalContext.current
    val haptic = rememberHaptic()
    val queue = remember { mutableStateListOf<Flashcard>().apply { addAll(Flash.due(context, deck).shuffled().take(30)) } }
    val total = remember { queue.size }
    var done by remember { mutableIntStateOf(0) }
    var showBack by remember { mutableStateOf(false) }

    if (queue.isEmpty()) {
        LaunchedEffect(Unit) { if (total > 0) Confetti.fire() }
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (total > 0) "Session complete" else "No cards due", style = MaterialTheme.typography.headlineSmall)
            Text(if (total > 0) "$total cards reviewed. They'll come back when you're due to forget them." else "You're all caught up. Check back tomorrow.", textAlign = TextAlign.Center)
            Button(onClick = onExit) { Text("Back to decks") }
        }
        return
    }

    val card = queue[0]
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(card.deck, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.outline)
            Text("${done + 1} of $total", style = MaterialTheme.typography.labelLarge)
        }
        TileBar(done.toFloat() / total, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        Card(
            Modifier.fillMaxWidth().weight(1f),
            colors = CardDefaults.cardColors(containerColor = if (showBack) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(card.front, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                if (showBack) Text(card.back, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        if (!showBack) {
            Button(onClick = { haptic(); showBack = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Show answer") }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Rating.AGAIN to "Again", Rating.HARD to "Hard", Rating.GOOD to "Good", Rating.EASY to "Easy").forEach { (r, label) ->
                    val d = Sm2.preview(card, r)
                    val hint = if (d == 0) "now" else "${d}d"
                    val go = {
                        haptic()
                        val updated = Flash.rate(context, card.id, r)
                        queue.removeAt(0)
                        if (r == Rating.AGAIN && updated != null) queue.add(updated) else done++
                        showBack = false
                    }
                    val mod = Modifier.weight(1f).heightIn(min = 56.dp)
                    if (r == Rating.GOOD || r == Rating.EASY) Button(onClick = go, modifier = mod, contentPadding = PaddingValues(4.dp)) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(label); Text(hint, style = MaterialTheme.typography.labelSmall) } }
                    else OutlinedButton(onClick = go, modifier = mod, contentPadding = PaddingValues(4.dp)) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(label); Text(hint, style = MaterialTheme.typography.labelSmall) } }
                }
            }
        }
    }
}
