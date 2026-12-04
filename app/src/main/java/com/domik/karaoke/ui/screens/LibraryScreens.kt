package com.domik.karaoke.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.domik.karaoke.KaraokeViewModel
import com.domik.karaoke.data.Song
import com.domik.karaoke.ui.components.SongGrid
import com.domik.karaoke.ui.components.TvButton
import com.domik.karaoke.ui.theme.Palette

@Composable
fun FavoritesScreen(vm: KaraokeViewModel, onSongClick: (Song) -> Unit) {
    LibraryScreen(
        title = "Yêu thích",
        songs = vm.favorites,
        favoriteIds = vm.favorites.map { it.id }.toSet(),
        emptyText = "Chưa có bài yêu thích.\nBấm vào một bài và chọn \"Thêm vào yêu thích\".",
        onSongClick = onSongClick,
    )
}

@Composable
fun HistoryScreen(vm: KaraokeViewModel, onSongClick: (Song) -> Unit) {
    LibraryScreen(
        title = "Đã hát gần đây",
        songs = vm.history,
        favoriteIds = vm.favorites.map { it.id }.toSet(),
        emptyText = "Chưa hát bài nào.",
        onSongClick = onSongClick,
        action = {
            if (vm.history.isNotEmpty()) TvButton("Xóa lịch sử", vm::clearHistory, icon = Icons.Filled.DeleteSweep)
        },
    )
}

@Composable
private fun LibraryScreen(
    title: String,
    songs: List<Song>,
    favoriteIds: Set<String>,
    emptyText: String,
    onSongClick: (Song) -> Unit,
    action: @Composable () -> Unit = {},
) {
    Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(8.dp))
            Text("${songs.size} bài", color = Palette.textSecondary, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.weight(1f))
            action()
        }
        Spacer(Modifier.height(12.dp))
        if (songs.isEmpty()) {
            Box(Modifier.fillMaxSize()) {
                Text(
                    emptyText,
                    color = Palette.textSecondary,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        } else {
            SongGrid(
                songs = songs.toList(),
                favoriteIds = favoriteIds,
                onClick = onSongClick,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
