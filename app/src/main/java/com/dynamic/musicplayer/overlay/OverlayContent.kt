package com.dynamic.musicplayer.overlay

data class OverlayWord(
    val text: String,
    val progress: Float,
)

data class OverlayContent(
    val current: String = "",
    val next: String = "",
    val words: List<OverlayWord> = emptyList(),
    val footer: String = "",
)
