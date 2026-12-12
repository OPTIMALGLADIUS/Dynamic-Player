package com.dynamic.musicplayer.playback

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.dynamic.musicplayer.lyrics.LyricsRepository
import com.dynamic.musicplayer.lyrics.TrackIdentity
import com.dynamic.musicplayer.online.OnlineTrack
import com.dynamic.musicplayer.online.YouTubeMusicClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PlayerQueueItem(
    val title: String,
    val artist: String,
    val artworkUrl: String?,
)

data class PlayerUiState(
    val connected: Boolean = false,
    val isPlaying: Boolean = false,
    val title: String = "Nothing playing",
    val artist: String = "",
    val artworkUrl: String? = null,
    val isOnline: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val queueSize: Int = 0,
    val currentIndex: Int = -1,
    val queue: List<PlayerQueueItem> = emptyList(),
    val notice: String? = null,
)

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val _ui = MutableStateFlow(PlayerUiState())
    val ui: StateFlow<PlayerUiState> = _ui.asStateFlow()

    private val future: ListenableFuture<MediaController>
    private var controller: MediaController? = null
    private var positionJob: Job? = null

    init {
        val context = application
        val token = SessionToken(
            context,
            ComponentName(context, PlaybackService::class.java),
        )
        future = MediaController.Builder(context, token).buildAsync()

        future.addListener(
            {
                runCatching {
                    val mediaController = future.get()
                    controller = mediaController
                    mediaController.addListener(object : Player.Listener {
                        override fun onEvents(player: Player, events: Player.Events) {
                            _ui.update { current ->
                                val metadata = player.currentMediaItem?.mediaMetadata
                                current.copy(
                                    connected = true,
                                    isPlaying = player.isPlaying,
                                    title = metadata
                                        ?.title
                                        ?.toString()
                                        ?.takeIf { it.isNotBlank() }
                                        ?: "Nothing playing",
                                    artist = metadata
                                        ?.artist
                                        ?.toString()
                                        .orEmpty(),
                                    artworkUrl = metadata
                                        ?.artworkUri
                                        ?.toString()
                                        ?.takeIf { it.isNotBlank() },
                                    isOnline = player.currentMediaItem
                                        ?.mediaId
                                        ?.startsWith("${YouTubeMusicClient.SCHEME}:") == true,
                                    durationMs = resolveDuration(player),
                                    hasNext = player.hasNextMediaItem(),
                                    hasPrevious = player.hasPreviousMediaItem(),
                                    queueSize = player.mediaItemCount,
                                    currentIndex = player.currentMediaItemIndex,
                                    queue = snapshotQueue(player),
                                )
                            }
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            val detail = error.cause?.message
                                ?.takeIf { it.isNotBlank() }
                                ?: error.errorCodeName
                            _ui.update { it.copy(notice = "Playback failed: $detail") }
                        }
                    })
                    _ui.update {
                        it.copy(
                            connected = true,
                            queueSize = mediaController.mediaItemCount,
                            currentIndex = mediaController.currentMediaItemIndex,
                            queue = snapshotQueue(mediaController),
                        )
                    }
                    startPositionTicker()
                }.onFailure {
                    _ui.update { state -> state.copy(connected = false) }
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    fun playPause() {
        val mediaController = controller ?: return
        if (mediaController.isPlaying) {
            mediaController.pause()
        } else {
            if (mediaController.playbackState == Player.STATE_IDLE) {
                mediaController.prepare()
            }
            mediaController.play()
        }
    }

    fun next() {
        controller?.seekToNextMediaItem()
    }

    fun previous() {
        val mediaController = controller ?: return
        if (mediaController.currentPosition > 3_000L) {
            mediaController.seekTo(0L)
        } else {
            mediaController.seekToPreviousMediaItem()
        }
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun skipBy(deltaMs: Long) {
        val mediaController = controller ?: return
        val duration = mediaController.duration
        var target = (mediaController.currentPosition + deltaMs).coerceAtLeast(0L)
        if (duration > 0L) target = target.coerceAtMost(duration)
        mediaController.seekTo(target)
    }

    fun seekToQueueIndex(index: Int) {
        val mediaController = controller ?: return
        if (index !in 0 until mediaController.mediaItemCount) return
        mediaController.seekTo(index, 0L)
        mediaController.prepare()
        mediaController.play()
    }

    fun addTracks(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val context = getApplication<Application>()
            val items = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    runCatching {
                        context.contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                    buildMediaItem(context, uri)
                }
            }

            if (items.isEmpty()) {
                _ui.update { it.copy(notice = "No playable audio found in that selection") }
                return@launch
            }

            val mediaController = controller
            if (mediaController == null) {
                _ui.update { it.copy(notice = "Player is still starting — try again") }
                return@launch
            }

            mediaController.setMediaItems(items)
            mediaController.prepare()
            mediaController.play()
            _ui.update { it.copy(notice = "Queued ${items.size} track(s)") }
        }
    }

    fun playOnlineQueue(tracks: List<OnlineTrack>, startIndex: Int) {
        if (tracks.isEmpty()) return
        val mediaController = controller
        if (mediaController == null) {
            _ui.update { it.copy(notice = "Player is still starting — try again") }
            return
        }

        val start = startIndex.coerceIn(0, tracks.lastIndex)
        mediaController.setMediaItems(
            tracks.map { it.toMediaItem() },
            start,
            0L,
        )
        mediaController.prepare()
        mediaController.play()
        _ui.update { it.copy(notice = "Streaming from YouTube Music") }
    }

    fun importLyrics(uri: Uri) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val current = _ui.value
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)
                        ?.bufferedReader()
                        ?.use { it.readText() }
                }.getOrNull()
            }

            if (text.isNullOrBlank()) {
                _ui.update { it.copy(notice = "Could not read that .lrc file") }
                return@launch
            }
            if (current.queueSize == 0 || current.title == "Nothing playing") {
                _ui.update { it.copy(notice = "Play a track first, then import its .lrc") }
                return@launch
            }

            withContext(Dispatchers.IO) {
                LyricsRepository(context).saveManual(
                    TrackIdentity(current.title, current.artist),
                    text,
                )
            }
            context.sendBroadcast(
                Intent(ACTION_RELOAD_LYRICS).setPackage(context.packageName),
            )
            _ui.update { it.copy(notice = "Lyrics imported for ${current.title}") }
        }
    }

    fun clearNotice() {
        _ui.update { it.copy(notice = null) }
    }

    override fun onCleared() {
        positionJob?.cancel()
        positionJob = null
        controller = null
        runCatching { MediaController.releaseFuture(future) }
        super.onCleared()
    }

    private fun startPositionTicker() {
        if (positionJob?.isActive == true) return
        positionJob = viewModelScope.launch {
            while (isActive) {
                controller?.let { mediaController ->
                    _ui.update {
                        it.copy(positionMs = mediaController.currentPosition.coerceAtLeast(0L))
                    }
                }
                delay(100L)
            }
        }
    }

    private fun resolveDuration(player: Player): Long {
        val playerDuration = player.duration
        if (playerDuration > 0 && playerDuration != C.TIME_UNSET) return playerDuration
        val metadataDuration = player.currentMediaItem?.mediaMetadata?.durationMs ?: 0L
        return metadataDuration.coerceAtLeast(0L)
    }

    private fun snapshotQueue(player: Player): List<PlayerQueueItem> =
        (0 until player.mediaItemCount).map { index ->
            val metadata = player.getMediaItemAt(index).mediaMetadata
            PlayerQueueItem(
                title = metadata.title?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown track",
                artist = metadata.artist?.toString().orEmpty(),
                artworkUrl = metadata.artworkUri?.toString()?.takeIf { it.isNotBlank() },
            )
        }

    private fun OnlineTrack.toMediaItem(): MediaItem = MediaItem.Builder()
        .setMediaId("${YouTubeMusicClient.SCHEME}:$videoId")
        .setUri(YouTubeMusicClient.mediaUri(videoId))
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album.takeIf { it.isNotBlank() })
                .setArtworkUri(artworkUrl?.let(Uri::parse))
                .setDurationMs(durationMs)
                .build(),
        )
        .build()

    private fun buildMediaItem(context: Context, uri: Uri): MediaItem? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val title = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: displayName(context, uri)
            val artist = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: "Unknown artist"
            val album = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                .orEmpty()
            val duration = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?: 0L

            MediaItem.Builder()
                .setUri(uri)
                .setMediaId(uri.toString())
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(title)
                        .setArtist(artist)
                        .setAlbumTitle(album)
                        .setDurationMs(duration)
                        .build(),
                )
                .build()
        } catch (e: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun displayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver
                .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (index >= 0) {
                            return cursor.getString(index)
                                .substringBeforeLast('.')
                                .ifBlank { "Unknown track" }
                        }
                    }
                }
        }
        return uri.lastPathSegment
            ?.substringAfterLast('/')
            ?.substringBeforeLast('.')
            ?.ifBlank { "Unknown track" }
            ?: "Unknown track"
    }
}
