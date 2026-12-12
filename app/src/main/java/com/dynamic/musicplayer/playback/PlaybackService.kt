package com.dynamic.musicplayer.playback

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.res.Configuration
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.dynamic.musicplayer.MainActivity
import com.dynamic.musicplayer.lyrics.LyricsCoordinator
import com.dynamic.musicplayer.online.YouTubeMusicClient
import com.dynamic.musicplayer.lyrics.LyricsState
import com.dynamic.musicplayer.lyrics.LyricsStatus
import com.dynamic.musicplayer.lyrics.TrackIdentity
import com.dynamic.musicplayer.overlay.OverlayContent
import com.dynamic.musicplayer.overlay.OverlayWord
import com.dynamic.musicplayer.overlay.OverlayController
import com.dynamic.musicplayer.overlay.SettingsRepository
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
            syncOverlay()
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

                SettingsRepository.KEY_OVERLAY_HIDE_PAUSED -> syncOverlay()

                SettingsRepository.KEY_PAUSE_ON_DISCONNECT ->
                    player.setHandleAudioBecomingNoisy(settings.pauseOnHeadphoneDisconnect)

                SettingsRepository.KEY_STREAM_QUALITY -> YouTubeMusicClient.clearStreamCache()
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
            it.onChanged = { syncOverlay() }
        }

        // Online tracks carry a `ytmusic://track/<videoId>` URI. The real CDN
        // URL is resolved only when ExoPlayer opens the stream, so the queue can
        // be built instantly and each link stays fresh.
        //
        // googlevideo refuses or heavily throttles an open-ended request, which
        // is exactly what ExoPlayer sends for a 0-position, unknown-length
        // progressive read. Bounded ranges are served at full speed, so the
        // resolved stream goes through ChunkedDataSource.
        val resolvingDataSource = ResolvingDataSource.Factory(
            ChunkedDataSource.Factory(DefaultDataSource.Factory(this), STREAM_CHUNK_BYTES),
        ) { dataSpec ->
            val ref = YouTubeMusicClient.mediaRef(dataSpec.uri.toString())
            if (ref == null) {
                dataSpec
            } else {
                val stream = YouTubeMusicClient.resolveStream(
                    ref.videoId,
                    YouTubeMusicClient.StreamQuality.from(settings.streamQuality),
                )
                Log.d(TAG, "Resolved ${ref.videoId} -> ${Uri.parse(stream.url).host}")
                dataSpec
                    .buildUpon()
                    .setUri(stream.url)
                    .setHttpRequestHeaders(dataSpec.httpRequestHeaders + stream.headers)
                    .build()
            }
        }

        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(resolvingDataSource)

        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(settings.pauseOnHeadphoneDisconnect)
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
        val lyrics = LyricsState.state.value.lyrics
        val hasLyrics = lyrics != null && lyrics.lines.isNotEmpty()
        val hasQueue = player.mediaItemCount > 0 && player.currentMediaItem != null
        val shouldShow = settings.overlayEnabled &&
            screenOn &&
            hasQueue &&
            hasLyrics &&
            (!settings.overlayHideWhenPaused || player.isPlaying) &&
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
            val words = current?.words.orEmpty().map { word ->
                OverlayWord(text = word.text, progress = word.progressAt(position))
            }

            overlay.update(
                OverlayContent(
                    current = current?.text.orEmpty(),
                    words = words,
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
                    current = if (currentLyrics != null) "Instrumental" else "",
                    words = emptyList(),
                    footer = footer,
                ),
            )
        }
    }

    private companion object {
        const val TAG = "PlaybackService"

        /** Large enough to amortise requests, small enough to be one full-speed range. */
        const val STREAM_CHUNK_BYTES = 1024L * 1024L
    }
}
