package com.dynamic.musicplayer.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun parsesTimestampsAndComputesEndTimes() {
        val raw = """
            [00:01.00]First line
            [00:03.50]Second line
            [00:06.25]Third line
        """.trimIndent()

        val lyrics = LrcParser.parse(raw, durationMs = 10_000L)

        assertEquals(3, lyrics.lines.size)
        assertEquals(1_000L, lyrics.lines[0].startMs)
        assertEquals(3_500L, lyrics.lines[0].endMs)
        assertEquals(3_500L, lyrics.lines[1].startMs)
        assertEquals(6_250L, lyrics.lines[1].endMs)
        assertEquals(6_250L, lyrics.lines[2].startMs)
        assertEquals(10_000L, lyrics.lines[2].endMs)
    }

    @Test
    fun supportsMultipleTimestampsOnOneLine() {
        val lyrics = LrcParser.parse("[00:10.00][00:20.00]Chorus")

        assertEquals(2, lyrics.lines.size)
        assertEquals(10_000L, lyrics.lines[0].startMs)
        assertEquals(20_000L, lyrics.lines[1].startMs)
        assertEquals("Chorus", lyrics.lines[0].text)
        assertEquals("Chorus", lyrics.lines[1].text)
    }

    @Test
    fun appliesOffsetAndFractionLengths() {
        val lyrics = LrcParser.parse(
            """
                [offset:500]
                [00:01.5]Short fraction
                [00:02.25]Two digit fraction
                [00:03.125]Three digit fraction
            """.trimIndent(),
        )

        assertEquals(2_000L, lyrics.lines[0].startMs)
        assertEquals(2_750L, lyrics.lines[1].startMs)
        assertEquals(3_625L, lyrics.lines[2].startMs)
    }

    @Test
    fun stripsEnhancedWordTags() {
        val lyrics = LrcParser.parse("[00:05.00]<00:05.00>Hello <00:05.50>world")

        assertEquals(1, lyrics.lines.size)
        assertEquals("Hello world", lyrics.lines[0].text)
    }

    @Test
    fun ignoresMetadataAndEmptyLines() {
        val raw = """
            [ar:Some Artist]
            [ti:Some Title]
            [00:01.00]
            [00:02.00]Real line
        """.trimIndent()

        val lyrics = LrcParser.parse(raw)

        assertEquals(1, lyrics.lines.size)
        assertEquals("Real line", lyrics.lines[0].text)
    }

    @Test
    fun returnsEmptyForUnsyncedInput() {
        assertTrue(LrcParser.parse("just some plain lyrics").lines.isEmpty())
        assertTrue(LrcParser.parse("").lines.isEmpty())
    }

    @Test
    fun indexAtFindsActiveLine() {        val lyrics = LrcParser.parse(
            """
                [00:01.00]One
                [00:05.00]Two
                [00:09.00]Three
            """.trimIndent(),
        )

        assertEquals(-1, lyrics.indexAt(500L))
        assertEquals(0, lyrics.indexAt(1_000L))
        assertEquals(0, lyrics.indexAt(4_999L))
        assertEquals(1, lyrics.indexAt(5_000L))
        assertEquals(2, lyrics.indexAt(60_000L))
        assertEquals("Two", lyrics.lineAt(5_500L)?.text)
        assertNull(lyrics.lineAt(0L))
    }

    @Test
    fun parsesWordLevelTimings() {
        val lyrics = LrcParser.parse(
            "[00:12.00]<00:12.00>Hello <00:12.50>big <00:13.00>world",
            durationMs = 15_000L,
        )

        assertEquals(1, lyrics.lines.size)
        val line = lyrics.lines[0]
        assertTrue(line.isWordSynced)
        assertTrue(lyrics.hasWordSync)
        assertEquals("Hello big world", line.text)
        assertEquals(3, line.words.size)
        assertEquals(12_000L, line.words[0].startMs)
        assertEquals(12_500L, line.words[0].endMs)
        assertEquals(12_500L, line.words[1].startMs)
        assertEquals(13_000L, line.words[1].endMs)
        assertEquals(15_000L, line.words[2].endMs)

        assertEquals(0f, line.words[0].progressAt(11_000L), 0.001f)
        assertEquals(0.5f, line.words[0].progressAt(12_250L), 0.001f)
        assertEquals(1f, line.words[0].progressAt(13_000L), 0.001f)
    }

    @Test
    fun plainLinesHaveNoWordTimings() {
        val lyrics = LrcParser.parse(
            """
                [00:01.00]Plain line
                [00:04.00]Another line
            """.trimIndent(),
        )

        assertEquals(2, lyrics.lines.size)
        assertTrue(lyrics.lines.all { it.words.isEmpty() })
        assertFalse(lyrics.hasWordSync)
    }

    @Test
    fun mixedLinesKeepWordTimingsOnlyWherePresent() {
        val lyrics = LrcParser.parse(
            """
                [00:01.00]Plain line
                [00:04.00]<00:04.00>Word <00:04.50>synced
            """.trimIndent(),
        )

        assertEquals(2, lyrics.lines.size)
        assertFalse(lyrics.lines[0].isWordSynced)
        assertTrue(lyrics.lines[1].isWordSynced)
        assertEquals("Word synced", lyrics.lines[1].text)
        assertTrue(lyrics.hasWordSync)
    }

    @Test
    fun repeatedTimestampsDuplicateWordTimings() {
        val lyrics = LrcParser.parse(
            "[00:01.00][00:11.00]<00:01.00>Hello <00:01.50>world",
            durationMs = 20_000L,
        )

        assertEquals(2, lyrics.lines.size)
        assertEquals(1_000L, lyrics.lines[0].words[0].startMs)
        assertEquals(1_500L, lyrics.lines[0].words[1].startMs)
        assertEquals(11_000L, lyrics.lines[1].words[0].startMs)
        assertEquals(11_500L, lyrics.lines[1].words[1].startMs)
    }

    @Test
    fun wordOffsetTagIsApplied() {
        val lyrics = LrcParser.parse(
            """
                [offset:500]
                [00:01.00]<00:01.00>Hello <00:01.50>world
            """.trimIndent(),
        )

        assertEquals(1_500L, lyrics.lines[0].words[0].startMs)
        assertEquals(2_000L, lyrics.lines[0].words[1].startMs)
    }

    @Test
    fun supportsRelativeWordTags() {
        val lyrics = LrcParser.parse(
            "[00:12.00]<00:00.50>Hello <00:01.00>world",
            durationMs = 20_000L,
        )

        assertEquals(12_500L, lyrics.lines[0].words[0].startMs)
        assertEquals(13_000L, lyrics.lines[0].words[1].startMs)
    }
}
