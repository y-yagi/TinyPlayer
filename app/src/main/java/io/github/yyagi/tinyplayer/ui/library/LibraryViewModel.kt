package io.github.yyagi.tinyplayer.ui.library

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.yyagi.tinyplayer.data.db.BookmarkImportResult
import io.github.yyagi.tinyplayer.data.db.BookmarkRepository
import io.github.yyagi.tinyplayer.data.db.PlaylistEntity
import io.github.yyagi.tinyplayer.data.db.PlaylistRepository
import io.github.yyagi.tinyplayer.data.song.Song
import io.github.yyagi.tinyplayer.data.song.SongRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONException

class LibraryViewModel(
    private val appContext: Context,
    private val songRepository: SongRepository,
    private val playlistRepository: PlaylistRepository,
    private val bookmarkRepository: BookmarkRepository,
) : ViewModel() {
    val songs: StateFlow<List<Song>> = songRepository.songs
    val isLoading: StateFlow<Boolean> = songRepository.isLoading
    val playlists: StateFlow<List<PlaylistEntity>> = playlistRepository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun refresh() {
        viewModelScope.launch {
            songRepository.refreshLibrary(appContext)
        }
    }

    fun addSongToPlaylist(songId: Long, playlist: PlaylistEntity, onAdded: (String) -> Unit = {}) {
        viewModelScope.launch {
            playlistRepository.addSong(playlist.playlistId, songId)
            onAdded(playlist.name)
        }
    }

    fun createPlaylistAndAddSong(name: String, songId: Long, onAdded: (String) -> Unit = {}) {
        viewModelScope.launch {
            val playlistId = playlistRepository.createPlaylist(name)
            playlistRepository.addSong(playlistId, songId)
            onAdded(name)
        }
    }

    fun exportBookmarks(onResult: (json: String, count: Int) -> Unit) {
        viewModelScope.launch {
            val (json, count) = bookmarkRepository.exportJson()
            onResult(json, count)
        }
    }

    /** [onResult] receives null when the file could not be parsed. */
    fun importBookmarks(content: String, onResult: (BookmarkImportResult?) -> Unit) {
        viewModelScope.launch {
            val result = try {
                bookmarkRepository.importJson(content)
            } catch (e: JSONException) {
                null
            }
            onResult(result)
        }
    }

    fun onSongDeleted(songId: Long) {
        songRepository.removeFromCache(songId)
        viewModelScope.launch {
            playlistRepository.removeSongEverywhere(songId)
            bookmarkRepository.deleteBookmarksForSong(songId)
        }
    }

    companion object {
        fun factory(
            context: Context,
            songRepository: SongRepository,
            playlistRepository: PlaylistRepository,
            bookmarkRepository: BookmarkRepository,
        ) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return LibraryViewModel(
                        context.applicationContext,
                        songRepository,
                        playlistRepository,
                        bookmarkRepository,
                    ) as T
                }
            }
    }
}
