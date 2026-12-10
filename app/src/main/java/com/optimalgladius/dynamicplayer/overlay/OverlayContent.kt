package com.optimalgladius.dynamicplayer.overlay

data class OverlayContent(
    val current: String = "",
    val next: String = "",
    val progress: Float = 0f,
    val footer: String = "",
)
