package com.optimalgladius.dynamicplayer.overlay

import android.content.Context
import android.content.SharedPreferences

class SettingsRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var overlayEnabled: Boolean
        get() = prefs.getBoolean(KEY_OVERLAY_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_OVERLAY_ENABLED, value).apply()

    var fontScale: Float
        get() = prefs.getFloat(KEY_FONT_SCALE, 1f).coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE)
        set(value) = prefs.edit()
            .putFloat(KEY_FONT_SCALE, value.coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE))
            .apply()

    var overlayOpacity: Float
        get() = prefs.getFloat(KEY_OPACITY, 0.35f).coerceIn(MIN_OPACITY, MAX_OPACITY)
        set(value) = prefs.edit()
            .putFloat(KEY_OPACITY, value.coerceIn(MIN_OPACITY, MAX_OPACITY))
            .apply()

    var verticalPosition: String
        get() = prefs.getString(KEY_POSITION, POSITION_TOP) ?: POSITION_TOP
        set(value) = prefs.edit()
            .putString(
                KEY_POSITION,
                value.takeIf { it in setOf(POSITION_TOP, POSITION_CENTER, POSITION_BOTTOM) }
                    ?: POSITION_TOP,
            )
            .apply()

    var offsetMs: Long
        get() = prefs.getLong(KEY_OFFSET, 0L)
        set(value) = prefs.edit()
            .putLong(KEY_OFFSET, value.coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS))
            .apply()

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        const val PREFS = "dynamic_player_settings"

        const val KEY_OVERLAY_ENABLED = "overlay_enabled"
        const val KEY_FONT_SCALE = "overlay_font_scale"
        const val KEY_OPACITY = "overlay_opacity"
        const val KEY_POSITION = "overlay_position"
        const val KEY_OFFSET = "lyrics_offset_ms"

        const val POSITION_TOP = "top"
        const val POSITION_CENTER = "center"
        const val POSITION_BOTTOM = "bottom"

        const val MIN_FONT_SCALE = 0.75f
        const val MAX_FONT_SCALE = 1.75f
        const val MIN_OPACITY = 0f
        const val MAX_OPACITY = 0.7f
        const val MIN_OFFSET_MS = -2_000L
        const val MAX_OFFSET_MS = 2_000L
    }
}
