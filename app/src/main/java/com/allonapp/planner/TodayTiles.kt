package com.allonapp.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun TodayHero(title: String, date: String, subtitle: String, fraction: Float) {
    val scheme = MaterialTheme.colorScheme
    val f = animatedFraction(fraction)
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(scheme.primaryContainer)
            .border(1.dp, glassEdge(), RoundedCornerShape(16.dp))
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(date, style = MaterialTheme.typography.labelMedium, color = scheme.onPrimaryContainer.copy(alpha = 0.75f))
            Text(title, style = MaterialTheme.typography.headlineSmall, color = scheme.onPrimaryContainer)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onPrimaryContainer.copy(alpha = 0.85f))
        }
        Box(Modifier.size(68.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(progress = { 1f }, modifier = Modifier.size(68.dp), strokeWidth = 7.dp, color = scheme.onPrimaryContainer.copy(alpha = 0.12f))
            CircularProgressIndicator(progress = { f }, modifier = Modifier.size(68.dp), strokeWidth = 7.dp, color = scheme.primary, trackColor = Color.Transparent)
            Text("${(f * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = scheme.onPrimaryContainer)
        }
    }
}

@Composable
fun Tile(
    modifier: Modifier,
    container: Color,
    content: Color,
    icon: String,
    title: String,
    onClick: (() -> Unit)?,
    body: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(container)
            .border(1.dp, glassEdge(), RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.bouncyClickable(onClick) else Modifier)
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = content)
            }
            body()
        }
    }
}

@Composable
fun TileBar(fraction: Float, color: Color, track: Color) {
    val animated = animatedFraction(fraction)
    LinearProgressIndicator(
        progress = { animated },
        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
        color = color, trackColor = track
    )
}

@Composable
fun SmallPill(text: String, color: Color, onClick: () -> Unit) {
    Text(
        text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = color,
        maxLines = 1, overflow = TextOverflow.Clip,
        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.15f)).bouncyClickable(onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

@Composable
fun Gap(h: Int) = Spacer(Modifier.height(h.dp))
