package com.dynamic.musicplayer.lyrics

data class LyricWord(
    val startMs: Long,
    val endMs: Long,
    val text: String,
) {
    /**
     * How much of this word has been sung at [positionMs], from 0 to 1.
     */
    fun progressAt(positionMs: Long): Float {
        if (positionMs <= startMs) return 0f
        if (positionMs >= endMs) return 1f
        val span = (endMs - startMs).coerceAtLeast(1L)
        return ((positionMs - startMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }
}

data class LyricLine(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    /**
     * Word-level timings parsed from enhanced LRC (`<mm:ss.xx>` tags).
     * Empty when the line only has a line-level timestamp.
     */
    val words: List<LyricWord> = emptyList(),
) {
    val isWordSynced: Boolean get() = words.isNotEmpty()
}

data class Lyrics(
    val lines: List<LyricLine>,
) {
    /** True when at least one line carries karaoke-style word timings. */
    val hasWordSync: Boolean get() = lines.any { it.isWordSynced }

    /**
     * Index of the last line whose start time is at or before [positionMs].
     * Returns -1 before the first line (intro) and for empty lyrics.
     */
    fun indexAt(positionMs: Long): Int {
        if (lines.isEmpty() || positionMs < lines.first().startMs) return -1
        var low = 0
        var high = lines.lastIndex
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].startMs <= positionMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }

    fun lineAt(positionMs: Long): LyricLine? = lines.getOrNull(indexAt(positionMs))
}
