package com.localdrive.app.data.fs

import com.localdrive.app.data.model.ArchiveEntryInfo
import com.localdrive.app.data.model.ConflictPolicy
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.GZIPInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ArchiveManager {

    fun isSupportedArchive(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".zip") ||
            lower.endsWith(".tar") ||
            lower.endsWith(".gz") ||
            lower.endsWith(".gzip") ||
            lower.endsWith(".tgz")
    }

    fun isSevenZip(name: String): Boolean = name.lowercase().endsWith(".7z")

    /**
     * Checks local ZIP file headers (PK\x03\x04) for General Purpose Bit Flag bit 0 (encrypted entry).
     */
    fun hasEncryptedZipEntries(archive: File): Boolean {
        if (!archive.exists() || !archive.isFile) return false
        return runCatching {
            FileInputStream(archive).use { fis ->
                val header = ByteArray(30)
                if (fis.read(header) < 30) return false
                val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
                val sig = bb.getInt(0)
                if (sig != 0x04034b50) return false
                val gpFlag = bb.getShort(6).toInt() and 0xFFFF
                (gpFlag and 0x0001) != 0
            }
        }.getOrDefault(false)
    }

    fun listEntries(archive: File): Result<List<ArchiveEntryInfo>> = runCatching {
        if (!archive.exists() || !archive.isFile) error("Archive file not found")
        if (archive.length() == 0L) error("Archive file is empty or corrupted")
        val lower = archive.name.lowercase()
        when {
            lower.endsWith(".7z") -> error("7Z archives can be stored, renamed, shared, or opened with an external archive app. Native extraction currently supports ZIP, TAR, GZIP, and TGZ.")
            lower.endsWith(".zip") -> {
                if (hasEncryptedZipEntries(archive)) {
                    error("Password-protected ZIP archives are not currently supported.")
                }
                listZip(archive)
            }
            lower.endsWith(".tar.gz") || lower.endsWith(".tgz") ->
                GZIPInputStream(BufferedInputStream(FileInputStream(archive))).use { listTar(it) }
            lower.endsWith(".tar") ->
                BufferedInputStream(FileInputStream(archive)).use { listTar(it) }
            lower.endsWith(".gz") || lower.endsWith(".gzip") -> {
                val outName = archive.name.removeSuffix(".gzip").removeSuffix(".gz")
                listOf(ArchiveEntryInfo(outName, false, archive.length(), archive.length()))
            }
            else -> error("Unsupported archive format")
        }
    }

    fun extract(
        archive: File,
        destDir: File,
        selectedEntries: Set<String>? = null,
        conflictPolicy: ConflictPolicy = ConflictPolicy.AUTO_RENAME,
        onProgress: (Float, String, Int) -> Unit = { _, _, _ -> },
        isCancelled: () -> Boolean = { false }
    ): Result<Int> = runCatching {
        if (!archive.exists() || !archive.isFile) error("Archive file not found")
        if (archive.length() == 0L) error("Archive file is empty or corrupted")
        destDir.mkdirs()
        val lower = archive.name.lowercase()
        when {
            lower.endsWith(".7z") -> error("7Z extraction is not natively supported yet. Use Open With to extract externally.")
            lower.endsWith(".zip") -> {
                if (hasEncryptedZipEntries(archive)) {
                    error("Password-protected ZIP files are not supported.")
                }
                extractZip(archive, destDir, selectedEntries, conflictPolicy, onProgress, isCancelled)
            }
            lower.endsWith(".tar.gz") || lower.endsWith(".tgz") ->
                GZIPInputStream(BufferedInputStream(FileInputStream(archive))).use {
                    extractTar(it, destDir, selectedEntries, conflictPolicy, onProgress, isCancelled)
                }
            lower.endsWith(".tar") ->
                BufferedInputStream(FileInputStream(archive)).use {
                    extractTar(it, destDir, selectedEntries, conflictPolicy, onProgress, isCancelled)
                }
            lower.endsWith(".gz") || lower.endsWith(".gzip") -> {
                val outName = archive.name.removeSuffix(".gzip").removeSuffix(".gz")
                val baseTarget = safeResolve(destDir, outName)
                val target = resolveConflict(baseTarget, conflictPolicy)
                if (target == null) {
                    onProgress(1f, "Skipped existing file", 0)
                    return@runCatching 0
                }
                onProgress(0.35f, target.name, 0)
                GZIPInputStream(BufferedInputStream(FileInputStream(archive))).use { gzi ->
                    FileOutputStream(target).use { fos -> gzi.copyTo(fos, 16 * 1024) }
                }
                onProgress(1f, target.name, 1)
                1
            }
            else -> error("Unsupported archive format")
        }
    }

    fun compressToZip(
        sources: List<File>,
        outputZip: File,
        onProgress: (Float, String) -> Unit = { _, _ -> },
        isCancelled: () -> Boolean = { false }
    ): Result<File> = runCatching {
        outputZip.parentFile?.mkdirs()
        val allFiles = mutableListOf<Pair<File, String>>()
        sources.forEach { src ->
            if (src.isDirectory) {
                src.walkTopDown().filter { it.isFile }.forEach { f ->
                    val rel = src.name + "/" + f.relativeTo(src).path.replace(File.separatorChar, '/')
                    allFiles += f to rel
                }
            } else if (src.isFile) {
                allFiles += src to src.name
            }
        }
        val total = allFiles.size.coerceAtLeast(1)
        ZipOutputStream(FileOutputStream(outputZip)).use { zos ->
            allFiles.forEachIndexed { idx, (file, entryName) ->
                if (isCancelled()) error("Compression cancelled")
                onProgress((idx + 1).toFloat() / total, entryName)
                zos.putNextEntry(ZipEntry(entryName))
                FileInputStream(file).use { fis -> fis.copyTo(zos, 16 * 1024) }
                zos.closeEntry()
            }
        }
        outputZip
    }

    private fun listZip(archive: File): List<ArchiveEntryInfo> {
        val result = mutableListOf<ArchiveEntryInfo>()
        try {
            ZipFile(archive).use { zf ->
                val entries = zf.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    result += ArchiveEntryInfo(
                        name = entry.name.replace('\\', '/'),
                        isDirectory = entry.isDirectory,
                        size = entry.size.coerceAtLeast(0L),
                        compressedSize = entry.compressedSize.coerceAtLeast(0L),
                        isEncrypted = false
                    )
                }
            }
        } catch (ze: ZipException) {
            throw ZipException("Corrupted ZIP archive: ${ze.message ?: "invalid format"}")
        }
        return result.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
    }

    private fun extractZip(
        archive: File,
        destDir: File,
        selectedEntries: Set<String>?,
        conflictPolicy: ConflictPolicy,
        onProgress: (Float, String, Int) -> Unit,
        isCancelled: () -> Boolean
    ): Int {
        var count = 0
        try {
            ZipFile(archive).use { zf ->
                val all = zf.entries().toList()
                val targets = all.filter { entry ->
                    val norm = entry.name.replace('\\', '/')
                    matchesSelection(norm, selectedEntries)
                }
                val total = targets.size.coerceAtLeast(1)
                targets.forEachIndexed { idx, entry ->
                    if (isCancelled()) error("Extraction cancelled")
                    val norm = entry.name.replace('\\', '/')
                    val rawOut = safeResolve(destDir, norm)
                    if (entry.isDirectory) {
                        rawOut.mkdirs()
                    } else {
                        rawOut.parentFile?.mkdirs()
                        val target = resolveConflict(rawOut, conflictPolicy)
                        if (target != null) {
                            zf.getInputStream(entry).use { input ->
                                FileOutputStream(target).use { output ->
                                    input.copyTo(output, 16 * 1024)
                                }
                            }
                            count++
                        }
                    }
                    onProgress((idx + 1).toFloat() / total, norm, count)
                }
            }
        } catch (ze: ZipException) {
            val msg = ze.message.orEmpty()
            if (msg.contains("encrypted", ignoreCase = true)) {
                error("Password-protected ZIP files are not supported.")
            }
            error("Corrupted ZIP archive: ${msg.ifEmpty { "unable to read entries" }}")
        }
        onProgress(1f, "Completed", count)
        return count
    }

    private fun listTar(input: InputStream): List<ArchiveEntryInfo> {
        val result = mutableListOf<ArchiveEntryInfo>()
        val header = ByteArray(512)
        while (readFully(input, header) == 512) {
            if (header.all { it == 0.toByte() }) break
            val name = readTarString(header, 0, 100)
            if (name.isEmpty()) break
            val size = readTarOctal(header, 124, 12)
            val typeFlag = header[156].toInt().toChar()
            val isDir = typeFlag == '5' || name.endsWith("/")
            result += ArchiveEntryInfo(name.replace('\\', '/'), isDir, size, size)
            val skip = ((size + 511L) / 512L) * 512L
            skipFully(input, skip)
        }
        return result.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
    }

    private fun extractTar(
        input: InputStream,
        destDir: File,
        selectedEntries: Set<String>?,
        conflictPolicy: ConflictPolicy,
        onProgress: (Float, String, Int) -> Unit,
        isCancelled: () -> Boolean
    ): Int {
        var count = 0
        val header = ByteArray(512)
        val buffer = ByteArray(16 * 1024)
        while (readFully(input, header) == 512) {
            if (isCancelled()) error("Extraction cancelled")
            if (header.all { it == 0.toByte() }) break
            val name = readTarString(header, 0, 100).replace('\\', '/')
            if (name.isEmpty()) break
            val size = readTarOctal(header, 124, 12)
            val typeFlag = header[156].toInt().toChar()
            val isDir = typeFlag == '5' || name.endsWith("/")
            val paddedSkip = (((size + 511L) / 512L) * 512L) - size

            if (matchesSelection(name, selectedEntries)) {
                val rawOut = safeResolve(destDir, name)
                if (isDir) {
                    rawOut.mkdirs()
                } else {
                    rawOut.parentFile?.mkdirs()
                    val target = resolveConflict(rawOut, conflictPolicy)
                    if (target != null) {
                        FileOutputStream(target).use { fos ->
                            var remaining = size
                            while (remaining > 0) {
                                val toRead = minOf(remaining, buffer.size.toLong()).toInt()
                                val n = input.read(buffer, 0, toRead)
                                if (n <= 0) break
                                fos.write(buffer, 0, n)
                                remaining -= n
                            }
                        }
                        count++
                        onProgress(0.6f, name, count)
                    } else {
                        skipFully(input, size)
                    }
                }
                skipFully(input, paddedSkip)
            } else {
                skipFully(input, size + paddedSkip)
            }
        }
        onProgress(1f, "Completed", count)
        return count
    }

    private fun matchesSelection(entryName: String, selectedEntries: Set<String>?): Boolean {
        if (selectedEntries == null) return true
        return selectedEntries.any { sel ->
            entryName == sel || (sel.endsWith("/") && entryName.startsWith(sel))
        }
    }

    private fun resolveConflict(target: File, policy: ConflictPolicy): File? {
        if (!target.exists()) return target
        return when (policy) {
            ConflictPolicy.OVERWRITE -> target
            ConflictPolicy.SKIP -> null
            ConflictPolicy.AUTO_RENAME -> {
                val parent = target.parentFile ?: return target
                val name = target.name
                val dot = name.lastIndexOf('.')
                val base = if (dot > 0) name.substring(0, dot) else name
                val ext = if (dot > 0) name.substring(dot) else ""
                var i = 1
                var candidate = File(parent, "${base} ($i)$ext")
                while (candidate.exists()) {
                    i++
                    candidate = File(parent, "${base} ($i)$ext")
                }
                candidate
            }
        }
    }

    private fun safeResolve(destDir: File, entryName: String): File {
        if (entryName.contains(' ')) {
            throw SecurityException("Blocked invalid archive path")
        }
        val canonicalDest = destDir.canonicalPath
        val outFile = File(destDir, entryName)
        val canonicalOut = outFile.canonicalPath
        if (!canonicalOut.startsWith(canonicalDest + File.separator) && canonicalOut != canonicalDest) {
            throw SecurityException("Blocked unsafe path traversal (Zip-Slip): $entryName")
        }
        return outFile
    }

    private fun readFully(input: InputStream, buf: ByteArray): Int {
        var total = 0
        while (total < buf.size) {
            val n = input.read(buf, total, buf.size - total)
            if (n <= 0) break
            total += n
        }
        return total
    }

    private fun skipFully(input: InputStream, bytes: Long) {
        var left = bytes
        while (left > 0) {
            val skipped = input.skip(left)
            if (skipped <= 0) {
                if (input.read() == -1) break
                left--
            } else {
                left -= skipped
            }
        }
    }

    private fun readTarString(header: ByteArray, offset: Int, len: Int): String {
        val end = (offset until offset + len).firstOrNull { header[it] == 0.toByte() } ?: (offset + len)
        return String(header, offset, end - offset, Charsets.UTF_8).trim()
    }

    private fun readTarOctal(header: ByteArray, offset: Int, len: Int): Long {
        val s = readTarString(header, offset, len).trim()
        return if (s.isEmpty()) 0L else s.toLongOrNull(8) ?: 0L
    }

    fun readZipEntryText(archive: File, entryName: String): Result<String> = runCatching {
        if (!archive.name.lowercase().endsWith(".zip")) error("Only ZIP archives support in-place viewing")
        if (hasEncryptedZipEntries(archive)) error("Password-protected ZIP files are not supported")
        ZipFile(archive).use { zf ->
            val entry = zf.getEntry(entryName) ?: error("Entry not found: $entryName")
            if (entry.size > 5 * 1024 * 1024) error("File too large for in-place text editor (>5 MB). Extract it first.")
            zf.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }
    }

    fun updateZipEntryText(archive: File, entryName: String, newContent: String): Result<Unit> = runCatching {
        if (!archive.name.lowercase().endsWith(".zip")) error("Only ZIP archives support in-place editing")
        if (hasEncryptedZipEntries(archive)) error("Password-protected ZIP files are not supported")
        val tempZip = File(archive.parentFile ?: archive.absoluteFile.parentFile, ".tmp_${System.currentTimeMillis()}_${archive.name}")
        try {
            var replaced = false
            ZipFile(archive).use { zf ->
                ZipOutputStream(FileOutputStream(tempZip)).use { zos ->
                    val entries = zf.entries()
                    while (entries.hasMoreElements()) {
                        val entry = entries.nextElement()
                        val newEntry = ZipEntry(entry.name)
                        zos.putNextEntry(newEntry)
                        if (entry.name == entryName) {
                            zos.write(newContent.toByteArray(Charsets.UTF_8))
                            replaced = true
                        } else if (!entry.isDirectory) {
                            zf.getInputStream(entry).use { it.copyTo(zos, 16 * 1024) }
                        }
                        zos.closeEntry()
                    }
                    if (!replaced) {
                        zos.putNextEntry(ZipEntry(entryName))
                        zos.write(newContent.toByteArray(Charsets.UTF_8))
                        zos.closeEntry()
                    }
                }
            }
            if (!archive.delete()) error("Could not replace original ZIP")
            if (!tempZip.renameTo(archive)) {
                tempZip.copyTo(archive, overwrite = true)
                tempZip.delete()
            }
        } catch (e: Exception) {
            tempZip.delete()
            throw e
        }
    }

    fun deleteZipEntry(archive: File, entryName: String): Result<Unit> = runCatching {
        if (!archive.name.lowercase().endsWith(".zip")) error("Only ZIP archives support deleting entries")
        if (hasEncryptedZipEntries(archive)) error("Password-protected ZIP files are not supported")
        val tempZip = File(archive.parentFile ?: archive.absoluteFile.parentFile, ".tmp_${System.currentTimeMillis()}_${archive.name}")
        try {
            ZipFile(archive).use { zf ->
                ZipOutputStream(FileOutputStream(tempZip)).use { zos ->
                    val entries = zf.entries()
                    while (entries.hasMoreElements()) {
                        val entry = entries.nextElement()
                        if (entry.name == entryName || (entryName.endsWith("/") && entry.name.startsWith(entryName))) continue
                        zos.putNextEntry(ZipEntry(entry.name))
                        if (!entry.isDirectory) {
                            zf.getInputStream(entry).use { it.copyTo(zos, 16 * 1024) }
                        }
                        zos.closeEntry()
                    }
                }
            }
            if (!archive.delete()) error("Could not update original ZIP")
            if (!tempZip.renameTo(archive)) {
                tempZip.copyTo(archive, overwrite = true)
                tempZip.delete()
            }
        } catch (e: Exception) {
            tempZip.delete()
            throw e
        }
    }
}
