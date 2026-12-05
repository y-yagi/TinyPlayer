package io.github.yyagi.tinyplayer.data.db

import kotlinx.coroutines.flow.Flow

class BookmarkRepository(private val bookmarkDao: BookmarkDao) {
    fun observeBookmarks(songId: Long): Flow<List<BookmarkEntity>> = bookmarkDao.observeBookmarks(songId)

    suspend fun addBookmark(songId: Long, positionMs: Long): Long =
        bookmarkDao.insert(BookmarkEntity(songId = songId, positionMs = positionMs))

    suspend fun deleteBookmark(id: Long) {
        bookmarkDao.delete(id)
    }

    suspend fun deleteBookmarksForSong(songId: Long) {
        bookmarkDao.deleteForSong(songId)
    }
}
