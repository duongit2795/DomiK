package com.domik.karaoke.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerticalAlignTop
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.domik.karaoke.KaraokeViewModel
import com.domik.karaoke.data.Song
import com.domik.karaoke.ui.theme.Palette
import kotlinx.coroutines.delay

/**
 * Hộp thoại khi bấm vào một bài: Hát ngay / Thêm vào hàng chờ / Ưu tiên / Playlist / Yêu thích.
 * [playlistId] khác null khi mở từ trong một playlist (hiện thêm nút "Xóa khỏi playlist").
 */
@Suppress("DEPRECATION") // Icons.Filled.PlaylistAdd, QueueMusic, ArrowBack
@Composable
fun SongActionDialog(song: Song, vm: KaraokeViewModel, playlistId: Long? = null, onDismiss: () -> Unit) {
    var pickPlaylist by remember { mutableStateOf(false) }
    var createPlaylist by remember { mutableStateOf(false) }
    val first = remember(pickPlaylist) { FocusRequester() }
    val idle = vm.nowPlaying == null
    val fav = vm.isFavorite(song)

    if (createPlaylist) {
        TextInputDialog(
            title = "Tên playlist mới",
            initial = "",
            placeholder = "Ví dụ: Bolero tối thứ 7",
            confirmLabel = "Tạo",
            imeAction = ImeAction.Done,
            onConfirm = { name ->
                vm.createPlaylist(name, song)
                onDismiss()
            },
            onDismiss = { createPlaylist = false },
        )
        return
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .width(460.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Palette.surface)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!pickPlaylist) {
                AsyncImage(
                    model = song.thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(10.dp)),
                )
            }
            Text(song.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(song.channel, style = MaterialTheme.typography.bodySmall, color = Palette.textSecondary)
            Spacer(Modifier.height(4.dp))

            if (pickPlaylist) {
                // --- Chọn playlist để thêm bài ---
                Text("Thêm vào playlist", style = MaterialTheme.typography.labelLarge, color = Palette.textSecondary)
                Column(
                    Modifier
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    vm.playlists.forEachIndexed { i, pl ->
                        TvButton(
                            "${pl.name}  (${pl.songs.size})",
                            {
                                vm.messages.tryEmit(vm.addToPlaylist(pl.id, song))
                                onDismiss()
                            },
                            Modifier.fillMaxWidth(),
                            icon = Icons.Filled.QueueMusic,
                            focusRequester = if (i == 0) first else null,
                        )
                    }
                    TvButton(
                        "Tạo playlist mới",
                        { createPlaylist = true },
                        Modifier.fillMaxWidth(),
                        icon = Icons.Filled.Add,
                        primary = true,
                        focusRequester = if (vm.playlists.isEmpty()) first else null,
                    )
                }
                TvButton("Quay lại", { pickPlaylist = false }, Modifier.fillMaxWidth(), icon = Icons.Filled.ArrowBack)
            } else {
                if (idle) {
                    TvButton("Hát ngay", { vm.playNow(song); onDismiss() }, Modifier.fillMaxWidth(),
                        icon = Icons.Filled.PlayArrow, primary = true, focusRequester = first)
                } else {
                    TvButton("Thêm vào hàng chờ", { vm.addToQueue(song); onDismiss() }, Modifier.fillMaxWidth(),
                        icon = Icons.Filled.PlaylistAdd, primary = true, focusRequester = first)
                    TvButton("Ưu tiên (hát kế tiếp)", { vm.addPriority(song); onDismiss() }, Modifier.fillMaxWidth(),
                        icon = Icons.Filled.VerticalAlignTop)
                    TvButton("Hát ngay (bỏ bài đang hát)", { vm.playNow(song); onDismiss() }, Modifier.fillMaxWidth(),
                        icon = Icons.Filled.PlayArrow)
                }
                TvButton("Thêm vào playlist…", { pickPlaylist = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.QueueMusic)
                if (playlistId != null) {
                    TvButton(
                        "Xóa khỏi playlist này",
                        { vm.removeFromPlaylist(playlistId, song.id); onDismiss() },
                        Modifier.fillMaxWidth(),
                        icon = Icons.Filled.RemoveCircleOutline,
                    )
                }
                TvButton(
                    if (fav) "Bỏ yêu thích" else "Thêm vào yêu thích",
                    { vm.toggleFavorite(song); onDismiss() },
                    Modifier.fillMaxWidth(),
                    icon = if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                )
                TvButton("Đóng", onDismiss, Modifier.fillMaxWidth(), icon = Icons.Filled.Close)
            }
        }
        LaunchedEffect(pickPlaylist) {
            withFrameNanos { }
            first.safeRequestFocus()
        }
    }
}

/**
 * Hộp thoại nhập chữ (dùng bàn phím ảo của TV), đặt sát phía trên màn hình để không bị bàn phím che.
 * Nếu có [suggestions], hiện danh sách gợi ý bên dưới ô nhập; bấm vào gợi ý = xác nhận luôn.
 */
@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    placeholder: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    imeAction: ImeAction = ImeAction.Search,
    suggestions: (suspend (String) -> List<String>)? = null,
) {
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(initial.length))) }
    var items by remember { mutableStateOf(emptyList<String>()) }
    val field = remember { FocusRequester() }

    if (suggestions != null) {
        LaunchedEffect(value.text) {
            delay(250) // chờ người dùng gõ xong một nhịp rồi mới hỏi gợi ý
            items = runCatching { suggestions(value.text) }.getOrDefault(emptyList())
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val keyboard = LocalSoftwareKeyboardController.current
        Box(Modifier.fillMaxSize().padding(top = 32.dp), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .width(600.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Palette.surface)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(
                        value = value,
                        onValueChange = { value = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Palette.textPrimary, fontSize = 20.sp),
                        cursorBrush = SolidColor(Palette.primary),
                        keyboardOptions = KeyboardOptions(imeAction = imeAction),
                        keyboardActions = KeyboardActions(onAny = {
                            keyboard?.hide()
                            onConfirm(value.text)
                        }),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(field)
                            .background(Palette.background, RoundedCornerShape(10.dp))
                            .padding(14.dp),
                        decorationBox = { inner ->
                            Box {
                                if (value.text.isEmpty()) {
                                    Text(placeholder, color = Palette.textSecondary, fontSize = 20.sp)
                                }
                                inner()
                            }
                        },
                    )
                    Spacer(Modifier.width(12.dp))
                    TvButton(confirmLabel, { onConfirm(value.text) }, primary = true)
                }

                if (items.isNotEmpty()) {
                    Text(
                        if (value.text.isBlank()) "Tìm gần đây" else "Gợi ý",
                        style = MaterialTheme.typography.labelMedium,
                        color = Palette.textSecondary,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items.forEach { s ->
                            TvClickable(
                                onClick = {
                                    keyboard?.hide()
                                    onConfirm(s)
                                },
                                modifier = Modifier.fillMaxWidth().height(40.dp),
                                shape = RoundedCornerShape(8.dp),
                                focusedScale = 1f,
                                containerColor = Palette.surface,
                            ) {
                                Row(
                                    Modifier.fillMaxSize().padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        if (value.text.isBlank()) Icons.Filled.History else Icons.Filled.Search,
                                        contentDescription = null,
                                        tint = Palette.textSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(s, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
        LaunchedEffect(Unit) {
            withFrameNanos { }
            field.safeRequestFocus()
            keyboard?.show()
        }
    }
}

/** Hộp thoại xác nhận đơn giản (Xóa / Hủy). */
@Composable
fun ConfirmDialog(text: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val cancel = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .width(420.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Palette.surface)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(text, style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                TvButton("Hủy", onDismiss, focusRequester = cancel)
                TvButton(confirmLabel, onConfirm, primary = true)
            }
        }
        LaunchedEffect(Unit) {
            withFrameNanos { }
            cancel.safeRequestFocus()
        }
    }
}
