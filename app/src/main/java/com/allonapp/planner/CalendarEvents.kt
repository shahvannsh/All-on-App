package com.allonapp.planner

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.util.Calendar

data class CalEvent(val title: String, val begin: Long, val end: Long, val allDay: Boolean)

/** Read-only view of today's device calendar events. Nothing is stored or uploaded. */
object CalendarEvents {
    fun granted(c: Context) =
        ContextCompat.checkSelfPermission(c, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun today(c: Context): List<CalEvent> {
        if (!granted(c)) return emptyList()
        val start = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val end = start + 24 * 60 * 60 * 1000L
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            android.content.ContentUris.appendId(it, start)
            android.content.ContentUris.appendId(it, end)
        }.build()
        val out = mutableListOf<CalEvent>()
        runCatching {
            c.contentResolver.query(
                uri,
                arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY),
                null, null, CalendarContract.Instances.BEGIN + " ASC"
            )?.use { cur ->
                while (cur.moveToNext()) {
                    out.add(CalEvent(cur.getString(0)?.ifBlank { null } ?: "(no title)", cur.getLong(1), cur.getLong(2), cur.getInt(3) == 1))
                }
            }
        }
        return out
    }
}
