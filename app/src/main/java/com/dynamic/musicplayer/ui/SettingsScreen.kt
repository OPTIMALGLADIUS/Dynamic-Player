package com.dynamic.musicplayer.ui

import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

@Composable
fun SettingsScreen(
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

    var themePalette by remember { mutableStateOf(settings.themePalette) }
    var playerBackdrop by remember { mutableStateOf(settings.playerBackdrop) }
    var playerLyricPreview by remember { mutableStateOf(settings.playerLyricPreview) }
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
                SettingsRepository.KEY_THEME_PALETTE -> themePalette = settings.themePalette
                SettingsRepository.KEY_PLAYER_BACKDROP -> playerBackdrop = settings.playerBackdrop
                SettingsRepository.KEY_PLAYER_LYRIC_PREVIEW ->
                    playerLyricPreview = settings.playerLyricPreview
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

    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull()
    }

    val openSource = {
        runCatching {
            context.startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://github.com/OPTIMALGLADIUS/Dynamic-Player"),
                ),
            )
        }
        Unit
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 190.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.displaySmall,
                )
                Text(
                    text = "Themes, floating lyrics and playback",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { SectionHeader(title = "Appearance") }

        item {
            AppearanceCard(
                themePalette = themePalette,
                playerBackdrop = playerBackdrop,
                playerLyricPreview = playerLyricPreview,
                onThemePalette = { id ->
                    themePalette = id
                    settings.themePalette = id
                },
                onPlayerBackdrop = { enabled ->
                    playerBackdrop = enabled
                    settings.playerBackdrop = enabled
                },
                onPlayerLyricPreview = { enabled ->
                    playerLyricPreview = enabled
                    settings.playerLyricPreview = enabled
                },
            )
        }

        item { SectionHeader(title = "Floating lyrics") }

        item {
            FloatingLyricsCard(
                overlayEnabled = overlayEnabled,
                canDrawOverlays = canDrawOverlays,
                queueSize = ui.queueSize,
                fontScale = fontScale,
                opacity = opacity,
                offsetMs = offsetMs,
                position = verticalPosition,
                onToggle = { enabled ->
                    overlayEnabled = enabled
                    settings.overlayEnabled = enabled
                    if (enabled && !Settings.canDrawOverlays(context)) {
                        requestOverlayPermission()
                    }
                    context.sendBroadcast(
                        Intent(ACTION_SYNC_OVERLAY).setPackage(context.packageName),
                    )
                },
                onRequestPermission = requestOverlayPermission,
                onOpenAppInfo = openAppInfo,
                onFontScale = {
                    fontScale = it
                    settings.fontScale = it
                },
                onOpacity = {
                    opacity = it
                    settings.overlayOpacity = it
                },
                onOffset = { value ->
                    val rounded = (value / 50f).roundToInt() * 50L
                    offsetMs = rounded
                    settings.offsetMs = rounded
                },
                onPosition = {
                    verticalPosition = it
                    settings.verticalPosition = it
                },
            )
        }

        item { SectionHeader(title = "Music & queue") }

        item {
            MusicCard(
                ui = ui,
                onPickAudio = onPickAudio,
                onImportLyrics = onImportLyrics,
                onOpenPlayer = onOpenPlayer,
                onPlayPause = onPlayPause,
                onPrevious = onPrevious,
                onNext = onNext,
                onSeekQueueIndex = onSeekQueueIndex,
            )
        }

        item { SectionHeader(title = "About") }

        item {
            AboutCard(
                versionName = versionName,
                onOpenSource = openSource,
            )
        }
    }
}

@Composable
private fun SettingsCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp), content = content)
    }
}

@Composable
private fun AppearanceCard(
    themePalette: String,
    playerBackdrop: Boolean,
    playerLyricPreview: Boolean,
    onThemePalette: (String) -> Unit,
    onPlayerBackdrop: (Boolean) -> Unit,
    onPlayerLyricPreview: (Boolean) -> Unit,
) {
    SettingsCard {
        Text(
            text = "Theme colour",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = "Recolours buttons, chips and player accents across the app.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EchoPalettes.forEach { palette ->
                ThemeSwatch(
                    palette = palette,
                    selected = palette.id == themePalette,
                    onClick = { onThemePalette(palette.id) },
                )
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant,
        )

        SettingToggle(
            title = "Artwork backdrop",
            subtitle = "Use the current cover art behind the full player.",
            checked = playerBackdrop,
            onCheckedChange = onPlayerBackdrop,
        )
        Spacer(Modifier.height(12.dp))
        SettingToggle(
            title = "Live lyric on player",
            subtitle = "Show the line being sung on the Song tab.",
            checked = playerLyricPreview,
            onCheckedChange = onPlayerLyricPreview,
        )
    }
}

@Composable
private fun ThemeSwatch(
    palette: EchoPalette,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(64.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(palette.accent)
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) {
                        palette.accentDeep
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = palette.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SettingToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun FloatingLyricsCard(
    overlayEnabled: Boolean,
    canDrawOverlays: Boolean,
    queueSize: Int,
    fontScale: Float,
    opacity: Float,
    offsetMs: Long,
    position: String,
    onToggle: (Boolean) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onFontScale: (Float) -> Unit,
    onOpacity: (Float) -> Unit,
    onOffset: (Float) -> Unit,
    onPosition: (String) -> Unit,
) {
    SettingsCard {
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
                onCheckedChange = onToggle,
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
                        TextButton(onClick = onRequestPermission) {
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
                        TextButton(onClick = onOpenAppInfo) {
                            Text("Open app info")
                        }
                    }
                }
            }
        }

        if (queueSize == 0) {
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
            onValueChange = onFontScale,
        )
        SettingSlider(
            label = "Background",
            value = opacity,
            range = SettingsRepository.MIN_OPACITY..SettingsRepository.MAX_OPACITY,
            valueLabel = "${(opacity * 100).roundToInt()}%",
            onValueChange = onOpacity,
        )
        SettingSlider(
            label = "Timing offset",
            value = offsetMs.toFloat(),
            range = SettingsRepository.MIN_OFFSET_MS.toFloat()..
                SettingsRepository.MAX_OFFSET_MS.toFloat(),
            valueLabel = "$offsetMs ms",
            steps = 79,
            onValueChange = onOffset,
        )

        Spacer(Modifier.height(6.dp))
        Text(
            text = "Position",
            style = MaterialTheme.typography.labelLarge,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EchoChip(
                label = "Top",
                selected = position == SettingsRepository.POSITION_TOP,
                onClick = { onPosition(SettingsRepository.POSITION_TOP) },
            )
            EchoChip(
                label = "Center",
                selected = position == SettingsRepository.POSITION_CENTER,
                onClick = { onPosition(SettingsRepository.POSITION_CENTER) },
            )
            EchoChip(
                label = "Bottom",
                selected = position == SettingsRepository.POSITION_BOTTOM,
                onClick = { onPosition(SettingsRepository.POSITION_BOTTOM) },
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

@Composable
private fun MusicCard(
    ui: PlayerUiState,
    onPickAudio: () -> Unit,
    onImportLyrics: () -> Unit,
    onOpenPlayer: (PlayerTab) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekQueueIndex: (Int) -> Unit,
) {
    SettingsCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MusicActionTile(
                icon = Icons.Rounded.LibraryMusic,
                title = "Local files",
                caption = "Pick audio",
                filled = true,
                modifier = Modifier.weight(1f),
                onClick = onPickAudio,
            )
            MusicActionTile(
                icon = Icons.Rounded.FileOpen,
                title = "Import .lrc",
                caption = "For current track",
                modifier = Modifier.weight(1f),
                onClick = onImportLyrics,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MusicActionTile(
                icon = Icons.Rounded.QueueMusic,
                title = "Queue",
                caption = if (ui.queueSize > 0) "${ui.queueSize} tracks" else "Empty",
                modifier = Modifier.weight(1f),
                onClick = { onOpenPlayer(PlayerTab.Queue) },
            )
            MusicActionTile(
                icon = Icons.Rounded.PlayArrow,
                title = "Now playing",
                caption = if (ui.queueSize > 0) ui.title else "Nothing yet",
                modifier = Modifier.weight(1f),
                onClick = { onOpenPlayer(PlayerTab.Song) },
            )
        }

        if (ui.queueSize > 0) {
            Spacer(Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TrackArtwork(
                            url = ui.artworkUrl,
                            modifier = Modifier.size(48.dp),
                            corner = 14.dp,
                            contentDescription = ui.title,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = ui.title,
                                style = MaterialTheme.typography.titleSmall,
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
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = onPrevious,
                            enabled = ui.hasPrevious,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous",
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Surface(
                            onClick = onPlayPause,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (ui.isPlaying) {
                                        Icons.Rounded.Pause
                                    } else {
                                        Icons.Rounded.PlayArrow
                                    },
                                    contentDescription = if (ui.isPlaying) "Pause" else "Play",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = onNext,
                            enabled = ui.hasNext,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next",
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Up next",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Open queue",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onOpenPlayer(PlayerTab.Queue) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.height(2.dp))
            val start = ui.currentIndex.coerceAtLeast(0)
            ui.queue.withIndex().drop(start).take(3).forEach { (index, item) ->
                QueuePreviewRow(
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

@Composable
private fun MusicActionTile(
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
private fun QueuePreviewRow(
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
private fun AboutCard(
    versionName: String?,
    onOpenSource: () -> Unit,
) {
    SettingsCard {
        Text(
            text = buildString {
                append("Dynamic Player")
                if (!versionName.isNullOrBlank()) append(" ").append(versionName)
            },
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "A lightweight player with synced lyrics that float over other apps. " +
                "Local playback and streaming, no account required.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Layout inspired by Echo Music (GPL-3.0). Online audio is streamed from " +
                "YouTube Music through its public InnerTube API. Lyrics come from LRCLIB " +
                "or your own .lrc files.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
        )
        Spacer(Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onOpenSource)
                .padding(vertical = 6.dp),
        ) {
            Text(
                text = "View source on GitHub",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.OpenInNew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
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
