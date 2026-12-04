package com.domik.karaoke.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.domik.karaoke.KaraokeViewModel
import com.domik.karaoke.data.Screen
import com.domik.karaoke.data.Song
import com.domik.karaoke.ui.components.SongGrid
import com.domik.karaoke.ui.components.TextInputDialog
import com.domik.karaoke.ui.components.TvButton
import com.domik.karaoke.ui.components.TvClickable
import com.domik.karaoke.ui.components.TvIconButton
import com.domik.karaoke.ui.theme.Palette

/** Gợi ý nhanh theo thể loại. */
private val CATEGORIES = listOf(
    "Nhạc trẻ" to "karaoke nhạc trẻ",
    "Bolero" to "karaoke bolero",
    "Trữ tình" to "karaoke trữ tình",
    "Song ca" to "karaoke song ca",
    "Tone nữ" to "karaoke tone nữ",
    "Tone nam" to "karaoke tone nam",
    "Remix" to "karaoke remix",
    "Nhạc Hoa lời Việt" to "karaoke nhạc hoa lời việt",
    "Nhạc xuân" to "karaoke nhạc xuân",
    "Thiếu nhi" to "karaoke thiếu nhi",
    "Nhạc đỏ" to "karaoke nhạc cách mạng",
    "Beat chuẩn" to "karaoke beat chuẩn",
)

@Composable
fun SearchScreen(vm: KaraokeViewModel, onSongClick: (Song) -> Unit) {
    val context = LocalContext.current
    var showInput by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    val favoriteIds = vm.favorites.map { it.id }.toSet()

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!text.isNullOrBlank()) vm.search(text)
    }

    fun startVoice() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Nói tên bài hát hoặc ca sĩ…")
        }
        try {
            voiceLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "Thiết bị không hỗ trợ tìm bằng giọng nói", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(vm.searchVersion) {
        if (vm.results.isNotEmpty()) gridState.scrollToItem(0)
    }

    Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 24.dp)) {
        // Ô tìm kiếm + nút micro
        Row(verticalAlignment = Alignment.CenterVertically) {
            TvClickable(
                onClick = { showInput = true },
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(10.dp),
                focusedScale = 1.02f,
            ) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        vm.query.ifBlank { "Tìm tên bài hát, ca sĩ…" },
                        color = if (vm.query.isBlank()) Palette.textSecondary else Palette.textPrimary,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            TvIconButton(Icons.Filled.Mic, "Tìm bằng giọng nói", ::startVoice, size = 52.dp)
        }

        Spacer(Modifier.height(12.dp))

        // Thể loại
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp),
        ) {
            items(CATEGORIES) { (label, q) ->
                TvButton(label, { vm.search(q) })
            }
        }

        Spacer(Modifier.height(4.dp))

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                vm.loading -> CircularProgressIndicator(
                    Modifier.align(Alignment.Center).size(48.dp),
                    color = Palette.primary,
                )

                vm.error != null && vm.results.isEmpty() -> Column(
                    Modifier.align(Alignment.Center).padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        vm.error.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                    )
                    if (vm.apiKey.isBlank()) {
                        Spacer(Modifier.height(16.dp))
                        TvButton("Mở Cài đặt", { vm.screen = Screen.SETTINGS }, icon = Icons.Filled.Settings)
                    }
                }

                vm.results.isEmpty() -> Text(
                    "Bấm vào ô tìm kiếm hoặc chọn thể loại để bắt đầu",
                    color = Palette.textSecondary,
                    modifier = Modifier.align(Alignment.Center),
                )

                else -> SongGrid(
                    songs = vm.results,
                    favoriteIds = favoriteIds,
                    onClick = onSongClick,
                    state = gridState,
                    onNearEnd = vm::loadMore,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (vm.loadingMore) {
                CircularProgressIndicator(
                    Modifier.align(Alignment.BottomCenter).padding(12.dp).size(28.dp),
                    color = Palette.primary,
                )
            }
        }
    }

    if (showInput) {
        TextInputDialog(
            title = "Tìm bài hát",
            initial = vm.query,
            placeholder = "Tên bài hát, ca sĩ…",
            confirmLabel = "Tìm",
            onConfirm = {
                showInput = false
                vm.search(it)
            },
            onDismiss = { showInput = false },
            suggestions = vm::suggestions,
        )
    }
}
