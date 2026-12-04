package com.domik.karaoke.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.VerticalAlignTop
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.domik.karaoke.KaraokeViewModel
import com.domik.karaoke.data.QueueItem
import com.domik.karaoke.data.Song
import com.domik.karaoke.ui.components.TvButton
import com.domik.karaoke.ui.components.TvIconButton
import com.domik.karaoke.ui.components.formatTime
import com.domik.karaoke.ui.components.safeRequestFocus
import com.domik.karaoke.ui.theme.Palette

@Composable
fun QueueScreen(vm: KaraokeViewModel) {
    // Sau khi xóa một bài, chuyển focus sang bài ở cùng vị trí để remote không bị "lạc"
    var pendingFocusIndex by remember { mutableStateOf<Int?>(null) }
    val headerFocus = remember { FocusRequester() }

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Hàng chờ (${vm.queue.size} bài)",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.weight(1f))
            TvButton("Trộn bài", vm::shuffleQueue, icon = Icons.Filled.Shuffle, focusRequester = headerFocus)
            Spacer(Modifier.width(12.dp))
            TvButton("Xóa hết", vm::clearQueue, icon = Icons.Filled.ClearAll)
        }
        Spacer(Modifier.height(16.dp))

        vm.nowPlaying?.let { playing ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Palette.primary.copy(alpha = 0.18f))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Thumb(playing.song)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("ĐANG HÁT", color = Palette.primary, style = MaterialTheme.typography.labelMedium)
                    Text(
                        playing.song.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TvButton("Toàn màn hình", { vm.fullscreen = true }, icon = Icons.Filled.Fullscreen, primary = true)
            }
            Spacer(Modifier.height(12.dp))
        }

        if (vm.queue.isEmpty()) {
            Box(Modifier.fillMaxSize()) {
                Text(
                    "Chưa có bài nào trong hàng chờ.\nVào \"Tìm bài\" để chọn bài nhé!",
                    color = Palette.textSecondary,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp),
            ) {
                itemsIndexed(vm.queue, key = { _, q -> q.uid }) { index, item ->
                    QueueRow(
                        index = index,
                        item = item,
                        vm = vm,
                        requestFocus = pendingFocusIndex == index,
                        onFocusHandled = { pendingFocusIndex = null },
                        onRemoved = {
                            vm.removeFromQueue(item)
                            if (vm.queue.isEmpty()) {
                                headerFocus.safeRequestFocus()
                            } else {
                                pendingFocusIndex = index.coerceAtMost(vm.queue.lastIndex)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueRow(
    index: Int,
    item: QueueItem,
    vm: KaraokeViewModel,
    requestFocus: Boolean,
    onFocusHandled: () -> Unit,
    onRemoved: () -> Unit,
) {
    val deleteFocus = remember(item.uid) { FocusRequester() }
    LaunchedEffect(requestFocus) {
        if (requestFocus) {
            withFrameNanos { }
            deleteFocus.safeRequestFocus()
            onFocusHandled()
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Palette.surface)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "${index + 1}",
            style = MaterialTheme.typography.titleLarge,
            color = Palette.accent,
            modifier = Modifier.width(40.dp),
        )
        Thumb(item.song)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.song.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOf(
                    item.addedBy?.let { "👤 $it" },
                    item.song.channel,
                    formatTime(item.song.durationSec).takeIf { item.song.durationSec > 0 },
                ).filterNotNull().joinToString(" • "),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.textSecondary,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(12.dp))
        TvIconButton(Icons.Filled.PlayArrow, "Hát ngay", { vm.playQueueItem(item) })
        Spacer(Modifier.width(10.dp))
        if (index > 0) {
            TvIconButton(Icons.Filled.VerticalAlignTop, "Ưu tiên", { vm.moveToTop(item) })
            Spacer(Modifier.width(10.dp))
        }
        TvIconButton(Icons.Filled.Delete, "Xóa", onRemoved, focusRequester = deleteFocus)
    }
}

@Composable
private fun Thumb(song: Song) {
    AsyncImage(
        model = song.thumbnail,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(width = 112.dp, height = 63.dp)
            .clip(RoundedCornerShape(8.dp)),
    )
}
