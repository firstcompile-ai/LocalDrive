package com.localdrive.app.ui.screens

import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.localdrive.app.data.model.FileTypeDetector
import com.localdrive.app.util.DiffLineKind
import com.localdrive.app.util.DiffUtils
import com.localdrive.app.util.HashUtils
import com.localdrive.app.util.MultiHashResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class GrepHit(val file: File, val lineNumber: Int, val preview: String)

@Composable
fun MtGrepSearchScreen(
    rootDir: File,
    onOpenFile: (File) -> Unit
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var useRegex by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var hits by remember { mutableStateOf<List<GrepHit>>(emptyList()) }

    Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Search Inside Files (Grep)", style = MaterialTheme.typography.titleMedium)
        Text("Root: ${rootDir.absolutePath}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(if (useRegex) "Regex pattern" else "Text to find") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = useRegex, onClick = { useRegex = !useRegex }, label = { Text("Regex") })
            Button(
                enabled = query.isNotBlank() && !searching,
                onClick = {
                    searching = true
                    scope.launch(Dispatchers.IO) {
                        val found = mutableListOf<GrepHit>()
                        val regex = if (useRegex) runCatching { Regex(query) }.getOrNull() else null
                        rootDir.walkTopDown()
                            .filter { it.isFile && it.length() < 2 * 1024 * 1024 && FileTypeDetector.isEditableText(it.name) }
                            .take(300)
                            .forEach { file ->
                                runCatching {
                                    file.readLines().forEachIndexed { idx, line ->
                                        val match = if (regex != null) regex.containsMatchIn(line)
                                        else line.contains(query, ignoreCase = true)
                                        if (match && found.size < 200) {
                                            found += GrepHit(file, idx + 1, line.trim().take(120))
                                        }
                                    }
                                }
                            }
                        hits = found
                        searching = false
                    }
                }
            ) { Text(if (searching) "Searching..." else "Search") }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(hits) { hit ->
                Column(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenFile(hit.file) }.padding(vertical = 8.dp)
                ) {
                    Text("${hit.file.name}:${hit.lineNumber}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(hit.preview, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            }
        }
    }
}

@Composable
fun MtShellRunnerScreen(workDir: File) {
    val scope = rememberCoroutineScope()
    var command by remember { mutableStateOf("ls -la") }
    var output by remember { mutableStateOf("Shell ready in ${workDir.absolutePath}\n") }
    var running by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Safe Shell Runner (Non-Root)", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = command,
                onValueChange = { command = it },
                label = { Text("Command") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                enabled = !running && command.isNotBlank(),
                onClick = {
                    running = true
                    scope.launch(Dispatchers.IO) {
                        val resText = runCatching {
                            val proc = ProcessBuilder("sh", "-c", command)
                                .directory(workDir)
                                .redirectErrorStream(true)
                                .start()
                            val text = proc.inputStream.bufferedReader().readText()
                            val code = proc.waitFor()
                            "$ $command\n$text\n[exit $code]\n"
                        }.getOrElse { "$ $command\nError: ${it.message}\n" }
                        output += resText
                        running = false
                    }
                }
            ) { Text("Run") }
        }
        Surface(color = Color(0xFF111318), shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f).fillMaxWidth()) {
            Text(
                text = output,
                color = Color(0xFF4EC9B0),
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(12.dp)
            )
        }
    }
}

@Composable
fun MtDevUtilsScreen() {
    var input by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    var hexInput by remember { mutableStateOf("#4A9EFF") }
    val previewColor = remember(hexInput) {
        runCatching { Color(android.graphics.Color.parseColor(hexInput.trim())) }.getOrDefault(Color(0xFF4A9EFF))
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Base64 Encoder / Decoder", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(value = input, onValueChange = { input = it }, label = { Text("Input text or Base64") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                output = runCatching { Base64.encodeToString(input.toByteArray(Charsets.UTF_8), Base64.NO_WRAP) }.getOrDefault("Error")
            }) { Text("Encode") }
            OutlinedButton(onClick = {
                output = runCatching { String(Base64.decode(input.trim(), Base64.DEFAULT), Charsets.UTF_8) }.getOrDefault("Invalid Base64")
            }) { Text("Decode") }
        }
        if (output.isNotEmpty()) {
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                Text(output, fontFamily = FontFamily.Monospace, fontSize = 12.sp, modifier = Modifier.padding(12.dp))
            }
        }
        HorizontalDivider()
        Text("Quick Hex Color Preview", style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(value = hexInput, onValueChange = { hexInput = it }, label = { Text("Hex (#RRGGBB)") }, singleLine = true, modifier = Modifier.weight(1f))
            Surface(color = previewColor, shape = RoundedCornerShape(10.dp), modifier = Modifier.height(48.dp).padding(end = 4.dp)) {
                Text("  Color  ", modifier = Modifier.padding(top = 14.dp), color = Color.White, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
fun MtDiffScreen(leftFile: File?, rightFile: File?) {
    val lines = remember(leftFile?.absolutePath, rightFile?.absolutePath) {
        if (leftFile == null || rightFile == null || !leftFile.isFile || !rightFile.isFile) emptyList()
        else DiffUtils.computeLineDiff(
            runCatching { leftFile.readLines().take(500) }.getOrDefault(emptyList()),
            runCatching { rightFile.readLines().take(500) }.getOrDefault(emptyList())
        )
    }
    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Text("Diff: ${leftFile?.name ?: "—"} vs ${rightFile?.name ?: "—"}", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        if (lines.isEmpty()) {
            Text("Select two text files in the Left & Right panes to compare.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(lines) { dl ->
                    val bg = when (dl.kind) {
                        DiffLineKind.ADDED -> Color(0xFF1F4E2D)
                        DiffLineKind.REMOVED -> Color(0xFF5A1D1D)
                        DiffLineKind.SAME -> Color.Transparent
                    }
                    val prefix = when (dl.kind) {
                        DiffLineKind.ADDED -> "+"
                        DiffLineKind.REMOVED -> "-"
                        DiffLineKind.SAME -> " "
                    }
                    Text(
                        text = "${dl.lineNumber.toString().padStart(3)} $prefix ${dl.text}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        modifier = Modifier.fillMaxWidth().background(bg).padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun MultiHashVerifierDialog(file: File, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf<MultiHashResult?>(null) }
    var compareInput by remember { mutableStateOf("") }

    LaunchedEffect(file.absolutePath) {
        scope.launch(Dispatchers.IO) {
            result = HashUtils.computeAll(file)
        }
    }

    val r = result
    val matched = compareInput.isNotBlank() && r != null && listOf(r.md5, r.sha1, r.sha256, r.crc32)
        .any { it.equals(compareInput.trim(), ignoreCase = true) }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Multi-Hash Checksum") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(file.name, fontWeight = FontWeight.SemiBold)
                if (r == null) Text("Computing MD5 / SHA-1 / SHA-256 / CRC32...")
                else {
                    Text("MD5:\n${r.md5}", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    Text("SHA-1:\n${r.sha1}", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    Text("SHA-256:\n${r.sha256}", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    Text("CRC32: ${r.crc32}", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = compareInput,
                        onValueChange = { compareInput = it },
                        label = { Text("Paste hash to verify") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (compareInput.isNotBlank()) {
                        Text(
                            if (matched) "MATCH VERIFIED" else "NO MATCH",
                            color = if (matched) Color(0xFF4EC9B0) else Color(0xFFF44747),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
