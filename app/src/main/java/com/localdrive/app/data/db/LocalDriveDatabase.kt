package com.localdrive.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        StarredItemEntity::class,
        TrashRecordEntity::class,
        RecentActivityEntity::class,
        TagEntity::class,
        FileTagCrossRef::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LocalDriveDatabase : RoomDatabase() {
    abstract fun dao(): LocalDriveDao

    companion object {
        @Volatile
        private var INSTANCE: LocalDriveDatabase? = null

        fun getInstance(context: Context): LocalDriveDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LocalDriveDatabase::class.java,
                    "localdrive.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
