package com.domik.karaoke.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.domik.karaoke.data.Song
import com.domik.karaoke.ui.theme.Palette

/** Một bài hát dạng hàng ngang: ảnh nhỏ bên trái, tên bài và kênh bên phải. */
@Composable
fun SongCard(
    song: Song,
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvClickable(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(width = 112.dp, height = 63.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black),
            ) {
                AsyncImage(
                    model = song.thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (song.durationSec > 0) {
                    Text(
                        formatTime(song.durationSec),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    song.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    song.channel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isFavorite) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    Icons.Filled.Favorite,
                    contentDescription = "Yêu thích",
                    tint = Palette.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/** Danh sách bài: 1 cột khi hẹp (đang có video bên phải), 2 cột khi rộng. */
@Composable
fun SongGrid(
    songs: List<Song>,
    favoriteIds: Set<String>,
    onClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    onNearEnd: (() -> Unit)? = null,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(330.dp),
        state = state,
        modifier = modifier,
        contentPadding = PaddingValues(6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(songs, key = { _, s -> s.id }) { index, song ->
            SongCard(
                song = song,
                isFavorite = song.id in favoriteIds,
                onClick = { onClick(song) },
                modifier = Modifier.onFocusChanged {
                    if (it.isFocused && onNearEnd != null && index >= songs.size - 8) onNearEnd()
                },
            )
        }
    }
}
