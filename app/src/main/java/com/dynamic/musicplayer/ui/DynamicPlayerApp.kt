package com.dynamic.musicplayer.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dynamic.musicplayer.online.OnlineMusicViewModel
import com.dynamic.musicplayer.overlay.SettingsRepository
import com.dynamic.musicplayer.playback.PlayerViewModel

@Composable
fun DynamicPlayerApp(
    playerVm: PlayerViewModel = viewModel(),
    onlineVm: OnlineMusicViewModel = viewModel(),
) {
    val context = LocalContext.current
    val ui by playerVm.ui.collectAsStateWithLifecycle()
    val online by onlineVm.state.collectAsStateWithLifecycle()
    val settings = remember(context) { SettingsRepository(context) }
    val darkTheme = LocalEchoDarkTheme.current

    var showMiniPlayer by remember { mutableStateOf(settings.showMiniPlayer) }

    DisposableEffect(settings) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == SettingsRepository.KEY_SHOW_MINI_PLAYER) {
                showMiniPlayer = settings.showMiniPlayer
            }
        }
        settings.registerListener(listener)
        onDispose { settings.unregisterListener(listener) }
    }

    var tab by rememberSaveable { mutableStateOf(AppTab.Home) }
    var playerOpen by rememberSaveable { mutableStateOf(false) }
    var playerTab by rememberSaveable { mutableStateOf(PlayerTab.Song) }

    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris -> if (uris.isNotEmpty()) playerVm.addTracks(uris) }

    val lrcPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(playerVm::importLyrics) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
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
            playerVm.clearNotice()
        }
    }

    val view = LocalView.current
    SideEffect {
        val window = context.findActivity()?.window ?: return@SideEffect
        val lightSystemBars = !playerOpen && !darkTheme
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = lightSystemBars
            isAppearanceLightNavigationBars = lightSystemBars
        }
    }

    BackHandler(enabled = playerOpen) { playerOpen = false }
    BackHandler(enabled = !playerOpen && tab != AppTab.Home) { tab = AppTab.Home }

    val openPlayer: (PlayerTab) -> Unit = { target ->
        playerTab = target
        playerOpen = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        when (tab) {
            AppTab.Home -> HomeScreen(
                ui = ui,
                online = online,
                onOpenPlayer = openPlayer,
                onPlayOnline = playerVm::playOnlineQueue,
                onRefreshOnline = onlineVm::loadTrending,
                onSearchTopic = { query ->
                    onlineVm.onQueryChange(query)
                    onlineVm.submit()
                    tab = AppTab.Search
                },
                onOpenSearch = { tab = AppTab.Search },
                onOpenSettings = { tab = AppTab.Settings },
                onPickAudio = { audioPicker.launch(arrayOf("audio/*")) },
                onPlayPause = playerVm::playPause,
            )

            AppTab.Search -> SearchScreen(
                online = online,
                onQueryChange = onlineVm::onQueryChange,
                onSubmit = onlineVm::submit,
                onRetry = onlineVm::refresh,
                onPlayOnline = playerVm::playOnlineQueue,
            )

            AppTab.Settings -> SettingsScreen(
                ui = ui,
                onPickAudio = { audioPicker.launch(arrayOf("audio/*")) },
                onImportLyrics = { lrcPicker.launch(arrayOf("*/*")) },
                onOpenPlayer = openPlayer,
                onPlayPause = playerVm::playPause,
                onPrevious = playerVm::previous,
                onNext = playerVm::next,
                onSeekQueueIndex = playerVm::seekToQueueIndex,
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (ui.queueSize > 0 && showMiniPlayer) {
                MiniPlayerBar(
                    ui = ui,
                    onOpen = { openPlayer(PlayerTab.Song) },
                    onPlayPause = playerVm::playPause,
                    onPrevious = playerVm::previous,
                    onNext = playerVm::next,
                )
            }
            EchoNavBar(
                selected = tab,
                onSelect = { tab = it },
            )
        }

        AnimatedVisibility(
            visible = playerOpen,
            enter = fadeIn(tween(180)) + slideInVertically(
                animationSpec = tween(320),
                initialOffsetY = { it },
            ),
            exit = fadeOut(tween(160)) + slideOutVertically(
                animationSpec = tween(260),
                targetOffsetY = { it },
            ),
        ) {
            PlayerScreen(
                ui = ui,
                selectedTab = playerTab,
                onTabChange = { playerTab = it },
                onClose = { playerOpen = false },
                onOpenSettings = {
                    playerOpen = false
                    tab = AppTab.Settings
                },
                onImportLyrics = { lrcPicker.launch(arrayOf("*/*")) },
                onPlayPause = playerVm::playPause,
                onPrevious = playerVm::previous,
                onNext = playerVm::next,
                onSkipBy = playerVm::skipBy,
                onSeek = playerVm::seekTo,
                onSeekQueueIndex = playerVm::seekToQueueIndex,
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
