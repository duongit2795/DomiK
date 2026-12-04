package com.domik.karaoke.remote

import com.domik.karaoke.data.Playlist
import com.domik.karaoke.data.QueueItem
import com.domik.karaoke.data.Song
import kotlinx.serialization.Serializable

/*
 * Giao thức TV <-> điện thoại (JSON qua WebSocket tại /ws?k=<PIN>)
 *
 * Điện thoại gửi:
 *   {"type":"hello","name":"Tuấn"}
 *   {"type":"search","q":"...","page":"<token|null>","reqId":1}
 *   {"type":"library"}
 *   {"type":"add"|"priority"|"playNow"|"favorite","song":{...}}
 *   {"type":"remove"|"moveTop"|"playItem","uid":123}
 *   {"type":"control","action":"togglePlay|next|restart|seekFwd|seekBack|fullscreen|shuffle|clear"}
 *   {"type":"suggest","q":"...","reqId":1}
 *   {"type":"playlistCreate","name":"...","song":{...}|null}
 *   {"type":"playlistAdd","playlistId":1,"song":{...}}
 *   {"type":"playlistQueue","playlistId":1}
 *
 * TV gửi: state, progress, searchResult, suggestions, library, toast (các lớp bên dưới)
 */

@Serializable
data class StateMsg(
    val type: String = "state",
    val nowPlaying: QueueItem?,
    val queue: List<QueueItem>,
    val playing: Boolean,
    val favoriteIds: List<String>,
    val apiReady: Boolean,
)

@Serializable
data class ProgressMsg(
    val type: String = "progress",
    val pos: Float,
    val dur: Float,
    val playing: Boolean,
)

@Serializable
data class SearchResultMsg(
    val type: String = "searchResult",
    val reqId: Int,
    val songs: List<Song>,
    val next: String?,
    val append: Boolean,
    val error: String? = null,
)

@Serializable
data class LibraryMsg(
    val type: String = "library",
    val favorites: List<Song>,
    val history: List<Song>,
    val playlists: List<Playlist> = emptyList(),
)

@Serializable
data class SuggestionsMsg(
    val type: String = "suggestions",
    val reqId: Int,
    val items: List<String>,
)

@Serializable
data class ToastMsg(
    val type: String = "toast",
    val text: String,
)
