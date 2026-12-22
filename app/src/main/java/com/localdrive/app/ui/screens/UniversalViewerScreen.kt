package com.localdrive.app.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.localdrive.app.R
import androidx.compose.foundation.isSystemInDarkTheme
import com.localdrive.app.data.fs.ArchiveManager
import com.localdrive.app.data.model.ArchiveEntryInfo
import com.localdrive.app.ui.editor.CodeSyntaxTransformation
import com.localdrive.app.data.model.ConflictPolicy
import com.localdrive.app.data.model.FileTypeDetector
import com.localdrive.app.data.model.ViewerType
import com.localdrive.app.ui.components.EmptyStateView
import com.localdrive.app.ui.components.FileListShimmer
import com.localdrive.app.ui.components.SvgIcon
import com.localdrive.app.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UniversalViewerScreen(
    file: File,
    onClose: () -> Unit,
    onRunLocalhost: (File) -> Unit,
    onExtractArchive: (File, File, Set<String>?, ConflictPolicy) -> Unit,
    listArchiveEntries: suspend (File) -> Result<List<ArchiveEntryInfo>>,
    onSaved: (String) -> Unit
) {
    val context = LocalContext.current
    val viewerType = remember(file.absolutePath) { FileTypeDetector.viewerFor(file.name) }
    val isWeb = remember(file.name) { FileTypeDetector.isWebRunnable(file.name) }
    var forceEditor by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        SvgIcon(R.drawable.ic_back)
                    }
                },
                title = {
                    Column {
                        Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${FormatUtils.formatSize(file.length())} · ${file.extension.uppercase().ifEmpty { "FILE" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (isWeb) {
                        IconButton(onClick = { onRunLocalhost(file) }) {
                            SvgIcon(R.drawable.ic_globe, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (viewerType in setOf(ViewerType.SVG, ViewerType.MARKDOWN, ViewerType.JSON, ViewerType.CSV)) {
                        IconButton(onClick = { forceEditor = !forceEditor }) {
                            SvgIcon(if (forceEditor) R.drawable.ic_play else R.drawable.ic_code)
                        }
                    }
                    IconButton(onClick = { FormatUtils.shareFile(context, file) }) {
                        SvgIcon(R.drawable.ic_share)
                    }
                    IconButton(onClick = { FormatUtils.openExternal(context, file) }) {
                        SvgIcon(R.drawable.ic_open_external)
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when {
                forceEditor -> CodeEditorView(file, onRunLocalhost, onSaved)
                viewerType == ViewerType.IMAGE -> ImageZoomViewer(file)
                viewerType == ViewerType.VIDEO || viewerType == ViewerType.AUDIO -> Media3PlayerViewer(file)
                viewerType == ViewerType.PDF -> PdfViewer(file)
                viewerType == ViewerType.SVG -> SvgWebViewer(file)
                viewerType == ViewerType.MARKDOWN -> MarkdownWebViewer(file)
                viewerType == ViewerType.CSV -> CsvTableViewer(file)
                viewerType == ViewerType.JSON -> JsonPrettyViewer(file)
                viewerType == ViewerType.ARCHIVE -> ArchiveBrowserViewer(file, listArchiveEntries, onExtractArchive)
                viewerType == ViewerType.CODE -> CodeEditorView(file, onRunLocalhost, onSaved)
                viewerType == ViewerType.EXTERNAL_DOC -> ExternalDocViewer(file)
                else -> HexMetadataViewer(file)
            }
        }
    }
}

@Composable
private fun ImageZoomViewer(file: File) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var rotation by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 5f)
                    if (scale > 1f) {
                        offsetX += pan.x
                        offsetY += pan.y
                    } else {
                        offsetX = 0f
                        offsetY = 0f
                    }
                }
            }
    ) {
        AsyncImage(
            model = file,
            contentDescription = file.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offsetX,
                    translationY = offsetY,
                    rotationZ = rotation
                )
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { scale = (scale - 0.5f).coerceAtLeast(1f) }) {
                SvgIcon(R.drawable.ic_zoom_out, tint = Color.White)
            }
            IconButton(onClick = { scale = (scale + 0.5f).coerceAtMost(5f) }) {
                SvgIcon(R.drawable.ic_zoom_in, tint = Color.White)
            }
            IconButton(onClick = { rotation = (rotation + 90f) % 360f }) {
                SvgIcon(R.drawable.ic_rotate, tint = Color.White)
            }
        }
    }
}

@Composable
private fun Media3PlayerViewer(file: File) {
    val context = LocalContext.current
    val exoPlayer = remember(file.absolutePath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }
    Box(modifier = Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun PdfViewer(file: File) {
    var pageIndex by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(0) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(file.absolutePath, pageIndex) {
        withContext(Dispatchers.IO) {
            runCatching {
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                pfd.use { fd ->
                    PdfRenderer(fd).use { renderer ->
                        pageCount = renderer.pageCount
                        if (renderer.pageCount > 0) {
                            val safeIndex = pageIndex.coerceIn(0, renderer.pageCount - 1)
                            renderer.openPage(safeIndex).use { page ->
                                val bmp = Bitmap.createBitmap(
                                    (page.width * 2).coerceAtMost(1800),
                                    (page.height * 2).coerceAtMost(2400),
                                    Bitmap.Config.ARGB_8888
                                )
                                bmp.eraseColor(android.graphics.Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bitmap = bmp
                            }
                        }
                    }
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            val bmp = bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "PDF Page ${pageIndex + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(12.dp)
                )
            } else {
                Text("Rendering PDF page...")
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(enabled = pageIndex > 0, onClick = { pageIndex-- }) { Text("Prev") }
            Text("Page ${if (pageCount == 0) 0 else pageIndex + 1} / $pageCount")
            OutlinedButton(enabled = pageIndex < pageCount - 1, onClick = { pageIndex++ }) { Text("Next") }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SvgWebViewer(file: File) {
    val content = remember(file.absolutePath) { runCatching { file.readText() }.getOrDefault("") }
    val html = "<!doctype html><html><body style='margin:0;display:flex;align-items:center;justify-content:center;min-height:100vh;background:#f8f9fa;'>$content</body></html>"
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = false
                loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun MarkdownWebViewer(file: File) {
    val md = remember(file.absolutePath) { runCatching { file.readText() }.getOrDefault("") }
    val htmlBody = remember(md) {
        md.lines().joinToString("\n") { line ->
            val esc = line.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            when {
                esc.startsWith("### ") -> "<h3>${esc.removePrefix("### ")}</h3>"
                esc.startsWith("## ") -> "<h2>${esc.removePrefix("## ")}</h2>"
                esc.startsWith("# ") -> "<h1>${esc.removePrefix("# ")}</h1>"
                esc.startsWith("- ") -> "<li>${esc.removePrefix("- ")}</li>"
                esc.isBlank() -> "<br>"
                else -> "<p>$esc</p>"
            }
        }
    }
    val html = "<!doctype html><html><head><style>body{font-family:system-ui;padding:20px;line-height:1.55;color:#1f2937;}h1,h2,h3{color:#0f172a;}</style></head><body>$htmlBody</body></html>"
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply { loadDataWithBaseURL(null, html, "text/html", "UTF-8", null) }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun CsvTableViewer(file: File) {
    val rows = remember(file.absolutePath) {
        val delim = if (file.extension.lowercase() == "tsv") '\t' else ','
        runCatching { file.readLines().take(200).map { it.split(delim) } }.getOrDefault(emptyList())
    }
    Column(modifier = Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).verticalScroll(rememberScrollState()).padding(12.dp)) {
        rows.forEachIndexed { idx, cols ->
            Row(
                modifier = Modifier
                    .background(if (idx == 0) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .padding(vertical = 8.dp)
            ) {
                cols.forEach { cell ->
                    Text(
                        text = cell.trim(),
                        modifier = Modifier.width(130.dp).padding(horizontal = 8.dp),
                        fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun JsonPrettyViewer(file: File) {
    val pretty = remember(file.absolutePath) {
        val raw = runCatching { file.readText() }.getOrDefault("")
        runCatching { JSONObject(raw).toString(2) }
            .recoverCatching { JSONArray(raw).toString(2) }
            .getOrDefault(raw)
    }
    Text(
        text = pretty,
        fontFamily = FontFamily.Monospace,
        fontSize = 13.sp,
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()).padding(16.dp)
    )
}

@Composable
private fun ArchiveBrowserViewer(
    file: File,
    listArchiveEntries: suspend (File) -> Result<List<ArchiveEntryInfo>>,
    onExtractArchive: (File, File, Set<String>?, ConflictPolicy) -> Unit
) {
    var entries by remember { mutableStateOf<List<ArchiveEntryInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var currentPrefix by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var conflictPolicy by remember { mutableStateOf(ConflictPolicy.AUTO_RENAME) }
    var destSubfolder by remember { mutableStateOf(file.nameWithoutExtension) }
    var showDestDialog by remember { mutableStateOf(false) }
    var showArchiveInfo by remember { mutableStateOf(false) }

    LaunchedEffect(file.absolutePath) {
        loading = true
        val res = listArchiveEntries(file)
        res.onSuccess { entries = it }.onFailure { error = it.message }
        loading = false
    }

    // Build visible entries for currentPrefix (nested folder navigation!)
    val visibleChildren = remember(entries, currentPrefix) {
        val folders = mutableMapOf<String, ArchiveEntryInfo>()
        val files = mutableListOf<ArchiveEntryInfo>()
        entries.forEach { entry ->
            val norm = entry.name.trimStart('/')
            if (!norm.startsWith(currentPrefix)) return@forEach
            val remainder = norm.removePrefix(currentPrefix)
            if (remainder.isEmpty()) return@forEach
            val slash = remainder.indexOf('/')
            if (slash >= 0) {
                val folderName = remainder.substring(0, slash)
                val fullPrefix = "$currentPrefix$folderName/"
                folders.putIfAbsent(
                    fullPrefix,
                    ArchiveEntryInfo(name = fullPrefix, isDirectory = true, size = 0L, compressedSize = 0L)
                )
            } else {
                files += entry
            }
        }
        (folders.values.sortedBy { it.name.lowercase() }) + files.sortedBy { it.name.lowercase() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Conflict Policy & Extract Controls
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val dest = file.parentFile ?: file
                        onExtractArchive(file, dest, null, conflictPolicy)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Extract Here", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        val dest = File(file.parentFile, file.nameWithoutExtension)
                        onExtractArchive(file, dest, null, conflictPolicy)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("New Folder", maxLines = 1)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { showDestDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Choose Dest", maxLines = 1)
                }
                Button(
                    enabled = selected.isNotEmpty(),
                    onClick = {
                        val dest = if (destSubfolder.isBlank()) (file.parentFile ?: file)
                        else File(file.parentFile, destSubfolder.trim())
                        onExtractArchive(file, dest, selected, conflictPolicy)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (selected.isEmpty()) "Extract Selected" else "Extract (${selected.size})", maxLines = 1)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                ConflictPolicy.entries.forEach { policy ->
                    FilterChip(
                        selected = conflictPolicy == policy,
                        onClick = { conflictPolicy = policy },
                        label = { Text(policy.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "Info",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clickable { showArchiveInfo = true }.padding(4.dp)
                )
            }
            // Breadcrumbs inside archive
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Root",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.clickable { currentPrefix = "" }
                )
                if (currentPrefix.isNotEmpty()) {
                    val parts = currentPrefix.trim('/').split('/')
                    var acc = ""
                    parts.forEach { part ->
                        acc += "$part/"
                        val targetAcc = acc
                        Text(" / ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            part,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.clickable { currentPrefix = targetAcc }
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    "(${entries.count { !it.isDirectory }} files)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        when {
            loading -> FileListShimmer()
            error != null -> EmptyStateView(R.drawable.ic_illus_empty_folder, "Cannot open archive", error ?: "Archive error")
            visibleChildren.isEmpty() -> EmptyStateView(R.drawable.ic_illus_empty_folder, "Folder is empty", "No entries at this level.")
            else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(visibleChildren, key = { it.name }) { entry ->
                    val displayName = entry.name.removePrefix(currentPrefix).trimEnd('/')
                    val isChecked = entry.name in selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (entry.isDirectory) {
                                    currentPrefix = entry.name
                                } else {
                                    selected = if (isChecked) selected - entry.name else selected + entry.name
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                selected = if (checked) selected + entry.name else selected - entry.name
                            }
                        )
                        Icon(
                            imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.InsertDriveFile,
                            contentDescription = null,
                            tint = if (entry.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (entry.isDirectory) "Folder" else FormatUtils.formatSize(entry.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                }
            }
        }
    }


    if (showArchiveInfo) {
        val totalFiles = entries.count { !it.isDirectory }
        val totalFolders = entries.count { it.isDirectory }
        val uncompressed = entries.sumOf { it.size.coerceAtLeast(0L) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showArchiveInfo = false },
            title = { Text("Archive Information") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Name: ${file.name}", style = MaterialTheme.typography.bodyMedium)
                    Text("Format: ${file.extension.uppercase().ifEmpty { "ARCHIVE" }}", style = MaterialTheme.typography.bodyMedium)
                    Text("Compressed Size: ${FormatUtils.formatSize(file.length())}", style = MaterialTheme.typography.bodyMedium)
                    Text("Uncompressed Size: ${FormatUtils.formatSize(uncompressed)}", style = MaterialTheme.typography.bodyMedium)
                    Text("Contents: $totalFiles file(s), $totalFolders folder(s)", style = MaterialTheme.typography.bodyMedium)
                    Text("Path: ${file.absolutePath}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showArchiveInfo = false }) { Text("Close") }
            }
        )
    }

    if (showDestDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDestDialog = false },
            title = { Text("Destination Subfolder") },
            text = {
                OutlinedTextField(
                    value = destSubfolder,
                    onValueChange = { destSubfolder = it },
                    label = { Text("Folder name (blank = Extract Here)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    val dest = if (destSubfolder.isBlank()) (file.parentFile ?: file)
                    else File(file.parentFile, destSubfolder.trim())
                    showDestDialog = false
                    onExtractArchive(file, dest, selected.ifEmpty { null }, conflictPolicy)
                }) { Text("Extract Here") }
            }
        )
    }
}

@Composable
private fun ExternalDocViewer(file: File) {
    val context = LocalContext.current
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Description,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(file.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Text(
            "${file.extension.uppercase()} · ${FormatUtils.formatSize(file.length())}\nOpen this document in a compatible office viewer or share it.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { FormatUtils.openExternal(context, file) }) { Text("Open With") }
            OutlinedButton(onClick = { FormatUtils.shareFile(context, file) }) { Text("Share") }
        }
    }
}

@Composable
private fun CodeEditorView(
    file: File,
    onRunLocalhost: (File) -> Unit,
    onSaved: (String) -> Unit
) {
    var text by remember(file.absolutePath) {
        mutableStateOf(runCatching { file.readText(Charsets.UTF_8) }.getOrDefault(""))
    }
    var fontSize by remember { mutableFloatStateOf(13.5f) }
    var showFind by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var wordWrap by remember { mutableStateOf(false) }
    var readOnly by remember { mutableStateOf(false) }
    var isDirty by remember { mutableStateOf(false) }
    val darkTheme = isSystemInDarkTheme()
    val syntaxTransform = remember(file.extension, darkTheme) { CodeSyntaxTransformation(file.extension, darkTheme) }
    val undoStack = remember { mutableStateListOf<String>() }
    val redoStack = remember { mutableStateListOf<String>() }

    Column(modifier = Modifier.fillMaxSize()) {
        // Editor toolbar
        Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    if (undoStack.isNotEmpty()) {
                        redoStack.add(text)
                        text = undoStack.removeAt(undoStack.lastIndex)
                    }
                }) { SvgIcon(R.drawable.ic_undo, modifier = Modifier.size(20.dp)) }
                IconButton(onClick = {
                    if (redoStack.isNotEmpty()) {
                        undoStack.add(text)
                        text = redoStack.removeAt(redoStack.lastIndex)
                    }
                }) { SvgIcon(R.drawable.ic_redo, modifier = Modifier.size(20.dp)) }
                IconButton(onClick = { showFind = !showFind }) {
                    SvgIcon(R.drawable.ic_search, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { fontSize = (fontSize - 1f).coerceAtLeast(10f) }) {
                    Text("A-", fontWeight = FontWeight.SemiBold)
                }
                IconButton(onClick = { fontSize = (fontSize + 1f).coerceAtMost(24f) }) {
                    Text("A+", fontWeight = FontWeight.SemiBold)
                }
                Text(
                    if (readOnly) "RO" else "ED",
                    color = if (readOnly) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clickable { readOnly = !readOnly }.padding(horizontal = 6.dp)
                )
                Text(
                    if (wordWrap) "WR" else "NW",
                    color = if (wordWrap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clickable { wordWrap = !wordWrap }.padding(horizontal = 6.dp)
                )
                if (isDirty) {
                    Text("*", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.weight(1f))
                if (FileTypeDetector.isWebRunnable(file.name)) {
                    IconButton(onClick = {
                        file.writeText(text, Charsets.UTF_8)
                        onRunLocalhost(file)
                    }) { SvgIcon(R.drawable.ic_play, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp)) }
                }
                IconButton(onClick = {
                    runCatching { file.writeText(text, Charsets.UTF_8) }
                        .onSuccess { isDirty = false; onSaved("Saved ${file.name}") }
                        .onFailure { onSaved("Save failed: ${it.message}") }
                }) { SvgIcon(R.drawable.ic_save, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp)) }
            }
        }

        if (showFind) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = findQuery,
                    onValueChange = { findQuery = it },
                    label = { Text("Find") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = replaceQuery,
                    onValueChange = { replaceQuery = it },
                    label = { Text("Replace") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = {
                    if (findQuery.isNotEmpty()) {
                        undoStack.add(text)
                        text = text.replace(findQuery, replaceQuery)
                    }
                }) { Text("All") }
            }
        }

        val lines = text.lines().size.coerceAtLeast(1)
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState())
                .padding(8.dp)
        ) {
            // Line numbers gutter
            Column(modifier = Modifier.padding(end = 10.dp)) {
                for (i in 1..lines) {
                    Text(
                        text = "$i",
                        fontFamily = FontFamily.Monospace,
                        fontSize = fontSize.sp,
                        lineHeight = (fontSize * 1.45f).sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                    )
                }
            }
            BasicTextField(
                value = text,
                readOnly = readOnly,
                onValueChange = { next ->
                    if (undoStack.size > 40) undoStack.removeAt(0)
                    undoStack.add(text)
                    redoStack.clear()
                    text = next
                    isDirty = true
                },
                visualTransformation = syntaxTransform,
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = fontSize.sp,
                    lineHeight = (fontSize * 1.45f).sp,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth().padding(end = 24.dp)
            )
        }

        // Quick symbol bar
        Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("  ", "{", "}", "(", ")", "[", "]", ";", "=", "<", ">", "/", "\"", "'", ":").forEach { sym ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.clickable {
                            undoStack.add(text)
                            text += sym
                        }
                    ) {
                        Text(
                            text = if (sym == "  ") "TAB" else sym,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HexMetadataViewer(file: File) {
    val hexPreview = remember(file.absolutePath) {
        runCatching {
            FileInputStream(file).use { fis ->
                val buf = ByteArray(256)
                val n = fis.read(buf)
                if (n <= 0) "Empty file"
                else buf.take(n).chunked(16).joinToString("\n") { chunk ->
                    chunk.joinToString(" ") { "%02X".format(it) }
                }
            }
        }.getOrDefault("Unable to read binary preview")
    }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Binary / Hex Preview (first 256 bytes)", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Text(
                text = hexPreview,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().padding(14.dp)
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalhostPreviewScreen(
    url: String,
    title: String,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var desktopMode by remember { mutableStateOf(false) }
    var showConsole by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val consoleLogs = remember { mutableStateListOf<String>() }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onClose) { SvgIcon(R.drawable.ic_close) } },
                title = {
                    Column {
                        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                        Text(url, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                },
                actions = {
                    IconButton(onClick = { showConsole = !showConsole }) {
                        SvgIcon(R.drawable.ic_terminal, tint = if (showConsole) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(onClick = {
                        desktopMode = !desktopMode
                        webViewRef?.settings?.userAgentString = if (desktopMode) {
                            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/120.0 Safari/537.36"
                        } else null
                        webViewRef?.reload()
                    }) { SvgIcon(R.drawable.ic_device, tint = if (desktopMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }
                    IconButton(onClick = { webViewRef?.reload() }) { SvgIcon(R.drawable.ic_refresh) }
                    IconButton(onClick = {
                        runCatching {
                            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    }) { SvgIcon(R.drawable.ic_open_external) }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        webViewClient = WebViewClient()
                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(cm: ConsoleMessage): Boolean {
                                consoleLogs.add("[${cm.messageLevel()}] ${cm.message()} (:${cm.lineNumber()})")
                                return true
                            }
                        }
                        loadUrl(url)
                        webViewRef = this
                    }
                },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
            if (showConsole) {
                Surface(color = Color(0xFF0F172A), modifier = Modifier.fillMaxWidth().height(160.dp)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("JS Console", color = Color(0xFF38BDF8), style = MaterialTheme.typography.labelMedium)
                            Text("Clear", color = Color(0xFF94A3B8), style = MaterialTheme.typography.labelMedium, modifier = Modifier.clickable { consoleLogs.clear() })
                        }
                        Spacer(Modifier.height(6.dp))
                        LazyColumn {
                            items(consoleLogs) { log ->
                                Text(log, color = Color(0xFFE2E8F0), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
