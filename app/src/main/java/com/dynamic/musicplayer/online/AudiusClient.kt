package com.dynamic.musicplayer.online

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Minimal client for the public Audius API.
 *
 * Audius needs no API key or account. The app identifies itself with
 * [APP_NAME] as requested by the API, and only reads public track metadata.
 */
class AudiusClient(
    private val baseUrl: String = DEFAULT_BASE_URL,
) {

    suspend fun trending(limit: Int = PAGE_SIZE): List<OnlineTrack> =
        withContext(Dispatchers.IO) {
            parseTracks(
                request("$baseUrl/v1/tracks/trending?limit=$limit&app_name=$APP_NAME"),
            )
        }

    suspend fun search(query: String, limit: Int = PAGE_SIZE): List<OnlineTrack> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        return withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(trimmed, Charsets.UTF_8.name())
            parseTracks(
                request(
                    "$baseUrl/v1/tracks/search?query=$encoded&limit=$limit&app_name=$APP_NAME",
                ),
            )
        }
    }

    /**
     * Parses a `/tracks` response. Kept independent of Android so it can be
     * covered by JVM unit tests.
     */
    internal fun parseTracks(body: String): List<OnlineTrack> {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        val array = root.optJSONArray("data") ?: return emptyList()
        return array.toOnlineTracks()
    }

    private fun JSONArray.toOnlineTracks(): List<OnlineTrack> = buildList {
        for (index in 0 until length()) {
            val item = optJSONObject(index) ?: continue
            if (item.optBoolean("is_streamable", true).not()) continue
            if (item.optBoolean("is_delete", false)) continue

            val id = item.optString("id").trim().takeIf { it.isNotEmpty() } ?: continue
            val title = item.optString("title").trim().ifEmpty { "Untitled track" }
            val artist = item.optJSONObject("user")
                ?.optString("name")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: "Audius artist"
            val genre = item.optString("genre").trim()
            val durationMs = item
                .optLong("duration", 0L)
                .coerceAtLeast(0L) * 1_000L
            val artwork = item.optJSONObject("artwork")
            val artworkUrl = artwork
                ?.optString("480x480")
                ?.takeIf { it.startsWith("https://") }
                ?: artwork
                    ?.optString("150x150")
                    ?.takeIf { it.startsWith("https://") }

            add(
                OnlineTrack(
                    id = id,
                    title = title,
                    artist = artist,
                    genre = genre,
                    durationMs = durationMs,
                    artworkUrl = artworkUrl,
                    streamUrl = "$baseUrl/v1/tracks/$id/stream?app_name=$APP_NAME",
                ),
            )
        }
    }

    private fun request(url: String): String {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", USER_AGENT)
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException("Audius returned HTTP $code")
            }
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.audius.co"
        const val PAGE_SIZE = 20
        const val APP_NAME = "DynamicPlayer"

        private const val USER_AGENT =
            "DynamicPlayer/0.3 (https://github.com/OPTIMALGLADIUS/Dynamic-Player)"
    }
}
