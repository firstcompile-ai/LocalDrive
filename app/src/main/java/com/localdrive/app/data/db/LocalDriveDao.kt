package com.localdrive.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalDriveDao {
    // Starred
    @Query("SELECT * FROM starred_items ORDER BY starredAt DESC")
    fun observeStarred(): Flow<List<StarredItemEntity>>

    @Query("SELECT path FROM starred_items")
    suspend fun getAllStarredPaths(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStarred(item: StarredItemEntity)

    @Query("DELETE FROM starred_items WHERE path = :path")
    suspend fun removeStarred(path: String)

    // Trash
    @Query("SELECT * FROM trash_records ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<TrashRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrash(record: TrashRecordEntity)

    @Query("DELETE FROM trash_records WHERE trashPath = :trashPath")
    suspend fun removeTrash(trashPath: String)

    @Query("DELETE FROM trash_records")
    suspend fun clearAllTrash()

    // Recent
    @Query("SELECT * FROM recent_activity ORDER BY openedAt DESC LIMIT 25")
    fun observeRecent(): Flow<List<RecentActivityEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecent(item: RecentActivityEntity)

    @Query("DELETE FROM recent_activity WHERE path = :path")
    suspend fun removeRecent(path: String)

    // Tags
    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun observeTags(): Flow<List<TagEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTag(tag: TagEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun attachTag(ref: FileTagCrossRef)

    @Query("DELETE FROM file_tags WHERE path = :path AND tagName = :tagName")
    suspend fun detachTag(path: String, tagName: String)

    @Query("SELECT tagName FROM file_tags WHERE path = :path")
    suspend fun getTagsForPath(path: String): List<String>

    @Query("SELECT * FROM file_tags")
    suspend fun getAllTagRefs(): List<FileTagCrossRef>
}
