package com.dynamic.musicplayer.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeMusicClientTest {

    @Test
    fun `parses a search result into a streamable track`() {
        val tracks = YouTubeMusicClient.parseSearch(SEARCH_RESPONSE)

        assertEquals(1, tracks.size)
        val track = tracks.single()
        assertEquals("vid123", track.videoId)
        assertEquals("Test Song", track.title)
        assertEquals("Artist A, Artist B", track.artist)
        assertEquals("Test Album", track.album)
        assertEquals(245_000L, track.durationMs)
        assertEquals("https://img.example/large=w480-h480-l90-rj", track.artworkUrl)
    }

    @Test
    fun `parses home carousels and ignores albums and playlists`() {
        val tracks = YouTubeMusicClient.parseHome(HOME_RESPONSE)

        assertEquals(listOf("one", "two"), tracks.map { it.videoId })
        assertEquals("First Track", tracks[0].title)
        assertEquals("First Artist", tracks[0].artist)
        assertEquals(185_000L, tracks[0].durationMs)
        assertEquals("YouTube Music", tracks[1].artist)
        assertEquals(0L, tracks[1].durationMs)
    }

    @Test
    fun `deduplicates tracks and skips entries without ids or titles`() {
        val tracks = YouTubeMusicClient.parseSearch(SEARCH_RESPONSE_WITH_DUPLICATES)

        assertEquals(listOf("dup"), tracks.map { it.videoId })
        assertEquals("Duplicate", tracks.single().title)
    }

    @Test
    fun `returns empty list for malformed responses`() {
        assertTrue(YouTubeMusicClient.parseSearch("not json").isEmpty())
        assertTrue(YouTubeMusicClient.parseSearch("[]").isEmpty())
        assertTrue(YouTubeMusicClient.parseSearch("""{"contents": null}""").isEmpty())
        assertTrue(YouTubeMusicClient.parseHome("{}").isEmpty())
    }

    @Test
    fun `prefers the AAC 140 stream and falls back to the best bitrate`() {
        val url = YouTubeMusicClient.selectAudioUrl(PLAYER_RESPONSE)
        assertEquals("https://cdn.example/audio-140", url)
        assertEquals(
            "https://cdn.example/audio-251",
            YouTubeMusicClient.selectAudioUrl(PLAYER_RESPONSE_NO_140),
        )

        val onlyFallback = YouTubeMusicClient.selectAudioUrl(
            """
            {
              "playabilityStatus": { "status": "OK" },
              "streamingData": {
                "adaptiveFormats": [
                  {
                    "itag": 251,
                    "mimeType": "audio/webm; codecs=\"opus\"",
                    "bitrate": 160000,
                    "url": "https://cdn.example/audio-251"
                  }
                ]
              }
            }
            """.trimIndent(),
        )
        assertEquals("https://cdn.example/audio-251", onlyFallback)
    }

    @Test
    fun `respects the selected stream quality`() {
        assertEquals(
            "https://cdn.example/audio-140",
            YouTubeMusicClient.selectAudioUrl(
                PLAYER_RESPONSE,
                YouTubeMusicClient.StreamQuality.HIGH,
            ),
        )
        assertEquals(
            "https://cdn.example/audio-251",
            YouTubeMusicClient.selectAudioUrl(
                PLAYER_RESPONSE,
                YouTubeMusicClient.StreamQuality.BALANCED,
            ),
        )
        assertEquals(
            "https://cdn.example/audio-249",
            YouTubeMusicClient.selectAudioUrl(
                PLAYER_RESPONSE_NO_140,
                YouTubeMusicClient.StreamQuality.SAVER,
            ),
        )
    }

    @Test
    fun `rejects gated or cipher-only player responses`() {
        val gated = """
            {
              "playabilityStatus": {
                "status": "LOGIN_REQUIRED",
                "reason": "Sign in to confirm you're not a bot"
              }
            }
        """.trimIndent()

        assertNull(YouTubeMusicClient.selectAudioUrl(gated))
        assertEquals(
            "Sign in to confirm you're not a bot",
            YouTubeMusicClient.playabilityError(gated),
        )

        val cipherOnly = """
            {
              "playabilityStatus": { "status": "OK" },
              "streamingData": {
                "adaptiveFormats": [
                  {
                    "itag": 140,
                    "mimeType": "audio/mp4",
                    "bitrate": 128000,
                    "signatureCipher": "s=abc&url=https%3A%2F%2Fcdn.example%2Fenciphered"
                  }
                ]
              }
            }
        """.trimIndent()

        assertNull(YouTubeMusicClient.selectAudioUrl(cipherOnly))
        assertNull(YouTubeMusicClient.playabilityError(cipherOnly))
    }

    @Test
    fun `wears the streaming client of the url when fetching its bytes`() {
        val visionOs = YouTubeMusicClient.headersForStreamUrl(
            "https://rr1---sn-abc.googlevideo.com/videoplayback?c=VISIONOS&itag=140",
        )
        assertTrue(
            visionOs.getValue("User-Agent").startsWith("com.google.ios.youtube/"),
        )

        val vr = YouTubeMusicClient.headersForStreamUrl(
            "https://rr2---sn-abc.googlevideo.com/videoplayback?c=ANDROID_VR&itag=140",
        )
        assertTrue(
            vr.getValue("User-Agent").startsWith("com.google.android.apps.youtube.vr.oculus/"),
        )

        val unknown = YouTubeMusicClient.headersForStreamUrl(
            "https://rr3---sn-abc.googlevideo.com/videoplayback?itag=140",
        )
        assertEquals(visionOs.getValue("User-Agent"), unknown.getValue("User-Agent"))
    }

    @Test
    fun `builds and parses the custom media uri`() {
        val uri = YouTubeMusicClient.mediaUri("abc_123-XYZ")
        assertEquals("ytmusic://track/abc_123-XYZ", uri)
        assertEquals("abc_123-XYZ", YouTubeMusicClient.mediaRef(uri)?.videoId)
        assertNull(YouTubeMusicClient.mediaRef("https://example.com/audio.mp3"))
        assertNull(YouTubeMusicClient.mediaRef("ytmusic://track/"))
    }

    private companion object {
        fun artistRun(name: String, pageType: String = "MUSIC_PAGE_TYPE_ARTIST"): String =
            """
            {
              "text": "$name",
              "navigationEndpoint": {
                "browseEndpoint": {
                  "browseEndpointContextSupportedConfigs": {
                    "browseEndpointContextMusicConfig": { "pageType": "$pageType" }
                  }
                }
              }
            }
            """.trimIndent()

        fun track(
            videoId: String,
            title: String,
            metadata: String,
            duration: String? = null,
        ): String = """
            {
              "musicResponsiveListItemRenderer": {
                "thumbnail": {
                  "musicThumbnailRenderer": {
                    "thumbnail": {
                      "thumbnails": [
                        {
                          "url": "https://img.example/small=w60-h60-l90-rj",
                          "width": 60,
                          "height": 60
                        },
                        {
                          "url": "https://img.example/large=w120-h120-l90-rj",
                          "width": 120,
                          "height": 120
                        }
                      ]
                    }
                  }
                },
                "overlay": {
                  "musicItemThumbnailOverlayRenderer": {
                    "content": {
                      "musicPlayButtonRenderer": {
                        "playNavigationEndpoint": {
                          "watchEndpoint": { "videoId": "$videoId" }
                        }
                      }
                    }
                  }
                },
                "flexColumns": [
                  {
                    "musicResponsiveListItemFlexColumnRenderer": {
                      "text": { "runs": [ { "text": "$title" } ] }
                    }
                  },
                  {
                    "musicResponsiveListItemFlexColumnRenderer": {
                      "text": { "runs": [ $metadata ] }
                    }
                  }
                ],
                "fixedColumns": [
                  {
                    "musicResponsiveListItemFixedColumnRenderer": {
                      "text": { "runs": [ { "text": "${duration ?: ""}" } ] }
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        val SEARCH_RESPONSE = """
            {
              "contents": {
                "tabbedSearchResultsRenderer": {
                  "tabs": [
                    {
                      "tabRenderer": {
                        "content": {
                          "sectionListRenderer": {
                            "contents": [
                              {
                                "musicShelfRenderer": {
                                  "contents": [
                                    ${track(
                                        "vid123",
                                        "Test Song",
                                        artistRun("Artist A") + "," +
                                            artistRun("Artist B") + "," +
                                            artistRun("Test Album", "MUSIC_PAGE_TYPE_ALBUM") + "," +
                                            """{ "text": "4:05" }""",
                                        "4:05",
                                    )},
                                    {
                                      "musicTwoRowItemRenderer": {
                                        "title": { "runs": [ { "text": "An album" } ] }
                                      }
                                    }
                                  ]
                                }
                              }
                            ]
                          }
                        }
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val HOME_RESPONSE = """
            {
              "contents": {
                "singleColumnBrowseResultsRenderer": {
                  "tabs": [
                    {
                      "tabRenderer": {
                        "content": {
                          "sectionListRenderer": {
                            "contents": [
                              {
                                "musicCarouselShelfRenderer": {
                                  "contents": [
                                    ${track(
                                        "one",
                                        "First Track",
                                        artistRun("First Artist"),
                                        "3:05",
                                    )}
                                  ]
                                }
                              },
                              {
                                "musicCarouselShelfRenderer": {
                                  "contents": [
                                    {
                                      "musicTwoRowItemRenderer": {
                                        "title": { "runs": [ { "text": "Playlist" } ] }
                                      }
                                    },
                                    ${track("two", "Second Track", "")}
                                  ]
                                }
                              }
                            ]
                          }
                        }
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val SEARCH_RESPONSE_WITH_DUPLICATES = """
            {
              "contents": {
                "singleColumnBrowseResultsRenderer": {
                  "contents": [
                    ${track("dup", "Duplicate", artistRun("Artist"), "1:00")},
                    ${track("dup", "Duplicate", artistRun("Artist"), "1:00")},
                    ${track("", "No id", artistRun("Artist"), "1:00")},
                    ${track("blank", "", artistRun("Artist"), "1:00")}
                  ]
                }
              }
            }
        """.trimIndent()

        val PLAYER_RESPONSE = """
            {
              "playabilityStatus": { "status": "OK" },
              "streamingData": {
                "adaptiveFormats": [
                  {
                    "itag": 251,
                    "mimeType": "audio/webm; codecs=\"opus\"",
                    "bitrate": 160000,
                    "url": "https://cdn.example/audio-251"
                  },
                  {
                    "itag": 137,
                    "mimeType": "video/mp4",
                    "bitrate": 2000000,
                    "url": "https://cdn.example/video-137"
                  },
                  {
                    "itag": 140,
                    "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"",
                    "bitrate": 129000,
                    "url": "https://cdn.example/audio-140"
                  }
                ]
              }
            }
        """.trimIndent()

        val PLAYER_RESPONSE_NO_140 = """
            {
              "playabilityStatus": { "status": "OK" },
              "streamingData": {
                "adaptiveFormats": [
                  {
                    "itag": 249,
                    "mimeType": "audio/webm; codecs=\"opus\"",
                    "bitrate": 50000,
                    "url": "https://cdn.example/audio-249"
                  },
                  {
                    "itag": 251,
                    "mimeType": "audio/webm; codecs=\"opus\"",
                    "bitrate": 160000,
                    "url": "https://cdn.example/audio-251"
                  }
                ]
              }
            }
        """.trimIndent()
    }
}
