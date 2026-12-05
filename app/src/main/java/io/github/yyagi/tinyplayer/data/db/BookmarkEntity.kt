package io.github.yyagi.tinyplayer.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A saved position inside a song. Songs live in MediaStore rather than Room, so [songId] is the
 * MediaStore id with no foreign key. Each bookmark has its own id so per-bookmark data (e.g. a
 * comment) can be added later as a new column.
 */
@Entity(tableName = "bookmarks", indices = [Index("songId")])
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val songId: Long,
    val positionMs: Long,
    val createdAt: Long = System.currentTimeMillis(),
)
