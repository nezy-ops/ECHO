package com.nezyops.echo.core

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Stores provider config (Base URL / model / fallback) in private prefs
 * and the API key in EncryptedSharedPreferences so it never sits in plain text.
 * If encrypted storage fails on a device, we fall back to private prefs
 * rather than crash - the key is still never hardcoded or logged.
 */
object ProviderSettings {
    private const val PREFS = "echo_provider"
    private const val KEYS = "echo_api_keys"
    private const val K_BASE = "base_url"
    private const val K_MODEL = "model"
    private const val K_FALLBACK = "fallback_model"
    private const val K_KEY = "api_key"
    private const val K_KEY_FALLBACK = "api_key_fallback"

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun baseUrl(ctx: Context): String = prefs(ctx).getString(K_BASE, "https://api.openai.com/v1") ?: "https://api.openai.com/v1"
    fun model(ctx: Context): String = prefs(ctx).getString(K_MODEL, "") ?: ""
    fun fallbackModel(ctx: Context): String = prefs(ctx).getString(K_FALLBACK, "") ?: ""

    fun saveConfig(ctx: Context, base: String, mdl: String, fb: String) {
        prefs(ctx).edit()
            .putString(K_BASE, base.trim())
            .putString(K_MODEL, mdl.trim())
            .putString(K_FALLBACK, fb.trim())
            .apply()
    }

    fun apiKey(ctx: Context): String {
        val key = try { keys(ctx).getString(K_KEY, "") ?: "" } catch (_: Exception) { "" }
        if (key.isNotBlank()) return key
        return prefs(ctx).getString(K_KEY_FALLBACK, "") ?: ""
    }

    fun setApiKey(ctx: Context, key: String) {
        val trimmed = key.trim()
        try {
            keys(ctx).edit().putString(K_KEY, trimmed).apply()
            prefs(ctx).edit().remove(K_KEY_FALLBACK).apply()
        } catch (_: Exception) {
            prefs(ctx).edit().putString(K_KEY_FALLBACK, trimmed).apply()
        }
    }

    fun clearApiKey(ctx: Context) {
        try { keys(ctx).edit().remove(K_KEY).apply() } catch (_: Exception) {}
        prefs(ctx).edit().remove(K_KEY_FALLBACK).apply()
    }

    fun hasKey(ctx: Context): Boolean = apiKey(ctx).isNotBlank()

    /** Returns null when no key/model is set - callers must show the honest "no key" state. */
    fun provider(ctx: Context): OpenAiCompatibleProvider? {
        val key = apiKey(ctx)
        val mdl = model(ctx)
        if (key.isBlank() || mdl.isBlank()) return null
        val fb = fallbackModel(ctx).ifBlank { null }
        return OpenAiCompatibleProvider(baseUrl(ctx), key, mdl, fb)
    }

    private fun keys(ctx: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        return EncryptedSharedPreferences.create(
            ctx, KEYS, masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }
}
