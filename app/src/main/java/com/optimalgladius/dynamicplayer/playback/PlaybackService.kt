package com.optimalgladius.dynamicplayer.playback

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.res.Configuration
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.optimalgladius.dynamicplayer.MainActivity
import com.optimalgladius.dynamicplayer.lyrics.LyricsCoordinator
import com.optimalgladius.dynamicplayer.lyrics.LyricsState
import com.optimalgladius.dynamicplayer.lyrics.LyricsStatus
import com.optimalgladius.dynamicplayer.lyrics.TrackIdentity
import com.optimalgladius.dynamicplayer.overlay.OverlayContent
import com.optimalgladius.dynamicplayer.overlay.OverlayController
import com.optimalgladius.dynamicplayer.overlay.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PlaybackService : MediaSessionService() {

    private lateinit var player: ExoPlayer
    private lateinit var mediaSession: MediaSession
    private lateinit var settings: SettingsRepository
    private lateinit var overlay: OverlayController
    private lateinit var lyrics: LyricsCoordinator

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var ticker: Job? = null
    private var screenOn = true
    private var lastTrackKey: String? = null

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            refreshTrack(mediaItem)
            renderOverlay()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncOverlay()
            renderOverlay()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            renderOverlay()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            renderOverlay()
        }
    }

    private val settingsListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                SettingsRepository.KEY_OVERLAY_ENABLED,
                SettingsRepository.KEY_FONT_SCALE,
                SettingsRepository.KEY_OPACITY,
                SettingsRepository.KEY_POSITION -> {
                    overlay.applySettings()
                    syncOverlay()
                    renderOverlay()
                }

                SettingsRepository.KEY_OFFSET -> renderOverlay()
            }
        }

    private val commandReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_RELOAD_LYRICS -> lyrics.reload()
                ACTION_SYNC_OVERLAY -> syncOverlay()
            }
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenOn = false
                    stopTicker()
                    overlay.hide()
                }

                Intent.ACTION_SCREEN_ON -> {
                    screenOn = true
                    syncOverlay()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        settings = SettingsRepository(this)
        overlay = OverlayController(this, settings)
        lyrics = LyricsCoordinator(this, serviceScope).also {
            it.onChanged = { renderOverlay() }
        }

        player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        player.setWakeMode(C.WAKE_MODE_LOCAL)
        player.addListener(playerListener)

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .build()

        settings.registerListener(settingsListener)

        ContextCompat.registerReceiver(
            this,
            commandReceiver,
            IntentFilter().apply {
                addAction(ACTION_RELOAD_LYRICS)
                addAction(ACTION_SYNC_OVERLAY)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
            },
            ContextCompat.RECEIVER_EXPORTED,
        )

        refreshTrack(player.currentMediaItem)
        syncOverlay()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overlay.refreshLayout()
        renderOverlay()
    }

    override fun onDestroy() {
        stopTicker()
        overlay.hide()
        lyrics.clear()
        settings.unregisterListener(settingsListener)
        runCatching { unregisterReceiver(commandReceiver) }
        runCatching { unregisterReceiver(screenReceiver) }
        mediaSession.release()
        player.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun refreshTrack(item: MediaItem?) {
        if (item == null) {
            lastTrackKey = null
            lyrics.clear()
            return
        }

        val metadata = item.mediaMetadata
        val title = metadata.title?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown track"
        val artist = metadata.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown artist"
        val album = metadata.albumTitle?.toString().orEmpty()
        val metadataDuration = metadata.durationMs ?: 0L
        val duration = when {
            metadataDuration > 0 && metadataDuration != C.TIME_UNSET -> metadataDuration
            player.duration > 0 && player.duration != C.TIME_UNSET -> player.duration
            else -> 0L
        }

        val key = "${item.mediaId}|$title|$artist|$album"
        if (key == lastTrackKey) return
        lastTrackKey = key
        lyrics.load(TrackIdentity(title, artist, album, duration))
    }

    private fun syncOverlay() {
        val shouldShow = settings.overlayEnabled &&
            screenOn &&
            Settings.canDrawOverlays(this)

        if (shouldShow) {
            overlay.show()
            overlay.applySettings()
            renderOverlay()
            if (player.isPlaying) startTicker() else stopTicker()
        } else {
            stopTicker()
            overlay.hide()
        }
    }

    private fun startTicker() {
        if (!overlay.isShowing()) return
        if (ticker?.isActive == true) return

        ticker = serviceScope.launch {
            while (isActive && overlay.isShowing()) {
                renderOverlay()
                delay(40L)
            }
        }
    }

    private fun stopTicker() {
        ticker?.cancel()
        ticker = null
    }

    private fun renderOverlay() {
        if (!overlay.isShowing()) return

        val state = LyricsState.state.value
        val currentLyrics = state.lyrics
        val position = player.currentPosition + settings.offsetMs

        if (currentLyrics != null && currentLyrics.lines.isNotEmpty()) {
            val index = currentLyrics.indexAt(position)
            val current = currentLyrics.lines.getOrNull(index)
            val next = currentLyrics.lines.getOrNull(index + 1)
            val progress = if (current != null) {
                ((position - current.startMs).toFloat() /
                    (current.endMs - current.startMs).coerceAtLeast(1L).toFloat())
                    .coerceIn(0f, 1f)
            } else {
                0f
            }

            overlay.update(
                OverlayContent(
                    current = current?.text ?: "♪",
                    next = next?.text.orEmpty(),
                    progress = progress,
                    footer = if (index < 0) state.title else "",
                ),
            )
        } else {
            val footer = when (state.status) {
                LyricsStatus.Loading -> "Finding synced lyrics…"
                LyricsStatus.NotFound -> "No synced lyrics — import an .lrc"
                LyricsStatus.Found -> ""
                LyricsStatus.Idle -> ""
            }
            overlay.update(
                OverlayContent(
                    current = if (currentLyrics != null) {
                        "Instrumental"
                    } else {
                        state.title.ifBlank { "♪" }
                    },
                    next = "",
                    progress = 0f,
                    footer = footer,
                ),
            )
        }
    }
}
