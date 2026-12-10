package com.optimalgladius.dynamicplayer.lyrics

import org.junit.Assert.assertEquals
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
    fun indexAtFindsActiveLine() {
        val lyrics = LrcParser.parse(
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
}
