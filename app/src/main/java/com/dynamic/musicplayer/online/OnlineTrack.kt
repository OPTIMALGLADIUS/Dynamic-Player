package com.dynamic.musicplayer.online

/**
 * A track that can be streamed from YouTube Music.
 *
 * [videoId] is the YouTube video id. The playable media URL is resolved when
 * playback starts, because YouTube's CDN links are short-lived and tied to the
 * requesting client.
 */
data class OnlineTrack(
    val videoId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUrl: String?,
)
