package com.localdrive.app.data.fs

import com.localdrive.app.data.model.DriveItem
import com.localdrive.app.data.model.DuplicateGroup
import com.localdrive.app.data.model.StorageSource
import java.io.File

object DuplicateScanner {
    fun scan(
        rootDir: File,
        source: StorageSource,
        storageManager: StorageManager,
        onProgress: (String) -> Unit = {}
    ): List<DuplicateGroup> {
        val bySize = mutableMapOf<Long, MutableList<File>>()
        rootDir.walkTopDown()
            .filter { it.isFile && it.length() > 0L && !it.name.startsWith(".") }
            .forEach { file ->
                bySize.getOrPut(file.length()) { mutableListOf() }.add(file)
            }

        val candidates = bySize.filterValues { it.size > 1 }
        val groups = mutableListOf<DuplicateGroup>()

        candidates.forEach { (size, files) ->
            val byHash = mutableMapOf<String, MutableList<DriveItem>>()
            files.forEach { file ->
                onProgress(file.name)
                val hash = storageManager.computeSha256(file)
                if (hash.isNotBlank()) {
                    byHash.getOrPut(hash) { mutableListOf() }
                        .add(storageManager.fileToDriveItem(file, source))
                }
            }
            byHash.filterValues { it.size > 1 }.forEach { (hash, list) ->
                groups += DuplicateGroup(hash = hash, fileSize = size, files = list)
            }
        }

        return groups.sortedByDescending { it.reclaimableBytes }
    }
}
