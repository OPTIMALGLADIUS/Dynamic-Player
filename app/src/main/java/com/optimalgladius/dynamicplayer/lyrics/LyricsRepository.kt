package com.optimalgladius.dynamicplayer.lyrics

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class LyricsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val manualDir = File(appContext.filesDir, "lyrics")
    private val cacheDir = File(appContext.cacheDir, "lyrics")

    suspend fun loadManual(track: TrackIdentity): String? = withContext(Dispatchers.IO) {
        val file = manualFile(track)
        if (!file.isFile) return@withContext null
        runCatching { file.readText(Charsets.UTF_8) }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    suspend fun saveManual(track: TrackIdentity, content: String) = withContext(Dispatchers.IO) {
        manualDir.mkdirs()
        manualFile(track).writeText(content, Charsets.UTF_8)
    }

    suspend fun fetchRemote(track: TrackIdentity): RemoteLyrics? = withContext(Dispatchers.IO) {
        val cache = remoteFile(track)
        if (cache.isFile) {
            val cached = runCatching { cache.readText(Charsets.UTF_8) }.getOrNull()
            if (!cached.isNullOrBlank()) return@withContext RemoteLyrics(cached, false)
        }

        val direct = fetchDirect(track)
        if (direct != null) {
            cacheRemote(cache, direct)
            return@withContext direct
        }

        val searched = fetchSearch(track)
        if (searched != null) cacheRemote(cache, searched)
        searched
    }

    private fun fetchDirect(track: TrackIdentity): RemoteLyrics? {
        val url = buildString {
            append("https://lrclib.net/api/get")
            append("?track_name=").append(encode(track.title))
            append("&artist_name=").append(encode(track.artist))
            if (track.album.isNotBlank()) append("&album_name=").append(encode(track.album))
            if (track.durationMs > 0) {
                append("&duration=").append((track.durationMs / 1000L).toString())
            }
        }
        val body = httpGet(url) ?: return null
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
        return parseSynced(json)
    }

    private fun fetchSearch(track: TrackIdentity): RemoteLyrics? {
        val url = buildString {
            append("https://lrclib.net/api/search")
            append("?track_name=").append(encode(track.title))
            append("&artist_name=").append(encode(track.artist))
        }
        val body = httpGet(url) ?: return null
        val array = runCatching { JSONArray(body) }.getOrNull() ?: return null
        for (index in 0 until minOf(array.length(), 10)) {
            val item = array.optJSONObject(index) ?: continue
            parseSynced(item)?.let { return it }
        }
        return null
    }

    private fun parseSynced(json: JSONObject): RemoteLyrics? {
        if (json.optBoolean("instrumental", false)) {
            return RemoteLyrics("", true)
        }
        if (json.isNull("syncedLyrics")) return null
        val synced = json.optString("syncedLyrics")
        return synced.takeIf { it.isNotBlank() }?.let { RemoteLyrics(it, false) }
    }

    private fun cacheRemote(file: File, lyrics: RemoteLyrics) {
        if (lyrics.instrumental || lyrics.synced.isBlank()) return
        runCatching {
            cacheDir.mkdirs()
            file.writeText(lyrics.synced, Charsets.UTF_8)
        }
    }

    private fun httpGet(url: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = 8_000
            connection.readTimeout = 12_000
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", USER_AGENT)
            if (connection.responseCode !in 200..299) return null
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: Exception) {
            Log.w(TAG, "Lyrics request failed for $url", e)
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun manualFile(track: TrackIdentity): File =
        File(manualDir, "manual_${LyricsKeys.key(track.title, track.artist)}.lrc")

    private fun remoteFile(track: TrackIdentity): File =
        File(cacheDir, "remote_${LyricsKeys.key(track.title, track.artist)}.lrc")

    private fun encode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())

    private companion object {
        const val TAG = "LyricsRepository"
        const val USER_AGENT =
            "DynamicPlayer/0.1 (https://github.com/OPTIMALGLADIUS/Dynamic-Player)"
    }
}
