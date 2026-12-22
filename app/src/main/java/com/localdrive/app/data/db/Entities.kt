package com.localdrive.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "starred_items")
data class StarredItemEntity(
    @PrimaryKey val path: String,
    val name: String,
    val isDirectory: Boolean,
    val source: String,
    val starredAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "trash_records")
data class TrashRecordEntity(
    @PrimaryKey val trashPath: String,
    val originalPath: String,
    val displayName: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val deletedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recent_activity")
data class RecentActivityEntity(
    @PrimaryKey val path: String,
    val name: String,
    val isDirectory: Boolean,
    val source: String,
    val openedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tags")
data class TagEntity(
    @PrimaryKey val name: String,
    val colorHex: Long
)

@Entity(tableName = "file_tags", primaryKeys = ["path", "tagName"])
data class FileTagCrossRef(
    val path: String,
    val tagName: String
)
