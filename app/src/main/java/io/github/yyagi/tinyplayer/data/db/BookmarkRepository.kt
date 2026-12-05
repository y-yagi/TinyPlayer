package io.github.yyagi.tinyplayer.data.db

import io.github.yyagi.tinyplayer.data.song.SongRepository
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

data class BookmarkImportResult(
    val addedCount: Int,
    val duplicateCount: Int,
    val unmatchedCount: Int,
)

/**
 * Bookmarks reference songs by MediaStore id, which differs per device. The export file identifies
 * songs by file name instead (the same rule as M3U import), and import maps them back to this
 * device's ids.
 */
class BookmarkRepository(
    private val bookmarkDao: BookmarkDao,
    private val songRepository: SongRepository,
) {
    fun observeBookmarks(songId: Long): Flow<List<BookmarkEntity>> = bookmarkDao.observeBookmarks(songId)

    suspend fun addBookmark(songId: Long, positionMs: Long): Long =
        bookmarkDao.insert(BookmarkEntity(songId = songId, positionMs = positionMs))

    suspend fun deleteBookmark(id: Long) {
        bookmarkDao.delete(id)
    }

    suspend fun deleteBookmarksForSong(songId: Long) {
        bookmarkDao.deleteForSong(songId)
    }

    /** Returns the export JSON and the number of bookmarks in it. */
    suspend fun exportJson(): Pair<String, Int> {
        val songsById = songRepository.songs.value.associateBy { it.id }
        val entries = JSONArray()
        bookmarkDao.getAll().forEach { bookmark ->
            val song = songsById[bookmark.songId] ?: return@forEach
            entries.put(
                JSONObject()
                    .put(KEY_FILE_NAME, song.fileName)
                    .put(KEY_POSITION_MS, bookmark.positionMs)
                    .put(KEY_CREATED_AT, bookmark.createdAt),
            )
        }
        val json = JSONObject()
            .put(KEY_VERSION, FORMAT_VERSION)
            .put(KEY_BOOKMARKS, entries)
        return json.toString(2) to entries.length()
    }

    suspend fun importJson(content: String): BookmarkImportResult {
        val entries = JSONObject(content).getJSONArray(KEY_BOOKMARKS)
        val songsByFileName = songRepository.songs.value.associateBy { it.fileName.lowercase() }
        var added = 0
        var duplicates = 0
        var unmatched = 0
        for (i in 0 until entries.length()) {
            val entry = entries.getJSONObject(i)
            val song = songsByFileName[entry.getString(KEY_FILE_NAME).lowercase()]
            if (song == null) {
                unmatched++
                continue
            }
            val positionMs = entry.getLong(KEY_POSITION_MS)
            if (bookmarkDao.exists(song.id, positionMs)) {
                duplicates++
                continue
            }
            bookmarkDao.insert(
                BookmarkEntity(
                    songId = song.id,
                    positionMs = positionMs,
                    createdAt = entry.optLong(KEY_CREATED_AT, System.currentTimeMillis()),
                ),
            )
            added++
        }
        return BookmarkImportResult(added, duplicates, unmatched)
    }

    private companion object {
        const val FORMAT_VERSION = 1
        const val KEY_VERSION = "version"
        const val KEY_BOOKMARKS = "bookmarks"
        const val KEY_FILE_NAME = "fileName"
        const val KEY_POSITION_MS = "positionMs"
        const val KEY_CREATED_AT = "createdAt"
    }
}
