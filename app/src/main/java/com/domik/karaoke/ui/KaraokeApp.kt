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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.domik.karaoke.KaraokeViewModel
import com.domik.karaoke.data.Screen
import com.domik.karaoke.data.Song
import com.domik.karaoke.ui.components.SongActionDialog
import com.domik.karaoke.ui.components.TvClickable
import com.domik.karaoke.ui.components.safeRequestFocus
import com.domik.karaoke.ui.player.FullscreenOverlay
import com.domik.karaoke.ui.player.YouTubePlayerHost
import com.domik.karaoke.ui.screens.ConnectScreen
import com.domik.karaoke.ui.screens.FavoritesScreen
import com.domik.karaoke.ui.screens.HistoryScreen
import com.domik.karaoke.ui.screens.QueueScreen
import com.domik.karaoke.ui.screens.SearchScreen
import com.domik.karaoke.ui.screens.SettingsScreen
import com.domik.karaoke.ui.theme.Palette

private val RAIL_WIDTH = 240.dp
private val RAIL_PADDING = 20.dp
private val MINI_PLAYER_HEIGHT = 112.dp // 16:9 của chiều rộng 200dp
private val NOW_PLAYING_TEXT_HEIGHT = 44.dp

@Composable
fun KaraokeApp(vm: KaraokeViewModel = viewModel()) {
    val context = LocalContext.current
    var dialogSong by remember { mutableStateOf<Song?>(null) }
    val navFocus = remember { Screen.entries.associateWith { FocusRequester() } }
    val showFullscreen = vm.fullscreen && vm.nowPlaying != null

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

    // Nút Back ở màn hình chọn bài
    BackHandler(enabled = !showFullscreen) {
        when {
            vm.nowPlaying != null -> vm.fullscreen = true
            vm.screen != Screen.SEARCH -> {
                vm.screen = Screen.SEARCH
                navFocus.getValue(Screen.SEARCH).safeRequestFocus()
            }
            else -> (context as? Activity)?.finish()
        }
    }

    val onSongClick: (Song) -> Unit = { dialogSong = it }

    Box(Modifier.fillMaxSize().background(Palette.background)) {
        Row(Modifier.fillMaxSize()) {
            NavRail(vm, navFocus)
            Box(Modifier.weight(1f).fillMaxHeight()) {
                when (vm.screen) {
                    Screen.SEARCH -> SearchScreen(vm, onSongClick)
                    Screen.QUEUE -> QueueScreen(vm)
                    Screen.CONNECT -> ConnectScreen(vm)
                    Screen.FAVORITES -> FavoritesScreen(vm, onSongClick)
                    Screen.HISTORY -> HistoryScreen(vm, onSongClick)
                    Screen.SETTINGS -> SettingsScreen(vm)
                }
            }
        }

        // Chỉ có một trình phát: phóng to khi hát, thu nhỏ vào góc trái khi chọn bài
        val playerModifier = when {
            showFullscreen -> Modifier.fillMaxSize()
            vm.nowPlaying != null -> Modifier
                .align(Alignment.BottomStart)
                .padding(start = RAIL_PADDING, bottom = RAIL_PADDING + NOW_PLAYING_TEXT_HEIGHT)
                .size(RAIL_WIDTH - RAIL_PADDING * 2, MINI_PLAYER_HEIGHT)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
            else -> Modifier.align(Alignment.BottomStart).size(1.dp)
        }
        YouTubePlayerHost(vm, playerModifier.background(Color.Black))

        if (showFullscreen) FullscreenOverlay(vm)

        dialogSong?.let { song ->
            SongActionDialog(song, vm) { dialogSong = null }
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
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
            Icon(Icons.Filled.Mic, contentDescription = null, tint = Palette.primary, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(8.dp))
            Text("DomiK", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
            Text(" Karaoke", style = MaterialTheme.typography.titleSmall, color = Palette.accent)
        }

        Screen.entries.forEach { screen ->
            val label = when {
                screen == Screen.QUEUE && vm.queue.isNotEmpty() -> "${screen.label} (${vm.queue.size})"
                screen == Screen.CONNECT && vm.connectedPhones > 0 -> "${screen.label} (${vm.connectedPhones})"
                else -> screen.label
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

        vm.nowPlaying?.let { playing ->
            // Thẻ "đang phát": video mini được vẽ đè lên phần trên của thẻ này
            TvClickable(
                onClick = { vm.fullscreen = true },
                modifier = Modifier.fillMaxWidth(),
                focusedScale = 1f,
            ) { focused ->
                Column {
                    Spacer(Modifier.height(MINI_PLAYER_HEIGHT))
                    Column(
                        Modifier
                            .height(NOW_PLAYING_TEXT_HEIGHT)
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            if (focused) "▶ Bấm OK để hát toàn màn hình" else playing.song.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (focused) Palette.accent else Palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (vm.isPlaying) "Đang phát" else "Tạm dừng",
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.textSecondary,
                        )
                    }
                }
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
        modifier = Modifier.fillMaxWidth().height(44.dp),
        shape = RoundedCornerShape(22.dp),
        focusedScale = 1.03f,
        containerColor = if (selected) Palette.primary.copy(alpha = 0.22f) else Color.Transparent,
        focusRequester = focusRequester,
    ) { focused ->
        Row(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected || focused) Palette.primary else Palette.textSecondary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(14.dp))
            Text(
                label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected || focused) Palette.textPrimary else Palette.textSecondary,
            )
        }
    }
}

private fun Screen.icon(): ImageVector = when (this) {
    Screen.SEARCH -> Icons.Filled.Search
    Screen.QUEUE -> Icons.Filled.LibraryMusic
    Screen.CONNECT -> Icons.Filled.PhoneAndroid
    Screen.FAVORITES -> Icons.Filled.Favorite
    Screen.HISTORY -> Icons.Filled.History
    Screen.SETTINGS -> Icons.Filled.Settings
}
