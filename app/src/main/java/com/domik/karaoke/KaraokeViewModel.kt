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
import com.domik.karaoke.remote.NetworkUtils
import com.domik.karaoke.remote.RemoteServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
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

    // ---------- Kết nối điện thoại ----------
    /** Địa chỉ server, ví dụ http://192.168.1.5:8080 (null nếu chưa có mạng). */
    var serverUrl by mutableStateOf<String?>(null)
        private set
    var serverError by mutableStateOf<String?>(null)
        private set
    var connectedPhones by mutableIntStateOf(0)
        private set
    var pin by mutableStateOf(storage.pin)
        private set
    var wifiName by mutableStateOf(storage.wifiName)
        private set
    var wifiPassword by mutableStateOf(storage.wifiPassword)
        private set
    private var serverPort = 0
    private val remote = RemoteServer(this, app)

    /** Link đầy đủ để điện thoại mở (được mã hóa trong QR). */
    val phoneUrl: String?
        get() = serverUrl?.let { "$it/?k=$pin" }

    init {
        favorites.addAll(storage.favorites)
        history.addAll(storage.history)
        queue.addAll(storage.queue)
        if (apiKey.isNotBlank()) search(DEFAULT_QUERY, silentQuery = true)

        remote.start()
        // Kiểm tra lại IP định kỳ (TV có thể đổi mạng / đổi IP)
        viewModelScope.launch {
            while (true) {
                refreshServerUrl()
                delay(10_000)
            }
        }
    }

    override fun onCleared() {
        remote.stop()
    }

    // =====================================================================
    // Tìm kiếm
    // =====================================================================

    fun search(raw: String, silentQuery: Boolean = false) {
        val q = raw.trim()
        if (q.isEmpty()) return
        if (!silentQuery) query = q
        val effective = effectiveQueryOf(q)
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

    private fun effectiveQueryOf(q: String) =
        if (appendKaraoke && !q.contains("karaoke", ignoreCase = true)) "$q karaoke" else q

    /**
     * Tìm kiếm cho điện thoại: không làm thay đổi màn hình TV.
     * Dùng chung API key và bộ nhớ đệm với TV.
     */
    suspend fun searchForRemote(rawQuery: String, pageToken: String?): SearchPage {
        val key = apiKey
        if (key.isBlank()) throw IllegalStateException("TV chưa có YouTube API key (vào Cài đặt trên TV)")
        val effective = effectiveQueryOf(rawQuery.trim())
        if (pageToken == null) {
            storage.cachedSearch(effective)?.let { return SearchPage(it.songs, it.nextPageToken) }
        }
        val page = api.search(key, effective, pageToken)
        if (pageToken == null) storage.putCachedSearch(effective, page)
        return page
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

    private fun newItem(song: Song, by: String?) = QueueItem(uidGen.incrementAndGet(), song, by)

    private fun byPrefix(by: String?) = if (by != null) "$by: " else ""

    /** Hát ngay bài này (bài đang hát sẽ bị thay thế). [by] = tên người chọn từ điện thoại. */
    fun playNow(song: Song, by: String? = null) {
        if (by != null) messages.tryEmit("${byPrefix(by)}hát ngay \"${song.title.short()}\"")
        startItem(newItem(song, by))
    }

    fun addToQueue(song: Song, by: String? = null) {
        if (nowPlaying == null) {
            playNow(song, by)
            return
        }
        queue.add(newItem(song, by))
        saveQueue()
        messages.tryEmit("${byPrefix(by)}Đã thêm \"${song.title.short()}\" (vị trí ${queue.size})")
    }

    /** Chèn lên đầu hàng chờ: hát ngay sau bài hiện tại. */
    fun addPriority(song: Song, by: String? = null) {
        if (nowPlaying == null) {
            playNow(song, by)
            return
        }
        queue.add(0, newItem(song, by))
        saveQueue()
        messages.tryEmit("${byPrefix(by)}Sẽ hát kế tiếp: \"${song.title.short()}\"")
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

    // =====================================================================
    // Kết nối điện thoại
    // =====================================================================

    fun onServerStarted(port: Int) {
        serverPort = port
        serverError = null
        viewModelScope.launch { refreshServerUrl() }
    }

    fun onServerError(message: String) {
        serverError = message
    }

    fun onPhonesChanged(count: Int) {
        if (count > connectedPhones) messages.tryEmit("Có điện thoại vừa kết nối")
        connectedPhones = count
    }

    private suspend fun refreshServerUrl() {
        if (serverPort == 0) return
        val ip = withContext(Dispatchers.IO) { NetworkUtils.localIpv4() }
        serverUrl = ip?.let { "http://$it:$serverPort" }
        if (ip == null) serverError = "TV chưa kết nối mạng (Wi-Fi hoặc dây mạng)"
        else if (serverError?.startsWith("TV chưa kết nối") == true) serverError = null
    }

    fun updateWifi(name: String, password: String) {
        storage.wifiName = name
        storage.wifiPassword = password
        wifiName = storage.wifiName
        wifiPassword = storage.wifiPassword
    }

    /** Đổi mã PIN: mọi điện thoại đang kết nối sẽ bị ngắt và phải quét mã mới. */
    fun regeneratePin() {
        storage.regeneratePin()
        pin = storage.pin
        remote.disconnectAll()
        messages.tryEmit("Đã đổi mã PIN: $pin")
    }

    private fun String.short() = if (length > 40) take(40) + "…" else this

    companion object {
        const val DEFAULT_QUERY = "karaoke nhạc trẻ"
        private const val MAX_HISTORY = 200
    }
}
