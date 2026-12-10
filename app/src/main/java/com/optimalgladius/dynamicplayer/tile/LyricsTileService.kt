package com.optimalgladius.dynamicplayer.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.optimalgladius.dynamicplayer.MainActivity
import com.optimalgladius.dynamicplayer.R
import com.optimalgladius.dynamicplayer.overlay.SettingsRepository
import com.optimalgladius.dynamicplayer.playback.ACTION_SYNC_OVERLAY

class LyricsTileService : TileService() {

    private val settings: SettingsRepository by lazy { SettingsRepository(this) }

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()

        if (!Settings.canDrawOverlays(this)) {
            openApp()
            return
        }

        settings.overlayEnabled = !settings.overlayEnabled
        sendBroadcast(
            Intent(ACTION_SYNC_OVERLAY).setPackage(packageName),
        )
        updateTile()
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val active = settings.overlayEnabled && Settings.canDrawOverlays(this)
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        tile.updateTile()
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
