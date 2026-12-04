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

/** Playlist do người dùng tự tạo. */
@Serializable
data class Playlist(
    val id: Long,
    val name: String,
    val songs: List<Song> = emptyList(),
)

/** Kết quả chấm điểm một bài. score = null khi không nghe thấy giọng hát. */
data class ScoreResult(
    val score: Int?,
    val comment: String,
    val singingPercent: Int,
    val songTitle: String,
    val singer: String?,
)

enum class Screen(val label: String) {
    SEARCH("Tìm bài"),
    QUEUE("Hàng chờ"),
    LIBRARY("Thư viện"),
    SETTINGS("Cài đặt"),
}

/** Mục đang chọn trong Thư viện. */
sealed interface LibraryTab {
    data object Favorites : LibraryTab
    data object History : LibraryTab
    data class PlaylistTab(val id: Long) : LibraryTab
}
