package com.dynamic.musicplayer.online

/**
 * A track that can be streamed from the Audius public catalog.
 *
 * [streamUrl] points at Audius' streaming endpoint. It answers with a redirect
 * to a short-lived signed media URL, so it must be resolved when playback
 * starts rather than being cached long-term.
 */
data class OnlineTrack(
    val id: String,
    val title: String,
    val artist: String,
    val genre: String,
    val durationMs: Long,
    val artworkUrl: String?,
    val streamUrl: String,
)
