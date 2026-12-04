package com.domik.karaoke.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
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
import coil.compose.AsyncImage
import com.domik.karaoke.KaraokeViewModel
import com.domik.karaoke.data.Song
import com.domik.karaoke.ui.theme.Palette

/** Hộp thoại khi bấm vào một bài: Hát ngay / Thêm vào hàng chờ / Ưu tiên / Yêu thích. */
@Suppress("DEPRECATION") // Icons.Filled.PlaylistAdd
@Composable
fun SongActionDialog(song: Song, vm: KaraokeViewModel, onDismiss: () -> Unit) {
    val first = remember { FocusRequester() }
    val idle = vm.nowPlaying == null
    val fav = vm.isFavorite(song)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .width(460.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Palette.surface)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AsyncImage(
                model = song.thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp)),
            )
            Text(
                song.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(song.channel, style = MaterialTheme.typography.bodySmall, color = Palette.textSecondary)
            Spacer(Modifier.height(4.dp))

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
            TvButton(
                if (fav) "Bỏ yêu thích" else "Thêm vào yêu thích",
                { vm.toggleFavorite(song); onDismiss() },
                Modifier.fillMaxWidth(),
                icon = if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            )
            TvButton("Đóng", onDismiss, Modifier.fillMaxWidth(), icon = Icons.Filled.Close)
        }
        LaunchedEffect(Unit) {
            withFrameNanos { }
            first.safeRequestFocus()
        }
    }
}

/** Hộp thoại nhập chữ (dùng bàn phím ảo của TV). */
@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    placeholder: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    imeAction: ImeAction = ImeAction.Search,
) {
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(initial.length))) }
    val field = remember { FocusRequester() }

    Dialog(onDismissRequest = onDismiss) {
        val keyboard = LocalSoftwareKeyboardController.current
        Column(
            Modifier
                .width(600.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Palette.surface)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            BasicTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                textStyle = TextStyle(color = Palette.textPrimary, fontSize = 22.sp),
                cursorBrush = SolidColor(Palette.primary),
                keyboardOptions = KeyboardOptions(imeAction = imeAction),
                keyboardActions = KeyboardActions(onAny = {
                    keyboard?.hide()
                    onConfirm(value.text)
                }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(field)
                    .background(Palette.background, RoundedCornerShape(12.dp))
                    .padding(16.dp),
                decorationBox = { inner ->
                    Box {
                        if (value.text.isEmpty()) {
                            Text(placeholder, color = Palette.textSecondary, fontSize = 22.sp)
                        }
                        inner()
                    }
                },
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            ) {
                TvButton("Hủy", onDismiss)
                TvButton(confirmLabel, { onConfirm(value.text) }, primary = true)
            }
        }
        LaunchedEffect(Unit) {
            withFrameNanos { }
            field.safeRequestFocus()
            keyboard?.show()
        }
    }
}
