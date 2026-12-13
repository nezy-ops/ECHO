package com.nezyops.echo.core

import android.content.Context

/** User-controlled voice preferences, persisted on-device only. */
data class VoicePrefs(
    val enabled: Boolean = true,
    val autoSpeak: Boolean = true,
    val continuous: Boolean = false,
    val speed: Float = 1.0f,
    val wakePhrase: String = "Hey Echo",
    val wakeEnabled: Boolean = false,
    val ttsVoice: String? = null
)

object VoiceSettings {
    private const val FILE = "echo_settings"

    fun load(ctx: Context): VoicePrefs {
        val p = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return VoicePrefs(
            enabled = p.getBoolean("voice_enabled", true),
            autoSpeak = p.getBoolean("voice_auto_speak", true),
            continuous = p.getBoolean("voice_continuous", false),
            speed = p.getFloat("voice_speed", 1.0f).coerceIn(0.5f, 2.0f),
            wakePhrase = p.getString("voice_wake_phrase", "Hey Echo")?.ifBlank { "Hey Echo" } ?: "Hey Echo",
            wakeEnabled = p.getBoolean("voice_wake_enabled", false),
            ttsVoice = p.getString("voice_tts_voice", null)
        )
    }

    fun save(ctx: Context, prefs: VoicePrefs) {
        val e = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
        e.putBoolean("voice_enabled", prefs.enabled)
        e.putBoolean("voice_auto_speak", prefs.autoSpeak)
        e.putBoolean("voice_continuous", prefs.continuous)
        e.putFloat("voice_speed", prefs.speed.coerceIn(0.5f, 2.0f))
        e.putString("voice_wake_phrase", prefs.wakePhrase.ifBlank { "Hey Echo" })
        e.putBoolean("voice_wake_enabled", prefs.wakeEnabled)
        if (prefs.ttsVoice.isNullOrBlank()) e.remove("voice_tts_voice") else e.putString("voice_tts_voice", prefs.ttsVoice)
        e.apply()
    }
}
