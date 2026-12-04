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
import com.domik.karaoke.data.LibraryTab
import com.domik.karaoke.data.Playlist
import com.domik.karaoke.data.QueueItem
import com.domik.karaoke.data.ScoreResult
import com.domik.karaoke.data.Screen
import com.domik.karaoke.data.SearchPage
import com.domik.karaoke.data.Song
import com.domik.karaoke.data.Storage
import com.domik.karaoke.data.YouTubeApi
import com.domik.karaoke.data.unaccent
import com.domik.karaoke.scoring.ScoreEngine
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
    val playlists = mutableStateListOf<Playlist>()
    var libraryTab by mutableStateOf<LibraryTab>(LibraryTab.Favorites)
    private val recentQueries = mutableStateListOf<String>()

    // ---------- Chấm điểm ----------
    private val scoreEngine = ScoreEngine(app)
    var scoringEnabled by mutableStateOf(storage.scoringEnabled)
        private set
    /** Mức âm lượng micro 0..1 (cập nhật liên tục khi bật chấm điểm). */
    var micLevel by mutableFloatStateOf(0f)
        private set
    /** Kết quả chấm điểm đang hiển thị (sau khi hết bài). */
    var scoreResult by mutableStateOf<ScoreResult?>(null)
        private set
    private var scoreJob: Job? = null
    private var micJob: Job? = null
    private var appVisible = true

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
        playlists.addAll(storage.playlists)
        recentQueries.addAll(storage.recentQueries)
        if (scoringEnabled) startMic()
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
        scoreEngine.stop()
    }

    // =====================================================================
    // Tìm kiếm
    // =====================================================================

    fun search(raw: String, silentQuery: Boolean = false) {
        val q = raw.trim()
        if (q.isEmpty()) return
        if (!silentQuery) {
            query = q
            rememberQuery(q)
        }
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

    private fun rememberQuery(q: String) {
        recentQueries.removeAll { it.equals(q, ignoreCase = true) }
        recentQueries.add(0, q)
        while (recentQueries.size > MAX_RECENT) recentQueries.removeAt(recentQueries.lastIndex)
        storage.recentQueries = recentQueries.toList()
    }

    /**
     * Gợi ý khi gõ: từ khóa đã tìm + bài đã hát (so khớp không dấu) + gợi ý của YouTube.
     * Ô trống thì trả về các từ khóa tìm gần đây.
     */
    suspend fun suggestions(raw: String): List<String> {
        val q = raw.trim()
        if (q.isEmpty()) return recentQueries.take(8)
        val key = q.unaccent()
        val local = (recentQueries.toList() + history.map { it.title })
            .filter { it.unaccent().contains(key) && !it.equals(q, ignoreCase = true) }
            .take(3)
        val online = if (q.length >= 2) api.suggest(q) else emptyList()
        return (local + online)
            .filter { !it.equals(q, ignoreCase = true) }
            .distinctBy { it.lowercase() }
            .take(8)
    }

    fun clearRecentQueries() {
        recentQueries.clear()
        storage.recentQueries = emptyList()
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

    /**
     * Người dùng bấm "Bài tiếp": nếu đã hát gần hết bài (>= 75%) và đang bật chấm điểm
     * thì hiện điểm trước, rồi mới chuyển bài.
     */
    fun skip() {
        if (scoreResult != null) {
            dismissScore()
            return
        }
        val nearEnd = duration > 0f && currentSecond / duration >= 0.75f
        if (nearEnd && showScoreThenNext()) return
        next()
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
        clearScore()
        scoreEngine.counting = false
        nowPlaying = null
        isPlaying = false
        fullscreen = false
        currentSecond = 0f
        duration = 0f
        saveQueue()
    }

    private fun startItem(item: QueueItem) {
        clearScore()
        scoreEngine.reset()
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

    /** Tua đến giây thứ [sec] (dùng cho thanh tiến độ trên điện thoại). */
    fun seekTo(sec: Float) {
        if (nowPlaying == null) return
        val max = if (duration > 1f) duration - 1f else Float.MAX_VALUE
        commands.tryEmit(PlayerCommand.Seek(sec.coerceIn(0f, max)))
    }

    fun seekBy(delta: Float) {
        val max = if (duration > 1f) duration - 1f else Float.MAX_VALUE
        commands.tryEmit(PlayerCommand.Seek((currentSecond + delta).coerceIn(0f, max)))
    }

    // ---- Sự kiện từ trình phát ----
    fun onPlayingChanged(playing: Boolean) {
        isPlaying = playing
        scoreEngine.counting = playing && scoringEnabled
    }

    fun onEnded() {
        isPlaying = false
        scoreEngine.counting = false
        if (!showScoreThenNext()) next()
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

    // =====================================================================
    // Chấm điểm
    // =====================================================================

    /** Hiện điểm (8 giây) rồi tự chuyển bài. Trả về false nếu không chấm được. */
    private fun showScoreThenNext(): Boolean {
        if (!scoringEnabled) return false
        val item = nowPlaying ?: return false
        val result = scoreEngine.finish(item.song.title, item.addedBy) ?: return false
        scoreEngine.counting = false
        scoreResult = result
        fullscreen = true
        commands.tryEmit(PlayerCommand.Pause)
        result.score?.let { score ->
            val who = item.addedBy ?: "Bạn"
            remote.broadcastToast("$who được $score điểm: ${result.comment}")
        }
        scoreJob?.cancel()
        scoreJob = viewModelScope.launch {
            delay(SCORE_SHOW_MS)
            dismissScore()
        }
        return true
    }

    /** Đóng bảng điểm và hát bài tiếp. */
    fun dismissScore() {
        if (scoreResult == null) return
        clearScore()
        next()
    }

    private fun clearScore() {
        scoreJob?.cancel()
        scoreJob = null
        scoreResult = null
    }

    fun micPermissionGranted(): Boolean = scoreEngine.hasPermission()

    /** Bật/tắt chấm điểm. Gọi sau khi đã xin quyền micro. */
    fun updateScoring(enabled: Boolean) {
        if (enabled && !scoreEngine.hasPermission()) {
            messages.tryEmit("Cần cho phép dùng micro để chấm điểm")
            return
        }
        scoringEnabled = enabled
        storage.scoringEnabled = enabled
        if (enabled) {
            if (!startMic()) {
                scoringEnabled = false
                storage.scoringEnabled = false
                messages.tryEmit("Không mở được micro. TV/box cần có micro (ví dụ micro USB).")
                return
            }
            scoreEngine.counting = isPlaying
            messages.tryEmit("Đã bật chấm điểm")
        } else {
            stopMic()
        }
    }

    private fun startMic(): Boolean {
        if (!appVisible) return true
        if (!scoreEngine.start(viewModelScope)) return false
        micJob?.cancel()
        micJob = viewModelScope.launch {
            while (true) {
                micLevel = scoreEngine.level
                delay(100)
            }
        }
        return true
    }

    private fun stopMic() {
        micJob?.cancel()
        micJob = null
        scoreEngine.stop()
        micLevel = 0f
    }

    /** App ra/vào nền: tắt micro khi không dùng để không thu âm ngầm. */
    fun onAppVisibilityChanged(visible: Boolean) {
        appVisible = visible
        if (!scoringEnabled) return
        if (visible) startMic() else stopMic()
    }

    // =====================================================================
    // Playlist
    // =====================================================================

    fun playlist(id: Long) = playlists.firstOrNull { it.id == id }

    fun createPlaylist(name: String, firstSong: Song? = null): Playlist? {
        val clean = name.trim().take(40)
        if (clean.isEmpty()) return null
        val pl = Playlist(uidGen.incrementAndGet(), clean, listOfNotNull(firstSong))
        playlists.add(pl)
        savePlaylists()
        messages.tryEmit(if (firstSong != null) "Đã tạo \"$clean\" và thêm bài" else "Đã tạo playlist \"$clean\"")
        return pl
    }

    fun renamePlaylist(id: Long, name: String) {
        val clean = name.trim().take(40)
        if (clean.isEmpty()) return
        updatePlaylist(id) { it.copy(name = clean) }
    }

    fun deletePlaylist(id: Long) {
        playlists.removeAll { it.id == id }
        if (libraryTab == LibraryTab.PlaylistTab(id)) libraryTab = LibraryTab.Favorites
        savePlaylists()
        messages.tryEmit("Đã xóa playlist")
    }

    /** Trả về câu thông báo để hiển thị (dùng cho cả TV và điện thoại). */
    fun addToPlaylist(id: Long, song: Song): String {
        val pl = playlist(id) ?: return "Không tìm thấy playlist"
        if (pl.songs.any { it.id == song.id }) return "Bài này đã có trong \"${pl.name}\""
        updatePlaylist(id) { it.copy(songs = it.songs + song) }
        return "Đã thêm vào \"${pl.name}\""
    }

    fun removeFromPlaylist(id: Long, songId: String) {
        updatePlaylist(id) { pl -> pl.copy(songs = pl.songs.filterNot { it.id == songId }) }
    }

    /** Thêm cả danh sách bài vào hàng chờ. Nếu đang rảnh thì bài đầu được phát ngay. */
    fun queueSongs(songs: List<Song>, by: String? = null) {
        if (songs.isEmpty()) return
        var rest = songs
        if (nowPlaying == null) {
            rest = songs.drop(1)
            startItem(newItem(songs.first(), by))
        }
        rest.forEach { queue.add(newItem(it, by)) }
        saveQueue()
        messages.tryEmit("${byPrefix(by)}Đã thêm ${songs.size} bài vào hàng chờ")
    }

    private fun updatePlaylist(id: Long, transform: (Playlist) -> Playlist) {
        val index = playlists.indexOfFirst { it.id == id }
        if (index < 0) return
        playlists[index] = transform(playlists[index])
        savePlaylists()
    }

    private fun savePlaylists() {
        storage.playlists = playlists.toList()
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
        private const val MAX_RECENT = 30
        private const val SCORE_SHOW_MS = 8_000L
        private const val MAX_HISTORY = 200
    }
}
