package com.dynamic.musicplayer.overlay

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

    var themePalette: String
        get() = prefs.getString(KEY_THEME_PALETTE, THEME_CORAL) ?: THEME_CORAL
        set(value) = prefs.edit().putString(KEY_THEME_PALETTE, value).apply()

    var playerBackdrop: Boolean
        get() = prefs.getBoolean(KEY_PLAYER_BACKDROP, true)
        set(value) = prefs.edit().putBoolean(KEY_PLAYER_BACKDROP, value).apply()

    var playerLyricPreview: Boolean
        get() = prefs.getBoolean(KEY_PLAYER_LYRIC_PREVIEW, true)
        set(value) = prefs.edit().putBoolean(KEY_PLAYER_LYRIC_PREVIEW, value).apply()

    var themeMode: String
        get() = prefs.getString(KEY_THEME_MODE, THEME_SYSTEM)
            ?.takeIf { it in setOf(THEME_SYSTEM, THEME_LIGHT, THEME_DARK) }
            ?: THEME_SYSTEM
        set(value) = prefs.edit()
            .putString(
                KEY_THEME_MODE,
                value.takeIf { it in setOf(THEME_SYSTEM, THEME_LIGHT, THEME_DARK) }
                    ?: THEME_SYSTEM,
            )
            .apply()

    var materialYou: Boolean
        get() = prefs.getBoolean(KEY_MATERIAL_YOU, false)
        set(value) = prefs.edit().putBoolean(KEY_MATERIAL_YOU, value).apply()

    var pureBlack: Boolean
        get() = prefs.getBoolean(KEY_PURE_BLACK, false)
        set(value) = prefs.edit().putBoolean(KEY_PURE_BLACK, value).apply()

    var showMiniPlayer: Boolean
        get() = prefs.getBoolean(KEY_SHOW_MINI_PLAYER, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_MINI_PLAYER, value).apply()

    var skipIntervalSeconds: Int
        get() = prefs.getInt(KEY_SKIP_SECONDS, 10).coerceIn(MIN_SKIP_SECONDS, MAX_SKIP_SECONDS)
        set(value) = prefs.edit()
            .putInt(KEY_SKIP_SECONDS, value.coerceIn(MIN_SKIP_SECONDS, MAX_SKIP_SECONDS))
            .apply()

    var showSeekButtons: Boolean
        get() = prefs.getBoolean(KEY_SHOW_SEEK_BUTTONS, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_SEEK_BUTTONS, value).apply()

    var keepScreenOn: Boolean
        get() = prefs.getBoolean(KEY_KEEP_SCREEN_ON, false)
        set(value) = prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, value).apply()

    var pauseOnHeadphoneDisconnect: Boolean
        get() = prefs.getBoolean(KEY_PAUSE_ON_DISCONNECT, true)
        set(value) = prefs.edit().putBoolean(KEY_PAUSE_ON_DISCONNECT, value).apply()

    var overlayHideWhenPaused: Boolean
        get() = prefs.getBoolean(KEY_OVERLAY_HIDE_PAUSED, false)
        set(value) = prefs.edit().putBoolean(KEY_OVERLAY_HIDE_PAUSED, value).apply()

    var streamQuality: String
        get() = prefs.getString(KEY_STREAM_QUALITY, STREAM_HIGH)
            ?.takeIf { it in setOf(STREAM_HIGH, STREAM_BALANCED, STREAM_SAVER) }
            ?: STREAM_HIGH
        set(value) = prefs.edit()
            .putString(
                KEY_STREAM_QUALITY,
                value.takeIf { it in setOf(STREAM_HIGH, STREAM_BALANCED, STREAM_SAVER) }
                    ?: STREAM_HIGH,
            )
            .apply()

    var animatedLyrics: Boolean
        get() = prefs.getBoolean(KEY_ANIMATED_LYRICS, true)
        set(value) = prefs.edit().putBoolean(KEY_ANIMATED_LYRICS, value).apply()

    var lyricsScale: Float
        get() = prefs.getFloat(KEY_LYRICS_SCALE, 1f)
            .coerceIn(MIN_LYRICS_SCALE, MAX_LYRICS_SCALE)
        set(value) = prefs.edit()
            .putFloat(KEY_LYRICS_SCALE, value.coerceIn(MIN_LYRICS_SCALE, MAX_LYRICS_SCALE))
            .apply()

    fun clearAll() {
        prefs.edit().clear().apply()
    }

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
        const val KEY_THEME_PALETTE = "theme_palette"
        const val KEY_PLAYER_BACKDROP = "player_artwork_backdrop"
        const val KEY_PLAYER_LYRIC_PREVIEW = "player_live_lyric_preview"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_MATERIAL_YOU = "material_you"
        const val KEY_PURE_BLACK = "pure_black"
        const val KEY_SHOW_MINI_PLAYER = "show_mini_player"
        const val KEY_SKIP_SECONDS = "skip_interval_seconds"
        const val KEY_SHOW_SEEK_BUTTONS = "show_seek_buttons"
        const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        const val KEY_PAUSE_ON_DISCONNECT = "pause_on_headphone_disconnect"
        const val KEY_OVERLAY_HIDE_PAUSED = "overlay_hide_when_paused"
        const val KEY_STREAM_QUALITY = "stream_quality"
        const val KEY_ANIMATED_LYRICS = "animated_lyrics"
        const val KEY_LYRICS_SCALE = "player_lyrics_scale"

        const val THEME_CORAL = "coral"
        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"

        const val STREAM_HIGH = "high"
        const val STREAM_BALANCED = "balanced"
        const val STREAM_SAVER = "saver"

        const val MIN_SKIP_SECONDS = 5
        const val MAX_SKIP_SECONDS = 30
        const val MIN_LYRICS_SCALE = 0.8f
        const val MAX_LYRICS_SCALE = 1.4f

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
