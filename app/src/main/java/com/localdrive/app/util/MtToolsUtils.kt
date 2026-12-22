package com.localdrive.app.util

import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.zip.CRC32

data class MultiHashResult(
    val md5: String = "",
    val sha1: String = "",
    val sha256: String = "",
    val crc32: String = ""
)

object HashUtils {
    fun computeAll(file: File): MultiHashResult {
        if (!file.exists() || !file.isFile) return MultiHashResult()
        val md5 = MessageDigest.getInstance("MD5")
        val sha1 = MessageDigest.getInstance("SHA-1")
        val sha256 = MessageDigest.getInstance("SHA-256")
        val crc = CRC32()
        FileInputStream(file).use { fis ->
            val buf = ByteArray(16 * 1024)
            var n = fis.read(buf)
            while (n > 0) {
                md5.update(buf, 0, n)
                sha1.update(buf, 0, n)
                sha256.update(buf, 0, n)
                crc.update(buf, 0, n)
                n = fis.read(buf)
            }
        }
        return MultiHashResult(
            md5 = md5.digest().toHex(),
            sha1 = sha1.digest().toHex(),
            sha256 = sha256.digest().toHex(),
            crc32 = "%08x".format(crc.value)
        )
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}

object PermissionsUtils {
    fun rwxOf(file: File): String {
        val d = if (file.isDirectory) "d" else "-"
        val r = if (file.canRead()) "r" else "-"
        val w = if (file.canWrite()) "w" else "-"
        val x = if (file.canExecute()) "x" else "-"
        return "$d$r$w$x"
    }

    fun applyBasic(file: File, readable: Boolean, writable: Boolean, executable: Boolean): Boolean {
        return runCatching {
            file.setReadable(readable, false)
            file.setWritable(writable, false)
            file.setExecutable(executable, false)
            true
        }.getOrDefault(false)
    }
}

enum class DiffLineKind { SAME, ADDED, REMOVED }
data class DiffLine(val kind: DiffLineKind, val lineNumber: Int, val text: String)

object DiffUtils {
    fun computeLineDiff(left: List<String>, right: List<String>): List<DiffLine> {
        val out = mutableListOf<DiffLine>()
        val max = maxOf(left.size, right.size)
        for (i in 0 until max) {
            val l = left.getOrNull(i)
            val r = right.getOrNull(i)
            when {
                l == r && l != null -> out += DiffLine(DiffLineKind.SAME, i + 1, l)
                else -> {
                    if (l != null) out += DiffLine(DiffLineKind.REMOVED, i + 1, l)
                    if (r != null) out += DiffLine(DiffLineKind.ADDED, i + 1, r)
                }
            }
        }
        return out
    }
}
