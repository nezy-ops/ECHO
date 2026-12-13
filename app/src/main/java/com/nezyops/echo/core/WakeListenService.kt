package com.nezyops.echo.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.nezyops.echo.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Stage 3 wake-phrase PROTOTYPE.
 *
 * Honest limits: Android does not give a normal app a low-power, always-on
 * wake-word engine. This foreground service therefore listens in short
 * SpeechRecognizer bursts and checks whether the recognized text contains
 * the wake phrase. It shows a persistent notification, is user-controlled
 * (on/off in Settings), and can be stopped by Android or battery saver.
 * It does NOT save audio. The mic button on Home always works regardless.
 * When the phrase is heard it records a timestamp and opens ECHO (or waits
 * for the user to tap the notification, if Android blocks the launch).
 */
class WakeListenService : Service() {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var engine: AndroidVoiceEngine? = null
    private var running = false
    private var watchdog: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        val phrase = VoiceSettings.load(this).wakePhrase
        val notification = buildNotification("Listening in short bursts for \"$phrase\" (prototype)")
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        running = true
        val voiceEngine = AndroidVoiceEngine(applicationContext)
        engine = voiceEngine
        scope.launch {
            voiceEngine.results.collect { heard -> onHeard(heard) }
        }
        scope.launch {
            voiceEngine.errors.collect { message -> onEngineError(message) }
        }
        startSession()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        running = false
        watchdog?.cancel()
        scope.cancel()
        try { engine?.shutdown() } catch (_: Exception) { }
        engine = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun startSession() {
        val voiceEngine = engine ?: return
        if (!running) return
        watchdog?.cancel()
        watchdog = scope.launch {
            delay(16000)
            if (running && voiceEngine.phase.value == VoicePhase.Idle) startSession()
        }
        voiceEngine.startListening()
    }

    private fun scheduleRestart(delayMs: Long) {
        scope.launch {
            delay(delayMs)
            if (running) startSession()
        }
    }

    private fun onHeard(text: String) {
        val phrase = VoiceSettings.load(this).wakePhrase.trim()
        if (phrase.isNotBlank() && text.contains(phrase, ignoreCase = true)) {
            getSharedPreferences("echo_settings", Context.MODE_PRIVATE)
                .edit().putLong("wake_triggered_at", System.currentTimeMillis()).apply()
            updateNotification("Heard \"$phrase\" - tap to open ECHO")
            try {
                val intent = Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                startActivity(intent)
            } catch (_: Exception) {
                // Android may block background activity launches; the
                // notification above is the reliable path into the app.
            }
        }
        scheduleRestart(1200)
    }

    private fun onEngineError(message: String) {
        if (message.contains("Microphone permission", ignoreCase = true)) {
            val prefs = VoiceSettings.load(this)
            VoiceSettings.save(this, prefs.copy(wakeEnabled = false))
            running = false
            stopSelf()
            return
        }
        scheduleRestart(2000)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "ECHO wake listening",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Shows while the wake phrase prototype is listening in short bursts." }
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("ECHO wake listening (prototype)")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .build()
    }

    private fun updateNotification(text: String) {
        try {
            val manager = getSystemService(NotificationManager::class.java)
            manager?.notify(NOTIFICATION_ID, buildNotification(text))
        } catch (_: Exception) { }
    }

    private companion object {
        const val CHANNEL_ID = "echo_wake_listening"
        const val NOTIFICATION_ID = 4203
    }
}
