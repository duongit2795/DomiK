package com.domik.karaoke.remote

import android.content.Context
import android.util.Log
import androidx.compose.runtime.snapshotFlow
import com.domik.karaoke.KaraokeViewModel
import com.domik.karaoke.data.Song
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.ApplicationEngine
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Web server chạy trên TV:
 *  - GET /    -> trang web chọn bài cho điện thoại (assets/web/index.html)
 *  - WS  /ws  -> kênh hai chiều: điện thoại gửi lệnh, TV đẩy trạng thái hàng chờ
 */
class RemoteServer(
    private val vm: KaraokeViewModel,
    private val context: Context,
) {
    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var engine: ApplicationEngine? = null
    private val clients = CopyOnWriteArraySet<Client>()

    private class Client(val session: DefaultWebSocketServerSession) {
        @Volatile var name: String = "Khách"
        /** Hàng đợi gửi riêng cho từng điện thoại để giữ đúng thứ tự tin nhắn. */
        val out = Channel<String>(Channel.UNLIMITED)
    }

    private val indexHtml: String by lazy {
        context.assets.open("web/index.html").bufferedReader().use { it.readText() }
    }

    fun start() {
        scope.launch {
            System.setProperty("io.ktor.development", "false")
            var startedPort = 0
            var lastError: Throwable? = null
            for (port in PORTS) {
                try {
                    val e = createEngine(port)
                    e.start(wait = false)
                    engine = e
                    startedPort = port
                    break
                } catch (t: Throwable) {
                    lastError = t
                    Log.w(TAG, "Không mở được cổng $port", t)
                }
            }
            withContext(Dispatchers.Main) {
                if (startedPort != 0) {
                    vm.onServerStarted(startedPort)
                } else {
                    vm.onServerError("Không mở được server: ${lastError?.message ?: "lỗi không rõ"}")
                }
            }
        }

        // Mỗi khi hàng chờ / bài đang hát thay đổi -> đẩy trạng thái mới cho mọi điện thoại
        scope.launch(Dispatchers.Main) {
            snapshotFlow { stateJson() }
                .distinctUntilChanged()
                .collect { broadcast(it) }
        }

        // Tiến độ bài hát: gửi thưa hơn (2 giây/lần) để không tốn mạng
        scope.launch {
            while (isActive) {
                delay(2_000)
                if (clients.isNotEmpty()) {
                    broadcast(withContext(Dispatchers.Main) { progressJson() })
                }
            }
        }
    }

    fun stop() {
        clients.forEach { it.out.close() }
        clients.clear()
        try {
            engine?.stop(500, 1_000)
        } catch (t: Throwable) {
            Log.w(TAG, "Lỗi khi tắt server", t)
        }
        engine = null
        scope.cancel()
    }

    /** Gửi thông báo cho mọi điện thoại (ví dụ kết quả chấm điểm). */
    fun broadcastToast(text: String) {
        broadcast(json.encodeToString(ToastMsg.serializer(), ToastMsg(text = text)))
    }

    /** Ngắt tất cả điện thoại (dùng khi đổi mã PIN). */
    fun disconnectAll() {
        clients.forEach { c ->
            scope.launch {
                runCatching { c.session.close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "PIN đã đổi")) }
            }
        }
    }

    private fun createEngine(port: Int): ApplicationEngine =
        embeddedServer(CIO, port = port, host = "0.0.0.0", watchPaths = emptyList()) {
            install(WebSockets) {
                pingPeriodMillis = 15_000
                timeoutMillis = 30_000
                maxFrameSize = 256 * 1024L
            }
            routing {
                get("/") {
                    call.respondText(indexHtml, ContentType.Text.Html)
                }
                get("/favicon.ico") {
                    call.respondText("", status = HttpStatusCode.NoContent)
                }
                webSocket("/ws") {
                    if (call.request.queryParameters["k"] != vm.pin) {
                        close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Sai mã PIN"))
                        return@webSocket
                    }
                    val client = Client(this)
                    val sender = launch {
                        for (msg in client.out) send(Frame.Text(msg))
                    }
                    clients += client
                    onClientsChanged()
                    client.out.trySend(withContext(Dispatchers.Main) { stateJson() })
                    try {
                        for (frame in incoming) {
                            if (frame is Frame.Text) {
                                try {
                                    handleMessage(client, frame.readText())
                                } catch (e: Exception) {
                                    Log.w(TAG, "Lỗi xử lý tin nhắn", e)
                                    client.toast("Có lỗi: ${e.message}")
                                }
                            }
                        }
                    } finally {
                        clients -= client
                        client.out.close()
                        sender.cancel()
                        onClientsChanged()
                    }
                }
            }
        }

    private fun onClientsChanged() {
        val n = clients.size
        scope.launch(Dispatchers.Main) { vm.onPhonesChanged(n) }
    }

    private fun broadcast(text: String) {
        clients.forEach { it.out.trySend(text) }
    }

    private fun <T> Client.sendMsg(serializer: KSerializer<T>, value: T) {
        out.trySend(json.encodeToString(serializer, value))
    }

    private fun Client.toast(text: String) = sendMsg(ToastMsg.serializer(), ToastMsg(text = text))

    // ------------------------------------------------------------------
    // Xử lý lệnh từ điện thoại
    // ------------------------------------------------------------------

    private suspend fun handleMessage(c: Client, text: String) {
        val obj = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
        when (val type = obj.str("type")) {
            "hello" -> {
                c.name = obj.str("name")?.trim()?.take(24)?.ifBlank { null } ?: "Khách"
            }

            "search" -> handleSearch(c, obj)

            "library" -> sendLibrary(c)

            "suggest" -> {
                val q = obj.str("q").orEmpty().take(100)
                val reqId = obj["reqId"]?.jsonPrimitive?.intOrNull ?: 0
                // Chạy trên Main vì đọc danh sách từ khóa của TV; phần gọi mạng tự chuyển sang IO
                val items = runCatching { withContext(Dispatchers.Main) { vm.suggestions(q) } }
                    .getOrDefault(emptyList())
                c.sendMsg(SuggestionsMsg.serializer(), SuggestionsMsg(reqId = reqId, items = items))
            }

            "playlistCreate" -> {
                val name = obj.str("name").orEmpty()
                val song = obj["song"]?.let {
                    runCatching { json.decodeFromJsonElement(Song.serializer(), it) }.getOrNull()
                }?.let(::sanitize)
                val created = onMain { vm.createPlaylist(name, song) }
                c.toast(if (created != null) "Đã tạo playlist \"${created.name}\"" else "Tên playlist không hợp lệ")
                sendLibrary(c)
            }

            "playlistAdd" -> {
                val id = obj["playlistId"]?.jsonPrimitive?.longOrNull ?: return
                val song = obj["song"]?.let {
                    runCatching { json.decodeFromJsonElement(Song.serializer(), it) }.getOrNull()
                }?.let(::sanitize) ?: return c.toast("Bài hát không hợp lệ")
                c.toast(onMain { vm.addToPlaylist(id, song) })
                sendLibrary(c)
            }

            "playlistQueue" -> {
                val id = obj["playlistId"]?.jsonPrimitive?.longOrNull ?: return
                val songs = onMain { vm.playlist(id)?.songs.orEmpty() }
                if (songs.isEmpty()) return c.toast("Playlist đang trống")
                onMain { vm.queueSongs(songs, c.name) }
                c.toast("Đã thêm ${songs.size} bài vào hàng chờ")
            }

            "add", "priority", "playNow", "favorite" -> {
                val song = obj["song"]?.let {
                    runCatching { json.decodeFromJsonElement(Song.serializer(), it) }.getOrNull()
                }?.let(::sanitize) ?: return c.toast("Bài hát không hợp lệ")
                val reply = onMain {
                    when (type) {
                        "add" -> {
                            val idle = vm.nowPlaying == null
                            vm.addToQueue(song, c.name)
                            if (idle) "Đang phát trên TV" else "Đã thêm (vị trí ${vm.queue.size})"
                        }
                        "priority" -> {
                            vm.addPriority(song, c.name)
                            "Sẽ hát kế tiếp"
                        }
                        "playNow" -> {
                            vm.playNow(song, c.name)
                            "Đang phát trên TV"
                        }
                        else -> {
                            vm.toggleFavorite(song)
                            if (vm.isFavorite(song)) "Đã thêm vào Yêu thích" else "Đã bỏ khỏi Yêu thích"
                        }
                    }
                }
                c.toast(reply)
                if (type == "favorite") sendLibrary(c)
            }

            "remove", "moveTop", "playItem" -> {
                val uid = obj["uid"]?.jsonPrimitive?.longOrNull ?: return
                onMain {
                    val item = vm.queue.firstOrNull { it.uid == uid }
                    if (item != null) {
                        when (type) {
                            "remove" -> vm.removeFromQueue(item)
                            "moveTop" -> vm.moveToTop(item)
                            else -> vm.playQueueItem(item)
                        }
                    }
                }
            }

            "control" -> {
                val action = obj.str("action")
                if (action == "seekTo") {
                    val pos = obj["pos"]?.jsonPrimitive?.floatOrNull ?: return
                    onMain { vm.seekTo(pos) }
                } else {
                    onMain { handleControl(action) }
                }
            }

            "settings" -> c.sendMsg(SettingsMsg.serializer(), onMain { settingsMsg() })

            "setting" -> handleSetting(c, obj)
        }
    }

    private fun handleControl(action: String?) {
        when (action) {
            "togglePlay" -> vm.togglePlay()
            "next" -> vm.skip()
            "restart" -> vm.restart()
            "seekFwd" -> vm.seekBy(10f)
            "seekBack" -> vm.seekBy(-10f)
            "fullscreen" -> {
                if (vm.nowPlaying != null) vm.fullscreen = true
            }
            "shuffle" -> vm.shuffleQueue()
            "clear" -> vm.clearQueue()
        }
    }

    /** Sửa cài đặt TV từ điện thoại, rồi gửi lại cài đặt mới cho mọi điện thoại. */
    private suspend fun handleSetting(c: Client, obj: JsonObject) {
        val value = obj["value"]?.jsonPrimitive
        val reply: String? = onMain {
            when (obj.str("key")) {
                "scoring" -> {
                    val on = value?.booleanOrNull ?: return@onMain null
                    if (on && !vm.micPermissionGranted()) {
                        "Lần đầu cần bật trên TV (Cài đặt → Chấm điểm) để cấp quyền micro"
                    } else {
                        vm.updateScoring(on)
                        if (on) {
                            if (vm.scoringEnabled) "Đã bật chấm điểm" else "TV không mở được micro"
                        } else {
                            "Đã tắt chấm điểm"
                        }
                    }
                }
                "appendKaraoke" -> {
                    vm.updateAppendKaraoke(value?.booleanOrNull ?: return@onMain null)
                    "Đã lưu"
                }
                "wifiName" -> {
                    vm.updateWifi(value?.contentOrNull.orEmpty().trim().take(64), vm.wifiPassword)
                    "Đã lưu tên WiFi"
                }
                "wifiPassword" -> {
                    vm.updateWifi(vm.wifiName, value?.contentOrNull.orEmpty().trim().take(64))
                    "Đã lưu mật khẩu WiFi"
                }
                "apiKey" -> {
                    val key = value?.contentOrNull.orEmpty().trim().take(100)
                    if (key.isNotEmpty() && !API_KEY.matches(key)) {
                        "API key không đúng định dạng"
                    } else {
                        vm.updateApiKey(key)
                        "Đã lưu API key"
                    }
                }
                "clearCache" -> {
                    vm.clearSearchCache()
                    "Đã xóa bộ nhớ đệm tìm kiếm"
                }
                "clearRecent" -> {
                    vm.clearRecentQueries()
                    "Đã xóa lịch sử tìm kiếm"
                }
                else -> null
            }
        }
        reply?.let { c.toast(it) }
        val settings = json.encodeToString(SettingsMsg.serializer(), onMain { settingsMsg() })
        broadcast(settings)
    }

    private fun settingsMsg() = SettingsMsg(
        scoringEnabled = vm.scoringEnabled,
        micPermission = vm.micPermissionGranted(),
        appendKaraoke = vm.appendKaraoke,
        wifiName = vm.wifiName,
        wifiPassword = vm.wifiPassword,
        apiKeyMasked = vm.apiKey.let { if (it.length <= 8) (if (it.isEmpty()) "" else "••••") else it.take(4) + "••••" + it.takeLast(4) },
    )

    private suspend fun sendLibrary(c: Client) {
        val msg = onMain {
            LibraryMsg(
                favorites = vm.favorites.toList(),
                history = vm.history.take(100),
                playlists = vm.playlists.toList(),
            )
        }
        c.sendMsg(LibraryMsg.serializer(), msg)
    }

    private suspend fun handleSearch(c: Client, obj: JsonObject) {
        val q = obj.str("q").orEmpty().trim().take(100)
        val page = obj.str("page")
        val reqId = obj["reqId"]?.jsonPrimitive?.intOrNull ?: 0
        if (q.isEmpty()) return
        val msg = try {
            val result = vm.searchForRemote(q, page)
            SearchResultMsg(reqId = reqId, songs = result.songs, next = result.nextPageToken, append = page != null)
        } catch (e: Exception) {
            SearchResultMsg(reqId = reqId, songs = emptyList(), next = null, append = page != null,
                error = e.message ?: "Lỗi tìm kiếm")
        }
        c.sendMsg(SearchResultMsg.serializer(), msg)
    }

    /** Không tin tưởng dữ liệu từ điện thoại: kiểm tra id, giới hạn độ dài, chỉ dùng ảnh của YouTube. */
    private fun sanitize(song: Song): Song? {
        if (!VIDEO_ID.matches(song.id)) return null
        return song.copy(
            title = song.title.take(200),
            channel = song.channel.take(100),
            thumbnail = song.thumbnail.takeIf { it.startsWith("https://i.ytimg.com/") }
                ?: "https://i.ytimg.com/vi/${song.id}/hqdefault.jpg",
            durationSec = song.durationSec.coerceIn(0, 6 * 3600),
        )
    }

    // Đọc trạng thái Compose — gọi trên Main thread
    private fun stateJson(): String = json.encodeToString(
        StateMsg.serializer(),
        StateMsg(
            nowPlaying = vm.nowPlaying,
            queue = vm.queue.toList(),
            playing = vm.isPlaying,
            favoriteIds = vm.favorites.map { it.id },
            apiReady = vm.apiKey.isNotBlank(),
        ),
    )

    private fun progressJson(): String = json.encodeToString(
        ProgressMsg.serializer(),
        ProgressMsg(pos = vm.currentSecond, dur = vm.duration, playing = vm.isPlaying),
    )

    private suspend fun <T> onMain(block: () -> T): T = withContext(Dispatchers.Main) { block() }

    private fun JsonObject.str(key: String): String? = this[key]?.jsonPrimitive?.contentOrNull

    companion object {
        private const val TAG = "RemoteServer"
        private val PORTS = 8080..8090
        private val VIDEO_ID = Regex("^[A-Za-z0-9_-]{11}$")
        private val API_KEY = Regex("^[A-Za-z0-9_-]{20,100}$")
    }
}
