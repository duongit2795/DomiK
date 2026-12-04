package com.domik.karaoke.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.domik.karaoke.KaraokeViewModel
import com.domik.karaoke.ui.components.QrCode
import com.domik.karaoke.ui.components.TvButton
import com.domik.karaoke.ui.components.TvIconButton
import com.domik.karaoke.ui.components.formatTime
import com.domik.karaoke.ui.components.safeRequestFocus
import com.domik.karaoke.ui.theme.Palette
import kotlinx.coroutines.delay

/**
 * Lớp điều khiển phủ lên video khi hát toàn màn hình.
 * - Bấm phím bất kỳ: hiện thanh điều khiển (tự ẩn sau vài giây)
 * - Nút Back: quay ra chọn bài (nhạc vẫn phát ở góc màn hình)
 * - Phím media trên remote (Play/Pause, Next, tua) dùng được mọi lúc
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun FullscreenOverlay(vm: KaraokeViewModel) {
    if (vm.nowPlaying == null) return
    val catcher = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactions by remember { mutableIntStateOf(0) }
    // Phím đã dùng để "đánh thức" thanh điều khiển: nuốt luôn KeyUp để không bấm nhầm nút
    var swallowKeyUp by remember { mutableStateOf<Key?>(null) }

    BackHandler { vm.fullscreen = false }

    LaunchedEffect(controlsVisible, interactions, vm.isPlaying) {
        if (controlsVisible && vm.isPlaying) {
            delay(5_000)
            controlsVisible = false
        }
    }
    LaunchedEffect(controlsVisible) {
        withFrameNanos { }
        if (controlsVisible) playFocus.safeRequestFocus() else catcher.safeRequestFocus()
    }

    Box(
        Modifier
            .fillMaxSize()
            // Giữ focus bên trong lớp phủ, không lọt xuống giao diện chọn bài phía dưới
            .focusProperties { exit = { FocusRequester.Cancel } }
            .focusGroup()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyUp) {
                    if (swallowKeyUp == ev.key) {
                        swallowKeyUp = null
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                interactions++
                when (ev.key) {
                    Key.MediaPlayPause -> { vm.togglePlay(); true }
                    Key.MediaPlay -> { vm.play(); true }
                    Key.MediaPause -> { vm.pause(); true }
                    Key.MediaNext, Key.ChannelUp -> { vm.next(); true }
                    Key.MediaFastForward -> { vm.seekBy(10f); true }
                    Key.MediaRewind -> { vm.seekBy(-10f); true }
                    Key.Back, Key.Escape -> false
                    else -> if (!controlsVisible) {
                        controlsVisible = true
                        swallowKeyUp = ev.key
                        true
                    } else {
                        false
                    }
                }
            },
    ) {
        // Phần tử vô hình giữ focus khi thanh điều khiển đang ẩn
        Box(
            Modifier
                .fillMaxSize()
                .focusProperties { canFocus = !controlsVisible }
                .focusRequester(catcher)
                .focusable(),
        )

        // Bài tiếp theo (luôn hiện ở góc trên phải)
        vm.queue.firstOrNull()?.let { next ->
            Row(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(24.dp)
                    .widthIn(max = 420.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Tiếp theo: ", color = Palette.accent, style = MaterialTheme.typography.labelLarge)
                Text(
                    next.song.title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                next.addedBy?.let {
                    Text(
                        "  · $it",
                        style = MaterialTheme.typography.labelLarge,
                        color = Palette.primary,
                        maxLines = 1,
                    )
                }
                if (vm.queue.size > 1) {
                    Text(
                        "  (+${vm.queue.size - 1})",
                        style = MaterialTheme.typography.labelLarge,
                        color = Palette.textSecondary,
                    )
                }
            }
        }

        // Mã QR nhỏ để người khác quét chọn bài (hiện cùng thanh điều khiển)
        val phoneUrl = vm.phoneUrl
        if (controlsVisible && phoneUrl != null) {
            Column(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(24.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                QrCode(phoneUrl, Modifier.size(110.dp))
                Spacer(Modifier.height(6.dp))
                Text("Quét để chọn bài", style = MaterialTheme.typography.labelMedium)
            }
        }

        // Biểu tượng tạm dừng
        if (!vm.isPlaying && !controlsVisible) {
            Icon(
                Icons.Filled.Pause,
                contentDescription = "Đang tạm dừng",
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(96.dp)
                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(48.dp))
                    .padding(16.dp),
            )
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            ControlsPanel(vm, playFocus)
        }
    }
}

@Composable
private fun ControlsPanel(vm: KaraokeViewModel, playFocus: FocusRequester) {
    val song = vm.nowPlaying?.song ?: return
    val fav = vm.isFavorite(song)
    val progress = if (vm.duration > 0f) (vm.currentSecond / vm.duration).coerceIn(0f, 1f) else 0f

    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))))
            .padding(start = 48.dp, end = 48.dp, top = 64.dp, bottom = 32.dp),
    ) {
        Text(
            song.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(song.channel, style = MaterialTheme.typography.bodyMedium, color = Palette.textSecondary)
        Spacer(Modifier.height(16.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(3.dp)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(progress)
                    .height(6.dp)
                    .background(Palette.primary, RoundedCornerShape(3.dp)),
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(formatTime(vm.currentSecond.toInt()), style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.weight(1f))
            Text(formatTime(vm.duration.toInt()), style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.height(16.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvButton("Hát lại", vm::restart, icon = Icons.Filled.Replay)
            TvIconButton(Icons.Filled.Replay10, "Lùi 10 giây", { vm.seekBy(-10f) })
            TvIconButton(
                if (vm.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                if (vm.isPlaying) "Tạm dừng" else "Phát",
                vm::togglePlay,
                size = 60.dp,
                focusRequester = playFocus,
            )
            TvIconButton(Icons.Filled.Forward10, "Tới 10 giây", { vm.seekBy(10f) })
            TvButton("Bài tiếp", vm::next, icon = Icons.Filled.SkipNext, primary = true)
            TvButton("Chọn bài", { vm.fullscreen = false }, icon = Icons.Filled.LibraryMusic)
            TvIconButton(
                if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                "Yêu thích",
                { vm.toggleFavorite(song) },
            )
        }
    }
}
