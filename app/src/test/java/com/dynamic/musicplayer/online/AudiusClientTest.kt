package com.dynamic.musicplayer.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudiusClientTest {

    private val client = AudiusClient("https://api.example.test")

    @Test
    fun `parses playable tracks and builds stream urls`() {
        val tracks = client.parseTracks(
            """
            {
              "data": [
                {
                  "id": "abc123",
                  "title": "  Test Song  ",
                  "duration": 215,
                  "is_streamable": true,
                  "genre": "Electronic",
                  "user": { "name": "Test Artist" },
                  "artwork": {
                    "150x150": "https://img.example/150.jpg",
                    "480x480": "https://img.example/480.jpg"
                  }
                }
              ]
            }
            """.trimIndent(),
        )

        assertEquals(1, tracks.size)
        val track = tracks.single()
        assertEquals("abc123", track.id)
        assertEquals("Test Song", track.title)
        assertEquals("Test Artist", track.artist)
        assertEquals("Electronic", track.genre)
        assertEquals(215_000L, track.durationMs)
        assertEquals("https://img.example/480.jpg", track.artworkUrl)
        assertEquals(
            "https://api.example.test/v1/tracks/abc123/stream?app_name=DynamicPlayer",
            track.streamUrl,
        )
    }

    @Test
    fun `skips unavailable, deleted, and id-less tracks`() {
        val tracks = client.parseTracks(
            """
            {
              "data": [
                { "id": "ok", "title": "Playable", "duration": 10, "is_streamable": true },
                { "id": "blocked", "title": "Blocked", "is_streamable": false },
                { "id": "deleted", "title": "Deleted", "is_delete": true },
                { "id": "", "title": "No id" }
              ]
            }
            """.trimIndent(),
        )

        assertEquals(listOf("ok"), tracks.map { it.id })
    }

    @Test
    fun `falls back to smaller artwork and default artist`() {
        val tracks = client.parseTracks(
            """
            {
              "data": [
                {
                  "id": "fallback",
                  "title": "Fallback",
                  "duration": 0,
                  "user": null,
                  "artwork": { "150x150": "https://img.example/small.jpg" }
                },
                {
                  "id": "noart",
                  "title": "No artwork",
                  "user": { "name": "" },
                  "artwork": null
                }
              ]
            }
            """.trimIndent(),
        )

        assertEquals(2, tracks.size)
        assertEquals("https://img.example/small.jpg", tracks[0].artworkUrl)
        assertEquals(0L, tracks[0].durationMs)
        assertEquals("Audius artist", tracks[1].artist)
        assertNull(tracks[1].artworkUrl)
    }

    @Test
    fun `returns empty list for malformed responses`() {
        assertTrue(client.parseTracks("not json").isEmpty())
        assertTrue(client.parseTracks("[]").isEmpty())
        assertTrue(client.parseTracks("""{"data": null}""").isEmpty())
        assertTrue(client.parseTracks("""{"data": {}}""").isEmpty())
    }
}
