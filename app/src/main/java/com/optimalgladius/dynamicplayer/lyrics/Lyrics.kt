package com.optimalgladius.dynamicplayer.lyrics

data class LyricLine(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

data class Lyrics(
    val lines: List<LyricLine>,
) {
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
