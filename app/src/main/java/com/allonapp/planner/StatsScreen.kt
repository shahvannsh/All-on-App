package com.allonapp.planner

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val WEEK = 7L * 24 * 60 * 60 * 1000

@Composable
private fun BarChart(values: List<Int>, modifier: Modifier = Modifier) {
    val bar = MaterialTheme.colorScheme.primary
    val dim = MaterialTheme.colorScheme.secondaryContainer
    Canvas(modifier.fillMaxWidth().height(120.dp).semantics { contentDescription = "Sets per week for the last 8 weeks: " + values.joinToString(", ") }) {
        val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
        val slot = size.width / values.size
        val bw = slot * 0.6f
        values.forEachIndexed { i, v ->
            val h = size.height * v / max
            val x = i * slot + (slot - bw) / 2
            drawRoundRect(dim, Offset(x, 0f), Size(bw, size.height), CornerRadius(8f))
            if (v > 0) drawRoundRect(bar, Offset(x, size.height - h), Size(bw, h), CornerRadius(8f))
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun StatsScreen(vm: WorkoutViewModel = viewModel()) {
    val context = LocalContext.current
    val entries by vm.entries.collectAsState()
    val now = System.currentTimeMillis()
    val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val month = entries.filter { it.createdAt >= now - 30L * 24 * 60 * 60 * 1000 }
    val sessions = month.map { dayFmt.format(Date(it.createdAt)) }.distinct().size
    val sets = month.sumOf { it.sets }
    val kcal = month.sumOf { estimateCalories(it.sets, UserProfile.getBodyWeightKg(context)) }.roundToInt()
    val weekly = (7 downTo 0).map { w ->
        entries.filter { val age = now - it.createdAt; age >= w * WEEK && age < (w + 1) * WEEK }.sumOf { it.sets }
    }
    val prs = entries.filter { it.weightKg > 0 }.groupBy { it.exercise.lowercase() }
        .map { (_, l) -> l.maxByOrNull { it.weightKg }!! }
        .sortedByDescending { it.weightKg }.take(6)
    var weightLog by remember { mutableStateOf(WeightLog.all(context)) }
    var weightInput by remember { mutableStateOf("") }
    val charted = entries.groupBy { it.exercise.lowercase() }
        .filter { (_, l) -> l.count { it.weightKg > 0 } >= 2 }
        .entries.sortedByDescending { it.value.size }.take(3)

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(L.t("Body weight"), style = MaterialTheme.typography.titleMedium)
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (weightLog.isEmpty()) {
                    Text(L.t("No entries yet. Log your weight to track the trend."), style = MaterialTheme.typography.bodySmall)
                } else {
                    val lastW = weightLog.last().second
                    val diff = lastW - weightLog.first().second
                    Text("%.1f kg".format(lastW), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    if (weightLog.size > 1) Text("%+.1f kg since first entry".format(diff), style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = weightInput,
                        onValueChange = { weightInput = it.filter { c -> c.isDigit() || c == '.' }.take(6) },
                        label = { Text(L.t("Today's weight (kg)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        weightInput.toDoubleOrNull()?.let {
                            WeightLog.add(context, it)
                            weightLog = WeightLog.all(context)
                            weightInput = ""
                        }
                    }) { Text(L.t("Log")) }
                }
            }
        }
        if (weightLog.size >= 2) run {
            val recent = weightLog.takeLast(12)
            val dFmt = SimpleDateFormat("d MMM", Locale.getDefault())
            ExerciseProgressChart(exercise = "Body weight", points = recent.map { it.second }, labels = recent.map { dFmt.format(Date(it.first * 86_400_000L)) })
        }

        if (entries.isEmpty()) {
            EmptyState("\uD83D\uDCC8", "No workouts yet", "Log a workout and your charts and records show up here.")
            return@Column
        }
        Text(L.t("Last 30 days"), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard("Sessions", sessions.toString(), Modifier.weight(1f))
            StatCard("Sets", sets.toString(), Modifier.weight(1f))
            StatCard("kcal (est.)", kcal.toString(), Modifier.weight(1f))
        }

        Text(L.t("Sets per week"), style = MaterialTheme.typography.titleMedium)
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BarChart(weekly)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(L.t("8 weeks ago"), style = MaterialTheme.typography.labelSmall)
                    Text(L.t("This week"), style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        if (prs.isNotEmpty()) {
            Text(L.t("Personal records"), style = MaterialTheme.typography.titleMedium)
            prs.forEach { e ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(e.exercise, fontWeight = FontWeight.SemiBold)
                            Text(SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(e.createdAt)), style = MaterialTheme.typography.bodySmall)
                        }
                        Text("PR ${e.weightKg} kg", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        charted.forEach { (_, list) ->
            val recent = list.sortedBy { it.createdAt }.takeLast(8)
            val dFmt = SimpleDateFormat("d MMM", Locale.getDefault())
            ExerciseProgressChart(exercise = list.first().exercise, points = recent.map { it.weightKg }, labels = recent.map { dFmt.format(Date(it.createdAt)) })
        }

        BannerAd()
    }
}
