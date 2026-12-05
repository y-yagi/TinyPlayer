package io.github.yyagi.tinyplayer.ui.nowplaying

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.yyagi.tinyplayer.data.db.BookmarkEntity
import io.github.yyagi.tinyplayer.data.db.BookmarkRepository
import io.github.yyagi.tinyplayer.media.PlaybackUiState
import io.github.yyagi.tinyplayer.media.PlayerController
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NowPlayingViewModel(
    private val playerController: PlayerController,
    private val bookmarkRepository: BookmarkRepository,
) : ViewModel() {
    val uiState: StateFlow<PlaybackUiState> = playerController.uiState

    @OptIn(ExperimentalCoroutinesApi::class)
    val bookmarks: StateFlow<List<BookmarkEntity>> = uiState
        .map { it.currentSongId }
        .distinctUntilChanged()
        .flatMapLatest { songId ->
            if (songId == null) flowOf(emptyList()) else bookmarkRepository.observeBookmarks(songId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun togglePlayPause() = playerController.togglePlayPause()
    fun seekToNext() = playerController.seekToNext()
    fun seekToPrevious() = playerController.seekToPrevious()
    fun seekBy(deltaMs: Long) = playerController.seekBy(deltaMs)
    fun seekTo(positionMs: Long) = playerController.seekTo(positionMs)
    fun cycleRepeatMode() = playerController.cycleRepeatMode()
    fun setSleepTimer(durationMs: Long) = playerController.setSleepTimer(durationMs)
    fun cancelSleepTimer() = playerController.cancelSleepTimer()

    fun addBookmarkAtCurrentPosition() {
        val state = uiState.value
        val songId = state.currentSongId ?: return
        val positionMs = state.positionMs
        viewModelScope.launch { bookmarkRepository.addBookmark(songId, positionMs) }
    }

    fun playFromBookmark(bookmark: BookmarkEntity) {
        if (bookmark.songId != uiState.value.currentSongId) return
        playerController.playFrom(bookmark.positionMs)
    }

    fun deleteBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch { bookmarkRepository.deleteBookmark(bookmark.id) }
    }

    companion object {
        fun factory(playerController: PlayerController, bookmarkRepository: BookmarkRepository) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return NowPlayingViewModel(playerController, bookmarkRepository) as T
                }
            }
    }
}
