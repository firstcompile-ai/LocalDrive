package com.localdrive.app

import android.app.Application
import com.localdrive.app.data.db.LocalDriveDatabase
import com.localdrive.app.data.fs.StorageManager
import com.localdrive.app.data.prefs.AppPrefs
import com.localdrive.app.data.repo.LocalDriveRepository
import com.localdrive.app.data.server.LocalHttpServer

class LocalDriveApp : Application() {
    lateinit var prefs: AppPrefs
        private set
    lateinit var database: LocalDriveDatabase
        private set
    lateinit var storageManager: StorageManager
        private set
    lateinit var repository: LocalDriveRepository
        private set
    lateinit var httpServer: LocalHttpServer
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = AppPrefs(this)
        database = LocalDriveDatabase.getInstance(this)
        storageManager = StorageManager(this)
        repository = LocalDriveRepository(database, storageManager)
        httpServer = LocalHttpServer(this)
    }

    override fun onTerminate() {
        super.onTerminate()
        httpServer.stop()
    }
}
