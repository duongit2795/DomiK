package com.domik.karaoke.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Mic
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.domik.karaoke.data.ScoreResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.domik.karaoke.KaraokeViewModel
import com.domik.karaoke.ui.components.ConnectCard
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
    vm.scoreResult?.let {
        ScoreOverlay(vm, it)
        return
    }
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
                    Key.MediaNext, Key.ChannelUp -> { vm.skip(); true }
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
                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Tiếp theo  ", color = Palette.textSecondary, style = MaterialTheme.typography.labelLarge)
                Text(
                    next.song.title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                next.addedBy?.let {
                    Text(
                        "  ·  $it",
                        style = MaterialTheme.typography.labelLarge,
                        color = Palette.accent,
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

        // Mã QR + WiFi để người khác quét chọn bài (hiện cùng thanh điều khiển)
        if (controlsVisible) {
            ConnectCard(
                vm,
                Modifier
                    .align(Alignment.TopStart)
                    .padding(24.dp)
                    .width(180.dp),
                qrSize = 110.dp,
                background = Color.Black.copy(alpha = 0.7f),
            )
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

        // Mức âm micro (khi bật chấm điểm), để biết micro đang nghe
        if (vm.scoringEnabled && !controlsVisible) {
            MicMeter(vm.micLevel, Modifier.align(Alignment.BottomStart).padding(24.dp))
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
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.35f to Color.Black.copy(alpha = 0.75f),
                    1f to Color.Black.copy(alpha = 0.92f),
                ),
            )
            .padding(start = 48.dp, end = 48.dp, top = 64.dp, bottom = 32.dp),
    ) {
        Text(
            song.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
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
            TvButton("Bài tiếp", vm::skip, icon = Icons.Filled.SkipNext, primary = true)
            TvButton("Chọn bài", { vm.fullscreen = false }, icon = Icons.Filled.LibraryMusic)
            TvIconButton(
                if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                "Yêu thích",
                { vm.toggleFavorite(song) },
            )
        }
    }
}

/** Thanh mức âm micro nhỏ ở góc dưới trái. */
@Composable
private fun MicMeter(level: Float, modifier: Modifier = Modifier) {
    Row(
        modifier
            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Mic, contentDescription = "Micro", modifier = Modifier.size(16.dp), tint = Palette.textSecondary)
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .width(90.dp)
                .height(5.dp)
                .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(3.dp)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(level.coerceIn(0f, 1f))
                    .height(5.dp)
                    .background(Palette.accent, RoundedCornerShape(3.dp)),
            )
        }
    }
}

/** Bảng điểm hiện khi hết bài (tự chuyển bài sau vài giây). */
@Composable
private fun ScoreOverlay(vm: KaraokeViewModel, result: ScoreResult) {
    val nextFocus = remember { FocusRequester() }
    val shown = remember(result) { Animatable(0f) }

    BackHandler { vm.dismissScore() }
    LaunchedEffect(result) {
        withFrameNanos { }
        nextFocus.safeRequestFocus()
        result.score?.let { shown.animateTo(it.toFloat(), tween(1_800, easing = FastOutSlowInEasing)) }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.82f))
            .focusGroup()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.key in setOf(Key.MediaNext, Key.ChannelUp)) {
                    vm.dismissScore(); true
                } else {
                    false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 640.dp)) {
            Text(
                result.singer?.let { "$it vừa hát" } ?: "Bạn vừa hát",
                style = MaterialTheme.typography.titleMedium,
                color = Palette.textSecondary,
            )
            Text(
                result.songTitle,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            if (result.score != null) {
                Text(
                    "${shown.value.toInt()}",
                    fontSize = 140.sp,
                    lineHeight = 140.sp,
                    fontWeight = FontWeight.Bold,
                    color = Palette.textPrimary,
                )
                Text("điểm", style = MaterialTheme.typography.titleMedium, color = Palette.textSecondary)
                Spacer(Modifier.height(16.dp))
                Text(result.comment, style = MaterialTheme.typography.headlineSmall, color = Palette.accent)
                Text(
                    "Thời gian có giọng hát: ${result.singingPercent}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = Palette.textSecondary,
                    modifier = Modifier.padding(top = 6.dp),
                )
            } else {
                Text(
                    "Chưa nghe thấy giọng hát",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
                Text(
                    "Kiểm tra micro trong Cài đặt → Chấm điểm.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.textSecondary,
                )
            }
            Spacer(Modifier.height(32.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvButton(
                    if (vm.queue.isEmpty()) "Xong" else "Hát bài tiếp",
                    vm::dismissScore,
                    icon = Icons.Filled.SkipNext,
                    primary = true,
                    focusRequester = nextFocus,
                )
                TvButton("Chọn bài", {
                    vm.dismissScore()
                    vm.fullscreen = false
                }, icon = Icons.Filled.LibraryMusic)
            }
        }
    }
}
