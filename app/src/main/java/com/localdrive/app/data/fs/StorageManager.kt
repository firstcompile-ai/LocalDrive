package com.localdrive.app.data.fs

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.localdrive.app.data.model.DriveItem
import com.localdrive.app.data.model.FileCategory
import com.localdrive.app.data.model.FileTypeDetector
import com.localdrive.app.data.model.StorageSource
import com.localdrive.app.data.model.StorageStats
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest

class StorageManager(private val context: Context) {
    val vaultRoot: File = File(context.filesDir, "LocalDriveVault").apply { mkdirs() }
    val trashRoot: File = File(context.filesDir, ".LocalDriveTrash").apply { mkdirs() }
    val encryptedRoot: File = File(context.filesDir, ".LocalDriveEncrypted").apply { mkdirs() }
    val deviceRoot: File = Environment.getExternalStorageDirectory()

    fun listDirectory(
        dir: File,
        source: StorageSource,
        showHidden: Boolean,
        starredPaths: Set<String>,
        tagMap: Map<String, List<String>>
    ): List<DriveItem> {
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        val children = dir.listFiles() ?: return emptyList()
        return children
            .filter { showHidden || !it.name.startsWith(".") }
            .map { file -> fileToDriveItem(file, source, starredPaths, tagMap) }
    }

    fun fileToDriveItem(
        file: File,
        source: StorageSource,
        starredPaths: Set<String> = emptySet(),
        tagMap: Map<String, List<String>> = emptyMap(),
        isEncrypted: Boolean = false
    ): DriveItem {
        val ext = if (file.isDirectory) "" else file.name.substringAfterLast('.', "")
        val count = if (file.isDirectory) {
            file.listFiles()?.count { !it.name.startsWith(".") } ?: 0
        } else 0
        return DriveItem(
            path = file.absolutePath,
            name = file.name,
            isDirectory = file.isDirectory,
            sizeBytes = if (file.isDirectory) 0L else file.length(),
            lastModified = file.lastModified(),
            extension = ext,
            category = if (file.isDirectory) FileCategory.ALL else FileTypeDetector.categoryFor(ext),
            source = source,
            isStarred = file.absolutePath in starredPaths,
            isEncrypted = isEncrypted,
            childCount = count,
            tags = tagMap[file.absolutePath].orEmpty()
        )
    }

    fun computeVaultStats(): StorageStats {
        var total = 0L
        var files = 0
        var folders = 0
        val breakdown = mutableMapOf<FileCategory, Long>()

        vaultRoot.walkTopDown().forEach { f ->
            if (f == vaultRoot) return@forEach
            if (f.isDirectory) {
                folders++
            } else {
                files++
                val sz = f.length()
                total += sz
                val cat = FileTypeDetector.categoryFor(f.name.substringAfterLast('.', ""))
                breakdown[cat] = (breakdown[cat] ?: 0L) + sz
            }
        }

        val statFs = try {
            StatFs(deviceRoot.absolutePath)
        } catch (_: Exception) {
            StatFs(context.filesDir.absolutePath)
        }
        return StorageStats(
            vaultUsedBytes = total,
            vaultFileCount = files,
            vaultFolderCount = folders,
            deviceTotalBytes = statFs.totalBytes,
            deviceFreeBytes = statFs.availableBytes,
            categoryBreakdown = breakdown
        )
    }

    fun createFolder(parent: File, name: String): Result<File> = runCatching {
        val sanitized = sanitizeName(name)
        require(sanitized.isNotBlank()) { "Invalid folder name" }
        val target = File(parent, sanitized)
        if (target.exists()) error("Folder already exists")
        check(target.mkdirs()) { "Unable to create folder" }
        target
    }

    fun createFile(parent: File, name: String, content: String): Result<File> = runCatching {
        val sanitized = sanitizeName(name)
        require(sanitized.isNotBlank()) { "Invalid file name" }
        val target = uniqueFile(parent, sanitized)
        target.writeText(content, Charsets.UTF_8)
        target
    }

    fun rename(file: File, newName: String): Result<File> = runCatching {
        val sanitized = sanitizeName(newName)
        require(sanitized.isNotBlank()) { "Invalid name" }
        val target = File(file.parentFile, sanitized)
        if (target.exists()) error("A file or folder with that name already exists")
        check(file.renameTo(target)) { "Rename failed" }
        target
    }

    fun copyItem(src: File, destDir: File): Result<File> = runCatching {
        destDir.mkdirs()
        val dest = uniqueFile(destDir, src.name)
        if (src.isDirectory) {
            src.copyRecursively(dest, overwrite = false)
        } else {
            src.copyTo(dest, overwrite = false)
        }
        dest
    }

    fun moveItem(src: File, destDir: File): Result<File> = runCatching {
        destDir.mkdirs()
        val dest = uniqueFile(destDir, src.name)
        if (!src.renameTo(dest)) {
            if (src.isDirectory) {
                src.copyRecursively(dest, overwrite = true)
                src.deleteRecursively()
            } else {
                src.copyTo(dest, overwrite = true)
                src.delete()
            }
        }
        dest
    }

    fun duplicateItem(src: File): Result<File> = runCatching {
        val parent = src.parentFile ?: vaultRoot
        copyItem(src, parent).getOrThrow()
    }

    fun moveToTrash(src: File): Result<File> = runCatching {
        trashRoot.mkdirs()
        val trashName = "${System.currentTimeMillis()}_${src.name}"
        val target = File(trashRoot, trashName)
        if (!src.renameTo(target)) {
            if (src.isDirectory) {
                src.copyRecursively(target, overwrite = true)
                src.deleteRecursively()
            } else {
                src.copyTo(target, overwrite = true)
                src.delete()
            }
        }
        target
    }

    fun restoreFromTrash(trashFile: File, originalPath: String): Result<File> = runCatching {
        val original = File(originalPath)
        val parent = original.parentFile ?: vaultRoot
        parent.mkdirs()
        val dest = uniqueFile(parent, original.name)
        if (!trashFile.renameTo(dest)) {
            if (trashFile.isDirectory) {
                trashFile.copyRecursively(dest, overwrite = true)
                trashFile.deleteRecursively()
            } else {
                trashFile.copyTo(dest, overwrite = true)
                trashFile.delete()
            }
        }
        dest
    }

    fun deletePermanently(file: File): Boolean {
        return if (file.isDirectory) file.deleteRecursively() else file.delete()
    }

    fun importFromUri(uri: Uri, destDir: File): Result<File> = runCatching {
        destDir.mkdirs()
        val name = queryDisplayName(uri) ?: "imported_${System.currentTimeMillis()}"
        val dest = uniqueFile(destDir, sanitizeName(name))
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output -> input.copyTo(output) }
        } ?: error("Cannot read selected file")
        dest
    }

    fun computeSha256(file: File): String {
        if (!file.exists() || file.isDirectory) return ""
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(16 * 1024)
            var read = input.read(buf)
            while (read > 0) {
                md.update(buf, 0, read)
                read = input.read(buf)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun uniqueFile(parent: File, name: String): File {
        var candidate = File(parent, name)
        if (!candidate.exists()) return candidate
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 1
        while (candidate.exists()) {
            candidate = File(parent, "${base} ($i)$ext")
            i++
        }
        return candidate
    }

    private fun queryDisplayName(uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }

    private fun sanitizeName(raw: String): String {
        return raw.trim().replace(Regex("[\\/:*?\"<>|]"), "_")
    }

    fun importFolderTree(treeUri: Uri, destParent: File): Result<Int> = runCatching {
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: error("Unable to open selected folder")
        val folderName = sanitizeName(rootDoc.name ?: "ImportedFolder")
        val targetRoot = uniqueFile(destParent, folderName).apply { mkdirs() }
        copyDocumentTree(rootDoc, targetRoot)
    }

    private fun copyDocumentTree(docDir: DocumentFile, destDir: File): Int {
        var count = 0
        destDir.mkdirs()
        docDir.listFiles().forEach { child ->
            val childName = sanitizeName(child.name ?: return@forEach)
            if (child.isDirectory) {
                count += copyDocumentTree(child, File(destDir, childName))
            } else if (child.isFile) {
                val out = uniqueFile(destDir, childName)
                context.contentResolver.openInputStream(child.uri)?.use { input ->
                    FileOutputStream(out).use { output -> input.copyTo(output, 16 * 1024) }
                    count++
                }
            }
        }
        return count
    }
}
