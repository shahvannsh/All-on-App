package com.allonapp.planner

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.cos
import kotlin.math.sin

enum class Tier(val label: String, val light: Long, val dark: Long) {
    BRONZE("Bronze", 0xFFEBB27A, 0xFF9C5A24),
    SILVER("Silver", 0xFFF1F4F9, 0xFF98A4B5),
    GOLD("Gold", 0xFFFFE680, 0xFFE0A100),
    PLATINUM("Platinum", 0xFFB5F5EA, 0xFF22AE9B),
    DIAMOND("Diamond", 0xFFBFE4FF, 0xFF6A5FE6)
}

data class PersonalStats(
    val workoutDays: Int, val workouts: Int, val tasksDone: Int, val studyMin: Int,
    val habitLogs: Int, val bestStreak: Int, val cards: Int
)

data class LevelUp(
    val level: Int, val tier: Tier, val title: String, val headline: String,
    val story: String, val rewards: List<String>, val challenge: String
)

/** Carries a pending level-up from the XP calculation to the celebration overlay. */
object LevelUpBus {
    val pending = MutableStateFlow<LevelUp?>(null)
}

object LevelRewards {
    private val freezeLevels = setOf(2, 4, 6, 8, 10, 15, 20, 25, 30)

    fun tier(level: Int): Tier = when {
        level < 5 -> Tier.BRONZE; level < 10 -> Tier.SILVER; level < 15 -> Tier.GOLD; level < 20 -> Tier.PLATINUM; else -> Tier.DIAMOND
    }

    fun freezeFor(level: Int): Int = if (level in freezeLevels) 1 else 0

    fun rank(level: Int): String = when {
        level <= 2 -> "Rookie"; level <= 4 -> "Starter"; level <= 7 -> "Regular"
        level <= 11 -> "Pro"; level <= 17 -> "Elite"; else -> "Legend"
    }

    /** The area the user is strongest in, based on their own activity ("" when there is no data yet). */
    fun focus(st: PersonalStats): String {
        val scores = listOf(
            "Iron" to st.workoutDays * 30 + st.workouts * 5,
            "Scholar" to (st.studyMin * 0.8).toInt() + st.cards,
            "Streaker" to st.habitLogs * 8,
            "Finisher" to st.tasksDone * 10
        )
        val best = scores.maxByOrNull { it.second } ?: return ""
        return if (best.second <= 0) "" else best.first
    }

    fun personalTitle(level: Int, focus: String): String = if (focus.isBlank()) rank(level) else "$focus ${rank(level)}"

    fun rewardLines(level: Int, focus: String): List<String> {
        val out = mutableListOf("${tier(level).label} medal", "Title: " + personalTitle(level, focus))
        if (freezeFor(level) > 0) out.add("+1 streak freeze")
        return out
    }

    private fun hoursText(min: Int): String = if (min >= 60) "${min / 60}h ${min % 60}m of study" else "$min min of study"

    fun story(st: PersonalStats): String {
        val parts = listOf(
            (st.workoutDays * 30) to (if (st.workoutDays > 0) "${st.workoutDays} workout day${if (st.workoutDays == 1) "" else "s"}" else ""),
            (st.tasksDone * 10) to (if (st.tasksDone > 0) "${st.tasksDone} task${if (st.tasksDone == 1) "" else "s"} finished" else ""),
            st.habitLogs * 8 to (if (st.habitLogs > 0) "${st.habitLogs} habit check-ins" else ""),
            (st.studyMin * 0.8).toInt() to (if (st.studyMin >= 15) hoursText(st.studyMin) else ""),
            (st.bestStreak * 6) to (if (st.bestStreak >= 3) "a ${st.bestStreak}-day streak" else ""),
            st.cards to (if (st.cards > 0) "${st.cards} flashcards reviewed" else "")
        ).filter { it.second.isNotBlank() }.sortedByDescending { it.first }.take(3).map { it.second }
        return when (parts.size) {
            0 -> "Every task, habit and workout adds XP. Keep going!"
            1 -> "You earned it with ${parts[0]}."
            2 -> "You earned it with ${parts[0]} and ${parts[1]}."
            else -> "You earned it with ${parts[0]}, ${parts[1]} and ${parts[2]}."
        }
    }

    fun challenge(goal: String, focus: String): String = when (focus) {
        "Scholar" -> "This week: finish 3 focus sessions and review your flashcards every day."
        "Finisher" -> "This week: clear your task list to zero on 3 different days."
        "Streaker" -> "This week: check off every habit for 5 days in a row."
        else -> when (goal) {
            "muscle" -> "This week: add one set to your main lifts and log every session."
            "strength" -> "This week: beat one of your personal records by 1 to 2 kg."
            "fat_loss" -> "This week: hit your water goal on 5 days and add one 20-minute walk."
            "endurance" -> "This week: add 5 minutes to your longest cardio session."
            else -> "This week: complete 3 workouts and keep every habit streak alive."
        }
    }

    fun build(level: Int, from: Int, name: String, goal: String, st: PersonalStats): LevelUp {
        val focus = focus(st)
        val rewards = rewardLines(level, focus).toMutableList()
        var freezes = 0
        for (l in (from + 1)..level) freezes += freezeFor(l)
        if (freezes > 1) { rewards.removeAll { it == "+1 streak freeze" }; rewards.add("+$freezes streak freezes") }
        val headline = if (name.isBlank()) "You reached level $level!" else "${name.trim()}, you reached level $level!"
        return LevelUp(level, tier(level), personalTitle(level, focus), headline, story(st), rewards, challenge(goal, focus))
    }
}

/** Round medal: scalloped edge, tier gradient, inner ring and the level number. */
@Composable
fun Medal(level: Int, size: Dp, modifier: Modifier = Modifier, locked: Boolean = false) {
    val tier = LevelRewards.tier(level)
    val light = if (locked) Color(0xFFB9C0BA) else Color(tier.light)
    val dark = if (locked) Color(0xFF7D857F) else Color(tier.dark)
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val r = this.size.minDimension / 2f
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            val teeth = 18
            val path = Path()
            for (i in 0 until teeth * 2) {
                val rad = if (i % 2 == 0) r else r * 0.9f
                val a = Math.PI * i / teeth
                val x = c.x + rad * cos(a).toFloat()
                val y = c.y + rad * sin(a).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, Brush.linearGradient(listOf(light, dark), Offset(0f, 0f), Offset(this.size.width, this.size.height)))
            drawCircle(Brush.linearGradient(listOf(dark, light), Offset(0f, 0f), Offset(this.size.width, this.size.height)), radius = r * 0.72f, center = c)
            drawCircle(Color.White.copy(alpha = 0.55f), radius = r * 0.72f, center = c, style = Stroke(width = r * 0.05f))
        }
        Text(
            "$level", fontSize = (size.value * 0.36f).sp, fontWeight = FontWeight.Black,
            color = if (locked) Color(0xFF4A524C) else Color(0xFF1A1205)
        )
    }
}

/** Shows the celebration whenever the XP calculation reports a new level. Lives above the whole app. */
@Composable
fun LevelUpHost() {
    val up by LevelUpBus.pending.collectAsState()
    val context = LocalContext.current
    up?.let { u ->
        LevelUpOverlay(u, onClose = {
            Gamification.markCelebrated(context, u.level)
            LevelUpBus.pending.value = null
        })
    }
}

@Composable
private fun LevelUpOverlay(u: LevelUp, onClose: () -> Unit) {
    val context = LocalContext.current
    val haptic = rememberHaptic()
    val scale = remember { Animatable(0.15f) }
    val fade = remember { Animatable(0f) }
    val spin by rememberInfiniteTransition(label = "rays").animateFloat(0f, 360f, infiniteRepeatable(tween(24000, easing = LinearEasing)), label = "rot")
    LaunchedEffect(Unit) {
        haptic()
        Confetti.fire()
        fade.animateTo(1f, tween(400))
        scale.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessLow))
    }
    BackHandler { onClose() }
    val tierLight = Color(u.tier.light)

    Surface(color = Color(0xE60B0F0D), modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            Canvas(Modifier.fillMaxSize().alpha(fade.value)) {
                val c = Offset(size.width / 2f, size.height * 0.27f)
                val len = size.maxDimension
                rotate(spin, c) {
                    val rays = 20
                    for (i in 0 until rays) {
                        val a0 = Math.PI * 2 * i / rays
                        val a1 = a0 + Math.PI * 2 / rays / 2
                        val p = Path()
                        p.moveTo(c.x, c.y)
                        p.lineTo(c.x + len * cos(a0).toFloat(), c.y + len * sin(a0).toFloat())
                        p.lineTo(c.x + len * cos(a1).toFloat(), c.y + len * sin(a1).toFloat())
                        p.close()
                        drawPath(p, tierLight.copy(alpha = 0.10f))
                    }
                }
                drawCircle(Brush.radialGradient(listOf(tierLight.copy(alpha = 0.35f), Color.Transparent), c, size.width * 0.55f), radius = size.width * 0.55f, center = c)
            }
            Column(
                Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(24.dp))
                Text(L.t("LEVEL UP"), color = tierLight, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp, modifier = Modifier.alpha(fade.value))
                Spacer(Modifier.height(16.dp))
                Medal(u.level, 190.dp, Modifier.scale(scale.value).alpha(fade.value))
                Spacer(Modifier.height(16.dp))
                Text(u.title, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(u.tier.label + " tier", color = tierLight, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(14.dp))
                Text(u.headline, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text(u.story, color = Color(0xFFD7DED9), fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 420.dp))
                Spacer(Modifier.height(18.dp))
                Card(
                    Modifier.fillMaxWidth().widthIn(max = 420.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1B231F), contentColor = Color.White)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(L.t("Rewards unlocked"), color = tierLight, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        u.rewards.forEach { Text("\u2713  $it", fontSize = 16.sp) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Card(
                    Modifier.fillMaxWidth().widthIn(max = 420.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF14302A), contentColor = Color.White)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(L.t("Your next challenge"), color = Color(0xFF3DDBA7), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(u.challenge, fontSize = 16.sp)
                    }
                }
                Spacer(Modifier.height(20.dp))
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp)) { Text(L.t("Awesome!")) }
                OutlinedButton(
                    onClick = {
                        val text = "I just reached level ${u.level} (${u.title}) in All on App!"
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                        runCatching { context.startActivity(Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    },
                    modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp).padding(top = 8.dp)
                ) { Text(L.t("Share")) }
                Spacer(Modifier.height(24.dp))
            }
            ConfettiOverlay()
        }
    }
}

/** Roadmap of level rewards for the Rewards screen: what you have unlocked and what is coming. */
@Composable
fun LevelRoadmap(current: Int, focus: String) {
    val scheme = MaterialTheme.colorScheme
    Text(L.t("Level rewards"), style = MaterialTheme.typography.titleMedium)
    val last = current + 5
    for (lv in 2..last) {
        val locked = lv > current
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = if (locked) scheme.surfaceVariant else scheme.secondaryContainer)
        ) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Medal(lv, 52.dp, locked = locked)
                Column(Modifier.weight(1f)) {
                    Text("Level $lv \u00b7 " + LevelRewards.personalTitle(lv, focus), style = MaterialTheme.typography.titleSmall)
                    Text(
                        LevelRewards.rewardLines(lv, focus).drop(1).joinToString(" \u00b7 ") + if (locked) "" else "  (unlocked)",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
