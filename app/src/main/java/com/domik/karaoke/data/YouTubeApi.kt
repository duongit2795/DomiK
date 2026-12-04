package com.domik.karaoke.data

import androidx.core.text.HtmlCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Gọi YouTube Data API v3 để tìm video.
 * - search.list: tốn 100 đơn vị quota / lần
 * - videos.list (lấy thời lượng): tốn 1 đơn vị / lần
 * Quota miễn phí: 10.000 đơn vị/ngày, tức khoảng 100 lần tìm. App có cache để tiết kiệm.
 */
class YouTubeApi {

    private val json = Json { ignoreUnknownKeys = true }

    class ApiException(message: String) : IOException(message)

    suspend fun search(apiKey: String, query: String, pageToken: String?): SearchPage =
        withContext(Dispatchers.IO) {
            val url = buildString {
                append("https://www.googleapis.com/youtube/v3/search")
                append("?part=snippet&type=video&videoEmbeddable=true&maxResults=24")
                append("&regionCode=VN&relevanceLanguage=vi")
                append("&q=").append(enc(query))
                if (!pageToken.isNullOrBlank()) append("&pageToken=").append(enc(pageToken))
                append("&key=").append(enc(apiKey))
            }
            val res = json.decodeFromString<SearchResponse>(get(url))
            val items = res.items.filter { !it.id.videoId.isNullOrBlank() }
            val durations = fetchDurations(apiKey, items.mapNotNull { it.id.videoId })
            val songs = items.map { item ->
                val id = item.id.videoId!!
                val sn = item.snippet
                Song(
                    id = id,
                    title = unescape(sn.title),
                    channel = unescape(sn.channelTitle),
                    thumbnail = sn.thumbnails.high?.url
                        ?: sn.thumbnails.medium?.url
                        ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                    durationSec = durations[id] ?: 0,
                )
            }
            SearchPage(songs, res.nextPageToken)
        }

    /**
     * Gợi ý từ khóa của YouTube (giống ô tìm kiếm trên youtube.com).
     * Không cần API key, không tốn quota. Đây là API không chính thức nên lỗi thì trả danh sách rỗng.
     */
    suspend fun suggest(query: String): List<String> = withContext(Dispatchers.IO) {
        try {
            val url = "https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&hl=vi&oe=utf-8&q=" +
                enc(query)
            json.parseToJsonElement(get(url)).jsonArray
                .getOrNull(1)?.jsonArray
                ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                .orEmpty()
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun fetchDurations(apiKey: String, ids: List<String>): Map<String, Int> {
        if (ids.isEmpty()) return emptyMap()
        return try {
            val url = "https://www.googleapis.com/youtube/v3/videos?part=contentDetails" +
                "&id=" + enc(ids.joinToString(",")) + "&key=" + enc(apiKey)
            json.decodeFromString<VideosResponse>(get(url)).items
                .associate { it.id to parseIsoDuration(it.contentDetails?.duration.orEmpty()) }
        } catch (e: Exception) {
            emptyMap() // thiếu thời lượng cũng không sao
        }
    }

    private fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        try {
            val code = conn.responseCode
            if (code == 200) return conn.inputStream.bufferedReader().use { it.readText() }
            val body = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            throw ApiException(friendlyError(code, body))
        } finally {
            conn.disconnect()
        }
    }

    private fun friendlyError(code: Int, body: String): String {
        val reason = try {
            json.decodeFromString<ErrorResponse>(body).error?.errors?.firstOrNull()?.reason
        } catch (e: Exception) {
            null
        }
        return when (reason) {
            "quotaExceeded", "dailyLimitExceeded" ->
                "Đã hết lượt tìm kiếm YouTube hôm nay (quota). Thử lại vào ngày mai hoặc dùng API key khác."
            "keyInvalid" -> "YouTube API key không hợp lệ. Vào Cài đặt để kiểm tra lại."
            "accessNotConfigured" -> "API key chưa bật \"YouTube Data API v3\" trong Google Cloud Console."
            "ipRefererBlocked", "forbidden" ->
                "API key đang bị giới hạn. Hãy chỉ giới hạn theo API (YouTube Data API v3)."
            else -> "Lỗi YouTube ($code)${reason?.let { ": $it" } ?: ""}"
        }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun unescape(s: String) =
        HtmlCompat.fromHtml(s, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()

    companion object {
        private val ISO = Regex("""PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?""")

        fun parseIsoDuration(iso: String): Int {
            val m = ISO.matchEntire(iso) ?: return 0
            val (h, mi, s) = m.destructured
            return (h.toIntOrNull() ?: 0) * 3600 + (mi.toIntOrNull() ?: 0) * 60 + (s.toIntOrNull() ?: 0)
        }
    }

    // ---- JSON models ----
    @Serializable
    private data class SearchResponse(
        val nextPageToken: String? = null,
        val items: List<SearchItem> = emptyList(),
    )

    @Serializable
    private data class SearchItem(val id: ItemId = ItemId(), val snippet: Snippet = Snippet())

    @Serializable
    private data class ItemId(val videoId: String? = null)

    @Serializable
    private data class Snippet(
        val title: String = "",
        val channelTitle: String = "",
        val thumbnails: Thumbnails = Thumbnails(),
    )

    @Serializable
    private data class Thumbnails(
        @SerialName("default") val small: Thumb? = null,
        val medium: Thumb? = null,
        val high: Thumb? = null,
    )

    @Serializable
    private data class Thumb(val url: String)

    @Serializable
    private data class VideosResponse(val items: List<VideoItem> = emptyList())

    @Serializable
    private data class VideoItem(val id: String, val contentDetails: ContentDetails? = null)

    @Serializable
    private data class ContentDetails(val duration: String = "")

    @Serializable
    private data class ErrorResponse(val error: ErrorBody? = null)

    @Serializable
    private data class ErrorBody(val code: Int = 0, val errors: List<ErrorReason> = emptyList())

    @Serializable
    private data class ErrorReason(val reason: String? = null)
}
