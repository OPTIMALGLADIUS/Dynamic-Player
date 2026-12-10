package com.dynamic.musicplayer.lyrics

/**
 * Parser for LRC lyrics, including enhanced word-level timings.
 *
 * Supported:
 *  - `[mm:ss]`, `[mm:ss.xx]`, `[mm:ss.xxx]`, `[m:ss.xx]`
 *  - multiple line timestamps on one line
 *  - `[offset:+-ms]`
 *  - enhanced LRC word tags such as
 *    `[00:12.34]<00:12.34>Hello <00:12.80>world`
 *
 * A line with word tags becomes karaoke-synced ([LyricLine.words] is not
 * empty). Plain lines stay line-synced so they can be shown without a
 * fake progressive fill.
 */
object LrcParser {
    private val TIMESTAMP = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val OFFSET_TAG = Regex("""\[offset:\s*([+-]?\d+)]""", RegexOption.IGNORE_CASE)
    private val WORD_TAG = Regex("""<(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?>""")

    fun parse(raw: String, durationMs: Long = 0L): Lyrics {
        if (raw.isBlank()) return Lyrics(emptyList())

        val globalOffset = OFFSET_TAG.find(raw)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val parsedLines = mutableListOf<ParsedLine>()

        raw.lineSequence().forEach { line ->
            val stamps = TIMESTAMP.findAll(line).toList()
            if (stamps.isEmpty()) return@forEach

            val textStart = stamps.last().range.last + 1
            if (textStart > line.length) return@forEach

            val lineStarts = stamps.mapNotNull { timestampToMs(it, globalOffset) }
            if (lineStarts.isEmpty()) return@forEach

            val remainder = line.substring(textStart)
            val words = parseWords(remainder, globalOffset)
            val text = if (words.isEmpty()) {
                WORD_TAG.replace(remainder, "").trim()
            } else {
                words.joinToString(" ") { it.text }
            }
            if (text.isEmpty()) return@forEach

            parsedLines += ParsedLine(starts = lineStarts, text = text, words = words)
        }

        if (parsedLines.isEmpty()) return Lyrics(emptyList())

        val entries = parsedLines
            .flatMap { parsed -> parsed.starts.map { start -> start to parsed } }
            .sortedBy { it.first }

        val lines = entries.mapIndexed { index, (rawStart, parsed) ->
            val start = rawStart.coerceAtLeast(0L)
            val nextStart = entries.getOrNull(index + 1)?.first?.coerceAtLeast(0L)
            val end = when {
                nextStart != null && nextStart > start -> nextStart
                durationMs > start -> durationMs
                else -> start + DEFAULT_LINE_MS
            }.coerceAtLeast(start + MIN_LINE_MS)

            val baseStart = parsed.starts.minOrNull() ?: start
            val rawWordStarts = parsed.words.map { it.startMs }
            // Enhanced LRC normally stores absolute word times. Some converters
            // emit offsets relative to the line instead, so detect that form.
            val relativeWordStarts = if (
                rawWordStarts.isNotEmpty() && rawWordStarts.all { it < baseStart }
            ) {
                rawWordStarts
            } else {
                rawWordStarts.map { it - baseStart }
            }
            val words = parsed.words.mapIndexed { wordIndex, word ->
                val wordStart = (start + relativeWordStarts[wordIndex]).coerceIn(start, end)
                val nextWordStart = relativeWordStarts.getOrNull(wordIndex + 1)
                    ?.let { start + it }
                    ?: end
                val wordEnd = nextWordStart.coerceIn(wordStart, end)
                LyricWord(
                    startMs = wordStart,
                    endMs = wordEnd.coerceAtLeast(wordStart + 1L),
                    text = word.text,
                )
            }

            LyricLine(startMs = start, endMs = end, text = parsed.text, words = words)
        }

        return Lyrics(lines)
    }

    private data class ParsedLine(
        val starts: List<Long>,
        val text: String,
        val words: List<RawWord>,
    )

    private data class RawWord(
        val startMs: Long,
        val text: String,
    )

    private fun parseWords(remainder: String, globalOffset: Long): List<RawWord> {
        val matches = WORD_TAG.findAll(remainder).toList()
        if (matches.isEmpty()) return emptyList()

        val words = mutableListOf<RawWord>()
        matches.forEachIndexed { index, match ->
            val textStart = match.range.last + 1
            val textEnd = matches.getOrNull(index + 1)?.range?.first ?: remainder.length
            val wordText = remainder.substring(textStart, textEnd).trim()
            val startMs = timestampToMs(match, globalOffset) ?: return@forEachIndexed
            if (wordText.isNotEmpty()) {
                words += RawWord(startMs = startMs, text = wordText)
            }
        }
        return words
    }

    private fun timestampToMs(match: MatchResult, offsetMs: Long): Long? {
        val minutes = match.groupValues[1].toLongOrNull() ?: return null
        val seconds = match.groupValues[2].toLongOrNull() ?: return null
        return (minutes * 60 + seconds) * 1000 + fractionToMs(match.groupValues[3]) + offsetMs
    }

    private fun fractionToMs(raw: String): Long {
        if (raw.isEmpty()) return 0L
        val value = raw.toLongOrNull() ?: return 0L
        return when (raw.length) {
            1 -> value * 100
            2 -> value * 10
            else -> raw.take(3).toLongOrNull() ?: 0L
        }
    }

    private const val DEFAULT_LINE_MS = 5_000L
    private const val MIN_LINE_MS = 300L
}
