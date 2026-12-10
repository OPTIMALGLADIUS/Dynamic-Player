package com.optimalgladius.dynamicplayer.lyrics

import kotlinx.coroutines.flow.MutableStateFlow

enum class LyricsStatus {
    Idle,
    Loading,
    Found,
    NotFound,
}

data class LyricsUiState(
    val title: String = "",
    val artist: String = "",
    val lyrics: Lyrics? = null,
    val status: LyricsStatus = LyricsStatus.Idle,
    val message: String? = null,
)

object LyricsState {
    val state = MutableStateFlow(LyricsUiState())
}
