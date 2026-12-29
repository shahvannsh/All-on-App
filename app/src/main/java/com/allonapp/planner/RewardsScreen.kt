package com.allonapp.planner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun RewardsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<XpState?>(null) }
    LaunchedEffect(Unit) { state = Gamification.refresh(context) }
    val s = state
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (s == null) { Text("Loading..."); return@Column }
        val scheme = MaterialTheme.colorScheme
        Tile(Modifier.fillMaxWidth(), scheme.primaryContainer, scheme.onPrimaryContainer, "\uD83C\uDFC6", "Level", onClick = null) {
            val c = scheme.onPrimaryContainer
            Row(verticalAlignment = Alignment.Bottom) {
                CountUpText(s.level, MaterialTheme.typography.displaySmall, c)
                Text("  ${s.title}", style = MaterialTheme.typography.titleMedium, color = c, modifier = Modifier.padding(bottom = 6.dp))
            }
            TileBar(s.xpInLevel.toFloat() / s.levelSpan, c, c.copy(alpha = 0.2f))
            Text("${s.xpInLevel} / ${s.levelSpan} XP to level ${s.level + 1}  \u00b7  ${s.xp} XP total", style = MaterialTheme.typography.bodySmall, color = c.copy(alpha = 0.85f))
        }
        Text(L.t("How to earn XP: tasks +10, habit check-ins +8, workout days +30, study minutes, exam topics +10."), style = MaterialTheme.typography.bodySmall, color = scheme.outline)

        LevelRoadmap(s.level, Gamification.focusArea(context))

        Text("Badges  ${s.badges.count { it.unlocked }}/${s.badges.size}", style = MaterialTheme.typography.titleMedium)
        s.badges.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { b ->
                    Tile(
                        Modifier.weight(1f),
                        if (b.unlocked) scheme.secondaryContainer else scheme.surfaceVariant,
                        if (b.unlocked) scheme.onSecondaryContainer else scheme.outline,
                        if (b.unlocked) b.emoji else "\uD83D\uDD12", b.title, onClick = null
                    ) {
                        Text(b.hint, style = MaterialTheme.typography.bodySmall,
                            color = if (b.unlocked) scheme.onSecondaryContainer else scheme.outline,
                            fontWeight = if (b.unlocked) FontWeight.Medium else FontWeight.Normal)
                    }
                }
                if (row.size == 1) androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            }
        }

        Button(onClick = { scope.launch { ShareCard.share(context) } }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Share my week")) }
        Text(L.t("Shares one picture with totals only (workout days, habit rate, study hours, streak, level). Nothing else leaves your phone."), style = MaterialTheme.typography.bodySmall, color = scheme.outline)
    }
}
