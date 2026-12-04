package com.domik.karaoke.data

import android.content.Context
import com.domik.karaoke.BuildConfig
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Lưu dữ liệu đơn giản bằng SharedPreferences (yêu thích, lịch sử, hàng chờ, cache tìm kiếm). */
class Storage(context: Context) {

    private val prefs = context.getSharedPreferences("domik", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    var apiKey: String
        get() = prefs.getString(KEY_API, null)?.takeIf { it.isNotBlank() } ?: BuildConfig.YOUTUBE_API_KEY
        set(value) = prefs.edit().putString(KEY_API, value.trim()).apply()

    var appendKaraoke: Boolean
        get() = prefs.getBoolean(KEY_APPEND, true)
        set(value) = prefs.edit().putBoolean(KEY_APPEND, value).apply()

    var favorites: List<Song>
        get() = read(KEY_FAV, ListSerializer(Song.serializer())) ?: emptyList()
        set(value) = write(KEY_FAV, ListSerializer(Song.serializer()), value)

    var history: List<Song>
        get() = read(KEY_HISTORY, ListSerializer(Song.serializer())) ?: emptyList()
        set(value) = write(KEY_HISTORY, ListSerializer(Song.serializer()), value)

    var queue: List<QueueItem>
        get() = read(KEY_QUEUE, ListSerializer(QueueItem.serializer())) ?: emptyList()
        set(value) = write(KEY_QUEUE, ListSerializer(QueueItem.serializer()), value)

    var playlists: List<Playlist>
        get() = read(KEY_PLAYLISTS, ListSerializer(Playlist.serializer())) ?: emptyList()
        set(value) = write(KEY_PLAYLISTS, ListSerializer(Playlist.serializer()), value)

    /** Các từ khóa đã tìm gần đây (mới nhất trước), dùng cho gợi ý. */
    var recentQueries: List<String>
        get() = read(KEY_RECENT, ListSerializer(String.serializer())) ?: emptyList()
        set(value) = write(KEY_RECENT, ListSerializer(String.serializer()), value)

    var scoringEnabled: Boolean
        get() = prefs.getBoolean(KEY_SCORING, false)
        set(value) = prefs.edit().putBoolean(KEY_SCORING, value).apply()

    /** Tên và mật khẩu WiFi hiện dưới mã QR để khách vào mạng. */
    var wifiName: String
        get() = prefs.getString(KEY_WIFI_NAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_WIFI_NAME, value.trim()).apply()

    var wifiPassword: String
        get() = prefs.getString(KEY_WIFI_PASS, "") ?: ""
        set(value) = prefs.edit().putString(KEY_WIFI_PASS, value.trim()).apply()

    /** Mã PIN 4 số để điện thoại kết nối (giữ nguyên giữa các lần mở app). */
    val pin: String
        get() = prefs.getString(KEY_PIN, null) ?: regeneratePin()

    fun regeneratePin(): String {
        val newPin = (1000..9999).random().toString()
        prefs.edit().putString(KEY_PIN, newPin).apply()
        return newPin
    }

    private val cacheSerializer = MapSerializer(String.serializer(), CachedSearch.serializer())

    fun cachedSearch(query: String): CachedSearch? {
        val c = (read(KEY_CACHE, cacheSerializer) ?: return null)[query.lowercase()] ?: return null
        return c.takeIf { System.currentTimeMillis() - it.time < CACHE_TTL_MS }
    }

    fun putCachedSearch(query: String, page: SearchPage) {
        val now = System.currentTimeMillis()
        val map = (read(KEY_CACHE, cacheSerializer) ?: emptyMap())
            .filterValues { now - it.time < CACHE_TTL_MS }
            .toMutableMap()
        map[query.lowercase()] = CachedSearch(now, page.songs, page.nextPageToken)
        val trimmed = map.entries.sortedByDescending { it.value.time }.take(MAX_CACHE)
            .associate { it.key to it.value }
        write(KEY_CACHE, cacheSerializer, trimmed)
    }

    fun clearCache() = prefs.edit().remove(KEY_CACHE).apply()

    private fun <T> read(key: String, serializer: KSerializer<T>): T? =
        prefs.getString(key, null)?.let {
            try {
                json.decodeFromString(serializer, it)
            } catch (e: Exception) {
                null
            }
        }

    private fun <T> write(key: String, serializer: KSerializer<T>, value: T) =
        prefs.edit().putString(key, json.encodeToString(serializer, value)).apply()

    companion object {
        private const val KEY_API = "api_key"
        private const val KEY_APPEND = "append_karaoke"
        private const val KEY_FAV = "favorites"
        private const val KEY_HISTORY = "history"
        private const val KEY_QUEUE = "queue"
        private const val KEY_CACHE = "search_cache"
        private const val KEY_PIN = "remote_pin"
        private const val KEY_WIFI_NAME = "wifi_name"
        private const val KEY_WIFI_PASS = "wifi_password"
        private const val KEY_PLAYLISTS = "playlists"
        private const val KEY_RECENT = "recent_queries"
        private const val KEY_SCORING = "scoring_enabled"
        private const val CACHE_TTL_MS = 12 * 60 * 60 * 1000L
        private const val MAX_CACHE = 40
    }
}
