package com.domik.karaoke.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.domik.karaoke.KaraokeViewModel
import com.domik.karaoke.data.LibraryTab
import com.domik.karaoke.data.Song
import com.domik.karaoke.ui.components.SongGrid
import com.domik.karaoke.ui.components.TextInputDialog
import com.domik.karaoke.ui.components.TvButton
import com.domik.karaoke.ui.components.TvClickable
import com.domik.karaoke.ui.components.TvIconButton
import com.domik.karaoke.ui.theme.Palette

private enum class LibDialog { CREATE, RENAME, DELETE }

/**
 * Thư viện: Yêu thích, Đã hát và các playlist tự tạo (chọn ở hàng tab phía trên).
 * [onSongClick] nhận thêm id playlist (nếu đang xem playlist) để hiện nút "Xóa khỏi playlist".
 */
@Suppress("DEPRECATION") // Icons.Filled.PlaylistPlay
@Composable
fun LibraryScreen(vm: KaraokeViewModel, onSongClick: (Song, Long?) -> Unit) {
    var dialog by remember { mutableStateOf<LibDialog?>(null) }
    // Playlist đã bị xóa (ví dụ từ điện thoại) -> hiện Yêu thích
    val tab = vm.libraryTab.let {
        if (it is LibraryTab.PlaylistTab && vm.playlist(it.id) == null) LibraryTab.Favorites else it
    }
    val playlist = (tab as? LibraryTab.PlaylistTab)?.let { vm.playlist(it.id) }

    val songs: List<Song> = when (tab) {
        LibraryTab.Favorites -> vm.favorites.toList()
        LibraryTab.History -> vm.history.toList()
        is LibraryTab.PlaylistTab -> playlist?.songs.orEmpty()
    }
    val title = when (tab) {
        LibraryTab.Favorites -> "Yêu thích"
        LibraryTab.History -> "Đã hát gần đây"
        is LibraryTab.PlaylistTab -> playlist?.name.orEmpty()
    }
    val favoriteIds = vm.favorites.map { it.id }.toSet()

    Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 24.dp)) {
        Text("Thư viện", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))

        // Hàng tab: Yêu thích · Đã hát · các playlist · + Tạo playlist
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp, horizontal = 2.dp),
        ) {
            item { TabChip("Yêu thích", vm.favorites.size, tab == LibraryTab.Favorites) { vm.libraryTab = LibraryTab.Favorites } }
            item { TabChip("Đã hát", vm.history.size, tab == LibraryTab.History) { vm.libraryTab = LibraryTab.History } }
            items(vm.playlists, key = { it.id }) { pl ->
                TabChip(pl.name, pl.songs.size, tab == LibraryTab.PlaylistTab(pl.id)) {
                    vm.libraryTab = LibraryTab.PlaylistTab(pl.id)
                }
            }
            item { TvButton("Tạo playlist", { dialog = LibDialog.CREATE }, icon = Icons.Filled.Add) }
        }
        Spacer(Modifier.height(12.dp))

        // Tiêu đề + thao tác của mục đang chọn
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${songs.size} bài", style = MaterialTheme.typography.labelMedium, color = Palette.textSecondary)
            }
            if (songs.isNotEmpty()) {
                TvButton("Hát tất cả", { vm.queueSongs(songs) }, icon = Icons.Filled.PlaylistPlay, primary = true)
            }
            if (playlist != null) {
                Spacer(Modifier.width(8.dp))
                TvIconButton(Icons.Filled.Edit, "Đổi tên", { dialog = LibDialog.RENAME })
                Spacer(Modifier.width(8.dp))
                TvIconButton(Icons.Filled.Delete, "Xóa playlist", { dialog = LibDialog.DELETE })
            }
            if (tab == LibraryTab.History && songs.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                TvIconButton(Icons.Filled.DeleteSweep, "Xóa lịch sử", vm::clearHistory)
            }
        }
        Spacer(Modifier.height(8.dp))

        if (songs.isEmpty()) {
            Box(Modifier.fillMaxSize()) {
                Text(
                    when (tab) {
                        LibraryTab.Favorites -> "Chưa có bài yêu thích.\nBấm vào một bài và chọn \"Thêm vào yêu thích\"."
                        LibraryTab.History -> "Chưa hát bài nào."
                        is LibraryTab.PlaylistTab -> "Playlist đang trống.\nBấm vào một bài bất kỳ và chọn \"Thêm vào playlist…\"."
                    },
                    color = Palette.textSecondary,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        } else {
            SongGrid(
                songs = songs,
                favoriteIds = favoriteIds,
                onClick = { onSongClick(it, playlist?.id) },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    when (dialog) {
        LibDialog.CREATE -> TextInputDialog(
            title = "Tên playlist mới",
            initial = "",
            placeholder = "Ví dụ: Bolero tối thứ 7",
            confirmLabel = "Tạo",
            imeAction = ImeAction.Done,
            onConfirm = { name ->
                dialog = null
                vm.createPlaylist(name)?.let { vm.libraryTab = LibraryTab.PlaylistTab(it.id) }
            },
            onDismiss = { dialog = null },
        )
        LibDialog.RENAME -> if (playlist != null) TextInputDialog(
            title = "Đổi tên playlist",
            initial = playlist.name,
            placeholder = "Tên playlist",
            confirmLabel = "Lưu",
            imeAction = ImeAction.Done,
            onConfirm = { name ->
                dialog = null
                vm.renamePlaylist(playlist.id, name)
            },
            onDismiss = { dialog = null },
        )
        LibDialog.DELETE -> if (playlist != null) ConfirmDialog(
            text = "Xóa playlist \"${playlist.name}\"?",
            confirmLabel = "Xóa",
            onConfirm = {
                dialog = null
                vm.deletePlaylist(playlist.id)
            },
            onDismiss = { dialog = null },
        )
        null -> Unit
    }
}

@Composable
private fun TabChip(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    TvClickable(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        containerColor = if (selected) Palette.primary.copy(alpha = 0.85f) else Palette.surface,
        focusedContainerColor = if (selected) Palette.primary else Palette.surfaceFocused,
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            Spacer(Modifier.width(6.dp))
            Text(
                "$count",
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) Palette.textPrimary else Palette.textSecondary,
            )
        }
    }
}
