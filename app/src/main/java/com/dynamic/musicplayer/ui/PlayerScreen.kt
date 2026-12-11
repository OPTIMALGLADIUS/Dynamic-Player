package com.dynamic.musicplayer.ui

import android.Manifest
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.dynamic.musicplayer.lyrics.LyricsState
import com.dynamic.musicplayer.lyrics.LyricsStatus
import com.dynamic.musicplayer.lyrics.LyricLine
import com.dynamic.musicplayer.overlay.SettingsRepository
import com.dynamic.musicplayer.playback.ACTION_SYNC_OVERLAY
import com.dynamic.musicplayer.playback.PlayerViewModel
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(vm: PlayerViewModel = viewModel()) {
    val context = LocalContext.current
    val ui by vm.ui.collectAsStateWithLifecycle()
    val lyricsState by LyricsState.state.collectAsStateWithLifecycle()
    val settings = remember(context) { SettingsRepository(context) }

    var overlayEnabled by remember { mutableStateOf(settings.overlayEnabled) }
    var canDrawOverlays by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var fontScale by remember { mutableStateOf(settings.fontScale) }
    var opacity by remember { mutableStateOf(settings.overlayOpacity) }
    var verticalPosition by remember { mutableStateOf(settings.verticalPosition) }
    var offsetMs by remember { mutableStateOf(settings.offsetMs) }

    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris -> if (uris.isNotEmpty()) vm.addTracks(uris) }

    val lrcPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(vm::importLyrics) }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        canDrawOverlays = Settings.canDrawOverlays(context)
        context.sendBroadcast(
            Intent(ACTION_SYNC_OVERLAY).setPackage(context.packageName),
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(ui.notice) {
        ui.notice?.let { notice ->
            Toast.makeText(context, notice, Toast.LENGTH_SHORT).show()
            vm.clearNotice()
        }
    }

    DisposableEffect(settings) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                SettingsRepository.KEY_OVERLAY_ENABLED -> overlayEnabled = settings.overlayEnabled
                SettingsRepository.KEY_FONT_SCALE -> fontScale = settings.fontScale
                SettingsRepository.KEY_OPACITY -> opacity = settings.overlayOpacity
                SettingsRepository.KEY_POSITION -> verticalPosition = settings.verticalPosition
                SettingsRepository.KEY_OFFSET -> offsetMs = settings.offsetMs
            }
        }
        settings.registerListener(listener)
        onDispose { settings.unregisterListener(listener) }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canDrawOverlays = Settings.canDrawOverlays(context)
                context.sendBroadcast(
                    Intent(ACTION_SYNC_OVERLAY).setPackage(context.packageName),
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val requestOverlayPermission = {
        overlayPermissionLauncher.launch(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            ),
        )
        Unit
    }

    val openAppInfo = {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            ),
        )
        Unit
    }

    val lyrics = lyricsState.lyrics
    val lyricPosition = (ui.positionMs + offsetMs).coerceAtLeast(0L)
    val lyricIndex = remember(lyrics, lyricPosition) {
        lyrics?.indexAt(lyricPosition) ?: -1
    }
    val lines = lyrics?.lines.orEmpty()
    val currentLine = lines.getOrNull(lyricIndex)
    val previousLine = lines.getOrNull(lyricIndex - 1)
    val nextLine = lines.getOrNull(lyricIndex + 1)
    val currentWordProgress = currentLine?.words.orEmpty().map { word ->
        word.progressAt(lyricPosition)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0B1118),
                        Color(0xFF0A0E13),
                        Color(0xFF0D1720),
                    ),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "DYNAMIC PLAYER",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp,
                    )
                    Text(
                        text = "synced lyrics, anywhere",
                        fontSize = 11.sp,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                ) {
                    Text(
                        text = "BETA",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Box(
                modifier = Modifier
                    .size(210.dp)
                    .clip(RoundedCornerShape(36.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                                Color(0xFF16222F),
                                Color(0xFF0E1620),
                            ),
                        ),
                    )
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(36.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                val artwork = ui.artworkUrl
                if (artwork != null) {
                    AsyncImage(
                        model = artwork,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        modifier = Modifier.size(88.dp),
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = ui.title,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = when {
                    ui.artist.isBlank() -> "Choose local files or stream from YouTube Music"
                    ui.isOnline -> "${ui.artist} · YouTube Music"
                    else -> ui.artist
                },
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
            )

            Spacer(Modifier.height(18.dp))

            if (ui.queueSize > 0) {
                var dragging by remember { mutableStateOf(false) }
                var dragFraction by remember { mutableStateOf(0f) }
                val duration = ui.durationMs.coerceAtLeast(1L)
                val fraction = if (dragging) {
                    dragFraction
                } else {
                    (ui.positionMs.toFloat() / duration).coerceIn(0f, 1f)
                }

                Slider(
                    value = fraction,
                    onValueChange = {
                        dragging = true
                        dragFraction = it
                    },
                    onValueChangeFinished = {
                        vm.seekTo((dragFraction * duration).toLong())
                        dragging = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatTime(
                            if (dragging) (dragFraction * duration).toLong() else ui.positionMs,
                        ),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    )
                    Text(
                        text = formatTime(ui.durationMs),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { vm.previous() },
                        enabled = ui.hasPrevious,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous",
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Surface(
                        onClick = { vm.playPause() },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(64.dp),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (ui.isPlaying) {
                                    Icons.Rounded.Pause
                                } else {
                                    Icons.Rounded.PlayArrow
                                },
                                contentDescription = if (ui.isPlaying) "Pause" else "Play",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = { vm.next() },
                        enabled = ui.hasNext,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
            } else {
                Text(
                    text = "No queue yet — pick local files or stream from YouTube Music below.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                )
            }

            Spacer(Modifier.height(20.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White.copy(alpha = 0.045f),
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "LYRICS",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 3.sp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                    )
                    Spacer(Modifier.height(12.dp))

                    when {
                        lyricsState.status == LyricsStatus.Loading -> {
                            StatusText("Finding synced lyrics…")
                        }

                        lyrics == null && lyricsState.status == LyricsStatus.NotFound -> {
                            StatusText("No synced lyrics. Import an .lrc below for this track.")
                        }

                        lyrics != null && lines.isEmpty() -> {
                            StatusText("Instrumental track ♪")
                        }

                        lyrics == null -> {
                            StatusText("Pick a song to see lyrics here.")
                        }

                        else -> {
                            Text(
                                text = previousLine?.text.orEmpty(),
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = annotatedLyricLine(
                                    line = currentLine,
                                    progress = currentWordProgress,
                                    activeColor = MaterialTheme.colorScheme.primary,
                                    upcomingColor = MaterialTheme.colorScheme.onSurface
                                        .copy(alpha = 0.4f),
                                    fallback = ui.title,
                                ),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = nextLine?.text.orEmpty(),
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = buildString {
                                    append(
                                        if (lyricIndex < 0) {
                                            "Intro"
                                        } else {
                                            "Line ${lyricIndex + 1} / ${lines.size}"
                                        },
                                    )
                                    if (currentLine?.isWordSynced == true) {
                                        append("  •  word-synced")
                                    }
                                    lyricsState.message
                                        ?.takeIf { it.isNotBlank() }
                                        ?.let { append("  •  ").append(it) }
                                },
                                fontSize = 10.sp,
                                letterSpacing = 0.5.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            OnlineMusicSection(
                onPlay = { tracks, index -> vm.playOnlineQueue(tracks, index) },
            )

            Spacer(Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White.copy(alpha = 0.045f),
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Floating lyrics",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "The current line stays over other apps while music plays.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = overlayEnabled,
                            onCheckedChange = { enabled ->
                                overlayEnabled = enabled
                                settings.overlayEnabled = enabled
                                if (enabled && !Settings.canDrawOverlays(context)) {
                                    requestOverlayPermission()
                                }
                                context.sendBroadcast(
                                    Intent(ACTION_SYNC_OVERLAY).setPackage(context.packageName),
                                )
                            },
                        )
                    }

                    if (!canDrawOverlays) {
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Allow “Display over other apps” to use this feature.",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = requestOverlayPermission) {
                                        Text("Grant")
                                    }
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    Text(
                                        text = "Android may mark this setting as restricted for apps " +
                                            "installed outside a store. Open App info, tap ⋮, choose " +
                                            "“Allow restricted settings”, then try again.",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                            .copy(alpha = 0.85f),
                                    )
                                    TextButton(onClick = openAppInfo) {
                                        Text("Open app info")
                                    }
                                }
                            }
                        }
                    }

                    if (ui.queueSize == 0) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Play a track to start the overlay.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 14.dp),
                        color = Color.White.copy(alpha = 0.06f),
                    )

                    SettingSlider(
                        label = "Text size",
                        value = fontScale,
                        range = SettingsRepository.MIN_FONT_SCALE..SettingsRepository.MAX_FONT_SCALE,
                        valueLabel = "${(fontScale * 100).roundToInt()}%",
                    ) {
                        fontScale = it
                        settings.fontScale = it
                    }
                    SettingSlider(
                        label = "Background",
                        value = opacity,
                        range = SettingsRepository.MIN_OPACITY..SettingsRepository.MAX_OPACITY,
                        valueLabel = "${(opacity * 100).roundToInt()}%",
                    ) {
                        opacity = it
                        settings.overlayOpacity = it
                    }
                    SettingSlider(
                        label = "Timing offset",
                        value = offsetMs.toFloat(),
                        range = SettingsRepository.MIN_OFFSET_MS.toFloat()..SettingsRepository.MAX_OFFSET_MS.toFloat(),
                        valueLabel = "$offsetMs ms",
                        steps = 79,
                    ) { value ->
                        val rounded = (value / 50f).roundToInt() * 50L
                        offsetMs = rounded
                        settings.offsetMs = rounded
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Position",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PositionChip(
                            label = "Top",
                            selected = verticalPosition == SettingsRepository.POSITION_TOP,
                        ) {
                            verticalPosition = SettingsRepository.POSITION_TOP
                            settings.verticalPosition = SettingsRepository.POSITION_TOP
                        }
                        PositionChip(
                            label = "Center",
                            selected = verticalPosition == SettingsRepository.POSITION_CENTER,
                        ) {
                            verticalPosition = SettingsRepository.POSITION_CENTER
                            settings.verticalPosition = SettingsRepository.POSITION_CENTER
                        }
                        PositionChip(
                            label = "Bottom",
                            selected = verticalPosition == SettingsRepository.POSITION_BOTTOM,
                        ) {
                            verticalPosition = SettingsRepository.POSITION_BOTTOM
                            settings.verticalPosition = SettingsRepository.POSITION_BOTTOM
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Positive offset shows lyrics earlier; negative shows them later.",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = { audioPicker.launch(arrayOf("audio/*")) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(18.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.LibraryMusic,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("Pick music", fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = { lrcPicker.launch(arrayOf("*/*")) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(18.dp),
                enabled = ui.queueSize > 0,
            ) {
                Text("Import .lrc for current track")
            }

            Spacer(Modifier.height(24.dp))

            Text(
                text = "Playback and the overlay keep running when you swipe the app " +
                    "away — as long as a song is playing.",
                fontSize = 11.sp,
                lineHeight = 16.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Add the “Lyrics overlay” Quick Settings tile for one-tap access.",
                fontSize = 11.sp,
                lineHeight = 16.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
            )
        }
    }
}

@Composable
private fun StatusText(text: String) {
    Text(
        text = text,
        fontSize = 14.sp,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        modifier = Modifier.padding(vertical = 12.dp),
    )
}

@Composable
private fun SettingSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    steps: Int = 0,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
            )
            Text(
                text = valueLabel,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps,
        )
    }
}

@Composable
private fun PositionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 12.sp) },
    )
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

private fun formatTime(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0L) / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}
