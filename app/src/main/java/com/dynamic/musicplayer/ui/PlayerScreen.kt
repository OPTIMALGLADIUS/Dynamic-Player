package com.dynamic.musicplayer.ui

import android.content.SharedPreferences
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.dynamic.musicplayer.lyrics.LyricsState
import com.dynamic.musicplayer.lyrics.LyricsStatus
import com.dynamic.musicplayer.lyrics.LyricLine
import com.dynamic.musicplayer.overlay.SettingsRepository
import com.dynamic.musicplayer.playback.PlayerQueueItem
import com.dynamic.musicplayer.playback.PlayerUiState
import java.util.Locale
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

enum class PlayerTab(val label: String) {
    Song("Song"),
    Lyrics("Lyrics"),
    Queue("Queue"),
}

@Composable
fun PlayerScreen(
    ui: PlayerUiState,
    selectedTab: PlayerTab,
    onTabChange: (PlayerTab) -> Unit,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    onImportLyrics: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSkipBy: (Long) -> Unit,
    onSeek: (Long) -> Unit,
    onSeekQueueIndex: (Int) -> Unit,
) {
    val context = LocalContext.current
    val settings = remember(context) { SettingsRepository(context) }
    var backdropEnabled by remember { mutableStateOf(settings.playerBackdrop) }
    var keepScreenOn by remember { mutableStateOf(settings.keepScreenOn) }

    DisposableEffect(settings) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                SettingsRepository.KEY_PLAYER_BACKDROP -> backdropEnabled = settings.playerBackdrop
                SettingsRepository.KEY_KEEP_SCREEN_ON -> keepScreenOn = settings.keepScreenOn
            }
        }
        settings.registerListener(listener)
        onDispose { settings.unregisterListener(listener) }
    }

    val view = LocalView.current
    DisposableEffect(view, keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    EchoPlayerTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            PlayerBackdrop(artworkUrl = ui.artworkUrl.takeIf { backdropEnabled })
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding(),
            ) {
                PlayerTopBar(
                    selectedTab = selectedTab,
                    onTabChange = onTabChange,
                    onClose = onClose,
                    onOpenSettings = onOpenSettings,
                )

                val pagerState = rememberPagerState(
                    initialPage = selectedTab.ordinal,
                    pageCount = { PlayerTab.entries.size },
                )

                LaunchedEffect(selectedTab) {
                    val target = selectedTab.ordinal
                    if (pagerState.currentPage != target) {
                        pagerState.animateScrollToPage(target)
                    }
                }

                // Only sync the external tab once the pager has settled. Using
                // currentPage here made a Song → Queue tap stop on Lyrics,
                // because the intermediate page reported itself as selected and
                // cancelled the animation.
                LaunchedEffect(pagerState) {
                    snapshotFlow { pagerState.settledPage to pagerState.isScrollInProgress }
                        .filter { (_, scrolling) -> !scrolling }
                        .map { (page, _) -> page }
                        .distinctUntilChanged()
                        .collect { page ->
                            onTabChange(PlayerTab.entries[page])
                        }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) { page ->
                    when (PlayerTab.entries[page]) {
                        PlayerTab.Song -> SongTab(
                            ui = ui,
                            onOpenSettings = onOpenSettings,
                            onOpenLyrics = { onTabChange(PlayerTab.Lyrics) },
                            onImportLyrics = onImportLyrics,
                            onPlayPause = onPlayPause,
                            onPrevious = onPrevious,
                            onNext = onNext,
                            onSkipBy = onSkipBy,
                            onSeek = onSeek,
                            onOpenQueue = { onTabChange(PlayerTab.Queue) },
                        )
                        PlayerTab.Lyrics -> LyricsTab(
                            ui = ui,
                            onImportLyrics = onImportLyrics,
                            onSeek = onSeek,
                        )
                        PlayerTab.Queue -> QueueTab(
                            ui = ui,
                            onSeekQueueIndex = onSeekQueueIndex,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerBackdrop(artworkUrl: String?) {
    val palette = LocalEchoPalette.current
    Box(Modifier.fillMaxSize()) {
        if (artworkUrl != null) {
            AsyncImage(
                model = artworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                palette.accentDeep,
                                Color(0xFF2A1210),
                                Color.Black,
                            ),
                        ),
                    ),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.30f),
                        0.32f to Color.Black.copy(alpha = 0.18f),
                        0.58f to Color.Black.copy(alpha = 0.72f),
                        0.78f to Color.Black.copy(alpha = 0.94f),
                        1f to Color.Black,
                    ),
                ),
        )
    }
}

@Composable
private fun PlayerTopBar(
    selectedTab: PlayerTab,
    onTabChange: (PlayerTab) -> Unit,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        EchoCircleButton(
            icon = Icons.Rounded.KeyboardArrowDown,
            contentDescription = "Close player",
            onClick = onClose,
            containerColor = Color.White.copy(alpha = 0.14f),
            contentColor = Color.White,
            modifier = Modifier.align(Alignment.CenterStart),
        )
        PlayerSegmentedTabs(
            selected = selectedTab,
            onSelect = onTabChange,
            modifier = Modifier.align(Alignment.Center),
        )
        EchoCircleButton(
            icon = Icons.Rounded.Settings,
            contentDescription = "Open settings",
            onClick = onOpenSettings,
            containerColor = Color.White.copy(alpha = 0.14f),
            contentColor = Color.White,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

@Composable
private fun PlayerSegmentedTabs(
    selected: PlayerTab,
    onSelect: (PlayerTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color.White.copy(alpha = 0.14f),
        modifier = modifier,
    ) {
        Row(modifier = Modifier.padding(4.dp)) {
            PlayerTab.entries.forEach { tab ->
                val isSelected = tab == selected
                Surface(
                    onClick = { onSelect(tab) },
                    shape = RoundedCornerShape(50),
                    color = if (isSelected) {
                        Color.White.copy(alpha = 0.24f)
                    } else {
                        Color.Transparent
                    },
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) {
                            Color.White
                        } else {
                            Color.White.copy(alpha = 0.66f)
                        },
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SongTab(
    ui: PlayerUiState,
    onOpenSettings: () -> Unit,
    onOpenLyrics: () -> Unit,
    onImportLyrics: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSkipBy: (Long) -> Unit,
    onSeek: (Long) -> Unit,
    onOpenQueue: () -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableStateOf(0f) }
    val duration = ui.durationMs.coerceAtLeast(1L)
    val fraction = if (dragging) {
        dragFraction
    } else {
        (ui.positionMs.toFloat() / duration).coerceIn(0f, 1f)
    }

    val context = LocalContext.current
    val settings = remember(context) { SettingsRepository(context) }
    var showLyricPreview by remember { mutableStateOf(settings.playerLyricPreview) }
    var offsetMs by remember { mutableStateOf(settings.offsetMs) }
    var showSeekButtons by remember { mutableStateOf(settings.showSeekButtons) }
    var skipSeconds by remember { mutableStateOf(settings.skipIntervalSeconds) }

    DisposableEffect(settings) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                SettingsRepository.KEY_PLAYER_LYRIC_PREVIEW ->
                    showLyricPreview = settings.playerLyricPreview
                SettingsRepository.KEY_OFFSET -> offsetMs = settings.offsetMs
                SettingsRepository.KEY_SHOW_SEEK_BUTTONS ->
                    showSeekButtons = settings.showSeekButtons
                SettingsRepository.KEY_SKIP_SECONDS ->
                    skipSeconds = settings.skipIntervalSeconds
            }
        }
        settings.registerListener(listener)
        onDispose { settings.unregisterListener(listener) }
    }

    val skipMs = skipSeconds * 1_000L

    val lyricsState by LyricsState.state.collectAsStateWithLifecycle()
    val lyrics = lyricsState.lyrics
    val lines = lyrics?.lines.orEmpty()
    val lyricPosition = (ui.positionMs + offsetMs).coerceAtLeast(0L)
    val lyricIndex = remember(lyrics, lyricPosition) {
        lyrics?.indexAt(lyricPosition) ?: -1
    }
    val currentLine = lines.getOrNull(lyricIndex)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
    ) {
        Spacer(Modifier.height(8.dp))

        PlayerArtwork(
            url = ui.artworkUrl,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 10.dp),
        )

        Spacer(Modifier.height(14.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = ui.title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = buildString {
                        append(ui.artist.ifBlank { "Unknown artist" })
                        if (ui.isOnline) append(" · YouTube Music")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            EchoCircleButton(
                icon = Icons.Rounded.FileOpen,
                contentDescription = "Import lyrics",
                onClick = onImportLyrics,
                containerColor = Color.White.copy(alpha = 0.14f),
                contentColor = Color.White,
            )
        }

        if (showLyricPreview && currentLine != null) {
            Spacer(Modifier.height(10.dp))
            LiveLyricPreview(
                text = currentLine.text,
                onClick = onOpenLyrics,
            )
        }

        Spacer(Modifier.height(10.dp))

        Slider(
            value = fraction,
            onValueChange = {
                dragging = true
                dragFraction = it
            },
            onValueChangeFinished = {
                onSeek((dragFraction * duration).toLong())
                dragging = false
            },
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = MaterialTheme.colorScheme.secondary,
                inactiveTrackColor = Color.White.copy(alpha = 0.28f),
            ),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatPlaybackTime(
                    if (dragging) (dragFraction * duration).toLong() else ui.positionMs,
                ),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.62f),
            )
            Text(
                text = formatPlaybackTime(ui.durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.62f),
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onPrevious,
                enabled = ui.hasPrevious,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = Color.White.copy(alpha = if (ui.hasPrevious) 1f else 0.35f),
                    modifier = Modifier.size(32.dp),
                )
            }
            if (showSeekButtons) {
                IconButton(
                    onClick = { onSkipBy(-skipMs) },
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastRewind,
                        contentDescription = "Back $skipSeconds seconds",
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Surface(
                onClick = onPlayPause,
                shape = CircleShape,
                color = Color.White,
                modifier = Modifier.size(72.dp),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (ui.isPlaying) {
                            Icons.Rounded.Pause
                        } else {
                            Icons.Rounded.PlayArrow
                        },
                        contentDescription = if (ui.isPlaying) "Pause" else "Play",
                        tint = Color.Black,
                        modifier = Modifier.size(38.dp),
                    )
                }
            }
            if (showSeekButtons) {
                IconButton(
                    onClick = { onSkipBy(skipMs) },
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = "Forward $skipSeconds seconds",
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            IconButton(
                onClick = onNext,
                enabled = ui.hasNext,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = Color.White.copy(alpha = if (ui.hasNext) 1f else 0.35f),
                    modifier = Modifier.size(32.dp),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        if (ui.queueSize > 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayerPill(
                    icon = Icons.Rounded.GraphicEq,
                    label = "Floating lyrics",
                    onClick = onOpenSettings,
                )
                Spacer(Modifier.width(10.dp))
                PlayerPill(
                    icon = Icons.Rounded.QueueMusic,
                    label = "Queue · ${ui.queueSize}",
                    onClick = onOpenQueue,
                )
            }
        } else {
            PlayerPill(
                icon = Icons.Rounded.Settings,
                label = "Open settings to pick files or stream",
                onClick = onOpenSettings,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }

        Spacer(Modifier.height(22.dp))
    }
}

@Composable
private fun PlayerArtwork(
    url: String?,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(30.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                        Color(0xFF1A1A20),
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.55f),
                modifier = Modifier.size(84.dp),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .border(1.dp, Color.White.copy(alpha = 0.12f), shape),
        )
    }
}

@Composable
private fun LiveLyricPreview(
    text: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
    ) {
        Text(
            text = "LYRICS · TAP TO OPEN",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.45f),
        )
        Spacer(Modifier.height(3.dp))
        AnimatedContent(
            targetState = text,
            transitionSpec = {
                (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 3 }) togetherWith
                    (fadeOut(tween(160)) + slideOutVertically(tween(160)) { -it / 3 })
            },
            label = "liveLyricPreview",
        ) { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PlayerPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = Color.White.copy(alpha = 0.13f),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.84f),
            )
        }
    }
}

@Composable
private fun LyricsTab(
    ui: PlayerUiState,
    onImportLyrics: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    val context = LocalContext.current
    val settings = remember(context) { SettingsRepository(context) }
    var offsetMs by remember { mutableStateOf(settings.offsetMs) }
    var animatedLyrics by remember { mutableStateOf(settings.animatedLyrics) }
    var lyricsScale by remember { mutableStateOf(settings.lyricsScale) }
    DisposableEffect(settings) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                SettingsRepository.KEY_OFFSET -> offsetMs = settings.offsetMs
                SettingsRepository.KEY_ANIMATED_LYRICS -> animatedLyrics = settings.animatedLyrics
                SettingsRepository.KEY_LYRICS_SCALE -> lyricsScale = settings.lyricsScale
            }
        }
        settings.registerListener(listener)
        onDispose { settings.unregisterListener(listener) }
    }

    val lyricsState by LyricsState.state.collectAsStateWithLifecycle()
    val lyrics = lyricsState.lyrics
    val lines = lyrics?.lines.orEmpty()
    val position = (ui.positionMs + offsetMs).coerceAtLeast(0L)
    val currentIndex = remember(lyrics, position) { lyrics?.indexAt(position) ?: -1 }
    val currentLine = lines.getOrNull(currentIndex)
    val currentWordProgress = currentLine?.words.orEmpty().map { word ->
        word.progressAt(position)
    }
    val listState = rememberLazyListState()
    val palette = LocalEchoPalette.current
    val progress = if (ui.durationMs > 0L) {
        (ui.positionMs.toFloat() / ui.durationMs).coerceIn(0f, 1f)
    } else {
        0f
    }

    LaunchedEffect(currentIndex, lyrics) {
        if (currentIndex >= 0 && lines.isNotEmpty()) {
            listState.animateScrollToItem((currentIndex - 3).coerceAtLeast(0))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to palette.accentDeep.copy(alpha = 0.34f),
                    0.30f to Color.Transparent,
                    0.72f to Color.Black.copy(alpha = 0.52f),
                    1f to Color.Black,
                ),
            ),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackArtwork(
                    url = ui.artworkUrl,
                    modifier = Modifier.size(58.dp),
                    corner = 16.dp,
                    contentDescription = ui.title,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Lyrics",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                    )
                    Text(
                        text = buildString {
                            append(ui.title)
                            if (lyrics != null && lines.isNotEmpty()) {
                                append(" · ").append(lines.size).append(" lines")
                            }
                            if (lyrics?.hasWordSync == true) append(" · word-synced")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.55f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (lyrics?.hasWordSync == true) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.accent.copy(alpha = 0.22f),
                    ) {
                        Text(
                            text = "WORD SYNC",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accentSoft,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(50)),
                color = palette.accent,
                trackColor = Color.White.copy(alpha = 0.12f),
            )

            when {
                lyricsState.status == LyricsStatus.Loading -> LyricsMessage(
                    "Finding synced lyrics…",
                )

                lyrics == null -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = palette.accent.copy(alpha = 0.9f),
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = if (lyricsState.status == LyricsStatus.NotFound) {
                            "No synced lyrics found for this track."
                        } else {
                            "Pick a song to see its lyrics here."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    PlayerPill(
                        icon = Icons.Rounded.FileOpen,
                        label = "Import an .lrc file",
                        onClick = onImportLyrics,
                    )
                }

                lines.isEmpty() -> LyricsMessage("Instrumental track ♪")

                else -> Box(Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 24.dp,
                            end = 24.dp,
                            top = 46.dp,
                            bottom = 100.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        itemsIndexed(
                            items = lines,
                            key = { index, line -> "$index-${line.startMs}" },
                        ) { index, line ->
                            val isCurrent = index == currentIndex
                            val distance = (index - currentIndex).let { if (it < 0) -it else it }
                            AnimatedLyricLine(
                                text = if (isCurrent) {
                                    annotatedLyricLine(
                                        line = line,
                                        progress = currentWordProgress,
                                        activeColor = palette.accent,
                                        upcomingColor = Color.White.copy(alpha = 0.62f),
                                        fallback = line.text,
                                    )
                                } else {
                                    AnnotatedString(line.text)
                                },
                                isCurrent = isCurrent,
                                distance = distance,
                                animated = animatedLyrics,
                                textScale = lyricsScale,
                                onClick = { onSeek(line.startMs.coerceAtLeast(0L)) },
                            )
                        }
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent),
                                ),
                            ),
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)),
                                ),
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedLyricLine(
    text: AnnotatedString,
    isCurrent: Boolean,
    distance: Int,
    animated: Boolean,
    textScale: Float,
    onClick: () -> Unit,
) {
    val targetScale = when {
        !animated -> 1f
        isCurrent -> 1.045f
        distance <= 2 -> 0.985f
        else -> 0.96f
    }
    val targetAlpha = when {
        !animated -> 1f
        isCurrent -> 1f
        distance <= 2 -> 0.78f
        else -> 0.52f
    }
    val lineScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(
            dampingRatio = 0.74f,
            stiffness = 330f,
        ),
        label = "lyricScale",
    )
    val lineAlpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = 260),
        label = "lyricAlpha",
    )
    val baseStyle = if (isCurrent) {
        MaterialTheme.typography.headlineMedium
    } else {
        MaterialTheme.typography.titleLarge
    }
    val style = baseStyle.copy(
        fontSize = baseStyle.fontSize * textScale,
        shadow = if (isCurrent) {
            Shadow(
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.42f),
                blurRadius = 20f,
            )
        } else {
            null
        },
    )

    Text(
        text = text,
        style = style,
        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
        color = when {
            isCurrent -> MaterialTheme.colorScheme.secondary
            distance <= 2 -> Color.White.copy(alpha = 0.62f)
            else -> Color.White.copy(alpha = 0.34f)
        },
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = lineScale
                scaleY = lineScale
                alpha = lineAlpha
            }
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
    )
}

@Composable
private fun LyricsMessage(text: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.66f),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun QueueTab(
    ui: PlayerUiState,
    onSeekQueueIndex: (Int) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Queue",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                )
                Text(
                    text = if (ui.queueSize > 0) {
                        "${ui.queueSize} tracks · tap one to play"
                    } else {
                        "Nothing queued yet"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.55f),
                )
            }
        }

        if (ui.queue.isEmpty()) {
            LyricsMessage("Open Settings to pick local files or stream from YouTube Music.")
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    top = 8.dp,
                    bottom = 90.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                itemsIndexed(ui.queue) { index, item ->
                    QueuePlayerRow(
                        item = item,
                        isCurrent = index == ui.currentIndex,
                        onClick = { onSeekQueueIndex(index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun QueuePlayerRow(
    item: PlayerQueueItem,
    isCurrent: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isCurrent) {
                    Color.White.copy(alpha = 0.10f)
                } else {
                    Color.Transparent
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArtwork(
            url = item.artworkUrl,
            modifier = Modifier.size(52.dp),
            corner = 14.dp,
            contentDescription = item.title,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isCurrent) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    Color.White
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.artist.ifBlank { "Unknown artist" },
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = if (isCurrent) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = if (isCurrent) {
                MaterialTheme.colorScheme.secondary
            } else {
                Color.White.copy(alpha = 0.45f)
            },
            modifier = Modifier.size(20.dp),
        )
    }
}

private fun annotatedLyricLine(
    line: LyricLine?,
    progress: List<Float>,
    activeColor: Color,
    upcomingColor: Color,
    fallback: String,
): AnnotatedString {
    if (line == null) return AnnotatedString(fallback)
    if (line.words.isEmpty()) return AnnotatedString(line.text)

    return buildAnnotatedString {
        line.words.forEachIndexed { index, word ->
            if (index > 0) append(" ")
            val value = progress.getOrElse(index) { 0f }.coerceIn(0f, 1f)
            val color = when {
                value >= 1f -> activeColor
                value > 0f -> lerp(upcomingColor, activeColor, value)
                else -> upcomingColor
            }
            withStyle(SpanStyle(color = color)) { append(word.text) }
        }
    }
}

private fun formatPlaybackTime(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0L) / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}
