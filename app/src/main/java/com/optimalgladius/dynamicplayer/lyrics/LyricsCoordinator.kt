package com.optimalgladius.dynamicplayer.lyrics

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class LyricsCoordinator(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val repository = LyricsRepository(context)
    private var loadJob: Job? = null
    private var currentTrack: TrackIdentity? = null

    var lyrics: Lyrics? = null
        private set

    var status: LyricsStatus = LyricsStatus.Idle
        private set

    var message: String? = null
        private set

    var onChanged: (() -> Unit)? = null

    fun load(track: TrackIdentity) {
        currentTrack = track
        loadJob?.cancel()
        lyrics = null
        status = LyricsStatus.Loading
        message = null
        publish(track)

        loadJob = scope.launch {
            val manual = repository.loadManual(track)
            var parsed = manual
                ?.let { LrcParser.parse(it, track.durationMs) }
                ?.takeIf { it.lines.isNotEmpty() }
            var source = "Local .lrc"

            if (parsed == null) {
                val remote = repository.fetchRemote(track)
                if (!isActive) return@launch
                source = "LRCLIB"
                if (remote?.instrumental == true) {
                    lyrics = Lyrics(emptyList())
                    status = LyricsStatus.Found
                    message = "Instrumental"
                    publish(track)
                    return@launch
                }
                parsed = remote
                    ?.synced
                    ?.let { LrcParser.parse(it, track.durationMs) }
                    ?.takeIf { it.lines.isNotEmpty() }
            }

            if (!isActive) return@launch

            if (parsed != null) {
                lyrics = parsed
                status = LyricsStatus.Found
                message = source
            } else {
                lyrics = null
                status = LyricsStatus.NotFound
                message = "No synced lyrics found"
            }
            publish(track)
        }
    }

    fun reload() {
        currentTrack?.let(::load)
    }

    fun clear() {
        loadJob?.cancel()
        loadJob = null
        currentTrack = null
        lyrics = null
        status = LyricsStatus.Idle
        message = null
        LyricsState.state.value = LyricsUiState()
        onChanged?.invoke()
    }

    private fun publish(track: TrackIdentity) {
        LyricsState.state.value = LyricsUiState(
            title = track.title,
            artist = track.artist,
            lyrics = lyrics,
            status = status,
            message = message,
        )
        onChanged?.invoke()
    }
}
