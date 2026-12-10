package com.optimalgladius.dynamicplayer.lyrics

/**
 * Parser for line-synced LRC files.
 *
 * Supports:
 *  - `[mm:ss]`, `[mm:ss.xx]`, `[mm:ss.xxx]`, `[m:ss.xx]`
 *  - multiple timestamps on one line
 *  - `[offset:+-ms]`
 *  - enhanced LRC word tags (`<mm:ss.xx>`), which are stripped
 *
 * Word-level timings are intentionally ignored in v0.1. The text remains
 * line-synced while the overlay animates a fill across the line.
 */
object LrcParser {
    private val TIMESTAMP = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val OFFSET_TAG = Regex("""\[offset:\s*([+-]?\d+)]""", RegexOption.IGNORE_CASE)
    private val WORD_TAG = Regex("""<\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?>""")

    fun parse(raw: String, durationMs: Long = 0L): Lyrics {
        if (raw.isBlank()) return Lyrics(emptyList())

        val globalOffset = OFFSET_TAG.find(raw)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val entries = mutableListOf<Pair<Long, String>>()

        raw.lineSequence().forEach { line ->
            val stamps = TIMESTAMP.findAll(line).toList()
            if (stamps.isEmpty()) return@forEach

            val textStart = stamps.last().range.last + 1
            if (textStart > line.length) return@forEach
            val text = WORD_TAG.replace(line.substring(textStart), "").trim()
            if (text.isEmpty()) return@forEach

            val starts = stamps.mapNotNull { match ->
                val minutes = match.groupValues[1].toLongOrNull() ?: return@mapNotNull null
                val seconds = match.groupValues[2].toLongOrNull() ?: return@mapNotNull null
                val fractionMs = fractionToMs(match.groupValues[3])
                (minutes * 60 + seconds) * 1000 + fractionMs + globalOffset
            }
            starts.forEach { start -> entries += start to text }
        }

        if (entries.isEmpty()) return Lyrics(emptyList())

        val sorted = entries.sortedBy { it.first }
        val lines = sorted.mapIndexed { index, (rawStart, text) ->
            val start = rawStart.coerceAtLeast(0L)
            val nextStart = sorted.getOrNull(index + 1)?.first?.coerceAtLeast(0L)
            val end = when {
                nextStart != null && nextStart > start -> nextStart
                durationMs > start -> durationMs
                else -> start + DEFAULT_LINE_MS
            }.coerceAtLeast(start + MIN_LINE_MS)
            LyricLine(startMs = start, endMs = end, text = text)
        }
        return Lyrics(lines)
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
