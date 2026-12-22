package com.localdrive.app.data.model

import java.io.File

enum class StorageSource { VAULT, DEVICE }

enum class ConflictPolicy(val label: String) {
    AUTO_RENAME("Auto-rename"),
    SKIP("Skip existing"),
    OVERWRITE("Replace")
}

enum class FileCategory(val label: String) {
    ALL("All"),
    IMAGES("Images"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCUMENTS("Docs"),
    CODE("Dev"),
    ARCHIVES("Archives"),
    APKS("Apps"),
    OTHER("Other")
}

enum class SortField(val label: String) {
    NAME_ASC("Name (A-Z)"),
    NAME_DESC("Name (Z-A)"),
    DATE_DESC("Newest first"),
    DATE_ASC("Oldest first"),
    SIZE_DESC("Largest first"),
    SIZE_ASC("Smallest first"),
    TYPE("File type")
}

enum class AppTab(val label: String) {
    HOME("Home"),
    FILES("Files"),
    STARRED("Starred"),
    TRASH("Trash")
}

data class DriveItem(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val extension: String,
    val category: FileCategory,
    val source: StorageSource,
    val isStarred: Boolean = false,
    val isEncrypted: Boolean = false,
    val childCount: Int = 0,
    val tags: List<String> = emptyList()
) {
    fun toFile(): File = File(path)
}

data class StorageStats(
    val vaultUsedBytes: Long = 0L,
    val vaultFileCount: Int = 0,
    val vaultFolderCount: Int = 0,
    val deviceTotalBytes: Long = 0L,
    val deviceFreeBytes: Long = 0L,
    val categoryBreakdown: Map<FileCategory, Long> = emptyMap()
)

data class ArchiveEntryInfo(
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val compressedSize: Long,
    val isEncrypted: Boolean = false
)

data class DuplicateGroup(
    val hash: String,
    val fileSize: Long,
    val files: List<DriveItem>
) {
    val reclaimableBytes: Long
        get() = if (files.size > 1) fileSize * (files.size - 1) else 0L
}

data class ServerState(
    val isRunning: Boolean = false,
    val host: String = "127.0.0.1",
    val port: Int = 8080,
    val rootPath: String = "",
    val modeLabel: String = "Localhost Preview",
    val isWifiMode: Boolean = false
) {
    val url: String get() = "http://$host:$port"
}

enum class ViewerType {
    IMAGE,
    VIDEO,
    AUDIO,
    PDF,
    SVG,
    MARKDOWN,
    CSV,
    JSON,
    CODE,
    ARCHIVE,
    EXTERNAL_DOC,
    HEX_FALLBACK
}

object FileTypeDetector {
    private val imageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")
    private val videoExts = setOf("mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v")
    private val audioExts = setOf("mp3", "wav", "aac", "m4a", "ogg", "flac", "opus")
    private val nativeDocExts = setOf("pdf", "txt", "md", "markdown", "csv", "tsv")
    private val officeDocExts = setOf("doc", "docx", "rtf", "xls", "xlsx", "ppt", "pptx", "odt", "ods")
    private val archiveExts = setOf("zip", "7z", "tar", "gz", "gzip", "tgz")
    private val devExts = setOf(
        "html", "htm", "css", "scss", "js", "mjs", "ts", "jsx", "tsx",
        "json", "xml", "kt", "kts", "java", "py", "php", "c", "cpp", "cc", "h", "hpp",
        "sql", "yaml", "yml", "toml", "gradle", "properties", "sh", "bash",
        "go", "rs", "rb", "ini", "cfg", "config", "env", "log"
    )
    private val appExts = setOf("apk", "aab")

    fun categoryFor(ext: String): FileCategory {
        val e = ext.lowercase()
        return when {
            e in imageExts || e == "svg" -> FileCategory.IMAGES
            e in videoExts -> FileCategory.VIDEOS
            e in audioExts -> FileCategory.AUDIO
            e in archiveExts -> FileCategory.ARCHIVES
            e in appExts -> FileCategory.APKS
            e in nativeDocExts || e in officeDocExts -> FileCategory.DOCUMENTS
            e in devExts -> FileCategory.CODE
            else -> FileCategory.OTHER
        }
    }

    fun viewerFor(name: String): ViewerType {
        val lower = name.lowercase()
        if (lower.endsWith(".tar.gz") || lower.endsWith(".tgz")) return ViewerType.ARCHIVE
        val ext = lower.substringAfterLast('.', "")
        return when {
            ext == "svg" -> ViewerType.SVG
            ext in imageExts -> ViewerType.IMAGE
            ext in videoExts -> ViewerType.VIDEO
            ext in audioExts -> ViewerType.AUDIO
            ext == "pdf" -> ViewerType.PDF
            ext in setOf("md", "markdown") -> ViewerType.MARKDOWN
            ext in setOf("csv", "tsv") -> ViewerType.CSV
            ext == "json" -> ViewerType.JSON
            ext in archiveExts -> ViewerType.ARCHIVE
            ext in devExts || ext == "txt" -> ViewerType.CODE
            ext in officeDocExts -> ViewerType.EXTERNAL_DOC
            else -> ViewerType.HEX_FALLBACK
        }
    }

    fun isWebRunnable(name: String): Boolean {
        val ext = name.lowercase().substringAfterLast('.', "")
        return ext in setOf("html", "htm", "svg")
    }

    fun isEditableText(name: String): Boolean {
        val ext = name.lowercase().substringAfterLast('.', "")
        return ext in devExts || ext in setOf("txt", "md", "markdown", "csv", "tsv", "svg")
    }

    fun mimeFor(name: String): String {
        val lower = name.lowercase()
        if (lower.endsWith(".tar.gz") || lower.endsWith(".tgz")) return "application/gzip"
        return when (lower.substringAfterLast('.', "")) {
            "html", "htm" -> "text/html; charset=utf-8"
            "css", "scss" -> "text/css; charset=utf-8"
            "js", "mjs", "ts", "jsx", "tsx" -> "application/javascript; charset=utf-8"
            "json" -> "application/json; charset=utf-8"
            "xml" -> "application/xml; charset=utf-8"
            "svg" -> "image/svg+xml"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "bmp" -> "image/bmp"
            "heic", "heif" -> "image/heic"
            "pdf" -> "application/pdf"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xls" -> "application/vnd.ms-excel"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "ppt" -> "application/vnd.ms-powerpoint"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "odt" -> "application/vnd.oasis.opendocument.text"
            "ods" -> "application/vnd.oasis.opendocument.spreadsheet"
            "rtf" -> "application/rtf"
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "mov" -> "video/quicktime"
            "avi" -> "video/x-msvideo"
            "webm" -> "video/webm"
            "3gp" -> "video/3gpp"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "aac" -> "audio/aac"
            "m4a" -> "audio/mp4"
            "ogg" -> "audio/ogg"
            "flac" -> "audio/flac"
            "zip" -> "application/zip"
            "7z" -> "application/x-7z-compressed"
            "tar" -> "application/x-tar"
            "gz", "gzip" -> "application/gzip"
            "apk" -> "application/vnd.android.package-archive"
            "txt", "md", "markdown", "kt", "kts", "java", "py", "php", "c", "cpp", "h", "hpp",
            "sql", "yaml", "yml", "toml", "gradle", "properties", "sh", "bash", "log", "ini",
            "cfg", "config", "csv", "tsv" -> "text/plain; charset=utf-8"
            else -> "application/octet-stream"
        }
    }
}
