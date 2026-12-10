package com.optimalgladius.dynamicplayer.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager

class OverlayController(
    private val context: Context,
    private val settings: SettingsRepository,
) {
    private val windowManager: WindowManager =
        context.getSystemService(WindowManager::class.java)
    private var view: LyricsOverlayView? = null

    fun show() {
        if (view != null) return
        if (!Settings.canDrawOverlays(context)) return

        val overlayView = LyricsOverlayView(context)
        try {
            windowManager.addView(overlayView, buildParams())
            overlayView.setStyle(settings.fontScale, settings.overlayOpacity)
            view = overlayView
        } catch (e: Exception) {
            Log.w(TAG, "Unable to show lyrics overlay", e)
            view = null
        }
    }

    fun hide() {
        view?.let { current ->
            runCatching { windowManager.removeView(current) }
        }
        view = null
    }

    fun isShowing(): Boolean = view != null

    fun update(content: OverlayContent) {
        view?.setContent(content)
    }

    fun applySettings() {
        val current = view ?: return
        current.setStyle(settings.fontScale, settings.overlayOpacity)
        runCatching { windowManager.updateViewLayout(current, buildParams()) }
    }

    fun refreshLayout() = applySettings()

    private fun buildParams(): WindowManager.LayoutParams {
        val position = settings.verticalPosition
        val gravity = when (position) {
            SettingsRepository.POSITION_CENTER -> Gravity.CENTER
            SettingsRepository.POSITION_BOTTOM -> Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            else -> Gravity.TOP or Gravity.CENTER_HORIZONTAL
        }
        val offsetY = when (position) {
            SettingsRepository.POSITION_TOP -> dp(80f)
            SettingsRepository.POSITION_BOTTOM -> dp(96f)
            else -> 0
        }

        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            this.gravity = gravity
            this.y = offsetY
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun dp(value: Float): Int =
        (value * context.resources.displayMetrics.density).toInt()

    private companion object {
        const val TAG = "OverlayController"
    }
}
