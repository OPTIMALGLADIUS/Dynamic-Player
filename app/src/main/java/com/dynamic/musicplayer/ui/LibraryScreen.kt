package com.dynamic.musicplayer.ui

import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.dynamic.musicplayer.overlay.SettingsRepository
import com.dynamic.musicplayer.playback.ACTION_SYNC_OVERLAY
import com.dynamic.musicplayer.playback.PlayerQueueItem
import com.dynamic.musicplayer.playback.PlayerUiState
import kotlin.math.roundToInt

private val libraryFilters = listOf("All", "Local", "Overlay")

@Composable
fun LibraryScreen(
    ui: PlayerUiState,
    onPickAudio: () -> Unit,
    onImportLyrics: () -> Unit,
    onOpenPlayer: (PlayerTab) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekQueueIndex: (Int) -> Unit,
) {
    val context = LocalContext.current
    val settings = remember(context) { SettingsRepository(context) }

    var filter by rememberSaveable { mutableStateOf("All") }
    var overlayEnabled by remember { mutableStateOf(settings.overlayEnabled) }
    var canDrawOverlays by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var fontScale by remember { mutableStateOf(settings.fontScale) }
    var opacity by remember { mutableStateOf(settings.overlayOpacity) }
    var verticalPosition by remember { mutableStateOf(settings.verticalPosition) }
    var offsetMs by remember { mutableStateOf(settings.offsetMs) }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        canDrawOverlays = Settings.canDrawOverlays(context)
        context.sendBroadcast(Intent(ACTION_SYNC_OVERLAY).setPackage(context.packageName))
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 190.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Library",
                    style = MaterialTheme.typography.displaySmall,
                )
                Text(
                    text = "Local files, queue and the lyrics overlay",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    libraryFilters.forEach { label ->
                        EchoChip(
                            label = label,
                            selected = filter == label,
                            onClick = { filter = label },
                        )
                    }
                }
            }
        }

        if (filter == "All" && ui.queueSize > 0) {
            item {
                LibraryNowPlaying(
                    ui = ui,
                    onOpen = { onOpenPlayer(PlayerTab.Song) },
                    onPlayPause = onPlayPause,
                    onPrevious = onPrevious,
                    onNext = onNext,
                )
            }
        }

        if (filter != "Overlay") {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LibraryActionTile(
                            icon = Icons.Rounded.LibraryMusic,
                            title = "Local files",
                            caption = "Pick audio",
                            filled = true,
                            modifier = Modifier.weight(1f),
                            onClick = onPickAudio,
                        )
                        LibraryActionTile(
                            icon = Icons.Rounded.FileOpen,
                            title = "Import .lrc",
                            caption = "For this track",
                            modifier = Modifier.weight(1f),
                            onClick = onImportLyrics,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LibraryActionTile(
                            icon = Icons.Rounded.QueueMusic,
                            title = "Queue",
                            caption = if (ui.queueSize > 0) {
                                "${ui.queueSize} tracks"
                            } else {
                                "Empty"
                            },
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenPlayer(PlayerTab.Queue) },
                        )
                        LibraryActionTile(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Floating lyrics",
                            caption = if (overlayEnabled) "On" else "Off",
                            modifier = Modifier.weight(1f),
                            onClick = { filter = "Overlay" },
                        )
                    }
                }
            }
        }

        if (filter != "Overlay" && ui.queue.isNotEmpty()) {
            item {
                Column {
                    SectionHeader(
                        title = "Up next",
                        actionLabel = "Open queue",
                        onAction = { onOpenPlayer(PlayerTab.Queue) },
                    )
                    Spacer(Modifier.height(6.dp))
                    ui.queue.take(5).forEachIndexed { index, item ->
                        QueueRow(
                            item = item,
                            isCurrent = index == ui.currentIndex,
                            onClick = {
                                onSeekQueueIndex(index)
                                onOpenPlayer(PlayerTab.Queue)
                            },
                        )
                    }
                }
            }
        }

        if (filter != "Local") {
            item {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "Floating lyrics",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "The current line stays over other apps while music plays.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                        Intent(ACTION_SYNC_OVERLAY)
                                            .setPackage(context.packageName),
                                    )
                                },
                            )
                        }

                        if (!canDrawOverlays) {
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(18.dp),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Allow “Display over other apps” to use this feature.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(onClick = requestOverlayPermission) {
                                            Text("Grant")
                                        }
                                    }
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        Text(
                                            text = "Android may mark this restricted for apps " +
                                                "installed outside a store. Open App info, tap ⋮, " +
                                                "choose “Allow restricted settings”, then retry.",
                                            style = MaterialTheme.typography.bodySmall,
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
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 14.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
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
                            range = SettingsRepository.MIN_OFFSET_MS.toFloat()..
                                SettingsRepository.MAX_OFFSET_MS.toFloat(),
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
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EchoChip(
                                label = "Top",
                                selected = verticalPosition == SettingsRepository.POSITION_TOP,
                                onClick = {
                                    verticalPosition = SettingsRepository.POSITION_TOP
                                    settings.verticalPosition = SettingsRepository.POSITION_TOP
                                },
                            )
                            EchoChip(
                                label = "Center",
                                selected = verticalPosition == SettingsRepository.POSITION_CENTER,
                                onClick = {
                                    verticalPosition = SettingsRepository.POSITION_CENTER
                                    settings.verticalPosition = SettingsRepository.POSITION_CENTER
                                },
                            )
                            EchoChip(
                                label = "Bottom",
                                selected = verticalPosition == SettingsRepository.POSITION_BOTTOM,
                                onClick = {
                                    verticalPosition = SettingsRepository.POSITION_BOTTOM
                                    settings.verticalPosition = SettingsRepository.POSITION_BOTTOM
                                },
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Positive offset shows lyrics earlier; negative shows them later.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (filter == "All") {
            item {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "About Dynamic Player",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "A lightweight player with synced lyrics that float over " +
                                "other apps. Local playback and streaming, no account required.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Layout inspired by Echo Music (GPL-3.0). Online audio is " +
                                "streamed from YouTube Music through its public InnerTube API.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryNowPlaying(
    ui: PlayerUiState,
    onOpen: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    val fraction = if (ui.durationMs > 0L) {
        (ui.positionMs.toFloat() / ui.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TrackArtwork(
                    url = ui.artworkUrl,
                    modifier = Modifier.size(64.dp),
                    corner = 18.dp,
                    contentDescription = ui.title,
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "NOW PLAYING",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = ui.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = ui.artist.ifBlank {
                            if (ui.isOnline) "YouTube Music" else "Local library"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onPrevious) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                    )
                }
                Surface(
                    onClick = onPlayPause,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (ui.isPlaying) {
                                Icons.Rounded.Pause
                            } else {
                                Icons.Rounded.PlayArrow
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                IconButton(onClick = onNext) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { fraction },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(50)),
            )
        }
    }
}

@Composable
private fun LibraryActionTile(
    icon: ImageVector,
    title: String,
    caption: String,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = if (filled) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (filled) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (filled) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = if (filled) {
                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QueueRow(
    item: PlayerQueueItem,
    isCurrent: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArtwork(
            url = item.artworkUrl,
            modifier = Modifier.size(46.dp),
            corner = 12.dp,
            contentDescription = item.title,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isCurrent) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.artist.ifBlank { "Unknown artist" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isCurrent) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = "Now playing",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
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
    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        )
    }
}
