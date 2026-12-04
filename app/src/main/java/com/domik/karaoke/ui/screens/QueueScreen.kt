package com.domik.karaoke.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Hẹp khi cột video bên phải đang hiện -> ẩn ảnh, nút chỉ còn biểu tượng
        val compact = maxWidth < 520.dp

        Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Hàng chờ",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(8.dp))
                Text("${vm.queue.size} bài", color = Palette.textSecondary, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.weight(1f))
                if (compact) {
                    TvIconButton(Icons.Filled.Shuffle, "Trộn bài", vm::shuffleQueue, focusRequester = headerFocus)
                    Spacer(Modifier.width(8.dp))
                    TvIconButton(Icons.Filled.ClearAll, "Xóa hết", vm::clearQueue)
                } else {
                    TvButton("Trộn bài", vm::shuffleQueue, icon = Icons.Filled.Shuffle, focusRequester = headerFocus)
                    Spacer(Modifier.width(8.dp))
                    TvButton("Xóa hết", vm::clearQueue, icon = Icons.Filled.ClearAll)
                }
            }
            Spacer(Modifier.height(16.dp))

            if (vm.queue.isEmpty()) {
                Box(Modifier.fillMaxSize()) {
                    Text(
                        "Chưa có bài nào trong hàng chờ.\nVào \"Tìm bài\" hoặc quét mã QR để chọn bài.",
                        color = Palette.textSecondary,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 24.dp, top = 2.dp, start = 2.dp, end = 2.dp),
                ) {
                    itemsIndexed(vm.queue, key = { _, q -> q.uid }) { index, item ->
                        QueueRow(
                            index = index,
                            item = item,
                            vm = vm,
                            compact = compact,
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
}

@Composable
private fun QueueRow(
    index: Int,
    item: QueueItem,
    vm: KaraokeViewModel,
    compact: Boolean,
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
            .clip(RoundedCornerShape(10.dp))
            .background(Palette.surface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "${index + 1}",
            style = MaterialTheme.typography.titleMedium,
            color = Palette.textSecondary,
            modifier = Modifier.width(28.dp),
        )
        if (!compact) {
            AsyncImage(
                model = item.song.thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 96.dp, height = 54.dp)
                    .clip(RoundedCornerShape(6.dp)),
            )
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                item.song.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row {
                item.addedBy?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = Palette.accent, maxLines = 1)
                    Text("  ·  ", style = MaterialTheme.typography.labelSmall, color = Palette.textSecondary)
                }
                Text(
                    listOfNotNull(
                        item.song.channel,
                        formatTime(item.song.durationSec).takeIf { item.song.durationSec > 0 },
                    ).joinToString("  ·  "),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        val btn = if (compact) 36.dp else 40.dp
        TvIconButton(Icons.Filled.PlayArrow, "Hát ngay", { vm.playQueueItem(item) }, size = btn)
        Spacer(Modifier.width(6.dp))
        if (index > 0) {
            TvIconButton(Icons.Filled.VerticalAlignTop, "Ưu tiên", { vm.moveToTop(item) }, size = btn)
            Spacer(Modifier.width(6.dp))
        }
        TvIconButton(Icons.Filled.Delete, "Xóa", onRemoved, size = btn, focusRequester = deleteFocus)
    }
}
