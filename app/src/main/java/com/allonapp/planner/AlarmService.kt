package com.allonapp.planner

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/** Rings the wake alarm in the foreground, so it keeps sounding even when only the notification is shown. */
class AlarmService : Service() {
    private var ringtone: Ringtone? = null
    private var player: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var oldVolume: Int? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // A stale Dismiss button must not stop a math alarm.
        if (intent?.action == ACTION_STOP && needsMath(ringing)) return START_NOT_STICKY
        if (intent == null || intent.action == ACTION_STOP) {
            ringing = null
            stopSelf()
            return START_NOT_STICKY
        }
        L.init(this)
        // A second alarm must not remove the math requirement of the one already ringing.
        if (needsMath(ringing)) intent.putExtra("require_math_dismiss", true)
        ringing = intent
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, notification(this, intent, CHANNEL, silent = true),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        )
        silence()
        play(intent)
        vibrate()
        // A math alarm rings until solved; others give up after 10 minutes.
        if (needsMath(intent)) holdVolume() else handler.postDelayed({ ringing = null; stopSelf() }, 10 * 60_000L)
        return START_NOT_STICKY
    }

    /** Keeps the alarm volume from being turned down while a math alarm rings. */
    private fun holdVolume() {
        val am = getSystemService(AudioManager::class.java) ?: return
        val floor = am.getStreamMaxVolume(AudioManager.STREAM_ALARM) * 7 / 10
        val current = am.getStreamVolume(AudioManager.STREAM_ALARM)
        if (current < floor) {
            if (oldVolume == null) oldVolume = current
            runCatching { am.setStreamVolume(AudioManager.STREAM_ALARM, floor, 0) }
        }
        handler.postDelayed({ holdVolume() }, 2000)
    }

    private fun play(intent: Intent) {
        val path = intent.getStringExtra("custom_sound_path")
        if (intent.getStringExtra("sound_type") == AlarmSoundType.CUSTOM.name && path != null) {
            val custom = MediaPlayer()
            try {
                custom.setAudioAttributes(AUDIO)
                custom.setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
                custom.setDataSource(path)
                custom.isLooping = true
                custom.prepare()
                custom.start()
                player = custom
            } catch (e: Exception) {
                custom.release()
            }
        }
        if (player == null) {
            val uri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ringtone = RingtoneManager.getRingtone(this, uri)?.apply {
                audioAttributes = AUDIO
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isLooping = true
                play()
            }
        }
        fade(0)
    }

    /** Starts quiet and reaches full volume after about 20 seconds. */
    private fun fade(step: Int) {
        val level = (step / 20f).coerceIn(0.15f, 1f)
        player?.setVolume(level, level)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) ringtone?.volume = level
        if (step < 20) handler.postDelayed({ fade(step + 1) }, 1000)
    }

    @Suppress("DEPRECATION")
    private fun vibrate() {
        val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        v?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 500), 0), AUDIO)
    }

    @Suppress("DEPRECATION")
    private fun silence() {
        handler.removeCallbacksAndMessages(null)
        ringtone?.stop()
        ringtone = null
        player?.release()
        player = null
        (getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)?.cancel()
    }

    override fun onDestroy() {
        silence()
        oldVolume?.let { v -> runCatching { getSystemService(AudioManager::class.java)?.setStreamVolume(AudioManager.STREAM_ALARM, v, 0) } }
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 9900
        private const val ACTION_STOP = "com.allonapp.planner.ALARM_STOP"
        private const val CHANNEL = "autopilot_alarm_ring"
        private const val FALLBACK_CHANNEL = "autopilot_alarm"
        private val AUDIO: AudioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()

        /** The alarm that is ringing now, if any. */
        var ringing: Intent? = null

        fun needsMath(extras: Intent?) = extras?.getBooleanExtra("require_math_dismiss", false) == true

        fun start(context: Context, extras: Intent) {
            val service = Intent(context, AlarmService::class.java).putExtras(extras)
            try {
                ContextCompat.startForegroundService(context, service)
            } catch (e: RuntimeException) {
                // Android refused a background start: still show the alarm notification.
                context.getSystemService(NotificationManager::class.java)
                    .notify(NOTIFICATION_ID, notification(context, extras, FALLBACK_CHANNEL, silent = false))
            }
        }

        fun stop(context: Context) {
            ringing = null
            context.stopService(Intent(context, AlarmService::class.java))
            context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
        }

        private fun notification(context: Context, extras: Intent, channelId: String, silent: Boolean): Notification {
            val channel = NotificationChannel(channelId, if (silent) "Alarm ringing" else "Reverse Alarm", NotificationManager.IMPORTANCE_HIGH)
            if (silent) channel.setSound(null, null) // the service plays the sound
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

            val alarmId = extras.getIntExtra("alarm_id", 0)
            val screen = Intent(context, AlarmRingActivity::class.java).putExtras(extras)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val open = PendingIntent.getActivity(context, alarmId, screen, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(extras.getStringExtra("label") ?: "All on App alarm")
                .setContentText(L.t("Time to wake up"))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setFullScreenIntent(open, true)
                .setContentIntent(open)
                .setOngoing(true)
            if (silent && !extras.getBooleanExtra("require_math_dismiss", false)) {
                val stop = PendingIntent.getService(
                    context, 0, Intent(context, AlarmService::class.java).setAction(ACTION_STOP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(0, L.t("Dismiss"), stop)
            }
            return builder.build()
        }
    }
}
