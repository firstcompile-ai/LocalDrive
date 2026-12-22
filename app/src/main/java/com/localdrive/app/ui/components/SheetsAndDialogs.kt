package com.localdrive.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.localdrive.app.R
import com.localdrive.app.data.db.TagEntity
import com.localdrive.app.data.fs.ArchiveManager
import com.localdrive.app.data.model.DriveItem
import com.localdrive.app.data.model.FileTypeDetector
import com.localdrive.app.ui.theme.DriveBlue
import com.localdrive.app.ui.theme.DriveRed
import com.localdrive.app.ui.theme.DriveYellow
import com.localdrive.app.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileActionBottomSheet(
    item: DriveItem,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onToggleStar: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onCopy: () -> Unit,
    onDuplicate: () -> Unit,
    onTags: () -> Unit,
    onCompress: () -> Unit,
    onExtractHere: () -> Unit,
    onExtractToNewFolder: () -> Unit,
    onRunLocalhost: () -> Unit,
    onWifiShare: () -> Unit,
    onOpenExternal: () -> Unit,
    onEncrypt: () -> Unit,
    onDetails: () -> Unit,
    onTrash: () -> Unit
) {
    val isArchive = !item.isDirectory && ArchiveManager.isSupportedArchive(item.name)
    val isRunnable = item.isDirectory || FileTypeDetector.isWebRunnable(item.name)
    val isCode = !item.isDirectory && FileTypeDetector.isEditableText(item.name)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SvgIcon(iconForItem(item), tint = tintForItem(item), modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(
                        if (item.isDirectory) "${item.childCount} item(s)" else FormatUtils.formatSize(item.sizeBytes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Quick top icon row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                QuickActionPill(R.drawable.ic_play, "Open") { onDismiss(); onOpen() }
                if (!item.isDirectory) {
                    QuickActionPill(R.drawable.ic_share, "Share") { onDismiss(); onShare() }
                }
                QuickActionPill(
                    if (item.isStarred) R.drawable.ic_star_filled else R.drawable.ic_star,
                    if (item.isStarred) "Unstar" else "Star",
                    tint = if (item.isStarred) DriveYellow else MaterialTheme.colorScheme.onSurface
                ) { onDismiss(); onToggleStar() }
                QuickActionPill(R.drawable.ic_edit, "Rename") { onDismiss(); onRename() }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            SheetActionRow(R.drawable.ic_move, "Move to...") { onDismiss(); onMove() }
            SheetActionRow(R.drawable.ic_copy, "Copy to...") { onDismiss(); onCopy() }
            SheetActionRow(R.drawable.ic_duplicate, "Duplicate") { onDismiss(); onDuplicate() }
            SheetActionRow(R.drawable.ic_tag, "Manage Tags") { onDismiss(); onTags() }
            SheetActionRow(R.drawable.ic_archive, "Compress to ZIP") { onDismiss(); onCompress() }

            if (isArchive) {
                SheetActionRow(R.drawable.ic_extract, "Extract Here", DriveBlue) { onDismiss(); onExtractHere() }
                SheetActionRow(R.drawable.ic_folder, "Extract to New Folder", DriveBlue) { onDismiss(); onExtractToNewFolder() }
            }

            if (isCode) {
                SheetActionRow(R.drawable.ic_code, "Edit in Code Editor", DriveBlue) { onDismiss(); onOpen() }
            }

            if (isRunnable) {
                SheetActionRow(R.drawable.ic_globe, "Run on Localhost (127.0.0.1)", DriveBlue) { onDismiss(); onRunLocalhost() }
            }

            SheetActionRow(R.drawable.ic_wifi, "Share via Wi-Fi / QR") { onDismiss(); onWifiShare() }
            if (!item.isDirectory) {
                SheetActionRow(R.drawable.ic_open_external, "Open With...") { onDismiss(); onOpenExternal() }
                SheetActionRow(R.drawable.ic_lock, "Move to Encrypted Vault (AES-256)") { onDismiss(); onEncrypt() }
            }
            SheetActionRow(R.drawable.ic_info, "Details & SHA-256 Checksum") { onDismiss(); onDetails() }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
            SheetActionRow(R.drawable.ic_trash, "Move to Trash", DriveRed) { onDismiss(); onTrash() }
        }
    }
}

@Composable
private fun QuickActionPill(
    @DrawableRes icon: Int,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            SvgIcon(icon, tint = tint, modifier = Modifier.padding(10.dp).size(20.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SheetActionRow(
    @DrawableRes icon: Int,
    title: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SvgIcon(icon, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge, color = tint, fontWeight = FontWeight.Normal)
    }
}

@Composable
fun TextInputDialog(
    title: String,
    label: String,
    initialValue: String = "",
    confirmLabel: String = "Create",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { if (value.isNotBlank()) onConfirm(value.trim()) }) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun NewCodeFileDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("index.html") }
    var selectedTemplate by remember { mutableStateOf("HTML") }
    val templates = mapOf(
        "HTML" to "<!doctype html>\n<html>\n<head>\n  <meta charset='utf-8'>\n  <meta name='viewport' content='width=device-width,initial-scale=1'>\n  <title>LocalDrive Page</title>\n  <style>\n    body { font-family: system-ui; padding: 24px; background: #f8fafc; }\n    h1 { color: #1a73e8; }\n  </style>\n</head>\n<body>\n  <h1>Hello from LocalDrive</h1>\n  <p id='msg'>Running offline on localhost.</p>\n  <script>\n    console.log('LocalDrive JS loaded');\n  </script>\n</body>\n</html>",
        "CSS" to "body {\n  margin: 0;\n  font-family: system-ui, sans-serif;\n  background: #f8f9fa;\n  color: #1f2937;\n}\n",
        "JS" to "console.log('LocalDrive script ready');\n",
        "JSON" to "{\n  \"name\": \"localdrive-project\",\n  \"version\": \"1.0.0\"\n}\n",
        "KT" to "fun main() {\n    println(\"Hello LocalDrive\")\n}\n",
        "PY" to "print('Hello LocalDrive')\n",
        "XML" to "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<root>\n</root>\n",
        "CSV" to "Name,Type,Notes\n",
        "SH" to "#!/bin/sh\necho \"Hello LocalDrive\"\n",
        "MD" to "# Notes\n\nWrite offline Markdown here.\n",
        "TXT" to ""
    )
    val defaultNames = mapOf(
        "HTML" to "index.html",
        "CSS" to "style.css",
        "JS" to "app.js",
        "JSON" to "data.json",
        "KT" to "Main.kt",
        "PY" to "script.py",
        "XML" to "config.xml",
        "CSV" to "table.csv",
        "SH" to "run.sh",
        "MD" to "notes.md",
        "TXT" to "note.txt"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create New File") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("File name with extension") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Templates",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    defaultNames.keys.forEach { t ->
                        FilterChip(
                            selected = selectedTemplate == t,
                            onClick = {
                                selectedTemplate = t
                                name = defaultNames[t] ?: "note.txt"
                            },
                            label = { Text(t) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onCreate(name.trim(), templates[selectedTemplate].orEmpty()) }) {
                Text("Create & Open")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun DetailsDialog(
    item: DriveItem,
    sha256: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("File Details") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DetailRow("Name", item.name)
                DetailRow("Type", if (item.isDirectory) "Folder" else item.extension.uppercase().ifEmpty { "Binary" })
                DetailRow("Size", if (item.isDirectory) "${item.childCount} item(s)" else "${FormatUtils.formatSize(item.sizeBytes)} (${item.sizeBytes} B)")
                DetailRow("Modified", FormatUtils.formatDate(item.lastModified))
                DetailRow("Path", item.path)
                if (!item.isDirectory) {
                    Spacer(Modifier.height(4.dp))
                    Text("SHA-256 Checksum", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = sha256.ifEmpty { "Calculating..." },
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun TagDialog(
    tags: List<TagEntity>,
    activeTags: List<String>,
    onToggle: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage Tags") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                tags.forEach { tag ->
                    val selected = tag.name in activeTags
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onToggle(tag.name) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SvgIcon(
                            if (selected) R.drawable.ic_check else R.drawable.ic_tag,
                            tint = Color(tag.colorHex),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(tag.name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
