package com.allonapp.planner

import android.content.Context
import android.speech.tts.TextToSpeech
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.util.Locale

object Speaker {
    private var tts: TextToSpeech? = null
    private var ready = false
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    /** Speaks regardless of the "speak replies" setting and calls onDone (on the main thread) when finished or if speech is unavailable. */
    fun speakWithCallback(context: Context, text: String, onDone: () -> Unit) {
        val clean = text.replace(Regex("[*#_`~]"), "").replace("\"", "").trim()
        if (clean.isBlank()) { onDone(); return }
        fun go(engine: TextToSpeech) {
            VoicePrefs.apply(engine, context)
            engine.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) { main.post { onDone() } }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) { main.post { onDone() } }
            })
            val r = engine.speak(clean.take(1800), TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
            if (r == TextToSpeech.ERROR) main.post { onDone() }
        }
        val existing = tts
        if (existing != null && ready) { go(existing); return }
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready = true
                tts?.language = Locale.getDefault()
                tts?.let { go(it) }
            } else main.post { onDone() }
        }
    }

    fun stop() { runCatching { tts?.stop() } }

    private fun withEngine(context: Context, onFail: () -> Unit, block: (TextToSpeech) -> Unit) {
        val existing = tts
        if (existing != null && ready) { block(existing); return }
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready = true
                tts?.language = Locale.getDefault()
                tts?.let(block)
            } else main.post { onFail() }
        }
    }

    /** Installed voices usable for the device language (plus English, Hindi, Marathi), best matches first. */
    fun voices(context: Context, onResult: (List<android.speech.tts.Voice>) -> Unit) {
        withEngine(context, { onResult(emptyList()) }) { engine ->
            val lang = Locale.getDefault().language
            val all = runCatching { engine.voices?.toList() ?: emptyList() }.getOrDefault(emptyList())
            val usable = all.filter {
                !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) &&
                    (it.locale.language == lang || it.locale.language in setOf("en", "hi", "mr"))
            }
            onResult(usable.sortedWith(compareBy({ it.locale.language != lang }, { it.locale.displayName }, { it.name })).take(40))
        }
    }

    /** Plays a short sample with the given settings without saving them. */
    fun preview(context: Context, voiceName: String?, pitch: Float, rate: Float) {
        withEngine(context, {}) { engine ->
            engine.setPitch(pitch)
            engine.setSpeechRate(rate)
            if (voiceName != null) engine.voices?.firstOrNull { it.name == voiceName }?.let { engine.voice = it }
            engine.speak("Hello, I'm Saathi. This is how I will sound.", TextToSpeech.QUEUE_FLUSH, null, "voice_preview")
        }
    }

    fun speak(context: Context, text: String) {
        if (!UserProfile.getSpeakReplies(context)) return
        val clean = text.replace("\"", "")
        val existing = tts
        if (existing != null && ready) {
            VoicePrefs.apply(existing, context)
            existing.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "autopilot_reply")
            return
        }
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready = true
                tts?.language = Locale.getDefault()
                tts?.let { VoicePrefs.apply(it, context) }
                tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "autopilot_reply")
            }
        }
    }
}

object CrashLogger {
    private fun file(context: Context) = File(context.filesDir, "last_crash.txt")

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                val sw = StringWriter()
                e.printStackTrace(PrintWriter(sw))
                file(app).writeText("Thread: ${t.name}\nTime: ${java.util.Date()}\n\n$sw")
            }
            previous?.uncaughtException(t, e)
        }
    }

    fun read(context: Context): String? = file(context).takeIf { it.exists() }?.readText()
    fun clear(context: Context) { file(context).delete() }
}
