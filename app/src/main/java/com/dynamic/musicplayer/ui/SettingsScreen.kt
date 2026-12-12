package com.dynamic.musicplayer.ui

import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.saveable.rememberSaveable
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

private enum class SettingsPage {
    Root,
    Appearance,
    Playback,
    Lyrics,
    Floating,
    Library,
    About,
}

private data class SettingsSnapshot(
    val themePalette: String,
    val themeMode: String,
    val materialYou: Boolean,
    val pureBlack: Boolean,
    val playerBackdrop: Boolean,
    val playerLyricPreview: Boolean,
    val showMiniPlayer: Boolean,
    val overlayEnabled: Boolean,
    val overlayHideWhenPaused: Boolean,
    val fontScale: Float,
    val opacity: Float,
    val verticalPosition: String,
    val offsetMs: Long,
    val skipIntervalSeconds: Int,
    val showSeekButtons: Boolean,
    val keepScreenOn: Boolean,
    val pauseOnHeadphoneDisconnect: Boolean,
    val streamQuality: String,
    val animatedLyrics: Boolean,
    val lyricsScale: Float,
)

private fun SettingsRepository.snapshot(): SettingsSnapshot = SettingsSnapshot(
    themePalette = themePalette,
    themeMode = themeMode,
    materialYou = materialYou,
    pureBlack = pureBlack,
    playerBackdrop = playerBackdrop,
    playerLyricPreview = playerLyricPreview,
    showMiniPlayer = showMiniPlayer,
    overlayEnabled = overlayEnabled,
    overlayHideWhenPaused = overlayHideWhenPaused,
    fontScale = fontScale,
    opacity = overlayOpacity,
    verticalPosition = verticalPosition,
    offsetMs = offsetMs,
    skipIntervalSeconds = skipIntervalSeconds,
    showSeekButtons = showSeekButtons,
    keepScreenOn = keepScreenOn,
    pauseOnHeadphoneDisconnect = pauseOnHeadphoneDisconnect,
    streamQuality = streamQuality,
    animatedLyrics = animatedLyrics,
    lyricsScale = lyricsScale,
)

@Composable
private fun rememberSettingsSnapshot(settings: SettingsRepository): SettingsSnapshot {
    var snapshot by remember(settings) { mutableStateOf(settings.snapshot()) }
    DisposableEffect(settings) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            snapshot = settings.snapshot()
        }
        settings.registerListener(listener)
        onDispose { settings.unregisterListener(listener) }
    }
    return snapshot
}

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
    val snapshot = rememberSettingsSnapshot(settings)
    var page by rememberSaveable { mutableStateOf(SettingsPage.Root) }
    var canDrawOverlays by remember { mutableStateOf(Settings.canDrawOverlays(context)) }

    BackHandler(enabled = page != SettingsPage.Root) { page = SettingsPage.Root }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        canDrawOverlays = Settings.canDrawOverlays(context)
        context.sendBroadcast(Intent(ACTION_SYNC_OVERLAY).setPackage(context.packageName))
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

    when (page) {
        SettingsPage.Root -> SettingsHome(
            ui = ui,
            snapshot = snapshot,
            onNavigate = { page = it },
            onOpenPlayer = onOpenPlayer,
            onPlayPause = onPlayPause,
            onPrevious = onPrevious,
            onNext = onNext,
        )

        SettingsPage.Appearance -> AppearancePage(
            snapshot = snapshot,
            settings = settings,
            onBack = { page = SettingsPage.Root },
            onOpenLyrics = { page = SettingsPage.Lyrics },
        )

        SettingsPage.Playback -> PlaybackPage(
            snapshot = snapshot,
            settings = settings,
            onBack = { page = SettingsPage.Root },
        )

        SettingsPage.Lyrics -> LyricsSettingsPage(
            snapshot = snapshot,
            settings = settings,
            onImportLyrics = onImportLyrics,
            onBack = { page = SettingsPage.Root },
        )

        SettingsPage.Floating -> FloatingLyricsPage(
            snapshot = snapshot,
            settings = settings,
            ui = ui,
            canDrawOverlays = canDrawOverlays,
            onRequestPermission = requestOverlayPermission,
            onOpenAppInfo = openAppInfo,
            onBack = { page = SettingsPage.Root },
        )

        SettingsPage.Library -> LibraryPage(
            ui = ui,
            onPickAudio = onPickAudio,
            onImportLyrics = onImportLyrics,
            onOpenPlayer = onOpenPlayer,
            onPlayPause = onPlayPause,
            onPrevious = onPrevious,
            onNext = onNext,
            onSeekQueueIndex = onSeekQueueIndex,
            onOpenAppInfo = openAppInfo,
            onClearAll = {
                settings.clearAll()
                context.sendBroadcast(
                    Intent(ACTION_SYNC_OVERLAY).setPackage(context.packageName),
                )
            },
            onBack = { page = SettingsPage.Root },
        )

        SettingsPage.About -> AboutPage(
            snapshot = snapshot,
            onOpenSource = openSource,
            onBack = { page = SettingsPage.Root },
        )
    }
}

@Composable
private fun SettingsHome(
    ui: PlayerUiState,
    snapshot: SettingsSnapshot,
    onNavigate: (SettingsPage) -> Unit,
    onOpenPlayer: (PlayerTab) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    val palette = echoPalette(snapshot.themePalette)
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 190.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.displaySmall,
                )
                Text(
                    text = "Make the player feel like yours",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            AppearancePreviewCard(
                snapshot = snapshot,
                palette = palette,
                onClick = { onNavigate(SettingsPage.Appearance) },
            )
        }

        if (ui.queueSize > 0) {
            item {
                NowPlayingSettingsCard(
                    ui = ui,
                    onOpenPlayer = onOpenPlayer,
                    onPlayPause = onPlayPause,
                    onPrevious = onPrevious,
                    onNext = onNext,
                )
            }
        }

        item { SectionHeader(title = "Personalise") }

        item {
            SettingsGroup {
                SettingsCategoryRow(
                    icon = Icons.Rounded.Palette,
                    title = "Appearance",
                    subtitle = themeSummary(snapshot),
                    onClick = { onNavigate(SettingsPage.Appearance) },
                )
                SettingsDivider()
                SettingsCategoryRow(
                    icon = Icons.Rounded.GraphicEq,
                    title = "Lyrics",
                    subtitle = "Animation, text size and timing",
                    onClick = { onNavigate(SettingsPage.Lyrics) },
                )
                SettingsDivider()
                SettingsCategoryRow(
                    icon = Icons.Rounded.Wallpaper,
                    title = "Floating lyrics",
                    subtitle = if (snapshot.overlayEnabled) {
                        "Overlay is on · ${(snapshot.fontScale * 100).roundToInt()}% text"
                    } else {
                        "Show the current line over other apps"
                    },
                    onClick = { onNavigate(SettingsPage.Floating) },
                )
            }
        }

        item { SectionHeader(title = "Player & library") }

        item {
            SettingsGroup {
                SettingsCategoryRow(
                    icon = Icons.Rounded.VolumeUp,
                    title = "Playback",
                    subtitle = streamQualityLabel(snapshot.streamQuality) +
                        " · skip ${snapshot.skipIntervalSeconds}s",
                    onClick = { onNavigate(SettingsPage.Playback) },
                )
                SettingsDivider()
                SettingsCategoryRow(
                    icon = Icons.Rounded.LibraryMusic,
                    title = "Library & queue",
                    subtitle = if (ui.queueSize > 0) {
                        "${ui.queueSize} track(s) in the queue"
                    } else {
                        "Local files, .lrc import and queue tools"
                    },
                    onClick = { onNavigate(SettingsPage.Library) },
                )
            }
        }

        item { SectionHeader(title = "App") }

        item {
            SettingsGroup {
                SettingsCategoryRow(
                    icon = Icons.Rounded.Info,
                    title = "About Dynamic Player",
                    subtitle = "Version, source and credits",
                    onClick = { onNavigate(SettingsPage.About) },
                )
            }
        }

        item {
            Text(
                text = "Layout inspired by Echo Music · GPL-3.0",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            )
        }
    }
}

private fun themeSummary(snapshot: SettingsSnapshot): String {
    val mode = when (snapshot.themeMode) {
        SettingsRepository.THEME_LIGHT -> "Light"
        SettingsRepository.THEME_DARK -> "Dark"
        else -> "System"
    }
    val colour = if (snapshot.materialYou) {
        "Material You"
    } else {
        echoPalette(snapshot.themePalette).label
    }
    val black = if (snapshot.pureBlack) " · pure black" else ""
    return "$mode · $colour$black"
}

private fun streamQualityLabel(value: String): String = when (value) {
    SettingsRepository.STREAM_BALANCED -> "Balanced stream"
    SettingsRepository.STREAM_SAVER -> "Data saver"
    else -> "High quality stream"
}

@Composable
private fun AppearancePreviewCard(
    snapshot: SettingsSnapshot,
    palette: EchoPalette,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        color = palette.accentDeep,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(palette.accent)
                    .border(2.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (snapshot.themeMode == SettingsRepository.THEME_DARK) {
                        Icons.Rounded.DarkMode
                    } else if (snapshot.themeMode == SettingsRepository.THEME_LIGHT) {
                        Icons.Rounded.LightMode
                    } else {
                        Icons.Rounded.SettingsBrightness
                    },
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Your look",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.68f),
                )
                Text(
                    text = themeSummary(snapshot),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Tap to change mode, colour and player style",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f),
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.72f),
            )
        }
    }
}

@Composable
private fun NowPlayingSettingsCard(
    ui: PlayerUiState,
    onOpenPlayer: (PlayerTab) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    SettingsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TrackArtwork(
                url = ui.artworkUrl,
                modifier = Modifier.size(56.dp),
                corner = 16.dp,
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
                    text = ui.artist.ifBlank { "Unknown artist" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(6.dp))
            IconButton(
                onClick = onPrevious,
                enabled = ui.hasPrevious,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    modifier = Modifier.size(21.dp),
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
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            IconButton(
                onClick = onNext,
                enabled = ui.hasNext,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    modifier = Modifier.size(21.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Now playing",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { onOpenPlayer(PlayerTab.Queue) }) {
                Text("Queue · ${ui.queueSize}")
            }
            TextButton(onClick = { onOpenPlayer(PlayerTab.Song) }) {
                Text("Open player")
            }
        }
    }
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp), content = content)
    }
}

@Composable
private fun SettingsCategoryRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(6.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 66.dp, end = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
    )
}

@Composable
private fun SettingsPage(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    content: LazyListScope.() -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 190.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SettingsPageHeader(title = title, subtitle = subtitle, onBack = onBack)
        }
        content()
    }
}

@Composable
private fun SettingsPageHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        EchoCircleButton(
            icon = Icons.Rounded.ArrowBack,
            contentDescription = "Back",
            onClick = onBack,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AppearancePage(
    snapshot: SettingsSnapshot,
    settings: SettingsRepository,
    onBack: () -> Unit,
    onOpenLyrics: () -> Unit,
) {
    SettingsPage(
        title = "Appearance",
        subtitle = "Theme mode, colour and player style",
        onBack = onBack,
    ) {
        item {
            SettingsCard {
                Text(
                    text = "Theme mode",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "Follow the system, or lock the app to light or dark.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThemeModeChip(
                        label = "Follow system",
                        icon = Icons.Rounded.SettingsBrightness,
                        selected = snapshot.themeMode == SettingsRepository.THEME_SYSTEM,
                        onClick = { settings.themeMode = SettingsRepository.THEME_SYSTEM },
                    )
                    ThemeModeChip(
                        label = "Light",
                        icon = Icons.Rounded.LightMode,
                        selected = snapshot.themeMode == SettingsRepository.THEME_LIGHT,
                        onClick = { settings.themeMode = SettingsRepository.THEME_LIGHT },
                    )
                    ThemeModeChip(
                        label = "Dark",
                        icon = Icons.Rounded.DarkMode,
                        selected = snapshot.themeMode == SettingsRepository.THEME_DARK,
                        onClick = { settings.themeMode = SettingsRepository.THEME_DARK },
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Follow system keeps the app in sync with Android's dark mode.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SettingsCard {
                SettingToggle(
                    title = "Material You",
                    subtitle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        "Derive every accent from your wallpaper. Turns off custom colours."
                    } else {
                        "Needs Android 12 or newer."
                    },
                    checked = snapshot.materialYou,
                    enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                    onCheckedChange = {
                        settings.materialYou = it
                    },
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 14.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Accent colour",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = if (snapshot.materialYou) {
                                "Wallpaper colours are in use. Pick a swatch to override."
                            } else {
                                "Recolours buttons, chips and the player."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    EchoPalettes.forEach { palette ->
                        ThemeSwatch(
                            palette = palette,
                            selected = !snapshot.materialYou &&
                                palette.id == snapshot.themePalette,
                            onClick = {
                                settings.materialYou = false
                                settings.themePalette = palette.id
                            },
                        )
                    }
                }
            }
        }

        item {
            SettingsCard {
                SettingToggle(
                    title = "Pure black",
                    subtitle = "Use true black surfaces in dark mode and in the full player.",
                    checked = snapshot.pureBlack,
                    onCheckedChange = { settings.pureBlack = it },
                )
            }
        }

        item {
            SettingsCard {
                SectionLabel("Player")
                SettingToggle(
                    title = "Artwork backdrop",
                    subtitle = "Use the current cover art behind the full player.",
                    checked = snapshot.playerBackdrop,
                    onCheckedChange = { settings.playerBackdrop = it },
                )
                Spacer(Modifier.height(12.dp))
                SettingToggle(
                    title = "Show mini player",
                    subtitle = "Keep a compact player above the bottom navigation.",
                    checked = snapshot.showMiniPlayer,
                    onCheckedChange = { settings.showMiniPlayer = it },
                )
                Spacer(Modifier.height(12.dp))
                SettingToggle(
                    title = "Live lyric on player",
                    subtitle = "Show the line being sung on the Song tab.",
                    checked = snapshot.playerLyricPreview,
                    onCheckedChange = { settings.playerLyricPreview = it },
                )
                Spacer(Modifier.height(6.dp))
                SettingsLinkRow(
                    title = "Lyrics presentation",
                    subtitle = "Animation, text size and timing",
                    onClick = onOpenLyrics,
                )
            }
        }
    }
}

@Composable
private fun PlaybackPage(
    snapshot: SettingsSnapshot,
    settings: SettingsRepository,
    onBack: () -> Unit,
) {
    SettingsPage(
        title = "Playback",
        subtitle = "Streaming quality and listening controls",
        onBack = onBack,
    ) {
        item {
            SettingsCard {
                SectionLabel("Online stream quality")
                Text(
                    text = "YouTube Music streams are resolved on demand. Higher quality " +
                        "uses more data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EchoChip(
                        label = "High",
                        selected = snapshot.streamQuality == SettingsRepository.STREAM_HIGH,
                        onClick = { settings.streamQuality = SettingsRepository.STREAM_HIGH },
                    )
                    EchoChip(
                        label = "Balanced",
                        selected = snapshot.streamQuality == SettingsRepository.STREAM_BALANCED,
                        onClick = {
                            settings.streamQuality = SettingsRepository.STREAM_BALANCED
                        },
                    )
                    EchoChip(
                        label = "Data saver",
                        selected = snapshot.streamQuality == SettingsRepository.STREAM_SAVER,
                        onClick = { settings.streamQuality = SettingsRepository.STREAM_SAVER },
                    )
                }
            }
        }

        item {
            SettingsCard {
                SectionLabel("Skip buttons")
                SettingSlider(
                    label = "Jump distance",
                    value = snapshot.skipIntervalSeconds.toFloat(),
                    range = SettingsRepository.MIN_SKIP_SECONDS.toFloat()..
                        SettingsRepository.MAX_SKIP_SECONDS.toFloat(),
                    valueLabel = "${snapshot.skipIntervalSeconds}s",
                    steps = SettingsRepository.MAX_SKIP_SECONDS -
                        SettingsRepository.MIN_SKIP_SECONDS - 1,
                    onValueChange = {
                        settings.skipIntervalSeconds = it.roundToInt()
                    },
                )
                Spacer(Modifier.height(8.dp))
                SettingToggle(
                    title = "Show skip buttons",
                    subtitle = "Display the rewind and forward controls on the player.",
                    checked = snapshot.showSeekButtons,
                    onCheckedChange = { settings.showSeekButtons = it },
                )
            }
        }

        item {
            SettingsCard {
                SectionLabel("During playback")
                SettingToggle(
                    title = "Keep screen on",
                    subtitle = "Prevent the display from sleeping while the player is open.",
                    checked = snapshot.keepScreenOn,
                    onCheckedChange = { settings.keepScreenOn = it },
                )
                Spacer(Modifier.height(12.dp))
                SettingToggle(
                    title = "Pause when headphones disconnect",
                    subtitle = "Stop playback when a wired or Bluetooth headset goes away.",
                    checked = snapshot.pauseOnHeadphoneDisconnect,
                    onCheckedChange = { settings.pauseOnHeadphoneDisconnect = it },
                )
            }
        }
    }
}

@Composable
private fun LyricsSettingsPage(
    snapshot: SettingsSnapshot,
    settings: SettingsRepository,
    onImportLyrics: () -> Unit,
    onBack: () -> Unit,
) {
    SettingsPage(
        title = "Lyrics",
        subtitle = "Presentation, animation and sync",
        onBack = onBack,
    ) {
        item {
            SettingsCard {
                SectionLabel("On the player")
                SettingToggle(
                    title = "Live lyric preview",
                    subtitle = "Show the line being sung on the Song tab.",
                    checked = snapshot.playerLyricPreview,
                    onCheckedChange = { settings.playerLyricPreview = it },
                )
                Spacer(Modifier.height(12.dp))
                SettingToggle(
                    title = "Animated lyrics",
                    subtitle = "Scale and fade lines as they become active.",
                    checked = snapshot.animatedLyrics,
                    onCheckedChange = { settings.animatedLyrics = it },
                )
                Spacer(Modifier.height(10.dp))
                SettingSlider(
                    label = "Lyrics text size",
                    value = snapshot.lyricsScale,
                    range = SettingsRepository.MIN_LYRICS_SCALE..
                        SettingsRepository.MAX_LYRICS_SCALE,
                    valueLabel = "${(snapshot.lyricsScale * 100).roundToInt()}%",
                    steps = 5,
                    onValueChange = { settings.lyricsScale = it },
                )
            }
        }

        item {
            SettingsCard {
                SectionLabel("Sync")
                SettingSlider(
                    label = "Timing offset",
                    value = snapshot.offsetMs.toFloat(),
                    range = SettingsRepository.MIN_OFFSET_MS.toFloat()..
                        SettingsRepository.MAX_OFFSET_MS.toFloat(),
                    valueLabel = "${snapshot.offsetMs} ms",
                    steps = 79,
                    onValueChange = { value ->
                        settings.offsetMs = (value / 50f).roundToInt() * 50L
                    },
                )
                Text(
                    text = "Positive offset shows lyrics earlier; negative shows them later. " +
                        "The same offset is used by floating lyrics.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        item {
            SettingsCard {
                SectionLabel("Your own lyrics")
                Text(
                    text = "Dynamic Player finds synced lyrics on LRCLIB. If a song is missing, " +
                        "import an enhanced .lrc file for word-by-word highlights.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                SettingsLinkRow(
                    title = "Import .lrc for the current track",
                    subtitle = "Timestamps and optional word sync",
                    onClick = onImportLyrics,
                )
            }
        }
    }
}

@Composable
private fun FloatingLyricsPage(
    snapshot: SettingsSnapshot,
    settings: SettingsRepository,
    ui: PlayerUiState,
    canDrawOverlays: Boolean,
    onRequestPermission: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    SettingsPage(
        title = "Floating lyrics",
        subtitle = "Keep the current line above other apps",
        onBack = onBack,
    ) {
        item {
            SettingsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Floating lyrics",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "The overlay follows playback while the screen is on.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = snapshot.overlayEnabled,
                        onCheckedChange = { enabled ->
                            settings.overlayEnabled = enabled
                            if (enabled && !Settings.canDrawOverlays(context)) {
                                onRequestPermission()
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
                                    text = "Android may mark this restricted for apps installed " +
                                        "outside a store. Open App info, tap ⋮, choose " +
                                        "“Allow restricted settings”, then retry.",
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

                if (ui.queueSize == 0) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Play a track to start the overlay.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            SettingsCard {
                SectionLabel("Appearance")
                SettingSlider(
                    label = "Text size",
                    value = snapshot.fontScale,
                    range = SettingsRepository.MIN_FONT_SCALE..
                        SettingsRepository.MAX_FONT_SCALE,
                    valueLabel = "${(snapshot.fontScale * 100).roundToInt()}%",
                    onValueChange = { settings.fontScale = it },
                )
                SettingSlider(
                    label = "Background",
                    value = snapshot.opacity,
                    range = SettingsRepository.MIN_OPACITY..SettingsRepository.MAX_OPACITY,
                    valueLabel = "${(snapshot.opacity * 100).roundToInt()}%",
                    onValueChange = { settings.overlayOpacity = it },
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
                        selected = snapshot.verticalPosition == SettingsRepository.POSITION_TOP,
                        onClick = { settings.verticalPosition = SettingsRepository.POSITION_TOP },
                    )
                    EchoChip(
                        label = "Center",
                        selected = snapshot.verticalPosition ==
                            SettingsRepository.POSITION_CENTER,
                        onClick = {
                            settings.verticalPosition = SettingsRepository.POSITION_CENTER
                        },
                    )
                    EchoChip(
                        label = "Bottom",
                        selected = snapshot.verticalPosition ==
                            SettingsRepository.POSITION_BOTTOM,
                        onClick = {
                            settings.verticalPosition = SettingsRepository.POSITION_BOTTOM
                        },
                    )
                }
            }
        }

        item {
            SettingsCard {
                SectionLabel("Behaviour")
                SettingToggle(
                    title = "Hide while paused",
                    subtitle = "Remove the overlay when playback is paused.",
                    checked = snapshot.overlayHideWhenPaused,
                    onCheckedChange = { settings.overlayHideWhenPaused = it },
                )
                Spacer(Modifier.height(12.dp))
                SettingSlider(
                    label = "Timing offset",
                    value = snapshot.offsetMs.toFloat(),
                    range = SettingsRepository.MIN_OFFSET_MS.toFloat()..
                        SettingsRepository.MAX_OFFSET_MS.toFloat(),
                    valueLabel = "${snapshot.offsetMs} ms",
                    steps = 79,
                    onValueChange = { value ->
                        settings.offsetMs = (value / 50f).roundToInt() * 50L
                    },
                )
            }
        }
    }
}

@Composable
private fun LibraryPage(
    ui: PlayerUiState,
    onPickAudio: () -> Unit,
    onImportLyrics: () -> Unit,
    onOpenPlayer: (PlayerTab) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekQueueIndex: (Int) -> Unit,
    onOpenAppInfo: () -> Unit,
    onClearAll: () -> Unit,
    onBack: () -> Unit,
) {
    var confirmReset by remember { mutableStateOf(false) }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset preferences?") },
            text = {
                Text(
                    "Theme, lyrics, overlay and playback options return to their defaults. " +
                        "Your music files and imported lyrics are not deleted.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmReset = false
                        onClearAll()
                    },
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    SettingsPage(
        title = "Library & queue",
        subtitle = "Local files, lyrics and playback tools",
        onBack = onBack,
    ) {
        item {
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
                        caption = "Current track",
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
            }
        }

        if (ui.queueSize > 0) {
            item {
                SettingsCard {
                    SectionLabel("Now playing")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TrackArtwork(
                            url = ui.artworkUrl,
                            modifier = Modifier.size(56.dp),
                            corner = 16.dp,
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
                        IconButton(onClick = onPrevious, enabled = ui.hasPrevious) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous",
                            )
                        }
                        IconButton(onClick = onPlayPause) {
                            Icon(
                                imageVector = if (ui.isPlaying) {
                                    Icons.Rounded.Pause
                                } else {
                                    Icons.Rounded.PlayArrow
                                },
                                contentDescription = if (ui.isPlaying) "Pause" else "Play",
                            )
                        }
                        IconButton(onClick = onNext, enabled = ui.hasNext) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next",
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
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
                    ui.queue.withIndex().drop(start).take(4).forEach { (index, item) ->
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

        item {
            SettingsCard {
                SectionLabel("Storage & data")
                SettingsLinkRow(
                    title = "Open app info",
                    subtitle = "Permissions, storage and notification controls",
                    onClick = onOpenAppInfo,
                )
                SettingsDivider()
                SettingsLinkRow(
                    title = "Reset preferences",
                    subtitle = "Restore all app settings to defaults",
                    icon = Icons.Rounded.DeleteSweep,
                    danger = true,
                    onClick = { confirmReset = true },
                )
            }
        }
    }
}

@Composable
private fun AboutPage(
    snapshot: SettingsSnapshot,
    onOpenSource: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull()
    }

    SettingsPage(
        title = "About",
        subtitle = "Dynamic Player and its open-source credits",
        onBack = onBack,
    ) {
        item {
            SettingsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Dynamic Player",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = versionName?.let { "Version $it" } ?: "Version unknown",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Contrast,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "A lightweight player with synced lyrics that float over other apps. " +
                        "Local playback and streaming, no account required.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SettingsCard {
                SectionLabel("Credits")
                Text(
                    text = "Layout inspired by Echo Music (GPL-3.0). Online audio is streamed " +
                        "from YouTube Music through its public InnerTube API. Lyrics come " +
                        "from LRCLIB or your own .lrc files.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Dynamic colour",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = if (snapshot.materialYou) {
                                "Material You is active"
                            } else {
                                "Uses the selected " +
                                    "${echoPalette(snapshot.themePalette).label} palette"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                SettingsLinkRow(
                    title = "View source on GitHub",
                    subtitle = "github.com/OPTIMALGLADIUS/Dynamic-Player",
                    icon = Icons.Rounded.OpenInNew,
                    onClick = onOpenSource,
                )
            }
        }

        item {
            Text(
                text = "GPL-3.0 · Made for local files and public catalog streaming.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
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
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun ThemeModeChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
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
    enabled: Boolean = true,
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
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                },
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                    alpha = if (enabled) 1f else 0.6f,
                ),
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun SettingsLinkRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    icon: ImageVector = Icons.Rounded.ChevronRight,
    danger: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (danger) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (danger) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(19.dp),
        )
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
