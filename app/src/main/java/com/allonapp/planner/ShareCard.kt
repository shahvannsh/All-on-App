package com.allonapp.planner

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Draws a 1080x1350 summary of your week and opens the system share sheet. Only totals are shared, only when you tap Share. */
object ShareCard {
    suspend fun share(context: Context) {
        val app = context.applicationContext
        val file = withContext(Dispatchers.IO) { render(app) }
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "My week with All on App")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share my week").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private suspend fun render(app: Context): File {
        val review = buildWeekReview(app)
        val xp = Gamification.refresh(app)
        val study = StudyLog.weekMinutes(StudyLog.all(app))
        val bold = ResourcesCompat.getFont(app, R.font.poppins_bold) ?: Typeface.DEFAULT_BOLD
        val medium = ResourcesCompat.getFont(app, R.font.poppins_medium) ?: Typeface.DEFAULT

        val w = 1080; val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val bg = Paint().apply { shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), Color.parseColor("#4A3AD2"), Color.parseColor("#10102A"), Shader.TileMode.CLAMP) }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)

        fun text(s: String, x: Float, y: Float, size: Float, color: Int, face: Typeface, align: Paint.Align = Paint.Align.LEFT) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; textSize = size; typeface = face; textAlign = align }
            c.drawText(s, x, y, p)
        }
        val fmt = SimpleDateFormat("d MMM", Locale.getDefault())
        val now = Date(); val start = Date(System.currentTimeMillis() - 6 * 86_400_000L)
        text("AUTOPILOT", 80f, 120f, 34f, Color.parseColor("#FFB300"), bold)
        text("My week", 80f, 230f, 110f, Color.WHITE, bold)
        text(fmt.format(start) + " - " + fmt.format(now), 80f, 295f, 44f, Color.parseColor("#C9C6F5"), medium)

        data class Stat(val value: String, val label: String)
        val stats = listOf(
            Stat(review.workoutDays.toString(), "workout days"),
            Stat("${review.habitRate}%", "habits done"),
            Stat("%.1f".format(study / 60f), "hours studied"),
            Stat(xp.bestStreak.toString(), "day best streak")
        )
        val box = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(40, 255, 255, 255) }
        stats.forEachIndexed { i, s ->
            val col = i % 2; val row = i / 2
            val left = 80f + col * 470f; val top = 380f + row * 330f
            c.drawRoundRect(RectF(left, top, left + 440f, top + 290f), 48f, 48f, box)
            text(s.value, left + 40f, top + 150f, 120f, Color.WHITE, bold)
            text(s.label, left + 40f, top + 220f, 42f, Color.parseColor("#C9C6F5"), medium)
        }

        text("Level ${xp.level} - ${xp.title}", 80f, 1130f, 56f, Color.WHITE, bold)
        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(60, 255, 255, 255) }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFB300") }
        c.drawRoundRect(RectF(80f, 1160f, 1000f, 1190f), 15f, 15f, track)
        val frac = (xp.xpInLevel.toFloat() / xp.levelSpan).coerceIn(0f, 1f)
        c.drawRoundRect(RectF(80f, 1160f, 80f + 920f * frac, 1190f), 15f, 15f, fill)
        text("Plan  -  Workouts  -  Habits  -  Study", 80f, 1280f, 36f, Color.parseColor("#C9C6F5"), medium)

        val dir = File(app.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "autopilot_week.png")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }
}
