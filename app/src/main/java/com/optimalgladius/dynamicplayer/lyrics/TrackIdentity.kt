package com.optimalgladius.dynamicplayer.lyrics

data class TrackIdentity(
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
)

data class RemoteLyrics(
    val synced: String,
    val instrumental: Boolean,
)

object LyricsKeys {
    fun key(title: String, artist: String): String {
        val normalized = "${title.trim().lowercase()}|${artist.trim().lowercase()}"
        val digest = java.security.MessageDigest.getInstance("SHA-1")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.take(10).joinToString("") { byte ->
            "%02x".format(byte.toInt() and 0xff)
        }
    }
}
