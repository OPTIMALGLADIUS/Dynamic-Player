package com.dynamic.musicplayer.online

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * Minimal YouTube Music client built on the public InnerTube endpoints.
 *
 * Search and browse use the `WEB_REMIX` client, which returns the normal
 * YouTube Music catalog. Stream URLs are resolved with `VISIONOS`, which returns
 * direct `googlevideo.com` URLs for the whole file, so no JavaScript signature
 * deciphering is needed. `ANDROID_VR` is used as a fallback if the VISIONOS
 * response contains no usable formats.
 *
 * This is an unofficial client. It needs no account and only reads public
 * catalog data, but it can break when YouTube changes its private API.
 */
object YouTubeMusicClient {

    const val SCHEME = "ytmusic"

    private const val ORIGIN = "https://music.youtube.com"
    private const val API = "$ORIGIN/youtubei/v1"

    private const val WEB_REMIX_VERSION = "1.20260213.01.00"
    private const val WEB_REMIX_CLIENT_ID = "67"
    private const val ANDROID_VR_VERSION = "1.65.10"
    private const val ANDROID_VR_CLIENT_ID = "28"
    private const val VISIONOS_VERSION = "1.02"
    private const val VISIONOS_CLIENT_ID = "101"

    private const val WEB_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"
    private const val VR_USER_AGENT =
        "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; " +
            "eureka-user Build/SQ3A.220605.009.A1) gzip"
    private const val VISIONOS_USER_AGENT =
        "com.google.ios.youtube/1.02 (Macintosh; Intel Mac OS X 10_15_4) " +
            "AppleWebKit/605.1.15 (KHTML, like Gecko)"

    /** The SONGS filter for `music.youtube.com` search. */
    private const val SONG_SEARCH_PARAMS = "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D"

    private const val CACHE_TTL_MS = 30 * 60 * 1000L
    private const val CACHE_SAFETY_MS = 60 * 1000L

    @Volatile
    private var visitorId: String? = null

    private val streamCache = ConcurrentHashMap<String, CachedStream>()

    data class MediaRef(val videoId: String)

    enum class StreamQuality(val pref: String, val label: String) {
        HIGH("high", "High"),
        BALANCED("balanced", "Balanced"),
        SAVER("saver", "Data saver"),
        ;

        companion object {
            fun from(value: String): StreamQuality =
                entries.firstOrNull { it.pref == value } ?: HIGH
        }
    }

    /**
     * A playable audio URL plus the headers its bytes must be requested with. googlevideo ties a
     * stream URL to the client that minted it (its `c=`/`cver=` query parameters) and throttles or
     * refuses requests that do not look like that client.
     */
    data class Stream(val url: String, val headers: Map<String, String>)

    private data class CachedStream(val stream: Stream, val expiresAtMs: Long)

    fun mediaUri(videoId: String): String = "$SCHEME://track/$videoId"

    fun mediaRef(uri: String): MediaRef? {
        if (!uri.startsWith("$SCHEME://")) return null
        val videoId = uri.substringAfterLast('/').trim()
        return videoId.takeIf { it.isNotEmpty() }?.let(::MediaRef)
    }

    suspend fun home(): List<OnlineTrack> = withContext(Dispatchers.IO) {
        val body = post(
            endpoint = "browse",
            payload = JSONObject()
                .put("browseId", "FEmusic_home")
                .put("context", webRemixContext()),
            clientId = WEB_REMIX_CLIENT_ID,
            clientVersion = WEB_REMIX_VERSION,
            userAgent = WEB_USER_AGENT,
        )
        parseHome(body)
    }

    suspend fun search(query: String): List<OnlineTrack> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        return withContext(Dispatchers.IO) {
            val body = post(
                endpoint = "search",
                payload = JSONObject()
                    .put("query", trimmed)
                    .put("params", SONG_SEARCH_PARAMS)
                    .put("context", webRemixContext()),
                clientId = WEB_REMIX_CLIENT_ID,
                clientVersion = WEB_REMIX_VERSION,
                userAgent = WEB_USER_AGENT,
            )
            parseSearch(body)
        }
    }

    /**
     * Resolves a playable audio stream for [videoId]. This blocks, so it must only
     * be called from a background thread (ExoPlayer calls its data source on a
     * loading thread).
     *
     * VISIONOS is tried first because it is the client that actually serves the whole file.
     * ANDROID_VR is only a fallback: its URLs are capped at roughly the first megabyte, after
     * which googlevideo answers 403.
     */
    fun resolveStream(
        videoId: String,
        quality: StreamQuality = StreamQuality.HIGH,
    ): Stream {
        val cacheKey = "$videoId:${quality.pref}"
        streamCache[cacheKey]?.let { cached ->
            if (cached.expiresAtMs > System.currentTimeMillis()) return cached.stream
        }

        ensureVisitorId()

        val url = resolveWithVisionOs(videoId, quality) ?: resolveWithAndroidVr(videoId, quality)
            ?: throw IOException("No playable audio stream was returned for this track")

        val stream = Stream(url = url, headers = headersForStreamUrl(url))
        val expiry = expiryFromUrl(url)
        streamCache[cacheKey] = CachedStream(
            stream = stream,
            expiresAtMs = expiry ?: (System.currentTimeMillis() + CACHE_TTL_MS),
        )
        return stream
    }

    fun clearStreamCache() {
        streamCache.clear()
    }

    private fun resolveWithVisionOs(videoId: String, quality: StreamQuality): String? = runCatching {
        val body = post(
            endpoint = "player",
            payload = JSONObject()
                .put("videoId", videoId)
                .put("contentCheckOk", true)
                .put("racyCheckOk", true)
                .put("context", visionOsContext()),
            clientId = VISIONOS_CLIENT_ID,
            clientVersion = VISIONOS_VERSION,
            userAgent = VISIONOS_USER_AGENT,
            visitor = visitorId,
        )
        selectAudioUrl(body, quality)
    }.getOrNull()

    private fun resolveWithAndroidVr(videoId: String, quality: StreamQuality): String? = runCatching {
        val body = post(
            endpoint = "player",
            payload = JSONObject()
                .put("videoId", videoId)
                .put("contentCheckOk", true)
                .put("racyCheckOk", true)
                .put("context", androidVrContext()),
            clientId = ANDROID_VR_CLIENT_ID,
            clientVersion = ANDROID_VR_VERSION,
            userAgent = VR_USER_AGENT,
            visitor = visitorId,
        )
        selectAudioUrl(body, quality)
    }.getOrNull()

    /**
     * Headers a googlevideo URL must be fetched with, derived from the client baked into the URL.
     * Native clients send no Origin/Referer, so only the User-Agent is needed here.
     */
    internal fun headersForStreamUrl(url: String): Map<String, String> {
        val client = CLIENT_PARAM.find(url)?.groupValues?.get(1)?.uppercase()
        val userAgent = if (client == "ANDROID_VR") VR_USER_AGENT else VISIONOS_USER_AGENT
        return mapOf("User-Agent" to userAgent)
    }

    private fun ensureVisitorId() {
        if (!visitorId.isNullOrBlank()) return
        runCatching {
            post(
                endpoint = "browse",
                payload = JSONObject()
                    .put("browseId", "FEmusic_home")
                    .put("context", webRemixContext()),
                clientId = WEB_REMIX_CLIENT_ID,
                clientVersion = WEB_REMIX_VERSION,
                userAgent = WEB_USER_AGENT,
            )
        }
    }

    private fun post(
        endpoint: String,
        payload: JSONObject,
        clientId: String,
        clientVersion: String,
        userAgent: String,
        visitor: String? = null,
    ): String {
        val url = URL("$API/$endpoint?prettyPrint=false")
        val connection = url.openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 20_000
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            connection.setRequestProperty("X-YouTube-Client-Name", clientId)
            connection.setRequestProperty("X-YouTube-Client-Version", clientVersion)
            connection.setRequestProperty("X-Origin", ORIGIN)
            connection.setRequestProperty("Referer", "$ORIGIN/")
            connection.setRequestProperty("User-Agent", userAgent)
            visitor?.takeIf { it.isNotBlank() }?.let {
                connection.setRequestProperty("X-Goog-Visitor-Id", it)
            }

            connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IOException("YouTube Music returned HTTP $code")
            }
            rememberVisitor(body)
            body
        } finally {
            connection.disconnect()
        }
    }

    private fun rememberVisitor(body: String) {
        val next = runCatching {
            JSONObject(body)
                .optJSONObject("responseContext")
                ?.optString("visitorData")
                ?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: return
        visitorId = next
    }

    private fun webRemixContext(): JSONObject = JSONObject().put(
        "client",
        JSONObject()
            .put("clientName", "WEB_REMIX")
            .put("clientVersion", WEB_REMIX_VERSION)
            .put("hl", "en")
            .put("gl", "US"),
    )

    private fun androidVrContext(): JSONObject = JSONObject().put(
        "client",
        JSONObject()
            .put("clientName", "ANDROID_VR")
            .put("clientVersion", ANDROID_VR_VERSION)
            .put("osName", "Android")
            .put("osVersion", "12L")
            .put("deviceMake", "Oculus")
            .put("deviceModel", "Quest 3")
            .put("androidSdkVersion", "32")
            .put("hl", "en")
            .put("gl", "US")
            .put("visitorData", visitorId.orEmpty()),
    )

    private fun visionOsContext(): JSONObject = JSONObject().put(
        "client",
        JSONObject()
            .put("clientName", "VISIONOS")
            .put("clientVersion", VISIONOS_VERSION)
            .put("osName", "visionOS")
            .put("osVersion", "1.3.21O771")
            .put("deviceMake", "Apple")
            .put("deviceModel", "RealityDevice14,1")
            .put("hl", "en")
            .put("gl", "US")
            .put("visitorData", visitorId.orEmpty()),
    )

    // ---------------------------------------------------------------- parsing

    internal fun parseHome(body: String): List<OnlineTrack> {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        val sections = root
            .optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents")
            ?: return emptyList()

        val found = mutableListOf<OnlineTrack>()
        val seen = mutableSetOf<String>()
        for (index in 0 until sections.length()) {
            val carousel = sections.optJSONObject(index)
                ?.optJSONObject("musicCarouselShelfRenderer")
                ?: continue
            collectResponsiveTracks(carousel.optJSONArray("contents"), found, seen)
        }
        return found
    }

    internal fun parseSearch(body: String): List<OnlineTrack> {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        val found = mutableListOf<OnlineTrack>()
        val seen = mutableSetOf<String>()
        collectResponsiveTracks(root, found, seen)
        return found
    }

    /**
     * Walks the response in document order and collects every
     * `musicResponsiveListItemRenderer` (the row renderer used for songs).
     */
    private fun collectResponsiveTracks(
        value: Any?,
        out: MutableList<OnlineTrack>,
        seen: MutableSet<String>,
    ) {
        when (value) {
            is JSONObject -> {
                val renderer = value.optJSONObject("musicResponsiveListItemRenderer")
                if (renderer != null) {
                    parseResponsiveTrack(renderer)?.let { track ->
                        if (seen.add(track.videoId)) out += track
                    }
                }
                val keys = value.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key == "musicResponsiveListItemRenderer") continue
                    collectResponsiveTracks(value.opt(key), out, seen)
                }
            }

            is JSONArray -> {
                for (index in 0 until value.length()) {
                    collectResponsiveTracks(value.opt(index), out, seen)
                }
            }
        }
    }

    private fun parseResponsiveTrack(renderer: JSONObject): OnlineTrack? {
        val flexColumns = renderer.optJSONArray("flexColumns") ?: return null
        val titleRuns = flexColumns
            .optJSONObject(0)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.optJSONArray("runs")
            ?: return null

        var videoId = renderer
            .optJSONObject("overlay")
            ?.optJSONObject("musicItemThumbnailOverlayRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("musicPlayButtonRenderer")
            ?.optJSONObject("playNavigationEndpoint")
            ?.optJSONObject("watchEndpoint")
            ?.optString("videoId")
            .orEmpty()

        if (videoId.isBlank()) {
            videoId = firstWatchId(titleRuns)
        }
        if (videoId.isBlank()) {
            videoId = renderer.optJSONObject("playlistItemData")
                ?.optString("videoId")
                .orEmpty()
        }
        if (videoId.isBlank()) return null

        val title = runsText(titleRuns).trim()
        if (title.isEmpty()) return null

        val metadataRuns = mutableListOf<JSONObject>()
        for (index in 1 until flexColumns.length()) {
            val runs = flexColumns
                .optJSONObject(index)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")
                ?.optJSONArray("runs")
            if (runs != null) {
                for (runIndex in 0 until runs.length()) {
                    runs.optJSONObject(runIndex)?.let { metadataRuns += it }
                }
            }
        }

        val artists = metadataRuns
            .filter { it.pageType() == "MUSIC_PAGE_TYPE_ARTIST" }
            .map { it.optString("text") }
            .filter { it.isNotBlank() }
            .joinToString(", ")
            .ifBlank {
                metadataRuns.firstOrNull { run ->
                    val text = run.optString("text").trim()
                    text.isNotBlank() && !text.isSeparator() && !text.isDuration()
                }?.optString("text")?.trim().orEmpty()
            }
            .ifBlank { "YouTube Music" }

        val album = metadataRuns
            .firstOrNull { it.pageType() == "MUSIC_PAGE_TYPE_ALBUM" }
            ?.optString("text")
            ?.trim()
            .orEmpty()

        val durationMs = durationFrom(renderer, metadataRuns)
        val artwork = renderer
            .optJSONObject("thumbnail")
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
            ?.largestThumbnail()

        return OnlineTrack(
            videoId = videoId,
            title = title,
            artist = artists,
            album = album,
            durationMs = durationMs,
            artworkUrl = artwork,
        )
    }

    private fun JSONObject.pageType(): String? = optJSONObject("navigationEndpoint")
        ?.optJSONObject("browseEndpoint")
        ?.optJSONObject("browseEndpointContextSupportedConfigs")
        ?.optJSONObject("browseEndpointContextMusicConfig")
        ?.optString("pageType")
        ?.takeIf { it.isNotBlank() }

    private fun runsText(runs: JSONArray): String = buildString {
        for (index in 0 until runs.length()) {
            append(runs.optJSONObject(index)?.optString("text").orEmpty())
        }
    }

    private fun firstWatchId(runs: JSONArray): String {
        for (index in 0 until runs.length()) {
            val id = runs.optJSONObject(index)
                ?.optJSONObject("navigationEndpoint")
                ?.optJSONObject("watchEndpoint")
                ?.optString("videoId")
                .orEmpty()
            if (id.isNotBlank()) return id
        }
        return ""
    }

    private fun durationFrom(renderer: JSONObject, metadataRuns: List<JSONObject>): Long {
        val fixed = renderer.optJSONArray("fixedColumns")
            ?.optJSONObject(0)
            ?.optJSONObject("musicResponsiveListItemFixedColumnRenderer")
            ?.optJSONObject("text")
            ?.optJSONArray("runs")
        val fixedMs = fixed?.let { parseDurationMs(runsText(it)) } ?: 0L
        if (fixedMs > 0L) return fixedMs

        val fallback = metadataRuns.asReversed()
            .firstOrNull { it.optString("text").isDuration() }
            ?.optString("text")
            ?.trim()
            .orEmpty()
        return parseDurationMs(fallback)
    }

    private fun parseDurationMs(value: String): Long {
        val match = DURATION_REGEX.matchEntire(value.trim()) ?: return 0L
        val hours = match.groupValues[1].toLongOrNull() ?: 0L
        val minutes = match.groupValues[2].toLongOrNull() ?: 0L
        val seconds = match.groupValues[3].toLongOrNull() ?: 0L
        return ((hours * 60 + minutes) * 60 + seconds) * 1000L
    }

    private fun JSONArray.largestThumbnail(): String? {
        var best: String? = null
        var bestArea = -1
        for (index in 0 until length()) {
            val thumb = optJSONObject(index) ?: continue
            val url = thumb.optString("url").takeIf { it.startsWith("https://") } ?: continue
            val area = thumb.optInt("width", 0) * thumb.optInt("height", 0)
            if (area > bestArea) {
                best = url
                bestArea = area
            }
        }
        return best?.let(::upscaleArtwork)
    }

    private fun upscaleArtwork(url: String): String =
        url.replace(Regex("=w\\d+-h\\d+"), "=w480-h480")

    internal fun selectAudioUrl(
        body: String,
        quality: StreamQuality = StreamQuality.HIGH,
    ): String? {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val status = root.optJSONObject("playabilityStatus")?.optString("status")
        if (status != "OK") return null

        val formats = root
            .optJSONObject("streamingData")
            ?.optJSONArray("adaptiveFormats")
            ?: return null

        val candidates = mutableListOf<AudioFormat>()
        for (index in 0 until formats.length()) {
            val format = formats.optJSONObject(index) ?: continue
            val mime = format.optString("mimeType")
            if (!mime.startsWith("audio/")) continue
            val url = format.optString("url").takeIf { it.startsWith("https://") } ?: continue
            candidates += AudioFormat(
                itag = format.optInt("itag", -1),
                bitrate = format.optInt("bitrate", 0),
                url = url,
            )
        }
        if (candidates.isEmpty()) return null

        val preference = when (quality) {
            StreamQuality.HIGH -> listOf(140, 251, 250, 249, 139, 141)
            StreamQuality.BALANCED -> listOf(251, 250, 140, 249, 139, 141)
            StreamQuality.SAVER -> listOf(249, 250, 251, 140, 139, 141)
        }
        val preferred = preference.firstNotNullOfOrNull { preferredItag ->
            candidates.firstOrNull { it.itag == preferredItag }
        }
        return preferred?.url ?: if (quality == StreamQuality.SAVER) {
            candidates.minByOrNull { it.bitrate }?.url
        } else {
            candidates.maxByOrNull { it.bitrate }?.url
        }
    }

    internal fun playabilityError(body: String): String? {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val status = root.optJSONObject("playabilityStatus") ?: return null
        if (status.optString("status") == "OK") return null
        return status.optString("reason")
            .takeIf { it.isNotBlank() }
            ?: status.optString("status").takeIf { it.isNotBlank() }
    }

    private fun expiryFromUrl(url: String): Long? {
        val expire = Regex("[?&]expire=(\\d+)").find(url)?.groupValues?.get(1)?.toLongOrNull()
            ?: return null
        return expire * 1000L - CACHE_SAFETY_MS
    }

    private fun String.isDuration(): Boolean = DURATION_REGEX.matches(trim())

    private fun String.isSeparator(): Boolean {
        val trimmed = trim()
        return trimmed == "•" || trimmed == "," || trimmed == "·" || trimmed == "-"
    }

    private data class AudioFormat(val itag: Int, val bitrate: Int, val url: String)

    private val DURATION_REGEX = Regex("^(?:(\\d+):)?(\\d{1,2}):(\\d{2})$")

    /** The `c=` query parameter naming the client that minted a googlevideo URL. */
    private val CLIENT_PARAM = Regex("[?&]c=([^&]+)")
}
