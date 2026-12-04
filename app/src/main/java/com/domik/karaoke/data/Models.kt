package com.domik.karaoke.data

import kotlinx.serialization.Serializable

/** Một bài hát (video YouTube). */
@Serializable
data class Song(
    val id: String,
    val title: String,
    val channel: String,
    val thumbnail: String,
    val durationSec: Int = 0,
)

/** Một mục trong hàng chờ. Có uid riêng để một bài có thể được chọn nhiều lần. */
@Serializable
data class QueueItem(
    val uid: Long,
    val song: Song,
    /** Tên người chọn bài (khi chọn từ điện thoại). */
    val addedBy: String? = null,
)

data class SearchPage(
    val songs: List<Song>,
    val nextPageToken: String?,
)

@Serializable
data class CachedSearch(
    val time: Long,
    val songs: List<Song>,
    val nextPageToken: String? = null,
)

enum class Screen(val label: String) {
    SEARCH("Tìm bài"),
    QUEUE("Hàng chờ"),
    CONNECT("Kết nối ĐT"),
    FAVORITES("Yêu thích"),
    HISTORY("Đã hát"),
    SETTINGS("Cài đặt"),
}
