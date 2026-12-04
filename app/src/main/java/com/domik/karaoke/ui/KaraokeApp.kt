package com.domik.karaoke.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.domik.karaoke.KaraokeViewModel
import com.domik.karaoke.data.Screen
import com.domik.karaoke.data.Song
import com.domik.karaoke.ui.components.ConnectCard
import com.domik.karaoke.ui.components.SongActionDialog
import com.domik.karaoke.ui.components.TvClickable
import com.domik.karaoke.ui.components.safeRequestFocus
import com.domik.karaoke.ui.player.FullscreenOverlay
import com.domik.karaoke.ui.player.YouTubePlayerHost
import com.domik.karaoke.ui.screens.LibraryScreen
import com.domik.karaoke.ui.screens.QueueScreen
import com.domik.karaoke.ui.screens.SearchScreen
import com.domik.karaoke.ui.screens.SettingsScreen
import com.domik.karaoke.ui.theme.Palette

private val RAIL_WIDTH = 220.dp
private val RAIL_PADDING = 16.dp

// Cột bên phải khi đang hát: danh sách "Tiếp theo" + video thu nhỏ ở góc dưới phải
private val PANEL_WIDTH = 352.dp
private val PANEL_PADDING = 16.dp
private val MINI_WIDTH = PANEL_WIDTH - PANEL_PADDING * 2 // 320dp
private val MINI_HEIGHT = 180.dp // 16:9
private val MINI_CAPTION_HEIGHT = 40.dp

@Composable
fun KaraokeApp(vm: KaraokeViewModel = viewModel()) {
    val context = LocalContext.current
    // Bài đang mở hộp thoại + id playlist (nếu mở từ một playlist)
    var dialogSong by remember { mutableStateOf<Pair<Song, Long?>?>(null) }
    val navFocus = remember { Screen.entries.associateWith { FocusRequester() } }
    val playing = vm.nowPlaying != null
    val showFullscreen = vm.fullscreen && playing

    // Bật/tắt micro chấm điểm theo việc app có đang hiện trên màn hình hay không
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> vm.onAppVisibilityChanged(true)
                Lifecycle.Event.ON_STOP -> vm.onAppVisibilityChanged(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        vm.messages.collect { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }

    // Khi thoát toàn màn hình (hoặc mở app), đưa focus về menu bên trái
    LaunchedEffect(showFullscreen) {
        if (!showFullscreen) {
            withFrameNanos { }
            navFocus.getValue(vm.screen).safeRequestFocus()
        }
    }

    BackHandler(enabled = !showFullscreen) {
        when {
            playing -> vm.fullscreen = true
            vm.screen != Screen.SEARCH -> {
                vm.screen = Screen.SEARCH
                navFocus.getValue(Screen.SEARCH).safeRequestFocus()
            }
            else -> (context as? Activity)?.finish()
        }
    }

    val onSongClick: (Song) -> Unit = { dialogSong = it to null }

    Box(Modifier.fillMaxSize().background(Palette.background)) {
        Row(Modifier.fillMaxSize()) {
            NavRail(vm, navFocus)
            Box(Modifier.weight(1f).fillMaxHeight()) {
                when (vm.screen) {
                    Screen.SEARCH -> SearchScreen(vm, onSongClick)
                    Screen.QUEUE -> QueueScreen(vm)
                    Screen.LIBRARY -> LibraryScreen(vm) { song, playlistId -> dialogSong = song to playlistId }
                    Screen.SETTINGS -> SettingsScreen(vm)
                }
            }
            if (playing) NowPlayingPanel(vm)
        }

        // Chỉ có MỘT trình phát: phóng to khi hát, thu nhỏ vào góc dưới phải khi chọn bài
        val playerModifier = when {
            showFullscreen -> Modifier.fillMaxSize()
            playing -> Modifier
                .align(Alignment.BottomEnd)
                .padding(end = PANEL_PADDING, bottom = PANEL_PADDING + MINI_CAPTION_HEIGHT)
                .size(MINI_WIDTH, MINI_HEIGHT)
                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
            else -> Modifier.align(Alignment.BottomEnd).size(1.dp)
        }
        YouTubePlayerHost(vm, playerModifier.background(Color.Black))

        if (showFullscreen) FullscreenOverlay(vm)

        dialogSong?.let { (song, playlistId) ->
            SongActionDialog(song, vm, playlistId) { dialogSong = null }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun NavRail(vm: KaraokeViewModel, navFocus: Map<Screen, FocusRequester>) {
    Column(
        Modifier
            .width(RAIL_WIDTH)
            .fillMaxHeight()
            .background(Palette.rail)
            .padding(start = RAIL_PADDING, end = RAIL_PADDING, top = 20.dp, bottom = RAIL_PADDING)
            // Đi từ nội dung sang trái luôn rơi vào mục đang chọn
            .focusProperties { enter = { navFocus.getValue(vm.screen) } }
            .focusGroup(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 8.dp, bottom = 12.dp),
        ) {
            Icon(Icons.Filled.Mic, contentDescription = null, tint = Palette.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text("DomiK", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(" Karaoke", style = MaterialTheme.typography.titleMedium, color = Palette.textSecondary)
        }

        Screen.entries.forEach { screen ->
            val label = if (screen == Screen.QUEUE && vm.queue.isNotEmpty()) {
                "${screen.label} (${vm.queue.size})"
            } else {
                screen.label
            }
            NavItem(
                icon = screen.icon(),
                label = label,
                selected = vm.screen == screen,
                focusRequester = navFocus.getValue(screen),
                onClick = { vm.screen = screen },
            )
        }

        Spacer(Modifier.weight(1f))

        // Mã QR + WiFi + mã kết nối cho điện thoại
        ConnectCard(vm, Modifier.fillMaxWidth())
    }
}

/** Cột bên phải khi đang hát: các bài tiếp theo ở trên, video thu nhỏ ở dưới. */
@Composable
private fun NowPlayingPanel(vm: KaraokeViewModel) {
    val current = vm.nowPlaying ?: return
    Column(
        Modifier
            .width(PANEL_WIDTH)
            .fillMaxHeight()
            .background(Palette.rail)
            .padding(PANEL_PADDING),
    ) {
        Text("Tiếp theo", style = MaterialTheme.typography.titleSmall, color = Palette.textSecondary)
        Spacer(Modifier.height(8.dp))
        if (vm.queue.isEmpty()) {
            Text(
                "Hàng chờ trống. Chọn bài để hát tiếp.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.textSecondary,
            )
        }
        vm.queue.take(MAX_UP_NEXT).forEachIndexed { index, item ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(42.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${index + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    color = Palette.textSecondary,
                    modifier = Modifier.width(22.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        item.song.title,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    item.addedBy?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = Palette.accent, maxLines = 1)
                    }
                }
            }
        }
        if (vm.queue.size > MAX_UP_NEXT) {
            Text(
                "+${vm.queue.size - MAX_UP_NEXT} bài nữa",
                style = MaterialTheme.typography.labelSmall,
                color = Palette.textSecondary,
            )
        }

        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(MINI_HEIGHT)) // video được vẽ đè lên đúng chỗ này

        TvClickable(
            onClick = { vm.fullscreen = true },
            modifier = Modifier
                .fillMaxWidth()
                .height(MINI_CAPTION_HEIGHT),
            shape = RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp),
            focusedScale = 1f,
        ) { focused ->
            Row(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (focused) "Hát toàn màn hình" else current.song.title,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(Icons.Filled.Fullscreen, contentDescription = "Toàn màn hình", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun NavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    focusRequester: FocusRequester,
    onClick: () -> Unit,
) {
    TvClickable(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(40.dp),
        shape = RoundedCornerShape(8.dp),
        focusedScale = 1f,
        containerColor = if (selected) Palette.surface else Color.Transparent,
        focusRequester = focusRequester,
    ) { focused ->
        Row(
            Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) Palette.primary else if (focused) Palette.textPrimary else Palette.textSecondary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected || focused) Palette.textPrimary else Palette.textSecondary,
            )
        }
    }
}

private const val MAX_UP_NEXT = 5

@Suppress("DEPRECATION") // Icons.Filled.QueueMusic
private fun Screen.icon(): ImageVector = when (this) {
    Screen.SEARCH -> Icons.Filled.Search
    Screen.QUEUE -> Icons.Filled.QueueMusic
    Screen.LIBRARY -> Icons.Filled.LibraryMusic
    Screen.SETTINGS -> Icons.Filled.Settings
}
