package com.domik.karaoke

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.domik.karaoke.data.QueueItem
import com.domik.karaoke.data.Screen
import com.domik.karaoke.data.SearchPage
import com.domik.karaoke.data.Song
import com.domik.karaoke.data.Storage
import com.domik.karaoke.data.YouTubeApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

/** Lệnh gửi xuống trình phát YouTube. */
sealed interface PlayerCommand {
    data object Play : PlayerCommand
    data object Pause : PlayerCommand
    data class Seek(val seconds: Float) : PlayerCommand
}

class KaraokeViewModel(app: Application) : AndroidViewModel(app) {

    private val storage = Storage(app)
    private val api = YouTubeApi()
    private val uidGen = AtomicLong(System.currentTimeMillis())

    // ---------- Điều hướng ----------
    var screen by mutableStateOf(Screen.SEARCH)
    var fullscreen by mutableStateOf(false)

    // ---------- Tìm kiếm ----------
    var query by mutableStateOf("")
        private set
    var results by mutableStateOf<List<Song>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** Tăng mỗi khi có kết quả tìm mới, để UI cuộn lên đầu. */
    var searchVersion by mutableIntStateOf(0)
        private set
    private var effectiveQuery = ""
    private var nextPageToken: String? = null
    private var searchJob: Job? = null

    // ---------- Phát nhạc ----------
    val queue = mutableStateListOf<QueueItem>()
    var nowPlaying by mutableStateOf<QueueItem?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var currentSecond by mutableFloatStateOf(0f)
        private set
    var duration by mutableFloatStateOf(0f)
        private set

    // ---------- Thư viện / cài đặt ----------
    val favorites = mutableStateListOf<Song>()
    val history = mutableStateListOf<Song>()
    var apiKey by mutableStateOf(storage.apiKey)
        private set
    var appendKaraoke by mutableStateOf(storage.appendKaraoke)
        private set

    /** Lệnh cho trình phát và thông báo dạng Toast. */
    val commands = MutableSharedFlow<PlayerCommand>(extraBufferCapacity = 16)
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 8)

    init {
        favorites.addAll(storage.favorites)
        history.addAll(storage.history)
        queue.addAll(storage.queue)
        if (apiKey.isNotBlank()) search(DEFAULT_QUERY, silentQuery = true)
    }

    // =====================================================================
    // Tìm kiếm
    // =====================================================================

    fun search(raw: String, silentQuery: Boolean = false) {
        val q = raw.trim()
        if (q.isEmpty()) return
        if (!silentQuery) query = q
        val effective = if (appendKaraoke && !q.contains("karaoke", ignoreCase = true)) "$q karaoke" else q
        searchJob?.cancel()
        effectiveQuery = effective
        error = null

        if (apiKey.isBlank()) {
            results = emptyList()
            error = "Chưa có YouTube API key. Vào mục Cài đặt để nhập key."
            return
        }

        storage.cachedSearch(effective)?.let { cached ->
            applyNewResults(SearchPage(cached.songs, cached.nextPageToken))
            return
        }

        searchJob = viewModelScope.launch {
            loading = true
            results = emptyList()
            try {
                val page = api.search(apiKey, effective, null)
                storage.putCachedSearch(effective, page)
                applyNewResults(page)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Không kết nối được. Kiểm tra mạng của TV."
            } finally {
                loading = false
            }
        }
    }

    private fun applyNewResults(page: SearchPage) {
        results = page.songs.distinctBy { it.id }
        nextPageToken = page.nextPageToken
        searchVersion++
        if (results.isEmpty()) error = "Không tìm thấy bài nào. Thử từ khóa khác."
    }

    /** Tải trang tiếp theo khi người dùng cuộn gần cuối danh sách. */
    fun loadMore() {
        val token = nextPageToken ?: return
        if (loading || loadingMore || apiKey.isBlank()) return
        val q = effectiveQuery
        viewModelScope.launch {
            loadingMore = true
            try {
                val page = api.search(apiKey, q, token)
                if (q != effectiveQuery) return@launch
                val existing = results.map { it.id }.toHashSet()
                results = results + page.songs.filter { it.id !in existing }
                nextPageToken = page.nextPageToken
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                nextPageToken = null
                messages.tryEmit(e.message ?: "Không tải thêm được")
            } finally {
                loadingMore = false
            }
        }
    }

    // =====================================================================
    // Hàng chờ & phát nhạc
    // =====================================================================

    private fun newItem(song: Song) = QueueItem(uidGen.incrementAndGet(), song)

    /** Hát ngay bài này (bài đang hát sẽ bị thay thế). */
    fun playNow(song: Song) = startItem(newItem(song))

    fun addToQueue(song: Song) {
        if (nowPlaying == null) {
            playNow(song)
            return
        }
        queue.add(newItem(song))
        saveQueue()
        messages.tryEmit("Đã thêm \"${song.title.short()}\" (vị trí ${queue.size})")
    }

    /** Chèn lên đầu hàng chờ: hát ngay sau bài hiện tại. */
    fun addPriority(song: Song) {
        if (nowPlaying == null) {
            playNow(song)
            return
        }
        queue.add(0, newItem(song))
        saveQueue()
        messages.tryEmit("Sẽ hát kế tiếp: \"${song.title.short()}\"")
    }

    fun playQueueItem(item: QueueItem) {
        queue.remove(item)
        saveQueue()
        startItem(item)
    }

    fun moveToTop(item: QueueItem) {
        if (queue.remove(item)) {
            queue.add(0, item)
            saveQueue()
        }
    }

    fun removeFromQueue(item: QueueItem) {
        queue.remove(item)
        saveQueue()
    }

    fun clearQueue() {
        queue.clear()
        saveQueue()
    }

    fun shuffleQueue() {
        val shuffled = queue.shuffled()
        queue.clear()
        queue.addAll(shuffled)
        saveQueue()
    }

    /** Chuyển sang bài tiếp theo trong hàng chờ. */
    fun next() {
        if (queue.isEmpty()) {
            stopPlayback()
            messages.tryEmit("Hết bài trong hàng chờ. Chọn thêm bài nhé!")
            return
        }
        val item = queue.removeAt(0)
        saveQueue()
        startItem(item)
    }

    fun stopPlayback() {
        nowPlaying = null
        isPlaying = false
        fullscreen = false
        currentSecond = 0f
        duration = 0f
        saveQueue()
    }

    private fun startItem(item: QueueItem) {
        nowPlaying = item
        currentSecond = 0f
        duration = item.song.durationSec.toFloat()
        fullscreen = true
        addHistory(item.song)
        saveQueue()
    }

    fun togglePlay() {
        commands.tryEmit(if (isPlaying) PlayerCommand.Pause else PlayerCommand.Play)
    }

    fun play() {
        commands.tryEmit(PlayerCommand.Play)
    }

    fun pause() {
        commands.tryEmit(PlayerCommand.Pause)
    }

    fun restart() {
        commands.tryEmit(PlayerCommand.Seek(0f))
        commands.tryEmit(PlayerCommand.Play)
    }

    fun seekBy(delta: Float) {
        val max = if (duration > 1f) duration - 1f else Float.MAX_VALUE
        commands.tryEmit(PlayerCommand.Seek((currentSecond + delta).coerceIn(0f, max)))
    }

    // ---- Sự kiện từ trình phát ----
    fun onPlayingChanged(playing: Boolean) {
        isPlaying = playing
    }

    fun onEnded() {
        isPlaying = false
        next()
    }

    fun onPlayerError(reason: String) {
        val title = nowPlaying?.song?.title?.short() ?: ""
        messages.tryEmit("Không phát được \"$title\" ($reason). Chuyển bài tiếp theo.")
        next()
    }

    fun onProgress(second: Float) {
        currentSecond = second
    }

    fun onDuration(seconds: Float) {
        if (seconds > 0f) duration = seconds
    }

    /** Lưu hàng chờ. Bài đang hát được đặt ở đầu để mở lại app vẫn còn. */
    private fun saveQueue() {
        storage.queue = listOfNotNull(nowPlaying) + queue
    }

    // =====================================================================
    // Yêu thích / lịch sử / cài đặt
    // =====================================================================

    fun isFavorite(song: Song) = favorites.any { it.id == song.id }

    fun toggleFavorite(song: Song) {
        val existing = favorites.indexOfFirst { it.id == song.id }
        if (existing >= 0) {
            favorites.removeAt(existing)
            messages.tryEmit("Đã bỏ khỏi Yêu thích")
        } else {
            favorites.add(0, song)
            messages.tryEmit("Đã thêm vào Yêu thích")
        }
        storage.favorites = favorites.toList()
    }

    private fun addHistory(song: Song) {
        history.removeAll { it.id == song.id }
        history.add(0, song)
        while (history.size > MAX_HISTORY) history.removeAt(history.lastIndex)
        storage.history = history.toList()
    }

    fun clearHistory() {
        history.clear()
        storage.history = emptyList()
    }

    fun updateApiKey(key: String) {
        storage.apiKey = key
        apiKey = storage.apiKey
        storage.clearCache()
        messages.tryEmit(if (apiKey.isBlank()) "Đã xóa API key" else "Đã lưu API key")
        if (apiKey.isNotBlank()) search(query.ifBlank { DEFAULT_QUERY }, silentQuery = query.isBlank())
    }

    fun updateAppendKaraoke(value: Boolean) {
        appendKaraoke = value
        storage.appendKaraoke = value
    }

    fun clearSearchCache() {
        storage.clearCache()
        messages.tryEmit("Đã xóa bộ nhớ đệm tìm kiếm")
    }

    private fun String.short() = if (length > 40) take(40) + "…" else this

    companion object {
        const val DEFAULT_QUERY = "karaoke nhạc trẻ"
        private const val MAX_HISTORY = 200
    }
}
