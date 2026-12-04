package com.domik.karaoke.ui.player

import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.domik.karaoke.KaraokeViewModel
import com.domik.karaoke.PlayerCommand
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView

/**
 * Trình phát YouTube (IFrame Player chính thức). Chỉ có MỘT trình phát trong app:
 * nó được thu nhỏ/phóng to bằng modifier chứ không tạo lại, nên nhạc không bị ngắt.
 */
@Composable
fun YouTubePlayerHost(vm: KaraokeViewModel, modifier: Modifier = Modifier) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var player by remember { mutableStateOf<YouTubePlayer?>(null) }
    val current = vm.nowPlaying

    AndroidView(
        modifier = modifier.focusProperties { canFocus = false },
        factory = { ctx ->
            YouTubePlayerView(ctx).apply {
                enableAutomaticInitialization = false
                // Không cho WebView chiếm focus của remote
                descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                isFocusable = false
                // Bản 13: origin mặc định là "https://<tên gói app>", đúng như YouTube yêu cầu
                // với app nhúng (origin cũ "https://www.youtube.com" bị YouTube từ chối -> lỗi 152/153).
                val options = IFramePlayerOptions.Builder(ctx)
                    .controls(0) // ẩn thanh điều khiển của YouTube, app tự vẽ
                    .rel(0)
                    .ivLoadPolicy(3)
                    .build()
                initialize(object : AbstractYouTubePlayerListener() {
                    override fun onReady(youTubePlayer: YouTubePlayer) {
                        player = youTubePlayer
                    }

                    override fun onStateChange(
                        youTubePlayer: YouTubePlayer,
                        state: PlayerConstants.PlayerState,
                    ) {
                        when (state) {
                            PlayerConstants.PlayerState.PLAYING -> vm.onPlayingChanged(true)
                            PlayerConstants.PlayerState.PAUSED,
                            PlayerConstants.PlayerState.VIDEO_CUED -> vm.onPlayingChanged(false)
                            PlayerConstants.PlayerState.ENDED -> vm.onEnded()
                            else -> Unit
                        }
                    }

                    override fun onError(youTubePlayer: YouTubePlayer, error: PlayerConstants.PlayerError) {
                        val reason = when (error) {
                            PlayerConstants.PlayerError.VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER -> "video chặn nhúng"
                            PlayerConstants.PlayerError.VIDEO_NOT_FOUND -> "video không tồn tại"
                            PlayerConstants.PlayerError.HTML_5_PLAYER -> "lỗi trình phát"
                            PlayerConstants.PlayerError.REQUEST_MISSING_HTTP_REFERER -> "YouTube từ chối nguồn nhúng"
                            else -> "lỗi $error"
                        }
                        vm.onPlayerError(reason)
                    }

                    override fun onCurrentSecond(youTubePlayer: YouTubePlayer, second: Float) {
                        vm.onProgress(second)
                    }

                    override fun onVideoDuration(youTubePlayer: YouTubePlayer, duration: Float) {
                        vm.onDuration(duration)
                    }
                }, options)
            }
        },
        onRelease = { it.release() },
    )

    // Đổi bài: mỗi mục hàng chờ có uid riêng nên hát lại cùng một bài vẫn được nạp lại.
    LaunchedEffect(player, current?.uid) {
        val p = player ?: return@LaunchedEffect
        if (current != null) p.loadVideo(current.song.id, 0f) else p.pause()
    }

    // Nhận lệnh play/pause/tua từ ViewModel
    LaunchedEffect(player) {
        val p = player ?: return@LaunchedEffect
        vm.commands.collect { cmd ->
            when (cmd) {
                PlayerCommand.Play -> p.play()
                PlayerCommand.Pause -> p.pause()
                is PlayerCommand.Seek -> p.seekTo(cmd.seconds)
            }
        }
    }

    // Bấm nút Home / tắt app thì tạm dừng nhạc
    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) player?.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}
