package com.allonapp.planner

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Opens the user's Spotify playlist (or a workout search) in the Spotify app or web player. The app itself shares nothing with Spotify. */
object WorkoutMusic {
    private const val DEFAULT_LINK = "https://open.spotify.com/search/workout%20music"
    private fun prefs(c: Context) = c.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)

    fun link(c: Context): String = prefs(c).getString("study_music_link", "") ?: ""

    /** Only Spotify links are accepted, so the app never opens arbitrary addresses from this field. */
    fun isValid(v: String): Boolean {
        val t = v.trim()
        return t.isEmpty() || t.startsWith("https://open.spotify.com/") || t.startsWith("spotify:")
    }

    fun setLink(c: Context, v: String) { prefs(c).edit().putString("study_music_link", v.trim()).apply() }

    fun open(c: Context): Boolean {
        // A restored backup could carry any text here, so check again at the moment of use.
        val saved = link(c).trim()
        val target = if (saved.isNotEmpty() && isValid(saved)) saved else DEFAULT_LINK
        return runCatching {
            c.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }
}

@Composable
fun WorkoutMusicCard() {
    val context = LocalContext.current
    var editing by remember { mutableStateOf(false) }
    var field by remember { mutableStateOf(WorkoutMusic.link(context)) }
    var msg by remember { mutableStateOf("") }
    var hasLink by remember { mutableStateOf(WorkoutMusic.link(context).isNotBlank()) }

    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(L.t("Workout music"), style = MaterialTheme.typography.titleMedium)
            Text(
                if (hasLink) "Opens your playlist in Spotify." else "Opens Spotify workout music. Set your own playlist to open it directly.",
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { if (!WorkoutMusic.open(context)) msg = "Could not open Spotify or a browser." }) { Text(L.t("Open Spotify")) }
                OutlinedButton(onClick = { editing = !editing }) { Text(if (hasLink) "Change playlist" else "Set my playlist") }
            }
            if (editing) {
                OutlinedTextField(
                    value = field,
                    onValueChange = { field = it; msg = "" },
                    label = { Text(L.t("Spotify playlist link")) },
                    placeholder = { Text("https://open.spotify.com/playlist/...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        if (WorkoutMusic.isValid(field)) {
                            WorkoutMusic.setLink(context, field); hasLink = field.isNotBlank(); editing = false
                            msg = if (hasLink) "Playlist saved" else "Playlist cleared"
                        } else msg = "Paste a link from open.spotify.com (Spotify: Share > Copy link)"
                    }) { Text("Save") }
                    OutlinedButton(onClick = { field = ""; WorkoutMusic.setLink(context, ""); hasLink = false; editing = false; msg = "Playlist cleared" }) { Text("Clear") }
                }
            }
            if (msg.isNotBlank()) Text(msg, style = MaterialTheme.typography.bodySmall)
        }
    }
}
