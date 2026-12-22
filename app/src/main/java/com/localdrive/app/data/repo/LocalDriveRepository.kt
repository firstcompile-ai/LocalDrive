package com.localdrive.app.data.repo

import com.localdrive.app.data.db.FileTagCrossRef
import com.localdrive.app.data.db.LocalDriveDatabase
import com.localdrive.app.data.db.RecentActivityEntity
import com.localdrive.app.data.db.StarredItemEntity
import com.localdrive.app.data.db.TagEntity
import com.localdrive.app.data.db.TrashRecordEntity
import com.localdrive.app.data.fs.StorageManager
import com.localdrive.app.data.model.DriveItem
import com.localdrive.app.data.model.StorageSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class LocalDriveRepository(
    private val db: LocalDriveDatabase,
    private val storage: StorageManager
) {
    private val dao = db.dao()

    val starredItems: Flow<List<StarredItemEntity>> = dao.observeStarred()
    val trashItems: Flow<List<TrashRecordEntity>> = dao.observeTrash()
    val recentItems: Flow<List<RecentActivityEntity>> = dao.observeRecent()
    val tags: Flow<List<TagEntity>> = dao.observeTags()

    suspend fun listDirectory(
        dir: File,
        source: StorageSource,
        showHidden: Boolean
    ): List<DriveItem> = withContext(Dispatchers.IO) {
        val starred = dao.getAllStarredPaths().toSet()
        val tagRefs = dao.getAllTagRefs().groupBy({ it.path }, { it.tagName })
        storage.listDirectory(dir, source, showHidden, starred, tagRefs)
    }

    suspend fun toggleStar(item: DriveItem): Boolean = withContext(Dispatchers.IO) {
        val starred = dao.getAllStarredPaths().toSet()
        if (item.path in starred) {
            dao.removeStarred(item.path)
            false
        } else {
            dao.upsertStarred(
                StarredItemEntity(
                    path = item.path,
                    name = item.name,
                    isDirectory = item.isDirectory,
                    source = item.source.name
                )
            )
            true
        }
    }

    suspend fun recordRecent(item: DriveItem) = withContext(Dispatchers.IO) {
        dao.upsertRecent(
            RecentActivityEntity(
                path = item.path,
                name = item.name,
                isDirectory = item.isDirectory,
                source = item.source.name
            )
        )
    }

    suspend fun moveToTrash(item: DriveItem): Result<Unit> = withContext(Dispatchers.IO) {
        storage.moveToTrash(item.toFile()).map { trashed ->
            dao.removeStarred(item.path)
            dao.removeRecent(item.path)
            dao.insertTrash(
                TrashRecordEntity(
                    trashPath = trashed.absolutePath,
                    originalPath = item.path,
                    displayName = item.name,
                    isDirectory = item.isDirectory,
                    sizeBytes = item.sizeBytes
                )
            )
        }
    }

    suspend fun restoreTrash(record: TrashRecordEntity): Result<Unit> = withContext(Dispatchers.IO) {
        val trashFile = File(record.trashPath)
        storage.restoreFromTrash(trashFile, record.originalPath).map {
            dao.removeTrash(record.trashPath)
        }
    }

    suspend fun deleteTrashForever(record: TrashRecordEntity) = withContext(Dispatchers.IO) {
        storage.deletePermanently(File(record.trashPath))
        dao.removeTrash(record.trashPath)
    }

    suspend fun emptyTrash() = withContext(Dispatchers.IO) {
        storage.trashRoot.listFiles()?.forEach { storage.deletePermanently(it) }
        dao.clearAllTrash()
    }

    suspend fun ensureDefaultTags() = withContext(Dispatchers.IO) {
        listOf(
            TagEntity("Work", 0xFF1A73E8),
            TagEntity("Personal", 0xFF34A853),
            TagEntity("Important", 0xFFEA4335),
            TagEntity("Web Project", 0xFF9333EA),
            TagEntity("Backup", 0xFFEA8600)
        ).forEach { dao.upsertTag(it) }
    }

    suspend fun toggleTag(path: String, tagName: String) = withContext(Dispatchers.IO) {
        val existing = dao.getTagsForPath(path)
        if (tagName in existing) {
            dao.detachTag(path, tagName)
        } else {
            dao.attachTag(FileTagCrossRef(path, tagName))
        }
    }

    suspend fun getTagsForPath(path: String): List<String> = withContext(Dispatchers.IO) {
        dao.getTagsForPath(path)
    }

    suspend fun syncPathUpdate(oldPath: String, newFile: File) = withContext(Dispatchers.IO) {
        val starredPaths = dao.getAllStarredPaths().toSet()
        if (oldPath in starredPaths) {
            dao.removeStarred(oldPath)
            dao.upsertStarred(
                StarredItemEntity(
                    path = newFile.absolutePath,
                    name = newFile.name,
                    isDirectory = newFile.isDirectory,
                    source = "VAULT"
                )
            )
        }
        val oldTags = dao.getTagsForPath(oldPath)
        oldTags.forEach { t ->
            dao.detachTag(oldPath, t)
            dao.attachTag(FileTagCrossRef(newFile.absolutePath, t))
        }
        dao.removeRecent(oldPath)
    }
}
